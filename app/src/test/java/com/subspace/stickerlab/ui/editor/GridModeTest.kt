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
import org.junit.Assert.assertNull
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

    /** Scrolls the sliders at the right to their end. */
    private fun toEnd() {
        var n: androidx.compose.ui.semantics.SemanticsNode? = nodes().first { text(it) == "Bone settings" }
        while (n != null && androidx.compose.ui.semantics.SemanticsActions.ScrollBy !in n.config) n = n.parent
        n!!.config[androidx.compose.ui.semantics.SemanticsActions.ScrollBy].action!!(0f, 2000f); idle(40)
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
        // each of its values is on the net; the one being dragged stands out until it is let go
        for ((name, key, part) in listOf(Triple("Solid", "gridHold", NetPart.SOLID), Triple("Edge", "gridSkin", NetPart.EDGE), Triple("Squish", "gridSquish", NetPart.SQUISH), Triple("Bounce", "gridBounce", NetPart.BOUNCE), Triple("Bones", "gridPull", NetPart.BONES))) {
            fun shown() = marks().net!!.let { n -> when (part) { NetPart.SOLID -> n.hold.average(); NetPart.EDGE -> n.skin.max().toDouble(); NetPart.SQUISH -> n.give.average(); NetPart.BOUNCE -> n.swing.average(); NetPart.BONES -> n.pull.values.max().toDouble() } }
            fun at(v: Float) { vm.setBoneTool { it.copy(netPart = part) }; vm.setGrid(id, key, v, live = true); idle(15) }
            val was = bend().p(key); at(0.1f); val low = shown(); at(0.9f); assertEquals(part, marks().netPart); shot("net-$name")
            assertTrue("$name $low ${shown()}", shown() > low + 0.1); at(was); vm.commit()
        }
        vm.setBoneTool { it.copy(netPart = null) }; idle(5)
        find("Solid", 0).boundsInRoot.let { drag(it.center.x, it.bottom + 60f, 0f, 0f) }; assertNull(vm.ui.value.boneTool!!.netPart); vm.undo(); idle(5)
        click("Fine"); idle(20); assertEquals(2, bend().i("gridRes"))
        vm.setGrid(id, "gridHold", 0.9f, live = true); vm.commit(); idle(20); assertEquals(0.9f, bend().p("gridHold"))
        // a bone's own: lower rows in Tune, added to those of the net
        vm.setBoneTool { it.copy(mode = BoneMode.WIRE, selectedBone = "1") }; idle(20); find("Solid is off"); find("Edge is off")
        // (one column: the last ones are further down)
        toEnd(); find("Bones is off")
        vm.tuneBones(BoneGrid.SOLID, 0.4f); vm.tuneDone(); idle(20); assertEquals(0.4f, vm.ui.value.doc.element(id)!!.boneSystem.bones[0].gridHold)
        find("Bounce is off").boundsInRoot.let { assertTrue("$it", it.bottom <= root.height) }; shot("grid-tune")
        click("Solid is on"); idle(20); assertEquals(0f, vm.ui.value.doc.element(id)!!.boneSystem.bones[0].gridHold)
        // the area's outer skin
        vm.setBoneTool { it.copy(mode = BoneMode.PARTS, selectedPart = "p", areaTab = 2) }; idle(20); find("Edge")
        vm.bonePart { it.copy(skin = 1f) }; vm.commit(); idle(20)
        assertEquals(1f, vm.ui.value.doc.element(id)!!.boneSystem.parts[0].skin); assertNotNull(marks().net); assertTrue(marks().net!!.skin.any { it > 0f }); shot("grid-area")
        find("Solid")
        // dragged, it brings out the dots: larger toward the middle
        vm.setBoneTool { it.copy(netPart = NetPart.SQUISH) }; vm.bonePart { it.copy(jiggle = 1f, skin = 0f) }; idle(20); shot("net-Jiggle")
        assertTrue(marks().net!!.give.let { it.max() > it.min() + 0.2f }); vm.bonePart { it.copy(jiggle = 0f) }; vm.setBoneTool { it.copy(netPart = null) }; vm.commit(); idle(10)
        // an area's jiggly inside: its button, and what a new area gets
        click("Jiggle is off"); idle(20); find("Jiggle is on")
        assertTrue((vm.ui.value.doc.element(id)!!.boneSystem.parts.map { it.jiggle } + vm.ui.value.boneTool!!.nextPart.jiggle).any { it > 0f })
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "jiggle-ui.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
