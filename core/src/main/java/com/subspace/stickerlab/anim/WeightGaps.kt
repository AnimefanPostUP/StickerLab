package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.WeightMap
import java.util.PriorityQueue
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** What a lasso around a part of the picture does to its weights. */
enum class LassoOp(val label: String) {
    /** The bone that carries most of the part carries all of it: it moves as one stiff piece. */
    PIECE("One piece"),
    /** The bone picked carries it. */
    BONE("This bone"),
    /** Back toward the automatic, soft blend. */
    SOFT("Softer"),
}

/**
 * Where the picture is, over the box of a [WeightMap]: [n] × [n] points of its [alpha]. A point counts as picture from
 * [cut] (0..1 of the most opaque one) on, so a faint shadow or a soft edge does not bridge the gap between two parts.
 */
class PictureMask(val n: Int, private val alpha: ByteArray, cut: Float) {
    /** The least alpha (1..255) that counts. */
    val least: Int = max(1, ((alpha.maxOfOrNull { it.toInt() and 255 } ?: 0) * cut.coerceIn(0f, 1f)).toInt())
    private val on = BooleanArray(n * n) { (alpha[it].toInt() and 255) >= least }
    val empty: Boolean = on.none { it }

    fun at(x: Int, y: Int) = x in 0 until n && y in 0 until n && on[y * n + x]

    /** The cells of a [res]² grid with any picture in them. */
    fun cells(res: Int): BooleanArray = cellsOf(res, on)

    /** The cells of a [res]² grid that hold one of [points]. */
    private fun cellsOf(res: Int, points: BooleanArray): BooleanArray {
        val out = BooleanArray(res * res)
        // (a grid finer than the mask: every cell looks at its own point)
        if (res > n) for (cy in 0 until res) for (cx in 0 until res) out[cy * res + cx] = points[cy * n / res * n + cx * n / res]
        else for (y in 0 until n) for (x in 0 until n) if (points[y * n + x]) out[y * res / n * res + x * res / n] = true
        return out
    }

    /**
     * The cells of [m] a brush at ([px], [py]) (local units), [r] in radius, reaches without leaving the picture: the part
     * under it, not one across a gap. Null = there is no picture under it.
     */
    fun reach(m: WeightMap, px: Float, py: Float, r: Float): BooleanArray? {
        val sx = (m.x1 - m.x0) / n; val sy = (m.y1 - m.y0) / n
        fun d2(x: Int, y: Int): Float { val a = m.x0 + (x + 0.5f) * sx - px; val b = m.y0 + (y + 0.5f) * sy - py; return a * a + b * b }
        val xa = ((px - r - m.x0) / sx).toInt().coerceIn(0, n - 1); val xb = ((px + r - m.x0) / sx).toInt().coerceIn(0, n - 1)
        val ya = ((py - r - m.y0) / sy).toInt().coerceIn(0, n - 1); val yb = ((py + r - m.y0) / sy).toInt().coerceIn(0, n - 1)
        var seed = -1; var best = r * r * 0.25f
        for (y in ya..yb) for (x in xa..xb) if (on[y * n + x]) d2(x, y).let { if (it <= best) { best = it; seed = y * n + x } }
        if (seed < 0) return null
        val got = BooleanArray(n * n)
        val todo = ArrayDeque<Int>()
        got[seed] = true; todo += seed
        while (todo.isNotEmpty()) {
            val p = todo.removeFirst(); val x = p % n; val y = p / n
            for (k in 0 until 4) {
                val qx = x + DX[k]; val qy = y + DY[k]
                if (qx !in xa..xb || qy !in ya..yb) continue
                val q = qy * n + qx
                if (got[q] || !on[q] || d2(qx, qy) > r * r) continue
                got[q] = true; todo += q
            }
        }
        return cellsOf(m.res, got)
    }

    /** The [ways] from the line between two joints, kept for the next time (dragging a joint changes only the bones at it). */
    internal fun wayFrom(m: WeightMap, ax: Float, ay: Float, bx: Float, by: Float): FloatArray {
        val key = listOf(m.x0, m.y0, m.x1, m.y1, ax, ay, bx, by)
        synchronized(ways) { ways[key]?.let { return it } }
        return ways(m, under(m, ax, ay, bx, by)).also { synchronized(ways) { ways[key] = it } }
    }
    private val ways = object : LinkedHashMap<List<Float>, FloatArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Float>, FloatArray>?) = size > 48
    }

    /** How far every point is from the nearest of [seeds] going through the picture only (local units of [m]); infinite = no way there. */
    internal fun ways(m: WeightMap, seeds: List<Int>): FloatArray {
        val sx = (m.x1 - m.x0) / n; val sy = (m.y1 - m.y0) / n; val sd = hypot(sx, sy)
        val d = FloatArray(n * n) { Float.POSITIVE_INFINITY }
        // (distance and point packed into one number: positive floats sort by their bits)
        val q = PriorityQueue<Long>()
        fun put(p: Int, v: Float) { if (v < d[p]) { d[p] = v; q += (v.toRawBits().toLong() shl 32) or p.toLong() } }
        seeds.forEach { put(it, 0f) }
        while (true) {
            val top = q.poll() ?: break
            val p = (top and 0xFFFFFFFFL).toInt(); val v = Float.fromBits((top ushr 32).toInt())
            if (v > d[p]) continue
            val x = p % n; val y = p / n
            for (k in 0 until 8) {
                val qx = x + DX[k]; val qy = y + DY[k]
                if (!at(qx, qy)) continue
                // (not slipping diagonally between two parts that only touch at a corner)
                if (k >= 4 && !at(x, qy) && !at(qx, y)) continue
                put(qy * n + qx, v + if (k >= 4) sd else if (DY[k] == 0) sx else sy)
            }
        }
        return d
    }

    /** The points of the picture under the line from ([ax], [ay]) to ([bx], [by]); when it is all beside it, the nearest one. */
    internal fun under(m: WeightMap, ax: Float, ay: Float, bx: Float, by: Float): List<Int> {
        val sx = (m.x1 - m.x0) / n; val sy = (m.y1 - m.y0) / n
        val out = LinkedHashSet<Int>()
        for (i in 0..2 * n) {
            val t = i / (2f * n)
            val x = ((ax + (bx - ax) * t - m.x0) / sx).toInt(); val y = ((ay + (by - ay) * t - m.y0) / sy).toInt()
            if (at(x, y)) out += y * n + x
        }
        if (out.isEmpty()) {
            var best = Float.MAX_VALUE; var p = -1
            for (i in on.indices) if (on[i]) Weights.segment(m.x0 + (i % n + 0.5f) * sx, m.y0 + (i / n + 0.5f) * sy, ax, ay, bx, by).let { if (it < best) { best = it; p = i } }
            if (p >= 0) out += p
        }
        return out.toList()
    }

    companion object {
        private val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        private val DY = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)

        /** The alpha of the picture [px] ([w] × [h]) at [n]² points of [box] (left, top, right, bottom in local units), [to] = local units → its pixels. */
        fun sample(px: IntArray, w: Int, h: Int, to: FloatArray, box: FloatArray, n: Int): ByteArray {
            val out = ByteArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                val lx = box[0] + (box[2] - box[0]) * (x + 0.5f) / n; val ly = box[1] + (box[3] - box[1]) * (y + 0.5f) / n
                // affine: the picture placement has no perspective
                val qx = kotlin.math.floor(to[0] * lx + to[1] * ly + to[2]).toInt(); val qy = kotlin.math.floor(to[3] * lx + to[4] * ly + to[5]).toInt()
                if (qx in 0 until w && qy in 0 until h) out[y * n + x] = (px[qy * w + qx] ushr 24).toByte()
            }
            return out
        }
    }
}

/** Painted weights that respect the picture's transparent gaps, and the lasso. */
object WeightGaps {
    /**
     * The cells without picture take the shares of the nearest cell that has some. They are never seen, but the picture's
     * edge is blended with them, and a mesh corner beside the picture moves its edge by them.
     */
    fun fill(m: WeightMap, f: FloatArray, ch: Int, mask: PictureMask) {
        val res = m.res
        val has = mask.cells(res)
        if (has.none { it }) return
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val from = IntArray(res * res) { if (has[it]) it else -1 }
        fun d2(a: Int, b: Int): Float { val x = (a % res - b % res) * cw; val y = (a / res - b / res) * chh; return x * x + y * y }
        // two sweeps over the grid, each cell asking its neighbors for their nearest one
        fun ask(p: Int, x: Int, y: Int) {
            if (x !in 0 until res || y !in 0 until res) return
            val s = from[y * res + x]
            if (s >= 0 && (from[p] < 0 || d2(p, s) < d2(p, from[p]))) from[p] = s
        }
        repeat(2) {
            for (y in 0 until res) for (x in 0 until res) { val p = y * res + x; if (!has[p]) { ask(p, x - 1, y); ask(p, x, y - 1); ask(p, x - 1, y - 1); ask(p, x + 1, y - 1) } }
            for (y in res - 1 downTo 0) for (x in res - 1 downTo 0) { val p = y * res + x; if (!has[p]) { ask(p, x + 1, y); ask(p, x, y + 1); ask(p, x + 1, y + 1); ask(p, x - 1, y + 1) } }
        }
        for (p in from.indices) if (!has[p] && from[p] >= 0) f.copyInto(f, p * ch, from[p] * ch, from[p] * ch + ch)
    }

    /**
     * Every bone lets go of what it only reaches across a gap: its share shrinks the longer the way to it through the
     * picture is than the straight one, to nothing where there is no way. The other bones there take over.
     */
    fun cut(m: WeightMap, f: FloatArray, channels: List<String>, rig: Rig, mask: PictureMask) {
        if (mask.empty) return
        val res = m.res; val n = mask.n; val ch = channels.size
        val has = mask.cells(res)
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val e = 3f * max((m.x1 - m.x0) / n, (m.y1 - m.y0) / n)
        val keep = Array(ch) { FloatArray(res * res) { 1f } }
        channels.forEachIndexed { c, id ->
            val b = rig.bone(id) ?: return@forEachIndexed
            val a = rig.joint(b.a) ?: return@forEachIndexed; val z = rig.joint(b.b) ?: return@forEachIndexed
            val way = mask.wayFrom(m, a.x, a.y, z.x, z.y)
            for (p in 0 until res * res) {
                if (!has[p]) continue
                val cx = p % res; val cy = p / res
                // the shortest way to any of the cell's points
                var g = Float.POSITIVE_INFINITY
                for (y in cy * n / res..max(cy * n / res, (cy + 1) * n / res - 1)) for (x in cx * n / res..max(cx * n / res, (cx + 1) * n / res - 1)) g = min(g, way[y * n + x])
                val straight = Weights.segment(m.x0 + (cx + 0.5f) * cw, m.y0 + (cy + 0.5f) * chh, a.x, a.y, z.x, z.y)
                // (steps in 8 directions make a slanted way up to a twelfth longer)
                val k = if (g.isInfinite()) 0f else min(1f, (straight * 1.1f + e) / (g + e))
                keep[c][p] = k * k * k * k
            }
        }
        for (p in 0 until res * res) {
            if (!has[p]) continue
            val base = p * ch
            var sum = 0f
            for (c in 0 until ch) sum += f[base + c] * keep[c][p]
            // nobody left (a loose bit of picture): as it was
            if (sum <= 1e-4f) continue
            for (c in 0 until ch) f[base + c] = f[base + c] * keep[c][p] / sum
        }
        fill(m, f, ch, mask)
    }

    /** ([x], [y]) lies inside the closed line [loop]. */
    fun inside(loop: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
        var got = false
        var j = loop.size - 1
        for (i in loop.indices) {
            val (ax, ay) = loop[i]; val (bx, by) = loop[j]
            if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) got = !got
            j = i
        }
        return got
    }

    /**
     * The part of the picture inside [loop] (local units): [op] by [amount] (0..1), fading out over a cell and a half at the
     * line. [c] = the channel picked ([LassoOp.BONE]); [soft] = the automatic shares in the same channels ([LassoOp.SOFT]).
     * [mask] null = everything inside counts. False = there is nothing inside.
     */
    fun lasso(m: WeightMap, f: FloatArray, ch: Int, loop: List<Pair<Float, Float>>, op: LassoOp, c: Int, amount: Float, soft: FloatArray?, mask: PictureMask?): Boolean {
        if (loop.size < 3) return false
        val res = m.res
        val has = mask?.cells(res)
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val fade = 1.5f * max(cw, chh)
        val by = FloatArray(res * res)
        var any = false
        for (p in by.indices) {
            if (has != null && !has[p]) continue
            val x = m.x0 + (p % res + 0.5f) * cw; val y = m.y0 + (p / res + 0.5f) * chh
            if (!inside(loop, x, y)) continue
            var d = Float.MAX_VALUE
            for (i in loop.indices) { val a = loop[i]; val b = loop[(i + 1) % loop.size]; d = min(d, Weights.segment(x, y, a.first, a.second, b.first, b.second)) }
            by[p] = amount.coerceIn(0f, 1f) * (0.35f + 0.65f * min(1f, d / fade))
            // (well inside: all of it)
            if (d >= fade) by[p] = amount.coerceIn(0f, 1f)
            any = true
        }
        if (!any) return false
        val to = if (op == LassoOp.PIECE) {
            val sum = FloatArray(ch)
            for (p in by.indices) if (by[p] > 0f) for (j in 0 until ch) sum[j] += f[p * ch + j] * by[p]
            sum.indices.maxByOrNull { sum[it] } ?: return false
        } else c
        for (p in by.indices) {
            val k = by[p]
            if (k <= 0f) continue
            for (j in 0 until ch) {
                val goal = if (op == LassoOp.SOFT) (soft ?: return false)[p * ch + j] else if (j == to) 1f else 0f
                f[p * ch + j] += (goal - f[p * ch + j]) * k
            }
        }
        if (mask != null) fill(m, f, ch, mask)
        return true
    }
}
