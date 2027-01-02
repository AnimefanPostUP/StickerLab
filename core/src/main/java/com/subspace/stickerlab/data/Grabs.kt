package com.subspace.stickerlab.data

/**
 * Grab writes: a "Grab write" node stores the picture it gets under a name ([GNode.ref]), and "Grab
 * texture" nodes of that name read it anywhere else in the scene: another effect, another element,
 * the camera. The Grab write effect ([EffectType.GRAB_PASS]) does both without nodes, under the same
 * names. Only effects of an element's (or the camera's) own effect list store pictures.
 */
object Grabs {
    /** The node that stores its image. Saved in projects: never rename. */
    const val STORE = "grab_store"
    /** The node that gives it back. Saved in projects: never rename. */
    const val READ = "grab_read"

    /** The Grab write effect's "mode": 0 = Set (store the picture so far), 1 = Get (show a stored one). */
    const val MODE = "mode"

    /** The Grab write effect; the name is in [Effect.text]. */
    val spec = EffectSpec(
        EffectType.GRAB_PASS, "Grab write", EffectGroup.STYLIZE,
        listOf(
            ParamSpec(MODE, "Mode", 0f, 1f, 0f, ParamKind.CHOICE, listOf("Set", "Get")),
            ParamSpec(BELOW, "Take", 0f, 1f, 0f, ParamKind.CHOICE, listOf("Element only", "With layers below"), visible = { k -> k(MODE) < 0.5f }),
            ParamSpec(WHEN, "Picture of", 0f, 2f, 0f, ParamKind.CHOICE, WHENS, visible = { k -> k(MODE) < 0.5f }),
            ParamSpec(APART, "Frames apart", 1f, 60f, 1f, ParamKind.INT, format = "%.0f", visible = { k -> k(MODE) < 0.5f && k(WHEN) > 0.5f }),
            ParamSpec(FADE, "Older ones fade", 0f, 10f, 0f, ParamKind.INT, format = "%.0f", visible = { k -> k(MODE) < 0.5f && k(WHEN) > 1.5f }),
            ParamSpec("place", "Show", 0f, 2f, 0f, ParamKind.CHOICE, PLACES, visible = { k -> k(MODE) >= 0.5f }),
        ),
        blend = ModBlend.REPLACE,
        description = "Set stores the picture up to this effect under a name; Get shows a stored picture. Shares its names with the Grab write and Grab read nodes.",
    )

    fun gets(m: Effect): Boolean = m.i(MODE) == 1

    /** [m] as a Node effect with the same id: a Grab write effect becomes the graph that does the same; others as they are. */
    fun nodes(m: Effect): Effect = when {
        m.type == EffectType.MASK -> Masks.nodes(m)
        m.type != EffectType.GRAB_PASS -> m
        gets(m) -> m.copy(
            type = EffectType.NODE_FX, params = mapOf(NodeGraph.key("r", "place") to m.p("place")),
            graph = NodeGraph(
                listOf(GNode("r", READ, ref = m.text), GNode("o", com.subspace.stickerlab.anim.NodeLib.OUTPUT)),
                listOf(GLink("r", "color", "o", "color")),
            ),
        )
        else -> m.copy(
            type = EffectType.NODE_FX, params = listOf(BELOW, WHEN, APART, FADE).associate { NodeGraph.key(OWN, it) to m.p(it) },
            graph = NodeGraph(listOf(GNode(OWN, STORE, ref = m.text), GNode("o", com.subspace.stickerlab.anim.NodeLib.OUTPUT))),
        )
    }

    /** The Grab write node of a Grab write effect that stores ([nodes]). */
    const val OWN = "s"

    /** Grab write effect [m] in mode [v], with a name that fits it: a free one to store, one that is stored to show. */
    fun withMode(doc: AnimDoc, m: Effect, v: Float): Effect {
        val n = m.copy(params = m.params + (MODE to v))
        if (gets(n) == gets(m)) return n
        if (!gets(n)) return n.copy(text = newName(doc))
        val names = sources(doc).filter { it.mod.id != m.id }.map { it.node.ref }.distinct()
        return n.copy(text = if (m.text in names) m.text else names.singleOrNull() ?: "")
    }

    /** The Grab write [node] of Node effect [mod] on [el]. */
    class Source(val el: Element, val mod: Effect, val node: GNode)

    /** The setting of [STORE]: what it takes ([FROMS]): the image linked into it, or the picture as it was before its Node effect. */
    const val FROM = "from"
    const val FROM_INPUT = 0
    const val FROM_ELEMENT = 1
    const val FROM_ALL = 2
    val FROMS get() = listOf("Its image", "Element before", "All drawn before")

    /** What Grab write [node] of [m] takes: [FROM_INPUT], [FROM_ELEMENT] or [FROM_ALL]. */
    fun from(m: Effect, node: String): Int = Math.round(m.params[NodeGraph.key(node, FROM)] ?: 0f)

    /**
     * Read like a grab write by a node that takes [FROM_ALL]: the scene as it was drawn before the
     * reading element (nothing for the camera, whose picture has it all). Never saved.
     */
    const val BEFORE = "\u0001before"

    /** The setting of [STORE]: 0 = its image alone, 1 = over all that is drawn below its element. */
    const val BELOW = "below"

    /** Grab write [node] of [m] takes the layers below its element too. */
    fun below(m: Effect, node: String): Boolean = (m.params[NodeGraph.key(node, BELOW)] ?: 0f) > 0.5f && from(m, node) != FROM_ALL

    /** The setting of [STORE]: which picture is given back ([WHENS]). */
    const val WHEN = "when"
    /** Last frame: how many frames ago. All previous frames: every how manieth. */
    const val APART = "apart"
    /** All previous frames: how much older ones fade (0..10: the oldest is gone). */
    const val FADE = "fade"
    val WHENS get() = listOf("This frame", "Last frame", "All previous frames")
    /** Where a stored picture is shown; the last: its box follows its element, whose own motion is not seen. */
    val PLACES get() = listOf("In the frame", "Fit element", "Fit, held still")

    /** Which earlier frames a grab write gives back: the one [apart] frames ago, or [all] before now, every [apart]th. */
    class Past(val all: Boolean, val apart: Int, val fade: Float)

    /** What Grab write [node] of [m] gives back instead of this frame's picture; null = this frame's. */
    fun past(m: Effect, node: String): Past? {
        fun v(k: String, def: Float) = m.params[NodeGraph.key(node, k)] ?: def
        val w = Math.round(v(WHEN, 0f))
        return if (w <= 0) null else Past(w == 2, Math.round(v(APART, 1f)).coerceIn(1, 60), (v(FADE, 0f) / 10f).coerceIn(0f, 1f))
    }

    private fun stores(m: Effect): List<GNode> =
        if (m.type != EffectType.NODE_FX) emptyList() else m.graph?.nodes.orEmpty().filter { it.type == STORE && it.ref.isNotEmpty() && !it.muted }

    private fun of(el: Element) = el.mods.flatMap { m -> if (!m.on) emptyList() else nodes(m).let { n -> stores(n).map { Source(el, n, it) } } }

    /** Every grab write of the scene that is on, elements first (in their order), then the camera's. */
    fun sources(doc: AnimDoc): List<Source> = doc.elements.flatMap(::of) + of(doc.camera)

    /**
     * The grab write [name] as element [reader] reads it: its own one if it has one (so a copied
     * element reads its own), else the first in the scene.
     */
    fun find(doc: AnimDoc, name: String, reader: String): Source? {
        if (name.isEmpty()) return null
        doc.element(reader)?.let { own -> of(own).firstOrNull { it.node.ref == name } }?.let { return it }
        for (el in doc.elements) of(el).firstOrNull { it.node.ref == name }?.let { return it }
        return of(doc.camera).firstOrNull { it.node.ref == name }
    }

    /** The pictures [name] gives element [reader]: the grab write it finds ([find]), or the whole layers it stands for ([Masks.layers]). */
    fun finds(doc: AnimDoc, name: String, reader: String): List<Source> =
        Masks.layers(doc, name, reader)?.map { Source(it, WHOLE, WHOLE_NODE) } ?: listOfNotNull(find(doc, name, reader))

    /** In a [Source]: no effect of it, the element with all of them. */
    val WHOLE by lazy { Effect(id = "\u0001whole", type = EffectType.NODE_FX) }
    private val WHOLE_NODE = GNode("w", STORE)

    /** [m] bends the picture of what is drawn below its element ([BEFORE]; ext/SimFx.kt). */
    fun bends(m: Effect) = m.type == EffectType.SIM_LENS || m.type == EffectType.SIM_LENS_BG

    /** The setting of what it bends: 0 = what is behind, 1 = a chosen element ([Effect.cutElement]), wherever that is drawn; and whether that is hidden itself. */
    const val BENT = "bent"
    const val BENT_HIDE = "bentHide"
    fun bendsChosen(m: Effect) = bends(m) && m.i(BENT) == 1
    /** The name of the picture [m] bends; "" = nothing chosen. */
    fun bent(m: Effect): String = if (!bendsChosen(m)) BEFORE else m.cutElement?.let { Masks.PICKED + it } ?: ""

    /** The names the Node effects among [mods] read, those inside their Effects nodes too. */
    fun read(mods: List<Effect>, depth: Int = 0): Set<String> {
        var out: LinkedHashSet<String>? = null
        for (m0 in mods) {
            if (m0.on && bends(m0)) bent(m0).takeIf { it.isNotEmpty() }?.let { r -> out = (out ?: LinkedHashSet()).also { it += r } }
            val m = nodes(m0)
            if (!m.on || m.type != EffectType.NODE_FX) continue
            for (n in m.graph?.nodes.orEmpty()) {
                if (n.type == STORE && !n.muted && from(m, n.id) == FROM_ALL) out = (out ?: LinkedHashSet()).also { it += BEFORE }
                if (n.type == com.subspace.stickerlab.anim.SourceNodes.SOURCE && !n.muted) com.subspace.stickerlab.anim.SourceNodes.reads(m, n).takeIf { it.isNotEmpty() }?.let { r -> out = (out ?: LinkedHashSet()).also { it += r } }
                if (n.type == READ && n.ref.isNotEmpty()) out = (out ?: LinkedHashSet()).also { it += n.ref }
                if (n.mods.isNotEmpty() && depth < 4) read(n.mods, depth + 1).takeIf { it.isNotEmpty() }?.let { r -> out = (out ?: LinkedHashSet()).also { it += r } }
            }
        }
        return out ?: emptySet()
    }

    /** The elements whose pictures [mods] of [reader] need, through the grabs those read in turn. */
    fun needed(doc: AnimDoc, reader: String, mods: List<Effect>): Set<String> {
        val out = LinkedHashSet<String>()
        fun visit(id: String, ms: List<Effect>) {
            for (n in read(ms)) for (s in finds(doc, n, id)) if (out.add(s.el.id)) visit(s.el.id, s.el.mods)
        }
        visit(reader, mods)
        return out
    }

    /** A name no grab write of [doc] or [g] has yet. */
    fun newName(doc: AnimDoc, g: NodeGraph = NodeGraph()): String {
        val used = (doc.elements + doc.camera).flatMap { e -> e.mods.flatMap { stores(nodes(it)) } }.map { it.ref }.toSet() +
            g.nodes.filter { it.type == STORE }.map { it.ref }
        var i = 1
        while ("Grab $i" in used) i++
        return "Grab $i"
    }

    /** Grab write [old] called [new], here and in every node that reads it. */
    fun rename(doc: AnimDoc, old: String, new: String): AnimDoc {
        fun mod(m: Effect): Effect {
            if (m.type == EffectType.GRAB_PASS || m.type == EffectType.MASK && m.i(Masks.SOURCE) == Masks.FROM_GRAB) return if (m.text == old) m.copy(text = new) else m
            if (m.maskText == old && m.i(EffectMask.SOURCE) == EffectMask.FIRST + Masks.FROM_GRAB) return mod(m.copy(maskText = new))
            val g = m.graph ?: return m
            if (m.type != EffectType.NODE_FX) return m
            var hit = false
            val nodes = g.nodes.map { n ->
                val inner = n.mods.map(::mod)
                val own = n.ref == old && (n.type == STORE || n.type == READ ||
                    n.type == com.subspace.stickerlab.anim.SourceNodes.SOURCE && com.subspace.stickerlab.anim.NodePlans.prop(m, n.id, com.subspace.stickerlab.anim.SourceNodes.FROM) == Masks.FROM_GRAB)
                if (!own && inner == n.mods) n else { hit = true; n.copy(ref = if (own) new else n.ref, mods = inner) }
            }
            return if (hit) m.copy(graph = g.copy(nodes = nodes)) else m
        }
        fun el(e: Element): Element { val ms = e.mods.map(::mod); return if (ms == e.mods) e else e.copy(mods = ms) }
        return doc.copy(elements = doc.elements.map(::el), camera = el(doc.camera))
    }
}
