package com.subspace.stickerlab.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput

/**
 * The "Compact sliders" app setting ([com.subspace.stickerlab.data.AppSettings.compactSliders]): a
 * slider is one bar with its name and value inside ([drawSliderBar]), in the menus and on the node
 * cards; off: the name and value over the track, and banks of vertical sliders on the cards.
 */
object SliderLook {
    var compact by mutableStateOf(true)
}

/** A slider at [v] after the finger went [dx] of its [width] px: by its way, not to where it is. A value set past [range] can only come back. */
internal fun slid(v: Float, dx: Float, width: Int, range: ClosedFloatingPointRange<Float>): Float =
    (v + dx / width.coerceAtLeast(1) * (range.endInclusive - range.start)).coerceIn(minOf(range.start, v), maxOf(range.endInclusive, v))

/** Relative dragging along a horizontal slider: [value] goes on from where it is (a touch alone changes nothing); [onCommit] at the end. */
@Composable
internal fun Modifier.slideBy(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onCommit: () -> Unit): Modifier {
    val cur by rememberUpdatedState(value)
    val rangeNow by rememberUpdatedState(range)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    return pointerInput(Unit) {
        // not rounded while dragging: small moves add up to a whole number's next step
        var v = 0f
        var r = rangeNow
        detectSliderDrags(onStart = { v = cur; r = rangeNow }, onEnd = { commit() }) { _, dx -> v = slid(v, dx, size.width, r); change(v) }
    }
}

/** How much of a compact slider's height shows what it does (its track's picture). */
private const val STRIP_PART = 0.7f

/**
 * A compact slider's bar, behind its name and value: a quiet fill from the neutral point ([zeroT])
 * to the value ([t], 0..1), [track]'s picture over most of its height ([STRIP_PART], from the bottom),
 * a slim handle. [text]: a name and value stand on it, so the picture's upper part fades into [dim]. [t] < 0: no range to fill, the picture only faintly.
 * [ticks]: a scale of tenths over the strip.
 */
fun DrawScope.drawSliderBar(track: SliderTrack, t: Float, zeroT: Float, accent: Color, dim: Color, mark: Color, handle: Boolean = true, ticks: Boolean = false, text: Boolean = true) {
    val w = size.width
    val h = size.height * STRIP_PART
    val top = size.height - h
    val a = minOf(t, zeroT) * w; val b = maxOf(t, zeroT) * w
    if (t >= 0f) drawRect(accent.copy(alpha = 0.24f), Offset(a, 0f), Size(b - a, top))
    clipRect(0f, top, w, size.height) {
        translate(0f, top) {
            track.paint(this, Size(w, h), t.coerceAtLeast(0f), zeroT, accent)
            if (t < 0f) drawRect(dim.copy(alpha = 0.7f), size = Size(w, h))
            else if (track.dim) {
                drawRect(dim.copy(alpha = 0.55f), size = Size(a, h))
                drawRect(dim.copy(alpha = 0.55f), Offset(b, 0f), Size(w - b, h))
            }
        }
    }
    if (text) {
        val fade = h * 0.6f
        drawRect(Brush.verticalGradient(listOf(dim.copy(alpha = 0.8f), dim.copy(alpha = 0f)), top, top + fade), Offset(0f, top), Size(w, fade))
    }
    if (t < 0f) return
    if (zeroT > 0f) drawLine(mark.copy(alpha = 0.8f), Offset(zeroT * w, top - 3f * density), Offset(zeroT * w, size.height), 1f * density)
    if (ticks) for (k in 1..9) drawLine(Color.White, Offset(w * k / 10f, top - (if (k == 5) 4f else 1f) * density), Offset(w * k / 10f, size.height), 1f * density)
    if (handle) {
        val x = (t * w).coerceIn(1.5f * density, w - 1.5f * density)
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), 4f * density)
        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 2f * density)
    }
}
