package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader

/** [bitmap] drawn with [at] (its pixels → the layer's). */
class PlainPicture(val bitmap: Bitmap, val at: Matrix) { val spots: Spots? by lazy { Spots.of(bitmap, at) } }

/** Where a picture has anything in it, for the layer it is drawn into: asked for a box of layer pixels ([any]). */
class Spots private constructor(private val sums: IntArray, private val w: Int, private val h: Int, private val back: Matrix) {
    /** Some of the picture is in the box (or less than a pixel or two from it: edges are smoothed). */
    fun any(x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
        val r = RectF(x0 - ROOM, y0 - ROOM, x1 + ROOM, y1 + ROOM)
        back.mapRect(r)
        // (an enlarged picture: its pixels run into each other)
        r.inset(-1f, -1f)
        val a = Math.floor((r.left * N / w).toDouble()).toInt().coerceIn(0, N); val b = Math.ceil((r.right * N / w).toDouble()).toInt().coerceIn(0, N)
        val c = Math.floor((r.top * N / h).toDouble()).toInt().coerceIn(0, N); val d = Math.ceil((r.bottom * N / h).toDouble()).toInt().coerceIn(0, N)
        if (b <= a || d <= c) return false
        return sums[d * ROW + b] - sums[c * ROW + b] - sums[d * ROW + a] + sums[c * ROW + a] > 0
    }

    companion object {
        private const val N = 128
        private const val ROW = N + 1
        private const val ROOM = 1.5f
        private val kept = java.util.WeakHashMap<Bitmap, Pair<Int, IntArray>>()

        /** [pic] drawn with [at] (its pixels → the layer's); null = not known. */
        fun of(pic: Bitmap, at: Matrix): Spots? {
            if (pic.isRecycled || pic.config == Bitmap.Config.HARDWARE) return null
            val back = Matrix()
            if (!at.invert(back)) return null
            val sums = synchronized(kept) {
                // (a picture that was drawn on since counts anew)
                val now = pic.generationId
                kept[pic]?.takeIf { it.first == now }?.second ?: count(pic).also { kept[pic] = now to it }
            }
            return Spots(sums, pic.width, pic.height, back)
        }

        /** How many of the [N]² fields up and left of each have a pixel in them that is not clear. */
        private fun count(pic: Bitmap): IntArray {
            val w = pic.width; val h = pic.height
            val on = BooleanArray(N * N); val row = IntArray(w)
            for (y in 0 until h) {
                pic.getPixels(row, 0, w, 0, y, w, 1)
                // (a picture smaller than the fields: a pixel lies in several)
                val f0 = y * N / h; val f1 = ((y + 1) * N - 1) / h
                for (x in 0 until w) if (row[x] ushr 24 != 0) for (fy in f0..f1) for (fx in x * N / w..((x + 1) * N - 1) / w) on[fy * N + fx] = true
            }
            val out = IntArray(ROW * ROW)
            for (y in 0 until N) for (x in 0 until N) out[(y + 1) * ROW + x + 1] = out[y * ROW + x + 1] + out[(y + 1) * ROW + x] - out[y * ROW + x] + if (on[y * N + x]) 1 else 0
            return out
        }
    }
}

/**
 * The triangles of a mesh that show something ([GpuFast.cells]). Bones took about as long on a tiny frame as on a large one:
 * the mesh costs by its triangles, and two thirds of them lie outside the picture. The clear ones between its limbs are
 * also those that get stretched over everything, so that the mesh no longer fits the sheets of [MeshMap].
 */
object MeshCells {
    /** Those of the triangles [idx], with corners at the layer places [texs], that have any of [layer] in them. */
    fun shown(texs: FloatArray, idx: ShortArray, layer: Layer): ShortArray {
        val area = layer.area; val spots = layer.plain?.spots
        if (area == null && spots == null) return idx
        val out = ShortArray(idx.size); var n = 0
        for (k in idx.indices step 3) {
            val r = box(texs, idx, k, 3)
            if (area != null && (r[2] < area.left || r[0] > area.right || r[3] < area.top || r[1] > area.bottom)) continue
            if (spots != null && !spots.any(r[0], r[1], r[2], r[3])) continue
            for (i in 0..2) out[n++] = idx[k + i]
        }
        return if (n == idx.size) idx else out.copyOf(n)
    }

    /** What the triangles [idx] cover with their corners at [verts]. */
    fun bounds(verts: FloatArray, idx: ShortArray): Rect = box(verts, idx, 0, idx.size).let { Areas.of(RectF(it[0], it[1], it[2], it[3])) }

    private fun box(at: FloatArray, idx: ShortArray, from: Int, n: Int): FloatArray {
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (k in from until from + n) { val v = (idx[k].toInt() and 0xFFFF) * 2; x0 = minOf(x0, at[v]); x1 = maxOf(x1, at[v]); y0 = minOf(y0, at[v + 1]); y1 = maxOf(y1, at[v + 1]) }
        return floatArrayOf(x0, y0, x1, y1)
    }

    /**
     * The triangles [idx] straight from [pic] instead of from the layer it was drawn into: in their order however often they
     * lie over each other, nothing drawn before them, and the picture is sampled once instead of twice.
     */
    fun draw(c: Canvas, pic: PlainPicture, verts: FloatArray, texs: FloatArray, idx: ShortArray) {
        val p = part(verts, texs, idx)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(pic.bitmap, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { setLocalMatrix(pic.at) }
        c.drawVertices(Canvas.VertexMode.TRIANGLES, p.verts.size, p.verts, 0, p.texs, 0, null, 0, p.idx, 0, p.idx.size, paint)
    }

    /** Triangles with only the corners they have: where those are, their layer places, and the triangles by their numbers. */
    class Part(val verts: FloatArray, val texs: FloatArray, val idx: ShortArray)

    fun part(verts: FloatArray, texs: FloatArray, idx: ShortArray): Part {
        val at = IntArray(verts.size / 2) { -1 }
        val v = FloatArray(minOf(idx.size, at.size) * 2); val t = FloatArray(v.size); val out = ShortArray(idx.size)
        var n = 0
        for (k in idx.indices) {
            val i = idx[k].toInt() and 0xFFFF
            if (at[i] < 0) { at[i] = n; v[n * 2] = verts[i * 2]; v[n * 2 + 1] = verts[i * 2 + 1]; t[n * 2] = texs[i * 2]; t[n * 2 + 1] = texs[i * 2 + 1]; n++ }
            out[k] = at[i].toShort()
        }
        return Part(v.copyOf(n * 2), t.copyOf(n * 2), out)
    }
}
