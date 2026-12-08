package com.subspace.stickerlab.gif

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class WebpAnimWriterTest {
    private fun chunk(tag: String, data: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(tag.toByteArray()); val n = data.size
        write(byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte()))
        write(data); if (n and 1 == 1) write(0)
    }.toByteArray()

    private fun still(vararg chunks: ByteArray): ByteArray {
        val body = chunks.fold(byteArrayOf()) { a, b -> a + b }
        val n = body.size + 4
        return "RIFF".toByteArray() + byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte()) + "WEBP".toByteArray() + body
    }

    private fun u32(b: ByteArray, p: Int) = (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8) or
        ((b[p + 2].toInt() and 0xFF) shl 16) or ((b[p + 3].toInt() and 0xFF) shl 24)

    @Test fun keepsOnlyImageChunks() {
        val alph = chunk("ALPH", byteArrayOf(1, 2, 3))
        val vp8 = chunk("VP8 ", byteArrayOf(4, 5, 6, 7))
        val src = still(chunk("VP8X", ByteArray(10)), alph, chunk("EXIF", byteArrayOf(9)), vp8)
        assertArrayEquals(alph + vp8, WebpAnimWriter.imageChunks(src))
    }

    @Test fun writesAnimatedContainer() {
        val f = File.createTempFile("anim", ".webp")
        try {
            val img = chunk("VP8L", ByteArray(5))
            val w = WebpAnimWriter(f, 300, 200)
            repeat(2) { w.addFrame(WebpAnimWriter.EncodedFrame(img), 50) }
            w.finish()
            val b = f.readBytes()
            assertEquals("RIFF", String(b, 0, 4)); assertEquals(b.size - 8, u32(b, 4))
            assertEquals("VP8X", String(b, 12, 4)); assertEquals(0x12, b[20].toInt())
            assertEquals(299, u32(b, 24) and 0xFFFFFF); assertEquals(199, u32(b, 27) and 0xFFFFFF)
            assertEquals("ANIM", String(b, 30, 4))
            assertEquals("ANMF", String(b, 44, 4)); assertEquals(16 + img.size, u32(b, 48))
            assertEquals(50, u32(b, 64) and 0xFFFFFF)
            assertEquals(b.size, 44 + 2 * (8 + 16 + img.size))
        } finally { f.delete() }
    }
}
