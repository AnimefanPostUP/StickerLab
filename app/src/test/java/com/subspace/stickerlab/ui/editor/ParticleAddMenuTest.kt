package com.subspace.stickerlab.ui.editor

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import com.subspace.stickerlab.anim.StylePreviews
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticlePresets
import com.subspace.stickerlab.data.ParticleSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The menu of new particle systems: a tap tries one in the scene, ✕ takes it out, ✓ keeps it; categories and pictures. */
@RunWith(RobolectricTestRunner::class)
class ParticleAddMenuTest : RealEditor() {
    @Test fun triesAndKeeps() {
        // every ready-made system is in the menu, once, and its preview draws something
        assertEquals((ParticleSpecs.PRESETS.map { it.first } + ParticlePresets.EMPTY).sorted(), ParticlePresets.names.sorted())
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val strips = ParticlePresets.names.map { n -> StylePreviews.particles(app, n)!! }
        for ((k, s) in strips.withIndex()) assertTrue(ParticlePresets.names[k], drawn(s.image) > 200)

        open(AnimDoc(elements = listOf(Element(id = "s", name = "Pic", kind = ElementKind.STICKER))))
        prefs.update { it.copy(panelHeightDp = 560) }; idle()
        fun shown(t: String) = nodes().any { text(it) == t }
        fun menu() { click("Add an element"); inPopup("Particle…") }
        val owner = (root as android.view.ViewGroup).getChildAt(0).findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeViewModelStoreOwner()!!
        val vm = ViewModelProvider(owner)[EditorViewModel::class.java]
        fun names() = vm.ui.value.doc.elements.filter { it.kind != ElementKind.CAMERA }.map { it.name }
        val before = vm.ui.value.doc; val selected = vm.ui.value.selected?.id
        menu()
        find("Fountain")
        // tried: in the scene, selected and marked; another one takes its place; ✕ leaves the project as it was
        click("Rain"); find("preview")
        assertEquals(setOf("Pic", "Rain"), names().toSet())
        click("Snow")
        assertEquals(1, nodes().count { text(it) == "preview" })
        assertEquals(setOf("Pic", "Snow"), names().toSet()); assertEquals("Snow", vm.ui.value.selected?.name)
        click("Close without keeping")
        assertEquals(before, vm.ui.value.doc); assertEquals(selected, vm.ui.value.selected?.id); assertTrue(!vm.ui.value.canUndo)
        // one category at a time; ✓ keeps it as one step to undo
        menu(); click("Weather")
        assertTrue(shown("Fog") && !shown("Confetti"))
        click("Fog"); click("Keep")
        assertEquals(setOf("Pic", "Fog"), names().toSet()); assertTrue(vm.ui.value.canUndo && !vm.particleMenu.value)
        vm.undo(); assertEquals(listOf("Pic"), names())
        // tapped twice = kept; the empty one is called Particles
        menu(); click("Basics"); click("Empty system"); click("Empty system")
        assertEquals(setOf("Pic", "Particles"), names().toSet()); assertTrue(!vm.particleMenu.value)
    }

    /** Taps [t] in an open popup (a window of its own). */
    private fun inPopup(t: String) {
        val main = root
        try {
            root = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it !== main }
            click(t)
        } finally { root = main }
        idle()
    }

    private fun drawn(b: androidx.compose.ui.graphics.ImageBitmap): Int {
        val px = IntArray(b.width * b.height); b.readPixels(px)
        return px.count { (it ushr 24) > 24 }
    }
}
