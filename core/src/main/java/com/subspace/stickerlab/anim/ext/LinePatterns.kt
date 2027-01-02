package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * How thick the lines of a pattern are and what each of them looks like: one line, a double one, dashes, dots, waves, or one put
 * together by the user ("Own"). The first two settings of every effect made of lines, grids, rings or stripes.
 */

private const val OWN_PATTERN = 8

/** "Line thickness", "Line pattern" and what an own pattern is made of (shown only for it). */
internal fun GenReg.linePattern(): List<ParamSpec> {
    val own: ((String) -> Float) -> Boolean = { k -> Math.round(k("pattern")) == OWN_PATTERN }
    fun o(key: String, label: String, max: Float, def: Float, track: TrackHint) =
        ParamSpec(key, label, 0f, max, def, ParamKind.FLOAT, track = track, visible = own, format = if (max > 1f) "×%.2f" else null)
    return listOf(
        lineW(),
        ch("pattern", "Line pattern", 0, "As made", "Thick and thin", "Double", "Triple", "Dashed", "Dotted", "Wavy", "Zigzag", "Own"),
        o("line1", "Line 1", 3f, 0.5f, TrackHint.WIDTH), o("line2", "Line 2", 3f, 1f, TrackHint.WIDTH), o("line3", "Line 3", 3f, 0.5f, TrackHint.WIDTH),
        o("gaps", "Gaps", 1f, 0f, TrackHint.WIDTH), o("bend", "Waves", 1f, 0f, TrackHint.PLAIN),
    )
}

/** The line settings of one frame, read once: the pictures are filled by several threads. */
internal class LinePattern(g: Gx, patterns: Boolean) {
    /** The thickness, × what the effect draws. */
    val w = g.p("lineW").let { if (it <= 0f) 1f else it }
    private val kind = if (patterns) g.i("pattern") else 0
    private val own = floatArrayOf(g.p("line1"), g.p("line2"), g.p("line3"))
    private val gaps = if (kind == OWN_PATTERN) g.p("gaps") else if (kind == 4) 0.45f else 0f
    private val bend = if (kind == OWN_PATTERN) g.p("bend") * 0.3f else if (kind == 6 || kind == 7) 0.16f else 0f
    /** Exactly what the effect drew before it had these settings. */
    val plain get() = w == 1f && kind == 0

    private fun fr(v: Float) = v - floor(v)
    private fun sm(e0: Float, e1: Float, v: Float): Float { val k = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    private fun edge(d: Float, outer: Float, inner: Float, rel: Float): Float {
        val k = w * rel
        if (k <= 0f) return 0f
        val o = if (k == 1f) outer else min(outer * k, 0.52f)
        val i = if (k == 1f) inner else max(0f, o - (outer - inner) * min(1f, k))
        return sm(o, i, d)
    }

    /** A seam of a thickness alone: [d] = the distance off it, full up to [inner], gone at [outer]. */
    fun edge(outer: Float, inner: Float, d: Float) = if (w == 1f) sm(outer, inner, d) else sm(outer * w, inner * min(1f, w), d)

    /**
     * How much the lines cover at [u] (across them: one line for every 1, its middle at .5) and [v] (along them, in the same unit;
     * [vs] = how long one of [v] is where it is not). A line fades from [inner] to [outer] off its middle. What repeats along it
     * does so a whole number of times per 1, so that lines closing round a shape meet.
     */
    fun cover(u: Float, v: Float, outer: Float, inner: Float, vs: Float = 1f): Float {
        val q = fr(if (bend == 0f) u else u + bend * if (kind == 7) abs(fr(v) - 0.5f) * 4f - 1f else sin(TAU * v))
        return at(q - 0.5f, v, outer, inner, vs)
    }

    /** The same for a single line: [d] off its middle (-.5 to .5 is its own room). */
    fun one(d: Float, v: Float, outer: Float, inner: Float, vs: Float = 1f): Float {
        val q = if (bend == 0f) d else d + bend * if (kind == 7) abs(fr(v) - 0.5f) * 4f - 1f else sin(TAU * v)
        return if (abs(q) >= 0.5f) 0f else at(q, v, outer, inner, vs)
    }

    private fun at(d: Float, v: Float, outer: Float, inner: Float, vs: Float): Float {
        val o = outer * w; val a = abs(d)
        return when (kind) {
            1 -> { // (the thin one has to fit between the thick ones)
                val k = if (o > 0.2f) 1f else 1.35f
                max(edge(a, outer, inner, k), edge(0.5f - a, outer, inner, min(0.45f, max(0.04f, (0.5f - o * k) * 0.5f / o))))
            }
            2 -> { val off = (o * 1.3f).coerceIn(0.1f, 0.25f); edge(abs(a - off), outer, inner, min(0.55f, off * 0.75f / o)) }
            3 -> { val off = (o * 2f).coerceIn(0.14f, 0.33f); val k = min(0.5f, off * 0.4f / o); max(edge(a, outer, inner, k), edge(abs(a - off), outer, inner, k)) }
            5 -> { // (as far apart as they are large)
                val n = floor(1f / max(0.2f, min(1f, o * 3.2f))).coerceAtLeast(1f)
                val b = (fr(v * n) - 0.5f) / n * vs
                edge(sqrt(d * d + b * b), outer, inner, 1.25f)
            }
            OWN_PATTERN -> max(edge(a, outer, inner, own[1]), max(edge(abs(d + 0.27f), outer, inner, own[0]), edge(abs(d - 0.27f), outer, inner, own[2]))) * gate(v)
            else -> edge(a, outer, inner, 1f) * if (gaps > 0f) gate(v) else 1f
        }
    }

    private fun gate(v: Float): Float {
        if (gaps <= 0f) return 1f
        val len = (1f - gaps * 0.85f) * 0.5f
        return sm(len + 0.04f, len - 0.04f, abs(fr(v * 2f) - 0.5f))
    }

    /**
     * Stripes side by side: [q] (0..1) over the ground and two stripes from [from] to 1, the second from [mid] on. 0 = the ground, else
     * how much there is of a stripe; negative in the second one.
     */
    fun stripes(q: Float, v: Float, from: Float, mid: Float): Float {
        if (plain) return if (q < from) 0f else if (q < mid) 1f else -1f
        val half = (1f - from) / 2f; val c = 1f - half
        val u = q - c + 0.5f
        val k = cover(u, v, half, half * 0.94f)
        return if (fr(u) - 0.5f < mid - c) k else -k
    }
}

/** A backdrop of lines: [patterns] = they can also be drawn in other ways than one by one ([linePattern]), else only thicker and thinner. */
internal fun GenReg.linesBg(
    type: EffectType, label: String, about: String, c1: Long, c2: Long, c3: Long, names: List<String>, patterns: Boolean = true, move: String = "Speed / loop",
    fn: Gx.(Float, Float, LinePattern) -> Int,
) = fx(
    type, label, EffectGroup.BACKGROUND, about,
    listOf(amount("Strength", 1f), size(), speed(move, -4, 4, 1)) + if (patterns) linePattern() else listOf(lineW()),
    field(160) { if (amt <= 0f) null else { val lp = LinePattern(this, patterns); FieldFn { x, y -> fade(fn(x, y, lp), amt) } } },
    colors = listOf(col("c1", names[0], c1), col("c2", names[1], c2), col("c3", names[2], c3)),
    blend = ModBlend.OVER, clip = false,
)
