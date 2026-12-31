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

/** The pinned values in Library › Globals: their cards, one row each, search and filters. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-mdpi", application = android.app.Application::class)
class PinCardTest : RealEditor() {
    private lateinit var vm: EditorViewModel
    private fun count(t: String) = nodes().count { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }

    /** The same rows as a global's, on its own range and steps; one row each, searched and filtered. */
    @Test fun pins() {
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
        assertTrue("not loaded: ${vm.ui.value.message}", vm.ui.value.loaded)
        fun doc() = vm.ui.value.doc
        fun now() = Props.number(doc(), size)!!
        com.subspace.stickerlab.ui.common.Folds.set("inputs/fields", true); com.subspace.stickerlab.ui.common.Folds.set(GLOBALS_ONE_ROW, false)
        prefs.update { it.copy(panelHeightDp = 640) }; idle()
        click("Library"); idle(20); click("Globals"); idle(20); shot("glob.png")
        val was = now()
        // Range on changes nothing by itself
        click("Range off"); assertTrue(doc().ranges.isEmpty() && doc().globals[0].max == null)
        val top = Props.spec(doc(), size)!!.max
        click("Max higher by 0.5"); near(top + 0.5f, doc().globals[0].max!!, 1e-4f); assertEquals(was, now(), 0f)
        click("Reset the range"); assertEquals(null, doc().globals[0].max)
        click("Snap off"); click("Step 0.25"); assertEquals(0.25f, doc().steps.single().step, 0f); assertEquals(size, doc().steps.single().path)
        val s = find("Number slider").boundsInRoot
        drag(s.center.x, s.center.y, 50f, 0f); assertTrue("${now()}", now() > was + 0.2f); assertEquals(0f, now() % 0.25f, 0f)
        shot("globals-on.png")
        click("Snap on"); assertTrue(doc().steps.isEmpty())
        // one row each
        click("One row off"); idle(20); shot("globals-line.png")
        assertEquals(0, count("Fine")); assertTrue(find("Turned").boundsInRoot.top - find("Big").boundsInRoot.top < 45f)
        click("Big"); idle(20); find("Fine off"); click("Big"); idle(20); assertEquals(0, count("Fine"))
        // filters
        click("Filter off"); click("Filter Text"); idle(20); assertEquals(0, count("Big")); find("Title"); shot("globals-filter.png")
        click("Filter Text on"); click("Filter Not used"); idle(20); assertEquals(0, count("Shift")); find("Title")
        click("Filter All"); idle(20); find("Big")
        // the panel of a value: the same rows
        vm.setFieldStep(size, 0.5f, 0f, 4f); idle(20)
        click("Big"); idle(20); click("Pin options"); idle(20); inMenu { click("Its panel") }; idle(30); shot("value-panel.png")
        find("Snap on"); find("Value settings"); find("Copy")
        // the link: its state in the header opens its settings
        find("Not linked"); click("Link status"); click("Link status")
        com.subspace.stickerlab.ui.common.Folds.set(GLOBALS_ONE_ROW, false)
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
