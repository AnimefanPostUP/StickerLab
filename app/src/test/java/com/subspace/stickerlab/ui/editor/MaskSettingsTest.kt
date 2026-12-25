package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Mask effect's card, and the category buttons on top of a card's settings. */
@RunWith(RobolectricTestRunner::class)
class MaskSettingsTest : RealEditor() {
    @Test fun buttonsOnTopAndTheLayerItUses() {
        val star = Element(id = "s", name = "My star", kind = ElementKind.SHAPE)
        val bg = Element(id = "r", kind = ElementKind.BACKGROUND, mods = listOf(VisualMod.create(ModType.MASK).copy(id = "k")))
        com.subspace.stickerlab.ui.common.Folds.set("fx/r/k", true)
        open(AnimDoc(elements = listOf(star, bg)))
        idle()

        val look = find("Look").boundsInRoot; val mix = find("Mix · Color").boundsInRoot
        assertEquals("side by side", look.top, mix.top, 1f)
        assertTrue("on top of the settings", find("Mask from").boundsInRoot.top > look.bottom - 1f)
        find("My star")
    }
}
