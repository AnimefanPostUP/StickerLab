package com.subspace.stickerlab.data

/**
 * The color stops of a Gradient effect, kept in its values like every other effect setting (so
 * links, curves, copy / paste and global values work on them): "n" stops used, stop i at position
 * "s<i>" (0..1) with color "c<i>".
 *
 * The gradients in waves ([WAVES]) count theirs from 1: "count" colors "c1"…, spread evenly, unless
 * [PLACED] says for how many of them the places "s1"… were set.
 */
object Gradients {
    const val MAX_STOPS = 8

    const val PLACED = "placed"
    private val WAVES = setOf(EffectType.WAVE_GRADIENT, EffectType.WAVE_GRADIENT_BG)

    data class Stop(val pos: Float, val color: Int)

    /** Whether an effect of [type] has stops (and with them the Gradient Editor). */
    fun has(type: EffectType) = type == EffectType.GRADIENT || type in WAVES

    private fun first(m: Effect) = if (m.type in WAVES) 1 else 0

    /** The keys of the color and the place of stop [i] of [m]. */
    fun colorKey(m: Effect, i: Int) = "c${i + first(m)}"
    fun placeKey(m: Effect, i: Int) = "s${i + first(m)}"

    /** Whether [m] uses its color [key] now: a gradient's only up to the last of its stops. */
    fun shows(m: Effect, key: String): Boolean {
        if (m.type !in WAVES || key.length != 2 || key[0] != 'c') return true
        return (key[1].digitToIntOrNull() ?: return true) <= count(m)
    }

    /** The stops of [m] in the order they are stored (the editor keeps them by index). */
    fun stops(m: Effect): List<Stop> {
        val n = count(m)
        val even = m.type in WAVES && m.i(PLACED) != n
        return (0 until n).map { i -> Stop(if (even) i / (n - 1f) else m.p(placeKey(m, i)).coerceIn(0f, 1f), m.c(colorKey(m, i))) }
    }

    /** The stops sorted by position (for drawing). */
    fun sorted(m: Effect): List<Stop> = stops(m).sortedBy { it.pos }

    fun count(m: Effect) = m.i(if (m.type in WAVES) "count" else "n").coerceIn(2, MAX_STOPS)

    /** [m] with [stops] (at most [MAX_STOPS], at least 2). */
    fun withStops(m: Effect, stops: List<Stop>): Effect {
        val st = stops.take(MAX_STOPS)
        if (st.size < 2) return m
        val n = if (m.type in WAVES) "count" else "n"
        val oldP = setOf(n) + (0 until MAX_STOPS).map { placeKey(m, it) }
        val oldC = (0 until MAX_STOPS).map { colorKey(m, it) }.toSet()
        val params = m.params.filterKeys { it !in oldP }.toMutableMap()
        val colors = m.colors.filterKeys { it !in oldC }.toMutableMap()
        params[n] = st.size.toFloat()
        if (m.type in WAVES) params[PLACED] = st.size.toFloat()
        st.forEachIndexed { i, s -> params[placeKey(m, i)] = s.pos.coerceIn(0f, 1f); colors[colorKey(m, i)] = s.color }
        return m.copy(params = params, colors = colors)
    }

    /** The color at [x] (0..1) between [sorted] stops, as the renderer draws it. */
    fun colorAt(sorted: List<Stop>, x: Float): Int {
        if (sorted.isEmpty()) return 0
        if (x <= sorted.first().pos) return sorted.first().color
        if (x >= sorted.last().pos) return sorted.last().color
        for (k in 0 until sorted.size - 1) {
            val a = sorted[k]; val b = sorted[k + 1]
            if (x <= b.pos) {
                val f = if (b.pos - a.pos < 1e-6f) 1f else (x - a.pos) / (b.pos - a.pos)
                return lerpArgb(a.color, b.color, f)
            }
        }
        return sorted.last().color
    }

    fun lerpArgb(a: Int, b: Int, f: Float): Int {
        fun ch(sh: Int) = Math.round(((a ushr sh) and 0xFF) + (((b ushr sh) and 0xFF) - ((a ushr sh) and 0xFF)) * f).coerceIn(0, 255)
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Ready-made gradients (name → colors, spread evenly). */
    val PRESETS: List<Pair<String, List<Int>>> = listOf(
        "Sunset" to listOf(0xFF2B1055, 0xFFD53A9D, 0xFFFF8C42, 0xFFFFE66D),
        "Ocean" to listOf(0xFF0B3D91, 0xFF1E90FF, 0xFF7FFFD4),
        "Neon" to listOf(0xFFFF00E5, 0xFF7C4DFF, 0xFF00E5FF),
        "Fire" to listOf(0xFF3D0000, 0xFFFF3D00, 0xFFFFC400, 0xFFFFFFE0),
        "Rainbow" to listOf(0xFFFF0040, 0xFFFF9900, 0xFFFFEE00, 0xFF33DD33, 0xFF0099FF, 0xFF8833FF, 0xFFFF0040),
        "Gold" to listOf(0xFF7A5200, 0xFFFFD700, 0xFFFFF4B0, 0xFFB8860B),
        "Mint" to listOf(0xFF00C9A7, 0xFF92FE9D),
        "Fade" to listOf(0xFFFFFFFF, 0x00FFFFFF),
        "Shadow" to listOf(0x00000000, 0xCC000000),
    ).map { (n, c) -> n to c.map { it.toInt() } }

    fun even(colors: List<Int>): List<Stop> = colors.take(MAX_STOPS).let { c -> c.mapIndexed { i, col -> Stop(if (c.size == 1) 0f else i / (c.size - 1f), col) } }
}

/**
 * The points of a Curves effect (gradation curve), in its values: per channel ([CHANNELS]: "m" =
 * all, then red, green, blue) "<ch>n" points "<ch>x<i>" / "<ch>y<i>" (0..1, input → output). The
 * curve through them is smooth and never overshoots (monotone cubic), flat beyond the ends.
 */
object Curves {
    val CHANNELS = listOf("m", "r", "g", "b")
    val CHANNEL_LABELS = listOf("RGB", "Red", "Green", "Blue")
    const val MAX_POINTS = 8

    data class Pt(val x: Float, val y: Float)

    /** The points of channel [ch] in stored order. */
    fun points(m: Effect, ch: String): List<Pt> =
        (0 until m.i("${ch}n").coerceIn(2, MAX_POINTS)).map { i -> Pt(m.p("${ch}x$i").coerceIn(0f, 1f), m.p("${ch}y$i").coerceIn(0f, 1f)) }

    fun withPoints(m: Effect, ch: String, pts: List<Pt>): Effect {
        val p = pts.take(MAX_POINTS)
        if (p.size < 2) return m
        val old = setOf("${ch}n") + (0 until MAX_POINTS).flatMap { listOf("${ch}x$it", "${ch}y$it") }
        val params = m.params.filterKeys { it !in old }.toMutableMap()
        params["${ch}n"] = p.size.toFloat()
        p.forEachIndexed { i, q -> params["${ch}x$i"] = q.x.coerceIn(0f, 1f); params["${ch}y$i"] = q.y.coerceIn(0f, 1f) }
        return m.copy(params = params)
    }

    /** True when channel [ch] is the straight line (changes nothing). */
    fun isIdentity(pts: List<Pt>): Boolean = pts.all { kotlin.math.abs(it.x - it.y) < 1e-4f }

    /** A function through [pts] (sorted by x; duplicate x keep the last), see [Curves]. */
    fun spline(pts: List<Pt>): (Float) -> Float {
        val s = pts.sortedBy { it.x }.fold(ArrayList<Pt>()) { acc, p -> if (acc.isNotEmpty() && p.x - acc.last().x < 1e-4f) acc[acc.size - 1] = p else acc += p; acc }
        if (s.size == 1) return { s[0].y }
        val n = s.size
        val d = FloatArray(n - 1) { (s[it + 1].y - s[it].y) / (s[it + 1].x - s[it].x) }
        // Fritsch–Carlson tangents: no overshoot between points
        val m = FloatArray(n)
        m[0] = d[0]; m[n - 1] = d[n - 2]
        for (i in 1 until n - 1) m[i] = if (d[i - 1] * d[i] <= 0f) 0f else (d[i - 1] + d[i]) / 2f
        for (i in 0 until n - 1) {
            if (d[i] == 0f) { m[i] = 0f; m[i + 1] = 0f; continue }
            val a = m[i] / d[i]; val b = m[i + 1] / d[i]
            val h = a * a + b * b
            if (h > 9f) { val t = 3f / kotlin.math.sqrt(h); m[i] = t * a * d[i]; m[i + 1] = t * b * d[i] }
        }
        return { x ->
            when {
                x <= s[0].x -> s[0].y
                x >= s[n - 1].x -> s[n - 1].y
                else -> {
                    var k = 0
                    while (k < n - 2 && x > s[k + 1].x) k++
                    val h = s[k + 1].x - s[k].x
                    val t = (x - s[k].x) / h
                    val t2 = t * t; val t3 = t2 * t
                    ((2 * t3 - 3 * t2 + 1) * s[k].y + (t3 - 2 * t2 + t) * h * m[k] + (-2 * t3 + 3 * t2) * s[k + 1].y + (t3 - t2) * h * m[k + 1]).coerceIn(0f, 1f)
                }
            }
        }
    }

    /** Lookup of [pts]: 0..255 → 0..255. */
    fun table(pts: List<Pt>): IntArray {
        val f = spline(pts)
        return IntArray(256) { i -> Math.round(f(i / 255f) * 255f).coerceIn(0, 255) }
    }

    /**
     * The tables of [m] per output channel (red, green, blue): the channel's own curve after the
     * all-channel one, mixed with the unchanged value by the strength.
     */
    fun tables(m: Effect): Array<IntArray> {
        val master = table(points(m, "m"))
        val k = m.p("amount").coerceIn(0f, 1f)
        return Array(3) { c ->
            val own = table(points(m, CHANNELS[c + 1]))
            IntArray(256) { i -> Math.round(i + (own[master[i]] - i) * k).coerceIn(0, 255) }
        }
    }

    /** Ready-made curves for all channels. */
    val PRESETS: List<Pair<String, List<Pt>>> = listOf(
        "Straight" to listOf(Pt(0f, 0f), Pt(1f, 1f)),
        "Contrast" to listOf(Pt(0f, 0f), Pt(0.25f, 0.17f), Pt(0.75f, 0.83f), Pt(1f, 1f)),
        "Strong S" to listOf(Pt(0f, 0f), Pt(0.25f, 0.08f), Pt(0.75f, 0.92f), Pt(1f, 1f)),
        "Fade" to listOf(Pt(0f, 0.16f), Pt(0.5f, 0.52f), Pt(1f, 0.92f)),
        "Brighten" to listOf(Pt(0f, 0f), Pt(0.45f, 0.62f), Pt(1f, 1f)),
        "Darken" to listOf(Pt(0f, 0f), Pt(0.55f, 0.38f), Pt(1f, 1f)),
        "Invert" to listOf(Pt(0f, 1f), Pt(1f, 0f)),
        "Solarize" to listOf(Pt(0f, 0f), Pt(0.5f, 1f), Pt(1f, 0f)),
    )
}

/** The looks of the Photo filter effect (see the renderer for what each does). */
object Filters {
    val LOOKS = listOf("Black & white", "Sepia", "Warm", "Cool", "Vintage", "Noir", "Night vision", "Thermal", "Polaroid", "Cross process", "Faded", "Infrared", "Bleach bypass", "Teal & orange", "Lomo", "Day for night")
}
