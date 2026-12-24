package com.subspace.stickerlab.art

/** The hierarchy of a drawing: looking parts up and changing them (every change makes a new [ArtDoc]). */
object ArtTree {
    /** Where a moved part lands, seen from the row it is dropped on. ABOVE = in front of it. */
    enum class Drop { ABOVE, INTO, BELOW }

    /** A row of the hierarchy list: front-most first, as deep as it sits. */
    class Row(val node: ArtNode, val level: Int, val parentId: String?)

    fun find(doc: ArtDoc, id: String?): ArtNode? = if (id == null) null else find(doc.nodes, id)

    fun find(nodes: List<ArtNode>, id: String): ArtNode? {
        for (n in nodes) { if (n.id == id) return n; find(n.children, id)?.let { return it } }
        return null
    }

    /** The groups around [id], outermost first, then the part itself; empty = not there. */
    fun trail(doc: ArtDoc, id: String?): List<ArtNode> {
        fun walk(nodes: List<ArtNode>): List<ArtNode>? {
            for (n in nodes) {
                if (n.id == id) return listOf(n)
                walk(n.children)?.let { return listOf(n) + it }
            }
            return null
        }
        return walk(doc.nodes) ?: emptyList()
    }

    fun parent(doc: ArtDoc, id: String?): ArtNode? = trail(doc, id).let { it.getOrNull(it.size - 2) }

    fun siblings(doc: ArtDoc, id: String): List<ArtNode> = parent(doc, id)?.children ?: doc.nodes

    fun all(nodes: List<ArtNode>): Sequence<ArtNode> = sequence { for (n in nodes) { yield(n); yieldAll(all(n.children)) } }

    /** [doc] with part [id] changed by [f]; only the way down to it is made anew, everything else stays the same object. */
    fun update(doc: ArtDoc, id: String, f: (ArtNode) -> ArtNode): ArtDoc = with(doc, update(doc.nodes, id, f))

    private fun with(doc: ArtDoc, nodes: List<ArtNode>) = if (nodes === doc.nodes) doc else doc.copy(nodes = nodes)

    private fun update(nodes: List<ArtNode>, id: String, f: (ArtNode) -> ArtNode): List<ArtNode> {
        for ((i, n) in nodes.withIndex()) {
            val next = if (n.id == id) f(n) else {
                val kids = update(n.children, id, f)
                if (kids === n.children) continue
                n.copy(children = kids)
            }
            return if (next === n) nodes else nodes.toMutableList().also { it[i] = next }
        }
        return nodes
    }

    fun remove(doc: ArtDoc, id: String): ArtDoc = with(doc, edit(doc.nodes, id) { list, i -> list.removeAt(i) })

    /** [doc] with the list that holds [id] changed by [f] (the list, where [id] is in it). */
    private fun edit(nodes: List<ArtNode>, id: String, f: (MutableList<ArtNode>, Int) -> Unit): List<ArtNode> {
        val i = nodes.indexOfFirst { it.id == id }
        if (i >= 0) return nodes.toMutableList().also { f(it, i) }
        for ((k, n) in nodes.withIndex()) {
            val kids = edit(n.children, id, f)
            if (kids !== n.children) return nodes.toMutableList().also { it[k] = n.copy(children = kids) }
        }
        return nodes
    }

    /** [new] right in front of [id] ([into] a selected group: as its front-most part); nothing selected: in front of everything. */
    fun insert(doc: ArtDoc, new: ArtNode, id: String?, into: Boolean = true): ArtDoc {
        val at = find(doc, id) ?: return doc.copy(nodes = doc.nodes + new)
        if (into && at.isGroup) return update(doc, at.id) { it.copy(children = it.children + new, folded = false) }
        return with(doc, edit(doc.nodes, at.id) { list, i -> list.add(i + 1, new) })
    }

    /** [doc] with [id] put next to or into [target]; unchanged when that is inside [id] itself. The part keeps its place on the canvas. */
    fun move(doc: ArtDoc, id: String, target: String, drop: Drop): ArtDoc {
        val n = find(doc, id) ?: return doc
        if (id == target || find(n.children, target) != null) return doc
        val t = find(doc, target) ?: return doc
        if (drop == Drop.INTO && !t.isGroup) return doc
        val from = ArtMatrix.ofGroups(trail(doc, id).dropLast(1))
        val to = ArtMatrix.ofGroups(trail(doc, target).let { if (drop == Drop.INTO) it else it.dropLast(1) })
        val moved = ArtMatrix.rebase(n, from, to)
        val without = remove(doc, id)
        return when (drop) {
            Drop.INTO -> update(without, target) { it.copy(children = it.children + moved, folded = false) }
            Drop.ABOVE -> with(without, edit(without.nodes, target) { list, i -> list.add(i + 1, moved) })
            Drop.BELOW -> with(without, edit(without.nodes, target) { list, i -> list.add(i, moved) })
        }
    }

    /** One step toward the front ([by] > 0) or the back among its siblings. */
    fun step(doc: ArtDoc, id: String, by: Int): ArtDoc = with(doc, edit(doc.nodes, id) { list, i ->
        val to = (i + by).coerceIn(0, list.lastIndex)
        list.add(to, list.removeAt(i))
    })

    /** [id] put into a new group in its place. */
    fun group(doc: ArtDoc, id: String, group: ArtNode): ArtDoc =
        with(doc, edit(doc.nodes, id) { list, i -> list[i] = group.copy(children = listOf(list[i].copy(clip = false)), clip = list[i].clip) })

    /** The group [id] replaced by its parts, which stay where they are. */
    fun ungroup(doc: ArtDoc, id: String): ArtDoc {
        val g = find(doc, id)?.takeIf { it.isGroup } ?: return doc
        val m = ArtMatrix.ofGroups(listOf(g))
        val parts = g.children.map { ArtMatrix.rebase(it, m, ArtMatrix()).copy(opacity = it.opacity * g.opacity, depth = it.depth + g.depth) }
        return with(doc, edit(doc.nodes, id) { list, i -> list.removeAt(i); list.addAll(i, parts) })
    }

    /** A copy of [n] with new ids all the way down (its effects too). */
    fun copyOf(n: ArtNode, name: String = n.name): ArtNode = n.copy(
        id = ArtIds.new(), name = name, children = n.children.map { copyOf(it) },
        fx = n.fx.map { it.copy(id = com.subspace.stickerlab.data.Ids.new("fx")) },
    )

    /** The rows of the hierarchy list (front-most first); [open] = also what folded groups hold. */
    fun rows(doc: ArtDoc, open: Boolean = false): List<Row> {
        val out = ArrayList<Row>()
        fun walk(nodes: List<ArtNode>, level: Int, parent: String?) {
            for (n in nodes.asReversed()) {
                out += Row(n, level, parent)
                if (n.isGroup && (open || !n.folded)) walk(n.children, level + 1, n.id)
            }
        }
        walk(doc.nodes, 0, null)
        return out
    }
}
