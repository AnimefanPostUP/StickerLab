package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The twelfth set, part two (21): screen bars & frames (the Screen space tab): film leader, camera,
 * call and stream screens, devices and windows around the view. Helpers in GenFx12a.kt.
 */

private val CHAT_NAMES = listOf("mika_", "jo.d", "pixelpup", "sam22", "noodle", "kiwi", "lumen", "bo", "tess", "ziggy")
private val CHAT_WORDS = listOf("lol", "so cute", "wow!", "again!", "hahaha", "love it", "first!", "how??", "nice", "omg", "10/10", "hi!!")
private val HEART_COLS = intArrayOf(0xFFFF3D6E.toInt(), 0xFFFF7AA2.toInt(), 0xFFFF4040.toInt(), 0xFFFFB13D.toInt(), 0xFFB45CFF.toInt())

private fun Gx.micIcon(c: Canvas, p: Paint, x: Float, y: Float, s: Float, col: Int) {
    fill(p, col); c.drawRoundRect(x - s * 0.18f, y - s * 0.45f, x + s * 0.18f, y + s * 0.1f, s * 0.18f, s * 0.18f, p)
    stroke(p, col, s * 0.08f); c.drawArc(x - s * 0.32f, y - s * 0.35f, x + s * 0.32f, y + s * 0.25f, 0f, 180f, false, p)
    c.drawLine(x, y + s * 0.25f, x, y + s * 0.42f, p)
}

private fun Gx.camIcon(c: Canvas, p: Paint, x: Float, y: Float, s: Float, col: Int) {
    fill(p, col); c.drawRoundRect(x - s * 0.45f, y - s * 0.28f, x + s * 0.15f, y + s * 0.28f, s * 0.08f, s * 0.08f, p)
    c.drawPath(Path().apply { moveTo(x + s * 0.18f, y); lineTo(x + s * 0.45f, y - s * 0.25f); lineTo(x + s * 0.45f, y + s * 0.25f); close() }, p)
}

private fun Gx.phoneIcon(c: Canvas, p: Paint, x: Float, y: Float, s: Float, col: Int) {
    stroke(p, col, s * 0.2f); c.drawArc(x - s * 0.42f, y - s * 0.15f, x + s * 0.42f, y + s * 0.55f, 200f, 140f, false, p)
}

/** A play triangle pointing right ([dir] 1) or left (−1), [s] tall, its middle at ([x], [y]). */
private fun tri(x: Float, y: Float, s: Float, dir: Float = 1f) = Path().apply {
    moveTo(x - dir * s * 0.4f, y - s * 0.5f); lineTo(x + dir * s * 0.5f, y); lineTo(x - dir * s * 0.4f, y + s * 0.5f); close()
}

private fun roundPath(r: RectF, rad: Float) = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }

// Native (Rust) port of PEEPHOLE: passes_11b.rs (keep the id in step).
private const val NP_PEEPHOLE = 413

fun GenReg.twelfthFxB() {
    val K = EffectGroup.CAMERA

    fx(
        EffectType.FILM_LEADER, "Film leader", K,
        "The countdown before an old movie: big numbers under a sweeping clock hand, then the picture.",
        listOf(n("count", "Start at", 3, 9, 5, TrackHint.PLAIN), f("length", "Countdown part", 0.2f, 0.9f, 0.5f, TrackHint.WIDTH), speed("Times / loop", 1, 2, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val ln = p("length"); if (q >= ln) return@draw false
            val start = i("count"); val steps = max(1, start - 1)
            val g = q / ln * steps; val idx = min(steps - 1, floor(g).toInt()); val f = g - idx
            val bg = col("color"); val mn = min(r.width(), r.height()); val ox = r.centerX(); val oy = r.centerY()
            val big = hypot(r.width(), r.height())
            c.save(); c.clipRect(r)
            fill(p, bg); c.drawRect(r, p)
            fill(p, mix(bg, 0xFF000000.toInt(), 0.28f)); c.drawArc(ox - big, oy - big, ox + big, oy + big, -90f, 360f * f, true, p)
            stroke(p, 0xFF161616.toInt(), max(1f, u * 0.004f)); c.drawLine(r.left, oy, r.right, oy, p); c.drawLine(ox, r.top, ox, r.bottom, p)
            stroke(p, 0xFFF4F4F4.toInt(), max(1f, u * 0.008f)); c.drawCircle(ox, oy, mn * 0.36f, p)
            stroke(p, 0xFF161616.toInt(), max(1f, u * 0.004f)); c.drawCircle(ox, oy, mn * 0.42f, p)
            text(c, p, (start - idx).toString(), ox, oy, mn * 0.5f, col("ink"))
            val fk = step(48)
            fill(p, 0xAA111111.toInt())
            for (k in 0 until 6) c.drawCircle(r.left + hash(fk, k, 1) * r.width(), r.top + hash(fk, k, 2) * r.height(), u * 0.002f * (1f + 2f * hash(fk, k, 3)), p)
            c.restore(); true
        },
        colors = listOf(col("color", "Leader", 0xFF9C9C9C), col("ink", "Numbers", 0xFF111111)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.VIEWFINDER, "Camera viewfinder", K,
        "A photo camera's screen: thirds grid, focus brackets that snap onto the element and turn green, battery and settings.",
        listOf(b("grid", "Thirds grid", true), b("info", "Readouts", true), speed("Focuses / loop", 0, 4, 1), lineW(), lineSoft(), n("divide", "Grid fields", 2, 6, 3, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val lw = max(1f, u * 0.003f); val mn = min(r.width(), r.height())
            if (p("grid") > 0.5f) {
                stroke(p, withA(lc, 80), lw * 0.7f)
                val div = i("divide")
                for (j in 1 until div) {
                    val x = r.left + r.width() * j / div.toFloat(); val y = r.top + r.height() * j / div.toFloat()
                    c.drawLine(x, r.top, x, r.bottom, p); c.drawLine(r.left, y, r.right, y, p)
                }
            }
            val q = if (sp == 0) 1f else fr(n * t); val lock = sm(0.05f, 0.35f, q)
            val tb = RectF(bounds)
            if (!tb.intersect(r) || tb.width() > r.width() * 0.95f) tb.set(r.centerX() - mn * 0.15f, r.centerY() - mn * 0.15f, r.centerX() + mn * 0.15f, r.centerY() + mn * 0.15f)
            val grow = lerp(1.5f, 1f, lock); val hw = tb.width() * 0.5f * grow; val hh = tb.height() * 0.5f * grow
            val locked = q >= 0.35f
            val vis = if (locked && q < 0.45f && step(n * 24) % 2 == 1) 0.3f else 1f
            stroke(p, withA(if (locked) col("lock") else lc, ink(vis)), lw * 1.4f)
            val bl = min(hw, hh) * 0.35f
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val x = tb.centerX() + sx * hw; val y = tb.centerY() + sy * hh
                c.drawLine(x, y, x - sx * bl, y, p); c.drawLine(x, y, x, y - sy * bl, p)
            }
            if (p("info") > 0.5f) {
                val ts = mn * 0.045f; val pad = mn * 0.05f
                lbl(c, p, "1/125  F2.8  ISO 400", r.left + pad, r.bottom - pad, ts, lc)
                lbl(c, p, "[248]", r.right - pad, r.bottom - pad, ts, lc, Paint.Align.RIGHT)
                lbl(c, p, "AF-S", r.left + pad, r.top + pad, ts, lc)
                val bw = ts * 2.2f; val bh = ts; val bx = r.right - pad - bw - bh * 0.2f; val by = r.top + pad - bh / 2f
                stroke(p, lc, lw); c.drawRect(bx, by, bx + bw, by + bh, p)
                fill(p, lc); c.drawRect(bx + bw, by + bh * 0.3f, bx + bw + bh * 0.18f, by + bh * 0.7f, p)
                for (j in 0..2) c.drawRect(bx + bw * (0.08f + j * 0.31f), by + bh * 0.18f, bx + bw * (0.31f + j * 0.31f), by + bh * 0.82f, p)
            }
            stroke(p, withA(lc, 160), lw); val cs = mn * 0.02f
            c.drawLine(r.centerX() - cs, r.centerY(), r.centerX() + cs, r.centerY(), p); c.drawLine(r.centerX(), r.centerY() - cs, r.centerX(), r.centerY() + cs, p)
            true
        },
        colors = listOf(col("color", "Readouts", 0xFFFFFFFF), col("lock", "Focused", 0xFF4CFF6A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.VIDEO_CALL, "Video call", K,
        "The view as a video call: a name tag, call timer, a small self view, and mute, camera and red hang-up buttons.",
        listOf(b("self", "Self view", true), b("buttons", "Call buttons", true), speed("Speaking pulses", 0, 8, 2), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val ts = mn * 0.045f
            if (sp > 0) {
                val ins = mn * 0.012f
                stroke(p, withA(col("ring"), ink(0.35f + 0.5f * pulse(n))), ins); c.drawRoundRect(r.left + ins, r.top + ins, r.right - ins, r.bottom - ins, mn * 0.04f, mn * 0.04f, p)
            }
            val name = m.text.ifBlank { "Guest" }
            p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val tw = p.measureText(name)
            val ny = r.top + pad + ts * 0.8f
            fill(p, 0x99000000.toInt()); c.drawRoundRect(r.left + pad, ny - ts * 0.8f, r.left + pad + tw + ts * 2.4f, ny + ts * 0.8f, ts * 0.8f, ts * 0.8f, p)
            micIcon(c, p, r.left + pad + ts * 0.9f, ny, ts * 0.9f, -1)
            lbl(c, p, name, r.left + pad + ts * 1.6f, ny, ts, -1, mono = false, shadow = 0)
            val secs = 42 + (t * 20f).toInt()
            lbl(c, p, "%02d:%02d".format(secs / 60, secs % 60), r.centerX(), ny, ts * 0.9f, -1, Paint.Align.CENTER, mono = false)
            if (p("self") > 0.5f) {
                val sw = r.width() * 0.24f; val sh = min(sw * 1.33f, r.height() * 0.35f)
                val sv = RectF(r.right - pad - sw, r.top + pad, r.right - pad, r.top + pad + sh); val rad = mn * 0.025f
                c.save(); c.clipPath(roundPath(sv, rad))
                fill(p, 0xFF2E3440.toInt()); c.drawRect(sv, p)
                fill(p, 0xFF5B6475.toInt()); c.drawCircle(sv.centerX(), sv.top + sh * 0.42f, sw * 0.17f, p)
                c.drawOval(sv.left + sw * 0.18f, sv.top + sh * 0.64f, sv.right - sw * 0.18f, sv.top + sh * 1.05f, p)
                c.restore()
                stroke(p, 0xB4FFFFFF.toInt(), max(1f, mn * 0.004f)); c.drawRoundRect(sv, rad, rad, p)
            }
            if (p("buttons") > 0.5f) {
                val br = mn * 0.055f; val by = r.bottom - pad - br
                val cols = intArrayOf(0xCC3C3C3C.toInt(), 0xCC3C3C3C.toInt(), 0xFFE5383B.toInt())
                for (j in 0..2) {
                    val bx = r.centerX() + (j - 1) * br * 2.6f
                    fill(p, cols[j]); c.drawCircle(bx, by, br, p)
                    when (j) { 0 -> micIcon(c, p, bx, by, br, -1); 1 -> camIcon(c, p, bx, by, br, -1); else -> phoneIcon(c, p, bx, by, br, -1) }
                }
            }
            true
        },
        colors = listOf(col("ring", "Speaking ring", 0xFF3BD16F)), blend = ModBlend.OVER, clip = false, text = "Alex",
    )
    fx(
        EffectType.STORY_BARS, "Story", K,
        "The view as a social media story: progress bars filling at the top, a round profile picture and name, and a reply bar.",
        listOf(n("count", "Segments", 1, 8, 3, TrackHint.PLAIN), b("reply", "Reply bar", true), speed("Times / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.03f; val ns = i("count"); val gap = mn * 0.01f
            linGrad(p, 0f, r.top, 0f, r.top + r.height() * 0.2f, intArrayOf(0x66000000, 0)); c.drawRect(r.left, r.top, r.right, r.top + r.height() * 0.2f, p)
            val segW = (r.width() - pad * 2f - gap * (ns - 1)) / ns; val bh = max(2f, mn * 0.008f); val y0 = r.top + pad
            val prog = fr(n * t) * ns
            for (j in 0 until ns) {
                val x0 = r.left + pad + j * (segW + gap)
                fill(p, 0x66FFFFFF); c.drawRoundRect(x0, y0, x0 + segW, y0 + bh, bh / 2f, bh / 2f, p)
                val fk = cl(prog - j)
                if (fk > 0f) { fill(p, col("bar")); c.drawRoundRect(x0, y0, x0 + segW * fk, y0 + bh, bh / 2f, bh / 2f, p) }
            }
            val ar = mn * 0.045f; val ax = r.left + pad + ar; val ay = y0 + bh + pad * 0.6f + ar
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = ar * 0.18f
            p.shader = SweepGradient(ax, ay, intArrayOf(0xFFFFC23D.toInt(), 0xFFFF3D7F.toInt(), 0xFF9B3DFF.toInt(), 0xFFFFC23D.toInt()), null)
            c.drawCircle(ax, ay, ar, p); p.shader = null
            c.save(); c.clipPath(Path().apply { addCircle(ax, ay, ar * 0.75f, Path.Direction.CW) })
            fill(p, 0xFF9AA0A6.toInt()); c.drawCircle(ax, ay, ar, p)
            fill(p, 0xFFD8DCE0.toInt()); c.drawCircle(ax, ay - ar * 0.15f, ar * 0.28f, p); c.drawOval(ax - ar * 0.45f, ay + ar * 0.2f, ax + ar * 0.45f, ay + ar * 0.8f, p)
            c.restore()
            val nw = lbl(c, p, m.text.ifBlank { "story" }, ax + ar * 1.5f, ay, mn * 0.04f, -1, mono = false, shadow = 0x55000000)
            lbl(c, p, "2h", ax + ar * 1.5f + nw + mn * 0.02f, ay, mn * 0.04f, 0xB4FFFFFF.toInt(), mono = false, bold = false, shadow = 0)
            stroke(p, -1, max(1.5f, mn * 0.006f)); val xx = r.right - pad - mn * 0.03f; val xs = mn * 0.02f
            c.drawLine(xx - xs, ay - xs, xx + xs, ay + xs, p); c.drawLine(xx - xs, ay + xs, xx + xs, ay - xs, p)
            if (p("reply") > 0.5f) {
                val rh = mn * 0.09f; val ry = r.bottom - pad - rh
                stroke(p, 0xCCFFFFFF.toInt(), max(1f, mn * 0.004f)); c.drawRoundRect(r.left + pad, ry, r.right - pad - rh * 2.4f, ry + rh, rh / 2f, rh / 2f, p)
                lbl(c, p, "Send message", r.left + pad + rh * 0.5f, ry + rh / 2f, rh * 0.36f, 0xCCFFFFFF.toInt(), mono = false, bold = false, shadow = 0)
                val path = Path(); heart(path, r.right - pad - rh * 1.65f, ry + rh * 0.55f, rh * 0.3f)
                stroke(p, -1, max(1f, mn * 0.005f)); c.drawPath(path, p)
                val px = r.right - pad - rh * 0.45f; val py = ry + rh / 2f; val ps = rh * 0.32f
                c.drawPath(Path().apply { moveTo(px - ps, py); lineTo(px + ps, py - ps); lineTo(px + ps * 0.2f, py + ps); lineTo(px - ps * 0.1f, py + ps * 0.15f); close() }, p)
            }
            true
        },
        colors = listOf(col("bar", "Progress", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, text = "your_story",
    )
    fx(
        EffectType.LIVE_STREAM, "Live stream", K,
        "A live stream: a red LIVE badge and viewer count, chat messages scrolling up and hearts floating up the side.",
        listOf(b("chat", "Chat", true), b("hearts", "Floating hearts", true), speed("Messages / loop", 1, 12, 4), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.035f; val ts = mn * 0.042f
            p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val lw = p.measureText("LIVE")
            val bx = r.left + pad; val by = r.top + pad
            fill(p, col("badge")); c.drawRoundRect(bx, by, bx + lw + ts, by + ts * 1.5f, ts * 0.3f, ts * 0.3f, p)
            lbl(c, p, "LIVE", bx + ts * 0.5f, by + ts * 0.75f, ts, -1, mono = false, shadow = 0)
            val vx = bx + lw + ts * 1.4f
            val vs = "%,d".format(1284 + (60f * osc(1) + 25f * osc(3, 0.2f)).toInt())
            p.reset(); p.textSize = ts; p.typeface = Typeface.DEFAULT_BOLD; val vw = p.measureText(vs)
            fill(p, 0x88000000.toInt()); c.drawRoundRect(vx, by, vx + ts * 2.1f + vw, by + ts * 1.5f, ts * 0.3f, ts * 0.3f, p)
            stroke(p, -1, max(1f, ts * 0.1f)); c.drawOval(vx + ts * 0.3f, by + ts * 0.5f, vx + ts * 1.3f, by + ts * 1.0f, p)
            fill(p, -1); c.drawCircle(vx + ts * 0.8f, by + ts * 0.75f, ts * 0.16f, p)
            lbl(c, p, vs, vx + ts * 1.6f, by + ts * 0.75f, ts, -1, mono = false, shadow = 0)
            if (p("chat") > 0.5f) {
                val s = n * t; val vis = min(5, n); val lh = ts * 1.9f
                for (j in 0 until vis) {
                    val msg = floor(s).toInt() - j; val idx = ((msg % n) + n) % n; val age = fr(s) + j
                    var a = cl(1.3f - age / vis); if (j == 0) a *= sm(0f, 0.2f, fr(s))
                    if (a <= 0.01f) continue
                    val y = r.bottom - pad - lh * 0.5f - age * lh
                    fill(p, withA(fromHsv(hash(idx, 1), 0.6f, 0.95f), ink(a))); c.drawCircle(r.left + pad + ts * 0.6f, y, ts * 0.6f, p)
                    val nm = CHAT_NAMES[(hash(idx, 2) * CHAT_NAMES.size).toInt().coerceAtMost(CHAT_NAMES.size - 1)]
                    val wd = CHAT_WORDS[(hash(idx, 3) * CHAT_WORDS.size).toInt().coerceAtMost(CHAT_WORDS.size - 1)]
                    val nw = lbl(c, p, nm, r.left + pad + ts * 1.5f, y, ts * 0.9f, withA(0xFFFFD27A.toInt(), ink(a)), mono = false, shadow = withA(0x99000000.toInt(), ink(a * 0.6f)))
                    lbl(c, p, wd, r.left + pad + ts * 2f + nw, y, ts * 0.9f, withA(-1, ink(a)), mono = false, bold = false, shadow = withA(0x99000000.toInt(), ink(a * 0.6f)))
                }
            }
            if (p("hearts") > 0.5f) {
                val path = Path()
                for (k in 0 until 8) {
                    val q = fr(t * 2f + hash(k, 3))
                    val y = r.bottom - pad - q * r.height() * 0.55f
                    val x = r.right - pad * 2f + sin(q * TAU * 1.5f + hash(k, 4) * 6f) * ts * 0.8f
                    heart(path, x, y, ts * 0.6f * (0.6f + 0.6f * sm(0f, 0.15f, q)))
                    fill(p, withA(HEART_COLS[k % HEART_COLS.size], ink(1f - sm(0.6f, 1f, q)))); c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("badge", "LIVE badge", 0xFFE8263B)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.GAME_HUD, "Game HUD", K,
        "A video game overlay: a score that ticks up, lives, a radar minimap, an ammo counter and an XP bar.",
        listOf(b("map", "Minimap", true), n("lives", "Lives", 0, 5, 3, TrackHint.PLAIN), b("xp", "XP bar", true), speed("Score ticks", 1, 16, 4), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val pad = mn * 0.04f; val ts = mn * 0.05f; val q = fr(n * t); val st = step(n)
            lbl(c, p, "SCORE", r.left + pad, r.top + pad + ts * 0.4f, ts * 0.7f, col("accent"))
            lbl(c, p, "%06d".format(1000 + st * 250), r.left + pad, r.top + pad + ts * 1.5f, ts * (1f + 0.3f * (1f - sm(0f, 0.25f, q))), -1)
            val path = Path()
            for (k in 0 until i("lives")) {
                heart(path, r.right - pad - ts * 0.6f - k * ts * 1.3f, r.top + pad + ts * 0.6f, ts * 0.5f)
                fill(p, 0xFFFF3040.toInt()); c.drawPath(path, p); stroke(p, 0xFF400008.toInt(), max(1f, ts * 0.08f)); c.drawPath(path, p)
            }
            val xpH = if (p("xp") > 0.5f) ts * 0.3f else 0f
            if (xpH > 0f) {
                val y0 = r.bottom - pad * 0.6f - xpH
                fill(p, 0x55FFFFFF); c.drawRect(r.left + pad, y0, r.right - pad, y0 + xpH, p)
                fill(p, 0xFF4FC3FF.toInt()); c.drawRect(r.left + pad, y0, r.left + pad + (r.width() - pad * 2f) * fr(t), y0 + xpH, p)
                lbl(c, p, "LV 7", r.left + pad, y0 - ts * 0.5f, ts * 0.6f, 0xFF4FC3FF.toInt())
            }
            val left = 8 - st % 9; val ay = r.bottom - pad - xpH - ts * 1.6f
            lbl(c, p, "AMMO", r.left + pad, ay - ts * 0.8f, ts * 0.6f, col("accent"))
            for (k in 0 until 8) {
                fill(p, if (k < left) -1 else 0x44FFFFFF); c.drawRect(r.left + pad + k * ts * 0.45f, ay - ts * 0.3f, r.left + pad + k * ts * 0.45f + ts * 0.3f, ay + ts * 0.5f, p)
            }
            if (p("map") > 0.5f) {
                val mr = mn * 0.13f; val mx = r.right - pad - mr; val my = r.bottom - pad - xpH - ts * 0.6f - mr
                val g0 = 0xFF34FF7A.toInt()
                fill(p, 0xAA0E1A12.toInt()); c.drawCircle(mx, my, mr, p)
                c.save(); c.clipPath(Path().apply { addCircle(mx, my, mr, Path.Direction.CW) })
                stroke(p, withA(g0, 0x44), max(1f, mr * 0.015f))
                for (j in -2..2) { c.drawLine(mx + j * mr * 0.4f, my - mr, mx + j * mr * 0.4f, my + mr, p); c.drawLine(mx - mr, my + j * mr * 0.4f, mx + mr, my + j * mr * 0.4f, p) }
                c.rotate(360f * t, mx, my)
                p.reset(); p.isAntiAlias = true; p.shader = SweepGradient(mx, my, intArrayOf(0, 0, withA(g0, 0x88)), floatArrayOf(0f, 0.75f, 1f))
                c.drawCircle(mx, my, mr, p); p.shader = null
                c.restore()
                fill(p, withA(0xFFFF3030.toInt(), ink(0.6f + 0.4f * osc(n * 2)))); c.drawCircle(mx + mr * 0.45f, my - mr * 0.3f, mr * 0.08f, p)
                fill(p, -1); c.drawPath(tri(mx, my, mr * 0.2f).apply { transform(Matrix().apply { setRotate(-90f, mx, my) }) }, p)
                stroke(p, g0, max(1f, mr * 0.04f)); c.drawCircle(mx, my, mr, p)
            }
            true
        },
        colors = listOf(col("accent", "Labels", 0xFFFFD23F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.TELESCOPE, "Telescope", K,
        "Looking through a telescope: one round, magnified view with a reticle, drifting over the scene, dark all around.",
        listOf(size("View size", 0.6f), f("zoom", "Zoom", 1f, 3f, 1.6f), b("reticle", "Reticle", true), speed("Drifts", 0, 4, 1), lineW(), lineSoft(), ch("look", "Reticle style", 0, "Marks", "Plain cross", "Red dot")),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val rr = mn * (0.25f + 0.25f * p("size")); val z = p("zoom")
            val sx = r.centerX(); val sy = r.centerY()
            val tx = cx + (if (sp == 0) 0f else osc(n) * rr * 0.3f); val ty = cy + (if (sp == 0) 0f else osc(n, 0.25f) * rr * 0.2f)
            fill(p, col("color")); c.drawRect(r, p)
            c.save(); c.clipPath(Path().apply { addCircle(sx, sy, rr, Path.Direction.CW) })
            val mx = Matrix(); mx.setScale(z, z, tx, ty); mx.postTranslate(sx - tx, sy - ty)
            lay(c, p, mx)
            radGrad(p, sx, sy, rr, intArrayOf(0, 0, 0xCC000000.toInt()), floatArrayOf(0f, 0.75f, 1f)); c.drawCircle(sx, sy, rr, p); p.shader = null
            val look = i("look")
            if (p("reticle") > 0.5f && look == 2) {
                fill(p, 0x55FF2020); c.drawCircle(sx, sy, rr * 0.05f, p)
                fill(p, 0xFFFF2020.toInt()); c.drawCircle(sx, sy, rr * 0.022f, p)
                stroke(p, 0xCCFF2020.toInt(), max(1f, u * 0.0025f)); c.drawCircle(sx, sy, rr * 0.18f, p)
            } else if (p("reticle") > 0.5f) {
                val lw = max(1f, u * 0.0025f)
                stroke(p, 0xCC000000.toInt(), lw); c.drawLine(sx - rr, sy, sx + rr, sy, p); c.drawLine(sx, sy - rr, sx, sy + rr, p)
                for (j in -4..4) if (j != 0 && look == 0) {
                    val d = j * rr * 0.18f; val tk = rr * (if (j % 2 == 0) 0.05f else 0.03f)
                    c.drawLine(sx + d, sy - tk, sx + d, sy + tk, p); c.drawLine(sx - tk, sy + d, sx + tk, sy + d, p)
                }
                if (look == 0) c.drawCircle(sx, sy, rr * 0.4f, p)
            }
            c.restore()
            stroke(p, 0xFF3A3A3A.toInt(), max(2f, rr * 0.04f)); c.drawCircle(sx, sy, rr, p)
            true
        },
        colors = listOf(col("color", "Around", 0xFF000000)), clip = false,
    )
    fx(
        EffectType.OLD_TV, "Old TV set", K,
        "The view inside a chunky old TV set: rounded screen, cabinet, knobs and a speaker grille, with glare on the glass.",
        listOf(size("Cabinet", 0.4f), ch("look", "Cabinet", 0, "Wood", "Cream plastic", "Silver", "Black"), b("glare", "Glass glare", true), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val m0 = (0.03f + p("size") * 0.09f) * mn; val side = m0 * 3.2f
            val sc = RectF(r.left + m0, r.top + m0, r.right - side, r.bottom - m0 * 1.2f); val rad = mn * 0.08f
            val look = i("look")
            val c0 = when (look) { 0 -> 0xFF7A4A26.toInt(); 1 -> 0xFFE9DCC4.toInt(); 2 -> 0xFFC8CCD2.toInt(); else -> 0xFF34363A.toInt() }
            val c1 = when (look) { 0 -> 0xFF4A2A12.toInt(); 1 -> 0xFFC9B79A.toInt(); 2 -> 0xFF7E848C.toInt(); else -> 0xFF101114.toInt() }
            val hole = frameHole(r, sc, rad)
            linGrad(p, r.left, r.top, r.left, r.bottom, intArrayOf(c0, c1)); c.drawPath(hole, p); p.shader = null
            if (look == 0) {
                c.save(); c.clipPath(hole); stroke(p, 0x22000000, max(1f, mn * 0.004f))
                for (j in 0..30) {
                    val y = r.top + j * r.height() / 30f; val path = Path(); var x = r.left; path.moveTo(x, y)
                    while (x < r.right) { x += m0; path.lineTo(x, y + sin(x / (m0 * 3f) + j * 1.7f) * m0 * 0.25f) }
                    c.drawPath(path, p)
                }
                c.restore()
            }
            stroke(p, 0xFF0D0D0D.toInt(), m0 * 0.35f); c.drawRoundRect(sc, rad, rad, p)
            val kx = r.right - side / 2f
            for (j in 0..1) {
                val ky = r.top + m0 + side * 0.6f + j * side * 0.9f; val kr = side * 0.28f
                fill(p, 0xFF2B2B2B.toInt()); c.drawCircle(kx, ky, kr, p); fill(p, 0xFF555555.toInt()); c.drawCircle(kx, ky, kr * 0.75f, p)
                val a = (j * 70f - 40f) * PIF / 180f
                stroke(p, 0xFFDDDDDD.toInt(), kr * 0.12f); c.drawLine(kx, ky, kx + cos(a) * kr * 0.7f, ky + sin(a) * kr * 0.7f, p)
            }
            stroke(p, 0x66000000, side * 0.06f)
            for (j in 0..6) { val y = r.bottom - m0 * 1.2f - side * 1.3f + j * side * 0.17f; c.drawLine(kx - side * 0.3f, y, kx + side * 0.3f, y, p) }
            if (p("glare") > 0.5f) {
                c.save(); c.clipPath(roundPath(sc, rad))
                linGrad(p, sc.left, sc.top, sc.right, sc.bottom, intArrayOf(0x30FFFFFF, 0, 0)); c.drawRect(sc, p)
                radGrad(p, sc.centerX(), sc.centerY(), hypot(sc.width(), sc.height()) * 0.6f, intArrayOf(0, 0, 0x66000000), floatArrayOf(0f, 0.6f, 1f)); c.drawRect(sc, p)
                c.restore(); p.shader = null
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PHONE_FRAME, "Phone screen", K,
        "The view on a phone: a bezel with rounded corners, a camera notch or hole, a status bar with time, signal and battery, and a home bar.",
        listOf(size("Bezel", 0.3f), ch("camera", "Camera", 0, "Notch", "Hole", "None", "Pill"), b("status", "Status bar", true), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bz = (0.015f + p("size") * 0.05f) * mn; val bc = col("color")
            val inner = RectF(r.left + bz, r.top + bz, r.right - bz, r.bottom - bz); val rad = bz * 2.5f + mn * 0.03f
            fill(p, bc); c.drawPath(frameHole(r, inner, rad), p)
            stroke(p, 0x33FFFFFF, max(1f, bz * 0.08f)); c.drawRoundRect(inner, rad, rad, p)
            when (i("camera")) {
                0 -> {
                    val nw = inner.width() * 0.32f; val nh = mn * 0.05f
                    fill(p, bc); c.drawRoundRect(inner.centerX() - nw / 2f, inner.top - nh, inner.centerX() + nw / 2f, inner.top + nh, nh * 0.6f, nh * 0.6f, p)
                    fill(p, 0xFF1A2333.toInt()); c.drawCircle(inner.centerX() + nw * 0.3f, inner.top + nh * 0.45f, nh * 0.22f, p)
                }
                1 -> { fill(p, 0xFF050505.toInt()); c.drawCircle(inner.centerX(), inner.top + mn * 0.035f, mn * 0.014f, p) }
                3 -> {
                    val pw = inner.width() * 0.13f; val py = inner.top + mn * 0.035f; val ph = mn * 0.018f
                    fill(p, 0xFF050505.toInt()); c.drawRoundRect(inner.centerX() - pw, py - ph, inner.centerX() + pw, py + ph, ph, ph, p)
                    fill(p, 0xFF1A2333.toInt()); c.drawCircle(inner.centerX() + pw * 0.7f, py, ph * 0.5f, p)
                }
            }
            if (p("status") > 0.5f) {
                val ts = mn * 0.035f; val sy = inner.top + mn * 0.035f
                lbl(c, p, "12:30", inner.left + mn * 0.06f, sy, ts, -1, mono = false, shadow = 0x66000000)
                val bw = ts * 1.8f; val bh = ts * 0.85f; val bx = inner.right - mn * 0.06f - bw
                stroke(p, -1, max(1f, ts * 0.08f)); c.drawRoundRect(bx, sy - bh / 2f, bx + bw, sy + bh / 2f, bh * 0.25f, bh * 0.25f, p)
                fill(p, -1); c.drawRoundRect(bx + bh * 0.15f, sy - bh * 0.35f, bx + bh * 0.15f + (bw - bh * 0.3f) * 0.7f, sy + bh * 0.35f, bh * 0.15f, bh * 0.15f, p)
                c.drawRect(bx + bw, sy - bh * 0.2f, bx + bw + bh * 0.15f, sy + bh * 0.2f, p)
                val wx = bx - ts * 0.9f
                stroke(p, -1, ts * 0.12f)
                for (j in 1..3) { val rr = ts * 0.22f * j; c.drawArc(wx - rr, sy + ts * 0.35f - rr, wx + rr, sy + ts * 0.35f + rr, 225f, 90f, false, p) }
                fill(p, -1)
                for (j in 0..3) { val x = wx - ts * 1.9f + j * ts * 0.3f; c.drawRect(x, sy + bh / 2f - bh * (0.3f + 0.23f * j), x + ts * 0.2f, sy + bh / 2f, p) }
            }
            fill(p, 0xCCFFFFFF.toInt())
            c.drawRoundRect(inner.centerX() - inner.width() * 0.17f, inner.bottom - mn * 0.03f, inner.centerX() + inner.width() * 0.17f, inner.bottom - mn * 0.021f, mn * 0.005f, mn * 0.005f, p)
            true
        },
        colors = listOf(col("color", "Bezel", 0xFF0B0B0C)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.APP_WINDOW, "App window", K,
        "The view in a desktop app window: a title bar with buttons and a file name, and a mouse pointer wandering around.",
        listOf(ch("look", "Style", 0, "Light", "Dark", "Retro"), b("cursor", "Mouse pointer", true), speed("Pointer moves", 1, 4, 1), lineW(), lineSoft(),
            f("barSize", "Title bar height", 0.5f, 2.5f, 1f, TrackHint.HEIGHT, "×%.2f"), f("pointer", "Pointer size", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("cursor") > 0f }), b("own", "Own bar color", false)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val th = mn * 0.07f * p("barSize"); val own = i("own") == 1; val oc = col("bar"); val look = i("look"); val title = m.text.ifBlank { "untitled" }
            val bar = if (own && look != 2) oc else when (look) { 0 -> 0xFFE9E9EC.toInt(); 1 -> 0xFF2B2D31.toInt(); else -> 0xFFD4D0C8.toInt() }
            stroke(p, if (look == 1) 0xFF1A1B1E.toInt() else 0xFF9A9A9A.toInt(), max(1.5f, mn * 0.006f)); c.drawRect(r.left + 1f, r.top + 1f, r.right - 1f, r.bottom - 1f, p)
            if (look == 2) {
                linGrad(p, r.left, 0f, r.right, 0f, if (own) intArrayOf(oc, mix(oc, -1, 0.6f)) else intArrayOf(0xFF0A246A.toInt(), 0xFFA6CAF0.toInt())); c.drawRect(r.left, r.top, r.right, r.top + th, p); p.shader = null
                lbl(c, p, title, r.left + th * 0.4f, r.top + th / 2f, th * 0.45f, -1, mono = false, shadow = 0)
                for (k in 0..2) {
                    val bs = th * 0.62f; val x1 = r.right - th * 0.2f - k * (bs + th * 0.08f); val x0 = x1 - bs; val y0 = r.top + (th - bs) / 2f
                    fill(p, bar); c.drawRect(x0, y0, x1, y0 + bs, p)
                    stroke(p, 0xFF404040.toInt(), max(1f, bs * 0.08f)); c.drawLine(x0, y0 + bs, x1, y0 + bs, p); c.drawLine(x1, y0, x1, y0 + bs, p)
                    stroke(p, 0xFF000000.toInt(), max(1f, bs * 0.1f)); val ix = (x0 + x1) / 2f; val iy = y0 + bs / 2f; val q0 = bs * 0.22f
                    when (k) {
                        0 -> { c.drawLine(ix - q0, iy - q0, ix + q0, iy + q0, p); c.drawLine(ix - q0, iy + q0, ix + q0, iy - q0, p) }
                        1 -> c.drawRect(ix - q0, iy - q0, ix + q0, iy + q0, p)
                        else -> c.drawLine(ix - q0, iy + q0, ix + q0, iy + q0, p)
                    }
                }
            } else {
                fill(p, bar); c.drawRect(r.left, r.top, r.right, r.top + th, p)
                val dots = intArrayOf(0xFFFF5F57.toInt(), 0xFFFEBC2E.toInt(), 0xFF28C840.toInt())
                for (k in 0..2) { fill(p, dots[k]); c.drawCircle(r.left + th * 0.5f + k * th * 0.55f, r.top + th / 2f, th * 0.18f, p) }
                lbl(c, p, title, r.centerX(), r.top + th / 2f, th * 0.42f, if (if (own) lum(oc) < 0.5f else look == 1) 0xFFDDDDDD.toInt() else 0xFF333333.toInt(), Paint.Align.CENTER, mono = false, bold = false, shadow = 0)
                stroke(p, if (look == 1) 0xFF1A1B1E.toInt() else 0xFFC4C4C8.toInt(), max(1f, mn * 0.003f)); c.drawLine(r.left, r.top + th, r.right, r.top + th, p)
            }
            if (p("cursor") > 0.5f) {
                val q = fr(n * t)
                val x = r.left + r.width() * (0.5f + 0.3f * sin(TAU * n * t)); val y = r.top + th + (r.height() - th) * (0.5f + 0.3f * sin(TAU * 2 * n * t + 0.7f))
                if (q in 0.2f..0.3f) { stroke(p, 0x88FFFFFF.toInt(), max(1f, mn * 0.004f)); c.drawCircle(x, y, mn * 0.04f * (q - 0.2f) / 0.1f, p) }
                val s = mn * 0.003f * p("pointer")
                val arrow = Path().apply {
                    moveTo(x, y); lineTo(x, y + 17 * s); lineTo(x + 4 * s, y + 13 * s); lineTo(x + 7 * s, y + 20 * s)
                    lineTo(x + 10 * s, y + 19 * s); lineTo(x + 7 * s, y + 12 * s); lineTo(x + 12 * s, y + 12 * s); close()
                }
                fill(p, -1); c.drawPath(arrow, p); stroke(p, 0xFF000000.toInt(), max(1f, s * 1.2f)); c.drawPath(arrow, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false, text = "untitled.png",
        colors = listOf(col("bar", "Title bar", 0xFF7C5CFF)),
    )
    fx(
        EffectType.SLIDE_PROJECTOR, "Slide projector", K,
        "A projected slide: warm bulb light, dim edges and a plastic slide mount; now and then it clunks out and the next slide drops in.",
        listOf(amount("Warm light", 0.6f), b("mount", "Slide mount", true), speed("Slide changes", 0, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val q = if (sp == 0) -1f else fr(n * t); val ww = r.width() * 1.06f
            if (q in 0f..0.2f) { fill(p, 0xFF050505.toInt()); c.drawRect(r, p) }
            if (q in 0.08f..0.12f) return@draw true
            val shift = when { q < 0f -> 0f; q < 0.08f -> sm(0f, 0.08f, q) * ww; q < 0.2f -> -(1f - sm(0.12f, 0.2f, q)) * ww; else -> 0f }
            val jolt = if (q >= 0.2f) u * 0.012f * exp(-(q - 0.2f) * 40f) * sin((q - 0.2f) * 120f) else 0f
            c.save(); c.translate(shift, jolt)
            lay(c, p, cm = scaleCm(1f + 0.08f * amt, 1f + 0.02f * amt, 1f - 0.12f * amt))
            radGrad(
                p, r.centerX(), r.centerY(), hypot(r.width(), r.height()) * 0.55f,
                intArrayOf(withA(0xFFFFE2A8.toInt(), ink(amt * 0.25f)), 0, withA(0xFF000000.toInt(), ink(amt * 0.45f))), floatArrayOf(0f, 0.5f, 1f),
            )
            p.blendMode = BlendMode.SRC_ATOP; c.drawRect(r, p); p.shader = null
            if (p("mount") > 0.5f) {
                val mw = min(r.width(), r.height()) * 0.06f; val hole = RectF(r.left + mw, r.top + mw, r.right - mw, r.bottom - mw)
                fill(p, col("mount")); c.drawPath(frameHole(r, hole, mw * 0.8f), p)
                stroke(p, 0x33000000, mw * 0.12f); c.drawRoundRect(hole, mw * 0.8f, mw * 0.8f, p)
            }
            c.restore(); true
        },
        colors = listOf(col("mount", "Mount", 0xFFEDE8DC)), clip = false,
    )
    fx(
        EffectType.PILLARBOX_BLUR, "Phone video bars", K,
        "The vertical phone video look: the picture as a tall strip in the middle, with blurred, zoomed copies filling the sides.",
        listOf(f("width", "Strip width", 0.3f, 0.9f, 0.56f, TrackHint.WIDTH), amount("Blur", 0.6f), f("dim", "Darken sides", 0f, 1f, 0.35f), f("zoom", "Side zoom", 1f, 2f, 1.35f)),
        draw { c, p ->
            val r = scr(); val sw = r.width() * p("width"); val x0 = r.centerX() - sw / 2f
            val bl = fx.blurred(ctx.layer, max(2f, (0.01f + amt * 0.05f) * u), true, true)
            p.reset(); p.isFilterBitmap = true; p.colorFilter = ColorMatrixColorFilter(scaleCm(1f - p("dim") * 0.7f, 1f - p("dim") * 0.7f, 1f - p("dim") * 0.7f))
            bl.draw(c, Matrix().apply { setScale(p("zoom"), p("zoom"), r.centerX(), r.centerY()) }, p)
            c.save(); c.clipRect(x0, r.top, x0 + sw, r.bottom); lay(c, p); c.restore()
            val sh = r.width() * 0.02f
            linGrad(p, x0 - sh, 0f, x0, 0f, intArrayOf(0, 0x55000000)); c.drawRect(x0 - sh, r.top, x0, r.bottom, p)
            linGrad(p, x0 + sw + sh, 0f, x0 + sw, 0f, intArrayOf(0, 0x55000000)); c.drawRect(x0 + sw, r.top, x0 + sw + sh, r.bottom, p)
            p.shader = null; true
        },
        clip = false,
    )
    fx(
        EffectType.PICTURE_IN_PICTURE, "Picture in picture", K,
        "A small inset of the view in a corner, zoomed in on the element, like a replay or a streamer's camera.",
        listOf(
            size("Inset size", 0.35f), ch("corner", "Corner", 1, "Top left", "Top right", "Bottom left", "Bottom right"),
            b("zoom", "Zoom on the element", true), speed("Slides in / loop", 0, 4, 0), lineW(), lineSoft(), ch("shape", "Inset", 0, "Rounded", "Circle"),
        ),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val round = i("shape") == 1
            val iw = r.width() * (0.2f + 0.3f * p("size")); val ih = if (round) iw else iw * r.height() / r.width()
            val mg = mn * 0.04f; val corner = i("corner")
            var x0 = if (corner % 2 == 0) r.left + mg else r.right - mg - iw; val y0 = if (corner < 2) r.top + mg else r.bottom - mg - ih
            if (sp > 0) {
                val q = fr(n * t); val vis = sm(0f, 0.12f, q) * (1f - sm(0.6f, 0.72f, q)); if (vis <= 0.001f) return@draw false
                val off = (1f - vis) * (iw + mg * 2f); x0 += if (corner % 2 == 0) -off else off
            }
            val ins = RectF(x0, y0, x0 + iw, y0 + ih); val rad = if (round) iw / 2f else mn * 0.02f
            fill(p, 0x55000000); c.drawRoundRect(ins.left + mn * 0.008f, ins.top + mn * 0.008f, ins.right + mn * 0.008f, ins.bottom + mn * 0.008f, rad, rad, p)
            c.save(); c.clipPath(roundPath(ins, rad))
            fill(p, 0xFF101010.toInt()); c.drawRect(ins, p)
            val mx = Matrix()
            if (p("zoom") > 0.5f) { val sc = iw / (r.width() * 0.45f); mx.setScale(sc, sc); mx.postTranslate(ins.centerX() - cx * sc, ins.centerY() - cy * sc) }
            else if (round) { val sc = max(iw / r.width(), ih / r.height()); mx.setScale(sc, sc); mx.postTranslate(ins.centerX() - r.centerX() * sc, ins.centerY() - r.centerY() * sc) }
            else { val sc = iw / r.width(); mx.setScale(sc, sc); mx.postTranslate(ins.left - r.left * sc, ins.top - r.top * sc) }
            lay(c, p, mx)
            c.restore()
            stroke(p, col("color"), max(1.5f, mn * 0.006f)); c.drawRoundRect(ins, rad, rad, p)
            true
        },
        colors = listOf(col("color", "Border", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.INSTANT_REPLAY, "Instant replay", K,
        "Sports replay graphics: a striped banner wipes across with the word, then a corner badge and slow-motion bars stay.",
        listOf(b("badge", "Corner badge", true), b("bars", "Slow-motion bars", true), speed("Replays / loop", 1, 4, 1), lineW(), lineSoft(), ang("slant", "Banner slant", -15f)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t); val mc = col("color"); val ac = col("accent")
            val word = m.text.ifBlank { "REPLAY" }; val ox = r.centerX(); val oy = r.centerY()
            val bh = if (p("bars") > 0.5f) r.height() * 0.06f else 0f
            if (bh > 0f) {
                fill(p, 0xDD000000.toInt()); c.drawRect(r.left, r.top, r.right, r.top + bh, p); c.drawRect(r.left, r.bottom - bh, r.right, r.bottom, p)
                lbl(c, p, "SLOW MOTION  x0.25", r.left + mn * 0.04f, r.bottom - bh / 2f, bh * 0.45f, ac, shadow = 0)
            }
            if (q < 0.2f) {
                val g = q / 0.2f; val d = hypot(r.width(), r.height()); val bw = r.width() * 0.8f
                val x = lerp(r.left - bw - d * 0.3f, r.right + d * 0.3f, g)
                c.save(); c.rotate(p("slant"), ox, oy)
                fill(p, mc); c.drawRect(x, oy - d, x + bw, oy + d, p)
                fill(p, ac); c.drawRect(x - bw * 0.08f, oy - d, x, oy + d, p); c.drawRect(x + bw, oy - d, x + bw * 1.08f, oy + d, p)
                text(c, p, word, x + bw / 2f, oy, mn * 0.15f, -1, mix(mc, 0xFF000000.toInt(), 0.5f))
                c.restore()
            }
            if (p("badge") > 0.5f && q >= 0.15f) {
                val br = mn * 0.06f; val bx = r.right - mn * 0.1f; val by = r.top + bh + mn * 0.1f
                fill(p, mc); c.drawCircle(bx, by, br, p); stroke(p, ac, br * 0.12f); c.drawCircle(bx, by, br, p)
                text(c, p, "R", bx, by, br * 1.1f, -1)
                if (step(n * 8) % 2 == 0) lbl(c, p, word, bx, by + br * 1.6f, br * 0.5f, -1, Paint.Align.CENTER, mono = false)
            }
            true
        },
        colors = listOf(col("color", "Banner", 0xFF1F6FFF), col("accent", "Stripes", 0xFFFFD21F)), blend = ModBlend.OVER, clip = false, text = "REPLAY",
    )
    fx(
        EffectType.VCR_OSD, "VCR display", K,
        "A video recorder's on-screen display: PLAY with a tape counter and SP, with a rewind or fast-forward search now and then.",
        listOf(b("counter", "Tape counter", true), b("blue", "Blue screen at start", false), speed("Searches / loop", 0, 4, 1)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val ts = mn * 0.06f; val pad = mn * 0.05f
            val q = if (sp == 0) 0.5f else fr(n * t)
            if (p("blue") > 0.5f && fr(t) < 0.07f) { fill(p, 0xFF1A2FD8.toInt()); c.drawRect(r, p) }
            val mode = when { sp > 0 && q < 0.1f -> 1; sp > 0 && q in 0.5f..0.6f -> 2; else -> 0 }
            val white = col("color"); val sh = 0xCC000000.toInt()
            val label = when (mode) { 1 -> "REW"; 2 -> "FF"; else -> "PLAY" }
            val y = r.top + pad + ts / 2f
            val tw = lbl(c, p, label, r.left + pad, y, ts, white, shadow = sh)
            val tx = r.left + pad + tw + ts * 0.6f
            val count = if (mode == 0) 1 else 2; val dir = if (mode == 1) -1f else 1f
            for (k in 0 until count) {
                val x = tx + k * ts * 0.75f
                fill(p, sh); c.drawPath(tri(x + ts * 0.07f, y + ts * 0.07f, ts * 0.8f, dir), p)
                fill(p, white); c.drawPath(tri(x, y, ts * 0.8f, dir), p)
            }
            if (p("counter") > 0.5f) {
                val secs = 754 + (t * 30f).toInt()
                lbl(c, p, "%d:%02d:%02d".format(secs / 3600, secs / 60 % 60, secs % 60), r.right - pad, y, ts, white, Paint.Align.RIGHT, shadow = sh)
            }
            lbl(c, p, "SP", r.right - pad, r.bottom - pad - ts / 2f, ts, white, Paint.Align.RIGHT, shadow = sh)
            if (mode != 0) {
                val fk = step(48)
                for (k in 0..2) {
                    val by = r.top + hash(fk, k, 1) * r.height(); val bh = ts * (0.15f + 0.3f * hash(fk, k, 2))
                    fill(p, 0x88FFFFFF.toInt()); c.drawRect(r.left, by, r.right, by + bh, p)
                    fill(p, 0x66000000); c.drawRect(r.left, by + bh, r.right, by + bh * 1.6f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Display", 0xFFF5F5F5)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.VIDEO_PLAYER, "Video player", K,
        "A video player's controls over the view: a progress bar with a moving playhead, pause, volume, time and fullscreen buttons.",
        listOf(b("hide", "Hide now and then", false), speed("Plays / loop", 1, 4, 1), lineW(), lineSoft(),
            n("secs", "Video length", 5, 3600, 15, TrackHint.PLAIN), f("size", "Controls size", 0.5f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), b("big", "Big play button", false)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            val vis = if (p("hide") > 0.5f) 1f - sm(0.45f, 0.52f, q) * (1f - sm(0.88f, 0.95f, q)) else 1f
            if (vis <= 0.01f) return@draw false
            val bc = col("color"); val ks = p("size"); val ch0 = mn * 0.22f * ks; val wv = ink(vis)
            linGrad(p, 0f, r.bottom - ch0, 0f, r.bottom, intArrayOf(0, withA(0xFF000000.toInt(), ink(0.65f * vis)))); c.drawRect(r.left, r.bottom - ch0, r.right, r.bottom, p); p.shader = null
            val by = r.bottom - ch0 * 0.55f; val x0 = r.left + mn * 0.04f; val x1 = r.right - mn * 0.04f; val bh = max(2f, mn * 0.008f * ks)
            fill(p, withA(-1, ink(0.3f * vis))); c.drawRect(x0, by - bh / 2f, x1, by + bh / 2f, p)
            fill(p, withA(-1, ink(0.5f * vis))); c.drawRect(x0, by - bh / 2f, x0 + (x1 - x0) * min(1f, q + 0.2f), by + bh / 2f, p)
            val xp = x0 + (x1 - x0) * q
            fill(p, withA(bc, wv)); c.drawRect(x0, by - bh / 2f, xp, by + bh / 2f, p); c.drawCircle(xp, by, bh * 1.8f, p)
            val iy = r.bottom - ch0 * 0.25f; val s = mn * 0.05f * ks; val wc = withA(-1, wv)
            fill(p, wc)
            c.drawRect(x0 + s * 0.2f, iy - s * 0.35f, x0 + s * 0.38f, iy + s * 0.35f, p); c.drawRect(x0 + s * 0.55f, iy - s * 0.35f, x0 + s * 0.73f, iy + s * 0.35f, p)
            c.drawPath(tri(x0 + s * 1.5f, iy, s * 0.6f), p); c.drawRect(x0 + s * 1.82f, iy - s * 0.3f, x0 + s * 1.92f, iy + s * 0.3f, p)
            val vx = x0 + s * 2.6f
            c.drawRect(vx, iy - s * 0.15f, vx + s * 0.18f, iy + s * 0.15f, p)
            c.drawPath(Path().apply { moveTo(vx + s * 0.15f, iy - s * 0.15f); lineTo(vx + s * 0.42f, iy - s * 0.38f); lineTo(vx + s * 0.42f, iy + s * 0.38f); lineTo(vx + s * 0.15f, iy + s * 0.15f); close() }, p)
            stroke(p, wc, max(1f, s * 0.07f))
            for (j in 1..2) { val rr = s * 0.2f * j; c.drawArc(vx + s * 0.4f - rr, iy - rr, vx + s * 0.4f + rr, iy + rr, -45f, 90f, false, p) }
            val all = i("secs"); val secs = (q * all).toInt()
            lbl(c, p, "%d:%02d / %d:%02d".format(secs / 60, secs % 60, all / 60, all % 60), vx + s * 1.2f, iy, s * 0.42f, wc, mono = false, bold = false, shadow = 0)
            stroke(p, wc, max(1f, s * 0.08f)); val fx0 = x1 - s * 0.3f; val fs = s * 0.25f
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val cx0 = fx0 + sx * fs; val cy0 = iy + sy * fs
                c.drawLine(cx0, cy0, cx0 - sx * fs * 0.6f, cy0, p); c.drawLine(cx0, cy0, cx0, cy0 - sy * fs * 0.6f, p)
            }
            c.drawCircle(x1 - s * 1.3f, iy, s * 0.22f, p); fill(p, wc); c.drawCircle(x1 - s * 1.3f, iy, s * 0.08f, p)
            if (i("big") == 1) {
                val br = mn * 0.13f * ks
                fill(p, withA(0xFF000000.toInt(), ink(0.55f * vis))); c.drawCircle(r.centerX(), r.centerY(), br, p)
                fill(p, wc); c.drawPath(tri(r.centerX() + br * 0.08f, r.centerY(), br * 0.95f), p)
            }
            true
        },
        colors = listOf(col("color", "Progress", 0xFFFF2D2D)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.ARCADE_SCREEN, "Arcade screen", K,
        "An arcade cabinet screen: 1UP and HI-SCORE at the top, a blinking INSERT COIN, credits, and a neon bezel.",
        listOf(b("bezel", "Neon bezel", true), speed("Blinks / loop", 1, 16, 4), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val ts = mn * 0.05f; val pad = mn * 0.05f; val nc = col("color")
            var bw = 0f
            if (p("bezel") > 0.5f) {
                bw = mn * 0.035f; val inner = RectF(r.left + bw, r.top + bw, r.right - bw, r.bottom - bw)
                fill(p, 0xFF0A0A14.toInt()); c.drawPath(frameHole(r, inner, bw), p)
                stroke(p, withA(nc, 90), bw * 0.6f); c.drawRoundRect(inner, bw, bw, p)
                stroke(p, nc, bw * 0.18f); c.drawRoundRect(inner, bw, bw, p)
            }
            val red = 0xFFFF3B3B.toInt(); val y = r.top + bw + pad + ts * 0.5f; val on = step(n * 2) % 2 == 0
            lbl(c, p, "1UP", r.left + bw + pad, y, ts, red, shadow = 0)
            lbl(c, p, "%06d".format(1250 + step(n) * 100), r.left + bw + pad, y + ts * 1.3f, ts, -1, shadow = 0)
            lbl(c, p, "HI-SCORE", r.centerX(), y, ts, red, Paint.Align.CENTER, shadow = 0)
            lbl(c, p, "050000", r.centerX(), y + ts * 1.3f, ts, -1, Paint.Align.CENTER, shadow = 0)
            if (on) lbl(c, p, "2UP", r.right - bw - pad, y, ts, red, Paint.Align.RIGHT, shadow = 0)
            if (on) lbl(c, p, m.text.ifBlank { "INSERT COIN" }, r.centerX(), r.bottom - bw - pad - ts * 2.2f, ts * 1.1f, col("prompt"), Paint.Align.CENTER, shadow = 0)
            lbl(c, p, "CREDIT 0", r.right - bw - pad, r.bottom - bw - pad - ts * 0.5f, ts * 0.8f, -1, Paint.Align.RIGHT, shadow = 0)
            true
        },
        colors = listOf(col("color", "Neon", 0xFFFF2BD6), col("prompt", "Prompt", 0xFFFFE14D)), blend = ModBlend.OVER, clip = false, text = "INSERT COIN",
    )
    fx(
        EffectType.AUDIENCE, "Cinema audience", K,
        "Dark silhouettes of the people in the front rows at the bottom of the screen; someone shifts, a hand reaches for popcorn.",
        listOf(n("count", "Heads", 3, 14, 7, TrackHint.PLAIN), size("Head size", 0.5f), b("popcorn", "Popcorn grab", true), speed("Fidgets / loop", 1, 8, 2), seed(), n("rows", "Rows", 1, 3, 2, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val hc = col("color"); val cnt = i("count"); val q = fr(t)
            val s = r.width() / cnt * (0.3f + 0.4f * p("size"))
            val mover = (hash(0, 0, 9) * cnt).toInt().coerceAtMost(cnt - 1)
            for (row in i("rows") - 1 downTo 0) {
                val rs = when (row) { 0 -> 1.15f; 1 -> 0.8f; else -> 0.62f }
                for (k in 0 until cnt) {
                    var x = r.left + (k + 0.5f + (if (row == 1) 0.5f else if (row == 2) 0.25f else 0f) + (hash(k, row, 1) - 0.5f) * 0.3f) / cnt * r.width()
                    val hs = s * rs * (0.85f + 0.3f * hash(k, row, 2))
                    val by = when (row) { 0 -> r.bottom + hs * 0.25f; 1 -> r.bottom - hs * 0.9f; else -> r.bottom - hs * 3f }
                    val bob = tnoise(n, hash(k, row, 3)) * hs * 0.06f; val tilt = tnoise(n, hash(k, row, 4) + 0.5f) * 8f
                    if (row == 0 && k == mover) x += hs * 0.7f * sm(0.3f, 0.4f, q) * (1f - sm(0.7f, 0.8f, q))
                    fill(p, hc)
                    c.drawOval(x - hs * 1.5f, by + hs * 0.55f, x + hs * 1.5f, by + hs * 2.8f, p)
                    c.drawRect(x - hs * 0.3f, by, x + hs * 0.3f, by + hs * 0.9f, p)
                    c.save(); c.rotate(tilt, x, by + hs * 0.8f)
                    c.drawOval(x - hs * 0.72f, by - hs * 0.9f + bob, x + hs * 0.72f, by + hs * 0.75f + bob, p)
                    c.drawCircle(x - hs * 0.72f, by + bob, hs * 0.16f, p); c.drawCircle(x + hs * 0.72f, by + bob, hs * 0.16f, p)
                    when ((hash(k, row, 5) * 4f).toInt()) {
                        0 -> c.drawCircle(x + hs * 0.1f, by - hs * 1.0f + bob, hs * 0.35f, p)
                        1 -> { c.drawArc(x - hs * 0.78f, by - hs * 1.0f + bob, x + hs * 0.78f, by + hs * 0.3f + bob, 180f, 180f, true, p); c.drawRect(x, by - hs * 0.4f + bob, x + hs * 1.25f, by - hs * 0.3f + bob, p) }
                        2 -> {
                            val sp0 = Path(); sp0.moveTo(x - hs * 0.6f, by - hs * 0.5f + bob)
                            for (j in 0..4) { val sx = x - hs * 0.6f + j * hs * 0.3f; sp0.lineTo(sx + hs * 0.15f, by - hs * 1.25f + bob); sp0.lineTo(sx + hs * 0.3f, by - hs * 0.6f + bob) }
                            sp0.close(); c.drawPath(sp0, p)
                        }
                    }
                    c.restore()
                }
            }
            if (p("popcorn") > 0.5f) {
                val bx = r.left + r.width() * 0.78f; val bs = s * 0.9f; val bt = r.bottom - bs * 1.4f
                val reach = sin(PIF * cl((fr(n * t) - 0.45f) / 0.2f))
                if (reach > 0f) { fill(p, hc); val hy = lerp(r.bottom + bs, bt - bs * 0.2f, reach); c.drawOval(bx - bs * 0.9f, hy - bs * 0.25f, bx - bs * 0.3f, hy + bs * 0.35f, p); c.drawRect(bx - bs * 0.85f, hy, bx - bs * 0.4f, r.bottom, p) }
                fill(p, mix(hc, -1, 0.08f))
                c.drawPath(Path().apply { moveTo(bx - bs * 0.6f, bt); lineTo(bx + bs * 0.6f, bt); lineTo(bx + bs * 0.45f, r.bottom); lineTo(bx - bs * 0.45f, r.bottom); close() }, p)
                for (j in 0..4) c.drawCircle(bx - bs * 0.5f + j * bs * 0.25f, bt - bs * 0.05f, bs * 0.18f, p)
            }
            true
        },
        colors = listOf(col("color", "Silhouettes", 0xFF0B0B0F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PLANE_WINDOW, "Plane window", K,
        "Looking out of an airplane window: the rounded window in the cabin wall, with a shade that slides down and up.",
        listOf(size("Window size", 0.6f), b("shade", "Window shade", true), speed("Shade moves", 0, 4, 1), lineW(), lineSoft(), f("tall", "Window height", 0.8f, 1.8f, 1.35f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = scr(); var ww = r.width() * (0.35f + 0.45f * p("size")); var wh = ww * p("tall")
            if (wh > r.height() * 0.9f) { val k = r.height() * 0.9f / wh; ww *= k; wh *= k }
            val win = RectF(r.centerX() - ww / 2f, r.centerY() - wh / 2f, r.centerX() + ww / 2f, r.centerY() + wh / 2f); val rad = ww * 0.45f
            val wc = col("color"); val blk = 0xFF000000.toInt()
            linGrad(p, r.left, r.top, r.right, r.bottom, intArrayOf(mix(wc, -1, 0.15f), mix(wc, blk, 0.12f))); c.drawPath(frameHole(r, win, rad), p)
            val fw = ww * 0.09f; val ow = RectF(win.left - fw, win.top - fw, win.right + fw, win.bottom + fw)
            val ring = Path().apply { fillType = Path.FillType.EVEN_ODD; addRoundRect(ow, rad + fw, rad + fw, Path.Direction.CW); addRoundRect(win, rad, rad, Path.Direction.CW) }
            linGrad(p, ow.left, ow.top, ow.right, ow.bottom, intArrayOf(mix(wc, blk, 0.05f), mix(wc, blk, 0.3f))); c.drawPath(ring, p); p.shader = null
            stroke(p, 0x33000000, fw * 0.12f); c.drawRoundRect(ow, rad + fw, rad + fw, p)
            c.save(); c.clipPath(roundPath(win, rad))
            if (p("shade") > 0.5f) {
                val lev = if (sp == 0) 0.3f else pulse(n) * 0.65f
                if (lev > 0.01f) {
                    val sy = win.top + lev * wh
                    fill(p, mix(wc, -1, 0.25f)); c.drawRect(win.left, win.top, win.right, sy, p)
                    fill(p, mix(wc, blk, 0.35f)); c.drawRoundRect(win.centerX() - ww * 0.12f, sy - wh * 0.035f, win.centerX() + ww * 0.12f, sy - wh * 0.015f, wh * 0.01f, wh * 0.01f, p)
                }
            }
            linGrad(p, win.left, win.top, win.right, win.bottom, intArrayOf(0x26FFFFFF, 0, 0x14FFFFFF)); c.drawRect(win, p); p.shader = null
            c.restore(); true
        },
        colors = listOf(col("color", "Cabin wall", 0xFFE6E2D8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.REARVIEW_MIRROR, "Rear-view mirror", K,
        "A car's rear-view mirror hangs at the top of the screen, showing the view mirrored, swaying a little; fuzzy dice optional.",
        listOf(size("Mirror size", 0.5f), b("flip", "Mirrored", true), b("dice", "Fuzzy dice", false), speed("Sways", 0, 4, 1), lineW(), lineSoft(),
            ch("shape", "Shape", 0, "Rounded", "Oval ends", "Square"), ch("at", "Hangs", 0, "Middle", "Left", "Right"), f("zoom", "Zoom", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
        draw { c, p ->
            val r = scr(); val mw = r.width() * (0.3f + 0.35f * p("size")); val mh = mw * 0.3f
            val mx0 = when (i("at")) { 1 -> r.left + mw * 0.6f; 2 -> r.right - mw * 0.6f; else -> r.centerX() }; val my0 = r.top + r.height() * 0.04f + mh * 0.6f; val fc = col("color")
            c.save(); c.rotate(if (sp == 0) 0f else 1.5f * osc(n), mx0, r.top)
            stroke(p, fc, mw * 0.035f); c.drawLine(mx0, r.top - 2f, mx0, my0 - mh * 0.45f, p)
            val mr = RectF(mx0 - mw / 2f, my0 - mh / 2f, mx0 + mw / 2f, my0 + mh / 2f); val rad = mh * when (i("shape")) { 1 -> 0.5f; 2 -> 0.08f; else -> 0.45f }
            c.save(); c.clipPath(roundPath(mr, rad))
            fill(p, 0xFF202226.toInt()); c.drawRect(mr, p)
            val sc = mw / r.width() * 1.3f * p("zoom")
            val mm = Matrix(); mm.setScale(if (p("flip") > 0.5f) -sc else sc, sc, r.centerX(), r.centerY()); mm.postTranslate(mx0 - r.centerX(), my0 - r.centerY())
            lay(c, p, mm)
            linGrad(p, mr.left, mr.top, mr.right, mr.bottom, intArrayOf(0x30FFFFFF, 0, 0x18FFFFFF)); c.drawRect(mr, p); p.shader = null
            c.restore()
            stroke(p, fc, mh * 0.12f); c.drawRoundRect(mr, rad, rad, p)
            if (p("dice") > 0.5f) {
                for (j in 0..1) {
                    val hx = mx0 + (j - 0.5f) * mw * 0.08f; val hy = my0 + mh * 0.5f
                    val a = (12f * osc(max(1, n) * 2, j * 0.2f)) * PIF / 180f; val ln = mh * (0.9f + j * 0.2f)
                    val dx = hx + sin(a) * ln; val dy = hy + cos(a) * ln; val ds = mh * 0.42f
                    stroke(p, 0xFFEEEEEE.toInt(), max(1f, mh * 0.02f)); c.drawLine(hx, hy, dx, dy, p)
                    c.save(); c.rotate(-a * 180f / PIF + j * 20f, dx, dy + ds / 2f)
                    fill(p, col("dieColor")); c.drawRoundRect(dx - ds / 2f, dy, dx + ds / 2f, dy + ds, ds * 0.2f, ds * 0.2f, p)
                    fill(p, 0xFF111111.toInt())
                    for ((ex, ey) in listOf(0.25f to 0.25f, 0.5f to 0.5f, 0.75f to 0.75f)) c.drawCircle(dx - ds / 2f + ex * ds, dy + ey * ds, ds * 0.08f, p)
                    c.restore()
                }
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Mirror frame", 0xFF1C1C1E), col("dieColor", "Dice", 0xFFFF6FAE)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PEEPHOLE, "Door peephole", K,
        "Seen through a door's peephole: a bulging round fisheye view with darkness all around.",
        listOf(size("Hole size", 0.6f), amount("Bulge", 0.7f), speed("Wobbles", 0, 4, 0),
            f("rimW", "Ring width", 0f, 0.6f, 0.07f, TrackHint.WIDTH), f("dark", "Dark edges", 0f, 1.4f, 0.7f, TrackHint.OPACITY)),
        pass {
            val r = scr(); val rr = min(r.width(), r.height()) * (0.3f + 0.2f * p("size"))
            val ox = r.centerX() + (if (sp == 0) 0f else osc(n) * rr * 0.03f); val oy = r.centerY() + (if (sp == 0) 0f else osc(n, 0.25f) * rr * 0.02f)
            val ex = 1f + amt * 1.5f; val dc = withA(col("color"), 255); val rim = withA(col("rim"), 255); val rw = 1f + p("rimW"); val dkk = p("dark"); val reach = 1.7f
            val blk = 0xFF000000.toInt()
            nativeIf(rim == 0xFF6B5A3A.toInt() && rw == 1.07f && dkk == 0.7f, NP_PEEPHOLE, intArrayOf(dc), floatArrayOf(rr, ox, oy, ex)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dx = x + 0.5f - ox; val dy = y + 0.5f - oy; val d = sqrt(dx * dx + dy * dy) / rr
                    if (d >= 1f) { dst[i] = if (d < rw) mix(rim, dc, sm(1f, rw, d)) else dc; continue }
                    val f = if (d < 1e-4f) 0f else d.pow(ex - 1f) * reach
                    val s = sample(src, ox + dx * f, oy + dy * f)
                    val dk = min(1f, sm(0.65f, 1f, d) * dkk)
                    dst[i] = if (A(s) == 0) (if (dk > 0.01f) withA(blk, ink(dk)) else 0) else mixRgb(s, blk, dk)
                }
            }
        },
        colors = listOf(col("color", "Door", 0xFF0A0806), col("rim", "Ring", 0xFF6B5A3A)), clip = false,
    )
}
