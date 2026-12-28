package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An effect's settings in the compact popup: all of them, squeezed together, in a window that can be moved. */
@RunWith(RobolectricTestRunner::class)
class EffectPropertyPopupTest : RealEditor() {
    private fun count(t: String) = nodes().count { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }
    private val glow = VisualMod.create(ModType.GLOW)

    @Test fun theSameSettingsInLessRoom() {
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(glow)) } })
        val names = glow.spec.params.filter { p -> p.visible?.invoke { k -> glow.p(k) } != false }.map { it.label }
        click("Compact settings"); find("Close the compact settings"); find("Look")
        shot("popup.png")
        // two side by side, low
        val a = find(names[0]).boundsInRoot; val b = find(names[1]).boundsInRoot
        near(a.top, b.top, 3f); assertTrue(b.left > a.left + 100f)
        // moved by its grip, to the top at most
        val g = find("Drag to move the window").boundsInRoot.center
        drag(g.x, g.y, 0f, -150f); near(g.y - 150f, find("Drag to move the window").boundsInRoot.center.y, 30f)
        drag(find("Drag to move the window").boundsInRoot.center.x, find("Drag to move the window").boundsInRoot.center.y, 0f, -2000f)
        assertTrue(find("Drag to move the window").boundsInRoot.top >= 0f)
        click("Close the compact settings"); assertEquals(0, count("Close the compact settings"))
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
