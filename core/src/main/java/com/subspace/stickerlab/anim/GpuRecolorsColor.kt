package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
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

    val RECOLORS: Map<EffectType, Port> = mapOf(
        // ---- colorFx ----
        EffectType.CHANNEL_SWAP to Port("""
    float ord = turnOf(A.x + partOf(x, y), 5.0);
    float3 o;
    if (ord < 0.5) o = c.grb;
    else if (ord < 1.5) o = c.bgr;
    else if (ord < 2.5) o = c.rbg;
    else if (ord < 3.5) o = c.gbr;
    else o = c.brg;
    if (A.z > 0.5) o = clamp(o * lum(c.rgb) / max(lum(o), 0.02), 0.0, 1.0);
    return float4(mixRgb(c.rgb, o, A.y), c.a);""", H + PARTS_AGSL) { g ->
            val ord = if (g.sp == 0) g.i("order") else (g.i("order") + g.step(g.n * 5)) % 5
            f4("A", ord.toFloat(), g.amt, b(g.i("keep") != 0))
            setParts(g)
        },
        EffectType.COLOR_POP to Port("""
    float3 h = rgb2hsv(c.rgb);
    float near = 1.0 - smoothstep(A.y, A.y + A.z, hueDist(h.x, A.x));
    if (B.x > 0.5) near = max(near, 1.0 - smoothstep(A.y, A.y + A.z, hueDist(h.x, B.y)));
    float keep = near * smoothstep(0.08, 0.2, h.y);
    return float4(sat(c.rgb, 1.0 - A.w * (1.0 - keep)), c.a);""", H) { g ->
            val target = g.fr(g.hsv(g.col("color"), FloatArray(3))[0] + g.sp * g.t)
            f4("A", target, g.p("tolerance"), g.p("soft") * 0.3f + 0.01f, g.amt)
            f4("B", b(g.p("two") > 0.5f), g.fr(g.hsv(g.col("color2"), FloatArray(3))[0] + g.sp * g.t))
        },
        EffectType.HUE_WAVE to Port("""
    return float4(hueRot(c.rgb, B.x * sin(T * (wph(x, y) - A.w))), c.a);""", WAVE) { g ->
            val a = rad(g.p("angle"))
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("length") * g.u, g.sp * g.t)
            f4("B", g.amt)
            f4("C", g.i("shape").toFloat(), waveSpokes(g.p("length")).toFloat())
        },
        EffectType.SAT_PULSE to Port("""
    float k = A.x;
    if (B.x > 0.0) k = mix(A.y, A.z, 0.5 - 0.5 * cos(T * (A.w - (x * B.y + y * B.z) * B.x)));
    return float4(sat(c.rgb, k), c.a);""", H) { g ->
            f4("A", g.lerp(g.p("from"), g.p("to"), g.pulse()), g.p("from"), g.p("to"), g.sp * g.t)
            val a = rad(g.p("angle"))
            f4("B", g.p("spread") * 4f / g.u, cos(a).toFloat(), sin(a).toFloat())
        },
        EffectType.SOLARIZE to Port("""
    float3 v = A.w > 0.5 ? float3(lum(c.rgb)) : c.rgb;
    float3 s;
    if (A.z > 0.5) {
        float3 ng = 1.0 - v * (1.0 - A.x) / max(A.x, 0.02);
        s = float3(v.r < A.x ? ng.r : v.r, v.g < A.x ? ng.g : v.g, v.b < A.x ? ng.b : v.b);
    } else {
        float3 ng = (1.0 - v) * A.x / max(1.0 - A.x, 0.02);
        s = float3(v.r > A.x ? ng.r : v.r, v.g > A.x ? ng.g : v.g, v.b > A.x ? ng.b : v.b);
    }
    if (A.w > 0.5) s = c.rgb + s - v;
    return float4(mixRgb(c.rgb, clamp(s, 0.0, 1.0), A.y), c.a);""", H) { g ->
            val th = if (g.sp == 0) g.p("threshold") else (g.p("threshold") + 0.35f * sin(TAU * g.sp * g.t)).coerceIn(0.02f, 0.98f)
            f4("A", th, g.amt, b(g.i("flip") != 0), b(g.i("by") == 1))
        },
        EffectType.SPLIT_TONE to Port("""
    float3 v = A.w == 1.0 ? c.rgb : sat(c.rgb, A.w);
    float l = lum(v);
    float wm = clamp(1.2 - abs(l * 2.0 - 1.0), 0.0, 1.0) * A.z;
    float ws = clamp(1.0 - l * 2.0 + A.x, 0.0, 1.0) * A.y;
    float wh = clamp(l * 2.0 - 1.0 + A.x, 0.0, 1.0) * A.y;
    return float4(clamp(v + (B.rgb - 0.5) * ws + (C.rgb - 0.5) * wh + (mdc.rgb - 0.5) * wm, 0.0, 1.0), c.a);""", H + "uniform float4 mdc;\n") { g ->
            val swap = g.sp != 0 && g.step(g.n * 2) % 2 == 1
            color4("B", if (swap) g.col("high") else g.col("shadow"))
            color4("C", if (swap) g.col("shadow") else g.col("high"))
            f4("A", g.p("balance") * 0.5f, g.amt, g.p("mids"), g.p("sat"))
            color4("mdc", g.col("mid"))
        },
        EffectType.TEMP_SWEEP to Port("""
    return float4(clamp(c.rgb + A.x * B.rgb, 0.0, 1.0), c.a);""", H) { g ->
            val f = TEMP_AXES[g.i("axis").coerceIn(0, TEMP_AXES.size - 1)]
            f4("B", f[0], f[1], f[2])
            f4("A", g.amt * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)) * 0.22f)
        },
        EffectType.NEONIZE to Port("""
    float3 h = rgb2hsv(c.rgb);
    if (h.y < 0.06) return c;
    if (A.z > 1.5) h.x = floor(h.x * A.z + 0.5) / A.z;
    return float4(mixRgb(c.rgb, hsv2rgb(h.x + A.x + slopeAt(x, y), 1.0, max(h.z, 0.9)), A.y), c.a);""", H + SLOPE_AGSL) { g ->
            f4("A", g.sp * g.t, g.amt, g.i("hues").toFloat())
            setSlope(g)
        },
        EffectType.PASTELIZE to Port("""
    float3 h = rgb2hsv(c.rgb);
    float3 o = hsv2rgb(h.x, h.y * A.z, mix(h.z, 0.75 + 0.25 * h.z, A.x));
    return float4(mixRgb(c.rgb, mix(o, tint.rgb, A.w), A.y), c.a);""", H + "uniform float4 tint;\n") { g ->
            f4("A", g.p("light"), g.amt, g.p("sat"), g.p("wash") * 0.8f)
            color4("tint", g.col("tint"))
        },
        EffectType.HUE_STEPS to Port("""
    float3 h = rgb2hsv(c.rgb);
    if (h.y < 0.05) return c;
    if (B.x > 0.5) h.y = floor(h.y * B.x + 0.5) / B.x;
    return float4(mixRgb(c.rgb, hsv2rgb(floor((h.x - A.w) * A.x + 0.5) / A.x + A.y + A.w, h.y, h.z), A.z), c.a);""", H) { g ->
            f4("A", g.i("steps").coerceAtLeast(2).toFloat(), g.sp * g.t, g.amt, g.p("start") / 360f)
            f4("B", g.i("sats") - 1f)
        },
        EffectType.LUMA_RAINBOW to Port("""
    float l = lum(c.rgb);
    float q = l * A.x - A.y;
    float hue = B.y < 0.999 ? B.x + B.y * (1.0 - abs(fract(q) * 2.0 - 1.0)) : B.x + q;
    return float4(mixRgb(c.rgb, hsv2rgb(hue, 0.85, 0.35 + 0.65 * l), A.z), c.a);""", H) { g ->
            f4("A", g.i("bands").coerceAtLeast(1).toFloat(), g.sp * g.t, g.amt)
            f4("B", g.p("start") / 360f, g.p("spread"))
        },
        EffectType.LIGHT_INVERT to Port("""
    float l = lum(c.rgb);
    float k = A.y;
    if (acr.w > 0.5) { float q = wpulse(x, y); k = A.z > 0.0 ? sm01(0.5 - A.z, 0.5 + A.z, q) : (q > 0.5 ? 1.0 : 0.0); }
    if ((A.w > 0.5 && A.w < 1.5 && l > 0.5) || (A.w > 1.5 && l < 0.5)) k = 0.0;
    float d = (1.0 - 2.0 * l) * k * A.x;
    return float4(clamp(c.rgb + d, 0.0, 1.0), c.a);""", H + ACROSS_AGSL + "float sm01(float a, float b, float v) { float k = clamp((v - a) / (b - a), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }\n") { g ->
            val soft = g.p("soft") * 0.5f; val q = 0.5f - 0.5f * cos(TAU * g.sp * g.t)
            val on = if (g.sp == 0) 1f else if (soft > 0f) g.sm(0.5f - soft, 0.5f + soft, q) else if (q > 0.5f) 1f else 0f
            setAcross(g)
            f4("A", g.amt, on, soft, g.i("where").toFloat())
        },
        EffectType.PALETTE_SHUFFLE to Port("""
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
        EffectType.DAY_NIGHT to Port("""
    return float4(mixRgb(c.rgb, clamp(c.rgb * A.rgb, 0.0, 1.0), A.w), c.a);""", H) { g ->
            val keys = arrayOf(floatArrayOf(1f, 1f, 1f), floatArrayOf(1.12f, 0.8f, 0.6f), floatArrayOf(0.35f, 0.45f, 0.78f), floatArrayOf(1.02f, 0.82f, 0.88f))
            val q = g.fr(g.sp * g.t + g.p("start")) * 4f; val a = floor(q).toInt() % 4; val f0 = g.sm(0f, 1f, q - floor(q))
            val b = (a + 1) % 4
            f4("A", g.lerp(keys[a][0], keys[b][0], f0), g.lerp(keys[a][1], keys[b][1], f0), g.lerp(keys[a][2], keys[b][2], f0), g.amt)
        },
        EffectType.CANDY_COLORS to Port("""
    float3 h = rgb2hsv(c.rgb);
    float idx = mod(floor(h.x * 6.0 + 0.5) + A.x, 6.0);
    return float4(mixRgb(c.rgb, hsv2rgb(candyHue(idx), h.y < 0.1 ? 0.15 : 0.6, 0.55 + 0.45 * h.z), A.y), c.a);""", CANDY) { g ->
            f4("A", (if (g.sp == 0) 0 else g.step(g.n * 6)).toFloat(), g.amt)
            setFloatUniform("hues", CANDY_SETS[g.i("set").coerceIn(0, CANDY_SETS.size - 1)])
        },
        EffectType.HUE_AROUND to Port("""
    return float4(hueRot(c.rgb, A.x * 360.0 * turnsOf(y - ctr.y, x - ctr.x) * A.z + 360.0 * A.y), c.a);""", H) { g ->
            f4("A", g.amt, g.sp * g.t, g.i("arms").coerceAtLeast(1).toFloat())
        },
        EffectType.HUE_CHECKER to Port("""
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
        EffectType.COLOR_FOCUS to Port("""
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
        EffectType.HUE_CELLS to Port("""
    float3 o = vor(x, y, A.x, 0.0);
    float3 v = hueRot(c.rgb, A.y * sin(T * (o.z + A.z)));
    if (o.y < A.w) v *= 0.35;
    return float4(v, c.a);""", H) { g ->
            f4("A", (0.04f + g.p("size") * 0.4f) * g.u, g.amt, g.sp * g.t, g.p("border") * 0.15f)
        },
        EffectType.BRIGHT_WAVE to Port("""
    float d = B.x * 0.45 * sin(T * (wph(x, y) - A.w));
    return float4(clamp(c.rgb + d * tc.rgb, 0.0, 1.0), c.a);""", WAVE + "uniform float4 tc;\n") { g ->
            val a = rad(g.p("angle"))
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.p("length") * g.u, g.sp * g.t)
            f4("B", g.amt)
            f4("C", g.i("shape").toFloat(), waveSpokes(g.p("length")).toFloat())
            color4("tc", g.col("tint"))
        },

        // ---- filterFx ----
        EffectType.DUOTONE to Port("""
    float f = clamp((lum(c.rgb) - 0.5) * A.x + 0.5 + A.z, 0.0, 1.0);
    return float4(mixRgb(c.rgb, mix(B.rgb, C.rgb, f), A.y), c.a);""", H) { g ->
            val swap = g.sp != 0 && g.step(g.n * 2) % 2 == 1
            color4("B", if (swap) g.col("light") else g.col("dark"))
            color4("C", if (swap) g.col("dark") else g.col("light"))
            f4("A", 1f + g.p("contrast"), g.amt, g.p("balance"))
        },
        EffectType.CYANOTYPE to Port("""
    float f = clamp(pow(lum(c.rgb), 0.9) + (ghash(floor(x / 2.0), floor(y / 2.0), 0.0) - 0.5) * A.x, 0.0, 1.0);
    float3 tgt = mix(B.rgb, C.rgb, f);
    return float4(mixRgb(c.rgb, tgt, A.y), c.a);""", H) { g ->
            f4("A", g.p("grain") * 0.12f, g.amt)
            color4("B", g.col("dark")); color4("C", g.col("light"))
        },
        EffectType.TWO_STRIP to Port("""
    float3 o = clamp(float3(dot(c.rgb, m0.rgb), dot(c.rgb, m1.rgb), dot(c.rgb, m2.rgb)), 0.0, 1.0);
    if (A.y != 1.0) o = sat(o, A.y);
    return float4(mixRgb(c.rgb, o, A.x), c.a);""", H + "uniform float4 m0;\nuniform float4 m1;\nuniform float4 m2;\n") { g ->
            f4("A", g.amt, g.p("sat"))
            val m = STRIP_PAIRS[g.i("pair").coerceIn(0, STRIP_PAIRS.size - 1)]
            for (k in 0..2) f4("m$k", m[k * 3], m[k * 3 + 1], m[k * 3 + 2])
        },
        EffectType.EXPIRED_FILM to Port("""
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
        EffectType.NIGHT_CITY to Port("""
    float l = clamp((lum(c.rgb) - 0.5) * A.y + 0.5, 0.0, 1.0);
    float3 tgt = clamp(float3(mix(B.x, C.x, l * l) + c.r * 0.2, mix(B.y, C.y, l) + c.g * 0.15, mix(B.z, C.z, l) + c.b * 0.1), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H) { g ->
            f4("A", g.amt, g.p("contrast"))
            val q = CITY_LIGHTS[g.i("city").coerceIn(0, CITY_LIGHTS.size - 1)]
            f4("B", q[0], q[1], q[2]); f4("C", q[3], q[4], q[5])
        },
        EffectType.BW_FILM to Port("""
    float v = clamp((lum(c.rgb) - 0.5) * A.x + 0.5 + (ghash(floor(x / A.w), floor(y / A.w), A.z) - 0.5) * A.y, 0.0, 1.0);
    return float4(clamp(v * B.rgb, 0.0, 1.0), c.a);""", H) { g ->
            val tn = BW_TONES[g.i("tone").coerceIn(0, BW_TONES.size - 1)]
            f4("B", tn[0], tn[1], tn[2])
            val fr0 = if (g.sp == 0) 0 else g.step(g.n)
            f4("A", 1f + g.p("contrast") * 1.5f, g.p("grain") * 0.3f, fr0.toFloat(), (g.u / 300f).coerceAtLeast(1f))
        },
        EffectType.MATTE_FADE to Port("""
    float3 tgt = sat(clamp(A.x * B.rgb + c.rgb * A.y, 0.0, 1.0), A.w);
    return float4(mixRgb(c.rgb, tgt, A.z), c.a);""", H) { g ->
            val lo = g.p("lift") * 0.25f
            f4("A", lo, g.p("white") - lo, g.amt, g.p("sat"))
            color4("B", g.col("tint"))
        },
        EffectType.SUN_BLEACHED to Port("""
    float3 s = sat(c.rgb, A.y);
    float3 tgt = clamp(B.rgb + s * C.rgb, 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x * clamp(1.0 - 0.5 * slp.w - slopeAt(x, y), 0.0, 1.0)), c.a);""", H + SLOPE_AGSL) { g ->
            f4("A", g.amt, g.p("sat"))
            val q = BLEACH_TONES[g.i("tone").coerceIn(0, BLEACH_TONES.size - 1)]
            f4("B", q[0], q[2], q[4]); f4("C", q[1], q[3], q[5])
            setSlope(g)
        },
        EffectType.UNDERWATER_TINT to Port("""
    float dd = clamp((y - A.x) / A.y, 0.0, 1.0) * A.z;
    float caus = B.y * 0.08 * A.z * sin(T * (x / B.x * 6.0 / B.z + A.w)) * sin(T * (y / B.x * 5.0 / B.z - A.w));
    float3 o = float3(
        c.r * (1.0 - C.x * (0.3 + dd)) + caus,
        c.g * (C.y - C.z * dd) + C.w + caus,
        c.b * wat.x + wat.y * (0.5 + dd) + caus);
    return float4(clamp(o, 0.0, 1.0), c.a);""", H + "uniform float2 wat;\n") { g ->
            f4("A", g.bounds.top, g.bounds.height().coerceAtLeast(1f), g.p("depth"), g.sp * g.t)
            f4("B", g.u, if (g.sp == 0) 0f else g.p("light"), g.p("scale"))
            val q = WATERS[g.i("water").coerceIn(0, WATERS.size - 1)]
            f4("C", q[0], q[1], q[2], q[3])
            setFloatUniform("wat", q[4], q[5])
        },
        EffectType.GOLDEN_HOUR to Port("""
    float k = clamp(0.5 + ((x - ctr.x) * A.x + (y - ctr.y) * A.y) / (rad * 2.5), 0.0, 1.0) * A.z;
    float3 o = c.rgb * (1.0 + C.rgb * A.z) + B.rgb * k;
    return float4(clamp(o, 0.0, 1.0), c.a);""", H) { g ->
            val tn = SUN_TONES[g.i("tone").coerceIn(0, SUN_TONES.size - 1)]
            f4("B", tn[0], tn[1], tn[2]); f4("C", tn[3], tn[4], tn[5])
            val a = rad(g.p("angle") + 360f * g.sp * g.t)
            f4("A", cos(a).toFloat(), sin(a).toFloat(), g.amt)
        },
        EffectType.MOONLIGHT to Port("""
    float3 s = sat(c.rgb, A.y);
    float3 tgt = clamp((s * B.rgb + C.rgb) * (1.0 - 1.4 * slopeAt(x, y)), 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H + SLOPE_AGSL) { g ->
            f4("A", g.amt, g.p("sat"))
            val q = MOONS[g.i("moon").coerceIn(0, MOONS.size - 1)]
            f4("B", q[0], q[2], q[4]); f4("C", q[1], q[3], q[5])
            setSlope(g)
        },
        EffectType.TERMINAL_GREEN to Port("""
    float along = B.x > 1.5 ? x + y : (B.x > 0.5 ? x : y);
    float l = lum(c.rgb) * (1.0 - A.x * (mod(floor(along / A.y - B.y), 2.0) < 0.5 ? 1.0 : 0.0));
    return float4(mixRgb(c.rgb, clamp(float3(l * 0.2, 0.1 + l, l * 0.35), 0.0, 1.0), A.z), c.a);""", H) { g ->
            f4("A", g.p("lines") * 0.5f, (g.u / 160f).coerceAtLeast(2f) * g.p("gap"), g.amt)
            f4("B", g.i("dir").toFloat(), 2f * g.sp * g.t)
        },
        EffectType.LOFI to Port("""
    float nz = (ghash(floor(x / 2.0), floor(y / 2.0), A.x) - 0.5) * 0.1 * A.w;
    float3 q = floor((B.rgb + c.rgb * C.rgb) * A.z) / A.z;
    return float4(mixRgb(c.rgb, clamp(q + float3(nz, nz, -nz), 0.0, 1.0), A.y), c.a);""", H) { g ->
            f4("A", (if (g.sp == 0) 0 else g.step(g.n)).toFloat(), g.amt, g.i("steps").coerceAtLeast(2).toFloat(), g.p("grain"))
            val m = LOFI_CASTS[g.i("cast").coerceIn(0, LOFI_CASTS.size - 1)]
            f4("B", m[0], m[2], m[4]); f4("C", m[1], m[3], m[5])
        },
        EffectType.LOW_KEY to Port("""
    float l = lum(c.rgb);
    float k = clamp((l - 0.5) * 1.8 + 0.35, 0.0, 1.0);
    float fall = 1.0 - A.z * smoothstep(0.2 * rad * A.y, 1.4 * rad * A.y, length(float2(x - ctr.x, y - ctr.y)));
    float f = k * fall / (l + 0.02);
    return float4(mixRgb(c.rgb, clamp(c.rgb * f, 0.0, 1.0), A.x), c.a);""", H) { g ->
            f4("A", g.amt, g.p("size"), 1f - g.p("floor"))
        },
        EffectType.NEGATIVE_FILM to Port("""
    if (acr.w > 0.5 && wosc(x, y) <= 0.0) return c;
    float3 tgt = clamp(clamp(0.5 + (0.5 - c.rgb) * A.y, 0.0, 1.0) * B.rgb + C.rgb, 0.0, 1.0);
    return float4(mixRgb(c.rgb, tgt, A.x), c.a);""", H + ACROSS_AGSL) { g ->
            f4("A", g.amt, g.p("contrast"))
            val q = FILM_BASES[g.i("base").coerceIn(0, FILM_BASES.size - 1)]
            f4("B", q[0], q[2], q[4]); f4("C", q[1], q[3], q[5])
            setAcross(g)
        },
    )

    val MASKS: Map<EffectType, Port> = mapOf()
}
