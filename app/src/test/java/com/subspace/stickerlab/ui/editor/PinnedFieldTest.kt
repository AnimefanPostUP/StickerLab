package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Pinned values of nodes have a purple frame in the node editor, the others none. */
@RunWith(RobolectricTestRunner::class)
class PinnedFieldTest : RealEditor() {
    /** The editor's pixels; [name] = keep the picture. */
    private fun shot(name: String): IntArray {
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    }

    /** How purple a pixel is: red and blue over green. */
    private fun hue(c: Int) = minOf(c shr 16 and 255, c and 255) - (c shr 8 and 255)
    private fun purpler(a: IntArray, b: IntArray) = a.indices.count { hue(b[it]) > hue(a[it]) + 40 }

    @Test fun framed() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        prefs.update { it.copy(nodeHeight = 0.9f) }
        val fx = Effect.create(EffectType.GLOW).copy(id = "in")
        com.subspace.stickerlab.ui.common.Folds.set(NodeStack.foldKey(fx), true)
        val g = NodeDefaults.graph.let { it.copy(nodes = it.nodes + GNode("q1", "noise", 20f, 160f) + GNode("q2", "glare", 200f, 220f) + GNode("q3", NodeLib.EFFECTS, 420f, 60f, mods = listOf(fx))) }
        vm.editSel { e -> e.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(id = "nx", graph = g))) }; idle(20)
        click("Edit nodes"); idle(30); click("Fit all"); idle(30)
        val none = shot("pin0.png")
        val el = vm.ui.value.selected!!.id
        val keys = (g.nodes.filter { it.type != NodeLib.OUTPUT }.mapNotNull { n -> exposable(g, n) { _, _ -> 0 }.takeIf { n.id != "q3" }?.lastOrNull()?.first } + g.nodes.filter { it.id == "q2" }.flatMap { n -> exposable(g, n) { _, _ -> 0 }.map { it.first }.filter { "tint" in it } } +
            StackInput.key("in", fx.spec.params.first().key, color = false)).distinct()
        var before = none
        for (k in keys) {
            vm.toggleNodeExposed(el, "nx", k); idle(20)
            val now = shot("pin1.png")
            assertTrue("$k is not marked", purpler(before, now) > 40)
            before = now
        }
        for (k in keys) vm.toggleNodeExposed(el, "nx", k); idle(20)
        assertEquals(0, purpler(none, shot("pin2.png")))
    }
}
