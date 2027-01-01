package com.ai.assistance.operit.core.hermes

import android.content.Context
import com.ai.assistance.operit.core.plugins.node.HermesConfig
import com.ai.assistance.operit.core.plugins.node.HermesSettingsStore
import com.ai.assistance.operit.core.tools.system.AndroidPermissionLevel
import com.ai.assistance.operit.core.tools.system.ShizukuAuthorizer
import com.ai.assistance.operit.data.preferences.androidPermissionPreferences
import java.util.concurrent.TimeUnit

/**
 * 手机操作的三种方式：Hermes 的读屏/点按走无障碍服务，命令行走 Shizuku 或 root。
 * 引导页和"权限"页共用这里的状态探测与落盘。
 */
object HermesAccess {

    const val A11Y = "ACCESSIBILITY"
    const val SHIZUKU = "SHIZUKU"
    const val ROOT = "ROOT"

    private const val PREFS = "hermes_access"
    private const val KEY_METHODS = "methods"

    enum class Shizuku { UNKNOWN, NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, GRANTED }

    data class State(
        val a11y: Boolean = false,
        val shizuku: Shizuku = Shizuku.UNKNOWN,
        val root: Boolean? = null
    )

    /** 用户勾选的方式；第一次进入时按已有的权限级别回推。 */
    fun load(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_METHODS, null)?.let { return it }
        val level = HermesConfig.load(context).androidPermission.uppercase()
        return when (level) {
            "ROOT" -> setOf(ROOT)
            "DEBUGGER", "ADMIN" -> setOf(SHIZUKU)
            "ACCESSIBILITY" -> setOf(A11Y)
            else -> setOf(A11Y)
        }
    }

    /** 内核只有一个权限级别，取勾选项里最高的一个。 */
    fun levelOf(methods: Set<String>): String = when {
        ROOT in methods -> "ROOT"
        SHIZUKU in methods -> "DEBUGGER"
        A11Y in methods -> A11Y
        else -> "STANDARD"
    }

    /** 写进 config.json，并立刻同步工具链读取的权限偏好，不用等引擎下次启动。 */
    fun save(context: Context, methods: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_METHODS, methods)
            .apply()
        val level = levelOf(methods)
        HermesSettingsStore.setPermission(context, level)
        Thread {
            runCatching {
                val target = AndroidPermissionLevel.fromString(level)
                if (androidPermissionPreferences.getPreferredPermissionLevel() == target) return@runCatching
                kotlinx.coroutines.runBlocking {
                    androidPermissionPreferences.savePreferredPermissionLevel(target)
                }
            }
        }.start()
    }

    /** 不弹任何授权框的状态探测；root 需要用户点"授权"才会真正去请求。 */
    fun probe(context: Context): State = State(
        a11y = HermesAccessibilityService.isReady(),
        shizuku = probeShizuku(context),
        root = null
    )

    fun probeShizuku(context: Context): Shizuku = runCatching {
        when {
            !ShizukuAuthorizer.isShizukuInstalled(context) -> Shizuku.NOT_INSTALLED
            !ShizukuAuthorizer.isShizukuServiceRunning() -> Shizuku.NOT_RUNNING
            !ShizukuAuthorizer.hasShizukuPermission() -> Shizuku.NO_PERMISSION
            else -> Shizuku.GRANTED
        }
    }.getOrDefault(Shizuku.UNKNOWN)

    fun shizukuAppIntent(context: Context): android.content.Intent? {
        val candidates = listOf(
            "moe.shizuku.privileged.api",
            "com.android.shizuku",
            "moe.shizuku.manager"
        )
        val pm = context.packageManager
        for (pkg in candidates) {
            val intent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (intent != null) return intent
        }
        return null
    }

    /**
     * 向 root 管理器请求授权：执行 `su -c id`。没有 su 会直接失败，有的话由管理器弹框。
     * 会阻塞，必须在后台线程调用。
     */
    fun requestRoot(): Boolean = runCatching {
        val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor(60, TimeUnit.SECONDS)
        process.destroy()
        process.exitValue() == 0 && output.contains("uid=0")
    }.getOrDefault(false)
}
