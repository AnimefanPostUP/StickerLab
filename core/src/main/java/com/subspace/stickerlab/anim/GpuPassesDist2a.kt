package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.floor
import kotlin.math.max

/** distance-based passes of GenFx14a (outlines) */
object GpuPassesDist2a {
    /** helpers: straight color [c] with alpha [a] over the premultiplied [s]; a shaded ball (premultiplied). */
    private const val LIB2A = """
float4 ovc(float4 s, float3 c, float a) { float k = clamp(a, 0.0, 1.0); return float4(c * k, k) + s * (1.0 - k); }
float4 ballP(float px, float py, float bx, float by, float r, float3 col, float ca, float alpha, float gloss) {
    if (r < 0.5 || alpha <= 0.0) return float4(0.0);
    float dx = (px - bx) / r; float dy = (py - by) / r;
    float d2 = dx * dx + dy * dy;
    if (d2 >= 1.0) return float4(0.0);
    float z = sqrt(1.0 - d2);
    float lit = 0.45 + 0.55 * clamp(-0.45 * dx - 0.55 * dy + 0.7 * z, 0.0, 1.0);
    float sx = dx + 0.35; float sy = dy + 0.4;
    float spec = gloss * clamp(1.0 - (sx * sx + sy * sy) * 9.0, 0.0, 1.0);
    float edge = clamp((1.0 - sqrt(d2)) * r, 0.0, 1.0);
    float k = clamp(alpha * edge * ca, 0.0, 1.0);
    return float4(clamp(col * lit + spec, 0.0, 1.0) * k, k);
}
"""

    private fun c(g: Gx, k: String) = g.col(k)

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.CRYSTAL_SPIKES to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y);
    float maxL = A.x;
    if (dd <= 0.0 || dd > maxL) return half4(s);
    float a = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * A.y;
    float j = floor(a); float sf = a - j;
    float grow = sp == 0.0 ? 1.0 : 0.8 + 0.2 * sin(T * (A.z * t + ghash(j, 4.0, 0.0)));
    float lj = maxL * mix(0.35 + 0.65 * ghash(j, 5.0, 0.0), 1.0, B.y) * grow;
    float prof = pow(max(1e-5, 1.0 - abs(sf * 2.0 - 1.0)), B.x);
    float reach = lj * prof;
    if (dd > reach) return half4(s);
    float q = dd / lj;
    float3 cc = mix(c1.rgb, c2.rgb, clamp(q, 0.0, 1.0));
    cc = clamp(cc * (sf < 0.5 ? B.z : B.w), 0.0, 1.0);
    float shim = sp == 0.0 ? 0.0 : clamp(1.0 - abs(fract(q - A.z * t + ghash(j, 6.0, 0.0)) - 0.5) * 8.0, 0.0, 1.0) * 0.5;
    cc = mix(cc, float3(1.0), shim);
    return half4(ovc(s, cc, 0.92 * clamp(reach - dd + 0.5, 0.0, 1.0)));""", "uniform float4 c1;\nuniform float4 c2;\n$LIB2A") { g ->
            f4("A", max(3f, (0.04f + g.p("size") * 0.25f) * g.u), g.i("count").toFloat(), g.n.toFloat())
            f4("B", g.p("sharp"), g.p("even"), 1f + 0.15f * g.p("facet"), 1f - 0.25f * g.p("facet"))
            color4("c1", c(g, "a")); color4("c2", c(g, "b"))
        }, outside = true) { max(3f, (0.04f + p("size") * 0.25f) * u) + 2f },

        EffectType.PEARL_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float sz = A.x; float gap = A.y; float sh = A.z;
    float px = x + 0.5; float py = y + 0.5;
    float j0 = floor((py - B.y) / sz - 0.5);
    for (int jj = 0; jj < 2; jj++) {
        float j = j0 + float(jj);
        float par = mod(j, 2.0);
        float i0 = floor((px - B.x) / sz - 0.5 - 0.5 * par);
        for (int ik = 0; ik < 2; ik++) {
            float ii = i0 + float(ik);
            float bx = B.x + (ii + 0.5 + par * 0.5) * sz; float by = B.y + (j + 0.5) * sz;
            if (bx < 0.0 || bx >= wh.x || by < 0.0 || by >= wh.y) continue;
            float dc = dist(floor(bx), floor(by));
            if (dc < gap + sz * 0.3 || dc > gap + sz * 1.1 + B.z) continue;
            float4 pb = mod(ii, 2.0) < 0.5 ? c1 : c2;
            float3 pc = mix(pb.rgb, hsv2rgb(fract(ghash(ii, j, 0.0) + t), 0.25, 1.0), B.w);
            float pa = mix(pb.a, 1.0, B.w);
            float4 bl = ballP(px, py, bx + sh * sz * 0.2, by, sz * 0.48, pc, pa, 1.0, 0.95);
            s = bl + s * (1.0 - bl.a);
        }
    }
    return half4(s);""", LIB2A + "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            val s = max(3f, (0.015f + g.p("size") * 0.05f) * g.u); val gap = g.p("gap") * s
            f4("A", s, gap, if (g.sp == 0) 0f else 0.25f * g.osc(g.n))
            f4("B", g.frame.left, g.frame.top, (g.i("rows") - 1) * s, g.p("tint"))
            color4("c2", c(g, if (g.i("two") == 1) "color2" else "color"))
            color4("c1", c(g, "color"))
        }, outside = true) {
            val s = max(3f, (0.015f + p("size") * 0.05f) * u); p("gap") * s + s * 1.6f + (i("rows") - 1) * s
        },

        EffectType.ZIGZAG_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y);
    if (dd <= 0.0 || dd >= A.w) return half4(s);
    float v = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x); float sf = fract(v * A.x - sp * t);
    float big = C.x > 0.0 ? 1.0 - C.x * (0.5 + 0.5 * sin(T * 11.0 * v) * cos(T * 4.0 * v)) : 1.0;
    float o = B.x + A.y * big * (B.y < 0.5 ? 1.0 - abs(sf * 2.0 - 1.0) : (B.y < 1.5 ? 0.5 - 0.5 * cos(T * sf) : sin(T * 0.5 * sf)));
    if (C.y > 0.0) s = ovc(s, c3.rgb, clamp(o - dd + 0.5, 0.0, 1.0) * C.y);
    float a = clamp(A.z * 0.5 + 0.5 - abs(dd - o), 0.0, 1.0);
    s = ovc(s, c1.rgb, a);
    if (B.z > 0.0) s = ovc(s, c2.rgb, clamp(A.z * 0.5 + 0.5 - abs(dd - o - B.z), 0.0, 1.0));
    return half4(s);""", "uniform float4 c1;\nuniform float4 c2;\nuniform float4 c3;\n$LIB2A") { g ->
            val amp = max(1f, (0.006f + g.p("size") * 0.04f) * g.u); val lw = max(1f, (0.003f + g.p("width") * 0.012f) * g.u)
            val base = lw + amp * 0.3f + g.p("gap") * 0.08f * g.u; val step2 = if (g.i("two") == 1) lw * 1.6f + amp * 0.4f else 0f
            f4("A", g.i("count").toFloat(), amp, lw, base + amp + lw + 2f + step2)
            f4("B", base, g.i("shape").toFloat(), step2)
            f4("C", g.p("mess"), g.p("filled")); color4("c3", c(g, "fill"))
            color4("c2", c(g, "color2"))
            color4("c1", c(g, "color"))
        }, outside = true) {
            val amp = max(1f, (0.006f + p("size") * 0.04f) * u); val lw = max(1f, (0.003f + p("width") * 0.012f) * u)
            lw + amp * 0.3f + amp + lw + 2f + p("gap") * 0.08f * u + (if (i("two") == 1) lw * 1.6f + amp * 0.4f else 0f)
        },

        EffectType.STITCH_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y);
    if (dd <= 0.0) return half4(s);
    float inset = A.x; float tw = A.y;
    float hh = A.w; float up = B.y;
    float rel = up > 0.0 && dd > inset + up * 0.5 ? dd - inset - up : dd - inset;
    if (abs(rel) > tw * 1.6 + hh) return half4(s);
    float sf = fract(turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * A.z - sp * t * 2.0);
    if (B.z < 2.5 && sf > B.x) return half4(s);
    float q = hh * (sf / B.x * 2.0 - 1.0);
    float off = B.z < 0.5 ? abs(rel) : (B.z < 1.5 ? abs(rel - q) * 0.85 : (B.z < 2.5 ? min(abs(rel - q), abs(rel + q)) * 0.85 : abs(rel - hh * (abs(sf * 2.0 - 1.0) * 2.0 - 1.0)) * 0.75));
    if (off > tw * 1.6) return half4(s);
    float a = clamp(tw * 0.5 + 0.5 - off, 0.0, 1.0) * (B.z > 2.5 ? 1.0 : clamp(min(sf, B.x - sf) * 12.0, 0.0, 1.0));
    if (a <= 0.0) return half4(ovc(s, float3(0.0), B.w * (1.0 - off / (tw * 1.6))));
    float3 cc = clamp(c1.rgb * (0.85 + 0.3 * (1.0 - off / tw)), 0.0, 1.0);
    return half4(ovc(s, cc, a));""", "uniform float4 c1;\n$LIB2A") { g ->
            val sl = max(2f, (0.01f + g.p("size") * 0.04f) * g.u); val inset = max(2f, (0.008f + g.p("inset") * 0.04f) * g.u)
            val tw = max(1f, g.u * 0.005f * g.p("thick")); val per = 6.2831855f * g.rad / (sl * 1.7f)
            val kind = g.i("kind"); val hh = if (kind == 0) 0f else sl * 0.35f
            f4("A", inset, tw, max(4f, floor(per)), hh); f4("B", g.p("cover"), if (g.i("two") == 0) 0f else if (kind == 0) tw * 3.5f else tw * 2.5f + hh * 2f, kind.toFloat(), g.p("groove"))
            color4("c1", c(g, "color"))
        }, outside = false) {
            val inset = max(2f, (0.008f + p("inset") * 0.04f) * u); val tw = max(1f, u * 0.005f * p("thick"))
            val hh = if (i("kind") == 0) 0f else max(2f, (0.01f + p("size") * 0.04f) * u) * 0.35f
            inset + tw * 3f + hh + (if (i("two") == 0) 0f else if (hh == 0f) tw * 3.5f else tw * 2.5f + hh * 2f)
        },

        EffectType.BRUSH_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y) - B.x;
    float4 br = float4(0.0);
    if (dd > 0.0) {
        float wd = A.x; float sc = A.z; float st = A.w;
        float wv = wd * (1.0 + (1.3 * gnoise(x / sc, y / sc, 3.0 + st * 5.0) - 0.65) * B.y);
        if (dd <= wv + 1.0) {
            float streak = gnoise(x / (sc * 0.08), y / (sc * 0.08), 21.0 + st);
            if (streak >= A.y * 0.45) {
                float k = clamp(wv + 0.5 - dd, 0.0, 1.0);
                br = float4(mix(c1.rgb, c2.rgb, clamp(dd / max(1.0, wv), 0.0, 1.0)) * k, k);
            }
        }
    }
    return half4(s + br * (1.0 - s.a));""", "uniform float4 c1;\nuniform float4 c2;\n$LIB2A") { g ->
            val wd = max(1.5f, (0.006f + g.p("size") * 0.03f) * g.u); val sc = max(4f, g.u * 0.08f)
            f4("A", wd, g.p("dry"), sc, if (g.sp == 0) 0f else g.step(g.n).toFloat())
            f4("B", g.p("gap") * 0.06f * g.u, g.p("swell")); color4("c2", c(g, if (g.i("two") == 1) "color2" else "color"))
            color4("c1", c(g, "color"))
        }, outside = true) { max(1.5f, (0.006f + p("size") * 0.03f) * u) * 2f + 2f + p("gap") * 0.06f * u },

        EffectType.RAINBOW_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y);
    if (dd <= 0.0) return half4(s);
    float nb = A.x; float bw = A.y;
    dd -= B.z;
    if (C.x > 0.0) dd -= C.x * (0.5 + 0.5 * sin(T * (turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * 14.0 + sp * t)));
    if (dd <= 0.0 || dd > nb * bw + 0.5) return half4(s);
    float idx = min(nb - 1.0, max(0.0, floor((dd - 0.01) / bw)));
    float a = clamp(nb * bw + 0.5 - dd, 0.0, 1.0) * (1.0 - B.y * idx / nb);
    return half4(ovc(s, hsv2rgb(fract((idx + B.w * (dd / bw - idx - 0.5)) / nb * A.w - sp * t + B.x), A.z, 1.0), a));""", LIB2A) { g ->
            f4("A", g.i("count").toFloat(), max(1f, (0.004f + g.p("size") * 0.02f) * g.u), g.p("sat"), g.p("range")); f4("B", g.p("start"), g.p("fade"), g.p("gap") * 0.08f * g.u, g.p("blend")); f4("C", g.p("wavy") * 0.02f * g.u)
        }, outside = true) { i("count") * max(1f, (0.004f + p("size") * 0.02f) * u) + 2f + p("gap") * 0.08f * u + p("wavy") * 0.02f * u },

        EffectType.BULB_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float sz = A.x; float pat = A.y; float st = A.z;
    float px = x + 0.5; float py = y + 0.5;
    float j0 = floor(py / sz - 0.5);
    float gr = sz * 0.95;
    for (int jj = 0; jj < 2; jj++) {
        float j = j0 + float(jj);
        if (j < 0.0) continue;
        float par = mod(j, 2.0);
        float i0 = floor(px / sz - 0.5 - 0.5 * par);
        for (int ik = 0; ik < 2; ik++) {
            float ii = i0 + float(ik);
            float bx = (ii + 0.5 + par * 0.5) * sz; float by = (j + 0.5) * sz;
            if (bx < 0.0 || bx >= wh.x || by < 0.0 || by >= wh.y) continue;
            float hd = length(float2(px - bx, py - by));
            if (hd >= gr) continue;
            float dc = dist(floor(bx), floor(by));
            if (dc < sz * 0.35 + B.x || dc > sz * 1.2 + B.x) continue;
            bool lit = sp == 0.0 || mod(ii + j + st, pat) > 0.5;
            float4 l1 = mod(ii, 2.0) < 0.5 ? c1 : d1;
            if (lit) {
                float k = 1.0 - hd / gr;
                s = ovc(s, l1.rgb, k * k * 0.5 * A.w * l1.a);
            }
            float3 bc = lit ? mix(l1.rgb, float3(1.0), 0.45) : (mod(ii, 2.0) < 0.5 ? c2.rgb : d2.rgb);
            float ba = lit ? mix(l1.a, 1.0, 0.45) : 1.0;
            float4 bl = ballP(px, py, bx, by, sz * 0.3, bc, ba, 1.0, lit ? 0.9 : 0.4);
            s = bl + s * (1.0 - bl.a);
        }
    }
    return half4(s);""", "uniform float4 c1;\nuniform float4 c2;\nuniform float4 d1;\nuniform float4 d2;\n$LIB2A") { g ->
            val pat = g.i("pattern")
            f4("A", max(4f, (0.02f + g.p("size") * 0.05f) * g.u), pat.toFloat(), if (g.sp == 0) 0f else g.step(g.n * pat).toFloat(), g.p("glow"))
            f4("B", g.p("gap") * 0.1f * g.u); val dim = g.p("dim")
            val onB = c(g, if (g.i("two") == 1) "color2" else "color"); color4("d1", onB); color4("d2", g.shade14(g.sat(onB, 0.4f), dim))
            val on = c(g, "color")
            color4("c1", on)
            // off = shade14(sat(on, 0.4), dim)
            fun ch(sh: Int) = ((on shr sh) and 0xFF) / 255f
            val l = 0.299f * ch(16) + 0.587f * ch(8) + 0.114f * ch(0)
            fun off(sh: Int) = ((l + (ch(sh) - l) * 0.4f).coerceIn(0f, 1f) * dim)
            setFloatUniform("c2", off(16), off(8), off(0), 1f)
        }, outside = true) { max(4f, (0.02f + p("size") * 0.05f) * u) * 1.6f + p("gap") * 0.1f * u },

        EffectType.OUTLINE_RIPPLE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y);
    float reach = A.x;
    if (dd <= 0.0) return half4(s);
    float per = A.y;
    dd -= B.z;
    if (B.w > 0.0) { float an = T * turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x); dd += B.w * sin(5.0 * an) * cos(3.0 * an + T * A.w * t); }
    if (dd <= 0.0 || dd > reach) return half4(s);
    float ph = fract(dd / per - A.w * B.x * t);
    float off = min(ph, 1.0 - ph) * per;
    if (B.y > 0.5 && fract(turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * B.y) > 0.6) return half4(s);
    float4 co = mix(c1, c2, dd / reach);
    float a = clamp(A.z * (1.0 - C.x * dd / reach) * 0.5 + 0.5 - off, 0.0, 1.0) * (1.0 - dd / reach) * co.a;
    if (a <= 0.0) return half4(s);
    return half4(ovc(s, co.rgb, a));""", "uniform float4 c1;\nuniform float4 c2;\n$LIB2A") { g ->
            val reach = max(4f, (0.05f + g.p("size") * 0.35f) * g.u); val nr = g.i("count")
            f4("A", reach, reach / nr, max(1f, (0.003f + g.p("width") * 0.012f) * g.u), g.n.toFloat())
            f4("B", if (g.i("way") == 1) -1f else 1f, g.i("dashes").toFloat(), g.p("gap") * 0.15f * g.u, g.p("wobble") * reach / nr * 0.35f); f4("C", g.p("thin")); color4("c2", c(g, if (g.i("two") == 1) "color2" else "color"))
            color4("c1", c(g, "color"))
        }, outside = true) { max(4f, (0.05f + p("size") * 0.35f) * u).let { it + 2f + p("gap") * 0.15f * u + p("wobble") * it / i("count") * 0.35f } },
    )
}
