package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

abstract class MaskTab : RealEditor() {
    protected fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    protected fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java].also { vm -> repeat(100) { if (!vm.ui.value.loaded) idle(3) } }
    }

}

/** An effect's Mask tab: there while its mask is on, with what it is cut to. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class EffectMaskTabTest : MaskTab() {
    @Test fun theTab() {
        open(AnimDoc(elements = listOf(
            Element(id = "s", name = "My star", kind = ElementKind.SHAPE),
            Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.WAVE_GRADIENT).copy(id = "k", clip = false))),
        )))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings()
        fun m() = vm.ui.value.doc.element("r")!!.mods.single()
        fun masks() = nodes().count { text(it) == "Mask" }
        val off = masks(); shot("mask-off.png")
        vm.edit { d -> d.updateElement("r") { e -> e.updateMod("k") { it.copy(clip = true) } } }; idle(20)
        assertTrue("a tab of its own", masks() > off); shot("mask-on.png")
        click("Mask", nodes().filter { text(it) == "Mask" }.withIndex().minBy { it.value.boundsInRoot.top }.index); idle(20); shot("mask-tab.png")
        click("Mask presets"); idle(5); shot("mask-presets.png")
        click("Mask preset: Around it"); assertEquals(MaskSetup.PRESETS.toMap()["Around it"], MaskSetup.of(m()))
        click("Copy the mask"); click("Mask preset: Inside"); assertEquals(MaskSetup(), MaskSetup.of(m()))
        click("Paste the mask"); assertEquals(1f, m().p(EffectMask.key("keep"))); click("Mask preset: Inside"); click("Close the mask presets"); idle(5)
        click("Element so far"); inMenu { click("Pick a layer") }; idle(10)
        assertEquals(EffectMask.FIRST + Masks.FROM_PICKED, m().i(EffectMask.SOURCE))
        click("Pick a layer", 1); inMenu { click("My star") }; idle(10)
        assertEquals("s", m().maskElement); assertEquals(null, m().cutElement); shot("mask-tab2.png")
    }
}

/** The same as boxes: the sources as pictures, the rest as boxes. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class EffectMaskBoxesTest : MaskTab() {
    private fun described(n: androidx.compose.ui.semantics.SemanticsNode, what: String) = n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }.any { it == what }

    /** The kind of thing a mask is from: its sources are in the row under it (the names are on other parts as well: the one level with the "Effect" of that row). */
    private fun maskKind(name: String) {
        val row = nodes().filter { text(it) == "Effect" && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot.center.y }
        val n = nodes().filter { text(it) == name && !it.boundsInRoot.isEmpty }.withIndex().first { i -> row.any { kotlin.math.abs(it - i.value.boundsInRoot.center.y) < 2f } }
        val of = nodes().filter { text(it).startsWith(name) && !it.boundsInRoot.isEmpty }
        click(name, of.indexOfFirst { it.id == n.value.id && it.boundsInRoot == n.value.boundsInRoot }); idle(10)
    }
    @Test fun asBoxes() {
        com.subspace.stickerlab.ui.common.SliderLook.bubbles = true
        try {
            open(AnimDoc(elements = listOf(
                Element(id = "s", name = "My star", kind = ElementKind.SHAPE),
                Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.WAVE_GRADIENT).copy(id = "k"))),
            )))
            val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings(); shot("box-look.png"); click("Mix"); idle(20); click("Writes depth"); idle(5); assertTrue(!vm.ui.value.doc.element("r")!!.mods.single().writesDepth); shot("box-depth.png"); click("Writes depth")
            fun m() = vm.ui.value.doc.element("r")!!.mods.single()
            click("Mask", nodes().filter { text(it) == "Mask" }.withIndex().minBy { it.value.boundsInRoot.top }.index); idle(20); shot("box-mask.png"); click("Mask presets"); idle(5); shot("box-presets.png"); click("Close the mask presets")
            find("Strength"); find("Feather")
            maskKind("Layer"); click("Mask from: Pick a layer"); idle(10); assertEquals(EffectMask.FIRST + Masks.FROM_PICKED, m().i(EffectMask.SOURCE))
            click("Pick a layer"); inMenu { click("My star") }; idle(10); assertEquals("s", m().maskElement); shot("box-mask2.png")
            maskKind("Other"); click("Mask from: Particle shape"); idle(20); find("Size"); shot("box-mask3.png")
            for ((i, t) in listOf(EffectType.SIM_FALL_ON, EffectType.SIM_BUBBLES).withIndex()) {
                vm.edit { d -> d.updateElement("r") { e -> e.copy(mods = listOf(Effect.create(t).copy(id = "k$i"))) } }; idle(20)
                if (nodes().none { text(it) == "Look" }) settings()
                shot("box-new$i.png")
            }
            // the Mask effect: the same as its first tab, with what it cuts
            vm.edit { d -> d.updateElement("r") { e -> e.copy(mods = listOf(Effect.create(EffectType.WAVE_GRADIENT).copy(id = "a"), Effect.create(EffectType.MASK).copy(id = "k"))) } }; idle(20)
            fun k() = vm.ui.value.doc.element("r")!!.mods.last()
            settings(); if (nodes().none { described(it, "Mask from: Layer behind") }) click("Open the settings"); idle(20)
            find("My star"); shot("box-effect.png")
            maskKind("Effect"); click("Mask from: Effect before it"); idle(10); assertEquals(Masks.FROM_EFFECT_BEFORE, k().i(Masks.SOURCE)); shot("box-effect2.png")
            maskKind("Layer"); click("Mask from: Layer in front"); idle(10); assertEquals(Masks.FROM_FRONT, k().i(Masks.SOURCE)); find("There is no layer in front of it: nothing is cut")
            click("Cuts: Effect before"); idle(10); assertEquals(Masks.CUTS_EFFECT_BEFORE, k().i(Masks.CUTS))
            click("Mask presets"); idle(5); click("Mask preset: Bright parts"); assertEquals(MaskSetup.PRESETS.toMap()["Bright parts"], MaskSetup.of(k())); assertEquals(Masks.CUTS_EFFECT_BEFORE, k().i(Masks.CUTS)); click("Close the mask presets"); idle(5)
            // the mask in the preview, and back
            click("Show the mask in the preview"); idle(20); assertEquals("r" to "k", vm.previewDoc(vm.ui.value).maskView); assertEquals(null, vm.ui.value.doc.maskView); shot("box-show.png")
            click("The preview shows a mask: back to the scene"); idle(10); assertEquals(null, vm.previewDoc(vm.ui.value).maskView)
            click("Show the mask in the preview"); idle(5); vm.select("s"); idle(10); assertEquals(null, vm.ui.value.maskView)
        } finally { com.subspace.stickerlab.ui.common.SliderLook.bubbles = false }
    }
}
