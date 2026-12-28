package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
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
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val boneSystem = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.setWeightsOn(id, true); vm.openBoneEditor(id); vm.setBoneTool { it.copy(mode = BoneMode.WEIGHT, weightBone = "2") }; idle(30)
        find("Stop at alpha")
        fun map() = vm.ui.value.doc.element(id)!!.boneSystem.weights!!
        // a second finger (panning): what was drawn so far is taken back, in every mode
        val old = vm.ui.value.doc; val start = vm.ui.value.boneTool!!
        for ((mode, lasso) in listOf(BoneMode.WEIGHT to false, BoneMode.WEIGHT to true, BoneMode.BRUSH to false, BoneMode.CUT to false, BoneMode.BONES to false, BoneMode.PARTS to true)) {
            val tool = start.copy(mode = mode, lasso = lasso); vm.setBoneTool { tool }; idle(5)
            vm.boneGesture(BoneEvent.DOWN, 0.35f, 0.7f)
            for (i in 1..20) vm.boneGesture(BoneEvent.MOVE, 0.35f + i * 0.015f, 0.7f)
            // (through the joint in the middle, and over the bones)
            vm.boneGesture(BoneEvent.MOVE, 0.5f, 0.3f); vm.boneGesture(BoneEvent.CANCEL, 0.5f, 0.3f); idle(5)
            assertEquals("$mode $lasso", old, vm.ui.value.doc); assertEquals("$mode $lasso", tool, vm.ui.value.boneTool)
        }
        vm.setBoneTool { start }
        // …a joint put back where it was, and by two real fingers
        vm.setBoneTool { it.copy(mode = BoneMode.BONES) }; idle(5)
        vm.boneGesture(BoneEvent.DOWN, 0.5f, 0.5f); vm.boneGesture(BoneEvent.MOVE, 0.6f, 0.6f); assertNotEquals(old, vm.ui.value.doc)
        vm.boneGesture(BoneEvent.CANCEL, 0.6f, 0.6f); assertEquals(old, vm.ui.value.doc)
        vm.setBoneTool { start }; idle(20)
        val before = map(); val shown = vm.overlay.value.boneSystem!!.weights!!.image
        vm.boneGesture(BoneEvent.DOWN, 0.35f, 0.7f)
        for (i in 1..20) vm.boneGesture(BoneEvent.MOVE, 0.35f + i * 0.015f, 0.7f)
        assertNotSame("the colors follow at once", shown, vm.overlay.value.boneSystem!!.weights!!.image)
        vm.boneGesture(BoneEvent.UP, 0.65f, 0.7f); idle(20)
        assertNotEquals(before, map()); assertEquals(com.subspace.stickerlab.anim.Weights.PAINT_RES, map().res)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "weight-stroke.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.undo(); idle(10)
        assertEquals(before, map())
        // the falloff: a ready-made one, then a joint of one's own
        click("Falloff"); find("Rim"); click("Flat"); idle(10)
        assertEquals(com.subspace.stickerlab.anim.BrushFalloff.PRESETS.first { it.first == "Flat" }.second, vm.ui.value.boneTool!!.falloff)
        click("Smooth"); idle(10)
        find("Falloff graph").boundsInRoot.let { r -> drag(r.left + r.width * 0.35f, r.top + r.height * 0.3f, 0f, 0f) }
        assertEquals(3, vm.ui.value.boneTool!!.falloff.points.size)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "falloff.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // a lasso on it, on the finer grid too
        vm.setBoneTool { it.copy(lasso = true) }
        val loop = (0..40).map { i -> val a = i / 40f * 6.28f; 0.5f + 0.15f * kotlin.math.cos(a) to 0.65f + 0.1f * kotlin.math.sin(a) }
        vm.boneGesture(BoneEvent.DOWN, loop[0].first, loop[0].second); loop.forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }; vm.boneGesture(BoneEvent.UP, loop[0].first, loop[0].second)
        assertTrue(map() != before)
    }
}
