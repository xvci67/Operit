package com.ai.assistance.operit.ui.hermes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * 开机动画，与设计稿逐帧对应（时间单位：秒）。
 *
 *   0.10 – 0.70  灰色图标淡入（白 46%）
 *   0.80 – 2.20  一道光从左上扫向右下：扫过的地方图标变成纯白，HERMES 字样被照出来
 *   2.34 – 2.62  字样上移淡出
 *   2.50 – 3.35  图标沿弧线飞向左上角并减速，缩到目标图标大小
 *   3.10 – 3.55  黑场退掉，露出底下的页面
 *
 * 图标落点由调用方给出，所以它会正好停在底下页面左上角的图标上。
 */

private const val DIM0 = 0.10f
private const val DIM1 = 0.70f
private const val BEAM0 = 0.80f
private const val BEAM1 = 2.20f
private const val WOUT0 = 2.34f
private const val WOUT1 = 2.62f
private const val MOVE0 = 2.50f
private const val MOVE1 = 3.35f
private const val BLACK0 = 3.10f
private const val BLACK1 = 3.55f
private const val TOTAL = 3.55f

/** 光束方向：水平线往下 38°，左上 → 右下。 */
private const val BEAM_ANGLE = 38f

private const val MARK_WIDTH_DP = 260f

private var splashConsumedMs = 0f

private fun seg(t: Float, a: Float, b: Float): Float =
    if (t <= a) 0f else if (t >= b) 1f else (t - a) / (b - a)

private fun easeInOut(x: Float): Float {
    val y = x.coerceIn(0f, 1f)
    return if (y < 0.5f) 4f * y * y * y else 1f - (-2f * y + 2f).pow(3) / 2f
}

private fun easeOut(x: Float): Float {
    val y = x.coerceIn(0f, 1f)
    return 1f - (1f - y).pow(3)
}

/** Region { p : (p - o) · d <= dist } — everything the beam front has already passed. */
private fun behind(dist: Float, ox: Float, oy: Float, tx: Float, ty: Float, ext: Float): Path {
    val px = ox + tx * dist
    val py = oy + ty * dist
    val ex = -ty * ext
    val ey = tx * ext
    return Path().apply {
        moveTo(px + ex, py + ey)
        lineTo(px - ex, py - ey)
        lineTo(px - ex - tx * 2f * ext, py - ey - ty * 2f * ext)
        lineTo(px + ex - tx * 2f * ext, py + ey - ty * 2f * ext)
        close()
    }
}

private fun profile(points: Array<Pair<Float, Float>>, x: Float): Float {
    if (x <= points[0].first) return points[0].second
    for (i in 1 until points.size) {
        val (x0, y0) = points[i - 1]
        val (x1, y1) = points[i]
        if (x <= x1) return y0 + (y1 - y0) * ((x - x0) / (x1 - x0))
    }
    return 0f
}

private const val BEAM_W = 350
private const val BEAM_H = 750

/**
 * The beam itself: three stacked layers (haze, glow, core) across its width, fading out
 * toward both ends along its length. Built once; it only moves and rotates afterwards.
 */
private fun buildBeam(): ImageBitmap {
    val core = arrayOf(
        0f to 0.62f, 4f to 0.572f, 8f to 0.45f, 12f to 0.302f, 16f to 0.172f,
        20f to 0.084f, 24f to 0.035f, 28f to 0.012f, 32f to 0.004f, 34f to 0f
    )
    val glow = arrayOf(
        0f to 0.34f, 10f to 0.322f, 20f to 0.272f, 30f to 0.206f, 40f to 0.14f, 50f to 0.085f,
        60f to 0.046f, 70f to 0.022f, 80f to 0.010f, 90f to 0.004f, 92f to 0f
    )
    val haze = arrayOf(
        0f to 0.15f, 25f to 0.145f, 50f to 0.131f, 75f to 0.110f, 100f to 0.086f, 125f to 0.063f,
        150f to 0.043f, 175f to 0.027f, 200f to 0.016f, 225f to 0.009f, 250f to 0.005f, 252f to 0f
    )
    val ends = arrayOf(
        0f to 0f, 0.08f to 0.22f, 0.20f to 0.62f, 0.36f to 1f,
        0.64f to 1f, 0.80f to 0.62f, 0.92f to 0.22f, 1f to 0f
    )
    val px = IntArray(BEAM_W * BEAM_H)
    for (y in 0 until BEAM_H) {
        val along = profile(ends, (y + 0.5f) / BEAM_H)
        if (along <= 0f) continue
        for (x in 0 until BEAM_W) {
            val d = abs((x + 0.5f) / BEAM_W * 700f - 350f)
            val ca = profile(core, d)
            val ga = profile(glow, d)
            val ha = profile(haze, d)
            val a = 1f - (1f - ca) * (1f - ga) * (1f - ha)
            if (a * along < 0.003f) continue
            // haze over black, then glow, then core — each layer is drawn over the one below
            var r = 160f * ha
            var g = 190f * ha
            var b = 255f * ha
            r = 220f * ga + r * (1f - ga)
            g = 232f * ga + g * (1f - ga)
            b = 255f * ga + b * (1f - ga)
            r = 255f * ca + r * (1f - ca)
            g = 255f * ca + g * (1f - ca)
            b = 255f * ca + b * (1f - ca)
            val alpha = (a * along * 255f).roundToInt().coerceIn(0, 255)
            val rr = (r / a).roundToInt().coerceIn(0, 255)
            val gg = (g / a).roundToInt().coerceIn(0, 255)
            val bb = (b / a).roundToInt().coerceIn(0, 255)
            px[y * BEAM_W + x] = (alpha shl 24) or (rr shl 16) or (gg shl 8) or bb
        }
    }
    return Bitmap.createBitmap(px, BEAM_W, BEAM_H, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private val SOFT_ALPHA = floatArrayOf(1f, 0.55f, 0.40f, 0.28f)

/**
 * @param landing centre (px) of the icon the mark flies to; it must be where the page
 *   underneath draws its own mark.
 * @param landingWidth width (px) of that icon.
 */
@Composable
fun HermesSplash(
    landing: Offset,
    landingWidth: Float,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val glyph = remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.hermes_glyph).asImageBitmap()
    }
    val beam = remember { buildBeam() }
    val measurer = rememberTextMeasurer()
    val clock = remember { mutableFloatStateOf(splashConsumedMs) }
    var skip by remember { mutableStateOf(false) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        var virtual = splashConsumedMs.coerceIn(0f, TOTAL * 1000f)
        var lastWall = SystemClock.elapsedRealtime()
        while (true) {
            withTimeoutOrNull(34L) { withFrameNanos { } }
            val wall = SystemClock.elapsedRealtime()
            val dt = (wall - lastWall).coerceIn(0L, 64L).toFloat()
            lastWall = wall
            virtual = if (skip) TOTAL * 1000f else (virtual + dt).coerceAtMost(TOTAL * 1000f)
            splashConsumedMs = virtual
            clock.floatValue = virtual
            if (virtual >= TOTAL * 1000f) break
        }
        finished()
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { skip = true } }
    ) {
        val t = clock.floatValue / 1000f
        val w = size.width
        val h = size.height
        val ext = (w + h) * 3f

        val markW = MARK_WIDTH_DP.dp.toPx()
        val markH = markW * HermesMark.ASPECT
        val cx0 = w / 2f
        val cy0 = h * 0.44f

        // ── word layout ──
        val letter = 8.8.sp.toPx()
        val baseStyle = TextStyle(
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 8.8.sp
        )
        val plain = measurer.measure(AnnotatedString("HERMES"), baseStyle)
        val ww = plain.size.width.toFloat()
        val wh = plain.size.height.toFloat()
        val wordTop = h * 0.565f
        val wordX = (w - (ww - letter)) / 2f
        val wcy = wordTop + wh / 2f

        // ── beam path ──
        val rad = Math.toRadians(BEAM_ANGLE.toDouble()).toFloat()
        val tx = cos(rad)
        val ty = sin(rad)
        val bcx = w / 2f
        val bcy = (cy0 + wcy) / 2f
        val travel = 900.dp.toPx()
        val u = seg(t, BEAM0, BEAM1)
        val front = (2f * u - 1f) * travel
        val env = seg(t, BEAM0, BEAM0 + 0.10f) * (1f - seg(t, BEAM1 - 0.10f, BEAM1))

        // ── black field ──
        val black = 1f - easeInOut(seg(t, BLACK0, BLACK1))
        if (black > 0f) drawRect(Color.Black, alpha = black)

        // ── mark: dim, then lit behind the beam front ──
        val mv = easeOut(seg(t, MOVE0, MOVE1))
        val v = 1f - mv
        val gx = v * v * cx0 + 2f * v * mv * (w * 0.30f) + mv * mv * landing.x
        val gy = v * v * cy0 + 2f * v * mv * (h * 0.36f) + mv * mv * landing.y
        val gw = markW + (landingWidth - markW) * mv
        val gh = gw * HermesMark.ASPECT
        val dst = IntOffset((gx - gw / 2f).roundToInt(), (gy - gh / 2f).roundToInt())
        val dstSize = IntSize(gw.roundToInt(), gh.roundToInt())

        val dim = 0.46f * easeInOut(seg(t, DIM0, DIM1))
        if (dim > 0f) {
            drawImage(image = glyph, dstOffset = dst, dstSize = dstSize, alpha = dim)
        }
        if (t >= BEAM0) {
            if (u >= 1f) {
                drawImage(image = glyph, dstOffset = dst, dstSize = dstSize)
            } else {
                val off = (cx0 - bcx) * tx + (cy0 - bcy) * ty
                val soft = 0.16f * (markW * tx + markH * ty)
                for (i in SOFT_ALPHA.indices) {
                    val k = soft * (1f - i / (SOFT_ALPHA.size - 1f))
                    clipPath(behind(front - off - k, bcx, bcy, tx, ty, ext)) {
                        drawImage(image = glyph, dstOffset = dst, dstSize = dstSize, alpha = SOFT_ALPHA[i])
                    }
                }
            }
        }

        // ── word: metallic, lit by the same front, with a highlight riding on it ──
        val wo = easeInOut(seg(t, WOUT0, WOUT1))
        if (t >= BEAM0 && wo < 1f) {
            val offW = (w / 2f - bcx) * tx + (wcy - bcy) * ty
            val lw = ww * tx + wh * ty
            val softW = 0.10f * lw
            val along = front - offW
            val top = Offset(wordX, wordTop - 6.dp.toPx() * wo)
            val out = 1f - wo
            val metal = measurer.measure(
                AnnotatedString("HERMES"),
                baseStyle.copy(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFF1F3F6),
                            Color(0xFFC6CBD3),
                            Color(0xFFE4E7EC),
                            Color(0xFFFFFFFF)
                        ),
                        startY = 0f,
                        endY = wh
                    )
                )
            )
            val reach = 0.09f * lw
            val hi = measurer.measure(
                AnnotatedString("HERMES"),
                baseStyle.copy(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.92f), Color.Transparent),
                        start = Offset(ww / 2f + tx * (along - reach), wh / 2f + ty * (along - reach)),
                        end = Offset(ww / 2f + tx * (along + reach), wh / 2f + ty * (along + reach))
                    )
                )
            )
            for (i in SOFT_ALPHA.indices) {
                val k = softW * (1f - i / (SOFT_ALPHA.size - 1f))
                clipPath(behind(front - offW - k, bcx, bcy, tx, ty, ext)) {
                    drawText(textLayoutResult = metal, topLeft = top, alpha = out * SOFT_ALPHA[i])
                }
            }
            clipPath(behind(front - offW, bcx, bcy, tx, ty, ext)) {
                drawText(textLayoutResult = hi, topLeft = top, alpha = out)
            }
        }

        // ── the beam ──
        if (env > 0f) {
            withTransform({
                translate(bcx + tx * front, bcy + ty * front)
                rotate(BEAM_ANGLE, Offset.Zero)
            }) {
                drawImage(
                    image = beam,
                    dstOffset = IntOffset((-350.dp).toPx().roundToInt(), (-750.dp).toPx().roundToInt()),
                    dstSize = IntSize((700.dp).toPx().roundToInt(), (1500.dp).toPx().roundToInt()),
                    alpha = env
                )
            }
        }
    }
}
