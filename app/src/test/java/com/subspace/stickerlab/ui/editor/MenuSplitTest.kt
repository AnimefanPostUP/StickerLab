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
        val opacity = find("Opacity").boundsInRoot; val bar = find("Effects →").boundsInRoot
        assertTrue("$opacity $bar", opacity.top > bar.bottom && opacity.left > root.width * 0.45f)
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
