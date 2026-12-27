package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.ElementKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A particle system's settings: a part per icon in the bar on top, which stays there while they scroll. */
@RunWith(RobolectricTestRunner::class)
class ParticleTabsTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun aPartPerIcon() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = com.subspace.stickerlab.data.Ids.new("p")
        vm.edit { d -> d.copy(elements = d.elements + com.subspace.stickerlab.data.Element(id = id, kind = ElementKind.PARTICLES, name = "Dust")) }
        vm.select(id); prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("General"); find("Browse"); find("Rendering"); shot("ptabs-general.png")
        // the name stands under the bar of icons; how particles blend is picked by pictures
        assertTrue(find("General", 1).boundsInRoot.top >= find("General").boundsInRoot.bottom)
        vm.editSel { it.copy(particles = it.particles + ("shape" to com.subspace.stickerlab.data.ParticleSpecs.SHAPES.indexOf("Heart").coerceAtLeast(1).toFloat())) }; idle(20)
        click("Screen"); assertEquals(2, com.subspace.stickerlab.data.particleBlendIndex(vm.ui.value.doc.element(id)!!))
        click("Add (light)"); assertEquals(1, com.subspace.stickerlab.data.particleBlendIndex(vm.ui.value.doc.element(id)!!))
        shot("ptabs-blend.png")
        click("Emission"); find("Emitter"); find("Direction"); shot("ptabs-emission.png")
        assertTrue("one part at a time", nodes().none { text(it).startsWith("Browse") || text(it) == "Forces" })
        click("Movement"); find("Forces"); find("Behavior")
        // its groups stay on top too, and each starts at its top
        val groups = top("Behavior")
        drag(500f, 860f, 0f, -300f); assertEquals(groups, top("Behavior"), 0.5f); shot("ptabs-groups.png")
        click("Behavior"); find("Stretch"); assertTrue(top("Behavior") == groups && find("Stretch").boundsInRoot.top > groups)
        click("Trail"); find("Switch the trail on")
        click("Visual"); find("Shape:")
        find("Shape: Heart"); find("Spritesheet: none")
        shot("ptabs-visual.png")
        click("Color"); find("Each line is a particle"); val modes = com.subspace.stickerlab.data.ParticleSpecs.COLOR_MODES
        click(modes[4]); assertEquals(4f, vm.ui.value.doc.element(id)!!.particle("colorMode"), 0f); shot("ptabs-color.png")
        click("Shape")
        // the settings scroll, the bar stays
        click("General"); idle(10)
        val bar = top("General"); val browse = find("Browse").boundsInRoot
        drag(browse.center.x, 860f, 0f, -300f)
        assertEquals(bar, top("General"), 0.5f)
        assertTrue("$browse", nodes().none { text(it).startsWith("Browse") && it.boundsInRoot.top == browse.top && !it.boundsInRoot.isEmpty })
        shot("ptabs-scrolled.png")
        click("Anchor"); find("Anchor", 1)
        click("Transform"); find("Scale X")
    }
}
