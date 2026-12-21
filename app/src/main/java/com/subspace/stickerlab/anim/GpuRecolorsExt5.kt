package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color3Fx.kt` (tone curves, spot colors, moods). */
internal object GpuRecolorsExt5 {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + uniforms, set)

    private fun r(c: Int) = ((c shr 16) and 0xFF) / 255f
    private fun gr(c: Int) = ((c shr 8) and 0xFF) / 255f
    private fun bl(c: Int) = (c and 0xFF) / 255f

    private const val ISOLATE = """
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.x, A.x + A.y, hueDist(hs.x, A.w))) * sm(0.2, 0.4, hs.y);
    return float4(sat(c.rgb, 1.0 - A.z * (1.0 - keep)), c.a);"""

    private fun isolate(hue: Float) = rc(ISOLATE) { g ->
        f4("A", g.p("tolerance"), g.p("soft") * 0.1f + 0.01f, g.amt * g.pulse(g.sp), hue)
    }

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.VIBRANCE_BOOST to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float skin = (1.0 - sm(0.04, 0.1, hueDist(hs.x, 0.06))) * A.x;
    float ns = hs.y + (1.0 - hs.y) * (1.0 - hs.y) * A.y * 1.2 * (1.0 - skin);
    return float4(hsv2rgb(hs.x, ns, hs.z), c.a);""") { g ->
            f4("A", g.p("protect"), g.amt)
        },
        ModType.SAT_WAVE_V to rc("""
    float v = (y - A.x) / A.y;
    float d = abs(fract(v - sp * t + 0.5) - 0.5);
    float w = 1.0 - sm(0.0, A.z * 0.5, d);
    return float4(sat(c.rgb, 1.0 - A.w + A.w * w), c.a);""") { g ->
            f4("A", g.bounds.top, max(1f, g.bounds.height()), g.p("band"), g.amt)
        },
        ModType.GRAY_BREATH to rc("""
    return float4(sat(c.rgb, 1.0 - A.x), c.a);""") { g ->
            f4("A", g.amt * g.pulse(g.sp))
        },
        ModType.VALUE_QUANTIZE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    return mixRgb(c, hsv2rgb(hs.x, hs.y, floor(hs.z * A.x + 0.5) / A.x), A.y);""") { g ->
            f4("A", (g.i("levels") - 1).coerceAtLeast(1).toFloat(), g.amt)
        },
        ModType.SHADOW_LIFT_PULSE to rc("""
    float w = (1.0 - sm(0.0, 0.6, lum(c.rgb))) * A.x;
    return float4(c.rgb + (0.5 - c.rgb) * w, c.a);""") { g ->
            f4("A", g.amt * g.pulse(g.sp))
        },
        ModType.HIGHLIGHT_CRUSH to rc("""
    return float4(min(c.rgb, float3(A.x)), c.a);""") { g ->
            f4("A", 1f - 0.5f * g.amt * g.pulse(g.sp))
        },
        ModType.MIDTONE_SQUEEZE to rc("""
    float3 s3 = float3(sm(0.3, 0.7, c.r), sm(0.3, 0.7, c.g), sm(0.3, 0.7, c.b));
    return float4(mix(c.rgb, s3, A.x), c.a);""") { g ->
            f4("A", g.amt * g.pulse(g.sp))
        },
        ModType.CONTRAST_BREATH to rc("""
    return float4(0.5 + (c.rgb - 0.5) * A.x, c.a);""") { g ->
            f4("A", max(0.2f, 1f + g.amt * 1.5f * g.osc(g.sp)))
        },
        ModType.GAMMA_WOBBLE to rc("""
    return float4(pow(max(c.rgb, float3(0.0)), float3(A.x)), c.a);""") { g ->
            f4("A", exp(g.amt * 0.9f * g.osc(g.sp)))
        },
        ModType.EXPOSURE_STEPS to rc("""
    return float4(c.rgb * A.x, c.a);""") { g ->
            val st = g.i("steps").coerceAtLeast(2)
            f4("A", 2.0.pow((g.p("stops") * g.step(st) / (st - 1f)).toDouble()).toFloat())
        },
        ModType.BLACK_POINT_SLIDE to rc("""
    return float4((c.rgb - A.x) * A.y, c.a);""") { g ->
            val bp = g.amt * 0.5f * (0.5f + 0.5f * g.osc(g.sp))
            f4("A", bp, 1f / (1f - bp))
        },
        ModType.WHITE_POINT_SLIDE to rc("""
    return float4(c.rgb * A.x, c.a);""") { g ->
            f4("A", 1f / (1f - g.amt * 0.6f * (0.5f + 0.5f * g.osc(g.sp))))
        },
        ModType.ISOLATE_BLUE to isolate(0.6f),
        ModType.ISOLATE_YELLOW to isolate(0.15f),
        ModType.SPOT_COLOR_CYCLE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.y, A.y + 0.06, hueDist(hs.x, A.x))) * sm(0.15, 0.35, hs.y);
    return float4(sat(c.rgb, 1.0 - A.z * (1.0 - keep)), c.a);""") { g ->
            f4("A", g.fr(g.p("hue") / 360f + g.sp * g.t), g.p("tolerance"), g.amt)
        },
        ModType.DARK_ONLY_TINT to rc("""
    return mixRgb(c, tint.rgb, (1.0 - sm(0.0, A.x, lum(c.rgb))) * A.y);""", "uniform float4 tint;\n") { g ->
            color4("tint", g.col("tint"))
            f4("A", 0.5f + g.p("soft") * 0.4f, g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()))
        },
        ModType.LIGHT_ONLY_TINT to rc("""
    return mixRgb(c, tint.rgb, sm(1.0 - A.x, 1.0, lum(c.rgb)) * A.y);""", "uniform float4 tint;\n") { g ->
            color4("tint", g.col("tint"))
            f4("A", 0.5f + g.p("soft") * 0.4f, g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()))
        },
        ModType.MOOD_SWING to rc("""
    return mixRgb(c, c.rgb * A.rgb * 1.7, A.w);""") { g ->
            val m = 0.5f + 0.5f * g.osc(g.sp); val cc = g.col("cold"); val wc = g.col("warm")
            f4("A", g.lerp(r(cc), r(wc), m), g.lerp(gr(cc), gr(wc), m), g.lerp(bl(cc), bl(wc), m), g.amt * 0.7f)
        },
        ModType.FEVER_DREAM to rc("""
    return mixRgb(c, c.rgb * A.rgb * 1.6, A.w);""") { g ->
            val m = 0.5f + 0.5f * g.tnoise(g.n, g.hash(1, 2) * 3f); val a = g.col("a"); val bb = g.col("b")
            f4("A", g.lerp(r(a), r(bb), m), g.lerp(gr(a), gr(bb), m), g.lerp(bl(a), bl(bb), m), g.amt * 0.7f)
        },
        ModType.NAUSEA_TINT to rc("""
    float4 d = float4(sat(c.rgb, 1.0 - 0.3 * A.x), c.a);
    return mixRgb(d, tint.rgb * (0.5 + 0.5 * lum(c.rgb)), A.x * 0.4);""", "uniform float4 tint;\n") { g ->
            color4("tint", g.col("tint"))
            f4("A", g.amt * g.pulse(g.sp))
        },
        ModType.COLD_OPEN to rc("""
    float w = 1.0 - sm(0.2, 0.8, lum(c.rgb));
    return float4(c.rgb + (shc.rgb - 0.5) * w * A.x * 0.6 + (hic.rgb - 0.5) * (1.0 - w) * A.x * 0.35, c.a);""",
            "uniform float4 shc;\nuniform float4 hic;\n") { g ->
            color4("shc", g.col("shadow")); color4("hic", g.col("high"))
            f4("A", g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse()))
        },
        ModType.WARM_MEMORY to rc("""
    return float4((A.x + c.rgb * (1.0 - A.x)) * mix(float3(1.0), 0.6 + 0.6 * amc.rgb, A.y), c.a);""", "uniform float4 amc;\n") { g ->
            color4("amc", g.col("amber"))
            f4("A", 0.02f + 0.1f * g.p("lift"), g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse()))
        },
        ModType.NEON_NOIR to rc("""
    float l = lum(c.rgb);
    float dk = mix(1.0, sm(0.05, 0.6, l), A.x);
    float hl = sm(0.55, 1.0, l) * A.y;
    float3 tn = c.r >= c.b ? nwa.rgb : nwb.rgb;
    return float4(c.rgb * dk + tn * hl * 0.6, c.a);""", "uniform float4 nwa;\nuniform float4 nwb;\n") { g ->
            color4("nwa", g.col("a")); color4("nwb", g.col("b"))
            f4("A", g.p("crush"), g.amt * (if (g.sp == 0) 1f else 0.7f + 0.3f * g.pulse(g.n)))
        },
        ModType.DUSK_DIM to rc("""
    return float4(c.rgb * (1.0 - 0.6 * A.x) + vic.rgb * 0.25 * A.x, c.a);""", "uniform float4 vic;\n") { g ->
            color4("vic", g.col("violet"))
            f4("A", g.amt * g.pulse(g.sp))
        },
        ModType.DAWN_BRIGHTEN to rc("""
    float3 dark = c.rgb * float3(0.25, 0.3, 0.55);
    float3 lite = c.rgb * float3(1.1, 1.0, 0.85);
    return mixRgb(c, mix(dark, lite, A.x), A.y);""") { g ->
            f4("A", g.sm(0f, 1f, g.pulse(g.sp)), g.amt)
        },
        ModType.ECLIPSE_TINT to rc("""
    float rim = sm(0.4, 1.1, length(float2(x - ctr.x, y - ctr.y)) * A.y) * A.x;
    return float4(c.rgb * (1.0 - 0.7 * A.x) + cpc.rgb * rim * 0.6, c.a);""", "uniform float4 cpc;\n") { g ->
            color4("cpc", g.col("copper"))
            f4("A", g.amt * g.pulse(g.sp), 1f / g.rad)
        },
        ModType.FLASHBULB_FADE to rc("""
    return float4(mix(c.rgb, float3(1.0), A.x) + tnc.rgb * A.y, c.a);""", "uniform float4 tnc;\n") { g ->
            val q = g.fr(g.sp * g.t)
            color4("tnc", g.col("tint"))
            f4("A", exp(-q * 8f) * g.amt, (1f - q) * (1f - q) * 0.15f * g.amt)
        },
        ModType.LUMA_ONLY_PULSE to rc("""
    return float4(c.rgb + A.x, c.a);""") { g ->
            f4("A", g.amt * 0.4f * g.osc(g.sp))
        },
        ModType.ALT_FRAME_INVERT to rc("""
    if (A.x < 0.5) return c;
    return mixRgb(c, 1.0 - c.rgb, A.y);""") { g ->
            f4("A", b(g.step(2 * g.n) % 2 == 1), g.amt)
        },
        ModType.PALETTE_FADE_LOCK to rc("""
    return mixRgb(c, floor(c.rgb * A.x + 0.5) / A.x, A.y);""") { g ->
            val ease = g.sm(0.1f, 0.9f, g.fr(g.sp * g.t))
            val lv = 16f - (16f - g.i("levels")) * ease
            f4("A", max(1f, lv - 1f), g.amt)
        },
        ModType.GEL_FILTERS to rc("""
    float nx = x / A.x; float ny = y / A.x;
    float v = 0.0;
    if (A.z < 0.5) v = gnoise(nx, ny, 4.0);
    else { float an = T * sp * t; v = gnoise(nx + 1.5 * cos(an), ny + 1.5 * sin(an), 4.0); }
    float q = clamp((v - 0.25) * 2.0, 0.0, 1.0);
    float3 gc = grad3(q, gel1, gel2, gel3).rgb;
    return mixRgb(c, c.rgb * gc * 1.8, A.y);""", "uniform float4 gel1;\nuniform float4 gel2;\nuniform float4 gel3;\n") { g ->
            color4("gel1", g.col("a")); color4("gel2", g.col("b")); color4("gel3", g.col("c"))
            f4("A", max(8f, g.p("size") * g.u * 0.8f), g.amt * 0.8f, b(g.sp != 0))
        },
        ModType.COLOR_QUAKE to rc("""
    if (A.x < 0.5) return c;
    return float4(hueRot(c.rgb, (ghash(floor(x / A.y), floor(y / A.y), A.z) - 0.5) * A.w), c.a);""") { g ->
            f4("A", b(g.fr(g.sp * g.t) < 0.35f), max(2f, (0.01f + g.p("size") * 0.06f) * g.u), g.step(g.n * 12).toFloat(), g.amt * 120f)
        },
        ModType.COLOR_TEMP_DIAL to rc("""
    return float4(c.r * (1.0 + A.x), c.g * (1.0 + A.x * 0.1), c.b * (1.0 - A.x), c.a);""") { g ->
            f4("A", g.osc(g.sp) * g.amt * 0.35f)
        },
        ModType.RAINBOW_POSTERIZE to rc("""
    float lv = A.x;
    float idx = clamp(floor(lum(c.rgb) * lv), 0.0, lv - 1.0);
    return mixRgb(c, hsv2rgb(idx / lv + A.y, 0.8, 0.4 + 0.6 * (idx + 0.5) / lv), A.z);""") { g ->
            f4("A", g.i("levels").coerceAtLeast(2).toFloat(), g.sp * g.t, g.amt)
        },
        ModType.FILM_STOCK_SWAP to rc("""
    float3 d = sat(c.rgb, A.w);
    return mixRgb(c, d * A.rgb, B.x);""") { g ->
            val s = g.step(g.n * 4) % 4
            val gains = floatArrayOf(1.08f, 1.0f, 0.88f, 0.92f, 1.05f, 1.06f, 1.1f, 0.9f, 0.9f, 1.04f, 1.08f, 0.94f)
            val sa = floatArrayOf(1.2f, 0.8f, 1.35f, 0.65f)
            f4("A", gains[s * 3], gains[s * 3 + 1], gains[s * 3 + 2], sa[s])
            f4("B", g.amt)
        },
    )
}
