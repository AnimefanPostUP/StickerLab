package com.subspace.stickerlab.anim

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.CurveShapes
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.ui.editor.curveAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Joint handles, falloffs and closed loops in all three curves. */
class CurveShapesTest {
    private val pts = listOf(CurvePoint(0.3f, 0.6f), CurvePoint(0.7f, 0.8f))

    @Test fun speedCurve() {
        val auto = TimeCurve(pts)
        assertEquals(auto.eval(0.5f), TimeCurve(pts, falloff = CurveShapes.SMOOTH).eval(0.5f), 1e-6f)
        for (type in 1..3) assertNotEquals("$type", auto.eval(0.5f), TimeCurve(pts.map { it.copy(type = type) }).eval(0.5f), 1e-4f)
        assertEquals("a step holds", 0.6f, TimeCurve(pts.map { it.copy(type = CurveShapes.STEP) }).eval(0.69f), 1e-6f)
        for (f in CurveShapes.FALLOFFS.indices) {
            val c = TimeCurve(falloff = f)
            assertEquals("$f", 0f, c.eval(0f), 1e-6f); assertEquals("$f", 1f, c.eval(1f), 1e-6f)
            if (f > 1) assertNotEquals("$f", 0.25f, c.eval(0.25f), 1e-3f)
        }
        // closed: the same speed going out as coming in
        val loop = TimeCurve(pts, loop = true)
        fun speed(c: TimeCurve, a: Float) = (c.eval(a + 0.001f) - c.eval(a)) / 0.001f
        assertEquals(speed(loop, 0f), speed(loop, 0.999f), 0.05f)
        assertNotEquals(speed(auto, 0f), speed(auto, 0.999f), 0.2f)
    }

    @Test fun valueCurve() {
        val v = listOf(CurvePoint(0.2f, 0.1f), CurvePoint(0.6f, 0.9f))
        for (s in CurveShape.entries) assertEquals("$s", 0.1f, ValueDriver.eval(v, s, 0.2f), 1e-4f)
        assertEquals("open: held before the first", 0.1f, ValueDriver.eval(v, CurveShape.SMOOTH, 0.05f, loop = false), 1e-6f)
        assertEquals("open: held after the last", 0.9f, ValueDriver.eval(v, CurveShape.SMOOTH, 0.9f, loop = false), 1e-6f)
        assertNotEquals(0.9f, ValueDriver.eval(v, CurveShape.SMOOTH, 0.9f), 1e-3f)
        assertEquals(0.1f, ValueDriver.eval(v.map { it.copy(type = CurveShapes.STEP) }, CurveShape.SMOOTH, 0.5f), 1e-6f)
    }

    /** Each part may have a falloff of its own. */
    @Test fun partFalloffs() {
        val c = TimeCurve(listOf(CurvePoint(0.5f, 0.5f, fall = CurveShapes.CONSTANT)), falloff = CurveShapes.LINEAR, startFall = 2)
        assertEquals("ease in from the start", 0.125f, c.eval(0.25f), 1e-4f)
        assertEquals("constant after the joint", 0.5f, c.eval(0.75f), 1e-4f)
        assertEquals(0.5f, ValueDriver.eval(listOf(CurvePoint(0.2f, 0.5f, fall = CurveShapes.CONSTANT), CurvePoint(0.8f, 1f)), CurveShape.LINEAR, 0.5f), 1e-6f)
        // the node: part 0 eases in, part 1 is the node's own (linear)
        val inner = listOf(Offset(0f, 0f), Offset(0.5f, 0.5f), Offset(1f, 1f))
        val g = NodeGraph(listOf(GNode("n", FloatCurve.TYPE), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", "value", "o", "color")))
        for ((x, want) in listOf(0.25f to 0.125f, 0.75f to 0.75f)) {
            val params = mutableMapOf("n.n" to 3f, "n.interp" to 0f, "n.falls" to 3f, "n.value" to x)
            inner.forEachIndexed { i, o -> params["n.px$i"] = o.x; params["n.py$i"] = o.y }
            val m = VisualMod("m", ModType.NODE_FX, graph = g, params = params)
            val plan = NodePlans.of(g, m)
            val vals = FloatArray(plan.ir.size); val tup = arrayOfNulls<FloatArray>(plan.ir.size)
            plan.uniformPass(FloatArray(plan.ir.inputs.size) { i -> val src = plan.ir.inputs[i]; if (src is InSrc.Param) m.params[src.key] ?: src.def else 0f }, vals, tup)
            assertEquals(want, vals[plan.out.x], 1e-3f)
            assertEquals(want, curveAt(inner, x, 0, listOf(3 shl 2, 0, 0)), 1e-4f)
        }
    }

    /** The node works out what its editor draws. */
    @Test fun nodeCurveMatchesItsPicture() {
        val inner = listOf(Offset(0f, 0f), Offset(0.3f, 0.7f), Offset(0.6f, 0.4f), Offset(1f, 1f))
        val seen = HashSet<Int>()
        for (falloff in CurveShapes.FALLOFFS.indices) for (type in 0..3) for (loop in listOf(false, true)) {
            val types = listOf(0, type, type, 0)
            val params = mutableMapOf("n.n" to 4f, "n.interp" to falloff.toFloat(), "n.types" to types.foldIndexed(0) { i, a, t -> a or (t shl i * 2) }.toFloat(), "n.loop" to if (loop) 1f else 0f)
            inner.forEachIndexed { i, o -> params["n.px$i"] = o.x; params["n.py$i"] = o.y }
            for (x in listOf(0.1f, 0.45f, 0.83f)) {
                val g = NodeGraph(listOf(GNode("n", FloatCurve.TYPE), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", "value", "o", "color")))
                val m = VisualMod("m", ModType.NODE_FX, graph = g, params = params + ("n.value" to x))
                val plan = NodePlans.of(g, m)
                val vals = FloatArray(plan.ir.size); val tup = arrayOfNulls<FloatArray>(plan.ir.size)
                plan.uniformPass(FloatArray(plan.ir.inputs.size) { i -> val src = plan.ir.inputs[i]; if (src is InSrc.Param) m.params[src.key] ?: src.def else 0f }, vals, tup)
                val got = vals[plan.out.x]
                val want = curveAt(inner, x, falloff, types, loop)
                assertEquals("falloff $falloff type $type loop $loop x $x", want, got, 1e-3f)
                seen.add((got * 1000).toInt())
            }
        }
        assertEquals(true, seen.size > 20)
    }
}
