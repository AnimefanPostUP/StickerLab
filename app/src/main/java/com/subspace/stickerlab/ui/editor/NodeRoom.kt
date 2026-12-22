package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.NodeGraph
import kotlin.math.ceil
import kotlin.math.floor

/*
 * Room for a node put into a wire, and the gap of a deleted one closed: the cards before it (what
 * feeds it, and what feeds that…) move as one, everything after it stays where it is.
 */

/** Space left on each side of a node put into a wire. */
internal const val ROOM_GAP = 40f

/** The least space kept between two linked cards when a gap is closed. */
private const val MIN_GAP = 16f

/** The cards link [l] goes between in [v]'s scope (a group's inside: its input / output cards); null: not shown here. */
private fun ScopeView.cardsOf(l: GLink): Pair<String, String>? {
    val a = g.shownAs(l.from, scope); val b = g.shownAs(l.to, scope)
    if ((a == null && b == null) || a == b) return null
    return (a ?: SCOPE_IN) to (b ?: SCOPE_OUT)
}

/** Everything reached from [start] along [next] (with [start]). */
private fun reach(start: Set<String>, next: Map<String, List<String>>): Set<String> {
    val seen = start.toMutableSet()
    val todo = ArrayDeque(start)
    while (todo.isNotEmpty()) for (n in next[todo.removeFirst()].orEmpty()) if (seen.add(n)) todo += n
    return seen
}

/** Cards [ids] of [scope] moved sideways by [dx]; wire lanes go along, or are dropped when no longer between their ends. */
private fun shiftCards(v: ScopeView, g: NodeGraph, ids: Set<String>, dx: Float): NodeGraph {
    val boxes = v.boxes()
    return g.copy(
        nodes = g.nodes.map { if (it.id in ids) it.copy(x = it.x + dx) else it },
        groups = g.groups.map { gr ->
            val r = if (gr.id in ids) gr.copy(x = gr.x + dx) else gr
            if (gr.id == v.scope && SCOPE_IN in ids) r.copy(inX = r.inX + dx) else r
        },
        links = g.links.map { l ->
            val lane = l.lane ?: return@map l
            val (a, b) = v.cardsOf(l) ?: return@map l
            when {
                a in ids && b in ids -> l.copy(lane = lane + dx)
                a in ids && lane < (boxes[a]?.right ?: return@map l) + dx + 4f -> l.copy(lane = null)
                else -> l
            }
        },
    )
}

/**
 * [insetNode] with room made for it: node [id] ([w] wide) goes between the two ends of [l], and when
 * they are too close the cards before the wire move left. [v] is the view of [g] before it, [step]
 * the grid the move keeps to (0: none).
 */
internal fun insetWithRoom(v: ScopeView, g: NodeGraph, l: GLink, id: String, at: Offset, w: Float, step: Float = 0f): NodeGraph {
    val (from, to) = v.cardsOf(l) ?: return insetNode(g, l, id, at)
    val boxes = v.boxes()
    val a = boxes[from] ?: return insetNode(g, l, id, at)
    val b = boxes[to] ?: return insetNode(g, l, id, at)
    val short = w + 2 * ROOM_GAP - (b.left - a.right)
    if (short <= 0f) return insetNode(g, l, id, at.copy(x = at.x.coerceIn(a.right + ROOM_GAP, b.left - ROOM_GAP - w)))
    val edges = v.g.links.mapNotNull { v.cardsOf(it) }
    val before = reach(setOf(from), edges.groupBy({ it.second }, { it.first }))
    val after = reach(setOf(to), edges.groupBy({ it.first }, { it.second }))
    val dx = if (step > 0f) ceil(short / step) * step else short
    return insetNode(shiftCards(v, g, before - after - id, -dx), l, id, at.copy(x = b.left - ROOM_GAP - w))
}

/**
 * [g] (the graph [v] shows) with the gap closed that deleting [items] leaves: the cards before them move right, as far
 * from what comes after as they were from the deleted ones. Not past anything else they are linked
 * to. Unchanged when nothing comes before or after them. Called before they are deleted.
 */
internal fun closeGap(v: ScopeView, items: Set<String>, step: Float = 0f): NodeGraph {
    val g = v.g
    val gone = items.filterNot { g.node(it)?.type == com.subspace.stickerlab.anim.NodeLib.OUTPUT }.toSet()
    val boxes = v.boxes()
    val edges = g.links.mapNotNull { v.cardsOf(it) }.filter { it.first in boxes && it.second in boxes }
    val feeders = edges.filter { it.second in gone && it.first !in gone }
    val next = edges.filter { it.first in gone && it.second !in gone }.map { it.second }.toSet()
    if (feeders.isEmpty() || next.isEmpty()) return g
    val stay = edges.filter { it.first !in gone && it.second !in gone }
    val after = reach(next, stay.groupBy({ it.first }, { it.second }))
    val moved = reach(feeders.map { it.first }.toSet() - after, stay.groupBy({ it.second }, { it.first })) - after
    if (moved.isEmpty()) return g
    val right = feeders.filter { it.first in moved }.maxOfOrNull { boxes.getValue(it.first).right } ?: return g
    val was = feeders.filter { it.first in moved }.minOf { boxes.getValue(it.second).left - boxes.getValue(it.first).right }.coerceAtLeast(MIN_GAP)
    var dx = next.minOf { boxes.getValue(it).left } - was - right
    // what they also feed stays where it is: not past it
    for ((a, b) in stay) if (a in moved && b !in moved) dx = minOf(dx, boxes.getValue(b).left - boxes.getValue(a).right - MIN_GAP)
    if (step > 0f) dx = floor(dx / step) * step
    return if (dx <= 0f) g else shiftCards(v, g, moved, dx)
}
