package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod

/**
 * The Node effect ([com.subspace.stickerlab.data.ModType.NODE_FX], docs/node-effects.md): its graph
 * compiled once ([NodePlans]), its per-frame values computed once ([NodePlan.uniformPass]), then
 * the plan dispatched to the GPU as a whole ([NodeGpu]) or run on the CPU ([NodeCpu]).
 */
internal fun Effects.drawNodeFx(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val g = m.graph ?: NodeDefaults.graph
    val plan = NodePlans.of(g, m)
    val env = NodeEnv(this, m, ctx)
    val n = plan.ir.size
    val vals = FloatArray(n)
    plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(n))
    if (!NodeGpu.run(this, plan, env, vals, c)) NodeCpu.run(this, plan, env, vals, c)
    return Effects.Out.DRAWN
}

/** What a Node effect reads in a frame: the element's place and size, time, the effect's values, other pictures. */
internal class NodeEnv(val fx: Effects, val m: VisualMod, val ctx: ModContext) {
    val unit = ctx.unit.coerceAtLeast(1f)
    val ctr: PointF = fx.anchorOr(ctx, m, ctx.center)
    val bounds: RectF = if (ctx.bounds.width() > 1f && ctx.bounds.height() > 1f) ctx.bounds else RectF(0f, 0f, fx.w.toFloat(), fx.h.toFloat())
    /** Layer images clamp at their edge (a layer filling the frame, see [EdgeClamp]). */
    val edge = EdgeClamp.on
    private val pics = HashMap<String, Bitmap?>()

    /** The effects of Effect stack node [node] that are on (none: its image passes as it is). */
    fun stack(node: String): List<VisualMod> = (m.graph ?: NodeDefaults.graph).node(node)?.mods.orEmpty().filter { it.on && it.opacity > 0f }

    private val motions = HashMap<String, FloatArray>()

    /**
     * Motion stack node [node]'s motion this frame as a matrix in element units (origin = the
     * effect's anchor): its motions run as an element's do, on the element's box.
     */
    fun motion(node: String): FloatArray = motions.getOrPut(node) {
        val mo = (m.graph ?: NodeDefaults.graph).node(node)?.motion ?: return@getOrPut floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f)
        val mx = android.graphics.Matrix()
        val s = maxOf(ctx.frame.width(), ctx.frame.height()).coerceAtLeast(1f)
        Motion.compute(mo, ctx.t, s, bounds.width() / 2f, bounds.height() / 2f, LocalPivots(s), mx)
        val v = FloatArray(9); mx.getValues(v)
        floatArrayOf(v[0], v[1], v[2] / unit, v[3], v[4], v[5] / unit)
    }

    fun picture(id: String): Bitmap? = pics.getOrPut(id) { if (id.isEmpty()) null else NodePictures.current.get()?.invoke(id) }

    fun inputs(ir: Ir): FloatArray = FloatArray(ir.inputs.size) { i ->
        when (val s = ir.inputs[i]) {
            is InSrc.Param -> m.params[s.key] ?: s.def
            is InSrc.ColorCh -> {
                val col = m.colors[s.key] ?: s.def
                when (s.ch) { 0 -> ((col shr 16) and 0xFF) / 255f; 1 -> ((col shr 8) and 0xFF) / 255f; 2 -> (col and 0xFF) / 255f; else -> (col ushr 24) / 255f }
            }
            is InSrc.Motion -> motion(s.node)[s.i]
            is InSrc.ImgSize -> (ir.images[s.img] as? ImgSrc.Picture)?.let { picture(it.element) }?.let { if (s.comp == 0) it.width.toFloat() else it.height.toFloat() } ?: 0f
            is InSrc.Builtin -> when (s.b) {
                NodeBuiltin.TIME -> ctx.t
                NodeBuiltin.UNIT -> unit
                NodeBuiltin.CX -> ctr.x
                NodeBuiltin.CY -> ctr.y
                NodeBuiltin.BL -> bounds.left
                NodeBuiltin.BT -> bounds.top
                NodeBuiltin.BW -> bounds.width().coerceAtLeast(1f)
                NodeBuiltin.BH -> bounds.height().coerceAtLeast(1f)
                NodeBuiltin.FL -> ctx.frame.left
                NodeBuiltin.FT -> ctx.frame.top
                NodeBuiltin.FW -> ctx.frame.width().coerceAtLeast(1f)
                NodeBuiltin.FH -> ctx.frame.height().coerceAtLeast(1f)
                NodeBuiltin.SEED -> GpuPorts.seedF(ctx.seed * 31 + 17)
            }
        }
    }
}

/**
 * Other elements' pictures for Picture nodes, by element id, while a frame is rendered on this
 * thread ([around], set by [FrameRenderer]); none outside a frame (the node reads transparent).
 */
object NodePictures {
    internal val current = ThreadLocal<((String) -> Bitmap?)?>()

    fun <T> around(lookup: (String) -> Bitmap?, block: () -> T): T {
        val before = current.get()
        current.set(lookup)
        try { return block() } finally { current.set(before) }
    }
}

/** Compiled graphs, by structure and settings (node places do not count), most recent kept. */
internal object NodePlans {
    private val cache = object : LinkedHashMap<Any, NodePlan>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, NodePlan>?) = size > 24
    }

    /** A node setting of [m]: its value, else the setting's default. */
    fun prop(m: VisualMod, node: String, key: String): Int {
        val def = (m.graph ?: NodeDefaults.graph).node(node)?.let { NodeLib.of(it) }?.prop(key)
        return Math.round(m.params[NodeGraph.key(node, key)] ?: def?.def?.toFloat() ?: 0f).let { v -> if (def != null && def.options.isNotEmpty()) v.coerceIn(0, def.options.size - 1) else if (def != null) v.coerceIn(def.min, def.max) else v }
    }

    fun of(g: NodeGraph, m: VisualMod): NodePlan {
        // an Effect stack node's effects are read per frame ([NodeEnv.stack]): not part of the plan
        // (and the editor's view of it: groups, wire lanes and looks)
        val shape = g.copy(
            nodes = g.nodes.map { it.copy(x = 0f, y = 0f, collapsed = false, mods = emptyList(), group = null, ports = false, ints = emptyMap(), motion = null) },
            links = g.links.map { if (it.lane == null && !it.outBottom && !it.inTop) it else it.copy(lane = null, outBottom = false, inTop = false) },
            exposed = emptyList(), groups = emptyList(), lineStyle = 0, plainWires = false,
        )
        val props = g.nodes.flatMap { n -> NodeLib.of(n)?.props.orEmpty().map { p -> prop(m, n.id, p.key) } }
        val key = shape to props
        synchronized(cache) { cache[key] }?.let { return it }
        val mm = if (m.graph == null) m.copy(graph = g) else m
        val plan = NodeCompiler.compile(g) { node, k -> prop(mm, node, k) }
        synchronized(cache) { cache[key] = plan }
        return plan
    }
}
