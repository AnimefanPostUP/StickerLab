package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A Depth shift that differs from pixel to pixel ([NodePlan.Sliced]). The camera moves whole pictures,
 * so the element is cut by it into slices: each draws the pixels whose depth lies in its part of the
 * range, and is seen at the middle of that part ([NodeCopies]). A value that only differs between the
 * passes of a Repeat node is not one of these: it is the same for every pixel ([NodePlan.depth]).
 */
object DepthSlices {
    /** Values of the drawn effect only (never saved): the slice's pixels are further than [FROM], up to [TO]; nearer ones down to [FILL] are there where they hide nothing. */
    const val FROM = "#from"
    const val TO = "#to"
    const val FILL = "#fill"
    val KEYS = setOf(FROM, TO, FILL)

    /** The most slices of a picture, and of all passes of a Repeat node together. */
    const val MAX = 32
    private const val MAX_ALL = 64
    /** About how many layers a frame may have before elements are cut into fewer slices ([atMost]). */
    const val MOST_IN_FRAME = 96
    /** The fewest slices an element gets then. */
    private const val LEAST = 4

    private val room = ThreadLocal<Int?>()

    /** [block] cuts an element into [n] slices at most (a few always). */
    fun <T> atMost(n: Int, block: () -> T): T {
        val before = room.get()
        room.set(n.coerceAtLeast(LEAST))
        try { return block() } finally { room.set(before) }
    }
    /** The widest range that is cut (the Depth shift's own, -2..2), and slices thinner than this are not worth it. */
    private const val WIDEST = 4f
    private const val THINNEST = 0.01f
    private const val FAR = 1e9f

    /** The effect's result [out] with only the pixels of one slice, by their depth [d]. */
    fun cut(ir: Ir, out: V, d: Int): V {
        fun p(key: String, def: Float) = ir.input(InSrc.Param(key, def))
        // nearer pixels, below their own slice: only solid ones (soft edges would become harder there)
        val fill = ir.mul(ir.gt(d, p(FILL, -FAR)), ir.gt(out.w, ir.c(0.98f)))
        val a = ir.sel(ir.gt(d, p(TO, FAR)), ir.c(0f), ir.mul(out.w, ir.sel(ir.gt(d, p(FROM, -FAR)), ir.c(1f), fill)))
        return V(out.x, out.y, out.z, a)
    }

    /** What makes [m] draw one slice, for keys; empty = nothing does. */
    fun mark(m: VisualMod): String = if (TO !in m.params) "" else "s${m.params[FROM]},${m.params[TO]},${m.params[FILL]}"

    /** Points looked at along a side. */
    private const val POINTS = 20

    /** Stands in for the pictures a depth is read from: all brightnesses, colors and alphas, in no order. */
    private val any: NodeCpu.Tex by lazy {
        fun h(i: Int, k: Int) = NodeMath.hsh(i.toFloat(), k.toFloat(), 3f)
        fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        NodeCpu.Tex(IntArray(POINTS * POINTS) { i ->
            val g = ch(h(i, 1))
            when (i % 8) {
                0 -> -0x1000000
                1 -> -1
                2 -> (0xFF shl 24) or (ch(h(i, 2)) shl 16) or (ch(h(i, 3)) shl 8) or ch(h(i, 4))
                3 -> (ch(h(i, 5)) shl 24) or 0xFFFFFF
                else -> (0xFF shl 24) or (g shl 16) or (g shl 8) or g
            }
        }, POINTS, POINTS, true)
    }

    private val ranges = object : LinkedHashMap<Any, List<ClosedFloatingPointRange<Float>>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, List<ClosedFloatingPointRange<Float>>>?) = size > 128
    }

    /**
     * What the depth can come to in each pass of [m] at loop time [t], without drawing anything: looked at
     * [POINTS]² places of a stand-in picture. Pixels beyond it still show: they are in the first or last slice.
     */
    private fun ranges(m: VisualMod, plan: NodePlan, depth: Int, t: Float): List<ClosedFloatingPointRange<Float>> {
        val g = m.graph ?: NodeDefaults.graph
        val moving = plan.ir.inputs.any { it is InSrc.Motion || (it is InSrc.Builtin && it.b == NodeBuiltin.TIME) }
        val key = listOf(System.identityHashCode(plan), NodeCopies.whole(m.params), m.colors, if (moving) t else 0f, g.nodes.mapNotNull { it.motion })
        synchronized(ranges) { ranges[key] }?.let { return it }
        val ir = plan.ir
        val f = POINTS.toFloat()
        val data = readsData(ir, depth)
        val vals = FloatArray(ir.size); val tup = arrayOfNulls<FloatArray>(ir.size)
        fun pass(iter: Float, iters: Float) = plan.uniformPass(NodeReach.inputs(ir, m, t, iter, iters, f, floatArrayOf(0f, 0f, f, f)), vals, tup)
        pass(0f, 1f)
        val passes = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
        val res = List(passes) { k ->
            if (plan.repeat >= 0) pass(k.toFloat(), passes.toFloat())
            val v = NodeCpu.probe(plan, depth, vals, POINTS, any).filter { it.isFinite() }
            var lo = v.minOrNull() ?: 0f; var hi = v.maxOrNull() ?: 0f
            // (bones and particles are not known here)
            if (data) { lo = minOf(lo, -1f); hi = maxOf(hi, 1f) }
            if (hi - lo > WIDEST) {
                // (more than the camera can make anything of: the usual part of it)
                if (hi > -WIDEST / 2 && lo < WIDEST / 2) { lo = maxOf(lo, -WIDEST / 2); hi = minOf(hi, WIDEST / 2) } else hi = lo + WIDEST
            }
            lo..hi
        }
        synchronized(ranges) { ranges[key] = res }
        return res
    }

    /** Value [v] is made from a data node's (bones, particles). */
    private fun readsData(ir: Ir, v: Int): Boolean {
        val seen = HashSet<Int>()
        val todo = ArrayDeque(listOf(v))
        while (todo.isNotEmpty()) {
            val i = todo.removeLast()
            if (!seen.add(i)) continue
            if (ir.ops[i] == Op.IN && ir.inputs[ir.aux[i]] is InSrc.Data) return true
            for (a in ir.args[i]) todo.add(a)
        }
        return false
    }

    /**
     * Where [lo]..[hi] is cut into at most [n] slices: at multiples of a round step, so the slices stay
     * where they are while an animated depth's range changes a little.
     */
    fun cuts(lo: Float, hi: Float, n: Int): FloatArray {
        val w = hi - lo
        var step = 4f
        fun count(s: Float) = ceil((hi / s).toDouble() - 1e-4).toInt() - floor((lo / s).toDouble() + 1e-4).toInt()
        var big = true
        while (true) {
            val next = if (big) step * 0.75f else step * 2f / 3f
            if (next < THINNEST || count(next) > n) break
            step = next; big = !big
        }
        val first = floor((lo / step).toDouble() + 1e-4).toInt()
        val c = if (w <= 0f) 1 else count(step).coerceAtLeast(1)
        return FloatArray(c + 1) { (first + it) * step }
    }

    /** [el] in slices of effect [m]'s depth, the farthest first; each pass of its Repeat node apart. */
    fun of(el: Element, m: VisualMod, plan: NodePlan, t: Float): List<NodeCopies.Copy>? {
        val sl = plan.sliced ?: return null
        class S(val pass: Int, val shift: Float, val params: Map<String, Float>)
        val r = ranges(m, plan, sl.depth, t)
        val each = minOf(sl.layers, minOf(MAX_ALL, room.get() ?: MAX_ALL) / r.size).coerceAtLeast(1)
        val all = ArrayList<S>()
        r.forEachIndexed { k, range ->
            val lo = range.start; val hi = range.endInclusive
            val pass = if (plan.repeat >= 0) mapOf(NodeCopies.PASS to k.toFloat()) else emptyMap()
            // (the same everywhere after all, or one slice for each pass)
            if (hi - lo < THINNEST || each == 1) { all += S(k, (lo + hi) / 2f, pass); return@forEachIndexed }
            val c = cuts(lo, hi, each)
            for (i in 0 until c.size - 1) all += S(
                k, (c[i] + c[i + 1]) / 2f,
                pass + mapOf(
                    FROM to if (i == 0) -FAR else c[i], TO to if (i == c.size - 2) FAR else c[i + 1],
                    // not filled: still a slice's width, so no lines show between the slices
                    FILL to if (sl.fill || i == 0) -FAR else c[i] - (c[i + 1] - c[i]),
                ),
            )
        }
        // far to near; at the same depth as the Repeat node says
        val order = (if (plan.firstOnTop) all.sortedByDescending { it.pass } else all).sortedByDescending { it.shift }
        // the element itself, where the effect leaves it, is drawn with one of them only
        val with = if (m.blend == ModBlend.BEHIND) order.last() else order.first()
        return order.map { s ->
            val own = s === with
            val one = m.copy(params = m.params + s.params, blend = if (own) m.blend else ModBlend.REPLACE, opacity = if (own) m.opacity else 1f)
            NodeCopies.Copy(el.copy(mods = el.mods.map { if (it === m) one else it }), s.shift, if (own) 1f else m.opacity, among = sl.among)
        }
    }
}
