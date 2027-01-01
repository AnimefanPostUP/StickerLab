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
        val bg = Element(id = "r", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.MASK).copy(id = "k")))
        open(AnimDoc(elements = listOf(star, bg)))
        settings()
        val mix = find("Mix · Color").boundsInRoot; val tab = nodes().filter { n -> n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }.any { it == "Mask" } }.map { it.boundsInRoot }; val look = tab.first { kotlin.math.abs(it.top - mix.top) < 1.5f }; assertTrue("side by side, the mask first", look.right < mix.left)
        assertTrue("on top of the settings", find("Mask from").boundsInRoot.top > look.bottom - 1f)
        find("My star")
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "fx-bar.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // where from: one row, not a button for each
        find("Layer behind"); assertTrue(nodes().none { text(it) == "Grab write" })
    }
}
