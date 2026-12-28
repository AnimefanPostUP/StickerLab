package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color2Fx.kt` (gradient maps and hue swaps). */
object GpuRecolorsExt2 {
    /** Up to 10 ramp colors in `rp`; [rampAt] is `Gx.rampAt` ([off] = the ramp's first color). */
    private const val RAMP = """
uniform float4 rp[10];
float3 rpAt(int idx) { float3 r = float3(0.0); for (int q = 0; q < 10; q++) { if (q == idx) r = rp[q].rgb; } return r; }
float3 rampAt(float v, int off, int k, bool cyc) {
    if (k == 1) return rpAt(off);
    float pos; int i; float f;
    if (cyc) { pos = fract(v) * float(k); i = int(min(floor(pos), float(k - 1))); f = pos - float(i); }
    else { pos = clamp(v, 0.0, 1.0) * float(k - 1); i = int(min(floor(pos), float(k - 2))); f = pos - float(i); }
    int j = i + 1;
    if (cyc && j >= k) j -= k;
    return mix(rpAt(off + i), rpAt(off + j), f);
}
"""
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + RAMP + uniforms, set)

    private fun RuntimeShader.stops(vararg colors: Int) {
        val a = FloatArray(40)
        for ((i, c) in colors.withIndex()) {
            a[i * 4] = ((c shr 16) and 0xFF) / 255f; a[i * 4 + 1] = ((c shr 8) and 0xFF) / 255f; a[i * 4 + 2] = (c and 0xFF) / 255f; a[i * 4 + 3] = 1f
        }
        setFloatUniform("rp", a)
    }

    private fun pfbm(x: String, y: String) =
        "(gnoise($x, $y, 0.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, 7.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, 13.0) * 0.14)"

    private val RAMP_BODY = """
    float l = lum(c.rgb);
    int md = int(B.x + 0.5);
    if (md == 1) l = l * l * (3.0 - 2.0 * l);
    else if (md == 4) l = l * l * (1.6 - 0.6 * l);
    else if (md == 2) l += (gnoise(x / B.y + 1.5 * cos(T * 2.0 * t), y / B.y + 1.5 * sin(T * 2.0 * t), 0.0) - 0.5) * 0.3 * (0.3 + l) * C.z;
    else if (md == 5) l += 0.1 * sin(T * (y / (0.5 * u) - 2.0 * t)) * C.z;
    else if (md == 6) { float s0 = u * 0.25; l += (${pfbm("x / s0", "y / s0")} - 0.5) * 0.14 * C.z; }
    else if (md == 7) l += 0.05 * sin(T * (x / (0.3 * u) + t)) * C.z;
    float v = l + A.x + slopeAt(x, y);
    if (C.x > 0.5) v = 1.0 - v;
    if (C.y > 1.5) v = min(floor(clamp(v, 0.0, 1.0) * C.y), C.y - 1.0) / (C.y - 1.0);
    if (A.y > 0.5) v += A.z;
    float3 o = rampAt(v, 0, int(B.w + 0.5), A.y > 0.5);
    if (md == 3 && l > 0.65 && ghash(floor(x / 3.0), floor(y / 3.0), B.z) > C.w) o = mix(o, float3(1.0), 0.9);
    return mixRgb(c, o, A.w);"""

    private fun ramp(mode: Int, stops: Int) = rc(RAMP_BODY, SLOPE_AGSL) { g ->
        stops(*IntArray(stops) { g.col("c$it") })
        f4("A", g.p("shift"), GpuGen.b(g.sp != 0), g.sp * g.t, g.amt)
        f4("B", mode.toFloat(), max(2f, g.u * 0.08f), g.step(8).toFloat(), stops.toFloat())
        // (only the ramps with a texture have a setting for it)
        val tx = if (g.m.spec.param("texture") != null) g.p("texture") else 1f
        f4("C", GpuGen.b(g.i("flip") != 0), g.i("steps").toFloat(), tx, rampGlint(tx))
        setSlope(g)
    }

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.HEAT_MAP to ramp(0, 5), EffectType.SUNSET_RAMP to ramp(0, 4), EffectType.OCEAN_RAMP to ramp(7, 4),
        EffectType.FOREST_RAMP to ramp(6, 4), EffectType.CANDY_RAMP to ramp(1, 3), EffectType.EMBER_RAMP to ramp(2, 4),
        EffectType.ICE_RAMP to ramp(3, 3), EffectType.TOXIC_RAMP to ramp(5, 3), EffectType.VAMPIRE_RAMP to ramp(4, 3),

        EffectType.GOLD_SILVER_RAMP to rc("""
    float l = lum(c.rgb);
    float at = clamp(A.x + slopeAt(x, y), 0.08, 0.92);
    float low = clamp(l / at, 0.0, 1.0); float high = clamp((l - at) / (1.0 - at), 0.0, 1.0);
    float w = sm(at - A.y, at + A.y, l);
    float3 o = A.w > 0.5 ? mix(mix(rpAt(2), rpAt(3), low), mix(rpAt(0), rpAt(1), high), w) : mix(mix(rpAt(0), rpAt(1), low), mix(rpAt(2), rpAt(3), high), w);
    return mixRgb(c, o, A.z);""", SLOPE_AGSL) { g ->
            stops(g.col("sd"), g.col("sl"), g.col("gd"), g.col("gl"))
            setSlope(g)
            f4("A", g.p("split") + (if (g.sp == 0) 0f else 0.2f * g.osc(g.n)), g.p("blend"), g.amt, GpuGen.b(g.i("flip") != 0))
        },
        EffectType.ROTATING_RAMP to rc("""
    float l = lum(c.rgb) + slopeAt(x, y);
    if (A.w > 1.5) l = min(floor(clamp(l, 0.0, 1.0) * A.w), A.w - 1.0) / (A.w - 1.0);
    return mixRgb(c, rampAt(l * A.x + A.y, 0, 4, true), A.z);""", SLOPE_AGSL) { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"))
            f4("A", g.p("spread"), g.sp * g.t, g.amt, g.i("steps").toFloat())
            setSlope(g)
        },
        EffectType.RAMP_BY_POSITION to rc("""
    float q = ((x - B.x) * A.x + (y - B.y) * A.y) / A.z + 0.5 + A.w;
    if (C.x > 0.5) q = shapeLen(x - ctr.x, y - ctr.y, C.x - 1.0) / rad + A.w;
    if (C.y > 0.0) q += C.y * sin(T * (C.x < 0.5 ? ((y - B.y) * A.x - (x - B.x) * A.y) / u * 5.0 : turnsOf(y - ctr.y, x - ctr.x) * 6.0));
    float wb = sm(0.5 - B.z * 0.5, 0.5 + B.z * 0.5, q);
    float l = lum(c.rgb);
    return mixRgb(c, mix(rampAt(l, 0, 3, false), rampAt(l, 3, 3, false), wb), B.w);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            stops(g.col("a0"), g.col("a1"), g.col("a2"), g.col("b0"), g.col("b1"), g.col("b2"))
            f4("A", ca, sa, max(1f, abs(g.bounds.width() * ca) + abs(g.bounds.height() * sa)), if (g.sp == 0) 0f else 0.25f * g.osc(g.n))
            f4("B", g.bounds.centerX(), g.bounds.centerY(), g.p("spread"), g.amt)
            f4("C", g.i("shape").toFloat(), g.p("wavy") * 0.15f)
        },
        EffectType.THREE_TONE_POSTER to rc("""
    float l = lum(c.rgb) + slopeAt(x, y);
    float w1 = sm(A.x - A.z, A.x + A.z, l); float w2 = sm(A.y - A.z, A.y + A.z, l);
    return mixRgb(c, mix(mix(rpAt(0), rpAt(1), w1), rpAt(2), w2), A.w);""", SLOPE_AGSL) { g ->
            val trade = g.sp != 0 && g.i("moves") == 1
            val turn = if (trade) g.step(3 * g.n) % 3 else 0
            stops(g.col("c$turn"), g.col("c${(1 + turn) % 3}"), g.col("c${(2 + turn) % 3}"))
            setSlope(g)
            val dr = if (g.sp == 0 || trade) 0f else 0.12f * g.osc(g.n)
            val lo = g.p("low") + dr
            f4("A", lo, max(lo + 0.05f, g.p("high") + dr), g.p("soft") * 0.15f + 0.003f, g.amt)
        },
        EffectType.FIVE_TONE_POSTER to rc("""
    float l = clamp(lum(c.rgb) + A.x + slopeAt(x, y), 0.0, 1.0);
    float pos = (B.x > 0.5 ? 1.0 - l : l) * 4.999;
    float fi = floor(pos);
    float ff = pos - fi;
    int ia = int(mod(fi + A.z + 500.0, 5.0) + 0.5);
    int ib = int(mod(min(fi + 1.0, 4.0) + A.z + 500.0, 5.0) + 0.5);
    float3 o = (fi < 3.5 && ff > 1.0 - A.y) ? mix(rpAt(ia), rpAt(ib), sm(1.0 - A.y, 1.0, ff)) : rpAt(ia);
    return mixRgb(c, o, A.w);""", SLOPE_AGSL) { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"), g.col("c4"))
            val rot = g.sp
            val rs = if (rot == 0) 0 else floor(g.fr(g.t) * abs(rot) * 5f).toInt() * (if (rot < 0) -1 else 1)
            f4("A", g.p("bias"), g.p("soft") * 0.4f + 0.02f, rs.toFloat(), g.amt)
            f4("B", GpuGen.b(g.i("flip") != 0))
            setSlope(g)
        },
        EffectType.RAMP_CYCLE_FAST to rc("""
    float l = lum(c.rgb);
    if (B.z > 1.5) l = min(floor(l * B.z), B.z - 1.0) / B.z;
    float ph = x / A.z + y / (A.z * 1.3) + t;
    float ring = length(float2(x - ctr.x, y - ctr.y)) / A.z * 1.5 - t;
    if (B.x > 2.5) ph = turnsOf(y - ctr.y, x - ctr.x) * B.y + ring;
    else if (B.x > 1.5) ph = turnsOf(y - ctr.y, x - ctr.x) * B.y + t;
    else if (B.x > 0.5) ph = ring;
    float warp = A.y * 0.35 * sin(T * ph);
    return mixRgb(c, rampAt(l * A.x + warp - sp * t, 0, 5, true), A.w);""") { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"), g.col("c4"))
            f4("A", g.p("bands"), g.p("swirl"), max(8f, g.u * 0.4f) * g.p("scale"), g.amt)
            f4("B", g.i("pattern").toFloat(), spiralArms(g.p("scale")).toFloat(), g.i("steps").toFloat())
        },
        EffectType.CONTOUR_RAINBOW to rc("""
    float l = lum(c.rgb);
    float pos = l * A.x;
    float idx = floor(pos);
    float ff = pos - idx;
    float3 rgbc = hsv2rgb(hueAt(idx / A.x + sp * t), 0.85, 0.4 + 0.6 * l);
    float edge = 1.0 - sm(0.0, A.w, min(ff, 1.0 - ff));
    return mixRgb(c, mix(rgbc, ink.rgb, edge * A.y * 0.7), A.z);""", HUE_RANGE_AGSL + "uniform float4 ink;\n") { g ->
            f4("A", g.i("bands").coerceAtLeast(2).toFloat(), g.p("line"), g.amt, g.p("wide"))
            setHueRange(g)
            color4("ink", g.col("ink"))
        },
        EffectType.SKIN_WARMTH to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.x, A.x * 2.0, hueDist(hs.x, 0.06 + A.z))) * sm(0.1, 0.25, hs.y) * (1.0 - sm(0.8, 1.0, hs.y)) * sm(0.2, 0.4, hs.z);
    if (wgt <= 0.0) return c;
    float kk = wgt * A.y;
    float nh = hs.x + (B.x - hs.x) * 0.5 * kk;
    float3 warm = hsv2rgb(nh, min(1.0, hs.y * (1.0 + B.y * kk)), min(1.0, hs.z * (1.0 + B.z * kk)));
    return float4(warm + C.rgb * kk, c.a);""") { g ->
            f4("A", g.p("range"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()), g.p("near") / 360f)
            val tn = SKIN_TONES[g.i("tone").coerceIn(0, SKIN_TONES.size - 1)]
            f4("B", tn[0] + g.p("near") / 360f, tn[1], tn[2])
            f4("C", tn[3], tn[4], tn[5])
        },
        EffectType.SKY_SWAP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.y, A.y * 1.8, hueDist(hs.x, B.x))) * sm(0.12, 0.3, hs.y) * A.z;
    if (wgt <= 0.0) return c;
    return mixRgb(c, hsv2rgb(A.x, min(1.0, hs.y * B.y), hs.z * A.w), wgt);""") { g ->
            val to = g.i("target").coerceIn(0, SKY_TARGETS.size - 1)
            val tc = if (to == 2) g.col("custom") and 0xFFFFFF else SKY_TARGETS[to]
            val th = g.hsv(g.withA(tc, 255), FloatArray(3))[0]
            f4("A", th, g.p("range"), g.amt * (if (g.sp == 0) 1f else g.pulse()), (if (to == 1) 0.65f else if (to == 4) 0.6f else 1f) * g.p("light"))
            f4("B", g.p("from") / 360f, if (to == 4) 0.4f else 1.1f)
        },
        EffectType.FOLIAGE_SWAP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.y, A.y * 1.8, hueDist(hs.x, B.x))) * sm(0.12, 0.3, hs.y) * A.z;
    if (wgt <= 0.0) return c;
    bool winter = A.w > 0.5;
    float3 o = hsv2rgb(A.x + (hs.x - B.x) * 0.5, winter ? hs.y * 0.7 : min(1.0, hs.y * 1.15), (winter ? min(1.0, hs.z * 1.1 + 0.05) : hs.z) * B.y);
    return mixRgb(c, o, wgt);""") { g ->
            val to = g.i("season").coerceIn(0, LEAF_SEASONS.size - 1)
            val tc = if (to == 2) g.col("custom") and 0xFFFFFF else LEAF_SEASONS[to]
            val th = g.hsv(g.withA(tc, 255), FloatArray(3))[0]
            f4("A", th, g.p("range"), g.amt * (if (g.sp == 0) 1f else g.pulse()), GpuGen.b(to == 1))
            f4("B", 0.29f + g.p("near") / 360f, g.p("light"))
        },
        EffectType.ISOLATE_RED to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.x, A.x + A.y, hueDist(hs.x, 0.0))) * sm(0.2, 0.4, hs.y);
    return float4(grayed(c.rgb, A.z * (A.w > 0.5 ? keep : 1.0 - keep)), c.a);""", GRAY_AGSL) { g ->
            f4("A", g.p("tolerance"), g.p("soft") * 0.1f + 0.01f, g.amt * (if (g.sp == 0) 1f else g.pulse()), GpuGen.b(g.i("invert") != 0))
            setGray(g)
        },
    )
}
