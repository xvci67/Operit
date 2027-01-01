package com.ai.assistance.operit.ui.hermes

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.hermes.HermesAccess
import com.ai.assistance.operit.core.hermes.HermesOnboardingStore
import com.ai.assistance.operit.core.tools.system.ShizukuAuthorizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val P = HermesTokens.Palette
private val Mono = FontFamily.Monospace

/** 图标在页面上的位置：开机动画要正好落在它上面。 */
object HermesOnboardingLayout {
    val markCenterX = 34.dp
    val markCenterY = 27.dp
}

/** 铺在引导页后面的大号虚化图标：560dp 宽，水平居中，中心在页面 46% 高度处。 */
@Composable
fun HermesWatermark(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.hermes_glyph_blur),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(560.dp)
                .offset(0.dp, (-34).dp)
                .graphicsLayer { alpha = 0.075f }
        )
    }
}

@Composable
private fun Mark() {
    Image(
        painter = painterResource(R.drawable.hermes_glyph),
        contentDescription = null,
        modifier = Modifier.size(HermesMark.width, HermesMark.height)
    )
}

/**
 * 三步引导：选择设备操作方式（可多选）→ 逐项申请权限 → 用户协议（读满 5 秒）。
 * @param resumeTick 每次回到前台加一，用来刷新授权状态。
 */
@Composable
fun HermesOnboardingScreen(
    resumeTick: Int,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<String>().apply { addAll(HermesAccess.load(context)) } }
    var a11y by remember { mutableStateOf(false) }
    var shizuku by remember { mutableStateOf(HermesAccess.Shizuku.UNKNOWN) }
    var rootGranted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf("") }
    var rootNote by remember { mutableStateOf("") }
    var left by remember { mutableIntStateOf(5) }

    fun refresh() {
        scope.launch {
            val state = withContext(Dispatchers.IO) { HermesAccess.probe(context) }
            a11y = state.a11y
            shizuku = state.shizuku
        }
    }

    LaunchedEffect(resumeTick, step) { refresh() }
    LaunchedEffect(step) {
        if (step == 2) {
            left = 5
            while (left > 0) {
                delay(1000)
                left -= 1
            }
        }
    }

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier.fillMaxSize().background(P.bg)) {
        HermesWatermark(Modifier.align(Alignment.Center))
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = top, start = 22.dp, end = 22.dp, bottom = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(HermesOnboardingLayout.markCenterX - HermesMark.width / 2))
                Mark()
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .size(16.dp, 2.dp)
                                .clip(CircleShape)
                                .background(if (i <= step) P.textSecondary else P.line2)
                        )
                    }
                }
            }

            Column(Modifier.padding(top = 20.dp, bottom = 26.dp)) {
                Text(
                    text = "STEP 0${step + 1} / 03",
                    color = P.textMuted,
                    fontSize = 10.5.sp,
                    fontFamily = Mono,
                    letterSpacing = 2.1.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = when (step) {
                        0 -> "选择设备操作方式"
                        1 -> "授予所需权限"
                        else -> "用户协议与隐私政策"
                    },
                    color = P.text,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(9.dp))
                Text(
                    text = when (step) {
                        0 -> "本应用需要一种方式操作手机。请选择你已经具备的方式，可多选。"
                        1 -> "以下权限由系统或对应工具管理。完成授权后返回本应用，状态会自动更新。"
                        else -> "请阅读以下条款。阅读满 5 秒后可继续。"
                    },
                    color = P.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 22.sp
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (step) {
                    0 -> Column {
                        HermesAccessRow(
                            index = "01",
                            title = "无障碍服务",
                            desc = "读取屏幕内容，执行点击、滑动与输入",
                            on = HermesAccess.A11Y in picked,
                            first = true,
                            onClick = { picked.toggle(HermesAccess.A11Y) }
                        )
                        HermesAccessRow(
                            index = "02",
                            title = "Shizuku",
                            desc = "免 root 的系统级权限，需已安装并启动 Shizuku",
                            on = HermesAccess.SHIZUKU in picked,
                            onClick = { picked.toggle(HermesAccess.SHIZUKU) }
                        )
                        HermesAccessRow(
                            index = "03",
                            title = "Root",
                            desc = "通过 su 授权，能力最全，需设备已 root",
                            on = HermesAccess.ROOT in picked,
                            onClick = { picked.toggle(HermesAccess.ROOT) }
                        )
                    }

                    1 -> HermesPermissionRows(
                        a11y = a11y,
                        shizuku = shizuku,
                        root = rootGranted,
                        rootNote = rootNote,
                        busy = busy,
                        onOpenAccessibility = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        onShizuku = {
                            when (shizuku) {
                                HermesAccess.Shizuku.NO_PERMISSION -> {
                                    busy = "shizuku"
                                    ShizukuAuthorizer.requestShizukuPermission {
                                        scope.launch {
                                            shizuku = withContext(Dispatchers.IO) {
                                                HermesAccess.probeShizuku(context)
                                            }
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

                    else -> HermesLegal()
                }
            }

            Column(Modifier.padding(top = 16.dp)) {
                val primaryText = when (step) {
                    0 -> "继续"
                    1 -> "继续"
                    else -> if (left > 0) "请阅读（$left）" else "同意并继续"
                }
                val canGo = when (step) {
                    0 -> picked.isNotEmpty()
                    1 -> true
                    else -> left <= 0
                }
                ObButton(text = primaryText, primary = true, enabled = canGo) {
                    when (step) {
                        0 -> step = 1
                        1 -> step = 2
                        else -> {
                            HermesAccess.save(context, picked.toSet())
                            HermesOnboardingStore.markDone(context)
                            onDone()
                        }
                    }
                }
                if (step > 0) {
                    Spacer(Modifier.height(8.dp))
                    ObButton(text = "返回", primary = false, enabled = true) { step -= 1 }
                }
            }
        }
    }
}

fun MutableList<String>.toggle(value: String) {
    if (contains(value)) remove(value) else add(value)
}

@Composable
fun HermesAccessRow(
    index: String,
    title: String,
    desc: String,
    on: Boolean,
    first: Boolean = false,
    onClick: () -> Unit
) {
    val hair = P.line
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .drawBehind {
                val w = 1.dp.toPx()
                if (first) drawLine(hair, Offset(0f, w / 2f), Offset(size.width, w / 2f), strokeWidth = w)
                drawLine(hair, Offset(0f, size.height - w / 2f), Offset(size.width, size.height - w / 2f), strokeWidth = w)
                if (on) {
                    drawRoundRect(
                        color = P.primary,
                        topLeft = Offset(0f, 15.dp.toPx()),
                        size = Size(2.dp.toPx(), size.height - 30.dp.toPx()),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                }
            }
            .padding(start = if (on) 12.dp else 4.dp, end = 4.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index,
            color = if (on) P.primary else P.textFaint,
            fontSize = 11.sp,
            fontFamily = Mono,
            modifier = Modifier.width(18.dp)
        )
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (on) Color.White else P.textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(text = desc, color = P.textMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .then(
                    if (on) Modifier.background(P.primary)
                    else Modifier.border(1.4.dp, P.line2, CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (on) HermesIcon("check", Color.White, size = 13.dp, stroke = 1.7f)
        }
    }
}

/** 权限页和引导第二步共用：三行状态 + 操作入口。 */
@Composable
fun HermesPermissionRows(
    a11y: Boolean,
    shizuku: HermesAccess.Shizuku,
    root: Boolean,
    rootNote: String,
    busy: String,
    onOpenAccessibility: () -> Unit,
    onShizuku: () -> Unit,
    onRoot: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        PermRow(
            icon = "eye",
            title = "无障碍服务",
            desc = "读取屏幕内容与执行点击操作",
            granted = a11y,
            note = "",
            action = "去开启",
            busy = false,
            first = true,
            onAction = onOpenAccessibility
        )
        PermRow(
            icon = "plug",
            title = "Shizuku",
            desc = "系统级操作与进程管理",
            granted = shizuku == HermesAccess.Shizuku.GRANTED,
            note = when (shizuku) {
                HermesAccess.Shizuku.NOT_INSTALLED -> "未安装 Shizuku"
                HermesAccess.Shizuku.NOT_RUNNING -> "Shizuku 未启动"
                else -> ""
            },
            action = when (shizuku) {
                HermesAccess.Shizuku.NO_PERMISSION -> "授权"
                HermesAccess.Shizuku.NOT_RUNNING -> "打开"
                else -> "检测"
            },
            busy = busy == "shizuku",
            onAction = onShizuku
        )
        PermRow(
            icon = "shield",
            title = "Root",
            desc = "文件读写与底层命令",
            granted = root,
            note = rootNote,
            action = "授权",
            busy = busy == "root",
            onAction = onRoot
        )
    }
}

@Composable
private fun PermRow(
    icon: String,
    title: String,
    desc: String,
    granted: Boolean,
    note: String,
    action: String,
    busy: Boolean,
    first: Boolean = false,
    onAction: () -> Unit
) {
    val hair = P.line
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val w = 1.dp.toPx()
                if (first) drawLine(hair, Offset(0f, w / 2f), Offset(size.width, w / 2f), strokeWidth = w)
                drawLine(hair, Offset(0f, size.height - w / 2f), Offset(size.width, size.height - w / 2f), strokeWidth = w)
            }
            .padding(horizontal = 4.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(icon, P.textMuted, size = 16.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (granted) Color.White else P.textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(text = desc, color = P.textMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HermesIcon("check", P.success, size = 13.dp, stroke = 1.7f)
                Spacer(Modifier.width(5.dp))
                Text(text = "已授权", color = P.success, fontSize = 12.sp)
            }
        } else {
            if (note.isNotEmpty()) {
                Text(text = note, color = P.textMuted, fontSize = 11.5.sp)
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(CircleShape)
                    .border(1.dp, P.line2, CircleShape)
                    .clickable(enabled = !busy) { onAction() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (busy) "${action}中…" else action,
                    color = if (busy) P.textMuted else P.text,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

/** 协议正文：小标题为 (文字, null)，条款为 (null, 文字)。 */
private val LEGAL: List<Pair<String?, String?>> = listOf(
    "一、服务说明" to null,
    null to "1. 本应用是运行在用户手机上的本地客户端，核心功能由在本机运行的开源智能体内核提供。",
    null to "2. 本应用通过用户配置的模型服务发起请求，对话内容会发送至用户所选择的服务商。",
    null to "3. 本应用提供的功能以实际版本为准，部分功能可能需要额外授权或安装插件。",
    "二、数据与隐私" to null,
    null to "1. 对话记录、会话文件、密钥与设置均保存在本机，不会自动上传至本应用开发者的服务器。",
    null to "2. 模型请求仅发送至用户配置的服务商地址，是否被服务商留存以该服务商的隐私政策为准。",
    null to "3. 本应用不会在后台收集与当前任务无关的个人信息。",
    "三、设备操作" to null,
    null to "1. 在用户授权后，本应用可读取屏幕内容，执行点击、滑动、输入、启动应用等操作。",
    null to "2. 涉及短信、支付、账户登录等敏感操作时，本应用会在执行前请求确认。",
    null to "3. 用户可随时在系统设置或本应用的设置页撤销授权；撤销后相关功能将停止工作。",
    "四、风险与责任" to null,
    null to "1. 模型生成的结论可能存在错误，请用户自行核实重要信息。",
    null to "2. 因用户指令或模型判断导致的文件改动、数据删除等后果，由用户自行承担。",
    null to "3. 涉及删除、覆盖等不可撤销的操作，本应用会在执行前提示。",
    "五、协议变更" to null,
    null to "1. 本协议如有变更，将在本应用内以显著方式提示。",
    null to "2. 继续使用即视为接受变更后的条款。"
)

@Composable
private fun HermesLegal() {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(end = 10.dp, bottom = 26.dp)
        ) {
            LEGAL.forEach { (head, para) ->
                if (head != null) {
                    Text(
                        text = head,
                        color = P.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                } else {
                    Text(
                        text = para.orEmpty(),
                        color = P.textSecondary,
                        fontSize = 15.sp,
                        lineHeight = 28.5.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            Text(
                text = "版本 1.0 · 生效日期 2026 年 12 月 27 日",
                color = P.textFaint,
                fontSize = 11.5.sp,
                fontFamily = Mono,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (scroll.canScrollForward) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, P.bg)))
            )
        }
    }
}

@Composable
private fun ObButton(text: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .then(
                if (primary) Modifier.background(if (enabled) P.primary else P.primary.copy(alpha = 0.35f))
                else Modifier.border(1.dp, P.line2, CircleShape)
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (primary) Color.White else P.textSecondary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private val KEY_PATTERN = Regex("^sk-[A-Za-z0-9_-]{16,}$")

/** 首次进入对话前的密钥页：页面上只有密钥输入。 */
@Composable
fun HermesKeyScreen(
    initialKey: String,
    onEnter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var key by remember { mutableStateOf(initialKey) }
    var reveal by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    val ring = remember { Animatable(0f) }
    val turn by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(550, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        label = "keyTurn"
    )

    LaunchedEffect(focused) {
        if (focused) {
            ring.snapTo(0f)
            ring.animateTo(1f, tween(700, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        } else {
            ring.snapTo(0f)
        }
    }

    val valid = KEY_PATTERN.matches(key.trim())
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier.fillMaxSize().background(P.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = top, start = 24.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "输入 API 密钥",
                color = P.text,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "密钥仅保存在本机，用于向你配置的模型服务发起请求。",
                color = P.textSecondary,
                fontSize = 13.sp,
                lineHeight = 22.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(26.dp))

            val shape = RoundedCornerShape(15.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .drawBehind {
                        val r = 15.dp.toPx()
                        if (focused) {
                            drawRoundRect(
                                color = P.primary.copy(alpha = 0.14f),
                                cornerRadius = CornerRadius(r + 4.dp.toPx()),
                                style = Stroke(8.dp.toPx())
                            )
                            if (ring.value > 0f && ring.value < 1f) {
                                val grow = 5.dp.toPx() * ring.value
                                drawRoundRect(
                                    color = P.primary.copy(alpha = (1f - ring.value) * 0.9f),
                                    topLeft = Offset(-grow, -grow),
                                    size = Size(size.width + grow * 2f, size.height + grow * 2f),
                                    cornerRadius = CornerRadius(r + grow),
                                    style = Stroke(1.5.dp.toPx())
                                )
                            }
                        }
                    }
                    .clip(shape)
                    .background(P.panel)
                    .border(1.5.dp, if (focused) P.primary else P.line2, shape)
                    .padding(start = 14.dp, end = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HermesIcon(
                        name = "key",
                        tint = if (focused) P.primaryHi else P.textMuted,
                        size = 20.dp,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = -28f * turn
                            val s = 1f + 0.1f * turn
                            scaleX = s
                            scaleY = s
                        }
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (key.isEmpty()) {
                            Text(text = "sk-…", color = P.textFaint, fontSize = 14.5.sp, fontFamily = Mono)
                        }
                        BasicTextField(
                            value = key,
                            onValueChange = { key = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = P.text,
                                fontSize = 14.5.sp,
                                fontFamily = Mono,
                                letterSpacing = 0.6.sp
                            ),
                            cursorBrush = SolidColor(P.primaryHi),
                            visualTransformation = if (reveal) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            interactionSource = focus,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (reveal) P.blueWash else Color.Transparent)
                            .clickable { reveal = !reveal },
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon(
                            name = if (reveal) "eyeoff" else "eye",
                            tint = if (reveal) P.primaryHi else P.textSecondary,
                            size = 18.dp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    key.isEmpty() -> Text(text = "请输入密钥", color = P.textMuted, fontSize = 12.sp)
                    valid -> Row(verticalAlignment = Alignment.CenterVertically) {
                        HermesIcon("check", P.success, size = 13.dp, stroke = 1.7f)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "格式校验通过 · 长度 ${key.trim().length}",
                            color = P.success,
                            fontSize = 12.sp
                        )
                    }

                    else -> Text(
                        text = "格式不正确，需以 sk- 开头",
                        color = P.danger,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "如何获取密钥",
                    color = P.textSecondary,
                    fontSize = 12.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { help = !help }
                )
            }
            AnimatedVisibility(visible = help, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    text = "在模型服务商的控制台创建 API 密钥，复制后粘贴到上方输入框。密钥不会上传至本应用开发者的服务器。",
                    color = P.textMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            Spacer(Modifier.height(28.dp))
            ObButton(text = "进入对话", primary = true, enabled = valid) { onEnter(key.trim()) }
        }
    }
}
