package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The colors of an Effect stack's effects have sockets: a wire gives the color. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ColorDrivesTest {
    private val bg = VisualMod.create(ModType.BACKGROUND).let {
        it.copy(id = "b", blend = ModBlend.OVER, params = it.params + ("style" to BgStyles.styles.indexOfFirst { s -> s.name == "Solid" }.toFloat()), colors = mapOf("c1" to 0xFF00FF00.toInt()))
    }
    private val sock = EffectDrives.Drive("b", EffectDrives.colorKey("c1")).sock

    private fun mod(src: GNode, out: String) = VisualMod.create(ModType.NODE_FX).copy(
        graph = NodeGraph(listOf(src, GNode("s", NodeLib.EFFECTS, mods = listOf(bg)), GNode("o", NodeLib.OUTPUT)), listOf(GLink(src.id, out, "s", sock), GLink("s", "image", "o", "color"))),
        colors = mapOf("c.color" to 0xFF2040E0.toInt()),
    )

    private fun middle(gpu: Boolean, m: VisualMod): Int {
        val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        FrameRenderer(64, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m)))), 0f, out, cameraView = true)
        return out.getPixel(32, 32)
    }

    @Test fun aWireGivesTheColor() {
        val s = NodeLib.of(GNode("s", NodeLib.EFFECTS, mods = listOf(bg)))!!.input(sock)!!
        assertEquals(ST.COLOR, s.type)
        for (gpu in listOf(false, true)) {
            val c = middle(gpu, mod(GNode("c", "rgb"), "color"))
            assertTrue("gpu $gpu ${Integer.toHexString(c)}", kotlin.math.abs(Color.red(c) - 0x20) < 4 && kotlin.math.abs(Color.green(c) - 0x40) < 4 && kotlin.math.abs(Color.blue(c) - 0xE0) < 4)
        }
    }

    @Test fun oneThatChangesPerPixelSaysSo() {
        val m = mod(GNode("u", "texcoord"), NodeLib.def("texcoord")!!.outs[0].key)
        assertTrue(NodePlans.of(m.graph!!, m).errors.values.any { "Color 1" in it })
        val c = middle(false, m)
        assertEquals("its own color stays", 0xFF00FF00.toInt(), c)
    }
}
