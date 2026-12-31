package com.subspace.stickerlab.anim

import android.graphics.ColorMatrix
import android.graphics.RuntimeShader

/**
 * The hand-written pixel effects ([pixelOp] outside the generated set) as AGSL shaders for the
 * GPU renderer ([GpuEffects]): each function gives the effect's shader with the settings the CPU
 * version computes (null = it does not compile here: drawn on the CPU). The CPU code stays the
 * fallback and the CPU renderer's version.
 *
 * Integer hashes ([hash01]) become float hashes ([GpuPorts.NOISE]): the same kind of pattern, not
 * the same one. Distances to the shape's edge (chamfer distance transforms on the CPU) are a
 * search of the pixels around (up to [MAX_DIST] px), so only effects whose reach is small enough
 * are drawn here.
 */
object GpuPixelOps {
    /** The farthest a distance search looks (pixels; the loops of [HEAD]'s `nearest`). */
    const val MAX_DIST = 12

    /** Shared helpers: pixel reads as the CPU's (straight colors, integer pixels), hashes, Bayer, distance search. */
    private const val HEAD = """
uniform shader content;
uniform float2 size;
const float T = 6.2831855;
""" + GpuPorts.NOISE + """
float4 unpm(float4 c) { return c.a > 0.0 ? float4(clamp(c.rgb / c.a, 0.0, 1.0), c.a) : float4(0.0); }
// premultiplied pixel (x, y) (whole numbers), transparent outside the picture
float4 pm0(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= size.x || y >= size.y) return float4(0.0);
    return float4(content.eval(float2(x + 0.5, y + 0.5)));
}
float4 px0(float x, float y) { return unpm(pm0(x, y)); }
// premultiplied / straight pixel clamped to the picture
float4 pmc(float x, float y) { return float4(content.eval(float2(clamp(x, 0.0, size.x - 1.0) + 0.5, clamp(y, 0.0, size.y - 1.0) + 0.5))); }
float4 pxc(float x, float y) { return unpm(pmc(x, y)); }
// bilinear sample like Px.sample (colors weighted by alpha), straight
float4 smp(float x, float y) {
    float x0 = floor(x - 0.5); float y0 = floor(y - 0.5);
    float fx = x - 0.5 - x0; float fy = y - 0.5 - y0;
    float4 s = mix(mix(pm0(x0, y0), pm0(x0 + 1.0, y0), fx), mix(pm0(x0, y0 + 1.0), pm0(x0 + 1.0, y0 + 1.0), fx), fy);
    return s.a <= 0.000004 ? float4(0.0) : float4(clamp(s.rgb / s.a, 0.0, 1.0), s.a);
}
half4 outp(float4 s) { float a = clamp(s.a, 0.0, 1.0); return half4(clamp(s.rgb, 0.0, 1.0) * a, a); }
float lumi(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }
float3 hsv(float hh, float s, float v) {
    float3 k = clamp(abs(fract(hh + float3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
    return v * mix(float3(1.0), k, s);
}
// Px.fbm: three octaves of value noise
float pfbm(float x, float y, float s) {
    return vnoise(x, y, s) * 0.57 + vnoise(x * 2.03, y * 2.03, s + 7.0) * 0.29 + vnoise(x * 4.1, y * 4.1, s + 13.0) * 0.14;
}
// ordered dither threshold (n = 2, 4, 8; x, y >= 0), (index + 0.5) / n² as in StylizeFx.bayer
float bayer(float x, float y, float n) {
    float v = 0.0; float wt = 1.0; float s = n * 0.5;
    for (int k = 0; k < 3; k++) {
        if (s < 1.0) break;
        float bx = mod(floor(x / s), 2.0); float by = mod(floor(y / s), 2.0);
        v += wt * (by < 0.5 ? (bx < 0.5 ? 0.0 : 2.0) : (bx < 0.5 ? 3.0 : 1.0));
        wt *= 4.0; s *= 0.5;
    }
    return (v + 0.5) / (n * n);
}
// 1 where the pixel belongs to the shape (alpha >= 128), 0 elsewhere (also outside the picture)
float cov(float x, float y) { return pm0(x, y).a >= 0.5 ? 1.0 : 0.0; }
// distance to the nearest pixel whose cov is `want`, looking up to rmax (<= 12) px; 99 = none
float nearest(float x, float y, float want, float rmax) {
    float best = 99.0;
    for (int r = 1; r <= 12; r++) {
        float fr = float(r);
        if (fr > rmax || best <= fr) break;
        for (int k = -12; k <= 12; k++) {
            float fk = float(k);
            if (abs(fk) > fr) continue;
            float d = sqrt(fk * fk + fr * fr);
            if (d >= best) continue;
            if (cov(x + fk, y - fr) == want || cov(x + fk, y + fr) == want || cov(x - fr, y + fk) == want || cov(x + fr, y + fk) == want) best = d;
        }
    }
    return best;
}
"""

    // ---- AddedFx -----------------------------------------------------------------------------------

    private const val ADJUST = HEAD + """
uniform float4 mr;
uniform float4 mg;
uniform float4 mb;
uniform float4 ma;
uniform float4 moff;
uniform float gam;
uniform float vib;
half4 main(float2 p) {
    float4 s = unpm(float4(content.eval(p)));
    float4 q = clamp(float4(dot(mr, s), dot(mg, s), dot(mb, s), dot(ma, s)) + moff, 0.0, 1.0);
    if (q.a <= 0.0) return half4(0);
    float3 c = pow(max(q.rgb, float3(0.000001)), float3(gam));
    if (vib != 0.0) {
        float mx = max(c.r, max(c.g, c.b)); float mn = min(c.r, min(c.g, c.b));
        float sa = mx <= 0.0 ? 0.0 : (mx - mn) / mx;
        float k = 1.0 + vib * (1.0 - sa);
        float avg = (c.r + c.g + c.b) / 3.0;
        c = avg + (c - avg) * k;
    }
    return outp(float4(c, q.a));
}"""

    private const val THRESHOLD_DITHER = HEAD + """
uniform float lv;
uniform float spread;
uniform float4 dark;
uniform float4 light;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float o = bayer(x, y, 4.0) - 0.5;
    float4 col = lumi(s.rgb) + o * spread > lv ? light : dark;
    return outp(float4(col.rgb, s.a * col.a));
}"""

    private const val OUTLINE_STYLED = HEAD + """
uniform float wd;
uniform float style;
uniform float4 col;
uniform float spd;
uniform float tt;
uniform float2 ctr;
uniform float period;
uniform float nseed;
uniform float rmax;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    if (cov(x, y) > 0.5) return half4(0);
    float dd = nearest(x, y, 1.0, rmax);
    if (dd > 98.0) return half4(0);
    float lim = wd;
    if (abs(style - 3.0) < 0.5) lim = wd * (0.55 + 0.9 * pfbm(x / (wd * 2.0 + 4.0), y / (wd * 2.0 + 4.0), nseed));
    float cv = clamp(lim - dd + 0.5, 0.0, 1.0);
    if (cv <= 0.0) return half4(0);
    float3 cc = col.rgb;
    if (abs(style - 1.0) < 0.5) {
        // dashes marching along: stripes across the ring
        if (fract((x + y) / period - spd * tt * 2.0) >= 0.5) cc = 1.0 - col.rgb;
    } else if (abs(style - 2.0) < 0.5) {
        float ang = atan(y - ctr.y, x - ctr.x) / T;
        cc = hsv(fract(ang + spd * tt), 0.9, 1.0);
    }
    return outp(float4(cc, col.a * cv));
}"""

    private const val PIXEL_CELLS = HEAD + """
uniform float cell;
uniform float shape;
uniform float gap;
uniform float2 rot;
uniform float wide;
uniform float2 mid;
half4 main(float2 p) {
    float px = floor(p.x) + 0.5; float py = floor(p.y) + 0.5;
    // turned and widened cells (rot.x = 2: as they are)
    if (rot.x < 1.5) { float2 d = float2(px, py) - mid; px = (d.x * rot.x + d.y * rot.y) / wide; py = d.y * rot.x - d.x * rot.y; }
    float cx = 0.0; float cy = 0.0; bool inside = false;
    if (abs(shape - 1.0) < 0.5) {
        // pointy hexagons: axial coordinates, rounded to the nearest cell
        float sq3 = 1.7320508;
        float s = cell / sq3;
        float q = (sq3 / 3.0 * px - py / 3.0) / s; float r = (2.0 / 3.0 * py) / s;
        float rx = floor(q + 0.5); float rz = floor(r + 0.5); float ry0 = -q - r;
        float ry = floor(ry0 + 0.5);
        float dx = abs(rx - q); float dy = abs(ry - ry0); float dz = abs(rz - r);
        if (dx > dy && dx > dz) rx = -ry - rz; else if (dy <= dz) rz = -rx - ry;
        cx = s * (sq3 * rx + sq3 / 2.0 * rz); cy = s * 1.5 * rz;
        float d = length(float2(px - cx, py - cy));
        inside = d <= cell * 0.5 * (1.0 - gap) + (gap > 0.0 ? 0.0 : cell);
    } else if (abs(shape - 3.0) < 0.5) {
        float u0 = (px + py) / (cell * 1.4142); float v0 = (px - py) / (cell * 1.4142);
        float uc = floor(u0) + 0.5; float vc = floor(v0) + 0.5;
        cx = (uc + vc) * cell * 0.7071; cy = (uc - vc) * cell * 0.7071;
        inside = max(abs(u0 - uc), abs(v0 - vc)) <= 0.5 * (1.0 - gap);
    } else {
        cx = (floor(px / cell) + 0.5) * cell; cy = (floor(py / cell) + 0.5) * cell;
        if (abs(shape - 2.0) < 0.5) inside = length(float2(px - cx, py - cy)) <= cell * 0.5 * (1.0 - gap);
        else inside = gap <= 0.0 || max(abs(px - cx), abs(py - cy)) <= cell * 0.5 * (1.0 - gap);
    }
    if (!inside) return half4(0);
    if (rot.x < 1.5) { float a = cx * wide; float b = cy; cx = mid.x + a * rot.x - b * rot.y; cy = mid.y + a * rot.y + b * rot.x; }
    return half4(pmc(floor(cx), floor(cy)));
}"""

    /** The split in other color pairs: each channel is moved by [d] (or outward from the center) times its part of k. */
    private const val COLOR_SPLIT = HEAD + """
uniform float2 d;
uniform float radial;
uniform float2 ctr;
uniform float3 k;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float2 o = radial > 0.0 ? (float2(x, y) - ctr) * radial : d;
    float4 pr = smp(x + 0.5 - o.x * k.r, y + 0.5 - o.y * k.r);
    float4 pg = smp(x + 0.5 - o.x * k.g, y + 0.5 - o.y * k.g);
    float4 pb = smp(x + 0.5 - o.x * k.b, y + 0.5 - o.y * k.b);
    float a = max(pr.a, max(pg.a, pb.a));
    if (a <= 0.0) return half4(0);
    return outp(float4(pr.r * pr.a / a, pg.g * pg.a / a, pb.b * pb.a / a, a));
}"""

    private const val RADIAL_SPLIT = HEAD + """
uniform float dd;
uniform float2 ctr;
uniform float rad;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float ox = (x - ctr.x) / rad * dd; float oy = (y - ctr.y) / rad * dd;
    float4 pr = smp(x + 0.5 - ox, y + 0.5 - oy);
    float4 pg = px0(x, y);
    float4 pb = smp(x + 0.5 + ox, y + 0.5 + oy);
    float a = max(pr.a, max(pg.a, pb.a));
    if (a <= 0.0) return half4(0);
    return outp(float4(pr.r * pr.a / a, pg.g * pg.a / a, pb.b * pb.a / a, a));
}"""

    // ---- CameraFx ----------------------------------------------------------------------------------

    private const val VHS = HEAD + """
uniform float bleed;
uniform float nz;
uniform float track;
uniform float barY;
uniform float barH;
uniform float stp;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    bool inBar = track > 0.0 && y >= barY && y < barY + barH;
    float shift = inBar ? floor(track * 0.03 * size.x * (hsh(y, stp, 3.0) + 0.5) + 0.5) : 0.0;
    bool rowNoise = nz > 0.0 && hsh(floor(y / 2.0), stp, 7.0) < nz * 0.04;
    float sx = x - shift;
    float4 s = px0(sx, y); float4 rr = px0(sx - bleed, y); float4 bb = px0(sx + bleed, y);
    float al = max(s.a, max(rr.a, bb.a));
    if (al <= 0.0) return half4(0);
    // washed out: less contrast, a little lifted
    float3 c = float3(rr.r * 0.85 + 20.0 / 255.0, s.g * 0.85 + 18.0 / 255.0, bb.b * 0.85 + 26.0 / 255.0);
    if (inBar || rowNoise) c += hsh(x, y, stp) * (inBar ? track : nz);
    return outp(float4(c, al));
}"""

    // ---- DistortFx ---------------------------------------------------------------------------------

    private const val HEAT_HAZE = HEAD + """
uniform float2 amp;
uniform float f;
uniform float ph;
uniform float2 org;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y); float u = x - org.x; float v = y - org.y;
    float dx = amp.x * sin(v * f + ph + 1.7 * sin(u * f * 0.37 - ph));
    float dy = amp.y * 0.6 * sin(u * f * 0.8 - ph + 0.9 * sin(v * f * 0.53 + ph));
    return outp(smp(x + 0.5 + dx, y + 0.5 + dy));
}"""

    private const val POLAR = HEAD + """
uniform float inv;
uniform float4 bnd;
uniform float rad;
uniform float rot;
uniform float2 ctr;
uniform float wraps;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float bw = max(1.0, bnd.z - bnd.x); float bh = max(1.0, bnd.w - bnd.y);
    float sx = 0.0; float sy = 0.0;
    if (inv < 0.5) {
        float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
        float r = length(float2(dx, dy)) / rad;
        if (r > 1.0) return half4(0);
        float th = fract((atan(dy, dx) + rot) / T + 0.25);
        if (wraps > 1.5) th = fract(th * wraps);
        // the bottom of the picture becomes the center: the ground of a tiny planet
        sx = bnd.x + th * bw; sy = bnd.w - r * bh;
    } else {
        if (x < bnd.x || x > bnd.z || y < bnd.y || y > bnd.w) return half4(0);
        float th = (x - bnd.x) / bw * T / wraps - rot;
        float r = (bnd.w - y) / bh * rad;
        sx = ctr.x + r * cos(th); sy = ctr.y + r * sin(th);
    }
    return outp(smp(sx, sy));
}"""

    private const val ROLLING_SHUTTER = HEAD + """
uniform float amp;
uniform float ph;
uniform float jello;
uniform float cy;
uniform float cols;
uniform float waves;
uniform float from;
uniform float lines;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float l = cols > 0.5 ? x : y;
    float rel = (l - cy) / lines;
    float dx = amp * rel * sin(ph);
    if (jello > 0.5) dx += amp * 0.25 * sin(T * waves * (l - from) / lines + 2.0 * ph);
    return outp(cols > 0.5 ? smp(x + 0.5, y + 0.5 - dx) : smp(x + 0.5 - dx, y + 0.5));
}"""

    private const val DISPLACE = HEAD + """
uniform float amp;
uniform float sc;
uniform float ph;
uniform float kind;
uniform float2 ctr;
uniform float2 org;
uniform float2 push;
uniform float2 rot;
uniform float wide;
uniform float spokes;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float2 l2 = float2(x, y) - org;
    float u = (l2.x * rot.x + l2.y * rot.y) / sc / wide; float v = (l2.y * rot.x - l2.x * rot.y) / sc;
    float2 d = float2(0.0);
    if (abs(kind - 1.0) < 0.5) {
        // looping noise: moved around a circle in noise space
        float ox = cos(ph) * 1.5; float oy = sin(ph) * 1.5;
        d = float2(pfbm(u + ox, v + oy, 3.0) * 2.0 - 1.0, pfbm(u + 11.0 + ox, v - 7.0 + oy, 9.0) * 2.0 - 1.0);
    } else if (abs(kind - 2.0) < 0.5) {
        d = float2(sign(sin(T * v + ph)), 0.0);
    } else if (abs(kind - 3.0) < 0.5) {
        float l0 = length(float2(x - ctr.x, y - ctr.y));
        float s = sin(T * l0 / sc - ph);
        float l = max(1.0, l0);
        d = float2(s * (x - ctr.x) / l, s * (y - ctr.y) / l);
    } else if (abs(kind - 4.0) < 0.5) {
        d = float2(mod(floor(u + ph / T) + floor(v), 2.0) < 0.5 ? 1.0 : -1.0, 0.0);
    } else if (abs(kind - 5.0) < 0.5) {
        d = (float2(fract(u), fract(v)) - 0.5) * 2.0 * sin(ph + T * 0.25);
    } else if (abs(kind - 6.0) < 0.5) {
        float l = max(1.0, length(float2(x - ctr.x, y - ctr.y)));
        float s = sin(atan(y - ctr.y, x - ctr.x) * spokes + ph);
        d = float2(-s * (y - ctr.y) / l, s * (x - ctr.x) / l);
    } else {
        d = float2(sin(T * v + ph), cos(T * u + ph));
    }
    float2 r = float2(d.x * push.x - d.y * push.y, d.x * push.y + d.y * push.x);
    return outp(smp(x + 0.5 + r.x * amp, y + 0.5 + r.y * amp));
}"""

    // ---- LightFx -----------------------------------------------------------------------------------

    private const val CAUSTICS = HEAD + """
uniform float f;
uniform float ph;
uniform float4 col;
uniform float amt;
uniform float tint;
uniform float4 deep;
uniform float thin;
uniform float2 turn;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float rx = x * turn.x + y * turn.y; float ry = y * turn.x - x * turn.y;
    float a = sin(rx * f + sin(ry * f * 1.3 + ph) * 1.6 + ph);
    float bb = sin(ry * f * 0.9 + sin(rx * f * 1.1 - ph) * 1.6 - ph);
    float v = abs(a + bb) / 2.0;
    float light = clamp((v - thin) / (1.0 - thin), 0.0, 1.0); light *= light;
    float3 lc = mix(deep.rgb, col.rgb, min(light + 0.2, 1.0));
    return outp(float4(lc, min(s.a * (light * amt + tint * 0.35), 1.0)));
}"""

    // ---- MaterialFx --------------------------------------------------------------------------------

    private const val GLITTER = HEAD + """
uniform float g;
uniform float density;
uniform float spd;
uniform float tt;
uniform float4 col;
uniform float amt;
uniform float sd;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float gx = floor(x / g); float gy = floor(y / g);
    if (hsh(gx, gy, sd) > density) return half4(0);
    float ph = hsh(gx, gy, sd + 17.0);
    float tw = ph;
    if (spd != 0.0) { float c = 0.5 + 0.5 * cos(T * (spd * tt + ph)); c *= c; tw = c * c; }
    // each grain a slightly different hue
    float3 hc = mix(col.rgb, hsv(ph, 0.35, 1.0), 0.4);
    return outp(float4(hc, s.a * tw * amt));
}"""

    private const val CHROME = HEAD + """
uniform float bands;
uniform float shift;
uniform float4 tint;
uniform float amt;
uniform float4 lut[6];
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float d = cov(x, y) > 0.5 ? min(nearest(x, y, 0.0, 12.0), 12.0) : 0.0;
    float v = fract(lumi(s.rgb) * bands * 0.7 + d / 24.0 + shift);
    float f = v * 5.0;
    float k = clamp(floor(f), 0.0, 4.0);
    float4 lo = lut[0]; float4 hi = lut[1];
    for (int i = 0; i < 5; i++) { if (float(i) == k) { lo = lut[i]; hi = lut[i + 1]; } }
    float3 mc = mix(lo, hi, f - k).rgb * tint.rgb;
    return outp(float4(mix(s.rgb, mc, amt), s.a));
}"""

    // ---- ReactionFx --------------------------------------------------------------------------------

    private const val BIG_EYES = HEAD + """
uniform float2 le;
uniform float2 re;
uniform float rad;
uniform float ex;
half4 main(float2 p) {
    float fx = floor(p.x) + 0.5; float fy = floor(p.y) + 0.5;
    float2 q = float2(fx, fy);
    float2 c = dot(q - le, q - le) < dot(q - re, q - re) ? le : re;
    float dx = fx - c.x; float dy = fy - c.y;
    float r = length(float2(dx, dy));
    if (r >= rad || r < 0.0001) return half4(content.eval(float2(fx, fy)));
    float k = rad * pow(r / rad, ex) / r;
    return outp(smp(c.x + dx * k, c.y + dy * k));
}"""

    // ---- StylizeFx ---------------------------------------------------------------------------------

    private val HALFTONE = HEAD + """
uniform float cs;
uniform float kind;
uniform float keep;
uniform float4 ink;
uniform float4 paper;
uniform float ang0;
uniform float2 ctr;
uniform float grid;
uniform float gain;
uniform float flip;
""" + CellShapes.AGSL_OF + ShapeField.AGSL_TRAIL + """
uniform float lineOn;
uniform float lineWide;
uniform float2 gridBy;
float onTrail(float dk, float s, float along) { return trailAt(along, s / max(min(max(dk, 0.0) * 0.9 * lineWide, 0.5), 0.001)); }
// darkness at a cell center: ch < 0 = 1 - brightness, 0..3 = C, M, Y, K
float darkOf(float px, float py, float ch) {
    float4 v = pxc(floor(px), floor(py));
    if (ch < -0.5) return flip > 0.5 ? lumi(v.rgb) : 1.0 - lumi(v.rgb);
    float kk = 1.0 - max(v.r, max(v.g, v.b));
    if (ch > 2.5) return kk;
    if (kk >= 0.999) return 0.0;
    float c = ch < 0.5 ? v.r : (ch < 1.5 ? v.g : v.b);
    return (1.0 - c - kk) / (1.0 - kk);
}
float darkAt(float px, float py, float ch) { return darkOf(px, py, ch) * gain; }
// coverage 0..1 of a screen at ang (degrees) at the pixel
float cellDark(float a, float b, float co, float si, float ch) {
    a *= gridBy.x; b *= gridBy.y;
    return darkAt(ctr.x + (a * co - b * si) * cs, ctr.y + (a * si + b * co) * cs, ch);
}
float cover(float x, float y, float ang, float ch) {
    float r = radians(ang); float co = cos(r); float si = sin(r);
    float u = ((x - ctr.x) * co + (y - ctr.y) * si) / cs / gridBy.x; float v = (-(x - ctr.x) * si + (y - ctr.y) * co) / cs / gridBy.y;
    if (kind > 11.5 && kind < 50.0) {
        float ru = length(float2(u, v));
        float cr = floor(ru) + 0.5;
        float k = ru > 0.0 ? cr / ru : 0.0;
        float dk = cellDark(u * k, v * k, co, si, ch);
        if (lineOn > 0.5) return onTrail(dk, ru - cr, (u == 0.0 && v == 0.0 ? 0.0 : atan(v, u) / 6.2831855) * max(1.0, floor(cr * 1.5)));
        return clamp((dk * 0.5 - abs(ru - cr)) * cs + 0.5, 0.0, 1.0);
    }
    if (kind > 10.5 && kind < 50.0) {
        float v2 = v - 0.3 * sin(u * 1.5707964);
        float wu = floor(u) + 0.5; float wv = floor(v2) + 0.5;
        float vv = wv + 0.3 * sin(wu * 1.5707964);
        float dk = cellDark(wu, vv, co, si, ch);
        if (lineOn > 0.5) return onTrail(dk, v2 - wv, u * 0.25);
        return clamp((dk * 0.5 - abs(v2 - wv)) * cs * gridBy.y + 0.5, 0.0, 1.0);
    }
    float cu = floor(u) + 0.5; float cv = floor(v) + 0.5;
    if (grid > 0.5 && abs(kind - 1.0) > 0.5 && abs(kind - 2.0) > 0.5) {
        float row = floor(v / 0.866);
        float shift = mod(row, 2.0) > 0.5 ? 0.5 : 0.0;
        cu = floor(u - shift) + 0.5 + shift; cv = (row + 0.5) * 0.866;
    }
    float dark = cellDark(cu, cv, co, si, ch);
    if (abs(kind - 1.0) < 0.5 && lineOn > 0.5) return onTrail(dark, v - cv, u * 0.25);
    if (abs(kind - 1.0) < 0.5) return clamp((dark * 0.5 - abs(v - cv)) * cs * gridBy.y + 0.5, 0.0, 1.0);
    float rd = sqrt(max(dark, 0.0)) * 0.71;
    float shape = kind > 50.0 ? kind : (kind > 2.5 ? kind - 2.0 : 0.0);
    if (shape > 0.5 && rd < 0.02) return 0.0;
    return clamp(-cellSdOf(shape, (u - cu) * gridBy.x, (v - cv) * gridBy.y, rd) * cs + 0.5, 0.0, 1.0);
}
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float fx = x + 0.5; float fy = y + 0.5;
    if (abs(kind - 2.0) < 0.5) {
        // CMYK screens at their classic angles: subtractive on white paper
        float cC = cover(fx, fy, ang0 + 15.0, 0.0); float cM = cover(fx, fy, ang0 + 75.0, 1.0);
        float cY = cover(fx, fy, ang0, 2.0); float cK = cover(fx, fy, ang0 + 45.0, 3.0);
        return outp(float4((1.0 - cC) * (1.0 - cK), (1.0 - cM) * (1.0 - cK), (1.0 - cY) * (1.0 - cK), s.a));
    }
    float k = cover(fx, fy, ang0, -1.0);
    float3 inkHere = keep > 0.5 ? s.rgb : ink.rgb;
    return outp(float4(mix(paper.rgb, inkHere, k), s.a));
}"""

    private const val DITHER = HEAD + """
uniform float n;
uniform float levels;
uniform float two;
uniform float4 dark;
uniform float4 light;
uniform float sc;
uniform float pat;
uniform float str;
uniform float off;
float patThr(float x, float y) {
    if (pat < 2.5) return bayer(x, y, n);
    if (pat < 3.5) return (mod(y, 4.0) + 0.5) / 4.0;
    if (pat < 4.5) return (mod(x + y, 4.0) + 0.5) / 4.0;
    if (pat < 5.5) {
        float sx = mod(x, 6.0) - 2.5; float sy = mod(y, 6.0) - 2.5;
        return clamp((sx * sx + sy * sy + 0.1 * sx + 0.05 * sy) / 13.0, 0.02, 0.98);
    }
    return fract(52.982918 * fract(0.06711056 * x + 0.00583715 * y));
}
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float bx = floor(x / sc); float by = floor(y / sc);
    float4 v = pxc(floor(bx * sc + sc / 2.0), floor(by * sc + sc / 2.0));
    float thr = (patThr(bx, by) - 0.5) * str + off;
    float l1 = levels - 1.0;
    if (two > 0.5) {
        float q = clamp(floor(lumi(v.rgb) * l1 + 0.5 + thr) / l1, 0.0, 1.0);
        return outp(float4(mix(dark.rgb, light.rgb, q), s.a));
    }
    return outp(float4(clamp(floor(v.rgb * l1 + 0.5 + thr) / l1, 0.0, 1.0), s.a));
}"""

    private const val RETRO_PALETTE = HEAD + """
uniform float4 pal[16];
uniform float npal;
uniform float dith;
uniform float sc;
uniform float spread;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float bx = floor(x / sc); float by = floor(y / sc);
    float4 v = pxc(floor(bx * sc + sc / 2.0), floor(by * sc + sc / 2.0));
    float d = dith > 0.5 ? (bayer(bx, by, 4.0) - 0.5) * spread : 0.0;
    float3 c = v.rgb + d;
    float3 best = pal[0].rgb; float bd = 1e9;
    for (int i = 0; i < 16; i++) {
        if (float(i) >= npal) break;
        float3 df = c - pal[i].rgb;
        float dd = dot(df * df, float3(0.3, 0.59, 0.11));
        if (dd < bd) { bd = dd; best = pal[i].rgb; }
    }
    return outp(float4(best, s.a));
}"""

    private const val EMBOSS = HEAD + """
uniform float2 ldir;
uniform float depth;
float hg(float x, float y) { return lumi(pmc(x, y).rgb); }
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float gx = (hg(x + 1.0, y) - hg(x - 1.0, y)) * 4.0; float gy = (hg(x, y + 1.0) - hg(x, y - 1.0)) * 4.0;
    // lit where the surface faces the light (the light is at angle, pointing in)
    float shade = clamp(-(gx * ldir.x + gy * ldir.y), -1.0, 1.0) * depth;
    float v = floor(128.0 + shade * 127.0 + 0.5) / 255.0;
    return outp(float4(v, v, v, s.a));
}"""

    private const val SHARPEN = HEAD + """
uniform float amt;
uniform float br;
uniform float only;
uniform float gray;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    // two box blurs of radius br = one triangle filter of radius 2 br
    float n = 2.0 * br + 1.0;
    float3 sum = float3(0.0);
    for (int j = -10; j <= 10; j++) {
        float fj = float(j);
        if (abs(fj) > 2.0 * br) continue;
        float wj = n - abs(fj);
        for (int i = -10; i <= 10; i++) {
            float fi = float(i);
            if (abs(fi) > 2.0 * br) continue;
            sum += wj * (n - abs(fi)) * pxc(x + fi, y + fj).rgb;
        }
    }
    float3 bl = sum / (n * n * n * n);
    float3 d = s.rgb - bl;
    if (gray > 0.5) d = float3(lumi(d));
    if (only > 1.5) d = min(d, float3(0.0)); else if (only > 0.5) d = max(d, float3(0.0));
    return outp(float4(s.rgb + d * amt, s.a));
}"""

    /** StylizeFx.edgeMap: Sobel of the brightness (alpha-weighted), widened by a max over rd px; wig = the picture moved. */
    private const val EDGES = """
uniform float2 wig;
uniform float rd;
float lw(float x, float y) { return lumi(pm0(clamp(x, 0.0, size.x - 1.0) + wig.x, clamp(y, 0.0, size.y - 1.0) + wig.y).rgb); }
float sob(float x, float y) {
    float gx = lw(x + 1.0, y - 1.0) + 2.0 * lw(x + 1.0, y) + lw(x + 1.0, y + 1.0) - lw(x - 1.0, y - 1.0) - 2.0 * lw(x - 1.0, y) - lw(x - 1.0, y + 1.0);
    float gy = lw(x - 1.0, y + 1.0) + 2.0 * lw(x, y + 1.0) + lw(x + 1.0, y + 1.0) - lw(x - 1.0, y - 1.0) - 2.0 * lw(x, y - 1.0) - lw(x + 1.0, y - 1.0);
    return sqrt(gx * gx + gy * gy);
}
float edgeAt(float x, float y) {
    float mx = 0.0;
    for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) {
        if (abs(float(i)) > rd || abs(float(j)) > rd) continue;
        mx = max(mx, sob(clamp(x + float(i), 0.0, size.x - 1.0), clamp(y + float(j), 0.0, size.y - 1.0)));
    }
    return clamp(mx * 1.6, 0.0, 1.0);
}
"""

    private const val SKETCH = HEAD + EDGES + """
uniform float kind;
uniform float amt;
uniform float4 line;
uniform float4 paper;
uniform float least;
uniform float shading;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float k = clamp((edgeAt(x, y) - least) / (1.0 - least) * amt * 1.5, 0.0, 1.0);
    if (kind < 0.5) return outp(float4(line.rgb, k));
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    if (abs(kind - 1.0) < 0.5) {
        // pencil: light gray shading by brightness, lines on paper
        float shade = 1.0 - (1.0 - lumi(s.rgb)) * 0.35 * shading;
        return outp(float4(mix(mix(paper.rgb, line.rgb, 1.0 - shade), line.rgb, k), s.a));
    }
    return outp(float4(mix(s.rgb, line.rgb, k), s.a));
}"""

    private const val TOON = HEAD + EDGES + """
uniform float n;
uniform float strength;
uniform float4 line;
uniform float4 shadow;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    // bands of brightness, the hue kept
    float l = max(lumi(s.rgb), 0.02);
    float q = clamp((floor(l * n) + 0.5) / n, 0.0, 1.0);
    float3 c = clamp(s.rgb * (q / l), 0.0, 1.0);
    c = mix(c, shadow.rgb, clamp(1.0 - 2.0 * q, 0.0, 1.0) * shadow.a);
    if (strength > 0.0) c = mix(c, line.rgb, clamp(edgeAt(x, y) * strength * 1.5, 0.0, 1.0));
    return outp(float4(c, s.a));
}"""

    private const val OIL_PAINT = HEAD + """
uniform float br;
uniform float water;
uniform float amt;
uniform float4 paper;
uniform float dark;
// one pixel into a square's sums: color and brightness, brightness squared and count
void gather(float2 q, inout float4 c, inout float2 e) {
    if (clamp(q, float2(0.0), size - 1.0) != q) return;
    float4 v = float4(content.eval(q + 0.5));
    v.rgb /= max(v.a, 0.00001);
    v.a = lumi(v.rgb);
    c += v; e += float2(v.a * v.a, 1.0);
}
// distance to the edge, up to 6 px (`nearest` looks 12 px far: too large a program beside the brush)
float edgeNear(float2 at) {
    float best = 6.0;
    for (int j = -6; j <= 6; j++) {
        for (int i = -6; i <= 6; i++) {
            float2 d = float2(float(i), float(j));
            if (length(d) < best && cov(at.x + d.x, at.y + d.y) < 0.5) best = length(d);
        }
    }
    return best;
}
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    // Kuwahara: the four squares around the pixel, the color of the calmest one
    float4 c0 = float4(0.0); float4 c1 = float4(0.0); float4 c2 = float4(0.0); float4 c3 = float4(0.0);
    float2 e0 = float2(0.0); float2 e1 = float2(0.0); float2 e2 = float2(0.0); float2 e3 = float2(0.0);
    // (all four at once: a loop over the whole field around the pixel is too large a program for AGSL)
    float2 at = float2(x, y);
    for (int j = 0; j <= 12; j++) {
        float fj = float(j);
        if (fj > br) break;
        for (int i = 0; i <= 12; i++) {
            float fi = float(i);
            if (fi > br) break;
            float2 d = float2(fi, fj); float2 m = float2(fi, -fj);
            gather(at - d, c0, e0);
            gather(at + m, c1, e1);
            gather(at - m, c2, e2);
            gather(at + d, c3, e3);
        }
    }
    float m0 = c0.a / e0.y; float v0 = e0.x / e0.y - m0 * m0;
    float m1 = c1.a / e1.y; float v1 = e1.x / e1.y - m1 * m1;
    float m2 = c2.a / e2.y; float v2 = e2.x / e2.y - m2 * m2;
    float m3 = c3.a / e3.y; float v3 = e3.x / e3.y - m3 * m3;
    float best = v0; float3 col = c0.rgb / e0.y;
    if (v1 < best) { best = v1; col = c1.rgb / e1.y; }
    if (v2 < best) { best = v2; col = c2.rgb / e2.y; }
    if (v3 < best) { best = v3; col = c3.rgb / e3.y; }
    if (water > 0.5) {
        // watercolor: pigment pools at the edges, paper shows through, a little grain
        float d = cov(x, y) > 0.5 ? edgeNear(at) : 0.0;
        float pool = 1.0 - clamp(d / 6.0, 0.0, 1.0);
        float grain = (vnoise(x * 0.35, y * 0.35, 11.0) - 0.5) * 30.0 / 255.0;
        col = (col + (paper.rgb - col) * 0.25) * (1.0 - 0.35 * pool * dark) + grain;
    }
    col = clamp(col, 0.0, 1.0);
    if (amt < 1.0) col = mix(s.rgb, col, amt);
    return outp(float4(col, s.a));
}"""

    private const val CROSSHATCH = HEAD + """
uniform float gap;
uniform float dark;
uniform float keep;
uniform float4 line;
uniform float2 off;
uniform float2 rot;
uniform float weight;
uniform float layers;
uniform float from;
uniform float4 paper;
bool onLine(float v) { return fract(v / gap) < weight; }
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float l = lumi(s.rgb) - from;
    float fx = x * rot.x + y * rot.y + off.x; float fy = y * rot.x - x * rot.y + off.y;
    float ink = 0.0;
    if (l < 0.85 && onLine(fx + fy)) ink = 1.0;
    if (layers > 1.5 && l < 0.6 && onLine(fx - fy + 1000.0)) ink = 1.0;
    if (layers > 2.5 && l < 0.4 && onLine(fx * 1.414)) ink = 1.0;
    if (layers > 3.5 && l < 0.22 && onLine(fy * 1.414)) ink = 1.0;
    float3 base = keep > 0.5 ? s.rgb : paper.rgb;
    return outp(float4(mix(base, line.rgb, ink * dark), s.a));
}"""

    private const val STAINED_GLASS = HEAD + """
uniform float cs;
uniform float lead;
uniform float kind;
uniform float sd;
uniform float4 leadCol;
uniform float spd;
uniform float tt;
uniform float2 org;
uniform float vary;
uniform float bulge;
half4 main(float2 p) {
    float x = floor(p.x) - org.x; float y = floor(p.y) - org.y;
    float4 s = px0(x + org.x, y + org.y);
    if (s.a <= 0.0) return half4(0);
    float sx = 0.0; float sy = 0.0; float seam = 0.0;
    if (abs(kind - 1.0) < 0.5) {
        float gx = floor(x / cs); float gy = floor(y / cs);
        sx = (gx + 0.5) * cs; sy = (gy + 0.5) * cs;
        seam = min(min(x - gx * cs, (gx + 1.0) * cs - x), min(y - gy * cs, (gy + 1.0) * cs - y));
    } else if (abs(kind - 3.0) < 0.5) {
        float u = (x + y) * 0.7071068; float v = (x - y) * 0.7071068;
        float gu = floor(u / cs); float gv = floor(v / cs);
        float cu = (gu + 0.5) * cs; float cv = (gv + 0.5) * cs;
        sx = (cu + cv) * 0.7071068; sy = (cu - cv) * 0.7071068;
        seam = min(min(u - gu * cs, (gu + 1.0) * cs - u), min(v - gv * cs, (gv + 1.0) * cs - v));
    } else if (abs(kind - 4.0) < 0.5) {
        float bw = cs * 1.5; float bh = cs * 0.75;
        float row = floor(y / bh);
        float shift = mod(row, 2.0) > 0.5 ? bw / 2.0 : 0.0;
        float gx = floor((x - shift) / bw);
        sx = (gx + 0.5) * bw + shift; sy = (row + 0.5) * bh;
        float lx = x - shift - gx * bw; float ly = y - row * bh;
        seam = min(min(lx, bw - lx), min(ly, bh - ly));
    } else if (abs(kind - 5.0) < 0.5) {
        float th = cs * 0.866;
        float b = y / th; float a = x / cs - b * 0.5;
        float ga = floor(a); float gb = floor(b);
        float fa = a - ga; float fb = b - gb;
        bool upper = fa + fb > 1.0;
        float m = upper ? 2.0 / 3.0 : 1.0 / 3.0;
        sx = (ga + m + (gb + m) * 0.5) * cs; sy = (gb + m) * th;
        seam = th * (upper ? min(min(1.0 - fa, 1.0 - fb), fa + fb - 1.0) : min(min(fa, fb), 1.0 - fa - fb));
    } else {
        float bd = 1e9; float bd2 = 1e9;
        if (abs(kind - 2.0) < 0.5) {
            // hexagons: nearest of two offset grids
            float hx = cs; float hy = cs * 0.866;
            float r0 = floor(y / hy);
            for (int a = -1; a <= 1; a++) {
                float rr = r0 + float(a);
                float o = mod(rr, 2.0) > 0.5 ? hx / 2.0 : 0.0;
                float c0 = floor((x - o) / hx);
                for (int b = -1; b <= 1; b++) {
                    float px = (c0 + float(b)) * hx + o + hx / 2.0; float py = rr * hy + hy / 2.0;
                    float d = (x - px) * (x - px) + (y - py) * (y - py);
                    if (d < bd) { bd2 = bd; bd = d; sx = px; sy = py; } else if (d < bd2) { bd2 = d; }
                }
            }
        } else {
            float gx = floor(x / cs); float gy = floor(y / cs);
            for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
                float cx = gx + float(k); float cy = gy + float(j);
                float px = (cx + 0.15 + 0.7 * hsh(cx, cy, sd)) * cs;
                float py = (cy + 0.15 + 0.7 * hsh(cx, cy, sd + 31.0)) * cs;
                float d = (x - px) * (x - px) + (y - py) * (y - py);
                if (d < bd) { bd2 = bd; bd = d; sx = px; sy = py; } else if (d < bd2) { bd2 = d; }
            }
        }
        seam = (sqrt(bd2) - sqrt(bd)) / 2.0;
    }
    float4 v = pxc(floor(sx + org.x), floor(sy + org.y));
    if (v.a <= 0.0) v = s;
    if (spd > 0.0) {
        // a shimmer of light moving over the panes
        float f = 0.85 + 0.3 * (0.5 + 0.5 * sin(T * (spd * tt + hsh(floor(sx), floor(sy), 5.0))));
        v = float4(clamp(v.rgb * f, 0.0, 1.0), 1.0);
    }
    if (vary > 0.0 || bulge > 0.0) {
        float f = (1.0 + vary * 1.2 * (hsh(floor(sx), floor(sy), 17.0) - 0.5)) * (1.0 - bulge * 0.7 * ((x - sx) + (y - sy)) / cs);
        v = float4(clamp(v.rgb * f, 0.0, 1.0), 1.0);
    }
    float k = clamp(lead - seam + 0.5, 0.0, 1.0);
    return outp(float4(mix(v.rgb, leadCol.rgb, k), s.a));
}"""

    private const val VISION = HEAD + """
uniform float kind;
uniform float amt;
uniform float nz;
uniform float stp;
uniform float4 heat[7];
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float l = lumi(s.rgb);
    float grain = (hsh(x, y, stp + 91.0) - 0.5) * nz;
    float3 v = float3(0.0);
    if (kind < 0.5) {
        float f = clamp(l + grain * 0.3, 0.0, 1.0) * 6.0;
        float k = clamp(floor(f), 0.0, 5.0);
        float4 lo = heat[0]; float4 hi = heat[1];
        for (int i = 0; i < 6; i++) { if (float(i) == k) { lo = heat[i]; hi = heat[i + 1]; } }
        v = mix(lo, hi, f - k).rgb;
    } else if (abs(kind - 1.0) < 0.5) {
        float dx = (x - size.x / 2.0) / size.x; float dy = (y - size.y / 2.0) / size.y;
        float vig = clamp(1.0 - (dx * dx + dy * dy) * 2.2, 0.0, 1.0);
        float g = clamp((l * 1.6 + 0.08 + grain * 0.6) * vig, 0.0, 1.0);
        v = float3(g * 90.0, g * 255.0, g * 70.0) / 255.0;
    } else {
        // the brightness blurred (two boxes of radius 3 = a triangle of radius 6)
        float sum = 0.0;
        for (int j = -6; j <= 6; j++) for (int i = -6; i <= 6; i++) {
            sum += (7.0 - abs(float(i))) * (7.0 - abs(float(j))) * lumi(pmc(x + float(i), y + float(j)).rgb);
        }
        float g = clamp((1.0 - l) * 0.8 + sum / 2401.0 * 0.6 + grain * 0.3, 0.0, 1.0);
        v = float3(g * 170.0, g * 220.0, g * 255.0) / 255.0;
    }
    return outp(float4(mix(s.rgb, v, amt), s.a));
}"""

    // ---- TransitionFx ------------------------------------------------------------------------------

    private const val DISSOLVE = HEAD + """
uniform float burn;
uniform float g;
uniform float edge;
uniform float4 col;
uniform float sd;
uniform float th;
half4 main(float2 p) {
    float x = floor(p.x); float y = floor(p.y);
    float4 s = px0(x, y);
    if (s.a <= 0.0) return half4(0);
    float n = burn > 0.5 ? pfbm(x / (g * 6.0), y / (g * 6.0), sd) : hsh(floor(x / g), floor(y / g), sd);
    if (n < th - edge) return outp(s);
    if (n < th) {
        float k = (th - n) / max(edge, 0.0001);
        if (burn > 0.5) {
            // charred just inside the burning edge, glowing at the edge itself
            float3 glow = mix(col.rgb, float3(1.0, 240.0 / 255.0, 160.0 / 255.0), (1.0 - k) * 0.6);
            return outp(float4(mix(glow, mix(s.rgb, float3(32.0, 16.0, 8.0) / 255.0, 0.7), k), s.a));
        }
        return outp(float4(mix(col.rgb, s.rgb, k), s.a));
    }
    return half4(0);
}"""

    /** Every source by name (for [GpuGen.selfCheck]). */
    private val SOURCES = mapOf(
        "adjust" to ADJUST, "threshold dither" to THRESHOLD_DITHER, "outline styled" to OUTLINE_STYLED,
        "pixel cells" to PIXEL_CELLS, "radial split" to RADIAL_SPLIT, "color split" to COLOR_SPLIT, "vhs" to VHS, "heat haze" to HEAT_HAZE,
        "polar" to POLAR, "rolling shutter" to ROLLING_SHUTTER, "displace" to DISPLACE, "caustics" to CAUSTICS,
        "glitter" to GLITTER, "chrome" to CHROME, "big eyes" to BIG_EYES, "halftone" to HALFTONE, "dither" to DITHER,
        "retro palette" to RETRO_PALETTE, "emboss" to EMBOSS, "sharpen" to SHARPEN, "sketch" to SKETCH, "toon" to TOON,
        "oil paint" to OIL_PAINT, "crosshatch" to CROSSHATCH, "stained glass" to STAINED_GLASS, "vision" to VISION,
        "dissolve" to DISSOLVE,
    )

    fun sources(): Map<String, String> = SOURCES.mapKeys { "pixelop ${it.key}" }

    // ---- Kotlin side: the shaders with their settings --------------------------------------------------

    private fun mk(name: String, w: Int, h: Int, setup: RuntimeShader.() -> Unit): RuntimeShader? =
        GpuPorts.make("pixelop $name", SOURCES.getValue(name)) {
            setFloatUniform("size", w.toFloat(), h.toFloat())
            setup()
        }

    /** An ARGB color int as a straight float4 0..1. */
    private fun RuntimeShader.col(name: String, c: Int) =
        setFloatUniform(name, ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, (c ushr 24) / 255f)

    /** ARGB colors as a float4 array of [n] entries (the rest 0). */
    private fun RuntimeShader.cols(name: String, cs: IntArray, n: Int) = setFloatUniform(name, FloatArray(n * 4).also { a ->
        for (i in 0 until minOf(n, cs.size)) {
            val c = cs[i]
            a[i * 4] = ((c shr 16) and 0xFF) / 255f; a[i * 4 + 1] = ((c shr 8) and 0xFF) / 255f
            a[i * 4 + 2] = (c and 0xFF) / 255f; a[i * 4 + 3] = (c ushr 24) / 255f
        }
    })

    private fun b(v: Boolean) = if (v) 1f else 0f

    /** Adjust with vibrance / gamma: [cm] (applied to straight colors), then the gamma exponent [g], then [vib]. */
    fun adjust(cm: ColorMatrix, g: Float, vib: Float, w: Int, h: Int) = mk("adjust", w, h) {
        val a = cm.array
        setFloatUniform("mr", a[0], a[1], a[2], a[3]); setFloatUniform("mg", a[5], a[6], a[7], a[8])
        setFloatUniform("mb", a[10], a[11], a[12], a[13]); setFloatUniform("ma", a[15], a[16], a[17], a[18])
        setFloatUniform("moff", a[4] / 255f, a[9] / 255f, a[14] / 255f, a[19] / 255f)
        setFloatUniform("gam", g); setFloatUniform("vib", vib)
    }

    fun thresholdDither(lv: Float, spread: Float, dark: Int, light: Int, w: Int, h: Int) = mk("threshold dither", w, h) {
        setFloatUniform("lv", lv); setFloatUniform("spread", spread); col("dark", dark); col("light", light)
    }

    /** Null also when the ring reaches farther than [MAX_DIST] (drawn on the CPU). */
    fun outlineStyled(wd: Float, style: Int, color: Int, sp: Int, t: Float, cx: Float, cy: Float, period: Float, step: Int, w: Int, h: Int): RuntimeShader? {
        val rmax = kotlin.math.ceil((if (style == 3) wd * 1.45f else wd) + 0.5f)
        if (rmax > MAX_DIST) return null
        return mk("outline styled", w, h) {
            setFloatUniform("wd", wd); setFloatUniform("style", style.toFloat()); col("col", color)
            setFloatUniform("spd", sp.toFloat()); setFloatUniform("tt", t); setFloatUniform("ctr", cx, cy)
            setFloatUniform("period", period); setFloatUniform("nseed", step.toFloat()); setFloatUniform("rmax", rmax)
        }
    }

    fun pixelCells(cell: Float, shape: Int, gap: Float, ca: Float, sa: Float, wide: Float, mx: Float, my: Float, w: Int, h: Int) = mk("pixel cells", w, h) {
        setFloatUniform("rot", ca, sa); setFloatUniform("wide", wide); setFloatUniform("mid", mx, my)
        setFloatUniform("cell", cell); setFloatUniform("shape", shape.toFloat()); setFloatUniform("gap", gap)
    }

    fun colorSplit(dx: Float, dy: Float, radial: Float, cx: Float, cy: Float, k: FloatArray, w: Int, h: Int) = mk("color split", w, h) {
        setFloatUniform("d", dx, dy); setFloatUniform("radial", radial); setFloatUniform("ctr", cx, cy); setFloatUniform("k", k[0], k[1], k[2])
    }

    fun radialSplit(d: Float, cx: Float, cy: Float, rad: Float, w: Int, h: Int) = mk("radial split", w, h) {
        setFloatUniform("dd", d); setFloatUniform("ctr", cx, cy); setFloatUniform("rad", rad)
    }

    fun vhs(bleed: Int, noise: Float, track: Float, barY: Float, barH: Float, step: Int, w: Int, h: Int) = mk("vhs", w, h) {
        setFloatUniform("bleed", bleed.toFloat()); setFloatUniform("nz", noise); setFloatUniform("track", track)
        setFloatUniform("barY", barY); setFloatUniform("barH", barH); setFloatUniform("stp", GpuPorts.seedF(step))
    }

    fun heatHaze(ax: Float, ay: Float, f: Float, ph: Float, w: Int, h: Int, ox: Float, oy: Float) = mk("heat haze", w, h) {
        setFloatUniform("org", ox, oy)
        setFloatUniform("amp", ax, ay); setFloatUniform("f", f); setFloatUniform("ph", ph)
    }

    fun polar(inverse: Boolean, bd: android.graphics.RectF, rad: Float, rot: Float, cx: Float, cy: Float, wraps: Int, w: Int, h: Int) = mk("polar", w, h) {
        setFloatUniform("wraps", wraps.toFloat())
        setFloatUniform("inv", b(inverse)); setFloatUniform("bnd", bd.left, bd.top, bd.right, bd.bottom)
        setFloatUniform("rad", rad); setFloatUniform("rot", rot); setFloatUniform("ctr", cx, cy)
    }

    fun rollingShutter(a: Float, ph: Float, jello: Boolean, cy: Float, cols: Boolean, waves: Float, w: Int, h: Int, from: Float, long: Float) = mk("rolling shutter", w, h) {
        setFloatUniform("from", from); setFloatUniform("lines", long)
        setFloatUniform("cols", b(cols)); setFloatUniform("waves", waves)
        setFloatUniform("amp", a); setFloatUniform("ph", ph); setFloatUniform("jello", b(jello)); setFloatUniform("cy", cy)
    }

    fun displace(amp: Float, sc: Float, ph: Float, kind: Int, cx: Float, cy: Float, w: Int, h: Int, ox: Float, oy: Float, tc: Float, ts: Float, pc: Float, ps: Float, wide: Float, spokes: Float) = mk("displace", w, h) {
        setFloatUniform("rot", pc, ps); setFloatUniform("wide", wide); setFloatUniform("spokes", spokes)
        setFloatUniform("push", tc, ts)
        setFloatUniform("org", ox, oy)
        setFloatUniform("amp", amp); setFloatUniform("sc", sc); setFloatUniform("ph", ph)
        setFloatUniform("kind", kind.toFloat()); setFloatUniform("ctr", cx, cy)
    }

    fun caustics(f: Float, ph: Float, color: Int, amt: Float, tint: Float, w: Int, h: Int, deep: Int, thin: Float, ca: Float, sa: Float) = mk("caustics", w, h) {
        setFloatUniform("f", f); setFloatUniform("ph", ph); col("col", color); setFloatUniform("amt", amt); setFloatUniform("tint", tint)
        col("deep", deep); setFloatUniform("thin", thin); setFloatUniform("turn", ca, sa)
    }

    fun glitter(g: Float, density: Float, sp: Int, t: Float, color: Int, amt: Float, seed: Int, w: Int, h: Int) = mk("glitter", w, h) {
        setFloatUniform("g", g); setFloatUniform("density", density); setFloatUniform("spd", sp.toFloat()); setFloatUniform("tt", t)
        col("col", color); setFloatUniform("amt", amt); setFloatUniform("sd", GpuPorts.seedF(seed))
    }

    fun chrome(bands: Int, shift: Float, tint: Int, amt: Float, lut: IntArray, w: Int, h: Int) = mk("chrome", w, h) {
        setFloatUniform("bands", bands.toFloat()); setFloatUniform("shift", shift); col("tint", tint)
        setFloatUniform("amt", amt); cols("lut", lut, 6)
    }

    fun bigEyes(lx: Float, ly: Float, rx: Float, ry: Float, r: Float, e: Float, w: Int, h: Int) = mk("big eyes", w, h) {
        setFloatUniform("le", lx, ly); setFloatUniform("re", rx, ry)
        setFloatUniform("rad", r); setFloatUniform("ex", e)
    }

    fun halftone(cs: Float, kind: Int, keep: Boolean, ink: Int, paper: Int, ang: Float, cx: Float, cy: Float, grid: Int, gain: Float, flip: Boolean, line: Int?, wide: Float, w: Int, h: Int, gx: Float = 1f, gy: Float = 1f) = mk("halftone", w, h) {
        setFloatUniform("gridBy", gx, gy)
        ShapeField.setShape(this, com.subspace.stickerlab.data.ParamPick.of(kind.toFloat())); ShapeField.setTrail(this, line)
        setFloatUniform("lineOn", b(line != null)); setFloatUniform("lineWide", wide)
        setFloatUniform("gain", gain); setFloatUniform("flip", b(flip))
        setFloatUniform("grid", grid.toFloat())
        setFloatUniform("cs", cs); setFloatUniform("kind", kind.toFloat()); setFloatUniform("keep", b(keep))
        col("ink", ink); col("paper", paper); setFloatUniform("ang0", ang); setFloatUniform("ctr", cx, cy)
    }

    fun dither(n: Int, pat: Int, levels: Int, two: Boolean, dark: Int, light: Int, sc: Float, strength: Float, off: Float, w: Int, h: Int) = mk("dither", w, h) {
        setFloatUniform("str", strength); setFloatUniform("off", off)
        setFloatUniform("pat", pat.toFloat())
        setFloatUniform("n", n.toFloat()); setFloatUniform("levels", levels.toFloat()); setFloatUniform("two", b(two))
        col("dark", dark); col("light", light); setFloatUniform("sc", sc)
    }

    /** Null for palettes of more than 16 colors. */
    fun retroPalette(pal: IntArray, dith: Boolean, sc: Float, strength: Float, w: Int, h: Int): RuntimeShader? {
        if (pal.size > 16) return null
        return mk("retro palette", w, h) {
            cols("pal", pal, 16); setFloatUniform("npal", pal.size.toFloat()); setFloatUniform("dith", b(dith))
            setFloatUniform("sc", sc); setFloatUniform("spread", 1f / pal.size * strength)
        }
    }

    /** The flat emboss only (the bevel needs the distance to the edge: drawn on the CPU). */
    fun emboss(lx: Float, ly: Float, depth: Float, w: Int, h: Int) = mk("emboss", w, h) {
        setFloatUniform("ldir", lx, ly); setFloatUniform("depth", depth)
    }

    /** Null for blur radii above 5. */
    fun sharpen(amt: Float, r: Int, only: Int, gray: Boolean, w: Int, h: Int): RuntimeShader? {
        if (r > 5) return null
        return mk("sharpen", w, h) { setFloatUniform("amt", amt); setFloatUniform("br", r.toFloat()); setFloatUniform("only", only.toFloat()); setFloatUniform("gray", b(gray)) }
    }

    /** [ox], [oy]: the wiggle (the picture moved by whole pixels); [width]: the line width as on the CPU. */
    fun sketch(kind: Int, amt: Float, line: Int, paper: Int, width: Int, least: Float, shading: Float, ox: Int, oy: Int, w: Int, h: Int): RuntimeShader? {
        if (width / 2 > 2) return null
        return mk("sketch", w, h) {
            setFloatUniform("least", least); setFloatUniform("shading", shading)
            setFloatUniform("wig", ox.toFloat(), oy.toFloat()); setFloatUniform("rd", (width / 2).toFloat())
            setFloatUniform("kind", kind.toFloat()); setFloatUniform("amt", amt); col("line", line); col("paper", paper)
        }
    }

    fun toon(n: Int, strength: Float, line: Int, width: Int, shadow: Int, w: Int, h: Int): RuntimeShader? {
        if (width / 2 > 2) return null
        return mk("toon", w, h) {
            setFloatUniform("wig", 0f, 0f); setFloatUniform("rd", (width / 2).toFloat())
            setFloatUniform("n", n.toFloat()); setFloatUniform("strength", strength); col("line", line); col("shadow", shadow)
        }
    }

    fun oilPaint(r: Int, water: Boolean, amt: Float, paper: Int, dark: Float, w: Int, h: Int): RuntimeShader? {
        if (r > 12) return null
        return mk("oil paint", w, h) { setFloatUniform("br", r.toFloat()); setFloatUniform("water", b(water)); setFloatUniform("amt", amt); col("paper", paper); setFloatUniform("dark", dark) }
    }

    fun crosshatch(sp: Float, dark: Float, keep: Boolean, line: Int, ox: Float, oy: Float, ca: Float, sa: Float, weight: Float, layers: Int, from: Float, paper: Int, w: Int, h: Int) = mk("crosshatch", w, h) {
        setFloatUniform("layers", layers.toFloat()); setFloatUniform("from", from); col("paper", paper)
        setFloatUniform("rot", ca, sa); setFloatUniform("weight", weight)
        setFloatUniform("gap", sp); setFloatUniform("dark", dark); setFloatUniform("keep", b(keep)); col("line", line)
        setFloatUniform("off", ox, oy)
    }

    fun stainedGlass(cs: Float, lead: Float, kind: Int, seed: Int, leadCol: Int, sp: Int, t: Float, w: Int, h: Int, ox: Int, oy: Int, vary: Float, bulge: Float) = mk("stained glass", w, h) {
        setFloatUniform("vary", vary); setFloatUniform("bulge", bulge)
        setFloatUniform("org", ox.toFloat(), oy.toFloat())
        setFloatUniform("cs", cs); setFloatUniform("lead", lead); setFloatUniform("kind", kind.toFloat())
        setFloatUniform("sd", GpuPorts.seedF(seed)); col("leadCol", leadCol); setFloatUniform("spd", sp.toFloat()); setFloatUniform("tt", t)
    }

    fun vision(kind: Int, amt: Float, nz: Float, step: Int, heat: IntArray, w: Int, h: Int) = mk("vision", w, h) {
        setFloatUniform("kind", kind.toFloat()); setFloatUniform("amt", amt); setFloatUniform("nz", nz)
        setFloatUniform("stp", GpuPorts.seedF(step)); cols("heat", heat, 7)
    }

    fun dissolve(burn: Boolean, g: Float, edge: Float, color: Int, seed: Int, th: Float, w: Int, h: Int) = mk("dissolve", w, h) {
        setFloatUniform("burn", b(burn)); setFloatUniform("g", g); setFloatUniform("edge", edge); col("col", color)
        setFloatUniform("sd", GpuPorts.seedF(seed)); setFloatUniform("th", th)
    }
}
