package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.FrameTrace
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Layers › Debug › Path: the wires from an effect to what it draws again. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class PathWiresTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun wires() {
        val glow = Effect.create(EffectType.GLOW); val soft = Effect.create(EffectType.ADJUST); val ghost = Effect.create(EffectType.AFTERIMAGE)
        fun mask(of: String) = Effect.create(EffectType.MASK).let { it.copy(params = it.params + (Masks.SOURCE to Masks.FROM_PICKED.toFloat()) + (Masks.HIDE to 0f), cutElement = of) }
        val m1 = mask("a"); val m2 = mask("a"); val m3 = mask("d").let { it.copy(params = it.params + (Masks.HIDE to 1f)) }; val lone = Effect.create(EffectType.GLOW)
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(
            Element(id = "a", name = "Star", kind = ElementKind.SHAPE, transform = Transform(x = 0.35f, size = 0.4f), mods = listOf(glow, soft)),
            Element(id = "b", name = "Cloud", kind = ElementKind.SHAPE, transform = Transform(x = 0.5f, size = 0.4f), mods = listOf(m1, m3)),
            Element(id = "c", name = "Moon", kind = ElementKind.SHAPE, transform = Transform(x = 0.65f, size = 0.4f), mods = listOf(ghost, m2), motion = MotionSettings().added("spin")),
            Element(id = "d", name = "Only a mask", kind = ElementKind.SHAPE, transform = Transform(x = 0.5f, size = 0.6f), mods = listOf(lone)),
        )))
        val vm = model(); repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        prefs.update { it.copy(panelHeightDp = 560) }; idle(10)
        click("Layers"); click("Debug"); idle(40); click("Path"); idle(40); find("Star"); shot("wires.png")
        val w = PathWires(vm.frameTrace.value!!)
        fun of(m: Effect) = w.wires.filter { it.reader.fx?.id == m.id }.map { Triple(it.target.elementId, it.target.fx?.id, it.moments) }.toSet()
        // a mask makes the layer it reads draw again, with its effects; they are the rows of the frame itself
        assertEquals(setOf(Triple("a", null, false), Triple("a", glow.id, false), Triple("a", soft.id, false)), of(m1))
        // the picture one mask had drawn is there for the next one
        assertTrue(of(m2).toString(), of(m2).isEmpty() || of(m2) == of(m1))
        // what only a mask draws has its rows there
        assertEquals(setOf(Triple("d", null, false), Triple("d", lone.id, false)), of(m3))
        val rows = pathRows(vm.frameTrace.value!!, w).map { it.node }
        assertEquals(1, rows.count { it.fx?.id == lone.id }); assertEquals(1, rows.count { it.fx?.id == glow.id })
        assertTrue(w.wires.all { x -> rows.any { it === x.reader } && rows.any { it === x.target } })
        assertEquals(setOf(Triple("c", null, true)), of(ghost))
        vm.pickDebugStep(vm.frameTrace.value!!.steps.first { it.from?.fx?.id == m1.id }.no); idle(40); find("Rerenders"); shot("wires-picked.png")
        assertEquals(listOf(0, 1, 0, 1), PathWires.lanes(listOf(0..3, 2..5, 4..6, 6..7), 2))
    }
}
