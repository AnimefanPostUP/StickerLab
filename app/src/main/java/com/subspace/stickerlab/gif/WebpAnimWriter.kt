package com.subspace.stickerlab.gif

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile

/**
 * Animated WebP writer. Android only encodes still WebP ([Bitmap.compress]), so every frame is
 * compressed on its own ([encodeFrame], thread safe: run it on the frame workers) and its image
 * chunks (ALPH + VP8, or VP8L) are wrapped in ANMF frame chunks here: full-size frames that
 * replace the previous one (no blending, no disposal), 8-bit alpha, looping forever.
 */
class WebpAnimWriter(private val file: File, private val width: Int, private val height: Int) {
    private val out = file.outputStream().buffered(1 shl 16)
    private var written = 0L

    init {
        require(width in 1..(1 shl 24) && height in 1..(1 shl 24))
        file.parentFile?.mkdirs()
        // RIFF size patched in finish()
        ascii("RIFF"); u32(0); ascii("WEBP")
        // VP8X: alpha (0x10) + animation (0x02), canvas size - 1
        ascii("VP8X"); u32(10)
        byte(0x10 or 0x02); u24(0)
        u24(width - 1); u24(height - 1)
        // ANIM: background color (BGRA, transparent) and loop count (0 = forever)
        ascii("ANIM"); u32(6)
        u32(0); u16(0)
    }

    /** Adds one frame: [frame] is what [encodeFrame] made, shown for [delayMs]. */
    fun addFrame(frame: EncodedFrame, delayMs: Int) {
        val payload = 16 + frame.chunks.size
        ascii("ANMF"); u32(payload)
        u24(0); u24(0) // offset / 2
        u24(width - 1); u24(height - 1)
        u24(delayMs.coerceIn(0, 0xFFFFFF))
        byte(0x02) // do not blend, do not dispose: each frame is full size
        out.write(frame.chunks); written += frame.chunks.size
        if (payload and 1 == 1) byte(0)
    }

    fun finish() {
        out.close()
        RandomAccessFile(file, "rw").use { f ->
            f.seek(4)
            val n = (written - 8).toInt()
            f.write(byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte()))
        }
    }

    /** Closes the file without finishing it (failed / cancelled). */
    fun abort() = runCatching { out.close() }

    private fun ascii(s: String) { out.write(s.toByteArray(Charsets.US_ASCII)); written += s.length }
    private fun byte(b: Int) { out.write(b); written++ }
    private fun u16(v: Int) { byte(v and 0xFF); byte((v shr 8) and 0xFF) }
    private fun u24(v: Int) { byte(v and 0xFF); byte((v shr 8) and 0xFF); byte((v shr 16) and 0xFF) }
    private fun u32(v: Int) { u16(v and 0xFFFF); u16((v ushr 16) and 0xFFFF) }

    /** A frame's image chunks (ALPH + VP8 or VP8L), ready to go in an ANMF chunk. */
    class EncodedFrame(val chunks: ByteArray)

    companion object {
        /** Quality at which frames are written lossless. */
        const val LOSSLESS = 100

        /**
         * Compresses [frame] as a still WebP ([quality] 0..99 lossy, [LOSSLESS] lossless) and keeps
         * its image chunks. [buf] is reused between calls (one per worker).
         */
        fun encodeFrame(frame: Bitmap, quality: Int, buf: ByteArrayOutputStream = ByteArrayOutputStream()): EncodedFrame {
            buf.reset()
            val ok = if (quality >= LOSSLESS) frame.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 75, buf)
            else frame.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality.coerceIn(0, 99), buf)
            check(ok) { "WebP encoding failed" }
            return EncodedFrame(imageChunks(buf.toByteArray()))
        }

        /** The ALPH / VP8 / VP8L chunks of a still WebP file (header, VP8X and metadata dropped). */
        internal fun imageChunks(webp: ByteArray): ByteArray {
            require(webp.size >= 12 && String(webp, 0, 4, Charsets.US_ASCII) == "RIFF" && String(webp, 8, 4, Charsets.US_ASCII) == "WEBP") { "Not a WebP" }
            val keep = ByteArrayOutputStream(webp.size)
            var p = 12
            var image = false
            while (p + 8 <= webp.size) {
                val tag = String(webp, p, 4, Charsets.US_ASCII)
                val len = (webp[p + 4].toInt() and 0xFF) or ((webp[p + 5].toInt() and 0xFF) shl 8) or
                    ((webp[p + 6].toInt() and 0xFF) shl 16) or ((webp[p + 7].toInt() and 0xFF) shl 24)
                val total = 8 + len + (len and 1)
                require(len >= 0 && p + 8 + len <= webp.size) { "Broken WebP chunk $tag" }
                if (tag == "ALPH" || tag == "VP8 " || tag == "VP8L") {
                    keep.write(webp, p, minOf(total, webp.size - p))
                    if (total > webp.size - p) keep.write(0) // missing pad byte
                    if (tag != "ALPH") image = true
                }
                p += total
            }
            require(image) { "WebP without image data" }
            return keep.toByteArray()
        }
    }
}
