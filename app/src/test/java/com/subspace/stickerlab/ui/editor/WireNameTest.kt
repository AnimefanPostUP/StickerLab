package com.subspace.stickerlab.ui.editor

import android.os.SystemClock
import android.view.MotionEvent
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A held wire: the field it would go to is marked and named at the top left (a switch); let go it is linked there. */
@RunWith(RobolectricTestRunner::class)
class WireNameTest : RealEditor() {
    private var t0 = 0L
    private fun send(a: Int, x: Float, y: Float) { val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(2) }

    /** Pixels of the mark's green; keeps the picture as [name]. */
    private fun green(name: String): Int {
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { c -> kotlin.math.abs((c shr 16 and 255) - 0x22) < 6 && kotlin.math.abs((c shr 8 and 255) - 0xC5) < 6 && kotlin.math.abs((c and 255) - 0x5E) < 6 }
    }

    @Test fun marksTheField() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val fx = Effect.create(EffectType.GLOW).copy(id = "in")
        com.subspace.stickerlab.ui.common.Folds.set(NodeStack.foldKey(fx), true)
        val g = NodeDefaults.graph.let { it.copy(nodes = it.nodes + GNode("q1", "noise", 20f, 160f) + GNode("q2", "glare", 520f, 20f) + GNode("q3", NodeLib.EFFECTS, 780f, 20f, mods = listOf(fx))) }
        vm.editSel { e -> e.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(id = "nx", graph = g))) }; idle(20)
        click("Edit nodes"); idle(30); click("Fit all"); idle(30)
        fun links() = vm.ui.value.selected!!.mods.single().graph!!.links
        val fac = find("Fac").boundsInRoot; val goal = find("Threshold").boundsInRoot
        val card = find("Glare / bloom").boundsInRoot
        val from = androidx.compose.ui.geometry.Offset(fac.right + 10f, fac.center.y)
        val to = androidx.compose.ui.geometry.Offset(card.left - 14f, goal.center.y)
        fun hold() {
            t0 = SystemClock.uptimeMillis()
            send(MotionEvent.ACTION_DOWN, from.x, from.y); idle(20)
            for (k in 1..10) send(MotionEvent.ACTION_MOVE, from.x + 80f * k / 10, from.y + 80f * k / 10)
        }
        fun go(to: androidx.compose.ui.geometry.Offset) { for (k in 1..10) send(MotionEvent.ACTION_MOVE, from.x + 80f + (to.x - from.x - 80f) * k / 10, from.y + 80f + (to.y - from.y - 80f) * k / 10) }
        hold()
        val before = green("wire-from.png")
        find("From Fac"); find("Noise texture · number")
        go(to)
        val on = green("wire-over.png")
        find("→ Threshold")
        assertTrue("$before $on", on > before + 100)
        idle(60); green("wire-held.png")
        send(MotionEvent.ACTION_UP, to.x, to.y); idle(20)
        assertTrue("${links()}", links().any { it.from == "q1" && it.to == "q2" && it.input == "threshold" })
        // a setting of an effect in a stack: marked in its list
        val setting = fx.spec.params.first()
        val row = nodes().filter { text(it) == setting.label }.maxBy { it.boundsInRoot.left }.boundsInRoot
        val stack = androidx.compose.ui.geometry.Offset(find("Levels").boundsInRoot.left - 4f, row.center.y)
        hold(); go(stack)
        val listed = green("wire-stack.png")
        assertTrue("$listed", listed > before + 60)
        send(MotionEvent.ACTION_UP, stack.x, stack.y); idle(20)
        assertTrue("${links()}", links().any { it.from == "q1" && it.to == "q3" && setting.key in it.input })
        // switched off: no name
        prefs.update { it.copy(nodeWireName = false) }; idle(10)
        hold()
        assertTrue(nodes().none { text(it).startsWith("From ") })
        send(MotionEvent.ACTION_UP, from.x + 80f, from.y + 80f); idle(20)
    }
}
