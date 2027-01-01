package com.subspace.stickerlab.ui.editor

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.compose.ui.graphics.asAndroidBitmap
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

@RunWith(RobolectricTestRunner::class)
class ParticleChangeMenuTest : RealEditor() {
    /** From a system's own tab: the same menu, what is picked replaces its settings; ✕ puts them back, ✓ is one step to undo. */
    @Test fun changesTheSelectedSystem() {
        val mine = com.subspace.stickerlab.data.ForceField(id = "mine", x = 0.123f)
        val el = ParticlePresets.element("Fountain", "p").copy(name = "Mine", forceFields = listOf(mine))
        open(AnimDoc(elements = listOf(el)))
        prefs.update { it.copy(panelHeightDp = 560) }; idle()
        val owner = (root as android.view.ViewGroup).getChildAt(0).findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeViewModelStoreOwner()!!
        val vm = ViewModelProvider(owner)[EditorViewModel::class.java]
        fun now() = vm.ui.value.doc.element("p")!!
        val rain = ParticlePresets.element("Rain", "x").particles
        // (the first test of a run: the project takes a while to load)
        for (i in 0 until 60) { if (vm.ui.value.doc.element("p") != null) break; idle(20) }
        vm.select("p"); idle(20)
        val before = vm.ui.value.doc
        click("Element"); particlePart("General"); click("Browse")
        find("Ready-made particles")
        click("Nature"); click("Rain", 1); find("preview")
        assertEquals(rain, now().particles); assertEquals("Mine", now().name); assertEquals(listOf(mine), now().forceFields)
        assertEquals(before.elements.size, vm.ui.value.doc.elements.size)
        click("Close without keeping")
        assertEquals(before, vm.ui.value.doc); assertTrue(!vm.ui.value.canUndo)
        click("Browse"); click("Nature"); click("Rain", 1); click("Keep")
        assertEquals(rain, now().particles); assertTrue(!vm.particleMenu.value)
        vm.undo(); assertEquals(before, vm.ui.value.doc)
        // a field that came with one goes with it
        val with = com.subspace.stickerlab.data.MorePresets.fields.keys.first()
        val turned = ParticlePresets.onto(el, ParticlePresets.element(with, "a"))
        assertEquals(2, turned.forceFields.size)
        assertEquals(listOf(mine), ParticlePresets.onto(turned, ParticlePresets.element("Rain", "b")).forceFields)
        System.getenv("SHEET_DIR")?.let { d -> idle(20); root.draw(android.graphics.Canvas(sheet)); java.io.File(d, "readymade.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
