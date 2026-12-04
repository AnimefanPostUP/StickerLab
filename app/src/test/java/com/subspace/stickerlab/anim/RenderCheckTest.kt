package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BUILT_IN_PRESETS
import com.subspace.stickerlab.data.OutputSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every built-in preset with a synthetic StickerCreator-like sticker (white die-cut
 * border, black outline, white eyes) on real Skia (Robolectric native graphics). Writes contact
 * sheets and GIFs to app/build/render-check for looking at, and checks basic invariants.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RenderCheckTest {
    private val out = File("build/render-check").apply { mkdirs() }

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(300, 240, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val blob = Path().apply { addOval(20f, 20f, 280f, 220f, Path.Direction.CW) }
        p.color = Color.WHITE; c.drawPath(blob, p) // die-cut border
        p.color = Color.rgb(255, 140, 40); c.drawOval(40f, 40f, 260f, 200f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 7f; p.color = Color.BLACK
        c.drawOval(40f, 40f, 260f, 200f, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE // eyes: white inside, must survive the key
        c.drawCircle(115f, 105f, 22f, p); c.drawCircle(185f, 105f, 22f, p)
        p.color = Color.BLACK
        c.drawCircle(120f, 108f, 9f, p); c.drawCircle(190f, 108f, 9f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 6f
        c.drawArc(110f, 120f, 190f, 175f, 20f, 140f, false, p)
        return b
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun presetsContactSheet() {
        val src = sticker()
        val size = 160
        val cols = 8
        val r = FrameRenderer(size)
        val presets = BUILT_IN_PRESETS
        val sheet = Bitmap.createBitmap(cols * size, presets.size * size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        // gray checker, so transparency is visible
        val cell = Paint()
        for (y in 0 until sheet.height step 16) for (x in 0 until sheet.width step 16) {
            cell.color = if ((x / 16 + y / 16) % 2 == 0) Color.rgb(200, 200, 200) else Color.rgb(150, 150, 150)
            sc.drawRect(x.toFloat(), y.toFloat(), x + 16f, y + 16f, cell)
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLUE; textSize = 14f }
        for ((row, preset) in presets.withIndex()) {
            val doc = AnimDoc(output = OutputSettings(size = size, frames = cols)).withLook(preset.doc)
            val prep = StickerPrep.prepare(src, size, doc.key)
            for (i in 0 until cols) {
                val f = r.render(prep, doc, i, cols)
                sc.drawBitmap(f, (i * size).toFloat(), (row * size).toFloat(), null)
            }
            sc.drawText(preset.name, 4f, row * size + 16f, label)
        }
        save(sheet, "presets.png")
    }

    @Test
    fun keyRemovesOnlyTheOuterBorder() {
        val src = sticker()
        val p = StickerPrep.prepare(src, 300, com.subspace.stickerlab.data.KeySettings(on = true, contiguous = true))
        // border pixel (white, outside the outline): removed
        assertTrue((p.sticker.getPixel(150, 28) ushr 24) < 30)
        assertTrue((p.keyMask!!.getPixel(150, 28) ushr 24) > 200)
        // eye (white, enclosed by the outline): kept
        assertEquals(255, p.sticker.getPixel(105, 100) ushr 24)
        // body: kept
        assertEquals(255, p.sticker.getPixel(80, 160) ushr 24)
        save(p.sticker, "keyed.png")
    }

    @Test
    fun loopIsSeamless() {
        // frame N (t = 1) must equal frame 0 for every preset
        val src = sticker()
        val r = FrameRenderer(96)
        for (preset in BUILT_IN_PRESETS) {
            val doc = AnimDoc().withLook(preset.doc)
            val prep = StickerPrep.prepare(src, 120, doc.key)
            val a = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            r.render(prep, doc, 0f, a)
            r.render(prep, doc, 1f, b)
            var diff = 0L
            for (y in 0 until 96) for (x in 0 until 96) {
                val p = a.getPixel(x, y); val q = b.getPixel(x, y)
                for (sh in intArrayOf(0, 8, 16, 24)) diff += Math.abs(((p shr sh) and 0xFF) - ((q shr sh) and 0xFF))
            }
            assertTrue("${preset.name}: loop jumps (diff $diff)", diff / (96 * 96 * 4.0) < 1.5)
        }
    }

    @Test
    fun gifExport() = runBlocking {
        val src = sticker()
        for (name in listOf("Party", "Rainbow border", "Jelly")) {
            val preset = BUILT_IN_PRESETS.first { it.name == name }
            val doc = AnimDoc(output = OutputSettings(size = 256, frames = 24)).withLook(preset.doc)
            val f = File(out, name.replace(' ', '_') + ".gif")
            var last = 0f
            GifExport.write(src, doc, f) { last = it }
            assertEquals(1f, last)
            assertTrue(f.length() > 1000)
            // the platform decoder reads it back
            val first = BitmapFactory.decodeFile(f.path)
            assertEquals(256, first.width)
        }
    }
}
