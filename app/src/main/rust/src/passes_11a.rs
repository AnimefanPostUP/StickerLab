//! GenFx11a.kt passes (ids 3xx). See passes.rs for the porting rules.

use crate::passes::*;

pub const RISOGRAPH: i32 = 301;
pub const PHOTOCOPY: i32 = 302;
pub const RECEIPT_PRINT: i32 = 303;
pub const E_INK: i32 = 304;
pub const OSCILLOSCOPE: i32 = 305;
pub const CIRCLE_PACK: i32 = 306;
pub const RIDGELINES: i32 = 307;
pub const FLOW_LINES: i32 = 308;
pub const FUSE_BEADS: i32 = 309;
pub const EMBROIDERY: i32 = 310;
pub const STENCIL_SPRAY: i32 = 311;
pub const PAPER_LAYERS: i32 = 312;
pub const SHRINK_WRAP: i32 = 313;
pub const RELIGHT: i32 = 314;
pub const SILHOUETTE: i32 = 315;

pub fn run(id: i32, a: &Args, src: &[i32], dst: &mut [i32]) -> bool {
    match id {
        RISOGRAPH => risograph(a, src, dst),
        PHOTOCOPY => photocopy(a, src, dst),
        RECEIPT_PRINT => receipt_print(a, src, dst),
        E_INK => e_ink(a, src, dst),
        OSCILLOSCOPE => oscilloscope(a, src, dst),
        CIRCLE_PACK => circle_pack(a, src, dst),
        RIDGELINES => ridgelines(a, src, dst),
        FLOW_LINES => flow_lines(a, src, dst),
        FUSE_BEADS => fuse_beads(a, src, dst),
        EMBROIDERY => embroidery(a, src, dst),
        STENCIL_SPRAY => stencil_spray(a, src, dst),
        PAPER_LAYERS => paper_layers(a, src, dst),
        SHRINK_WRAP => shrink_wrap(a, src, dst),
        RELIGHT => relight(a, src, dst),
        SILHOUETTE => silhouette(a, src, dst),
        _ => return false,
    }
    true
}

// ---- helpers (Gx / GenFx11a.kt / GenFxFire.kt / GenFxSmear.kt) ----------------------------------------

/// Gx.hash: hash01(a, b, c + seed).
#[inline]
fn gh(seed: i32, a: i32, b: i32, c: i32) -> f32 { hash01(a, b, c.wrapping_add(seed)) }

/// overPx (GenFxFire.kt): straight `top` over straight `bot`.
fn over_px(top: i32, bot: i32) -> i32 {
    let ta = ca(top);
    let ba = ca(bot);
    if ta == 255 || ba == 0 { return top; }
    if ta == 0 { return bot; }
    let a = ta as f32 / 255.0;
    let b = ba as f32 / 255.0 * (1.0 - a);
    let o = a + b;
    let ch = |sh: i32| -> i32 {
        (((((top >> sh) & 0xFF) as f32 * a + ((bot >> sh) & 0xFF) as f32 * b) / o + 0.5) as i32).clamp(0, 255)
    };
    (((o * 255.0 + 0.5) as i32).clamp(0, 255) << 24) | (ch(16) << 16) | (ch(8) << 8) | ch(0)
}

/// bayer4 (GenFxSmear.kt): 4 × 4 threshold 0..1.
fn bayer(x: i32, y: i32) -> f32 {
    let b2 = |a: i32, b: i32| (2 * a + 3 * b) % 4;
    ((4 * b2(x & 1, y & 1) + b2((x >> 1) & 1, (y >> 1) & 1)) as f32 + 0.5) / 16.0
}

/// turnsOf (GenFxCore.kt): atan2 as turns 0..1.
fn turns_of(y: f32, x: f32) -> f32 {
    let a = (y as f64).atan2(x as f64) as f32 / TAU;
    if a < 0.0 { a + 1.0 } else { a }
}

/// alphas (GenFx11a.kt): alpha 0..1.
fn alphas(src: &[i32]) -> Vec<f32> { src.iter().map(|&c| ca(c) as f32 / 255.0).collect() }

/// Gx.blockAvg
fn block_avg(src: &[i32], w: i32, h: i32, x0: i32, y0: i32, s: i32) -> i32 {
    let (mut sa, mut sr, mut sg, mut sb) = (0f32, 0f32, 0f32, 0f32);
    let mut cnt = 0i32;
    let st = 1.max(s / 6);
    let mut yy = y0;
    while yy < h.min(y0 + s) {
        let mut xx = x0;
        while xx < w.min(x0 + s) {
            if xx >= 0 && yy >= 0 {
                let v = src[(yy * w + xx) as usize];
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

/// Cells / Gx.cellGrid (GenFx11a.kt).
struct Cells { c: Vec<i32>, cw: i32, ch: i32 }

impl Cells {
    fn at(&self, i: i32, j: i32) -> i32 {
        if i >= 0 && i < self.cw && j >= 0 && j < self.ch { self.c[(j * self.cw + i) as usize] } else { 0 }
    }
}

fn cell_grid(src: &[i32], w: i32, h: i32, s: i32) -> Cells {
    cell_grid_from(src, w, h, s, 0, 0)
}

/// Gx.cellGrid with the grid's corner at (x0, y0).
fn cell_grid_from(src: &[i32], w: i32, h: i32, s: i32, x0: i32, y0: i32) -> Cells {
    let ss = s.max(1);
    let cw = (w - x0 + ss - 1) / ss;
    let chh = (h - y0 + ss - 1) / ss;
    let mut out = vec![0i32; (cw * chh) as usize];
    for j in 0..chh {
        for i in 0..cw {
            out[(j * cw + i) as usize] = block_avg(src, w, h, x0 + i * ss, y0 + j * ss, ss);
        }
    }
    Cells { c: out, cw, ch: chh }
}

/// Gx.vor: (nearest, second − nearest, id).
fn vor(seed: i32, x: f32, y: f32, size: f32, s: i32) -> [f32; 3] {
    let gx = x / size;
    let gy = y / size;
    let ix = kfloor(gx) as i32;
    let iy = kfloor(gy) as i32;
    let (mut f1, mut f2, mut id) = (9f32, 9f32, 0f32);
    for j in -1..=1 {
        for k in -1..=1 {
            let ax = ix + k;
            let ay = iy + j;
            let px = ax as f32 + 0.15 + 0.7 * gh(seed, ax, ay, s);
            let py = ay as f32 + 0.15 + 0.7 * gh(seed, ax, ay, s + 1);
            let d = ksqrt((gx - px) * (gx - px) + (gy - py) * (gy - py));
            if d < f1 {
                f2 = f1;
                f1 = d;
                id = gh(seed, ax, ay, s + 2);
            } else if d < f2 {
                f2 = d;
            }
        }
    }
    [f1, f2 - f1, id]
}

// ---- passes ---------------------------------------------------------------------------------------

/// RISOGRAPH. ints: k (print step), seed, ink1, ink2, paper; floats: dx1, dy1, dx2, dy2, grain, gs.
fn risograph(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (k, seed, c1, c2, pap) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let (dx1, dy1, dx2, dy2, gr, gs) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    for y in 0..h {
        for x in 0..w {
            let (xf, yf) = (x as i32 as f32, y as i32 as f32);
            let s1 = sample(src, w, h, xf + 0.5 - dx1, yf + 0.5 - dy1);
            let s2 = sample(src, w, h, xf + 0.5 - dx2, yf + 0.5 - dy2);
            let al = ca(s1).max(ca(s2));
            if al == 0 { continue; }
            let w1 = cl(0.5 + (rf(s1) - bf(s1)) * 0.9);
            let w2 = cl(0.5 + (rf(s2) - bf(s2)) * 0.9);
            let ch1 = rf(s1).max(gf(s1).max(bf(s1))) - rf(s1).min(gf(s1).min(bf(s1)));
            let ch2 = rf(s2).max(gf(s2).max(bf(s2))) - rf(s2).min(gf(s2).min(bf(s2)));
            let d1 = ca(s1) as f32 / 255.0 * cl((1.0 - lum(s1)) * (0.3 + 0.7 * w1) + ch1 * w1 * 0.6);
            let d2 = ca(s2) as f32 / 255.0 * cl((1.0 - lum(s2)) * (0.3 + 0.7 * (1.0 - w2)) + ch2 * (1.0 - w2) * 0.6);
            let gx = (xf / gs) as i32;
            let gy = (yf / gs) as i32;
            let k1 = cl((d1 * 1.2 + (gh(seed, gx, gy, 11 + k) - 0.5) * gr * 0.7 - 0.05) * 2.5);
            let k2 = cl((d2 * 1.2 + (gh(seed, gx, gy, 23 + k) - 0.5) * gr * 0.7 - 0.05) * 2.5);
            dst[y * w + x] = rgb(
                al,
                rf(pap) * (1.0 - k1 * (1.0 - rf(c1))) * (1.0 - k2 * (1.0 - rf(c2))),
                gf(pap) * (1.0 - k1 * (1.0 - gf(c1))) * (1.0 - k2 * (1.0 - gf(c2))),
                bf(pap) * (1.0 - k1 * (1.0 - bf(c1))) * (1.0 - k2 * (1.0 - bf(c2))),
            );
        }
    }
}

/// PHOTOCOPY. ints: k (copy step), seed; floats: cos, sin (skew), shx, shy, e, toner, gs,
/// bounds left, top, right, bottom, edge, cx, cy.
fn photocopy(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (k, seed) = (a.i(0), a.i(1));
    let (cs, sn, shx, shy, e, ton, gs) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    let (bx0, by0, bx1, by1, edge, cx, cy) = (a.f(7), a.f(8), a.f(9), a.f(10), a.f(11), a.f(12), a.f(13));
    for y in 0..h {
        for x in 0..w {
            let (xf, yf) = (x as i32 as f32, y as i32 as f32);
            let dx = xf + 0.5 - cx;
            let dy = yf + 0.5 - cy;
            let s = sample(src, w, h, cx + dx * cs - dy * sn - shx, cy + dx * sn + dy * cs - shy);
            if ca(s) == 0 { continue; }
            let mut v = cl(0.5 + (lum(s) - 0.55) * e);
            let ed = (xf - bx0).min(bx1 - xf).min((yf - by0).min(by1 - yf)) / edge;
            v *= 0.7 + 0.3 * cl(ed);
            let gx = (xf / gs) as i32;
            let gy = (yf / gs) as i32;
            if gh(seed, gx, gy, 31 + k) < ton * 0.035 { v *= 0.1; }
            if gh(seed, gx, 0, 41 + k) < ton * 0.03 { v *= 0.75; }
            dst[y * w + x] = rgb(ca(s), v, v, v * 0.97);
        }
    }
}

/// RECEIPT_PRINT. ints: cell size, ink, paper, seed; floats: fade, yp (print line), hw, cx.
fn receipt_print(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (cs, ink, pap, seed) = (a.i(0), a.i(1), a.i(2), a.i(3));
    let (fd, yp, hw, cx) = (a.f(0), a.f(1), a.f(2), a.f(3));
    for y in 0..h {
        for x in 0..w {
            let s = src[y * w + x];
            if ca(s) == 0 { continue; }
            let (xi, yi) = (x as i32, y as i32);
            let i = xi / cs;
            let j = yi / cs;
            let sc = sample(src, w, h, (i as f32 + 0.5) * cs as f32, (j as f32 + 0.5) * cs as f32);
            let l = if ca(sc) < 20 { 1.0 } else { lum(sc) };
            let q = (xi as f32 - cx) / hw;
            let shade = 1.0 - 0.08 * (q * q);
            let mut col = mix(pap, 0xFFE8E4DAu32 as i32, 1.0 - shade);
            if (yi as f32) < yp && l < bayer(i & 3, j & 3) {
                let head = 1.0 - fd * 0.7 * kpow(gh(seed, i, 0, 5), 3.0);
                col = mix(pap, ink, (1.0 - fd * 0.45) * head);
            }
            dst[y * w + x] = with_a(col, ca(s));
        }
    }
}

/// E_INK, only without the ghost picture (speed 0 or no ghosting). ints: ink, paper, black, inv;
/// floats: lv (levels − 1, at least 1).
fn e_ink(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ink, pap, black, inv) = (a.i(0), a.i(1), a.b(2), a.b(3));
    let lv = a.f(0);
    for y in 0..h {
        for x in 0..w {
            let idx = y * w + x;
            let s = src[idx];
            // ghost = 0: ga = 0, al = max(A(s), 0)
            let al = ca(s);
            if al == 0 { continue; }
            let mut v = kfloor(lum(s) * lv + bayer(x as i32 & 3, y as i32 & 3)) / lv;
            if inv { v = 1.0 - v; }
            dst[idx] = with_a(if black { ink } else { mix(ink, pap, cl(v)) }, al);
        }
    }
}

/// OSCILLOSCOPE. ints: glow radius gr, beam color, dark screen, speed; floats: sweep, amount, cx, cy,
/// bx0, bx1, by0, by1 (bounds grown by gr * 3).
fn oscilloscope(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (gr, cc, scr, sp) = (a.i(0), a.i(1), a.b(2), a.i(3));
    let (sweep, amt, cx, cy, bx0, bx1, by0, by1) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6), a.f(7));
    let al = alphas(src);
    let la: Vec<f32> = (0..src.len()).map(|i| al[i] * lum(src[i])).collect();
    let e1 = edges(&al, w, h);
    let e2 = edges(&la, w, h);
    let tr: Vec<f32> = (0..src.len()).map(|i| sm(0.25, 0.7, e1[i] + e2[i] * 0.6)).collect();
    let gl = blur(&tr, w, h, gr);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let (xf, yf) = (x as i32 as f32, y as i32 as f32);
            let dec = if sp == 0 { 1.0 } else { 0.2 + 0.8 * kexp(-fr(sweep - turns_of(yf - cy, xf - cx)) * 4.0) };
            let v = (tr[i] + gl[i] * 1.8) * dec * amt;
            let mut out = if v > 0.003 { with_a(mix(cc, -1, cl(tr[i] * dec - 0.45)), (cl(v) * 255.0) as i32) } else { 0 };
            if scr && xf >= bx0 && xf <= bx1 && yf >= by0 && yf <= by1 { out = over_px(out, 0xFF06140Au32 as i32); }
            dst[i] = out;
        }
    }
}

/// CIRCLE_PACK. ints: s0 (biggest cell), levels (1..4), speed, seed; floats: gap, t.
fn circle_pack(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wi, hi) = (w as i32, h as i32);
    let (s0, lv, sp, seed) = (a.i(0), a.i(1), a.i(2), a.i(3));
    let (gap, t) = (a.f(0), a.f(1));
    let lvu = lv as usize;
    let sizes: Vec<i32> = (0..lv).map(|l| 2.max(s0 >> l)).collect();
    fn gcd(a: i32, b: i32) -> i32 { if b == 0 { a } else { gcd(b, a % b) } }
    let period = sizes.iter().flat_map(|&s| [s, 1.max(s / 2)]).fold(1i32, |p, k| p / gcd(p, k) * k);
    let start = |o: i32| -> i32 { let m = o.rem_euclid(period); if m == 0 { 0 } else { m - period } };
    let (ox, oy) = (a.f(2) as i32, a.f(3) as i32);
    let (x0, y0) = (start(ox), start(oy));
    let grids: Vec<Cells> = (0..lvu).map(|l| cell_grid_from(src, wi, hi, sizes[l], x0, y0)).collect();
    let even: Vec<Vec<bool>> = (0..lvu)
        .map(|l| {
            let g = &grids[l];
            let n = (g.cw * g.ch) as usize;
            if l == lvu - 1 {
                (0..n).map(|idx| ca(g.c[idx]) >= 128).collect()
            } else {
                let q = cell_grid_from(src, wi, hi, 1.max(sizes[l] / 2), x0, y0);
                (0..n)
                    .map(|idx| {
                        if ca(g.c[idx]) < 235 {
                            false
                        } else {
                            let i0 = (idx as i32 % g.cw) * 2;
                            let j0 = (idx as i32 / g.cw) * 2;
                            let (mut mn, mut mx, mut ok) = (9f32, -9f32, true);
                            for jj in 0..=1 {
                                for ii in 0..=1 {
                                    let v = q.at(i0 + ii, j0 + jj);
                                    if ca(v) < 200 { ok = false; } else { mn = mn.min(lum(v)); mx = mx.max(lum(v)); }
                                }
                            }
                            ok && mx - mn < 0.1
                        }
                    })
                    .collect()
            }
        })
        .collect();
    for y in 0..hi {
        for x in 0..wi {
            for l in 0..lvu {
                let g = &grids[l];
                let s = sizes[l];
                let i = (x - x0) / s;
                let j = (y - y0) / s;
                if i >= g.cw || j >= g.ch { break; }
                let idx = (j * g.cw + i) as usize;
                if !even[l][idx] { if l == lvu - 1 { break; } else { continue; } }
                let li = l as i32;
                let (fi, fj) = (i - (ox - x0) / s, j - (oy - y0) / s);
                let br = if sp == 0 { 1.0 } else { 0.92 + 0.08 * ksin(TAU * (sp as f32 * t + gh(seed, fi, fj, li))) };
                let sf = s as f32;
                let ccx = x0 as f32 + (i as f32 + 0.5) * sf + (gh(seed, fi, fj, li + 7) - 0.5) * sf * 0.12;
                let ccy = y0 as f32 + (j as f32 + 0.5) * sf + (gh(seed, fi, fj, li + 9) - 0.5) * sf * 0.12;
                let r = sf * 0.5 * (1.0 - gap * 0.6) * br;
                let (xf, yf) = (x as f32, y as f32);
                let d = ksqrt((xf + 0.5 - ccx) * (xf + 0.5 - ccx) + (yf + 0.5 - ccy) * (yf + 0.5 - ccy));
                if d < r + 0.5 {
                    let c0 = g.c[idx];
                    let sh = 1.05 - 0.15 * ((xf + 0.5 - ccx + yf + 0.5 - ccy) / 1f32.max(r) + 1.0) * 0.5;
                    dst[(y * wi + x) as usize] = rgb((255.0 * cl(r + 0.5 - d)) as i32, rf(c0) * sh, gf(c0) * sh, bf(c0) * sh);
                }
                break;
            }
        }
    }
}

/// RIDGELINES. ints: lines nl, line color, panel color, panel (0/1), x0, x1, top, bot;
/// floats: line spacing sp0, height hh, line width lw, scroll offset, bounds top, bounds bottom.
fn ridgelines(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let wi = w as i32;
    let (nl, lc, pc, panel, x0, x1, top, bot) = (a.i(0), a.i(1), a.i(2), a.b(3), a.i(4), a.i(5), a.i(6), a.i(7));
    let (sp0, hh, lw, off, btop, bbot) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let v = |x: f32, yb: f32| -> f32 {
        let mut s = 0f32;
        for k in -1..=1 {
            let c = sample(src, w, h, x + k as f32 * lw * 2.0, yb);
            s += ca(c) as f32 / 255.0 * (0.3 + 0.7 * lum(c));
        }
        s / 3.0
    };
    if panel {
        for y in top..bot {
            for x in x0..x1 { dst[(y * wi + x) as usize] = pc; }
        }
    }
    for x in x0..x1 {
        for j in -1..=nl {
            let yb = btop + (j as f32 + off) * sp0;
            if yb > bbot + 0.5 { break; }
            let yc = yb - hh * v(x as f32 + 0.5, yb);
            let yn = yb - hh * v(x as f32 + 1.5, yb);
            let half = lw * 0.5 + (yn - yc).abs() * 0.5;
            let ya = top.max(kfloor(yc - half - 1.0) as i32);
            let yz = (bot - 1).min(yb as i32);
            for y in ya..=yz {
                let i = (y * wi + x) as usize;
                let d = (y as f32 + 0.5 - yc).abs();
                let al = cl(half + 0.5 - d);
                let under = if y as f32 + 0.5 > yc { if panel { pc } else { 0 } } else { dst[i] };
                dst[i] = if al > 0.0 { over_px(with_a(lc, (al * 255.0) as i32), under) } else { under };
            }
        }
    }
}

/// FLOW_LINES. ints: steps, speed, seed, blur radius; floats: ltot, ds, ws, cos, sin (angle), ph, con.
fn flow_lines(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wi, hi) = (w as i32, h as i32);
    let (steps, sp, seed, br) = (a.i(0), a.i(1), a.i(2), a.i(3));
    let (ltot, ds, ws, cs, sn, ph, con) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    let lm: Vec<f32> = src.iter().map(|&c| lum(c) * 0.7 + ca(c) as f32 / 255.0 * 0.3).collect();
    let bl = blur(&lm, w, h, br);
    let mut tx = vec![0f32; src.len()];
    let mut ty = vec![0f32; src.len()];
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let gx = bl[y * w + (w - 1).min(x + 1)] - bl[y * w + x.saturating_sub(1)];
            let gy = bl[(h - 1).min(y + 1) * w + x] - bl[y.saturating_sub(1) * w + x];
            let mut vx = -gy * 40.0 + cs * 0.02;
            let mut vy = gx * 40.0 + sn * 0.02;
            let l0 = ksqrt(vx * vx + vy * vy);
            let l = if l0 < 1e-6 { 1e-6 } else { l0 };
            vx /= l;
            vy /= l;
            tx[i] = vx;
            ty[i] = vy;
        }
    }
    for y in 0..h {
        for x in 0..w {
            let s = src[y * w + x];
            if ca(s) == 0 { continue; }
            let mut sum = 0f32;
            let mut wsum = 0f32;
            for dir in 0..=1 {
                let mut px = x as f32 + 0.5;
                let mut py = y as f32 + 0.5;
                let sg = if dir == 0 { 1f32 } else { -1.0 };
                for k in 0..steps {
                    let ii = ((py as i32).clamp(0, hi - 1) * wi + (px as i32).clamp(0, wi - 1)) as usize;
                    let sarc = sg * k as f32 * ds;
                    let wt = if sp == 0 { 1.0 } else { 0.55 + 0.45 * kcos(TAU * (sarc / ltot - ph)) };
                    sum += gh(seed, (px / ws) as i32, (py / ws) as i32, 3) * wt;
                    wsum += wt;
                    px += tx[ii] * ds * sg;
                    py += ty[ii] * ds * sg;
                }
            }
            let ww = if wsum < 1e-6 { 1e-6 } else { wsum };
            let v = 0.5 + (sum / ww - 0.5) * con;
            let k = 0.6 + 0.6 * cl(v);
            dst[y * w + x] = rgb(ca(s), rf(s) * k, gf(s) * k, bf(s) * k);
        }
    }
}

/// The fuse-bead colors (BEADS in GenFx11a.kt).
const BEADS: [u32; 24] = [
    0xFFFFFFFF, 0xFF1C1C1C, 0xFF8A8D91, 0xFFD3D5D6, 0xFFE5262B, 0xFFB01E33,
    0xFFFF7E1F, 0xFFFFD41F, 0xFFF9EAA0, 0xFF6CC24A, 0xFF1E7B3A, 0xFF39B6E8,
    0xFF1F4FB5, 0xFF0F2A63, 0xFF8E4DBF, 0xFFF58FC0, 0xFFE8457E, 0xFF8A5A33,
    0xFFC99665, 0xFFF2C9A0, 0xFF57D5C2, 0xFFB9E25A, 0xFF5C3A1E, 0xFFF0A3A3,
];

/// FUSE_BEADS. ints: bead size s, palette (0/1); floats: pw, ro, ri.
fn fuse_beads(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wi, hi) = (w as i32, h as i32);
    let (s, pal) = (a.i(0), a.b(1));
    let (pw, ro, ri) = (a.f(0), a.f(1), a.f(2));
    let g = cell_grid(src, wi, hi, s);
    let snapped: Vec<i32> = g
        .c
        .iter()
        .map(|&v| {
            if !pal || ca(v) < 128 {
                v
            } else {
                let mut best = v;
                let mut bd = 9f32;
                for &bu in BEADS.iter() {
                    let b0 = bu as i32;
                    let (er, eg, eb) = (rf(v) - rf(b0), gf(v) - gf(b0), bf(v) - bf(b0));
                    let d = (er * er) * 0.3 + (eg * eg) * 0.59 + (eb * eb) * 0.11;
                    if d < bd { bd = d; best = b0; }
                }
                best
            }
        })
        .collect();
    let sf = s as f32;
    for y in 0..hi {
        for x in 0..wi {
            let i = x / s;
            let j = y / s;
            let k0 = j * g.cw + i;
            let v = if k0 >= 0 && (k0 as usize) < snapped.len() { snapped[k0 as usize] } else { 0 };
            if ca(v) < 128 || i >= g.cw { continue; }
            let dx = (x as f32 + 0.5) / sf - i as f32 - 0.5;
            let dy = (y as f32 + 0.5) / sf - j as f32 - 0.5;
            let d = kpow(kpow(dx.abs(), pw) + kpow(dy.abs(), pw), 1.0 / pw);
            let dr = ksqrt(dx * dx + dy * dy);
            if d > ro || dr < ri { continue; }
            let rr = ro - ri;
            let q = cl((dr - ri) / if rr < 1e-3 { 1e-3 } else { rr });
            let bump = ksin(PIF * q);
            let hl = cl(bump * 0.3 + (-dx - dy) * 0.9 * bump);
            let k = 0.78 + 0.3 * bump;
            let edge = cl((ro - d) * sf + 0.5);
            dst[(y * wi + x) as usize] = rgb((255.0 * edge) as i32, rf(v) * k + hl * 0.5, gf(v) * k + hl * 0.5, bf(v) * k + hl * 0.5);
        }
    }
}

/// EMBROIDERY. ints: speed, seed, border color; floats: sw, sl, bw, a0 (radians), shp (sheen phase), rad.
fn embroidery(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (sp, seed, bc) = (a.i(0), a.i(1), a.i(2));
    let (sw, sl, bw, a0, shp, rad) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let (ox, oy) = (a.f(6) as i32, a.f(7) as i32);
    let d = distance(src, w, h, false, bw + 3.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            if ca(s) == 0 { continue; }
            let (xi, yi) = (x as i32 - ox, y as i32 - oy);
            if d[i] < bw {
                let st = fr((xi + yi) as f32 / (sw * 1.4));
                let k = 0.65 + 0.4 * ksin(PIF * st);
                dst[i] = rgb(ca(s), rf(bc) * k + 0.04, gf(bc) * k + 0.04, bf(bc) * k + 0.04);
                continue;
            }
            let qr = (rf(s) * 4.0 + 0.5) as i32;
            let qg = (gf(s) * 4.0 + 0.5) as i32;
            let qb = (bf(s) * 4.0 + 0.5) as i32;
            let rid = qr * 25 + qg * 5 + qb;
            let an = a0 + (gh(seed, rid, 0, 3) - 0.5) * 1.1;
            let cs = kcos(an);
            let sn = ksin(an);
            let (xf, yf) = (xi as f32, yi as f32);
            let across = (xf * -sn + yf * cs) / sw;
            let row = kfloor(across);
            let along = (xf * cs + yf * sn) / sl + gh(seed, row as i32, rid, 5);
            let mut k = 0.72 + 0.3 * ksin(PIF * fr(across));
            if fr(along) > 0.93 { k *= 0.7; }
            let shv = if sp == 0 {
                0.0
            } else {
                let q = (fr((xf * cs + yf * sn) / (rad * 2.5) - shp) - 0.5) * 5.0;
                kexp(-(q * q)) * 0.22
            };
            dst[i] = rgb(ca(s), qr as f32 / 4.0 * k + shv, qg as f32 / 4.0 * k + shv, qb as f32 / 4.0 * k + shv);
        }
    }
}

/// STENCIL_SPRAY. ints: paint, paint2, two (0/1), drip width dw, seed; floats: level, spray sr, drips dr, dmax, grow.
fn stencil_spray(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (c1, c2, two, dw, seed) = (a.i(0), a.i(1), a.b(2), a.i(3), a.i(4));
    let (lv, sr, dr, dmax, grow) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let ink: Vec<i32> = src
        .iter()
        .map(|&s| {
            if ca(s) < 128 {
                0
            } else {
                let l = lum(s);
                if l < lv { 1 } else if two && l < lv + 0.25 { 2 } else { 0 }
            }
        })
        .collect();
    let mask: Vec<i32> = ink.iter().map(|&k| if k != 0 { -0x1000000 } else { 0 }).collect();
    let d_out = distance(&mask, w, h, true, sr + 2.0);
    for x in 0..w {
        let xi = x as i32;
        let gi = xi / dw;
        let on = gh(seed, gi, 0, 17) < dr * 0.35;
        let loc = (xi % dw) as f32 / dw as f32;
        let wd = 0.5 - (loc - 0.5).abs();
        let mut last = -1i32;
        let mut last_c = 0;
        for y in 0..h {
            let yi = y as i32;
            let i = y * w + x;
            let k = ink[i];
            if k != 0 {
                last = yi;
                last_c = k;
                let gr = 0.85 + 0.15 * gh(seed, xi, yi, 3);
                dst[i] = with_a(if k == 1 { c1 } else { c2 }, (255.0 * gr) as i32);
                continue;
            }
            if on && last >= 0 && wd > 0.2 {
                let ln = dmax * (0.3 + 0.7 * gh(seed, gi, 1, 19)) * grow;
                let dd = yi - last;
                if (dd as f32) < ln * (wd * 2.0) {
                    dst[i] = if last_c == 1 { c1 } else { c2 };
                    continue;
                }
            }
            if d_out[i] < sr {
                let q = 1.0 - d_out[i] / sr;
                let pr = (q * q) * 0.55;
                if gh(seed, xi, yi, 7) < pr { dst[i] = with_a(c1, 200); }
            }
        }
    }
}

/// PAPER_LAYERS. ints: layers nl, blur radius, seed; floats: sx, sy (shadow step).
fn paper_layers(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wi, hi) = (w as i32, h as i32);
    let (nl, br, seed) = (a.i(0), a.i(1), a.i(2));
    let (sx, sy) = (a.f(0), a.f(1));
    let lm = blur(&lums(src), w, h, br);
    let lvl: Vec<i32> = (0..src.len())
        .map(|i| if ca(src[i]) < 100 { -1 } else { ((lm[i] * nl as f32) as i32).clamp(0, nl - 1) })
        .collect();
    let n = nl as usize;
    let (mut sr, mut sg, mut sb, mut cnt) = (vec![0f32; n], vec![0f32; n], vec![0f32; n], vec![0f32; n]);
    for i in 0..src.len() {
        let l = lvl[i];
        if l < 0 { continue; }
        let s = src[i];
        let l = l as usize;
        sr[l] += rf(s);
        sg[l] += gf(s);
        sb[l] += bf(s);
        cnt[l] += 1.0;
    }
    for y in 0..hi {
        for x in 0..wi {
            let i = (y * wi + x) as usize;
            let l = lvl[i];
            if l < 0 { continue; }
            let mut sh = 0f32;
            for k in 1..=3 {
                let xx = (x as f32 + sx * k as f32) as i32;
                let yy = (y as f32 + sy * k as f32) as i32;
                if xx >= 0 && xx < wi && yy >= 0 && yy < hi && lvl[(yy * wi + xx) as usize] > l { sh += 1.0; }
            }
            let lu = l as usize;
            let n0 = if cnt[lu] < 1.0 { 1.0 } else { cnt[lu] };
            let k = (1.0 - sh / 3.0 * 0.4) * (0.97 + 0.06 * gh(seed, x, y, 2));
            dst[i] = rgb(ca(src[i]), sr[lu] / n0 * k, sg[lu] / n0 * k, sb[lu] / n0 * k);
        }
    }
}

/// SHRINK_WRAP. ints: seed; floats: margin mg, crinkle size sc, lx, ly, amount.
fn shrink_wrap(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (mg, sc, lx, ly, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let (ox, oy) = (a.f(5) as i32, a.f(6) as i32);
    let d_out = distance(src, w, h, true, mg + 2.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let film = if ca(s) > 0 { 1.0 } else { cl(mg - d_out[i] + 0.5) };
            if film <= 0.0 { continue; }
            let v = vor(seed, (x as i32 - ox) as f32, (y as i32 - oy) as f32, sc, 0);
            let fa = TAU * v[2];
            let ed = v[1];
            let spec = kpow(cl(kcos(fa) * lx + ksin(fa) * ly), 14.0) * amt;
            let crease = (1.0 - sm(0.0, 0.06, ed)) * 0.25;
            let gl = cl(spec + crease);
            let base = if ca(s) > 0 { s } else { with_a(0xFFF0F6FFu32 as i32, (46.0 * film) as i32) };
            dst[i] = over_px(with_a(-1, (gl * 230.0 * film) as i32), base);
        }
    }
}

/// RELIGHT. ints: lamp color; floats: bevel bv, deg, ambient, shine, amount.
fn relight(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let lc = a.i(0);
    let (bv, deg, amb, sh, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let hg = height_of(src, w, h, bv, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            if ca(s) == 0 { continue; }
            let nv = normal(&hg, w, h, x, y, bv * 0.7);
            let di = diffuse(&nv, deg, 0.55) * amt;
            let spv = specular(&nv, deg, 10.0 + sh * 40.0, 0.55) * sh * amt;
            dst[i] = rgb(
                ca(s),
                rf(s) * (amb + di * rf(lc) * 1.2) + spv * rf(lc),
                gf(s) * (amb + di * gf(lc) * 1.2) + spv * gf(lc),
                bf(s) * (amb + di * bf(lc) * 1.2) + spv * bf(lc),
            );
        }
    }
}

/// SILHOUETTE. ints: shadow, rim, sky, sun (0/1); floats: rim width rw, lx, ly, sun cx, sun cy, sun radius.
fn silhouette(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (shc, rc, s1, sun) = (a.i(0), a.i(1), a.i(2), a.b(3));
    let (rw, lx, ly, scx, scy, sr) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let al = alphas(src);
    let d = distance(src, w, h, false, rw + 2.0);
    let b = blur(&al, w, h, 2);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let mut out = 0;
            if ca(s) > 0 {
                let gx = b[y * w + (w - 1).min(x + 1)] - b[y * w + x.saturating_sub(1)];
                let gy = b[(h - 1).min(y + 1) * w + x] - b[y.saturating_sub(1) * w + x];
                let g0 = ksqrt(gx * gx + gy * gy);
                let gl = if g0 < 1e-5 { 1e-5 } else { g0 };
                let facing = cl((-gx * lx - gy * ly) / gl);
                let rim = kpow(1.0 - cl(d[i] / rw), 1.5) * facing;
                out = with_a(mix(shc, rc, rim), ca(s));
            }
            if sun {
                let (xf, yf) = (x as i32 as f32, y as i32 as f32);
                let dd = ksqrt((xf - scx) * (xf - scx) + (yf - scy) * (yf - scy)) / sr;
                if dd < 1.0 {
                    let gcol = mix(-1, s1, sm(0.0, 0.45, dd));
                    out = over_px(out, with_a(gcol, (255.0 * (1.0 - sm(0.55, 1.0, dd)) * 0.95) as i32));
                }
            }
            dst[i] = out;
        }
    }
}
