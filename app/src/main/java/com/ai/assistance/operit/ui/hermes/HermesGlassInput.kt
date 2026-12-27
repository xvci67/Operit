package com.ai.assistance.operit.ui.hermes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hermes composer surface: translucent blue glass with a slow blue liquid
 * drifting inside, plus a single sweep of light the first time it appears.
 *
 * ## Why this is not "real" glass
 *
 * Real glass means blurring what is behind it. `Modifier.blur` / `RenderEffect`
 * require API 31; the device is Android 11 (API 30). So this is a look-alike:
 * a faint blue vertical gradient, one highlight line on top, and a 1dp blue
 * border.
 *
 * ## Liquid
 *
 * Two very faint blue radial glows drifting by position only, one on a 26s
 * cycle and one on a 34s cycle. Deliberately slow and faint: the first preview
 * pass was far too strong and read as unnatural.
 *
 * ## Sweep
 *
 * Plays once, the moment the composer first appears after entering the chat
 * page, travelling diagonally from the top-left corner to the bottom-right
 * corner of the composer. Never loops.
 *
 * Both the liquid and the sweep are drawn inside a single `drawWithContent`,
 * so they cost no extra layout.
 */
@Composable
fun HermesGlassInput(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
    /** Play the sweep once, on first appearance */
    sweepOnce: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(radius)

    val transition = rememberInfiniteTransition(label = "hermes-liquid")
    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(26000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftA"
    )
    val driftB by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(34000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftB"
    )

    val sweep = remember { Animatable(if (sweepOnce) 0f else 2f) }
    LaunchedEffect(sweepOnce) {
        if (sweepOnce) {
            sweep.animateTo(1f, tween(1500))
            sweep.snapTo(2f)   // park it outside the visible range once done
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF4C7DFF).copy(alpha = 0.075f),
                        Color(0xFF3C60BE).copy(alpha = 0.050f),
                        Color(0xFF121A30).copy(alpha = 0.12f)
                    )
                )
            )
            .border(1.dp, Color(0xFF86A8FF).copy(alpha = 0.15f), shape)
            .drawWithContent {
                val w = size.width
                val h = size.height
                val blob = maxOf(w, h) * 0.85f

                // liquid blob A: drifts from the upper left towards the right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6090FF).copy(alpha = 0.13f),
                            Color(0xFF6090FF).copy(alpha = 0f)
                        ),
                        radius = blob
                    ),
                    radius = blob,
                    center = Offset(w * (-0.10f + 0.40f * driftA), h * (0.18f + 0.09f * driftA))
                )
                // liquid blob B: drifts from the right towards the left
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3C68E0).copy(alpha = 0.11f),
                            Color(0xFF3C68E0).copy(alpha = 0f)
                        ),
                        radius = blob
                    ),
                    radius = blob,
                    center = Offset(w * (0.95f - 0.42f * driftB), h * (0.82f - 0.07f * driftB))
                )

                // one highlight line along the top edge
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFD6E4FF).copy(alpha = 0.26f),
                            Color(0xFFD6E4FF).copy(alpha = 0.38f),
                            Color(0xFFD6E4FF).copy(alpha = 0.26f),
                            Color.Transparent
                        )
                    ),
                    size = Size(w, 1.dp.toPx())
                )

                // first-appearance sweep: a diagonal band travelling from the top-left
                // corner to the bottom-right corner of the composer, clipped by the box
                val p = sweep.value
                if (p in 0f..1f) {
                    val bandW = w * 0.46f
                    val half = bandW / 2f
                    val reach = (w + h) * 0.7071f      // composer extent along the travel direction
                    val span = reach + bandW           // full travel so the band enters and leaves completely
                    val travel = -span / 2f + span * p
                    val len = w + h
                    val env = when {
                        p < 0.12f -> p / 0.12f
                        p > 0.88f -> (1f - p) / 0.12f
                        else -> 1f
                    }
                    withTransform({
                        rotate(degrees = 45f, pivot = center)
                        translate(left = travel)
                    }) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFFBED6FF).copy(alpha = 0.10f * env),
                                    Color(0xFFE2EEFF).copy(alpha = 0.55f * env),
                                    Color(0xFFBED6FF).copy(alpha = 0.10f * env),
                                    Color.Transparent
                                ),
                                startX = -half,
                                endX = half
                            ),
                            topLeft = Offset(-half, -len),
                            size = Size(bandW, len * 2f)
                        )
                    }
                }

                drawContent()
            }
    ) {
        content()
    }
}
