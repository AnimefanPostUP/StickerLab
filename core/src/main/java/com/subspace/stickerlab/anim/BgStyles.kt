package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A background's pattern: its value (0..1, turned into colors by the style's palette) at a point
 * ([x], [y] in cells, 0 / 0 = the center), at phase [p] (the loop's start again at every whole
 * number), with detail [d] (0..1, the "Detail" slider) and seed [z].
 */
fun interface BgField {
    fun v(x: Float, y: Float, p: Float, d: Float, z: Int): Float
}

/**
 * One of the Background effect's variations: name, category ([BgStyles.CATEGORIES]), palette,
 * default colors. [flat] = the same value everywhere (one color per frame: computed once, not per pixel).
 */
class BgStyle(val name: String, val cat: Int, val pal: Int, val colors: IntArray, val field: BgField, val flat: Boolean = false)

/**
 * The Background effect's variations (Effects › Backgrounds): animated patterns drawn behind (or
 * on) an element, each its own generator. All loop: their motion is in whole turns / cells per
 * loop ([BgField.v]'s phase). Drawn on the CPU at up to [MAX_RES] pixels per frame side, then
 * scaled to the frame, so they look the same on both renderers.
 */
object BgStyles {
    /** Palettes: value → color 1 … 3. */
    const val GRAD = 0
    const val TWO = 1
    const val THREE = 2
    const val GLOW = 3
    const val CYCLE = 4
    const val STEPS = 5
    /** Around the hue circle (the colors are not used). */
    const val HUE = 6

    /**
     * The index of the first of the basic patterns (Solid, Rainbow, Stripes, Rays, Checker, Dots,
     * Flash: in [com.subspace.stickerlab.data.Pattern]'s order), which were the Background
     * element's own patterns. Documents store a variation by its index: new ones only ever go
     * at the end of the list.
     */
    const val BASICS = 200

    /** The most pixels per frame side a background is computed at (then scaled up smoothly). */
    const val MAX_RES = 320

    /** The categories (a variation keeps its category's index: new ones go at the end; [ORDER] sorts them for the menu). */
    val CATEGORIES = listOf(
        "Stripes & lines", "Dots & circles", "Grids & tiles", "Rays & spirals", "Waves & flow",
        "Clouds & noise", "Cells & organic", "Shapes", "Retro & pop", "Space & light",
        "Basics", "Zigzags & chevrons", "Geometric", "Op art & illusions", "Funny & cute",
        "Textiles & paper", "Nature & elements", "Tech & digital", "Psychedelic", "Party & holiday",
        "Kaleidoscope & mandala", "Fluid & marble", "Food & sweets", "Weather & sky", "Crystals & gems",
        "Comic & manga", "Sci-fi & HUD", "Soft & pastel", "Glitch & noise art", "Bold & graphic",
    )

    /** The categories in the order of the menu (the basics first). */
    val ORDER = listOf(10, 0, 11, 4, 1, 2, 12, 29, 13, 20, 3, 5, 21, 6, 24, 7, 14, 27, 15, 22, 16, 23, 8, 25, 17, 26, 28, 18, 19, 9)

    private val list = ArrayList<BgStyle>(620)
    var cat = 0

    val styles: List<BgStyle> get() = list
    val size: Int get() = list.size

    fun get(i: Int): BgStyle = list[i.coerceIn(0, list.size - 1)]

    private const val W = 0xFFFFFFFF

    fun s(name: String, pal: Int, a: Long, b: Long, c: Long, f: BgField) {
        list += BgStyle(name, cat, pal, intArrayOf(a.toInt(), b.toInt(), c.toInt()), f)
    }

    /** A variation with one value for the whole frame (see [BgStyle.flat]). */
    fun flat(name: String, pal: Int, a: Long, b: Long, c: Long, f: BgField) {
        list += BgStyle(name, cat, pal, intArrayOf(a.toInt(), b.toInt(), c.toInt()), f, flat = true)
    }

    /** The index of the variation called [name] (-1 = none). */
    fun indexOf(name: String): Int = list.indexOfFirst { it.name == name }

    // ---- helpers (cell units) --------------------------------------------------------------------

    const val T = 6.2831855f
    fun fr(v: Float) = v - floor(v)
    /** A smooth wave 0..1, period 1. */
    fun sn(v: Float) = 0.5f + 0.5f * sin(T * v)
    /** 1 at whole numbers, 0 halfway. */
    fun tri(v: Float) = abs(fr(v) * 2f - 1f)
    /** Distance to the nearest whole number. */
    fun di(v: Float) = 0.5f - abs(fr(v) - 0.5f)
    fun cl(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v
    fun ss(a: Float, b: Float, v: Float): Float { val k = cl((v - a) / (b - a)); return k * k * (3f - 2f * k) }
    fun len(x: Float, y: Float) = sqrt(x * x + y * y)
    /** The angle around the center as 0..1. */
    fun ang(x: Float, y: Float) = atan2(y, x) / T + 0.5f
    /** Inside a shape: 1 well inside a distance [r], 0 outside, 0.5 at the edge. */
    fun inside(dist: Float, r: Float) = cl(0.5f + (r - dist) * 6f)
    /** On a line of half width [w] (by the distance to it). */
    fun line(dist: Float, w: Float) = cl(0.5f + (w - dist) * 12f)
    /** More contrast around the middle. */
    fun con(v: Float, k: Float) = cl((v - 0.5f) * k + 0.5f)
    fun h(a: Int, b: Int, s: Int) = hash01(a, b, s)
    fun cellH(x: Float, y: Float, s: Int) = hash01(floor(x).toInt(), floor(y).toInt(), s)
    /** 0 / 1 like a checkerboard. */
    fun par(x: Float, y: Float) = ((floor(x).toInt() + floor(y).toInt()) and 1).toFloat()
    /** Distance to the middle of the cell. */
    fun dotD(x: Float, y: Float) = len(fr(x) - 0.5f, fr(y) - 0.5f)

    // ---- dots and lines a particle shape or a trail texture can take the place of ([BgPicks]) ----

    /**
     * The grid of a style: its cells [x] times as wide and [y] times as high, the shapes in them [size] times as big. Those keep their
     * proportions whatever the cells', unless [stretched] with them.
     */
    data class Grid(val x: Float = 1f, val y: Float = 1f, val size: Float = 1f, val stretched: Boolean = false) {
        /** What a place in a cell is multiplied by for the shape in it. */
        val fitX get() = (if (stretched) 1f else x) / size
        val fitY get() = (if (stretched) 1f else y) / size

        companion object { val PLAIN = Grid() }
    }

    /** What the dots ([shape]) and lines ([trail], [wide] times as wide) of the style being computed are drawn as; null = as they are. */
    internal class Look(shapeId: Int?, trailId: Int?, val wide: Float, /** Amount and shape of the sparkles ([BgPicks.hasSparkles]); null = as they always were. */ val sparks: FloatArray? = null, val grid: Grid = Grid.PLAIN) {
        val shape = shapeId?.let { ShapeField.field(it) }
        val trail = trailId?.let { ShapeField.trail(it) }
        val fitX = grid.fitX; val fitY = grid.fitY
    }

    private val look = ThreadLocal<Look?>()
    /** How many threads compute with a [Look]: with none there is nothing to look up for every pixel. */
    private val looks = java.util.concurrent.atomic.AtomicInteger()

    internal fun <T> with(l: Look?, draw: () -> T): T {
        if (l == null) return draw()
        val was = look.get(); look.set(l); looks.incrementAndGet()
        try { return draw() } finally { look.set(was); looks.decrementAndGet() }
    }

    private fun shapeNow() = if (looks.get() == 0) null else look.get()?.shape
    private fun now() = if (looks.get() == 0) null else look.get()
    private fun trailNow() = if (looks.get() == 0) null else look.get()?.takeIf { it.trail != null }

    /** Its dots are drawn as a picked shape. */
    internal fun shaped() = shapeNow() != null
    internal fun sparksNow() = if (looks.get() == 0) null else look.get()?.sparks

    /** Distance to the middle of a dot of radius [r] ([lx], [ly] from it): below [r] inside it, also when it is a shape. */
    fun dotAt(lx: Float, ly: Float, r: Float): Float {
        val l = now() ?: return len(lx, ly); val x = lx * l.fitX; val y = ly * l.fitY
        return if (l.shape == null) len(x, y) else r + ShapeField.sd(l.shape, x, y, r)
    }
    /** A place in a cell, across and down from its middle, as the shape there sees it ([Grid]). */
    fun fitX(lx: Float): Float { val l = now() ?: return lx; return lx * l.fitX }
    fun fitY(ly: Float): Float { val l = now() ?: return ly; return ly * l.fitY }
    /** 1 where the style draws its own shape, 0 where a picked one: for its eyes, centers and the like. */
    fun bare() = if (shapeNow() == null) 1f else 0f
    /** The distance [own] of the style's shape, below [r] inside it; or that of the picked shape as big as a dot of radius [size] ([u], [v] of [fitX], [fitY]). */
    fun shp(u: Float, v: Float, size: Float, r: Float, own: Float): Float { val f = shapeNow() ?: return own; return r + ShapeField.sd(f, u, v, size) }
    /** A diamond and a square of half width [r], [lx], [ly] from their middle. */
    fun diaM(lx: Float, ly: Float, r: Float): Float { val u = fitX(lx); val v = fitY(ly); return shp(u, v, r, r, abs(u) + abs(v)) }
    fun boxM(lx: Float, ly: Float, r: Float): Float { val u = fitX(lx); val v = fitY(ly); return shp(u, v, r, r, max(abs(u), abs(v))) }

    /** Its tiles fill their cells: no shape in them, not another size. */
    private fun whole(): Boolean { val l = now() ?: return true; return l.shape == null && l.grid.size == 1f }
    /** What of a tile is left in its cell ([cu], [cv] from its middle; [lx], [ly] the same upright): all of it, a smaller one, a picked shape. */
    private fun tileIn(cu: Float, cv: Float, lx: Float, ly: Float): Float {
        val l = now() ?: return 1f
        if (l.shape != null) return inside(ShapeField.sd(l.shape, lx * l.fitX, ly * l.fitY, 0.42f), 0f)
        return cl(0.5f + (0.5f - max(abs(cu), abs(cv)) / l.grid.size) * 24f)
    }
    /** [par], its tiles in the size and shape set; [chkd] for a board standing on its corner. */
    fun chkr(x: Float, y: Float): Float { val on = par(x, y); if (on < 0.5f || whole()) return on; val u = fr(x) - 0.5f; val v = fr(y) - 0.5f; return tileIn(u, v, u, v) }
    fun chkd(x: Float, y: Float): Float { val on = par(x, y); if (on < 0.5f || whole()) return on; val u = fr(x) - 0.5f; val v = fr(y) - 0.5f; return tileIn(u, v, (u + v) * 0.7071f, (u - v) * 0.7071f) }
    /** The same for a soft board ([own] = how it is drawn otherwise), whose other tiles are the filled ones. */
    fun chke(x: Float, y: Float, own: Float): Float { if (whole()) return own; if (par(x, y) > 0.5f) return 0f; val u = fr(x) - 0.5f; val v = fr(y) - 0.5f; return tileIn(u, v, u, v) }
    fun chkde(x: Float, y: Float, own: Float): Float { if (whole()) return own; if (par(x, y) > 0.5f) return 0f; val u = fr(x) - 0.5f; val v = fr(y) - 0.5f; return tileIn(u, v, (u + v) * 0.7071f, (u - v) * 0.7071f) }

    /** [dotAt] for a dot in the middle of each cell. */
    fun dotD(x: Float, y: Float, r: Float) = dotAt(fr(x) - 0.5f, fr(y) - 0.5f, r)
    /** Inside the dot of radius [r] in the middle of each cell. */
    fun dotIn(x: Float, y: Float, r: Float) = inside(dotD(x, y, r), r)

    /** The trail [t] on a line [s] from its middle, [hw] wide to each side; [along] = the way along it (one texture per unit). */
    private fun trailOn(t: Look, s: Float, hw: Float, along: Float) = ShapeField.trailAt(t.trail!!, along, s / min(hw * t.wide, 0.5f).coerceAtLeast(1e-3f))
    /** On a line of half width [w], [s] = the distance to its middle, with a sign. */
    fun lineS(s: Float, w: Float, along: Float): Float { val t = trailNow() ?: return line(abs(s), w); return trailOn(t, s, w * 2.5f, along) }
    /** [lineS] for the lines where [u] is a whole number. */
    fun lineC(u: Float, w: Float, along: Float): Float { val t = trailNow() ?: return line(di(u), w); return trailOn(t, fr(u + 0.5f) - 0.5f, w * 2.5f, along) }
    /** A glowing line, falling off by [k]. */
    fun lineG(s: Float, k: Float, along: Float): Float { val t = trailNow() ?: return exp(-abs(s) * k); return trailOn(t, s, 1.6f / k, along) }
    /** Stripes as wide as their gaps, [u] periods in. */
    fun band(u: Float, along: Float): Float { val t = trailNow() ?: return sn(u); return trailOn(t, fr(u + 0.25f) - 0.5f, 0.3f, along) }

    /** Smooth value noise 0..1. */
    fun vn(x: Float, y: Float, s: Int): Float {
        val fx0 = floor(x); val fy0 = floor(y)
        val ix = fx0.toInt(); val iy = fy0.toInt()
        val fx = x - fx0; val fy = y - fy0
        val ux = fx * fx * (3f - 2f * fx); val uy = fy * fy * (3f - 2f * fy)
        val a = h(ix, iy, s); val b = h(ix + 1, iy, s); val c = h(ix, iy + 1, s); val e = h(ix + 1, iy + 1, s)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + e) * ux * uy
    }

    /** Layered noise 0..1 ([oct] layers). */
    fun fbm(x: Float, y: Float, s: Int, oct: Int = 4): Float {
        var sum = 0f; var amp = 0.5f; var f = 1f; var tot = 0f
        for (i in 0 until oct) {
            sum += amp * vn(x * f + i * 17.3f, y * f - i * 9.1f, s + i)
            tot += amp; amp *= 0.5f; f *= 2.03f
        }
        return sum / tot
    }

    /** [fbm] drifting by ([dx], [dy]) per phase, seamless at every whole phase (two drifts crossfaded). */
    fun flow(x: Float, y: Float, p: Float, dx: Float, dy: Float, s: Int, oct: Int = 4): Float {
        val q = fr(p)
        if (q == 0f) return fbm(x, y, s, oct)
        val a = fbm(x + q * dx, y + q * dy, s, oct)
        val b = fbm(x + (q - 1f) * dx, y + (q - 1f) * dy, s, oct)
        val v = (1f - q) * a + q * b
        return cl(0.5f + (v - 0.5f) / sqrt((1f - q) * (1f - q) + q * q))
    }

    /**
     * Cells around moving points ([move]: how far they circle, once per phase): [mode] 0 = distance
     * to the nearest point, 1 = to the cell's edge (second nearest − nearest), 2 = the cell's random id.
     */
    fun vor(x: Float, y: Float, p: Float, s: Int, mode: Int, move: Float = 0.3f): Float {
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        var f1 = 9f; var f2 = 9f; var id = 0f
        for (j in -1..1) for (i in -1..1) {
            val cx = ix + i; val cy = iy + j
            val h1 = h(cx, cy, s); val h2 = h(cx, cy, s + 31)
            val px = cx + 0.5f + (h1 - 0.5f) * 0.5f + move * sin(T * (p + h1))
            val py = cy + 0.5f + (h2 - 0.5f) * 0.5f + move * cos(T * (p + h2))
            val dd = len(x - px, y - py)
            if (dd < f1) { f2 = f1; f1 = dd; id = h(cx, cy, s + 77) } else if (dd < f2) f2 = dd
        }
        return when (mode) { 0 -> f1; 1 -> f2 - f1; else -> id }
    }

    private val vorOut = ThreadLocal.withInitial { FloatArray(3) }

    /** [vor]'s three values in one pass: distance to the nearest point, to the cell's edge, the cell's id (one array per thread, reused). */
    fun vorAll(x: Float, y: Float, p: Float, s: Int, move: Float = 0.3f): FloatArray {
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        var f1 = 9f; var f2 = 9f; var id = 0f
        for (j in -1..1) for (i in -1..1) {
            val cx = ix + i; val cy = iy + j
            val h1 = h(cx, cy, s); val h2 = h(cx, cy, s + 31)
            val px = cx + 0.5f + (h1 - 0.5f) * 0.5f + move * sin(T * (p + h1))
            val py = cy + 0.5f + (h2 - 0.5f) * 0.5f + move * cos(T * (p + h2))
            val dd = len(x - px, y - py)
            if (dd < f1) { f2 = f1; f1 = dd; id = h(cx, cy, s + 77) } else if (dd < f2) f2 = dd
        }
        val o = vorOut.get()!!
        o[0] = f1; o[1] = f2 - f1; o[2] = id
        return o
    }

    private fun md(v: Float, m: Float) = v - floor(v / m) * m

    /** Hexagon grid: 0 at a cell's center … 0.5 at its edge. */
    /** How far out in its hexagon (0.5 at the edges); a picked shape is as big as one of [r]. */
    fun hexM(x: Float, y: Float, r: Float = 0.4f): Float {
        val ax = md(x, 1f) - 0.5f; val ay = md(y, 1.732f) - 0.866f
        val bx = md(x - 0.5f, 1f) - 0.5f; val by = md(y - 0.866f, 1.732f) - 0.866f
        val a = ax * ax + ay * ay < bx * bx + by * by
        val gx = abs(fitX(if (a) ax else bx)); val gy = abs(fitY(if (a) ay else by))
        val f = shapeNow()
        if (f != null) return (if (r == 0.4f) 0.5f else r) + ShapeField.sd(f, fitX(if (a) ax else bx), fitY(if (a) ay else by), r)
        return max(gx * 0.5f + gy * 0.866f, gx)
    }

    /** The random id (0..1) of the hexagon at the point. */
    fun hexId(x: Float, y: Float, s: Int): Float {
        val ax = md(x, 1f) - 0.5f; val ay = md(y, 1.732f) - 0.866f
        val bx = md(x - 0.5f, 1f) - 0.5f; val by = md(y - 0.866f, 1.732f) - 0.866f
        val a = ax * ax + ay * ay < bx * bx + by * by
        val cx = x - (if (a) ax else bx); val cy = y - (if (a) ay else by)
        return h((cx * 2f).roundToInt(), (cy / 0.866f).roundToInt(), s)
    }

    /** Signed distance to a heart (point at 0 / 0, top near y = 1, y up). */
    fun heart(x: Float, y: Float): Float {
        val ax = abs(x)
        if (y + ax > 1f) return len(ax - 0.25f, y - 0.75f) - 0.35355f
        val m = max(ax + y, 0f) * 0.5f
        return sqrt(min(ax * ax + (y - 1f) * (y - 1f), (ax - m) * (ax - m) + (y - m) * (y - m))) * sign(ax - y)
    }

    /** A heart of [size] in a cell ([lx], [ly] from its middle, y down). */
    fun heartIn(lx: Float, ly: Float, size: Float) = if (shaped()) inside(shp(lx, ly, size * 0.5f, 0f, 0f), 0f) else inside(heart(lx / size, -ly / size + 0.5f) * size, 0f)

    /** A star with [n] points, inner radius [inner] (share of the outer one), outer radius [size]. */
    fun starIn(lx: Float, ly: Float, n: Int, inner: Float, size: Float): Float {
        if (shaped()) return inside(shp(lx, ly, size * 0.83f, 0f, 0f), 0f)
        val k = abs(fr((ang(lx, ly) - 0.25f) * n) - 0.5f) * 2f
        return inside(len(lx, ly), size * (inner + (1f - inner) * k * k))
    }

    /** A regular polygon with [n] sides, inner radius [r]. */
    fun polyIn(lx: Float, ly: Float, n: Int, r: Float): Float {
        if (shaped()) return inside(shp(lx, ly, r * 1.1f, 0f, 0f), 0f)
        val a = atan2(ly, lx); val seg = T / n
        return inside(len(lx, ly) * cos(floor(0.5f + a / seg) * seg - a), r)
    }

    /** Distance from a point to the segment a–b. */
    fun segD(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val t = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 1e-6f))
        return len(px - ax - dx * t, py - ay - dy * t)
    }

    /** Metaballs: [n] blobs on looping paths, summed (1 = at a blob's rim). */
    fun blobs(x: Float, y: Float, p: Float, n: Int, size: Float): Float {
        var v = 0f
        for (i in 0 until n) {
            val bx = 1.6f * sin(T * p + i * 2.1f)
            val by = 1.4f * sin(2f * T * p + i * 1.3f)
            val dd = (x - bx) * (x - bx) + (y - by) * (y - by)
            v += size / (dd + 0.01f)
        }
        return v
    }

    // ---- palettes ----------------------------------------------------------------------------------

    private fun mixC(a: Int, b: Int, f: Float): Int {
        if (f <= 0f) return a
        if (f >= 1f) return b
        fun ch(sh: Int): Int { val x = (a ushr sh) and 0xFF; return (x + (((b ushr sh) and 0xFF) - x) * f).roundToInt() }
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun grad(v: Float, c1: Int, c2: Int, c3: Int) = if (v < 0.5f) mixC(c1, c2, v * 2f) else mixC(c2, c3, (v - 0.5f) * 2f)

    /** The color of value [v] (0..1) in palette [pal]; [e] = how soft the edges between colors are. */
    fun color(pal: Int, v: Float, e: Float, c1: Int, c2: Int, c3: Int): Int = when (pal) {
        TWO -> mixC(c1, c2, ss(0.5f - e, 0.5f + e, v))
        THREE -> mixC(mixC(c1, c2, ss(0.3333f - e, 0.3333f + e, v)), c3, ss(0.6667f - e, 0.6667f + e, v))
        GLOW -> { val g = v * v; if (g < 0.6f) mixC(c1, c2, g / 0.6f) else mixC(c2, c3, (g - 0.6f) / 0.4f) }
        CYCLE -> {
            val q = fr(v) * 3f
            when { q < 1f -> mixC(c1, c2, q); q < 2f -> mixC(c2, c3, q - 1f); else -> mixC(c3, c1, q - 2f) }
        }
        STEPS -> {
            val q = v * 4f; val i = floor(q)
            grad((i + ss(0.5f - e * 2f, 0.5f + e * 2f, q - i)) / 4f, c1, c2, c3)
        }
        HUE -> android.graphics.Color.HSVToColor(floatArrayOf(fr(v) * 360f, 0.85f, 1f))
        else -> grad(v, c1, c2, c3)
    }

    /**
     * Style [st] as a [w] × [h] picture: center at ([cx], [cy]) pixels, [unit] pixels = the frame's
     * short side; [t] = loop time 0..1, played [speed] times (negative = backwards).
     */
    fun render(
        st: BgStyle, w: Int, h: Int, cx: Float, cy: Float, unit: Float, t: Float, speed: Int,
        scale: Float, angle: Float, detail: Float, soft: Float, seed: Int, c1: Int, c2: Int, c3: Int,
        shape: Int? = null, trail: Int? = null, wide: Float = 1f, sparks: FloatArray? = null, grid: Grid = Grid.PLAIN,
    ): Bitmap {
        // the same frame again (the loop plays on): kept, not computed again
        val key = "${st.name}|$w|$h|$cx|$cy|$unit|${if (speed == 0) 0f else t}|$speed|$scale|$angle|$detail|$soft|$seed|$c1|$c2|$c3|$shape|$trail|$wide|${sparks?.joinToString()}|$grid"
        frames.get(key)?.let { return it }
        // one color: one pixel, stretched over the frame
        if (st.flat) {
            val v = st.field.v(0f, 0f, t * speed, detail.coerceIn(0f, 1f), seed * 101 + 7)
            val px = intArrayOf(color(st.pal, if (v.isNaN()) 0f else cl(v), 0.03f + soft.coerceIn(0f, 1f) * 0.3f, c1, c2, c3))
            return Bitmap.createBitmap(px, 1, 1, Bitmap.Config.ARGB_8888).also { frames.put(key, it) }
        }
        val px = IntArray(w * h)
        renderInto(px, st, w, h, cx, cy, unit, t, speed, scale, angle, detail, soft, seed, c1, c2, c3, shape, trail, wide, sparks, grid)
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).also { frames.put(key, it) }
    }

    /**
     * Frames already computed (by their settings and time), up to about 256 MB: enough for a whole
     * loop of a few animated backgrounds (about 1 MB a frame), so an edit to the element they are
     * on does not compute them all again. Smaller, a loop played in order would always push out
     * the frame needed next.
     */
    private val frames = object : android.util.LruCache<String, Bitmap>(256 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun renderInto(
        px: IntArray, st: BgStyle, w: Int, h: Int, cx: Float, cy: Float, unit: Float, t: Float, speed: Int,
        scale: Float, angle: Float, detail: Float, soft: Float, seed: Int, c1: Int, c2: Int, c3: Int,
        shape: Int? = null, trail: Int? = null, wide: Float = 1f, sparks: FloatArray? = null, grid: Grid = Grid.PLAIN,
    ) {
        val lk = if (shape == null && trail == null && sparks == null && grid.fitX == 1f && grid.fitY == 1f) null else Look(shape, trail, wide, sparks, grid)
        // cells across the frame's short side: 12 (small) … 1 (large)
        val k = 12f * exp(-2.5f * scale.coerceIn(0f, 1f)) / unit.coerceAtLeast(1f)
        val p = t * speed
        val rad = Math.toRadians(angle.toDouble())
        val ca = cos(rad).toFloat(); val sa = sin(rad).toFloat()
        val e = 0.03f + soft.coerceIn(0f, 1f) * 0.3f
        val d = detail.coerceIn(0f, 1f)
        val z = seed * 101 + 7
        val f = st.field
        // every row on its own: in strips on all cores (the fields keep their scratch per thread)
        Strips.run(h) { j0, j1 -> with(lk) {
            for (j in j0 until j1) {
                val dy = (j + 0.5f - cy) * k
                val row = j * w
                for (i in 0 until w) {
                    val dx = (i + 0.5f - cx) * k
                    val v = f.v((dx * ca + dy * sa) / grid.x, (-dx * sa + dy * ca) / grid.y, p, d, z)
                    px[row + i] = color(st.pal, if (v.isNaN()) 0f else cl(v), e, c1, c2, c3)
                }
            }
        } }
    }

    init {
        cat = 0; stripes()
        cat = 1; dots()
        cat = 2; grids()
        cat = 3; rays()
        cat = 4; waves()
        cat = 5; clouds()
        cat = 6; cells()
        cat = 7; shapes()
        cat = 8; retro()
        cat = 9; space()
        check(list.size == BASICS) { "Background variations moved: saved documents would change" }
        cat = 10; basics()
        // the later ones (BgStylesMore.kt, BgStylesExtra.kt)
        moreStyles()
        extraStyles()
        BgNew.add()
    }

    /** The Background element's former patterns (in [com.subspace.stickerlab.data.Pattern]'s order, from [BASICS]). */
    private fun basics() {
        flat("Solid", GRAD, 0xFFFFD43B, 0xFFFF4D8D, W) { _, _, _, _, _ -> 0f }
        s("Rainbow", HUE, 0xFFFF595E, 0xFFFFCA3A, 0xFF1982C4) { x, y, p, d, z -> fr(x * 0.25f + p) }
        s("Stripes", TWO, 0xFFFFD43B, 0xFFFF4D8D, W) { x, y, p, d, z -> band(x * 0.5f + p + 0.25f, y * 0.5f) }
        s("Rays", TWO, 0xFFFFD43B, 0xFFFF922B, W) { x, y, p, d, z -> sn(ang(x, y) * (4 + (d * 16f).roundToInt()) + p) }
        s("Checker", TWO, 0xFFFFD43B, 0xFFFF4D8D, W) { x, y, p, d, z ->
            chke(x + p, y + p, cl(0.5f + 4f * sin(3.1415927f * (x + p)) * sin(3.1415927f * (y + p))))
        }
        s("Dots", TWO, 0xFFFFD43B, 0xFFFF4D8D, W) { x, y, p, d, z -> dotIn(x + p, y, 0.15f + 0.25f * d) }
        flat("Flash", GRAD, 0xFFFFD43B, 0xFFFF4D8D, W) { _, _, p, _, _ -> 0.5f * ss(0f, 1f, 0.5f - 0.5f * cos(T * p)) }
    }

    // ---- the variations ----------------------------------------------------------------------------

    private fun stripes() {
        s("Candy stripes", TWO, W, 0xFFFF4D6D, W) { x, y, p, d, z -> band((x + y) * 0.7f + p, (x - y) * 0.7f) }
        s("Pinstripes", TWO, 0xFF1B2A49, 0xFFE8EEF7, W) { x, y, p, d, z -> lineC(x * 1.5f + p, 0.02f + 0.08f * d, y) }
        s("Wavy stripes", TWO, 0xFF2EC4B6, W, W) { x, y, p, d, z -> band(x + (0.15f + 0.35f * d) * sin(T * (y * 0.4f + p)), y) }
        s("Zigzag", TWO, 0xFFFFD43B, 0xFF222222, W) { x, y, p, d, z -> band(y * 1.2f + (0.3f + 0.6f * d) * tri(x) + p, x) }
        s("Chevron", THREE, 0xFF0B3D91, W, 0xFFE63946) { x, y, p, d, z -> fr(y * 0.6f + abs(fr(x * 0.5f) - 0.5f) * (0.6f + d) + p) }
        s("Barber pole", THREE, 0xFFE63946, W, 0xFF1D4ED8) { x, y, p, d, z -> fr((x + y) * 0.35f + p) }
        s("Gradient stripes", GRAD, 0xFF7B2FF7, 0xFFF107A3, 0xFFFFC300) { x, y, p, d, z -> fr(x * 0.5f + p) }
        s("Twisted stripes", TWO, 0xFF00B4D8, 0xFF03045E, W) { x, y, p, d, z ->
            val q = len(x, y) * (0.1f + 0.4f * d) * T + T * p
            sn(x * cos(q) - y * sin(q))
        }
        s("Scanlines", TWO, 0xFF101418, 0xFF3A4A5A, W) { x, y, p, d, z -> cl(tri(y * 3f + p) + (d - 0.5f)) }
        s("Plaid", THREE, 0xFF8B1E3F, 0xFF1F2A44, 0xFFF2D0A4) { x, y, p, d, z -> (sn(x * 0.8f + p) + sn(y * 0.8f)) * 0.5f }
        s("Tartan", STEPS, 0xFF0B3B24, 0xFFB22222, 0xFFF3E9D2) { x, y, p, d, z ->
            (tri(x * 1.2f + p) + tri(y * 1.2f) + 0.6f * line(di(x * 4f + 4f * p), 0.06f) + 0.6f * line(di(y * 4f), 0.06f)) / 3.2f
        }
        s("Rainbow stripes", CYCLE, 0xFFFF595E, 0xFFFFCA3A, 0xFF1982C4) { x, y, p, d, z -> fr(x * 0.4f + p) }
        s("Neon lines", GLOW, 0xFF0A0A1A, 0xFFFF2BD6, W) { x, y, p, d, z -> lineG(fr(x * 0.7f + p) - 0.5f, 14f - 8f * d, y) }
        s("Ribbon waves", THREE, 0xFF264653, 0xFF2A9D8F, 0xFFE9C46A) { x, y, p, d, z -> fr(y * 0.4f + 0.35f * sin(T * (x * 0.25f + p))) }
        s("Corduroy", GRAD, 0xFF4A2C17, 0xFF8B5A2B, 0xFFC68B59) { x, y, p, d, z -> 0.7f * tri(x * 3f + p) + 0.3f * flow(x * 3f, y * 0.5f, p, 0f, 2f, z, 3) }
        s("Ticker tape", TWO, 0xFF111111, 0xFF00F5D4, W) { x, y, p, d, z ->
            val r = floor(y * 2f).toInt(); val hh = h(r, 3, z)
            val n = (1 + (hh * 3f).toInt()) * (if (hh > 0.5f) 1 else -1)
            sn(x * (0.6f + hh) + n * p)
        }
        s("Cross hatch", TWO, 0xFFF5F0E1, 0xFF2B2B2B, W) { x, y, p, d, z ->
            val w = 0.03f + 0.07f * d
            max(lineC(x + y + p, w, x - y), lineC(x - y, w, x + y + p))
        }
        s("Sound bars", TWO, 0xFF0D1B2A, 0xFF3DDC97, W) { x, y, p, d, z ->
            val c = floor(x * 1.5f).toInt(); val hh = h(c, 5, z)
            val ht = 0.3f + 1.6f * sn(hh + p * (1 + (h(c, 6, z) * 3f).toInt()))
            inside(abs(y), ht) * (1f - ss(0.35f, 0.42f, abs(fr(x * 1.5f) - 0.5f)))
        }
        s("Weave", THREE, 0xFF3B2F2F, 0xFFC9A66B, 0xFFEDE0C8) { x, y, p, d, z ->
            val xx = x * 2f + 2f * p
            if (((floor(xx).toInt() + floor(y * 2f).toInt()) and 1) == 0) 0.1f + 0.5f * tri(y * 2f) else 0.5f + 0.5f * tri(xx)
        }
        s("Speed streaks", GLOW, 0xFF0B132B, 0xFF5BC0EB, W) { x, y, p, d, z ->
            val r = floor(y * 4f).toInt(); val hh = h(r, 9, z); val n = 1 + (hh * 3f).toInt()
            fr(x * 0.3f + hh * 7f - n * p).pow(6) * lineS(fr(y * 4f) - 0.5f, 0.25f, n * p - x * 0.3f - hh * 7f)
        }
    }

    private fun dots() {
        s("Polka dots", TWO, 0xFFFF8FAB, W, W) { x, y, p, d, z -> dotIn(x + p, y, 0.12f + 0.25f * d) }
        s("Offset dots", TWO, 0xFF1D3557, 0xFFF1FAEE, W) { x, y, p, d, z ->
            dotIn(x + 0.5f * (floor(y).toInt() and 1) + p, y, 0.1f + 0.25f * d)
        }
        s("Halftone fade", TWO, W, 0xFF111111, W) { x, y, p, d, z -> dotIn(x * 2f, y * 2f, 0.05f + 0.5f * sn(x * 0.12f + y * 0.05f + p)) }
        s("Bubbles", GLOW, 0xFF023E8A, 0xFF48CAE4, W) { x, y, p, d, z ->
            val ix = floor(x).toInt(); val iy0 = floor(y).toInt()
            var v = 0f
            for (j in 0..1) {
                val iy = iy0 + j
                val hh = h(ix, iy, z); val q = fr(p + hh)
                val r = (0.1f + 0.2f * h(ix, iy, z + 3)) * sin(q * 3.1416f)
                val bx = ix + 0.5f + 0.15f * sin(T * (2f * p + hh)); val by = iy + 1f - 1.6f * q
                val dd = dotAt(x - bx, y - by, r)
                v = max(v, exp(-abs(dd - r) * 30f) + 0.6f * exp(-len(x - bx + r * 0.4f, y - by + r * 0.4f) * 25f))
            }
            v
        }
        s("Ring dots", TWO, 0xFF2B2D42, 0xFFEF233C, W) { x, y, p, d, z -> line(abs(dotD(x + p, y, 0.28f) - 0.28f), 0.03f + 0.06f * d) }
        s("Pulse dots", TWO, 0xFF14213D, 0xFFFCA311, W) { x, y, p, d, z -> dotIn(x, y, 0.06f + 0.34f * sn(p + cellH(x, y, z))) }
        s("Confetti dots", CYCLE, W, 0xFFFF006E, 0xFF3A86FF) { x, y, p, d, z ->
            val xx = x * 1.5f; val yy = y * 1.5f; val hh = cellH(xx, yy, z)
            dotIn(xx, yy, 0.15f + 0.2f * hh) * (0.2f + 0.75f * fr(hh + p))
        }
        s("Concentric rings", TWO, 0xFF000000, W, W) { x, y, p, d, z -> band(len(x, y) * 1.2f - p, ang(x, y) * 8f) }
        s("Target", THREE, W, 0xFFE63946, 0xFF1D3557) { x, y, p, d, z -> fr(len(x, y) * 0.6f - p) }
        s("Ripples", GRAD, 0xFF03045E, 0xFF0096C7, 0xFFCAF0F8) { x, y, p, d, z ->
            val r = len(x, y)
            0.55f + (sn(r * 1.5f - p * 2f) - 0.5f) * exp(-r * 0.25f)
        }
        s("Interference", GRAD, 0xFF10002B, 0xFF7B2CBF, 0xFFE0AAFF) { x, y, p, d, z ->
            (sn(len(x - 1.2f, y) * 1.5f - p) + sn(len(x + 1.2f, y) * 1.5f - p)) * 0.5f
        }
        s("Moiré rings", TWO, W, 0xFF000000, W) { x, y, p, d, z ->
            val o = 0.8f * sin(T * p)
            (sn(len(x - o, y) * 2.5f) + sn(len(x + o, y) * 2.5f)) * 0.5f
        }
        s("Glow grid dots", GLOW, 0xFF0B0C10, 0xFF66FCF1, W) { x, y, p, d, z ->
            exp(-dotD(x, y, 0.2f) * (12f - 8f * d)) * (0.55f + 0.45f * sn(p + cellH(x, y, z)))
        }
        s("Scallops", THREE, 0xFF0F4C5C, 0xFF5F0F40, 0xFFE36414) { x, y, p, d, z ->
            val yy = y * 1.4f + 2f * p; val row = floor(yy)
            val xx = x + 0.5f * (row.toInt() and 1)
            fr(len(xx - floor(xx) - 0.5f, yy - row) * 1.6f)
        }
        s("Spheres", GRAD, 0xFF1B1B3A, 0xFF693668, 0xFFFFD6E0) { x, y, p, d, z ->
            val k = cl(1f - dotD(x + p, y, 0.2f) * 2.4f)
            if (k <= 0f) 0f else sqrt(k) * (0.6f + 0.4f * cl(1f - len(fr(x + p) - 0.38f, fr(y) - 0.38f) * 3f))
        }
        s("Snowfall", GLOW, 0xFF1C2541, 0xFFB8C0FF, W) { x, y, p, d, z ->
            var v = 0f
            for (l in 0..1) {
                val sc = 1.5f + l; val xx = x * sc; val yy = y * sc
                val ix = floor(xx).toInt(); val iy0 = floor(yy).toInt()
                for (j in -1..0) {
                    val iy = iy0 + j
                    val hh = h(ix, iy, z + l); val q = fr(p * (1 + l) + hh)
                    val fx = ix + 0.2f + 0.6f * h(ix, iy, z + 13 + l) + 0.1f * sin(T * (p + hh))
                    val fy = iy + 0.5f + 1.2f * q
                    v = max(v, exp(-dotAt(xx - fx, yy - fy, 0.12f) * (18f + 10f * l)) * sin(q * 3.1416f))
                }
            }
            v
        }
        s("Spotlights", GLOW, 0xFF120136, 0xFFFF61D2, 0xFFFFF5FD) { x, y, p, d, z ->
            var v = 0f
            for (i in 0..2) {
                val a = T * (p + i / 3f)
                val dd = len(x - 1.4f * cos(a + i), y - sin(2f * a + i))
                v += exp(-dd * dd * (0.8f + d))
            }
            v
        }
        s("Lava lamp", TWO, 0xFF3C096C, 0xFFFF9E00, W) { x, y, p, d, z -> blobs(x, y, p, 5, 0.15f + 0.15f * d) * 0.5f }
        s("Dotted circles", TWO, 0xFF22223B, 0xFFF2E9E4, W) { x, y, p, d, z ->
            val rr = len(x, y) * 1.3f; val ring = floor(rr)
            val n = max(1f, round(T * (ring + 0.5f)))
            val dir = if ((ring.toInt() and 1) == 0) 1f else -1f
            val dd = dotAt(fr(rr) - 0.5f, (fr(ang(x, y) * n + p * dir) - 0.5f) * T * (ring + 0.5f) / n, 0.18f + 0.15f * d)
            inside(dd, 0.18f + 0.15f * d)
        }
        s("Bokeh", GLOW, 0xFF0D0221, 0xFFF72585, 0xFFFFE5EC) { x, y, p, d, z ->
            var v = 0f
            for (l in 0..1) {
                val sc = 0.7f + 0.6f * l; val xx = x * sc; val yy = y * sc
                val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
                val hh = h(ix, iy, z + 5 + l)
                val r = 0.12f + 0.2f * h(ix, iy, z + l)
                val dd = dotAt(fr(xx) - 0.5f - 0.12f * sin(T * (p + hh)), fr(yy) - 0.5f - 0.12f * cos(T * (p + hh)), r)
                v = max(v, ss(r, r - 0.04f, dd) * (0.3f + 0.7f * sn(p + hh)))
            }
            v
        }
    }

    private fun grids() {
        s("Checkerboard", TWO, 0xFF000000, W, W) { x, y, p, d, z -> chkr(x + p, y + p) }
        s("Soft checker", GRAD, 0xFFFFC8DD, W, 0xFFBDE0FE) { x, y, p, d, z -> 0.5f + 0.5f * sin(T * (x * 0.5f + p)) * sin(T * y * 0.5f) }
        s("Grid lines", TWO, 0xFF0F172A, 0xFF38BDF8, W) { x, y, p, d, z -> max(lineC(x + p, 0.02f + 0.06f * d, y), lineC(y, 0.02f + 0.06f * d, x + p)) }
        s("Blueprint", THREE, 0xFF0A3D91, 0xFF4F7CC4, 0xFFE6F0FF) { x, y, p, d, z ->
            max(0.5f * max(lineC(x * 4f + 4f * p, 0.04f, y * 4f), lineC(y * 4f, 0.04f, x * 4f + 4f * p)), max(lineC(x + p, 0.02f, y), lineC(y, 0.02f, x + p)))
        }
        s("Tiles", THREE, 0xFF2B2B2B, 0xFFE9E3D5, 0xFFC9BBA2) { x, y, p, d, z ->
            val inT = inside(boxM(fr(x) - 0.5f, fr(y) - 0.5f, 0.44f - 0.12f * d), 0.44f - 0.12f * d)
            inT * (if (fr(cellH(x, y, z) + p) > 0.5f) 0.5f else 1f)
        }
        s("Bricks", TWO, 0xFFDDD5C7, 0xFFA23E2A, W) { x, y, p, d, z ->
            val yy = y * 2f
            val xx = x + 0.5f * (floor(yy).toInt() and 1) + p
            1f - line(min(di(xx), di(yy) * 0.5f), 0.02f + 0.04f * d)
        }
        s("Hexagons", TWO, 0xFF1A1A2E, 0xFFE94560, W) { x, y, p, d, z -> (0.4f - 0.15f * d).let { r -> inside(hexM(x + p, y, r), r) } }
        s("Honeycomb glow", GLOW, 0xFF1B1300, 0xFFFFB703, 0xFFFFF3C4) { x, y, p, d, z -> exp(-abs(0.5f - hexM(x + p, y)) * (16f - 10f * d)) }
        s("Hex mosaic", CYCLE, 0xFF06D6A0, 0xFF118AB2, 0xFFEF476F) { x, y, p, d, z -> fr(hexId(x, y, z) + p) * inside(hexM(x, y), 0.46f) }
        s("Triangles", THREE, 0xFF003049, 0xFFF77F00, 0xFFFCBF49) { x, y, p, d, z ->
            val u = x - y * 0.57735f; val w = y * 1.1547f
            val up = if (fr(u) + fr(w) > 1f) 1 else 0
            fr(h(floor(u).toInt() * 2 + up, floor(w).toInt(), z) + p)
        }
        s("Diamonds", TWO, 0xFF6A040F, 0xFFFFBA08, W) { x, y, p, d, z -> inside(diaM(fr(x + p) - 0.5f, fr(y) - 0.5f, 0.3f + 0.15f * d), 0.3f + 0.15f * d) }
        s("Harlequin", THREE, 0xFF240046, 0xFFFFD60A, 0xFFE63946) { x, y, p, d, z ->
            val u = (x + y) * 0.7071f + 2f * p; val w = (x - y) * 0.7071f
            val ln = max(lineC(u, 0.025f, w), lineC(w, 0.025f, u))
            chkd(u, w) * (1f - ln) + 0.5f * ln
        }
        s("Basketweave", TWO, 0xFF7F5539, 0xFFEDE0D4, W) { x, y, p, d, z ->
            val xx = x + 4f * p
            if (par(xx * 0.5f, y * 0.5f) > 0.5f) sn(xx * 3f) else sn(y * 3f)
        }
        s("Pixel noise", STEPS, 0xFF2D00F7, 0xFF8900F2, 0xFFF20089) { x, y, p, d, z -> fr(cellH(x * 3f, y * 3f, z) + p) }
        s("Quilt", THREE, 0xFF9C6644, 0xFFEDE0D4, 0xFFB08968) { x, y, p, d, z ->
            val flip = fr(cellH(x, y, z) + p) > 0.5f
            val upper = (fr(x) > fr(y)) != flip
            max(if (upper) 1f else 0f, 0.5f * line(min(di(x), di(y)), 0.02f))
        }
        s("Truchet arcs", TWO, 0xFF0B090A, 0xFFF5F3F4, W) { x, y, p, d, z ->
            var fx = fr(x); val fy = fr(y)
            if (fr(cellH(x, y, z) + p) > 0.5f) fx = 1f - fx
            max(lineS(len(fx, fy) - 0.5f, 0.04f + 0.08f * d, ang(fx, fy) * 4f), lineS(len(1f - fx, 1f - fy) - 0.5f, 0.04f + 0.08f * d, ang(1f - fx, 1f - fy) * 4f))
        }
        s("Truchet maze", TWO, 0xFF14213D, 0xFFE5E5E5, W) { x, y, p, d, z ->
            val xx = x * 1.5f; val yy = y * 1.5f
            val fx = fr(xx); val fy = fr(yy)
            val dd = if (fr(cellH(xx, yy, z) + p) > 0.5f) fx - fy else fx + fy - 1f
            lineS(dd * 0.7071f, 0.04f + 0.08f * d, fx)
        }
        s("Circuit board", THREE, 0xFF003B2B, 0xFF1FAB89, 0xFFC7F9CC) { x, y, p, d, z ->
            val xx = x * 1.5f; val yy = y * 1.5f
            val fx = fr(xx); val fy = fr(yy); val hh = cellH(xx, yy, z)
            val dd = if (hh > 0.5f) fx - fy else fx + fy - 1f
            val tr = lineS(dd * 0.7071f, 0.04f, fx)
            val pad = if (hh > 0.75f) inside(dotAt(fx - 0.5f, fy - 0.5f, 0.12f), 0.12f) else 0f
            max(tr * (0.5f + 0.5f * ss(0.85f, 0.95f, sn(hh - p))), pad)
        }
        s("Mosaic", CYCLE, 0xFF8338EC, 0xFFFF006E, 0xFFFFBE0B) { x, y, p, d, z ->
            val o = vorAll(x, y, p, z, 0.1f)
            if (o[1] < 0.06f) 0f else 0.15f + 0.8f * o[2]
        }
        s("Waffle", GRAD, 0xFF6F4518, 0xFFC08552, 0xFFF3D5B5) { x, y, p, d, z -> max(tri(x * 1.5f + p), tri(y * 1.5f)) }
    }

    private fun rays() {
        s("Sunburst", TWO, 0xFFFFB703, 0xFFFB8500, W) { x, y, p, d, z -> sn(ang(x, y) * (6 + (d * 20f).toInt()) + p) }
        s("Soft rays", GRAD, 0xFF5E60CE, 0xFF64DFDF, W) { x, y, p, d, z -> sn(ang(x, y) * (6 + (d * 16f).toInt()) + p) * cl(1.2f - len(x, y) * 0.25f) }
        s("Spiral", TWO, 0xFF240046, 0xFFFF9E00, W) { x, y, p, d, z -> sn(ang(x, y) * (2 + (d * 6f).toInt()) + len(x, y) * 0.6f - p) }
        s("Hypno spiral", TWO, 0xFF000000, W, W) { x, y, p, d, z -> sn(ang(x, y) + len(x, y) * 1.2f - 2f * p) }
        s("Spiral arms", GLOW, 0xFF03071E, 0xFF9D4EDD, W) { x, y, p, d, z ->
            val r = len(x, y)
            sn(ang(x, y) * 2f + ln(r + 0.1f) * 1.2f - p) * exp(-r * 0.45f) * 1.2f + exp(-r * 2.5f)
        }
        s("Vortex", GRAD, 0xFF001219, 0xFF0A9396, 0xFFE9D8A6) { x, y, p, d, z -> sn(ang(x, y) * 6f + 2.5f / (len(x, y) + 0.4f) + p) }
        s("Checker tunnel", TWO, 0xFF000000, W, W) { x, y, p, d, z -> chkr(2f / (len(x, y) + 0.05f) + 2f * p, ang(x, y) * 16f) }
        s("Warp tunnel", GLOW, 0xFF000814, 0xFF00B4D8, W) { x, y, p, d, z ->
            val r = len(x, y) + 0.02f
            val hh = h(floor(ang(x, y) * 64f).toInt(), 1, z)
            fr(1.5f / r + hh * 5f - p * (1 + (hh * 2f).toInt())).pow(8) * cl(r)
        }
        s("Wobbly rays", TWO, 0xFFF72585, 0xFF4CC9F0, W) { x, y, p, d, z -> sn(ang(x, y) * 12f + 0.25f * sin(T * (len(x, y) * 0.5f - p))) }
        s("Pinwheel", THREE, 0xFFEF476F, 0xFFFFD166, 0xFF06D6A0) { x, y, p, d, z -> fr(ang(x, y) * (3 + (d * 6f).toInt()) + len(x, y) * 0.25f + p) }
        s("Color fan", CYCLE, 0xFFFF595E, 0xFF8AC926, 0xFF6A4C93) { x, y, p, d, z -> fr(ang(x, y) * (2 + (d * 6f).toInt()) + p) }
        s("Kaleido flower", TWO, 0xFF3D0066, 0xFFFFC8DD, W) { x, y, p, d, z ->
            val aa = abs(fr(ang(x, y) * (6 + (d * 6f).toInt())) - 0.5f)
            sn(len(x, y) * 0.9f + aa * 1.5f - p)
        }
        s("Rose curve", GLOW, 0xFF10002B, 0xFFE0AAFF, W) { x, y, p, d, z ->
            val rc = 2.2f * abs(cos((2 + (d * 5f).toInt()) * atan2(y, x) + T * p))
            exp(-abs(len(x, y) - rc) * 5f)
        }
        s("Op-art rings", TWO, 0xFF000000, W, W) { x, y, p, d, z -> sn(len(x, y) * 1.5f + 0.3f * sin(T * (ang(x, y) * 6f + p))) }
        s("Radar", GLOW, 0xFF001B0E, 0xFF2DC653, 0xFFB7EFC5) { x, y, p, d, z ->
            max(fr(ang(x, y) - p).pow(10), 0.45f * lineC(len(x, y) * 1.2f, 0.02f, ang(x, y) * 8f))
        }
        s("Clock face", TWO, 0xFF1B263B, 0xFFE0E1DD, W) { x, y, p, d, z ->
            val r = len(x, y)
            val spoke = line(abs(fr(ang(x, y) * 12f) - 0.5f) * r * 0.5236f, 0.03f) * (if (r > 0.6f) 1f else 0f)
            max(spoke, lineC(r * 0.8f + p, 0.02f, ang(x, y) * 12f))
        }
        s("Sunbeams", GRAD, 0xFF003566, 0xFFFFC300, W) { x, y, p, d, z ->
            val yy = y + 3f; val a = ang(x, yy)
            sn(a * 40f + p + 0.3f * sin(T * (a * 7f - p))) * cl(1.3f - len(x, yy) * 0.2f)
        }
        s("Spiral stripes", THREE, 0xFF1D3557, 0xFFE63946, 0xFFF1FAEE) { x, y, p, d, z -> fr(ang(x, y) * 3f + len(x, y) * 0.4f - p) }
        s("Twirl checker", TWO, 0xFF000000, W, W) { x, y, p, d, z ->
            val q = len(x, y) * (0.2f + 0.5f * d) + T * p
            val c = cos(q); val sq = sin(q)
            chkr(x * c - y * sq, x * sq + y * c)
        }
        s("Ripple rays", GRAD, 0xFF370617, 0xFFDC2F02, 0xFFFFBA08) { x, y, p, d, z -> (sn(ang(x, y) * 10f + p) + sn(len(x, y) - p)) * 0.5f }
    }

    private fun waves() {
        s("Ocean waves", THREE, 0xFF03045E, 0xFF0077B6, 0xFF90E0EF) { x, y, p, d, z ->
            fr(y * 0.5f + 0.25f * sin(T * (x * 0.35f + p)) + 0.1f * sin(T * (x * 0.9f - 2f * p)))
        }
        s("Sine lines", TWO, 0xFF0D1B2A, 0xFFFFD166, W) { x, y, p, d, z ->
            lineC(y * 0.8f + (0.2f + 0.4f * d) * sin(T * (x * 0.35f + p)), 0.03f + 0.04f * d, x)
        }
        s("Liquid", GRAD, 0xFF240046, 0xFF7B2CBF, 0xFF5EF38C) { x, y, p, d, z ->
            val q = flow(x * 0.4f, y * 0.4f, p, 1f, 0.5f, z, 3)
            flow(x * 0.4f + q * (1f + 2f * d), y * 0.4f + q, p, -0.5f, 1f, z + 5, 3)
        }
        s("Silk", GRAD, 0xFF590D22, 0xFFC9184A, 0xFFFFCCD5) { x, y, p, d, z ->
            sn(x * 0.4f + 0.6f * sin(T * (y * 0.25f + p)) + 0.3f * sin(T * (x * 0.2f - p)))
        }
        s("Aurora curtains", GLOW, 0xFF020024, 0xFF00F5A0, 0xFFE0FFF4) { x, y, p, d, z ->
            val band = cl(1f - abs(y + 0.6f * sin(T * (x * 0.12f + p))) * 0.55f)
            band * (0.4f + 0.6f * sn(x * 0.8f + 2f * flow(x * 0.3f, 0f, p, 1f, 0f, z, 3)))
        }
        s("Plasma", CYCLE, 0xFFFF0080, 0xFF7928CA, 0xFF00DFD8) { x, y, p, d, z ->
            0.5f + (sin(x * 1.3f + T * p) + sin(y * 1.7f - T * p) + sin((x + y) * 0.9f + T * p) + sin(len(x, y) * 1.5f - T * p)) * 0.125f
        }
        s("Lava flow", THREE, 0xFF370617, 0xFFE85D04, 0xFFFFBA08) { x, y, p, d, z -> con(flow(x * 0.5f, y * 0.5f, p, 0f, -1f, z, 4), 1.8f) }
        s("Marble", GRAD, 0xFF2B2D42, 0xFFEDF2F4, W) { x, y, p, d, z -> sn(x * 0.3f + flow(x * 0.5f, y * 0.5f, p, 0.5f, 0.5f, z, 5) * (1.5f + 2f * d)) }
        s("Wavy checker", TWO, 0xFF3A0CA3, 0xFFF72585, W) { x, y, p, d, z ->
            chkr(x + 0.3f * sin(T * (y * 0.5f + p)), y + 0.3f * sin(T * (x * 0.5f + p)))
        }
        s("Caustics", GLOW, 0xFF023047, 0xFF219EBC, 0xFFE0FBFC) { x, y, p, d, z -> exp(-vor(x, y, p, z, 1) * (10f - 5f * d)) }
        s("Flow lines", TWO, 0xFF101010, 0xFFF0F0F0, W) { x, y, p, d, z -> line(di(flow(x * 0.4f, y * 0.4f, p, 1f, 0f, z, 3) * 8f), 0.06f) }
        s("Topography", THREE, 0xFF606C38, 0xFFDDA15E, 0xFFFEFAE0) { x, y, p, d, z -> fr(flow(x * 0.3f, y * 0.3f, p, 0.5f, 0f, z, 4) * 5f) }
        s("Heat waves", GRAD, 0xFF9D0208, 0xFFF48C06, 0xFFFFE8D6) { x, y, p, d, z ->
            sn(y * 0.5f + 0.25f * sin(T * (x * 0.6f + p)) + 0.12f * sin(T * (x * 1.7f - 2f * p)))
        }
        s("Dunes", GRAD, 0xFF7F4F24, 0xFFD4A373, 0xFFFAEDCD) { x, y, p, d, z ->
            sn(y * 0.7f + 0.5f * sin(T * x * 0.2f) + 0.15f * fbm(x * 0.5f, y * 0.5f, z, 3) + p)
        }
        s("Ribbons", CYCLE, 0xFFF94144, 0xFF90BE6D, 0xFF577590) { x, y, p, d, z -> fr(y * 0.25f + 0.4f * sin(T * (x * 0.25f + p))) }
        s("Smoke", GRAD, 0xFF0B0B0B, 0xFF6C757D, 0xFFF8F9FA) { x, y, p, d, z ->
            val v = flow(x * 0.5f, y * 0.5f, p, 0.3f, 1.5f, z, 5)
            v * v * 1.4f
        }
        s("Crossing waves", TWO, 0xFF001D3D, 0xFFFFC300, W) { x, y, p, d, z ->
            val s1 = 0.3f * sin(T * (x * 0.3f + p))
            max(lineC(y * 0.7f + s1, 0.03f, x), lineC(y * 0.7f - s1, 0.03f, x))
        }
        s("Jelly", GRAD, 0xFF5A189A, 0xFFE0AAFF, W) { x, y, p, d, z ->
            sn(len(x, y) * 0.8f + flow(x * 0.5f, y * 0.5f, p, 0.5f, 0.5f, z, 3) * 1.5f - p)
        }
        s("Tide", THREE, 0xFFE9C46A, 0xFF2A9D8F, 0xFFF1FAEE) { x, y, p, d, z ->
            fr(y * 0.4f + 0.2f * sin(T * (x * 0.3f + p)) + 0.5f * sn(p))
        }
        s("Wind", GLOW, 0xFF0B132B, 0xFF6FFFE9, W) { x, y, p, d, z -> tri(y * 2f + flow(x * 0.2f, y * 0.4f, p, 2f, 0f, z, 3) * 3f).pow(8) }
    }

    private fun clouds() {
        s("Clouds", GRAD, 0xFF4EA8DE, 0xFFADE8F4, W) { x, y, p, d, z -> con(flow(x * 0.4f, y * 0.4f, p, 1f, 0f, z, 5), 1.6f) }
        s("Puffy clouds", TWO, 0xFF48CAE4, W, W) { x, y, p, d, z -> con(flow(x * 0.35f, y * 0.35f, p, 1f, 0f, z, 5), 1.6f) + (d - 0.5f) * 0.4f }
        s("Fog", GRAD, 0xFF495057, 0xFFADB5BD, 0xFFE9ECEF) { x, y, p, d, z -> flow(x * 0.25f, y * 0.25f, p, 0.5f, 0.1f, z, 3) }
        s("TV static", STEPS, 0xFF000000, 0xFF808080, W) { x, y, p, d, z -> h(floor(x * 12f).toInt(), floor(y * 12f).toInt(), z + floor(fr(p) * 15f).toInt()) }
        s("Camouflage", THREE, 0xFF4B5320, 0xFF8A9A5B, 0xFF3B2F2F) { x, y, p, d, z -> con(flow(x * 0.4f, y * 0.4f, p, 0.3f, 0.3f, z, 3), 2.2f) }
        s("Watercolor", GRAD, 0xFFFFAFCC, 0xFFCDB4DB, 0xFFA2D2FF) { x, y, p, d, z ->
            val v = flow(x * 0.3f, y * 0.3f, p, 0.4f, 0.2f, z, 4)
            con(v + 0.25f * (1f - abs(fr(v * 4f) - 0.5f) * 2f) - 0.1f, 1.4f)
        }
        s("Paper grain", GRAD, 0xFFE9E3D5, 0xFFF5F0E6, W) { x, y, p, d, z -> 0.5f + (fbm(x * 6f, y * 6f, z, 3) - 0.5f) * 0.8f + 0.1f * (sn(p) - 0.5f) }
        s("Grunge", STEPS, 0xFF1B1B1B, 0xFF5C5C5C, 0xFFD9D9D9) { x, y, p, d, z ->
            con(flow(x, y, p, 0.2f, 0f, z, 5) * 0.7f + 0.3f * fbm(x * 8f, y * 8f, z + 3, 2), 2f)
        }
        s("Starry noise", GLOW, 0xFF03071E, 0xFF6A4C93, W) { x, y, p, d, z ->
            val hh = cellH(x * 6f, y * 6f, z)
            val st = if (hh > 0.95f) exp(-dotD(x * 6f, y * 6f) * 10f) * sn(hh * 37f + p) else 0f
            max(st, 0.6f * con(flow(x * 0.3f, y * 0.3f, p, 0.3f, 0f, z, 3), 1.5f))
        }
        s("Nebula", GLOW, 0xFF0B0033, 0xFFE0218A, 0xFFFFE5F1) { x, y, p, d, z ->
            val a = flow(x * 0.3f, y * 0.3f, p, 0.4f, 0.2f, z, 5)
            a * a * 1.6f * (0.6f + 0.6f * fbm(x * 0.8f, y * 0.8f, z + 9, 3))
        }
        s("Electric", GLOW, 0xFF03001C, 0xFF5D5FEF, 0xFFE0E7FF) { x, y, p, d, z ->
            (1f - abs(flow(x * 0.5f, y * 0.5f, p, 1.5f, 0.5f, z, 4) * 2f - 1f)).pow(6 + (d * 10f).toInt())
        }
        s("Wood grain", GRAD, 0xFF5C3D2E, 0xFF8B5E3C, 0xFFD4A373) { x, y, p, d, z -> sn(x * 0.6f + fbm(x * 0.3f, y * 2f, z, 4) * 3f + p) }
        s("Stone", STEPS, 0xFF495057, 0xFF868E96, 0xFFCED4DA) { x, y, p, d, z ->
            vor(x * 0.8f, y * 0.8f, 0f, z, 1) * 1.5f + (fbm(x * 3f, y * 3f, z, 3) - 0.5f) * 0.6f
        }
        s("Sand ripples", GRAD, 0xFFC9A66B, 0xFFE6C88F, 0xFFF7E6C4) { x, y, p, d, z ->
            sn(y * 2f + fbm(x * 0.6f, y * 0.6f, z, 3) * 2f + p) * 0.8f + h(floor(x * 30f).toInt(), floor(y * 30f).toInt(), z) * 0.2f
        }
        s("Rust", THREE, 0xFF6F1D1B, 0xFFBB9457, 0xFF432818) { x, y, p, d, z -> con(fbm(x * 1.2f, y * 1.2f, z, 6) + 0.15f * (sn(p) - 0.5f), 2.5f) }
        s("Cotton candy", CYCLE, 0xFFFFC8DD, 0xFFBDE0FE, 0xFFCDB4DB) { x, y, p, d, z -> flow(x * 0.3f, y * 0.3f, p, 0.5f, 0.5f, z, 3) * 1.5f }
        s("Ink blots", TWO, W, 0xFF111111, W) { x, y, p, d, z -> con(fbm(x * 0.5f, y * 0.5f, z, 4), 2f) + (sn(p) - 0.5f) * 0.4f + (d - 0.5f) * 0.4f }
        s("Dust", GLOW, 0xFF1A1423, 0xFF8E7DBE, 0xFFF1E3F3) { x, y, p, d, z ->
            // each mote drifts through its own cell and is faded where it comes in again (the next cell's is another one)
            val xx = x * 3f; val yy = y * 3f
            val ph = fr(p + cellH(xx, yy, z + 5))
            val mote = if (cellH(xx, yy, z) > 0.7f) exp(-dotD(xx + ph, yy, 0.2f) * 14f) * cl(1.4f * abs(cos(ph * T / 2f))) else 0f
            max(mote, 0.3f * fbm(x * 0.5f, y * 0.5f, z, 2))
        }
        s("Frost", GRAD, 0xFF0B2545, 0xFF8DA9C4, 0xFFEEF4ED) { x, y, p, d, z -> (1f - abs(fbm(x * 1.5f, y * 1.5f, z, 5) * 2f - 1f)).pow(3) + 0.08f * sn(p) }
        s("Glitch blocks", STEPS, 0xFF000000, 0xFFFF0055, 0xFF00FFEE) { x, y, p, d, z ->
            val row = floor(y * 3f).toInt(); val ti = floor(fr(p) * 8f).toInt()
            val xx = x + (h(row, ti, z) - 0.5f) * 2f
            if (h(row, ti, z + 1) > 0.6f) h(floor(xx * 2f).toInt(), row, z + ti) else 0.1f
        }
    }

    private fun cells() {
        s("Cells", GRAD, 0xFF0B3954, 0xFF087E8B, 0xFFBFD7EA) { x, y, p, d, z -> vor(x, y, p, z, 0) * 1.4f }
        s("Cell walls", TWO, 0xFF1B4332, 0xFF95D5B2, W) { x, y, p, d, z -> 1f - line(vor(x, y, p, z, 1), 0.03f + 0.08f * d) }
        s("Stained glass", CYCLE, 0xFF1B1B1B, 0xFFFFBA08, 0xFF3F88C5) { x, y, p, d, z ->
            val o = vorAll(x, y, 0f, z)
            if (o[1] < 0.07f) 0f else fr(o[2] + p)
        }
        s("Foam", GRAD, 0xFFCAF0F8, 0xFF90E0EF, W) { x, y, p, d, z -> sqrt(cl(vor(x * 1.5f, y * 1.5f, p, z, 0) * 1.6f)) }
        s("Giraffe", TWO, 0xFFF4E1C1, 0xFF8B4513, W) { x, y, p, d, z -> 1f - line(vor(x, y, p, z, 1, 0.05f), 0.08f + 0.08f * d) }
        s("Leopard", THREE, 0xFFE9C46A, 0xFFB5651D, 0xFF2B1B0E) { x, y, p, d, z ->
            val f = vor(x * 1.2f, y * 1.2f, p, z, 0, 0.08f)
            if (f < 0.16f) 0.5f else if (f < 0.3f + 0.1f * fbm(x * 3f, y * 3f, z, 2)) 1f else 0f
        }
        s("Cracked earth", TWO, 0xFF2B1D14, 0xFFB08968, W) { x, y, p, d, z ->
            1f - line(vor(x + fbm(x * 2f, y * 2f, z, 2) * 0.3f, y, 0f, z, 1), 0.03f + 0.03f * d) + 0.05f * sn(p)
        }
        s("Reptile", THREE, 0xFF283618, 0xFF606C38, 0xFFDDA15E) { x, y, p, d, z ->
            val o = vorAll(x * 1.5f, y * 1.5f, 0f, z)
            if (o[1] < 0.08f) 0f else 0.4f + 0.6f * (1f - o[0]) * (0.7f + 0.3f * sn(p + o[2]))
        }
        s("Cobblestone", THREE, 0xFF3D405B, 0xFF81B29A, 0xFFF2CC8F) { x, y, p, d, z ->
            val e = vor(x, y, 0f, z, 1)
            if (e < 0.06f + 0.06f * d) 0f else 0.45f + 0.5f * cl(e * 1.5f) + 0.04f * sn(p)
        }
        s("Honey drops", GLOW, 0xFF3D2200, 0xFFFFA200, 0xFFFFF3B0) { x, y, p, d, z -> (1f - cl(vor(x, y, p, z, 0) * 1.5f)).pow(3) }
        s("Coral", TWO, 0xFFFF6F59, 0xFF254441, W) { x, y, p, d, z -> line(abs(flow(x * 0.6f, y * 0.6f, p, 0.3f, 0.3f, z, 4) - 0.5f), 0.03f + 0.05f * d) }
        s("Brain maze", TWO, 0xFFFFB4A2, 0xFF6D2E46, W) { x, y, p, d, z -> sn(flow(x * 0.5f, y * 0.5f, p, 0.3f, 0f, z, 3) * 9f) }
        s("Zebra", TWO, W, 0xFF111111, W) { x, y, p, d, z -> sn(x * 0.7f + fbm(x * 0.4f, y * 0.4f, z, 4) * 3f + p) }
        s("Tiger", THREE, 0xFFF77F00, 0xFFFCBF49, 0xFF1B1B1B) { x, y, p, d, z ->
            if (sn(y * 0.9f + fbm(x * 0.5f, y * 0.5f, z, 4) * 2.5f + p) > 0.8f) 1f else 0.2f + 0.3f * fbm(x, y, z + 2, 2)
        }
        s("Moss", GRAD, 0xFF132A13, 0xFF4F772D, 0xFF90A955) { x, y, p, d, z ->
            fbm(x * 3f, y * 3f, z, 5) * 0.7f + (1f - cl(vor(x * 2f, y * 2f, 0f, z, 0) * 1.5f)) * 0.4f + 0.05f * sn(p)
        }
        s("Lichen", THREE, 0xFF5F6F52, 0xFFA9B388, 0xFFFEFAE0) { x, y, p, d, z ->
            con(fbm(x * 1.5f, y * 1.5f, z, 4) + (0.4f - cl(vor(x * 2f, y * 2f, p, z, 0, 0.1f))) * 0.6f, 2f)
        }
        s("Veins", GLOW, 0xFF2D0A0A, 0xFFD62828, 0xFFFFD6D6) { x, y, p, d, z -> (1f - abs(flow(x * 0.8f, y * 0.8f, p, 0.5f, 0.2f, z, 4) * 2f - 1f)).pow(10) }
        s("Dragon scales", THREE, 0xFF081C15, 0xFF2D6A4F, 0xFF95D5B2) { x, y, p, d, z ->
            val yy = y * 1.6f + 2f * p; val row = floor(yy)
            val xx = x * 1.2f + 0.5f * (row.toInt() and 1)
            1f - len(fr(xx) - 0.5f, yy - row) * 1.1f
        }
        s("Pebbles", THREE, 0xFF6B705C, 0xFFA5A58D, 0xFFFFE8D6) { x, y, p, d, z ->
            val o = vorAll(x * 1.3f, y * 1.3f, 0f, z)
            if (o[1] < 0.12f) 0f else 0.4f + 0.55f * cl(1f - o[0]) + 0.04f * sn(p)
        }
        s("Mycelium", GLOW, 0xFF0D0D0D, 0xFF9D8189, 0xFFFFE5D9) { x, y, p, d, z ->
            exp(-vor(x * 1.2f, y * 1.2f, p, z, 1, 0.15f) * 25f) * (0.6f + 0.4f * fbm(x * 2f, y * 2f, z, 2))
        }
    }

    private fun shapes() {
        s("Hearts", TWO, 0xFFFFE5EC, 0xFFFF4D6D, W) { x, y, p, d, z -> heartIn(fitX(fr(x + p) - 0.5f), fitY(fr(y) - 0.5f), 0.5f + 0.3f * d) }
        s("Floating hearts", TWO, 0xFFFFC2D1, 0xFFE5383B, W) { x, y, p, d, z ->
            val xx = x * 0.8f; val yy = y * 0.8f; val hh = cellH(xx, yy, z); val q = fr(p + hh)
            val size = (0.25f + 0.15f * h(floor(xx).toInt(), floor(yy).toInt(), z + 4)) * sin(q * 3.1416f)
            if (size < 0.02f) 0f else heartIn(fitX(fr(xx) - 0.5f + 0.1f * sin(T * (2f * p + hh))), fitY(fr(yy) - 0.5f - 0.25f + 0.5f * q), size)
        }
        s("Stars", TWO, 0xFF14213D, 0xFFFCA311, W) { x, y, p, d, z -> starIn(fitX(fr(x + p) - 0.5f), fitY(fr(y) - 0.5f), 5, 0.45f, 0.3f + 0.15f * d) }
        s("Twinkling stars", GLOW, 0xFF0B0C2A, 0xFFFFD60A, W) { x, y, p, d, z ->
            starIn(fitX(fr(x) - 0.5f), fitY(fr(y) - 0.5f), 4, 0.25f, 0.1f + 0.3f * sn(p + cellH(x, y, z)))
        }
        s("Spinning stars", TWO, 0xFF3C096C, 0xFFFF9E00, W) { x, y, p, d, z ->
            val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val q = T * p * (if (par(x, y) > 0.5f) 1f else -1f)
            starIn(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 5, 0.45f, 0.35f)
        }
        s("Triangles pop", TWO, 0xFF006D77, 0xFFFFDDD2, W) { x, y, p, d, z ->
            val hh = cellH(x, y, z); val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val q = T * (p + hh) / 3f
            polyIn(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 3, 0.12f + 0.12f * sn(p + hh))
        }
        s("Hex outlines", TWO, 0xFF1D3557, 0xFFA8DADC, W) { x, y, p, d, z ->
            val lx = fitX(fr(x + p) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val a = atan2(ly, lx); val seg = T / 6f
            line(abs(shp(lx, ly, 0.28f, 0.3f, len(lx, ly) * cos(floor(0.5f + a / seg) * seg - a)) - 0.3f), 0.02f + 0.04f * d)
        }
        s("Plus signs", TWO, W, 0xFF4361EE, W) { x, y, p, d, z ->
            val ux = fitX(fr(x + p) - 0.5f); val uy = fitY(fr(y) - 0.5f); val lx = abs(ux); val ly = abs(uy)
            inside(shp(ux, uy, 0.2f + 0.12f * d, 0f, max(min(lx, ly) - (0.06f + 0.06f * d), max(lx, ly) - 0.3f)), 0f)
        }
        s("Crosses", TWO, 0xFF2B2D42, 0xFFEF233C, W) { x, y, p, d, z ->
            val u = fitX(fr(x + p) - 0.5f); val v = fitY(fr(y) - 0.5f)
            val a = abs(u + v) * 0.7071f; val b = abs(u - v) * 0.7071f
            inside(shp(u, v, 0.2f + 0.12f * d, 0f, max(min(a, b) - (0.04f + 0.05f * d), max(abs(u), abs(v)) - 0.28f)), 0f)
        }
        s("Diamond sparkle", GLOW, 0xFF10002B, 0xFF7B2CBF, W) { x, y, p, d, z ->
            exp(-max(diaM(fr(x) - 0.5f, fr(y) - 0.5f, 0.15f), 0f) * 8f) * (0.4f + 0.6f * sn(p + cellH(x, y, z)))
        }
        s("Moons", TWO, 0xFF03045E, 0xFFFFE066, W) { x, y, p, d, z ->
            val lx = fitX(fr(x + p) - 0.5f); val ly = fitY(fr(y) - 0.5f); val r = 0.22f + 0.1f * d
            min(inside(shp(lx, ly, r, r, len(lx, ly)), r), 1f - bare() * inside(len(lx - r * 0.5f, ly - r * 0.25f), r * 0.85f))
        }
        s("Flowers", THREE, 0xFFD8F3DC, 0xFFFF8FAB, 0xFFFFD60A) { x, y, p, d, z ->
            val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f); val r = len(lx, ly)
            val a = atan2(ly, lx) + T * (p + cellH(x, y, z)) / 5f
            if (r < 0.08f * bare()) 1f else inside(shp(lx, ly, 0.3f, 0.2f + 0.15f * abs(cos(2.5f * a)), r), 0.2f + 0.15f * abs(cos(2.5f * a))) * 0.5f
        }
        s("Smileys", THREE, 0xFF4CC9F0, 0xFFFFD60A, 0xFF1B1B1B) { x, y, p, d, z ->
            val lx = fitX(fr(x + p) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val face = inside(shp(lx, ly, 0.32f, 0.32f, len(lx, ly)), 0.32f)
            val eye = max(inside(len(lx - 0.11f, ly + 0.08f), 0.045f), inside(len(lx + 0.11f, ly + 0.08f), 0.045f))
            val mouth = if (ly > 0.02f) line(abs(len(lx, ly + 0.02f) - 0.17f), 0.022f) else 0f
            max(face * 0.5f, max(eye, mouth) * face)
        }
        s("Spinning squares", TWO, 0xFFF8F9FA, 0xFF7209B7, W) { x, y, p, d, z ->
            val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val q = T * p / 4f * (if (par(x, y) > 0.5f) 1f else -1f)
            inside(shp(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 0.2f + 0.12f * d, 0.18f + 0.12f * d, max(abs(lx * cos(q) - ly * sin(q)), abs(lx * sin(q) + ly * cos(q)))), 0.18f + 0.12f * d)
        }
        s("Rings", TWO, 0xFF0B090A, 0xFFF5CB5C, W) { x, y, p, d, z -> line(abs(dotD(x, y, 0.1f + 0.25f * sn(p + cellH(x, y, z))) - (0.1f + 0.25f * sn(p + cellH(x, y, z)))), 0.03f) }
        s("Clovers", TWO, 0xFFE9F5DB, 0xFF2D6A4F, W) { x, y, p, d, z ->
            inside(shp(fitX(fr(x + p) - 0.5f), fitY(fr(y) - 0.5f), 0.2f + 0.08f * d, 0.11f + 0.05f * d, len(abs(fitX(fr(x + p) - 0.5f)) - 0.1f, abs(fitY(fr(y) - 0.5f)) - 0.1f)), 0.11f + 0.05f * d)
        }
        s("Arrows", TWO, 0xFF023047, 0xFFFFB703, W) { x, y, p, d, z ->
            val lx = fitX(fr(x * 1.2f + p) - 0.5f); val ly = fitY(fr(y * 1.2f) - 0.5f)
            bare() * line(abs(lx + abs(ly) * 0.9f), 0.06f + 0.04f * d) * (if (abs(ly) < 0.3f) 1f else 0f) + (1f - bare()) * inside(shp(lx, ly, 0.2f + 0.12f * d, 0f, 0f), 0f)
        }
        s("Raindrops", TWO, 0xFF22223B, 0xFF9AD1D4, W) { x, y, p, d, z ->
            val yy = y - 2f * p
            val lx = fitX(fr(x + 0.5f * (floor(yy).toInt() and 1)) - 0.5f); val ly = fitY(fr(yy) - 0.5f)
            inside(shp(lx, ly, 0.2f + 0.06f * d, 0.13f + 0.05f * d, if (ly >= 0f) len(lx, ly) else abs(lx) - ly * 0.4f), 0.13f + 0.05f * d)
        }
        s("Sparkles", GLOW, 0xFF0D1321, 0xFF748CAB, 0xFFF0EBD8) { x, y, p, d, z ->
            val hh = cellH(x, y, z)
            val lx = abs(fr(x) - 0.5f + (hh - 0.5f) * 0.3f); val ly = abs(fr(y) - 0.5f)
            (exp(-len(lx, ly) * 10f) + exp(-lx * 40f - ly * 6f) + exp(-ly * 40f - lx * 6f)) * sn(p * 2f + hh)
        }
        s("Mixed shapes", CYCLE, 0xFFFF595E, 0xFFFFCA3A, 0xFF1982C4) { x, y, p, d, z ->
            val hh = cellH(x, y, z)
            val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
            val m = when ((hh * 4f).toInt()) {
                0 -> inside(shp(lx, ly, 0.25f, 0.25f, len(lx, ly)), 0.25f)
                1 -> inside(shp(lx, ly, 0.2f, 0.2f, max(abs(lx), abs(ly))), 0.2f)
                2 -> starIn(lx, ly, 5, 0.45f, 0.3f)
                else -> heartIn(lx, ly, 0.55f)
            }
            m * (0.2f + 0.75f * fr(hh * 7f + p))
        }
    }

    private fun retro() {
        s("Synth sun", THREE, 0xFF2B0B3F, 0xFFFF2E88, 0xFFFFD319) { x, y, p, d, z ->
            val sun = inside(len(x, y + 0.3f), 1.6f)
            val cut = if (y > 0f) ss(y * 0.25f, y * 0.25f + 0.05f, sn(y * 2f - p)) else 1f
            sun * cut * (0.4f + 0.6f * cl(0.5f - y * 0.3f))
        }
        s("Retro grid", GLOW, 0xFF14001F, 0xFFFF00C8, W) { x, y, p, d, z ->
            if (y <= 0.05f) 0.6f * exp(y * 1.5f)
            else {
                val zz = 1.5f / y; val w = 0.03f + 0.01f * zz
                max(max(lineC(x * zz * 0.5f, w, zz * 0.5f + p), lineC(zz * 0.5f + p, w, x * zz * 0.5f)) * cl(y), 0.6f * exp(-y * 3f))
            }
        }
        s("Comic burst", THREE, 0xFFFFE066, 0xFFFF6B6B, 0xFF1B1B1B) { x, y, p, d, z ->
            val ray = ss(0.45f, 0.55f, sn(ang(x, y) * 14f + p))
            val dots = dotIn(x * 3f, y * 3f, 0.12f + 0.25f * cl(1f - len(x, y) * 0.3f))
            max(ray * 0.5f, dots * 0.9f * (1f - ray))
        }
        s("Pop art dots", TWO, 0xFF00B4D8, 0xFFFF006E, W) { x, y, p, d, z -> dotIn(x * 2f + 2f * p, y * 2f, 0.08f + 0.35f * cl(1f - len(x, y) * 0.3f)) }
        s("Vaporwave", GRAD, 0xFF2D00F7, 0xFFFF71CE, 0xFF01CDFE) { x, y, p, d, z ->
            if (y < 0f) 0.6f + y * 0.2f
            else { val zz = 1.2f / (y + 0.05f); 0.3f + 0.7f * max(lineC(x * zz * 0.4f, 0.05f, zz * 0.4f + p), lineC(zz * 0.4f + p, 0.05f, x * zz * 0.4f)) }
        }
        s("Memphis squiggles", CYCLE, W, 0xFFFF6392, 0xFF5AA9E6) { x, y, p, d, z ->
            val xx = x * 1.2f; val yy = y * 1.2f; val hh = cellH(xx, yy, z)
            val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f; val q = hh * T
            val u = lx * cos(q) - ly * sin(q); val v = lx * sin(q) + ly * cos(q)
            line(abs(v - 0.08f * sin(u * 25f + T * p)), 0.035f) * (if (abs(u) < 0.3f) 1f else 0f) * (0.3f + 0.6f * fr(hh * 5f))
        }
        s("80s zigzag", THREE, 0xFF1B1B3A, 0xFF00F5D4, 0xFFF15BB5) { x, y, p, d, z -> fr(y * 0.5f + tri(x * 0.8f + p) * 0.5f) }
        s("Op-art bulge", TWO, 0xFF000000, W, W) { x, y, p, d, z ->
            val k = 1f / (1f + (x * x + y * y) * (0.08f + 0.2f * d * sn(p)))
            par(x * k * 2f, y * k * 2f)
        }
        s("Disco", GLOW, 0xFF10002B, 0xFFC77DFF, W) { x, y, p, d, z ->
            val xx = x * 2f
            exp(-dotD(xx, y * 2f, 0.2f) * 10f) * sn(p * 2f + cellH(xx, y * 2f, z))
        }
        s("Groovy", CYCLE, 0xFFF77F00, 0xFFD62828, 0xFFFCBF49) { x, y, p, d, z -> fr(len(x, y) * 0.5f + 0.25f * sin(T * (ang(x, y) * 5f + p))) }
        s("Tie-dye", CYCLE, 0xFF7400B8, 0xFF48BFE3, 0xFF80FFDB) { x, y, p, d, z ->
            fr(ang(x, y) * 2f + len(x, y) * 0.35f + 0.3f * fbm(x * 0.8f, y * 0.8f, z, 3) - p)
        }
        s("8-bit sky", STEPS, 0xFF5C94FC, 0xFF9CC4FF, W) { x, y, p, d, z ->
            val px = floor(x * 4f) / 4f; val py = floor(y * 4f) / 4f
            cl(0.3f - py * 0.08f) + (if (flow(px * 0.4f, py * 0.8f, p, 1f, 0f, z, 3) > 0.62f) 1f else 0f)
        }
        s("Arcade stars", STEPS, 0xFF000000, 0xFF4D4D4D, W) { x, y, p, d, z ->
            val ix = floor(x * 6f).toInt(); val iy = floor(y * 6f).toInt()
            if (h(ix, iy, z) > 0.93f) (if (fr(h(ix, iy, z + 1) + p) > 0.3f) 1f else 0.5f) else 0f
        }
        s("Retro lava", CYCLE, 0xFFFF5400, 0xFFFFBD00, 0xFF390099) { x, y, p, d, z -> blobs(x, y, p, 6, 0.2f) * 0.25f }
        s("Sunset stripes", THREE, 0xFFFFBE0B, 0xFFFB5607, 0xFF8338EC) { x, y, p, d, z -> fr(y * 0.25f + 0.5f + 0.05f * sin(T * (x * 0.2f + p))) }
        s("Pop rays", CYCLE, 0xFFFF006E, 0xFFFFBE0B, 0xFF3A86FF) { x, y, p, d, z ->
            (Math.floorMod(floor(ang(x, y) * 12f + 3f * p).toInt(), 3)) / 3f + 0.1667f
        }
        s("Color bars", CYCLE, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF) { x, y, p, d, z -> floor(fr(x * 0.3f + p) * 6f) / 6f }
        s("Comic star", TWO, 0xFF00BBF9, 0xFFFEE440, W) { x, y, p, d, z ->
            starIn(fitX(x * 0.25f), fitY(y * 0.25f), 12 + (d * 8f).toInt(), 0.6f + 0.1f * sin(T * p), 0.6f)
        }
        s("Neon sweep", GLOW, 0xFF0A001A, 0xFF00F0FF, W) { x, y, p, d, z ->
            max(exp(-di(y * 0.5f - p) * 20f), 0.25f * exp(-abs(fr(y * 2f) - 0.5f) * 30f))
        }
        s("Kaleidoscope", CYCLE, 0xFFF72585, 0xFF4CC9F0, 0xFFFFD60A) { x, y, p, d, z ->
            val n = 6 + 2 * (d * 3f).toInt()
            val fa = abs(fr(ang(x, y) * n) - 0.5f) * T / n
            val r = len(x, y); val u = r * cos(fa); val v = r * sin(fa)
            fr(0.5f + 0.25f * (sin(u * 2f + T * p) + sin(v * 3f - T * p)))
        }
    }

    private fun space() {
        s("Starfield", GLOW, 0xFF000000, 0xFF8EA8FF, W) { x, y, p, d, z ->
            var v = 0f
            for (l in 0..2) {
                val sc = 2f + l * 1.5f; val xx = x * sc; val yy = y * sc
                val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
                val hh = h(ix, iy, z + l)
                val ox = 0.2f + 0.6f * hh + 0.08f * sin(T * (p + hh)); val oy = 0.2f + 0.6f * h(ix, iy, z + 10 + l) + 0.08f * cos(T * (p + hh))
                v = max(v, exp(-len(fr(xx) - ox, fr(yy) - oy) * (25f + l * 10f)) * (0.5f + 0.5f * sn(p + hh * 3f)))
            }
            v
        }
        s("Warp speed", GLOW, 0xFF000010, 0xFF7DF9FF, W) { x, y, p, d, z ->
            val r = len(x, y) + 0.01f; val a = ang(x, y)
            val hh = h(floor(a * 90f).toInt(), 1, z)
            val q = fr(ln(r) * 0.8f + hh * 3f - p * (1 + (hh * 2f).toInt()))
            q.pow(12) * lineS(fr(a * 90f) - 0.5f, 0.25f, -q) * cl(r * 0.6f)
        }
        s("Nebula clouds", GRAD, 0xFF03045E, 0xFF7209B7, 0xFFF72585) { x, y, p, d, z ->
            val a = flow(x * 0.35f, y * 0.35f, p, 0.3f, 0.1f, z, 5)
            a * a * 1.8f
        }
        s("Milky way", GLOW, 0xFF020014, 0xFF8E9AAF, 0xFFFFF1E6) { x, y, p, d, z ->
            val band = exp(-abs(y * 0.7f + x * 0.35f) * 0.8f) * flow(x * 0.5f, y * 0.5f, p, 0.4f, 0f, z, 4)
            val st = if (cellH(x * 8f, y * 8f, z + 3) > 0.95f) exp(-dotD(x * 8f, y * 8f) * 10f) else 0f
            max(band * 1.3f, st)
        }
        s("Planet rings", THREE, 0xFF0B0B1E, 0xFFE09F3E, 0xFFFFF3B0) { x, y, p, d, z ->
            val ry = len(x, y * 3.2f)
            val ring = line(abs(ry - 2.1f), 0.25f) * (0.6f + 0.4f * sn(ry * 4f - p))
            if (inside(len(x, y), 1.1f) > 0.5f) { if (y > 0f && ring > 0.5f) 1f else 0.4f + 0.2f * cl(1f - len(x + 0.4f, y + 0.4f) * 0.6f) } else ring
        }
        s("Light beams", GLOW, 0xFF000814, 0xFFFFC300, W) { x, y, p, d, z ->
            var v = 0f
            for (i in 0..2) {
                val th = T * p / 2f + i * T / 6f
                v += exp(-abs(x * sin(th) - y * cos(th)) * (3f - 2f * d)) * 0.5f
            }
            v
        }
        s("Glow orbs", GLOW, 0xFF03071E, 0xFFFF5D8F, 0xFFFFF0F3) { x, y, p, d, z ->
            var v = 0f
            for (i in 0..5) {
                val hh = h(i, 2, z)
                val bx = 2.2f * sin(T * (p + hh) + i); val by = 1.6f * cos(T * (2f * p + hh * 2f) + i * 2f)
                v += exp(-dotAt(x - bx, y - by, 0.5f) * (2.5f - d)) * 0.5f
            }
            v
        }
        s("Lens flare", GLOW, 0xFF000000, 0xFFFFB703, W) { x, y, p, d, z ->
            val lx = 1.5f * cos(T * p); val ly = -1f + 0.4f * sin(T * p)
            var v = exp(-len(x - lx, y - ly) * 2f)
            for (i in 1..4) {
                val k = 1f - i * 0.45f
                v += 0.35f * inside(len(x - lx * k, y - ly * k), 0.15f + 0.1f * i) * (1f - 0.15f * i)
            }
            v
        }
        s("Polar glow", GLOW, 0xFF000F1A, 0xFF38F9D7, 0xFFE0FFF9) { x, y, p, d, z ->
            val yy = y + 1.2f
            val band = exp(-abs(yy + 0.5f * sin(T * (x * 0.15f + p)) + (flow(x * 0.3f, 0.5f, p, 1f, 0f, z, 3) - 0.5f) * 2f) * 1.2f)
            band * (0.6f + 0.4f * sn(x * 1.2f + p))
        }
        s("Sparkle field", GLOW, 0xFF0D1B2A, 0xFF415A77, 0xFFE0E1DD) { x, y, p, d, z ->
            val xx = x * 2f; val yy = y * 2f; val hh = cellH(xx, yy, z)
            if (hh < 0.6f) 0.15f * fbm(x, y, z, 2)
            else {
                val lx = abs(fr(xx) - 0.3f - 0.4f * h(floor(xx).toInt(), floor(yy).toInt(), z + 5)); val ly = abs(fr(yy) - 0.5f)
                (exp(-lx * 40f - ly * 5f) + exp(-ly * 40f - lx * 5f)) * sn(p + hh * 5f).pow(3)
            }
        }
        s("God rays", GRAD, 0xFF001233, 0xFF33415C, 0xFFFFE8A3) { x, y, p, d, z ->
            val xx = x + 2.5f; val yy = y + 2.5f; val a = ang(xx, yy)
            sn(a * 30f + 0.4f * sin(T * (a * 5f + p))) * 0.6f + 0.4f - len(xx, yy) * 0.08f
        }
        s("Neon grid", GLOW, 0xFF05001A, 0xFFB517FF, W) { x, y, p, d, z ->
            exp(-min(di(x), di(y)) * (18f - 10f * d)) * (0.6f + 0.4f * sn(p + (floor(x) + floor(y)) * 0.13f))
        }
        s("Hyperspace", GLOW, 0xFF000000, 0xFF4361EE, W) { x, y, p, d, z ->
            val r = len(x, y) + 0.05f
            max(lineC(1.5f / r + 2f * p, 0.06f, ang(x, y) * 16f) * cl(r), lineS(fr(ang(x, y) * 16f) - 0.5f, 0.04f, 1.5f / r + 2f * p) * cl(r * 0.8f))
        }
        s("Black hole", GRAD, 0xFF000000, 0xFFFF7B00, 0xFFFFF3B0) { x, y, p, d, z ->
            val r = len(x, y)
            if (r < 0.7f) 0f else sn(ang(x, y) * 3f + 2f / r - p) * exp(-(r - 0.7f) * 0.7f) * 1.3f
        }
        s("Comet shower", GLOW, 0xFF03045E, 0xFF00B4D8, W) { x, y, p, d, z ->
            val u = (x + y) * 0.7071f; val w = (x - y) * 0.7071f
            val hh = h(floor(w * 2f).toInt(), 7, z)
            val q = fr(u * 0.25f + hh * 5f - p * (1 + (hh * 2f).toInt()))
            q.pow(16) * lineS(fr(w * 2f) - 0.5f, 0.08f + 0.3f * q.pow(8), -q)
        }
        s("Moonlight", GRAD, 0xFF0B1D51, 0xFF725CAD, 0xFFFFF8E7) { x, y, p, d, z ->
            val dd = len(x - 1.2f, y + 1f)
            if (dd < 0.7f) 1f else 0.45f * exp(-(dd - 0.7f) * 0.6f) + 0.1f * sn(p + fbm(x * 0.3f, y * 0.3f, z, 2))
        }
        s("Fireflies", GLOW, 0xFF081C15, 0xFF95D5B2, 0xFFFFFFB0) { x, y, p, d, z ->
            var v = 0f
            for (l in 0..1) {
                val xx = x * (1f + l * 0.5f); val yy = y * (1f + l * 0.5f); val hh = cellH(xx, yy, z + l)
                val ox = 0.5f + 0.3f * sin(T * (p + hh)); val oy = 0.5f + 0.3f * cos(T * (p + hh * 2f))
                v = max(v, exp(-dotAt(fr(xx) - ox, fr(yy) - oy, 0.12f) * 14f) * sn(p * 2f + hh * 4f))
            }
            v
        }
        s("Constellations", GLOW, 0xFF000814, 0xFF4F6D7A, W) { x, y, p, d, z ->
            val ix = floor(x).toInt(); val iy = floor(y).toInt()
            var v = 0f
            for (j in -1..1) for (i in -1..1) {
                val ci = ix + i; val cj = iy + j
                val ax = ci + 0.2f + 0.6f * h(ci, cj, z); val ay = cj + 0.2f + 0.6f * h(ci, cj, z + 1)
                v = max(v, exp(-dotAt(x - ax, y - ay, 0.1f) * 18f) * (0.6f + 0.4f * sn(p + h(ci, cj, z + 2))))
                if (h(ci, cj, z + 3) > 0.5f) {
                    val bx = ci + 1.2f + 0.6f * h(ci + 1, cj, z); val by = cj + 0.2f + 0.6f * h(ci + 1, cj, z + 1)
                    v = max(v, 0.45f * line(segD(x, y, ax, ay, bx, by), 0.012f))
                }
            }
            v
        }
        s("Prism light", CYCLE, 0xFFFF0054, 0xFF00F5D4, 0xFF9B5DE5) { x, y, p, d, z -> fr((x - y) * 0.15f + p + 0.05f * sin(T * (x * 0.3f + p))) }
        s("Sunrise", GRAD, 0xFF14213D, 0xFFFCA311, 0xFFFFF3B0) { x, y, p, d, z ->
            val r = len(x, y - 3f)
            1.1f - r * 0.22f + 0.05f * sn(r * 0.8f - p)
        }
    }
}
