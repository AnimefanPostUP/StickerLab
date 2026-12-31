package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Add effect: a tile held shows all variants of its effect instead of the effects, Back returns to them. */
@RunWith(RobolectricTestRunner::class)
class VariantsPageTest : RealEditor() {
    private fun hold(t: String) {
        var n: SemanticsNode? = find(t)
        while (n != null && n.config.getOrNull(SemanticsActions.OnLongClick) == null) n = n.parent
        n!!.config[SemanticsActions.OnLongClick].action!!(); idle(); root.draw(android.graphics.Canvas(sheet)); idle(5)
    }
    private fun seen(t: String): Boolean { root.draw(android.graphics.Canvas(sheet)); idle(5); return nodes().any { text(it) == t && !it.boundsInRoot.isEmpty } }

    @Test fun heldAndBack() {
        open(); prefs.update { it.copy(panelHeightDp = 700) }
        click("Effects"); click("Add an effect")
        click("Category: Backgrounds"); click("Cute")
        hold("Line pattern")
        assertTrue(seen("Constellations") && seen("Hex network")); assertTrue(!seen("Shape pattern"))
        // the row over them says whose they are, where the kinds of effects were
        val back = find("Back").boundsInRoot; val title = find("Line pattern (").boundsInRoot
        assertTrue("$back $title", kotlin.math.abs(back.center.y - title.center.y) < 6f && back.bottom <= find("Constellations").boundsInRoot.top)
        assertTrue(!seen("Cute"))
        // tapped: tried, the page stays
        click("Constellations"); assertTrue(seen("preview")); assertTrue(seen("Hex network"))
        click("Hex network"); assertEquals(1, nodes().count { text(it) == "preview" })
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "variantspage.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        click("Back"); find("Cute"); find("Shape pattern")
        val now = nodes().filter { !it.boundsInRoot.isEmpty }.map { text(it) }.filter { it.isNotEmpty() }
        assertTrue("$now", now.none { it.startsWith("Line pattern (") } && "Googly eyes" in now)
        // the drawn backgrounds are tiles of their own, plain shapes on a grid are not
        assertTrue("$now", "Triangles pop" !in now)
        // again, and the tried one tapped: kept, the menu closes
        hold("Line pattern"); click("Hex network"); idle(40)
        assertTrue(!seen("Constellations")); find("1. Line pattern"); assertTrue(nodes().none { text(it) == "2. Line pattern" })
    }
}
