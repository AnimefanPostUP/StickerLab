package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Effects and motions are put in another order by their grip, each as one undo step. */
@RunWith(RobolectricTestRunner::class)
class CardDragTest : RealEditor() {
    @Test fun gripsReorder() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.appPrefs.update { it.copy(holdToDrag = false) }
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(motion = com.subspace.stickerlab.data.MotionSettings().added("wiggle").added("bounce").added("spin"), mods = listOf(Effect.create(EffectType.GRADIENT_MAP), Effect.create(EffectType.BLUR))) } }
        vm.select(id); idle(20)
        fun el() = vm.ui.value.doc.element(id)!!
        fun grab(nth: Int, dy: Float) { val b = find("Drag to reorder", nth).boundsInRoot; drag(b.center.x, b.center.y, 0f, dy); idle(20) }
        click("Motion"); idle(20)
        val before = el().motion.components()
        val h = find("Drag to reorder", 1).boundsInRoot.top - find("Drag to reorder", 0).boundsInRoot.top
        System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "motion-cards.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        grab(0, h * 1.2f)
        assertEquals(listOf(before[1], before[0], before[2]), el().motion.components())
        grab(2, -h * 2.3f)
        assertEquals(listOf(before[2], before[1], before[0]), el().motion.components())
        vm.undo(); idle(10)
        assertEquals(listOf(before[1], before[0], before[2]), el().motion.components())
        // onto the camera (as a row of the mini hierarchy takes it): with its settings
        val name = before[0]; val was = el().motion.fx(name)
        assertEquals(true, vm.canTakeMotion(vm.ui.value.doc.camera, name)); assertEquals(false, vm.canTakeMotion(el(), name))
        vm.moveMotionToElement(id, name, AnimDoc.CAMERA_ID)
        assertEquals(listOf(before[1], before[2]), el().motion.components())
        assertEquals(listOf(name), vm.ui.value.doc.camera.motion.components()); assertEquals(was, vm.ui.value.doc.camera.motion.fx(name))
        click("Effects"); idle(20)
        val fx = el().mods.map { it.id }
        grab(0, (find("Drag to reorder", 1).boundsInRoot.top - find("Drag to reorder", 0).boundsInRoot.top) * 1.2f)
        assertEquals(fx.reversed(), el().mods.map { it.id })
    }
}
