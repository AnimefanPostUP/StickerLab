package com.subspace.stickerlab.art

import android.graphics.Path
import android.graphics.PathMeasure
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.tan

/**
 * What can be done with outlines ([ArtPath]): to Android and back, moving, measuring, rounding,
 * joining, fitting finger lines, and editing single points. Nothing here changes what it is given.
 *
 * A "segment" is the piece from the point of that index to the next (on a closed line the last one
 * leads back to the start).
 */
object ArtGeometry {
    /** The place on an outline closest to somewhere: line [sub], piece [segment], [t] of the way along it. */
    class Hit(val sub: Int, val segment: Int, val t: Float, val distance: Float, val x: Float, val y: Float)

    /** [p] as an Android path, through [m] if given. */
    fun toAndroid(p: ArtPath, m: ArtMatrix? = null): Path {
        val out = Path()
        out.fillType = if (p.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
        for (sub in (if (m == null) p else transform(p, m)).subs) {
            if (sub.pieces == 0 || sub.points.any { !it.finite }) continue
            out.moveTo(sub.points[0].x, sub.points[0].y)
            for (i in 0 until sub.pieces) {
                val c = sub.piece(i)
                if (!c.line) out.cubicTo(c.x1, c.y1, c.x2, c.y2, c.x3, c.y3)
                else if (!sub.closed || i < sub.pieces - 1) out.lineTo(c.x3, c.y3)
            }
            if (sub.closed) out.close()
        }
        return out
    }

    /**
     * An Android path as an outline with few points, nowhere further than about [tolerance] off.
     * Its curves cannot be read directly on every supported version, so they are fitted again.
     */
    fun fromAndroid(p: Path, tolerance: Float = 0.35f): ArtPath {
        val subs = ArrayList<ArtSub>()
        val error = tolerance.coerceAtLeast(1e-3f)
        val fine = error * 0.08f
        val measure = PathMeasure(p, false)
        do {
            val length = measure.length
            if (length <= 0f) continue
            val one = Path()
            if (!measure.getSegment(0f, length, one, true)) continue
            val raw = one.approximate(fine)
            val xy = FloatArray(raw.size / 3 * 2) { raw[it / 2 * 3 + 1 + it % 2] }
            val sub = ArtFit.exact(xy, fine.toDouble(), error * 0.7, measure.isClosed)
            if (sub.points.size > 1) subs += sub
        } while (measure.nextContour())
        return ArtPath(subs, p.fillType == Path.FillType.EVEN_ODD || p.fillType == Path.FillType.INVERSE_EVEN_ODD)
    }

    fun transform(p: ArtPath, m: ArtMatrix): ArtPath = p.copy(subs = p.subs.map { s ->
        s.copy(points = s.points.map { q ->
            ArtPoint(
                m.x(q.x, q.y), m.y(q.x, q.y), m.a * q.ix + m.c * q.iy, m.b * q.ix + m.d * q.iy,
                m.a * q.ox + m.c * q.oy, m.b * q.ox + m.d * q.oy, q.smooth,
            )
        })
    })

    /** Left, top, right, bottom of the drawn outline (not of its handles); null = nothing there. */
    fun bounds(p: ArtPath): FloatArray? {
        val b = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        fun add(x: Float, y: Float) {
            if (!x.isFinite() || !y.isFinite()) return
            if (x < b[0]) b[0] = x
            if (y < b[1]) b[1] = y
            if (x > b[2]) b[2] = x
            if (y > b[3]) b[3] = y
        }
        for (s in p.subs) {
            s.points.forEach { add(it.x, it.y) }
            for (i in 0 until s.pieces) {
                val c = s.piece(i)
                if (c.line) continue
                for (t in extrema(c.x0, c.x1, c.x2, c.x3) + extrema(c.y0, c.y1, c.y2, c.y3)) add(c.x(t), c.y(t))
            }
        }
        return b.takeIf { it[0] <= it[2] && it[1] <= it[3] }
    }

    /** Corners between two straight sides become parts of a circle of [radius], smaller where a side is too short for it. */
    fun roundCorners(p: ArtPath, radius: Float): ArtPath =
        if (!(radius > 0f)) p
        else p.copy(subs = p.subs.map { s -> trimCorners(s, ArtCorner.ROUND, straight = true) { _, angle -> radius * tan(min(angle, 3.13f) / 2f) } })

    /** The outlines joined one after the other, each as its operation says; the first one is always added. */
    fun combine(parts: List<Triple<ArtPath, ArtMatrix, ArtOp>>): Path {
        val out = Path()
        parts.forEachIndexed { i, (path, m, op) ->
            val next = toAndroid(path, m)
            if (i == 0) { out.set(next); return@forEachIndexed }
            val how = when (op) {
                ArtOp.ADD -> Path.Op.UNION
                ArtOp.SUBTRACT -> Path.Op.DIFFERENCE
                ArtOp.INTERSECT -> Path.Op.INTERSECT
                ArtOp.EXCLUDE -> Path.Op.XOR
            }
            // Android gives up on a few odd outlines; an added one is then at least drawn on top
            if (!out.op(next, how) && op == ArtOp.ADD) out.addPath(next)
        }
        return out
    }

    /** A finger line ([xy] = x, y, x, y …) as few smooth points, within about [error] of it; its corners stay. */
    fun fit(xy: FloatArray, error: Float, closed: Boolean): ArtSub = ArtFit.freehand(xy, error.coerceAtLeast(0.01f).toDouble(), closed)

    /** The same outline written the other way round. */
    fun reverse(sub: ArtSub): ArtSub = sub.copy(points = sub.points.asReversed().map { it.copy(ix = it.ox, iy = it.oy, ox = it.ix, oy = it.iy) })

    // ---- single points -----------------------------------------------------------------------

    private fun edit(p: ArtPath, sub: Int, change: (ArtSub) -> ArtSub?): ArtPath {
        val s = p.subs.getOrNull(sub) ?: return p
        val r = change(s)
        return if (r == null) p.copy(subs = p.subs.filterIndexed { i, _ -> i != sub }) else p.copy(subs = p.subs.mapIndexed { i, o -> if (i == sub) r else o })
    }

    private fun editPoint(p: ArtPath, sub: Int, index: Int, change: (ArtSub, ArtPoint) -> ArtPoint) = edit(p, sub) { s ->
        if (index !in s.points.indices) s else s.copy(points = s.points.mapIndexed { i, q -> if (i == index) change(s, q) else q })
    }

    /** A new point [t] of the way along [segment] (it gets the index after it); the outline stays as it is. */
    fun insertPoint(p: ArtPath, sub: Int, segment: Int, t: Float): ArtPath = edit(p, sub) { s ->
        if (segment !in 0 until s.pieces) return@edit s
        val c = s.piece(segment)
        val k = if (t.isFinite()) t.coerceIn(1e-3f, 0.999f) else 0.5f
        val pts = s.points.toMutableList()
        if (c.line) pts.add(segment + 1, ArtPoint(c.x(k), c.y(k)))
        else {
            val a = c.part(0f, k); val b = c.part(k, 1f)
            val next = (segment + 1) % pts.size
            pts[segment] = pts[segment].copy(ox = a.x1 - a.x0, oy = a.y1 - a.y0)
            pts[next] = pts[next].copy(ix = b.x2 - b.x3, iy = b.y2 - b.y3)
            pts.add(segment + 1, ArtPoint(b.x0, b.y0, a.x2 - a.x3, a.y2 - a.y3, b.x1 - b.x0, b.y1 - b.y0, true))
        }
        s.copy(points = pts)
    }

    /** Without that point; its neighbours' handles are set so the outline changes little. A line left with one point goes. */
    fun removePoint(p: ArtPath, sub: Int, index: Int): ArtPath = edit(p, sub) { s ->
        val n = s.points.size
        if (index !in s.points.indices) return@edit s
        if (n <= 2) return@edit null
        val pts = s.points.toMutableList()
        if (s.closed || (index > 0 && index < n - 1)) {
            val before = (index + n - 1) % n; val after = (index + 1) % n
            val a = s.piece(before); val b = s.piece(index)
            val c = if (a.line && b.line) null else {
                val from = a.startDir(); val to = b.endDir()
                val xy = FloatArray(66) { i -> (if (i < 34) a else b).let { q -> val t = if (i < 34) i / 2 / 16f else (i / 2 - 16) / 16f; if (i % 2 == 0) q.x(t) else q.y(t) } }
                ArtFit.single(xy, from[0], from[1], -to[0], -to[1])
            }
            pts[before] = pts[before].let { if (c == null) it.copy(ox = 0f, oy = 0f) else it.copy(ox = c[2] - c[0], oy = c[3] - c[1]) }
            pts[after] = pts[after].let { if (c == null) it.copy(ix = 0f, iy = 0f) else it.copy(ix = c[4] - c[6], iy = c[5] - c[7]) }
        }
        pts.removeAt(index)
        s.copy(points = pts)
    }

    fun movePoint(p: ArtPath, sub: Int, index: Int, dx: Float, dy: Float): ArtPath =
        editPoint(p, sub, index) { _, q -> q.copy(x = q.x + dx, y = q.y + dy) }

    /**
     * One handle set to [dx] / [dy] from its point ([out]: the one toward the next point). [mirror]:
     * the other one turns with it and the point is smooth; it keeps its length, unless both were
     * equally long (as while a new point is pulled out), then they stay so. Without [mirror] only
     * this handle moves and the point becomes a corner.
     */
    fun setHandle(p: ArtPath, sub: Int, index: Int, out: Boolean, dx: Float, dy: Float, mirror: Boolean): ArtPath = editPoint(p, sub, index) { _, q ->
        val now = if (out) hypot(q.ox, q.oy) else hypot(q.ix, q.iy)
        val other = if (out) hypot(q.ix, q.iy) else hypot(q.ox, q.oy)
        var ex = if (out) q.ix else q.ox; var ey = if (out) q.iy else q.oy
        val d = unit(dx, dy)
        val pulled = d[0] != 0f || d[1] != 0f
        if (mirror) {
            val l = if (abs(now - other) <= 0.02f * maxOf(now, other)) hypot(dx, dy) else other
            if (pulled || l == 0f) { ex = -d[0] * l; ey = -d[1] * l }
        }
        if (out) q.copy(ox = dx, oy = dy, ix = ex, iy = ey, smooth = mirror) else q.copy(ix = dx, iy = dy, ox = ex, oy = ey, smooth = mirror)
    }

    /** A smooth point becomes a corner without handles; any other gets handles that lead smoothly past it. */
    fun toggleSmooth(p: ArtPath, sub: Int, index: Int): ArtPath = editPoint(p, sub, index) { s, q ->
        if (q.smooth) q.copy(ix = 0f, iy = 0f, ox = 0f, oy = 0f, smooth = false) else eased(s, index)
    }

    /** Point [i] with handles made from its neighbours: on a circle's points they give the circle. */
    private fun eased(s: ArtSub, i: Int): ArtPoint {
        val n = s.points.size; val q = s.points[i]
        val a = if (i > 0 || s.closed) s.points[(i + n - 1) % n] else null
        val b = if (i < n - 1 || s.closed) s.points[(i + 1) % n] else null
        val u = a?.let { unit(q.x - it.x, q.y - it.y) }; val v = b?.let { unit(it.x - q.x, it.y - q.y) }
        val dir = when {
            n < 2 -> return q
            u == null -> v!!
            v == null -> u
            // straight back on itself: the handles stand across the way
            else -> unit(u[0] + v[0], u[1] + v[1]).takeIf { it[0] != 0f || it[1] != 0f } ?: floatArrayOf(-u[1], u[0])
        }
        fun reach(o: ArtPoint?, way: FloatArray?): Float {
            if (o == null || way == null) return 0f
            val half = cos(min(turn(dir, way), PI.toFloat() / 2f) / 2f)
            return hypot(o.x - q.x, o.y - q.y) / (3f * half * half)
        }
        val l = reach(a, u); val r = reach(b, v)
        return q.copy(ix = -dir[0] * l, iy = -dir[1] * l, ox = dir[0] * r, oy = dir[1] * r, smooth = true)
    }

    fun closest(p: ArtPath, x: Float, y: Float): Hit? {
        var best: Hit? = null
        p.subs.forEachIndexed { si, s ->
            for (i in 0 until s.pieces) {
                val c = s.piece(i)
                fun far(t: Float) = hypot(c.x(t) - x, c.y(t) - y)
                val steps = 24
                var t = (0..steps).minBy { far(it / steps.toFloat()) } / steps.toFloat()
                var step = 1f / steps
                repeat(18) {
                    val a = (t - step).coerceAtLeast(0f); val b = (t + step).coerceAtMost(1f)
                    if (far(a) < far(t)) t = a else if (far(b) < far(t)) t = b else step /= 2f
                }
                val d = far(t)
                if (d.isFinite() && d < (best?.distance ?: Float.MAX_VALUE)) best = Hit(si, i, t, d, c.x(t), c.y(t))
            }
        }
        return best
    }

    // ---- whole outlines ----------------------------------------------------------------------

    /** Points along [s], at most [gap] apart (every point of it is among them). */
    private fun along(s: ArtSub, gap: Float): FloatArray {
        val out = ArrayList<Float>()
        for (i in 0 until s.pieces) {
            val c = s.piece(i)
            val n = (c.length / gap).toInt().coerceIn(if (c.line) 1 else 8, 400)
            for (k in 0 until n) { val t = k / n.toFloat(); out += c.x(t); out += c.y(t) }
        }
        val z = if (s.closed) s.points.first() else s.points.last()
        out += z.x; out += z.y
        return out.toFloatArray()
    }

    private fun length(s: ArtSub): Float { var l = 0f; for (i in 0 until s.pieces) l += s.piece(i).length; return l }

    /** With fewer points, at most about [error] off. */
    fun simplify(p: ArtPath, error: Float): ArtPath = p.copy(subs = p.subs.map { s ->
        val l = length(s)
        if (!(error > 0f) || s.points.size < 3 || !l.isFinite() || l <= 0f) return@map s
        val r = fit(along(s, maxOf(error, l / 1500f)), error, s.closed)
        if (r.points.size in 2 until s.points.size) r else s
    })

    /** Bumps and corners evened out, the more the higher [amount] (0..1); open ends stay where they are. */
    fun smooth(p: ArtPath, amount: Float): ArtPath {
        if (!(amount > 0f)) return p
        return p.copy(subs = p.subs.map { s ->
            val l = length(s)
            if (s.points.size < 3 || !l.isFinite() || l <= 0f) s else smoothed(s, l, min(amount, 1f))
        })
    }

    private fun smoothed(s: ArtSub, length: Float, amount: Float): ArtSub {
        // even steps along the line, so everything is smoothed alike
        val n = 360
        val xs = FloatArray(n + 1); val ys = FloatArray(n + 1)
        var piece = 0; var done = 0f
        for (i in 0..n) {
            val d = length * i / n
            while (piece < s.pieces - 1 && done + s.piece(piece).length < d) done += s.piece(piece++).length
            val c = s.piece(piece); val t = c.tAt(d - done)
            xs[i] = c.x(t); ys[i] = c.y(t)
        }
        val sigma = amount * 0.05f * n
        val reach = (sigma * 3).toInt().coerceIn(1, n - 1)
        val weight = FloatArray(reach + 1) { exp(-it * it / (2f * sigma * sigma)) }
        fun blur(v: FloatArray): FloatArray {
            // beyond an open end the line goes on mirrored in it, which keeps the end in place
            fun at(i: Int) = when {
                s.closed -> v[((i % n) + n) % n]
                i < 0 -> 2 * v[0] - v[-i]
                i > n -> 2 * v[n] - v[2 * n - i]
                else -> v[i]
            }
            return FloatArray(n + 1) { i ->
                var sum = v[i]; var all = 1f
                for (k in 1..reach) { sum += (at(i - k) + at(i + k)) * weight[k]; all += 2 * weight[k] }
                sum / all
            }
        }
        // what a second pass takes away is given back: round parts keep their size
        fun even(v: FloatArray): FloatArray { val a = blur(v); val b = blur(a); return FloatArray(n + 1) { 2 * a[it] - b[it] } }
        val x = even(xs); val y = even(ys)
        val r = fit(FloatArray(2 * n + 2) { if (it % 2 == 0) x[it / 2] else y[it / 2] }, length * 0.0015f, s.closed)
        return if (r.points.size > 1) r else s
    }

    // ---- SVG ---------------------------------------------------------------------------------

    /** [p] as SVG path data. Whether overlaps are holes is not part of it. */
    fun toSvg(p: ArtPath): String = ArtSvg.write(p)

    /** The outline in SVG path data; null = not readable or nothing in it. */
    fun fromSvg(d: String): ArtPath? = ArtSvg.read(d)

    private val ArtPoint.finite get() = (x + y + ix + iy + ox + oy).isFinite()
}
