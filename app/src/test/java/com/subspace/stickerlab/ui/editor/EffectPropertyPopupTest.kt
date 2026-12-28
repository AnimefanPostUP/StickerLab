package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The … of an effect: a tap opens the small window with what its property panel has, holding it the panel. */
@RunWith(RobolectricTestRunner::class)
class EffectPropertyPopupTest : RealEditor() {
    private fun count(t: String) = nodes().count { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }
    private val glow = Effect.create(EffectType.GLOW)

    @Test fun thePanelsActionsInLessRoom() {
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(glow)) } })
        click("Variant / copy"); find("Open the whole property panel"); find("Variant: ")
        click("Copy", 1); find("CLIPBOARD"); find("Overwrite this effect"); shot("popup.png")
        // in two rows
        near(find("Pack").boundsInRoot.top, find("Delete").boundsInRoot.top, 2f)
        assertTrue(find("Pack").boundsInRoot.top > nodes().filter { text(it).startsWith("Duplicate") && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot }.first { it.top > find("Drag to move the window").boundsInRoot.top && it.left > find("Drag to move the window").boundsInRoot.left }.bottom)
        // the clipboard: the last copy, the others on demand
        assertEquals(0, count("Show all")); assertEquals(1, count("Add as new effect"))
        Thread.sleep(5); click("Copy", 1); idle(20)
        find("Show all (2)"); assertEquals(1, count("Add as new effect")); shot("popup-one.png")
        click("Show all (2)"); assertEquals(2, nodes().count { text(it).startsWith("Add as new effect") }); shot("popup-all.png")
        click("Show less"); assertEquals(1, count("Add as new effect"))
        // moved by its bar, to the top at most
        val g = find("Drag to move the window").boundsInRoot.center
        drag(g.x, g.y, 0f, -150f); near(g.y - 150f, find("Drag to move the window").boundsInRoot.center.y, 30f)
        drag(find("Drag to move the window").boundsInRoot.center.x, find("Drag to move the window").boundsInRoot.center.y, 0f, -2000f)
        assertTrue(find("Drag to move the window").boundsInRoot.top >= 0f)
        // a touch in it leaves it, one beside it closes it and does nothing else
        find("CLIPBOARD").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; assertEquals(1, count("Drag to move the window"))
        find("Motion").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        assertEquals(0, count("Drag to move the window")); find("Variant / copy")
        click("Variant / copy"); find("Settings").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; assertEquals(0, count("Drag to move the window"))
        click("Variant / copy")
        // its button: the panel in its place; the … held too
        click("Open the whole property panel"); assertEquals(0, count("Drag to move the window")); find("Not linked"); shot("popup-panel.png")
        click("Close"); idle(20)
        val held = androidx.compose.ui.semantics.SemanticsActions.OnLongClick
        generateSequence(find("Variant / copy")) { it.parent }.first { held in it.config }.config[held].action!!(); idle()
        find("Not linked"); assertEquals(0, count("Drag to move the window"))
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
