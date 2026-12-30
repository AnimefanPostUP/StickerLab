package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GlobalField
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.VarType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The compact cards of the variables in Library › Globals: value, range ends, options. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-mdpi", application = android.app.Application::class)
class VariableCardTest : RealEditor() {
    private lateinit var vm: EditorViewModel
    private fun v(id: String = "f") = vm.ui.value.doc.variables.first { it.id == id }
    private fun count(t: String) = nodes().count { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }

    @Test fun valueRangeAndOptions() {
        open(Migration.upgrade(AnimDoc.NEW).copy(variables = listOf(
            GlobalVariable("f", "Glow size", VarType.FLOAT, value = 1.2f, max = 2f), GlobalVariable("i", "Petals", VarType.INT, value = 8f, max = 12f),
            GlobalVariable("t", "Title", VarType.TEXT, text = "Good morning"), GlobalVariable("c", "Pulse", VarType.CURVE), GlobalVariable("g", "Sunset", VarType.GRADIENT),
        )))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        com.subspace.stickerlab.ui.common.Folds.set("inputs/var/c", false); com.subspace.stickerlab.ui.common.Folds.set("inputs/var/g", false)
        com.subspace.stickerlab.ui.common.Folds.set("inputs/fields", false)
        prefs.update { it.copy(panelHeightDp = 640) }; idle()
        click("Library"); idle(20); click("Globals"); idle(20); shot("vars.png")
        // small: an open number in three rows
        assertTrue(find("Petals").boundsInRoot.top - find("Glow size").boundsInRoot.top < 110f)
        val s = find("Number slider").boundsInRoot
        drag(s.center.x, s.center.y, 40f, 0f); val slid = v().value; assertTrue("$slid", slid in 1.4f..1.99f)
        // Snap: in steps, now and while dragging
        click("Snap off"); assertTrue(v().snap); assertEquals(0.1f, v().step, 0f); near(slid, v().value, 0.051f)
        click("Step 0.25"); assertEquals(0.25f, v().step, 0f)
        drag(s.center.x, s.center.y, -60f, 0f); assertTrue(v().value < slid - 0.3f); assertEquals(0f, v().value % 0.25f, 0f)
        // Range: the fields are dragged, the buttons set it
        click("Range off"); shot("vars-on.png")
        val m = find("Max field").boundsInRoot.center
        drag(m.x, m.y, 100f, 0f); near(2.9f, v().max, 0.2f); assertEquals(0f, v().min, 0f)
        click("Halve the range"); near(1.45f, v().max, 0.1f)
        click("Range 0 to 1"); assertEquals(1f, v().max, 0f)
        click("Range as far"); assertEquals(-1f, v().min, 0f)
        click("Snap on"); click("Free off"); assertTrue(v().free); click("Fine off"); shot("vars-fine.png")
        // its menu
        click("Variable options"); idle(20); inMenu { click("Rename") }; idle(20); shot("vars-name.png")
        assertEquals("Glow size", v().name)
        click("Done"); idle(20); assertEquals(0, count("Done"))
        click("Variable options"); idle(20); inMenu { click("Delete") }; assertEquals(4, vm.ui.value.doc.variables.size)
    }

    /** A global value: the same rows, on its own range and steps; one row each, searched and filtered. */
    @Test fun globalValues() {
        val el = "s"
        val base = Migration.upgrade(AnimDoc(elements = listOf(com.subspace.stickerlab.data.Element(id = el, kind = com.subspace.stickerlab.data.ElementKind.IMAGE))))
        val size = Props.transform(el, "scale"); val turn = Props.transform(el, "rotation"); val x = Props.transform(el, "x")
        open(base.copy(
            globals = listOf(GlobalField(path = size, label = "Big"), GlobalField(path = turn, label = "Turned"), GlobalField(path = x, label = "Aside", variable = "f")),
            variables = listOf(GlobalVariable("f", "Shift", VarType.FLOAT, value = 0.2f, max = 1f), GlobalVariable("t", "Title", VarType.TEXT, text = "Good morning")),
        ))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        // (the project is read beside the screen)
        repeat(100) { if (!vm.ui.value.loaded) { Thread.sleep(50); idle() } }
        fun doc() = vm.ui.value.doc
        fun now() = Props.number(doc(), size)!!
        com.subspace.stickerlab.ui.common.Folds.set("inputs/fields", true); com.subspace.stickerlab.ui.common.Folds.set(GLOBALS_ONE_ROW, false)
        prefs.update { it.copy(panelHeightDp = 640) }; idle()
        click("Library"); idle(20); click("Globals"); idle(20); shot("glob.png")
        val was = now()
        // Range on changes nothing by itself
        click("Range off"); assertTrue(doc().ranges.isEmpty() && doc().globals[0].max == null)
        click("Range 0 to 1"); assertEquals(1f, doc().globals[0].max); assertEquals(was, now(), 0f)
        click("The usual range"); assertEquals(null, doc().globals[0].max)
        click("Snap off"); click("Step 0.25"); assertEquals(0.25f, doc().steps.single().step, 0f); assertEquals(size, doc().steps.single().path)
        val s = find("Number slider").boundsInRoot
        drag(s.center.x, s.center.y, 50f, 0f); assertTrue("${now()}", now() > was + 0.2f); assertEquals(0f, now() % 0.25f, 0f)
        shot("globals-on.png")
        click("Snap on"); assertTrue(doc().steps.isEmpty())
        // one row each
        click("One row off"); idle(20); shot("globals-line.png")
        assertEquals(0, count("Fine")); assertTrue(find("Turned").boundsInRoot.top - find("Big").boundsInRoot.top < 45f)
        click("Big"); idle(20); assertEquals(1, count("Fine")); click("Big"); idle(20); assertEquals(0, count("Fine"))
        // filters
        click("Filter off"); click("Filter Text"); idle(20); assertEquals(0, count("Big")); assertEquals(1, count("Title")); shot("globals-filter.png")
        click("Filter Text on"); click("Filter Not used"); idle(20); assertEquals(0, count("Shift")); assertEquals(1, count("Title"))
        click("Filter All"); idle(20); assertEquals(1, count("Big"))
        // the panel of a value: the same rows
        vm.setFieldStep(size, 0.5f, 0f, 4f); idle(20)
        click("Big"); idle(20); click("Global value options"); idle(20); inMenu { click("Its panel") }; idle(30); shot("value-panel.png")
        assertTrue(count("Snap on") >= 1)
        com.subspace.stickerlab.ui.common.Folds.set(GLOBALS_ONE_ROW, false)
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
