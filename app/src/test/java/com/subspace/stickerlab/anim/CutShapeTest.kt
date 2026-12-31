package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementBlend
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A Background cut to a particle shape or to another element, and its first effect's blend mode on the scene below. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CutShapeTest {
    private val s = 120
    private val src = ImageSource { null }

    private fun bg(cut: Int, element: String? = null, shape: Int = 2, size: Float = 0.9f, turn: Float = 0f, blend: ModBlend = ModBlend.BEHIND, color: Int = Color.RED) =
        Effect.create(EffectType.BACKGROUND).copy(id = "m",
            blend = blend, cutElement = element,
            params = mapOf("cutout" to cut.toFloat(), "cutShape" to shape.toFloat(), "cutSize" to size, "cutTurn" to turn, "speed" to 0f),
            colors = mapOf("c1" to color, "c2" to color, "c3" to color),
        )

    private fun back(m: Effect, id: String = "bg") = Element(id = id, kind = ElementKind.BACKGROUND, mods = listOf(m))

    /** Particles: the one kind that needs no picture of its own to be loaded here. */
    private fun other(x: Float, id: String = "el_other") = Element(
        id = id, kind = ElementKind.PARTICLES, visible = false, transform = Transform(x = x, y = 0.5f),
        particles = mapOf("emitter" to 0f, "speed" to 0f, "gravity" to 0f, "size" to 0.3f, "count" to 12f, "shape" to 1f),
    )

    private fun draw(vararg els: Element, t: Int = 5): Bitmap =
        FrameRenderer(s, allowGpu = false).render(src, AnimDoc(elements = els.toList()), t)

    private fun filled(b: Bitmap, x0: Int = 0, x1: Int = s): Int = (0 until s).sumOf { y -> (x0 until x1).count { x -> Color.alpha(b.getPixel(x, y)) > 128 } }

    @Test fun everyParticleShapeCuts() {
        val whole = s * s
        assertEquals(whole, filled(draw(back(bg(0)))))
        for (k in ParticleSpecs.SHAPES.indices) {
            if (k == ParticleSpecs.SHAPE_IMAGE) continue
            val b = draw(back(bg(EffectSpecs.CUT_PARTICLE, shape = k)))
            val visible = (0 until s).sumOf { y -> (0 until s).count { x -> Color.alpha(b.getPixel(x, y)) > 10 } }
            assertTrue("${ParticleSpecs.SHAPES[k]}: $visible of $whole", visible in 30 until whole)
        }
    }

    @Test fun aTrailCuts() {
        val b = draw(back(bg(EffectSpecs.CUT_TRAIL)))
        val visible = (0 until s).sumOf { y -> (0 until s).count { x -> Color.alpha(b.getPixel(x, y)) > 10 } }
        // a band across the middle: the top of the frame is gone
        assertTrue("$visible", visible in 30 until s * s / 2)
        assertEquals(0, Color.alpha(b.getPixel(s / 2, 4)))
    }

    @Test fun sizeAndTurnWork() {
        fun n(size: Float) = filled(draw(back(bg(EffectSpecs.CUT_PARTICLE, shape = 1, size = size))))
        assertTrue(n(0.4f) * 3 < n(0.8f))
        // a square on its corner reaches farther to the side, also the fixed shapes turn
        for (cut in listOf(EffectSpecs.CUT_PARTICLE, 2)) {
            val straight = draw(back(bg(cut, shape = 1, size = 0.6f))); val turned = draw(back(bg(cut, shape = 1, size = 0.6f, turn = 45f)))
            assertEquals("$cut", 0, Color.alpha(straight.getPixel(s / 2 + 40, s / 2)))
            assertNotEquals("$cut", 0, Color.alpha(turned.getPixel(s / 2 + 40, s / 2)))
        }
    }

    @Test fun anElementCutsWhereItIs() {
        val left = draw(back(bg(EffectSpecs.CUT_ELEMENT, "el_other")), other(0.25f))
        val right = draw(back(bg(EffectSpecs.CUT_ELEMENT, "el_other")), other(0.75f))
        assertTrue("${filled(left)}", filled(left) in 50 until s * s / 2)
        assertTrue(filled(left, 0, s / 2) > 4 * filled(left, s / 2, s))
        assertTrue(filled(right, s / 2, s) > 4 * filled(right, 0, s / 2))
        // the element is hidden: only the background shows, in its own color
        val at = (0 until s * s).first { Color.alpha(left.getPixel(it % s, it / s)) == 255 }
        assertEquals(Color.RED, left.getPixel(at % s, at / s))
    }

    @Test fun aGroupCutsWithAllInIt() {
        val g = Element(id = "g", kind = ElementKind.GROUP, transform = Transform(x = 0.5f, y = 0.5f))
        val b = draw(back(bg(EffectSpecs.CUT_ELEMENT, "g")), g, other(0.25f, "a").copy(parentId = "g"), other(0.75f, "b").copy(parentId = "g"))
        assertTrue(filled(b, 0, s / 2) > 50 && filled(b, s / 2, s) > 50 && filled(b) < s * s)
    }

    @Test fun withoutAnElementItIsWhole() {
        for (id in listOf(null, "gone", "bg")) assertEquals("$id", s * s, filled(draw(back(bg(EffectSpecs.CUT_ELEMENT, id)), other(0.25f))))
    }

    @Test fun keptLayersFollowTheElement() {
        fun key(o: Element, cut: String?) = ElementKeys(AnimDoc(elements = listOf(back(bg(EffectSpecs.CUT_ELEMENT, cut)), o))).key("bg")
        val o = other(0.25f)
        // how it looks counts, not only where it is
        val look = o.copy(particles = o.particles + ("shape" to 3f))
        assertNotEquals(key(o, "el_other"), key(look, "el_other"))
        assertEquals(key(o, null), key(look, null))
    }

    @Test fun theFirstEffectsBlendReachesTheScene() {
        val below = back(bg(0, color = Color.rgb(200, 100, 50)), "below")
        fun over(blend: ModBlend, own: ElementBlend = ElementBlend.NORMAL) =
            draw(below, back(bg(0, blend = blend, color = Color.rgb(100, 100, 100))).copy(blend = own)).getPixel(s / 2, s / 2)
        fun near(r: Int, g: Int, b: Int, c: Int) = assertTrue(
            "${Color.red(c)} ${Color.green(c)} ${Color.blue(c)}, wanted $r $g $b",
            kotlin.math.abs(Color.red(c) - r) < 4 && kotlin.math.abs(Color.green(c) - g) < 4 && kotlin.math.abs(Color.blue(c) - b) < 4,
        )
        near(100, 100, 100, over(ModBlend.OVER)); near(100, 100, 100, over(ModBlend.BEHIND)); near(100, 100, 100, over(ModBlend.REPLACE))
        near(78, 39, 20, over(ModBlend.MULTIPLY))
        near(255, 200, 150, over(ModBlend.ADD))
        // (below × (1 + color), as near as Android's modes come)
        near(249, 124, 62, over(ModBlend.MULTIPLY_ADD))
        near(100, 0, 50, over(ModBlend.DIFFERENCE))
        // the element's own mode goes first
        near(255, 200, 150, over(ModBlend.MULTIPLY, ElementBlend.ADD))
    }
}
