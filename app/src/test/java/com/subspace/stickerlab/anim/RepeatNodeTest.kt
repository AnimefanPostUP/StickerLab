package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Repeat node: its count reaches the plan, its Index / Fraction follow the pass. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepeatNodeTest {
    private val g = NodeGraph(
        nodes = listOf(GNode("r", ExtraNodes.REPEAT), GNode("o", NodeLib.OUTPUT, 400f, 0f)),
        links = listOf(GLink("r", "fraction", "o", "color")),
    )
    private val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = mapOf("r.count" to 5f))
    private val plan = NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) }

    private fun pass(iter: Float, iters: Float): FloatArray {
        val ins = FloatArray(plan.ir.inputs.size) { i ->
            when (val s = plan.ir.inputs[i]) {
                is InSrc.Param -> m.params[s.key] ?: s.def
                is InSrc.Builtin -> when (s.b) { NodeBuiltin.ITER -> iter; NodeBuiltin.ITERS -> iters; else -> 0f }
                else -> 0f
            }
        }
        val vals = FloatArray(plan.ir.size)
        plan.uniformPass(ins, vals, arrayOfNulls(plan.ir.size))
        return vals
    }

    @Test fun countAndFraction() {
        assertTrue(plan.repeat >= 0)
        assertEquals(5f, pass(0f, 1f)[plan.repeat], 0f)
        assertEquals(0f, pass(0f, 5f)[plan.out.x], 1e-6f)
        assertEquals(0.5f, pass(2f, 5f)[plan.out.x], 1e-6f)
        assertEquals(1f, pass(4f, 5f)[plan.out.x], 1e-6f)
    }

    @Test fun noRepeatNodeDrawsOnce() {
        val g2 = NodeGraph(nodes = listOf(GNode("o", NodeLib.OUTPUT)))
        assertEquals(-1, NodeCompiler.compile(g2) { _, _ -> 0 }.repeat)
    }
}
