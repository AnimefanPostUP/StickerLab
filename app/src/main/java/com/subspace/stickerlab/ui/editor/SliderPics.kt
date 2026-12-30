package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** What an upright slider of the Bone Editor does: the line or shape running up its track, at every height as that value makes it. */
enum class SliderPic {
    /** A brush's strength (faint to solid) and size (a wedge). */
    STRENGTH, SIZE,
    /** A bone: swaying to straight, straight to a coil, a rubber band pulled thin, slim blocks to flat ones, a fan opening, a hand turning. */
    STIFF, SPRING, STRETCH, SQUISH, LIMIT, TURN,
    /** A share of something (weight, amount): filled from the side; an opacity over the checkerboard. */
    SHARE, ALPHA,
    /** An area: wobbly to solid, a hard edge to a soft one, zigzag to smooth bends, still to swinging wide. */
    RIGID, BLEND, SMOOTH, FLOPPY,
    /** An outline, dented to round and thick; a net, wide and thin to close and strong; still edges around a middle that wobbles more and more. */
    SKIN, NET, JIGGLE,
    /** A force field: blown one way, still, blown the other way. */
    FIELD,
}

private const val TAU = 2f * PI.toFloat()

/** [pic] up the whole track in [accent] (bottom = the least, top = the most). */
private fun DrawScope.track(pic: SliderPic, accent: Color) {
    val w = size.width; val tall = size.height; val mid = w / 2f
    val d = density
    val pen = Stroke(1.8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ink = accent.copy(alpha = 0.85f)
    fun y(f: Float) = tall * (1f - f)
    /** The line whose way off the middle at f is [off] (−1..1 of the half width). */
    fun up(off: (Float) -> Float) = Path().apply {
        val n = (tall / (1.5f * d)).toInt().coerceAtLeast(8)
        for (i in 0..n) { val f = i / n.toFloat(); val x = mid + off(f) * mid * 0.86f; if (i == 0) moveTo(x, y(f)) else lineTo(x, y(f)) }
    }
    // waves as long as they are on any track, not more of them on a longer one
    val len = tall / d
    drawRect(accent.copy(alpha = 0.10f))
    when (pic) {
        SliderPic.STRENGTH -> drawRect(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0f))))
        SliderPic.SIZE -> drawPath(Path().apply { moveTo(mid, tall); lineTo(w * 0.06f, 0f); lineTo(w * 0.94f, 0f); close() }, accent.copy(alpha = 0.6f))
        SliderPic.STIFF -> {
            val line = up { f -> (1f - f) * (1f - f) * 0.95f * sin(f * len / 34f * TAU) }
            drawPath(line, ink, style = pen)
            // thicker where it holds
            drawPath(Path().apply { moveTo(mid, tall * 0.55f); lineTo(mid - 2.6f * d, 0f); lineTo(mid + 2.6f * d, 0f); close() }, ink)
        }
        SliderPic.SPRING -> drawPath(up { f -> f * 0.95f * sin(f * len / 11f * TAU) }, ink, style = pen)
        SliderPic.STRETCH -> {
            // a rubber band pulled long: wide where it is held, thin in the middle
            fun half(f: Float) = mid * (0.07f + 0.7f * abs(2f * f - 1f).let { it * it * it })
            val n = (tall / (1.5f * d)).toInt().coerceAtLeast(8)
            drawPath(Path().apply {
                for (i in 0..n) (i / n.toFloat()).let { f -> if (i == 0) moveTo(mid - half(f), y(f)) else lineTo(mid - half(f), y(f)) }
                for (i in n downTo 0) (i / n.toFloat()).let { f -> lineTo(mid + half(f), y(f)) }
                close()
            }, ink)
        }
        SliderPic.SQUISH -> {
            var at = 1.5f * d
            while (at < tall) {
                val f = at / tall; val high = (15f - 12f * f) * d; val half = mid * (0.2f + 0.68f * f)
                drawRoundRect(ink, Offset(mid - half, tall - at - high), Size(2 * half, high), androidx.compose.ui.geometry.CornerRadius(1.5f * d))
                at += high + 3f * d
            }
        }
        SliderPic.LIMIT -> {
            // fans one above the other, each open as far as its height says
            val r = w * 0.44f; val n = (tall / (r * 1.25f)).toInt().coerceAtLeast(2)
            for (i in 0 until n) {
                val f = i / (n - 1f); val half = 5f + 80f * f
                val foot = Offset(mid, tall - 2f * d - (tall - r - 4f * d) * f)
                drawArc(accent.copy(alpha = 0.35f), -90f - half, 2 * half, true, foot - Offset(r, r), Size(2 * r, 2 * r))
                for (s in listOf(-1f, 1f)) (s * half / 360f * TAU).let { a -> drawLine(ink, foot, foot + Offset(sin(a) * r, -cos(a) * r), 1.4f * d, StrokeCap.Round) }
            }
        }
        SliderPic.TURN -> {
            val r = w * 0.4f; val n = (tall / (r * 2.1f)).toInt().coerceAtLeast(3) or 1
            for (i in 0 until n) {
                val f = (i + 0.5f) / n; val a = (f - 0.5f) * TAU; val c = Offset(mid, y(f))
                drawCircle(accent.copy(alpha = 0.25f), r, c, style = Stroke(1f * d))
                drawLine(ink, c, c + Offset(sin(a) * r, -cos(a) * r), 1.8f * d, StrokeCap.Round)
            }
        }
        SliderPic.SHARE -> drawPath(Path().apply { moveTo(0f, tall); lineTo(0f, 0f); lineTo(w, 0f); close() }, accent.copy(alpha = 0.6f))
        SliderPic.ALPHA -> {
            val c = w / 5f
            drawRect(Color.White)
            for (r in 0..(tall / c).toInt()) for (k in 0 until 5) if ((r + k) % 2 == 0) drawRect(Color(0xFFC8C8C8), Offset(k * c, r * c), Size(c, c))
            drawRect(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0f))))
        }
        SliderPic.RIGID -> {
            val n = (tall / (1.5f * d)).toInt().coerceAtLeast(8)
            fun side(s: Float, f: Float) = mid + s * mid * (0.56f + 0.34f * (1f - f) * sin(f * len / 13f * TAU + if (s > 0f) 0f else 2.2f))
            drawPath(Path().apply {
                for (i in 0..n) { val f = i / n.toFloat(); if (i == 0) moveTo(side(-1f, f), y(f)) else lineTo(side(-1f, f), y(f)) }
                for (i in n downTo 0) { val f = i / n.toFloat(); lineTo(side(1f, f), y(f)) }
                close()
            }, Brush.verticalGradient(listOf(accent.copy(alpha = 0.8f), accent.copy(alpha = 0.3f))))
        }
        SliderPic.BLEND -> {
            val n = 28
            for (i in 0 until n) {
                val f = i / (n - 1f); val soft = 0.01f + 0.49f * f; val top = kotlin.math.floor(tall * (n - 1 - i) / n); val foot = kotlin.math.floor(tall * (n - i) / n)
                drawRect(Brush.horizontalGradient(0.5f - soft to accent.copy(alpha = 0.85f), 0.5f + soft to accent.copy(alpha = 0f), startX = 0f, endX = w), Offset(0f, top), Size(w, foot - top))
            }
        }
        SliderPic.SMOOTH -> drawPath(up { f ->
            // a zigzag whose corners get rounder
            val p = f * len / 26f; val zig = 4f * abs(p - kotlin.math.floor(p + 0.5f)) - 1f
            (zig * (1f - f) - cos(p * TAU) * f) * 0.75f
        }, ink, style = Stroke(2.2f * d, join = StrokeJoin.Miter))
        SliderPic.SKIN -> {
            val n = (tall / (1.5f * d)).toInt().coerceAtLeast(8)
            for (i in 0 until n) {
                val f = i / n.toFloat(); val g = (i + 1) / n.toFloat()
                fun side(v: Float) = mid * (0.72f - 0.4f * (1f - v) * kotlin.math.abs(sin(v * len / 26f * TAU)))
                for (k in listOf(-1f, 1f)) drawLine(ink, Offset(mid + k * side(f), y(f)), Offset(mid + k * side(g), y(g)), (1f + 4f * f) * d, cap = StrokeCap.Round)
            }
        }
        SliderPic.NET -> {
            var at = 0f
            while (at < tall) {
                val f = at / tall; val step = (13f - 7f * f) * d; val thick = (0.7f + 1.5f * f) * d
                drawLine(ink, Offset(0f, tall - at), Offset(w, tall - at), thick)
                val n = (w / step).toInt().coerceAtLeast(1)
                for (i in 0..n) { val x = w * (i + 0.5f) / (n + 1); drawLine(ink, Offset(x, tall - at), Offset(x, tall - at - step), thick) }
                at += step
            }
        }
        SliderPic.JIGGLE -> for (k in listOf(-1f, 1f, -0.5f, 0.5f, 0f)) drawPath(up { f ->
            k * 0.86f + (1f - k * k) * f * 0.42f * sin(f * len / 17f * TAU)
        }, if (abs(k) == 1f) ink else accent.copy(alpha = 0.6f), style = Stroke((if (abs(k) == 1f) 2.2f else 1.4f) * d, cap = StrokeCap.Round))
        SliderPic.FIELD -> {
            // arrows, longer the further from the middle, to the side they push to
            val step = 11f * d; val n = (tall / step).toInt().coerceAtLeast(3) or 1
            for (i in 0 until n) {
                val f = (i + 0.5f) / n; val v = 2f * f - 1f; val at = y(f); val reach = v * tall / n * 0.42f
                for (k in listOf(-0.5f, 0.5f)) {
                    val x = mid + k * mid; val tip = at - reach
                    if (abs(v) < 0.12f) { drawCircle(ink, 1.3f * d, Offset(x, at)); continue }
                    val h = (if (v > 0f) 1f else -1f) * 3f * d
                    drawLine(ink, Offset(x, at + reach), Offset(x, tip), 1.5f * d, StrokeCap.Round)
                    for (s in listOf(-1f, 1f)) drawLine(ink, Offset(x, tip), Offset(x + s * 2.6f * d, tip + h), 1.5f * d, StrokeCap.Round)
                }
            }
        }
        SliderPic.FLOPPY -> for (k in listOf(-1f, 1f, -0.45f, 0.45f, 0f)) drawPath(up { f -> k * f * 0.95f }, if (k == 0f) ink else accent.copy(alpha = 0.5f), style = Stroke(1.5f * d, cap = StrokeCap.Round))
    }
}

/**
 * The inside of an upright slider at [t] (0..1), as the lying ones of the effects are drawn: [pic] runs through the whole
 * track, faded outside of the neutral point ([zeroT]) to the value; a slim handle. [others] (0..1) = where the other picked ones are.
 */
internal fun DrawScope.sliderInside(pic: SliderPic, t: Float, zeroT: Float, accent: Color, others: List<Float>, dim: Color, mark: Color) {
    val w = size.width; val tall = size.height
    track(pic, accent)
    val low = minOf(t, zeroT); val high = maxOf(t, zeroT)
    drawRect(dim.copy(alpha = 0.62f), Offset.Zero, Size(w, tall * (1f - high)))
    drawRect(dim.copy(alpha = 0.62f), Offset(0f, tall * (1f - low)), Size(w, tall * low))
    if (zeroT > 0f) drawLine(mark.copy(alpha = 0.8f), Offset(0f, tall * (1f - zeroT)), Offset(w, tall * (1f - zeroT)), 1f * density)
    fun at(f: Float) = (tall * (1f - f)).coerceIn(2f * density, (tall - 2f * density).coerceAtLeast(2f * density))
    // the others picked with it: short marks at both sides
    for (o in others) for (x in listOf(0f, w - 7f * density)) drawLine(mark, Offset(x, at(o)), Offset(x + 7f * density, at(o)), 2f * density)
    drawLine(Color.Black.copy(alpha = 0.45f), Offset(0f, at(t)), Offset(w, at(t)), 5f * density)
    drawLine(Color.White, Offset(0f, at(t)), Offset(w, at(t)), 2.5f * density)
}

/** [pic] as the inside of a lying slider: the same picture on its side, the least on the left. */
internal fun lying(pic: SliderPic) = lyingTracks.getValue(pic)

private val lyingTracks = SliderPic.entries.associateWith { pic ->
    com.subspace.stickerlab.ui.common.SliderTrack { s, _, _, accent ->
        val own = drawContext.size
        withTransform({ translate(s.width, 0f); rotate(90f, Offset.Zero) }) {
            drawContext.size = Size(s.height, s.width)
            track(pic, accent)
            drawContext.size = own
        }
    }
}

/** What the sliders of the Bones menu show, by the setting's name. */
internal fun bonePic(key: String): SliderPic? = when (key) {
    "amount" -> SliderPic.FLOPPY
    "stiffness" -> SliderPic.STIFF
    "spring", "gridBounce" -> SliderPic.SPRING
    "fieldPull" -> SliderPic.FIELD
    "smooth" -> SliderPic.SMOOTH
    "gapAt" -> SliderPic.ALPHA
    "limit" -> SliderPic.LIMIT
    "gridHold" -> SliderPic.NET
    "gridSkin" -> SliderPic.SKIN
    "gridSquish" -> SliderPic.SQUISH
    "gridPull" -> SliderPic.TURN
    else -> null
}
