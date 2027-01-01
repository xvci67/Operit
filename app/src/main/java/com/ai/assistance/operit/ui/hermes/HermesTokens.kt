package com.ai.assistance.operit.ui.hermes

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Design tokens. The app is a near-black surface with one blue accent; the values below are
 * the ones the approved design uses, so the phone and the preview read the same.
 */
object HermesTokens {

    object Palette {
        // surfaces
        val bg = Color(0xFF0B0C0E)
        val bgDeep = Color(0xFF07080A)
        val bgGlow = Color(0xFF101113)
        val surface = Color(0xFF111316)
        val surfaceHigh = Color(0xFF181A1E)
        val surfacePress = Color(0xFF202327)
        val panel = Color(0xFF15161A)
        val panel2 = Color(0xFF1B1C20)
        val panel3 = Color(0xFF24262B)

        // hairlines
        val outline = Color(0xFF25282D)
        val outlineStrong = Color(0xFF33373D)
        val line = Color.White.copy(alpha = 0.06f)
        val line2 = Color.White.copy(alpha = 0.10f)
        val line3 = Color.White.copy(alpha = 0.17f)

        // text
        val text = Color(0xFFECEEF1)
        val textSecondary = Color(0xFFA2A7AF)
        val textMuted = Color(0xFF6D727B)
        val textFaint = Color(0xFF4A4E56)

        // accent
        val primary = Color(0xFF4C7DFF)
        val primaryHi = Color(0xFF86A8FF)
        val primaryDeep = Color(0xFF132038)
        val primaryLine = Color(0xFF2A4B85)
        val blueWash = Color(0xFF4C7DFF).copy(alpha = 0.14f)
        val accent = Color(0xFF86A8FF)
        val danger = Color(0xFFE05A52)
        val success = Color(0xFF46B37F)

        val glassFillTop = Color.White.copy(alpha = 0.065f)
        val glassFillBottom = Color.White.copy(alpha = 0.028f)

        val glassStrokeTop = Color.White.copy(alpha = 0.14f)
        val glassStrokeBottom = Color.White.copy(alpha = 0.045f)

        val pressOverlay = Color.White.copy(alpha = 0.06f)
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
        bg = Palette.bg,
        bgDeep = Palette.bgDeep,
        surface = Palette.surface,
        surfaceHigh = Palette.surfaceHigh,
        outline = Palette.outline,
        outlineStrong = Palette.outlineStrong,
        text = Palette.text,
        textSecondary = Palette.textSecondary,
        textMuted = Palette.textMuted,
        textFaint = Palette.textFaint,
        primary = Palette.primary,
        primaryHi = Palette.primaryHi,
        primaryDeep = Palette.primaryDeep,
        primaryLine = Palette.primaryLine,
        danger = Palette.danger,
        success = Palette.success
    )

    /**
     * The design is dark only. The parameter stays so existing call sites compile; the light
     * set was dropped because every approved screen is drawn on the near-black surface.
     */
    fun colors(dark: Boolean = true): Colors = darkColors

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
        val out: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

        const val DUR_FAST = 120
        const val DUR_BASE = 220
        const val DUR_SLOW = 320

        const val PRESS_SCALE = 0.97f
    }
}

/** Mark geometry shared by the splash (which lands on it) and the bars that own it. */
object HermesMark {
    const val ASPECT = 524f / 768f
    val width: Dp = 26.dp
    val height: Dp = 26.dp * ASPECT
}
