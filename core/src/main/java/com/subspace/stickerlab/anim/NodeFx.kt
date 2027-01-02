package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.Effect
import java.lang.ref.WeakReference

/**
 * The Node effect ([com.subspace.stickerlab.data.EffectType.NODE_FX], docs/node-effects.md): its graph
 * compiled once ([NodePlans]), its per-frame values computed once ([NodePlan.uniformPass]), then
 * the plan dispatched to the GPU as a whole ([NodeGpu]) or run on the CPU ([NodeCpu]).
 */
fun Effects.drawNodeFx(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    if (NodeViews.current.get()?.draw(this, m, ctx, c) == true) return Effects.Out.DRAWN
    if (NodeRanges.current.get()?.draw(this, m, ctx) == true) return Effects.Out.DRAWN
    val g = m.graph ?: NodeDefaults.graph
    val plan = NodePlans.of(g, m)
    val env = NodeEnv(this, m, ctx)
    env.sliced = plan.sliced?.out?.takeIf { DepthSlices.TO in m.params }
    val n = plan.ir.size
    val vals = FloatArray(n)
    plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(n))
    // a Repeat node: the graph drawn once per pass, each over the ones before
    val passes = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
    if (passes == 1 && plan.repeat < 0) {
        env.copies = env.wantedGrabs(plan)
        if (!NodeGpu.run(this, plan, env, vals, c)) NodeCpu.run(this, plan, env, vals, c)
        return Effects.Out.DRAWN
    }
    env.iters = passes.toFloat()
    // (drawn apart from the others, at its own depth: [NodeCopies])
    val only = m.params[NodeCopies.PASS]?.toInt()
    val patterns = if (only == null) repeatedPatterns(plan, env) else null
    if (patterns != null) {
        env.bare = true
        // (an effect put onto the element by a mode of its own: the element is there already)
        if (m.blend == ModBlend.REPLACE || m.blend == ModBlend.OVER) ctx.layer.draw(c, 0f, 0f, null)
    }
    for (k in 0 until passes) {
        val i = if (plan.firstOnTop) passes - 1 - k else k
        if (only != null && i != only) continue
        env.iter = i.toFloat()
        plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(n))
        val put = if ((k == 0 && patterns == null) || only != null) null else passBlend(plan.mix, patterns?.get(0)?.blend, m.blend)
        if (put != null) c.saveLayer(null, android.graphics.Paint().apply { blendMode = put })
        if (!NodeGpu.run(this, plan, env, vals, c)) NodeCpu.run(this, plan, env, vals, c)
        if (put != null) c.restore()
    }
    return Effects.Out.DRAWN
}

/** How a Repeat node's pass goes onto the ones before ([NodePlan.mix]; [own]: the pattern's blend mode, [out]: the effect's); null = over them. */
private fun passBlend(mix: Int, own: ModBlend?, out: ModBlend): android.graphics.BlendMode? = when (mix) {
    0 -> listOfNotNull(own, out).firstOrNull { it != ModBlend.REPLACE && it != ModBlend.OVER && it != ModBlend.BEHIND && it != ModBlend.MASK }?.let { Effects.blendModeOf(it) }
    2 -> android.graphics.BlendMode.PLUS
    3 -> android.graphics.BlendMode.SCREEN
    4 -> android.graphics.BlendMode.LIGHTEN
    5 -> android.graphics.BlendMode.MULTIPLY
    else -> null
}

/**
 * The patterns a repeated Effects node puts on the element's image, when that is all [plan]
 * draws: then every copy is only them, and the image is there once below. A whole copy (image and
 * pattern) fills the frame, and would hide the ones before whatever the pattern's blend mode and
 * opacity. Null = the copies are drawn whole (also for patterns behind the image: it is on top of each).
 */
private fun repeatedPatterns(plan: NodePlan, env: NodeEnv): List<Effect>? {
    if (plan.mix == 1) return null
    val st = plan.stages.singleOrNull() as? NodeStage.Stack ?: return null
    if (plan.ir.images[st.src] != ImgSrc.Layer) return null
    if (plan.outImg < 0 && plan.code(plan.out).images.any { plan.ir.images[it] == ImgSrc.Layer }) return null
    return env.stack(st.node, st.upTo).takeIf { l -> l.isNotEmpty() && l.all(::fills) && l[0].blend != ModBlend.BEHIND }
}

/** Effect [m] covers the frame, whatever it is on. */
private fun fills(m: Effect): Boolean = when (m.type) {
    com.subspace.stickerlab.data.EffectType.BACKGROUND -> m.i("area") == 0
    com.subspace.stickerlab.data.EffectType.PATTERN -> m.i("area") == 2
    else -> !m.clip && ScreenDefault.fillsFrame(m.type)
}

/**
 * The Depth shift of [el]'s Node effects (and its parents', as depth is) at loop time [t]: the Output node's
 * "Depth shift", added to the element's depth for the camera's field of view. Read without drawing: only
 * what does not depend on a pixel or on other pictures counts (time, settings, motions).
 */
fun nodeDepthShift(doc: com.subspace.stickerlab.data.AnimDoc, el: com.subspace.stickerlab.data.Element, t: Float, frame: Float): Float {
    var sum = 0f
    var cur: com.subspace.stickerlab.data.Element? = el
    var guard = 0
    while (cur != null && guard++ < 64) {
        for (m in cur.mods) if (m.on && m.type == com.subspace.stickerlab.data.EffectType.NODE_FX) sum += runCatching { depthsOf(m, t, frame, all = false)?.get(0) }.getOrNull() ?: 0f
        cur = doc.element(cur.parentId)
    }
    return sum
}

/**
 * The copies a Repeat node draws at depths of their own: when the Output's Depth shift differs
 * between its passes, [FrameRenderer] draws the element once per pass, each with only that pass
 * ([PASS]) and seen by the camera at that pass's depth. When it differs from pixel to pixel, once per
 * slice of it ([DepthSlices]; with a Repeat node: per slice of each pass). They stay together at the element's place in
 * the drawing order, the nearer ones over the farther ones (slices can go in among the other elements: [Copy.among]).
 */
object NodeCopies {
    /** A value of the drawn effect only (never saved): the one pass to draw. */
    const val PASS = "#pass"

    /** One copy: the element with only this pass, and what its depth adds to [nodeDepthShift]. */
    class Copy(
        val el: com.subspace.stickerlab.data.Element, val shift: Float,
        /** How strongly it is put into the frame, and with which mode (null = the element's). */
        val alpha: Float = 1f, val blend: com.subspace.stickerlab.data.ElementBlend? = null,
        /** It is put among the other elements by its depth instead of staying at the element's place. */
        val among: Boolean = false,
    )

    /** [m] is limited to one copy or slice: the effect the element is drawn several times for. */
    fun marked(m: Effect) = PASS in m.params || DepthSlices.TO in m.params

    /** The pass [mods] are limited to, for keys of what is drawn; null = none is. */
    fun pass(mods: List<Effect>): Int? = mods.firstNotNullOfOrNull { it.params[PASS]?.toInt() }

    /** What makes [mods] draw one copy only, for keys of what is drawn; empty = nothing does. */
    fun mark(mods: List<Effect>): String {
        val m = mods.firstOrNull { PASS in it.params || DepthSlices.TO in it.params } ?: return ""
        return "|n${m.params[PASS]?.toInt() ?: ""}" + DepthSlices.mark(m)
    }

    /** [params] without what limits an effect to one copy. */
    fun whole(params: Map<String, Float>): Map<String, Float> = params - PASS - DepthSlices.KEYS

    /** [el]'s copies in the order they are drawn (the first is below the others: the farthest); null = drawn as one. */
    fun of(el: com.subspace.stickerlab.data.Element, t: Float, frame: Float): List<Copy>? {
        for (m in el.mods) {
            if (!m.on || m.opacity <= 0f) continue
            if (m.type != com.subspace.stickerlab.data.EffectType.NODE_FX) { layers(el, m, t)?.let { return it }; continue }
            val plan = NodePlans.of(m.graph ?: NodeDefaults.graph, m)
            if (plan.sliced != null) { runCatching { DepthSlices.of(el, m, plan, t) }.getOrNull()?.let { return it }; continue }
            if (plan.repeat < 0 || plan.depth < 0) continue
            val d = runCatching { depthsOf(m, t, frame, all = true) }.getOrNull() ?: continue
            if (d.size < 2 || d.all { it == d[0] }) continue
            // far to near, as elements at those depths cover each other; the same depth: as the Repeat node says
            val order = (if (plan.firstOnTop) d.indices.reversed() else d.indices.toList()).sortedByDescending { d[it] }
            // the element itself, where the effect leaves it, is drawn with one of them only
            val with = if (m.blend == com.subspace.stickerlab.data.ModBlend.BEHIND) order.last() else order.first()
            return order.map { k ->
                val one = m.copy(params = m.params + (PASS to k.toFloat()), blend = if (k == with) m.blend else com.subspace.stickerlab.data.ModBlend.REPLACE)
                Copy(el.copy(mods = el.mods.map { if (it === m) one else it }), d[k] - d[0])
            }
        }
        return null
    }

    /** [el] and the copies effect [m] draws of it at depths of their own ([CopyDepth]), as [of]. */
    private fun layers(el: com.subspace.stickerlab.data.Element, m: Effect, t: Float): List<Copy>? {
        val d = CopyDepth.of(m, t) ?: return null
        if (ScreenDefault.on(m, el) || (el.kind == com.subspace.stickerlab.data.ElementKind.PARTICLES && m.space == com.subspace.stickerlab.data.EffectSpace.PER_PARTICLE)) return null
        // copies added, multiplied… onto the element: onto all that is below them
        val blend = com.subspace.stickerlab.data.ElementBlend.entries.firstOrNull { it.name == m.blend.name }
        fun one(k: Int): Copy {
            val at = m.params + (PASS to k.toFloat())
            val mod = if (k == 0) m.copy(params = at) else m.copy(params = at, blend = com.subspace.stickerlab.data.ModBlend.REPLACE, opacity = 1f)
            return Copy(el.copy(mods = el.mods.map { if (it === m) mod else it }), if (k == 0) 0f else d[k - 1], if (k == 0) 1f else m.opacity, if (k == 0) null else blend)
        }
        // far to near; at the same depth the later copies are the farther ones, all behind the element
        // (a zoom's smaller levels lie on the bigger ones, whatever their depth)
        if (m.type == com.subspace.stickerlab.data.EffectType.INFINITE_ZOOM) return (1..d.size).map { one(it) } + one(0)
        return (d.size downTo 0).map { one(it) }.sortedByDescending { it.shift }
    }
}

/** The Depth shift of Node effect [m] in each pass of its Repeat node ([all]; else only the first); null = it has none. */
private fun depthsOf(m: Effect, t: Float, frame: Float, all: Boolean): FloatArray? {
    val g = m.graph ?: NodeDefaults.graph
    val plan = NodePlans.of(g, m)
    if (plan.depth < 0) return null
    val ir = plan.ir
    val f = frame.coerceAtLeast(1f)
    fun inputs(iter: Float, iters: Float) = FloatArray(ir.inputs.size) { i ->
        when (val s = ir.inputs[i]) {
            is InSrc.Param -> m.params[s.key] ?: s.def
            is InSrc.ColorCh -> { val col = m.colors[s.key] ?: s.def; when (s.ch) { 0 -> ((col shr 16) and 0xFF) / 255f; 1 -> ((col shr 8) and 0xFF) / 255f; 2 -> (col and 0xFF) / 255f; else -> (col ushr 24) / 255f } }
            is InSrc.Motion -> motionMatrix(g.node(s.node)?.motion, t, f, f, f, f)[s.i]
            is InSrc.ImgSize -> 0f
            is InSrc.Data -> 0f
            is InSrc.Builtin -> when (s.b) { NodeBuiltin.TIME -> t; NodeBuiltin.UNIT -> f; NodeBuiltin.ITER -> iter; NodeBuiltin.ITERS -> iters; NodeBuiltin.FW, NodeBuiltin.FH, NodeBuiltin.BW, NodeBuiltin.BH -> f; else -> 0f }
        }
    }
    val vals = FloatArray(ir.size)
    plan.uniformPass(inputs(0f, 1f), vals, arrayOfNulls(ir.size))
    val passes = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
    return FloatArray(if (all) passes else 1) { k ->
        if (passes > 1) plan.uniformPass(inputs(k.toFloat(), passes.toFloat()), vals, arrayOfNulls(ir.size))
        vals[plan.depth].takeIf { it.isFinite() } ?: 0f
    }
}

/**
 * Motions node motions [mo] at loop time [t] as a matrix (a, b, tx, c, d, ty; the moves in units
 * of [unit]), on a box [bw] × [bh] in a frame of [frame] px: as an element's motions run.
 */
fun motionMatrix(mo: com.subspace.stickerlab.data.MotionSettings?, t: Float, frame: Float, bw: Float, bh: Float, unit: Float): FloatArray {
    if (mo == null) return floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f)
    val mx = android.graphics.Matrix()
    val s = frame.coerceAtLeast(1f)
    Motion.compute(mo, t, s, bw / 2f, bh / 2f, LocalPivots(s), mx, flat = true)
    val v = FloatArray(9); mx.getValues(v)
    return floatArrayOf(v[0], v[1], v[2] / unit, v[3], v[4], v[5] / unit)
}

/** What a Node effect reads in a frame: the element's place and size, time, the effect's values, other pictures. */
class NodeEnv(val fx: Effects, val m: Effect, val ctx: EffectContext) {
    companion object {
        /** The most passes a Repeat node draws. */
        const val MAX_PASSES = 64
    }
    val unit = ctx.unit.coerceAtLeast(1f)
    val ctr: PointF = fx.anchorOr(ctx, m, ctx.center)
    val bounds: RectF = if (ctx.bounds.width() > 1f && ctx.bounds.height() > 1f) ctx.bounds else RectF(0f, 0f, fx.w.toFloat(), fx.h.toFloat())
    /** Layer images clamp at their edge (a layer filling the frame, see [EdgeClamp]). */
    val edge = EdgeClamp.on
    private val pics = HashMap<String, Bitmap?>()

    init {
        // the image of a Trail node is drawn: where it is ([TrailStack])
        TrailStack.placing.get()?.let { p ->
            val f = ctx.frame
            if (TrailStack.drawing(m) && f.width() > 0f) (ctx.w / f.width()).let { k -> p.places[p.name] = TrailStack.Place((ctr.x - f.left) * k, (ctr.y - f.top) * k, unit * k) }
        }
    }

    /** The Repeat node's pass now and how many there are ([drawNodeFx]). */
    var iter = 0f
    var iters = 1f
    /** The Effects node runs on nothing instead of the element's image ([repeatedPatterns]). */
    var bare = false
    /** The result to draw instead of the plan's: only one slice of it ([NodePlan.Sliced]). */
    var sliced: V? = null

    /** The images made so far, kept from pass to pass (what does not differ per pass is drawn once: [NodePlan.perPass]). */
    internal var cpuTex: Array<NodeCpu.Tex?>? = null
    internal var gpuTex: Array<Layer?>? = null
    /** [GpuFx.drawn] when [gpuTex] was recorded. */
    internal var gpuTexAt = 0

    /** The effects of Effects node [node] that are on (none: its image passes as it is). */
    fun stack(node: String, upTo: String? = null): List<Effect> = all(node, upTo).filter { it.on && it.opacity > 0f }

    /** Its effects up to [upTo] (null: all), those off too. */
    private fun all(node: String, upTo: String?): List<Effect> = (m.graph ?: NodeDefaults.graph).node(node)?.mods.orEmpty()
        .let { l -> if (upTo == null) l else l.take(l.indexOfFirst { it.id == upTo } + 1) }

    /** The effects stage [st] runs, with their driven values set ([vals]: the plan's values this frame). */
    fun stack(st: NodeStage.Stack, vals: FloatArray): List<Effect> =
        // a drive can switch an effect on or bring one at opacity 0 in: those left out go after the drives
        if (st.ov.isEmpty()) stack(st.node, st.upTo)
        else EffectDrives.apply(m, st.node, all(st.node, st.upTo), st.ov, vals).filter { it.opacity > 0f }

    /**
     * Where Effects node stage [st]'s result goes (layer pixels): zoomed around the anchor, then
     * moved by its offset (1 = the element's width / height). Null: it stays as it is.
     */
    fun placed(st: NodeStage.Stack, vals: FloatArray): android.graphics.Matrix? {
        val z = if (st.zoom < 0) 1f else vals[st.zoom].coerceIn(0.05f, 10f)
        val x = if (st.ox < 0) 0f else vals[st.ox]; val y = if (st.oy < 0) 0f else vals[st.oy]
        if (z == 1f && x == 0f && y == 0f) return null
        return android.graphics.Matrix().apply {
            setScale(z, z, ctr.x, ctr.y)
            postTranslate(x * bounds.width(), y * bounds.height())
        }
    }

    /** The context Effects node stage [st]'s effects run in: [ctx], at its Time offset (parts of the loop, later for more). */
    fun at(st: NodeStage.Stack, vals: FloatArray): EffectContext {
        val o = if (st.time < 0) 0f else vals[st.time]
        return if (o == 0f || !o.isFinite()) ctx else ctx.withTime(shifted(ctx.t, o))
    }

    private val motions = HashMap<String, FloatArray>()

    /**
     * Motions node [node]'s motion this frame as a matrix in element units (origin = the
     * effect's anchor): its motions run as an element's do, on the element's box.
     */
    fun motion(node: String): FloatArray = motions.getOrPut(node) {
        motionMatrix((m.graph ?: NodeDefaults.graph).node(node)?.motion, ctx.t, maxOf(ctx.frame.width(), ctx.frame.height()), bounds.width(), bounds.height(), unit)
    }

    fun picture(id: String): Bitmap? = pics.getOrPut(id) {
        if (id.isEmpty()) null
        else if (id.startsWith(NodeData.SHAPE_PIC)) NodeData.shapePicture(id.removePrefix(NodeData.SHAPE_PIC).toInt())
        else if (id.startsWith(NodeData.TRAIL_PIC)) TrailTextures.bitmap(id.removePrefix(NodeData.TRAIL_PIC).toInt())
        else if (id.startsWith(NodeData.MOVE_PIC)) NodeData.warp(this, id.removePrefix(NodeData.MOVE_PIC))?.move
        else if (id.startsWith(NodeData.STRAIN_PIC)) NodeData.warp(this, id.removePrefix(NodeData.STRAIN_PIC))?.strain
        else if (id.startsWith(NodeData.BONE_PIC)) NodeData.boneWeights(this, id.removePrefix(NodeData.BONE_PIC))
        else NodePictures.current.get()?.invoke(id)
    }

    /** The Grab write nodes (id → image of the plan) whose pictures are to be copied out of this run ([copied]). */
    var copies: Map<String, Int> = emptyMap()

    /** The grab writes of [plan] that something in the frame reads and has no copy of yet. */
    fun wantedGrabs(plan: NodePlan): Map<String, Int> {
        if (plan.grabs.isEmpty()) return emptyMap()
        val l = GrabPass.current.get() ?: return emptyMap()
        return plan.grabs.filterKeys { l.wants(ctx, m, it) }
    }

    /** Hands over [layer] (this effect's size), what Grab write [node] stores, as it was drawn for the element. */
    fun copied(node: String, layer: Layer) { GrabPass.current.get()?.copied(ctx, m, node, layer) }

    /** Draws what Grab read image [g] reads into [c] (layer pixels); nothing when there is no such grab write. */
    fun drawGrab(c: Canvas, g: ImgSrc.Grab) {
        val l = GrabPass.current.get() ?: return
        l.grab(g.name, ctx.seed, g.place > 0)?.draw(c, ctx, bounds, g.place, l.onScreen, l.readerView(ctx.seed))
    }

    /** Draws what Buffer read image [name] gives into [c] (layer pixels); nothing when nothing was written. */
    fun drawBuffer(c: Canvas, name: String) {
        // (a Trail node's own: by the element and effect it is on)
        val of = if (name.startsWith(Buffers.TRAIL)) Buffers.trail(ctx.element?.id.orEmpty(), m.id, name.removePrefix(Buffers.TRAIL)) else name
        val b = Buffers.reading.get()?.get(of) ?: return
        c.drawBitmap(b, null, ctx.frame, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** What the data nodes worked out this frame ([NodeData]). */
    val cache = HashMap<String, Any?>()

    fun inputs(ir: Ir): FloatArray = FloatArray(ir.inputs.size) { i ->
        when (val s = ir.inputs[i]) {
            is InSrc.Param -> m.params[s.key] ?: s.def
            is InSrc.ColorCh -> {
                val col = m.colors[s.key] ?: s.def
                when (s.ch) { 0 -> ((col shr 16) and 0xFF) / 255f; 1 -> ((col shr 8) and 0xFF) / 255f; 2 -> (col and 0xFF) / 255f; else -> (col ushr 24) / 255f }
            }
            is InSrc.Motion -> motion(s.node)[s.i]
            is InSrc.Data -> NodeData.value(this, s.node, s.i)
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
                NodeBuiltin.ITER -> iter
                NodeBuiltin.ITERS -> iters
            }
        }
    }
}

/**
 * Other elements' pictures for Picture nodes, by element id, while a frame is rendered on this
 * thread ([around], set by [FrameRenderer]); none outside a frame (the node reads transparent).
 */
object NodePictures {
    val current = ThreadLocal<((String) -> Bitmap?)?>()

    fun <T> around(lookup: (String) -> Bitmap?, block: () -> T): T {
        val before = current.get()
        current.set(lookup)
        try { return block() } finally { current.set(before) }
    }
}

/** Compiled graphs, by structure and settings (node places do not count), most recent kept. */
object NodePlans {
    /** Enough for every node of a big graph: each node's picture in the editor is a plan of its own. */
    private const val MAX_PLANS = 128

    /** A Repeat node's passes share the images that are the same in all of them ([NodePlan.perPass]). Debug switch for A/B runs. */
    @Volatile var reusePasses = true

    /** Nodes are built simpler while a value is 0 ([NodeDef.zero]). Debug switch for A/B runs. */
    @Volatile var trimZeros = true

    private val cache = object : LinkedHashMap<Key, NodePlan>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, NodePlan>?) = size > MAX_PLANS
    }

    /** What a plan depends on: the graph's structure [shape] (its hash worked out once) and its settings' values. */
    private class Key(val shape: NodeGraph, val shapeHash: Int, val props: List<Int>, val views: List<String> = emptyList()) {
        private val hash = (shapeHash * 31 + props.hashCode()) * 31 + views.hashCode()
        override fun hashCode() = hash
        override fun equals(other: Any?) = other is Key && hash == other.hash && shapeHash == other.shapeHash && props == other.props && views == other.views && shape == other.shape
    }

    /**
     * What [of] needs of a graph, kept with it ([NodeGraph.planMemo]): its [shape], its settings and
     * the plan it had last (weak: the graphs of the undo history do not hold on to plans).
     */
    private class Memo(g: NodeGraph) {
        // an Effects node's effects are read per frame ([NodeEnv.stack]): not part of the plan
        // (and the editor's view of it: groups, wire lanes and looks)
        val shape = g.copy(
            nodes = g.nodes.map { it.copy(x = 0f, y = 0f, collapsed = false, mods = emptyList(), group = null, ports = false, ints = it.ints.filterKeys { k -> k.startsWith(NodeGraph.SINGLE) || k.startsWith(NodeGraph.VEC3) || k.startsWith(NodeGraph.VEC4) }, motion = null) },
            links = g.links.map { if (it.lane == null && !it.outBottom && !it.inTop) it else it.copy(lane = null, outBottom = false, inTop = false) },
            exposed = emptyList(), groups = emptyList(), lineStyle = 0, plainWires = false,
        )
        val hash = shape.hashCode()
        val settings: List<Pair<String, Prop>> = g.nodes.flatMap { n -> NodeLib.of(n)?.props.orEmpty().map { p -> NodeGraph.key(n.id, p.key) to p } }
        /** Values a node is built simpler for while they are 0 ([NodeDef.zero]): key and default. */
        val zeros: List<Pair<String, Float>> = g.nodes.flatMap { n -> NodeLib.of(n)?.let { d -> d.zero.map { k -> NodeGraph.key(n.id, k) to (d.input(k)?.def?.get(0) ?: 0f) } }.orEmpty() }
        fun props(m: Effect): List<Int> = settings.map { (k, p) -> value(p, m.params[k]) } + zeros.map { (k, d) -> if (trimZeros && (m.params[k] ?: d) == 0f) 1 else 0 }
        @Volatile var last: Pair<List<Int>, WeakReference<NodePlan>>? = null
        /** The settings map [of] was asked with last (compared by object), [trimZeros] then, and its plan. */
        @Volatile var same: Triple<Map<String, Float>, Boolean, WeakReference<NodePlan>>? = null
    }

    private fun memo(g: NodeGraph): Memo = g.planMemo as? Memo ?: Memo(g).also { g.planMemo = it }

    /** Setting [def]'s value for the stored one [v] (null: none, its default). */
    private fun value(def: Prop?, v: Float?): Int {
        val i = Math.round(v ?: def?.def?.toFloat() ?: 0f)
        return if (def == null) i else if (def.options.isNotEmpty()) i.coerceIn(0, def.options.size - 1) else i.coerceIn(def.min, def.max)
    }

    /** A node setting of [m]: its value, else the setting's default. */
    fun prop(m: Effect, node: String, key: String): Int {
        val def = (m.graph ?: NodeDefaults.graph).node(node)?.let { NodeLib.of(it) }
        // whether a value is 0 now ([NodeDef.zero])
        if (key.startsWith(ZERO)) {
            val k = key.removePrefix(ZERO)
            return if (trimZeros && (m.params[NodeGraph.key(node, k)] ?: def?.input(k)?.def?.get(0)) == 0f) 1 else 0
        }
        return value(def?.prop(key), m.params[NodeGraph.key(node, key)])
    }

    /** Before an input's key: asks [prop] whether its own value is 0. */
    const val ZERO = "0?"

    fun of(g: NodeGraph, m: Effect): NodePlan {
        val memo = memo(g)
        // the very same settings map (nothing of it animated): the plan it had
        memo.same?.let { (p, trim, plan) -> if (p === m.params && trim == trimZeros) plan.get()?.let { return it } }
        val props = memo.props(m)
        // the same graph with the same settings (every frame of a playing scene): no lookup
        memo.last?.let { (p, plan) -> if (p == props) plan.get()?.let { memo.same = Triple(m.params, trimZeros, plan); return it } }
        val key = Key(memo.shape, memo.hash, props)
        val plan = find(key, g, m)
        memo.last = props to WeakReference(plan)
        memo.same = Triple(m.params, trimZeros, WeakReference(plan))
        return plan
    }

    /** The plan of [g] that gives the results of nodes [views] too ([NodePlan.views]). */
    fun ofViews(g: NodeGraph, m: Effect, views: List<String>): NodePlan {
        val memo = memo(g)
        return find(Key(memo.shape, memo.hash, memo.props(m), views), g, m)
    }

    private fun find(key: Key, g: NodeGraph, m: Effect): NodePlan = synchronized(cache) { cache[key] } ?: run {
        val mm = if (m.graph == null) m.copy(graph = g) else m
        val made = NodeCompiler.compile(g, key.views) { node, k -> prop(mm, node, k) }
        // another thread may have made it meanwhile: one plan for all
        synchronized(cache) { cache.getOrPut(key) { made } }
    }

    /**
     * Whether Node effect [m] draws the same at every moment of the loop: nothing in its graph reads
     * the time, a motion, data nodes (bones, particles), other elements' pictures, depth or grab writes, and
     * the effects of its Effects nodes are still ([stillFx]). Unsure = false.
     */
    fun still(m: Effect, stillFx: (Effect) -> Boolean): Boolean {
        val g = m.graph ?: NodeDefaults.graph
        val plan = runCatching { of(g, m) }.getOrNull() ?: return false
        if (plan.grabs.isNotEmpty()) return false
        if (plan.ir.inputs.any { it is InSrc.Motion || it is InSrc.Data || (it is InSrc.Builtin && it.b == NodeBuiltin.TIME) }) return false
        if (plan.ir.images.any { it is ImgSrc.Picture || it is ImgSrc.Grab || it is ImgSrc.Buffer || (it is ImgSrc.Depth && it.of != ImgSrc.Depth.ROUND) }) return false
        return plan.stages.all { st ->
            // (a driven speed: the effect moves although its own speed is 0)
            st !is NodeStage.Stack || (st.ov.none { it.key == "speed" || it.key == EffectDrives.ON.key } && g.node(st.node)?.mods.orEmpty().all { !it.on || stillFx(it) })
        }
    }
}
