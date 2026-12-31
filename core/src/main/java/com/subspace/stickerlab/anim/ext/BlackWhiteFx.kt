package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Black and white in every way one effect can do it: which colors come out light (as a lens filter on black and white film),
 * its tones, what it is drawn with (dots, lines, hatching, dither…), grain and light that change, and colors that stay.
 * The same sum on the CPU ([BlackWhite.at]) and as a shader ([BLACK_WHITE_PORT]).
 */

/** How much red, green and blue count, per "Seen through" (after them: the lightest and the darkest of the three). */
private val SEEN = arrayOf(
    floatArrayOf(0.299f, 0.587f, 0.114f), floatArrayOf(0.34f, 0.33f, 0.33f), floatArrayOf(0.9f, 0.1f, 0f), floatArrayOf(0.62f, 0.36f, 0.02f),
    floatArrayOf(0.45f, 0.5f, 0.05f), floatArrayOf(0.05f, 0.9f, 0.05f), floatArrayOf(0.02f, 0.13f, 0.85f), floatArrayOf(-0.2f, 1.6f, -0.4f),
)
private val LIGHTEST = SEEN.size
private const val DOTS = 1; private const val LINES = 2; private const val HATCH = 3; private const val SQUARES = 4; private const val DITHER = 5
private const val STIPPLE = 6; private const val WAVES = 7; private const val RINGS = 8

private fun fr(v: Float) = v - floor(v)
/** 0 in the middle between two whole numbers, 1 at them. */
private fun saw(v: Float) = abs(2f * fr(v) - 1f)

/** What the sum needs, worked out once a frame. */
private class BlackWhite(g: Gx) {
    val seen = g.i("seen").coerceIn(0, LIGHTEST + 1)
    val w = SEEN.getOrElse(seen) { SEEN[0] }
    /** 0 = weighed ([w]), 1 = the lightest, 2 = the darkest. */
    val pick = max(0, seen - LIGHTEST + 1)
    val reds = g.p("reds"); val greens = g.p("greens"); val blues = g.p("blues")
    val gamma = 2f.pow(-1.6f * g.p("mid")); val contrast = g.p("contrast")
    val light = 0.5f + 0.6f * g.p("bright") + g.p("flicker") * 0.16f * (sin(TAU * 3 * g.t) + 0.6f * sin(TAU * 7 * g.t + 1f) + 0.5f * sin(TAU * 11 * g.t + 2f))
    val solar = g.p("solar"); val negative = g.p("negative"); val corners = g.p("corners")
    val grain = g.p("grain") * 0.7f; val grainPx = max(1f, g.p("grainSize") * g.u / 540f)
    val grainAt = if (g.sp == 0) 0 else g.step(g.n)
    val tones = g.i("tones")
    val drawn = g.i("drawn"); val size = max(2f, g.p("size") * g.u); val much = g.p("much")
    private val dir = Math.toRadians(g.p("angle").toDouble()).toFloat()
    val dx = cos(dir); val dy = sin(dir)
    // (what stands on a grid of 4 by 4 has to move by as much)
    val run = fr(g.i("run") * g.t) * if (drawn == DITHER) 4f else 1f
    val soft = 0.5f * g.p("softly") + (0.9f / size).coerceIn(0.01f, 0.4f)
    val sweep = g.p("sweep"); val sweepAt = -1.7f + 3.4f * g.t
    val keep = g.p("keep"); val hue = g.p("hue") / 360f; val wide = g.p("wide")
    val left = g.p("left").let { l -> l + (1f - l) * g.i("back").let { if (it == 0) 0f else 0.5f - 0.5f * cos(TAU * it * g.t) } }
    val black = g.p("black"); val white = g.p("white")
    val dark = g.col("dark"); val bright = g.col("light")
}

private fun Gx.blackWhite(): PixFn {
    val s = BlackWhite(this); val k = amt; val hs = FloatArray(3)
    return PixFn { c, x, y ->
        val r = rf(c); val g = gf(c); val b = bf(c)
        var l = when (s.pick) { 1 -> max(r, max(g, b)); 2 -> min(r, min(g, b)); else -> r * s.w[0] + g * s.w[1] + b * s.w[2] }
        l += s.reds * max(0f, r - max(g, b)) + s.greens * max(0f, g - max(r, b)) + s.blues * max(0f, b - max(r, g))
        l = (cl(l).pow(s.gamma) - 0.5f) * s.contrast + s.light
        val px = x + 0.5f - cx; val py = y + 0.5f - cy
        val far = sqrt(px * px + py * py) / rad
        if (s.sweep > 0f) { val d = (px * 0.8f + py * 0.6f) / rad - s.sweepAt; l += s.sweep * 0.6f * exp(-d * d * 14f) }
        l = cl(l)
        l += (1f - abs(2f * l - 1f) - l) * s.solar
        l += (1f - 2f * l) * s.negative
        if (s.corners > 0f) l *= 1f - s.corners * sm(0.45f, 1.45f, far)
        if (s.grain > 0f) l += (hash(floor(x / s.grainPx).toInt(), floor(y / s.grainPx).toInt(), s.grainAt) - 0.5f) * s.grain
        l = cl(l)
        if (s.tones > 1) l = min(floor(l * s.tones), s.tones - 1f) / (s.tones - 1f)
        if (s.drawn > 0) {
            val u = (px * s.dx + py * s.dy) / s.size + s.run; val v = (py * s.dx - px * s.dy) / s.size
            // where the paper stays only with more light than this
            val q = when (s.drawn) {
                DOTS -> 0.5f + 0.25f * (cos(TAU * u) + cos(TAU * v))
                LINES -> saw(u)
                HATCH -> max(max(1f - 1.7f * saw(u + 0.5f), 0.72f - 1.7f * saw(v + 0.5f)), max(0.45f - 1.7f * saw((u + v) * 0.5f + 0.5f), 0.1f))
                SQUARES -> max(saw(u), saw(v))
                DITHER -> bayer(u, v)
                STIPPLE -> hash(floor(u).toInt(), floor(v).toInt(), 3)
                WAVES -> saw(u + 0.3f * sin(TAU * v * 0.25f))
                else -> saw(far * rad / s.size - s.run)
            }
            l += (sm(-s.soft, s.soft, l - (0.02f + 0.96f * q)) - l) * s.much
        }
        l = s.black + l * (s.white - s.black)
        val gray = rgb(255, lerp(rf(s.dark), rf(s.bright), l), lerp(gf(s.dark), gf(s.bright), l), lerp(bf(s.dark), bf(s.bright), l))
        var stays = s.left
        if (s.keep > 0f) { hsv(c, hs); stays = max(stays, s.keep * (1f - sm(s.wide, s.wide + 0.06f, hueDist(hs[0], s.hue))) * sm(0.12f, 0.3f, hs[1])) }
        withA(mixRgb(c, gray, k * (1f - stays)), A(c))
    }
}

private fun two(x: Float, y: Float): Float = fr(floor(x) / 2f + floor(y) * floor(y) * 0.75f)
/** The order a grid of 4 by 4 fills up in (0..1). */
private fun bayer(u: Float, v: Float): Float {
    val x = floor(u) - 4f * floor(u / 4f); val y = floor(v) - 4f * floor(v / 4f)
    return two(x * 0.5f, y * 0.5f) * 0.25f + two(x, y) + 0.03f
}

/** As [blackWhite]. */
internal val BLACK_WHITE_PORT = EffectType.BLACK_WHITE to Port(
    """
    float l = seenBy.w > 1.5 ? min(c.r, min(c.g, c.b)) : seenBy.w > 0.5 ? max(c.r, max(c.g, c.b)) : dot(c.rgb, seenBy.xyz);
    l += own.x * max(0.0, c.r - max(c.g, c.b)) + own.y * max(0.0, c.g - max(c.r, c.b)) + own.z * max(0.0, c.b - max(c.r, c.g));
    l = (pow(clamp(l, 0.0, 1.0), tone.x) - 0.5) * tone.y + tone.z;
    float2 q2 = float2(x, y) + 0.5 + frameOrg - ctr;
    float far = length(q2) / rad;
    if (more.x > 0.0) { float d = dot(q2, float2(0.8, 0.6)) / rad - more.y; l += more.x * 0.6 * exp(-d * d * 14.0); }
    l = clamp(l, 0.0, 1.0);
    l += (1.0 - abs(2.0 * l - 1.0) - l) * tone.w;
    l += (1.0 - 2.0 * l) * own.w;
    if (more.z > 0.0) l *= 1.0 - more.z * smoothstep(0.45, 1.45, far);
    if (gr.x > 0.0) l += (ghash(floor(x / gr.y), floor(y / gr.y), gr.z) - 0.5) * gr.x;
    l = clamp(l, 0.0, 1.0);
    if (more.w > 1.5) l = min(floor(l * more.w), more.w - 1.0) / (more.w - 1.0);
    if (scr.x > 0.5) {
        float a = dot(q2, way.xy) / scr.y + way.z; float b = (q2.y * way.x - q2.x * way.y) / scr.y;
        float q;
        if (scr.x < 1.5) q = 0.5 + 0.25 * (cos(T * a) + cos(T * b));
        else if (scr.x < 2.5) q = bwSaw(a);
        else if (scr.x < 3.5) q = max(max(1.0 - 1.7 * bwSaw(a + 0.5), 0.72 - 1.7 * bwSaw(b + 0.5)), max(0.45 - 1.7 * bwSaw((a + b) * 0.5 + 0.5), 0.1));
        else if (scr.x < 4.5) q = max(bwSaw(a), bwSaw(b));
        else if (scr.x < 5.5) { float2 e = floor(float2(a, b)); e -= 4.0 * floor(e / 4.0); q = bwTwo(e * 0.5) * 0.25 + bwTwo(e) + 0.03; }
        else if (scr.x < 6.5) q = ghash(floor(a), floor(b), 3.0);
        else if (scr.x < 7.5) q = bwSaw(a + 0.3 * sin(T * b * 0.25));
        else q = bwSaw(far * rad / scr.y - way.z);
        l += (smoothstep(-way.w, way.w, l - (0.02 + 0.96 * q)) - l) * scr.z;
    }
    l = stay.z + l * (stay.w - stay.z);
    float stays = scr.w;
    if (stay.x > 0.0) { float3 hs = rgb2hsv(c.rgb); stays = max(stays, stay.x * (1.0 - smoothstep(gr.w, gr.w + 0.06, hueDist(hs.x, stay.y))) * smoothstep(0.12, 0.3, hs.y)); }
    return float4(mix(c.rgb, mix(darkC.rgb, lightC.rgb, l), amt * (1.0 - stays)), c.a);""",
    """
uniform float4 seenBy; uniform float4 own; uniform float4 tone; uniform float4 more; uniform float4 gr; uniform float4 scr; uniform float4 way; uniform float4 stay;
uniform float4 darkC; uniform float4 lightC;
float bwSaw(float v) { return abs(2.0 * fract(v) - 1.0); }
float bwTwo(float2 e) { e = floor(e); return fract(e.x / 2.0 + e.y * e.y * 0.75); }
""",
) { g ->
    val s = BlackWhite(g)
    f4("seenBy", s.w[0], s.w[1], s.w[2], s.pick.toFloat()); f4("own", s.reds, s.greens, s.blues, s.negative)
    f4("tone", s.gamma, s.contrast, s.light, s.solar); f4("more", s.sweep, s.sweepAt, s.corners, s.tones.toFloat())
    f4("gr", s.grain, s.grainPx, s.grainAt.toFloat(), s.wide); f4("scr", s.drawn.toFloat(), s.size, s.much, s.left)
    f4("way", s.dx, s.dy, s.run, s.soft); f4("stay", s.keep, s.hue, s.black, s.white)
    color4("darkC", s.dark); color4("lightC", s.bright)
}

internal fun GenReg.blackWhiteFx() {
    fun ParamSpec.only(on: ((String) -> Float) -> Boolean) = copy(visible = on)
    fun ParamSpec.drawn() = only { it("drawn") > 0.5f }
    fx(
        EffectType.BLACK_WHITE, "Black & white", EffectGroup.COLOR,
        "Black and white in many ways: through a lens filter, soft or hard, with grain, as dots, lines, hatching or dither, and with one color left.",
        listOf(
            ch("seen", "Seen through", 0, "The eye", "No filter", "Red filter", "Orange filter", "Yellow filter", "Green filter", "Blue filter", "Infrared", "Lightest", "Darkest").copy(menu = true),
            amount(def = 1f),
            f("contrast", "Contrast", 0.2f, 4f, 1.1f, TrackHint.CONTRAST, "×%.1f"), f("bright", "Brightness", -1f, 1f, 0f, TrackHint.EXPOSURE), f("mid", "Midtones", -1f, 1f, 0f, TrackHint.EXPOSURE),
            f("black", "Lifted blacks", 0f, 0.6f, 0f, TrackHint.EXPOSURE), f("white", "Whites", 0.4f, 1f, 1f, TrackHint.EXPOSURE),
            f("reds", "Reds lighter", -1f, 1f, 0f), f("greens", "Greens lighter", -1f, 1f, 0f), f("blues", "Blues lighter", -1f, 1f, 0f),
            f("negative", "Negative", 0f, 1f, 0f, TrackHint.INVERT), f("solar", "Solarize", 0f, 1f, 0f, TrackHint.INVERT),
            n("tones", "Gray tones (0 = all)", 0, 12, 0, TrackHint.PLAIN),
            ch("drawn", "Drawn with", 0, "Plain tones", "Dots", "Lines", "Hatching", "Squares", "Dither", "Stipple", "Waves", "Rings").copy(menu = true),
            f("size", "Pattern size", 0.004f, 0.12f, 0.02f, TrackHint.WIDTH, "%.3f").drawn(), ang(def = 45f).drawn(),
            f("much", "Pattern strength", 0f, 1f, 1f).drawn(), f("softly", "Soft edge", 0f, 1f, 0.1f, TrackHint.SOFTNESS).drawn(), n("run", "Pattern moves / loop", -6, 6, 0).drawn(),
            f("grain", "Grain", 0f, 1f, 0f, TrackHint.NOISE), f("grainSize", "Grain size", 1f, 8f, 1.5f, TrackHint.WIDTH, "%.1f").only { it("grain") > 0f },
            speed("Grain changes / loop", 0, 24, 0).only { it("grain") > 0f },
            f("corners", "Dark corners", 0f, 1f, 0f), f("flicker", "Flicker", 0f, 1f, 0f), f("sweep", "Light passes over", 0f, 1f, 0f),
            f("left", "Color left", 0f, 1f, 0f, TrackHint.SATURATION), n("back", "Color comes back / loop", 0, 6, 0),
            f("keep", "One color stays", 0f, 1f, 0f, TrackHint.SATURATION), f("hue", "Hue that stays", 0f, 360f, 0f, TrackHint.HUE, "%.0f°").only { it("keep") > 0f },
            f("wide", "Hues around it", 0.01f, 0.3f, 0.07f, TrackHint.WIDTH).only { it("keep") > 0f },
        ),
        recolor { blackWhite() },
        colors = listOf(col("dark", "Black", 0xFF000000), col("light", "White", 0xFFFFFFFF)),
    )
}
