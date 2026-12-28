package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ports for [GpuRecolors] (see there for what a body is): the recolors of GenFx5, GenFxLight and
 * GenFxStyle and the wipe masks of GenFx5 and GenFxTransition.
 */
object GpuRecolorsMore {
    /** Helpers the bodies share ([Gx.sm], [Gx.mixRgb], [Gx.grad3]); they come before GpuGen.LIB, so they use none of it. */
    const val HELP = """
float sm(float a, float b, float v) { float k = clamp((v - a) / (b - a), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
float4 mixRgb(float4 c, float3 to, float f) { if (f <= 0.0) return c; return float4(mix(c.rgb, clamp(to, 0.0, 1.0), min(f, 1.0)), c.a); }
float4 grad3(float v, float4 a, float4 b, float4 c) { return v < 0.5 ? mix(a, b, clamp(v * 2.0, 0.0, 1.0)) : mix(b, c, clamp(v * 2.0 - 1.0, 0.0, 1.0)); }
""" + SHAPE_LEN_AGSL

    /** [Px.fbm] (3 octaves) at (x, y) with seed offset s, as an AGSL expression. */
    private fun pfbm(x: String, y: String, s: Int) =
        "(gnoise($x, $y, ${s}.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, ${s + 7}.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, ${s + 13}.0) * 0.14)"

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) = Port(body, HELP + uniforms, set)

    private fun argb(c: Long): String {
        val v = c.toInt()
        fun ch(k: Int) = "%.5f".format(java.util.Locale.ROOT, ((v shr k) and 0xFF) / 255f)
        return "float4(${ch(16)}, ${ch(8)}, ${ch(0)}, ${ch(24)})"
    }

    val RECOLORS: Map<EffectType, Port> = mapOf(
        // ---- GenFx5 ----
        EffectType.INFRARED to rc("""
    float3 q = c.rgb;
    float3 o = float3(q.g * 1.05 + q.r * 0.25, q.r * 0.55 + q.g * 0.2, q.b * 0.45 + q.r * 0.3);
    if (A.y > 2.5) o = float3(q.g * 0.75 + q.r * 0.55 - q.b * 0.25);
    else if (A.y > 1.5) o = float3(q.g + q.r * 0.3, q.g * 0.75 + q.r * 0.15, q.b * 0.3);
    else if (A.y > 0.5) o = float3(q.g * 1.1 + q.r * 0.3, q.b * 0.5 + q.r * 0.12, q.b * 0.7);
    return mixRgb(c, o * A.z, A.x);""") { g ->
            f4("A", g.amt * (if (g.sp == 0) 1f else 0.6f + 0.4f * g.pulse()), g.i("film").toFloat(), g.p("exposure"))
        },
        EffectType.GRADIENT_SWEEP to rc("""
    float q = (x * A.x + y * A.y) / A.z;
    if (B.x > 1.5) q = turnsOf(y - ctr.y, x - ctr.x) * B.z + B.w;
    else if (B.x > 0.5) q = length(float2(x, y) - ctr) / A.z;
    q = fract(q - A.w);
    float gk = q < 0.5 ? q * 2.0 : 2.0 - q * 2.0;
    if (B.y < 1.0) gk = clamp((gk - 0.5) / max(0.02, B.y) + 0.5, 0.0, 1.0);
    float4 gc = mix(c1, c2, gk);
    float l = 0.35 + 0.9 * lum(c.rgb);
    return mixRgb(c, gc.rgb * l, amt);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), (g.p("length") * g.rad * 2f).coerceAtLeast(1f), g.sp * g.t)
            val turns = max(1, Math.round(2f / g.p("length")))
            f4("B", g.i("shape").toFloat(), g.p("blend"), turns.toFloat(), g.p("angle") / 360f * turns)
            color4("c1", g.col("from")); color4("c2", g.col("to"))
        },
        EffectType.BLACKLIGHT to rc("""
    float l = clamp(lum(c.rgb) * A.x * 1.15, 0.0, 1.0);
    return mixRgb(c, grad3(l, dkc, glc, float4(1.0)).rgb, amt);""", "uniform float4 glc;\nuniform float4 dkc;\n") { g ->
            f4("A", if (g.sp == 0) 1f else 0.75f + 0.25f * g.pulse())
            color4("glc", g.col("glow")); color4("dkc", g.col("dark"))
        },
        EffectType.PHOTO_DEVELOP to rc("""
    float3 pale = plc.rgb;
    float4 washed = mixRgb(float4(sat(c.rgb, 0.25), c.a), pale, 0.55);
    float4 v = mixRgb(mixRgb(c, washed.rgb, 1.0), c.rgb, A.x);
    return mixRgb(v, pale, A.y);""", "uniform float4 plc;\n") { g ->
            val d = g.rev.first
            color4("plc", g.col("pale"))
            f4("A", g.sm(0.35f, 1f, d), 1f - g.sm(0f, 0.45f, d))
        },
        EffectType.CROSS_PROCESS to rc("""
    float3 q = c.rgb;
    float3 o = float3(sm(0.08, 0.92, q.r), mix(q.g, sm(0.04, 0.96, q.g), 0.6) * 1.04, 0.22 + q.b * 0.5);
    if (A.x > 2.5) o = float3(sm(0.1, 1.1, q.r) * 0.85, sm(0.05, 1.0, q.g) * 0.95, 0.3 + q.b * 0.7);
    else if (A.x > 1.5) o = float3(0.06 + sm(0.02, 0.88, q.r), sm(0.12, 1.1, q.g) * 0.9, 0.24 + q.b * 0.7);
    else if (A.x > 0.5) o = float3(sm(0.1, 1.05, q.r), 0.08 + sm(0.0, 0.9, q.g) * 0.95, 0.12 + q.b * 0.55);
    return mixRgb(c, o + A.y, amt);""") { g -> f4("A", g.i("look").toFloat(), g.p("bright")) },
        EffectType.BLEACH_BYPASS to rc("""
    float3 d = sat(c.rgb, A.y);
    return mixRgb(c, (d - 0.5) * A.x + 0.5 + A.z, amt);""") { g -> f4("A", g.p("contrast"), g.p("color"), g.p("bright")) },
        EffectType.PAPER_CUTOUT to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float v = (floor(hs.z * A.x) + 0.5) / A.x;
    float3 o = hsv2rgb(hs.x, min(1.0, hs.y * A.w), v);
    float gr = (ghash(floor(x / B.x), floor(y / B.x), A.z) - 0.5) * A.y;
    return float4(o + gr, c.a);""") { g ->
            f4("A", g.i("levels").toFloat(), g.p("grain") * 0.07f, (if (g.sp == 0) 0 else g.step(g.n * 2)).toFloat(), g.p("sat"))
            f4("B", g.i("grainSize").toFloat())
        },
        EffectType.BIT_CRUSH to rc("""
    float o = A.z > 0.0 ? mod(x + y, 2.0) * A.z / A.x - A.z * 0.5 / A.x : 0.0;
    float3 q = floor((c.rgb + o) * A.x + 0.5) / A.x;
    if (A.y > 3.5) q.rg = c.rg;
    else if (A.y > 2.5) q.rb = c.rb;
    else if (A.y > 1.5) q.gb = c.gb;
    else if (A.y > 0.5) { float l = lum(c.rgb); q = c.rgb * (l > 0.001 ? floor((l + o) * A.x + 0.5) / A.x / l : 0.0); }
    return mixRgb(c, q, amt);""") { g ->
            val lo = g.i("bits"); val bits = if (g.sp == 0) lo else lo + (g.hash(g.step(g.n), 7) * (7 - lo)).toInt()
            f4("A", ((1 shl bits.coerceIn(1, 7)) - 1).toFloat(), g.i("channels").toFloat(), g.p("dither") * 0.5f)
        },

        // ---- GenFxLight ----
        EffectType.CANDLELIGHT to rc("""
    float f = exp(-length((float2(x, y) - B.xy) * float2(1.0, B.z)) / A.x);
    float k = mix(1.0, A.z + 0.75 * f * A.y, amt);
    return float4(c.r * k + wc.r * f * 0.25 * amt, c.g * k + wc.g * f * 0.2 * amt, c.b * k * (1.0 - 0.2 * amt) + wc.b * f * 0.1 * amt, c.a);""",
            "uniform float4 wc;\n") { g ->
            val fl = 0.85f + 0.15f * g.tnoise(g.n, 0.3f)
            f4("A", max(1e-4f, g.p("radius") * g.rad * fl), fl, 1f - g.p("shade"))
            val at = g.candleAt()
            f4("B", at.first, at.second, 2f.pow(-g.p("stretch")))
            color4("wc", g.col("color"))
        },
        EffectType.FIRELIGHT to rc("""
    float q = B.x > 1.5 ? clamp((x - C.x) / C.z, 0.0, 1.0) : clamp((y - C.y) / C.w, 0.0, 1.0);
    if ((B.x > 0.5 && B.x < 1.5) || (B.x > 1.5 && B.x < 2.5)) q = 1.0 - q;
    float k = pow(q, B.y) * (A.z + 0.08 * sin(T * ((B.x > 1.5 ? y : x) / u * 3.0 + A.w)));
    float dim = mix(1.0, 0.55 + 0.35 * k, amt);
    return float4(c.r * dim + fc.r * k * 0.4 * amt, c.g * dim + fc.g * k * 0.3 * amt, c.b * dim * 0.9 + fc.b * k * 0.1 * amt, c.a);""",
            "uniform float4 fc;\n") { g ->
            f4("A", 0f, 0f, 0.75f + 0.25f * g.tnoise(g.n, 0.1f), 2 * g.sp * g.t)
            f4("B", g.i("from").toFloat(), 1.5f / g.p("reach"))
            f4("C", g.bounds.left, g.bounds.top, g.bounds.width().coerceAtLeast(1f), g.bounds.height().coerceAtLeast(1f))
            color4("fc", g.col("color"))
        },
        EffectType.DAPPLED_LIGHT to rc("""
    float v = sm(C.x, C.y, gnoise((x - B.x) / A.x + A.y, (y - B.y) / A.x + A.z, 0.0));
    float k = mix(1.0, C.z + 0.7 * v, amt);
    return float4(c.rgb * k + wc.rgb * v * float3(0.12, 0.1, 0.0) * amt, c.a);""", "uniform float4 wc;\n") { g ->
            val a = TAU * g.sp * g.t
            f4("A", (0.05f + g.p("size") * 0.3f) * g.u, 1.2f * cos(a), 1.2f * sin(a))
            f4("B", g.frame.left, g.frame.top)
            val edge = g.dappleEdges()
            f4("C", edge.first, edge.second, 1f - g.p("shade"))
            color4("wc", g.col("color"))
        },
        EffectType.CAMERA_FLASH to rc("""
    return float4(c.rgb + A.x * B.rgb * float3(1.0, 1.0, 1.05), c.a);""") { g ->
            f4("A", g.flashNow())
            color4("B", g.col("color"))
        },
        EffectType.UNDERLIGHT to rc("""
    float k = B.x > 1.5 ? clamp((x - C.x) / C.z, 0.0, 1.0) : clamp((y - C.y) / C.w, 0.0, 1.0);
    if ((B.x > 0.5 && B.x < 1.5) || (B.x > 1.5 && B.x < 2.5)) k = 1.0 - k;
    float b0 = (B.y + 0.95 * pow(k, 1.5)) * A.z;
    return mixRgb(c, c.rgb * b0 * (0.6 + 0.4 * tc.rgb), amt);""", "uniform float4 tc;\n") { g ->
            f4("A", 0f, 0f, if (g.sp == 0) 1f else 0.85f + 0.15f * g.tnoise(g.n, 0.6f))
            f4("B", g.i("from").toFloat(), g.p("lift"))
            f4("C", g.bounds.left, g.bounds.top, g.bounds.width().coerceAtLeast(1f), g.bounds.height().coerceAtLeast(1f))
            color4("tc", g.col("color"))
        },

        // ---- GenFxStyle ----
        EffectType.COLORED_PENCIL to rc("""
    float2 q = float2(x * A.y + y * A.z, y * A.y - x * A.z); x = q.x; y = q.y;
    float dark = 1.0 - lum(c.rgb);
    float h1 = fract((x + y) / A.x + 0.6 * gnoise(x / (A.x * 8.0), y / (A.x * 8.0), 0.0));
    float h2 = fract((x - y) / A.x + 0.6 * gnoise(x / (A.x * 8.0), y / (A.x * 8.0), 3.0));
    float cov = max(sm(0.6 - dark * amt, 0.62 - dark * amt + 0.15, 1.0 - abs(h1 - 0.5) * 2.0),
        dark > 0.55 ? sm(0.7, 0.85, 1.0 - abs(h2 - 0.5) * 2.0) : 0.0);
    float3 ink = sat(c.rgb * 0.85, 1.25);
    float4 o = mix(pc, float4(ink, 1.0), 0.12 + 0.88 * cov);
    return float4(o.rgb, c.a);""", "uniform float4 pc;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", (0.004f + g.p("spacing") * 0.02f) * g.u, cos(a).toFloat(), sin(a).toFloat())
            color4("pc", g.col("paper"))
        },
        EffectType.WOODCUT to rc("""
    float2 q = float2(x * A.z + y * A.w, y * A.z - x * A.w); x = q.x; y = q.y;
    float wv = 0.5 + 0.5 * sin(T * (y / A.x + B.x * gnoise(x * 3.0 / u, y * 3.0 / u, 0.0)));
    return float4(lum(c.rgb) < (0.2 + 0.55 * wv) * A.y ? ic.rgb : pc.rgb, c.a);""", "uniform float4 ic;\nuniform float4 pc;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", (0.006f + g.p("spacing") * 0.03f) * g.u, g.p("threshold") * 2f, cos(a).toFloat(), sin(a).toFloat())
            f4("B", 0.35f * g.p("wave"))
            color4("ic", g.col("ink")); color4("pc", g.col("paper"))
        },
        EffectType.ENGRAVING to rc("""
    float2 q = float2(x * A.z + y * A.w, y * A.z - x * A.w); x = q.x; y = q.y;
    float l = clamp((lum(c.rgb) - 0.5) * A.y + 0.5, 0.0, 1.0);
    float ph = y / A.x + l * 1.5 + 0.15 * sin(x / A.x * 0.3) - B.x;
    return float4(abs(fract(ph) - 0.5) < (1.0 - l) * 0.48 + 0.02 ? ic.rgb : pc.rgb, c.a);""", "uniform float4 ic;\nuniform float4 pc;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", (0.004f + g.p("spacing") * 0.02f) * g.u, 1f + g.amt * 1.5f, cos(a).toFloat(), sin(a).toFloat())
            f4("B", g.sp * g.t)
            color4("ic", g.col("ink")); color4("pc", g.col("paper"))
        },
        EffectType.JIGSAW to rc("""
    float gx = (x + 0.5 - bnd.x) / A.x; float gy = (y + 0.5 - bnd.y) / A.y;
    float dmin = 1e9;
    for (int i = 0; i < 2; i++) {
        float gg = i == 0 ? gx : gy; float oo = i == 0 ? gy : gx; float cs = i == 0 ? A.x : A.y;
        float e = floor(gg + 0.5); float d = gg - e;
        float io = floor(oo); float lo = oo - io;
        float sg = ghash(e, io, 11.0 + float(i)) < 0.5 ? -1.0 : 1.0;
        float dc = length(float2(d - sg * 0.1 * A.w, lo - 0.5)) - 0.13 * A.w;
        float ln = abs(lo - 0.5) < 0.083 * A.w ? 9.0 : abs(d);
        float knob = (sg * d < 0.0 || A.w <= 0.0) ? 9.0 : abs(dc);
        dmin = min(dmin, min(ln, knob) * cs);
    }
    float k = sm(A.z * 1.6, A.z * 0.6, dmin) * amt;
    float hl = sm(A.z * 3.0, A.z * 1.6, dmin) * (1.0 - sm(A.z * 1.6, A.z * 1.2, dmin)) * 0.25;
    return float4(c.rgb * (1.0 - k) + hl, c.a);""") { g ->
            val np = g.i("pieces").coerceAtLeast(2)
            f4("A", g.bounds.width() / np, g.bounds.height() / np, (0.5f + g.p("width") * 3f) * (g.u / 400f).coerceAtLeast(0.5f), g.p("knob"))
        },
        EffectType.FABRIC to rc("""
    float2 q = float2(x * A.z + y * A.w, y * A.z - x * A.w); x = q.x; y = q.y;
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    bool over = A.y > 1.5 ? mod(floor(ix / 2.0) + floor(iy / 2.0), 2.0) < 0.5 : (A.y > 0.5 ? mod(ix + iy, 4.0) < 1.5 : mod(ix + iy, 2.0) < 0.5);
    float k0 = over ? 0.72 + 0.38 * sin(PI * fract(y / A.x)) : 0.72 + 0.38 * sin(PI * fract(x / A.x));
    float k = mix(1.0, k0 * (0.95 + 0.1 * ghash(x, y, 0.0)), amt);
    return float4(c.rgb * k, c.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", max(2f, (0.003f + g.p("size") * 0.012f) * g.u), g.i("weave").toFloat(), cos(a).toFloat(), sin(a).toFloat())
        },
        EffectType.CRUMPLED to rc("""
    float3 o = vor(x, y, A.x, 0.0);
    float hid = floor(o.z * 9973.0);
    float nx = ghash(hid, 1.0, 0.0) - 0.5; float ny = ghash(hid, 2.0, 0.0) - 0.5;
    float k = mix(1.0, (0.85 + 0.5 * (nx * A.y + ny * A.z)) * (0.8 + 0.2 * sm(0.0, 0.08, o.y)), amt);
    return float4(c.rgb * k, c.a);""") { g ->
            val a = Math.toRadians((g.p("light") + 360f * g.sp * g.t).toDouble())
            f4("A", (0.04f + g.p("size") * 0.2f) * g.u, cos(a).toFloat(), sin(a).toFloat())
        },
        EffectType.RUST to rc("""
    float pt = sm(1.0 - amt - 0.05, 1.0 - amt + 0.1, ${pfbm("x / A.x", "y / A.x", 0)});
    if (pt <= 0.0) return c;
    float tone = ${pfbm("x / (A.x * 0.1)", "y / (A.x * 0.1)", 4)};
    float3 rs = grad3(tone, t0, t1, t2).rgb;
    float pit = ghash(floor(x / 2.0), floor(y / 2.0), 5.0) > 0.97 ? 0.5 : 1.0;
    float l = 0.7 + 0.4 * lum(c.rgb);
    return mixRgb(c, float3(rs.r * pit * l, rs.g * pit * l, rs.b * pit), pt);""", "uniform float4 t0;\nuniform float4 t1;\nuniform float4 t2;\n") { g ->
            f4("A", (0.05f + g.p("size") * 0.3f) * g.u)
            val tones = GROWTHS[g.i("kind").coerceIn(0, GROWTHS.size - 1)]
            color4("t0", tones[0]); color4("t1", tones[1]); color4("t2", tones[2])
        },
        EffectType.LAVA_ROCK to rc("""
    float3 o = vor(x, y, A.x, 0.0);
    float th = A.w > 0.5 ? 1.0 : 0.6 + 0.4 * sin(T * (A.z + o.z));
    float crack = sm(A.y, A.y * 0.3, o.y) * th;
    float crust = (0.12 + 0.25 * lum(c.rgb) + 0.08 * ghash(floor(x / 2.0), floor(y / 2.0), 0.0)) * B.x;
    float4 hot = mix(gc, hc, clamp(crack * crack, 0.0, 1.0));
    return float4(mix(crust * (cc.a > 0.0 ? cc.rgb * 2.2 : float3(1.05, 0.95, 0.9)), hot.rgb, crack), c.a);""", "uniform float4 gc;\nuniform float4 hc;\nuniform float4 cc;\n") { g ->
            f4("A", (0.03f + g.p("size") * 0.15f) * g.u, 0.02f + g.p("width") * 0.08f, g.sp * g.t, b(g.sp == 0))
            f4("B", g.p("bright"))
            color4("gc", g.col("glow")); color4("hc", g.col("hot")); color4("cc", g.col("crust"))
        },
        EffectType.CRYSTAL to rc("""
    float3 o = vor(x, y, A.x, 0.0);
    float k = 0.8 + 0.45 * o.z;
    float3 tinted = hueRot(clamp(c.rgb * k, 0.0, 1.0), (o.z - 0.5) * B.x);
    float s0 = A.y > 0.5 ? 0.4 : 0.5 + 0.5 * sin(T * (A.z + o.z * 3.0));
    float e = sm(0.06, 0.0, o.y) * (0.3 + 0.7 * s0) * B.y;
    float4 q = mixRgb(c, tinted, amt);
    return float4(q.rgb + e, c.a);""") { g ->
            f4("A", (0.03f + g.p("size") * 0.15f) * g.u, b(g.sp == 0), g.sp * g.t)
            f4("B", g.p("spread"), g.p("edge"))
        },
    )

    /**
     * A wipe (GenFxTransition's wipe / GenFx5's wipe5): the body sees f (the reveal) and s (the
     * soft-edge width) and A.z = 1 while coming in; B and C are for [set].
     */
    private fun wipe(body: String, set: RuntimeShader.(Gx) -> Unit = {}) = Port("""
    float f = A.x; float s = A.y;
    if (f <= 0.001) return 0.0;
    if (f >= 0.999) return 1.0;
$body""", HELP) { g ->
        f4("A", g.rev.first, 0.5f + g.p("soft") * 0.04f * g.u, b(g.rev.second))
        set(this, g)
    }

    val MASKS: Map<EffectType, Port> = mapOf(
        // ---- GenFx5 ----
        EffectType.CLOCK_WIPE to wipe("""
    float a = fract(turnsOf(y - ctr.y, x - ctr.x) + 0.25 - B.x);
    float r = max(1.0, length(float2(x, y) - ctr));
    if (B.y > 0.5 && B.y < 1.5) a = 1.0 - a;
    if (B.z > 1.5) a = fract(a * B.z);
    if (B.y > 1.5) return sm(-s, s, (f - min(a, 1.0 - a) * 2.0) * T * r * 0.5 / B.z);
    return sm(-s, s, (f - a) * T * r / B.z);""") { g -> f4("B", g.p("start") / 360f, g.i("way").toFloat(), g.i("hands").coerceAtLeast(1).toFloat()) },
        EffectType.BLINDS to wipe("""
    float v = B.x > 1.5 ? (x + y) * 0.70710678 : (B.x > 0.5 ? x : y);
    float q = fract((v - B.z) / B.y);
    if (B.w > 0.5) q = abs(q - 0.5) * 2.0;
    return q < f ? 1.0 : 0.0;""") { g ->
            val dir = g.i("dir"); val vert = dir == 1; val diag = dir == 2
            val span = if (diag) (g.bounds.width() + g.bounds.height()) * 0.70710678f else if (vert) g.bounds.width() else g.bounds.height()
            val from = if (diag) (g.bounds.left + g.bounds.top) * 0.70710678f else if (vert) g.bounds.left else g.bounds.top
            f4("B", dir.toFloat(), (span / g.i("slats")).coerceAtLeast(1f), from, g.i("open").toFloat())
        },
        EffectType.CIRCLE_WIPE to wipe("""
    float2 p0 = (float2(x, y) - ctr) * C.zw;
    float2 q = float2(p0.x * C.x + p0.y * C.y, p0.y * C.x - p0.x * C.y);
    float d = length(q);
    if (B.x > 0.5 && B.x < 1.5) d = max(abs(q.x), abs(q.y));
    else if (B.x > 1.5 && B.x < 2.5) d = max(abs(q.x) * 0.8660254 + abs(q.y) * 0.5, abs(q.y));
    else if (B.x > 2.5 && B.x < 3.5) d = max(q.y, 0.8660254 * abs(q.x) - 0.5 * q.y);
    else if (B.x > 3.5) d = d / (0.8 + 0.2 * abs(cos(turnsOf(q.y, q.x) * T * 3.0)));
    return sm(-s, s, f * rad * 1.8 - d);""") { g ->
            f4("B", g.i("shape").toFloat())
            val rot = g.p("turn") * PIF / 180f; val st = g.p("stretch")
            f4("C", cos(rot), sin(rot), 1f / (1f + max(0f, st)), 1f / (1f + max(0f, -st)))
        },

        // ---- GenFxTransition ----
        EffectType.HEART_WIPE to wipe("""
    float r = f * rad * 2.1;
    float2 q0 = float2(x, y) - ctr;
    float dx = q0.x * B.x + q0.y * B.y; float dy = q0.y * B.x - q0.x * B.y;
    float nx = dx / r * 1.2; float ny = -dy / r * 1.2 + 0.15;
    float q = nx * nx + ny * ny - 1.0;
    float v = q * q * q - nx * nx * ny * ny * ny;
    return sm(-s, s, -v * r * 0.5);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("B", cos(a).toFloat(), sin(a).toFloat())
        },
        EffectType.STAR_WIPE to wipe("""
    float r = f * rad * 2.6 * B.w; float tn = (1.0 - f) * B.z;
    float d = length(float2(x, y) - ctr);
    float a = fract((turnsOf(y - ctr.y, x - ctr.x) + tn) * B.x);
    float lim = r * mix(B.y, 1.0, abs(a - 0.5) * 2.0);
    return sm(-s, s, lim - d);""") { g ->
            val inner = g.p("inner")
            f4("B", g.i("points").toFloat(), inner, g.p("spin"), max(1f, 0.45f / inner))
        },
        EffectType.DIAMOND_WIPE to wipe("""
    float r = f * rad * 2.1 * B.y;
    float2 q = float2(x, y) - ctr;
    float dx = q.x * B.z + q.y * B.w; float dy = q.y * B.z - q.x * B.w;
    return sm(-s, s, (r - abs(dx) / B.x - abs(dy)) * 0.7071);""") { g ->
            val wide = g.p("aspect"); val a = Math.toRadians(g.p("angle").toDouble())
            f4("B", wide, max(1f, 1f / wide), cos(a).toFloat(), sin(a).toFloat())
        },
        EffectType.CHECKER_WIPE to wipe("""
    float ix = floor((x - ctr.x) / B.x); float iy = floor((y - ctr.y) / B.x);
    float q = clamp(f * 2.0 - mod(ix + iy, 2.0), 0.0, 1.0);
    float lx = abs(fract((x - ctr.x) / B.x) - 0.5); float ly = abs(fract((y - ctr.y) / B.x) - 0.5);
    bool inside = B.y > 1.5 ? lx + ly < q + 0.001 : (B.y > 0.5 ? length(float2(lx, ly)) < q * 0.7072 + 0.001 : max(lx, ly) < q * 0.5 + 0.001);
    return inside ? 1.0 : 0.0;""") { g ->
            f4("B", (0.04f + g.p("size") * 0.25f) * g.u, g.i("shape").toFloat())
        },
        EffectType.TILE_POP to wipe("""
    if (C.x < 1.0) { float2 v = float2(x, y) - ctr; x = ctr.x + v.x * C.x + v.y * C.y; y = ctr.y + v.y * C.x - v.x * C.y; }
    float ix = floor((x - ctr.x) / B.x); float iy = floor((y - ctr.y) / B.x);
    float mx = ctr.x + (ix + 0.5) * B.x; float my = ctr.y + (iy + 0.5) * B.x;
    float bw = max(bnd.z - bnd.x, 1.0); float bh = max(bnd.w - bnd.y, 1.0);
    float key = 0.0;
    if (B.z < 0.5) key = ghash(ix, iy, 0.0);
    else if (B.z < 1.5) key = clamp(((mx - bnd.x) / bw + (my - bnd.y) / bh) * 0.5, 0.0, 1.0);
    else if (B.z < 2.5) key = clamp(length(float2(mx, my) - ctr) / rad, 0.0, 1.0);
    else key = clamp((my - bnd.y) / bh, 0.0, 1.0);
    float q = clamp((f - key * 0.6) / 0.4, 0.0, 1.0);
    float k = q - 1.0;
    float sc = A.z > 0.5 ? q + (1.0 + k * k * (2.7 * k + 1.7) - q) * C.z : q;
    float lx = abs(fract((x - ctr.x) / B.x) - 0.5); float ly = abs(fract((y - ctr.y) / B.x) - 0.5);
    bool inside = B.y > 1.5 ? lx + ly < sc : (B.y > 0.5 ? length(float2(lx, ly)) < sc * 0.7072 : max(lx, ly) < sc * 0.5);
    return inside ? 1.0 : 0.0;""") { g ->
            val a = Math.toRadians(g.p("turn").toDouble())
            f4("C", kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat(), g.p("bounce"))
            f4("B", (0.04f + g.p("size") * 0.25f) * g.u, g.i("shape").toFloat(), g.i("order").toFloat())
        },
        EffectType.SPIRAL_WIPE to wipe("""
    float tn = turnsOf(y - ctr.y, x - ctr.x);
    float a = (B.w > 0.5 ? 1.0 - tn : tn) * B.z;
    float d = length(float2(x, y) - ctr) / B.y;
    float ky = (floor(d - a) + a) / B.x;
    return sm(-s * 2.0, s * 2.0, (f * 1.05 - ky) * B.x * B.y);""") { g ->
            val k = g.i("turns"); f4("B", k.toFloat(), g.rad * 1.5f / k, g.i("arms").coerceIn(1, 6).toFloat(), g.i("way").toFloat())
        },
        EffectType.BARN_DOORS to wipe("""
    float at = x - ctr.x;
    if (B.x > 0.5 && B.x < 1.5) at = y - ctr.y;
    else if (B.x > 1.5 && B.x < 2.5) at = (x - ctr.x + (y - ctr.y)) * 0.70710678;
    else if (B.x > 2.5) at = (x - ctr.x - (y - ctr.y)) * 0.70710678;
    return sm(-s, s, B.z > 0.5 ? abs(at) - (1.0 - f) * B.y : f * B.y - abs(at));""") { g ->
            val dir = g.i("dir")
            val span = when (dir) { 0 -> g.bounds.width(); 1 -> g.bounds.height(); else -> (g.bounds.width() + g.bounds.height()) * 0.70710678f }
            f4("B", dir.toFloat(), span * 0.5f + 2f, g.i("from").toFloat())
        },
        EffectType.ZIGZAG_WIPE to wipe("""
    float2 d = float2(x, y) - ctr;
    float along = d.x * B.x + d.y * B.y; float across = -d.x * B.y + d.y * B.x;
    float front = -rad - C.y + f * B.w + B.z * (abs(fract(across / (B.z * 2.0)) - 0.5) * 2.0 - 0.5) * C.x;
    return sm(-s, s, front - along);""") { g ->
            zig(g)
        },
        EffectType.WAVE_WIPE to wipe("""
    float2 d = float2(x, y) - ctr;
    float along = d.x * B.x + d.y * B.y; float across = -d.x * B.y + d.y * B.x;
    float front = -rad - C.y + f * B.w + B.z * sin(T * (across / (B.z * 4.0) + f)) * C.x;
    return sm(-s, s, front - along);""") { g ->
            zig(g)
        },
        EffectType.PINWHEEL_WIPE to wipe("""
    float d = length(float2(x, y) - ctr);
    float tn = turnsOf(y - ctr.y, x - ctr.x);
    float a = fract((B.y > 0.5 ? 1.0 - tn : tn) * B.x + d * B.z);
    return sm(-s, s, (f - a) * d * T / B.x);""") { g ->
            f4("B", g.i("blades").toFloat(), g.i("way").toFloat(), g.p("twist") * 3f / g.rad)
        },
        EffectType.INK_REVEAL to wipe("""
    float d = length(float2(x, y) - ctr) / rad;
    float v = d + (${pfbm("x / B.x", "y / B.x", 0)} - 0.5) * B.y;
    return sm(-s, s, (f * 2.0 - 0.3 - v) * rad * 0.5);""") { g -> f4("B", (0.05f + g.p("size") * 0.3f) * g.u, g.p("rough")) },
        EffectType.BRUSH_REVEAL to wipe("""
    float px = x; float py = y;
    if (C.y > 0.5) { px = y; py = x; }
    float r = clamp(floor((py - B.y) / B.z), 0.0, B.x - 1.0);
    float q = clamp(f * B.x - r, 0.0, 1.0);
    float k = clamp((px - B.w) / C.x, 0.0, 1.0);
    if (mod(r, 2.0) > 0.5) k = 1.0 - k;
    float ragged = (gnoise(px / (u * 0.01), r * 7.3, 0.0) - 0.5) * 0.25;
    float vy = abs(fract((py - B.y) / B.z) - 0.5) * 2.0;
    float bristle = (gnoise(py / (u * 0.004), r * 3.1, 0.0) - 0.5) * 0.15;
    return (k + bristle < q * 1.1 - 0.05 && vy < 1.08 + ragged) ? 1.0 : 0.0;""") { g ->
            val rows = g.i("rows"); val down = g.i("dir") == 1; val bd = g.bounds
            f4("B", rows.toFloat(), if (down) bd.left else bd.top, (if (down) bd.width() else bd.height()) / rows, if (down) bd.top else bd.left)
            f4("C", (if (down) bd.height() else bd.width()).coerceAtLeast(1f), b(down))
        },
        EffectType.BUBBLE_REVEAL to wipe("""
    float gx = floor(x / B.x); float gy = floor(y / B.x);
    float best = 0.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float ix = gx + float(i); float iy = gy + float(j);
        float bx = (ix + 0.2 + 0.6 * ghash(ix, iy, 1.0)) * B.x; float by = (iy + 0.2 + 0.6 * ghash(ix, iy, 2.0)) * B.x;
        float r = clamp(f * 1.5 - ghash(ix, iy, 3.0) * 0.5, 0.0, 1.0) * B.x * 1.1;
        best = max(best, sm(-s, s, r - shapeLen(x - bx, y - by, B.y)));
    }
    return best;""") { g -> f4("B", (0.04f + g.p("size") * 0.2f) * g.u, g.i("shape").toFloat()) },
        EffectType.CAMERA_SHUTTER to wipe("""
    float r = f * rad * 1.5; float seg = 1.0 / B.x; float tn = (1.0 - f) * B.y * seg;
    float a = fract(turnsOf(y - ctr.y, x - ctr.x) + tn);
    float lc = (fract(a / seg) - 0.5) * seg * T;
    float d = length(float2(x, y) - ctr) * cos(lc);
    return sm(-s, s, r * cos(PI / B.x) - d);""") { g -> f4("B", g.i("blades").toFloat(), g.p("twist")) },
    )

    /** ZIGZAG_WIPE / WAVE_WIPE: direction (cos, sin), zigzag size, span; C = height factor, its margin. */
    private fun RuntimeShader.zig(g: Gx) {
        val a = Math.toRadians(g.p("angle").toDouble())
        val z = (0.02f + g.p("size") * 0.12f) * g.u
        val tall = g.p("height"); val zz = z * max(1f, tall)
        f4("B", cos(a).toFloat(), sin(a).toFloat(), z, g.rad * 2f + zz * 2f)
        f4("C", tall, zz)
    }
}
