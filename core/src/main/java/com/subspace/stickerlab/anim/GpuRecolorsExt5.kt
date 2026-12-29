package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.exp
import kotlin.math.max

/** Ports for [GpuRecolors] of the drop-in effects of `ext/Color3Fx.kt` (tone curves, spot colors, moods). */
object GpuRecolorsExt5 {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + uniforms, set)

    private const val ISOLATE = """
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.x, A.x + A.y, hueDist(hs.x, A.w))) * sm(0.2, 0.4, hs.y);
    return float4(grayed(c.rgb, A.z * (B.x > 0.5 ? keep : 1.0 - keep)), c.a);"""

    private fun isolate(hue: Float) = rc(ISOLATE, GRAY_AGSL) { g ->
        setGray(g)
        f4("B", b(g.i("invert") != 0))
        f4("A", g.p("tolerance"), g.p("soft") * 0.1f + 0.01f, g.amt * g.pulse(g.sp), hue)
    }

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.VIBRANCE_BOOST to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float skin = (1.0 - sm(0.04, 0.1, hueDist(hs.x, A.z))) * A.x;
    float ns = hs.y + (1.0 - hs.y) * (1.0 - hs.y) * A.y * wpulse(x, y) * 1.2 * (1.0 - skin);
    return float4(hsv2rgb(hs.x, ns, hs.z), c.a);""", ACROSS_AGSL) { g ->
            f4("A", g.p("protect"), g.amt, 0.06f + g.p("near") / 360f)
            setAcross(g)
        },
        EffectType.SAT_WAVE_V to rc("""
    float v = C.x > 0.5 ? length(float2(x - ctr.x, y - ctr.y)) * B.x : x * B.x + y * B.y + B.z;
    float d = abs(fract(v - sp * t + 0.5) - 0.5);
    float w = 1.0 - sm(0.0, A.z * 0.5, d);
    if (C.y > 0.5) w = 1.0 - w;
    return float4(sat(c.rgb, 1.0 - A.w + A.w * w), c.a);""") { g ->
            val dir = g.i("dir"); val count = g.i("count").coerceAtLeast(1)
            val way = if (dir % 2 == 0) count.toFloat() else -count.toFloat()
            val per = way / when (dir) { 0, 1 -> max(1f, g.bounds.height()); 2, 3 -> max(1f, g.bounds.width()); else -> g.rad }
            if (dir < 2) f4("B", 0f, per, -g.bounds.top * per) else f4("B", per, 0f, -g.bounds.left * per)
            f4("C", b(dir > 3), b(g.i("invert") != 0))
            f4("A", 0f, 0f, g.p("band"), g.amt)
        },
        EffectType.GRAY_BREATH to rc("""
    return float4(grayed(c.rgb, A.x * wpulse(x, y)), c.a);""", GRAY_AGSL + ACROSS_AGSL) { g ->
            setGray(g); setAcross(g)
            f4("A", g.amt)
        },
        EffectType.VALUE_QUANTIZE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    if (A.z > 1.5) hs.x = floor(hs.x * A.z + 0.5) / A.z;
    if (A.w > 0.5) hs.y = floor(hs.y * A.w + 0.5) / A.w;
    return mixRgb(c, hsv2rgb(hs.x, hs.y, floor(hs.z * A.x + 0.5) / A.x), A.y);""") { g ->
            f4("A", (g.i("levels") - 1).coerceAtLeast(1).toFloat(), g.amt, g.i("hues").toFloat(), g.i("sats") - 1f)
        },
        EffectType.SHADOW_LIFT_PULSE to rc("""
    float w = (1.0 - sm(0.0, A.y, lum(c.rgb))) * A.x * wpulse(x, y);
    return float4(c.rgb + (B.rgb - c.rgb) * w, c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt, g.p("reach"))
            val to = g.liftTo(g.col("to"))
            f4("B", to[0], to[1], to[2])
        },
        EffectType.HIGHLIGHT_CRUSH to rc("""
    float top = 1.0 - A.x * wpulse(x, y);
    if (A.y > 0.5) return float4(c.rgb * min(1.0, top / max(0.01, max(c.r, max(c.g, c.b)))), c.a);
    return float4(min(c.rgb, float3(top)), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", 0.5f * g.amt, b(g.i("keep") != 0))
        },
        EffectType.MIDTONE_SQUEEZE to rc("""
    float3 s3 = float3(sm(A.y, A.z, c.r), sm(A.y, A.z, c.g), sm(A.y, A.z, c.b));
    return float4(mix(c.rgb, s3, A.x * wpulse(x, y)), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt, 0.3f - g.p("bias") + 0.19f * g.p("hard"), 0.7f - g.p("bias") - 0.19f * g.p("hard"))
        },
        EffectType.CONTRAST_BREATH to rc("""
    return float4(A.y + (c.rgb - A.y) * max(0.2, 1.0 + A.x * wosc(x, y)), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt * 1.5f, g.p("pivot"))
        },
        EffectType.GAMMA_WOBBLE to rc("""
    float3 gm = exp(A.x * sin(T * (sp * t - behind(x, y) - float3(0.0, A.y, 2.0 * A.y))));
    return float4(pow(max(c.rgb, float3(0.0)), gm), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt * 0.9f, g.p("apart") / 3f)
        },
        EffectType.EXPOSURE_STEPS to rc("""
    float at = turnOf(A.x + partOf(x, y), A.y);
    float gain = 1.0;
    for (int i = 0; i < 14; i++) { if (float(i) == at) gain = gains[i]; }
    return float4(c.rgb * gain, c.a);""", PARTS_AGSL + "uniform float gains[14];\n") { g ->
            val gains = g.exposureGains()
            setFloatUniform("gains", FloatArray(14) { if (it < gains.size) gains[it] else 1f })
            setParts(g)
            f4("A", (g.step(gains.size * g.i("times").coerceAtLeast(1)) % gains.size).toFloat(), gains.size.toFloat())
        },
        EffectType.BLACK_POINT_SLIDE to rc("""
    float bp = A.x * (0.5 + 0.5 * wosc(x, y));
    float3 v = clamp((c.rgb - bp) / (1.0 - bp), 0.0, 1.0);
    return float4(v + ink.rgb * (1.0 - v), c.a);""", ACROSS_AGSL + "uniform float4 ink;\n") { g ->
            setAcross(g)
            color4("ink", g.col("ink"))
            f4("A", g.amt * 0.5f)
        },
        EffectType.WHITE_POINT_SLIDE to rc("""
    float q = 0.5 + 0.5 * wosc(x, y);
    return float4(clamp(c.rgb / (1.0 - A.x * q), 0.0, 1.0) * (1.0 + (hot.rgb - 1.0) * q), c.a);""", ACROSS_AGSL + "uniform float4 hot;\n") { g ->
            setAcross(g)
            color4("hot", g.col("hot"))
            f4("A", g.amt * 0.6f)
        },
        EffectType.ISOLATE_BLUE to isolate(0.6f),
        EffectType.ISOLATE_YELLOW to isolate(0.15f),
        EffectType.SPOT_COLOR_CYCLE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float keep = (1.0 - sm(A.y, A.y + 0.06, hueDist(hs.x * A.w, A.x * A.w) / A.w)) * sm(0.15, 0.35, hs.y);
    return float4(grayed(c.rgb, A.z * (B.x > 0.5 ? keep : 1.0 - keep)), c.a);""", GRAY_AGSL) { g ->
            f4("A", g.fr(g.p("hue") / 360f + g.sp * g.t), g.p("tolerance"), g.amt, g.i("hues").coerceAtLeast(1).toFloat())
            f4("B", b(g.i("invert") != 0))
            setGray(g)
        },
        EffectType.DARK_ONLY_TINT to rc("""
    return mixRgb(c, mix(tint.rgb, tint2.rgb, clamp(slopeAt(x, y) + 0.5 * slp.w, 0.0, 1.0)), (1.0 - sm(0.0, A.x, lum(c.rgb))) * A.y);""", SLOPE_AGSL + "uniform float4 tint;\nuniform float4 tint2;\n") { g ->
            color4("tint", g.col("tint")); color4("tint2", g.col("tint2"))
            setSlope(g)
            f4("A", (0.5f + g.p("soft") * 0.4f) * g.p("reach"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()))
        },
        EffectType.LIGHT_ONLY_TINT to rc("""
    return mixRgb(c, mix(tint.rgb, tint2.rgb, clamp(slopeAt(x, y) + 0.5 * slp.w, 0.0, 1.0)), sm(1.0 - A.x, 1.0, lum(c.rgb)) * A.y);""", SLOPE_AGSL + "uniform float4 tint;\nuniform float4 tint2;\n") { g ->
            color4("tint", g.col("tint")); color4("tint2", g.col("tint2"))
            setSlope(g)
            f4("A", (0.5f + g.p("soft") * 0.4f) * g.p("reach"), g.amt * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse()))
        },
        EffectType.MOOD_SWING to rc("""
    float m = 0.5 + 0.5 * wosc(x, y);
    if (A.y > 0.0) m = sm(A.y, 1.0 - A.y, m);
    return mixRgb(c, c.rgb * mix(B.rgb, C.rgb, m) * 1.7, A.x);""", ACROSS_AGSL) { g ->
            setAcross(g)
            color4("B", g.col("cold")); color4("C", g.col("warm"))
            f4("A", g.amt * 0.7f, g.p("hold") * 0.5f)
        },
        EffectType.FEVER_DREAM to rc("""
    float s = A.y;
    if (A.z > 0.0) s += A.z * gnoise(x / A.w, y / A.w, 3.0);
    float k = max(abs(sp), 1.0) * t;
    float m = 0.5 + 0.5 * (sin(T * (k + s)) * 0.6 + sin(T * (2.0 * k + s * 2.3)) * 0.3 + sin(T * (3.0 * k + s * 4.1)) * 0.1);
    return mixRgb(c, c.rgb * mix(B.rgb, C.rgb, m) * 1.6, A.x);""") { g ->
            color4("B", g.col("a")); color4("C", g.col("b"))
            f4("A", g.amt * 0.7f, g.hash(1, 2) * 3f, g.p("patches"), max(4f, (0.05f + g.p("size") * 0.5f) * g.u))
        },
        EffectType.NAUSEA_TINT to rc("""
    float k = A.x * wpulse(x, y);
    float4 d = float4(sat(c.rgb, 1.0 - A.y * k), c.a);
    return mixRgb(d, tint.rgb * (0.5 + 0.5 * lum(c.rgb)), k * 0.4);""", ACROSS_AGSL + "uniform float4 tint;\n") { g ->
            color4("tint", g.col("tint"))
            setAcross(g)
            f4("A", g.amt, g.p("pale"))
        },
        EffectType.COLD_OPEN to rc("""
    float3 v = A.w == 1.0 ? c.rgb : sat(c.rgb, A.w);
    float w = 1.0 - sm(0.2 - A.y, 0.8 - A.y, lum(v));
    return float4(v + (shc.rgb - 0.5) * w * A.x * 0.6 + (hic.rgb - 0.5) * (1.0 - w) * A.x * 0.35 * A.z, c.a);""",
            "uniform float4 shc;\nuniform float4 hic;\n") { g ->
            color4("shc", g.col("shadow")); color4("hic", g.col("high"))
            f4("A", g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse()), g.p("balance"), g.p("lights"), g.p("sat"))
        },
        EffectType.WARM_MEMORY to rc("""
    float3 v = A.z > 0.0 ? sat(c.rgb, 1.0 - A.z) : c.rgb;
    float d = 1.0 - A.w * sm(0.35, 1.1, length(float2(x - ctr.x, y - ctr.y)) / rad);
    return float4((A.x + v * (1.0 - A.x)) * mix(float3(1.0), 0.6 + 0.6 * amc.rgb, A.y) * d, c.a);""", "uniform float4 amc;\n") { g ->
            color4("amc", g.col("amber"))
            f4("A", 0.02f + 0.1f * g.p("lift"), g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse()), g.p("pale"), g.p("edges") * 0.8f)
        },
        EffectType.NEON_NOIR to rc("""
    float l = lum(c.rgb);
    float dk = mix(1.0, sm(0.05, 0.6, l), A.x);
    float hl = sm(A.z, 1.0, l) * A.y;
    float q = c.r >= c.b ? 0.0 : 1.0;
    if (A.w > 2.5) q = sm(0.3, 0.7, length(float2(x - ctr.x, y - ctr.y)) / rad);
    else if (A.w > 1.5) q = sm(0.35, 0.65, (y - bnd.y) / max(1.0, bnd.w - bnd.y));
    else if (A.w > 0.5) q = sm(0.35, 0.65, (x - bnd.x) / max(1.0, bnd.z - bnd.x));
    float3 tn = mix(nwa.rgb, nwb.rgb, q);
    return float4(c.rgb * dk + tn * hl * 0.6, c.a);""", "uniform float4 nwa;\nuniform float4 nwb;\n") { g ->
            color4("nwa", g.col("a")); color4("nwb", g.col("b"))
            f4("A", g.p("crush"), g.amt * (if (g.sp == 0) 1f else 0.7f + 0.3f * g.pulse(g.n)), g.p("cut"), g.i("by").toFloat())
        },
        EffectType.DUSK_DIM to rc("""
    float k = A.x * min(1.0, wpulse(x, y) / (1.0 - A.z));
    return float4(c.rgb * (1.0 - A.y * k) + vic.rgb * 0.25 * k, c.a);""", ACROSS_AGSL + "uniform float4 vic;\n") { g ->
            color4("vic", g.col("violet"))
            setAcross(g)
            f4("A", g.amt, g.p("dark"), g.p("hold"))
        },
        EffectType.DAWN_BRIGHTEN to rc("""
    float3 dark = c.rgb * B.rgb;
    float3 lite = c.rgb * C.rgb;
    return mixRgb(c, mix(dark, lite, sm(0.0, 1.0, wpulse(x, y))), A.x);""", ACROSS_AGSL) { g ->
            setAcross(g)
            val f = g.dawnFactors()
            f4("B", f[0], f[1], f[2]); f4("C", f[3], f[4], f[5])
            f4("A", g.amt)
        },
        EffectType.ECLIPSE_TINT to rc("""
    float2 q = float2(x - ctr.x, y - ctr.y) * A.y;
    float rim; float dim;
    if (B.x > 0.5) {
        float r = shapeLen(q.x - B.y, q.y, A.w) - A.z;
        dim = 0.85 * B.z * (1.0 - sm(0.75, 0.85, r));
        rim = sm(0.7, 0.9, r) * (1.0 - sm(0.9, 1.4, r)) * B.z;
    } else {
        rim = sm(0.4 + A.z, 1.1 + A.z, shapeLen(q.x, q.y, A.w)) * A.x;
        dim = 0.7 * A.x;
    }
    return float4(c.rgb * (1.0 - dim) + cpc.rgb * rim * 0.6, c.a);""", "uniform float4 cpc;\n") { g ->
            color4("cpc", g.col("copper"))
            f4("A", g.amt * g.pulse(g.sp), 1f / g.rad, g.p("rim"), g.i("shape").toFloat())
            f4("B", b(g.i("kind") == 1), -3.6f + 7.2f * g.fr(g.sp * g.t), g.amt)
        },
        EffectType.FLASHBULB_FADE to rc("""
    return float4(mix(c.rgb, hot.rgb, A.x) + tnc.rgb * A.y, c.a);""", "uniform float4 tnc;\nuniform float4 hot;\n") { g ->
            val q = g.fr(g.sp * g.t)
            color4("tnc", g.col("tint")); color4("hot", g.col("flash"))
            f4("A", exp(-q * 8f * g.p("decay")) * g.amt, (1f - q) * (1f - q) * g.p("after") * g.amt)
        },
        EffectType.LUMA_ONLY_PULSE to rc("""
    float dl = A.x * wosc(x, y);
    return float4(A.y > 0.5 ? c.rgb * (1.0 + 1.5 * dl) : c.rgb + dl, c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt * 0.4f, b(g.i("scale") != 0))
        },
        EffectType.ALT_FRAME_INVERT to rc("""
    if (turnOf(A.x + partOf(x, y), 2.0) < 0.5) return c;
    if (A.z > 1.5) { float3 hs = rgb2hsv(c.rgb); return mixRgb(c, hsv2rgb(hs.x + 0.5, hs.y, hs.z), A.y); }
    if (A.z > 0.5) return mixRgb(c, c.rgb + 1.0 - 2.0 * lum(c.rgb), A.y);
    return mixRgb(c, 1.0 - c.rgb, A.y);""", PARTS_AGSL) { g ->
            setParts(g)
            f4("A", b(g.invertOn()), g.amt, g.i("kind").toFloat())
        },
        EffectType.PALETTE_FADE_LOCK to rc("""
    if (A.z > 0.5) { float l = lum(c.rgb); return mixRgb(c, c.rgb * (floor(l * A.x + 0.5) / A.x / max(l, 0.01)), A.y); }
    return mixRgb(c, floor(c.rgb * A.x + 0.5) / A.x, A.y);""") { g ->
            val ease = g.lockEase()
            val lv = 16f - (16f - g.i("levels")) * ease
            f4("A", max(1f, lv - 1f), g.amt, b(g.i("by") == 1))
        },
        EffectType.GEL_FILTERS to rc("""
    float nx = x / A.x; float ny = y / A.x;
    float v = 0.0;
    if (A.w > 1.5) v = 0.5 + 0.35 * sin(T * (length(float2(x - ctr.x, y - ctr.y)) / A.x * 0.5 - sp * t));
    else if (A.w > 0.5) v = 0.5 + 0.35 * sin(T * ((x * B.x + y * B.y) / A.x * 0.5 - sp * t));
    else if (A.z < 0.5) v = gnoise(nx, ny, 4.0);
    else { float an = T * sp * t; v = gnoise(nx + 1.5 * cos(an), ny + 1.5 * sin(an), 4.0); }
    float q = clamp((v - 0.25) * 2.0, 0.0, 1.0);
    q = mix(q, min(floor(q * 3.0), 2.0) * 0.5, B.z);
    float3 gc = grad3(q, gel1, gel2, gel3).rgb;
    return mixRgb(c, c.rgb * gc * 1.8, A.y);""", "uniform float4 gel1;\nuniform float4 gel2;\nuniform float4 gel3;\n") { g ->
            color4("gel1", g.col("a")); color4("gel2", g.col("b")); color4("gel3", g.col("c"))
            f4("A", max(8f, g.p("size") * g.u * 0.8f), g.amt * 0.8f, b(g.sp != 0), g.i("layout").toFloat())
            val an = Math.toRadians(g.p("angle").toDouble())
            f4("B", kotlin.math.cos(an).toFloat(), kotlin.math.sin(an).toFloat(), g.p("edge"))
        },
        EffectType.COLOR_QUAKE to rc("""
    if (A.x < 0.5) return c;
    float bx = abs(B.x - 1.0) < 0.5 ? 0.0 : floor(x / A.y); float by = B.x > 1.5 ? 0.0 : floor(y / A.y);
    return float4(hueRot(c.rgb, (ghash(bx, by, A.z) - 0.5) * A.w) * (1.0 + (ghash(bx, by, A.z + 500.0) - 0.5) * B.y), c.a);""") { g ->
            f4("A", b(g.fr(g.sp * g.t) < g.p("share")), max(2f, (0.01f + g.p("size") * 0.06f) * g.u), g.step(g.n * 12).toFloat(), g.amt * 120f)
            f4("B", g.i("shape").toFloat(), g.p("flash") * 1.2f)
        },
        EffectType.COLOR_TEMP_DIAL to rc("""
    float k = wosc(x, y) * A.x + A.y;
    return float4(c.r * (1.0 + k), c.g * (1.0 + k * 0.1 + A.z), c.b * (1.0 - k), c.a);""", ACROSS_AGSL) { g ->
            setAcross(g)
            f4("A", g.amt * 0.35f, g.p("bias") * 0.35f, g.p("tint") * 0.3f)
        },
        EffectType.RAINBOW_POSTERIZE to rc("""
    float lv = A.x;
    float idx = clamp(floor((lum(c.rgb) + slopeAt(x, y)) * lv), 0.0, lv - 1.0);
    return mixRgb(c, hsv2rgb(hueAt(idx / lv + A.y), A.w, 0.4 + 0.6 * (idx + 0.5) / lv), A.z);""", HUE_RANGE_AGSL + SLOPE_AGSL) { g ->
            f4("A", g.i("levels").coerceAtLeast(2).toFloat(), g.sp * g.t, g.amt, g.p("sat"))
            setHueRange(g); setSlope(g)
        },
        EffectType.FILM_STOCK_SWAP to rc("""
    float3 d = sat(c.rgb, A.w);
    float nz = (ghash(floor(x / B.z), floor(y / B.z), B.w) - 0.5) * B.y;
    return mixRgb(c, d * A.rgb + nz, B.x);""") { g ->
            val s = g.filmStock()
            f4("A", s[0], s[1], s[2], s[3])
            f4("B", g.amt, g.p("grain") * 0.35f, max(1f, g.u / 300f), (g.step(g.n * 12) % 12).toFloat())
        },
    )
}
