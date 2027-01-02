package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The shapes a particle is put together from: added, blended, dragged into another order, placed, taken out. */
@RunWith(RobolectricTestRunner::class)
class ParticleShapeListTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun type(t: String) {
        val f = nodes().last { androidx.compose.ui.semantics.SemanticsActions.SetText in it.config }
        f.config[androidx.compose.ui.semantics.SemanticsActions.SetText].action!!(androidx.compose.ui.text.AnnotatedString(t)); idle(20)
    }

    @Test fun shapesPutTogether() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = com.subspace.stickerlab.data.Ids.new("p")
        vm.edit { d -> d.copy(elements = d.elements + com.subspace.stickerlab.data.Element(id = id, kind = ElementKind.PARTICLES, name = "Dust", particles = mapOf("shape" to 3f, "size" to 0.12f))) }
        vm.select(id); prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        fun el() = vm.ui.value.doc.element(id)!!
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        particlePart("Shape"); find("Add a particle"); assertTrue(runCatching { find("Spritesheet:") }.isFailure)
        // the menu opens for the new one; what is picked there is its shape, not the system's
        click("Add a shape"); idle(20)
        assertEquals(2, ParticleStack.of(el()).size); assertEquals(0, vm.shapeMenu.value)
        click("Search"); idle(10); type("star"); idle(10); click("Star 4"); idle(10); shot("pshape-menu.png")
        val star = com.subspace.stickerlab.data.ParticleSpecs.SHAPES.indexOf("Star 4")
        assertEquals(star, ParticleStack.of(el())[1].shape); assertEquals(3f, el().particle("shape"), 0f)
        vm.closeShapeMenu(); idle(30)
        find("2 shapes"); shot("pshape-list.png")
        // its blend
        click("Normal"); idle(5); inMenu { click("Cut out"); idle(5); shot("pshape-blend.png") }
        assertEquals("Cut out", ParticleStack.BLENDS[ParticleStack.of(el())[1].blend].first)
        inMenu { click("Cut out") }; idle(10)
        // the star (in front, on top) dragged under the heart
        val own = ParticleStack.of(el())[1].id
        find("Drag Star").boundsInRoot.center.let { drag(it.x, it.y, 0f, 420f, rest = 250) }; idle(10)
        assertEquals(listOf(own, ""), ParticleStack.of(el()).map { it.id }); shot("pshape-moved.png")
        // placed by dragging on the picture
        val at = find("Picked particle").boundsInRoot
        drag(at.center.x, at.center.y, 40f, 0f, rest = 250); idle(10)
        assertTrue("${ParticleStack.of(el())}", ParticleStack.of(el()).any { it.x > 0.1f })
        // the system's own one taken out: the star is all there is
        val id0 = ParticleStack.of(el()).last().id
        click("Copy this shape"); idle(10); assertEquals(3, ParticleStack.of(el()).size); shot("pshape-three.png")
        click("Delete this shape"); idle(10); assertEquals(2, ParticleStack.of(el()).size); assertEquals(id0, ParticleStack.of(el()).last().id)
        click("Heart"); idle(5); click("Delete this shape"); idle(10)
        assertEquals(star.toFloat(), el().particle("shape"), 0f); assertTrue(ParticleStack.of(el()).size == 1)
    }
}
