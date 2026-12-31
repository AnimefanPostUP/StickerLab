package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.compose.ui.semantics.getOrNull

/** The focus button of the hierarchies, the timeline's frame buttons, and the settings' fold button. */
@RunWith(RobolectricTestRunner::class)
class FocusAndTimelineTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun focusFramesAndFolds() {
        fun shape(id: String) = Element(id = id, name = id, kind = ElementKind.SHAPE)
        open(AnimDoc(elements = listOf(shape("One"), shape("Two"), shape("Three"))))
        prefs.update { it.copy(panelHeightDp = 560) }
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.select("Two"); idle(10)
        // in the mini hierarchy, beside the camera
        assertEquals(null, vm.focusShown(vm.ui.value))
        val cam = find("Camera view off").boundsInRoot; val f = find("Focus: show only").boundsInRoot
        near(cam.center.y, f.center.y, 4f); assertTrue(f.left > cam.right)
        click("Focus: show only"); assertEquals(setOf("Two"), vm.focusShown(vm.ui.value)); shot("focus-mini.png")
        find("Layers").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; idle(10); find("Focus on"); shot("focus.png")
        click("Focus on"); assertEquals(false, vm.ui.value.focusMode)
        // the timeline: one frame, a jump, round the loop
        click("Timeline"); val n = vm.ui.value.doc.output.frames
        click("One frame on"); assertEquals(1, vm.index.value); click("One frame back"); click("One frame back"); assertEquals(n - 1, vm.index.value)
        click("Jump on: 5 frames"); assertEquals(4, vm.index.value); shot("timeline.png")
        nodes().first { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.OnClick)?.label == "How far the jump buttons go" }.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!(); idle(10) ; inMenu { click("10 frames") }; click("Jump back: 10 frames"); assertEquals((4 - 10).mod(n), vm.index.value)
        // the settings: all groups folded at once, the preview's background among them
        click("Settings"); idle(20); click("Fold all settings"); idle(10); find("Preview background"); shot("settings-folded.png")
        assertTrue(nodes().none { text(it).startsWith("Tools on the sides") })
        click("Unfold all settings"); idle(10)
        // (it may be further down than the panel shows)
        assertTrue(nodes().any { text(it).startsWith("Tools on the sides") })
    }
}
