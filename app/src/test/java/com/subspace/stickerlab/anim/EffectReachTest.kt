package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Effects that spread the picture (blur, glow, shadow…) get room around the frame for the part
 * of the element sticking out of it, so they spread it in instead of showing a cut at the edge.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectReachTest {
    private fun mod(type: EffectType, vararg p: Pair<String, Float>) = Effect.create(type).let { it.copy(params = it.params + p) }

    @Test
    fun reachFollowsTheEffectsSizes() {
        val s = 400f
        assertEquals(0f, EffectReach.of(mod(EffectType.ADJUST), s), 0f)
        assertEquals(2f * 0.5f * 0.06f * s, EffectReach.of(mod(EffectType.BLUR, "radius" to 0.5f), s), 0.01f)
        assertTrue(EffectReach.of(mod(EffectType.BLUR, "radius" to 1f), s) > EffectReach.of(mod(EffectType.BLUR, "radius" to 0.2f), s))
        assertEquals(0f, EffectReach.of(mod(EffectType.BLUR, "radius" to 1f).copy(on = false), s), 0f)
        // a stack adds up
        val both = listOf(mod(EffectType.BLUR, "radius" to 0.5f), mod(EffectType.SHADOW, "distance" to 0.5f, "blur" to 0f))
        assertEquals(EffectReach.of(both[0], s) + 0.5f * 0.1f * s, EffectReach.of(both, s), 0.01f)
    }

    private fun doc(blur: Boolean) = AnimDoc(
        version = com.subspace.stickerlab.data.Migration.VERSION,
        elements = listOf(
            Element(
                // a square over the right edge of the frame: half of it outside
                id = "q", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.RECT.toFloat()),
                transform = Transform(x = 1f, y = 0.5f, size = 0.6f),
                mods = if (blur) listOf(mod(EffectType.BLUR, "radius" to 1f)) else emptyList(),
            ),
        ),
    )

    @Test
    fun blurAtTheFrameEdgeSpreadsThePictureOutsideIn() {
        val n = 128
        val r = FrameRenderer(n, allowGpu = false)
        val src = ImageSource { null }
        val plain = r.render(src, doc(blur = false), 0, 30, false)
        val blurred = r.render(src, doc(blur = true), 0, 30, false)
        val y = n / 2
        // the square covers the edge fully; blurred, the edge is still well inside it (the part
        // outside the frame is blurred in), not faded as if the square ended there
        assertTrue("square drawn at the edge", (plain.getPixel(n - 1, y) ushr 24) > 240)
        val a = blurred.getPixel(n - 1, y) ushr 24
        assertTrue("edge alpha $a: the blur faded the square at the frame edge", a > 220)
    }
}
