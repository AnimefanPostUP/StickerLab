package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.ui.common.BubblePic
import com.subspace.stickerlab.ui.common.SliderLook
import com.subspace.stickerlab.ui.common.bubbleFine
import com.subspace.stickerlab.ui.common.bubblePicOf
import com.subspace.stickerlab.ui.common.bubbleSplit
import com.subspace.stickerlab.ui.common.bubbleStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings of an effect as bubbles: how they are slid, tapped and grouped. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2400dp-port-night-xhdpi")
class BubbleSliderTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "$name.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun effect(type: EffectType) {
        SliderLook.bubbles = true
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(type))) } })
        prefs.update { it.copy(panelHeightDp = 1200) }; idle(20)
        settings()
        click("Look"); idle(10)
    }

    private fun strip(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun state(t: String) = find(t).config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]

    @Test fun aShadowInBubbles() {
        effect(EffectType.SHADOW)
        shot("look")
        val at = find("Darkness").boundsInRoot.center
        assertEquals("0.50", state("Darkness"))
        // the name: single steps
        click("Darkness", 1); idle(10)
        // (it is placed once what it stands over is drawn)
        root.draw(android.graphics.Canvas(sheet)); idle(10)
        inMenu { find("One step more"); strip("strip"); click("One step more") }
        assertEquals("0.51", state("Darkness"))
        inMenu { click("Reset Darkness") }; assertEquals("0.50", state("Darkness"))
        // (its strip goes)
        inMenu { root.dispatchKeyEvent(android.view.KeyEvent(0, android.view.KeyEvent.KEYCODE_BACK)); root.dispatchKeyEvent(android.view.KeyEvent(1, android.view.KeyEvent.KEYCODE_BACK)) }; idle(10)
        // up: 200 dp are the whole range (here 2 px a dp)
        drag(at.x, at.y, 0f, -80f)
        near(0.63f, state("Darkness").toFloat(), 0.04f)
        val was = state("Darkness")
        // the switch over the list leaves room for the list's ⋮
        find("Image: all effects").boundsInRoot.let { assertTrue("$it", it.width > 34f && it.right <= root.width) }
        // what stands over it meanwhile, higher where the finger goes up to it
        fun touch(a: Int, dx: Float, dy: Float, t: Long) { val e = android.view.MotionEvent.obtain(0L, t, a, at.x + dx, at.y + dy, 0); root.dispatchTouchEvent(e); e.recycle(); idle(6) }
        touch(0, 0f, 0f, 0); for (i in 1..8) touch(2, 0f, -i * 8f, i * 16L); inMenu { find("0.00"); find("1.00"); strip("fast") }; shot("held")
        assertTrue(state("Darkness").toFloat() > was.toFloat() + 0.05f)
        // on sideways, in the same touch: hundredths
        val up = state("Darkness").toFloat()
        for (i in 1..20) touch(2, i * 8f, -64f, 200L + i * 16L); inMenu { find("↔"); strip("fine") }
        touch(1, 160f, -64f, 600); near(up + 0.025f, state("Darkness").toFloat(), 0.016f)
        // down to the end: not past the limit
        drag(at.x, at.y, 0f, 500f); assertEquals("0.00", state("Darkness"))
        // a double tap: as it was to start with
        repeat(2) { val t = android.os.SystemClock.uptimeMillis(); for (a in 0..1) { val e = android.view.MotionEvent.obtain(t, t + a * 20, a, at.x, at.y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) } }
        idle(); assertEquals("0.50", state("Darkness"))
        tabs()
    }

    private fun tabs() {
        click("Shadow: drop"); find("Shadow: on the ground"); shot("ground"); click("Shadow: on the ground")
        click("Filled with: "); shot("fills"); click("Dots"); find("Filled with: Dots")
        click("Mix · Color"); shot("mix"); click("Gradient: "); shot("grads"); click("Gradient: Around"); find("Gradient: Around"); shot("mix2")
        click("Motion · Place"); shot("place")
        // Where and When: beside each other, a menu that stays open while trying
        assertEquals(find("Where: Everywhere").boundsInRoot.top, find("When: All the time").boundsInRoot.top, 1f)
        click("When: All the time"); idle(10); inMenu { click("Bursts"); idle(5); click("Bursts") }; idle(10)
        find("When: Bursts"); assertTrue(nodes().none { text(it) == "Next" })
        click("Where: Everywhere"); idle(10); root.draw(android.graphics.Canvas(sheet)); idle(10); inMenu { click("Edge"); strip("where"); click("Close") }; idle(10); find("Where: Near the edge"); shot("place2")
        assertTrue(AppSettings().bubbleSliders)
        click("Bubble sliders: on"); assertEquals(false, prefs.settings.value.bubbleSliders)
    }

    @Test fun rules() {
        assertEquals(BubblePic.OPACITY, bubblePicOf("Darkness")); assertEquals(BubblePic.ANGLE, bubblePicOf("Angle", "%.0f°"))
        assertEquals(BubblePic.TURNS, bubblePicOf("Light turns / loop")); assertEquals(BubblePic.PLAIN, bubblePicOf("Sparkle"))
        assertEquals("0.25", com.subspace.stickerlab.ui.common.inDisc("0.25 loop")); assertEquals("0.30\n(0.55)", com.subspace.stickerlab.ui.common.inDisc("0.30 (0.55)"))
        // groups: beside each other while they fit, one without a width takes a row
        assertEquals(listOf(listOf(0, 1), listOf(2), listOf(3, 4)), com.subspace.stickerlab.ui.common.groupRows(listOf(100, 90, null, 100, 100), 210, 4))
        assertEquals(1f, bubbleStep("%.0f", 5f, true)); assertEquals(0.01f, bubbleStep("%.2f", 1f, false), 1e-6f); assertEquals(0.0005f, bubbleStep("%.2f", 0.1f, false), 1e-6f)
        assertEquals(false, bubbleFine(null, 9f, 3f)); assertEquals(false, bubbleFine(false, 9f, 12f)); assertEquals(true, bubbleFine(false, 5f, 20f)); assertEquals(false, bubbleFine(true, 20f, 5f))
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4)), bubbleSplit(List(5) { 1f }, 4f)); assertEquals(1, bubbleSplit(List(4) { 1f }, 4f).size)
    }
}
