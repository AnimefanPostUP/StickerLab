package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod

/**
 * The values nodes really give, sampled: the lowest and highest over the element (or the whole
 * picture) and the whole loop. The Normalize nodes ([TYPE], [VTYPE]) get theirs from it: after a
 * change the editor calls [normalized] and stores what it found as their Sampled min / max, plain
 * values of the effect. So drawing knows nothing of the sampling, and the preview, the GPU and an
 * export all read the same numbers.
 */
object NodeRanges {
    const val TYPE = "normalize"
    const val VTYPE = "normalize_vector"
    /** Their settings: sample after every change, where, how (as it is / around 0), outliers left out in %, one range for all axes. */
    const val AUTO = "auto"; const val WHERE = "where"; const val AROUND = "around"; const val TRIM = "trim"; const val SAME = "same"
    const val LO = "lo"; const val HI = "hi"

    /** The picture sampled (px) and at how many moments of the loop. */
    const val SIZE = 96
    const val TIMES = 8

    /** What to sample: node [node]'s first output (or the one named [output]), or what goes into its [input]. */
    data class Want(val node: String, val input: String? = null, val everywhere: Boolean = false, val trim: Int = 0, val output: String? = null) {
        val view get() = if (output != null) "=$node>$output" else if (input == null) "=$node" else "=$node<$input"
    }

    /** Lowest and highest x, y, z ([lo], [hi]); a number has the same in all. */
    class Range(val lo: FloatArray, val hi: FloatArray)

    /** The sampling going on on this thread: [draw] stands in for drawing the effect ([drawNodeFx]). */
    internal class Sampler(private val mod: String, private val wants: List<Want>) {
        private val inside = wants.map { Acc(it.trim) }
        private val all = wants.map { Acc(it.trim) }

        fun draw(fx: Effects, m: VisualMod, ctx: ModContext): Boolean {
            if (m.id != mod || fx !is ModRenderer) return false
            val g = (m.graph ?: NodeDefaults.graph).copy(view = null)
            val plan = NodePlans.ofViews(g, m.copy(graph = g), wants.map { it.view }.distinct())
            val env = NodeEnv(fx, m, ctx)
            val vals = FloatArray(plan.ir.size)
            plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(plan.ir.size))
            val passes = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
            env.iters = passes.toFloat()
            val shape = fx.readPixels(ctx.layer)
            // the camera's picture: all of the frame, without the room drawn around it
            val frame = ctx.frame.takeIf { ctx.element?.id == AnimDoc.CAMERA_ID }
            val w = ctx.w
            val at = wants.indices.filter { wants[it].view in plan.views }
            if (at.isEmpty()) return true
            for (k in 0 until passes) {
                if (plan.repeat >= 0) { env.iter = k.toFloat(); plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(plan.ir.size)) }
                NodeCpu.scan(fx, plan, env, vals, at.map { plan.views.getValue(wants[it].view).first }) { j, o, start, n ->
                    val a = all[at[j]]; val s = inside[at[j]]
                    for (i in 0 until n) {
                        if (frame != null) {
                            val p = start + i
                            if (!frame.contains(p % w + 0.5f, p / w + 0.5f)) continue
                            s.add(o[0][i], o[1][i], o[2][i])
                        }
                        a.add(o[0][i], o[1][i], o[2][i])
                        if (frame == null && shape[start + i] ushr 24 > 127) s.add(o[0][i], o[1][i], o[2][i])
                    }
                }
            }
            return true
        }

        /** What was found: over the element (nothing of it seen: over the whole picture). */
        fun result(): Map<Want, Range> = wants.indices.mapNotNull { i ->
            (if (wants[i].everywhere) all[i] else inside[i].takeIf { it.any } ?: all[i]).range()?.let { wants[i] to it }
        }.toMap()
    }

    /** Lowest / highest of what is added; with [trim] %, without that share of the lowest and of the highest. */
    private class Acc(private val trim: Int) {
        private val lo = FloatArray(3) { Float.POSITIVE_INFINITY }
        private val hi = FloatArray(3) { Float.NEGATIVE_INFINITY }
        private var kept = FloatArray(if (trim > 0) 3 * 4096 else 0)
        private var n = 0
        var any = false; private set

        fun add(x: Float, y: Float, z: Float) {
            if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
            any = true
            if (x < lo[0]) lo[0] = x; if (x > hi[0]) hi[0] = x
            if (y < lo[1]) lo[1] = y; if (y > hi[1]) hi[1] = y
            if (z < lo[2]) lo[2] = z; if (z > hi[2]) hi[2] = z
            if (trim > 0) {
                if (n + 3 > kept.size) kept = kept.copyOf(kept.size * 2)
                kept[n] = x; kept[n + 1] = y; kept[n + 2] = z; n += 3
            }
        }

        fun range(): Range? {
            if (!any) return null
            if (trim > 0) for (k in 0 until 3) {
                val a = FloatArray(n / 3) { kept[it * 3 + k] }.also { it.sort() }
                val cut = (a.size * trim / 100f).toInt().coerceAtMost((a.size - 1) / 2)
                lo[k] = a[cut]; hi[k] = a[a.size - 1 - cut]
            }
            return Range(lo, hi)
        }
    }

    internal val current = ThreadLocal<Sampler?>()

    /** Renders Node effect [modId] of [elId] small, [TIMES] moments of the loop, and gives what [wants] were in it. */
    fun sample(src: StickerSource, doc: AnimDoc, elId: String, modId: String, wants: List<Want>, alive: () -> Unit = {}): Map<Want, Range> {
        if (wants.isEmpty()) return emptyMap()
        val d = NodeThumbs.doc(doc, elId, modId, wants[0].node) ?: return emptyMap()
        val s = Sampler(modId, wants)
        // (a renderer of its own: a kept layer would not run the effect)
        val r = FrameRenderer(SIZE, allowGpu = false)
        val before = current.get()
        current.set(s)
        try { for (i in 0 until TIMES) { alive(); r.render(src, d, i, TIMES) } } finally { current.set(before) }
        return s.result()
    }

    /** The Normalize nodes of [m] that are to be sampled. */
    fun auto(m: VisualMod): List<GNode> = if (!m.on || m.type != ModType.NODE_FX) emptyList() else m.graph?.nodes.orEmpty().filter {
        (it.type == TYPE || it.type == VTYPE) && !it.muted && NodePlans.prop(m, it.id, AUTO) == 1
    }

    /**
     * The Sampled min / max of [modId]'s Normalize nodes as they should be now: only those that
     * differ from what the effect has, by value key. One that feeds another is settled first.
     */
    fun normalized(src: StickerSource, doc: AnimDoc, elId: String, modId: String, alive: () -> Unit = {}): Map<String, Float> {
        val m0 = doc.element(elId)?.mods?.firstOrNull { it.id == modId } ?: return emptyMap()
        val nodes = auto(m0)
        val wants = nodes.associateWith { n ->
            Want(n.id, if (n.type == TYPE) "value" else "vector", NodePlans.prop(m0, n.id, WHERE) == 1, NodePlans.prop(m0, n.id, TRIM))
        }
        val found = LinkedHashMap<String, Float>()
        // each round settles at least the next one along the wires
        for (round in 0 until nodes.size.coerceAtMost(6)) {
            val now = doc.updateElement(elId) { e -> e.copy(mods = e.mods.map { if (it.id == modId) it.copy(params = it.params + found) else it }) }
            val res = sample(src, now, elId, modId, wants.values.toList(), alive)
            var changed = false
            for ((n, w) in wants) {
                val r = res[w] ?: continue
                for ((k, v) in values(m0, n, r)) {
                    val old = found[k] ?: m0.params[k] ?: if (k.substringAfter('.').startsWith(LO)) 0f else 1f
                    if (kotlin.math.abs(old - v) > 1e-3f * maxOf(kotlin.math.abs(old), kotlin.math.abs(v), 1e-3f)) { found[k] = v; changed = true }
                }
            }
            if (!changed) break
        }
        return found.filter { (k, v) -> m0.params[k] != v }
    }

    private fun values(m: VisualMod, n: GNode, r: Range): Map<String, Float> {
        val around = NodePlans.prop(m, n.id, AROUND) == 1
        fun ends(lo: Float, hi: Float) = if (around) maxOf(kotlin.math.abs(lo), kotlin.math.abs(hi)).let { -it to it } else lo to hi
        val lo = NodeGraph.key(n.id, LO); val hi = NodeGraph.key(n.id, HI)
        if (n.type == TYPE) return ends(r.lo[0], r.hi[0]).let { mapOf(lo to it.first, hi to it.second) }
        val same = NodePlans.prop(m, n.id, SAME) == 1
        return buildMap {
            for ((i, a) in listOf("x", "y", "z").withIndex()) {
                val (l, h) = if (same) ends(r.lo.min(), r.hi.max()) else ends(r.lo[i], r.hi[i])
                put("$lo.$a", l); put("$hi.$a", h)
            }
        }
    }

    /** The ranges of every output of node [node], as text by output ([textOf]); those without values (motions) are left out. */
    fun outputs(src: StickerSource, doc: AnimDoc, elId: String, modId: String, node: String, alive: () -> Unit = {}): Map<String, String> {
        val m = doc.element(elId)?.mods?.firstOrNull { it.id == modId } ?: return emptyMap()
        val outs = (m.graph ?: NodeDefaults.graph).node(node)?.let { NodeLib.of(it) }?.outs.orEmpty()
            // (the picture after each effect of a stack: no numbers one works with, and each would run the stack again)
            .filter { !(it.type == ST.IMAGE && NodeLib.isItemOut(it.key)) }.associateBy { it.key }
        val wants = outs.keys.map { Want(node, output = it) }
        val found = sample(src, doc, elId, modId, wants, alive).ifEmpty {
            // an element with no picture of its own (a camera, an Empty, a bundle, no image yet): over the whole frame instead
            sample(src, doc.updateElement(elId) { e -> com.subspace.stickerlab.data.Element(id = e.id, kind = com.subspace.stickerlab.data.ElementKind.BACKGROUND, mods = listOf(m)) }, elId, modId, wants, alive)
        }
        val g = m.graph ?: NodeDefaults.graph
        return found.entries.associate { (w, r) -> w.output!! to textOf(r, outs.getValue(w.output).type.let { if (it == ST.ANY) NodeCompiler.outType(g, node, w.output) else it }) }
    }

    /** [r] in full: of a vector or a color each part's own ("x 0 … 1  y 0.5  z 0"; those with the same together: "xy 0 … 1  z 0"), alone when all are the same. */
    fun textOf(r: Range, type: ST): String {
        val parts = List(3) { text(Range(floatArrayOf(r.lo[it]), floatArrayOf(r.hi[it]))) }
        if (type == ST.FLOAT || parts.distinct().size == 1) return parts[0]
        val names = if (type == ST.VECTOR) "xyz" else "rgb"
        return parts.distinct().joinToString("  ") { p -> names.filterIndexed { i, _ -> parts[i] == p } + " " + p }
    }

    /** [r] as the node editor shows it: "0.2 … 1.5", one value when it never changes. */
    fun text(r: Range): String {
        fun f(v: Float): String = kotlin.math.abs(v).let { a -> if (a >= 100f) "%.0f" else if (a >= 10f) "%.1f" else "%.2f" }
            .format(java.util.Locale.ROOT, v).let { if ('.' in it) it.trimEnd('0').trimEnd('.') else it }.let { if (it == "-0") "0" else it }
        val a = f(r.lo.min()); val b = f(r.hi.max())
        return if (a == b) a else "$a … $b"
    }
}
