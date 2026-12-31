package com.subspace.stickerlab.anim

/** Background styles as shader fields for [GpuBgStyles] (see there for what a body is). */
object GpuBgMore {
    /** AGSL helpers these bodies use besides [GpuBgStyles]' LIB (names start with a prefix of this file). */
    const val EXTRA = """
const float mo_PI = 3.1415927;
float mo_tri(float v) { return abs(fr(v) * 2.0 - 1.0); }
float mo_di(float v) { return 0.5 - abs(fr(v) - 0.5); }
float mo_ang(float x, float y) { return atan(y, x) / T + 0.5; }
float mo_in(float dist, float r) { return cl(0.5 + (r - dist) * 6.0); }
float mo_line(float dist, float w) { return cl(0.5 + (w - dist) * 12.0); }
float mo_con(float v, float k) { return cl((v - 0.5) * k + 0.5); }
float mo_par(float x, float y) { float s = floor(x) + floor(y); return s - 2.0 * floor(s * 0.5); }
float mo_chk(float x, float y) { return cl(0.5 + 5.0 * sin(mo_PI * x) * sin(mo_PI * y)); }
float mo_rx(float x, float y, float a) { return x * cos(a) - y * sin(a); }
float mo_ry(float x, float y, float a) { return x * sin(a) + y * cos(a); }
float mo_cs(float v) { return 0.5 + 0.5 * cos(T * v); }
float mo_sharp(float dist) { return cl(0.5 - dist * 30.0); }
float mo_ph(float ix, float iy, float s, float n) { return h(ix, iy - n * floor(iy / n), s); }
float mo_md(float v, float m) { return v - floor(v / m) * m; }
float2 mo_hexL(float x, float y) {
    float ax = mo_md(x, 1.0) - 0.5; float ay = mo_md(y, 1.732) - 0.866;
    float bx = mo_md(x - 0.5, 1.0) - 0.5; float by = mo_md(y - 0.866, 1.732) - 0.866;
    return ax * ax + ay * ay < bx * bx + by * by ? float2(ax, ay) : float2(bx, by);
}
float mo_hexM(float x, float y) {
    float2 o = mo_hexL(x, y);
    float qx = fitX(o.x); float qy = fitY(o.y); float gx = abs(qx); float gy = abs(qy);
    return shp(qx, qy, 0.4, 0.5, max(gx * 0.5 + gy * 0.866, gx));
}
float mo_hexId(float x, float y, float s) {
    float2 o = mo_hexL(x, y);
    float cx = x - o.x; float cy = y - o.y;
    return h(floor(cx * 2.0 + 0.5), floor(cy / 0.866 + 0.5), s);
}
float mo_heart(float x, float y) {
    float ax = abs(x);
    if (y + ax > 1.0) return len(ax - 0.25, y - 0.75) - 0.35355;
    float m = max(ax + y, 0.0) * 0.5;
    return sqrt(min(ax * ax + (y - 1.0) * (y - 1.0), (ax - m) * (ax - m) + (y - m) * (y - m))) * sign(ax - y);
}
float mo_heartIn(float lx, float ly, float size) { if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.5, 0.0, 0.0)); return mo_in(mo_heart(lx / size, -ly / size + 0.5) * size, 0.0); }
float mo_starIn(float lx, float ly, float n, float inner, float size) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, size * 0.83, 0.0, 0.0));
    float k = abs(fr((mo_ang(lx, ly) - 0.25) * n) - 0.5) * 2.0;
    return mo_in(len(lx, ly), size * (inner + (1.0 - inner) * k * k));
}
float mo_polyIn(float lx, float ly, float n, float r) {
    if (DOTS_SHAPED > 0.5) return ptIn(shp(lx, ly, r * 1.1, 0.0, 0.0));
    float a = atan(ly, lx); float sg = T / n;
    return mo_in(len(lx, ly) * cos(floor(0.5 + a / sg) * sg - a), r);
}
float mo_segD(float px, float py, float ax, float ay, float bx, float by) {
    float dx = bx - ax; float dy = by - ay;
    float t = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 0.000001));
    return len(px - ax - dx * t, py - ay - dy * t);
}
float3 mo_vor(float x, float y, float p, float s, float mv) {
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
"""
    val BODIES: Map<String, String> = MO_ZIG + MO_GEO + MO_OP + MO_FUN + MO_TEX + MO_NAT + MO_TECH + MO_PSY + MO_PARTY + MO_WAVES
}

private val MO_ZIG = mapOf(
    "Sharp zigzag" to "return sn(y * 1.5 + (0.5 + d) * mo_tri(x * 1.2) + p);",
    "Zigzag rainbow" to "return fr(y * 0.35 + (0.2 + 0.4 * d) * mo_tri(x) + p);",
    "Triple zigzag" to "return fr(y * 0.7 + (0.4 + 0.5 * d) * mo_tri(x * 1.5) + p);",
    "Zigzag lines" to "return lineC(y * 1.2 + (0.4 + 0.6 * d) * mo_tri(x * 1.5) + p, 0.05, x);",
    "Lightning bolts" to """
    float c = floor(x * 0.6);
    float hh = h(c, 3.0, z);
    float u = x * 0.6 - c - 0.5 + (mo_tri(y * 1.4 + hh * 3.0) - 0.5) * (0.3 + 0.3 * d);
    return exp(-abs(u) * 30.0) * (0.35 + 0.65 * pow(sn(2.0 * p + hh), 4.0));""",
    "Arrow chevrons" to "return sn((x - abs(fr(y * 0.5) - 0.5) * (1.0 + d)) * 1.2 - p);",
    "Herringbone" to """
    float c = floor(x * 1.2);
    float dr = (c - 2.0 * floor(c * 0.5)) < 0.5 ? 1.0 : -1.0;
    return sn((y + dr * fr(x * 1.2) * (0.6 + 0.6 * d)) * 2.0 + p);""",
    "Zigzag swell" to "return sn(y + (0.3 + 0.4 * d) * mo_tri(x * 2.0) + 0.3 * sin(T * (x * 0.3 + p)));",
    "Saw teeth" to "return cl((fr(x * 1.5 + p) * (0.5 + 0.5 * d) - fr(y * 0.8)) * 10.0 + 0.5);",
    "Mountain range" to """
    float v = 0.0;
    for (int l = 0; l <= 2; l++) {
        float fl = float(l);
        float top = fl * 0.7 - 0.6 - (0.4 + 0.4 * d) * mo_tri(x * (0.5 + 0.25 * fl) + fl * 0.31 + p * (fl + 1.0));
        v += ss(-0.03, 0.03, y - top) * 0.33;
    }
    return 1.0 - v;""",
    "Zigzag checker" to "return chke(x * 1.5, y * 1.5 + (0.5 + d) * mo_tri(x * 0.75) + 2.0 * p, mo_chk(x * 1.5, y * 1.5 + (0.5 + d) * mo_tri(x * 0.75) + 2.0 * p));",
    "Chevron rainbow" to "return fr(y * 0.4 + abs(fr(x * 0.5) - 0.5) * (0.6 + d) + p);",
    "Stitches" to "return lineC(y * 1.2 + 0.5 * mo_tri(x * 2.0), 0.03 + 0.04 * d, x * 2.0) * ss(0.35, 0.65, sn(x * 4.0 - 4.0 * p));",
    "Sound zigzag" to """
    float amp = (0.3 + 0.5 * sn(x * 0.25 + p)) * (0.5 + d);
    return exp(-abs(y - (mo_tri(x * 3.0) - 0.5) * amp * 2.0) * 10.0);""",
    "Ricrac" to "return sn(y * 1.3 + (0.3 + 0.5 * d) * abs(sin(T * x * 0.75)) + p);",
    "Arrow parade" to """
    float lx = fr(x - p) - 0.5; float ly = fr(y) - 0.5;
    return mo_line(abs(lx + abs(ly) * 0.9 - 0.1), 0.06 + 0.06 * d);""",
    "Zigzag fade" to "return mo_tri(y * 0.5 + (0.3 + 0.4 * d) * mo_tri(x * 0.8) + p);",
    "Staircase" to "return sn(y + floor(x * 1.5) * (0.15 + 0.3 * d) + p);",
    "Shark teeth" to "return cl((abs(fr(y * 0.6 + p) - 0.5) - (0.3 + 0.2 * d) * mo_tri(x * 2.0)) * 12.0 + 0.5);",
    "Electric zigzag" to """
    float w = y + (0.2 + 0.2 * d) * mo_tri(x * 2.0 + p) + 0.15 * mo_tri(x * 5.0 - 2.0 * p);
    return exp(-mo_di(w * 0.7) * 18.0) * (0.6 + 0.4 * sn(3.0 * p + x * 0.1));""",
)

private val MO_GEO = mapOf(
    "Triangle tiles" to """
    float b = y * 1.1547; float a = x + y * 0.57735 + p;
    return cl((fr(a) + fr(b) - 1.0) * 12.0 + 0.5);""",
    "Triangle mosaic" to """
    float b = y * 1.1547; float a = x + y * 0.57735;
    float up = fr(a) + fr(b) > 1.0 ? 1.0 : 0.0;
    return fr(h(floor(a) * 2.0 + up, floor(b), z) + p * (d > 0.5 ? 2.0 : 1.0));""",
    "Diamond lattice" to """
    float lx = fr(x + p) - 0.5; float ly = fr(y) - 0.5;
    return mo_in(diaM(lx, ly, 0.2 + 0.25 * d), 0.2 + 0.25 * d);""",
    "Argyle" to """
    float u = (x + y) * 0.9; float w = (x - y) * 0.9;
    float base = chkde(u + 2.0 * p, w, mo_chk(u + 2.0 * p, w)) * 0.6;
    return max(base, max(lineC(u + 2.0 * p + 0.5, 0.015 + 0.02 * d, w + 0.5), lineC(w + 0.5, 0.015 + 0.02 * d, u + 2.0 * p + 0.5)));""",
    "Tumbling blocks" to """
    float2 o = mo_hexL(x * 1.2, y * 1.2);
    return floor(fr(atan(o.y, o.x) / T - 0.25) * 3.0) / 2.0;""",
    "Overlapping circles" to """
    float fx = fr(x + p); float fy = fr(y);
    float v = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            v = max(v, lineS(len(fx - float(i), fy - float(j)) - (0.7 + 0.3 * d), 0.03, ang(fx - float(i), fy - float(j)) * 8.0));
        }
    }
    return v;""",
    "Quatrefoil" to """
    float lx = fr(x + p) - 0.5; float ly = fr(y) - 0.5;
    float r = len(lx, ly);
    return mo_line(abs(r - (0.28 + 0.08 * d) * (0.75 + 0.25 * abs(cos(2.0 * atan(ly, lx))))), 0.025);""",
    "Star tiles" to "return mo_starIn(fitX(fr(x + p) - 0.5), fitY(fr(y) - 0.5), 5.0, 0.4 + 0.2 * d, 0.38);",
    "Swiss crosses" to """
    float ux = fitX(fr(x + p) - 0.5); float uy = fitY(fr(y + p) - 0.5); float lx = abs(ux); float ly = abs(uy);
    float w = 0.07 + 0.06 * d;
    return mo_sharp(shp(ux, uy, 0.13 + w, 0.0, min(max(lx - w, ly - 0.25), max(ly - w, lx - 0.25))));""",
    "Truchet triangles" to """
    float ix = floor(x); float iy = floor(y);
    float lx = fr(x); float ly = fr(y);
    float hh = h(ix, iy, z + floor(fr(p) * 4.0));
    float e = hh < 0.25 ? lx - ly : (hh < 0.5 ? ly - lx : (hh < 0.75 ? lx + ly - 1.0 : 1.0 - lx - ly));
    return cl(e * 20.0 + 0.5);""",
    "Square tunnel" to "return sn(max(abs(x), abs(y)) * (1.0 + d) - p);",
    "Diamond tunnel" to "return fr((abs(x) + abs(y)) * (0.3 + 0.4 * d) - p);",
    "Octagons" to """
    float ux = fitX(fr(x + p) - 0.5); float uy = fitY(fr(y) - 0.5); float lx = abs(ux); float ly = abs(uy);
    float r = 0.42 - 0.1 * d;
    float oc = shp(ux, uy, r * 0.9, r, max(max(lx, ly), (lx + ly) * 0.7071));
    return 0.5 * mo_sharp(oc - r) + (1.0 - mo_sharp(oc - r)) * mo_sharp(oc - r - 0.04);""",
    "Fish scales" to """
    float yy = y * 1.6 + 2.0 * p;
    float row = floor(yy);
    float lx = fr(x + ((row - 2.0 * floor(row * 0.5)) < 0.5 ? 0.0 : 0.5)) - 0.5;
    return lineS(len(lx, fr(yy)) - 0.5, 0.04 + 0.04 * d, ang(lx, fr(yy)) * 8.0);""",
    "Pyramids" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5;
    float side = abs(lx) > abs(ly) ? (lx > 0.0 ? 0.0 : 2.0) : (ly > 0.0 ? 1.0 : 3.0);
    return fr((side + floor(fr(p) * 4.0)) / 4.0);""",
    "Spinning triangles" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float a = T * p / 3.0 * (mo_par(x, y) < 0.5 ? 1.0 : -1.0);
    return mo_polyIn(mo_rx(lx, ly, a), mo_ry(lx, ly, a), 3.0, 0.15 + 0.1 * d);""",
    "Turning tiles" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float a = T * p / 4.0 * (mo_par(x, y) < 0.5 ? 1.0 : -1.0);
    return mo_polyIn(mo_rx(lx, ly, a), mo_ry(lx, ly, a), 4.0, 0.2 + 0.12 * d);""",
    "Pulsing rings" to "return mo_line(abs(dotD(x, y, 0.2) - (0.22 + 0.1 * sin(T * (p + 0.3 * (floor(x) + floor(y)))))), 0.03 + 0.03 * d);",
    "Concentric diamonds" to "return sn((abs(fr(x) - 0.5) + abs(fr(y) - 0.5)) * (3.0 + 3.0 * d) - p);",
    "Bauhaus" to """
    float ix = floor(x); float iy = floor(y);
    float k = floor(h(ix, iy, z + floor(fr(p) * 2.0)) * 4.0);
    float cx = (k - 2.0 * floor(k * 0.5)) < 0.5 ? 0.0 : 1.0; float cy = k < 2.0 ? 0.0 : 1.0;
    return mo_in(len(fr(x) - cx, fr(y) - cy), 0.7 + 0.3 * d) * (0.5 + 0.5 * floor(h(ix, iy, z + 5.0) * 2.0));""",
)

private val MO_OP = mapOf(
    "Moiré pair" to """
    float o = 0.4 + 0.3 * sin(T * p); float k = 3.0 + 3.0 * d;
    return cl(sn(len(x - o, y) * k) + sn(len(x + o, y) * k) - 0.5);""",
    "Moiré lines" to """
    float a = 0.08 + 0.1 * d + 0.05 * sin(T * p);
    return cl(sn(x * 4.0) + sn((x * cos(a) + y * sin(a)) * 4.0) - 0.5);""",
    "Bulge checker" to """
    float r = len(x, y);
    float k = 1.0 - (0.3 + 0.4 * d) * exp(-r * r * 0.5) * (0.6 + 0.4 * sin(T * p));
    return chke(x * k * 2.0, y * k * 2.0, mo_chk(x * k * 2.0, y * k * 2.0));""",
    "Pinch grid" to """
    float r = len(x, y);
    float k = 1.0 + (0.5 + 0.8 * d) * exp(-r * r * 0.4) * (0.5 + 0.5 * sin(T * p));
    return exp(-min(mo_di(x * k * 1.5), mo_di(y * k * 1.5)) * 25.0);""",
    "Swaying checker" to """
    float a = sin(T * p) * (1.0 + 2.0 * d) * exp(-len(x, y) * 0.5);
    return chke(mo_rx(x, y, a) * 2.0, mo_ry(x, y, a) * 2.0, mo_chk(mo_rx(x, y, a) * 2.0, mo_ry(x, y, a) * 2.0));""",
    "Infinite tunnel" to "return fr((0.4 + 0.4 * d) / (len(x, y) + 0.05) + p);",
    "Checker vortex" to "return chke(2.0 / (len(x, y) + 0.05) + 2.0 * p, mo_ang(x, y) * (8.0 + 8.0 * floor(d * 2.0 + 0.5)), mo_chk(2.0 / (len(x, y) + 0.05) + 2.0 * p, mo_ang(x, y) * (8.0 + 8.0 * floor(d * 2.0 + 0.5))));",
    "Café wall" to """
    float yy = y * 2.0;
    float mortar = mo_line(mo_di(yy), 0.03 + 0.03 * d);
    if (mortar > 0.5) return 0.5;
    return cl(0.5 + 6.0 * sin(mo_PI * (x * 2.0 + mo_tri(floor(yy) * 0.25 + p))));""",
    "Log spiral" to "return sn(mo_ang(x, y) * (4.0 + 4.0 * floor(d * 2.0 + 0.5)) + log(len(x, y) + 0.001) * 2.0 - p);",
    "Ripple dots" to "return dotIn(x * 2.0, y * 2.0, 0.08 + (0.15 + 0.1 * d) * sn(len(x, y) * 0.6 - p));",
    "Wave halftone" to "return dotIn(x * 2.5, y * 2.5, 0.05 + 0.4 * sn(x * 0.3 + y * 0.2 + p) * (0.6 + 0.4 * d));",
    "Zebra warp" to "return sn(x * 2.0 + (0.5 + d) * sin(T * (y * 0.3 + 0.25 * sin(T * x * 0.2) + p)));",
    "Spinning moiré" to """
    float a = mo_PI * p;
    return cl(mo_cs(x * 3.0) + mo_cs((x * cos(a) + y * sin(a)) * (3.0 + d)) - 0.5);""",
    "Kinetic bars" to "return sn(x * 2.0 + (0.3 + 0.3 * d) * sin(T * (floor(y * 3.0) * 0.125 + p)));",
    "Breathing grid" to "return max(lineC(x * 1.5, 0.03 + (0.05 + 0.08 * d) * sn(len(x, y) * 0.4 - p), y * 1.5), lineC(y * 1.5, 0.03 + (0.05 + 0.08 * d) * sn(len(x, y) * 0.4 - p), x * 1.5));",
    "Nested squares" to """
    float m = max(abs(x), abs(y)) * (1.5 + d);
    return sn(m * 2.0 + 0.25 * sin(T * (p + floor(m) * 0.15)));""",
    "Op circles" to """
    float r = len(x, y) * (1.5 + d);
    float fl = floor(r);
    return mo_chk(r * 2.0, mo_ang(x, y) * 24.0 + ((fl - 2.0 * floor(fl * 0.5)) < 0.5 ? 2.0 : -2.0) * p);""",
    "Dizzy spiral" to "return sn(mo_ang(x, y) + len(x, y) * (0.8 + d) - p);",
    "Hermann grid" to """
    float gx = mo_di(x * 1.5); float gy = mo_di(y * 1.5);
    float l = mo_line(min(gx, gy), 0.06 + 0.04 * d);
    float dt = mo_in(dotAt(gx, gy, 0.08), 0.08) * sn(p + (floor(x * 1.5 + 0.5) + floor(y * 1.5 + 0.5)) * 0.1);
    return max(l * 0.5, dt);""",
    "Pulse squares" to """
    float k = 2.0 + (0.5 + d) * sin(T * (p + len(x, y) * 0.2));
    return chke(x * k, y * k, mo_chk(x * k, y * k));""",
)

private val MO_FUN = mapOf(
    "Happy faces" to """
    float hh = cellH(x, y, z);
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + 0.06 * sin(T * (p + hh));
    float face = mo_in(len(lx, ly), 0.36);
    float eye = max(mo_in(len(lx - 0.12, ly + 0.09), 0.05), mo_in(len(lx + 0.12, ly + 0.09), 0.05));
    float mouth = ly > 0.03 ? mo_line(abs(len(lx, ly) - (0.16 + 0.04 * d)), 0.025) : 0.0;
    return face * (0.5 + 0.5 * max(eye, mouth));""",
    "Googly eyes" to """
    float hh = cellH(x, y, z);
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5;
    float a = T * (p * (hh > 0.5 ? 1.0 : -1.0) + hh);
    float r = 0.1 + 0.05 * d;
    return mo_in(len(lx, ly), 0.3) * (0.5 + 0.5 * mo_in(len(lx - r * cos(a), ly - r * sin(a)), 0.12));""",
    "Bear faces" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 - 0.04 * sin(T * (p + cellH(x, y, z)));
    float head = max(mo_in(len(lx, ly + 0.02), 0.28), max(mo_in(len(lx - 0.22, ly + 0.24), 0.1), mo_in(len(lx + 0.22, ly + 0.24), 0.1)));
    float eyes = max(mo_in(len(lx - 0.1, ly + 0.05), 0.035), mo_in(len(lx + 0.1, ly + 0.05), 0.035));
    float nose = mo_in(len(lx, ly - 0.07), 0.045 + 0.02 * d);
    return head * (0.5 + 0.5 * max(eyes, nose));""",
    "Kawaii clouds" to """
    float lx = fr(x * 0.8 - p) - 0.5; float ly = fr(y * 0.8) - 0.5;
    float cloud = max(mo_in(len(lx, ly), 0.18 + 0.04 * d), max(mo_in(len(lx - 0.17, ly - 0.05), 0.14), mo_in(len(lx + 0.17, ly - 0.05), 0.14)));
    float eyes = max(mo_in(len(lx - 0.07, ly), 0.025), mo_in(len(lx + 0.07, ly), 0.025));
    return cloud * (0.5 + 0.5 * eyes);""",
    "Ghosts" to """
    float hh = cellH(x, y, z);
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + 0.06 * sin(T * (p + hh));
    float top = mo_in(len(lx, ly + 0.05), 0.25);
    float skirt = (ly > -0.05 && abs(lx) < 0.25 && ly < 0.25 + (0.03 + 0.03 * d) * sin(T * (lx * 3.0 + p * 2.0))) ? 1.0 : 0.0;
    float eyes = max(mo_in(len((lx - 0.09) * 0.7, ly + 0.07), 0.035), mo_in(len((lx + 0.09) * 0.7, ly + 0.07), 0.035));
    return max(top, skirt) * (0.5 + 0.5 * eyes);""",
    "Donuts" to """
    float lx = fr(x + p) - 0.5; float ly = fr(y) - 0.5;
    float r = len(lx, ly);
    float dough = mo_in(r, 0.34) * (1.0 - mo_in(r, 0.11));
    float icing = mo_in(r, 0.27 + (0.02 + 0.02 * d) * sin(T * mo_ang(lx, ly) * 8.0)) * (1.0 - mo_in(r, 0.14));
    return dough * (0.5 + 0.5 * icing);""",
    "Fried eggs" to """
    float hh = cellH(x, y, z);
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5;
    float a = mo_ang(lx, ly);
    float white = mo_in(len(lx, ly), 0.3 + 0.05 * sin(T * (a * 3.0 + hh)) + 0.03 * sin(T * (a * 5.0 - p)));
    float yolk = mo_in(len(lx - 0.04, ly - 0.03), 0.11 + 0.02 * sin(T * p * 2.0) * d);
    return white * (0.5 + 0.5 * yolk);""",
    "Ice creams" to """
    float lx = fr(x) - 0.5; float ly = fr(y - p) - 0.5;
    float cone = (ly > -0.02 && ly < 0.38 && abs(lx) < 0.16 * (0.38 - ly) / 0.4) ? 1.0 : 0.0;
    float scoop = mo_in(len(lx, ly + 0.12), 0.15 + 0.04 * d);
    return max(cone * 0.5, scoop);""",
    "Mustaches" to """
    float hh = cellH(x * 1.2, y * 1.2, z);
    float lx = fr(x * 1.2) - 0.5; float ly = fr(y * 1.2) - 0.5 + 0.04 * sin(T * (p + hh));
    float ax = abs(lx);
    float q = ax / 0.35;
    float cy = -0.12 * q * q * q * (1.0 + d) + 0.02;
    float th = 0.08 * (1.0 - ax / 0.38);
    if (ax > 0.38) return 0.0;
    return cl(0.5 + (th - abs(ly - cy)) * 30.0);""",
    "Sprinkles" to """
    float xx = x * 2.5; float yy = y * 2.5 - 8.0 * p;
    float ix = floor(xx); float iy = floor(yy);
    float a = T * mo_ph(ix, iy, z, 8.0);
    float dd = mo_segD(fr(xx) - 0.5, fr(yy) - 0.5, -0.22 * cos(a), -0.22 * sin(a), 0.22 * cos(a), 0.22 * sin(a));
    return mo_line(dd, 0.05 + 0.03 * d) * (mo_ph(ix, iy, z + 3.0, 8.0) > 0.5 ? 1.0 : 0.5);""",
    "Jelly beans" to """
    float xx = x * 1.8; float yy = y * 1.8;
    float ix = floor(xx); float iy = floor(yy);
    float hh = h(ix, iy, z);
    float a = T * (hh + p * (hh > 0.5 ? 1.0 : -1.0));
    float lx0 = fr(xx) - 0.5; float ly0 = fr(yy) - 0.5;
    float bean = mo_line(mo_segD(mo_rx(lx0, ly0, a), mo_ry(lx0, ly0, a), -0.15, 0.0, 0.15, 0.0), 0.12 + 0.04 * d);
    return bean * (h(ix, iy, z + 2.0) > 0.5 ? 1.0 : 0.5);""",
    "Bouncing balls" to """
    float hh = h(floor(x), 0.0, z);
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5;
    float hop = abs(sin(mo_PI * (p + hh)));
    float cy = 0.3 - hop * (0.4 + 0.2 * d);
    return max(mo_in(len(lx, ly - cy), 0.15), ly > 0.45 ? 0.5 : 0.0);""",
    "Sleepy Zs" to """
    float xx = x * 1.5; float yy = y * 1.5 + 2.0 * p;
    float ix = floor(xx); float iy = floor(yy);
    float hh = mo_ph(ix, iy, z, 2.0);
    float k = 0.6 + 0.6 * hh;
    float lx = (fr(xx) - 0.5 + 0.08 * sin(T * (p + hh))) / k; float ly = (fr(yy) - 0.5) / k;
    float dd = min(min(mo_segD(lx, ly, -0.15, -0.15, 0.15, -0.15), mo_segD(lx, ly, -0.15, 0.15, 0.15, 0.15)), mo_segD(lx, ly, 0.15, -0.15, -0.15, 0.15));
    return mo_line(dd, 0.03 + 0.02 * d);""",
    "Cookies" to """
    float hh = cellH(x, y, z); float a = T * (p + hh);
    float lx0 = fr(x) - 0.5; float ly0 = fr(y) - 0.5;
    float lx = mo_rx(lx0, ly0, a); float ly = mo_ry(lx0, ly0, a);
    float cookie = mo_in(len(lx, ly), 0.33 + 0.015 * sin(T * mo_ang(lx, ly) * 7.0));
    float chip = 0.0;
    float n = 3.0 + floor(d * 4.0 + 0.5);
    for (int k = 0; k < 7; k++) {
        float fk = float(k);
        if (fk >= n) break;
        float ca = fk * T / n + hh * 3.0; float cr = 0.08 + 0.15 * h(fk, 1.0, z);
        chip = max(chip, mo_in(len(lx - cr * cos(ca), ly - cr * sin(ca)), 0.045));
    }
    return cookie * (0.5 + 0.5 * chip);""",
    "Rubber ducks" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + (0.03 + 0.03 * d) * sin(T * (p + 0.25 * floor(x)));
    float body = mo_in(len((lx + 0.03) * 0.8, ly - 0.1), 0.17);
    float head = mo_in(len(lx - 0.1, ly + 0.12), 0.12);
    float beak = mo_in(len(lx - 0.24, (ly + 0.1) * 2.0), 0.06);
    return max(max(body, head) * 0.5, beak);""",
    "Bubble pop" to """
    float xx = x * 1.5; float yy = y * 1.5;
    float hh = h(floor(xx), floor(yy), z);
    float t = fr(p + hh);
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5;
    float r = dotAt(lx, ly, (0.1 + 0.25 * t) * (0.7 + 0.3 * d)); float rad = (0.1 + 0.25 * t) * (0.7 + 0.3 * d);
    if (t < 0.85) return mo_line(abs(r - rad), 0.025) * 0.9 + mo_in(len(lx + rad * 0.4, ly + rad * 0.4), 0.03) * 0.6;
    float k = (t - 0.85) / 0.15;
    return exp(-abs(r - rad - k * 0.1) * 30.0) * (mo_di(mo_ang(lx, ly) * 8.0) < 0.12 ? 1.0 : 0.0) * (1.0 - k);""",
    "Bouncing stars" to """
    float xx = x * 1.2;
    float hh = h(floor(xx), 8.0, z);
    float hop = abs(sin(mo_PI * (p + hh)));
    float lx = fitX(fr(xx) - 0.5); float ly = fitY(fr(y * 1.2) - 0.5 - (0.15 - hop * (0.3 + 0.15 * d)));
    float a = T * p / 5.0;
    return mo_starIn(mo_rx(lx, ly, a), mo_ry(lx, ly, a), 5.0, 0.45, 0.18);""",
    "Wiggly worms" to """
    float yy = y * 2.0; float ly = fr(yy) - 0.5;
    float hh = h(floor(yy), 2.0, z);
    float sg = fr(x * 0.8 + p * (hh > 0.5 ? 1.0 : -1.0) + hh * 3.0);
    if (sg > 0.6) return 0.0;
    float wy = (0.08 + 0.08 * d) * sin(T * (sg * 2.0 - p * 2.0));
    float w = 0.09 * ((sg < 0.05 || sg > 0.55) ? 0.6 : 1.0);
    return cl(0.5 + (w - abs(ly - wy)) * 30.0) * (fr(sg * 8.0) < 0.5 ? 0.5 : 1.0);""",
    "Swiss cheese" to """
    float3 v = mo_vor(x * 1.2, y * 1.2, p, z, 0.15);
    return mo_in(v.x, 0.1 + 0.15 * v.z * (0.5 + d));""",
    "Watermelons" to """
    float lx = fr(x) - 0.5;
    float ly = fr(y) - 0.5 + 0.04 * sin(T * (p + 0.25 * floor(x))) + 0.12;
    float r = len(lx, ly);
    if (ly < 0.0 || r > 0.36) return 0.0;
    if (r > 0.3 - 0.03 * d) return 0.5;
    float sd = max(max(mo_in(len(lx - 0.1, ly - 0.12), 0.025), mo_in(len(lx + 0.1, ly - 0.12), 0.025)), mo_in(len(lx, ly - 0.2), 0.025));
    return sd > 0.5 ? 0.5 : 1.0;""",
)

private val MO_TEX = mapOf(
    "Gingham" to """
    float k = 1.0 + d;
    return (cl(0.5 + 6.0 * sin(T * (x * k + p))) + cl(0.5 + 6.0 * sin(T * y * k))) * 0.5;""",
    "Houndstooth" to """
    float xx = x * (1.2 + d) + 2.0 * p; float yy = y * (1.2 + d);
    float q = fr((xx - yy) * 0.5);
    if (mo_par(xx, yy) > 0.5) return (q >= 0.5 && q <= 0.75) ? 0.0 : 1.0;
    return q < 0.25 ? 1.0 : 0.0;""",
    "Denim" to """
    float tw = sn((x + y) * 6.0) * (0.2 + 0.3 * d) + sn((x - y * 0.2) * 18.0) * 0.1;
    return cl(tw + fbm(x * 3.0, y * 0.4, z, 3) * 0.6 - 0.15 + 0.08 * sn(p + x * 0.05));""",
    "Knit" to """
    float lx = fr(x * 2.5) - 0.5;
    return sn(y * 2.5 + abs(lx) * (0.8 + 0.8 * d) + p) * (1.0 - abs(lx) * 0.8);""",
    "Seersucker" to "return sn(x * 1.5 + (fbm(x * 2.0, y * 4.0, z, 3) - 0.5) * (0.3 + 0.4 * d) + p);",
    "Lace" to """
    float hm = mo_hexM(x * 1.4, y * 1.4);
    return max(mo_line(abs(hm - 0.32), 0.025 + 0.02 * d), mo_in(hm, 0.08 + 0.04 * sin(T * p)));""",
    "Crumpled paper" to "return cl(1.0 - abs(fbm(x * 1.5, y * 1.5, z, 5) * 2.0 - 1.0) * (1.2 + d));",
    "Graph paper" to "return max(max(lineC(x * 5.0, 0.03, y * 5.0), lineC(y * 5.0, 0.03, x * 5.0)) * 0.5, max(lineC(x, 0.012 + 0.01 * d, y), lineC(y, 0.012 + 0.01 * d, x)));",
    "Notebook" to "return max(lineC(y * 2.0 + p, 0.03 + 0.02 * d, x * 2.0) * 0.5, mo_line(abs(x + 1.1), 0.015));",
    "Cardboard" to "return cl(sn(x * 5.0) * (0.2 + 0.3 * d) + fbm(x * 4.0, y * 4.0, z, 4) * 0.7 - 0.05);",
    "Wicker" to """
    float xx = x * 2.0; float yy = y * 2.0;
    bool over = mo_par(xx, yy) > 0.5;
    float th = over ? sn(yy * (2.0 + 2.0 * d)) : sn(xx * (2.0 + 2.0 * d));
    return (over ? 0.6 : 0.4) * th + 0.3;""",
    "Burlap" to """
    float tx = sn(x * 8.0 + 0.3 * vnoise(y * 4.0, x, z)); float ty = sn(y * 8.0 + 0.3 * vnoise(x * 4.0, y, z + 1.0));
    return cl((tx + ty) * (0.35 + 0.2 * d) + fbm(x * 6.0, y * 6.0, z + 2.0, 2) * 0.3 - 0.1);""",
    "Wrapping paper" to """
    float lx = fr(x * 1.5) - 0.5; float ly = fr(y * 1.5) - 0.5;
    if (mo_par(x * 1.5, y * 1.5) < 0.5) {
        float a = T * p / 5.0;
        return mo_starIn(mo_rx(lx, ly, a), mo_ry(lx, ly, a), 5.0, 0.45, 0.3);
    }
    return mo_in(dotAt(lx, ly, 0.1 + 0.05 * d), 0.1 + 0.05 * d) * 0.5;""",
    "Madras" to """
    float sx = sn(x * 0.7) * 0.5 + sn(x * 1.9 + 0.3) * 0.3 + sn(x * 4.3) * 0.2 * (0.5 + d);
    float sy = sn(y * 0.7 + 0.5) * 0.5 + sn(y * 1.9) * 0.3 + sn(y * 4.3 + 0.2) * 0.2 * (0.5 + d);
    return cl((sx + sy) * 0.5 + 0.05 * sin(T * p));""",
    "Origami folds" to """
    float b = y * 0.92; float a = x * 0.8 + y * 0.46;
    float up = fr(a) + fr(b) > 1.0 ? 1.0 : 0.0;
    return floor(h(floor(a) * 2.0 + up, floor(b), z) * 3.0) / 2.0;""",
    "Kraft paper" to "return cl(fbm(x * 3.0, y * 3.0, z, 5) * 0.8 + (0.1 + 0.15 * d) * vnoise(x * 30.0, y * 2.0, z + 3.0));",
    "Velvet" to "return sn(fbm(x * 0.7, y * 0.7, z, 4) * (1.5 + d) + x * 0.2 + p);",
    "Sequins" to """
    float yy = y * 3.0; float row = floor(yy);
    float xx = x * 3.0 + ((row - 2.0 * floor(row * 0.5)) < 0.5 ? 0.0 : 0.5);
    float hh = h(floor(xx), row, z);
    return mo_in(dotAt(fr(xx) - 0.5, fr(yy) - 0.5, 0.42), 0.42) * (0.35 + 0.65 * pow(sn(p + hh + x * 0.1), 6.0 + floor(d * 10.0)));""",
)

private val MO_NAT = mapOf(
    "Rolling sea" to "return sn(y * 1.5 + 0.3 * sin(T * (x * 0.5 + p)) + 0.15 * sin(T * (x * 1.3 - 2.0 * p)) * (0.5 + d));",
    "Campfire" to "return cl(flow(x * 0.9, y * 0.9, p, 0.0, 3.0, z, 4) * (1.0 + 0.6 * d) * cl((y + 2.0) / 3.0) * 1.6 - 0.25);",
    "Rain on glass" to """
    float xx = x * 2.0;
    float hh = h(floor(xx), 5.0, z);
    float yy = y * 1.2 - p * (1.0 + floor(hh * 3.0)) + hh * 7.0;
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5;
    float drop = mo_in(len(lx * 1.6, ly), 0.12 + 0.05 * d);
    float trail = ly < 0.0 ? mo_line(abs(lx), 0.02) * (0.5 + ly) : 0.0;
    return cl(0.3 + fbm(x * 0.5, y * 0.5, z, 2) * 0.3 + max(drop, trail * 0.6) * 0.6);""",
    "Blizzard" to """
    float v = 0.0;
    for (int l = 0; l <= 2; l++) {
        float fl = float(l);
        float sc = 1.5 + fl; float n = 3.0 + fl;
        float xx = x * sc + 0.3 * sin(T * (y * 0.2 + p)); float yy = y * sc - p * n;
        float ix = floor(xx); float iy = floor(yy);
        float ox = 0.2 + 0.6 * mo_ph(ix, iy, z + fl, n); float oy = 0.2 + 0.6 * mo_ph(ix, iy, z + fl + 9.0, n);
        v = max(v, exp(-dotAt(fr(xx) - ox, fr(yy) - oy, 0.12) * (30.0 - 6.0 * fl - 10.0 * d)) * (0.5 + 0.25 * fl));
    }
    return v;""",
    "Grass" to """
    float xx = x * 4.0;
    float top = -0.5 - h(floor(xx), 2.0, z) * (0.8 + d);
    float k = cl((y - top) / 2.5);
    float lx = fr(xx + 0.25 * sin(T * (p + x * 0.1)) * (1.0 - k)) - 0.5;
    return y > top ? mo_line(abs(lx), 0.35 * k + 0.03) * (0.4 + 0.6 * k) : 0.0;""",
    "Falling leaves" to """
    float xx = x * 1.3; float yy = y * 1.3 - 3.0 * p;
    float ix = floor(xx); float iy = floor(yy);
    float hh = mo_ph(ix, iy, z, 3.0);
    float a = T * (hh + p * (hh > 0.5 ? 1.0 : -1.0));
    float lx0 = fitX(fr(xx) - 0.5 + 0.15 * sin(T * (p + hh))); float ly0 = fitY(fr(yy) - 0.5);
    return mo_in(shp(mo_rx(lx0, ly0, a), mo_ry(lx0, ly0, a), 0.18 + 0.1 * d, 0.18 + 0.1 * d, len(mo_rx(lx0, ly0, a), mo_ry(lx0, ly0, a) * 2.2)), 0.18 + 0.1 * d) * (hh > 0.5 ? 1.0 : 0.5);""",
    "Daisies" to """
    float lx = fitX(fr(x) - 0.5); float ly = fitY(fr(y) - 0.5);
    float r = len(lx, ly);
    float n = 6.0 + floor(d * 4.0 + 0.5);
    float petals = mo_in(shp(lx, ly, 0.32, 0.2 + 0.14 * abs(cos(mo_PI * (mo_ang(lx, ly) * n + p))), r), 0.2 + 0.14 * abs(cos(mo_PI * (mo_ang(lx, ly) * n + p))));
    return max(petals * 0.5, bare() * mo_in(r, 0.09));""",
    "Tree rings" to "return sn(len(x, y) * (1.5 + d) + fbm(x * 0.6, y * 0.6, z, 3) * 1.5 - p);",
    "Swirled marble" to "return sn(x * 0.4 + y * 0.2 + flow(x * 0.5, y * 0.5, p, 0.5, 0.3, z, 5) * (2.0 + 2.0 * d));",
    "River stones" to """
    float3 v = mo_vor(x * 1.2, y * 1.2, 0.0, z, 0.0);
    return ss(0.04, 0.12 + 0.1 * d, v.y) * (0.5 + 0.5 * v.z * (0.7 + 0.3 * sn(p + v.z)));""",
    "Fluffy sky" to "return cl(mo_con(flow(x * 0.4, y * 0.6, p, 1.0, 0.0, z, 5), 1.5 + 2.0 * d) * 1.1 + y * 0.05);",
    "Molten lava" to "return cl(1.0 - abs(flow(x * 0.7, y * 0.7, p, 0.3, 0.6, z, 4) * 2.0 - 1.0) * (3.0 - 1.5 * d));",
    "Ice cracks" to """
    float3 v = mo_vor(x, y, 0.0, z, 0.0);
    return cl(0.35 + 0.25 * fbm(x, y, z + 1.0, 3) + mo_line(v.y, 0.02 + 0.02 * d) * (0.6 + 0.4 * sn(p + v.z)));""",
    "Rising bubbles" to """
    float xx = x * 1.5; float yy = y * 1.5 + 4.0 * p;
    float hh = mo_ph(floor(xx), floor(yy), z, 4.0);
    float lx = fr(xx) - 0.5 + 0.1 * sin(T * (p * 2.0 + hh)); float ly = fr(yy) - 0.5;
    float r = 0.1 + 0.2 * hh * (0.5 + d);
    return mo_line(abs(dotAt(lx, ly, r) - r), 0.03) * 0.8 + mo_in(len(lx + r * 0.4, ly + r * 0.4), r * 0.2) * 0.5;""",
    "Thunderstorm" to """
    float flash = pow(max(0.0, sin(T * p * 2.0)), 12.0) + 0.6 * pow(max(0.0, sin(T * (p * 2.0 - 0.1))), 20.0);
    return cl(fbm(x * 0.5, y * 0.8, z, 4) * 0.6 + flash * (0.5 + 0.5 * d));""",
    "Desert heat" to "return sn(y * 0.6 + 0.3 * sin(T * x * 0.3) + (0.05 + 0.1 * d) * sin(T * (x * 1.5 + 2.0 * p)) - p);",
    "Raindrop pond" to """
    float xx = x * 0.9; float yy = y * 0.9;
    float ix = floor(xx); float iy = floor(yy);
    float hh = h(ix, iy, z);
    float t = fr(p * (1.0 + floor(hh * 2.0)) + hh);
    float r = len(fr(xx) - 0.3 - 0.4 * hh, fr(yy) - 0.3 - 0.4 * h(ix, iy, z + 1.0));
    float v = 0.0;
    for (int k = 0; k <= 1; k++) {
        float rr = (t - float(k) * 0.15) * (0.5 + 0.2 * d);
        if (rr > 0.0) v += mo_line(abs(r - rr), 0.012) * (1.0 - t);
    }
    return v;""",
    "Bamboo" to """
    float xx = x * 1.5;
    float hh = h(floor(xx), 6.0, z);
    float lx = fr(xx + 0.05 * sin(T * (p + hh)) * (y + 2.0) * 0.3) - 0.5;
    float w = 0.16 + 0.06 * d;
    if (abs(lx) > w) return 0.0;
    return (mo_line(mo_di(y * 0.8 + hh), 0.03) > 0.5 || abs(lx) > w - 0.04) ? 0.5 : 1.0;""",
    "Cherry blossoms" to """
    float xx = x * 1.6; float yy = y * 1.6 - 2.0 * p;
    float hh = mo_ph(floor(xx), floor(yy), z, 2.0);
    if (hh < 0.5 - 0.4 * d) return 0.0;
    float lx = fitX(fr(xx) - 0.5 + 0.12 * sin(T * (p + hh))); float ly = fitY(fr(yy) - 0.5);
    float r = len(lx, ly);
    return max(mo_in(shp(lx, ly, 0.22, 0.12 + 0.12 * abs(cos(mo_PI * (mo_ang(lx, ly) * 5.0 + p + hh))), r), 0.12 + 0.12 * abs(cos(mo_PI * (mo_ang(lx, ly) * 5.0 + p + hh)))) * 0.5, bare() * mo_in(r, 0.05));""",
    "Waterfall" to "return cl(mo_con(flow(x * 3.0, y * 0.25, p, 0.0, -3.0, z, 3), 2.0 + 2.0 * d) * 0.9 + 0.1 * sn(x * 2.0));",
)

private val MO_TECH = mapOf(
    "Circuit traces" to """
    float xx = x * 2.0; float yy = y * 2.0;
    float ix = floor(xx); float iy = floor(yy);
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5;
    float hh = h(ix, iy, z); float w = 0.04 + 0.04 * d;
    float tr = hh < 0.33 ? mo_line(abs(ly), w) : (hh < 0.66 ? mo_line(abs(lx), w)
        : max(mo_line(abs(lx), w) * (ly < 0.0 ? 1.0 : 0.0), mo_line(abs(ly), w) * (lx > 0.0 ? 1.0 : 0.0)));
    float pad = h(ix, iy, z + 1.0) > 0.75 ? mo_in(len(lx, ly), 0.13) : 0.0;
    return max(tr, pad) * (0.5 + 0.5 * pow(sn((ix + iy) * 0.125 - p * 2.0), 6.0));""",
    "Code rain" to """
    float xx = x * 4.0; float yy = y * 4.0;
    float ix = floor(xx); float iy = floor(yy);
    float hh = h(ix, 7.0, z);
    float head = fr(iy * (0.03 + 0.04 * d) - p * (1.0 + floor(hh * 3.0)) + hh);
    float lx = abs(fr(xx) - 0.5); float ly = abs(fr(yy) - 0.5);
    float glyph = h(ix, iy, z + floor(fr(p) * 6.0)) > 0.5 ? ((lx < 0.12 && ly < 0.32) ? 1.0 : 0.0)
        : mo_line(abs(max(lx / 0.7, ly) - 0.3), 0.05);
    return glyph * head * head * head;""",
    "Loading bars" to """
    float yy = y * 2.0;
    if (abs(fr(yy) - 0.5) > 0.2 + 0.1 * d) return 0.0;
    return (x + 2.0) / 4.0 < fr(p + h(floor(yy), 3.0, z)) ? 1.0 : 0.5;""",
    "Sonar" to """
    float r = len(x, y); float sweep = fr(mo_ang(x, y) - p);
    float trail = exp(-sweep * (8.0 - 4.0 * d)) * cl(1.8 - r * 0.4);
    float blip = cellH(x * 1.5, y * 1.5, z) > 0.93 ? dotIn(x * 1.5, y * 1.5, 0.1) * exp(-sweep * 3.0) : 0.0;
    return max(max(trail * 0.8, lineC(r * 1.2, 0.02, ang(x, y) * 8.0) * 0.4), blip);""",
    "Equalizer" to """
    float xx = x * 3.0;
    float hh = h(floor(xx), 4.0, z);
    float lvl = 0.5 + (0.25 + 0.2 * d) * sin(T * (p * (1.0 + floor(hh * 3.0)) + hh));
    float u = (1.6 - y) / 3.2;
    if (abs(fr(xx) - 0.5) > 0.38 || u > lvl || mo_line(mo_di(y * 4.0), 0.12) > 0.5) return 0.0;
    return u > 0.75 ? 1.0 : 0.5;""",
    "Oscilloscope" to """
    float wv = 0.8 * sin(T * (x * 0.5 + p)) * (0.6 + 0.4 * sin(T * x * 0.13)) + 0.3 * d * sin(T * (x * 1.5 - 2.0 * p));
    return max(lineG(y - wv, 12.0, x), 0.15 * max(lineC(x, 0.01, y), lineC(y, 0.01, x)));""",
    "Hex network" to """
    float hm = mo_hexM(x * 1.2, y * 1.2);
    return exp(-abs(0.5 - hm) * (30.0 - 15.0 * d)) * (0.4 + 0.6 * pow(sn(p + mo_hexId(x * 1.2, y * 1.2, z)), 4.0));""",
    "LED matrix" to "return dotIn(x * 4.0, y * 4.0, 0.3) * (0.15 + 0.85 * pow(sn(x * 0.25 + y * 0.15 - p), 2.0 + floor(d * 4.0)));",
    "Scan grid" to """
    float g = max(lineC(x * 2.0, 0.03, y * 2.0), lineC(y * 2.0, 0.03, x * 2.0));
    float band = exp(-abs(fr(y * 0.25 - p) - 0.5) * (30.0 - 15.0 * d));
    return max(g * 0.5, band * (0.5 + g * 0.5));""",
    "Barcode scan" to """
    float bars = h(floor(x * (6.0 + 8.0 * d)), 0.0, z) > 0.45 ? 0.5 : 0.0;
    return exp(-abs(y - 1.4 * sin(T * p)) * 30.0) > 0.5 ? 1.0 : bars;""",
    "Data stream" to """
    float yy = y * 5.0;
    float hh = h(floor(yy), 9.0, z);
    float u = fr(x * (0.5 + hh) - p * (1.0 + floor(hh * 4.0)) + hh * 3.0);
    float l = 0.3 + 0.3 * d;
    return u < l ? lineS(fr(yy) - 0.5, 0.12, -u) * (0.4 + 0.6 * u / l) : 0.0;""",
    "Pixel shuffle" to "return fr(cellH(x * (3.0 + 3.0 * d), y * (3.0 + 3.0 * d), z) + p);",
    "Glitch shift" to """
    float q = floor(fr(p) * 8.0);
    float row = floor(y * 6.0);
    float off = h(row, q, z) > 0.7 ? (h(row, q, z + 1.0) - 0.5) * (1.0 + 2.0 * d) : 0.0;
    return sn((x + off) * 1.2) * 0.8 + (h(row, q, z + 2.0) > 0.85 ? 0.2 : 0.0);""",
    "Wi-Fi waves" to """
    float yy = y - 1.5;
    return abs(x) < -yy * (0.8 + 0.6 * d) ? sn(len(x, yy) * 1.5 - p) : 0.0;""",
    "Hologram" to "return fr(x * 0.15 + y * 0.1 + (0.04 + 0.08 * d) * sin(T * (y * 3.0 + p)) + p);",
    "Pixel fire" to """
    float k = 6.0 + 6.0 * (1.0 - d);
    float qx = floor(x * k) / k; float qy = floor(y * k) / k;
    return cl(flow(qx, qy, p, 0.0, 3.0, z, 3) * (0.6 + (qy + 1.5) * 0.3) - 0.1);""",
    "Static bands" to """
    float n = h(floor(x * 30.0), floor(y * (6.0 + 12.0 * d)), z + floor(fr(p) * 10.0));
    return n * (0.5 + 0.5 * sn(y * 0.4 - p));""",
    "Progress rings" to """
    float r = len(x, y) * 1.5; float ring = floor(r);
    if (abs(fr(r) - 0.5) > 0.15 + 0.15 * d || ring < 1.0) return 0.0;
    return fr(mo_ang(x, y) + 0.25) < fr(p + ring * 0.17) ? 1.0 : 0.5;""",
    "Grid pulse" to """
    float gx = x * 1.5; float gy = y * 1.5;
    float base = exp(-min(mo_di(gx), mo_di(gy)) * 30.0) * 0.25;
    float e = 12.0 - floor(d * 8.0);
    float h1 = pow(sn(gx * 0.25 - p * 2.0 + floor(gy + 0.5) * 0.37), e) * exp(-mo_di(gy) * 30.0);
    float h2 = pow(sn(gy * 0.25 - p * 2.0 + floor(gx + 0.5) * 0.61), e) * exp(-mo_di(gx) * 30.0);
    return max(base, max(h1, h2));""",
    "Pixel rain" to """
    float xx = x * 6.0; float yy = y * 6.0;
    float hh = h(floor(xx), 3.0, z);
    float head = fr(floor(yy) * (0.03 + 0.03 * d) - p * (1.0 + floor(hh * 3.0)) + hh);
    return (max(abs(fr(xx) - 0.5), abs(fr(yy) - 0.5)) < 0.38 ? 1.0 : 0.0) * pow(head, 4.0);""",
)

private val MO_PSY = mapOf(
    "Acid plasma" to """
    float k = 0.6 + 0.6 * d;
    return fr((sin(x * k * 2.0 + T * p) + sin(y * k * 1.6 - T * p) + sin((x + y) * k + T * p) + sin(len(x, y) * k * 2.0 - T * p)) * 0.125 + p);""",
    "Hypno rings" to "return fr(len(x, y) * (0.3 + 0.4 * d) - p);",
    "Melting rainbow" to "return fr(y * 0.25 + 0.3 * sin(T * (x * 0.3 + p)) + fbm(x * 0.5, y * 0.5, z, 3) * (0.3 + 0.4 * d) - p);",
    "Kaleido stars" to """
    float r = len(x, y);
    float a = abs(fr(mo_ang(x, y) * 6.0) - 0.5) / 6.0 * T;
    float fx = r * cos(a); float fy = r * sin(a);
    return cl(sn(fx * (1.2 + d) - p) + sn(fy * 3.0 + 0.5 * sin(T * p)) - 0.5);""",
    "Trippy spiral" to "return fr(mo_ang(x, y) * 3.0 + log(len(x, y) + 0.001) * (0.5 + d) - p);",
    "Liquid swirl" to """
    float a = sin(T * p) * (2.0 + 3.0 * d) * exp(-len(x, y) * 0.6);
    return sn(mo_rx(x, y, a) * 1.5);""",
    "Color burst" to """
    float n = 8.0 + 4.0 * floor(d * 2.0 + 0.5);
    return fr(floor(mo_ang(x, y) * n) / n + len(x, y) * 0.2 - p);""",
    "Double ripple" to """
    float o = 0.8 + 0.6 * d;
    return (sin(len(x - o, y) * 4.0 - T * p) + sin(len(x + o, y) * 4.0 - T * p)) * 0.25 + 0.5;""",
    "Mandala" to """
    float r = len(x, y);
    return max(cl(sn(mo_ang(x, y) * 12.0 + p) * sn(r * (2.0 + 2.0 * d)) * 1.5), lineC(r * 1.5, 0.06, ang(x, y) * 12.0));""",
    "Groovy bands" to "return fr(y * 0.3 + (0.2 + 0.3 * d) * sin(T * (x * 0.25 + p)));",
    "Tie-dye swirl" to "return fr(mo_ang(x, y) * 2.0 + len(x, y) * 0.6 + fbm(x, y, z, 3) * (0.4 + 0.6 * d) - p);",
    "Op flower" to "return sn(len(x, y) * 2.0 + sin(T * mo_ang(x, y) * 6.0) * (0.2 + 0.3 * d) - p);",
    "Rainbow tunnel" to "return fr(0.5 / (len(x, y) + 0.1) + mo_ang(x, y) * floor(d * 2.0 + 0.5) + p);",
    "Neon zebra" to "return exp(-mo_di(x * 0.8 + 0.5 * sin(T * (y * 0.25 + p)) + fbm(x * 0.5, y * 0.5, z, 2) * d) * 12.0);",
    "Hue checker" to "return fr(mo_par(x, y) * 0.5 + cellH(x, y, z) * d + p);",
    "Warped grid" to """
    float k = 0.2 + 0.3 * d;
    float wx = x + k * sin(T * (y * 0.3 + p)); float wy = y + k * sin(T * (x * 0.3 - p));
    return exp(-min(mo_di(wx * 1.5), mo_di(wy * 1.5)) * 22.0);""",
    "Lava rainbow" to "return fr(flow(x * 0.5, y * 0.5, p, 0.4, 0.2, z, 4) * (1.5 + d) + p);",
    "Hypno eye" to """
    float r = len(x, y);
    if (r < 0.25) return 0.0;
    return sn(r * (2.0 + 2.0 * d) - p + 0.15 * sin(T * mo_ang(x, y) * 12.0));""",
)

private val MO_PARTY = mapOf(
    "Confetti fall" to """
    float xx = x * 3.0; float yy = y * 3.0 - 4.0 * p;
    float ix = floor(xx); float iy = floor(yy);
    float hh = mo_ph(ix, iy, z, 4.0);
    if (hh < 0.4 - 0.3 * d) return 0.0;
    float a = T * (hh * 3.0 + p * (hh > 0.7 ? 2.0 : -1.0));
    float lx0 = fr(xx) - 0.5 + 0.15 * sin(T * (p + hh)); float ly0 = fr(yy) - 0.5;
    float box = (abs(mo_rx(lx0, ly0, a)) < 0.16 && abs(mo_ry(lx0, ly0, a)) < 0.07) ? 1.0 : 0.0;
    return box * (mo_ph(ix, iy, z + 1.0, 4.0) > 0.5 ? 1.0 : 0.5);""",
    "Streamers" to """
    float u = (x + y) * 0.7071; float w = (x - y) * 0.7071;
    float band = fr(u * 0.6 + 0.15 * sin(T * (w * 0.4 + p)));
    if (band < 0.12 + 0.08 * d) return 0.5;
    return (band >= 0.5 && band <= 0.62 + 0.08 * d) ? 1.0 : 0.0;""",
    "Balloons" to """
    float xx = x * 1.2; float yy = y * 1.2 + 2.0 * p;
    float hh = mo_ph(floor(xx), floor(yy), z, 2.0);
    float lx = fr(xx) - 0.5 + 0.06 * sin(T * (p + hh)); float ly = fr(yy) - 0.5;
    float ball = mo_in(len(lx * 1.15, ly + 0.08), 0.18 + 0.06 * d);
    float shine = mo_in(len(lx + 0.07, ly + 0.16), 0.04);
    float str = ly > 0.14 ? mo_line(abs(lx - 0.03 * sin(T * ly * 3.0)), 0.012) : 0.0;
    return max(ball * (shine > 0.5 ? 1.0 : 0.5), str * 0.5);""",
    "Disco ball" to """
    float r = len(x, y); float big = 1.1;
    if (r < big) {
        float zz = sqrt(big * big - r * r);
        float lon = (atan(x, zz) / T + p) * 24.0; float lat = y / big * 8.0;
        float hh = h(mo_md(floor(lon), 24.0), floor(lat), z);
        float edge = mo_line(min(mo_di(lon), mo_di(lat)), 0.08);
        return (0.25 + (0.5 + 0.3 * d) * pow(hh, 6.0) * sn(p * 3.0 + hh * 5.0) + 0.35 * zz / big) * (1.0 - edge * 0.6);
    }
    float xx = x * 2.0 + 4.0 * p; float yy = y * 2.0;
    return h(mo_md(floor(xx), 4.0), floor(yy), z + 3.0) > 0.6 ? exp(-len(fr(xx) - 0.5, fr(yy) - 0.5) * 12.0) * 0.8 : 0.0;""",
    "Disco floor" to """
    float xx = x * 1.5; float yy = y * 1.5;
    float hh = h(floor(xx), floor(yy), z + floor(fr(p) * 4.0));
    float tile = max(abs(fr(xx) - 0.5), abs(fr(yy) - 0.5)) < 0.44 ? 1.0 : 0.0;
    return tile * (hh < 0.3 + 0.3 * d ? 0.0 : (hh < 0.65 + 0.15 * d ? 0.5 : 1.0));""",
    "Fireworks" to """
    float xx = x * 0.8; float yy = y * 0.8;
    float t = fr(p + h(floor(xx), floor(yy), z));
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5 - t * t * 0.1;
    float r = len(lx, ly); float rr = t * (0.35 + 0.1 * d);
    float da = mo_di(mo_ang(lx, ly) * 12.0);
    float spark = exp(-abs(r - rr) * 30.0 - da * 12.0) * (1.0 - t) * (1.0 - t);
    float trail = r < rr ? exp(-da * 20.0) * cl(1.0 - (rr - r) * 6.0) * 0.4 * (1.0 - t) : 0.0;
    return max(spark * 1.5, trail);""",
    "String lights" to """
    float ly = fr(y * 1.2) - 0.5;
    float q = fr(x * 0.5) - 0.5;
    float wy = -0.2 + q * q;
    float wire = lineS(ly - wy, 0.012, x * 2.0);
    float idx = floor(x * 2.0);
    float bulb = mo_in(dotAt(fr(x * 2.0) - 0.5, (ly - wy - 0.08) * 0.8, 0.07), 0.07);
    bool lit = sn(p * 2.0 + idx * (0.25 + 0.25 * d)) > 0.5;
    return max(wire * 0.4, bulb * (lit ? 1.0 : 0.5));""",
    "Peppermints" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5; float r = len(lx, ly);
    if (r > 0.36) return 0.0;
    if (r > 0.33) return 0.5;
    return sn(mo_ang(lx, ly) * 8.0 + r * (1.0 + 2.0 * d) - p) > 0.5 ? 0.5 : 1.0;""",
    "Snowflakes" to """
    float xx = x * 1.4; float yy = y * 1.4 - 2.0 * p;
    float hh = mo_ph(floor(xx), floor(yy), z, 2.0);
    float lx = fr(xx) - 0.5 + 0.1 * sin(T * (p + hh)); float ly = fr(yy) - 0.5;
    float r = len(lx, ly) / (0.6 + 0.5 * hh);
    float wedge = T / 6.0;
    float fa = abs(fr((atan(ly, lx) + T * (hh + p) / 6.0) / wedge) - 0.5) * wedge;
    float fx = r * cos(fa); float fy = r * sin(fa);
    float arm = fx < 0.3 ? mo_line(fy, 0.02 + 0.01 * d) : 0.0;
    return max(arm, mo_line(mo_segD(fx, fy, 0.16, 0.0, 0.24, 0.07), 0.018));""",
    "Pumpkins" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + 0.03 * sin(T * (p + 0.3 * floor(x)));
    float body = mo_in(len(lx * 0.85, (ly - 0.05) * 1.1), 0.27);
    float ribs = mo_line(abs(abs(lx) - (0.1 + 0.03 * d)), 0.012);
    float stem = (abs(lx) < 0.035 && ly > -0.32 && ly < -0.18) ? 1.0 : 0.0;
    return max(body * (0.5 - 0.5 * ribs), stem);""",
    "Spooky eyes" to """
    float xx = x * 1.2; float yy = y * 1.2;
    float hh = h(floor(xx), floor(yy), z);
    if (hh < 0.6 - 0.4 * d) return 0.0;
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5;
    float opn = 0.05 + 0.95 * ss(0.0, 0.06, abs(fr(p + hh) - 0.5));
    float v = 0.0;
    for (int i = 0; i < 2; i++) {
        float sd = float(i) * 2.0 - 1.0;
        float ex = lx - sd * 0.12;
        v = max(v, mo_in(len(ex, ly / opn * 1.6), 0.08) * (1.0 - mo_line(abs(ex), 0.015)));
    }
    return v;""",
    "Easter eggs" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + 0.03 * sin(T * (p + 0.2 * (floor(x) + floor(y))));
    float egg = mo_in(len(lx * (1.0 + ly * 0.6) * 1.25, ly * 0.95), 0.32);
    return egg * (sn(ly * 6.0 + mo_tri(lx * 4.0) * (0.4 + 0.6 * d)) > 0.5 ? 0.5 : 1.0);""",
    "Gift boxes" to """
    float lx = fr(x) - 0.5; float ly = fr(y) - 0.5 + 0.05 * abs(sin(mo_PI * (p + 0.25 * floor(x))));
    float w = 0.05 + 0.03 * d;
    float bow = max(mo_in(len(lx - 0.08, ly + 0.36), 0.06), mo_in(len(lx + 0.08, ly + 0.36), 0.06));
    if (bow > 0.5) return 1.0;
    if (max(abs(lx), abs(ly)) > 0.3) return 0.0;
    return (abs(lx) < w || abs(ly) < w) ? 1.0 : 0.5;""",
    "Stage lights" to """
    float v = 0.0;
    for (int i = 0; i <= 2; i++) {
        float fi = float(i);
        float dx = x - (fi - 1.0) * 1.6; float dy = y + 2.2;
        float aa = atan(dx, dy) - 0.5 * sin(T * (p + fi * 0.33));
        v += exp(-abs(aa) * (6.0 + 6.0 * (1.0 - d))) * cl(1.2 - dy * 0.2) * 0.7;
    }
    return v;""",
    "Sparklers" to """
    float xx = x * 1.2; float yy = y * 1.2;
    float ix = floor(xx); float iy = floor(yy);
    float lx = fr(xx) - 0.5; float ly = fr(yy) - 0.5;
    float r = len(lx, ly); float a = mo_ang(lx, ly);
    float ray = h(floor(a * 40.0), ix * 31.0 + iy, z + floor(fr(p) * 12.0));
    float l = 0.1 + 0.35 * ray * (0.5 + 0.5 * d);
    return max(exp(-r * 18.0), r < l ? exp(-mo_di(a * 40.0) * 8.0) * (1.0 - r / l) * 0.8 : 0.0);""",
    "Bunting" to """
    float yy = y * 0.9; float ly = fr(yy) - 0.5;
    float top = -0.3 + 0.08 * cos(T * x * 0.25) + 0.04 * sin(T * (p + floor(yy) * 0.3));
    float k = (ly - top) / (0.35 + 0.1 * d);
    float lx = fr(x * 2.0) - 0.5;
    if (k >= 0.0 && k <= 1.0 && abs(lx) < 0.42 * (1.0 - k)) {
        float c = floor(x * 2.0);
        return (c - 2.0 * floor(c * 0.5)) < 0.5 ? 0.5 : 1.0;
    }
    return mo_line(abs(ly - top), 0.012) * 0.5;""",
    "Heartbeat" to """
    float beat = 1.0 + 0.15 * pow(max(0.0, sin(T * p * 2.0)), 8.0) * (1.0 + d);
    return mo_heartIn((fitX(fr(x) - 0.5)) / beat, (fitY(fr(y) - 0.5)) / beat, 0.3);""",
    "Lanterns" to """
    float xx = x * 1.2; float yy = y * 1.2 + 3.0 * p;
    float hh = mo_ph(floor(xx), floor(yy), z, 3.0);
    if (hh < 0.35) return 0.0;
    float lx = fr(xx) - 0.5 + 0.08 * sin(T * (p + hh)); float ly = fr(yy) - 0.5;
    return exp(-len(lx * 1.3, ly) * (8.0 - 3.0 * d)) * (0.7 + 0.3 * sn(p * 3.0 + hh * 4.0));""",
)

private val MO_WAVES = mapOf(
    "Sine stack" to "return fr(y * 0.5 + (0.2 + 0.3 * d) * sin(T * (x * 0.4 + p)));",
    "Square wave" to "return sn(y * 1.2 + (0.25 + 0.25 * d) * (fr(x * 0.8 + p) < 0.5 ? 1.0 : -1.0));",
    "Triangle wave" to "return exp(-mo_di(y * 0.8 + (0.5 + 0.5 * d) * mo_tri(x * 0.6 + p)) * 16.0);",
    "Standing wave" to """
    float v = 0.0;
    for (int k = 0; k <= 2; k++) {
        float fk = float(k);
        float yy = y + (fk - 1.0) * 1.1;
        v = max(v, exp(-abs(yy - (0.5 + 0.3 * d) * sin(T * x * 0.5) * cos(T * (p + fk * 0.1))) * 14.0));
    }
    return v;""",
    "Choppy sea" to """
    return cl(sn(y * 1.2 + 0.2 * sin(T * (x * 0.5 + p)) + 0.1 * sin(T * (x * 1.7 - 2.0 * p)) + 0.06 * (1.0 + 2.0 * d) * sin(T * (x * 3.1 + 3.0 * p))) +
        0.2 * (fbm(x * 2.0, y * 2.0, z, 2) - 0.5));""",
    "Wavy grid" to """
    float k = 0.1 + 0.2 * d;
    return max(lineC((x + k * sin(T * (y * 0.5 + p))) * 1.2, 0.05, (y + k * sin(T * (x * 0.5 + p))) * 1.2), lineC((y + k * sin(T * (x * 0.5 + p))) * 1.2, 0.05, (x + k * sin(T * (y * 0.5 + p))) * 1.2));""",
    "Surf" to """
    float crest = sn(y * 0.8 - p + 0.25 * sin(T * x * 0.3));
    return cl(crest * 0.7 + ss(0.85 - 0.2 * d, 1.0, crest) * fbm(x * 3.0, y * 3.0, z, 3) * 2.0);""",
    "Breeze lines" to """
    float yy = y * 2.0;
    float hh = h(floor(yy), 1.0, z);
    float wv = fr(yy + 0.15 * sin(T * (x * 0.4 + p))) - 0.5;
    return exp(-abs(wv) * (20.0 - 10.0 * d)) * ss(0.3, 0.6, sn(x * 0.3 - p * (1.0 + floor(hh * 2.0)) + hh));""",
    "Wave dots" to "return dotIn(x * 2.0, y * 2.0 + 0.5 * sin(T * (x * 0.4 + p)), 0.15 + 0.1 * d);",
    "Ripple pond" to """
    float v = 0.0;
    for (int i = 0; i <= 2; i++) {
        float fi = float(i);
        float r = len(x - (fi - 1.0) * 1.3, y - ((i == 1 ? 1.0 : 0.0) * 0.8 - 0.4));
        v += sin(T * (r * (1.0 + d) - p - fi * 0.33)) * exp(-r * 0.6);
    }
    return 0.5 + v * 0.3;""",
    "Wave weave" to """
    float k = 0.2 + 0.2 * d;
    return (sn(x * 0.6 + k * sin(T * (y * 0.5 + p))) + sn(y * 0.6 + k * sin(T * (x * 0.5 - p)))) * 0.5;""",
)
