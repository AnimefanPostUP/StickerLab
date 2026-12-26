package com.subspace.stickerlab.ui.editor

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A second finger on the canvas makes a pan / zoom of it: the slider or wire the first one held is as it was. */
@RunWith(RobolectricTestRunner::class)
class TwoFingerCancelTest : RealEditor() {
    private var t0 = 0L
    private fun send(action: Int, vararg p: Pair<Float, Float>) {
        val props = Array(p.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val at = Array(p.size) { i -> MotionEvent.PointerCoords().apply { x = p[i].first; y = p[i].second; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), action, p.size, props, at, 0, 0, 1f, 1f, 0, 0, 0, 0)
        root.dispatchTouchEvent(e); e.recycle(); idle(1)
    }
    private val second = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private val vm: EditorViewModel by lazy {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun m() = vm.ui.value.doc.elements[0].mods[0]
    private val lift = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    @Test fun slidersAndWires() {
        val link = GLink("a", "value", "b", "value")
        val g = NodeGraph(listOf(GNode("a", "value", 0f, 0f), GNode("b", "map_range", 200f, 0f), GNode("o", NodeLib.OUTPUT, 420f, 0f)), listOf(link))
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.SHAPE, mods = listOf(VisualMod.create(ModType.NODE_FX).copy(id = "twofinger", graph = g, params = mapOf("a.value" to 0.5f)))))))
        prefs.update { it.copy(panelHeightDp = 560, nodeDock = false) }; idle()
        settings(); click("Edit nodes"); find("Map range"); idle(20)
        val was = m()
        val undo = vm.ui.value.canUndo
        val far = 840f to 860f
        fun title(t: String) = nodes().filter { text(it) == t }.minByOrNull { it.boundsInRoot.top }!!.boundsInRoot
        fun down(x: Float, y: Float) { t0 = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, x to y) }

        // the Value node's slider: the row under its title that is not the output's
        val v = nodes().filter { text(it) == "Value" && it.boundsInRoot.right < title("Map range").left }.maxByOrNull { it.boundsInRoot.top }!!.boundsInRoot
        val x = v.center.x; val y = v.center.y
        down(x, y); for (i in 1..6) send(MotionEvent.ACTION_MOVE, x + i * 6f to y)
        assertNotEquals("it slides", 0.5f, m().params["a.value"])
        send(second, x + 36f to y, far); send(MotionEvent.ACTION_MOVE, x + 44f to y, far.first - 10f to far.second)
        assertEquals("a second finger puts it back", was, m())
        send(lift, x + 44f to y, far); send(MotionEvent.ACTION_MOVE, x + 70f to y); send(MotionEvent.ACTION_UP, x + 70f to y); idle()
        assertEquals("and it stays so", was, m())
        assertEquals("no undo step", undo, vm.ui.value.canUndo)
        // the canvas moved with the two fingers: where the wire goes in now, left of "Value" on the second card
        val card = title("Map range")
        val inp = nodes().filter { text(it).startsWith("Value") && it.boundsInRoot.left > card.left - 40f && it.boundsInRoot.top > card.bottom - 2f }.minByOrNull { it.boundsInRoot.left }!!.boundsInRoot
        val sx = inp.left - 34f; val sy = inp.center.y
        down(sx, sy); idle(45); for (i in 1..6) send(MotionEvent.ACTION_MOVE, sx - i * 6f to sy + i * 8f)
        assertTrue("the wire is off its input: ${m().graph!!.links}", m().graph!!.links.isEmpty())
        send(second, sx - 36f to sy + 48f, far); send(MotionEvent.ACTION_MOVE, sx - 40f to sy + 60f, far.first - 10f to far.second)
        assertEquals("back on it", was, m())
        send(lift, sx - 40f to sy + 60f, far); send(MotionEvent.ACTION_UP, sx - 40f to sy + 60f); idle()
        assertEquals(was, m())
        // one finger alone still slides and keeps it
        val v2 = nodes().filter { text(it) == "Value" && it.boundsInRoot.right < card.left }.maxByOrNull { it.boundsInRoot.top }!!.boundsInRoot.center
        down(v2.x, v2.y); for (i in 1..6) send(MotionEvent.ACTION_MOVE, v2.x + i * 6f to v2.y); send(MotionEvent.ACTION_UP, v2.x + 36f to v2.y); idle()
        assertNotEquals(0.5f, m().params["a.value"])
    }
}
