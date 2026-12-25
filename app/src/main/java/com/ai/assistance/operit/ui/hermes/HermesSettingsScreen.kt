package com.ai.assistance.operit.ui.hermes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HermesSettingsState(
    val apiKey: String,
    val model: String,
    val permission: String,
    val mode: String,
    val baseUrl: String = "",
    val reasoningEffort: String = "",
    val maxTokens: Int = 0
)

/** Providers the user can pick; the address field stays editable for anything else. */
private data class Provider(val id: String, val title: String, val baseUrl: String)

private val PROVIDERS = listOf(
    Provider("deepseek", "DeepSeek 官方", "https://api.deepseek.com"),
    Provider("custom", "自己填地址", "")
)

private val MODELS = listOf("deepseek-flash", "deepseek-v4-pro")

@Composable
fun HermesSettingsScreen(
    state: HermesSettingsState,
    engineAlive: Boolean,
    onSaveKey: (String) -> Unit,
    onSaveModel: (String) -> Unit,
    onSaveBaseUrl: (String) -> Unit,
    onSavePermission: (String) -> Unit,
    onSaveMode: (String) -> Unit,
    onSaveEffort: (String) -> Unit = {},
    onSaveMaxTokens: (Int) -> Unit = {},
    onRestart: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = HermesTokens.colors(androidx.compose.foundation.isSystemInDarkTheme())
    var key by remember(state.apiKey) { mutableStateOf(state.apiKey) }
    var model by remember(state.model) { mutableStateOf(state.model) }
    var baseUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var maxTokens by remember(state.maxTokens) { mutableStateOf(if (state.maxTokens > 0) state.maxTokens.toString() else "") }
    var reveal by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val keyOk = key.trim().length >= 20
    val provider = if (baseUrl.isBlank() || baseUrl.startsWith("https://api.deepseek.com")) PROVIDERS[0] else PROVIDERS[1]

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(14.dp))
        GroupTitle("服务商", c)

        HermesChoice(
            options = PROVIDERS.map { Triple(it.id, it.title, it.baseUrl.ifEmpty { "任意兼容地址" }) },
            selected = provider.id,
            c = c,
            onSelect = { id ->
                val picked = PROVIDERS.first { it.id == id }
                if (picked.baseUrl.isNotEmpty()) {
                    baseUrl = picked.baseUrl
                    onSaveBaseUrl(baseUrl)
                    note = "接口地址已改成 " + picked.baseUrl
                }
            }
        )

        Spacer(Modifier.height(12.dp))
        HermesField(
            label = "接口地址",
            value = baseUrl,
            placeholder = "https://api.deepseek.com",
            secret = false,
            c = c,
            onValueChange = { baseUrl = it }
        )
        HermesButton(
            text = "保存接口地址",
            enabled = true,
            primary = false,
            c = c,
            onClick = {
                onSaveBaseUrl(baseUrl.trim())
                note = "接口地址已保存"
            }
        )

        Spacer(Modifier.height(22.dp))
        GroupTitle("密钥", c)

        HermesField(
            label = "API Key",
            value = key,
            placeholder = "sk-...",
            secret = !reveal,
            c = c,
            onValueChange = { key = it }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (keyOk) "格式看起来对" else "至少 20 位",
                color = if (keyOk) c.success else c.textFaint,
                fontSize = 11.5.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (reveal) "隐藏" else "显示",
                color = c.primary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { reveal = !reveal }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }

        HermesButton(
            text = "保存密钥",
            enabled = keyOk,
            primary = true,
            c = c,
            onClick = {
                onSaveKey(key.trim())
                note = "密钥已保存"
            }
        )

        Spacer(Modifier.height(22.dp))
        GroupTitle("模型", c)

        HermesChoice(
            options = MODELS.map { Triple(it, it, if (it.contains("pro")) "更强、更贵" else "快、便宜") },
            selected = if (MODELS.contains(model)) model else "",
            c = c,
            onSelect = {
                model = it
                onSaveModel(it)
                note = "模型已改成 $it"
            }
        )

        Spacer(Modifier.height(22.dp))
        GroupTitle("高级", c)

        HermesChoice(
            options = listOf(
                Triple("off", "不思考", "最快"),
                Triple("low", "轻度思考", "默认偏快"),
                Triple("high", "深入思考", "默认"),
                Triple("max", "最深思考", "最慢最贵")
            ),
            selected = state.reasoningEffort.ifEmpty { "high" },
            c = c,
            onSelect = {
                onSaveEffort(it)
                note = "思考强度已改，重启引擎后生效"
            }
        )

        Spacer(Modifier.height(12.dp))
        HermesField(
            label = "最大输出长度（留空用默认）",
            value = maxTokens,
            placeholder = "例如 8192",
            secret = false,
            c = c,
            onValueChange = { v -> maxTokens = v.filter { it.isDigit() }.take(7) }
        )
        HermesButton(
            text = "保存最大长度",
            enabled = true,
            primary = false,
            c = c,
            onClick = {
                onSaveMaxTokens(maxTokens.toIntOrNull() ?: 0)
                note = "最大长度已保存，重启引擎后生效"
            }
        )

        Spacer(Modifier.height(22.dp))
        GroupTitle("手机权限", c)

        HermesChoice(
            options = listOf(
                Triple("STANDARD", "普通", "只能看，不能操作"),
                Triple("ACCESSIBILITY", "无障碍", "能看屏、点按、滑屏"),
                Triple("ROOT", "Root", "全部能力")
            ),
            selected = state.permission,
            c = c,
            onSelect = { onSavePermission(it) }
        )

        Spacer(Modifier.height(22.dp))
        GroupTitle("DSHA 模式", c)

        HermesChoice(
            options = listOf(
                Triple("plan", "创造模式", "先出方案再动手"),
                Triple("read-only", "只读", "能看不能改"),
                Triple("workspace-write", "工作区可写", "能改工作区"),
                Triple("danger-full-access", "完全访问", "什么都能做")
            ),
            selected = state.mode,
            c = c,
            onSelect = { onSaveMode(it) }
        )

        Spacer(Modifier.height(26.dp))
        GroupTitle("引擎", c)

        HermesButton(
            text = if (engineAlive) "重启引擎（改完配置生效）" else "启动引擎",
            enabled = true,
            primary = false,
            c = c,
            onClick = {
                onRestart()
                note = "正在重启引擎"
            }
        )

        AnimatedVisibility(visible = note.isNotEmpty()) {
            Text(
                text = note,
                color = c.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun GroupTitle(text: String, c: HermesTokens.Colors) {
    Text(
        text = text,
        color = c.textFaint,
        fontSize = 11.sp,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun HermesField(
    label: String,
    value: String,
    placeholder: String,
    secret: Boolean,
    c: HermesTokens.Colors,
    onValueChange: (String) -> Unit
) {
    Column {
        Text(text = label, color = c.textSecondary, fontSize = 12.5.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface, RoundedCornerShape(12.dp))
                .border(1.dp, c.outline, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = c.textFaint, fontSize = 14.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 14.sp),
                cursorBrush = SolidColor(c.primary),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HermesButton(
    text: String,
    enabled: Boolean,
    primary: Boolean,
    c: HermesTokens.Colors,
    onClick: () -> Unit
) {
    val fill = when {
        !enabled -> c.surfaceHigh
        primary -> c.primary
        else -> c.surface
    }
    val ink = when {
        !enabled -> c.textFaint
        primary -> c.bg
        else -> c.text
    }
    Box(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .height(44.dp)
            .background(fill, RoundedCornerShape(12.dp))
            .border(1.dp, if (primary && enabled) c.primary else c.outline, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = ink, fontSize = 14.sp)
    }
}

@Composable
private fun HermesChoice(
    options: List<Triple<String, String, String>>,
    selected: String,
    c: HermesTokens.Colors,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, title, desc) ->
            val on = id == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (on) c.primaryDeep else c.surface, RoundedCornerShape(12.dp))
                    .border(1.dp, if (on) c.primaryLine else c.outline, RoundedCornerShape(12.dp))
                    .clickable { onSelect(id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (on) c.primary else c.outlineStrong, CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, color = c.text, fontSize = 14.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(text = desc, color = c.textMuted, fontSize = 11.5.sp)
                }
            }
        }
    }
}
