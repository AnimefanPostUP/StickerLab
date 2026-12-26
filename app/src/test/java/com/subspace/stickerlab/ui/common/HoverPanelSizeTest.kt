package com.subspace.stickerlab.ui.common

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The settings panel at the side: its top handle sets the height, its left edge the width. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w900dp-h400dp-land-mdpi", application = android.app.Application::class)
class HoverPanelSizeTest {
    private var height by mutableStateOf<Dp?>(null)
    private var width by mutableStateOf(400.dp)
    private var open by mutableStateOf(true)
    private lateinit var root: android.view.View

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))

    private fun start(first: Dp?) {
        height = first
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            Box(Modifier.fillMaxSize()) {
                HoverPanel(
                    visible = open, onClose = { open = false }, modifier = Modifier.align(Alignment.BottomEnd).width(width),
                    height = height, onHeight = { height = it },
                    edge = Modifier.gripDrag(Orientation.Horizontal, onStart = {}) { dx -> width -= dx.dp },
                    header = { Text("Settings") },
                ) { repeat(40) { Text("Row $it") } }
            }
        }
        idle()
        root = a.window.decorView
        assertEquals(900, root.width)
    }

    private fun drag(x: Float, y: Float, dx: Float, dy: Float) {
        val t = SystemClock.uptimeMillis()
        fun send(action: Int, k: Int) {
            val e = MotionEvent.obtain(t, t + k * 16L, action, x + dx * k / 20, y + dy * k / 20, 0)
            root.dispatchTouchEvent(e); e.recycle(); idle()
        }
        send(MotionEvent.ACTION_DOWN, 0)
        for (k in 1..20) send(MotionEvent.ACTION_MOVE, k)
        send(MotionEvent.ACTION_UP, 20)
    }

    private fun near(want: Float, got: Dp?) = assertTrue("$got, wanted about $want", got != null && kotlin.math.abs(got.value - want) < 25f)

    @Test fun handleSetsTheHeight() {
        start(200.dp)
        drag(700f, 210f, 0f, -100f); near(300f, height)
        val h = height!!.value
        drag(700f, 400f - h + 10f, 0f, 60f); near(h - 60f, height)
        assertTrue(height!!.value < h - 30f)
        assertTrue(open)
        assertEquals(400.dp, width)
    }

    @Test fun startsFromItsUsualHeight() {
        start(null)
        assertEquals(null, height)
        // (400 high at most here: the panel's top is at the top of the window)
        drag(700f, 10f, 0f, 120f)
        assertTrue("$height", height != null && height!! < 340.dp && open)
    }

    @Test fun pulledFarDownCloses() {
        start(200.dp)
        drag(700f, 210f, 0f, 170f)
        assertTrue(!open)
    }

    @Test fun leftEdgeSetsTheWidth() {
        start(250.dp)
        drag(507f, 300f, -100f, 0f); near(500f, width)
        val w = width.value
        drag(900f - w + 7f, 300f, 60f, 0f); near(w - 60f, width)
        assertTrue(width.value < w - 30f)
        assertEquals(250.dp, height)
        // (away from the edge nothing is sized)
        val now = width
        drag(700f, 300f, -100f, 0f); assertEquals(now, width)
    }
}
