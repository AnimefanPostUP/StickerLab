package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Layers › Debug: its views, a step picked for the preview, the jump to an effect. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class FrameDebugTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun views() {
        val glow = Effect.create(EffectType.GLOW); val ghost = Effect.create(EffectType.AFTERIMAGE)
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(
            Element(id = "a", name = "One", kind = ElementKind.SHAPE, transform = Transform(x = 0.35f, size = 0.4f), mods = listOf(glow, ghost), motion = MotionSettings().added("spin")),
            Element(id = "b", name = "Two", kind = ElementKind.SHAPE, transform = Transform(x = 0.65f, size = 0.4f), blend = ElementBlend.MULTIPLY, linkedTo = "a"),
        )))
        val vm = model(); repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        prefs.update { it.copy(panelHeightDp = 560) }; idle(10)
        click("Layers"); click("Debug"); idle(40); shot("debug-frame.png")
        click("Path"); idle(40); find("Afterimage"); shot("debug-path.png")
        assertTrue(vm.frameTrace.value!!.steps.size > 5)
        click("Order"); idle(20); find("onto"); shot("debug-order.png")
        click("Steps"); idle(20); shot("debug-steps.png")
        click("Step 2"); idle(40); assertEquals(2, vm.debugStep.value); find("Edit the effect"); shot("debug-picked.png")
        click("Edit the effect"); idle(20)
        assertNull(vm.debugStep.value); assertEquals("a", vm.ui.value.selectedId); find("1. Glow")
        click("Layers"); idle(10); click("Links"); idle(10); click("One"); idle(10); shot("debug-links.png")
        click("What the lists show"); click("Times"); assertTrue("TIME" in prefs.settings.value.debugHidden); shot("debug-settings.png")
    }
}
