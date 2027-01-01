package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AreaLine
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.StiffPart
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bone screen: several bones or areas picked at once (the button on top, or a hold), set and removed together. */
@RunWith(RobolectricTestRunner::class)
class MultiPickTest : RealEditor() {
    @Test fun severalAtOnce() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        fun square(x: Float, y: Float, slot: Int) = StiffPart("p$slot", listOf(AreaLine(listOf(x, y, x + 0.12f, y, x + 0.12f, y + 0.12f, x, y + 0.12f), true)), slot = slot)
        val boneSystem = BoneSystem(
            listOf(Joint("a", 0f, 0.25f), Joint("b", 0f, 0f), Joint("c", -0.2f, -0.2f), Joint("d", 0.2f, -0.2f)),
            listOf(Bone("1", "a", "b", stiffness = 0.2f), Bone("2", "b", "c", stiffness = 0.9f), Bone("3", "b", "d")),
            parts = listOf(square(-0.25f, -0.25f, 0), square(0.1f, -0.25f, 1), square(-0.06f, 0.1f, 2)),
        )
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        fun tool() = vm.ui.value.boneTool!!
        fun boneNow() = vm.ui.value.doc.element(id)!!.boneSystem
        fun tap(x: Float, y: Float, rest: Int = 0) { vm.boneGesture(BoneEvent.DOWN, x, y); if (rest > 0) idle(rest); vm.boneGesture(BoneEvent.UP, x, y); idle(3) }
        fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
            idle(20)
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Bones mode: resting on a bone picks it, no joint is made; taps then add others or let them go
        tap(0.5f, 0.62f, rest = 20)
        assertTrue(tool().multi); assertEquals(setOf("1"), tool().bones); assertEquals(4, boneNow().joints.size)
        tap(0.4f, 0.4f); assertEquals(setOf("1", "2"), tool().bones)
        tap(0.05f, 0.05f); assertEquals("beside them: as they were", setOf("1", "2"), tool().bones)
        assertEquals(setOf("1", "2"), vm.overlay.value.boneSystem!!.let { idle(20); vm.overlay.value.boneSystem!! }.bones.filter { it.selected && it.strong }.map { it.id }.toSet())
        find("2 selected"); find("Edit 2 bones"); shot("multi-bones")
        vm.editOneBone { it.copy(spring = 0.7f) }; vm.commit()
        assertEquals(listOf(0.7f, 0.7f, 0.5f), boneNow().bones.map { it.spring })
        tap(0.5f, 0.62f); assertEquals(setOf("2"), tool().bones)
        // the button in the place of the other lets them go: taps make joints again
        click("Discard the selection"); assertFalse(tool().multi); assertTrue(tool().bones.isEmpty()); find("Select several")
        tap(0.9f, 0.9f); assertEquals(5, boneNow().joints.size); vm.undo(); idle(5)
        // Tune, by the button
        click("Wires"); tap(0.6f, 0.4f); assertEquals(setOf("3"), tool().bones)
        click("Select several"); click("Pick all"); assertEquals(3, tool().bones.size); shot("multi-tune")
        tap(0.6f, 0.4f); click("Cut 2"); assertEquals(listOf("3"), boneNow().bones.map { it.id }); vm.undo(); idle(5)
        assertEquals(3, boneNow().bones.size)
        click("Discard the selection")
        // areas: a hold, a tap; set, cut into and removed together
        click("Area"); tap(0.31f, 0.31f, rest = 20); assertEquals(setOf("p0"), tool().parts)
        tap(0.66f, 0.31f); assertEquals(setOf("p0", "p1"), tool().parts); shot("multi-areas")
        vm.bonePart { it.copy(amount = 0.4f) }; vm.commit(); assertEquals(listOf(0.4f, 0.4f, 1f), boneNow().parts.map { it.amount })
        vm.setBoneTool { it.copy(areaTab = 1) }; idle(10); shot("multi-motion")
        click("Remove")
        val line = listOf(0.2f to 0.3f, 0.8f to 0.3f, 0.8f to 0.33f, 0.2f to 0.33f, 0.2f to 0.31f)
        vm.boneGesture(BoneEvent.DOWN, line[0].first, line[0].second); line.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }
        vm.boneGesture(BoneEvent.UP, 0.2f, 0.31f); idle(5)
        assertEquals(listOf(2, 2, 1), boneNow().parts.map { it.lines.size })
        click("Delete 2 areas"); assertEquals(listOf("p2"), boneNow().parts.map { it.id }); assertTrue(tool().parts.isEmpty())
        // a pinch: not a hold
        click("Discard the selection"); vm.boneGesture(BoneEvent.DOWN, 0.5f, 0.66f); vm.boneGesture(BoneEvent.CANCEL, 0.5f, 0.66f); idle(20); assertFalse(tool().multi)
        // a brush's sliders
        click("Weight"); click("Turn on"); shot("sliders-weight"); vm.setBoneTool { it.copy(mode = BoneMode.BRUSH, op = BrushOp.SET, moreChannels = BrushChannel.entries.toSet()) }; shot("sliders-brush")
    }
}
