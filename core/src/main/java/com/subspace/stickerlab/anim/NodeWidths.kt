package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph

/**
 * How many values the vectors of [g] have: 2 (x, y), 3 (z) or 4 (w). It follows from the wires and
 * from what is set on the cards ([NodeGraph.VEC3] / [NodeGraph.VEC4] in [GNode.ints]), never from the
 * values. For the compiler (a vector of less than 4 has no W: it counts as 1, opaque) and the editor
 * (how many fields a card shows). [prop]: a node setting's value (node id, key).
 */
class NodeWidths(private val g: NodeGraph, private val prop: (node: String, key: String) -> Int) {
    private val memo = HashMap<String, Int>()

    /** The values of output [out] of node [id]: a number has 1, a color or picture 4. */
    fun output(id: String, out: String): Int {
        val key = "$id>$out"
        memo[key]?.let { return it }
        memo[key] = 2 // (a loop comes back to here)
        return make(id, out).also { memo[key] = it }
    }

    private fun make(id: String, out: String): Int {
        val n = g.node(id) ?: return 2
        when (n.type) {
            NodeLib.REROUTE, NodeGraph.JUMP_IN -> return source(id, "in") ?: 2
            NodeGraph.JUMP_OUT -> return g.nodes.firstOrNull { it.type == NodeGraph.JUMP_IN && it.ref == n.ref && !it.muted }?.let { source(it.id, "in") } ?: 2
        }
        val def = NodeLib.of(n) ?: return 2
        return when (def.output(out)?.type) {
            ST.COLOR, ST.IMAGE -> 4
            ST.VECTOR -> when {
                n.type == ExtraNodes.SWIZZLE && !n.muted -> swizzle(id)
                n.type == "combine_xyz" && !n.muted -> prop(id, "size") + 2
                n.type in WIDE -> def.visibleInputs { k -> prop(id, k) }.filter { it.type == ST.VECTOR }.maxOfOrNull { input(n, it.key) } ?: 2
                else -> 2
            }
            ST.MATRIX -> 2
            else -> 1
        }
    }

    private fun source(id: String, key: String): Int? = g.links.lastOrNull { it.to == id && it.input == key }?.let { output(it.from, it.out) }

    /** The values vector input [key] of [n] takes: as set on the card, or as many as the vector linked into it has. */
    fun input(n: GNode, key: String): Int {
        val own = set(n, key)
        if (n.type !in WIDE) return own
        val l = g.links.lastOrNull { it.to == n.id && it.input == key } ?: return own
        // a color gives its red, green and blue as ever; its alpha too once the input is set to 4 (Separate XYZ always has it, as its W)
        if (n.type != SEPARATE && NodeCompiler.outType(g, l.from, l.out) != ST.VECTOR) return own
        return maxOf(own, output(l.from, l.out))
    }

    /** Color output [out] of node [id] has its alpha in it, by the node's switch for it ([NodeLib.CARRY]); through joints and jumps. */
    fun carries(id: String, out: String, most: Int = 32): Boolean {
        val n = g.node(id) ?: return false
        fun into(to: String) = most > 0 && g.links.lastOrNull { it.to == to && it.input == "in" }?.let { carries(it.from, it.out, most - 1) } == true
        return when (n.type) {
            NodeLib.REROUTE, NodeGraph.JUMP_IN -> into(id)
            NodeGraph.JUMP_OUT -> g.nodes.firstOrNull { it.type == NodeGraph.JUMP_IN && it.ref == n.ref && !it.muted }?.let { into(it.id) } == true
            else -> out == "color" && !n.muted && NodeLib.of(n)?.prop(NodeLib.CARRY) != null && prop(id, NodeLib.CARRY) == 1
        }
    }

    fun input(id: String, key: String): Int = g.node(id)?.let { input(it, key) } ?: 2

    /** What comes into color input [key] of node [id] has a fourth value. */
    fun four(id: String, key: String): Boolean = source(id, key) == 4

    /** The Swizzle node's values: as set, else 2, or as many as go in (a color: 4). */
    fun swizzle(id: String): Int = prop(id, "size").let { if (it > 0) it + 1 else maxOf(2, source(id, "in") ?: 2) }

    companion object {
        private const val SEPARATE = "separate_xyz"
        /** Nodes that work with a fourth value; the inputs of the others are 2 or 3. */
        val WIDE = setOf("vector", MathStack.VTYPE, "mix_vector", SEPARATE)

        /** The values set for vector input [key] on the card (2 unless changed). */
        fun set(n: GNode, key: String): Int = if (n.ints[NodeGraph.VEC4 + key] == true && n.type in WIDE) 4 else if (n.ints[NodeGraph.VEC3 + key] == true) 3 else 2
    }
}
