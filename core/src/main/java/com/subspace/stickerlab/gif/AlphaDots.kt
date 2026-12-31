package com.subspace.stickerlab.gif

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

/** How the see-through parts of a GIF are broken up into solid and empty pixels. */
enum class DotPattern(val label: String) { FINE("Fine grid"), DOTS("Round dots"), GRAIN("Grain") }

/**
 * Half transparency for GIFs, which only know solid and empty pixels: a pixel stays when its alpha
 * reaches the threshold of its place in a small repeated tile, so that a part of 40 % keeps about 40 %
 * of its pixels. The tile stands still over the frames (nothing flickers).
 */
object AlphaDots {
    const val MAX_SIZE = 4
    /** Fainter than this vanishes and stronger than 255 − this is solid, or single specks are left over. */
    private const val MARGIN = 8

    /** The thresholds (row by row, a square) of [pattern] with dots of [size] pixels. */
    fun tile(pattern: DotPattern, size: Int): IntArray {
        val base = when (pattern) { DotPattern.FINE -> fine; DotPattern.DOTS -> dots; DotPattern.GRAIN -> grain }
        val n = side(base)
        val s = size.coerceIn(1, MAX_SIZE)
        val w = n * s
        return IntArray(w * w) { i -> base[i / w / s * n + i % w / s] }
    }

    fun side(tile: IntArray): Int = Math.round(Math.sqrt(tile.size.toDouble())).toInt()

    /**
     * Makes every pixel of [px] (unpremultiplied ARGB, rows of [w]) solid in its own color or empty, in
     * place. The one-pixel soft rim of a hard edge (solid on one side, empty on the other) is cut at
     * 50 % instead, so it doesn't fray. The native core does the same (gif.rs, alpha_dots).
     */
    fun apply(px: IntArray, w: Int, tile: IntArray) {
        val n = side(tile)
        val h = px.size / w
        val alpha = ByteArray(px.size) { (px[it] ushr 24).toByte() }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val a = px[i] ushr 24
            if (a == 255) continue
            if (a == 0) { px[i] = 0; continue }
            var lo = 255; var hi = 0
            for (v in maxOf(y - 1, 0)..minOf(y + 1, h - 1)) for (u in maxOf(x - 1, 0)..minOf(x + 1, w - 1)) {
                val b = alpha[v * w + u].toInt() and 0xFF
                if (b < lo) lo = b
                if (b > hi) hi = b
            }
            val rim = lo < MARGIN && hi > 255 - MARGIN
            val t = if (rim) 128 else tile[y % n * n + x % n]
            px[i] = if (a >= t) (0xFF shl 24) or (px[i] and 0xFFFFFF) else 0
        }
    }

    /** Thresholds from the order in which the places fill up. */
    private fun thresholds(rank: IntArray): IntArray =
        IntArray(rank.size) { MARGIN + ((rank[it] + 0.5) / rank.size * (255 - 2 * MARGIN)).toInt() }

    private fun ranked(n: Int, value: (Int, Int) -> Double): IntArray {
        val rank = IntArray(n * n)
        (0 until n * n).sortedByDescending { value(it % n, it / n) }.forEachIndexed { r, i -> rank[i] = r }
        return rank
    }

    /** Ordered 8 × 8: the finest and most even one. */
    private val fine: IntArray by lazy {
        thresholds(IntArray(64) { i ->
            val x = i % 8; val y = i / 8
            var v = 0
            for (b in 0 until 3) v = (v shl 2) or ((((x xor y) shr b) and 1) shl 1) or ((y shr b) and 1)
            v
        })
    }

    /** Dots that grow in a slanted grid, as in print. */
    private val dots: IntArray by lazy {
        thresholds(ranked(6) { x, y -> cos(2 * PI * x / 6) * cos(2 * PI * y / 6) + (cos(2 * PI * x / 6) + cos(2 * PI * y / 6)) * 1e-3 })
    }

    /** Uneven like film grain, but without clumps: each next pixel goes where the others are furthest. */
    private val grain: IntArray by lazy {
        val n = 32
        val near = DoubleArray(n * n) { i ->
            val x = minOf(i % n, n - i % n); val y = minOf(i / n, n - i / n)
            exp(-(x * x + y * y) / (2 * 1.5 * 1.5))
        }
        val r = java.util.Random(7)
        val energy = DoubleArray(n * n) { r.nextDouble() * 1e-3 }
        val rank = IntArray(n * n)
        for (k in 0 until n * n) {
            var at = 0
            for (i in 1 until n * n) if (energy[i] < energy[at]) at = i
            rank[at] = k
            for (i in 0 until n * n) energy[i] += near[(i / n - at / n + n) % n * n + (i % n - at % n + n) % n]
            energy[at] = Double.MAX_VALUE
        }
        thresholds(rank)
    }
}
