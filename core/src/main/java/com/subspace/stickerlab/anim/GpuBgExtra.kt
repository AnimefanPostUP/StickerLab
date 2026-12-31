package com.subspace.stickerlab.anim

/** Background styles as shader fields for [GpuBgStyles] (see there for what a body is). */
object GpuBgExtra {
    /**
     * AGSL helpers these bodies use besides [GpuBgStyles]' LIB (names start with a prefix of this
     * file): [BgStyles]' helpers and those of BgStylesExtra.kt, the same formulas.
     */
    const val EXTRA = """
float ex_md(float v, float m) { return v - floor(v / m) * m; }
float ex_tri(float v) { return abs(fr(v) * 2.0 - 1.0); }
float ex_di(float v) { return 0.5 - abs(fr(v) - 0.5); }
float ex_ang(float x, float y) { return atan(y, x) / T + 0.5; }
float ex_inside(float dist, float r) { return cl(0.5 + (r - dist) * 6.0); }
float ex_line(float dist, float w) { return cl(0.5 + (w - dist) * 12.0); }
float ex_par(float x, float y) { return ex_md(floor(x) + floor(y), 2.0); }
float ex_wedge(float a, float n) { float seg = T / n; float q = ex_md(a, seg); return min(q, seg - q); }
float ex_rowH(float ix, float iy, float s, float n) { return hsh(ix, ex_md(iy, n), s); }
float ex_frameOf(float p, float n) { return floor(fr(p) * n); }
float3 ex_vor(float x, float y, float p, float s, float mv) {
    float ix = floor(x); float iy = floor(y);
    float f1 = 9.0; float f2 = 9.0; float id = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float cx = ix + float(i); float cy = iy + float(j);
            float h1 = hsh(cx, cy, s); float h2 = hsh(cx, cy, s + 31.0);
            float px = cx + 0.5 + (h1 - 0.5) * 0.5 + mv * sin(T * (p + h1));
            float py = cy + 0.5 + (h2 - 0.5) * 0.5 + mv * cos(T * (p + h2));
            float dd = len(x - px, y - py);
            if (dd < f1) { f2 = f1; f1 = dd; id = hsh(cx, cy, s + 77.0); } else if (dd < f2) { f2 = dd; }
        }
    }
    return float3(f1, f2 - f1, id);
}
float2 ex_hexXY(float x, float y) {
    float ax = ex_md(x, 1.0) - 0.5; float ay = ex_md(y, 1.732) - 0.866;
    float bx = ex_md(x - 0.5, 1.0) - 0.5; float by = ex_md(y - 0.866, 1.732) - 0.866;
    if (ax * ax + ay * ay < bx * bx + by * by) return float2(ax, ay);
    return float2(bx, by);
}
float ex_hexM(float x, float y) {
    float2 o = ex_hexXY(x, y);
    float qx = fitX(o.x); float qy = fitY(o.y); float gx = abs(qx); float gy = abs(qy);
    return shp(qx, qy, 0.4, 0.5, max(gx * 0.5 + gy * 0.866, gx));
}
uniform float2 exSparks;
float ex_sparkle(float look, float x, float y, float d, float tw) {
    if (look > -0.5) { x = fitX(x); y = fitY(y); }
    float ax = abs(x); float ay = abs(y); float k = 4.0 - 2.0 * d;
    float glint = exp(-ax * 30.0 - ay * k) + exp(-ay * 30.0 - ax * k);
    if (look > -0.5 && look < 0.5) return glint * tw;
    if (look > 1.5 && look < 2.5) {
        float u = abs(x + y) * 0.7071; float w = abs(x - y) * 0.7071;
        return tw * (glint + 0.6 * (exp(-u * 40.0 - w * 2.0 * k) + exp(-w * 40.0 - u * 2.0 * k)));
    }
    float r = (0.1 + 0.1 * d) * (0.5 + 0.5 * tw);
    if (look > 3.5 && look < 4.5) {
        float q = y / r; float u = ax / r;
        float body = q < -0.35 ? u * 0.75 - (q + 0.35) * 0.6 : u * 0.75 + (q + 0.35) * 0.6;
        float edge = max(body, -q - 0.6);
        float face = q < -0.35 ? (u < 0.55 ? 1.0 : 0.75) : (u < 0.4 * (1.0 - q) ? 0.85 : 0.55);
        return tw * cl(0.5 + (0.75 - edge) * 20.0 * r) * face;
    }
    float dist = len(x, y);
    if (look < -0.5) dist = dotAt(x, y, r);
    else if (look < 1.5) { float q = sqrt(ax) + sqrt(ay); dist = q * q * 0.8; }
    else if (look < 3.5) dist = ax * 1.3 + ay;
    return tw * cl(0.5 + (r - dist) * 20.0);
}
float ex_heart(float x, float y) {
    float ax = abs(x);
    if (y + ax > 1.0) return len(ax - 0.25, y - 0.75) - 0.35355;
    float m = max(ax + y, 0.0) * 0.5;
    return sqrt(min(ax * ax + (y - 1.0) * (y - 1.0), (ax - m) * (ax - m) + (y - m) * (y - m))) * sign(ax - y);
}
float ex_heartIn(float lx, float ly, float size) { if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.5, 0.0, 0.0)); return ex_inside(ex_heart(lx / size, -ly / size + 0.5) * size, 0.0); }
float ex_starIn(float lx, float ly, float n, float inner, float size) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.83, 0.0, 0.0));
    float k = abs(fr((ex_ang(lx, ly) - 0.25) * n) - 0.5) * 2.0;
    return ex_inside(len(lx, ly), size * (inner + (1.0 - inner) * k * k));
}
float ex_polyIn(float lx, float ly, float n, float r) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, r * 1.1, 0.0, 0.0));
    float a = atan(ly, lx); float seg = T / n;
    return ex_inside(len(lx, ly) * cos(floor(0.5 + a / seg) * seg - a), r);
}
float ex_segD(float px, float py, float ax, float ay, float bx, float by) {
    float dx = bx - ax; float dy = by - ay;
    float t = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 0.000001));
    return len(px - ax - dx * t, py - ay - dy * t);
}
float ex_blobs(float x, float y, float p, int n, float size) {
    float v = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i >= n) break;
        float fi = float(i);
        float bx = 1.6 * sin(T * p + fi * 2.1);
        float by = 1.4 * sin(2.0 * T * p + fi * 1.3);
        float dd = (x - bx) * (x - bx) + (y - by) * (y - by);
        v += size / (dd + 0.01);
    }
    return v;
}
float ex_boxD(float x, float y, float bx, float by, float r) {
    float qx = abs(x) - bx + r; float qy = abs(y) - by + r;
    return sqrt(max(qx, 0.0) * max(qx, 0.0) + max(qy, 0.0) * max(qy, 0.0)) + min(max(qx, qy), 0.0) - r;
}
float ex_capsD(float x, float y, float a, float l) {
    float ca = cos(a); float sa = sin(a);
    float u = x * ca + y * sa; float v = -x * sa + y * ca;
    float k = clamp(u, -l, l);
    return sqrt((u - k) * (u - k) + v * v);
}
"""

    val BODIES: Map<String, String> = mapOf(
        // ---- kaleidoscope & mandala ----
        "Mandala bloom" to """
    float r = len(x, y); float n = 6.0 + floor(d * 6.0);
    return fr(r * 0.8 - p + (0.5 + 0.5 * cos(n * atan(y, x))) * 0.25);""",
        "Kaleido shards" to """
    float r = len(x, y); float n = 6.0 + 2.0 * floor(d * 3.0);
    float w = ex_wedge(atan(y, x) + T * p, n);
    float lx = r * cos(w); float ly = r * sin(w);
    return fr(floor(lx * 1.5) * 0.31 + floor(ly * 3.0 + lx) * 0.17 + p);""",
        "Rose window" to """
    float r = len(x, y); float n = 8.0 + floor(d * 8.0);
    return sn(r - p) * 0.6 + 0.4 * (0.5 + 0.5 * cos(n * atan(y, x)));""",
        "Spinning lotus" to """
    float n = 5.0 + floor(d * 5.0);
    return fr(len(x, y) * 0.6 / (1.0 + 0.3 * cos(n * atan(y, x) - n * T * p)) - p);""",
        "Star mandala" to """
    float n = 5.0 + floor(d * 4.0);
    float k = abs(fr((ex_ang(x, y) + p) * n) - 0.5) * 2.0;
    return fr(len(x, y) * (0.6 + 0.4 * k) - p);""",
        "Kaleido dots" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x), 8.0);
    return dotIn(r * cos(w) * 2.0 - 2.0 * p, r * sin(w) * 2.0, 0.2 + 0.15 * d);""",
        "Mirror tiles" to """
    float fx = abs(fr(x * 0.5) - 0.5); float fy = abs(fr(y * 0.5) - 0.5);
    return sn((fx + fy) * (2.0 + 3.0 * d) - p);""",
        "Hypno mandala" to """
    float n = 6.0 + floor(d * 10.0);
    return sn(len(x, y) * 2.0 - 2.0 * p + 0.3 * cos(n * atan(y, x)));""",
        "Flower of life" to """
    float w = 0.03 + 0.03 * d;
    float v = lineS(len(x, y) - 1.0, w, ang(x, y) * 6.0);
    for (int k = 0; k < 6; k++) {
        float a = T * (float(k) / 6.0 + p);
        v = max(v, lineS(len(x - cos(a), y - sin(a)) - 1.0, w, ang(x - cos(a), y - sin(a)) * 6.0));
    }
    return v;""",
        "Dharma wheel" to """
    float r = len(x, y); float n = 8.0 + 2.0 * floor(d * 4.0);
    return max(ex_line(abs(sin(n * (atan(y, x) - T * p) / 2.0)) * r, 0.06), lineC(r * 1.2, 0.05, ang(x, y) * 16.0));""",
        "Snowflake kaleido" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x), 12.0);
    float lx = r * cos(w); float ly = r * sin(w);
    return max(ex_line(ly, 0.03), ex_line(abs(ly - 0.5 * abs(fr(lx * 1.5 - p) - 0.5)), 0.03 + 0.04 * d));""",
        "Tunnel mandala" to """
    float r = len(x, y); float n = 6.0 + floor(d * 6.0);
    return (fr(0.6 / (r + 0.08) - p) * 0.7 + 0.3 * sn(n * ex_ang(x, y))) * ss(0.0, 0.5, r);""",
        "Spirograph" to """
    float r = len(x, y); float a = atan(y, x); float n = 5.0 + floor(d * 6.0);
    float v = 0.0;
    for (int k = 0; k <= 2; k++) {
        float fk = float(k); float sg = k == 1 ? -1.0 : 1.0;
        v = max(v, lineS(r - (0.6 + fk * 0.55) * (1.0 + 0.3 * cos(n * a + T * p * sg)), 0.03, a / T * 12.0));
    }
    return v;""",
        "Prism wedges" to """
    float n = 6.0 + floor(d * 6.0); float seg = T / n;
    return fr(ex_wedge(atan(y, x), n) / seg + len(x, y) * 0.3 - p);""",
        "Folded waves" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x) + T * p, 8.0);
    float lx = r * cos(w); float ly = r * sin(w);
    return sn(ly * (2.0 + 2.0 * d) + 0.3 * sin(T * lx));""",
        "Kaleido checker" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x), 6.0 + 2.0 * floor(d * 3.0));
    return chkr(r * cos(w) * 2.0 - 2.0 * p, r * sin(w) * 2.0);""",
        "Ornament rings" to """
    float n = 8.0 + floor(d * 8.0);
    return lineC(len(x, y) * 1.5 - p, 0.12, ang(x, y) * 12.0) * (0.6 + 0.4 * cos(n * atan(y, x)));""",
        "Mandala dot rings" to """
    float rr = len(x, y) * 1.5; float k = floor(rr); float m = 6.0 * (k + 1.0);
    float u = fr(ex_ang(x, y) * m + (ex_md(k, 2.0) < 0.5 ? p : -p)) - 0.5;
    return ex_inside(dotAt(u * T * max(rr, 0.3) / m, fr(rr) - 0.5, 0.2 + 0.15 * d), 0.2 + 0.15 * d);""",
        "Pinwheel spin" to """
    float n = 4.0 + floor(d * 8.0);
    return sn(ex_ang(x, y) * n + len(x, y) * 0.3 - p);""",
        "Mandala glow" to """
    float n = 6.0 + floor(d * 6.0);
    float shape = 0.8 + 0.25 * cos(n * atan(y, x) + T * p);
    return exp(-abs(fr(len(x, y) / shape * 0.8 - p) - 0.5) * 8.0);""",

        // ---- fluid & marble ----
        "Malachite" to """
    return fr(ex_vor(x * 0.5, y * 0.5, p, z, 0.1).x * (3.0 + 3.0 * d) - p);""",
        "Flowing dye" to """
    return sn(x * 0.3 + y * 0.2 + flow(x * 0.5, y * 0.5, p, 2.0, 0.0, z, 3) * (1.5 + 2.0 * d));""",
        "Ink in water" to """
    float q = flow(x * 0.4, y * 0.4, p, 0.0, -2.0, z, 4);
    return ss(0.45 - 0.1 * d, 0.7, fbm(x * 0.4 + q * 2.0, y * 0.4, z + 5.0, 3));""",
        "Oil slick" to """
    return fr(flow(x * 0.35, y * 0.35, p, 1.0, 1.0, z, 4) * 3.0 * (0.5 + d) + p);""",
        "Blob contours" to """
    return fr(ex_blobs(x, y, p, 5, 0.12 + 0.1 * d) * 0.25);""",
        "Agate bands" to """
    return fr((len(x, y) * 0.5 + fbm(x * 0.5, y * 0.5, z, 3) * (1.0 + d)) * 2.0 - p);""",
        "Paint swirl" to """
    float r = len(x, y);
    return fr(atan(y, x) / T + r * 0.4 + 0.3 * sin(T * (r * 0.3 - p)) + 0.3 * d * fbm(x, y, z, 3));""",
        "Wavy marble" to """
    return fr(y * 0.3 + 0.6 * sin(T * (x * 0.25 + p)) + 0.4 * fbm(x, y, z, 3) * (1.0 + d));""",
        "Mercury" to """
    return sn(flow(x * 0.6, y * 0.6, p, 1.0, -1.0, z, 4) * (2.0 + 3.0 * d));""",
        "Lily pads" to """
    float bx = x * 0.6 - 3.0 * p; float by = y * 0.6;
    float ix = floor(bx); float iy = floor(by); float hh = h(ex_md(ix, 3.0), iy, z);
    float lx = fr(bx) - 0.5; float ly = fr(by) - 0.5;
    float a = atan(ly, lx) - hh * T;
    float notch = abs(ex_md(a + 0.3, T) - 0.3) < 0.3 ? 0.0 : 1.0;
    float pad = ex_inside(len(lx, ly), 0.3 + 0.1 * d) * notch;
    if (pad > 0.5) return 0.5 + 0.5 * pad * (0.8 + 0.2 * cos(9.0 * atan(ly, lx)));
    return 0.3 * sn(len(fr(x) - 0.5, fr(y) - 0.5) * 3.0 - p);""",
        "Fluid bands" to """
    return sn(y * 0.8 + (0.3 + 0.4 * d) * sin(T * (x * 0.3 + 0.5 * sin(T * (y * 0.2 - p)) + p)));""",
        "Incense curls" to """
    float c = floor(x * 0.5); float lx = fr(x * 0.5) - 0.5;
    float sway = (0.1 + 0.2 * d) * sin(T * (y * 0.3 + p + h(c, 0.0, z))) * ss(2.0, -2.0, y);
    return lineS(lx - sway, 0.015 + 0.02 * ss(2.0, -2.0, y), y) * ss(-4.0, -1.0, y);""",
        "Satin sheen" to """
    float s = sn((x + y) * 0.4 + (0.2 + 0.3 * d) * sin(T * ((x - y) * 0.2 + p)));
    return s * s * s;""",
        "Melted rainbow" to """
    return fr(y * 0.25 + (0.3 + 0.5 * d) * flow(x * 0.4, y * 0.4, p, 0.0, 2.0, z, 4));""",
        "Combed marbling" to """
    return sn(y * 0.7 + 0.3 * sin(T * x * 0.8) * (0.5 + d) + 0.5 * sin(T * (x * 0.15 - p)));""",
        "Coffee swirl" to """
    return sn(len(x, y) * 0.8 + atan(y, x) / T * 2.0 - p + 0.3 * d * fbm(x, y, z, 3));""",
        "Soda fizz" to """
    float bx = x * 3.0; float by = y * 3.0 + 6.0 * p;
    float ix = floor(bx); float iy = floor(by); float hh = ex_rowH(ix, iy, z, 6.0);
    if (hh > 0.3 + 0.5 * d) return 0.0;
    return ex_inside(dotAt(fr(bx) - 0.5 + 0.15 * sin(T * (by / 3.0 + hh)), fr(by) - 0.5, 0.08 + 0.1 * hh), 0.08 + 0.1 * hh);""",
        "Honey flow" to """
    return sn(y * 0.5 - p + 0.3 * (1.0 + d) * fbm(x * 0.8, y * 0.2, z, 3));""",
        "Liquid chrome" to """
    return sn((y + 0.5 * sin(T * (x * 0.3 + p)) + (0.2 + 0.3 * d) * sin(T * (x * 0.7 - p))) * 1.5);""",
        "Ferrofluid" to """
    float n = 10.0 + floor(d * 14.0);
    float t4 = ex_tri(ex_ang(x, y) * n); t4 = t4 * t4; t4 = t4 * t4;
    float rr = 1.2 + (0.3 + 0.5 * d) * t4 * (0.6 + 0.4 * sn(p));
    return ex_inside(len(x, y), rr) * (0.3 + 0.7 * exp(-len(x + 0.4, y + 0.4) * 1.2));""",

        // ---- food & sweets ----
        "Spinning sprinkles" to """
    float bx = x * 1.5; float by = y * 1.5;
    float ix = floor(bx); float iy = floor(by);
    float a = h(ix, iy, z) * T + T * p * (h(ix, iy, z + 3.0) < 0.5 ? 1.0 : -1.0);
    float c = ex_capsD(fitX(fr(bx) - 0.5), fitY(fr(by) - 0.5), a, 0.18 + 0.1 * d);
    return ex_inside(shp(fitX(fr(bx) - 0.5) * cos(a) + fitY(fr(by) - 0.5) * sin(a), fitY(fr(by) - 0.5) * cos(a) - fitX(fr(bx) - 0.5) * sin(a), 0.2 + 0.1 * d, 0.07, c), 0.07) * (0.4 + 0.6 * h(ix, iy, z + 9.0));""",
        "Licorice swirls" to """
    float lx = fr(x * 0.7) - 0.5; float ly = fr(y * 0.7) - 0.5;
    return sn(ex_ang(lx, ly) + len(lx, ly) * (3.0 + 3.0 * d) - p) * ex_inside(len(lx, ly), 0.45);""",
        "Syrup waffle" to """
    float g = min(ex_di(x * 1.5), ex_di(y * 1.5));
    return 0.15 + 0.6 * ss(0.04, 0.16, 0.5 - g) + 0.25 * ss(0.6, 0.9, flow(x * 0.4, y * 0.4, p, 0.0, 1.0, z, 3)) * d;""",
        "Pepperoni" to """
    float cs = cos(T * p); float sg = sin(T * p);
    float rx = x * cs + y * sg; float ry = -x * sg + y * cs;
    float ix = floor(rx * 0.7); float iy = floor(ry * 0.7);
    float lx = fr(rx * 0.7) - 0.5 - (h(ix, iy, z) - 0.5) * 0.3; float ly = fr(ry * 0.7) - 0.5 - (h(ix, iy, z + 1.0) - 0.5) * 0.3;
    float pep = ex_inside(dotAt(lx, ly, 0.22 + 0.1 * d), 0.22 + 0.1 * d);
    return pep * (0.55 + 0.45 * ss(0.6, 0.7, vnoise(rx * 6.0, ry * 6.0, z)));""",
        "Kiwi slices" to """
    float lx = (fr(x * 0.5) - 0.5) * 2.0; float ly = (fr(y * 0.5) - 0.5) * 2.0;
    float r = len(lx, ly); float a = atan(ly, lx) + T * p;
    float seeds = ex_inside(len(r - 0.45, (ex_md(a, T / 14.0) - T / 28.0) * r * 2.0), 0.05 + 0.03 * d);
    if (r > 0.85) return 0.0;
    if (seeds > 0.5) return 1.0;
    if (r < 0.2) return 0.2;
    return 0.5;""",
        "Chocolate bar" to """
    float g = min(ex_di(x * 1.2), ex_di(y * 0.8));
    return 0.2 + 0.45 * ss(0.03, 0.12, g) + 0.35 * exp(-abs(fr((x + y) * 0.2 - p) - 0.5) * (20.0 - 10.0 * d));""",
        "Cherries" to """
    float ix = floor(x * 0.8); float iy = floor(y * 0.8);
    float lx = fr(x * 0.8) - 0.5; float ly = fr(y * 0.8) - 0.5;
    float sw = 0.05 * sin(T * (p + h(ix, iy, z)));
    float r = 0.12 + 0.06 * d;
    float berry = max(ex_inside(len(lx + 0.15, ly - 0.15), r), ex_inside(len(lx - 0.15, ly - 0.12), r));
    float stem = max(ex_line(ex_segD(lx, ly, -0.15, 0.15 - r, sw, -0.3), 0.02), ex_line(ex_segD(lx, ly, 0.15, 0.12 - r, sw, -0.3), 0.02));
    return berry > 0.5 ? 1.0 : stem * 0.5;""",
        "Lollipop swirl" to """
    return fr(ex_ang(x, y) * 3.0 + len(x, y) * (0.5 + 0.6 * d) - p);""",
        "Bubble tea" to """
    float bx = x * 1.5; float by = y * 1.5 + 3.0 * p;
    float ix = floor(bx); float iy = floor(by);
    float hh = ex_rowH(ix, iy, z, 3.0);
    float lx = fr(bx) - 0.5 + (hh - 0.5) * 0.4 + 0.05 * sin(T * (p + hh)); float ly = fr(by) - 0.5;
    return ex_inside(dotAt(lx, ly, 0.15 + 0.12 * d), 0.15 + 0.12 * d);""",
        "Toast crumb" to """
    float3 o = ex_vor(x * 2.0, y * 2.0, p, z, 0.05);
    return 0.4 + 0.5 * ss(0.02, 0.1 + 0.1 * d, o.y) + 0.1 * o.z;""",
        "Strawberry seeds" to """
    float row = floor(y * 2.0);
    float sx = x * 2.0 + 0.5 * ex_md(row, 2.0);
    return ex_inside(dotAt(fr(sx) - 0.5, (fr(y * 2.0) - 0.5) * 0.7, (0.06 + 0.05 * d) * (0.8 + 0.2 * sn(p + h(floor(sx), row, z)))), (0.06 + 0.05 * d) * (0.8 + 0.2 * sn(p + h(floor(sx), row, z))));""",
        "Choc chip dough" to """
    float3 o = ex_vor(x * 1.2, y * 1.2, p, z, 0.05);
    if (o.z < 0.25 + 0.2 * d && o.x < 0.3) return 0.05;
    return 0.55 + 0.4 * fbm(x * 3.0, y * 3.0, z + 4.0, 3);""",
        "Gummy rings" to """
    float ix = floor(x); float iy = floor(y);
    float ring = ex_line(abs(dotD(x, y, 0.25) - 0.25), 0.07 + 0.05 * d);
    return ring > 0.5 ? fr(h(ix, iy, z) + p + 0.001) : 0.0;""",
        "Frosting drips" to """
    float bx = x * 2.0; float c = floor(bx); float lx = fr(bx) - 0.5;
    float l0 = (0.3 + 0.7 * h(c, 5.0, z)) * (0.6 + 0.8 * d) * (0.7 + 0.3 * sn(p + h(c, 7.0, z)));
    float yy = fr(y * 0.3) * 3.33;
    float edge = 0.3 + l0 * sqrt(max(0.0, 1.0 - lx * lx * 5.8));
    return ss(edge - 0.05, edge + 0.05, yy);""",
        "Citrus slices" to """
    float lx = (fr(x * 0.4) - 0.5) * 2.5; float ly = (fr(y * 0.4) - 0.5) * 2.5;
    float r = len(lx, ly); float n = 8.0 + floor(d * 6.0);
    float seg = ex_line(abs(sin(n * (atan(ly, lx) - T * p) / 2.0)) * r, 0.04);
    if (r > 1.15) return 0.0;
    if (r > 1.0) return 1.0;
    return max(0.5, seg);""",
        "Macaron stack" to """
    return fr(y * (0.4 + 0.3 * d) - p + 0.03 * sin(T * x * 2.0));""",
        "Gelato scoops" to """
    float sc = abs(fr(x * 1.5) - 0.5);
    return fr(y * 0.7 - p + (0.2 + 0.3 * d) * sqrt(max(0.0, 0.25 - sc * sc)));""",
        "Noodles" to """
    return lineC(y * 2.0 + 0.3 * sin(T * (x * 0.6 + p)) + 0.4 * fbm(x * 0.5, y * 0.2, z, 2), 0.12 + 0.08 * d, x * 2.0);""",
        "Candy buttons" to """
    float ix = floor(x * 1.5); float iy = floor(y * 1.5);
    float on = dotIn(x * 1.5, y * 1.5, (0.25 + 0.1 * d) * (0.85 + 0.15 * sn(p + h(ix, iy, z))));
    return on * (ex_md(ix + iy, 2.0) < 0.5 ? 0.5 : 1.0);""",
        "Pie slices" to """
    float n = 6.0 + floor(d * 6.0); float r = len(x, y);
    float edge = ex_line(abs(sin(n * (atan(y, x) + T * p) / 2.0)) * r, 0.05);
    float crust = ss(2.3, 2.4, r);
    return max(edge, crust) * 0.5 + (r < 2.3 ? 0.5 * ss(0.4, 0.6, fbm(x * 2.0, y * 2.0, z, 2)) : 0.0);""",

        // ---- weather & sky ----
        "Rainfall" to """
    float bx = x * 3.0; float c = floor(bx); float off = h(c, 1.0, z);
    float u = fr(y * 0.4 - (2.0 + floor(off * 2.0)) * p + off);
    return exp(-abs(fr(bx) - 0.5) * 25.0) * ss(0.7 - 0.4 * d, 1.0, u);""",
        "Snow swirl" to """
    float rr = len(x, y) * 1.5; float k = floor(rr); float m = 8.0 + 4.0 * k;
    float u = ex_ang(x, y) * m + p * m * (ex_md(k, 2.0) < 0.5 ? 1.0 : -1.0);
    float hh = h(ex_md(floor(u), m), k, z);
    return ex_inside(dotAt((fr(u) - 0.5) * T * max(rr, 0.5) / m, fr(rr) - 0.3 - 0.4 * hh, 0.05 + 0.06 * d), 0.05 + 0.06 * d);""",
        "Sun rays" to """
    float r = len(x, y);
    return exp(-r * 0.8) + 0.5 * sn(ex_ang(x, y) * (8.0 + floor(d * 8.0)) + p) * exp(-r * 0.3);""",
        "Drifting clouds" to """
    return ss(0.5 - 0.15 * d, 0.6, flow(x * 0.4, y * 0.6, p, 3.0, 0.0, z, 4));""",
        "Storm flashes" to """
    float fl = pow(max(0.0, sin(T * 3.0 * p)), 20.0) * (0.5 + 0.5 * d);
    return flow(x * 0.4, y * 0.5, p, 2.0, 0.0, z, 3) * 0.6 + fl * 0.4;""",
        "Sunset streaks" to """
    return 0.5 + 0.25 * sin(T * y * 0.1) + (0.2 + 0.2 * d) * (flow(x * 0.25, y * 1.5, p, 2.0, 0.0, z, 3) - 0.5);""",
        "Shooting stars" to """
    float u = (x + y) * 0.707; float v = (x - y) * 0.707;
    float row = floor(v * 0.8); float hh = h(row, 0.0, z);
    float head = fr(u * 0.15 - (1.0 + floor(hh * 2.0)) * p + hh);
    return exp(-abs(fr(v * 0.8) - 0.5) * 40.0) * pow(max(head, 0.0), 12.0 - 8.0 * d);""",
        "Moon phases" to """
    float cx = floor(x * 0.8); float lx = (fitX(fr(x * 0.8) - 0.5)) * 1.25; float ly = (fitY(fr(y * 0.8) - 0.5)) * 1.25;
    float ph = fr(cx * 0.125 + p);
    float moon = ex_inside(shp(lx, ly, 0.35 + 0.1 * d, 0.35 + 0.1 * d, len(lx, ly)), 0.35 + 0.1 * d);
    float shadow = ex_inside(len(lx - (ph * 2.0 - 1.0) * 0.8, ly), 0.36 + 0.1 * d);
    return moon * (1.0 - shadow);""",
        "Fog banks" to """
    return ss(0.3, 0.7 + 0.2 * d, flow(x * 0.3, y * 1.2, p, 2.0, 0.0, z, 4));""",
        "Hailstorm" to """
    float u = x + y * 0.4;
    float bx = u * 2.0; float by = y * 1.5 - 4.0 * p;
    float ix = floor(bx); float iy = floor(by);
    return ex_inside(dotAt(fr(bx) - 0.2 - 0.6 * ex_rowH(ix, iy, z, 4.0), fr(by) - 0.5, 0.06 + 0.06 * d), 0.06 + 0.06 * d);""",
        "Wind gusts" to """
    float row = floor(y * 1.5);
    return lineC(y * 1.5 + 0.2 * sin(T * x * 0.3), 0.03, x - 2.0 * p) * ss(0.45 - 0.3 * d, 0.6, sn(x * 0.3 - 2.0 * p + h(row, 3.0, z)));""",
        "Tornado" to """
    float wdt = 0.3 + max(y + 3.0, 0.0) * (0.2 + 0.15 * d);
    return ss(1.0, 0.7, abs(x) / wdt) * (0.5 + 0.5 * sn(y * 1.5 + x / wdt * 0.5 - 3.0 * p));""",
        "Heat shimmer" to """
    return sn(y * 0.15 + (0.05 + 0.1 * d) * sin(T * (x * 2.0 + 3.0 * p)));""",
        "Drizzle ripples" to """
    float ix = floor(x); float iy = floor(y); float hh = h(ix, iy, z);
    float u = fr(p + hh);
    return ex_line(abs(dotAt(fr(x) - 0.5, fr(y) - 0.5, u * 0.45) - u * 0.45), 0.02 + 0.02 * d) * (1.0 - u);""",
        "Snow squall" to """
    float u = x * 0.8 + y * 0.6; float v = -x * 0.6 + y * 0.8;
    float bx = u * 2.0 + 5.0 * p; float by = v * 2.0;
    float ix = floor(bx); float iy = floor(by);
    float hh = h(ex_md(ix, 5.0), iy, z);
    return exp(-dotAt((fr(bx) - hh) * 0.5, fr(by) - 0.5, 0.1) * (30.0 - 15.0 * d));""",
        "Cartoon clouds" to """
    float bx = x * 0.5 - p; float by = y * 0.6;
    float lx = (fr(bx) - 0.5) * 2.0; float ly = (fr(by) - 0.5) * 1.7;
    float k = 0.8 + 0.4 * d;
    return max(ex_inside(len(lx, ly - 0.05), 0.3 * k), max(ex_inside(len(lx - 0.3 * k, ly + 0.05), 0.22 * k), ex_inside(len(lx + 0.3 * k, ly + 0.05), 0.22 * k)));""",
        "Glass droplets" to """
    return ex_inside(ex_vor(x * 1.2, y * 1.2, p, z, 0.1).x, 0.1 + 0.1 * d) * 0.8 + 0.2 * fbm(x, y, z, 2);""",
        "Rainbow arcs" to """
    return fr(len(x, y + 4.0) * (0.3 + 0.3 * d) - p);""",

        // ---- crystals & gems ----
        "Gem facets" to """
    float3 o = ex_vor(x, y, p, z, 0.15);
    return ss(0.0, 0.06 + 0.06 * d, o.y) * (0.3 + 0.7 * ex_tri(o.z + p));""",
        "Diamond rings" to """
    return fr((abs(fr(x * 0.8) - 0.5) + abs(fr(y * 0.8) - 0.5)) * (1.5 + d) - p);""",
        "Prism bands" to """
    return fr(x * 0.3 + y * 0.1 + (0.2 + 0.3 * d) * ex_tri(y * 0.5) - p);""",
        "Amethyst geode" to """
    return fr(len(x, y) * 0.6 + (0.3 + 0.4 * d) * fbm(x * 0.6, y * 0.6, z, 3) - p);""",
        "Ice crystals" to """
    float2 o = ex_hexXY(x * 0.8, y * 0.8);
    float r = len(o.x, o.y); float w = ex_wedge(atan(o.y, o.x) + T * p, 12.0);
    float lx = r * cos(w); float ly = r * sin(w);
    float arm = ex_line(ly, 0.02 + 0.02 * d) * ss(0.45, 0.4, r);
    float br = ex_line(abs(ly - abs(lx - 0.25) * 0.6 + 0.05), 0.015) * ss(0.35, 0.3, lx) * ss(0.15, 0.2, lx);
    return max(arm, br);""",
        "Gem sparkles" to """
    float v = 0.0;
    for (int l = 0; l < 4; l++) {
        float fl = float(l); float amount = exSparks.x;
        if (amount <= fl) break;
        float gx = x * 1.2 + fl * 7.31; float gy = y * 1.2 + fl * 3.57;
        float ix = floor(gx); float iy = floor(gy); float hh = h(ix, iy, z + fl * 11.0);
        if (amount < fl + 1.0 && h(ix, iy, z + 5.0 + fl * 11.0) >= amount - fl) continue;
        float lx = fr(gx) - 0.2 - 0.6 * hh; float ly = fr(gy) - 0.2 - 0.6 * h(ix, iy, z + 2.0 + fl * 11.0);
        float s = sn(p * (1.0 + floor(hh * 3.0)) + hh); float tw = s * s * s;
        v = max(v, ex_sparkle(DOTS_SHAPED > 0.5 ? -1.0 : exSparks.y, lx, ly, d, tw));
    }
    return v;""",
        "Triangle facets" to """
    float k = 0.8 + 0.8 * d;
    float u = x * k - y * k * 0.577; float v = y * k * 1.155;
    float up = fr(u) + fr(v) > 1.0 ? 1.0 : 0.0;
    return ex_tri(h(floor(u) * 2.0 + up, floor(v), z) + p);""",
        "Crystal lattice" to """
    float2 o = ex_hexXY(x, y);
    return max(ex_line(0.5 - ex_hexM(x, y), 0.02 + 0.02 * d) * 0.6, ex_inside(dotAt(o.x, o.y, 0.08), 0.08) * sn(len(x, y) * 0.3 - p));""",
        "Quartz shards" to """
    float3 o = ex_vor(x * 0.6, y * 1.6, p, z, 0.1);
    return 1.0 - ex_line(o.y, 0.03 + 0.03 * d) * 0.8 - 0.2 * o.z;""",
        "Ruby glow" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x) + T * p, 8.0);
    return exp(-r * (0.4 + 0.3 * d)) * (0.6 + 0.4 * sn(r * cos(w) * 2.0)) + ex_line(abs(r * sin(w)), 0.02) * 0.3;""",
        "Emerald cut" to """
    return fr(max(max(abs(x) * 0.8, abs(y)), (abs(x) * 0.8 + abs(y)) * 0.75) * (0.6 + 0.6 * d) - p);""",
        "Opal fire" to """
    return fr(flow(x * 0.6, y * 0.6, p, 1.0, 0.0, z, 4) * 2.0 + vnoise(x * 2.0, y * 2.0, z + 3.0) * (0.3 + 0.6 * d));""",
        "Glitter dust" to """
    float c = cellH(x * 4.0, y * 4.0, z);
    return ss(0.85 - 0.3 * d, 1.0, c) * sn(p * (1.0 + floor(c * 3.0)) + c * 7.0);""",
        "Crystal cave" to """
    float k = 0.8 + 0.6 * d;
    return 1.0 - ex_vor(x * k, y * k, p, z, 0.2).x;""",
        "Brilliant cut" to """
    float r = len(x, y); float w = ex_wedge(atan(y, x), 16.0);
    return fr(r * cos(w) * (0.6 + 0.4 * d) + r * sin(w) * 1.6 - p);""",
        "Salt crystals" to """
    float ix = floor(x * 1.2); float iy = floor(y * 1.2); float hh = h(ix, iy, z);
    float a = hh * T + T * p * (hh < 0.5 ? 1.0 : -1.0);
    float lx = fitX(fr(x * 1.2) - 0.5); float ly = fitY(fr(y * 1.2) - 0.5);
    return ex_polyIn(lx * cos(a) - ly * sin(a), lx * sin(a) + ly * cos(a), 4.0, (0.15 + 0.15 * h(ix, iy, z + 4.0)) * (0.7 + 0.5 * d));""",
        "Prism stripes" to """
    return fr(x * 0.5 + floor(y * (1.0 + d)) * 0.33 - p);""",
        "Sapphire veins" to """
    return exp(-ex_vor(x, y, p, z, 0.25).y * (20.0 - 12.0 * d));""",
        "Shattered glass" to """
    float r = len(x, y);
    return max(ex_line(ex_vor(x * 0.8, y * 0.8, p, z, 0.05).y, 0.02 + 0.02 * d), ex_line(abs(sin(9.0 * atan(y, x) / 2.0)) * r, 0.02) * ss(3.0, 0.5, r));""",
        "Pearls" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5; float r = len(lx, ly);
    float hl = exp(-len(lx + 0.12 * cos(T * p), ly + 0.12 * sin(T * p) + 0.05) * (12.0 - 6.0 * d));
    return ex_inside(r, 0.4) * (0.4 + 0.3 * (1.0 - r * 2.0) + 0.4 * hl);""",

        // ---- comic & manga ----
        "Ben-Day dots" to """
    return dotIn((x + y) * 1.4, (x - y) * 1.4, (0.2 + 0.2 * d) * (0.85 + 0.15 * sn(p)));""",
        "Halftone ripple" to """
    return dotIn(x * 2.0, y * 2.0, 0.05 + (0.2 + 0.2 * d) * sn(len(x, y) * 0.3 - p));""",
        "Focus lines" to """
    float an = ex_ang(x, y);
    float idx = floor(an * 120.0);
    float k = h(idx, ex_frameOf(p, 6.0), z);
    float start = 1.0 + k * (1.5 + 1.5 * d);
    return ss(start, start + 0.6, len(x, y)) * lineS(fr(an * 120.0) - 0.5, 0.25 + 0.2 * k, len(x, y));""",
        "Action lines" to """
    float row = floor(y * 6.0); float hh = h(row, 2.0, z);
    float ly = fr(y * 6.0) - 0.5;
    return exp(-abs(ly) * 8.0) * ss(0.6 - 0.4 * d, 1.0, fr(x * 0.15 - (2.0 + floor(hh * 2.0)) * p + hh));""",
        "Impact star" to """
    return fr(len(x, y) * 0.5 / (1.0 + (0.2 + 0.3 * d) * ex_tri(ex_ang(x, y) * 16.0)) - p);""",
        "Screentone lines" to """
    return lineC((x + y) * 3.0, (0.05 + 0.3 * d) * sn(y * 0.2 - p) + 0.02, (x - y) * 3.0);""",
        "Shoujo sparkles" to """
    float ix = floor(x); float iy = floor(y); float hh = h(ix, iy, z);
    float lx = fr(x) - 0.2 - 0.6 * hh; float ly = fr(y) - 0.2 - 0.6 * h(ix, iy, z + 1.0);
    float tw = sn(p * (1.0 + floor(hh * 2.0)) + hh);
    float star = (exp(-abs(lx) * 25.0 - abs(ly) * 5.0) + exp(-abs(ly) * 25.0 - abs(lx) * 5.0)) * tw;
    return max(star, ex_line(abs(len(lx + 0.3, ly + 0.2) - 0.15 - 0.1 * d), 0.015) * 0.6);""",
        "Shoujo flowers" to """
    float ix = floor(x * 0.8); float iy = floor(y * 0.8);
    float lx = fr(x * 0.8) - 0.5; float ly = fr(y * 0.8) - 0.5;
    float a = atan(ly, lx) - T * p * (ex_md(ix + iy, 2.0) < 0.5 ? 1.0 : -1.0);
    float r = len(lx, ly);
    float petal = ex_inside(r, (0.25 + 0.1 * d) * (0.55 + 0.45 * abs(cos(2.5 * a))));
    return petal * (0.55 + 0.45 * ex_inside(r, 0.07));""",
        "Comic panels" to """
    float ix = floor(x * 0.5); float iy = floor(y * 0.7);
    if (min(ex_di(x * 0.5), ex_di(y * 0.7)) < 0.03 + 0.04 * d) return 1.0;
    return ex_tri(h(ix, iy, z) + p) * 0.75;""",
        "Crosshatch shade" to """
    float shade = flow(x * 0.3, y * 0.3, p, 1.0, 0.0, z, 3);
    float a = lineC((x + y) * 4.0, 0.05 + 0.15 * d, (x - y) * 4.0) * ss(0.4, 0.5, shade);
    float b = lineC((x - y) * 4.0, 0.05 + 0.15 * d, (x + y) * 4.0) * ss(0.55, 0.65, shade);
    return max(a, b);""",
        "Shock zigzags" to """
    return lineC(x * 1.5 + (0.2 + 0.3 * d) * ex_tri(y * 2.0 - 2.0 * p), 0.06, y);""",
        "Pow bursts" to """
    float ix = floor(x * 0.7); float iy = floor(y * 0.7); float hh = h(ix, iy, z);
    float lx = fitX(fr(x * 0.7) - 0.5); float ly = fitY(fr(y * 0.7) - 0.5);
    float sz = (0.3 + 0.1 * d) * (0.8 + 0.2 * sn(2.0 * p + hh));
    return max(ex_starIn(lx, ly, 10.0, 0.6, sz) * 0.5, ex_starIn(lx, ly, 10.0, 0.6, sz * 0.6));""",
        "Gloom lines" to """
    float c = floor(x * 4.0);
    float l0 = 1.0 + h(c, 0.0, z) * (2.0 + 2.0 * d) * (0.8 + 0.2 * sn(p + h(c, 1.0, z)));
    return lineS(fr(x * 4.0) - 0.5, 0.12, y * 2.0) * ss(l0, l0 - 0.6, y + 3.0);""",
        "Dramatic spotlight" to """
    float r = len(x, y);
    return exp(-r * (0.5 + 0.5 * d)) + 0.3 * ss(0.6, 0.8, h(ex_md(floor(ex_ang(x, y) * 90.0 + 90.0 * p), 90.0), 0.0, z)) * ss(1.0, 3.0, r);""",
        "Two-size dots" to """
    return max(dotIn(x * 1.2, y * 1.2 - p, 0.3), dotIn(x * 1.2 + 0.5, y * 1.2 + 0.5 + p, 0.1 + 0.1 * d));""",
        "Manga rain" to """
    float u = x * 0.3 + y;
    return lineC(x * 3.0 - y, 0.04, y * 1.5) * ss(0.6 - 0.4 * d, 0.9, sn(u * 0.5 - 2.0 * p + h(floor(x * 3.0 - y), 0.0, z)));""",
        "Inked waves" to """
    return lineC(y * 1.2 + 0.35 * sin(T * (x * 0.5 + p)) + 0.15 * sin(T * (x * 1.5 - p)), 0.05 + 0.05 * d, x);""",
        "Halftone vignette" to """
    return dotIn(x * 2.0, y * 2.0, 0.45 * ss(1.0 - 0.8 * d, 4.0, len(x, y)) * (0.9 + 0.1 * sn(p)));""",
        "Rush lines" to """
    float k = h(ex_md(floor(ex_ang(x, y) * 90.0 + 90.0 * p), 90.0), 0.0, z);
    return ss(0.5 + 0.4 * d, 0.6 + 0.4 * d, k) * ss(0.8, 1.5, len(x, y));""",
        "Pop art split" to """
    float side = sn((x - y) * 0.15 - p);
    if (side > 0.5) return dotIn(x * 2.0, y * 2.0, 0.2 + 0.15 * d);
    return lineC((x + y) * 2.0, 0.12 + 0.1 * d, (x - y) * 2.0);""",

        // ---- sci-fi & HUD ----
        "Phased array" to """
    float a = T * p;
    return dotIn(x * 2.0, y * 2.0, 0.12 + 0.1 * d) * (0.2 + 0.8 * exp(-abs(fr((x * cos(a) + y * sin(a)) * 0.3 - 2.0 * p) - 0.5) * 10.0));""",
        "Hex shield" to """
    return exp(-abs(0.5 - ex_hexM(x, y)) * (30.0 - 15.0 * d)) * (0.4 + 0.6 * sn(len(x, y) * 0.3 - p));""",
        "Circuit pulses" to """
    float ix = floor(x * 1.5); float iy = floor(y * 1.5);
    float lx = fr(x * 1.5) - 0.5; float ly = fr(y * 1.5) - 0.5;
    float tr = h(ix, iy, z) < 0.5 ? lineS(ly, 0.04 + 0.03 * d, lx) : lineS(lx, 0.04 + 0.03 * d, ly);
    float pad = ex_inside(dotAt(lx, ly, 0.12), 0.12) * (h(ix, iy, z + 1.0) < 0.4 ? 1.0 : 0.0);
    float s = sn((x + y) * 0.3 - p); s = s * s;
    return max(tr, pad) * (0.4 + 0.6 * s * s);""",
        "Holo globe" to """
    float rad = 2.2; float r = len(x, y);
    if (r > rad) return 0.0;
    float zz = sqrt(rad * rad - r * r);
    float lon = atan(x, zz) / T * (12.0 + floor(d * 12.0)) + 12.0 * p;
    float lat = asin(clamp(y / rad, -1.0, 1.0)) / T * 12.0;
    return max(lineC(lon, 0.04, lat), lineC(lat, 0.04, lon)) * (0.4 + 0.6 * zz / rad) + ex_line(abs(r - rad), 0.03);""",
        "Stargate ring" to """
    float r = len(x, y);
    float band = ss(0.3, 0.25, abs(r - 1.8));
    float glyph = ss(0.5, 0.6, h(ex_md(floor((ex_ang(x, y) + p) * 39.0), 39.0), 0.0, z)) * ss(0.15, 0.1, abs(r - 1.8));
    float pool = r < 1.5 ? (0.3 + 0.3 * d) * sn(r * 2.0 - 2.0 * p) + 0.2 : 0.0;
    return max(band * 0.5 + glyph * 0.5, pool);""",
        "Holo scanlines" to """
    return 0.5 + 0.35 * sin(T * (y * (3.0 + 3.0 * d) - 4.0 * p)) + 0.15 * (cellH(x * 8.0, y * 8.0, z + ex_frameOf(p, 8.0)) - 0.5);""",
        "Targeting rings" to """
    float r = len(x, y); float an = ex_ang(x, y); float v = 0.0;
    for (int k = 1; k <= 3; k++) {
        float fk = float(k);
        float dash = ss(0.4, 0.6, sn(an * (4.0 * fk) + (k == 2 ? p : -p) * fk));
        v = max(v, lineS(r - fk * (0.7 + 0.3 * d), 0.03, ang(x, y) * 8.0) * dash);
    }
    return max(v, ex_line(min(abs(x), abs(y)), 0.015) * ss(3.5, 0.5, r) * 0.6);""",
        "Station windows" to """
    float bx = x * 2.0 - 4.0 * p; float by = y * 3.0;
    float ix = floor(bx); float iy = floor(by);
    float flick = h(ex_md(ix, 4.0), iy, z + 9.0) < 0.15 ? ex_frameOf(p, 4.0) : 0.0;
    if (h(ex_md(ix, 4.0), iy, z + flick * 7.0) < 0.4 + 0.4 * d) return ex_inside(ex_boxD(fr(bx) - 0.5, fr(by) - 0.5, 0.3, 0.25, 0.05), 0.0);
    return 0.0;""",
        "Laser floor" to """
    if (y < 0.05) return exp(y * 1.5) * 0.3;
    float dep = 1.0 / y;
    return max(lineC(x * dep * 0.5, 0.04, dep * (0.5 + 0.5 * d) + p), lineC(dep * (0.5 + 0.5 * d) + p, 0.04, x * dep * 0.5)) * ss(0.0, 0.8, y);""",
        "Tesla arcs" to """
    float row = floor(y * 0.8); float ly = fr(y * 0.8) - 0.5;
    float f = ex_frameOf(p, 12.0);
    float jag = (vnoise(x * 3.0, row * 7.0 + f * 13.0, z) - 0.5) * (0.3 + 0.4 * d) + (vnoise(x * 9.0, row * 5.0 + f * 11.0, z + 1.0) - 0.5) * 0.1;
    return exp(-abs(ly - jag) * 40.0) * (h(row, f, z + 3.0) < 0.6 ? 1.0 : 0.15);""",
        "Ring rush" to """
    float r = len(x, y) + 0.05;
    return exp(-abs(fr(log(r) * (1.5 + 1.5 * d) - p) - 0.5) * 12.0) * ss(0.05, 0.6, r) * (0.6 + 0.4 * sn(ex_ang(x, y) * 12.0));""",
        "Tractor beam" to """
    float wdt = 0.6 + max(y + 3.0, 0.0) * (0.1 + 0.15 * d);
    float s = sn(y * 1.5 + 2.0 * p);
    return ss(1.0, 0.85, abs(x) / wdt) * (0.4 + 0.6 * s * s * s);""",
        "Wire terrain" to """
    return max(lineC(y * 1.5 + (0.2 + 0.3 * d) * sin(T * (x * 0.3 + p)) * sin(T * y * 0.2), 0.03, x * 1.5), lineC(x * 1.5, 0.02, y * 1.5) * 0.6);""",
        "Light pillars" to """
    float c = floor(x * 0.8); float hh = h(c, 0.0, z);
    return exp(-abs(fr(x * 0.8) - 0.5) * (12.0 - 6.0 * d)) * sn(p * (1.0 + floor(hh * 3.0)) + hh) * (0.6 + 0.4 * sn(y * 0.3 - p));""",
        "Portal swirl" to """
    return fr(ex_ang(x, y) * 2.0 + (0.3 + 0.4 * d) / (len(x, y) + 0.2) - p);""",
        "Force field" to """
    float wv = 0.15 * (0.5 + d) * sin(T * (len(x, y) * 0.4 - p));
    return exp(-abs(0.5 - ex_hexM(x + wv, y + wv)) * 20.0);""",
        "Binary blocks" to """
    float c = h(floor(x * 3.0), floor(y * 3.0) + ex_frameOf(p, 8.0) * 977.0, z);
    return ss(0.6 - 0.3 * d, 0.62 - 0.3 * d, c) * ex_line(max(abs(fr(x * 3.0) - 0.5), abs(fr(y * 3.0) - 0.5)), 0.38);""",
        "HUD brackets" to """
    float ix = floor(x * 0.7); float iy = floor(y * 0.7);
    float lx = abs(fr(x * 0.7) - 0.5); float ly = abs(fr(y * 0.7) - 0.5);
    float br = (ex_line(abs(lx - 0.35), 0.02) * ss(0.2, 0.22, ly) + ex_line(abs(ly - 0.35), 0.02) * ss(0.2, 0.22, lx)) * ss(0.37, 0.36, max(lx, ly));
    return br * (0.4 + 0.6 * ss(0.4, 0.6, sn(2.0 * p + h(ix, iy, z)) * (0.5 + d)));""",
        "Plasma orb" to """
    float r = len(x, y);
    return exp(-r * 0.7) + 0.3 * sn(ex_ang(x, y) * (6.0 + floor(d * 6.0)) + r - 2.0 * p) * exp(-r * 0.5);""",
        "Signal waves" to """
    float row = floor(y * 0.5);
    return lineS(fr(y * 0.5) - 0.5 - (0.15 + 0.15 * d) * sin(T * (x * 0.4 + row * 0.3 - p)), 0.02, x);""",

        // ---- soft & pastel ----
        "Hex bokeh" to """
    float v = 0.0;
    for (int l = 0; l <= 1; l++) {
        float fl = float(l);
        float k = 0.5 + fl * 0.4;
        float bx = x * k - 3.0 * (1.0 + fl) * p; float by = y * k;
        float ix = ex_md(floor(bx), 3.0); float iy = floor(by); float hh = h(ix, iy, z + fl * 11.0);
        v += ex_polyIn(fitX(fr(bx) - 0.3 - 0.4 * hh), fitY(fr(by) - 0.3 - 0.4 * h(ix, iy, z + fl * 11.0 + 1.0)), 6.0, 0.15 + 0.08 * d) * (0.3 + 0.4 * hh);
    }
    return v;""",
        "Pastel blobs" to """
    return cl((ex_blobs(x, y, p, 4, 0.2 + 0.1 * d) - 0.5) * 0.6);""",
        "Pastel marble" to """
    return sn(x * 0.3 + (1.5 + 2.0 * d) * flow(x * 0.4, y * 0.4, p, 1.0, 1.0, z, 4));""",
        "Gentle waves" to """
    return sn(y * 0.4 + (0.1 + 0.2 * d) * sin(T * (x * 0.3 + p)));""",
        "Watercolor wash" to """
    float f = flow(x * 0.4, y * 0.4, p, 1.0, 0.0, z, 4);
    return f * 0.8 + 0.2 * ss(0.48, 0.5 + 0.1 * d, f);""",
        "Soft polka" to """
    return dotIn(x + p, y, 0.2 + 0.15 * d);""",
        "Pastel plaid" to """
    return (sn(x * 0.5 - p) + sn(y * 0.5)) * 0.4 + max(lineC(x * 2.0, 0.02 + 0.03 * d, y * 2.0), lineC(y * 2.0, 0.02 + 0.03 * d, x * 2.0)) * 0.2;""",
        "Ombre drift" to """
    return sn(y * (0.1 + 0.15 * d) - p);""",
        "Dreamy swirl" to """
    return ex_tri(ex_ang(x, y) + len(x, y) * (0.1 + 0.2 * d) - p);""",
        "Heartbeat grid" to """
    float ix = floor(x); float iy = floor(y);
    float beat = sn(p - (ix + iy) * (0.05 + 0.1 * d));
    return ex_heartIn(fitX(fr(x) - 0.5), fitY(fr(y) - 0.5), 0.2 + 0.12 * beat) * (0.5 + 0.5 * beat);""",
        "Soft stars" to """
    float ix = floor(x); float iy = floor(y); float hh = h(ix, iy, z);
    return ex_starIn(fitX(fr(x) - 0.5), fitY(fr(y) - 0.5), 5.0, 0.45, (0.2 + 0.1 * d) * (0.7 + 0.3 * sn(p + hh))) * (0.5 + 0.5 * hh);""",
        "Bubble float" to """
    float bx = x; float by = y + 2.0 * p;
    float ix = floor(bx); float iy = floor(by); float hh = ex_rowH(ix, iy, z, 2.0);
    float r = dotAt(fr(bx) - 0.5 + 0.1 * sin(T * (by * 0.5 + hh)), fr(by) - 0.5, (0.15 + 0.2 * hh) * (0.7 + 0.5 * d));
    return ex_line(abs(r - (0.15 + 0.2 * hh) * (0.7 + 0.5 * d)), 0.02) + 0.3 * ex_inside(r, 0.05);""",
        "Marshmallow tiles" to """
    float ix = floor(x); float iy = floor(y);
    return ex_inside(shp(fitX(fr(x) - 0.5), fitY(fr(y) - 0.5), 0.36, 0.0, ex_boxD(fitX(fr(x) - 0.5), fitY(fr(y) - 0.5), 0.38, 0.38, 0.1 + 0.15 * d)), 0.0) * (0.4 + 0.6 * ex_tri(h(ix, iy, z) + p));""",
        "Pastel rainbow" to """
    return fr(y * 0.3 + (0.05 + 0.15 * d) * sin(T * (x * 0.3 + p)));""",
        "Cloud pillows" to """
    float sc = fr(x) - 0.5;
    return sn(y * 0.5 - (0.4 + 0.6 * d) * sqrt(max(0.0, 0.25 - sc * sc)) - p);""",
        "Pastel argyle" to """
    float u = (x + y) * 0.7; float v = (x - y) * 0.7 - 2.0 * p;
    return chkd(u, v) * 0.5 + max(lineC((x + y) * 0.7, 0.02 + 0.03 * d, (x - y) * 0.7), lineC((x - y) * 0.7, 0.02 + 0.03 * d, (x + y) * 0.7)) * 0.5;""",
        "Falling petals" to """
    float bx = x * 1.2; float by = y * 1.2 - 3.0 * p;
    float ix = floor(bx); float iy = floor(by); float hh = ex_rowH(ix, iy, z, 3.0);
    float a = hh * T + T * p * (hh < 0.5 ? 1.0 : -1.0);
    float lx = fitX(fr(bx) - 0.5); float ly = fitY(fr(by) - 0.5);
    float u = lx * cos(a) + ly * sin(a); float v = -lx * sin(a) + ly * cos(a);
    return ex_inside(shp(u, v, 0.18 + 0.08 * d, 0.15 + 0.08 * d, len(u, v * 2.0)), 0.15 + 0.08 * d);""",
        "Soft halos" to """
    return sn(len(x, y) * (0.3 + 0.4 * d) - p) * exp(-len(x, y) * 0.15);""",
        "Lavender haze" to """
    return flow(x * (0.3 + 0.3 * d), y * 0.3, p, 1.0, -1.0, z, 3);""",

        // ---- glitch & noise art ----
        "Static roll" to """
    float q = 10.0 + 20.0 * d;
    return cellH(x * q, y * q, z + ex_frameOf(p, 12.0) * 131.0) * (0.4 + 0.6 * exp(-abs(fr(y * 0.15 - p) - 0.5) * 8.0));""",
        "Signal lost" to """
    float f = ex_frameOf(p, 10.0);
    float sh = h(floor(y * 4.0), f, z) > 0.9 - 0.2 * d ? 0.5 : 0.0;
    return floor(x * 0.7 + sh) * 0.143;""",
        "Corrupt blocks" to """
    float f = ex_frameOf(p, 8.0);
    float k = h(floor(x * 0.5), floor(y * 2.0), z + f) > 0.6 ? 4.0 : 1.0;
    return h(floor(x * k), floor(y * k), z + f * 3.0 + floor(d * 10.0));""",
        "Scan tear" to """
    float row = floor(y * 3.0);
    float off = (h(row, ex_frameOf(p, 8.0), z) - 0.5) * (0.5 + 2.0 * d);
    return sn(x * 0.4 + off - p);""",
        "CRT roll" to """
    return 0.3 + 0.2 * sin(T * y * 4.0) + 0.5 * exp(-abs(fr(y * (0.1 + 0.1 * d) - p) - 0.5) * 10.0);""",
        "Moiré dots" to """
    float a = (0.05 + 0.1 * d) * sin(T * p);
    float u = x * cos(a) - y * sin(a); float v = x * sin(a) + y * cos(a);
    float m1 = dotIn(x * 2.0, y * 2.0, 0.25); float m2 = dotIn(u * 2.0, v * 2.0, 0.25);
    return abs(m1 - m2);""",
        "Datamosh smear" to """
    float q = 2.0 + 4.0 * d;
    return flow(floor(x * q) / q * 3.0, y * 0.5, p, 0.0, 2.0, z, 4) * 1.5;""",
        "Bitcrush" to """
    float q = 0.4 + 1.2 * d;
    return sn(floor(x * q) / q * 0.3 + floor(y * q) / q * 0.2 - p);""",
        "VHS tracking" to """
    float band = exp(-abs(fr(y * 0.1 - p) - 0.5) * 12.0);
    float f = ex_frameOf(p, 10.0);
    float xx = x + band * (0.5 + d) * (cellH(y * 20.0, 0.0, z + f) - 0.5);
    return sn(xx * 0.3) * (1.0 - band * 0.5) + band * 0.5 * cellH(x * 15.0, y * 15.0, z + f);""",
        "Glitch stripes" to """
    float row = floor(y * (2.0 + 4.0 * d));
    return fr(x * 0.05 + h(row, ex_frameOf(p, 6.0), z) * 0.6 + p);""",
        "Sand noise" to """
    float q = 3.0 + 3.0 * d;
    return flow(x * q, y * q, p, 6.0, 0.0, z, 2);""",
        "Error windows" to """
    float bx = x * 0.6 + p; float by = y * 0.6 + p;
    float ix = floor(bx); float iy = floor(by);
    float dg = ix - iy; float pr = ex_md(ix + iy, 2.0);
    float hw = 0.25 + 0.2 * h(dg, pr, z); float hh = 0.15 + 0.15 * h(dg, pr, z + 1.0);
    float win = ex_inside(ex_boxD(fr(bx) - 0.5, fr(by) - 0.5, hw, hh, 0.01), 0.0);
    return win * (h(dg, pr, z + 2.0) < 0.4 + 0.5 * d ? 1.0 : 0.0);""",
        "Chroma noise" to """
    float q = 4.0 + 8.0 * d;
    return vnoise(x * q, y * q, z + ex_frameOf(p, 8.0) * 17.0);""",
        "Ordered dither" to """
    float ix = ex_md(floor(x * 8.0), 4.0); float iy = ex_md(floor(y * 8.0), 4.0);
    // the 4 x 4 Bayer matrix: 4 * b2(low bits) + b2(high bits), b2(a, b) = (2a + 3b) mod 4
    float lo = ex_md(2.0 * ex_md(ix, 2.0) + 3.0 * ex_md(iy, 2.0), 4.0);
    float hi = ex_md(2.0 * floor(ix / 2.0) + 3.0 * floor(iy / 2.0), 4.0);
    float bayer = (4.0 * lo + hi) / 16.0;
    return sn(y * (0.1 + 0.2 * d) - p) > bayer + 0.03 ? 1.0 : 0.0;""",
        "Pixel sort" to """
    return flow(floor(x * 6.0) / 6.0 * 3.0, y * (0.05 + 0.15 * d), p, 0.0, 1.0, z, 2);""",
        "Broken screen" to """
    float3 o = ex_vor(x * 0.7, y * 0.7, 0.0, z, 0.0);
    return ex_line(o.y, 0.02 + 0.02 * d) * (0.6 + 0.4 * sn(3.0 * p + o.z));""",
        "Line noise" to """
    float f = ex_frameOf(p, 16.0);
    return h(floor(y * (8.0 + 16.0 * d)), f, z) * ss(0.3, 0.6, h(floor(x * 2.0), floor(y * 8.0), z + f));""",
        "Glitch checker" to """
    float row = floor(y);
    float off = h(row, ex_frameOf(p, 8.0), z) > 0.7 - 0.4 * d ? 0.5 : 0.0;
    return chkr(x + off, y);""",
        "Beat pattern" to """
    float k = 0.6 + 0.8 * d;
    return 0.5 + 0.25 * sin(T * (x * k - p)) + 0.25 * sin(T * (x * k * 1.125 + y * 0.1 + p));""",
        "Corrupt gradient" to """
    float blk = h(floor(x * 0.7), floor(y * 2.0), z + ex_frameOf(p, 6.0));
    return ex_tri(x * 0.1 + y * 0.05 + (blk > 0.75 ? blk * (0.2 + 0.5 * d) : 0.0) + p);""",

        // ---- bold & graphic ----
        "Bauhaus quarters" to """
    float ix = floor(x * 0.8); float iy = floor(y * 0.8);
    float lx = fr(x * 0.8); float ly = fr(y * 0.8);
    float q = floor(h(ix, iy, z) * 4.0);
    float cx = (q > 0.5 && q < 2.5) ? 1.0 : 0.0; float cy = q > 1.5 ? 1.0 : 0.0;
    return ex_inside(len(lx - cx, ly - cy), 0.7 + 0.3 * d) * (0.5 + 0.5 * ex_tri(h(ix, iy, z + 3.0) + p));""",
        "Memphis mix" to """
    float ix = floor(x * 0.8); float iy = floor(y * 0.8); float hh = h(ix, iy, z);
    float a = hh * T + T * p * (hh < 0.5 ? 1.0 : -1.0);
    float lx = fitX(fr(x * 0.8) - 0.5); float ly = fitY(fr(y * 0.8) - 0.5);
    float u = lx * cos(a) + ly * sin(a); float v = -lx * sin(a) + ly * cos(a);
    float w = 0.03 + 0.02 * d;
    float sel = floor(h(ix, iy, z + 1.0) * 3.0);
    float shape = 0.0;
    if (sel < 0.5) shape = ex_line(abs(shp(u, v, 0.18, 0.18, len(u, v)) - 0.18), w);
    else if (sel < 1.5) shape = ex_polyIn(u, v, 3.0, 0.16) * (1.0 - ex_polyIn(u, v, 3.0, 0.16 - w * 1.5));
    else shape = ex_line(abs(v - 0.08 * sin(T * u * 3.0)), w) * ss(0.3, 0.26, abs(u));
    return shape * (h(ix, iy, z + 2.0) < 0.5 ? 0.5 : 1.0);""",
        "Bold diagonals" to """
    return sn((x - y) * (0.2 + 0.3 * d) - p);""",
        "Mondrian" to """
    float bx = x * 0.35; float by = y * 0.35;
    float ix = floor(bx); float iy = floor(by);
    float sx = 0.3 + 0.4 * h(ix, iy, z); float sy = 0.3 + 0.4 * h(ix, iy, z + 1.0);
    float lx = fr(bx); float ly = fr(by);
    if (min(min(lx, 1.0 - lx), min(ly, 1.0 - ly)) < 0.02 || abs(lx - sx) < 0.02 || abs(ly - sy) < 0.02) return 0.0;
    float q = (lx < sx ? 0.0 : 1.0) + (ly < sy ? 0.0 : 2.0);
    float c = h(ix * 4.0 + q, iy, z + 5.0);
    return c < 0.25 + 0.2 * d ? 0.4 + 0.6 * ex_tri(c * 4.0 + p) : 0.5;""",
        "Pop targets" to """
    float ix = floor(x * 0.6); float iy = floor(y * 0.6);
    return fr(dotD(x * 0.6, y * 0.6, 0.2) * (2.0 + 3.0 * d) + h(ix, iy, z) - p);""",
        "Turning split" to """
    return sn((x * cos(T * p) + y * sin(T * p)) * (0.15 + 0.3 * d));""",
        "Concentric hexagons" to """
    return fr(max(abs(x) * 0.866 + abs(y) * 0.5, abs(y)) * (0.3 + 0.5 * d) - p);""",
        "Spinning crosses" to """
    float ix = floor(x * 0.8); float iy = floor(y * 0.8);
    float a = T * p * (ex_md(ix + iy, 2.0) < 0.5 ? 1.0 : -1.0);
    float lx = fr(x * 0.8) - 0.5; float ly = fr(y * 0.8) - 0.5;
    float u = abs(lx * cos(a) + ly * sin(a)); float v = abs(-lx * sin(a) + ly * cos(a));
    float arm = 0.3; float th = 0.07 + 0.05 * d;
    return ((u < arm && v < th) || (v < arm && u < th)) ? 1.0 : 0.0;""",
        "Truchet tubes" to """
    float bx = x * 1.2 - 4.0 * p;
    float ix = floor(bx); float iy = floor(y * 1.2);
    float lx = fr(bx) - 0.5; float ly = fr(y * 1.2) - 0.5;
    if (h(ex_md(ix, 4.0), iy, z) < 0.5) lx = -lx;
    float w = 0.12 + 0.1 * d;
    float dd = min(abs(len(lx - 0.5, ly - 0.5) - 0.5), abs(len(lx + 0.5, ly + 0.5) - 0.5));
    return dd < w ? 1.0 - dd / w * 0.8 : 0.0;""",
        "Thick wave bands" to """
    return fr(y * 0.4 + (0.3 + 0.4 * d) * sin(T * (x * 0.25 + p)));""",
        "Off-center targets" to """
    float m = 99.0;
    for (int k = 0; k <= 2; k++) {
        float a = T * (p + float(k) / 3.0);
        m = min(m, len(x - 1.5 * cos(a), y - 1.5 * sin(a)));
    }
    return sn(m * (0.6 + 0.6 * d) - p);""",
        "Half moons" to """
    float ix = floor(x); float iy = floor(y);
    float a = T * (ex_md(ix + iy, 4.0) / 4.0 + p);
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    return ex_inside(shp(lx, ly, 0.35 + 0.1 * d, 0.35 + 0.1 * d, len(lx, ly)), 0.35 + 0.1 * d) * (lx * cos(a) + ly * sin(a) > 0.0 ? 1.0 : 0.0);""",
        "Polar checker" to """
    return ex_par(ex_ang(x, y) * (8.0 + 4.0 * floor(d * 3.0)) + 2.0 * p, len(x, y) * 1.2 - 2.0 * p);""",
        "Dots & stripes" to """
    if (ex_md(floor(y), 2.0) < 0.5) return dotIn(x + p, y, 0.25 + 0.1 * d);
    return lineC(x * 2.0 - 2.0 * p, 0.12 + 0.1 * d, y);""",
        "Venn circles" to """
    float c = 0.0;
    for (int k = 0; k <= 2; k++) {
        float a = T * (p + float(k) / 3.0);
        c += ex_inside(len(x - cos(a), y - sin(a)), 1.4 + 0.6 * d);
    }
    return c / 3.0;""",
        "Bold triangles" to """
    float u = x * (0.6 + 0.6 * d) - 2.0 * p; float v = y * (0.6 + 0.6 * d);
    bool up = fr(u) + fr(v) > 1.0;
    bool ev = ex_md(floor(u) + floor(v), 2.0) < 0.5;
    return up == ev ? 1.0 : 0.0;""",
        "Plus grid" to """
    float ix = floor(x); float iy = floor(y);
    float lx = abs(fr(x) - 0.5); float ly = abs(fr(y) - 0.5);
    float w = 0.08 + 0.04 * d;
    float pl = ((lx < 0.3 && ly < w) || (ly < 0.3 && lx < w)) ? 1.0 : 0.0;
    return pl * (0.5 + 0.5 * sn(p + (ix + iy) * 0.25));""",
        "Rainbow arches" to """
    float lx = fr(x * 0.6) - 0.5; float ly = fr(y * 0.6) - 1.0;
    return fr(len(lx, ly) * (2.0 + 2.0 * d) - p);""",
        "Pinwheel tiles" to """
    float lx = fr(x * 0.8) - 0.5; float ly = fr(y * 0.8) - 0.5;
    return fr(floor(ex_ang(lx, ly) * 4.0) / 4.0 * (1.0 + floor(d * 2.0)) + p);""",
        "Bold weave" to """
    float k = 0.5 + 0.5 * d;
    return ex_par(x * k, y * k) > 0.5 ? sn(x * 2.0 - p) : sn(y * 2.0 - p);""",
    )
}
