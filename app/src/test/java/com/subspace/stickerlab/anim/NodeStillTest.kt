package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Node effects that look the same all loop long share one kept layer ([NodePlans.still]), and
 * compiled graphs are found again without compiling ([NodePlans.of]).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NodeStillTest {
    private val sticker = Element(id = "a", image = "a.png")

    private fun fx(g: NodeGraph, params: Map<String, Float> = emptyMap()) = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params)
    private fun still(m: VisualMod) = FrameRenderer.still(sticker, listOf(m))

    /** Element → an Effect stack of [mods] → Output, with [more] nodes and links. */
    private fun stack(mods: List<VisualMod>, more: List<GNode> = emptyList(), links: List<GLink> = emptyList()) = NodeGraph(
        nodes = listOf(GNode("e", "element"), GNode("s", NodeLib.EFFECTS, mods = mods), GNode("o", NodeLib.OUTPUT)) + more,
        links = listOf(GLink("e", "image", "s", "image"), GLink("s", "image", "o", "color")) + links,
    )

    @Test fun graphWithoutTimeIsStill() = assertTrue(still(fx(NodeDefaults.graph)))

    @Test fun graphReadingTheTimeIsNot() {
        assertFalse(still(fx(NodeGraph(nodes = listOf(GNode("t", "time"), GNode("o", NodeLib.OUTPUT)), links = listOf(GLink("t", "time", "o", "color"))))))
    }

    @Test fun stackIsAsStillAsItsEffects() {
        val glow = VisualMod("g", ModType.GLOW, params = mapOf("speed" to 0f))
        assertTrue(still(fx(stack(listOf(glow)))))
        assertFalse(still(fx(stack(listOf(glow.copy(params = mapOf("speed" to 2f)))))))
        assertFalse(still(fx(stack(listOf(VisualMod("w", ModType.WAVE))))))
        // switched off: it does not count
        assertTrue(still(fx(stack(listOf(VisualMod("w", ModType.WAVE, on = false))))))
    }

    @Test fun drivenSpeedIsNotStill() {
        val glow = VisualMod("g", ModType.GLOW, params = mapOf("speed" to 0f))
        val g = stack(listOf(glow), listOf(GNode("v", "value")), listOf(GLink("v", "value", "s", EffectDrives.Drive("g", "speed").sock)))
        assertFalse(still(fx(g, mapOf("v.value" to 1f))))
    }

    /** Every node type that counts as still draws the same picture at different times of the loop. */
    @Test fun whatCountsAsStillDrawsTheSame() {
        val size = 64
        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(src).apply {
            drawCircle(32f, 34f, 22f, Paint().apply { color = Color.RED })
            drawRect(20f, 30f, 40f, 36f, Paint().apply { color = Color.BLUE })
        }
        fun render(m: VisualMod, t: Float): IntArray {
            val ctx = ModContext(size, size, t, 44f, BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(32f, 34f), 22f, RectF(10f, 12f, 54f, 56f))
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            ModRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
            return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
        }
        var stills = 0
        for (def in NodeLib.all) for (o in def.outs) {
            if (o.type == ST.MATRIX) continue
            val ins = def.ins.filter { it.type == ST.IMAGE || it.type == ST.COLOR }
            val m = fx(NodeGraph(
                nodes = listOf(GNode("e", "element"), GNode("n", def.id), GNode("o", NodeLib.OUTPUT)),
                links = ins.map { GLink("e", if (it.type == ST.IMAGE) "image" else "color", "n", it.key) } + GLink("n", o.key, "o", "color"),
            ))
            if (!still(m)) continue
            stills++
            assertArrayEquals("${def.id}.${o.key}", render(m, 0f), render(m, 0.37f))
        }
        assertTrue("$stills still outputs", stills > 40)
    }

    @Test fun plansAreFoundAgain() {
        val g = stack(emptyList())
        val m = fx(g)
        val plan = NodePlans.of(g, m)
        assertSame(plan, NodePlans.of(g, m))
        // values and node places are not part of the plan
        assertSame(plan, NodePlans.of(g, m.copy(params = mapOf("o.fac" to 0.3f))))
        val moved = g.copy(nodes = g.nodes.map { it.copy(x = it.x + 50f) })
        assertSame(plan, NodePlans.of(moved, m.copy(graph = moved)))
        // the structure is
        val cut = g.copy(links = g.links.drop(1))
        assertNotSame(plan, NodePlans.of(cut, m.copy(graph = cut)))
        // what is kept with a graph is not part of it
        assertTrue(g == g.copy())
    }

    @Test fun settingsMakeAnotherPlanAndTheOldOneComesBack() {
        val def = NodeLib.all.first { d -> d.props.any { it.options.size > 1 } && d.outs.any { it.type != ST.MATRIX } }
        val p = def.props.first { it.options.size > 1 }
        val g = NodeGraph(listOf(GNode("n", def.id), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", def.outs.first { it.type != ST.MATRIX }.key, "o", "color")))
        fun at(v: Int) = NodePlans.of(g, fx(g, mapOf(NodeGraph.key("n", p.key) to v.toFloat())))
        val a = at(0); val b = at(1)
        assertNotSame(a, b)
        assertSame(a, at(0))
        assertSame(b, at(1))
    }

    @Test fun aBigGraphsPreviewsStayCompiled() {
        // one plan per previewed node, as the editor's node pictures make them
        val n = 60
        val g = NodeGraph(
            nodes = listOf(GNode("e", "element")) + (0 until n).map { GNode("r$it", "bright_contrast") } + GNode("o", NodeLib.OUTPUT),
            links = (0 until n).map { GLink(if (it == 0) "e" else "r${it - 1}", "color", "r$it", "color") } + GLink("r${n - 1}", "color", "o", "color"),
        )
        val views = (0 until n).map { g.copy(view = "r$it") }
        val first = views.map { NodePlans.of(it, fx(it)) }
        // new graph objects of the same structure: found in the cache, not by the graph's own note
        views.forEachIndexed { i, v -> val c = v.copy(); assertSame(first[i], NodePlans.of(c, fx(c))) }
    }
}
