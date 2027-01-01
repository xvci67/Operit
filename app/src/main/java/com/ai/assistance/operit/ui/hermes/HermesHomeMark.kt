package com.ai.assistance.operit.ui.hermes

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.R
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max

/*
 * 对话页的空态：一堆散开的小白点沿各自的弧线汇聚成图标，凝实，
 * 然后换成实心图标停在中间。不循环。
 *
 * 点的位置、弧线、先后和大小都用设计稿同一份数据、同一个随机序列，
 * 所以手机上的汇聚和预览是同一出戏。
 */

private const val IN_LEN = 0.30f      // 整体淡入
private const val DELAY0 = 0.16f      // 最早的点什么时候出发
private const val DELAY_MAX = 0.46f   // 各点出发的最大时间差
private const val FLY = 1.0f          // 每个点飞多久
private const val SOLID0 = 1.50f      // 开始凝实
private const val SOLID1 = 2.05f      // 凝实完成
private const val ICON0 = 1.85f       // 实心图标开始浮现
private const val ICON1 = 2.35f       // 实心图标完全盖住点阵
private const val END = 2.45f

/** 每个点的随机量，和预览里 decodeDots() 同序：起点 x、起点 y、出发延迟、弧度、起始半径、起始透明度。 */
private class DotRand {
    private var s = 20261227

    fun next(): Float {
        // 预览用的是 JS 的 `& 0x7fffffff`：先按双精度算乘加，再取低 31 位。
        val n = s.toDouble() * 1103515245.0 + 12345.0
        s = (n % 4294967296.0).toLong().toInt() and 0x7fffffff
        return (s % 100000) / 100000f
    }
}

private class DotMotion(
    val sx: Float,
    val sy: Float,
    val dl: Float,
    val cv: Float,
    val sr: Float,
    val sa: Float
)

private val motion: List<DotMotion> by lazy {
    val rnd = DotRand()
    HermesDots.points.map {
        val sx = rnd.next()
        val sy = rnd.next()
        val dl = rnd.next() * DELAY_MAX
        val cv = 0.22f + rnd.next() * 0.42f
        val sr = 0.6f + rnd.next() * 1.0f
        val sa = 0.34f + rnd.next() * 0.46f
        DotMotion(sx, sy, dl, cv, sr, sa)
    }
}

private fun seg(t: Float, a: Float, b: Float): Float =
    if (t <= a) 0f else if (t >= b) 1f else (t - a) / (b - a)

private fun easeInOut(x: Float): Float {
    val y = x.coerceIn(0f, 1f)
    return if (y < 0.5f) 4f * y * y * y else 1f - (-2f * y + 2f) * (-2f * y + 2f) * (-2f * y + 2f) / 2f
}

private fun DrawScope.gather(w: Float, cx: Float, cy: Float, t: Float, alpha: Float, dotsFade: Float) {
    val dots = HermesDots.points
    val kk = w / 150f
    val h = w * HermesMark.ASPECT
    val x0 = cx - w / 2f
    val y0 = cy - h / 2f
    val ain = seg(t, 0f, IN_LEN)
    if (ain <= 0.002f) return
    val bw = w * 2.1f
    val bh = w * 1.7f
    val bx0 = cx - bw / 2f
    val by0 = cy - bh / 2f
    val so = easeInOut(seg(t, SOLID0, SOLID1))
    val unit = 1.dp.toPx()
    for (i in dots.indices) {
        val d = dots[i]
        val m = motion[i]
        val t0 = DELAY0 + m.dl
        val p = easeInOut(seg(t, t0, t0 + FLY))
        val tx = x0 + d.x * w
        val ty = y0 + d.y * h
        val sx = bx0 + m.sx * bw
        val sy = by0 + m.sy * bh
        val dx = tx - sx
        val dy = ty - sy
        val qx = (sx + tx) / 2f - dy * m.cv
        val qy = (sy + ty) / 2f + dx * m.cv
        val v = 1f - p
        val px = v * v * sx + 2f * v * p * qx + p * p * tx
        val py = v * v * sy + 2f * v * p * qy + p * p * ty
        val rf = max(0.5f, d.r * kk) * (1f + 0.38f * so)
        val aa = d.a + (1f - d.a) * so
        val a = (m.sa + (aa - m.sa) * p) * ain * alpha * dotsFade
        if (a <= 0.003f) continue
        drawCircle(
            color = Color.White,
            radius = (m.sr + (rf - m.sr) * p) * unit,
            center = androidx.compose.ui.geometry.Offset(px, py),
            alpha = a.coerceIn(0f, 1f)
        )
    }
}

/**
 * 空态图标。占位 104dp 宽、71dp 高；点阵在它周围 2.1 × 1.7 倍的范围内散开再汇聚。
 */
@Composable
fun HermesHomeMark(
    modifier: Modifier = Modifier,
    replayKey: Any? = Unit
) {
    val context = LocalContext.current
    val glyph = remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.hermes_glyph).asImageBitmap()
    }
    val clock = remember(replayKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(replayKey) {
        clock.floatValue = 0f
        val start = SystemClock.elapsedRealtime()
        while (true) {
            withTimeoutOrNull(34L) { withFrameNanos { } }
            val sec = (SystemClock.elapsedRealtime() - start) / 1000f
            clock.floatValue = sec.coerceAtMost(END)
            if (sec >= END) break
        }
    }

    val t = clock.floatValue
    Box(modifier.size(218.dp, 177.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 104.dp.toPx()
            val icon = seg(t, ICON0, ICON1)
            gather(
                w = w,
                cx = size.width / 2f,
                cy = size.height / 2f,
                t = t,
                alpha = 1f,
                dotsFade = 1f - icon
            )
            if (icon > 0f) {
                val h = w * HermesMark.ASPECT
                drawImage(
                    image = glyph,
                    dstOffset = androidx.compose.ui.unit.IntOffset(
                        ((size.width - w) / 2f).toInt(),
                        ((size.height - h) / 2f).toInt()
                    ),
                    dstSize = androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()),
                    alpha = icon
                )
            }
        }
    }
}
