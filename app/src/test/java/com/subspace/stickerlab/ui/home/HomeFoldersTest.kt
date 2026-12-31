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

/** The home screen's folders by hand: a project held over another one makes a folder, folders go into folders and open one by one. */
@RunWith(RobolectricTestRunner::class)
class HomeFoldersTest : RealEditor() {
    private fun shown(t: String) = nodes().any { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }
    private fun shot(name: String) {
        root.draw(android.graphics.Canvas(sheet)); idle(4); root.draw(android.graphics.Canvas(sheet))
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }

    /** Holds [from], moves onto [to] and lets go; [over] is run before that. */
    private fun holdOnto(from: String, to: String, over: () -> Unit = {}) {
        val a = find(from).boundsInRoot.center; val b = find(to).boundsInRoot.center
        val t = android.os.SystemClock.uptimeMillis()
        fun send(what: Int, x: Float, y: Float) { val e = android.view.MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(), what, x, y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(2) }
        send(android.view.MotionEvent.ACTION_DOWN, a.x, a.y); idle(60) // (the wait runs in real time)
        for (k in 1..12) send(android.view.MotionEvent.ACTION_MOVE, a.x + (b.x - a.x) * k / 12, a.y + (b.y - a.y) * k / 12)
        idle(6); over()
        send(android.view.MotionEvent.ACTION_UP, b.x, b.y); idle(60)
    }

    @Test fun byHoldingAndDragging() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        prefs = AppPrefs.get(a); prefs.update { AppSettings(columns = 2) }
        fun pic(c: Int) = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(c) }
        val ids = listOf("one", "two", "three", "four", "five", "six").associateWith { LabStore.create(a, pic(android.graphics.Color.rgb(200, it.length * 40, 60)), AnimDoc.NEW, it) }
        a.setContent { HomeScreen({}, { _, _ -> }, false) }
        idle(60); root = a.window.decorView
        find("six")
        val low = listOf("five", "six") // (the last changed: at the top)
        holdOnto(low[0], low[1]) { shot("folder-drop.png"); find("Makes a folder") }
        assertEquals(listOf(low[1]), LabFolders.names(a))
        low.forEach { assertEquals(low[1], LabStore.meta(LabStore.dir(a, ids.getValue(it))).folder) }
        shot("folder-made.png")
        assertEquals(false, shown(low[0]))

        // a folder in it, with one more in that
        LabFolders.create(a, "Inner", low[1]); LabFolders.create(a, "Innermost", "Inner"); LabFolders.create(a, "Zoo")
        LabFolders.move(a, ids.getValue(low[0]), "Innermost")
        click(low[1]); idle(20)
        click("New folder"); idle(10); inMenu { click("Cancel") }; idle(10)
        a.setContent { }; idle(5); a.setContent { HomeScreen({}, { _, _ -> }, false) }; idle(60)
        assertEquals(false, shown("Inner"))
        click(low[1]); idle(20); find("Inner"); shot("folder-in-folder.png")
        click("Inner"); idle(20); find("Innermost"); find("${low[1]} › Inner")
        a.onBackPressedDispatcher.onBackPressed(); idle(20); find("Inner"); assertEquals(false, shown("Innermost"))
        a.onBackPressedDispatcher.onBackPressed(); idle(20)
        // a folder held and dragged onto another goes into it, with all in it
        holdOnto(low[1], "Zoo"); find("Zoo"); assertEquals(false, shown(low[1]))
        assertEquals(listOf("Zoo", low[1], "Inner", "Innermost"), LabFolders.path(LabFolders.parents(LabFolders.infos(a)), "Innermost"))
    }
}
