package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * How the elements of the scene move over the loop, with their shapes: what the simulations that
 * fill the frame ([LoopSim], "Moved by") are stirred by. [key] tells two of them apart; it does not
 * change with the size the scene is drawn at.
 */
class Movers(val list: List<Mover>, val key: String) {
    companion object {
        /** The settings that turn it on: [REACT] (0 = off), only for effects that fill the frame. */
        const val REACT = "react"; const val FILL = "fill"
        const val ALL = 1; const val OWN = 2; const val OTHERS = 3
        /** Only [Effect.cutElement], or all in it: also one that is hidden or drawn later. */
        const val CHOSEN = 4
        /** Added to it: elements that stand still count too (what flows goes around them). */
        const val STILL = 16
        /** Elements looked at (the largest). */
        const val MOST = 8

        /** [m] looks at how elements move. */
        fun used(m: Effect): Boolean = m.on && m.spec.param(REACT) != null && m.i(REACT) > 0 && (m.spec.param(FILL) == null || m.i(FILL) == 1)

        /** The elements an effect on [reader] is moved by. */
        fun elements(doc: AnimDoc, reader: String, react: Int, chosen: String? = null): List<Element> = if (react <= 0) emptyList() else doc.elements.filter {
            (it.kind == ElementKind.IMAGE || it.kind == ElementKind.TEXT || it.kind == ElementKind.SHAPE || it.kind == ElementKind.TEXTURE) &&
                // (a chosen Panel, one that is bent, stands still: the others move what lies over it)
                if (react == CHOSEN && !doc.panel(chosen)) chosen != null && (it.id == chosen || doc.isInside(it.id, chosen)) else doc.shown(it) && (react == ALL || react == CHOSEN || (react == OWN) == (it.id == reader))
        }
        private fun AnimDoc.panel(id: String?) = element(id)?.kind == ElementKind.BACKGROUND
        fun elements(doc: AnimDoc, reader: String, m: Effect) = elements(doc, reader, m.i(REACT), m.cutElement)

        private class Kept(val base: WeakReference<Any>, val id: String, val movers: Movers?)
        private val kept = ArrayDeque<Kept>()

        /** Worked out once per document, for all threads that draw it. */
        fun cached(base: AnimDoc, id: String, make: () -> Movers?): Movers? = synchronized(kept) {
            kept.firstOrNull { it.base.get() === base && it.id == id }?.let { return it.movers }
            make().also { kept.addFirst(Kept(WeakReference(base), id, it)); while (kept.size > 12) kept.removeLast() }
        }

        private val masks = java.util.WeakHashMap<Bitmap, FloatArray>()

        /** How solid [b] is, on [Mover.M] × [Mover.M] places. */
        fun mask(b: Bitmap): FloatArray = synchronized(masks) { masks[b] } ?: run {
            val fine = 4; val e = Mover.M * fine
            val full = FloatArray(Mover.M * Mover.M) { 1f }
            val out = runCatching {
                val small = Bitmap.createBitmap(e, e, Bitmap.Config.ARGB_8888)
                val soft = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
                Canvas(small).drawBitmap(soft, null, Rect(0, 0, e, e), Paint(Paint.FILTER_BITMAP_FLAG))
                val px = IntArray(e * e).also { small.getPixels(it, 0, e, 0, 0, e, e) }
                FloatArray(full.size) { i ->
                    val x = i % Mover.M * fine; val y = i / Mover.M * fine
                    var s = 0
                    for (j in 0 until fine) for (k in 0 until fine) s += px[(y + j) * e + x + k] ushr 24
                    s / (255f * fine * fine)
                }
            }.getOrDefault(full)
            synchronized(masks) { masks[b] = out }
            out
        }

        fun of(list: List<Mover>): Movers? = if (list.isEmpty()) null else Movers(list, ElementKeys.hash(list.joinToString("|") { it.text() }))
    }
}

/**
 * One element over the loop: [poses], evenly spread, each placing its picture (−1..1 both ways) in
 * the frame (0..1) as x = a·u + b·v + c, y = d·u + e·v + f; and how solid it is ([mask]).
 */
class Mover(private val poses: Array<FloatArray>, private val mask: FloatArray) {
    /** Part of its box that is solid, and the middle of that. */
    private val solid: Float; private val mu: Float; private val mv: Float

    init {
        var s = 0f; var x = 0f; var y = 0f
        for (j in 0 until M) for (i in 0 until M) { val a = mask[j * M + i]; s += a; x += a * ((i + 0.5f) / M * 2 - 1); y += a * ((j + 0.5f) / M * 2 - 1) }
        solid = s / (M * M); mu = if (s > 0) x / s else 0f; mv = if (s > 0) y / s else 0f
    }

    /** Whether it moves at all. */
    val moves: Boolean = poses.any { p -> p.indices.any { abs(p[it] - poses[0][it]) > 1e-4f } }
    val room: Float get() = poses.maxOf { abs(it[0] * it[4] - it[1] * it[3]) }

    internal fun text(): String = buildString {
        for (p in poses) for (v in p) append(Math.round(v * 400)).append(',')
        // (roughly: the picture is a bit another one at each size)
        for (j in 0 until 4) for (i in 0 until 4) {
            var s = 0f
            for (y in 0 until M / 4) for (x in 0 until M / 4) s += mask[(j * M / 4 + y) * M + i * M / 4 + x]
            append(Math.round(s / (M * M / 16) * 3)).append(',')
        }
    }

    /** Its place at loop time [t] on a grid of [scale] cells per frame around [mid], into [o]; false = it jumps there (rolls out of one side and in at the other). */
    fun at(t: Float, scale: Float, mid: Float, o: FloatArray): Boolean {
        val f = (t - floor(t)) * poses.size
        val i = f.toInt().coerceAtMost(poses.size - 1); val k = f - i
        val a = poses[i]; val b = poses[(i + 1) % poses.size]
        for (q in 0 until 6) o[q] = (a[q] + (b[q] - a[q]) * k) * scale
        o[2] += mid - scale / 2; o[5] += mid - scale / 2
        return abs(a[2] - b[2]) < JUMP && abs(a[5] - b[5]) < JUMP
    }

    /** How far its outline is from its middle in [WAYS] directions (−1..1 is its box). */
    private val edge: FloatArray by lazy {
        val raw = FloatArray(WAYS) { k ->
            val a = TAU * k / WAYS; val cx = kotlin.math.cos(a); val cy = kotlin.math.sin(a)
            var r = 2.8f
            while (r > 0.06f && solidAt(mu + cx * r, mv + cy * r) < 0.4f) r -= 0.03f
            r
        }
        FloatArray(WAYS) { (raw[(it + WAYS - 1) % WAYS] + 2 * raw[it] + raw[(it + 1) % WAYS]) / 4 }
    }

    /** How often its outline has to be made larger around its middle to go through that + ([u], [v]). */
    fun outline(u: Float, v: Float): Float {
        val a = kotlin.math.atan2(v, u) / TAU * WAYS + WAYS
        val i = floor(a).toInt(); val f = a - i
        val r = edge[i % WAYS]
        return sqrt(u * u + v * v) / (r + (edge[(i + 1) % WAYS] - r) * f)
    }

    /** The farthest its outline is from its middle (cells). */
    fun reach(p: FloatArray): Float = edge.max() * (sqrt(p[0] * p[0] + p[3] * p[3]) + sqrt(p[1] * p[1] + p[4] * p[4]))

    fun x(p: FloatArray) = p[0] * mu + p[1] * mv + p[2]
    fun y(p: FloatArray) = p[3] * mu + p[4] * mv + p[5]
    /** How large it is (cells): the radius of a circle as large as what is solid of it. */
    fun radius(p: FloatArray) = sqrt(4f * abs(p[0] * p[4] - p[1] * p[3]) * solid / PIF)

    /** Calls [f] with every cell of an [n] × [n] grid it is on, and how much. */
    inline fun cells(p: FloatArray, n: Int, f: (Int, Float) -> Unit) {
        val det = p[0] * p[4] - p[1] * p[3]
        if (abs(det) < 0.5f) return
        val rx = abs(p[0]) + abs(p[1]) + 1; val ry = abs(p[3]) + abs(p[4]) + 1
        for (y in max(0, (p[5] - ry).toInt())..min(n - 1, ceil(p[5] + ry).toInt())) for (x in max(0, (p[2] - rx).toInt())..min(n - 1, ceil(p[2] + rx).toInt())) {
            val dx = x - p[2]; val dy = y - p[5]
            val s = solidAt((dx * p[4] - dy * p[1]) / det, (dy * p[0] - dx * p[3]) / det)
            if (s > 0.002f) f(y * n + x, s)
        }
    }

    fun solidAt(u: Float, v: Float): Float {
        val x = (u + 1) * 0.5f * M - 0.5f; val y = (v + 1) * 0.5f * M - 0.5f
        if (x <= -1f || y <= -1f || x >= M || y >= M) return 0f
        val ix = floor(x).toInt(); val iy = floor(y).toInt(); val fx = x - ix; val fy = y - iy
        fun m(i: Int, j: Int) = if (i < 0 || j < 0 || i >= M || j >= M) 0f else mask[j * M + i]
        val a = m(ix, iy) + (m(ix + 1, iy) - m(ix, iy)) * fx; val b = m(ix, iy + 1) + (m(ix + 1, iy + 1) - m(ix, iy + 1)) * fx
        return a + (b - a) * fy
    }

    companion object {
        const val M = 24
        /** Directions its outline is known in. */
        private const val WAYS = 144
        /** Moments of the loop it is looked at. */
        const val POSES = 64
        /** Farther than this (frames) between two of them is no movement but a jump. */
        private const val JUMP = 0.3f

        /** [content] places a [w] × [h] picture in a frame of [s] pixels. */
        fun pose(content: Matrix, w: Int, h: Int, s: Float): FloatArray {
            val m = FloatArray(9).also(content::getValues)
            val a = m[Matrix.MSCALE_X] * w / 2 / s; val b = m[Matrix.MSKEW_X] * h / 2 / s
            val d = m[Matrix.MSKEW_Y] * w / 2 / s; val e = m[Matrix.MSCALE_Y] * h / 2 / s
            return floatArrayOf(a, b, m[Matrix.MTRANS_X] / s + a + b, d, e, m[Matrix.MTRANS_Y] / s + d + e)
        }
    }
}

/** What flows around the elements as they move, on a coarse grid (cells per step): they carry along what is on them, and it goes around them and closes behind. */
internal class MoverFlow(private val n: Int, movers: Movers, private val scale: Float, private val steps: Int, private val push: Float) {
    private val list = movers.list.filter { it.moves }
    private val c = n / STEP + 2
    private val vx = FloatArray(c * c); private val vy = FloatArray(c * c)
    private val mid = (n - 1) / 2f
    private val p = FloatArray(6); private val q = FloatArray(6)

    fun set(u: Float) {
        vx.fill(0f); vy.fill(0f)
        for (m in list) {
            if (!m.at(u, scale, mid, p) or !m.at(u - 1f / steps, scale, mid, q)) continue
            val x = m.x(p); val y = m.y(p)
            val ux = (x - m.x(q)) * push; val uy = (y - m.y(q)) * push
            if (abs(ux) + abs(uy) < 1e-4f) continue
            val r = max(3f, m.radius(p)); val far = r * 3.5f
            for (j in max(0, ((y - far) / STEP).toInt())..min(c - 1, ((y + far) / STEP).toInt() + 1)) for (i in max(0, ((x - far) / STEP).toInt())..min(c - 1, ((x + far) / STEP).toInt() + 1)) {
                val dx = i * STEP - x; val dy = j * STEP - y
                val d = sqrt(dx * dx + dy * dy)
                if (d >= far) continue
                val o = j * c + i
                if (d <= r) { vx[o] += ux; vy[o] += uy } else {
                    val nx = dx / d; val ny = dy / d
                    val k = r * r / (d * d) * (1f - (d - r) / (far - r)); val al = 2 * (ux * nx + uy * ny)
                    vx[o] += k * (al * nx - ux); vy[o] += k * (al * ny - uy)
                }
            }
        }
    }

    fun x(x: Int, y: Int) = read(vx, x, y)
    fun y(x: Int, y: Int) = read(vy, x, y)

    private fun read(v: FloatArray, x: Int, y: Int): Float {
        val o = y / STEP * c + x / STEP
        val fx = (x % STEP) / STEP.toFloat(); val fy = (y % STEP) / STEP.toFloat()
        val a = v[o] + (v[o + 1] - v[o]) * fx; val b = v[o + c] + (v[o + c + 1] - v[o + c]) * fx
        return a + (b - a) * fy
    }

    private companion object { const val STEP = 4 }
}
