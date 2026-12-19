package com.subspace.stickerlab.data

/**
 * Fake time containers ([ElementKind.FAKE_TIME]): the loop time the scene and each element are
 * drawn at. [global] ones turn the time of the whole frame; the others the time of their content
 * ([local]), outermost first.
 */
object FakeTime {
    /** A Fake time container that turns time: shown and on. */
    private fun active(doc: AnimDoc, e: Element) = e.kind == ElementKind.FAKE_TIME && doc.shown(e)

    /** True when [doc] has a Fake time container that turns time. */
    fun any(doc: AnimDoc): Boolean = doc.elements.any { it.kind == ElementKind.FAKE_TIME && doc.shown(it) }

    /** The frame's loop time [t] with the whole-scene Fake time containers applied (in the order they are listed). */
    fun global(doc: AnimDoc, t: Float): Float {
        var out = t
        for (e in doc.elements) if (e.fakeTime.global && active(doc, e)) out = e.fakeTime.warp(out)
        return out
    }

    /**
     * Loop time [t] (the scene's, [global] already applied) as [el] sees it: turned by every Fake
     * time container it is inside (not whole-scene ones), outermost first.
     */
    fun local(doc: AnimDoc, el: Element, t: Float): Float {
        var chain: ArrayList<Element>? = null
        var cur = doc.element(el.parentId)
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (cur.kind == ElementKind.FAKE_TIME && !cur.fakeTime.global && active(doc, cur)) (chain ?: ArrayList<Element>().also { chain = it }) += cur
            cur = doc.element(cur.parentId)
        }
        val c = chain ?: return t
        var out = t
        for (i in c.indices.reversed()) out = c[i].fakeTime.warp(out)
        return out
    }
}
