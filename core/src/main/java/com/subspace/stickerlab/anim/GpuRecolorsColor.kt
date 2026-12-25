package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Ports for [GpuRecolors] (see there for what a body is): the recolors of GenFxColor.kt
 * (colorFx and filterFx). Settings that are the same for every pixel are computed in Kotlin as
 * the CPU's make-lambda computes them and passed in A, B, C (or the port's own uniforms).
 * ANAGLYPH (a pass) and SOFT_FOCUS (a draw) are not recolors and are not here. The file has no masks.
 */
object GpuRecolorsColor {
    /** [Gx.mixRgb]: [c] moved toward [to] by clamp([f]); [c] as is when [f] ≤ 0. */
    private const val H = """
float3 mixRgb(float3 c, float3 tgt, float f) { return f <= 0.0 ? c : mix(c, tgt, clamp(f, 0.0, 1.0)); }
"""

    private const val CANDY = H + """
uniform float hues[6];
float candyHue(float i) {
    float h = hues[0];
    for (int k = 1; k < 6; k++) { if (float(k) == i) h = hues[k]; }
    return h;
}
"""

    private const val PAL = H + "uniform float4 pal[8];\n"

    /** [wavePhase] of the two wave effects: C.x = shape, C.y = spokes. */
    private const val WAVE = H + """
float wph(float x, float y) {
    if (C.x > 1.5) return turnsOf(y - ctr.y, x - ctr.x) * C.y;
    if (C.x > 0.5) return length(float2(x - ctr.x, y - ctr.y)) / A.z;
    return (x * A.x + y * A.y) / A.z;
}
"""

    private fun rad(deg: Float) = Math.toRadians(deg.toDouble())

    val RECOLORS: Map<ModType, Port> = mapOf(
        // ---- colorFx ----
        ModType.CHANNEL_SWAP to Port("""
    float3 o;
    if (A.x < 0.5) o = c.grb;
    else if (A.x < 1.5) o = c.bgr;
    else if (A.x < 2.5) o = c.rbg;
    else if (A.x < 3.5) o = c.gbr;
    else o = c.brg;
    return float4(mixRgb(c.rgb, o, A.y), c.a);""", H) { g ->
            val ord = if (g.sp == 0) g.i("order") else (g.i("order") + g.step(g.n * 5)) % 5
            f4("A", ord.toFloat(), g.amt)
        },
        ModType.COLOR_POP to Port("""
    float3 h = rgb2hsv(c.rgb);
    float near = 1.0 - smoothstep(A.y, A.y + A.z, hueDist(h.x, A.x));
    if (B.x > 0.5) near = max(near, 1.0 - smoothstep(A.y, A.y + A.z, hueDist(h.x, B.y)));
    float keep = near * smoothstep(0.08, 0.2, h.y);
    return float4(sat(c.rgb, 1.0 - A.w * (1.0 - keep)), c.a);""", H) { g ->
            val target = g.fr(g.hsv(g.col("color"), FloatArray(3))[0] + g.sp * g.t)
            f4("A", target, g.p("tolerance"), g.p("soft") * 0.3f + 0.01f, g.amt)
            f4("B", b(g.p("two") > 0.5f), g.fr(g.hsv(g.col("color2"), FloatArray(3))[0] + g.sp * g.t))
        },
        ModType.HUE_WAVE to Port("""
    return float4(hueRot(c.rgb, B.x * sin(T * (wph(x, y) - A.w))), c.a);""", WAVE) { g ->
            val a = rad(g.p("angle"))
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("length") * g.u, g.sp * g.t)
            f4("B", g.amt)
            f4("C", g.i("shape").toFloat(), waveSpokes(g.p("length")).toFloat())
        },
        ModType.SAT_PULSE to Port("""
    float k = A.x;
    if (B.x > 0.0) k = mix(A.y, A.z, 0.5 - 0.5 * cos(T * (A.w - (x * B.y + y * B.z) * B.x)));
    return float4(sat(c.rgb, k), c.a);""", H) { g ->
            f4("A", g.lerp(g.p("from"), g.p("to"), g.pulse()), g.p("from"), g.p("to"), g.sp * g.t)
            val a = rad(g.p("angle"))
            f4("B", g.p("spread") * 4f / g.u, cos(a).toFloat(), sin(a).toFloat())
        },
        ModType.SOLARIZE to Port("""
    float3 v = c.rgb;
    float3 ng = (1.0 - v) * A.x / max(1.0 - A.x, 0.02);
    float3 s = float3(v.r > A.x ? ng.r : v.r, v.g > A.x ? ng.g : v.g, v.b > A.x ? ng.b : v.b);
    return float4(mixRgb(c.rgb, clamp(s, 0.0, 1.0), A.y), c.a);""", H) { g ->
            val th = if (g.sp == 0) g.p("threshold") else (g.p("threshold") + 0.35f * sin(TAU * g.sp * g.t)).coerceIn(0.02f, 0.98f)
            f4("A", th, g.amt)
        },
        ModType.SPLIT_TONE to Port("""
    float l = lum(c.rgb);
    float ws = clamp(1.0 - l * 2.0 + A.x, 0.0, 1.0) * A.y;
    float wh = clamp(l * 2.0 - 1.0 + A.x, 0.0, 1.0) * A.y;
    return float4(clamp(c.rgb + (B.rgb - 0.5) * ws + (C.rgb - 0.5) * wh, 0.0, 1.0), c.a);""", H) { g ->
            val swap = g.sp != 0 && g.step(g.n * 2) % 2 == 1
            color4("B", if (swap) g.col("high") else g.col("shadow"))
            color4("C", if (swap) g.col("shadow") else g.col("high"))
            f4("A", g.p("balance") * 0.5f, g.amt)
        },
        ModType.TEMP_SWEEP to Port("""
    return float4(clamp(c.rgb + A.x * B.rgb, 0.0, 1.0), c.a);""", H) { g ->
            val f = TEMP_AXES[g.i("axis").coerceIn(0, TEMP_AXES.size - 1)]
            f4("B", f[0], f[1], f[2])
            f4("A", g.amt * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)) * 0.22f)
        },
        ModType.NEONIZE to Port("""
    float3 h = rgb2hsv(c.rgb);
    if (h.y < 0.06) return c;
    return float4(mixRgb(c.rgb, hsv2rgb(h.x + A.x, 1.0, max(h.z, 0.9)), A.y), c.a);""", H) { g ->
            f4("A", g.sp * g.t, g.amt)
        },
        ModType.PASTELIZE to Port("""
    float3 h = rgb2hsv(c.rgb);
    return float4(mixRgb(c.rgb, hsv2rgb(h.x, h.y * 0.45, mix(h.z, 0.75 + 0.25 * h.z, A.x)), A.y), c.a);""", H) { g ->
            f4("A", g.p("light"), g.amt)
        },
        ModType.HUE_STEPS to Port("""
    float3 h = rgb2hsv(c.rgb);
    if (h.y < 0.05) return c;
    return float4(mixRgb(c.rgb, hsv2rgb(floor(h.x * A.x + 0.5) / A.x + A.y, h.y, h.z), A.z), c.a);""", H) { g ->
            f4("A", g.i("steps").coerceAtLeast(2).toFloat(), g.sp * g.t, g.amt)
        },
        ModType.LUMA_RAINBOW to Port("""
    float l = lum(c.rgb);
    float q = l * A.x - A.y;
    float hue = B.y < 0.999 ? B.x + B.y * (1.0 - abs(fract(q) * 2.0 - 1.0)) : B.x + q;
    return float4(mixRgb(c.rgb, hsv2rgb(hue, 0.85, 0.35 + 0.65 * l), A.z), c.a);""", H) { g ->
            f4("A", g.i("bands").coerceAtLeast(1).toFloat(), g.sp * g.t, g.amt)
            f4("B", g.p("start") / 360f, g.p("spread"))
        },
        ModType.LIGHT_INVERT to Port("""
    float d = (1.0 - 2.0 * lum(c.rgb)) * A.x;
    return float4(clamp(c.rgb + d, 0.0, 1.0), c.a);""", H) { g ->
            val on = if (g.sp == 0) 1f else if (0.5f - 0.5f * cos(TAU * g.sp * g.t) > 0.5f) 1f else 0f
            f4("A", g.amt * on)
        },
        ModType.PALETTE_SHUFFLE to Port("""
    float idx = clamp(floor(lum(c.rgb) * A.x), 0.0, A.x - 1.0);
    float3 tgt = pal[0].rgb;
    for (int i = 0; i < 8; i++) { if (float(i) == idx) tgt = pal[i].rgb; }
    return float4(mixRgb(c.rgb, tgt, A.y), c.a);""", PAL) { g ->
            val k = g.i("colors").coerceIn(2, 8); val st = g.step(g.n)
            val pal = FloatArray(32)
            for (j in 0 until k) {
                val col = g.shuffleColor(g.i("set"), st, j, k)
                pal[j * 4] = g.rf(col); pal[j * 4 + 1] = g.gf(col); pal[j * 4 + 2] = g.bf(col); pal[j * 4 + 3] = 1f
            }
            setFloatUniform("pal", pal)
            f4("A", k.toFloat(), g.amt)
        },
        ModType.DAY_NIGHT to Port("""
    return float4(mixRgb(c.rgb, clamp(c.rgb * A.rgb, 0.0, 1.0), A.w), c.a);""", H) { g ->
            val keys = arrayOf(floatArrayOf(1f, 1f, 1f), floatArrayOf(1.12f, 0.8f, 0.6f), floatArrayOf(0.35f, 0.45f, 0.78f), floatArrayOf(1.02f, 0.82f, 0.88f))
            val q = g.fr(g.sp * g.t + g.p("start")) * 4f; val a = floor(q).toInt() % 4; val f0 = g.sm(0f, 1f, q - floor(q))
            val b = (a + 1) % 4
            f4("A", g.lerp(keys[a][0], keys[b][0], f0), g.lerp(keys[a][1], keys[b][1], f0), g.lerp(keys[a][2], keys[b][2], f0), g.amt)
        },
        ModType.CANDY_COLORS to Port("""
    float3 h = rgb2hsv(c.rgb);
    float idx = mod(floor(h.x * 6.0 + 0.5) + A.x, 6.0);
    return float4(mixRgb(c.rgb, hsv2rgb(candyHue(idx), h.y < 0.1 ? 0.15 : 0.6, 0.55 + 0.45 * h.z), A.y), c.a);""", CANDY) { g ->
            f4("A", (if (g.sp == 0) 0 else g.step(g.n * 6)).toFloat(), g.amt)
            setFloatUniform("hues", CANDY_SETS[g.i("set").coerceIn(0, CANDY_SETS.size - 1)])
        },
        ModType.HUE_AROUND to Port("""
    return float4(hueRot(c.rgb, A.x * 360.0 * turnsOf(y - ctr.y, x - ctr.x) * A.z + 360.0 * A.y), c.a);""", H) { g ->
            f4("A", g.amt, g.sp * g.t, g.i("arms").coerceAtLeast(1).toFloat())
        },
        ModType.HUE_CHECKER to Port("""
    float cell = floor(x / A.x) + floor(y / A.x);
    if (B.x > 2.5) cell = floor(length(float2(x - ctr.x, y - ctr.y)) / A.x);
    else if (B.x > 1.5) cell = floor((x + y) * 0.7071 / A.x) + floor((x - y) * 0.7071 / A.x);
    else if (B.x > 0.5) cell = floor((x * B.y + y * B.z) / A.x);
    if (mod(cell + A.y, 2.0) < 0.5) return c;
    return float4(hueRot(c.rgb, A.z), c.a);""", H) { g ->
            val flip = g.step(g.n * 2) % 2 * (if (g.sp == 0) 0 else 1)
            f4("A", (0.03f + g.p("size") * 0.3f) * g.u, flip.toFloat(), g.amt)
            val a = rad(g.p("angle"))
            f4("B", g.i("shape").toFloat(), cos(a).toFloat(), sin(a).toFloat())
        },
        ModType.COLOR_FOCUS to Port("""
    float2 q = float2(x - ctr.x, y - ctr.y);
    float d = length(q);
    if (B.x > 3.5) d = abs(q.x);
    else if (B.x > 2.5) d = abs(q.y);
    else if (B.x > 1.5) d = (abs(q.x) + abs(q.y)) * 0.7071;
    else if (B.x > 0.5) d = max(abs(q.x), abs(q.y));
    float k = smoothstep(A.x, A.x + A.y, d);
    if (B.y > 0.5) k = 1.0 - k;
    return float4(sat(c.rgb, 1.0 - A.z * k), c.a);""", H) { g ->
            val r0 = (0.05f + g.p("radius")) * g.rad * (if (g.sp == 0) 1f else 0.75f + 0.25f * cos(TAU * g.sp * g.t))
            f4("A", r0, r0 * (0.05f + g.p("soft") * 1.5f), g.amt)
            f4("B", g.i("shape").toFloat(), b(g.p("invert") > 0.5f))
        },
        ModType.HUE_CELLS to Port("""
    float3 o = vor(x, y, A.x, 0.0);
    float3 v = hueRot(c.rgb, A.y * sin(T * (o.z + A.z)));
    if (o.y < A.w) v *= 0.35;
    return float4(v, c.a);""", H) { g ->
            f4("A", (0.04f + g.p("size") * 0.4f) * g.u, g.amt, g.sp * g.t, g.p("border") * 0.15f)
        },
        ModType.BRIGHT_WAVE to Port("""
    float d = B.x * 0.45 * sin(T * (wph(x, y) - A.w));
    return float4(clamp(c.rgb + d * tc.rgb, 0.0, 1.0), c.a);""", WAVE + "uniform float4 tc;\n") { g ->
            val a = rad(g.p("angle"))
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("length") * g.u, g.sp * g.t)
            f4("B", g.amt)
            f4("C", g.i("shape").toFloat(), waveSpokes(g.p("length")).toFloat())
            color4("tc", g.col("tint"))
        },

        // ---- filterFx ----
        ModType.DUOTONE to Port("""
    float f = clamp((lum(c.rgb) - 0.5) * A.x + 0.5 + A.z, 0.0, 1.0);
    return float4(mixRgb(c.rgb, mix(B.rgb, C.rgb, f), A.y), c.a);""", H) { g ->
            val swap = g.sp != 0 && g.step(g.n * 2) % 2 == 1
            color4("B", if (swap) g.col("light") else g.col("dark"))
            color4("C", if (swap) g.col("dark") else g.col("light"))
            f4("A", 1f + g.p("contrast"), g.amt, g.p("balance"))
        },
        ModType.CYANOTYPE to Port("""
    float f = clamp(pow(lum(c.rgb), 0.9) + (ghash(floor(x / 2.0), floor(y / 2.0), 0.0) - 0.5) * A.x, 0.0, 1.0);
    float3 tgt = mix(B.rgb, C.rgb, f);
    return float4(mixRgb(c.rgb, tgt, A.y), c.a);""", H) { g ->
            f4("A", g.p("grain") * 0.12f, g.amt)
            color4("B", g.col("dark")); color4("C", g.col("light"))
        },
        ModType.TWO_STRIP to Port("""
    float gb = (c.g + c.b) * 0.5;
    return float4(mixRgb(c.rgb, clamp(float3(c.r * 1.05, gb * 0.95, gb * 1.05), 0.0, 1.0), A.x), c.a);""", H) { g ->
            f4("A", g.amt)
        },
        ModType.EXPIRED_FILM to Port("""
    float g0 = (ghash(floor(x / 2.0), floor(y / 2.0), A.x) - 0.5) * 0.12;
    float l = lum(c.rgb);
    float3 base = clamp(float3(
        0.1 + 0.75 * mix(l, c.r, 0.7) + g0,
        0.1 + 0.75 * mix(l, c.g, 0.7) + g0,
        0.12 + 0.7 * mix(l, c.b, 0.7) + g0), 0.0, 1.0);
    return float4(mixRgb(c.rgb, mixRgb(base, B.rgb, 0.18), A.y), c.a);""", H) { g ->
            color4("B", g.fromHsv(g.hash(1, 2) + 0.08f * sin(TAU * g.sp * g.t) + g.p("cast") / 360f, 0.5f, 1f))
            f4("A", g.step(12).toFloat(), g.amt)
        },
        ModType.NIGHT_CITY to Port("""
    float l = clamp((lum(c.rgb) - 0.5) * 1.3 + 0.5, 0.0, 1.0);
    float3 tgt = clamp(float3(mix(0.05, 1.0, l * l) + c.r * 0.2, mix(0.05, 0.55, l) + c.g * 0.15, mix(0.25, 0.9, l) + c.b * 0.1), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H) { g ->
            f4("A", g.amt)
        },
        ModType.BW_FILM to Port("""
    float v = clamp((lum(c.rgb) - 0.5) * A.x + 0.5 + (ghash(floor(x / A.w), floor(y / A.w), A.z) - 0.5) * A.y, 0.0, 1.0);
    return float4(clamp(v * B.rgb, 0.0, 1.0), c.a);""", H) { g ->
            val tn = BW_TONES[g.i("tone").coerceIn(0, BW_TONES.size - 1)]
            f4("B", tn[0], tn[1], tn[2])
            val fr0 = if (g.sp == 0) 0 else g.step(g.n)
            f4("A", 1f + g.p("contrast") * 1.5f, g.p("grain") * 0.3f, fr0.toFloat(), (g.u / 300f).coerceAtLeast(1f))
        },
        ModType.MATTE_FADE to Port("""
    float3 tgt = sat(clamp(A.x + c.rgb * A.y, 0.0, 1.0), 0.85);
    return float4(mixRgb(c.rgb, tgt, A.z), c.a);""", H) { g ->
            val lo = g.p("lift") * 0.25f
            f4("A", lo, 0.94f - lo, g.amt)
        },
        ModType.SUN_BLEACHED to Port("""
    float3 s = sat(c.rgb, 0.55);
    float3 tgt = clamp(float3(0.2 + s.r * 0.82, 0.18 + s.g * 0.78, 0.12 + s.b * 0.7), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H) { g ->
            f4("A", g.amt)
        },
        ModType.UNDERWATER_TINT to Port("""
    float dd = clamp((y - A.x) / A.y, 0.0, 1.0) * A.z;
    float caus = B.y * 0.08 * A.z * sin(T * (x / B.x * 6.0 + A.w)) * sin(T * (y / B.x * 5.0 - A.w));
    float3 o = float3(
        c.r * (1.0 - 0.8 * (0.3 + dd)) + caus,
        c.g * (0.95 - 0.2 * dd) + 0.05 + caus,
        c.b * 0.9 + 0.15 * (0.5 + dd) + caus);
    return float4(clamp(o, 0.0, 1.0), c.a);""", H) { g ->
            f4("A", g.bounds.top, g.bounds.height().coerceAtLeast(1f), g.p("depth"), g.sp * g.t)
            f4("B", g.u, if (g.sp == 0) 0f else 1f)
        },
        ModType.GOLDEN_HOUR to Port("""
    float k = clamp(0.5 + ((x - ctr.x) * A.x + (y - ctr.y) * A.y) / (rad * 2.5), 0.0, 1.0) * A.z;
    float3 o = c.rgb * (1.0 + C.rgb * A.z) + B.rgb * k;
    return float4(clamp(o, 0.0, 1.0), c.a);""", H) { g ->
            val tn = SUN_TONES[g.i("tone").coerceIn(0, SUN_TONES.size - 1)]
            f4("B", tn[0], tn[1], tn[2]); f4("C", tn[3], tn[4], tn[5])
            val a = rad(g.p("angle") + 360f * g.sp * g.t)
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.amt)
        },
        ModType.MOONLIGHT to Port("""
    float3 s = sat(c.rgb, 0.3);
    float3 tgt = clamp(float3(s.r * 0.55, s.g * 0.65 + 0.03, s.b * 0.8 + 0.1), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H) { g ->
            f4("A", g.amt)
        },
        ModType.TERMINAL_GREEN to Port("""
    float along = B.x > 1.5 ? x + y : (B.x > 0.5 ? x : y);
    float l = lum(c.rgb) * (1.0 - A.x * (mod(floor(along / A.y - B.y), 2.0) < 0.5 ? 1.0 : 0.0));
    return float4(mixRgb(c.rgb, clamp(float3(l * 0.2, 0.1 + l, l * 0.35), 0.0, 1.0), A.z), c.a);""", H) { g ->
            f4("A", g.p("lines") * 0.5f, (g.u / 160f).coerceAtLeast(2f) * g.p("gap"), g.amt)
            f4("B", g.i("dir").toFloat(), 2f * g.sp * g.t)
        },
        ModType.LOFI to Port("""
    float nz = (ghash(floor(x / 2.0), floor(y / 2.0), A.x) - 0.5) * 0.1;
    float3 q = floor(float3(0.08 + c.r * 0.85 + 0.04, 0.08 + c.g * 0.8, 0.1 + c.b * 0.7) * 12.0) / 12.0;
    return float4(mixRgb(c.rgb, clamp(q + float3(nz, nz, -nz), 0.0, 1.0), A.y), c.a);""", H) { g ->
            f4("A", (if (g.sp == 0) 0 else g.step(g.n)).toFloat(), g.amt)
        },
        ModType.LOW_KEY to Port("""
    float l = lum(c.rgb);
    float k = clamp((l - 0.5) * 1.8 + 0.35, 0.0, 1.0);
    float fall = 1.0 - A.z * smoothstep(0.2 * rad * A.y, 1.4 * rad * A.y, length(float2(x - ctr.x, y - ctr.y)));
    float f = k * fall / (l + 0.02);
    return float4(mixRgb(c.rgb, clamp(c.rgb * f, 0.0, 1.0), A.x), c.a);""", H) { g ->
            f4("A", g.amt, g.p("size"), 1f - g.p("floor"))
        },
        ModType.NEGATIVE_FILM to Port("""
    float3 tgt = clamp(float3((1.0 - c.r) * 0.95 + 0.05, (1.0 - c.g) * 0.7 + 0.05, (1.0 - c.b) * 0.5 + 0.04), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H) { g ->
            f4("A", g.amt)
        },
    )

    val MASKS: Map<ModType, Port> = mapOf()
}
