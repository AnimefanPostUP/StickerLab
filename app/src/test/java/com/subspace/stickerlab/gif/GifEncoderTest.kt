package com.subspace.stickerlab.gif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

class GifEncoderTest {
    /**
     * Decodes with the JDK's own GIF reader (javax.imageio: hidden by android.jar at compile
     * time, present at test runtime, so called reflectively). Returns frames as RGB arrays.
     */
    private fun decode(bytes: ByteArray): List<(Int, Int) -> Int> {
        val io = Class.forName("javax.imageio.ImageIO")
        val readerCls = Class.forName("javax.imageio.ImageReader")
        val imgCls = Class.forName("java.awt.image.BufferedImage")
        val r = (io.getMethod("getImageReadersByFormatName", String::class.java).invoke(null, "gif") as Iterator<*>).next()
        val iis = io.getMethod("createImageInputStream", Any::class.java).invoke(null, ByteArrayInputStream(bytes))
        readerCls.getMethod("setInput", Any::class.java).invoke(r, iis)
        val n = readerCls.getMethod("getNumImages", Boolean::class.javaPrimitiveType).invoke(r, true) as Int
        val getRgb = imgCls.getMethod("getRGB", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        return List(n) { i ->
            val img = readerCls.getMethod("read", Int::class.javaPrimitiveType).invoke(r, i)
            val f: (Int, Int) -> Int = { x, y -> getRgb.invoke(img, x, y) as Int }
            f
        }
    }

    /** Encodes indexed frames and checks every pixel decodes to the same palette color. */
    @Test
    fun lzwRoundTrip() {
        val rnd = Random(1)
        for (colors in listOf(2, 3, 4, 16, 200, 256)) {
            val w = 97; val h = 61
            val palette = IntArray(colors) { rnd.nextInt(0x1000000) }
            val frames = List(3) { f ->
                // mix of noise (fills the table fast -> clear codes) and runs (long prefixes)
                ByteArray(w * h) { i -> (if (f == 1 || (i / 7) % 3 == 0) rnd.nextInt(colors) else (i / 50) % colors).toByte() }
            }
            val bos = ByteArrayOutputStream()
            val enc = GifEncoder(bos, w, h)
            frames.forEach { enc.addFrame(IndexedFrame(it, palette, -1), 5) }
            enc.finish()
            val decoded = decode(bos.toByteArray())
            assertEquals(3, decoded.size)
            for ((f, data) in frames.withIndex()) {
                val img = decoded[f]
                for (y in 0 until h) for (x in 0 until w) {
                    val want = palette[data[y * w + x].toInt() and 0xFF]
                    assertEquals("colors=$colors frame=$f at $x,$y", want, img(x, y) and 0xFFFFFF)
                }
            }
        }
    }

    @Test
    fun quantizeKeepsFewColorsExactAndTransparency() {
        val w = 40; val h = 40
        val px = IntArray(w * h) { i ->
            when {
                i % w < 10 -> 0x00000000 // transparent
                i % w < 25 -> 0xFFFF0000.toInt()
                else -> 0xFF00FF00.toInt()
            }
        }
        val q = Quantizer.quantize(px, w, 256, transparent = true, matte = 0xFFFFFF, dither = false)
        assertTrue(q.transparent >= 0)
        assertEquals(q.transparent, q.indices[0].toInt())
        assertEquals(0xFF0000, q.palette[q.indices[15].toInt()])
        assertEquals(0x00FF00, q.palette[q.indices[30].toInt()])
    }

    @Test
    fun quantizeManyColorsStaysClose() {
        val w = 128; val h = 128
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            (0xFF shl 24) or ((x * 2) shl 16) or ((y * 2) shl 8) or ((x + y) and 0xFF)
        }
        for (dither in listOf(false, true)) {
            val q = Quantizer.quantize(px, w, 64, transparent = false, matte = 0, dither = dither)
            assertTrue(q.palette.size <= 64)
            var err = 0L
            for (i in px.indices) {
                val a = px[i]; val b = q.palette[q.indices[i].toInt() and 0xFF]
                err += Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
                    Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) + Math.abs((a and 0xFF) - (b and 0xFF))
            }
            val mean = err / px.size.toDouble() / 3
            assertTrue("mean error $mean (dither=$dither)", mean < if (dither) 14 else 10)
        }
        // and the GIF decodes
        val q = Quantizer.quantize(px, w, 256, transparent = false, matte = 0, dither = true)
        val bos = ByteArrayOutputStream()
        GifEncoder(bos, w, h).apply { addFrame(q, 4); finish() }
        assertEquals(1, decode(bos.toByteArray()).size)
    }
}
