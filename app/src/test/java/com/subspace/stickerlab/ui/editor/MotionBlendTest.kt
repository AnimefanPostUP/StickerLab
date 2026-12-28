package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A motion's Additive / Overwrite: an icon on its bar, a labelled switch in its settings. */
@RunWith(RobolectricTestRunner::class)
class MotionBlendTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun blendIsAnIconAndASwitch() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val id = vm.ui.value.doc.elements.first { it.isImage }.id
        vm.edit { d: AnimDoc -> d.updateElement(id) { it.copy(motion = MotionSettings().added("bounce")) } }
        vm.select(id); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); click("Motion"); idle(20)
        fun blend() = vm.ui.value.doc.element(id)!!.motion.blendOf("bounce")
        assertTrue(nodes().none { text(it).startsWith("+ Additive") })
        click("Additive: on top"); idle(10); find("Overwrite: replaces"); assertEquals(MotionBlend.OVERWRITE, blend())
        click("1."); idle(20); shot("motion-blend.png")
        click("Overwrite (replaces"); idle(10); find("Additive (on top"); assertEquals(MotionBlend.ADD, blend())
    }
}
