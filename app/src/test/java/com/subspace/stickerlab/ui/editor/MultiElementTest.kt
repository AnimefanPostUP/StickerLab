package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Several elements selected in the hierarchy: batch buttons, moved together, the effects they share edited at once or one by one. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class MultiElementTest : RealEditor() {
    private fun el(id: String, x: Float, vararg t: EffectType) = Element(id = id, kind = ElementKind.SHAPE, name = id, transform = Transform(x = x, size = 0.2f), mods = t.mapIndexed { i, k -> Effect.create(k).copy(id = "$id$i") })
    private val doc = AnimDoc(elements = listOf(el("Star", 0.3f, EffectType.PIXELATE, EffectType.GLOW), el("Moon", 0.7f, EffectType.GLOW, EffectType.GLOW), el("Sun", 0.5f, EffectType.GLOW)))

    @Test fun severalAtOnce() {
        open(doc); prefs.update { it.copy(panelHeightDp = 480) }; idle(20)
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun now(id: String) = vm.ui.value.doc.element(id)!!
        fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
            idle(20)
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(b)); java.io.File(dir, "several-$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.select("Sun"); click("Layers"); idle(10); click("Select several elements"); idle(5); click("Star"); click("Moon")
        assertEquals(setOf("Sun", "Star", "Moon"), vm.ui.value.picked); shot("hierarchy")
        // the header is in the color of a selection
        fun bar() = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888).let { root.draw(android.graphics.Canvas(it)); it.getPixel(root.width / 5, 8) }
        val teal = bar()
        assertTrue(android.graphics.Color.green(teal) > android.graphics.Color.red(teal) + 40)
        click("Moon"); assertEquals(setOf("Sun", "Star"), vm.ui.value.picked); assertTrue(vm.ui.value.selectedId in setOf("Sun", "Star")); click("Moon")
        click("Hide the selected"); assertTrue(listOf("Sun", "Star", "Moon").none { now(it).visible }); click("Show the selected")
        // the Element tab: about their middle, then each about itself; one undo step each
        click("Element"); idle(20); shot("transform")
        vm.moveGroup(EditorViewModel.GroupMove(scale = 0.9f), false); vm.moveGroup(EditorViewModel.GroupMove(scale = 0.5f), false); vm.groupMoved()
        assertEquals(0.4f, now("Star").transform.x, 1e-3f); assertEquals(0.6f, now("Moon").transform.x, 1e-3f); assertEquals(0.5f, now("Sun").transform.scale, 1e-3f)
        vm.undo(); assertEquals(0.3f, now("Star").transform.x, 0f)
        vm.moveGroup(EditorViewModel.GroupMove(turn = 90f), false); vm.groupMoved(); assertEquals(0.5f, now("Star").transform.x, 1e-3f); assertEquals(0.3f, now("Star").transform.y, 1e-3f); vm.undo()
        vm.moveGroup(EditorViewModel.GroupMove(y = 0.1f, scale = 2f), true); vm.groupMoved(); assertEquals(0.3f, now("Star").transform.x, 1e-3f); assertEquals(0.6f, now("Moon").transform.y, 1e-3f); vm.undo()
        // the effects they share
        click("Effects"); idle(20); find("On 3 of 3 elements"); find("On 1 of 3 elements"); shot("effects")
        vm.select("Sun"); vm.edit { d -> d.updateElement("Sun") { e -> e.updateMod("Sun0") { it.copy(opacity = 0.4f) } } }; idle(5)
        assertEquals(listOf(0.4f, 0.4f, 1f), listOf(now("Star").mods[1].opacity, now("Moon").mods[1].opacity, now("Moon").mods[0].opacity)); vm.undo()
        // each element's own
        click("Show this effect on each element"); idle(10); assertEquals("GLOW", vm.ui.value.fxOnly); find("Moon"); shot("each")
        vm.edit { d -> d.updateElement("Sun") { e -> e.updateMod("Sun0") { it.copy(opacity = 0.4f) } } }; idle(5); assertEquals(1f, now("Star").mods[1].opacity, 0f); vm.undo()
        click("All effects"); idle(5); assertNull(vm.ui.value.fxOnly)
        click("More (hold"); idle(10); find("On each element"); shot("popup"); click("Close the window")
        prefs.update { it.copy(sharedSingle = true) }; idle(10); shot("single"); prefs.update { it.copy(sharedSingle = false) }; idle(5)
        click("Delete the effect from 3"); idle(5); assertEquals(listOf(1, 1, 0), listOf("Star", "Moon", "Sun").map { now(it).mods.size }); vm.undo(); idle(5)
        vm.duplicatePicked(); idle(5); assertEquals(6, vm.ui.value.doc.elements.size); assertEquals(3, vm.ui.value.picked!!.size); vm.deletePicked(); idle(5)
        assertEquals(3, vm.ui.value.doc.elements.size); assertNull(vm.ui.value.picked); vm.undo(); vm.undo(); assertEquals(3, vm.ui.value.doc.elements.size)
    }
}
