package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch8.rec
import com.subspace.stickerlab.anim.GpuBatch8.vals
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch8BFx.kt`. */
internal object GpuBatch8_B {
    /** Shared by the transition passes: premultiplying, over and dimming, as in the CPU helpers. */
    private const val TR = """
half4 pm(float4 c) { return o4(c.rgb, c.a); }
float4 b8over(float3 c, float a, float4 under) {
    float ta = clamp(a, 0.0, 1.0);
    if (ta <= 0.0) return under;
    float ua = under.a * (1.0 - ta);
    float oa = ta + ua;
    if (oa <= 0.0) return float4(0.0);
    return float4((clamp(c, 0.0, 1.0) * ta + under.rgb * ua) / oa, oa);
}
float2 b8way(float2 p, float way) {
    float2 q = p - A.zw;
    if (way > 0.5) q = float2(-q.x, q.y);
    if (way > 1.5) q = float2(p.x - A.z, A.w - p.y);
    if (way > 2.5) q = float2(p.y - A.w, p.x - A.z);
    if (way > 3.5) q = float2(A.w - p.y, p.x - A.z);
    if (way > 4.5) q = float2(p.y - A.w, A.z - p.x);
    return way < 0.5 ? p : A.zw + q;
}
// the transition's place for a pixel, and the picture at a place of the transition
float2 b8to(float x, float y) { return b8way(float2(x + 0.5, y + 0.5), C.w); }
float4 b8at(float x, float y) {
    float2 q = b8way(float2(x, y), C.w < 3.5 ? C.w : 9.0 - C.w);
    return smp(q.x, q.y);
}
float4 dim(float4 c, float k) { return float4(clamp(c.rgb * k, 0.0, 1.0), c.a); }
"""

    private fun tr(body: String, values: Gx.() -> FloatArray, colors: List<Pair<String, String>> = emptyList()) =
        Port(body, colors.joinToString("") { "uniform float4 ${it.first};\n" } + TR) { g ->
            vals(g.values())
            colors.forEach { color4(it.first, g.col(it.second)) }
        }

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.GOLD_LEAF to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float cover = A.w;
    float wx = px + (gnoise(px / (s * 0.45), py / (s * 0.45), 1.0) - 0.5) * s * 0.7;
    float wy = py + (gnoise(px / (s * 0.45), py / (s * 0.45), 2.0) - 0.5) * s * 0.7;
    float3 big = vor(wx, wy, s, 3.0);
    float edge = big.y; float id = big.z;
    bool crack = vor(wx, wy, max(4.0, s * 0.36), 7.0).y < 0.07 * C.x; float ew = 0.035 * C.x;
    float patchy = id * 0.7 + gnoise(px / (s * 1.3), py / (s * 1.3), 9.0) * 0.3;
    float l = lum(c.rgb);
    float3 o;
    if (patchy > 0.12 + cover * 0.88 || crack || edge < ew) {
        float q = (crack || edge < ew) ? 0.6 : 1.0;
        o = mix(c.rgb, float3(0.45, 0.13, 0.07), 0.55) * q * 0.8;
    } else {
        float wr = gnoise(px / (s * 0.2), py / (s * 0.2), 11.0);
        float band = max(0.0, 1.0 - abs(fract((px + py) / (el * 1.3) - ph) - 0.5) * 4.0);
        float tone = clamp(0.08 + 0.55 * wr + 0.35 * (id - 0.5) + 0.45 * l + band * 0.45 * C.y, 0.0, 1.0);
        float3 g0 = leaf0.rgb; float3 g1 = leaf1.rgb; float3 g2 = leaf2.rgb;
        o = tone < 0.5 ? mix(g0, g1, tone * 2.0) : mix(g1, g2, tone * 2.0 - 1.0);
    }
    return b8fin(c, o, 1.0);""", 0.1f, 0.22f, 8f, "cover", listOf("leaf0" to "dark", "leaf1" to "color", "leaf2" to "light"), more = { b8LeafX() }),

        EffectType.PORCELAIN to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float m = A.x; float el = A.y; float ph = A.z; float crackle = A.w;
    float cz = max(5.0, m * 0.4 * C.y);
    float l = lum(c.rgb);
    float rnd = 1.0 - 0.22 * min(1.0, (px * px + py * py) / (el * el * 0.3));
    float3 o = float3(0.95, 0.96, 0.98) * ((0.86 + 0.14 * l) * rnd);
    float brush = 0.7 + 0.6 * gnoise(px / (m * 0.2), py / (m * 0.2), 1.0);
    float paint = clamp((l - 0.62) / (0.2 - 0.62), 0.0, 1.0);
    paint = paint * paint * (3.0 - 2.0 * paint) * C.z;
    float row = floor(py / m + 0.5);
    float off = b8mod(row, 2.0) > 0.5 ? 0.5 : 0.0;
    float fx0 = (fract(px / m + off + 0.5) - 0.5) * m; float fy0 = (fract(py / m + 0.5) - 0.5) * m;
    float d = sqrt(fx0 * fx0 + fy0 * fy0);
    float a = turnsOf(fy0, fx0) * 5.0;
    float petal = m * 0.3 * (0.62 + 0.38 * abs(cos(a * PI)));
    if (C.x > 0.5) { if (C.x > 2.5 && min(abs(fract((px + py) / m) - 0.5), abs(fract((px - py) / m) - 0.5)) < 0.035) paint = max(paint, 0.85); }
    else if (d < petal && d > petal * 0.66) paint = max(paint, 0.9);
    else if (d < petal * 0.66 && d > m * 0.1) paint = max(paint, 0.3);
    else if (d < m * 0.065) paint = max(paint, 0.95);
    float stem = abs(py - (floor(py / m) + 0.5) * m - sin(px / m * T) * m * 0.13);
    if (stem < max(0.7, m * 0.028) && ((C.x > 1.5 && C.x < 2.5) || (C.x < 0.5 && d > petal + m * 0.05))) paint = max(paint, 0.75);
    o = mix(o, blue.rgb, clamp(paint * brush, 0.0, 1.0));
    if (vor(px, py, cz, 5.0).y < 0.05) o = mix(o, float3(0.42, 0.36, 0.28), crackle * 0.42);
    float band = max(0.0, 1.0 - abs(fract((px * 0.8 + py * 0.4) / (el * 1.4) - ph) - 0.5) * 6.0);
    float hx = px + el * 0.17; float hy = py + el * 0.2;
    float hq = clamp((sqrt(hx * hx + hy * hy * 2.2) / (el * 0.12) - 1.0) / (0.2 - 1.0), 0.0, 1.0);
    o += band * 0.3 + hq * hq * (3.0 - 2.0 * hq) * 0.7;
    return b8fin(c, o, 1.0);""", 0.2f, 0.22f, 12f, "crackle", listOf("blue" to "color"), more = { b8ChinaX() }),
    )

    val WARPS: Map<EffectType, Port> = mapOf(
        EffectType.DOLLY_REVEAL to Port("""
    if (A.x >= 0.999) return o;
    float sc = A.y;
    float vy = (y - B.w) / sc;
    float wide = sc * max(0.35, 1.0 + B.y * (vy / B.x));
    o.x = A.z + (x - C.x) / wide;
    o.y = A.w + vy;
    o.z = B.z;
    o.w = -(1.0 - sc) * C.y;
    return o;""") { g -> vals(g.b8DollyV()) },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.DEBOSSED_LEATHER to Port("""
    float4 s = here(p);
    if (s.a < 0.5 / 255.0) return half4(0);
    float qx = x + 0.5; float qy = y + 0.5;
    float2 l = A.xy; float r = A.z; float k = A.w; float el = C.x;
    float bx = (bnd.x + bnd.z) * 0.5; float by = (bnd.y + bnd.w) * 0.5;
    float pore = max(2.5, el * 0.028 * C.z);
    float d = depth(qx, qy);
    float diff = depth(qx + l.x * r, qy + l.y * r) - depth(qx - l.x * r, qy - l.y * r);
    float3 vv = vor(qx - bx, qy - by, pore, 4.0);
    float grain = (vv.y < 0.12 ? -0.07 : 0.025) + (vv.z - 0.5) * 0.07 + (gnoise((qx - bx) / (el * 0.2), (qy - by) / (el * 0.2), 5.0) - 0.5) * 0.18;
    float edge = mix(1.0, 0.4 + 0.6 * sm(0.5, 0.92, inset(qx, qy)), C.w);
    float m = edge * (1.0 - 0.3 * d) * (0.92 + 0.22 * lum(s.rgb));
    float add = diff * 0.85 * C.y + grain;
    float3 o = clamp(hide.rgb * m + float3(add, add * 0.85, add * 0.7), 0.0, 1.0);
    return o4(mix(s.rgb, o, clamp(k, 0.0, 1.0)), s.a);""", """
uniform float4 hide;
float inset(float x, float y) {
    float s = 0.0;
    for (int i = 0; i < 8; i++) { float a = float(i) * 0.7853982; s += smp(x + cos(a) * C.x * 0.07, y + sin(a) * C.x * 0.07).a; }
    return s / 8.0;
}
float tap(float x, float y) { float4 c = smp(x, y); float q = clamp((lum(c.rgb) - 0.75) / (0.3 - 0.75), 0.0, 1.0); return c.a * q * q * (3.0 - 2.0 * q); }
float depth(float x, float y) {
    float r = A.z;
    float s = tap(x, y) * 2.0;
    for (int i = 0; i < 8; i++) { float a = float(i) * 0.7853982; s += tap(x + cos(a) * r, y + sin(a) * r); }
    return s / 10.0 * 0.6 + sm(0.72, 0.98, inset(x, y)) * 0.5;
}
""") { g ->
            val v = g.b8SealV()
            vals(floatArrayOf(v[0], v[1], v[2], v[3], 0f, 0f, 0f, 0f, maxOf(8f, g.bounds.width(), g.bounds.height()), g.p("depth"), g.p("pore"), g.p("edge")))
            color4("hide", g.col("color"))
        },

        EffectType.CARD_FLIP_GRID to tr("""
    float4 s = here(p);
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float cx0 = B.x; float cy0 = B.y; float bw = B.z; float bh = B.w;
    float across = max(2.0, C.x);
    float cw = max(4.0, bw / across);
    float rows = max(1.0, ceil(bh / cw));
    float ch = bh / rows;
    float gx = (px - cx0) / cw; float gy = (py - cy0) / ch;
    float i = floor(gx); float j = floor(gy);
    if (i < 0.0 || j < 0.0 || i >= across || j >= rows) return o4(s.rgb, s.a * f);
    float late = (i + j) / max(1.0, across + rows - 2.0);
    float2 mid = float2(across - 1.0, rows - 1.0) * 0.5;
    if (C.y > 0.5) late = C.w > 0.5 ? j / max(1.0, rows - 1.0) : i / (across - 1.0);
    if (C.y > 1.5) late = length(float2(i, j) - mid) / max(0.5, length(mid));
    if (C.y > 2.5) late = ghash(i, j, 3.0);
    float delay = late * 0.5 + ghash(i, j, 2.0) * 0.1;
    float q = clamp((f - delay) / 0.4, 0.0, 1.0);
    float sc = abs(cos(q * PI));
    float lx = gx - i - 0.5; float ly = gy - j - 0.5;
    if (q >= 1.0) return pm(s);
    if (abs(lx) > sc * 0.5) return half4(0);
    float ux = lx / max(sc, 0.001);
    if (q < 0.5) {
        float e = min((0.5 - abs(ux)) * cw, (0.5 - abs(ly)) * ch);
        float shade = 0.45 + 0.55 * sc;
        float dia = abs(ux) + abs(ly);
        if (e < 0.6) return half4(0);
        if (e < cw * 0.1) return o4(float3(0.93, 0.9, 0.82) * shade, 1.0);
        if (abs(dia - 0.26) < 0.05 || dia < 0.09) return o4(float3(0.97, 0.82, 0.42) * shade, 1.0);
        return o4(back.rgb * shade, 1.0);
    }
    return pm(dim(b8at(cx0 + (i + 0.5 + ux) * cw, py), 0.55 + 0.45 * sc));""", { b8CardV() }, listOf("back" to "color")),

        EffectType.PAGE_TURN_BOOK to tr("""
    float4 s = here(p);
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float cy = A.w; float left = B.x; float top = B.y; float bw = B.z; float bh = B.w;
    float th = f * PI; float ct = cos(th); float st = sin(th);
    float dist = bw * 2.6;
    float show = 1.0 - sm(0.82, 1.0, f);
    float gut = max(1.2, bw * 0.02);
    float shadow = px > left ? 1.0 - 0.45 * st * clamp(1.0 - (px - left) / (bw * max(0.15, abs(ct))), 0.0, 1.0) : 1.0;
    float4 res = dim(s, shadow);
    if (show > 0.0) {
        float dx = px - left;
        float den = dist * ct + dx * st;
        if (abs(den) > 1e-3) {
            float a = dx * dist / den;
            if (a >= 0.0 && a <= bw) {
                float persp = dist / max(dist * 0.2, dist - a * st);
                float yy = cy + (py - cy) / persp;
                if (yy >= top && yy <= top + bh) {
                    float u0 = a / bw; float v0 = (yy - top) / bh;
                    float shade = ct >= 0.0 ? 1.0 - 0.32 * st : 0.84 - 0.16 * st;
                    shade *= 0.8 + 0.2 * sm(0.0, 0.16, u0);
                    float3 o = page.rgb * shade;
                    float ln = fract(v0 * C.x);
                    float row = floor(v0 * C.x);
                    if (u0 > 0.13 && u0 < 0.87 && v0 > 0.12 && v0 < 0.88 && ln > 0.36 && ln < 0.62 && !(abs(row - 4.0 * floor(row / 4.0) - 2.0) < 0.5 && u0 > 0.55)) o *= float3(0.45, 0.43, 0.42);
                    if (min(min(a, bw - a), min(yy - top, top + bh - yy)) < gut * 0.6) o *= float3(0.62, 0.58, 0.5);
                    res = b8over(o, show, res);
                }
            }
        }
        if (abs(dx) < gut && py > top - gut && py < top + bh + gut) res = b8over(float3(0.35, 0.18, 0.1), show, res);
    }
    return pm(res);""", { b8PageV() }, listOf("page" to "color")),

        EffectType.BLINDS_PULL to tr("""
    float4 res = here(p);
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float el = A.y; float mx = A.z; float left = B.x; float top = B.y; float bw = B.z; float bh = B.w;
    float sway = C.x * el * 0.09;
    float bottom = top + (1.0 - f) * bh;
    float roll = el * 0.055;
    float hw = 1.0 - sm(0.86, 1.0, f);
    float down = clamp((py - top) / bh, 0.0, 1.0);
    float fx0 = px - sway * down;
    float yb = bottom + sway * (px - mx) / bw;
    if (fx0 >= left && fx0 <= left + bw && py >= top && py < yb && f < 1.0) {
        float sh = 0.78 + 0.34 * sin(fract((py - yb) / (el * 0.1 * C.y)) * PI);
        sh *= 0.9 + 0.1 * sin((fx0 - left) / bw * PI * 3.0);
        res = float4(clamp(cloth.rgb * (yb - py < el * 0.045 ? 0.5 : sh), 0.0, 1.0), 1.0);
    }
    if (hw > 0.0) {
        float len = el * 0.14;
        float along = (py - bottom) / len;
        if (along >= 0.0 && along <= 1.0 && abs(px - (mx + sway * (1.0 + 0.8 * along))) < max(0.8, el * 0.008)) res = b8over(float3(0.95, 0.92, 0.85), hw, res);
        float d = length(float2(px - (mx + sway * 1.8), py - (bottom + len + el * 0.03)));
        if (abs(d - el * 0.03) < max(0.9, el * 0.011)) res = b8over(float3(0.95, 0.92, 0.85), hw, res);
        float t0 = (py - (top - roll)) / (roll * 1.6);
        if (t0 >= 0.0 && t0 <= 1.0 && px > left - roll * 0.5 && px < left + bw + roll * 0.5) {
            float cap = (px < left || px > left + bw) ? 0.45 : 1.0;
            res = b8over(cloth.rgb * ((0.45 + 0.75 * sin(t0 * PI)) * cap), hw, res);
        }
    }
    return pm(res);""", { b8BlindV() }, listOf("cloth" to "color")),

        EffectType.GARAGE_DOOR to tr("""
    float4 res = here(p);
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float el = A.y; float left = B.x; float top = B.y; float bw = B.z; float bh = B.w;
    float ph = bh / max(2.0, C.x);
    float bottom = top + (1.0 - f) * bh;
    float post = el * 0.07;
    float hw = C.z > 0.5 ? 1.0 - sm(0.86, 1.0, f) : 0.0;
    if (px >= left && px <= left + bw && py >= top && py < bottom && f < 1.0) {
        float q = (py - top + f * bh) / ph;
        float row = floor(q);
        float loc = q - row;
        float cell = fract((px - left) / bw * 3.0);
        float sh = 0.92;
        if (loc < 0.07) sh = 0.38; else if (loc < 0.15) sh = 1.18;
        bool glass = false;
        if (cell > 0.12 && cell < 0.88 && loc > 0.28 && loc < 0.82) {
            if (abs(row - C.y) < 0.5) glass = true;
            else if (cell < 0.17 || loc < 0.36) sh = 0.66;
            else if (cell > 0.83 || loc > 0.74) sh = 1.16;
        }
        float drum = 0.45 + 0.55 * sm(0.0, ph * 0.6, py - top);
        if (glass) {
            float g = fract((px - left + py - top) / (el * 0.22)) < 0.3 ? 0.2 : 0.0;
            res = float4((float3(0.25, 0.42, 0.58) + g) * drum, 1.0);
        } else res = float4(clamp(door.rgb * sh * drum, 0.0, 1.0), 1.0);
        if (bottom - py < el * 0.035) res = float4(0.1, 0.1, 0.11, 1.0);
        else if (abs(px - (left + bw * 0.5)) < el * 0.07 && abs(py - (bottom - el * 0.08)) < el * 0.016) res = float4(0.16, 0.15, 0.15, 1.0);
    }
    if (hw > 0.0) {
        bool inPost = (px >= left - post && px < left) || (px > left + bw && px <= left + bw + post);
        bool lintel = py >= top - post * 1.5 && py < top && px >= left - post && px <= left + bw + post;
        if (lintel || (inPost && py >= top && py <= top + bh)) {
            float brick = fract((py - top) / (post * 0.8));
            float row = floor((py - top) / (post * 0.8));
            float off = abs(row - 2.0 * floor(row / 2.0)) < 0.5 ? 0.0 : 0.5;
            float sh = (brick < 0.14 || fract((px - left) / (post * 1.7) + off) < 0.08) ? 0.62 : 1.0;
            res = b8over(float3(0.64, 0.3, 0.22) * sh, hw, res);
        }
    }
    return pm(res);""", { b8GarageV() }, listOf("door" to "color")),

        EffectType.ELEVATOR_DOORS to tr("""
    float4 s = here(p);
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float el = A.y; float mx = A.z; float left = B.x; float top = B.y; float bw = B.z; float bh = B.w;
    float blink = C.x;
    float hlf = bw * 0.5;
    float open = f * hlf;
    float jamb = el * 0.08;
    float head = el * 0.17;
    float hw = C.y > 0.5 ? 1.0 - sm(0.86, 1.0, f) : 0.0;
    float grain = max(1.0, el * 0.012);
    float4 res = dim(s, 0.6 + 0.4 * f);
    float dx = px - mx;
    if (abs(dx) <= hlf && py >= top && py <= top + bh && abs(dx) > open && f < 1.0) {
        float a = abs(dx) - open;
        float sh = 0.68 + 0.42 * sm(0.0, hlf, a) * (dx < 0.0 ? 0.55 : 1.0)
            + (gnoise(floor((a + (dx < 0.0 ? 0.0 : hlf)) / grain), (py - top) / (el * 0.5), 3.0) - 0.5) * 0.24;
        float ins = min(min(a - hlf * 0.14, hlf * 0.86 - a), min(py - top - bh * 0.07, top + bh * 0.93 - py));
        if (abs(ins) < max(0.8, el * 0.01)) sh *= 0.62;
        if (a < max(1.0, el * 0.015)) sh = 0.22;
        res = float4(clamp(metal.rgb * sh, 0.0, 1.0), 1.0);
    }
    if (hw > 0.0) {
        float outer = hlf + jamb;
        if (abs(dx) <= outer && py >= top - head && py <= top + bh + jamb * 0.4 && (abs(dx) > hlf || py < top || py > top + bh)) {
            float sh = (abs(dx) > outer - jamb * 0.25 || py < top - head + jamb * 0.25) ? 1.25 : 0.62;
            if (py > top + bh) sh = 0.4;
            float3 o = float3(0.55, 0.47, 0.34) * sh;
            float ay = (py - (top - head * 0.52)) / (head * 0.32);
            if (abs(dx) < el * 0.14 && abs(ay) < 1.3) o = float3(0.07, 0.07, 0.08);
            if (abs(ay) < 1.0 && abs(dx) < (ay + 1.0) * el * 0.045) o = lamp.rgb * (0.45 + 0.55 * blink);
            res = b8over(o, hw, res);
        }
    }
    return pm(res);""", { b8LiftV() }, listOf("metal" to "color", "lamp" to "lamp")),

        EffectType.SPIN_DOOR to tr("""
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float el = A.y; float mx = A.z; float cy = A.w; float top = B.y; float bw = B.z; float bh = B.w;
    float phi = C.x; float ct = cos(phi); float st = sin(phi);
    float hlf = bw * 0.5;
    float dist = bw * 2.4;
    float hw = 1.0 - sm(0.86, 1.0, f);
    float4 res = float4(0.0);
    float dx = px - mx;
    float den = dist * ct - dx * st;
    if (abs(den) > 1e-3) {
        float a = dx * dist / den;
        float persp = dist / max(dist * 0.3, dist + a * st);
        float yy = cy + (py - cy) / persp;
        if (abs(a) <= hlf && yy >= top && yy <= top + bh) {
            if (ct >= 0.0) res = dim(b8at(mx + a, yy), 0.45 + 0.55 * ct);
            else {
                float sh = 0.45 + 0.6 * -ct;
                float u0 = (a + hlf) / bw; float v0 = (yy - top) / bh;
                float px0 = abs(u0 - 0.5); float py0 = v0 < 0.5 ? abs(v0 - 0.28) : abs(v0 - 0.74) * 0.92;
                float border = min(min(u0, 1.0 - u0), min(v0, 1.0 - v0));
                float panel = max(px0 - 0.32, py0 - 0.17);
                float kx = (u0 - 0.86) * bw; float ky = (v0 - 0.52) * bh;
                if (border < 0.035 || abs(panel) < 0.014 || kx * kx + ky * ky < el * el * 0.0014) res = float4(float3(0.98, 0.78, 0.3) * sh, 1.0);
                else res = float4(door.rgb * (sh * (panel < 0.0 ? 0.82 : 1.0) * (0.9 + 0.1 * sin(u0 * 46.0 + sin(v0 * 9.0) * 2.0))), 1.0);
                res = clamp(res, 0.0, 1.0);
            }
        }
    }
    if (abs(ct) < 0.25 && abs(dx) < max(1.0, el * 0.022) && py >= top && py <= top + bh) res = float4(0.75, 0.56, 0.2, 1.0);
    if (hw > 0.0) {
        for (int k = 0; k < 2; k++) {
            float ry = py - (k == 0 ? top - el * 0.04 : top + bh + el * 0.04);
            float d = sqrt(dx * dx + ry * ry) / (el * 0.04);
            if (d < 1.0) res = b8over(float3(0.95, 0.74, 0.28) * (1.15 - 0.55 * d), hw, res);
        }
    }
    return pm(res);""", { b8SpinV() }, listOf("door" to "color")),

        EffectType.ZOOM_THROUGH_HOLE to tr("""
    float px = x + 0.5; float py = y + 0.5;
    float f = A.x; float el = A.y; float mx = A.z; float cy = A.w;
    if (f >= 1.0) return pm(here(p));
    float hole = el * (0.09 + 0.8 * f * f);
    float outer = hole + el * (0.42 + 0.5 * f);
    float sc = 0.3 + 0.7 * f;
    float wa = 1.0 - sm(0.68, 1.0, f);
    float rim = max(1.0, el * 0.03);
    float dx = px - mx; float dy = py - cy;
    float d = sqrt(dx * dx + dy * dy);
    if (C.x > 0.5) d = max(abs(dx), abs(dy));
    if (C.x > 1.5) d = (abs(dx) + abs(dy)) * 0.7071;
    float4 res = float4(0.0);
    if (d < hole + 0.5) res = dim(smp(mx + dx / sc, cy + dy / sc), 1.0 - 0.6 * (1.0 - f) * sm(0.55, 1.0, d / hole));
    if (d > hole && d < outer && wa > 0.0) {
        float ring = log(d / hole) * 5.0;
        float k = floor(ring);
        float seg = turnsOf(dy, dx) * C.y + k * 0.5;
        float fs = floor(seg);
        float sh = (0.55 + 0.13 * min(4.0, ring)) * (0.86 + 0.28 * ghash(k, fs - C.y * floor((fs + 0.5) / C.y), 4.0));
        if (fract(ring) < 0.1 || fract(seg) < 0.05) sh *= 0.45;
        float3 o = stone.rgb * sh;
        if (d < hole + rim) o = float3(1.0, 0.86, 0.5);
        res = b8over(o, wa * (1.0 - sm(outer - el * 0.18, outer, d)) * min(1.0, d - hole), res);
    }
    return pm(res);""", { b8HoleV() }, listOf("stone" to "color")),

        EffectType.WHIP_CUT_LEFT to tr("""
    float2 mq = b8to(x, y); float px = mq.x; float py = mq.y;
    float f = A.x; float el = A.y; float mx = A.z; float cy = A.w; float bh = B.w;
    if (f >= 1.0) return pm(here(p));
    float off = (1.0 - f) * (1.0 - f) * el * 1.7;
    float len = (1.0 - f) * el * (0.2 + 1.8 * C.x);
    float rush = sin(f * PI);
    float lane = max(2.0, el * 0.045 * C.y);
    float sa = 0.0; float3 sc = float3(0.0);
    for (int k = 0; k < 16; k++) {
        float4 c = b8at(px - off + len * (float(k) / 15.0 - 0.5), py);
        sa += c.a; sc += c.rgb * c.a;
    }
    float4 res = float4(0.0);
    if (sa > 0.0) res = float4(sc / sa, min(1.0, sa / 16.0 * (1.0 + (1.0 - f) * 0.8)) * sm(0.0, 0.3, f));
    float ry = py - cy;
    if (rush > 0.001 && abs(ry) < bh * 0.5) {
        float row = floor(ry / lane);
        float env = clamp(1.0 - abs(px - mx) / (el * 0.95), 0.0, 1.0);
        float n = gnoise((px - mx) / (el * 0.4) + f * 7.0 + ghash(row, 1.0, 0.0) * 20.0, row * 3.1, 5.0);
        float a = rush * env * sm(0.5, 0.75, n) * C.z;
        res = b8over(ghash(row, 2.0, 0.0) > 0.5 ? float3(1.0) : streak.rgb, a, res);
    }
    return pm(res);""", { b8WhipV() }, listOf("streak" to "color")),
    )
}
