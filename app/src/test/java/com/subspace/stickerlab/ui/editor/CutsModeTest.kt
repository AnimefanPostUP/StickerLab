package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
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
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val boneSystem = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        click("Cuts"); idle(20); find("No cuts yet")
        assertEquals(BoneMode.SPLIT, vm.ui.value.boneTool!!.mode)
        fun boneNow() = vm.ui.value.doc.element(id)!!.boneSystem
        fun draw(l: List<Pair<Float, Float>>, end: BoneEvent = BoneEvent.UP) {
            vm.boneGesture(BoneEvent.DOWN, l[0].first, l[0].second); l.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }
            vm.boneGesture(end, l.last().first, l.last().second); idle(20)
        }
        fun bent(y: Float) = (0..20).map { i -> 0.3f + 0.4f * i / 20 to y + 0.03f * kotlin.math.sin(i * 0.3f) }
        draw(bent(0.35f)); assertEquals(1, boneNow().cuts.size); assertTrue(boneNow().cuts[0].points.size > 10); find("Cut 1")
        // two fingers (zoom): nothing cut
        draw(bent(0.5f), BoneEvent.CANCEL); assertEquals(1, boneNow().cuts.size)
        click("Straight"); idle(); draw(bent(0.6f)); assertEquals(2, boneNow().cuts[1].points.size)
        click("Free"); idle(); draw((0..40).map { i -> val a = i / 40f * 6.2f; 0.5f + 0.1f * kotlin.math.cos(a) to 0.5f + 0.1f * kotlin.math.sin(a) })
        boneNow().cuts[2].points.let { assertEquals(it.first(), it.last()) }
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "cuts-mode.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun tap(x: Float, y: Float) { vm.boneGesture(BoneEvent.DOWN, x, y); vm.boneGesture(BoneEvent.UP, x, y); idle(20) }
        tap(0.05f, 0.95f); assertNull(vm.ui.value.boneTool!!.selectedCut)
        tap(0.31f, 0.352f); assertEquals(boneNow().cuts[0].id, vm.ui.value.boneTool!!.selectedCut)
        vm.deleteBoneCut(boneNow().cuts[0].id); assertEquals(2, boneNow().cuts.size); assertNull(vm.ui.value.boneTool!!.selectedCut)
        vm.deleteBoneCut(null); assertTrue(boneNow().cuts.isEmpty())
        // painted weights let go behind a new cut at once
        vm.setWeightsOn(id, true); idle(20)
        val was = boneNow().weights!!.data
        draw(listOf(0.1f to 0.5f, 0.5f to 0.501f, 0.9f to 0.5f)); assertNotEquals(was, boneNow().weights!!.data)
        vm.undo(); idle(); assertEquals(was, boneNow().weights!!.data); assertTrue(boneNow().cuts.isEmpty())
        // Tune › Weightless, on and off again
        vm.setBoneTool { it.copy(mode = BoneMode.WIRE, selectedBone = "2") }; idle(20)
        click("Weightless"); idle(20); assertEquals(listOf(false, true), boneNow().bones.map { it.weightless })
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "weightless.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        click("Weightless"); idle(20); assertTrue(boneNow().bones.none { it.weightless })
    }

    private fun viewModel(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }

    /** Wire › Cut and Cuts: the line shows while it is drawn; only the bones it crosses are cut, when it is let go. */
    @Test fun theLineCutsWhatItCrosses() {
        open()
        val vm = viewModel(); val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val boneSystem = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        fun bones() = vm.ui.value.doc.element(id)!!.boneSystem.bones.map { it.id }
        fun marks() = vm.overlay.value.boneSystem!!
        val at = marks().joints.associate { it.id to (it.x to it.y) }
        val mid = at.getValue("b"); val end = at.getValue("a"); val y = (mid.second + end.second) / 2f
        for (mode in listOf(BoneMode.SPLIT, BoneMode.CUT)) {
            vm.setBoneTool { it.copy(mode = mode, connect = false) }; idle(20)
            vm.boneGesture(BoneEvent.DOWN, mid.first - 0.2f, y)
            for (i in 1..8) vm.boneGesture(BoneEvent.MOVE, mid.first - 0.2f + i * 0.02f, y)
            idle(20); assertTrue("$mode: the line shows", marks().lasso.size > 5 && marks().cutting); assertEquals(listOf("1", "2"), bones())
            if (mode == BoneMode.SPLIT) { vm.boneGesture(BoneEvent.CANCEL, mid.first, y); idle(20) }
        }
        // right beside the bone it is still whole
        vm.boneGesture(BoneEvent.MOVE, mid.first - 0.01f, y); idle(20); assertTrue(marks().bones.all { it.color == null })
        vm.boneGesture(BoneEvent.MOVE, mid.first + 0.2f, y + 0.02f); idle(20)
        assertEquals(listOf("1"), marks().bones.filter { it.color != null }.map { it.id }); assertEquals(listOf("1", "2"), bones())
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "wire-cut.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.boneGesture(BoneEvent.UP, mid.first + 0.2f, y + 0.02f); idle(20)
        assertEquals(listOf("2"), bones()); assertTrue(marks().lasso.isEmpty())
        vm.undo(); idle(20); assertEquals(listOf("1", "2"), bones())
        // a tap on a bone, and a line beside all of them
        vm.boneGesture(BoneEvent.DOWN, mid.first, y); vm.boneGesture(BoneEvent.UP, mid.first, y); idle(20); assertEquals(listOf("2"), bones())
        vm.boneGesture(BoneEvent.DOWN, 0.02f, 0.1f); vm.boneGesture(BoneEvent.MOVE, 0.02f, 0.9f); vm.boneGesture(BoneEvent.UP, 0.02f, 0.9f); idle(20); assertEquals(listOf("2"), bones())
    }
}
