package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode

/**
 * The Math and Vector math nodes as stacks of operations ([GNode.steps]): the value comes in at A
 * and goes through each operation in turn, each with its own inputs (B, C, …) and settings. The
 * first operation keeps the plain keys of a one-operation node (op, clamp, b, c, …), so older
 * graphs read as a stack of one.
 */
object MathStack {
    const val TYPE = "math"
    const val VTYPE = "vector_math"
    val TYPES = setOf(TYPE, VTYPE)

    /** [n]'s operations in order ("" = the first, built-in one). */
    fun steps(n: GNode): List<String> = n.steps.ifEmpty { listOf("") }

    /** The ending of operation [step]'s keys. */
    fun sfx(step: String) = if (step.isEmpty()) "" else "~$step"

    /** The step a key belongs to ("" for a plain key) and the key without its ending. */
    fun split(key: String): Pair<String, String> = if ('~' in key) key.substringAfter('~').substringBefore('.') to key.substringBefore('~') else "" to key.substringBefore('.')

    /** Every extra input an operation of [type] can have (besides the value coming in). */
    fun extraKeys(type: String): List<String> = if (type == VTYPE) listOf("b", "c", "scale", "angle") else listOf("b", "c")

    /** The keys (without ending) one operation keeps its settings and values under. */
    fun stepKeys(type: String): List<String> = listOf("op", "clamp", "off") + extraKeys(type)

    /** The extra inputs operation [op] of [type] reads (besides the value coming in). */
    fun extra(type: String, op: Int): List<String> = if (type == VTYPE) when (op) {
        11 -> listOf("scale")
        in NodeLib2.VMATH_UNARY -> emptyList()
        4, 20 -> listOf("b", "c")
        25 -> listOf("b", "angle")
        27 -> listOf("b", "scale")
        28 -> listOf("b", "c")
        26 -> listOf("b", "scale", "angle")
        else -> listOf("b")
    } else when (op) {
        in NodeLib2.MATH_UNARY -> emptyList()
        in NodeLib2.MATH_C -> listOf("b", "c")
        else -> listOf("b")
    }

    /** Back-compat for the Math node. */
    fun extra(op: Int): List<String> = extra(TYPE, op)

    /** A new step id for [n] (not one it has). */
    fun newId(n: GNode): String {
        val have = steps(n).toSet()
        var i = 1
        while ("s$i" in have) i++
        return "s$i"
    }

    private val cache = HashMap<Pair<String, List<String>>, NodeDef>()

    /** The definition of a [type] node with operations [steps]. */
    fun def(type: String, steps: List<String>): NodeDef = synchronized(cache) { cache.getOrPut(type to steps) { make(type, steps) } }

    /** The Math node's (older callers). */
    fun def(steps: List<String>): NodeDef = def(TYPE, steps)

    private fun make(type: String, steps: List<String>): NodeDef = with(NodeDsl) {
        val base = NodeLib.def(type)!!
        // each operation's inputs: the base node's with the step's ending
        val ins = listOf(base.input("a")!!) + steps.flatMap { s ->
            extraKeys(type).map { k -> base.input(k)!!.let { b -> Sock(k + sfx(s), b.label, b.type, b.def, b.defColor, b.min, b.max, b.step, b.implicit, b.uniformOnly, b.hidden) } }
        }
        val ops = if (type == VTYPE) NodeLib2.VMATH else NodeLib2.MATH
        val props = steps.flatMap { s ->
            listOf(choice("op" + sfx(s), "Operation", 0, *ops.toTypedArray()), toggle("clamp" + sfx(s), "Clamp", false), toggle("off" + sfx(s), "Off", false))
        }
        NodeDef(
            type, base.label, base.cat, base.desc, ins,
            base.outs + steps.mapIndexed { i, s -> Sock(NodeLib.itemOut(s), "After ${i + 1}", base.outs[0].type) }, props,
            shown = { p -> setOf("a") + steps.flatMap { s -> extra(type, p("op" + sfx(s))).map { it + sfx(s) } } },
        ) {
            if (type == VTYPE) {
                val at = HashMap<String, V>()
                val r by lazy {
                    var v = v("a"); var value = len(v); var four = width("a") == 4
                    for (s in steps) {
                        val x = sfx(s)
                        if (prop("off$x") == 1) { at[s] = v; continue }
                        val (nv, nl) = with(NodeLib2) { vmath4(prop("op$x"), v, v("b$x"), v("c$x"), f("scale$x"), f("angle$x"), four, width("b$x") == 4, width("c$x") == 4) }
                        four = four || extra(type, prop("op$x")).any { it != "scale" && it != "angle" && width(it + x) == 4 }
                        v = nv; value = nl
                        at[s] = v
                    }
                    v to value
                }
                out("vector") { r.first }
                outF("value") { r.second }
                for (s in steps) out(NodeLib.itemOut(s)) { r; at.getValue(s) }
            } else {
                val at = HashMap<String, Int>()
                val r by lazy {
                    var v = f("a")
                    for (s in steps) {
                        val x = sfx(s)
                        if (prop("off$x") != 1) {
                            with(NodeLib2) { v = math(prop("op$x"), v, f("b$x"), f("c$x")) }
                            if (prop("clamp$x") == 1) v = ir.clamp01(v)
                        }
                        at[s] = v
                    }
                    v
                }
                outF("value") { r }
                for (s in steps) outF(NodeLib.itemOut(s)) { r; at.getValue(s) }
            }
        }
    }
}
