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
    /** The "Bubble sliders" app setting: the settings of effects and motions as bubbles ([LocalBubbles]); given by the app. */
    var bubbles by mutableStateOf(false)
}

/** A slider at [v] after the finger went [dx] of its [width] px: by its way, not to where it is. A value set past [range] can only come back. */
internal fun slid(v: Float, dx: Float, width: Int, range: ClosedFloatingPointRange<Float>): Float =
    (v + dx / width.coerceAtLeast(1) * (range.endInclusive - range.start)).coerceIn(minOf(range.start, v), maxOf(range.endInclusive, v))

/**
 * A free slide's rate for a drag that starts at [from]: small numbers change little, big ones a lot; at
 * least [least], so 0 gets going. The slider's whole width is twice this ([freeStep]).
 */
internal fun freeRate(from: Float, least: Float): Float = maxOf(kotlin.math.abs(from), least, 1e-4f)

/** What a free slide of [rate] adds when the finger goes [dx] of the slider's [width] px. */
internal fun freeStep(rate: Float, dx: Float, width: Int): Float = rate * 2f * dx / width.coerceAtLeast(1)

/** [v] of a free slide as a tidy number: about a hundredth of its [rate] fine. */
internal fun freeTidy(v: Float, rate: Float): Float {
    val q = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(rate.toDouble())) - 2)
    return (Math.round(v / q) * q).toFloat()
}

/** The least rate ([freeRate]) of a value with this range. */
internal fun ClosedFloatingPointRange<Float>.freeLeast(): Float = ((endInclusive - start) * 0.05f).coerceAtLeast(0f)

/**
 * Relative dragging along a horizontal slider: [value] goes on from where it is (a touch alone changes
 * nothing); [onCommit] at the end. [free]: by a share of what it was when the drag began ([freeRate]);
 * [limited] false: then past [range] too.
 */
@Composable
internal fun Modifier.slideBy(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onCommit: () -> Unit, free: Boolean = false, limited: Boolean = true): Modifier {
    val cur by rememberUpdatedState(value)
    val rangeNow by rememberUpdatedState(range)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    val freeNow by rememberUpdatedState(free)
    val limitedNow by rememberUpdatedState(limited)
    return pointerInput(Unit) {
        // not rounded while dragging: small moves add up to a whole number's next step
        var v = 0f
        var r = rangeNow
        var rate = 0f
        detectSliderDrags(onStart = { v = cur; r = rangeNow; rate = freeRate(cur, rangeNow.freeLeast()) }, onEnd = { commit() }) { _, dx ->
            if (freeNow) {
                v += freeStep(rate, dx, size.width)
                if (limitedNow) v = v.coerceIn(minOf(r.start, cur), maxOf(r.endInclusive, cur))
                change(freeTidy(v, rate))
            } else { v = slid(v, dx, size.width, r); change(v) }
        }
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
