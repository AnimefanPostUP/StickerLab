package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Mask effect: where it is from as a list, and which one to its right. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ModeRowMaskTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java].also { vm -> repeat(100) { if (!vm.ui.value.loaded) idle(3) } }
    }
    /** [b] stands to the right of [a], in the same row. */
    private fun beside(a: String, b: String) { val x = find(a).boundsInRoot; val y = find(b, 1).boundsInRoot; assertTrue("$x $y", y.left > x.right && kotlin.math.abs(y.center.y - x.center.y) < 3f) }

    @Test fun elementBesideTheMode() {
        open(AnimDoc(elements = listOf(
            Element(id = "s", name = "My star", kind = ElementKind.SHAPE),
            Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.MASK).copy(id = "k"))),
        )))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings()
        fun m() = vm.ui.value.doc.element("r")!!.mods.single()
        click("Layer behind"); inMenu { click("Pick a layer") }; idle(10); 
        assertEquals(Masks.FROM_PICKED, m().i(Masks.SOURCE)); shot("mode-mask0.png")
        // (the mode and, to its right, the pick: both read the same until one is picked)
        find("Pick a layer", 1)
        val two = nodes().filter { text(it) == "Pick a layer" && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot }; assertEquals("$two", 2, two.size); assertEquals(two[0].center.y, two[1].center.y, 3f)
        click("Pick a layer", 1); inMenu { click("My star") }; idle(10)
        assertEquals("s", m().cutElement); beside("Pick a layer", "My star"); shot("mode-mask.png")
    }
}
