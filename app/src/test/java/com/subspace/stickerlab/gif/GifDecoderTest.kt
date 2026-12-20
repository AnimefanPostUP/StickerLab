package com.subspace.stickerlab.gif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Random

class GifDecoderTest {
    /** Frames written by our encoder (LZW with clear codes, many palettes, transparency) come back pixel for pixel. */
    @Test
    fun roundTripsTheEncoder() {
        val rnd = Random(3)
        for (colors in listOf(2, 5, 16, 200, 256)) {
            val w = 83; val h = 47
            val palette = IntArray(colors) { rnd.nextInt(0x1000000) }
            val frames = List(4) { f ->
                ByteArray(w * h) { i -> (if (f % 2 == 1 || (i / 5) % 3 == 0) rnd.nextInt(colors) else (i / 40) % colors).toByte() }
            }
            val bos = ByteArrayOutputStream()
            val enc = GifEncoder(bos, w, h)
            frames.forEachIndexed { k, it -> enc.addFrame(IndexedFrame(it, palette, -1), 4 + k) }
            enc.finish()
            val g = GifDecoder.decode(bos.toByteArray())
            assertEquals(w, g.width); assertEquals(h, g.height)
            assertEquals(4, g.frames.size)
            assertEquals(listOf(4, 5, 6, 7), g.delaysCs.toList())
            for ((f, data) in frames.withIndex()) for (i in 0 until w * h) {
                val want = palette[data[i].toInt() and 0xFF] or (0xFF shl 24)
                assertEquals("colors=$colors frame=$f px=$i", want, g.frames[f][i])
            }
        }
    }

    @Test
    fun transparentIndexStaysClear() {
        val w = 10; val h = 6
        val pal = intArrayOf(0xFF0000, 0x00FF00, 0x0000FF)
        val idx = ByteArray(w * h) { i -> if (i % 3 == 0) 2 else (i % 2).toByte() }
        val bos = ByteArrayOutputStream()
        GifEncoder(bos, w, h).apply { addFrame(IndexedFrame(idx, pal, 2), 5); addFrame(IndexedFrame(idx, pal, 2), 5); finish() }
        val g = GifDecoder.decode(bos.toByteArray())
        for (i in 0 until w * h) {
            if (i % 3 == 0) assertEquals(0, g.frames[1][i] ushr 24)
            else assertEquals(pal[i % 2] or (0xFF shl 24), g.frames[1][i])
        }
    }

    @Test
    fun interlacedRowsCoverEveryRowOnce() {
        for (h in 1..40) {
            val rows = (0 until h).map { GifDecoder.interlacedRow(it, h) }
            assertEquals("h=$h", (0 until h).toSet(), rows.toSet())
        }
    }

    @Test
    fun thinningKeepsTheLength() {
        val g = GifDecoder.Gif(1, 1, List(10) { IntArray(1) }, IntArray(10) { 5 })
        val t = GifDecoder.thin(g, 4)
        assertEquals(4, t.frames.size)
        assertEquals(g.seconds, t.seconds, 1e-4f)
        assertFalse(GifDecoder.isGif("PNG...".toByteArray()))
        assertTrue(GifDecoder.isGif("GIF89a".toByteArray()))
    }
}
