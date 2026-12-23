package com.subspace.stickerlab.bench

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/**
 * Of the frame pairs a check compared, the one that looks most different: how much that is to the
 * eye, and a sheet to look at. The share of differing pixels a check reports also counts pixels
 * that are all but transparent; here both frames are first laid over black and over white.
 */
class Worst(private val first: String = "without", private val second: String = "with") {
    private class Pair(val a: IntArray, val b: IntArray, val w: Int, val seen: IntArray, val score: Long)

    private var worst: Pair? = null

    /** Frames [a] and [b] ([w] px wide, not premultiplied, as getPixels gives them). */
    fun offer(a: IntArray, b: IntArray, w: Int) {
        val seen = IntArray(a.size) { seen(a[it], b[it]) }
        var score = 0L
        for (d in seen) if (d > NOISE) score += d
        if (score > (worst?.score ?: 0L)) worst = Pair(a.copyOf(), b.copyOf(), w, seen, score)
    }

    /** Share (%) of the pixels of the most different pair that are off by more than [step] to the eye. */
    fun share(step: Int): Float = worst?.let { p -> p.seen.count { it > step } * 100f / p.seen.size } ?: 0f

    /** Behind a check's detail; empty when nothing can be seen. */
    fun note(): String {
        val p = worst ?: return ""
        var top = 0
        var clear = 0
        for (d in p.seen) { if (d > top) top = d; if (d > VISIBLE) clear++ }
        return "; to the eye: largest step $top of 255, %.2f%% of the pixels off by more than $VISIBLE (picture)".format(clear * 100f / p.seen.size)
    }

    /**
     * Top: both frames and where they differ (brighter = more, ×[GAIN]); bottom: the same three
     * zoomed onto the worst spot (boxed above). null = nothing can be seen.
     */
    fun sheet(): Bitmap? {
        val p = worst ?: return null
        val w = p.w
        val h = p.a.size / w
        val spot = spot(p.seen, w, h)
        val cell = CELL
        val cellH = cell * h / w
        val out = Bitmap.createBitmap(cell * 3 + GAP * 2, (cellH + LABEL) * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        val heat = IntArray(p.a.size) { heat(p.seen[it]) }
        val pictures = listOf(over(p.a, w), over(p.b, w), Bitmap.createBitmap(heat, w, h, Bitmap.Config.ARGB_8888))
        val names = listOf(first, second, "difference ×$GAIN")
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = LABEL * 0.7f }
        val box = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.CYAN }
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
        val sharp = Paint()
        for (k in 0..2) {
            val x = k * (cell + GAP)
            c.drawText(names[k], x + 4f, LABEL * 0.75f, text)
            c.drawBitmap(pictures[k], null, Rect(x, LABEL, x + cell, LABEL + cellH), smooth)
            val f = cell / w.toFloat()
            c.drawRect(x + spot.left * f, LABEL + spot.top * f, x + spot.right * f, LABEL + spot.bottom * f, box)
            val y = LABEL * 2 + cellH
            c.drawText(if (k == 0) "zoomed" else "", x + 4f, y - LABEL * 0.25f, text)
            c.drawBitmap(pictures[k], spot, Rect(x, y, x + cell, y + cell * spot.height() / spot.width()), sharp)
        }
        return out
    }

    /** The square of [SPOT] px holding the most difference. */
    private fun spot(seen: IntArray, w: Int, h: Int): Rect {
        val side = minOf(SPOT, w, h)
        val step = side / 2
        var best = -1L
        var at = Rect(0, 0, side, side)
        var y = 0
        while (y < h - side + step) {
            var x = 0
            while (x < w - side + step) {
                val l = minOf(x, w - side); val t = minOf(y, h - side)
                var sum = 0L
                for (j in t until t + side) for (i in l until l + side) sum += seen[j * w + i].let { if (it > NOISE) it else 0 }
                if (sum > best) { best = sum; at = Rect(l, t, l + side, t + side) }
                x += step
            }
            y += step
        }
        return at
    }

    /** [px] over a grey checkerboard, so that transparency shows. */
    private fun over(px: IntArray, w: Int): Bitmap {
        val out = IntArray(px.size) { k ->
            val back = if (((k % w) / 8 + (k / w) / 8) % 2 == 0) 90 else 130
            val v = px[k]
            val a = v ushr 24
            fun ch(s: Int) = (((v ushr s) and 255) * a + back * (255 - a)) / 255
            Color.rgb(ch(16), ch(8), ch(0))
        }
        return Bitmap.createBitmap(out, w, px.size / w, Bitmap.Config.ARGB_8888)
    }

    companion object {
        /** Steps up to here are rounding. */
        private const val NOISE = 2
        private const val VISIBLE = 8
        private const val GAIN = 8
        private const val SPOT = 48
        private const val CELL = 384
        private const val GAP = 6
        private const val LABEL = 28

        /** The largest step between the two pixels as shown over black or over white. */
        fun seen(x: Int, y: Int): Int {
            if (x == y) return 0
            val ax = x ushr 24; val ay = y ushr 24
            var most = 0
            for (s in intArrayOf(0, 8, 16)) {
                val black = ((x ushr s) and 255) * ax / 255 - ((y ushr s) and 255) * ay / 255
                most = maxOf(most, kotlin.math.abs(black), kotlin.math.abs(black - ax + ay))
            }
            return most
        }

        /** Black, red, yellow, white. */
        private fun heat(d: Int): Int {
            val v = minOf(d * GAIN, 765)
            return Color.rgb(minOf(v, 255), (v - 255).coerceIn(0, 255), (v - 510).coerceIn(0, 255))
        }
    }
}
