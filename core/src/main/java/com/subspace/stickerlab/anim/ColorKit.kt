package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Settings many color effects share, each as three pieces that belong together: the settings
 * ([GenReg]), what the CPU kernel asks per pixel (a small class made once per frame) and the AGSL
 * functions of the same meaning with what sets their uniforms. At their defaults all of them give
 * exactly what the effect had without them.
 */

// ---- a pulse that runs across ------------------------------------------------------------------------

/** "spread" and "angle": the pulse of the effect runs across the element instead of coming everywhere at once. */
internal fun GenReg.across(): List<ParamSpec> = listOf(
    f("spread", "Runs across as a wave", 0f, 1f, 0f, TrackHint.WIDTH),
    ang("angle", "Runs toward", 0f).copy(visible = { it("spread") > 0f }),
)

/** [Gx.pulse] and [Gx.osc] of "speed" at a pixel, later the farther it is along [across]'s direction. */
internal class Across(g: Gx) {
    // waves per pixel: up to three of them over the frame
    private val per = g.p("spread") * 3f / g.u
    private val a = Math.toRadians(g.p("angle").toDouble())
    val dx = cos(a).toFloat() * per
    val dy = sin(a).toFloat() * per
    val on = per > 0f
    val turns = g.sp * g.t
    val pulse0 = g.pulse(g.sp)
    val osc0 = g.osc(g.sp)

    /** How far behind this place is, in turns. */
    fun behind(x: Int, y: Int): Float = if (on) x * dx + y * dy else 0f
    fun pulse(x: Int, y: Int): Float = if (on) 0.5f - 0.5f * cos(TAU * (turns - behind(x, y))) else pulse0
    fun osc(x: Int, y: Int): Float = if (on) sin(TAU * (turns - behind(x, y))) else osc0
}

internal const val ACROSS_AGSL = """
uniform float4 acr;
uniform float2 acr0;
float behind(float x, float y) { return x * acr.x + y * acr.y; }
float wpulse(float x, float y) { return acr.w < 0.5 ? acr0.x : 0.5 - 0.5 * cos(T * (acr.z - behind(x, y))); }
float wosc(float x, float y) { return acr.w < 0.5 ? acr0.y : sin(T * (acr.z - behind(x, y))); }
"""

internal fun RuntimeShader.setAcross(g: Gx) {
    val a = Across(g)
    setFloatUniform("acr", a.dx, a.dy, a.turns, if (a.on) 1f else 0f)
    setFloatUniform("acr0", a.pulse0, a.osc0)
}

// ---- parts that take turns ---------------------------------------------------------------------------

/** "split" and "part": rows, squares… are each one step of the effect ahead of the one before. */
internal fun GenReg.partsInTurn(): List<ParamSpec> = listOf(
    ch("split", "Parts take turns", 0, "All at once", "Rows", "Columns", "Squares", "Rings"),
    f("part", "Size of the parts", 0f, 1f, 0.3f, TrackHint.WIDTH).copy(visible = { it("split") > 0.5f }),
)

/** Which part a pixel is in (0 everywhere when all goes at once; may be negative). */
internal class Parts(private val g: Gx) {
    val split = g.i("split")
    val size = (0.03f + g.p("part") * 0.3f) * g.u
    fun at(x: Int, y: Int): Int = when (split) {
        0 -> 0
        1 -> floor(y / size).toInt()
        2 -> floor(x / size).toInt()
        3 -> floor(x / size).toInt() + floor(y / size).toInt()
        else -> floor(sqrt((x - g.cx) * (x - g.cx) + (y - g.cy) * (y - g.cy)) / size).toInt()
    }
}

internal const val PARTS_AGSL = """
uniform float2 prt;
float partOf(float x, float y) {
    if (prt.x < 0.5) return 0.0;
    if (prt.x < 1.5) return floor(y / prt.y);
    if (prt.x < 2.5) return floor(x / prt.y);
    if (prt.x < 3.5) return floor(x / prt.y) + floor(y / prt.y);
    return floor(length(float2(x - ctr.x, y - ctr.y)) / prt.y);
}
float turnOf(float v, float k) { return floor(mod(v + 0.5, k)); }
"""

internal fun RuntimeShader.setParts(g: Gx) {
    val a = Parts(g)
    setFloatUniform("prt", a.split.toFloat(), a.size)
}

// ---- the grayed rest of a picture --------------------------------------------------------------------

/** "dark" and "wash": what becomes of the grayed parts besides gray. */
internal fun GenReg.grayRest(): List<ParamSpec> = listOf(
    f("dark", "Darken the gray", 0f, 1f, 0f, TrackHint.EXPOSURE),
    f("wash", "Tint the gray", 0f, 1f, 0f, TrackHint.SATURATION),
)
internal fun GenReg.grayColor(): ColorSpec = col("rest", "Tint of the gray", 0xFF5B8DEF)

/** A color grayed by k (0..1), with the tint and the shade of [grayRest]. */
internal class GrayRest(private val g: Gx) {
    private val dark = g.p("dark") * 0.85f
    private val wash = g.p("wash")
    private val tint = g.col("rest")
    private val tr = g.rf(tint); private val tg = g.gf(tint); private val tb = g.bf(tint)
    private val plain = dark <= 0f && wash <= 0f
    fun at(c: Int, k: Float): Int {
        val o = g.sat(c, 1f - k)
        if (plain) return o
        val l = 0.2f + g.lum(c); val w = g.cl(k * wash); val d = 1f - k * dark
        return g.rgb(g.A(c), g.lerp(g.rf(o), g.cl(tr * l), w) * d, g.lerp(g.gf(o), g.cl(tg * l), w) * d, g.lerp(g.bf(o), g.cl(tb * l), w) * d)
    }
}

internal const val GRAY_AGSL = """
uniform float2 gry;
uniform float4 gryTint;
float3 grayed(float3 c, float k) {
    float3 o = sat(c, 1.0 - k);
    return mix(o, clamp(gryTint.rgb * (0.2 + lum(c)), 0.0, 1.0), clamp(k * gry.y, 0.0, 1.0)) * (1.0 - k * gry.x);
}
"""

internal fun RuntimeShader.setGray(g: Gx) {
    val c = g.col("rest")
    setFloatUniform("gry", g.p("dark") * 0.85f, g.p("wash"))
    setFloatUniform("gryTint", g.rf(c), g.gf(c), g.bf(c), 1f)
}

// ---- more toward one side ----------------------------------------------------------------------------

/** "slope" and "angle": a value that changes from one side of the element to the other. */
internal fun GenReg.slope(label: String): List<ParamSpec> = listOf(
    f("slope", label, 0f, 1f, 0f, TrackHint.WIDTH),
    ang("angle", "Toward", 90f).copy(visible = { it("slope") > 0f }),
)

/** From −slope / 2 at one side of the element's bounds to slope / 2 at the other. */
internal class Slope(g: Gx) {
    val k = g.p("slope")
    private val a = Math.toRadians(g.p("angle").toDouble())
    private val ca = cos(a).toFloat()
    private val sa = sin(a).toFloat()
    private val per = k / max(1f, abs(g.bounds.width() * ca) + abs(g.bounds.height() * sa))
    val dx = ca * per
    val dy = sa * per
    val off = -(g.bounds.centerX() * dx + g.bounds.centerY() * dy)
    fun at(x: Int, y: Int): Float = if (k <= 0f) 0f else x * dx + y * dy + off
}

internal const val SLOPE_AGSL = """
uniform float4 slp;
float slopeAt(float x, float y) { return slp.w <= 0.0 ? 0.0 : x * slp.x + y * slp.y + slp.z; }
"""

internal fun RuntimeShader.setSlope(g: Gx) {
    val s = Slope(g)
    setFloatUniform("slp", s.dx, s.dy, s.off, s.k)
}

// ---- a part of the rainbow ---------------------------------------------------------------------------

/** "start" and "range": which hues a rainbow has. */
internal fun GenReg.hueRange(): List<ParamSpec> = listOf(
    f("start", "First hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"),
    f("range", "Hue range", 0.05f, 1f, 1f, TrackHint.RAINBOW),
)

/** The hue at q turns; a narrowed range goes there and back, so that a flow stays seamless. */
internal class HueRange(private val g: Gx) {
    val from = g.p("start") / 360f
    val range = g.p("range")
    private val narrow = range < 0.999f
    fun at(q: Float): Float = if (narrow) from + range * (1f - abs(g.fr(q) * 2f - 1f)) else q + from
}

internal const val HUE_RANGE_AGSL = """
uniform float2 hrg;
float hueAt(float q) { return hrg.y < 0.999 ? hrg.x + hrg.y * (1.0 - abs(fract(q) * 2.0 - 1.0)) : q + hrg.x; }
"""

internal fun RuntimeShader.setHueRange(g: Gx) = setFloatUniform("hrg", g.p("start") / 360f, g.p("range"))
