package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A shape or a picture as the emitter, picked in Emission › Emitter (#49). */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ShapeEmitterUiTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pickedAndSet() {
        open(); prefs.update { it.copy(panelHeightDp = 560) }
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        vm.edit { d -> d.copy(elements = d.elements + Element(id = "star", kind = ElementKind.SHAPE, name = "My star") + Element(id = "dust", kind = ElementKind.PARTICLES, name = "Dust")) }
        vm.select("dust"); idle(20)
        fun el() = vm.ui.value.doc.element("dust")!!
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Emission"); click("Emitter"); click("Point")
        inMenu { idle(30); shot("em-menu.png"); click("Shape"); click("Shape") }; idle(20)
        assertEquals(ParticleSpecs.EMITTER_SHAPE.toFloat(), el().particle("emitter"), 0f)
        find("Emitter width"); find("Skin facing"); assertTrue(vm.overlay.value.emitter!!.let { it.skin.size > 40 && it.hasWidth && it.hasHeight })
        shot("em-shape.png")
        click("On its outer skin"); find("Skin thickness")
        vm.editSel { it.copy(particles = it.particles + ("skinWidth" to 90f)) }; idle(20); shot("em-skin.png")
        vm.editSel { withEmitter(vm.ui.value.doc, it, ParticleSpecs.EMITTER_PICTURE) }; idle(20)
        // (one is picked by itself)
        assertTrue(vm.ui.value.doc.element(el().particleEmitter)!!.kind.pictured)
        click("My star", 1); assertEquals("star", el().particleEmitter); idle(20)
        assertTrue(vm.overlay.value.emitter!!.skin.isNotEmpty()); shot("em-picture.png")
        click("On the picture"); assertTrue(nodes().none { text(it) == "Emitter width" }); assertTrue(!vm.overlay.value.emitter!!.hasWidth)
        click("Direction"); click("Skin"); find("Skin: Direction"); assertTrue(vm.overlay.value.emitter!!.direction == null); shot("em-direction.png")
    }
}
