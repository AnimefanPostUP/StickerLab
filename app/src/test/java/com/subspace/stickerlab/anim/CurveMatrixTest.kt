package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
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
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params)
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
