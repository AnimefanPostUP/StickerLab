package com.subspace.stickerlab.data

/** Whole elements on the clipboard ([ClipKind.ELEMENT]): with what is in them, their anchors and the links among them. */
object ElementClips {
    /** Those of [ids] that are in none of the others, in the list's order. */
    fun roots(doc: AnimDoc, ids: Set<String>): List<Element> = doc.elements.filter { e -> e.id in ids && ids.none { it != e.id && doc.isInside(e.id, it) } }

    /** Elements [ids] of [doc] to paste later, here or in another project; null = there are none. */
    fun copy(doc: AnimDoc, ids: Set<String>, projectId: String): ClipEntry? {
        val roots = roots(doc, ids).ifEmpty { return null }
        val all = doc.elements.filter { e -> roots.any { doc.isInside(e.id, it.id) } }
        val inside = all.map { it.id }.toSet()
        val name = roots[0].name.ifBlank { roots[0].kind.label }
        return ClipEntry(
            ClipKind.ELEMENT, if (roots.size == 1) name else "${roots.size} elements", projectId = projectId, elements = all,
            anchors = doc.anchors.filter { it.elementId in inside },
            links = doc.links.filter { Props.elementOf(it.source) in inside && Props.elementOf(it.target) in inside },
        )
    }

    /**
     * [doc] with the elements of [e] as new ones, and the ids of the outermost: right in front of [beside], [into] it, or in front of
     * everything. Beside where they were copied they keep their place; in another coordinate system they start on its origin.
     */
    fun paste(doc: AnimDoc, e: ClipEntry, beside: String?, into: Boolean = false): Pair<AnimDoc, Set<String>> {
        val own = e.elements.map { it.id }.toSet()
        // (what they refer to outside may not be there: another project, or deleted since)
        fun there(id: String) = id in own || doc.element(id) != null
        val was = e.elements.filter { it.parentId !in own }.associate { it.id to it.parentId }
        val p = Prefabs.fresh(Prefab(
            name = "", kind = PrefabKind.GROUP, anchors = e.anchors, links = e.links,
            elements = e.elements.map { x ->
                x.copy(
                    linkedTo = x.linkedTo?.takeIf(::there), particleSprite = x.particleSprite.takeIf(::there).orEmpty(), particleEmitter = x.particleEmitter.takeIf(::there).orEmpty(),
                    mods = x.mods.map { m -> m.copy(cutElement = m.cutElement?.takeIf(::there), maskElement = m.maskElement?.takeIf(::there)) },
                )
            },
        ))
        val sel = doc.elements.firstOrNull { it.id == beside }
        val parent = if (into) sel?.id else sel?.parentId
        val front = if (into && sel != null) doc.siblings(sel.id).maxOfOrNull { it.z } else sel?.takeIf { it.parentId != null }?.z
        val roots = LinkedHashSet<String>()
        val els = p.elements.mapIndexed { i, x ->
            val old = e.elements[i]
            if (old.id !in was) return@mapIndexed x
            roots += x.id
            // beside where it was: as it was
            if (sel != null && old.parentId == parent && !into) return@mapIndexed x
            if (sel == null && old.parentId == null) return@mapIndexed x
            var r = x.copy(parentId = parent, parentBone = if (into) null else sel?.parentBone)
            if (front != null) r = r.withZ(front)
            if (old.parentId != null || doc.copy(elements = doc.elements + r).spaceParent(r) != null) r = r.copy(transform = r.transform.copy(x = 0.5f, y = 0.5f))
            r
        }.let { NewElements.named(doc, it) }
        val list = doc.elements.toMutableList()
        val at = list.indexOfFirst { it.id == sel?.id }
        if (at < 0) list += els else if (into) { list[at] = list[at].copy(collapsed = false); list += els } else list.addAll(at + 1, els)
        return doc.copy(elements = list, anchors = doc.anchors + p.anchors, links = doc.links + p.links) to roots
    }
}
