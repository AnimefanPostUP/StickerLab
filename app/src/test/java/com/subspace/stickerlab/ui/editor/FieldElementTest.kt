package com.subspace.stickerlab.ui.editor

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticlePresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A force field in the hierarchy: added from the menu, set in its Element tab, listed on the particle systems it reaches. */
@RunWith(RobolectricTestRunner::class)
class FieldElementTest : RealEditor() {
    @Test fun addedSetAndListed() {
        open(AnimDoc(elements = listOf(ParticlePresets.element("Snow", "p"))))
        prefs.update { it.copy(panelHeightDp = 560) }; idle()
        val owner = (root as android.view.ViewGroup).getChildAt(0).findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeViewModelStoreOwner()!!
        val vm = ViewModelProvider(owner)[EditorViewModel::class.java]
        click("Add an element")
        val main = root
        try { root = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it !== main }; click("Swirl") } finally { root = main }
        idle()
        val f = vm.ui.value.selected!!
        assertEquals(ElementKind.FORCE_FIELD, f.kind); assertEquals(1, f.forceFields.size)
        // new elements go beside it, not into it
        vm.addText(); assertEquals(null, vm.ui.value.selected!!.parentId)
        vm.select(f.id); idle()
        click("Element"); click("Force field"); idle()
        shot("field")
        assertTrue(nodes().joinToString { text(it) }, nodes().any { "It moves the particles of Snow" in text(it) })
        vm.select("p"); idle()
        particlePart("Forces")
        // down to the fields
        repeat(8) { if (nodes().none { n -> text(n) == "Fields from" && n.boundsInRoot.let { it.height > 0f && it.top > 360f && it.bottom < 700f } }) { drag(850f, 800f, 0f, -200f); idle() } }
        shot("system")
        assertTrue(nodes().joinToString { text(it) }, nodes().any { "Scene force fields" in text(it) })
        // only the fields of an empty folder: none
        vm.addFolder(); val folder = vm.ui.value.selected!!.id; vm.select("p"); idle()
        click("The whole scene"); inMenu { click("Inside Folder") }; idle(); shot("system-folder")
        assertEquals(folder, vm.ui.value.doc.element("p")!!.fieldsFrom)
        assertTrue(com.subspace.stickerlab.anim.SceneFields.acting(vm.ui.value.doc, vm.ui.value.doc.element("p")!!).isEmpty())
        // fields of its own (an old project) become an element inside it
        val own = com.subspace.stickerlab.data.ForceField(strength = 0.4f)
        vm.edit { d -> d.updateElement("p") { it.copy(forceFields = listOf(own), fieldsFrom = "") } }; idle()
        repeat(6) { if (nodes().none { n -> text(n) == "Move to the hierarchy" && n.boundsInRoot.height > 0f }) { drag(850f, 800f, 0f, -200f); idle() } }
        click("Move to the hierarchy"); idle()
        assertTrue(vm.ui.value.doc.element("p")!!.forceFields.isEmpty())
        val moved = vm.ui.value.doc.elements.single { it.parentId == "p" }
        assertEquals(listOf(own), moved.forceFields); assertTrue(moved.fieldLocal)
    }

    private fun shot(name: String) {
        val dir = System.getenv("SHEET_DIR") ?: return
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
