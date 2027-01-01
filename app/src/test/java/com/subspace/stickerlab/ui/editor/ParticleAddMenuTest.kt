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

        open(AnimDoc(elements = listOf(Element(id = "s", name = "Pic", kind = ElementKind.IMAGE))))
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
        click("Nature"); click("Rain", 1); find("preview")
        assertEquals(setOf("Pic", "Rain"), names().toSet())
        click("Snow")
        assertEquals(1, nodes().count { text(it) == "preview" })
        assertEquals(setOf("Pic", "Snow"), names().toSet()); assertEquals("Snow", vm.ui.value.selected?.name)
        click("Close without keeping")
        assertEquals(before, vm.ui.value.doc); assertEquals(selected, vm.ui.value.selected?.id); assertTrue(!vm.ui.value.canUndo)
        // one page at a time, its sections one under the other; ✓ keeps it as one step to undo
        menu(); click("Nature")
        assertTrue(shown("Rain & snow") && shown("Sky & wind") && shown("Fog") && !shown("Fountain"))
        shot("particle-pages.png")
        click("Hail"); click("Keep")
        assertEquals(setOf("Pic", "Hail"), names().toSet()); assertTrue(vm.ui.value.canUndo && !vm.particleMenu.value)
        vm.undo(); assertEquals(listOf("Pic"), names())
        // tapped twice = kept; the empty one is called Particles
        menu(); click("Basic"); click("Empty system"); click("Empty system")
        assertEquals(setOf("Pic", "Particles"), names().toSet()); assertTrue(!vm.particleMenu.value)
    }

    /** As the effects: few pages, none crowded, no section twice. */
    @Test fun fewPages() {
        assertTrue(ParticlePresets.pages.size <= 6)
        for ((p, sections) in ParticlePresets.pages) { assertTrue(p, sections.size in 1..5); for ((t, l) in sections) assertTrue(t, l.size >= 3) }
        assertEquals(ParticlePresets.categories.size, ParticlePresets.categories.map { it.first }.toSet().size)
        for (pick in listOf(com.subspace.stickerlab.data.ParamPick.SHAPE, com.subspace.stickerlab.data.ParamPick.TRAIL, com.subspace.stickerlab.data.ParamPick.SHEET)) {
            val pages = lookPages(pick)
            assertTrue("$pick: ${pages.map { it.first }}", pages.size <= 8)
            // every category of the browser on one page, and none that is not there
            assertEquals(lookGroups(pick).map { it.first }.sorted(), pages.flatMap { it.second }.sorted())
        }
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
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
