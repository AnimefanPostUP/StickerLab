package com.subspace.stickerlab.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.LabFolders
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.editor.RealEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** The home screen's search: a button left of the sorting; while open only the results show, the field under them. */
@RunWith(RobolectricTestRunner::class)
class HomeSearchTest : RealEditor() {
    private fun shown(t: String) = nodes().any { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }
    private fun shot(name: String) {
        root.draw(android.graphics.Canvas(sheet)); idle(4); root.draw(android.graphics.Canvas(sheet))
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }

    @Test fun onlyTheResultsWhileSearching() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        prefs = AppPrefs.get(a); prefs.update { AppSettings() }
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        LabStore.create(a, pic, AnimDoc.NEW, "Dancing cat"); val dog = LabStore.create(a, pic, AnimDoc.NEW, "Jumping dog")
        LabFolders.move(a, dog, "Dogs")
        a.setContent { HomeScreen({}, { _, _ -> }, false) }
        idle(60); root = a.window.decorView
        find("Dancing cat"); assertEquals(false, shown("Search projects…"))
        shot("home.png")
        val search = find("Search projects").boundsInRoot; val sort = find("Sort: ").boundsInRoot
        assertTrue("$search $sort", search.right <= sort.left + 1f)
        // the columns: a bar over the row
        click("Items per row"); inMenu { click("+1") }
        assertEquals(4, prefs.settings.value.columns); a.onBackPressedDispatcher.onBackPressed(); idle(10)

        click("Search projects"); idle(20)
        assertEquals(false, shown("Gallery")); assertEquals(false, shown("Sort: "))
        val field = nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null }
        field.config[SemanticsActions.SetText].action!!(AnnotatedString("dog")); idle(20)
        shot("home-search.png")
        assertTrue(shown("Jumping dog")); assertEquals(false, shown("Dancing cat"))
        assertTrue("the field is under the results", field.boundsInRoot.top > find("Jumping dog").boundsInRoot.bottom)
        click("Clear search"); idle(10); find("Dancing cat"); click("End search"); idle(20); find("Sort: ")
    }
}
