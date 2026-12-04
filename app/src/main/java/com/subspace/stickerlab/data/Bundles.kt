package com.subspace.stickerlab.data

/**
 * Which FX Bundles reach which elements. Built once per document state (cheap: a few lists).
 *
 * Effects go to elements with a picture; motion goes to elements with a coordinate system (their
 * content follows as usual). A hidden bundle (or one in a hidden folder) does nothing.
 */
class Bundles(private val doc: AnimDoc) {
    /** Element id → bundles whose effects it gets, in list order. */
    val effects: Map<String, List<Element>>
    /** Element id → bundles whose motion it gets, in list order. */
    val motion: Map<String, List<Element>>

    init {
        val fx = HashMap<String, MutableList<Element>>()
        val mo = HashMap<String, MutableList<Element>>()
        for (b in doc.elements) {
            if (b.kind != ElementKind.FX_BUNDLE || !doc.shown(b)) continue
            if (b.bundle.effects && b.mods.any { it.on }) effectTargets(b).forEach { fx.getOrPut(it.id) { ArrayList() } += b }
            if (b.bundle.motion && b.motion.anyOn) motionTargets(b).forEach { mo.getOrPut(it.id) { ArrayList() } += b }
        }
        effects = fx; motion = mo
    }

    private fun parentOf(e: Element) = doc.element(e.parentId)?.takeIf { it.id != e.id && !doc.isInside(it.id, e.id) }

    /** [e] and everything below it. */
    private fun subtree(e: Element): List<Element> = doc.elements.filter { doc.isInside(it.id, e.id) }

    private fun passes(b: Element, e: Element) = e.kind.draws && when (b.bundle.only) {
        BundleFilter.ALL -> true
        BundleFilter.STICKERS -> e.kind == ElementKind.STICKER
        BundleFilter.PARTICLES -> e.kind == ElementKind.PARTICLES
    }

    /** Elements drawn with [b]'s effects. */
    fun effectTargets(b: Element): List<Element> {
        val deep = b.bundle.deep
        val out = when (b.bundle.target) {
            BundleTarget.PARENT -> {
                val p = parentOf(b)
                when {
                    p == null -> doc.elements
                    deep || !p.kind.draws -> subtree(p).filter { !doc.isInside(it.id, b.id) }
                    else -> listOf(p)
                }
            }
            BundleTarget.CHILDREN -> if (deep) subtree(b).filter { it.id != b.id } else doc.siblings(b.id).flatMap { c -> if (c.kind.draws) listOf(c) else subtree(c) }
            BundleTarget.BELOW -> below(b).flatMap { if (deep || !it.kind.draws) subtree(it) else listOf(it) }
        }
        return out.filter { passes(b, it) && doc.shown(it) }
    }

    /** Elements that move with [b]'s motion (as one each; their content follows). */
    fun motionTargets(b: Element): List<Element> {
        val out = when (b.bundle.target) {
            BundleTarget.PARENT -> parentOf(b)?.let { p -> if (p.kind.hasSpace) listOf(p) else doc.siblings(p.id).filter { it.id != b.id } }.orEmpty()
            BundleTarget.CHILDREN -> if (b.bundle.motionAsGroup) emptyList() else doc.siblings(b.id)
            BundleTarget.BELOW -> below(b)
        }
        return out.filter { it.kind.hasSpace && it.kind != ElementKind.FX_BUNDLE && (b.bundle.only == BundleFilter.ALL || passes(b, it) || !it.kind.draws) }
    }

    /** Siblings of [b] drawn below it (before it in the list). */
    private fun below(b: Element): List<Element> {
        val sib = doc.siblings(parentOf(b)?.id)
        return sib.takeWhile { it.id != b.id }.filter { it.kind != ElementKind.FX_BUNDLE }
    }

    /** [el]'s effects with the bundles' effects in their place. */
    fun modsOf(el: Element): List<VisualMod> {
        val bs = effects[el.id] ?: return el.mods
        val first = bs.filter { it.bundle.effectsFirst }.flatMap { it.mods }
        val after = bs.filter { !it.bundle.effectsFirst }.flatMap { it.mods }
        return first + el.mods + after
    }

    /** Does the bundle move itself (content follows)? */
    fun movesItself(b: Element) = b.kind != ElementKind.FX_BUNDLE || (b.bundle.target == BundleTarget.CHILDREN && b.bundle.motionAsGroup)
}
