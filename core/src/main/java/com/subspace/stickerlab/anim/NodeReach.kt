package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.max

/**
 * How far a Node effect moves the element's picture (px), for the room kept around it
 * ([EffectReach]): content off the frame that the graph brings into it must be there to be read.
 *
 * A graph does not draw: each pixel reads the element at some place ([Op.SAMPLE]). Where that
 * place is an affine function of the pixel (x' = a·x + b·y + tx, y' = c·x + d·y + ty: offsets,
 * Mapping, rotations, scales, Transform matrix, Index × offset…), the element's box is mapped back
 * through it, and how far that lands outside the box is the reach. That is done for every pass of
 * a Repeat node and, when something moves with time, at [TIMES] times over the loop; the most is
 * kept. Reads through images made by stages add up (a blur adds its spread, an Effect stack its
 * effects' reach). Reads that are not affine (noise warps, polar, twirl…) count as 0, as before.
 * The frame is a stand-in: [s] px, the box centred, [half] px each side (the reach is relative).
 */
object NodeReach {
    /** Times over the loop a moving graph is looked at. */
    private const val TIMES = 8

    private val cache = object : LinkedHashMap<Any, Float>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Float>?) = size > 32
    }

    fun of(m: VisualMod, s: Float, half: Float): Float {
        val g = m.graph ?: NodeDefaults.graph
        val plan = NodePlans.of(g, m)
        // (all passes, also when only one is drawn)
        val key = listOf(System.identityHashCode(plan), NodeCopies.whole(m.params), m.colors, s, half, g.nodes.mapNotNull { it.motion }, g.nodes.map { it.mods })
        synchronized(cache) { cache[key] }?.let { return it }
        val r = runCatching { compute(plan, m, s, half) }.getOrDefault(0f).coerceIn(0f, 2f * s)
        synchronized(cache) { cache[key] = r }
        return r
    }

    /** The reach over every pass and time (see the class). */
    fun compute(plan: NodePlan, m: VisualMod, s: Float, half: Float): Float {
        val ir = plan.ir
        val vals = FloatArray(ir.size)
        val tup = arrayOfNulls<FloatArray>(ir.size)
        val box = floatArrayOf(s / 2 - half, s / 2 - half, s / 2 + half, s / 2 + half)
        fun pass(t: Float, iter: Float, iters: Float) = plan.uniformPass(inputs(ir, m, t, iter, iters, s, box), vals, tup)
        val moving = ir.inputs.any { it is InSrc.Motion || it is InSrc.Data || (it is InSrc.Builtin && it.b == NodeBuiltin.TIME) }
        var best = 0f
        for (k in 0 until if (moving) TIMES else 1) {
            val t = k / TIMES.toFloat()
            pass(t, 0f, 1f)
            val n = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
            for (i in 0 until n) {
                if (plan.repeat >= 0) pass(t, i.toFloat(), n.toFloat())
                best = max(best, Pass(plan, vals, box, m, s, half).result())
            }
        }
        return best
    }

    /** One pass's values: the reach of the result. */
    private class Pass(val plan: NodePlan, val vals: FloatArray, val box: FloatArray, val m: VisualMod, val s: Float, val half: Float) {
        val ir = plan.ir
        private val aff = HashMap<Int, FloatArray?>()
        private val imgs = HashMap<Int, Float>()

        fun result(): Float = if (plan.outImg >= 0) image(plan.outImg) else field(plan.out)

        /** The reach of field [v]: the most of its reads of layer-like images. */
        fun field(v: V): Float {
            var r = 0f
            val seen = HashSet<Int>()
            val stack = ArrayDeque<Int>()
            for (c in 0 until 4) stack.add(v[c])
            while (stack.isNotEmpty()) {
                val i = stack.removeLast()
                if (!seen.add(i) || !ir.vary[i]) continue
                if (ir.ops[i] == Op.SAMPLE) {
                    val img = ir.aux[i]
                    if (ir.images[img].layerLike) r = max(r, image(img) + read(ir.args[i][0], ir.args[i][1], ir.aux2[i] shr 1))
                }
                for (a in ir.args[i]) stack.add(a)
            }
            return r
        }

        /** The reach the image [img] already has (the layer: none; a stage's result: its own). */
        fun image(img: Int): Float = imgs.getOrPut(img) {
            val src = ir.images[img] as? ImgSrc.Stage ?: return@getOrPut 0f
            imgs[img] = 0f // a stage cannot read itself; guards a cycle
            when (val st = plan.stages.getOrNull(src.n)) {
                is NodeStage.Field -> field(st.v)
                is NodeStage.Blur -> image(st.src) + 2f * max(vals[st.rx], vals[st.ry])
                is NodeStage.Shader -> image(st.srcs[0])
                is NodeStage.Stack -> {
                    val r = image(st.src) + EffectReach.of(
                        EffectDrives.apply(m, st.node, (m.graph ?: NodeDefaults.graph).node(st.node)?.mods.orEmpty(), st.ov, vals).filter { it.opacity > 0f }, s, half,
                    )
                    // the node's Zoom and Offset move what reaches out (and the box itself)
                    val z = if (st.zoom < 0) 1f else vals[st.zoom].coerceIn(0.05f, 10f)
                    val w = box[2] - box[0]
                    val off = if (st.ox < 0) 0f else max(kotlin.math.abs(vals[st.ox]), kotlin.math.abs(vals[st.oy])) * w
                    max(0f, r * z + (z - 1f) * w / 2f) + off
                }
                null -> 0f
            }
        }

        /**
         * How far a read at (x', y') = ([xi], [yi]) brings the box's content: its region mapped
         * back, how far that is outside the box. Not affine, or not clipped ([ext] ≠ 0): 0.
         */
        fun read(xi: Int, yi: Int, ext: Int): Float {
            if (ext != 0) return 0f
            val fx = affine(xi) ?: return 0f
            val fy = affine(yi) ?: return 0f
            val a = fx[0]; val b = fx[1]; val c = fy[0]; val d = fy[1]
            val det = a * d - b * c
            if (abs(det) < 1e-6f) return 0f
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var btm = -Float.MAX_VALUE
            for (qx in floatArrayOf(box[0], box[2])) for (qy in floatArrayOf(box[1], box[3])) {
                val ux = qx - fx[2]; val uy = qy - fy[2]
                val px = (d * ux - b * uy) / det; val py = (-c * ux + a * uy) / det
                l = minOf(l, px); t = minOf(t, py); r = max(r, px); btm = max(btm, py)
            }
            return maxOf(0f, box[0] - l, box[1] - t, r - box[2], btm - box[3])
        }

        /** Value [i] as (a, b, c): a·x + b·y + c with this pass's numbers; null = not affine. */
        fun affine(i: Int): FloatArray? {
            if (!ir.vary[i]) return floatArrayOf(0f, 0f, vals[i])
            if (aff.containsKey(i)) return aff[i]
            aff[i] = null
            val g = ir.args[i]
            val r: FloatArray? = when (ir.ops[i]) {
                Op.X -> floatArrayOf(1f, 0f, 0f)
                Op.Y -> floatArrayOf(0f, 1f, 0f)
                Op.ADD -> both(g[0], g[1]) { p, q -> p + q }
                Op.SUB -> both(g[0], g[1]) { p, q -> p - q }
                Op.NEG -> affine(g[0])?.let { f -> FloatArray(3) { -f[it] } }
                Op.MUL -> when {
                    !ir.vary[g[0]] -> affine(g[1])?.let { f -> FloatArray(3) { f[it] * vals[g[0]] } }
                    !ir.vary[g[1]] -> affine(g[0])?.let { f -> FloatArray(3) { f[it] * vals[g[1]] } }
                    else -> null
                }
                Op.DIV -> if (!ir.vary[g[1]] && vals[g[1]] != 0f) affine(g[0])?.let { f -> FloatArray(3) { f[it] / vals[g[1]] } } else null
                Op.SEL -> if (!ir.vary[g[0]]) affine(if (vals[g[0]] > 0.5f) g[1] else g[2]) else null
                else -> null
            }
            aff[i] = r
            return r
        }

        private inline fun both(p: Int, q: Int, f: (Float, Float) -> Float): FloatArray? {
            val a = affine(p) ?: return null
            val b = affine(q) ?: return null
            return FloatArray(3) { f(a[it], b[it]) }
        }
    }

    /** The per-frame inputs on the stand-in frame ([NodeEnv.inputs] with made-up geometry). */
    internal fun inputs(ir: Ir, m: VisualMod, t: Float, iter: Float, iters: Float, s: Float, box: FloatArray): FloatArray {
        val g = m.graph ?: NodeDefaults.graph
        val bw = box[2] - box[0]; val bh = box[3] - box[1]
        val motions = HashMap<String, FloatArray>()
        return FloatArray(ir.inputs.size) { i ->
            when (val src = ir.inputs[i]) {
                is InSrc.Param -> m.params[src.key] ?: src.def
                is InSrc.ColorCh -> {
                    val col = m.colors[src.key] ?: src.def
                    when (src.ch) { 0 -> ((col shr 16) and 0xFF) / 255f; 1 -> ((col shr 8) and 0xFF) / 255f; 2 -> (col and 0xFF) / 255f; else -> (col ushr 24) / 255f }
                }
                is InSrc.Motion -> motions.getOrPut(src.node) { motionMatrix(g.node(src.node)?.motion, t, s, bw, bh, s) }[src.i]
                is InSrc.ImgSize -> 0f
                is InSrc.Data -> 0f
                is InSrc.Builtin -> when (src.b) {
                    NodeBuiltin.TIME -> t
                    NodeBuiltin.UNIT -> s
                    NodeBuiltin.CX -> s / 2
                    NodeBuiltin.CY -> s / 2
                    NodeBuiltin.BL -> box[0]
                    NodeBuiltin.BT -> box[1]
                    NodeBuiltin.BW -> bw.coerceAtLeast(1f)
                    NodeBuiltin.BH -> bh.coerceAtLeast(1f)
                    NodeBuiltin.FL, NodeBuiltin.FT -> 0f
                    NodeBuiltin.FW, NodeBuiltin.FH -> s
                    NodeBuiltin.SEED -> 0.5f
                    NodeBuiltin.ITER -> iter
                    NodeBuiltin.ITERS -> iters
                }
            }
        }
    }
}
