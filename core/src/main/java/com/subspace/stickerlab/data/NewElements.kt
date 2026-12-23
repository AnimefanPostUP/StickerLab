package com.subspace.stickerlab.data

/** Where new elements go in the hierarchy: always on the row under the selected one. */
object NewElements {
    private val NUMBER = Regex("_(\\d+)$")

    /** [wanted], or when an element of [taken] has that name already, the same with the next number: "Shape", "Shape_2", "Shape_3"… */
    fun freeName(wanted: String, taken: Collection<String>): String {
        if (wanted.isBlank() || wanted !in taken) return wanted
        val stem = wanted.replace(NUMBER, "")
        val most = taken.maxOf { n -> if (n.replace(NUMBER, "") != stem) 0L else NUMBER.find(n)?.groupValues?.get(1)?.toLongOrNull() ?: 1L }
        return "${stem}_${most + 1}"
    }

    /** The new elements [els] with names no element of [doc] (nor another of them) has. */
    fun named(doc: AnimDoc, els: List<Element>): List<Element> {
        val taken = doc.elements.mapTo(HashSet()) { it.name }
        return els.map { e -> freeName(e.name, taken).let { taken += it; if (it == e.name) e else e.copy(name = it) } }
    }

    /**
     * [doc] with [new] (its name with a number when taken, [freeName]) right underneath [selectedId]: the sibling just behind it (with its z and bone);
     * a folder / empty ([into] = any element) takes it in as its first row and unfolds. Nothing (or the camera) selected: in
     * front of everything. In a coordinate system it starts on its parent's origin.
     */
    fun under(doc: AnimDoc, new: Element, selectedId: String?, into: Boolean = false): AnimDoc {
        val el = named(doc, listOf(new))[0]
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
