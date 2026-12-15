//! The few JNI / NDK declarations the core uses (libjnigraphics, libandroid, libnativewindow).
#![allow(non_camel_case_types, non_snake_case, dead_code)]

use std::ffi::c_void;

pub type JNIEnv = c_void;
pub type jobject = *mut c_void;
pub type jclass = *mut c_void;
pub type jboolean = u8;
pub type jint = i32;
pub type jlong = i64;

#[repr(C)]
#[derive(Default)]
pub struct AndroidBitmapInfo {
    pub width: u32,
    pub height: u32,
    /// Bytes per row.
    pub stride: u32,
    pub format: i32,
    pub flags: u32,
}

pub const ANDROID_BITMAP_FORMAT_RGBA_8888: i32 = 1;

#[repr(C)]
#[derive(Default)]
pub struct AHardwareBuffer_Desc {
    pub width: u32,
    pub height: u32,
    pub layers: u32,
    pub format: u32,
    pub usage: u64,
    /// Pixels per row.
    pub stride: u32,
    pub rfu0: u32,
    pub rfu1: u64,
}

pub const AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM: u32 = 1;
pub const AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN: u64 = 3;

#[link(name = "jnigraphics")]
extern "C" {
    pub fn AndroidBitmap_getInfo(env: *mut JNIEnv, bitmap: jobject, info: *mut AndroidBitmapInfo) -> i32;
    pub fn AndroidBitmap_lockPixels(env: *mut JNIEnv, bitmap: jobject, addr: *mut *mut c_void) -> i32;
    pub fn AndroidBitmap_unlockPixels(env: *mut JNIEnv, bitmap: jobject) -> i32;
}

#[link(name = "android")]
extern "C" {
    pub fn AHardwareBuffer_fromHardwareBuffer(env: *mut JNIEnv, hardware_buffer: jobject) -> *mut c_void;
}

#[link(name = "nativewindow")]
extern "C" {
    pub fn AHardwareBuffer_describe(buffer: *const c_void, desc: *mut AHardwareBuffer_Desc);
    pub fn AHardwareBuffer_lock(buffer: *mut c_void, usage: u64, fence: i32, rect: *const c_void, out: *mut *mut c_void) -> i32;
    pub fn AHardwareBuffer_unlock(buffer: *mut c_void, fence: *mut i32) -> i32;
}

/// A locked bitmap's pixels, unlocked on drop.
pub struct LockedBitmap {
    env: *mut JNIEnv,
    bitmap: jobject,
    pub info: AndroidBitmapInfo,
    pub pixels: *mut u8,
}

impl LockedBitmap {
    /// Locks an RGBA_8888 bitmap; None if it is of another format or cannot be locked.
    pub unsafe fn lock(env: *mut JNIEnv, bitmap: jobject) -> Option<Self> {
        let mut info = AndroidBitmapInfo::default();
        if AndroidBitmap_getInfo(env, bitmap, &mut info) != 0 || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 {
            return None;
        }
        let mut p: *mut c_void = std::ptr::null_mut();
        if AndroidBitmap_lockPixels(env, bitmap, &mut p) != 0 || p.is_null() {
            return None;
        }
        Some(LockedBitmap { env, bitmap, info, pixels: p as *mut u8 })
    }
}

impl Drop for LockedBitmap {
    fn drop(&mut self) {
        unsafe { AndroidBitmap_unlockPixels(self.env, self.bitmap) };
    }
}

/// JNI functions by their index in the JNIEnv function table (JNI specification, "Interface Function Table").
mod idx {
    pub const GET_ARRAY_LENGTH: usize = 171;
    pub const NEW_BYTE_ARRAY: usize = 176;
    pub const GET_BYTE_ARRAY_REGION: usize = 200;
    pub const GET_INT_ARRAY_REGION: usize = 203;
    pub const GET_FLOAT_ARRAY_REGION: usize = 205;
    pub const SET_BYTE_ARRAY_REGION: usize = 208;
    pub const EXCEPTION_CHECK: usize = 228;
    pub const GET_DIRECT_BUFFER_ADDRESS: usize = 230;
    pub const GET_DIRECT_BUFFER_CAPACITY: usize = 231;
}

unsafe fn jni_fn(env: *mut JNIEnv, i: usize) -> *const c_void {
    let table = *(env as *const *const *const c_void);
    *table.add(i)
}

/// A direct java.nio buffer's memory; None when `buf` is not a direct buffer.
pub unsafe fn direct_buffer(env: *mut JNIEnv, buf: jobject) -> Option<&'static mut [u8]> {
    let af: extern "C" fn(*mut JNIEnv, jobject) -> *mut c_void = std::mem::transmute(jni_fn(env, idx::GET_DIRECT_BUFFER_ADDRESS));
    let cf: extern "C" fn(*mut JNIEnv, jobject) -> jlong = std::mem::transmute(jni_fn(env, idx::GET_DIRECT_BUFFER_CAPACITY));
    let a = af(env, buf);
    let n = cf(env, buf);
    if a.is_null() || n < 0 {
        return None;
    }
    Some(std::slice::from_raw_parts_mut(a as *mut u8, n as usize))
}

pub unsafe fn array_length(env: *mut JNIEnv, a: jobject) -> jint {
    let f: extern "C" fn(*mut JNIEnv, jobject) -> jint = std::mem::transmute(jni_fn(env, idx::GET_ARRAY_LENGTH));
    f(env, a)
}

pub unsafe fn get_bytes(env: *mut JNIEnv, a: jobject, dst: &mut [u8]) {
    let f: extern "C" fn(*mut JNIEnv, jobject, jint, jint, *mut u8) = std::mem::transmute(jni_fn(env, idx::GET_BYTE_ARRAY_REGION));
    f(env, a, 0, dst.len() as jint, dst.as_mut_ptr())
}

pub unsafe fn get_ints(env: *mut JNIEnv, a: jobject, dst: &mut [i32]) {
    let f: extern "C" fn(*mut JNIEnv, jobject, jint, jint, *mut i32) = std::mem::transmute(jni_fn(env, idx::GET_INT_ARRAY_REGION));
    f(env, a, 0, dst.len() as jint, dst.as_mut_ptr())
}

/// A new Java byte[] with `src`; null when it could not be made (an OutOfMemoryError is pending).
pub unsafe fn new_bytes(env: *mut JNIEnv, src: &[u8]) -> jobject {
    let nf: extern "C" fn(*mut JNIEnv, jint) -> jobject = std::mem::transmute(jni_fn(env, idx::NEW_BYTE_ARRAY));
    let a = nf(env, src.len() as jint);
    if a.is_null() {
        return a;
    }
    let sf: extern "C" fn(*mut JNIEnv, jobject, jint, jint, *const u8) = std::mem::transmute(jni_fn(env, idx::SET_BYTE_ARRAY_REGION));
    sf(env, a, 0, src.len() as jint, src.as_ptr());
    a
}

pub unsafe fn exception_pending(env: *mut JNIEnv) -> bool {
    let f: extern "C" fn(*mut JNIEnv) -> jboolean = std::mem::transmute(jni_fn(env, idx::EXCEPTION_CHECK));
    f(env) != 0
}

pub unsafe fn get_floats(env: *mut JNIEnv, a: jobject, dst: &mut [f32]) {
    let f: extern "C" fn(*mut JNIEnv, jobject, jint, jint, *mut f32) = std::mem::transmute(jni_fn(env, idx::GET_FLOAT_ARRAY_REGION));
    f(env, a, 0, dst.len() as jint, dst.as_mut_ptr())
}
