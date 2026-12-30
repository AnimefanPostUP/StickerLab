package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AreaLine
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.StiffPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bone screen › Grid: the net is switched on, drawn, set, and shows its settings in the Bones tab too; an area has a Skin. */
@RunWith(RobolectricTestRunner::class)
class GridModeTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun switchedOnDrawnAndSet() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val area = StiffPart("p", listOf(AreaLine(listOf(-0.2f, -0.2f, 0.2f, -0.2f, 0.2f, 0f, -0.2f, 0f))))
        val sys = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")), parts = listOf(area))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = sys, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        fun bend() = vm.ui.value.doc.element(id)!!.mods.first { it.type == EffectType.BEND }
        fun marks() = vm.overlay.value.boneSystem!!
        click("Grid"); idle(20); assertEquals(BoneMode.GRID, vm.ui.value.boneTool!!.mode)
        click("Grid off"); idle(20); assertEquals(1f, bend().p("physics")); find("Bounce"); find("Bones is on"); find("What is this?")
        assertTrue(marks().net!!.hold.size > 100); shot("grid-mode")
        click("Fine"); idle(20); assertEquals(2, bend().i("gridRes"))
        vm.setGrid(id, "gridHold", 0.9f, live = true); vm.commit(); idle(20); assertEquals(0.9f, bend().p("gridHold"))
        // a bone's own: lower rows in Tune, added to those of the net
        vm.setBoneTool { it.copy(mode = BoneMode.WIRE, selectedBone = "1") }; idle(20); find("Solid is off"); find("Edge is off"); find("Bones is off")
        vm.tuneBones(BoneGrid.SOLID, 0.4f); vm.tuneDone(); idle(20); assertEquals(0.4f, vm.ui.value.doc.element(id)!!.boneSystem.bones[0].gridHold)
        find("Bounce is off").boundsInRoot.let { assertTrue("$it", it.bottom <= root.height) }; shot("grid-tune")
        click("Solid is on"); idle(20); assertEquals(0f, vm.ui.value.doc.element(id)!!.boneSystem.bones[0].gridHold)
        // the area's outer skin
        vm.setBoneTool { it.copy(mode = BoneMode.PARTS, selectedPart = "p") }; idle(20); find("Edge")
        vm.bonePart { it.copy(skin = 1f) }; vm.commit(); idle(20)
        assertEquals(1f, vm.ui.value.doc.element(id)!!.boneSystem.parts[0].skin); assertNotNull(marks().net); assertTrue(marks().net!!.skin.any { it }); shot("grid-area")
        click("Motion"); idle(20); find("Solid")
        // an area's jiggly inside: its button, and what a new area gets
        click("Jiggle is off"); idle(20); find("Jiggle is on")
        assertTrue((vm.ui.value.doc.element(id)!!.boneSystem.parts.map { it.jiggle } + vm.ui.value.boneTool!!.nextPart.jiggle).any { it > 0f })
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "jiggle-ui.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
