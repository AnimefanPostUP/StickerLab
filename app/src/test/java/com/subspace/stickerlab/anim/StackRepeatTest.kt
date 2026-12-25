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

/** An Effect stack drawn several times by a Repeat node, each copy with its own size, place and time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StackRepeatTest {
    private val n = 200

    private fun row(gpu: Boolean, wires: List<String>, params: Map<String, Float>, t: Float = 0f): IntArray {
        val hue = VisualMod.create(ModType.HUE_CYCLE).copy(id = "h")
        val g = NodeGraph(
            nodes = listOf(GNode("r", ExtraNodes.REPEAT), GNode("s", NodeLib.EFFECTS, mods = listOf(hue)), GNode("o", NodeLib.OUTPUT)),
            links = listOf(GLink("s", "image", "o", "color")) + wires.map { GLink("r", "fraction", "s", it) },
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params, blend = ModBlend.REPLACE)
        val tint = VisualMod.create(ModType.GRADIENT_MAP).let { it.copy(colors = it.spec.colors.associate { c -> c.key to 0xFFE02020.toInt() }) }
        val e = Element(id = "a", kind = ElementKind.SHAPE, transform = Transform(x = 0.3f, size = 0.3f), mods = listOf(tint, m))
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e)), t, out, cameraView = true)
        return IntArray(n) { out.getPixel(it, n / 2) }
    }

    private fun far(a: Int, b: Int) = maxOf(kotlin.math.abs(Color.red(a) - Color.red(b)), kotlin.math.abs(Color.green(a) - Color.green(b)), kotlin.math.abs(Color.blue(a) - Color.blue(b)))
    private fun span(p: IntArray) = p.indices.filter { Color.alpha(p[it]) > 128 }.let { it.first()..it.last() }

    @Test fun eachCopyHasItsPlaceAndTime() {
        for (gpu in listOf(false, true)) {
            val one = span(row(gpu, emptyList(), mapOf("r.count" to 1f)))
            val w = one.last - one.first + 1
            // three copies half a width apart, at 0, 0.5 and 1 (= 0 again) of the loop
            val p = row(gpu, listOf("offx", "time"), mapOf("r.count" to 3f))
            assertEquals("gpu $gpu", (one.last + w).toFloat(), span(p).last.toFloat(), 2f)
            fun at(f: Float) = p[one.first + (w * f).toInt()]
            assertTrue("gpu $gpu: another moment", far(at(0.25f), at(0.75f)) > 60)
            assertTrue("gpu $gpu: a whole loop later is the same", far(at(0.25f), at(1.5f)) < 12)
        }
    }

    @Test fun eachCopyHasItsSize() {
        for (gpu in listOf(false, true)) {
            // sizes 0 (the least), 0.5, 1, the first on top: each a ring of its own color
            val p = row(gpu, listOf("zoom", "time"), mapOf("r.count" to 3f, "r.order" to 1f))
            val s = span(p); val w = s.last - s.first
            assertTrue("gpu $gpu", far(p[s.first + w / 8], p[s.first + w * 3 / 8]) > 60)
        }
    }

    @Test fun theStacksTimeIsLaterInTheLoop() {
        for (gpu in listOf(false, true)) {
            val x = 60
            val a = row(gpu, emptyList(), mapOf("r.count" to 1f, "s.time" to 0.3f), t = 0.5f)[x]
            val b = row(gpu, emptyList(), mapOf("r.count" to 1f), t = 0.2f)[x]
            assertTrue("gpu $gpu ${Integer.toHexString(a)} ${Integer.toHexString(b)}", far(a, b) < 8)
        }
    }

    /** Copies of a background pattern (it fills the frame) at sizes 0 to 1. */
    private fun flowers(gpu: Boolean, count: Int, clear: Boolean = false, mix: Int = 0, blend: ModBlend = ModBlend.OVER, opacity: Float = 1f): IntArray {
        val style = BgStyles.styles.indexOfFirst { it.name == "Flower of life" }
        val st = BgStyles.styles[style]
        val bg = VisualMod.create(ModType.BACKGROUND).let { it.copy(id = "b", blend = blend, opacity = opacity, params = it.params + mapOf("style" to style.toFloat(), "speed" to 0f, "clear" to if (clear) 1f else 0f), colors = mapOf("c1" to st.colors[0], "c2" to st.colors[1], "c3" to st.colors[2])) }
        val g = NodeGraph(
            nodes = listOf(GNode("r", ExtraNodes.REPEAT), GNode("s", NodeLib.EFFECTS, mods = listOf(bg)), GNode("o", NodeLib.OUTPUT)),
            links = listOfNotNull(GLink("s", "image", "o", "color"), GLink("r", "fraction", "s", "zoom").takeIf { count > 1 }),
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = mapOf("r.count" to count.toFloat(), "r.mix" to mix.toFloat()), blend = ModBlend.REPLACE, clip = false)
        // the element fills most of the frame itself
        val e = Element(id = "a", kind = ElementKind.SHAPE, transform = Transform(size = 0.95f), mods = listOf(m))
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e)), 0f, out, cameraView = true)
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }

    private fun differ(a: IntArray, b: IntArray) = a.indices.count { far(a[it], b[it]) > 24 }

    @Test fun patternCopiesOfDifferentSizesShow() {
        for (gpu in listOf(false, true)) {
            assertTrue("gpu $gpu: whole copies, the largest hides the others", differ(flowers(gpu, 2, mix = 1), flowers(gpu, 4, mix = 1)) < 400)
            fun shows(what: String, clear: Boolean = false, mix: Int = 0, blend: ModBlend = ModBlend.OVER, opacity: Float = 1f) {
                val d = differ(flowers(gpu, 2, clear, mix, blend, opacity), flowers(gpu, 4, clear, mix, blend, opacity))
                assertTrue("gpu $gpu $what: $d", d > 1500)
            }
            shows("see-through ground", clear = true)
            shows("screen", mix = 3)
            shows("lighten", mix = 4)
            shows("the pattern's own Add", blend = ModBlend.ADD, opacity = 0.4f)
            shows("low opacity", opacity = 0.5f)
        }
    }

    /** One pattern on the image, and nothing else changed: as without the Repeat node. */
    @Test fun oneCopyIsThePlainEffect() {
        for (gpu in listOf(false, true)) for (b in listOf(ModBlend.OVER, ModBlend.ADD, ModBlend.BEHIND)) {
            val d = differ(flowers(gpu, 1, mix = 1, blend = b, opacity = 0.6f), flowers(gpu, 1, blend = b, opacity = 0.6f))
            assertTrue("gpu $gpu $b: $d", d < 200)
        }
    }
}
