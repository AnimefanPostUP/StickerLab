package com.subspace.stickerlab.ui.editor

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.lifecycle.ViewModelProvider
import com.subspace.stickerlab.anim.FloatCurve
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The curve in a node's card: a joint is taken only once held, and a second finger undoes the drag. */
@RunWith(RobolectricTestRunner::class)
class CurveGrabTest : RealEditor() {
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
    private fun joints() = curvePoints(vm.ui.value.doc.elements[0].mods[0], "n").filter { it.x > 0.001f && it.x < 0.999f }

    @Test fun grabbed() {
        val g = NodeGraph(listOf(GNode("n", FloatCurve.TYPE, 0f, 0f), GNode("o", NodeLib.OUTPUT, 300f, 0f)), emptyList())
        val mid = Offset(0.5f, 0.5f)
        val m = withCurve(VisualMod.create(ModType.NODE_FX).copy(id = "curvegrab", graph = g), "n", listOf(Offset.Zero, mid, Offset(1f, 1f)))
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(m)))))
        prefs.update { it.copy(panelHeightDp = 560) }; idle()
        settings(); click("Edit nodes"); find("Joint"); idle(20)
        // the graph is right of the Joint box, from its top to the trash's bottom: the joint is in its middle
        val a = find("Joint").boundsInRoot; val b = find("Trash").boundsInRoot
        val card = nodes().first { text(it) == "Joint" }.layoutInfo.coordinates.parentLayoutCoordinates!!.parentLayoutCoordinates!!.parentLayoutCoordinates!!.boundsInRoot()
        val k = a.width / nodes().first { text(it) == "Joint" }.size.width
        val x = (a.center.x + 22f * k + 8f * k + card.right) / 2f; val y = (a.top + b.bottom) / 2f
        // (the wait runs in real time)
        fun hold() = idle(45)
        val down = { t0 = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, x to y) }

        // a quick swipe is not for the joint
        down(); for (i in 1..5) send(MotionEvent.ACTION_MOVE, x to y - i * 6f); send(MotionEvent.ACTION_UP, x to y - 30f)
        assertEquals(listOf(mid), joints())
        // (the canvas went with the swipe: back)
        val off = find("Joint").boundsInRoot.top - a.top
        assertTrue("the canvas pans: $off", off < -10f)
        t0 = SystemClock.uptimeMillis(); val e = 850f to 860f
        send(MotionEvent.ACTION_DOWN, e); hold(); send(MotionEvent.ACTION_MOVE, e.first to e.second - off); send(MotionEvent.ACTION_UP, e.first to e.second - off); find("Joint")
        assertEquals(a.top, find("Joint").boundsInRoot.top, 2f)
        // held first: it moves, and stays when let go
        down(); hold(); for (i in 1..5) send(MotionEvent.ACTION_MOVE, x to y - i * 4f)
        val up = joints(); assertEquals(1, up.size); assertTrue("$up", up[0].y > 0.55f)
        // a second finger (not on the card) puts it back, and whatever comes after is not the curve's
        send(second, x to y - 20f, 20f to y); send(MotionEvent.ACTION_MOVE, x to y - 26f, 20f to y)
        assertEquals(listOf(mid), joints())
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), x to y - 26f, 20f to y)
        send(MotionEvent.ACTION_MOVE, x to y - 40f); send(MotionEvent.ACTION_UP, x to y - 40f)
        assertEquals(listOf(mid), joints())
    }
}
