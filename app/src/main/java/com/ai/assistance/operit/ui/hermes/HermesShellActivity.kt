package com.ai.assistance.operit.ui.hermes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.ai.assistance.operit.core.application.OperitApplication
import com.ai.assistance.operit.core.hermes.HermesNotifier
import com.ai.assistance.operit.core.hermes.HermesOnboardingStore
import com.ai.assistance.operit.core.plugins.node.HermesConfig
import com.ai.assistance.operit.core.plugins.node.HermesEngine
import com.ai.assistance.operit.core.plugins.node.HermesNodeRuntime
import com.ai.assistance.operit.core.plugins.node.HermesSessionClient
import com.ai.assistance.operit.core.plugins.node.HermesSettingsStore
import com.ai.assistance.operit.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HermesShellActivity : ComponentActivity() {

    private val chat = HermesChat("hermes-main")

    private var engineAlive by mutableStateOf(false)
    private var channelReady by mutableStateOf(false)
    private var settings by mutableStateOf(
        HermesSettingsState(apiKey = "", model = "", permission = "STANDARD", mode = "danger-full-access")
    )

    /** 0 引导 · 1 密钥 · 2 主界面 */
    private var stage by mutableStateOf(0)

    /** 每次回到前台加一，权限状态据此刷新。 */
    private var resumeTick by mutableIntStateOf(0)

    private var splashDone by mutableStateOf(false)

    /** 开机动画播完后加一，对话页的入场动画从这时开始。 */
    private var enterTick by mutableIntStateOf(0)

    private var foreground by mutableStateOf(false)

    private val askNotification = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        settings = readSettings()

        stage = when {
            !HermesOnboardingStore.isDone(this) -> 0
            !HermesOnboardingStore.isKeySeen(this) -> 1
            else -> 2
        }

        chat.onTurnEnd = { reason ->
            if (!foreground) HermesNotifier.turnDone(this, reason)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { askNotification.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }

        AppLogger.i(TAG, "Hermes 外壳启动")

        setContent {
            LaunchedEffect(Unit) {
                while (true) {
                    engineAlive = HermesEngine.isRunning()
                    channelReady = HermesSessionClient.isReady()
                    delay(700)
                }
            }

            when (stage) {
                0 -> HermesOnboardingScreen(
                    resumeTick = resumeTick,
                    onDone = {
                        settings = readSettings()
                        stage = 1
                    }
                )

                1 -> HermesKeyScreen(
                    initialKey = settings.apiKey,
                    onEnter = { key ->
                        HermesSettingsStore.setKey(this, key)
                        HermesOnboardingStore.markKeySeen(this)
                        settings = readSettings()
                        stage = 2
                    }
                )

                else -> HermesMainScreen(
                    chat = chat,
                    engineAlive = engineAlive,
                    channelReady = channelReady,
                    settings = settings,
                    resumeTick = resumeTick,
                    enterTick = enterTick,
                    onSaveKey = { k ->
                        HermesSettingsStore.setKey(this, k)
                        settings = readSettings()
                    },
                    onSaveModel = { m ->
                        HermesSettingsStore.setModel(this, m)
                        settings = readSettings()
                    },
                    onSaveBaseUrl = { u ->
                        HermesSettingsStore.setBaseUrl(this, u)
                        settings = readSettings()
                    },
                    onSaveMode = { m ->
                        HermesSettingsStore.setMode(this, m)
                        settings = readSettings()
                    },
                    onSaveEffort = { e ->
                        HermesSettingsStore.setEffort(this, e)
                        settings = readSettings()
                    },
                    onSaveMaxTokens = { n ->
                        HermesSettingsStore.setMaxTokens(this, n)
                        settings = readSettings()
                    },
                    onRestart = { restartEngine() }
                )
            }

            if (!splashDone) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
                    .asPaddingValues().calculateTopPadding()
                val (center, onChat) = if (stage == 0) {
                    HermesOnboardingLayout.markCenterX to HermesOnboardingLayout.markCenterY
                } else {
                    HermesChatLayout.markCenterX to HermesChatLayout.markCenterY
                }
                val landing = with(density) {
                    androidx.compose.ui.geometry.Offset(
                        center.toPx(),
                        statusTop.toPx() + onChat.toPx()
                    )
                }
                HermesSplash(
                    landing = landing,
                    landingWidth = with(density) { HermesMark.width.toPx() },
                    onFinished = {
                        splashDone = true
                        enterTick += 1
                    }
                )
            }
        }

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    (application as OperitApplication).initializeMainApplication()
                }
            } catch (t: Throwable) {
                AppLogger.e(TAG, "基础初始化失败", t)
            }
            HermesNodeRuntime.startAsync(this@HermesShellActivity)
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        resumeTick += 1
        HermesNotifier.clear(this)
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    private fun readSettings(): HermesSettingsState {
        val v = HermesConfig.load(this)
        return HermesSettingsState(
            apiKey = v.apiKey,
            model = v.model,
            permission = v.androidPermission.ifEmpty { "STANDARD" },
            mode = v.dshMode.ifEmpty { "danger-full-access" },
            baseUrl = v.baseUrl,
            reasoningEffort = v.reasoningEffort,
            maxTokens = v.maxTokens
        )
    }

    private fun restartEngine() {
        AppLogger.i(TAG, "手动重启引擎")
        chat.note("正在重启引擎…")
        HermesSessionClient.detach()
        HermesEngine.restart(this)
    }

    companion object {
        private const val TAG = "HermesShell"
    }
}
