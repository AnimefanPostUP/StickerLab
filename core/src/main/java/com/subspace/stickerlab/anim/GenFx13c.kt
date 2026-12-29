package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The thirteenth set, part c (24): screen bars & frames, first half (the Screen space tab):
 * camera and game HUDs, phone and player screens, devices and printed layouts around the view.
 * Helpers in GenFx12a.kt.
 */

/** Text with its middle at [y]: [tf], letter [spacing], squeezed to [maxW] (0 = any width), with a [shadow]; returns its width. */
private fun Gx.c13txt(
    c: Canvas, p: Paint, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER,
    tf: Typeface = Typeface.DEFAULT_BOLD, spacing: Float = 0f, maxW: Float = 0f, shadow: Int = 0,
): Float {
    if (s.isEmpty() || size < 1f) return 0f
    p.reset(); p.isAntiAlias = true; p.textSize = size; p.textAlign = align; p.typeface = tf; p.letterSpacing = spacing
    if (maxW > 0f) { val w0 = p.measureText(s); if (w0 > maxW) p.textScaleX = maxW / w0 }
    val base = y - (p.ascent() + p.descent()) / 2f
    if (A(shadow) > 0) { p.color = shadow; c.drawText(s, x + size * 0.06f, base + size * 0.06f, p) }
    p.color = color; c.drawText(s, x, base, p)
    return p.measureText(s)
}

/** A pencil line drawn twice, a little off each time ([seed] picks how). */
private fun Gx.c13sketch(c: Canvas, p: Paint, x0: Float, y0: Float, x1: Float, y1: Float, seed: Int, jit: Float) {
    for (k in 0..1) {
        c.drawLine(
            x0 + (hash(seed, k, 1) - 0.5f) * jit, y0 + (hash(seed, k, 2) - 0.5f) * jit,
            x1 + (hash(seed, k, 3) - 0.5f) * jit, y1 + (hash(seed, k, 4) - 0.5f) * jit, p,
        )
    }
}

/** A triangle pointing right ([dir] 1) or left (−1), [s] tall, its middle at ([x], [y]). */
private fun c13tri(x: Float, y: Float, s: Float, dir: Float = 1f) = Path().apply {
    moveTo(x - dir * s * 0.4f, y - s * 0.5f); lineTo(x + dir * s * 0.5f, y); lineTo(x - dir * s * 0.4f, y + s * 0.5f); close()
}

private fun c13round(r: RectF, rad: Float) = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }

private val C13_BLACK = 0xFF000000.toInt()

fun GenReg.thirteenthFxC() {
    val K = EffectGroup.CAMERA

    fx(
        EffectType.DASHCAM, "Dashcam", K,
        "Dashcam footage: dark corners, a blinking REC dot, the date and time, the speed and a GPS line stamped on.",
        listOf(amount("Vignette", 0.5f), b("gps", "GPS line", true), speed("Blinks / loop", 1, 8, 2), ch("unit", "Speed unit", 0, "km/h", "mph")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val ts = mn * 0.042f
            val white = col("color"); val sh = 0xCC000000.toInt()
            if (amt > 0f) {
                radGrad(p, r.centerX(), r.centerY(), hypot(r.width(), r.height()) * 0.55f, intArrayOf(0, 0, withA(C13_BLACK, ink(amt * 0.8f))), floatArrayOf(0f, 0.55f, 1f))
                c.drawRect(r, p); p.shader = null
            }
            if (step(n * 2) % 2 == 0) { fill(p, col("rec")); c.drawCircle(r.left + pad + ts * 0.4f, r.top + pad + ts * 0.5f, ts * 0.35f, p) }
            lbl(c, p, "REC", r.left + pad + ts, r.top + pad + ts * 0.5f, ts, white, shadow = sh)
            lbl(c, p, "FRONT", r.right - pad, r.top + pad + ts * 0.5f, ts * 0.85f, white, Paint.Align.RIGHT, shadow = sh)
            val secs = 17 + (t * 30f).toInt()
            lbl(c, p, "2026/05/14 08:%02d:%02d".format(42 + secs / 60, secs % 60), r.left + pad, r.bottom - pad - ts * 0.5f, ts, white, shadow = sh)
            val kmh = 52 + (8f * osc(1) + 3f * osc(3, 0.3f)).toInt()
            lbl(c, p, if (i("unit") == 1) "%d mph".format((kmh * 0.621f).toInt()) else "%d km/h".format(kmh), r.right - pad, r.bottom - pad - ts * 0.5f, ts, white, Paint.Align.RIGHT, shadow = sh)
            if (p("gps") > 0.5f) lbl(c, p, "N 48.1372  E 11.5756", r.left + pad, r.bottom - pad - ts * 1.8f, ts * 0.85f, white, shadow = sh)
            true
        },
        colors = listOf(col("color", "Stamp", 0xFFF2F2F2), col("rec", "REC dot", 0xFFFF2A2A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DRONE_HUD, "Drone HUD", K,
        "A drone camera's overlay: height, distance, battery, gimbal angle, a tilting horizon line and a center reticle.",
        listOf(b("horizon", "Horizon line", true), speed("Drifts", 0, 4, 1), lineW(), lineSoft(), ch("reticle", "Reticle", 0, "Circle", "Cross", "Brackets"), f("tilt", "Horizon tilt", 0f, 30f, 4f)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val ts = mn * 0.04f; val hc = col("color")
            val lw = max(1f, u * 0.003f); val ox = r.centerX(); val oy = r.centerY()
            val alt = 42.3f + 1.5f * osc(n); val dist = 118 + (6f * osc(n, 0.25f)).toInt()
            fill(p, 0x66000000); c.drawRect(r.left, r.top, r.right, r.top + ts * 1.8f, p)
            lbl(c, p, "GPS 14", r.left + pad, r.top + ts * 0.9f, ts, hc, shadow = 0)
            lbl(c, p, "READY TO FLY", ox, r.top + ts * 0.9f, ts * 0.9f, 0xFF6BFF8A.toInt(), Paint.Align.CENTER, shadow = 0)
            val bw0 = lbl(c, p, "87%", r.right - pad, r.top + ts * 0.9f, ts, hc, Paint.Align.RIGHT, shadow = 0)
            val bx = r.right - pad - bw0 - ts * 1.9f
            stroke(p, hc, lw); c.drawRect(bx, r.top + ts * 0.55f, bx + ts * 1.4f, r.top + ts * 1.25f, p)
            fill(p, hc); c.drawRect(bx + ts * 0.15f, r.top + ts * 0.7f, bx + ts * 1.1f, r.top + ts * 1.1f, p)
            lbl(c, p, "H %.1f m".format(alt), r.left + pad, r.bottom - pad - ts * 1.6f, ts, hc)
            lbl(c, p, "D %d m".format(dist), r.left + pad, r.bottom - pad - ts * 0.4f, ts, hc)
            lbl(c, p, "GIMBAL -30°", r.right - pad, r.bottom - pad - ts * 1.6f, ts, hc, Paint.Align.RIGHT)
            lbl(c, p, "H.S 4.2 m/s", r.right - pad, r.bottom - pad - ts * 0.4f, ts, hc, Paint.Align.RIGHT)
            if (p("horizon") > 0.5f) {
                c.save(); c.rotate(if (sp == 0) 0f else p("tilt") * osc(n, 0.1f), ox, oy)
                stroke(p, withA(hc, 200), lw); val hw = r.width() * 0.3f
                c.drawLine(ox - hw, oy, ox - hw * 0.3f, oy, p); c.drawLine(ox + hw * 0.3f, oy, ox + hw, oy, p)
                stroke(p, withA(hc, 120), lw * 0.8f)
                for (j in -2..2) if (j != 0) {
                    val y = oy + j * mn * 0.08f; val lx = hw * 0.25f
                    c.drawLine(ox - hw * 0.5f, y, ox - hw * 0.5f + lx, y, p); c.drawLine(ox + hw * 0.5f - lx, y, ox + hw * 0.5f, y, p)
                }
                c.restore()
            }
            stroke(p, hc, lw); val rr = mn * 0.035f
            when (i("reticle")) {
                1 -> { c.drawLine(ox - rr * 1.5f, oy, ox + rr * 1.5f, oy, p); c.drawLine(ox, oy - rr * 1.5f, ox, oy + rr * 1.5f, p) }
                2 -> for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                    val x = ox + sx * rr * 1.5f; val y = oy + sy * rr * 1.5f
                    c.drawLine(x, y, x - sx * rr * 0.6f, y, p); c.drawLine(x, y, x, y - sy * rr * 0.6f, p)
                }
                else -> {
                    c.drawCircle(ox, oy, rr, p)
                    c.drawLine(ox - rr * 2f, oy, ox - rr * 1.3f, oy, p); c.drawLine(ox + rr * 1.3f, oy, ox + rr * 2f, oy, p)
                    c.drawLine(ox, oy + rr * 1.3f, ox, oy + rr * 2f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "HUD", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HISTOGRAM, "Histogram", K,
        "A live RGB histogram of the picture in a see-through box in a corner, like a camera's exposure display.",
        listOf(ch("corner", "Corner", 3, "Top left", "Top right", "Bottom left", "Bottom right"), size("Box size", 0.4f), b("lum", "Brightness line", true), lineW(), lineSoft(), ch("style", "Style", 0, "Filled", "Bars"), f("back", "Box darkness", 0f, 1f, 153f / 255f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bw = mn * (0.3f + 0.35f * p("size")); val bh = bw * 0.55f; val mg = mn * 0.04f
            val corner = i("corner")
            val x0 = if (corner % 2 == 0) r.left + mg else r.right - mg - bw; val y0 = if (corner < 2) r.top + mg else r.bottom - mg - bh
            val nb = 32; val hr = FloatArray(nb); val hg = FloatArray(nb); val hb = FloatArray(nb); val hl = FloatArray(nb)
            runCatching {
                val sz = 64; val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                val mx = Matrix(); mx.setRectToRect(r, RectF(0f, 0f, sz.toFloat(), sz.toFloat()), Matrix.ScaleToFit.FILL)
                (fx.readBitmap(ctx.layer)?.let { BitmapLayer(it) } ?: ctx.layer).draw(Canvas(bmp), mx, Paint(Paint.FILTER_BITMAP_FLAG))
                val px = IntArray(sz * sz); bmp.getPixels(px, 0, sz, 0, 0, sz, sz); bmp.recycle()
                for (v in px) {
                    val a = A(v); if (a < 8) continue
                    val wg = a / 255f
                    hr[R(v) * nb / 256] += wg; hg[G(v) * nb / 256] += wg; hb[B(v) * nb / 256] += wg
                    hl[(lum(v) * (nb - 1)).toInt().coerceIn(0, nb - 1)] += wg
                }
            }
            var mxv = 1e-3f
            for (k in 0 until nb) mxv = max(mxv, max(hr[k], max(hg[k], hb[k])))
            fill(p, ink(p("back")) shl 24); c.drawRoundRect(x0, y0, x0 + bw, y0 + bh, mn * 0.015f, mn * 0.015f, p)
            stroke(p, 0x33FFFFFF, max(1f, mn * 0.003f))
            for (j in 1..3) c.drawLine(x0 + bw * j / 4f, y0, x0 + bw * j / 4f, y0 + bh, p)
            val ip = bw * 0.06f; val left = x0 + ip; val wd = bw - ip * 2f; val base = y0 + bh - ip; val hgt = bh - ip * 2.2f
            fun shape(v: FloatArray): Path {
                val path = Path(); path.moveTo(left, base)
                for (k in 0 until nb) path.lineTo(left + k * wd / (nb - 1), base - cl(v[k] / mxv) * hgt)
                path.lineTo(left + wd, base); path.close(); return path
            }
            val chs = intArrayOf(0xFFFF3B3B.toInt(), 0xFF3BFF5A.toInt(), 0xFF3B7BFF.toInt())
            val bars = i("style") == 1
            for ((k, v) in listOf(hr, hg, hb).withIndex()) {
                fill(p, withA(chs[k], 150)); p.blendMode = BlendMode.PLUS
                if (bars) for (j in 0 until nb) c.drawRect(left + j * wd / nb, base - cl(v[j] / mxv) * hgt, left + (j + 0.8f) * wd / nb, base, p)
                else c.drawPath(shape(v), p)
            }
            p.blendMode = null
            if (p("lum") > 0.5f) {
                var lm = 1e-3f; for (v in hl) lm = max(lm, v)
                val path = Path()
                for (k in 0 until nb) { val x = left + k * wd / (nb - 1); val y = base - cl(hl[k] / lm) * hgt; if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                stroke(p, 0xDDFFFFFF.toInt(), max(1f, mn * 0.004f)); c.drawPath(path, p)
            }
            stroke(p, 0x88FFFFFF.toInt(), max(1f, mn * 0.003f)); c.drawRoundRect(x0, y0, x0 + bw, y0 + bh, mn * 0.015f, mn * 0.015f, p)
            lbl(c, p, "RGB", x0 + ip, y0 + ip + bh * 0.06f, bh * 0.12f, 0xCCFFFFFF.toInt(), shadow = 0)
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PEEK_FINGERS, "Peeking through fingers", K,
        "Too scary to watch: two hands cover the screen and the fingers spread apart to peek, then close again.",
        listOf(f("open", "Spread", 0f, 1f, 0.7f), b("blur", "Out of focus", true), speed("Peeks / loop", 1, 6, 2), lineW(), ch("hands", "Hands", 0, "Both", "Left", "Right"), b("nails", "Nails", false)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val k = p("open") * pulse(n)
            val skin = col("color"); val dark = mix(skin, 0xFF3A2218.toInt(), 0.35f)
            val hw = r.width() / 2f; val palmTop = r.top + r.height() * 0.55f; val len = r.height() * 0.62f; val fw = hw * 0.23f
            val bm = if (p("blur") > 0.5f) BlurMaskFilter(max(0.5f, mn * 0.012f), BlurMaskFilter.Blur.NORMAL) else null
            val hands = when (i("hands")) { 1 -> intArrayOf(-1); 2 -> intArrayOf(1); else -> intArrayOf(-1, 1) }
            for (side in hands) {
                val bx = r.centerX() + side * hw * 0.5f
                linGrad(p, bx - hw * 0.5f, 0f, bx + hw * 0.5f, 0f, intArrayOf(dark, skin, dark)); p.maskFilter = bm
                c.drawRoundRect(bx - hw * 0.52f, palmTop - fw * 0.3f, bx + hw * 0.52f, r.bottom + mn * 0.2f, fw * 0.8f, fw * 0.8f, p)
                for (j in 0..3) {
                    val off = j - 1.5f; val fx0 = bx + off * fw
                    val outer = if (side < 0) j == 0 else j == 3
                    val fl = len * (if (outer) 0.8f else if (j == 1 || j == 2) 1f else 0.92f)
                    c.save(); c.rotate(off * k * 9f, fx0, palmTop + fw)
                    linGrad(p, fx0 - fw / 2f, 0f, fx0 + fw / 2f, 0f, intArrayOf(dark, skin, dark)); p.maskFilter = bm
                    c.drawRoundRect(fx0 - fw * 0.5f, palmTop - fl, fx0 + fw * 0.5f, palmTop + fw * 1.5f, fw * 0.5f, fw * 0.5f, p)
                    stroke(p, withA(dark, 90), fw * 0.05f); p.maskFilter = bm
                    c.drawLine(fx0 - fw * 0.3f, palmTop - fl * 0.45f, fx0 + fw * 0.3f, palmTop - fl * 0.45f, p)
                    if (p("nails") > 0.5f) {
                        fill(p, col("nail")); p.maskFilter = bm
                        c.drawRoundRect(fx0 - fw * 0.3f, palmTop - fl + fw * 0.12f, fx0 + fw * 0.3f, palmTop - fl + fw * 0.8f, fw * 0.3f, fw * 0.3f, p)
                    }
                    c.restore()
                }
            }
            p.maskFilter = null; p.shader = null; true
        },
        colors = listOf(col("color", "Skin", 0xFFE0A884), col("nail", "Nails", 0xFFD6455D)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CHAIN_FENCE, "Chain-link fence", K,
        "Seen through a chain-link fence close to the camera: a soft, out-of-focus diamond mesh that sways a little.",
        listOf(size("Mesh size", 0.4f), f("blur", "Out of focus", 0f, 1f, 0.6f), speed("Sways", 0, 4, 1), lineW(), ch("pattern", "Wire mesh", 0, "Diamonds", "Squares", "Bars")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val s = mn * (0.06f + 0.14f * p("size")); val wc = col("color")
            val dx = if (sp == 0) 0f else osc(n) * s * 0.2f; val dy = if (sp == 0) 0f else osc(n, 0.25f) * s * 0.08f
            val bm = BlurMaskFilter(max(0.5f, s * (0.02f + 0.12f * p("blur"))), BlurMaskFilter.Blur.NORMAL)
            val hgt = r.height() + s * 2f
            c.save(); c.clipRect(r); c.translate(dx, dy)
            val pattern = i("pattern")
            for (pass in 0..1) {
                if (pass == 0) stroke(p, wc, s * 0.12f) else stroke(p, withA(mix(wc, -1, 0.5f), 140), s * 0.04f)
                p.maskFilter = bm
                val o = if (pass == 0) 0f else -s * 0.03f
                if (pattern != 0) {
                    var vx = r.left - s
                    while (vx < r.right + s) { c.drawLine(vx + o, r.top - s, vx + o, r.bottom + s, p); vx += s }
                    if (pattern == 1) { var hy = r.top - s; while (hy < r.bottom + s) { c.drawLine(r.left - s, hy + o, r.right + s, hy + o, p); hy += s } }
                    else { c.drawLine(r.left - s, r.top + s + o, r.right + s, r.top + s + o, p); c.drawLine(r.left - s, r.bottom - s + o, r.right + s, r.bottom - s + o, p) }
                    continue
                }
                var x = r.left - hgt - s
                while (x < r.right + s) {
                    c.drawLine(x + o, r.top - s + o, x + hgt + o, r.top - s + hgt + o, p)
                    c.drawLine(x + o, r.bottom + s + o, x + hgt + o, r.bottom + s - hgt + o, p)
                    x += s
                }
            }
            c.restore(); p.maskFilter = null; true
        },
        colors = listOf(col("color", "Wire", 0xFF5A5E62)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SCORE_BUG, "Score bug", K,
        "A sports broadcast's score bug: two team names, the score, the period and a running clock, flashing when someone scores.",
        listOf(speed("Goals / loop", 1, 6, 2), b("clock", "Game clock", true), ch("corner", "Corner", 0, "Top left", "Top right", "Bottom left", "Bottom right")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val ts = mn * 0.045f; val pad = mn * 0.035f; val st = step(n); val q = fr(n * t)
            val names = m.text.split(' ').filter { it.isNotBlank() }
            val na = names.getOrElse(0) { "HOM" }.take(4).uppercase(); val nb = names.getOrElse(1) { "AWY" }.take(4).uppercase()
            val sa = 1 + (st + 1) / 2; val sb = st / 2; val homeScored = st % 2 == 0
            val bh = ts * 1.6f; val tw = ts * 3.2f; val sw = ts * 1.6f; val cw = if (p("clock") > 0.5f) ts * 5f else 0f
            val total = tw * 2f + sw * 2f + cw
            val corner = i("corner")
            val x0 = if (corner % 2 == 0) r.left + pad else r.right - pad - total; val y0 = if (corner < 2) r.top + pad else r.bottom - pad - bh
            fill(p, 0xE6101418.toInt()); c.drawRoundRect(x0, y0, x0 + total, y0 + bh, bh * 0.2f, bh * 0.2f, p)
            fill(p, col("color")); c.drawRect(x0, y0, x0 + tw, y0 + bh, p)
            fill(p, col("away")); c.drawRect(x0 + tw + sw * 2f, y0, x0 + tw * 2f + sw * 2f, y0 + bh, p)
            fill(p, 0xFFF2F2F2.toInt()); c.drawRect(x0 + tw, y0, x0 + tw + sw * 2f, y0 + bh, p)
            if (q < 0.15f) {
                val fx0 = if (homeScored) x0 + tw else x0 + tw + sw
                fill(p, withA(0xFFFFD21F.toInt(), ink(1f - q / 0.15f))); c.drawRect(fx0, y0, fx0 + sw, y0 + bh, p)
            }
            val my = y0 + bh / 2f
            lbl(c, p, na, x0 + tw / 2f, my, ts, -1, Paint.Align.CENTER, mono = false, shadow = 0)
            lbl(c, p, nb, x0 + tw * 1.5f + sw * 2f, my, ts, -1, Paint.Align.CENTER, mono = false, shadow = 0)
            lbl(c, p, sa.toString(), x0 + tw + sw / 2f, my, ts * 1.1f, 0xFF111111.toInt(), Paint.Align.CENTER, mono = false, shadow = 0)
            lbl(c, p, sb.toString(), x0 + tw + sw * 1.5f, my, ts * 1.1f, 0xFF111111.toInt(), Paint.Align.CENTER, mono = false, shadow = 0)
            if (cw > 0f) {
                val secs = 754 - (t * 40f).toInt()
                lbl(c, p, "2ND %d:%02d".format(secs / 60, secs % 60), x0 + tw * 2f + sw * 2f + cw / 2f, my, ts * 0.9f, -1, Paint.Align.CENTER, shadow = 0)
            }
            true
        },
        colors = listOf(col("color", "Home", 0xFFD62839), col("away", "Away", 0xFF1E5AD6)), blend = ModBlend.OVER, clip = false, text = "HOM AWY",
    )
    fx(
        EffectType.NOW_PLAYING, "Now playing", K,
        "A music player card: a little cover of the view, the song title and artist, a moving progress bar and playback buttons.",
        listOf(b("buttons", "Buttons", true), speed("Plays / loop", 1, 4, 1), ch("place", "Card at", 0, "Bottom", "Top", "Middle")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val ch0 = mn * 0.3f; val q = fr(n * t); val ac = col("color")
            val cardTop = when (i("place")) { 1 -> r.top + pad; 2 -> r.centerY() - ch0 / 2f; else -> r.bottom - pad - ch0 }
            val card = RectF(r.left + pad, cardTop, r.right - pad, if (i("place") == 0) r.bottom - pad else cardTop + ch0); val rad = mn * 0.04f
            fill(p, col("card")); c.drawRoundRect(card, rad, rad, p)
            val ts0 = ch0 - pad * 1.2f; val thumb = RectF(card.left + pad * 0.6f, card.top + pad * 0.6f, card.left + pad * 0.6f + ts0, card.top + pad * 0.6f + ts0)
            c.save(); c.clipPath(c13round(thumb, mn * 0.015f))
            fill(p, 0xFF2C2C33.toInt()); c.drawRect(thumb, p)
            val s0 = min(r.width(), r.height())
            val mx = Matrix(); mx.setRectToRect(RectF(r.centerX() - s0 / 2f, r.centerY() - s0 / 2f, r.centerX() + s0 / 2f, r.centerY() + s0 / 2f), thumb, Matrix.ScaleToFit.FILL)
            lay(c, p, mx); c.restore()
            val tx = thumb.right + pad * 0.6f; val tr = card.right - pad * 0.6f
            lbl(c, p, m.text.ifBlank { "Summer Loop" }, tx, card.top + ch0 * 0.22f, ch0 * 0.16f, -1, mono = false, shadow = 0)
            lbl(c, p, "The Pixels", tx, card.top + ch0 * 0.42f, ch0 * 0.12f, 0xFFA8A8B0.toInt(), mono = false, bold = false, shadow = 0)
            val by = card.top + ch0 * 0.66f; val bh = max(2f, mn * 0.008f)
            fill(p, 0x55FFFFFF); c.drawRoundRect(tx, by - bh / 2f, tr, by + bh / 2f, bh / 2f, bh / 2f, p)
            val xp = lerp(tx, tr, q)
            fill(p, ac); c.drawRoundRect(tx, by - bh / 2f, xp, by + bh / 2f, bh / 2f, bh / 2f, p); fill(p, -1); c.drawCircle(xp, by, bh * 1.6f, p)
            val secs = (q * 195f).toInt()
            lbl(c, p, "%d:%02d".format(secs / 60, secs % 60), tx, card.top + ch0 * 0.84f, ch0 * 0.1f, 0xFFA8A8B0.toInt(), mono = false, bold = false, shadow = 0)
            lbl(c, p, "3:15", tr, card.top + ch0 * 0.84f, ch0 * 0.1f, 0xFFA8A8B0.toInt(), Paint.Align.RIGHT, mono = false, bold = false, shadow = 0)
            if (p("buttons") > 0.5f) {
                val iy = card.top + ch0 * 0.24f; val s = ch0 * 0.16f; val bx = tr - s * 0.4f
                fill(p, -1)
                c.drawPath(c13tri(bx - s * 0.1f, iy, s * 0.7f), p); c.drawRect(bx + s * 0.25f, iy - s * 0.35f, bx + s * 0.35f, iy + s * 0.35f, p)
                c.drawRect(bx - s * 1.5f, iy - s * 0.4f, bx - s * 1.32f, iy + s * 0.4f, p); c.drawRect(bx - s * 1.15f, iy - s * 0.4f, bx - s * 0.97f, iy + s * 0.4f, p)
                c.drawPath(c13tri(bx - s * 2.4f, iy, s * 0.7f, -1f), p); c.drawRect(bx - s * 2.85f, iy - s * 0.35f, bx - s * 2.75f, iy + s * 0.35f, p)
            }
            true
        },
        colors = listOf(col("color", "Progress", 0xFFFF7A45), col("card", "Card", 0xE01A1A1F)), blend = ModBlend.OVER, clip = false, text = "Summer Loop",
    )
    fx(
        EffectType.LOCK_SCREEN, "Lock screen", K,
        "A phone's lock screen over the view: a padlock, a big clock and date, notification cards and a swipe-up bar.",
        listOf(n("count", "Notifications", 0, 3, 2, TrackHint.PLAIN), b("dim", "Darken", true), lineW(), lineSoft(), n("hour", "Hour", 0, 23, 7, TrackHint.PLAIN), n("minute", "Minute", 0, 59, 30, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val ox = r.centerX(); val pad = mn * 0.05f
            if (p("dim") > 0.5f) { linGrad(p, 0f, r.top, 0f, r.bottom, intArrayOf(0x88000000.toInt(), 0x22000000, 0x66000000)); c.drawRect(r, p); p.shader = null }
            val ly = r.top + mn * 0.06f; val ls = mn * 0.03f
            stroke(p, -1, max(1f, ls * 0.25f)); c.drawArc(ox - ls * 0.6f, ly - ls * 1.1f, ox + ls * 0.6f, ly + ls * 0.1f, 180f, 180f, false, p)
            c.drawLine(ox - ls * 0.6f, ly - ls * 0.5f, ox - ls * 0.6f, ly, p); c.drawLine(ox + ls * 0.6f, ly - ls * 0.5f, ox + ls * 0.6f, ly, p)
            fill(p, -1); c.drawRoundRect(ox - ls, ly - ls * 0.05f, ox + ls, ly + ls * 1.2f, ls * 0.25f, ls * 0.25f, p)
            c13txt(c, p, "%02d:%02d".format(java.util.Locale.ROOT, i("hour"), i("minute")), ox, r.top + mn * 0.2f, mn * 0.2f, col("color"), tf = Typeface.create(Typeface.DEFAULT, Typeface.BOLD), shadow = 0x55000000)
            c13txt(c, p, "Monday, 14 May", ox, r.top + mn * 0.33f, mn * 0.045f, -1, tf = Typeface.DEFAULT, shadow = 0x55000000)
            val chh = mn * 0.13f; val gap = mn * 0.02f
            for (k in 0 until i("count")) {
                val y0 = r.top + r.height() * 0.42f + k * (chh + gap)
                val card = RectF(r.left + pad, y0, r.right - pad, y0 + chh)
                fill(p, 0xD9F2F2F4.toInt()); c.drawRoundRect(card, chh * 0.22f, chh * 0.22f, p)
                val isz = chh * 0.5f; val ix = card.left + chh * 0.25f; val iy = card.top + (chh - isz) / 2f
                fill(p, fromHsv(0.55f + k * 0.27f, 0.6f, 0.95f)); c.drawRoundRect(ix, iy, ix + isz, iy + isz, isz * 0.25f, isz * 0.25f, p)
                val tx = ix + isz + chh * 0.2f
                lbl(c, p, if (k == 0) m.text.ifBlank { "Message" } else if (k == 1) "Reminder" else "Weather", tx, card.top + chh * 0.33f, chh * 0.2f, 0xFF111111.toInt(), mono = false, shadow = 0)
                lbl(c, p, when (k) { 0 -> "See you at 8!"; 1 -> "Water the plants"; else -> "Sunny, 24°" }, tx, card.top + chh * 0.67f, chh * 0.18f, 0xFF555555.toInt(), mono = false, bold = false, shadow = 0)
                lbl(c, p, if (k == 0) "now" else "${k * 5}m ago", card.right - chh * 0.2f, card.top + chh * 0.33f, chh * 0.15f, 0xFF777777.toInt(), Paint.Align.RIGHT, mono = false, bold = false, shadow = 0)
            }
            val by = r.bottom - mn * 0.04f + osc(1) * mn * 0.006f
            fill(p, 0xDDFFFFFF.toInt()); c.drawRoundRect(ox - mn * 0.17f, by - mn * 0.005f, ox + mn * 0.17f, by + mn * 0.005f, mn * 0.005f, mn * 0.005f, p)
            c13txt(c, p, "Swipe up to open", ox, by - mn * 0.04f, mn * 0.03f, 0xCCFFFFFF.toInt(), tf = Typeface.DEFAULT)
            val cr = mn * 0.05f
            for (sx in intArrayOf(-1, 1)) {
                val bx = if (sx < 0) r.left + pad + cr else r.right - pad - cr; val bcy = by - mn * 0.1f
                fill(p, 0x66000000); c.drawCircle(bx, bcy, cr, p)
                fill(p, -1)
                if (sx < 0) c.drawRoundRect(bx - cr * 0.18f, bcy - cr * 0.5f, bx + cr * 0.18f, bcy + cr * 0.45f, cr * 0.08f, cr * 0.08f, p)
                else { c.drawRoundRect(bx - cr * 0.5f, bcy - cr * 0.3f, bx + cr * 0.5f, bcy + cr * 0.35f, cr * 0.1f, cr * 0.1f, p); fill(p, 0x99000000.toInt()); c.drawCircle(bx, bcy + cr * 0.02f, cr * 0.18f, p) }
            }
            true
        },
        colors = listOf(col("color", "Clock", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, text = "Message",
    )
    fx(
        EffectType.NOTIFICATION, "Notification banner", K,
        "A notification banner drops in from the top with an app icon, a title and a message, stays a moment, then slides away.",
        listOf(ch("style", "Style", 0, "Light", "Dark"), speed("Banners / loop", 1, 4, 1), ch("from", "Comes from", 0, "Top", "Bottom")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            val inK = sm(0f, 0.08f, q) * (1f - sm(0.7f, 0.8f, q)); if (inK <= 0.001f) return@draw false
            val bh = mn * 0.17f; val pad = mn * 0.035f; val low = i("from") == 1
            val y0 = if (low) r.bottom - pad - bh + (1f - inK) * (bh + pad * 2f) else r.top + pad - (1f - inK) * (bh + pad * 2f); val dark = i("style") == 1
            val card = RectF(r.left + pad, y0, r.right - pad, y0 + bh); val rad = bh * 0.25f
            fill(p, 0x33000000); c.drawRoundRect(card.left, card.top + bh * 0.05f, card.right, card.bottom + bh * 0.05f, rad, rad, p)
            fill(p, if (dark) 0xF0202024.toInt() else 0xF2F5F5F7.toInt()); c.drawRoundRect(card, rad, rad, p)
            val isz = bh * 0.5f; val ix = card.left + bh * 0.25f; val iy = card.top + (bh - isz) / 2f
            fill(p, col("color")); c.drawRoundRect(ix, iy, ix + isz, iy + isz, isz * 0.25f, isz * 0.25f, p)
            fill(p, -1); val gx = ix + isz / 2f; val gy = iy + isz / 2f
            c.drawRoundRect(gx - isz * 0.28f, gy - isz * 0.22f, gx + isz * 0.28f, gy + isz * 0.16f, isz * 0.12f, isz * 0.12f, p)
            c.drawPath(Path().apply { moveTo(gx - isz * 0.15f, gy + isz * 0.1f); lineTo(gx - isz * 0.22f, gy + isz * 0.3f); lineTo(gx, gy + isz * 0.12f); close() }, p)
            val tx = ix + isz + bh * 0.2f; val fg = if (dark) -1 else 0xFF111111.toInt(); val sub = if (dark) 0xFFB0B0B8.toInt() else 0xFF555555.toInt()
            lbl(c, p, m.text.ifBlank { "New message" }, tx, card.top + bh * 0.34f, bh * 0.2f, fg, mono = false, shadow = 0)
            lbl(c, p, "Hey! Are you coming tonight?", tx, card.top + bh * 0.66f, bh * 0.17f, sub, mono = false, bold = false, shadow = 0)
            lbl(c, p, "now", card.right - bh * 0.2f, card.top + bh * 0.3f, bh * 0.14f, sub, Paint.Align.RIGHT, mono = false, bold = false, shadow = 0)
            true
        },
        colors = listOf(col("color", "App icon", 0xFF4C8DFF)), blend = ModBlend.OVER, clip = false, text = "New message",
    )
    fx(
        EffectType.PAUSE_MENU, "Pause menu", K,
        "The game is paused: the picture goes dim and soft, a PAUSED title and a menu appear, with a blinking selector moving.",
        listOf(amount("Dim", 0.6f), f("blur", "Blur", 0f, 1f, 0.5f), speed("Selector moves", 1, 6, 3), ch("side", "Menu side", 0, "Middle", "Left", "Right")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val ox = r.centerX() + when (i("side")) { 1 -> -r.width() * 0.22f; 2 -> r.width() * 0.22f; else -> 0f }; val oy = r.centerY(); val ac = col("color")
            val bl = if (p("blur") > 0f) fx.blurred(ctx.layer, max(1f, p("blur") * mn * 0.03f), true, true) else ctx.layer
            val k = 1f - amt * 0.75f
            p.reset(); p.isFilterBitmap = true; p.colorFilter = ColorMatrixColorFilter(scaleCm(k, k, k)); bl.draw(c, 0f, 0f, p); p.colorFilter = null
            fill(p, withA(C13_BLACK, ink(amt * 0.35f))); c.drawRect(r, p)
            text(c, p, m.text.ifBlank { "PAUSED" }, ox, r.top + r.height() * 0.3f, mn * 0.13f, col("title"), C13_BLACK)
            val items = listOf("RESUME", "OPTIONS", "QUIT"); val sel = step(n) % 3; val ts = mn * 0.055f
            for ((j, s) in items.withIndex()) {
                val y = oy + j * mn * 0.1f
                val w0 = lbl(c, p, s, ox, y, ts, if (j == sel) ac else 0xCCFFFFFF.toInt(), Paint.Align.CENTER)
                if (j == sel && step(n * 8) % 2 == 0) { fill(p, ac); c.drawPath(c13tri(ox - w0 / 2f - ts * 0.8f, y, ts * 0.7f), p) }
            }
            true
        },
        colors = listOf(col("color", "Selected", 0xFFFFD23F), col("title", "Title", 0xFFFFFFFF)), clip = false, text = "PAUSED",
    )
    fx(
        EffectType.VERSUS_HUD, "Fighting game HUD", K,
        "A fighting game's HUD: two health bars that drain with hits, player names, a round timer and markers, and ROUND 1 / FIGHT! at the start.",
        listOf(b("intro", "ROUND / FIGHT intro", true), speed("Rounds / loop", 1, 4, 1), lineW(), lineSoft(), f("hits", "Damage taken", 0f, 1.8f, 1f)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val pad = mn * 0.04f; val bh = mn * 0.045f; val tw = mn * 0.14f
            val bw = (r.width() - pad * 2f - tw) / 2f - pad * 0.5f; val hc = col("color"); val ox = r.centerX(); val y0 = r.top + pad
            val names = m.text.split(' ').filter { it.isNotBlank() }
            val hp = floatArrayOf(1f - floor(cl((q - 0.25f) / 0.7f) * 5f) * 0.11f * p("hits"), 1f - floor(cl((q - 0.3f) / 0.7f) * 4f) * 0.13f * p("hits"))
            for (side in 0..1) {
                val x0 = if (side == 0) r.left + pad else ox + tw / 2f + pad * 0.5f
                fill(p, 0xCC1A1A1A.toInt()); c.drawRect(x0, y0, x0 + bw, y0 + bh, p)
                fill(p, col("lost"))
                val h = hp[side]
                if (side == 0) { c.drawRect(x0 + bw * (1f - h), y0, x0 + bw, y0 + bh, p) } else c.drawRect(x0, y0, x0 + bw * h, y0 + bh, p)
                fill(p, hc)
                if (side == 0) c.drawRect(x0 + bw * (1f - h) + bw * 0.02f, y0, x0 + bw, y0 + bh, p) else c.drawRect(x0, y0, x0 + bw * h - bw * 0.02f, y0 + bh, p)
                stroke(p, -1, max(1f, mn * 0.004f)); c.drawRect(x0, y0, x0 + bw, y0 + bh, p)
                val nm = names.getOrElse(side) { if (side == 0) "KAI" else "ROXY" }.uppercase()
                lbl(c, p, nm, if (side == 0) x0 else x0 + bw, y0 + bh * 1.8f, bh * 0.8f, -1, if (side == 0) Paint.Align.LEFT else Paint.Align.RIGHT)
                for (j in 0..1) {
                    val mx0 = if (side == 0) x0 + bw - bh * 0.5f - j * bh * 0.9f else x0 + bh * 0.5f + j * bh * 0.9f
                    if (j == 0 && side == 0) fill(p, hc) else fill(p, 0x66FFFFFF); c.drawCircle(mx0, y0 + bh * 1.8f, bh * 0.3f, p)
                }
            }
            fill(p, 0xE6101010.toInt()); c.drawRoundRect(ox - tw / 2f, y0 - bh * 0.3f, ox + tw / 2f, y0 + bh * 1.6f, bh * 0.2f, bh * 0.2f, p)
            lbl(c, p, "%02d".format(99 - (q * 60f).toInt()), ox, y0 + bh * 0.65f, bh * 1.3f, -1, Paint.Align.CENTER, shadow = 0)
            if (p("intro") > 0.5f && q < 0.22f) {
                val first = q < 0.11f; val qq = if (first) q / 0.11f else (q - 0.11f) / 0.11f
                val sz = mn * 0.16f * (1f + 0.4f * (1f - sm(0f, 0.25f, qq)))
                text(c, p, if (first) "ROUND 1" else "FIGHT!", ox, r.centerY(), sz, if (first) hc else 0xFFFF3B30.toInt(), C13_BLACK)
            }
            true
        },
        colors = listOf(col("color", "Health", 0xFFFFD21F), col("lost", "Lost health", 0xFFD32F2F)), blend = ModBlend.OVER, clip = false, text = "KAI ROXY",
    )
    fx(
        EffectType.RACING_HUD, "Racing HUD", K,
        "A racing game's HUD: speedometer with a swinging needle and gear, lap counter, lap time, position and a mini track map.",
        listOf(b("map", "Track map", true), speed("Laps / loop", 1, 4, 1), lineW(), lineSoft(), n("laps", "Laps in race", 2, 9, 3, TrackHint.PLAIN), ch("unit", "Speed unit", 0, "km/h", "mph")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val pad = mn * 0.04f; val ts = mn * 0.045f
            val v = 150f + 90f * osc(n * 2, 0.1f) + 20f * osc(n * 5)
            val rr = mn * 0.15f; val dx = r.right - pad - rr; val dy = r.bottom - pad - rr
            fill(p, 0xAA000000.toInt()); c.drawCircle(dx, dy, rr, p)
            stroke(p, 0xFFEEEEEE.toInt(), max(1f, rr * 0.03f))
            for (k in 0..14) {
                val a = (135f + 270f * k / 14f) * PIF / 180f; val i0 = if (k % 2 == 0) 0.78f else 0.86f
                c.drawLine(dx + cos(a) * rr * i0, dy + sin(a) * rr * i0, dx + cos(a) * rr * 0.95f, dy + sin(a) * rr * 0.95f, p)
            }
            val na = (135f + 270f * v / 300f) * PIF / 180f
            stroke(p, col("color"), max(1.5f, rr * 0.05f)); c.drawLine(dx, dy, dx + cos(na) * rr * 0.85f, dy + sin(na) * rr * 0.85f, p)
            fill(p, 0xFF333333.toInt()); c.drawCircle(dx, dy, rr * 0.1f, p)
            lbl(c, p, "%3d".format((if (i("unit") == 1) v * 0.621f else v).toInt()), dx, dy + rr * 0.45f, rr * 0.28f, -1, Paint.Align.CENTER, shadow = 0)
            lbl(c, p, if (i("unit") == 1) "mph" else "km/h", dx, dy + rr * 0.7f, rr * 0.13f, 0xFFBBBBBB.toInt(), Paint.Align.CENTER, shadow = 0)
            val gear = (1 + (v / 50f).toInt()).coerceAtMost(6)
            fill(p, 0xAA000000.toInt()); c.drawRoundRect(dx - rr - ts * 2.2f, dy - ts, dx - rr - ts * 0.4f, dy + ts, ts * 0.2f, ts * 0.2f, p)
            lbl(c, p, gear.toString(), dx - rr - ts * 1.3f, dy, ts * 1.4f, 0xFFFFD23F.toInt(), Paint.Align.CENTER, shadow = 0)
            val lap = floor(n * t).toInt() % i("laps") + 1
            lbl(c, p, "LAP $lap/${i("laps")}", r.left + pad, r.top + pad + ts * 0.5f, ts, -1)
            val ms = (q * 84000f).toInt()
            lbl(c, p, "%d:%02d.%02d".format(ms / 60000, ms / 1000 % 60, ms / 10 % 100), r.left + pad, r.top + pad + ts * 1.7f, ts * 0.8f, 0xFFDDDDDD.toInt())
            lbl(c, p, "POS", r.right - pad - ts * 2.6f, r.top + pad + ts * 0.5f, ts * 0.7f, 0xFFDDDDDD.toInt(), Paint.Align.RIGHT)
            lbl(c, p, "2/8", r.right - pad, r.top + pad + ts * 0.6f, ts * 1.4f, -1, Paint.Align.RIGHT)
            if (p("map") > 0.5f) {
                val ms0 = mn * 0.26f; val mx = r.left + pad; val my = r.bottom - pad - ms0
                fill(p, 0x88000000.toInt()); c.drawRoundRect(mx, my, mx + ms0, my + ms0, ms0 * 0.08f, ms0 * 0.08f, p)
                val tr = Path().apply {
                    moveTo(mx + ms0 * 0.2f, my + ms0 * 0.7f)
                    cubicTo(mx + ms0 * 0.1f, my + ms0 * 0.2f, mx + ms0 * 0.45f, my + ms0 * 0.05f, mx + ms0 * 0.6f, my + ms0 * 0.3f)
                    cubicTo(mx + ms0 * 0.7f, my + ms0 * 0.45f, mx + ms0 * 0.95f, my + ms0 * 0.3f, mx + ms0 * 0.85f, my + ms0 * 0.7f)
                    cubicTo(mx + ms0 * 0.78f, my + ms0 * 0.95f, mx + ms0 * 0.3f, my + ms0 * 0.95f, mx + ms0 * 0.2f, my + ms0 * 0.7f)
                    close()
                }
                stroke(p, 0xCCFFFFFF.toInt(), max(1.5f, ms0 * 0.04f)); c.drawPath(tr, p)
                val pm = PathMeasure(tr, true); val pos = FloatArray(2)
                for ((k, off) in floatArrayOf(0f, -0.06f, 0.11f).withIndex()) {
                    pm.getPosTan(pm.length * fr(q + off), pos, null)
                    fill(p, if (k == 0) 0xFFFF3B30.toInt() else 0xFFFFD23F.toInt()); c.drawCircle(pos[0], pos[1], ms0 * (if (k == 0) 0.05f else 0.035f), p)
                }
            }
            true
        },
        colors = listOf(col("color", "Needle", 0xFFFF3B30)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BATTLE_MENU, "Battle menu", K,
        "A retro role-playing battle: a command box with a moving cursor, the party's HP and MP bars, and a damage number popping up.",
        listOf(b("damage", "Damage numbers", true), speed("Turns / loop", 1, 6, 2), lineW(), lineSoft(), n("hit", "Damage number", 1, 999, 128, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val boxH = r.height() * 0.32f; val pad = mn * 0.025f; val bc = col("color")
            val box = RectF(r.left + pad, r.bottom - pad - boxH, r.right - pad, r.bottom - pad)
            val split = box.left + box.width() * 0.38f
            for (bx in listOf(RectF(box.left, box.top, split - pad * 0.3f, box.bottom), RectF(split + pad * 0.3f, box.top, box.right, box.bottom))) {
                linGrad(p, 0f, bx.top, 0f, bx.bottom, intArrayOf(bc, mix(bc, C13_BLACK, 0.5f))); c.drawRoundRect(bx, mn * 0.015f, mn * 0.015f, p); p.shader = null
                stroke(p, -1, max(1.5f, mn * 0.008f)); c.drawRoundRect(bx, mn * 0.015f, mn * 0.015f, p)
            }
            val ts = boxH * 0.15f; val sel = step(n * 2) % 4
            for ((j, s) in listOf("ATTACK", "MAGIC", "ITEM", "RUN").withIndex()) {
                val y = box.top + boxH * (0.2f + 0.2f * j)
                lbl(c, p, s, box.left + ts * 1.6f, y, ts, -1)
                if (j == sel && step(n * 12) % 2 == 0) { fill(p, -1); c.drawPath(c13tri(box.left + ts * 0.8f, y, ts * 0.8f), p) }
            }
            val px = split + pad * 0.3f + ts * 0.6f; val bw = box.right - px - ts * 0.6f
            for ((k, nm) in listOf("HERO", "MAGE").withIndex()) {
                val y = box.top + boxH * (0.25f + 0.42f * k); val hp = if (k == 0) 245 - step(n) % 2 * 12 else 180; val mhp = if (k == 0) 300 else 220
                lbl(c, p, nm, px, y, ts, -1)
                lbl(c, p, "HP %d/%d".format(hp, mhp), px + bw, y, ts * 0.85f, -1, Paint.Align.RIGHT)
                val by = y + ts * 0.9f; val bh = ts * 0.3f
                fill(p, 0x55000000); c.drawRect(px, by, px + bw, by + bh, p)
                fill(p, 0xFF4CDB5A.toInt()); c.drawRect(px, by, px + bw * hp / mhp, by + bh, p)
                fill(p, 0x55000000); c.drawRect(px, by + bh * 1.4f, px + bw * 0.6f, by + bh * 2.4f, p)
                fill(p, 0xFF4C9BFF.toInt()); c.drawRect(px, by + bh * 1.4f, px + bw * 0.6f * (if (k == 0) 0.4f else 0.8f), by + bh * 2.4f, p)
            }
            if (p("damage") > 0.5f) {
                val qq = fr(n * t); val y = cy - mn * 0.1f - qq * mn * 0.15f
                val a = 1f - sm(0.6f, 1f, qq)
                if (a > 0.01f) text(c, p, i("hit").toString(), cx, y, mn * 0.09f * (1f + 0.4f * (1f - sm(0f, 0.1f, qq))), withA(-1, ink(a)), withA(col("damageEdge"), ink(a)))
            }
            true
        },
        colors = listOf(col("color", "Window", 0xFF1C2C8C), col("damageEdge", "Damage outline", 0xFF8A0000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HANDHELD_CONSOLE, "Handheld console", K,
        "The view on a handheld game console: a plastic body with a dark bezel, a d-pad, A and B buttons and a power light.",
        listOf(size("Body", 0.4f), b("led", "Power light", true), speed("Button presses", 0, 8, 2), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val side = mn * (0.16f + 0.16f * p("size")); val m0 = mn * 0.06f; val bc = col("color")
            val bez = RectF(r.left + side, r.top + m0 * 0.6f, r.right - side, r.bottom - m0 * 0.8f)
            val bi = m0 * 0.5f; val hole = RectF(bez.left + bi, bez.top + bi, bez.right - bi, bez.bottom - bi * 1.6f)
            linGrad(p, r.left, r.top, r.left, r.bottom, intArrayOf(mix(bc, -1, 0.15f), mix(bc, C13_BLACK, 0.2f))); c.drawPath(frameHole(r, bez, m0 * 0.5f), p); p.shader = null
            fill(p, 0xFF202226.toInt())
            c.drawPath(Path().apply { fillType = Path.FillType.EVEN_ODD; addRoundRect(bez, m0 * 0.5f, m0 * 0.5f, Path.Direction.CW); addRect(hole, Path.Direction.CW) }, p)
            if (p("led") > 0.5f) {
                fill(p, withA(0xFFFF3030.toInt(), ink(0.6f + 0.4f * osc(2)))); c.drawCircle(bez.left + bi * 0.6f, bez.bottom - bi * 0.8f, bi * 0.25f, p)
                lbl(c, p, "POWER", bez.left + bi * 1.1f, bez.bottom - bi * 0.8f, bi * 0.45f, 0xFF9A9A9A.toInt(), shadow = 0)
            }
            val ox = r.left + side / 2f; val oy = r.centerY(); val a = side * 0.17f; val l = side * 0.55f
            fill(p, 0xFF1E1E22.toInt())
            c.drawRoundRect(ox - l / 2f, oy - a / 2f, ox + l / 2f, oy + a / 2f, a * 0.2f, a * 0.2f, p)
            c.drawRoundRect(ox - a / 2f, oy - l / 2f, ox + a / 2f, oy + l / 2f, a * 0.2f, a * 0.2f, p)
            fill(p, 0xFF3A3A40.toInt()); c.drawCircle(ox, oy, a * 0.25f, p)
            val press = sp > 0 && step(n * 4) % 4 == 0
            val br = side * 0.13f; val ax = r.right - side * 0.32f; val bxx = r.right - side * 0.66f
            for ((k, pos) in listOf(ax to oy - side * 0.12f, bxx to oy + side * 0.12f).withIndex()) {
                val bt = col("button")
                fill(p, if (k == 0 && press) (if (bt == 0xFFE84855.toInt()) 0xFF9E2A36.toInt() else mix(bt, C13_BLACK, 0.32f)) else bt); c.drawCircle(pos.first, pos.second, br, p)
                lbl(c, p, if (k == 0) "A" else "B", pos.first, pos.second + br * 1.7f, br * 0.7f, 0xFF333333.toInt(), Paint.Align.CENTER, shadow = 0)
            }
            fill(p, 0xFF55555C.toInt())
            for (k in 0..1) { val px = r.right - side * (0.35f + 0.3f * k); val py = r.bottom - m0 - side * 0.3f; c.drawRoundRect(px - side * 0.1f, py - side * 0.03f, px + side * 0.1f, py + side * 0.03f, side * 0.03f, side * 0.03f, p) }
            stroke(p, 0x44000000, max(1f, side * 0.025f))
            for (k in 0..4) { val sx = r.left + side * (0.2f + k * 0.12f); c.drawLine(sx, r.bottom - m0 - side * 0.1f, sx + side * 0.15f, r.bottom - m0 - side * 0.45f, p) }
            true
        },
        colors = listOf(col("color", "Body", 0xFF6C5CE7), col("button", "Buttons", 0xFFE84855)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LAPTOP, "Laptop screen", K,
        "The view on a laptop: a dark bezel with a webcam dot, the hinge and a slice of the keyboard at the bottom.",
        listOf(size("Bezel", 0.3f), b("keys", "Keyboard", true), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bz = mn * (0.025f + 0.05f * p("size")); val bc = col("color")
            val kb = if (p("keys") > 0.5f) r.height() * 0.2f else bz * 1.5f; val baseTop = r.bottom - kb
            val inner = RectF(r.left + bz, r.top + bz * 1.3f, r.right - bz, baseTop - bz * 1.4f)
            fill(p, 0xFF141518.toInt()); c.drawPath(frameHole(r, inner, mn * 0.01f), p)
            stroke(p, bc, max(1f, mn * 0.006f)); c.drawRect(r.left, r.top, r.right, baseTop, p)
            fill(p, 0xFF050506.toInt()); c.drawCircle(inner.centerX(), r.top + bz * 0.65f, bz * 0.22f, p)
            fill(p, 0xFF2C3A55.toInt()); c.drawCircle(inner.centerX(), r.top + bz * 0.65f, bz * 0.1f, p)
            fill(p, col("led")); c.drawCircle(inner.centerX() + bz * 0.5f, r.top + bz * 0.65f, bz * 0.06f, p)
            fill(p, 0xFF2A2B2F.toInt()); c.drawRect(r.left + r.width() * 0.08f, baseTop - bz * 0.4f, r.right - r.width() * 0.08f, baseTop, p)
            val deck = Path().apply { moveTo(r.left, baseTop); lineTo(r.right, baseTop); lineTo(r.right + r.width() * 0.04f, r.bottom + 2f); lineTo(r.left - r.width() * 0.04f, r.bottom + 2f); close() }
            linGrad(p, 0f, baseTop, 0f, r.bottom, intArrayOf(mix(bc, -1, 0.25f), mix(bc, C13_BLACK, 0.15f))); c.drawPath(deck, p); p.shader = null
            if (p("keys") > 0.5f) {
                val rows = 4; val cols = 12; fill(p, col("keycap"))
                for (j in 0 until rows) {
                    val f0 = j / rows.toFloat(); val f1 = (j + 0.8f) / rows
                    val y0 = baseTop + kb * (0.12f + 0.62f * f0); val y1 = baseTop + kb * (0.12f + 0.62f * f1)
                    val spread = 0.9f + 0.08f * f0; val wRow = r.width() * spread * 0.92f; val x0 = r.centerX() - wRow / 2f
                    for (k in 0 until cols) {
                        val kw = wRow / cols
                        c.drawRoundRect(x0 + k * kw + kw * 0.08f, y0, x0 + (k + 1) * kw - kw * 0.08f, y1, kw * 0.12f, kw * 0.12f, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Body", 0xFFB8BCC2), col("keycap", "Keys", 0xFF2B2C30), col("led", "Camera light", 0xFF3BD16F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.GROUND_GLASS, "Ground glass", K,
        "Looking down into a twin-lens camera: a square, mirrored picture on ground glass with a grid and a bright middle, dark hood around.",
        listOf(b("mirror", "Mirrored", true), b("grid", "Grid", true), amount("Edge falloff", 0.5f), speed("Sways", 0, 4, 1), lineW(), lineSoft(), n("div", "Grid divisions", 2, 8, 3, TrackHint.PLAIN), f("square", "Screen size", 0.5f, 0.98f, 0.84f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val s = mn * p("square"); val div = i("div")
            val ox = r.centerX() + (if (sp == 0) 0f else osc(n) * mn * 0.01f); val oy = r.centerY() + (if (sp == 0) 0f else osc(n, 0.25f) * mn * 0.006f)
            val sq = RectF(ox - s / 2f, oy - s / 2f, ox + s / 2f, oy + s / 2f)
            fill(p, col("color")); c.drawRect(r, p)
            val walls = listOf(
                floatArrayOf(r.left, r.top, r.right, r.top, sq.right, sq.top, sq.left, sq.top),
                floatArrayOf(r.left, r.bottom, r.right, r.bottom, sq.right, sq.bottom, sq.left, sq.bottom),
                floatArrayOf(r.left, r.top, r.left, r.bottom, sq.left, sq.bottom, sq.left, sq.top),
                floatArrayOf(r.right, r.top, r.right, r.bottom, sq.right, sq.bottom, sq.right, sq.top),
            )
            for ((k, w0) in walls.withIndex()) {
                fill(p, if (k % 2 == 0) 0xFF262626.toInt() else 0xFF1C1C1C.toInt())
                c.drawPath(Path().apply { moveTo(w0[0], w0[1]); lineTo(w0[2], w0[3]); lineTo(w0[4], w0[5]); lineTo(w0[6], w0[7]); close() }, p)
            }
            c.save(); c.clipRect(sq)
            fill(p, 0xFF2A2A2A.toInt()); c.drawRect(sq, p)
            val mx = Matrix(); if (p("mirror") > 0.5f) mx.setScale(-1f, 1f, r.centerX(), r.centerY())
            lay(c, p, mx, cm = scaleCm(1.05f, 1.02f, 0.95f))
            radGrad(p, sq.centerX(), sq.centerY(), s * 0.75f, intArrayOf(0, 0, withA(C13_BLACK, ink(amt * 0.8f))), floatArrayOf(0f, 0.45f, 1f)); c.drawRect(sq, p); p.shader = null
            stroke(p, 0x14FFFFFF, max(1f, u * 0.0015f))
            for (k in 1..12) c.drawCircle(sq.centerX(), sq.centerY(), s * 0.06f * k, p)
            if (p("grid") > 0.5f) {
                stroke(p, 0x77000000, max(1f, u * 0.002f))
                for (j in 1 until div) { c.drawLine(sq.left + s * j / div, sq.top, sq.left + s * j / div, sq.bottom, p); c.drawLine(sq.left, sq.top + s * j / div, sq.right, sq.top + s * j / div, p) }
            }
            fill(p, 0x22FFFFFF)
            for (k in 0 until 40) c.drawCircle(sq.left + hash(k, 1) * s, sq.top + hash(k, 2) * s, max(0.5f, u * 0.001f), p)
            c.restore()
            stroke(p, C13_BLACK, max(1.5f, mn * 0.01f)); c.drawRect(sq, p)
            true
        },
        colors = listOf(col("color", "Hood", 0xFF0D0D0D)), clip = false,
    )
    fx(
        EffectType.COCKPIT, "Cockpit window", K,
        "Inside a spaceship cockpit: a window with struts, side panels with blinking lights, and a glowing HUD reticle and readouts.",
        listOf(b("hud", "HUD", true), speed("Blinks / loop", 1, 12, 4), lineW(), lineSoft(), n("lights", "Lights per row", 4, 24, 14, TrackHint.PLAIN), b("strut", "Middle strut", true)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val fc = col("color"); val hc = col("hud")
            val mg = mn * 0.05f; val c0 = mn * 0.15f; val wb = r.bottom - r.height() * 0.25f
            val win = Path().apply {
                moveTo(r.left + mg + c0, r.top + mg); lineTo(r.right - mg - c0, r.top + mg); lineTo(r.right - mg, r.top + mg + c0)
                lineTo(r.right - mg, wb - c0 * 0.5f); lineTo(r.right - mg - c0 * 0.5f, wb); lineTo(r.left + mg + c0 * 0.5f, wb)
                lineTo(r.left + mg, wb - c0 * 0.5f); lineTo(r.left + mg, r.top + mg + c0); close()
            }
            val frame = Path().apply { fillType = Path.FillType.EVEN_ODD; addRect(r.left - 2f, r.top - 2f, r.right + 2f, r.bottom + 2f, Path.Direction.CW); addPath(win) }
            linGrad(p, 0f, r.top, 0f, r.bottom, intArrayOf(mix(fc, -1, 0.1f), mix(fc, C13_BLACK, 0.3f))); c.drawPath(frame, p); p.shader = null
            if (p("strut") > 0.5f) { fill(p, fc); c.drawRect(r.centerX() - mn * 0.012f, r.top, r.centerX() + mn * 0.012f, wb, p) }
            val st = step(n); val lights = i("lights"); val lw = (r.width() - mg * 2f) / lights
            for (k in 0 until lights) for (row in 0..1) {
                val on = hash(k, row, st + 1) > 0.4f; val cc = when ((hash(k, row, 7) * 3f).toInt()) { 0 -> 0xFFFF4D4D.toInt(); 1 -> 0xFF4DFF88.toInt(); else -> 0xFFFFC24D.toInt() }
                fill(p, if (on) cc else withA(cc, 50))
                val x = r.left + mg + k * lw + lw * 0.2f; val y = wb + r.height() * (0.06f + row * 0.07f)
                c.drawRoundRect(x, y, x + lw * 0.6f, y + r.height() * 0.035f, lw * 0.1f, lw * 0.1f, p)
            }
            fill(p, 0xFF0B1A14.toInt()); val sw = r.width() * 0.22f; val sy = r.bottom - r.height() * 0.07f
            c.drawRect(r.centerX() - sw / 2f, wb + r.height() * 0.05f, r.centerX() + sw / 2f, sy, p)
            stroke(p, 0xFF4DFF88.toInt(), max(1f, mn * 0.004f))
            for (k in 0..4) { val bx = r.centerX() - sw * 0.4f + k * sw * 0.2f; c.drawLine(bx, sy - mn * 0.01f, bx, sy - mn * (0.02f + 0.05f * (0.5f + 0.5f * osc(n, k * 0.2f))), p) }
            if (p("hud") > 0.5f) {
                val ox = r.centerX(); val oy = (r.top + wb) / 2f; val lw2 = max(1f, u * 0.003f); val rr = mn * 0.08f
                stroke(p, withA(hc, 200), lw2); c.drawCircle(ox, oy, rr, p)
                c.drawLine(ox - rr * 1.6f, oy, ox - rr * 1.1f, oy, p); c.drawLine(ox + rr * 1.1f, oy, ox + rr * 1.6f, oy, p)
                for (sx in intArrayOf(-1, 1)) for (sy0 in intArrayOf(-1, 1)) {
                    val bx = ox + sx * rr * 2.2f; val by = oy + sy0 * rr * 1.5f
                    c.drawLine(bx, by, bx - sx * rr * 0.4f, by, p); c.drawLine(bx, by, bx, by - sy0 * rr * 0.4f, p)
                }
                val hx = 10f * osc(n); stroke(p, withA(hc, 150), lw2)
                for (k in -6..6) { val x = ox + k * mn * 0.04f + hx * mn * 0.002f; c.drawLine(x, r.top + mg + mn * 0.02f, x, r.top + mg + mn * (if (k % 2 == 0) 0.05f else 0.035f), p) }
                lbl(c, p, "VEL 0.82c", r.left + mg + mn * 0.06f, wb - mn * 0.08f, mn * 0.04f, hc, shadow = 0)
                lbl(c, p, "SHLD %d%%".format(94 + (3f * osc(n)).toInt()), r.right - mg - mn * 0.06f, wb - mn * 0.08f, mn * 0.04f, hc, Paint.Align.RIGHT, shadow = 0)
            }
            true
        },
        colors = listOf(col("color", "Frame", 0xFF2A2F38), col("hud", "HUD", 0xFF3DF2FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CAR_DASHBOARD, "Driver's view", K,
        "From the driver's seat: windshield pillars and the mirror, the dashboard with two gauges, and the steering wheel, bumping a little.",
        listOf(b("wheel", "Steering wheel", true), speed("Bumps", 0, 8, 3), lineW(), lineSoft(), ch("drive", "Steering on", 0, "Left", "Right"), f("steer", "Steering", 0f, 45f, 4f)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val dc = col("color"); val w = r.width(); val h = r.height()
            c.save(); c.translate(0f, if (sp == 0) 0f else osc(n * 2) * mn * 0.004f)
            fill(p, dc)
            c.drawPath(Path().apply { moveTo(r.left - 2f, r.top - 2f); lineTo(r.left + w * 0.12f, r.top - 2f); lineTo(r.left - 2f, r.top + h * 0.6f); close() }, p)
            c.drawPath(Path().apply { moveTo(r.right + 2f, r.top - 2f); lineTo(r.right - w * 0.12f, r.top - 2f); lineTo(r.right + 2f, r.top + h * 0.6f); close() }, p)
            c.drawRect(r.left - 2f, r.top - 2f, r.right + 2f, r.top + h * 0.045f, p)
            c.drawRect(r.centerX() - mn * 0.008f, r.top, r.centerX() + mn * 0.008f, r.top + h * 0.08f, p)
            c.drawRoundRect(r.centerX() - w * 0.12f, r.top + h * 0.07f, r.centerX() + w * 0.12f, r.top + h * 0.14f, h * 0.02f, h * 0.02f, p)
            fill(p, 0xFF5A6068.toInt()); c.drawRoundRect(r.centerX() - w * 0.11f, r.top + h * 0.078f, r.centerX() + w * 0.11f, r.top + h * 0.132f, h * 0.015f, h * 0.015f, p)
            val dTop = r.bottom - h * 0.26f
            val dash = Path().apply { moveTo(r.left - 2f, r.bottom + 2f); lineTo(r.left - 2f, dTop + h * 0.04f); quadTo(r.centerX(), dTop - h * 0.05f, r.right + 2f, dTop + h * 0.06f); lineTo(r.right + 2f, r.bottom + 2f); close() }
            linGrad(p, 0f, dTop, 0f, r.bottom, intArrayOf(mix(dc, -1, 0.08f), mix(dc, C13_BLACK, 0.4f))); c.drawPath(dash, p); p.shader = null
            val gR = mn * 0.07f
            val seat = if (i("drive") == 1) 0.68f else 0.32f
            for (k in 0..1) {
                val gx = r.left + w * seat + (k - 0.5f) * gR * 2.3f; val gy = dTop + h * 0.11f
                fill(p, 0xFF0A0A0C.toInt()); c.drawCircle(gx, gy, gR, p)
                stroke(p, 0xFF6A6E75.toInt(), max(1f, gR * 0.06f)); c.drawCircle(gx, gy, gR, p)
                stroke(p, 0xFFCCCCCC.toInt(), max(1f, gR * 0.03f))
                for (j in 0..8) { val a = (135f + 270f * j / 8f) * PIF / 180f; c.drawLine(gx + cos(a) * gR * 0.75f, gy + sin(a) * gR * 0.75f, gx + cos(a) * gR * 0.9f, gy + sin(a) * gR * 0.9f, p) }
                val na = (135f + 270f * (0.45f + 0.15f * osc(n.coerceAtLeast(1), k * 0.3f) + k * 0.1f)) * PIF / 180f
                stroke(p, col("needle"), max(1f, gR * 0.07f)); c.drawLine(gx, gy, gx + cos(na) * gR * 0.8f, gy + sin(na) * gR * 0.8f, p)
            }
            if (p("wheel") > 0.5f) {
                val wx = r.left + w * seat; val wy = r.bottom + h * 0.12f; val wr = h * 0.32f
                c.save(); c.rotate(p("steer") * osc(1), wx, wy)
                stroke(p, 0xFF2A2B2F.toInt(), mn * 0.05f); c.drawCircle(wx, wy, wr, p)
                stroke(p, 0xFF2A2B2F.toInt(), mn * 0.035f); c.drawLine(wx - wr, wy, wx + wr, wy, p)
                fill(p, 0xFF2A2B2F.toInt()); c.drawCircle(wx, wy, wr * 0.3f, p)
                c.restore()
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Dashboard", 0xFF1B1C1F), col("needle", "Needles", 0xFFFF7A1A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.STORYBOARD, "Storyboard panel", K,
        "The view as a sketched storyboard panel on paper: a pencil frame, scene and shot numbers, a camera arrow and notes.",
        listOf(b("notes", "Notes", true), speed("Line boil", 0, 12, 6), lineW(), lineSoft(), n("scene", "Scene", 1, 99, 12, TrackHint.PLAIN), n("shot", "Shot", 1, 99, 4, TrackHint.PLAIN), b("arrow", "Camera arrow", true)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val paper = col("color"); val pencil = col("pencil")
            val hdr = mn * 0.1f; val ftr = if (p("notes") > 0.5f) r.height() * 0.22f else mn * 0.05f; val side = mn * 0.05f
            val panel = RectF(r.left + side, r.top + hdr, r.right - side, r.bottom - ftr)
            fill(p, paper); c.drawPath(frameHole(r, panel, 0f), p)
            val bk = if (sp == 0) 0 else step(n); val jit = mn * 0.006f; val ov = mn * 0.015f
            stroke(p, pencil, max(1f, mn * 0.004f))
            c13sketch(c, p, panel.left - ov, panel.top, panel.right + ov, panel.top, bk * 7 + 1, jit)
            c13sketch(c, p, panel.left - ov, panel.bottom, panel.right + ov, panel.bottom, bk * 7 + 2, jit)
            c13sketch(c, p, panel.left, panel.top - ov, panel.left, panel.bottom + ov, bk * 7 + 3, jit)
            c13sketch(c, p, panel.right, panel.top - ov, panel.right, panel.bottom + ov, bk * 7 + 4, jit)
            val hand = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            c13txt(c, p, "SC. ${i("scene")}", panel.left, r.top + hdr / 2f, hdr * 0.4f, pencil, Paint.Align.LEFT, hand)
            c13txt(c, p, "SHOT ${i("shot")}", panel.right, r.top + hdr / 2f, hdr * 0.4f, pencil, Paint.Align.RIGHT, hand)
            val ay = panel.bottom - panel.height() * 0.15f; val ax0 = panel.left + panel.width() * 0.2f; val ax1 = panel.right - panel.width() * 0.2f
            stroke(p, pencil, max(1f, mn * 0.005f))
            if (p("arrow") > 0.5f) {
            val arrow = Path().apply { moveTo(ax0, ay); quadTo((ax0 + ax1) / 2f, ay - panel.height() * 0.12f, ax1, ay) }
            c.drawPath(arrow, p)
            val ah = mn * 0.03f
            c13sketch(c, p, ax1, ay, ax1 - ah, ay - ah * 0.9f, bk * 7 + 5, jit * 0.5f); c13sketch(c, p, ax1, ay, ax1 - ah * 1.2f, ay + ah * 0.3f, bk * 7 + 6, jit * 0.5f)
            c13txt(c, p, "PAN", (ax0 + ax1) / 2f, ay - panel.height() * 0.13f, mn * 0.04f, pencil, tf = hand)
            }
            stroke(p, withA(pencil, 140), max(1f, mn * 0.003f)); p.pathEffect = DashPathEffect(floatArrayOf(mn * 0.02f, mn * 0.012f), 0f)
            val fi = panel.width() * 0.15f; c.drawRect(panel.left + fi, panel.top + fi * 0.6f, panel.right - fi, panel.bottom - fi * 0.6f, p); p.pathEffect = null
            if (p("notes") > 0.5f) {
                val lh = ftr / 3.2f
                stroke(p, 0xFFB8C4D6.toInt(), max(1f, mn * 0.002f))
                for (j in 1..2) c.drawLine(panel.left, panel.bottom + lh * j + lh * 0.3f, panel.right, panel.bottom + lh * j + lh * 0.3f, p)
                c13txt(c, p, m.text.ifBlank { "Hero looks up" }, panel.left, panel.bottom + lh * 0.9f, lh * 0.55f, pencil, Paint.Align.LEFT, hand)
                c13txt(c, p, "Camera slowly pans right", panel.left, panel.bottom + lh * 1.9f, lh * 0.5f, pencil, Paint.Align.LEFT, hand)
            }
            true
        },
        colors = listOf(col("color", "Paper", 0xFFF3EFE6), col("pencil", "Pencil", 0xFF3D3D40)), blend = ModBlend.OVER, clip = false, text = "Hero looks up",
    )
    fx(
        EffectType.TRADING_CARD, "Trading card", K,
        "The view as a collectible card: a name banner with HP and a type gem, a stats box, and a shiny holo sheen sweeping over the border.",
        listOf(b("stats", "Stats box", true), speed("Shines / loop", 1, 4, 1), lineW(), lineSoft(), n("hp", "HP", 10, 340, 120, TrackHint.PLAIN), f("holo", "Holo sheen", 0f, 2f, 1f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bw = mn * 0.05f; val top = mn * 0.13f; val bc = col("color")
            val bot = if (p("stats") > 0.5f) r.height() * 0.25f else bw
            val art = RectF(r.left + bw, r.top + top, r.right - bw, r.bottom - bot)
            val border = frameHole(r, art, mn * 0.015f)
            linGrad(p, r.left, r.top, r.right, r.bottom, intArrayOf(mix(bc, -1, 0.3f), bc, mix(bc, C13_BLACK, 0.25f))); c.drawPath(border, p); p.shader = null
            c.save(); c.clipPath(border); c.rotate(25f, r.centerX(), r.centerY())
            val ww = r.width() * 0.5f; val d = hypot(r.width(), r.height())
            val x = lerp(r.left - ww - d * 0.3f, r.right + ww + d * 0.3f, fr(n * t))
            val holo = intArrayOf(0, 0x77FF4D4D, 0x77FFE14D, 0x774DFF88, 0x774DD2FF, 0x77B44DFF, 0)
            val sheen = p("holo")
            if (sheen != 1f) for (k in holo.indices) holo[k] = holo[k] and 0xFFFFFF or ((0x77 * sheen).toInt().coerceIn(0, 255) shl 24)
            if (sheen != 1f) { holo[0] = 0; holo[holo.size - 1] = 0 }
            linGrad(p, x - ww, 0f, x + ww, 0f, holo); c.drawRect(x - ww, r.centerY() - d, x + ww, r.centerY() + d, p); p.shader = null
            c.restore()
            stroke(p, 0xFF5A4A1A.toInt(), max(1f, mn * 0.006f)); c.drawRect(art, p)
            val ink0 = 0xFF1A1A1A.toInt(); val ty = r.top + top * 0.55f
            lbl(c, p, m.text.ifBlank { "Sticker Hero" }, r.left + bw * 1.4f, ty, top * 0.4f, ink0, mono = false, shadow = 0)
            val gr = top * 0.28f; val gx = r.right - bw * 1.4f - gr
            lbl(c, p, "HP ${i("hp")}", gx - gr * 1.5f, ty, top * 0.32f, 0xFFB3261E.toInt(), Paint.Align.RIGHT, mono = false, shadow = 0)
            radGrad(p, gx - gr * 0.3f, ty - gr * 0.3f, gr * 1.3f, intArrayOf(-1, col("gem"), mix(col("gem"), C13_BLACK, 0.4f)), floatArrayOf(0f, 0.35f, 1f)); c.drawCircle(gx, ty, gr, p); p.shader = null
            stroke(p, ink0, max(1f, gr * 0.12f)); c.drawCircle(gx, ty, gr, p)
            if (p("stats") > 0.5f) {
                val sy = art.bottom + bot * 0.25f; val ts = bot * 0.16f
                for ((k, st) in listOf("Zap Boop" to "40", "Big Hug" to "70").withIndex()) {
                    val y = sy + k * bot * 0.27f
                    lbl(c, p, "★ " + st.first, r.left + bw * 1.4f, y, ts, ink0, mono = false, shadow = 0)
                    lbl(c, p, st.second, r.right - bw * 1.4f, y, ts * 1.2f, ink0, Paint.Align.RIGHT, mono = false, shadow = 0)
                }
                stroke(p, withA(ink0, 80), max(1f, mn * 0.003f)); c.drawLine(r.left + bw * 1.4f, sy + bot * 0.135f, r.right - bw * 1.4f, sy + bot * 0.135f, p)
                c13txt(c, p, "Sticks to everything.", r.centerX(), r.bottom - bot * 0.18f, ts * 0.75f, withA(ink0, 180), tf = Typeface.create(Typeface.SERIF, Typeface.ITALIC))
            }
            true
        },
        colors = listOf(col("color", "Border", 0xFFF2C94C), col("gem", "Type gem", 0xFF4FC3F7)), blend = ModBlend.OVER, clip = false, text = "Sticker Hero",
    )
    fx(
        EffectType.MAGAZINE_COVER, "Magazine cover", K,
        "The view as a magazine cover: a big masthead title, the issue line, cover lines down the sides, a NEW! badge and a barcode.",
        listOf(b("lines", "Cover lines", true), b("barcode", "Barcode", true), n("issue", "Issue", 1, 999, 42, TrackHint.PLAIN), b("badge", "NEW! badge", true).copy(visible = { k -> k("lines") > 0.5f })),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val tc = col("color"); val ac = col("accent"); val sh = 0x88000000.toInt()
            val title = m.text.ifBlank { "GLOSS" }
            val serif = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            p.reset(); p.typeface = serif; p.textSize = 100f; val w100 = max(1f, p.measureText(title))
            val sz = min((r.width() - pad * 2f) / w100 * 100f, mn * 0.3f)
            c13txt(c, p, title, r.centerX(), r.top + pad + sz * 0.4f, sz, tc, tf = serif, shadow = 0x55000000)
            lbl(c, p, "MAY 2026  •  ISSUE ${i("issue")}", r.centerX(), r.top + pad + sz * 0.95f, mn * 0.03f, -1, Paint.Align.CENTER, mono = false, shadow = sh)
            if (p("lines") > 0.5f) {
                val ts = mn * 0.05f; val y0 = r.top + r.height() * 0.45f
                val left = listOf("10 WAYS" to ac, "TO LOOK CUTE" to -1, "THE BIG" to ac, "INTERVIEW" to -1)
                for ((k, l) in left.withIndex()) lbl(c, p, l.first, r.left + pad, y0 + k * ts * 1.25f + (k / 2) * ts * 0.6f, if (l.second == ac) ts * 1.1f else ts * 0.75f, l.second, mono = false, shadow = sh)
                lbl(c, p, "SUMMER", r.right - pad, y0 + ts * 0.5f, ts * 1.1f, ac, Paint.Align.RIGHT, mono = false, shadow = sh)
                lbl(c, p, "SPECIAL", r.right - pad, y0 + ts * 1.7f, ts * 0.75f, -1, Paint.Align.RIGHT, mono = false, shadow = sh)
                if (p("badge") > 0.5f) {
                val bx = r.right - pad - mn * 0.08f; val by = r.top + r.height() * 0.3f; val br = mn * 0.07f
                val star = Path(); star(star, bx, by, br, 12, 0.8f); fill(p, ac); c.drawPath(star, p)
                c.save(); c.rotate(-15f, bx, by); lbl(c, p, "NEW!", bx, by, br * 0.55f, 0xFF111111.toInt(), Paint.Align.CENTER, mono = false, shadow = 0); c.restore()
                }
            }
            if (p("barcode") > 0.5f) {
                val bw = mn * 0.2f; val bh = mn * 0.11f; val x0 = r.left + pad; val y0 = r.bottom - pad - bh
                fill(p, -1); c.drawRect(x0, y0, x0 + bw, y0 + bh, p)
                fill(p, 0xFF111111.toInt()); var x = x0 + bw * 0.08f; var k = 0
                while (x < x0 + bw * 0.92f) { val lw = bw * (0.008f + 0.02f * hash(k, 1)); c.drawRect(x, y0 + bh * 0.1f, x + lw, y0 + bh * 0.72f, p); x += lw + bw * (0.01f + 0.015f * hash(k, 2)); k++ }
                lbl(c, p, "4 012345 678901", x0 + bw / 2f, y0 + bh * 0.86f, bh * 0.14f, 0xFF111111.toInt(), Paint.Align.CENTER, shadow = 0)
            }
            true
        },
        colors = listOf(col("color", "Masthead", 0xFFE8263B), col("accent", "Accent", 0xFFFFE14D)), blend = ModBlend.OVER, clip = false, text = "GLOSS",
    )
    fx(
        EffectType.MOVIE_POSTER, "Movie poster", K,
        "The view as a movie poster: a tagline at the top, a big title, COMING SOON and a block of tiny condensed credits.",
        listOf(b("credits", "Credits block", true), f("fade", "Bottom shade", 0f, 0.8f, 0.45f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val tc = col("color"); val ac = col("accent"); val ox = r.centerX(); val pad = mn * 0.05f
            val shade = r.height() * p("fade")
            if (shade > 0f) { linGrad(p, 0f, r.bottom - shade, 0f, r.bottom, intArrayOf(col("shade") and 0xFFFFFF, col("shade"))); c.drawRect(r.left, r.bottom - shade, r.right, r.bottom, p) }
            linGrad(p, 0f, r.top, 0f, r.top + r.height() * 0.2f, intArrayOf(0xA0000000.toInt(), 0)); c.drawRect(r.left, r.top, r.right, r.top + r.height() * 0.2f, p); p.shader = null
            val cond = Typeface.create("sans-serif-condensed", Typeface.BOLD); val condL = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            c13txt(c, p, "THIS SUMMER, EVERYTHING STICKS.", ox, r.top + mn * 0.07f, mn * 0.035f, 0xDDFFFFFF.toInt(), tf = condL, spacing = 0.15f, maxW = r.width() - pad * 2f)
            val title = m.text.ifBlank { "THE STICKER" }
            val ty = r.bottom - r.height() * (if (p("credits") > 0.5f) 0.3f else 0.18f)
            c13txt(c, p, title, ox, ty, mn * 0.14f, tc, tf = cond, spacing = 0.05f, maxW = r.width() - pad * 2f, shadow = 0x88000000.toInt())
            c13txt(c, p, "COMING SOON", ox, ty + mn * 0.1f, mn * 0.04f, ac, tf = cond, spacing = 0.3f, maxW = r.width() - pad * 2f)
            if (p("credits") > 0.5f) {
                val lines = listOf(
                    "A FILM BY ALEX MORROW  STARRING JO PARK  SAM REYES  KIT LANE  AND NOOR VALE",
                    "MUSIC BY TESS ORLAND  EDITED BY BO KRANE  DIRECTOR OF PHOTOGRAPHY MIKA DUNE",
                    "PRODUCED BY LUMEN ROAD PICTURES  WRITTEN AND DIRECTED BY ALEX MORROW",
                )
                for ((k, l) in lines.withIndex()) c13txt(c, p, l, ox, r.bottom - pad - (lines.size - 1 - k) * mn * 0.03f, mn * 0.024f, 0xAAFFFFFF.toInt(), tf = condL, maxW = r.width() - pad * 2f)
            }
            true
        },
        colors = listOf(col("color", "Title", 0xFFFFFFFF), col("accent", "Accent", 0xFFFFB13D), col("shade", "Bottom shade", 0xE6000000)), blend = ModBlend.OVER, clip = false, text = "THE STICKER",
    )
    fx(
        EffectType.EDIT_TIMELINE, "Editing timeline", K,
        "A video editor: the view in the preview window, a timecode, and tracks of clips below with a playhead running across.",
        listOf(n("tracks", "Tracks", 2, 5, 3, TrackHint.PLAIN), speed("Plays / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val pad = mn * 0.03f
            fill(p, 0xFF1E1F23.toInt()); c.drawRect(r, p)
            val area = RectF(r.left + pad, r.top + pad * 1.5f, r.right - pad, r.top + r.height() * 0.58f)
            val asp = r.width() / r.height(); val pw = min(area.width(), area.height() * asp); val ph = pw / asp
            val pr = RectF(area.centerX() - pw / 2f, area.top, area.centerX() + pw / 2f, area.top + ph)
            fill(p, C13_BLACK); c.drawRect(pr, p)
            c.save(); c.clipRect(pr); val mx = Matrix(); mx.setRectToRect(r, pr, Matrix.ScaleToFit.FILL); lay(c, p, mx); c.restore()
            val frames = (q * 15f * 24f).toInt()
            val ty = area.bottom + mn * 0.045f
            lbl(c, p, "00:00:%02d:%02d".format(frames / 24, frames % 24), r.centerX(), ty, mn * 0.035f, 0xFFDDDDDD.toInt(), Paint.Align.CENTER, shadow = 0)
            fill(p, 0xFFDDDDDD.toInt()); c.drawPath(c13tri(r.centerX() - mn * 0.18f, ty, mn * 0.03f), p)
            val top = ty + mn * 0.045f; val ntr = i("tracks"); val rowH = (r.bottom - top - pad) / ntr; val hw = mn * 0.1f; val tl = r.left + pad + hw
            stroke(p, 0xFF5A5C63.toInt(), max(1f, mn * 0.002f))
            for (k in 0..20) { val x = tl + (r.right - pad - tl) * k / 20f; c.drawLine(x, top - mn * (if (k % 5 == 0) 0.02f else 0.01f), x, top, p) }
            for (k in 0 until ntr) {
                val y0 = top + k * rowH; val audio = k == ntr - 1
                fill(p, 0xFF2A2B30.toInt()); c.drawRect(r.left + pad, y0 + rowH * 0.08f, tl - pad * 0.3f, y0 + rowH * 0.92f, p)
                lbl(c, p, if (audio) "A1" else "V${ntr - 1 - k}", r.left + pad + hw * 0.3f, y0 + rowH / 2f, rowH * 0.35f, 0xFFBBBBBB.toInt(), shadow = 0)
                var x = tl; var j = 0
                while (x < r.right - pad) {
                    val cw0 = (r.right - pad - tl) * (0.18f + 0.3f * hash(k, j, 1)); val x1 = min(r.right - pad, x + cw0)
                    val cc = if (audio) col("audio") else if (k % 2 == 0) col("video") else col("video2")
                    fill(p, cc); c.drawRoundRect(x + mn * 0.003f, y0 + rowH * 0.12f, x1 - mn * 0.003f, y0 + rowH * 0.88f, mn * 0.006f, mn * 0.006f, p)
                    if (audio) {
                        stroke(p, 0x99FFFFFF.toInt(), max(1f, mn * 0.002f)); var wx = x + mn * 0.01f; var wi = 0
                        while (wx < x1 - mn * 0.01f) { val a = rowH * 0.3f * (0.2f + 0.8f * hash(k, j * 97 + wi, 3)); c.drawLine(wx, y0 + rowH / 2f - a, wx, y0 + rowH / 2f + a, p); wx += mn * 0.008f; wi++ }
                    }
                    x = x1; j++
                }
            }
            val px = lerp(tl, r.right - pad, q); val pc = col("color")
            stroke(p, pc, max(1.5f, mn * 0.004f)); c.drawLine(px, top - mn * 0.02f, px, r.bottom - pad, p)
            fill(p, pc); c.drawPath(Path().apply { moveTo(px - mn * 0.015f, top - mn * 0.035f); lineTo(px + mn * 0.015f, top - mn * 0.035f); lineTo(px, top - mn * 0.015f); close() }, p)
            true
        },
        colors = listOf(col("color", "Playhead", 0xFFFF3B30), col("video", "Clips", 0xFF3D7BFF), col("video2", "Other clips", 0xFFB45CFF), col("audio", "Sound", 0xFF2EBD6B)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SPLIT_SCREEN, "Split screen", K,
        "Two-player split screen: the view twice, one above the other or side by side, player 2 a moment later, with a divider and P1 / P2 tags.",
        listOf(ch("layout", "Layout", 0, "Top / bottom", "Side by side", "Four players"), b("labels", "P1 / P2 tags", true), f("lag", "Player 2 later", 0f, 1f, 0.5f), f("width", "Divider", 0f, 4f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val vert = i("layout") == 0; val four = i("layout") == 2; val lag = p("lag"); val labels = p("labels") > 0.5f
            val halves = if (four) List(4) { k -> RectF(if (k % 2 == 0) r.left else r.centerX(), if (k < 2) r.top else r.centerY(), if (k % 2 == 0) r.centerX() else r.right, if (k < 2) r.centerY() else r.bottom) }
            else if (vert) listOf(RectF(r.left, r.top, r.right, r.centerY()), RectF(r.left, r.centerY(), r.right, r.bottom))
            else listOf(RectF(r.left, r.top, r.centerX(), r.bottom), RectF(r.centerX(), r.top, r.right, r.bottom))
            for ((k, hf) in halves.withIndex()) {
                c.save(); c.clipRect(hf); c.translate(hf.centerX() - cx, hf.centerY() - cy)
                p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
                if (k == 0) lay(c, p) else drawAt(c, p, t + lag * (if (four) k / 3f else 1f))
                c.restore()
            }
            val dw = mn * 0.012f * p("width")
            fill(p, col("color"))
            if (vert || four) c.drawRect(r.left, r.centerY() - dw, r.right, r.centerY() + dw, p)
            if (!vert || four) c.drawRect(r.centerX() - dw, r.top, r.centerX() + dw, r.bottom, p)
            if (labels) {
                val ts = mn * 0.045f
                for ((k, hf) in halves.withIndex()) {
                    val tx = hf.left + mn * 0.03f; val ty = hf.top + mn * 0.03f
                    fill(p, if (k % 2 == 0) col("p1") else col("p2")); c.drawRoundRect(tx, ty, tx + ts * 2.2f, ty + ts * 1.4f, ts * 0.3f, ts * 0.3f, p)
                    lbl(c, p, "P${k + 1}", tx + ts * 1.1f, ty + ts * 0.7f, ts, -1, Paint.Align.CENTER, shadow = 0)
                }
            }
            true
        },
        colors = listOf(col("color", "Divider", 0xFF111111), col("p1", "P1", 0xFF3D7BFF), col("p2", "P2", 0xFFFF3D5A)), clip = false,
    )
}
