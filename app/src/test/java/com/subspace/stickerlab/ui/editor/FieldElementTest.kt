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
        particlePart("Distance")
        // down to the Movement foldout
        repeat(8) { if (nodes().none { n -> text(n) == "Fields" && n.boundsInRoot.let { it.height > 0f && it.top > 360f && it.bottom < 700f } }) { drag(850f, 800f, 0f, -200f); idle() } }
        click("Fields"); idle()
        shot("system")
        assertTrue(nodes().joinToString { text(it) }, nodes().any { "Scene force fields" in text(it) })
    }

    private fun shot(name: String) {
        val dir = System.getenv("SHEET_DIR") ?: return
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
