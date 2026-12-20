package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Time node's settings: ping-pong, the range, smaller by a divisor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeTimeTest {
    /** The Time node's value at loop time [t] with settings [props], read where it goes into the Output. */
    private fun time(t: Float, props: Map<String, Int> = emptyMap()): Float {
        val g = NodeGraph(
            nodes = listOf(GNode("t", "time"), GNode("o", NodeLib.OUTPUT, 200f, 0f)),
            links = listOf(GLink("t", "time", "o", "color")),
        )
        val plan = NodeCompiler.compile(g) { node, k -> if (node == "t") props[k] ?: NodeLib.def("time")!!.prop(k)!!.def else 0 }
        val ins = FloatArray(plan.ir.inputs.size) { i -> (plan.ir.inputs[i] as? InSrc.Builtin)?.takeIf { it.b == NodeBuiltin.TIME }?.let { t } ?: 0f }
        val vals = FloatArray(plan.ir.size)
        plan.uniformPass(ins, vals, arrayOfNulls(plan.ir.size))
        return vals[plan.out.x]
    }

    @Test fun plainTimeIsUnchanged() {
        assertEquals(0.25f, time(0.25f), 1e-5f)
    }

    @Test fun pingPongRangeAndDivisor() {
        assertEquals(0.5f, time(0.25f, mapOf("pingpong" to 1)), 1e-5f)
        assertEquals(0.5f, time(0.75f, mapOf("pingpong" to 1)), 1e-5f)
        assertEquals(-0.5f, time(0.25f, mapOf("range" to 1)), 1e-5f)
        assertEquals(0.0625f, time(0.25f, mapOf("div" to 4)), 1e-5f)
        // all three: 0.25 → ping-pong 0.5 → −1..1: 0 → ÷2: 0; 1.0 → 0 → −1 → −0.5
        assertEquals(0f, time(0.25f, mapOf("pingpong" to 1, "range" to 1, "div" to 2)), 1e-5f)
        assertEquals(-0.5f, time(1f, mapOf("pingpong" to 1, "range" to 1, "div" to 2)), 1e-5f)
    }
}
