package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Grab write effect: its mode as a list, the name or the grab to its right. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ModeRowGrabTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java].also { vm -> repeat(100) { if (!vm.ui.value.loaded) idle(3) } }
    }
    /** [b] stands to the right of [a], in the same row. */
    private fun beside(a: String, b: String) { val x = find(a).boundsInRoot; val y = find(b).boundsInRoot; assertTrue("$x $y", y.left > x.right && kotlin.math.abs(y.center.y - x.center.y) < 3f) }

    @Test fun nameBesideTheMode() {
        open(AnimDoc(elements = listOf(
            Element(id = "a", name = "Below", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.GRAB_PASS).copy(id = "g", text = "Glass"))),
            Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.GRAB_PASS).copy(id = "k", text = "Mine"))),
        )))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings()
        fun m() = vm.ui.value.doc.element("r")!!.mods.single()
        beside("Set", "Mine"); shot("mode-grab-set.png")
        click("Set"); inMenu { click("Get") }; idle(10)
        assertTrue(Grabs.gets(m())); assertEquals("Glass", m().text); beside("Get", "Glass"); shot("mode-grab-get.png")
    }
}
