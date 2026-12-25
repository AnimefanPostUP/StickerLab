package com.subspace.stickerlab.ui.editor

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The real editor: the add-effect menu is as tall as the bottom panel it covers, whichever of the two is dragged. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w860dp-h892dp-port-mdpi", application = android.app.Application::class)
class PanelLinkTest {
    private lateinit var root: View
    private lateinit var prefs: AppPrefs
    private val sheet by lazy { android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888) }

    private fun idle(n: Int = 25) = repeat(n) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32)) }

    private fun nodes(): List<SemanticsNode> {
        val out = ArrayList<SemanticsNode>()
        fun go(v: View) {
            if (v is RootForTest) out += v.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
            if (v is ViewGroup) for (i in 0 until v.childCount) go(v.getChildAt(i))
        }
        go(root); return out
    }
    private fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } ?: n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("").orEmpty()
    /** The part named [t], once it is laid out. */
    private fun find(t: String): SemanticsNode {
        root.draw(android.graphics.Canvas(sheet))
        repeat(80) {
            nodes().firstOrNull { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }?.let { return it }
            // (here new parts are laid out when they are drawn)
            root.draw(android.graphics.Canvas(sheet)); idle(2)
        }
        error("no \"$t\" in " + nodes().filter { text(it).isNotEmpty() }.map { text(it) + " " + it.boundsInRoot })
    }
    private fun click(t: String) {
        var n: SemanticsNode? = find(t)
        while (n != null && n.config.getOrNull(SemanticsActions.OnClick) == null) n = n.parent
        n!!.config[SemanticsActions.OnClick].action!!(); idle()
    }
    private fun drag(x: Float, y: Float, dx: Float, dy: Float) {
        val t = SystemClock.uptimeMillis()
        fun send(a: Int, k: Int) { val e = MotionEvent.obtain(t, t + k * 16L, a, x + dx * k / 20, y + dy * k / 20, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) }
        send(MotionEvent.ACTION_DOWN, 0)
        // (no way = a tap, short of a long press)
        if (dx != 0f || dy != 0f) for (k in 1..20) send(MotionEvent.ACTION_MOVE, k)
        send(MotionEvent.ACTION_UP, 20); idle()
    }
    private fun top(t: String) = find(t).boundsInRoot.top
    private fun near(want: Float, got: Float, by: Float = 24f) = assertTrue("$got, wanted about $want", kotlin.math.abs(got - want) <= by)

    private fun open() {
        // (an open popup asks for frames without end)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        prefs = AppPrefs.get(a)
        prefs.update { com.subspace.stickerlab.data.AppSettings() }
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val id = LabStore.create(a, pic, AnimDoc.NEW, "Test")
        a.setContent { EditorScreen(id, {}) }
        idle(60); root = a.window.decorView
        find("FX").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
    }

    @Test fun oneHeight() {
        open()
        val tabs = top("Layers")
        drag(9f, tabs + 20f, 0f, -120f)
        near(tabs - 104f, top("Layers"))
        click("Add an effect")
        val gap = top("Fx →") - top("Play")
        // by its title, then by its handle: the panel under it (and so the timeline) goes along
        for ((dx, up) in listOf(0f to -26f, 100f to 100f)) {
            val was = top("Play"); val m = find("Fx →").boundsInRoot
            if (dx == 0f) drag(m.center.x, m.center.y, 0f, 80f) else drag(root.width / 2f, m.top - 26f, 0f, -up)
            near(was + if (dx == 0f) 64f else -84f, top("Play"))
            near(gap, top("Fx →") - top("Play"), 1.5f)
        }
        click("Settings")
        near(gap + 60f, top("Visual") - top("Play"), 40f)

        // the test settings of the add menu: their edge toward the preview sizes them, under it and beside it
        click("Close"); click("Add an effect"); click("Test mode")
        val h = prefs.settings.value.panelHeightDp
        drag(root.width / 2f, top("Tap an effect") - 45f, 0f, -90f)
        assertTrue("${prefs.settings.value.testShareUnder}", prefs.settings.value.testShareUnder > 0.55f)
        assertEquals("the menu stays", h, prefs.settings.value.panelHeightDp)
        click("Split: one above")
        drag(find("Tap an effect").boundsInRoot.left - 12f, find("Tap an effect").boundsInRoot.bottom + 60f, -90f, 0f)
        assertTrue("${prefs.settings.value.testShareSide}", prefs.settings.value.testShareSide > 0.55f)

        // landscape: the menu's left edge sizes the panels at the side
        prefs.update { it.copy(screenLayout = com.subspace.stickerlab.data.ScreenLayout.LANDSCAPE) }; idle()
        val l = find("Fx →").boundsInRoot.left
        drag(root.width - AppSettings.sidePanelWidth(prefs.settings.value.sidePanelWidthDp, root.width) + 4f, 200f, -80f, 0f)
        near(l - 64f, find("Fx →").boundsInRoot.left)
    }
}
