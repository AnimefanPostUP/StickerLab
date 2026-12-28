package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Float curve and Transform matrix nodes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CurveMatrixTest {
    /** Output [out] of node [n] (into the Output), with [params] and the motion matrix entries [motion]. */
    private fun eval(nodes: List<GNode>, from: String, out: String, params: Map<String, Float>, motion: FloatArray? = null, lane: Int = 0): Float {
        val g = NodeGraph(nodes = nodes + GNode("o", NodeLib.OUTPUT, 400f, 0f), links = listOf(GLink(from, out, "o", "color")) + links)
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = params)
        val plan = NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) }
        val ins = FloatArray(plan.ir.inputs.size) { i ->
            when (val s = plan.ir.inputs[i]) {
                is InSrc.Param -> params[s.key] ?: s.def
                is InSrc.Motion -> motion?.get(s.i) ?: 0f
                else -> 0f
            }
        }
        val vals = FloatArray(plan.ir.size)
        plan.uniformPass(ins, vals, arrayOfNulls(plan.ir.size))
        return vals[plan.out[lane]]
    }
    private var links: List<GLink> = emptyList()

    @Test fun colorToVectorPicksChannels() {
        val cc = GNode("cc", "combine_color"); val cv = GNode("cv", ExtraNodes.COLOR_TO_VECTOR)
        links = listOf(GLink("cc", "color", "cv", "color"))
        val p = mapOf("cc.r" to 0.2f, "cc.g" to 0.6f, "cc.b" to 0.9f, "cv.x" to 2f, "cv.y" to 0f, "cv.centered" to 1f)
        assertEquals(0.8f, eval(listOf(cc, cv), "cv", "vector", p, lane = 0), 1e-5f)
        assertEquals(-0.6f, eval(listOf(cc, cv), "cv", "vector", p, lane = 1), 1e-5f)
        links = emptyList()
    }

    private fun part(nodes: List<GNode>, node: String, l: List<GLink>, p: Map<String, Float>, lane: Int, out: String = "vector"): Float {
        links = l
        return try { eval(nodes, node, out, p, lane = lane) } finally { links = emptyList() }
    }

    /** The parts of vector output [out] of [node], read by a Separate XYZ. */
    private fun parts(nodes: List<GNode>, node: String, l: List<GLink> = emptyList(), p: Map<String, Float> = emptyMap(), out: String = "vector"): List<Float> =
        listOf("x", "y", "z", "w").map { part(nodes + GNode("sep", "separate_xyz"), "sep", l + GLink(node, out, "sep", "vector"), p, 0, it) }

    private fun near(want: List<Float>, got: List<Float>) = want.indices.forEach { assertEquals("$want / $got", want[it], got[it], 1e-5f) }

    private val rgba = GNode("cc", "combine_color")
    private val color = mapOf("cc.r" to 0.2f, "cc.g" to 0.6f, "cc.b" to 0.9f, "cc.a" to 0.5f)

    @Test fun swizzleTakesAsManyValuesAsGoIn() {
        val sw = GNode("sw", ExtraNodes.SWIZZLE)
        val vec = GNode("v", "vector"); val v = mapOf("v.vector.x" to 2f, "v.vector.y" to 3f, "v.vector.z" to 4f, "v.vector.w" to 5f)
        val l = listOf(GLink("v", "vector", "sw", "in"))
        // 2 values unless more go in; a color has 4
        near(listOf(2f, 3f, 0f, 1f), parts(listOf(vec, sw), "sw", l, v))
        near(listOf(2f, 3f, 4f, 1f), parts(listOf(vec.copy(ints = mapOf("v3:vector" to true)), sw), "sw", l, v))
        near(listOf(2f, 3f, 4f, 5f), parts(listOf(vec.copy(ints = mapOf("v4:vector" to true)), sw), "sw", l, v))
        near(listOf(0.2f, 0.6f, 0.9f, 0.5f), parts(listOf(rgba, sw), "sw", listOf(GLink("cc", "color", "sw", "in")), color))
        // any order, set to 3
        near(listOf(4f, 2f, 1f, 1f), parts(listOf(vec.copy(ints = mapOf("v4:vector" to true)), sw), "sw", l, v + mapOf("sw.size" to 2f, "sw.x" to 2f, "sw.y" to 0f, "sw.z" to 9f)))
        // through a joint, and round in a loop: no crash
        val j = GNode("j", NodeLib.REROUTE)
        near(listOf(0.2f, 0.6f, 0.9f, 0.5f), parts(listOf(rgba, j, sw), "sw", listOf(GLink("cc", "color", "j", "in"), GLink("j", "out", "sw", "in")), color))
        parts(listOf(sw, GNode("m", MathStack.VTYPE)), "sw", listOf(GLink("sw", "vector", "m", "a"), GLink("m", "vector", "sw", "in")))
    }

    @Test fun colorsGoStraightIntoVectors() {
        val m = GNode("m", MathStack.VTYPE); val l = listOf(GLink("cc", "color", "m", "a"))
        val p = color + mapOf("m.op" to 2f, "m.b.x" to 2f, "m.b.y" to 2f, "m.b.z" to 2f, "m.b.w" to 2f)
        // red, green, blue; the alpha only when the input is set to 4 values, and changed only by a value with a W
        near(listOf(0.4f, 1.2f, 1.8f, 1f), parts(listOf(rgba, m), "m", l, p))
        near(listOf(0.4f, 1.2f, 1.8f, 0.5f), parts(listOf(rgba, m.copy(ints = mapOf("v4:a" to true))), "m", l, p))
        near(listOf(0.4f, 1.2f, 1.8f, 1f), parts(listOf(rgba, m.copy(ints = mapOf("v4:a" to true, "v4:b" to true))), "m", l, p))
    }

    @Test fun fourValuesInVectorMath() {
        val m = GNode("m", MathStack.VTYPE, ints = mapOf("v4:a" to true, "v4:b" to true))
        val p = listOf("x", "y", "z", "w").flatMapIndexed { i, k -> listOf("m.a.$k" to i + 1f, "m.b.$k" to 2f) }.toMap()
        fun op(i: Int, n: GNode = m) = parts(listOf(n), "m", p = p + ("m.op" to i.toFloat()))
        near(listOf(3f, 4f, 5f, 6f), op(0))
        near(List(4) { 20f }, op(8)); near(List(4) { kotlin.math.sqrt(30f) }, op(10))
        near(listOf(1f, 2f, 3f, 4f).map { it / kotlin.math.sqrt(30f) }, op(12))
        // without: as ever, W is 1
        near(listOf(3f, 4f, 5f, 1f), op(0, GNode("m", MathStack.VTYPE))); near(List(3) { 12f } + 1f, op(8, GNode("m", MathStack.VTYPE)))
        // as one operation of a stack
        near(listOf(3f, 4f, 5f, 6f), op(0, m.copy(steps = listOf(""))))
    }

    @Test fun fourValuesAsAColorKeepTheirAlpha() {
        val v = GNode("v", "combine_xyz"); val c = GNode("c", "separate_color"); val l = listOf(GLink("v", "vector", "c", "color"))
        val p = mapOf("v.x" to 0.3f, "v.w" to 0.4f)
        assertEquals(1f, part(listOf(v, c), "c", l, p, 0, "a"), 1e-5f)
        assertEquals(0.4f, part(listOf(v, c), "c", l, p + ("v.size" to 2f), 0, "a"), 1e-5f)
    }

    @Test fun curveFollowsItsPoints() {
        val n = GNode("c", FloatCurve.TYPE)
        // linear through (0,0) (1,1): the value as it is
        assertEquals(0.3f, eval(listOf(n), "c", "value", mapOf("c.value" to 0.3f, "c.interp" to 0f)), 1e-5f)
        // a third point (0.5, 1) given first: sorted, 0.25 → halfway up to 1
        val p = mapOf("c.n" to 3f, "c.interp" to 0f, "c.px0" to 0.5f, "c.py0" to 1f, "c.px1" to 0f, "c.py1" to 0f, "c.px2" to 1f, "c.py2" to 0f, "c.value" to 0.25f)
        assertEquals(0.5f, eval(listOf(n), "c", "value", p), 1e-5f)
        // Factor 0: the value comes through
        assertEquals(0.25f, eval(listOf(n), "c", "value", p + ("c.fac" to 0f)), 1e-5f)
    }

    @Test fun transformMatrixAppliesAndInverts() {
        // the motion: turn 90° and move by (2, 0): (1, 0) → (2, 1)
        val mo = floatArrayOf(0f, -1f, 2f, 1f, 0f, 0f)
        val nodes = listOf(GNode("s", MotionNodes.STACK), GNode("v", "combine_xyz"), GNode("t", MotionNodes.TRANSFORM, 200f, 0f))
        links = listOf(GLink("s", "matrix", "t", "matrix"), GLink("v", "vector", "t", "vector"))
        val p = mapOf("v.x" to 1f, "v.y" to 0f)
        assertEquals(2f, eval(nodes, "t", "vector", p, mo, 0), 1e-5f)
        assertEquals(1f, eval(nodes, "t", "vector", p, mo, 1), 1e-5f)
        // inverted: (2, 1) back to (1, 0)
        val q = mapOf("v.x" to 2f, "v.y" to 1f, "t.invert" to 1f)
        assertEquals(1f, eval(nodes, "t", "vector", q, mo, 0), 1e-5f)
        assertEquals(0f, eval(nodes, "t", "vector", q, mo, 1), 1e-5f)
        links = emptyList()
    }

    @Test fun compareAndBooleanMath() {
        fun cmp(mode: Int, a: Float, b: Float) = eval(listOf(GNode("c", "compare")), "c", "result", mapOf("c.mode" to mode.toFloat(), "c.a" to a, "c.b" to b))
        assertEquals(1f, cmp(0, 1f, 2f), 0f)
        assertEquals(0f, cmp(2, 1f, 2f), 0f)
        assertEquals(1f, cmp(1, 2f, 2f), 0f)
        assertEquals(1f, cmp(4, 2f, 2.0005f), 0f)
        fun bool(op: Int, a: Float, b: Float) = eval(listOf(GNode("b", "boolean_math")), "b", "result", mapOf("b.op" to op.toFloat(), "b.a" to a, "b.b" to b))
        assertEquals(0f, bool(0, 1f, 0f), 0f)
        assertEquals(1f, bool(1, 1f, 0f), 0f)
        assertEquals(1f, bool(5, 1f, 0f), 0f)
        assertEquals(0f, bool(7, 1f, 0f), 0f)
    }
}
