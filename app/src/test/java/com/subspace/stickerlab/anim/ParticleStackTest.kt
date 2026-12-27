package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleLayer
import com.subspace.stickerlab.data.ParticleStack
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Particles put together from several shapes: drawn over each other in their order with their blend modes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleStackTest {
    /** One particle standing in the middle: a red square about 27 pixels to each side. */
    private val square = Element(
        id = "p", kind = ElementKind.PARTICLES, transform = Transform(x = 0.5f, y = 0.5f),
        particles = mapOf(
            "count" to 1f, "size" to 0.3f, "sizeRLo" to 1f, "sizeRHi" to 1f, "sizeStart" to 1f, "sizeEnd" to 1f, "speed" to 0f, "noise" to 0f, "fadeIn" to 0f, "fadeOut" to 0f,
            // (upright: what is placed beside its middle turns with it)
            "angleRLo" to 0f, "angleRHi" to 0f, "spinRLo" to 0f, "spinRHi" to 0f, "spin" to 0f,
            "shape" to 1f, "colorMode" to 0f,
        ),
        particleColors = mapOf("a" to Color.RED, ParticleStack.colorKey("dot") to Color.BLUE),
    )
    private val dot = ParticleLayer(id = "dot", shape = 0, size = 0.5f, ownColor = true)

    private fun draw(el: Element): Bitmap =
        FrameRenderer(128, allowGpu = false).render(StickerSource { null }, AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(el)), 7, 30, false)

    private fun near(what: String, want: Int, got: Int) {
        for (sh in intArrayOf(0, 8, 16, 24)) assertTrue("$what: want ${Integer.toHexString(want)} got ${Integer.toHexString(got)}", kotlin.math.abs((want ushr sh and 255) - (got ushr sh and 255)) <= 12)
    }

    @Test fun drawnInOrderWithTheirBlends() {
        val two = ParticleStack.add(square, dot)
        draw(two).let { near("in front", Color.BLUE, it.getPixel(64, 64)); near("beside it", Color.RED, it.getPixel(64 + 20, 64 + 20)); assertEquals(0, it.getPixel(3, 3)) }
        near("moved to the back", Color.RED, draw(ParticleStack.move(two, 1, 0)).getPixel(64, 64))
        fun with(blend: String) = draw(ParticleStack.update(two, "dot") { it.copy(blend = ParticleStack.BLENDS.indexOfFirst { b -> b.first == blend }) })
        near("added", Color.MAGENTA, with("Add").getPixel(64, 64))
        near("multiplied", Color.BLACK, with("Multiply").getPixel(64, 64))
        with("Cut out").let { assertEquals(0, it.getPixel(64, 64) ushr 24); near("left", Color.RED, it.getPixel(84, 84)) }
        with("Mask").let { near("kept", Color.RED, it.getPixel(64, 64)); assertEquals(0, it.getPixel(84, 84) ushr 24) }
        // placed beside the middle
        draw(ParticleStack.update(two, "dot") { it.copy(x = 0.6f) }).let { near("placed", Color.BLUE, it.getPixel(64 + 16, 64)); near("middle", Color.RED, it.getPixel(56, 64)) }
        near("hidden", Color.RED, draw(ParticleStack.update(two, "dot") { it.copy(on = false) }).getPixel(64, 64))
    }

    @Test fun aloneItLooksAsBefore() {
        val plain = draw(square)
        // (a second one that is hidden: the same particle by the other way of drawing)
        val other = draw(ParticleStack.add(square, dot.copy(on = false)))
        var far = 0
        for (y in 0 until 128) for (x in 0 until 128) if (kotlin.math.abs((plain.getPixel(x, y) ushr 24) - (other.getPixel(x, y) ushr 24)) > 60) far++
        assertTrue("$far pixels differ", far < 60)
    }

    @Test fun theOwnShapeCanGo() {
        val two = ParticleStack.add(square, dot)
        val left = ParticleStack.remove(two, "")
        assertEquals(0f, left.particle("shape"), 0f)
        assertEquals(listOf(""), ParticleStack.of(left).map { it.id })
        near("the dot alone", Color.BLUE, draw(left).getPixel(64, 64))
        assertEquals(left, ParticleStack.remove(left, ""))
        assertTrue(ParticleStack.remove(two, "dot").particleLayers.isEmpty())
    }
}
