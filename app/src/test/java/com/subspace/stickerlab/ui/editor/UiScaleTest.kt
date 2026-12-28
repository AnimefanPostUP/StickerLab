package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.UiScale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Settings › UI element size and Font size: the editor and its menus change, the settings do not. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-mdpi", application = android.app.Application::class)
class UiScaleTest : RealEditor() {
    private fun activity(): android.app.Activity {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is android.app.Activity) c = (c as android.content.ContextWrapper).baseContext
        return c
    }

    private fun scale(ui: Float, font: Float) { UiScale.apply(activity(), ui, font); idle(40) }

    @Test fun allButTheSettings() {
        open(); prefs.update { it.copy(panelHeightDp = 420) }; idle()
        try {
            // a menu, a window of its own
            fun item(): Float { click("Add an effect"); idle(20); click("Blend"); idle(20); return inMenu { find("Multiply").boundsInRoot.height.also { click("Auto") } }.also { click("Close without keeping"); idle(20) } }
            val gear = find("Settings").boundsInRoot.width; val item = item()
            scale(1.25f, 1f)
            near(gear * 1.25f, find("Settings").boundsInRoot.width, 1.5f)
            near(item * 1.25f, item(), 3f)
            scale(1f, 1f)

            click("Settings"); idle(20)
            fun rows() = top("Font size") - top("UI element size")
            val row = rows(); val tab = find("Interaction").boundsInRoot
            shot("ui-1.png")
            scale(1.25f, 1.3f); shot("ui-large.png")
            assertEquals(row, rows(), 1f)
            assertEquals(tab.width, find("Interaction").boundsInRoot.width, 1f)
            prefs.update { it.copy(panelHeightDp = 620) }
            scale(0.75f, 0.8f); shot("ui-small.png")
            assertEquals(row, rows(), 1f)

            // set when the finger lets go
            find("UI element size").boundsInRoot.center.let { drag(it.x, it.y, 60f, 0f) }; idle(20)
            assertEquals("${prefs.settings.value.uiScale}", true, prefs.settings.value.uiScale > 1.05f)
        } finally { scale(1f, 1f) }
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name.replace(Regex("[^A-Za-z0-9.-]"), "_")).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
