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
    3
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
