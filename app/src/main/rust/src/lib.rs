//! Sticker Lab's native render core (JNI entry points of `com.subspace.stickerlab.anim.NativeCore`).
//!
//! Pixel work happens on memory that is not on the Java heap: bitmap pixels (native since
//! Android 8) and graphics buffers, so many workers can run without filling the 512 MB heap.

mod ffi;
mod gif;
mod passes;
mod passes_11a;
mod passes_11b;
mod passes_13b;
mod passes_fire;
mod passes_style;

use ffi::*;
use std::cell::RefCell;
use std::ffi::c_void;
use std::sync::RwLock;

/// Version of the native core; the Kotlin side checks it matches what it expects.
#[no_mangle]
pub extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_version(_env: *mut JNIEnv, _class: jclass) -> jint {
    5
}

/// The opaque RGBA_8888 bitmap `bitmap` (w × h, both even) as planar YUV 4:2:0 (BT.601, limited
/// range: the Y plane, then U, then V) into the direct buffer `out` (at least w·h·3/2 bytes), as
/// VideoExport.toI420 does it. True when done.
#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_toI420(
    env: *mut JNIEnv,
    _class: jclass,
    bitmap: jobject,
    out: jobject,
) -> jboolean {
    let Some(src) = LockedBitmap::lock(env, bitmap) else { return 0 };
    let Some(dst) = direct_buffer(env, out) else { return 0 };
    let (w, h) = (src.info.width as usize, src.info.height as usize);
    let stride = src.info.stride as usize;
    if w % 2 != 0 || h % 2 != 0 || dst.len() < w * h * 3 / 2 {
        return 0;
    }
    let px = std::slice::from_raw_parts(src.pixels as *const u8, stride * (h - 1) + w * 4);
    i420(px, w, h, stride, dst);
    1
}

/// RGBA bytes (rows `stride` bytes apart) → I420 in `out` (see toI420).
fn i420(px: &[u8], w: usize, h: usize, stride: usize, out: &mut [u8]) {
    let (y_plane, uv) = out.split_at_mut(w * h);
    let cw = w / 2;
    let (u_plane, v_plane) = uv.split_at_mut(cw * (h / 2));
    for (j, yrow) in y_plane.chunks_exact_mut(w).enumerate() {
        let row = &px[j * stride..j * stride + w * 4];
        for (y, p) in yrow.iter_mut().zip(row.chunks_exact(4)) {
            let (r, g, b) = (p[0] as i32, p[1] as i32, p[2] as i32);
            *y = (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16) as u8;
        }
    }
    for j in 0..h / 2 {
        let r0 = &px[2 * j * stride..2 * j * stride + w * 4];
        let r1 = &px[(2 * j + 1) * stride..(2 * j + 1) * stride + w * 4];
        let (ur, vr) = (&mut u_plane[j * cw..(j + 1) * cw], &mut v_plane[j * cw..(j + 1) * cw]);
        for i in 0..cw {
            let (a, b, c, d) = (&r0[8 * i..8 * i + 4], &r0[8 * i + 4..8 * i + 8], &r1[8 * i..8 * i + 4], &r1[8 * i + 4..8 * i + 8]);
            // average of the 2 × 2 block
            let r = (a[0] as i32 + b[0] as i32 + c[0] as i32 + d[0] as i32) / 4;
            let g = (a[1] as i32 + b[1] as i32 + c[1] as i32 + d[1] as i32) / 4;
            let bl = (a[2] as i32 + b[2] as i32 + c[2] as i32 + d[2] as i32) / 4;
            ur[i] = (((-38 * r - 74 * g + 112 * bl + 128) >> 8) + 128) as u8;
            vr[i] = (((112 * r - 94 * g - 18 * bl + 128) >> 8) + 128) as u8;
        }
    }
}

/// Copies the RGBA_8888 graphics buffer `hb` (made with CPU_READ_OFTEN, already drawn: the caller
/// waited for its fence) into the RGBA_8888 bitmap `bitmap` of the same size. True when done.
#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_copyBuffer(
    env: *mut JNIEnv,
    _class: jclass,
    hb: jobject,
    bitmap: jobject,
) -> jboolean {
    copy_buffer(env, hb, bitmap) as jboolean
}

unsafe fn copy_buffer(env: *mut JNIEnv, hb: jobject, bitmap: jobject) -> bool {
    let buf = AHardwareBuffer_fromHardwareBuffer(env, hb);
    if buf.is_null() {
        return false;
    }
    let mut desc = AHardwareBuffer_Desc::default();
    AHardwareBuffer_describe(buf, &mut desc);
    if desc.format != AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM {
        return false;
    }
    let Some(dst) = LockedBitmap::lock(env, bitmap) else { return false };
    if dst.info.width != desc.width || dst.info.height != desc.height {
        return false;
    }
    let mut src: *mut c_void = std::ptr::null_mut();
    if AHardwareBuffer_lock(buf, AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN, -1, std::ptr::null(), &mut src) != 0 || src.is_null() {
        return false;
    }
    let row = desc.width as usize * 4;
    let src_stride = desc.stride as usize * 4;
    let dst_stride = dst.info.stride as usize;
    let s = src as *const u8;
    if src_stride == row && dst_stride == row {
        std::ptr::copy_nonoverlapping(s, dst.pixels, row * desc.height as usize);
    } else {
        for y in 0..desc.height as usize {
            std::ptr::copy_nonoverlapping(s.add(y * src_stride), dst.pixels.add(y * dst_stride), row);
        }
    }
    AHardwareBuffer_unlock(buf, std::ptr::null_mut());
    true
}

/// Unpremultiplied channel by (alpha << 8 | premultiplied channel), as Bitmap.getPixels gives it
/// (measured on the device by NativeCore, so both paths read the same colors).
static UNPREMUL: RwLock<Vec<u8>> = RwLock::new(Vec::new());

#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_setUnpremul(env: *mut JNIEnv, _class: jclass, lut: jobject) {
    if array_length(env, lut) != 65536 {
        return;
    }
    let mut v = vec![0u8; 65536];
    get_bytes(env, lut, &mut v);
    *UNPREMUL.write().unwrap() = v;
}

thread_local! {
    /// Per worker thread: the frame's pixels and the encoded frame, reused over frames.
    static PIXELS: RefCell<Vec<i32>> = RefCell::new(Vec::new());
    static ENCODED: RefCell<Vec<u8>> = RefCell::new(Vec::new());
}

/// Reads the bitmap's (premultiplied RGBA) pixels as unpremultiplied ARGB ints (as getPixels).
unsafe fn read_argb(env: *mut JNIEnv, bitmap: jobject, dst: &mut Vec<i32>) -> Option<(usize, usize)> {
    let lut = UNPREMUL.read().unwrap();
    if lut.len() != 65536 {
        return None;
    }
    let bmp = LockedBitmap::lock(env, bitmap)?;
    let (w, h) = (bmp.info.width as usize, bmp.info.height as usize);
    dst.clear();
    dst.reserve(w * h);
    for y in 0..h {
        let row = std::slice::from_raw_parts(bmp.pixels.add(y * bmp.info.stride as usize), w * 4);
        for p in row.chunks_exact(4) {
            let a = p[3] as usize;
            let base = a << 8;
            let r = lut[base | p[0] as usize] as i32;
            let g = lut[base | p[1] as usize] as i32;
            let b = lut[base | p[2] as usize] as i32;
            dst.push(((a as i32) << 24) | (r << 16) | (g << 8) | b);
        }
    }
    Some((w, h))
}

/// One complete GIF frame (control extension, descriptor, local palette, LZW data) of `bitmap`:
/// `alpha_map` (256 ints or null) the alpha clip per alpha value; null when not done.
#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_encodeGifFrame(
    env: *mut JNIEnv,
    _class: jclass,
    bitmap: jobject,
    alpha_map: jobject,
    dots: jobject,
    max_colors: jint,
    transparent: jboolean,
    matte: jint,
    dither: jboolean,
    delay_cs: jint,
) -> jobject {
    let mut clip = [0i32; 256];
    let has_clip = !alpha_map.is_null() && array_length(env, alpha_map) == 256;
    if has_clip {
        get_ints(env, alpha_map, &mut clip);
    }
    let mut tile = vec![0i32; if dots.is_null() { 0 } else { array_length(env, dots) as usize }];
    if !tile.is_empty() {
        get_ints(env, dots, &mut tile);
    }
    PIXELS.with(|px| {
        ENCODED.with(|enc| {
            let mut px = px.borrow_mut();
            let mut enc = enc.borrow_mut();
            let Some((w, h)) = read_argb(env, bitmap, &mut px) else { return std::ptr::null_mut() };
            if has_clip {
                for c in px.iter_mut() {
                    let na = clip[((*c as u32) >> 24) as usize];
                    *c = if na == 0 { 0 } else { (na << 24) | (*c & 0xFFFFFF) };
                }
            }
            if !tile.is_empty() {
                gif::alpha_dots(&mut px, w, &tile);
            }
            enc.clear();
            let o = gif::Options { max_colors, transparent: transparent != 0, matte, dither: dither != 0, delay_cs };
            gif::encode_frame(&mut px, w, h, &o, &mut enc);
            let out = new_bytes(env, &enc);
            // a huge frame's buffers are not kept (above 2048² × 2; a 4096² frame: 64 MB)
            if px.capacity() > 2048 * 2048 * 2 { *px = Vec::new(); }
            if enc.capacity() > (8 << 20) { *enc = Vec::new(); }
            if exception_pending(env) { std::ptr::null_mut() } else { out }
        })
    })
}

/// Premultiplied channel by (alpha << 8 | straight channel), as Bitmap.createBitmap(int[]) stores it.
static PREMUL: RwLock<Vec<u8>> = RwLock::new(Vec::new());

#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_setPremul(env: *mut JNIEnv, _class: jclass, lut: jobject) {
    if array_length(env, lut) != 65536 {
        return;
    }
    let mut v = vec![0u8; 65536];
    get_bytes(env, lut, &mut v);
    *PREMUL.write().unwrap() = v;
}

/// `frame` (ARGB_8888) into `out` (ARGB_8888, same size) as the WebP export's Kotlin path makes it
/// (getPixels, then the alpha clip or flattening onto the opaque `matte`, then setPixels): with
/// `flatten` each pixel blended over `matte`, else, with `alpha_map` (256 ints), its alpha clipped.
/// Pixel by pixel, no frame-sized buffer. True when done.
#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_webpFrame(
    env: *mut JNIEnv,
    _class: jclass,
    frame: jobject,
    out: jobject,
    alpha_map: jobject,
    flatten: jboolean,
    matte: jint,
) -> jboolean {
    let mut clip = [0i32; 256];
    let has_clip = !alpha_map.is_null() && array_length(env, alpha_map) == 256;
    if has_clip {
        get_ints(env, alpha_map, &mut clip);
    }
    let unpremul = UNPREMUL.read().unwrap();
    let premul = PREMUL.read().unwrap();
    if unpremul.len() != 65536 || premul.len() != 65536 || (flatten == 0 && !has_clip) {
        return 0;
    }
    let Some(src) = LockedBitmap::lock(env, frame) else { return 0 };
    let Some(dst) = LockedBitmap::lock(env, out) else { return 0 };
    let (w, h) = (src.info.width as usize, src.info.height as usize);
    if dst.info.width as usize != w || dst.info.height as usize != h {
        return 0;
    }
    let (mr, mg, mb) = (((matte >> 16) & 0xFF) as u32, ((matte >> 8) & 0xFF) as u32, (matte & 0xFF) as u32);
    for y in 0..h {
        let s = std::slice::from_raw_parts(src.pixels.add(y * src.info.stride as usize), w * 4);
        let d = std::slice::from_raw_parts_mut(dst.pixels.add(y * dst.info.stride as usize), w * 4);
        for (p, q) in s.chunks_exact(4).zip(d.chunks_exact_mut(4)) {
            let a = p[3] as u32;
            let base = (a as usize) << 8;
            // straight color, as getPixels reads it
            let (r, g, b) = (unpremul[base | p[0] as usize] as u32, unpremul[base | p[1] as usize] as u32, unpremul[base | p[2] as usize] as u32);
            let (na, r, g, b) = if flatten != 0 {
                if a == 255 { (255, r, g, b) } else {
                    let ia = 255 - a;
                    (255, (r * a + mr * ia + 127) / 255, (g * a + mg * ia + 127) / 255, (b * a + mb * ia + 127) / 255)
                }
            } else {
                let na = clip[a as usize] as u32;
                if na == 0 { (0, 0, 0, 0) } else { (na & 0xFF, r, g, b) }
            };
            // stored premultiplied, as setPixels stores it
            let nb = (na as usize) << 8;
            q[0] = premul[nb | r as usize];
            q[1] = premul[nb | g as usize];
            q[2] = premul[nb | b as usize];
            q[3] = na as u8;
        }
    }
    1
}

thread_local! {
    static PASS_SRC: RefCell<Vec<i32>> = RefCell::new(Vec::new());
    static PASS_DST: RefCell<Vec<i32>> = RefCell::new(Vec::new());
}

/// Runs the ported pixel pass `id` on `layer` (ARGB_8888) into `out` (ARGB_8888, same size), as
/// Effects.pixelOp with the Kotlin pass would. False = not done (not ported, other sizes): the
/// caller runs the Kotlin pass.
#[no_mangle]
pub unsafe extern "C" fn Java_com_subspace_stickerlab_anim_NativeCore_runPass(
    env: *mut JNIEnv,
    _class: jclass,
    id: jint,
    ints: jobject,
    floats: jobject,
    layer: jobject,
    out: jobject,
) -> jboolean {
    let mut iv = vec![0i32; array_length(env, ints).max(0) as usize];
    get_ints(env, ints, &mut iv);
    let mut fv = vec![0f32; array_length(env, floats).max(0) as usize];
    get_floats(env, floats, &mut fv);
    let premul = PREMUL.read().unwrap();
    if premul.len() != 65536 {
        return 0;
    }
    PASS_SRC.with(|src| {
        PASS_DST.with(|dst| {
            let mut src = src.borrow_mut();
            let mut dst = dst.borrow_mut();
            let Some((w, h)) = read_argb(env, layer, &mut src) else { return 0 };
            dst.clear();
            dst.resize(w * h, 0);
            if !passes::run(id, &iv, &fv, &src, &mut dst, w, h) {
                return 0;
            }
            let Some(o) = LockedBitmap::lock(env, out) else { return 0 };
            if o.info.width as usize != w || o.info.height as usize != h {
                return 0;
            }
            for y in 0..h {
                let row = std::slice::from_raw_parts_mut(o.pixels.add(y * o.info.stride as usize), w * 4);
                for (x, p) in row.chunks_exact_mut(4).enumerate() {
                    let c = dst[y * w + x];
                    let a = ((c as u32) >> 24) as usize;
                    let base = a << 8;
                    p[0] = premul[base | ((c >> 16) & 0xFF) as usize];
                    p[1] = premul[base | ((c >> 8) & 0xFF) as usize];
                    p[2] = premul[base | (c & 0xFF) as usize];
                    p[3] = a as u8;
                }
            }
            // big frames' buffers are not kept
            if src.capacity() > 2048 * 2048 * 2 { *src = Vec::new(); *dst = Vec::new(); }
            1
        })
    })
}
