package com.ai.assistance.operit.core.plugins.node

import android.content.Context
import android.os.Environment
import com.ai.assistance.operit.util.AppLogger
import org.json.JSONObject
import java.io.File

/**
 * 核心的唯一配置来源。
 * 优先级：配置文件 > 各模块自己的默认值。
 * 文件位置：/sdcard/Download/Hermes/config.json（可被同上级目录的私有副本覆盖）
 */
object HermesConfig {

    private const val TAG = "HermesConfig"

    /** Catalogue id of the DSHA route; the bare "v4-flash" alias is not registered. */
    const val DEFAULT_MODEL = "deepseek-flash"

    /** 空串表示「文件没写这一项」，此时不覆盖已有的设置。 */
    const val DEFAULT_PERMISSION = ""
    const val DEFAULT_MODE = ""

    data class Values(
        val apiKey: String,
        val model: String,
        val androidPermission: String,
        val dshMode: String,
        val autostart: Boolean,
        val uiMode: String,
        val baseUrl: String,
        val reasoningEffort: String = "",
        val maxTokens: Int = 0
    )

    @Volatile
    private var cached: Values? = null

    @Volatile
    private var loadedAt: Long = 0L

    fun file(context: Context): File =
        File(Environment.getExternalStorageDirectory(), "Download/Hermes/config.json")

    fun load(context: Context): Values {
        val now = System.currentTimeMillis()
        cached?.let { if (now - loadedAt < 3000) return it }
        val values = read(context)
        cached = values
        loadedAt = now
        return values
    }

    fun invalidate() {
        cached = null
        loadedAt = 0L
    }

    private fun read(context: Context): Values {
        var apiKey = ""
        var model = DEFAULT_MODEL
        var permission = DEFAULT_PERMISSION
        var mode = DEFAULT_MODE
        var autostart = true
        var uiMode = "native"
        var baseUrl = ""
        var effort = ""
        var maxTokens = 0
        var found = false

        // The public copy the user edits comes first, private fallbacks after it.
        // A stale fallback must not hide a key that another file still provides, so
        // every readable file is consulted for the key while the first readable one
        // supplies the remaining fields.
        val candidates = ArrayList<File>()
        runCatching { candidates.add(file(context)) }
        runCatching {
            context.getExternalFilesDir(null)?.let { candidates.add(File(it, "config.json")) }
        }
        val mirror = File(context.filesDir, "hermes/config.json")
        runCatching { candidates.add(mirror) }

        var primary: File? = null
        var primaryText = ""
        for (f in candidates) {
            val text = try {
                if (!f.isFile) continue
                f.readText()
            } catch (t: Throwable) {
                continue
            }
            val obj = runCatching { JSONObject(text) }.getOrNull() ?: continue
            if (primary == null) {
                primary = f
                primaryText = text
                model = obj.optString("model").trim().ifEmpty { DEFAULT_MODEL }
                permission = obj.optString("androidPermission").trim().uppercase().ifEmpty { DEFAULT_PERMISSION }
                mode = obj.optString("dshMode").trim().ifEmpty { DEFAULT_MODE }
                autostart = obj.optBoolean("engineAutostart", true)
                uiMode = obj.optString("uiMode").trim().lowercase().ifEmpty { "native" }
                baseUrl = obj.optString("baseUrl").trim()
                effort = obj.optString("reasoningEffort").trim().lowercase()
                maxTokens = obj.optInt("maxTokens", 0)
                found = true
            }
            if (apiKey.isEmpty()) apiKey = obj.optString("apiKey").trim()
        }

        val picked = primary
        if (picked != null) {
            AppLogger.i(TAG, "读到配置：" + picked.absolutePath)
            if (picked.absolutePath != mirror.absolutePath) {
                runCatching {
                    val merged = JSONObject(primaryText)
                    if (merged.optString("apiKey").trim().isEmpty() && apiKey.isNotEmpty()) {
                        merged.put("apiKey", apiKey)
                    }
                    mirror.parentFile?.mkdirs()
                    mirror.writeText(merged.toString(2))
                }
            }
        }

        if (!found) {
            AppLogger.w(TAG, "没有读到 config.json，全部用默认值")
        }
        if (permission.isNotEmpty() && !validPermission(permission)) permission = DEFAULT_PERMISSION
        if (uiMode != "web") uiMode = "native"
        if (!validEffort(effort)) effort = ""
        if (maxTokens < 0) maxTokens = 0
        return Values(apiKey, model, permission, mode, autostart, uiMode, baseUrl, effort, maxTokens)
    }

    private fun defaultDocument(): String =
        """
        {
          "_说明": "改完要重启引擎才生效；apiKey 留空则继续读 hermes-key.txt",
          "apiKey": "",
          "model": "deepseek-flash",
          "androidPermission": "ACCESSIBILITY",
          "dshMode": "danger-full-access",
          "engineAutostart": true,
          "uiMode": "native",
          "baseUrl": "",
          "reasoningEffort": "",
          "maxTokens": 0
        }
        """.trimIndent() + "\n"

    /** DSHA accepts exactly these reasoning efforts on the DeepSeek route. */
    fun validEffort(name: String): Boolean = when (name) {
        "off", "low", "high", "max" -> true
        else -> false
    }

    fun validPermission(name: String): Boolean = when (name) {
        "STANDARD", "ACCESSIBILITY", "DEBUGGER", "ADMIN", "ROOT" -> true
        else -> false
    }

    /** 第一次运行时补一份模板，用户照着改就行。已存在则不动。 */
    fun ensureTemplate(context: Context) {
        // 私有目录那份永远要能写，不受 sdcard 权限影响
        val own = File(context.filesDir, "hermes/config.json")
        if (!own.exists()) {
            runCatching {
                own.parentFile?.mkdirs()
                own.writeText(defaultDocument())
            }
        }
        val f = file(context)
        if (f.exists()) return
        runCatching {
            f.parentFile?.mkdirs()
            f.writeText(defaultDocument())
            AppLogger.i(TAG, "已生成配置模板：" + f.absolutePath)
        }
    }
}
