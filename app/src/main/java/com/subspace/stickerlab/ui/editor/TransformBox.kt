package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.atan2

/** The selected element's box on the preview (frame 0..1): its four [corners] in order, and the point it turns and scales about. */
data class BoxMark(val corners: List<Pair<Float, Float>>, val center: Pair<Float, Float>)

/** What a drag that began on the transform box does: move, turn, scale evenly (a corner), stretch one way (a side). */
enum class BoxPart { MOVE, ROTATE, SCALE, WIDTH, HEIGHT }

/** A handle of the box on screen: where it shows ([at]), the way outwards ([way]) and how far that way what it drags is from the point scaled about ([reach], px). */
class BoxGrip(val part: BoxPart, val at: Offset, val way: Offset = Offset.Zero, val reach: Float = 1f)

/**
 * A [BoxMark] on screen (px) with its handles: over its top edge the one that turns it (on a stem), at
 * the corners those that scale it evenly, at the sides those that stretch it, in the middle the one
 * that moves it (as the whole inside does). They stay on the canvas when the box reaches past it, and
 * clear of each other on a small one.
 */
class BoxOnScreen(mark: BoxMark, frame: Rect, canvas: Size, density: Density) {
    private val dp = density.density
    val corners = mark.corners.map { (x, y) -> Offset(frame.left + x * frame.width, frame.top + y * frame.height) }
    val center = Offset(frame.left + mark.center.first * frame.width, frame.top + mark.center.second * frame.height)
    val middle = corners.fold(Offset.Zero) { a, c -> a + c } / 4f
    val top = (corners[0] + corners[1]) / 2f
    val grips: List<BoxGrip>
    val turn: Offset get() = grips.last().at

    init {
        fun way(d: Offset, other: Offset) = d.getDistance().let { l -> if (l > 0.5f) d / l else other }
        fun dot(a: Offset, b: Offset) = a.x * b.x + a.y * b.y
        fun inside(p: Offset): Offset {
            val m = 14 * dp
            return Offset(p.x.coerceIn(m, maxOf(m, canvas.width - m)), p.y.coerceIn(m, maxOf(m, canvas.height - m)))
        }
        /** The handle for the box's point [p]: [by] further out, at least [least] from the middle. */
        fun grip(part: BoxPart, p: Offset, else0: Offset, by: Float, least: Float, shown: Offset = p): BoxGrip {
            val out = way(p - middle, else0)
            val at = if (part == BoxPart.SCALE) inside(shown) else inside(middle + out * maxOf((p - middle).getDistance() + by, least))
            // scaled about its own point (the element's anchor); right at that, about the middle
            val about = if (part == BoxPart.SCALE) (p - center).getDistance() else dot(p - center, out)
            val own = about > 12 * dp
            return BoxGrip(part, at, if (part == BoxPart.SCALE && own) way(p - center, out) else out, if (own) about else maxOf((p - middle).getDistance(), 12 * dp))
        }
        val r = 0.7071f
        val outs = listOf(Offset(-r, -r), Offset(r, -r), Offset(r, r), Offset(-r, r))
        val ways = listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f))
        val sides = (0..3).map { i ->
            val a = corners[i]; val b = corners[(i + 1) % 4]
            // a short edge: its handle further out, clear of the corners'
            grip(if (i % 2 == 0) BoxPart.HEIGHT else BoxPart.WIDTH, (a + b) / 2f, ways[i], if ((b - a).getDistance() < 60 * dp) 24 * dp else 0f, 34 * dp)
        }
        val up = way(top - middle, ways[0])
        var turnAt = inside(sides[0].at + up * (32 * dp))
        // no room over the box: inside it
        if ((turnAt - sides[0].at).getDistance() < 26 * dp) turnAt = inside(sides[0].at - up * (36 * dp))
        grips = listOf(BoxGrip(BoxPart.MOVE, middle)) + sides + corners.mapIndexed { i, c ->
            // short edges: the two corners' handles moved apart along them
            var shown = c
            for ((k, other) in listOf((i + 1) % 4 to if (i % 2 == 0) Offset(outs[i].x, 0f) else Offset(0f, outs[i].y), (i + 3) % 4 to if (i % 2 == 0) Offset(0f, outs[i].y) else Offset(outs[i].x, 0f))) {
                val e = c - corners[k]
                shown += way(e, other / r) * (maxOf(0f, 40 * dp - e.getDistance()) / 2f)
            }
            grip(BoxPart.SCALE, c, outs[i], 0f, 0f, shown)
        } + BoxGrip(BoxPart.ROTATE, turnAt)
    }

    /** What a finger going down at [p] takes hold of (the nearest handle; else, inside the box, all of it); null = nothing. */
    fun hit(p: Offset): BoxGrip? =
        grips.minBy { (p - it.at).getDistance() }.takeIf { (p - it.at).getDistance() <= 24 * dp } ?: if (within(p)) grips[0] else null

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

/** A drag of the transform box since it began: the way (frame 0..1), the factors (even, across, down) and the degrees. */
data class BoxDrag(val dx: Float = 0f, val dy: Float = 0f, val zoom: Float = 1f, val degrees: Float = 0f, val zoomX: Float = 1f, val zoomY: Float = 1f)

/** The change from dragging [grip] of a box around [center] from [from] to [to] (px, on [frame]): what is dragged stays under the finger. */
fun boxDrag(grip: BoxGrip, center: Offset, from: Offset, to: Offset, frame: Rect): BoxDrag {
    val d = to - from
    val zoom = ((grip.reach + d.x * grip.way.x + d.y * grip.way.y) / grip.reach).coerceAtLeast(0.01f)
    return when (grip.part) {
        BoxPart.MOVE -> BoxDrag(d.x / frame.width, d.y / frame.height)
        BoxPart.SCALE -> BoxDrag(zoom = zoom)
        BoxPart.WIDTH -> BoxDrag(zoomX = zoom)
        BoxPart.HEIGHT -> BoxDrag(zoomY = zoom)
        BoxPart.ROTATE -> {
            fun a(p: Offset) = Math.toDegrees(atan2((p.y - center.y).toDouble(), (p.x - center.x).toDouble())).toFloat()
            BoxDrag(degrees = a(to) - a(from))
        }
    }
}

/**
 * One finger on the transform box. Before the other gestures (Initial pass): what the box takes, they
 * don't get ([held] tells the one that pans the view). A tap inside the box is left to them; a second
 * finger before the drag began lets go (pinching the view).
 */
suspend fun PointerInputScope.transformBoxGestures(
    box: () -> BoxOnScreen?, frame: () -> Rect, held: (Boolean) -> Unit, onDrag: (BoxDrag, Boolean) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    val b = box() ?: return@awaitEachGesture
    val grip = b.hit(down.position) ?: return@awaitEachGesture
    val fr = frame()
    var last: BoxDrag? = null
    // a drag starts where the finger left the slop, so nothing jumps
    var from = down.position
    held(true)
    try {
        if (grip.part != BoxPart.MOVE) down.consume()
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (last == null && e.changes.count { it.pressed } > 1) return@awaitEachGesture
            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) { if (last != null || grip.part != BoxPart.MOVE) ch.consume(); break }
            if (last == null) {
                if ((ch.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
                from = ch.position
            }
            e.changes.forEach { it.consume() }
            boxDrag(grip, b.center, from, ch.position, fr).let { last = it; onDrag(it, false) }
        }
    } finally {
        held(false)
        last?.let { onDrag(it, true) }
    }
}

/** The transform box with its handles. */
fun DrawScope.drawTransformBox(b: BoxOnScreen, accent: Color) {
    val path = Path().apply { b.corners.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
    val shade = Color.Black.copy(alpha = 0.45f)
    val line = 1.5.dp.toPx()
    drawPath(path, shade, style = Stroke(3.5.dp.toPx()))
    drawLine(shade, b.top, b.turn, 3.5.dp.toPx())
    drawPath(path, accent, style = Stroke(line))
    drawLine(accent, b.top, b.turn, line)
    for (g in b.grips) when (g.part) {
        // a corner: a dot; a side: a bar along it
        BoxPart.SCALE -> {
            drawCircle(shade, 7.5.dp.toPx(), g.at); drawCircle(Color.White, 6.dp.toPx(), g.at); drawCircle(accent, 6.dp.toPx(), g.at, style = Stroke(line))
        }
        BoxPart.WIDTH, BoxPart.HEIGHT -> {
            val n = Offset(-g.way.y, g.way.x) * 6.dp.toPx()
            for ((c, w) in listOf(shade to 10f, accent to 7.5f, Color.White to 4.5f)) drawLine(c, g.at - n, g.at + n, w.dp.toPx(), cap = StrokeCap.Round)
        }
        // the middle: a cross of arrows
        BoxPart.MOVE -> {
            val l = 8.dp.toPx(); val h = 2.8.dp.toPx()
            for ((c, w) in listOf(shade to 3.5.dp.toPx(), Color.White to line)) for (d in listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))) {
                val e = g.at + d * l; val n = Offset(-d.y, d.x)
                drawLine(c, g.at, e, w)
                drawLine(c, e, e - d * h + n * h, w); drawLine(c, e, e - d * h - n * h, w)
            }
        }
        // turn: an open ring with an arrow head
        BoxPart.ROTATE -> {
            val rad = 9.dp.toPx()
            drawCircle(shade, rad + line, g.at); drawCircle(Color.White, rad, g.at); drawCircle(accent, rad, g.at, style = Stroke(line))
            val r = 4.5.dp.toPx(); val h = 2.8.dp.toPx()
            drawArc(accent, -60f, 290f, false, g.at - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(line))
            val tip = g.at + Offset(r * 0.5f, -r * 0.866f)
            drawPath(Path().apply { moveTo(tip.x - h, tip.y - h * 0.9f); lineTo(tip.x + h * 0.9f, tip.y - h * 0.4f); lineTo(tip.x - h * 0.3f, tip.y + h); close() }, accent)
        }
    }
}
