package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectMask
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Masks
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props

/**
 * Nodes that take something else of the scene by reference: **Source** ([SOURCE]) the picture of whatever a Mask can be from
 * (a layer, another effect, a shape, a grab write…), **Setting value** ([SETTING]) the value of any other setting. Both are
 * picked as the Mask's source is, and can be an Input of their effect ([NodeGraph.exposed], under [input]).
 */
object SourceNodes {
    /** Saved in projects: never rename. */
    const val SOURCE = "source"
    const val SETTING = "setting_value"
    val TYPES = setOf(SOURCE, SETTING)

    /** The setting of [SOURCE]: where from, as the Mask's ([Masks.SOURCE]). */
    const val FROM = "from"
    private val KEYS = listOf("shape", "trail", "place", Masks.HIDE)
    private const val PIC = "pic"

    /** The key a reference has among a graph's Inputs. */
    fun input(node: String) = NodeGraph.key(node, "@ref")
    fun ofInput(key: String): String? = if (key.endsWith(".@ref")) key.removeSuffix(".@ref") else null

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                SOURCE, "Source", NodeCat.INPUT,
                "The picture of something else, picked as a Mask's source is: this element so far or without effects, what another effect draws, a layer, all below or above, a grab write, a buffer, or a particle shape or trail texture. " +
                    "Shape: its alpha. Brightness: how bright it is. Show it as an Input and it is picked beside the effect's other settings.",
                listOf(Sock(PIC, "Picture", ST.IMAGE, implicit = Implicit.ELEMENT, hidden = true), fIn("size", "Size", 0.9f, 0.05f, 2f), fIn("turn", "Turn", 0f, -180f, 180f)),
                listOf(iOut("image", "Image"), cOut("color", "Color"), fOut("shape", "Shape"), fOut("bright", "Brightness")),
                listOf(Prop(FROM, "From", Masks.FROM_SELF, Masks.spec.param(Masks.SOURCE)!!.options), count("shape", "Shape", 6, 0, 9999), count("trail", "Trail", 0, 0, 9999),
                    Prop("place", "Place", 0, Grabs.PLACES), toggle(Masks.HIDE, "Hide what it is from", false)),
                shown = { p -> if (drawn(p(FROM))) setOf("size", "turn") else emptySet() },
            ) {
                val own = drawn(prop(FROM))
                val col by lazy {
                    if (own) {
                        val trail = prop(FROM) == Masks.FROM_TRAIL
                        val im = ir.image(ImgSrc.Picture(if (trail) NodeData.TRAIL_PIC + prop("trail") else NodeData.SHAPE_PIC + prop("shape")))
                        val o = obj(); val (x, y) = rot(o.x, o.y, ir.neg(deg(f("turn"))))
                        val w = ir.max(f("size"), c(0.01f)); val h = if (trail) ir.mul(w, c(0.25f)) else w
                        val (ix, iy) = uvToImg(im, ir.add(ir.div(x, w), c(0.5f)), ir.add(ir.div(y, h), c(0.5f)))
                        sample(im, ix, iy)
                    } else if (linked(PIC)) here(img(PIC)) else V.all(c(0f))
                }
                outImg("image") { if (!own && linked(PIC)) img(PIC) else bake(col) }
                out("color") { col }
                outF("shape") { ir.clamp01(col.w) }
                outF("bright") { ir.mul(ir.lum(col), ir.clamp01(col.w)) }
            },
            NodeDef(
                SETTING, "Setting value", NodeCat.INPUT,
                "The value another setting has now: of another effect, a shape, an element's place, size or motion, or a pinned one. Curves on it count. Value: the number as it is. 0 – 1: where it is between its slider's ends.",
                emptyList(), listOf(fOut("value", "Value"), fOut("part", "0 – 1")),
            ) {
                if (node.ref.isEmpty()) error("Pick a setting")
                outF("value") { ir.input(InSrc.Data(node.id, 0)) }
                outF("part") { ir.input(InSrc.Data(node.id, 1)) }
            },
        )
    }

    /** From a picture that is always there: a particle shape or trail texture. */
    private fun drawn(from: Int) = from == Masks.FROM_SHAPE || from == Masks.FROM_TRAIL

    /** The source of Source node [n] of effect [m] as a Mask effect with that source: what picks it ([Masks]). */
    fun asMask(m: Effect, n: GNode): Effect {
        fun v(k: String) = NodePlans.prop(m, n.id, k).toFloat()
        val from = NodePlans.prop(m, n.id, FROM)
        return Effect(
            id = m.id, type = EffectType.MASK, params = KEYS.associateWith { v(it) } + (Masks.SOURCE to from.toFloat()) + (Masks.CUTS to 0f),
            text = if (from == Masks.FROM_PICKED) "" else n.ref, cutElement = if (from == Masks.FROM_PICKED) n.ref.ifEmpty { null } else null,
        )
    }

    /** [m] with Source node [id] from what [mask] ([asMask], changed) is from. */
    fun withMask(m: Effect, id: String, mask: Effect): Effect {
        val g = m.graph ?: return m
        val ref = if (mask.i(Masks.SOURCE) == Masks.FROM_PICKED) mask.cutElement.orEmpty() else mask.text
        return m.copy(
            params = m.params + KEYS.associate { NodeGraph.key(id, it) to mask.p(it) } + (NodeGraph.key(id, FROM) to mask.p(Masks.SOURCE)),
            graph = if (g.node(id)?.ref == ref) g else g.copy(nodes = g.nodes.map { if (it.id == id) it.copy(ref = ref) else it }),
        )
    }

    /** The Source nodes of [m] that do something. */
    fun sources(m: Effect): List<GNode> = if (m.type != EffectType.NODE_FX) emptyList() else m.graph?.nodes.orEmpty().filter { it.type == SOURCE && !it.muted }

    /** What Source node [n] of [m] reads as a grab; "" = nothing of that kind. */
    fun reads(m: Effect, n: GNode): String = Masks.ref(asMask(m, n))

    /** What a Setting value node gives: the value and where it is in its range. */
    internal fun value(env: NodeEnv, n: GNode) = floatArrayOf(env.m.params[NodeGraph.key(n.id, "value")] ?: 0f, env.m.params[NodeGraph.key(n.id, "part")] ?: 0f)

    // ---- as it is drawn ---------------------------------------------------------------------------

    /** The grab write that keeps the element without effects; never saved. */
    private const val ALONE = "\u0002bare"

    private fun refs(m: Effect) = m.type == EffectType.NODE_FX && m.graph?.nodes.orEmpty().any { it.type in TYPES && !it.muted }

    fun used(e: Element) = e.mods.any { it.on && refs(it) }

    private val memo = object : LinkedHashMap<Int, Pair<AnimDoc, AnimDoc>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Pair<AnimDoc, AnimDoc>>?) = size > 6
    }

    /** [doc] with all that nodes refer to put into their graphs, ready to be drawn (the same document for the same one). */
    fun resolve(doc: AnimDoc): AnimDoc {
        if (doc.elements.none(::used) && !used(doc.camera) && !WarpFx.used(doc)) return doc
        val id = System.identityHashCode(doc)
        synchronized(memo) { memo[id] }?.let { (of, made) -> if (of === doc) return made }
        val warped = doc.copy(elements = doc.elements.map(WarpFx::posed))
        val out = warped.copy(elements = warped.elements.map { of(it, warped) }, camera = of(warped.camera, warped))
        val hide = HashSet<String>()
        for (e in doc.elements + doc.camera) for (m in e.mods) if (m.on && m.opacity > 0f) for (n in sources(m)) {
            val k = asMask(m, n)
            if (k.p(Masks.HIDE) >= 0.5f && Masks.byEffect(k.i(Masks.SOURCE))) path(k, e, m)?.let { hide += it }
        }
        val made = if (hide.isEmpty()) out else {
            fun shown(e: Element) = e.copy(mods = e.mods.map { if (Props.mod(e.id, it.id) in hide) it.copy(on = false) else it })
            out.copy(elements = out.elements.map(::shown), camera = shown(out.camera))
        }
        synchronized(memo) { memo[id] = doc to made }
        return made
    }

    /** The effect [mask] stands for, seen from effect [m] on [e]. */
    private fun path(mask: Effect, e: Element, m: Effect): String? {
        val k = e.mods.indexOfFirst { it.id == m.id }
        return when (mask.i(Masks.SOURCE)) {
            Masks.FROM_EFFECT -> mask.text.ifEmpty { null }
            Masks.FROM_EFFECT_BEFORE -> if (k < 0) null else e.mods.take(k).lastOrNull(EffectMask::canBe)?.let { Props.mod(e.id, it.id) }
            Masks.FROM_EFFECT_AFTER -> if (k < 0) null else e.mods.drop(k + 1).firstOrNull(EffectMask::canBe)?.let { Props.mod(e.id, it.id) }
            else -> null
        }
    }

    private fun of(e: Element, doc: AnimDoc): Element {
        if (!used(e)) return e
        val mods = e.mods.map { if (it.on) with(it, e, doc, 0) else it }
        if (e.mods.none { m -> m.on && sources(m).any { NodePlans.prop(m, it.id, FROM) == Masks.FROM_ALONE } }) return e.copy(mods = mods)
        // before the first effect (a Panel's picture are its first Backgrounds)
        val at = if (e.kind == com.subspace.stickerlab.data.ElementKind.BACKGROUND) mods.indexOfFirst { it.type != EffectType.BACKGROUND }.coerceAtLeast(0) else 0
        val keep = Effect.create(EffectType.GRAB_PASS).copy(id = ALONE, text = ALONE, screen = false, renderStep = com.subspace.stickerlab.data.RenderStep.OWN)
        return e.copy(mods = mods.subList(0, at) + keep + mods.subList(at, mods.size))
    }

    private fun with(m: Effect, e: Element, doc: AnimDoc, depth: Int): Effect {
        if (!refs(m)) return m
        val g = m.graph!!
        val params = HashMap(m.params); val colors = HashMap(m.colors)
        val nodes = ArrayList<GNode>(); val links = ArrayList<GLink>()
        for (n in g.nodes) {
            if (n.muted) continue
            if (n.type == SETTING) {
                val v = Props.number(doc, n.ref) ?: 0f
                params[NodeGraph.key(n.id, "value")] = v
                params[NodeGraph.key(n.id, "part")] = Props.spec(doc, n.ref)?.let { s -> if (s.max > s.min) ((v - s.min) / (s.max - s.min)).coerceIn(0f, 1f) else 0f } ?: 0f
            }
            if (n.type != SOURCE) continue
            val k = asMask(m, n); val a = "src_" + n.id
            fun give(node: GNode) { nodes += node; links += GLink(node.id, "image", n.id, PIC) }
            when (val from = k.i(Masks.SOURCE)) {
                Masks.FROM_SHAPE, Masks.FROM_TRAIL -> {}
                Masks.FROM_SELF -> give(GNode(a, "element"))
                Masks.FROM_ALONE -> give(GNode(a, Grabs.READ, ref = ALONE))
                Masks.FROM_BUFFER -> if (n.ref.isNotEmpty()) give(GNode(a, NodeLib.BUFFER_READ, ref = n.ref))
                else -> if (!Masks.byEffect(from)) {
                    val name = Masks.ref(k)
                    if (name.isNotEmpty()) { give(GNode(a, Grabs.READ, ref = name)); params[NodeGraph.key(a, "place")] = k.p("place") }
                } else effect(path(k, e, m), m, doc)?.let { (on, src) ->
                    // (one that draws of its own on a clear picture, one that changes it on the element)
                    val bg = src.type == EffectType.BACKGROUND
                    val made = (if (depth < 3) with(src, on, doc, depth + 1) else src).let { if (bg) it.copy(on = true, blend = ModBlend.OVER) else it.copy(on = true) }
                    give(GNode(a, NodeLib.EFFECTS, mods = listOf(made)))
                    if (bg || src.spec.group == EffectGroup.OVERLAY) {
                        nodes += GNode(a + "_c", "rgb"); colors[NodeGraph.key(a + "_c", "color")] = 0
                        links += GLink(a + "_c", "color", a, "image")
                    } else { nodes += GNode(a + "_e", "element"); links += GLink(a + "_e", "image", a, "image") }
                }
            }
        }
        return m.copy(params = params, colors = colors, graph = if (nodes.isEmpty()) g else g.copy(nodes = g.nodes + nodes, links = g.links + links))
    }

    /** The effect at [path] and its element; not [but] itself, nor one that shows nothing alone. */
    private fun effect(path: String?, but: Effect, doc: AnimDoc): Pair<Element, Effect>? {
        if (path == null) return null
        for (e in doc.elements + doc.camera) for (m in e.mods) if (Props.mod(e.id, m.id) == path) return if (m.id == but.id || m.type == EffectType.MASK || m.type == EffectType.GRAB_PASS) null else e to m
        return null
    }
}
