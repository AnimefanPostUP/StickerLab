package com.subspace.stickerlab.gif

/**
 * Animated GIF reader (GIF87a / GIF89a): every frame composited onto the logical screen as a GIF
 * viewer shows it (disposal, transparency, interlacing, local and global palettes), as straight
 * ARGB pixels. Plain Kotlin, no Android, so it is tested on the JVM. Used to import a GIF as a
 * spritesheet ([com.subspace.stickerlab.data.LabStore.addImage]).
 */
object GifDecoder {
    /** The decoded animation: [frames] (each [width] × [height] ARGB) and their [delaysCs] (1/100 s). */
    class Gif(val width: Int, val height: Int, val frames: List<IntArray>, val delaysCs: IntArray) {
        /** The animation's length in seconds (frames without a delay count as 10/100 s, as browsers show them). */
        val seconds: Float get() = delaysCs.sumOf { effDelay(it) } / 100f
    }

    /** A delay as players show it: 0 or 1 = 10/100 s. */
    fun effDelay(cs: Int) = if (cs <= 1) 10 else cs

    /** The file starts like a GIF. */
    fun isGif(head: ByteArray): Boolean =
        head.size >= 6 && head[0] == 'G'.code.toByte() && head[1] == 'I'.code.toByte() && head[2] == 'F'.code.toByte()

    /**
     * Decodes [data]. [maxFrames]: more frames are dropped evenly (their delays added to the ones
     * kept, so the length stays). Throws [IllegalArgumentException] on a file that is not a GIF.
     */
    fun decode(data: ByteArray, maxFrames: Int = Int.MAX_VALUE): Gif {
        val r = Reader(data)
        require(isGif(data)) { "Not a GIF" }
        r.pos = 6
        val w = r.u16(); val h = r.u16()
        require(w in 1..8192 && h in 1..8192) { "Bad GIF size" }
        val packed = r.u8(); r.u8() /* background index */; r.u8() /* aspect */
        val global = if (packed and 0x80 != 0) r.palette(2 shl (packed and 7)) else null

        val canvas = IntArray(w * h)
        val frames = ArrayList<IntArray>()
        val delays = ArrayList<Int>()
        var disposal = 0; var delay = 0; var trans = -1
        loop@ while (r.pos < data.size) {
            when (r.u8()) {
                0x21 -> {
                    val label = r.u8()
                    if (label == 0xF9) {
                        val size = r.u8()
                        val start = r.pos
                        val p = r.u8()
                        disposal = (p shr 2) and 7
                        delay = r.u16()
                        val ti = r.u8()
                        trans = if (p and 1 != 0) ti else -1
                        r.pos = start + size
                        r.skipBlocks()
                    } else r.skipBlocks()
                }
                0x2C -> {
                    val fx = r.u16(); val fy = r.u16(); val fw = r.u16(); val fh = r.u16()
                    val ip = r.u8()
                    val local = if (ip and 0x80 != 0) r.palette(2 shl (ip and 7)) else null
                    val interlaced = ip and 0x40 != 0
                    val pal = local ?: global ?: IntArray(256) { (0xFF shl 24) or (it * 0x010101) }
                    val minCode = r.u8()
                    val data0 = r.blocks()
                    val idx = lzw(data0, minCode, fw * fh)
                    // what "restore to previous" goes back to
                    val before = if (disposal == 3) canvas.copyOf() else null
                    for (j in 0 until fh) {
                        val row = if (interlaced) interlacedRow(j, fh) else j
                        val y = fy + row
                        if (y !in 0 until h) continue
                        for (i in 0 until fw) {
                            val x = fx + i
                            if (x !in 0 until w) continue
                            val ci = idx[j * fw + i].toInt() and 0xFF
                            if (ci == trans || ci >= pal.size) continue
                            canvas[y * w + x] = pal[ci]
                        }
                    }
                    frames += canvas.copyOf()
                    delays += delay
                    when (disposal) {
                        2 -> for (j in 0 until fh) {
                            val y = fy + j; if (y !in 0 until h) continue
                            for (i in 0 until fw) { val x = fx + i; if (x in 0 until w) canvas[y * w + x] = 0 }
                        }
                        3 -> before?.copyInto(canvas)
                    }
                    disposal = 0; delay = 0; trans = -1
                }
                0x3B -> break@loop
                else -> break@loop
            }
        }
        require(frames.isNotEmpty()) { "GIF without frames" }
        return thin(Gif(w, h, frames, delays.toIntArray()), maxFrames)
    }

    /** At most [max] frames, picked evenly; a dropped frame's delay goes to the frame kept before it. */
    fun thin(g: Gif, max: Int): Gif {
        val n = g.frames.size
        if (n <= max || max < 1) return g
        val keep = IntArray(max) { (it.toLong() * n / max).toInt() }
        val d = IntArray(max) { k ->
            val end = if (k + 1 < max) keep[k + 1] else n
            (keep[k] until end).sumOf { effDelay(g.delaysCs[it]) }
        }
        return Gif(g.width, g.height, keep.map { g.frames[it] }, d)
    }

    /** The image row of the [j]th row stored in an interlaced frame of [h] rows. */
    internal fun interlacedRow(j: Int, h: Int): Int {
        val p1 = (h + 7) / 8; val p2 = (h + 3) / 8; val p3 = (h + 1) / 4
        return when {
            j < p1 -> j * 8
            j < p1 + p2 -> (j - p1) * 8 + 4
            j < p1 + p2 + p3 -> (j - p1 - p2) * 4 + 2
            else -> (j - p1 - p2 - p3) * 2 + 1
        }
    }

    /** GIF's variable-width LZW: [n] color indices (short data is padded with 0). */
    internal fun lzw(data: ByteArray, minCode: Int, n: Int): ByteArray {
        val out = ByteArray(n)
        val mc = minCode.coerceIn(1, 11)
        val clear = 1 shl mc; val end = clear + 1
        val prefix = IntArray(4096); val suffix = ByteArray(4096); val stack = ByteArray(4097)
        for (i in 0 until clear) { prefix[i] = -1; suffix[i] = i.toByte() }
        var size = mc + 1; var mask = (1 shl size) - 1
        var next = end + 1
        var old = -1; var first = 0
        var bits = 0; var acc = 0; var bi = 0; var o = 0
        while (o < n) {
            while (bits < size) {
                if (bi >= data.size) return out
                acc = acc or ((data[bi++].toInt() and 0xFF) shl bits); bits += 8
            }
            val code = acc and mask
            acc = acc ushr size; bits -= size
            if (code == clear) { size = mc + 1; mask = (1 shl size) - 1; next = end + 1; old = -1; continue }
            if (code == end) break
            if (old == -1) {
                if (code >= clear) return out
                out[o++] = code.toByte(); old = code; first = code
                continue
            }
            var c = code; var sp = 0
            if (code >= next) { stack[sp++] = first.toByte(); c = old }
            while (c >= clear) {
                if (sp >= stack.size - 1) return out
                stack[sp++] = suffix[c]; c = prefix[c]
            }
            first = suffix[c].toInt() and 0xFF
            stack[sp++] = first.toByte()
            if (next < 4096) {
                prefix[next] = old; suffix[next] = first.toByte(); next++
                if (next > mask && size < 12) { size++; mask = (1 shl size) - 1 }
            }
            while (sp > 0 && o < n) out[o++] = stack[--sp]
            old = code
        }
        return out
    }

    private class Reader(val d: ByteArray) {
        var pos = 0
        fun u8(): Int = if (pos < d.size) d[pos++].toInt() and 0xFF else { pos++; 0 }
        fun u16(): Int { val a = u8(); return a or (u8() shl 8) }
        fun palette(n: Int): IntArray = IntArray(n) { (0xFF shl 24) or (u8() shl 16) or (u8() shl 8) or u8() }
        fun skipBlocks() { while (pos < d.size) { val s = u8(); if (s == 0) return; pos += s } }
        fun blocks(): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            while (pos < d.size) {
                val s = u8(); if (s == 0) break
                val e = minOf(d.size, pos + s)
                out.write(d, pos, e - pos); pos = e
            }
            return out.toByteArray()
        }
    }
}
