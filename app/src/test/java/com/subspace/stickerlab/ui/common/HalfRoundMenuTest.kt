package com.subspace.stickerlab.ui.common

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The half round menu: which way the finger goes picks the option; a tap stays a tap. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h400dp-mdpi", application = android.app.Application::class)
class HalfRoundMenuTest {
    private val got = ArrayList<String>()

    @Test fun directions() {
        fun p(x: Float, y: Float) = halfRoundPick(x, y, 5, 30f)
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(p(-90f, 10f), p(-60f, 70f), p(0f, 90f), p(60f, 70f), p(90f, 10f)))
        assertEquals("how far does not matter", 2, p(0f, 900f))
        assertEquals("on the button", -1, p(5f, 5f)); assertEquals("up", -1, p(0f, -90f))
        assertEquals("a little above the ends", listOf(0, 4), listOf(p(-90f, -20f), p(90f, -20f)))
    }

    @Test fun holdDragLetGo() {
        // (an open popup asks for frames without end)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            Box(Modifier.fillMaxSize().padding(top = 20.dp), contentAlignment = Alignment.TopCenter) {
                HalfRoundMenuButton(List(5) { "$it" to Icons.Filled.OpenWith }, 0, true, "Tool", { got += "tap" }, { got += "$it" }, Modifier.size(40.dp)) { Text("T") }
            }
        }
        val main = shadowOf(Looper.getMainLooper())
        main.idleFor(Duration.ofMillis(300))
        val root = a.window.decorView
        fun go(hold: Long, dx: Float, dy: Float) {
            val t = SystemClock.uptimeMillis()
            fun send(action: Int, k: Int) {
                val e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, 200f + dx * k / 10, 40f + dy * k / 10, 0)
                root.dispatchTouchEvent(e); e.recycle(); main.idleFor(Duration.ofMillis(10))
            }
            send(MotionEvent.ACTION_DOWN, 0)
            // (the gesture's timeout runs on the real clock here)
            repeat((hold / 50).toInt()) { Thread.sleep(50); main.idleFor(Duration.ofMillis(50)) }
            if (dx != 0f || dy != 0f) for (k in 1..10) send(MotionEvent.ACTION_MOVE, k)
            send(MotionEvent.ACTION_UP, 10); main.idleFor(Duration.ofMillis(100))
        }
        go(0, 0f, 0f)
        go(700, 0f, 80f)
        go(700, 80f, 10f)
        go(0, -60f, 65f)
        go(700, 0f, 0f)
        assertEquals(listOf("tap", "2", "4", "1"), got)
    }
}
