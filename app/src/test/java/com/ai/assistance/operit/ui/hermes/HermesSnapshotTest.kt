package com.ai.assistance.operit.ui.hermes

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.ai.assistance.operit.core.plugins.node.HermesSessionClient
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 把 Hermes 的每个页面画成 PNG，存到 app/build/reports/hermes-snapshots/。
 *
 * 目的只有一个：让 App 的界面能被"看见"。没有这些图，界面只能照着设计稿的数值写，
 * 写完没人看过；有了这些图，才能和设计稿一屏一屏比。
 *
 * 画图走的是 App 自己的组件，不是另写一份预览。时间由测试时钟驱动，所以动画可以停在任意一帧。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    application = Application::class,
    sdk = [34],
    qualifiers = "w393dp-h851dp-440dpi"
)
class HermesSnapshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("build/reports/hermes-snapshots").apply { mkdirs() }

    /**
     * 测试环境没有中文字体，带一份开源的思源黑体。
     *
     * 注意别放在 test resources 的 `fonts/` 目录下：Robolectric 靠 classpath 上的 `fonts/` 找
     * 系统字体，我们这份一放进去会把它顶掉，结果整个字体配置读不到，Typeface 直接初始化失败。
     */
    private val font: FontFamily by lazy {
        val stream = javaClass.classLoader!!.getResourceAsStream("hermes/NotoSansSC-Regular.ttf")
        val file = File.createTempFile("hermes-shot-font", ".ttf")
        stream!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        FontFamily(Font(file, FontWeight.Normal, FontStyle.Normal))
    }

    @Before
    fun manualClock() {
        rule.mainClock.autoAdvance = false
    }

    @Composable
    private fun Root(content: @Composable () -> Unit) {
        val family = remember { font }
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0C0E))) {
            CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = family)) {
                content()
            }
        }
    }

    /**
     * 直接把窗口画到一张位图上。
     *
     * 不用 captureToImage()：它要等窗口自己重绘，而这里的时钟是手动推进的，
     * 重绘永远等不到，只会超时。view.draw 不依赖时钟，画出来的就是当前这一帧。
     */
    private fun capture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val metrics = rule.activity.resources.displayMetrics
            view.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File(outDir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("没画出 $name", file.length() > 0)
    }

    private fun step(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performClick()
        step(450)
    }

    private fun tapDescription(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        step(450)
    }

    private fun settings() = HermesSettingsState(
        apiKey = "",
        model = "deepseek-flash",
        permission = "ACCESSIBILITY",
        mode = "danger-full-access"
    )

    private fun conversation(chat: HermesChat) {
        chat.say("帮我把下载目录里的图片按日期整理一下")
        chat.onEvent(JSONObject("""{"type":"assistant/attempt"}"""))
        chat.onDelta("reasoning", "先看看下载目录里有什么，再决定怎么分文件夹。")
        chat.onEvent(
            JSONObject(
                """{"type":"tool/call","data":{"callId":"c1","name":"bash",
                   "arguments":{"command":"ls -la /sdcard/Download"}}}"""
            )
        )
        chat.onEvent(
            JSONObject(
                """{"type":"tool/result","data":{"toolCallId":"c1",
                   "message":{"content":[{"type":"text","text":"IMG_0001.jpg\nIMG_0002.jpg\nIMG_0003.jpg"}]}}}"""
            )
        )
        chat.onEvent(
            JSONObject(
                """{"type":"tool/call","data":{"callId":"c2","name":"read",
                   "arguments":{"file_path":"/sdcard/Download/IMG_0001.jpg"}}}"""
            )
        )
        chat.onEvent(
            JSONObject(
                """{"type":"tool/result","data":{"toolCallId":"c2",
                   "message":{"content":[{"type":"text","text":"已读取图片"}]}}}"""
            )
        )
        chat.onDelta("text", "已经按日期整理好了：12 张图片分成了 3 个文件夹。\n\n")
        chat.onDelta("text", "如果有重复的，我可以再帮你去重。")
        chat.onEvent(JSONObject("""{"type":"turn/end","data":{"reason":{"kind":"completed"}}}"""))
        val notify = HermesSessionClient.listener
        notify?.invoke(
            "subagent.started",
            JSONObject("""{"parentSessionId":"hermes-shot","childSessionId":"child-1"}""")
        )
        chat.onEvent(
            JSONObject(
                """{"type":"subagent/catalog","data":{"childId":"child-1","mode":"local",
                   "label":"整理重复图片"}}"""
            )
        )
        notify?.invoke(
            "subagent.finished",
            JSONObject(
                """{"parentSessionId":"hermes-shot","childSessionId":"child-1","status":"ok",
                   "stopReason":"completed"}"""
            )
        )
    }

    @Test
    fun splash() {
        rule.setContent {
            Root {
                HermesSplash(landing = Offset(34f, 60f), landingWidth = 26f, onFinished = {})
            }
        }
        val stops = listOf(200L, 500L, 400L, 400L, 400L, 400L, 300L, 300L, 300L, 300L)
        var at = 0L
        stops.forEachIndexed { i, delta ->
            at += delta
            step(delta)
            capture("01-splash-" + at.toString().padStart(4, '0'))
        }
    }

    @Test
    fun onboarding() {
        rule.setContent { Root { HermesOnboardingScreen(resumeTick = 0, onDone = {}) } }
        step(300)
        capture("02-onboard-1-access")
        tap("继续")
        capture("03-onboard-2-permission")
        tap("继续")
        capture("04-onboard-3-legal")
    }

    @Test
    fun keyScreen() {
        rule.setContent { Root { HermesKeyScreen(initialKey = "", onEnter = {}) } }
        step(300)
        capture("05-key-empty")
    }

    @Test
    fun keyScreenFilled() {
        rule.setContent {
            Root { HermesKeyScreen(initialKey = "sk-1234567890abcdefghijklmn", onEnter = {}) }
        }
        step(300)
        capture("06-key-filled")
    }

    @Test
    fun chatHome() {
        val chat = HermesChat("hermes-shot")
        rule.setContent {
            Root {
                HermesMainScreen(
                    chat = chat,
                    engineAlive = true,
                    channelReady = true,
                    settings = settings(),
                    resumeTick = 0,
                    enterTick = 1,
                    onSaveKey = {},
                    onSaveModel = {},
                    onSaveBaseUrl = {},
                    onSaveMode = {},
                    onSaveEffort = {},
                    onSaveMaxTokens = {},
                    onRestart = {}
                )
            }
        }
        step(300)
        capture("07-home-gather-0300")
        step(700)
        capture("08-home-gather-1000")
        step(700)
        capture("09-home-solid-1700")
        step(900)
        capture("10-home-icon-2600")
    }

    @Test
    fun chatConversation() {
        val chat = HermesChat("hermes-shot")
        conversation(chat)
        rule.setContent {
            Root {
                HermesMainScreen(
                    chat = chat,
                    engineAlive = true,
                    channelReady = true,
                    settings = settings(),
                    resumeTick = 0,
                    enterTick = 0,
                    onSaveKey = {},
                    onSaveModel = {},
                    onSaveBaseUrl = {},
                    onSaveMode = {},
                    onSaveEffort = {},
                    onSaveMaxTokens = {},
                    onRestart = {}
                )
            }
        }
        step(400)
        capture("11-chat-messages")
        tap("轨迹")
        capture("12-chat-trajectory")
        tap("对话")
    }

    @Test
    fun chatPanels() {
        val chat = HermesChat("hermes-shot")
        conversation(chat)
        rule.setContent {
            Root {
                HermesMainScreen(
                    chat = chat,
                    engineAlive = true,
                    channelReady = true,
                    settings = settings(),
                    resumeTick = 0,
                    enterTick = 0,
                    onSaveKey = {},
                    onSaveModel = {},
                    onSaveBaseUrl = {},
                    onSaveMode = {},
                    onSaveEffort = {},
                    onSaveMaxTokens = {},
                    onRestart = {}
                )
            }
        }
        step(400)
        tap("完全访问")
        capture("13-sheet-mode")
        tapDescription("关闭")
        tapDescription("模型")
        capture("14-sheet-model")
        tapDescription("关闭")
        tapDescription("更多")
        capture("15-sheet-more")
        tapDescription("关闭")
        tapDescription("菜单")
        capture("16-drawer")
        tap("权限")
        capture("17-page-permission")
        tapDescription("返回")
        tapDescription("菜单")
        tap("设置")
        capture("18-page-settings")
        tapDescription("返回")
        tapDescription("菜单")
        tap("插件")
        capture("19-page-plugin")
        tapDescription("返回")
        tapDescription("菜单")
        tap("关于")
        capture("20-page-about")
        tapDescription("返回")
        tapDescription("子智能体")
        capture("21-status-panel")
    }
}
