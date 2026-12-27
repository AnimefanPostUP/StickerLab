package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Curves
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun way(deg: Float) = Math.toRadians(deg.toDouble()).let { Offset(cos(it).toFloat(), sin(it).toFloat()) }

/** [v] turned by whole circles into [min]..[max] as far as that goes. */
internal fun wrapAngle(v: Float, min: Float = -180f, max: Float = 180f): Float {
    var a = v
    while (a > max && a - 360f >= min) a -= 360f
    while (a < min && a + 360f <= max) a += 360f
    return a.coerceIn(min, max)
}

/** How many of the values spread by [curve] (null = evenly) fall into each of [n] equal parts of the range: 1 = the most. */
internal fun spreadOver(curve: List<CurvePoint>?, n: Int = 24): FloatArray {
    val out = FloatArray(n)
    val f = curve?.takeIf { it.size >= 2 }?.let { p -> Curves.spline(p.map { Curves.Pt(it.x, it.y) }) } ?: return out.apply { fill(1f) }
    for (i in 0 until 600) out[(f((i + 0.5f) / 600f).coerceIn(0f, 0.9999f) * n).toInt()] += 1f
    val most = out.max().coerceAtLeast(1f)
    for (i in 0 until n) out[i] /= most
    return out
}

/**
 * An angle set on a circle (0° = right, 90° = down): a needle at [angle] ([onAngle]: a touch turns it there), or a range
 * [from]..[to] as a wedge with a grip at each end ([onRange]; between them both turn together, unless [together] is off).
 * In the wedge, how many of the particles go which way ([shares], see [spreadOver]): the longer the more.
 */
@Composable
fun AngleDial(
    says: String, modifier: Modifier, angle: Float?, onAngle: ((Float) -> Unit)? = null,
    from: Float = 0f, to: Float = 0f, onRange: ((Float, Float) -> Unit)? = null, together: Boolean = true,
    shares: FloatArray? = null, color: Color = MaterialTheme.colorScheme.primary, onDone: () -> Unit,
) {
    val ring = MaterialTheme.colorScheme.outline
    val face = MaterialTheme.colorScheme.surfaceContainerHighest
    val now by rememberUpdatedState(from to to)
    val setAngle by rememberUpdatedState(onAngle); val setRange by rememberUpdatedState(onRange); val done by rememberUpdatedState(onDone)
    Canvas(
        modifier.semantics { contentDescription = says }.pointerInput(together) {
            fun at(o: Offset) = Math.toDegrees(atan2((o.y - size.height / 2f).toDouble(), (o.x - size.width / 2f).toDouble())).toFloat()
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                var last = at(down.position)
                val (a0, b0) = now
                var a = a0; var b = b0
                val c = Offset(size.width / 2f, size.height / 2f); val r = minOf(size.width, size.height) / 2f - 9.dp.toPx()
                val near = 26.dp.toPx()
                val da = (c + way(a) * r - down.position).getDistance(); val db = (c + way(b) * r - down.position).getDistance()
                // which end is held (both in one place: decided by the way it is dragged)
                val same = abs(da - db) < 1f && minOf(da, db) < near
                var held = if (setRange == null) 0 else if (same) 3 else if (minOf(da, db) < near) (if (da < db) 1 else 2) else if (together) 4 else 0
                if (setRange == null) setAngle?.invoke(last.roundToInt().toFloat())
                while (true) {
                    val e = awaitPointerEvent()
                    val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    if (!ch.pressed) break
                    val next = at(ch.position)
                    val d = (next - last + 540f) % 360f - 180f
                    last = next
                    if (setRange == null) { setAngle?.invoke(next.roundToInt().toFloat()); continue }
                    if (d == 0f || held == 0) continue
                    if (held == 3) held = if (d < 0f) 1 else 2
                    if (held != 2) a += d
                    if (held != 1) b += d
                    if (held == 1) a = a.coerceIn(b - 360f, b)
                    if (held == 2) b = b.coerceIn(a, a + 360f)
                    setRange?.invoke(a, b)
                }
                done()
            }
        },
    ) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 - 9.dp.toPx()
        drawCircle(face, r, c); drawCircle(ring, r, c, style = Stroke(1.2.dp.toPx()))
        for (k in 0 until 24) { val u = way(k * 15f); drawLine(ring.copy(alpha = 0.7f), c + u * (r - (if (k % 6 == 0) 8.dp else if (k % 3 == 0) 5.dp else 3.dp).toPx()), c + u * r, 1.dp.toPx()) }
        if (onRange != null) {
            val span = (to - from).coerceIn(0f, 360f)
            val box = { k: Float -> (c - Offset(r * k, r * k)) to Size(2 * r * k, 2 * r * k) }
            box(1f).let { (o, s) -> drawArc(color.copy(alpha = 0.16f), from, span, true, o, s) }
            val sh = shares ?: FloatArray(24) { 1f }
            val part = span / sh.size
            sh.forEachIndexed { i, v -> if (v > 0.01f) box(0.12f + 0.74f * v).let { (o, s) -> drawArc(color.copy(alpha = 0.55f), from + i * part, part + 0.3f, true, o, s) } }
            for (e in listOf(from, to)) {
                val p = c + way(e) * r
                drawLine(color, c, p, 1.6.dp.toPx())
                drawCircle(color, 7.dp.toPx(), p); drawCircle(Color.White, 4.dp.toPx(), p)
            }
        }
        if (angle != null) needle(c, r, angle, color, onAngle != null)
    }
}

private fun DrawScope.needle(c: Offset, r: Float, deg: Float, color: Color, grip: Boolean) {
    val p = c + way(deg) * r
    drawLine(color, c, p, (if (grip) 3.dp else 1.5.dp).toPx(), StrokeCap.Round)
    if (grip) { drawCircle(color, 7.dp.toPx(), p); drawCircle(Color.White, 3.5.dp.toPx(), p) }
    drawCircle(color, 3.5.dp.toPx(), c)
}

/** A small dial beside an angle's slider: shows where it points; a tap opens the large one. */
@Composable
internal fun MiniDial(angle: Float, says: String, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary; val ring = MaterialTheme.colorScheme.outline; val face = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.size(30.dp).clip(CircleShape).clickable(onClickLabel = says, onClick = onClick).semantics { contentDescription = says }) {
        val c = Offset(size.width / 2, size.height / 2); val r = size.minDimension / 2 - 3.dp.toPx()
        drawCircle(face, r, c); drawCircle(ring, r, c, style = Stroke(1.2.dp.toPx()))
        needle(c, r, angle, color, false)
        drawCircle(color, 2.5.dp.toPx(), c + way(angle) * r)
    }
}
