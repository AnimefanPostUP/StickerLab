package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** What the batch 5 stylize shaders share (the same helpers as in `ext/Batch5AFx.kt`). */
internal const val H5 = """
uniform float4 D;
uniform float4 E;
float el5() { return max(8.0, max(bnd.z - bnd.x, bnd.w - bnd.y)); }
float cl(float v) { return clamp(v, 0.0, 1.0); }
// into the grid turned by the "turn" setting, and back
float2 tn5(float2 q) { return float2(q.x * E.x + q.y * E.y, q.y * E.x - q.x * E.y); }
float2 bk5(float2 q) { return float2(q.x * E.x - q.y * E.y, q.x * E.y + q.y * E.x); }
half4 mx(float4 s, float4 c) {
    float4 m = mix(float4(s.rgb * s.a, s.a), float4(clamp(c.rgb, 0.0, 1.0) * c.a, c.a), clamp(amt, 0.0, 1.0));
    return half4(m);
}
float4 smp5(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= wh.x || y >= wh.y) return float4(0.0);
    return smp(x, y);
}
float4 av5(float x, float y, float r) {
    float3 sc = float3(0.0); float sa = 0.0;
    for (int k = 0; k < 5; k++) {
        float ox = k == 1 ? -r : (k == 2 ? r : 0.0);
        float oy = k == 3 ? -r : (k == 4 ? r : 0.0);
        float4 v = smp5(x + ox, y + oy);
        sc += v.rgb * v.a; sa += v.a;
    }
    if (sa <= 0.01) return float4(0.0);
    return float4(sc / sa, sa / 5.0);
}
float4 ov(float4 under, float3 c, float a) {
    float ta = clamp(a, 0.0, 1.0);
    if (ta <= 0.0) return under;
    float oa = ta + under.a * (1.0 - ta);
    float wt = ta / oa;
    return float4(clamp(c, 0.0, 1.0) * wt + under.rgb * (1.0 - wt), oa);
}
bool pipAt(float n, float gx, float gy) {
    if (gx == 0.0 && gy == 0.0) return mod(n, 2.0) > 0.5;
    if (gx == gy) return n >= 2.0;
    if (gx == -gy) return n >= 4.0;
    if (gy == 0.0) return n == 6.0;
    return false;
}
float pips(float n, float px, float py, float r, float aa) {
    float gx = clamp(floor(px / 0.52 + 0.5), -1.0, 1.0); float gy = clamp(floor(py / 0.52 + 0.5), -1.0, 1.0);
    if (!pipAt(n, gx, gy)) return 0.0;
    return cl((r - length(float2(px - gx * 0.52, py - gy * 0.52))) * aa + 0.5);
}
float box5(float qx, float qy, float round) {
    return length(float2(max(qx, 0.0), max(qy, 0.0))) + min(max(qx, qy), 0.0) - round;
}
"""

/** A batch 5 pass port with the shared helpers and the extra settings ([d5]) in D and E. */
internal fun port5(body: String, decl: String = "", set: android.graphics.RuntimeShader.(Gx) -> Unit) = Port(body, H5 + decl) { g ->
    val v = g.d5()
    f4("D", v[0], v[1], v[2], v[3]); f4("E", v[4], v[5])
    set(g)
}

private fun Gx.kBeat() = if (sp == 0) 0 else step(n * 4)

/** Batch 5: ports of the first ten stylize passes. */
object GpuBatch5_Stylize {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.DOT_TRAILS to DistPort(port5("""
    float4 s = here(p);
    bool inside = a8(s) >= 128.0;
    float d = inside ? distIn(x, y) : distOut(x, y);
    float gap = A.x; float el = el5();
    float k = floor(d / gap);
    float4 o = inside ? ov(s, float3(0.12, 0.06, 0.05), D.z * s.a) : s;
    if (inside || k < A.y) {
        float dk = (k + 0.5) * gap;
        float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
        float ln = max(6.0, floor(T * max(gap, inside ? el * 0.4 - dk : el * 0.4 + dk) / gap + 0.5));
        float an = turnsOf(dy, dx) * ln - sp * t * (mod(k, 2.0) < 0.5 ? 1.0 : -1.0);
        float da = (fract(an) - 0.5) * T * sqrt(dx * dx + dy * dy) / ln;
        float dd = D.y > 1.5 ? max(abs(da) * 0.95, abs(d - dk) * 2.2) : (D.y > 0.5 ? max(abs(da), abs(d - dk)) * 1.1 : sqrt(da * da + (d - dk) * (d - dk)));
        float rr = gap * (inside ? 0.43 : 0.4 * (1.0 - D.w * k / A.y)) * D.x;
        float cov = cl(rr - dd + 0.5);
        if (inside) o = ov(o, mix(s.rgb, float3(1.0), 0.12), cov * s.a);
        else { float4 dc = mod(k, 2.0) < 0.5 ? c1 : c2; o = ov(o, dc.rgb, cov * dc.a); }
    }
    return mx(s, o);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            f4("A", g.dotGap5(), g.i("rings").toFloat())
            color4("c1", g.col("first")); color4("c2", g.col("second"))
        }, outside = true, outline = true) { max(el5, dotGap5() * (i("rings") + 1)) },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.BYZANTINE_ICON to port5("""
    float4 s = here(p);
    float tile = A.x;
    float px = x + 0.5; float py = y + 0.5;
    float ix = floor((px - B.x) / tile); float iy = floor((py - B.z) / tile);
    float gx = fract((px - B.x) / tile); float gy = fract((py - B.z) / tile);
    float grout = min(gx, gy) < max(0.12, 0.8 / tile) ? 0.62 : 1.0;
    float4 o = float4(0.0);
    if (a8(s) >= 128.0) {
        float4 c = smp5(px, py);
        float qa = qid(c);
        if (qid(smp5(px + A.y, py)) != qa || qid(smp5(px, py + A.y)) != qa || qid(smp5(px - A.y, py)) != qa || qid(smp5(px, py - A.y)) != qa)
            o = float4(0.2, 0.07, 0.04, 1.0);
        else {
            float v = 0.93 + 0.07 * grout;
            o = float4((floor(c.rgb * 3.0 + 0.5) / 3.0 * float3(0.85, 0.78, 0.66) + float3(0.12, 0.08, 0.06)) * v, 1.0);
        }
    } else {
        float dx = abs(px - B.x);
        float edge = py < C.x ? B.y - length(float2(px - B.x, py - C.x)) : min(B.y - dx, B.w - py);
        if (D.z > 2.5) edge = 0.0;
        else if (D.z > 1.5) { float hv = (B.w - B.z) * 0.5; edge = (1.0 - length(float2(dx / B.y, (py - B.z - hv) / hv))) * min(B.y, hv); }
        else if (D.z > 0.5) edge = min(B.y - dx, min(py - B.z, B.w - py));
        if (edge > 0.0) {
            if (edge < max(2.5, tile * 1.5) * D.x)
                o = ghash(ix, iy, 4.0) > 0.7 ? float4(float3(0.95, 0.76, 0.3) * grout, 1.0) : float4(float3(0.5, 0.09, 0.07) * grout, 1.0);
            else {
                float ph = fract((ix + iy * 0.6) / 17.0 + ghash(ix, iy, 2.0) * 0.12 - sp * t);
                float gl = cl(1.0 - abs(ph - 0.5) * 6.0) * D.y;
                float v = (0.72 + 0.34 * ghash(ix, iy, 1.0)) * grout;
                o = float4(float3(0.84, 0.64, 0.2) * v + gl * float3(0.35, 0.33, 0.26), 1.0);
            }
        }
    }
    return mx(s, o);""", """
float qid(float4 v) {
    if (a8(v) < 128.0) return -1.0;
    return floor(lum(v.rgb) * 3.0 + 0.5) * 64.0 + floor(v.r * 2.0 + 0.5) * 16.0 + floor(v.g * 2.0 + 0.5) * 4.0 + floor(v.b * 2.0 + 0.5);
}
""") { g ->
            val hw = g.bounds.width() * 0.66f; val top = g.bounds.top - g.bounds.height() * 0.16f
            f4("A", g.cell5(3f, 0.015f, 0.035f), max(1f, g.el5 * 0.012f) * g.p("outline"))
            f4("B", g.bounds.centerX(), hw, top, g.bounds.bottom + g.bounds.height() * 0.1f)
            f4("C", top + hw)
        },
        EffectType.AZULEJO_TILES to port5("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float tl = A.x; float el = el5();
    float2 tq = tn5(float2(x + 0.5, y + 0.5) - ctr); float px = tq.x; float py = tq.y;
    float lx = fract(px / tl); float ly = fract(py / tl);
    float v = cl((1.0 - lum(s.rgb)) * 1.8 - 0.25);
    v = floor(v * D.y + 0.5) / D.y;
    float3 c = mix(white.rgb, inkc.rgb, v);
    float ax = min(lx, 1.0 - lx); float ay = min(ly, 1.0 - ly);
    float d = sqrt(ax * ax + ay * ay);
    float an = atan(ay, ax);
    float petal = 0.2 + 0.16 * abs(sin(an * 4.0));
    float dm = abs(lx - 0.5) + abs(ly - 0.5);
    float m = cl((0.09 - d) * tl + 0.5);
    m = max(m, cl((d - 0.14) * tl + 0.5) * cl((petal - d) * tl + 0.5));
    m = max(m, cl((0.022 - abs(d - 0.42)) * tl + 0.5));
    m = max(m, cl((0.02 - abs(dm - 0.13)) * tl + 0.5));
    if (D.x > 2.5) m = 0.0;
    else if (D.x > 1.5) m = max(cl((0.03 - abs(d - 0.5)) * tl + 0.5), max(cl((0.02 - abs(d - 0.36)) * tl + 0.5), cl((0.12 - d) * tl + 0.5)));
    else if (D.x > 0.5) m = max(cl((0.025 - abs(ax + ay - 0.3)) * tl + 0.5), cl((0.1 - dm) * tl + 0.5));
    c = mix(c, v > 0.55 ? float3(0.96, 0.96, 0.92) : inkc.rgb, m * (v > 0.8 ? 0.4 : 0.8));
    float gv = fract((px + py) / (el * 1.4) - sp * t) - 0.5;
    float glaze = cl(1.0 - abs(gv) * 7.0) * 0.35;
    float bev = min(lx, ly) < 0.07 ? 0.16 : (max(lx, ly) > 0.93 ? -0.14 : 0.0);
    float3 o = c + glaze + bev;
    if (min(ax, ay) * tl < max(0.6, tl * 0.02) * D.z) o = float3(0.62, 0.6, 0.55);
    return mx(s, float4(o, s.a));""", "uniform float4 inkc;\nuniform float4 white;\n") { g ->
            f4("A", g.cell5(9f, 0.14f, 0.16f))
            color4("inkc", g.col("ink")); color4("white", g.col("white"))
        },
        EffectType.STENCIL_LAYERS_POP to port5("""
    float4 s = here(p);
    float4 o = float4(0.0);
    for (int n = 0; n < 3; n++) {
        int k = 2 - n;
        float2 off = k == 0 ? A.xy : (k == 1 ? A.zw : B.xy);
        float sx = x + 0.5 - off.x; float sy = y + 0.5 - off.y;
        float4 v = smp5(sx, sy);
        if (a8(v) < 128.0) continue;
        if (k == 1 && (lum(v.rgb) > 0.66 + D.y || fract((sx + sy - ctr.x - ctr.y) / B.z) < D.x)) continue;
        if (k == 2 && (lum(v.rgb) > 0.38 + D.y || fract((sx - sy - ctr.x + ctr.y) / B.z) < D.x)) continue;
        o = k == 0 ? c0 : (k == 1 ? c1 : c2);
        break;
    }
    return mx(s, o);""", "uniform float4 c0;\nuniform float4 c1;\nuniform float4 c2;\n") { g ->
            val a = g.stencilOff5(0); val m = g.stencilOff5(1); val d = g.stencilOff5(2)
            f4("A", a.first, a.second, m.first, m.second)
            f4("B", d.first, d.second, max(5f, g.el5 * 0.17f))
            color4("c0", g.col("base")); color4("c1", g.col("mid")); color4("c2", g.col("dark"))
        },
        EffectType.WAX_RELIEF to port5("""
    float4 s = here(p);
    float px = x + 0.5; float py = y + 0.5;
    float dx = px - A.x; float dy = py - A.y; float rr = A.z;
    float d = sqrt(dx * dx + dy * dy);
    float ux = dx / max(d, 1e-3); float uy = dy / max(d, 1e-3);
    float edge = rr * (1.0 + 0.16 * D.x * (gnoise(ux * 2.6 + 7.0, uy * 2.6 + 7.0, 3.0) - 0.5) + 0.04 * D.x * gnoise(ux * 7.0 + 9.0, uy * 7.0 + 9.0, 5.0));
    float cov = cl(edge - d + 0.5);
    float4 o = float4(0.0);
    if (cov > 0.0) {
        float e = A.w;
        float nx = (hg(px - e, py) - hg(px + e, py)) * B.x * 0.5;
        float ny = (hg(px, py - e) - hg(px, py + e)) * B.x * 0.5;
        float lip = cl((d - edge + rr * 0.08) / (rr * 0.08));
        nx += ux * lip * 1.2; ny += uy * lip * 1.2;
        float l = sqrt(nx * nx + ny * ny + 1.0);
        float df = max(0.0, (nx * B.y + ny * B.z + 0.7) / l);
        float hx = B.y * 0.54; float hy = B.z * 0.54; float hz = 0.92;
        float sh = max(0.0, (nx * hx + ny * hy + hz) / (l * sqrt(hx * hx + hy * hy + hz * hz)));
        sh = pow(sh, 16.0);
        o = float4(wax.rgb * (0.32 + 0.95 * df) + sh * D.y, cov);
    }
    return mx(s, o);""", """
uniform float4 wax;
float vv(float x, float y) {
    float4 c = at(clamp(floor(x), 0.0, wh.x - 1.0), clamp(floor(y), 0.0, wh.y - 1.0));
    return (0.3 + 0.7 * lum(c.rgb)) * c.a;
}
float hg(float x, float y) {
    float dx = x - A.x; float dy = y - A.y;
    float q = sqrt(dx * dx + dy * dy) / A.z;
    float rim = cl(1.0 - (q - 0.87) * (q - 0.87) / 0.0121);
    float e = A.w;
    float pic = (vv(x, y) + vv(x - e, y) + vv(x + e, y) + vv(x, y - e) + vv(x, y + e)) * 0.2;
    return max(sqrt(rim) * D.z, q < 0.78 ? pic * 0.8 : 0.0);
}
""") { g ->
            val la = -2.3f + 0.8f * sin(TAU * g.sp * g.t)
            f4("A", g.bounds.centerX(), g.bounds.centerY(), g.el5 * (0.46f + 0.2f * g.p("size")), max(1f, g.el5 * 0.014f))
            f4("B", 1f + 3.5f * g.p("depth"), cos(la) * 0.714f, sin(la) * 0.714f)
            color4("wax", g.col("wax"))
        },
        EffectType.ZENTANGLE_FILL to port5("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float cs = A.x; float e = A.y; float k = A.z;
    float px = x + 0.5 + (gnoise(x / cs, y / cs, 20.0 + k) - 0.5) * cs * 0.3;
    float py = y + 0.5 + (gnoise(x / cs, y / cs, 60.0 + k) - 0.5) * cs * 0.3;
    float r = rid(smp5(px, py));
    bool edge = rid(smp5(px - e, py)) != r || rid(smp5(px + e, py)) != r || rid(smp5(px, py - e)) != r || rid(smp5(px, py + e)) != r;
    float qx = (px - ctr.x) / cs; float qy = (py - ctr.y) / cs;
    float kind = floor(ghash(r, 3.0, 1.0) * 6.0);
    if (D.x > 0.5) kind = D.x - 1.0;
    float ink = 0.0;
    if (edge) ink = 1.0;
    else if (kind == 0.0) ink = cl((0.2 + D.y - abs(fract(qx + qy) - 0.5)) * cs * 0.7 + 0.5);
    else if (kind == 1.0) ink = cl((0.11 + D.y - min(abs(fract(qx) - 0.5), abs(fract(qy) - 0.5))) * cs + 0.5);
    else if (kind == 2.0) {
        float a = fract(qx / 1.8) - 0.5; float bq = fract(qy / 1.8) - 0.5;
        ink = cl((0.22 + D.y - abs(fract(sqrt(a * a + bq * bq) * 4.5) - 0.5)) * cs * 0.4 + 0.5);
    } else if (kind == 3.0) {
        float row = floor(qy);
        float a = fract(qx + row * 0.5) - 0.5; float bq = fract(qy) - 0.5;
        ink = cl((0.3 + D.y - sqrt(a * a + bq * bq)) * cs + 0.5);
    } else if (kind == 4.0) ink = cl((0.19 + D.y - abs(fract(qy + 0.35 * sin(qx * PI)) - 0.5)) * cs + 0.5);
    else {
        float row = floor(qy);
        float a = fract((qx + row * 0.75) / 1.5) - 0.5; float bq = fract(qy);
        float d = sqrt(a * a * 2.25 + (1.0 - bq) * (1.0 - bq));
        ink = cl((0.2 + D.y - abs(fract(d * 2.4) - 0.5)) * cs * 0.6 + 0.5);
    }
    float tone = lum(s.rgb) < 0.3 ? 0.25 : 0.0;
    float v = mix(0.96 - tone, 0.06, ink);
    return mx(s, float4(v, v, v * 0.96, s.a));""", """
float rid(float4 v) {
    if (a8(v) < 128.0) return -1.0;
    return floor(v.r * 2.0 + 0.5) * 9.0 + floor(v.g * 2.0 + 0.5) * 3.0 + floor(v.b * 2.0 + 0.5);
}
""") { g ->
            f4("A", g.cell5(4f, 0.03f, 0.06f), max(0.9f, g.el5 * 0.009f) * g.p("outline"), if (g.sp == 0) 0f else g.kBeat().toFloat())
        },
        EffectType.FLIPBOOK_PENCIL to port5("""
    float4 s0 = here(p);
    float wob = A.x; float r = A.y; float gs = A.z; float hs = A.w;
    float4 o = float4(0.0);
    for (int n = 0; n < 3; n++) {
        int j = 2 - n;
        float3 pose = j == 0 ? B.xyz : (j == 1 ? C.xyz : pose2.xyz);
        float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
        float px = ctr.x + dx * pose.x + dy * pose.y + (gnoise(x / gs, y / gs, 30.0 + pose.z) - 0.5) * wob * 2.0;
        float py = ctr.y - dx * pose.y + dy * pose.x + (gnoise(x / gs, y / gs, 70.0 + pose.z) - 0.5) * wob * 2.0;
        float e = abs(pv(px + r, py) - pv(px - r, py)) + abs(pv(px, py + r) - pv(px, py - r));
        float ln = cl(e * 2.4 * D.z);
        if (j == 0) {
            float4 s = smp5(px, py);
            if (s.a > 0.0) {
                float hatch = fract((px - py) / hs) < D.y ? cl(0.75 - lum(s.rgb)) : 0.0;
                float tone = 1.0 - (1.0 - lum(s.rgb)) * 0.18;
                o = ov(o, pap.rgb * tone, s.a);
                o = ov(o, float3(0.2, 0.2, 0.24), hatch * s.a);
            }
            o = ov(o, float3(0.13, 0.13, 0.17), ln);
        } else o = ov(o, float3(j == 1 ? 0.25 : 0.3, 0.45, j == 1 ? 0.85 : 0.75), ln * (j == 1 ? 0.75 : 0.5) * D.x);
    }
    return mx(s0, o);""", """
uniform float4 pap;
uniform float4 pose2;
float pv(float x, float y) { float4 s = smp5(x, y); return lum(s.rgb) * s.a + 1.3 * (1.0 - s.a); }
""") { g ->
            val steps = g.n * 8; val k = if (g.sp == 0) 0 else g.step(steps)
            f4("A", g.p("wobble") * max(0.8f, g.el5 * 0.018f), max(0.8f, g.el5 * 0.007f), max(3f, g.el5 * 0.07f), max(3f, g.el5 * 0.035f))
            fun pose(j: Int, name: String) {
                val a = g.flipAngle5(k - j)
                f4(name, cos(a), sin(a), (((k - j) % steps + steps) % steps).toFloat())
            }
            pose(0, "B"); pose(1, "C"); pose(2, "pose2")
            color4("pap", g.col("paper"))
        },
        EffectType.LASER_CUT_LAYERS to port5("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float lv = A.x; float lx = A.y; float ly = A.z; float e = A.w; float gs = B.x;
    float px = x + 0.5; float py = y + 0.5;
    float m = max(0.0, lvl(px, py));
    float wob = gnoise(px / (gs * 5.0), py / (gs * 2.0), 4.0) * 5.0;
    float grain = sin(((py - ctr.y) / gs + wob + m * 2.7) * 2.4) * 0.07 + (gnoise(px / (gs * 9.0), py / (gs * 0.5), 9.0) - 0.5) * 0.14;
    float3 c = mix(lo.rgb, hi.rgb, m / (lv - 1.0));
    float v = 1.0 + grain * D.x;
    if (lvl(px + lx, py + ly) > m || lvl(px + lx * 2.0, py + ly * 2.0) > m + 1.0) v *= D.y;
    bool burnt = lvl(px - e, py) < m || lvl(px + e, py) < m || lvl(px, py - e) < m || lvl(px, py + e) < m;
    if (burnt) c = burn.rgb;
    else if (lvl(px - lx * 0.6, py - ly * 0.6) > m) v *= 0.8;
    return mx(s, float4(c * v, s.a));""", """
uniform float4 lo;
uniform float4 hi;
uniform float4 burn;
float lvl(float x, float y) {
    float4 s = smp5(x, y);
    return a8(s) < 128.0 ? -1.0 : clamp(floor(lum(s.rgb) * A.x), 0.0, A.x - 1.0);
}
""") { g ->
            val off = max(1.2f, g.el5 * (0.008f + 0.03f * g.p("size"))); val la = -2.2f + 0.9f * sin(TAU * g.sp * g.t)
            f4("A", g.i("levels").toFloat(), cos(la) * off, sin(la) * off, max(0.9f, g.el5 * 0.008f) * g.p("burnW"))
            f4("B", max(2f, g.el5 * 0.022f))
            color4("lo", g.col("low")); color4("hi", g.col("high")); color4("burn", g.col("burn"))
        },
        EffectType.STICKY_NOTE_WALL to port5("""
    float4 s = here(p);
    float c = A.x; float fl = A.y;
    float4 o = float4(0.0);
    float px = x + 0.5 - ctr.x; float py = y + 0.5 - ctr.y;
    float ix = floor(px / c); float iy = floor(py / c);
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float ax = ix + float(i); float ay = iy + float(j);
        float mxc = (ax + 0.5 + (ghash(ax, ay, 1.0) - 0.5) * 0.2) * c;
        float myc = (ay + 0.5 + (ghash(ax, ay, 2.0) - 0.5) * 0.2) * c;
        float4 av = av5(ctr.x + (ax + 0.5) * c, ctr.y + (ay + 0.5) * c, c * 0.3);
        if (a8(av) < 70.0) continue;
        float f = max(0.0, sin(T * (sp * t + ghash(ax, ay, 3.0)))) * fl;
        float an = (ghash(ax, ay, 4.0) - 0.5) * 0.3 * D.y;
        float ca = cos(an); float sa = sin(an);
        float dx = px - mxc; float dy = py - myc;
        float lu = (dx * ca + dy * sa) / c; float lw2 = (-dx * sa + dy * ca) / c;
        float hf = D.z;
        float vr = cl((lw2 + hf) / (2.0 * hf));
        float hb = hf - 0.2 * f;
        float hwd = hf * (1.0 + 0.14 * f * vr * vr);
        float inside = cl((hwd - abs(lu)) * c + 0.5) * cl((lw2 + hf) * c + 0.5) * cl((hb - lw2) * c + 0.5);
        float su = lu - 0.06; float sw = lw2 - 0.06 - 0.14 * f;
        float shadow = cl((hf - abs(su)) * c * 0.4 + 0.5) * cl((hf - abs(sw)) * c * 0.4 + 0.5);
        o = ov(o, float3(0.0), shadow * 0.32);
        if (inside > 0.0) {
            float3 n0 = mix(sat(av.rgb, 1.25), hsv2rgb(floor(ghash(ax, ay, 5.0) * 5.0) / 5.0 + 0.14, 0.5, 1.0), D.x);
            float v = lw2 < -0.36 ? 0.9 : 1.0;
            v += f * cl((vr - 0.5) * 2.0) * 0.3 - (vr - 0.5) * 0.1;
            o = ov(o, (n0 * 0.88 + float3(0.12, 0.11, 0.07)) * v, inside);
        }
    }
    return mx(s, o);""") { g ->
            f4("A", g.cell5(6f, 0.08f, 0.1f), g.p("flutter"))
        },
        EffectType.DOMINO_PORTRAIT to port5("""
    float4 s = here(p);
    float c = A.x; bool ivory = A.y > 0.5;
    bool flat5 = D.y > 0.5;
    float px = flat5 ? y + 0.5 - ctr.y : x + 0.5 - ctr.x; float py = flat5 ? x + 0.5 - ctr.x : y + 0.5 - ctr.y;
    float ix = floor(px / c);
    float off = mod(ix, 2.0) < 0.5 ? 0.0 : c;
    float iy = floor((py + off) / (2.0 * c));
    float mxc = (ix + 0.5) * c; float myc = (iy * 2.0 + 1.0) * c - off;
    bool top = py < myc;
    float2 ha = float2(mxc, myc + (top ? -c * 0.5 : c * 0.5)); float2 hw = float2(mxc, myc);
    if (flat5) { ha = ha.yx; hw = hw.yx; }
    float4 av = av5(ctr.x + ha.x, ctr.y + ha.y, c * 0.3);
    float4 whole = av5(ctr.x + hw.x, ctr.y + hw.y, c * 0.5);
    float4 o = float4(0.0);
    if (a8(whole) >= 80.0) {
        float ph = fract(sp * t - ix * 0.07) - 0.5;
        float tip = sp == 0.0 ? 0.0 : cl(1.0 - abs(ph) * 5.0);
        float lu = (px - mxc) / (c * 0.5) / (1.0 - 0.4 * tip); float lv = (py - myc) / (c * 0.5);
        float d = box5(abs(lu) - 0.74, abs(lv) - 1.74, 0.18);
        float cov = cl(-d * c * 0.5 + 0.5);
        float3 gap = float3(0.2, 0.16, 0.14);
        o = float4(gap, 1.0);
        if (cov > 0.0) {
            float base = ivory ? 0.93 : 0.1;
            float dotv = ivory ? 0.08 : 0.95;
            bool empty = a8(av) < 80.0;
            float lm = empty ? 1.0 : lum(av.rgb);
            float pn = clamp(floor(cl(((ivory ? 1.0 - lm : lm) - 0.5) * 1.6 + 0.5) * 6.0 + 0.5), 0.0, 6.0);
            if (empty) pn = ivory ? 0.0 : 6.0;
            float v = base + (lu + lv * 0.5 < -0.4 ? 0.08 : 0.0) + tip * 0.25;
            float bar = cl((0.07 - abs(lv)) * c * 0.5 + 0.5) * cl((0.7 - abs(lu)) * c * 0.5 + 0.5);
            v = mix(v, ivory ? 0.45 : 0.6, bar);
            v = mix(v, dotv, pips(pn, lu, top ? lv + 0.95 : lv - 0.95, 0.27 * D.z, c * 0.5));
            o = float4(mix(gap, v * mix(float3(1.0, 1.0, 0.95), whole.rgb, D.x), cov), 1.0);
        }
    }
    return mx(s, o);""") { g ->
            f4("A", g.cell5(5f, 0.09f, 0.08f), b(g.i("style") == 1))
        },
    )
}
