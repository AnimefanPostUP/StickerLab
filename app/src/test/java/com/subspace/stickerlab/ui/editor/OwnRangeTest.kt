package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A range set for a value (its panel › Range) holds for its slider, whatever menu it is in. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class OwnRangeTest : RealEditor() {
    @Test fun panning() {
        val path = Props.fake("f", "panX")
        open(AnimDoc(elements = listOf(Element(id = "f", name = "Fake", kind = ElementKind.FAKE_MOTION)), ranges = listOf(FieldRange(path, 0f, 0.5f)))); prefs.update { it.copy(panelHeightDp = 480) }; idle(20)
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.select("f"); click("Element"); idle(20); click("Fake motion"); idle(10)
        fun pull(name: String, by: Float) = find(name).boundsInRoot.let { drag(it.center.x, it.center.y, by, 0f) }.also { idle(5) }
        // all the way: to the ends of its own range
        pull("Panning X", 900f); assertEquals(0.5f, vm.ui.value.doc.element("f")!!.fake.panX, 1e-3f)
        pull("Panning X", -900f); assertEquals(0f, vm.ui.value.doc.element("f")!!.fake.panX, 1e-3f)
        // without one: its usual range
        pull("Panning Y", 900f); assertEquals(3f, vm.ui.value.doc.element("f")!!.fake.panY, 1e-3f)
        // a curve: what it makes of the value stands there, in brackets when it multiplies it
        vm.setPlaying(false); vm.setFieldRange(path, 0f, 2f)
        vm.edit { d -> d.copy(drivers = listOf(ValueDriver(path = path, mode = DriveMode.INPUT, points = listOf(CurvePoint(0f, 0.25f), CurvePoint(1f, 0.25f))),
            ValueDriver(path = Props.fake("f", "panY"), gain = 0.5f, points = listOf(CurvePoint(0f, 1f), CurvePoint(1f, 1f))))) }; idle(10)
        find("+0.50"); find("+3.00 (+1.50)")
        System.getenv("SHEET_DIR")?.let { dir -> val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b)); java.io.File(dir, "own-range.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
