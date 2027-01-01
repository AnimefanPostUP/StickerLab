package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.Motion
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.SharedFx
import com.subspace.stickerlab.ui.common.Clip
import com.subspace.stickerlab.ui.common.WindowSlider
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** The part of the loop motion [fx] runs in ("Starts at" / "Ends at"), over a small element that hops through the loop as the motion's time runs. */
@Composable
internal fun MotionWindow(fx: Fx, startPath: String?, endPath: String?, onChange: (Float, Float) -> Unit, onCommit: () -> Unit) =
    WindowSlider("Part of the loop", fx.v("win0", 0f), fx.v("win1", 1f), 0f to 1f, startPath, endPath, onChange, onCommit) { ink, tint -> hops(fx, ink, tint) }

/** How high the element is at loop time [t] (0..1): [hops] of them in the motion's own time, lower where it fades. */
internal fun hopAt(fx: Fx, t: Float, hops: Int = 2): Float {
    val p = Motion.timeOf(fx, t) * hops
    return sin(PI.toFloat() * (p - floor(p))) * Motion.envelope(fx, t)
}

/** The hops of [fx]: how much of the motion there is as the ground behind them, its way as a line, the element itself where it is held (stop-motion) or here and there along it. */
private fun DrawScope.hops(fx0: Fx, ink: Color, tint: Color) {
    // (the time offset moves everything together: not shown)
    val fx = fx0.copy(offset = 0f)
    val body = 9.dp.toPx(); val low = size.height - body * 0.7f; val high = size.height - body * 1.4f; val n = 160
    if (fx.v("fade") > 0f) {
        fun y(q: Float) = size.height * (1f - Motion.envelope(fx, q))
        drawPath(Path().apply { moveTo(0f, size.height); for (i in 0..n) lineTo(size.width * i / n, y(i / n.toFloat())); lineTo(size.width, size.height); close() }, tint.copy(alpha = 0.28f))
        drawPath(Path().apply { for (i in 0..n) { val x = size.width * i / n; val v = y(i / n.toFloat()); if (i == 0) moveTo(x, v) else lineTo(x, v) } }, tint, style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
    }
    val poses = fx.v("poses").roundToInt()
    val way = Path().apply { for (i in 0..n * 3) { val t = (i / (n * 3f)).coerceAtMost(0.9999f); val x = size.width * t; val v = low - high * hopAt(fx, t); if (i == 0) moveTo(x, v) else lineTo(x, v) } }
    drawPath(way, ink.copy(alpha = if (poses > 0) 0.35f else 0.5f), style = Stroke(1.2.dp.toPx()))
    // every held pose, in the middle of its time; too many for the width: every second, third...
    val shown = if (poses > 0) poses else 15
    val each = ((shown * body * 1.05f) / size.width).toInt() + 1
    for (i in 0 until shown step each) {
        val t = (i + 0.5f) / shown; val at = Offset(size.width * t, low - high * hopAt(fx, t))
        val rest = t < fx.v("win0", 0f) || t >= fx.v("win1", 1f)
        val p = Motion.timeOf(fx, t) * 2f
        rotate(if (rest) 0f else 90f * (p - floor(p)) * Motion.envelope(fx, t), at) {
            val r = if (poses > 0) body / 2 else body * 0.36f
            drawRoundRect(ink.copy(alpha = if (rest) 0.35f else if (poses > 0) 0.95f else 0.7f), at - Offset(r, r), Size(2 * r, 2 * r), CornerRadius(r * 0.45f))
        }
    }
}

/** When an effect that comes once in the loop is on ("Starts at" / "On for"), over how strong it is then. It may run on over the loop's end. */
@Composable
internal fun OnceWindow(m: Effect, path: (String) -> String?, onChange: (Effect) -> Unit, onCommit: () -> Unit) {
    val from = m.p("@from"); val long = m.p("@length")
    WindowSlider(
        "When it is on", from, from + long, 0f to 0.4f, path("@from"), path("@length"),
        { a, b -> onChange(m.copy(params = m.params + ("@from" to a) + ("@length" to (b - a).coerceIn(0.05f, 1f)))) }, onCommit,
        wraps = true, least = 0.05f, endName = "On for", endText = { a, b -> "%.2f".format(b - a) }, typed = { a, v -> a + v },
    ) { ink, tint ->
        val n = 200
        val p = Path().apply { moveTo(0f, size.height); for (i in 0..n) lineTo(size.width * i / n, size.height * (1f - 0.92f * SharedFx.strength(m, (i / n.toFloat()).coerceAtMost(0.9999f)))); lineTo(size.width, size.height); close() }
        drawPath(p, tint.copy(alpha = 0.45f)); drawPath(p, ink.copy(alpha = 0.8f), style = Stroke(1.4.dp.toPx()))
    }
}

/** Motion [fx] on the timeline: its part of the loop, one block for each time it runs, with its poses and its speed curve. */
internal fun clipOf(fx: Fx): Clip {
    val still = fx.copy(offset = 0f).withP("fade", 0f); val n = abs(fx.speed).coerceIn(1, 24)
    val a = fx.v("win0", 0f).coerceIn(0f, 1f); val b = fx.v("win1", 1f).coerceIn(0f, 1f)
    return if (b <= a) Clip(0f, 1f, n) { 0f } else Clip(a, b, n) { hopAt(still, it, n) }
}

/** Effect [m] on the timeline: the part it is on when it comes once, else the whole loop in as many blocks as it runs times; its strength over time ("When") or how each run goes on. */
internal fun clipOf(m: Effect): Clip {
    if (m.i(SharedFx.BEAT) > 0) {
        val once = m.i(SharedFx.BEAT) == 1; val from = m.p("@from")
        // (the part may run on over the loop's end)
        return if (once) Clip(from, from + m.p("@length"), 1) { SharedFx.strength(m, it) } else Clip { SharedFx.strength(m, it) }
    }
    val n = if (m.spec.params.any { it.key == "speed" }) abs(m.p("speed").roundToInt()).coerceIn(1, 24) else 1
    return Clip(parts = n) { val p = m.timing.warp(it, n) * n; p - floor(p) }
}
