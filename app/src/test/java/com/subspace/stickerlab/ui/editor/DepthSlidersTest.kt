package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Layers › Depth: the selected element's depth slider has the color of its line below. */
@RunWith(RobolectricTestRunner::class)
class DepthSlidersTest : RealEditor() {
    @Test fun inTheElementsColor() {
        fun shape(id: String) = Element(id = id, name = id, kind = ElementKind.SHAPE)
        val cam = Element(id = AnimDoc.CAMERA_ID, name = "Camera", kind = ElementKind.CAMERA, visible = true, lens = mapOf("fov" to 0.5f))
        open(AnimDoc(elements = listOf(shape("One"), shape("Two"), shape("Three"))).let { d -> Migration.upgrade(d).let { it.updateElement(AnimDoc.CAMERA_ID) { cam } } })
        prefs.update { it.copy(panelHeightDp = 560) }
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.select("Two"); idle(10)
        find("Layers").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; click("Depth"); idle(20)
        val bar = find("Depth: Two").boundsInRoot
        root.draw(android.graphics.Canvas(sheet))
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "depth.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        val want = rowColor(tree(vm.ui.value.doc, bones = false).indexOfFirst { it.el.id == "Two" })
        val hsv = FloatArray(3); val hue = FloatArray(3)
        android.graphics.Color.colorToHSV(android.graphics.Color.rgb((want.red * 255).toInt(), (want.green * 255).toInt(), (want.blue * 255).toInt()), hue)
        // under the name, left of the middle: the picture in that hue
        val y = bar.bottom.toInt() + 3
        val near = (0 until 60).count { android.graphics.Color.colorToHSV(sheet.getPixel(bar.left.toInt() + 100 + it, y), hsv); kotlin.math.abs(hsv[0] - hue[0]) < 25f && hsv[1] > 0.05f }
        assertTrue("$near", near > 30)
    }
}
