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
        click("General"); find("Browse"); shot("ptabs-general.png")
        // the name stands under the bar of icons; how particles blend is picked by pictures
        assertTrue(find("General", 1).boundsInRoot.top >= find("General").boundsInRoot.bottom)
        vm.editSel { it.copy(particles = it.particles + ("shape" to com.subspace.stickerlab.data.ParticleSpecs.SHAPES.indexOf("Heart").coerceAtLeast(1).toFloat())) }; idle(20)
        // (how they blend is among the colors)
        click("Visual"); click("Color"); find("Blending of the particles")
        click("Normal"); inMenu { click("Screen") }; assertEquals(2, com.subspace.stickerlab.data.particleBlendIndex(vm.ui.value.doc.element(id)!!))
        inMenu { click("Add") }; assertEquals(1, com.subspace.stickerlab.data.particleBlendIndex(vm.ui.value.doc.element(id)!!))
        inMenu { idle(60); shot("ptabs-blendmenu.png"); click("Add") }; shot("ptabs-blend.png")
        click("Emission"); find("Emitter"); find("Direction"); shot("ptabs-emission.png")
        // (no name between the bars: the icon and the group's button only)
        assertEquals(2, nodes().count { text(it) == "Emission" && !it.boundsInRoot.isEmpty })
        // the emitter by pictures, its size by the handles on the preview
        fun el() = vm.ui.value.doc.element(id)!!
        click("Emitter"); click("Point"); inMenu { idle(60); shot("ptabs-emittermenu.png"); click("Area"); click("Area") }; idle(10); shot("ptabs-emitter.png")
        assertEquals(3f, el().particle("emitter"), 0f)
        // (the system stands in the middle of the frame, 196 px large here; its handles 14 px outside)
        val half = 0.3f / 2f * 196f * el().transform.size * el().transform.scale
        drag(430f + half + 14f, 174f, 20f, 0f); idle(5)
        assertTrue("${el().particle("emitW")}", el().particle("emitW") > 0.4f); assertEquals(0.3f, el().particle("emitH"), 0f)
        // the direction and the spread on their circles, side by side; random with its range
        click("Direction"); val dial = find("Spread", 0).boundsInRoot; assertTrue("$dial", dial.left > 400f)
        shot("ptabs-direction.png")
        // (the arrow turned to the right: a quarter more, and as fast as before)
        val speed = el().particle("speed")
        val mark = vm.overlay.value.emitter!!
        val far = mark.distance * 196f * mark.ax.first; val len = 196f * 0.36f * far / (far + 196f * 0.45f) + 26f
        drag(430f, 174f - len, len, len); idle(5)
        assertEquals(0f, el().particle("direction"), 3f); assertEquals(speed, el().particle("speed"), 0.06f)
        click("Random Direction"); idle(5); assertTrue(com.subspace.stickerlab.data.ParticleSpecs.randomField(el(), "direction") != null); shot("ptabs-direction2.png")
        click("One Direction"); assertTrue(com.subspace.stickerlab.data.ParticleSpecs.randomField(el(), "direction") == null)
        assertTrue(nodes().none { text(it) == "Speed + lifetime" })
        click("Movement"); click("Distance"); shot("ptabs-distance.png")
        // by distance or by speed and lifetime: as far as before
        val before = el().particle("speed"); click("Speed + lifetime"); assertEquals(1f, el().particle("flyMode"), 0f)
        assertEquals(before, el().particle("speed") * com.subspace.stickerlab.data.ParticleSpecs.farPerSpeed(el()), 0.01f)
        idle(10); shot("ptabs-speed0.png"); click("Random Lifetime"); assertTrue(com.subspace.stickerlab.data.ParticleSpecs.randomField(el(), "life") != null); shot("ptabs-speed.png"); click("One Lifetime")
        assertTrue("one part at a time", nodes().none { text(it).startsWith("Browse") || text(it) == "Emitter" })
        click("Forces"); find("Behavior"); find("Noise detail")
        // every setting that can be: random and back (in any order, some together)
        fun turn(vararg keys: String) { for (on in listOf(true, false)) for (k in if (on) keys.toList() else keys.reversed()) { vm.editSel { com.subspace.stickerlab.data.ParticleSpecs.setRandom(it, k, on) }; idle(3) } }
        turn("gravity", "gravityDir", "noise", "noiseFreq"); click("Spin"); turn("spinDrag"); find("Angular drag"); click("Behavior"); turn("stretch")
        click("Distance"); turn("life", "drag", "direction"); vm.editSel { it.copy(particles = it.particles + ("life" to 0.5f)) }; idle(3)
        click("Distance", 1); idle(5); assertEquals(0f, el().particle("flyMode"), 0f); find("Lifetime"); turn("life", "drag"); click("Forces"); find("Noise detail")
        // its groups stay on top too, and each starts at its top
        val groups = top("Behavior")
        drag(500f, 860f, 0f, -300f); assertEquals(groups, top("Behavior"), 0.5f); shot("ptabs-groups.png")
        click("Behavior"); find("Stretch"); assertTrue(top("Behavior") == groups && find("Stretch").boundsInRoot.top > groups)
        click("Trail"); find("Switch the trail on")
        click("Visual"); click("Shape"); find("Add a particle")
        find("Add a particle"); find("Heart")
        shot("ptabs-visual.png")
        click("Color"); val modes = com.subspace.stickerlab.data.ParticleSpecs.COLOR_MODES
        click(modes[1]); inMenu { find("Each line is a particle"); click(modes[4]) }; assertEquals(4f, vm.ui.value.doc.element(id)!!.particle("colorMode"), 0f); inMenu { idle(60); shot("ptabs-colormenu.png"); click(modes[4]) }; shot("ptabs-color.png")
        // the settings scroll, the bar stays
        val bar = top("General"); val browse = find("Random color").boundsInRoot
        drag(browse.center.x, 860f, 0f, -300f)
        assertEquals(bar, top("General"), 0.5f)
        assertTrue("$browse", nodes().none { text(it) == "Random color" && it.boundsInRoot.top == browse.top && !it.boundsInRoot.isEmpty })
        shot("ptabs-scrolled.png")
        click("Anchor"); find("Anchor", 1)
        click("Rendering"); click("Transform"); find("Scale X")
    }
}
