package com.subspace.stickerlab.ui.editor

import android.os.SystemClock
import android.view.MotionEvent
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** While a wire is drawn in the node editor, both places to let it go are at the right: the add corner and, smaller under it, the preview. */
@RunWith(RobolectricTestRunner::class)
class WireZonesTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private var t0 = 0L
    private fun send(a: Int, x: Float, y: Float) { val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(2) }
    private fun glide(ax: Float, ay: Float, bx: Float, by: Float) { for (k in 1..20) send(MotionEvent.ACTION_MOVE, ax + (bx - ax) * k / 20, ay + (by - ay) * k / 20) }

    @Test fun bothAtTheRight() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.editSel { e -> e.copy(mods = listOf(VisualMod.create(ModType.NODE_FX))) }; idle(20)
        click("Edit nodes"); idle(30)
        val fit = find("Fit all").boundsInRoot
        val right = root.width.toFloat(); val top = fit.top - 18f
        val out = nodes().filter { text(it) == "Image" && it.boundsInRoot.top > fit.bottom }.minBy { it.boundsInRoot.left }.boundsInRoot.let { androidx.compose.ui.geometry.Offset(it.right + 16f, it.center.y) }
        fun wireTo(x: Float, y: Float, name: String) {
            t0 = SystemClock.uptimeMillis()
            send(MotionEvent.ACTION_DOWN, out.x, out.y); idle(20)
            glide(out.x, out.y, x, y); idle(20)
            val add = find("Drop the wire here").boundsInRoot; val pre = find("Drop an output here").boundsInRoot
            shot(name)
            assertTrue("$add $pre", add.left > right - 60 && pre.left > right - 60 && pre.top > add.bottom + 40)
            send(MotionEvent.ACTION_UP, x, y); idle(20)
        }
        // under it: the output is previewed, no menu opens
        wireTo(right - 20f, top + 120f, "wire-preview.png")
        assertTrue(nodes().none { text(it) == "Add node" })
        val fx = vm.ui.value.selected!!.mods.single()
        assertTrue("${fx.graph?.view}", fx.graph?.view != null)
        // the corner: the add menu
        wireTo(right - 20f, top + 20f, "wire-add.png")
        find("Add node")
    }
}
