package com.ai.assistance.operit.ui.hermes

import org.json.JSONObject

/** Maps raw tool names to the labels, icons and one-line descriptions the design shows. */
object HermesTools {

    data class Info(val label: String, val icon: String, val phrase: String)

    private val exact = mapOf(
        "bash" to Info("运行命令", "term", "执行了命令"),
        "read" to Info("读取文件", "file", "已读取文件"),
        "write" to Info("写入文件", "edit", "已写入文件"),
        "edit" to Info("修改文件", "edit", "已修改文件"),
        "glob" to Info("查找文件", "search", "已查找文件"),
        "grep" to Info("搜索内容", "search", "已搜索文件"),
        "ls" to Info("列出目录", "search", "已列出目录"),
        "web_search" to Info("搜索网页", "globe", "已搜索网页"),
        "web_fetch" to Info("读取网页", "globe", "已读取网页"),
        "subagent" to Info("创建子智能体", "users", "已协调子智能体"),
        "todo_write" to Info("更新待办", "list", "更新了待办"),
        "jobs" to Info("后台任务", "cpu", "用了后台任务"),
        "goal" to Info("设定目标", "target", "设定了目标"),
        "skill" to Info("加载技能", "book", "加载了技能"),
        "ask_user_question" to Info("提问", "hand", "提出了问题"),
        "exit_plan_mode" to Info("提交方案", "list", "提交了方案"),
        "compact" to Info("压缩上下文", "refresh", "压缩了上下文")
    )

    private val phone = mapOf(
        "tap" to "点按屏幕",
        "long_press" to "长按屏幕",
        "swipe" to "滑动屏幕",
        "press_key" to "按键",
        "type_text" to "输入文字",
        "get_page_info" to "读取屏幕",
        "capture_screenshot" to "截取屏幕",
        "start_app" to "打开应用",
        "list_installed_apps" to "查看已装应用",
        "get_current_app" to "查看当前应用",
        "get_notifications" to "读取通知",
        "send_notification" to "发送通知"
    )

    private fun leaf(name: String): String =
        name.substringAfterLast("__").substringAfterLast("/").substringAfterLast(":")

    fun info(name: String): Info {
        val key = leaf(name)
        exact[key]?.let { return it }
        phone[key]?.let { return Info(it, "hand", "操作了手机") }
        val low = name.lowercase()
        return when {
            low.contains("phone") || low.contains("tap") || low.contains("swipe") ->
                Info("操作手机", "hand", "操作了手机")
            low.contains("search") -> Info("搜索", "search", "已搜索")
            low.contains("subagent") || low.contains("task") -> Info("子智能体", "users", "已协调子智能体")
            low.contains("read") || low.contains("file") -> Info("读取文件", "file", "已读取文件")
            low.contains("write") || low.contains("edit") -> Info("修改文件", "edit", "已修改文件")
            low.contains("bash") || low.contains("shell") || low.contains("command") ->
                Info("运行命令", "term", "执行了命令")
            else -> Info(key.ifEmpty { "工具" }, "code", "调用了工具")
        }
    }

    fun label(name: String): String = info(name).label

    /** 一行说明：优先取参数里最像"在做什么"的字段。 */
    fun describe(name: String, args: Any?): String {
        val obj = args as? JSONObject ?: return ""
        val key = leaf(name)
        val pick = when (key) {
            "bash" -> "command"
            "read", "write", "edit", "ls" -> "file_path"
            "glob" -> "pattern"
            "grep" -> "query"
            "web_search" -> "query"
            "web_fetch" -> "url"
            "subagent" -> "description"
            "start_app" -> "package_name"
            "type_text" -> "text"
            else -> null
        }
        if (pick != null) {
            val v = obj.opt(pick)
            if (v is String && v.isNotBlank()) return oneLine(v)
        }
        for (k in listOf("file_path", "path", "command", "query", "pattern", "url", "description", "text", "target", "x", "y")) {
            val v = obj.opt(k)
            if (v is String && v.isNotBlank()) return oneLine(v)
        }
        val x = obj.opt("x")
        val y = obj.opt("y")
        if (x is Number && y is Number) return "($x, $y)"
        return ""
    }

    private fun oneLine(text: String): String {
        val flat = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        return if (flat.length > 80) flat.take(80) + "…" else flat
    }

    /** 分组标题：把这一组里的动作连成一句（"执行了命令，已读取文件"）。 */
    fun summary(names: List<String>, running: Boolean): String {
        if (names.isEmpty()) return if (running) "正在思考" else "已思考"
        val phrases = LinkedHashSet<String>()
        names.forEach { phrases.add(info(it).phrase) }
        val joined = phrases.joinToString("，")
        return if (running) "正在执行 · $joined" else joined
    }
}
