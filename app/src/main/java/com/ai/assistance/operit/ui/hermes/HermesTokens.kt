package com.ai.assistance.operit.ui.hermes

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object HermesTokens {

    object Palette {
        val bg = Color(0xFF0B0C0E)
        val bgDeep = Color(0xFF07080A)
        val bgGlow = Color(0xFF111316)
        val surface = Color(0xFF111316)
        val surfaceHigh = Color(0xFF181A1E)
        val surfacePress = Color(0xFF202327)
        val outline = Color(0xFF25282D)
        val outlineStrong = Color(0xFF33373D)
        val text = Color(0xFFECEEF2)
        val textSecondary = Color(0xFFA2A8B2)
        val textMuted = Color(0xFF6A7079)
        val textFaint = Color(0xFF454A52)
        val primary = Color(0xFF4D8DFF)
        val primaryHi = Color(0xFF7FB0FF)
        val primaryDeep = Color(0xFF132038)
        val primaryLine = Color(0xFF2A4B85)
        val accent = Color(0xFF7FB0FF)
        val danger = Color(0xFFE5534B)
        val success = Color(0xFF3FB27F)

        val glassFillTop = Color.White.copy(alpha = 0.065f)
        val glassFillBottom = Color.White.copy(alpha = 0.028f)

        val glassStrokeTop = Color.White.copy(alpha = 0.14f)
        val glassStrokeBottom = Color.White.copy(alpha = 0.045f)

        val pressOverlay = Color.White.copy(alpha = 0.06f)
    }

    object Light {
        val bg = Color(0xFFF1F1EE)
        val surface = Color(0xFFFAFAF8)
        val surfaceHigh = Color(0xFFE6E6E1)
        val outline = Color(0xFFD0D0C9)
        val text = Color(0xFF1C1C1E)
        val textSecondary = Color(0xFF62636A)
        val textMuted = Color(0xFF8A8B91)
        val primary = Color(0xFF2F7CF6)
        val danger = Color(0xFFC73832)
    }

    /** Every colour role the chat surface needs, in one value class. */
    data class Colors(
        val bg: Color,
        val bgDeep: Color,
        val surface: Color,
        val surfaceHigh: Color,
        val outline: Color,
        val outlineStrong: Color,
        val text: Color,
        val textSecondary: Color,
        val textMuted: Color,
        val textFaint: Color,
        val primary: Color,
        val primaryHi: Color,
        val primaryDeep: Color,
        val primaryLine: Color,
        val danger: Color,
        val success: Color
    )

    private val darkColors = Colors(
        bg = Color(0xFF0B0C0E),
        bgDeep = Color(0xFF07080A),
        surface = Color(0xFF111316),
        surfaceHigh = Color(0xFF181A1E),
        outline = Color(0xFF25282D),
        outlineStrong = Color(0xFF33373D),
        text = Color(0xFFECEEF2),
        textSecondary = Color(0xFFA2A8B2),
        textMuted = Color(0xFF6A7079),
        textFaint = Color(0xFF454A52),
        primary = Color(0xFF4D8DFF),
        primaryHi = Color(0xFF7FB0FF),
        primaryDeep = Color(0xFF132038),
        primaryLine = Color(0xFF2A4B85),
        danger = Color(0xFFE5534B),
        success = Color(0xFF3FB27F)
    )

    private val lightColors = Colors(
        bg = Color(0xFFF4F6FA),
        bgDeep = Color(0xFFEAEDF3),
        surface = Color(0xFFFFFFFF),
        surfaceHigh = Color(0xFFE8ECF3),
        outline = Color(0xFFD5DBE6),
        outlineStrong = Color(0xFFB9C2D1),
        text = Color(0xFF12161C),
        textSecondary = Color(0xFF49525F),
        textMuted = Color(0xFF76808E),
        textFaint = Color(0xFFA3ACB9),
        primary = Color(0xFF2F7CF6),
        primaryHi = Color(0xFF1D5FCC),
        primaryDeep = Color(0xFFE2ECFF),
        primaryLine = Color(0xFF9CC0FA),
        danger = Color(0xFFC73832),
        success = Color(0xFF2E9E6B)
    )

    /** Dark theme by default; the light set follows the system setting. */
    fun colors(dark: Boolean): Colors = if (dark) darkColors else lightColors

    object Radius {
        val xs: Dp = 8.dp
        val sm: Dp = 12.dp
        val md: Dp = 16.dp
        val lg: Dp = 22.dp
        val xl: Dp = 28.dp
        val full: Dp = 999.dp
    }

    object Spacing {
        val xxs: Dp = 2.dp
        val xs: Dp = 4.dp
        val sm: Dp = 8.dp
        val md: Dp = 12.dp
        val base: Dp = 16.dp
        val lg: Dp = 20.dp
        val xl: Dp = 24.dp
        val xxl: Dp = 32.dp
    }

    object Stroke {
        val thin: Dp = 1.dp
        val hairline: Dp = 0.5.dp

        val cardElevation: Dp = 10.dp
        val sheetElevation: Dp = 18.dp
    }

    object Motion {
        val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val decelerate: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
        val spring: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

        const val DUR_FAST = 120
        const val DUR_BASE = 220
        const val DUR_SLOW = 320

        const val PRESS_SCALE = 0.97f
    }
}
