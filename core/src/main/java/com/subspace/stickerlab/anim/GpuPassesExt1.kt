package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pass ports ([GpuPasses] body format: `x`, `y` = the pixel, `p` = its center, returns the premultiplied
 * result) of the camera / film passes of `ext/Filter1Fx.kt` and `ext/Filter2Fx.kt`. The box blurs are the
 * sparse-tap triangle of [GpuPasses.PLIB]'s blurLum, of the (alpha-weighted) colors.
 */
object GpuPassesExt1 {
    private const val F1 = """
float f1Curve(float v, float k) { float q = clamp(v, 0.0, 1.0); return v + (q * q * (3.0 - 2.0 * q) - q) * k; }
float4 f1Fin(float4 c, float3 v, float k) { return float4(c.rgb + (v - c.rgb) * k, c.a); }
float f1d2(float x, float y) { float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad; return dx * dx + dy * dy; }
float smk(float e0, float e1, float v) { float k = clamp((v - e0) / (e1 - e0), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
// the alpha-weighted blurred color around (x, y) (Gx.blurRgb); alpha < 0: nothing there, use the pixel's own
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
                    float4 v = atc(x + ox, y + oy);
                    sum += wt * float4(v.rgb * v.a, v.a); ws += wt;
                }
            }
        }
    }
    sum /= max(ws, 1e-6);
    return sum.a > 1e-4 ? float4(sum.rgb / sum.a, sum.a) : float4(0.0, 0.0, 0.0, -1.0);
}
float m2b(float a, float b) { return mod(2.0 * a + 3.0 * b, 4.0); }
// the 4 x 4 Bayer matrix (0..15)
float bay4(float x, float y) { return 4.0 * m2b(mod(x, 2.0), mod(y, 2.0)) + m2b(mod(floor(x / 2.0), 2.0), mod(floor(y / 2.0), 2.0)); }
float3 blurOf(float x, float y, float r, float3 own) { float4 b = blurPm(x, y, r); return b.a < 0.0 ? own : b.rgb; }
"""

    /** A blur of a field made of the taps' straight colors: [expr] uses `v`. */
    private fun blurField(name: String, expr: String) = """
float $name(float x, float y, float r) {
    float stp = max(1.0, r * 0.5); float n = floor(2.0 * r / stp + 1e-3); float rw = 2.0 * r + 1.0;
    float sum = 0.0; float ws = 0.0;
    for (int j = -4; j <= 4; j++) {
        float oy = float(j) * stp;
        if (abs(float(j)) <= n) {
            for (int i = -4; i <= 4; i++) {
                float ox = float(i) * stp;
                if (abs(float(i)) <= n) {
                    float wt = max(0.0, rw - abs(ox)) * max(0.0, rw - abs(oy));
                    float4 v = atc(x + ox, y + oy);
                    sum += wt * ($expr); ws += wt;
                }
            }
        }
    }
    return sum / max(ws, 1e-6);
}
"""

    private fun pfbm(x: String, y: String, s: Int) =
        "(gnoise($x, $y, ${s}.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, ${s + 7}.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, ${s + 13}.0) * 0.14)"

    private const val ZX = """
float3 zxPick(float3 q, float v255) {
    float best = 1e9; float3 bc = float3(0.0);
    for (int k = 0; k < 8; k++) {
        float fk = float(k);
        float3 c = float3(mod(floor(fk / 2.0), 2.0), mod(floor(fk / 4.0), 2.0), mod(fk, 2.0)) * v255;
        float3 d = c - q;
        float dd = 2.0 * d.x * d.x + 4.0 * d.y * d.y + 3.0 * d.z * d.z;
        if (dd < best) { best = dd; bc = c; }
    }
    return bc;
}
"""

    private fun lcd() = Port("""
    float cell = A.x;
    float cxi = floor(x / cell); float cyi = floor(y / cell);
    float x0 = cxi * cell; float y0 = cyi * cell;
    float4 avg = blockAvg(x0, y0, cell);
    float al = a8(avg);
    if (al <= 8.0) return half4(0);
    float v = lum(avg.rgb);
    if (A.z > 0.0 && cxi > 0.0) {
        float4 pv = blockAvg(x0 - cell, y0, cell);
        if (a8(pv) > 8.0) v = v * (1.0 - A.z * 0.5) + lum(pv.rgb) * A.z * 0.5;
    }
    v = 0.5 + (v - 0.5) * (1.0 + A.w * 1.5) + B.x;
    if (B.y > 0.0) v += ((bay4(cxi, cyi) + 0.5) / 16.0 - 0.5) * B.y;
    v = clamp(v, 0.0, 1.0);
    if (B.z > 0.5) v = 1.0 - v;
    int bi = int(min(3.0, floor(v * 4.0)));
    float3 base = pal4[0].rgb;
    for (int q = 1; q < 4; q++) { if (q == bi) base = pal4[q].rgb; }
    bool edge = cell >= 3.0 && (x == x0 || y == y0);
    if (edge && A.y > 0.0) base = mix(base, pal4[0].rgb, min(A.y * 0.6, 1.0));
    return o4(base, avg.a);""", "uniform float4 pal4[4];\n") { g ->
        val a = FloatArray(16)
        for (i in 0 until 4) {
            val c = g.col("c$i")
            a[i * 4] = ((c shr 16) and 0xFF) / 255f; a[i * 4 + 1] = ((c shr 8) and 0xFF) / 255f; a[i * 4 + 2] = (c and 0xFF) / 255f; a[i * 4 + 3] = 1f
        }
        setFloatUniform("pal4", a)
        f4("B", g.p("bright") * 0.4f, g.p("dither") * 0.3f, b(g.i("invert") != 0))
    }

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.SUPER8_HOME to Port("""
    float4 s0 = here(p);
    if (none(s0)) return half4(0);
    float sa = 0.0; float3 sc = float3(0.0);
    for (int q = 0; q < 5; q++) {
        float ox = q == 1 ? -A.z : (q == 2 ? A.z : 0.0); float oy = q == 3 ? -A.z : (q == 4 ? A.z : 0.0);
        float4 v = smp(x + 0.5 - A.x + ox, y + 0.5 - A.y + oy);
        sa += v.a; sc += v.rgb * v.a;
    }
    if (sa <= 0.5 / 255.0) return half4(0);
    float4 s = float4(sc / sa, sa / 5.0);
    float l = lum(s.rgb);
    float3 v = l + (s.rgb - l) * 0.78;
    v = float3((0.05 + v.r * 0.92 + 0.05) * A.w, (0.04 + v.g * 0.92 + 0.01) * A.w, (0.05 + v.b * 0.9 - 0.04) * A.w);
    float vg = 1.0 - B.y * smk(0.3, 1.2, f1d2(x, y));
    float4 o = f1Fin(s, v * vg, B.x);
    return o4(o.rgb, o.a);""", F1) { g ->
            val st = if (g.sp == 0) 0 else g.step(g.n * 6)
            val on = if (g.sp == 0) 0f else 1f; val wv = on * g.p("weave")
            f4("A", (g.hash(st, 2) - 0.5f) * 0.006f * g.u * wv, (g.hash(st, 3) - 0.5f) * 0.006f * g.u * wv,
                max(1f, (0.002f + g.p("blur") * 0.008f) * g.u), 1f + (g.hash(st, 1) - 0.5f) * 0.35f * on * g.p("flick"))
            f4("B", g.amt, g.p("vignette"))
        },
        EffectType.CINESTILL_HALO to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float hl = haloBlur(x, y, A.x) * 2.2 * A.w * B.x;
    float3 o = s.rgb + float3(-0.02 * A.w, 0.0, 0.04 * A.w) * B.y + haloC.rgb * hl;
    return o4(o, s.a);""", F1 + blurField("haloBlur", "(v.a < 0.5 / 255.0 ? 0.0 : max(0.0, (lum(v.rgb) - A.y) * A.z))") + "uniform float4 haloC;\n") { g ->
            val th = g.p("thresh")
            f4("A", max(1, ((0.004f + g.p("radius") * 0.03f) * g.u + 0.5f).toInt()).toFloat(), th, 1f / max(0.05f, 1f - th), g.amt)
            f4("B", g.p("power"), g.p("cool"))
            color4("haloC", g.col("halo"))
        },
        EffectType.HDR_OVERCOOK to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float l = lum(s.rgb);
    float l2 = l + (l - blurLum(x, y, A.x, 0.0)) * A.y;
    float3 v = pow(clamp(l2 + (s.rgb - l) * A.w, 0.0, 1.0), float3(B.x));
    float4 o = f1Fin(s, v, A.z);
    return o4(o.rgb, o.a);""", F1) { g ->
            f4("A", max(2, ((0.004f + g.p("radius") * 0.03f) * g.u + 0.5f).toInt()).toFloat(), 1f + g.p("gain") * 2.2f, g.amt, g.p("sat"))
            f4("B", 0.9f * 2f.pow(-g.p("bright")))
        },

        EffectType.NIGHT_MODE_MUSH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float3 bl = blurOf(x, y, A.x, s.rgb);
    float k = clamp(A.z * (0.35 + 0.65 * (1.0 - lum(s.rgb))), 0.0, 1.0) * 0.9;
    float3 v = mix(s.rgb, bl, k);
    float l = dot(v, float3(0.299, 0.587, 0.114));
    float q = A.y * A.z * 0.5 * (1.0 - l) * (1.0 - l);
    v += (1.0 - v) * q * float3(1.0, 1.0, 1.05);
    v += float3(A.w * 0.08, 0.0, -A.w * 0.12);
    float hx = floor(x / 2.0); float hy = floor(y / 2.0);
    v += (float3(ghash(hx, hy, 1.0), ghash(hx, hy, 2.0), ghash(hx, hy, 3.0)) - 0.5) * B.x * (1.2 - l);
    return o4(v, s.a);""", F1) { g -> f4("A", max(1, ((0.003f + g.p("smear") * 0.014f) * g.u).roundToInt()).toFloat(), g.p("lift"), g.amt, g.p("warm")); f4("B", g.p("noise") * 0.3f) },
        EffectType.PORTRAIT_MODE_FAKE to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float3 bl = blurOf(x, y, A.x, s.rgb);
    float dx = (x - ctr.x) / A.y; float dy = (y - ctr.y) / A.z;
    float d0 = length(float2(dx, dy));
    if (B.w > 1.5) d0 = min(length(float2(dx / 0.55, (dy + 0.45) / 0.55)), length(float2(dx, (dy - 1.0) / 0.95)));
    else if (B.w > 0.5) d0 = max(abs(dx), abs(dy));
    float d = d0 + (${pfbm("x / B.y", "y / B.y", 3)} - 0.5) * A.w * 0.7;
    float k = smk(1.0 - B.x, 1.0 + B.x, d);
    if (C.x > 0.5) k = 1.0 - k;
    return o4(mix(s.rgb, bl, k * B.z) * (1.0 - C.y * k), s.a);""", F1) { g ->
            val sz = g.p("size")
            f4("A", max(1, ((0.006f + g.amt * 0.03f) * g.u).roundToInt()).toFloat(), max(1f, g.bounds.width() * (0.12f + 0.4f * sz)), max(1f, g.bounds.height() * (0.16f + 0.45f * sz)), g.p("err"))
            f4("B", 0.04f + g.p("soft") * 0.4f, max(2f, 0.18f * g.u), g.amt, g.i("shape").toFloat())
            f4("C", b(g.i("swap") != 0), g.p("dark") * 0.7f)
        },
        EffectType.BEAUTY_SMOOTH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float3 bl = blurOf(x, y, A.x, s.rgb);
    float bll = dot(bl, float3(0.299, 0.587, 0.114));
    float keep = smk(A.y * 0.5, A.y * 1.5, abs(lum(s.rgb) - bll));
    float k = A.w * (1.0 - keep * (1.0 - A.z * 0.6));
    float q = B.x * A.w * 0.15;
    float3 v = mix(s.rgb, bl, k);
    return o4(v + (glowC.rgb - v) * q * float3(1.05, 1.0, 0.9) + B.y * float3(1.0, -0.35, 0.2), s.a);""", F1 + "uniform float4 glowC;\n") { g ->
            val over = g.p("over")
            f4("A", max(1, ((0.004f + over * 0.014f) * g.u).roundToInt()).toFloat(), 0.04f + over * 0.25f, over, g.amt)
            f4("B", g.p("glow"), g.p("rosy") * 0.14f)
            color4("glowC", g.col("glowC"))
        },
        EffectType.AUTO_SHARPEN_CRUNCH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float3 bl = blurOf(x, y, A.x, s.rgb);
    float3 df = s.rgb - bl;
    if (B.x > 0.5) df = float3(lum(df));
    if (A.w > 1.5) df = min(df, float3(0.0)); else if (A.w > 0.5) df = max(df, float3(0.0));
    float3 v = s.rgb + df * A.y;
    return o4(0.5 + (v - 0.5) * A.z, s.a);""", F1) { g ->
            f4("A", max(1, ((0.002f + g.p("halo") * 0.014f) * g.u).roundToInt()).toFloat(), 1f + g.amt * 5f, 1f + g.p("crunch") * 0.7f, g.i("side").toFloat())
            f4("B", b(g.i("luma") != 0))
        },
        EffectType.DIGITAL_MUSH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float nx; float ny;
    if (B.y > 0.5) {
        float a = T * B.w * t;
        nx = gnoise(x / A.w + 1.5 * cos(a), y / A.w + 1.5 * sin(a), 1.0);
        ny = gnoise(x / A.w + 1.5 * cos(a), y / A.w + 1.5 * sin(a), 2.0);
    } else { nx = gnoise(x / A.w, y / A.w, 1.0); ny = gnoise(x / A.w, y / A.w, 2.0); }
    float sx = clamp(floor(x + (nx - 0.5) * 2.0 * B.x * C.x + 0.5), 0.0, wh.x - 1.0);
    float sy = clamp(floor(y + (ny - 0.5) * 2.0 * B.x * C.y + 0.5), 0.0, wh.y - 1.0);
    if (none(at(sx, sy))) { sx = x; sy = y; }
    float3 bl = blurOf(sx, sy, A.x, at(sx, sy).rgb);
    float q = B.z * 0.8;
    float3 post = floor(bl * (A.y - 1.0) + 0.5) * A.z;
    float3 r = mix(bl, post, q);
    float rl = lum(r); r = rl + (r - rl) * C.z;
    return o4(mix(s.rgb, r, B.z), s.a);""", F1) { g ->
            val lv = g.i("levels").coerceAtLeast(2)
            f4("A", max(1, ((0.003f + g.p("size") * 0.012f) * g.u).roundToInt()).toFloat(), lv.toFloat(), 1f / (lv - 1), max(2f, (0.02f + g.p("size") * 0.08f) * g.u))
            f4("B", (0.01f + g.amt * 0.03f) * g.u, b(g.sp != 0), g.amt, g.n.toFloat())
            f4("C", if (g.i("dir") == 2) 0f else 1f, if (g.i("dir") == 1) 0f else 1f, g.p("sat"))
        },
        EffectType.RED_EYE_FLASH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float small = blurLum(x, y, A.x, 1.0); float large = blurLum(x, y, A.x * 3.0, 1.0);
    float e = clamp((small - large - A.y * 0.5) * 6.0, 0.0, 1.0) * smk(A.w, A.w + 0.35, small) * A.z;
    if (e <= 0.0) return o4(s.rgb, s.a);
    float3 m = mix(s.rgb, redC.rgb, min(e, 1.0));
    return o4(m + float3(e * 0.15, 0.0, 0.0), s.a);""", F1 + "uniform float4 redC;\n") { g ->
            f4("A", max(1, ((0.003f + g.p("size") * 0.012f) * g.u).roundToInt()).toFloat(), 0.02f + g.p("thresh") * 0.2f, g.amt * (if (g.sp == 0) 1f else if (g.i("timing") == 1) g.flashPop(g.fr(g.n * g.t)) else g.pulse(g.n)), g.p("floor"))
            color4("redC", g.col("red"))
        },
        EffectType.GB_GREEN to lcd().let { l -> Port(l.body, l.decl + F1) { g ->
            l.set(this, g)
            val cell = max(2, ((0.004f + g.p("size") * 0.02f) * g.u).toInt())
            f4("A", cell.toFloat(), g.p("grid"), g.p("ghost"), g.p("contrast"))
        } },
        EffectType.GB_POCKET to lcd().let { l -> Port(l.body, l.decl + F1) { g ->
            l.set(this, g)
            val cell = max(2, ((0.003f + g.p("size") * 0.02f) * g.u).toInt())
            f4("A", cell.toFloat(), g.p("grid"), g.p("ghost"), g.p("contrast"))
        } },
        EffectType.ZX_CLASH to Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float cw = A.x; float ch = A.w;
    float x0 = floor(x / cw) * cw; float y0 = floor(y / ch) * ch;
    float x1 = min(wh.x, x0 + cw); float y1 = min(wh.y, y0 + ch);
    float stx = max(1.0, floor(cw / 8.0)); float sty = max(1.0, floor(ch / 8.0));
    float sl = 0.0; float cnt = 0.0; float mx = 0.0;
    for (int j = 0; j < 16; j++) {
        float yy = y0 + float(j) * sty; if (yy >= y1) break;
        for (int i = 0; i < 16; i++) {
            float xx = x0 + float(i) * stx; if (xx >= x1) break;
            float4 v = at(xx, yy);
            if (a8(v) >= 8.0) { float l = lum(v.rgb); sl += l; cnt += 1.0; mx = max(mx, l); }
        }
    }
    if (cnt < 0.5) return half4(0);
    float ml = sl / cnt;
    float3 ds = float3(0.0); float dn = 0.0; float3 hs = float3(0.0); float hn = 0.0;
    for (int j = 0; j < 16; j++) {
        float yy = y0 + float(j) * sty; if (yy >= y1) break;
        for (int i = 0; i < 16; i++) {
            float xx = x0 + float(i) * stx; if (xx >= x1) break;
            float4 v = at(xx, yy);
            if (a8(v) >= 8.0) { if (lum(v.rgb) < ml) { ds += floor(v.rgb * 255.0 + 0.5); dn += 1.0; } else { hs += floor(v.rgb * 255.0 + 0.5); hn += 1.0; } }
        }
    }
    if (dn < 0.5) { ds = hs; dn = hn; }
    if (hn < 0.5) { hs = ds; hn = dn; }
    float v255 = mx > 1.05 - A.z * 0.6 ? 255.0 : 215.0;
    float3 ink = zxPick(floor(ds / dn), v255); float3 pap = zxPick(floor(hs / hn), v255);
    float3 s8 = floor(s.rgb * 255.0 + 0.5);
    float3 di = s8 - ink; float3 dp = s8 - pap;
    float3 ip = ink - pap;
    float off = ((bay4(x, y) + 0.5) / 16.0 - 0.5) * B.x * dot(ip, ip);
    float3 pick = dot(di, di) < dot(dp, dp) + off ? ink : pap;
    return o4(mix(s.rgb, pick / 255.0, min(A.y, 1.0)), s.a);""", F1 + ZX) { g ->
            val cell = max(2, ((0.006f + g.p("size") * 0.03f) * g.u).toInt())
            f4("A", (if (g.i("shape") == 1) cell * 2 else cell).toFloat(), g.amt, g.p("bright"), (if (g.i("shape") == 2) cell * 2 else cell).toFloat())
            f4("B", g.p("dither"))
        },
    )
}
