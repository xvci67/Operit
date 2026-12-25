package com.ai.assistance.operit.ui.hermes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.plugins.node.HermesAttachment
import com.ai.assistance.operit.core.plugins.node.HermesModeStore
import com.ai.assistance.operit.core.plugins.node.HermesPluginStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HermesPage(val title: String) {
    Chat("对话"),
    Mode("模式"),
    Plugin("插件"),
    Settings("设置"),
    Manual("使用手册"),
    About("关于")
}

@Composable
fun HermesMainScreen(
    chat: HermesChat,
    engineAlive: Boolean,
    channelReady: Boolean,
    settings: HermesSettingsState,
    onSaveKey: (String) -> Unit,
    onSaveModel: (String) -> Unit,
    onSaveBaseUrl: (String) -> Unit,
    onSavePermission: (String) -> Unit,
    onSaveMode: (String) -> Unit,
    onSaveEffort: (String) -> Unit,
    onSaveMaxTokens: (Int) -> Unit,
    onRestart: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val c = HermesTokens.colors(dark)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(HermesPage.Chat) }
    var draft by remember { mutableStateOf("") }

    ModalNavigationDrawer(
        drawerState = drawer,
        scrimColor = c.bgDeep.copy(alpha = 0.72f),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.bgDeep,
                drawerContentColor = c.text,
                modifier = Modifier.width(272.dp)
            ) {
                HermesDrawer(
                    current = page,
                    c = c,
                    onPick = { picked ->
                        page = picked
                        scope.launch { drawer.close() }
                    }
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            HermesTopBar(
                title = page.title,
                engineAlive = engineAlive,
                channelReady = channelReady,
                busy = chat.busy,
                c = c,
                onMenu = { scope.launch { drawer.open() } }
            )

            when (page) {
                HermesPage.Chat -> {
                    Box(modifier = Modifier.weight(1f)) {
                        if (chat.items.isEmpty()) {
                            HermesIdle(channelReady = channelReady, c = c)
                        } else {
                            HermesMessageList(chat = chat, c = c, typing = draft.isNotEmpty())
                        }
                    }
                    HermesComposer(
                        chat = chat,
                        draft = draft,
                        busy = chat.busy,
                        enabled = channelReady,
                        c = c,
                        onDraftChange = { draft = it },
                        onSend = {
                            val text = draft
                            draft = ""
                            chat.send(text)
                        },
                        onStop = { chat.cancel() }
                    )
                }

                HermesPage.Mode -> HermesModeHost(
                    c = c,
                    engineRunning = engineAlive,
                    onApply = onRestart,
                    modifier = Modifier.weight(1f)
                )

                HermesPage.Plugin -> HermesPluginHost(
                    c = c,
                    engineRunning = engineAlive,
                    onRestart = onRestart,
                    modifier = Modifier.weight(1f)
                )

                HermesPage.Settings -> HermesSettingsScreen(
                    state = settings,
                    engineAlive = engineAlive,
                    onSaveKey = onSaveKey,
                    onSaveModel = onSaveModel,
                    onSaveBaseUrl = onSaveBaseUrl,
                    onSavePermission = onSavePermission,
                    onSaveMode = onSaveMode,
                    onSaveEffort = onSaveEffort,
                    onSaveMaxTokens = onSaveMaxTokens,
                    onRestart = onRestart,
                    onBack = { page = HermesPage.Chat },
                    modifier = Modifier.weight(1f)
                )

                HermesPage.Manual -> HermesManualScreen(c = c, modifier = Modifier.weight(1f))

                HermesPage.About -> HermesAboutScreen(c = c, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HermesDrawer(
    current: HermesPage,
    c: HermesTokens.Colors,
    onPick: (HermesPage) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.whale_alpha),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("Hermes", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(26.dp))

        HermesPage.entries.forEach { entry ->
            val on = entry == current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) c.primaryDeep else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onPick(entry) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.title,
                    color = if (on) c.text else c.textSecondary,
                    fontSize = 14.5.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun HermesTopBar(
    title: String,
    engineAlive: Boolean,
    channelReady: Boolean,
    busy: Boolean,
    c: HermesTokens.Colors,
    onMenu: () -> Unit
) {
    val dot = when {
        channelReady -> c.success
        engineAlive -> c.primary
        else -> c.danger
    }
    val label = when {
        channelReady -> if (busy) "运行中" else "就绪"
        engineAlive -> "启动中"
        else -> "未启动"
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The splash lands the whale exactly here: 28dp from the left edge, 32dp down.
            Box(
                modifier = Modifier
                    .padding(start = 15.dp, end = 12.dp)
                    .size(26.dp)
                    .clickable { onMenu() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.whale_alpha),
                    contentDescription = "菜单",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                color = c.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dot, CircleShape)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = c.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 18.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.outline.copy(alpha = 0.6f))
        )
    }
}

@Composable
private fun HermesIdle(channelReady: Boolean, c: HermesTokens.Colors) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.whale_alpha),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(96.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (channelReady) "直接说要做的事" else "正在把引擎接起来",
            color = c.textSecondary,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (channelReady) "它能读屏、点按、装插件、写文件" else "第一次要准备运行环境，大约 20 秒",
            color = c.textFaint,
            fontSize = 12.5.sp
        )
    }
}

@Composable
private fun HermesMessageList(
    chat: HermesChat,
    c: HermesTokens.Colors,
    typing: Boolean
) {
    val listState = rememberLazyListState()

    LaunchedEffect(chat.items.size) {
        if (chat.items.isNotEmpty()) listState.animateScrollToItem(chat.items.lastIndex)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HermesBackdrop(c = c, quiet = typing)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(chat.items, key = { it.id }) { item -> HermesItemRow(chat, item, c) }
        }
    }
}

/** A very light moving glow behind the conversation; it calms down while the user types. */
@Composable
private fun HermesBackdrop(c: HermesTokens.Colors, quiet: Boolean) {
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(quiet) {
        while (true) {
            delay(60)
            phase = (phase + 0.004f) % 1f
        }
    }
    val alpha = if (quiet) 0.04f else 0.10f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to c.primaryDeep.copy(alpha = alpha),
                    0.35f + phase * 0.2f to c.primaryDeep.copy(alpha = alpha * 0.35f),
                    1f to c.bg
                )
            )
    )
}

@Composable
private fun HermesItemRow(chat: HermesChat, item: HermesItem, c: HermesTokens.Colors) {
    when (item) {
        is HermesItem.FromUser -> HermesUserBubble(item, c)

        is HermesItem.Reply -> HermesReply(chat, item, c)

        is HermesItem.Thought -> HermesThoughtWindow(item, c)

        is HermesItem.Tool -> HermesToolCard(item, c)

        is HermesItem.Note -> Text(
            text = item.text,
            color = if (item.bad) c.danger else c.textFaint,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.fillMaxWidth()
        )

        is HermesItem.Todo -> HermesTodoCard(item, c)

        is HermesItem.Compact -> HermesCompactLine(item, c)

        is HermesItem.Usage -> HermesUsageBar(item, c)

        is HermesItem.Title -> Text(
            text = "「" + item.title + "」",
            color = c.textFaint,
            fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth()
        )

        is HermesItem.Ask -> HermesAskCard(item, c)

        is HermesItem.Deliverable -> HermesDeliverableCard(item, c)
    }
}

@Composable
private fun HermesUserBubble(item: HermesItem.FromUser, c: HermesTokens.Colors) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleLimit = maxWidth * 0.84f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Column(horizontalAlignment = Alignment.End) {
                if (item.images.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        item.images.take(4).forEach { path ->
                            AsyncImage(
                                model = path,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, c.outline, RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
                if (item.text.isNotEmpty()) {
                    Text(
                        text = item.text,
                        color = c.text,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier
                            .widthIn(max = bubbleLimit)
                            .background(c.primaryDeep, RoundedCornerShape(18.dp))
                            .border(1.dp, c.primaryLine.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 15.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}

/** The reply is revealed character by character instead of landing in one block. */
@Composable
private fun HermesReply(chat: HermesChat, item: HermesItem.Reply, c: HermesTokens.Colors) {
    var shown by remember(item.id) { mutableIntStateOf(if (chat.isTyped(item.id)) item.text.length else 0) }

    LaunchedEffect(item.text) {
        if (chat.isTyped(item.id)) {
            shown = item.text.length
            return@LaunchedEffect
        }
        while (shown < item.text.length) {
            val remaining = item.text.length - shown
            val step = when {
                remaining > 400 -> 10
                remaining > 120 -> 5
                else -> 2
            }
            shown = (shown + step).coerceAtMost(item.text.length)
            delay(16)
        }
        chat.markTyped(item.id)
    }

    Text(
        text = item.text.take(shown),
        color = c.text,
        fontSize = 15.5.sp,
        lineHeight = 24.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * The reasoning window: it opens by itself while the model thinks, follows the
 * text as it grows, and closes itself once the answer starts.
 */
@Composable
private fun HermesThoughtWindow(item: HermesItem.Thought, c: HermesTokens.Colors) {
    var open by remember(item.id) { mutableStateOf(true) }
    var pinned by remember(item.id) { mutableStateOf(false) }
    val scroll = rememberScrollState()

    LaunchedEffect(item.text) {
        if (open) scroll.scrollTo(scroll.maxValue)
    }
    LaunchedEffect(item.done) {
        if (item.done && !pinned) {
            delay(420)
            open = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface.copy(alpha = 0.7f))
            .border(1.dp, c.outline.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    pinned = true
                    open = !open
                }
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(if (item.done) c.textFaint else c.primary, CircleShape)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = if (item.done) "已思考完" else "思考中…",
                color = c.textSecondary,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (open) "收起" else "展开",
                color = c.textFaint,
                fontSize = 11.5.sp
            )
        }

        AnimatedVisibility(visible = open) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 230.dp)
                    .verticalScroll(scroll)
                    .padding(start = 13.dp, end = 13.dp, bottom = 12.dp)
            ) {
                Text(
                    text = item.text,
                    color = c.textMuted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

/** Tool calls slide in from the right and fade, on a decelerating curve. */
@Composable
private fun HermesToolCard(item: HermesItem.Tool, c: HermesTokens.Colors) {
    var open by remember(item.id) { mutableStateOf(false) }
    var shown by remember(item.id) { mutableStateOf(false) }
    val curve = HermesTokens.Motion.decelerate

    LaunchedEffect(item.id) { shown = true }

    AnimatedVisibility(
        visible = shown,
        enter = slideInHorizontally(animationSpec = tween(460, easing = curve)) { it } +
            fadeIn(animationSpec = tween(460, easing = curve)),
        exit = slideOutHorizontally(animationSpec = tween(260, easing = curve)) { it } +
            fadeOut(animationSpec = tween(260, easing = curve))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.surface)
                .border(1.dp, c.outline, RoundedCornerShape(14.dp))
                .clickable { open = !open }
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            when {
                                !item.done -> c.primary
                                item.failed -> c.danger
                                else -> c.success
                            },
                            CircleShape
                        )
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = item.name,
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (!item.done) "执行中" else if (item.failed) "失败" else "完成",
                    color = c.textFaint,
                    fontSize = 11.sp
                )
            }

            if (item.args.isNotEmpty() && !open) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.args,
                    color = c.textFaint,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AnimatedVisibility(visible = open) {
                Column {
                    if (item.args.isNotEmpty()) {
                        Spacer(Modifier.height(9.dp))
                        Text(
                            text = item.args,
                            color = c.textMuted,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp
                        )
                    }
                    if (item.result.isNotEmpty()) {
                        Spacer(Modifier.height(9.dp))
                        Text(
                            text = item.result,
                            color = if (item.failed) c.danger.copy(alpha = 0.9f) else c.textMuted,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HermesTodoCard(item: HermesItem.Todo, c: HermesTokens.Colors) {
    var open by remember(item.id) { mutableStateOf(true) }
    val doneCount = item.lines.count { it.done }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(14.dp))
            .clickable { open = !open }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "待办",
                color = c.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Text(text = "$doneCount/${item.lines.size}", color = c.textFaint, fontSize = 11.5.sp)
        }

        AnimatedVisibility(visible = open) {
            Column(modifier = Modifier.padding(top = 9.dp)) {
                item.lines.forEach { line ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(6.dp)
                                .background(if (line.done) c.success else c.outlineStrong, CircleShape)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = line.text,
                            color = if (line.done) c.textFaint else c.textSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HermesCompactLine(item: HermesItem.Compact, c: HermesTokens.Colors) {
    val text = when (item.phase) {
        "start" -> "正在整理上下文…"
        "prune" -> item.detail.ifEmpty { "裁掉了旧工具结果" }
        "summary" -> "上下文已压缩" + if (item.detail.isNotEmpty()) "：" + item.detail.take(120) else ""
        else -> "上下文整理完成"
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(if (item.phase == "start") c.primary else c.textFaint, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = c.textFaint,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HermesUsageBar(item: HermesItem.Usage, c: HermesTokens.Colors) {
    val ratio = if (item.total > 0) (item.used.toFloat() / item.total.toFloat()).coerceIn(0f, 1f) else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "上下文", color = c.textFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text(
                text = if (item.total > 0) "${item.used} / ${item.total}" else "${item.used}",
                color = c.textFaint,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(c.outline, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(3.dp)
                    .background(if (ratio > 0.8f) c.danger else c.primary, CircleShape)
            )
        }
    }
}

@Composable
private fun HermesAskCard(item: HermesItem.Ask, c: HermesTokens.Colors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (item.answered) c.surface else c.primaryDeep, RoundedCornerShape(14.dp))
            .border(1.dp, if (item.answered) c.outline else c.primaryLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(if (item.answered) c.textFaint else c.primary, CircleShape)
            )
            Spacer(Modifier.width(9.dp))
            Text(text = item.title, color = c.text, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
            Text(
                text = if (item.answered) "已处理" else "等你拍板",
                color = if (item.answered) c.textFaint else c.primary,
                fontSize = 11.sp
            )
        }
        if (item.detail.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.detail,
                color = c.textMuted,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 17.sp
            )
        }
    }
}

/** What the turn produced, listed automatically once it finishes. */
@Composable
private fun HermesDeliverableCard(item: HermesItem.Deliverable, c: HermesTokens.Colors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "这一轮产出了 ${item.paths.size} 个文件",
            color = c.textSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))
        item.paths.take(10).forEach { path ->
            Text(
                text = path,
                color = c.textMuted,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun HermesComposer(
    chat: HermesChat,
    draft: String,
    busy: Boolean,
    enabled: Boolean,
    c: HermesTokens.Colors,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: "image/png"
            if (!mime.startsWith("image/")) return@runCatching
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
            if (bytes.size > 6 * 1024 * 1024) return@runCatching
            chat.attach(HermesAttachment(uri.toString(), mime, bytes))
        }
    }

    Column(modifier = Modifier.fillMaxWidth().background(c.bg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.outline.copy(alpha = 0.6f))
        )

        val pending = chat.attachments
        if (pending.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pending.forEach { a ->
                    Box {
                        AsyncImage(
                            model = a.path,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, c.outline, RoundedCornerShape(10.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(18.dp)
                                .background(c.bg, CircleShape)
                                .clickable { chat.detach(a) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "移除",
                                tint = c.textMuted,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .border(1.dp, c.outline, CircleShape)
                    .clickable(enabled = enabled && !busy) { picker.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "添加图片",
                    tint = if (enabled && !busy) c.textSecondary else c.textFaint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(9.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(c.surface, RoundedCornerShape(20.dp))
                    .border(1.dp, c.outline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = if (enabled) "说点什么" else "等引擎就绪",
                        color = c.textFaint,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    enabled = enabled,
                    textStyle = TextStyle(color = c.text, fontSize = 15.sp, lineHeight = 21.sp),
                    cursorBrush = SolidColor(c.primary),
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.width(9.dp))

            val canSend = enabled && (draft.isNotBlank() || pending.isNotEmpty())
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        when {
                            busy -> c.surfaceHigh
                            canSend -> c.primary
                            else -> c.surfaceHigh
                        },
                        CircleShape
                    )
                    .clickable(enabled = busy || canSend) { if (busy) onStop() else onSend() },
                contentAlignment = Alignment.Center
            ) {
                if (busy) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(c.text, RoundedCornerShape(2.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "发送",
                        tint = if (canSend) c.bg else c.textFaint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HermesModeHost(
    c: HermesTokens.Colors,
    engineRunning: Boolean,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var current by remember { mutableStateOf(HermesModeStore.current(context)) }
    var pending by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier) {
        HermesModeScreen(
            current = current,
            pending = pending,
            engineRunning = engineRunning,
            onPick = { pending = it },
            onApply = {
                val pick = pending ?: return@HermesModeScreen
                HermesModeStore.set(context, pick)
                current = pick
                pending = null
                onApply()
            }
        )
    }
}

@Composable
private fun HermesPluginHost(
    c: HermesTokens.Colors,
    engineRunning: Boolean,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var plugins by remember { mutableStateOf(HermesPluginStore.list(context)) }

    Box(modifier = modifier) {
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
