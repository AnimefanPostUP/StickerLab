package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RuntimeShader
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Background variations of [BgNew]: the shader draws what the CPU draws, they move, and a sheet to look at (build/render-check/backgrounds-new*.png). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewBackgroundsTest {
    private val names = BgStyles.styles.map { it.name }.dropWhile { it != "Layered hills" }

    private fun cpu(i: Int, s: Int, t: Float, seed: Int = 1): IntArray {
        val st = BgStyles.get(i); val px = IntArray(s * s)
        BgStyles.renderInto(px, st, s, s, s / 2f, s / 2f, s.toFloat(), t, 1, 0.5f, 0f, 0.5f, 0.1f, seed, st.colors[0], st.colors[1], st.colors[2])
        return px
    }

    private fun gpu(i: Int, s: Int, t: Float, seed: Int = 1): IntArray {
        val st = BgStyles.get(i)
        val sh = GpuBgStyles.shader(i, s / 2f, s / 2f, s.toFloat(), t, 1, 0.5f, 0f, 0.5f, 0.1f, seed, st.colors[0], st.colors[1], st.colors[2])
            ?: throw AssertionError(runCatching { RuntimeShader(GpuBgStyles.sources().getValue("background ${st.name}")) }.exceptionOrNull()?.message)
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), Paint().apply { shader = sh })
        return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    }

    /** Percent of pixels further apart than [tol]. */
    private fun off(a: IntArray, b: IntArray, tol: Int) =
        a.indices.count { k -> (0..2).any { q -> abs(((a[k] ushr (8 * q)) and 255) - ((b[k] ushr (8 * q)) and 255)) > tol } } * 100f / a.size

    @Test
    fun shaderDrawsTheSame() {
        val bad = ArrayList<String>()
        for (n in names) {
            val i = BgStyles.indexOf(n)
            for (t in listOf(0.3f, 0.77f)) try {
                val o = off(cpu(i, 90, t), gpu(i, 90, t), 16)
                if (o > 2f) bad += "$n at $t: $o %"
            } catch (e: AssertionError) { bad += "$n: ${e.message?.take(400)}"; break }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test
    fun theyMove() {
        val still = names.filter { n -> BgStyles.indexOf(n).let { i -> listOf(0.13f, 0.37f, 0.61f).maxOf { off(cpu(i, 60, 0f), cpu(i, 60, it), 10) } < 1f } }
        assertTrue("still: $still", still.isEmpty())
    }

    @Test
    fun sheet() {
        val s = 150; val cols = 6
        names.chunked(24).forEachIndexed { page, list ->
            val rows = (list.size + cols - 1) / cols
            val b = Bitmap.createBitmap(cols * (s + 6), rows * (s + 20), Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(Color.WHITE)
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
            list.forEachIndexed { k, n ->
                val x = k % cols * (s + 6f); val y = k / cols * (s + 20f)
                c.drawBitmap(Bitmap.createBitmap(cpu(BgStyles.indexOf(n), s, 0.3f), s, s, Bitmap.Config.ARGB_8888), x, y, null)
                c.drawText(n, x + 2, y + s + 14, text)
            }
            File("build/render-check").apply { mkdirs() }.resolve("backgrounds-new$page.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
