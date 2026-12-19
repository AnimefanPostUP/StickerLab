package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * GenFx11a.kt pass ports. Not ported: E_INK and INTERLACE (read the element at another loop time),
 * OSCILLOSCOPE (an edge map blurred, per pixel), FLOW_LINES (traced flow field of a blurred picture),
 * EMBROIDERY, STENCIL_SPRAY, SHRINK_WRAP, SILHOUETTE (distance transforms), PAPER_LAYERS (whole-picture
 * per-level averages), RELIGHT (bevel height map).
 */
internal object GpuPasses11 {
    private const val TWO_PI = 6.2831855f

    private const val BAYER = """
float q11b2(float a, float b) { return mod(2.0 * a + 3.0 * b, 4.0); }
float q11bayer(float x, float y) {
    return (4.0 * q11b2(mod(x, 2.0), mod(y, 2.0)) + q11b2(mod(floor(x / 2.0), 2.0), mod(floor(y / 2.0), 2.0)) + 0.5) / 16.0;
}
"""

    /** The fuse bead colors (GenFx11a's BEADS), straight rgb. */
    private val BEADS = intArrayOf(
        0xFFFFFF, 0x1C1C1C, 0x8A8D91, 0xD3D5D6, 0xE5262B, 0xB01E33, 0xFF7E1F, 0xFFD41F, 0xF9EAA0, 0x6CC24A, 0x1E7B3A, 0x39B6E8,
        0x1F4FB5, 0x0F2A63, 0x8E4DBF, 0xF58FC0, 0xE8457E, 0x8A5A33, 0xC99665, 0xF2C9A0, 0x57D5C2, 0xB9E25A, 0x5C3A1E, 0xF0A3A3,
    )

    val PORTS: Map<ModType, Port> = mapOf(
        ModType.RISOGRAPH to Port("""
    float4 s1 = smp(x + 0.5 - A.x, y + 0.5 - A.y); float4 s2 = smp(x + 0.5 - A.z, y + 0.5 - A.w);
    float al = max(s1.a, s2.a);
    if (al < 0.5 / 255.0) return half4(0);
    float w1 = clamp(0.5 + (s1.r - s1.b) * 0.9, 0.0, 1.0); float w2 = clamp(0.5 + (s2.r - s2.b) * 0.9, 0.0, 1.0);
    float ch1 = max(s1.r, max(s1.g, s1.b)) - min(s1.r, min(s1.g, s1.b));
    float ch2 = max(s2.r, max(s2.g, s2.b)) - min(s2.r, min(s2.g, s2.b));
    float d1 = s1.a * clamp((1.0 - lum(s1.rgb)) * (0.3 + 0.7 * w1) + ch1 * w1 * 0.6, 0.0, 1.0);
    float d2 = s2.a * clamp((1.0 - lum(s2.rgb)) * (0.3 + 0.7 * (1.0 - w2)) + ch2 * (1.0 - w2) * 0.6, 0.0, 1.0);
    float gx = floor(x / B.y); float gy = floor(y / B.y);
    float k1 = clamp((d1 * 1.2 + (ghash(gx, gy, 11.0 + B.z) - 0.5) * B.x * 0.7 - 0.05) * 2.5, 0.0, 1.0);
    float k2 = clamp((d2 * 1.2 + (ghash(gx, gy, 23.0 + B.z) - 0.5) * B.x * 0.7 - 0.05) * 2.5, 0.0, 1.0);
    float3 col = q11pap.rgb * (1.0 - k1 * (1.0 - q11c1.rgb)) * (1.0 - k2 * (1.0 - q11c2.rgb));
    return o4(col, al);""", "uniform float4 q11c1; uniform float4 q11c2; uniform float4 q11pap;\n") { g ->
            val off = (0.003f + g.p("offset") * 0.02f) * g.u
            val k = if (g.sp == 0) 0 else g.step(g.n)
            val a1 = TWO_PI * g.hash(k, 1); val a2 = TWO_PI * g.hash(k, 2)
            f4("A", cos(a1) * off, sin(a1) * off, cos(a2) * off, sin(a2) * off)
            f4("B", g.p("grain"), max(1f, g.u * 0.004f), k.toFloat())
            color4("q11c1", g.col("ink1")); color4("q11c2", g.col("ink2")); color4("q11pap", g.col("paper"))
        },
        ModType.PHOTOCOPY to Port("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float4 s = smp(ctr.x + dx * A.x - dy * A.y - A.z, ctr.y + dx * A.y + dy * A.x - A.w);
    if (none(s)) return half4(0);
    float v = clamp(0.5 + (lum(s.rgb) - 0.55) * B.x, 0.0, 1.0);
    float edge = max(1.0, min(bnd.z - bnd.x, bnd.w - bnd.y) * 0.18);
    float ed = min(min(x - bnd.x, bnd.z - x), min(y - bnd.y, bnd.w - y)) / edge;
    v *= 0.7 + 0.3 * clamp(ed, 0.0, 1.0);
    float gx = floor(x / B.z); float gy = floor(y / B.z);
    if (ghash(gx, gy, 31.0 + B.w) < B.y * 0.035) v *= 0.1;
    if (ghash(gx, 0.0, 41.0 + B.w) < B.y * 0.03) v *= 0.75;
    return o4(float3(v, v, v * 0.97), s.a);""") { g ->
            val k = if (g.sp == 0) 0 else g.step(g.n)
            val ang = (g.hash(k, 1) - 0.5f) * 0.025f * (0.3f + g.amt)
            val shx = (g.hash(k, 2) - 0.5f) * g.u * 0.01f * g.amt; val shy = (g.hash(k, 3) - 0.5f) * g.u * 0.01f * g.amt
            f4("A", cos(ang), sin(ang), shx, shy)
            f4("B", 1.6f + g.amt * 6f, g.p("toner"), max(1f, g.u * 0.003f), k.toFloat())
        },
        ModType.RECEIPT_PRINT to Port("""
    float4 c0 = here(p);
    if (none(c0)) return half4(0);
    float cs = A.x;
    float i = floor(x / cs); float j = floor(y / cs);
    float4 sc = smp((i + 0.5) * cs, (j + 0.5) * cs);
    float l = a8(sc) < 20.0 ? 1.0 : lum(sc.rgb);
    float nx = (x - ctr.x) / A.w;
    float shade = 1.0 - 0.08 * nx * nx;
    float3 col = mix(q11pap.rgb, float3(232.0, 228.0, 218.0) / 255.0, 1.0 - shade);
    if (y < A.z && l < q11bayer(mod(i, 4.0), mod(j, 4.0))) {
        float head = 1.0 - A.y * 0.7 * pow(ghash(i, 0.0, 5.0), 3.0);
        col = mix(q11pap.rgb, q11ink.rgb, (1.0 - A.y * 0.45) * head);
    }
    return o4(col, c0.a);""", BAYER + "uniform float4 q11ink; uniform float4 q11pap;\n") { g ->
            val cs = max(1, ((0.003f + g.p("size") * 0.012f) * g.u + 0.5f).toInt())
            val yp = if (g.sp == 0) 1e9f else g.bounds.top + g.cl(g.fr(g.n * g.t) * 1.35f) * g.bounds.height()
            f4("A", cs.toFloat(), g.p("fade"), yp, max(1f, g.bounds.width() / 2f))
            color4("q11ink", g.col("ink")); color4("q11pap", g.col("paper"))
        },
        ModType.CIRCLE_PACK to Port("""
    float lv = B.x; float gap = B.y;
    for (int l = 0; l < 4; l++) {
        if (float(l) >= lv) break;
        float s = l == 0 ? A.x : (l == 1 ? A.y : (l == 2 ? A.z : A.w));
        float gi = floor(x / s); float gj = floor(y / s);
        if (gi >= ceil(wh.x / s) || gj >= ceil(wh.y / s)) break;
        float4 g = blockAvg(gi * s, gj * s, s);
        bool last = float(l) > lv - 1.5;
        bool ev;
        if (last) { ev = a8(g) >= 128.0; }
        else {
            ev = a8(g) >= 235.0;
            if (ev) {
                float hs = max(1.0, floor(s / 2.0));
                float mn = 9.0; float mx = -9.0;
                for (int jj = 0; jj < 2; jj++) for (int ii = 0; ii < 2; ii++) {
                    float4 q = blockAvg((gi * 2.0 + float(ii)) * hs, (gj * 2.0 + float(jj)) * hs, hs);
                    if (a8(q) < 200.0) ev = false; else { mn = min(mn, lum(q.rgb)); mx = max(mx, lum(q.rgb)); }
                }
                if (mx - mn >= 0.1) ev = false;
            }
        }
        if (!ev) { if (last) break; else continue; }
        float br = B.z < 0.5 ? 1.0 : 0.92 + 0.08 * sin(T * (B.z * t + ghash(gi, gj, float(l))));
        float ccx = (gi + 0.5) * s + (ghash(gi, gj, float(l) + 7.0) - 0.5) * s * 0.12;
        float ccy = (gj + 0.5) * s + (ghash(gi, gj, float(l) + 9.0) - 0.5) * s * 0.12;
        float r = s * 0.5 * (1.0 - gap * 0.6) * br;
        float d = length(float2(x + 0.5 - ccx, y + 0.5 - ccy));
        if (d < r + 0.5) {
            float sh = 1.05 - 0.15 * ((x + 0.5 - ccx + y + 0.5 - ccy) / max(1.0, r) + 1.0) * 0.5;
            return o4(g.rgb * sh, clamp(r + 0.5 - d, 0.0, 1.0));
        }
        return half4(0);
    }
    return half4(0);""") { g ->
            val s0 = max(4, ((0.03f + g.p("size") * 0.12f) * g.u).toInt())
            val lv = g.i("levels").coerceIn(1, 4)
            f4("A", max(2, s0).toFloat(), max(2, s0 shr 1).toFloat(), max(2, s0 shr 2).toFloat(), max(2, s0 shr 3).toFloat())
            f4("B", lv.toFloat(), g.p("gap"), g.sp.toFloat())
        },
        ModType.RIDGELINES to Port("""
    float nl = A.x; float sp0 = A.y; float hh = A.z; float lw = A.w;
    float x0 = max(0.0, tr(bnd.x)); float x1 = min(wh.x, tr(bnd.z) + 1.0);
    float top = max(0.0, tr(bnd.y - hh)); float bot = min(wh.y, tr(bnd.w) + 1.0);
    if (x < x0 || x >= x1 || y < top || y >= bot) return half4(0);
    float4 acc = B.y > 0.5 ? float4(q11pc.rgb * q11pc.a, q11pc.a) : float4(0.0);
    float4 base = acc;
    float j0 = max(-1.0, ceil((y - bnd.y) / sp0 - B.x));
    for (int q = 0; q < 10; q++) {
        float j = j0 + float(q);
        if (j > nl) break;
        float yb = bnd.y + (j + B.x) * sp0;
        if (yb > bnd.w + 0.5) break;
        if (y > floor(yb)) continue;
        float yc = yb - hh * q11v(x + 0.5, yb, lw);
        float yn = yb - hh * q11v(x + 1.5, yb, lw);
        float hf = lw * 0.5 + abs(yn - yc) * 0.5;
        if (y < max(top, floor(yc - hf - 1.0))) continue;
        float d = abs(y + 0.5 - yc);
        float a = clamp(hf + 0.5 - d, 0.0, 1.0);
        float4 under = (y + 0.5 > yc) ? base : acc;
        float la = a * q11lc.a;
        acc = float4(q11lc.rgb * la, la) + under * (1.0 - la);
    }
    return half4(acc);""", """
uniform float4 q11lc; uniform float4 q11pc;
float q11v(float xv, float yb, float lw) {
    float s = 0.0;
    for (int k = -1; k <= 1; k++) { float4 c = smp(xv + float(k) * lw * 2.0, yb); s += c.a * (0.3 + 0.7 * lum(c.rgb)); }
    return s / 3.0;
}
""") { g ->
            val nl = g.i("lines"); val sp0 = g.bounds.height() / nl; val hh = g.amt * sp0 * 4f
            val lw = max(0.6f, (0.0015f + g.p("width") * 0.006f) * g.u)
            val off = if (g.sp == 0) 0f else g.fr(g.sp * g.t)
            f4("A", nl.toFloat(), sp0, hh, lw)
            f4("B", off, b(g.p("panel") > 0.5f))
            color4("q11lc", g.col("line")); color4("q11pc", g.col("panel"))
        },
        ModType.FUSE_BEADS to Port("""
    float s = A.x;
    float i = floor(x / s); float j = floor(y / s);
    float4 v = blockAvg(i * s, j * s, s);
    if (a8(v) < 128.0) return half4(0);
    if (A.y > 0.5) {
        float3 bc = v.rgb; float bd = 9.0;
        for (int k = 0; k < 24; k++) {
            float3 e = v.rgb - q11pal[k].rgb;
            float dd = e.r * e.r * 0.3 + e.g * e.g * 0.59 + e.b * e.b * 0.11;
            if (dd < bd) { bd = dd; bc = q11pal[k].rgb; }
        }
        v = float4(bc, v.a);
    }
    float dx = (x + 0.5) / s - i - 0.5; float dy = (y + 0.5) / s - j - 0.5;
    float pw = B.x; float ro = B.y; float ri = B.z;
    float d = pow(pow(abs(dx), pw) + pow(abs(dy), pw), 1.0 / pw);
    float dr = sqrt(dx * dx + dy * dy);
    if (d > ro || dr < ri) return half4(0);
    float q = clamp((dr - ri) / max(ro - ri, 1e-3), 0.0, 1.0);
    float bump = sin(PI * q);
    float hl = clamp(bump * 0.3 + (-dx - dy) * 0.9 * bump, 0.0, 1.0);
    float k = 0.78 + 0.3 * bump;
    float edge = clamp((ro - d) * s + 0.5, 0.0, 1.0);
    return o4(v.rgb * k + hl * 0.5, edge);""", "uniform float4 q11pal[24];\n") { g ->
            val s = max(3, ((0.015f + g.p("size") * 0.05f) * g.u).toInt()); val pal = g.p("palette") > 0.5f
            val pw = 2f + g.amt * 5f; val ro = 0.47f + g.amt * 0.06f; val ri = 0.18f * (1f - g.amt * 0.7f)
            val arr = FloatArray(96)
            for (k in BEADS.indices) {
                arr[k * 4] = ((BEADS[k] shr 16) and 0xFF) / 255f; arr[k * 4 + 1] = ((BEADS[k] shr 8) and 0xFF) / 255f
                arr[k * 4 + 2] = (BEADS[k] and 0xFF) / 255f; arr[k * 4 + 3] = 1f
            }
            setFloatUniform("q11pal", arr)
            f4("A", s.toFloat(), b(pal)); f4("B", pw, ro, ri)
        },
    )
}
