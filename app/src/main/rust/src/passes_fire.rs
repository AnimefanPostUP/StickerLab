//! GenFxFire.kt, GenFxLight.kt, GenFxSmear.kt passes (ids 2xx). See passes.rs for the porting rules.
//!
//! `seed` in the layouts below is Gx.seed: Gx.hash(a, b, c) = hash01(a, b, c + seed) and
//! Gx.noise(x, y, s) = Px.noise(x, y, seed + s). "sway" = the three floats of the maker's
//! blazeSway() / spiritSway() / glowSway() / inkSway() (amplitude, frequency, phase); the rows are
//! made here as Gx.swayRows does.

use crate::passes::*;

pub const BLAZE: i32 = 201;
pub const SPIRIT_FLAME: i32 = 202;
pub const CARTOON_FIRE: i32 = 203;
pub const PIXEL_FIRE: i32 = 204;
pub const BURNING_UP: i32 = 205;
pub const RED_HOT: i32 = 206;
pub const RISING_GLOW: i32 = 207;
pub const LIGHT_BEAMS: i32 = 208;
pub const FIRE_SPARKS: i32 = 209;
pub const SMOKY_FLAME: i32 = 210;
pub const POWER_AURA: i32 = 211;
pub const RAINBOW_GLOW: i32 = 212;
pub const PIXEL_SMEAR: i32 = 213;
pub const DRIFT_AWAY: i32 = 214;
pub const WIND_STREAKS: i32 = 215;
pub const MELT_SMEAR: i32 = 216;
pub const ECHO_SMEAR: i32 = 217;
pub const CHROMA_SMEAR: i32 = 218;
pub const DITHER_SMEAR: i32 = 219;
pub const SAND_BLOW: i32 = 220;
pub const GLITCH_DRAG: i32 = 221;
pub const INK_BLEED: i32 = 222;

pub fn run(id: i32, a: &Args, src: &[i32], dst: &mut [i32]) -> bool {
    match id {
        BLAZE => blaze(a, src, dst),
        SPIRIT_FLAME => spirit_flame(a, src, dst),
        CARTOON_FIRE => cartoon_fire(a, src, dst),
        PIXEL_FIRE => pixel_fire(a, src, dst),
        BURNING_UP => burning_up(a, src, dst),
        RED_HOT => red_hot(a, src, dst),
        RISING_GLOW => rising_glow(a, src, dst),
        LIGHT_BEAMS => light_beams(a, src, dst),
        FIRE_SPARKS => fire_sparks(a, src, dst),
        SMOKY_FLAME => smoky_flame(a, src, dst),
        POWER_AURA => power_aura(a, src, dst),
        RAINBOW_GLOW => rainbow_glow(a, src, dst),
        PIXEL_SMEAR => pixel_smear(a, src, dst),
        DRIFT_AWAY => drift_away(a, src, dst),
        WIND_STREAKS => wind_streaks(a, src, dst),
        MELT_SMEAR => melt_smear(a, src, dst),
        ECHO_SMEAR => echo_smear(a, src, dst),
        CHROMA_SMEAR => chroma_smear(a, src, dst),
        DITHER_SMEAR => dither_smear(a, src, dst),
        SAND_BLOW => sand_blow(a, src, dst),
        GLITCH_DRAG => glitch_drag(a, src, dst),
        INK_BLEED => ink_bleed(a, src, dst),
        _ => return false,
    }
    true
}

// ---- helpers (GenFxFire.kt, GenFxSmear.kt, Gx) --------------------------------------------------

const WHITE: i32 = 0xFFFFFFFFu32 as i32;
const BLACK: i32 = 0xFF000000u32 as i32;
/// GenFxFire.kt FAR
const FAR: f32 = 1e9;
/// GenFxFire.kt SOLID
const SOLID: i32 = 100;

/// Gx.hash
#[inline] fn hash(seed: i32, a: i32, b: i32, c: i32) -> f32 { hash01(a, b, c.wrapping_add(seed)) }
/// Gx.noise
#[inline] fn gnoise(seed: i32, x: f32, y: f32, s: i32) -> f32 { noise(x, y, seed.wrapping_add(s)) }

/// Gx.swayRows (null when amp <= 0).
fn sway_rows(h: usize, amp: f32, freq: f32, ph: f32) -> Option<Vec<i32>> {
    if amp <= 0.0 { return None; }
    Some((0..h as i32).map(|y| kfloor(amp * ksin(y as f32 * freq + ph) + 0.5) as i32).collect())
}

/// Gx.below: per pixel the distance (px) down to the first wanted pixel (FAR = none) and its index (-1 = none / frame bottom).
fn below(src: &[i32], w: usize, h: usize, sway: Option<&[i32]>, solid: bool) -> (Vec<f32>, Vec<i32>) {
    let mut d = vec![FAR; w * h];
    let mut at = vec![-1i32; w * h];
    let (wi, hi) = (w as i32, h as i32);
    for x in 0..wi {
        let mut last = if solid { -1 } else { hi };
        let mut last_i = -1i32;
        for y in (0..hi).rev() {
            let i0 = y * wi + x;
            let xs = match sway { None => x, Some(s) => (x + s[y as usize]).clamp(0, wi - 1) };
            let i = y * wi + xs;
            if (ca(src[i0 as usize]) > SOLID) == solid {
                last = y;
                last_i = i0;
            } else if i != i0 && (ca(src[i as usize]) > SOLID) == solid {
                last = if solid { y + 1 } else { y };
                last_i = i;
            }
            if last >= 0 {
                d[i0 as usize] = (last - y) as f32;
                at[i0 as usize] = last_i;
            }
        }
    }
    (d, at)
}

/// Gx.fbm2
#[inline]
fn fbm2(seed: i32, x: f32, y: f32, s: i32) -> f32 {
    gnoise(seed, x, y, s) * 0.65 + gnoise(seed, x * 2.1, y * 2.1, s + 5) * 0.35
}

/// Gx.flowUp
fn flow_up(seed: i32, x: f32, y: f32, q: f32, s: i32) -> f32 {
    let a = fbm2(seed, x, y + q * 2.0, s);
    let b = fbm2(seed, x, y + (q - 1.0) * 2.0, s);
    let v = (1.0 - q) * a + q * b;
    cl(0.5 + (v - 0.5) / ksqrt((1.0 - q) * (1.0 - q) + q * q))
}

/// overPx: straight `top` over straight `bot`.
fn over_px(top: i32, bot: i32) -> i32 {
    let ta = ca(top);
    let ba = ca(bot);
    if ta == 255 || ba == 0 { return top; }
    if ta == 0 { return bot; }
    let a = ta as f32 / 255.0;
    let b = ba as f32 / 255.0 * (1.0 - a);
    let o = a + b;
    let ch = |sh: i32| -> i32 { (((((top >> sh) & 0xFF) as f32 * a + ((bot >> sh) & 0xFF) as f32 * b) / o + 0.5) as i32).clamp(0, 255) };
    (((o * 255.0 + 0.5) as i32).clamp(0, 255) << 24) | (ch(16) << 16) | (ch(8) << 8) | ch(0)
}

/// Gx.grad3
fn grad3(v: f32, a: i32, b: i32, c: i32) -> i32 {
    if v < 0.5 { mix(a, b, v * 2.0) } else { mix(b, c, v * 2.0 - 2.0 * 0.5) }
}

/// Gx.blazeAt
fn blaze_at(k: f32, nz: f32, fierce: f32, c1: i32, c2: i32, c3: i32) -> i32 {
    let v = (1.0 - k) * (0.6 + 0.5 * fierce + 0.9 * nz) - 0.15;
    let a = sm(0.0, 0.25, v);
    if a <= 0.004 { return 0; }
    let heat = cl(1.1 - k * 1.2 + (nz - 0.5) * 0.5);
    with_a(grad3(1.0 - heat, c1, c2, c3), (a * 255.0 + 0.5) as i32)
}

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

/// turnsOf (GenFxCore.kt): atan2 as turns 0..1.
fn turns_of(y: f32, x: f32) -> f32 {
    let a = ((y as f64).atan2(x as f64) as f32) / TAU;
    if a < 0.0 { a + 1.0 } else { a }
}

/// bayer4 (GenFxSmear.kt)
fn bayer4(x: i32, y: i32) -> f32 {
    let b2 = |a: i32, b: i32| (2 * a + 3 * b) % 4;
    ((4 * b2(x & 1, y & 1) + b2((x >> 1) & 1, (y >> 1) & 1)) as f32 + 0.5) / 16.0
}

// ---- GenFxFire.kt ---------------------------------------------------------------------------------

/// BLAZE. ints: seed, c1, c2, c3; floats: len, sc, q, amt, sway (3).
fn blaze(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, c1, c2, c3) = (a.i(0), a.i(1), a.i(2), a.i(3));
    let (len, sc, q, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let sway = sway_rows(h, a.f(4), a.f(5), a.f(6));
    let (bd, _) = below(src, w, h, sway.as_deref(), true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > len { continue; }
            dst[i] = blaze_at(d / len, flow_up(seed, x as f32 / sc, y as f32 / sc, q, 0), amt, c1, c2, c3);
        }
    }
}

/// SPIRIT_FLAME. ints: c1, c2; floats: len, ph, u, amt, sway (3).
fn spirit_flame(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (c1, c2) = (a.i(0), a.i(1));
    let (len, ph, u, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let sway = sway_rows(h, a.f(4), a.f(5), a.f(6));
    let (bd, _) = below(src, w, h, sway.as_deref(), true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > len { continue; }
            let k = d / len;
            let wv = 0.5 + 0.5 * ksin(x as f32 / u * TAU * 7.0 + 3.0 * ksin(y as f32 / u * TAU * 2.5 - ph) + ph);
            let v = (1.0 - k) * (0.4 + 0.6 * wv) * amt;
            if v < 0.004 { continue; }
            dst[i] = with_a(mix(c1, c2, ksqrt(k)), (cl(v) * 255.0 + 0.5) as i32);
        }
    }
}

/// CARTOON_FIRE. ints: seed, c1, c2, c3, line; floats: len, tw, ph, ol.
fn cartoon_fire(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, c1, c2, c3, line) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let (len, tw, ph, ol) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let (bd, _) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > len { continue; }
            let jf = kfloor(x as f32 / tw);
            let f = x as f32 / tw - jf;
            let j = jf as i32;
            let tri = 1.0 - (2.0 * f - 1.0).abs();
            let prof = len * (0.3 + 0.7 * kpow(tri, 0.7) * (0.55 + 0.45 * hash(seed, j, 0, 0)) * (0.85 + 0.15 * ksin(ph + j as f32 * 1.7)));
            if d > prof { continue; }
            let k = d / prof;
            dst[i] = if ol > 0.0 && d > prof - ol {
                with_a(line, 255)
            } else {
                with_a(if k < 0.4 { c1 } else if k < 0.72 { c2 } else { c3 }, 255)
            };
        }
    }
}

/// PIXEL_FIRE. ints: seed, bs, c1, c2, c3, hot; floats: len, q, sc.
fn pixel_fire(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, bs, c1, c2, c3, hot) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4), a.i(5));
    let (len, q, sc) = (a.f(0), a.f(1), a.f(2));
    let (bd, _) = below(src, w, h, None, true);
    let (wi, hi) = (w as i32, h as i32);
    for y in 0..hi {
        for x in 0..wi {
            let bx = (x / bs * bs + bs / 2).min(wi - 1);
            let by = (y / bs * bs + bs / 2).min(hi - 1);
            let d = bd[(by * wi + bx) as usize];
            if d <= 0.0 || d > len { continue; }
            let k = d / len;
            let v = (1.0 - k) * (0.5 + 0.9 * flow_up(seed, bx as f32 / sc, by as f32 / sc, q, 0)) - 0.3;
            if v <= 0.08 { continue; }
            let lv = kfloor(cl(v) * 4.0) as i32;
            dst[(y * wi + x) as usize] = with_a(match lv { 0 => c3, 1 => c2, 2 => c1, _ => hot }, 255);
        }
    }
}

/// BURNING_UP. ints: seed, c1, c2, c3, lick; floats: len, sc, q, amt.
fn burning_up(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, c1, c2, c3, lick) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let (len, sc, q, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let chr = 0xFF1A0E08u32 as i32;
    let (bd, _) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            let (xf, yf) = (x as f32, y as f32);
            let fire = if d > 0.0 && d <= len { blaze_at(d / len, flow_up(seed, xf / sc, yf / sc, q, 0), 0.5, c1, c2, c3) } else { 0 };
            if ca(s) == 0 {
                dst[i] = fire;
                continue;
            }
            let mut v = mix_rgb(s, chr, amt * 0.8);
            let crack = 1.0 - sm(0.0, 0.06, (flow_up(seed, xf / (sc * 0.6), yf / (sc * 0.6), q, 7) - 0.5).abs());
            v = mix_rgb(v, c2, crack * amt);
            v = mix_rgb(v, lick, sm(0.55, 0.85, flow_up(seed, xf / sc, yf / sc, q, 0)) * 0.85);
            dst[i] = over_px(v, fire);
        }
    }
}

/// RED_HOT. ints: c1, c2, c3; floats: hr, pul, amt.
fn red_hot(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (c1, c2, c3) = (a.i(0), a.i(1), a.i(2));
    let (hr, pul, amt) = (a.f(0), a.f(1), a.f(2));
    let (bd, _) = below(src, w, h, None, false);
    for i in 0..src.len() {
        let s = src[i];
        if ca(s) == 0 { continue; }
        let heat = kexp(-bd[i] / hr) * pul;
        let hc = if heat > 0.5 { mix(c2, c1, (heat - 0.5) * 2.0) } else { mix(c3, c2, heat * 2.0) };
        dst[i] = with_a(mix_rgb(s, hc, cl(heat * 1.4) * amt), ca(s));
    }
}

/// RISING_GLOW. ints: own (0/1), color, sp; floats: len, wl, t, amt, sway (3).
fn rising_glow(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (own, cc, sp) = (a.b(0), a.i(1), a.i(2));
    let (len, wl, t, amt) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let sway = sway_rows(h, a.f(4), a.f(5), a.f(6));
    let (bd, bat) = below(src, w, h, sway.as_deref(), true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > len { continue; }
            let k = d / len;
            let wave = if sp == 0 { 1.0 } else { 0.75 + 0.25 * ksin(TAU * (y as f32 / wl + sp as f32 * t)) };
            let al = amt * kexp(-k * 2.0) * (1.0 - k) * wave;
            if al < 0.004 { continue; }
            let c = if own && bat[i] >= 0 { src[bat[i] as usize] } else { cc };
            dst[i] = with_a(c, (cl(al) * 255.0 + 0.5) as i32);
        }
    }
}

/// LIGHT_BEAMS. ints: seed, color, n; floats: len, bw, dens, t, amt.
fn light_beams(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, cc, n) = (a.i(0), a.i(1), a.i(2));
    let (len, bw, dens, t, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let (bd, _) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 { continue; }
            let jf = kfloor(x as f32 / bw);
            let j = jf as i32;
            if hash(seed, j, 0, 1) >= dens { continue; }
            let lj = len * (0.35 + 0.65 * hash(seed, j, 0, 2));
            if d > lj { continue; }
            let prof = 1.0 - (2.0 * (x as f32 / bw - jf) - 1.0).abs();
            let fl = 0.6 + 0.4 * ksin(TAU * (n as f32 * t + hash(seed, j, 0, 3)));
            let al = amt * prof * kpow(1.0 - d / lj, 1.3) * fl;
            if al < 0.004 { continue; }
            dst[i] = with_a(mix(cc, WHITE, prof * prof * prof * 0.7), (cl(al) * 255.0 + 0.5) as i32);
        }
    }
}

/// FIRE_SPARKS. ints: seed, nc, c1, c2, c3; floats: len, cs, shift, dens, r, amt.
fn fire_sparks(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, nc, c1, c2, c3) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let (len, cs, shift, dens, r, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4), a.f(5));
    let (bd, _) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > len { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let j = kfloor(xf / cs) as i32;
            let ci = kfloor((yf + shift) / cs) as i32;
            let im = ci.rem_euclid(nc);
            if hash(seed, j, im, 5) >= dens { continue; }
            let sx = (j as f32 + 0.25 + 0.5 * hash(seed, j, im, 6)) * cs;
            let sy = (ci as f32 + 0.25 + 0.5 * hash(seed, j, im, 7)) * cs - shift;
            let dx = (xf + 0.5 - sx) / r;
            let dy = (yf + 0.5 - sy) / r;
            let glow = kexp(-(dx * dx + dy * dy));
            let k = d / len;
            let al = amt * glow * (1.0 - k);
            if al < 0.004 { continue; }
            dst[i] = with_a(grad3(k, c1, c2, c3), (cl(al) * 255.0 + 0.5) as i32);
        }
    }
}

/// SMOKY_FLAME. ints: seed, c1, c2, c3, smoke color; floats: len, tot, sc, q, s0, sway (3).
fn smoky_flame(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, c1, c2, c3, smoke) = (a.i(0), a.i(1), a.i(2), a.i(3), a.i(4));
    let (len, tot, sc, q, s0) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let sway = sway_rows(h, a.f(5), a.f(6), a.f(7));
    let (bd, _) = below(src, w, h, sway.as_deref(), true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let d = bd[i];
            if d <= 0.0 || d > tot { continue; }
            let (xf, yf) = (x as f32, y as f32);
            let fire = if d <= len { blaze_at(d / len, flow_up(seed, xf / sc, yf / sc, q, 0), 0.6, c1, c2, c3) } else { 0 };
            let mut out = fire;
            if d > s0 && tot > len {
                let ks = cl((d - s0) / (tot - s0));
                let sa = sm(0.35, 0.75, flow_up(seed, xf / (sc * 1.6), yf / (sc * 1.6), q, 11)) * (1.0 - ks) * sm(0.0, 0.15, ks) * 0.85;
                if sa > 0.004 { out = over_px(fire, with_a(smoke, (sa * 255.0 + 0.5) as i32)); }
            }
            dst[i] = out;
        }
    }
}

// ---- GenFxLight.kt --------------------------------------------------------------------------------

/// POWER_AURA. ints: seed, color, sp; floats: reach, colW, sl, t, amt.
fn power_aura(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, cc, sp) = (a.i(0), a.i(1), a.i(2));
    let (reach, col_w, sl, t, amt) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let d_out = distance(src, w, h, true, reach * 3.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            if ca(src[i]) >= 128 { continue; }
            let d = d_out[i];
            if d > reach * 2.5 { continue; }
            let col0 = kfloor(x as f32 / col_w) as i32;
            let streak = 0.5 + 0.5 * ksin(TAU * (y as f32 / sl + sp as f32 * t + hash(seed, col0, 0, 0)));
            let k = kexp(-d / reach) * (0.35 + 0.65 * streak * streak) * amt;
            if k < 0.02 { continue; }
            dst[i] = with_a(mix(cc, WHITE, kexp(-d / (reach * 0.2)) * 0.7), (cl(k) * 255.0) as i32);
        }
    }
}

/// RAINBOW_GLOW. ints: sp; floats: gs, amt, cx, cy, t.
fn rainbow_glow(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let sp = a.i(0);
    let (gs, amt, cx, cy, t) = (a.f(0), a.f(1), a.f(2), a.f(3), a.f(4));
    let d_out = distance(src, w, h, true, gs * 4.0);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            if ca(src[i]) >= 128 { continue; }
            let k = kexp(-d_out[i] / gs) * amt;
            if k < 0.02 { continue; }
            dst[i] = from_hsv(turns_of(y as f32 - cy, x as f32 - cx) + sp as f32 * t, 0.85, 1.0, (cl(k) * 255.0) as i32);
        }
    }
}

// ---- GenFxSmear.kt --------------------------------------------------------------------------------

/// PIXEL_SMEAR. ints: none; floats: len, fp.
fn pixel_smear(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (len, fp) = (a.f(0), a.f(1));
    let (bd, bat) = below(src, w, h, None, true);
    for i in 0..src.len() {
        let s = src[i];
        let d = bd[i];
        if d <= 0.0 || d > len {
            dst[i] = s;
            continue;
        }
        let c = src[bat[i] as usize];
        let al = ca(c) as f32 / 255.0 * kpow(1.0 - d / len, fp);
        dst[i] = over_px(s, with_a(c, (al * 255.0 + 0.5) as i32));
    }
}

/// DRIFT_AWAY. ints: seed, holes (0/1); floats: len, dens, tq.
fn drift_away(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, holes) = (a.i(0), a.b(1));
    let (len, dens, tq) = (a.f(0), a.f(1), a.f(2));
    dst.copy_from_slice(src);
    let (wi, hi) = (w as i32, h as i32);
    if holes {
        for y in 0..hi {
            for x in 0..wi {
                let i = (y * wi + x) as usize;
                let s = src[i];
                if ca(s) == 0 || hash(seed, x, y, 1) >= dens { continue; }
                dst[i] = fade(s, 0.4 + 0.6 * fr(tq + hash(seed, x, y, 2)));
            }
        }
    }
    for y in 0..hi {
        for x in 0..wi {
            let s = src[(y * wi + x) as usize];
            if ca(s) <= 100 || hash(seed, x, y, 1) >= dens { continue; }
            let q = fr(tq + hash(seed, x, y, 2));
            let off = kfloor(q * len * (0.3 + 0.7 * hash(seed, x, y, 3)) + 0.5) as i32;
            let ty = y - off;
            if ty < 0 { continue; }
            let ti = (ty * wi + x) as usize;
            dst[ti] = over_px(fade(s, kpow(1.0 - q, 1.5)), dst[ti]);
        }
    }
}

/// WIND_STREAKS. ints: seed, n; floats: len, st, dl, t.
fn wind_streaks(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, n) = (a.i(0), a.i(1));
    let (len, st, dl, t) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let (bd, bat) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            let hx = hash(seed, x as i32, 0, 1);
            let lx = len * (1.0 - st * (1.0 - hx * hx));
            if d <= 0.0 || d > lx {
                dst[i] = s;
                continue;
            }
            let dash = fr(y as f32 / dl + n as f32 * t + hash(seed, x as i32, 0, 3));
            let da = 1.0 - st * 0.8 * sm(0.45, 0.75, dash);
            let c = src[bat[i] as usize];
            let al = ca(c) as f32 / 255.0 * kpow(1.0 - d / lx, 1.1) * da;
            dst[i] = over_px(s, with_a(c, (al * 255.0 + 0.5) as i32));
        }
    }
}

/// MELT_SMEAR. ints: seed; floats: len, sc, oc0, oc1 (meltCircle()).
fn melt_smear(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (len, sc, oc0, oc1) = (a.f(0), a.f(1), a.f(2), a.f(3));
    let ox = a.f(4) as i32;
    let (bd, bat) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            let lx = len * (0.15 + 0.85 * kpow(gnoise(seed, (x as i32 - ox) as f32 / sc + oc0, 0.5 + oc1, 1), 1.6));
            if d <= 0.0 || d > lx {
                dst[i] = s;
                continue;
            }
            let k = d / lx;
            let c = src[bat[i] as usize];
            let al = ca(c) as f32 / 255.0 * (1.0 - sm(0.75, 1.0, k));
            dst[i] = over_px(s, with_a(mix_rgb(c, BLACK, k * 0.25), (al * 255.0 + 0.5) as i32));
        }
    }
}

/// ECHO_SMEAR. ints: nc; floats: gap, fp.
fn echo_smear(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let nc = a.i(0);
    let (gap, fp) = (a.f(0), a.f(1));
    for y in 0..h as i32 {
        for x in 0..w as i32 {
            let mut out = src[y as usize * w + x as usize];
            for k in 1..=nc {
                if ca(out) == 255 { break; }
                let c = at(src, w, h, x, y + kfloor(k as f32 * gap + 0.5) as i32, false);
                if ca(c) == 0 { continue; }
                out = over_px(out, fade(c, kpow(1.0 - k as f32 / (nc as f32 + 1.0), fp)));
            }
            dst[y as usize * w + x as usize] = out;
        }
    }
}

/// CHROMA_SMEAR. ints: none; floats: lr, lg, lb.
fn chroma_smear(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (lr, lg, lb) = (a.f(0), a.f(1), a.f(2));
    let (bd, bat) = below(src, w, h, None, true);
    for i in 0..src.len() {
        let s = src[i];
        let d = bd[i];
        if d <= 0.0 || d > lr {
            dst[i] = s;
            continue;
        }
        let c = src[bat[i] as usize];
        let f_r = kpow(cl(1.0 - d / lr), 1.2);
        let f_g = kpow(cl(1.0 - d / lg), 1.2);
        let f_b = kpow(cl(1.0 - d / lb), 1.2);
        let fm = f_r.max(f_g.max(f_b));
        if fm <= 0.0 {
            dst[i] = s;
            continue;
        }
        let tr = rgb((ca(c) as f32 * fm + 0.5) as i32, rf(c) * f_r / fm, gf(c) * f_g / fm, bf(c) * f_b / fm);
        dst[i] = over_px(s, tr);
    }
}

/// DITHER_SMEAR. ints: ps; floats: len, sh.
fn dither_smear(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let ps = a.i(0);
    let (len, sh) = (a.f(0), a.f(1));
    let (bd, bat) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            if d <= 0.0 || d > len {
                dst[i] = s;
                continue;
            }
            let thr = fr(bayer4(x as i32 / ps, y as i32 / ps) + sh);
            dst[i] = if 1.0 - d / len > thr { over_px(s, src[bat[i] as usize]) } else { s };
        }
    }
}

/// SAND_BLOW. ints: seed; floats: len, sc, e.
fn sand_blow(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (len, sc, e) = (a.f(0), a.f(1), a.f(2));
    let (wi, hi) = (w as i32, h as i32);
    let (ox, oy) = (a.f(3) as i32, a.f(4) as i32);
    for y in 0..hi {
        for x in 0..wi {
            let i = (y * wi + x) as usize;
            let s = src[i];
            if ca(s) == 0 { continue; }
            let th = 0.75 * gnoise(seed, (x - ox) as f32 / sc, (y - oy) as f32 / sc, 4) + 0.25 * hash(seed, x - ox, y - oy, 5);
            if th >= e { dst[i] = over_px(s, dst[i]); }
        }
    }
    for y in 0..hi {
        for x in 0..wi {
            let s = src[(y * wi + x) as usize];
            if ca(s) <= 100 { continue; }
            let th = 0.75 * gnoise(seed, (x - ox) as f32 / sc, (y - oy) as f32 / sc, 4) + 0.25 * hash(seed, x - ox, y - oy, 5);
            let g = (e - th) / 0.35;
            if g < 0.0 || g > 1.0 { continue; }
            let off = kfloor(g * len * (0.5 + 0.5 * hash(seed, x - ox, y - oy, 6)) + 0.5) as i32;
            let ty = y - off;
            if ty < 0 { continue; }
            let ti = (ty * wi + x) as usize;
            dst[ti] = over_px(dst[ti], fade(s, 1.0 - g));
        }
    }
}

/// GLITCH_DRAG. ints: seed, stp; floats: len, bw, dens.
fn glitch_drag(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let (seed, stp) = (a.i(0), a.i(1));
    let (len, bw, dens) = (a.f(0), a.f(1), a.f(2));
    let ox = a.f(3) as i32;
    let (bd, bat) = below(src, w, h, None, true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            let j = kfloor((x as i32 - ox) as f32 / bw) as i32;
            if d <= 0.0 || hash(seed, j, stp, 1) >= dens {
                dst[i] = s;
                continue;
            }
            let lj = len * (0.25 + 0.75 * hash(seed, j, stp, 2));
            if d > lj {
                dst[i] = s;
                continue;
            }
            let c = src[bat[i] as usize];
            dst[i] = over_px(s, fade(c, 1.0 - kfloor(d / lj * 4.0) / 4.0));
        }
    }
}

/// INK_BLEED. ints: seed; floats: len, sc, sway (3, inkSway()).
fn ink_bleed(a: &Args, src: &[i32], dst: &mut [i32]) {
    let (w, h) = (a.w, a.h);
    let seed = a.i(0);
    let (len, sc) = (a.f(0), a.f(1));
    let sway = sway_rows(h, a.f(2), a.f(3), a.f(4));
    let (bd, bat) = below(src, w, h, sway.as_deref(), true);
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let s = src[i];
            let d = bd[i];
            let (xf, yf) = (x as f32, y as f32);
            let lx = len * (0.45 + 0.55 * gnoise(seed, xf / sc, 0.5, 3));
            if d <= 0.0 || d > lx || bat[i] < 0 {
                dst[i] = s;
                continue;
            }
            let k = d / lx;
            let c = src[bat[i] as usize];
            let grain = 0.7 + 0.3 * gnoise(seed, xf / (sc * 0.3), yf / (sc * 0.3), 8);
            let al = ca(c) as f32 / 255.0 * (1.0 - k) * (1.0 - k) * grain;
            let col = mix_rgb(sat(c, 1.0 - 0.7 * k), WHITE, 0.25 * k);
            dst[i] = over_px(s, with_a(col, (al * 255.0 + 0.5) as i32));
        }
    }
}
