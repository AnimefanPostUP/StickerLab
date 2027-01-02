package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The effects added after the first set. Each is drawing code shared by both backends: canvas
 * drawing (works on the CPU and in GPU display lists) or a pixel pass ([pixelOp]) that runs on the
 * CPU for both (the GPU backend reads the layer back first, like Bend / Jiggle does).
 */
fun Effects.drawMore(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out = when (m.type) {
    // stylize
    EffectType.HALFTONE -> halftone(m, ctx, c)
    EffectType.DITHER -> dither(m, ctx, c)
    EffectType.RETRO_PALETTE -> retroPalette(m, ctx, c)
    EffectType.EMBOSS -> emboss(m, ctx, c)
    EffectType.SHARPEN -> sharpen(m, ctx, c)
    EffectType.SKETCH -> sketch(m, ctx, c)
    EffectType.TOON -> toon(m, ctx, c)
    EffectType.OIL_PAINT -> oilPaint(m, ctx, c)
    EffectType.CROSSHATCH -> crosshatch(m, ctx, c)
    EffectType.STAINED_GLASS -> stainedGlass(m, ctx, c)
    EffectType.ASCII_ART -> asciiArt(m, ctx, c)
    EffectType.SELF_MOSAIC -> selfMosaic(m, ctx, c)
    EffectType.VISION -> vision(m, ctx, c)
    // material
    EffectType.HOLO_FOIL -> holoFoil(m, ctx, c)
    EffectType.GLITTER -> glitter(m, ctx, c)
    EffectType.CHROME -> chrome(m, ctx, c)
    EffectType.GLASS -> glass(m, ctx, c)
    EffectType.INNER_GLOW -> innerGlow(m, ctx, c)
    EffectType.RIM_LIGHT -> rimLight(m, ctx, c)
    EffectType.EXTRUDE -> extrude(m, ctx, c)
    EffectType.LONG_SHADOW -> longShadow(m, ctx, c)
    EffectType.PAPER_STICKER -> paperSticker(m, ctx, c)
    EffectType.PEEL_CORNER -> peelCorner(m, ctx, c)
    // transitions
    EffectType.DISSOLVE -> dissolve(m, ctx, c)
    EffectType.WIPE -> wipe(m, ctx, c)
    EffectType.SHATTER -> shatter(m, ctx, c)
    EffectType.DISINTEGRATE -> disintegrate(m, ctx, c)
    EffectType.DRAW_ON -> drawOn(m, ctx, c)
    EffectType.SCAN_REVEAL -> scanReveal(m, ctx, c)
    // distort
    EffectType.DRIP -> drip(m, ctx, c)
    EffectType.HEAT_HAZE -> heatHaze(m, ctx, c)
    EffectType.PIXEL_SORT -> pixelSort(m, ctx, c)
    EffectType.DATAMOSH -> datamosh(m, ctx, c)
    EffectType.SLIT_SCAN -> slitScan(m, ctx, c)
    EffectType.FEEDBACK -> feedback(m, ctx, c)
    EffectType.POLAR -> polar(m, ctx, c)
    EffectType.PERSPECTIVE -> perspective(m, ctx, c)
    EffectType.ROLLING_SHUTTER -> rollingShutter(m, ctx, c)
    EffectType.TILE -> tile(m, ctx, c)
    EffectType.DISPLACE -> displace(m, ctx, c)
    // light & weather
    EffectType.GOD_RAYS -> godRays(m, ctx, c)
    EffectType.LIGHTNING -> lightning(m, ctx, c)
    EffectType.FLAME_OUTLINE -> flameOutline(m, ctx, c)
    EffectType.FROST -> frost(m, ctx, c)
    EffectType.SLIME -> slime(m, ctx, c)
    EffectType.WEATHER -> weather(m, ctx, c)
    EffectType.REFLECTION -> reflection(m, ctx, c)
    EffectType.CAUSTICS -> caustics(m, ctx, c)
    EffectType.STARFIELD -> starfield(m, ctx, c)
    // camera
    EffectType.CAMERA_MOVE -> cameraMove(m, ctx, c)
    EffectType.FOCUS_PULL -> focusPull(m, ctx, c)
    EffectType.SCREEN_SHAKE -> screenShake(m, ctx, c)
    EffectType.FILM_DAMAGE -> filmDamage(m, ctx, c)
    EffectType.VHS -> vhs(m, ctx, c)
    EffectType.LIGHT_LEAK -> lightLeak(m, ctx, c)
    EffectType.KEN_BURNS -> kenBurns(m, ctx, c)
    // reactions & memes
    EffectType.EMOTION_MARK -> emotionMark(m, ctx, c)
    EffectType.SYMBOL_POP -> symbolPop(m, ctx, c)
    EffectType.DIZZY -> dizzy(m, ctx, c)
    EffectType.STEAM -> steam(m, ctx, c)
    EffectType.IMPACT_FRAME -> impactFrame(m, ctx, c)
    EffectType.ACTION_BURST -> actionBurst(m, ctx, c)
    EffectType.SUNGLASSES -> sunglasses(m, ctx, c)
    EffectType.LASER_EYES -> laserEyes(m, ctx, c)
    EffectType.BASS_BOOST -> bassBoost(m, ctx, c)
    EffectType.THUMB_SHOCK -> thumbShock(m, ctx, c)
    EffectType.CURSED -> cursed(m, ctx, c)
    EffectType.LOW_RES -> lowRes(m, ctx, c)
    EffectType.BIG_EYES -> bigEyes(m, ctx, c)
    EffectType.REC_FRAME -> recFrame(m, ctx, c)
    EffectType.PHOTO_FRAME -> photoFrame(m, ctx, c)
    EffectType.NODE_FX -> drawNodeFx(m, ctx, c)
    EffectType.GRAB_PASS -> drawGrabPass(m, ctx, c)
    EffectType.MASK -> drawMask(m, ctx, c)
    EffectType.SHADER_FX -> drawShaderFx(m, ctx, c)
    EffectType.MOVE_BLUR, EffectType.MOVE_STREAKS, EffectType.MOVE_SPLIT, EffectType.MOVE_GLOW, EffectType.MOVE_FADE,
    EffectType.STRAIN_COLORS, EffectType.STRAIN_WRINKLES, EffectType.STRAIN_TEAR -> drawNodeFx(WarpFx.nodes(m), ctx, c)
    // text effects work on the letters (TextFx), not here; the fourth set runs on its own engine (GenFxCore.kt)
    else -> drawGen(m, ctx, c)
}

// ---- pixel passes ------------------------------------------------------------------------------

/**
 * A pixel effect: [op] reads the layer's pixels (straight ARGB, w × h) and writes the result into
 * the second array (starts transparent), which is drawn as the effect's result.
 */
inline fun Effects.pixelOp(ctx: EffectContext, c: Canvas, out: Effects.Out = Effects.Out.DRAWN, op: (src: IntArray, dst: IntArray) -> Unit): Effects.Out {
    // borrowed from the [ScratchPool] and given back: the op must not keep them
    val src = readPixels(ctx.layer, ScratchPool.ints(w * h))
    val dst = ScratchPool.ints(w * h).also { it.fill(0) }
    try {
        op(src, dst)
        c.drawBitmap(Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
    } finally {
        ScratchPool.give(src); ScratchPool.give(dst)
    }
    return out
}

/**
 * [pixelOp] with a native pass: the layer's bitmap goes to the native core as it is and the result
 * comes back in a bitmap of its own (no frame arrays on the Java heap). Null = not done (run the
 * Kotlin pass instead).
 */
fun Effects.nativePass(ctx: EffectContext, c: Canvas, f: NativePass): Effects.Out? {
    val layer = readBitmap(ctx.layer) ?: return null.also { NativeCore.passMisses.incrementAndGet() }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    if (!NativeCore.runPass(f.id, f.ints, f.floats, layer, out)) {
        out.recycle()
        NativeCore.passMisses.incrementAndGet()
        return null
    }
    NativeCore.passRuns.incrementAndGet()
    c.drawBitmap(out, 0f, 0f, null)
    return Effects.Out.DRAWN
}

object Px {
    fun a(v: Int) = v ushr 24
    fun r(v: Int) = (v shr 16) and 0xFF
    fun g(v: Int) = (v shr 8) and 0xFF
    fun b(v: Int) = v and 0xFF
    fun argb(a: Int, r: Int, g: Int, b: Int) =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    fun lum(v: Int) = (0.299f * r(v) + 0.587f * g(v) + 0.114f * b(v)) / 255f
    fun withAlpha(v: Int, a: Int) = (a.coerceIn(0, 255) shl 24) or (v and 0xFFFFFF)
    fun lerp(x: Int, y: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        return argb(
            (a(x) + (a(y) - a(x)) * k).roundToInt(), (r(x) + (r(y) - r(x)) * k).roundToInt(),
            (g(x) + (g(y) - g(x)) * k).roundToInt(), (b(x) + (b(y) - b(x)) * k).roundToInt(),
        )
    }

    /** [src] at ([x], [y]) clamped to the picture (0 outside when [clamp] is false). */
    fun at(src: IntArray, w: Int, h: Int, x: Int, y: Int, clamp: Boolean = false): Int {
        if (x in 0 until w && y in 0 until h) return src[y * w + x]
        if (!clamp) return 0
        return src[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
    }

    /** Bilinear sample (straight colors weighted by alpha). */
    fun sample(src: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = floor(x - 0.5f).toInt(); val y0 = floor(y - 0.5f).toInt()
        val fx = x - 0.5f - x0; val fy = y - 0.5f - y0
        var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
        for (j in 0..1) for (i in 0..1) {
            val wt = (if (i == 0) 1f - fx else fx) * (if (j == 0) 1f - fy else fy)
            val v = at(src, w, h, x0 + i, y0 + j)
            val al = a(v) * wt
            sa += al; sr += r(v) * al; sg += g(v) * al; sb += b(v) * al
        }
        if (sa <= 0.001f) return 0
        return argb(sa.roundToInt(), (sr / sa).roundToInt(), (sg / sa).roundToInt(), (sb / sa).roundToInt())
    }

    /**
     * Distance (pixels, chamfer 3-4) of every pixel inside the shape (alpha ≥ 128) to the nearest
     * pixel outside it; 0 outside. [outside] = the other way round: distance of outside pixels to the shape.
     */
    fun distance(src: IntArray, w: Int, h: Int, outside: Boolean = false, cap: Float = 1e6f): FloatArray {
        val big = 1e6f
        val d = FloatArray(w * h) { i -> if ((a(src[i]) >= 128) != outside) big else 0f }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (d[i] == 0f) continue
            var v = d[i]
            if (x > 0) v = min(v, d[i - 1] + 1f)
            if (y > 0) {
                v = min(v, d[i - w] + 1f)
                if (x > 0) v = min(v, d[i - w - 1] + 1.414f)
                if (x < w - 1) v = min(v, d[i - w + 1] + 1.414f)
            }
            // the frame's edge counts as outside
            if (!outside) v = min(v, min(min(x, y), min(w - 1 - x, h - 1 - y)) + 1f)
            d[i] = v
        }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) {
            val i = y * w + x
            if (d[i] == 0f) continue
            var v = d[i]
            if (x < w - 1) v = min(v, d[i + 1] + 1f)
            if (y < h - 1) {
                v = min(v, d[i + w] + 1f)
                if (x < w - 1) v = min(v, d[i + w + 1] + 1.414f)
                if (x > 0) v = min(v, d[i + w - 1] + 1.414f)
            }
            d[i] = min(v, cap)
        }
        return d
    }

    /** A box blur of [v] (radius [r], twice: about Gaussian). */
    fun blur(v: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        if (r < 1) return v
        val out = v.copyOf()
        val tmp = FloatArray(max(w, h))
        repeat(2) {
            for (y in 0 until h) {
                var sum = 0f
                for (k in -r..r) sum += out[y * w + k.coerceIn(0, w - 1)]
                for (x in 0 until w) {
                    tmp[x] = sum / (2 * r + 1)
                    sum += out[y * w + (x + r + 1).coerceIn(0, w - 1)] - out[y * w + (x - r).coerceIn(0, w - 1)]
                }
                for (x in 0 until w) out[y * w + x] = tmp[x]
            }
            for (x in 0 until w) {
                var sum = 0f
                for (k in -r..r) sum += out[k.coerceIn(0, h - 1) * w + x]
                for (y in 0 until h) {
                    tmp[y] = sum / (2 * r + 1)
                    sum += out[(y + r + 1).coerceIn(0, h - 1) * w + x] - out[(y - r).coerceIn(0, h - 1) * w + x]
                }
                for (y in 0 until h) out[y * w + x] = tmp[y]
            }
        }
        return out
    }

    /** Luminance of every pixel (0..1, 0 where transparent when [alphaWeighted]). */
    fun lums(src: IntArray, alphaWeighted: Boolean = false) = FloatArray(src.size) { i ->
        val v = src[i]
        if (alphaWeighted) lum(v) * a(v) / 255f else lum(v)
    }

    /** Sobel gradient magnitude of [v] (w × h). */
    fun edges(v: FloatArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(w * h)
        fun s(x: Int, y: Int) = v[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        for (y in 0 until h) for (x in 0 until w) {
            val gx = s(x + 1, y - 1) + 2 * s(x + 1, y) + s(x + 1, y + 1) - s(x - 1, y - 1) - 2 * s(x - 1, y) - s(x - 1, y + 1)
            val gy = s(x - 1, y + 1) + 2 * s(x, y + 1) + s(x + 1, y + 1) - s(x - 1, y - 1) - 2 * s(x, y - 1) - s(x + 1, y - 1)
            out[y * w + x] = sqrt(gx * gx + gy * gy)
        }
        return out
    }

    /** Smooth value noise 0..1 at ([x], [y]) (cells of 1), [seed] picks the pattern. */
    fun noise(x: Float, y: Float, seed: Int = 0): Float {
        val x0 = floor(x).toInt(); val y0 = floor(y).toInt()
        val fx = x - x0; val fy = y - y0
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = hash01(x0, y0, seed); val b = hash01(x0 + 1, y0, seed)
        val c = hash01(x0, y0 + 1, seed); val d = hash01(x0 + 1, y0 + 1, seed)
        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy
    }

    /** Three octaves of [noise]. */
    fun fbm(x: Float, y: Float, seed: Int = 0): Float =
        (noise(x, y, seed) * 0.57f + noise(x * 2.03f, y * 2.03f, seed + 7) * 0.29f + noise(x * 4.1f, y * 4.1f, seed + 13) * 0.14f)
}

/** Visibility of a transition at loop time [t]: comes in, holds, goes out ([speed] times per loop). */
fun revealOf(t: Float, speed: Int, hold: Float): Pair<Float, Boolean> {
    val u = frac(t * speed.coerceAtLeast(1))
    val hh = hold.coerceIn(0f, 0.9f)
    val travel = (1f - hh) / 2f
    return when {
        u < travel -> (u / travel).let { it * it * (3 - 2 * it) } to true
        u < travel + hh -> 1f to true
        else -> (1f - (u - travel - hh) / travel).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) } to false
    }
}

fun colorArgb(c: Int, alpha: Float): Int = Color.argb((Color.alpha(c) * alpha.coerceIn(0f, 1f)).roundToInt(), Color.red(c), Color.green(c), Color.blue(c))

/** The effect's anchor, or the top center of the element (where reactions go by default). */
fun Effects.topAnchor(ctx: EffectContext, m: Effect, down: Float = 0f): android.graphics.PointF =
    if (m.anchor.mode == com.subspace.stickerlab.data.AnchorMode.DEFAULT) android.graphics.PointF(ctx.center.x, ctx.bounds.top + ctx.bounds.height() * down)
    else ctx.anchor(m.anchor) ?: android.graphics.PointF(ctx.center.x, ctx.bounds.top)
