package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.ParticleSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The particle shape / trail texture library ([ParticleShapes], [TrailTextures]) and trails. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleShapesTest {
    @Test fun everyShapeAndTrailDraws() {
        val n = ParticleShapes.defs.size
        assertTrue("$n shapes", n >= 420)
        assertEquals(ParticleShapes.FIRST + n, ParticleSpecs.SHAPES.size)
        assertEquals("names are unique", n, ParticleShapes.names.toSet().size)
        for (i in 0 until n) {
            val b = ParticleShapes.thumb(ParticleShapes.FIRST + i, 48)
            var any = false
            for (y in 0 until 48) for (x in 0 until 48) if (Color.alpha(b.getPixel(x, y)) > 20) any = true
            assertTrue("${ParticleShapes.defs[i].name} draws something", any)
        }
        assertTrue(TrailTextures.defs.size >= 130)
        assertEquals("trail names are unique", TrailTextures.defs.size, TrailTextures.names.toSet().size)
        // (projects store numbers: the first ones stay what they were)
        assertEquals("Pentagon", ParticleShapes.names[0]); assertEquals("Soft line", TrailTextures.names[0])
        for (i in TrailTextures.defs.indices) {
            val b = TrailTextures.bitmap(i)
            var any = false
            for (y in 0 until b.height) for (x in 0 until b.width) if (Color.alpha(b.getPixel(x, y)) > 20) any = true
            assertTrue("${TrailTextures.defs[i].name} draws something", any)
        }
    }

    /** Writes contact sheets when SHEET_DIR is set (to look at the library). */
    @Test fun contactSheets() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val n = ParticleShapes.defs.size; val cols = 14; val cell = 72
        val sheet = Bitmap.createBitmap(cols * cell, ((n + cols - 1) / cols) * cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet); c.drawColor(Color.rgb(40, 40, 52))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) c.drawBitmap(ParticleShapes.thumb(ParticleShapes.FIRST + i, cell - 6), (i % cols) * cell + 3f, (i / cols) * cell + 3f, p)
        File(dir, "shapes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val m = TrailTextures.defs.size
        val ts = Bitmap.createBitmap(4 * 140, ((m + 3) / 4) * 40, Bitmap.Config.ARGB_8888)
        val tc = Canvas(ts); tc.drawColor(Color.rgb(40, 40, 52))
        for (i in 0 until m) tc.drawBitmap(TrailTextures.bitmap(i), (i % 4) * 140f + 6f, (i / 4) * 40f + 4f, p)
        File(dir, "trails.png").outputStream().use { ts.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun trailsDrawBehindParticles() {
        val size = 200
        fun render(trail: Boolean): Bitmap {
            val el = com.subspace.stickerlab.data.Element(id = "p", kind = com.subspace.stickerlab.data.ElementKind.PARTICLES).let { e ->
                e.copy(particles = mapOf("count" to 6f, "trailTex" to 3f, "trailSteps" to 20f, "spread" to 60f, "speed" to 0.5f, "direction" to 0f, "life" to 1f, "trail" to if (trail) 1f else 0f, "trailLen" to 0.2f, "size" to 0.03f, "trailWidth" to 1f, "fadeIn" to 0f, "fadeOut" to 0f))
            }
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            ParticleDrawer(size.toFloat()).draw(Canvas(b), el, android.graphics.Matrix().apply { setTranslate(100f, 100f) }, 0.5f, null)
            return b
        }
        fun count(b: Bitmap): Int { var n = 0; for (y in 0 until size) for (x in 0 until size) if (Color.alpha(b.getPixel(x, y)) > 30) n++; return n }
        System.getenv("SHEET_DIR")?.let { d -> File(d, "trail.png").outputStream().use { render(true).compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val a = count(render(false)); val t = count(render(true))
        assertTrue("trail adds pixels: $a -> $t", t > a * 2)
    }
}
