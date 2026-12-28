package com.subspace.stickerlab.data

/**
 * The Effects tab's master switch ([Element.fxOn]): a document as drawn, with the effects of elements
 * whose effects are switched off turned off (not the Bones: they have their own switch). Each
 * effect's own on / off stays as it is in the document, so switching on again restores them all.
 */
object FxSwitch {
    private var lastIn: AnimDoc? = null
    private var lastOut: AnimDoc? = null

    /** [doc] as drawn; the same instance when no element has its effects off. */
    fun apply(doc: AnimDoc): AnimDoc {
        if (doc.elements.all { it.fxOn }) return doc
        // the same document asked again (every moment of a frame): the same result, so what is
        // kept per document instance (layer keys, evaluations) is reused
        synchronized(this) { if (lastIn === doc) return lastOut!! }
        val out = doc.copy(elements = doc.elements.map { e -> if (e.fxOn) e else off(e) })
        synchronized(this) { lastIn = doc; lastOut = out }
        return out
    }

    /** [e]'s effects as drawn with its master switch off. */
    fun off(e: Element): Element = e.copy(mods = e.mods.map { if (it.on && it.type != EffectType.BEND) it.copy(on = false) else it })
}
