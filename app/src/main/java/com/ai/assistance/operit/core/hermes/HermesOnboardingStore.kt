package com.ai.assistance.operit.core.hermes

import android.content.Context

/**
 * 引导是否已完成。独立于协议/权限偏好的临时页面状态，杀掉进程再进来也能读到。
 * 只记录布尔值，不碰 Room。
 */
object HermesOnboardingStore {
    private const val PREFS = "hermes_onboarding"
    private const val KEY_DONE = "done"
    private const val KEY_KEY_SEEN = "key_seen"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDone(context: Context): Boolean = prefs(context).getBoolean(KEY_DONE, false)

    fun markDone(context: Context) {
        prefs(context).edit().putBoolean(KEY_DONE, true).apply()
    }

    /** 密钥页是否已经走过；没走过之前，每次进入对话前先停在密钥页。 */
    fun isKeySeen(context: Context): Boolean = prefs(context).getBoolean(KEY_KEY_SEEN, false)

    fun markKeySeen(context: Context) {
        prefs(context).edit().putBoolean(KEY_KEY_SEEN, true).apply()
    }
}
