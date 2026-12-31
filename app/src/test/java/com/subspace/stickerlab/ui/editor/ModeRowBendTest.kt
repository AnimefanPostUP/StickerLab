package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Water that bends a chosen element. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ModeRowBendTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java].also { vm -> repeat(100) { if (!vm.ui.value.loaded) idle(3) } }
    }

    /** Panels are in the list of what it can bend. */
    @Test fun aPanelToBend() {
        val water = Effect.create(EffectType.SIM_LENS_BG).let { it.copy(id = "w", params = it.params + (Grabs.BENT to 1f)) }
        open(AnimDoc(elements = listOf(
            Element(id = "a", name = "Sky", kind = ElementKind.BACKGROUND), Element(id = "b", name = "Star", kind = ElementKind.SHAPE),
            Element(id = "r", name = "Water", kind = ElementKind.BACKGROUND, mods = listOf(water)),
        )))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings()
        click("No other element"); idle(3); inMenu { find("Star"); click("Sky") }; idle(10)
        assertEquals("a", vm.ui.value.doc.element("r")!!.mods.single().cutElement); find("Sky"); shot("bend-panel.png")
    }
}
