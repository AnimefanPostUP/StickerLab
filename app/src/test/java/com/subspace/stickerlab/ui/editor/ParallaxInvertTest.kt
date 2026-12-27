package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.LensSpecs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The parallax's Invert button in the camera's settings: there with Parallax only, on and off. */
@RunWith(RobolectricTestRunner::class)
class ParallaxInvertTest : RealEditor() {
    @Test fun onAndOff() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val cam = com.subspace.stickerlab.data.AnimDoc.CAMERA_ID
        vm.edit { d -> d.updateElement(cam) { it.copy(visible = true, lens = mapOf("fov" to 0.5f)) } }
        vm.select(cam); prefs.update { it.copy(panelHeightDp = 600) }; idle(20)
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        fun lens() = vm.ui.value.doc.camera.lens
        find("Zero at"); assertTrue(nodes().none { text(it) == "Invert" })
        click("Parallax"); click("Invert"); assertTrue(LensSpecs.inverted(lens()))
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "invert.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        click("Invert"); assertFalse(LensSpecs.inverted(lens())); assertTrue(LensSpecs.parallax(lens()))
    }
}
