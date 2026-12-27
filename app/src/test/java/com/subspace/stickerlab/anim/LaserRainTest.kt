package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Laser rain at an angle: fills the frame in every direction and loops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LaserRainTest {
    private val n = 160

    private fun shot(turn: Float, t: Float): Bitmap {
        val m = VisualMod.create(ModType.LASER_RAIN).let { it.copy(id = "m", params = it.params + ("turn" to turn) + ("count" to 60f) + ("angle" to 0f)) }
        val d = AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.2f), mods = listOf(m))))
        LayerCache.clear(); LayerHistory.clear()
        return Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { FrameRenderer(n, allowGpu = false).render({ null }, d, t, it, cameraView = true) }
    }

    private fun off(a: Bitmap, b: Bitmap): Int = (0 until n * n).count { k -> val x = a.getPixel(k % n, k / n); val y = b.getPixel(k % n, k / n); (0..24 step 8).any { abs(((x ushr it) and 255) - ((y ushr it) and 255)) > 24 } }

    @Test fun everyAngleFillsTheFrameAndLoops() {
        val sheet = Bitmap.createBitmap(n * 5, n * 2, Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF202030.toInt())
        for ((j, turn) in listOf(0f, 30f, 90f, -135f, 180f).withIndex()) {
            val a = shot(turn, 0f)
            c.drawBitmap(a, j * n * 1f, 0f, null); c.drawBitmap(shot(turn, 0.3f), j * n * 1f, n * 1f, null)
            // each quarter of the frame gets its share over the loop
            val lit = IntArray(4)
            for (t in listOf(0f, 0.13f, 0.3f, 0.41f)) shot(turn, t).let { b -> for (k in 0 until n * n) if ((b.getPixel(k % n, k / n) ushr 24) > 60) lit[(if (k % n < n / 2) 0 else 1) + (if (k / n < n / 2) 0 else 2)]++ }
            assertTrue("$turn: ${lit.toList()}", lit.min() > lit.max() / 4)
            // the end of the loop goes on into its start like any other moment
            val seam = off(shot(turn, 0.9995f), a); val usual = listOf(0.21f, 0.47f, 0.73f).maxOf { off(shot(turn, it), shot(turn, it + 0.0005f)) }
            assertTrue("$turn jumps: $seam, usually $usual", seam <= usual * 2 + 60)
        }
        File("build/render-check").mkdirs(); File("build/render-check/laser-rain.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
