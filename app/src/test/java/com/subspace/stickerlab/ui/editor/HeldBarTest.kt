package com.subspace.stickerlab.ui.editor

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.MiniSlider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** A bar without a property panel: holding it opens its menu, large, and no field to type in. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class HeldBarTest : RealEditor() {
    private fun held(name: String) {
        val at = find(name).boundsInRoot
        val t = android.os.SystemClock.uptimeMillis()
        fun send(a: Int, by: Long) { val e = android.view.MotionEvent.obtain(t, t + by, a, at.left + 4f, at.center.y, 0); root.dispatchTouchEvent(e); e.recycle() }
        send(0, 0); idle(40); root.draw(android.graphics.Canvas(sheet)); idle(5); send(1, 1300); idle(20); root.draw(android.graphics.Canvas(sheet)); idle(10)
        inMenu {
            find("$name, fine"); find("$name, whole range")
            assertTrue(nodes().none { text(it) == "OK" })
            System.getenv("SHEET_DIR")?.let { dir -> val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b)); java.io.File(dir, "held-$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
            for (k in 0..1) root.dispatchKeyEvent(android.view.KeyEvent(k, android.view.KeyEvent.KEYCODE_BACK))
        }
        idle(10)
    }

    @Test fun theLargeMenu() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            com.subspace.stickerlab.ui.theme.StickerTheme {
                Column(Modifier.padding(20.dp)) {
                    CompactSlider("Wide", 0.4f, 0f..1f, 0.5f, {}, {})
                    MiniSlider("Small", 0.4f, 0f..1f, 0.5f, {}, {}, androidx.compose.material.icons.Icons.Filled.Tune, { "%.2f".format(it) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        idle(30); root = a.window.decorView
        held("Wide"); held("Small")
    }
}
