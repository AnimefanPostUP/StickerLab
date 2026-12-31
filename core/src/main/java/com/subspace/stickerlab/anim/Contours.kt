package com.subspace.stickerlab.anim

import android.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One closed line of a picture's outline, walked by its length: clockwise around the picture (a [hole] the other way
 * round), so that its solid side is always to the right: the way in is (−ty, tx). Starts above the middle.
 */
class Contour(private val xs: FloatArray, private val ys: FloatArray, val hole: Boolean) {
    private val n = xs.size
    private val s = FloatArray(n + 1)
    init { for (i in 0 until n) { val j = (i + 1) % n; val dx = xs[j] - xs[i]; val dy = ys[j] - ys[i]; s[i + 1] = s[i] + sqrt(dx * dx + dy * dy) } }
    val len = s[n].coerceAtLeast(1e-3f)

    /** Fills [o] with x, y and the direction tx, ty (length 1) at [d0] px along it (goes round). */
    fun at(d0: Float, o: FloatArray) {
        val d = (d0 % len).let { if (it < 0f) it + len else it }
        var a = 0; var b = n
        while (b - a > 1) { val m = (a + b) / 2; if (s[m] <= d) a = m else b = m }
        val f = ((d - s[a]) / (s[a + 1] - s[a]).coerceAtLeast(1e-4f)).coerceIn(0f, 1f); val j = (a + 1) % n
        o[0] = xs[a] + (xs[j] - xs[a]) * f; o[1] = ys[a] + (ys[j] - ys[a]) * f
        // (over two points to each side: it turns evenly)
        val k = (a - 1 + n) % n; val l = (a + 2) % n; val q = (a - 2 + n) % n; val r = (a + 3) % n
        val dx = (xs[j] - xs[k]) * (1f - f) + (xs[l] - xs[a]) * f + 0.5f * (xs[l] - xs[q]) * (1f - f) + 0.5f * (xs[r] - xs[k]) * f
        val dy = (ys[j] - ys[k]) * (1f - f) + (ys[l] - ys[a]) * f + 0.5f * (ys[l] - ys[q]) * (1f - f) + 0.5f * (ys[r] - ys[k]) * f
        val m = sqrt(dx * dx + dy * dy)
        if (m < 1e-5f) { o[2] = 1f; o[3] = 0f } else { o[2] = dx / m; o[3] = dy / m }
    }

    /** The whole line added to [path]. */
    fun addTo(path: Path) {
        path.moveTo(xs[0], ys[0])
        for (i in 1 until n) path.lineTo(xs[i], ys[i])
        path.close()
    }

    /** The part from [d0] to [d1] px along it, moved [out] px outward, as a new line in [path]. */
    fun part(path: Path, d0: Float, d1: Float, out: Float = 0f, step: Float = 3f) {
        val k = max(1, ceil(abs(d1 - d0) / max(1f, step)).toInt()); val o = FloatArray(4)
        for (i in 0..k) {
            at(d0 + (d1 - d0) * i / k, o)
            val x = o[0] + o[3] * out; val y = o[1] - o[2] * out
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }
}

/** Finds the outlines of what a layer shows. */
object Contours {
    /** The longest side of the grid the outline is looked for in. */
    private const val GRID = 340
    private const val KEPT = 48
    private val kept = LinkedHashMap<List<Any>, List<Contour>>(64, 0.75f, true)

    /**
     * The outlines of [px] ([w] × [h]), [off] px outward (below 0 inward), rounded off over about [soft] px, the longest first;
     * [holes]: also those of its holes. The same picture's are kept.
     */
    fun of(px: IntArray, w: Int, h: Int, off: Float, soft: Float, holes: Boolean): List<Contour> {
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) {
            val row = y * w
            var a = 0; while (a < w && (px[row + a] ushr 24) < 100) a++
            if (a == w) continue
            var b = w - 1; while ((px[row + b] ushr 24) < 100) b--
            if (a < x0) x0 = a; if (b > x1) x1 = b; if (y < y0) y0 = y; y1 = y
        }
        if (x1 < 0) return emptyList()
        // (two cells more than it needs all around)
        val room = max(0f, off) + 2f * soft
        val size = max(x1 - x0, y1 - y0) + 1f + 2f * room
        val cell = max(1f, size / GRID); val edge = (ceil(room / cell) + 3f).toInt()
        val gw = ceil((x1 - x0 + 1) / cell).toInt() + 2 * edge; val gh = ceil((y1 - y0 + 1) / cell).toInt() + 2 * edge
        val solid = BooleanArray(gw * gh)
        var hash = 17
        for (j in edge until gh - edge) for (i in edge until gw - edge) {
            // (each cell from up to nine places in it)
            val m = if (cell < 1.5f) 1 else if (cell < 2.5f) 2 else 3; var sum = 0; var cnt = 0
            for (q in 0 until m) for (p in 0 until m) {
                val x = (x0 + (i - edge + (p + 0.5f) / m) * cell).toInt(); val y = (y0 + (j - edge + (q + 0.5f) / m) * cell).toInt()
                cnt++; if (x < w && y < h) sum += px[y * w + x] ushr 24
            }
            val on = sum >= 128 * cnt
            solid[j * gw + i] = on
            hash = hash * 31 + (if (on) 1 else 2)
        }
        val key = listOf<Any>(hash, x0, y0, x1, y1, w, h, (off * 16f).roundToInt(), (soft * 16f).roundToInt(), holes)
        synchronized(kept) { kept[key]?.let { return it } }
        val made = make(solid, gw, gh, off / cell, soft / cell, holes, x0 - edge * cell, y0 - edge * cell, cell)
        synchronized(kept) { kept[key] = made; while (kept.size > KEPT) kept.remove(kept.keys.first()) }
        return made
    }

    private fun make(solid: BooleanArray, w: Int, h: Int, off: Float, soft: Float, holes: Boolean, ox: Float, oy: Float, cell: Float): List<Contour> {
        // how far inside [off] each cell is
        val near = squares(w, h) { solid[it] }; val far = squares(w, h) { !solid[it] }
        val f = FloatArray(w * h) { off - if (solid[it]) 0.5f - sqrt(far[it]) else sqrt(near[it]) - 0.5f }
        val g = Px.blur(f, w, h, max(1, (soft * 0.7f).roundToInt()))
        val out = ArrayList<Contour>()
        OwnShape.edges(g, w, h, 0f) { xs, ys ->
            var n = xs.size
            // the other way round, evenly spaced, and a little evened out
            var len = 0f; for (i in 0 until n) { val j = (i + 1) % n; len += sqrt((xs[j] - xs[i]).let { it * it } + (ys[j] - ys[i]).let { it * it }) }
            val m = max(8, (len / 1.5f).roundToInt()); val ax = FloatArray(m); val ay = FloatArray(m)
            var i = 0; var done = 0f; var a = 0
            var seg = 0f
            fun side(k: Int): Float { val p = n - 1 - k % n; val q = n - 1 - (k + 1) % n; return sqrt((xs[q] - xs[p]).let { it * it } + (ys[q] - ys[p]).let { it * it }) }
            seg = side(0)
            while (a < m) {
                val want = len * a / m
                while (done + seg < want && i < n * 2) { done += seg; i++; seg = side(i) }
                val k = if (seg < 1e-5f) 0f else (want - done) / seg; val p = n - 1 - i % n; val q = n - 1 - (i + 1) % n
                ax[a] = xs[p] + (xs[q] - xs[p]) * k; ay[a] = ys[p] + (ys[q] - ys[p]) * k; a++
            }
            n = m
            val bx = FloatArray(n) { (ax[(it + n - 1) % n] + 2f * ax[it] + ax[(it + 1) % n]) / 4f }
            val by = FloatArray(n) { (ay[(it + n - 1) % n] + 2f * ay[it] + ay[(it + 1) % n]) / 4f }
            var area = 0f; var mx = 0f; var my = 0f
            for (k in 0 until n) { val j = (k + 1) % n; area += bx[k] * by[j] - bx[j] * by[k]; mx += bx[k] / n; my += by[k] / n }
            val hole = area < 0f
            if (!hole || holes) {
                // it starts straight above its middle, so that it starts at the same place while the picture moves a little
                var first = 0; var best = Float.MAX_VALUE
                for (k in 0 until n) { val v = abs(bx[k] - mx) + (if (by[k] > my) 1e4f else 0f) + by[k] * 0.02f; if (v < best) { best = v; first = k } }
                out += Contour(FloatArray(n) { ox + (bx[(it + first) % n] + 0.5f) * cell }, FloatArray(n) { oy + (by[(it + first) % n] + 0.5f) * cell }, hole)
            }
        }
        val most = out.maxOfOrNull { it.len } ?: return emptyList()
        return out.filter { it.len >= max(8f * cell, most * 0.03f) }.sortedByDescending { it.len }.take(60)
    }

    /** The square of how far each cell is from the nearest one that is [on] (cells, exact). */
    private fun squares(w: Int, h: Int, on: (Int) -> Boolean): FloatArray {
        val big = 1e9f
        val d = FloatArray(w * h) { if (on(it)) 0f else big }
        val m = max(w, h); val f = FloatArray(m); val v = IntArray(m); val z = FloatArray(m + 1)
        fun line(n: Int, at: (Int) -> Int) {
            for (i in 0 until n) f[i] = d[at(i)]
            var k = -1
            for (q in 0 until n) {
                if (f[q] >= big) continue
                var s = -Float.MAX_VALUE
                while (k >= 0) {
                    s = ((f[q] + q.toFloat() * q) - (f[v[k]] + v[k].toFloat() * v[k])) / (2f * q - 2f * v[k])
                    if (s > z[k]) break
                    k--
                }
                if (k < 0) s = -Float.MAX_VALUE
                k++; v[k] = q; z[k] = s; z[k + 1] = Float.MAX_VALUE
            }
            if (k < 0) return
            var j = 0
            for (q in 0 until n) { while (j < k && z[j + 1] < q) j++; val e = (q - v[j]).toFloat(); d[at(q)] = e * e + f[v[j]] }
        }
        for (x in 0 until w) line(h) { it * w + x }
        for (y in 0 until h) line(w) { y * w + it }
        return d
    }
}

/** The outlines of the element, [off] px outward; see [Contours.of]. */
internal fun Gx.contours(off: Float, soft: Float, holes: Boolean): List<Contour> = Contours.of(fx.readPixels(outlined ?: ctx.layer), w, h, off, soft, holes)

/**
 * Units set along [len] px about [pitch] px apart, moving round it by an eighth (few of them: a quarter or half) per loop
 * and step of [speed]. Their looks repeat every [m] of them ([id]), so that the loop closes; [n] and [m] are even.
 */
internal class Beads(val len: Float, pitch: Float, speed: Int, t: Float) {
    private val raw = len / max(0.5f, pitch)
    private val g = if (raw >= 32f) 8 else if (raw >= 12f) 4 else 2
    val n = 2 * g * max(1, (raw / (2 * g)).roundToInt())
    val m = n / g
    val gap = len / n
    private val shift = speed * m * (t - floor(t))
    /** Where unit [q] is, px along the line. */
    fun at(q: Int) = (q + 0.5f + shift) * gap
    fun id(q: Int) = Math.floorMod(q, m)
}
