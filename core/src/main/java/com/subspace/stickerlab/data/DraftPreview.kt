package com.subspace.stickerlab.data

/**
 * The document as the editor's preview draws it with "Draft preview" on ([AppSettings.draftPreview]):
 * the same effects, those that average many drawings with fewer of them. Only the preview draws
 * this document, so exports and what is saved stay as they are.
 */
object DraftPreview {
    /** The most moments a Motion blur averages. */
    const val BLUR_SAMPLES = 4
    /** The most steps of a per-pixel value of an Effect stack node (its drawings: steps ^ values). */
    const val STACK_LEVELS = 2

    /** [d] in draft quality; the same instance when nothing changes. */
    fun of(d: AnimDoc): AnimDoc {
        var any = false
        val els = d.elements.map { e -> mods(e.mods).let { if (it === e.mods) e else { any = true; e.copy(mods = it) } } }
        return if (any) d.copy(elements = els) else d
    }

    /** Performance mode ([AppSettings.performanceMode]): the heavy effects switched off, except those in [keep] (open in the Effects tab). */
    fun withoutHeavy(d: AnimDoc, keep: Set<String> = emptySet()): AnimDoc {
        fun skip(m: VisualMod) = m.on && m.type in ModSpecs.HEAVY && m.id !in keep
        if (d.elements.none { e -> e.mods.any(::skip) }) return d
        return d.copy(elements = d.elements.map { e -> if (e.mods.none(::skip)) e else e.copy(mods = e.mods.map { if (skip(it)) it.copy(on = false) else it }) })
    }

    private fun mods(l: List<VisualMod>): List<VisualMod> {
        val out = l.map(::mod)
        return if (out.indices.all { out[it] === l[it] }) l else out
    }

    private fun mod(m: VisualMod): VisualMod = when {
        !m.on -> m
        m.type == ModType.MOTION_BLUR && m.i("samples") > BLUR_SAMPLES -> m.copy(params = m.params + ("samples" to BLUR_SAMPLES.toFloat()))
        m.type == ModType.NODE_FX -> graph(m)
        else -> m
    }

    private fun graph(m: VisualMod): VisualMod {
        val g = m.graph ?: return m
        // (their own effects may be blurs and graphs too)
        val nodes = g.nodes.map { n -> mods(n.mods).let { if (it === n.mods) n else n.copy(mods = it) } }
        val steps = g.nodes.filter { it.type == STACK && (m.params[NodeGraph.key(it.id, LEVELS)] ?: 3f) > STACK_LEVELS }
            .associate { NodeGraph.key(it.id, LEVELS) to STACK_LEVELS.toFloat() }
        val same = nodes.indices.all { nodes[it] === g.nodes[it] }
        if (same && steps.isEmpty()) return m
        return m.copy(graph = if (same) g else g.copy(nodes = nodes), params = m.params + steps)
    }

    /** The Effect stack node and its number of steps (the renderer's NodeLib.EFFECTS, EffectDrives.LEVELS). */
    private const val STACK = "effects"
    private const val LEVELS = "levels"
}
