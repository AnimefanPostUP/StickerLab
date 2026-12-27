package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bone screen › Lasso: a line around a part marks it stiff, without painted weights. */
@RunWith(RobolectricTestRunner::class)
class LassoPartTest : RealEditor() {
    @Test fun drawPickSetRemove() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isSticker }.id
        val rig = Rig(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(rig = rig, mods = listOf(VisualMod.create(ModType.BEND))) } }
        vm.startRig(id); idle(20)
        click("Lasso"); idle(20)
        assertEquals(RigMode.PARTS, vm.ui.value.rigTool!!.mode)
        fun rigNow() = vm.ui.value.doc.element(id)!!.rig
        val loop = (0..40).map { i -> val a = i / 40f * 6.28f; 0.5f + 0.15f * kotlin.math.cos(a) to 0.4f + 0.12f * kotlin.math.sin(a) }
        vm.rigGesture(RigEvent.DOWN, loop[0].first, loop[0].second)
        loop.drop(1).forEach { vm.rigGesture(RigEvent.MOVE, it.first, it.second) }
        vm.rigGesture(RigEvent.UP, loop[0].first, loop[0].second); idle(30)
        assertEquals(1, rigNow().parts.size)
        assertEquals(rigNow().parts[0].id, vm.ui.value.rigTool!!.selectedPart)
        find("Cut at gaps"); find("Area 1")
        fun draw(cx: Float, cy: Float, r: Float) {
            val l = (0..40).map { i -> val a = i / 40f * 6.28f; cx + r * kotlin.math.cos(a) to cy + r * kotlin.math.sin(a) }
            vm.rigGesture(RigEvent.DOWN, l[0].first, l[0].second); l.drop(1).forEach { vm.rigGesture(RigEvent.MOVE, it.first, it.second) }
            vm.rigGesture(RigEvent.UP, l[0].first, l[0].second); idle(20)
        }
        // more of the picked area, less of it, and new ones in colors of their own
        val first = rigNow().parts[0].id
        click("Add"); idle(); draw(0.62f, 0.5f, 0.08f)
        assertEquals(1, rigNow().parts.size); assertEquals(2, rigNow().parts[0].lines.size)
        click("Remove"); idle(); draw(0.42f, 0.4f, 0.05f)
        assertEquals(listOf(true, true, false), rigNow().parts[0].lines.map { it.add })
        click("New"); idle(); draw(0.3f, 0.65f, 0.07f); draw(0.7f, 0.68f, 0.06f)
        assertEquals(listOf(0, 1, 2), rigNow().parts.map { it.slot }); assertEquals(3, rigNow().parts.map { it.color }.distinct().size)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-parts.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // the middle one goes: the others keep name and color, its number is free again; cut away whole, an area is gone
        vm.rigDeletePart(rigNow().parts[1].id); assertEquals(listOf(0, 2), rigNow().parts.map { it.slot })
        draw(0.3f, 0.65f, 0.07f); assertEquals(listOf(0, 2, 1), rigNow().parts.map { it.slot })
        vm.setRigTool { it.copy(areaDraw = AreaDraw.REMOVE) }; draw(0.3f, 0.65f, 0.1f); assertEquals(listOf(0, 2), rigNow().parts.map { it.slot })
        vm.rigDeletePart(rigNow().parts[1].id)
        vm.setRigTool { it.copy(selectedPart = first, areaDraw = AreaDraw.NEW) }
        vm.rigPart { it.copy(amount = 0.6f) }; vm.commit()
        click("Motion"); find("Floppy"); find("Limit")
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-motion.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.rigPart { it.copy(floppy = 0.3f) }; vm.commit(); idle(20); assertEquals(0.3f, rigNow().parts[0].floppy, 0f)
        click("Reset"); assertEquals(false, rigNow().parts[0].moves)
        vm.rigPart { it.copy(blend = 0.8f) }; vm.commit(); assertEquals(0.8f, rigNow().parts[0].blend, 0f)
        assertEquals(0.6f, rigNow().parts[0].amount, 0f)
        // two fingers (zoom): nothing marked
        vm.rigGesture(RigEvent.DOWN, 0.2f, 0.2f); loop.forEach { vm.rigGesture(RigEvent.MOVE, it.first, it.second) }; vm.rigGesture(RigEvent.CANCEL, 0.3f, 0.3f)
        assertEquals(1, rigNow().parts.size)
        // a tap beside it lets go, on it picks it
        fun tap(x: Float, y: Float) { vm.rigGesture(RigEvent.DOWN, x, y); vm.rigGesture(RigEvent.UP, x, y) }
        tap(0.05f, 0.95f); assertNull(vm.ui.value.rigTool!!.selectedPart)
        tap(0.55f, 0.4f); assertEquals(rigNow().parts[0].id, vm.ui.value.rigTool!!.selectedPart)
        vm.rigDeletePart(first); assertTrue(rigNow().parts.isEmpty())
        vm.setBoneGaps(id, false); assertEquals(0f, vm.ui.value.doc.element(id)!!.mods[0].p("gaps"), 0f)
    }
}
