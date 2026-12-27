package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A value's popup: random over the loop, or a curve, or neither; a particle setting random for every particle. */
@RunWith(RobolectricTestRunner::class)
class RandomPopupTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun randomFromThePopup() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = com.subspace.stickerlab.data.Ids.new("p")
        vm.edit { d -> d.copy(elements = d.elements + com.subspace.stickerlab.data.Element(id = id, kind = ElementKind.PARTICLES, name = "Dust", particles = mapOf("emitter" to 3f))) }
        vm.select(id); prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        fun modes() = vm.ui.value.doc.drivers.map { it.mode }
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Emission"); click("Emitter"); click("0.30"); idle(10)
        click("Random"); idle(10); find("Between"); shot("rnd-popup.png")
        assertEquals(listOf(DriveMode.RANDOM), modes())
        click("∿ Curve"); idle(10); assertEquals(listOf(DriveMode.MULTIPLY), modes())
        click("Random"); idle(10); assertEquals(listOf(DriveMode.RANDOM), modes())
        click("Random"); idle(10); assertTrue(modes().isEmpty())
    }

    @Test fun modesOfAParticleSetting() {
        val el = com.subspace.stickerlab.data.Element(id = "p", kind = ElementKind.PARTICLES)
        assertTrue(ParticleSpecs.randomField(ParticleSpecs.setRandom(el, "opacity", true), "opacity") != null)
    }
}
