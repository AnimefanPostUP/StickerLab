package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.atan2

/** The selected element's box on the preview (frame 0..1): its four [corners] in order, and the point it turns and scales about. */
data class BoxMark(val corners: List<Pair<Float, Float>>, val center: Pair<Float, Float>)

/** What a drag that began on the transform box does. */
enum class BoxPart { MOVE, ROTATE, SCALE }

/**
 * A [BoxMark] on screen (px): the box, the round handle over its top edge that turns it ([turn], on a
 * stem from [top]) and the one at its corner that scales it evenly ([scale]). The handles stay on the
 * canvas when the box reaches past it, and off a small box's middle (that moves it).
 */
class BoxOnScreen(mark: BoxMark, frame: Rect, canvas: Size, density: Density) {
    private val dp = density.density
    val corners = mark.corners.map { (x, y) -> Offset(frame.left + x * frame.width, frame.top + y * frame.height) }
    val center = Offset(frame.left + mark.center.first * frame.width, frame.top + mark.center.second * frame.height)
    private val middle = corners.fold(Offset.Zero) { a, c -> a + c } / 4f
    val top = (corners[0] + corners[1]) / 2f
    val turn: Offset
    val scale: Offset

    init {
        fun out(p: Offset, by: Float, least: Float, other: Offset): Offset {
            val d = p - middle
            val l = d.getDistance()
            val dir = if (l > 0.5f) d / l else other
            return middle + dir * maxOf(l + by, least)
        }
        fun inside(p: Offset): Offset {
            val m = 14 * dp
            return Offset(p.x.coerceIn(m, maxOf(m, canvas.width - m)), p.y.coerceIn(m, maxOf(m, canvas.height - m)))
        }
        turn = inside(out(top, 28 * dp, 42 * dp, Offset(0f, -1f)))
        scale = inside(out(corners[2], 0f, 36 * dp, Offset(0.7071f, 0.7071f)))
    }

    /** What a finger going down at [p] takes hold of; null = nothing. */
    fun hit(p: Offset): BoxPart? {
        val reach = 24 * dp
        val dt = (p - turn).getDistance(); val ds = (p - scale).getDistance()
        return when {
            minOf(dt, ds) <= reach -> if (dt < ds) BoxPart.ROTATE else BoxPart.SCALE
            within(p) || (p - middle).getDistance() <= reach -> BoxPart.MOVE
            else -> null
        }
    }

    private fun within(p: Offset): Boolean {
        var pos = false; var neg = false
        for (i in 0..3) {
            val a = corners[i]; val b = corners[(i + 1) % 4]
            val c = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
            if (c > 0f) pos = true else if (c < 0f) neg = true
        }
        return pos != neg
    }
}

/** A drag of the transform box since it began: the way (frame 0..1), the factor and the degrees. */
data class BoxDrag(val dx: Float = 0f, val dy: Float = 0f, val zoom: Float = 1f, val degrees: Float = 0f)

/** The change from dragging [part] of a box around [center] from [from] to [to] (px, on [frame]). */
fun boxDrag(part: BoxPart, center: Offset, from: Offset, to: Offset, frame: Rect, density: Density): BoxDrag = when (part) {
    BoxPart.MOVE -> BoxDrag((to.x - from.x) / frame.width, (to.y - from.y) / frame.height)
    BoxPart.SCALE -> BoxDrag(zoom = (to - center).getDistance() / (from - center).getDistance().coerceAtLeast(12 * density.density))
    BoxPart.ROTATE -> {
        fun a(p: Offset) = Math.toDegrees(atan2((p.y - center.y).toDouble(), (p.x - center.x).toDouble())).toFloat()
        BoxDrag(degrees = a(to) - a(from))
    }
}

/**
 * One finger on the transform box. Before the other gestures (Initial pass): what the box takes, they
 * don't get ([held] tells the one that pans the view). A tap inside the box is left to them; a second
 * finger before the drag began lets go (pinching the view).
 */
suspend fun PointerInputScope.transformBoxGestures(
    box: () -> BoxOnScreen?, frame: () -> Rect, held: (Boolean) -> Unit, onDrag: (BoxPart, BoxDrag, Boolean) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    val b = box() ?: return@awaitEachGesture
    val part = b.hit(down.position) ?: return@awaitEachGesture
    val fr = frame()
    var last: BoxDrag? = null
    // a drag starts where the finger left the slop, so nothing jumps
    var from = down.position
    held(true)
    try {
        if (part != BoxPart.MOVE) down.consume()
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (last == null && e.changes.count { it.pressed } > 1) return@awaitEachGesture
            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) { if (last != null || part != BoxPart.MOVE) ch.consume(); break }
            if (last == null) {
                if ((ch.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
                from = ch.position
            }
            e.changes.forEach { it.consume() }
            boxDrag(part, b.center, from, ch.position, fr, this).let { last = it; onDrag(part, it, false) }
        }
    } finally {
        held(false)
        last?.let { onDrag(part, it, true) }
    }
}

/** The transform box with its two handles. */
fun DrawScope.drawTransformBox(b: BoxOnScreen, accent: Color) {
    val path = Path().apply { b.corners.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
    val shade = Color.Black.copy(alpha = 0.45f)
    drawPath(path, shade, style = Stroke(3.5.dp.toPx()))
    drawLine(shade, b.top, b.turn, 3.5.dp.toPx())
    drawPath(path, accent, style = Stroke(1.5.dp.toPx()))
    drawLine(accent, b.top, b.turn, 1.5.dp.toPx())
    val rad = 9.dp.toPx()
    for (p in listOf(b.turn, b.scale)) {
        drawCircle(shade, rad + 1.5.dp.toPx(), p)
        drawCircle(Color.White, rad, p)
        drawCircle(accent, rad, p, style = Stroke(1.5.dp.toPx()))
    }
    // turn: an open ring with an arrow head; scale: a two-headed arrow from the middle outwards
    val r = 4.5.dp.toPx(); val w = Stroke(1.5.dp.toPx())
    drawArc(accent, -60f, 290f, false, b.turn - Offset(r, r), Size(2 * r, 2 * r), style = w)
    val h = 2.8.dp.toPx()
    val tip = b.turn + Offset(r * 0.5f, -r * 0.866f)
    drawPath(Path().apply { moveTo(tip.x - h, tip.y - h * 0.9f); lineTo(tip.x + h * 0.9f, tip.y - h * 0.4f); lineTo(tip.x - h * 0.3f, tip.y + h); close() }, accent)
    val d = (b.scale - b.corners.fold(Offset.Zero) { a, c -> a + c } / 4f).let { it / it.getDistance().coerceAtLeast(1f) }
    val n = Offset(-d.y, d.x)
    val a = b.scale - d * (r * 1.25f); val z = b.scale + d * (r * 1.25f)
    drawLine(accent, a, z, 1.5.dp.toPx())
    for ((e, s) in listOf(z to -1f, a to 1f)) {
        drawLine(accent, e, e + d * (s * h) + n * h, 1.5.dp.toPx())
        drawLine(accent, e, e + d * (s * h) - n * h, 1.5.dp.toPx())
    }
}
