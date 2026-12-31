//! GIF frames encoded on the frame workers: flatten over the matte, quantize (exact palette or
//! median cut on a 15-bit histogram, optional Floyd–Steinberg), LZW, written as one complete GIF
//! frame (graphic control extension, image descriptor, local palette, image data).
//!
//! A line-by-line port of gif/Quantizer.kt, gif/GifEncoder.kt (addFrame, Lzw): the same ties,
//! the same integer rounding, so the bytes come out the same as the Kotlin path.

use std::collections::HashMap;

pub struct Options {
    pub max_colors: i32,
    pub transparent: bool,
    pub matte: i32,
    pub dither: bool,
    pub delay_cs: i32,
}

const BINS: usize = 32 * 32 * 32;

/// Quantizes the unpremultiplied ARGB pixels `argb` (flattened in place) of a `width` × `height`
/// frame and appends the encoded GIF frame to `out`.
pub fn encode_frame(argb: &mut [i32], width: usize, height: usize, o: &Options, out: &mut Vec<u8>) {
    let (indices, palette, transparent) = quantize(argb, width, o.max_colors, o.transparent, o.matte, o.dither);
    add_frame(out, width, height, &indices, &palette, transparent, o.delay_cs);
}

/// Every pixel solid or empty by the thresholds of a square `tile`, as AlphaDots.apply.
pub fn alpha_dots(px: &mut [i32], w: usize, tile: &[i32]) {
    const MARGIN: u8 = 8;
    let n = (tile.len() as f64).sqrt().round() as usize;
    if n == 0 || w == 0 {
        return;
    }
    let h = px.len() / w;
    let alpha: Vec<u8> = px.iter().map(|&c| ((c as u32) >> 24) as u8).collect();
    for y in 0..h {
        for x in 0..w {
            let i = y * w + x;
            let a = alpha[i];
            if a == 255 {
                continue;
            }
            if a == 0 {
                px[i] = 0;
                continue;
            }
            let (mut lo, mut hi) = (255u8, 0u8);
            for v in y.saturating_sub(1)..=(y + 1).min(h - 1) {
                for &b in &alpha[v * w + x.saturating_sub(1)..=v * w + (x + 1).min(w - 1)] {
                    lo = lo.min(b);
                    hi = hi.max(b);
                }
            }
            let rim = lo < MARGIN && hi > 255 - MARGIN;
            let t = if rim { 128 } else { tile[y % n * n + x % n] };
            px[i] = if a as i32 >= t { (0xFFu32 << 24) as i32 | (px[i] & 0xFFFFFF) } else { 0 };
        }
    }
}

/// (indices, palette, transparent index or -1), as Quantizer.quantize (inPlace).
fn quantize(rgb: &mut [i32], width: usize, max_colors: i32, transparent: bool, matte: i32, dither: bool) -> (Vec<u8>, Vec<i32>, i32) {
    let n = rgb.len();
    let mr = (matte >> 16) & 0xFF;
    let mg = (matte >> 8) & 0xFF;
    let mb = matte & 0xFF;
    let mut any_transparent = false;
    for px in rgb.iter_mut() {
        let c = *px;
        let a = ((c as u32) >> 24) as i32;
        if transparent && a < 128 {
            *px = -1;
            any_transparent = true;
            continue;
        }
        if a == 255 {
            *px = c & 0xFFFFFF;
            continue;
        }
        let r = (((c >> 16) & 0xFF) * a + mr * (255 - a)) / 255;
        let g = (((c >> 8) & 0xFF) * a + mg * (255 - a)) / 255;
        let b = ((c & 0xFF) * a + mb * (255 - a)) / 255;
        *px = (r << 16) | (g << 8) | b;
    }
    let colors = (max_colors - if any_transparent { 1 } else { 0 }).clamp(2, 256) as usize;
    if let Some(e) = exact(rgb, colors, any_transparent) {
        return e;
    }

    let mut count = vec![0i32; BINS];
    let mut sr = vec![0i64; BINS];
    let mut sg = vec![0i64; BINS];
    let mut sb = vec![0i64; BINS];
    for &c in rgb.iter() {
        if c < 0 {
            continue;
        }
        let r = (c >> 16) & 0xFF;
        let g = (c >> 8) & 0xFF;
        let b = c & 0xFF;
        let bin = (((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3)) as usize;
        count[bin] += 1;
        sr[bin] += r as i64;
        sg[bin] += g as i64;
        sb[bin] += b as i64;
    }
    let palette = median_cut(&count, &sr, &sg, &sb, colors);
    let offset: i32 = if any_transparent { 1 } else { 0 };
    let mut lut = vec![-1i32; BINS];
    let mut nearest = |r: i32, g: i32, b: i32| -> i32 {
        let bin = (((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3)) as usize;
        let hit = lut[bin];
        if hit >= 0 {
            return hit;
        }
        let cr = ((r >> 3) << 3) + 4;
        let cg = ((g >> 3) << 3) + 4;
        let cb = ((b >> 3) << 3) + 4;
        let mut best = 0i32;
        let mut best_d = i32::MAX;
        for (k, &p) in palette.iter().enumerate() {
            let dr = ((p >> 16) & 0xFF) - cr;
            let dg = ((p >> 8) & 0xFF) - cg;
            let db = (p & 0xFF) - cb;
            let d = 2 * dr * dr + 4 * dg * dg + 3 * db * db;
            if d < best_d {
                best_d = d;
                best = k as i32;
            }
        }
        lut[bin] = best;
        best
    };
    let mut out = vec![0u8; n];
    if !dither {
        for i in 0..n {
            let c = rgb[i];
            out[i] = if c < 0 { 0 } else { (nearest((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF) + offset) as u8 };
        }
    } else {
        dither_into(rgb, width, &palette, offset, &mut out, &mut nearest);
    }
    let full = if any_transparent {
        let mut f = Vec::with_capacity(palette.len() + 1);
        f.push(0);
        f.extend_from_slice(&palette);
        f
    } else {
        palette
    };
    (out, full, if any_transparent { 0 } else { -1 })
}

fn dither_into(rgb: &[i32], w: usize, palette: &[i32], offset: i32, out: &mut [u8], nearest: &mut impl FnMut(i32, i32, i32) -> i32) {
    let n = rgb.len();
    let h = n / w;
    let mut er = vec![0i32; (w + 2) * 3];
    let mut nr = vec![0i32; (w + 2) * 3];
    for y in 0..h {
        nr.iter_mut().for_each(|v| *v = 0);
        for x in 0..w {
            let i = y * w + x;
            let c = rgb[i];
            if c < 0 {
                out[i] = 0;
                continue;
            }
            let e = (x + 1) * 3;
            let r = (((c >> 16) & 0xFF) + er[e] / 16).clamp(0, 255);
            let g = (((c >> 8) & 0xFF) + er[e + 1] / 16).clamp(0, 255);
            let b = ((c & 0xFF) + er[e + 2] / 16).clamp(0, 255);
            let k = nearest(r, g, b);
            out[i] = (k + offset) as u8;
            let p = palette[k as usize];
            let dr = r - ((p >> 16) & 0xFF);
            let dg = g - ((p >> 8) & 0xFF);
            let db = b - (p & 0xFF);
            er[e + 3] += dr * 7;
            er[e + 4] += dg * 7;
            er[e + 5] += db * 7;
            nr[e - 3] += dr * 3;
            nr[e - 2] += dg * 3;
            nr[e - 1] += db * 3;
            nr[e] += dr * 5;
            nr[e + 1] += dg * 5;
            nr[e + 2] += db * 5;
            nr[e + 3] += dr;
            nr[e + 4] += dg;
            nr[e + 5] += db;
        }
        std::mem::swap(&mut er, &mut nr);
    }
}

/// At most `max` distinct colors: a palette of exactly those, in order of first use.
fn exact(rgb: &[i32], max: usize, any_transparent: bool) -> Option<(Vec<u8>, Vec<i32>, i32)> {
    let mut map: HashMap<i32, u32> = HashMap::new();
    let mut order: Vec<i32> = Vec::new();
    for &c in rgb {
        if c < 0 || map.contains_key(&c) {
            continue;
        }
        if map.len() >= max {
            return None;
        }
        map.insert(c, map.len() as u32);
        order.push(c);
    }
    let offset = if any_transparent { 1 } else { 0 };
    let t = if any_transparent { 0 } else { -1 };
    let mut palette = vec![0i32; order.len() + offset];
    for (k, &c) in order.iter().enumerate() {
        palette[k + offset] = c;
    }
    if palette.is_empty() {
        return Some((vec![0u8; rgb.len()], vec![0, 0], t));
    }
    let out = rgb.iter().map(|&c| if c < 0 { 0 } else { (map[&c] as usize + offset) as u8 }).collect();
    Some((out, palette, t))
}

#[derive(Clone)]
struct Bx {
    lo: [i32; 3],
    hi: [i32; 3],
    weight: i64,
}

fn for_bins(b: &Bx, mut f: impl FnMut(usize)) {
    for r in b.lo[0]..=b.hi[0] {
        for g in b.lo[1]..=b.hi[1] {
            for bl in b.lo[2]..=b.hi[2] {
                f(((r << 10) | (g << 5) | bl) as usize);
            }
        }
    }
}

fn median_cut(count: &[i32], sr: &[i64], sg: &[i64], sb: &[i64], colors: usize) -> Vec<i32> {
    let first = shrink(&Bx { lo: [0, 0, 0], hi: [31, 31, 31], weight: 0 }, count);
    if first.weight == 0 {
        return vec![0];
    }
    let mut boxes = vec![first];
    while boxes.len() < colors {
        let mut best_idx: isize = -1;
        let mut best_score = 0i64;
        for (i, b) in boxes.iter().enumerate() {
            let span = (b.hi[0] - b.lo[0]).max(b.hi[1] - b.lo[1]).max(b.hi[2] - b.lo[2]);
            if span == 0 {
                continue;
            }
            let score = b.weight * (span as i64 + 1);
            if score > best_score {
                best_score = score;
                best_idx = i as isize;
            }
        }
        if best_idx < 0 {
            break;
        }
        let Some((a, c)) = split(&boxes[best_idx as usize], count) else { break };
        boxes[best_idx as usize] = a;
        boxes.push(c);
    }
    boxes
        .iter()
        .map(|b| {
            let (mut n, mut r, mut g, mut bl) = (0i64, 0i64, 0i64, 0i64);
            for_bins(b, |bin| {
                n += count[bin] as i64;
                r += sr[bin];
                g += sg[bin];
                bl += sb[bin];
            });
            if n == 0 {
                0
            } else {
                (((r / n) as i32) << 16) | (((g / n) as i32) << 8) | (bl / n) as i32
            }
        })
        .collect()
}

fn shrink(b: &Bx, count: &[i32]) -> Bx {
    let mut lo = [31, 31, 31];
    let mut hi = [0, 0, 0];
    let mut w = 0i64;
    for_bins(b, |bin| {
        let c = count[bin];
        if c > 0 {
            w += c as i64;
            let r = (bin >> 10) as i32;
            let g = ((bin >> 5) & 31) as i32;
            let bl = (bin & 31) as i32;
            lo[0] = lo[0].min(r);
            hi[0] = hi[0].max(r);
            lo[1] = lo[1].min(g);
            hi[1] = hi[1].max(g);
            lo[2] = lo[2].min(bl);
            hi[2] = hi[2].max(bl);
        }
    });
    if w == 0 {
        Bx { lo: b.lo, hi: b.lo, weight: 0 }
    } else {
        Bx { lo, hi, weight: w }
    }
}

fn split(b: &Bx, count: &[i32]) -> Option<(Bx, Bx)> {
    let spans = [b.hi[0] - b.lo[0], b.hi[1] - b.lo[1], b.hi[2] - b.lo[2]];
    // green counts most, red next; the first of equal ones (as Kotlin's maxBy)
    let wt = [3, 4, 2];
    let mut ch = 0usize;
    for c in 1..3 {
        if spans[c] * wt[c] > spans[ch] * wt[ch] {
            ch = c;
        }
    }
    if spans[ch] == 0 {
        return None;
    }
    let mut hist = [0i64; 32];
    for_bins(b, |bin| {
        let v = match ch {
            0 => bin >> 10,
            1 => (bin >> 5) & 31,
            _ => bin & 31,
        };
        hist[v] += count[bin] as i64;
    });
    let mut acc = 0i64;
    let mut cut = b.lo[ch];
    let half = b.weight / 2;
    for v in b.lo[ch]..b.hi[ch] {
        acc += hist[v as usize];
        cut = v;
        if acc >= half {
            break;
        }
    }
    let mut hi_a = b.hi;
    hi_a[ch] = cut;
    let mut lo_b = b.lo;
    lo_b[ch] = cut + 1;
    let a = shrink(&Bx { lo: b.lo, hi: hi_a, weight: 0 }, count);
    let c = shrink(&Bx { lo: lo_b, hi: b.hi, weight: 0 }, count);
    if a.weight == 0 || c.weight == 0 {
        return None;
    }
    Some((a, c))
}

fn short(out: &mut Vec<u8>, v: i32) {
    out.push((v & 0xFF) as u8);
    out.push(((v >> 8) & 0xFF) as u8);
}

/// GifEncoder.addFrame without the file header.
fn add_frame(out: &mut Vec<u8>, width: usize, height: usize, indices: &[u8], palette: &[i32], transparent: i32, delay_cs: i32) {
    let trans = transparent >= 0;
    out.extend_from_slice(&[0x21, 0xF9, 0x04]);
    out.push(((2 << 2) | if trans { 1 } else { 0 }) as u8);
    short(out, delay_cs);
    out.push(if trans { transparent as u8 } else { 0 });
    out.push(0);
    let mut bits = 1;
    while (1usize << bits) < palette.len() {
        bits += 1;
    }
    out.push(0x2C);
    short(out, 0);
    short(out, 0);
    short(out, width as i32);
    short(out, height as i32);
    out.push((0x80 | (bits - 1)) as u8);
    let start = out.len();
    out.resize(start + (1usize << bits) * 3, 0);
    for (i, &c) in palette.iter().enumerate() {
        out[start + i * 3] = (c >> 16) as u8;
        out[start + i * 3 + 1] = (c >> 8) as u8;
        out[start + i * 3 + 2] = c as u8;
    }
    let min_code = bits.max(2);
    out.push(min_code as u8);
    Lzw::new(out).encode(indices, min_code);
    out.push(0);
}

struct Lzw<'a> {
    out: &'a mut Vec<u8>,
    block: [u8; 255],
    block_len: usize,
    acc: u32,
    acc_bits: u32,
}

impl<'a> Lzw<'a> {
    fn new(out: &'a mut Vec<u8>) -> Self {
        Lzw { out, block: [0; 255], block_len: 0, acc: 0, acc_bits: 0 }
    }

    fn emit(&mut self, code: i32, size: u32) {
        self.acc |= (code as u32) << self.acc_bits;
        self.acc_bits += size;
        while self.acc_bits >= 8 {
            self.byte((self.acc & 0xFF) as u8);
            self.acc >>= 8;
            self.acc_bits -= 8;
        }
    }

    fn byte(&mut self, b: u8) {
        self.block[self.block_len] = b;
        self.block_len += 1;
        if self.block_len == 255 {
            self.flush_block();
        }
    }

    fn flush_block(&mut self) {
        if self.block_len == 0 {
            return;
        }
        self.out.push(self.block_len as u8);
        self.out.extend_from_slice(&self.block[..self.block_len]);
        self.block_len = 0;
    }

    fn encode(&mut self, data: &[u8], min_code: u32) {
        let clear = 1i32 << min_code;
        let eoi = clear + 1;
        const CAP: usize = 1 << 13;
        let mut keys = vec![0i32; CAP];
        let mut codes = vec![0i32; CAP];
        let mut stamp = vec![0i32; CAP];
        let mut gen = 1i32;
        let mut code_size = min_code + 1;
        let mut next = eoi + 1;

        self.emit(clear, code_size);
        if data.is_empty() {
            self.emit(eoi, code_size);
        } else {
            let mut prefix = data[0] as i32;
            for &d in &data[1..] {
                let k = d as i32;
                let key = (prefix << 8) | k;
                let mut h = ((key as u32).wrapping_mul(0x9E37_79B9) >> 19) as usize;
                let mut found = -1i32;
                while stamp[h] == gen {
                    if keys[h] == key {
                        found = codes[h];
                        break;
                    }
                    h = (h + 1) & (CAP - 1);
                }
                if found >= 0 {
                    prefix = found;
                    continue;
                }
                self.emit(prefix, code_size);
                if next >= (1 << code_size) && code_size < 12 {
                    code_size += 1;
                }
                if next < 4096 {
                    stamp[h] = gen;
                    keys[h] = key;
                    codes[h] = next;
                    next += 1;
                } else {
                    self.emit(clear, code_size);
                    gen += 1;
                    code_size = min_code + 1;
                    next = eoi + 1;
                }
                prefix = k;
            }
            self.emit(prefix, code_size);
            if next >= (1 << code_size) && code_size < 12 {
                code_size += 1;
            }
            self.emit(eoi, code_size);
        }
        if self.acc_bits > 0 {
            self.byte((self.acc & 0xFF) as u8);
            self.acc = 0;
            self.acc_bits = 0;
        }
        self.flush_block();
    }
}

#[cfg(test)]
mod tests {
    /// The same picture, tile and sum as AlphaDotsTest.nativeCoreMatches (Kotlin).
    #[test]
    fn alpha_dots_as_kotlin() {
        let w = 97usize;
        let mut px: Vec<i32> = (0..w * 61).map(|i| {
            let (x, y) = (i % w, i / w);
            let a = if x < 20 { 0 } else if x == 20 { 140 } else if x < 40 { 255 } else { (x * 3 + y * 2) % 256 };
            ((a as u32) << 24) as i32 | (i as i32 * 37 & 0xFFFFFF)
        }).collect();
        let tile: Vec<i32> = (0..49).map(|i| 8 + i * 29 % 49 * 5).collect();
        super::alpha_dots(&mut px, w, &tile);
        let sum = px.iter().fold(7i32, |s, &c| s.wrapping_mul(31).wrapping_add(c));
        assert_eq!(sum, SUM);
    }
    const SUM: i32 = 1468270265;
}
