package com.subspace.stickerlab

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import com.subspace.stickerlab.anim.AnimSheets
import com.subspace.stickerlab.anim.ParticleDrawer
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnimSheetsTest {
    private fun pixels(b: Bitmap, x: Int, y: Int, w: Int) = IntArray(w * w).also { b.getPixels(it, 0, w, x, y, w, w) }

    @Test fun allOfThemMove() {
        assertEquals(77, AnimSheets.defs.size)
        assertEquals(77, AnimSheets.defs.map { it.name }.toSet().size)
        val overview = Bitmap.createBitmap(8 * 96, AnimSheets.defs.size * 96, Bitmap.Config.ARGB_8888)
        val o = Canvas(overview).apply { drawColor(0xFF2E2E38.toInt()) }
        for ((i, d) in AnimSheets.defs.withIndex()) {
            val b = AnimSheets.bitmap(i)
            val w = b.width / AnimSheets.COLS
            val frames = (0 until AnimSheets.FRAMES).map { pixels(b, it % 4 * w, it / 4 * w, w) }
            assertTrue("${d.name} is empty", frames.count { f -> f.any { it ushr 24 > 60 } } >= 12)
            assertTrue("${d.name} stands still", frames.map { it.contentHashCode() }.toSet().size >= 3)
            for (k in 0 until 8) {
                val f = k * 2
                o.drawBitmap(b, android.graphics.Rect(f % 4 * w, f / 4 * w, f % 4 * w + w, f / 4 * w + w), android.graphics.Rect(k * 96, i * 96, k * 96 + 96, i * 96 + 96), null)
            }
        }
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "anims.png").outputStream().use { overview.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    @Test fun particlesShowThem() {
        fun draw(extra: Map<String, Float>): IntArray {
            val el = Element(id = "p", kind = ElementKind.PARTICLES, particles = mapOf("size" to 30f, "count" to 12f) + extra)
            val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            ParticleDrawer(256f).draw(Canvas(b), el, Matrix().apply { setTranslate(128f, 128f) }, 0.3f, null)
            return pixels(b, 0, 0, 256)
        }
        val plain = draw(emptyMap()); val flames = draw(mapOf("anim" to 1f))
        assertTrue(flames.any { it ushr 24 > 100 })
        assertTrue(!flames.contentEquals(plain))
    }
}
