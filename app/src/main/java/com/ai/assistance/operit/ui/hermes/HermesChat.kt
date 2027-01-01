package com.ai.assistance.operit.ui.hermes

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ai.assistance.operit.core.plugins.node.HermesAttachment
import com.ai.assistance.operit.core.plugins.node.HermesEngine
import com.ai.assistance.operit.core.plugins.node.HermesSessionClient
import com.ai.assistance.operit.core.plugins.node.HermesStreamClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

sealed interface HermesItem {
    val id: Int

    data class FromUser(override val id: Int, val text: String, val images: List<String> = emptyList()) : HermesItem
    data class Reply(override val id: Int, val text: String) : HermesItem
    data class Thought(override val id: Int, val text: String, val done: Boolean = false) : HermesItem
    data class Tool(
        override val id: Int,
        val name: String,
        val args: String,
        val result: String,
        val failed: Boolean,
        val done: Boolean,
        /** 原始参数 JSON，列表里的说明文字从它里面取字段 */
        val raw: String = ""
    ) : HermesItem

    data class Note(override val id: Int, val text: String, val bad: Boolean) : HermesItem

    /** 待办清单，整条替换 */
    data class Todo(override val id: Int, val lines: List<TodoLine>) : HermesItem

    /** 上下文压缩：正在进行或刚结束 */
    data class Compact(override val id: Int, val phase: String, val detail: String) : HermesItem

    /** 本次请求的上下文占用 */
    data class Usage(override val id: Int, val used: Long, val total: Long) : HermesItem

    /** 会话标题变了 */
    data class Title(override val id: Int, val title: String) : HermesItem

    /** 需要用户拍板：审批或提问 */
    data class Ask(override val id: Int, val kind: String, val title: String, val detail: String, val answered: Boolean) : HermesItem

    /** 产出了文件 */
    data class Deliverable(override val id: Int, val paths: List<String>) : HermesItem
}

data class TodoLine(val text: String, val done: Boolean)

/** A subagent of this session, tracked from the engine's own start/finish notifications. */
data class HermesSubagent(
    val id: String,
    val label: String,
    val running: Boolean,
    val failed: Boolean,
    val action: String,
    val startedAt: Long,
    val endedAt: Long
)

/** One line of the trajectory ledger. */
data class HermesTrail(val id: Int, val at: Long, val kind: String, val text: String)

class HermesChat(var sessionId: String) {

    private var engineEpoch: Long = 0L

    private val pendingAttachments = mutableStateListOf<HermesAttachment>()

    val attachments: List<HermesAttachment> get() = pendingAttachments

    val items = mutableStateListOf<HermesItem>()

    var busy by mutableStateOf(false)
        private set

    private val counter = AtomicInteger(1)
    private val main = Handler(Looper.getMainLooper())
    private var stream: HermesStreamClient? = null

    private var sawText = false
    private var sawThought = false

    /** 一轮结束时的回调，用来在后台时弹通知。 */
    var onTurnEnd: ((String) -> Unit)? = null

    val subagents = mutableStateListOf<HermesSubagent>()

    val trail = mutableStateListOf<HermesTrail>()

    /** 标题栏显示的会话标题。 */
    var title by mutableStateOf("")
        private set

    /** 会话里的子智能体数量（运行中 + 已结束）。 */
    val subagentCount: Int get() = subagents.size

    private val parentOf = HashMap<String, String>()

    init {
        HermesSessionClient.listener = { method, params -> ui { onNotification(method, params) } }
    }

    /** 开始一段新对话：换会话号，清空当前画面。 */
    fun reset() {
        if (busy) cancel()
        items.clear()
        pendingAttachments.clear()
        pendingFiles.clear()
        subagents.clear()
        trail.clear()
        openCalls.clear()
        parentOf.clear()
        title = ""
        sessionId = "hermes-" + System.currentTimeMillis()
    }

    private fun log(kind: String, text: String) {
        if (trail.size >= 400) trail.removeAt(0)
        trail.add(HermesTrail(nextId(), System.currentTimeMillis(), kind, text))
    }

    private fun upsertSubagent(id: String, block: (HermesSubagent) -> HermesSubagent) {
        val idx = subagents.indexOfFirst { it.id == id }
        if (idx >= 0) subagents[idx] = block(subagents[idx])
        else subagents.add(block(HermesSubagent(id, "子智能体", true, false, "启动中", System.currentTimeMillis(), 0L)))
    }

    private fun onNotification(method: String, params: JSONObject) {
        val sessionId = params.optString("sessionId")
        when (method) {
            "subagent.started" -> {
                val child = params.optString("childSessionId")
                val parent = params.optString("parentSessionId")
                if (child.isEmpty()) return
                parentOf[child] = parent
                if (parent != this.sessionId && parentOf[parent] != this.sessionId) return
                log("子智能体", "开始")
                upsertSubagent(child) { it }
            }

            "subagent.finished" -> {
                val child = params.optString("childSessionId")
                if (child.isEmpty() || subagents.none { it.id == child }) return
                val failed = params.optString("status") == "error"
                val stop = params.optString("stopReason")
                upsertSubagent(child) {
                    it.copy(
                        running = false,
                        failed = failed,
                        action = if (failed) "失败" + if (stop.isNotEmpty()) " · $stop" else "" else "已完成",
                        endedAt = System.currentTimeMillis()
                    )
                }
                log("子智能体", if (failed) "失败" else "完成")
            }

            "session.event" -> {
                val event = params.optJSONObject("event") ?: return
                val idx = subagents.indexOfFirst { it.id == sessionId }
                if (idx < 0) return
                val data = event.optJSONObject("data")
                when (event.optString("type")) {
                    "subagent/descriptor" -> {
                        val label = data?.optString("label").orEmpty()
                        if (label.isNotEmpty()) subagents[idx] = subagents[idx].copy(label = label)
                    }

                    "tool/call" -> {
                        val name = data?.optString("name").orEmpty()
                        if (name.isNotEmpty()) subagents[idx] = subagents[idx].copy(action = HermesTools.label(name))
                    }

                    "assistant/message" -> subagents[idx] = subagents[idx].copy(action = "正在回复")
                    "turn/end" -> subagents[idx] = subagents[idx].copy(action = "收尾中")
                }
            }
        }
    }

    private fun nextId() = counter.getAndIncrement()

    /** 已放进工作区、等待随消息一起告诉 AI 的文件。 */
    data class FileNote(val name: String, val relative: String, val size: Long)

    val pendingFiles = mutableStateListOf<FileNote>()

    fun attachFile(note: FileNote) {
        if (pendingFiles.size >= 6) return
        pendingFiles.add(note)
    }

    fun detachFile(note: FileNote) {
        pendingFiles.remove(note)
    }

    private fun sizeText(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1024f / 1024f)
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f)
        else -> "$bytes B"
    }

    private fun ui(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }

    fun attach(attachment: HermesAttachment) {
        if (pendingAttachments.size >= 4) return
        pendingAttachments.add(attachment)
    }

    fun detach(attachment: HermesAttachment) {
        pendingAttachments.remove(attachment)
    }

    internal fun say(text: String, images: List<String> = emptyList()) {
        items.add(HermesItem.FromUser(nextId(), text, images))
        log("用户", text)
    }

    internal fun note(text: String, bad: Boolean = false) {
        items.add(HermesItem.Note(nextId(), text, bad))
        log("提示", text)
    }

    fun send(raw: String) {
        val text = raw.trim()
        if ((text.isEmpty() && pendingAttachments.isEmpty() && pendingFiles.isEmpty()) || busy) return
        if (!HermesSessionClient.isReady()) {
            note(if (HermesEngine.isRunning()) "引擎还在启动，稍等一下" else "引擎没有在跑", bad = true)
            return
        }

        val epoch = HermesSessionClient.epoch()
        if (epoch != engineEpoch) {
            engineEpoch = epoch
            sessionId = "hermes-" + System.currentTimeMillis()
        }

        val sent = pendingAttachments.toList()
        pendingAttachments.clear()
        val files = pendingFiles.toList()
        pendingFiles.clear()
        val body = if (files.isEmpty()) text else buildString {
            if (text.isNotEmpty()) append(text).append("\n\n")
            append("【附件】已放进工作区，可以直接读取：\n")
            files.forEach { append("- ").append(it.relative).append("（").append(sizeText(it.size)).append("）\n") }
        }.trim()
        say(body, sent.map { it.path })
        busy = true
        sawText = false
        sawThought = false

        val started = HermesSessionClient.startTurn(
            sessionId = sessionId,
            text = body,
            onEvent = { event -> onEvent(event) },
            onDone = { reason -> ui { finish(reason) } },
            attachments = sent
        )
        if (!started) {
            busy = false
            note("消息没有发出去：通道未建立", bad = true)
            return
        }

        stream?.stop()
        stream = HermesStreamClient(sessionId, HermesEngine.streamPort()) { kind, delta ->
            ui { onDelta(kind, delta) }
        }.also { it.start() }
    }

    fun cancel() {
        if (!busy) return
        HermesSessionClient.cancelTurn(sessionId)
        finish("已停下")
    }

    private fun finish(reason: String) {
        if (!busy) return
        busy = false
        closeThought()
        stream?.stop()
        stream = null
        if (reason.isNotEmpty()) note(reason)
        runCatching { onTurnEnd?.invoke(reason) }
    }

    internal fun onDelta(kind: String, delta: String) {
        if (delta.isEmpty()) return
        when (kind) {
            "text" -> {
                sawText = true
                appendReply(delta)
            }

            "reasoning" -> {
                sawThought = true
                appendThought(delta)
            }
        }
    }

    internal fun onEvent(event: JSONObject) = ui {
        val data = event.optJSONObject("data")
        when (event.optString("type")) {
            "assistant/attempt" -> {
                sawText = false
                sawThought = false
            }

            "assistant/message" -> appendMessage(data?.opt("message"))

            "tool/call" -> {
                val callId = data?.optString("callId").orEmpty()
                val name = data?.optString("name").orEmpty().ifEmpty { "tool" }
                items.add(
                    HermesItem.Tool(
                        id = nextId(),
                        name = name,
                        args = shortJson(data?.opt("arguments")),
                        result = "",
                        failed = false,
                        done = false,
                        raw = data?.opt("arguments")?.toString().orEmpty()
                    )
                )
                if (callId.isNotEmpty()) openCalls[callId] = items.lastIndex
                log("工具", HermesTools.label(name) + " · " + HermesTools.describe(name, data?.opt("arguments")))
            }

            "tool/result" -> {
                val callId = data?.optString("toolCallId").orEmpty()
                    .ifEmpty { data?.optString("callId").orEmpty() }
                val message = data?.optJSONObject("message")
                val body = toolText(message)
                val failed = message?.optBoolean("isError", false) == true
                val index = openCalls.remove(callId) ?: items.indexOfLast { it is HermesItem.Tool && !it.done }
                if (index >= 0) {
                    val cur = items.getOrNull(index)
                    if (cur is HermesItem.Tool) {
                        items[index] = cur.copy(result = body, failed = failed, done = true)
                    }
                } else if (body.isNotEmpty()) {
                    items.add(HermesItem.Tool(nextId(), "tool", "", body, failed, true))
                }
            }

            "todo/write" -> {
                upsertTodo(data)
                log("待办", "更新了待办清单")
            }

            "subagent/catalog" -> {
                val child = data?.optString("childId").orEmpty()
                val label = data?.optString("label").orEmpty()
                if (child.isNotEmpty() && label.isNotEmpty()) {
                    upsertSubagent(child) { it.copy(label = label) }
                }
                log("子智能体", if (label.isNotEmpty()) "登记 · $label" else "登记")
            }

            "compaction/start" -> upsertCompact("start", "正在整理上下文…")
            "compaction/prune" -> upsertCompact("prune", "裁掉了 " + (data?.optInt("count", 0) ?: 0) + " 条工具结果")
            "compaction/summary" -> upsertCompact("summary", data?.optString("summary").orEmpty())
            "compaction/end" -> upsertCompact("end", "")

            "request/context" -> {
                val used = data?.optLong("usedTokens", data.optLong("inputTokens", 0L)) ?: 0L
                val total = data?.optLong("contextWindow", data.optLong("maxTokens", 0L)) ?: 0L
                if (used > 0) upsertUsage(used, total)
            }

            "session/title" -> {
                val t = data?.optString("title").orEmpty()
                if (t.isNotEmpty()) {
                    title = t
                    items.add(HermesItem.Title(nextId(), t))
                }
            }

            "approval/asked" -> items.add(
                HermesItem.Ask(
                    id = nextId(),
                    kind = "approval",
                    title = data?.optString("title").orEmpty().ifEmpty { "要执行吗" },
                    detail = data?.optString("command").orEmpty(),
                    answered = false
                )
            )

            "approval/decided" -> {
                val ok = data?.optBoolean("approved", false) == true
                val idx = items.indexOfLast { it is HermesItem.Ask && !it.answered }
                val cur = items.getOrNull(idx)
                if (cur is HermesItem.Ask) {
                    items[idx] = cur.copy(answered = true, detail = cur.detail + if (ok) "\n已允许" else "\n已拒绝")
                }
            }

            "deliverables/presented" -> {
                val arr = data?.optJSONArray("paths") ?: data?.optJSONArray("files")
                val list = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) list.add(arr.optString(i))
                } else {
                    val one = data?.optString("path").orEmpty()
                    if (one.isNotEmpty()) list.add(one)
                }
                if (list.isNotEmpty()) items.add(HermesItem.Deliverable(nextId(), list))
            }

            "llm/retry" -> {
                val retry = data?.optInt("retry", 0) ?: 0
                val max = data?.optInt("maxRetries", 0) ?: 0
                if (retry > 0 && max > 0) {
                    note("模型请求重试 $retry/$max")
                    log("重试", "$retry/$max")
                }
            }

            "turn/end" -> {
                val reasonObj = data?.optJSONObject("reason")
                val kind = reasonObj?.optString("kind").orEmpty()
                val detail = reasonObj?.optString("message").orEmpty()
                    .ifEmpty { reasonObj?.optString("error").orEmpty() }
                val tip = when (kind) {
                    "", "completed" -> ""
                    "aborted" -> "已中止"
                    "max-tokens" -> "输出到长度上限了"
                    "error" -> "请求失败" + if (detail.isNotEmpty()) "：$detail" else ""
                    else -> "回合结束：$kind"
                }
                if (tip.isNotEmpty()) log("回合", tip)
                finish(tip)
            }
        }
    }

    private fun upsertTodo(data: JSONObject?) {
        val arr = data?.optJSONArray("todos") ?: data?.optJSONArray("items") ?: return
        val lines = mutableListOf<TodoLine>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            lines.add(
                TodoLine(
                    text = o.optString("text").orEmpty().ifEmpty { o.optString("content") },
                    done = o.optBoolean("done", o.optBoolean("completed", false))
                )
            )
        }
        if (lines.isEmpty()) return
        val idx = items.indexOfLast { it is HermesItem.Todo }
        if (idx >= 0) items[idx] = HermesItem.Todo(items[idx].id, lines)
        else items.add(HermesItem.Todo(nextId(), lines))
    }

    private fun upsertCompact(phase: String, detail: String) {
        val idx = items.indexOfLast { it is HermesItem.Compact }
        if (idx >= 0) {
            items[idx] = HermesItem.Compact(items[idx].id, phase, detail)
        } else {
            items.add(HermesItem.Compact(nextId(), phase, detail))
        }
    }

    private fun upsertUsage(used: Long, total: Long) {
        val idx = items.indexOfLast { it is HermesItem.Usage }
        if (idx >= 0) items[idx] = HermesItem.Usage(items[idx].id, used, total)
        else items.add(HermesItem.Usage(nextId(), used, total))
    }

    private fun appendReply(delta: String) {
        closeThought()
        val last = items.lastOrNull()
        if (last is HermesItem.Reply) {
            items[items.lastIndex] = last.copy(text = last.text + delta)
        } else {
            items.add(HermesItem.Reply(nextId(), delta))
        }
    }

    private fun appendThought(delta: String) {
        val last = items.lastOrNull()
        if (last is HermesItem.Thought && !last.done) {
            items[items.lastIndex] = last.copy(text = last.text + delta)
        } else {
            items.add(HermesItem.Thought(nextId(), delta))
        }
    }

    private fun appendMessage(message: Any?) {
        if (sawText) return
        closeThought()
        val text = when (message) {
            is JSONObject -> blocksToText(message.opt("content"))
            is JSONArray -> blocksToText(message)
            is String -> message
            else -> ""
        }
        if (text.isNotEmpty()) appendReply(text)
    }

    private fun blocksToText(content: Any?): String {
        val arr = content as? JSONArray ?: return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            val block = arr.optJSONObject(i) ?: continue
            if (block.optString("type") == "text") sb.append(block.optString("text"))
        }
        return sb.toString()
    }

    private fun toolText(message: JSONObject?): String {
        if (message == null) return ""
        val text = blocksToText(message.opt("content"))
        if (text.isNotEmpty()) return text
        return message.optString("text")
    }

    private fun shortJson(raw: Any?): String {
        val text = when (raw) {
            is JSONObject -> raw.toString()
            is String -> raw
            else -> return ""
        }
        val flat = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        return if (flat.length > 240) flat.take(240) + "…" else flat
    }

    private val openCalls = HashMap<String, Int>()

    private fun closeThought() {
        val idx = items.indexOfLast { it is HermesItem.Thought && !it.done }
        if (idx < 0) return
        val cur = items[idx]
        if (cur is HermesItem.Thought) items[idx] = cur.copy(done = true)
    }
}
