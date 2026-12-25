package com.subspace.stickerlab.ui.editor

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.subspace.stickerlab.data.PreviewBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The transform box on the preview: what its parts do, and that the rest of the preview keeps its gestures. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w424dp-h424dp-mdpi", application = android.app.Application::class)
class TransformBoxTest {
    private val mark = BoxMark(listOf(0.3f to 0.4f, 0.7f to 0.4f, 0.7f to 0.6f, 0.3f to 0.6f), 0.5f to 0.5f)
    private val drags = ArrayList<Pair<BoxDrag, Boolean>>()
    private var taps = 0
    private var view = PreviewView()
    private lateinit var root: android.view.View
    private lateinit var on: BoxOnScreen

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))

    private fun start(unlocked: Boolean = false, boxOn: Boolean = true) {
        var frame = Rect.Zero
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            PreviewCanvas(
                null, null, false, PreviewBackground.entries.first(), Color.Gray, Color.White, onTap = { taps++ }, onPick = { _, _ -> },
                overlay = Overlay(selection = mark.corners, box = mark), unlocked = unlocked, onView = { view = it }, onFrameRect = { frame = it },
                boxOn = boxOn, onBox = { g, f -> drags += g to f },
            )
        }
        idle()
        root = a.window.decorView
        on = BoxOnScreen(mark, frame, Size(root.width.toFloat(), root.height.toFloat()), Density(1f))
        assertTrue("$frame", frame.width > 300f)
    }

    private fun drag(from: Offset, to: Offset) {
        val t = SystemClock.uptimeMillis()
        fun send(action: Int, k: Int) {
            val p = from + (to - from) * (k / 40f)
            val e = MotionEvent.obtain(t, t + k * 8L, action, p.x, p.y, 0)
            root.dispatchTouchEvent(e); e.recycle(); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(8))
        }
        send(MotionEvent.ACTION_DOWN, 0)
        for (k in 1..40) send(MotionEvent.ACTION_MOVE, k)
        send(MotionEvent.ACTION_UP, 40); idle()
    }

    @Test fun insideMoves() {
        start(unlocked = true)
        drag(on.center, on.center + Offset(80f, 0f))
        val (g, final) = drags.last()
        assertTrue("$g", final && g.dx in 0.14f..0.21f && g.dy == 0f && g.zoom == 1f && g.degrees == 0f)
        assertEquals(1, drags.count { it.second })
        assertEquals(0, taps)
        assertTrue("the view stays", view.isDefault)
    }

    @Test fun topHandleTurns() {
        start()
        val r = on.turn - on.center
        drag(on.turn, on.center + Offset(-r.y, r.x))
        val g = drags.last().first
        assertTrue("$g", g.degrees in 65f..95f && g.zoom == 1f && g.dx == 0f)
    }

    @Test fun cornerHandleScalesEvenly() {
        start()
        for (c in on.grips.filter { it.part == BoxPart.SCALE }) {
            drags.clear()
            drag(c.at, on.center + (c.at - on.center) * 1.6f)
            val g = drags.last().first
            assertTrue("$g", g.zoom in 1.25f..1.65f && g == BoxDrag(zoom = g.zoom))
        }
    }

    @Test fun sidesStretch() {
        start()
        for (c in on.grips.filter { it.part == BoxPart.WIDTH || it.part == BoxPart.HEIGHT }) {
            drags.clear()
            drag(c.at, c.at + c.way * 60f)
            val g = drags.last().first
            val z = if (c.part == BoxPart.WIDTH) g.zoomX else g.zoomY
            assertTrue("$g", z > 1.3f && g == if (c.part == BoxPart.WIDTH) BoxDrag(zoomX = z) else BoxDrag(zoomY = z))
        }
    }

    @Test fun tapsAndTheRestStay() {
        start(unlocked = true)
        drag(on.center, on.center)
        assertEquals("a tap in the box still plays", 1, taps)
        drag(Offset(60f, 380f), Offset(120f, 380f))
        assertTrue(drags.isEmpty())
        assertTrue("outside it the view still pans (if one finger does)", taps == 1)
    }

    @Test fun offWhilePlaying() {
        start(boxOn = false)
        drag(on.center, on.center + Offset(80f, 0f))
        assertTrue(drags.isEmpty())
    }

    @Test fun handlesStayInReach() {
        val c = Size(400f, 400f); val f = Rect(12f, 12f, 388f, 388f)
        val full = BoxOnScreen(BoxMark(listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f), 0.5f to 0.5f), f, c, Density(1f))
        val line = BoxOnScreen(BoxMark(listOf(0.3f to 0.5f, 0.7f to 0.5f, 0.7f to 0.52f, 0.3f to 0.52f), 0.5f to 0.51f), f, c, Density(1f))
        val dot = BoxOnScreen(BoxMark(List(4) { 0.5f to 0.5f }, 0.5f to 0.5f), f, c, Density(1f))
        for (b in listOf(full, line, dot)) for (g in b.grips) {
            assertTrue("${g.at}", g.at.x in 10f..390f && g.at.y in 10f..390f)
            assertEquals("${g.part} at ${g.at}", g, b.hit(g.at))
            for (o in b.grips) if (o !== g) assertTrue("${o.part} ${o.at} too near ${g.part} ${g.at}", (o.at - g.at).getDistance() > 15f)
        }
        assertNull(dot.hit(Offset(30f, 300f)))
    }

    @Test fun picture() {
        start()
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        assertEquals("a white handle", android.graphics.Color.WHITE, b.getPixel(on.turn.x.toInt() - 7, on.turn.y.toInt()))
    }
}
