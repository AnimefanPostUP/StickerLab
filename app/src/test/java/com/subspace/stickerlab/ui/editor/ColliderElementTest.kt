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

/** A Collider: added from the menu, set in its Element tab. */
@RunWith(RobolectricTestRunner::class)
class ColliderElementTest : RealEditor() {
    @Test fun aColliderIsAddedAndSet() {
        open(AnimDoc(elements = listOf(ParticlePresets.element("Snow", "p"))))
        prefs.update { it.copy(panelHeightDp = 560) }; idle()
        val owner = (root as android.view.ViewGroup).getChildAt(0).findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeViewModelStoreOwner()!!
        val vm = ViewModelProvider(owner)[EditorViewModel::class.java]
        click("Add an element")
        val main = root
        try { root = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it !== main }; idle(); shot("addmenu"); click("Ground") } finally { root = main }
        idle()
        val c = vm.ui.value.selected!!
        assertEquals(ElementKind.COLLIDER, c.kind); assertEquals(com.subspace.stickerlab.data.ColliderSettings.GROUND, c.collider.shape)
        click("Element"); click("Collider"); idle()
        shot("collider")
        assertTrue(nodes().joinToString { text(it) }, nodes().any { "It stops the particles of Snow" in text(it) })
        click("Bones"); idle()
    }

    private fun shot(name: String) {
        val dir = System.getenv("SHEET_DIR") ?: return
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b))
        java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
