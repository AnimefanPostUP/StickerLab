package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The bones are drawn in every mode, and in the editor through the camera too. */
@RunWith(RobolectricTestRunner::class)
class BonesShownTest : RealEditor() {
    @Test fun bonesShowInEveryMode() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val boneSystem = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0.1f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) }.let { it.copy(camera = it.camera.copy(lens = mapOf("zoom" to 1.4f))) } }
        vm.select(id); idle(20)
        fun shot(name: String) {
            idle(20)
            assertEquals(name, 2, vm.overlay.value.boneSystem?.bones?.size)
            val dir = System.getenv("SHEET_DIR") ?: return
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "bones-$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        /** Pixels of the upper half (the preview) in the orange of bones. */
        fun orange(): Int {
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b))
            var n = 0
            for (y in 0 until root.height * 2 / 5) for (x in 0 until root.width) b.getPixel(x, y).let { p -> if ((p shr 16 and 255) > 220 && (p shr 8 and 255) in 100..170 && (p and 255) < 60) n++ }
            return n
        }
        vm.setCameraView(false); shot("editor")
        val plain = vm.overlay.value.boneSystem!!.bones[0]
        // hidden with the eye button: the Bones tab shows them all the same
        prefs.update { it.copy(overlayOff = true, boneShowBones = false, overlayHidden = setOf("BONES")) }; idle(20)
        shot("hidden")
        assertTrue(!bonesShown(prefs.settings.value, false) && bonesShown(prefs.settings.value, true))
        assertTrue(bonesShown(prefs.settings.value, BoneMode.BONES) && !bonesShown(prefs.settings.value, BoneMode.WEIGHT))
        val without = orange()
        click("Bones"); find("Angle Limit"); shot("tab")
        assertTrue("$without -> ${orange()}", orange() > without + 100)
        // through the camera: there too, where it shows them
        vm.setCameraView(true); shot("camera")
        val seen = vm.overlay.value.boneSystem!!.bones[0]
        assertTrue("moved with the camera", kotlin.math.abs(plain.y1 - seen.y1) > 0.01f)
        vm.openBoneEditor(id)
        for (m in listOf(BoneMode.BONES, BoneMode.PARTS, BoneMode.BRUSH, BoneMode.WIRE)) { vm.setBoneTool { it.copy(mode = m, selectedBone = "2") }; shot(m.name) }
    }
}
