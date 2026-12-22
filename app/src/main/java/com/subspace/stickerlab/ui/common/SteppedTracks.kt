package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** More whole numbers than this are drawn as [FEW] steps: finer ones would look smooth again. */
private const val MANY = 32
private const val FEW = 24

/** How many steps the picture of a whole-number slider over [range] has. */
internal fun stepsOf(range: ClosedFloatingPointRange<Float>): Int =
    (range.endInclusive - range.start).roundToInt().let { if (it > MANY) FEW else it.coerceAtLeast(1) }

/** How far whole number [k] of 0..[steps] is from the neutral point [z] (0..1), 1 = the end furthest from it. */
internal fun stairAt(k: Int, steps: Int, z: Float): Float = abs(k / steps.toFloat() - z) / maxOf(z, 1f - z)

/** This track for whole numbers over [range]: its curve in steps, one per number (the pictures without a curve stay). */
fun SliderTrack.whole(range: ClosedFloatingPointRange<Float>): SliderTrack {
    val n = stepsOf(range)
    return when (this) {
        Tracks.Plain -> stairs(n)
        Tracks.Width -> blocks(n)
        LabTracks.Speed -> pulses(n)
        LabTracks.Height -> stairLine(n)
        else -> this
    }
}

/** Calls [f] with every number of 0..[n] and where its step is ([w] px in all): around the number, so the handle stands in its middle. */
private inline fun eachStep(n: Int, w: Float, f: (k: Int, x0: Float, x1: Float) -> Unit) {
    for (k in 0..n) f(k, ((k - 0.5f) / n * w).coerceAtLeast(0f), ((k + 0.5f) / n * w).coerceAtMost(w))
}

/** Plain: a filled staircase that rises away from the neutral point, strong up to the value. */
private fun stairs(n: Int) = SliderTrack(dim = false) { s, t, z, accent ->
    drawRect(accent.copy(alpha = 0.10f), size = s)
    fun DrawScope.steps(alpha: Float) = eachStep(n, s.width) { k, x0, x1 ->
        val h = s.height * (0.14f + 0.76f * stairAt(k, n, z))
        drawRect(accent.copy(alpha = alpha), Offset(x0, s.height - h), Size(x1 - x0, h))
    }
    steps(0.18f)
    clipRect(minOf(t, z) * s.width, 0f, maxOf(t, z) * s.width, s.height) { steps(0.7f) }
}

/** Widths: the wedge in blocks. */
private fun blocks(n: Int) = SliderTrack { s, _, _, accent ->
    drawRect(accent.copy(alpha = 0.10f), size = s)
    eachStep(n, s.width) { k, x0, x1 ->
        val h = s.height * (0.06f + 0.70f * k / n)
        drawRect(accent.copy(alpha = 0.55f), Offset(x0, (s.height - h) / 2f), Size(x1 - x0, h))
    }
}

/** Speeds and counts: on / off pulses that get faster with every number away from zero (zero: flat). */
private fun pulses(n: Int) = SliderTrack { s, _, z, accent ->
    drawRect(accent.copy(alpha = 0.10f), size = s)
    val p = Path()
    val cy = s.height / 2
    val step = 1.5f * density
    var x = 0f
    var phase = 0f
    var y = Float.NaN
    while (x <= s.width) {
        val d = abs((x / s.width * n).roundToInt() / n.toFloat() - z)
        phase += step * (0.02f + d * 0.5f) / density
        val now = if (d < 0.5f / n) cy else if (sin(phase) >= 0f) cy - s.height * 0.3f else cy + s.height * 0.3f
        if (y.isNaN()) p.moveTo(x, now) else if (now != y) { p.lineTo(x, y); p.lineTo(x, now) }
        y = now
        x += step
    }
    p.lineTo(s.width, y)
    drawPath(p, accent.copy(alpha = 0.8f), style = Stroke(1.6f * density))
}

/** Heights: a line up in stairs. */
private fun stairLine(n: Int) = SliderTrack { s, _, _, accent ->
    drawRect(accent.copy(alpha = 0.10f), size = s)
    val p = Path()
    eachStep(n, s.width) { k, x0, x1 ->
        val y = s.height * (0.85f - 0.7f * k / n)
        if (k == 0) p.moveTo(x0, y) else p.lineTo(x0, y)
        p.lineTo(x1, y)
    }
    drawPath(p, accent.copy(alpha = 0.8f), style = Stroke(1.6f * density))
}
