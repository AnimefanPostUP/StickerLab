package com.subspace.stickerlab.ui.editor

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The … menu of the mini hierarchy: whole elements cut, copied and pasted, and the rest of it. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class MiniHierarchyMenuTest : RealEditor() {
    private fun el(id: String, x: Float, parent: String? = null, vararg t: EffectType) =
        Element(id = id, kind = ElementKind.SHAPE, name = id, parentId = parent, transform = Transform(x = x, size = 0.2f), mods = t.mapIndexed { i, k -> Effect.create(k).copy(id = "$id$i") })

    @Test fun theMenu() {
        open(AnimDoc(elements = listOf(el("Star", 0.3f, null, EffectType.GLOW), el("Dot", 0.6f, "Star"), el("Moon", 0.7f)))); prefs.update { it.copy(panelHeightDp = 480) }; idle(20)
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun doc() = vm.ui.value.doc
        fun names() = doc().elements.map { it.name }
        fun shot(name: String, v: android.view.View) = System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b)); java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun menu(what: String) { click("More for the selected"); idle(10); inMenu { click(what) }; idle(10) }
        click("Element"); idle(20); vm.select("Star"); idle(5); shot("mini-bar", root)
        click("More for the selected"); idle(10); inMenu { click("Copy") }; idle(5)
        // beside it: with its content, where it was, by new names
        menu("Paste"); assertEquals(5, doc().elements.size)
        val star = vm.ui.value.selected!!
        assertTrue(star.id != "Star" && star.name.startsWith("Star")); assertEquals(0.3f, star.transform.x, 0f); assertNull(star.parentId)
        assertEquals(1, doc().siblings(star.id).size); assertTrue(star.mods[0].id != "Star0")
        vm.undo(); idle(5); assertEquals(3, doc().elements.size)
        // inside another one
        vm.select("Moon"); idle(5); menu("Paste inside"); assertEquals("Moon", vm.ui.value.selected!!.parentId); vm.undo()
        // cut goes with its content and comes back
        vm.select("Star"); idle(5); menu("Cut"); assertEquals(listOf("Moon"), names())
        menu("Paste"); assertEquals(setOf("Moon", "Star", "Dot"), names().toSet()); vm.undo(); vm.undo(); idle(5); assertEquals(listOf("Star", "Dot", "Moon"), names())
        // several together
        vm.select("Star"); idle(5); menu("Select several"); click("Moon"); idle(5); assertEquals(setOf("Star", "Moon"), vm.ui.value.picked); shot("mini-several", root)
        menu("Duplicate"); assertEquals(6, doc().elements.size); vm.undo(); vm.pickSeveral(false); vm.select("Star"); vm.pickSeveral(true); vm.tapElement("Moon"); idle(5)
        menu("Put in folder"); val fo = vm.ui.value.selected!!; assertEquals(ElementKind.FOLDER, fo.kind); assertNull(vm.ui.value.picked)
        assertEquals(listOf("Star", "Moon").toSet(), doc().siblings(fo.id).map { it.id }.toSet()); assertEquals(0.7f, doc().element("Moon")!!.transform.x, 1e-3f); vm.undo(); idle(5)
        assertEquals(3, doc().elements.size)
        // effects onto another
        vm.pickSeveral(false); vm.select("Star"); idle(5); menu("Copy effects"); vm.select("Moon"); idle(5); menu("Paste effects"); assertEquals(1, doc().element("Moon")!!.mods.size)
        menu("Rename"); assertNotNull(inMenu { find("Name") })
        // (the menu's window is not drawn here: what is in it, on the screen)
        System.getenv("SHEET_DIR")?.let {
            vm.select("Star")
            c.setContent { androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) { androidx.compose.material3.Surface { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.requiredWidth(340.dp)) { com.subspace.stickerlab.ui.common.CategoryColumns(moreEntries(vm.ui.value, vm) {}, 2) {} } } } }
            idle(20); shot("mini-menu", root)
        }
    }
}
