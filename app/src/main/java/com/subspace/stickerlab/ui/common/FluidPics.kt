package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()
/** Deep water behind the light tone. */
private val DEEP = Color(0xFF2F9DBB)

/** A soap bubble: its skin and the light on it. */
private fun DrawScope.soap(x: Float, y: Float, r: Float, c: Color, wide: Float = 1f) {
    if (r < 1f) return
    drawOval(c, Offset(x - r * wide, y - r / wide), Size(2 * r * wide, 2 * r / wide), alpha = 0.22f)
    drawOval(c, Offset(x - r * wide, y - r / wide), Size(2 * r * wide, 2 * r / wide), style = Stroke((r * 0.16f).coerceIn(2.5f, 5f)))
    drawArc(c, 190f, 60f, false, Offset(x - r * 0.62f * wide, y - r * 0.62f / wide), Size(1.24f * r * wide, 1.24f * r / wide), style = Stroke((r * 0.2f).coerceIn(2f, 6f), cap = StrokeCap.Round))
}

/** The way of a wave from left to right around [y]. */
private fun wave(y: Float, high: Float, many: Float, shift: Float = 0f, second: Float = 0f) = Path().apply {
    for (q in 0..60) { val u = q / 60f; val v = y - high * sin(TAU * (many * u + shift)) - second * sin(TAU * (many * 2.6f * u + 0.2f)); if (q == 0) moveTo(4f, v) else lineTo(4f + 92f * u, v) }
}
private fun Path.toBottom(y: Float) = apply { lineTo(96f, y); lineTo(4f, y); close() }

/** A stream that comes in straight and ends in a curl of [turns] rounds, [up] or down. */
private fun curl(y: Float, long: Float, r: Float, turns: Float, up: Boolean) = Path().apply {
    val d = if (up) -1f else 1f
    moveTo(6f, y); lineTo(long, y)
    if (r > 0.5f) for (q in 1..40) { val u = q / 40f; val a = TAU * turns * u; val far = r * (1f - 0.75f * u); lineTo(long + far * sin(a), y + d * (r - far * cos(a))) }
}

/** The pictures for falling water, bubbles and waves of color ([BubblePic.TURBULENCE] and on), on 100 x 100. */
internal fun DrawScope.drawFluid(pic: BubblePic, k: BubbleLook, front: Color, mark: Color, line: Color) {
    val t = k.t.coerceIn(0f, 1f)
    val round = StrokeCap.Round
    when (pic) {
        // streams side by side: even at first, then they curl up against each other
        BubblePic.TURBULENCE -> {
            val u = kotlin.math.sqrt(t); val way = Stroke(6f, cap = round, join = StrokeJoin.Round)
            for (up in listOf(true, false)) drawPath(curl(if (up) 34f else 66f, 94f - 20f * u, 16f * u, 0.4f + 0.95f * u, up), mark, style = way)
            drawPath(Path().apply { for (q in 0..50) { val x = q / 50f; val y = 50f + 9f * u * x * sin(TAU * 1.6f * x); if (q == 0) moveTo(6f, y) else lineTo(6f + (86f - 26f * u) * x, y) } }, front, style = way)
        }
        BubblePic.EDDY -> drawPath(Path().apply {
            val turns = 1f + 1.6f * t
            for (q in 0..90) { val u = q / 90f; val a = TAU * turns * u; val r = (16f + 28f * t) * u; val x = 50f + r * cos(a); val y = 50f + r * sin(a); if (q == 0) moveTo(x, y) else lineTo(x, y) }
        }, front, style = Stroke(7f, cap = round, join = StrokeJoin.Round))
        // over a ledge: from a few threads to a full sheet, or so many falls
        BubblePic.WATERFALL, BubblePic.FALL_WIDE -> {
            val rock = lerp(mark, Color.Black, 0.45f)
            if (pic == BubblePic.FALL_WIDE) {
                val h = 8f + 34f * t
                drawRoundRect(rock, Offset(4f, 10f), Size(92f, 13f), CornerRadius(5f))
                drawPath(Path().apply { moveTo(50f - h, 16f); lineTo(50f + h, 16f); lineTo(50f + h, 70f); lineTo(50f - h, 70f); close() }, Brush.verticalGradient(listOf(front, mark), startY = 16f, endY = 70f))
                val y = 86f; drawLine(front, Offset(50f - h, y), Offset(50f + h, y), 4.5f, round)
                for (d in listOf(-1f, 1f)) { drawLine(front, Offset(50f + d * h, y), Offset(50f + d * (h - 7f), y - 7f), 4.5f, round); drawLine(front, Offset(50f + d * h, y), Offset(50f + d * (h - 7f), y + 7f), 4.5f, round) }
            } else {
                drawRoundRect(rock, Offset(4f, 10f), Size(92f, 13f), CornerRadius(5f))
                val n = if (k.whole) abs(k.v.roundToInt()).coerceIn(1, 7) else 5; val step = 80f / n
                val w = if (k.whole) step * 0.6f else 3f + (step + 1f - 3f) * t
                for (q in 0 until n) {
                    val x = 10f + (q + 0.5f) * step; val long = if (k.whole) 88f else 52f + 36f * (if (q % 2 == 0) 1f else 0.4f + 0.6f * t)
                    drawLine(if (q % 2 == 0 || k.whole) front else mark, Offset(x, 16f), Offset(x, long), w, round)
                }
            }
        }
        // a basin that fills
        BubblePic.POOL -> {
            val tub = Path().apply { addRoundRect(RoundRect(10f, 12f, 90f, 88f, CornerRadius(4f), CornerRadius(4f), CornerRadius(20f), CornerRadius(20f))) }
            if (t > 0.01f) clipPath(tub) { drawPath(wave(88f - 64f * t, 4f, 2f).toBottom(100f), mark); drawPath(wave(88f - 64f * t, 4f, 2f), front, style = Stroke(5f)) }
            drawPath(Path().apply { moveTo(10f, 12f); lineTo(10f, 66f); cubicTo(10f, 82f, 18f, 88f, 32f, 88f); lineTo(68f, 88f); cubicTo(82f, 88f, 90f, 82f, 90f, 66f); lineTo(90f, 12f) }, front, style = Stroke(6f, cap = round))
        }
        // a crown of water thrown up from its surface
        BubblePic.SPLASH -> {
            val y = 80f; val h = 8f + 44f * t; val w = 16f + 16f * t
            drawPath(Path().apply {
                moveTo(50f - w * 0.7f, y); lineTo(50f - w, y - h * 0.8f); lineTo(50f - w * 0.45f, y - h * 0.4f); lineTo(50f, y - h); lineTo(50f + w * 0.45f, y - h * 0.4f); lineTo(50f + w, y - h * 0.8f); lineTo(50f + w * 0.7f, y); close()
            }, front)
            for ((x, u) in listOf(-1.5f to 0.6f, 1.5f to 0.6f, -0.75f to 1.15f, 0.75f to 1.15f)) if (t > 0.15f) drawCircle(mark, 2f + 4.5f * t, Offset(50f + x * w * 0.95f, y - h * u))
            drawOval(mark, Offset(50f - w - 14f, y - 6f), Size(2 * w + 28f, 14f), style = Stroke(5f))
        }
        // fine drops in the air, more and more
        BubblePic.SPRAY -> {
            val n = 4 + (t * 34).roundToInt()
            for (q in 0 until n) {
                val a = fr(sin(q * 12.99f + 1.3f) * 4375.8f); val far = 0.2f + 0.8f * fr(sin(q * 78.23f + 2.1f) * 2351.7f); val x = 50f + (a - 0.5f) * 84f * far; val y = 88f - 78f * far
                drawCircle(if (q % 3 == 0) front else mark, 2.6f + 2.4f * fr(q * 0.77f), Offset(x, y), alpha = 1f - 0.35f * far)
            }
            drawLine(front, Offset(38f, 92f), Offset(62f, 92f), 5f, round)
        }
        // bubbles piling up on the water
        BubblePic.FOAM -> {
            val y = 74f
            drawPath(wave(y, 3f, 1.5f).toBottom(92f), lerp(mark, DEEP, 0.55f))
            val pile = listOf(Triple(50f, 70f, 13f), Triple(29f, 72f, 11f), Triple(71f, 72f, 11f), Triple(39f, 53f, 12f), Triple(61f, 54f, 11f), Triple(13f, 74f, 8f), Triple(87f, 74f, 8f), Triple(50f, 36f, 11f), Triple(75f, 52f, 8f), Triple(25f, 53f, 8f), Triple(64f, 34f, 6f), Triple(37f, 33f, 6f))
            for ((q, b) in pile.withIndex()) {
                val g = (t * pile.size - q + 0.4f).coerceIn(0f, 1f); if (g <= 0f) continue
                drawCircle(front, b.third * g, Offset(b.first, b.second)); drawCircle(line, b.third * g, Offset(b.first, b.second), style = Stroke(2.5f))
            }
            if (t < 0.04f) drawPath(wave(y, 3f, 1.5f), front, style = Stroke(4f, cap = round))
        }
        // from a thread of water to a heavy, slow drop
        BubblePic.HONEY -> {
            val w = 3f + 11f * t; val low = 82f - 14f * t; val r = 5f + 15f * t
            drawPath(Path().apply {
                moveTo(10f, 8f); lineTo(90f, 8f); lineTo(90f, 14f + 6f * t); cubicTo(74f, 22f + 8f * t, 50f + w + 8f, 18f, 50f + w, 40f)
                cubicTo(50f + w, low - r, 50f + r, low - r * 0.7f, 50f + r, low); arcTo(androidx.compose.ui.geometry.Rect(50f - r, low - r, 50f + r, low + r), 0f, 180f, false)
                cubicTo(50f - r, low - r * 0.7f, 50f - w, low - r, 50f - w, 40f); cubicTo(50f - w - 8f, 18f, 26f, 22f + 8f * t, 10f, 14f + 6f * t); close()
            }, Brush.verticalGradient(listOf(mark, front), startY = 8f, endY = 80f))
            if (t > 0.3f) drawArc(line, 100f, 60f, false, Offset(50f - r * 0.6f, low - r * 0.6f), Size(1.2f * r, 1.2f * r), style = Stroke(3f, cap = round), alpha = 0.5f)
        }
        BubblePic.BUBBLES -> {
            val n = if (k.whole) (1 + 11 * kotlin.math.sqrt(t)).roundToInt() else 1 + (t * 11).roundToInt()
            val at = listOf(Triple(48f, 52f, 17f), Triple(24f, 72f, 12f), Triple(76f, 70f, 13f), Triple(72f, 28f, 13f), Triple(25f, 30f, 11f), Triple(50f, 86f, 9f), Triple(49f, 17f, 9f), Triple(90f, 48f, 7f), Triple(9f, 51f, 7f), Triple(92f, 14f, 6f), Triple(8f, 11f, 6f), Triple(93f, 90f, 6f))
            for (q in 0 until min(n, at.size)) at[q].let { soap(it.first, it.second, it.third, if (q % 3 == 0) front else mark) }
        }
        BubblePic.BUBBLE_SIZE -> soap(50f, 50f, 9f + 35f * t, front)
        // all alike at first
        BubblePic.BUBBLE_MIX -> { soap(28f, 62f, 17f + 9f * t, front); soap(68f, 40f, 17f - 5f * t, mark); soap(74f, 78f, 17f - 11f * t, front) }
        BubblePic.BUBBLE_WOBBLE -> { soap(50f, 50f, 33f, front, 1f + 0.32f * t); if (t > 0.02f) drawOval(mark, Offset(50f - 33f / (1f + 0.32f * t), 50f - 33f * (1f + 0.32f * t)), Size(66f / (1f + 0.32f * t), 66f * (1f + 0.32f * t)), style = Stroke(3f), alpha = 0.6f) }
        // a strip of color: how often it runs through, how far it is pushed on
        BubblePic.GRAD_REPEAT, BubblePic.GRAD_SHIFT -> {
            val body = Path().apply { addRoundRect(RoundRect(8f, 24f, 92f, 76f, CornerRadius(12f))) }
            val n = if (pic == BubblePic.GRAD_REPEAT) 1f + 5f * t else 1f; val by = if (pic == BubblePic.GRAD_SHIFT) (k.t - k.zero) / maxOf(k.zero, 1f - k.zero) else 0f
            clipPath(body) { for (q in 0 until 84) { val u = fr(q / 84f * n - by * 0.999f); drawRect(rainbow(u), Offset(8f + q, 24f), Size(1.6f, 52f)) } }
            drawPath(body, front, style = Stroke(4f))
            if (pic == BubblePic.GRAD_SHIFT) {
                drawLine(front, Offset(50f, 90f), Offset(50f + 36f * by, 90f), 5f, round); val d = if (by < 0f) -1f else 1f
                if (abs(by) > 0.05f) for (e in listOf(-6f, 6f)) drawLine(front, Offset(50f + 36f * by, 90f), Offset(50f + 36f * by - d * 6f, 90f + e), 5f, round) else drawCircle(front, 4f, Offset(50f, 90f))
            }
        }
        // where two colors meet: a straight line that gets higher, more, or uneven waves
        BubblePic.WAVE_HIGH, BubblePic.WAVE_MANY, BubblePic.WAVE_SECOND, BubblePic.WAVE_LIGHT -> {
            val body = Path().apply { addRoundRect(RoundRect(6f, 12f, 94f, 88f, CornerRadius(14f))) }
            fun way(y: Float) = when (pic) {
                BubblePic.WAVE_HIGH -> wave(y, 26f * t, 1.5f)
                BubblePic.WAVE_MANY -> wave(y, 15f, 0.5f + 5f * t)
                BubblePic.WAVE_SECOND -> wave(y, 15f, 1f, second = 13f * t)
                else -> wave(y, 13f, 1.5f)
            }
            clipPath(body) {
                drawRect(lerp(mark, Color.Black, 0.55f), Offset(0f, 0f), Size(100f, 100f)); drawPath(way(50f).toBottom(100f), mark)
                // light on the side of the waves that faces it
                if (pic == BubblePic.WAVE_LIGHT) { drawPath(way(52f), front, style = Stroke(3f + 16f * t), alpha = 0.25f + 0.7f * t) }
            }
            if (pic != BubblePic.WAVE_LIGHT) clipPath(body) { drawPath(way(50f), front, style = Stroke(6f, join = StrokeJoin.Round)) }
            drawPath(body, front, style = Stroke(3.5f), alpha = 0.55f)
        }
        else -> {}
    }
}

private fun min(a: Int, b: Int) = kotlin.math.min(a, b)
private fun fr(v: Float) = v - floor(v)
private val WAY = listOf(Color(0xFF5A35E0), Color(0xFFFF4FA3), Color(0xFFFFC23D))
/** The colors of a gradient at 0..1. */
private fun rainbow(u: Float): Color { val p = u * 2f; val i = p.toInt().coerceIn(0, 1); return lerp(WAY[i], WAY[i + 1], p - i) }
