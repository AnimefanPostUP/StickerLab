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

/** The menu of new particle systems: a tap tries one in the scene, ✕ takes it out, ✓ keeps it; categories and pictures. */
@RunWith(RobolectricTestRunner::class)
class ParticleAddMenuTest : RealEditor() {
    @Test fun triesAndKeeps() {
        // every ready-made system is in the menu, once, and its preview draws something
        assertEquals((ParticleSpecs.PRESETS.map { it.first } + ParticlePresets.EMPTY).sorted(), ParticlePresets.names.sorted())
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val strips = ParticlePresets.names.map { n -> StylePreviews.particles(app, n)!! }
        for ((k, s) in strips.withIndex()) assertTrue(ParticlePresets.names[k], drawn(s.image) > 200)
        System.getenv("SHEET_DIR")?.let { sheet(java.io.File(it), strips.map { s -> s.image }) }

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
        click("Weather"); click("Rain"); find("preview")
        assertEquals(setOf("Pic", "Rain"), names().toSet())
        click("Snow")
        assertEquals(1, nodes().count { text(it) == "preview" })
        assertEquals(setOf("Pic", "Snow"), names().toSet()); assertEquals("Snow", vm.ui.value.selected?.name)
        click("Close without keeping")
        assertEquals(before, vm.ui.value.doc); assertEquals(selected, vm.ui.value.selected?.id); assertTrue(!vm.ui.value.canUndo)
        // one category at a time; ✓ keeps it as one step to undo
        menu(); click("Weather")
        assertTrue(shown("Fog") && !shown("Fountain"))
        click("Fog"); click("Keep")
        assertEquals(setOf("Pic", "Fog"), names().toSet()); assertTrue(vm.ui.value.canUndo && !vm.particleMenu.value)
        vm.undo(); assertEquals(listOf("Pic"), names())
        // tapped twice = kept; the empty one is called Particles
        menu(); click("Basics"); click("Empty system"); click("Empty system")
        assertEquals(setOf("Pic", "Particles"), names().toSet()); assertTrue(!vm.particleMenu.value)
    }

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
        click("Element"); click("Particles"); click("Browse")
        find("Ready-made particles")
        click("Weather"); click("Rain"); find("preview")
        assertEquals(rain, now().particles); assertEquals("Mine", now().name); assertEquals(listOf(mine), now().forceFields)
        assertEquals(before.elements.size, vm.ui.value.doc.elements.size)
        click("Close without keeping")
        assertEquals(before, vm.ui.value.doc); assertTrue(!vm.ui.value.canUndo)
        click("Browse"); click("Weather"); click("Rain"); click("Keep")
        assertEquals(rain, now().particles); assertTrue(!vm.particleMenu.value)
        vm.undo(); assertEquals(before, vm.ui.value.doc)
        // a field that came with one goes with it
        val with = com.subspace.stickerlab.data.MorePresets.fields.keys.first()
        val turned = ParticlePresets.onto(el, ParticlePresets.element(with, "a"))
        assertEquals(2, turned.forceFields.size)
        assertEquals(listOf(mine), ParticlePresets.onto(turned, ParticlePresets.element("Rain", "b")).forceFields)
        System.getenv("SHEET_DIR")?.let { d -> idle(20); root.draw(android.graphics.Canvas(sheet)); java.io.File(d, "readymade.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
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

    /** The previews as contact sheets of 20 strips (to look at them). */
    private fun sheet(dir: java.io.File, images: List<androidx.compose.ui.graphics.ImageBitmap>) {
        dir.mkdirs()
        images.chunked(20).forEachIndexed { n, part ->
            val h = 84
            val b = android.graphics.Bitmap.createBitmap(1500, h * part.size, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b); c.drawColor(0xFF2E2E38.toInt())
            val p = android.graphics.Paint().apply { color = -1; textSize = 18f; isFilterBitmap = true }
            part.forEachIndexed { i, im ->
                val a = im.asAndroidBitmap()
                val w = a.width * h / a.height
                c.drawBitmap(a, null, android.graphics.Rect(200, i * h, 200 + w, i * h + h), p)
                c.drawText(ParticlePresets.names[n * 20 + i], 6f, i * h + 48f, p)
            }
            java.io.File(dir, "presets$n.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun drawn(b: androidx.compose.ui.graphics.ImageBitmap): Int {
        val px = IntArray(b.width * b.height); b.readPixels(px)
        return px.count { (it ushr 24) > 24 }
    }
}
