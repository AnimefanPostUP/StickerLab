package com.subspace.stickerlab.anim

import android.graphics.ColorMatrix
import android.graphics.Matrix
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Copy formation: copies of the element set out in a shape, each moving by itself a little after the one
 * before it. Shape, movement, order, sizes, facing and colors are set apart from each other; the
 * variants of the add menu (data/variants/CopyVariants.kt) are picked from them.
 *
 * Seamless: everything that moves goes by n · t with whole n, whatever the copy's own delay is.
 */

/** Where the copies stand ("shape"), in the order of the setting. */
private const val GRID = 0
private const val HONEYCOMB = 1
private const val RING = 2
private const val TWO_RINGS = 3
private const val MANY_RINGS = 4
private const val SPIRAL = 5
private const val SUNFLOWER = 6
private const val HEART = 7
private const val STAR = 8
private const val TRIANGLE = 9
private const val DIAMOND = 10
private const val SQUARE = 11
private const val FLOWER = 12
private const val INFINITY = 13
private const val V_SHAPE = 14
private const val CROSS = 15
private const val ARCH = 16
private const val WAVE_LINE = 17
private const val ZIGZAG = 18
private const val ROW = 19
private const val COLUMN = 20
private const val DIAGONAL = 21
private const val SCATTERED = 22
private const val PYRAMID = 23

/** How each copy moves ("move"). */
private const val HOP = 1
private const val SWAY = 2
private const val SPIN = 3
private const val PULSE = 4
private const val BLINK = 5
private const val TURN_OVER = 6
private const val SQUASH = 7
private const val CIRCLE = 8
private const val ALONG = 9
private const val WHEEL = 10
private const val BREATHE = 11
private const val POP = 12
private const val DANCE = 13
private const val SHIVER = 14
private const val FLY_APART = 15

/** Closed lines: the last copy stands beside the first. */
private fun closed(shape: Int) = shape in intArrayOf(RING, HEART, STAR, TRIANGLE, DIAMOND, SQUARE, FLOWER, INFINITY)
/** Lines with two ends (and the spirals, from the middle outward). */
private fun open(shape: Int) = shape in intArrayOf(SPIRAL, SUNFLOWER, V_SHAPE, ARCH, WAVE_LINE, ZIGZAG, ROW, COLUMN, DIAGONAL)

/** The point [u] (0..1) of the way around [corners] (x, y, x, y…), the same length per side. */
private fun along(u: Float, corners: FloatArray, o: FloatArray) {
    val n = corners.size / 2; val q = u * n; val j = floor(q).toInt().coerceIn(0, n - 1); val f = q - j; val k = (j + 1) % n
    o[0] = corners[j * 2] + (corners[k * 2] - corners[j * 2]) * f; o[1] = corners[j * 2 + 1] + (corners[k * 2 + 1] - corners[j * 2 + 1]) * f
}

private val TRIANGLE_AT = floatArrayOf(0f, -1f, 0.95f, 0.75f, -0.95f, 0.75f)
private val DIAMOND_AT = floatArrayOf(0f, -1f, 0.8f, 0f, 0f, 1f, -0.8f, 0f)
private val SQUARE_AT = floatArrayOf(-0.9f, -0.9f, 0.9f, -0.9f, 0.9f, 0.9f, -0.9f, 0.9f)
private val STAR_AT = FloatArray(20) { i -> val a = TAU * (i / 2) / 10f - PIF / 2f; val r = if ((i / 2) % 2 == 0) 1f else 0.42f; r * if (i % 2 == 0) cos(a) else sin(a) }

/** For the curves whose formulas run faster in some places: where along the formula 0..1 of the line's length are. */
private val EVEN: Map<Int, FloatArray> by lazy {
    listOf(HEART, FLOWER, INFINITY, SPIRAL, WAVE_LINE).associateWith { shape ->
        val fine = 720; val far = FloatArray(fine + 1); val o = FloatArray(2); val was = FloatArray(2)
        byFormula(shape, 0f, 0, was)
        for (i in 1..fine) {
            byFormula(shape, i.toFloat() / fine, 0, o)
            far[i] = far[i - 1] + sqrt((o[0] - was[0]) * (o[0] - was[0]) + (o[1] - was[1]) * (o[1] - was[1])); was[0] = o[0]; was[1] = o[1]
        }
        var i = 0
        FloatArray(361) { j ->
            val at = far[fine] * j / 360f
            while (i < fine - 1 && far[i + 1] < at) i++
            (i + ((at - far[i]) / (far[i + 1] - far[i]).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)) / fine
        }
    }
}

/** The point [u] of the line [shape] (-1..1 each way), the same length for the same step; copy [k] for the shapes that turn by it. */
private fun onLine(shape: Int, u: Float, k: Int, o: FloatArray) {
    val even = EVEN[shape] ?: return byFormula(shape, u, k, o)
    val q = u.coerceIn(0f, 1f) * 360f; val j = q.toInt().coerceAtMost(359)
    byFormula(shape, even[j] + (even[j + 1] - even[j]) * (q - j), k, o)
}

private fun byFormula(shape: Int, u: Float, k: Int, o: FloatArray) {
    val a = TAU * u - PIF / 2f
    when (shape) {
        RING -> { o[0] = cos(a); o[1] = sin(a) }
        HEART -> { val h = TAU * u; val s = sin(h); o[0] = s * s * s; o[1] = -(13f * cos(h) - 5f * cos(2f * h) - 2f * cos(3f * h) - cos(4f * h)) / 16f }
        STAR -> along(u, STAR_AT, o)
        TRIANGLE -> along(u, TRIANGLE_AT, o)
        DIAMOND -> along(u, DIAMOND_AT, o)
        SQUARE -> along(u, SQUARE_AT, o)
        FLOWER -> { val r = 0.62f + 0.38f * cos(5f * (a + PIF / 2f)); o[0] = cos(a) * r; o[1] = sin(a) * r }
        INFINITY -> { o[0] = sin(TAU * u); o[1] = sin(2f * TAU * u) * 0.45f }
        SPIRAL -> { val r = 0.08f + 0.92f * u; val w = TAU * 2.25f * sqrt(u); o[0] = cos(w) * r; o[1] = sin(w) * r }
        SUNFLOWER -> { val r = sqrt(u); val w = k * 2.39996f; o[0] = cos(w) * r; o[1] = sin(w) * r }
        V_SHAPE -> { val x = u * 2f - 1f; o[0] = x; o[1] = 0.7f - 1.4f * abs(x) }
        ARCH -> { val w = PIF * (1f + u); o[0] = cos(w); o[1] = sin(w) + 0.5f }
        WAVE_LINE -> { o[0] = u * 2f - 1f; o[1] = sin(TAU * 1.5f * u) * 0.35f }
        ZIGZAG -> { val q = u * 4f; o[0] = u * 2f - 1f; o[1] = (abs((q - 2f * floor(q / 2f)) - 1f) - 0.5f) * 0.9f }
        ROW -> { o[0] = u * 2f - 1f; o[1] = 0f }
        COLUMN -> { o[0] = 0f; o[1] = u * 2f - 1f }
        else -> { o[0] = u * 2f - 1f; o[1] = 0.9f - 1.8f * u }
    }
}

/** Where copy [k] of [nk] stands in the shapes that are no line. */
private inline fun inPlace(shape: Int, k: Int, nk: Int, o: FloatArray, hash: (Int, Int) -> Float) {
    when (shape) {
        GRID, HONEYCOMB -> {
            val cols = ceil(sqrt(nk.toFloat())).toInt().coerceAtLeast(1); val rows = (nk + cols - 1) / cols
            val r = k / cols; val c = k % cols; val inRow = if (r == rows - 1) nk - r * cols else cols
            val gap = 2f / cols
            o[0] = (c - (inRow - 1) / 2f) * gap + if (shape == HONEYCOMB) (if (r % 2 == 0) -0.25f else 0.25f) * gap else 0f
            o[1] = (r - (rows - 1) / 2f) * gap * if (shape == HONEYCOMB) 0.87f else 1f
        }
        TWO_RINGS -> {
            val inner = nk / 3; val out = k >= inner
            val a = TAU * (if (out) (k - inner).toFloat() / (nk - inner) else k.toFloat() / max(1, inner)) - PIF / 2f
            val r = if (out) 1f else 0.5f; o[0] = cos(a) * r; o[1] = sin(a) * r
        }
        MANY_RINGS -> {
            // 1, 6, 12, 18… from the middle outward
            var ring = 0; var from = 0
            while (k >= from + max(1, ring * 6)) { from += max(1, ring * 6); ring++ }
            var last = 0; var sum = 1
            while (sum < nk) { last++; sum += last * 6 }
            val inRing = min(max(1, ring * 6), nk - from); val a = TAU * (k - from) / inRing - PIF / 2f; val r = ring / max(1f, last.toFloat())
            o[0] = cos(a) * r; o[1] = sin(a) * r
        }
        CROSS -> { val arm = k % 4; val f = (k / 4 + 1f) / ((nk + 3) / 4); o[0] = f * if (arm % 2 == 0) -1f else 1f; o[1] = f * if (arm < 2) -1f else 1f }
        PYRAMID -> {
            var rows = 1; while (rows * (rows + 1) / 2 < nk) rows++
            var r = 0; var from = 0
            while (k >= from + r + 1) { from += r + 1; r++ }
            val g = 2f / rows; o[0] = (k - from - r / 2f) * g; o[1] = (r - (rows - 1) / 2f) * g
        }
        else -> { o[0] = hash(k, 1) * 2f - 1f; o[1] = hash(k, 2) * 2f - 1f }
    }
}

/** The formations as they are drawn, for their icons. */
object CopyFormations {
    /** Where [n] copies stand in formation [shape]: x, y, x, y… of -1..1. */
    fun places(shape: Int, n: Int): FloatArray {
        val out = FloatArray(n * 2); val o = FloatArray(2)
        for (k in 0 until n) {
            if (closed(shape)) onLine(shape, k.toFloat() / n, k, o) else if (open(shape)) onLine(shape, (k + 0.5f) / n, k, o) else inPlace(shape, k, n, o) { a, b -> hash01(a, b, 5) }
            out[2 * k] = o[0]; out[2 * k + 1] = o[1]
        }
        return out
    }
}

internal fun GenReg.copyFormationFx() {
    fx(
        EffectType.COPY_FORMATION, "Copy formation", EffectGroup.DISTORT,
        "Copies stand in a shape (a grid, ring, heart, star, spiral, wave…) and hop, sway, spin or run along it, each a little after the one before.",
        listOf(
            ch("shape", "Formation", 2, "Grid", "Honeycomb", "Ring", "Two rings", "Rings in rings", "Spiral", "Sunflower", "Heart", "Star", "Triangle", "Diamond", "Square", "Flower",
                "Infinity", "V", "Cross", "Arch", "Wave", "Zigzag", "Row", "Column", "Diagonal", "Scattered", "Pyramid"),
            n("count", "Copies", 1, 60, 10, TrackHint.PLAIN), size("Copy size", 0.25f), f("spread", "Formation size", 0.1f, 1.5f, 0.8f, TrackHint.WIDTH),
            f("flat", "Lies on the ground", 0f, 1f, 0f, TrackHint.ANGLE), ang(label = "Formation turned", def = 0f),
            ch("move", "Each one", 1, "Stands still", "Hops", "Sways", "Spins", "Pulses", "Blinks", "Turns over", "Squashes", "Goes in circles", "Runs along the formation",
                "Rides around the middle", "Breathes in and out", "Pops up and goes", "Dances", "Shivers", "Flies apart and back"),
            speed("Times / loop", -6, 6, 1), f("power", "How much", 0f, 1f, 0.5f, TrackHint.WIDTH),
            ch("order", "One after the other", 1, "All together", "Along the formation", "From the middle out", "Left to right", "Top to bottom", "Any order", "Every other"),
            f("lag", "Delay", 0f, 1f, 1f, TrackHint.WIDTH),
            ch("sizes", "Sizes", 0, "All the same", "Smaller outward", "Bigger outward", "Big and small", "Every other small", "Smaller along it"),
            ch("face", "Facing", 0, "Upright", "Outward", "To the middle", "Along the formation", "Any way"),
            ch("mirror", "Mirrored", 0, "None", "Every other", "The left half", "Some"),
            ch("look", "Colors", 0, "Its own", "Rainbow", "Two tints", "Two silhouettes", "Rainbow silhouettes", "Every other a silhouette", "Fading along it", "Black and white"),
            b("run", "Colors run along", false), f("edge", "Sticker edge", 0f, 0.3f, 0f, TrackHint.WIDTH), f("fade", "See-through", 0f, 0.9f, 0f, TrackHint.OPACITY),
            ch("layer", "The copies are", 0, "Behind", "In front", "Every other in front"), ch("around", "Around", 0, "The element", "The middle of the frame"), seed(),
        ),
        draw { c, p ->
            val nk = i("count"); val shape = i("shape"); val move = i("move"); val fl = frame
            val r = fmin * 0.5f * p("spread"); val mx0 = if (i("around") == 0) cx else fl.centerX(); val my0 = if (i("around") == 0) cy else fl.centerY()
            // (of the frame, however big the element is)
            val whole = fmin * (0.04f + 0.5f * p("size")) / max(1f, max(bounds.width(), bounds.height()))
            val pw = p("power"); val turned = Math.toRadians(p("angle").toDouble()).toFloat(); val flat = p("flat")
            val run = sp * t; val o = FloatArray(2); val ahead = FloatArray(2)
            class One(val k: Int, val y: Float, val at: Matrix, val edge: Matrix?, val a: Float, val cm: ColorMatrix?)
            val all = ArrayList<One>(nk)
            for (k in 0 until nk) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val f = if (nk > 1) k.toFloat() / (nk - 1) else 0f
                var seen = 1f - p("fade"); var way = 0f
                if (closed(shape) || open(shape)) {
                    val ring = closed(shape)
                    var u = if (ring) k.toFloat() / nk else (k + 0.5f) / nk
                    if (move == ALONG) { u = fr(u + run); if (!ring) seen *= cl(min(u, 1f - u) * min(nk, 12)) }
                    onLine(shape, u, k, o)
                    onLine(shape, if (ring) fr(u + 0.01f) else u + 0.01f, k, ahead)
                    way = Math.toDegrees(atan2(ahead[1] - o[1], ahead[0] - o[0]).toDouble()).toFloat()
                } else {
                    inPlace(shape, k, nk, o) { a, b -> hash(a, b) }
                    if (shape == TWO_RINGS || shape == MANY_RINGS) way = Math.toDegrees(atan2(o[0], -o[1]).toDouble()).toFloat()
                    // (what is no line goes by sideways)
                    if (move == ALONG) { val q = fr((o[0] + 1.15f) / 2.3f + run); o[0] = q * 2.3f - 1.15f; seen *= cl(min(q, 1f - q) * 10f) }
                }
                val far = min(1f, sqrt(o[0] * o[0] + o[1] * o[1]))
                val late = p("lag") * when (i("order")) {
                    0 -> 0f; 1 -> k.toFloat() / nk; 2 -> far; 3 -> (o[0] + 1f) / 2f; 4 -> (o[1] + 1f) / 2f; 5 -> hash(k, 3); else -> (k % 2) * 0.5f
                }
                // (moving along or riding around, a copy's place says nothing steady about its turn)
                val ph = if (move == ALONG || move == WHEEL) run else run - late
                val wave = if (sp == 0) 0f else sin(TAU * ph)
                var x = o[0]; var y = o[1]
                if (move == BREATHE) { val g = 1f + 0.6f * pw * wave; x *= g; y *= g }
                if (move == FLY_APART && sp != 0) { val e = (1f - cos(TAU * ph)) / 2f; x *= 1f + 2f * pw * e; y *= 1f + 2f * pw * e; seen *= 1f - 0.6f * e }
                val spun = turned + if (move == WHEEL) TAU * run else 0f
                val rx = x * cos(spun) - y * sin(spun); val ry = x * sin(spun) + y * cos(spun)
                val out = Math.toDegrees(atan2(ry, rx).toDouble()).toFloat()
                var px = mx0 + rx * r; var py = my0 + ry * r * (1f - 0.75f * flat); val ground = py
                var s = whole * (1f + 0.5f * flat * ry)
                s *= when (i("sizes")) { 1 -> 1f - 0.65f * far; 2 -> 0.35f + 0.65f * far; 3 -> 0.45f + 0.9f * hash(k, 4); 4 -> if (k % 2 == 0) 1.1f else 0.55f; 5 -> 1f - 0.75f * f; else -> 1f }
                val h = bounds.height() * s
                var rot = when (i("face")) { 1 -> out + 90f; 2 -> out - 90f; 3 -> way + Math.toDegrees(spun.toDouble()).toFloat(); 4 -> 360f * hash(k, 5); else -> 0f }
                var wx = 1f; var wy = 1f
                if (sp != 0) when (move) {
                    HOP -> { val up = max(0f, wave); py -= up * h * pw; if (up == 0f) wy = 1f + 0.12f * pw * wave }
                    SWAY -> rot += 50f * pw * wave
                    SPIN -> rot += 360f * ph
                    PULSE -> s *= 1f + 0.7f * pw * wave
                    BLINK -> seen *= 1f - pw * 2f * sm(-0.3f, 0.3f, wave) * 0.5f
                    TURN_OVER -> wx = cos(TAU * ph)
                    SQUASH -> { wy = 1f + 0.5f * pw * wave; wx = 1f - 0.3f * pw * wave }
                    CIRCLE -> { px += cos(TAU * ph) * h * 0.6f * pw; py += wave * h * 0.6f * pw }
                    POP -> { val q = fr(ph); s *= easeOutBack(sm(0f, 0.15f, q)) * (1f - sm(0.55f + 0.35f * pw, 0.65f + 0.35f * pw, q)) }
                    DANCE -> { py -= abs(sin(TAU * ph)) * h * 0.35f * pw; rot += 32f * pw * wave; wx = if (cos(TAU * ph) < 0f) -1f else 1f }
                    SHIVER -> { px += (sin(TAU * (7 * run + hash(k, 6))) + sin(TAU * (11 * run + hash(k, 7)))) * h * 0.06f * pw; rot += sin(TAU * (9 * run + hash(k, 8))) * 14f * pw }
                }
                if (when (i("mirror")) { 1 -> k % 2 == 1; 2 -> o[0] < -0.001f; 3 -> hash(k, 9) < 0.5f; else -> false }) wx = -wx
                if (seen <= 0.003f || s <= 0.003f || abs(wx) < 0.01f) continue
                // the colors go round, so that they can run along without a jump
                val hue = fr(k.toFloat() / nk + if (p("run") > 0.5f) -n * t else 0f); val two = 0.5f - 0.5f * cos(TAU * hue)
                val cm = when (i("look")) {
                    1 -> hueCm(360f * hue)
                    2 -> tintMx(mix(col("c1"), col("c2"), two), 0.75f)
                    3 -> solidCm(if (p("run") > 0.5f) mix(col("c1"), col("c2"), two) else if (k % 2 == 0) col("c1") else col("c2"))
                    4 -> solidCm(fromHsv(hue, 0.75f, 1f))
                    5 -> if (k % 2 == 1) solidCm(col("c1")) else null
                    6 -> { seen *= 1f - 0.88f * if (p("run") > 0.5f) two else f; null }
                    7 -> ColorMatrix().apply { setSaturation(0f) }
                    else -> null
                }
                fun placed(more: Float) = Matrix().apply {
                    postTranslate(-bounds.centerX(), -bounds.centerY()); postScale(s * wx * more, s * wy * more); if (rot != 0f) postRotate(rot); postTranslate(px, py)
                }
                all += One(k, ground, placed(1f), if (p("edge") > 0f) placed(1f + p("edge")) else null, cl(seen), cm)
            }
            // on the ground the nearer ones stand in front
            if (flat > 0f) all.sortBy { it.y }
            fun some(front: Boolean) {
                for (q in all) {
                    if (when (i("layer")) { 0 -> front; 1 -> !front; else -> (q.k % 2 == 1) != front }) continue
                    q.edge?.let { lay(c, p, it, q.a, solidCm(col("edgeC"))) }
                    lay(c, p, q.at, q.a, q.cm)
                }
            }
            some(false)
            lay(c, p)
            some(true)
            true
        },
        colors = listOf(col("c1", "First color", 0xFFFF4FA3), col("c2", "Second color", 0xFF35C8FF), col("edgeC", "Sticker edge", 0xFFFFFFFF)), clip = false, anchor = "Middle of the formation",
    )
}

private fun Gx.mix(a: Int, b: Int, k: Float) = rgb((A(a) + (A(b) - A(a)) * k).toInt(), lerp(rf(a), rf(b), k), lerp(gf(a), gf(b), k), lerp(bf(a), bf(b), k))
