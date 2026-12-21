package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color2Fx.kt` (gradient maps and hue swaps). */
internal object GpuRecolorsExt2 {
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
    else if (md == 2) l += (gnoise(x / B.y + 1.5 * cos(T * 2.0 * t), y / B.y + 1.5 * sin(T * 2.0 * t), 0.0) - 0.5) * 0.3 * (0.3 + l);
    else if (md == 5) l += 0.1 * sin(T * (y / (0.5 * u) - 2.0 * t));
    else if (md == 6) { float s0 = u * 0.25; l += (${pfbm("x / s0", "y / s0")} - 0.5) * 0.14; }
    else if (md == 7) l += 0.05 * sin(T * (x / (0.3 * u) + t));
    float v = l + A.x;
    if (A.y > 0.5) v += A.z;
    float3 o = rampAt(v, 0, int(B.w + 0.5), A.y > 0.5);
    if (md == 3 && l > 0.65 && ghash(floor(x / 3.0), floor(y / 3.0), B.z) > 0.985) o = mix(o, float3(1.0), 0.9);
    return mixRgb(c, o, A.w);"""

    private fun ramp(mode: Int, stops: Int) = rc(RAMP_BODY) { g ->
        stops(*IntArray(stops) { g.col("c$it") })
        f4("A", g.p("shift"), GpuGen.b(g.sp != 0), g.sp * g.t, g.amt)
        f4("B", mode.toFloat(), max(2f, g.u * 0.08f), g.step(8).toFloat(), stops.toFloat())
    }

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.HEAT_MAP to ramp(0, 5), ModType.SUNSET_RAMP to ramp(0, 4), ModType.OCEAN_RAMP to ramp(7, 4),
        ModType.FOREST_RAMP to ramp(6, 4), ModType.CANDY_RAMP to ramp(1, 3), ModType.EMBER_RAMP to ramp(2, 4),
        ModType.ICE_RAMP to ramp(3, 3), ModType.TOXIC_RAMP to ramp(5, 3), ModType.VAMPIRE_RAMP to ramp(4, 3),

        ModType.GOLD_SILVER_RAMP to rc("""
    float l = lum(c.rgb);
    float3 silver = mix(rpAt(0), rpAt(1), clamp(l / A.x, 0.0, 1.0));
    float3 gold = mix(rpAt(2), rpAt(3), clamp((l - A.x) / (1.0 - A.x), 0.0, 1.0));
    return mixRgb(c, mix(silver, gold, sm(A.x - A.y, A.x + A.y, l)), A.z);""") { g ->
            stops(g.col("sd"), g.col("sl"), g.col("gd"), g.col("gl"))
            f4("A", (g.p("split") + (if (g.sp == 0) 0f else 0.2f * g.osc(g.n))).coerceIn(0.08f, 0.92f), 0.04f, g.amt)
        },
        ModType.ROTATING_RAMP to rc("""
    return mixRgb(c, rampAt(lum(c.rgb) * A.x + A.y, 0, 4, true), A.z);""") { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"))
            f4("A", g.p("spread"), g.sp * g.t, g.amt)
        },
        ModType.RAMP_BY_POSITION to rc("""
    float q = ((x - B.x) * A.x + (y - B.y) * A.y) / A.z + 0.5 + A.w;
    float wb = sm(0.5 - B.z * 0.5, 0.5 + B.z * 0.5, q);
    float l = lum(c.rgb);
    return mixRgb(c, mix(rampAt(l, 0, 3, false), rampAt(l, 3, 3, false), wb), B.w);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            stops(g.col("a0"), g.col("a1"), g.col("a2"), g.col("b0"), g.col("b1"), g.col("b2"))
            f4("A", ca, sa, max(1f, abs(g.bounds.width() * ca) + abs(g.bounds.height() * sa)), if (g.sp == 0) 0f else 0.25f * g.osc(g.n))
            f4("B", g.bounds.centerX(), g.bounds.centerY(), g.p("spread"), g.amt)
        },
        ModType.THREE_TONE_POSTER to rc("""
    float l = lum(c.rgb);
    float w1 = sm(A.x - A.z, A.x + A.z, l); float w2 = sm(A.y - A.z, A.y + A.z, l);
    return mixRgb(c, mix(mix(rpAt(0), rpAt(1), w1), rpAt(2), w2), A.w);""") { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"))
            val dr = if (g.sp == 0) 0f else 0.12f * g.osc(g.n)
            val lo = g.p("low") + dr
            f4("A", lo, max(lo + 0.05f, g.p("high") + dr), g.p("soft") * 0.15f + 0.003f, g.amt)
        },
        ModType.FIVE_TONE_POSTER to rc("""
    float pos = clamp(lum(c.rgb) + A.x, 0.0, 1.0) * 4.999;
    float fi = floor(pos);
    float ff = pos - fi;
    int ia = int(mod(fi + A.z + 500.0, 5.0) + 0.5);
    int ib = int(mod(min(fi + 1.0, 4.0) + A.z + 500.0, 5.0) + 0.5);
    float3 o = (fi < 3.5 && ff > 1.0 - A.y) ? mix(rpAt(ia), rpAt(ib), sm(1.0 - A.y, 1.0, ff)) : rpAt(ia);
    return mixRgb(c, o, A.w);""") { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"), g.col("c4"))
            val rot = g.sp
            val rs = if (rot == 0) 0 else floor(g.fr(g.t) * abs(rot) * 5f).toInt() * (if (rot < 0) -1 else 1)
            f4("A", g.p("bias"), g.p("soft") * 0.4f + 0.02f, rs.toFloat(), g.amt)
        },
        ModType.RAMP_CYCLE_FAST to rc("""
    float l = lum(c.rgb);
    float warp = A.y * 0.35 * sin(T * (x / A.z + y / (A.z * 1.3) + t));
    return mixRgb(c, rampAt(l * A.x + warp - sp * t, 0, 5, true), A.w);""") { g ->
            stops(g.col("c0"), g.col("c1"), g.col("c2"), g.col("c3"), g.col("c4"))
            f4("A", g.p("bands"), g.p("swirl"), max(8f, g.u * 0.4f), g.amt)
        },
        ModType.CONTOUR_RAINBOW to rc("""
    float l = lum(c.rgb);
    float pos = l * A.x;
    float idx = floor(pos);
    float ff = pos - idx;
    float3 rgbc = hsv2rgb(idx / A.x + sp * t, 0.85, 0.4 + 0.6 * l);
    float edge = 1.0 - sm(0.0, 0.12, min(ff, 1.0 - ff));
    return mixRgb(c, mix(rgbc, float3(0.0), edge * A.y * 0.7), A.z);""") { g ->
            f4("A", g.i("bands").coerceAtLeast(2).toFloat(), g.p("line"), g.amt)
        },
        ModType.SKIN_WARMTH to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.x, A.x * 2.0, hueDist(hs.x, 0.06))) * sm(0.1, 0.25, hs.y) * (1.0 - sm(0.8, 1.0, hs.y)) * sm(0.2, 0.4, hs.z);
    if (wgt <= 0.0) return c;
    float kk = wgt * A.y;
    float nh = hs.x + (0.065 - hs.x) * 0.5 * kk;
    float3 warm = hsv2rgb(nh, min(1.0, hs.y * (1.0 + 0.35 * kk)), min(1.0, hs.z * (1.0 + 0.08 * kk)));
    return float4(warm.r + 0.04 * kk, warm.g, warm.b - 0.03 * kk, c.a);""") { g ->
            f4("A", g.p("range"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()))
        },
        ModType.SKY_SWAP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.y, A.y * 1.8, hueDist(hs.x, 0.60))) * sm(0.12, 0.3, hs.y) * A.z;
    if (wgt <= 0.0) return c;
    return mixRgb(c, hsv2rgb(A.x, min(1.0, hs.y * 1.1), hs.z * (A.w > 0.5 ? 0.65 : 1.0)), wgt);""") { g ->
            val tc = when (g.i("target")) { 1 -> 0x6A3FC8; 2 -> g.col("custom") and 0xFFFFFF; else -> 0xFF6A3A }
            val th = g.hsv(g.withA(tc, 255), FloatArray(3))[0]
            f4("A", th, g.p("range"), g.amt * (if (g.sp == 0) 1f else g.pulse()), GpuGen.b(g.i("target") == 1))
        },
        ModType.FOLIAGE_SWAP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float wgt = (1.0 - sm(A.y, A.y * 1.8, hueDist(hs.x, 0.29))) * sm(0.12, 0.3, hs.y) * A.z;
    if (wgt <= 0.0) return c;
    bool winter = A.w > 0.5;
    float3 o = hsv2rgb(A.x + (hs.x - 0.29) * 0.5, winter ? hs.y * 0.7 : min(1.0, hs.y * 1.15), winter ? min(1.0, hs.z * 1.1 + 0.05) : hs.z);
    return mixRgb(c, o, wgt);""") { g ->
            val tc = when (g.i("season")) { 1 -> 0x4A90D9; 2 -> g.col("custom") and 0xFFFFFF; else -> 0xE0701A }
            val th = g.hsv(g.withA(tc, 255), FloatArray(3))[0]
            f4("A", th, g.p("range"), g.amt * (if (g.sp == 0) 1f else g.pulse()), GpuGen.b(g.i("season") == 1))
        },
        ModType.ISOLATE_RED to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.x, A.x + A.y, hueDist(hs.x, 0.0))) * sm(0.2, 0.4, hs.y);
    return float4(sat(c.rgb, 1.0 - A.z * (1.0 - keep)), c.a);""") { g ->
            f4("A", g.p("tolerance"), g.p("soft") * 0.1f + 0.01f, g.amt * (if (g.sp == 0) 1f else g.pulse()))
        },
    )
}
