package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ShapePicks
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Shape pattern and Line pattern: backgrounds put together from settings instead of one drawing each. Both have the same places
 * (a grid of cells), the same ways to move, grow, turn and color what stands in them; Line pattern joins the places with lines.
 * The variants of the add menu (data/variants/PatternVariants.kt) are picked from the settings.
 *
 * Seamless: a grid that travels goes on by whole cells per loop ([Places.d] of them), and what is random about a cell repeats
 * after as many cells ([Places.same]), so at the end every cell stands where one like it stood at the start.
 */

private const val SQUARE = 0
private const val BRICK = 1
private const val HONEY = 2
private const val DIAMOND = 3
private const val RINGS = 4
private const val SPIRAL = 5
private const val SCATTER = 6

private const val DRIFT = 1
private const val FALL = 2
private const val RISE = 3
private const val SLANT = 4
private const val SWAY = 5
private const val BOUNCE = 6
private const val ORBIT = 7
private const val WAVE = 8
private const val SWAP = 9

private const val L_ROWS = 0
private const val L_COLUMNS = 1
private const val L_BOTH = 2
private const val L_DIAGONALS = 3
private const val L_ZIGZAG = 4
private const val L_TRIANGLES = 5
private const val L_HONEYCOMB = 6
private const val L_NEAR = 7
private const val L_RANDOM = 8
private const val L_PATH = 9
private const val L_CENTER = 10
private const val L_CIRCUIT = 11

/** The turn from one place of a sunflower's spiral to the next. */
private const val GOLDEN = 2.3999632f

private val GRIDS = arrayOf("Square", "Brick", "Honeycomb", "Diamond", "Rings", "Spiral", "Scattered")
private val MOVES = arrayOf("Still", "Drift sideways", "Fall", "Rise", "Drift slanted", "Sway", "Bounce", "Go in circles", "Wave", "Swap places")
private val OWN_SHAPES = arrayOf(
    "Circle", "Heart", "Star", "Flower", "Square", "Triangle", "Diamond", "Hexagon", "Plus", "Moon", "Drop", "Ring", "Cloud", "Cat", "Bear", "Bunny", "Ghost", "Paw", "Sparkle",
)
/** So many of them are offered as shapes; the rest is in the particles' shapes (the variants still use their own ones). */
private const val BASIC = 6
private val COLORS = arrayOf("One color", "Two in turn", "Three in turn", "Any of three", "Row by row", "Gradient", "Rainbow", "Color wave", "Twinkling")

/** One place of the grid: which it is, where it is now, and what stands there. */
private class Spot(val i: Int, val j: Int, val x: Float, val y: Float, val idA: Int, val idB: Int, val late: Float, val dx: Float, val dy: Float,
    /** Where it is at rest. */
    val bx: Float, val by: Float)

private class Edge(val a: Spot, val b: Spot, val more: Float) {
    /** How long it is at rest: how many waves and dashes fit it must not change while it moves. */
    val rest = hypot(b.bx - a.bx, b.by - a.by)
}

private val shapePaths = java.util.concurrent.ConcurrentHashMap<Int, Path>()

/** The outline of [OWN_SHAPES] number [k], or of the picked shape of value [k] ([ParamPick]), at radius 1. */
private fun shapePath(k: Int): Path = ParamPick.of(k.toFloat())?.let { OwnShape.outline(it) } ?: shapePaths.getOrPut(k) {
    val p = Path()
    fun poly(n: Int, turn: Float, r: Float = 1f) { for (q in 0 until n) { val a = turn + TAU * q / n; if (q == 0) p.moveTo(cos(a) * r, sin(a) * r) else p.lineTo(cos(a) * r, sin(a) * r) }; p.close() }
    fun with(op: Path.Op = Path.Op.UNION, make: Path.() -> Unit) { p.op(Path().apply(make), op) }
    val cw = Path.Direction.CW; val up = -PIF / 2f
    when (k) {
        1 -> Shapes.heart(p, 0f, 0f, 1f)
        2 -> Shapes.star(p, 0f, 0f, 1f, inner = 0.5f)
        3 -> { for (q in 0 until 5) { val a = up + TAU * q / 5; with { addCircle(cos(a) * 0.55f, sin(a) * 0.55f, 0.42f, cw) } }; with { addCircle(0f, 0f, 0.4f, cw) } }
        4 -> p.addRoundRect(-0.85f, -0.85f, 0.85f, 0.85f, 0.18f, 0.18f, cw)
        5 -> poly(3, up)
        6 -> { p.moveTo(0f, -1f); p.lineTo(0.72f, 0f); p.lineTo(0f, 1f); p.lineTo(-0.72f, 0f); p.close() }
        7 -> poly(6, up)
        8 -> { p.addRoundRect(-0.3f, -0.95f, 0.3f, 0.95f, 0.1f, 0.1f, cw); with { addRoundRect(-0.95f, -0.3f, 0.95f, 0.3f, 0.1f, 0.1f, cw) } }
        9 -> { p.addCircle(0f, 0f, 0.95f, cw); with(Path.Op.DIFFERENCE) { addCircle(0.45f, -0.18f, 0.78f, cw) } }
        10 -> { p.moveTo(0f, -1f); p.cubicTo(0.25f, -0.5f, 0.68f, -0.1f, 0.68f, 0.32f); p.cubicTo(0.68f, 1.2f, -0.68f, 1.2f, -0.68f, 0.32f); p.cubicTo(-0.68f, -0.1f, -0.25f, -0.5f, 0f, -1f); p.close() }
        11 -> { p.addCircle(0f, 0f, 0.95f, cw); with(Path.Op.DIFFERENCE) { addCircle(0f, 0f, 0.58f, cw) } }
        12 -> { p.addRoundRect(-0.95f, -0.05f, 0.95f, 0.6f, 0.32f, 0.32f, cw); with { addCircle(-0.35f, -0.08f, 0.4f, cw) }; with { addCircle(0.25f, -0.2f, 0.5f, cw) } }
        13 -> { p.addOval(-0.88f, -0.62f, 0.88f, 0.85f, cw); for (s in listOf(-1f, 1f)) with { moveTo(s * 0.86f, -0.95f); lineTo(s * 0.85f, 0.1f); lineTo(s * 0.2f, -0.5f); close() } }
        14 -> { p.addCircle(0f, 0.1f, 0.78f, cw); for (s in listOf(-1f, 1f)) with { addCircle(s * 0.58f, -0.55f, 0.33f, cw) } }
        15 -> { p.addCircle(0f, 0.38f, 0.6f, cw); for (s in listOf(-1f, 1f)) with { addOval(s * 0.3f - 0.17f, -1f, s * 0.3f + 0.17f, 0.2f, cw) } }
        16 -> {
            p.moveTo(-0.72f, 0.95f); p.lineTo(-0.72f, -0.2f); p.cubicTo(-0.72f, -1.2f, 0.72f, -1.2f, 0.72f, -0.2f); p.lineTo(0.72f, 0.95f)
            for (q in 0 until 3) { val x = 0.72f - 0.48f * q; p.quadTo(x - 0.12f, 0.55f, x - 0.24f, 0.75f); p.quadTo(x - 0.36f, 1.05f, x - 0.48f, 0.85f) }
            p.close()
        }
        17 -> { p.addOval(-0.52f, 0f, 0.52f, 0.85f, cw); for ((x, y) in listOf(-0.68f to -0.1f, -0.26f to -0.55f, 0.26f to -0.55f, 0.68f to -0.1f)) p.addOval(x - 0.21f, y - 0.27f, x + 0.21f, y + 0.27f, cw) }
        18 -> { p.moveTo(0f, -1f); p.quadTo(0.12f, -0.12f, 1f, 0f); p.quadTo(0.12f, 0.12f, 0f, 1f); p.quadTo(-0.12f, 0.12f, -1f, 0f); p.quadTo(-0.12f, -0.12f, 0f, -1f); p.close() }
        else -> p.addCircle(0f, 0f, 0.9f, cw)
    }
    p
}

/** The shapes the pattern effects draw themselves, by name: the icons of shape choices are these. */
object PatternShapes {
    val names: List<String> get() = OWN_SHAPES.toList()
    /** Shape [i] of [names] at radius 1 around 0,0. */
    fun path(i: Int): Path = shapePath(i)
}

private fun mod(a: Int, n: Int) = Math.floorMod(a, n)

/** The grid of [g] around its middle, [reach] pixels far to all sides. */
private class Places(val g: Gx, unit: Float, val reach: Float, val connect: Int) {
    private val kind = g.i("grid"); private val move = g.i("move"); private val pw = g.p("power"); private val s = g.i("speed")
    private val order = g.i("order"); private val lag = g.p("lag")
    // (never more places than can be drawn in time)
    val cell: Float = (unit * (0.05f + 0.35f * g.p("size"))).let { c ->
        val n = 4f * reach * reach / (c * c * g.p(ShapePicks.GRID_X) * g.p(ShapePicks.GRID_Y)); if (n > MOST) c * sqrt(n / MOST) else c
    }
    val gx = cell * g.p(ShapePicks.GRID_X)
    val gy = cell * g.p(ShapePicks.GRID_Y)
    /** Built like honeycomb out of lines: on a square grid whose rows go up and down. */
    private val comb = connect == L_HONEYCOMB && kind != RINGS && kind != SPIRAL
    private val rowH = if (comb) gy * 1.732f else when (kind) { HONEY -> gy * 0.866f; DIAMOND -> gy * 0.5f; else -> gy }
    private val shifted = !comb && (kind == BRICK || kind == HONEY || kind == DIAMOND)
    val lattice = kind != RINGS && kind != SPIRAL
    private val far = move in DRIFT..SLANT
    /** How many cells the grid goes on per loop, for each of its speed. */
    val d = when (kind) {
        SPIRAL -> if (pw < 0.5f) 8 else 34
        RINGS -> if (connect == L_PATH) sectors() else if (pw <= 0.6f) 2 else sectors() // (these go into the places of a ring: a part of its sectors)
        else -> if (connect == L_PATH) 4 * (1f + pw).roundToInt() else 2 * (1f + 3f * pw).roundToInt()
    }
    private fun sectors() = (2 * (3f * gy / gx).roundToInt()).coerceIn(4, 24)
    private val k6 = sectors()
    private val gone = if (far) d * s * g.t else 0f
    private val jit = (g.p("jitter") + if (kind == SCATTER) 0.8f else 0f) * cell
    private val unit = unit
    val all = LinkedHashMap<Long, Spot>()
    private val middle = Spot(0, 0, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 0f)

    fun key(i: Int, j: Int) = (i.toLong() shl 32) or (j.toLong() and 0xFFFFFFFFL)
    fun at(i: Int, j: Int): Spot? = all[key(i, if (kind == RINGS && i > 0) mod(j, k6 * i) else j)]

    private fun late(x: Float, y: Float, a: Int, b: Int) = lag * when (order) {
        1 -> y / unit; 2 -> x / unit; 3 -> hypot(x, y) / unit * 1.4f; 4 -> g.hash(a, b, 31); 5 -> ((a + b) and 1) * 0.5f; else -> 0f
    }

    private fun put(i: Int, j: Int, bx: Float, by: Float, a: Int, b: Int) {
        val x0 = bx + (g.hash(a, b, 11) - 0.5f) * jit; val y0 = by + (g.hash(a, b, 12) - 0.5f) * jit
        if (abs(x0) > reach + 2f * gx + cell || abs(y0) > reach + 2f * rowH + cell) return
        val late = late(bx, by, a, b); val still = s == 0
        val ph = TAU * (s * g.t - late)
        var x = x0; var y = y0; var dx = 0f; var dy = 0f
        when (move) {
            DRIFT -> if (lattice) dx = 1f else { dx = -y0; dy = x0 }
            FALL -> if (lattice) dy = 1f else if (kind == RINGS) { dx = -y0; dy = x0 } else { dx = x0; dy = y0 }
            RISE -> if (lattice) dy = -1f else if (kind == RINGS) { dx = y0; dy = -x0 } else { dx = -x0; dy = -y0 }
            SLANT -> if (lattice) { dx = gx; dy = rowH } else { dx = x0; dy = y0 }
            SWAY -> if (!still) { x += gx * 0.4f * pw * sin(ph); dx = cos(ph) }
            BOUNCE -> if (!still) { y -= gy * 0.6f * pw * abs(sin(ph)); dy = if (sin(ph) > 0f) -cos(ph) else cos(ph) }
            ORBIT -> if (!still) { x += cell * 0.4f * pw * cos(ph); y += cell * 0.4f * pw * sin(ph); dx = -sin(ph); dy = cos(ph) }
            WAVE -> if (!still) { val q = TAU * (s * g.t - bx / unit * 1.5f); y += gy * 0.5f * pw * sin(q); dx = 1f; dy = -0.7f * pw * cos(q) }
            SWAP -> if (!still) {
                // the two of a pair go half way round each other, wait, and go on
                val first = mod(i, 2) == 0; val mx = bx + if (first) gx / 2f else -gx / 2f
                val u = g.fr(s * g.t - late(mx, by, a - mod(a, 2), b)); val e = 0.5f * g.sm(0.05f, 0.45f, u) + 0.5f * g.sm(0.55f, 0.95f, u)
                val w = TAU * e + if (first) PIF else 0f; val r = gx / 2f * if (lattice) 1f else 0f
                x += mx + cos(w) * r - bx; y += sin(w) * r * (0.3f + 0.7f * pw); dx = -sin(w); dy = cos(w)
                if (!lattice) x = x0
            }
        }
        if (far && s < 0) { dx = -dx; dy = -dy }
        all[key(i, j)] = Spot(i, j, x, y, a, b, late, dx, dy, bx, by)
    }

    init {
        when {
            lattice -> {
                val si = when (move) { DRIFT, SLANT -> gone; else -> 0f }; val sj = when (move) { FALL, SLANT -> gone; RISE -> -gone; else -> 0f }
                val nx = ceil(reach / gx).toInt() + 2; val ny = ceil(reach / rowH).toInt() + 2
                val i0 = floor(-si).toInt(); val j0 = floor(-sj).toInt()
                for (j in j0 - ny..j0 + ny) for (i in i0 - nx..i0 + nx) {
                    val x = (i + si + if (shifted && mod(j, 2) == 1) 0.5f else 0f) * gx
                    var y = (j + sj) * rowH
                    if (comb) y += gy * 0.289f * if (mod(i + j, 2) == 0) 1f else -1f
                    if (connect == L_ZIGZAG) y += rowH * 0.25f * if (mod(i, 2) == 0) 1f else -1f
                    when (move) {
                        DRIFT -> put(i, j, x, y, mod(i, d), j)
                        FALL, RISE -> put(i, j, x, y, i, mod(j, d))
                        SLANT -> put(i, j, x, y, i - j + mod(j, d), mod(j, d))
                        else -> put(i, j, x, y, i, j)
                    }
                }
            }
            kind == RINGS -> {
                val turn = TAU * (if (move == RISE) -1f else 1f) * gone / k6
                put(0, 0, 0f, 0f, 0, 0)
                for (r in 1..ceil(reach * 1.42f / gy).toInt() + 1) {
                    val n = k6 * r
                    for (m in 0 until n) {
                        val rr = r * gy + if (connect == L_ZIGZAG) gy * 0.25f * (if (m % 2 == 0) 1f else -1f) else 0f
                        val a = TAU * m / n + turn - PIF / 2f
                        put(r, m, cos(a) * rr, sin(a) * rr, r, if (far) mod(m, d * r) else m)
                    }
                }
            }
            else -> {
                // out from the middle: every place becomes the one [d] further, a small turn on (d is a Fibonacci number)
                val out = when (move) { FALL, SLANT -> gone; RISE -> -gone; else -> 0f }
                val step = (GOLDEN * d).let { it - TAU * (it / TAU).roundToInt() } / d
                val turn = if (move == DRIFT) TAU * s * g.t else step * out
                val most = (PI.toFloat() * 2f * reach * reach / (gx * gy)).toInt() + 30
                for (k in ceil(-out).toInt()..most - out.toInt()) {
                    val kk = k + out; val r = sqrt(kk * gx * gy / PIF); val a = GOLDEN * k + turn
                    val id = if (out != 0f || move in FALL..SLANT) mod(k, d) else k
                    put(k, 0, cos(a) * r, sin(a) * r, id, 0)
                }
            }
        }
    }

    /** The lines between the places, each once. */
    fun edges(): List<Edge> {
        val l = ArrayList<Edge>(all.size * 2)
        for (q in all.values) {
            fun to(i: Int, j: Int, more: Float = 1f) { val o = at(i, j) ?: return; if (o !== q) l += Edge(q, o, more) }
            val i = q.i; val j = q.j; val h = g.hash(q.idA, q.idB, 21)
            if (connect == L_CENTER) {
                // (what comes in from outside fades in)
                l += Edge(q, middle, g.cl((reach * 1.05f - max(abs(q.x), abs(q.y))) / (reach * 0.25f))); continue
            }
            // the middle of the rings has all of the first ring around it
            if (kind == RINGS && i == 0 && connect != L_ROWS && connect != L_ZIGZAG && connect != L_PATH) { for (m in 0 until k6) to(1, m); continue }
            if (connect == L_NEAR) {
                val around = if (lattice) AROUND else if (kind == RINGS) listOf(0 to 1, 0 to 2, 1 to 0) else listOf(5 to 0, 8 to 0, 13 to 0, 21 to 0)
                for ((a, b) in around) {
                    val ii = i + a; val jj = if (kind == RINGS && a == 1) (if (i == 0) 0 else (j * (i + 1f) / i).roundToInt()) else j + b
                    val o = at(ii, jj) ?: continue; val near = hypot(o.x - q.x, o.y - q.y) / max(gx, gy)
                    // (they fade out before they are too far: none jumps)
                    to(ii, jj, g.cl((1.35f - near) * 4f))
                }
                continue
            }
            // the neighbors: beside it, below it, below it on the other side
            val right: Pair<Int, Int>; val down: Pair<Int, Int>; val slant: Pair<Int, Int>; val even: Boolean
            when {
                kind == RINGS -> {
                    val m = if (i == 0) 0 else (j * (i + 1f) / i).roundToInt()
                    right = i to j + 1; down = i + 1 to m; slant = i + 1 to m + 1; even = j % 2 == 0
                }
                kind == SPIRAL -> { right = i + 13 to 0; down = i + 8 to 0; slant = i + 21 to 0; even = mod(i, 2) == 0 }
                shifted -> { val o = mod(j, 2); right = i + 1 to j; down = i + o to j + 1; slant = i + o - 1 to j + 1; even = mod(i + j, 2) == 0 }
                else -> { right = i + 1 to j; down = i to j + 1; slant = i + 1 to j + 1; even = mod(i + j, 2) == 0 }
            }
            fun go(p: Pair<Int, Int>) = to(p.first, p.second)
            when (connect) {
                L_ROWS, L_ZIGZAG -> go(right)
                L_COLUMNS -> go(down)
                L_BOTH -> { go(right); go(down) }
                L_DIAGONALS -> { go(slant); if (shifted || !lattice) go(down) else to(i - 1, j + 1) }
                L_TRIANGLES -> { go(right); go(down); go(slant) }
                L_HONEYCOMB -> { go(right); if (even) go(down) }
                L_RANDOM -> { if (h < 0.45f) go(right); if (g.hash(q.idA, q.idB, 22) < 0.45f) go(down); if (g.hash(q.idA, q.idB, 23) < 0.25f) go(slant) }
                L_PATH -> when {
                    kind == SPIRAL -> to(i + 1, 0)
                    kind == RINGS -> if (j < k6 * i - 1) go(right) else to(i + 1, 0)
                    else -> { val b = mod(j, 4); if (b != 3) to(i, j + 1); if (if (mod(i, 2) == 0) b == 3 else b == 0) go(right) }
                }
                L_CIRCUIT -> if (h < 0.35f) go(right) else if (h < 0.65f) go(down) else if (h < 0.88f) go(slant)
            }
        }
        return l
    }

    companion object {
        const val MOST = 1500f
        private val AROUND = listOf(1 to 0, 2 to 0, -2 to 1, -1 to 1, 0 to 1, 1 to 1, 2 to 1, -1 to 2, 0 to 2, 1 to 2)
    }
}

/** A line as points, for all that is drawn along it. */
private class Points(val x: FloatArray, val y: FloatArray, val n: Int) {
    private val at = FloatArray(n).also { for (k in 1 until n) it[k] = it[k - 1] + hypot(x[k] - x[k - 1], y[k] - y[k - 1]) }
    val length get() = at[n - 1]

    /** The part from [a] to [b] (0..1 of its length), added to [p]. */
    fun into(p: Path, a: Float = 0f, b: Float = 1f) {
        val from = a.coerceIn(0f, 1f) * length; val to = b.coerceIn(0f, 1f) * length
        if (to - from < 0.01f) return
        var on = false
        for (k in 1 until n) {
            if (at[k] < from) continue
            val l = (at[k] - at[k - 1]).coerceAtLeast(1e-4f)
            fun lx(v: Float) = x[k - 1] + (x[k] - x[k - 1]) * ((v - at[k - 1]) / l)
            fun ly(v: Float) = y[k - 1] + (y[k] - y[k - 1]) * ((v - at[k - 1]) / l)
            if (!on) { p.moveTo(lx(from), ly(from)); on = true }
            if (at[k] >= to) { p.lineTo(lx(to), ly(to)); return }
            p.lineTo(x[k], y[k])
        }
    }

    /** It as a ribbon [half] wide to each side at 0..1 along it. */
    fun ribbon(p: Path, half: (Float) -> Float) {
        for (side in 0..1) for (q in 0 until n) {
            val k = if (side == 0) q else n - 1 - q
            val dx = x[min(k + 1, n - 1)] - x[max(k - 1, 0)]; val dy = y[min(k + 1, n - 1)] - y[max(k - 1, 0)]; val l = hypot(dx, dy).coerceAtLeast(1e-4f)
            val h = half(at[k] / length.coerceAtLeast(1e-4f)) * if (side == 0) 1f else -1f
            val px = x[k] - dy / l * h; val py = y[k] + dx / l * h
            if (side == 0 && q == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
    }
}

private class Patterner(val g: Gx, val c: Canvas, val p: Paint, val lined: Boolean) {
    private val unit = min(g.frame.width(), g.frame.height()).coerceAtLeast(1f)
    private val all = RectF(0f, 0f, g.w.toFloat(), g.h.toFloat())
    private val mid: PointF = PointF(g.frame.centerX(), g.frame.centerY()).let { d -> if (g.m.anchor.mode == AnchorMode.DEFAULT) d else g.ctx.anchor(g.m.anchor) ?: d }
    private val t = g.t
    private val places: Places
    private val paint3 = intArrayOf(g.col("c1"), g.col("c2"), g.col("c3"))
    private val mode = g.i("colors"); private val runs = g.i("colorRuns")

    init {
        val r = listOf(all.left to all.top, all.right to all.top, all.left to all.bottom, all.right to all.bottom).maxOf { (x, y) -> hypot(x - mid.x, y - mid.y) }
        places = Places(g, unit, r, if (lined) g.i("connect") else -1)
    }

    /** What is seen of a place [x], [y] from the middle: none far outside. */
    private fun shows(x: Float, y: Float, r: Float): Boolean {
        val a = Math.toRadians(g.p("angle").toDouble()); val co = cos(a).toFloat(); val si = sin(a).toFloat()
        val px = mid.x + x * co - y * si; val py = mid.y + x * si + y * co
        return px > -r && py > -r && px < all.right + r && py < all.bottom + r
    }

    private fun colorOf(q: Spot): Int {
        val id = q.idA + q.idB
        return when (mode) {
            1 -> paint3[mod(id, 2)]
            2 -> paint3[mod(id, 3)]
            3 -> paint3[(g.hash(q.idA, q.idB, 41) * 2.999f).toInt()]
            4 -> paint3[mod(if (places.lattice) q.idB else q.idA, 3)]
            5 -> g.grad3(g.cl(q.y / unit + 0.5f), paint3[0], paint3[1], paint3[2])
            6 -> g.fromHsv((q.x + q.y) / unit * 0.5f - runs * t, 0.6f, 1f)
            7 -> { val u = g.fr(hypot(q.x, q.y) / unit * 0.9f - runs * t) * 3f; val k = u.toInt().coerceIn(0, 2); g.mix(paint3[k], paint3[(k + 1) % 3], g.sm(0f, 1f, u - k)) }
            8 -> g.fade(paint3[(g.hash(q.idA, q.idB, 41) * 2.999f).toInt()], 0.12f + 0.88f * (0.5f + 0.5f * sin(TAU * (runs * t + g.hash(q.idA, q.idB, 42)))))
            else -> paint3[0]
        }
    }

    private fun ground() {
        val a = g.col("ground"); val b = g.col("ground2"); val cell = places.cell
        fun full(color: Int) { p.reset(); p.color = color; c.drawRect(all, p) }
        when (g.i("back")) {
            0 -> full(a)
            2 -> { p.reset(); p.isDither = true; p.shader = LinearGradient(0f, g.frame.top, 0f, g.frame.bottom, a, b, Shader.TileMode.CLAMP); c.drawRect(all, p); p.shader = null }
            3 -> { full(a); p.reset(); p.isAntiAlias = true; p.color = b; turned { val r = places.reach; val n = ceil(r / cell).toInt(); for (k in -n..n) c.drawRect((k - 0.25f) * cell, -r, (k + 0.25f) * cell, r, p) } }
            4 -> { full(a); p.reset(); p.isAntiAlias = true; p.color = b; turned {
                val n = ceil(places.reach / cell).toInt()
                val path = Path(); for (j in -n..n) for (i in -n..n) if (mod(i + j, 2) == 0) path.addRect((i - 0.5f) * cell, (j - 0.5f) * cell, (i + 0.5f) * cell, (j + 0.5f) * cell, Path.Direction.CW)
                c.drawPath(path, p)
            } }
            5 -> { full(a); p.reset(); p.isDither = true; p.shader = RadialGradient(mid.x, mid.y, unit * 0.75f, b, b and 0xFFFFFF, Shader.TileMode.CLAMP); c.drawRect(all, p); p.shader = null }
        }
    }

    private inline fun turned(draw: () -> Unit) { c.save(); c.translate(mid.x, mid.y); c.rotate(g.p("angle")); draw(); c.restore() }

    /** The shapes in their places; [first] / [second] = which ([shapePath]; null = none), [size] = their radius in cells. */
    private fun shapes(first: Int?, second: Int?, size: Float, color: (Spot) -> Int) {
        val beats = g.i("beats"); val grow = g.i("grow"); val by = g.p("growBy"); val vary = g.p("vary")
        val spin = g.i("spin"); val turns = g.i("turns"); val wide = g.p("spinBy"); val base = g.p("turn"); val any = g.p("anyTurn") > 0.5f
        val style = g.i("style"); val edge = g.p("edgeW") * unit * 0.02f; val edgeC = g.col("edge"); val shade = g.p("shade"); val gloss = g.p("gloss") > 0.5f; val face = g.i("face")
        val r0 = places.cell * 0.36f * size
        for (q in places.all.values) {
            val odd = mod(q.idA + q.idB, 2) == 1; val h = g.hash(q.idA, q.idB, 51)
            val kind = if (second == null) first else if (when (g.i("mix")) { 0 -> odd; 1 -> mod(if (places.lattice) q.idB else q.idA, 2) == 1; else -> h < 0.5f }) second else first
            if (kind == null) continue
            val ph = beats * t - q.late
            var k = 1f - 0.8f * vary * g.hash(q.idA, q.idB, 52); val wave = if (beats == 0) 0f else sin(TAU * ph)
            when (grow) {
                1 -> k *= 1f + 0.6f * by * wave
                2 -> { val u = g.fr(ph); if (beats != 0) k *= g.easeOutBack(g.sm(0f, 0.2f, u)) * (1f - g.sm(0.95f - 0.4f * by, 1f, u)) }
                3 -> { val u = g.fr(ph); if (beats != 0) k *= 1f + 0.55f * by * (bump(u, 0.12f) + 0.6f * bump(u, 0.32f)) }
                4 -> if (beats != 0) k *= 1f + 0.8f * by * sin(TAU * (beats * t - hypot(q.x, q.y) / unit * 1.6f))
                5 -> k *= 1f + 0.8f * by * (if (odd) -1f else 1f) * if (beats == 0) 1f else cos(TAU * beats * t)
            }
            val r = r0 * k
            if (r < 0.2f || !shows(q.x, q.y, r * 1.6f + edge)) continue
            var a = base + if (any) 360f * g.hash(q.idA, q.idB, 53) else 0f
            val tp = turns * t - q.late
            when (spin) {
                1 -> a += 360f * tp
                2 -> if (turns != 0) a += wide * sin(TAU * tp)
                3 -> if (turns != 0) a += wide * 0.6f * sin(TAU * 3f * turns * t + TAU * h) * (0.5f + 0.5f * sin(TAU * tp))
                4 -> a += 360f * tp * if (odd) -1f else 1f
                5 -> if (abs(q.dx) + abs(q.dy) > 1e-4f) a += Math.toDegrees(atan2(q.dy, q.dx).toDouble()).toFloat() + 90f
            }
            val col = color(q); val path = shapePath(kind)
            c.save(); c.translate(q.x, q.y)
            if (shade > 0f) {
                c.save(); val o = r * 0.35f * shade; val b = Math.toRadians(-g.p("angle").toDouble()); c.translate((cos(b) * o - sin(b) * o).toFloat(), (sin(b) * o + cos(b) * o).toFloat())
                c.rotate(a); c.scale(r, r); p.reset(); p.isAntiAlias = true; p.color = g.fade(0xFF000000.toInt(), 0.28f * (col ushr 24) / 255f); c.drawPath(path, p); c.restore()
            }
            c.rotate(a); c.scale(r, r)
            p.reset(); p.isAntiAlias = true
            if (style != 1) { p.color = col; c.drawPath(path, p) }
            if (style != 0) {
                p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = max(edge, 0.6f) / r
                p.color = if (style == 1) col else g.fade(edgeC, (col ushr 24) / 255f); c.drawPath(path, p); p.style = Paint.Style.FILL
            }
            if (gloss) { p.color = g.fade(-1, 0.6f * (col ushr 24) / 255f); c.save(); c.rotate(-35f, -0.32f, -0.38f); c.drawOval(-0.52f, -0.47f, -0.12f, -0.29f, p); c.restore() }
            if (face > 0) face(if (face == 5) 1 + (h * 3.999f).toInt() else face, g.fade(edgeC, (col ushr 24) / 255f))
            c.restore()
        }
    }

    private fun bump(u: Float, at: Float) = g.cl(1f - abs(u - at) / 0.1f).let { it * it * (3f - 2f * it) }

    /** A face in the middle of a shape of radius 1: 1 smiling, 2 asleep, 3 surprised, 4 laughing. */
    private fun face(k: Int, ink: Int) {
        p.reset(); p.isAntiAlias = true; p.color = ink; p.strokeWidth = 0.075f; p.strokeCap = Paint.Cap.ROUND
        fun line(draw: () -> Unit) { p.style = Paint.Style.STROKE; draw(); p.style = Paint.Style.FILL }
        for (s in listOf(-1f, 1f)) when (k) {
            2 -> line { c.drawArc(s * 0.3f - 0.11f, -0.08f, s * 0.3f + 0.11f, 0.12f, 20f, 140f, false, p) }
            4 -> line { c.drawArc(s * 0.3f - 0.11f, -0.04f, s * 0.3f + 0.11f, 0.18f, 200f, 140f, false, p) }
            else -> c.drawCircle(s * 0.3f, 0.03f, 0.085f, p)
        }
        when (k) {
            3 -> c.drawOval(-0.08f, 0.2f, 0.08f, 0.42f, p)
            4 -> { val m = Path(); m.addArc(-0.2f, 0.02f, 0.2f, 0.46f, 0f, 180f); m.close(); c.drawPath(m, p) }
            2 -> line { c.drawArc(-0.08f, 0.14f, 0.08f, 0.28f, 20f, 140f, false, p) }
            else -> line { c.drawArc(-0.15f, 0.05f, 0.15f, 0.32f, 20f, 140f, false, p) }
        }
        p.color = g.fade(0xFFFF7A9C.toInt(), 0.5f * (ink ushr 24) / 255f)
        for (s in listOf(-1f, 1f)) c.drawCircle(s * 0.52f, 0.2f, 0.095f, p)
    }

    /** The line of [e] in the form set; [bow] = its side. */
    private fun points(e: Edge): Points {
        val x0 = e.a.x; val y0 = e.a.y; val dx = e.b.x - x0; val dy = e.b.y - y0; val l = hypot(dx, dy).coerceAtLeast(1e-3f); val nx = -dy / l; val ny = dx / l
        val form = if (places.connect == L_CIRCUIT && g.i("form") == 0) 3 else g.i("form")
        val bend = g.p("bend")
        fun make(n: Int, off: (Float) -> Pair<Float, Float>): Points { val xs = FloatArray(n + 1); val ys = FloatArray(n + 1); for (k in 0..n) { val f = k / n.toFloat(); val (ox, oy) = off(f); xs[k] = x0 + dx * f + ox; ys[k] = y0 + dy * f + oy }; return Points(xs, ys, n + 1) }
        return when (form) {
            1 -> { val s = if (mod(e.a.idA + e.a.idB, 2) == 0) 1f else -1f; make(12) { f -> val b = 4f * f * (1f - f) * l * 0.5f * bend * s; nx * b to ny * b } }
            2 -> { val times = max(1, (e.rest / places.cell * 2f + 0.01f).roundToInt()); make(16 * min(times, 4)) { f -> val b = sin(TAU * f * times) * places.cell * 0.22f * bend; nx * b to ny * b } }
            3 -> { val sx = if (dx < 0) -1f else 1f; val sy = if (dy < 0) -1f else 1f; val ax = abs(dx); val ay = abs(dy); val cut = min(ax, ay)
                // straight, slanted, straight: as conductors run
                if (ax > ay) { val s = (ax - cut) / 2f; Points(floatArrayOf(x0, x0 + sx * s, x0 + sx * (s + cut), x0 + dx), floatArrayOf(y0, y0, y0 + dy, y0 + dy), 4) }
                else { val s = (ay - cut) / 2f; Points(floatArrayOf(x0, x0, x0 + dx, x0 + dx), floatArrayOf(y0, y0 + sy * s, y0 + sy * (s + cut), y0 + dy), 4) } }
            4 -> make(12) { f -> 0f to 4f * f * (1f - f) * l * 0.45f * bend }
            else -> Points(floatArrayOf(x0, x0 + dx), floatArrayOf(y0, y0 + dy), 2)
        }
    }

    private fun lines() {
        val lw = unit * 0.009f * g.p("lineW"); val pickedTrail = ParamPick.of(g.p("lineStyle")); val style = if (pickedTrail != null) -1 else g.i("lineStyle")
        val anim = g.i("lineMove"); val n = g.i("lineRuns"); val light = g.col("light")
        val dash = when { style == 2 -> floatArrayOf(lw * 0.1f, lw * 2.6f); style == 1 || anim == 2 && n != 0 -> floatArrayOf(lw * 4f, lw * 3.2f); else -> null }
        // all of one color in one go
        val same = LinkedHashMap<Int, Path>(); val lit = LinkedHashMap<Int, Path>()
        fun of(m: LinkedHashMap<Int, Path>, col: Int, f: Float) = m.getOrPut((((col ushr 24) * f).toInt().coerceIn(0, 255) and 0xF8 or 7 shl 24) or (col and 0xF8F8F8 or 0x040404)) { Path() }
        val lateBy = g.p("lag")
        for (e in places.edges()) {
            if (e.more <= 0.02f || !shows((e.a.x + e.b.x) / 2f, (e.a.y + e.b.y) / 2f, hypot(e.a.x - e.b.x, e.a.y - e.b.y) + lw * 4f)) continue
            val col = colorOf(e.a); val pts = points(e)
            // (its own moment: that of its place, and a little of its own if those are all alike)
            val ph = n * t - e.a.late - if (g.i("order") == 0 && anim == 1) 0f else lateBy * 0.25f * g.hash(e.a.idA, e.a.idB, 61)
            var a = 0f; var b = 1f; var seen = e.more
            if (n != 0) when (anim) {
                1 -> { val u = g.fr(ph); b = g.sm(0f, 0.4f, u); a = g.sm(0.6f, 1f, u) }
                4 -> seen *= 0.35f + 0.65f * (0.5f + 0.5f * sin(TAU * ph))
                5 -> seen *= g.sm(-0.35f, 0.35f, sin(TAU * ph))
            }
            if (seen <= 0.02f || b - a < 0.002f) continue
            if (anim == 3) seen *= 0.4f
            when {
                pickedTrail != null -> {
                    val cc = g.fade(col, seen); val steps = if (pts.n == 2) 1 else pts.n - 1; val half = lw * 2.2f
                    if (steps == 1) trailLine(c, pickedTrail, pts.x[0] + (pts.x[1] - pts.x[0]) * a, pts.y[0] + (pts.y[1] - pts.y[0]) * a, pts.x[0] + (pts.x[1] - pts.x[0]) * b, pts.y[0] + (pts.y[1] - pts.y[0]) * b, cc) { half }
                    else trailAlong(c, pickedTrail, pts.x, pts.y, pts.n, cc, half)
                }
                style == 4 && dash == null && a == 0f && b == 1f -> pts.ribbon(of(same, col, seen)) { f -> lw * 1.6f * sin(PIF * (0.04f + 0.92f * f)) }
                dash != null -> {
                    // a whole number of them on each line, one on every joint: they go on from line to line
                    val k = (e.rest / (dash[0] + dash[1]) + 0.01f).roundToInt().coerceIn(1, 24); val half = dash[0] / (dash[0] + dash[1]) / 2f
                    val on = if (anim == 2) g.fr(4f * n * t) else 0f; val to = of(same, col, seen)
                    for (q in -1..k + 1) { val m = (q + on) / k; val lo = max(a, m - half / k); val hi = min(b, m + half / k); if (hi > lo) pts.into(to, lo, hi) }
                }
                else -> pts.into(of(same, col, seen), a, b)
            }
            if (anim == 3 && n != 0) { val head = g.fr(ph) * 1.35f; if (head > 0f) pts.into(of(lit, light, e.more), head - 0.3f, head) }
        }
        fun stroke(m: Map<Int, Path>, wide: Float, k: Float) {
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = max(wide, 0.5f)
            for ((col, path) in m) { p.color = g.fade(col, k); c.drawPath(path, p) }
            p.style = Paint.Style.FILL
        }
        if (style == 4 && anim != 1 && dash == null) { p.reset(); p.isAntiAlias = true; for ((col, path) in same) { p.color = col; c.drawPath(path, p) } }
        else {
            if (style == 3) { stroke(same, lw * 6f, 0.12f); stroke(same, lw * 3.2f, 0.25f) }
            stroke(same, if (style == 2) lw * 1.5f else lw, 1f)
        }
        if (lit.isNotEmpty()) { stroke(lit, lw * 3.2f, 0.3f); stroke(lit, lw * 1.2f, 1f) }
    }

    fun draw() {
        ground()
        turned {
            if (lined) {
                lines()
                val joint = g.i("joint")
                if (joint != 0) { val own = g.p("jointSame") < 0.5f; val jc = g.col("jointC"); shapes(if (joint >= ParamPick.BASE) joint else joint - 1, null, g.p("jointSize") * 0.45f) { if (own) jc else colorOf(it) } }
            } else {
                val two = g.i("shape2")
                shapes(g.i("shape"), if (two == 0) null else if (two >= ParamPick.BASE) two else two - 1, g.p(ShapePicks.SHAPE_SIZE), ::colorOf)
            }
        }
    }
}

/** Shape [id] of the trail textures laid along the points ([x], [y]), [half] wide to each side. */
private fun trailAlong(c: Canvas, id: Int, x: FloatArray, y: FloatArray, n: Int, color: Int, half: Float) {
    var l = 0f; for (k in 1 until n) l += hypot(x[k] - x[k - 1], y[k] - y[k - 1])
    if (l < 0.5f || color ushr 24 == 0) return
    val tex = TrailTextures.bitmap(id); val whole = TrailTextures.defs[id.coerceIn(0, TrailTextures.defs.size - 1)].cat in TrailTextures.WHOLE
    val times = if (whole) 1f else max(1f, (l / (half * 2f * TrailTextures.W / TrailTextures.H)).roundToInt().toFloat())
    val v = FloatArray(n * 4); val uv = FloatArray(n * 4); val cs = IntArray(n * 2) { color }; val ix = ShortArray((n - 1) * 6); var at = 0f
    for (k in 0 until n) {
        if (k > 0) at += hypot(x[k] - x[k - 1], y[k] - y[k - 1])
        val dx = x[min(k + 1, n - 1)] - x[max(k - 1, 0)]; val dy = y[min(k + 1, n - 1)] - y[max(k - 1, 0)]; val d = hypot(dx, dy).coerceAtLeast(1e-4f)
        val o = k * 4; val u = if (whole) at / l * (tex.width - 1f) + 0.5f else at / l * times * tex.width
        v[o] = x[k] - dy / d * half; v[o + 1] = y[k] + dx / d * half; v[o + 2] = x[k] + dy / d * half; v[o + 3] = y[k] - dx / d * half
        uv[o] = u; uv[o + 1] = 0.5f; uv[o + 2] = u; uv[o + 3] = tex.height - 0.5f
    }
    for (k in 0 until n - 1) { val b = k * 2; for ((q, i) in intArrayOf(0, 1, 2, 1, 3, 2).withIndex()) ix[k * 6 + q] = (b + i).toShort() }
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    p.shader = BitmapShader(tex, if (whole) Shader.TileMode.CLAMP else Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
    c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, uv, 0, cs, 0, ix, 0, ix.size, p)
}

/** The two effects of this file: they fill the frame ("area" 0), the element's shape or its keyed area, as a Background does. */
internal object PatternMakers {
    val TYPES = setOf(EffectType.SHAPE_PATTERN, EffectType.LINE_PATTERN)

    /** What is left of the pattern just drawn into [c], by its "area". */
    fun Effects.kept(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out = when (m.i("area")) {
        1 -> Effects.Out.DRAWN
        2 -> {
            val km = ctx.keyMask
            if (km == null) Effects.Out.NONE else {
                val p = Paint(Paint.FILTER_BITMAP_FLAG); p.blendMode = BlendMode.DST_IN
                p.shader = BitmapShader(km, Shader.TileMode.DECAL, Shader.TileMode.DECAL).also { it.setLocalMatrix(ctx.keyMatrix ?: Matrix()) }
                c.drawRect(0f, 0f, ctx.w.toFloat(), ctx.h.toFloat(), p)
                Effects.Out.DRAWN_NO_CLIP
            }
        }
        else -> Effects.Out.DRAWN_NO_CLIP
    }
}

internal fun GenReg.patternMakerFx() {
    fun shown(key: String, vararg at: Int) = { k: (String) -> Float -> Math.round(k(key)) in at }
    fun after(key: String) = { k: (String) -> Float -> Math.round(k(key)) != 0 }
    fun shape(key: String, label: String, def: Int, none: Boolean) =
        ch(key, label, def, *(if (none) arrayOf("None") else emptyArray()), *OWN_SHAPES).copy(pick = ParamPick.SHAPE, wide = true, offered = BASIC + if (none) 1 else 0)
    val area = ch("area", "Area", 0, "Whole frame", "Element shape", "Keyed area")
    val back = ch("back", "Ground", 0, "Plain", "See-through", "Gradient", "Stripes", "Checks", "Glow from the middle")
    val seeds = seed()
    fun grid(def: Int, size: Float) = listOf(ch("grid", "Grid", def, *GRIDS), size("Grid size", size)) + ShapePicks.grid() + listOf(ang(label = "Grid turned", def = 0f), f("jitter", "Out of line", 0f, 1f, 0f, TrackHint.NOISE))
    fun moves(def: Int) = listOf(
        ch("move", "Motion", def, *MOVES), speed("Motion speed", -6, 6, 1).copy(visible = after("move")), f("power", "How far", 0f, 1f, 0.5f, TrackHint.WIDTH).copy(visible = after("move")),
        ch("order", "Timing", 3, "All together", "Row by row", "Column by column", "From the middle out", "Any order", "Every other"),
        f("lag", "Delay", 0f, 2f, 1f, TrackHint.WIDTH).copy(visible = after("order")),
    )
    fun grows(def: Int) = listOf(
        ch("grow", "Scaling", def, "Still", "Pulse", "Pop in and out", "Heartbeat", "Wave", "Big and small in turn"),
        n("beats", "Beats / loop", 0, 8, 1).copy(visible = after("grow")), f("growBy", "Scaling strength", 0f, 1f, 0.5f, TrackHint.WIDTH).copy(visible = after("grow")),
        f("vary", "Different sizes", 0f, 1f, 0f, TrackHint.NOISE),
    )
    val spins = listOf(
        ch("spin", "Rotation", 0, "Still", "Spin", "Swing", "Wiggle", "Spin both ways", "Face the motion"), n("turns", "Turns / loop", -6, 6, 1).copy(visible = shown("spin", 1, 2, 3, 4)),
        f("spinBy", "Swing width", 0f, 180f, 30f, TrackHint.ANGLE, "%.0f°").copy(visible = shown("spin", 2, 3)), f("turn", "Shapes turned", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"), b("anyTurn", "Turned any way", false),
    )
    fun looks(def: Int) = listOf(
        ch("style", "Drawn as", def, "Filled", "Outline", "Filled with an outline"), f("edgeW", "Outline width", 0f, 1f, 0.35f, TrackHint.WIDTH).copy(visible = shown("style", 1, 2)),
        ch("face", "Face", 0, "None", "Smiling", "Asleep", "Surprised", "Laughing", "All kinds"), b("gloss", "Shine", false), f("shade", "Shadow", 0f, 1f, 0f, TrackHint.SOFTNESS),
    )
    fun colored(def: Int) = listOf(ch("colors", "Colors", def, *COLORS), n("colorRuns", "Color changes / loop", -4, 4, 1).copy(visible = shown("colors", 6, 7, 8)))
    fx(
        EffectType.SHAPE_PATTERN, "Shape pattern", EffectGroup.BACKGROUND,
        "A background of shapes on a grid, put together from settings: shapes (hearts, stars, animals, any particle shape, trail or element) with faces and outlines, " +
            "the grid, and how they move, grow, turn and change color.",
        listOf(shape("shape", "Shape", 1, false), shape("shape2", "Second shape", 0, true), ch("mix", "Second shape is", 0, "Every other", "Every other row", "Any of them").copy(visible = after("shape2")), ShapePicks.size()) +
            grid(1, 0.35f) + moves(5) + grows(0) + spins + looks(0) + colored(1) + listOf(back, area, seeds),
        draw { c, p -> Patterner(this, c, p, false).draw(); true },
        colors = listOf(col("c1", "Color 1", 0xFFFF5D8F), col("c2", "Color 2", 0xFFFFA6C1), col("c3", "Color 3", 0xFFFFFFFF), col("edge", "Outline and face", 0xFF4A2040), col("ground", "Ground", 0xFFFFE3EC), col("ground2", "Ground 2", 0xFFFFD0E0)),
        blend = ModBlend.BEHIND, clip = true, anchor = "Middle of the grid",
    )
    fx(
        EffectType.LINE_PATTERN, "Line pattern", EffectGroup.BACKGROUND,
        "A background of lines joining the places of a grid: rows, nets, honeycomb, constellations, circuits, garlands, one long path… straight, curved or wavy, drawing themselves or with lights running along, " +
            "with any shape on the joints.",
        listOf(
            ch("connect", "Joined", L_NEAR, "Rows", "Columns", "Rows and columns", "Diagonals", "Zigzag", "Triangles", "Honeycomb", "Nearest ones", "Any of them", "One long path", "To the middle", "Circuit"),
            ch("form", "Line form", 0, "Straight", "Curved", "Wavy", "Stepped", "Garland"), f("bend", "Bend", -1f, 1f, 0.5f, TrackHint.WIDTH).copy(visible = shown("form", 1, 2, 4)),
            ch("lineStyle", "Line look", 0, "Solid", "Dashed", "Dotted", "Glowing", "Tapered").copy(pick = ParamPick.TRAIL), f("lineW", "Line width", 0.2f, 6f, 1f, TrackHint.WIDTH, "×%.2f"),
            ch("lineMove", "Line animation", 0, "Still", "Draws itself", "Running dashes", "Light runs along", "Pulse", "Appears and goes"), n("lineRuns", "Line runs / loop", -6, 6, 1).copy(visible = after("lineMove")),
            shape("joint", "Shape on the joints", 1, true), f("jointSize", "Joint size", 0.1f, 2.5f, 0.5f, TrackHint.WIDTH, "×%.2f"), b("jointSame", "Joints in the line's color", false),
        ) + grid(6, 0.35f) + moves(7) + grows(0) + spins + looks(0) + colored(0) + listOf(back, area, seeds),
        draw { c, p -> Patterner(this, c, p, true).draw(); true },
        colors = listOf(col("c1", "Line color 1", 0xFF6FA8FF), col("c2", "Line color 2", 0xFFB48CFF), col("c3", "Line color 3", 0xFFFFFFFF), col("jointC", "Joints", 0xFFFFFFFF), col("light", "Light", 0xFFFFFFFF),
            col("edge", "Outline and face", 0xFF1B1B3A), col("ground", "Ground", 0xFF11142B), col("ground2", "Ground 2", 0xFF2A2F5E)),
        blend = ModBlend.BEHIND, clip = true, anchor = "Middle of the grid",
    )
}
