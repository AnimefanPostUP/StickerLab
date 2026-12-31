package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.hardware.HardwareBuffer
import android.util.Log

/**
 * The native render core (Rust, app/src/main/rust; libstickerlab_native.so, arm64 only). Works on
 * pixel memory off the Java heap: bitmap pixels and graphics buffers. Where it is missing (other
 * ABIs, the JVM unit tests) or switched off, [available] is false and callers use the Kotlin paths.
 */
object NativeCore {
    private const val VERSION = 5

    /** Loaded and of the expected version. */
    val loaded: Boolean = try {
        System.loadLibrary("stickerlab_native")
        (version() == VERSION).also { if (!it) Log.w(TAG, "native core version mismatch") }
    } catch (t: Throwable) {
        false
    }

    /** Use the native core (debug switch for A/B runs). */
    @Volatile var enabled = true

    val available: Boolean get() = loaded && enabled

    @JvmStatic private external fun version(): Int

    /**
     * Copies the drawn RGBA_8888 buffer [hb] (CPU readable, its fence already waited for) into
     * [out] (ARGB_8888, same size): one memcpy into the bitmap's native pixels. False = not done.
     */
    @JvmStatic external fun copyBuffer(hb: HardwareBuffer, out: Bitmap): Boolean

    /**
     * The opaque ARGB_8888 [frame] (even width and height) as planar YUV 4:2:0 into the direct
     * buffer [out], as VideoExport.toI420 makes it, read from the bitmap's own pixels (no copy on
     * the Java heap). False = not done.
     */
    @JvmStatic external fun toI420(frame: Bitmap, out: java.nio.ByteBuffer): Boolean

    /**
     * Unpremultiplying as Bitmap.getPixels does it, measured once on this device: every
     * (alpha, premultiplied channel) pair through getPixels, handed to the core as a table. So the
     * native GIF path reads exactly the colors the Kotlin path reads.
     */
    private val unpremulReady: Boolean by lazy {
        if (!loaded) return@lazy false
        runCatching {
            val raw = java.nio.ByteBuffer.allocate(256 * 256 * 4)
            for (a in 0 until 256) for (c in 0 until 256) { raw.put(c.toByte()); raw.put(c.toByte()); raw.put(c.toByte()); raw.put(a.toByte()) }
            raw.rewind()
            val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            b.copyPixelsFromBuffer(raw)
            val px = IntArray(256 * 256)
            b.getPixels(px, 0, 256, 0, 0, 256, 256)
            b.recycle()
            setUnpremul(ByteArray(256 * 256) { i -> (px[i] shr 16).toByte() })
            true
        }.getOrElse { Log.w(TAG, "unpremultiply table failed", it); false }
    }

    /** The GIF frames can be encoded natively ([encodeGifFrame]). */
    val gifAvailable: Boolean get() = available && gif && unpremulReady

    /** Encode GIF frames natively (debug switch for A/B runs). */
    @Volatile var gif = true

    @JvmStatic private external fun setUnpremul(lut: ByteArray)

    /**
     * One complete GIF frame of [frame] (ARGB_8888) as [com.subspace.stickerlab.gif.GifEncoder.addFrame]
     * writes it (Quantizer + Lzw, same bytes), done on the calling worker with native memory:
     * [alphaMap] = the alpha clip per alpha value (256) or null,
     * [dots] = the thresholds of [com.subspace.stickerlab.gif.AlphaDots] or null. Null = not done.
     */
    @JvmStatic external fun encodeGifFrame(
        frame: Bitmap, alphaMap: IntArray?, dots: IntArray?, maxColors: Int, transparent: Boolean, matte: Int, dither: Boolean, delayCs: Int,
    ): ByteArray?

    /**
     * Premultiplying as Bitmap.createBitmap(int[]) does it, measured once on this device, so the
     * native passes' results are stored exactly as the Kotlin passes' (see [unpremulReady]).
     */
    private val premulReady: Boolean by lazy {
        if (!loaded) return@lazy false
        runCatching {
            val px = IntArray(256 * 256) { i -> val a = i shr 8; val c = i and 0xFF; (a shl 24) or (c shl 16) or (c shl 8) or c }
            val b = Bitmap.createBitmap(px, 256, 256, Bitmap.Config.ARGB_8888)
            val raw = java.nio.ByteBuffer.allocate(256 * 256 * 4)
            b.copyPixelsToBuffer(raw)
            b.recycle()
            val bytes = raw.array()
            setPremul(ByteArray(256 * 256) { i -> bytes[i * 4] })
            true
        }.getOrElse { Log.w(TAG, "premultiply table failed", it); false }
    }

    /** Ported pixel passes run natively ([runPass]). */
    val passesAvailable: Boolean get() = available && passes && unpremulReady && premulReady

    /** Pixel passes run natively so far, and ones the native core handed back (for the bench / perf overlay). */
    val passRuns = java.util.concurrent.atomic.AtomicLong()
    val passMisses = java.util.concurrent.atomic.AtomicLong()

    /** Run ported pixel passes natively (debug switch for A/B runs). */
    @Volatile var passes = true

    @JvmStatic private external fun setPremul(lut: ByteArray)

    /** WebP frames can be flattened / alpha clipped natively ([webpFrame]). */
    val webpAvailable: Boolean get() = available && unpremulReady && premulReady

    /**
     * [frame] into [out] (both ARGB_8888, same size) as the WebP export's Kotlin path makes it:
     * [flatten] = blended over the opaque [matte], else its alpha clipped by [alphaMap] (256),
     * read from and written to the bitmaps' own pixels (nothing on the Java heap). False = not done.
     */
    @JvmStatic external fun webpFrame(frame: Bitmap, out: Bitmap, alphaMap: IntArray?, flatten: Boolean, matte: Int): Boolean

    /**
     * Runs the ported pass [id] (see NativePass) with the values [ints] and [floats] on [layer]
     * (ARGB_8888) into [out] (ARGB_8888, same size, all transparent), as the Kotlin pass would.
     * False = not done: run the Kotlin pass.
     */
    @JvmStatic external fun runPass(id: Int, ints: IntArray, floats: FloatArray, layer: Bitmap, out: Bitmap): Boolean

    private const val TAG = "NativeCore"
}
