package com.subspace.stickerlab.data

/** Where new elements go in the hierarchy: always on the row under the selected one. */
object NewElements {
    /**
     * [doc] with [el] right underneath [selectedId]: the sibling just behind it (with its z and bone);
     * a folder / empty ([into] = any element) takes it in as its first row and unfolds. Nothing (or the camera) selected: in
     * front of everything. In a coordinate system it starts on its parent's origin.
     */
    fun under(doc: AnimDoc, el: Element, selectedId: String?, into: Boolean = false): AnimDoc {
        val sel = doc.elements.firstOrNull { it.id == selectedId } ?: return doc.copy(elements = doc.elements + el)
        val inside = into || sel.kind.isContainer
        var e = el.copy(parentId = if (inside) sel.id else sel.parentId, parentBone = if (inside) null else sel.parentBone)
        if (inside) doc.siblings(sel.id).maxOfOrNull { it.z }?.let { e = e.withZ(it) } else if (sel.parentId != null) e = e.withZ(sel.z)
        if (doc.copy(elements = doc.elements + e).spaceParent(e) != null) e = e.copy(transform = e.transform.copy(x = 0.5f, y = 0.5f))
        val list = doc.elements.toMutableList()
        val at = list.indexOfFirst { it.id == sel.id }
        // (the list goes back to front: the row under one is the entry before it)
        if (inside) { if (sel.collapsed) list[at] = sel.copy(collapsed = false); list += e } else list.add(at, e)
        return doc.copy(elements = list)
    }
}
