package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.CutLine
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Whether the lines from ([ax], [ay]) to ([bx], [by]) and from ([cx], [cy]) to ([dx], [dy]) cross. */
internal fun cross(ax: Double, ay: Double, bx: Double, by: Double, cx: Double, cy: Double, dx: Double, dy: Double): Boolean {
    fun side(px: Double, py: Double, qx: Double, qy: Double, x: Double, y: Double) = (qx - px) * (y - py) - (qy - py) * (x - px) > 0.0
    return side(ax, ay, bx, by, cx, cy) != side(ax, ay, bx, by, dx, dy) && side(cx, cy, dx, dy, ax, ay) != side(cx, cy, dx, dy, bx, by)
}

/** The cuts drawn into a picture ([com.subspace.stickerlab.data.BoneSystem.cuts]) over [box] (left, top, right, bottom in local units): no way leads across them. */
class Walls(private val cuts: List<CutLine>, private val box: FloatArray) {
    /** Every piece of the lines: from x, y to x, y. */
    private val pieces: List<DoubleArray> = cuts.flatMap { c -> c.points.zipWithNext { (ax, ay), (bx, by) -> doubleArrayOf(ax.toDouble(), ay.toDouble(), bx.toDouble(), by.toDouble()) } }
    private val linked = HashMap<Int, ByteArray>()

    private fun x(n: Int, i: Double) = box[0] + (box[2] - box[0]) * (i + 0.5) / n
    private fun y(n: Int, i: Double) = box[1] + (box[3] - box[1]) * (i + 0.5) / n

    /** Per point of [n]² over the box: the neighbors (a bit each, as [DX] and [DY] list them) that lie behind a cut. */
    fun shut(n: Int): ByteArray = synchronized(linked) {
        linked.getOrPut(n) {
            val out = ByteArray(n * n)
            for (s in pieces) {
                fun col(v: Double) = floor((v - box[0]) / (box[2] - box[0]) * n - 0.5).toInt()
                fun row(v: Double) = floor((v - box[1]) / (box[3] - box[1]) * n - 0.5).toInt()
                for (py in max(0, row(min(s[1], s[3])) - 1)..min(n - 1, row(max(s[1], s[3])) + 2)) for (px in max(0, col(min(s[0], s[2])) - 1)..min(n - 1, col(max(s[0], s[2])) + 2)) for (k in AHEAD) {
                    val qx = px + DX[k]; val qy = py + DY[k]
                    if (qx !in 0 until n || qy !in 0 until n) continue
                    if (!cross(x(n, px.toDouble()), y(n, py.toDouble()), x(n, qx.toDouble()), y(n, qy.toDouble()), s[0], s[1], s[2], s[3])) continue
                    val p = py * n + px; val q = qy * n + qx
                    out[p] = (out[p].toInt() or (1 shl k)).toByte(); out[q] = (out[q].toInt() or (1 shl BACK[k])).toByte()
                }
            }
            out
        }
    }

    /** Per point of [n]²: it lies on the same side of the cuts as the middle of its cell of a [res]² grid. */
    fun own(n: Int, res: Int): BooleanArray {
        val shut = shut(n)
        val near = BooleanArray(res * res)
        for (p in shut.indices) if (shut[p].toInt() != 0) near[p / n * res / n * res + p % n * res / n] = true
        return BooleanArray(n * n) { p ->
            val cx = p % n * res / n; val cy = p / n * res / n
            !near[cy * res + cx] || pieces.none { cross(x(res, cx.toDouble()), y(res, cy.toDouble()), x(n, (p % n).toDouble()), y(n, (p / n).toDouble()), it[0], it[1], it[2], it[3]) }
        }
    }

    companion object {
        internal val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        internal val DY = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
        private val AHEAD = intArrayOf(0, 2, 4, 5)
        /** The way back of each. */
        private val BACK = intArrayOf(1, 0, 3, 2, 7, 6, 5, 4)

        /** [mask] with [cuts] in it over [box]; a null one = a picture without gaps. Null = neither. */
        fun into(mask: PictureMask?, cuts: List<CutLine>, box: FloatArray): PictureMask? =
            if (cuts.isEmpty()) mask else (mask ?: PictureMask.SOLID).with(Walls(cuts, box))
    }
}

/**
 * The mesh of the Bones effect with the cuts in it: [g]² cells of two triangles each ([Effects.drawMesh]), those a cut
 * goes through split along it, with corners of their own on either side, so the sides come apart. The ends of a cut hold together.
 */
class TornMesh(
    /** Where every corner is in the layer (pixels): first the (g + 1)² of the grid, row by row, then those on the cuts. */
    val from: FloatArray,
    /** Per corner: its place in the element (local pixels), then its weights (every bone, the body last). */
    val at: FloatArray,
    /** Per corner: the place in the element it is seen from (beside it, on its side of the cut); not a number = from anywhere. */
    val look: FloatArray,
    /** Three corners per triangle, in drawing order. */
    val idx: ShortArray,
) {
    /** A corner in cells of the grid: one of the grid's ([grid]), on an edge ([edge], [t] of the way along it) or inside a triangle. */
    private class V(val u: Double, val v: Double, val grid: Int = -1, val edge: Int = -1, val t: Double = 0.0) { var end = false }

    private class Floats(room: Int) {
        private var a = FloatArray(room)
        var size = 0
        fun add(v: Float) { if (size == a.size) a = a.copyOf(size * 2); a[size++] = v }
        fun all(): FloatArray = a.copyOf(size)
    }

    companion object {
        /** So many corners at most (they are counted in 16 bits). */
        private const val MOST = 30_000

        private fun map(m: FloatArray, x: Double, y: Double): Pair<Double, Double> {
            val w = m[6] * x + m[7] * y + m[8]
            return (m[0] * x + m[1] * y + m[2]) / w to (m[3] * x + m[4] * y + m[5]) / w
        }

        /**
         * [cuts] (local units of [s] pixels) in a mesh over [x0], [y0] – [x1], [y1] of the layer; [world] = local pixels → layer,
         * [inv] back; [skin] says who carries what, for [nb] bones and the body. Null = no cut goes through it.
         */
        fun of(cuts: List<CutLine>, s: Float, g: Int, x0: Int, y0: Int, x1: Int, y1: Int, world: FloatArray, inv: FloatArray, skin: Skin, nb: Int): TornMesh? {
            val cw = (x1 - x0) / g.toDouble(); val ch = (y1 - y0) / g.toDouble()
            // (a hair beside the grid's corners, which lines drawn straight could hit)
            fun toGrid(x: Double, y: Double) = map(world, x, y).let { (a, b) -> (a - x0) / cw + 1.37e-4 to (b - y0) / ch + 0.71e-4 }

            // the edges of the grid: upright, level, slanted; e / (g + 1)² = which, the rest its first corner
            val n = g + 1; val nn = n * n
            fun ends(e: Int): Pair<Int, Int> { val a = e % nn; return a to a + when (e / nn) { 0 -> n; 1 -> 1; else -> n + 1 } }
            fun beside(e: Int): IntArray {
                val a = e % nn; val i = a % n; val j = a / n
                return when (e / nn) {
                    0 -> intArrayOf(if (i < g) 2 * (j * g + i) else -1, if (i > 0) 2 * (j * g + i - 1) + 1 else -1)
                    1 -> intArrayOf(if (j < g) 2 * (j * g + i) + 1 else -1, if (j > 0) 2 * ((j - 1) * g + i) else -1)
                    else -> intArrayOf(2 * (j * g + i), 2 * (j * g + i) + 1)
                }
            }
            fun shared(a: V, b: V): Int { val p = beside(a.edge); return beside(b.edge).firstOrNull { it >= 0 && it in p } ?: -1 }
            fun border(e: Int) = beside(e).any { it < 0 }

            // each cut as the straight ways it takes through the triangles, from edge to edge
            val chords = HashMap<Int, ArrayList<Pair<V, V>>>()
            for (cut in cuts) {
                val pts = cut.points.map { (x, y) -> toGrid(x * s.toDouble(), y * s.toDouble()) }
                val line = ArrayList<V>()
                for (k in 1 until pts.size) {
                    val (au, av) = pts[k - 1]; val (bu, bv) = pts[k]
                    val hits = ArrayList<Pair<Double, V>>()
                    fun along(from: Double, to: Double, lo: Int, hi: Int, hit: (Int, Double) -> Unit) {
                        val a = max(lo, floor(min(from, to)).toInt() + 1); val b = min(hi, floor(max(from, to)).toInt())
                        for (i in a..b) hit(i, (i - from) / (to - from))
                    }
                    along(au, bu, 0, g) { i, t -> val v = av + (bv - av) * t; val j = floor(v).toInt(); if (j in 0 until g) hits += t to V(i.toDouble(), v, edge = j * n + i, t = v - j) }
                    along(av, bv, 0, g) { j, t -> val u = au + (bu - au) * t; val i = floor(u).toInt(); if (i in 0 until g) hits += t to V(u, j.toDouble(), edge = nn + j * n + i, t = u - i) }
                    along(au - av, bu - bv, -g, g) { d, t ->
                        val u = au + (bu - au) * t; val v = u - d; val i = floor(u).toInt(); val j = floor(v).toInt()
                        if (i in 0 until g && j in 0 until g) hits += t to V(u, v, edge = 2 * nn + j * n + i, t = u - i)
                    }
                    hits.sortBy { it.first }
                    // (over an edge and straight back: it never went there)
                    for ((_, h) in hits) if (line.lastOrNull()?.edge == h.edge) line.removeAt(line.lastIndex) else line += h
                }
                val round = pts.size > 2 && pts.first() == pts.last()
                if (round) while (line.size > 1 && line.first().edge == line.last().edge) { line.removeAt(line.lastIndex); line.removeAt(0) }
                if (line.size < 2) continue
                val pairs = line.zipWithNext() + if (round) listOf(line.last() to line.first()) else emptyList()
                val held = HashMap<V, Int>()
                for ((a, b) in pairs) {
                    val tri = shared(a, b)
                    if (tri < 0) continue
                    chords.getOrPut(tri) { ArrayList() } += a to b
                    held[a] = (held[a] ?: 0) + 1; held[b] = (held[b] ?: 0) + 1
                }
                // where it ends inside the mesh, both sides are one
                held.forEach { (p, c) -> p.end = c < 2 && !border(p.edge) }
            }
            if (chords.isEmpty()) return null

            // what lies on the edges, in order; a triangle beside one of those is drawn with it
            val onEdge = HashMap<Int, List<V>>()
            chords.values.flatten().flatMap { listOf(it.first, it.second) }.distinct().groupBy { it.edge }.forEach { (e, l) -> onEdge[e] = l.sortedBy { it.t } }
            val touched = HashSet<Int>()
            onEdge.keys.forEach { e -> beside(e).forEach { if (it >= 0) touched += it } }

            /** From ([au], [av]) a cut lies before ([bu], [bv]). */
            fun hidden(au: Double, av: Double, bu: Double, bv: Double): Boolean {
                for (j in max(0, floor(min(av, bv)).toInt())..min(g - 1, floor(max(av, bv)).toInt())) for (i in max(0, floor(min(au, bu)).toInt())..min(g - 1, floor(max(au, bu)).toInt())) for (k in 0..1) {
                    val l = chords[2 * (j * g + i) + k] ?: continue
                    for ((p, q) in l) if (cross(au, av, bu, bv, p.u, p.v, q.u, q.v)) return true
                }
                return false
            }

            // the corners a cut may lie in sight of
            val wide = max(kotlin.math.hypot(world[0], world[3]), kotlin.math.hypot(world[1], world[4])) / world[8]
            val reach = kotlin.math.ceil(skin.step * wide / min(cw, ch)).toInt().coerceIn(1, g) + 1
            val near = BooleanArray(nn)
            for (k in chords.keys) { val i = k / 2 % g; val j = k / 2 / g; for (y in max(0, j - reach)..min(g, j + 1 + reach)) near.fill(true, y * n + max(0, i - reach), y * n + min(g, i + 1 + reach) + 1) }

            val from = Floats(nn * 2 + 1024); val look = Floats(nn * 2 + 1024); val at = Floats(nn * (nb + 3) + 8192)
            val wt = FloatArray(nb + 1)
            /** The corner ([u], [v]), carried as what is seen from ([su], [sv]) there. */
            fun corner(u: Double, v: Double, su: Double, sv: Double, open: Boolean = true, alone: Boolean = false): Int {
                val lx = x0 + u * cw; val ly = y0 + v * ch
                val (px, py) = map(inv, lx, ly)
                if (open) skin.weights(px.toFloat(), py.toFloat(), wt) { x, y -> toGrid(x.toDouble(), y.toDouble()).let { (a, b) -> !hidden(su, sv, a, b) } }
                else skin.weights(px.toFloat(), py.toFloat(), wt)
                from.add(lx.toFloat()); from.add(ly.toFloat())
                val (qx, qy) = map(inv, x0 + su * cw, y0 + sv * ch)
                look.add(if (alone) Float.NaN else qx.toFloat()); look.add(qy.toFloat())
                at.add(px.toFloat()); at.add(py.toFloat()); for (w in wt) at.add(w)
                return from.size / 2 - 1
            }
            for (j in 0..g) for (i in 0..g) corner(i.toDouble(), j.toDouble(), i.toDouble(), j.toDouble(), open = near[j * n + i])

            val idx = ArrayList<Short>(g * g * 6 + 1024)
            fun tri(a: Int, b: Int, c: Int) { idx += a.toShort(); idx += b.toShort(); idx += c.toShort() }
            fun gridAt(a: Int) = V((a % n).toDouble(), (a / n).toDouble(), grid = a)
            // a corner on a cut, per side of it (which way along its edge the piece goes on)
            val sides = HashMap<Pair<V, Int>, Int>()
            fun place(p: V, before: V, after: V, mu: Double, mv: Double): Int {
                if (p.grid >= 0) return p.grid
                if (p.end) return sides.getOrPut(p to 0) { corner(p.u, p.v, p.u, p.v, open = false, alone = true) }
                fun along(o: V): Double? = when {
                    p.edge < 0 -> null
                    o.edge == p.edge -> o.t
                    o.grid >= 0 -> ends(p.edge).let { (a, b) -> if (o.grid == a) 0.0 else if (o.grid == b) 1.0 else null }
                    else -> null
                }
                val next = listOf(before, after).firstOrNull { along(it) != null }
                    ?: return corner(p.u, p.v, p.u + (mu - p.u) * NUDGE, p.v + (mv - p.v) * NUDGE)
                return sides.getOrPut(p to if (along(next)!! > p.t) 1 else -1) { corner(p.u, p.v, p.u + (next.u - p.u) * NUDGE, p.v + (next.v - p.v) * NUDGE) }
            }
            for (k in 0 until 2 * g * g) {
                val c = k / 2; val a = c / g * n + c % g; val d = a + n + 1; val o = if (k % 2 == 0) d - 1 else a + 1
                if (k !in touched) { if (k % 2 == 0) tri(a, o, d) else tri(a, d, o); continue }
                var pieces: List<List<V>> = listOf(ArrayList<V>().apply {
                    val round = if (k % 2 == 0) intArrayOf(a, o, d) else intArrayOf(a, d, o)
                    for (i in 0..2) {
                        val p = round[i]; val q = round[(i + 1) % 3]; val lo = min(p, q)
                        add(gridAt(p))
                        val e = lo + when (max(p, q) - lo) { n -> 0; 1 -> nn; else -> 2 * nn }
                        onEdge[e]?.let { addAll(if (p == lo) it else it.asReversed()) }
                    }
                })
                chords[k]?.forEach { (p, q) -> pieces = pieces.flatMap { split(it, p, q) } }
                for (piece in pieces) {
                    val mu = piece.sumOf { it.u } / piece.size; val mv = piece.sumOf { it.v } / piece.size
                    val at3 = piece.indices.map { i -> place(piece[i], piece[(i + piece.size - 1) % piece.size], piece[(i + 1) % piece.size], mu, mv) }
                    // (a fan from the corner that sees no flat triangle first: pieces are round, some corners lie on a straight edge)
                    fan(piece).forEach { (x, y, z) -> tri(at3[x], at3[y], at3[z]) }
                }
                if (from.size / 2 > MOST) return null
            }
            return TornMesh(from.all(), at.all(), look.all(), idx.toShortArray())
        }

        /** How far from a corner toward its piece it is looked from. */
        private const val NUDGE = 0.02

        private fun area(a: V, b: V, c: V) = (b.u - a.u) * (c.v - a.v) - (b.v - a.v) * (c.u - a.u)

        /** The round piece [l] on either side of the line through [p] and [q]. */
        private fun split(l: List<V>, p: V, q: V): List<List<V>> {
            val d = l.map { if (it === p || it === q) 0.0 else area(p, q, it).let { a -> if (kotlin.math.abs(a) < 1e-12) 0.0 else a } }
            if (d.none { it > 0 } || d.none { it < 0 }) return listOf(l)
            val one = ArrayList<V>(); val two = ArrayList<V>()
            for (i in l.indices) {
                val j = (i + 1) % l.size
                if (d[i] >= 0) one += l[i]
                if (d[i] <= 0) two += l[i]
                if (d[i] * d[j] < 0) { val t = d[i] / (d[i] - d[j]); V(l[i].u + (l[j].u - l[i].u) * t, l[i].v + (l[j].v - l[i].v) * t).let { one += it; two += it } }
            }
            return listOf(one, two)
        }

        /** Triangles of the round piece [l]: ears cut off one by one, the roundest first (its corners on straight edges get triangles too). */
        private fun fan(l: List<V>): List<Triple<Int, Int, Int>> {
            val left = l.indices.toMutableList(); val out = ArrayList<Triple<Int, Int, Int>>()
            while (left.size > 3) {
                val i = left.indices.maxByOrNull { i ->
                    val a = left[(i + left.size - 1) % left.size]; val b = left[i]; val c = left[(i + 1) % left.size]
                    val ear = kotlin.math.abs(area(l[a], l[b], l[c]))
                    // what is left must not become flat
                    val rest = left.filterIndexed { k, _ -> k != i }
                    if (ear < 1e-12 || (1 until rest.size - 1).sumOf { k -> kotlin.math.abs(area(l[rest[0]], l[rest[k]], l[rest[k + 1]])) } < 1e-12) -1.0 else ear
                } ?: break
                out += Triple(left[(i + left.size - 1) % left.size], left[i], left[(i + 1) % left.size])
                left.removeAt(i)
            }
            if (left.size == 3) out += Triple(left[0], left[1], left[2])
            return out
        }
    }
}
