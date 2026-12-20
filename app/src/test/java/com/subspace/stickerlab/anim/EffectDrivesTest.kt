package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Driven effect values of an Effect stack node: sockets, stack runs per level, the values set. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EffectDrivesTest {
    private val fx = VisualMod(id = "fx1", type = ModType.PIXELATE)
    private val p = fx.spec.params.first { EffectDrives.drivable(it) }
    private val d = EffectDrives.Drive(fx.id, p.key)

    private fun graph(src: GNode?, levels: Float = 3f): Pair<NodeGraph, VisualMod> {
        val stack = GNode("s", NodeLib.EFFECTS, mods = listOf(fx), drive = listOf(d.id))
        val nodes = listOfNotNull(src, stack, GNode("o", NodeLib.OUTPUT, 400f, 0f))
        val links = listOfNotNull(src?.let { GLink(it.id, if (it.type == "value") "value" else "fac", "s", d.sock) }, GLink("s", "image", "o", "color"))
        val g = NodeGraph(nodes = nodes, links = links)
        val m = VisualMod.create(ModType.NODE_FX).copy(
            graph = g,
            params = mapOf(NodeGraph.key("s", d.to) to p.max, NodeGraph.key("s", EffectDrives.LEVELS) to levels, "v.value" to 0.5f),
        )
        return g to m
    }

    private fun plan(g: NodeGraph, m: VisualMod) = NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) }

    private fun vals(plan: NodePlan, m: VisualMod): FloatArray {
        val ins = FloatArray(plan.ir.inputs.size) { i -> (plan.ir.inputs[i] as? InSrc.Param)?.let { m.params[it.key] ?: it.def } ?: 0f }
        val v = FloatArray(plan.ir.size)
        plan.uniformPass(ins, v, arrayOfNulls(plan.ir.size))
        return v
    }

    @Test fun socketsShowOnTheNode() {
        val def = NodeLib.of(graph(null).first.node("s")!!)!!
        assertNotNull(def.input(d.sock))
        assertTrue(def.input(d.to)!!.hidden)
        assertNotNull(def.prop(EffectDrives.LEVELS))
    }

    @Test fun sameEverywhereIsOneRunWithTheValueSet() {
        val (g, m) = graph(GNode("v", "value"))
        val plan = plan(g, m)
        val runs = plan.stages.filterIsInstance<NodeStage.Stack>()
        assertEquals(1, runs.size)
        val mods = EffectDrives.apply(m, "s", listOf(fx), runs[0].ov, vals(plan, m))
        val want = fx.p(p.key) + (p.max - fx.p(p.key)) * 0.5f
        assertEquals(if (p.kind == com.subspace.stickerlab.data.ParamKind.INT) Math.round(want).toFloat() else want, mods[0].p(p.key), 1e-4f)
    }

    @Test fun perPixelRunsEachLevelAndBlends() {
        val (g, m) = graph(GNode("n", "noise"), levels = 4f)
        val plan = plan(g, m)
        assertTrue(plan.errors.toString(), plan.errors.isEmpty())
        val runs = plan.stages.filterIsInstance<NodeStage.Stack>()
        assertEquals(4, runs.size)
        // the levels go from the effect's own value (0) to the "to" value (1)
        val v = vals(plan, m)
        val ts = runs.map { v[it.ov.single().t] }
        listOf(0f, 1f / 3f, 2f / 3f, 1f).forEachIndexed { i, t -> assertEquals(t, ts[i], 1e-5f) }
        assertTrue(plan.stages.last() is NodeStage.Field)
    }

    @Test fun noDrivesIsThePlainStack() {
        val g = NodeGraph(nodes = listOf(GNode("s", NodeLib.EFFECTS, mods = listOf(fx)), GNode("o", NodeLib.OUTPUT)), links = listOf(GLink("s", "image", "o", "color")))
        val plan = NodeCompiler.compile(g) { _, _ -> 0 }
        assertEquals(1, plan.stages.size)
        assertTrue((plan.stages[0] as NodeStage.Stack).ov.isEmpty())
    }
}
