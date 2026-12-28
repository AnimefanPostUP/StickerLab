package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The preview in an effect's header: the effect with its settings, a few frames of the loop. */
@RunWith(RobolectricTestRunner::class)
class FxFramesTest : RealEditor() {
    private val hue = VisualMod.create(ModType.RAINBOW); private val glow = VisualMod.create(ModType.GLOW)
    private val doc = Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(hue.copy(on = false), glow)) } }

    @Test fun framesSpreadOverTheLoop() {
        assertEquals(listOf(0, 3, 6, 10, 13, 16, 20, 23, 26), fxFrameIndices(9, 30))
        assertEquals(listOf(0, 1, 2, 3), fxFrameIndices(9, 4))
        assertEquals(listOf(0), fxFrameIndices(1, 30))
    }

    @Test fun onlyThatEffectOrAllOfThem() {
        val el = doc.elements.first().id
        fxFramesDoc(doc, el, hue.id, true)!!.let { assertEquals(listOf(hue.id), it.element(el)!!.mods.map { m -> m.id }); assertTrue(it.element(el)!!.mods[0].on); assertEquals(setOf(el), it.solo) }
        assertEquals(listOf(hue.id, glow.id), fxFramesDoc(doc, el, glow.id, false)!!.element(el)!!.mods.map { it.id })
        assertNull(fxFramesDoc(doc, el, "gone", true))
    }

    @Test fun aPreviewInTheHeaderThatPlays() {
        open(doc)
        val small = find("Preview of ${hue.title}").boundsInRoot
        assertTrue("$small", small.width in 40f..48f && small.height in 40f..48f)
        // drawn, and other frames as time goes on
        fun picture(): Int {
            root.draw(android.graphics.Canvas(sheet))
            var h = 0; for (y in 0 until 40 step 2) for (x in 0 until 40 step 2) h = h * 31 + sheet.getPixel(small.left.toInt() + 2 + x, small.top.toInt() + 2 + y)
            return h
        }
        val seen = HashSet<Int>(); repeat(60) { seen += picture(); idle(4) }
        assertTrue("${seen.size}", seen.size > 1)
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "fxheader.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        click("Preview of ${hue.title}"); inMenu { find("${hue.title}, bigger"); find("Frames"); click("Only this effect") }
        assertEquals(false, prefs.settings.value.fxFramesAlone)
        prefs.update { it.toggled(com.subspace.stickerlab.data.FxBarItem.FRAMES) }; idle(20)
        assertEquals(0, nodes().count { text(it).startsWith("Preview of ") })
    }
}
