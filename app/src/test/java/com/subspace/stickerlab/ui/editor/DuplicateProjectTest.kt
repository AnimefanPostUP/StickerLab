package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Save project as duplicate: a project of its own, and the editor stays in this one. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class DuplicateProjectTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun duplicate() {
        open(); val vm = model(); val ctx = root.context.applicationContext
        val before = LabStore.list(ctx).map { it.name }.toSet(); val at = vm.ui.value
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }; click("Save GIF"); idle(20)
        inMenu { shot("save.png"); click("Save project as duplicate") }; idle(20)
        inMenu { find("Saved as"); shot("duplicate.png"); click("Save duplicate") }; idle(60)
        repeat(50) { if (LabStore.list(ctx).size == before.size) { Thread.sleep(40); idle(2) } }
        assertEquals(vm.ui.value.message, before.size + 1, LabStore.list(ctx).size)
        val made = LabStore.list(ctx).single { it.name !in before }
        assertEquals(LabStore.variantName(at.title, "2"), LabStore.meta(made).title)
        assertEquals(at.doc.elements.map { it.id }, LabStore.open(made).elements.map { it.id })
        assertEquals(at.doc, vm.ui.value.doc); assertTrue(vm.projectDir!!.name in before)
        assertEquals("3", LabStore.freeSuffix(ctx, at.title))
    }
}
