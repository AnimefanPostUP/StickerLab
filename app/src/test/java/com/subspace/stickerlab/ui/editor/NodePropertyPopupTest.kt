package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The … of a node: a small window with copy, paste, rename and delete; held, the whole panel. Pictures inside the nodes that bring them. */
@RunWith(RobolectricTestRunner::class)
class NodePropertyPopupTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun aTapTheSmallOneHeldThePanel() {
        val g = NodeGraph(nodes = listOf(GNode("e", "element", 0f, 0f), GNode("o", "output", 300f, 0f)), links = listOf(GLink("e", "image", "o", "image")))
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(graph = g))) } })
        click("Edit nodes"); idle(30); click("Fit all"); idle(30)
        // the element's picture is in its card
        val pic = find("Picture of Element").boundsInRoot; val title = nodes().last { text(it) == "Element" && !it.boundsInRoot.isEmpty }.boundsInRoot
        assertTrue("$pic $title", pic.top >= title.bottom - 1f); shot("node-pic.png")
        click("Node options"); find("Copy"); find("Paste"); find("Rename"); find("Delete"); assertEquals(0, nodes().count { text(it) == "SOCKETS" }); shot("node-popup.png")
        assertEquals(0, nodes().count { text(it) == "Side preview" })
        // a touch on the canvas closes it
        root.let { drag(it.width / 2f, it.height - 40f, 0f, 0f) }; assertEquals(0, nodes().count { text(it) == "Drag to move the window" }); click("Node options")
        click("Open the whole property panel"); find("Side preview"); shot("node-panel.png")
        assertEquals(0, nodes().count { text(it) == "Drag to move the window" })
    }
}
