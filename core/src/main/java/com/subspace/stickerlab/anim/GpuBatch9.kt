package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuBatch1.pk
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max

/** The GPU ports of `ext/Batch9AFx.kt` and `ext/Batch9BFx.kt` (the CPU kernels are the reference). */
object GpuBatch9 {
    val RECOLORS: Map<EffectType, Port> = emptyMap()
    val MASKS: Map<EffectType, Port> = emptyMap()
    val DIST: Map<EffectType, DistPort> = emptyMap()

    /** A warp whose uniforms A, B, C are the values [v]. */
    private fun w(body: String, v: Gx.() -> FloatArray) = Port(body) { g -> pk(g.v()) }

    val WARPS: Map<EffectType, Port> = mapOf(
        EffectType.POP_UP_BOOK to w("""
    float dy = (A.y - y) * C.y; float den = A.z * B.x - dy * A.w;
    if (dy < -2.0 || den <= 1.0 || B.z <= 0.0) { o.z = 0.0; }
    else {
        float hg = dy * B.x / den;
        float sx = A.x + (x - A.x) * (B.x + hg * A.w) / B.x;
        float side = abs(sx - A.x);
        o.x = sx; o.y = A.y - (hg - B.y * (side - C.x * 0.5)) * C.y;
        o.z = B.z;
        o.w = (sx < A.x ? B.w * 0.4 : -B.w) - B.w * max(0.0, 1.0 - side / (C.x * 0.12));
    }""") { bKPopV() },
        EffectType.SLOT_SPIN to w("""
    float rw = A.z / B.x; float per = A.w * 1.12;
    float i = clamp(floor((x - A.x) / rw), 0.0, B.x - 1.0);
    float q = clamp(B.y * (1.0 + C.y) - (B.x > 1.0 ? i / (B.x - 1.0) : 0.0) * C.y, 0.0, 1.0);
    if (q < 1.0) {
        float gap = max(min(1.0, C.x), rw * 0.04 * C.x) * (1.0 - q);
        float lx = x - A.x - i * rw;
        if (B.y <= 0.001 || x < A.x || x > A.x + A.z || y < A.y || y > A.y + A.w || lx < gap || lx > rw - gap) { o.z = 0.0; }
        else {
            float k = 1.0 - q;
            float bump = sin(PI * clamp((q - 0.75) / 0.25, 0.0, 1.0)) * 0.07 * per;
            o.y = A.y + fract((y - A.y + (k * k * k * B.z * per - bump) * C.z) / per) * per;
            float yn = (y - A.y - A.w * 0.5) / (A.w * 0.5);
            o.z = B.w;
            o.w = -0.6 * yn * yn * min(1.0, k * 3.0) + 0.12 * k * max(0.0, 1.0 - yn * yn * 4.0);
        }
    }""") { bKSlotV() },
        EffectType.CYL_UNROLL to w("""
    bool lying = B.x > 1.5; bool back = B.x > 2.5 || (B.x > 0.5 && B.x < 1.5);
    float run = lying ? x : y; float side = lying ? y : x;
    float d = (back ? 2.0 * B.y - run : run) - A.x;
    if (A.w <= 0.001 || d > 2.0 * A.y) { o.z = 0.0; }
    else if (d >= 0.0) {
        float ang = asin(clamp(d / A.y - 1.0, -1.0, 1.0));
        float to = A.z + (side - A.z) / B.z;
        float at0 = A.x + A.y * (ang + PI / 2.0);
        if (back) at0 = 2.0 * B.y - at0;
        o.x = lying ? at0 : to;
        o.y = lying ? to : at0;
        o.w = (0.55 * cos(ang + 0.6) - 0.32) * B.w;
    }""") { bKRollV() },
        EffectType.RUBBER_SNAP_IN to w("""
    if (B.z <= 0.0) { o.z = 0.0; }
    else {
        bool lying = C.x > 1.5; bool back = C.x > 2.5 || (C.x > 0.5 && C.x < 1.5);
        float run = lying ? y : x; float side = lying ? x : y;
        float at0 = A.x + ((back ? 2.0 * C.y - run : run) - A.w) / B.x * A.y;
        if (back) at0 = 2.0 * C.y - at0;
        float to = A.z + (side - A.z) / B.y;
        o.x = lying ? to : at0;
        o.y = lying ? at0 : to;
        o.z = B.z; o.w = B.w;
    }""") { bKRubberV() },
        EffectType.TRAMPOLINE_RISE to w("""
    if (B.y <= 0.0) { o.z = 0.0; }
    else {
        o.x = A.x + (x - B.z - A.x) / A.w;
        o.y = A.y - (A.y - A.z - y) / B.x;
        o.z = B.y;
    }""") { bKBounceV() },
    )

    private const val H = """
float cl1(float v) { return clamp(v, 0.0, 1.0); }
float4 pm(float x, float y) { return float4(content.eval(float2(x, y))); }
float4 over(float4 d, float3 c, float k) { return float4(c * k, k) + d * (1.0 - k); }
float4 screen(float4 d, float3 c, float k) { return float4(d.rgb + c * k * (1.0 - d.rgb), d.a + k * (1.0 - d.a)); }
half4 out4(float4 o) { float a = clamp(o.a, 0.0, 1.0); return half4(float4(clamp(o.rgb, 0.0, a), a)); }
float2 tap(int i) {
    float r = sqrt((float(i) + 0.5) / 24.0); float a = float(i) * 2.399963;
    return float2(cos(a), sin(a)) * r;
}
float4 disc(float x, float y, float r, float boost) {
    float4 sum = float4(0.0); float ws = 0.0;
    for (int i = 0; i < 24; i++) {
        float2 q = tap(i) * r;
        float4 c = pm(x + q.x, y + q.y);
        float l = lum(unp(c).rgb);
        float wt = 1.0 + boost * l * l * l * l * c.a;
        sum += c * wt; ws += wt;
    }
    return sum / ws;
}
float edgeAt(float px, float py, float r) {
    float4 l = pm(px - r, py); float4 rr = pm(px + r, py); float4 t0 = pm(px, py - r); float4 d = pm(px, py + r);
    float e = max(max(abs(rr.a - l.a), abs(d.a - t0.a)), max(abs(lum(rr.rgb) - lum(l.rgb)), abs(lum(d.rgb) - lum(t0.rgb))));
    return smoothstep(0.12, 0.35, e);
}
"""

    private const val COL = "uniform float4 cc;\n"

    private fun p(body: String, decl: String = "", set: RuntimeShader.(Gx) -> Unit) = Port(body, H + decl, set)

    /** A pass whose uniforms are A, B, C = [v] and the colors "color" (cc) and "color2" (cd). */
    private fun pv(body: String, colors: List<String> = emptyList(), v: Gx.() -> FloatArray) =
        p(body, colors.joinToString("") { "uniform float4 $it;\n" }) { g ->
            pk(g.v())
            if ("cc" in colors) color4("cc", g.col("color"))
            if ("cd" in colors) color4("cd", g.col("color2"))
        }

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.CUBE_TURN to pv("""
    bool lying = C.x > 0.5; float ux = x + 0.5 - A.x; float vy = y + 0.5 - A.y; if (lying) { float keep = ux; ux = vy; vy = keep; } float hw = A.z; float hh = A.w; float d = B.x;
    float edge = C.y;
    float4 o = float4(0.0);
    for (int k = 0; k < 2; k++) {
        float ang = k == 0 ? B.y : B.z;
        float s = sin(ang); float c = cos(ang);
        if (c <= hw / (d + hw)) continue;
        float den1 = ux * s - d * c;
        if (abs(den1) < 0.001) continue;
        float fx = (d * s * hw - ux * (d + hw * (1.0 - c))) / den1;
        float den = d + hw * (1.0 - c) + s * fx;
        if (den <= 1.0 || abs(fx) > hw) continue;
        float fy = vy * den / d;
        if (abs(fy) > hh) continue;
        float dim = (abs(fx) > hw - edge || abs(fy) > hh - edge) ? 0.6 : 1.0;
        float pa = B.w * cc.a;
        o = float4(cc.rgb * dim * pa, pa);
        if (k == 0) { float4 e = lying ? pm(A.x + fy, A.y + fx) : pm(A.x + fx, A.y + fy); o = e + o * (1.0 - e.a); }
        o.rgb *= 1.0 - C.z * abs(s);
    }
    return out4(o);""", listOf("cc")) { bKCubeV() },
        EffectType.PARACHUTE_DROP to pv("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float lx = dx * A.z + dy * A.w; float ly = -dx * A.w + dy * A.z;
    float rw = B.z; float rh = B.w; float len = C.x;
    float line = max(0.7, rw * 0.018);
    float4 o = float4(0.0);
    if (C.y > 0.0) {
        for (int k = 0; k < 4; k++) {
            float ax = rw * (float(k) / 1.5 - 1.0) * 0.95;
            float h0 = cl1((ax * ax - lx * ax + ly * len) / (ax * ax + len * len));
            float px = lx - ax * (1.0 - h0); float py = ly - len * h0;
            if (px * px + py * py < line * line) o = over(o, float3(0.25, 0.25, 0.3), C.y);
        }
    }
    float4 e = pm(B.x + lx, B.y + ly) * C.z;
    o = e + o * (1.0 - e.a);
    float nx = lx / rw; float ny = ly / rh;
    if (C.y > 0.0 && abs(nx) <= 1.0 && nx * nx + ny * ny <= 1.0 && ly <= -rh * 0.16 * abs(sin(nx * PI * 2.0))) {
        float stripe = floor((nx / sqrt(max(0.05, 1.0 - ny * ny)) + 1.0) * C.w);
        float light = mod(stripe, 2.0) < 0.5 ? 0.0 : 0.75;
        o = over(o, mix(cc.rgb, cd.rgb, light) * (1.0 - 0.3 * max(0.0, nx)), C.y);
    }
    return out4(o);""", listOf("cc", "cd")) { bKChuteV() },
        EffectType.MAGNET_SNAP to p("""
    float n = A.x;
    float cw = max(1.0, (bnd.z - bnd.x) / n); float ch = max(1.0, (bnd.w - bnd.y) / n);
    float4 o = float4(0.0);
    for (int i = 0; i < 36; i++) {
        float fi = float(i);
        if (fi >= n * n) break;
        float4 q = pc[i];
        if (q.z <= 0.0) continue;
        float j = floor((fi + 0.5) / n); float k = fi - j * n;
        float sx = x + 0.5 - q.x; float sy = y + 0.5 - q.y;
        float gx = (sx - bnd.x) / cw; float gy = (sy - bnd.y) / ch;
        if (gx < (k < 0.5 ? -0.2 : k) || gx >= (k > n - 1.5 ? n + 0.2 : k + 1.0)) continue;
        if (gy < (j < 0.5 ? -0.2 : j) || gy >= (j > n - 1.5 ? n + 0.2 : j + 1.0)) continue;
        float4 e = pm(sx, sy);
        if (e.a < 0.5 / 255.0) continue;
        e.rgb = mix(e.rgb, cc.rgb * e.a, q.w);
        e *= q.z;
        o = e + o * (1.0 - e.a);
    }
    return out4(o);""", "uniform float4 pc[36];\n" + COL) { g ->
            val v = g.bKMagnetV()
            f4("A", v[0])
            setFloatUniform("pc", v.copyOfRange(1, v.size))
            color4("cc", g.col("color"))
        },
        EffectType.PROGRESSIVE_JPEG to pv("""
    float b = y + 0.5 < B.x ? A.z : A.w;
    float4 c;
    if (b <= 1.0) c = here(p);
    else {
        float4 m = blockAvg(A.x + floor((x - A.x) / b) * b, A.y + floor((y - A.y) / b) * b, b);
        c = float4(floor(m.rgb * B.z + 0.5) / B.z, m.a > 24.0 / 255.0 ? min(1.0, m.a * 2.0) : 0.0);
    }
    if (abs(y + 0.5 - B.x) < C.x && c.a > 0.0) c.rgb = mix(c.rgb, cc.rgb, B.w);
    return o4(c.rgb, c.a * B.y);""", listOf("cc")) { bKJpegV().let { v -> floatArrayOf(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], max(1f, elem * 0.008f)) } },
        EffectType.CHANNEL_STAGGER_IN to pv("""
    float4 r = pm(x + 0.5 - A.x, y + 0.5 - A.y);
    float4 g = pm(x + 0.5 - A.z, y + 0.5 - A.w);
    float4 b = pm(x + 0.5 - C.x, y + 0.5 - C.y);
    float a = max(r.a * B.x, max(g.a * B.y, b.a * B.z));
    return out4(float4(r.r * B.x, g.g * B.y, b.b * B.z, a));""") { bKChanV() },
        EffectType.WIRE_TO_SOLID to pv("""
    float px = x + 0.5; float py = y + 0.5;
    float4 e = pm(px, py);
    float edge = edgeAt(px, py, A.w);
    float gx = (px - A.x) / A.z; float gy = (py - A.y) / A.z;
    float ix = floor(gx); float iy = floor(gy); float ax = gx - ix; float ay = gy - iy;
    float up = B.w < 0.5 && ax + ay < 1.0 ? 0.0 : 1.0;
    float near = min(min(ax, 1.0 - ax), min(ay, 1.0 - ay));
    if (B.w < 0.5) near = min(near, abs(ax + ay - 1.0) * 0.7071);
    near *= A.z;
    float mesh = cl1(A.w * 0.5 + 0.5 - near) * (e.a > 40.0 / 255.0 && B.w < 1.5 ? 0.75 : 0.0);
    float at0 = 0.45 + ghash(ix, iy * 2.0 + up, 0.0) * 0.35;
    float4 o = e * smoothstep(at0, at0 + 0.12, B.y);
    o = over(o, cc.rgb, ((C.x > 0.5 ? px : py) - B.x) * C.y >= 0.0 ? max(edge, mesh) * B.z : 0.0);
    if (B.y <= 0.001) return half4(0);
    return out4(o);""", listOf("cc")) { bKWireV() },
        EffectType.HOLOGRAM_BOOT to pv("""
    float px = x + 0.5; float py = y + 0.5;
    float rh = A.y; float f = A.w;
    float k = floor((py - A.x) / rh);
    float q = cl1((f * 1.5 - ghash(k, 1.0, 0.0) * 0.6) / 0.6);
    float side = mod(k, 2.0) < 0.5 ? 1.0 : -1.0; if (C.w > 0.5) side = C.w < 1.5 ? 1.0 : -1.0;
    float4 e = unp(pm(px - (1.0 - q) * (1.0 - q) * A.z * side, py));
    bool thick = fract((py - A.x) / rh) < 0.45 + 0.55 * smoothstep(0.65, 0.95, f);
    float flick = ghash(k, B.x, 5.0) < C.z ? 1.0 - 0.7 * B.y : 1.0;
    float l = 0.4 + lum(e.rgb) * 0.75;
    float3 holo = clamp(cc.rgb * l + 0.1, 0.0, 1.0);
    float4 o = over(float4(0.0), mix(e.rgb, holo, B.y), thick && f > 0.001 ? e.a * smoothstep(0.0, 0.25, q) * flick : 0.0);
    float bx = (px - B.z) / C.y; float by = (py - B.w) / rh;
    float beam = C.x * cl1(1.0 - bx * bx - by * by);
    if (beam > 0.0) o = over(o, cc.rgb, beam);
    return out4(o);""", listOf("cc")) { bKHoloV() },
        EffectType.PIXEL_SORT_RESOLVE to pv("""
    bool lying = B.y > 1.5; bool back = B.y > 2.5 || (B.y > 0.5 && B.y < 1.5); float px = (lying ? y : x) + 0.5; float py = (lying ? x : y) + 0.5;
    float col = floor((px - A.z) / A.x);
    float len = A.y * (1.0 - B.z + B.z * ghash(col, 3.0, 0.0));
    float4 o = here(p);
    if (len >= 1.5) {
        float off = ghash(col, 4.0, 0.0) * len;
        float y0 = A.w + floor((py - A.w + off) / len) * len - off;
        float4 hi = float4(0.0); float4 lo = float4(0.0); float lh = -1.0; float ll = 2.0;
        for (int k = 0; k < 12; k++) {
            float at0 = y0 + (float(k) + 0.5) / 12.0 * len; float4 s = unp(lying ? pm(at0, px) : pm(px, at0));
            if (s.a < 0.5) continue;
            float l = lum(s.rgb);
            if (l > lh) { lh = l; hi = s; }
            if (l < ll) { ll = l; lo = s; }
        }
        if (lh >= 0.0) o = back ? mix(lo, hi, cl1((py - y0) / len)) : mix(hi, lo, cl1((py - y0) / len));
    }
    return o4(o.rgb, o.a * B.x);""") { bKSortV() },
        EffectType.VECTOR_TRACE_IN to p("""
    float px = x + 0.5; float py = y + 0.5;
    float a = fract(turnsOf(py - A.y, px - A.x) * st.x + st.y);
    float pen = A.w; float lw = A.z;
    bool head = pen < 1.0 && a <= pen && a > pen - 0.05;
    float4 o = pm(px, py) * B.x;
    if (a <= pen) o = over(o, mix(cc.rgb, float3(1.0), head ? 0.85 : 0.0), edgeAt(px, py, head ? lw * 1.8 : lw) * B.y);
    float hs = B.w; float thin = max(0.6, lw * 0.4);
    if (B.z > 0.0 && px > C.x - hs && px < C.z + hs && py > C.y - hs && py < C.w + hs) {
        float ex = min(abs(px - C.x), abs(px - C.z)); float ey = min(abs(py - C.y), abs(py - C.w));
        float mx = abs(px - (C.x + C.z) * 0.5); float my = abs(py - (C.y + C.w) * 0.5);
        bool box = px >= C.x - thin && px <= C.z + thin && py >= C.y - thin && py <= C.w + thin && min(ex, ey) < thin;
        bool handle = (ex < hs && ey < hs) || (ex < hs && my < hs) || (ey < hs && mx < hs);
        float h2 = hs * 0.5;
        if (handle) {
            bool inner = (ex < h2 && (ey < h2 || my < h2)) || (ey < h2 && mx < h2);
            o = over(o, mix(cc.rgb, float3(1.0), inner ? 1.0 : 0.0), B.z);
        } else if (box) o = over(o, cc.rgb, B.z * 0.7);
    }
    if (pen <= 0.0005) return half4(0);
    return out4(o);""", COL + "uniform float2 st;\n") { g ->
            pk(g.bKTraceV())
            setFloatUniform("st", g.bKTraceFrom())
            color4("cc", g.col("color"))
        },
        EffectType.CUT_PAPER_ASSEMBLE to p("""
    float ew = C.z <= 0.0 ? 0.0 : max(1.2, C.x * 0.014 * C.z); float sh = max(1.5, C.x * 0.03); float fin = C.y;
    float4 o = float4(0.0);
    for (int k = 0; k < 7; k++) {
        float4 a = pa[k]; float4 b = pb[k];
        if (b.z <= 0.0) continue;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0 && fin <= 0.0) continue;
            float off = pass == 0 ? sh : 0.0;
            float dx = x + 0.5 - off - a.z - a.x; float dy = y + 0.5 - off - a.w - a.y;
            float2 q = float2(a.x + dx * b.x + dy * b.y, a.y - dx * b.y + dy * b.x);
            float own = length(q - a.xy);
            float m = 100000.0;
            for (int j = 0; j < 7; j++) if (j != k) m = min(m, length(q - pa[j].xy) - own);
            if (m < 0.0) continue;
            float4 e = unp(pm(q.x, q.y));
            float al = e.a * b.z;
            if (al <= 0.0) continue;
            if (pass == 0) o = over(o, float3(0.0), al * C.w * fin);
            else o = over(o, mix(e.rgb, float3(1.0, 0.98, 0.92), cl1(ew - m) * fin), al);
        }
    }
    return out4(o);""", "uniform float4 pa[7];\nuniform float4 pb[7];\n") { g ->
            val (a, b) = g.bKPaperV()
            setFloatUniform("pa", a); setFloatUniform("pb", b)
            f4("C", g.elem, 1f - g.sm(0.9f, 1f, g.rev.first), g.p("rim"), g.p("shadow"))
        },
        EffectType.ZOOM_BLUR_POP to pv("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float4 o = float4(0.0);
    for (int i = 0; i < 20; i++) {
        float s = A.z * (1.0 + A.w * (float(i) / 19.0 - 0.35));
        float a = B.z * A.w * (float(i) / 19.0 - 0.35);
        float cs = cos(a); float sn = sin(a);
        o += pm(A.x + (dx * cs - dy * sn) / s, A.y + (dx * sn + dy * cs) / s) * 0.05;
    }
    o.rgb = min(float3(o.a), o.rgb + B.y * o.a);
    return out4(o * B.x);""") { bKZoomV() },
        EffectType.RACK_FOCUS_BOUNCE to pv("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float depth = cl1(0.5 + dx * A.z + dy * A.w);
    float r = B.y * cl1(abs(depth - B.x) * 1.7 - 0.12);
    float qx = A.x + dx / B.z; float qy = A.y + dy / B.z;
    if (r < 0.5) return out4(pm(qx, qy));
    return out4(disc(qx, qy, r, B.w));""") { bKRackV() },
        EffectType.SOFTFOCUS_PULL to pv("""
    float4 own = pm(x + 0.5, y + 0.5);
    if (A.y <= 0.001) return out4(own);
    float4 b = disc(x + 0.5, y + 0.5, A.x, 0.0);
    float4 m = mix(own, b, A.y * 0.65);
    m.rgb += b.rgb * cc.rgb * (1.0 - m.rgb) * A.z * A.y;
    return out4(m);""", listOf("cc")) { bKSoftV() },
        EffectType.MACRO_DEPTH to pv("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float k = smoothstep(A.z, A.w, sqrt(dx * dx + dy * dy * B.w));
    if (B.x * k < 0.5) return out4(pm(x + 0.5, y + 0.5));
    float4 o = disc(x + 0.5, y + 0.5, B.x * k, B.y);
    o.rgb *= 1.0 - B.z * k;
    return out4(o);""") { bKMacroV() },
        EffectType.TILTSHIFT_MINI to pv("""
    float r = A.w * cl1((abs((y + 0.5 - A.x) * B.w - (x + 0.5 - B.y) * B.z) - A.y) / A.z);
    float4 o = r < 0.5 ? pm(x + 0.5, y + 0.5) : disc(x + 0.5, y + 0.5, r, 0.0);
    if (o.a <= 0.002) return half4(0);
    float3 c = o.rgb / o.a;
    float l = lum(c);
    c = clamp((l + (c - l) * B.x - 0.5) * 1.12 + 0.52, 0.0, 1.0);
    return out4(float4(c * o.a, o.a));""") { bKTiltV() },
        EffectType.SWIRLY_BOKEH to pv("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float k = smoothstep(0.3, 1.05, sqrt(dx * dx + dy * dy) / A.z);
    if (k <= 0.001) return out4(pm(x + 0.5, y + 0.5));
    float4 sum = float4(0.0); float ws = 0.0;
    float arm = B.w * amt * k * sin(B.z * turnsOf(dy, dx) * T + C.x * sqrt(dx * dx + dy * dy) / A.z - T * B.x);
    for (int i = 0; i < 20; i++) {
        float fi = float(i);
        float a = ((fi / 19.0 - 0.5) * A.w + B.y) * k;
        float cs = cos(a); float sn = sin(a);
        float m = 1.0 + 0.05 * k * sin(fi * 2.4) + arm;
        float4 c = pm(A.x + (dx * cs - dy * sn) * m, A.y + (dx * sn + dy * cs) * m);
        float l = lum(unp(c).rgb);
        float wt = (1.0 + 0.8 * cos(T * (fi / 5.0 - B.x))) * (1.0 + 3.0 * l * l * l * l * c.a);
        sum += c * wt; ws += wt;
    }
    return out4(sum / ws);""") { bKSwirlV() },
        EffectType.CATEYE_BOKEH to p("""
    float px = x + 0.5; float py = y + 0.5;
    float4 o = pm(px, py);
    for (int k = 0; k < 14; k++) {
        float4 a = pa[k]; float4 b = pb[k];
        float r = a.z;
        float2 q = float2(px, py) - a.xy;
        if (abs(q.x) > r + 1.0 || abs(q.y) > r + 1.0) continue;
        float2 off = b.xy * b.z;
        float d = max(length(q - off), length(q + off)) - r;
        float cov = cl1(0.5 - d);
        if (cov <= 0.0) continue;
        float al = cov * a.w * (1.0 - rim + rim * smoothstep(-r * 0.22, 0.0, d));
        o = screen(o, b.w > 0.5 ? cd.rgb : cc.rgb, al);
    }
    return out4(o);""", "uniform float4 pa[14];\nuniform float4 pb[14];\nuniform float4 cc;\nuniform float4 cd;\nuniform float rim;\n") { g ->
            val (a, b) = g.bKEyesV()
            setFloatUniform("pa", a); setFloatUniform("pb", b)
            setFloatUniform("rim", g.p("rim")); color4("cc", g.col("color")); color4("cd", g.col("color2"))
        },
        EffectType.ANAMORPHIC_STREAKS to pv("""
    float px = x + 0.5; float py = y + 0.5;
    float sum = 0.0;
    for (int i = 0; i <= 40; i++) {
        float q = float(i - 20) / 21.0;
        float4 c = pm(px + q * A.x * B.y, py + q * A.x * B.z);
        float wt = 1.0 - abs(q);
        sum += wt * smoothstep(A.y, A.y + 0.2, lum(unp(c).rgb)) * c.a;
    }
    float row = ghash(floor(((py - B.x) * B.y - (px - B.w) * B.z) / A.w), 9.0, 0.0);
    float s = cl1(sum / 21.0 * A.z * mix(0.6, 0.15 + 1.35 * row * row, C.x));
    float4 o = pm(px, py);
    if (s > 0.003) o = screen(o, clamp(cc.rgb + s * s * 0.5, 0.0, 1.0), s);
    return out4(o);""", listOf("cc")) { bKAnaV() },
        EffectType.STARFILTER to p("""
    float px = x + 0.5; float py = y + 0.5;
    float len = A.z; float wid = B.x;
    float s = 0.0;
    for (int k = 0; k < 40; k++) {
        float4 sp0 = pts[k];
        float2 d = float2(px, py) - sp0.xy;
        if (abs(d.x) > len || abs(d.y) > len) continue;
        float star = cl1(1.0 - length(d) / (wid * B.z));
        star *= star;
        for (int j = 0; j < 4; j++) {
            if (float(j) >= A.x * 0.5) break;
            float a = A.y + float(j) * T / A.x;
            float cs = cos(a); float sn = sin(a);
            float fall = 1.0 - abs(d.x * cs + d.y * sn) / len;
            if (fall > 0.0) star = max(star, cl1(wid * fall + 0.5 - abs(d.y * cs - d.x * sn)) * fall);
        }
        if (star <= 0.0) continue;
        float4 c = pm(sp0.x, sp0.y);
        float br = smoothstep(A.w, A.w + 0.15, lum(unp(c).rgb)) * c.a * sp0.z;
        s += star * br * (1.0 - s);
    }
    s *= B.y;
    float4 o = pm(px, py);
    if (s > 0.003) o = screen(o, clamp(cc.rgb + s * s * 0.6, 0.0, 1.0), s);
    return out4(o);""", "uniform float4 pts[40];\nuniform float4 cc;\n") { g ->
            pk(g.bKStarV())
            setFloatUniform("pts", g.bKSpotsV())
            color4("cc", g.col("color"))
        },
        EffectType.DIFFUSION_FILTER to pv("""
    float halo = 0.0;
    for (int i = 0; i < 24; i++) {
        float m = mod(float(i), 2.0) < 0.5 ? A.x : A.x * B.y;
        float2 q = tap(i) * m;
        float4 c = pm(x + 0.5 + q.x, y + 0.5 + q.y);
        halo += smoothstep(A.y, A.y + 0.3, lum(unp(c).rgb)) * c.a;
    }
    float s = cl1(halo / 24.0 * A.z * 0.6);
    float4 o = pm(x + 0.5, y + 0.5);
    o.rgb += (o.a * float3(0.17, 0.17, 0.18) * B.x - o.rgb * 0.24) * A.w;
    o = screen(o, cc.rgb, s);
    return out4(o);""", listOf("cc")) { bKDiffV() },
    )
}
