package com.ai.assistance.operit.ui.hermes

import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * 对话正文：没有外框的扁平行。
 *   用户消息 → 右侧气泡
 *   一轮里的工具调用和思考 → 一个可折叠的分组标题，下面是"图标 · 名称 · 说明 · 状态"
 *   回复 → 纯正文
 *   产出的文件 → 文件卡片
 */

private val P = HermesTokens.Palette
private val Mono = FontFamily.Monospace

/**
 * A display row refers to an item by index and reads it at draw time, so a tool row keeps
 * showing the live state of its call instead of a snapshot from when the list was built.
 */
private sealed interface DisplayRow {
    val key: String

    data class Single(val index: Int, val id: Int) : DisplayRow {
        override val key: String get() = "i$id"
    }

    data class Head(val id: Int) : DisplayRow {
        override val key: String get() = "h$id"
    }

    data class Step(val index: Int, val id: Int, val head: Int) : DisplayRow {
        override val key: String get() = "i$id"
    }
}

private fun isStep(item: HermesItem): Boolean =
    item is HermesItem.Thought || item is HermesItem.Tool

private fun buildRows(items: List<HermesItem>): List<DisplayRow> {
    val out = ArrayList<DisplayRow>(items.size + 4)
    var head: Int? = null
    items.forEachIndexed { index, item ->
        if (isStep(item)) {
            if (head == null) {
                head = item.id
                out.add(DisplayRow.Head(item.id))
            }
            out.add(DisplayRow.Step(index, item.id, head!!))
        } else {
            head = null
            out.add(DisplayRow.Single(index, item.id))
        }
    }
    return out
}

private fun groupOf(items: List<HermesItem>, headId: Int): List<HermesItem> {
    val start = items.indexOfFirst { it.id == headId }
    if (start < 0) return emptyList()
    val out = ArrayList<HermesItem>()
    for (i in start until items.size) {
        val item = items[i]
        if (!isStep(item)) break
        out.add(item)
    }
    return out
}

@Composable
fun HermesMessageList(chat: HermesChat, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val collapsed = remember { mutableStateMapOf<Int, Boolean>() }
    val rows = remember(chat.items.size, chat.items.lastOrNull()) { buildRows(chat.items.toList()) }

    LaunchedEffect(chat.items.size) {
        if (chat.items.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(rows, key = { it.key }) { row ->
            when (row) {
                is DisplayRow.Single -> chat.items.getOrNull(row.index)?.let { SingleRow(it) }
                is DisplayRow.Head -> {
                    val group = groupOf(chat.items, row.id)
                    val running = group.any {
                        (it is HermesItem.Tool && !it.done) || (it is HermesItem.Thought && !it.done)
                    }
                    val names = group.filterIsInstance<HermesItem.Tool>().map { it.name }
                    GroupHeader(
                        text = HermesTools.summary(names, running),
                        closed = collapsed[row.id] == true,
                        onClick = { collapsed[row.id] = collapsed[row.id] != true }
                    )
                }

                is DisplayRow.Step -> {
                    if (collapsed[row.head] != true) {
                        when (val item = chat.items.getOrNull(row.index)) {
                            is HermesItem.Thought -> ThoughtRow(item)
                            is HermesItem.Tool -> ToolRow(item)
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleRow(item: HermesItem) {
    when (item) {
        is HermesItem.FromUser -> UserBubble(item)
        is HermesItem.Reply -> Text(
            text = item.text,
            color = P.text,
            fontSize = 15.sp,
            lineHeight = 26.7.sp,
            modifier = Modifier.fillMaxWidth()
        )

        is HermesItem.Note -> Text(
            text = item.text,
            color = if (item.bad) P.danger else P.textMuted,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            modifier = Modifier.fillMaxWidth()
        )

        is HermesItem.Todo -> TodoRow(item)
        is HermesItem.Compact -> LineRow("refresh", item.detail.ifEmpty { "上下文已整理" })
        is HermesItem.Usage -> LineRow("gauge", "上下文 " + tokens(item.used) + " / " + tokens(item.total))
        is HermesItem.Title -> Text(
            text = "「" + item.title + "」",
            color = P.textFaint,
            fontSize = 12.5.sp,
            modifier = Modifier.fillMaxWidth()
        )

        is HermesItem.Ask -> AskRow(item)
        is HermesItem.Deliverable -> DeliverableRows(item)
        is HermesItem.Thought, is HermesItem.Tool -> Unit
    }
}

private fun tokens(n: Long): String = when {
    n <= 0L -> "—"
    n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1_000_000f)
    n >= 1_000L -> String.format(Locale.US, "%.1fk", n / 1_000f)
    else -> n.toString()
}

@Composable
private fun UserBubble(item: HermesItem.FromUser) {
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 5.dp, bottomStart = 18.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        if (item.images.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(P.panel2)
                    .border(1.dp, P.line, RoundedCornerShape(14.dp))
                    .padding(5.dp)
            ) {
                item.images.take(4).forEach { path ->
                    AsyncImage(
                        model = path,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(62.dp).clip(RoundedCornerShape(9.dp))
                    )
                }
            }
        }
        if (item.text.isNotEmpty()) {
            Text(
                text = item.text,
                color = P.text,
                fontSize = 14.5.sp,
                lineHeight = 23.5.sp,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(shape)
                    .background(P.panel2)
                    .border(1.dp, P.line, shape)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun GroupHeader(text: String, closed: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 2.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(if (closed) "right" else "down", P.textFaint, size = 14.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            color = P.text,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThoughtRow(item: HermesItem.Thought) {
    var open by remember(item.id) { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 2.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon("brain", P.textMuted, size = 16.dp)
            Spacer(Modifier.width(9.dp))
            Text(text = "思考", color = P.text, fontSize = 13.sp)
            Spacer(Modifier.width(9.dp))
            Text(
                text = item.text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
                color = P.textMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            HermesIcon(if (open) "down" else "right", P.textFaint, size = 14.dp)
        }
        if (open && item.text.isNotBlank()) {
            val scroll = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .padding(start = 25.dp, top = 2.dp, bottom = 6.dp)
            ) {
                Text(
                    text = item.text,
                    color = P.textMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 23.sp,
                    modifier = Modifier.fillMaxSize().verticalScroll(scroll)
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(Brush.verticalGradient(listOf(P.bg, Color.Transparent)))
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, P.bg)))
                )
            }
        }
    }
}

@Composable
private fun ToolRow(item: HermesItem.Tool) {
    var open by remember(item.id) { mutableStateOf(false) }
    var shown by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) { shown = true }
    val info = HermesTools.info(item.name)
    val desc = HermesTools.describe(item.name, runCatching { org.json.JSONObject(item.raw) }.getOrNull())

    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(260)) + slideInVertically(tween(320, easing = HermesTokens.Motion.out)) { it / 4 }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { open = !open }
                    .padding(horizontal = 2.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(info.icon, P.textMuted, size = 16.dp)
                Spacer(Modifier.width(9.dp))
                Text(text = info.label, color = P.text, fontSize = 13.sp)
                if (desc.isNotEmpty()) {
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = desc,
                        color = P.textMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.width(8.dp))
                if (!item.done) {
                    Box(Modifier.size(6.dp).background(P.primary, CircleShape))
                } else {
                    Text(
                        text = if (item.failed) "失败" else "完成",
                        color = if (item.failed) P.danger else P.textFaint,
                        fontSize = 11.sp,
                        fontFamily = Mono
                    )
                }
                Spacer(Modifier.width(8.dp))
                HermesIcon(if (open) "down" else "right", P.textFaint, size = 14.dp)
            }
            if (open) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 25.dp, top = 2.dp, bottom = 10.dp)
                        .drawBehind {
                            val w = 1.dp.toPx()
                            drawLine(P.line, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = w)
                        }
                        .padding(start = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (item.args.isNotEmpty()) {
                        PreBlock("输入", item.args)
                    }
                    if (item.result.isNotEmpty()) {
                        PreBlock("输出", item.result)
                    }
                    if (item.args.isEmpty() && item.result.isEmpty()) {
                        Text(text = "没有内容", color = P.textFaint, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreBlock(label: String, body: String) {
    Column {
        Text(
            text = label,
            color = P.textFaint,
            fontSize = 10.sp,
            fontFamily = Mono,
            letterSpacing = 1.2.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = body,
            color = P.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 19.sp,
            fontFamily = Mono,
            modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())
        )
    }
}

@Composable
private fun TodoRow(item: HermesItem.Todo) {
    val done = item.lines.count { it.done }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon("list", P.textMuted, size = 16.dp)
            Spacer(Modifier.width(9.dp))
            Text(text = "待办 $done/${item.lines.size}", color = P.text, fontSize = 13.sp)
        }
        item.lines.forEach { line ->
            Row(
                modifier = Modifier.padding(start = 25.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .then(
                            if (line.done) Modifier.background(P.success)
                            else Modifier.border(1.4.dp, P.line3, CircleShape)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (line.done) HermesIcon("check", Color.Black, size = 9.dp, stroke = 2f)
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = line.text,
                    color = if (line.done) P.textMuted else P.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun LineRow(icon: String, text: String) {
    Row(
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(icon, P.textFaint, size = 14.dp)
        Spacer(Modifier.width(9.dp))
        Text(text = text, color = P.textMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun AskRow(item: HermesItem.Ask) {
    var open by remember(item.id) { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 2.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon("hand", P.primaryHi, size = 16.dp)
            Spacer(Modifier.width(9.dp))
            Text(
                text = item.title,
                color = P.text,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (item.answered) "已处理" else "等待确认",
                color = if (item.answered) P.textFaint else P.primaryHi,
                fontSize = 11.sp,
                fontFamily = Mono
            )
        }
        if (open && item.detail.isNotEmpty()) {
            Text(
                text = item.detail,
                color = P.textSecondary,
                fontSize = 12.sp,
                lineHeight = 20.sp,
                fontFamily = Mono,
                modifier = Modifier.padding(start = 25.dp, bottom = 6.dp)
            )
        }
    }
}

@Composable
private fun DeliverableRows(item: HermesItem.Deliverable) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item.paths.take(10).forEach { path ->
            val file = File(path)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(P.panel)
                    .border(1.dp, P.line, RoundedCornerShape(16.dp))
                    .clickable {
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                context.packageName + ".fileprovider",
                                file
                            )
                            val mime = MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(file.extension.lowercase())
                                ?: "application/octet-stream"
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(uri, mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            )
                        }
                    }
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(P.panel3)
                        .border(1.dp, P.line, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    HermesIcon("doc", P.textSecondary, size = 17.dp)
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        color = P.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = sizeText(file.length()),
                        color = P.textMuted,
                        fontSize = 11.5.sp
                    )
                }
                HermesIcon("right", P.textFaint, size = 14.dp)
            }
        }
    }
}

private fun sizeText(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024f / 1024f)
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}

/* ───────── 轨迹 ───────── */

private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

@Composable
fun HermesTrajectory(chat: HermesChat, modifier: Modifier = Modifier) {
    if (chat.trail.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "这一轮还没有轨迹", color = P.textMuted, fontSize = 13.sp)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp)
    ) {
        items(chat.trail, key = { it.id }) { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = clock.format(Date(row.at)),
                    color = P.textFaint,
                    fontSize = 11.sp,
                    fontFamily = Mono,
                    modifier = Modifier.width(62.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = row.kind,
                    color = P.textMuted,
                    fontSize = 11.5.sp,
                    modifier = Modifier.width(58.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = row.text,
                    color = P.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
