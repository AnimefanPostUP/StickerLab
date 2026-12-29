package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max

/**
 * The fire, glow and smear passes of the eighth set (GenFxFire.kt, GenFxSmear.kt) on the GPU, with
 * the same formulas and per-frame values. Where the CPU walks up each column once ([below]), a
 * shader walks down from its pixel (`hitBelow`, at most 96 steps: long reaches take every n-th row).
 * Grains (Drift away, Sand blow) are gathered: each pixel looks for the grain that lands on it,
 * up to [MAX_DRIFT] rows below.
 */
object GpuFireSmear {
    private const val FLIB = """
uniform float4 S;
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
float swayOf(float yy) { return S.x <= 0.0 ? 0.0 : floor(S.x * sin(yy * S.y + S.z) + 0.5); }
bool solidAt(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= wh.x || y >= wh.y) return false;
    return float(content.eval(float2(x + 0.5, y + 0.5)).a) * 255.0 > 100.5;
}
// the nearest row at or below (x, y), within len, whose (swayed) pixel is solid (want) or clear:
// (d, that pixel's x, y, 1); (1e9, 0, 0, 0) = none
float4 hitBelow(float x, float y, float len, bool want) {
    // every row for the first 16 (so the base meets the shape), then every st-th
    float st = max(1.0, ceil((len - 16.0) / 80.0));
    for (int i = 0; i <= 96; i++) {
        float d = i <= 16 ? float(i) : 16.0 + float(i - 16) * st;
        if (d > len) break;
        float yy = y + d;
        // the unswayed pixel counts too, so the base stays on the shape (only the tips sway)
        if (solidAt(x, yy) == want) return float4(d, x, yy, 1.0);
        float xs = clamp(x + swayOf(yy), 0.0, wh.x - 1.0);
        // a swayed-only hit counts from one row lower (as the CPU's below), so no gap beside the shape
        if (xs != x && solidAt(xs, yy) == want) return float4(want ? d + 1.0 : d, xs, yy, 1.0);
    }
    return float4(1e9, 0.0, 0.0, 0.0);
}
float fbm2(float x, float y, float s) { return gnoise(x, y, s) * 0.65 + gnoise(x * 2.1, y * 2.1, s + 5.0) * 0.35; }
float flowUp(float x, float y, float q, float s) {
    float a = fbm2(x, y + q * 2.0, s); float b = fbm2(x, y + (q - 1.0) * 2.0, s);
    float v = (1.0 - q) * a + q * b;
    return clamp(0.5 + (v - 0.5) / sqrt((1.0 - q) * (1.0 - q) + q * q), 0.0, 1.0);
}
float3 grad3(float v, float3 a, float3 b, float3 c) { return v < 0.5 ? mix(a, b, v * 2.0) : mix(b, c, v * 2.0 - 1.0); }
// straight color and alpha -> premultiplied
float4 pm(float3 c, float a) { float k = clamp(a, 0.0, 1.0); return float4(clamp(c, 0.0, 1.0) * k, k); }
// premultiplied top over bottom
float4 ovr(float4 top, float4 bot) { return top + bot * (1.0 - top.a); }
float4 blazeAt(float k, float nz, float fierce) {
    float v = (1.0 - k) * (0.6 + 0.5 * fierce + 0.9 * nz) - 0.15;
    float a = sm(0.0, 0.25, v);
    if (a <= 0.004) return float4(0.0);
    float heat = clamp(1.1 - k * 1.2 + (nz - 0.5) * 0.5, 0.0, 1.0);
    return pm(grad3(1.0 - heat, c1.rgb, c2.rgb, c3.rgb), a);
}
float bayer2(float a, float b) { return mod(2.0 * a + 3.0 * b, 4.0); }
float bayer4(float x, float y) {
    return (4.0 * bayer2(mod(x, 2.0), mod(y, 2.0)) + bayer2(mod(floor(x / 2.0), 2.0), mod(floor(y / 2.0), 2.0)) + 0.5) / 16.0;
}
"""

    /** A port with the library above; S and the colors start at 0, then [set]. */
    private fun fp(body: String, set: RuntimeShader.(Gx) -> Unit) = Port(body, FLIB) { g ->
        f4("S"); f4("c1"); f4("c2"); f4("c3")
        set(g)
    }

    private fun RuntimeShader.sway(a: FloatArray) = f4("S", a[0], a[1], a[2])

    private fun RuntimeShader.fire(g: Gx) {
        color4("c1", g.col("c1")); color4("c2", g.col("c2")); color4("c3", g.col("c3"))
    }

    val PORTS: Map<EffectType, Port> = mapOf(
        // ---- fire & glow ----
        EffectType.BLAZE to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    if (hb.x <= 0.0 || hb.x > A.x) return half4(0);
    return half4(blazeAt(hb.x / A.x, flowUp(x / A.y, y / A.y, A.z, 0.0), A.w));""") { g ->
            f4("A", g.flameLen(), g.flameCell(), g.flowQ(), g.amt); sway(g.blazeSway()); fire(g)
        },
        EffectType.SPIRIT_FLAME to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float k = d / A.x;
    float wv = 0.5 + 0.5 * sin(x / B.x * T * 7.0 + 3.0 * sin(y / B.x * T * 2.5 - A.y) + A.y);
    float v = (1.0 - k) * (0.4 + 0.6 * wv) * A.z;
    if (v < 0.004) return half4(0);
    return half4(pm(mix(c1.rgb, c2.rgb, sqrt(k)), v));""") { g ->
            f4("A", g.flameLen(), TAU * g.n * g.t, g.amt); sway(g.spiritSway()); f4("B", g.u / g.p("waves"))
            color4("c1", g.col("c1")); color4("c2", g.col("c2"))
        },
        EffectType.CARTOON_FIRE to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float j = floor(x / A.y); float f = x / A.y - j;
    float tri = 1.0 - abs(2.0 * f - 1.0);
    float prof = A.x * (0.3 + 0.7 * pow(tri, 0.7 * C.x) * (0.55 + 0.45 * ghash(j, 0.0, 0.0)) * (0.85 + 0.15 * sin(A.z + j * 1.7)));
    if (d > prof) return half4(0);
    float k = d / prof;
    if (A.w > 0.0 && d > prof - A.w) return half4(pm(B.rgb, 1.0));
    return half4(pm(k < 0.4 ? c1.rgb : k < 0.72 ? c2.rgb : c3.rgb, 1.0));""") { g ->
            f4("A", g.flameLen(), g.tongueW(), TAU * g.n * g.t, g.cartoonOutline()); color4("B", g.col("line")); f4("C", g.p("point")); fire(g)
        },
        EffectType.PIXEL_FIRE to fp("""
    float bs = A.y;
    float bx = min(floor(x / bs) * bs + floor(bs / 2.0), wh.x - 1.0);
    float by = min(floor(y / bs) * bs + floor(bs / 2.0), wh.y - 1.0);
    float4 hb = hitBelow(bx, by, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float k = d / A.x;
    float v = (1.0 - k) * (0.5 + 0.9 * flowUp(bx / A.w, by / A.w, A.z, 0.0)) - 0.3;
    if (v <= 0.08) return half4(0);
    float lv = floor(clamp(v, 0.0, 1.0) * 4.0);
    float3 c = lv < 0.5 ? c3.rgb : lv < 1.5 ? c2.rgb : lv < 2.5 ? c1.rgb : mix(c1.rgb, float3(1.0), 0.6);
    return half4(pm(c, 1.0));""") { g ->
            val len = g.flameLen()
            f4("A", len, g.fireBlock().toFloat(), g.pixelQ(), max(2f, len * 0.35f)); fire(g)
        },
        EffectType.BURNING_UP to fp("""
    float4 s = here(p);
    float4 hb = hitBelow(x, y, A.x, true);
    float4 fire = (hb.x > 0.0 && hb.x <= A.x) ? blazeAt(hb.x / A.x, flowUp(x / A.y, y / A.y, A.z, 0.0), 0.5) : float4(0.0);
    if (s.a <= 0.0) return half4(fire);
    float3 v = mix(s.rgb, B.rgb, A.w * 0.8);
    float crack = C.x <= 0.0 ? 0.0 : 1.0 - sm(0.0, C.x, abs(flowUp(x / (A.y * 0.6), y / (A.y * 0.6), A.z, 7.0) - 0.5));
    v = mix(v, c2.rgb, clamp(crack * A.w, 0.0, 1.0));
    v = mix(v, grad3(0.3, c1.rgb, c2.rgb, c3.rgb), sm(0.55, 0.85, flowUp(x / A.y, y / A.y, A.z, 0.0)) * 0.85);
    return half4(ovr(pm(v, s.a), fire));""") { g ->
            f4("A", g.flameLen(), g.flameCell(), g.flowQ(), g.amt); fire(g)
            color4("B", g.col("charColor")); f4("C", 0.06f * g.p("cracks"))
        },
        EffectType.RED_HOT to fp("""
    float4 s = here(p);
    if (s.a <= 0.0) return half4(0);
    float4 hb = hitBelow(x, y, A.x * 6.0, false);
    float heat = exp(-hb.x / A.x) * A.y;
    float3 hc = heat > 0.5 ? mix(c2.rgb, c1.rgb, (heat - 0.5) * 2.0) : mix(c3.rgb, c2.rgb, heat * 2.0);
    return half4(pm(mix(s.rgb, hc, clamp(heat * 1.4, 0.0, 1.0) * A.z), s.a));""") { g ->
            f4("A", g.heatReach(), g.heatPulse(), g.amt); fire(g)
        },
        EffectType.RISING_GLOW to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float k = d / A.x;
    float wave = sp == 0.0 ? 1.0 : 0.75 + 0.25 * sin(T * (y / A.y + sp * t));
    float a = A.z * exp(-k * 2.0) * (1.0 - k) * wave;
    if (a < 0.004) return half4(0);
    float3 c = A.w > 0.5 ? at(hb.y, hb.z).rgb : B.rgb;
    return half4(pm(c, a));""") { g ->
            f4("A", g.flameLen(), 0.08f * g.u * g.p("wavelen"), g.amt, b(g.p("own") > 0.5f)); color4("B", g.col("color")); sway(g.glowSway())
        },
        EffectType.LIGHT_BEAMS to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float j = floor(x / A.y);
    if (ghash(j, 0.0, 1.0) >= A.z) return half4(0);
    float lj = A.x * (0.35 - (C.y - 0.65) + C.y * ghash(j, 0.0, 2.0));
    if (d > lj) return half4(0);
    float prof = 1.0 - abs(2.0 * (x / A.y - j) - 1.0);
    float fl = 0.6 + 0.4 * sin(T * (C.x + ghash(j, 0.0, 3.0)));
    float a = A.w * prof * pow(1.0 - d / lj, 1.3) * fl;
    if (a < 0.004) return half4(0);
    return half4(pm(mix(B.rgb, c1.rgb, prof * prof * prof * 0.7), a));""") { g ->
            f4("A", g.flameLen(), max(3f, (0.01f + g.p("size") * 0.05f) * g.u), g.p("density"), g.amt)
            color4("B", g.col("color")); color4("c1", g.col("core")); f4("C", g.n * g.t, g.p("vary"))
        },
        EffectType.FIRE_SPARKS to fp("""
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(0);
    float cs = A.y; float sh = A.z;
    float j = floor(x / cs); float ci = floor((y + sh) / cs); float im = mod(ci, B.x);
    if (ghash(j, im, 5.0) >= A.w) return half4(0);
    float sx = (j + 0.25 + 0.5 * ghash(j, im, 6.0)) * cs; float sy = (ci + 0.25 + 0.5 * ghash(j, im, 7.0)) * cs - sh;
    if (C.y > 0.0) sx += C.y * sin(C.z + T * ghash(j, im, 8.0));
    float2 dd = (float2(x + 0.5, y + 0.5) - float2(sx, sy)) / B.y;
    if (dd.y > 0.0) dd.y /= C.x;
    float k = d / A.x; float a = B.z * exp(-dot(dd, dd)) * (1.0 - k);
    if (a < 0.004) return half4(0);
    return half4(pm(grad3(k, c1.rgb, c2.rgb, c3.rgb), a));""") { g ->
            val len = g.flameLen(); val cs = g.sparkCell(); val nc = max(2, (len * 1.2f / cs).toInt() + 1)
            f4("A", len, cs, g.n * g.t * nc * cs, g.p("density")); f4("B", nc.toFloat(), cs * 0.22f + 0.8f, g.amt); fire(g)
            f4("C", g.p("trail"), g.p("wobble") * 0.25f * cs, TAU * g.n * g.t)
        },
        EffectType.SMOKY_FLAME to fp("""
    float4 hb = hitBelow(x, y, B.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > B.x) return half4(0);
    float4 fire = d <= A.x ? blazeAt(d / A.x, flowUp(x / A.y, y / A.y, A.z, 0.0), 0.6) : float4(0.0);
    float s0 = A.x * 0.6;
    if (d > s0 && B.x > A.x) {
        float ks = clamp((d - s0) / (B.x - s0), 0.0, 1.0);
        float sa = sm(0.35, 0.75, flowUp(x / (A.y * 1.6), y / (A.y * 1.6), A.z, 11.0)) * (1.0 - ks) * sm(0.0, 0.15, ks) * 0.85;
        if (sa > 0.004) return half4(ovr(fire, pm(C.rgb, sa)));
    }
    return half4(fire);""") { g ->
            f4("A", g.flameLen(), g.flameCell(), g.flowQ()); f4("B", g.smokeLen()); color4("C", g.col("smokeColor"))
            sway(g.blazeSway()); fire(g)
        },
        // ---- smears ----
        EffectType.PIXEL_SMEAR to fp("""
    float4 s = float4(content.eval(p));
    float4 hb = hitBelow(x, y, A.x, true);
    if (hb.x <= 0.0 || hb.x > A.x) return half4(s);
    float4 c = at(hb.y, hb.z);
    return half4(ovr(s, pm(mix(c.rgb, c1.rgb, clamp(A.z * hb.x / A.x, 0.0, 1.0)), c.a * pow(1.0 - hb.x / A.x, A.y))));""") { g ->
            f4("A", g.pulsedLen(), 0.3f + g.p("fade") * 1.7f, g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.DRIFT_AWAY to fp("""
    float4 e = at(x, y);
    if (e.a > 0.0 && A.w > 0.5 && ghash(x, y, 1.0) < A.y) e.a *= 0.4 + 0.6 * fract(A.z + ghash(x, y, 2.0));
    float4 base = pm(e.rgb, e.a);
    for (int i = 0; i <= $MAX_DRIFT; i++) {
        float fi = float(i);
        if (fi > A.x || y + fi >= wh.y) break;
        float sy = y + fi;
        if (ghash(x, sy, 1.0) < A.y) {
            float4 c = at(x, sy);
            if (c.a * 255.0 > 100.5) {
                float q = fract(A.z + ghash(x, sy, 2.0));
                float off = floor(q * A.x * (0.3 + 0.7 * ghash(x, sy, 3.0)) + 0.5);
                if (off == fi) return half4(ovr(pm(mix(c.rgb, c1.rgb, clamp(B.x * q, 0.0, 1.0)), c.a * pow(1.0 - q, 1.5)), base));
            }
        }
    }
    return half4(base);""") { g ->
            f4("A", g.driftLen(), g.amt * 0.6f, g.n * g.t, b(g.p("holes") > 0.5f))
            f4("B", g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.WIND_STREAKS to fp("""
    float4 s = float4(content.eval(p));
    float hx = ghash(x, 0.0, 1.0);
    float lx = A.x * (1.0 - A.y * (1.0 - hx * hx));
    float4 hb = hitBelow(x, y, lx, true);
    float d = hb.x;
    if (d <= 0.0 || d > lx) return half4(s);
    float dash = fract(y / A.z + A.w + ghash(x, 0.0, 3.0));
    float da = 1.0 - A.y * 0.8 * sm(0.45, 0.75, dash);
    float4 c = at(hb.y, hb.z);
    return half4(ovr(s, pm(mix(c.rgb, c1.rgb, clamp(B.x * d / lx, 0.0, 1.0)), c.a * pow(1.0 - d / lx, 1.1) * da)));""") { g ->
            f4("A", g.smearLen(0.05f, 0.5f), g.p("streaks"), max(3f, 0.05f * g.u) * g.p("dash"), g.n * g.t)
            f4("B", g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.MELT_SMEAR to fp("""
    float4 s = float4(content.eval(p));
    float lx = A.x * (0.15 + 0.85 * pow(gnoise((x - frameOrg.x) / A.y + A.z, 0.5 + A.w, 1.0), 1.6));
    float4 hb = hitBelow(x, y, lx, true);
    float d = hb.x;
    if (d <= 0.0 || d > lx) return half4(s);
    float k = d / lx;
    float4 c = at(hb.y, hb.z);
    return half4(ovr(s, pm(mix(c.rgb, c1.rgb, clamp(k * B.x, 0.0, 1.0)), c.a * (1.0 - sm(0.75, 1.0, k)))));""") { g ->
            val oc = g.meltCircle()
            f4("B", g.p("tint")); color4("c1", g.col("tip"))
            f4("A", g.smearLen(0.04f, 0.4f), g.meltCell(), oc[0], oc[1])
        },
        EffectType.ECHO_SMEAR to fp("""
    float4 o = float4(content.eval(p));
    for (int k = 1; k <= 8; k++) {
        float fk = float(k);
        if (fk > A.x || o.a >= 1.0) break;
        float4 c = at(x + floor(fk * A.y * B.x + 0.5), y + floor(fk * A.y + 0.5));
        if (c.a > 0.0) o = ovr(o, pm(mix(c.rgb, c1.rgb, clamp(B.y * fk / A.x, 0.0, 1.0)), c.a * pow(1.0 - fk / (A.x + 1.0), A.z)));
    }
    return half4(o);""") { g ->
            val nc = g.i("count").coerceIn(1, 8)
            f4("A", nc.toFloat(), g.smearLen() / nc * (if (g.sp == 0) 1f else 0.55f + 0.45f * g.pulse()), 0.5f + g.p("fade") * 2f)
            f4("B", g.p("sway"), g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.CHROMA_SMEAR to fp("""
    float4 s = float4(content.eval(p));
    float4 hb = hitBelow(x, y, A.w, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.w) return half4(s);
    float4 c = at(hb.y, hb.z);
    float fR = pow(clamp(1.0 - d / A.x, 0.0, 1.0), 1.2);
    float fG = pow(clamp(1.0 - d / A.y, 0.0, 1.0), 1.2);
    float fB = pow(clamp(1.0 - d / A.z, 0.0, 1.0), 1.2);
    float fm = max(fR, max(fG, fB));
    if (fm <= 0.0) return half4(s);
    return half4(ovr(s, pm(c.rgb * float3(fR, fG, fB) / fm, c.a * fm)));""") { g ->
            val len = g.pulsedLen(); val spr = g.p("spread"); val order = g.i("order")
            val l = floatArrayOf(len, len * (1f - spr * 0.4f), len * (1f - spr * 0.7f))
            f4("A", l[(3 - order) % 3], l[(4 - order) % 3], l[(5 - order) % 3], len)
        },
        EffectType.DITHER_SMEAR to fp("""
    float4 s = float4(content.eval(p));
    float4 hb = hitBelow(x, y, A.x, true);
    float d = hb.x;
    if (d <= 0.0 || d > A.x) return half4(s);
    float cx = floor(x / A.y); float cy = floor(y / A.y);
    float level = A.w < 0.5 ? bayer4(cx, cy) : (A.w < 1.5 ? (mod(cy, 4.0) + 0.5) / 4.0 : ghash(cx, cy, 17.0));
    float thr = fract(level + A.z);
    if (1.0 - d / A.x > thr) { float4 c = at(hb.y, hb.z); return half4(ovr(s, pm(c.rgb, c.a))); }
    return half4(s);""") { g ->
            f4("A", g.smearLen(), g.ditherPx().toFloat(), if (g.sp == 0) 0f else g.fr(g.n * g.t), g.i("pattern").toFloat())
        },
        EffectType.SAND_BLOW to fp("""
    float e = A.z;
    float4 el = float4(0.0);
    float4 s0 = at(x, y);
    if (s0.a > 0.0) {
        float th = 0.75 * gnoise((x - frameOrg.x) / A.y, (y - frameOrg.y) / A.y, 4.0) + 0.25 * ghash(x - frameOrg.x, y - frameOrg.y, 5.0);
        if (th >= e) el = pm(s0.rgb, s0.a);
    }
    for (int i = 0; i <= $MAX_DRIFT; i++) {
        float fi = float(i);
        if (fi > A.x || y + fi >= wh.y) break;
        float sy = y + fi;
        float4 c = at(x, sy);
        if (c.a * 255.0 > 100.5) {
            float th = 0.75 * gnoise((x - frameOrg.x) / A.y, (sy - frameOrg.y) / A.y, 4.0) + 0.25 * ghash(x - frameOrg.x, sy - frameOrg.y, 5.0);
            float g = (e - th) / 0.35;
            if (g >= 0.0 && g <= 1.0) {
                float off = floor(g * A.x * (0.5 + 0.5 * ghash(x - frameOrg.x, sy - frameOrg.y, 6.0)) + 0.5);
                if (off == fi) return half4(ovr(el, pm(mix(c.rgb, c1.rgb, clamp(B.x * min(1.0, g * 3.0), 0.0, 1.0)), c.a * (1.0 - g))));
            }
        }
    }
    return half4(el);""") { g ->
            f4("A", g.driftLen(), g.sandCell(), g.erosion())
            f4("B", g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.GLITCH_DRAG to fp("""
    float4 s = float4(content.eval(p));
    float j = floor((x - frameOrg.x) / A.y);
    if (ghash(j, A.w, 1.0) >= A.z) return half4(s);
    float lj = A.x * (0.25 + 0.75 * ghash(j, A.w, 2.0));
    float4 hb = hitBelow(x, y, lj, true);
    float d = hb.x;
    if (d <= 0.0 || d > lj) return half4(s);
    float4 c = at(hb.y, hb.z);
    return half4(ovr(s, pm(mix(c.rgb, c1.rgb, clamp(B.y * d / lj, 0.0, 1.0)), c.a * (1.0 - floor(min(d / lj, 0.9999) * B.x) / B.x))));""") { g ->
            f4("A", g.smearLen(0.05f, 0.5f), g.glitchBand(), g.p("density"), g.step(g.n).toFloat())
            f4("B", g.i("steps").coerceIn(1, 8).toFloat(), g.p("tint")); color4("c1", g.col("tip"))
        },
        EffectType.INK_BLEED to fp("""
    float4 s = float4(content.eval(p));
    float lx = A.x * (0.45 + 0.55 * gnoise(x / A.y, 0.5, 3.0));
    float4 hb = hitBelow(x, y, lx, true);
    float d = hb.x;
    if (d <= 0.0 || d > lx) return half4(s);
    float k = d / lx;
    float4 c = at(hb.y, hb.z);
    float grain = 0.7 + 0.3 * gnoise(x / (A.y * 0.3), y / (A.y * 0.3), 8.0);
    float3 col = mix(sat(c.rgb, 1.0 - 0.7 * k), c1.rgb, clamp(B.x * k, 0.0, 1.0));
    return half4(ovr(s, pm(col, c.a * (1.0 - k) * (1.0 - k) * grain)));""") { g ->
            f4("A", g.smearLen(), 0.06f * g.u); sway(g.inkSway())
            f4("B", g.p("tint")); color4("c1", g.col("tip"))
        },
    )
}
