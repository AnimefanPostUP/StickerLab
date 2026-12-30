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
        click("Mode Random"); idle(10); find("Random values over the loop"); shot("rnd-popup.png")
        assertEquals(listOf(DriveMode.RANDOM), modes())
        fun dr() = vm.ui.value.doc.drivers.single()
        // its rows: one end dragged, new values, the way between them
        val r = dr()
        click("Max higher by 0.1"); assertEquals(r.hi + 0.1f, dr().hi, 1e-4f); assertEquals(r.lo, dr().lo, 0f)
        find("Random slider").boundsInRoot.let { b -> drag(b.right - 4f, b.center.y, -b.width / 3, 0f) }; assertTrue(dr().hi < r.hi + 0.1f); assertEquals(r.lo, dr().lo, 0f)
        click("New random values"); assertTrue(dr().seed != r.seed); click("Jumps"); assertEquals(com.subspace.stickerlab.data.CurveShape.STEPS, dr().shape)
        click("Hide the curve"); assertTrue(nodes().none { text(it).startsWith("Random values over") }); click("Show the curve")
        val random = dr()
        // a curve, and back: each keeps its settings; switched to the plain value, nothing moves
        click("Mode Curve"); idle(10); assertEquals(listOf(DriveMode.MULTIPLY), modes()); click("Input"); assertEquals(DriveMode.INPUT, dr().mode); shot("curve-popup.png")
        click("Mode Random"); idle(10); assertEquals(listOf(DriveMode.RANDOM), modes()); assertEquals(random.copy(other = null), dr().copy(other = null))
        click("Mode Curve"); idle(10); assertEquals(DriveMode.INPUT, dr().mode)
        click("Mode Value"); idle(10); assertTrue(!dr().on); find("Free")
        click("Reset: "); idle(10); assertTrue(modes().isEmpty())
    }

    @Test fun modesOfAParticleSetting() {
        val el = com.subspace.stickerlab.data.Element(id = "p", kind = ElementKind.PARTICLES)
        assertTrue(ParticleSpecs.randomField(ParticleSpecs.setRandom(el, "opacity", true), "opacity") != null)
    }
}
