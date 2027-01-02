package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Element tab's bars on a phone: every tab with its icon, and its whole name. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ElementNavbarTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun iconsAndWholeNames() {
        open(AnimDoc(elements = listOf(Element(id = "s", name = "Star", kind = ElementKind.SHAPE), Element(id = "p", name = "Dust", kind = ElementKind.PARTICLES),
            Element(id = "f", name = "Box", kind = ElementKind.FOLDER), Element(id = "c", name = "Wall", kind = ElementKind.COLLIDER), Element(id = "b", name = "Back", kind = ElementKind.BACKGROUND))))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        vm.select("s"); prefs.update { it.copy(panelHeightDp = 420) }; idle(20)
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Transform"); find("Scale X"); shot("nav-shape.png")
        // nothing to order: no tab for it; what is shown moves on when its tab goes
        fun tabs(id: String) = vm.ui.value.doc.let { d -> ElementViews.of(d.element(id)!!, d).map { it.label } }
        assertEquals(listOf("Transform", "Blending", "Shape", "Anchor"), tabs("s")); assertTrue(nodes().none { text(it) == "Order" })
        click("Blending"); find("Blend mode")
        vm.edit { d -> d.copy(elements = d.elements + Element(id = "in", name = "Inside", kind = ElementKind.SHAPE, parentId = "s")) }; idle(20)
        assertTrue("Order" in tabs("s") && "Order" in tabs("in")); click("Order"); find("Before its children"); shot("nav-order.png")
        vm.edit { d -> d.copy(elements = d.elements.filter { it.id != "in" }) }; idle(20); find("Scale X")
        click("Anchor"); idle(10); shot("nav-anchor.png")
        assertEquals(listOf("Blending", "Folder"), tabs("f")); assertEquals(listOf("Transform", "Collider", "Anchor"), tabs("c")); assertEquals(listOf("Blending", "Panel"), tabs("b").map { if (it == ElementKind.BACKGROUND.label) "Panel" else it })
        vm.select("f"); idle(20); find("A folder only organizes"); assertEquals("no empty box", 1, nodes().count { text(it) == "Folder" }); shot("nav-folder.png")
        vm.select("p"); idle(20); click("Transform"); shot("nav-particles.png")
        // all parts of the particles in one bar under it, each one opens, none over the next one
        for (p in ParticlePage.entries) {
            assertEquals(p.groups.size, p.looks.size); p.groups.ifEmpty { listOf(p.label) }.forEach { particlePart(it) }; shot("nav-${p.name.lowercase()}.png")
        }
        // (their own four tabs in the upper row, with General and where they come from; nothing scrolls out of the screen)
        fun all(n: androidx.compose.ui.semantics.SemanticsNode): List<androidx.compose.ui.semantics.SemanticsNode> = listOf(n) + n.children.flatMap { all(it) }
        fun name(n: androidx.compose.ui.semantics.SemanticsNode) = all(n).map { text(it) }.firstOrNull { it.isNotBlank() }
        val rows = particleBar().filter { name(it) != null }.groupBy { it.positionInRoot.y }.values.toList()
        assertEquals(
            listOf(listOf("Transform", "Blending", "Anchor", "General", "Emission", "Emitter", "Direction"), listOf("Shape", "Color", "Fade", "Size", "Distance", "Forces", "Behavior", "Spin", "Trail")),
            rows.map { r -> r.map { name(it) } },
        )
        rows.forEach { r -> r.zipWithNext { x, y -> assertTrue(x.positionInRoot.x + x.size.width <= y.positionInRoot.x + 1f) }; assertTrue(r.last().positionInRoot.x + r.last().size.width <= 411f) }
        // from a part back to one of the element's own
        click("Blending"); find("Blend mode"); particlePart("Size"); find("Over its life")
    }
}
