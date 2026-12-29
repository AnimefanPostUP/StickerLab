package com.subspace.stickerlab.anim

import kotlin.math.hypot

/** A point of an area's outline: where it is and its two handles (all in the same units, not relative). */
data class CurvePoint(val x: Float, val y: Float, val inX: Float, val inY: Float, val outX: Float, val outY: Float) {
    /** The outline goes straight on through it: its handles turn together. */
    val smooth: Boolean get() {
        val ax = x - inX; val ay = y - inY; val bx = outX - x; val by = outY - y
        val l = hypot(ax, ay) * hypot(bx, by)
        return l > 1e-10f && (ax * bx + ay * by) / l > 0.96f
    }

    fun movedTo(nx: Float, ny: Float) = CurvePoint(nx, ny, inX + nx - x, inY + ny - y, outX + nx - x, outY + ny - y)

    /** One handle put at ([hx], [hy]) ([out] = the one after the point); on a smooth point the other one stays opposite, as long as it was. */
    fun withHandle(out: Boolean, hx: Float, hy: Float): CurvePoint {
        val d = hypot(hx - x, hy - y)
        val turn = smooth && d > 1e-5f
        val ux = if (turn) (x - hx) / d else 0f; val uy = if (turn) (y - hy) / d else 0f
        return if (out) {
            val l = hypot(inX - x, inY - y)
            copy(outX = hx, outY = hy, inX = if (turn) x + ux * l else inX, inY = if (turn) y + uy * l else inY)
        } else {
            val l = hypot(outX - x, outY - y)
            copy(inX = hx, inY = hy, outX = if (turn) x + ux * l else outX, outY = if (turn) y + uy * l else outY)
        }
    }
}

/** Closed Bezier outlines: made to fit a line drawn by hand, and turned back into the line everything else works with. */
object AreaCurve {
    /** How far (frame units) the curve may be from what was drawn. */
    const val TOLERANCE = 0.008f

    fun pack(points: List<CurvePoint>): List<Float> = points.flatMap { listOf(it.x, it.y, it.inX, it.inY, it.outX, it.outY) }
    fun unpack(curve: List<Float>): List<CurvePoint> = curve.chunked(6).filter { it.size == 6 }.map { CurvePoint(it[0], it[1], it[2], it[3], it[4], it[5]) }

    /** Point [i] of the closed outline [points] made a corner (its handles on the way to its neighbors) or round (both in one line, along them). */
    fun turned(points: List<CurvePoint>, i: Int, sharp: Boolean): CurvePoint {
        val c = points[i]; val a = points[(i + points.size - 1) % points.size]; val b = points[(i + 1) % points.size]
        if (sharp) return c.copy(inX = c.x + (a.x - c.x) / 3f, inY = c.y + (a.y - c.y) / 3f, outX = c.x + (b.x - c.x) / 3f, outY = c.y + (b.y - c.y) / 3f)
        val d = hypot(b.x - a.x, b.y - a.y).takeIf { it > 1e-5f } ?: return c
        val ux = (b.x - a.x) / d; val uy = (b.y - a.y) / d
        val l = hypot(a.x - c.x, a.y - c.y) / 3f; val r = hypot(b.x - c.x, b.y - c.y) / 3f
        return c.copy(inX = c.x - ux * l, inY = c.y - uy * l, outX = c.x + ux * r, outY = c.y + uy * r)
    }

    /** Straight from one of [corners] to the next: their handles lie on the sides, ready to be bent. */
    fun straight(corners: List<Pair<Float, Float>>): List<CurvePoint> = corners.indices.map { i ->
        val (x, y) = corners[i]; val (px, py) = corners[(i + corners.size - 1) % corners.size]; val (nx, ny) = corners[(i + 1) % corners.size]
        CurvePoint(x, y, x + (px - x) / 3f, y + (py - y) / 3f, x + (nx - x) / 3f, y + (ny - y) / 3f)
    }

    /** The closed line along [points], about 64 points long: as fine as the weights are. */
    fun line(points: List<CurvePoint>): List<Pair<Float, Float>> {
        if (points.size < 2) return points.map { it.x to it.y }
        val n = (64 / points.size).coerceIn(3, 16)
        return points.indices.flatMap { i ->
            val a = points[i]; val b = points[(i + 1) % points.size]
            (0 until n).map { k -> at(floatArrayOf(a.x, a.y, a.outX, a.outY, b.inX, b.inY, b.x, b.y), k / n.toFloat()) }
        }
    }

    /** Few points whose curve runs along the closed line [drawn]; corners stay corners. */
    fun fit(drawn: List<Pair<Float, Float>>, tolerance: Float = TOLERANCE): List<CurvePoint> {
        val p = drawn.filterIndexed { i, q -> i == 0 || dist(q, drawn[i - 1]) > 1e-5f }.let { if (it.size > 1 && dist(it.first(), it.last()) < 1e-5f) it.dropLast(1) else it }
        if (p.size < 3) return emptyList()
        val n = p.size
        val corners = corners(p)
        // (a round one starts anywhere: cut into two halves that go on into each other)
        val cuts = when (corners.size) { 0 -> listOf(0, n / 2); 1 -> listOf(corners[0], (corners[0] + n / 2) % n).sorted(); else -> corners }
        val beziers = ArrayList<FloatArray>()
        for (c in cuts.indices) {
            val from = cuts[c]; val to = cuts[(c + 1) % cuts.size].let { if (it <= from) it + n else it }
            val part = (from..to).map { p[it % n] }
            fun along(i: Int) = unit(p[(i + n - 1) % n], p[(i + 1) % n])
            val start = if (from in corners) unit(part[0], part[1]) else along(from)
            val end = if (to % n in corners) unit(part.last(), part[part.size - 2]) else along(to % n).let { -it.first to -it.second }
            cubic(part, start, end, tolerance, beziers, 0)
        }
        return beziers.indices.map { i ->
            val b = beziers[i]; val before = beziers[(i + beziers.size - 1) % beziers.size]
            CurvePoint(b[0], b[1], before[4], before[5], b[2], b[3])
        }
    }

    /** Where the closed line [p] turns sharply: seen over a little way, so a trembling hand makes none. */
    private fun corners(p: List<Pair<Float, Float>>): List<Int> {
        val n = p.size
        val around = p.indices.sumOf { dist(p[it], p[(it + 1) % n]).toDouble() }.toFloat()
        val reach = around * 0.035f
        fun away(i: Int, step: Int): Pair<Float, Float> {
            var at = i; var way = 0f
            for (k in 1 until n) { val next = (at + step + n) % n; way += dist(p[at], p[next]); at = next; if (way >= reach) break }
            return p[at]
        }
        val turn = FloatArray(n) { i -> val a = unit(away(i, -1), p[i]); val b = unit(p[i], away(i, 1)); 1f - (a.first * b.first + a.second * b.second) }
        // the sharpest of its neighborhood; more than about 60 degrees
        val out = ArrayList<Int>()
        for (i in turn.indices.sortedByDescending { turn[it] }) {
            if (turn[i] < 0.5f) break
            if (out.none { o -> way(p, o, i, around) < reach * 1.2f }) out += i
        }
        return out.sorted()
    }

    /** The way along the closed line from [a] to [b], the shorter one. */
    private fun way(p: List<Pair<Float, Float>>, a: Int, b: Int, around: Float): Float {
        var s = 0f
        for (i in minOf(a, b) until maxOf(a, b)) s += dist(p[i], p[i + 1])
        return minOf(s, around - s)
    }

    /** Schneider's fit: one cubic along [p] from [t1] to [t2] (unit tangents into it), split where it is furthest off. */
    private fun cubic(p: List<Pair<Float, Float>>, t1: Pair<Float, Float>, t2: Pair<Float, Float>, tolerance: Float, out: MutableList<FloatArray>, depth: Int) {
        val a = p.first(); val b = p.last(); val chord = dist(a, b)
        fun with(l: Float, r: Float) = floatArrayOf(a.first, a.second, a.first + t1.first * l, a.second + t1.second * l, b.first + t2.first * r, b.second + t2.second * r, b.first, b.second)
        if (p.size == 2) { out += with(chord / 3f, chord / 3f); return }
        val u = FloatArray(p.size)
        for (i in 1 until p.size) u[i] = u[i - 1] + dist(p[i], p[i - 1])
        val whole = u.last().coerceAtLeast(1e-9f)
        for (i in u.indices) u[i] /= whole
        var best = with(chord / 3f, chord / 3f); var worst = Float.MAX_VALUE; var split = p.size / 2
        for (round in 0 until 5) {
            // least squares for how long the two handles are
            var c00 = 0f; var c01 = 0f; var c11 = 0f; var x0 = 0f; var x1 = 0f
            for (i in p.indices) {
                val t = u[i]; val s = 1f - t
                val b0 = s * s * s; val b1 = 3 * s * s * t; val b2 = 3 * s * t * t; val b3 = t * t * t
                val ax = t1.first * b1; val ay = t1.second * b1; val bx = t2.first * b2; val by = t2.second * b2
                val rx = p[i].first - a.first * (b0 + b1) - b.first * (b2 + b3); val ry = p[i].second - a.second * (b0 + b1) - b.second * (b2 + b3)
                c00 += ax * ax + ay * ay; c01 += ax * bx + ay * by; c11 += bx * bx + by * by
                x0 += ax * rx + ay * ry; x1 += bx * rx + by * ry
            }
            val det = c00 * c11 - c01 * c01
            var l = if (kotlin.math.abs(det) < 1e-12f) 0f else (x0 * c11 - x1 * c01) / det
            var r = if (kotlin.math.abs(det) < 1e-12f) 0f else (c00 * x1 - c01 * x0) / det
            if (l < whole * 0.02f || r < whole * 0.02f || l > whole * 1.5f || r > whole * 1.5f) { l = whole / 3f; r = whole / 3f }
            val c = with(l, r)
            var off = 0f; var at = p.size / 2
            for (i in 1 until p.size - 1) dist(at(c, u[i]), p[i]).let { if (it > off) { off = it; at = i } }
            if (off < worst) { worst = off; best = c; split = at }
            if (off < tolerance * 0.5f) break
            // each point to the nearest place on the curve (one Newton step)
            for (i in 1 until p.size - 1) u[i] = nearer(c, p[i], u[i])
        }
        if (worst <= tolerance || depth > 6) { out += best; return }
        val mid = unit(p[split + 1], p[split - 1])
        cubic(p.subList(0, split + 1), t1, mid, tolerance, out, depth + 1)
        cubic(p.subList(split, p.size), -mid.first to -mid.second, t2, tolerance, out, depth + 1)
    }

    private fun nearer(c: FloatArray, p: Pair<Float, Float>, t: Float): Float {
        val s = 1f - t; val q = at(c, t)
        fun d1(k: Int) = 3 * (s * s * (c[2 + k] - c[k]) + 2 * s * t * (c[4 + k] - c[2 + k]) + t * t * (c[6 + k] - c[4 + k]))
        fun d2(k: Int) = 6 * (s * (c[4 + k] - 2 * c[2 + k] + c[k]) + t * (c[6 + k] - 2 * c[4 + k] + c[2 + k]))
        val dx = q.first - p.first; val dy = q.second - p.second
        val low = d1(0) * d1(0) + d1(1) * d1(1) + dx * d2(0) + dy * d2(1)
        return if (kotlin.math.abs(low) < 1e-9f) t else (t - (dx * d1(0) + dy * d1(1)) / low).coerceIn(0f, 1f)
    }

    private fun at(c: FloatArray, t: Float): Pair<Float, Float> {
        val s = 1f - t; val b0 = s * s * s; val b1 = 3 * s * s * t; val b2 = 3 * s * t * t; val b3 = t * t * t
        return c[0] * b0 + c[2] * b1 + c[4] * b2 + c[6] * b3 to c[1] * b0 + c[3] * b1 + c[5] * b2 + c[7] * b3
    }

    private fun dist(a: Pair<Float, Float>, b: Pair<Float, Float>) = hypot(a.first - b.first, a.second - b.second)
    private fun unit(a: Pair<Float, Float>, b: Pair<Float, Float>): Pair<Float, Float> {
        val d = dist(a, b)
        return if (d < 1e-9f) 0f to 0f else (b.first - a.first) / d to (b.second - a.second) / d
    }
}
