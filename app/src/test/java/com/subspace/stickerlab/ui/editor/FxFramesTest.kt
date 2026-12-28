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

/** An effect's frames preview: the effect with its settings, as tiles over the loop. */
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

    @Test fun nineTilesUnderTheBar() {
        open(doc)
        fun tiles() = nodes().count { text(it).matches(Regex("Frame \\d+")) }
        assertEquals(0, tiles())
        click("Frames preview: the effect over the loop")
        find("Frame 1"); repeat(60) { if (tiles() < 9) idle(5) }
        assertEquals(9, tiles())
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "frames.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        prefs.update { it.copy(fxFrames = 4) }; idle(20); find("Frame 1"); repeat(60) { if (tiles() != 4) idle(5) }
        assertEquals(4, tiles())
        click("Hide the frames preview"); assertEquals(0, tiles())
    }
}
