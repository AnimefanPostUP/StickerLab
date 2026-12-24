package com.subspace.stickerlab.ui.art

import android.graphics.RectF
import com.subspace.stickerlab.art.ArtGeometry
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtMatrix
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtOutlines
import com.subspace.stickerlab.art.ArtPaint
import com.subspace.stickerlab.art.ArtPaintKind
import com.subspace.stickerlab.art.ArtPath
import com.subspace.stickerlab.art.ArtPlace
import com.subspace.stickerlab.art.ArtPoint
import com.subspace.stickerlab.art.ArtShape
import com.subspace.stickerlab.art.ArtSub
import com.subspace.stickerlab.art.ArtTree
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sign

/* What a finger on the canvas does: which tool answers, moving and shaping parts, shapes and paths. */

/** The finger came down at canvas point ([x], [y]); [reach] = a fingertip in art units. */
fun ArtStudio.down(x: Float, y: Float, pressure: Float, reach: Float) {
    endGesture()
    val u = state.value
    gesture = when (u.tool) {
        ArtTool.MOVE -> MoveGesture(this, x, y, reach)
        ArtTool.POINTS -> PointGesture(this, x, y, reach)
        ArtTool.PEN -> PenGesture(this, x, y, reach)
        ArtTool.SHAPE -> ShapeGesture(this, x, y, reach)
        ArtTool.LINE, ArtTool.GRADIENT -> TrailGesture(this, x, y, reach)
        ArtTool.SELECT -> if (u.areaKind == ArtSelectKind.WAND) TapGesture { selectWand(x, y) } else TrailGesture(this, x, y, reach)
        ArtTool.FILL -> TapGesture { fillAt(x, y) }
        ArtTool.PICK -> { pickAt(x, y); PickGesture() }
        ArtTool.BRUSH, ArtTool.ERASER, ArtTool.BLEND -> paintTarget()?.let { StrokeGesture(this, it, x, y, pressure) }
    }
}

fun ArtStudio.dragTo(x: Float, y: Float, pressure: Float) { gesture?.move(this, x, y, pressure) }
fun ArtStudio.up() { val g = gesture; gesture = null; g?.up(this) }
fun ArtStudio.cancelTouch() = endGesture()

/** Does something when the finger leaves (so a second finger can still turn it into a pinch). */
private class TapGesture(val act: () -> Unit) : ArtGesture {
    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {}
    override fun up(s: ArtStudio) = act()
    override fun cancel(s: ArtStudio) {}
}

private class PickGesture : ArtGesture {
    private var last = 0L
    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        // (each pick draws the picture once: not for every bit the finger moves)
        val now = System.nanoTime()
        if (now - last > 60_000_000L) { last = now; s.pickAt(x, y) }
    }
    override fun up(s: ArtStudio) {}
    override fun cancel(s: ArtStudio) {}
}

// ---- moving, sizing, turning ------------------------------------------------------------------

/** The box of the selected part on the canvas: its corners, and what its handles do. */
class ArtFrame(val node: ArtNode, val groups: ArtMatrix, val box: RectF) {
    val m = groups * ArtMatrix.of(node.place)

    /** Handle at ([fx], [fy]) of the box (−1..1 from its middle), on the canvas. */
    fun at(fx: Float, fy: Float): Pair<Float, Float> {
        val x = box.centerX() + fx * box.width() / 2; val y = box.centerY() + fy * box.height() / 2
        return m.x(x, y) to m.y(x, y)
    }

    /** Where the turning handle is: [away] art units over the box' upper edge. */
    fun turn(away: Float): Pair<Float, Float> {
        val (tx, ty) = at(0f, -1f); val (cx, cy) = at(0f, 0f)
        val d = hypot(tx - cx, ty - cy)
        if (d < 1e-3f) return tx to ty - away
        return tx + (tx - cx) / d * away to ty + (ty - cy) / d * away
    }

    fun holds(x: Float, y: Float): Boolean {
        val inv = m.inverse() ?: return false
        return box.contains(inv.x(x, y), inv.y(x, y))
    }

    companion object {
        /** Corners, then the middles of the sides. */
        val HANDLES = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f, 0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f)

        fun of(u: ArtUi): ArtFrame? {
            val trail = ArtTree.trail(u.doc, u.selected)
            val n = trail.lastOrNull() ?: return null
            // a primitive and a path are held by their outline: their line keeps its width when they are stretched
            val b = when {
                n.kind == ArtKind.SHAPE && n.shape != null -> n.shape!!.let { RectF(-it.w / 2, -it.h / 2, it.w / 2, it.h / 2) }
                n.kind == ArtKind.PATH -> n.path?.let { ArtGeometry.bounds(it) }?.let { RectF(it[0], it[1], it[2], it[3]) }
                else -> ArtOutlines.bounds(n)
            } ?: return null
            return ArtFrame(n, ArtMatrix.ofGroups(trail.dropLast(1)), b)
        }
    }
}

/** How far over the box the turning handle sits, in fingertips. */
internal const val TURN_AWAY = 1.6f

private class MoveGesture(s: ArtStudio, val x0: Float, val y0: Float, val reach: Float) : ArtGesture {
    private enum class Hold { PART, SIZE, TURN, NOTHING }

    private val doc0 = s.doc
    private var frame = ArtFrame.of(s.state.value)?.takeIf { f -> !f.node.locked && f.node.visible }
    private var hold = Hold.NOTHING
    private var fx = 0f
    private var fy = 0f
    private var moved = false
    /** What lies under the finger: a tap picks it. */
    private val under = s.partAt(x0, y0, reach)

    init {
        val f = frame
        if (f != null) {
            val (tx, ty) = f.turn(reach * TURN_AWAY)
            val near = ArtFrame.HANDLES.map { h -> h to f.at(h.first, h.second).let { hypot(it.first - x0, it.second - y0) } }.minBy { it.second }
            when {
                hypot(tx - x0, ty - y0) < reach -> hold = Hold.TURN
                near.second < reach * 0.8f -> { hold = Hold.SIZE; fx = near.first.first; fy = near.first.second }
                f.holds(x0, y0) -> hold = Hold.PART
            }
        }
    }

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        if (!moved) {
            if (hypot(x - x0, y - y0) < reach * 0.3f) return
            moved = true
            // dragging something that was not selected: it is picked up right away
            if (hold == Hold.NOTHING && under != null) {
                s.select(under)
                s.gesture = this
                frame = ArtFrame.of(s.state.value)?.takeIf { !it.node.locked }
                hold = Hold.PART
            }
        }
        val f = frame ?: return
        val next = when (hold) {
            Hold.PART -> return moveBy(s, f, x - x0, y - y0)
            Hold.TURN -> turned(f, x, y)
            Hold.SIZE -> sized(f, x, y)
            Hold.NOTHING -> return
        }
        s.edit(live = true) { ArtTree.update(it, f.node.id) { next } }
    }

    private fun moveBy(s: ArtStudio, f: ArtFrame, dx: Float, dy: Float) {
        val d = s.doc
        val (cx, cy) = f.at(0f, 0f)
        val midX = d.x + d.w / 2f; val midY = d.y + d.h / 2f
        // onto the middle of the canvas when it comes close
        val snapX = midX.takeIf { abs(cx + dx - it) < reach * 0.35f }
        val snapY = midY.takeIf { abs(cy + dy - it) < reach * 0.35f }
        val ex = if (snapX != null) snapX - cx else dx
        val ey = if (snapY != null) snapY - cy else dy
        val inv = f.groups.inverse() ?: return
        val p = f.node.place
        s.set { it.copy(snapX = snapX, snapY = snapY) }
        s.edit(live = true) { doc -> ArtTree.update(doc, f.node.id) { f.node.copy(place = p.copy(x = p.x + inv.a * ex + inv.c * ey, y = p.y + inv.b * ex + inv.d * ey)) } }
    }

    private fun turned(f: ArtFrame, x: Float, y: Float): ArtNode {
        val inv = f.groups.inverse() ?: return f.node
        val (cx, cy) = f.at(0f, 0f)
        // in the group's space, so a turned or mirrored group does not twist it
        fun angle(px: Float, py: Float) = atan2(inv.y(px, py) - inv.y(cx, cy), inv.x(px, py) - inv.x(cx, cy))
        val by = Math.toDegrees((angle(x, y) - angle(x0, y0)).toDouble()).toFloat()
        var r = f.node.place.rotation + by
        val step = round(r / 15f) * 15f
        if (abs(r - step) < 3f) r = step
        r = ((r % 360f) + 540f) % 360f - 180f
        return f.node.copy(place = keep(f.node.place, f.node.place.copy(rotation = r), f.box.centerX(), f.box.centerY(), f.box.centerX(), f.box.centerY()))
    }

    /** [next] moved so its point ([qx], [qy]) lands where [old]'s ([px], [py]) was. */
    private fun keep(old: ArtPlace, next: ArtPlace, px: Float, py: Float, qx: Float, qy: Float): ArtPlace {
        val a = ArtMatrix.of(old); val b = ArtMatrix.of(next)
        return next.copy(x = next.x + a.x(px, py) - b.x(qx, qy), y = next.y + a.y(px, py) - b.y(qx, qy))
    }

    private fun sized(f: ArtFrame, x: Float, y: Float): ArtNode {
        val inv = f.m.inverse() ?: return f.node
        val b = f.box
        // the opposite corner or side stays; how far the finger is from it against where it started
        val px = b.centerX() - fx * b.width() / 2; val py = b.centerY() - fy * b.height() / 2
        val dx = inv.x(x, y) - inv.x(x0, y0); val dy = inv.y(x, y) - inv.y(x0, y0)
        fun factor(size: Float, f: Float, d: Float): Float {
            if (f == 0f || size < 1e-3f) return 1f
            val k = (size + f * d) / size
            return if (abs(k) < 0.02f) 0.02f * (if (k < 0f) -1f else 1f) else k
        }
        var kx = factor(b.width(), fx, dx); var ky = factor(b.height(), fy, dy)
        if (fx != 0f && fy != 0f) {
            // a corner keeps the proportions
            val k = max(abs(kx), abs(ky))
            kx = k * sign(kx); ky = k * sign(ky)
        }
        val n = f.node
        val p = n.place
        val sh = n.shape; val path = n.path
        val flip = p.copy(scaleX = p.scaleX * sign(kx), scaleY = p.scaleY * sign(ky))
        return when {
            n.kind == ArtKind.SHAPE && sh != null ->
                n.copy(shape = sh.copy(w = max(1f, sh.w * abs(kx)), h = max(1f, sh.h * abs(ky))), place = keep(p, flip, px, py, px * abs(kx), py * abs(ky)))
            n.kind == ArtKind.PATH && path != null ->
                n.copy(path = ArtGeometry.transform(path, ArtMatrix.scale(abs(kx), abs(ky))), place = keep(p, flip, px, py, px * abs(kx), py * abs(ky)))
            else -> n.copy(place = keep(p, p.copy(scaleX = p.scaleX * kx, scaleY = p.scaleY * ky), px, py, px, py))
        }
    }

    override fun up(s: ArtStudio) {
        s.set { it.copy(snapX = null, snapY = null) }
        if (moved) s.commit() else if (hold != Hold.TURN && hold != Hold.SIZE) s.select(under)
    }

    override fun cancel(s: ArtStudio) {
        s.set { it.copy(snapX = null, snapY = null) }
        if (moved) { s.set { it.copy(doc = doc0) }; s.draw() }
    }
}

/** The part a tap at ([x], [y]) means: the front-most one there, or its outermost folded group. */
internal fun ArtStudio.partAt(x: Float, y: Float, reach: Float): String? {
    val id = ArtOutlines.hit(doc, x, y, reach * 0.4f, this) ?: return null
    return ArtTree.trail(doc, id).firstOrNull { it.isGroup && it.folded }?.id ?: id
}

// ---- drawing shapes and lines -----------------------------------------------------------------

/** Draws a primitive between where the finger came down and where it is; a tap puts one of a usual size there. */
private class ShapeGesture(s: ArtStudio, val x0: Float, val y0: Float, val reach: Float) : ArtGesture {
    private val doc0 = s.doc
    private val selected0 = s.state.value.selected
    private val inv = s.insertSpace().inverse() ?: ArtMatrix()
    private var made: String? = null

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        if (made == null && hypot(x - x0, y - y0) < reach * 0.4f) return
        val id = made ?: s.addShape(s.state.value.shapeKind).let { s.state.value.selected!!.also { made = it } }
        val ax = inv.x(x0, y0); val ay = inv.y(x0, y0); val bx = inv.x(x, y); val by = inv.y(x, y)
        var w = abs(bx - ax); var h = abs(by - ay)
        // nearly even sides are meant to be even
        if (abs(w - h) < 0.06f * max(w, h)) { val e = max(w, h); w = e; h = e }
        val dx = (if (bx < ax) -w else w) / 2; val dy = (if (by < ay) -h else h) / 2
        s.editNode(id, live = true) { it.copy(shape = (it.shape ?: ArtShape()).copy(w = max(2f, w), h = max(2f, h)), place = ArtPlace(ax + dx, ay + dy)) }
    }

    override fun up(s: ArtStudio) {
        if (made != null) { s.commit(); return }
        s.addShape(s.state.value.shapeKind)
        s.editNode { it.copy(place = it.place.copy(x = inv.x(x0, y0), y = inv.y(x0, y0))) }
    }

    override fun cancel(s: ArtStudio) {
        if (made != null) { s.set { it.copy(doc = doc0, selected = selected0) }; s.commit(); s.draw() }
    }
}

/** Follows the finger and acts on the whole trail in the end: a freehand line, a gradient, an area. */
private class TrailGesture(s: ArtStudio, x: Float, y: Float, val reach: Float) : ArtGesture {
    private var trail = listOf(x, y)
    private val tool = s.state.value.tool

    init { s.set { it.copy(trail = trail) } }

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        val n = trail.size
        if (hypot(x - trail[n - 2], y - trail[n - 1]) < reach * 0.05f) return
        trail = trail + x + y
        s.set { it.copy(trail = trail) }
    }

    override fun up(s: ArtStudio) {
        s.set { it.copy(trail = emptyList()) }
        val n = trail.size
        when (tool) {
            ArtTool.LINE -> s.addLine(trail, reach)
            ArtTool.GRADIENT -> s.gradient(trail[0], trail[1], trail[n - 2], trail[n - 1])
            // a tap beside everything: nothing is selected any more
            else -> if (n < 6) s.clearArea() else s.selectTrail(trail, s.state.value.areaKind)
        }
    }

    override fun cancel(s: ArtStudio) = s.set { it.copy(trail = emptyList()) }
}

/** A freehand line as a smooth path; one that ends where it began is closed and filled. */
private fun ArtStudio.addLine(trail: List<Float>, reach: Float) {
    if (trail.size < 6) return
    val inv = insertSpace().inverse() ?: return
    val n = trail.size
    val closed = n > 16 && hypot(trail[0] - trail[n - 2], trail[1] - trail[n - 1]) < reach
    val xy = FloatArray(n) { i -> val k = i - i % 2; if (i % 2 == 0) inv.x(trail[k], trail[k + 1]) else inv.y(trail[k], trail[k + 1]) }
    val sub = ArtGeometry.fit(xy, reach * 0.12f * inv.scale, closed)
    val st = state.value.style
    // an open line has nothing to fill: it needs a line to be seen
    val style = if (closed) st else st.copy(
        fill = st.fill.copy(kind = ArtPaintKind.NONE),
        line = if (st.line.kind == ArtPaintKind.NONE) ArtPaint(color = state.value.color) else st.line,
    )
    insert(ArtNode(name = "Line", kind = ArtKind.PATH, path = ArtPath(listOf(sub)), style = style))
}

// ---- paths ------------------------------------------------------------------------------------

/** The pen: each tap adds a point, dragging bends the line there; a tap on the first point closes the path. */
private class PenGesture(s: ArtStudio, val x0: Float, val y0: Float, reach: Float) : ArtGesture {
    private val doc0 = s.doc
    private val u0 = s.state.value
    private var id = u0.pen?.takeIf { ArtTree.find(s.doc, it) != null }
    private var index = 0
    private var closing = false
    private val inv: ArtMatrix

    init {
        val path = id?.let { ArtTree.find(s.doc, it)?.path }
        if (path == null || path.subs.isEmpty()) {
            inv = s.insertSpace().inverse() ?: ArtMatrix()
            val u = s.state.value
            // seen from the first line on, whatever the style says
            val style = if (u.style.line.kind != ArtPaintKind.NONE || u.style.fill.kind != ArtPaintKind.NONE) u.style else u.style.copy(line = ArtPaint(color = u.color))
            s.insert(ArtNode(name = "Path", kind = ArtKind.PATH, style = style, path = ArtPath(listOf(ArtSub(listOf(ArtPoint(inv.x(x0, y0), inv.y(x0, y0))), closed = false)))), live = true)
            id = s.state.value.selected
            s.set { it.copy(pen = id) }
        } else {
            inv = ArtMatrix.world(s.doc, id!!).inverse() ?: ArtMatrix()
            val px = inv.x(x0, y0); val py = inv.y(x0, y0)
            val pts = path.subs.last().points
            closing = pts.size > 2 && hypot(pts[0].x - px, pts[0].y - py) < reach * inv.scale
            if (!closing) { index = pts.size; change(s) { it.copy(points = it.points + ArtPoint(px, py)) } }
            else change(s) { it.copy(closed = true) }
        }
    }

    private fun change(s: ArtStudio, f: (ArtSub) -> ArtSub) = s.editNode(id, live = true) { n ->
        val p = n.path ?: return@editNode n
        n.copy(path = p.copy(subs = p.subs.dropLast(1) + f(p.subs.last())))
    }

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        val dx = inv.x(x, y) - inv.x(x0, y0); val dy = inv.y(x, y) - inv.y(x0, y0)
        change(s) { sub ->
            sub.copy(points = sub.points.mapIndexed { i, p -> if (i == index) p.copy(ox = if (closing) p.ox else dx, oy = if (closing) p.oy else dy, ix = -dx, iy = -dy, smooth = true) else p })
        }
    }

    override fun up(s: ArtStudio) { if (closing) s.set { it.copy(pen = null) }; s.commit() }
    override fun cancel(s: ArtStudio) { s.set { it.copy(doc = doc0, pen = u0.pen, selected = u0.selected) }; s.draw() }
}

/** Ends the path the pen is drawing. */
fun ArtStudio.endPen() = set { it.copy(pen = null) }

/** Picks, moves and bends the points of a path; a tap on the line adds one. */
private class PointGesture(s: ArtStudio, val x0: Float, val y0: Float, val reach: Float) : ArtGesture {
    private enum class Hold { POINT, IN, OUT, NOTHING }

    private val doc0 = s.doc
    private val node = s.selected?.takeIf { it.kind == ArtKind.PATH && !it.locked }
    private val path = node?.path
    private val inv = node?.let { ArtMatrix.world(s.doc, it.id).inverse() } ?: ArtMatrix()
    private var hold = Hold.NOTHING
    private var at: Pair<Int, Int>? = null
    private var moved = false

    init {
        if (path != null) {
            val x = inv.x(x0, y0); val y = inv.y(x0, y0); val r = reach * inv.scale
            val sel = s.state.value.point
            val p = sel?.let { path.subs.getOrNull(it.first)?.points?.getOrNull(it.second) }
            // the handles of the picked point first: they may lie on another point
            when {
                p != null && p.hasOut && hypot(p.x + p.ox - x, p.y + p.oy - y) < r * 0.8f -> { hold = Hold.OUT; at = sel }
                p != null && p.hasIn && hypot(p.x + p.ix - x, p.y + p.iy - y) < r * 0.8f -> { hold = Hold.IN; at = sel }
                else -> {
                    var best = r
                    path.subs.forEachIndexed { i, sub -> sub.points.forEachIndexed { k, q ->
                        val d = hypot(q.x - x, q.y - y)
                        if (d < best) { best = d; hold = Hold.POINT; at = i to k }
                    } }
                }
            }
            if (hold == Hold.POINT) s.set { it.copy(point = at) }
        }
    }

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        if (!moved && hypot(x - x0, y - y0) < reach * 0.25f) return
        moved = true
        val (i, k) = at ?: return
        val p0 = path ?: return
        val p = p0.subs[i].points[k]
        val dx = inv.x(x, y) - inv.x(x0, y0); val dy = inv.y(x, y) - inv.y(x0, y0)
        val next = when (hold) {
            Hold.POINT -> ArtGeometry.movePoint(p0, i, k, dx, dy)
            Hold.OUT -> ArtGeometry.setHandle(p0, i, k, true, p.ox + dx, p.oy + dy, p.smooth)
            Hold.IN -> ArtGeometry.setHandle(p0, i, k, false, p.ix + dx, p.iy + dy, p.smooth)
            Hold.NOTHING -> return
        }
        s.editNode(node!!.id, live = true) { it.copy(path = next) }
    }

    override fun up(s: ArtStudio) {
        if (moved) { s.commit(); return }
        if (hold != Hold.NOTHING) return
        if (path != null) {
            // on the line: a new point there
            val h = ArtGeometry.closest(path, inv.x(x0, y0), inv.y(x0, y0))
            if (h != null && h.distance < reach * 0.6f * inv.scale) {
                s.set { it.copy(point = h.sub to h.segment + 1) }
                s.editNode(node!!.id) { it.copy(path = ArtGeometry.insertPoint(path, h.sub, h.segment, h.t)) }
                return
            }
        }
        // beside it: another part, or no point picked
        val other = s.partAt(x0, y0, reach)
        if (other != null && other != node?.id) s.select(other) else s.set { it.copy(point = null) }
    }

    override fun cancel(s: ArtStudio) { if (moved) { s.set { it.copy(doc = doc0) }; s.draw() } }
}

/** Changes the picked point of the selected path. */
private fun ArtStudio.onPoint(f: (ArtPath, Int, Int) -> ArtPath) {
    val (i, k) = state.value.point ?: return
    editNode { n -> n.path?.takeIf { p -> p.subs.getOrNull(i)?.points?.getOrNull(k) != null }?.let { n.copy(path = f(it, i, k)) } ?: n }
}

fun ArtStudio.smoothPoint() = onPoint { p, i, k -> ArtGeometry.toggleSmooth(p, i, k) }
fun ArtStudio.removePoint() {
    onPoint { p, i, k -> ArtGeometry.removePoint(p, i, k) }
    set { it.copy(point = null) }
}

/** Opens / closes the line of the picked point (none picked: all of the path's). */
fun ArtStudio.closePath() {
    val only = state.value.point?.first
    editNode { n -> n.path?.let { p -> n.copy(path = p.copy(subs = p.subs.mapIndexed { i, s -> if (only == null || i == only) s.copy(closed = !s.closed) else s })) } ?: n }
}

/** The selected path with fewer points, or rounder. */
fun ArtStudio.simplifyPath() { editNode { n -> n.path?.let { n.copy(path = ArtGeometry.simplify(it, doc.long * 0.003f)) } ?: n }; set { it.copy(point = null) } }
fun ArtStudio.smoothPath() { editNode { n -> n.path?.let { n.copy(path = ArtGeometry.smooth(it, 0.5f)) } ?: n }; set { it.copy(point = null) } }
