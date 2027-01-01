package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.*
import com.subspace.stickerlab.ui.common.timelineLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The motions' cards (preview, switch, folding), the blend menu's dot, the items-per-row bar and the output's timeline sliders. */
@RunWith(RobolectricTestRunner::class)
class SmallIssuesTest : RealEditor() {
    private val el = Element(id = "s", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.GLOW)), motion = MotionSettings().added("bounce").added("spin"))
    private val doc = AnimDoc(elements = listOf(el))
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); idle(4); root.draw(android.graphics.Canvas(sheet))
        java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun onlyThatMotion() {
        val d = motionFramesDoc(doc, "s", "spin", true)!!.element("s")!!
        assertEquals(listOf("spin"), d.motion.components()); assertTrue(d.mods.isEmpty() && d.motion.on && d.motion.spin.on)
        assertEquals(listOf("bounce", "spin"), motionFramesDoc(doc, "s", "spin", false)!!.element("s")!!.motion.components())
        assertNull(motionFramesDoc(doc, "s", "wobble", true))
    }

    @Test fun linesStayApart() {
        assertEquals(5 to 10, timelineLines(3f, 7f)); assertEquals(10 to 20, timelineLines(1f, 7f)); assertEquals(50 to 100, timelineLines(0.3f, 7f))
    }

    /** (One screen for all of it: a second one in the same class stands still here.) */
    @Test fun onTheScreen() {
        fun shotMenu(name: String) = System.getenv("SHEET_DIR")?.let { dir -> inMenu {
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); repeat(3) { root.draw(android.graphics.Canvas(b)); idle(5) }; root.draw(android.graphics.Canvas(b))
            java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        } }
        open(doc); prefs.update { it.copy(panelHeightDp = 420) }; idle(20)
        // the mode that was set when the menu opened keeps its dot
        click(ModBlend.entries.first { it == el.mods[0].blend }.label); idle(10)
        fun dots() = inMenu { nodes().filter { it.config.getOrNull(SemanticsProperties.StateDescription) == "Before" } }
        val at = dots().single().boundsInRoot
        inMenu { click("Next blend mode"); click("Next blend mode") }; idle(5)
        dots().single().boundsInRoot.let { assertEquals(at.topLeft, it.topLeft) }; shotMenu("blend-dot.png")
        inMenu { click("Previous blend mode"); click("Previous blend mode") }
        dismiss()
        // items per row
        click("Add an effect"); idle(20)
        click("Items per row"); idle(5); inMenu { click("+4"); click("−1") }; assertEquals(7, prefs.settings.value.pickerColumns)
        inMenu { val b = find("7 per row").boundsInRoot; assertTrue("$b", b.width > 40f) }; shot("columns.png"); shotMenu("columns-bar.png")
        inMenu { click("Done") }; back()
        // the motions' cards
        click("Motion"); idle(30); find("Preview of Bounce"); shot("motions.png")
        click("Unfold all motions"); idle(10); find("Fold all motions"); shot("motions-open.png"); click("Fold all motions"); idle(10); find("Unfold all motions")
        // a motion's small window
        click("Copy / paste this motion"); find("Open the whole property panel"); find("Additive"); click("Copy", nodes().filter { text(it).startsWith("Copy") && !it.boundsInRoot.isEmpty }.indexOfFirst { text(it) == "Copy" }); idle(10); find("CLIPBOARD"); shot("motion-popup.png")
        click("Additive"); idle(10); find("Overwrite"); click("Open the whole property panel"); idle(20); find("Not linked"); click("Close"); idle(20)
        // the output's sliders
        click("Output"); idle(20); find("Frames"); shot("output.png")
        // length and frame rate are locked: the frames follow a drag of the length, and cannot be dragged
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun out() = vm.ui.value.doc.output
        val was = out()
        find("Frames").boundsInRoot.let { drag(it.right + 120f, it.center.y, 150f, 0f, rest = 100) }; assertEquals(was, out())
        find("Length").boundsInRoot.let { drag(it.right + 120f, it.center.y, 60f, 0f, rest = 100) }
        assertEquals(was.delayCs, out().delayCs); assertTrue(out().ownFrames != was.ownFrames); assertEquals(out().targetCs / out().delayCs.toFloat(), out().ownFrames.toFloat(), 0.51f)
        // only the length is locked: a drag of it moves both others
        click("Frame rate"); assertEquals(listOf(com.subspace.stickerlab.data.TimingLock.LENGTH), out().held); val one = out()
        find("Length").boundsInRoot.let { drag(it.right + 120f, it.center.y, 200f, 0f, rest = 100) }; idle(10); shot("output2.png")
        assertTrue("${out()}", out().delayCs != one.delayCs && out().ownFrames != one.ownFrames)
        click("Unlock up to"); idle(10); shot("output-free.png")
    }

    /** Closes a menu with the back key. */
    private fun dismiss() { inMenu { for (a in listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) root.dispatchKeyEvent(android.view.KeyEvent(a, android.view.KeyEvent.KEYCODE_BACK)) }; idle(20) }

    private fun back() {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        c.onBackPressedDispatcher.onBackPressed(); idle(20)
    }
}
