package com.subspace.stickerlab.anim

/** The shaders of [BgNew]'s background variations: the same code line by line. */
internal object GpuBgNew {
    const val EXTRA = """
float mdd(float v, float m) { return v - floor(v / m) * m; }
float mxx(float a, float b, float k) { return a + (b - a) * cl(k); }
float dii(float v) { return 0.5 - abs(fr(v) - 0.5); }
float fil(float sd) { return cl(0.5 - sd * 14.0); }
float lin(float dist, float w) { return cl(0.5 + (w - dist) * max(14.0, 0.6 / max(w, 0.012))); }
float nseg(float px, float py, float ax, float ay, float bx, float by) {
    float dx = bx - ax; float dy = by - ay;
    float k = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 0.000001));
    return len(px - ax - dx * k, py - ay - dy * k);
}
float nbox(float x, float y, float bx, float by, float r) {
    float qx = abs(x) - bx + r; float qy = abs(y) - by + r;
    return len(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - r;
}
float nvor(float x, float y, float p, float s, float mode, float mv) {
    float ix = floor(x); float iy = floor(y);
    float f1 = 9.0; float f2 = 9.0; float id = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float cx = ix + float(i); float cy = iy + float(j);
            float h1 = hsh(cx, cy, s); float h2 = hsh(cx, cy, s + 31.0);
            float px = cx + 0.5 + (h1 - 0.5) * 0.5 + mv * sin(T * (p + h1));
            float py = cy + 0.5 + (h2 - 0.5) * 0.5 + mv * cos(T * (p + h2));
            float dd = len(x - px, y - py);
            if (dd < f1) { f2 = f1; f1 = dd; id = hsh(cx, cy, s + 77.0); } else { if (dd < f2) { f2 = dd; } }
        }
    }
    if (mode < 0.5) { return f1; }
    if (mode < 1.5) { return f2 - f1; }
    return id;
}
float nheart(float x, float y) {
    float ax = abs(x);
    if (y + ax > 1.0) { return len(ax - 0.25, y - 0.75) - 0.35355; }
    float m = max(ax + y, 0.0) * 0.5;
    float dd = sqrt(min(ax * ax + (y - 1.0) * (y - 1.0), (ax - m) * (ax - m) + (y - m) * (y - m)));
    if (ax < y) { return -dd; }
    return dd;
}
float step01(float a, float v) { return cl(0.5 + (v - a) * 40.0); }
float rnd(float a, float b, float s) { return hsh(a, b, s); }
"""
    val BODIES: Map<String, String> = mapOf(
        "Layered hills" to """
    float v = 0.04;
    for (int i = 0; i < 7; i++) {
        float f = float(i);
        float k = 0.55 - 0.05 * f;
        float e = -1.25 + f * 0.42 + 0.15 * sin(T * (x * k + f * 0.37 + z * 0.13 + p)) + 0.06 * sin(T * (x * k * 2.0 + f * 0.61 + p));
        e = e + 0.16 * d * abs(fr(x * k * 3.0 + f * 0.29 + p) * 2.0 - 1.0) * (0.5 + 0.5 * sin(f * 2.4));
        if (y > e) { v = mxx(v - 0.13 * exp((e - y) * 1.0), (f + 1.0) / 7.0 + 0.09 * exp((e - y) * 9.0), (y - e) * 40.0); }
        else { v = v + 0.1 * exp((y - e) * 9.0) * (f + 1.0) / 7.0; }
    }
    return v;""",
        "Waveform ridges" to """
    float v = 0.0;
    for (int i = 0; i < 16; i++) {
        float f = float(i);
        float env = exp(-x * x * (2.2 - 1.6 * d));
        float w = 0.5 + 0.25 * sin(T * (x * 0.9 + f * 0.31 + p)) + 0.2 * sin(T * (x * 1.7 - f * 0.23 - p)) + 0.18 * sin(T * (x * 3.1 + f * 0.57 + 2.0 * p)) + 0.1 * sin(T * (x * 5.3 + f * 0.17 - 3.0 * p));
        float e = -1.25 + f * 0.19 - env * max(w, 0.0) * 0.42;
        if (y > e - 0.02) { v = cl(1.4 - abs(y - e) * 32.0); }
    }
    return v;""",
        "Swaying reeds" to """
    float v = 0.12 + 0.3 * sn(x * 0.45 + y * 0.12 + 0.1 * sin(T * p)) * ss(1.6, -1.6, y);
    for (int i = 0; i < 3; i++) {
        float f = float(i);
        float u = x * (2.6 - 0.6 * f) + f * 0.4 + (0.12 + 0.3 * (1.8 - y) * 0.3) * sin(T * (p + y * 0.22 + f * 0.31));
        float id = floor(u); float r = rnd(id, f, z);
        float top = -1.9 + 2.2 * r * (1.0 - d * 0.6);
        float w = (0.1 + 0.1 * r) * ss(top, top + 1.4, y) + 0.05 * sn(y * 2.0 + r * 7.0) * ss(top, top + 0.8, y);
        float lx = fr(u) - 0.5 + (r - 0.5) * 0.4;
        float on = lin(abs(lx), w - 0.03) * ss(top, top + 0.1, y);
        v = mxx(v, 0.3 + 0.2 * f + 0.25 * r - 0.9 * lx * 0.5, on);
    }
    return v;""",
        "Birch trunks" to """
    float v = 0.25 + 0.2 * sn(x * 0.3 + y * 0.1);
    for (int i = 0; i < 3; i++) {
        float f = float(i); float n = 1.0 + f;
        float u = x * (2.0 - 0.45 * f) + n * p + f * 0.35;
        float id = mdd(floor(u), n) + f * 7.0; float r = rnd(id, f, z);
        float lx = fr(u) - 0.5 + (r - 0.5) * 0.3 + 0.02 * sin(y * 3.0 + r * 9.0);
        float w = 0.13 + 0.05 * f;
        float bark = 0.95 - 0.35 * cl(lx / w) - 0.2 * (2.0 - f) * 0.5;
        float my = y * (4.0 + 3.0 * d); float row = floor(my); float q = rnd(id, row, z + 3.0);
        float mark = lin(abs(fr(my) - 0.5), 0.12) * lin(abs(lx - (rnd(id, row, z + 5.0) - 0.5) * w * 2.0), w * 0.7 * q);
        if (q > 0.45) { bark = mxx(bark, 0.0, mark); }
        v = mxx(v, bark, lin(abs(lx), w));
    }
    return v;""",
        "Field rows" to """
    float hz = -0.55 + 0.05 * sin(T * x * 0.2);
    if (y < hz) { return 0.72 + 0.28 * ss(hz, hz - 1.0, y); }
    float q = 1.0 / (y - hz + 0.06);
    float u = x * q * (0.7 + 0.6 * d);
    float row = sn(u);
    float tuft = sn(q * 1.4 + 2.0 * p + rnd(floor(u + 0.25), 1.0, z)) * sn(q * 3.7 + 4.0 * p + 0.3);
    float v = 0.08 + 0.5 * row * (0.65 + 0.35 * tuft) + 0.1 * vnoise(u * 9.0, q * 5.0, z) * row;
    return mxx(v, 0.72, ss(3.0, 14.0, q));""",
        "Flower meadow" to """
    float wind = 0.12 * sin(T * (p + x * 0.25 + y * 0.1));
    float v = 0.12 + 0.3 * vnoise(x * 11.0 + wind * 6.0, y * 3.0, z) + 0.12 * sn(x * 0.4 + y * 0.2 + p);
    for (int i = 0; i < 2; i++) {
        float f = float(i);
        float gx = (x + wind) * (2.3 - 0.8 * f) + f * 0.5; float gy = y * (2.3 - 0.8 * f) + f * 0.3;
        float r = rnd(floor(gx), floor(gy), z + f);
        float lx = fr(gx) - 0.5 + (r - 0.5) * 0.4; float ly = fr(gy) - 0.5 + (rnd(floor(gx), floor(gy), z + 9.0 + f) - 0.5) * 0.4;
        float dd = dotAt(lx, ly, 0.13 + 0.12 * d);
        float on = lin(dd, 0.13 + 0.12 * d) * ss(0.25, 0.3, r);
        v = mxx(v, 0.86 + 0.14 * r - 0.86 * lin(len(lx, ly), 0.05), on);
    }
    return v;""",
        "Tide pool" to """
    float wob = 0.03 * sin(T * (p + x + y));
    float e = nvor(x * 0.8, y * 0.8, 0.0, z, 1.0, 0.0); float id = nvor(x * 0.8, y * 0.8, 0.0, z, 2.0, 0.0);
    float ca = 1.0 - nvor(x * 2.2 + wob, y * 2.2, p, z + 5.0, 0.0, 0.3);
    float water = 0.42 + 0.55 * cl(ca) * cl(ca) * cl(ca) * (0.6 + 0.8 * d);
    float rock = 0.02 + 0.3 * vnoise(x * 5.0, y * 5.0, z) * cl(e * 3.0);
    float isRock = ss(0.5, 0.52, id) * ss(0.06, 0.14, e);
    float v = mxx(water, rock, isRock);
    for (int i = 0; i < 4; i++) {
        float f = float(i); float a = T * (p + f * 0.27);
        float fx = 1.1 * sin(a) + 0.5 * sin(f * 3.0); float fy = 0.8 * sin(2.0 * a + f) + 0.4 * cos(f * 2.0);
        v = mxx(v, 1.0, lin(len((x - fx) * 0.6, y - fy), 0.04) * (1.0 - isRock));
    }
    return v;""",
        "Beach foam" to """
    float e = 0.1 + 0.4 * sin(T * p) + 0.1 * sin(T * (x * 0.4 + 0.2)) + 0.05 * sin(T * (x * 1.1 + p));
    float lace = vnoise(x * 7.0, y * 7.0, z);
    float v = 0.03 + 0.05 * vnoise(x * 20.0, y * 20.0, z) + 0.12 * ss(0.75, 0.0, y - e);
    float gx = x * 0.9; float gy = y * 0.9; float r = rnd(floor(gx), floor(gy), z);
    float lx = fr(gx) - 0.5 + (r - 0.5) * 0.4; float ly = fr(gy) - 0.5;
    if (r > 0.5) { v = mxx(v, 0.3 - 0.2 * lin(abs(len(lx, ly) - 0.06), 0.02), lin(len(lx, ly), 0.13)); }
    if (y < e) { v = 0.62 - 0.12 * cl(e - y) + 0.08 * sn(y * 2.0 + 0.2 * sin(T * (x * 0.6)) + p); }
    float foam = max(lin(abs(y - e), 0.05 + 0.08 * lace), lin(abs(y - e + 0.4 + 0.05 * sin(T * x * 0.8)), 0.09 * lace * (0.5 + d)));
    return mxx(v, 1.0, foam);""",
        "Moonlit snow" to """
    float dr = fbm(x * 0.5, y * 1.2, z, 3);
    float sh = flow(x * 0.45, y * 0.7, p, 1.0, 0.0, z + 9.0, 3);
    float v = 0.35 + 0.45 * dr - 0.32 * ss(0.42, 0.62, sh);
    float gx = x * 6.0; float gy = y * 6.0; float r = rnd(floor(gx), floor(gy), z);
    float r2 = rnd(floor(gx), floor(gy), z + 3.0);
    if (r > 0.9 - 0.4 * d) { v = v + exp(-len(fr(gx) - 0.2 - 0.6 * r2, fr(gy) - 0.2 - 0.6 * fr(r2 * 9.0)) * (10.0 + 14.0 * fr(r * 31.0))) * sn(2.0 * p + r * 17.0) * 1.2; }
    return v;""",
        "Glowing jellies" to """
    float v = 0.16 + 0.12 * sn(y * 0.2 + 0.3);
    for (int i = 0; i < 2; i++) {
        float f = float(i);
        float gx = x * (0.75 + 0.45 * f) + 0.5 * f; float gy = y * (0.55 + 0.3 * f) + 2.0 * p + 0.5 * mdd(floor(gx), 2.0) + 0.2 * rnd(floor(gx), 3.0, z);
        float r = rnd(floor(gx), mdd(floor(gy), 2.0), z + f);
        float pu = 0.5 + 0.5 * sin(T * (2.0 * p + r));
        float lx = fr(gx) - 0.5 + (r - 0.5) * 0.3 + 0.03 * sin(T * (p + r)); float ly = fr(gy) - 0.35;
        float bw = 0.21 + 0.05 * pu; float bh = 0.19 - 0.04 * pu;
        float bell = len(lx / bw, ly / bh);
        if (ly < 0.03) { v = max(v, (1.0 - 0.45 * f) * (0.55 + 0.4 * bell * bell) * lin(bell, 1.0) + 0.4 * exp(-max(bell - 1.0, 0.0) * 3.0)); }
        float ten = 0.0;
        for (int k = 0; k < 4; k++) { ten = max(ten, lin(abs(lx - (float(k) - 1.5) * bw * 0.45 - 0.035 * sin(T * (ly * 2.5 - 2.0 * p + float(k) * 0.2))), 0.014)); }
        if (ly > 0.0) { v = max(v, ten * cl(1.15 - ly / (0.3 + 0.25 * d)) * (0.9 - 0.35 * f)); }
    }
    float sx = x * 4.0; float sy = y * 4.0 + 1.0 * p; float q = rnd(floor(sx), mdd(floor(sy), 1.0) + 40.0, z);
    return max(v, 0.7 * exp(-len(fr(sx) - 0.2 - 0.6 * q, fr(sy) - 0.5) * 16.0) * sn(p + q));""",
        "Storm billows" to """
    float a = flow(x * 0.7, y * 0.7, p, 0.0, 1.0, z, 4);
    float b = flow(x * 1.6 + a * 1.5, y * 1.6, p, 0.0, 1.0, z + 7.0, 3);
    float puff = 1.0 - abs(b * 2.0 - 1.0);
    float v = 0.02 + 0.62 * a * (0.5 + 0.7 * puff) + 0.12 * ss(1.6, -1.6, y);
    float st = floor(fr(p) * 12.0); float on = ss(0.6, 0.62, rnd(st, 3.0, z)) * cl(d * 3.0);
    float pth = abs(x - (rnd(st, 5.0, z) - 0.5) * 2.4 - 0.5 * (vnoise(y * 2.5, st, z) - 0.5) - 0.2 * (vnoise(y * 8.0, st, z + 2.0) - 0.5));
    return v + on * (lin(pth, 0.012) + 0.35 * exp(-pth * 4.0));""",
        "Palm leaves" to """
    float v = 0.05 + 0.1 * sn(x * 0.5 + y * 0.4);
    for (int i = 0; i < 4; i++) {
        float f = float(i);
        float gx = x * 0.8 + f * 0.53; float gy = y * 0.8 + f * 0.37;
        float r = rnd(floor(gx), floor(gy), z + f);
        float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5;
        float a0 = r * T + 0.12 * sin(T * (p + r));
        float ca = cos(a0); float sa = sin(a0);
        float ux = lx * ca + ly * sa + 0.18; float uy = ly * ca - lx * sa;
        float a = ang(ux, uy) - 0.5; float rr = len(ux, uy);
        float fing = abs(sin(a * T * (6.0 + 5.0 * d) + 1.5708));
        float rim = 0.62 * (0.45 + 0.55 * sqrt(fing)) * ss(0.42, 0.3, abs(a));
        float on = lin(rr, rim) * step01(0.02, rim);
        v = mxx(v, 0.22 + 0.13 * f + 0.4 * rr * fing + 0.12 * sn(x * 0.3 - p), on * step01(rr, 0.49));
    }
    return v;""",
        "Sushi conveyor" to """
    float gy = y * 1.05; float row = floor(gy); float way = 1.0 - 2.0 * mdd(row, 2.0);
    float gx = x * 1.05 + way * 2.0 * p; float id = rnd(mdd(floor(gx), 2.0), row, z);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5;
    float v = 0.03 + 0.08 * lin(dii(gx * 4.0), 0.06);
    v = mxx(v, 0.18, lin(abs(abs(ly) - 0.49), 0.015));
    float dd = len(lx, ly);
    v = mxx(v, 0.86, lin(dd, 0.41)); v = mxx(v, 0.55 + 0.25 * id, lin(abs(dd - 0.37), 0.015)); v = mxx(v, 0.95, lin(dd, 0.3));
    if (id < 0.5) {
        v = mxx(v, 0.8, fil(nbox(lx, ly + 0.02, 0.23, 0.11, 0.06)));
        v = mxx(v, 0.5 + 0.3 * lin(dii(lx * 9.0 + ly * 4.0), 0.12), fil(nbox(lx, ly - 0.03, 0.25, 0.09, 0.07)));
    } else {
        for (int i = 0; i < 2; i++) {
            float ex = lx - 0.13 + 0.26 * float(i); float q = len(ex, ly);
            v = mxx(v, 0.0, lin(q, 0.13)); v = mxx(v, 1.0, lin(q, 0.1)); v = mxx(v, 0.5, lin(q, 0.04 + 0.03 * d));
        }
    }
    return v;""",
        "Wrapped sweets" to """
    float gx = x * 1.15; float col = floor(gx); float gy = y * 1.15 - 2.0 * p + 0.5 * mdd(col, 2.0);
    float r = rnd(col, mdd(floor(gy), 2.0), z);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5;
    float a = r * T + 0.35 * sin(T * (p + r)); float ca = cos(a); float sa = sin(a);
    float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa;
    float v = 0.0; float ax = abs(ux);
    float wing = min(lin(abs(uy), (ax - 0.15) * 0.75), lin(ax, 0.39 + 0.02 * sin(uy * 60.0)));
    v = mxx(v, 0.45 + 0.35 * sn(uy * 14.0), wing * step01(0.15, ax));
    float dd = len(ux, uy);
    float body = 0.5 + 0.5 * lin(dii((ux + uy) * (3.0 + 4.0 * d) + r), 0.24);
    return mxx(v, mxx(body, 0.12, lin(len(ux + 0.07, uy + 0.08), 0.035)), lin(dd, 0.2));""",
        "Taco confetti" to """
    float gx = x * 1.0; float col = floor(gx); float gy = y * 1.0 - 2.0 * p + 0.5 * mdd(col, 2.0);
    float r = rnd(col, mdd(floor(gy), 2.0), z);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5;
    float a = (r - 0.5) * 1.6 + 0.4 * sin(T * (p + r)); float ca = cos(a); float sa = sin(a);
    float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa + 0.12;
    float v = 0.0;
    float cx = x * 5.0; float cy = y * 5.0 - 5.0 * p; float q = rnd(floor(cx), mdd(floor(cy), 5.0), z + 4.0);
    if (q > 0.86 - 0.2 * d) { v = mxx(v, 0.5 + 0.5 * fr(q * 40.0), fil(nbox(fr(cx) - 0.5, fr(cy) - 0.5, 0.18, 0.18, 0.05))); }
    float rr = len(ux, uy); float up = step01(-0.02, uy);
    float frill = lin(rr, 0.33 + 0.03 * sin(ang(ux, uy) * T * 14.0));
    v = mxx(v, 0.95, frill * up);
    float shell = lin(len(ux, uy - 0.03), 0.3) * step01(0.0, uy);
    return mxx(v, 0.45 + 0.13 * vnoise(ux * 30.0, uy * 30.0, z), shell);""",
        "Dumpling baskets" to """
    float gy = y * 0.95; float row = floor(gy); float gx = x * 0.95 + 0.5 * mdd(row, 2.0);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5; float r = rnd(floor(gx), row, z);
    float dd = len(lx, ly);
    float v = 0.06 + 0.1 * lin(dii(y * 3.0), 0.04);
    v = mxx(v, 0.42 + 0.14 * sn(ang(lx, ly) * 24.0), lin(dd, 0.47)); v = mxx(v, 0.2, lin(abs(dd - 0.4), 0.012));
    v = mxx(v, 0.34 + 0.12 * lin(dii(lx * 14.0), 0.2), lin(dd, 0.385));
    for (int i = 0; i < 3; i++) {
        float a = T * (float(i) / 3.0 + r); float ux = lx - 0.19 * cos(a); float uy = ly - 0.19 * sin(a); float q = len(ux, uy);
        float fold = 0.88 + 0.12 * sn(ang(ux, uy) * 9.0 + q * 3.0) - 0.3 * lin(q, 0.03);
        v = mxx(v, fold, lin(q, 0.15));
    }
    return mxx(v, 1.0, (0.2 + 0.5 * d) * ss(0.5, 0.75, flow(x * 1.1, y * 1.1, p, 0.0, 2.0, z, 3)));""",
        "Popcorn" to """
    float v = 0.08 * lin(dii(x * 1.5), 0.24) * 2.0;
    for (int i = 0; i < 2; i++) {
        float f = float(i);
        float gx = x * (1.7 - 0.5 * f) + 0.4 * f; float col = floor(gx);
        float q0 = rnd(col, f, z); float gy = y * (1.3 - 0.4 * f) + 2.0 * p + q0;
        float r = rnd(col, mdd(floor(gy), 2.0), z + 3.0 + f);
        float lx = fr(gx) - 0.5 + 0.06 * sin(T * (p + r)); float ly = fr(gy) - 0.5 + 0.1 * abs(sin(T * (p + r)));
        float a = r * T + T * p; float ca = cos(a); float sa = sin(a); float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa;
        float s = 0.7 + 0.5 * d;
        float dd = min(min(len(ux - 0.11 * s, uy) - 0.12 * s, len(ux + 0.1 * s, uy + 0.05 * s) - 0.13 * s), min(len(ux, uy - 0.11 * s) - 0.11 * s, len(ux + 0.02, uy + 0.13 * s) - 0.1 * s));
        float shade = 0.97 - 0.3 * lin(len(ux, uy), 0.045) - 0.22 * ss(-0.05, 0.0, dd);
        v = mxx(v, shade, fil(dd));
    }
    return v;""",
        "Pancake flip" to """
    float gy = y * 1.0; float row = floor(gy); float gx = x * 1.0 + 0.5 * mdd(row, 2.0);
    float r = rnd(floor(gx), row, z); float q = fr(p + r);
    float fl = ss(0.3, 0.7, q); float co = cos(T * 0.5 * fl * 2.0); float up = sin(T * 0.5 * fl);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.45 + 0.16 * up;
    float sq = max(abs(co), 0.12); float th = 0.05;
    float v = 0.03 + 0.1 * lin(len(lx, (fr(gy) - 0.75) * 3.0), 0.3 - 0.1 * up);
    float edge = lin(len(lx, (ly - th) / sq), 0.33); float face = len(lx, ly / sq);
    v = mxx(v, 0.42, edge);
    float top = 0.72 + 0.12 * vnoise(lx * 14.0 + r * 30.0, ly * 14.0, z) - 0.2 * ss(0.24, 0.33, face);
    v = mxx(v, top, lin(face, 0.33));
    if (co > 0.0) { v = mxx(v, 1.0, fil(nbox(lx, ly / sq, 0.05 + 0.06 * d, 0.05 + 0.06 * d, 0.02))); }
    return v;""",
        "Latte art" to """
    float wob = 0.04 * sin(T * (p + y * 0.5));
    float hd = nheart((x + wob) * 0.62, -y * 0.62 + 0.5);
    float ringy = sn(hd * (2.5 + 3.0 * d) + 0.25 - p);
    float v = mxx(0.42, 1.0, ss(0.42, 0.58, ringy) * ss(0.75, 0.45, hd));
    float dd = len(x, y);
    v = v - 0.25 * ss(1.2, 1.55, dd);
    v = mxx(v, 1.0, lin(abs(dd - 1.62), 0.07)); 
    if (dd > 1.7) { v = 0.12 + 0.12 * vnoise(x * 1.5, y * 12.0, z); }
    return v;""",
        "Macaroni" to """
    float v = 0.02;
    for (int i = 0; i < 2; i++) {
        float f = float(i);
        float gx = x * 1.25 + 0.5 * f; float col = floor(gx); float gy = y * 1.25 - 2.0 * p + 0.5 * f + 0.3 * mdd(col, 2.0);
        float r = rnd(col, mdd(floor(gy), 2.0), z + f); float a = T * (r + p);
        float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5; float ca = cos(a); float sa = sin(a);
        float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa + 0.1;
        float w = 0.06 + 0.04 * d; float ring = abs(len(ux, uy) - 0.2);
        float dd = ring;
        if (uy < 0.0) { dd = len(abs(ux) - 0.2, uy); }
        float hole = lin(len(ux - 0.2, uy * 2.0), w * 0.5);
        v = mxx(v, mxx(0.55 + 0.45 * cl(1.0 - ring / w), 0.35, hole), lin(dd, w));
    }
    return v;""",
        "Pretzels" to """
    float gy = y * 0.95; float row = floor(gy); float gx = x * 0.95 + 0.5 * mdd(row, 2.0);
    float r = rnd(floor(gx), row, z); float a = 0.25 * sin(T * (p + r)) + (r - 0.5) * 0.6;
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5; float ca = cos(a); float sa = sin(a);
    float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa;
    float ax = abs(ux); float w = 0.022 + 0.026 * d;
    float dd = abs(len((ax - 0.19) * 0.9, uy + 0.06) - 0.17);
    if (ax < 0.1) { if (uy < 0.02) { dd = 9.0; } }
    dd = min(dd, nseg(ax, uy, 0.0, -0.02, 0.12, -0.17));
    dd = min(dd, nseg(ux, uy, 0.0, 0.02, 0.25, 0.27));
    dd = min(dd, nseg(ux, uy, 0.0, 0.02, -0.25, 0.27));
    if (uy > 0.0) { dd = min(dd, abs(len(ux * 0.62, uy) - 0.21)); }
    float v = 0.02 + 0.1 * vnoise(x * 9.0, y * 2.0, z);
    v = mxx(v, 0.42 + 0.2 * cl(1.0 - dd / w), lin(dd, w));
    float sx = ux * 22.0; float sy = uy * 22.0; float q = rnd(floor(sx), floor(sy), z + r * 50.0);
    if (q > 0.72) { v = mxx(v, 1.0, lin(dd, w * 0.7) * lin(len(fr(sx) - 0.5, fr(sy) - 0.5), 0.26)); }
    return v;""",
        "Jar shelf" to """
    float gx = x * 1.35; float gy = y * 0.95; float r = rnd(floor(gx), floor(gy), z);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5;
    float v = 0.03 + 0.07 * vnoise(x * 2.0, y * 14.0, z);
    v = mxx(v, 0.22 + 0.08 * vnoise(x * 3.0, y * 24.0, z), lin(abs(ly - 0.44), 0.05));
    float jar = nbox(lx, ly - 0.09, 0.34, 0.29, 0.1);
    float level = -0.1 + 0.12 * r + 0.02 * sin(T * (p + r + lx * 1.5));
    float juice = 0.36 + 0.42 * r + 0.12 * sn(ly * 1.2 + lx - p);
    float gz = lx * 9.0; float gb = ly * 9.0 + 3.0 * p; float q = rnd(floor(gz), mdd(floor(gb), 3.0), z + 9.0 * r);
    if (q > 0.6) { juice = mxx(juice, juice + 0.2, lin(len(fr(gz) - 0.5, fr(gb) - 0.5), 0.1 + 0.25 * d * (q - 0.6))); }
    float inn = juice;
    if (ly < level) { inn = 0.18; }
    v = mxx(v, inn, fil(jar));
    v = mxx(v, 0.85, lin(abs(jar), 0.008));
    v = mxx(v, 1.0, fil(nbox(lx + 0.22, ly - 0.08, 0.025, 0.16, 0.025)) * 0.8);
    return mxx(v, 0.65 + 0.2 * lin(dii(lx * 16.0), 0.2), fil(nbox(lx, ly + 0.27, 0.29, 0.07, 0.03)));""",
        "Yarn tangle" to """
    float v = 0.06;
    for (int i = 0; i < 9; i++) {
        float f = float(i); float a = f * 1.03 + 0.4; float ca = cos(a); float sa = sin(a);
        float u = x * ca + y * sa; float w = y * ca - x * sa;
        float c = u * 1.1 + f * 0.37 + (0.1 + 0.16 * d) * sin(T * (w * 0.4 + f * 0.3 + p));
        float s = fr(c) - 0.5; float th = 0.075;
        float ply = 0.75 + 0.25 * sn(w * 7.0 + s * 9.0);
        v = v - 0.12 * exp(-max(abs(s) - th, 0.0) * 30.0) * v;
        v = mxx(v, (0.25 + 0.72 * fr(f * 0.382)) * ply * (1.0 - 0.4 * abs(s) / th), lin(abs(s), th));
    }
    return v;""",
        "Sewing buttons" to """
    float v = 0.02 + 0.08 * vnoise(x * 4.0, y * 4.0, z);
    for (int i = 0; i < 2; i++) {
        float f = float(i); float gx = x * 1.3 + 0.5 * f; float gy = y * 1.3 + 0.5 * f; float r = rnd(floor(gx), floor(gy), z + f);
        float a = r * T + 0.3 * sin(T * (2.0 * p + r)); float jx = 0.02 * sin(T * (3.0 * p + r)); float ca = cos(a); float sa = sin(a);
        float lx = fr(gx) - 0.5 + jx; float ly = fr(gy) - 0.5; float ux = lx * ca + ly * sa; float uy = ly * ca - lx * sa;
        float rr = 0.3 + 0.14 * d * r; float dd = len(lx, ly);
        v = v * (1.0 - 0.6 * exp(-max(dd - rr, 0.0) * 16.0));
        float base = 0.3 + 0.62 * r; float face = base - 0.16 * lin(abs(dd - rr * 0.72), 0.018) + 0.14 * cl(-(lx + ly) * 2.5);
        face = mxx(face, 0.0, lin(len(abs(ux) - 0.075, abs(uy) - 0.075), 0.035));
        v = mxx(v, face, lin(dd, rr));
    }
    return v;""",
        "Stitched flowers" to """
    float v = 0.03 + 0.04 * sn(x * 14.0) + 0.04 * sn(y * 14.0);
    float gx = x * 0.9; float gy = y * 0.9; float r = rnd(floor(gx), floor(gy), z);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.44;
    float stem = abs(lx - 0.05 * sin(ly * 7.0 + r * 6.0));
    if (ly > 0.0) { v = mxx(v, 0.95, lin(stem, 0.016) * lin(dii(ly * 9.0), 0.38)); }
    v = mxx(v, 0.85 + 0.15 * sn((lx + ly) * 16.0), lin(len((abs(lx) - 0.1) * 0.8 - (ly - 0.3) * 0.5, (ly - 0.3) + (abs(lx) - 0.1) * 0.6), 0.045));
    float grow = 0.78 + 0.22 * sin(T * (p + r)); float a = ang(lx, ly); float rr = len(lx, ly);
    float pet = grow * (0.14 + 0.13 * abs(cos(a * T * 2.5 + r * 6.0))) * (0.8 + 0.5 * d);
    v = mxx(v, 0.4 + 0.22 * sn(a * 40.0) + 0.1 * r, lin(rr, pet));
    return mxx(v, 0.12 + 0.2 * sn(lx * 22.0) * sn(ly * 22.0), lin(rr, 0.055));""",
        "Quilled paper" to """
    float v = 0.04;
    for (int i = 0; i < 2; i++) {
        float f = float(i); float gx = x * 1.05 + 0.5 * f; float gy = y * 1.05 + 0.5 * f; float r = rnd(floor(gx), floor(gy), z + f);
        float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5; float a = ang(lx, ly); float rr = len(lx, ly);
        float rim = 0.36 + 0.1 * r * cos(a * T * floor(3.0 + 3.0 * r)) * 1.2;
        float turn = p; if (r > 0.5) { turn = -p; }
        float coil = fr(rr * (9.0 + 9.0 * d) - a + turn);
        float strip = lin(abs(coil - 0.5), 0.2);
        v = v + 0.12 * exp(-max(rr - rim, 0.0) * 18.0);
        v = mxx(v, mxx(0.12, 0.42 + 0.56 * fr(r * 7.0), strip), lin(rr, rim));
        v = mxx(v, 0.42 + 0.56 * fr(r * 7.0), lin(abs(rr - rim), 0.018));
    }
    return v;""",
        "Server racks" to """
    float gx = x * 1.1; float gy = y * 5.0; float col = floor(gx); float row = floor(gy);
    float lx = fr(gx) - 0.5; float ly = fr(gy) - 0.5; float r = rnd(col, row, z);
    if (abs(lx) > 0.45) { return 0.0; }
    float v = 0.1 + 0.07 * r - 0.1 * lin(abs(abs(ly) - 0.47), 0.03);
    if (lx < 0.02) { v = v - 0.07 * lin(dii(lx * 22.0), 0.2) * lin(abs(ly), 0.28); }
    float sx = lx * 16.0; float led = floor(sx); float st = floor(fr(p) * 12.0);
    float b = rnd(col * 31.0 + led, row, z + st + 1.0); float w = rnd(col * 31.0 + led, row, z + 90.0);
    if (lx > 0.06) { if (lx < 0.42) {
        float dd = len(fr(sx) - 0.5, ly * 3.1);
        float on = step01(0.62 - 0.4 * d, b);
        v = v + (0.45 + 0.6 * w) * on * (lin(dd, 0.3) + 0.5 * exp(-dd * 1.8));
    } }
    return v;""",
        "Satellite orbits" to """
    float dd = len(x, y); float v = 0.12;
    if (dd < 0.75) {
        float zz = sqrt(0.5625 - dd * dd); float lat = y / 0.75; float lon = ang(zz, x);
        v = 0.35 + 0.12 * cl(-(x + y)) + 0.35 * lin(dii(lat * 3.0), 0.06) + 0.35 * lin(dii(lon * 12.0 + p), 0.07);
        v = v + 0.25 * step01(0.55, vnoise(lon * 8.0 + 20.0, lat * 3.0, z));
    }
    v = max(v, 0.7 * lin(abs(dd - 0.75), 0.012) + 0.45 * exp(-abs(dd - 0.75) * 9.0));
    for (int i = 0; i < 4; i++) {
        float f = float(i); float a = f * 0.8 + 0.3 + z; float ca = cos(a); float sa = sin(a);
        float ux = x * ca + y * sa; float uy = (y * ca - x * sa) / (0.32 + 0.12 * f); float rr = 1.0 + 0.2 * f; float t0 = ang(ux, uy);
        float hid = 1.0; if (uy < 0.0) { if (dd < 0.75) { hid = 0.0; } }
        float dash = step01(0.45, fr(t0 * (24.0 + 24.0 * d)));
        v = max(v, 0.62 * dash * hid * lin(abs(len(ux, uy) - rr) * 0.5, 0.01));
        float way = 1.0; if (mdd(f, 2.0) > 0.5) { way = -1.0; }
        float b = T * (way * (1.0 + mdd(f, 3.0)) * p + f * 0.21); float sx = rr * cos(b); float sy = rr * sin(b) * (0.32 + 0.12 * f);
        float qx = x - (sx * ca - sy * sa); float qy = y - (sx * sa + sy * ca); float front = 1.0; if (sin(b) < 0.0) { if (len(x, y) < 0.75) { front = 0.0; } }
        v = max(v, front * (exp(-len(qx, qy) * 14.0) + lin(len(qx, qy), 0.035)));
    }
    return v;""",
        "Neural net" to """
    float gx = x * 1.2 + 0.5; float col = floor(gx); float lx = fr(gx); float gy = y * 1.5;
    float v = 0.1;
    for (int j = -1; j <= 1; j++) {
        for (int k = -2; k <= 2; k++) {
            float a = floor(gy) + 0.5 + float(k); float b = a + float(j);
            float w = rnd(col * 7.0 + float(j), a, z); float off = 0.16 * sin(col * 2.0); float off2 = 0.16 * sin((col + 1.0) * 2.0);
            float dist = nseg(lx, gy, 0.0, a + off, 1.0, b + off2);
            float wave = fr(col * 0.25 + lx * 0.25 - p + 0.3 * step01(0.6, w));
            v = max(v, (0.35 + 0.2 * w) * lin(dist, 0.012 + 0.01 * d) + 0.95 * exp(-wave * 14.0) * exp(-dist * 34.0) * step01(0.35, w));
        }
    }
    for (int i = 0; i < 2; i++) {
        float c = col + float(i); float ny = gy - 0.16 * sin(c * 2.0); float id = rnd(c, floor(ny), z + 5.0);
        float dd = len((lx - float(i)) * 1.25, fr(ny) - 0.5); float hot = exp(-fr(c * 0.25 - p) * 6.0);
        v = mxx(v, 0.55 + 0.45 * hot + 0.1 * id, lin(dd, 0.1 + 0.03 * hot)); v = max(v, (0.35 + 0.55 * hot) * exp(-max(dd - 0.1, 0.0) * 9.0));
    }
    return v;""",
        "DNA ladders" to """
    float gx = x * 0.75 + 0.5; float col = floor(gx); float lx = (fr(gx) - 0.5) / 0.75; float way = 1.0 - 2.0 * mdd(col, 2.0);
    float a = T * (y * 0.42 + way * p + rnd(col, 1.0, z)); float s = 0.36 * sin(a); float c = cos(a);
    float v = 0.04 + 0.05 * sn(y * 0.3 + x * 0.2);
    float gy = y * (4.0 + 3.0 * d); float ry = dii(gy) / (4.0 + 3.0 * d); float id = rnd(col, floor(gy + 0.5), z);
    float e = abs(s);
    if (abs(lx) < e) { float hue = 0.45 + 0.25 * id; if (lx * s > 0.0) { hue = 0.9 - 0.2 * id; } v = mxx(v, hue, lin(ry, 0.02)); }
    float w = 0.05; float b1 = 0.5 + 0.12 * c; float b2 = 0.95 - 0.12 * c;
    float l1 = lin(abs(lx - s) * 0.8, w); float l2 = lin(abs(lx + s) * 0.8, w);
    float h1 = b1 + 0.2 * cl(1.0 - abs(lx - s + 0.02) * 30.0); float h2 = b2 - 0.2 * cl(1.0 - abs(lx + s + 0.02) * 30.0);
    if (c > 0.0) { v = mxx(mxx(v, h2, l2), h1, l1); } else { v = mxx(mxx(v, h1, l1), h2, l2); }
    return v;""",
        "Molecules" to """
    float gx = x * 1.25; float gy = y * 1.25; float ix = floor(gx); float iy = floor(gy); float v = 0.05 + 0.04 * sn(x * 0.3 + y * 0.3);
    for (int pass = 0; pass < 2; pass++) {
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                float cx = ix + float(i); float cy = iy + float(j); float r = rnd(cx, cy, z);
                float ax = cx + 0.5 + 0.24 * sin(T * (p + r)); float ay = cy + 0.5 + 0.24 * cos(T * (p + r * 3.0));
                if (pass == 0) {
                    float r1 = rnd(cx + 1.0, cy, z); float bx = cx + 1.5 + 0.24 * sin(T * (p + r1)); float by = cy + 0.5 + 0.24 * cos(T * (p + r1 * 3.0));
                    float r2 = rnd(cx, cy + 1.0, z); float ex = cx + 0.5 + 0.24 * sin(T * (p + r2)); float ey = cy + 1.5 + 0.24 * cos(T * (p + r2 * 3.0));
                    if (r > 0.4) { float q = nseg(gx, gy, ax, ay, bx, by); v = mxx(v, 0.3 - q * 2.0, lin(q, 0.04)); }
                    if (r < 0.65) { float q = nseg(gx, gy, ax, ay, ex, ey); v = mxx(v, 0.3 - q * 2.0, lin(q, 0.04)); }
                } else {
                    float rr = 0.13 + 0.14 * d * fr(r * 9.0) + 0.04; float dd = len(gx - ax, gy - ay);
                    v = mxx(v, 0.4 + 0.45 * fr(r * 5.0) + 0.3 * exp(-len(gx - ax + rr * 0.35, gy - ay + rr * 0.35) * 14.0) - 0.25 * cl(dd / rr) * cl(dd / rr), lin(dd, rr));
                }
            }
        }
    }
    return v;""",
        "Petri dish" to """
    float dd = len(x, y); float v = 0.05 + 0.03 * vnoise(x * 6.0, y * 6.0, z);
    for (int i = 0; i < 2; i++) {
        float f = float(i); float gx = x * (1.1 + 0.9 * f) + 0.37 * f; float gy = y * (1.1 + 0.9 * f); float r = rnd(floor(gx), floor(gy), z + f);
        float lx = fr(gx) - 0.5 + (r - 0.5) * 0.3; float ly = fr(gy) - 0.5; float a = ang(lx, ly);
        float rr = (0.12 + 0.3 * r) * (0.7 + 0.3 * sin(T * (p + r))) + 0.02 * d * sin(a * T * 9.0 + r * 9.0); float q = len(lx, ly);
        float tone = 0.35 + 0.6 * fr(r * 13.0);
        v = mxx(v, tone - 0.18 * sn(q * (5.0 + 12.0 * d)) + 0.12 * ss(rr * 0.6, rr, q), lin(q, rr) * 0.88);
    }
    if (dd > 1.55) { v = 0.0; }
    return max(v, 0.0) + 0.5 * lin(abs(dd - 1.55), 0.03) + 0.12 * lin(abs(dd - 1.47), 0.012);""",
        "Alien glyphs" to """
    float gx = x * 1.7; float gy = y * 1.7; float cx = floor(gx); float cy = floor(gy); float r = rnd(cx, cy, z);
    float lx = (fr(gx) - 0.5) * 1.35; float ly = (fr(gy) - 0.5) * 1.35;
    float lit = 0.45 + 0.55 * exp(-fr(cx * 0.125 + cy * 0.25 - p + 0.2 * r) * (6.0 - 3.0 * d));
    float v = 0.12 + 0.05 * vnoise(x * 5.0, y * 5.0, z);
    float ax = abs(lx); float on = 0.0;
    for (int i = 0; i < 4; i++) {
        float f = float(i); float a = rnd(cx + f * 11.0, cy, z + 1.0); float b = rnd(cx, cy + f * 11.0, z + 2.0);
        float y0 = floor(a * 5.0) * 0.2 - 0.4; float y1 = floor(b * 5.0) * 0.2 - 0.4;
        float x0 = floor(fr(a * 7.0) * 3.0) * 0.18; float x1 = floor(fr(b * 7.0) * 3.0) * 0.18;
        on = max(on, lin(nseg(ax, ly, x0, y0, x1, y1), 0.028));
    }
    on = max(on, lin(abs(len(ax - 0.36 * fr(r * 3.0), ly - 0.4 + 0.8 * fr(r * 5.0)) - 0.07), 0.022));
    if (max(ax, abs(ly)) > 0.52) { on = 0.0; }
    return max(v, on * lit) + 0.12 * lit * exp(-len(lx, ly) * 3.0);""",
        "Terrazzo" to """
    float wx = x * 1.5 + 0.35 * vnoise(x * 2.0, y * 2.0, z); float wy = y * 1.5 + 0.35 * vnoise(x * 2.0 + 9.0, y * 2.0, z);
    float v = 0.03 + 0.04 * vnoise(x * 24.0, y * 24.0, z);
    for (int i = 0; i < 2; i++) {
        float f = float(i); float k = 2.4 - 1.4 * f;
        float e = nvor(wx * k, wy * k, 0.0, z + f * 13.0, 1.0, 0.0); float id = nvor(wx * k, wy * k, 0.0, z + f * 13.0, 2.0, 0.0);
        float chip = ss(0.42 - 0.24 * d, 0.46 - 0.24 * d, e) * step01(0.25, id);
        v = mxx(v, 0.28 + 0.7 * fr(id * 9.0) + 0.14 * ss(0.8, 1.0, sn(p + id * 5.0 + (x + y) * 0.2)), chip);
    }
    return v;""",
        "Brush strokes" to """
    float v = 0.02 + 0.03 * vnoise(x * 12.0, y * 12.0, z);
    for (int i = 0; i < 8; i++) {
        float f = float(i); float r = rnd(f, 1.0, z); float tilt = (rnd(f, 2.0, z) - 0.5) * 0.5;
        float yy = y - (-1.5 + f * 0.43) - x * tilt - 0.1 * sin(x * 1.5 + r * 6.0); float w = 0.2 + 0.1 * r;
        float bri = vnoise(x * 0.8 + r * 20.0, yy * (14.0 + 24.0 * d), z + f);
        float q = fr(p + f * 0.125); float head = -2.4 + 4.8 * ss(0.0, 0.35, q); float tail = -2.4 + 4.8 * ss(0.6, 0.95, q);
        float way = x; if (r > 0.5) { way = -x; }
        float on = lin(abs(yy), w * (0.8 + 0.25 * bri)) * lin(way - head + 0.35 * bri, 0.0) * lin(tail - way + 0.35 * bri, 0.0) * ss(0.12, 0.3, bri + 0.25);
        v = mxx(v, 0.3 + 0.68 * fr(f * 0.382 + r * 0.3) + 0.12 * (bri - 0.5), on);
    }
    return v;""",
        "Washi tapes" to """
    float v = 0.03 + 0.03 * vnoise(x * 16.0, y * 16.0, z);
    for (int i = 0; i < 8; i++) {
        float f = float(i); float a = rnd(f, 3.0, z) * T * 0.5; float ca = cos(a); float sa = sin(a);
        float s = x * ca + y * sa - (rnd(f, 4.0, z) - 0.5) * 2.6; float l = y * ca - x * sa; float w = 0.17 + 0.1 * rnd(f, 5.0, z);
        float way = 1.0; if (mdd(f, 2.0) > 0.5) { way = -1.0; }
        float u = l * 3.0 + way * p; float kind = mdd(f, 4.0); float base = 0.25 + 0.65 * fr(f * 0.382); float mark = 0.0;
        if (kind < 0.5) { mark = lin(dii(u + s * 3.0) * 0.4, 0.09 + 0.05 * d); }
        else { if (kind < 1.5) { mark = lin(len(fr(u) - 0.5, fr(s * 3.0 + 0.5) - 0.5), 0.16 + 0.15 * d); }
        else { if (kind < 2.5) { mark = lin(abs(s) - w * 0.45, 0.02); } else { mark = lin(dii(l * 1.5 + way * p) * 0.5, 0.08 + 0.06 * d); } } }
        v = v * (1.0 - 0.1 * exp(-max(abs(s) - w, 0.0) * 30.0));
        float tone = base - 0.24; if (base < 0.5) { tone = 0.06; }
        v = mxx(v, mxx(base, tone, mark), lin(abs(s), w) * 0.93);
    }
    return v;""",
        "Riso overprint" to """
    float grain = rnd(floor(x * 60.0), floor(y * 60.0), z); float v = 0.0;
    for (int i = 0; i < 7; i++) {
        float f = float(i); float r = rnd(f, 7.0, z); float a = T * (p + r);
        float cx = (rnd(f, 8.0, z) - 0.5) * 2.4 + 0.25 * cos(a); float cy = (rnd(f, 9.0, z) - 0.5) * 2.4 + 0.25 * sin(a); float dd = len(x - cx, y - cy) - 0.45 - 0.35 * r;
        if (mdd(f, 3.0) > 1.5) { dd = nbox(x - cx, y - cy, 0.45 + 0.2 * r, 0.45, 0.02); }
        if (mdd(f, 3.0) > 0.5) { if (mdd(f, 3.0) < 1.5) { dd = max(abs(dd + 0.12) - 0.13, 0.0 - 1.0); } }
        v = v + 0.33 * fil(dd) * (1.0 - (0.15 + 0.5 * d) * grain * (0.5 + 0.5 * sn(x * 0.4 + y * 0.3 + r)));
    }
    return cl(v);""",
        "Pleats" to """
    float u = x * (1.6 + 1.6 * d) + 0.1 * sin(T * (y * 0.25 + p)) + 0.05 * sin(T * (y * 0.6 - p + x * 0.3));
    float q = fr(u); float fold = 0.0;
    if (q < 0.72) { fold = 0.35 + 0.5 * sin(q / 0.72 * 2.6); } else { fold = 0.28 * (q - 0.72) / 0.28; }
    float lt = sn(x * 0.25 + y * 0.08 - p);
    return 0.05 + fold * (0.6 + 0.5 * lt) + 0.03 * vnoise(x * 30.0, y * 3.0, z);""",
        "Rope weave" to """
    float k = 1.5; float u = (x + y) * k; float w = (x - y) * k;
    float over = mdd(floor(u) + floor(w), 2.0); float lu = fr(u) - 0.5; float lw = fr(w) - 0.5;
    float s = lu; float l = w; float s2 = lw; float l2 = u;
    if (over > 0.5) { s = lw; l = u; s2 = lu; l2 = w; }
    float th = 0.24 + 0.12 * d; float v = 0.05;
    float tw2 = 0.42 + 0.4 * sn(l2 * 3.0 + s2 * 1.6 - p); float tw = 0.5 + 0.45 * sn(l * 3.0 + s * 1.6 - p);
    v = mxx(v, (tw2 - 0.5 * abs(s2) / th * 0.5) * (0.5 + 0.5 * cl(abs(fr(l2) - 0.5) * 2.0)), lin(abs(s2), th));
    v = v * (1.0 - 0.7 * exp(-max(abs(s) - th, 0.0) * 14.0));
    return mxx(v, tw - 0.5 * abs(s) / th * 0.6, lin(abs(s), th));""",
        "Pointillist dawn" to """
    float v = cl(0.55 - 0.32 * y);
    for (int i = 0; i < 3; i++) {
        float f = float(i); float k = 7.0 - 1.6 * f; float gx = x * k + f * 0.37; float gy = y * k + f * 0.61; float ix = floor(gx); float iy = floor(gy);
        float r = rnd(ix, iy, z + f); float px = (ix + 0.5 - f * 0.37) / k; float py = (iy + 0.5 - f * 0.61) / k;
        float sun = len(px, py - 0.35 - 0.25 * sin(T * p));
        float tone = 0.55 - 0.32 * py + 0.45 * exp(-sun * 1.6) + 0.1 * sn(p + r) - 0.2 * ss(0.5, 0.52, py) + (r - 0.5) * (0.15 + 0.35 * d);
        float dd = len(fr(gx) - 0.5 + (r - 0.5) * 0.4, fr(gy) - 0.5 + (fr(r * 9.0) - 0.5) * 0.4);
        v = mxx(v, cl(tone), lin(dd, 0.34 + 0.12 * r + 0.25 * (1.0 - min(f, 1.0))));
    }
    return v;""",
        "Zen garden" to """
    float near = 9.0; float lx = 0.0; float ly = 0.0; float size = 0.0;
    for (int i = 0; i < 4; i++) {
        float f = float(i); float cx = (rnd(f, 1.0, z) - 0.5) * 2.8; float cy = -1.3 + 0.85 * f + (rnd(f, 2.0, z) - 0.5) * 0.3; float r = 0.12 + 0.12 * rnd(f, 3.0, z);
        float dd = len((x - cx) * 0.85, y - cy) - r;
        if (dd < near) { near = dd; lx = x - cx; ly = y - cy; size = r; }
    }
    float k = 5.0 + 5.0 * d; float along = y * k; if (near < 0.62) { along = near * k; }
    float la = T * p; float g = fr(along) - 0.5;
    float v = 0.55 + 0.3 * cos(g * T) * (0.8 + 0.2 * sin(la)) + 0.1 * sin(g * T) * cos(la) + 0.07 * vnoise(x * 26.0, y * 26.0, z);
    v = v - 0.3 * exp(-max(len((lx - 0.05 * cos(la)) * 0.85, ly - 0.07 - 0.02 * sin(la)) - size, 0.0) * 18.0);
    return mxx(v, 0.08 + 0.35 * cl(-(lx * 1.4 + ly * 1.4) + 0.2) + 0.08 * vnoise(x * 12.0, y * 12.0, z), fil(near));""",
        "Julia spirals" to """
    float a = T * p; float cr = -0.79 + 0.035 * cos(a) + z * 0.0; float ci = 0.156 + 0.035 * sin(a);
    float zx = x * 0.62; float zy = y * 0.62; float cnt = 0.0; float done = 0.0; float m = 0.0;
    for (int i = 0; i < 48; i++) {
        if (done < 0.5) {
            float nx = zx * zx - zy * zy + cr; zy = 2.0 * zx * zy + ci; zx = nx; m = zx * zx + zy * zy;
            if (m > 36.0) { done = 1.0; } else { cnt = cnt + 1.0; }
        }
    }
    if (done < 0.5) { return 0.0; }
    return fr((cnt - log(log(m) * 0.5) * 1.4427) * (0.03 + 0.05 * d));""",
        "Layer cake" to """
    float k = 1.5; float gy = y * k; float row = floor(gy); float q = fr(gy); float way = 1.0 - 2.0 * mdd(row, 2.0);
    float u = x * 0.5 + way * p; float r = rnd(row, 1.0, z);
    float e = 0.36 + 0.05 * sin(T * u) + (0.04 + 0.12 * d) * sn(u * 3.0 + r);
    float sponge = 0.05 + 0.2 * r + 0.22 * vnoise(x * 9.0 + way * 0.0, y * 14.0, z) * (0.5 + r);
    float hole = nvor(x * 7.0, y * 7.0, 0.0, z, 0.0, 0.0);
    sponge = sponge - 0.07 * lin(hole, 0.2);
    float cream = 0.55 + 0.42 * fr(r * 5.0) + 0.1 * cl(1.0 - abs(q - e * 0.5) * 7.0);
    return mxx(sponge - 0.08 * exp(-max(q - e, 0.0) * 16.0), cream, lin(q - e, 0.0));""",
        "Salt flats" to """
    float hz = -0.25; float up = abs(y - hz);
    float cloud = flow(x * 0.5, up * 1.6, p, 1.0, 0.0, z, 3);
    float v = 0.6 - 0.42 * up + 0.4 * exp(-len(x - 0.4, up - 0.22) * 3.0) + 0.3 * ss(0.52, 0.72, cloud);
    if (y > hz) {
        float q = 0.6 / (y - hz + 0.05);
        float e = nvor(x * q * 1.3, q * 2.2, 0.0, z, 1.0, 0.0);
        v = v * 0.93 + 0.03; v = v + (0.3 + 0.4 * d) * (1.0 - ss(0.02, 0.1 + 0.02 * q, e)) * ss(7.0, 1.0, q);
    }
    return mxx(v, 0.2, lin(up, 0.008));""",
        "Hazard floor" to """
    float hz = -0.75; if (y < hz) { return 0.05 + 0.3 * exp((y - hz) * 4.0) + 0.6 * lin(abs(y - hz + 0.3), 0.02) * step01(0.3, fr(x * 1.5)); }
    float q = 1.0 / (y - hz + 0.08); float u = x * q; float w = q * 1.6 + p;
    float v = 0.2 + 0.1 * vnoise(u * 6.0, q * 9.0, z) - 0.12 * lin(min(dii(u), dii(w)), 0.02);
    float edge = abs(abs(u) - 1.0);
    if (edge < 0.22) { v = 0.95 * step01(0.5, fr(u * 1.5 + w * (1.0 + floor(d * 3.0)))) + 0.02; }
    v = mxx(v, 0.95, lin(abs(u), 0.03) * step01(0.45, fr(w)));
    return mxx(v, 0.3, ss(4.0, 12.0, q));""",
        "Cable bundles" to """
    float u = y * (3.2 + 2.4 * d) + 0.55 * sin(T * (x * 0.22 + p)) + 0.25 * sin(T * (x * 0.5 - p) + floor(y) * 0.0);
    float id = floor(u); float s = fr(u) - 0.5; float r = rnd(id, 1.0, z);
    float v = (0.22 + 0.75 * r) * (1.05 - 2.6 * s * s) + 0.25 * exp(-abs(s + 0.2) * 18.0);
    float tie = lin(dii(x * 0.45 + 0.02 * sin(u * 0.4)), 0.03);
    v = mxx(v, 0.04, max(tie, lin(0.5 - abs(s), 0.035)));
    float data = fr(x * 0.5 + r * 9.0 - p * (1.0 + floor(r * 2.0)));
    return v + 0.35 * exp(-data * 16.0) * lin(abs(s), 0.12);""",
    )
}
