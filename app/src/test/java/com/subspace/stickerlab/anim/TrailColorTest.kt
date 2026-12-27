package com.subspace.stickerlab.anim

import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Trails in colors of their own: along the trail, over the particle's life, by a gradient. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class TrailColorTest {
    /** Red particles flying to all sides with a wide trail. */
    private fun system(mode: Int, vararg more: Pair<String, Float>) = Element(
        id = "p", kind = ElementKind.PARTICLES, transform = Transform(x = 0.5f, y = 0.5f),
        particles = mapOf(
            "count" to 8f, "life" to 1f, "size" to 0.04f, "speed" to 0.5f, "spread" to 360f, "noise" to 0f, "gravity" to 0f, "colorMode" to 0f, "fadeOut" to 0f,
            "trail" to 1f, "trailLen" to 0.3f, "trailFade" to 0f, "trailTaper" to 0f, "trailColor" to mode.toFloat(),
        ) + more,
        particleColors = mapOf("a" to Color.RED, "ta" to Color.GREEN, "tb" to Color.BLUE),
    )

    private fun count(doc: AnimDoc, f: (Int, Int, Int) -> Boolean): Int {
        val b = FrameRenderer(256, allowGpu = false).render(StickerSource { null }, doc, 9, 30, false)
        val px = IntArray(256 * 256).also { b.getPixels(it, 0, 256, 0, 0, 256, 256) }
        return px.count { Color.alpha(it) > 200 && f(Color.red(it), Color.green(it), Color.blue(it)) }
    }
    private fun doc(el: Element, vararg v: InputVariable) = AnimDoc(version = Migration.VERSION, elements = listOf(el), variables = v.toList())
    private val green = { r: Int, g: Int, b: Int -> g > 200 && r < 60 && b < 60 }
    private val blue = { r: Int, g: Int, b: Int -> b > 200 && r < 60 && g < 60 }

    @Test fun ownColorsAreDrawn() {
        assertEquals(0, count(doc(system(0)), green))
        assertTrue(count(doc(system(3)), green) > 300)
        // along it: green at the particle, blue at the end
        doc(system(4)).let { assertTrue(count(it, green) > 30); assertTrue(count(it, blue) > 30) }
        // no trail to be seen at opacity 0
        assertEquals(0, count(doc(system(3, "trailOpacity" to 0f)), green))
    }

    @Test fun theirOwnBlending() {
        assertEquals(particleBlendIndex(system(3)), trailBlendIndex(system(3)))
        val add = PARTICLE_BLENDS.indexOfFirst { it.first.startsWith("Add") }
        val el = system(3, "trailBlend" to add + 1f)
        assertEquals(add, trailBlendIndex(el)); assertEquals(0, particleBlendIndex(el))
        // two crossing trails, half as solid: added they get brighter where they cross than one over the other
        val half = arrayOf("trailOpacity" to 0.5f, "count" to 40f, "trailWidth" to 2f)
        fun bright(e: Element) = FrameRenderer(256, allowGpu = false).render(StickerSource { null }, doc(e), 9, 30, false).let { b -> IntArray(256 * 256).also { b.getPixels(it, 0, 256, 0, 0, 256, 256) }.sumOf { Color.alpha(it).toLong() } }
        assertTrue(bright(system(3, "trailBlend" to add + 1f, *half)) > bright(system(3, *half)) * 1.02)
    }

    @Test fun overTheLife() {
        val c = TrailColors(system(6), null)
        for (f in listOf(0f, 1f)) { assertEquals(Color.GREEN, c.at(f, Color.RED, 0f, 0.5f)); assertEquals(Color.BLUE, c.at(f, Color.RED, 1f, 0.5f)) }
        // the old ways as they were
        assertEquals(Color.RED, TrailColors(system(0), null).at(1f, Color.RED, 0.5f, 0.5f))
    }

    @Test fun aGradientOfItsOwn() {
        val stops = listOf(Gradients.Stop(0f, Color.YELLOW), Gradients.Stop(1f, Color.CYAN))
        val c = TrailColors(system(7), stops)
        assertEquals(Color.YELLOW, c.at(0.7f, Color.RED, 0f, 0.5f)); assertEquals(Color.CYAN, c.at(0.7f, Color.RED, 1f, 0.5f))
        // its variable taken out: back to the two colors
        val v = InputVariable(name = "g", type = VarType.GRADIENT, stops = InputVariable.stopsOf(stops))
        val d = doc(system(5).copy(trailGradient = v.id), v)
        assertTrue(Variables.usages(d, v.id).isNotEmpty())
        assertEquals("", Variables.remove(d, v.id).elements.single().trailGradient)
    }
}
