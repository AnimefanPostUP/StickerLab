package com.subspace.stickerlab.gif

/**
 * A frame reduced to a palette: [indices] into [palette] (RGB, no alpha), [transparent] = the
 * index of the transparent color or -1.
 */
class IndexedFrame(val indices: ByteArray, val palette: IntArray, val transparent: Int)

/**
 * Color reduction for GIF frames. Pixels are composited over the matte first (GIF has only
 * on/off transparency). Few colors: exact palette; otherwise median cut on a 15-bit histogram,
 * with optional Floyd–Steinberg dithering.
 */
object Quantizer {
    private const val BINS = 32 * 32 * 32

    /**
     * [argb]: non-premultiplied pixels. [transparent]: alpha below 50 % becomes the transparent
     * index; the rest is blended over [matte] (the color the GIF will usually be seen on).
     */
    fun quantize(argb: IntArray, width: Int, maxColors: Int, transparent: Boolean, matte: Int, dither: Boolean, inPlace: Boolean = false): IndexedFrame {
        val n = argb.size
        val mr = (matte shr 16) and 0xFF; val mg = (matte shr 8) and 0xFF; val mb = matte and 0xFF
        // flatten: RGB over the matte, or -1 = transparent ([inPlace]: into [argb] itself)
        val rgb = if (inPlace) argb else IntArray(n)
        var anyTransparent = false
        for (i in 0 until n) {
            val c = argb[i]
            val a = c ushr 24
            if (transparent && a < 128) { rgb[i] = -1; anyTransparent = true; continue }
            if (a == 255) { rgb[i] = c and 0xFFFFFF; continue }
            val r = (((c shr 16) and 0xFF) * a + mr * (255 - a)) / 255
            val g = (((c shr 8) and 0xFF) * a + mg * (255 - a)) / 255
            val b = ((c and 0xFF) * a + mb * (255 - a)) / 255
            rgb[i] = (r shl 16) or (g shl 8) or b
        }
        val colors = (maxColors - if (anyTransparent) 1 else 0).coerceIn(2, 256)
        exact(rgb, colors, anyTransparent)?.let { return it }

        // 15-bit histogram with the sum of the real colors per bin (palette = their averages)
        val count = IntArray(BINS)
        val sr = LongArray(BINS); val sg = LongArray(BINS); val sb = LongArray(BINS)
        for (c in rgb) {
            if (c < 0) continue
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            val bin = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            count[bin]++; sr[bin] += r.toLong(); sg[bin] += g.toLong(); sb[bin] += b.toLong()
        }
        val palette = medianCut(count, sr, sg, sb, colors)
        val offset = if (anyTransparent) 1 else 0
        // nearest palette entry per bin, filled in on first use
        val lut = IntArray(BINS) { -1 }
        fun nearest(r: Int, g: Int, b: Int): Int {
            val bin = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            val hit = lut[bin]
            if (hit >= 0) return hit
            // compare with the bin's center
            val cr = ((r shr 3) shl 3) + 4; val cg = ((g shr 3) shl 3) + 4; val cb = ((b shr 3) shl 3) + 4
            var best = 0; var bestD = Int.MAX_VALUE
            for (k in palette.indices) {
                val p = palette[k]
                val dr = ((p shr 16) and 0xFF) - cr; val dg = ((p shr 8) and 0xFF) - cg; val db = (p and 0xFF) - cb
                val d = 2 * dr * dr + 4 * dg * dg + 3 * db * db
                if (d < bestD) { bestD = d; best = k }
            }
            lut[bin] = best
            return best
        }
        val out = ByteArray(n)
        if (!dither) {
            for (i in 0 until n) {
                val c = rgb[i]
                out[i] = if (c < 0) 0 else (nearest((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF) + offset).toByte()
            }
        } else {
            ditherInto(rgb, width, palette, offset, out, ::nearest)
        }
        val full = if (anyTransparent) intArrayOf(0) + palette else palette
        return IndexedFrame(out, full, if (anyTransparent) 0 else -1)
    }

    private fun ditherInto(
        rgb: IntArray, w: Int, palette: IntArray, offset: Int, out: ByteArray,
        nearest: (Int, Int, Int) -> Int,
    ) {
        val n = rgb.size
        val h = n / w
        // error rows (current, next), per channel
        var er = IntArray((w + 2) * 3); var nr = IntArray((w + 2) * 3)
        for (y in 0 until h) {
            java.util.Arrays.fill(nr, 0)
            for (x in 0 until w) {
                val i = y * w + x
                val c = rgb[i]
                if (c < 0) { out[i] = 0; continue }
                val e = (x + 1) * 3
                val r = (((c shr 16) and 0xFF) + er[e] / 16).coerceIn(0, 255)
                val g = (((c shr 8) and 0xFF) + er[e + 1] / 16).coerceIn(0, 255)
                val b = ((c and 0xFF) + er[e + 2] / 16).coerceIn(0, 255)
                val k = nearest(r, g, b)
                out[i] = (k + offset).toByte()
                val p = palette[k]
                val dr = r - ((p shr 16) and 0xFF); val dg = g - ((p shr 8) and 0xFF); val db = b - (p and 0xFF)
                // 7 right, 3 down-left, 5 down, 1 down-right (/16)
                er[e + 3] += dr * 7; er[e + 4] += dg * 7; er[e + 5] += db * 7
                nr[e - 3] += dr * 3; nr[e - 2] += dg * 3; nr[e - 1] += db * 3
                nr[e] += dr * 5; nr[e + 1] += dg * 5; nr[e + 2] += db * 5
                nr[e + 3] += dr; nr[e + 4] += dg; nr[e + 5] += db
            }
            val t = er; er = nr; nr = t
        }
    }

    /** At most [max] distinct colors: palette of exactly those (no loss). */
    private fun exact(rgb: IntArray, max: Int, anyTransparent: Boolean): IndexedFrame? {
        val map = HashMap<Int, Int>()
        for (c in rgb) {
            if (c < 0 || map.containsKey(c)) continue
            if (map.size >= max) return null
            map[c] = map.size
        }
        val offset = if (anyTransparent) 1 else 0
        val palette = IntArray(map.size + offset)
        for ((c, k) in map) palette[k + offset] = c
        if (palette.isEmpty()) return IndexedFrame(ByteArray(rgb.size), intArrayOf(0, 0), if (anyTransparent) 0 else -1)
        val out = ByteArray(rgb.size) { i -> val c = rgb[i]; if (c < 0) 0 else (map[c]!! + offset).toByte() }
        return IndexedFrame(out, palette, if (anyTransparent) 0 else -1)
    }

    /** Box over the histogram bins: [lo]..[hi] per channel (5-bit). */
    private class Box(val lo: IntArray, val hi: IntArray, var weight: Long)

    private fun medianCut(count: IntArray, sr: LongArray, sg: LongArray, sb: LongArray, colors: Int): IntArray {
        val boxes = ArrayList<Box>()
        val first = shrink(Box(intArrayOf(0, 0, 0), intArrayOf(31, 31, 31), 0), count)
        if (first.weight == 0L) return intArrayOf(0)
        boxes += first
        while (boxes.size < colors) {
            // split the box with the most pixels × size (widest, most used colors first)
            var bestIdx = -1; var bestScore = 0L
            for ((i, b) in boxes.withIndex()) {
                val span = maxOf(b.hi[0] - b.lo[0], b.hi[1] - b.lo[1], b.hi[2] - b.lo[2])
                if (span == 0) continue
                val score = b.weight * (span + 1)
                if (score > bestScore) { bestScore = score; bestIdx = i }
            }
            if (bestIdx < 0) break
            val b = boxes[bestIdx]
            val (a, c) = split(b, count) ?: break
            boxes[bestIdx] = a
            boxes += c
        }
        return IntArray(boxes.size) { i ->
            val b = boxes[i]
            var n = 0L; var r = 0L; var g = 0L; var bl = 0L
            forBins(b) { bin -> n += count[bin]; r += sr[bin]; g += sg[bin]; bl += sb[bin] }
            if (n == 0L) 0 else (((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (bl / n).toInt())
        }
    }

    private inline fun forBins(b: Box, f: (Int) -> Unit) {
        for (r in b.lo[0]..b.hi[0]) for (g in b.lo[1]..b.hi[1]) for (bl in b.lo[2]..b.hi[2]) f((r shl 10) or (g shl 5) or bl)
    }

    /** Tightens the box to the bins in use and counts its pixels. */
    private fun shrink(b: Box, count: IntArray): Box {
        val lo = intArrayOf(31, 31, 31); val hi = intArrayOf(0, 0, 0)
        var w = 0L
        forBins(b) { bin ->
            val c = count[bin]
            if (c > 0) {
                w += c
                val r = bin shr 10; val g = (bin shr 5) and 31; val bl = bin and 31
                if (r < lo[0]) lo[0] = r; if (r > hi[0]) hi[0] = r
                if (g < lo[1]) lo[1] = g; if (g > hi[1]) hi[1] = g
                if (bl < lo[2]) lo[2] = bl; if (bl > hi[2]) hi[2] = bl
            }
        }
        return if (w == 0L) Box(b.lo, b.lo.copyOf(), 0) else Box(lo, hi, w)
    }

    /** Splits along the widest channel at the median pixel. */
    private fun split(b: Box, count: IntArray): Pair<Box, Box>? {
        val spans = IntArray(3) { b.hi[it] - b.lo[it] }
        // green counts most for the eye, red next
        val ch = (0..2).maxBy { spans[it] * (if (it == 1) 4 else if (it == 0) 3 else 2) }
        if (spans[ch] == 0) return null
        val hist = LongArray(32)
        forBins(b) { bin ->
            val v = when (ch) { 0 -> bin shr 10; 1 -> (bin shr 5) and 31; else -> bin and 31 }
            hist[v] += count[bin].toLong()
        }
        var acc = 0L
        var cut = b.lo[ch]
        val half = b.weight / 2
        for (v in b.lo[ch] until b.hi[ch]) {
            acc += hist[v]
            cut = v
            if (acc >= half) break
        }
        val hiA = b.hi.copyOf().also { it[ch] = cut }
        val loB = b.lo.copyOf().also { it[ch] = cut + 1 }
        val a = shrink(Box(b.lo.copyOf(), hiA, 0), count)
        val c = shrink(Box(loB, b.hi.copyOf(), 0), count)
        if (a.weight == 0L || c.weight == 0L) return null
        return a to c
    }
}
