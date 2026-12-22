package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeCompiler
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod

/**
 * Items [items] of [v]'s graph gone as with [deleteItems], but each node that had a wire in and a
 * wire out leaves a joint in its place: what came into it (of several inputs, the first of the type
 * it gave, else the first that converts) goes on to everything it fed. Deleted nodes in a row leave
 * one joint. Junctions, Jumps and group cards leave none.
 */
internal fun deleteLeavingJoints(m: VisualMod, v: ScopeView, items: Set<String>): VisualMod {
    var g = v.g
    val boxes = v.boxes()
    val made = LinkedHashSet<String>()
    for (id in items) {
        val n = g.node(id) ?: continue
        if (n.type == NodeLib.OUTPUT || n.type == NodeLib.VIEWER || n.type == NodeLib.REROUTE || n.type == NodeGraph.JUMP_IN || n.type == NodeGraph.JUMP_OUT) continue
        val outs = g.links.filter { it.from == id && g.node(it.to)?.type != NodeLib.VIEWER }
        val first = outs.firstOrNull() ?: continue
        fun came(l: GLink) = NodeCompiler.outType(g, l.from, l.out)
        fun wants(l: GLink) = g.node(l.to)?.let { NodeLib.of(it)?.input(l.input)?.type } ?: ST.ANY
        val gave = NodeCompiler.outType(g, id, first.out)
        val wired = NodeLib.of(n)?.ins.orEmpty().mapNotNull { g.linkInto(id, it.key) }
        val src = wired.firstOrNull { came(it) == gave } ?: wired.firstOrNull { converts(came(it), wants(first)) } ?: continue
        val t = came(src)
        val on = outs.filter { converts(t, wants(it)) }
        if (on.isEmpty()) continue
        // in the node's middle, level with its output; between the wire's ends when that is not (the gap was closed)
        val a = v.g.links.firstOrNull { it.to == id && it.input == src.input }?.let { v.ends(it)?.first }
        val end = v.g.links.firstOrNull { it.from == id && it.to == first.to && it.input == first.input }?.let { v.ends(it) }
        val mid = boxes[id]?.center?.x ?: n.x
        val x = if (a != null && end != null && end.second.x > a.x && mid !in a.x + NodeLayout.DOT..end.second.x - NodeLayout.DOT) (a.x + end.second.x) / 2 else mid
        val y = end?.first?.y ?: boxes[id]?.center?.y ?: n.y
        val j = g.newId()
        g = g.copy(nodes = g.nodes + GNode(j, NodeLib.REROUTE, x - NodeLayout.DOT / 2, y - NodeLayout.DOT / 2, group = n.group))
            .withLink(GLink(src.from, src.out, j, "in", outBottom = src.outBottom))
        for (l in on) g = g.withLink(l.copy(from = j, out = "out", lane = null, outBottom = false))
        made += j
    }
    val mm = deleteItems(m, g, items)
    g = mm.graph ?: return mm
    // a joint that only feeds the next one is not needed; nor is one that lost its wire in or out with another item deleted
    while (true) {
        val j = made.firstOrNull { j ->
            val outs = g.links.filter { it.from == j }
            g.linkInto(j, "in") == null || outs.isEmpty() || (outs.size == 1 && outs[0].to in made)
        } ?: break
        val src = g.linkInto(j, "in")
        val next = g.links.firstOrNull { it.from == j }
        g = g.without(j)
        if (src != null && next != null) g = g.withLink(GLink(src.from, src.out, next.to, next.input, outBottom = src.outBottom))
        made -= j
    }
    return mm.copy(graph = g.tidyGroups())
}
