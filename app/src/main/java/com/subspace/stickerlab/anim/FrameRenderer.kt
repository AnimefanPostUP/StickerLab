package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ColorSettings
import com.subspace.stickerlab.data.PatternBlend
import com.subspace.stickerlab.data.PatternPlace
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

private fun frac(x: Float) = x - floor(x)

/** Eased progress within one cycle: 0 = linear, 1 = rests at the start/end of every cycle. */
private fun eased(p: Float, ease: Float): Float {
    val k = floor(p); val f = p - k
    return k + f - ease * sin(TAU * f) / TAU
}

/** Where the sticker is in one frame: the transform of the sticker bitmap and a horizontal wrap offset (roll). */
class Placement(val matrix: Matrix, val wrapX: Float)

/**
 * Draws single frames of an animation: motion (a matrix per frame), color filters (color matrix
 * + gradient blends masked to the sticker), color key and backdrop patterns. Software canvas,
 * so preview, thumbnails and the GIF look the same. One instance per thread ([size]² frames).
 */
class FrameRenderer(val size: Int) {
    private val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    private val keyLayer by lazy { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    private val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val plainPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val underPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER) }

    /**
     * Keeps only what lies inside [mask] (its alpha, placed by [m]) on [c]. A full-frame shader in
     * DECAL mode (transparent outside the bitmap), so nothing survives outside the sticker's quad.
     */
    private fun maskTo(c: Canvas, mask: Bitmap, m: Matrix) {
        val sh = BitmapShader(mask, Shader.TileMode.DECAL, Shader.TileMode.DECAL)
        sh.setLocalMatrix(m)
        maskPaint.shader = sh
        maskPaint.blendMode = BlendMode.DST_IN
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), maskPaint)
        maskPaint.shader = null
    }

    /** Renders frame [index] of [doc] into a new bitmap. */
    fun render(p: PreparedSticker, doc: AnimDoc, index: Int, frames: Int = doc.output.frames): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        render(p, doc, index / frames.coerceAtLeast(1).toFloat(), out)
        return out
    }

    /** Renders loop time [t] (0..1) into [out] ([size]²). */
    fun render(p: PreparedSticker, doc: AnimDoc, t: Float, out: Bitmap) {
        val s = size.toFloat()
        val oc = Canvas(out)
        oc.drawColor(0, PorterDuff.Mode.CLEAR)
        val bd = doc.backdrop
        if (bd.on && bd.place == PatternPlace.BEHIND) Patterns.draw(oc, bd, size, t, patternPaint)

        val place = placement(p.sticker.width, p.sticker.height, doc, t)
        val m = place.matrix
        val lc = Canvas(layer)
        lc.drawColor(0, PorterDuff.Mode.CLEAR)

        // sticker, with the color matrix (static adjustments, hue cycle, strobe, invert)
        stickerPaint.colorFilter = colorFilter(doc.color, t)
        lc.drawBitmap(p.sticker, m, stickerPaint)

        // effects drawn over the sticker, then masked back to its shape
        val c = doc.color
        val rainbow = c.on && c.rainbow.on && c.rainbow.amount > 0f
        val tint = c.on && c.tint.on && c.tint.amount > 0f
        val inside = bd.on && bd.place == PatternPlace.INSIDE
        if (rainbow || tint || inside) {
            lc.save()
            // clip to the sticker's quad (blends would also paint where the layer is empty)
            lc.concat(m)
            lc.clipRect(0f, 0f, p.sticker.width.toFloat(), p.sticker.height.toFloat())
            lc.concat(Matrix().also { m.invert(it) })
            if (rainbow) {
                val period = s * (0.15f + c.rainbow.extra * 1.2f)
                fxPaint.reset(); fxPaint.isAntiAlias = true
                fxPaint.shader = Patterns.stripes(RAINBOW, null, period, c.rainbowAngle, c.rainbow.speed * t * period, s)
                fxPaint.blendMode = BlendMode.COLOR
                fxPaint.alpha = (c.rainbow.amount * 255).roundToInt().coerceIn(0, 255)
                lc.drawRect(0f, 0f, s, s, fxPaint)
            }
            if (tint) {
                val v = 0.5f - 0.5f * cos(TAU * c.tint.speed * t)
                fxPaint.reset(); fxPaint.isAntiAlias = true
                fxPaint.color = c.tintArgb
                fxPaint.blendMode = BlendMode.COLOR
                fxPaint.alpha = (c.tint.amount * v * 255).roundToInt().coerceIn(0, 255)
                lc.drawRect(0f, 0f, s, s, fxPaint)
            }
            if (inside) {
                Patterns.paint(bd, size, t, patternPaint)
                patternPaint.blendMode = blendOf(bd.blend)
                lc.drawRect(0f, 0f, s, s, patternPaint)
            }
            lc.restore()
            maskTo(lc, p.sticker, m)
        }

        // pattern in the keyed-out area (e.g. the white border turns into a moving rainbow)
        val km = p.keyMask
        if (bd.on && bd.place == PatternPlace.KEYED && km != null) {
            val kc = Canvas(keyLayer)
            kc.drawColor(0, PorterDuff.Mode.CLEAR)
            kc.save()
            kc.concat(m)
            kc.clipRect(0f, 0f, km.width.toFloat(), km.height.toFloat())
            kc.concat(Matrix().also { m.invert(it) })
            Patterns.draw(kc, bd, size, t, patternPaint)
            kc.restore()
            maskTo(kc, km, m)
            lc.drawBitmap(keyLayer, 0f, 0f, underPaint)
        }

        oc.drawBitmap(layer, place.wrapX, 0f, plainPaint)
        if (place.wrapX != 0f) oc.drawBitmap(layer, place.wrapX - sign(place.wrapX) * s, 0f, plainPaint)
    }

    private fun blendOf(b: PatternBlend): BlendMode = when (b) {
        PatternBlend.NORMAL -> BlendMode.SRC_OVER
        PatternBlend.COLOR -> BlendMode.COLOR
        PatternBlend.MULTIPLY -> BlendMode.MULTIPLY
        PatternBlend.SCREEN -> BlendMode.SCREEN
        PatternBlend.OVERLAY -> BlendMode.OVERLAY
    }

    /** The sticker's matrix at loop time [t]: base fit, then every active motion effect. */
    fun placement(w: Int, h: Int, doc: AnimDoc, t: Float): Placement {
        val s = size.toFloat()
        val base = s * doc.output.stickerScale / max(w, h)
        val hw = w * base / 2; val hh = h * base / 2
        val cx = s / 2; val cy = s / 2
        val m = Matrix()
        m.setTranslate(-w / 2f, -h / 2f)
        m.postScale(base, base)
        m.postTranslate(cx, cy)
        val mo = doc.motion
        if (!mo.on) return Placement(m, 0f)
        val bx = cx; val by = cy + hh // bottom center: pivot for squash & wobble
        var dx = 0f; var dy = 0f

        // squash & stretch (about the bottom)
        var sx = 1f; var sy = 1f
        if (mo.bounce.on) {
            val f = frac(t * mo.bounce.speed)
            val height = sin(PI.toFloat() * f) // 0 = ground, 1 = top
            val lift = mo.bounce.amount * 0.32f * s
            dy += lift * (0.5f - height) // centered around the base position
            val contact = max(0f, 1f - height / 0.22f).let { it * it }
            val sq = mo.bounce.extra * 0.32f * contact
            sy *= 1f - sq; sx *= 1f + sq * 0.8f
            val stretch = mo.bounce.extra * 0.12f * abs(cos(PI.toFloat() * f)) * (1f - contact)
            sy *= 1f + stretch; sx *= 1f - stretch * 0.5f
        }
        if (mo.squeeze.on) {
            val a = mo.squeeze.amount * 0.45f
            val ph = TAU * mo.squeeze.speed * t
            sy *= 1f + a * sin(ph)
            sx *= 1f - a * 0.75f * sin(ph - mo.squeeze.extra * PI.toFloat() * 0.6f)
        }
        if (sx != 1f || sy != 1f) m.postScale(sx, sy, bx, by)

        // size and flip (about the center)
        if (mo.pulse.on) {
            val f = frac(t * mo.pulse.speed)
            val smooth = 0.5f - 0.5f * cos(TAU * f)
            fun beat(c: Float) = exp(-((f - c) / 0.07f).let { it * it })
            val heart = (beat(0.12f) + 0.65f * beat(0.34f)).coerceAtMost(1f)
            val v = smooth + (heart - smooth) * mo.pulse.extra
            val k = 1f + mo.pulse.amount * 0.45f * (v - 0.35f)
            m.postScale(k, k, cx, cy)
        }
        if (mo.flip.on && mo.flip.speed != 0) {
            val a = cos(TAU * eased(t * abs(mo.flip.speed), mo.flip.amount))
            // tiny minimum so the edge-on frame is not empty
            val k = if (abs(a) < 0.02f) 0.02f * (if (a < 0) -1f else 1f) else a
            if (mo.flip.speed > 0) m.postScale(k, 1f, cx, cy) else m.postScale(1f, k, cx, cy)
        }

        // rotations
        if (mo.wobble.on) m.postRotate(mo.wobble.amount * 45f * sin(TAU * mo.wobble.speed * t), bx, by)
        if (mo.spin.on && mo.spin.speed != 0) {
            val turns = eased(t * abs(mo.spin.speed), mo.spin.amount)
            m.postRotate(360f * turns * sign(mo.spin.speed.toFloat()), cx, cy)
        }
        if (mo.shake.on) {
            val n = mo.shake.speed.coerceAtLeast(1)
            val amp = mo.shake.amount * 0.07f * s
            dx += amp * jitter(t, n, 0.7f)
            dy += amp * jitter(t, n, 2.9f)
            val rot = mo.shake.extra * 14f * jitter(t, n, 5.3f)
            if (rot != 0f) m.postRotate(rot, cx, cy)
        }
        var wrap = 0f
        if (mo.roll.on && mo.roll.speed != 0) {
            val cross = abs(mo.roll.speed)
            val dir = sign(mo.roll.speed.toFloat())
            val r = max(hw, hh).coerceAtLeast(1f)
            val turns = max(1, (s / (TAU * r)).roundToInt())
            m.postRotate(dir * 360f * turns * cross * t, cx, cy)
            wrap = dir * frac(t * cross) * s
            if (mo.roll.amount > 0f) dy -= mo.roll.amount * 0.08f * s * abs(sin(PI.toFloat() * frac(t * cross * turns * 2)))
        }
        if (mo.hover.on) {
            val ph = TAU * mo.hover.speed * t
            dy -= mo.hover.amount * 0.12f * s * sin(ph)
            dx += mo.hover.extra * 0.12f * s * cos(ph)
        }
        if (dx != 0f || dy != 0f) m.postTranslate(dx, dy)
        return Placement(m, wrap)
    }

    /** Looping pseudo-random wobble in -1..1: three sines at whole-number frequencies. */
    private fun jitter(t: Float, n: Int, seed: Float): Float =
        0.55f * sin(TAU * n * t + seed) +
            0.3f * sin(TAU * (2 * n + 1) * t + seed * 2.3f) +
            0.15f * sin(TAU * (3 * n + 2) * t + seed * 4.1f)

    companion object {
        /** All color-matrix effects at loop time [t], or null when nothing changes the colors. */
        fun colorFilter(c: ColorSettings, t: Float): ColorMatrixColorFilter? {
            if (!c.on) return null
            val cm = ColorMatrix()
            var any = false
            if (c.saturation != 0f) {
                cm.postConcat(ColorMatrix().apply { setSaturation(1f + c.saturation) }); any = true
            }
            if (c.contrast != 0f || c.brightness != 0f) {
                val k = if (c.contrast >= 0) 1f + c.contrast * 1.5f else 1f + c.contrast * 0.9f
                val off = 128f * (1f - k) + c.brightness * 110f
                cm.postConcat(scaleOffset(k, off)); any = true
            }
            if (c.hueCycle.on && c.hueCycle.amount > 0f) {
                val deg = 360f * c.hueCycle.speed * t
                cm.postConcat(lerp(ColorMatrix(), hueRotation(deg), c.hueCycle.amount)); any = true
            }
            if (c.strobe.on && c.strobe.amount > 0f) {
                val f = max(0f, cos(TAU * c.strobe.speed * t)).let { it * it * it * it }
                val a = c.strobe.amount * f
                cm.postConcat(scaleOffset(1f + a * 0.8f, a * 130f)); any = true
            }
            if (c.invert.on && c.invert.amount > 0f) {
                val v = 0.5f - 0.5f * cos(TAU * c.invert.speed * t)
                // a hard flip: a crossfade would pass through flat gray (50 % invert)
                val e = if (v > 0.5f) 1f else 0f
                cm.postConcat(lerp(ColorMatrix(), scaleOffset(-1f, 255f), c.invert.amount * e)); any = true
            }
            return if (any) ColorMatrixColorFilter(cm) else null
        }

        private fun scaleOffset(k: Float, off: Float) = ColorMatrix(
            floatArrayOf(
                k, 0f, 0f, 0f, off,
                0f, k, 0f, 0f, off,
                0f, 0f, k, 0f, off,
                0f, 0f, 0f, 1f, 0f,
            ),
        )

        /** Luminance-preserving hue rotation (the classic SVG feColorMatrix hueRotate). */
        private fun hueRotation(deg: Float): ColorMatrix {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat(); val s = sin(r).toFloat()
            return ColorMatrix(
                floatArrayOf(
                    0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                    0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                    0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }

        private fun lerp(a: ColorMatrix, b: ColorMatrix, f: Float): ColorMatrix {
            val x = a.array; val y = b.array
            return ColorMatrix(FloatArray(20) { x[it] + (y[it] - x[it]) * f })
        }
    }
}
