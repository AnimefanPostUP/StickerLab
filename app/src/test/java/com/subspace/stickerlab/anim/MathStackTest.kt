package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.ui.editor.MathStackEdit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Math node as a stack of operations. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MathStackTest {
    private fun eval(n: GNode, params: Map<String, Float>): Float {
        val g = NodeGraph(nodes = listOf(n, GNode("o", NodeLib.OUTPUT, 200f, 0f)), links = listOf(GLink(n.id, "value", "o", "color")))
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params)
        val plan = NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) }
        val ins = FloatArray(plan.ir.inputs.size) { i -> (plan.ir.inputs[i] as? InSrc.Param)?.let { params[it.key] ?: it.def } ?: 0f }
        val vals = FloatArray(plan.ir.size)
        plan.uniformPass(ins, vals, arrayOfNulls(plan.ir.size))
        return vals[plan.out.x]
    }

    @Test fun oneOperationReadsAsBefore() {
        assertEquals(5f, eval(GNode("m", "math"), mapOf("m.a" to 2f, "m.b" to 3f)), 1e-5f)
    }

    @Test fun operationsRunInOrder() {
        val n = GNode("m", "math", steps = listOf("", "s1"))
        // (2 + 3) × 4
        assertEquals(20f, eval(n, mapOf("m.a" to 2f, "m.b" to 3f, "m.op~s1" to 2f, "m.b~s1" to 4f)), 1e-5f)
        // turned around: 2 × 4 + 3
        assertEquals(11f, eval(n.copy(steps = listOf("s1", "")), mapOf("m.a" to 2f, "m.b" to 3f, "m.op~s1" to 2f, "m.b~s1" to 4f)), 1e-5f)
        // the second one off: 2 + 3
        assertEquals(5f, eval(n, mapOf("m.a" to 2f, "m.b" to 3f, "m.op~s1" to 2f, "m.b~s1" to 4f, "m.off~s1" to 1f)), 1e-5f)
    }

    @Test fun duplicateAndDeleteKeepValues() {
        val n = GNode("m", "math")
        val g = NodeGraph(nodes = listOf(n))
        val m0 = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = mapOf("m.op" to 2f, "m.b" to 4f))
        val m1 = MathStackEdit.duplicate(m0, g, n, "")
        val n1 = m1.graph!!.node("m")!!
        assertEquals(listOf("", "s1"), n1.steps)
        assertEquals(4f, m1.params["m.b~s1"])
        val m2 = MathStackEdit.delete(m1, m1.graph!!, n1, "")
        assertEquals(listOf("s1"), m2.graph!!.node("m")!!.steps)
        assertEquals(null, m2.params["m.b"])
        // a ×4 stack of one: 3 × 4
        assertEquals(12f, eval(m2.graph!!.node("m")!!, m2.params + ("m.a" to 3f)), 1e-5f)
    }
}
