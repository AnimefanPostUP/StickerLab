package com.subspace.stickerlab.art

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Few Bézier points through many plain ones (Philip Schneider, "An algorithm for automatically
 * fitting digitized curves"). Used for finger lines, for outlines that come back from Android and
 * for simplifying.
 */
internal object ArtFit {
    /** A line of plain points: x and y apart, and how far along each one is. */
    class Run(val x: DoubleArray, val y: DoubleArray) {
        val size get() = x.size
        val at = DoubleArray(x.size).also { for (i in 1 until x.size) it[i] = it[i - 1] + hypot(x[i] - x[i - 1], y[i] - y[i - 1]) }
        fun sub(a: Int, b: Int) = Run(x.copyOfRange(a, b + 1), y.copyOfRange(a, b + 1))

        /** The same loop beginning at point [k] and ending there again. */
        fun loopFrom(k: Int): Run {
            val n = size - 1
            return Run(DoubleArray(size) { x[(it + k) % n] }, DoubleArray(size) { y[(it + k) % n] })
        }
    }

    private class V(val x: Double, val y: Double) {
        operator fun unaryMinus() = V(-x, -y)
        fun dot(o: V) = x * o.x + y * o.y
        val len get() = hypot(x, y)
        fun unit(): V { val l = len; return if (l > 1e-12) V(x / l, y / l) else V(0.0, 0.0) }
    }

    /** [xy] without broken numbers and repeated points; a closed one ends where it began. */
    fun clean(xy: FloatArray, closed: Boolean): Run {
        val x = ArrayList<Double>(); val y = ArrayList<Double>()
        for (i in 0 until xy.size / 2) {
            val a = xy[i * 2]; val b = xy[i * 2 + 1]
            if (!a.isFinite() || !b.isFinite()) continue
            if (x.isNotEmpty() && hypot(a - x.last(), b - y.last()) < 1e-3) continue
            x += a.toDouble(); y += b.toDouble()
        }
        if (closed && x.size > 1) {
            if (hypot(x[0] - x.last(), y[0] - y.last()) < 1e-3) { x[x.size - 1] = x[0]; y[y.size - 1] = y[0] }
            else { x += x[0]; y += y[0] }
        }
        return Run(x.toDoubleArray(), y.toDoubleArray())
    }

    /** A finger line. Corners are looked for at the scale of [error], so its trembling makes none. */
    fun freehand(xy: FloatArray, error: Double, closed: Boolean): ArtSub {
        var run = clean(xy, closed)
        if (run.size < 3) return ArtSub(List(run.size) { ArtPoint(run.x[it].toFloat(), run.y[it].toFloat()) }, closed && run.size > 2)
        val reach = min(error * 4, run.at.last() / 6)
        var corners = corners(run, reach, closed)
        if (closed && corners.isNotEmpty() && 0 !in corners) {
            run = run.loopFrom(corners[0])
            corners = corners(run, reach, true)
        }
        val loop = closed && 0 !in corners
        val cuts = (listOf(0) + corners + (run.size - 1)).distinct().sorted()
        val seam = if (loop) seam(run, reach) else null
        val pieces = cuts.zipWithNext { a, b ->
            val r = run.sub(a, b)
            val from = if (a == 0 && seam != null) seam else away(r, reach / 2, true)
            val to = if (b == run.size - 1 && seam != null) -seam else away(r, reach / 2, false)
            ArrayList<DoubleArray>().also { fit(r, from, to, error, it, reach / 2, 0) }
        }
        return build(pieces, closed, error * 0.25)
    }

    /** Places where the line, looked at [reach] before and after, changes direction sharply. */
    private fun corners(r: Run, reach: Double, closed: Boolean): List<Int> {
        val n = r.size; val total = r.at.last()
        val bend = DoubleArray(n) { i ->
            val s = r.at[i]
            if (!closed && (s < reach * 0.5 || total - s < reach * 0.5)) 0.0
            else {
                val a = place(r, s - reach, closed); val b = place(r, s + reach, closed)
                val u = V(r.x[i] - a.x, r.y[i] - a.y).unit(); val v = V(b.x - r.x[i], b.y - r.y[i]).unit()
                acos(u.dot(v).coerceIn(-1.0, 1.0))
            }
        }
        val last = if (closed) n - 1 else n
        val out = ArrayList<Int>()
        for (i in (0 until last).sortedByDescending { bend[it] }) {
            if (bend[i] < 0.85) break
            if (out.none { val d = abs(r.at[it] - r.at[i]); min(d, if (closed) total - d else d) < reach * 1.2 }) out += i
        }
        return out.sorted()
    }

    private fun place(r: Run, s: Double, closed: Boolean): V {
        val total = r.at.last()
        val d = if (closed) ((s % total) + total) % total else s.coerceIn(0.0, total)
        var lo = 0; var hi = r.size - 1
        while (hi - lo > 1) { val m = (lo + hi) / 2; if (r.at[m] <= d) lo = m else hi = m }
        val l = r.at[hi] - r.at[lo]
        val t = if (l > 0) (d - r.at[lo]) / l else 0.0
        return V(r.x[lo] + (r.x[hi] - r.x[lo]) * t, r.y[lo] + (r.y[hi] - r.y[lo]) * t)
    }

    private fun seam(r: Run, reach: Double): V {
        val a = place(r, -reach / 2, true); val b = place(r, reach / 2, true)
        return V(b.x - a.x, b.y - a.y).unit()
    }

    /** The direction into the run from its start (or back into it from its end), read over [reach]. */
    private fun away(r: Run, reach: Double, start: Boolean): V {
        val total = r.at.last()
        val d = min(reach, total)
        val p = if (start) place(r, d, false) else place(r, total - d, false)
        val i = if (start) 0 else r.size - 1
        val v = V(p.x - r.x[i], p.y - r.y[i]).unit()
        val k = if (start) 1 else r.size - 2
        return if (v.len > 0) v else V(r.x[k] - r.x[i], r.y[k] - r.y[i]).unit()
    }

    /**
     * An outline that Android gave back as exact places on it, close enough together to stay within
     * [fine]: long straight sides and corners are told apart from curves, only the curves are fitted.
     */
    fun exact(xy: FloatArray, fine: Double, error: Double, closed: Boolean): ArtSub {
        var r = clean(xy, closed)
        if (r.size < 3) return ArtSub(List(r.size) { ArtPoint(r.x[it].toFloat(), r.y[it].toFloat()) }, closed && r.size > 2)
        fun marks(run: Run): Pair<BooleanArray, BooleanArray> {
            val n = run.size - 1
            val bend = DoubleArray(run.size) { i ->
                if (!closed && (i == 0 || i == n)) 0.0
                else {
                    val h = if (i == 0) n - 1 else i - 1; val j = if (i == n) 1 else i + 1
                    val u = V(run.x[i] - run.x[h], run.y[i] - run.y[h]).unit(); val v = V(run.x[j] - run.x[i], run.y[j] - run.y[i]).unit()
                    acos(u.dot(v).coerceIn(-1.0, 1.0))
                }
            }
            val corner = BooleanArray(run.size) { i ->
                val h = if (i == 0) n - 1 else i - 1; val j = if (i == n) 1 else i + 1
                val near = if (!closed && (i == 0 || i == n)) 0.0 else max(bend[h], bend[j])
                bend[i] > 0.6 || (bend[i] > 0.2 && bend[i] > 3 * near)
            }
            // so long for its bends that a curve would have left it: a straight side (a corner says nothing about that)
            fun soft(i: Int) = if (corner[i]) 0.0 else bend[i]
            val straight = BooleanArray(n) {
                (corner[it] && corner[it + 1]) || (run.at[it + 1] - run.at[it]) * max(soft(it), soft(it + 1)) / 8 > 4 * fine
            }
            return straight to corner
        }
        var (straight, corner) = marks(r)
        fun cut(i: Int): Boolean {
            val n = r.size - 1
            return corner[i] || (if (i > 0) straight[i - 1] else closed && straight[n - 1]) || (if (i < n) straight[i] else closed && straight[0])
        }
        if (closed && !cut(0)) {
            val k = (1 until r.size - 1).firstOrNull { cut(it) }
            if (k != null) { r = r.loopFrom(k); marks(r).let { straight = it.first; corner = it.second } }
        }
        val n = r.size - 1
        val loop = closed && !cut(0)
        val cuts = (0..n).filter { it == 0 || it == n || cut(it) }
        val pieces = cuts.zipWithNext { a, b ->
            val out = ArrayList<DoubleArray>()
            if (b == a + 1) out += lineOf(r.x[a], r.y[a], r.x[b], r.y[b])
            else {
                fun chord(i: Int) = V(r.x[i + 1] - r.x[i], r.y[i + 1] - r.y[i]).unit()
                val from = when {
                    loop && a == 0 -> middle(chord(n - 1), chord(0))
                    !corner[a] && a > 0 && straight[a - 1] -> chord(a - 1)
                    !corner[a] && a == 0 && closed && straight[n - 1] -> chord(n - 1)
                    else -> lead(r, a, a + 1, a + 2)
                }
                val to = when {
                    loop && b == n -> -middle(chord(n - 1), chord(0))
                    !corner[b] && b < n && straight[b] -> -chord(b)
                    !corner[b] && b == n && closed && straight[0] -> -chord(0)
                    else -> lead(r, b, b - 1, b - 2)
                }
                fit(r.sub(a, b), from, to, error, out, 0.0, 0)
            }
            out
        }
        return build(pieces, closed, fine)
    }

    private fun middle(a: V, b: V) = V(a.x + b.x, a.y + b.y).unit().let { if (it.len > 0) it else a }

    /** The direction a curve leaves point [i] in, seen from the next two: the bend between them carried on backward. */
    private fun lead(r: Run, i: Int, j: Int, k: Int): V {
        val a = V(r.x[j] - r.x[i], r.y[j] - r.y[i]); val b = V(r.x[k] - r.x[j], r.y[k] - r.y[j])
        val u = a.unit(); val v = b.unit()
        val bend = kotlin.math.atan2(u.x * v.y - u.y * v.x, u.dot(v))
        val back = -bend * a.len / (a.len + b.len).coerceAtLeast(1e-12)
        if (abs(back) > 0.6) return u
        val c = kotlin.math.cos(back); val s = kotlin.math.sin(back)
        return V(u.x * c - u.y * s, u.x * s + u.y * c)
    }

    private fun lineOf(ax: Double, ay: Double, bx: Double, by: Double) = doubleArrayOf(ax, ay, ax, ay, bx, by, bx, by)

    /** One curve through [xy] leaving and arriving in the given directions (both pointing into it), or null. */
    fun single(xy: FloatArray, fx: Float, fy: Float, tx: Float, ty: Float): FloatArray? {
        val r = clean(xy, false)
        if (r.size < 3) return null
        val from = V(fx.toDouble(), fy.toDouble()).unit(); val to = V(tx.toDouble(), ty.toDouble()).unit()
        var u = DoubleArray(r.size) { r.at[it] / r.at.last() }
        var c = curve(r, u, from, to)
        repeat(8) { u = better(r, u, c); c = curve(r, u, from, to) }
        return FloatArray(8) { c[it].toFloat() }
    }

    private fun fit(r: Run, from: V, to: V, error: Double, out: MutableList<DoubleArray>, reach: Double, deep: Int) {
        val n = r.size
        if (n == 2) {
            val d = r.at.last() / 3
            out += doubleArrayOf(r.x[0], r.y[0], r.x[0] + from.x * d, r.y[0] + from.y * d, r.x[1] + to.x * d, r.y[1] + to.y * d, r.x[1], r.y[1])
            return
        }
        var u = DoubleArray(n) { r.at[it] / r.at.last() }
        var c = curve(r, u, from, to)
        var worst = worst(r, u, c)
        var tries = 0
        while (worst.second > error && worst.second < error * 40 && tries++ < 24) {
            u = better(r, u, c)
            c = curve(r, u, from, to)
            worst = worst(r, u, c)
        }
        if (worst.second <= error || deep > 40) { out += c; return }
        val k = worst.first.coerceIn(1, n - 2)
        // the direction through the split: across its neighbours, further apart on a trembling line
        val a = if (reach > 0) place(r, r.at[k] - reach, false) else V(r.x[k - 1], r.y[k - 1])
        val b = if (reach > 0) place(r, r.at[k] + reach, false) else V(r.x[k + 1], r.y[k + 1])
        var mid = if (reach > 0) V(b.x - a.x, b.y - a.y).unit() else {
            // each neighbour counts the more the closer it is
            val p = V(r.x[k] - a.x, r.y[k] - a.y); val q = V(b.x - r.x[k], b.y - r.y[k])
            val lp = p.len.coerceAtLeast(1e-12); val lq = q.len.coerceAtLeast(1e-12)
            V(p.x / lp * lq + q.x / lq * lp, p.y / lp * lq + q.y / lq * lp).unit()
        }
        if (mid.len == 0.0) mid = V(r.x[k + 1] - r.x[k], r.y[k + 1] - r.y[k]).unit()
        fit(r.sub(0, k), from, -mid, error, out, reach, deep + 1)
        fit(r.sub(k, n - 1), mid, to, error, out, reach, deep + 1)
    }

    /** The least far off curve with the given end directions, when point i belongs at u(i). */
    private fun curve(r: Run, u: DoubleArray, from: V, to: V): DoubleArray {
        val x0 = r.x.first(); val y0 = r.y.first(); val x3 = r.x.last(); val y3 = r.y.last()
        var c00 = 0.0; var c01 = 0.0; var c11 = 0.0; var d0 = 0.0; var d1 = 0.0
        val dot = from.dot(to)
        for (i in u.indices) {
            val t = u[i]; val s = 1 - t
            val b0 = s * s * s; val b1 = 3 * s * s * t; val b2 = 3 * s * t * t; val b3 = t * t * t
            c00 += b1 * b1; c01 += b1 * b2 * dot; c11 += b2 * b2
            val ex = r.x[i] - (x0 * (b0 + b1) + x3 * (b2 + b3)); val ey = r.y[i] - (y0 * (b0 + b1) + y3 * (b2 + b3))
            d0 += (from.x * ex + from.y * ey) * b1; d1 += (to.x * ex + to.y * ey) * b2
        }
        val det = c00 * c11 - c01 * c01
        val way = r.at.last(); val chord = hypot(x3 - x0, y3 - y0)
        var a = 0.0; var b = 0.0
        if (abs(det) > 1e-12 * max(c00 * c11, 1e-30)) { a = (d0 * c11 - d1 * c01) / det; b = (c00 * d1 - c01 * d0) / det }
        val least = 1e-4 * way
        // handles that turned round or shot off: the plain third of the way instead
        if (!(a > least && b > least && a < way * 1.5 && b < way * 1.5)) { val d = (if (chord > 0) chord else way) / 3; a = d; b = d }
        return doubleArrayOf(x0, y0, x0 + from.x * a, y0 + from.y * a, x3 + to.x * b, y3 + to.y * b, x3, y3)
    }

    private fun at(c: DoubleArray, k: Int, t: Double): Double {
        val s = 1 - t
        return s * s * s * c[k] + 3 * s * s * t * c[2 + k] + 3 * s * t * t * c[4 + k] + t * t * t * c[6 + k]
    }

    private fun worst(r: Run, u: DoubleArray, c: DoubleArray): Pair<Int, Double> {
        var best = r.size / 2; var most = 0.0
        for (i in 1 until r.size - 1) {
            val d = hypot(at(c, 0, u[i]) - r.x[i], at(c, 1, u[i]) - r.y[i])
            if (d > most) { most = d; best = i }
        }
        return best to most
    }

    /** One Newton step for every point toward the place of the curve closest to it. */
    private fun better(r: Run, u: DoubleArray, c: DoubleArray): DoubleArray {
        fun d1(k: Int, t: Double) = 3 * ((1 - t) * (1 - t) * (c[2 + k] - c[k]) + 2 * (1 - t) * t * (c[4 + k] - c[2 + k]) + t * t * (c[6 + k] - c[4 + k]))
        fun d2(k: Int, t: Double) = 6 * ((1 - t) * (c[4 + k] - 2 * c[2 + k] + c[k]) + t * (c[6 + k] - 2 * c[4 + k] + c[2 + k]))
        val out = DoubleArray(u.size) { i ->
            val t = u[i]
            val ex = at(c, 0, t) - r.x[i]; val ey = at(c, 1, t) - r.y[i]
            val ax = d1(0, t); val ay = d1(1, t)
            val low = ax * ax + ay * ay + ex * d2(0, t) + ey * d2(1, t)
            if (abs(low) < 1e-12) t else (t - (ex * ax + ey * ay) / low).coerceIn(0.0, 1.0)
        }
        for (i in 1 until out.size) if (out[i] < out[i - 1]) out[i] = out[i - 1]
        return out
    }

    /** The fitted runs as one outline; curves flatter than [flat] become straight sides. */
    private fun build(pieces: List<List<DoubleArray>>, closed: Boolean, flat: Double): ArtSub {
        val pen = ArtPen()
        var first = true
        for (c in pieces.flatten()) {
            val f = FloatArray(8) { c[it].toFloat() }
            if (first) { pen.line(f[0], f[1]); first = false }
            val l = hypot(c[6] - c[0], c[7] - c[1])
            fun off(k: Int) = if (l > 0) abs((c[k] - c[0]) * (c[7] - c[1]) - (c[k + 1] - c[1]) * (c[6] - c[0])) / l else 1e9
            if (off(2) < flat && off(4) < flat) pen.line(f[6], f[7]) else pen.curve(f[2], f[3], f[4], f[5], f[6], f[7])
        }
        return pen.finish(closed)
    }
}
