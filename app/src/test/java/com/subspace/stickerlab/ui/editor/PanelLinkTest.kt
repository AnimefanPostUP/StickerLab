package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The real editor: the add-effect menu is as tall as the bottom panel it covers, whichever of the two is dragged. */
@RunWith(RobolectricTestRunner::class)
class PanelLinkTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun oneHeight() {
        open()
        val tabs = top("Layers")
        drag(9f, tabs + 20f, 0f, -120f)
        near(tabs - 104f, top("Layers"))
        click("Add an effect")
        val gap = top("Effects →") - top("Play")
        // by its title, then by its handle: the panel under it (and so the timeline) goes along
        for ((dx, up) in listOf(0f to -26f, 100f to 100f)) {
            val was = top("Play"); val m = find("Effects →").boundsInRoot
            if (dx == 0f) drag(m.center.x, m.center.y, 0f, 80f) else drag(root.width / 2f, m.top - 26f, 0f, -up)
            near(was + if (dx == 0f) 64f else -84f, top("Play"))
            near(gap, top("Effects →") - top("Play"), 1.5f)
        }
        click("Settings")
        near(gap + 60f, top("Visual") - top("Play"), 40f)

        // the test settings of the add menu: their edge toward the preview sizes them, under it and beside it
        click("Close"); click("Add an effect"); click("Test mode")
        val h = prefs.settings.value.panelHeightDp
        drag(root.width / 2f, top("Tap an effect") - 45f, 0f, -90f)
        assertTrue("${prefs.settings.value.testShareUnder}", prefs.settings.value.testShareUnder > 0.55f)
        assertEquals("the menu stays", h, prefs.settings.value.panelHeightDp)
        click("Settings under the preview")
        drag(find("Tap an effect").boundsInRoot.left - 12f, find("Tap an effect").boundsInRoot.bottom + 60f, -90f, 0f)
        assertTrue("${prefs.settings.value.testShareSide}", prefs.settings.value.testShareSide > 0.55f)

        // in the menu, right of its list: the preview is whole again, and the edge between them sizes it
        click("Settings beside the preview"); idle()
        // (the app's settings are still open over it)
        nodes().first { text(it) == "Close" && !it.boundsInRoot.isEmpty }.let { n -> generateSequence(n) { it.parent }.first { androidx.compose.ui.semantics.SemanticsActions.OnClick in it.config }.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!() }; idle(40)
        val menu = find("Effects →").boundsInRoot; val set = find("Tap an effect").boundsInRoot
        assertTrue("$set $menu", set.top > menu.bottom && set.left > root.width * 0.45f); shot("menu-split.png")
        drag(set.left - 12f, set.bottom + 40f, -120f, 0f)
        assertTrue("${prefs.settings.value.testShareMenu}", prefs.settings.value.testShareMenu > 0.55f)
        // tried: its variants are left of its settings
        val held = androidx.compose.ui.semantics.SemanticsActions.OnLongClick
        generateSequence(find("Glow")) { it.parent }.first { held in it.config }.config[held].action!!(); idle(40)
        find("Opacity"); shot("menu-split-fx.png")
        click("Settings in the menu"); find("Settings under the preview")

        // landscape: the menu's left edge sizes the panels at the side
        prefs.update { it.copy(screenLayout = com.subspace.stickerlab.data.ScreenLayout.LANDSCAPE) }; idle()
        val l = find("Effects →").boundsInRoot.left
        drag(root.width - AppSettings.sidePanelWidth(prefs.settings.value.sidePanelWidthDp, root.width) + 4f, 200f, -80f, 0f)
        near(l - 64f, find("Effects →").boundsInRoot.left)
    }
}
