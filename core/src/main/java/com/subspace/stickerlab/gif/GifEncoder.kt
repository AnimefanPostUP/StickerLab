package com.subspace.stickerlab.gif

import java.io.OutputStream

/**
 * Animated GIF89a writer: every frame full size with its own (local) palette, "restore to
 * background" disposal (transparent frames don't pile up), looping forever.
 */
class GifEncoder(private val out: OutputStream, private val width: Int, private val height: Int) {
    private var started = false

    private fun header() {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        short(width); short(height)
        out.write(0x00) // no global color table
        out.write(0) // background color index
        out.write(0) // pixel aspect ratio
        // NETSCAPE2.0: loop forever
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))
        started = true
    }

    /** Adds a frame shown for [delayCs] hundredths of a second. */
    fun addFrame(frame: IndexedFrame, delayCs: Int) {
        if (!started) header()
        val trans = frame.transparent >= 0
        // graphic control extension
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04))
        out.write((2 shl 2) or (if (trans) 1 else 0)) // disposal 2 = restore to background
        short(delayCs)
        out.write(if (trans) frame.transparent else 0)
        out.write(0)
        // image descriptor + local color table
        var bits = 1
        while ((1 shl bits) < frame.palette.size) bits++
        out.write(0x2C)
        short(0); short(0); short(width); short(height)
        out.write(0x80 or (bits - 1))
        val table = ByteArray((1 shl bits) * 3)
        for ((i, c) in frame.palette.withIndex()) {
            table[i * 3] = (c shr 16).toByte(); table[i * 3 + 1] = (c shr 8).toByte(); table[i * 3 + 2] = c.toByte()
        }
        out.write(table)
        val minCode = bits.coerceAtLeast(2)
        out.write(minCode)
        Lzw(out).encode(frame.indices, minCode)
        out.write(0) // block terminator
    }

    /** Adds a frame already encoded as [addFrame] would write it (the native core's GIF frames). */
    fun addEncoded(frame: ByteArray) {
        if (!started) header()
        out.write(frame)
    }

    fun finish() {
        if (!started) header()
        out.write(0x3B)
        out.flush()
    }

    private fun short(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }

    companion object {
        /** An encoded [frame] ([addEncoded]) shown for [delayCs] instead: a copy, the same bytes may stand for more frames. */
        fun withDelay(frame: ByteArray, delayCs: Int): ByteArray {
            if (frame.size < 8 || frame[0] != 0x21.toByte() || frame[1] != 0xF9.toByte()) return frame
            return frame.copyOf().also { it[4] = delayCs.toByte(); it[5] = (delayCs shr 8).toByte() }
        }
    }
}

/** GIF-flavored LZW (variable code size up to 12 bits, clear on a full table), in 255-byte sub-blocks. */
private class Lzw(private val out: OutputStream) {
    private val block = ByteArray(255)
    private var blockLen = 0
    private var acc = 0
    private var accBits = 0

    private fun emit(code: Int, size: Int) {
        acc = acc or (code shl accBits)
        accBits += size
        while (accBits >= 8) {
            byte(acc and 0xFF)
            acc = acc ushr 8
            accBits -= 8
        }
    }

    private fun byte(b: Int) {
        block[blockLen++] = b.toByte()
        if (blockLen == 255) flushBlock()
    }

    private fun flushBlock() {
        if (blockLen == 0) return
        out.write(blockLen)
        out.write(block, 0, blockLen)
        blockLen = 0
    }

    fun encode(data: ByteArray, minCode: Int) {
        val clear = 1 shl minCode
        val eoi = clear + 1
        // open-addressing table: key = prefix << 8 | byte -> code; [stamp] marks live entries
        val cap = 1 shl 13
        val keys = IntArray(cap)
        val codes = IntArray(cap)
        val stamp = IntArray(cap)
        var gen = 1
        var codeSize = minCode + 1
        var next = eoi + 1

        emit(clear, codeSize)
        if (data.isEmpty()) {
            emit(eoi, codeSize)
        } else {
            var prefix = data[0].toInt() and 0xFF
            for (i in 1 until data.size) {
                val k = data[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                var h = (key * -0x61c88647) ushr 19 // Fibonacci hash into 13 bits
                var found = -1
                while (stamp[h] == gen) {
                    if (keys[h] == key) { found = codes[h]; break }
                    h = (h + 1) and (cap - 1)
                }
                if (found >= 0) { prefix = found; continue }
                emit(prefix, codeSize)
                // the decoder widens its codes one entry after us: widen when the next free code needs it
                if (next >= (1 shl codeSize) && codeSize < 12) codeSize++
                if (next < 4096) {
                    stamp[h] = gen; keys[h] = key; codes[h] = next++
                } else {
                    emit(clear, codeSize)
                    gen++
                    codeSize = minCode + 1
                    next = eoi + 1
                }
                prefix = k
            }
            emit(prefix, codeSize)
            if (next >= (1 shl codeSize) && codeSize < 12) codeSize++
            emit(eoi, codeSize)
        }
        if (accBits > 0) { byte(acc and 0xFF); acc = 0; accBits = 0 }
        flushBlock()
    }
}
