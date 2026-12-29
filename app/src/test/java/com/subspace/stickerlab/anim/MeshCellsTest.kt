package com.subspace.stickerlab.anim

import android.graphics.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.sin

/** Bones: only the triangles with something in them, straight from the picture, are the same picture ([MeshCells]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MeshCellsTest {
    private val s = 240
    private val g = 40

    /** A figure with thin limbs and much clear room around and between them. */
    private fun figure(px: Int) = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val k = px / 100f; val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(200, 60, 40); c.drawCircle(50 * k, 25 * k, 14 * k, p)
        p.color = Color.rgb(40, 90, 200); p.strokeWidth = 5 * k
        c.drawLine(50 * k, 35 * k, 50 * k, 65 * k, p); c.drawLine(50 * k, 45 * k, 15 * k, 60 * k, p); c.drawLine(50 * k, 45 * k, 88 * k, 40 * k, p)
        p.strokeWidth = 1f; c.drawLine(50 * k, 65 * k, 25 * k, 95 * k, p); c.drawLine(50 * k, 65 * k, 78 * k, 96 * k, p)
    }

    private fun places() = FloatArray((g + 1) * (g + 1) * 2).also { var k = 0; for (y in 0..g) for (x in 0..g) { it[k++] = x * s / g.toFloat(); it[k++] = y * s / g.toFloat() } }
    private fun bent(t: FloatArray, by: Float) = FloatArray(t.size) { t[it] + by * sin(t[it xor 1] / 23f) }
    private fun bitmap(draw: (Canvas) -> Unit) = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    private class Pic(b: Bitmap, private val p: PlainPicture, override val area: Rect?) : Layer by BitmapLayer(b) { override val plain get() = p }

    private fun mesh(c: Canvas, layer: Bitmap, v: FloatArray, t: FloatArray, idx: ShortArray) = c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, t, 0, null, 0, idx, 0, idx.size,
        Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(layer, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })

    /** The largest and the average step between two pictures. */
    private fun apart(a: Bitmap, b: Bitmap): Pair<Int, Float> {
        var most = 0; var sum = 0L
        for (y in 0 until s) for (x in 0 until s) { val p = a.getPixel(x, y); val q = b.getPixel(x, y); val d = abs((p ushr 24) - (q ushr 24)); most = maxOf(most, d); sum += d }
        return most to sum / (s * s).toFloat()
    }

    @Test fun leftOutTrianglesShowNothing() {
        val t = places(); val all = MeshMap.grid(g)
        // smaller and larger than it is drawn, turned
        for (px in listOf(60, 200, 700)) for (deg in listOf(0f, 33f)) {
            val fig = figure(px)
            val at = Matrix().apply { setScale(180f / px, 180f / px); postTranslate(30f, 30f); postRotate(deg, s / 2f, s / 2f) }
            val layer = bitmap { it.drawBitmap(fig, at, Paint(Paint.FILTER_BITMAP_FLAG)) }
            val l = Pic(layer, PlainPicture(fig, at), Rect(0, 0, s, s))
            val idx = MeshCells.shown(t, all, l)
            assertTrue("$px px at $deg: ${idx.size / 3} of ${all.size / 3}", idx.size < all.size * 0.6f && idx.isNotEmpty())
            for (by in listOf(8f, 45f)) {
                val v = bent(t, by)
                val old = bitmap { mesh(it, layer, v, t, all) }
                assertEquals("$px px at $deg bent by $by", 0, apart(old, bitmap { mesh(it, layer, v, t, idx) }).first)
                // straight from the picture: sampled once less, so its edges are a little sharper
                val (_, mean) = apart(old, bitmap { MeshCells.draw(it, l.plain!!, v, t, idx) })
                println("$px px at $deg bent by $by: ${idx.size / 3} of ${all.size / 3} triangles, straight from the picture $mean of 255 apart")
                assertTrue("$px px at $deg bent by $by: $mean", mean < 2f)
                // where the effects after it look
                val r = MeshCells.bounds(v, idx)
                for (y in 0 until s) for (x in 0 until s) if (!r.contains(x, y)) assertEquals(0, old.getPixel(x, y))
            }
        }
    }

    @Test fun aPictureDrawnOnIsLookedAtAgain() {
        val b = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        assertFalse(Spots.of(b, Matrix())!!.any(20f, 20f, 40f, 40f))
        Canvas(b).drawPoint(30f, 30f, Paint())
        assertTrue(Spots.of(b, Matrix())!!.any(20f, 20f, 40f, 40f))
        assertFalse(Spots.of(b, Matrix())!!.any(60f, 60f, 80f, 80f))
    }
}
