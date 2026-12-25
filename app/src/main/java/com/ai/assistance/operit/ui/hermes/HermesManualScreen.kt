package com.ai.assistance.operit.ui.hermes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R

private data class ManualSection(val title: String, val body: String)

private val MANUAL = listOf(
    ManualSection(
        "先填密钥",
        "设置 → 服务商 → 密钥，粘贴后点保存。再点「重启引擎」，右上角变绿就是好了。"
    ),
    ManualSection(
        "它能对手机做什么",
        "读屏、点按、滑动、长按、打字、按返回键、截图、打开应用、读通知、发通知。" +
            "需要先在系统里给它开「无障碍」，否则只有看和开应用能用。"
    ),
    ManualSection(
        "传图片",
        "输入框左边的加号，选一张图。它会跟文字一起发给模型，模型能直接看到图。"
    ),
    ManualSection(
        "思考窗口",
        "它在想的时候会自动展开一个窗口往下滚，想完自己合上。想再看看就点一下标题栏。"
    ),
    ManualSection(
        "工具卡片",
        "每个工具调用是一张从右滑进来的卡片。点一下能看参数和结果，绿色是成功，红色是失败。"
    ),
    ManualSection(
        "插件",
        "把插件文件夹放到 Download/Hermes/plugins/<插件名>/，到「插件」页打开开关，" +
            "重启引擎后生效。官方插件装上就能用。"
    ),
    ManualSection(
        "模式",
        "创造模式先出方案再动手；只读、工作区可写、完全访问按风险从低到高排列。切换后要重启引擎。"
    ),
    ManualSection(
        "数据在哪",
        "聊天记录只存这台手机上，没有账号也不上云。密钥存在应用自己的目录里。"
    ),
    ManualSection(
        "改完配置没反应",
        "配置在重启引擎之后才生效。卡住的时候把应用从最近任务里划掉重开。"
    )
)

@Composable
fun HermesManualScreen(
    c: HermesTokens.Colors = HermesTokens.colors(androidx.compose.foundation.isSystemInDarkTheme()),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        MANUAL.forEach { s ->
            Text(
                text = s.title,
                color = c.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.body,
                color = c.textSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(20.dp))
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
fun HermesAboutScreen(
    c: HermesTokens.Colors = HermesTokens.colors(androidx.compose.foundation.isSystemInDarkTheme()),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.whale_alpha),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(84.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(text = "Hermes", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "跑在手机上的 DeepSeek Harness",
            color = c.textSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(c.primary, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(text = "内核 DSHA 0.2.0-rc.2 · MIT", color = c.textMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "个人自用，不联网同步，不收集任何数据",
            color = c.textFaint,
            fontSize = 12.sp
        )
    }
}
