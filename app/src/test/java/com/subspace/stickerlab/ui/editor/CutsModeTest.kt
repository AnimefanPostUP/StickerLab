package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bone screen › Cuts: a line drawn cuts the picture, a tap picks it, the list deletes it. */
@RunWith(RobolectricTestRunner::class)
class CutsModeTest : RealEditor() {
    @Test fun drawPickDelete() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isSticker }.id
        val rig = Rig(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(rig = rig, mods = listOf(VisualMod.create(ModType.BEND))) } }
        vm.startRig(id); idle(20)
        click("Cuts"); idle(20); find("No cuts yet")
        assertEquals(RigMode.SPLIT, vm.ui.value.rigTool!!.mode)
        fun rigNow() = vm.ui.value.doc.element(id)!!.rig
        fun draw(l: List<Pair<Float, Float>>, end: RigEvent = RigEvent.UP) {
            vm.rigGesture(RigEvent.DOWN, l[0].first, l[0].second); l.drop(1).forEach { vm.rigGesture(RigEvent.MOVE, it.first, it.second) }
            vm.rigGesture(end, l.last().first, l.last().second); idle(20)
        }
        fun bent(y: Float) = (0..20).map { i -> 0.3f + 0.4f * i / 20 to y + 0.03f * kotlin.math.sin(i * 0.3f) }
        draw(bent(0.35f)); assertEquals(1, rigNow().cuts.size); assertTrue(rigNow().cuts[0].points.size > 10); find("Cut 1")
        // two fingers (zoom): nothing cut
        draw(bent(0.5f), RigEvent.CANCEL); assertEquals(1, rigNow().cuts.size)
        click("Straight"); idle(); draw(bent(0.6f)); assertEquals(2, rigNow().cuts[1].points.size)
        click("Free"); idle(); draw((0..40).map { i -> val a = i / 40f * 6.2f; 0.5f + 0.1f * kotlin.math.cos(a) to 0.5f + 0.1f * kotlin.math.sin(a) })
        rigNow().cuts[2].points.let { assertEquals(it.first(), it.last()) }
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "cuts-mode.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun tap(x: Float, y: Float) { vm.rigGesture(RigEvent.DOWN, x, y); vm.rigGesture(RigEvent.UP, x, y); idle(20) }
        tap(0.05f, 0.95f); assertNull(vm.ui.value.rigTool!!.selectedCut)
        tap(0.31f, 0.352f); assertEquals(rigNow().cuts[0].id, vm.ui.value.rigTool!!.selectedCut)
        vm.rigDeleteCut(rigNow().cuts[0].id); assertEquals(2, rigNow().cuts.size); assertNull(vm.ui.value.rigTool!!.selectedCut)
        vm.rigDeleteCut(null); assertTrue(rigNow().cuts.isEmpty())
        // painted weights let go behind a new cut at once
        vm.setWeightsOn(id, true); idle(20)
        val was = rigNow().weights!!.data
        draw(listOf(0.1f to 0.5f, 0.5f to 0.501f, 0.9f to 0.5f)); assertNotEquals(was, rigNow().weights!!.data)
        vm.undo(); idle(); assertEquals(was, rigNow().weights!!.data); assertTrue(rigNow().cuts.isEmpty())
        // Tune › Weightless, on and off again
        vm.setRigTool { it.copy(mode = RigMode.WIRE, selectedBone = "2") }; idle(20)
        click("Weightless"); idle(20); assertEquals(listOf(false, true), rigNow().bones.map { it.weightless })
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "weightless.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        click("Weightless"); idle(20); assertTrue(rigNow().bones.none { it.weightless })
    }
}
