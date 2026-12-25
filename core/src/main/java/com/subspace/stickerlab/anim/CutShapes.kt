package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind

/** The elements a Background effect can be cut to ("Cut to a shape": Element). */
object CutShapes {
    private fun pictured(e: Element) = e.kind.draws && e.kind != ElementKind.BACKGROUND

    /** What element [id] cuts to, back to front: itself, or all in the group; not [reader], the element the effect is on. */
    fun elements(doc: AnimDoc, id: String, reader: String): List<Element> =
        doc.elements.filter { pictured(it) && it.id != reader && (it.id == id || doc.isInside(it.id, id)) }

    /** What can be picked for an effect on [reader]: pictures, and groups with any. */
    fun choices(doc: AnimDoc, reader: String): List<Element> =
        doc.elements.filter { it.id != reader && elements(doc, it.id, reader).isNotEmpty() }
}
