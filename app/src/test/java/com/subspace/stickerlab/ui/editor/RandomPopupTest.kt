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
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w860dp-h892dp-port-night-mdpi", application = android.app.Application::class)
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
        fun drivers() = vm.ui.value.doc.drivers
        fun dr() = drivers().first { it.mode == DriveMode.RANDOM }
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Emission"); click("Emitter"); click("0.30"); idle(10); root.draw(android.graphics.Canvas(sheet)); idle(10); inMenu { click("Property panel") }; idle(20); shot("boxes.png")
        click("Value settings"); idle(10)
        click("Random off"); idle(10); find("Random values over the loop"); shot("rnd-popup.png")
        // its rows: one end dragged, new values, the way between them
        val r = dr()
        click("Max higher by 0.1"); assertEquals(r.hi + 0.1f, dr().hi, 1e-4f); assertEquals(r.lo, dr().lo, 0f)
        find("Random slider").boundsInRoot.let { b -> drag(b.right - 4f, b.center.y, -b.width / 3, 0f) }; assertTrue(dr().hi < r.hi + 0.1f); assertEquals(r.lo, dr().lo, 0f)
        click("New random values"); assertTrue(dr().seed != r.seed); click("Jumps"); assertEquals(com.subspace.stickerlab.data.CurveShape.STEPS, dr().shape); click("Smooth")
        find("Halve Max").boundsInRoot.center.let { drag(it.x, it.y, 0f, -130f) }; idle(20); shot("rnd-graph.png")
        // the high curve: a joint put into it, dragged, dragged out again
        find("Random values over the loop").boundsInRoot.let { b ->
            drag(b.left + b.width * 0.2f, b.center.y, 0f, b.height * 0.2f, rest = 100); assertEquals(2, dr().high.size); assertEquals(0.2f, dr().high[0].x, 0.05f); assertTrue(dr().high[0].y in 0.1f..0.45f)
        }
        click("Low curve"); find("Random values over the loop").boundsInRoot.let { b -> drag(b.center.x, b.bottom - 10f, 0f, -b.height * 0.2f, rest = 100) }; assertEquals(1, dr().low.size)
        click("Distribution"); idle(10); click("Distribution: Middle"); assertEquals(4, dr().dist.size); shot("rnd-dist.png")
        click("Hide the curve"); assertTrue(nodes().none { text(it).startsWith("Random values over") }); click("Show the curve")
        // a curve as well: both are on; what is switched off keeps its settings
        val random = dr()
        click("Random settings"); click("Curve off"); idle(10); assertEquals(setOf(DriveMode.RANDOM, DriveMode.MULTIPLY), drivers().filter { it.on }.map { it.mode }.toSet())
        click("Random on"); idle(10); shot("curve-popup.png"); assertEquals(random.copy(on = false), dr()); click("Input"); assertEquals(DriveMode.INPUT, drivers().first { it.on }.mode)
        click("Random off"); idle(10); assertEquals(random, dr()); click("Random settings"); idle(10)
        // shown in the menu too: single parts, all of a box, none
        fun parts() = com.subspace.stickerlab.data.MenuParts.of(vm.ui.value.doc, random.path)
        click("In the menus: lowest and highest"); assertEquals(listOf("slider", "random.ends"), parts())
        click("In the menus: all of it", 2); assertTrue(parts().containsAll(com.subspace.stickerlab.data.MenuParts.CURVE))
        click("In the menus: the low and high curves"); click("In the menus: the steps"); idle(10)
        click("Close", 1); idle(40); find("More of Emitter width"); shot("menu-parts.png")
        val hi = dr().hi; click("Lowest field"); click("Min lower by 0.1"); assertEquals(random.lo - 0.1f, dr().lo, 1e-4f); assertEquals(hi, dr().hi, 0f)
    }

    /** A value's curve shown in the menu: over the whole width, what adds and deletes joints under it. */
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp-port-night-mdpi") fun curveInTheMenu() {
        val path = com.subspace.stickerlab.data.Props.particle("p", "count")
        val curve = com.subspace.stickerlab.data.ValueDriver(path = path, points = listOf(com.subspace.stickerlab.data.CurvePoint(0.1f, 0.2f)), mode = DriveMode.MULTIPLY)
        open(com.subspace.stickerlab.data.AnimDoc(
            elements = listOf(com.subspace.stickerlab.data.Element(id = "p", kind = ElementKind.PARTICLES, name = "Dust")),
            drivers = listOf(curve), menuParts = mapOf(path to listOf(com.subspace.stickerlab.data.MenuParts.SLIDER, com.subspace.stickerlab.data.MenuParts.LINE)),
        ))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.select("p"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; click("Emission"); idle(20)
        shot("menu-curve.png")
        fun points() = vm.ui.value.doc.drivers.first { it.path == path }.points
        val joint = find("Joint").boundsInRoot; val trash = find("Trash").boundsInRoot
        // side by side, on one line
        assertEquals(joint.center.y, trash.center.y, 2f); assertTrue(trash.left > joint.right)
        // one out of the box onto the graph above it; then picked, and away with the trash
        drag(joint.center.x, joint.center.y, 60f, -90f, rest = 100); idle(10); assertEquals(2, points().size); shot("menu-curve2.png")
        find("Trash").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; idle(10); assertEquals(curve.points, points())
        // one put onto the graph and dragged down onto the trash
        drag(trash.center.x, trash.center.y - 90f, 0f, 90f, rest = 100); idle(10); assertEquals(curve.points, points())
        // as with the boxes: a quick short swipe across changes nothing, a tap puts one there
        drag(trash.center.x, trash.center.y - 90f, -50f, 0f, step = 9); idle(10); assertEquals(curve.points, points())
        drag(trash.center.x, trash.center.y - 90f, 0f, 0f); idle(10); assertEquals(2, points().size)
        val two = points()
        // a finger that moves up right away scrolls the menu, over the graph and over the Joint button
        drag(trash.center.x, trash.center.y - 90f, 0f, -140f); idle(40); assertEquals(two, points())
        val up = find("Joint").boundsInRoot; assertTrue("$up, was $joint", up.top < joint.top - 30f)
        drag(up.center.x, up.center.y, 0f, -140f); idle(40); assertEquals(two, points())
    }

    @Test fun modesOfAParticleSetting() {
        val el = com.subspace.stickerlab.data.Element(id = "p", kind = ElementKind.PARTICLES)
        assertTrue(ParticleSpecs.randomField(ParticleSpecs.setRandom(el, "opacity", true), "opacity") != null)
    }
}
