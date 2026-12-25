package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.anim.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every operation of a Math stack and every effect of an Effect stack has an output of its own. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ItemOutsTest {
    private val add = 0f
    private val mul = NodeLib2.MATH.indexOf("Multiply").toFloat()

    /** 1 + 2, × 4, + 5. */
    private fun math(link: String) = VisualMod.create(ModType.NODE_FX).copy(id = "m", blend = ModBlend.REPLACE,
        graph = NodeGraph(listOf(GNode("n", "math", steps = listOf("", "s1", "s2")), GNode("x", "math"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", link, "x", "a"))),
        params = mapOf("n.a" to 1f, "n.op" to add, "n.b" to 2f, "n.op~s1" to mul, "n.b~s1" to 4f, "n.op~s2" to add, "n.b~s2" to 5f, "x.op" to add, "x.b" to 0f))

    private fun outs(m: VisualMod, node: String) = NodeRanges.outputs({ null }, AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m)))), "a", "m", node)

    @Test fun aMathStacksOperations() {
        assertEquals(mapOf("value" to "17", NodeLib.itemOut("") to "3", NodeLib.itemOut("s1") to "12", NodeLib.itemOut("s2") to "17"), outs(math("value"), "n"))
        assertEquals("a wire from the second one", "12", outs(math(NodeLib.itemOut("s1")), "x")["value"])
        // level with its bar, on the right edge; the box at the top is only the node's own output's
        val lay = NodeLayout.of(math("value").graph!!.node("n")!!) { _, _ -> 0 }
        assertEquals(1, lay.boxOuts.size)
        val row = lay.mrows.first { it.step == "s1" && it.key == null }
        assertEquals(row.top + row.h / 2, lay.outPos(NodeLib.itemOut("s1"))!!.y, 0.01f)
        assertEquals(lay.w, lay.outPos(NodeLib.itemOut("s1"))!!.x, 0.01f)
    }

    @Test fun theWiresFollowTheirOperation() {
        val m = math(NodeLib.itemOut("s1")); val g = m.graph!!
        assertTrue("deleted: its wire too", MathStackEdit.delete(m, g, g.node("n")!!, "s1").graph!!.links.isEmpty())
        assertEquals("another one deleted", g.links, MathStackEdit.delete(m, g, g.node("n")!!, "s2").graph!!.links)
        val moved = MathStackEdit.moveAcross(m.copy(graph = g.copy(links = emptyList(), nodes = g.nodes)), g.copy(links = listOf(GLink("n", NodeLib.itemOut("s1"), "o", "alpha"))), "n", "s1", "x", 1)!!.graph!!
        val l = moved.links.single()
        assertTrue("moved: $l", l.from == "x" && NodeLib.outItem(l.out) in MathStack.steps(moved.node("x")!!))
        // down to the first operation alone: the node's output, the same value
        val g1 = m.copy(graph = g.copy(links = listOf(GLink("n", NodeLib.itemOut(""), "x", "a")))).let { a -> MathStackEdit.delete(a, a.graph!!, a.graph!!.node("n")!!, "s1") }.let { a -> MathStackEdit.delete(a, a.graph!!, a.graph!!.node("n")!!, "s2") }.graph!!
        assertEquals("value", g1.links.single().out)
    }

    private fun solid(id: String, c: Long) = VisualMod.create(ModType.BACKGROUND).let {
        it.copy(id = id, blend = ModBlend.OVER, params = it.params + ("style" to BgStyles.styles.indexOfFirst { s -> s.name == "Solid" }.toFloat()), colors = mapOf("c1" to c.toInt()))
    }

    @Test fun thePictureAfterEachEffect() {
        val st = GNode("s", NodeLib.EFFECTS, mods = listOf(solid("f1", 0xFF2040E0), solid("f2", 0xFF20C040)))
        fun pixel(gpu: Boolean, out: String): Int {
            val m = VisualMod.create(ModType.NODE_FX).copy(id = "m", blend = ModBlend.REPLACE, graph = NodeGraph(listOf(st, GNode("o", NodeLib.OUTPUT)), listOf(GLink("s", out, "o", "color"))))
            val b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            FrameRenderer(64, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m)))), 0f, b, cameraView = true)
            return b.getPixel(32, 32)
        }
        for (gpu in listOf(false, true)) {
            assertTrue("gpu $gpu first", Color.blue(pixel(gpu, NodeLib.itemOut("f1"))) > 200)
            assertTrue("gpu $gpu second", Color.green(pixel(gpu, NodeLib.itemOut("f2"))) > 170)
            assertEquals("gpu $gpu all", pixel(gpu, "image"), pixel(gpu, NodeLib.itemOut("f2")))
        }
        // moved to another stack: its wire goes along
        val g = NodeGraph(listOf(st, GNode("t", NodeLib.EFFECTS), GNode("o", NodeLib.OUTPUT)), listOf(GLink("s", NodeLib.itemOut("f1"), "o", "color"))).movedEffect("s", "f1", "t")
        assertEquals(GLink("t", NodeLib.itemOut(g.node("t")!!.mods.single().id), "o", "color"), g.links.single())
    }

    @Test fun aCopiedStackKeepsTheWiresOfItsEffects() {
        val st = GNode("s", NodeLib.EFFECTS, mods = listOf(solid("f1", 0xFF2040E0)))
        val sock = EffectDrives.Drive("f1", EffectDrives.colorKey("c1")).sock
        val g = NodeGraph(listOf(GNode("c", "rgb"), st, GNode("b", "blur"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("c", "color", "s", sock), GLink("s", NodeLib.itemOut("f1"), "b", "image")))
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g)
        val to = EffectDrives.Drive("f1", "@opacity").to
        val (m2, ids) = pasteNodes(m, g, NodeClipboard.Nodes("", g.nodes.take(3), g.links, emptyList(), mapOf("s.$to" to 0.3f), emptyMap()), null, androidx.compose.ui.geometry.Offset.Zero)
        val g2 = m2.graph!!; val s2 = g2.nodes.single { it.id in ids && it.type == NodeLib.EFFECTS }; val f = s2.mods.single().id
        assertTrue(g2.links.any { it.to == s2.id && it.input == EffectDrives.Drive(f, EffectDrives.colorKey("c1")).sock })
        assertTrue(g2.links.any { it.from == s2.id && it.out == NodeLib.itemOut(f) })
        assertEquals(0.3f, m2.params["${s2.id}.${EffectDrives.Drive(f, "@opacity").to}"])
    }
}
