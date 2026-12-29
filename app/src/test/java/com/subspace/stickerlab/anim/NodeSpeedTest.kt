package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.DraftPreview
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shortcuts of the Node effect's renderer draw exactly what the long way draws. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NodeSpeedTest {
    private fun fx(g: NodeGraph, params: Map<String, Float> = emptyMap()) = Effect.create(EffectType.NODE_FX).copy(id = "m", graph = g, params = params)

    private fun picture(size: Int) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { b ->
        val s = size / 64f
        Canvas(b).apply {
            drawCircle(32f * s, 34f * s, 22f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED })
            drawRect(20f * s, 30f * s, 40f * s, 36f * s, Paint().apply { color = 0x880000FF.toInt() })
        }
    }

    private fun ctx(size: Int, t: Float = 0.3f): EffectContext {
        val s = size / 64f
        return EffectContext(size, size, t, 44f * s, BitmapLayer(picture(size)), PointF(32f * s, 34f * s), 22f * s, RectF(10f * s, 12f * s, 54f * s, 56f * s))
    }

    private fun render(m: Effect, size: Int = 64): IntArray {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(listOf(m), ctx(size)).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** Element → Blur → (its image turned by [turn]) → Output, a noise mixed in. */
    private fun chain(type: String = "bright_contrast", n: Int = 4) = NodeGraph(
        nodes = listOf(GNode("e", "element"), GNode("b", "blur"), GNode("z", "noise")) + (0 until n).map { GNode("r$it", type) } + GNode("o", NodeLib.OUTPUT),
        links = listOf(GLink("e", "image", "b", "image"), GLink("b", NodeLib.def("blur")!!.outs.first { it.type == ST.COLOR || it.type == ST.IMAGE }.key, "r0", "color"), GLink("z", "fac", "r0", "bright")) +
            (1 until n).map { GLink("r${it - 1}", "color", "r$it", "color") } + GLink("r${n - 1}", "color", "o", "color"),
    )

    @Test fun severalCoresDrawTheSame() {
        val m = fx(chain())
        val many = render(m, 256)
        NodeCpu.parallel = false
        try { assertArrayEquals(render(m, 256), many) } finally { NodeCpu.parallel = true }
    }

    @Test fun theElementCopiedIsTheElementSampled() {
        // see-through pixels too: the picture has half clear and antialiased ones
        val g = NodeGraph(listOf(GNode("e", "element"), GNode("c", "bright_contrast"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "color", "c", "color"), GLink("c", "color", "o", "color")))
        for (m in listOf(fx(g), fx(g, mapOf("c.bright" to 0.2f)), fx(chain()))) {
            val copied = render(m, 256)
            NodeCpu.texels = false
            try { assertArrayEquals(render(m, 256), copied) } finally { NodeCpu.texels = true }
        }
    }

    @Test fun allNodesInOneRunLookAsOnTheirOwn() {
        val g = chain()
        val ids = g.nodes.map { it.id }
        val v = NodeViews("m", ids)
        for (id in ids) {
            val m = fx(g.copy(view = if (id == "o") null else id))
            val alone = render(m)
            assertArrayEquals(id, alone, NodeViews.around(v) { render(m) })
        }
        assertEquals(1, v.runs)
    }

    /** The same for every node there is, its inputs fed from the element. */
    @Test fun everyNodeLooksTheSameInOneRun() {
        var seen = 0
        for (def in NodeLib.all) {
            if (def.outs.isEmpty() || def.id == ExtraNodes.REPEAT) continue
            val ins = def.ins.filter { it.type == ST.IMAGE || it.type == ST.COLOR }
            val g = NodeGraph(
                nodes = listOf(GNode("e", "element"), GNode("n", def.id), GNode("o", NodeLib.OUTPUT)),
                links = ins.map { GLink("e", if (it.type == ST.IMAGE) "image" else "color", "n", it.key) } + GLink("n", def.outs.first().key, "o", "color"),
            )
            val v = NodeViews("m", listOf("e", "n", "o"))
            for (id in listOf("e", "n", "o")) {
                val m = fx(g.copy(view = if (id == "o") null else id))
                assertArrayEquals("${def.id}/$id", render(m), NodeViews.around(v) { render(m) })
            }
            seen += v.runs
        }
        assertTrue("$seen graphs in one run", seen > 40)
    }

    @Test fun aChangedValueIsRunAgain() {
        val g = chain().copy(view = "r1")
        val v = NodeViews("m", listOf("r1"))
        val a = fx(g); val b = fx(g, mapOf("r0.contrast" to 0.7f))
        NodeViews.around(v) { render(a) }
        assertArrayEquals(render(b), NodeViews.around(v) { render(b) })
        assertEquals(2, v.runs)
    }

    /** A Repeat node's index moves a sampling point behind a blur that is the same in every pass. */
    @Test fun repeatRedrawsOnlyWhatFollowsTheIndex() {
        val blurOut = NodeLib.def("blur")!!.outs.first { it.type == ST.COLOR || it.type == ST.IMAGE }.key
        fun g(second: Boolean) = NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("p", ExtraNodes.REPEAT), GNode("b", "blur"), GNode("c", "bright_contrast"), GNode("b2", "blur"), GNode("o", NodeLib.OUTPUT)),
            links = listOf(GLink("e", "image", "b", "image"), GLink("b", blurOut, "c", "color"), GLink("p", "fraction", "c", "bright")) +
                if (second) listOf(GLink("c", "color", "b2", "image"), GLink("b2", blurOut, "o", "color")) else listOf(GLink("c", "color", "o", "color")),
        )
        val one = NodePlans.of(g(false), fx(g(false)))
        assertTrue(one.stages.isNotEmpty())
        assertTrue(one.perPass.none { it })
        val m = fx(g(true), mapOf("p.count" to 4f))
        val plan = NodePlans.of(m.graph!!, m)
        assertTrue(plan.perPass.any { it } && !plan.perPass.all { it })

        // pass by pass with nothing kept from the pass before
        val size = 64
        val fx = EffectRenderer(size, size); val cx = ctx(size)
        fun passes(fresh: Boolean): List<IntArray> {
            var env = NodeEnv(fx, m, cx)
            return (0 until 4).map { k ->
                if (fresh) env = NodeEnv(fx, m, cx)
                env.iter = k.toFloat(); env.iters = 4f
                val vals = FloatArray(plan.ir.size)
                plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(plan.ir.size))
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                NodeCpu.run(fx, plan, env, vals, Canvas(out))
                IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
            }
        }
        val fresh = passes(true); val kept = passes(false)
        for (k in 0 until 4) assertArrayEquals("pass $k", fresh[k], kept[k])
        assertFalse(fresh[0].contentEquals(fresh[3]))
    }

    /** Distortion 0 leaves its noise out of the plan; it is back as soon as it is not 0 or has a wire. */
    @Test fun noDistortionIsNotComputed() {
        for (type in listOf("noise", "wave")) {
            val g = NodeGraph(listOf(GNode("n", type), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", "fac", "o", "color")))
            val wired = NodeGraph(g.nodes + GNode("v", "value"), g.links + GLink("v", "value", "n", "distort"))
            val off = fx(g); val on = fx(g, mapOf("n.distort" to 0.8f)); val wire = fx(wired, mapOf("v.value" to 0f))
            val noise = { m: Effect -> NodePlans.of(m.graph!!, m).ir.let { ir -> (0 until ir.size).count { ir.ops[it] == Op.VNOISE } } }
            assertTrue(type, noise(off) < noise(on))
            assertEquals(type, noise(on), noise(wire))
            assertArrayEquals(type, render(wire), render(off))
            assertFalse(type, render(on).contentEquals(render(off)))
        }
    }

    @Test fun drivenDocumentsAreMadeOnce() {
        val doc = AnimDoc(elements = listOf(Element(id = "a", image = "a.png")), drivers = listOf(ValueDriver(path = Props.transform("a", "size"))))
        val a = Drivers.apply(doc, 0.25f)
        assertTrue(a.drivers.isEmpty())
        assertSame(a, Drivers.apply(doc, 0.25f))
        val other = doc.copy(elements = listOf(Element(id = "b", image = "b.png")))
        assertEquals("b", Drivers.apply(other, 0.25f).elements[0].id)
        assertEquals("a", Drivers.apply(doc, 0.25f).elements[0].id)
    }

    @Test fun draftPreviewOnlyLowersWhatIsHigher() {
        val blur = Effect.create(EffectType.MOTION_BLUR)
        val few = blur.copy(params = blur.params + ("samples" to 3f))
        val stack = fx(NodeGraph(nodes = listOf(GNode("s", NodeLib.EFFECTS, mods = listOf(blur.copy(params = blur.params + ("samples" to 12f)))), GNode("o", NodeLib.OUTPUT))))
        val doc = AnimDoc(elements = listOf(Element(id = "a", image = "a.png", mods = listOf(blur.copy(params = blur.params + ("samples" to 12f)), few, stack))))
        val d = DraftPreview.of(doc).elements[0].mods
        assertEquals(DraftPreview.BLUR_SAMPLES, d[0].i("samples"))
        assertSame(few, d[1])
        assertEquals(DraftPreview.STACK_LEVELS, NodePlans.prop(d[2], "s", EffectDrives.LEVELS))
        assertNotEquals(DraftPreview.STACK_LEVELS, NodePlans.prop(stack, "s", EffectDrives.LEVELS))
        assertEquals(DraftPreview.BLUR_SAMPLES, d[2].graph!!.node("s")!!.mods[0].i("samples"))
        // nothing to lower: the same document, so nothing kept for it is lost
        val plain = AnimDoc(elements = listOf(Element(id = "a", image = "a.png", mods = listOf(few))))
        assertSame(plain, DraftPreview.of(plain))
    }
}
