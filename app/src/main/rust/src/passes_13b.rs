//! GenFx13b.kt passes (ids 5xx). See passes.rs for the porting rules.

use crate::passes::*;

pub const WATERLINE: i32 = 501;
pub const FLY_EYE: i32 = 502;
pub const ZEBRA_STRIPES: i32 = 503;
pub const SPLIT_PRISM: i32 = 504;
pub const HIGH_ISO: i32 = 505;
pub const FILMED_SCREEN: i32 = 506;
pub const TEARY_EYES: i32 = 507;
pub const MIGRAINE_AURA: i32 = 508;
pub const VR_VIEW: i32 = 509;
pub const CRYSTAL_BALL: i32 = 510;
pub const FLY_SCREEN: i32 = 511;
pub const SPLIT_DIOPTER: i32 = 512;
pub const POLARIZER: i32 = 513;
pub const SCREEN_GLARE: i32 = 514;
pub const SMUDGED_SCREEN: i32 = 515;

pub fn run(id: i32, a: &Args, src: &[i32], dst: &mut [i32]) -> bool {
    match id {
        WATERLINE => waterline(a, src, dst),
        FLY_EYE => fly_eye(a, src, dst),
        ZEBRA_STRIPES => zebra_stripes(a, src, dst),
        SPLIT_PRISM => split_prism(a, src, dst),
        HIGH_ISO => high_iso(a, src, dst),
        FILMED_SCREEN => filmed_screen(a, src, dst),
        TEARY_EYES => teary_eyes(a, src, dst),
        MIGRAINE_AURA => migraine_aura(a, src, dst),
        VR_VIEW => vr_view(a, src, dst),
        CRYSTAL_BALL => crystal_ball(a, src, dst),
        FLY_SCREEN => fly_screen(a, src, dst),
        SPLIT_DIOPTER => split_diopter(a, src, dst),
        POLARIZER => polarizer(a, src, dst),
        SCREEN_GLARE => screen_glare(a, src, dst),
        SMUDGED_SCREEN => smudged_screen(a, src, dst),
        _ => return false,
    }
    true
}

const BLACK: i32 = 0xFF000000u32 as i32;
const WHITE: i32 = -1;

// ---- helpers (GenFxCore.kt Gx, GenFx11a.kt, GenFx12a.kt, GenFx13b.kt) ----------------------------

/// Gx.hash: hash01(a, b, c + seed).
#[inline]
fn gh(a: i32, b: i32, c: i32, seed: i32) -> f32 { hash01(a, b, c.wrapping_add(seed)) }

/// ink (GenFx12a.kt): 0..1 → alpha 0..255.
#[inline]
fn ink(a: f32) -> i32 { (a.clamp(0.0, 1.0) * 255.0 + 0.5) as i32 }

/// atan2 on Floats (through double).
#[inline]
fn katan2(y: f32, x: f32) -> f32 { (y as f64).atan2(x as f64) as f32 }

/// turnsOf (GenFxCore.kt): the angle of (x, y) in turns 0..1.
#[inline]
fn turns_of(y: f32, x: f32) -> f32 {
    let a = katan2(y, x) / TAU;
    if a < 0.0 { a + 1.0 } else { a }
}

/// Gx.osc: sin of `k` turns per loop plus `ph` turns.
#[inline]
fn osc(k: i32, ph: f32, t: f32) -> f32 { ksin(TAU * (k as f32 * t + ph)) }

/// Gx.fromHsv (alpha 255).
fn from_hsv(hh: f32, s: f32, v: f32) -> i32 {
    let a = 255;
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

/// Gx.vor: (nearest, second nearest − nearest, id) of jittered points in cells of `size` px.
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
            let px = ax as f32 + 0.15 + 0.7 * gh(ax, ay, s, seed);
            let py = ay as f32 + 0.15 + 0.7 * gh(ax, ay, s + 1, seed);
            let d = ksqrt((gx - px) * (gx - px) + (gy - py) * (gy - py));
            if d < f1 {
                f2 = f1;
                f1 = d;
                id = gh(ax, ay, s + 2, seed);
            } else if d < f2 {
                f2 = d;
            }
        }
    }
    [f1, f2 - f1, id]
}

/// Gx.blockAvg: average color (alpha weighted) of the `s` × `s` block at (x0, y0); alpha = coverage.
fn block_avg(src: &[i32], w: usize, h: usize, x0: i32, y0: i32, s: i32) -> i32 {
    let (wi, hi) = (w as i32, h as i32);
    let (mut sa, mut sr, mut sg, mut sb, mut cnt) = (0f32, 0f32, 0f32, 0f32, 0i32);
    let st = 1.max(s / 6);
    let mut yy = y0;
    while yy < hi.min(y0 + s) {
        let mut xx = x0;
        while xx < wi.min(x0 + s) {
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

/// Cells / Gx.cellGrid (GenFx11a.kt): average colors of `s` px cells.
struct Cells { c: Vec<i32>, cw: i32, ch: i32, s: i32 }

impl Cells {
    #[inline]
    fn at(&self, i: i32, j: i32) -> i32 {
        if i >= 0 && i < self.cw && j >= 0 && j < self.ch { self.c[(j * self.cw + i) as usize] } else { 0 }
    }
}

fn cell_grid(src: &[i32], w: usize, h: usize, s: i32) -> Cells {
    let ss = s.max(1);
    let cw = (w as i32 + ss - 1) / ss;
    let chh = (h as i32 + ss - 1) / ss;
    let mut out = vec![0i32; (cw * chh) as usize];
    for j in 0..chh {
        for i in 0..cw {
            out[(j * cw + i) as usize] = block_avg(src, w, h, i * ss, j * ss, ss);
        }
    }
    Cells { c: out, cw, ch: chh, s: ss }
}

/// b13Blur: the average colors of `s` px cells, spread back bilinearly.
fn b13_blur(src: &[i32], w: usize, h: usize, s: i32) -> Vec<i32> {
    let g = cell_grid(src, w, h, s);
    let mut out = vec![0i32; w * h];
    let cwu = g.cw as usize;
    for y in 0..h {
        let fy0 = ((y as f32 + 0.5) / g.s as f32 - 0.5).clamp(0.0, g.ch as f32 - 1.0);
        let iy = fy0 as i32;
        let ay = fy0 - iy as f32;
        let iy1 = (g.ch - 1).min(iy + 1);
        let (r0, r1) = (iy as usize * cwu, iy1 as usize * cwu);
        for x in 0..w {
            let fx0 = ((x as f32 + 0.5) / g.s as f32 - 0.5).clamp(0.0, g.cw as f32 - 1.0);
            let ix = fx0 as i32;
            let ax = fx0 - ix as f32;
            let ix1 = (g.cw - 1).min(ix + 1);
            let (ix, ix1) = (ix as usize, ix1 as usize);
            out[y * w + x] = mix(mix(g.c[r0 + ix], g.c[r0 + ix1], ax), mix(g.c[r1 + ix], g.c[r1 + ix1], ax), ay);
        }
    }
    out
}

/// b13Over: `col` painted over the straight pixel `s` at opacity `k`.
#[inline]
fn b13_over(s: i32, col: i32, k: f32) -> i32 {
    if k <= 0.0 { return s; }
    let kk = 1f32.min(k);
    let sa = ca(s) as f32 / 255.0;
    let oa = kk + sa * (1.0 - kk);
    if oa <= 0.0 { return 0; }
    let f = kk / oa;
    rgb(ink(oa), lerp(rf(s), rf(col), f), lerp(gf(s), gf(col), f), lerp(bf(s), bf(col), f))
}

/// b13Add: light `col` added to the straight pixel `s` with strength `k` (also where it is empty).
#[inline]
fn b13_add(s: i32, col: i32, k: f32) -> i32 {
    if k <= 0.002 { return s; }
    let a = ca(s).max(255.min((k * 255.0) as i32));
    if a == 0 { return 0; }
    let sa = ca(s) as f32 / 255.0;
    let ia = 255.0 / a as f32;
    rgb(a, (rf(s) * sa + rf(col) * k) * ia, (gf(s) * sa + gf(col) * k) * ia, (bf(s) * sa + bf(col) * k) * ia)
}

// ---- passes ---------------------------------------------------------------------------------------

/// WATERLINE. ints: water color, rim color, drops (0/1), seed;
/// floats: tint, ph, y0, amp, wl, ampW, dsz, men, r.bottom, r.height().
fn waterline(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wc, rim, drops, seed) = (a.i(0), a.i(1), a.b(2), a.i(3));
    let (tn, ph, y0, amp, wl, amp_w, dsz, men, rbottom, rh) =
        (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7), a.f(8), a.f(9));
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let yl = y0 + ksin(xf / wl * TAU + ph) * amp + ksin(xf / wl * TAU * 2.3 - ph * 2.0) * amp * 0.3;
            let dl = yf - yl;
            if dl > 0.0 {
                let sx = xf + 0.5 + ksin(yf / (wl * 0.4) * TAU + ph) * amp_w;
                let sy = yf + 0.5 + kcos(xf / (wl * 0.5) * TAU + ph) * amp_w * 0.6 - dl * 0.08;
                let mut s = sample(src, w, h, sx, sy);
                let depth = cl(dl / (rbottom - y0 + 1.0));
                if ca(s) > 0 { s = mix_rgb(s, wc, tn * (0.35 + 0.4 * depth)); }
                let mut o = b13_over(s, wc, 0.15 + 0.25 * depth * tn);
                if dl < men { o = b13_add(o, WHITE, 0.7 * (1.0 - dl / men)); }
                dst[qi] = o;
            } else {
                let mut o = src[qi];
                if dl > -men { o = b13_add(o, WHITE, 0.5 * (1.0 + dl / men)); }
                if drops && dl > -rh * 0.25 {
                    let v = vor(xf, yf, dsz, 3, seed);
                    if v[2] < 0.35 && v[0] < 0.3 {
                        let k = v[0] / 0.3;
                        o = b13_add(o, WHITE, 0.22 * (1.0 - k));
                        if k > 0.8 { o = b13_over(o, rim, 0.35); }
                    }
                }
                dst[qi] = o;
            }
        }
    }
}

/// FLY_EYE. ints: amber (0/1); floats: cs, rowH, k, sh, vx, vy, amt.
fn fly_eye(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let amb = a.b(0);
    let (cs, row_h, k, sh, vx, vy, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    for y in 0..h {
        let yf = y as f32;
        let jr = round_to_int(yf / row_h);
        for x in 0..w {
            let xf = x as f32;
            let (mut best, mut bx, mut by) = (1e9f32, 0f32, 0f32);
            for jj in jr - 1..=jr + 1 {
                let off = if (jj & 1) == 1 { cs / 2.0 } else { 0.0 };
                let ir = round_to_int((xf - off) / cs);
                for ii in ir - 1..=ir + 1 {
                    let ccx = ii as f32 * cs + off;
                    let ccy = jj as f32 * row_h;
                    let d = (xf - ccx) * (xf - ccx) + (yf - ccy) * (yf - ccy);
                    if d < best {
                        best = d;
                        bx = ccx;
                        by = ccy;
                    }
                }
            }
            let d = ksqrt(best) / (cs * 0.5);
            let mut s = sample(src, w, h, vx + (xf - bx) * k + (bx - vx) * 0.5 + sh, vy + (yf - by) * k + (by - vy) * 0.5);
            if amb && ca(s) > 0 { s = mix_rgb(s, 0xFFFFB040u32 as i32, 0.25); }
            let dk = sm(0.55, 1.05, d) * amt;
            dst[y * w + x] = if ca(s) == 0 {
                if dk > 0.01 { with_a(BLACK, ink(dk * 0.8)) } else { 0 }
            } else {
                mix_rgb(s, BLACK, dk * 0.85)
            };
        }
    }
}

/// ZEBRA_STRIPES. ints: stripe color; floats: th, per, mv, amt, stripe direction (x, y).
fn zebra_stripes(a: &Args, src: &[i32], dst: &mut [i32]) {
    let w = a.w;
    let (th, per, mv, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let (dx, dy, col) = (a.f(4), a.f(5), a.i(0));
    for qi in 0..src.len() {
        let s = src[qi];
        if ca(s) == 0 || lum(s) < th {
            dst[qi] = s;
            continue;
        }
        let ph = fr(((qi % w) as i32 as f32 * dx + (qi / w) as i32 as f32 * dy) / per - mv);
        dst[qi] = if ph < 0.5 { mix_rgb(s, col, amt) } else { mix_rgb(s, WHITE, amt * 0.3) };
    }
}

/// SPLIT_PRISM. ints: ring (0/1), seed; floats: rad, ox, oy, off, r2, mp.
fn split_prism(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ring, seed) = (a.b(0), a.i(1));
    let (rad, ox, oy, off, r2, mp) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let veil = 0xFFE8E4DAu32 as i32;
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let dx = xf + 0.5 - ox;
            let dy = yf + 0.5 - oy;
            let d = ksqrt(dx * dx + dy * dy);
            let mut s = if d < rad {
                sample(src, w, h, xf + 0.5 + (if dy < 0.0 { off } else { -off }), yf + 0.5)
            } else if ring && d < r2 {
                let gx = kfloor(xf / mp) as i32;
                let gy = kfloor(yf / mp) as i32;
                sample(
                    src, w, h,
                    xf + 0.5 + (gh(gx, gy, 1, seed) - 0.5) * off * 1.2,
                    yf + 0.5 + (gh(gx, gy, 2, seed) - 0.5) * off * 1.2,
                )
            } else {
                src[qi]
            };
            s = b13_over(s, veil, 0.07);
            let edge = (d - rad).abs().min(if ring { (d - r2).abs() } else { 1e9 });
            if edge < 1.2 || (d < rad && dy.abs() < 0.7) { s = b13_over(s, BLACK, 0.55); }
            dst[qi] = s;
        }
    }
}

/// HIGH_ISO. ints: fk (step(n) * 7919), gs, seed; floats: banding, amt.
fn high_iso(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (fk, gs, seed) = (a.i(0), a.i(1), a.i(2));
    let (bd, amt) = (a.f(0), a.f(1));
    for y in 0..h {
        let yi = y as i32;
        let band = (gh(yi / (gs * 2), fk, 9, seed) - 0.5) * 0.12 * bd;
        for x in 0..w {
            let qi = y * w + x;
            let s = src[qi];
            if ca(s) == 0 {
                dst[qi] = s;
                continue;
            }
            let l = lum(s);
            let wd = ((1.0 - l) * (1.0 - l) + 0.08) * amt;
            let bx = x as i32 / gs;
            let by = (yi / gs).wrapping_add(fk);
            let ln = (gh(bx, by, 1, seed) - 0.5) * 0.25;
            let nr = (gh(bx, by, 2, seed) - 0.5) * 0.6;
            let ng = (gh(bx, by, 3, seed) - 0.5) * 0.45;
            let nb = (gh(bx, by, 4, seed) - 0.5) * 0.7;
            dst[qi] = rgb(ca(s), rf(s) + (ln + nr + band) * wd, gf(s) + (ln + ng + band) * wd, bf(s) + (ln + nb + band) * wd);
        }
    }
}

/// FILMED_SCREEN. ints: band (0/1);
/// floats: ks, ox, oy, ps, bh, bandY, f1, f2, c1, s1, c2, s2, ph, amt, r.height().
fn filmed_screen(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let band = a.b(0);
    let (ks, ox, oy, ps, bh, band_y, f1, f2) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7));
    let (c1, s1, c2, s2, ph, amt, rh) = (a.f(8), a.f(9), a.f(10), a.f(11), a.f(12), a.f(13), a.f(14));
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let v = (yf - oy) / rh;
            let s = sample(src, w, h, ox + (xf + 0.5 - ox) * (1.0 + ks * v * 2.0), oy + (yf + 0.5 - oy) * (1.0 + ks * 0.3));
            if ca(s) == 0 {
                dst[qi] = 0;
                continue;
            }
            let m = kcos(TAU * (xf * c1 + yf * s1) * f1 + ph) * kcos(TAU * (xf * c2 + yf * s2) * f2);
            let mut k = 1.0 + amt * 0.18 * m;
            if band {
                let bd = (yf - band_y) / bh;
                if bd > -1.0 && bd < 1.0 { k *= 1.0 - 0.18 * (1.0 - bd * bd); }
            }
            let sub = (kfloor(xf / ps) as i32) % 3;
            let gr = if (kfloor(yf / ps) as i32) % 3 == 2 { 0.88 } else { 1.0 };
            let kr = if sub == 0 { 1.12 } else { 0.94 };
            let kg = if sub == 1 { 1.12 } else { 0.94 };
            let kb = if sub == 2 { 1.12 } else { 0.94 };
            dst[qi] = rgb(ca(s), rf(s) * k * kr * gr, gf(s) * k * kg * gr, bf(s) * k * kb * gr);
        }
    }
}

/// TEARY_EYES. ints: tear color; floats: r.top, r.bottom, r.height(), top, amp, men, lid, ph, u, amt.
fn teary_eyes(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let wc = a.i(0);
    let (rtop, rbottom, rh, top, amp, men, lid, ph, u, amt) =
        (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7), a.f(8), a.f(9));
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            if lid > 0.0 && (yf < rtop + lid * rh * 0.5 || yf > rbottom - lid * rh * 0.5) {
                dst[qi] = BLACK;
                continue;
            }
            let yl = top + ksin(xf / (u * 0.12) * TAU + ph) * amp + ksin(xf / (u * 0.05) * TAU - ph) * amp * 0.4;
            let dl = yf - yl;
            if dl < 0.0 {
                dst[qi] = src[qi];
                continue;
            }
            let depth = cl(dl / (rbottom - top + 1.0));
            let mut s = sample(src, w, h, xf + 0.5 + ksin(yf / (u * 0.03) * TAU + ph) * amt * u * 0.01, yl + dl * 0.6);
            s = b13_over(s, wc, amt * (0.12 + 0.15 * depth));
            if dl < men { s = b13_add(s, WHITE, amt * 0.8 * (1.0 - dl / men)); }
            dst[qi] = s;
        }
    }
}

/// MIGRAINE_AURA. ints: seed; floats: fade, rad, ox, oy, zz, bw, lw, wash, amt, t.
fn migraine_aura(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (fd, rad, ox, oy, zz, bw, lw, wash, amt, t) =
        (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7), a.f(8), a.f(9));
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let dx = xf + 0.5 - ox;
            let dy = yf + 0.5 - oy;
            let d = ksqrt(dx * dx + dy * dy);
            let mut s = src[qi];
            let an = fr(turns_of(dy, dx) - 0.3);
            if an < 0.72 {
                let af = sm(0.0, 0.06, an) * sm(0.72, 0.66, an);
                if d < rad && ca(s) > 0 {
                    s = mix_rgb(sat(s, 1.0 - wash * 0.8 * fd * af), WHITE, wash * 0.35 * fd * af);
                }
                let seg = an * zz;
                let tri = (fr(seg) - 0.5).abs() * 2.0;
                let dist = (d - (rad + (tri - 0.5) * bw)).abs();
                if dist < lw * 2.0 {
                    let k = (1.0 - sm(lw * 0.5, lw * 1.8, dist)) * fd * af * amt;
                    let si = kfloor(seg) as i32;
                    s = b13_add(s, from_hsv(fr(si as f32 * 0.137 + t), 0.5, 1.0), k * (0.55 + 0.45 * osc(16, gh(si, 1, 0, seed), t)));
                }
            }
            dst[qi] = s;
        }
    }
}

/// VR_VIEW. floats: r.centerX(), lx, rx, oy, rad, kb, fg, ff, vx, u.
fn vr_view(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (rcx, lx, rx, oy, rad, kb, fg, ff, vx, u) =
        (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7), a.f(8), a.f(9));
    let third = 1f32 / 3f32;
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let left = xf < rcx;
            let lcx = if left { lx } else { rx };
            let nx = (xf + 0.5 - lcx) / rad;
            let ny = (yf + 0.5 - oy) / rad;
            let ax = nx.abs();
            let ay = ny.abs();
            let d = kpow(ax * ax * ax + ay * ay * ay, third);
            if d >= 1.0 {
                dst[qi] = 0xFF060606u32 as i32;
                continue;
            }
            let rr = nx * nx + ny * ny;
            let bend = 1.0 + kb * rr;
            let eo = if left { -u * 0.01 } else { u * 0.01 };
            let sg = sample(src, w, h, vx + eo + nx * bend * ff, oy + ny * bend * ff);
            let kr = 1.0 + fg * rr;
            let sr = sample(src, w, h, vx + eo + nx * bend * kr * ff, oy + ny * bend * kr * ff);
            let kbl = 1.0 - fg * rr;
            let sb = sample(src, w, h, vx + eo + nx * bend * kbl * ff, oy + ny * bend * kbl * ff);
            let al = ca(sg).max(ca(sr).max(ca(sb)));
            let dk = sm(0.75, 1.0, d);
            if al == 0 {
                dst[qi] = if dk > 0.01 { with_a(BLACK, ink(dk)) } else { 0 };
                continue;
            }
            let px = (al << 24) | ((cr(sr) * ca(sr) / al) << 16) | ((cg(sg) * ca(sg) / al) << 8) | (cb(sb) * ca(sb) / al);
            dst[qi] = mix_rgb(px, BLACK, dk);
        }
    }
}

/// CRYSTAL_BALL. ints: cs; floats: rad, ox, oy, dim, sw.
fn crystal_ball(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let cs = a.i(0);
    let (rad, ox, oy, dim, sw) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let glass = 0xFFDDEEFFu32 as i32;
    let rim = 0xFF203040u32 as i32;
    let bl = b13_blur(src, w, h, cs);
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let dx = xf + 0.5 - ox;
            let dy = yf + 0.5 - oy;
            let d = ksqrt(dx * dx + dy * dy) / rad;
            if d >= 1.0 {
                let s = bl[qi];
                dst[qi] = if ca(s) == 0 { s } else { mix_rgb(s, BLACK, dim) };
                continue;
            }
            let f = 1.6 + 1.4 * d * d;
            let mut s = sample(src, w, h, ox - dx * f + sw, oy - dy * f);
            s = b13_over(s, glass, 0.08 + 0.25 * sm(0.75, 1.0, d));
            let hx = dx + rad * 0.35;
            let hy = dy + rad * 0.4;
            let hd = ksqrt(hx * hx + hy * hy) / (rad * 0.2);
            if hd < 1.0 { s = b13_add(s, WHITE, 0.7 * (1.0 - hd) * (1.0 - hd)); }
            if d > 0.96 { s = b13_over(s, rim, 0.5); }
            dst[qi] = s;
        }
    }
}

/// FLY_SCREEN. ints: ns (specks); floats: per, wt, amt, then sx[ns], sy[ns], sr[ns].
fn fly_screen(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let ns = a.i(0).max(0) as usize;
    let (per, wt, amt) = (a.f(0), a.f(1), a.f(2));
    let sx = &a.floats[3..3 + ns];
    let sy = &a.floats[3 + ns..3 + 2 * ns];
    let sr = &a.floats[3 + 2 * ns..3 + 3 * ns];
    let wire = 0xFF2A2A2Au32 as i32;
    let speck = 0xFF1A1410u32 as i32;
    for y in 0..h {
        let yf = y as f32;
        let wob = ksin(yf / per * 0.7) * per * 0.06;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let fx0 = fr((xf + 0.5 + wob) / per);
            let fy0 = fr((yf + 0.5) / per);
            let dxw = fx0.min(1.0 - fx0) * per;
            let dyw = fy0.min(1.0 - fy0) * per;
            let cov = (1.0 - sm(wt * 0.5, wt * 0.5 + 0.9, dxw)).max(1.0 - sm(wt * 0.5, wt * 0.5 + 0.9, dyw));
            let mut s = src[qi];
            if ca(s) > 0 { s = mix_rgb(s, BLACK, 0.1 * amt); }
            s = b13_over(s, wire, cov * amt * 0.8);
            for k in 0..ns {
                let dd = (((xf - sx[k]) as f64).hypot((yf - sy[k]) as f64) as f32) / sr[k];
                if dd < 1.0 { s = b13_over(s, speck, 0.5 * (1.0 - dd) * (1.0 - dd)); }
            }
            dst[qi] = s;
        }
    }
}

/// SPLIT_DIOPTER. ints: cs; floats: ca, sa, sw, sgn, ox, oy.
fn split_diopter(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let cs = a.i(0);
    let (ca_, sa_, sw, sgn, ox, oy) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let bl = b13_blur(src, w, h, cs);
    for qi in 0..src.len() {
        let x = (qi % w) as f32;
        let y = (qi / w) as f32;
        let k = sm(-sw, sw, ((x - ox) * ca_ + (y - oy) * sa_) * sgn);
        dst[qi] = if k <= 0.0 { src[qi] } else if k >= 1.0 { bl[qi] } else { mix(src[qi], bl[qi], k) };
    }
}

/// POLARIZER. floats: ca, sa, bw, ox, oy, amt.
fn polarizer(a: &Args, src: &[i32], dst: &mut [i32]) {
    let w = a.w;
    let (ca_, sa_, bw, ox, oy, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    for qi in 0..src.len() {
        let s = src[qi];
        if ca(s) == 0 {
            dst[qi] = s;
            continue;
        }
        let sd = (((qi % w) as f32 - ox) * ca_ + ((qi / w) as f32 - oy) * sa_) / bw;
        let band = kexp(-sd * sd);
        let o = sat(s, 1.0 + amt * (0.25 + 0.6 * band));
        let dk = amt * (0.1 + 0.35 * band) * (0.6 + 0.6 * sm(0.6, 1.0, lum(s)));
        dst[qi] = rgb(ca(o), rf(o) * (1.0 - dk), gf(o) * (1.0 - dk), bf(o) * (1.0 - dk));
    }
}

/// SCREEN_GLARE. floats: ww, wh, wx, wy, glare, soft, bar, k.
fn screen_glare(a: &Args, src: &[i32], dst: &mut [i32]) {
    let w = a.w;
    let (ww, wh, wx, wy, gl, soft, bar, k) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7));
    let sky = 0xFFEAF4FFu32 as i32;
    for qi in 0..src.len() {
        let mut o = src[qi];
        if ca(o) > 0 {
            let l = lum(o);
            o = rgb(ca(o), lerp(rf(o), 0.55 + l * 0.45, k), lerp(gf(o), 0.55 + l * 0.45, k), lerp(bf(o), 0.58 + l * 0.45, k));
        }
        let lx = (qi % w) as f32 + 0.5 - wx;
        let ly = (qi / w) as f32 + 0.5 - wy;
        let in_w = sm(0.0, soft, lx) * sm(0.0, soft, ww - lx) * sm(0.0, soft, ly) * sm(0.0, soft, wh - ly);
        if in_w > 0.002 {
            let bar_k = if (lx - ww / 2.0).abs() < bar || (ly - wh * 0.45).abs() < bar { 0.25 } else { 1.0 };
            o = b13_add(o, sky, gl * 0.6 * in_w * bar_k * (1.0 - ly / wh * 0.4));
        }
        dst[qi] = o;
    }
}

/// SMUDGED_SCREEN. ints: np (prints), nw (swipes), seed;
/// floats: amt, sww, ridge, lx0, lw0, then px[np], py[np], pr[np], pc[np], ps[np], wx[nw], wy[nw], wr[nw], wa[nw].
fn smudged_screen(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let np = a.i(0).max(0) as usize;
    let nw = a.i(1).max(0) as usize;
    let seed = a.i(2);
    let (amt, sww, ridge, lx0, lw0) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let arr = |k: usize, n: usize, base: usize| -> &[f32] { &a.floats[base + k * n..base + (k + 1) * n] };
    let (px, py, pr, pc, ps) = (arr(0, np, 5), arr(1, np, 5), arr(2, np, 5), arr(3, np, 5), arr(4, np, 5));
    let b2 = 5 + 5 * np;
    let (wx, wy, wr, wa) = (arr(0, nw, b2), arr(1, nw, b2), arr(2, nw, b2), arr(3, nw, b2));
    let smudge = 0xFFF2F6FFu32 as i32;
    let cs0 = 4.max(w as i32 / 24);
    let g = cell_grid(src, w, h, cs0);
    let nsc = ridge * 4.0;
    let rtau = ridge * 0.8;
    for y in 0..h {
        let yf = y as f32;
        for x in 0..w {
            let xf = x as f32;
            let qi = y * w + x;
            let s = src[qi];
            let mut dirt = 0f32;
            // Kotlin computes noise(x / (ridge * 4f), …) per print hit; it only depends on the pixel
            let mut nz = f32::NAN;
            for k in 0..np {
                let dx = xf - px[k];
                let dy = yf - py[k];
                let ex = dx * pc[k] + dy * ps[k];
                let ey = (-dx * ps[k] + dy * pc[k]) * 1.33;
                let d = ksqrt(ex * ex + ey * ey) / pr[k];
                if d < 1.0 {
                    if nz.is_nan() { nz = noise(xf / nsc, yf / nsc, seed); }
                    let rg = 0.5 + 0.5 * ksin(d * pr[k] / ridge * TAU + nz * 3.0);
                    dirt = dirt.max(rg * (1.0 - d * d) * 0.9);
                }
            }
            for k in 0..nw {
                let dx = xf - wx[k];
                let dy = yf - wy[k];
                let d = ksqrt(dx * dx + dy * dy);
                let off = (d - wr[k]).abs();
                if !(off < sww) { continue; }
                let da = katan2(dy, dx) - wa[k];
                if da >= 0.0 && da <= 0.6 {
                    let streak = 0.5 + 0.5 * ksin((d - wr[k]) / rtau * TAU);
                    dirt = dirt.max(streak * (1.0 - off / sww) * sm(0.0, 0.1, da) * sm(0.6, 0.45, da) * 0.7);
                }
            }
            if dirt <= 0.003 {
                dst[qi] = s;
                continue;
            }
            let gc = g.at(x as i32 / cs0, y as i32 / cs0);
            let bl = lum(gc) * ca(gc) as f32 / 255.0;
            let lt = (xf - lx0) / lw0;
            dst[qi] = b13_add(s, smudge, dirt * amt * 0.35 * (0.3 + 0.7 * bl + 0.5 * kexp(-lt * lt)));
        }
    }
}
