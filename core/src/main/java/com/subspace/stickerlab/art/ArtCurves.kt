package com.subspace.stickerlab.art

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * The curve maths below [ArtGeometry] and [ArtShapes]: one piece of an outline ([ArtCurve]), a pen that
 * writes outlines ([ArtPen]) and corners taken off an outline ([trimCorners]).
 */

/** The piece between two points: a cubic Bézier, or a straight [line] (then t runs evenly along it). */
internal class ArtCurve(
    val x0: Float, val y0: Float, val x1: Float, val y1: Float,
    val x2: Float, val y2: Float, val x3: Float, val y3: Float, val line: Boolean,
) {
    fun x(t: Float) = if (line) x0 + (x3 - x0) * t else at(x0, x1, x2, x3, t)
    fun y(t: Float) = if (line) y0 + (y3 - y0) * t else at(y0, y1, y2, y3, t)

    private fun at(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val u = 1f - t
        return u * u * u * a + 3f * u * u * t * b + 3f * u * t * t * c + t * t * t * d
    }

    /** The part of it from [a] to [b]. */
    fun part(a: Float, b: Float): ArtCurve {
        if (line) return ArtCurve(x(a), y(a), x(a), y(a), x(b), y(b), x(b), y(b), true)
        // the blossom of the curve gives the handles of any part of it
        fun mix(p: Float, q: Float, r: Float, s: Float, u: Float, v: Float, w: Float): Float {
            fun l(m: Float, n: Float, t: Float) = m + (n - m) * t
            val pq = l(p, q, u); val qr = l(q, r, u); val rs = l(r, s, u)
            return l(l(pq, qr, v), l(qr, rs, v), w)
        }
        return ArtCurve(
            x(a), y(a), mix(x0, x1, x2, x3, a, a, b), mix(y0, y1, y2, y3, a, a, b),
            mix(x0, x1, x2, x3, a, b, b), mix(y0, y1, y2, y3, a, b, b), x(b), y(b), false,
        )
    }

    /** The direction it starts in (length 1; 0 / 0 for a piece without length). */
    fun startDir() = firstDir(x1 - x0, y1 - y0, x2 - x0, y2 - y0)

    /** The direction it arrives in. */
    fun endDir() = firstDir(x3 - x2, y3 - y2, x3 - x1, y3 - y1)

    private fun firstDir(ax: Float, ay: Float, bx: Float, by: Float): FloatArray {
        val eps = 1e-6f * (abs(x3 - x0) + abs(y3 - y0) + abs(ax) + abs(ay) + abs(bx) + abs(by))
        if (!line) {
            if (hypot(ax, ay) > eps) return unit(ax, ay)
            if (hypot(bx, by) > eps) return unit(bx, by)
        }
        return unit(x3 - x0, y3 - y0)
    }

    val length: Float by lazy {
        if (line) hypot(x3 - x0, y3 - y0)
        else {
            var sum = 0f; var px = x0; var py = y0
            for (i in 1..STEPS) {
                val t = i / STEPS.toFloat(); val x = x(t); val y = y(t)
                sum += hypot(x - px, y - py); px = x; py = y
            }
            sum
        }
    }

    /** t at distance [d] along it. */
    fun tAt(d: Float): Float {
        if (d <= 0f || length <= 0f) return 0f
        if (d >= length) return 1f
        if (line) return d / length
        var sum = 0f; var px = x0; var py = y0
        for (i in 1..STEPS) {
            val t = i / STEPS.toFloat(); val x = x(t); val y = y(t)
            val step = hypot(x - px, y - py)
            if (sum + step >= d) return (i - 1 + if (step > 0f) (d - sum) / step else 0f) / STEPS
            sum += step; px = x; py = y
        }
        return 1f
    }

    companion object {
        private const val STEPS = 32

        fun between(a: ArtPoint, b: ArtPoint) =
            ArtCurve(a.x, a.y, a.x + a.ox, a.y + a.oy, b.x + b.ix, b.y + b.iy, b.x, b.y, !a.hasOut && !b.hasIn)
    }
}

internal fun unit(x: Float, y: Float): FloatArray {
    val l = hypot(x, y)
    return if (l > 0f && l.isFinite()) floatArrayOf(x / l, y / l) else floatArrayOf(0f, 0f)
}

/** The angle between two directions of length 1 (radians). */
internal fun turn(a: FloatArray, b: FloatArray) = acos((a[0] * b[0] + a[1] * b[1]).coerceIn(-1f, 1f))

/** How many pieces a line has: a closed one also has the piece back to its start. */
internal val ArtSub.pieces: Int get() = if (points.size < 2) 0 else if (closed) points.size else points.size - 1

internal fun ArtSub.piece(i: Int) = ArtCurve.between(points[i], points[(i + 1) % points.size])

/** [ArtPoint.smooth] set for a point whose two handles are in one line. */
internal fun ArtPoint.marked(): ArtPoint {
    val s = hasIn && hasOut && turn(unit(-ix, -iy), unit(ox, oy)) < 0.035f
    return if (s == smooth) this else copy(smooth = s)
}

/** Writes one line of an outline piece by piece. Angles in radians, clockwise on screen, 0 = right. */
internal class ArtPen {
    private val pts = ArrayList<ArtPoint>()

    fun line(x: Float, y: Float) { pts += ArtPoint(x, y) }

    /** A curve to [x] / [y]; its two handles as places, not offsets. */
    fun curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
        val l = pts.last()
        pts[pts.size - 1] = l.copy(ox = x1 - l.x, oy = y1 - l.y)
        pts += ArtPoint(x, y, ix = x2 - x, iy = y2 - y)
    }

    /** Part of an ellipse, joined to what was written before by a straight line (none if it starts there). */
    fun arc(cx: Float, cy: Float, rx: Float, ry: Float, from: Float, sweep: Float) {
        val sx = cx + rx * cos(from); val sy = cy + ry * sin(from)
        val l = pts.lastOrNull()
        val eps = 1e-5f * (abs(rx) + abs(ry) + abs(cx) + abs(cy))
        if (l == null || hypot(l.x - sx, l.y - sy) > eps) line(sx, sy)
        val n = ceil(abs(sweep) / (PI.toFloat() / 2) - 1e-3f).toInt().coerceAtLeast(1)
        val step = sweep / n
        val k = 4f / 3f * tan(step / 4f)
        for (i in 0 until n) {
            val a = from + step * i; val b = a + step
            val bx = cx + rx * cos(b); val by = cy + ry * sin(b)
            val p = pts.last()
            curve(p.x - k * rx * sin(a), p.y + k * ry * cos(a), bx + k * rx * sin(b), by - k * ry * cos(b), bx, by)
        }
    }

    /**
     * Part of a circle to [x] / [y] that leaves the straight way there by [half] radians: + = bulging
     * outward on an outline written clockwise, − = inward, a quarter turn = half a circle.
     */
    fun bulge(x: Float, y: Float, half: Float) {
        val p = pts.last()
        val c = hypot(x - p.x, y - p.y)
        if (abs(half) < 1e-3f || c < 1e-9f) return line(x, y)
        val r = c / 2f / sin(half)
        val nx = (y - p.y) / c; val ny = -(x - p.x) / c
        val cx = (p.x + x) / 2f - nx * r * cos(half); val cy = (p.y + y) / 2f - ny * r * cos(half)
        arc(cx, cy, abs(r), abs(r), kotlin.math.atan2(p.y - cy, p.x - cx), 2f * half)
    }

    fun close(): ArtSub = finish(true)

    /** The line as written; neighbours on the same spot become one point. */
    fun finish(closed: Boolean): ArtSub {
        val eps = 1e-5f * (pts.maxOfOrNull { maxOf(abs(it.x), abs(it.y)) } ?: 0f)
        val out = ArrayList<ArtPoint>()
        for (p in pts) {
            val l = out.lastOrNull()
            if (l != null && !l.hasOut && !p.hasIn && hypot(l.x - p.x, l.y - p.y) <= eps) out[out.size - 1] = l.copy(ox = p.ox, oy = p.oy)
            else out += p
        }
        if (closed && out.size > 2) {
            val a = out.first(); val z = out.last()
            if (hypot(a.x - z.x, a.y - z.y) <= eps) {
                out.removeAt(out.size - 1)
                out[0] = a.copy(ix = z.ix, iy = z.iy)
            }
        }
        return ArtSub(out.map { it.marked() }, closed)
    }
}

/** What a corner becomes: a part of a circle, a softer curve (as Android's corner effect draws), a straight cut, a bite. */
internal enum class ArtCorner { ROUND, SOFT, CUT, INWARD }

/**
 * [sub] with its corners replaced, each beginning [cut] (point, turn in radians) before the corner and
 * ending as far after it, at most half way to the next point ([ArtCorner.SOFT]: each side up to its
 * own half, so a short side does not hold the long one back). Sides may be curved unless [straight].
 */
internal fun trimCorners(sub: ArtSub, style: ArtCorner, straight: Boolean = false, cut: (Int, Float) -> Float): ArtSub {
    val n = sub.points.size
    if (n < 3 && !(n == 2 && sub.closed)) return sub
    val parts = List(sub.pieces) { sub.piece(it) }
    // taken off the side before each point, and off the one after it
    val d = FloatArray(n)
    val e = FloatArray(n)
    for (i in 0 until n) {
        if (!sub.closed && (i == 0 || i == n - 1)) continue
        val a = parts[(i + n - 1) % n]; val b = parts[i]
        if (straight && !(a.line && b.line)) continue
        val angle = turn(a.endDir(), b.startDir())
        if (angle < 0.02f || a.length <= 0f || b.length <= 0f) continue
        val want = cut(i, angle)
        if (!want.isFinite() || want <= 0f) continue
        val both = min(a.length, b.length) / 2f
        d[i] = min(want, if (style == ArtCorner.SOFT) a.length / 2f else both)
        e[i] = min(want, if (style == ArtCorner.SOFT) b.length / 2f else both)
    }
    if (d.none { it > 0f }) return sub
    // what is left of every side
    val kept = parts.mapIndexed { i, c ->
        val a = e[i]; val b = d[(i + 1) % n]
        val ta = c.tAt(a); val tb = if (b > 0f) c.tAt(c.length - b) else 1f
        c.part(ta, maxOf(ta, tb))
    }
    val out = ArrayList<ArtPoint>()
    // a side used up by its two corners leaves one point, not two
    fun add(p: ArtPoint, eps: Float) {
        val l = out.lastOrNull()
        if (l != null && hypot(l.x - p.x, l.y - p.y) <= eps) out[out.size - 1] = l.copy(ox = p.ox, oy = p.oy)
        else out += p
    }
    for (i in 0 until n) {
        val p = sub.points[i]
        val before = if (i > 0 || sub.closed) kept[(i + n - 1) % n] else null
        val after = if (i < n - 1 || sub.closed) kept[i] else null
        val ix = if (before == null || before.line) 0f else before.x2 - before.x3
        val iy = if (before == null || before.line) 0f else before.y2 - before.y3
        val ox = if (after == null || after.line) 0f else after.x1 - after.x0
        val oy = if (after == null || after.line) 0f else after.y1 - after.y0
        val eps = (before?.let { parts[(i + n - 1) % n].length } ?: 0f) * 1e-3f
        if (d[i] <= 0f || before == null || after == null) {
            add(ArtPoint(p.x, p.y, ix, iy, ox, oy, p.smooth), 0f)
            continue
        }
        // a curved side leans differently where it was cut than at the corner
        val from = parts[(i + n - 1) % n].let { if (it.line || before.length <= 0f) it.endDir() else before.endDir() }
        val to = parts[i].let { if (it.line || after.length <= 0f) it.startDir() else after.startDir() }
        val angle = turn(from, to)
        fun handle(d: Float) = when (style) {
            ArtCorner.ROUND -> d * if (angle < 0.02f) 1f / 3f else (4f / 3f * tan(angle / 4f) / tan(angle / 2f)).coerceIn(0f, 1f)
            ArtCorner.SOFT -> d * 2f / 3f
            ArtCorner.CUT -> 0f
            ArtCorner.INWARD -> d * 0.5523f
        }
        val h = handle(d[i]); val k = handle(e[i])
        val s = if (style == ArtCorner.INWARD) to else from
        val z = if (style == ArtCorner.INWARD) from else to
        add(ArtPoint(before.x3, before.y3, ix, iy, s[0] * h, s[1] * h), eps)
        out += ArtPoint(after.x0, after.y0, -z[0] * k, -z[1] * k, ox, oy)
    }
    if (sub.closed && out.size > 2) {
        val a = out.first(); val z = out.last()
        if (hypot(a.x - z.x, a.y - z.y) <= parts[n - 1].length * 1e-3f) {
            out.removeAt(out.size - 1)
            out[0] = a.copy(ix = z.ix, iy = z.iy)
        }
    }
    return ArtSub(out.map { it.marked() }, sub.closed)
}

/** Where a curve's one coordinate turns back between its ends (t of 0 to 2 places). */
internal fun extrema(p0: Float, p1: Float, p2: Float, p3: Float): List<Float> {
    val a = -p0 + 3.0 * p1 - 3.0 * p2 + p3
    val b = 2.0 * (p0 - 2.0 * p1 + p2)
    val c = (p1 - p0).toDouble()
    val size = abs(a) + abs(b) + abs(c)
    val roots = if (abs(a) <= 1e-9 * size) (if (abs(b) <= 1e-12 * size) emptyList() else listOf(-c / b))
    else {
        val q = b * b - 4 * a * c
        if (q < 0) emptyList() else listOf((-b + sqrt(q)) / (2 * a), (-b - sqrt(q)) / (2 * a))
    }
    return roots.filter { it > 0.0 && it < 1.0 }.map { it.toFloat() }
}
