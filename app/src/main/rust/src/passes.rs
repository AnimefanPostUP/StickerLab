#![allow(dead_code)]
//! CPU pixel passes (GenFx*.kt `pass { PassFn { src, dst -> … } }`) ported to Rust.
//!
//! Each pass gets the layer as straight (unpremultiplied) ARGB ints `src` and writes `dst`
//! (all 0 = transparent at the start), exactly as its Kotlin PassFn does; Kotlin computes the
//! per-frame values (the `pass { }` maker) and hands them over as `ints` and `floats`.
//!
//! Porting rules (so the pixels come out the same as Kotlin's):
//! - Float math in f32, in the same order as the Kotlin expression (Rust does not fuse
//!   multiply-adds, neither does ART).
//! - kotlin.math sin/cos/exp/pow/sqrt/floor on a Float go through double: use the `k*` helpers.
//! - Float.roundToInt() is Math.round (half up): `round_to_int`. Float.toInt() truncates and
//!   saturates (NaN → 0): `as i32` does the same.
//! - Int / Float and Int * Float convert the Int to f32 first.
//!
//! Ids by hundreds, one module (and one Kotlin file group) each; the Kotlin side passes the same
//! number to NativePass:
//!   1xx passes_style.rs      GenFxStyle.kt
//!   2xx passes_fire.rs       GenFxFire.kt, GenFxLight.kt, GenFxSmear.kt
//!   3xx passes_11a.rs        GenFx11a.kt
//!   4xx passes_11b.rs        GenFx11b.kt, GenFx12a.kt, GenFx12b.kt
//!   5xx passes_13b.rs        GenFx13b.kt

/// Runs pass `id`; false = not ported (the caller uses the Kotlin pass).
pub fn run(id: i32, ints: &[i32], floats: &[f32], src: &[i32], dst: &mut [i32], w: usize, h: usize) -> bool {
    let a = Args { ints, floats, w, h };
    match id / 100 {
        1 => crate::passes_style::run(id, &a, src, dst),
        2 => crate::passes_fire::run(id, &a, src, dst),
        3 => crate::passes_11a::run(id, &a, src, dst),
        4 => crate::passes_11b::run(id, &a, src, dst),
        5 => crate::passes_13b::run(id, &a, src, dst),
        _ => false,
    }
}

/// What a pass gets besides the pixels: the values from its Kotlin maker, and the size.
pub struct Args<'a> {
    pub ints: &'a [i32],
    pub floats: &'a [f32],
    pub w: usize,
    pub h: usize,
}

impl Args<'_> {
    #[inline] pub fn i(&self, k: usize) -> i32 { self.ints[k] }
    #[inline] pub fn f(&self, k: usize) -> f32 { self.floats[k] }
    #[inline] pub fn b(&self, k: usize) -> bool { self.ints[k] != 0 }
}

// ---- Kotlin-equivalent math -------------------------------------------------------------------

pub const PIF: f32 = std::f64::consts::PI as f32;
pub const TAU: f32 = (2.0 * std::f64::consts::PI) as f32;

#[inline] pub fn ksin(v: f32) -> f32 { (v as f64).sin() as f32 }
#[inline] pub fn kcos(v: f32) -> f32 { (v as f64).cos() as f32 }
#[inline] pub fn kexp(v: f32) -> f32 { (v as f64).exp() as f32 }
#[inline] pub fn ksqrt(v: f32) -> f32 { (v as f64).sqrt() as f32 }
#[inline] pub fn kfloor(v: f32) -> f32 { (v as f64).floor() as f32 }
#[inline] pub fn kpow(a: f32, b: f32) -> f32 { (a as f64).powf(b as f64) as f32 }
/// Math.round(float): floor(v + 0.5) (exact in double), NaN → 0, saturating.
#[inline] pub fn round_to_int(v: f32) -> i32 { if v.is_nan() { 0 } else { ((v as f64) + 0.5).floor() as i32 } }

/// Gx.fr
#[inline] pub fn fr(v: f32) -> f32 { v - kfloor(v) }
/// Gx.cl
#[inline] pub fn cl(v: f32) -> f32 { if v < 0.0 { 0.0 } else if v > 1.0 { 1.0 } else { v } }
/// Gx.sm
#[inline] pub fn sm(e0: f32, e1: f32, v: f32) -> f32 { let k = cl((v - e0) / (e1 - e0)); k * k * (3.0 - 2.0 * k) }
/// Gx.lerp
#[inline] pub fn lerp(a: f32, b: f32, f: f32) -> f32 { a + (b - a) * f }

#[inline] pub fn ca(c: i32) -> i32 { ((c as u32) >> 24) as i32 }
#[inline] pub fn cr(c: i32) -> i32 { (c >> 16) & 0xFF }
#[inline] pub fn cg(c: i32) -> i32 { (c >> 8) & 0xFF }
#[inline] pub fn cb(c: i32) -> i32 { c & 0xFF }
#[inline] pub fn rf(c: i32) -> f32 { cr(c) as f32 / 255.0 }
#[inline] pub fn gf(c: i32) -> f32 { cg(c) as f32 / 255.0 }
#[inline] pub fn bf(c: i32) -> f32 { cb(c) as f32 / 255.0 }
/// Px.lum / Gx.lum
#[inline] pub fn lum(c: i32) -> f32 { (0.299f32 * cr(c) as f32 + 0.587f32 * cg(c) as f32 + 0.114f32 * cb(c) as f32) / 255.0 }

/// Gx.rgb: 0..1 channels (clamped) with alpha `a` (0..255).
#[inline]
pub fn rgb(a: i32, r: f32, g: f32, b: f32) -> i32 {
    #[inline] fn ch(v: f32) -> i32 { ((v * 255.0 + 0.5) as i32).clamp(0, 255) }
    (a.clamp(0, 255) << 24) | (ch(r) << 16) | (ch(g) << 8) | ch(b)
}

// ---- Px helpers -------------------------------------------------------------------------------

/// Px.distance (chamfer 3-4 to the nearest pixel on the other side of alpha 128).
pub fn distance(src: &[i32], w: usize, h: usize, outside: bool, cap: f32) -> Vec<f32> {
    let big = 1e6f32;
    let mut d: Vec<f32> = src.iter().map(|&c| if (ca(c) >= 128) != outside { big } else { 0.0 }).collect();
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            if d[i] == 0.0 { continue; }
            let mut v = d[i];
            if x > 0 { v = v.min(d[i - 1] + 1.0); }
            if y > 0 {
                v = v.min(d[i - w] + 1.0);
                if x > 0 { v = v.min(d[i - w - 1] + 1.414); }
                if x < w - 1 { v = v.min(d[i - w + 1] + 1.414); }
            }
            if !outside {
                let e = (x.min(y)).min((w - 1 - x).min(h - 1 - y)) as i32;
                v = v.min(e as f32 + 1.0);
            }
            d[i] = v;
        }
    }
    for y in (0..h).rev() {
        for x in (0..w).rev() {
            let i = y * w + x;
            if d[i] == 0.0 { continue; }
            let mut v = d[i];
            if x < w - 1 { v = v.min(d[i + 1] + 1.0); }
            if y < h - 1 {
                v = v.min(d[i + w] + 1.0);
                if x < w - 1 { v = v.min(d[i + w + 1] + 1.414); }
                if x > 0 { v = v.min(d[i + w - 1] + 1.414); }
            }
            d[i] = v.min(cap);
        }
    }
    d
}

/// Px.lums (not alpha weighted).
pub fn lums(src: &[i32]) -> Vec<f32> { src.iter().map(|&c| lum(c)).collect() }

/// Px.edges: Sobel magnitude, clamped at the borders.
pub fn edges(v: &[f32], w: usize, h: usize) -> Vec<f32> {
    let mut out = vec![0f32; w * h];
    let s = |x: isize, y: isize| -> f32 {
        let xx = x.clamp(0, w as isize - 1) as usize;
        let yy = y.clamp(0, h as isize - 1) as usize;
        v[yy * w + xx]
    };
    for y in 0..h as isize {
        for x in 0..w as isize {
            let gx = s(x + 1, y - 1) + 2.0 * s(x + 1, y) + s(x + 1, y + 1) - s(x - 1, y - 1) - 2.0 * s(x - 1, y) - s(x - 1, y + 1);
            let gy = s(x - 1, y + 1) + 2.0 * s(x, y + 1) + s(x + 1, y + 1) - s(x - 1, y - 1) - 2.0 * s(x, y - 1) - s(x + 1, y - 1);
            out[y as usize * w + x as usize] = ksqrt(gx * gx + gy * gy);
        }
    }
    out
}


// ---- shared helpers (ModRenderer.kt hash01, Px.*, Gx.*) -----------------------------------------

/// hash01 (ModRenderer.kt): 0..1 from three ints.
pub fn hash01(a: i32, b: i32, c: i32) -> f32 {
    let mut h = a.wrapping_mul(374761393).wrapping_add(b.wrapping_mul(668265263)).wrapping_add(c.wrapping_mul(1274126177));
    h = (h ^ ((h as u32) >> 13) as i32).wrapping_mul(1274126177);
    h ^= ((h as u32) >> 16) as i32;
    (h & 0xFFFFFF) as f32 / 16777216.0
}

/// Px.noise: smooth value noise 0..1 (cells of 1), `seed` picks the pattern.
pub fn noise(x: f32, y: f32, seed: i32) -> f32 {
    let x0 = kfloor(x) as i32;
    let y0 = kfloor(y) as i32;
    let fx = x - x0 as f32;
    let fy = y - y0 as f32;
    let sx = fx * fx * (3.0 - 2.0 * fx);
    let sy = fy * fy * (3.0 - 2.0 * fy);
    let a = hash01(x0, y0, seed);
    let b = hash01(x0 + 1, y0, seed);
    let c = hash01(x0, y0 + 1, seed);
    let d = hash01(x0 + 1, y0 + 1, seed);
    (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy
}

/// Px.fbm: three octaves of noise.
pub fn fbm(x: f32, y: f32, seed: i32) -> f32 {
    noise(x, y, seed) * 0.57 + noise(x * 2.03, y * 2.03, seed + 7) * 0.29 + noise(x * 4.1, y * 4.1, seed + 13) * 0.14
}

/// Px.argb: channels clamped.
#[inline]
pub fn argb(a: i32, r: i32, g: i32, b: i32) -> i32 {
    (a.clamp(0, 255) << 24) | (r.clamp(0, 255) << 16) | (g.clamp(0, 255) << 8) | b.clamp(0, 255)
}

/// Px.lerp (Gx.mix): two colors mixed by `f` (clamped), every channel rounded.
pub fn mix(x: i32, y: i32, f: f32) -> i32 {
    let k = f.clamp(0.0, 1.0);
    argb(
        round_to_int(ca(x) as f32 + (ca(y) - ca(x)) as f32 * k),
        round_to_int(cr(x) as f32 + (cr(y) - cr(x)) as f32 * k),
        round_to_int(cg(x) as f32 + (cg(y) - cg(x)) as f32 * k),
        round_to_int(cb(x) as f32 + (cb(y) - cb(x)) as f32 * k),
    )
}

/// Gx.mixRgb: `c`'s color moved toward `to`'s by `f`, keeping `c`'s alpha.
pub fn mix_rgb(c: i32, to: i32, f: f32) -> i32 {
    if f <= 0.0 { return c; }
    let k = cl(f);
    rgb(ca(c), lerp(rf(c), rf(to), k), lerp(gf(c), gf(to), k), lerp(bf(c), bf(to), k))
}

/// Gx.withA / Px.withAlpha
#[inline] pub fn with_a(c: i32, a: i32) -> i32 { (a.clamp(0, 255) << 24) | (c & 0xFFFFFF) }
/// Gx.fade: alpha scaled by `f`.
#[inline] pub fn fade(c: i32, f: f32) -> i32 { with_a(c, (ca(c) as f32 * cl(f) + 0.5) as i32) }
/// Gx.sat: saturation scaled by `k`.
pub fn sat(c: i32, k: f32) -> i32 {
    let l = lum(c);
    rgb(ca(c), l + (rf(c) - l) * k, l + (gf(c) - l) * k, l + (bf(c) - l) * k)
}

/// Px.at: pixel at (x, y), 0 outside (or clamped to the picture).
#[inline]
pub fn at(src: &[i32], w: usize, h: usize, x: i32, y: i32, clamp: bool) -> i32 {
    if x >= 0 && (x as usize) < w && y >= 0 && (y as usize) < h { return src[y as usize * w + x as usize]; }
    if !clamp { return 0; }
    src[y.clamp(0, h as i32 - 1) as usize * w + x.clamp(0, w as i32 - 1) as usize]
}

/// Px.sample: bilinear, straight colors weighted by alpha.
pub fn sample(src: &[i32], w: usize, h: usize, x: f32, y: f32) -> i32 {
    let x0 = kfloor(x - 0.5) as i32;
    let y0 = kfloor(y - 0.5) as i32;
    let fx = x - 0.5 - x0 as f32;
    let fy = y - 0.5 - y0 as f32;
    let (mut sa, mut sr, mut sg, mut sb) = (0f32, 0f32, 0f32, 0f32);
    for j in 0..2 {
        for i in 0..2 {
            let wt = (if i == 0 { 1.0 - fx } else { fx }) * (if j == 0 { 1.0 - fy } else { fy });
            let v = at(src, w, h, x0 + i, y0 + j, false);
            let al = ca(v) as f32 * wt;
            sa += al;
            sr += cr(v) as f32 * al;
            sg += cg(v) as f32 * al;
            sb += cb(v) as f32 * al;
        }
    }
    if sa <= 0.001 { return 0; }
    argb(round_to_int(sa), round_to_int(sr / sa), round_to_int(sg / sa), round_to_int(sb / sa))
}

/// Px.blur: box blur of radius `r`, twice (about Gaussian); returns a new array.
pub fn blur(v: &[f32], w: usize, h: usize, r: i32) -> Vec<f32> {
    let mut out = v.to_vec();
    if r < 1 { return out; }
    let mut tmp = vec![0f32; w.max(h)];
    let n = (2 * r + 1) as f32;
    let (wi, hi) = (w as i32, h as i32);
    for _ in 0..2 {
        for y in 0..h {
            let row = y * w;
            let mut sum = 0f32;
            for k in -r..=r { sum += out[row + k.clamp(0, wi - 1) as usize]; }
            for x in 0..wi {
                tmp[x as usize] = sum / n;
                sum += out[row + (x + r + 1).clamp(0, wi - 1) as usize] - out[row + (x - r).clamp(0, wi - 1) as usize];
            }
            out[row..row + w].copy_from_slice(&tmp[..w]);
        }
        for x in 0..w {
            let mut sum = 0f32;
            for k in -r..=r { sum += out[k.clamp(0, hi - 1) as usize * w + x]; }
            for y in 0..hi {
                tmp[y as usize] = sum / n;
                sum += out[(y + r + 1).clamp(0, hi - 1) as usize * w + x] - out[(y - r).clamp(0, hi - 1) as usize * w + x];
            }
            for y in 0..h { out[y * w + x] = tmp[y]; }
        }
    }
    out
}

/// Gx.heightOf: a height 0..1 per pixel rising over `bevel` px from the shape's edge.
pub fn height_of(src: &[i32], w: usize, h: usize, bevel: f32, round: bool) -> Vec<f32> {
    let mut d = distance(src, w, h, false, bevel * 1.5 + 2.0);
    let b = bevel.max(1.0);
    for v in d.iter_mut() {
        let k = cl(*v / b);
        *v = if round { ksqrt(1.0 - (1.0 - k) * (1.0 - k)) } else { k };
    }
    blur(&d, w, h, 1.max(round_to_int(b * 0.15)))
}

/// Gx.normal: unit surface normal of height map `hg` (scaled by `depth` px) at (x, y).
pub fn normal(hg: &[f32], w: usize, h: usize, x: usize, y: usize, depth: f32) -> [f32; 3] {
    let xl = hg[y * w + x.saturating_sub(1)];
    let xr = hg[y * w + (w - 1).min(x + 1)];
    let yu = hg[y.saturating_sub(1) * w + x];
    let yd = hg[(h - 1).min(y + 1) * w + x];
    let nx = (xl - xr) * depth * 0.5;
    let ny = (yu - yd) * depth * 0.5;
    let l = ksqrt(nx * nx + ny * ny + 1.0);
    [nx / l, ny / l, 1.0 / l]
}

/// Math.toRadians (OpenJDK 17: × DEGREES_TO_RADIANS).
#[inline] pub fn to_radians(deg: f32) -> f64 { deg as f64 * 0.017453292519943295 }

/// Gx.diffuse: light 0..1 for a normal and a light at `deg` degrees (`elev` default 0.7).
pub fn diffuse(nv: &[f32; 3], deg: f32, elev: f32) -> f32 {
    let a = to_radians(deg);
    let lx = a.cos() as f32 * ksqrt(1.0 - elev * elev);
    let ly = a.sin() as f32 * ksqrt(1.0 - elev * elev);
    0f32.max(nv[0] * lx + nv[1] * ly + nv[2] * elev)
}

/// Gx.specular: highlight of `power` (`elev` default 0.7).
pub fn specular(nv: &[f32; 3], deg: f32, power: f32, elev: f32) -> f32 {
    let a = to_radians(deg);
    let lx = a.cos() as f32 * ksqrt(1.0 - elev * elev);
    let ly = a.sin() as f32 * ksqrt(1.0 - elev * elev);
    let (mut hx, mut hy, mut hz) = (lx, ly, elev + 1.0);
    let hl = ksqrt(hx * hx + hy * hy + hz * hz);
    hx /= hl;
    hy /= hl;
    hz /= hl;
    let d = 0f32.max(nv[0] * hx + nv[1] * hy + nv[2] * hz);
    (d as f64).powf(power as f64) as f32
}
