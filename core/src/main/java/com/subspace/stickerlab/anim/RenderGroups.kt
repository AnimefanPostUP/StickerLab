package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ColorAdjust
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.RenderStep
import com.subspace.stickerlab.data.RenderSteps

/**
 * Which elements of a scene are drawn into one picture first, because effects of the element they are in work
 * on that picture ([RenderSteps]): its children (those before and those after it, each on their own), or all
 * together with it. [pieces] cuts the drawing order into single elements and such groups, and a group into what is in it.
 */
internal class RenderGroups private constructor(private val ev: SceneEval, private val owners: Map<String, Set<RenderStep>>) {
    /** [members] back to front (containers too); [opened] = the groups they are in already, this one included. */
    class Group(val owner: Element, val step: RenderStep, val members: List<Element>, val opened: Set<String>)

    /** [id]'s effects work on more than its own picture. */
    fun has(id: String) = id in owners

    /** [st] with only the effects on its own picture; null = as it is. */
    fun own(st: ElementState): ElementState? {
        val steps = owners[st.el.id]
        // nothing in it is drawn: both together are its own picture
        if (steps == null) return if (RenderSteps.used(st.el)) st.drawnAs(RenderSteps.only(st.el, RenderStep.OWN, RenderStep.TOGETHER)) else null
        return st.drawnAs(RenderSteps.only(st.el, RenderStep.OWN))
    }

    /** The owner [el] (as evaluated) as the one the effects of [g] are on: no picture, no children. */
    fun content(el: Element, g: Group): Element =
        RenderSteps.only(el, g.step).copy(kind = ElementKind.GROUP, adjust = ColorAdjust(), blend = com.subspace.stickerlab.data.ElementBlend.NORMAL)

    private fun key(id: String, s: RenderStep) = "$id/${s.name}"

    /** [order] (back to front) as elements and [Group]s, inside the groups [opened]. */
    fun pieces(order: List<Element>, opened: Set<String>): List<Any> {
        val out = ArrayList<Any>()
        val done = HashSet<Any>()
        for ((i, e) in order.withIndex()) {
            val g = groupOf(e, opened)
            if (g == null) { out += e; continue }
            val (owner, step) = g
            fun inside(x: Element) = x.id == owner.id || ev.doc.isInside(x.id, owner.id)
            val at = order.indexOfFirst { it.id == owner.id }
            // its children before it and after it are two pictures
            val after = step == RenderStep.CHILDREN && i > at
            if (!done.add(Triple(owner.id, step, after))) continue
            val members = order.filterIndexed { j, x -> inside(x) && (step == RenderStep.TOGETHER || x.id != owner.id && (j > at) == after) }
            out += Group(owner, step, members, opened + key(owner.id, step))
        }
        return out
    }

    /** The outermost group [e] is in that is not opened yet. */
    private fun groupOf(e: Element, opened: Set<String>): Pair<Element, RenderStep>? {
        val chain = ArrayList<Element>()
        var cur: Element? = e
        while (cur != null && chain.size < 64) { chain.add(0, cur); cur = ev.doc.validParent(cur) }
        for (o in chain) {
            val steps = owners[o.id] ?: continue
            if (RenderStep.TOGETHER in steps && key(o.id, RenderStep.TOGETHER) !in opened) return o to RenderStep.TOGETHER
            if (o.id != e.id && RenderStep.CHILDREN in steps && key(o.id, RenderStep.CHILDREN) !in opened) return o to RenderStep.CHILDREN
        }
        return null
    }

    companion object {
        /** null = every effect of the scene is on its element's own picture. The effects of [bare] are left out. */
        fun of(ev: SceneEval, bare: String?): RenderGroups? {
            val doc = ev.doc
            // (with the effects of FX Bundles)
            val using = doc.elements.mapNotNull { e -> if (e.id == bare || !doc.shown(e) || !RenderSteps.has(e.kind)) null else (if (ev.bundles.effects.containsKey(e.id)) ev.state(e.id)?.el else e)?.takeIf(RenderSteps::used) }
            if (using.isEmpty()) return null
            val solo = ev.base.solo
            val owners = using.filter { o -> (solo == null || o.id in solo) && doc.elements.any { it.id != o.id && it.kind.draws && doc.shown(it) && doc.isInside(it.id, o.id) } }
                .associate { o -> o.id to o.mods.filter { it.on }.mapTo(HashSet()) { RenderSteps.of(o, it) } - RenderStep.OWN }
            return RenderGroups(ev, owners)
        }
    }
}
