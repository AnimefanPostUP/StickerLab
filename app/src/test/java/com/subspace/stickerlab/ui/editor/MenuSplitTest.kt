package com.subspace.stickerlab.ui.editor

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The add-effect menu on a phone with the test settings in it: list, variants, settings from left to right. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-mdpi", application = android.app.Application::class)
class MenuSplitTest : RealEditor() {
    @Test fun variantsLeftOfTheSettings() {
        open(); prefs.update { it.copy(testSplit = true, testInMenu = true, panelHeightDp = 420) }; idle()
        click("Add an effect"); idle(20)
        shot("menu-split-phone.png")
        find("Hue cycle").boundsInRoot.center.let { hold(it.x, it.y) }; idle(40)
        shot("menu-split-fx.png")
        val opacity = find("Opacity").boundsInRoot; val bar = find("Category: Effects").boundsInRoot
        assertTrue("$opacity $bar", opacity.top > bar.bottom && opacity.left > root.width * 0.45f)
        sameTiles("Strobe", "Default")

        // the variants beside the whole menu are as wide as its tiles as well
        prefs.update { it.copy(testInMenu = false, testSplit = false) }; idle(40)
        shot("menu-variants.png")
        sameTiles("Strobe", "Default")
        // as many per row as there can be: only the pictures, still all in view and as wide as the variants
        prefs.update { it.copy(pickerColumns = 16) }; idle(40); shot("menu-16.png")
        sameTiles("Strobe", "Default")
        val left = find("Hue cycle").boundsInRoot
        assertTrue("$left", left.width in 14f..24f && find("Strobe").boundsInRoot.top == left.top)
        prefs.update { it.copy(pickerColumns = 10) }; idle(40); shot("menu-10.png")
        prefs.update { it.copy(pickerColumns = 4) }; idle(20)
        // the categories in the top bar, the blend button in the room left
        click("Category: Borders"); idle(20); shot("menu-borders.png")
        find("All")
        val blend = find("Blend").boundsInRoot
        assertTrue("$blend", blend.width > 56f && blend.left > find("Category: Borders").boundsInRoot.right && blend.right < find("Search").boundsInRoot.left)
    }

    /** The tiles named [a] and [b] are equally wide. */
    private fun sameTiles(a: String, b: String) {
        fun wide(n: String) = generateSequence(find(n)) { it.parent }.first { androidx.compose.ui.semantics.SemanticsActions.OnClick in it.config }.boundsInRoot.width
        org.junit.Assert.assertEquals(wide(a), wide(b), 1.5f)
    }

    private fun hold(x: Float, y: Float) {
        val t = android.os.SystemClock.uptimeMillis()
        fun send(a: Int, at: Long) = android.view.MotionEvent.obtain(t, at, a, x, y, 0).let { root.dispatchTouchEvent(it); it.recycle() }
        send(android.view.MotionEvent.ACTION_DOWN, t); idle(30); send(android.view.MotionEvent.ACTION_UP, android.os.SystemClock.uptimeMillis())
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
