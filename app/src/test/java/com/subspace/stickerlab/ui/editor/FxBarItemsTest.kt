package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the effects' bars show is chosen in the menu of all effects, by the buttons' own icons and colors. */
@RunWith(RobolectricTestRunner::class)
class FxBarItemsTest : RealEditor() {
    @Test fun theBarsButtonsAreChosenByTheirIcons() {
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(VisualMod.create(ModType.GLOW))) } })
        click("Sticker: all effects"); idle(30)
        click("Shown on the effect bars"); find("✓ Frames preview")
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "bar.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        click("✓ Frames preview"); assertEquals(false, prefs.settings.value.shows(com.subspace.stickerlab.data.FxBarItem.FRAMES))
        click("Frames preview"); assertTrue(prefs.settings.value.shows(com.subspace.stickerlab.data.FxBarItem.FRAMES))
    }
}
