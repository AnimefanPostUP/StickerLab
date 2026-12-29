package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max
import kotlin.math.sin

/** Batch 5: ports of the other stylize passes. */
object GpuBatch5_Stylize2 {
    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.DICE_MOSAIC to port5("""
    float4 s = here(p);
    float c = A.x; float tint = A.y; float beat = A.z;
    float px = x + 0.5 - ctr.x; float py = y + 0.5 - ctr.y;
    float ix = floor(px / c); float iy = floor(py / c);
    float4 av = av5(ctr.x + (ix + 0.5) * c, ctr.y + (iy + 0.5) * c, c * 0.3);
    float4 o = float4(0.0);
    if (a8(av) >= 80.0) {
        bool roll = sp != 0.0 && ghash(ix * 57.0 + iy, beat, 5.0) < D.x;
        float pn = 1.0 + clamp(floor((1.0 - lum(av.rgb)) * 5.0 + 0.5), 0.0, 5.0);
        float an = 0.0; float sc = 0.47 * D.y;
        if (roll) {
            pn = 1.0 + clamp(floor(ghash(ix * 57.0 + iy, beat, 9.0) * 6.0), 0.0, 5.0);
            an = (ghash(ix * 57.0 + iy, beat, 11.0) - 0.5) * 1.3; sc = 0.41 * D.y;
        }
        float ca = cos(an); float sa = sin(an);
        float dx = px - (ix + 0.5) * c; float dy = py - (iy + 0.5) * c;
        float lu = (dx * ca + dy * sa) / (c * sc); float lv = (-dx * sa + dy * ca) / (c * sc);
        float d = box5(abs(lu) - 0.72, abs(lv) - 0.72, 0.26);
        float cov = cl(-d * c * sc + 0.5);
        float3 gap = av.rgb * float3(0.22, 0.22, 0.25);
        float3 r = o.rgb;
        r = gap;
        if (cov > 0.0) {
            float bev = lu + lv < -1.05 ? 0.22 : (lu + lv > 1.05 ? -0.25 : 0.0);
            float3 face = clamp(mix(float3(0.96, 0.95, 0.9), av.rgb, tint) + bev, 0.0, 1.0);
            float dotv = lum(face) > 0.5 ? 0.08 : 0.98;
            face = mix(face, float3(dotv), pips(pn, lu, lv, 0.21 * D.z, c * sc));
            r = mix(gap, face, cov);
        }
        o = float4(r, 1.0);
    }
    return mx(s, o);""") { g ->
            f4("A", g.cell5(6f, 0.08f, 0.08f), g.p("tint"), (if (g.sp == 0) 0 else g.step(g.n * 4)).toFloat())
        },
        EffectType.ORIGAMI_FACETS to port5("""
    float4 s = here(p);
    float c = A.x; float fold = A.y;
    float2 tq = tn5(float2(x + 0.5, y + 0.5) - ctr); float px = tq.x; float py = tq.y;
    float v = py / (c * 0.866); float uu = px / c - v * 0.5;
    float i = floor(uu); float j = floor(v);
    float a = uu - i; float bq = v - j;
    bool up = a + bq > 1.0;
    float gu = i + (up ? 0.6667 : 0.3333); float gv = j + (up ? 0.6667 : 0.3333);
    float2 mc = ctr + bk5(float2((gu + gv * 0.5) * c, gv * c * 0.866));
    float4 av = av5(mc.x, mc.y, c * 0.15);
    float4 o = float4(0.0);
    if (a8(av) >= 100.0) {
        float b0 = up ? 1.0 - bq : a; float b1 = up ? 1.0 - a : bq; float b2 = up ? a + bq - 1.0 : 1.0 - a - bq;
        float na = ghash(i, j, up ? 2.0 : 1.0) * T;
        float lit = cos(na - A.z);
        float k = 1.0 + lit * 0.42 * fold + (b0 - b1) * 0.3 * fold;
        float m = min(b0, min(b1, b2));
        float ln = cl((0.9 * D.y - m * c * 0.866) + 0.3);
        k += ln * (lit > 0.0 ? 0.3 : -0.25) * (0.4 + 0.6 * fold) * D.x;
        o = float4(av.rgb * k + 0.03, 1.0);
    }
    return mx(s, o);""") { g ->
            f4("A", g.cell5(6f, 0.1f, 0.14f), g.p("fold"), -2.2f + TAU * g.sp * g.t)
        },
        EffectType.RIBBON_WEAVE to port5("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float c = A.x; float el = el5();
    float gap = D.x; float far = D.w;
    float2 tq = tn5(float2(x + 0.5, y + 0.5) - ctr); float px = tq.x; float py = tq.y;
    float i = floor(px / c); float j = floor(py / c);
    float a = fract(px / c); float bq = fract(py / c);
    bool hIn = bq > gap && bq < far; bool vIn = a > gap && a < far;
    bool hOver = D.y > 1.5 ? mod(floor(i / 2.0) + floor(j / 2.0), 2.0) < 0.5 : (D.y > 0.5 ? mod(i + j, 4.0) < 1.5 : mod(i + j, 2.0) < 0.5);
    if (!hIn && !vIn) return mx(s, float4(s.rgb * 0.15, s.a));
    bool horiz = (hIn && vIn) ? hOver : hIn;
    float2 mc = ctr + bk5(horiz ? float2(px, (j + 0.5) * c) : float2((i + 0.5) * c, py));
    float4 cc = smp5(mc.x, mc.y);
    if (a8(cc) < 128.0) cc = s;
    float cross5 = horiz ? (bq - gap) / (far - gap) : (a - gap) / (far - gap);
    float along = horiz ? a : bq;
    bool top = horiz ? hOver : !hOver;
    float k = 0.66 + 0.46 * sin(PI * cl(cross5));
    k *= top ? 1.0 + 0.12 * sin(PI * along) : 0.55 + 0.45 * cl(min(along, 1.0 - along) * -2.0 + 1.0);
    float q = fract((horiz ? px + py * 0.4 : py - px * 0.4) / (el * 0.8) - sp * t) - 0.5;
    float sheen = cl(1.0 - abs(q) * 5.0) * cl(1.0 - abs(cross5 - 0.35) * 2.2) * D.z;
    return mx(s, float4(cc.rgb * k + sheen, s.a));""") { g ->
            f4("A", g.cell5(5f, 0.07f, 0.1f))
        },
        EffectType.WIREFRAME_MESH to port5("""
    float4 s = here(p);
    float c = A.x;
    float px = x + 0.5; float py = y + 0.5;
    float4 av = av5(px, py, c * 0.8);
    float l = lum(av.rgb) * av.a;
    float qy = py + (l - 0.3) * A.y;
    float on = smp5(px, qy).a;
    float4 o = float4(0.0);
    if (on > 0.0) {
        float v = (qy - ctr.y) / (c * 0.866); float uu = (px - ctr.x) / c - (D.x > 0.5 && D.x < 1.5 ? 0.0 : v * 0.5);
        float d0 = abs(fract(v + 0.5) - 0.5); float d1 = abs(fract(uu + 0.5) - 0.5); float d2 = abs(fract(uu + v + 0.5) - 0.5);
        if (D.x > 1.5) d1 = 0.5;
        if (D.x > 0.5) d2 = min(0.5, d0 + d1);
        float d = min(d0, min(d1, d2)) * c * 0.866;
        float node = cl(1.0 - (d0 + d1 + d2) * 2.6);
        float wave = cl(1.0 - abs(fract(v * 0.11 - sp * t) - 0.5) * 5.0);
        float glow = cl(cl(A.z - d + 0.6) + D.z * cl(1.0 - d / (c * 0.28)) + node) * (0.55 + 0.45 * l + 0.5 * wave);
        float hot = cl(glow - 0.9);
        float3 tc = mix(lc.rgb, av.rgb, D.y);
        o = float4(float3(0.02, 0.03, 0.09) + tc * glow * (0.3 + 0.95 * l) + hot * l, on);
    }
    return mx(s, o);""", "uniform float4 lc;\n") { g ->
            val c = g.cell5(5f, 0.055f, 0.08f)
            f4("A", c, g.p("bend") * c * 1.7f * (0.75f + 0.25f * sin(TAU * g.sp * g.t)), max(0.55f, c * 0.045f) * g.p("thick"))
            color4("lc", g.col("line"))
        },
        EffectType.CONTOUR_CARDS to port5("""
    float4 s0 = here(p);
    float lv = A.x; float d = A.y;
    float px = x + 0.5; float py = y + 0.5;
    float k = -1.0;
    for (int n = 0; n < 7; n++) {
        float q = lv - 1.0 - float(n);
        if (q < 0.0) break;
        float lf = lift(q);
        if (card(px + lf * 0.6, py + lf, q)) { k = q; break; }
    }
    bool shadow = false;
    for (int n = 1; n < 7; n++) {
        float j = float(n);
        if (j >= lv) break;
        if (j <= k) continue;
        float lf = lift(j);
        if (card(px + lf * 0.6 - d, py + lf - d * 1.4, j)) { shadow = true; break; }
    }
    float4 o = float4(0.0);
    if (k < 0.0) {
        if (card(px - d, py - d * 1.4, 0.0)) o = float4(0.0, 0.0, 0.0, D.x * 90.0 / 255.0);
    } else {
        float lf = lift(k);
        float sx = px + lf * 0.6; float sy = py + lf;
        float4 s = smp5(sx, sy);
        float tone = (k + 0.5) / lv;
        float base = k == 0.0 ? min(lum(s.rgb), tone) : tone;
        float f = base / max(lum(s.rgb), 0.08);
        float qn = max(2.0, lv - 1.0);
        float3 c = floor(clamp(s.rgb * f, 0.0, 1.0) * qn + 0.5) / qn * 0.9 + 0.07;
        if (k > 0.0 && !card(sx - 1.2, sy - 1.2, k)) c += D.y;
        if (shadow) c *= (1.0 - float3(0.45, 0.45, 0.4) * D.x);
        o = float4(c, 1.0);
    }
    return mx(s0, o);""", """
float lift(float k) { return k * A.y * (1.0 + D.z * sin(T * (sp * t + k * 0.17))); }
bool card(float x, float y, float k) {
    float4 s = smp5(x, y);
    return a8(s) >= 128.0 && (k == 0.0 || lum(s.rgb) * A.x >= k);
}
""") { g ->
            f4("A", g.i("levels").toFloat(), max(1.2f, g.el5 * (0.012f + 0.038f * g.p("size"))))
        },
        EffectType.FRIDGE_MAGNETS to port5("""
    float4 s = here(p);
    float c = A.x;
    float px = x + 0.5 - ctr.x; float py = y + 0.5 - ctr.y;
    float ix = floor(px / c); float iy = floor(py / c);
    float4 av = av5(ctr.x + (ix + 0.5) * c, ctr.y + (iy + 0.5) * c, c * 0.3);
    float4 o = float4(0.0);
    if (a8(av) >= 60.0) {
        if (D.z > 0.5) o = float4(av.rgb * 0.55 + float3(0.34, 0.34, 0.36), av.a);
        float an = (ghash(ix, iy, 1.0) - 0.5) * 0.6 * D.w + 0.16 * sin(T * (sp * t + ghash(ix, iy, 2.0)));
        float ca = cos(an); float sa = sin(an); float hs = c * 0.36;
        float dx = px - (ix + 0.5) * c; float dy = py - (iy + 0.5) * c;
        float lu = (dx * ca + dy * sa) / hs; float lv = (-dx * sa + dy * ca) / hs;
        float kind = clamp(floor(ghash(ix, iy, 3.0) * 13.0), 0.0, 12.0);
        float th = 0.3 * D.y;
        float sh = cl((th - letter(kind, float2(lu - 0.16, lv - 0.22))) * hs * 0.5 + 0.5);
        o = ov(o, float3(0.1, 0.1, 0.18), sh * 0.4);
        float d = letter(kind, float2(lu, lv));
        float cov = cl((th - d) * hs + 0.5);
        if (cov > 0.0) {
            float3 pal = hsv2rgb(floor(ghash(ix, iy, 4.0) * 6.0) / 6.0 + 0.02, 0.85, 0.95);
            float3 hv = rgb2hsv(av.rgb);
            float3 pic = hsv2rgb(hv.x, cl(hv.y * 1.6), 0.05 + 1.1 * lum(av.rgb));
            float3 bc = mix(pic, pal, D.x);
            float k = 1.12 - 0.42 * (d / th) * (d / th);
            float gl = letter(kind, float2(lu + 0.09, lv + 0.11)) < th * 0.3 ? 0.28 : 0.0;
            o = ov(o, bc * k + gl, cov);
        }
    }
    return mx(s, o);""", """
float sg(float2 q, float ax, float ay, float bx, float by) {
    float2 a = float2(ax, ay); float2 v = float2(bx, by) - a;
    float h = clamp(dot(q - a, v) / max(dot(v, v), 1e-6), 0.0, 1.0);
    return length(q - a - v * h);
}
float letter(float k, float2 q) {
    if (k == 0.0) return min(sg(q, -0.65, 0.85, 0.0, -0.85), min(sg(q, 0.0, -0.85, 0.65, 0.85), sg(q, -0.35, 0.3, 0.35, 0.3)));
    if (k == 1.0) return min(min(sg(q, -0.45, -0.85, -0.45, 0.85), sg(q, -0.45, -0.85, 0.55, -0.85)), min(sg(q, -0.45, 0.0, 0.35, 0.0), sg(q, -0.45, 0.85, 0.55, 0.85)));
    if (k == 2.0) return min(sg(q, -0.55, -0.85, -0.55, 0.85), min(sg(q, 0.55, -0.85, 0.55, 0.85), sg(q, -0.55, 0.0, 0.55, 0.0)));
    if (k == 3.0) return min(sg(q, -0.4, -0.85, -0.4, 0.85), sg(q, -0.4, 0.85, 0.55, 0.85));
    if (k == 4.0) return min(sg(q, -0.65, -0.85, 0.65, -0.85), sg(q, 0.0, -0.85, 0.0, 0.85));
    if (k == 5.0) return min(sg(q, -0.6, -0.85, 0.6, 0.85), sg(q, 0.6, -0.85, -0.6, 0.85));
    if (k == 6.0) return min(sg(q, -0.55, -0.85, 0.55, -0.85), min(sg(q, 0.55, -0.85, -0.55, 0.85), sg(q, -0.55, 0.85, 0.55, 0.85)));
    if (k == 7.0) return min(sg(q, -0.55, 0.85, -0.55, -0.85), min(sg(q, -0.55, -0.85, 0.55, 0.85), sg(q, 0.55, 0.85, 0.55, -0.85)));
    if (k == 8.0) return min(sg(q, -0.45, -0.85, -0.45, 0.85), min(sg(q, -0.45, 0.15, 0.55, -0.85), sg(q, -0.1, -0.15, 0.55, 0.85)));
    if (k == 9.0) return abs(length(q) - 0.72);
    if (k == 10.0) return min(sg(q, -0.65, -0.85, 0.0, 0.85), sg(q, 0.0, 0.85, 0.65, -0.85));
    if (k == 11.0) return min(sg(q, -0.6, -0.85, 0.0, 0.0), min(sg(q, 0.6, -0.85, 0.0, 0.0), sg(q, 0.0, 0.0, 0.0, 0.85)));
    if (q.x > abs(q.y) * 0.9) return min(length(q - float2(0.5, -0.52)), length(q - float2(0.5, 0.52)));
    return abs(length(q) - 0.72);
}
""") { g ->
            f4("A", g.cell5(8f, 0.1f, 0.09f))
        },
        EffectType.STAMP_COLLAGE to port5("""
    float4 s0 = here(p);
    float c = A.x;
    float px = x + 0.5 - ctr.x; float py = y + 0.5 - ctr.y;
    float ix = floor(px / c); float iy = floor(py / c);
    float best = -1.0; float bu = 0.0; float bv = 0.0; float bx = 0.0; float by = 0.0; float shade = 0.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float ax = ix + float(i); float ay = iy + float(j);
        float mxc = (ax + 0.5 + (ghash(ax, ay, 1.0) - 0.5) * 0.3) * c;
        float myc = (ay + 0.5 + (ghash(ax, ay, 2.0) - 0.5) * 0.3) * c;
        float an = (ghash(ax, ay, 3.0) - 0.5) * 0.6 * D.x + 0.06 * sin(T * (sp * t + ghash(ax, ay, 4.0)));
        float ca = cos(an); float sa = sin(an);
        float dx = px - mxc; float dy = py - myc;
        float lu = (dx * ca + dy * sa) / c; float lv = (-dx * sa + dy * ca) / c;
        if (abs(lu) > 0.64 || abs(lv) > 0.74) continue;
        if (a8(av5(ctr.x + mxc, ctr.y + myc, c * 0.3)) < 90.0) continue;
        float pr = ghash(ax, ay, 5.0);
        bool inside = abs(lu) < 0.56 && abs(lv) < 0.66;
        if (inside) {
            float hu = (fract(lu / 0.16) - 0.5) * 0.16; float hv = (fract(lv / 0.165) - 0.5) * 0.165;
            float eu = 0.56 - abs(lu); float ev = 0.66 - abs(lv);
            if (eu * eu + hv * hv < 0.0025 || ev * ev + hu * hu < 0.0025) inside = false;
        }
        if (inside) { if (pr > best) { best = pr; bu = lu; bv = lv; bx = ax; by = ay; } }
        else if (lu > -0.5 && lv > -0.6 && lu < 0.63 && lv < 0.73) shade = max(shade, pr);
    }
    float4 o = float4(0.0);
    if (best >= 0.0) {
        float3 r = float3(0.96, 0.94, 0.88);
        if (abs(bu) < 0.43 && abs(bv) < 0.53) {
            float4 s = smp5(x + 0.5, y + 0.5);
                        float hue = floor(ghash(bx, by, 6.0) * 5.0) / 5.0 + 0.03;
            float3 ink = hsv2rgb(hue, 0.8, 0.45);
            r = (bv > 0.36 && bu > 0.14) ? mix(ink, r, 0.85) : mix(mix(float3(0.97, 0.93, 0.82), s.rgb, s.a), ink, D.z);
        }
        if (ghash(bx, by, 7.0) < D.y) {
            float rr = length(float2(bu - 0.3, bv + 0.38));
            if (abs(rr - 0.24) < 0.018 || abs(rr - 0.17) < 0.012) r = mix(r, float3(0.12, 0.1, 0.14), 0.7);
        }
        if (shade > best) r = mix(r, float3(0.0), 0.3);
        o = float4(r, 1.0);
    } else if (shade > 0.0) o = float4(0.0, 0.0, 0.0, 80.0 / 255.0);
    return mx(s0, o);""") { g ->
            f4("A", g.cell5(10f, 0.16f, 0.13f))
        },
        EffectType.RECORD_GROOVES to port5("""
    float4 s0 = here(p);
    float rr = A.x; float pitch = A.y; float ca = A.z; float sa = A.w;
    float dx = x + 0.5 - B.x; float dy = y + 0.5 - B.y;
    float d = sqrt(dx * dx + dy * dy);
    float cov = cl(rr - d + 0.5);
    float4 o = float4(0.0);
    if (cov > 0.0) {
        float lx = dx * ca + dy * sa; float ly = -dx * sa + dy * ca;
        float4 s = smp5(B.x + lx, B.y + ly);
        float al = s.a;
        float l = lum(s.rgb) * al;
        float g = fract(d / pitch);
        float wid = (0.25 + 0.65 * l) * D.x;
        float ridge = cl((wid * 0.5 - abs(g - 0.5)) * pitch + 0.5) * al;
        float3 c = float3(0.05, 0.05, 0.06) + ridge * s.rgb * 0.95;
        if (al < 0.5) c += g < 0.4 ? 0.07 : 0.0;
        float q = d / rr;
        if (q < D.z) {
            float mark = (ly < -rr * 0.06 && ly > -rr * 0.15 && abs(lx) < rr * 0.14) ? 0.45 : 0.0;
            c = label.rgb + mark;
        }
        if (q < 0.035) c = float3(0.85);
        float co = cos(atan(dy, dx) - B.z);
        float gloss = pow(co * co, 4.0) * (0.2 + 0.14 * cl(1.0 - abs(g - 0.3) * 4.0)) * D.y;
        c += gloss;
        if (q > 0.965) c += float3(0.14, 0.14, 0.15);
        o = float4(c, cov);
    }
    return mx(s0, o);""", "uniform float4 label;\n") { g ->
            val a = TAU * g.sp * g.t
            f4("A", g.el5 * g.p("big"), g.cell5(2.8f, 0.018f, 0.03f), kotlin.math.cos(a), sin(a))
            f4("B", g.bounds.centerX(), g.bounds.centerY(), -0.9f + 0.15f * sin(TAU * g.t))
            color4("label", g.col("label"))
        },
    )
}
