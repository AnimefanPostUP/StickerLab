package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod

/**
 * The small pictures over the node editor's cards: what node [shows] its result, what that result
 * depends on ([signature]: equal = the same picture, so a change redraws only the nodes after it),
 * and the scene it is drawn from ([doc]: the element alone, the graph viewing that node).
 */
object NodeThumbs {
    /** Whether a node of [type] gets a picture (it has a result: an output, or it is the Output / Preview). */
    fun shows(type: String): Boolean = when (type) {
        NodeLib.REROUTE, NodeGraph.JUMP_IN, NodeGraph.JUMP_OUT -> false
        NodeLib.OUTPUT, NodeLib.VIEWER -> true
        else -> NodeLib.def(type)?.outs?.isNotEmpty() == true
    }

    /** The nodes [id] reads from, itself included: up along the links, a Jump Out on to its Jump In. */
    fun upstream(g: NodeGraph, id: String): Set<String> {
        val seen = HashSet<String>()
        val todo = ArrayDeque(listOf(id))
        while (todo.isNotEmpty()) {
            val n = todo.removeLast()
            if (!seen.add(n)) continue
            for (l in g.links) if (l.to == n) todo += l.from
            g.node(n)?.takeIf { it.type == NodeGraph.JUMP_OUT }?.let { j ->
                g.nodes.filter { it.type == NodeGraph.JUMP_IN && it.ref == j.ref }.forEach { todo += it.id }
            }
        }
        return seen
    }

    /**
     * What node [id]'s picture depends on in effect [m]: the nodes upstream of it (not where they
     * sit), their links and values, and the effect's own settings. Values of other nodes do not count.
     */
    fun signature(m: VisualMod, id: String): Int {
        val g = m.graph ?: NodeDefaults.graph
        val up = upstream(g, id)
        val ids = g.nodes.mapTo(HashSet()) { it.id }
        fun mine(k: String) = k.substringBefore('.').let { it in up || it !in ids }
        val nodes = g.nodes.filter { it.id in up }.map { it.copy(x = 0f, y = 0f, collapsed = false, group = null, ports = false, ints = emptyMap()) }
        val links = g.links.filter { it.to in up }.map { it.copy(lane = null, outBottom = false, inTop = false) }
        val rest = m.copy(graph = null, params = emptyMap(), colors = emptyMap())
        return listOf(id, nodes, links, m.params.filterKeys(::mine), m.colors.filterKeys(::mine), rest).hashCode()
    }

    /**
     * The scene node [node]'s picture is drawn from: element [elId] alone (a picture centered and
     * still, as in the hierarchy's previews), its effects up to Node effect [modId], which shows
     * that node's result (the Output node: the whole effect). Other stickers, texts and shapes stay in, hidden, for
     * Picture nodes. On the camera: the whole scene. Null when the element, the effect or the node is gone.
     */
    fun doc(doc: AnimDoc, elId: String, modId: String, node: String): AnimDoc? {
        val el = doc.element(elId) ?: return null
        val i = el.mods.indexOfFirst { it.id == modId }
        if (i < 0) return null
        val m = el.mods[i]
        val g = m.graph ?: NodeDefaults.graph
        val n = g.node(node) ?: return null
        val mods = el.mods.take(i) + m.copy(on = true, graph = g.copy(view = if (n.type == NodeLib.OUTPUT) null else node))
        // the camera's effects are on what it films: the whole scene as it is
        if (elId == AnimDoc.CAMERA_ID) return doc.copy(camera = el.copy(mods = mods))
        val base = el.copy(parentId = null, parentBone = null, linkedTo = null, visible = true, mods = mods).let {
            if (el.kind.pictured) it.copy(
                motion = MotionSettings(),
                transform = el.transform.copy(x = 0.5f, y = 0.5f, size = 0.8f, scale = 1f, rotation = 0f, opacity = 1f),
            ) else it
        }
        // (those with a grab pass it reads keep their effects)
        val grabbed = com.subspace.stickerlab.data.Grabs.needed(doc, elId, mods)
        val others = doc.elements.filter { it.id != elId && (it.kind.pictured || it.id in grabbed) }
            .map { it.copy(visible = false, parentId = null, mods = if (it.id in grabbed) it.mods else emptyList()) }
        return AnimDoc(version = 2, output = doc.output, elements = others + base)
    }

    /** What every picture of effect [modId] on [elId] shares: the element and its effects before it. */
    fun baseKey(doc: AnimDoc, elId: String, modId: String): Int {
        val el = doc.element(elId) ?: return 0
        val i = el.mods.indexOfFirst { it.id == modId }
        // on the camera: all it films
        if (elId == AnimDoc.CAMERA_ID) return doc.copy(camera = el.copy(mods = el.mods.take(i.coerceAtLeast(0)))).hashCode()
        // the elements whose grab passes it reads show in the pictures too
        val grabbed = com.subspace.stickerlab.data.Grabs.needed(doc, elId, el.mods).filter { it != elId }.map { doc.element(it) }
        return listOf(el.copy(mods = el.mods.take(i.coerceAtLeast(0))), doc.output, grabbed).hashCode()
    }
}
