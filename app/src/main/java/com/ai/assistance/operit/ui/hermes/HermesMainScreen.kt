package com.ai.assistance.operit.ui.hermes

import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.hermes.HermesAccess
import com.ai.assistance.operit.core.plugins.node.HermesAttachment
import com.ai.assistance.operit.core.plugins.node.HermesModeStore
import com.ai.assistance.operit.core.plugins.node.HermesPluginStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val P = HermesTokens.Palette
private val Mono = FontFamily.Monospace

enum class HermesPage(val title: String, val icon: String) {
    Chat("对话", "chat"),
    New("新对话", "plus"),
    Plugin("插件", "layers"),
    Settings("设置", "sliders"),
    Permission("权限", "shield"),
    About("关于", "info")
}

/** 对话页左上角图标的位置：开机动画最后落在这里。 */
object HermesChatLayout {
    val markCenterX = 22.dp
    val markCenterY = 24.dp
}

@Composable
fun HermesMainScreen(
    chat: HermesChat,
    engineAlive: Boolean,
    channelReady: Boolean,
    settings: HermesSettingsState,
    resumeTick: Int,
    /** 开机动画交棒后加一；入场动画（扫光、点阵汇聚）从这一刻才开始。 */
    enterTick: Int,
    onSaveKey: (String) -> Unit,
    onSaveModel: (String) -> Unit,
    onSaveBaseUrl: (String) -> Unit,
    onSaveMode: (String) -> Unit,
    onSaveEffort: (String) -> Unit,
    onSaveMaxTokens: (Int) -> Unit,
    onRestart: () -> Unit
) {
    var page by remember { mutableStateOf(HermesPage.Chat) }
    var tab by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var drawerOpen by remember { mutableStateOf(false) }
    var statusOpen by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("") }
    val sweep = remember { Animatable(2f) }

    LaunchedEffect(enterTick) {
        if (enterTick > 0) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(1500))
            sweep.snapTo(2f)
        }
    }

    val title = if (page == HermesPage.Chat) chat.title.ifEmpty { "Hermes" } else page.title

    Box(Modifier.fillMaxSize().background(P.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            // ── 顶栏 ──
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .offset(x = (-4).dp)
                        .clickable { if (page == HermesPage.Chat) drawerOpen = true else page = HermesPage.Chat },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.hermes_glyph),
                        contentDescription = if (page == HermesPage.Chat) "菜单" else "返回",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(HermesMark.width, HermesMark.height)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = P.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (page == HermesPage.Chat) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { sheet = "mode" }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HermesIcon("sliders", P.textSecondary, size = 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = HermesModeStore.titleOf(settings.mode),
                            color = P.textSecondary,
                            fontSize = 12.5.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        HermesIcon("down", P.textFaint, size = 13.dp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { sheet = "files" }
                            .semantics { contentDescription = "工作区" },
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon("folder", P.textSecondary, size = 20.dp)
                    }
                }
            }

            // ── 子栏：对话 / 轨迹 · 子智能体入口 ──
            if (page == HermesPage.Chat) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubTab("对话", tab == 0) { tab = 0 }
                    Spacer(Modifier.width(16.dp))
                    SubTab("轨迹", tab == 1) { tab = 1 }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { statusOpen = true }
                            .semantics { contentDescription = "子智能体" }
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${chat.subagentCount} 个子智能体",
                            color = P.textSecondary,
                            fontSize = 12.5.sp
                        )
                        Spacer(Modifier.width(5.dp))
                        HermesIcon("down", P.textFaint, size = 13.dp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
            }

            // ── 正文 ──
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    HermesPage.Chat, HermesPage.New -> {
                        if (tab == 1) {
                            HermesTrajectory(chat)
                        } else if (chat.items.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HermesHomeMark(replayKey = enterTick to chat.sessionId)
                                Spacer(Modifier.height(34.dp))
                                HermesComposer(
                                    chat = chat,
                                    draft = draft,
                                    enabled = channelReady,
                                    sweep = sweep.value,
                                    onDraftChange = { draft = it },
                                    onSend = {
                                        val text = draft
                                        draft = ""
                                        chat.send(text)
                                    },
                                    onStop = { chat.cancel() },
                                    onMode = { sheet = "mode" },
                                    onFiles = { sheet = "files" },
                                    onModel = { sheet = "model" },
                                    onMore = { sheet = "more" },
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                HermesMessageList(chat, Modifier.weight(1f))
                                HermesComposer(
                                    chat = chat,
                                    draft = draft,
                                    enabled = channelReady,
                                    sweep = sweep.value,
                                    onDraftChange = { draft = it },
                                    onSend = {
                                        val text = draft
                                        draft = ""
                                        chat.send(text)
                                    },
                                    onStop = { chat.cancel() },
                                    onMode = { sheet = "mode" },
                                    onFiles = { sheet = "files" },
                                    onModel = { sheet = "model" },
                                    onMore = { sheet = "more" },
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    HermesPage.Plugin -> HermesPluginHost(engineAlive, onRestart)
                    HermesPage.Settings -> HermesSettingsScreen(
                        state = settings,
                        engineAlive = engineAlive,
                        onSaveKey = onSaveKey,
                        onSaveModel = onSaveModel,
                        onSaveBaseUrl = onSaveBaseUrl,
                        onSaveEffort = onSaveEffort,
                        onSaveMaxTokens = onSaveMaxTokens,
                        onRestart = onRestart
                    )

                    HermesPage.Permission -> HermesPermissionPage(resumeTick)
                    HermesPage.About -> HermesAboutScreen()
                }

                if (statusOpen) {
                    HermesStatusPanel(chat, onClose = { statusOpen = false })
                }
            }
        }

        if (drawerOpen) {
            HermesDrawer(
                current = page,
                engineAlive = engineAlive,
                running = chat.subagents.count { it.running },
                onPick = { picked ->
                    drawerOpen = false
                    if (picked == HermesPage.New) {
                        chat.reset()
                        page = HermesPage.Chat
                        tab = 0
                        draft = ""
                    } else {
                        page = picked
                    }
                },
                onClose = { drawerOpen = false }
            )
        }

        when (sheet) {
            "mode" -> HermesSheet("模式", { sheet = "" }) {
                HermesModeSheet(settings.mode, onSaveMode, onRestart)
            }

            "model" -> HermesSheet("模型", { sheet = "" }) {
                HermesModelSheet(settings.model, onSaveModel, onRestart)
            }

            "files" -> HermesSheet("工作区", { sheet = "" }) {
                HermesFilesSheet()
            }

            "more" -> HermesSheet("更多", { sheet = "" }) {
                SheetRow("plus", "新对话", "清空当前对话，换一段新的") {
                    sheet = ""
                    chat.reset()
                    draft = ""
                    tab = 0
                }
                Spacer(Modifier.height(8.dp))
                SheetRow("refresh", "重启引擎", "改了模式、模型或插件之后用") {
                    sheet = ""
                    onRestart()
                }
            }
        }
    }
}

@Composable
private fun SubTab(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.height(34.dp).clickable { onClick() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Text(
            text = label,
            color = if (on) P.text else P.textMuted,
            fontSize = 13.5.sp,
            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.padding(bottom = 9.dp)
        )
        if (on) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .width(18.dp)
                    .height(1.5.dp)
                    .clip(CircleShape)
                    .background(P.primary)
            )
        }
    }
}

/* ───────── 输入框 ───────── */

@Composable
private fun HermesComposer(
    chat: HermesChat,
    draft: String,
    enabled: Boolean,
    sweep: Float,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMode: () -> Unit,
    onFiles: () -> Unit,
    onModel: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val images = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/png"
            if (!mime.startsWith("image/")) return@runCatching
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
            if (bytes.size > 6 * 1024 * 1024) return@runCatching
            chat.attach(HermesAttachment(uri.toString(), mime, bytes))
        }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val name = runCatching {
                        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (i >= 0 && c.moveToFirst()) c.getString(i) else null
                        }
                    }.getOrNull() ?: "file-" + System.currentTimeMillis()
                    val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    val dir = File(File(context.filesDir, "hermes/workspace"), "uploads").apply { mkdirs() }
                    val dst = File(dir, safe)
                    context.contentResolver.openInputStream(uri)?.use { input -> dst.outputStream().use { input.copyTo(it) } }
                    HermesChat.FileNote(safe, "uploads/$safe", dst.length())
                }.getOrNull()
            }
            if (saved != null) chat.attachFile(saved)
        }
    }

    val pending = chat.attachments
    val pendingFiles = chat.pendingFiles
    val canSend = enabled && (draft.isNotBlank() || pending.isNotEmpty() || pendingFiles.isNotEmpty())

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 12.dp)
    ) {
        HermesGlassInput(modifier = Modifier.fillMaxWidth(), radius = 22.dp, sweep = sweep) {
            Column(Modifier.fillMaxWidth()) {
                if (pending.isNotEmpty() || pendingFiles.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pending.forEach { a ->
                            Box {
                                AsyncImage(
                                    model = a.path,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .background(P.bg, CircleShape)
                                        .clickable { chat.detach(a) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    HermesIcon("x", P.textSecondary, size = 11.dp)
                                }
                            }
                        }
                        pendingFiles.forEach { f ->
                            Row(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(P.panel3)
                                    .clickable { chat.detachFile(f) }
                                    .padding(start = 9.dp, end = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HermesIcon("clip", P.textSecondary, size = 14.dp)
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = f.name,
                                    color = P.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                HermesIcon("x", P.textFaint, size = 11.dp)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = if (enabled) "说点什么" else "等引擎就绪",
                            color = P.textFaint,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        enabled = enabled,
                        textStyle = TextStyle(color = P.text, fontSize = 15.sp, lineHeight = 22.sp),
                        cursorBrush = SolidColor(P.primary),
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolButton("plus", "添加图片", enabled && !chat.busy) { images.launch("image/*") }
                    ToolButton("shield", "权限", true, onMode)
                    ToolButton("clip", "添加文件", enabled && !chat.busy) { files.launch("*/*") }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onModel() }
                            .semantics { contentDescription = "模型" }
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HermesIcon("db", P.textSecondary, size = 19.dp)
                        HermesIcon("down", P.textFaint, size = 13.dp)
                    }
                    ToolButton("more", "更多", true, onMore)
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    chat.busy -> Color.White.copy(alpha = 0.12f)
                                    canSend -> P.primary
                                    else -> Color.White.copy(alpha = 0.08f)
                                }
                            )
                            .clickable(enabled = chat.busy || canSend) {
                                if (chat.busy) onStop() else onSend()
                            }
                            .semantics { contentDescription = if (chat.busy) "停止" else "发送" },
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon(
                            name = if (chat.busy) "stop" else "up",
                            tint = when {
                                chat.busy -> P.text
                                canSend -> Color.White
                                else -> P.textMuted
                            },
                            size = 18.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        HermesIcon(icon, if (enabled) P.textSecondary else P.textFaint, size = 19.dp)
    }
}

/* ───────── 抽屉 ───────── */

@Composable
private fun HermesDrawer(
    current: HermesPage,
    engineAlive: Boolean,
    running: Int,
    onPick: (HermesPage) -> Unit,
    onClose: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClose() }
                .semantics { contentDescription = "关闭" }
        )
        AnimatedVisibility(
            visible = true,
            enter = slideInHorizontally(tween(260, easing = HermesTokens.Motion.out)) { -it } + fadeIn(tween(200)),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Column(
                modifier = Modifier
                    .width(276.dp)
                    .fillMaxHeight()
                    .background(P.bgGlow)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.hermes_glyph),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(HermesMark.width, HermesMark.height)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "HERMES",
                            color = P.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "0.3.0 · DSHA 0.2.0-rc.2",
                            color = P.textMuted,
                            fontSize = 11.sp,
                            fontFamily = Mono
                        )
                    }
                    Box(
                        modifier = Modifier.size(32.dp).clickable { onClose() },
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon("x", P.textSecondary, size = 18.dp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
                Spacer(Modifier.height(10.dp))

                listOf(HermesPage.Chat, HermesPage.New, HermesPage.Plugin).forEach { entry ->
                    DrawerRow(entry, entry == current, onPick)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "设置与支持",
                    color = P.textFaint,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
                )
                listOf(HermesPage.Settings, HermesPage.Permission, HermesPage.About).forEach { entry ->
                    DrawerRow(entry, entry == current, onPick)
                }

                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(if (engineAlive) P.success else P.textFaint, CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (engineAlive) "内核运行中 · $running 个任务" else "内核未启动",
                        color = P.textMuted,
                        fontSize = 11.5.sp,
                        fontFamily = Mono
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerRow(entry: HermesPage, on: Boolean, onPick: (HermesPage) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) P.blueWash else Color.Transparent)
            .clickable { onPick(entry) }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(entry.icon, if (on) P.primaryHi else P.textSecondary, size = 18.dp)
        Spacer(Modifier.width(11.dp))
        Text(
            text = entry.title,
            color = if (on) P.text else P.textSecondary,
            fontSize = 14.sp,
            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal
        )
    }
}

/* ───────── 状态面板 ───────── */

@Composable
private fun HermesStatusPanel(chat: HermesChat, onClose: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val running = chat.subagents.filter { it.running }
    val finished = chat.subagents.filter { !it.running }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 10.dp)
                .width(268.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(P.panel2)
                .border(1.dp, P.line2, RoundedCornerShape(16.dp))
                .padding(6.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            if (chat.subagents.isEmpty()) {
                Text(
                    text = "暂无运行中的任务",
                    color = P.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                Text(
                    text = "子智能体 · ${running.size} 运行中",
                    color = P.textFaint,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 4.dp)
                )
                running.forEach { a ->
                    StatusRow(a.label, a.action + " · " + elapsed(now - a.startedAt), if (a.running) P.primary else P.success)
                }
                if (finished.isNotEmpty()) {
                    Text(
                        text = "已完成 · ${finished.size}",
                        color = P.textFaint,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 4.dp)
                    )
                    finished.forEach { a ->
                        StatusRow(
                            a.label,
                            a.action + " · " + elapsed((a.endedAt - a.startedAt).coerceAtLeast(0L)),
                            if (a.failed) P.danger else P.success
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(name: String, sub: String, dot: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).background(dot, CircleShape))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = name, color = P.text, fontSize = 12.5.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                color = P.textFaint,
                fontSize = 11.sp,
                fontFamily = Mono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun elapsed(ms: Long): String {
    val s = ms / 1000
    return when {
        s < 60 -> "$s 秒"
        s < 3600 -> "${s / 60} 分 ${s % 60} 秒"
        else -> "${s / 3600} 小时 ${(s % 3600) / 60} 分"
    }
}

/* ───────── 底部面板 ───────── */

@Composable
private fun HermesSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(P.panel2)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(P.line3)
            )
            Spacer(Modifier.height(14.dp))
            Text(text = title, color = P.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SheetRow(icon: String, title: String, desc: String, selected: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) P.blueWash else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(icon, if (selected) P.primaryHi else P.textSecondary, size = 18.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) P.text else P.textSecondary,
                fontSize = 14.5.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            )
            Spacer(Modifier.height(2.dp))
            Text(text = desc, color = P.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (selected) HermesIcon("check", P.primaryHi, size = 15.dp, stroke = 1.7f)
    }
}

@Composable
private fun HermesModeSheet(mode: String, onSaveMode: (String) -> Unit, onRestart: () -> Unit) {
    val context = LocalContext.current
    var current by remember(mode) { mutableStateOf(mode) }
    Text(
        text = "模式决定 AI 能做到哪一步。切换后需要重启引擎才生效。",
        color = P.textMuted,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    )
    Spacer(Modifier.height(8.dp))
    HermesModeStore.MODES.forEach { m ->
        SheetRow(modeIcon(m.id), m.title, m.desc, m.id == current) {
            if (m.id != current) {
                HermesModeStore.set(context, m.id)
                onSaveMode(m.id)
                current = m.id
                onRestart()
            }
        }
    }
}

private fun modeIcon(id: String): String = when (id) {
    HermesModeStore.PLAN -> "sparkle"
    HermesModeStore.READ_ONLY -> "eye"
    HermesModeStore.WORKSPACE_WRITE -> "edit"
    else -> "shield"
}

@Composable
private fun HermesModelSheet(model: String, onSaveModel: (String) -> Unit, onRestart: () -> Unit) {
    var current by remember { mutableStateOf(model) }
    Text(
        text = "切换后需要重启引擎才生效。",
        color = P.textMuted,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    )
    Spacer(Modifier.height(8.dp))
    listOf(
        "deepseek-flash" to "快、便宜",
        "deepseek-v4-pro" to "更强、更贵"
    ).forEach { (id, desc) ->
        SheetRow("cpu", id, desc, id == current) {
            if (id != current) {
                onSaveModel(id)
                current = id
                onRestart()
            }
        }
    }
}

@Composable
private fun HermesFilesSheet() {
    val context = LocalContext.current
    val root = remember { File(context.filesDir, "hermes/workspace") }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(Unit) {
        files = withContext(Dispatchers.IO) {
            root.walkTopDown().maxDepth(3).filter { it.isFile }.toList().sortedByDescending { it.lastModified() }.take(60)
        }
    }
    Text(
        text = "AI 读写文件的地方。点一下用系统应用打开。",
        color = P.textMuted,
        fontSize = 12.5.sp,
        lineHeight = 19.sp
    )
    Spacer(Modifier.height(8.dp))
    if (files.isEmpty()) {
        Text(text = "这里还没有文件", color = P.textMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp))
    } else {
        LazyColumn(Modifier.heightIn(max = 360.dp)) {
            items(files, key = { it.absolutePath }) { file ->
                SheetRow("doc", file.name, relative(file, root)) {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                        val mime = MimeTypeMap.getSingleton()
                            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        )
                    }
                }
            }
        }
    }
}

private fun relative(file: File, root: File): String =
    runCatching { file.relativeTo(root).path }.getOrDefault(file.name)

/* ───────── 权限页 ───────── */

@Composable
private fun HermesPermissionPage(resumeTick: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked = remember { mutableStateListOf<String>().apply { addAll(HermesAccess.load(context)) } }
    var a11y by remember { mutableStateOf(false) }
    var shizuku by remember { mutableStateOf(HermesAccess.Shizuku.UNKNOWN) }
    var rootGranted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf("") }
    var rootNote by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            val state = withContext(Dispatchers.IO) { HermesAccess.probe(context) }
            a11y = state.a11y
            shizuku = state.shizuku
        }
    }

    LaunchedEffect(resumeTick) { refresh() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text(text = "设备权限", color = P.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(9.dp))
        Text(
            text = "勾选你已经具备的方式。授权状态在回到本应用后自动更新。",
            color = P.textSecondary,
            fontSize = 13.sp,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(20.dp))
        HermesAccessRow("01", "无障碍服务", "读取屏幕内容，执行点击、滑动与输入", HermesAccess.A11Y in picked, true) {
            picked.toggle(HermesAccess.A11Y)
            HermesAccess.save(context, picked.toSet())
        }
        HermesAccessRow("02", "Shizuku", "免 root 的系统级权限，需已安装并启动 Shizuku", HermesAccess.SHIZUKU in picked) {
            picked.toggle(HermesAccess.SHIZUKU)
            HermesAccess.save(context, picked.toSet())
        }
        HermesAccessRow("03", "Root", "通过 su 授权，能力最全，需设备已 root", HermesAccess.ROOT in picked) {
            picked.toggle(HermesAccess.ROOT)
            HermesAccess.save(context, picked.toSet())
        }
        Spacer(Modifier.height(22.dp))
        HermesPermissionRows(
            a11y = a11y,
            shizuku = shizuku,
            root = rootGranted,
            rootNote = rootNote,
            busy = busy,
            onOpenAccessibility = {
                runCatching {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onShizuku = {
                when (shizuku) {
                    HermesAccess.Shizuku.NO_PERMISSION -> {
                        busy = "shizuku"
                        com.ai.assistance.operit.core.tools.system.ShizukuAuthorizer.requestShizukuPermission {
                            scope.launch {
                                shizuku = withContext(Dispatchers.IO) { HermesAccess.probeShizuku(context) }
                                busy = ""
                            }
                        }
                    }

                    HermesAccess.Shizuku.NOT_RUNNING -> {
                        runCatching { HermesAccess.shizukuAppIntent(context) }
                            .getOrNull()
                            ?.let { runCatching { context.startActivity(it) } }
                        refresh()
                    }

                    else -> refresh()
                }
            },
            onRoot = {
                busy = "root"
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { HermesAccess.requestRoot() }
                    rootGranted = ok
                    rootNote = if (ok) "" else "未获得 root 授权"
                    busy = ""
                }
            }
        )
        Spacer(Modifier.height(30.dp))
    }
}

/* ───────── 插件页 ───────── */

@Composable
private fun HermesPluginHost(engineRunning: Boolean, onRestart: () -> Unit) {
    val context = LocalContext.current
    var plugins by remember { mutableStateOf(HermesPluginStore.list(context)) }
    Box(Modifier.fillMaxSize()) {
        HermesPluginScreen(
            plugins = plugins,
            engineRunning = engineRunning,
            onToggle = { name, on ->
                HermesPluginStore.setEnabled(context, name, on)
                plugins = HermesPluginStore.list(context)
            },
            onRestart = onRestart
        )
    }
}
