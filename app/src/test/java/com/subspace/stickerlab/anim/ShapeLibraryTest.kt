package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The geometric and the smooth shapes and lines of the particle library: none looks like another one, lines go on without a seam. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ShapeLibraryTest {
    private fun alphas(b: Bitmap): IntArray { val a = IntArray(b.width * b.height); b.getPixels(a, 0, b.width, 0, 0, b.width, b.height); for (i in a.indices) a[i] = a[i] ushr 24; return a }
    /** How much of the two differs: 0 = the same. */
    private fun off(a: IntArray, b: IntArray): Float { var d = 0L; var s = 0L; for (i in a.indices) { d += abs(a[i] - b[i]); s += maxOf(a[i], b[i]) }; return d / s.coerceAtLeast(1L).toFloat() }
    private fun alike(from: Int, names: List<String>, pics: List<IntArray>, least: Float) = (from until pics.size).flatMap { i -> (0 until i).mapNotNull { j -> off(pics[i], pics[j]).takeIf { it < least }?.let { "${names[i]} ~ ${names[j]} %.3f".format(it) } } }

    @Test fun shapes() {
        val n = ParticleShapes.defs.size; val first = n - 700
        assertEquals("Golden rectangle upright", ParticleShapes.names[first]); assertEquals("Eyeball", ParticleShapes.names[first - 1])
        val pics = (0 until n).map { alphas(ParticleShapes.thumb(ParticleShapes.FIRST + it, 48)) }
        // (nothing is cut off by the box it says it has)
        val cut = (first until n).filter { i ->
            val d = ParticleShapes.defs[i]; val b = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.translate(80f, 80f)
            ParticleShapes.draw(c, ParticleShapes.FIRST + i, 50f, Paint(Paint.ANTI_ALIAS_FLAG)); val a = alphas(b); val x = (d.ex * 50f + 1.5f).toInt(); val y = (d.ey * 50f + 1.5f).toInt()
            a.indices.any { a[it] > 40 && (abs(it % 160 - 79.5f) > x || abs(it / 160 - 79.5f) > y) }
        }.map { ParticleShapes.names[it] }
        System.getenv("SHEET_DIR")?.let { dir -> sheet(File(dir, "newshapes.png"), 700, 15, 96, 104) { ParticleShapes.thumb(ParticleShapes.FIRST + first + it, 90) } }
        assertEquals("", (alike(first, ParticleShapes.names, pics, 0.035f) + cut.map { "$it is cut off" }).joinToString("\n"))
    }

    @Test fun lines() {
        val n = TrailTextures.defs.size; val first = n - 500
        assertEquals("Thin line", TrailTextures.names[first]); assertEquals("Bows", TrailTextures.names[first - 1])
        val pics = (0 until n).map { alphas(TrailTextures.bitmap(it)) }; val w = TrailTextures.W; val h = TrailTextures.H
        fun step(a: IntArray, x: Int): Int { var d = 0; for (y in 0 until h) d += abs(a[y * w + x] - a[y * w + (x + 1) % w]); return d }
        // from its end back to its start: no more of a jump than there is somewhere in it
        val seams = (first until n).filter { TrailTextures.defs[it].cat !in TrailTextures.WHOLE }.filter { i -> step(pics[i], w - 1) > (0 until w - 1).maxOf { step(pics[i], it) } * 1.15f + 250 }.map { TrailTextures.names[it] }
        System.getenv("SHEET_DIR")?.let { dir -> sheet(File(dir, "newlines.png"), 500, 6, 270, 44) { k -> Bitmap.createBitmap(256, 40, Bitmap.Config.ARGB_8888).also { b -> val c = Canvas(b); for (q in 0..1) c.drawBitmap(TrailTextures.bitmap(first + k), q * 128f, 4f, null) } } }
        assertEquals("", (alike(first, TrailTextures.names, pics, 0.065f) + seams.map { "$it has a seam" }).joinToString("\n"))
    }

    private fun sheet(f: File, n: Int, cols: Int, w: Int, h: Int, pic: (Int) -> Bitmap) {
        val b = Bitmap.createBitmap(cols * w, (n + cols - 1) / cols * h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(Color.rgb(40, 40, 52)); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 11f }
        for (i in 0 until n) { val x = i % cols * w + 3f; val y = i / cols * h + 3f; c.drawBitmap(pic(i), x, y, p); c.drawText("$i", x, y + 10f, p.apply { color = 0xFFFFB040.toInt() }); p.color = -1 }
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
