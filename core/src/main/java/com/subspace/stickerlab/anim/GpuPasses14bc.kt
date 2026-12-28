package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * GenFx14b / GenFx14c pass ports. Not here (they need the distance to the edge, which only a
 * [GpuPassesDist.DistPort] has): FUR, FEATHER_EDGES, LETTERPRESS, COLORING_BOOK, TORN_PAPER.
 * FRAYED_EDGES is in [GpuChains].
 */
object GpuPasses14bc {
    private const val BLIB = """
float4 pmAt(float x, float y) {
    return float4(content.eval(float2(clamp(x, 0.0, wh.x - 1.0) + 0.5, clamp(y, 0.0, wh.y - 1.0) + 0.5)));
}
// Px.blur (box radius r, twice) of the premultiplied pixels, with at most 9 x 9 taps
float4 blurPm(float x, float y, float r) {
    float stp = max(1.0, r * 0.5); float n = floor(2.0 * r / stp + 1e-3); float rw = 2.0 * r + 1.0;
    float4 sum = float4(0.0); float ws = 0.0;
    for (int j = -4; j <= 4; j++) {
        float oy = float(j) * stp;
        if (abs(float(j)) <= n) {
            for (int i = -4; i <= 4; i++) {
                float ox = float(i) * stp;
                if (abs(float(i)) <= n) {
                    float wt = max(0.0, rw - abs(ox)) * max(0.0, rw - abs(oy));
                    sum += wt * pmAt(x + ox, y + oy); ws += wt;
                }
            }
        }
    }
    return sum / max(ws, 1e-6);
}
bool sol(float x, float y) { return a8(at(x, y)) > 128.0; }
"""

    private const val BALL = """
void ballOver(inout float3 cc, inout float ca, float px, float py, float bx, float by, float r, float3 col, float alpha, float gloss) {
    if (r < 0.5 || alpha <= 0.0) return;
    float dx = (px - bx) / r; float dy = (py - by) / r;
    float d2 = dx * dx + dy * dy;
    if (d2 >= 1.0) return;
    float z = sqrt(1.0 - d2);
    float lit = 0.45 + 0.55 * clamp(-0.45 * dx - 0.55 * dy + 0.7 * z, 0.0, 1.0);
    float sx = dx + 0.35; float sy = dy + 0.4;
    float spec = gloss * clamp(1.0 - (sx * sx + sy * sy) * 9.0, 0.0, 1.0);
    float edge = clamp((1.0 - sqrt(d2)) * r, 0.0, 1.0);
    float3 o = clamp(col * lit + spec, 0.0, 1.0);
    float a = clamp(alpha * edge, 0.0, 1.0);
    if (a <= 0.0) return;
    float na = a + ca * (1.0 - a);
    cc = (o * a + cc * ca * (1.0 - a)) / na; ca = na;
}
"""

    private fun blurR(g: Gx, k: Float) = max(1, (k * 0.035f * g.u + 0.5f).toInt())

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.BURST_SMEAR to Port("""
    float4 s = here(p);
    if (a8(s) > 200.0) return o4(s.rgb, s.a);
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y; float dl = length(float2(dx, dy));
    if (dl < 1.0) return o4(s.rgb, s.a);
    float a = turnsOf(dy, dx);
    float lj = A.x * (1.0 - A.y + A.y * ghash(floor(a * A.z), 2.0, 0.0));
    float ux = dx / dl; float uy = dy / dl; float stp = A.x / 24.0;
    float4 o = float4(0.0);
    for (int k = 1; k <= 24; k++) {
        float back = float(k) * stp;
        if (back > lj || back > dl) break;
        float4 c = at(tr(x - ux * back), tr(y - uy * back));
        if (a8(c) > 128.0) { o = float4(A.w > 0.5 ? B.rgb : c.rgb, floor(clamp(0.85 * (1.0 - back / lj), 0.0, 1.0) * 255.0 + 0.5) / 255.0); break; }
    }
    float4 sp0 = float4(s.rgb * s.a, s.a);
    return half4(float4(o.rgb * o.a, o.a) + sp0 * (1.0 - o.a));""") { g ->
            val len = max(2f, (0.03f + g.p("length") * 0.35f) * g.u) * (if (g.sp == 0) 1f else 0.4f + 0.6f * g.pulse())
            f4("A", len, g.p("spiky"), g.i("rays").toFloat(), b(g.i("own") == 1)); color4("B", g.col("color"))
        },
        EffectType.SWIRL_SMEAR to Port("""
    float4 s = here(p);
    if (a8(s) > 200.0) return o4(s.rgb, s.a);
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y; float r = length(float2(dx, dy));
    if (r < 1.0) return o4(s.rgb, s.a);
    float ring = floor(r / A.y);
    float aj = A.x * (1.0 - A.z + A.z * ghash(ring, 3.0, 0.0));
    float4 o = float4(0.0);
    for (int k = 1; k <= 24; k++) {
        float da = aj * float(k) / 24.0;
        float ca = cos(-da); float sa = sin(-da);
        float4 c = at(tr(ctr.x + dx * ca - dy * sa), tr(ctr.y + dx * sa + dy * ca));
        if (a8(c) > 128.0) { o = float4(A.w > 0.5 ? B.rgb : c.rgb, floor(clamp(0.8 * (1.0 - float(k) / 24.0), 0.0, 1.0) * 255.0 + 0.5) / 255.0); break; }
    }
    float4 sp0 = float4(s.rgb * s.a, s.a);
    return half4(float4(o.rgb * o.a, o.a) + sp0 * (1.0 - o.a));""") { g ->
            val maxA = (0.1f + g.p("length") * 1.4f) * (if (g.sp < 0) -1f else 1f) * (0.75f + 0.25f * cos(TAU * g.n * g.t))
            f4("A", maxA, max(2f, g.u * 0.015f * g.p("ring")), g.p("uneven"), b(g.i("own") == 1)); color4("B", g.col("color"))
        },
        EffectType.JITTER_BLUR to Port("""
    float4 sum = float4(0.0);
    for (int k = 0; k <= 10; k++) {
        float f = float(k) / 10.0 - 0.5;
        float sx = tr(x + A.x * f); float sy = tr(y + A.y * f);
        if (sx < 0.0 || sy < 0.0 || sx >= wh.x || sy >= wh.y) continue;
        sum += float4(content.eval(float2(sx + 0.5, sy + 0.5)));
    }
    if (sum.a <= 0.002) return half4(0);
    return half4(sum / 11.0);""") { g ->
            val st = g.step(g.n); val a = g.jitterWay(st); val vr = g.p("vary")
            val len = max(1f, g.amt * 0.06f * g.u * (1f - vr + vr * g.hash(st, 2)))
            f4("A", cos(a) * len, sin(a) * len)
        },
        EffectType.BOKEH_BLUR to Port("""
    float4 bl = blurPm(x, y, A.x);
    if (bl.a <= 0.002) return half4(0);
    float3 c = bl.rgb / bl.a;
    float dr = A.y; float th = A.z; float gs = A.w;
    float cx0 = floor(x / gs); float cy0 = floor(y / gs);
    for (int dj = -2; dj <= 2; dj++) {
        for (int di = -2; di <= 2; di++) {
            float gx = (cx0 + float(di)) * gs; float gy = (cy0 + float(dj)) * gs;
            if (gx < 0.0 || gy < 0.0 || gx >= wh.x || gy >= wh.y) continue;
            float sx = min(wh.x - 1.0, gx + floor(ghash(gx, gy, 1.0) * gs));
            float sy = min(wh.y - 1.0, gy + floor(ghash(gx, gy, 2.0) * gs));
            float rr = dr * (0.7 + 0.5 * ghash(gx, gy, 4.0));
            float d = shapeLen(x - sx, y - sy, B.z) * (B.z > 1.5 && B.z < 2.5 ? 1.4142 : 1.0) / rr;
            if (d >= 1.0) continue;
            float4 s = at(sx, sy);
            if (a8(s) < 128.0) continue;
            float l = lum(s.rgb);
            if (l < th) continue;
            float kk = (l - th) / (1.0 - th + 0.001) * (B.y > 0.5 ? 0.65 + 0.35 * sin(T * (B.x + ghash(gx, gy, 3.0))) : 1.0);
            float a = kk * B.w * (0.7 + 0.3 * sm(0.6, 0.95, d)) * clamp((1.0 - d) * rr, 0.0, 1.0);
            c = clamp(c + (C.a > 0.0 ? C.rgb : s.rgb) * a, 0.0, 1.0);
        }
    }
    return o4(c, bl.a);""", BLIB + SHAPE_LEN_AGSL) { g ->
            val dr = max(2f, (0.01f + g.p("size") * 0.05f) * g.u)
            f4("A", blurR(g, g.amt).toFloat(), dr, 0.85f - g.p("thresh") * 0.45f, max(2, (dr * 0.9f).toInt()).toFloat())
            f4("B", g.n * g.t, b(g.sp != 0), g.i("shape").toFloat(), g.p("bright"))
            color4("C", if (g.i("own") == 1) g.col("color") or (0xFF shl 24) else 0)
        },
        EffectType.BLUR_WAVE to Port("""
    float k = clamp(0.5 + B.y * (sin(T * ((B.x > 0.5 ? length(float2(x, y) - ctr) : x * A.x + y * A.y) / A.z - sp * t)) + B.z), 0.0, 1.0);
    float4 s = float4(content.eval(p));
    float4 o = s;
    if (k > 0.0) o = mix(s, blurPm(x, y, A.w), k);
    if (o.a <= 0.002) return half4(0);
    return half4(o);""", BLIB) { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), max(4f, (0.1f + g.p("size") * 0.8f) * g.u), blurR(g, g.amt).toFloat())
            f4("B", b(g.i("shape") == 1), 0.5f * g.p("hard"), g.p("bias"))
        },
        EffectType.FOCUS_SPOT to Port("""
    float k = sm(A.z * (1.0 - B.y), A.z * (1.0 + B.y), shapeLen(x - A.x, y - A.y, B.x));
    if (B.z > 0.5) k = 1.0 - k;
    float4 s = float4(content.eval(p));
    float4 o = s;
    if (k > 0.0) o = mix(s, blurPm(x, y, A.w), k);
    if (o.a <= 0.002) return half4(0);
    return half4(o);""", BLIB + SHAPE_LEN_AGSL) { g ->
            val at = g.focusAt()
            f4("B", g.i("shape").toFloat(), g.p("soft"), b(g.i("flip") == 1))
            f4("A", at[0], at[1], g.rad * (0.2f + g.p("size") * 0.8f), blurR(g, g.amt).toFloat())
        },
        EffectType.CHROMA_BLUR to Port("""
    float4 b1 = blurPm(x, y, A.x); float4 b2 = blurPm(x, y, A.y); float4 b3 = blurPm(x, y, A.z);
    float al = max(b1.a, max(b2.a, b3.a));
    if (al <= 0.002) return half4(0);
    return o4(float3(b1.r, b2.g, b3.b) / al, al);""", BLIB) { g ->
            val k = if (g.sp == 0) 1f else 0.6f + 0.4f * g.osc(g.n)
            f4("A", max(1, (g.amt * 0.04f * g.u * k * g.p("red")).toInt()).toFloat(), max(1, (g.amt * 0.015f * g.u * g.p("green")).toInt()).toFloat(),
                max(1, (g.amt * 0.03f * g.u * (1.6f - k) * g.p("blue")).toInt()).toFloat())
        },
        EffectType.ASTIGMATISM to Port("""
    float sa = 0.0; float sr = 0.0; float sg = 0.0; float sb = 0.0; float lr = 0.0; float lg = 0.0; float lb = 0.0; float tw = 0.0;
    for (int k = -12; k <= 12; k++) {
        float fk = float(k);
        float wt = 1.0 / (1.0 + abs(fk) * 0.4);
        tw += wt;
        float4 s = at(tr(x + A.x * fk * A.z), tr(y + A.y * fk * A.z));
        float al = s.a;
        if (al <= 0.0) continue;
        sa += al * wt; sr += s.r * al * wt; sg += s.g * al * wt; sb += s.b * al * wt;
        float br = max(0.0, lum(s.rgb) - A.w) * al / (1.0 + abs(fk) * 0.15);
        lr += s.r * br; lg += s.g * br; lb += s.b * br;
    }
    float4 s0 = at(x, y);
    float k0 = amt * 0.7; float streak = amt * 0.25;
    float oa = mix(s0.a, sa / tw, k0);
    float la = clamp(max(oa, (lr + lg + lb) * streak), 0.0, 1.0);
    if (la <= 0.002) return half4(0);
    float3 pr = float3(mix(s0.r * s0.a, sr / tw, k0) + lr * streak, mix(s0.g * s0.a, sg / tw, k0) + lg * streak, mix(s0.b * s0.a, sb / tw, k0) + lb * streak);
    return o4(pr / la, la);""") { g ->
            val a = Math.toRadians((g.p("angle") + if (g.sp == 0) 0f else 12f * g.osc(g.n)).toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), max(1f, g.u * 0.006f) * g.p("length"), 0.9f - g.p("thresh") * 0.5f)
        },
        // ---- crafts & mosaics ----
        EffectType.QUILT to Port("""
    float s = A.x; float pk = A.y;
    float ci = floor(x / s); float cj = floor(y / s);
    float4 avg = blockAvg(ci * s, cj * s, s);
    if (avg.a * 255.0 < 99.5) return half4(0);
    float lx = (x - ci * s + 0.5) / s; float ly = (y - cj * s + 0.5) / s;
    float kind = min(3.0, floor(ghash(ci, cj, 1.0) * 4.0));
    float3 base = sat(avg.rgb, 1.15); float3 alt = mix(base, float3(1.0), 0.45);
    float pat = 0.0;
    if (kind > 0.5 && kind < 1.5) { pat = fract(lx * 5.0) < 0.5 ? 1.0 : 0.0; }
    else if (kind > 1.5 && kind < 2.5) { float dx = fract(lx * 4.0) - 0.5; float dy = fract(ly * 4.0) - 0.5; pat = (dx * dx + dy * dy < 0.06) ? 1.0 : 0.0; }
    else if (kind > 2.5) { pat = (fract(lx * 4.0) < 0.5 ? 0.5 : 0.0) + (fract(ly * 4.0) < 0.5 ? 0.5 : 0.0); }
    float3 o = mix(base, alt, pat * pk);
    float e = min(min(lx, ly), min(1.0 - lx, 1.0 - ly));
    o = o * (0.75 + 0.3 * sm(0.0, 0.25, e));
    if (A.z > 0.5 && abs(e - 0.1) < 0.6 / s && fract((lx + ly) * 6.0) < 0.55) o = tc.rgb;
    return o4(o, 1.0);""", "uniform float4 tc;") { g ->
            f4("A", max(4, ((0.04f + g.p("size") * 0.12f) * g.u + 0.5f).toInt()).toFloat(), g.p("pattern"), b(g.p("stitch") > 0.5f))
            color4("tc", g.col("thread"))
        },
        EffectType.TILE_MOSAIC to Port("""
    float s = A.x; float gw = A.y;
    float ci = floor(x / s); float cj = floor(y / s);
    float4 avg = blockAvg(ci * s, cj * s, s);
    if (avg.a * 255.0 < 99.5) return half4(0);
    float lx = (x - ci * s + 0.5) / s; float ly = (y - cj * s + 0.5) / s;
    if (lx < gw || ly < gw || lx > 1.0 - gw || ly > 1.0 - gw) return o4(gc.rgb, 1.0);
    float v = 0.9 + 0.2 * ghash(ci, cj, 2.0); v = v + (v - 1.0) * A.z;
    float bev = (lx < gw + 0.12 || ly < gw + 0.12) ? B.x : ((lx > 0.88 - gw || ly > 0.88 - gw) ? B.y : 1.0);
    return o4(avg.rgb * v * bev, 1.0);""", "uniform float4 gc;") { g ->
            f4("A", max(3, ((0.015f + g.p("size") * 0.06f) * g.u + 0.5f).toInt()).toFloat(), 0.04f + g.p("grout") * 0.2f, g.p("vary") - 1f)
            val bevel = g.p("bevel")
            f4("B", 1.12f + 0.12f * (bevel - 1f), 0.85f - 0.15f * (bevel - 1f))
            color4("gc", g.col("grout"))
        },
        EffectType.BUTTON_ART to Port("""
    float s = A.x; float br = A.y;
    float ci = floor(x / s); float cj = floor(y / s);
    float4 avg = blockAvg(ci * s, cj * s, s);
    if (avg.a * 255.0 < 99.5) return half4(0);
    float bx = (ci + 0.5) * s; float by = (cj + 0.5) * s;
    float dx = x + 0.5 - bx; float dy = y + 0.5 - by;
    float d = shapeLen(dx, dy, A.w) * (A.w > 1.5 && A.w < 2.5 ? 1.4142 : 1.0) / br;
    if (d >= 1.0) return C.a > 0.0 ? o4(C.rgb, 1.0) : half4(0);
    bool four = A.z < 0.5 ? ghash(ci, cj, 1.0) < 0.5 : A.z > 1.5; float rot = ghash(ci, cj, 2.0) * PI;
    float k = d > 0.78 ? 1.1 - 0.4 * sm(0.85, 1.0, d) : 0.88 + 0.12 * (1.0 - d);
    k *= 1.0 - 0.15 * ((dx + dy) / br);
    float ca = cos(rot); float sa = sin(rot);
    float rx = (dx * ca - dy * sa) / br; float ry = (dx * sa + dy * ca) / br;
    bool hole = four ? (abs(abs(rx) - 0.2) < 0.09 && abs(abs(ry) - 0.2) < 0.09) : (abs(abs(rx) - 0.2) < 0.1 && abs(ry) < 0.1);
    if (hole && A.z < 2.5) k = 0.3;
    if (C.a > 0.0) return o4(mix(C.rgb, clamp(avg.rgb * k, 0.0, 1.0), clamp((1.0 - d) * br, 0.0, 1.0)), 1.0);
    return o4(avg.rgb * k, clamp((1.0 - d) * br, 0.0, 1.0));""", SHAPE_LEN_AGSL) { g ->
            val s = max(5, ((0.025f + g.p("size") * 0.07f) * g.u + 0.5f).toInt())
            f4("A", s.toFloat(), s * (0.5f - g.p("gap") * 0.12f), g.i("holes").toFloat(), g.i("shape").toFloat())
            color4("C", if (g.i("cloth") == 1) g.col("color") or (0xFF shl 24) else 0)
        },
        EffectType.PIN_ART to Port("""
    float s = A.x;
    float3 cc = float3(0.0); float ca = 0.0;
    if (a8(at(x, y)) > 100.0) { cc = bd.rgb; ca = 1.0; }
    float rr = (A.y + 0.45 * amt) * s + 1.0; float lo = (A.y + 0.1) * s + 1.0;
    for (int dj = -1; dj <= 1; dj++) {
        for (int di = -1; di <= 1; di++) {
            float ci = floor(x / s) + float(di); float cj = floor(y / s) + float(dj);
            float ccx = (ci + 0.5) * s; float ccy = (cj + 0.5) * s;
            float ddx = x + 0.5 - ccx; float ddy = y + 0.5 - ccy;
            if (ddx < -rr || ddx > lo || ddy < -rr || ddy > lo) continue;
            float4 avg = blockAvg(ci * s, cj * s, s);
            if (avg.a * 255.0 < 99.5) continue;
            float hg = lum(avg.rgb);
            if (A.w > 0.5) hg = clamp(hg + 0.15 * sin(T * (A.z - (ci + cj) * 0.05)), 0.0, 1.0);
            float off = hg * amt * s * 0.45;
            float bx = ccx - off; float by = ccy - off;
            ballOver(cc, ca, x + 0.5, y + 0.5, bx + off * 0.6 + s * 0.1, by + off * 0.6 + s * 0.1, s * A.y, float3(0.0), 0.35, 0.0);
            ballOver(cc, ca, x + 0.5, y + 0.5, bx, by, s * A.y, (B.x > 0.5 ? avg.rgb : mc.rgb) * (0.6 + 0.5 * hg), 1.0, 0.9);
        }
    }
    return o4(cc, ca);""", "uniform float4 mc;\nuniform float4 bd;\n$BALL") { g ->
            f4("A", max(4, ((0.012f + g.p("size") * 0.04f) * g.u + 0.5f).toInt()).toFloat(), 0.42f * g.p("head"), g.n * g.t, b(g.sp != 0))
            f4("B", b(g.i("own") == 1)); color4("bd", g.col("board"))
            color4("mc", g.col("color"))
        },
        EffectType.PEG_LIGHTS to Port("""
    float s = A.x;
    float3 cc = float3(0.0); float ca = 0.0;
    if (a8(at(x, y)) > 100.0) { cc = bd.rgb; ca = 1.0; }
    float gr = s * 0.75;
    float yq = floor(y / (0.88 * s));
    for (int dj = -1; dj <= 1; dj++) {
        float j = yq + float(dj);
        if (j < 0.0 || j > floor(wh.y / s)) continue;
        float by = (j + 0.5) * s * 0.88;
        if (abs(by - (y + 0.5)) > gr) continue;
        float off = mod(j, 2.0) * 0.5;
        float i0 = floor((x + 0.5) / s - 0.5 - off - 0.75);
        for (int di = 0; di <= 2; di++) {
            float ii = i0 + float(di);
            if (ii < 0.0 || ii > floor(wh.x / s)) continue;
            float bx = (ii + 0.5 + off) * s;
            float dd = length(float2(x + 0.5 - bx, y + 0.5 - by));
            if (dd >= gr) continue;
            float4 sc = at(floor(bx), floor(by));
            if (a8(sc) <= 128.0) continue;
            float3 hv = rgb2hsv(sc.rgb);
            float3 peg = hsv2rgb(hv.x, max(0.65, hv.y), 1.0);
            if (C.a > 0.0) peg = C.rgb;
            bool on = ghash(ii, j, 5.0) <= B.x;
            if (!on) peg *= 0.25;
            float tw = A.w > 0.5 ? 0.7 + 0.3 * sin(T * (A.z + ghash(ii, j, 2.0))) : 1.0;
            float k = 1.0 - dd / gr;
            if (on && ca * 255.0 >= 0.5 && k > 0.0) cc = mix(cc, peg, clamp(k * k * amt * 0.7 * tw, 0.0, 1.0));
            ballOver(cc, ca, x + 0.5, y + 0.5, bx, by, s * A.y, mix(peg, float3(1.0), on ? 0.25 * tw : 0.0), 1.0, 0.6);
        }
    }
    return o4(cc, ca);""", "uniform float4 bd;\n$BALL") { g ->
            f4("A", max(4f, (0.015f + g.p("size") * 0.05f) * g.u), 0.36f * g.p("fill"), g.n * g.t, b(g.sp != 0))
            f4("B", g.p("lit")); color4("C", if (g.i("own") == 1) g.col("color") or (0xFF shl 24) else 0)
            color4("bd", g.col("board"))
        },
        // ---- print & paper ----
        EffectType.MIMEOGRAPH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float inking = max(0.0, 0.95 + (0.5 * gnoise(x / (A.z * 6.0), y / A.z, 3.0) - 0.25) * B.x);
    float v = clamp((1.0 - lum(s.rgb)) * 1.3 * amt * inking, 0.0, 1.0);
    float4 gs = at(x - A.x, y - A.y);
    float gv = (x - A.x >= 0.0 && y - A.y >= 0.0 && !none(gs)) ? (1.0 - lum(gs.rgb)) * A.w * 0.35 : 0.0;
    float3 paper = pap.rgb;
    return o4(mix(paper, ink.rgb, clamp(max(v, gv), 0.0, 1.0)), s.a);""", "uniform float4 ink;\nuniform float4 pap;\n") { g ->
            val off = max(1, (g.u * 0.012f * g.p("off")).toInt())
            f4("A", off.toFloat(), (off / 2).toFloat(), max(4f, g.u * 0.08f), g.p("ghost"))
            f4("B", g.p("patchy")); color4("pap", g.col("paper"))
            color4("ink", g.col("ink"))
        },
        EffectType.FAX_PRINT to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float px = A.x;
    float ry = floor(y / (px * 2.0));
    float3 paper = pap.rgb;
    if (ghash(ry, A.z, 3.0) < 0.025 * B.x) return o4(paper, s.a);
    float shift = ghash(ry, A.z, 4.0) < 0.04 * B.x ? tr(A.w * ghash(ry, A.z, 5.0)) : 0.0;
    float sx = clamp(tr((x - shift) / px) * px, 0.0, wh.x - 1.0); float sy = clamp(ry * px * 2.0, 0.0, wh.y - 1.0);
    float l = lum(at(sx, sy).rgb);
    bool dark = l < A.y + ((B.y < 0.5 ? bay4(floor(x / px), floor(y / (px * 2.0))) : (B.y < 1.5 ? (mod(floor(y / px), 4.0) + 0.5) / 4.0 : 0.5)) - 0.5) * 0.35;
    if (ghash(floor(x / px), 7.0, 0.0) > 1.0 - 0.015 * B.x) dark = true;
    return o4(dark ? ink.rgb : paper, s.a);""", """
uniform float4 ink;
uniform float4 pap;
float bay2(float a, float b) { return mod(2.0 * a + 3.0 * b, 4.0); }
float bay4(float x, float y) {
    return (4.0 * bay2(mod(x, 2.0), mod(y, 2.0)) + bay2(mod(floor(x / 2.0), 2.0), mod(floor(y / 2.0), 2.0)) + 0.5) / 16.0;
}""") { g ->
            val px = max(1, ((0.002f + g.p("size") * 0.01f) * g.u + 0.5f).toInt())
            f4("B", g.p("faults"), g.i("dither").toFloat()); color4("ink", g.col("ink")); color4("pap", g.col("paper"))
            f4("A", px.toFloat(), 0.3f + g.p("thresh") * 0.4f, (if (g.sp == 0) 0 else g.step(g.n)).toFloat(), g.u * 0.02f)
        },
    )
}
