package com.subspace.stickerlab.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.subspace.stickerlab.ui.editor.RealEditor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** The home screen's top bar: a button for the stickers from StickerCreator (a hover panel), and "New" while the panel at the top is folded. */
@RunWith(RobolectricTestRunner::class)
class CreatorPanelTest : RealEditor() {
    private fun shown(t: String) = nodes().any { text(it) == t }
    private fun settle() { idle(40); root.draw(android.graphics.Canvas(sheet)); idle(10) }

    @Test fun twoButtonsTwoPanels() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { HomeScreen({}, { _, _ -> }, false) }
        idle(40); root = a.window.decorView
        find("Gallery"); assertEquals(false, shown("From StickerCreator"))
        // folded: New opens it again
        click("Fold up"); settle(); assertEquals(false, shown("Gallery"))
        click("Stickers from StickerCreator"); find("From StickerCreator"); assertEquals(false, shown("Gallery"))
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "new.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        a.onBackPressedDispatcher.onBackPressed(); settle(); assertEquals(false, shown("From StickerCreator"))
        click("New"); find("Gallery"); find("Files")
    }
}
