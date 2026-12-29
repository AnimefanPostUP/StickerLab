package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layers that look the same all loop long are kept once, by place instead of time
 * ([FrameRenderer.still]): only when none of their effects change over time.
 */
class StillLayersTest {
    private val sticker = Element(id = "a", image = "a.png")
    private fun glow(speed: Float) = Effect("g", EffectType.GLOW, params = mapOf("speed" to speed))

    @Test
    fun stickerWithStillEffectsIsStill() {
        assertTrue(FrameRenderer.still(sticker, emptyList()))
        assertTrue(FrameRenderer.still(sticker, listOf(glow(0f), Effect("b", EffectType.BLUR), Effect("s", EffectType.SHADOW))))
    }

    @Test
    fun pulsingEffectChangesOverTime() {
        assertFalse(FrameRenderer.still(sticker, listOf(glow(2f))))
    }

    @Test
    fun effectsThatAlwaysMoveChangeOverTime() {
        for (t in listOf(EffectType.STROBE, EffectType.SHINE, EffectType.TRAIL, EffectType.AFTERIMAGE, EffectType.MOTION_BLUR, EffectType.BEND, EffectType.WAVE, EffectType.SPARKLES)) {
            assertFalse(t.name, FrameRenderer.still(sticker, listOf(Effect("m", t))))
        }
    }

    /** Every effect found not to change ([LoopPeriod.TIMELESS]) counts when switched on, with the settings that was found with. */
    @Test
    fun allUnchangingEffectsAreStill() {
        val was = GpuFast.timeless
        try {
            val plain = Effect("d", EffectType.DUOTONE).let { it.copy(params = it.spec.params.associate { p -> p.key to p.default } + ("speed" to 0f)) }
            GpuFast.timeless = false
            assertFalse(FrameRenderer.still(sticker, listOf(plain)))
            GpuFast.timeless = true
            assertTrue(FrameRenderer.still(sticker, listOf(plain, glow(0f))))
            assertFalse(FrameRenderer.still(sticker, listOf(plain, Effect("w", EffectType.WAVE, params = mapOf("speed" to 1f)))))
            assertFalse(FrameRenderer.still(sticker, listOf(plain.copy(anchor = AnchorRef(AnchorMode.NAMED, "an_1")))))
            // they look at where the element was
            for (t in EffectNeeds.MOTION) assertFalse(t.name, FrameRenderer.still(sticker, listOf(Effect.create(t))))
            // only with a setting as it was
            val (type, keys) = LoopPeriod.TIMELESS.entries.first { (t, k) -> k.isNotEmpty() && t !in EffectNeeds.MOTION && Effect.create(t).spec.param("speed") == null && FrameRenderer.still(sticker, listOf(Effect.create(t))) }
            val m = Effect.create(type); val p = m.spec.param(keys[0])!!
            assertFalse(type.name, FrameRenderer.still(sticker, listOf(m.copy(params = m.params + (p.key to if (p.default == p.max) p.min else p.max)))))
        } finally { GpuFast.timeless = was }
    }

    @Test
    fun effectFollowingAnAnchorChangesOverTime() {
        val shadow = Effect("s", EffectType.SHADOW, anchor = AnchorRef(AnchorMode.NAMED, "an_1"))
        assertFalse(FrameRenderer.still(sticker, listOf(shadow)))
    }

    @Test
    fun particlesAndBackgroundsChangeOverTime() {
        assertFalse(FrameRenderer.still(Element(id = "p", kind = ElementKind.PARTICLES), emptyList()))
        assertFalse(FrameRenderer.still(Element(id = "bg", kind = ElementKind.BACKGROUND), emptyList()))
    }

    @Test
    fun documentLookupsMatchTheList() {
        val doc = AnimDoc(
            version = 2,
            elements = listOf(
                Element(id = "a", image = "a.png"),
                Element(id = "b", image = "b.png", parentId = "a"),
                Element(id = "a", image = "dup.png"),
            ),
        )
        // the first of two with the same id, as a search through the list finds it
        assertEquals("a.png", doc.element("a")?.image)
        assertNull(doc.element("missing"))
        assertEquals(listOf("b"), doc.siblings("a").map { it.id })
        // built once per document
        assertSame(doc.drawOrder(), doc.drawOrder())
        assertEquals(doc, doc.copy())
    }
}
