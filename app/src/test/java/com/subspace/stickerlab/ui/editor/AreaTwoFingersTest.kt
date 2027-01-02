package com.subspace.stickerlab.ui.editor

import android.os.SystemClock
import android.view.MotionEvent
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Joint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.cos
import kotlin.math.sin

/** Bone Editor › Area, with real touches: a second finger pans the view, and the area begun by the first is gone. */
@RunWith(RobolectricTestRunner::class)
class AreaTwoFingersTest : RealEditor() {
    private var t0 = 0L
    private fun send(action: Int, vararg p: Pair<Float, Float>, ids: List<Int> = p.indices.toList()) {
        val props = Array(p.size) { i -> MotionEvent.PointerProperties().apply { id = ids[i]; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val at = Array(p.size) { i -> MotionEvent.PointerCoords().apply { x = p[i].first; y = p[i].second; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), action, p.size, props, at, 0, 0, 1f, 1f, 0, 0, 0, 0)
        root.dispatchTouchEvent(e); e.recycle(); idle(1)
    }
    private fun nth(action: Int, i: Int) = action or (i shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    @Test fun theBegunAreaIsGone() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val sys = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20); click("Area"); idle(20)
        fun parts() = vm.ui.value.doc.element(id)!!.boneSystem.parts
        fun tool() = vm.ui.value.boneTool!!
        fun line() = vm.overlay.value.boneSystem!!.lasso
        val undo = vm.ui.value.canUndo
        val cx = 180f; val cy = 430f
        val loop = (0..24).map { i -> val a = i / 24f * 6.28f; cx + 50f * cos(a) to cy + 50f * sin(a) }
        fun draw(n: Int) { t0 = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, loop[0]); loop.subList(1, n).forEach { send(MotionEvent.ACTION_MOVE, it) } }
        /** Two fingers pan from [a]; [first]: the finger that drew is up first. */
        fun pan(a: Pair<Float, Float>, first: Boolean) {
            val b = 90f to 560f
            fun Pair<Float, Float>.by(d: Float) = this.first + d to second + d
            send(nth(MotionEvent.ACTION_POINTER_DOWN, 1), a, b)
            for (i in 1..8) send(MotionEvent.ACTION_MOVE, a.by(i * 5f), b.by(i * 5f))
            idle(10); assertTrue("no line while panning: ${line()}", line().isEmpty())
            if (first) { send(nth(MotionEvent.ACTION_POINTER_UP, 0), a.by(40f), b.by(40f)); for (i in 1..6) send(MotionEvent.ACTION_MOVE, b.by(40f + i * 6f), ids = listOf(1)); send(MotionEvent.ACTION_UP, b.by(76f), ids = listOf(1)) }
            else { send(nth(MotionEvent.ACTION_POINTER_UP, 1), a.by(40f), b.by(40f)); for (i in 1..6) send(MotionEvent.ACTION_MOVE, a.by(40f + i * 6f)); send(MotionEvent.ACTION_UP, a.by(76f)) }
            idle(20)
        }
        for (first in listOf(true, false)) for (n in listOf(2, 6, 18)) {
            draw(n); if (n > 6) { idle(5); assertTrue("it is drawn", line().size > 3) }
            pan(loop[n - 1], first)
            assertEquals("no area ($n, $first)", 0, parts().size); assertTrue(line().isEmpty()); assertEquals("no undo step", undo, vm.ui.value.canUndo)
        }
        // fingers that come down after a while of holding still
        draw(1); idle(60); pan(loop[0], true); assertEquals(0, parts().size); assertTrue("nothing picked: ${tool()}", !tool().multi)
        // by points: the one just set is taken back, those before stay
        click("Points"); idle(10); draw(1); send(MotionEvent.ACTION_UP, loop[0]); idle(5); assertEquals(1, tool().lassoPoints.size)
        t0 = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, cx - 40f to cy); send(MotionEvent.ACTION_MOVE, cx - 30f to cy); assertEquals(2, tool().lassoPoints.size)
        send(nth(MotionEvent.ACTION_POINTER_DOWN, 1), cx - 30f to cy, 90f to 560f); for (i in 1..5) send(MotionEvent.ACTION_MOVE, cx - 30f + i * 6f to cy, 90f + i * 6f to 560f)
        send(nth(MotionEvent.ACTION_POINTER_UP, 1), cx to cy, 120f to 560f); send(MotionEvent.ACTION_UP, cx to cy); idle(10)
        assertEquals(1, tool().lassoPoints.size); assertEquals(0, parts().size)
        // one finger alone still draws
        vm.undoLassoPoint(); click("Free"); idle(10); draw(25); send(MotionEvent.ACTION_UP, loop[24]); idle(20); assertEquals(1, parts().size)
        // a finger that rested on an area first: not several picked, and it is as it was
        val was = tool(); val whole = parts()
        t0 = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, cx to cy); idle(60); assertTrue("held", tool().multi)
        pan(cx to cy, true); assertEquals(was, tool()); assertEquals(whole, parts())
    }
}
