package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.SpriteSheet
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SpriteSheetTest {
    @Test
    fun framesStepThroughTheLoop() {
        val s = SpriteSheet(on = true, cols = 4, rows = 1)
        assertEquals(listOf(0, 1, 2, 3), (0 until 4).map { SpriteSheets.index(s, it / 4f + 0.01f, 2f) })
        // twice per loop
        assertEquals(listOf(0, 2, 0, 2), (0 until 4).map { SpriteSheets.index(s.copy(plays = 2), it / 4f + 0.01f, 2f) })
        // ping-pong: 0 1 2 3 2 1
        assertEquals(listOf(0, 1, 2, 3, 2, 1), (0 until 6).map { SpriteSheets.index(s.copy(pingPong = true), it / 6f + 0.01f, 2f) })
        // 3 of the 4 cells used
        assertEquals(setOf(0, 1, 2), (0 until 30).map { SpriteSheets.index(s.copy(frames = 3), it / 30f, 2f) }.toSet())
        // 2 frames a second over a 2 s loop: 4 steps
        assertEquals(listOf(0, 1, 2, 3), (0 until 4).map { SpriteSheets.index(s.copy(fps = 2f), it / 4f + 0.01f, 2f) })
        // last frame meets the first: the loop end is frame 0 again
        assertEquals(0, SpriteSheets.index(s, 1f, 2f))
        // over its life
        assertEquals(3, SpriteSheets.particleFrame(s, SpriteSheets.MODE_LIFE, 0f, 1f, 0.99f, 0f))
        assertEquals(2, SpriteSheets.particleFrame(s, SpriteSheets.MODE_RANDOM, 0f, 1f, 0f, 0.6f))
    }

    @Test
    fun layoutFitsAndStaysSquarish() {
        val (c, r, k) = SpriteSheets.layout(12, 100, 100, 2048)
        assertTrue(c * r >= 12)
        assertEquals(1f, k, 0f)
        assertTrue(c in 3..4)
        val (c2, r2, k2) = SpriteSheets.layout(64, 500, 300, 2048)
        assertTrue(c2 * 500 * k2 <= 2048.5f && r2 * 300 * k2 <= 2048.5f)
    }

    /** Two cells (red | blue): the sticker shows red in the first half of the loop and blue in the second. */
    @Test
    fun stickerShowsOneFrameAtATime() {
        val sheet = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply {
            drawRect(0f, 0f, 32f, 32f, android.graphics.Paint().apply { color = Color.RED })
            drawRect(32f, 0f, 64f, 32f, android.graphics.Paint().apply { color = Color.BLUE })
        }
        val prep = PreparedSticker(sheet, null)
        val el = Element(
            id = "s", kind = ElementKind.STICKER, image = "x.png", transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f),
            sheet = SpriteSheet(on = true, cols = 2, rows = 1),
        )
        val doc = AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(el))
        val r = FrameRenderer(64, allowGpu = false)
        val a = r.render(StickerSource { prep }, doc, 2, 10, false).getPixel(32, 32)
        val b = r.render(StickerSource { prep }, doc, 7, 10, false).getPixel(32, 32)
        assertTrue("first half red: ${Integer.toHexString(a)}", Color.red(a) > 200 && Color.blue(a) < 50)
        assertTrue("second half blue: ${Integer.toHexString(b)}", Color.blue(b) > 200 && Color.red(b) < 50)
        // square cells: the frame is drawn square, not as wide as the sheet
        val st = SceneEval(doc, 0.1f, 64, StickerSource { prep }).state("s")!!
        assertEquals(32, st.sticker!!.sticker.width)
        assertEquals(sheet, st.sticker!!.sheetOf!!.sticker)
        assertTrue(KeySettings().on.not())
    }

    /** Particles with a sheet sprite: "Random frame" shows both cells' colors across the system. */
    @Test
    fun particlesPickTheirOwnFrames() {
        val sheet = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply {
            drawRect(0f, 0f, 32f, 32f, android.graphics.Paint().apply { color = Color.RED })
            drawRect(32f, 0f, 64f, 32f, android.graphics.Paint().apply { color = Color.BLUE })
        }
        val prep = PreparedSticker(sheet, null)
        val spr = Element(id = "s", kind = ElementKind.STICKER, image = "x.png", visible = false, sheet = SpriteSheet(on = true, cols = 2, rows = 1))
        val ps = Element(
            id = "p", kind = ElementKind.PARTICLES, particleSprite = "s", transform = Transform(x = 0.5f, y = 0.5f),
            particles = mapOf(
                "shape" to ParticleSpecs.SHAPE_STICKER.toFloat(), "count" to 40f, "emitter" to 5f, "speed" to 0f, "noise" to 0f,
                "size" to 0.06f, "fadeIn" to 0f, "fadeOut" to 0f, "sizeEnd" to 1f, "sheetMode" to SpriteSheets.MODE_RANDOM.toFloat(),
            ),
        )
        val doc = AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(spr, ps))
        val b = FrameRenderer(96, allowGpu = false).render(StickerSource { prep }, doc, 0, 10, false)
        var red = 0; var blue = 0
        for (y in 0 until 96) for (x in 0 until 96) {
            val c = b.getPixel(x, y)
            if (Color.alpha(c) < 200) continue
            if (Color.red(c) > 200 && Color.blue(c) < 60) red++
            if (Color.blue(c) > 200 && Color.red(c) < 60) blue++
        }
        assertTrue("red $red, blue $blue", red > 20 && blue > 20)
    }
}
