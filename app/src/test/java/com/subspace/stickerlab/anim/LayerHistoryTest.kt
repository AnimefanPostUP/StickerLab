package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LayerHistoryTest {
    @Before fun reset() = LayerHistory.clear()

    @Test fun newElementSettlesAfterOneSecond() {
        assertFalse(LayerHistory.settled("a", 1L, at = 0L))
        assertFalse(LayerHistory.settled("a", 1L, at = 999L))
        assertTrue(LayerHistory.settled("a", 1L, at = 1_000L))
    }

    @Test fun anEditUnsettles() {
        LayerHistory.settled("a", 1L, at = 0L)
        assertTrue(LayerHistory.settled("a", 1L, at = 5_000L))
        assertFalse(LayerHistory.settled("a", 2L, at = 5_001L))
    }

    @Test fun frequentEditsWaitLonger() {
        // edited every 100 ms for a while: needs more than the base second to settle again
        var t = 0L
        for (k in 0 until 20) { LayerHistory.settled("a", k.toLong(), at = t); t += 100 }
        val last = t - 100
        assertFalse(LayerHistory.settled("a", 19L, at = last + 2_000L))
        assertTrue(LayerHistory.settled("a", 19L, at = last + LayerHistory.MAX_SETTLE_MS))
    }

    private val el = Element(id = "a", image = "a.png", mods = listOf(VisualMod("g", ModType.GLOW), VisualMod("o", ModType.OUTLINE)))

    @Test fun findsTheEditedEffect() {
        val later = el.copy(mods = listOf(el.mods[0], el.mods[1].copy(opacity = 0.5f)))
        assertEquals("o", LayerHistory.firstChangedEffect(el, later))
        val added = el.copy(mods = el.mods + VisualMod("s", ModType.OUTLINE))
        assertEquals("s", LayerHistory.firstChangedEffect(el, added))
        // the element itself changed: no single effect
        assertNull(LayerHistory.firstChangedEffect(el, el.copy(transform = el.transform.copy(x = 0.2f))))
    }

    @Test fun hotEffectWhileBeingEdited() {
        val later = el.copy(mods = listOf(el.mods[0], el.mods[1].copy(opacity = 0.5f)))
        LayerHistory.settled("a", 1L, at = 0L, el = el)
        LayerHistory.settled("a", 2L, at = 100L, el = later)
        assertEquals("o", LayerHistory.hotEffect("a", at = 200L))
        assertTrue(LayerHistory.active("a", at = 200L))
        assertFalse(LayerHistory.active("a", at = 100L + LayerHistory.ACTIVE_MS))
        assertNull(LayerHistory.hotEffect("a", at = 100L + LayerHistory.MAX_SETTLE_MS))
    }

    @Test fun elementsAreTrackedApart() {
        LayerHistory.settled("a", 1L, at = 0L)
        LayerHistory.settled("b", 1L, at = 0L)
        LayerHistory.settled("b", 2L, at = 1_500L)
        assertTrue(LayerHistory.settled("a", 1L, at = 1_600L))
        assertFalse(LayerHistory.settled("b", 2L, at = 1_600L))
    }

    @Test fun selectedElementStaysSplitAndApart() {
        val later = el.copy(mods = listOf(el.mods[0], el.mods[1].copy(opacity = 0.5f)))
        LayerHistory.focus = "a"
        LayerHistory.settled("a", 1L, at = 0L, el = el)
        LayerHistory.settled("a", 2L, at = 100L, el = later)
        // long after the edit: still split at the edited effect, never bundled
        val muchLater = 100L + LayerHistory.MAX_SETTLE_MS * 10
        assertEquals("o", LayerHistory.hotEffect("a", at = muchLater))
        assertFalse(LayerHistory.settled("a", 2L, at = muchLater, el = later))
        // once another element is selected, it settles as usual
        LayerHistory.focus = "b"
        assertNull(LayerHistory.hotEffect("a", at = muchLater))
        assertTrue(LayerHistory.settled("a", 2L, at = muchLater, el = later))
    }
}
