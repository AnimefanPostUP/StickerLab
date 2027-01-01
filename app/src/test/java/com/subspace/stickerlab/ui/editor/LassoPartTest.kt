package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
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
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        val boneSystem = BoneSystem(listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(boneSystem = boneSystem, mods = listOf(Effect.create(EffectType.BEND))) } }
        vm.openBoneEditor(id); idle(20)
        click("Area"); idle(20)
        assertEquals(BoneMode.PARTS, vm.ui.value.boneTool!!.mode)
        fun boneNow() = vm.ui.value.doc.element(id)!!.boneSystem
        val loop = (0..40).map { i -> val a = i / 40f * 6.28f; 0.5f + 0.15f * kotlin.math.cos(a) to 0.4f + 0.12f * kotlin.math.sin(a) }
        vm.boneGesture(BoneEvent.DOWN, loop[0].first, loop[0].second)
        loop.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }
        vm.boneGesture(BoneEvent.UP, loop[0].first, loop[0].second); idle(30)
        assertEquals(1, boneNow().parts.size)
        assertEquals(boneNow().parts[0].id, vm.ui.value.boneTool!!.selectedPart)
        find("Cut at gaps"); find("Area 1")
        fun draw(cx: Float, cy: Float, r: Float) {
            val l = (0..40).map { i -> val a = i / 40f * 6.28f; cx + r * kotlin.math.cos(a) to cy + r * kotlin.math.sin(a) }
            vm.boneGesture(BoneEvent.DOWN, l[0].first, l[0].second); l.drop(1).forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }
            vm.boneGesture(BoneEvent.UP, l[0].first, l[0].second); idle(20)
        }
        // more of the picked area, less of it, and new ones in colors of their own
        val first = boneNow().parts[0].id
        click("Add"); idle(); draw(0.62f, 0.5f, 0.08f)
        assertEquals(1, boneNow().parts.size); assertEquals(2, boneNow().parts[0].lines.size)
        click("Remove"); idle(); draw(0.42f, 0.4f, 0.05f)
        assertEquals(listOf(true, true, false), boneNow().parts[0].lines.map { it.add })
        click("New"); idle(); draw(0.3f, 0.65f, 0.07f); draw(0.7f, 0.68f, 0.06f)
        assertEquals(listOf(0, 1, 2), boneNow().parts.map { it.slot }); assertEquals(3, boneNow().parts.map { it.color }.distinct().size)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-parts.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        // with set points: exactly those, joined by straight lines; one is moved, one taken back, the first closes the line
        val had = boneNow().parts.size
        click("Points"); idle(10)
        fun tap(x: Float, y: Float) { vm.boneGesture(BoneEvent.DOWN, x, y); vm.boneGesture(BoneEvent.UP, x, y); idle(5) }
        tap(0.2f, 0.2f); tap(0.5f, 0.2f); tap(0.5f, 0.4f); tap(0.8f, 0.8f); click("Undo"); idle(5); tap(0.2f, 0.4f)
        if (vm.ui.value.boneTool!!.lassoPoints.size != 4) throw AssertionError("${vm.ui.value.boneTool!!.lassoPoints}")
        vm.boneGesture(BoneEvent.DOWN, 0.5f, 0.4f); vm.boneGesture(BoneEvent.MOVE, 0.55f, 0.45f); vm.boneGesture(BoneEvent.UP, 0.55f, 0.45f); idle(20)
        assertEquals(had, boneNow().parts.size)
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-points.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        tap(0.2f, 0.2f); idle(20)
        assertEquals(had + 1, boneNow().parts.size); assertEquals(0, vm.ui.value.boneTool!!.lassoPoints.size)
        val corners = boneNow().parts.last().lines[0].curvePoints(); assertEquals(4, corners.size)
        corners[0].let { c -> assertEquals(c.y, c.outY, 1e-4f) }
        // its points: all sharp; one made round, then all, and sharp again
        fun round() = boneNow().parts.last().lines[0].curvePoints().map { it.smooth }
        assertEquals(List(4) { false }, round()); idle(20); click("Smooth"); idle(10); assertEquals(1, round().count { it })
        click("All alike"); idle(10); assertEquals(List(4) { true }, round())
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-round.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        click("Sharp"); idle(10); assertEquals(3, round().count { it }); repeat(3) { vm.undo() }
        vm.undo(); idle(10); assertEquals(had, boneNow().parts.size); click("Free"); idle(5)
        // the middle one goes: the others keep name and color, its number is free again; cut away whole, an area is gone
        vm.deleteBonePart(boneNow().parts[1].id); assertEquals(listOf(0, 2), boneNow().parts.map { it.slot })
        draw(0.3f, 0.65f, 0.07f); assertEquals(listOf(0, 2, 1), boneNow().parts.map { it.slot })
        vm.setBoneTool { it.copy(areaDraw = AreaDraw.REMOVE) }; draw(0.3f, 0.65f, 0.1f); assertEquals(listOf(0, 2), boneNow().parts.map { it.slot })
        vm.deleteBonePart(boneNow().parts[1].id)
        vm.setBoneTool { it.copy(selectedPart = first, areaDraw = AreaDraw.NEW) }
        vm.bonePart { it.copy(amount = 0.6f) }; vm.commit()
        vm.setBoneTool { it.copy(areaTab = 1) }; idle(10); find("Floppy"); find("Limit")
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "lasso-motion.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.bonePart { it.copy(floppy = 0.3f) }; vm.commit(); idle(20); assertEquals(0.3f, boneNow().parts[0].floppy, 0f)
        click("Reset"); assertEquals(false, boneNow().parts[0].moves)
        vm.bonePart { it.copy(blend = 0.8f) }; vm.commit(); assertEquals(0.8f, boneNow().parts[0].blend, 0f)
        assertEquals(0.6f, boneNow().parts[0].amount, 0f)
        // two fingers (zoom): nothing marked
        vm.boneGesture(BoneEvent.DOWN, 0.2f, 0.2f); loop.forEach { vm.boneGesture(BoneEvent.MOVE, it.first, it.second) }; vm.boneGesture(BoneEvent.CANCEL, 0.3f, 0.3f)
        assertEquals(1, boneNow().parts.size)
        // a tap beside it lets go, on it picks it
        tap(0.05f, 0.95f); assertNull(vm.ui.value.boneTool!!.selectedPart)
        tap(0.55f, 0.4f); assertEquals(boneNow().parts[0].id, vm.ui.value.boneTool!!.selectedPart)
        vm.deleteBonePart(first); assertTrue(boneNow().parts.isEmpty())
        vm.setBoneGaps(id, false); assertEquals(0f, vm.ui.value.doc.element(id)!!.mods[0].p("gaps"), 0f)
    }
}
