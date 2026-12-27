package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bone screen › Weight: a stroke shows at once and is one undo step. */
@RunWith(RobolectricTestRunner::class)
class WeightBrushTest : RealEditor() {
    @Test fun aStroke() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isSticker }.id
        val rig = Rig(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(rig = rig, mods = listOf(VisualMod.create(ModType.BEND))) } }
        vm.setWeightsOn(id, true); vm.startRig(id); vm.setRigTool { it.copy(mode = RigMode.WEIGHT, weightBone = "2") }; idle(30)
        find("Stop at alpha")
        fun map() = vm.ui.value.doc.element(id)!!.rig.weights!!
        // a second finger (panning): what was drawn so far is taken back, in every mode
        val old = vm.ui.value.doc; val start = vm.ui.value.rigTool!!
        for ((mode, lasso) in listOf(RigMode.WEIGHT to false, RigMode.WEIGHT to true, RigMode.BRUSH to false, RigMode.CUT to false, RigMode.BONES to false, RigMode.PARTS to true)) {
            val tool = start.copy(mode = mode, lasso = lasso); vm.setRigTool { tool }; idle(5)
            vm.rigGesture(RigEvent.DOWN, 0.35f, 0.7f)
            for (i in 1..20) vm.rigGesture(RigEvent.MOVE, 0.35f + i * 0.015f, 0.7f)
            // (through the joint in the middle, and over the bones)
            vm.rigGesture(RigEvent.MOVE, 0.5f, 0.3f); vm.rigGesture(RigEvent.CANCEL, 0.5f, 0.3f); idle(5)
            assertEquals("$mode $lasso", old, vm.ui.value.doc); assertEquals("$mode $lasso", tool, vm.ui.value.rigTool)
        }
        vm.setRigTool { start }
        // …a joint put back where it was, and by two real fingers
        vm.setRigTool { it.copy(mode = RigMode.BONES) }; idle(5)
        vm.rigGesture(RigEvent.DOWN, 0.5f, 0.5f); vm.rigGesture(RigEvent.MOVE, 0.6f, 0.6f); assertNotEquals(old, vm.ui.value.doc)
        vm.rigGesture(RigEvent.CANCEL, 0.6f, 0.6f); assertEquals(old, vm.ui.value.doc)
        vm.setRigTool { start }; idle(20)
        val before = map(); val shown = vm.overlay.value.rig!!.weights!!.image
        vm.rigGesture(RigEvent.DOWN, 0.35f, 0.7f)
        for (i in 1..20) vm.rigGesture(RigEvent.MOVE, 0.35f + i * 0.015f, 0.7f)
        assertNotSame("the colors follow at once", shown, vm.overlay.value.rig!!.weights!!.image)
        vm.rigGesture(RigEvent.UP, 0.65f, 0.7f); idle(20)
        assertNotEquals(before, map()); assertEquals(com.subspace.stickerlab.anim.Weights.PAINT_RES, map().res)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "weight-stroke.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.undo(); idle(10)
        assertEquals(before, map())
        // the falloff: a ready-made one, then a joint of one's own
        click("Falloff"); find("Rim"); click("Flat"); idle(10)
        assertEquals(com.subspace.stickerlab.anim.BrushFalloff.PRESETS.first { it.first == "Flat" }.second, vm.ui.value.rigTool!!.falloff)
        click("Smooth"); idle(10)
        find("Falloff graph").boundsInRoot.let { r -> drag(r.left + r.width * 0.35f, r.top + r.height * 0.3f, 0f, 0f) }
        assertEquals(3, vm.ui.value.rigTool!!.falloff.points.size)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "falloff.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // a lasso on it, on the finer grid too
        vm.setRigTool { it.copy(lasso = true) }
        val loop = (0..40).map { i -> val a = i / 40f * 6.28f; 0.5f + 0.15f * kotlin.math.cos(a) to 0.65f + 0.1f * kotlin.math.sin(a) }
        vm.rigGesture(RigEvent.DOWN, loop[0].first, loop[0].second); loop.forEach { vm.rigGesture(RigEvent.MOVE, it.first, it.second) }; vm.rigGesture(RigEvent.UP, loop[0].first, loop[0].second)
        assertTrue(map() != before)
    }
}
