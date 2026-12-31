package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VariantMenuTest : RealEditor() {
    /** The variant and saving it are in the card's ⋯ menu, not among its settings. */
    @Test fun variantsAreInTheMenu() {
        open(AnimDoc(elements = listOf(Element(id = "r", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.MASK).copy(id = "k"))))))
        settings(); find("Copy the mask")
        assertTrue(nodes().none { text(it).startsWith("Variant: ") })
        click("Variant / copy")
        val row = find("Variant: Default").boundsInRoot
        // saving it is beside it
        assertTrue(nodes().any { text(it) == "Save" && kotlin.math.abs(it.boundsInRoot.center.y - row.center.y) < 4f && it.boundsInRoot.left > row.left })
    }
}
