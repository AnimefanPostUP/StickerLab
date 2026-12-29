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

/** The colors of an Effects node's effects have sockets: a wire gives the color. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ColorDrivesTest {
    private val bg = Effect.create(EffectType.BACKGROUND).let {
        it.copy(id = "b", blend = ModBlend.OVER, params = it.params + ("style" to BgStyles.styles.indexOfFirst { s -> s.name == "Solid" }.toFloat()), colors = mapOf("c1" to 0xFF00FF00.toInt()))
    }
    private val sock = EffectDrives.Drive("b", EffectDrives.colorKey("c1")).sock

    private fun mod(src: GNode, out: String) = Effect.create(EffectType.NODE_FX).copy(
        graph = NodeGraph(listOf(src, GNode("s", NodeLib.EFFECTS, mods = listOf(bg)), GNode("o", NodeLib.OUTPUT)), listOf(GLink(src.id, out, "s", sock), GLink("s", "image", "o", "color"))),
        colors = mapOf("c.color" to 0xFF2040E0.toInt()),
    )

    private fun middle(gpu: Boolean, m: Effect): Int {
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

    /** Two copies side by side of a solid Background effect (each cut to half the frame), its color from [src]'s [out]: the colors at the left and the right. */
    private fun copies(gpu: Boolean, src: GNode, out: String, wires: List<GLink>, params: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap(), blend: ModBlend = ModBlend.OVER): Pair<Int, Int> {
        val rep = GNode("r", ExtraNodes.REPEAT)
        val g = NodeGraph(
            listOfNotNull(rep, src.takeIf { it.id != "r" }, GNode("s", NodeLib.EFFECTS, mods = listOf(Effect.create(EffectType.GRADIENT_MAP).copy(id = "b"))), GNode("o", NodeLib.OUTPUT)),
            wires + EffectSpecs.spec(EffectType.GRADIENT_MAP).colors.filter { !it.hidden }.map { GLink(src.id, out, "s", EffectDrives.Drive("b", EffectDrives.colorKey(it.key)).sock) } + listOf(GLink("r", "fraction", "s", "offx"), GLink("s", "image", "o", "color")),
        )
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = mapOf("r.count" to 2f) + params, colors = colors, blend = blend)
        assertTrue(NodePlans.of(g, m).errors.toString(), NodePlans.of(g, m).errors.isEmpty())
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val e = Element(id = "a", kind = ElementKind.SHAPE, transform = Transform(x = 0.3f, size = 0.3f), mods = listOf(m))
        FrameRenderer(200, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e)), 0f, bmp, cameraView = true)
        val row = (0 until 200).map { bmp.getPixel(it, 100) }
        val on = row.indices.filter { Color.alpha(row[it]) > 128 }
        return row[on.first() + 6] to row[on.last() - 6]
    }

    @Test fun eachCopyOfARepeatHasItsColor() {
        for (gpu in listOf(false, true)) {
            fun check(what: String, p: Pair<Int, Int>) {
                val (a, b) = p; val t = "gpu $gpu $what ${Integer.toHexString(a)} ${Integer.toHexString(b)}"
                assertTrue(t, Color.red(a) > Color.blue(a) + 60); assertTrue(t, Color.blue(b) > Color.red(b) + 60)
            }
            val red = 0xFFFF0000.toInt(); val blue = 0xFF0000FF.toInt()
            check("its own colors", copies(gpu, GNode("r", ExtraNodes.REPEAT), "color", emptyList(), colors = mapOf("r.first" to red, "r.last" to blue)))
            check("through the hues", copies(gpu, GNode("r", ExtraNodes.REPEAT), "color", emptyList(), mapOf("r.colors" to 1f), mapOf("r.first" to red, "r.last" to blue)))
            check("a ramp", copies(gpu, GNode("c", NodeLib.COLOR_RAMP), "color", listOf(GLink("r", "fraction", "c", "fac")), colors = mapOf("c.c0" to red, "c.c1" to blue)))
            check("from its channels", copies(gpu, GNode("c", "combine_color"), "color", listOf(GLink("r", "fraction", "c", "b")), mapOf("c.r" to 0f, "c.g" to 0f)).let { (a, b) -> red to b })
        }
    }

    /** Copies of a pattern that fills the frame (Flower of life, two sizes) in two colors. */
    @Test fun aPatternsCopiesToo() {
        val style = BgStyles.styles.indexOfFirst { it.name == "Flower of life" }
        val spec = EffectSpecs.spec(EffectType.BACKGROUND)
        for (gpu in listOf(false, true)) for (key in spec.colors.filter { !it.hidden }.map { it.key }.filter { it != "c1" }) for (blend in listOf(ModBlend.OVER, ModBlend.ADD)) {
            fun draw(): List<Int> {
                val fx = Effect.create(EffectType.BACKGROUND).let { it.copy(id = "b", blend = blend, params = it.params + mapOf("style" to style.toFloat(), "speed" to 0f, "clear" to 1f), colors = it.colors + mapOf("c1" to 0xFF000000.toInt(), "c2" to 0xFFFFFFFF.toInt(), "c3" to 0xFFFFFFFF.toInt())) }
                val g = NodeGraph(listOf(GNode("r", ExtraNodes.REPEAT), GNode("s", NodeLib.EFFECTS, mods = listOf(fx)), GNode("o", NodeLib.OUTPUT)),
                    listOf(GLink("r", "fraction", "s", EffectDrives.Drive("b", "scale").sock), GLink("s", "image", "o", "color"), GLink("r", "color", "s", EffectDrives.Drive("b", EffectDrives.colorKey(key)).sock)))
                val m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = mapOf("r.count" to 2f), colors = mapOf("r.first" to 0xFFFF0000.toInt(), "r.last" to 0xFF0000FF.toInt()))
                val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
                FrameRenderer(160, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.BACKGROUND, mods = listOf(m)))), 0f, bmp, cameraView = true)
                return IntArray(160 * 160).also { bmp.getPixels(it, 0, 160, 0, 0, 160, 160) }.toList()
            }
            val p = draw()
            assertTrue("gpu $gpu $key $blend", p.count { Color.red(it) > Color.blue(it) + 60 } > 300 && p.count { Color.blue(it) > Color.red(it) + 60 } > 300)
        }
    }
}
