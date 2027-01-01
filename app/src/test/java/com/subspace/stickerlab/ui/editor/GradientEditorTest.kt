package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A wave gradient's Gradient Editor (instead of a row for every color it could have), and the saturation slider beside the color picker's wheel. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class GradientEditorTest : MaskTab() {
    @Test fun editorAndSaturation() {
        open(AnimDoc(elements = listOf(Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.WAVE_GRADIENT).copy(id = "k"))))))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 620) }; idle(20); settings()
        fun m() = vm.ui.value.doc.element("r")!!.mods.single()
        find("Color stops"); idle(10); shot("wave-stops.png")
        assertTrue("no rows of colors", nodes().none { text(it) == "Color 4" })
        click("Neon"); assertEquals(Gradients.even(Gradients.PRESETS.first { it.first == "Neon" }.second), Gradients.stops(m()))
        click("Remove stop"); assertEquals(2, Gradients.count(m()))
        // the selected stop's color
        val swatch = nodes().first { text(it).startsWith("Stop 1 ·") }.let { t -> nodes().filter { n -> n.config.contains(SemanticsActions.OnClick) && kotlin.math.abs(n.boundsInRoot.center.y - t.boundsInRoot.center.y) < 4 && n.boundsInRoot.right <= t.boundsInRoot.left }.maxBy { it.boundsInRoot.right } }
        swatch.config[SemanticsActions.OnClick].action!!(); idle(20)
        val bar = find("Saturation"); shot("saturation.png")
        val was = FloatArray(3).also { android.graphics.Color.colorToHSV(Gradients.stops(m())[0].color, it) }
        bar.config[SemanticsActions.SetProgress].action!!(0.4f); idle(10)
        val now = FloatArray(3).also { android.graphics.Color.colorToHSV(Gradients.stops(m())[0].color, it) }
        assertEquals(0.4f, now[1], 0.02f); assertEquals("the hue stays", was[0], now[0], 2f); assertEquals(was[2], now[2], 0.02f)
        shot("saturation-less.png")
    }
}
