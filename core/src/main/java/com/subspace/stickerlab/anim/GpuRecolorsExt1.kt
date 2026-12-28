package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.sin

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color1Fx.kt` (the CPU kernels are the reference). */
object GpuRecolorsExt1 {
    private const val EXTRA = """
float c1tr(float v) { return v < 0.0 ? ceil(v) : floor(v); }
float c1sig(float a, float b) { float d = a - b; d -= c1tr(d); if (d > 0.5) d -= 1.0; else if (d < -0.5) d += 1.0; return d; }
"""

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + EXTRA + uniforms, set)

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.HUE_PINGPONG to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x * wosc(x, y) + A.z, hs.y, hs.z), A.y);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.p("arc") / 360f, g.amt, g.p("center") / 360f)
        },
        EffectType.HUE_FREEZE_BAND to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float w = (1.0 - sm(A.y, A.y + A.z, hueDist(hs.x, A.x))) * sm(0.04, 0.14, hs.y);
    if (B.x > 0.5) w = 1.0 - w;
    float3 o = w <= 0.0 ? c.rgb : hsv2rgb(hs.x + A.w * w, hs.y, hs.z);
    if (B.y > 0.0) o = sat(o, 1.0 - B.y * (1.0 - w));
    return float4(o, c.a);""") { g ->
            f4("A", g.p("center") / 360f, g.p("width"), g.p("soft") * 0.25f + 0.01f, g.p("range") / 360f * g.osc(g.sp))
            f4("B", b(g.i("invert") != 0), g.p("rest"))
        },
        EffectType.HUE_RIPPLE to rc("""
    float d = shapeLen(x - ctr.x, y - ctr.y, A.w) * A.z;
    float s = sin(T * (d * A.y - sp * t));
    if (B.x > 0.5) s = s > 0.0 ? 1.0 : -1.0;
    return float4(hueRot(c.rgb, A.x * s * clamp(1.0 - B.y * d, 0.0, 1.0)), c.a);""") { g ->
            f4("A", g.p("shift"), g.p("rings"), 1f / g.rad, g.i("shape").toFloat())
            f4("B", b(g.i("hard") != 0), g.p("fade"))
        },
        EffectType.HUE_SCAN_BAR to rc("""
    float pr = ((x - ctr.x) * A.x + (y - ctr.y) * A.y) * B.z;
    if (C.x > 0.5) pr = length(float2(x - ctr.x, y - ctr.y)) * B.z * 2.0 - 1.4;
    float d = abs(pr - B.y);
    if (B.w > 0.0) d = abs(fract((pr - B.y) / B.w + 0.5) - 0.5) * B.w;
    float w = 1.0 - sm(A.w * 0.5, A.w * 0.5 + B.x, d);
    if (w <= 0.0) return c;
    return float4(hueRot(c.rgb, A.z * w), c.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            val wd = g.p("width")
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("shift"), wd)
            val sf = g.p("soft") * wd + 0.01f
            val ring = g.i("shape") == 1; val count = g.i("count").coerceAtLeast(1)
            val out = if (ring) wd * 0.5f + sf else 0f
            val way = 2.8f + 2f * out
            val pos = -1.4f - out + way * (if (g.i("back") != 0) 0.5f - 0.5f * cos(TAU * g.sp * g.t) else g.fr(g.sp * g.t))
            f4("B", sf, pos, 1f / g.rad, if (count == 1) 0f else way / count)
            f4("C", b(ring))
        },
        EffectType.CHANNEL_ROLL to rc("""
    float at = turnOf(A.x + partOf(x, y), 3.0);
    float3 v0 = rollc(c.rgb, int(turnOf(at * A.y, 3.0)));
    float3 v1 = rollc(c.rgb, int(turnOf((at + 1.0) * A.y, 3.0)));
    return mixRgb(c, A.z <= 0.0 ? v0 : mix(v0, v1, A.z), A.w);""", PARTS_AGSL + "float3 rollc(float3 q, int k) { return k == 0 ? q : (k == 1 ? q.gbr : q.brg); }\n") { g ->
            val steps = 3 * g.n
            val s0 = g.step(steps); val fp = g.fr(g.t * steps)
            val e = g.p("ease")
            val ez = if (e <= 0.01f) 0f else g.sm(1f - e, 1f, fp)
            setParts(g)
            f4("A", (s0 % 3).toFloat(), if (g.i("back") != 0) 2f else 1f, ez, g.amt)
        },
        EffectType.RED_ONLY_PULSE to rc("""
    float gain = mix(A.x, A.y, wpulse(x, y));
    if (A.z > 1.5) return float4(c.r, c.g, c.b * gain, c.a);
    if (A.z > 0.5) return float4(c.r, c.g * gain, c.b, c.a);
    return float4(c.r * gain, c.g, c.b, c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.p("from"), g.p("to"), g.i("channel").toFloat())
        },
        EffectType.BLUE_DRAIN to rc("""
    float dr = A.x * wpulse(x, y);
    if (A.z > 1.5) return float4(c.r * (1.0 - dr), c.g + c.r * dr * A.y * 0.1, c.b + c.r * dr * A.y * 0.3, c.a);
    if (A.z > 0.5) return float4(c.r + c.g * dr * A.y * 0.3, c.g * (1.0 - dr), c.b + c.g * dr * A.y * 0.1, c.a);
    return float4(c.r + c.b * dr * A.y * 0.3, c.g + c.b * dr * A.y * 0.1, c.b * (1.0 - dr), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt, g.p("warm"), g.i("channel").toFloat())
        },
        EffectType.GREEN_SCREEN_WASH to rc("""
    float sh = 1.0 - sm(0.0, A.x, lum(c.rgb));
    if (A.z > 1.5) sh = 0.8; else if (A.z > 0.5) sh = sm(1.0 - A.x, 1.0, lum(c.rgb));
    float s = sh * sh * A.y;
    return float4(c.rgb + s * B.rgb, c.a);""") { g ->
            f4("A", g.p("reach"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse(g.sp)), g.i("where").toFloat())
            val add = WASH_SPILLS[g.i("screen").coerceIn(0, WASH_SPILLS.size - 1)]
            f4("B", add[0], add[1], add[2])
        },
        EffectType.COMPLEMENT_FLIP to rc("""
    float k = sm(0.5 - A.z, 0.5 + A.z, wpulse(x, y)) * A.x;
    if (k <= 0.001) return c;
    if (A.y > 0.5) {
        float3 hs = rgb2hsv(c.rgb);
        if (hs.y < 0.02) return c;
        return float4(hsv2rgb(hs.x + A.w * k, hs.y, hs.z), c.a);
    }
    return mixRgb(c, 1.0 - c.rgb, k);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt, b(g.i("keepLight") != 0), 0.05f + g.p("soft") * 0.4f, g.p("turn") / 360f)
        },
        EffectType.TRIAD_ROTATE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x + partOf(x, y) * A.w, hs.y, hs.z), A.y);""", PARTS_AGSL) { g ->
            val steps = 3 * g.n
            val fp = g.fr(g.t * steps)
            val off = (g.step(steps) + g.sm(1f - g.p("soft") * 0.9f - 0.05f, 1f, fp)) / 3f * (if (g.i("back") != 0) -1f else 1f)
            setParts(g)
            f4("A", off, g.amt, 0f, (if (g.i("back") != 0) -1f else 1f) / 3f)
        },
        EffectType.TETRAD_POP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x + partOf(x, y) * A.w, hs.y, hs.z + A.y * 0.5), A.z);""", PARTS_AGSL) { g ->
            val steps = 4 * g.n
            val fp = g.fr(g.t * steps)
            val off = g.step(steps) / 4f * (if (g.i("back") != 0) -1f else 1f)
            setParts(g)
            f4("A", off, g.p("flash") * (1f - fp) * (1f - fp) * (1f - fp), g.amt, (if (g.i("back") != 0) -1f else 1f) / 4f)
        },
        EffectType.ANALOGOUS_DRIFT to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + A.x * sin(T * (hs.x * A.z + sp * t - behind(x, y))), hs.y, hs.z), A.y);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.p("range") / 360f, g.amt, g.i("waves").coerceAtLeast(1).toFloat())
        },
        EffectType.HUE_BY_ROW to rc("""
    float vy = (y - B.x) / B.y; float vx = (x - B.z) / B.w;
    float v = vy;
    if (C.x > 2.5) v = length(float2(x - ctr.x, y - ctr.y)) / rad;
    else if (C.x > 1.5) v = (vx + vy) * 0.5;
    else if (C.x > 0.5) v = vx;
    if (C.y > 0.0) v += C.y * sin(T * 2.0 * (C.x > 0.5 && C.x < 1.5 ? vy : vx));
    if (A.z > 0.5) v = floor(v * A.w) / A.w;
    return float4(hueRot(c.rgb, A.x * sin(T * (v * A.y + sp * t))), c.a);""") { g ->
            val bands = g.p("bands")
            f4("A", g.p("shift"), bands, b(g.i("rows") != 0), (bands * 6f).coerceAtLeast(2f))
            f4("B", g.bounds.top, g.bounds.height().coerceAtLeast(1f), g.bounds.left, g.bounds.width().coerceAtLeast(1f))
            f4("C", g.i("dir").toFloat(), g.p("bend") * 0.12f)
        },
        EffectType.HUE_BY_DISTANCE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float d = shapeLen(x - ctr.x, y - ctr.y, B.x) * A.w;
    float arm = B.y == 0.0 ? 0.0 : turnsOf(y - ctr.y, x - ctr.x) * B.y;
    return mixRgb(c, hsv2rgb(d * A.x - sp * t + arm, max(hs.y, A.y), hs.z), A.z);""") { g ->
            f4("A", g.p("rings"), g.p("minSat"), g.amt, 1f / g.rad)
            f4("B", g.i("shape").toFloat(), g.i("twist").toFloat())
        },
        EffectType.HUE_QUANTIZE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.05) return c;
    float best = pal[0]; float bd = 9.0;
    for (int i = 0; i < 8; i++) { float d = hueDist(hs.x, pal[i]); if (d < bd) { bd = d; best = pal[i]; } }
    return mixRgb(c, hsv2rgb(best + A.x, hs.y + (1.0 - hs.y) * A.y, hs.z), A.z);""", "uniform float pal[8];\n") { g ->
            val set = MARKER_HUES[g.i("set").coerceIn(0, MARKER_HUES.size - 1)]; val start = g.p("start") / 360f
            val cnt = g.i("count").coerceIn(2, 8)
            val pal = FloatArray(cnt) { set[it * 8 / cnt] + start }
            setFloatUniform("pal", FloatArray(8) { pal[if (it < cnt) it else 0] })
            f4("A", g.sp * g.t, g.p("punch"), g.amt)
        },
        EffectType.HUE_MIRROR to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    float k = A.y * wpulse(x, y);
    float d = c1sig(hs.x, A.x);
    return float4(hsv2rgb(A.x + d * (1.0 - 2.0 * k) + A.z * k, hs.y, hs.z), c.a);""", ACROSS_AGSL) { g ->
            f4("A", g.p("pivot") / 360f, g.amt, g.p("turn") / 360f)
            setAcross(g)
        },
        EffectType.WARM_COOL_SPLIT to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    float w = cos(T * (hs.x - A.x));
    float target = w > 0.0 ? A.y : A.x;
    float pull = abs(w) * A.z * wpulse(x, y);
    if (A.w > 1.5) { if (w > 0.0) pull = 0.0; } else if (A.w > 0.5) { if (w <= 0.0) pull = 0.0; }
    return float4(hsv2rgb(hs.x + c1sig(target, hs.x) * pull, hs.y, hs.z), c.a);""", ACROSS_AGSL) { g ->
            val warm = g.p("balance") / 360f
            f4("A", warm, warm + g.p("apart") / 360f, g.amt, g.i("only").toFloat())
            setAcross(g)
        },
        EffectType.HUE_STROBE_SYNC to rc("""
    float at = turnOf(A.x + partOf(x, y), A.z);
    float off = 0.0;
    for (int i = 0; i < 16; i++) { if (float(i) == at) off = offs[i]; }
    if (off == 0.0) return c;
    float3 hs = rgb2hsv(c.rgb);
    if (hs.y < 0.03) return c;
    return mixRgb(c, hsv2rgb(hs.x + off, hs.y, hs.z), A.y);""", PARTS_AGSL + "uniform float offs[16];\n") { g ->
            val beats = g.i("beats").coerceAtLeast(2)
            val hues = g.strobeHues()
            setFloatUniform("offs", FloatArray(16) { if (it < hues.size) hues[it] else 0f })
            setParts(g)
            f4("A", g.step(beats).toFloat(), g.amt, beats.toFloat())
        },
        EffectType.SAT_GATE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = sm(A.x - A.y, A.x + A.y, hs.y);
    return float4(grayed(c.rgb, A.z * (A.w > 0.5 ? keep : 1.0 - keep)), c.a);""", GRAY_AGSL) { g ->
            val th = if (g.sp == 0) g.p("threshold") else (g.p("threshold") + 0.3f * g.osc(g.sp)).coerceIn(0f, 1f)
            f4("A", th, g.p("soft") * 0.3f + 0.01f, g.amt, b(g.i("invert") != 0))
            setGray(g)
        },
        EffectType.MUTED_POP to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float d = hueDist(hs.x, A.x);
    if (B.x > 0.5) d = min(d, hueDist(hs.x, B.y));
    float keep = 1.0 - sm(A.y, A.y + 0.12, d);
    float4 muted = mixRgb(float4(sat(c.rgb, 1.0 - A.z * 0.85), c.a), float3(0.502), A.z * 0.1);
    muted.rgb *= 1.0 - B.z;
    float3 vivid = sat(c.rgb, 1.0 + 0.35 * keep);
    return mixRgb(muted, vivid, keep);""") { g ->
            f4("A", g.fr(g.p("hue") / 360f + g.sp * g.t), g.p("tolerance"), g.amt)
            f4("B", b(g.i("two") != 0), g.fr(g.p("hue2") / 360f + g.sp * g.t), g.p("dark") * 0.8f)
        },
    )
}
