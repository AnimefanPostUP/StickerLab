package com.subspace.stickerlab.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.subspace.stickerlab.ui.editor.RealEditor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** The home screen's "New" button opens the panel that brings stickers in; back closes it. */
@RunWith(RobolectricTestRunner::class)
class NewPanelTest : RealEditor() {
    private fun shown(t: String) = nodes().any { text(it) == t }

    @Test fun newOpensAndBackCloses() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { HomeScreen({}, { _, _ -> }, false) }
        idle(40); root = a.window.decorView
        find("Tap New"); assertEquals(false, shown("Gallery"))
        click("New"); find("New animation"); find("From StickerCreator"); find("Gallery"); find("Files")
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "new.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        a.onBackPressedDispatcher.onBackPressed(); idle(40); root.draw(android.graphics.Canvas(sheet)); idle(10)
        assertEquals(false, shown("Gallery"))
        // the settings take its place
        click("New"); find("Gallery"); click("Settings"); idle(40); root.draw(android.graphics.Canvas(sheet)); idle(10)
        assertEquals(false, shown("Gallery"))
    }
}
