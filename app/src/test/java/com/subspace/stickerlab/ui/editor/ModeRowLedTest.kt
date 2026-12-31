package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The modes of an effect made of cells: pictures with their names under them, four in a row. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class ModeRowLedTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java].also { vm -> repeat(100) { if (!vm.ui.value.loaded) idle(3) } }
    }

    @Test fun picturesInFours() {
        open(AnimDoc(elements = listOf(Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.LED).copy(id = "k"))))))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 620) }; idle(20); settings()
        val names = EffectSpecs.spec(EffectType.LED).param("look")!!.options
        repeat(10) { idle(5); root.draw(android.graphics.Canvas(sheet)) }; shot("mode-led0.png")
        val at = names.map { n -> nodes().first { text(it) == n && !it.boundsInRoot.isEmpty }.boundsInRoot }
        assertEquals("four in a row", at[0].top, at[3].top, 1f); assertTrue(at[4].top > at[3].bottom + 20f); assertEquals(at[0].center.x, at[4].center.x, 1f)
        // (drawn one after another)
        repeat(60) { Thread.sleep(50); idle(2) }; shot("mode-led.png")
        click("Heart"); assertEquals(names.indexOf("Heart"), vm.ui.value.doc.element("r")!!.mods.single().i("look"))
        // each looks different
        val pics = kotlinx.coroutines.runBlocking { names.indices.map { vm.modeThumb(ModePictures.sample(Effect.create(EffectType.LED), "look", it))!! } }
        val px = pics.map { p -> IntArray(p.width * p.height).also { p.readPixels(it) }.toList() }
        assertEquals(names.size, px.toSet().size)
        // the same way for effects like it, not for others
        fun of(t: EffectType) = EffectSpecs.spec(t).let { s -> s.params.filter { ModePictures.shows(t, s.group, it) }.map { it.key } }
        assertEquals(listOf("kind"), of(EffectType.SCREEN)); assertTrue("kind" in of(EffectType.HALFTONE)); assertTrue("shape" in of(EffectType.PIXELATE)); assertTrue(of(EffectType.GRAB_PASS).isEmpty())
        println("by pictures: " + EffectType.entries.flatMap { t -> of(t).map { "$t.$it" } })
        vm.edit { d -> d.updateElement("r") { it.copy(mods = listOf(Effect.create(EffectType.HALFTONE).copy(id = "h"))) } }; idle(20)
        repeat(60) { Thread.sleep(50); idle(2) }; shot("mode-halftone.png")
    }
}
