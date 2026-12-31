package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleStack
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Several different particles in one system: added, put together on their own, shared out, copied, taken out. */
@RunWith(RobolectricTestRunner::class)
class ParticleKindsUiTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun severalParticles() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = com.subspace.stickerlab.data.Ids.new("p")
        vm.edit { d -> d.copy(elements = d.elements + com.subspace.stickerlab.data.Element(id = id, kind = ElementKind.PARTICLES, name = "Dust", particles = mapOf("shape" to 3f, "size" to 0.12f, "count" to 40f))) }
        vm.select(id); prefs.update { it.copy(panelHeightDp = 640) }; idle(20)
        fun el() = vm.ui.value.doc.element(id)!!
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Visual"); shot("pkinds-one.png")
        click("Add a particle"); idle(20)
        assertEquals(2, ParticleStack.kinds(el()).size); assertEquals(0, vm.shapeMenu.value)
        vm.closeShapeMenu(); idle(30)
        // another shape goes to the picked particle
        val second = ParticleStack.kinds(el())[1]
        click("Add a shape"); idle(10); vm.closeShapeMenu(); idle(30)
        assertEquals(2, ParticleStack.ofKind(el(), second).size); assertEquals(1, ParticleStack.ofKind(el(), "").size)
        vm.editSel { ParticleStack.setShare(it, second, 25f) }; idle(10)
        find("= 20%"); find("8 of 40"); find("80%"); shot("pkinds-two.png")
        click("Copy this particle"); idle(10)
        assertEquals(3, ParticleStack.kinds(el()).size); shot("pkinds-three.png")
        click("Delete this particle"); idle(10)
        assertEquals(listOf("", second), ParticleStack.kinds(el()))
        // the first one is picked now
        find("= 80%"); vm.editSel { it.copy(particles = it.particles + ("noise" to 0.6f) + ("noiseFreq" to 0.3f) + ("speed" to 0.9f)) }
        click("Movement"); idle(5); click("Forces"); idle(5); click("Show on the preview"); idle(20)
        assertEquals(true, prefs.settings.value.noiseOverlay); find("White, dashed")
        repeat(60) { if (vm.overlay.value.noise.isEmpty()) idle(5) }
        assertEquals(false, vm.overlay.value.noise.isEmpty()); shot("noise-overlay.png")
        vm.editSel { it.copy(particles = it.particles + ("trail" to 1f) + ("trailColor" to 6f) + ("trailLen" to 0.3f)) }
        click("Trail"); idle(10); find("Trail color 1"); shot("trail-color.png")
    }
}
