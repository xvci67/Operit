package com.ai.assistance.operit.ui.hermes

import androidx.compose.animation.core.EaseInOut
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
 * 输入框的玻璃底：一层很淡的蓝色渐变、两团缓慢漂移的蓝色液体、一条顶部高光，
 * 以及第一次出现时从左上扫向右下的一道光。
 *
 * 这不是真玻璃——真玻璃要把背后的内容模糊掉，而 `Modifier.blur` 需要 API 31，
 * 设备是 Android 11（API 30）。所以这里只做出观感。
 *
 * 两团液体都画成椭圆，渐变中心显式给在圆心上：
 * 不给中心的径向渐变会以整块画布的中心为准，被图形边界切出一条竖直硬边。
 */
@Composable
fun HermesGlassInput(
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    /** 扫光进度 0..1；2 表示不画。由调用方驱动，扫完就停。 */
    sweep: Float = 2f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(radius)

    val transition = rememberInfiniteTransition(label = "hermes-liquid")
    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(26000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftA"
    )
    val driftB by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(34000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftB"
    )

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

                // 液体 A：左上一团，向右下漂
                blob(
                    cx = w * (0.09f + 0.359f * driftA),
                    cy = h * (-0.10f + 0.27f * driftA),
                    rx = w * 0.39f,
                    ry = h * 1.5f,
                    color = Color(0xFF6090FF),
                    alpha = 0.13f
                )
                // 液体 B：右上一团，向左上漂
                blob(
                    cx = w * (0.92f - 0.37f * driftB),
                    cy = h * (-0.35f - 0.231f * driftB),
                    rx = w * 0.42f,
                    ry = h * 1.65f,
                    color = Color(0xFF3C68E0),
                    alpha = 0.11f
                )

                // 顶部一条高光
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

                // 首次出现的扫光：从左上角斜着扫到右下角，被输入框的圆角裁掉
                val p = sweep
                if (p in 0f..1f) {
                    val bandW = w * 0.46f
                    val half = bandW / 2f
                    val reach = (w + h) * 0.7071f
                    val span = reach + bandW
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

/** 椭圆形的柔光团：中心最亮，到 72% 处淡到 0，再往外是透明的。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.blob(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    color: Color,
    alpha: Float
) {
    if (rx <= 0f || ry <= 0f) return
    withTransform({
        translate(cx, cy)
        scale(rx, ry, Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f), color.copy(alpha = 0f)),
                center = Offset.Zero,
                radius = 1f
            ),
            radius = 1f,
            center = Offset.Zero
        )
    }
}
