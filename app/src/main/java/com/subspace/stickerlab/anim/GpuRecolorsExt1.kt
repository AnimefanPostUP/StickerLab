package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.sin

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color1Fx.kt` (the CPU kernels are the reference). */
internal object GpuRecolorsExt1 {
    private const val EXTRA = """
float c1tr(float v) { return v < 0.0 ? ceil(v) : floor(v); }
float c1sig(float a, float b) { float d = a - b; d -= c1tr(d); if (d > 0.5) d -= 1.0; else if (d < -0.5) d += 1.0; return d; }
"""

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + EXTRA + uniforms, set)

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.HUE_PINGPONG to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x, hs.y, hs.z), A.y);""") { g ->
            f4("A", g.p("arc") / 360f * g.osc(g.sp), g.amt)
        },
        ModType.HUE_FREEZE_BAND to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float w = (1.0 - sm(A.y, A.y + A.z, hueDist(hs.x, A.x))) * sm(0.04, 0.14, hs.y);
    if (w <= 0.0) return c;
    return float4(hsv2rgb(hs.x + A.w * w, hs.y, hs.z), c.a);""") { g ->
            f4("A", g.p("center") / 360f, g.p("width"), g.p("soft") * 0.25f + 0.01f, g.p("range") / 360f * g.osc(g.sp))
        },
        ModType.HUE_RIPPLE to rc("""
    float d = length(float2(x - ctr.x, y - ctr.y)) * A.z;
    return float4(hueRot(c.rgb, A.x * sin(T * (d * A.y - sp * t))), c.a);""") { g ->
            f4("A", g.p("shift"), g.p("rings"), 1f / g.rad)
        },
        ModType.HUE_SCAN_BAR to rc("""
    float pr = ((x - ctr.x) * A.x + (y - ctr.y) * A.y) * B.z;
    float w = 1.0 - sm(A.w * 0.5, A.w * 0.5 + B.x, abs(pr - B.y));
    if (w <= 0.0) return c;
    return float4(hueRot(c.rgb, A.z * w), c.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            val wd = g.p("width")
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("shift"), wd)
            f4("B", g.p("soft") * wd + 0.01f, -1.4f + 2.8f * g.fr(g.sp * g.t), 1f / g.rad)
        },
        ModType.CHANNEL_ROLL to rc("""
    float3 v0 = rollc(c.rgb, int(A.x + 0.5));
    float3 v1 = rollc(c.rgb, int(A.y + 0.5));
    return mixRgb(c, A.z <= 0.0 ? v0 : mix(v0, v1, A.z), A.w);""", "float3 rollc(float3 q, int k) { return k == 0 ? q : (k == 1 ? q.gbr : q.brg); }\n") { g ->
            val steps = 3 * g.n
            val s0 = g.step(steps); val fp = g.fr(g.t * steps)
            val e = g.p("ease")
            val ez = if (e <= 0.01f) 0f else g.sm(1f - e, 1f, fp)
            f4("A", (s0 % 3).toFloat(), ((s0 + 1) % 3).toFloat(), ez, g.amt)
        },
        ModType.RED_ONLY_PULSE to rc("""
    return float4(c.r * A.x, c.g, c.b, c.a);""") { g ->
            f4("A", g.lerp(g.p("from"), g.p("to"), g.pulse(g.sp)))
        },
        ModType.BLUE_DRAIN to rc("""
    float bl = c.b;
    return float4(c.r + bl * A.x * A.y * 0.3, c.g + bl * A.x * A.y * 0.1, bl * (1.0 - A.x), c.a);""") { g ->
            f4("A", g.amt * g.pulse(g.sp), g.p("warm"))
        },
        ModType.GREEN_SCREEN_WASH to rc("""
    float sh = 1.0 - sm(0.0, A.x, lum(c.rgb));
    float s = sh * sh * A.y;
    return float4(c.r - s * 0.12, c.g + s * 0.45, c.b - s * 0.15, c.a);""") { g ->
            f4("A", g.p("reach"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse(g.sp)))
        },
        ModType.COMPLEMENT_FLIP to rc("""
    if (A.x <= 0.001) return c;
    if (A.y > 0.5) {
        float3 hs = rgb2hsv(c.rgb);
        if (hs.y < 0.02) return c;
        return float4(hsv2rgb(hs.x + 0.5 * A.x, hs.y, hs.z), c.a);
    }
    return mixRgb(c, 1.0 - c.rgb, A.x);""") { g ->
            val sf = 0.05f + g.p("soft") * 0.4f
            f4("A", g.sm(0.5f - sf, 0.5f + sf, g.pulse(g.sp)) * g.amt, b(g.i("keepLight") != 0))
        },
        ModType.TRIAD_ROTATE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x, hs.y, hs.z), A.y);""") { g ->
            val steps = 3 * g.n
            val fp = g.fr(g.t * steps)
            val off = (g.step(steps) + g.sm(1f - g.p("soft") * 0.9f - 0.05f, 1f, fp)) / 3f * (if (g.sp < 0) -1f else 1f)
            f4("A", off, g.amt)
        },
        ModType.TETRAD_POP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x, hs.y, hs.z + A.y * 0.5), A.z);""") { g ->
            val steps = 4 * g.n
            val fp = g.fr(g.t * steps)
            val off = g.step(steps) / 4f * (if (g.sp < 0) -1f else 1f)
            f4("A", off, g.p("flash") * (1f - fp) * (1f - fp) * (1f - fp), g.amt)
        },
        ModType.ANALOGOUS_DRIFT to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x * sin(T * (hs.x + sp * t)), hs.y, hs.z), A.y);""") { g ->
            f4("A", g.p("range") / 360f, g.amt)
        },
        ModType.HUE_BY_ROW to rc("""
    float v = (y - B.x) / B.y;
    if (A.z > 0.5) v = floor(v * A.w) / A.w;
    return float4(hueRot(c.rgb, A.x * sin(T * (v * A.y + sp * t))), c.a);""") { g ->
            val bands = g.p("bands")
            f4("A", g.p("shift"), bands, b(g.i("rows") != 0), (bands * 6f).coerceAtLeast(2f))
            f4("B", g.bounds.top, g.bounds.height().coerceAtLeast(1f))
        },
        ModType.HUE_BY_DISTANCE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float d = length(float2(x - ctr.x, y - ctr.y)) * A.w;
    return mixRgb(c, hsv2rgb(d * A.x - sp * t, max(hs.y, A.y), hs.z), A.z);""") { g ->
            f4("A", g.p("rings"), g.p("minSat"), g.amt, 1f / g.rad)
        },
        ModType.HUE_QUANTIZE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.05) return c;
    float best = pal[0]; float bd = 9.0;
    for (int i = 0; i < 8; i++) { float d = hueDist(hs.x, pal[i]); if (d < bd) { bd = d; best = pal[i]; } }
    return mixRgb(c, hsv2rgb(best + A.x, hs.y + (1.0 - hs.y) * A.y, hs.z), A.z);""", "uniform float pal[8];\n") { g ->
            val set = floatArrayOf(0f, 0.08f, 0.15f, 0.33f, 0.5f, 0.6f, 0.75f, 0.9f)
            val cnt = g.i("count").coerceIn(2, 8)
            val pal = FloatArray(cnt) { set[it * 8 / cnt] }
            setFloatUniform("pal", FloatArray(8) { pal[if (it < cnt) it else 0] })
            f4("A", g.sp * g.t, g.p("punch"), g.amt)
        },
        ModType.HUE_MIRROR to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    float d = c1sig(hs.x, A.x);
    return float4(hsv2rgb(A.x + d * (1.0 - 2.0 * A.y), hs.y, hs.z), c.a);""") { g ->
            f4("A", g.p("pivot") / 360f, g.amt * (if (g.sp == 0) 1f else g.pulse(g.sp)))
        },
        ModType.WARM_COOL_SPLIT to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    float w = cos(T * (hs.x - A.x));
    float target = w > 0.0 ? A.y : A.x;
    float pull = abs(w) * A.z;
    return float4(hsv2rgb(hs.x + c1sig(target, hs.x) * pull, hs.y, hs.z), c.a);""") { g ->
            val warm = g.p("balance") / 360f
            f4("A", warm, warm + 0.5f, g.amt * (if (g.sp == 0) 1f else g.pulse(g.sp)))
        },
        ModType.HUE_STROBE_SYNC to rc("""
    if (A.x == 0.0) return c;
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x, hs.y, hs.z), A.y);""") { g ->
            val beats = g.i("beats").coerceAtLeast(2)
            f4("A", ((g.step(beats) * g.i("jump").coerceAtLeast(1)) % beats) / beats.toFloat(), g.amt)
        },
        ModType.SAT_GATE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = sm(A.x - A.y, A.x + A.y, hs.y);
    return float4(sat(c.rgb, 1.0 - A.z * (1.0 - keep)), c.a);""") { g ->
            val th = if (g.sp == 0) g.p("threshold") else (g.p("threshold") + 0.3f * g.osc(g.sp)).coerceIn(0f, 1f)
            f4("A", th, g.p("soft") * 0.3f + 0.01f, g.amt)
        },
        ModType.MUTED_POP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = 1.0 - sm(A.y, A.y + 0.12, hueDist(hs.x, A.x));
    float4 muted = mixRgb(float4(sat(c.rgb, 1.0 - A.z * 0.85), c.a), float3(0.502), A.z * 0.1);
    float3 vivid = sat(c.rgb, 1.0 + 0.35 * keep);
    return mixRgb(muted, vivid, keep);""") { g ->
            f4("A", g.fr(g.p("hue") / 360f + g.sp * g.t), g.p("tolerance"), g.amt)
        },
    )
}
