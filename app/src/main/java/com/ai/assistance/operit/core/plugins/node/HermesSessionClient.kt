package com.ai.assistance.operit.core.plugins.node

import android.content.Context
import com.ai.assistance.operit.util.AppLogger
import org.json.JSONObject
import java.io.BufferedWriter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class HermesTurn(
    val sessionId: String,
    val onEvent: (JSONObject) -> Unit,
    val onDone: (String) -> Unit
) {
    @Volatile
    var finished = false

    @Volatile
    var requestId: Int = -1
}

object HermesSessionClient {

    private const val TAG = "HermesSession"

    private val nextId = AtomicInteger(100)

    private val turns = ConcurrentHashMap<String, HermesTurn>()

    @Volatile
    private var writer: BufferedWriter? = null

    @Volatile
    private var ready = false

    private val pendingLines = java.util.concurrent.LinkedBlockingQueue<String>()

    private val connectionEpoch = java.util.concurrent.atomic.AtomicLong(0)

    /**
     * Receives every notification that is not addressed to a live turn: subagent start/finish
     * and the events of child sessions. Runs on the reader thread.
     */
    @Volatile
    var listener: ((String, JSONObject) -> Unit)? = null

    fun isReady(): Boolean = ready

    /** Changes every time a fresh engine process is attached. */
    fun epoch(): Long = connectionEpoch.get()

    fun attach(proc: Process, reader: java.io.BufferedReader, w: BufferedWriter) {
        writer = w
        Thread({
            try {
                while (true) {
                    val line = reader.readLine() ?: break
                    dispatch(line)
                }
            } catch (_: Throwable) {
            } finally {
                ready = false
                failAll("引擎输出通道关闭")
            }
        }, "hermes-session-reader").start()
        connectionEpoch.incrementAndGet()
        Thread({
            try {
                while (true) {
                    val line = pendingLines.take()
                    w.write(line)
                    w.write("\n")
                    w.flush()
                }
            } catch (_: Throwable) {
            }
        }, "hermes-session-writer").start()
        ready = true
        AppLogger.i(TAG, "会话通道已建立")
    }

    fun detach() {
        ready = false
        writer = null
        failAll("引擎已停止")
    }

    private fun failAll(reason: String) {
        val snapshot = turns.values.toList()
        turns.clear()
        snapshot.forEach { turn ->
            if (!turn.finished) {
                turn.finished = true
                runCatching { turn.onDone(reason) }
            }
        }
    }

    fun sendRaw(line: String) {
        if (!ready) return
        pendingLines.offer(line)
    }

    fun sendRequest(method: String, params: JSONObject): Int {
        val id = nextId.incrementAndGet()
        val req = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", params)
        }
        sendRaw(req.toString())
        return id
    }

    fun startTurn(
        sessionId: String,
        text: String,
        onEvent: (JSONObject) -> Unit,
        onDone: (String) -> Unit,
        attachments: List<HermesAttachment> = emptyList()
    ): Boolean {
        if (!ready) return false
        val turn = HermesTurn(sessionId, onEvent, onDone)
        turns[sessionId] = turn
        val blocks = org.json.JSONArray()
        if (text.isNotEmpty()) {
            blocks.put(JSONObject().apply {
                put("type", "text")
                put("text", text)
            })
        }
        for (a in attachments) {
            blocks.put(JSONObject().apply {
                put("type", "image")
                put("mimeType", a.mimeType)
                put("data", android.util.Base64.encodeToString(a.data, android.util.Base64.NO_WRAP))
            })
        }
        val params = JSONObject().apply {
            put("sessionId", sessionId)
            put("contentBlocks", blocks)
        }
        turn.requestId = sendRequest("session/prompt", params)
        return true
    }

    fun cancelTurn(sessionId: String) {
        val turn = turns.remove(sessionId) ?: return
        if (!turn.finished) {
            turn.finished = true
            runCatching { turn.onDone("已取消") }
        }
    }

    private fun dispatch(line: String) {
        if (line.isBlank()) return
        val obj = try {
            JSONObject(line)
        } catch (_: Throwable) {
            return
        }
        val errorObj = obj.optJSONObject("error")
        if (errorObj != null) {
            val id = obj.optInt("id", -1)
            val failed = turns.values.firstOrNull { it.requestId == id } ?: return
            if (!failed.finished) {
                failed.finished = true
                turns.remove(failed.sessionId)
                val message = errorObj.optString("message").ifEmpty { errorObj.toString() }
                runCatching { failed.onDone("请求失败：" + message) }
            }
            return
        }
        val method = obj.optString("method")
        if (method.isEmpty()) return
        val params = obj.optJSONObject("params") ?: return
        val sessionId = params.optString("sessionId")
        val turn = if (sessionId.isEmpty()) null else turns[sessionId]
        if (turn == null || turn.finished) {
            runCatching { listener?.invoke(method, params) }
            return
        }
        if (method == "session.status") {
            val status = params.optString("status")
            if (status == "idle" || status == "ready") {
                turns.remove(sessionId)
                turn.finished = true
                runCatching { turn.onDone("") }
            }
            return
        }
        val event = params.optJSONObject("event") ?: return
        runCatching { turn.onEvent(event) }
    }

    fun conversationKey(chatId: String?): String {
        val raw = if (chatId.isNullOrBlank()) "default" else chatId
        return "operit-" + raw
    }
}
