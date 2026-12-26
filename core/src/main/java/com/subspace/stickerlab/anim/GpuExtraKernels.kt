package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader

/** The shaders of [ExtraKernels]: the same code line by line. */
object GpuExtraKernels {
    private const val TOP = """
uniform shader content;
uniform float2 wh;
uniform float q[20];
"""
    private const val HELP = """
float4 at(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= wh.x || y >= wh.y) return float4(0.0);
    float4 c = float4(content.eval(float2(floor(x) + 0.5, floor(y) + 0.5)));
    return c.a > 0.0 ? float4(clamp(c.rgb / c.a, 0.0, 1.0), c.a) : float4(0.0);
}
float lum(float x, float y) { return dot(at(x, y).rgb, float3(0.299, 0.587, 0.114)); }
float alp(float x, float y) { return at(x, y).a; }
float red(float x, float y) { return at(x, y).r; }
float grn(float x, float y) { return at(x, y).g; }
float blu(float x, float y) { return at(x, y).b; }
float cl(float v) { return min(1.0, max(0.0, v)); }
float fr(float v) { return v - floor(v); }
float ss(float v) { float k = cl(v); return k * k * (3.0 - 2.0 * k); }
float mx(float a, float b, float k) { return a + (b - a) * k; }
float len(float a, float b) { return sqrt(a * a + b * b); }
float ang(float a, float b) { if (abs(a) + abs(b) < 0.0001) return 0.0; return atan(a, b) / 6.2831855; }
float fbm(float x, float y, float s) { return vnoise(x, y, s) * 0.57 + vnoise(x * 2.03, y * 2.03, s + 7.0) * 0.29 + vnoise(x * 4.1, y * 4.1, s + 13.0) * 0.14; }
float cellId(float x, float y, float s) {
    float gx = floor(x); float gy = floor(y); float best = 99.0; float id = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float a = gx + float(i); float b = gy + float(j);
            float k = len(a + hsh(a, b, s) - x, b + hsh(a, b, s + 5.0) - y);
            if (k < best) { best = k; id = hsh(a, b, s + 11.0); }
        }
    }
    return id;
}
float cellAt(float x, float y, float s) {
    float gx = floor(x); float gy = floor(y); float best = 99.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float a = gx + float(i); float b = gy + float(j);
            best = min(best, len(a + hsh(a, b, s) - x, b + hsh(a, b, s + 5.0) - y));
        }
    }
    return best;
}
float crest(float kind, float t) {
    float f = fr(t);
    if (kind > 4.5) {
        if (f < 0.3) return 0.0;
        if (f < 0.4) return -0.25 * sin((f - 0.3) * 31.415926);
        if (f < 0.48) return sin((f - 0.4) * 39.26990);
        if (f < 0.56) return -0.6 * sin((f - 0.48) * 39.26990);
        if (f < 0.72) return 0.0;
        if (f < 0.9) return 0.3 * sin((f - 0.72) * 17.453292);
        return 0.0;
    }
    if (kind > 3.5) return 2.0 * f - 1.0;
    if (kind > 2.5) return min(1.0, max(-1.0, sin(f * 6.2831855) * 12.0));
    if (kind > 1.5) return 1.0 - 2.0 * abs(sin(f * 3.1415927));
    if (kind > 0.5) return 1.0 - 4.0 * abs(fr(f + 0.25) - 0.5);
    return sin(f * 6.2831855);
}
"""
    private const val WARP_END = """
    float2 s = float2(x + ox, y + oy);
    if (s.x < -1.0 || s.y < -1.0 || s.x > wh.x + 1.0 || s.y > wh.y + 1.0) return half4(0);
    float4 c = float4(content.eval(s));
    c.rgb = li < 0.0 ? c.rgb * max(0.0, 1.0 + li) : mix(c.rgb, float3(c.a), min(1.0, li));
    return half4(c);
}"""

    private val FIELDS: Map<ExtraKernels.Field, String> = mapOf(
        ExtraKernels.Field.RING to """
    float a = ang(y - q[13], x - q[12]);
    float c = cos(a * 6.2831855) * q[3] + sin(a * 6.2831855) * q[4];
    float wd = q[1] * mx(1.0, 0.12 + 1.1 * c * c, q[2]);
    float e = d - (vnoise(x / q[6], y / q[6], q[7]) - 0.5) * 2.0 * q[5];
    float v = cl(e - q[0] + 0.5) * cl(q[0] + wd - e + 0.5);
    if (q[8] > 0.5) {
        float k = fr(a * q[8] + q[10] * (e - q[0]) / max(q[1], 1.0) + q[11]);
        float px = q[14] * 6.2831855 / q[8];
        v = v * cl(min(k, 1.0 - q[9] - k) * px + 0.5);
    }
    return v;
""",
        ExtraKernels.Field.HALO to """
    if (q[2] < 0.5 && d < 0.0) return 1.0;
    if (q[2] > 0.5 && q[2] < 1.5 && d > 0.0) return 0.0;
    float a = ang(y - q[14], x - q[13]);
    float r = q[0];
    if (q[7] > 0.5) { float k = 0.5 + 0.5 * cos(6.2831855 * (a * q[7] + q[9])); r = r * (1.0 - q[8] * (1.0 - k * k)); }
    r = r * (1.0 - q[10] * (0.5 - 0.5 * (cos(a * 6.2831855) * q[11] + sin(a * 6.2831855) * q[12])));
    float v = pow(cl(1.0 - abs(d) / max(r, 1.0)), q[1]);
    if (q[3] > 0.0) v = v * mx(1.0, cl(fbm(x / q[6] + q[4], y / q[6] + q[5], 3.0) * 3.0 - 1.0), q[3]);
    return v;
""",
        ExtraKernels.Field.BRIGHT to """
    float v = ss((lum(x, y) - q[0]) / max(q[1], 0.004));
    if (q[2] > 0.5) v = 1.0 - v;
    return v * mx(1.0, alp(x, y), q[3]);
""",
        ExtraKernels.Field.ONECOLOR to """
    float k = len(len(red(x, y) - q[0], grn(x, y) - q[1]), blu(x, y) - q[2]) / 1.7320508;
    return (1.0 - ss((k - q[3]) / max(q[4], 0.004))) * alp(x, y);
""",
        ExtraKernels.Field.RIM to """
    return 1.0 - ss((abs(d) - q[0]) / max(q[1], 1.0));
""",
        ExtraKernels.Field.REVEAL to """
    float gx = x; float gy = y;
    if (q[10] > 4.5) { gx = (floor(x / q[11]) + 0.5) * q[11]; gy = (floor(y / q[11]) + 0.5) * q[11]; }
    float dx = gx - q[5]; float dy = gy - q[6];
    float along = (dx * q[3] + dy * q[4]) / q[7] * 0.5 + 0.5;
    float across = dy * q[3] - dx * q[4];
    float r = len(dx, dy); float a = fr(ang(dy, dx) - q[17]);
    float t = along;
    if (q[2] > 0.5 && q[2] < 1.5) { t = a; across = r; }
    if (q[2] > 1.5 && q[2] < 2.5) { t = r / q[7]; across = a * q[18]; }
    if (q[2] > 2.5 && q[2] < 3.5) t = fr(along * q[8]);
    if (q[2] > 3.5 && q[2] < 4.5) t = abs(along * 2.0 - 1.0);
    if (q[2] > 4.5 && q[2] < 5.5) { t = fr(r / q[7] * 3.0 - a); }
    if (q[2] > 5.5) t = max(abs(dx), abs(dy)) / q[7] * 1.4142135;
    float k = 0.0;
    if (q[10] > 0.5 && q[10] < 1.5) k = sin(across / q[11] * 6.2831855);
    if (q[10] > 1.5 && q[10] < 2.5) k = 1.0 - 4.0 * abs(fr(across / q[11]) - 0.5);
    if (q[10] > 2.5 && q[10] < 3.5) k = (fbm(x / q[11] * 1.6, y / q[11] * 1.6, q[12]) - 0.5) * 2.6 + (vnoise(x / 1.7, y / 1.7, q[12]) - 0.5) * 0.35;
    if (q[10] > 3.5 && q[10] < 4.5) k = (vnoise(across / q[11] * 7.0, along * 3.0, q[12]) - 0.5) * 1.6 + (vnoise(across / q[11], 3.0, q[12]) - 0.5) * 0.9;
    k = min(1.0, max(-1.0, k));
    if (q[16] < 1.0) {
        float g = 0.0; float u = x / q[15]; float w = y / q[15];
        if (q[19] < 0.5) g = cl(fbm(u / 6.0, w / 6.0, q[12]) * 1.7 - 0.35);
        if (q[19] > 0.5 && q[19] < 1.5) g = len(fr(u / 6.0) - 0.5, fr(w / 6.0) - 0.5) * 1.4142135;
        if (q[19] > 1.5 && q[19] < 2.5) g = hsh(floor(u / 5.0), floor(w / 5.0), q[12]);
        if (q[19] > 2.5 && q[19] < 3.5) g = cellId(u / 9.0, w / 9.0, q[12]) * 0.8 + 0.2 * cl(cellAt(u / 9.0, w / 9.0, q[12]));
        if (q[19] > 3.5) g = vnoise((x * q[4] - y * q[3]) / q[15] / 1.5, (x * q[3] + y * q[4]) / q[15] / 26.0, q[12]);
        t = mx(g, t, q[16]);
    }
    t = q[9] + t * (1.0 - 2.0 * q[9]) + k * q[9];
    float e = q[0] * (1.0 + q[1]);
    if (q[13] > 0.5) return cl(1.0 - abs(t - e + q[1] * 0.5) / max(q[14], 0.001)) * cl(q[0] * 30.0) * cl((1.0 - q[0]) * 30.0);
    return cl((e - t) / q[1]);
""",
        ExtraKernels.Field.FOIL to """
    float dx = x - q[5]; float dy = y - q[6];
    float al = (dx * q[3] + dy * q[4]) / q[1]; float ac = (dy * q[3] - dx * q[4]) / q[1];
    if (q[0] < 0.5) return fr(al - q[2]);
    if (q[0] < 1.5) return fr(len(dx, dy) / q[1] - q[2]);
    if (q[0] < 2.5) {
        float s = 6.0; float row = floor(ac * s); float best = 0.0;
        for (int i = 0; i <= 1; i++) {
            float rr = row + float(i); float off = 0.5 * fr(rr * 0.5) * 2.0;
            float cx = floor(al * s * 0.5 + off) + 0.5 - off;
            float k = len((al * s * 0.5 - cx) * 2.0, ac * s - rr);
            if (k < 1.0) best = fr(k * 0.45 + hsh(cx, rr, 3.0) * 0.35 + al * 0.4 - q[2]);
        }
        return best;
    }
    if (q[0] < 3.5) {
        float id = cellId(al * 4.0 + 31.0, ac * 4.0 + 17.0, 5.0);
        float t = id * 6.2831855;
        return fr(id * 2.0 + (al * cos(t) + ac * sin(t)) * 1.3 - q[2]);
    }
    return fr(ang(dy, dx) * 6.0 + len(dx, dy) / q[1] - q[2]);
""",
        ExtraKernels.Field.BRUSH to """
    float al = (x * q[0] + y * q[1]) / q[2]; float ac = (y * q[0] - x * q[1]) / q[3];
    return cl(0.5 + (vnoise(al, ac, q[4]) * 0.6 + vnoise(al * 2.3, ac * 2.1, q[4] + 3.0) * 0.4 - 0.5) * q[5]);
""",
        ExtraKernels.Field.HATCH to """
    float al = (x * q[2] + y * q[3]) / q[0]; float ac = (y * q[2] - x * q[3]) / q[0];
    float k = q[1];
    if (q[5] > 0.5) k = k * cl((q[6] - lum(x, y)) / max(q[6], 0.05) * 1.6);
    if (k <= 0.01) return 0.0;
    if (q[4] > 1.5) return cl((sqrt(k) * 0.62 - len(fr(al) - 0.5, fr(ac) - 0.5)) * q[0] + 0.5);
    float v = cl((k * 0.5 - abs(fr(ac) - 0.5)) * q[0] + 0.5);
    if (q[4] > 0.5) v = max(v, cl(((k - 0.35) * 0.7 - abs(fr(al) - 0.5)) * q[0] + 0.5));
    return v;
""",
        ExtraKernels.Field.BEVEL to """
    float dx = x - q[5]; float dy = y - q[6];
    float u = (dx * q[2] + dy * q[3]) / q[4] / q[0]; float w = (dy * q[2] - dx * q[3]) / q[0];
    if (q[1] > 4.5) { u = u * 0.5; u = u + 0.5 * floor(fr(floor(w) * 0.5) * 2.0 + 0.1); }
    float a = fr(u) - 0.5; float b = fr(w) - 0.5; float v = 0.0;
    if (q[1] < 0.5 || q[1] > 4.5) {
        float ea = 0.5 - abs(a); if (q[1] > 4.5) ea = ea * 2.0;
        float eb = 0.5 - abs(b);
        float s = 1.0; if (ea < eb) { if (a > 0.0) s = -1.0; } else { if (b > 0.0) s = -1.0; }
        v = s * cl(1.0 - min(ea, eb) / 0.16) * 0.8;
    } else {
        float r = len(a, b) * 2.0;
        v = -(a + b) * 1.5 * cl(1.6 - r) * cl(r * 1.4);
    }
    return cl(v * q[7]) * q[8];
""",
        ExtraKernels.Field.EDGERUN to """
    float a = ang(y - q[6], x - q[5]);
    float k = fr((q[1] - a) * q[3]);
    return cl(1.3 - abs(d) / q[0]) * pow(cl(1.0 - k / q[2]), 1.5);
""",
        ExtraKernels.Field.CRACKLE to """
    float a = ang(y - q[6], x - q[5]) * 6.2831855;
    float n = (vnoise(x / q[3], y / q[3], q[2]) - 0.5) * 2.0 + (vnoise(x / q[3] * 2.7, y / q[3] * 2.7, q[2] + 9.0) - 0.5) * 0.9;
    float k = vnoise(cos(a) * q[4] + 20.0, sin(a) * q[4] + 20.0, q[2] + 5.0);
    return cl(1.4 - abs(d - q[1] * 0.4 - n * q[1]) / q[0]) * ss((k - q[7]) * 9.0);
""",
        ExtraKernels.Field.NOISELINES to """
    float row = floor(y / q[0]); float seg = floor(x / q[3] + hsh(row, 1.0, q[2]) * 9.0);
    float on = 0.0; if (hsh(row, 7.0, q[2]) < q[1]) on = 1.0;
    return on * ss(hsh(seg, row, q[2] + 3.0) * 1.6 - 0.4);
""",
        ExtraKernels.Field.SHAPEWAVE to """
    float dx = x - q[2]; float dy = y - q[3];
    if (q[7] > 0.5) return 0.5 + 0.5 * sin((len(dx, dy) / q[0] - q[1]) * 6.2831855);
    return 0.5 + 0.5 * sin(((dx * q[4] + dy * q[5]) / q[0] - q[1]) * 6.2831855);
""",
    )

    private val WARPS: Map<ExtraKernels.Warp, String> = mapOf(
        ExtraKernels.Warp.SWELL to """
    float k0 = cl(x * q[9] + y * q[10] + q[11]);
    float g = 1.0;
    if (q[6] > 0.0) g = mx(1.0, cl((x - q[12]) / q[13]), q[6]);
    if (q[6] < 0.0) g = mx(1.0, 1.0 - cl((x - q[12]) / q[13]), -q[6]);
    float k = q[0] * k0 * g;
    if (q[4] < 0.5 || q[4] > 1.5) {
        ox = -k * (crest(q[3], y / q[1] + q[2]) + q[5] * crest(0.0, y / q[1] * 2.3 - q[2] + 0.2));
        li = li + k0 * g * crest(q[3], y / q[1] + q[2] + 0.25);
    }
    if (q[4] > 0.5) {
        oy = -k * (crest(q[3], x / q[1] + q[2] + 0.175) + q[5] * crest(0.0, x / q[1] * 2.3 - q[2] + 0.4));
        li = li + k0 * g * crest(q[3], x / q[1] + q[2] + 0.425);
    }
    li = li * q[8];
""",
        ExtraKernels.Warp.PUSH to """
    float lx = x - q[6]; float ly = y - q[7];
    float u = (lx * q[10] + ly * q[11]) / q[1] / q[12]; float v = (ly * q[10] - lx * q[11]) / q[1];
    float dx = x - q[4]; float dy = y - q[5]; float l = max(1.0, len(dx, dy));
    float px = 0.0; float py = 0.0; float ph = q[2];
    if (q[3] < 0.5) { px = sin(6.2831855 * v + ph); py = cos(6.2831855 * u + ph); }
    else if (q[3] < 1.5) {
        float ca = cos(ph) * 1.5; float sa = sin(ph) * 1.5;
        px = fbm(u + ca, v + sa, 3.0) * 2.0 - 1.0; py = fbm(u + 11.0 + ca, v - 7.0 + sa, 9.0) * 2.0 - 1.0;
    }
    else if (q[3] < 2.5) { px = 1.0; if (sin(6.2831855 * v + ph) < 0.0) px = -1.0; }
    else if (q[3] < 3.5) { px = sin(6.2831855 * l / q[1] - ph); if (q[14] < 0.5) { py = px * dy / l; px = px * dx / l; } }
    else if (q[3] < 4.5) { px = -1.0; if (fr((floor(u + ph / 6.2831855) + floor(v)) * 0.5) < 0.25) px = 1.0; }
    else if (q[3] < 5.5) { float s = cos(ph); px = (fr(u) - 0.5) * 2.0 * s; py = (fr(v) - 0.5) * 2.0 * s; }
    else { px = sin(ang(dy, dx) * 6.2831855 * q[13] + ph); if (q[14] < 0.5) { py = px * dx / l; px = -px * dy / l; } }
    if (q[15] > 0.0) {
        float cc = cos(ph) * 0.6; float cs = sin(ph) * 0.6;
        px = px + q[15] * (fbm(u * 4.0 + cc, v * 4.0 + cs, 21.0) * 2.0 - 1.0); py = py + q[15] * (fbm(u * 4.0 + 5.0 + cc, v * 4.0 + cs, 27.0) * 2.0 - 1.0);
    }
    float b = 1.0;
    if (q[17] > 0.0) b = 1.0 - ss((abs(ly / q[19] - q[18]) - q[17] * 0.5) / 0.06);
    if (q[14] < 0.5) { ox = (px * q[8] - py * q[9]) * q[0] * b; oy = (px * q[9] + py * q[8]) * q[0] * b; }
    else if (q[14] < 1.5) { ox = -dy / l * px * q[0] * b; oy = dx / l * px * q[0] * b; }
    else { ox = dx / l * px * q[0] * b; oy = dy / l * px * q[0] * b; }
    li = q[16] * b * (px * 0.6 + py * 0.4);
""",
        ExtraKernels.Warp.RIPPLE to """
    float far = max(0.0, (x - q[5]) * q[3] + (y - q[6]) * q[4]);
    float k = q[0] * cl(far / q[7] + 0.15) * sin((far / q[1] - q[2]) * 6.2831855 + 0.6 * sin((far / q[1] * 0.37 + q[2]) * 6.2831855));
    ox = -q[4] * k; oy = q[3] * k;
    li = k / max(q[0], 0.01) * q[8];
""",
        ExtraKernels.Warp.BOIL to """
    ox = (vnoise(x / q[1], y / q[1], q[2]) - 0.5) * 2.0 * q[0];
    oy = (vnoise(x / q[1], y / q[1], q[2] + 31.0) - 0.5) * 2.0 * q[0];
""",
    )

    private val fieldSrc = ExtraKernels.Field.entries.associateWith { k ->
        val dist = k in ExtraKernels.DIST
        TOP + "uniform float gray;\n" + (if (dist) GpuDistance.LIB + GpuDistance.OUTLINE else "") + GpuPorts.NOISE + HELP +
            "float fieldAt(float x, float y, float d) {\n" + FIELDS.getValue(k) + "}\nhalf4 main(float2 p) {\n    float x = floor(p.x) + 0.5; float y = floor(p.y) + 0.5; float d = 0.0;\n" +
            (if (dist) "    if (p.x >= wh.x) return half4(0);\n    d = onShape(floor(p.x), floor(p.y)) ? 0.5 - distIn(floor(p.x), floor(p.y)) : distOut(floor(p.x), floor(p.y)) - 0.5;\n" else "") +
            "    float v = clamp(fieldAt(x, y, d), 0.0, 1.0);\n    return gray > 0.5 ? half4(v, v, v, 1) : half4(v);\n}"
    }
    private val warpSrc = ExtraKernels.Warp.entries.associateWith { k ->
        TOP + GpuPorts.NOISE + HELP + "half4 main(float2 p) {\n    float x = p.x; float y = p.y; float ox = 0.0; float oy = 0.0; float li = 0.0;\n" + WARPS.getValue(k) + WARP_END
    }

    fun sources(): Map<String, String> = fieldSrc.mapKeys { "extra field ${it.key}" } + warpSrc.mapKeys { "extra warp ${it.key}" }

    private fun RuntimeShader.common(q: FloatArray, w: Int, h: Int) {
        setFloatUniform("wh", w.toFloat(), h.toFloat()); setFloatUniform("q", q.copyOf(ExtraKernels.ROOM))
    }

    fun field(k: ExtraKernels.Field, q: FloatArray, gray: Boolean, cap: Float, w: Int, h: Int): RuntimeShader? = GpuPorts.make("extra $k", fieldSrc.getValue(k)) {
        common(q, w, h); setFloatUniform("gray", if (gray) 1f else 0f)
        if (k in ExtraKernels.DIST) { setFloatUniform("dfCap", cap); setFloatUniform("dfIn", 0f) }
    }

    fun warp(k: ExtraKernels.Warp, q: FloatArray, w: Int, h: Int): RuntimeShader? = GpuPorts.make("extra warp $k", warpSrc.getValue(k)) { common(q, w, h) }
}
