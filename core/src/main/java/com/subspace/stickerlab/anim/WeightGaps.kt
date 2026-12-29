package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.BoneSystem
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
class PictureMask(
    val n: Int, private val alpha: ByteArray, private val cut: Float,
    /** The cuts drawn into the picture, over the same box: like gaps, but nothing of the picture is missing. */
    private val walls: Walls? = null,
) {
    /** The least alpha (1..255) that counts. */
    val least: Int = max(1, ((alpha.maxOfOrNull { it.toInt() and 255 } ?: 0) * cut.coerceIn(0f, 1f)).toInt())
    private val on = BooleanArray(n * n) { (alpha[it].toInt() and 255) >= least }
    val empty: Boolean = on.none { it }

    /** The same spots count as picture: a picture drawn anew that looks the same is the same. */
    override fun equals(other: Any?) = this === other || other is PictureMask && walls === other.walls && n == other.n && on.contentEquals(other.on)
    override fun hashCode() = on.contentHashCode()

    /** As [equals], but for spots along the picture's edges: it was drawn at another size. */
    fun near(o: PictureMask): Boolean {
        if (this === o) return true
        if (walls !== o.walls || n != o.n) return false
        fun around(p: Int, m: PictureMask, v: Boolean): Boolean {
            val x = p % n; val y = p / n
            for (b in max(0, y - EDGE)..min(n - 1, y + EDGE)) for (a in max(0, x - EDGE)..min(n - 1, x + EDGE)) if (m.on[b * n + a] == v) return true
            return false
        }
        return on.indices.all { on[it] == o.on[it] || around(it, this, o.on[it]) && around(it, o, on[it]) }
    }

    private val shut: ByteArray? = walls?.shut(n)
    /** A cut lies between point [p] and its neighbor [k]. */
    private fun shut(p: Int, k: Int) = shut != null && shut[p].toInt() shr k and 1 != 0
    private val owns = HashMap<Int, BooleanArray>()

    /** The same picture with [walls] in it. */
    fun with(walls: Walls) = PictureMask(n, alpha, cut, walls)

    /** Per point: it lies on its [res]² cell's side of the cuts; null = all do. */
    internal fun own(res: Int): BooleanArray? = if (walls == null || res > n) null else synchronized(owns) { owns.getOrPut(res) { walls.own(n, res) } }
    /** Per cell of a [res]² grid the neighbors behind a cut ([Walls.shut]). */
    internal fun shutCells(res: Int): ByteArray? = walls?.shut(res)

    fun at(x: Int, y: Int) = x in 0 until n && y in 0 until n && on[y * n + x]

    /** The cells of a [res]² grid with any picture in them. */
    fun cells(res: Int): BooleanArray = cellsOf(res, own(res)?.let { o -> BooleanArray(n * n) { on[it] && o[it] } } ?: on)

    /** The cells of a [res]² grid that hold one of [points]. */
    private fun cellsOf(res: Int, points: BooleanArray): BooleanArray {
        val out = BooleanArray(res * res)
        // (a grid finer than the mask: every cell looks at its own point)
        if (res > n) for (cy in 0 until res) for (cx in 0 until res) out[cy * res + cx] = points[cy * n / res * n + cx * n / res]
        else for (y in 0 until n) for (x in 0 until n) if (points[y * n + x]) out[y * res / n * res + x * res / n] = true
        return out
    }

    /**
     * The points of the picture a brush at ([px], [py]) (local units), [r] in radius, reaches without leaving the picture: the
     * part under it, not one across a gap. [from] = what it reached just before: it goes on from there only, so a finger moved
     * over a gap does not take the brush to the other side. Null = nothing there to paint.
     */
    fun reach(m: WeightMap, px: Float, py: Float, r: Float, from: BooleanArray? = null): BooleanArray? {
        val sx = (m.x1 - m.x0) / n; val sy = (m.y1 - m.y0) / n
        fun d2(x: Int, y: Int): Float { val a = m.x0 + (x + 0.5f) * sx - px; val b = m.y0 + (y + 0.5f) * sy - py; return a * a + b * b }
        val xa = ((px - r - m.x0) / sx).toInt().coerceIn(0, n - 1); val xb = ((px + r - m.x0) / sx).toInt().coerceIn(0, n - 1)
        val ya = ((py - r - m.y0) / sy).toInt().coerceIn(0, n - 1); val yb = ((py + r - m.y0) / sy).toInt().coerceIn(0, n - 1)
        var seed = -1; var best = if (from == null) r * r * 0.25f else r * r
        val start = from ?: on
        for (y in ya..yb) for (x in xa..xb) if (start[y * n + x]) d2(x, y).let { if (it <= best) { best = it; seed = y * n + x } }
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
                if (got[q] || !on[q] || shut(p, k) || d2(qx, qy) > r * r) continue
                got[q] = true; todo += q
            }
        }
        return got
    }

    /** The cells of a [res]² grid whose picture is mostly at the points [got] (one that also touches the other side of a gap goes to the side with more of it). */
    fun held(res: Int, got: BooleanArray): BooleanArray {
        if (res > n) return cellsOf(res, got)
        val mine = IntArray(res * res)
        for (y in 0 until n) for (x in 0 until n) { val p = y * n + x; if (on[p]) mine[y * res / n * res + x * res / n] += if (got[p]) 1 else -1 }
        val any = cellsOf(res, got)
        return BooleanArray(res * res) { any[it] && mine[it] >= 0 }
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
                if (!at(qx, qy) || shut(p, k)) continue
                // (not slipping diagonally between two parts that only touch at a corner)
                if (k >= 4 && !at(x, qy) && !at(qx, y)) continue
                put(qy * n + qx, v + if (k >= 4) sd else if (DY[k] == 0) sx else sy)
            }
        }
        return d
    }

    /**
     * How deep every point lies in the area of [lines], through the picture (local units of [m]): below 0 outside it, 0 at its
     * edge; at most [FAR], which is also where no way leads to the edge. Kept for the next time.
     */
    internal fun depth(m: WeightMap, lines: List<com.subspace.stickerlab.data.AreaLine>): FloatArray {
        val key = listOf(m.x0, m.y0, m.x1, m.y1, lines)
        synchronized(depths) { depths[key]?.let { return it } }
        val sx = (m.x1 - m.x0) / n; val sy = (m.y1 - m.y0) / n
        val loops = lines.map { it.points to it.add }
        val within = BooleanArray(n * n) { on[it] && com.subspace.stickerlab.data.StiffPart.holds(loops, m.x0 + (it % n + 0.5f) * sx, m.y0 + (it / n + 0.5f) * sy) }
        // the points on either side of the edge, where the picture goes on across it
        val edge = (0 until n * n).filter { p -> on[p] && (0 until 4).any { k -> at(p % n + DX[k], p / n + DY[k]) && !shut(p, k) && within[(p / n + DY[k]) * n + p % n + DX[k]] != within[p] } }
        val d = ways(m, edge)
        for (p in d.indices) d[p] = min(FAR, d[p] + 0.5f * min(sx, sy)).let { if (within[p]) it else -it }
        return d.also { synchronized(depths) { depths[key] = it } }
    }
    private val depths = object : LinkedHashMap<List<Any>, FloatArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any>, FloatArray>?) = size > 24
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
        /** How many spots a picture's edge may lie apart at two sizes ([near]). */
        private const val EDGE = 2

        internal const val FAR = 10f

        /** A picture without any gaps. */
        internal val SOLID by lazy { PictureMask(128, ByteArray(128 * 128) { -1 }, 0.5f) }

        private val DX = Walls.DX
        private val DY = Walls.DY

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
        val shut = mask.shutCells(res)
        fun ask(p: Int, x: Int, y: Int) {
            if (x !in 0 until res || y !in 0 until res) return
            // (not from behind a cut)
            if (shut != null && shut[p].toInt() != 0 && (0 until 8).any { k -> shut[p].toInt() shr k and 1 != 0 && p % res + Walls.DX[k] == x && p / res + Walls.DY[k] == y }) return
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
    fun cut(m: WeightMap, f: FloatArray, channels: List<String>, boneSystem: BoneSystem, mask: PictureMask) {
        if (mask.empty) return
        val res = m.res; val n = mask.n; val ch = channels.size
        val has = mask.cells(res); val own = mask.own(res)
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val e = 3f * max((m.x1 - m.x0) / n, (m.y1 - m.y0) / n)
        val keep = Array(ch) { FloatArray(res * res) { 1f } }
        channels.forEachIndexed { c, id ->
            val b = boneSystem.bone(id) ?: return@forEachIndexed
            val a = boneSystem.joint(b.a) ?: return@forEachIndexed; val z = boneSystem.joint(b.b) ?: return@forEachIndexed
            val way = mask.wayFrom(m, a.x, a.y, z.x, z.y)
            for (p in 0 until res * res) {
                if (!has[p]) continue
                val cx = p % res; val cy = p / res
                // the shortest way to any of the cell's points
                var g = Float.POSITIVE_INFINITY
                for (y in cy * n / res..max(cy * n / res, (cy + 1) * n / res - 1)) for (x in cx * n / res..max(cx * n / res, (cx + 1) * n / res - 1)) if (own == null || own[y * n + x]) g = min(g, way[y * n + x])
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

    /**
     * The areas marked stiff: each hangs on the bone that carries most of it, going over into what is around it as wide as its
     * blend says, half of it on either side of its edge and never across a gap. Where two meet they go over into each
     * other; where they overlap the later one counts. [mask] null = the picture has no gaps. [softer] = the shares inside an
     * area before that, when it has a Smooth of its own; [own] = the channel of an area that swings on its own: it takes over
     * what the area's bone carries there. Which bone that is (its channel), per area.
     */
    fun areas(m: WeightMap, f: FloatArray, ch: Int, parts: List<com.subspace.stickerlab.data.StiffPart>, mask: PictureMask?,
        softer: (com.subspace.stickerlab.data.StiffPart) -> FloatArray? = { null }, own: Map<String, Int> = emptyMap(),
    ): Map<String, Int> {
        val pic = mask ?: PictureMask.SOLID
        val res = m.res; val n = pic.n
        val has = pic.cells(res); val own0 = pic.own(res)
        val w = m.x1 - m.x0; val h = m.y1 - m.y0
        val left = FloatArray(res * res) { 1f }
        val add = FloatArray(f.size)
        val main = HashMap<String, Int>()
        val swings = ArrayList<Triple<Int, Int, FloatArray>>()
        for (part in parts.asReversed()) {
            val points = pic.depth(m, part.lines)
            val depth = FloatArray(res * res)
            var deepest = 0f
            val sum = FloatArray(ch)
            for (p in 0 until res * res) {
                if (!has[p]) continue
                val cx = p % res; val cy = p / res
                var d = 0f; var c = 0
                for (y in cy * n / res..max(cy * n / res, (cy + 1) * n / res - 1)) for (x in cx * n / res..max(cx * n / res, (cx + 1) * n / res - 1)) if (pic.at(x, y) && (own0 == null || own0[y * n + x])) { d += points[y * n + x]; c++ }
                depth[p] = if (c == 0) -PictureMask.FAR else d / c
                if (depth[p] <= 0f) continue
                deepest = max(deepest, depth[p])
            }
            // (nothing of the picture in it)
            if (deepest <= 0f) continue
            val out = max(0.75f * max(w, h) / res, part.blend.coerceIn(0f, 1f) * 0.12f * (w + h))
            // a small area keeps a stiff middle
            val inn = min(out, deepest * 0.8f)
            val cover = FloatArray(res * res) { p ->
                if (!has[p]) 0f else (0.5f + 0.5f * depth[p] / (if (depth[p] > 0f) inn else out)).coerceIn(0f, 1f).let { t -> t * t * (3f - 2f * t) }
            }
            softer(part)?.let { g -> for (p in 0 until res * res) if (cover[p] > 0f) for (j in 0 until ch) { val i = p * ch + j; f[i] += (g[i] - f[i]) * cover[p] } }
            for (p in 0 until res * res) if (depth[p] > 0f && has[p]) for (j in 0 until ch) sum[j] += f[p * ch + j]
            val to = sum.indices.maxByOrNull { sum[it] } ?: continue
            main[part.id] = to
            // (channel 0: the body, which never swings)
            own[part.id]?.let { if (to != 0) swings += Triple(to, it, cover) }
            for (p in 0 until res * res) {
                if (!has[p]) continue
                val k = min(left[p], cover[p] * part.amount.coerceIn(0f, 1f))
                left[p] -= k
                add[p * ch + to] += k
            }
        }
        if (main.isEmpty()) return main
        for (p in 0 until res * res) if (has[p]) for (j in 0 until ch) f[p * ch + j] = f[p * ch + j] * left[p] + add[p * ch + j]
        for ((from, to, cover) in swings) for (p in 0 until res * res) { val v = f[p * ch + from] * cover[p]; f[p * ch + from] -= v; f[p * ch + to] += v }
        if (mask != null) fill(m, f, ch, mask)
        return main
    }

    /**
     * The part of the picture inside [area] (closed lines in local units, each adding or cutting): [op] by [amount] (0..1),
     * fading out over a cell and a half at its edge. [c] = the channel picked ([LassoOp.BONE]); [soft] = the automatic shares in the same channels ([LassoOp.SOFT]).
     * [mask] null = everything inside counts. False = there is nothing inside.
     */
    fun lasso(m: WeightMap, f: FloatArray, ch: Int, area: List<Pair<List<Pair<Float, Float>>, Boolean>>, op: LassoOp, c: Int, amount: Float, soft: FloatArray?, mask: PictureMask?): Boolean {
        val res = m.res
        val has = mask?.cells(res)
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val fade = 1.5f * max(cw, chh)
        val within = BooleanArray(res * res) { p -> com.subspace.stickerlab.data.StiffPart.holds(area, m.x0 + (p % res + 0.5f) * cw, m.y0 + (p / res + 0.5f) * chh) }
        val by = FloatArray(res * res)
        var any = false
        for (p in by.indices) {
            if (!within[p] || (has != null && !has[p])) continue
            // how far the area goes on around the cell, as far as it matters
            var d = fade
            for (oy in -2..2) for (ox in -2..2) {
                val x = p % res + ox; val y = p / res + oy
                if (x in 0 until res && y in 0 until res && !within[y * res + x]) d = min(d, hypot(ox * cw, oy * chh) - 0.5f * min(cw, chh))
            }
            by[p] = amount.coerceIn(0f, 1f) * (0.35f + 0.65f * min(1f, d / fade))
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
