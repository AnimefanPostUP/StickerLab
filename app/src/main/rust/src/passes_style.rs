//! GenFxStyle.kt passes (ids 1xx). See passes.rs for the porting rules.

use crate::passes::*;

pub const ENAMEL_PIN: i32 = 101;
pub const NEON_EDGES: i32 = 102;
pub const NEON_TUBE: i32 = 103;
pub const GOLD: i32 = 104;
pub const BRUSHED_METAL: i32 = 105;
pub const PLASTIC: i32 = 106;
pub const CLAY: i32 = 107;
pub const HARD_CANDY: i32 = 108;
pub const GUMMY: i32 = 109;
pub const WOOD: i32 = 110;
pub const MARBLE: i32 = 111;
pub const FELT: i32 = 112;
pub const LEATHER: i32 = 113;
pub const PUFFY: i32 = 114;
pub const WET_GLOSS: i32 = 115;
pub const SOAP_BUBBLE: i32 = 116;
pub const CROSS_STITCH: i32 = 117;
pub const TOY_BRICKS: i32 = 118;
pub const KNIT: i32 = 119;
pub const POINTILLISM: i32 = 120;
pub const BRUSH_STROKES: i32 = 121;
pub const CMYK_HALFTONE: i32 = 122;
pub const STIPPLE: i32 = 123;
pub const PIXEL_ART: i32 = 124;
pub const POP_QUAD: i32 = 125;
pub const LOW_POLY: i32 = 126;
pub const RUBBER_STAMP: i32 = 127;
pub const BLUEPRINT: i32 = 128;
pub const CHALK: i32 = 129;
pub const CONTOUR_LINES: i32 = 130;
pub const INK_WASH: i32 = 131;

pub fn run(id: i32, a: &Args, src: &[i32], dst: &mut [i32]) -> bool {
    match id {
        ENAMEL_PIN => enamel_pin(a, src, dst),
        NEON_EDGES => neon_edges(a, src, dst),
        NEON_TUBE => neon_tube(a, src, dst),
        GOLD => gold(a, src, dst),
        BRUSHED_METAL => brushed_metal(a, src, dst),
        PLASTIC => plastic(a, src, dst),
        CLAY => clay(a, src, dst),
        HARD_CANDY => hard_candy(a, src, dst),
        GUMMY => gummy(a, src, dst),
        WOOD => wood(a, src, dst),
        MARBLE => marble(a, src, dst),
        FELT => felt(a, src, dst),
        LEATHER => leather(a, src, dst),
        PUFFY => puffy(a, src, dst),
        WET_GLOSS => wet_gloss(a, src, dst),
        SOAP_BUBBLE => soap_bubble(a, src, dst),
        CROSS_STITCH => cross_stitch(a, src, dst),
        TOY_BRICKS => toy_bricks(a, src, dst),
        KNIT => knit(a, src, dst),
        POINTILLISM => pointillism(a, src, dst),
        BRUSH_STROKES => brush_strokes(a, src, dst),
        CMYK_HALFTONE => cmyk_halftone(a, src, dst),
        STIPPLE => stipple(a, src, dst),
        PIXEL_ART => pixel_art(a, src, dst),
        POP_QUAD => pop_quad(a, src, dst),
        LOW_POLY => low_poly(a, src, dst),
        RUBBER_STAMP => rubber_stamp(a, src, dst),
        BLUEPRINT => blueprint(a, src, dst),
        CHALK => chalk(a, src, dst),
        CONTOUR_LINES => contour_lines(a, src, dst),
        INK_WASH => ink_wash(a, src, dst),
        _ => return false,
    }
    true
}

const WHITE: i32 = -1; // 0xFFFFFFFF
const BLACK: i32 = 0xFF000000u32 as i32;

// ---- Gx helpers used here (GenFxCore.kt / GenFxStyle.kt) --------------------------------------

/// Gx.hash: hash01(a, b, c + seed).
#[inline] fn ghash(a: i32, b: i32, c: i32, seed: i32) -> f32 { hash01(a, b, c.wrapping_add(seed)) }
/// Gx.noise: Px.noise(x, y, seed + s).
#[inline] fn gnoise(x: f32, y: f32, s: i32, seed: i32) -> f32 { noise(x, y, seed.wrapping_add(s)) }
/// Gx.fbm: Px.fbm(x, y, seed + s).
#[inline] fn gfbm(x: f32, y: f32, s: i32, seed: i32) -> f32 { fbm(x, y, seed.wrapping_add(s)) }
/// Gx.at: 0 outside.
#[inline] fn gat(src: &[i32], w: usize, h: usize, x: i32, y: i32) -> i32 { at(src, w, h, x, y, false) }

/// Px.lums(src, alphaWeighted = true).
fn lums_aw(src: &[i32]) -> Vec<f32> { src.iter().map(|&v| lum(v) * ca(v) as f32 / 255.0).collect() }

/// Gx.fromHsv
fn from_hsv(hh: f32, s: f32, v: f32, a: i32) -> i32 {
    let hx = fr(hh) * 6.0;
    let k = kfloor(hx) as i32;
    let f = hx - k as f32;
    let vv = cl(v);
    let ss = cl(s);
    let p0 = vv * (1.0 - ss);
    let q = vv * (1.0 - ss * f);
    let tt = vv * (1.0 - ss * (1.0 - f));
    match k % 6 {
        0 => rgb(a, vv, tt, p0),
        1 => rgb(a, q, vv, p0),
        2 => rgb(a, p0, vv, tt),
        3 => rgb(a, p0, q, vv),
        4 => rgb(a, tt, p0, vv),
        _ => rgb(a, vv, p0, q),
    }
}

/// Gx.grad3
fn grad3(v: f32, a: i32, b: i32, c: i32) -> i32 {
    if v < 0.5 { mix(a, b, v * 2.0) } else { mix(b, c, v * 2.0 - 2.0 * 0.5) }
}

/// turnsOf (GenFxCore.kt): atan2 as turns 0..1.
fn turns_of(y: f32, x: f32) -> f32 {
    let a = (y as f64).atan2(x as f64) as f32 / TAU;
    if a < 0.0 { a + 1.0 } else { a }
}

/// Gx.vor: (nearest, second nearest − nearest, id 0..1).
fn vor(x: f32, y: f32, size: f32, s: i32, seed: i32) -> [f32; 3] {
    let gx = x / size;
    let gy = y / size;
    let ix = kfloor(gx) as i32;
    let iy = kfloor(gy) as i32;
    let (mut f1, mut f2, mut id) = (9f32, 9f32, 0f32);
    for j in -1..=1 {
        for k in -1..=1 {
            let ax = ix.wrapping_add(k);
            let ay = iy.wrapping_add(j);
            let px = ax as f32 + 0.15 + 0.7 * ghash(ax, ay, s, seed);
            let py = ay as f32 + 0.15 + 0.7 * ghash(ax, ay, s + 1, seed);
            let d = ksqrt((gx - px) * (gx - px) + (gy - py) * (gy - py));
            if d < f1 {
                f2 = f1;
                f1 = d;
                id = ghash(ax, ay, s + 2, seed);
            } else if d < f2 {
                f2 = d;
            }
        }
    }
    [f1, f2 - f1, id]
}

/// Gx.blockAvg: alpha-weighted average of the s × s block at (x0, y0); alpha = coverage.
fn block_avg(src: &[i32], w: usize, h: usize, x0: i32, y0: i32, s: i32) -> i32 {
    let (mut sa, mut sr, mut sg, mut sb) = (0f32, 0f32, 0f32, 0f32);
    let mut cnt = 0i32;
    let st = 1.max(s / 6);
    let mut yy = y0;
    while yy < (h as i32).min(y0 + s) {
        let mut xx = x0;
        while xx < (w as i32).min(x0 + s) {
            if xx >= 0 && yy >= 0 {
                let v = src[yy as usize * w + xx as usize];
                let al = ca(v) as f32;
                sa += al;
                sr += cr(v) as f32 * al;
                sg += cg(v) as f32 * al;
                sb += cb(v) as f32 * al;
            }
            cnt += 1;
            xx += st;
        }
        yy += st;
    }
    if sa <= 0.5 || cnt == 0 { return 0; }
    (round_to_int(sa / cnt as f32).clamp(0, 255) << 24)
        | (round_to_int(sr / sa).clamp(0, 255) << 16)
        | (round_to_int(sg / sa).clamp(0, 255) << 8)
        | round_to_int(sb / sa).clamp(0, 255)
}

/// cellsOf (GenFxStyle.kt): blockAvg of every s × s block, row by row, cellsW across.
fn cells_of(src: &[i32], w: usize, h: usize, s: i32) -> (Vec<i32>, i32) {
    let gw = (w as i32 + s - 1) / s;
    let gh = (h as i32 + s - 1) / s;
    let cells = (0..gw * gh).map(|k| block_avg(src, w, h, (k % gw) * s, (k / gw) * s, s)).collect();
    (cells, gw)
}

// ---- passes ----------------------------------------------------------------------------------

/// ENAMEL_PIN. ints: levels, speed, metal color; floats: border width, t, bounds w + h.
fn enamel_pin(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (lv, sp, metal) = (a.i(0), a.i(1), a.i(2));
    let (bw, t, bsum) = (a.f(0), a.f(1), a.f(2));
    let (ox, oy) = (a.f(3) as usize, a.f(4) as usize);
    let q = |v: f32| -> f32 { round_to_int(v * (lv - 1) as f32) as f32 / (lv as f32 - 1.0) };
    let d_in = distance(src, w, h, false, bw * 2.0);
    let post: Vec<i32> = src.iter().map(|&c| rgb(ca(c), q(rf(c)), q(gf(c)), q(bf(c)))).collect();
    let e = edges(&lums(&post), w, h);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let glint = if sp == 0 {
                0.0
            } else {
                let v = (fr((x as i32 - ox as i32 + y as i32 - oy as i32) as f32 / bsum - sp as f32 * t) - 0.5) * 12.0;
                kexp(-(v * v)) * 0.5
            };
            dst[i] = if d_in[i] < bw || e[i] > 0.15 {
                let k = 0.75 + 0.35 * ksin(d_in[i] / bw * PIF);
                rgb(ca(c), rf(metal) * k + glint, gf(metal) * k + glint, bf(metal) * k + glint)
            } else {
                rgb(ca(c), rf(post[i]) + glint, gf(post[i]) + glint, bf(post[i]) + glint)
            };
        }
    }
}

/// NEON_EDGES. ints: glow radius r, speed; floats: dark, u, t, the frame's left and top.
fn neon_edges(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (r, sp) = (a.i(0), a.i(1));
    let (dk, u, t) = (a.f(0), a.f(1), a.f(2));
    let (fl, ft) = (a.f(3), a.f(4));
    let e = edges(&lums_aw(src), w, h);
    let gl = blur(&e, w, h, r);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            let ev = cl(e[i] * 1.5 + gl[i] * 3.0);
            if ev < 0.01 && ca(c) == 0 { continue; }
            let neon = from_hsv((x as f32 - fl) / u * 0.6 + (y as f32 - ft) / u * 0.3 - sp as f32 * t, 0.9, 1.0, 255);
            let body = rgb(255, rf(c) * (1.0 - dk), gf(c) * (1.0 - dk), bf(c) * (1.0 - dk));
            let out = rgb(255, rf(body) + rf(neon) * ev, gf(body) + gf(neon) * ev, bf(body) + bf(neon) * ev);
            dst[i] = with_a(out, ca(c).max((ev * 255.0) as i32));
        }
    }
}

/// NEON_TUBE. ints: tube color; floats: tube width tw, glow gp, dark, on (flicker level).
fn neon_tube(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let tube = a.i(0);
    let (tw, gp, dk, on) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let d_in = distance(src, w, h, false, tw * 4.0);
    let d_out = distance(src, w, h, true, gp * 4.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            let sd = if ca(c) >= 128 { -d_in[i] } else { d_out[i] };
            let cv = (sd + tw) / (tw * 0.55);
            let core = kexp(-(cv * cv));
            let glow = (kexp(-(0f32.max(sd)) / gp) * 0.55 + kexp(-(sd + tw).abs() / (tw * 3.0)) * 0.3) * on;
            let lit = mix(tube, WHITE, core * 0.7);
            let ii = core * on + glow;
            if ca(c) > 0 {
                let k = 1.0 - dk;
                dst[i] = rgb(ca(c), rf(c) * k + rf(lit) * ii, gf(c) * k + gf(lit) * ii, bf(c) * k + bf(lit) * ii);
            } else if glow > 0.01 {
                dst[i] = with_a(lit, (cl(glow) * 255.0) as i32);
            }
        }
    }
}

/// GOLD. ints: none; floats: bevel px, light deg, amount.
fn gold(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (bv, ld, amt) = (a.f(0), a.f(1), a.f(2));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let nv = normal(&hg, w, h, x, y, bv);
            let d = diffuse(&nv, ld, 0.7);
            let s = specular(&nv, ld, 30.0, 0.7);
            let tone = cl(0.15 + 0.6 * d + 0.35 * (lum(c) - 0.5));
            let g = grad3(tone, 0xFF5C3A00u32 as i32, 0xFFD4A017u32 as i32, 0xFFFFF1B0u32 as i32);
            dst[i] = mix_rgb(c, rgb(255, rf(g) + s, gf(g) + s, bf(g) + s * 0.8), amt);
        }
    }
}

/// BRUSHED_METAL. ints: tint, speed, seed; floats: bevel px, cos(angle), sin(angle), u, t,
/// bounds.height() + 1, amount.
fn brushed_metal(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (tint, sp, seed) = (a.i(0), a.i(1), a.i(2));
    let (bv, cs, sn, u, t, bh1, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    let (ox, oy) = (a.f(7) as i32, a.f(8) as i32);
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (px, py) = (x as i32 - ox, y as i32 - oy);
            let (xf, yf) = (px as f32, py as f32);
            let along = xf * cs + yf * sn;
            let across = (-px) as f32 * sn + yf * cs;
            let streak = gnoise(along / u * 3.0, across / u * 160.0, 0, seed) * 0.7 + ghash(across as i32, 0, 3, seed) * 0.3;
            let nv = normal(&hg, w, h, x, y, bv);
            let d = diffuse(&nv, -120.0, 0.7);
            let band = if sp == 0 {
                0.0
            } else {
                let v = (fr(across / bh1 - sp as f32 * t) - 0.5) * 6.0;
                kexp(-(v * v))
            };
            let v = cl(0.35 + 0.25 * (streak - 0.5) + 0.35 * d + 0.25 * band + 0.15 * (lum(c) - 0.5));
            dst[i] = mix_rgb(c, rgb(255, v * rf(tint), v * gf(tint), v * bf(tint)), amt);
        }
    }
}

/// PLASTIC. ints: none; floats: bevel px, light deg, amount.
fn plastic(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (bv, ld, amt) = (a.f(0), a.f(1), a.f(2));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let nv = normal(&hg, w, h, x, y, bv);
            let k = 0.55 + 0.6 * diffuse(&nv, ld, 0.7);
            let s = specular(&nv, ld, 45.0, 0.7) * 0.9;
            let b0 = sat(c, 1.2);
            dst[i] = mix_rgb(c, rgb(255, rf(b0) * k + s, gf(b0) * k + s, bf(b0) * k + s), amt);
        }
    }
}

/// CLAY. ints: seed; floats: bevel px, light deg, bump, f1x, f1y, u, amount.
fn clay(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (bv, ld, bump, f1x, f1y, u, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let mut nv = normal(&hg, w, h, x, y, bv);
            let bx = (gnoise(xf / u * 30.0, yf / u * 30.0, 0, seed) - 0.5) * bump;
            let by = (gnoise(xf / u * 30.0, yf / u * 30.0, 9, seed) - 0.5) * bump;
            nv[0] += bx;
            nv[1] += by;
            let d = diffuse(&nv, ld, 0.7);
            let fd = ksqrt((xf - f1x) * (xf - f1x) + (yf - f1y) * (yf - f1y));
            let print = 0.05 * ksin(fd / (0.005 * u) * TAU) * kexp(-fd / (0.07 * u));
            let k = 0.5 + 0.6 * d + print;
            let b0 = sat(c, 0.85);
            dst[i] = mix_rgb(c, rgb(255, rf(b0) * k + 0.03, gf(b0) * k + 0.03, bf(b0) * k), amt);
        }
    }
}

/// HARD_CANDY. ints: stripe count, speed; floats: bevel px, stripes, cx, cy, u, t.
fn hard_candy(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (cnt, sp) = (a.i(0), a.i(1));
    let (bv, stp, cx, cy, u, t) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let nv = normal(&hg, w, h, x, y, bv);
            let s = specular(&nv, -135.0, 70.0, 0.7) * 1.2 + specular(&nv, 45.0, 20.0, 0.7) * 0.15;
            let dd = ksqrt((xf - cx) * (xf - cx) + (yf - cy) * (yf - cy));
            let stripe = sm(0.4, 0.6, 0.5 + 0.5 * ksin(TAU * (turns_of(yf - cy, xf - cx) * cnt as f32 + dd / (0.15 * u) - sp as f32 * t)));
            let b0 = sat(c, 1.35);
            let k = 0.65 + 0.5 * hg[i];
            let body = mix_rgb(rgb(255, rf(b0) * k, gf(b0) * k, bf(b0) * k), WHITE, stripe * stp * 0.75);
            dst[i] = rgb(ca(c), rf(body) + s, gf(body) + s, bf(body) + s);
        }
    }
}

/// GUMMY. ints: seed; floats: bevel px, clear, sugar.
fn gummy(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (bv, clr, sug) = (a.f(0), a.f(1), a.f(2));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let nv = normal(&hg, w, h, x, y, bv);
            let s = specular(&nv, -135.0, 50.0, 0.7) * 0.8;
            let b0 = sat(c, 1.3);
            let k = 0.7 + 0.45 * hg[i];
            let grain = if ghash(x as i32, y as i32, 2, seed) > 1.0 - sug * 0.25 { 0.35 } else { 0.0 };
            let al = (ca(c) as f32 * (1.0 - clr * (0.3 + 0.6 * hg[i]))) as i32;
            dst[i] = rgb(al, rf(b0) * k + s + grain, gf(b0) * k + s + grain, bf(b0) * k + s + grain);
        }
    }
}

/// WOOD. ints: seed; floats: ring px rp, bevel px, ox, oy, u, amount.
fn wood(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (rp, bv, ox, oy, u, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let dd = ksqrt((xf - ox) * (xf - ox) * 0.25 + (yf - oy) * (yf - oy) * 4.0);
            let v = fr(dd / rp + 0.8 * gnoise(xf / u * 2.0, yf / u * 8.0, 0, seed));
            let fine = gnoise(xf / u * 4.0, yf / u * 120.0, 5, seed);
            let wd = grad3(cl(0.3 + 0.45 * v * v + 0.25 * fine), 0xFF5D3A1Au32 as i32, 0xFFA0683Au32 as i32, 0xFFE2B07Au32 as i32);
            let k = (0.55 + 0.6 * lum(c)) * (0.8 + 0.3 * diffuse(&normal(&hg, w, h, x, y, bv), -135.0, 0.7));
            dst[i] = mix_rgb(c, rgb(255, rf(wd) * k, gf(wd) * k, bf(wd) * k), amt);
        }
    }
}

/// MARBLE. ints: tint, seed; floats: vein size vs, bevel px, amount.
fn marble(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (tint, seed) = (a.i(0), a.i(1));
    let (vs, bv, amt) = (a.f(0), a.f(1), a.f(2));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let v = ksin(TAU * ((xf * 0.7 + yf * 0.3) / vs + 2.0 * gfbm(xf / (vs * 0.6), yf / (vs * 0.6), 0, seed))).abs();
            let vein = kpow(1.0 - v, 10.0);
            let base = mix(tint, 0xFF5E5E66u32 as i32, vein * 0.9);
            let nv = normal(&hg, w, h, x, y, bv);
            let k = (0.6 + 0.45 * lum(c)) * (0.85 + 0.2 * diffuse(&nv, -135.0, 0.7));
            let s = specular(&nv, -135.0, 60.0, 0.7) * 0.5;
            dst[i] = mix_rgb(c, rgb(255, rf(base) * k + s, gf(base) * k + s, bf(base) * k + s), amt);
        }
    }
}

/// FELT. ints: seed; floats: edge px, u, amount.
fn felt(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (edge, u, amt) = (a.f(0), a.f(1), a.f(2));
    let d_in = distance(src, w, h, false, edge * 2.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xi, yi) = (x as i32, y as i32);
            let fib = 0.82 + 0.25 * gnoise(x as f32 / u * 220.0, y as f32 / u * 220.0, 0, seed) + 0.08 * ghash(xi, yi, 0, seed);
            let k = lerp(1.0, fib, amt);
            let b0 = sat(mix_rgb(c, WHITE, 0.06), 0.85);
            let al = if d_in[i] < edge {
                ca(c) as f32 * cl(d_in[i] / edge + (ghash(xi, yi, 7, seed) - 0.5) * 1.2)
            } else {
                ca(c) as f32
            };
            dst[i] = rgb(al as i32, rf(b0) * k, gf(b0) * k, bf(b0) * k);
        }
    }
}

/// LEATHER. ints: stitch (0/1), thread color, seed; floats: grain size gs, stitch inset sd, u, amount.
fn leather(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (stitch, thread, seed) = (a.b(0), a.i(1), a.i(2));
    let (gs, sd, u, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let d_in = distance(src, w, h, false, sd * 2.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let o = vor(x as f32, y as f32, gs, 0, seed);
            let k = lerp(1.0, 0.68 + 0.32 * sm(0.0, 0.25, o[1]) + 0.1 * (o[2] - 0.5), amt);
            let st = stitch && (d_in[i] - sd).abs() < 0.004 * u && fr((x + y) as i32 as f32 / (0.02 * u)) < 0.6;
            dst[i] = if st { thread } else { rgb(ca(c), rf(c) * k * 0.85, gf(c) * k * 0.82, bf(c) * k * 0.8) };
        }
    }
}

/// PUFFY. ints: none; floats: bevel px, light deg, amount.
fn puffy(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (bv, ld, amt) = (a.f(0), a.f(1), a.f(2));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let nv = normal(&hg, w, h, x, y, bv * 0.6);
            let k = 0.4 + 0.75 * diffuse(&nv, ld, 0.7);
            let s = specular(&nv, ld, 25.0, 0.7) * 0.85;
            dst[i] = mix_rgb(c, rgb(255, rf(c) * k + s, gf(c) * k + s, bf(c) * k + s), amt);
        }
    }
}

/// WET_GLOSS. ints: speed, seed; floats: drop size s, density, bevel px, t.
fn wet_gloss(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (sp, seed) = (a.i(0), a.i(1));
    let (s, dens, bv, t) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let nv = normal(&hg, w, h, x, y, bv);
            let mut v = sat(rgb(255, rf(c) * 0.88, gf(c) * 0.88, bf(c) * 0.88), 1.15);
            let gs = specular(&nv, -120.0, 40.0, 0.7) * 0.7;
            let ix = kfloor(xf / s) as i32;
            let gy = yf / s;
            let off = if sp == 0 { 0.0 } else { fr(sp as f32 * t + ghash(ix, 0, 5, seed)) };
            let yy = gy - off;
            let iy = kfloor(yy) as i32;
            if ghash(ix, iy, 6, seed) < dens {
                let dx = fr(xf / s) - 0.3 - 0.4 * ghash(ix, iy, 7, seed);
                let dy = fr(yy) - 0.5;
                let rr = 0.12 + 0.12 * ghash(ix, iy, 8, seed);
                let dd = ksqrt(dx * dx + dy * dy * 0.8);
                if dd < rr {
                    let k = dd / rr;
                    let hl = if dx + dy < -rr * 0.5 && k > 0.4 && k < 0.8 { 0.5 } else { 0.0 };
                    let rim = if k > 0.85 { -0.25 } else { 0.12 * (dy / rr) };
                    v = rgb(255, rf(v) + rim + hl, gf(v) + rim + hl, bf(v) + rim + hl);
                }
            }
            dst[i] = rgb(ca(c), rf(v) + gs, gf(v) + gs, bf(v) + gs);
        }
    }
}

/// SOAP_BUBBLE. ints: speed, seed; floats: bevel px, clear, u, t.
fn soap_bubble(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (sp, seed) = (a.i(0), a.i(1));
    let (bv, clr, u, t) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let rim = 1.0 - hg[i];
            let irid = from_hsv(hg[i] * 1.5 + 0.4 * gnoise(x as f32 / u * 4.0, y as f32 / u * 4.0, 0, seed) - sp as f32 * t, 0.55, 1.0, 255);
            let nv = normal(&hg, w, h, x, y, bv * 0.5);
            let s = specular(&nv, -130.0, 40.0, 0.7);
            let body = mix(mix_rgb(c, WHITE, 0.2), irid, 0.35 + 0.5 * rim);
            let al = (ca(c) as f32 * cl((1.0 - clr) + clr * (0.15 + 0.85 * rim * rim) + s)) as i32;
            dst[i] = rgb(al, rf(body) + s, gf(body) + s, bf(body) + s);
        }
    }
}

/// CROSS_STITCH. ints: cell px s, fabric color, seed; floats: shown.
fn cross_stitch(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (s, fab, seed) = (a.i(0), a.i(1), a.i(2));
    let shown = a.f(0);
    let (cells, gw) = cells_of(src, w, h, s);
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let ix = x / s;
            let iy = y / s;
            let cc = cells[(iy * gw + ix) as usize];
            if ca(cc) < 110 { continue; }
            let lx = ((x - ix * s) as f32 + 0.5) / s as f32;
            let ly = ((y - iy * s) as f32 + 0.5) / s as f32;
            let d = (lx - ly).abs().min((lx + ly - 1.0).abs());
            dst[y as usize * w + x as usize] = if ghash(ix, iy, 9, seed) < shown && d < 0.17 {
                let k = 0.7 + 0.45 * (1.0 - kpow(d / 0.17, 2.0)) - (if (lx - ly).abs() < (lx + ly - 1.0).abs() { 0.0 } else { 0.08 });
                rgb(255, rf(cc) * k, gf(cc) * k, bf(cc) * k)
            } else if (lx < 0.12 || lx > 0.88) && (ly < 0.12 || ly > 0.88) {
                mix_rgb(fab, BLACK, 0.35)
            } else {
                mix_rgb(fab, BLACK, 0.06 * ghash(x, y, 4, seed))
            };
        }
    }
}

/// TOY_BRICKS. ints: cell px s; floats: amount.
fn toy_bricks(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let s = a.i(0);
    let amt = a.f(0);
    let (cells, gw) = cells_of(src, w, h, s);
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let ix = x / s;
            let iy = y / s;
            let cc0 = cells[(iy * gw + ix) as usize];
            if ca(cc0) < 110 { continue; }
            let cc = sat(cc0, 1.0 + amt);
            let lx = ((x - ix * s) as f32 + 0.5) / s as f32 - 0.5;
            let ly = ((y - iy * s) as f32 + 0.5) / s as f32 - 0.5;
            let dd = ksqrt(lx * lx + ly * ly);
            let mut k = 1f32;
            if lx < -0.44 || ly < -0.44 {
                k = 1.18;
            } else if lx > 0.44 || ly > 0.44 {
                k = 0.72;
            } else if dd < 0.3 {
                k = 1.0 + (-(lx + ly) * 0.5) * (if dd > 0.25 { 1.2 } else { 0.4 });
            } else if dd < 0.34 {
                k = if lx + ly > 0.0 { 0.75 } else { 1.1 };
            }
            dst[y as usize * w + x as usize] = rgb(255, rf(cc) * k, gf(cc) * k, bf(cc) * k);
        }
    }
}

/// KNIT. ints: stitch width s, stitch height sh; floats: amount.
fn knit(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (s, sh) = (a.i(0), a.i(1));
    let amt = a.f(0);
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let i = y as usize * w + x as usize;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let ix = x / s;
            let iy = y / sh;
            // blockAvgFast
            let cc = {
                let v = gat(src, w, h, (ix * s + s / 2).clamp(0, w as i32 - 1), (iy * sh + sh / 2).clamp(0, h as i32 - 1));
                if ca(v) < 40 { c } else { v }
            };
            let lx = ((x - ix * s) as f32 + 0.5) / s as f32;
            let ly = ((y - iy * sh) as f32 + 0.5) / sh as f32;
            let left = lx < 0.5;
            let ex = if left { ((lx - 0.25) - (ly - 0.5) * 0.35) / 0.24 } else { ((lx - 0.75) + (ly - 0.5) * 0.35) / 0.24 };
            let ey = (ly - 0.5) / 0.58;
            let dd = ex * ex + ey * ey;
            let shade = if dd < 1.0 { 0.62 + 0.55 * (1.0 - dd) - 0.1 * ey } else { 0.4 };
            let k = lerp(1.0, shade, amt);
            dst[i] = rgb(ca(c), rf(cc) * k, gf(cc) * k, bf(cc) * k);
        }
    }
}

/// POINTILLISM. ints: paper color, step st, seed; floats: dot size s, amount.
fn pointillism(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (paper, st, seed) = (a.i(0), a.i(1), a.i(2));
    let (s, amt) = (a.f(0), a.f(1));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let gx = x as f32 / s;
            let gy = y as f32 / s;
            let ix = kfloor(gx) as i32;
            let iy = kfloor(gy) as i32;
            let mut best = 9f32;
            let mut bc = 0i32;
            for j in -1..=1 {
                for k in -1..=1 {
                    let ax = ix + k;
                    let ay = iy + j;
                    let px = ax as f32 + 0.2 + 0.6 * ghash(ax, ay, st, seed);
                    let py = ay as f32 + 0.2 + 0.6 * ghash(ax, ay, st + 50, seed);
                    let d = (gx - px) * (gx - px) + (gy - py) * (gy - py);
                    if d < best {
                        best = d;
                        bc = sample(src, w, h, px * s, py * s);
                    }
                }
            }
            dst[i] = if best < 0.36 && ca(bc) > 0 { with_a(sat(bc, 1.2 + amt), ca(c)) } else { with_a(paper, ca(c)) };
        }
    }
}

/// BRUSH_STROKES. ints: step st, seed; floats: stroke length len, swirl size sc.
fn brush_strokes(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (st, seed) = (a.i(0), a.i(1));
    let (len, sc) = (a.f(0), a.f(1));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let th = gnoise(xf / sc, yf / sc, st.wrapping_mul(13), seed) * TAU * 1.5;
            let dx = kcos(th) * len / 3.0;
            let dy = ksin(th) * len / 3.0;
            let (mut r, mut g, mut b, mut wt) = (0f32, 0f32, 0f32, 0f32);
            for k in -3..=3 {
                let v = sample(src, w, h, xf + 0.5 + dx * k as f32, yf + 0.5 + dy * k as f32);
                let al = ca(v) as f32 / 255.0;
                r += rf(v) * al;
                g += gf(v) * al;
                b += bf(v) * al;
                wt += al;
            }
            if wt <= 0.0 {
                dst[i] = c;
                continue;
            }
            let tex = 0.9 + 0.2 * gnoise(
                (xf * kcos(th) + yf * ksin(th)) / (len * 0.3 + 1.0),
                (-(x as i32) as f32 * ksin(th) + yf * kcos(th)) / 1.5,
                5,
                seed,
            );
            dst[i] = rgb(ca(c), r / wt * tex, g / wt * tex, b / wt * tex);
        }
    }
}

/// CMYK_HALFTONE. ints: none; floats: dot size s, off, ca[0..4], sa[0..4] (cos/sin of 15, 75, 0, 45 deg).
fn cmyk_halftone(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (s, off) = (a.f(0), a.f(1));
    let cav = [a.f(2), a.f(3), a.f(4), a.f(5)];
    let sav = [a.f(6), a.f(7), a.f(8), a.f(9)];
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c0 = src[i];
            if ca(c0) == 0 { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let (mut r, mut g, mut b) = (1f32, 1f32, 1f32);
            for k in 0..4 {
                let rx = xf * cav[k] + yf * sav[k] + off;
                let ry = -(x as i32) as f32 * sav[k] + yf * cav[k];
                let gx = (kfloor(rx / s) + 0.5) * s;
                let gy = (kfloor(ry / s) + 0.5) * s;
                let sx = gx * cav[k] - gy * sav[k] - off * cav[k];
                let sy = gx * sav[k] + gy * cav[k] - off * sav[k];
                let v = sample(src, w, h, sx, sy);
                let kk = 1.0 - rf(v).max(gf(v).max(bf(v)));
                let amt_k = match k {
                    0 => (1.0 - rf(v) - kk) / (1.0 - kk + 1e-3),
                    1 => (1.0 - gf(v) - kk) / (1.0 - kk + 1e-3),
                    2 => (1.0 - bf(v) - kk) / (1.0 - kk + 1e-3),
                    _ => kk,
                };
                let dd = ksqrt((rx - gx) * (rx - gx) + (ry - gy) * (ry - gy)) / s;
                if dd < ksqrt(cl(amt_k)) * 0.62 {
                    match k {
                        0 => { r *= 0.05; g *= 0.68; b *= 0.94; }
                        1 => { r *= 0.93; g *= 0.05; b *= 0.55; }
                        2 => { r *= 1.0; g *= 0.94; b *= 0.05; }
                        _ => { r *= 0.1; g *= 0.1; b *= 0.1; }
                    }
                }
            }
            dst[i] = rgb(ca(c0), r, g, b);
        }
    }
}

/// STIPPLE. ints: cell px s, ink, paper, step st, seed; floats: amount.
fn stipple(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (s, ink, paper, st, seed) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let amt = a.f(0);
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let i = y as usize * w + x as usize;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let ix = x / s;
            let iy = y / s;
            let dark = 1.0 - lum({
                let v = gat(src, w, h, ix * s + s / 2, iy * s + s / 2);
                if ca(v) == 0 { c } else { v }
            });
            let on = ghash(ix, iy, st, seed) < dark * (0.4 + amt);
            let px = (ix * s) as f32 + s as f32 * (0.25 + 0.5 * ghash(ix, iy, st + 3, seed));
            let py = (iy * s) as f32 + s as f32 * (0.25 + 0.5 * ghash(ix, iy, st + 7, seed));
            let d = ksqrt((x as f32 + 0.5 - px) * (x as f32 + 0.5 - px) + (y as f32 + 0.5 - py) * (y as f32 + 0.5 - py));
            dst[i] = with_a(if on && d < s as f32 * 0.32 { ink } else { paper }, ca(c));
        }
    }
}

/// PIXEL_ART. ints: cell px s, levels, outline (0/1), outline color.
fn pixel_art(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (s, lv, ol, olc) = (a.i(0), a.i(1), a.b(2), a.i(3));
    let q = |v: i32| -> i32 { (round_to_int(v as f32 / 255.0 * (lv - 1) as f32).wrapping_mul(255) / (lv - 1)).clamp(0, 255) };
    let start = |o: i32| -> i32 { let m = o.rem_euclid(s); if m == 0 { 0 } else { m - s } };
    let (x0, y0) = (start(a.f(0) as i32), start(a.f(1) as i32));
    let gw = (w as i32 - x0 + s - 1) / s;
    let gh = (h as i32 - y0 + s - 1) / s;
    let cells: Vec<i32> = (0..gw * gh).map(|k| block_avg(src, w, h, x0 + (k % gw) * s, y0 + (k / gw) * s, s)).collect();
    let opaque = |ix: i32, iy: i32| -> bool { ix >= 0 && ix < gw && iy >= 0 && iy < gh && ca(cells[(iy * gw + ix) as usize]) >= 128 };
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let ix = (x - x0) / s;
            let iy = (y - y0) / s;
            let cc = cells[(iy * gw + ix) as usize];
            dst[y as usize * w + x as usize] = if ca(cc) >= 128 {
                (0xFFu32 << 24) as i32 | (q(cr(cc)) << 16) | (q(cg(cc)) << 8) | q(cb(cc))
            } else if ol && (opaque(ix - 1, iy) || opaque(ix + 1, iy) || opaque(ix, iy - 1) || opaque(ix, iy + 1)) {
                olc
            } else {
                0
            };
        }
    }
}

/// POP_QUAD. ints: shift; floats: bounds left, top, half width, half height, amount.
/// The four palettes are the fixed ones of the Kotlin maker.
fn pop_quad(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let shift = a.i(0);
    let (bl, bt, hw, hh, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let pals: [[i32; 3]; 4] = [
        [0xFFFF4FA3u32 as i32, 0xFF1B1464u32 as i32, 0xFFFFF04Fu32 as i32],
        [0xFF3DDCFFu32 as i32, 0xFF7A0060u32 as i32, 0xFFFF8A00u32 as i32],
        [0xFFFFD23Fu32 as i32, 0xFF003F91u32 as i32, 0xFFFF3D7Fu32 as i32],
        [0xFF7CFF6Bu32 as i32, 0xFF5B0A91u32 as i32, 0xFFFFFFFFu32 as i32],
    ];
    for y in 0..h {
        for x in 0..w {
            let (xf, yf) = (x as f32, y as f32);
            let qx = kfloor((xf + 0.5 - bl) / hw) as i32;
            let qy = kfloor((yf + 0.5 - bt) / hh) as i32;
            if !(0..=1).contains(&qx) || !(0..=1).contains(&qy) { continue; }
            let pal = &pals[((qx + qy * 2).wrapping_add(shift) % 4) as usize];
            let sx = bl + ((xf + 0.5 - bl) - qx as f32 * hw) * 2.0;
            let sy = bt + ((yf + 0.5 - bt) - qy as f32 * hh) * 2.0;
            let v = sample(src, w, h, sx, sy);
            dst[y * w + x] = if ca(v) < 100 {
                pal[0]
            } else {
                let l = lum(v);
                if l < amt { pal[1] } else if l < amt + 0.3 { pal[2] } else { mix(pal[2], WHITE, 0.6) }
            };
        }
    }
}

/// LOW_POLY. ints: seed; floats: triangle size s, amount.
fn low_poly(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (s, amt) = (a.f(0), a.f(1));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let gx = x as f32 / s;
            let gy = y as f32 / s;
            let ix = kfloor(gx) as i32;
            let iy = kfloor(gy) as i32;
            let lx = gx - ix as f32;
            let ly = gy - iy as f32;
            let diag = ghash(ix, iy, 21, seed) < 0.5;
            let upper = if diag { lx > ly } else { lx + ly < 1.0 };
            let (tx, ty) = if diag {
                if upper { (0.66f32, 0.33f32) } else { (0.33, 0.66) }
            } else if upper {
                (0.33, 0.33)
            } else {
                (0.66, 0.66)
            };
            let v = {
                let v = sample(src, w, h, (ix as f32 + tx) * s, (iy as f32 + ty) * s);
                if ca(v) == 0 { c } else { v }
            };
            let k = 1.0 + (ghash(ix.wrapping_mul(2) + if upper { 1 } else { 0 }, iy, 22, seed) - 0.5) * amt * 0.5;
            dst[i] = rgb(ca(c), rf(v) * k, gf(v) * k, bf(v) * k);
        }
    }
}

/// RUBBER_STAMP. ints: ink, step st, seed; floats: threshold, noise scale sc, amount.
fn rubber_stamp(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ink, st, seed) = (a.i(0), a.i(1), a.i(2));
    let (th, sc, amt) = (a.f(0), a.f(1), a.f(2));
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let i = y as usize * w + x as usize;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let wear = gnoise(x as f32 / sc, y as f32 / sc, st.wrapping_mul(7), seed) * 0.6 + ghash(x, y, st, seed) * 0.4;
            let rim = if ca(gat(src, w, h, x - 2, y)) < 128 || ca(gat(src, w, h, x + 2, y)) < 128
                || ca(gat(src, w, h, x, y - 2)) < 128 || ca(gat(src, w, h, x, y + 2)) < 128 { 1f32 } else { 0f32 };
            let al = rim.max(sm(th + 0.04, th - 0.04, lum(c))) * sm(amt * 0.75 + 0.2, amt * 0.75 + 0.1, wear);
            if al > 0.02 { dst[i] = with_a(ink, (ca(c) as f32 * al) as i32); }
        }
    }
}

/// BLUEPRINT. ints: paper color; floats: grid size gs, amount.
fn blueprint(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let paper = a.i(0);
    let (gs, amt) = (a.f(0), a.f(1));
    let e = edges(&lums_aw(src), w, h);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let grid = if (fr(x as f32 / gs) - 0.5).abs() > 0.47 || (fr(y as f32 / gs) - 0.5).abs() > 0.47 { 0.15 } else { 0.0 };
            let v = cl(e[i] * 2.5 * amt + grid + (1.0 - lum(c)) * 0.08);
            dst[i] = with_a(mix(paper, WHITE, v), ca(c));
        }
    }
}

/// CHALK. ints: board color, seed; floats: grain scale sc, chalk color cs, amount.
fn chalk(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (board, seed) = (a.i(0), a.i(1));
    let (sc, cs, amt) = (a.f(0), a.f(1), a.f(2));
    let e = edges(&lums_aw(src), w, h);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let grain = 0.55 + 0.45 * gnoise(x as f32 / (sc * 2.0), y as f32 / (sc * 6.0), 3, seed) * ghash(x as i32, y as i32, 1, seed);
            let v = cl((lum(c) * 0.7 + e[i] * 1.5) * grain * amt * 1.3);
            dst[i] = with_a(mix(board, sat(mix_rgb(c, WHITE, 0.55), cs), v), ca(c));
        }
    }
}

/// CONTOUR_LINES. ints: blur radius r, speed; floats: levels lv, line width wd, t.
fn contour_lines(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (r, sp) = (a.i(0), a.i(1));
    let (lv, wd, t) = (a.f(0), a.f(1), a.f(2));
    let l = blur(&lums(src), w, h, r);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let line = sm(1.0 - wd, 1.0 - wd * 0.5, (fr(l[i] * lv - sp as f32 * t) - 0.5).abs() * 2.0);
            let paper = mix_rgb(sat(c, 0.35), WHITE, 0.7);
            dst[i] = mix(paper, with_a(sat(rgb(255, rf(c) * 0.55, gf(c) * 0.55, bf(c) * 0.55), 1.3), ca(c)), line);
        }
    }
}

/// INK_WASH. ints: ink, paper, bleed radius br, seed; floats: u, amount.
fn ink_wash(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ink, paper, br, seed) = (a.i(0), a.i(1), a.i(2), a.i(3));
    let (u, amt) = (a.f(0), a.f(1));
    let l = blur(&lums(src), w, h, br);
    let e = edges(&lums_aw(src), w, h);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let c = src[i];
            if ca(c) == 0 { continue; }
            let wash = kpow(cl(1.0 - l[i]), 1.4) * (0.85 + 0.3 * (gfbm(x as f32 * 6.0 / u, y as f32 * 6.0 / u, 0, seed) - 0.5)) * amt * 1.2;
            dst[i] = with_a(mix(paper, ink, cl(wash + e[i] * 0.8)), ca(c));
        }
    }
}
