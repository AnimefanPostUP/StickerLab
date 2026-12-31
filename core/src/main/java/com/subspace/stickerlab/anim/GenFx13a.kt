package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * The thirteenth set, part a (27): screen lights (the Screen space tab): shadows, signals, lamps,
 * stage and night lights. Helpers in GenFx12a.kt.
 */

/** A pool of [col] light over the element only (not the empty screen). */
private fun a13Pool(c: Canvas, p: Paint, r: RectF, x: Float, y: Float, rad: Float, col: Int, a: Float) {
    if (a <= 0.003f) return
    radGrad(p, x, y, rad, intArrayOf(col and 0xFFFFFF or (ink(a) shl 24), col and 0xFFFFFF))
    p.blendMode = BlendMode.SRC_ATOP
    c.drawRect(r, p)
    p.shader = null
}

/** The scene lit: [dark] of its own light kept, plus [lit] of [lc]. */
private fun a13Lit(dark: Float, lit: Float, lc: Int): ColorMatrix {
    val r = ((lc shr 16) and 0xFF) / 255f; val g = ((lc shr 8) and 0xFF) / 255f; val b = (lc and 0xFF) / 255f
    return scaleCm(dark + lit * r, dark + lit * g, dark + lit * b)
}

private fun a13Sat(s: Float) = ColorMatrix().apply { setSaturation(s) }

private fun a13Mul(a: ColorMatrix, b: ColorMatrix) = ColorMatrix(a).apply { postConcat(b) }

fun GenReg.thirteenthFxA() {
    val L = EffectGroup.LIGHT

    fx(
        EffectType.SHADOW_PUPPET, "Shadow puppets", L,
        "Hand shadows cast over the screen by a projector lamp: a flapping bird, a barking dog or a rabbit wiggling its ears.",
        listOf(ch("shape", "Shape", 0, "Bird", "Dog", "Rabbit", "Snail"), amount("Darkness", 0.85f), size("Size", 0.5f), speed("Moves / loop", 1, 6, 2), f("x", "Across", 0f, 1f, 0.5f), f("y", "Up / down", 0f, 1f, 0.5f).down(), b("flip", "Mirrored", false)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val sc = col("color")
            radGrad(p, r.centerX(), r.centerY(), max(r.width(), r.height()) * 0.6f, intArrayOf(withA(col("light"), ink(0.35f)), withA(col("light"), 0)))
            c.drawRect(r, p); p.shader = null
            val s = mn * (0.2f + 0.3f * p("size"))
            val px = r.centerX() + (p("x") - 0.5f) * r.width() + osc(1) * r.width() * 0.08f; val py = r.centerY() + (p("y") - 0.5f) * r.height() + osc(1, 0.25f) * r.height() * 0.05f
            fill(p, withA(sc, ink(amt))); p.maskFilter = BlurMaskFilter(max(0.5f, s * 0.03f), BlurMaskFilter.Blur.NORMAL)
            c.save(); c.translate(px, py); c.scale(if (p("flip") > 0.5f) -s else s, s)
            when (i("shape")) {
                0 -> {
                    val flap = osc(n * 2)
                    for (side in intArrayOf(-1, 1)) {
                        c.drawPath(Path().apply { moveTo(-0.2f * side, 0f); lineTo(side * 1.1f, -0.7f * flap - 0.1f); lineTo(side * 0.8f, 0.15f); close() }, p)
                    }
                    c.drawOval(-0.5f, -0.15f, 0.5f, 0.15f, p); c.drawCircle(0.55f, -0.08f, 0.16f, p)
                    c.drawPath(Path().apply { moveTo(0.68f, -0.12f); lineTo(0.95f, -0.04f); lineTo(0.68f, 0.0f); close() }, p)
                    c.drawRect(-0.15f, 0.1f, 0.15f, 2.5f, p)
                }
                1 -> {
                    val open = (0.5f + 0.5f * osc(n * 3)) * 25f
                    c.drawOval(-0.45f, -0.35f, 0.3f, 0.3f, p)
                    c.drawRoundRect(0.1f, -0.22f, 0.9f, 0.03f, 0.08f, 0.08f, p)
                    c.save(); c.rotate(open, 0.15f, 0.06f); c.drawRoundRect(0.1f, 0.04f, 0.8f, 0.18f, 0.06f, 0.06f, p); c.restore()
                    c.drawPath(Path().apply { moveTo(-0.3f, -0.25f); lineTo(-0.1f, -0.8f); lineTo(0.05f, -0.28f); close() }, p)
                    c.drawRect(-0.4f, 0.1f, 0.15f, 2.5f, p)
                }
                3 -> {
                    c.drawRoundRect(-0.75f, 0.12f, 0.6f, 0.36f, 0.12f, 0.12f, p)
                    c.drawCircle(-0.2f, -0.12f, 0.36f, p); c.drawCircle(0.52f, 0.1f, 0.18f, p)
                    for (side in intArrayOf(0, 1)) {
                        c.save(); c.rotate(14f * side + 10f * osc(n * 2, side * 0.3f), 0.55f, 0f)
                        c.drawRect(0.52f, -0.5f, 0.57f, 0f, p); c.drawCircle(0.545f, -0.52f, 0.07f, p); c.restore()
                    }
                    c.drawRect(-0.35f, 0.3f, 0.05f, 2.5f, p)
                }
                else -> {
                    c.drawOval(-0.35f, -0.25f, 0.35f, 0.35f, p)
                    for (side in intArrayOf(-1, 1)) {
                        c.save(); c.rotate(side * (10f + 12f * osc(n * 2, if (side > 0) 0.3f else 0f)), side * 0.12f, -0.2f)
                        c.drawOval(side * 0.12f - 0.1f, -1.05f, side * 0.12f + 0.1f, -0.15f, p); c.restore()
                    }
                    c.drawRect(-0.2f, 0.2f, 0.2f, 2.5f, p)
                }
            }
            c.restore(); p.maskFilter = null; true
        },
        colors = listOf(col("color", "Shadow", 0xFF0E0C0A), col("light", "Lamp light", 0xFFFFF0C8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.COPIER_SCAN, "Copier scan", L,
        "A bright scanner light bar sweeps across the screen under the lid, lighting up what it passes, then slides back.",
        listOf(amount(def = 0.8f), size("Bar width", 0.3f), speed("Scans / loop", 1, 6, 1), ch("dir", "Sweeps", 0, "Left to right", "Top to bottom")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val lc = col("color")
            val pos = if (q < 0.75f) q / 0.75f else 1f - (q - 0.75f) / 0.25f
            val down = i("dir") == 1
            // swept downward: the same bar, drawn on the screen turned by a quarter
            val a = if (!down) r else RectF(r.centerX() - r.height() / 2f, r.centerY() - r.width() / 2f, r.centerX() + r.height() / 2f, r.centerY() + r.width() / 2f)
            val x = lerp(a.left - a.width() * 0.05f, a.right + a.width() * 0.05f, pos)
            val bw = a.width() * (0.02f + p("size") * 0.08f)
            lay(c, p, cm = scaleCm(1f - 0.25f * amt, 1f - 0.25f * amt, 1f - 0.25f * amt))
            c.save(); if (down) c.rotate(90f, r.centerX(), r.centerY())
            linGrad(p, x - bw * 4f, 0f, x + bw * 4f, 0f, intArrayOf(withA(lc, 0), withA(lc, ink(0.6f * amt)), withA(lc, 0)))
            p.blendMode = BlendMode.SRC_ATOP; c.drawRect(x - bw * 4f, a.top, x + bw * 4f, a.bottom, p)
            linGrad(p, x - bw, 0f, x + bw, 0f, intArrayOf(withA(lc, 0), withA(col("core"), ink(amt)), withA(lc, 0)))
            p.blendMode = BlendMode.PLUS; c.drawRect(x - bw, a.top, x + bw, a.bottom, p)
            p.shader = null; c.restore(); true
        },
        colors = listOf(col("color", "Light", 0xFFB8FFD8), col("core", "Core", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.TRAFFIC_LIGHT, "Traffic light glow", L,
        "An off-screen traffic light lights the scene red, then amber, then green, over and over.",
        listOf(amount(def = 0.7f), f("x", "Light from", 0f, 1f, 0.15f), speed("Cycles / loop", 1, 6, 1), f("height", "Light height", 0f, 1f, 0f).down(), ch("order", "Order", 0, "Red, amber, green", "Green, amber, red", "Red and green", "Amber blinking"), f("dark", "Dark around it", 0f, 1f, 0.55f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val ph = (step(3 * n) % 3).let { when (i("order")) { 1 -> 2 - it; 2 -> if (fr(n * t) < 0.5f) 0 else 2; 3 -> 1; else -> it } }; val q = fr(3f * n * t)
            val lc = col(when (ph) { 0 -> "red"; 1 -> "amber"; else -> "green" })
            val blink = if (i("order") == 3) (if (q < 0.5f) 1f else 0f) else if (ph == 1) 0.85f + 0.15f * cos(TAU * q * 4f) else 1f
            val dark = 1f - amt * p("dark")
            lay(c, p, cm = a13Lit(dark, (1f - dark) * 0.9f * blink, lc))
            a13Pool(c, p, r, r.left + p("x") * r.width(), r.top + p("height") * r.height(), max(r.width(), r.height()) * 0.9f, lc, 0.45f * amt * blink)
            true
        },
        colors = listOf(col("red", "Stop", 0xFFFF2A1A), col("amber", "Wait", 0xFFFFA51A), col("green", "Go", 0xFF2AFF6A)), clip = false,
    )
    fx(
        EffectType.TRAIN_SHADOWS, "Train window shadows", L,
        "Seen from a moving train: shadows of poles flick past fast while the light swells and dips more slowly.",
        listOf(amount(def = 0.6f), n("count", "Poles", 1, 6, 2, TrackHint.PLAIN), size("Pole width", 0.3f), speed("Passes / loop", 1, 8, 3), ang("angle", "Lean", 8f), f("soft", "Soft edges", 0f, 1f, 0.6f, TrackHint.SOFTNESS), f("uneven", "Uneven gaps", 0f, 1f, 0f)),
        draw { c, p ->
            val r = scr(); val np = i("count"); val bw = r.width() * (0.03f + p("size") * 0.12f); val d = hypot(r.width(), r.height())
            val dim = amt * 0.18f * (0.5f + 0.5f * osc(n, 0.1f))
            fill(p, withA(col("color"), ink(dim))); c.drawRect(r, p)
            c.save(); c.rotate(p("angle"), r.centerX(), r.centerY())
            for (k in 0 until np) {
                val f = fr(n * 4f * t + (k + p("uneven") * 0.8f * (hash(k, 65) - 0.5f)) / np)
                val x = lerp(r.right + bw * 2f, r.left - bw * 2f, f)
                linGrad(p, x - bw, 0f, x + bw, 0f, intArrayOf(0, withA(col("color"), ink(amt * 0.7f)), withA(col("color"), ink(amt * 0.7f)), 0), floatArrayOf(0f, 0.5f * p("soft"), 1f - 0.5f * p("soft"), 1f))
                c.drawRect(x - bw, r.centerY() - d, x + bw, r.centerY() + d, p)
            }
            c.restore(); p.shader = null; true
        },
        colors = listOf(col("color", "Shadow", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CLOUD_SHADOWS, "Cloud shadows", L,
        "The soft shadows of big clouds drift slowly across the scene.",
        listOf(amount(def = 0.55f), size("Cloud size", 0.5f), f("cover", "Cover", 0f, 1f, 0.5f), speed("Drifts / loop", 1, 4, 1), seed(), f("stretch", "Wind stretch", 0f, 3f, 0f), f("soft", "Edge softness", 0.25f, 4f, 1f, TrackHint.SOFTNESS)),
        field(160) {
            if (amt <= 0f) return@field null
            val sc = u * (0.15f + p("size") * 0.5f); val th = 0.65f - p("cover") * 0.35f; val cc = col("color"); val sx = sc * (1f + p("stretch")); val sf = p("soft")
            FieldFn { x, y ->
                val v = loopNoise(x / sx, y / sc, n, 1.2f)
                val k = sm(th - 0.06f * sf, th + 0.08f * sf, v) * amt * 0.6f
                withA(cc, ink(k))
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF0A1530)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RAINY_WINDOW, "Rainy window light", L,
        "Cool light through a rainy window: shadows of drops and trickles run down over the scene.",
        listOf(amount(def = 0.6f), n("count", "Drops", 10, 120, 45, TrackHint.PLAIN), size("Drop size", 0.4f), speed("Runs / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("slant", "Wind slant", -1f, 1f, 0f)),
        draw { c, p ->
            val r = scr(); val ds = u * (0.008f + p("size") * 0.025f)
            lay(c, p, cm = scaleCm(1f - 0.2f * amt, 1f - 0.1f * amt, 1f + 0.05f * amt))
            for (k in 0 until i("count")) {
                val run = k % 3 == 0
                val y = r.top + fr(hash(k, 2) + (if (run) n * (1 + k % 2) * t else 0f)) * r.height()
                val x = r.left + hash(k, 1) * r.width() + p("slant") * 0.5f * (y - r.centerY())
                val rr = ds * (0.5f + hash(k, 3))
                if (run) {
                    stroke(p, withA(col("color"), ink(amt * 0.25f)), rr * 0.4f); p.blendMode = BlendMode.SRC_ATOP
                    c.drawLine(x - p("slant") * 0.1f * r.height(), y - r.height() * 0.2f, x, y, p)
                }
                fill(p, withA(col("color"), ink(amt * 0.4f))); p.blendMode = BlendMode.SRC_ATOP; c.drawCircle(x, y, rr, p)
                fill(p, withA(col("glint"), ink(amt * 0.5f))); p.blendMode = BlendMode.SRC_ATOP; c.drawCircle(x - rr * 0.3f, y + rr * 0.3f, rr * 0.35f, p)
            }
            true
        },
        colors = listOf(col("color", "Shade", 0xFF000814), col("glint", "Glint", 0xFFE8F4FF)), clip = false,
    )
    fx(
        EffectType.LOW_HEALTH, "Low health", L,
        "Game low health: the edges of the screen throb red with a double heartbeat while the colors drain.",
        listOf(amount(def = 0.7f), f("drain", "Drain colors", 0f, 1f, 0.5f), speed("Beats / loop", 1, 8, 2), ch("beat", "Rhythm", 0, "Heartbeat", "Single throb", "Triple"), f("reach", "Reach inward", 0f, 1f, 0.5f)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val lc = col("color")
            fun pk(cc: Float) = exp(-((q - cc) / 0.045f).let { it * it })
            val b = when (i("beat")) {
                1 -> pk(0.1f)
                2 -> max(pk(0.06f), max(0.8f * pk(0.22f), 0.6f * pk(0.38f)))
                else -> max(pk(0.06f), 0.7f * pk(0.24f))
            }
            val inner = (0.55f + (0.5f - p("reach")) * 0.8f - 0.15f * b).coerceIn(0f, 0.95f)
            lay(c, p, cm = a13Sat(1f - p("drain") * 0.7f))
            radGrad(
                p, r.centerX(), r.centerY(), hypot(r.width(), r.height()) * 0.55f,
                intArrayOf(0, 0, withA(lc, ink(amt * (0.45f + 0.45f * b)))), floatArrayOf(0f, inner, 1f),
            )
            c.drawRect(r, p); p.shader = null; true
        },
        colors = listOf(col("color", "Blood", 0xFFD0001C)), clip = false,
    )
    fx(
        EffectType.LAVA_LAMP, "Lava lamp glow", L,
        "Slow, morphing blobs of warm colored light float up and down over the scene, like a lava lamp's glow.",
        listOf(amount(def = 0.55f), n("count", "Blobs", 2, 10, 5, TrackHint.PLAIN), size("Blob size", 0.5f), speed("Floats / loop", 1, 4, 1), seed(), f("hue", "Hue shift", 0f, 1f, 0f), f("range", "Color range", 0f, 1f, 0.22f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val mn = min(r.width(), r.height()); val s0 = mn * (0.12f + p("size") * 0.25f)
            for (k in 0 until i("count")) {
                val hue = fr(0.92f + p("hue") + hash(k, 1) * p("range"))
                val cc = fromHsv(hue, 0.85f, 1f)
                val x = r.left + (0.15f + 0.7f * hash(k, 2)) * r.width() + osc(n, hash(k, 3)) * r.width() * 0.08f
                val y = r.centerY() + osc(n, hash(k, 4)) * r.height() * 0.38f
                for (j in 0..1) {
                    val rr = s0 * (0.6f + 0.4f * hash(k, 5)) * (0.85f + 0.15f * osc(n * 2, hash(k, j + 6)))
                    val ox = x + (j - 0.5f) * rr * 0.6f * osc(n, hash(k, 8)); val oy = y + (j - 0.5f) * rr * 0.5f
                    radGrad(p, ox, oy, rr, intArrayOf(withA(cc, ink(amt * 0.45f)), withA(cc, ink(amt * 0.25f)), withA(cc, 0)), floatArrayOf(0f, 0.5f, 1f))
                    c.drawCircle(ox, oy, rr, p)
                }
            }
            p.shader = null; true
        },
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.DANCE_FLOOR, "Dance floor", L,
        "A lit-up tiled dance floor along the bottom flashes colors to the beat and lights the scene from below.",
        listOf(amount(def = 0.7f), size("Floor height", 0.4f), n("cols", "Tiles across", 4, 16, 8, TrackHint.PLAIN), speed("Beats / loop", 1, 16, 4), seed(), n("rows", "Tile rows", 1, 6, 2, TrackHint.PLAIN), ch("pattern", "Pattern", 0, "Random", "Checker", "Columns")),
        draw { c, p ->
            val r = scr(); val beat = step(n) % n; val q = fr(n * t)
            lay(c, p)
            val fh = r.height() * (0.08f + p("size") * 0.2f); val cols = i("cols"); val rows = i("rows"); val pattern = i("pattern")
            val hue = hash(beat, 9); val gc = fromHsv(hue, 0.8f, 1f); val flash = 0.6f + 0.4f * (1f - q)
            linGrad(p, 0f, r.bottom, 0f, r.top + r.height() * 0.3f, intArrayOf(withA(gc, ink(amt * 0.5f * flash)), withA(gc, 0)))
            p.blendMode = BlendMode.SRC_ATOP; c.drawRect(r, p); p.shader = null
            val tw = r.width() / cols; val th = fh / rows; val gap = max(1f, tw * 0.06f)
            for (j in 0 until rows) for (k in 0 until cols) {
                val on = when (pattern) { 1 -> (k + j + beat) % 2 == 0; 2 -> (k + beat) % 3 == 0; else -> hash(k, j, beat) < 0.6f }
                val cc = fromHsv(fr(hue + hash(k, j, beat + 31) * 0.5f), 0.85f, if (on) 1f else 0.25f)
                val x0 = r.left + k * tw; val y0 = r.bottom - fh + j * th
                fill(p, withA(cc, ink(0.35f + 0.6f * amt * (if (on) flash else 1f)))); c.drawRect(x0 + gap / 2f, y0 + gap / 2f, x0 + tw - gap / 2f, y0 + th - gap / 2f, p)
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.CROWD_LIGHTS, "Crowd lights", L,
        "A concert crowd holds up glowing phone lights that sway together along the bottom of the screen.",
        listOf(amount(def = 0.8f), n("count", "Lights", 4, 40, 14, TrackHint.PLAIN), b("arms", "Arms", true), speed("Sways / loop", 1, 6, 2), seed(), lineW(), lineSoft(), f("reach", "Arm length", 0.3f, 2f, 1f, TrackHint.HEIGHT), b("rainbow", "Rainbow lights", false)),
        draw { c, p ->
            val r = scr(); val cnt = i("count"); val lc = col("color"); val ac = col("arm"); val mn = min(r.width(), r.height())
            val len = r.height() * 0.28f * p("reach"); val rb = p("rainbow") > 0.5f; val gl = mn * 0.05f
            for (k in 0 until cnt) {
                val bx = r.left + (k + 0.5f + (hash(k, 1) - 0.5f) * 0.6f) / cnt * r.width()
                val by = r.bottom + len * 0.15f
                val ang = (12f * osc(n, k * 0.04f) + (hash(k, 2) - 0.5f) * 10f) * PIF / 180f
                val l = len * (0.7f + 0.5f * hash(k, 3))
                val hx = bx + sin(ang) * l; val hy = by - cos(ang) * l
                if (p("arms") > 0.5f) { stroke(p, ac, mn * 0.025f); c.drawLine(bx, by, hx, hy, p) }
                val tw = 0.75f + 0.25f * osc(n * 2, hash(k, 4))
                val gc = if (rb) fromHsv(hash(k, 5), 0.6f, 1f) else lc
                radGrad(p, hx, hy, gl, intArrayOf(withA(gc, ink(amt * 0.6f * tw)), withA(gc, 0))); c.drawCircle(hx, hy, gl, p)
                fill(p, withA(-1, ink(amt * tw))); c.drawCircle(hx, hy, gl * 0.18f, p)
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Lights", 0xFFEAF2FF), col("arm", "Arms", 0xFF0C0C12)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LIGHT_PAINTING, "Light painting", L,
        "Long-exposure light painting: a glowing point loops across the screen, leaving a fading squiggly trail of light.",
        listOf(amount(def = 0.85f), n("count", "Trails", 1, 3, 2, TrackHint.PLAIN), f("length", "Trail length", 0.05f, 0.9f, 0.4f, TrackHint.WIDTH), b("rainbow", "Rainbow", true), speed("Loops / loop", 1, 4, 1), lineW(), lineSoft(), ch("shape", "Path", 0, "Scribble", "Circles", "Figure eight", "Hearts"), f("scale", "Figure size", 0.3f, 1.3f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val lc = col("color"); val rb = p("rainbow") > 0.5f; val segs = 60; val shape = i("shape"); val ax = r.width() * 0.38f * p("scale"); val ay = r.height() * 0.35f * p("scale"); val lw = max(1.5f, u * 0.006f)
            for (k in 0 until i("count")) {
                val fa = 2 + k; val fb = 3 + k * 2; val ph = k * 0.3f
                val ring = min(ax, ay) * (1f - 0.25f * k)
                fun px(s: Float) = r.centerX() + when (shape) {
                    1 -> ring * cos(TAU * (s + ph))
                    2 -> ax * (1f - 0.25f * k) * sin(TAU * (s + ph))
                    3 -> sin(TAU * (s + ph)).let { ring * it * it * it }
                    else -> ax * sin(TAU * (fa * s + ph))
                }
                fun py(s: Float) = r.centerY() + when (shape) {
                    1 -> ring * sin(TAU * (s + ph))
                    2 -> ay * (1f - 0.25f * k) * sin(TAU * 2f * (s + ph))
                    3 -> { val a = TAU * (s + ph); -ring * (13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)) / 16f }
                    else -> ay * sin(TAU * (fb * s) + k)
                }
                for (j in 0 until segs) {
                    val s0 = n * t - j * p("length") / segs; val s1 = s0 - p("length") / segs
                    val a = amt * (1f - j.toFloat() / segs)
                    val cc = if (rb) fromHsv(fr(s0 * 2f + k * 0.33f), 0.85f, 1f) else lc
                    stroke(p, withA(cc, ink(a * 0.25f)), lw * 4f); c.drawLine(px(s0), py(s0), px(s1), py(s1), p)
                    stroke(p, withA(cc, ink(a)), lw); c.drawLine(px(s0), py(s0), px(s1), py(s1), p)
                }
                val s = n * t
                radGrad(p, px(s), py(s), lw * 6f, intArrayOf(withA(-1, ink(amt)), withA(lc, 0))); c.drawCircle(px(s), py(s), lw * 6f, p)
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Light", 0xFFFFB13D)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_GRID, "Laser grid", L,
        "Red security lasers criss-cross the screen and slowly slide, glowing in the haze, with bright dots where they meet the edges.",
        listOf(amount(def = 0.8f), n("count", "Beams", 2, 16, 6, TrackHint.PLAIN), f("haze", "Haze", 0f, 1f, 0.3f), speed("Slides / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("angle", "Beam angle", 0f, 80f, 18f, TrackHint.ANGLE, "%.0f°"), f("spread", "Angle spread", 0f, 40f, 20f), f("drift", "Slide range", 0f, 0.5f, 0.12f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = frame; val v = seen ?: frame; val lc = col("color"); val lw = max(1f, u * 0.003f); val nb = i("count")
            if (p("haze") > 0f) { fill(p, withA(lc, ink(p("haze") * 0.08f))); c.drawRect(v, p) }
            c.save(); c.clipRect(v)
            for (k in 0 until nb) {
                val dir = if (k % 2 == 0) 1f else -1f
                val ang = dir * (p("angle") + p("spread") * hash(k, 1)) * PIF / 180f
                val y0 = r.top + (0.1f + 0.8f * hash(k, 2)) * r.height() + osc(n, hash(k, 3)) * r.height() * p("drift")
                // placed by the frame, run on to the edges of what is seen
                val yl = y0 + tan(ang) * (v.left - r.centerX()); val yr = y0 + tan(ang) * (v.right - r.centerX())
                stroke(p, withA(lc, ink(amt * 0.25f)), lw * 6f); c.drawLine(v.left, yl, v.right, yr, p)
                stroke(p, withA(lc, ink(amt)), lw); c.drawLine(v.left, yl, v.right, yr, p)
                for ((ex, ey) in listOf(v.left to yl, v.right to yr)) {
                    radGrad(p, ex, ey, lw * 8f, intArrayOf(withA(-1, ink(amt)), withA(lc, 0))); c.drawCircle(ex, ey, lw * 8f, p)
                }
            }
            c.restore(); p.shader = null; true
        },
        colors = listOf(col("color", "Laser", 0xFFFF1A1A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.ECLIPSE, "Eclipse", L,
        "The moon slides over the sun: the scene darkens, a glowing corona rings the black disc, then the light returns.",
        listOf(amount(def = 0.85f), size("Sun size", 0.4f), b("sun", "Show the sun", true), speed("Eclipses / loop", 1, 4, 1), f("x", "Sun across", 0f, 1f, 0.72f), f("y", "Sun height", 0f, 1f, 0.22f).down()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val mn = min(r.width(), r.height())
            val sr = mn * (0.04f + p("size") * 0.1f); val sx = r.left + r.width() * p("x"); val sy = r.top + r.height() * p("y")
            val d = lerp(-2.4f, 2.4f, q) * sr
            val cover = cl(1f - abs(d) / (2f * sr)); val dark = cover * cover * amt
            lay(c, p, cm = scaleCm(1f - dark * 0.85f, 1f - dark * 0.82f, 1f - dark * 0.7f))
            if (p("sun") > 0.5f) {
                radGrad(p, sx, sy, sr * 3f, intArrayOf(withA(0xFFFFF2C0.toInt(), ink(0.7f * (1f - cover * 0.8f))), withA(0xFFFFC060.toInt(), 0)))
                p.blendMode = BlendMode.PLUS; c.drawCircle(sx, sy, sr * 3f, p)
                fill(p, col("color")); p.blendMode = BlendMode.PLUS; c.drawCircle(sx, sy, sr, p)
                if (cover > 0.85f) {
                    val k = sm(0.85f, 1f, cover)
                    radGrad(p, sx, sy, sr * 1.8f, intArrayOf(0, 0, withA(0xFFDDEBFF.toInt(), ink(k)), withA(0xFFDDEBFF.toInt(), 0)), floatArrayOf(0f, 0.5f, 0.6f, 1f))
                    p.blendMode = BlendMode.PLUS; c.drawCircle(sx, sy, sr * 1.8f, p)
                }
                p.shader = null
                fill(p, col("moon")); c.drawCircle(sx + d, sy + d * 0.15f, sr * 1.02f, p)
            }
            true
        },
        colors = listOf(col("color", "Sun", 0xFFFFF8E0), col("moon", "Moon", 0xFF0A0A10)), clip = false,
    )
    fx(
        EffectType.MATCH_LIGHT, "Match light", L,
        "In the dark a match strikes with a flare, burns with a warm flicker that lights the scene, then goes out in a wisp of smoke.",
        listOf(amount("Darkness", 0.85f), f("x", "Match across", 0f, 1f, 0.72f), b("match", "Show the match", true), speed("Matches / loop", 1, 4, 1), lineW(), lineSoft(), f("y", "Match height", 0f, 1f, 0.66f).down()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val lc = col("color"); val mn = min(r.width(), r.height())
            val fl = 0.85f + 0.15f * tnoise(16, 0.4f)
            val light = when {
                q < 0.06f -> 0f
                q < 0.12f -> 1.6f * (1f - (q - 0.06f) / 0.06f) + sm(0.06f, 0.12f, q)
                q < 0.8f -> fl
                q < 0.86f -> fl * (1f - sm(0.8f, 0.86f, q))
                else -> 0f
            }
            val dark = 1f - amt * 0.9f
            lay(c, p, cm = a13Lit(dark, (1f - dark) * light, lc))
            val mx = r.left + p("x") * r.width(); val my = r.top + r.height() * p("y")
            a13Pool(c, p, r, mx, my, mn * 0.9f, lc, 0.35f * min(1f, light))
            if (p("match") > 0.5f) {
                stroke(p, 0xFF6B4423.toInt(), mn * 0.015f); c.drawLine(mx, my, mx + mn * 0.06f, my + mn * 0.22f, p)
                if (light > 0.02f) {
                    val fs = mn * 0.035f * min(1.6f, light)
                    radGrad(p, mx, my - fs * 0.5f, fs * 4f, intArrayOf(withA(lc, ink(0.7f * min(1f, light))), withA(lc, 0)))
                    p.blendMode = BlendMode.PLUS; c.drawCircle(mx, my - fs * 0.5f, fs * 4f, p); p.shader = null
                    fill(p, 0xFFFFE9A8.toInt())
                    c.drawPath(Path().apply { moveTo(mx, my - fs * 1.8f); quadTo(mx + fs * 0.7f, my - fs * 0.2f, mx, my + fs * 0.3f); quadTo(mx - fs * 0.7f, my - fs * 0.2f, mx, my - fs * 1.8f); close() }, p)
                } else if (q >= 0.86f) {
                    val k = (q - 0.86f) / 0.14f
                    stroke(p, withA(0xFFBBBBBB.toInt(), ink(0.5f * (1f - k))), mn * 0.006f)
                    val path = Path(); path.moveTo(mx, my)
                    for (j in 1..10) { val f = j / 10f; path.lineTo(mx + sin(f * 7f + k * 6f) * mn * 0.02f, my - f * mn * 0.25f * (0.4f + k)) }
                    c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Flame", 0xFFFFA040)), clip = false,
    )
    fx(
        EffectType.STREETLAMP, "Flickering streetlamp", L,
        "A failing sodium streetlamp overhead flickers, its orange pool of light coming and going in the dark.",
        listOf(amount("Darkness", 0.8f), size("Light pool", 0.5f), f("fail", "Failing", 0f, 1f, 0.5f), b("lamp", "Show the lamp", true), speed("Flickers", 1, 16, 6), seed(), f("x", "Lamp across", 0f, 1f, 0.5f)),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val st = step(n * 4) % (n * 4); val h0 = hash(st, 1); val fail = p("fail")
            val lev = when { h0 < fail * 0.35f -> 0.08f; h0 < fail * 0.6f -> 0.5f; else -> 1f }
            val lx = r.centerX() + (p("x") - 0.5f) * r.width(); val ly = r.top + r.height() * 0.08f
            val pr = (0.3f + p("size") * 0.5f) * max(r.width(), r.height())
            radGrad(
                p, lx, r.bottom - r.height() * 0.2f, pr,
                intArrayOf(withA(lc, ink(0.25f * lev)), withA(lc, 0), withA(0xFF000000.toInt(), ink(amt * (0.5f + 0.4f * (1f - lev))))), floatArrayOf(0f, 0.5f, 1f),
            )
            c.drawRect(r, p)
            val cone = Path().apply { moveTo(lx - r.width() * 0.04f, ly); lineTo(lx + r.width() * 0.04f, ly); lineTo(lx + pr * 0.6f, r.bottom); lineTo(lx - pr * 0.6f, r.bottom); close() }
            linGrad(p, 0f, ly, 0f, r.bottom, intArrayOf(withA(lc, ink(0.3f * lev)), withA(lc, 0))); c.drawPath(cone, p); p.shader = null
            if (p("lamp") > 0.5f) {
                val s = r.width() * 0.08f
                fill(p, 0xFF1A1A1A.toInt()); c.drawRoundRect(lx - s, ly - s * 0.35f, lx + s, ly + s * 0.1f, s * 0.2f, s * 0.2f, p)
                fill(p, withA(mix(lc, -1, 0.5f), ink(0.3f + 0.7f * lev))); c.drawOval(lx - s * 0.7f, ly, lx + s * 0.7f, ly + s * 0.25f, p)
            }
            true
        },
        colors = listOf(col("color", "Sodium light", 0xFFFF9A2E)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PROJECTOR_BEAM, "Projector beam", L,
        "A cinema projector's beam shines from above through dusty air, flickering, with dust drifting in the light.",
        listOf(amount(def = 0.6f), size("Beam width", 0.6f), n("count", "Dust", 0, 120, 50, TrackHint.PLAIN), f("flicker", "Flicker", 0f, 1f, 0.5f), seed(), f("x", "Projector across", 0f, 1f, 0.5f), f("aim", "Aim", -1f, 1f, 0f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val lc = col("color"); val sx = r.centerX() + (p("x") - 0.5f) * r.width(); val sy = r.top - r.height() * 0.05f
            val bx = sx + p("aim") * r.width() * 0.5f
            val bw = r.width() * (0.3f + p("size") * 0.5f)
            val fl = 1f - p("flicker") * 0.2f * (0.5f + 0.5f * tnoise(24, 0.3f))
            val beam = Path().apply { moveTo(sx - r.width() * 0.02f, sy); lineTo(sx + r.width() * 0.02f, sy); lineTo(bx + bw, r.bottom); lineTo(bx - bw, r.bottom); close() }
            linGrad(p, 0f, sy, 0f, r.bottom, intArrayOf(withA(lc, ink(amt * 0.45f * fl)), withA(lc, ink(amt * 0.12f * fl))))
            c.drawPath(beam, p)
            radGrad(p, sx, sy, r.width() * 0.12f, intArrayOf(withA(-1, ink(amt * fl)), withA(lc, 0))); c.drawCircle(sx, sy, r.width() * 0.12f, p); p.shader = null
            for (k in 0 until i("count")) {
                val fy = fr(hash(k, 1) + t); val y = sy + fy * (r.bottom - sy)
                val half = r.width() * 0.02f + (bw - r.width() * 0.02f) * fy
                val x = sx + (bx - sx) * fy + (hash(k, 2) * 2f - 1f) * half * 0.9f + osc(1, hash(k, 3)) * r.width() * 0.01f
                val tw = 0.5f + 0.5f * osc(3, hash(k, 4))
                fill(p, withA(-1, ink(amt * 0.8f * tw))); c.drawCircle(x, y, max(0.6f, u * 0.002f * (0.6f + hash(k, 5))), p)
            }
            true
        },
        colors = listOf(col("color", "Beam", 0xFFDCE6FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.PASSING_SHADOW, "Passing shadow", L,
        "The big blurry silhouette of someone walking past in front of the light crosses the screen.",
        listOf(amount("Darkness", 0.75f), size("Size", 0.6f), f("blur", "Blur", 0f, 1f, 0.5f), speed("Passes / loop", 1, 4, 1), ch("dir", "Walks", 0, "Leftward", "Rightward"), n("count", "Walkers", 1, 4, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); var any = false; val right = i("dir") == 1; val walkers = i("count")
            for (k in 0 until walkers) {
                val q = fr(n * t + k.toFloat() / walkers); if (q >= 0.75f) continue
                val hh = r.height() * (0.8f + p("size") * 0.6f) * (1f - 0.12f * k); val sw = hh * 0.45f
                val x = lerp(if (right) r.left - sw else r.right + sw, if (right) r.right + sw else r.left - sw, q / 0.75f)
                val bob = abs(sin(PIF * q / 0.75f * 8f)) * hh * 0.02f
                val top = r.bottom - hh + bob
                fill(p, withA(col("color"), ink(amt))); p.maskFilter = BlurMaskFilter(max(1f, hh * (0.01f + p("blur") * 0.06f)), BlurMaskFilter.Blur.NORMAL)
                c.drawCircle(x, top + hh * 0.12f, hh * 0.11f, p)
                c.drawRoundRect(x - sw * 0.5f, top + hh * 0.24f, x + sw * 0.5f, r.bottom + hh * 0.2f, sw * 0.3f, sw * 0.3f, p)
                p.maskFilter = null; any = true
            }
            any
        },
        colors = listOf(col("color", "Shadow", 0xFF08080A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RGB_GLOW, "RGB glow", L,
        "Gamer RGB lighting: a rainbow glow runs around the edges of the screen in a wave.",
        listOf(amount(def = 0.8f), size("Glow width", 0.4f), speed("Turns / loop", 1, 8, 2), ch("palette", "Colors", 0, "Rainbow", "Two colors", "One color"), n("waves", "Waves around", 1, 4, 1, TrackHint.PLAIN)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val mn = min(r.width(), r.height()); val gw = mn * (0.02f + p("size") * 0.08f)
            val pal = i("palette"); val waves = i("waves"); val ca = col("a"); val cb = col("b")
            val cols = when (pal) {
                1 -> IntArray(2 * waves + 1) { if (it % 2 == 0) ca else cb }
                2 -> IntArray(2 * waves + 1) { if (it % 2 == 0) ca else withA(ca, 40) }
                else -> IntArray(6 * waves + 1) { fromHsv((it % 6 + (if (waves == 1 && it == 6) 6 else 0)) / 6f, 1f, 1f) }
            }
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE
            p.shader = SweepGradient(r.centerX(), r.centerY(), cols, null).apply { setLocalMatrix(Matrix().apply { setRotate(360f * sp * t, r.centerX(), r.centerY()) }) }
            for ((wd, a) in listOf(gw * 2f to 0.35f, gw to 0.6f, gw * 0.3f to 1f)) {
                p.strokeWidth = wd; p.alpha = ink(amt * a)
                p.maskFilter = if (wd > gw * 0.5f) BlurMaskFilter(wd * 0.5f, BlurMaskFilter.Blur.NORMAL) else null
                c.drawRect(r.left, r.top, r.right, r.bottom, p)
            }
            p.maskFilter = null; p.shader = null; true
        },
        colors = listOf(col("a", "First", 0xFF00E5FF), col("b", "Second", 0xFFFF2BD6)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SONAR_PING, "Sonar ping", L,
        "A submarine's sonar screen: dim green light, a ring sweeping out from the middle with a ping flash, blips lighting up as it passes.",
        listOf(amount(def = 0.75f), n("count", "Blips", 0, 12, 5, TrackHint.PLAIN), b("grid", "Range rings", true), speed("Pings / loop", 1, 6, 2), seed(), lineW(), lineSoft(), f("x", "Center across", 0f, 1f, 0.5f), f("y", "Center height", 0f, 1f, 0.5f).down(), n("rings", "Rings per ping", 1, 4, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val gc = col("color"); val ox = r.centerX() + (p("x") - 0.5f) * r.width(); val oy = r.centerY() + (p("y") - 0.5f) * r.height()
            val maxR = hypot(r.width(), r.height()) * 0.55f; val rr = q * maxR; val lw = max(1f, u * 0.004f)
            lay(c, p, cm = a13Mul(tintMx(gc, amt * 0.85f), scaleCm(1f - amt * 0.4f, 1f - amt * 0.4f, 1f - amt * 0.4f)))
            if (p("grid") > 0.5f) {
                stroke(p, withA(gc, ink(0.2f * amt)), lw * 0.6f)
                for (j in 1..3) c.drawCircle(ox, oy, maxR * j / 3.5f, p)
                c.drawLine(r.left, oy, r.right, oy, p); c.drawLine(ox, r.top, ox, r.bottom, p)
            }
            if (q < 0.06f) { fill(p, withA(gc, ink(amt * 0.3f * (1f - q / 0.06f)))); p.blendMode = BlendMode.PLUS; c.drawRect(r, p) }
            stroke(p, withA(gc, ink(amt * (1f - q))), lw * 2f); p.blendMode = BlendMode.PLUS; c.drawCircle(ox, oy, rr, p)
            for (j in 1 until i("rings")) {
                val qj = fr(q + j.toFloat() / i("rings"))
                stroke(p, withA(gc, ink(amt * 0.6f * (1f - qj))), lw * 1.4f); p.blendMode = BlendMode.PLUS; c.drawCircle(ox, oy, qj * maxR, p)
            }
            for (k in 0 until i("count")) {
                val a = hash(k, 1) * TAU; val d = maxR * (0.15f + 0.7f * hash(k, 2))
                if (rr < d) continue
                val b = exp(-(rr - d) / (maxR * 0.12f))
                val bx = ox + cos(a) * d; val by = oy + sin(a) * d
                radGrad(p, bx, by, u * 0.03f, intArrayOf(withA(gc, ink(amt * b)), withA(gc, 0))); p.blendMode = BlendMode.PLUS; c.drawCircle(bx, by, u * 0.03f, p)
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Sonar", 0xFF39FF7A)), clip = false,
    )
    fx(
        EffectType.WELDING, "Welding light", L,
        "Harsh blue-white arc light flickers from off to the side while orange sparks fly in.",
        listOf(amount(def = 0.75f), n("count", "Sparks", 0, 80, 30, TrackHint.PLAIN), ch("side", "From", 0, "Left", "Right"), speed("Bursts / loop", 1, 8, 2), seed(), lineW(), lineSoft(), f("height", "Arc height", 0f, 1f, 0.65f).down(), f("gravity", "Spark gravity", -0.6f, 2f, 0.6f)),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val sc = col("spark"); val st = step(n * 15) % (n * 15)
            val f = 0.35f + 0.65f * hash(st, 1); val dark = 1f - amt * 0.6f
            val right = i("side") == 1; val sx = if (right) r.right + r.width() * 0.02f else r.left - r.width() * 0.02f; val sy = r.top + r.height() * p("height"); val grav = r.height() * p("gravity")
            lay(c, p, cm = a13Lit(dark, (1f - dark) * 1.2f * f, lc))
            a13Pool(c, p, r, sx, sy, max(r.width(), r.height()) * 0.8f, lc, 0.5f * amt * f)
            val dir = if (right) -1f else 1f; val lw = max(1f, u * 0.0035f)
            for (k in 0 until i("count")) {
                val life = fr(n * t + hash(k, 1))
                val ang = (-60f + 90f * hash(k, 2)) * PIF / 180f; val sp0 = r.width() * (0.4f + 0.6f * hash(k, 3))
                val x = sx + dir * cos(ang) * sp0 * life; val y = sy + sin(ang) * sp0 * life + grav * life * life
                val x0 = sx + dir * cos(ang) * sp0 * (life - 0.04f); val y0 = sy + sin(ang) * sp0 * (life - 0.04f) + grav * (life - 0.04f) * (life - 0.04f)
                stroke(p, withA(sc, ink(1f - life)), lw); p.blendMode = BlendMode.PLUS; c.drawLine(x0, y0, x, y, p)
            }
            true
        },
        colors = listOf(col("color", "Arc light", 0xFFCFE4FF), col("spark", "Sparks", 0xFFFFA030)), clip = false,
    )
    fx(
        EffectType.CHURCH_WINDOW, "Stained glass light", L,
        "Colored patches of light from a stained-glass window fall slanted across the scene and drift slowly.",
        listOf(amount(def = 0.55f), size("Window size", 0.6f), f("slant", "Slant", -1f, 1f, 0.4f), speed("Drifts / loop", 0, 4, 1), seed(), ch("shape", "Window", 0, "Arch", "Rectangle", "Round"), n("cols", "Panes across", 1, 8, 3, TrackHint.PLAIN), n("rows", "Panes down", 1, 10, 5, TrackHint.PLAIN), f("x", "Across", 0f, 1f, 0.5f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val ww = r.width() * (0.3f + p("size") * 0.5f); val wh = r.height() * (0.5f + p("size") * 0.4f)
            val jewels = intArrayOf(0xFFE0182D.toInt(), 0xFF1F4FE0.toInt(), 0xFFF2B705.toInt(), 0xFF18A84A.toInt(), 0xFF9B2FE0.toInt(), 0xFFFF6A1A.toInt())
            val drift = if (sp == 0) 0f else osc(n) * r.width() * 0.05f
            val x0 = r.centerX() + (p("x") - 0.5f) * r.width() - ww / 2f + drift; val y0 = r.centerY() - wh / 2f
            c.save(); c.skew(p("slant") * 0.4f, 0f); c.translate(-p("slant") * 0.4f * r.centerY(), 0f)
            val arch = Path().apply {
                when (i("shape")) {
                    1 -> addRect(x0, y0, x0 + ww, y0 + wh, Path.Direction.CW)
                    2 -> addOval(x0, y0, x0 + ww, y0 + wh, Path.Direction.CW)
                    else -> addRoundRect(x0, y0, x0 + ww, y0 + wh, floatArrayOf(ww / 2f, ww / 2f, ww / 2f, ww / 2f, 0f, 0f, 0f, 0f), Path.Direction.CW)
                }
            }
            c.clipPath(arch)
            val cols = i("cols"); val rows = i("rows"); val cw = ww / cols; val chh = wh / rows; val gap = max(1f, cw * 0.06f)
            for (j in 0 until rows) for (k in 0 until cols) {
                fill(p, withA(jewels[(hash(k, j, 1) * jewels.size).toInt().coerceAtMost(jewels.size - 1)], ink(amt * 0.55f)))
                p.maskFilter = BlurMaskFilter(max(0.5f, gap * 1.2f), BlurMaskFilter.Blur.NORMAL)
                c.drawRect(x0 + k * cw + gap, y0 + j * chh + gap, x0 + (k + 1) * cw - gap, y0 + (j + 1) * chh - gap, p)
            }
            c.restore(); p.maskFilter = null; true
        },
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.WHITEOUT, "White-out", L,
        "The screen blows out to white, then slowly comes back with a burned-in negative afterimage fading away.",
        listOf(amount(def = 0.9f), f("ghost", "Afterimage", 0f, 1f, 0.5f), speed("Flashes / loop", 1, 4, 1), f("recover", "Recovery speed", 1.5f, 14f, 5f)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t)
            val white = (if (q < 0.04f) q / 0.04f else exp(-(q - 0.04f) * p("recover"))) * amt
            val ghost = sm(0.04f, 0.2f, q) * (1f - sm(0.5f, 0.95f, q)) * p("ghost")
            lay(c, p)
            if (ghost > 0.01f) lay(c, p, alpha = ghost * 0.5f, cm = scaleCm(-1f, -1f, -1f, 255f))
            fill(p, withA(col("color"), ink(white))); c.drawRect(r, p)
            true
        },
        colors = listOf(col("color", "Flash", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.TUNNEL_LIGHTS, "Tunnel lights", L,
        "Driving through a tunnel: rows of ceiling lamps streak past from the vanishing point, lighting the scene in rhythm.",
        listOf(amount(def = 0.7f), n("count", "Lamps in view", 2, 10, 5, TrackHint.PLAIN), speed("Lamps / loop", 1, 8, 3), lineW(), lineSoft(), f("x", "Vanishing across", 0f, 1f, 0.5f), f("y", "Vanishing height", 0f, 1f, 0.42f).down(), ch("rows", "Lamp rows", 0, "Both sides", "Left", "Right", "Sides + middle")),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val nl = i("count"); val vx = r.centerX() + (p("x") - 0.5f) * r.width(); val vy = r.top + r.height() * p("y")
            val sides = when (i("rows")) { 1 -> intArrayOf(-1); 2 -> intArrayOf(1); 3 -> intArrayOf(-1, 0, 1); else -> intArrayOf(-1, 1) }
            var lit = 0f
            for (j in 0 until nl) { val z = fr(n * t + j.toFloat() / nl); lit = max(lit, exp(-((z - 0.85f) / 0.12f).let { it * it })) }
            val dark = 1f - amt * 0.55f
            lay(c, p, cm = a13Lit(dark, (1f - dark) * (0.3f + 0.9f * lit), lc))
            val lw = max(1f, u * 0.006f)
            for (side in sides) for (j in 0 until nl) {
                val z = fr(n * t + j.toFloat() / nl)
                fun at(zz: Float): Pair<Float, Float> { val pp = zz * zz; return (vx + side * pp * r.width() * 0.75f) to (vy - pp * r.height() * 0.7f) }
                val (x1, y1) = at(z); val (x0, y0) = at(max(0f, z - 0.08f))
                stroke(p, withA(lc, ink(amt * (0.3f + 0.7f * z))), lw * (0.5f + 3f * z)); p.blendMode = BlendMode.PLUS
                c.drawLine(x0, y0, x1, y1, p)
            }
            true
        },
        colors = listOf(col("color", "Lamps", 0xFFFFB45A)), clip = false,
    )
    fx(
        EffectType.AMBIENT_GLOW, "Ambient glow", L,
        "Like a TV backlight: the picture's own colors spill outward as a soft, glowing halo.",
        listOf(amount(def = 0.7f), size("Glow size", 0.5f), f("sat", "Color boost", 0f, 1f, 0.6f), speed("Breathes", 0, 4, 1), f("x", "Spill sideways", -1f, 1f, 0f), f("y", "Spill up / down", -1f, 1f, 0f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val bl = fx.blurred(ctx.layer, max(4f, u * (0.03f + 0.08f * p("size"))), true, true)
            val br = if (sp == 0) 1f else 0.75f + 0.25f * pulse()
            for ((scl, a) in listOf(1.08f + 0.2f * p("size") to 0.6f, 1.04f to 0.8f)) {
                p.reset(); p.isFilterBitmap = true; p.alpha = ink(amt * a * br)
                p.colorFilter = ColorMatrixColorFilter(a13Mul(a13Sat(1f + p("sat") * 1.5f), scaleCm(1.2f, 1.2f, 1.2f)))
                val mx = Matrix(); mx.setScale(scl, scl, r.centerX(), r.centerY())
                val dx = p("x"); val dy = p("y")
                if (dx != 0f || dy != 0f) mx.postTranslate(dx * r.width() * 0.12f, dy * r.height() * 0.12f)
                bl.draw(c, mx, p)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.DARKROOM, "Darkroom", L,
        "Only a dim red safelight: the scene in deep red tones, a faint chemical haze and the red bulb glowing in a corner.",
        listOf(amount(def = 0.85f), f("haze", "Haze", 0f, 1f, 0.4f), b("bulb", "Show the bulb", true), speed("Flickers", 0, 8, 0), ch("corner", "Bulb corner", 1, "Top left", "Top right", "Bottom left", "Bottom right")),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val fl = if (sp == 0) 1f else 0.9f + 0.1f * osc(n * 3)
            lay(c, p, cm = a13Mul(tintMx(lc, amt, 1f), scaleCm(1f - amt * 0.3f * fl, 1f - amt * 0.3f, 1f - amt * 0.3f)))
            if (p("haze") > 0f) { fill(p, withA(lc, ink(p("haze") * 0.08f * amt))); c.drawRect(r, p) }
            if (p("bulb") > 0.5f) {
                val corner = i("corner")
                val bx = if (corner % 2 == 1) r.right - r.width() * 0.12f else r.left + r.width() * 0.12f; val by = if (corner < 2) r.top + r.height() * 0.12f else r.bottom - r.height() * 0.12f; val mn = min(r.width(), r.height())
                radGrad(p, bx, by, mn * 0.5f, intArrayOf(withA(lc, ink(0.6f * amt * fl)), withA(lc, 0))); p.blendMode = BlendMode.PLUS; c.drawCircle(bx, by, mn * 0.5f, p); p.shader = null
                fill(p, mix(lc, -1, 0.4f)); c.drawCircle(bx, by, mn * 0.03f, p)
            }
            true
        },
        colors = listOf(col("color", "Safelight", 0xFFFF2410)), clip = false,
    )
    fx(
        EffectType.STADIUM_LIGHTS, "Stadium floodlights", L,
        "Banks of bright floodlights in the top corners with starburst glare, flaring as the view moves.",
        listOf(amount(def = 0.8f), size("Glare", 0.5f), n("lamps", "Lamps per bank", 2, 12, 6, TrackHint.PLAIN), speed("Flares / loop", 1, 4, 1), f("height", "Bank height", 0f, 1f, 0.1f).down(), n("rays", "Glare rays", 0, 16, 6, TrackHint.PLAIN)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val lc = col("color"); val mn = min(r.width(), r.height()); val nl = i("lamps")
            for (side in intArrayOf(-1, 1)) {
                val bx = if (side < 0) r.left + r.width() * 0.12f else r.right - r.width() * 0.12f; val by = r.top + r.height() * p("height")
                val flare = 0.75f + 0.25f * osc(n, if (side < 0) 0f else 0.5f)
                radGrad(p, bx, by, mn * 0.8f, intArrayOf(withA(lc, ink(amt * 0.3f * flare)), withA(lc, 0))); c.drawCircle(bx, by, mn * 0.8f, p)
                val cols = (nl + 1) / 2; val ls = mn * 0.03f
                for (k in 0 until nl) {
                    val lx = bx + (k % cols - (cols - 1) / 2f) * ls * 1.3f; val ly = by + (k / cols - 0.5f) * ls * 1.3f
                    radGrad(p, lx, ly, ls * 1.6f, intArrayOf(withA(-1, ink(amt)), withA(lc, ink(amt * 0.5f)), withA(lc, 0))); c.drawCircle(lx, ly, ls * 1.6f, p)
                }
                val rl = mn * (0.15f + p("size") * 0.45f) * flare
                val rays = i("rays")
                for (j in 0 until rays) {
                    val a = (j * 180f / rays + 15f * side * osc(n)) * PIF / 180f
                    val ex = bx + cos(a) * rl; val ey = by + sin(a) * rl
                    linGrad(p, bx, by, ex, ey, intArrayOf(withA(-1, ink(amt * 0.7f)), withA(lc, 0)))
                    p.style = Paint.Style.STROKE; p.strokeWidth = max(1f, u * 0.004f); c.drawLine(bx * 2f - ex, by * 2f - ey, ex, ey, p)
                }
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Light", 0xFFF4F8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.STAR_TRAILS, "Star trails", L,
        "A long-exposure night sky: stars draw circular trails around a point above the screen that grow over the loop, the scene dimmed.",
        listOf(amount("Night", 0.6f), n("count", "Stars", 20, 300, 120, TrackHint.PLAIN), f("length", "Trail length", 0.1f, 1f, 0.5f), speed("Exposures / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("x", "Pole across", 0f, 1f, 0.5f), f("y", "Pole height", -0.5f, 1f, -0.15f).down(), ch("turn", "Turns", 0, "Clockwise", "Counterclockwise")),
        draw { c, p ->
            val r = scr(); val dk = amt
            lay(c, p, cm = scaleCm(1f - dk * 0.6f, 1f - dk * 0.55f, 1f - dk * 0.35f))
            val px = r.centerX() + (p("x") - 0.5f) * r.width(); val py = r.top + r.height() * p("y");
            // a pole inside the sky has stars all around it
            val around = p("y") > 0.1f; val back = i("turn") == 1
            val dmax = hypot(r.width(), r.height()) * 1.2f
            val sweep = 8f + 80f * p("length") * fr(n * t); val lw = max(0.8f, u * 0.0025f)
            c.save(); c.clipRect(r)
            for (k in 0 until i("count")) {
                val rr = sqrt(hash(k, 1)) * dmax; val a0 = if (around) hash(k, 2) * 360f else 20f + hash(k, 2) * 140f
                val cc = fromHsv(0.55f + hash(k, 3) * 0.12f, 0.15f + 0.3f * hash(k, 4), 1f)
                stroke(p, withA(cc, ink(0.45f + 0.45f * hash(k, 5))), lw * (0.6f + hash(k, 6))); p.strokeCap = Paint.Cap.ROUND; p.blendMode = BlendMode.PLUS
                c.drawArc(px - rr, py - rr, px + rr, py + rr, a0, if (back) -sweep else sweep, false, p)
            }
            c.restore(); true
        },
        clip = false,
    )
}
