package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/** What a new selection does to the one that is there. */
enum class ArtSelectOp(val label: String) { REPLACE("New"), ADD("Add"), SUBTRACT("Take away"), INTERSECT("Overlap") }

/**
 * Which pixels of a [w] × [h] picture are picked: one byte each in [mask], 0 = not, 255 = fully.
 * Never changed once made (do not write into [mask]); every change gives a new one.
 */
class ArtSelection(val w: Int, val h: Int, val mask: ByteArray) {
    init { require(mask.size == w * h) { "The mask must have one byte per pixel" } }

    /** The smallest rectangle around everything picked; null = nothing is. */
    val bounds: Rect? by lazy {
        var l = w; var t = -1; var r = 0; var b = 0
        for (y in 0 until h) {
            val row = y * w
            var x = 0
            while (x < w && mask[row + x].toInt() == 0) x++
            if (x == w) continue
            if (t < 0) t = y
            b = y + 1
            l = min(l, x)
            x = w - 1
            while (mask[row + x].toInt() == 0) x--
            r = maxOf(r, x + 1)
        }
        if (t < 0) null else Rect(l, t, r, b)
    }

    val isEmpty: Boolean get() = bounds == null

    /** Coverage of pixel [x] / [y], 0..255; 0 outside. */
    fun at(x: Int, y: Int): Int = if (x < 0 || y < 0 || x >= w || y >= h) 0 else mask[y * w + x].toInt() and 255

    fun inverted() = make(w, h) { 255 - (mask[it].toInt() and 255) }

    fun combined(o: ArtSelection, op: ArtSelectOp): ArtSelection = if (op == ArtSelectOp.REPLACE) o else make(w, h) { i ->
        val a = mask[i].toInt() and 255
        val b = o.at(i % w, i / w)
        when (op) {
            ArtSelectOp.ADD -> maxOf(a, b)
            ArtSelectOp.SUBTRACT -> min(a, 255 - b)
            else -> min(a, b)
        }
    }

    /** With a soft edge about [radius] pixels to either side. */
    fun feathered(radius: Float): ArtSelection {
        val box = ArtBlur.boxFor(radius)
        if (box == 0) return this
        // The blur works on pixels; the mask travels in their alpha
        val px = IntArray(w * h) { (mask[it].toInt() and 255) shl 24 }
        ArtBlur().run(px, w, h, box)
        return make(w, h) { px[it] ushr 24 }
    }

    /** [px] pixels larger on every side with round corners, or smaller (negative; the edge of the picture stays). */
    fun grown(px: Int): ArtSelection {
        if (px == 0 || isEmpty) return this
        if (px < 0) return inverted().grown(-px).inverted()
        val far = ArtDistance.squared(BooleanArray(w * h) { (mask[it].toInt() and 255) >= 128 }, w, h)
        return make(w, h) { i -> maxOf(mask[i].toInt() and 255, ((px + 1 - sqrt(far[i])).coerceIn(0f, 1f) * 255f + 0.5f).toInt()) }
    }

    /**
     * The border (where the coverage passes one half) along the pixel edges, as lines x1, y1, x2, y2, …
     * Neighbors in one direction are one long line.
     */
    fun outline(): FloatArray {
        val b = bounds ?: return FloatArray(0)
        var out = FloatArray(256); var n = 0
        fun line(x1: Int, y1: Int, x2: Int, y2: Int) {
            if (n + 4 > out.size) out = out.copyOf(out.size * 2)
            out[n++] = x1.toFloat(); out[n++] = y1.toFloat(); out[n++] = x2.toFloat(); out[n++] = y2.toFloat()
        }
        fun inside(x: Int, y: Int) = at(x, y) >= 128
        for (y in b.top..b.bottom) {
            var from = -1
            for (x in b.left..b.right) {
                val edge = x < b.right && inside(x, y) != inside(x, y - 1)
                if (edge && from < 0) from = x
                if (!edge && from >= 0) { line(from, y, x, y); from = -1 }
            }
        }
        for (x in b.left..b.right) {
            var from = -1
            for (y in b.top..b.bottom) {
                val edge = y < b.bottom && inside(x, y) != inside(x - 1, y)
                if (edge && from < 0) from = y
                if (!edge && from >= 0) { line(x, from, x, y); from = -1 }
            }
        }
        return out.copyOf(n)
    }

    /** The selection as a picture: the color [argb], as opaque as each pixel is picked. */
    fun toBitmap(argb: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val a = argb ushr 24; val rgb = argb and 0xFFFFFF
        val row = IntArray(w)
        for (y in 0 until h) {
            for (x in 0 until w) row[x] = (((mask[y * w + x].toInt() and 255) * a + 127) / 255 shl 24) or rgb
            out.setPixels(row, 0, w, 0, y, w, 1)
        }
        return out
    }

    /** This selection in the pixels of another picture, [newW] × [newH]; [m] = from this one's pixels to that one's. */
    fun mapped(newW: Int, newH: Int, m: ArtMatrix): ArtSelection {
        val back = m.inverse() ?: return ArtSelection(newW, newH, ByteArray(newW * newH))
        return make(newW, newH) { i ->
            // Pixel middles, so that an unchanged size gives unchanged values
            val px = i % newW + 0.5f; val py = i / newW + 0.5f
            val x = back.x(px, py) - 0.5f; val y = back.y(px, py) - 0.5f
            if (x <= -1f || y <= -1f || x >= w || y >= h) 0 else {
                val x0 = floor(x).toInt(); val y0 = floor(y).toInt()
                val fx = x - x0; val fy = y - y0
                val top = at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx
                val low = at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx
                (top * (1 - fy) + low * fy + 0.5f).toInt()
            }
        }
    }

    companion object {
        private inline fun make(w: Int, h: Int, value: (Int) -> Int): ArtSelection {
            val out = ByteArray(w * h)
            for (i in out.indices) out[i] = value(i).toByte()
            return ArtSelection(w, h, out)
        }

        fun all(w: Int, h: Int) = make(w, h) { 255 }

        fun rect(w: Int, h: Int, r: RectF) = path(w, h, Path().apply { addRect(sorted(r), Path.Direction.CW) })

        fun ellipse(w: Int, h: Int, r: RectF) = path(w, h, Path().apply { addOval(sorted(r), Path.Direction.CW) })

        /** A freehand loop through the points x, y, x, y, …; its end is joined to its start. */
        fun lasso(w: Int, h: Int, points: FloatArray): ArtSelection = path(w, h, Path().apply {
            for (i in 0 until points.size / 2) if (i == 0) moveTo(points[0], points[1]) else lineTo(points[i * 2], points[i * 2 + 1])
            close()
        })

        fun path(w: Int, h: Int, path: Path): ArtSelection {
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(b).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            return ofAlpha(b).also { b.recycle() }
        }

        /** What is opaque in [b] (a layer's own shape). */
        fun ofAlpha(b: Bitmap): ArtSelection {
            val w = b.width; val h = b.height
            val out = ByteArray(w * h)
            val row = IntArray(w)
            for (y in 0 until h) {
                b.getPixels(row, 0, w, 0, y, w, 1)
                for (x in 0 until w) out[y * w + x] = (row[x] ushr 24).toByte()
            }
            return ArtSelection(w, h, out)
        }

        /** A rectangle dragged in any direction. */
        private fun sorted(r: RectF) = RectF(r).apply { sort() }
    }
}

/** Distances to the nearest marked pixel (Felzenszwalb and Huttenlocher), exact and in time that does not depend on them. */
internal object ArtDistance {
    const val FAR = 1e12f

    /** For each pixel the squared distance to the nearest true one of [marked]; [FAR] when there is none. */
    fun squared(marked: BooleanArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(w * h)
        // Down and up each column: how far the next marked one in it is
        val none = w + h
        for (x in 0 until w) {
            var d = none
            for (y in 0 until h) { d = if (marked[y * w + x]) 0 else min(none, d + 1); out[y * w + x] = d.toFloat() }
            d = none
            for (y in h - 1 downTo 0) {
                d = if (marked[y * w + x]) 0 else min(none, d + 1)
                if (d < out[y * w + x]) out[y * w + x] = d.toFloat()
            }
        }
        // Along each row the lowest of the parabolas that stand on those values
        val col = FloatArray(w); val at = IntArray(w); val from = FloatArray(w + 1)
        for (y in 0 until h) {
            val row = y * w
            var n = 0
            for (q in 0 until w) {
                val g = out[row + q]
                col[q] = g * g
                if (g >= none) continue
                var s = -FAR
                while (n > 0) {
                    val v = at[n - 1]
                    s = ((col[q] + q.toFloat() * q) - (col[v] + v.toFloat() * v)) / (2f * (q - v))
                    if (s > from[n - 1]) break
                    n--
                    s = -FAR
                }
                at[n] = q; from[n] = s; n++
            }
            var k = 0
            for (x in 0 until w) {
                if (n == 0) { out[row + x] = FAR; continue }
                while (k + 1 < n && from[k + 1] < x) k++
                val d = abs(x - at[k]).toFloat()
                out[row + x] = d * d + col[at[k]]
            }
        }
        return out
    }
}
