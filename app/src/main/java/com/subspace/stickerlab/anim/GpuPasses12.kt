package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * GenFx11b / GenFx12a / GenFx12b / GenFx14d pass ports.
 *
 * Not ported (CPU): INFLATE (gradient of a wide blur of the alpha), GOOEY (ray search + blobs per pixel),
 * MORPH_SHAPE (signed distances of two shapes), WIGGLEGRAM (height map from a distance + blur),
 * CRUMBLE_PILE (stacking of grid cells), ANAMORPHIC (recursive filter along each row), SHAPE_RIPPLES
 * (distance field; needs a DistPort).
 */
internal object GpuPasses12 {
    /** Bilinear read that is transparent outside the layer (as the CPU's sample). */
    private const val SMZ = """
float4 smz(float x, float y) {
    if (x < 0.0 || y < 0.0 || x > wh.x || y > wh.y) return float4(0.0);
    return smp(x, y);
}"""

    private const val BALL = """
float4 ballPx(float px, float py, float bx, float by, float r, float3 col, float ca, float alpha, float gloss) {
    if (r < 0.5 || alpha <= 0.0) return float4(0.0);
    float dx = (px - bx) / r; float dy = (py - by) / r; float d2 = dx * dx + dy * dy;
    if (d2 >= 1.0) return float4(0.0);
    float z = sqrt(1.0 - d2);
    float lit = 0.45 + 0.55 * clamp(-0.45 * dx - 0.55 * dy + 0.7 * z, 0.0, 1.0);
    float sx = dx + 0.35; float sy = dy + 0.4;
    float spec = gloss * clamp(1.0 - (sx * sx + sy * sy) * 9.0, 0.0, 1.0);
    float edge = clamp((1.0 - sqrt(d2)) * r, 0.0, 1.0);
    float a = clamp(alpha * edge * ca, 0.0, 1.0);
    return float4(clamp(col * lit + spec, 0.0, 1.0) * a, a);
}"""

    private const val CELL_L = """
float cellL(float i, float j, float cs) {
    float4 v = blockAvg(i * cs, j * cs, cs);
    return lum(v.rgb) * v.a;
}"""

    private const val CELL_C = """
float4 cellC(float i, float j, float cs) { return blockAvg(i * cs, j * cs, cs); }"""

    private const val QUAD = """
float3 quadCol(float x0, float y0, float qw, float qh) {
    float sa = 0.0; float3 sc = float3(0.0);
    for (int j = 0; j < 8; j++) {
        for (int i = 0; i < 8; i++) {
            float xx = x0 + (float(i) + 0.5) / 8.0 * qw; float yy = y0 + (float(j) + 0.5) / 8.0 * qh;
            if (xx < 0.0 || yy < 0.0 || xx >= wh.x || yy >= wh.y) continue;
            float4 v = float4(content.eval(float2(xx, yy)));
            sc += v.rgb; sa += v.a;
        }
    }
    float3 o = float3(136.0 / 255.0);
    if (sa > 0.01) o = sat(clamp(sc / sa, 0.0, 1.0), C.y);
    return mix(o, float3(1.0), C.x);
}"""

    val PORTS: Map<ModType, Port> = mapOf(
        // ---- GenFx11b ----
        ModType.LENTICULAR to Port("""
    float4 a = here(p);
    float s = A.x; float f = A.y; float lcx = A.z; float bl = A.w;
    float4 bimg = float4(0.0);
    if (B.x < 0.5) bimg = smz(2.0 * lcx - x - 0.5, y + 0.5);
    else if (!none(a)) {
        if (B.x < 1.5) bimg = float4(1.0 - a.rgb, a.a);
        else if (B.x < 2.5) bimg = float4(hueRot(a.rgb, 180.0), a.a);
        else bimg = float4(mix(a.rgb, C.rgb, 0.75), a.a);
    }
    if (none(a) && none(bimg)) return half4(0);
    float uu = fract((x - bl) / s);
    float view = f + (x - lcx) / wh.x * 0.4;
    float bw = sm(0.4, 0.6, view + (uu - 0.5) * 0.12);
    float4 o;
    if (none(a)) o = float4(bimg.rgb, bimg.a * bw);
    else if (none(bimg)) o = float4(a.rgb, a.a * (1.0 - bw));
    else o = mix(a, bimg, bw);
    float sh = 0.86 + 0.14 * sin(PI * uu);
    float spc = pow(clamp(1.0 - abs(uu - fract(view)) * 5.0, 0.0, 1.0), 6.0) * 0.25;
    return o4(o.rgb * sh + spc, o.a);""", SMZ) { g ->
            val s = max(2f, (0.004f + g.p("size") * 0.02f) * g.u)
            val f = 0.5f + 0.5f * sin(TAU * g.sp * g.t)
            f4("A", s, f, g.cx, g.bounds.left)
            f4("B", g.i("other").toFloat())
            color4("C", g.col("color"))
        },
        ModType.LENS_DIRT to Port("""
    float4 s = here(p);
    float sc = A.x; float th = A.y; float cs = A.z;
    float sm0 = pow(clamp((gfbm(x / sc, y / sc, 0.0) - 0.45) * 2.2, 0.0, 1.0), 2.0);
    float3 v = vor(x, y, sc * 0.15, 3.0);
    float speck = v.z < 0.25 ? clamp(1.0 - v.x * 6.0, 0.0, 1.0) : 0.0;
    float dirt = clamp(sm0 * 0.8 + speck * 0.7, 0.0, 1.0);
    if (dirt * amt <= 0.002) return half4(content.eval(p));
    float cw = ceil(wh.x / cs); float ch = ceil(wh.y / cs);
    float fx0 = clamp((x + 0.5) / cs - 0.5, 0.0, cw - 1.0); float fy0 = clamp((y + 0.5) / cs - 0.5, 0.0, ch - 1.0);
    float ix = floor(fx0); float iy = floor(fy0); float ax = fx0 - ix; float ay = fy0 - iy;
    float ix1 = min(cw - 1.0, ix + 1.0); float iy1 = min(ch - 1.0, iy + 1.0);
    float bl = mix(mix(cellL(ix, iy, cs), cellL(ix1, iy, cs), ax), mix(cellL(ix, iy1, cs), cellL(ix1, iy1, cs), ax), ay);
    float k = dirt * sm(th * 0.8, 1.0, bl) * amt;
    if (k <= 0.002) return half4(content.eval(p));
    float a = max(s.a, k);
    return o4(s.rgb * s.a / a + B.rgb * k, a);""", CELL_L) { g ->
            val sc = max(4f, (0.05f + g.p("size") * 0.25f) * g.u)
            f4("A", sc, g.p("threshold"), max(4, g.w / 24).toFloat())
            color4("B", g.col("color"))
        },
        ModType.STEAMY_GLASS to Port("""
    float dr = A.x; float q = A.y; float xw = A.z;
    float clear = 0.0;
    if (q >= 0.0 && x < xw) {
        float yc = C.x + sin((x - B.z) / B.w * T) * B.y * 0.25;
        clear = (1.0 - sm(B.y * 0.4, B.y * 0.55, abs(y - yc) + (gnoise(x / (u * 0.02), y / (u * 0.02), 0.0) - 0.5) * B.y * 0.2)) * B.x;
    }
    if (dr > 0.0) {
        float3 v = vor(x, y, u * 0.04, 9.0);
        if (v.z < dr * 0.5) clear = max(clear, clamp((0.18 - v.x) * 12.0, 0.0, 1.0));
    }
    if (clear >= 1.0) return half4(content.eval(p));
    float4 s = here(p);
    float cs = C.y; float cw = ceil(wh.x / cs); float ch = ceil(wh.y / cs);
    float fx0 = clamp((x + 0.5) / cs - 0.5, 0.0, cw - 1.0); float fy0 = clamp((y + 0.5) / cs - 0.5, 0.0, ch - 1.0);
    float ix = floor(fx0); float iy = floor(fy0); float ax = fx0 - ix; float ay = fy0 - iy;
    float ix1 = min(cw - 1.0, ix + 1.0); float iy1 = min(ch - 1.0, iy + 1.0);
    float4 bl = mix(mix(cellC(ix, iy, cs), cellC(ix1, iy, cs), ax), mix(cellC(ix, iy1, cs), cellC(ix1, iy1, cs), ax), ay);
    float fogA = max(bl.a, amt * 0.55);
    float3 frgb = mix(bl.rgb, fc.rgb, clamp(0.35 + 0.4 * amt * (1.0 - bl.a), 0.0, 1.0));
    if (clear <= 0.0) return o4(frgb, fogA);
    return o4(mix(frgb, s.rgb, clear), mix(fogA, s.a, clear));""", "uniform float4 fc;\n$CELL_C") { g ->
            val r = g.scr(); val q = if (g.sp == 0) -1f else g.fr(g.n * g.t)
            val xw = r.left + g.sm(0f, 0.15f, q) * r.width() * 1.1f; val clearK = 1f - g.sm(0.3f, 0.95f, q)
            val cs = max(2, ((0.01f + g.p("blur") * 0.04f) * g.u).toInt())
            f4("A", g.p("drops"), q, xw)
            f4("B", clearK, r.height() * 0.22f, r.left, r.width())
            f4("C", r.centerY(), cs.toFloat())
            color4("fc", g.col("color"))
        },
        // ---- GenFx12a / GenFx12b ----
        ModType.LENS_FRINGE to Port("""
    float2 d = float2(x + 0.5 - A.x, y + 0.5 - A.y);
    float k = A.w * sm(B.x * 0.8, 1.0, length(d) / A.z);
    if (k <= 0.0005) return half4(content.eval(p));
    float4 sg = here(p);
    float4 sr = smz(A.x + d.x * (1.0 + k), A.y + d.y * (1.0 + k));
    float4 sb = smz(A.x + d.x * (1.0 - k), A.y + d.y * (1.0 - k));
    float a = max(sr.a, max(sg.a, sb.a));
    if (a <= 0.0) return half4(0);
    return o4(float3(sr.r * sr.a / a, sg.g * sg.a / a, sb.b * sb.a / a), a);""", SMZ) { g ->
            if (g.amt <= 0f) { f4("A", 0f, 0f, 1f, 0f); return@Port }
            val r = g.scr(); val rr = hypot(r.width(), r.height()) * 0.5f
            val k0 = g.amt * 0.045f * (if (g.sp == 0) 1f else 0.6f + 0.4f * g.pulse())
            f4("A", r.centerX(), r.centerY(), rr, k0)
            f4("B", g.p("center"))
        },
        ModType.UNDERWATER_VIEW to Port("""
    float sx = x + 0.5 + sin(y / A.z * T + A.w) * A.y + sin((x + y) / A.z * T * 0.6 - A.w) * A.y * 0.5;
    float sy = y + 0.5 + cos(x / A.z * T * 0.8 + A.w) * A.y * 0.6;
    float4 s = A.y > 0.0 ? smz(sx, sy) : here(p);
    if (none(s)) return half4(0);
    float depth = clamp((y - B.y) / B.z, 0.0, 1.0);
    float3 o = mix(s.rgb, wc.rgb, clamp(A.x * (0.35 + 0.4 * depth), 0.0, 1.0));
    if (C.y > 0.5) {
        float rx = (x - B.w) / C.x + (y - B.y) / B.z * 0.35;
        float rb = pow(max(0.0, sin(rx * 28.0 + B.x)), 4.0) * (1.0 - depth) * 0.35;
        o += rb;
    }
    return o4(o, s.a);""", "uniform float4 wc;\n$SMZ") { g ->
            val r = g.scr(); val ph = TAU * g.n * g.t
            f4("A", g.p("tint"), g.amt * g.u * 0.012f, g.u * 0.18f, ph)
            f4("B", sin(ph) * 1.2f, r.top, r.height(), r.centerX())
            f4("C", r.width(), b(g.p("rays") > 0.5f))
            color4("wc", g.col("color"))
        },
        ModType.LCD_PRESS to Port("""
    float2 d2 = float2(x + 0.5 - A.y, y + 0.5 - A.z); float d = length(d2);
    float cr = d / (B.x * 0.45); float core = cr > 3.0 ? 0.0 : exp(-cr * cr) * A.w;
    float br = (d - B.y) / (B.x * 0.35); float band = abs(br) > 3.0 ? 0.0 : exp(-br * br) * B.z;
    if (core + band < 0.003) return half4(content.eval(p));
    float pull = 1.0 - core * 0.12 * A.x;
    float4 s = smz(A.y + d2.x * pull, A.z + d2.y * pull);
    float ph = d / (B.x * 0.12); float bk = band * A.x * 0.55; float dk = core * A.x * 0.8;
    float a = max(s.a, min(1.0, bk * 0.8 + core * A.x * 0.7));
    if (a <= 0.0) return half4(0);
    float3 rb = float3(0.5 + 0.5 * sin(ph), 0.5 + 0.5 * sin(ph + 2.1), 0.5 + 0.5 * sin(ph + 4.2));
    return o4((s.rgb * s.a * (1.0 - dk) + rb * bk) / a, a);""", SMZ) { g ->
            if (g.amt <= 0f) { f4("B", 1f, 1f, 0f); return@Port }
            val r = g.scr(); val q = g.fr(g.n * g.t); val cyc = kotlin.math.floor(g.n * g.t).toInt() % g.n
            val px = if (g.p("follow") > 0.5f) g.cx else r.left + (0.25f + 0.5f * g.hash(cyc, 1)) * r.width()
            val py = if (g.p("follow") > 0.5f) g.cy else r.top + (0.25f + 0.5f * g.hash(cyc, 2)) * r.height()
            val press = if (q < 0.6f) sin(PIF * q / 0.6f) else 0f
            val rad = (0.05f + g.p("size") * 0.25f) * min(r.width(), r.height())
            val ring = rad * (0.4f + 1.6f * g.cl(q / 0.8f)); val ringFade = 1f - g.sm(0.5f, 0.95f, q)
            f4("A", g.amt, px, py, press)
            f4("B", rad, ring, ringFade)
        },
        ModType.PEEPHOLE to Port("""
    float2 dd = float2(x + 0.5 - A.y, y + 0.5 - A.z); float d = length(dd) / A.x;
    if (d >= 1.0) {
        if (d < 1.07) return o4(mix(float3(107.0, 90.0, 58.0) / 255.0, dc.rgb, sm(1.0, 1.07, d)), 1.0);
        return o4(dc.rgb, 1.0);
    }
    float f = d < 1e-4 ? 0.0 : pow(d, A.w - 1.0) * 1.7;
    float4 s = smz(A.y + dd.x * f, A.z + dd.y * f);
    float dk = sm(0.65, 1.0, d) * 0.7;
    if (none(s)) return dk > 0.01 ? o4(float3(0.0), dk) : half4(0);
    return o4(mix(s.rgb, float3(0.0), dk), s.a);""", "uniform float4 dc;\n$SMZ") { g ->
            val r = g.scr(); val rr = min(r.width(), r.height()) * (0.3f + 0.2f * g.p("size"))
            val ox = r.centerX() + (if (g.sp == 0) 0f else g.osc(g.n) * rr * 0.03f)
            val oy = r.centerY() + (if (g.sp == 0) 0f else g.osc(g.n, 0.25f) * rr * 0.02f)
            f4("A", rr, ox, oy, 1f + g.amt * 1.5f)
            color4("dc", g.col("color") or (0xFF shl 24))
        },
        // ---- GenFx14d ----
        ModType.RAIN_SOAKED to Port("""
    float4 c = here(p);
    float4 o = none(c) ? float4(0.0) : float4(clamp(sat(c.rgb, 1.0 + 0.25 * amt) * (1.0 - 0.22 * amt), 0.0, 1.0) * c.a, c.a);
    float cs = A.x;
    float cx0 = floor((x + 0.5) / cs); float cy0 = floor((y + 0.5) / cs);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float ci = cx0 + float(i); float cj = cy0 + float(j);
            if (ci < 0.0 || cj < 0.0) continue;
            if (ghash(ci, cj, 1.0) > 0.35) continue;
            float bx = (ci + ghash(ci, cj, 2.0)) * cs; float by = (cj + ghash(ci, cj, 3.0)) * cs;
            float r = cs * 0.2 * (0.5 + ghash(ci, cj, 4.0));
            if (abs(x + 0.5 - bx) >= r || abs(y + 0.5 - by) >= r) continue;
            float4 sc = at(floor(bx), floor(by));
            if (a8(sc) <= 128.5) continue;
            float4 bp = ballPx(x + 0.5, y + 0.5, bx, by, r, mix(sc.rgb, float3(1.0), 0.35), mix(sc.a, 1.0, 0.35), 0.7, 1.0);
            o = bp + o * (1.0 - bp.a);
        }
    }
    bool solidHere = a8(c) > 128.5;
    for (int k = 0; k < 30; k++) {
        if (float(k) >= A.y) break;
        float4 d = rd[k];
        if (d.w < 0.5) continue;
        float dx = x - d.x;
        if (solidHere && abs(dx) <= 1.0 && y >= tr(d.y - d.z) && y < tr(d.y)) {
            float f = 0.2 * (1.0 - (d.y - y) / d.z) * (1.0 - abs(dx) * 0.5);
            o = float4(mix(o.rgb, float3(o.a), clamp(f, 0.0, 1.0)), o.a);
        }
        if (abs(x + 0.5 - (d.x + 0.5)) < A.z && abs(y + 0.5 - d.y) < A.z) {
            float4 sc = at(d.x, tr(d.y));
            if (a8(sc) > 128.5) {
                float4 bp = ballPx(x + 0.5, y + 0.5, d.x + 0.5, d.y, A.z, mix(sc.rgb, float3(1.0), 0.4), mix(sc.a, 1.0, 0.4), 0.85, 1.0);
                o = bp + o * (1.0 - bp.a);
            }
        }
    }
    return half4(o);""", "uniform float4 rd[30];\n$BALL") { g ->
            val cs = max(4f, (0.02f + g.p("size") * 0.05f) * g.u); val nr = min(30, g.i("count")); val bb = g.bounds
            val rd = FloatArray(120)
            for (k in 0 until nr) {
                val x = (bb.left + g.hash(k, 5) * bb.width()).toInt(); val q = g.fr(g.n * g.t + g.hash(k, 6))
                if (x !in 0 until g.w) continue
                rd[k * 4] = x.toFloat(); rd[k * 4 + 1] = bb.top + q * bb.height(); rd[k * 4 + 2] = bb.height() * 0.35f; rd[k * 4 + 3] = 1f
            }
            setFloatUniform("rd", rd)
            f4("A", cs, nr.toFloat(), cs * 0.28f)
        },
        ModType.DOWNPOUR to Port("""
    float4 c = here(p);
    float4 o = none(c) ? float4(0.0) : float4(clamp(c.rgb * (1.0 - 0.18 * amt), 0.0, 1.0) * c.a, c.a);
    if (mod(x, A.x) < 0.5) {
        for (int d = 0; d < 2; d++) {
            if (ghash(x, float(d), 1.0) > amt) continue;
            float y0 = fract(C.y + ghash(x, float(d), 2.0)) * (wh.y + A.y) - A.y;
            float k = y - floor(y0);
            if (k >= 0.0 && k < floor(A.y)) {
                float a = 0.45 * k / A.y;
                o = float4(B.rgb * a, a) + o * (1.0 - a);
            }
        }
    }
    float cell = A.z; float sr = A.w; float rr = max(0.8, sr * 0.12);
    float reach = sr * 1.2 + rr + 1.0;
    float ciLo = floor((x - reach) / cell);
    for (int q = 0; q < 8; q++) {
        float ci = ciLo + float(q);
        if (ci < 0.0) continue;
        float xc = floor(ci * cell + cell * 0.5);
        if (xc >= wh.x || abs(xc - x) > reach) continue;
        float ys = max(1.0, floor(y - rr - 1.0));
        float prev = a8(at(xc, ys - 1.0));
        for (int r = 0; r < 72; r++) {
            float ye = ys + float(r);
            if (ye > y + sr * 0.9 + rr + 1.0 || ye >= wh.y) break;
            float cur = a8(at(xc, ye));
            if (cur > 128.5 && prev <= 128.5) {
                float key = floor(ye / 6.0);
                if (ghash(ci, key, 3.0) <= C.x) {
                    float ph = fract(C.y + ghash(ci, key, 4.0));
                    if (ph <= 0.3) {
                        float e = ph / 0.3;
                        for (int si = 0; si < 2; si++) {
                            float sg = si == 0 ? -1.0 : 1.0;
                            for (int j = 0; j < 3; j++) {
                                float px = xc + sg * e * sr * (0.6 + float(j) * 0.3);
                                float py = ye - sin(PI * e) * sr * (0.9 - float(j) * 0.2);
                                float4 bp = ballPx(x + 0.5, y + 0.5, px, py, rr, B.rgb, 1.0, (1.0 - e) * 0.9, 0.5);
                                o = bp + o * (1.0 - bp.a);
                            }
                        }
                    }
                }
            }
            prev = cur;
        }
    }
    return half4(o);""", BALL) { g ->
            val gap = max(2, (g.u * 0.012f).toInt()).toFloat(); val ln = max(4f, g.u * 0.06f)
            val cell = max(3f, g.u * 0.03f); val sr = max(2f, g.u * 0.025f)
            f4("A", gap, ln, cell, sr)
            color4("B", g.col("color"))
            f4("C", g.p("dense"), g.n * g.t * 3f)
        },
        ModType.COLOR_BACKDROP to Port("""
    float4 c = float4(content.eval(p));
    if (c.a >= 254.5 / 255.0) return half4(c);
    float bl = bnd.x; float bt = bnd.y; float bw = bnd.z - bnd.x; float bh = bnd.w - bnd.y;
    float bx = bl + bw * 0.5; float by = bt + bh * 0.5;
    float3 c0 = quadCol(bl, bt, bw * 0.5, bh * 0.5); float3 c1 = quadCol(bx, bt, bw * 0.5, bh * 0.5);
    float3 c2 = quadCol(bl, by, bw * 0.5, bh * 0.5); float3 c3 = quadCol(bx, by, bw * 0.5, bh * 0.5);
    float tw = 0.0; float3 acc = float3(0.0);
    float wt0 = 1.0 / ((x - A.x) * (x - A.x) + (y - B.x) * (y - B.x) + C.z); tw += wt0; acc += c0 * wt0;
    float wt1 = 1.0 / ((x - A.y) * (x - A.y) + (y - B.y) * (y - B.y) + C.z); tw += wt1; acc += c1 * wt1;
    float wt2 = 1.0 / ((x - A.z) * (x - A.z) + (y - B.z) * (y - B.z) + C.z); tw += wt2; acc += c2 * wt2;
    float wt3 = 1.0 / ((x - A.w) * (x - A.w) + (y - B.w) * (y - B.w) + C.z); tw += wt3; acc += c3 * wt3;
    return half4(half3(c.rgb + (acc / tw) * (1.0 - c.a)), 1.0);""", QUAD) { g ->
            val bb = g.bounds; val bx = bb.centerX(); val by = bb.centerY()
            val ph = TAU * g.n * g.t * (if (g.sp == 0) 0f else 1f)
            val px = FloatArray(4); val py = FloatArray(4)
            for (k in 0 until 4) {
                px[k] = bx + bb.width() * 0.55f * kotlin.math.cos(ph + k * PIF / 2f + 0.3f)
                py[k] = by + bb.height() * 0.5f * sin(ph * (if (k % 2 == 0) 1f else -1f) + k * PIF / 2f)
            }
            f4("A", px[0], px[1], px[2], px[3]); f4("B", py[0], py[1], py[2], py[3])
            f4("C", g.amt * 0.5f, g.p("sat"), (g.w * g.w + g.h * g.h) * 0.02f + 1f)
        },
    )
}
