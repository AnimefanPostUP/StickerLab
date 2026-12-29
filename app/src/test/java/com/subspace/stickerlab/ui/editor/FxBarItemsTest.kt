package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the effects' bars show is chosen in the menu of all effects, by the buttons' own icons and colors. */
@RunWith(RobolectricTestRunner::class)
class FxBarItemsTest : RealEditor() {
    @Test fun theBarsButtonsAreChosenByTheirIcons() {
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.GLOW))) } })
        click("Image: all effects"); idle(30)
        click("Shown on the effect bars"); find("✓ Animated preview")
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "bar.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        click("✓ Animated preview"); assertEquals(false, prefs.settings.value.shows(com.subspace.stickerlab.data.FxBarItem.FRAMES))
        click("Animated preview"); assertTrue(prefs.settings.value.shows(com.subspace.stickerlab.data.FxBarItem.FRAMES))
    }
}
