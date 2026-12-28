package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * GenFx13b pass ports (lens & film). SHAPED_BOKEH is in [GpuChains].
 */
object GpuPasses13 {
    private const val FX = """
float4 gOver(float4 s, float3 c, float k) {
    if (k <= 0.0) return s;
    float kk = min(1.0, k); float oa = kk + s.a * (1.0 - kk);
    if (oa <= 0.0) return float4(0.0);
    return float4(mix(s.rgb, c, kk / oa), oa);
}
float4 gAdd(float4 s, float3 c, float k) {
    if (k <= 0.002) return s;
    float a = max(s.a, min(1.0, k)); float ia = 1.0 / a;
    return float4(clamp((s.rgb * s.a + c * k) * ia, 0.0, 1.0), a);
}
float4 gMix(float4 s, float3 to, float f) { return float4(mix(s.rgb, to, clamp(f, 0.0, 1.0)), s.a); }
half4 fin(float4 v) { return o4(v.rgb, v.a); }
"""

    // the colors of cells of cs px, spread back bilinearly (b13Blur): a tent over about 1.5 cells
    private const val CBLUR = """
float4 cblur(float x, float y, float cs) {
    float4 acc = float4(0.0); float ws = 0.0;
    for (int j = -4; j <= 4; j++) for (int i = -4; i <= 4; i++) {
        float ox = float(i) * cs / 3.0; float oy = float(j) * cs / 3.0;
        float wt = max(0.0, 1.0 - abs(ox) / (1.5 * cs)) * max(0.0, 1.0 - abs(oy) / (1.5 * cs));
        float2 q = clamp(float2(x + 0.5 + ox, y + 0.5 + oy), float2(0.5), wh - 0.5);
        acc += wt * float4(content.eval(q)); ws += wt;
    }
    return unp(acc / ws);
}
"""

    private fun rgbf(c: Int) = floatArrayOf(((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f)

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.WATERLINE to Port("""
    float4 s0 = here(p); float4 o;
    float yl = A.z + sin(x / B.x * T + A.y) * A.w + sin(x / B.x * T * 2.3 - A.y * 2.0) * A.w * 0.3;
    float dl = y - yl;
    if (dl > 0.0) {
        float sx = x + 0.5 + sin(y / (B.x * 0.4) * T + A.y) * B.y;
        float sy = y + 0.5 + cos(x / (B.x * 0.5) * T + A.y) * B.y * 0.6 - dl * 0.08;
        float4 s = smp(sx, sy);
        float depth = clamp(dl / (C.x - A.z + 1.0), 0.0, 1.0);
        if (s.a > 0.0) s = gMix(s, WC.rgb, A.x * (0.35 + 0.4 * depth));
        o = gOver(s, WC.rgb, 0.15 + 0.25 * depth * A.x);
        if (dl < B.w) o = gAdd(o, float3(1.0), 0.7 * (1.0 - dl / B.w));
    } else {
        o = s0;
        if (dl > -B.w) o = gAdd(o, float3(1.0), 0.5 * (1.0 + dl / B.w));
        if (C.z > 0.5 && dl > -C.y * 0.25) {
            float3 v = vor(x, y, B.z, 3.0);
            if (v.z < 0.35 && v.x < 0.3) {
                float k = v.x / 0.3;
                o = gAdd(o, float3(1.0), 0.22 * (1.0 - k));
                if (k > 0.8) o = gOver(o, RM.rgb, 0.35);
            }
        }
    }
    return fin(o);""", FX + "uniform float4 WC;\nuniform float4 RM;\n") { g ->
            val r = g.scr(); val wc = g.col("color"); val tn = g.p("tint"); val ph = TAU_F * g.n * g.t
            val y0 = r.top + g.p("level") * r.height(); val u = g.u
            f4("A", tn, ph, y0, u * 0.02f * g.p("wave"))
            f4("B", u * 0.25f, g.amt * u * 0.01f, u * 0.05f, max(1f, u * 0.006f))
            f4("C", r.bottom, r.height(), b(g.p("drops") > 0.5f))
            color4("WC", wc); val c3 = rgbf(wc)
            f4("RM", c3[0] * 0.6f, c3[1] * 0.6f, c3[2] * 0.6f, 1f)
        },
        EffectType.FLY_EYE to Port("""
    float cs = A.x; float rowH = A.y;
    float jr = floor(y / rowH + 0.5);
    float best = 1e9; float bx = 0.0; float by = 0.0;
    for (int jo = -1; jo <= 1; jo++) {
        float jj = jr + float(jo);
        float off = C.x < 0.5 && mod(jj, 2.0) > 0.5 ? cs / 2.0 : 0.0;
        float ir = floor((x - off) / cs + 0.5);
        for (int io = -1; io <= 1; io++) {
            float ccx = (ir + float(io)) * cs + off; float ccy = jj * rowH;
            float d = (x - ccx) * (x - ccx) + (y - ccy) * (y - ccy);
            if (d < best) { best = d; bx = ccx; by = ccy; }
        }
    }
    float d = (C.x > 0.5 ? max(abs(x - bx), abs(y - by)) : sqrt(best)) / (cs * 0.5);
    float4 s = smp(B.x + (x - bx) * A.z + (bx - B.x) * 0.5 + A.w, B.y + (y - by) * A.z + (by - B.y) * 0.5);
    if (B.w > 0.5 && s.a > 0.0) s = gMix(s, TC.rgb, 0.25);
    float dk = sm(0.55, 1.05, d) * B.z;
    if (s.a <= 0.0) return dk > 0.01 ? o4(float3(0.0), dk * 0.8) : half4(0);
    return fin(gMix(s, float3(0.0), dk * 0.85));""", FX + "uniform float4 TC;\n") { g ->
            val sq = g.i("shape") == 1; f4("C", b(sq)); color4("TC", g.col("tint"))
            val r = g.scr(); val cs = max(6f, (0.04f + g.p("size") * 0.12f) * g.u)
            val sh = if (g.sp == 0) 0f else g.osc(g.n) * r.width() * 0.1f
            f4("A", cs, if (sq) cs else cs * 0.866f, r.width() / cs * 0.8f / g.p("zoom"), sh)
            f4("B", r.centerX(), r.centerY(), g.amt, b(g.p("amber") > 0.5f))
        },
        EffectType.ZEBRA_STRIPES to Port("""
    float4 s = here(p);
    if (none(s) || lum(s.rgb) < A.x) return fin(s);
    float ph = fract((x * B.x + y * B.y) / A.y - A.z);
    return ph < 0.5 ? fin(gMix(s, ZC.rgb, A.w)) : fin(gMix(s, float3(1.0), A.w * 0.3));""", FX + "uniform float4 ZC;\n") { g ->
            f4("A", g.p("threshold"), max(4f, (0.01f + g.p("size") * 0.04f) * g.u), g.sp * g.t, g.amt)
            val deg = g.p("angle"); val rd = deg * Math.PI.toFloat() / 180f
            f4("B", if (deg == 45f) 1f else cos(rd) * 1.4142135f, if (deg == 45f) 1f else sin(rd) * 1.4142135f)
            color4("ZC", g.col("color"))
        },
        EffectType.SPLIT_PRISM to Port("""
    float dx = x + 0.5 - A.y; float dy = y + 0.5 - A.z; float d = sqrt(dx * dx + dy * dy);
    bool ring = B.z > 0.5;
    float4 s;
    if (d < A.x) s = smp(x + 0.5 + (dy < 0.0 ? A.w : -A.w), y + 0.5);
    else if (ring && d < B.x) {
        float gx = floor(x / B.y); float gy = floor(y / B.y);
        s = smp(x + 0.5 + (ghash(gx, gy, 1.0) - 0.5) * A.w * 1.2, y + 0.5 + (ghash(gx, gy, 2.0) - 0.5) * A.w * 1.2);
    } else s = here(p);
    s = gOver(s, float3(232.0, 228.0, 218.0) / 255.0, 0.07);
    float edge = min(abs(d - A.x), ring ? abs(d - B.x) : 1e9);
    if (edge < 1.2 || (d < A.x && abs(dy) < 0.7)) s = gOver(s, float3(0.0), 0.55);
    return fin(s);""", FX) { g ->
            val r = g.scr(); val mn = min(r.width(), r.height()); val rad = (0.08f + g.p("size") * 0.2f) * mn
            val q = g.fr(g.n * g.t); val focus = g.sm(0.3f, 0.45f, q) * (1f - g.sm(0.75f, 0.9f, q))
            val off = g.amt * rad * 0.5f * (1f - focus)
            f4("A", rad, r.centerX() + (g.p("x") - 0.5f) * r.width(), r.centerY() + (g.p("y") - 0.5f) * r.height(), off)
            f4("B", rad * 1.45f, max(2f, g.u * 0.008f), b(g.p("ring") > 0.5f))
        },
        EffectType.HIGH_ISO to Port("""
    float4 s = here(p);
    if (none(s)) return fin(s);
    float gs = A.z; float fk = A.w;
    float band = (ghash(floor((B.z > 0.5 ? x : y) / (gs * 2.0)), fk * 17.0, 9.0) - 0.5) * 0.12 * A.x;
    float l = lum(s.rgb); float wd = ((1.0 - l) * (1.0 - l) + B.y) * A.y;
    float bx = floor(x / gs); float by = floor(y / gs) + fk * 53.0;
    float ln = (ghash(bx, by, 1.0) - 0.5) * 0.25;
    float nr = (ghash(bx, by, 2.0) - 0.5) * 0.6 * B.x; float ng = (ghash(bx, by, 3.0) - 0.5) * 0.45 * B.x; float nb = (ghash(bx, by, 4.0) - 0.5) * 0.7 * B.x;
    return o4(s.rgb + float3(ln + nr + band, ln + ng + band, ln + nb + band) * wd, s.a);""", FX) { g ->
            f4("A", g.p("banding"), g.amt, max(1, ((0.002f + g.p("size") * 0.01f) * g.u).toInt()).toFloat(), g.step(g.n).toFloat())
            f4("B", g.p("color"), g.p("bright"), b(g.i("bands") == 1))
        },
        EffectType.FILMED_SCREEN to Port("""
    float v = (y - A.z) / C.z;
    float4 s = smp(A.y + (x + 0.5 - A.y) * (1.0 + A.x * v * 2.0), A.z + (y + 0.5 - A.z) * (1.0 + A.x * 0.3));
    if (s.a <= 0.0) return half4(0);
    float c1 = cos(0.21); float s1 = sin(0.21); float c2 = cos(-0.17); float s2 = sin(-0.17);
    float m = cos(T * (x * c1 + y * s1) * B.z + C.x) * cos(T * (x * c2 + y * s2) * B.w);
    float k = 1.0 + C.y * 0.18 * m;
    if (C.w > 0.5) { float bd = (y - B.y) / B.x; if (bd > -1.0 && bd < 1.0) k *= 1.0 - 0.18 * (1.0 - bd * bd); }
    float sub = mod(floor(x / A.w), 3.0); float gr = mod(floor(y / A.w), 3.0) > 1.5 ? 0.88 : 1.0;
    float cr = sub < 0.5 ? 1.12 : 0.94; float cg = (sub > 0.5 && sub < 1.5) ? 1.12 : 0.94; float cb = sub > 1.5 ? 1.12 : 0.94;
    return o4(s.rgb * float3(k * cr * gr, k * cg * gr, k * cb * gr), s.a);""", FX) { g ->
            val r = g.scr(); val ps = max(2f, (0.003f + g.p("size") * 0.01f) * g.u); val f1 = 1f / max(1.5f, g.u * 0.0125f * g.p("fine"))
            f4("A", g.p("tilt") * 0.08f, r.centerX(), r.centerY(), ps)
            f4("B", r.height() * 0.12f, r.top + g.fr(g.n * g.t) * r.height() * 1.3f - r.height() * 0.15f, f1, f1 * 0.93f)
            f4("C", TAU_F * g.t, g.amt, r.height(), b(g.p("band") > 0.5f))
        },
        EffectType.TEARY_EYES to Port("""
    if (B.z > 0.0 && (y < A.x + B.z * A.z * 0.5 || y > A.y - B.z * A.z * 0.5)) return half4(half3(LC.rgb), 1.0);
    float yl = A.w + sin(x / (C.x * 0.12) * T + B.w) * B.x + sin(x / (C.x * 0.05) * T - B.w) * B.x * 0.4;
    float dl = y - yl;
    if (dl < 0.0) return fin(here(p));
    float depth = clamp(dl / (A.y - A.w + 1.0), 0.0, 1.0);
    float4 s = smp(x + 0.5 + sin(y / (C.x * 0.03) * T + B.w) * C.y * C.x * 0.01, yl + dl * 0.6);
    s = gOver(s, WC.rgb, C.y * (0.12 + 0.15 * depth));
    if (dl < B.y) s = gAdd(s, float3(1.0), C.y * 0.8 * (1.0 - dl / B.y));
    return fin(s);""", FX + "uniform float4 WC;\nuniform float4 LC;\n") { g ->
            val r = g.scr(); val q = g.fr(g.n * g.t); val well = 0.12f + 0.88f * g.sm(0f, 0.8f, q); val ph = TAU_F * g.n * g.t * 3f
            val top = r.bottom - well * g.p("height") * r.height() * 0.45f; val u = g.u
            val lid = if (g.p("blink") > 0.5f && q > 0.84f && q < 0.97f) sin(Math.PI.toFloat() * (q - 0.84f) / 0.13f) else 0f
            f4("A", r.top, r.bottom, r.height(), top)
            f4("B", u * 0.008f * g.p("waves"), max(1f, u * 0.008f * g.p("shine")), lid, ph)
            f4("C", u, g.amt)
            color4("LC", g.col("lid")); color4("WC", g.col("color"))
        },
        EffectType.MIGRAINE_AURA to Port("""
    float4 s = here(p);
    float dx = x + 0.5 - A.z; float dy = y + 0.5 - A.w; float d = sqrt(dx * dx + dy * dy);
    float a = fract(turnsOf(dy, dx) - 0.3);
    if (a < 0.72) {
        float af = sm(0.0, 0.06, a) * sm(0.72, 0.66, a);
        if (d < A.y && s.a > 0.0) {
            float3 sc = sat(s.rgb, 1.0 - B.w * 0.8 * A.x * af);
            s = gMix(float4(sc, s.a), float3(1.0), B.w * 0.35 * A.x * af);
        }
        float seg = a * B.x; float tri = abs(fract(seg) - 0.5) * 2.0;
        float dist = abs(d - (A.y + (tri - 0.5) * B.y));
        if (dist < B.z * 2.0) {
            float k = (1.0 - sm(B.z * 0.5, B.z * 1.8, dist)) * A.x * af * C.x;
            float si = floor(seg);
            s = gAdd(s, hsv2rgb(fract(si * 0.137 + t), 0.5, 1.0), k * (0.55 + 0.45 * sin(T * (16.0 * t + ghash(si, 1.0, 0.0)))));
        }
    }
    return fin(s);""", FX) { g ->
            val r = g.scr(); val mn = min(r.width(), r.height()); val q = g.fr(g.n * g.t)
            val fade = g.sm(0f, 0.08f, q) * (1f - g.sm(0.85f, 1f, q))
            val rad = (0.08f + (0.75f - 0.08f) * q) * mn
            f4("A", fade, rad, r.centerX() + r.width() * (0.08f + g.p("x")), r.centerY() - r.height() * (0.05f - g.p("y")))
            f4("B", g.i("zigs").toFloat(), g.u * (0.012f + 0.03f * q), max(1.2f, g.u * 0.005f), g.p("wash"))
            f4("C", g.amt)
        },
        EffectType.VR_VIEW to Port("""
    bool left = x < A.x; float lcx = left ? A.y : A.z;
    float nx = (x + 0.5 - lcx) / B.x; float ny = (y + 0.5 - A.w) / B.x;
    float ax = abs(nx); float ay = abs(ny); float d = C.w > 0.5 ? length(float2(nx, ny)) : pow(ax * ax * ax + ay * ay * ay, 1.0 / 3.0);
    if (d >= 1.0) return half4(half3(AC.rgb), 1.0);
    float rr = nx * nx + ny * ny; float bend = 1.0 + B.y * rr; float eo = (left ? -C.y * 0.01 : C.y * 0.01) * C.z;
    float4 sg = smp(C.x + eo + nx * bend * B.w, A.w + ny * bend * B.w);
    float kr = 1.0 + B.z * rr; float4 sr = smp(C.x + eo + nx * bend * kr * B.w, A.w + ny * bend * kr * B.w);
    float kbl = 1.0 - B.z * rr; float4 sb = smp(C.x + eo + nx * bend * kbl * B.w, A.w + ny * bend * kbl * B.w);
    float a = max(sg.a, max(sr.a, sb.a)); float dk = sm(0.75, 1.0, d);
    if (a <= 0.0) return dk > 0.01 ? o4(float3(0.0), dk) : half4(0);
    float3 px = float3(sr.r * sr.a, sg.g * sg.a, sb.b * sb.a) / a;
    return fin(gMix(float4(px, a), float3(0.0), dk));""", FX + "uniform float4 AC;\n") { g ->
            color4("AC", g.col("around"))
            val r = g.scr(); val rad = min(r.width() * 0.24f, r.height() * 0.46f) * (0.7f + 0.3f * g.p("size"))
            val sway = if (g.sp == 0) 0f else g.osc(g.n) * r.width() * 0.04f
            f4("A", r.centerX(), r.left + r.width() * 0.25f, r.left + r.width() * 0.75f, r.centerY())
            f4("B", rad, g.amt * 0.6f, g.p("fringe") * 0.04f, min(r.width(), r.height()) * 0.5f / g.p("zoom"))
            f4("C", r.centerX() + sway, g.u, g.p("apart"), b(g.i("shape") == 1))
        },
        EffectType.CRYSTAL_BALL to Port("""
    float dx = x + 0.5 - A.y; float dy = y + 0.5 - A.z; float d = sqrt(dx * dx + dy * dy) / A.x;
    if (d >= 1.0) {
        float4 s = cblur(x, y, B.y);
        return s.a <= 0.0 ? half4(0) : fin(gMix(s, float3(0.0), A.w));
    }
    float f = 1.6 + 1.4 * d * d;
    float4 s = smp(A.y - dx * f + B.x, A.z - dy * f);
    s = gOver(s, float3(221.0, 238.0, 255.0) / 255.0, 0.08 + 0.25 * sm(0.75, 1.0, d));
    float hx = dx + A.x * 0.35; float hy = dy + A.x * 0.4; float hd = sqrt(hx * hx + hy * hy) / (A.x * 0.2);
    if (hd < 1.0) s = gAdd(s, float3(1.0), 0.7 * (1.0 - hd) * (1.0 - hd));
    if (d > 0.96) s = gOver(s, float3(32.0, 48.0, 64.0) / 255.0, 0.5);
    return fin(s);""", FX + CBLUR) { g ->
            val r = g.scr(); val mn = min(r.width(), r.height()); val rad = (0.2f + 0.25f * g.p("size")) * mn
            val cs = max(2, ((0.008f + g.amt * 0.04f) * g.u).toInt())
            val sw = if (g.sp == 0) 0f else g.osc(g.n) * rad * 0.25f
            f4("A", rad, r.centerX() + (g.p("x") - 0.5f) * r.width(), r.centerY() + (g.p("y") - 0.5f) * r.height(), if (g.p("dim") > 0.5f) 0.3f else 0f)
            f4("B", sw, cs.toFloat())
        },
        EffectType.FLY_SCREEN to Port("""
    float per = A.x; float wt = A.y;
    float mx = x * B.x + y * B.y; float my = y * B.x - x * B.y;
    float fx0 = fract((mx + 0.5 + sin(my / per * 0.7) * per * 0.06) / per); float fy0 = fract((my + 0.5) / per);
    float dxw = min(fx0, 1.0 - fx0) * per; float dyw = min(fy0, 1.0 - fy0) * per;
    float cov = max(1.0 - sm(wt * 0.5, wt * 0.5 + 0.9, dxw), 1.0 - sm(wt * 0.5, wt * 0.5 + 0.9, dyw));
    float4 s = here(p);
    if (s.a > 0.0) s = gMix(s, float3(0.0), 0.1 * A.z);
    s = gOver(s, WC.rgb, cov * A.z * 0.8);
    for (int k = 0; k < 12; k++) {
        if (float(k) >= A.w) break;
        float4 q = spk[k];
        float dd = length(float2(x - q.x, y - q.y)) / q.z;
        if (dd < 1.0) s = gOver(s, float3(26.0, 20.0, 16.0) / 255.0, 0.5 * (1.0 - dd) * (1.0 - dd));
    }
    return fin(s);""", FX + "uniform float4 spk[12];\nuniform float4 WC;\n") { g ->
            val ta = g.p("angle") * TAU_F / 360f; f4("B", kotlin.math.cos(ta), sin(ta)); color4("WC", g.col("wire"))
            val r = g.scr(); val per = max(3f, (0.006f + g.p("size") * 0.02f) * g.u); val ns = min(12, g.i("specks"))
            val arr = FloatArray(48)
            for (k in 0 until ns) {
                arr[k * 4] = r.left + g.hash(k, 1) * r.width(); arr[k * 4 + 1] = r.top + g.hash(k, 2) * r.height()
                arr[k * 4 + 2] = g.u * (0.015f + 0.025f * g.hash(k, 3))
            }
            setFloatUniform("spk", arr)
            f4("A", per, max(0.6f, per * 0.18f * g.p("thick")), g.amt, ns.toFloat())
        },
        EffectType.SPLIT_DIOPTER to Port("""
    float k = sm(-A.z, A.z, ((x - B.x) * A.x + (y - B.y) * A.y) * A.w);
    float4 s = here(p);
    if (k <= 0.0) return fin(s);
    float4 bl = cblur(x, y, B.z);
    float a = mix(s.a, bl.a, k);
    if (a <= 0.0) return half4(0);
    float3 pm = mix(s.rgb * s.a, bl.rgb * bl.a, k);
    return o4(pm / a, a);""", FX + CBLUR) { g ->
            val r = g.scr(); val a = g.p("angle") * Math.PI.toFloat() / 180f
            val cs = max(2, ((0.01f + g.amt * 0.04f) * g.u).toInt())
            val ox = r.centerX() + g.p("pos") * r.width() + (if (g.sp == 0) 0f else g.osc(g.n) * r.width() * 0.12f)
            f4("A", cos(a), sin(a), max(1f, g.p("seam") * g.u * 0.12f), if (g.p("swap") > 0.5f) -1f else 1f)
            f4("B", ox, r.centerY(), cs.toFloat())
        },
        EffectType.POLARIZER to Port("""
    float4 s = here(p);
    if (none(s)) return fin(s);
    float sd = ((x - B.x) * A.x + (y - B.y) * A.y) / A.z; float band = exp(-sd * sd);
    float3 o = sat(s.rgb, 1.0 + A.w * (0.25 + 0.6 * band));
    float dk = A.w * (0.1 + 0.35 * band) * (0.6 + 0.6 * sm(0.6, 1.0, lum(s.rgb)));
    return o4(o * (1.0 - dk), s.a);""", FX) { g ->
            val r = g.scr(); val th = Math.PI.toFloat() * g.n * g.t
            f4("A", cos(th), sin(th), (0.15f + 0.5f * g.p("size")) * min(r.width(), r.height()), g.amt)
            f4("B", r.centerX() + g.p("x") * r.width(), r.centerY() + g.p("y") * r.height())
        },
        EffectType.SCREEN_GLARE to Port("""
    float4 o = here(p);
    if (o.a > 0.0) { float l = lum(o.rgb); o = float4(mix(o.rgb, float3(0.55 + l * 0.45, 0.55 + l * 0.45, 0.58 + l * 0.45), B.w), o.a); }
    float lx = x + 0.5 - A.z; float ly = y + 0.5 - A.w;
    float inW = sm(0.0, B.y, lx) * sm(0.0, B.y, A.x - lx) * sm(0.0, B.y, ly) * sm(0.0, B.y, A.y - ly);
    if (inW > 0.002) {
        float barK = (abs(lx - A.x / 2.0) < B.z || abs(ly - A.y * 0.45) < B.z) ? 0.25 : 1.0;
        o = gAdd(o, float3(234.0, 244.0, 255.0) / 255.0, B.x * 0.6 * inW * barK * (1.0 - ly / A.y * 0.4));
    }
    return fin(o);""", FX) { g ->
            val r = g.scr(); val ww = (0.25f + 0.4f * g.p("size")) * r.width(); val q = g.fr(g.n * g.t)
            val wx = g.lerp(r.left - ww * 0.6f, r.right + ww * 0.6f, q) - ww / 2f
            val wy = r.top + r.height() * g.p("height") + sin(TAU_F * q) * r.height() * 0.05f
            f4("A", ww, ww * 1.1f, wx, wy)
            f4("B", g.p("glare"), max(2f, ww * 0.06f), max(1.5f, ww * 0.035f), g.amt * 0.6f)
        },
        EffectType.SMUDGED_SCREEN to Port("""
    float4 s = here(p);
    float dirt = 0.0;
    for (int k = 0; k < 8; k++) {
        if (float(k) >= B.y) break;
        float4 q = prints[k]; float pc = cos(q.w); float ps = sin(q.w);
        float dx = x - q.x; float dy = y - q.y; float ex = dx * pc + dy * ps; float ey = (-dx * ps + dy * pc) * 1.33;
        float d = sqrt(ex * ex + ey * ey) / q.z;
        if (d < 1.0) {
            float rg = 0.5 + 0.5 * sin(d * q.z / A.z * T + gnoise(x / (A.z * 4.0), y / (A.z * 4.0), 0.0) * 3.0);
            dirt = max(dirt, rg * (1.0 - d * d) * 0.9);
        }
    }
    for (int k = 0; k < 6; k++) {
        if (float(k) >= B.z) break;
        float4 q = swipes[k];
        float dx = x - q.x; float dy = y - q.y; float d = sqrt(dx * dx + dy * dy); float da = atan(dy, dx) - q.w;
        float off = abs(d - q.z);
        if (da >= 0.0 && da <= 0.6 && off < A.y) {
            float streak = 0.5 + 0.5 * sin((d - q.z) / (A.z * 0.8) * T);
            dirt = max(dirt, streak * (1.0 - off / A.y) * sm(0.0, 0.1, da) * sm(0.6, 0.45, da) * 0.7);
        }
    }
    if (dirt <= 0.003) return fin(s);
    float cs0 = B.w;
    float4 gc = blockAvg(floor(x / cs0) * cs0, floor(y / cs0) * cs0, cs0);
    float bl = lum(gc.rgb) * gc.a;
    float lt = (x - A.w) / B.x;
    return fin(gAdd(s, SC.rgb, dirt * A.x * 0.35 * (0.3 + 0.7 * bl + 0.5 * exp(-lt * lt))));""",
            FX + "uniform float4 SC;\nuniform float4 prints[8];\nuniform float4 swipes[6];\n") { g ->
            val r = g.scr(); val mn = min(r.width(), r.height()); val np = min(8, g.i("prints")); val nw = min(6, g.i("swipes"))
            val pa = FloatArray(32); val wa = FloatArray(24)
            for (k in 0 until np) {
                pa[k * 4] = r.left + (0.15f + 0.7f * g.hash(k, 1)) * r.width(); pa[k * 4 + 1] = r.top + (0.15f + 0.7f * g.hash(k, 2)) * r.height()
                pa[k * 4 + 2] = mn * (0.07f + 0.04f * g.hash(k, 3)) * g.p("size"); pa[k * 4 + 3] = g.hash(k, 4) * Math.PI.toFloat()
            }
            for (k in 0 until nw) {
                wa[k * 4] = r.left + g.hash(k, 5) * r.width(); wa[k * 4 + 1] = r.bottom + mn * (0.2f + 0.6f * g.hash(k, 6))
                wa[k * 4 + 2] = mn * (0.5f + 0.4f * g.hash(k, 7)); wa[k * 4 + 3] = -Math.PI.toFloat() * (0.3f + 0.4f * g.hash(k, 8))
            }
            setFloatUniform("prints", pa); setFloatUniform("swipes", wa)
            val lp = if (g.sp == 0) 0.5f else g.fr(g.n * g.t)
            color4("SC", g.col("color")); f4("A", g.amt, mn * 0.06f, max(2f, g.u * 0.006f * g.p("ridge")), g.lerp(r.left - r.width() * 0.3f, r.right + r.width() * 0.3f, lp))
            f4("B", r.width() * 0.2f, np.toFloat(), nw.toFloat(), max(4, g.w / 24).toFloat())
        },
    )

    private const val TAU_F = 6.2831855f
}
