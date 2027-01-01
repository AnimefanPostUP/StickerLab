package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The thirteenth set, part d (24): screen bars & frames, second half (the Screen space tab):
 * control rooms, phone and app screens, game and broadcast cards, camera stamps. Helpers in GenFx12a.kt.
 */

private val D13_NAMES = listOf("pixelpup", "noodle42", "kiwi_bird", "sunny.d", "moth_man", "lumen", "tessa.b", "zig_zag")
private val D13_CREDITS = listOf(
    "Directed by" to "Mara Lindqvist", "Produced by" to "Theo Okafor", "Written by" to "Ines Vallejo", "Camera" to "Juno Park",
    "Editor" to "Ravi Castellane", "Music" to "Oda Brightwater", "Sound" to "Felix Amari", "Stickers" to "Pip & Co.",
    "Lighting" to "Nell Haverford", "Catering" to "Big Spoon Kitchen", "Special thanks" to "Everyone who watched",
)
private const val D13_BLACK = 0xFF000000.toInt()

/** The layer scaled to cover [dst] (cropped), its middle at the middle of [src]. */
private fun Gx.d13LayInto(c: Canvas, p: Paint, dst: RectF, src: RectF, cm: ColorMatrix? = null) {
    val sc = max(dst.width() / max(1f, src.width()), dst.height() / max(1f, src.height()))
    val mx = Matrix(); mx.setScale(sc, sc); mx.postTranslate(dst.centerX() - src.centerX() * sc, dst.centerY() - src.centerY() * sc)
    lay(c, p, mx, cm = cm)
}

private fun d13Round(r: RectF, rad: Float) = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }

/** A phone handset ([deg] turned) at ([x], [y]), [s] wide. */
private fun Gx.d13Phone(c: Canvas, p: Paint, x: Float, y: Float, s: Float, col: Int, deg: Float = 0f) {
    c.save(); c.rotate(deg, x, y)
    stroke(p, col, s * 0.2f); c.drawArc(x - s * 0.42f, y - s * 0.15f, x + s * 0.42f, y + s * 0.55f, 200f, 140f, false, p)
    c.restore()
}

/** Fine grain: [count] specks, changing [k] times per loop. */
private fun Gx.d13Grain(c: Canvas, p: Paint, r: RectF, count: Int, k: Int, a: Float) {
    val fk = step(k)
    for (j in 0 until count) {
        val v = hash(fk, j, 3)
        fill(p, if (v < 0.5f) withA(-1, ink(a)) else withA(D13_BLACK, ink(a)))
        val x = r.left + hash(fk, j, 1) * r.width(); val y = r.top + hash(fk, j, 2) * r.height(); val s = max(1f, u * 0.0025f)
        c.drawRect(x, y, x + s, y + s, p)
    }
}

/** A heartbeat trace (−0.3..1) at phase [ph] 0..1 of a beat. */
private fun d13Ecg(ph: Float): Float = when {
    ph < 0.1f -> 0f
    ph < 0.2f -> 0.12f * sin((ph - 0.1f) / 0.1f * PIF)
    ph < 0.28f -> 0f
    ph < 0.31f -> -0.15f * (ph - 0.28f) / 0.03f
    ph < 0.34f -> -0.15f + 1.15f * (ph - 0.31f) / 0.03f
    ph < 0.37f -> 1f - 1.3f * (ph - 0.34f) / 0.03f
    ph < 0.4f -> -0.3f + 0.3f * (ph - 0.37f) / 0.03f
    ph < 0.5f -> 0f
    ph < 0.66f -> 0.22f * sin((ph - 0.5f) / 0.16f * PIF)
    else -> 0f
}

fun GenReg.thirteenthFxD() {
    val K = EffectGroup.CAMERA

    fx(
        EffectType.MULTICAM, "Multicam", K,
        "A control-room grid of four camera feeds at different crops, labeled CAM 1 to 4, the live one outlined in red as it switches.",
        listOf(b("labels", "Labels", true), speed("Cuts / loop", 1, 8, 4), lineW(), lineSoft(), f("zoom", "Camera zoom", 0f, 2f, 1f), f("gap", "Gap", 0f, 5f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val gap = max(1f, mn * 0.012f * p("gap"))
            val cw = (r.width() - gap) / 2f; val chh = (r.height() - gap) / 2f; val lc = col("color")
            fill(p, D13_BLACK); c.drawRect(r, p)
            val zooms = floatArrayOf(1f, 1.7f, 2.6f, 1.25f)
            val ox = floatArrayOf(0f, 0f, 0.25f, -0.35f); val oy = floatArrayOf(0f, -0.1f, -0.2f, 0.15f)
            val live = step(n) % 4; val ts = mn * 0.04f
            for (k in 0..3) {
                val x0 = r.left + (k % 2) * (cw + gap); val y0 = r.top + (k / 2) * (chh + gap)
                val cell = RectF(x0, y0, x0 + cw, y0 + chh)
                val tx = if (k == 0) r.centerX() else cx + ox[k] * rad; val ty = if (k == 0) r.centerY() else cy + oy[k] * rad
                val z = p("zoom")
                val sc = cw / r.width() * (if (z == 1f) zooms[k] else 1f + (zooms[k] - 1f) * z)
                val mx = Matrix(); mx.setScale(sc, sc); mx.postTranslate(cell.centerX() - tx * sc, cell.centerY() - ty * sc)
                c.save(); c.clipRect(cell); lay(c, p, mx); c.restore()
                if (p("labels") > 0.5f) lbl(c, p, "CAM ${k + 1}", x0 + ts * 0.5f, y0 + ts * 0.9f, ts, -1, shadow = 0xAA000000.toInt())
                if (k == live) {
                    val ins = mn * 0.006f
                    stroke(p, lc, mn * 0.012f); c.drawRect(x0 + ins, y0 + ins, x0 + cw - ins, y0 + chh - ins, p)
                    lbl(c, p, "LIVE", x0 + cw - ts * 0.5f, y0 + ts * 0.9f, ts, lc, Paint.Align.RIGHT, shadow = 0xAA000000.toInt())
                }
            }
            true
        },
        colors = listOf(col("color", "Live", 0xFFFF2A2A)), clip = false,
    )
    fx(
        EffectType.TEST_CARD, "Test card", K,
        "A broadcast test card of color bars with a station label shows for part of the loop, then the picture.",
        listOf(f("length", "Card part", 0.1f, 0.9f, 0.5f, TrackHint.WIDTH), b("tone", "Tone label", true), speed("Times / loop", 1, 4, 1), lineW(), lineSoft(), f("y", "Label height", 0.1f, 0.6f, 0.34f).down()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); if (q >= p("length")) return@draw false
            val mn = min(r.width(), r.height()); val w7 = r.width() / 7f
            val top = longArrayOf(0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0)
            val mid = longArrayOf(0xFF0000C0, 0xFF131313, 0xFFC000C0, 0xFF131313, 0xFF00C0C0, 0xFF131313, 0xFFC0C0C0)
            val y1 = r.top + r.height() * 0.67f; val y2 = r.top + r.height() * 0.75f
            for (k in 0..6) {
                fill(p, top[k].toInt()); c.drawRect(r.left + k * w7, r.top, r.left + (k + 1) * w7 + 1f, y1, p)
                fill(p, mid[k].toInt()); c.drawRect(r.left + k * w7, y1, r.left + (k + 1) * w7 + 1f, y2, p)
            }
            val bc = longArrayOf(0xFF00214C, 0xFFFFFFFF, 0xFF32006A, 0xFF131313, 0xFF090909, 0xFF131313, 0xFF1D1D1D, 0xFF131313)
            val bw = floatArrayOf(1.25f, 1.25f, 1.25f, 1.25f, 0.33f, 0.33f, 0.34f, 1f)
            var x = r.left
            for (k in bc.indices) { val ww = bw[k] / 7f * r.width(); fill(p, bc[k].toInt()); c.drawRect(x, y2, x + ww + 1f, r.bottom, p); x += ww }
            val bxw = mn * 0.62f; val bxh = mn * (if (p("tone") > 0.5f) 0.2f else 0.13f); val by = r.top + r.height() * p("y")
            fill(p, 0xE6101010.toInt()); c.drawRect(r.centerX() - bxw / 2f, by - bxh / 2f, r.centerX() + bxw / 2f, by + bxh / 2f, p)
            stroke(p, -1, max(1f, mn * 0.004f)); c.drawRect(r.centerX() - bxw / 2f, by - bxh / 2f, r.centerX() + bxw / 2f, by + bxh / 2f, p)
            val ts = mn * 0.06f
            if (p("tone") > 0.5f) {
                lbl(c, p, m.text.ifBlank { "STATION 1" }, r.centerX(), by - ts * 0.6f, ts, -1, Paint.Align.CENTER, shadow = 0)
                lbl(c, p, "1 kHz TONE", r.centerX(), by + ts * 0.7f, ts * 0.65f, 0xFFFFD43B.toInt(), Paint.Align.CENTER, shadow = 0)
            } else lbl(c, p, m.text.ifBlank { "STATION 1" }, r.centerX(), by, ts, -1, Paint.Align.CENTER, shadow = 0)
            true
        },
        blend = ModBlend.OVER, clip = false, text = "STATION 1",
    )
    fx(
        EffectType.CHANNEL_SURF, "Channel surfing", K,
        "Zapping through channels: a burst of static, the picture jumping into place in new colors, and green channel digits.",
        listOf(f("static", "Static time", 0.02f, 0.4f, 0.12f, TrackHint.WIDTH), speed("Channel changes", 1, 8, 3), seed(), f("grain", "Static grain", 0.4f, 4f, 1f, TrackHint.WIDTH), f("jump", "Picture jump", 0f, 2f, 1f)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val ch0 = floor(n * t).toInt() % n
            val num = 2 + (hash(ch0, 1) * 80f).toInt(); val st = p("static")
            if (q < st) {
                fill(p, D13_BLACK); c.drawRect(r, p)
                val cs = max(2f, mn / 50f * p("grain")); val fk = step(60)
                var y = r.top; var j = 0
                while (y < r.bottom) {
                    var x = r.left; var k = 0
                    while (x < r.right) { val v = hash(k, j, fk); fill(p, rgb(255, v, v, v)); c.drawRect(x, y, x + cs, y + cs, p); x += cs; k++ }
                    y += cs; j++
                }
                lay(c, p, alpha = 0.25f)
            } else {
                val dir = if (hash(ch0, 2) < 0.5f) 1f else -1f
                val jump = r.height() * 0.3f * p("jump") * exp(-(q - st) * 30f) * dir
                val mx = Matrix(); mx.setTranslate(0f, jump)
                lay(c, p, mx, cm = ColorMatrices.hueRotation((hash(ch0, 3) - 0.5f) * 50f))
                if (jump > 1f) { fill(p, D13_BLACK); c.drawRect(r.left, r.top, r.right, r.top + jump, p) }
                if (jump < -1f) { fill(p, D13_BLACK); c.drawRect(r.left, r.bottom + jump, r.right, r.bottom, p) }
            }
            if (q < 0.6f) {
                val ts = mn * 0.11f
                lbl(c, p, "%02d".format(num), r.right - mn * 0.06f, r.top + mn * 0.06f + ts * 0.5f, ts, col("color"), Paint.Align.RIGHT, shadow = 0xCC000000.toInt())
            }
            true
        },
        colors = listOf(col("color", "Digits", 0xFF39FF4A)), clip = false,
    )
    fx(
        EffectType.STREAM_ALERT, "Stream alert", K,
        "A streaming alert bounces in with a star icon, the message and a name, sparkles around it, then flies off.",
        listOf(size("Alert size", 0.5f), speed("Alerts / loop", 1, 4, 1), seed(), ch("icon", "Icon", 0, "Star", "Heart", "Circle"), f("y", "Height", 0.15f, 0.85f, 0.28f).down()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val cyc = floor(n * t).toInt() % n
            if (q < 0.04f || q > 0.8f) return@draw false
            val pop = max(0.01f, easeOutBack(sm(0.04f, 0.16f, q))); val leave = sm(0.68f, 0.8f, q); val ac = col("color")
            val cw = mn * (0.55f + 0.35f * p("size")); val chh = cw * 0.3f
            val ox = r.centerX(); val oy = r.top + r.height() * p("y") - leave * r.height() * 0.5f
            val path = Path()
            c.save(); c.translate(ox, oy); c.scale(pop, pop)
            val card = RectF(-cw / 2f, -chh / 2f, cw / 2f, chh / 2f); val rr = chh * 0.25f
            fill(p, 0x55000000); c.drawRoundRect(card.left + chh * 0.06f, card.top + chh * 0.08f, card.right + chh * 0.06f, card.bottom + chh * 0.08f, rr, rr, p)
            fill(p, 0xF0181622.toInt()); c.drawRoundRect(card, rr, rr, p)
            c.save(); c.clipPath(d13Round(card, rr)); fill(p, ac); c.drawRect(card.left, card.top, card.left + chh, card.bottom, p); c.restore()
            fill(p, -1)
            when (i("icon")) {
                1 -> { heart(path, card.left + chh / 2f, 0f, chh * 0.26f); c.drawPath(path, p) }
                2 -> c.drawCircle(card.left + chh / 2f, 0f, chh * 0.24f, p)
                else -> { star(path, card.left + chh / 2f, 0f, chh * 0.3f); c.drawPath(path, p) }
            }
            lbl(c, p, m.text.ifBlank { "New follower!" }, card.left + chh * 1.2f, -chh * 0.18f, chh * 0.26f, ac, mono = false, shadow = 0)
            lbl(c, p, D13_NAMES[(hash(cyc, 1) * D13_NAMES.size).toInt().coerceAtMost(D13_NAMES.size - 1)], card.left + chh * 1.2f, chh * 0.2f, chh * 0.26f, -1, mono = false, shadow = 0)
            c.restore()
            for (k in 0 until 10) {
                val a0 = hash(k, cyc, 2) * TAU; val d = cw * (0.4f + 0.25f * hash(k, cyc, 3))
                val x = ox + cos(a0) * d; val y = oy + sin(a0) * d * 0.45f
                val tw = 0.5f + 0.5f * sin(TAU * (3f * t + hash(k, cyc, 4)))
                val a = (1f - leave) * sm(0.1f, 0.2f, q) * tw
                if (a <= 0.01f) continue
                star(path, x, y, mn * 0.025f * (0.5f + tw), 4, 0.3f); fill(p, withA(mix(ac, -1, 0.5f), ink(a))); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Accent", 0xFF9B5CFF)), blend = ModBlend.OVER, clip = false, text = "New follower!",
    )
    fx(
        EffectType.SELFIE_CAMERA, "Selfie camera", K,
        "A phone camera screen: shutter button, gallery thumbnail, flip button, PHOTO and VIDEO modes and top icons, with a shutter flash now and then.",
        listOf(b("grid", "Grid", false), speed("Shots / loop", 0, 4, 1), lineW(), lineSoft(), ch("mode", "Mode", 1, "Video", "Photo", "Portrait")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = if (sp == 0) 0.5f else fr(n * t)
            val bh = mn * 0.26f; val th = mn * 0.1f; val ox = r.centerX()
            fill(p, 0x99000000.toInt()); c.drawRect(r.left, r.bottom - bh, r.right, r.bottom, p)
            fill(p, 0x66000000); c.drawRect(r.left, r.top, r.right, r.top + th, p)
            if (p("grid") > 0.5f) {
                stroke(p, 0x55FFFFFF, max(1f, mn * 0.003f)); val gh = r.height() - bh - th
                for (j in 1..2) {
                    val x = r.left + r.width() * j / 3f; val y = r.top + th + gh * j / 3f
                    c.drawLine(x, r.top + th, x, r.bottom - bh, p); c.drawLine(r.left, y, r.right, y, p)
                }
            }
            val my = r.bottom - bh + bh * 0.18f; val ts = mn * 0.038f
            val mode = i("mode"); val sel = 0xFFFFD43B.toInt(); val dim = 0xCCFFFFFF.toInt()
            lbl(c, p, "VIDEO", ox - mn * 0.2f, my, ts, if (mode == 0) sel else dim, Paint.Align.CENTER, mono = false, shadow = 0)
            lbl(c, p, "PHOTO", ox, my, ts, if (mode == 1) sel else dim, Paint.Align.CENTER, mono = false, shadow = 0)
            lbl(c, p, "PORTRAIT", ox + mn * 0.22f, my, ts, if (mode == 2) sel else dim, Paint.Align.CENTER, mono = false, shadow = 0)
            val sy = r.bottom - bh * 0.42f; val sr = bh * 0.25f; val press = if (sp > 0 && q < 0.06f) 0.82f else 1f
            stroke(p, -1, sr * 0.14f); c.drawCircle(ox, sy, sr, p); fill(p, if (mode == 0) 0xFFFF3B30.toInt() else -1); c.drawCircle(ox, sy, sr * 0.76f * press, p)
            val gs = sr * 1.2f; val g = RectF(ox - mn * 0.3f - gs / 2f, sy - gs / 2f, ox - mn * 0.3f + gs / 2f, sy + gs / 2f)
            c.save(); c.clipPath(d13Round(g, gs * 0.2f)); fill(p, 0xFF333333.toInt()); c.drawRect(g, p); d13LayInto(c, p, g, r); c.restore()
            stroke(p, -1, max(1f, mn * 0.004f)); c.drawRoundRect(g, gs * 0.2f, gs * 0.2f, p)
            val fx0 = ox + mn * 0.3f
            fill(p, 0x55FFFFFF); c.drawCircle(fx0, sy, gs * 0.5f, p)
            stroke(p, -1, max(1f, gs * 0.07f)); val ar = gs * 0.26f
            c.drawArc(fx0 - ar, sy - ar, fx0 + ar, sy + ar, 200f, 130f, false, p); c.drawArc(fx0 - ar, sy - ar, fx0 + ar, sy + ar, 20f, 130f, false, p)
            val iy = r.top + th / 2f; val isz = th * 0.5f; val bx = r.left + mn * 0.08f
            fill(p, -1)
            c.drawPath(Path().apply {
                moveTo(bx + isz * 0.1f, iy - isz * 0.5f); lineTo(bx - isz * 0.25f, iy + isz * 0.05f); lineTo(bx, iy + isz * 0.05f)
                lineTo(bx - isz * 0.1f, iy + isz * 0.5f); lineTo(bx + isz * 0.25f, iy - isz * 0.05f); lineTo(bx, iy - isz * 0.05f); close()
            }, p)
            lbl(c, p, "3:4", ox, iy, isz * 0.8f, -1, Paint.Align.CENTER, mono = false, shadow = 0)
            stroke(p, -1, max(1f, isz * 0.12f)); c.drawCircle(r.right - mn * 0.08f, iy, isz * 0.35f, p); fill(p, -1); c.drawCircle(r.right - mn * 0.08f, iy, isz * 0.12f, p)
            if (sp > 0 && q < 0.05f) { fill(p, withA(-1, ink(1f - q / 0.05f))); c.drawRect(r, p) }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CODE_SCANNER, "Code scanner", K,
        "A code scanning screen: dark around a bracketed box, a red laser line sweeping it, a label, and a green flash when it finds the code.",
        listOf(size("Box size", 0.6f), speed("Scans / loop", 1, 4, 1), lineW(), lineSoft(), ch("shape", "Box", 0, "Square", "Barcode", "Tall")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val lc = col("color")
            val bs = mn * (0.4f + 0.4f * p("size")); val bsw = when (i("shape")) { 2 -> bs * 0.65f; else -> bs }; val bsh = when (i("shape")) { 1 -> bs * 0.55f; else -> bs }
            val box = RectF(r.centerX() - bsw / 2f, r.centerY() - bsh / 2f, r.centerX() + bsw / 2f, r.centerY() + bsh / 2f)
            fill(p, 0x99000000.toInt()); c.drawPath(frameHole(r, box, bs * 0.06f), p)
            val ok = q > 0.85f; val green = 0xFF3BE37A.toInt(); val bc = if (ok) green else -1
            stroke(p, bc, mn * 0.012f); val bl = bs * 0.18f
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val x = box.centerX() + sx * bsw / 2f; val y = box.centerY() + sy * bsh / 2f
                c.drawLine(x, y, x - sx * bl, y, p); c.drawLine(x, y, x, y - sy * bl, p)
            }
            if (!ok) {
                val ly = box.top + box.height() * (0.5f - 0.45f * cos(TAU * 2f * q / 0.85f))
                linGrad(p, 0f, ly - mn * 0.03f, 0f, ly + mn * 0.03f, intArrayOf(withA(lc, 0), withA(lc, 90), withA(lc, 0)))
                c.drawRect(box.left, ly - mn * 0.03f, box.right, ly + mn * 0.03f, p); p.shader = null
                stroke(p, lc, max(1f, mn * 0.004f)); c.drawLine(box.left + bs * 0.04f, ly, box.right - bs * 0.04f, ly, p)
            } else {
                val k = 1f - (q - 0.85f) / 0.15f
                fill(p, withA(green, ink(k * 0.35f))); c.drawRect(box, p)
                stroke(p, green, mn * 0.02f)
                c.drawPath(Path().apply { moveTo(box.centerX() - bs * 0.15f, box.centerY()); lineTo(box.centerX() - bs * 0.03f, box.centerY() + bs * 0.12f); lineTo(box.centerX() + bs * 0.18f, box.centerY() - bs * 0.12f) }, p)
            }
            lbl(c, p, if (ok) "Found!" else m.text.ifBlank { "Scanning…" }, r.centerX(), box.bottom + mn * 0.07f, mn * 0.045f, -1, Paint.Align.CENTER, mono = false)
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF3B3B)), blend = ModBlend.OVER, clip = false, text = "Scanning…",
    )
    fx(
        EffectType.CROP_TOOL, "Crop tool", K,
        "A photo editor's crop overlay: dark outside a crop box with a thirds grid and corner handles, the box being adjusted, an angle dial below.",
        listOf(speed("Adjusts / loop", 1, 4, 1), lineW(), lineSoft(), n("grid", "Grid divisions", 1, 8, 3, TrackHint.PLAIN), f("dim", "Darken outside", 0f, 1f, 170f / 255f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height())
            val l = 0.12f + 0.08f * osc(n); val tp = 0.1f + 0.07f * osc(n, 0.3f); val rt = 0.12f + 0.06f * osc(n, 0.6f); val bt = 0.18f + 0.05f * osc(n, 0.15f)
            val box = RectF(r.left + l * r.width(), r.top + tp * r.height(), r.right - rt * r.width(), r.bottom - bt * r.height())
            fill(p, ink(p("dim")) shl 24); c.drawPath(frameHole(r, box, 0f), p)
            stroke(p, -1, max(1f, mn * 0.004f)); c.drawRect(box, p)
            stroke(p, 0x88FFFFFF.toInt(), max(1f, mn * 0.0025f))
            val cells = i("grid")
            for (j in 1 until cells) {
                val x = box.left + box.width() * j / cells; val y = box.top + box.height() * j / cells
                c.drawLine(x, box.top, x, box.bottom, p); c.drawLine(box.left, y, box.right, y, p)
            }
            stroke(p, -1, mn * 0.014f); val hl = min(box.width(), box.height()) * 0.12f
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val x = box.centerX() + sx * box.width() / 2f; val y = box.centerY() + sy * box.height() / 2f
                c.drawLine(x, y, x - sx * hl, y, p); c.drawLine(x, y, x, y - sy * hl, p)
            }
            c.drawLine(box.centerX() - hl / 2f, box.top, box.centerX() + hl / 2f, box.top, p); c.drawLine(box.centerX() - hl / 2f, box.bottom, box.centerX() + hl / 2f, box.bottom, p)
            c.drawLine(box.left, box.centerY() - hl / 2f, box.left, box.centerY() + hl / 2f, p); c.drawLine(box.right, box.centerY() - hl / 2f, box.right, box.centerY() + hl / 2f, p)
            val ang = 8f * osc(n, 0.1f); val dy = r.bottom - mn * 0.07f; val sp0 = mn * 0.03f
            stroke(p, 0xAAFFFFFF.toInt(), max(1f, mn * 0.003f))
            for (j in -12..12) {
                val x = r.centerX() + (j - ang / 5f) * sp0; if (x < r.left || x > r.right) continue
                val hh = if (j % 5 == 0) mn * 0.025f else mn * 0.012f
                c.drawLine(x, dy - hh, x, dy + hh, p)
            }
            fill(p, 0xFFFFD43B.toInt()); c.drawRect(r.centerX() - mn * 0.003f, dy - mn * 0.03f, r.centerX() + mn * 0.003f, dy + mn * 0.03f, p)
            lbl(c, p, "%.0f°".format(ang), r.centerX(), dy - mn * 0.06f, mn * 0.035f, -1, Paint.Align.CENTER, mono = false)
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SCREENSHOT, "Screenshot", K,
        "A screenshot is taken: a white flash, the view shrinks into a framed thumbnail in a corner, then it slides away.",
        listOf(ch("corner", "Goes to", 2, "Top left", "Top right", "Bottom left", "Bottom right"), speed("Shots / loop", 1, 4, 1), f("thumb", "Thumbnail size", 0.15f, 0.6f, 0.28f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            lay(c, p)
            if (q > 0.92f) return@draw true
            val corner = i("corner"); val ts0 = p("thumb"); val tw = r.width() * ts0; val th = r.height() * ts0; val mg = mn * 0.05f
            val tx = if (corner % 2 == 0) r.left + mg + tw / 2f else r.right - mg - tw / 2f
            val ty = if (corner < 2) r.top + mg + th / 2f else r.bottom - mg - th / 2f
            val k = sm(0.04f, 0.22f, q); val out = sm(0.78f, 0.92f, q)
            if (k > 0.001f) {
                val s = lerp(1f, ts0, k)
                val px = lerp(r.centerX(), tx, k) + out * (if (corner % 2 == 0) -1f else 1f) * (tw + mg * 2f); val py = lerp(r.centerY(), ty, k)
                val dst = RectF(px - r.width() * s / 2f, py - r.height() * s / 2f, px + r.width() * s / 2f, py + r.height() * s / 2f)
                fill(p, withA(D13_BLACK, ink(0.3f * k * (1f - out)))); c.drawRect(r, p)
                val bw = mn * 0.012f; val rr = mn * 0.02f
                fill(p, 0x55000000); c.drawRoundRect(dst.left - bw + mn * 0.01f, dst.top - bw + mn * 0.01f, dst.right + bw + mn * 0.01f, dst.bottom + bw + mn * 0.01f, rr, rr, p)
                fill(p, -1); c.drawRoundRect(dst.left - bw, dst.top - bw, dst.right + bw, dst.bottom + bw, rr, rr, p)
                fill(p, 0xFF202020.toInt()); c.drawRect(dst, p)
                c.save(); c.clipRect(dst); d13LayInto(c, p, dst, r); c.restore()
            }
            if (q < 0.08f) { fill(p, withA(-1, ink(1f - q / 0.08f))); c.drawRect(r, p) }
            true
        },
        clip = false,
    )
    fx(
        EffectType.HEART_MONITOR, "Heart monitor", K,
        "A heart monitor strip along the bottom: a green heartbeat trace running by, the BPM and a blinking heart.",
        listOf(b("strip", "Dark strip", true), speed("Beats / loop", 1, 16, 6), lineW(), lineSoft(), n("bpm", "BPM shown", 30, 220, 72, TrackHint.PLAIN), ch("place", "Strip at", 0, "Bottom", "Top", "Middle")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val tc = col("color")
            val sh = mn * 0.24f; val place = i("place"); val top = when (place) { 1 -> r.top; 2 -> r.centerY() - sh / 2f; else -> r.bottom - sh }; val mid = top + sh * 0.62f
            if (p("strip") > 0.5f) {
                fill(p, 0xCC04120A.toInt()); c.drawRect(r.left, top, r.right, if (place == 0) r.bottom else top + sh, p)
                stroke(p, withA(tc, 0x22), max(1f, mn * 0.002f)); var gx = r.left
                while (gx < r.right) { c.drawLine(gx, top, gx, if (place == 0) r.bottom else top + sh, p); gx += sh / 4f }
                for (j in 1..3) c.drawLine(r.left, top + sh * j / 4f, r.right, top + sh * j / 4f, p)
            }
            val wTrace = r.width() * 0.78f; val path = Path(); val np = 160
            for (j in 0 until np) {
                val f = j / (np - 1f); val x = r.left + f * wTrace
                val y = mid - d13Ecg(fr(f * 3f + n * t)) * sh * 0.45f
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            stroke(p, withA(tc, 70), max(2f, mn * 0.016f)); c.drawPath(path, p)
            stroke(p, tc, max(1f, mn * 0.005f)); c.drawPath(path, p)
            val beat = 1f - sm(0f, 0.2f, fr(n * t))
            val hx = r.left + wTrace + (r.right - r.left - wTrace) / 2f; val hy = top + sh * 0.3f
            val hp = Path(); heart(hp, hx, hy, mn * 0.035f * (1f + 0.3f * beat))
            fill(p, withA(0xFFFF3B5C.toInt(), ink(0.5f + 0.5f * beat))); c.drawPath(hp, p)
            lbl(c, p, i("bpm").toString(), hx, top + sh * 0.65f, mn * 0.08f, tc, Paint.Align.CENTER, shadow = 0)
            lbl(c, p, "BPM", hx, top + sh * 0.88f, mn * 0.035f, tc, Paint.Align.CENTER, shadow = 0)
            true
        },
        colors = listOf(col("color", "Trace", 0xFF39FF6A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HELMET_HUD, "Helmet HUD", K,
        "Inside a sci-fi helmet: tinted visor glass, curved arcs at the edges, a compass strip, readouts and a target box on the element.",
        listOf(b("target", "Target box", true), speed("Scans / loop", 1, 4, 1), lineW(), lineSoft(), f("tint", "Visor tint", 0f, 1f, 26f / 255f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val hc = col("color"); val lw = max(1f, mn * 0.005f)
            fill(p, withA(hc, ink(p("tint")))); c.drawRect(r, p)
            linGrad(p, r.left, r.top, r.right, r.bottom, intArrayOf(0, 0x24FFFFFF, 0, 0), floatArrayOf(0f, 0.3f, 0.42f, 1f)); c.drawRect(r, p); p.shader = null
            val ov = RectF(r.centerX() - r.width() * 0.47f, r.top + r.height() * 0.06f, r.centerX() + r.width() * 0.47f, r.bottom - r.height() * 0.06f)
            stroke(p, withA(hc, 160), lw)
            c.drawArc(ov, 150f, 60f, false, p); c.drawArc(ov, -30f, 60f, false, p)
            ov.inset(mn * 0.03f, mn * 0.03f); stroke(p, withA(hc, 90), lw * 0.6f)
            c.drawArc(ov, 160f, 40f, false, p); c.drawArc(ov, -20f, 40f, false, p)
            val head = 40f * osc(n); val cy0 = r.top + mn * 0.08f; val span = r.width() * 0.6f; val ts = mn * 0.032f
            stroke(p, withA(hc, 200), lw * 0.8f)
            var d = (floor((head - 60f) / 10f) * 10f)
            while (d <= head + 60f) {
                val x = r.centerX() + (d - head) / 120f * span
                val di = ((d.toInt() % 360) + 360) % 360
                val tl = if (di % 30 == 0) mn * 0.025f else mn * 0.012f
                stroke(p, withA(hc, 200), lw * 0.8f); c.drawLine(x, cy0, x, cy0 + tl, p)
                if (di % 90 == 0) lbl(c, p, when (di) { 0 -> "N"; 90 -> "E"; 180 -> "S"; else -> "W" }, x, cy0 + mn * 0.05f, ts, hc, Paint.Align.CENTER, shadow = 0)
                d += 10f
            }
            fill(p, hc); c.drawPath(Path().apply { moveTo(r.centerX(), cy0 - mn * 0.005f); lineTo(r.centerX() - mn * 0.015f, cy0 - mn * 0.03f); lineTo(r.centerX() + mn * 0.015f, cy0 - mn * 0.03f); close() }, p)
            val ly = r.centerY() - mn * 0.08f
            lbl(c, p, "ALT %04d".format(1200 + (30f * osc(n)).toInt()), r.left + mn * 0.09f, ly, ts, hc, shadow = 0)
            lbl(c, p, "SPD 042", r.left + mn * 0.09f, ly + ts * 1.5f, ts, hc, shadow = 0)
            lbl(c, p, "O2 98%", r.right - mn * 0.09f, ly, ts, hc, Paint.Align.RIGHT, shadow = 0)
            lbl(c, p, "PWR 76%", r.right - mn * 0.09f, ly + ts * 1.5f, ts, hc, Paint.Align.RIGHT, shadow = 0)
            if (p("target") > 0.5f) {
                val tb = RectF(bounds)
                if (!tb.intersect(r) || tb.width() > r.width() * 0.9f) tb.set(r.centerX() - mn * 0.15f, r.centerY() - mn * 0.15f, r.centerX() + mn * 0.15f, r.centerY() + mn * 0.15f)
                stroke(p, hc, lw * 1.2f); val bl = min(tb.width(), tb.height()) * 0.2f
                for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                    val x = tb.centerX() + sx * tb.width() / 2f; val y = tb.centerY() + sy * tb.height() / 2f
                    c.drawLine(x, y, x - sx * bl, y, p); c.drawLine(x, y, x, y - sy * bl, p)
                }
                c.save(); c.rotate(360f * t * n, tb.centerX(), tb.centerY())
                val ds = mn * 0.03f; c.drawRect(tb.centerX() - ds, tb.centerY() - ds, tb.centerX() + ds, tb.centerY() + ds, p)
                c.restore()
                lbl(c, p, "LOCK", tb.centerX(), tb.top - ts, ts, hc, Paint.Align.CENTER, shadow = 0)
            }
            true
        },
        colors = listOf(col("color", "HUD", 0xFF4FE3FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.END_CREDITS, "End credits", K,
        "End credits roll up the screen over a darkened view: a title, then roles and made-up names.",
        listOf(f("dim", "Darken", 0f, 1f, 0.5f), speed("Rolls / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height())
            fill(p, withA(D13_BLACK, ink(p("dim") * 0.75f))); c.drawRect(r, p)
            val ts = mn * 0.045f; val lh = ts * 1.8f
            val total = lh * (D13_CREDITS.size + 3)
            val y0 = r.bottom + lh - fr(n * t) * (total + r.height() + lh)
            if (y0 > r.top - lh * 2f && y0 < r.bottom + lh) lbl(c, p, m.text.ifBlank { "THE END" }, r.centerX(), y0, ts * 1.4f, col("title"), Paint.Align.CENTER, mono = false)
            for ((k, rn) in D13_CREDITS.withIndex()) {
                val y = y0 + lh * (k + 2.5f); if (y < r.top - lh || y > r.bottom + lh) continue
                lbl(c, p, rn.first, r.centerX() - ts * 0.6f, y, ts * 0.8f, col("role"), Paint.Align.RIGHT, mono = false, bold = false)
                lbl(c, p, rn.second, r.centerX() + ts * 0.6f, y, ts, col("name"), mono = false)
            }
            true
        },
        colors = listOf(col("title", "Title", 0xFFFFFFFF), col("role", "Roles", 0xFFB8B8B8), col("name", "Names", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, text = "THE END",
    )
    fx(
        EffectType.SILENT_CARD, "Silent film card", K,
        "An ornate silent-movie title card with the text in the middle shows for part of the loop; the rest is the picture in flickering sepia.",
        listOf(f("length", "Card part", 0.1f, 0.9f, 0.4f, TrackHint.WIDTH), b("sepia", "Sepia flicker", true), speed("Cards / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val cc = col("color")
            if (q < p("length")) {
                fill(p, col("back")); c.drawRect(r, p)
                val i1 = mn * 0.06f; val i2 = mn * 0.085f
                stroke(p, cc, mn * 0.008f); c.drawRect(r.left + i1, r.top + i1, r.right - i1, r.bottom - i1, p)
                stroke(p, cc, mn * 0.003f); c.drawRect(r.left + i2, r.top + i2, r.right - i2, r.bottom - i2, p)
                fill(p, cc); val path = Path()
                for ((x, y) in listOf(r.left + i2 to r.top + i2, r.right - i2 to r.top + i2, r.left + i2 to r.bottom - i2, r.right - i2 to r.bottom - i2)) {
                    c.drawCircle(x, y, mn * 0.018f, p); star(path, x, y, mn * 0.04f, 4, 0.25f); c.drawPath(path, p)
                }
                for (y in floatArrayOf(r.top + i1, r.bottom - i1)) { star(path, r.centerX(), y, mn * 0.035f, 4, 0.35f, PIF / 4f); c.drawPath(path, p) }
                val s = m.text.ifBlank { "Meanwhile…" }
                p.reset(); p.isAntiAlias = true; p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC); p.textAlign = Paint.Align.CENTER
                p.textSize = mn * 0.11f; val wm = p.measureText(s); val maxW = r.width() - i2 * 3f
                if (wm > maxW) p.textSize *= maxW / wm
                p.color = withA(cc, ink(0.88f + 0.12f * tnoise(24, 0.3f)))
                c.drawText(s, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2f, p)
            } else if (p("sepia") > 0.5f) {
                val k = 1f + 0.07f * tnoise(24, 0.6f)
                lay(c, p, cm = ColorMatrix(floatArrayOf(
                    0.393f * k, 0.769f * k, 0.189f * k, 0f, 0f,
                    0.349f * k, 0.686f * k, 0.168f * k, 0f, 0f,
                    0.272f * k, 0.534f * k, 0.131f * k, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                )))
            } else lay(c, p)
            true
        },
        colors = listOf(col("color", "Card ink", 0xFFF2E6C8), col("back", "Card", 0xFF0C0A08)), clip = false, text = "Meanwhile…",
    )
    fx(
        EffectType.INCOMING_CALL, "Incoming call", K,
        "A phone ringing: the caller's name, an avatar with pulsing rings, red decline and bouncing green accept buttons, and a slide-to-answer hint.",
        listOf(speed("Rings / loop", 1, 8, 4), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val name = m.text.ifBlank { "Sam" }
            fill(p, 0x66000000); c.drawRect(r, p)
            lbl(c, p, name, r.centerX(), r.top + r.height() * 0.14f, mn * 0.08f, -1, Paint.Align.CENTER, mono = false)
            lbl(c, p, "incoming call", r.centerX(), r.top + r.height() * 0.14f + mn * 0.08f, mn * 0.038f, 0xCCFFFFFF.toInt(), Paint.Align.CENTER, mono = false, bold = false)
            val ay = r.top + r.height() * 0.42f; val ar = mn * 0.11f
            for (j in 0..2) {
                val f = fr(n * t + j / 3f)
                stroke(p, withA(-1, ink((1f - f) * 0.6f)), max(1f, mn * 0.005f)); c.drawCircle(r.centerX(), ay, ar * (1f + f * 0.8f), p)
            }
            fill(p, col("color")); c.drawCircle(r.centerX(), ay, ar, p)
            lbl(c, p, name.take(1).uppercase(), r.centerX(), ay, ar, -1, Paint.Align.CENTER, mono = false, shadow = 0)
            val by = r.bottom - mn * 0.16f; val br = mn * 0.075f; val bounce = max(0f, osc(n * 2)) * mn * 0.025f
            val dx = r.left + r.width() * 0.25f; val axx = r.left + r.width() * 0.75f
            fill(p, 0xFFE5383B.toInt()); c.drawCircle(dx, by, br, p); d13Phone(c, p, dx, by - br * 0.1f, br, -1, 135f)
            fill(p, 0xFF2ECC71.toInt()); c.drawCircle(axx, by - bounce, br, p); d13Phone(c, p, axx, by - bounce - br * 0.15f, br, -1)
            lbl(c, p, "Decline", dx, by + br * 1.5f, mn * 0.032f, -1, Paint.Align.CENTER, mono = false, bold = false)
            lbl(c, p, "Accept", axx, by + br * 1.5f, mn * 0.032f, -1, Paint.Align.CENTER, mono = false, bold = false)
            val hy = by - br * 2.1f
            for (j in 0..2) {
                val a = 0.3f + 0.7f * (0.5f + 0.5f * sin(TAU * (n * t - j / 3f)))
                stroke(p, withA(-1, ink(a)), max(1f, mn * 0.006f)); val x = r.centerX() - mn * 0.04f + j * mn * 0.04f; val s = mn * 0.018f
                c.drawLine(x - s, hy - s, x, hy, p); c.drawLine(x, hy, x - s, hy + s, p)
            }
            true
        },
        colors = listOf(col("color", "Avatar", 0xFF6C7A89)), blend = ModBlend.OVER, clip = false, text = "Sam",
    )
    fx(
        EffectType.NAVIGATION, "Navigation", K,
        "A GPS navigation screen: a turn card with the distance counting down, a route line with flowing arrows, a position puck and an ETA bar.",
        listOf(speed("Turns / loop", 1, 4, 1), lineW(), lineSoft(), ch("turn", "Turn", 0, "Right", "Left", "Straight")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            val px = r.centerX(); val py = r.bottom - mn * 0.3f
            val route = Path().apply {
                moveTo(px, r.bottom + 10f); lineTo(px, r.top + r.height() * 0.45f)
                val way = i("turn")
                if (way == 2) lineTo(px, r.top - 10f)
                else {
                    val sg = if (way == 1) -1f else 1f
                    quadTo(px, r.top + r.height() * 0.36f, px + sg * r.width() * 0.15f, r.top + r.height() * 0.36f); lineTo(if (way == 1) r.left - 10f else r.right + 10f, r.top + r.height() * 0.36f)
                }
            }
            stroke(p, -1, mn * 0.055f); c.drawPath(route, p)
            stroke(p, col("color"), mn * 0.04f); c.drawPath(route, p)
            val dl = mn * 0.04f
            stroke(p, 0x99FFFFFF.toInt(), mn * 0.012f); p.strokeCap = Paint.Cap.BUTT
            p.pathEffect = DashPathEffect(floatArrayOf(dl, dl), -fr(n * t) * dl * 2f * 4f); c.drawPath(route, p); p.pathEffect = null
            fill(p, -1); c.drawCircle(px, py, mn * 0.04f, p); fill(p, 0xFF2F80FF.toInt()); c.drawCircle(px, py, mn * 0.03f, p)
            fill(p, -1); c.drawPath(Path().apply { moveTo(px, py - mn * 0.02f); lineTo(px - mn * 0.013f, py + mn * 0.013f); lineTo(px, py + mn * 0.005f); lineTo(px + mn * 0.013f, py + mn * 0.013f); close() }, p)
            val card = RectF(r.left + mn * 0.03f, r.top + mn * 0.03f, r.right - mn * 0.03f, r.top + mn * 0.2f)
            fill(p, 0xF01E8E5A.toInt()); c.drawRoundRect(card, mn * 0.03f, mn * 0.03f, p)
            val ax = card.left + mn * 0.08f; val ay = card.centerY(); val s = mn * 0.1f
            stroke(p, -1, mn * 0.016f); p.strokeCap = Paint.Cap.ROUND
            val turn = i("turn")
            c.save(); if (turn == 1) c.scale(-1f, 1f, ax + s * 0.2f, ay)
            if (turn == 2) {
                c.drawLine(ax + s * 0.2f, ay + s * 0.5f, ax + s * 0.2f, ay - s * 0.2f, p)
                fill(p, -1); c.drawPath(Path().apply { moveTo(ax + s * 0.2f, ay - s * 0.45f); lineTo(ax, ay - s * 0.2f); lineTo(ax + s * 0.4f, ay - s * 0.2f); close() }, p)
            } else {
                c.drawPath(Path().apply { moveTo(ax, ay + s * 0.5f); lineTo(ax, ay - s * 0.05f); lineTo(ax + s * 0.35f, ay - s * 0.05f) }, p)
                fill(p, -1); c.drawPath(Path().apply { moveTo(ax + s * 0.5f, ay - s * 0.05f); lineTo(ax + s * 0.3f, ay - s * 0.25f); lineTo(ax + s * 0.3f, ay + s * 0.15f); close() }, p)
            }
            c.restore()
            val dist = (((1f - q) * 400f) / 10f).toInt() * 10
            lbl(c, p, "$dist m", card.left + mn * 0.18f, card.centerY() - mn * 0.03f, mn * 0.055f, -1, mono = false, shadow = 0)
            lbl(c, p, m.text.ifBlank { "Main St" }, card.left + mn * 0.18f, card.centerY() + mn * 0.04f, mn * 0.038f, 0xDDFFFFFF.toInt(), mono = false, bold = false, shadow = 0)
            val bar = RectF(r.left + mn * 0.03f, r.bottom - mn * 0.13f, r.right - mn * 0.03f, r.bottom - mn * 0.03f)
            fill(p, 0xF2FFFFFF.toInt()); c.drawRoundRect(bar, mn * 0.03f, mn * 0.03f, p)
            val w0 = lbl(c, p, "12 min", bar.left + mn * 0.04f, bar.centerY(), mn * 0.048f, 0xFF1E8E5A.toInt(), mono = false, shadow = 0)
            lbl(c, p, "4.2 km · 18:42", bar.left + mn * 0.07f + w0, bar.centerY(), mn * 0.036f, 0xFF666666.toInt(), mono = false, bold = false, shadow = 0)
            true
        },
        colors = listOf(col("color", "Route", 0xFF2F80FF)), blend = ModBlend.OVER, clip = false, text = "Main St",
    )
    fx(
        EffectType.RETRO_COMPUTER, "Retro computer", K,
        "An 8-bit home computer screen: a thick colored border, boot text, READY. and a command being typed after a blinking block cursor.",
        listOf(speed("Blinks / loop", 1, 16, 6)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bc = col("color"); val tc = col("text")
            val bw = mn * 0.08f; val inner = RectF(r.left + bw, r.top + bw, r.right - bw, r.bottom - bw)
            fill(p, bc); c.drawPath(frameHole(r, inner, 0f), p)
            fill(p, withA(col("screen"), 70)); c.drawRect(inner, p)
            val ts = min(inner.width() / (33f * 0.62f), inner.height() / 12f); val lh = ts * 1.25f
            val lines = listOf("**** STICKER BASIC V2 ****", "64K RAM SYSTEM 38911 BYTES FREE", "", "READY.")
            var y = inner.top + lh
            for (s in lines) { if (s.isNotEmpty()) lbl(c, p, s, inner.left + ts * 0.5f, y, ts, tc, shadow = 0); y += lh }
            val cmd = m.text.ifBlank { "RUN" }; val typed = cmd.take((sm(0.2f, 0.6f, fr(t)) * cmd.length).toInt())
            val tw = lbl(c, p, typed, inner.left + ts * 0.5f, y, ts, tc, shadow = 0)
            if (step(n * 2) % 2 == 0) { fill(p, tc); c.drawRect(inner.left + ts * 0.5f + tw, y - ts * 0.5f, inner.left + ts * 0.5f + tw + ts * 0.62f, y + ts * 0.5f, p) }
            true
        },
        colors = listOf(col("color", "Border", 0xFF8A7CFF), col("text", "Text", 0xFFC8C0FF), col("screen", "Screen", 0xFF3A2FB0)), blend = ModBlend.OVER, clip = false, text = "RUN",
    )
    fx(
        EffectType.TAPE_LOADING, "Tape loading", K,
        "Loading from a cassette: the border flickers with thin colored stripes while the picture appears line by line.",
        listOf(b("reveal", "Reveal in lines", true), speed("Loads / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            val bw = mn * 0.09f; val inner = RectF(r.left + bw, r.top + bw, r.right - bw, r.bottom - bw)
            if (p("reveal") > 0.5f) {
                fill(p, 0xFFD7D7D7.toInt()); c.drawRect(inner, p)
                val rows = 48; val k = sm(0.1f, 0.85f, q) * rows; val rh = inner.height() / rows
                val clip = Path()
                for (row in 0 until rows) {
                    val order = (row % 8) * 6 + row / 8
                    if (order < k) clip.addRect(inner.left, inner.top + row * rh, inner.right, inner.top + (row + 1) * rh + 0.5f, Path.Direction.CW)
                }
                c.save(); c.clipPath(clip); lay(c, p); c.restore()
            } else lay(c, p)
            c.save(); c.clipPath(frameHole(r, inner, 0f))
            if (q > 0.85f) { fill(p, 0xFFCFCFCF.toInt()); c.drawRect(r, p) }
            else {
                val header = q < 0.12f; val fk = step(if (header) 30 else 60)
                val ca = col(if (header) "h1" else "d1"); val cb = col(if (header) "h2" else "d2")
                var y = r.top - (if (header) hash(fk, 0, 1) * mn * 0.06f else 0f); var j = 0
                while (y < r.bottom) {
                    val hh = if (header) mn * 0.03f else mn * (0.004f + 0.012f * hash(fk, j, 2))
                    fill(p, if (j % 2 == 0) ca else cb); c.drawRect(r.left, y, r.right, y + hh, p); y += hh; j++
                }
            }
            c.restore()
            true
        },
        colors = listOf(col("h1", "Header", 0xFFE03030), col("h2", "Header 2", 0xFF30E0E0), col("d1", "Data", 0xFF2040E0), col("d2", "Data 2", 0xFFE0E020)), clip = false,
    )
    fx(
        EffectType.PHOTO_CAROUSEL, "Photo carousel", K,
        "A photo gallery being swiped: the view slides out and the next photo slides in, with page dots and a counter.",
        listOf(n("count", "Photos", 2, 12, 8, TrackHint.PLAIN), speed("Swipes / loop", 1, 6, 2), ch("dir", "Swipe", 0, "Left", "Right", "Up")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val idx = step(n); val cnt = i("count")
            val k = sm(0.6f, 0.95f, q); val ww = r.width() * 1.04f
            fill(p, 0xFF111111.toInt()); c.drawRect(r, p)
            fun hue(j: Int) = if (j % n == 0) null else ColorMatrices.hueRotation(360f * (j % n) / n)
            val dir = i("dir"); val hh = r.height() * 1.04f; val sg = if (dir == 1) -1f else 1f
            c.save(); if (dir == 2) c.translate(0f, -k * hh) else c.translate(-sg * k * ww, 0f); lay(c, p, cm = hue(idx)); c.restore()
            if (k > 0f) { c.save(); if (dir == 2) c.translate(0f, (1f - k) * hh) else c.translate(sg * (1f - k) * ww, 0f); lay(c, p, cm = hue(idx + 1)); c.restore() }
            val cur = (idx % cnt) + (if (k > 0.5f) 1 else 0); val shown = cur % cnt
            val ds = mn * 0.012f; val dy = r.bottom - mn * 0.05f; val x0 = r.centerX() - (cnt - 1) * ds * 1.5f
            for (j in 0 until cnt) { fill(p, if (j == shown) -1 else 0x77FFFFFF); c.drawCircle(x0 + j * ds * 3f, dy, ds, p) }
            val label = "${shown + 1}/$cnt"; val ts = mn * 0.038f
            p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val lw = p.measureText(label)
            fill(p, 0x88000000.toInt()); c.drawRoundRect(r.right - mn * 0.04f - lw - ts, r.top + mn * 0.04f, r.right - mn * 0.04f, r.top + mn * 0.04f + ts * 1.6f, ts * 0.8f, ts * 0.8f, p)
            lbl(c, p, label, r.right - mn * 0.04f - ts * 0.5f, r.top + mn * 0.04f + ts * 0.8f, ts, -1, Paint.Align.RIGHT, mono = false, shadow = 0)
            true
        },
        clip = false,
    )
    fx(
        EffectType.FEED_POST, "Feed post", K,
        "The view as a social feed post: avatar and name on top, like, comment, share and save buttons, a like count and caption; a heart pops on a double tap.",
        listOf(speed("Taps / loop", 0, 4, 1), lineW(), lineSoft(), b("dark", "Dark mode", false)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = if (sp == 0) 1f else fr(n * t)
            val name = m.text.ifBlank { "sunny.days" }; val dark = p("dark") > 0.5f; val ink0 = if (dark) 0xFFF2F2F2.toInt() else 0xFF111111.toInt()
            val hh = mn * 0.12f; val fh = mn * 0.27f
            fill(p, if (dark) 0xFF121214.toInt() else -1); c.drawRect(r.left, r.top, r.right, r.top + hh, p); c.drawRect(r.left, r.bottom - fh, r.right, r.bottom, p)
            val ar = hh * 0.3f; val ax = r.left + mn * 0.03f + ar; val ay = r.top + hh / 2f
            stroke(p, 0xFFFF3D7F.toInt(), ar * 0.15f); c.drawCircle(ax, ay, ar, p); fill(p, 0xFFB0B7C0.toInt()); c.drawCircle(ax, ay, ar * 0.78f, p)
            lbl(c, p, name, ax + ar * 1.6f, ay, hh * 0.3f, ink0, mono = false, shadow = 0)
            fill(p, ink0); for (j in -1..1) c.drawCircle(r.right - mn * 0.06f + j * hh * 0.12f, ay, hh * 0.035f, p)
            val liked = q >= 0.3f; val s = mn * 0.05f; val iy = r.bottom - fh + fh * 0.22f; val lw = max(1f, mn * 0.006f)
            var x = r.left + mn * 0.04f + s * 0.5f
            val hp = Path(); heart(hp, x, iy, s * 0.42f)
            if (liked) { fill(p, 0xFFFF3040.toInt()); c.drawPath(hp, p) } else { stroke(p, ink0, lw); c.drawPath(hp, p) }
            x += s * 1.4f; stroke(p, ink0, lw); c.drawCircle(x, iy, s * 0.4f, p); c.drawLine(x - s * 0.28f, iy + s * 0.28f, x - s * 0.45f, iy + s * 0.48f, p)
            x += s * 1.4f
            c.drawPath(Path().apply { moveTo(x - s * 0.45f, iy - s * 0.1f); lineTo(x + s * 0.45f, iy - s * 0.4f); lineTo(x + s * 0.1f, iy + s * 0.45f); lineTo(x - s * 0.05f, iy + s * 0.05f); close() }, p)
            val bx = r.right - mn * 0.04f - s * 0.5f
            c.drawPath(Path().apply { moveTo(bx - s * 0.3f, iy + s * 0.45f); lineTo(bx - s * 0.3f, iy - s * 0.45f); lineTo(bx + s * 0.3f, iy - s * 0.45f); lineTo(bx + s * 0.3f, iy + s * 0.45f); lineTo(bx, iy + s * 0.2f); close() }, p)
            val ts = mn * 0.038f
            lbl(c, p, if (liked) "1,285 likes" else "1,284 likes", r.left + mn * 0.04f, iy + fh * 0.3f, ts, ink0, mono = false, shadow = 0)
            val nw = lbl(c, p, name, r.left + mn * 0.04f, iy + fh * 0.55f, ts, ink0, mono = false, shadow = 0)
            lbl(c, p, " living my best life", r.left + mn * 0.04f + nw, iy + fh * 0.55f, ts, ink0, mono = false, bold = false, shadow = 0)
            if (sp > 0 && q in 0.3f..0.55f) {
                val k = easeOutBack(sm(0.3f, 0.37f, q)); val a = 1f - sm(0.45f, 0.55f, q)
                val my = (r.top + hh + r.bottom - fh) / 2f; val big = Path(); heart(big, r.centerX(), my, mn * 0.13f * max(0.01f, k))
                fill(p, withA(D13_BLACK, ink(a * 0.25f))); c.save(); c.translate(mn * 0.008f, mn * 0.008f); c.drawPath(big, p); c.restore()
                fill(p, withA(-1, ink(a))); c.drawPath(big, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false, text = "sunny.days",
    )
    fx(
        EffectType.SHORT_VIDEO, "Short video", K,
        "A vertical short-video screen: tabs on top, a column of like, comment and share buttons with a spinning disc, and a caption with a scrolling music line.",
        listOf(speed("Disc turns / loop", 1, 8, 2), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val name = m.text.ifBlank { "@your.name" }
            linGrad(p, 0f, r.bottom - r.height() * 0.3f, 0f, r.bottom, intArrayOf(0, 0x88000000.toInt())); c.drawRect(r.left, r.bottom - r.height() * 0.3f, r.right, r.bottom, p); p.shader = null
            val ts = mn * 0.038f; val sh = 0x88000000.toInt()
            lbl(c, p, "Following", r.centerX() - mn * 0.04f, r.top + mn * 0.06f, ts, 0xAAFFFFFF.toInt(), Paint.Align.RIGHT, mono = false, shadow = sh)
            lbl(c, p, "For You", r.centerX() + mn * 0.04f, r.top + mn * 0.06f, ts, -1, mono = false, shadow = sh)
            val x = r.right - mn * 0.08f; val s = mn * 0.055f; var y = r.bottom - mn * 0.1f
            c.save(); c.rotate(360f * n * t, x, y)
            fill(p, 0xFF1A1A1A.toInt()); c.drawCircle(x, y, s * 0.6f, p); stroke(p, 0xFF555555.toInt(), s * 0.08f); c.drawCircle(x, y, s * 0.42f, p)
            fill(p, col("color")); c.drawCircle(x, y, s * 0.2f, p); fill(p, -1); c.drawCircle(x + s * 0.3f, y, s * 0.05f, p)
            c.restore()
            y -= s * 2f; fill(p, -1)
            c.drawPath(Path().apply { moveTo(x + s * 0.5f, y - s * 0.15f); lineTo(x - s * 0.05f, y - s * 0.55f); lineTo(x - s * 0.05f, y - s * 0.35f); lineTo(x - s * 0.5f, y + s * 0.3f); lineTo(x - s * 0.05f, y + s * 0.05f); lineTo(x - s * 0.05f, y + s * 0.25f); close() }, p)
            lbl(c, p, "312", x, y + s * 0.85f, ts * 0.8f, -1, Paint.Align.CENTER, mono = false, shadow = sh)
            y -= s * 2f; fill(p, -1); c.drawOval(x - s * 0.5f, y - s * 0.4f, x + s * 0.5f, y + s * 0.35f, p)
            c.drawPath(Path().apply { moveTo(x + s * 0.1f, y + s * 0.3f); lineTo(x + s * 0.35f, y + s * 0.55f); lineTo(x + s * 0.3f, y + s * 0.2f); close() }, p)
            lbl(c, p, "1,024", x, y + s * 0.85f, ts * 0.8f, -1, Paint.Align.CENTER, mono = false, shadow = sh)
            y -= s * 2f; val hp = Path(); heart(hp, x, y, s * 0.5f); fill(p, -1); c.drawPath(hp, p)
            lbl(c, p, "48.2K", x, y + s * 0.85f, ts * 0.8f, -1, Paint.Align.CENTER, mono = false, shadow = sh)
            y -= s * 2.1f; fill(p, 0xFFB0B7C0.toInt()); c.drawCircle(x, y, s * 0.6f, p); stroke(p, -1, s * 0.08f); c.drawCircle(x, y, s * 0.6f, p)
            fill(p, col("color")); c.drawCircle(x, y + s * 0.6f, s * 0.2f, p); stroke(p, -1, s * 0.06f); c.drawLine(x - s * 0.1f, y + s * 0.6f, x + s * 0.1f, y + s * 0.6f, p); c.drawLine(x, y + s * 0.5f, x, y + s * 0.7f, p)
            val lx = r.left + mn * 0.04f; val by = r.bottom - mn * 0.06f
            lbl(c, p, name, lx, by - ts * 3f, ts * 1.05f, -1, mono = false, shadow = sh)
            lbl(c, p, "when the sticker hits just right", lx, by - ts * 1.5f, ts * 0.9f, -1, mono = false, bold = false, shadow = sh)
            val mus = "♪ original sound - $name   "
            p.reset(); p.textSize = ts * 0.9f; val mw = max(1f, p.measureText(mus))
            c.save(); c.clipRect(lx, by - ts, lx + r.width() * 0.5f, by + ts)
            val off = fr(n * t) * mw
            lbl(c, p, mus, lx - off, by, ts * 0.9f, -1, mono = false, bold = false, shadow = sh); lbl(c, p, mus, lx - off + mw, by, ts * 0.9f, -1, mono = false, bold = false, shadow = sh)
            c.restore()
            true
        },
        colors = listOf(col("color", "Accent", 0xFFFF3D7F)), blend = ModBlend.OVER, clip = false, text = "@your.name",
    )
    fx(
        EffectType.SWIPE_CARD, "Swipe card", K,
        "The view as a profile card that tilts and gets swiped away, stamped LIKE or NOPE in turn, with the next card coming up behind.",
        listOf(speed("Swipes / loop", 1, 4, 2), lineW(), lineSoft(), ch("choice", "Verdict", 0, "Take turns", "Always like", "Always nope")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val cyc = floor(n * t).toInt() % n
            val like = when (i("choice")) { 1 -> true; 2 -> false; else -> cyc % 2 == 0 }; val dir = if (like) 1f else -1f
            fill(p, 0xFFF2F2F5.toInt()); c.drawRect(r, p)
            val card = RectF(r.left + mn * 0.06f, r.top + mn * 0.05f, r.right - mn * 0.06f, r.bottom - mn * 0.2f); val rr = mn * 0.04f
            val k = sm(0.45f, 0.85f, q)
            fun drawCard(sc: Float, dx: Float, rot: Float, hueDeg: Float) {
                c.save(); c.translate(dx, 0f); c.rotate(rot, card.centerX(), card.bottom + card.height()); c.scale(sc, sc, card.centerX(), card.centerY())
                fill(p, 0x33000000); c.drawRoundRect(card.left, card.top + mn * 0.01f, card.right, card.bottom + mn * 0.015f, rr, rr, p)
                c.save(); c.clipPath(d13Round(card, rr)); fill(p, 0xFF2A2A2A.toInt()); c.drawRect(card, p)
                d13LayInto(c, p, card, r, if (hueDeg == 0f) null else ColorMatrices.hueRotation(hueDeg))
                linGrad(p, 0f, card.bottom - card.height() * 0.3f, 0f, card.bottom, intArrayOf(0, 0xAA000000.toInt())); c.drawRect(card, p); p.shader = null
                c.restore(); c.restore()
            }
            drawCard(0.92f + 0.08f * k, 0f, 0f, 120f)
            val wob = 2f * osc(n * 2)
            drawCard(1f, dir * k * r.width() * 1.3f, wob * (1f - k) + dir * 18f * k, 0f)
            val sa = sm(0.4f, 0.6f, q) * (1f - sm(0.85f, 0.9f, q))
            if (sa > 0.01f) {
                val sc = if (like) 0xFF2ECC71.toInt() else 0xFFFF3B5C.toInt(); val word = if (like) "LIKE" else "NOPE"
                val sx = if (like) card.left + card.width() * 0.28f else card.right - card.width() * 0.28f
                val sy = card.top + card.height() * 0.15f; val ts = mn * 0.09f
                c.save(); c.translate(dir * k * r.width() * 1.3f, 0f); c.rotate(-dir * 15f, sx, sy)
                p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val tw = p.measureText(word)
                stroke(p, withA(sc, ink(sa)), ts * 0.1f); c.drawRoundRect(sx - tw / 2f - ts * 0.25f, sy - ts * 0.7f, sx + tw / 2f + ts * 0.25f, sy + ts * 0.7f, ts * 0.15f, ts * 0.15f, p)
                lbl(c, p, word, sx, sy, ts, withA(sc, ink(sa)), Paint.Align.CENTER, mono = false, shadow = 0)
                c.restore()
            }
            val by = r.bottom - mn * 0.1f; val br = mn * 0.06f
            fill(p, -1); c.drawCircle(r.centerX() - br * 1.8f, by, br, p); c.drawCircle(r.centerX() + br * 1.8f, by, br, p)
            stroke(p, 0xFFFF3B5C.toInt(), br * 0.15f); val xs = br * 0.35f; val xx = r.centerX() - br * 1.8f
            c.drawLine(xx - xs, by - xs, xx + xs, by + xs, p); c.drawLine(xx - xs, by + xs, xx + xs, by - xs, p)
            val hp = Path(); heart(hp, r.centerX() + br * 1.8f, by, br * 0.42f); fill(p, 0xFF2ECC71.toInt()); c.drawPath(hp, p)
            true
        },
        clip = false,
    )
    fx(
        EffectType.KISS_CAM, "Kiss cam", K,
        "The stadium big screen: a border of chasing pink lights, a glowing KISS CAM title, pulsing corner hearts and hearts popping up.",
        listOf(speed("Chases / loop", 1, 8, 2), seed(), n("hearts", "Rising hearts", 0, 30, 8, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val hc = col("color"); val bw = mn * 0.07f
            val inner = RectF(r.left + bw, r.top + bw, r.right - bw, r.bottom - bw)
            fill(p, 0xFF120812.toInt()); c.drawPath(frameHole(r, inner, bw * 0.5f), p)
            val ds = bw * 0.5f; val per = 2f * (r.width() + r.height()); val cnt = max(8, (per / ds).toInt())
            for (k in 0 until cnt) {
                var d = k * per / cnt; val x: Float; val y: Float
                if (d < r.width()) { x = r.left + d; y = r.top + bw / 2f } else {
                    d -= r.width()
                    if (d < r.height()) { x = r.right - bw / 2f; y = r.top + d } else {
                        d -= r.height()
                        if (d < r.width()) { x = r.right - d; y = r.bottom - bw / 2f } else { d -= r.width(); x = r.left + bw / 2f; y = r.bottom - d }
                    }
                }
                val b0 = 0.5f + 0.5f * sin(TAU * (k * 6f / cnt - n * t))
                fill(p, if (k % 3 == 0) withA(-1, ink(0.3f + 0.7f * b0)) else withA(hc, ink(0.3f + 0.7f * b0))); c.drawCircle(x, y, ds * 0.32f, p)
            }
            val path = Path(); val pl = 1f + 0.15f * (0.5f + 0.5f * osc(n * 2))
            for ((x, y) in listOf(inner.left to inner.top, inner.right to inner.top, inner.left to inner.bottom, inner.right to inner.bottom)) {
                val hx = x + (if (x < r.centerX()) 1f else -1f) * mn * 0.07f; val hy = y + (if (y < r.centerY()) 1f else -1f) * mn * 0.07f
                heart(path, hx, hy, mn * 0.045f * pl); fill(p, hc); c.drawPath(path, p)
            }
            val ts = mn * 0.075f; val ty = inner.top + mn * 0.08f; val title = m.text.ifBlank { "KISS CAM" }
            p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val tw = p.measureText(title)
            fill(p, 0xCC120812.toInt()); c.drawRoundRect(r.centerX() - tw / 2f - ts * 0.5f, ty - ts * 0.75f, r.centerX() + tw / 2f + ts * 0.5f, ty + ts * 0.75f, ts * 0.3f, ts * 0.3f, p)
            text(c, p, title, r.centerX(), ty, ts, -1, withA(hc, 200))
            for (k in 0 until i("hearts")) {
                val f = fr(t * 2f + hash(k, 3))
                val x = inner.left + (0.1f + 0.8f * hash(k, 4)) * inner.width(); val y = inner.bottom - f * inner.height() * 0.6f
                heart(path, x, y, mn * 0.025f * (0.6f + 0.6f * sm(0f, 0.15f, f))); fill(p, withA(hc, ink(1f - sm(0.6f, 1f, f)))); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Hearts", 0xFFFF3D8B)), blend = ModBlend.OVER, clip = false, text = "KISS CAM",
    )
    fx(
        EffectType.TRAIL_CAMERA, "Trail camera", K,
        "A wildlife trail-camera shot: grainy infrared gray and an info bar with the camera name, moon phase, temperature and a ticking date-time.",
        listOf(b("ir", "Night IR look", true), n("temp", "Temperature °C", -30, 45, 14, TrackHint.PLAIN), f("grain", "Grain", 0f, 3f, 1f, TrackHint.NOISE).copy(visible = { k -> k("ir") > 0.5f })),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height())
            if (p("ir") > 0.5f) {
                val g = 1.15f
                lay(c, p, cm = ColorMatrix(floatArrayOf(
                    0.33f * g, 0.5f * g, 0.17f * g, 0f, 12f,
                    0.33f * g, 0.5f * g, 0.17f * g, 0f, 12f,
                    0.33f * g, 0.5f * g, 0.17f * g, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f,
                )))
                d13Grain(c, p, r, (160 * p("grain")).toInt(), 12, 0.35f)
            } else lay(c, p)
            val bh = mn * 0.08f; val y = r.bottom - bh / 2f; val ts = bh * 0.5f
            fill(p, D13_BLACK); c.drawRect(r.left, r.bottom - bh, r.right, r.bottom, p)
            val w0 = lbl(c, p, m.text.ifBlank { "CAM 03" }, r.left + bh * 0.3f, y, ts, -1, shadow = 0)
            val mx = r.left + bh * 0.9f + w0; val mr = ts * 0.45f
            fill(p, -1); c.drawCircle(mx, y, mr, p); fill(p, D13_BLACK); c.drawCircle(mx + mr * 0.45f, y - mr * 0.15f, mr * 0.85f, p)
            lbl(c, p, "${i("temp")}°C ${Math.round(i("temp") * 1.8f + 32f)}°F", mx + mr * 1.8f, y, ts, -1, shadow = 0)
            val sec = (t * 60f).toInt() % 60
            lbl(c, p, "05/17/2026 03:42:%02d".format(sec), r.right - bh * 0.3f, y, ts, -1, Paint.Align.RIGHT, shadow = 0)
            true
        },
        clip = false, text = "CAM 03",
    )
    fx(
        EffectType.DOORBELL_CAM, "Doorbell camera", K,
        "A video doorbell's live view: a wide-lens vignette, a location label, a blinking LIVE tag, a timestamp and talk, record and snapshot buttons.",
        listOf(speed("Blinks / loop", 1, 8, 2), lineW(), lineSoft(), f("zoom", "Lens zoom", 1f, 1.8f, 1.1f), f("vignette", "Vignette", 0f, 1f, 221f / 255f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height())
            val zoom = p("zoom")
            lay(c, p, Matrix().apply { setScale(zoom, zoom, r.centerX(), r.centerY()) })
            radGrad(p, r.centerX(), r.centerY(), kotlin.math.hypot(r.width(), r.height()) * 0.55f, intArrayOf(0, 0, ink(p("vignette")) shl 24), floatArrayOf(0f, 0.55f, 1f))
            c.drawRect(r, p); p.shader = null
            val ts = mn * 0.04f; val sh = 0x99000000.toInt()
            lbl(c, p, m.text.ifBlank { "Front door" }, r.left + mn * 0.05f + ts * 0.5f, r.top + mn * 0.06f, ts, -1, mono = false, shadow = sh)
            if (step(n * 2) % 2 == 0) { fill(p, 0xFFFF3030.toInt()); c.drawCircle(r.right - mn * 0.05f - ts * 2.6f, r.top + mn * 0.06f, ts * 0.3f, p) }
            lbl(c, p, "LIVE", r.right - mn * 0.05f, r.top + mn * 0.06f, ts, -1, Paint.Align.RIGHT, mono = false, shadow = sh)
            val sec = (t * 60f).toInt() % 60
            lbl(c, p, "Today 18:07:%02d".format(sec), r.left + mn * 0.05f, r.top + mn * 0.06f + ts * 1.5f, ts * 0.8f, 0xDDFFFFFF.toInt(), mono = false, bold = false, shadow = sh)
            val by = r.bottom - mn * 0.1f; val br = mn * 0.055f
            for (j in -1..1) {
                val bx = r.centerX() + j * br * 2.8f
                fill(p, 0x99000000.toInt()); c.drawCircle(bx, by, br, p); stroke(p, 0x88FFFFFF.toInt(), max(1f, mn * 0.004f)); c.drawCircle(bx, by, br, p)
                when (j) {
                    -1 -> { fill(p, -1); c.drawRoundRect(bx - br * 0.18f, by - br * 0.45f, bx + br * 0.18f, by + br * 0.1f, br * 0.18f, br * 0.18f, p); stroke(p, -1, br * 0.08f); c.drawArc(bx - br * 0.32f, by - br * 0.35f, bx + br * 0.32f, by + br * 0.25f, 0f, 180f, false, p) }
                    0 -> { fill(p, 0xFFFF3030.toInt()); c.drawCircle(bx, by, br * 0.38f, p) }
                    else -> { fill(p, -1); c.drawRoundRect(bx - br * 0.45f, by - br * 0.3f, bx + br * 0.45f, by + br * 0.35f, br * 0.1f, br * 0.1f, p); fill(p, 0xFF333333.toInt()); c.drawCircle(bx, by + br * 0.03f, br * 0.2f, p) }
                }
            }
            true
        },
        clip = false, text = "Front door",
    )
    fx(
        EffectType.BABY_MONITOR, "Baby monitor", K,
        "A baby monitor in night mode: grainy gray-green picture, sound level lights, room temperature, signal bars and a lullaby note.",
        listOf(amount("Night look", 0.8f), speed("Sound changes", 1, 16, 6), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val a = amt
            val lr = floatArrayOf(0.299f, 0.587f, 0.114f); val tc = col("color")
            val tint = if (tc == 0xFF8CD999.toInt()) floatArrayOf(0.55f, 0.85f, 0.6f) else floatArrayOf(((tc shr 16) and 0xFF) / 255f, ((tc shr 8) and 0xFF) / 255f, (tc and 0xFF) / 255f)
            val cm = FloatArray(20)
            for (ro in 0..2) for (j in 0..2) cm[ro * 5 + j] = lerp(if (ro == j) 1f else 0f, lr[j] * tint[ro] * 1.3f, a)
            for (ro in 0..2) cm[ro * 5 + 4] = 8f * a
            cm[18] = 1f
            lay(c, p, cm = ColorMatrix(cm))
            d13Grain(c, p, r, (140 * a).toInt(), 12, 0.3f)
            val gc = 0xFFB8FFB0.toInt(); val ts = mn * 0.042f; val ty = r.top + mn * 0.06f; val sh = 0x99000000.toInt()
            fill(p, gc); for (j in 0..3) { val x = r.left + mn * 0.05f + j * ts * 0.35f; c.drawRect(x, ty + ts * 0.4f - ts * (0.3f + 0.25f * j), x + ts * 0.22f, ty + ts * 0.4f, p) }
            lbl(c, p, "Nursery", r.left + mn * 0.05f + ts * 1.6f, ty, ts, gc, mono = false, shadow = sh)
            lbl(c, p, "21.5°C", r.right - mn * 0.05f, ty, ts, gc, Paint.Align.RIGHT, mono = false, shadow = sh)
            val lvl = 2.5f + 2.5f * tnoise(n, 0.4f); val lx = r.left + mn * 0.05f; val ly = r.bottom - mn * 0.08f
            for (j in 0 until 5) {
                val on = j < lvl; val cc = when (j) { 0, 1 -> 0xFF3BE37A.toInt(); 2, 3 -> 0xFFFFD43B.toInt(); else -> 0xFFFF3B3B.toInt() }
                fill(p, if (on) cc else 0x44FFFFFF); c.drawRoundRect(lx, ly - j * ts * 0.7f - ts * 0.5f, lx + ts * 0.9f, ly - j * ts * 0.7f, ts * 0.1f, ts * 0.1f, p)
            }
            lbl(c, p, "VOX", lx, ly + ts * 0.9f, ts * 0.7f, gc, shadow = sh)
            val nx = r.right - mn * 0.09f; val ny = r.bottom - mn * 0.1f; val ns = mn * 0.03f * (1f + 0.15f * (0.5f + 0.5f * osc(n)))
            fill(p, gc); c.drawOval(nx - ns, ny - ns * 0.7f, nx + ns * 0.4f, ny + ns * 0.3f, p); c.drawOval(nx + ns * 1.4f, ny - ns * 1.1f, nx + ns * 2.8f, ny - ns * 0.1f, p)
            stroke(p, gc, ns * 0.25f); c.drawLine(nx + ns * 0.3f, ny - ns * 0.3f, nx + ns * 0.3f, ny - ns * 2.6f, p); c.drawLine(nx + ns * 2.7f, ny - ns * 0.7f, nx + ns * 2.7f, ny - ns * 3f, p)
            c.drawLine(nx + ns * 0.3f, ny - ns * 2.6f, nx + ns * 2.7f, ny - ns * 3f, p)
            true
        },
        colors = listOf(col("color", "Night tint", 0xFF8CD999)), clip = false,
    )
}
