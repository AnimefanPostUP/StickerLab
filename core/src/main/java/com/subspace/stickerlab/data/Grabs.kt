package com.subspace.stickerlab.data

/**
 * Grab passes: a "Grab pass" node stores the picture it gets under a name ([GNode.ref]), and "Grab
 * texture" nodes of that name read it anywhere else in the scene: another effect, another element,
 * the camera. Only Node effects of an element's (or the camera's) own effect list store pictures.
 */
object Grabs {
    /** The node that stores its image. Saved in projects: never rename. */
    const val STORE = "grab_store"
    /** The node that gives it back. Saved in projects: never rename. */
    const val READ = "grab_read"

    /** The Grab pass [node] of Node effect [mod] on [el]. */
    class Source(val el: Element, val mod: VisualMod, val node: GNode)

    /** The setting of [STORE]: 0 = its image alone, 1 = over all that is drawn below its element. */
    const val BELOW = "below"

    /** Grab pass [node] of [m] takes the layers below its element too. */
    fun below(m: VisualMod, node: String): Boolean = (m.params[NodeGraph.key(node, BELOW)] ?: 0f) > 0.5f

    private fun stores(m: VisualMod): List<GNode> =
        if (m.type != ModType.NODE_FX) emptyList() else m.graph?.nodes.orEmpty().filter { it.type == STORE && it.ref.isNotEmpty() && !it.muted }

    private fun of(el: Element) = el.mods.flatMap { m -> if (!m.on) emptyList() else stores(m).map { Source(el, m, it) } }

    /** Every grab pass of the scene that is on, elements first (in their order), then the camera's. */
    fun sources(doc: AnimDoc): List<Source> = doc.elements.flatMap(::of) + of(doc.camera)

    /**
     * The grab pass [name] as element [reader] reads it: its own one if it has one (so a copied
     * element reads its own), else the first in the scene.
     */
    fun find(doc: AnimDoc, name: String, reader: String): Source? {
        if (name.isEmpty()) return null
        doc.element(reader)?.let { own -> of(own).firstOrNull { it.node.ref == name } }?.let { return it }
        for (el in doc.elements) of(el).firstOrNull { it.node.ref == name }?.let { return it }
        return of(doc.camera).firstOrNull { it.node.ref == name }
    }

    /** The names the Node effects among [mods] read, those inside their Effect stack nodes too. */
    fun read(mods: List<VisualMod>, depth: Int = 0): Set<String> {
        var out: LinkedHashSet<String>? = null
        for (m in mods) {
            if (!m.on || m.type != ModType.NODE_FX) continue
            for (n in m.graph?.nodes.orEmpty()) {
                if (n.type == READ && n.ref.isNotEmpty()) out = (out ?: LinkedHashSet()).also { it += n.ref }
                if (n.mods.isNotEmpty() && depth < 4) read(n.mods, depth + 1).takeIf { it.isNotEmpty() }?.let { r -> out = (out ?: LinkedHashSet()).also { it += r } }
            }
        }
        return out ?: emptySet()
    }

    /** The elements whose pictures [mods] of [reader] need, through the grabs those read in turn. */
    fun needed(doc: AnimDoc, reader: String, mods: List<VisualMod>): Set<String> {
        val out = LinkedHashSet<String>()
        fun visit(id: String, ms: List<VisualMod>) {
            for (n in read(ms)) find(doc, n, id)?.let { s -> if (out.add(s.el.id)) visit(s.el.id, s.el.mods) }
        }
        visit(reader, mods)
        return out
    }

    /** A name no grab pass of [doc] or [g] has yet. */
    fun newName(doc: AnimDoc, g: NodeGraph): String {
        val used = (doc.elements + doc.camera).flatMap { e -> e.mods.flatMap(::stores) }.map { it.ref }.toSet() +
            g.nodes.filter { it.type == STORE }.map { it.ref }
        var i = 1
        while ("Grab $i" in used) i++
        return "Grab $i"
    }

    /** Grab pass [old] called [new], here and in every node that reads it. */
    fun rename(doc: AnimDoc, old: String, new: String): AnimDoc {
        fun mod(m: VisualMod): VisualMod {
            val g = m.graph ?: return m
            if (m.type != ModType.NODE_FX) return m
            var hit = false
            val nodes = g.nodes.map { n ->
                val inner = n.mods.map(::mod)
                val own = (n.type == STORE || n.type == READ) && n.ref == old
                if (!own && inner == n.mods) n else { hit = true; n.copy(ref = if (own) new else n.ref, mods = inner) }
            }
            return if (hit) m.copy(graph = g.copy(nodes = nodes)) else m
        }
        fun el(e: Element): Element { val ms = e.mods.map(::mod); return if (ms == e.mods) e else e.copy(mods = ms) }
        return doc.copy(elements = doc.elements.map(::el), camera = el(doc.camera))
    }
}
