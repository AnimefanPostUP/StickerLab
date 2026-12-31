package com.subspace.stickerlab.anim

/** Background styles as shader fields for [GpuBgStyles] (see there for what a body is). */
object GpuBgBasics {
    /** AGSL helpers these bodies use besides [GpuBgStyles]' LIB (names start with a prefix of this file). */
    const val EXTRA = """
float ba_at(float y, float x) { return (x == 0.0 && y == 0.0) ? 0.0 : atan(y, x); }
float ba_ang(float x, float y) { return ba_at(y, x) / T + 0.5; }
float ba_tri(float v) { return abs(fr(v) * 2.0 - 1.0); }
float ba_di(float v) { return 0.5 - abs(fr(v) - 0.5); }
float ba_in(float dist, float r) { return cl(0.5 + (r - dist) * 6.0); }
float ba_ln(float dist, float w) { return cl(0.5 + (w - dist) * 12.0); }
float ba_con(float v, float k) { return cl((v - 0.5) * k + 0.5); }
float ba_par(float x, float y) { return mod(floor(x) + floor(y), 2.0); }
float3 ba_vor(float x, float y, float p, float s, float mv) {
    float ix = floor(x); float iy = floor(y);
    float f1 = 9.0; float f2 = 9.0; float id = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float cx = ix + float(i); float cy = iy + float(j);
            float h1 = h(cx, cy, s); float h2 = h(cx, cy, s + 31.0);
            float px = cx + 0.5 + (h1 - 0.5) * 0.5 + mv * sin(T * (p + h1));
            float py = cy + 0.5 + (h2 - 0.5) * 0.5 + mv * cos(T * (p + h2));
            float dd = len(x - px, y - py);
            if (dd < f1) { f2 = f1; f1 = dd; id = h(cx, cy, s + 77.0); } else if (dd < f2) { f2 = dd; }
        }
    }
    return float3(f1, f2 - f1, id);
}
float ba_md(float v, float m) { return v - floor(v / m) * m; }
float ba_hexR(float x, float y, float r, float edge) {
    float ax = ba_md(x, 1.0) - 0.5; float ay = ba_md(y, 1.732) - 0.866;
    float bx = ba_md(x - 0.5, 1.0) - 0.5; float by = ba_md(y - 0.866, 1.732) - 0.866;
    bool a = ax * ax + ay * ay < bx * bx + by * by;
    float qx = fitX(a ? ax : bx); float qy = fitY(a ? ay : by); float gx = abs(qx); float gy = abs(qy);
    return shp(qx, qy, r, edge, max(gx * 0.5 + gy * 0.866, gx));
}
float ba_hexM(float x, float y) { return ba_hexR(x, y, 0.4, 0.5); }
float ba_hexId(float x, float y, float s) {
    float ax = ba_md(x, 1.0) - 0.5; float ay = ba_md(y, 1.732) - 0.866;
    float bx = ba_md(x - 0.5, 1.0) - 0.5; float by = ba_md(y - 0.866, 1.732) - 0.866;
    bool a = ax * ax + ay * ay < bx * bx + by * by;
    float cx = x - (a ? ax : bx); float cy = y - (a ? ay : by);
    return h(floor(cx * 2.0 + 0.5), floor(cy / 0.866 + 0.5), s);
}
float ba_heart(float x, float y) {
    float ax = abs(x);
    if (y + ax > 1.0) return len(ax - 0.25, y - 0.75) - 0.35355;
    float m = max(ax + y, 0.0) * 0.5;
    return sqrt(min(ax * ax + (y - 1.0) * (y - 1.0), (ax - m) * (ax - m) + (y - m) * (y - m))) * sign(ax - y);
}
float ba_heartIn(float lx, float ly, float size) { if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.5, 0.0, 0.0)); return ba_in(ba_heart(lx / size, -ly / size + 0.5) * size, 0.0); }
float ba_starIn(float lx, float ly, float n, float inner, float size) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.83, 0.0, 0.0));
    float k = abs(fr((ba_ang(lx, ly) - 0.25) * n) - 0.5) * 2.0;
    return ba_in(len(lx, ly), size * (inner + (1.0 - inner) * k * k));
}
float ba_polyIn(float lx, float ly, float n, float r) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, r * 1.1, 0.0, 0.0));
    float a = ba_at(ly, lx); float seg = T / n;
    return ba_in(len(lx, ly) * cos(floor(0.5 + a / seg) * seg - a), r);
}
float ba_segD(float px, float py, float ax, float ay, float bx, float by) {
    float dx = bx - ax; float dy = by - ay;
    float t = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 0.000001));
    return len(px - ax - dx * t, py - ay - dy * t);
}
float ba_blobs(float x, float y, float p, float n, float size) {
    float v = 0.0;
    for (int i = 0; i < 8; i++) {
        float fi = float(i);
        if (fi >= n) break;
        float bx = 1.6 * sin(T * p + fi * 2.1);
        float by = 1.4 * sin(2.0 * T * p + fi * 1.3);
        float dd = (x - bx) * (x - bx) + (y - by) * (y - by);
        v += size / (dd + 0.01);
    }
    return v;
}
"""

    val BODIES: Map<String, String> = mapOf(
        // ---- basics (Solid and Flash are flat: not drawn by shaders) ----
        "Rainbow" to "return fr(x * 0.25 + p);",
        "Stripes" to "return band(x * 0.5 + p + 0.25, y * 0.5);",
        "Rays" to "return sn(ba_ang(x, y) * (4.0 + floor(d * 16.0 + 0.5)) + p);",
        "Checker" to "return chke(x + p, y + p, cl(0.5 + 4.0 * sin(3.1415927 * (x + p)) * sin(3.1415927 * (y + p))));",
        "Dots" to "return dotIn(x + p, y, 0.15 + 0.25 * d);",

        // ---- stripes & lines ----
        "Candy stripes" to "return band((x + y) * 0.7 + p, (x - y) * 0.7);",
        "Pinstripes" to "return lineC(x * 1.5 + p, 0.02 + 0.08 * d, y);",
        "Wavy stripes" to "return band(x + (0.15 + 0.35 * d) * sin(T * (y * 0.4 + p)), y);",
        "Zigzag" to "return band(y * 1.2 + (0.3 + 0.6 * d) * ba_tri(x) + p, x);",
        "Chevron" to "return fr(y * 0.6 + abs(fr(x * 0.5) - 0.5) * (0.6 + d) + p);",
        "Barber pole" to "return fr((x + y) * 0.35 + p);",
        "Gradient stripes" to "return fr(x * 0.5 + p);",
        "Twisted stripes" to """
    float q = len(x, y) * (0.1 + 0.4 * d) * T + T * p;
    return sn(x * cos(q) - y * sin(q));""",
        "Scanlines" to "return cl(ba_tri(y * 3.0 + p) + (d - 0.5));",
        "Plaid" to "return (sn(x * 0.8 + p) + sn(y * 0.8)) * 0.5;",
        "Tartan" to """
    return (ba_tri(x * 1.2 + p) + ba_tri(y * 1.2) + 0.6 * ba_ln(ba_di(x * 4.0 + 4.0 * p), 0.06) + 0.6 * ba_ln(ba_di(y * 4.0), 0.06)) / 3.2;""",
        "Rainbow stripes" to "return fr(x * 0.4 + p);",
        "Neon lines" to "return lineG(fr(x * 0.7 + p) - 0.5, 14.0 - 8.0 * d, y);",
        "Ribbon waves" to "return fr(y * 0.4 + 0.35 * sin(T * (x * 0.25 + p)));",
        "Corduroy" to "return 0.7 * ba_tri(x * 3.0 + p) + 0.3 * flow(x * 3.0, y * 0.5, p, 0.0, 2.0, z, 3);",
        "Ticker tape" to """
    float r = floor(y * 2.0); float hh = h(r, 3.0, z);
    float n = (1.0 + floor(hh * 3.0)) * (hh > 0.5 ? 1.0 : -1.0);
    return sn(x * (0.6 + hh) + n * p);""",
        "Cross hatch" to """
    float w = 0.03 + 0.07 * d;
    return max(lineC(x + y + p, w, x - y), lineC(x - y, w, x + y + p));""",
        "Sound bars" to """
    float c = floor(x * 1.5); float hh = h(c, 5.0, z);
    float ht = 0.3 + 1.6 * sn(hh + p * (1.0 + floor(h(c, 6.0, z) * 3.0)));
    return ba_in(abs(y), ht) * (1.0 - ss(0.35, 0.42, abs(fr(x * 1.5) - 0.5)));""",
        "Weave" to """
    float xx = x * 2.0 + 2.0 * p;
    return ba_par(xx, y * 2.0) < 0.5 ? 0.1 + 0.5 * ba_tri(y * 2.0) : 0.5 + 0.5 * ba_tri(xx);""",
        "Speed streaks" to """
    float r = floor(y * 4.0); float hh = h(r, 9.0, z); float n = 1.0 + floor(hh * 3.0);
    return pow(fr(x * 0.3 + hh * 7.0 - n * p), 6.0) * lineS(fr(y * 4.0) - 0.5, 0.25, n * p - x * 0.3 - hh * 7.0);""",

        // ---- dots & circles ----
        "Polka dots" to "return dotIn(x + p, y, 0.12 + 0.25 * d);",
        "Offset dots" to "return dotIn(x + 0.5 * mod(floor(y), 2.0) + p, y, 0.1 + 0.25 * d);",
        "Halftone fade" to "return dotIn(x * 2.0, y * 2.0, 0.05 + 0.5 * sn(x * 0.12 + y * 0.05 + p));",
        "Bubbles" to """
    float ix = floor(x); float iy0 = floor(y); float v = 0.0;
    for (int j = 0; j <= 1; j++) {
        float iy = iy0 + float(j);
        float hh = h(ix, iy, z); float q = fr(p + hh);
        float r = (0.1 + 0.2 * h(ix, iy, z + 3.0)) * sin(q * 3.1416);
        float bx = ix + 0.5 + 0.15 * sin(T * (2.0 * p + hh)); float by = iy + 1.0 - 1.6 * q;
        float dd = dotAt(x - bx, y - by, r);
        v = max(v, exp(-abs(dd - r) * 30.0) + 0.6 * exp(-len(x - bx + r * 0.4, y - by + r * 0.4) * 25.0));
    }
    return v;""",
        "Ring dots" to "return ba_ln(abs(dotD(x + p, y, 0.28) - 0.28), 0.03 + 0.06 * d);",
        "Pulse dots" to "return dotIn(x, y, 0.06 + 0.34 * sn(p + cellH(x, y, z)));",
        "Confetti dots" to """
    float xx = x * 1.5; float yy = y * 1.5; float hh = cellH(xx, yy, z);
    return dotIn(xx, yy, 0.15 + 0.2 * hh) * (0.2 + 0.75 * fr(hh + p));""",
        "Concentric rings" to "return band(len(x, y) * 1.2 - p, ang(x, y) * 8.0);",
        "Target" to "return fr(len(x, y) * 0.6 - p);",
        "Ripples" to """
    float r = len(x, y);
    return 0.55 + (sn(r * 1.5 - p * 2.0) - 0.5) * exp(-r * 0.25);""",
        "Interference" to "return (sn(len(x - 1.2, y) * 1.5 - p) + sn(len(x + 1.2, y) * 1.5 - p)) * 0.5;",
        "Moiré rings" to """
    float o = 0.8 * sin(T * p);
    return (sn(len(x - o, y) * 2.5) + sn(len(x + o, y) * 2.5)) * 0.5;""",
        "Glow grid dots" to "return exp(-dotD(x, y, 0.2) * (12.0 - 8.0 * d)) * (0.55 + 0.45 * sn(p + cellH(x, y, z)));",
        "Scallops" to """
    float yy = y * 1.4 + 2.0 * p; float row = floor(yy);
    float xx = x + 0.5 * mod(row, 2.0);
    return fr(len(xx - floor(xx) - 0.5, yy - row) * 1.6);""",
        "Spheres" to """
    float k = cl(1.0 - dotD(x + p, y, 0.2) * 2.4);
    if (k <= 0.0) return 0.0;
    return sqrt(k) * (0.6 + 0.4 * cl(1.0 - len(fr(x + p) - 0.38, fr(y) - 0.38) * 3.0));""",
        "Snowfall" to """
    float v = 0.0;
    for (int l = 0; l <= 1; l++) {
        float fl = float(l);
        float sc = 1.5 + fl; float xx = x * sc; float yy = y * sc;
        float ix = floor(xx); float iy0 = floor(yy);
        for (int j = -1; j <= 0; j++) {
            float iy = iy0 + float(j);
            float hh = h(ix, iy, z + fl); float q = fr(p * (1.0 + fl) + hh);
            float fx = ix + 0.2 + 0.6 * h(ix, iy, z + 13.0 + fl) + 0.1 * sin(T * (p + hh));
            float fy = iy + 0.5 + 1.2 * q;
            v = max(v, exp(-dotAt(xx - fx, yy - fy, 0.12) * (18.0 + 10.0 * fl)) * sin(q * 3.1416));
        }
    }
    return v;""",
        "Spotlights" to """
    float v = 0.0;
    for (int i = 0; i <= 2; i++) {
        float fi = float(i);
        float a = T * (p + fi / 3.0);
        float dd = len(x - 1.4 * cos(a + fi), y - sin(2.0 * a + fi));
        v += exp(-dd * dd * (0.8 + d));
    }
    return v;""",
        "Lava lamp" to "return ba_blobs(x, y, p, 5.0, 0.15 + 0.15 * d) * 0.5;",
        "Dotted circles" to """
    float rr = len(x, y) * 1.3; float ring = floor(rr);
    float n = max(1.0, floor(T * (ring + 0.5) + 0.5));
    float dir = mod(ring, 2.0) < 0.5 ? 1.0 : -1.0;
    float dd = dotAt(fr(rr) - 0.5, (fr(ba_ang(x, y) * n + p * dir) - 0.5) * T * (ring + 0.5) / n, 0.18 + 0.15 * d);
    return ba_in(dd, 0.18 + 0.15 * d);""",
        "Bokeh" to """
    float v = 0.0;
    for (int l = 0; l <= 1; l++) {
        float fl = float(l);
        float sc = 0.7 + 0.6 * fl; float xx = x * sc; float yy = y * sc;
        float ix = floor(xx); float iy = floor(yy);
        float hh = h(ix, iy, z + 5.0 + fl);
        float r = 0.12 + 0.2 * h(ix, iy, z + fl);
        float dd = dotAt(fr(xx) - 0.5 - 0.12 * sin(T * (p + hh)), fr(yy) - 0.5 - 0.12 * cos(T * (p + hh)), r);
        v = max(v, ss(r, r - 0.04, dd) * (0.3 + 0.7 * sn(p + hh)));
    }
    return v;""",

        // ---- grids & tiles ----
        "Checkerboard" to "return chkr(x + p, y + p);",
        "Soft checker" to "return 0.5 + 0.5 * sin(T * (x * 0.5 + p)) * sin(T * y * 0.5);",
        "Grid lines" to "return max(lineC(x + p, 0.02 + 0.06 * d, y), lineC(y, 0.02 + 0.06 * d, x + p));",
        "Blueprint" to "return max(0.5 * max(lineC(x * 4.0 + 4.0 * p, 0.04, y * 4.0), lineC(y * 4.0, 0.04, x * 4.0 + 4.0 * p)), max(lineC(x + p, 0.02, y), lineC(y, 0.02, x + p)));",
        "Tiles" to """
    float inT = ba_in(boxM(fr(x) - 0.5, fr(y) - 0.5, 0.44 - 0.12 * d), 0.44 - 0.12 * d);
    return inT * (fr(cellH(x, y, z) + p) > 0.5 ? 0.5 : 1.0);""",
        "Bricks" to """
    float yy = y * 2.0;
    float xx = x + 0.5 * mod(floor(yy), 2.0) + p;
    return 1.0 - ba_ln(min(ba_di(xx), ba_di(yy) * 0.5), 0.02 + 0.04 * d);""",
        "Hexagons" to "float r = 0.4 - 0.15 * d; return ba_in(ba_hexR(x + p, y, r, r), r);",
        "Honeycomb glow" to "return exp(-abs(0.5 - ba_hexM(x + p, y)) * (16.0 - 10.0 * d));",
        "Hex mosaic" to "return fr(ba_hexId(x, y, z) + p) * ba_in(ba_hexM(x, y), 0.46);",
        "Triangles" to """
    float u = x - y * 0.57735; float w = y * 1.1547;
    float up = fr(u) + fr(w) > 1.0 ? 1.0 : 0.0;
    return fr(h(floor(u) * 2.0 + up, floor(w), z) + p);""",
        "Diamonds" to "return ba_in(diaM(fr(x + p) - 0.5, fr(y) - 0.5, 0.3 + 0.15 * d), 0.3 + 0.15 * d);",
        "Harlequin" to """
    float u = (x + y) * 0.7071 + 2.0 * p; float w = (x - y) * 0.7071;
    float k = max(lineC(u, 0.025, w), lineC(w, 0.025, u));
    return chkd(u, w) * (1.0 - k) + 0.5 * k;""",
        "Basketweave" to """
    float xx = x + 4.0 * p;
    return ba_par(xx * 0.5, y * 0.5) > 0.5 ? sn(xx * 3.0) : sn(y * 3.0);""",
        "Pixel noise" to "return fr(cellH(x * 3.0, y * 3.0, z) + p);",
        "Quilt" to """
    float flip = fr(cellH(x, y, z) + p) > 0.5 ? 1.0 : 0.0;
    float above = fr(x) > fr(y) ? 1.0 : 0.0;
    return max(abs(above - flip), 0.5 * ba_ln(min(ba_di(x), ba_di(y)), 0.02));""",
        "Truchet arcs" to """
    float fx = fr(x); float fy = fr(y);
    if (fr(cellH(x, y, z) + p) > 0.5) fx = 1.0 - fx;
    return max(lineS(len(fx, fy) - 0.5, 0.04 + 0.08 * d, ang(fx, fy) * 4.0), lineS(len(1.0 - fx, 1.0 - fy) - 0.5, 0.04 + 0.08 * d, ang(1.0 - fx, 1.0 - fy) * 4.0));""",
        "Truchet maze" to """
    float xx = x * 1.5; float yy = y * 1.5;
    float fx = fr(xx); float fy = fr(yy);
    float dd = fr(cellH(xx, yy, z) + p) > 0.5 ? fx - fy : fx + fy - 1.0;
    return lineS(dd * 0.7071, 0.04 + 0.08 * d, fx);""",
        "Circuit board" to """
    float xx = x * 1.5; float yy = y * 1.5;
    float fx = fr(xx); float fy = fr(yy); float hh = cellH(xx, yy, z);
    float dd = hh > 0.5 ? fx - fy : fx + fy - 1.0;
    float tr = lineS(dd * 0.7071, 0.04, fx);
    float pad = hh > 0.75 ? ba_in(dotAt(fx - 0.5, fy - 0.5, 0.12), 0.12) : 0.0;
    return max(tr * (0.5 + 0.5 * ss(0.85, 0.95, sn(hh - p))), pad);""",
        "Mosaic" to """
    float3 o = ba_vor(x, y, p, z, 0.1);
    return o.y < 0.06 ? 0.0 : 0.15 + 0.8 * o.z;""",
        "Waffle" to "return max(ba_tri(x * 1.5 + p), ba_tri(y * 1.5));",

        // ---- rays & spirals ----
        "Sunburst" to "return sn(ba_ang(x, y) * (6.0 + floor(d * 20.0)) + p);",
        "Soft rays" to "return sn(ba_ang(x, y) * (6.0 + floor(d * 16.0)) + p) * cl(1.2 - len(x, y) * 0.25);",
        "Spiral" to "return sn(ba_ang(x, y) * (2.0 + floor(d * 6.0)) + len(x, y) * 0.6 - p);",
        "Hypno spiral" to "return sn(ba_ang(x, y) + len(x, y) * 1.2 - 2.0 * p);",
        "Spiral arms" to """
    float r = len(x, y);
    return sn(ba_ang(x, y) * 2.0 + log(r + 0.1) * 1.2 - p) * exp(-r * 0.45) * 1.2 + exp(-r * 2.5);""",
        "Vortex" to "return sn(ba_ang(x, y) * 6.0 + 2.5 / (len(x, y) + 0.4) + p);",
        "Checker tunnel" to "return chkr(2.0 / (len(x, y) + 0.05) + 2.0 * p, ba_ang(x, y) * 16.0);",
        "Warp tunnel" to """
    float r = len(x, y) + 0.02;
    float hh = h(floor(ba_ang(x, y) * 64.0), 1.0, z);
    return pow(fr(1.5 / r + hh * 5.0 - p * (1.0 + floor(hh * 2.0))), 8.0) * cl(r);""",
        "Wobbly rays" to "return sn(ba_ang(x, y) * 12.0 + 0.25 * sin(T * (len(x, y) * 0.5 - p)));",
        "Pinwheel" to "return fr(ba_ang(x, y) * (3.0 + floor(d * 6.0)) + len(x, y) * 0.25 + p);",
        "Color fan" to "return fr(ba_ang(x, y) * (2.0 + floor(d * 6.0)) + p);",
        "Kaleido flower" to """
    float aa = abs(fr(ba_ang(x, y) * (6.0 + floor(d * 6.0))) - 0.5);
    return sn(len(x, y) * 0.9 + aa * 1.5 - p);""",
        "Rose curve" to """
    float rc = 2.2 * abs(cos((2.0 + floor(d * 5.0)) * ba_at(y, x) + T * p));
    return exp(-abs(len(x, y) - rc) * 5.0);""",
        "Op-art rings" to "return sn(len(x, y) * 1.5 + 0.3 * sin(T * (ba_ang(x, y) * 6.0 + p)));",
        "Radar" to "return max(pow(fr(ba_ang(x, y) - p), 10.0), 0.45 * lineC(len(x, y) * 1.2, 0.02, ang(x, y) * 8.0));",
        "Clock face" to """
    float r = len(x, y);
    float spoke = ba_ln(abs(fr(ba_ang(x, y) * 12.0) - 0.5) * r * 0.5236, 0.03) * (r > 0.6 ? 1.0 : 0.0);
    return max(spoke, lineC(r * 0.8 + p, 0.02, ang(x, y) * 12.0));""",
        "Sunbeams" to """
    float yy = y + 3.0; float a = ba_ang(x, yy);
    return sn(a * 40.0 + p + 0.3 * sin(T * (a * 7.0 - p))) * cl(1.3 - len(x, yy) * 0.2);""",
        "Spiral stripes" to "return fr(ba_ang(x, y) * 3.0 + len(x, y) * 0.4 - p);",
        "Twirl checker" to """
    float q = len(x, y) * (0.2 + 0.5 * d) + T * p;
    float c = cos(q); float sq = sin(q);
    return chkr(x * c - y * sq, x * sq + y * c);""",
        "Ripple rays" to "return (sn(ba_ang(x, y) * 10.0 + p) + sn(len(x, y) - p)) * 0.5;",

        // ---- waves & flow ----
        "Ocean waves" to "return fr(y * 0.5 + 0.25 * sin(T * (x * 0.35 + p)) + 0.1 * sin(T * (x * 0.9 - 2.0 * p)));",
        "Sine lines" to "return lineC(y * 0.8 + (0.2 + 0.4 * d) * sin(T * (x * 0.35 + p)), 0.03 + 0.04 * d, x);",
        "Liquid" to """
    float q = flow(x * 0.4, y * 0.4, p, 1.0, 0.5, z, 3);
    return flow(x * 0.4 + q * (1.0 + 2.0 * d), y * 0.4 + q, p, -0.5, 1.0, z + 5.0, 3);""",
        "Silk" to "return sn(x * 0.4 + 0.6 * sin(T * (y * 0.25 + p)) + 0.3 * sin(T * (x * 0.2 - p)));",
        "Aurora curtains" to """
    float band = cl(1.0 - abs(y + 0.6 * sin(T * (x * 0.12 + p))) * 0.55);
    return band * (0.4 + 0.6 * sn(x * 0.8 + 2.0 * flow(x * 0.3, 0.0, p, 1.0, 0.0, z, 3)));""",
        "Plasma" to """
    return 0.5 + (sin(x * 1.3 + T * p) + sin(y * 1.7 - T * p) + sin((x + y) * 0.9 + T * p) + sin(len(x, y) * 1.5 - T * p)) * 0.125;""",
        "Lava flow" to "return ba_con(flow(x * 0.5, y * 0.5, p, 0.0, -1.0, z, 4), 1.8);",
        "Marble" to "return sn(x * 0.3 + flow(x * 0.5, y * 0.5, p, 0.5, 0.5, z, 5) * (1.5 + 2.0 * d));",
        "Wavy checker" to "return chkr(x + 0.3 * sin(T * (y * 0.5 + p)), y + 0.3 * sin(T * (x * 0.5 + p)));",
        "Caustics" to "return exp(-ba_vor(x, y, p, z, 0.3).y * (10.0 - 5.0 * d));",
        "Flow lines" to "return ba_ln(ba_di(flow(x * 0.4, y * 0.4, p, 1.0, 0.0, z, 3) * 8.0), 0.06);",
        "Topography" to "return fr(flow(x * 0.3, y * 0.3, p, 0.5, 0.0, z, 4) * 5.0);",
        "Heat waves" to "return sn(y * 0.5 + 0.25 * sin(T * (x * 0.6 + p)) + 0.12 * sin(T * (x * 1.7 - 2.0 * p)));",
        "Dunes" to "return sn(y * 0.7 + 0.5 * sin(T * x * 0.2) + 0.15 * fbm(x * 0.5, y * 0.5, z, 3) + p);",
        "Ribbons" to "return fr(y * 0.25 + 0.4 * sin(T * (x * 0.25 + p)));",
        "Smoke" to """
    float v = flow(x * 0.5, y * 0.5, p, 0.3, 1.5, z, 5);
    return v * v * 1.4;""",
        "Crossing waves" to """
    float s1 = 0.3 * sin(T * (x * 0.3 + p));
    return max(lineC(y * 0.7 + s1, 0.03, x), lineC(y * 0.7 - s1, 0.03, x));""",
        "Jelly" to "return sn(len(x, y) * 0.8 + flow(x * 0.5, y * 0.5, p, 0.5, 0.5, z, 3) * 1.5 - p);",
        "Tide" to "return fr(y * 0.4 + 0.2 * sin(T * (x * 0.3 + p)) + 0.5 * sn(p));",
        "Wind" to "return pow(ba_tri(y * 2.0 + flow(x * 0.2, y * 0.4, p, 2.0, 0.0, z, 3) * 3.0), 8.0);",

        // ---- clouds & noise ----
        "Clouds" to "return ba_con(flow(x * 0.4, y * 0.4, p, 1.0, 0.0, z, 5), 1.6);",
        "Puffy clouds" to "return ba_con(flow(x * 0.35, y * 0.35, p, 1.0, 0.0, z, 5), 1.6) + (d - 0.5) * 0.4;",
        "Fog" to "return flow(x * 0.25, y * 0.25, p, 0.5, 0.1, z, 3);",
        "TV static" to "return h(floor(x * 12.0), floor(y * 12.0), z + floor(fr(p) * 15.0));",
        "Camouflage" to "return ba_con(flow(x * 0.4, y * 0.4, p, 0.3, 0.3, z, 3), 2.2);",
        "Watercolor" to """
    float v = flow(x * 0.3, y * 0.3, p, 0.4, 0.2, z, 4);
    return ba_con(v + 0.25 * (1.0 - abs(fr(v * 4.0) - 0.5) * 2.0) - 0.1, 1.4);""",
        "Paper grain" to "return 0.5 + (fbm(x * 6.0, y * 6.0, z, 3) - 0.5) * 0.8 + 0.1 * (sn(p) - 0.5);",
        "Grunge" to "return ba_con(flow(x, y, p, 0.2, 0.0, z, 5) * 0.7 + 0.3 * fbm(x * 8.0, y * 8.0, z + 3.0, 2), 2.0);",
        "Starry noise" to """
    float hh = cellH(x * 6.0, y * 6.0, z);
    float st = hh > 0.95 ? exp(-dotD(x * 6.0, y * 6.0) * 10.0) * sn(hh * 37.0 + p) : 0.0;
    return max(st, 0.6 * ba_con(flow(x * 0.3, y * 0.3, p, 0.3, 0.0, z, 3), 1.5));""",
        "Nebula" to """
    float a = flow(x * 0.3, y * 0.3, p, 0.4, 0.2, z, 5);
    return a * a * 1.6 * (0.6 + 0.6 * fbm(x * 0.8, y * 0.8, z + 9.0, 3));""",
        "Electric" to "return pow(max(1.0 - abs(flow(x * 0.5, y * 0.5, p, 1.5, 0.5, z, 4) * 2.0 - 1.0), 0.0), 6.0 + floor(d * 10.0));",
        "Wood grain" to "return sn(x * 0.6 + fbm(x * 0.3, y * 2.0, z, 4) * 3.0 + p);",
        "Stone" to "return ba_vor(x * 0.8, y * 0.8, 0.0, z, 0.3).y * 1.5 + (fbm(x * 3.0, y * 3.0, z, 3) - 0.5) * 0.6;",
        "Sand ripples" to "return sn(y * 2.0 + fbm(x * 0.6, y * 0.6, z, 3) * 2.0 + p) * 0.8 + h(floor(x * 30.0), floor(y * 30.0), z) * 0.2;",
        "Rust" to "return ba_con(fbm(x * 1.2, y * 1.2, z, 6) + 0.15 * (sn(p) - 0.5), 2.5);",
        "Cotton candy" to "return flow(x * 0.3, y * 0.3, p, 0.5, 0.5, z, 3) * 1.5;",
        "Ink blots" to "return ba_con(fbm(x * 0.5, y * 0.5, z, 4), 2.0) + (sn(p) - 0.5) * 0.4 + (d - 0.5) * 0.4;",
        "Dust" to """
    float xx = x * 3.0; float yy = y * 3.0;
    float ph = fr(p + cellH(xx, yy, z + 5.0));
    float mote = cellH(xx, yy, z) > 0.7 ? exp(-dotD(xx + ph, yy, 0.2) * 14.0) * cl(1.4 * abs(cos(ph * T / 2.0))) : 0.0;
    return max(mote, 0.3 * fbm(x * 0.5, y * 0.5, z, 2));""",
        "Frost" to "return pow(max(1.0 - abs(fbm(x * 1.5, y * 1.5, z, 5) * 2.0 - 1.0), 0.0), 3.0) + 0.08 * sn(p);",
        "Glitch blocks" to """
    float row = floor(y * 3.0); float ti = floor(fr(p) * 8.0);
    float xx = x + (h(row, ti, z) - 0.5) * 2.0;
    return h(row, ti, z + 1.0) > 0.6 ? h(floor(xx * 2.0), row, z + ti) : 0.1;""",

        // ---- cells & organic ----
        "Cells" to "return ba_vor(x, y, p, z, 0.3).x * 1.4;",
        "Cell walls" to "return 1.0 - ba_ln(ba_vor(x, y, p, z, 0.3).y, 0.03 + 0.08 * d);",
        "Stained glass" to """
    float3 o = ba_vor(x, y, 0.0, z, 0.3);
    return o.y < 0.07 ? 0.0 : fr(o.z + p);""",
        "Foam" to "return sqrt(cl(ba_vor(x * 1.5, y * 1.5, p, z, 0.3).x * 1.6));",
        "Giraffe" to "return 1.0 - ba_ln(ba_vor(x, y, p, z, 0.05).y, 0.08 + 0.08 * d);",
        "Leopard" to """
    float f = ba_vor(x * 1.2, y * 1.2, p, z, 0.08).x;
    if (f < 0.16) return 0.5;
    return f < 0.3 + 0.1 * fbm(x * 3.0, y * 3.0, z, 2) ? 1.0 : 0.0;""",
        "Cracked earth" to """
    return 1.0 - ba_ln(ba_vor(x + fbm(x * 2.0, y * 2.0, z, 2) * 0.3, y, 0.0, z, 0.3).y, 0.03 + 0.03 * d) + 0.05 * sn(p);""",
        "Reptile" to """
    float3 o = ba_vor(x * 1.5, y * 1.5, 0.0, z, 0.3);
    return o.y < 0.08 ? 0.0 : 0.4 + 0.6 * (1.0 - o.x) * (0.7 + 0.3 * sn(p + o.z));""",
        "Cobblestone" to """
    float e = ba_vor(x, y, 0.0, z, 0.3).y;
    return e < 0.06 + 0.06 * d ? 0.0 : 0.45 + 0.5 * cl(e * 1.5) + 0.04 * sn(p);""",
        "Honey drops" to """
    float k = 1.0 - cl(ba_vor(x, y, p, z, 0.3).x * 1.5);
    return k * k * k;""",
        "Coral" to "return ba_ln(abs(flow(x * 0.6, y * 0.6, p, 0.3, 0.3, z, 4) - 0.5), 0.03 + 0.05 * d);",
        "Brain maze" to "return sn(flow(x * 0.5, y * 0.5, p, 0.3, 0.0, z, 3) * 9.0);",
        "Zebra" to "return sn(x * 0.7 + fbm(x * 0.4, y * 0.4, z, 4) * 3.0 + p);",
        "Tiger" to """
    return sn(y * 0.9 + fbm(x * 0.5, y * 0.5, z, 4) * 2.5 + p) > 0.8 ? 1.0 : 0.2 + 0.3 * fbm(x, y, z + 2.0, 2);""",
        "Moss" to """
    return fbm(x * 3.0, y * 3.0, z, 5) * 0.7 + (1.0 - cl(ba_vor(x * 2.0, y * 2.0, 0.0, z, 0.3).x * 1.5)) * 0.4 + 0.05 * sn(p);""",
        "Lichen" to """
    return ba_con(fbm(x * 1.5, y * 1.5, z, 4) + (0.4 - cl(ba_vor(x * 2.0, y * 2.0, p, z, 0.1).x)) * 0.6, 2.0);""",
        "Veins" to "return pow(max(1.0 - abs(flow(x * 0.8, y * 0.8, p, 0.5, 0.2, z, 4) * 2.0 - 1.0), 0.0), 10.0);",
        "Dragon scales" to """
    float yy = y * 1.6 + 2.0 * p; float row = floor(yy);
    float xx = x * 1.2 + 0.5 * mod(row, 2.0);
    return 1.0 - len(fr(xx) - 0.5, yy - row) * 1.1;""",
        "Pebbles" to """
    float3 o = ba_vor(x * 1.3, y * 1.3, 0.0, z, 0.3);
    return o.y < 0.12 ? 0.0 : 0.4 + 0.55 * cl(1.0 - o.x) + 0.04 * sn(p);""",
        "Mycelium" to "return exp(-ba_vor(x * 1.2, y * 1.2, p, z, 0.15).y * 25.0) * (0.6 + 0.4 * fbm(x * 2.0, y * 2.0, z, 2));",

        // ---- shapes ----
        "Hearts" to "return ba_heartIn(fitX(fr(x + p) - 0.5), fitY(fr(y) - 0.5), 0.5 + 0.3 * d);",
        "Floating hearts" to """
    float xx = x * 0.8; float yy = y * 0.8; float hh = cellH(xx, yy, z); float q = fr(p + hh);
    float sz = (0.25 + 0.15 * h(floor(xx), floor(yy), z + 4.0)) * sin(q * 3.1416);
    if (sz < 0.02) return 0.0;
    return ba_heartIn(fitX(fr(xx) - 0.5 + 0.1 * sin(T * (2.0 * p + hh))), fitY(fr(yy) - 0.5 - 0.25 + 0.5 * q), sz);""",
        "Stars" to "return ba_starIn(fitX(fr(x + p) - 0.5), fitY(fr(y) - 0.5), 5.0, 0.45, 0.3 + 0.15 * d);",
        "Twinkling stars" to "return ba_starIn(fitX(fr(x) - 0.5), fitY(fr(y) - 0.5), 4.0, 0.25, 0.1 + 0.3 * sn(p + cellH(x, y, z)));",
        "Spinning stars" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float q = T * p * (ba_par(x, y) > 0.5 ? 1.0 : -1.0);
    return ba_starIn(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 5.0, 0.45, 0.35);""",
        "Triangles pop" to """
    float hh = cellH(x, y, z); float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float q = T * (p + hh) / 3.0;
    return ba_polyIn(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 3.0, 0.12 + 0.12 * sn(p + hh));""",
        "Hex outlines" to """
    float lx = fitX(fr(x + p) - 0.5); float ly = fitY(fr(y) - 0.5);
    float a = ba_at(ly, lx); float seg = T / 6.0;
    return ba_ln(abs(shp(lx, ly, 0.28, 0.3, len(lx, ly) * cos(floor(0.5 + a / seg) * seg - a)) - 0.3), 0.02 + 0.04 * d);""",
        "Plus signs" to """
    float ux = fitX(fr(x + p) - 0.5); float uy = fitY(fr(y) - 0.5); float lx = abs(ux); float ly = abs(uy);
    return ba_in(shp(ux, uy, 0.2 + 0.12 * d, 0.0, max(min(lx, ly) - (0.06 + 0.06 * d), max(lx, ly) - 0.3)), 0.0);""",
        "Crosses" to """
    float u = fitX(fr(x + p) - 0.5); float v = fitY(fr(y) - 0.5);
    float a = abs(u + v) * 0.7071; float b = abs(u - v) * 0.7071;
    return ba_in(shp(u, v, 0.2 + 0.12 * d, 0.0, max(min(a, b) - (0.04 + 0.05 * d), max(abs(u), abs(v)) - 0.28)), 0.0);""",
        "Diamond sparkle" to "return exp(-max(diaM(fr(x) - 0.5, fr(y) - 0.5, 0.15), 0.0) * 8.0) * (0.4 + 0.6 * sn(p + cellH(x, y, z)));",
        "Moons" to """
    float lx = fitX(fr(x + p) - 0.5); float ly = fitY(fr(y) - 0.5); float r = 0.22 + 0.1 * d;
    return min(ba_in(shp(lx, ly, r, r, len(lx, ly)), r), 1.0 - bare() * ba_in(len(lx - r * 0.5, ly - r * 0.25), r * 0.85));""",
        "Flowers" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5); float r = len(lx, ly);
    float a = ba_at(ly, lx) + T * (p + cellH(x, y, z)) / 5.0;
    if (r < 0.08 * bare()) return 1.0;
    return ba_in(shp(lx, ly, 0.3, 0.2 + 0.15 * abs(cos(2.5 * a)), r), 0.2 + 0.15 * abs(cos(2.5 * a))) * 0.5;""",
        "Smileys" to """
    float lx = fitX(fr(x + p) - 0.5); float ly = fitY(fr(y) - 0.5);
    float face = ba_in(shp(lx, ly, 0.32, 0.32, len(lx, ly)), 0.32);
    float eye = max(ba_in(len(lx - 0.11, ly + 0.08), 0.045), ba_in(len(lx + 0.11, ly + 0.08), 0.045));
    float mouth = ly > 0.02 ? ba_ln(abs(len(lx, ly + 0.02) - 0.17), 0.022) : 0.0;
    return max(face * 0.5, max(eye, mouth) * face);""",
        "Spinning squares" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float q = T * p / 4.0 * (ba_par(x, y) > 0.5 ? 1.0 : -1.0);
    return ba_in(shp(lx * cos(q) - ly * sin(q), lx * sin(q) + ly * cos(q), 0.2 + 0.12 * d, 0.18 + 0.12 * d, max(abs(lx * cos(q) - ly * sin(q)), abs(lx * sin(q) + ly * cos(q)))), 0.18 + 0.12 * d);""",
        "Rings" to "return ba_ln(abs(dotD(x, y, 0.1 + 0.25 * sn(p + cellH(x, y, z))) - (0.1 + 0.25 * sn(p + cellH(x, y, z)))), 0.03);",
        "Clovers" to "return ba_in(shp(fitX(fr(x + p) - 0.5), fitY(fr(y) - 0.5), 0.2 + 0.08 * d, 0.11 + 0.05 * d, len(abs(fitX(fr(x + p) - 0.5)) - 0.1, abs(fitY(fr(y) - 0.5)) - 0.1)), 0.11 + 0.05 * d);",
        "Arrows" to """
    float lx = fitX(fr(x * 1.2 + p) - 0.5); float ly = fitY(fr(y * 1.2) - 0.5);
    return bare() * ba_ln(abs(lx + abs(ly) * 0.9), 0.06 + 0.04 * d) * (abs(ly) < 0.3 ? 1.0 : 0.0) + (1.0 - bare()) * ba_in(shp(lx, ly, 0.2 + 0.12 * d, 0.0, 0.0), 0.0);""",
        "Raindrops" to """
    float yy = y - 2.0 * p;
    float lx = fitX(fr(x + 0.5 * mod(floor(yy), 2.0)) - 0.5); float ly = fitY(fr(yy) - 0.5);
    return ba_in(shp(lx, ly, 0.2 + 0.06 * d, 0.13 + 0.05 * d, ly >= 0.0 ? len(lx, ly) : abs(lx) - ly * 0.4), 0.13 + 0.05 * d);""",
        "Sparkles" to """
    float hh = cellH(x, y, z);
    float lx = abs(fr(x) - 0.5 + (hh - 0.5) * 0.3); float ly = abs(fr(y) - 0.5);
    return (exp(-len(lx, ly) * 10.0) + exp(-lx * 40.0 - ly * 6.0) + exp(-ly * 40.0 - lx * 6.0)) * sn(p * 2.0 + hh);""",
        "Mixed shapes" to """
    float hh = cellH(x, y, z);
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float k = floor(hh * 4.0); float m = 0.0;
    if (k < 0.5) m = ba_in(shp(lx, ly, 0.25, 0.25, len(lx, ly)), 0.25);
    else if (k < 1.5) m = ba_in(shp(lx, ly, 0.2, 0.2, max(abs(lx), abs(ly))), 0.2);
    else if (k < 2.5) m = ba_starIn(lx, ly, 5.0, 0.45, 0.3);
    else m = ba_heartIn(lx, ly, 0.55);
    return m * (0.2 + 0.75 * fr(hh * 7.0 + p));""",

        // ---- retro & pop ----
        "Synth sun" to """
    float sun = ba_in(len(x, y + 0.3), 1.6);
    float cut = y > 0.0 ? ss(y * 0.25, y * 0.25 + 0.05, sn(y * 2.0 - p)) : 1.0;
    return sun * cut * (0.4 + 0.6 * cl(0.5 - y * 0.3));""",
        "Retro grid" to """
    if (y <= 0.05) return 0.6 * exp(y * 1.5);
    float zz = 1.5 / y; float w = 0.03 + 0.01 * zz;
    return max(max(lineC(x * zz * 0.5, w, zz * 0.5 + p), lineC(zz * 0.5 + p, w, x * zz * 0.5)) * cl(y), 0.6 * exp(-y * 3.0));""",
        "Comic burst" to """
    float ray = ss(0.45, 0.55, sn(ba_ang(x, y) * 14.0 + p));
    float dots = dotIn(x * 3.0, y * 3.0, 0.12 + 0.25 * cl(1.0 - len(x, y) * 0.3));
    return max(ray * 0.5, dots * 0.9 * (1.0 - ray));""",
        "Pop art dots" to "return dotIn(x * 2.0 + 2.0 * p, y * 2.0, 0.08 + 0.35 * cl(1.0 - len(x, y) * 0.3));",
        "Vaporwave" to """
    if (y < 0.0) return 0.6 + y * 0.2;
    float zz = 1.2 / (y + 0.05);
    return 0.3 + 0.7 * max(lineC(x * zz * 0.4, 0.05, zz * 0.4 + p), lineC(zz * 0.4 + p, 0.05, x * zz * 0.4));""",
        "Memphis squiggles" to """
    float xx = x * 1.2; float yy = y * 1.2; float hh = cellH(xx, yy, z);
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5; float q = hh * T;
    float u = lx * cos(q) - ly * sin(q); float v = lx * sin(q) + ly * cos(q);
    return ba_ln(abs(v - 0.08 * sin(u * 25.0 + T * p)), 0.035) * (abs(u) < 0.3 ? 1.0 : 0.0) * (0.3 + 0.6 * fr(hh * 5.0));""",
        "80s zigzag" to "return fr(y * 0.5 + ba_tri(x * 0.8 + p) * 0.5);",
        "Op-art bulge" to """
    float k = 1.0 / (1.0 + (x * x + y * y) * (0.08 + 0.2 * d * sn(p)));
    return ba_par(x * k * 2.0, y * k * 2.0);""",
        "Disco" to """
    float xx = x * 2.0;
    return exp(-dotD(xx, y * 2.0, 0.2) * 10.0) * sn(p * 2.0 + cellH(xx, y * 2.0, z));""",
        "Groovy" to "return fr(len(x, y) * 0.5 + 0.25 * sin(T * (ba_ang(x, y) * 5.0 + p)));",
        "Tie-dye" to "return fr(ba_ang(x, y) * 2.0 + len(x, y) * 0.35 + 0.3 * fbm(x * 0.8, y * 0.8, z, 3) - p);",
        "8-bit sky" to """
    float px = floor(x * 4.0) / 4.0; float py = floor(y * 4.0) / 4.0;
    return cl(0.3 - py * 0.08) + (flow(px * 0.4, py * 0.8, p, 1.0, 0.0, z, 3) > 0.62 ? 1.0 : 0.0);""",
        "Arcade stars" to """
    float ix = floor(x * 6.0); float iy = floor(y * 6.0);
    if (h(ix, iy, z) > 0.93) return fr(h(ix, iy, z + 1.0) + p) > 0.3 ? 1.0 : 0.5;
    return 0.0;""",
        "Retro lava" to "return ba_blobs(x, y, p, 6.0, 0.2) * 0.25;",
        "Sunset stripes" to "return fr(y * 0.25 + 0.5 + 0.05 * sin(T * (x * 0.2 + p)));",
        "Pop rays" to "return mod(floor(ba_ang(x, y) * 12.0 + 3.0 * p), 3.0) / 3.0 + 0.1667;",
        "Color bars" to "return floor(fr(x * 0.3 + p) * 6.0) / 6.0;",
        "Comic star" to "return ba_starIn(fitX(x * 0.25), fitY(y * 0.25), 12.0 + floor(d * 8.0), 0.6 + 0.1 * sin(T * p), 0.6);",
        "Neon sweep" to "return max(exp(-ba_di(y * 0.5 - p) * 20.0), 0.25 * exp(-abs(fr(y * 2.0) - 0.5) * 30.0));",
        "Kaleidoscope" to """
    float n = 6.0 + 2.0 * floor(d * 3.0);
    float fa = abs(fr(ba_ang(x, y) * n) - 0.5) * T / n;
    float r = len(x, y); float u = r * cos(fa); float v = r * sin(fa);
    return fr(0.5 + 0.25 * (sin(u * 2.0 + T * p) + sin(v * 3.0 - T * p)));""",

        // ---- space & light (Starfield, Milky way, Moonlight: in GpuBgStyles) ----
        "Warp speed" to """
    float r = len(x, y) + 0.01; float a = ba_ang(x, y);
    float hh = h(floor(a * 90.0), 1.0, z);
    float q = fr(log(r) * 0.8 + hh * 3.0 - p * (1.0 + floor(hh * 2.0)));
    return pow(q, 12.0) * lineS(fr(a * 90.0) - 0.5, 0.25, -q) * cl(r * 0.6);""",
        "Nebula clouds" to """
    float a = flow(x * 0.35, y * 0.35, p, 0.3, 0.1, z, 5);
    return a * a * 1.8;""",
        "Planet rings" to """
    float ry = len(x, y * 3.2);
    float ring = ba_ln(abs(ry - 2.1), 0.25) * (0.6 + 0.4 * sn(ry * 4.0 - p));
    if (ba_in(len(x, y), 1.1) > 0.5) {
        if (y > 0.0 && ring > 0.5) return 1.0;
        return 0.4 + 0.2 * cl(1.0 - len(x + 0.4, y + 0.4) * 0.6);
    }
    return ring;""",
        "Light beams" to """
    float v = 0.0;
    for (int i = 0; i <= 2; i++) {
        float th = T * p / 2.0 + float(i) * T / 6.0;
        v += exp(-abs(x * sin(th) - y * cos(th)) * (3.0 - 2.0 * d)) * 0.5;
    }
    return v;""",
        "Glow orbs" to """
    float v = 0.0;
    for (int i = 0; i <= 5; i++) {
        float fi = float(i);
        float hh = h(fi, 2.0, z);
        float bx = 2.2 * sin(T * (p + hh) + fi); float by = 1.6 * cos(T * (2.0 * p + hh * 2.0) + fi * 2.0);
        v += exp(-dotAt(x - bx, y - by, 0.5) * (2.5 - d)) * 0.5;
    }
    return v;""",
        "Lens flare" to """
    float lx = 1.5 * cos(T * p); float ly = -1.0 + 0.4 * sin(T * p);
    float v = exp(-len(x - lx, y - ly) * 2.0);
    for (int i = 1; i <= 4; i++) {
        float fi = float(i);
        float k = 1.0 - fi * 0.45;
        v += 0.35 * ba_in(len(x - lx * k, y - ly * k), 0.15 + 0.1 * fi) * (1.0 - 0.15 * fi);
    }
    return v;""",
        "Polar glow" to """
    float yy = y + 1.2;
    float band = exp(-abs(yy + 0.5 * sin(T * (x * 0.15 + p)) + (flow(x * 0.3, 0.5, p, 1.0, 0.0, z, 3) - 0.5) * 2.0) * 1.2);
    return band * (0.6 + 0.4 * sn(x * 1.2 + p));""",
        "Sparkle field" to """
    float xx = x * 2.0; float yy = y * 2.0; float hh = cellH(xx, yy, z);
    if (hh < 0.6) return 0.15 * fbm(x, y, z, 2);
    float lx = abs(fr(xx) - 0.3 - 0.4 * h(floor(xx), floor(yy), z + 5.0)); float ly = abs(fr(yy) - 0.5);
    float s3 = sn(p + hh * 5.0);
    return (exp(-lx * 40.0 - ly * 5.0) + exp(-ly * 40.0 - lx * 5.0)) * s3 * s3 * s3;""",
        "God rays" to """
    float xx = x + 2.5; float yy = y + 2.5; float a = ba_ang(xx, yy);
    return sn(a * 30.0 + 0.4 * sin(T * (a * 5.0 + p))) * 0.6 + 0.4 - len(xx, yy) * 0.08;""",
        "Neon grid" to "return exp(-min(ba_di(x), ba_di(y)) * (18.0 - 10.0 * d)) * (0.6 + 0.4 * sn(p + (floor(x) + floor(y)) * 0.13));",
        "Hyperspace" to """
    float r = len(x, y) + 0.05;
    return max(lineC(1.5 / r + 2.0 * p, 0.06, ang(x, y) * 16.0) * cl(r), lineS(fr(ba_ang(x, y) * 16.0) - 0.5, 0.04, 1.5 / r + 2.0 * p) * cl(r * 0.8));""",
        "Black hole" to """
    float r = len(x, y);
    if (r < 0.7) return 0.0;
    return sn(ba_ang(x, y) * 3.0 + 2.0 / r - p) * exp(-(r - 0.7) * 0.7) * 1.3;""",
        "Comet shower" to """
    float u = (x + y) * 0.7071; float w = (x - y) * 0.7071;
    float hh = h(floor(w * 2.0), 7.0, z);
    float q = fr(u * 0.25 + hh * 5.0 - p * (1.0 + floor(hh * 2.0)));
    return pow(q, 16.0) * lineS(fr(w * 2.0) - 0.5, 0.08 + 0.3 * pow(q, 8.0), -q);""",
        "Fireflies" to """
    float v = 0.0;
    for (int l = 0; l <= 1; l++) {
        float fl = float(l);
        float xx = x * (1.0 + fl * 0.5); float yy = y * (1.0 + fl * 0.5); float hh = cellH(xx, yy, z + fl);
        float ox = 0.5 + 0.3 * sin(T * (p + hh)); float oy = 0.5 + 0.3 * cos(T * (p + hh * 2.0));
        v = max(v, exp(-dotAt(fr(xx) - ox, fr(yy) - oy, 0.12) * 14.0) * sn(p * 2.0 + hh * 4.0));
    }
    return v;""",
        "Constellations" to """
    float ix = floor(x); float iy = floor(y); float v = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float ci = ix + float(i); float cj = iy + float(j);
            float ax = ci + 0.2 + 0.6 * h(ci, cj, z); float ay = cj + 0.2 + 0.6 * h(ci, cj, z + 1.0);
            v = max(v, exp(-dotAt(x - ax, y - ay, 0.1) * 18.0) * (0.6 + 0.4 * sn(p + h(ci, cj, z + 2.0))));
            if (h(ci, cj, z + 3.0) > 0.5) {
                float bx = ci + 1.2 + 0.6 * h(ci + 1.0, cj, z); float by = cj + 0.2 + 0.6 * h(ci + 1.0, cj, z + 1.0);
                v = max(v, 0.45 * ba_ln(ba_segD(x, y, ax, ay, bx, by), 0.012));
            }
        }
    }
    return v;""",
        "Prism light" to "return fr((x - y) * 0.15 + p + 0.05 * sin(T * (x * 0.3 + p)));",
        "Sunrise" to """
    float r = len(x, y - 3.0);
    return 1.1 - r * 0.22 + 0.05 * sn(r * 0.8 - p);""",
    )
}
