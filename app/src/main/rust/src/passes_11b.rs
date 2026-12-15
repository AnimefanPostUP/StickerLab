//! GenFx11b.kt, GenFx12a.kt, GenFx12b.kt passes (ids 4xx). See passes.rs for the porting rules.

use crate::passes::*;

pub const INFLATE: i32 = 401;
pub const GOOEY: i32 = 402;
// 403 was meant for MORPH_SHAPE: not ported (its target shape is drawn with a Canvas).
pub const WIGGLEGRAM: i32 = 404;
pub const LENTICULAR: i32 = 405;
pub const CRUMBLE_PILE: i32 = 406;
pub const LENS_DIRT: i32 = 407;
pub const STEAMY_GLASS: i32 = 408;
pub const LENS_FRINGE: i32 = 409;
pub const UNDERWATER_VIEW: i32 = 410;
pub const ANAMORPHIC: i32 = 411;
pub const LCD_PRESS: i32 = 412;
pub const PEEPHOLE: i32 = 413;

pub fn run(id: i32, a: &Args, src: &[i32], dst: &mut [i32]) -> bool {
    match id {
        INFLATE => inflate(a, src, dst),
        GOOEY => gooey(a, src, dst),
        WIGGLEGRAM => wigglegram(a, src, dst),
        LENTICULAR => lenticular(a, src, dst),
        CRUMBLE_PILE => crumble_pile(a, src, dst),
        LENS_DIRT => lens_dirt(a, src, dst),
        STEAMY_GLASS => steamy_glass(a, src, dst),
        LENS_FRINGE => lens_fringe(a, src, dst),
        UNDERWATER_VIEW => underwater_view(a, src, dst),
        ANAMORPHIC => anamorphic(a, src, dst),
        LCD_PRESS => lcd_press(a, src, dst),
        PEEPHOLE => peephole(a, src, dst),
        _ => return false,
    }
    true
}

// ---- helpers (GenFx11a.kt / Gx) ------------------------------------------------------------------

/// Gx.hash: hash01(a, b, c + seed).
#[inline]
fn ghash(a: i32, b: i32, c: i32, seed: i32) -> f32 { hash01(a, b, c.wrapping_add(seed)) }

/// alphas (GenFx11a.kt): the alpha as 0..1 floats.
fn alphas(src: &[i32]) -> Vec<f32> { src.iter().map(|&c| ca(c) as f32 / 255.0).collect() }

/// Gx.bil (GenFx11a.kt): `v` sampled bilinearly (pixel centers at +0.5, clamped).
fn bil(v: &[f32], w: usize, h: usize, x: f32, y: f32) -> f32 {
    let fx = (x - 0.5).clamp(0.0, w as f32 - 1.0);
    let fy = (y - 0.5).clamp(0.0, h as f32 - 1.0);
    let x0 = fx as i32 as usize;
    let y0 = fy as i32 as usize;
    let x1 = (w - 1).min(x0 + 1);
    let y1 = (h - 1).min(y0 + 1);
    let ax = fx - x0 as f32;
    let ay = fy - y0 as f32;
    let a = v[y0 * w + x0] + (v[y0 * w + x1] - v[y0 * w + x0]) * ax;
    let b = v[y1 * w + x0] + (v[y1 * w + x1] - v[y1 * w + x0]) * ax;
    a + (b - a) * ay
}

/// Gx.hueRot: hue turned by `deg` degrees.
fn hue_rot(c: i32, deg: f32) -> i32 {
    if deg == 0.0 { return c; }
    let a = to_radians(deg);
    let ca_ = a.cos() as f32;
    let sa = a.sin() as f32;
    let (r, g, b) = (rf(c), gf(c), bf(c));
    rgb(
        ca(c),
        r * (0.213 + ca_ * 0.787 - sa * 0.213) + g * (0.715 - ca_ * 0.715 - sa * 0.715) + b * (0.072 - ca_ * 0.072 + sa * 0.928),
        r * (0.213 - ca_ * 0.213 + sa * 0.143) + g * (0.715 + ca_ * 0.285 + sa * 0.140) + b * (0.072 - ca_ * 0.072 - sa * 0.283),
        r * (0.213 - ca_ * 0.213 - sa * 0.787) + g * (0.715 - ca_ * 0.715 + sa * 0.715) + b * (0.072 + ca_ * 0.928 + sa * 0.072),
    )
}

/// Gx.vor: (nearest, second nearest − nearest, id 0..1) of jittered points in cells of `size` px.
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

/// Gx.blockAvg: alpha-weighted average color of the `s` × `s` block at (x0, y0); alpha = coverage.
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

/// Gx.cellGrid: the average colors of `s` px cells: (colors row by row, cells across, cells down).
fn cell_grid(src: &[i32], w: usize, h: usize, s: i32) -> (Vec<i32>, i32, i32) {
    let ss = s.max(1);
    let (wi, hi) = (w as i32, h as i32);
    let cw = (wi + ss - 1) / ss;
    let chh = (hi + ss - 1) / ss;
    let mut out = vec![0i32; (cw * chh) as usize];
    for j in 0..chh {
        for i in 0..cw {
            out[(j * cw + i) as usize] = block_avg(src, wi, hi, i * ss, j * ss, ss);
        }
    }
    (out, cw, chh)
}

/// ink (GenFx12a.kt): 0..1 as an alpha 0..255.
#[inline]
fn ink(a: f32) -> i32 { (a.clamp(0.0, 1.0) * 255.0 + 0.5) as i32 }

/// The average color (alpha > 128 pixels, opaque) of GOOEY / MORPH_SHAPE, or `none`.
fn avg_color(src: &[i32], none: i32) -> i32 {
    let (mut ar, mut ag, mut ab, mut an) = (0f32, 0f32, 0f32, 0f32);
    for &c in src {
        if ca(c) > 128 {
            ar += rf(c);
            ag += gf(c);
            ab += bf(c);
            an += 1.0;
        }
    }
    if an > 0.0 { rgb(255, ar / an, ag / an, ab / an) } else { none }
}

// ---- GenFx11b.kt ---------------------------------------------------------------------------------

/// INFLATE. ints: shine (0/1); floats: k (amt × pulse), rb.
fn inflate(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let shine = a.b(0);
    let (k, rb) = (a.f(0), a.f(1));
    let b = blur(&alphas(src), w, h, 1.max((rb * 0.5) as i32));
    let push = k * rb * rb * 1.2;
    for y in 0..h {
        for x in 0..w {
            let gx = (b[y * w + (w - 1).min(x + 1)] - b[y * w + x.saturating_sub(1)]) * 0.5;
            let gy = (b[(h - 1).min(y + 1) * w + x] - b[y.saturating_sub(1) * w + x]) * 0.5;
            let mut s = sample(src, w, h, x as f32 + 0.5 + gx * push, y as f32 + 0.5 + gy * push);
            if ca(s) == 0 { continue; }
            if shine {
                let l = cl((gx + gy) * rb * 1.4) * 0.35 * k - cl(-(gx + gy) * rb * 1.4) * 0.2 * k;
                s = rgb(ca(s), rf(s) + l, gf(s) + l, bf(s) + l);
            }
            dst[y * w + x] = s;
        }
    }
}

/// GOOEY. ints: blob count, gloss (0/1), sr (blur radius), seed, n; floats: br0, reach, rad, cx, cy, t.
fn gooey(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (nb, gloss, sr, seed, n) = (a.i(0), a.b(1), a.i(2), a.i(3), a.i(4));
    let (br0, reach, rad, cx, cy, t) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let nbu = nb.max(0) as usize;
    let al = alphas(src);
    let (mut ex, mut ey, mut ec, mut ux, mut uy) = (vec![0f32; nbu], vec![0f32; nbu], vec![0i32; nbu], vec![0f32; nbu], vec![0f32; nbu]);
    let avg = avg_color(src, 0);
    for k in 0..nbu {
        let ki = k as i32;
        let ang = TAU * (ki as f32 + ghash(ki, 1, 0, seed) * 0.7) / nb as f32 + 0.5 * PIF;
        ux[k] = kcos(ang);
        uy[k] = ksin(ang);
        let mut d = 0f32;
        let mut last = 0f32;
        while d < rad * 2.5 {
            let xx = (cx + ux[k] * d) as i32;
            let yy = (cy + uy[k] * d) as i32;
            if !(xx >= 0 && (xx as usize) < w) || !(yy >= 0 && (yy as usize) < h) { break; }
            if al[yy as usize * w + xx as usize] > 0.5 { last = d; }
            d += 1.0;
        }
        ex[k] = cx + ux[k] * (last - br0 * 0.3);
        ey[k] = cy + uy[k] * (last - br0 * 0.3);
        let sc = sample(src, w, h, cx + ux[k] * 0f32.max(last - 2.0), cy + uy[k] * 0f32.max(last - 2.0));
        ec[k] = if ca(sc) < 100 { avg } else { sc };
    }
    let (mut px, mut py, mut pr) = (vec![0f32; nbu], vec![0f32; nbu], vec![0f32; nbu]);
    for k in 0..nbu {
        let q = ksin(PIF * fr(n as f32 * t + ghash(k as i32, 2, 0, seed)));
        px[k] = ex[k] + ux[k] * reach * q;
        py[k] = ey[k] + uy[k] * reach * q;
        pr[k] = br0 * (1.0 - 0.3 * q);
    }
    let f = blur(&al, w, h, sr);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let mut v = f[i];
            let mut bk: i32 = -1;
            let mut bv = 0f32;
            let (xf, yf) = (x as f32, y as f32);
            for k in 0..nbu {
                let dx = xf + 0.5 - px[k];
                let dy = yf + 0.5 - py[k];
                let r = pr[k] * 1.6;
                let g1 = { let it = cl(1.0 - (dx * dx + dy * dy) / (r * r)); it * it };
                let sx = px[k] - ex[k];
                let sy = py[k] - ey[k];
                let sl = (sx * sx + sy * sy).max(1e-3);
                let tq = cl(((xf + 0.5 - ex[k]) * sx + (yf + 0.5 - ey[k]) * sy) / sl);
                let nx = xf + 0.5 - (ex[k] + sx * tq);
                let ny = yf + 0.5 - (ey[k] + sy * tq);
                let nr = pr[k] * 0.8;
                let g2 = { let it = cl(1.0 - (nx * nx + ny * ny) / (nr * nr)); it * it } * 0.8;
                let g = g1.max(g2);
                v += g;
                if g > bv {
                    bv = g;
                    bk = k as i32;
                }
            }
            let av = sm(0.42, 0.58, v);
            let s = src[i];
            if av <= 0.0 && ca(s) == 0 { continue; }
            let mut o = if ca(s) > 100 { s } else if bk >= 0 { ec[bk as usize] } else { avg };
            if gloss && ca(s) <= 100 {
                let l = 0.3 * cl(1.0 - (v - 0.62).abs() * 8.0);
                o = rgb(255, rf(o) + l, gf(o) + l, bf(o) + l);
            }
            dst[i] = with_a(o, ca(s).max((av * 255.0) as i32));
        }
    }
}

/// WIGGLEGRAM. ints: depth from brightness (0/1); floats: sh, rad.
fn wigglegram(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let by_lum = a.b(0);
    let (sh, rad) = (a.f(0), a.f(1));
    let dep = if by_lum { lums(src) } else { height_of(src, w, h, rad * 0.5, true) };
    for y in 0..h {
        for x in 0..w {
            let x1 = x as f32 + 0.5 - sh * (dep[y * w + x] - 0.5) * 2.0;
            let x2 = x as f32 + 0.5 - sh * (bil(&dep, w, h, x1, y as f32 + 0.5) - 0.5) * 2.0;
            dst[y * w + x] = sample(src, w, h, x2, y as f32 + 0.5);
        }
    }
}

/// LENTICULAR. ints: other image (0..3), other color; floats: stripe s, f, cx, bounds.left.
fn lenticular(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ot, oc) = (a.i(0), a.i(1));
    let (s, f, cx, left) = (a.f(0), a.f(1), a.f(2), a.f(3));
    for y in 0..h {
        for x in 0..w {
            let av = src[y * w + x];
            let (xf, yf) = (x as f32, y as f32);
            let bimg = match ot {
                0 => sample(src, w, h, 2.0 * cx - xf - 0.5, yf + 0.5),
                1 => if ca(av) == 0 { 0 } else { rgb(ca(av), 1.0 - rf(av), 1.0 - gf(av), 1.0 - bf(av)) },
                2 => if ca(av) == 0 { 0 } else { hue_rot(av, 180.0) },
                _ => if ca(av) == 0 { 0 } else { mix_rgb(av, oc, 0.75) },
            };
            if ca(av) == 0 && ca(bimg) == 0 { continue; }
            let uu = fr((xf - left) / s);
            let view = f + (xf - cx) / w as f32 * 0.4;
            let bw = sm(0.4, 0.6, view + (uu - 0.5) * 0.12);
            let o = if ca(av) == 0 { fade(bimg, bw) } else if ca(bimg) == 0 { fade(av, 1.0 - bw) } else { mix(av, bimg, bw) };
            let sh = 0.86 + 0.14 * ksin(PIF * uu);
            let spc = kpow(cl(1.0 - (uu - fr(view)).abs() * 5.0), 6.0) * 0.25;
            dst[y * w + x] = rgb(ca(o), rf(o) * sh + spc, gf(o) * sh + spc, bf(o) * sh + spc);
        }
    }
}

/// CRUMBLE_PILE. ints: grain s, floorY (bounds.bottom.toInt()), seed; floats: g (1 − shown).
fn crumble_pile(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w as i32, a.h as i32);
    let (s, floor_y, seed) = (a.i(0), a.i(1), a.i(2));
    let g = a.f(0);
    let gw = (w + s - 1) / s;
    let gh = (h + s - 1) / s;
    let solid: Vec<bool> = (0..gw * gh)
        .map(|k| ca(src[((h - 1).min((k / gw) * s + s / 2) * w + (w - 1).min((k % gw) * s + s / 2)) as usize]) > 128)
        .collect();
    for i in 0..gw {
        let mut stack = 0i32;
        for j in (0..gh).rev() {
            if !solid[(j * gw + i) as usize] { continue; }
            let ty = floor_y - (stack + 1) * s;
            stack += 1;
            let y0 = j * s;
            let st = ghash(i, j, 1, seed) * 0.4 + (1.0 - j as f32 / gh as f32) * 0.1;
            let e = { let it = cl((g - st) / 0.55); it * it };
            let ny = lerp(y0 as f32, (ty as f32).max(y0 as f32), e) as i32;
            let nx = i * s + ((ghash(i, j, 2, seed) - 0.5) * s as f32 * 3.0 * e) as i32;
            for yy in 0..s {
                for xx in 0..s {
                    let sx = i * s + xx;
                    let sy = y0 + yy;
                    let dx = nx + xx;
                    let dy = ny + yy;
                    if sx >= w || sy >= h || !(0..w).contains(&dx) || !(0..h).contains(&dy) { continue; }
                    let v = src[(sy * w + sx) as usize];
                    if ca(v) != 0 { dst[(dy * w + dx) as usize] = v; }
                }
            }
        }
    }
}

/// LENS_DIRT. ints: cell size cs, glow color, seed; floats: sc, threshold, amt.
fn lens_dirt(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (cs, tc, seed) = (a.i(0), a.i(1), a.i(2));
    let (sc, th, amt) = (a.f(0), a.f(1), a.f(2));
    let (gc, gcw, gch) = cell_grid(src, w, h, cs);
    let gl: Vec<f32> = gc.iter().map(|&c| lum(c) * ca(c) as f32 / 255.0).collect();
    let gcw_u = gcw as usize;
    let csf = cs as f32;
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let (xf, yf) = (x as f32, y as f32);
            let fx0 = ((xf + 0.5) / csf - 0.5).clamp(0.0, gcw as f32 - 1.0);
            let fy0 = ((yf + 0.5) / csf - 0.5).clamp(0.0, gch as f32 - 1.0);
            let ix = fx0 as i32;
            let iy = fy0 as i32;
            let ax = fx0 - ix as f32;
            let ay = fy0 - iy as f32;
            let ix1 = (gcw - 1).min(ix + 1) as usize;
            let iy1 = (gch - 1).min(iy + 1) as usize;
            let (ix, iy) = (ix as usize, iy as usize);
            let bl = lerp(
                lerp(gl[iy * gcw_u + ix], gl[iy * gcw_u + ix1], ax),
                lerp(gl[iy1 * gcw_u + ix], gl[iy1 * gcw_u + ix1], ax),
                ay,
            );
            let sm0 = kpow(cl((fbm(xf / sc, yf / sc, seed) - 0.45) * 2.2), 2.0);
            let v = vor(xf, yf, sc * 0.15, 3, seed);
            let speck = if v[2] < 0.25 { cl(1.0 - v[0] * 6.0) } else { 0.0 };
            let dirt = cl(sm0 * 0.8 + speck * 0.7);
            let k = dirt * sm(th * 0.8, 1.0, bl) * amt;
            if k <= 0.002 {
                dst[i] = s;
                continue;
            }
            let al = ca(s).max((k * 255.0) as i32);
            let (sa, af) = (ca(s) as f32, al as f32);
            dst[i] = rgb(al, rf(s) * sa / af + rf(tc) * k, gf(s) * sa / af + gf(tc) * k, bf(s) * sa / af + bf(tc) * k);
        }
    }
}

/// STEAMY_GLASS. ints: cell size cs, fog color, seed; floats: amt, drops, q (−1 = no wipe), xw, clearK, bh,
/// view left, view width, view centerY, u.
fn steamy_glass(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (cs, fc, seed) = (a.i(0), a.i(1), a.i(2));
    let (amt, dr, q, xw, clear_k, bh) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let (rl, rw, rcy, u) = (a.f(6), a.f(7), a.f(8), a.f(9));
    let (gc, gcw, gch) = cell_grid(src, w, h, cs);
    let gcw_u = gcw as usize;
    let csf = cs as f32;
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let (xf, yf) = (x as f32, y as f32);
            let fx0 = ((xf + 0.5) / csf - 0.5).clamp(0.0, gcw as f32 - 1.0);
            let fy0 = ((yf + 0.5) / csf - 0.5).clamp(0.0, gch as f32 - 1.0);
            let ix = fx0 as i32;
            let iy = fy0 as i32;
            let ax = fx0 - ix as f32;
            let ay = fy0 - iy as f32;
            let ix1 = (gcw - 1).min(ix + 1) as usize;
            let iy1 = (gch - 1).min(iy + 1) as usize;
            let (ix, iy) = (ix as usize, iy as usize);
            let bl = mix(
                mix(gc[iy * gcw_u + ix], gc[iy * gcw_u + ix1], ax),
                mix(gc[iy1 * gcw_u + ix], gc[iy1 * gcw_u + ix1], ax),
                ay,
            );
            let fog_a = (ca(bl) as f32).max(255.0 * amt * 0.55);
            let fogged = with_a(mix(with_a(bl, 255), fc, 0.35 + 0.4 * amt * (1.0 - ca(bl) as f32 / 255.0)), fog_a as i32);
            let mut clear = 0f32;
            if q >= 0.0 && xf < xw {
                let yc = rcy + ksin((xf - rl) / rw * TAU) * bh * 0.25;
                clear = (1.0
                    - sm(bh * 0.4, bh * 0.55, (yf - yc).abs() + (noise(xf / (u * 0.02), yf / (u * 0.02), seed) - 0.5) * bh * 0.2))
                    * clear_k;
            }
            if dr > 0.0 {
                let v = vor(xf, yf, u * 0.04, 9, seed);
                if v[2] < dr * 0.5 { clear = clear.max(cl((0.18 - v[0]) * 12.0)); }
            }
            dst[i] = if clear <= 0.0 { fogged } else if clear >= 1.0 { s } else { mix(fogged, s, clear) };
        }
    }
}

// ---- GenFx12a.kt ---------------------------------------------------------------------------------

/// LENS_FRINGE. floats: ox, oy, rr, k0, center.
fn lens_fringe(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (ox, oy, rr, k0, cz) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let dx = x as f32 + 0.5 - ox;
            let dy = y as f32 + 0.5 - oy;
            let k = k0 * sm(cz * 0.8, 1.0, ksqrt(dx * dx + dy * dy) / rr);
            if k <= 0.0005 {
                dst[i] = src[i];
                continue;
            }
            let sr = sample(src, w, h, ox + dx * (1.0 + k), oy + dy * (1.0 + k));
            let sb = sample(src, w, h, ox + dx * (1.0 - k), oy + dy * (1.0 - k));
            let sg = src[i];
            let al = ca(sr).max(ca(sg).max(ca(sb)));
            if al == 0 {
                dst[i] = 0;
                continue;
            }
            dst[i] = (al << 24) | ((cr(sr) * ca(sr) / al) << 16) | ((cg(sg) * ca(sg) / al) << 8) | (cb(sb) * ca(sb) / al);
        }
    }
}

/// UNDERWATER_VIEW. ints: water color, rays (0/1); floats: tint, ampl, wl, ph, sway, view top, view height,
/// view centerX, view width.
fn underwater_view(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (wc, rays) = (a.i(0), a.b(1));
    let (tn, ampl, wl, ph, sway) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let (rt, rh, rcx, rw) = (a.f(5), a.f(6), a.f(7), a.f(8));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let (xi, yi) = (x as i32, y as i32);
            let (xf, yf) = (xi as f32, yi as f32);
            let sx = xf + 0.5 + ksin(yf / wl * TAU + ph) * ampl + ksin((xi + yi) as f32 / wl * TAU * 0.6 - ph) * ampl * 0.5;
            let sy = yf + 0.5 + kcos(xf / wl * TAU * 0.8 + ph) * ampl * 0.6;
            let s = if ampl > 0.0 { sample(src, w, h, sx, sy) } else { src[i] };
            if ca(s) == 0 {
                dst[i] = 0;
                continue;
            }
            let depth = cl((yf - rt) / rh);
            let mut o = mix_rgb(s, wc, tn * (0.35 + 0.4 * depth));
            if rays {
                let rx = (xf - rcx) / rw + (yf - rt) / rh * 0.35;
                let rb = kpow(0f32.max(ksin(rx * 28.0 + sway)), 4.0) * (1.0 - depth) * 0.35;
                if rb > 0.002 { o = rgb(ca(o), rf(o) + rb, gf(o) + rb, bf(o) + rb); }
            }
            dst[i] = o;
        }
    }
}

/// ANAMORPHIC. ints: streak color; floats: threshold, kk, dec, g.
fn anamorphic(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let lc = a.i(0);
    let (th, kk, dec, g) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let mut e = vec![0f32; w * h];
    let mut o = vec![0f32; w * h];
    let inv = 1.0 / 0.02f32.max(1.0 - th);
    for (i, &s) in src.iter().enumerate() {
        e[i] = 0f32.max(lum(s) - th) * inv * ca(s) as f32 / 255.0;
    }
    for y in 0..h {
        let row = y * w;
        let mut acc = 0f32;
        for x in 0..w {
            acc = acc * dec + e[row + x];
            o[row + x] = acc;
        }
        acc = 0.0;
        for x in (0..w).rev() {
            acc = acc * dec + e[row + x];
            o[row + x] += acc - e[row + x];
        }
    }
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let v = (o[y.saturating_sub(1) * w + x] + 2.0 * o[i] + o[(h - 1).min(y + 1) * w + x]) * 0.25;
            let st = (1.0 - kexp(-v * g)) * kk;
            if st <= 0.002 {
                dst[i] = s;
                continue;
            }
            let al = ca(s).max(255.min((st * 255.0) as i32));
            let sa = ca(s) as f32 / 255.0;
            let ia = 255.0 / al as f32;
            dst[i] = rgb(al, (rf(s) * sa + rf(lc) * st) * ia, (gf(s) * sa + gf(lc) * st) * ia, (bf(s) * sa + bf(lc) * st) * ia);
        }
    }
}

/// LCD_PRESS. floats: amt, px, py, press, rad (press size), ring, ringFade.
fn lcd_press(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (amt, px, py, press, rad, ring, ring_fade) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5), a.f(6));
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let dx = x as f32 + 0.5 - px;
            let dy = y as f32 + 0.5 - py;
            let d = ksqrt(dx * dx + dy * dy);
            let crr = d / (rad * 0.45);
            let core = if crr > 3.0 { 0.0 } else { kexp(-crr * crr) * press };
            let br = (d - ring) / (rad * 0.35);
            let band = if br.abs() > 3.0 { 0.0 } else { kexp(-br * br) * ring_fade };
            if core + band < 0.003 {
                dst[i] = src[i];
                continue;
            }
            let pull = 1.0 - core * 0.12 * amt;
            let s = sample(src, w, h, px + dx * pull, py + dy * pull);
            let ph = d / (rad * 0.12);
            let bk = band * amt * 0.55;
            let dk = core * amt * 0.8;
            let al = ca(s).max(255.min(((bk * 0.8 + core * amt * 0.7) * 255.0) as i32));
            if al == 0 {
                dst[i] = 0;
                continue;
            }
            let sa = ca(s) as f32 / 255.0;
            let ia = 255.0 / al as f32;
            dst[i] = rgb(
                al,
                (rf(s) * sa * (1.0 - dk) + (0.5 + 0.5 * ksin(ph)) * bk) * ia,
                (gf(s) * sa * (1.0 - dk) + (0.5 + 0.5 * ksin(ph + 2.1)) * bk) * ia,
                (bf(s) * sa * (1.0 - dk) + (0.5 + 0.5 * ksin(ph + 4.2)) * bk) * ia,
            );
        }
    }
}

// ---- GenFx12b.kt ---------------------------------------------------------------------------------

/// PEEPHOLE. ints: door color (alpha 255); floats: rr, ox, oy, ex.
fn peephole(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let dc = a.i(0);
    let (rr, ox, oy, ex) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let rim = 0xFF6B5A3Au32 as i32;
    let reach = 1.7f32;
    let blk = 0xFF000000u32 as i32;
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let dx = x as f32 + 0.5 - ox;
            let dy = y as f32 + 0.5 - oy;
            let d = ksqrt(dx * dx + dy * dy) / rr;
            if d >= 1.0 {
                dst[i] = if d < 1.07 { mix(rim, dc, sm(1.0, 1.07, d)) } else { dc };
                continue;
            }
            let f = if d < 1e-4 { 0.0 } else { kpow(d, ex - 1.0) * reach };
            let s = sample(src, w, h, ox + dx * f, oy + dy * f);
            let dk = sm(0.65, 1.0, d) * 0.7;
            dst[i] = if ca(s) == 0 { if dk > 0.01 { with_a(blk, ink(dk)) } else { 0 } } else { mix_rgb(s, blk, dk) };
        }
    }
}
