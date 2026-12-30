package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.VarType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The compact cards of the variables in Library › Globals: value, range ends, options. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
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
        assertTrue(find("Petals").boundsInRoot.top - find("Glow size").boundsInRoot.top < 120f)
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
        click("Halve Max"); near(1.45f, v().max, 0.1f)
        // sideways first, then up and down too; up and down alone scrolls
        val was = v().max
        dragCorner(m.x, m.y, 30f, -60f); assertTrue("${v().max}", v().max > was + 0.45f)
        val now = v().max; drag(m.x, m.y, 0f, 30f); assertEquals(now, v().max, 0f)
        // two steps on each side, for the end that is picked (at first the high one)
        click("Reset the range"); assertEquals(1f, v().max, 0f); assertEquals(0f, v().min, 0f)
        click("Max lower by 0.1"); assertEquals(0.9f, v().max, 0f); click("Max higher by 0.1")
        click("Min field"); click("Min lower by 0.5"); click("Min lower by 0.1"); assertEquals(-0.6f, v().min, 0f); shot("vars-left.png")
        click("Max field"); click("Max higher by 0.5"); click("Max higher by 0.1"); assertEquals(1.6f, v().max, 0f)
        // both the same way, both mirrored, and one again
        click("One end only"); click("Both ends lower by 0.1"); assertEquals(1.5f, v().max, 0f); assertEquals(-0.7f, v().min, 0f); shot("vars-both.png")
        click("Both ends together"); click("Range lower by 0.5"); assertEquals(1f, v().max, 0f); assertEquals(-0.2f, v().min, 0f); click("Range higher by 0.5"); click("Halve the range"); click("Double the range")
        click("Both ends mirrored"); find("Max higher by 0.1")
        // whole numbers: only the range
        val at = v().value
        click("Range in decimals"); assertEquals(1.5f, v().max, 0f); click("Max higher by 5"); assertEquals(7f, v().max, 0f); click("Max higher by 1"); assertEquals(8f, v().max, 0f)
        assertEquals(at, v().value, 0f); assertEquals(VarType.FLOAT, v().type)
        click("Range in whole numbers"); find("Range in decimals")
        click("Snap on"); click("Free off"); assertTrue(v().free)
        // the wheel takes the slider's place
        val sl = find("Number slider").boundsInRoot
        click("Fine off"); idle(10); shot("vars-fine.png"); assertEquals(sl, find("Fine wheel").boundsInRoot); val half = find("Halve Max").boundsInRoot; val reset = find("Reset the range").boundsInRoot
        near(sl.left, half.left, 8f); near(sl.right, reset.right, 8f); near(sl.bottom, half.top, 1f)
        // whole numbers only: the range too, and it says so no more
        click("Value in decimals"); assertTrue(v().whole); assertEquals(0f, v().value % 1f, 0f); assertEquals(0, count("Range in")); click("Value in whole numbers"); assertTrue(!v().whole)
        near(find("Min field").boundsInRoot.right, find("Max lower by 0.1").boundsInRoot.right, 1f); near(find("Max field").boundsInRoot.left, find("Max higher by 0.1").boundsInRoot.left, 1f)
        click("What do these do?"); idle(20); inMenu { find("Snap:"); shot("vars-help.png") }
        // an integer's range starts in whole numbers
        click("Range off"); idle(10); assertEquals(1, count("Range in")); click("Max higher by 5"); assertEquals(17f, v("i").max, 0f); shot("vars-int.png")
        // its menu
        click("Global options"); idle(20); inMenu { click("Rename") }; idle(20); shot("vars-name.png")
        assertEquals("Glow size", v().name)
        click("Done"); idle(20); assertEquals(0, count("Done"))
        click("Global options"); idle(20); inMenu { click("Delete") }; assertEquals(4, vm.ui.value.doc.variables.size)
    }

    /** What holding the button [t] does. */
    private fun hold(t: String) { find(t).config[androidx.compose.ui.semantics.SemanticsActions.OnLongClick].action!!(); idle() }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
