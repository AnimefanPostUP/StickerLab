package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.Log

/**
 * Effects drawn on the GPU: drawing commands (and an optional [RenderEffect], e.g. a Gaussian
 * blur) rendered off screen into an [ImageReader], then copied back into a software bitmap (the
 * other effects work on pixels). Used for the blurs and the motion blur's copies.
 *
 * Every call returns null when the GPU path is off or fails; the caller then draws on the CPU.
 * After a failure (no GPU, e.g. unit tests) the GPU path stays off for the session.
 * Experimental: switch with [enabled] (Settings → "GPU effects") to compare with the CPU.
 */
object GpuFx {
    private const val TAG = "GpuFx"

    /** Use the GPU where it can (else always the CPU). */
    @Volatile var enabled = true
    /** Unit tests (Robolectric) have no GPU: there it is never tried. */
    @Volatile private var broken = android.os.Build.FINGERPRINT == "robolectric"

    /** Off-screen target of one size. */
    private class Target(w: Int, h: Int) {
        val reader: ImageReader = ImageReader.newInstance(
            w, h, PixelFormat.RGBA_8888, 2,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
        )
        val node = RenderNode("fx").apply { setPosition(0, 0, w, h) }
        val renderer = HardwareRenderer().apply {
            isOpaque = false
            setContentRoot(node)
            setSurface(reader.surface)
        }

        fun close() {
            runCatching { renderer.destroy() }
            runCatching { reader.close() }
            runCatching { node.discardDisplayList() }
        }
    }

    /** A few sizes at a time (preview layer, padded layer, export), most recent last. Guarded by `this`. */
    private val targets = LinkedHashMap<Long, Target>()

    private fun target(w: Int, h: Int): Target {
        val key = (w.toLong() shl 32) or h.toLong()
        targets.remove(key)?.let { targets[key] = it; return it }
        if (targets.size >= 3) targets.remove(targets.keys.first())?.close()
        return Target(w, h).also { targets[key] = it }
    }

    /**
     * A new [w] × [h] software bitmap with what [draw] draws (on a transparent GPU canvas), with
     * [effect] applied to all of it; null = not done (draw on the CPU instead). Calls are
     * serialized (one GPU, shared targets).
     */
    fun render(w: Int, h: Int, effect: RenderEffect? = null, draw: (Canvas) -> Unit): Bitmap? {
        if (!enabled || broken || w <= 0 || h <= 0) return null
        return try {
            synchronized(this) { renderLocked(w, h, effect, draw) }
        } catch (t: Throwable) {
            broken = true
            Log.w(TAG, "GPU effects unavailable, using the CPU", t)
            synchronized(this) { targets.values.forEach { it.close() }; targets.clear() }
            null
        }
    }

    /**
     * [src] blurred with a Gaussian of [sigmaX] / [sigmaY] pixels (0 = not along that axis), as a
     * new bitmap of the same size; outside the picture counts as transparent. Null = not done.
     */
    fun blur(src: Bitmap, sigmaX: Float, sigmaY: Float): Bitmap? {
        if (sigmaX <= 0f && sigmaY <= 0f) return null
        if (!enabled || broken) return null
        val effect = runCatching { RenderEffect.createBlurEffect(radiusFor(sigmaX), radiusFor(sigmaY), Shader.TileMode.DECAL) }.getOrNull() ?: return null
        return render(src.width, src.height, effect) { c -> c.drawBitmap(src, 0f, 0f, null) }
    }

    /** RenderEffect takes a "radius"; Skia turns it into sigma = 0.57735 · radius + 0.5. */
    private fun radiusFor(sigma: Float) = if (sigma <= 0f) 0f else ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.01f)

    private fun renderLocked(w: Int, h: Int, effect: RenderEffect?, draw: (Canvas) -> Unit): Bitmap {
        val t = target(w, h)
        t.node.setRenderEffect(effect)
        val c = t.node.beginRecording(w, h)
        try {
            c.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
            draw(c)
        } finally {
            t.node.endRecording()
        }
        val result = t.renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        if (result and HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND != 0 || result and HardwareRenderer.SYNC_CONTEXT_IS_STOPPED != 0) {
            throw IllegalStateException("syncAndDraw: $result")
        }
        val image = t.reader.acquireLatestImage() ?: throw IllegalStateException("no image")
        try {
            val hb = image.hardwareBuffer ?: throw IllegalStateException("no hardware buffer")
            try {
                val hw = Bitmap.wrapHardwareBuffer(hb, ColorSpace.get(ColorSpace.Named.SRGB)) ?: throw IllegalStateException("wrap failed")
                val out = hw.copy(Bitmap.Config.ARGB_8888, true)
                hw.recycle()
                return out
            } finally {
                hb.close()
            }
        } finally {
            image.close()
        }
    }
}
