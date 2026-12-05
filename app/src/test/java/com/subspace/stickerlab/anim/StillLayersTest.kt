package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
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
    private fun glow(speed: Float) = VisualMod("g", ModType.GLOW, params = mapOf("speed" to speed))

    @Test
    fun stickerWithStillEffectsIsStill() {
        assertTrue(FrameRenderer.still(sticker, emptyList()))
        assertTrue(FrameRenderer.still(sticker, listOf(glow(0f), VisualMod("b", ModType.BLUR), VisualMod("s", ModType.SHADOW))))
    }

    @Test
    fun pulsingEffectChangesOverTime() {
        assertFalse(FrameRenderer.still(sticker, listOf(glow(2f))))
    }

    @Test
    fun effectsThatAlwaysMoveChangeOverTime() {
        for (t in listOf(ModType.STROBE, ModType.SHINE, ModType.TRAIL, ModType.AFTERIMAGE, ModType.MOTION_BLUR, ModType.BEND, ModType.WAVE, ModType.SPARKLES)) {
            assertFalse(t.name, FrameRenderer.still(sticker, listOf(VisualMod("m", t))))
        }
    }

    @Test
    fun effectFollowingAnAnchorChangesOverTime() {
        val shadow = VisualMod("s", ModType.SHADOW, anchor = AnchorRef(AnchorMode.NAMED, "an_1"))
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
