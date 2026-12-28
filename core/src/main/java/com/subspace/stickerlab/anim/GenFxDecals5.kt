package com.subspace.stickerlab.anim

import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/* The seventh set, part three: game & UI, doodles & marks, critters & nature. */

/** The pixel heart of [PIXEL_HEARTS] (7 × 6, rows top to bottom). */
private val PIXEL_HEART = arrayOf(".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X...")

fun GenReg.decalFx5() {
    gameDecals5(); doodleDecals5(); critterDecals5()
}

// ---- game & UI -----------------------------------------------------------------------------------

private fun GenReg.gameDecals5() {
    decal(
        EffectType.PIXEL_HEARTS, "Pixel hearts", "Retro pixel-art life hearts over the head, losing one and blinking.",
        listOf(size("Heart size", 0.4f), n("count", "Lives", 1, 6, 3, TrackHint.PLAIN), speed("Hits / loop", 0, 4, 1), times("gap", "Spacing")), "Head top",
        listOf(col("color", "Hearts", 0xFFFF2B3B), col("empty", "Lost hearts", 0xFF3A3A44)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val px = rad * (0.012f + p("size") * 0.02f); val nl = i("count"); val q = if (sp == 0) 0f else fr(sp * t)
        val lost = if (sp == 0) 0 else min(nl - 1, (q * 3f).toInt()); val blink = sp != 0 && fr(q * 3f) < 0.25f && fr(q * 24f) < 0.5f
        val hw = px * 7f; val y0 = hd.y - px * 9f
        for (k in 0 until nl) {
            val x0 = hd.x + (k - (nl - 1) / 2f) * hw * 1.2f * p("gap") - hw / 2f
            val full = k < nl - lost || (k == nl - lost && blink)
            for ((ry, row) in PIXEL_HEART.withIndex()) for ((rx, ch0) in row.withIndex()) if (ch0 == 'X') {
                fill(p, if (full) col("color") else col("empty"))
                c.drawRect(x0 + rx * px, y0 + ry * px, x0 + (rx + 1) * px + 0.5f, y0 + (ry + 1) * px + 0.5f, p)
            }
            if (full) { fill(p, 0xCCFFFFFF.toInt()); c.drawRect(x0 + px, y0 + px, x0 + px * 2f, y0 + px * 2f, p) }
        }
        true
    }
    decal(
        EffectType.PROGRESS_RING, "Progress ring", "A circular progress ring filling up with a percentage.",
        listOf(size("Ring size", 0.4f), speed("Fills / loop", 1, 4, 1), ch("turn", "Fills", 0, "Clockwise", "Counterclockwise"), ang("start", "Starts at", -90f), b("label", "Percentage", true), lineW(), lineSoft()), "Ring center", listOf(col("color", "Ring", 0xFF2ECC71)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.12f); val r = rad * (0.1f + p("size") * 0.2f); val q = cl(fr(sp * t) / 0.85f)
        fill(p, 0xCC15151F.toInt()); c.drawCircle(an.x, an.y, r * 1.15f, p)
        stroke(p, 0x40FFFFFF, r * 0.18f); c.drawCircle(an.x, an.y, r, p)
        stroke(p, col("color"), r * 0.18f); c.drawArc(RectF(an.x - r, an.y - r, an.x + r, an.y + r), p("start"), (if (i("turn") == 1) -360f else 360f) * q, false, p)
        if (i("label") == 1) text(c, p, "${(q * 100).toInt()}%", an.x, an.y, r * 0.55f, -1)
        true
    }
    decal(
        EffectType.LOADING_BAR, "Loading bar", "A striped loading bar filling up under a LOADING label.",
        listOf(size("Bar size", 0.5f), speed("Loads / loop", 1, 4, 1), ch("style", "Style", 0, "Stripes", "Blocks", "Plain"), lineW(), lineSoft()), "Bar center",
        listOf(col("color", "Bar", 0xFF2E7DFF)), text = "LOADING…",
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val bw = rad * (0.6f + p("size") * 1.0f); val bh = bw * 0.1f; val q = cl(fr(sp * t) / 0.85f)
        val r = RectF(an.x - bw / 2f, an.y - bh / 2f, an.x + bw / 2f, an.y + bh / 2f)
        fill(p, 0xDD202024.toInt()); c.drawRoundRect(r, bh * 0.5f, bh * 0.5f, p)
        val f0 = RectF(r.left + bh * 0.15f, r.top + bh * 0.15f, r.left + bh * 0.15f + (r.width() - bh * 0.3f) * q, r.bottom - bh * 0.15f)
        if (f0.width() > 1f) {
            fill(p, col("color")); c.drawRoundRect(f0, bh * 0.35f, bh * 0.35f, p)
            val style = i("style")
            if (style == 0) { c.save(); c.clipRect(f0); stroke(p, 0x40FFFFFF, bh * 0.3f)
            var x = f0.left - bh * 2f + fr(sp * 4 * t) * bh; while (x < f0.right + bh) { c.drawLine(x, f0.bottom, x + bh * 0.7f, f0.top, p); x += bh }
            c.restore() }
            // blocks: gaps cut into the fill, evenly over the whole bar
            if (style == 1) { fill(p, 0xDD202024.toInt()); for (k in 1..9) { val gx = r.left + r.width() * k / 10f; if (gx < f0.right) c.drawRect(gx - bh * 0.12f, f0.top, gx + bh * 0.12f, f0.bottom, p) } }
        }
        text(c, p, m.text.ifEmpty { " " }, an.x, r.top - bh * 0.9f, bh * 1.1f, -1, DC_BLACK)
        true
    }
    decal(
        EffectType.CHECKPOINT_FLAG, "Checkpoint flag", "A checkered flag on a pole, waving.",
        listOf(size("Flag size", 0.4f), speed("Waves", 1, 8, 2), n("cols", "Columns", 2, 12, 6, TrackHint.PLAIN), n("rows", "Rows", 1, 8, 4, TrackHint.PLAIN), times("amp", "Wave height"), ch("side", "Flies to", 0, "Right", "Left"), lineW(), lineSoft()), "Pole base", listOf(col("color", "Checks", 0xFF141414), col("other", "Other checks", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 1f); val s = rad * (0.25f + p("size") * 0.45f); val top = an.y - s * 1.6f
        stroke(p, 0xFF8A8F98.toInt(), s * 0.05f); c.drawLine(an.x, an.y, an.x, top, p)
        val fw = s * 0.8f; val fh = s * 0.5f; val cols = i("cols"); val rows = i("rows")
        val wh = s * 0.06f * p("amp"); val flipped = if (i("side") == 1) c.save().also { c.scale(-1f, 1f, an.x, an.y) } else -1
        for (j in 0 until rows) for (k in 0 until cols) {
            val x0 = an.x + fw * k / cols; val x1 = an.x + fw * (k + 1) / cols
            val w0 = wh * sin(TAU * (k / cols.toFloat() - sp * t)) * k / cols; val w1 = wh * sin(TAU * ((k + 1) / cols.toFloat() - sp * t)) * (k + 1) / cols
            val path = Path(); dcPoly(path, x0, top + fh * j / rows + w0, x1, top + fh * j / rows + w1, x1, top + fh * (j + 1) / rows + w1, x0, top + fh * (j + 1) / rows + w0)
            fill(p, if ((j + k) % 2 == 0) col("color") else col("other")); c.drawPath(path, p)
        }
        if (flipped >= 0) c.restoreToCount(flipped)
        fill(p, 0xFFFFC21A.toInt()); c.drawCircle(an.x, top, s * 0.06f, p)
        true
    }
    decal(
        EffectType.POWER_ORB, "Power-up orb", "A glowing power-up orb with a plus sign, floating above the head.",
        listOf(size("Orb size", 0.4f), speed("Bobs", 0, 4, 1), ch("symbol", "Symbol", 0, "Plus", "Star", "Heart", "None")), "Head top", listOf(col("color", "Orb", 0xFF3DDC5A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val r = rad * (0.07f + p("size") * 0.14f); val y = hd.y - r * 2.2f + dcWob(r * 0.3f); val cc = col("color")
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(hd.x, y, r * 2.2f, intArrayOf(fade(cc, 0.5f), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
        c.drawCircle(hd.x, y, r * 2.2f, p); p.shader = null
        dcBall(c, p, hd.x, y, r, cc)
        fill(p, -1)
        when (i("symbol")) {
            0 -> { c.drawRect(hd.x - r * 0.5f, y - r * 0.13f, hd.x + r * 0.5f, y + r * 0.13f, p); c.drawRect(hd.x - r * 0.13f, y - r * 0.5f, hd.x + r * 0.13f, y + r * 0.5f, p) }
            1 -> { val s = Path(); star(s, hd.x, y, r * 0.6f); c.drawPath(s, p) }
            2 -> { val s = Path(); heart(s, hd.x, y, r * 0.48f); c.drawPath(s, p) }
        }
        true
    }
    decal(
        EffectType.TREASURE_CHEST, "Treasure chest", "A treasure chest beside the element, its lid popping open with a golden glow.",
        listOf(size("Chest size", 0.4f), speed("Opens / loop", 0, 4, 1), lineW(), lineSoft()), "Chest base",
        listOf(col("color", "Wood", 0xFF8B5A2B), col("gold", "Gold", 0xFFFFC21A), col("glow", "Glow", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.92f, 1f); val s = rad * (0.18f + p("size") * 0.3f); val cc = col("color"); val gold = col("gold")
        val open = if (sp == 0) 1f else sm(0.1f, 0.3f, fr(sp * t)) * (1f - sm(0.85f, 1f, fr(sp * t)))
        val body = RectF(an.x - s * 0.6f, an.y - s * 0.6f, an.x + s * 0.6f, an.y)
        if (open > 0.05f) {
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(an.x, body.top, s * 1.2f, intArrayOf(fade(col("glow"), 0.7f * open), fade(col("glow"), 0f)), null, Shader.TileMode.CLAMP)
            c.drawCircle(an.x, body.top, s * 1.2f, p); p.shader = null
            fill(p, gold); c.drawOval(an.x - s * 0.5f, body.top - s * 0.15f, an.x + s * 0.5f, body.top + s * 0.15f, p)
        }
        fill(p, cc); c.drawRect(body, p)
        fill(p, gold); c.drawRect(body.left, body.top + s * 0.15f, body.right, body.top + s * 0.25f, p); c.drawRect(an.x - s * 0.08f, body.top + s * 0.1f, an.x + s * 0.08f, body.top + s * 0.35f, p)
        stroke(p, dcInk(cc), s * 0.03f); c.drawRect(body, p)
        dcTurned(c, -80f * open, body.left, body.top) {
            val lid = RectF(body.left, body.top - s * 0.35f, body.right, body.top)
            fill(p, mix(cc, -1, 0.08f)); c.drawRoundRect(lid, s * 0.25f, s * 0.25f, p); c.drawRect(lid.left, lid.centerY(), lid.right, lid.bottom, p)
            fill(p, gold); c.drawRect(lid.left, lid.bottom - s * 0.08f, lid.right, lid.bottom, p)
            stroke(p, dcInk(cc), s * 0.03f); c.drawRoundRect(lid, s * 0.25f, s * 0.25f, p)
        }
        true
    }
    decal(
        EffectType.GAME_OVER, "Game over", "\"GAME OVER\" over the element on a dark band, blinking.",
        listOf(size("Text size", 0.5f), speed("Blinks", 0, 8, 2), times("band", "Band height")), "Center",
        listOf(col("color", "Text", 0xFFFF2B3B), col("back", "Band", 0xAA000000), col("edge", "Outline", 0xFF3A0008)), text = "GAME OVER",
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val txt = m.text.ifEmpty { " " }; val ts = dcFit(p, txt, bounds.width() * (0.5f + p("size") * 0.4f), rad * 0.3f)
        val hh = ts * 0.9f * p("band"); fill(p, col("back")); c.drawRect(frame.left, ce.y - hh, frame.right, ce.y + hh, p)
        if (sp == 0 || fr(sp * t) < 0.7f) text(c, p, txt, ce.x, ce.y, ts, col("color"), col("edge"), mono = true)
        true
    }
    decal(
        EffectType.PAUSE_ICON, "Pause icon", "A see-through pause button over the element.",
        listOf(size("Icon size", 0.4f), speed("Pulses", 0, 4, 0)), "Center", listOf(col("color", "Icon", 0xFFFFFFFF), col("disc", "Disc", 0x66000000)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r = rad * (0.15f + p("size") * 0.3f) * (if (sp == 0) 1f else 0.95f + 0.05f * pulse())
        fill(p, col("disc")); c.drawCircle(ce.x, ce.y, r, p)
        fill(p, fade(col("color"), 0.9f)); for (side in DC_SIDES) c.drawRoundRect(ce.x + side * r * 0.25f - r * 0.13f, ce.y - r * 0.45f, ce.x + side * r * 0.25f + r * 0.13f, ce.y + r * 0.45f, r * 0.05f, r * 0.05f, p)
        true
    }
    decal(
        EffectType.PLAY_ICON, "Play icon", "A see-through play button over the element, pulsing.",
        listOf(size("Icon size", 0.4f), speed("Pulses", 0, 4, 1), lineW(), lineSoft()), "Center", listOf(col("color", "Icon", 0xFFFFFFFF), col("disc", "Disc", 0x66000000)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r = rad * (0.15f + p("size") * 0.3f) * (if (sp == 0) 1f else 0.95f + 0.08f * pulse())
        fill(p, col("disc")); c.drawCircle(ce.x, ce.y, r, p)
        stroke(p, fade(col("color"), 0.9f), r * 0.06f); c.drawCircle(ce.x, ce.y, r, p)
        fill(p, fade(col("color"), 0.9f)); c.drawPath(dcPoly(Path(), ce.x - r * 0.3f, ce.y - r * 0.45f, ce.x + r * 0.5f, ce.y, ce.x - r * 0.3f, ce.y + r * 0.45f), p)
        true
    }
    decal(
        EffectType.EQUALIZER_BARS, "Equalizer", "Music equalizer bars bouncing to the beat.",
        listOf(size("Size", 0.4f), n("count", "Bars", 3, 16, 7, TrackHint.PLAIN), speed("Beats", 1, 16, 4), seed(), n("segments", "Segments", 2, 16, 6, TrackHint.PLAIN), ch("grow", "Grows", 0, "Up", "Down", "Both ways"), times("tall", "Height")), "Bars base",
        listOf(col("a", "Low", 0xFF3DDC5A), col("b", "High", 0xFFFF3B30)),
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val nb = i("count"); val wd = rad * (0.6f + p("size") * 0.8f); val bw = wd / nb; val hh = wd * 0.4f * p("tall"); val segs = i("segments"); val grow = i("grow")
        for (k in 0 until nb) {
            val lv = 0.2f + 0.8f * (0.5f + 0.5f * osc(sp + k % 3, hash(k, 1))) * (0.6f + 0.4f * hash(k, 2))
            val x = an.x - wd / 2f + k * bw
            for (j in 0 until (lv * segs).toInt().coerceAtLeast(1)) {
                fill(p, mix(col("a"), col("b"), j / (segs - 1f)))
                val y0 = an.y - hh * (j + 1) / segs + hh * 0.02f; val y1 = an.y - hh * j / segs
                if (grow != 1) c.drawRect(x + bw * 0.1f, y0, x + bw * 0.9f, y1, p)
                if (grow != 0) c.drawRect(x + bw * 0.1f, 2f * an.y - y1, x + bw * 0.9f, 2f * an.y - y0, p)
            }
        }
        true
    }
    decal(
        EffectType.WIFI_BARS, "Wi-Fi signal", "A Wi-Fi icon whose arcs light up one after another.",
        listOf(size("Icon size", 0.4f), speed("Scans", 0, 8, 2), ch("kind", "Icon", 0, "Wi-Fi arcs", "Signal bars"), lineW(), lineSoft()), "Icon center", listOf(col("color", "Signal", 0xFF2E7DFF), col("off", "Unlit", 0x553A3A44)), lean = 0.88f to 0.1f,
    ) { c, p ->
        val an = anchorAt(0.88f, 0.1f); val s = rad * (0.1f + p("size") * 0.2f); val q = if (sp == 0) 1f else fr(sp * t)
        val lit = if (sp == 0) 4 else (q * 5f).toInt()
        if (i("kind") == 1) {
            // four bars, one more lit at each step
            for (k in 0 until 4) { fill(p, if (lit > k) col("color") else col("off")); val x = an.x + (k - 1.5f) * s * 0.42f; c.drawRoundRect(x - s * 0.15f, an.y + s * (0.15f - 0.25f * k), x + s * 0.15f, an.y + s * 0.5f, s * 0.05f, s * 0.05f, p) }
            return@decal true
        }
        fill(p, if (lit >= 1) col("color") else col("off")); c.drawCircle(an.x, an.y + s * 0.4f, s * 0.12f, p)
        for (k in 1..3) {
            stroke(p, if (lit > k) col("color") else col("off"), s * 0.13f)
            val r = s * 0.3f * k + s * 0.15f; c.drawArc(RectF(an.x - r, an.y + s * 0.4f - r, an.x + r, an.y + s * 0.4f + r), 225f, 90f, false, p)
        }
        true
    }
    decal(
        EffectType.TYPING_CURSOR, "Typing text", "Your text typed out letter by letter with a blinking cursor.",
        listOf(size("Text size", 0.4f), speed("Types / loop", 1, 4, 1), ch("cursor", "Cursor", 0, "Line", "Block", "Underline", "None"), n("blinks", "Blinks per text", 0, 16, 8), b("back", "Deletes it again", false)), "Text center",
        listOf(col("color", "Text", 0xFF3DDC5A), col("box", "Box", 0xCC101014)), text = "hello world", lean = 0.5f to 1.08f,
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val full = m.text; val q = fr(sp * t)
        val ts = dcFit(p, full.ifEmpty { " " }, bounds.width() * 0.9f, rad * (0.08f + p("size") * 0.12f))
        val shown = full.take((full.length * (if (i("back") == 1 && q > 0.75f) 1f - (q - 0.75f) / 0.25f else min(1f, q / 0.6f))).toInt())
        p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.MONOSPACE
        val fw = p.measureText(full.ifEmpty { " " }); val sw = p.measureText(shown); val x0 = an.x - fw / 2f
        fill(p, col("box")); c.drawRoundRect(x0 - ts * 0.4f, an.y - ts * 0.8f, x0 + fw + ts * 0.8f, an.y + ts * 0.6f, ts * 0.2f, ts * 0.2f, p)
        p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.MONOSPACE; p.color = col("color")
        c.drawText(shown, x0, an.y + ts * 0.3f, p)
        val cur = i("cursor")
        if (cur < 3 && fr(q * i("blinks").toFloat()) < 0.5f) {
            fill(p, col("color")); val cx0 = x0 + sw + ts * 0.05f
            when (cur) {
                0 -> c.drawRect(x0 + sw + ts * 0.05f, an.y - ts * 0.55f, x0 + sw + ts * 0.15f, an.y + ts * 0.4f, p)
                1 -> c.drawRect(cx0, an.y - ts * 0.55f, cx0 + ts * 0.55f, an.y + ts * 0.4f, p)
                else -> c.drawRect(cx0, an.y + ts * 0.34f, cx0 + ts * 0.55f, an.y + ts * 0.44f, p)
            }
        }
        true
    }
    decal(
        EffectType.COUNTDOWN, "Countdown", "3… 2… 1… GO! counting down in a circle.",
        listOf(size("Size", 0.4f), n("count", "Start at", 1, 9, 3, TrackHint.PLAIN), speed("Countdowns / loop", 1, 4, 1), lineW(), lineSoft()), "Center",
        listOf(col("color", "Circle", 0xFFFF7A1A), col("go", "Go circle", 0xFF2ECC71)), text = "GO!",
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val r = rad * (0.1f + p("size") * 0.22f); val nn = i("count"); val q = fr(sp * t)
        val st = (q * (nn + 1)).toInt().coerceAtMost(nn); val ph = fr(q * (nn + 1))
        val label = if (st < nn) (nn - st).toString() else m.text.ifEmpty { "GO!" }
        val sc = 1f + 0.4f * (1f - ph) * (1f - ph) * (1f - ph)
        fill(p, if (st < nn) col("color") else col("go")); c.drawCircle(an.x, an.y, r, p)
        stroke(p, -1, r * 0.08f); c.drawArc(RectF(an.x - r * 0.85f, an.y - r * 0.85f, an.x + r * 0.85f, an.y + r * 0.85f), -90f, 360f * (1f - ph), false, p)
        text(c, p, label, an.x, an.y, dcFit(p, label, r * 1.3f, r * 0.9f) * sc, -1, DC_BLACK)
        true
    }
    decal(
        EffectType.ROBOT_CHECK, "Not a robot", "An \"I'm not a robot\" checkbox getting ticked.",
        listOf(size("Box size", 0.4f), speed("Checks / loop", 0, 4, 1), b("spin", "Loading circle first", false), lineW(), lineSoft()), "Box center",
        listOf(col("color", "Check", 0xFF2ECC71), col("box", "Box", 0xFFF9F9F9), col("ink", "Text", 0xFF333333)), text = "I'm not a robot", lean = 0.5f to 1.08f,
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val s = rad * (0.12f + p("size") * 0.2f); val q = if (sp == 0) 1f else fr(sp * t)
        val txt = m.text.ifEmpty { " " }; val ts = s * 0.35f; val tw = dcTextW(p, txt, ts)
        val r = RectF(an.x - tw / 2f - s * 0.9f, an.y - s * 0.5f, an.x + tw / 2f + s * 0.4f, an.y + s * 0.5f)
        fill(p, col("box")); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        stroke(p, 0xFFD3D3D3.toInt(), s * 0.03f); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        val bx = r.left + s * 0.5f
        stroke(p, 0xFFC1C1C1.toInt(), s * 0.05f); c.drawRect(bx - s * 0.22f, an.y - s * 0.22f, bx + s * 0.22f, an.y + s * 0.22f, p)
        if (i("spin") == 1 && sp != 0 && q > 0.02f && q < 0.3f) {
            stroke(p, col("color"), s * 0.07f); c.drawArc(RectF(bx - s * 0.32f, an.y - s * 0.32f, bx + s * 0.32f, an.y + s * 0.32f), 360f * q * 6f, 250f, false, p)
        }
        val ck = Path(); ck.moveTo(bx - s * 0.18f, an.y); ck.lineTo(bx - s * 0.03f, an.y + s * 0.16f); ck.lineTo(bx + s * 0.25f, an.y - s * 0.22f)
        stroke(p, col("color"), s * 0.09f); dcPartial(c, p, ck, if (sp == 0) 1f else cl((q - 0.3f) / 0.15f) * (1f - sm(0.92f, 1f, q)))
        text(c, p, txt, bx + s * 0.4f + tw / 2f, an.y, ts, col("ink"), bold = false)
        true
    }
    decal(
        EffectType.DOWNLOAD_ICON, "Download", "A download arrow bouncing into a tray.",
        listOf(size("Icon size", 0.4f), speed("Bounces", 0, 8, 2), ch("way", "Arrow", 0, "Down (download)", "Up (upload)"), lineW(), lineSoft()), "Icon center", listOf(col("color", "Icon", 0xFF2E7DFF), col("back", "Backing", 0xEEFFFFFF)), lean = 0.88f to 0.15f,
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val s = rad * (0.1f + p("size") * 0.2f); val dy = if (sp == 0) 0f else s * 0.2f * abs(sin(PIF * sp * t))
        fill(p, col("back")); c.drawCircle(an.x, an.y, s * 1.1f, p)
        stroke(p, col("color"), s * 0.15f)
        c.drawLine(an.x - s * 0.55f, an.y + s * 0.3f, an.x - s * 0.55f, an.y + s * 0.55f, p); c.drawLine(an.x - s * 0.55f, an.y + s * 0.55f, an.x + s * 0.55f, an.y + s * 0.55f, p)
        c.drawLine(an.x + s * 0.55f, an.y + s * 0.55f, an.x + s * 0.55f, an.y + s * 0.3f, p)
        c.save(); if (i("way") == 1) c.scale(1f, -1f, an.x, an.y - s * 0.15f)
        c.drawLine(an.x, an.y - s * 0.6f + dy, an.x, an.y + s * 0.2f + dy, p)
        c.drawLine(an.x - s * 0.3f, an.y - s * 0.1f + dy, an.x, an.y + s * 0.2f + dy, p); c.drawLine(an.x + s * 0.3f, an.y - s * 0.1f + dy, an.x, an.y + s * 0.2f + dy, p)
        c.restore()
        true
    }
    decal(
        EffectType.LIKE_COUNTER, "Like counter", "A heart button and a like count going up, the heart popping each time.",
        listOf(size("Size", 0.4f), n("count", "Likes", 1, 99, 12, TrackHint.PLAIN), speed("Counts / loop", 1, 4, 1), n("from", "Counts from", 0, 98, 0, TrackHint.PLAIN), ch("icon", "Icon", 0, "Heart", "Star", "Diamond")), "Counter center",
        listOf(col("color", "Heart", 0xFFFF2D55), col("ink", "Number", 0xFF1A1A1A), col("back", "Backing", 0xEEFFFFFF)), lean = 0.85f to 1.05f,
    ) { c, p ->
        val an = anchorAt(0.85f, 1.05f); val s = rad * (0.08f + p("size") * 0.15f); val q = fr(sp * t); val n0 = i("from"); val nl = max(1, i("count") - n0)
        val k = (q * nl).toInt().coerceIn(0, nl - 1) + 1; val ph = fr(q * nl); val pop = 1f + 0.3f * (1f - ph) * (1f - ph)
        fill(p, col("back")); c.drawRoundRect(an.x - s * 1.4f, an.y - s * 0.7f, an.x + s * 1.6f, an.y + s * 0.7f, s * 0.7f, s * 0.7f, p)
        val path = Path(); if (i("icon") == 0) heart(path, an.x - s * 0.6f, an.y - s * 0.05f, s * 0.45f * pop) else dcMark(path, if (i("icon") == 1) 1 else 4, an.x - s * 0.6f, an.y, s * 0.5f * pop); fill(p, col("color")); c.drawPath(path, p)
        text(c, p, (n0 + k).toString(), an.x + s * 0.6f, an.y, s * 0.75f, col("ink"))
        true
    }
    decal(
        EffectType.SUBSCRIBE_BUTTON, "Subscribe button", "A red subscribe button that gets clicked and turns gray.",
        listOf(size("Button size", 0.4f), speed("Clicks / loop", 1, 4, 1), f("round", "Round corners", 0f, 0.9f, 0.3f, TrackHint.WIDTH), b("hand", "Mouse pointer", false)), "Button center",
        listOf(col("color", "Button", 0xFFE62117), col("ink", "Text", 0xFFFFFFFF), col("done", "Clicked button", 0xFFDADADA)), text = "SUBSCRIBE", lean = 0.5f to 1.08f,
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val s = rad * (0.15f + p("size") * 0.25f); val q = fr(sp * t); val done = q in 0.45f..0.92f
        val press = if (q in 0.4f..0.47f) 0.92f else 1f
        val txt = if (done) "SUBSCRIBED ✓" else m.text.ifEmpty { " " }; val ts = s * 0.32f; val tw = dcTextW(p, txt, ts)
        dcScaled(c, press, press, an.x, an.y) {
            val r = RectF(an.x - tw / 2f - ts * 0.8f, an.y - ts * 0.9f, an.x + tw / 2f + ts * 0.8f, an.y + ts * 0.9f)
            fill(p, if (done) col("done") else col("color")); c.drawRoundRect(r, ts * p("round"), ts * p("round"), p)
            text(c, p, txt, an.x, an.y, ts, if (done) 0xFF555555.toInt() else col("ink"))
        }
        if (i("hand") == 1) {
            // comes in, clicks, goes again
            val away = 1f - sm(0.1f, 0.38f, q) * (1f - sm(0.6f, 0.9f, q)); val hx = an.x + ts * (0.6f + 4f * away); val hy = an.y + ts * (0.2f + 3f * away); val h1 = ts * 1.1f * press
            dcShape(c, p, dcPoly(Path(), hx, hy, hx, hy + h1, hx + h1 * 0.24f, hy + h1 * 0.78f, hx + h1 * 0.4f, hy + h1 * 1.12f, hx + h1 * 0.55f, hy + h1 * 1.04f, hx + h1 * 0.4f, hy + h1 * 0.72f, hx + h1 * 0.72f, hy + h1 * 0.7f), -1, ts * 0.08f, DC_BLACK)
        }
        true
    }
    decal(
        EffectType.FORCE_FIELD, "Force field", "A hexagon shield bubble around the element, rippling when hit.",
        listOf(size("Field size", 0.5f), speed("Hits / loop", 0, 4, 1), times("cell", "Hexagon size"), n("waves", "Ripples", 1, 4, 1, TrackHint.PLAIN), lineW(), lineSoft()), "Center", listOf(col("color", "Field", 0xFF4FC3FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r = rad * (0.85f + p("size") * 0.4f); val cc = col("color")
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(ce.x, ce.y, r, intArrayOf(fade(cc, 0f), fade(cc, 0.08f), fade(cc, 0.45f)), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(ce.x, ce.y, r, p); p.shader = null
        val clip = Path(); clip.addCircle(ce.x, ce.y, r, Path.Direction.CW)
        c.save(); c.clipPath(clip); stroke(p, fade(cc, 0.25f), u * 0.002f)
        val hs = r * 0.18f * p("cell"); val nj = kotlin.math.ceil(7f / p("cell")).toInt(); val hx = Path()
        var j = -nj; while (j <= nj) { var k = -nj; while (k <= nj) {
            val x = ce.x + k * hs * 1.5f; val y = ce.y + j * hs * 1.732f + (if (k % 2 != 0) hs * 0.866f else 0f)
            val v = FloatArray(12); for (e in 0 until 6) { val a = TAU * e / 6f; v[e * 2] = x + cos(a) * hs; v[e * 2 + 1] = y + sin(a) * hs }
            c.drawPath(dcPoly(hx, *v), p); k++ }; j++ }
        c.restore()
        if (sp != 0) for (w in 0 until i("waves")) { val q = fr(sp * t + w / i("waves").toFloat()); stroke(p, fade(-1, (1f - q) * 0.8f), u * 0.006f); c.drawCircle(ce.x, ce.y, r * (0.2f + 0.8f * q), p) }
        stroke(p, fade(cc, 0.8f), u * 0.004f); c.drawCircle(ce.x, ce.y, r, p)
        true
    }
    decal(
        EffectType.KEY_PICKUP, "Golden key", "A golden key floating and spinning, ready to be picked up.",
        listOf(size("Key size", 0.4f), speed("Spins", 0, 4, 1), ch("head", "Handle", 0, "Ring", "Heart", "Clover"), ang("angle", "Angle", -45f), lineW(), lineSoft()), "Key center", listOf(col("color", "Key", 0xFFFFC21A), col("glint", "Glint", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.25f); val s = rad * (0.1f + p("size") * 0.2f); val y = an.y + dcWob(s * 0.15f)
        val sx = if (sp == 0) 1f else max(0.1f, abs(cos(TAU * sp * t))); val cc = col("color")
        dcScaled(c, sx, 1f, an.x, y) {
            dcTurned(c, p("angle"), an.x, y) {
                stroke(p, cc, s * 0.18f)
                when (i("head")) {
                    0 -> c.drawCircle(an.x - s * 0.6f, y, s * 0.3f, p)
                    1 -> { val h = Path(); dcTurned(c, -90f, an.x - s * 0.6f, y) { heart(h, an.x - s * 0.6f, y, s * 0.36f); c.drawPath(h, p) } }
                    else -> for (k in 0 until 3) { val a = PIF * (0.5f + 0.5f * k); c.drawCircle(an.x - s * 0.55f + cos(a) * s * 0.22f, y + sin(a) * s * 0.22f, s * 0.17f, p) }
                }
                c.drawLine(an.x - s * 0.3f, y, an.x + s * 0.8f, y, p); c.drawLine(an.x + s * 0.55f, y, an.x + s * 0.55f, y + s * 0.25f, p); c.drawLine(an.x + s * 0.8f, y, an.x + s * 0.8f, y + s * 0.3f, p)
            }
        }
        val gl = if (sp == 0) 0f else dcBump(fr(sp * 2 * t), 0f, 0.3f)
        if (gl > 0f) { val st = Path(); star(st, an.x - s * 0.3f, y - s * 0.4f, s * 0.35f * gl, 4, 0.2f); fill(p, fade(col("glint"), gl)); c.drawPath(st, p) }
        true
    }
    decal(
        EffectType.STAR_COLLECT, "Star collect", "A star shooting up out of the element into the corner with a +1.",
        listOf(size("Star size", 0.4f), speed("Stars / loop", 1, 4, 1), ch("corner", "Flies to", 0, "Top right", "Top left", "Bottom right", "Bottom left")), "Where it starts", listOf(col("color", "Star", 0xFFFFD21A)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.4f); val corner = i("corner"); val tgx = if (corner % 2 == 1) frame.left + frame.width() * 0.1f else frame.right - frame.width() * 0.1f
        val tgy = if (corner >= 2) frame.bottom - frame.height() * 0.18f else frame.top + frame.height() * 0.1f
        val q = fr(sp * t); val k = sm(0f, 0.7f, q); val s = rad * (0.08f + p("size") * 0.15f) * (1f - 0.5f * k) * dcPop(q, 0.1f)
        val x = lerp(src.x, tgx, k); val y = lerp(src.y, tgy, k) - sin(PIF * k) * rad * 0.4f
        val path = Path(); star(path, x, y, s, 5, 0.48f, TAU * q); dcShape(c, p, path, col("color"), s * 0.1f, -1)
        if (q > 0.7f) text(c, p, "+1", tgx, tgy + rad * 0.12f, rad * 0.12f, fade(col("color"), 1f - sm(0.85f, 1f, q)), fade(DC_BLACK, 1f - sm(0.85f, 1f, q)))
        true
    }
}

// ---- doodles & marks -----------------------------------------------------------------------------

private fun GenReg.doodleDecals5() {
    decal(
        EffectType.DOODLE_HEARTS, "Doodle hearts", "Hand-drawn heart outlines scribbled around the element.",
        listOf(n("count", "Hearts", 2, 12, 5, TrackHint.PLAIN), size("Size", 0.4f), b("boil", "Hand-drawn wiggle", true), seed(), times("spread", "Distance", 2f), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ink", 0xFFFF3D6E)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val bl = if (i("boil") == 1) step(8) else 0; val s0 = u * (0.02f + p("size") * 0.035f); val path = Path()
        stroke(p, col("color"), u * 0.005f)
        for (k in 0 until i("count")) {
            val a = TAU * hash(k, 1); val x = ce.x + cos(a) * bounds.width() * (0.55f + 0.15f * hash(k, 2)) * p("spread"); val y = ce.y + sin(a) * bounds.height() * (0.55f + 0.15f * hash(k, 3)) * p("spread")
            dcTurned(c, (hash(k, 4) - 0.5f) * 40f + (hash(k, bl, 5) - 0.5f) * 10f, x, y) { heart(path, x, y, s0 * (0.7f + 0.6f * hash(k, 6))); c.drawPath(path, p) }
        }
        true
    }
    decal(
        EffectType.SQUIGGLES, "Squiggles", "Playful squiggly doodle lines around the element.",
        listOf(n("count", "Squiggles", 2, 12, 6, TrackHint.PLAIN), b("boil", "Hand-drawn wiggle", true), seed(), times("item", "Length"), n("waves", "Zigzags", 2, 8, 4, TrackHint.PLAIN), times("spread", "Distance", 2f), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ink", 0xFF7B4DFF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val bl = if (i("boil") == 1) step(8) else 0; val path = Path()
        for (k in 0 until i("count")) {
            val a = TAU * hash(k, 1); val x = ce.x + cos(a) * bounds.width() * 0.6f * p("spread"); val y = ce.y + sin(a) * bounds.height() * 0.6f * p("spread"); val s = u * 0.04f * p("item"); val np = i("waves") * 2
            path.reset(); path.moveTo(x - s, y)
            for (j in 1..np) path.lineTo(x - s + 2f * s * j / np, y + s * 0.25f * (if (j % 2 == 0) 1f else -1f) + (hash(k, j, bl) - 0.5f) * s * 0.1f)
            stroke(p, fromHsv(fr(hsv(col("color"), FloatArray(3))[0] + hash(k, 2) * 0.3f), 0.7f, 1f), u * 0.005f)
            dcTurned(c, Math.toDegrees(a.toDouble()).toFloat() + 90f, x, y) { c.drawPath(path, p) }
        }
        true
    }
    decal(
        EffectType.DOODLE_SPIRAL, "Doodle spiral", "A hand-drawn spiral beside the head, turning.",
        listOf(size("Spiral size", 0.4f), speed("Turns", -4, 4, 1), f("coils", "Coils", 1f, 6f, 3f, TrackHint.PLAIN), ch("wind", "Winding", 0, "One way", "Mirrored"), lineW(), lineSoft()), "Spiral center", listOf(col("color", "Ink", 0xFF1A1A1A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.15f); val r = rad * (0.08f + p("size") * 0.15f); val path = Path()
        val mirrored = i("wind") == 1
        dcSpiral(path, an.x, an.y, r, p("coils"), if (mirrored) TAU * sp * t else -TAU * sp * t); stroke(p, col("color"), u * 0.005f)
        dcScaled(c, if (mirrored) -1f else 1f, 1f, an.x, an.y) { c.drawPath(path, p) }
        true
    }
    decal(
        EffectType.DOODLE_FLOWERS, "Doodle flowers", "Simple hand-drawn flowers scribbled around the element.",
        listOf(n("count", "Flowers", 2, 10, 5, TrackHint.PLAIN), n("petals", "Petals", 3, 10, 6, TrackHint.PLAIN), size("Size", 0.4f), b("boil", "Hand-drawn wiggle", true), seed(), times("spread", "Distance", 2f), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ink", 0xFF2E9E5B)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val bl = if (i("boil") == 1) step(8) else 0; val s0 = u * (0.02f + p("size") * 0.035f)
        stroke(p, col("color"), u * 0.004f)
        for (k in 0 until i("count")) {
            val a = TAU * hash(k, 1); val x = ce.x + cos(a) * bounds.width() * 0.6f * p("spread"); val y = ce.y + sin(a) * bounds.height() * 0.6f * p("spread")
            val s = s0 * (0.7f + 0.5f * hash(k, 2)); val tw = (hash(k, bl, 3) - 0.5f) * 0.3f
            c.drawCircle(x, y, s * 0.3f, p)
            val np = i("petals"); for (j in 0 until np) { val b0 = TAU * j / np + tw; c.drawCircle(x + cos(b0) * s * 0.7f, y + sin(b0) * s * 0.7f, s * 0.38f, p) }
        }
        true
    }
    decal(
        EffectType.DOODLE_SUN, "Doodle sun", "A hand-drawn smiling sun in the corner with turning rays.",
        listOf(size("Sun size", 0.4f), speed("Turns", -4, 4, 1), b("face", "Face", true), times("tail", "Ray length"), lineW(), lineSoft()), "Sun center", listOf(col("color", "Ink", 0xFFFFB300)),
    ) { c, p ->
        val an = anchorAt(0.1f, 0.1f); val r = rad * (0.08f + p("size") * 0.15f); val cc = col("color")
        stroke(p, cc, u * 0.005f); c.drawCircle(an.x, an.y, r, p)
        val rl = p("tail"); for (k in 0 until 10) { val a = TAU * (k / 10f + sp * t / 10f); c.drawLine(an.x + cos(a) * r * 1.3f, an.y + sin(a) * r * 1.3f, an.x + cos(a) * r * (1.3f + (if (k % 2 == 0) 0.6f else 0.3f) * rl), an.y + sin(a) * r * (1.3f + (if (k % 2 == 0) 0.6f else 0.3f) * rl), p) }
        if (i("face") == 1) {
        fill(p, cc); c.drawCircle(an.x - r * 0.35f, an.y - r * 0.15f, r * 0.1f, p); c.drawCircle(an.x + r * 0.35f, an.y - r * 0.15f, r * 0.1f, p)
        stroke(p, cc, u * 0.005f); c.drawArc(RectF(an.x - r * 0.45f, an.y - r * 0.3f, an.x + r * 0.45f, an.y + r * 0.5f), 20f, 140f, false, p)
        }
        true
    }
    decal(
        EffectType.DOODLE_BOLT, "Doodle bolts", "Hand-drawn lightning bolts on both sides of the element: shocked!",
        listOf(size("Bolt size", 0.4f), b("boil", "Hand-drawn wiggle", true), speed("Flashes", 0, 8, 2), times("dist", "Distance", 2f), ang("tilt", "Lean", 0f)), "Center",
        listOf(col("color", "Ink", 0xFFFFC400)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.3f); val s = rad * (0.15f + p("size") * 0.25f); val bl = if (i("boil") == 1) step(8) else 0
        val a = if (sp == 0) 1f else 0.5f + 0.5f * pulse(sp * 2)
        val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = ce.x + side * bounds.width() * 0.6f * p("dist"); val j = (hash(ix, bl, 1) - 0.5f) * s * 0.06f
            dcPoly(path, x - s * 0.1f + j, ce.y - s * 0.6f, x + s * 0.3f, ce.y - s * 0.6f, x + s * 0.05f, ce.y - s * 0.1f, x + s * 0.3f, ce.y - s * 0.1f + j, x - s * 0.2f, ce.y + s * 0.6f, x, ce.y + s * 0.05f, x - s * 0.25f, ce.y + s * 0.05f)
            dcTurned(c, side * p("tilt"), x, ce.y) { dcShape(c, p, path, fade(col("color"), a), u * 0.005f, fade(DC_BLACK, a)) }
        }
        true
    }
    decal(
        EffectType.HIGHLIGHTER, "Highlighter", "A see-through marker swipe drawn across the element.",
        listOf(f("height", "Where", 0f, 1f, 0.5f, TrackHint.HEIGHT), size("Thickness", 0.4f), speed("Swipes / loop", 0, 4, 1), ang("angle", "Angle", 0f)), null,
        listOf(col("color", "Marker", 0xFFFFF15A)),
    ) { c, p ->
        val y = bounds.top + bounds.height() * p("height"); val th = rad * (0.15f + p("size") * 0.35f); val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.3f)
        val x0 = bounds.left - bounds.width() * 0.05f; val x1 = x0 + (bounds.width() * 1.1f) * q
        p.reset(); p.isAntiAlias = true; p.color = fade(col("color"), 0.45f); p.style = Paint.Style.STROKE; p.strokeWidth = th; p.strokeCap = Paint.Cap.SQUARE
        if (x1 > x0) dcTurned(c, p("angle"), bounds.centerX(), y) { c.drawLine(x0, y, x1, y - th * 0.15f * q, p) }
        true
    }
    decal(
        EffectType.CROSS_OUT, "Crossed out", "Scribbled lines striking through the element.",
        listOf(n("count", "Lines", 1, 4, 2, TrackHint.PLAIN), speed("Strikes / loop", 0, 4, 1), ang("angle", "Angle", 0f), lineW(), lineSoft()), null, listOf(col("color", "Ink", 0xFFE0242B)),
    ) { c, p ->
        val nl = i("count"); val q = if (sp == 0) 1f else fr(sp * t)
        stroke(p, col("color"), u * 0.012f)
        c.rotate(p("angle"), bounds.centerX(), bounds.centerY())
        for (k in 0 until nl) {
            val y0 = bounds.top + bounds.height() * (0.3f + 0.4f * (k + 0.5f) / nl); val path = Path()
            path.moveTo(bounds.left - u * 0.02f, y0 + u * 0.02f); path.quadTo(bounds.centerX(), y0 - u * 0.03f * (if (k % 2 == 0) 1f else -1f), bounds.right + u * 0.02f, y0 - u * 0.02f)
            dcPartial(c, p, path, if (sp == 0) 1f else cl((q - k * 0.12f) / 0.15f))
        }
        c.rotate(-p("angle"), bounds.centerX(), bounds.centerY())
        true
    }
    decal(
        EffectType.EXCLAIM_MARKS, "Exclamation marks", "Doodled !! marks popping out beside the head.",
        listOf(size("Size", 0.4f), speed("Pops / loop", 0, 6, 2), n("count", "Marks", 1, 5, 2, TrackHint.PLAIN), ch("mark", "Mark", 0, "!", "?"), lineW(), lineSoft()), "Head top", listOf(col("color", "Ink", 0xFFE0242B)),
    ) { c, p ->
        val hd = anchorAt(0.85f, 0.05f); val s = rad * (0.08f + p("size") * 0.15f); val q = if (sp == 0) 0.5f else fr(sp * t); val sc = dcPop(q, 0.2f)
        stroke(p, col("color"), s * 0.2f)
        val qm = i("mark") == 1
        for (k in 0 until i("count")) {
            val x = hd.x + k * s * 0.6f; val tilt = 10f + k * 12f
            dcTurned(c, tilt, x, hd.y) { dcScaled(c, sc, sc, x, hd.y) {
                if (qm) {
                    val hook = Path(); hook.addArc(RectF(x - s * 0.25f, hd.y - s * 1.2f, x + s * 0.25f, hd.y - s * 0.7f), 180f, 270f); hook.lineTo(x, hd.y - s * 0.4f); c.drawPath(hook, p)
                } else c.drawLine(x, hd.y - s * 1.2f, x, hd.y - s * 0.4f, p)
                c.drawPoint(x, hd.y - s * 0.05f, p)
            } }
        }
        true
    }
    decal(
        EffectType.CUT_LINE, "Cut here", "A dashed cut-out line around the element with scissors snipping along it.",
        listOf(size("Line size", 0.3f), speed("Laps", -4, 4, 1), ch("shape", "Shape", 0, "Oval", "Rectangle"), times("dash", "Dash length"), lineW(), lineSoft()), "Center", listOf(col("color", "Line", 0xFF1A1A1A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.52f + p("size") * 0.2f); val ry = bounds.height() * (0.52f + p("size") * 0.2f)
        val path = Path(); val box = RectF(ce.x - rx, ce.y - ry, ce.x + rx, ce.y + ry)
        if (i("shape") == 1) path.addRect(box, Path.Direction.CW) else path.addOval(box, Path.Direction.CW)
        stroke(p, col("color"), u * 0.004f); p.pathEffect = DashPathEffect(floatArrayOf(u * 0.02f * p("dash"), u * 0.012f * p("dash")), 0f); c.drawPath(path, p); p.pathEffect = null
        val pm = PathMeasure(path, false); val pos = FloatArray(2); val tan = FloatArray(2); pm.getPosTan(pm.length * fr(sp * t), pos, tan)
        val deg = Math.toDegrees(kotlin.math.atan2(tan[1], tan[0]).toDouble()).toFloat() + (if (sp < 0) 180f else 0f); val s = u * 0.03f; val op = if (sp == 0) 0.4f else 0.15f + 0.25f * abs(osc(sp * 12))
        dcTurned(c, deg, pos[0], pos[1]) {
            stroke(p, col("color"), s * 0.12f)
            for (side in DC_SIDES) { c.drawLine(pos[0] - s, pos[1] + side * s * 0.4f, pos[0] + s * 0.3f, pos[1] - side * op * s * 0.5f, p); c.drawCircle(pos[0] - s * 1.2f, pos[1] + side * s * 0.45f, s * 0.25f, p) }
        }
        true
    }
    decal(
        EffectType.TALLY_MARKS, "Tally marks", "Chalky tally marks counting up, five at a time.",
        listOf(size("Size", 0.4f), n("count", "Count to", 1, 20, 7, TrackHint.PLAIN), speed("Counts / loop", 1, 4, 1), f("lean", "Slant", -0.4f, 0.4f, 0.03f, TrackHint.ANGLE), f("gap", "Space between", 0.6f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), lineW(), lineSoft()), "Marks start",
        listOf(col("color", "Ink", 0xFF1A1A1A), col("cross", "Every fifth (see-through = same)", 0x00E0242B)), lean = 0.05f to 1.08f,
    ) { c, p ->
        val an = anchorAt(0.05f, 1.08f); val s = rad * (0.08f + p("size") * 0.12f); val nn = i("count"); val shown = (nn * min(1f, fr(sp * t) / 0.7f)).toInt()
        stroke(p, col("color"), s * 0.08f); val gp = p("gap"); val c5 = if (A(col("cross")) > 0) col("cross") else col("color")
        for (k in 0 until shown) {
            val grp = k / 5; val inG = k % 5; val gx = an.x + grp * s * 1.4f * gp
            p.color = if (inG < 4) col("color") else c5
            if (inG < 4) c.drawLine(gx + inG * s * 0.22f * gp, an.y - s * 0.5f, gx + inG * s * 0.22f * gp + s * p("lean"), an.y + s * 0.5f, p)
            else c.drawLine(gx - s * 0.12f, an.y + s * 0.3f, gx + s * 0.8f * gp, an.y - s * 0.3f, p)
        }
        true
    }
    decal(
        EffectType.PAINT_SPLAT, "Paint splat", "A splat of paint with drops, splashed onto the element.",
        listOf(size("Splat size", 0.4f), speed("Splats / loop", 0, 4, 1), seed(), n("points", "Spikes", 4, 20, 9, TrackHint.PLAIN), n("drops", "Drops", 0, 24, 6, TrackHint.PLAIN), times("fling", "Drop distance", 2f)), "Splat center", listOf(col("color", "Paint", 0xFF22B8CF)),
    ) { c, p ->
        val an = anchorAt(0.7f, 0.6f); val s = rad * (0.15f + p("size") * 0.3f); val q = if (sp == 0) 0.5f else fr(sp * t)
        val sc = dcPop(q, 0.1f); val a = if (sp == 0) 1f else 1f - sm(0.88f, 1f, q); val cc = fade(col("color"), a)
        dcScaled(c, sc, sc, an.x, an.y) {
            val path = Path(); val np = i("points") * 2
            for (k in 0 until np) {
                val ang = TAU * k / np; val rr = s * (if (k % 2 == 0) 0.55f + 0.45f * hash(k, 1) else 0.5f)
                val x = an.x + cos(ang) * rr; val y = an.y + sin(ang) * rr
                if (k == 0) path.moveTo(x, y) else path.quadTo(an.x + cos(ang - TAU / np / 2f) * s * 0.7f, an.y + sin(ang - TAU / np / 2f) * s * 0.7f, x, y)
            }
            path.close(); fill(p, cc); c.drawPath(path, p)
            for (k in 0 until i("drops")) { val ang = TAU * hash(k, 2); val d = s * (1.1f + 0.4f * hash(k, 3)) * p("fling"); c.drawCircle(an.x + cos(ang) * d, an.y + sin(ang) * d, s * (0.05f + 0.07f * hash(k, 4)), p) }
        }
        true
    }
    decal(
        EffectType.X_MARKS_SPOT, "X marks the spot", "A dashed treasure-map trail ending in a red X under the element.",
        listOf(size("Trail length", 0.5f), speed("Draws / loop", 0, 4, 1), ch("mark", "Mark", 0, "X", "Flag", "Star", "Ring"), times("big", "Mark size", 4f), b("mirror", "Comes from the right", false), lineW(), lineSoft()), "The spot",
        listOf(col("color", "Trail", 0xFF5A3A1A), col("x", "X", 0xFFE0242B)),
    ) { c, p ->
        val an = anchorAt(0.6f, 1.02f); val ln = bounds.width() * (0.3f + p("size") * 0.4f); val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.5f)
        val path = Path(); path.moveTo(an.x - ln, an.y - ln * 0.1f); path.cubicTo(an.x - ln * 0.6f, an.y + ln * 0.25f, an.x - ln * 0.4f, an.y - ln * 0.25f, an.x - ln * 0.08f, an.y)
        c.save(); if (i("mirror") == 1) c.scale(-1f, 1f, an.x, an.y)
        stroke(p, col("color"), u * 0.005f); p.pathEffect = DashPathEffect(floatArrayOf(u * 0.015f, u * 0.012f), 0f); dcPartial(c, p, path, q); p.pathEffect = null; c.restore()
        if (q >= 1f) { val s = u * 0.025f * p("big"); stroke(p, col("x"), u * 0.01f * p("big"))
            when (i("mark")) {
                0 -> { c.drawLine(an.x - s, an.y - s, an.x + s, an.y + s, p); c.drawLine(an.x - s, an.y + s, an.x + s, an.y - s, p) }
                1 -> { stroke(p, dcInk(col("color"), 0.2f), s * 0.2f); c.drawLine(an.x, an.y, an.x, an.y - s * 2.4f, p); fill(p, col("x")); c.drawPath(dcPoly(path, an.x, an.y - s * 2.5f, an.x + s * 1.7f, an.y - s * 1.85f, an.x, an.y - s * 1.2f), p) }
                2 -> { star(path, an.x, an.y, s * 1.4f); fill(p, col("x")); c.drawPath(path, p) }
                else -> { c.drawOval(an.x - s * 1.3f, an.y - s * 0.8f, an.x + s * 1.3f, an.y + s * 0.8f, p); fill(p, col("x")); c.drawCircle(an.x, an.y, s * 0.3f, p) }
            }
        }
        true
    }
    decal(
        EffectType.DOODLE_CLOUD, "Doodle cloud", "A hand-drawn cloud outline floating above the head.",
        listOf(size("Cloud size", 0.4f), b("boil", "Hand-drawn wiggle", true), speed("Drifts", 0, 4, 1), ch("under", "Below it", 0, "Nothing", "Rain", "Snow", "Lightning"), lineW(), lineSoft()), "Cloud center",
        listOf(col("color", "Ink", 0xFF5A6B8C), col("fill", "Inside", 0xCCFFFFFF), col("drops", "Rain, snow and lightning", 0xFF3D8BFF)), lean = 0.3f to -0.1f,
    ) { c, p ->
        val an = anchorAt(0.3f, -0.1f); val s = rad * (0.25f + p("size") * 0.4f); val bl = if (i("boil") == 1) step(8) else 0
        val x = an.x + dcWob(s * 0.1f); val y = an.y; val path = Path()
        path.moveTo(x - s * 0.6f, y + s * 0.2f)
        val bumps = floatArrayOf(-0.6f, -0.3f, 0.05f, 0.4f, 0.65f)
        for (k in 0 until bumps.size - 1) { val mx = x + (bumps[k] + bumps[k + 1]) / 2f * s; path.quadTo(mx, y - s * (0.45f + 0.15f * hash(k, bl, 1)), x + bumps[k + 1] * s, y + (if (k == bumps.size - 2) s * 0.2f else -s * 0.05f)) }
        path.quadTo(x, y + s * 0.4f, x - s * 0.6f, y + s * 0.2f)
        val under = i("under"); val dc = col("drops")
        if (under == 1 || under == 2) for (k in 0 until 6) {
            val q = fr((if (under == 1) 3 else 1) * t + hash(k, 2)); val dx = x + (k - 2.5f) * s * 0.2f; val dy = y + s * (0.25f + 0.75f * q); val a = 1f - sm(0.7f, 1f, q)
            if (under == 1) { stroke(p, fade(dc, a), u * 0.006f); c.drawLine(dx, dy, dx - s * 0.04f, dy + s * 0.12f, p) }
            else { fill(p, fade(dc, a)); c.drawCircle(dx + sin(TAU * (q + hash(k, 3))) * s * 0.05f, dy, s * 0.04f, p) }
        }
        if (under == 3 && fr(2f * t) < 0.6f) dcShape(c, p, dcPoly(Path(), x + s * 0.05f, y + s * 0.15f, x - s * 0.15f, y + s * 0.55f, x, y + s * 0.52f, x - s * 0.1f, y + s * 0.95f, x + s * 0.2f, y + s * 0.42f, x + s * 0.05f, y + s * 0.44f, x + s * 0.2f, y + s * 0.15f), dc, u * 0.004f)
        fill(p, col("fill")); c.drawPath(path, p)
        stroke(p, col("color"), u * 0.005f); c.drawPath(path, p)
        true
    }
    decal(
        EffectType.CORNER_BRACKETS, "Corner brackets", "Hand-drawn corner brackets framing the element.",
        listOf(size("Distance", 0.3f), b("boil", "Hand-drawn wiggle", true), speed("Pulses", 0, 8, 0), times("arm", "Arm length"), ch("style", "Style", 0, "Corners", "Corners & dots"), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ink", 0xFF1A1A1A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val k0 = 1f + p("size") * 0.3f + (if (sp == 0) 0f else 0.04f * pulse()); val bl = if (i("boil") == 1) step(8) else 0
        val hw = bounds.width() / 2f * k0; val hh = bounds.height() / 2f * k0; val l = min(hw, hh) * 0.35f * p("arm")
        stroke(p, col("color"), u * 0.008f)
        var idx = 0
        for (sx in DC_SIDES) for (sy in DC_SIDES) {
            val j = (hash(idx++, bl, 1) - 0.5f) * u * 0.01f; val x = ce.x + sx * hw + j; val y = ce.y + sy * hh - j
            c.drawLine(x, y, x - sx * l, y, p); c.drawLine(x, y, x, y - sy * l, p)
            if (i("style") == 1) { p.style = Paint.Style.FILL; c.drawCircle(x - sx * l * 0.4f, y - sy * l * 0.4f, p.strokeWidth * 0.8f, p); p.style = Paint.Style.STROKE }
        }
        true
    }
}

// ---- critters & nature ---------------------------------------------------------------------------

private fun GenReg.critterDecals5() {
    decal(
        EffectType.TINY_BIRD, "Tiny bird", "A little round bird perched on the head, hopping and chirping.",
        listOf(size("Bird size", 0.4f), speed("Hops", 0, 8, 2), ch("face", "Faces", 0, "Right", "Left"), b("note", "Chirp note", true), lineW(), lineSoft()), "Head top", listOf(col("color", "Bird", 0xFF5AB4F0)),
    ) { c, p ->
        val hd = anchorAt(0.6f, 0.02f); val s = rad * (0.06f + p("size") * 0.12f); val q = if (sp == 0) 0f else fr(sp * t)
        val y = hd.y - s - s * 0.6f * dcBump(q, 0f, 0.3f); val cc = col("color")
        val turned = if (i("face") == 1) c.save().also { c.scale(-1f, 1f, hd.x, y) } else -1
        stroke(p, 0xFFFF9F1A.toInt(), s * 0.1f); c.drawLine(hd.x - s * 0.2f, y + s * 0.8f, hd.x - s * 0.2f, hd.y, p); c.drawLine(hd.x + s * 0.2f, y + s * 0.8f, hd.x + s * 0.2f, hd.y, p)
        fill(p, cc); c.drawOval(hd.x - s, y - s * 0.85f, hd.x + s, y + s * 0.85f, p)
        fill(p, mix(cc, -1, 0.6f)); c.drawOval(hd.x - s * 0.5f, y, hd.x + s * 0.6f, y + s * 0.8f, p)
        fill(p, dcInk(cc, 0.2f)); c.drawOval(hd.x - s * 0.9f, y - s * 0.1f, hd.x - s * 0.1f, y + s * 0.4f, p)
        fill(p, DC_BLACK); c.drawCircle(hd.x + s * 0.45f, y - s * 0.3f, s * 0.12f, p)
        fill(p, 0xFFFF9F1A.toInt()); c.drawPath(dcPoly(Path(), hd.x + s * 0.85f, y - s * 0.25f, hd.x + s * 1.3f, y - s * 0.1f, hd.x + s * 0.85f, y + s * 0.05f), p)
        if (turned >= 0) c.restoreToCount(turned)
        if (i("note") == 1 && sp != 0 && q in 0.4f..0.7f) text(c, p, "♪", hd.x + s * (if (turned >= 0) -1.6f else 1.6f), y - s * 1.2f, s * 1.2f, cc, -1)
        true
    }
    decal(
        EffectType.LANDING_BUTTERFLY, "Landing butterfly", "A butterfly fluttering around and landing on the head.",
        listOf(size("Butterfly size", 0.4f), speed("Landings / loop", 1, 4, 1), times("range", "Flight range", 2f), times("flap", "Wing length")), "Where it lands",
        listOf(col("color", "Wings", 0xFFFF8A3D)),
    ) { c, p ->
        val hd = anchorAt(0.55f, 0.02f); val s = rad * (0.05f + p("size") * 0.1f); val q = fr(sp * t); val land = sm(0.3f, 0.5f, q) * (1f - sm(0.8f, 0.95f, q))
        val fa = TAU * (q * 2f); val x = lerp(hd.x + cos(fa) * rad * 0.6f * p("range"), hd.x, land); val y = lerp(hd.y - rad * 0.4f + sin(2f * fa) * rad * 0.15f, hd.y - s * 0.4f, land)
        val flap = if (land > 0.9f) 0.6f + 0.4f * abs(sin(TAU * 4f * q)) else abs(sin(TAU * 24f * q)); val cc = col("color")
        for (side in DC_SIDES) {
            dcScaled(c, flap, 1f, x, y) {
                fill(p, cc); c.drawOval(x + side * s * 0.05f, y - s * 0.9f, x + side * s * 1.1f * p("flap"), y + s * 0.1f, p)
                fill(p, dcInk(cc, 0.15f)); c.drawOval(x + side * s * 0.05f, y, x + side * s * 0.8f * p("flap"), y + s * 0.7f, p)
            }
        }
        fill(p, 0xFF2A1A10.toInt()); c.drawOval(x - s * 0.1f, y - s * 0.6f, x + s * 0.1f, y + s * 0.6f, p)
        true
    }
    decal(
        EffectType.SNAIL, "Snail", "A little snail crawling slowly along the bottom of the element.",
        listOf(size("Snail size", 0.4f), speed("Crawls / loop", -4, 4, 1), ch("shell", "Shell", 0, "Spiral", "Stripes", "Dots", "Plain"), f("trail", "Slime trail", 0f, 1f, 0f, TrackHint.OPACITY), lineW(), lineSoft()), null,
        listOf(col("color", "Shell", 0xFFD9822B), col("body", "Body", 0xFFB8C96A), col("slime", "Slime", 0xFFBFE8D0)),
    ) { c, p ->
        val s = rad * (0.08f + p("size") * 0.14f); val q = if (sp == 0) 0.5f else fr(sp * t); val x = lerp(bounds.left - s * 2f, bounds.right + s * 2f, if (sp < 0) fr(-sp * t) else q); val y = bounds.bottom
        val st = 1f + 0.06f * sin(TAU * 8f * q)
        // a negative speed crawls the other way: the picture mirrored about the element's middle
        if (sp < 0) { c.save(); c.scale(-1f, 1f, bounds.centerX(), y) }
        if (p("trail") > 0f) {
            fill(p, fade(col("slime"), p("trail"))); val tx = max(bounds.left - s * 2f, x - bounds.width() * 0.45f)
            c.drawRoundRect(tx, y - s * 0.1f, x, y + s * 0.06f, s * 0.08f, s * 0.08f, p)
        }
        fill(p, col("body")); c.drawRoundRect(x - s * 1.1f * st, y - s * 0.35f, x + s * 1.2f, y, s * 0.2f, s * 0.2f, p)
        stroke(p, col("body"), s * 0.08f); c.drawLine(x + s, y - s * 0.3f, x + s * 1.2f, y - s * 0.75f, p); c.drawLine(x + s * 0.9f, y - s * 0.3f, x + s * 0.95f, y - s * 0.75f, p)
        fill(p, DC_BLACK); c.drawCircle(x + s * 1.2f, y - s * 0.75f, s * 0.07f, p); c.drawCircle(x + s * 0.95f, y - s * 0.75f, s * 0.07f, p)
        dcBall(c, p, x - s * 0.1f, y - s * 0.6f, s * 0.6f, col("color"))
        val path = Path(); val shx = x - s * 0.1f; val shy = y - s * 0.6f
        when (i("shell")) {
            0 -> { dcSpiral(path, x - s * 0.1f, y - s * 0.6f, s * 0.5f, 2f); stroke(p, dcInk(col("color"), 0.35f), s * 0.07f); c.drawPath(path, p) }
            1 -> { stroke(p, dcInk(col("color"), 0.35f), s * 0.09f); for (k in -1..1) c.drawLine(shx + k * s * 0.28f, shy - s * (0.5f - 0.12f * abs(k)), shx + k * s * 0.28f, shy + s * (0.5f - 0.12f * abs(k)), p) }
            2 -> { fill(p, dcInk(col("color"), 0.35f)); for (k in 0 until 5) { val a = TAU * k / 5f; c.drawCircle(shx + cos(a) * s * 0.33f, shy + sin(a) * s * 0.33f, s * 0.1f, p) }; c.drawCircle(shx, shy, s * 0.1f, p) }
        }
        if (sp < 0) c.restore()
        true
    }
    decal(
        EffectType.LADYBUG, "Ladybug", "A ladybug crawling around the edge of the element.",
        listOf(size("Bug size", 0.4f), speed("Laps", -4, 4, 1), n("spots", "Spots a side", 0, 3, 2, TrackHint.PLAIN), times("dist", "Path size", 2f), lineW(), lineSoft()), "Center", listOf(col("color", "Shell", 0xFFE0242B)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val s = rad * (0.04f + p("size") * 0.07f); val a = TAU * sp * t
        val x = ce.x + cos(a) * bounds.width() * 0.48f * p("dist"); val y = ce.y + sin(a) * bounds.height() * 0.48f * p("dist")
        dcTurned(c, Math.toDegrees(a.toDouble()).toFloat() + (if (sp < 0) 0f else 180f), x, y) {
            fill(p, DC_BLACK); c.drawCircle(x, y - s * 0.9f, s * 0.45f, p)
            stroke(p, DC_BLACK, s * 0.08f); for (side in DC_SIDES) for (k in -1..1) c.drawLine(x, y + k * s * 0.4f, x + side * s * 1.2f, y + k * s * 0.5f + s * 0.15f * sin(TAU * 12f * t + k), p)
            fill(p, col("color")); c.drawCircle(x, y, s, p)
            stroke(p, DC_BLACK, s * 0.08f); c.drawLine(x, y - s, x, y + s, p)
            val spots = i("spots")
            fill(p, DC_BLACK); for (sx in DC_SIDES) { if (spots >= 1) c.drawCircle(x + sx * s * 0.45f, y - s * 0.2f, s * 0.18f, p); if (spots >= 2) c.drawCircle(x + sx * s * 0.4f, y + s * 0.45f, s * 0.15f, p); if (spots >= 3) c.drawCircle(x + sx * s * 0.35f, y - s * 0.65f, s * 0.11f, p) }
        }
        true
    }
    decal(
        EffectType.HONEYBEES, "Honeybees", "Fuzzy bees buzzing around with dotted flight trails.",
        listOf(n("count", "Bees", 1, 6, 2, TrackHint.PLAIN), size("Bee size", 0.4f), speed("Laps", 1, 4, 1), seed(), n("trail", "Trail dots", 0, 20, 6, TrackHint.PLAIN), times("range", "Flight range", 2f), lineW(), lineSoft()), "Center",
        listOf(col("color", "Bees", 0xFFFFC21A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.4f); val s = u * (0.015f + p("size") * 0.02f)
        for (k in 0 until i("count")) {
            fun posX(tt: Float) = ce.x + cos(TAU * (sp * tt + hash(k, 1))) * rad * (0.8f + 0.2f * hash(k, 2)) * p("range")
            fun posY(tt: Float) = ce.y + sin(TAU * 2f * (sp * tt + hash(k, 1))) * rad * 0.35f * p("range")
            fill(p, 0x66333333); for (j in 1..i("trail")) c.drawCircle(posX(t - j * 0.015f), posY(t - j * 0.015f), s * 0.12f, p)
            val x = posX(t); val y = posY(t); val wf = abs(sin(TAU * 30f * t + k))
            fill(p, 0xAAFFFFFF.toInt()); c.drawOval(x - s * 0.6f, y - s * (0.6f + 0.6f * wf), x, y - s * 0.2f, p); c.drawOval(x, y - s * (0.6f + 0.6f * wf), x + s * 0.6f, y - s * 0.2f, p)
            fill(p, col("color")); c.drawOval(x - s, y - s * 0.6f, x + s, y + s * 0.6f, p)
            stroke(p, 0xFF1A1A1A.toInt(), s * 0.25f); c.drawLine(x - s * 0.2f, y - s * 0.55f, x - s * 0.2f, y + s * 0.55f, p); c.drawLine(x + s * 0.35f, y - s * 0.5f, x + s * 0.35f, y + s * 0.5f, p)
        }
        true
    }
    decal(
        EffectType.SPIDER_DROP, "Dangling spider", "A little spider dangling down on its thread, bobbing.",
        listOf(size("Spider size", 0.4f), f("depth", "Drop", 0f, 1f, 0.35f, TrackHint.HEIGHT), speed("Bobs", 0, 6, 2), lineW(), lineSoft()), "Thread top",
        listOf(col("color", "Spider", 0xFF1A1A1A), col("thread", "Thread", 0xAAFFFFFF)),
    ) { c, p ->
        val tp = anchorAt(0.82f, 0f); val s = rad * (0.04f + p("size") * 0.08f)
        val y = tp.y + bounds.height() * (0.1f + p("depth") * 0.5f) + dcWob(s * 1.2f); val x = tp.x
        stroke(p, col("thread"), u * 0.002f); c.drawLine(x, frame.top, x, y, p)
        stroke(p, col("color"), s * 0.15f)
        for (side in DC_SIDES) for (k in 0..3) { val ly = y - s * 0.4f + k * s * 0.3f; val path = Path(); path.moveTo(x, ly); path.quadTo(x + side * s * 1.1f, ly - s * 0.6f, x + side * s * 1.4f, ly + s * 0.4f); c.drawPath(path, p) }
        fill(p, col("color")); c.drawCircle(x, y, s * 0.7f, p)
        fill(p, -1); c.drawCircle(x - s * 0.25f, y + s * 0.1f, s * 0.18f, p); c.drawCircle(x + s * 0.25f, y + s * 0.1f, s * 0.18f, p)
        fill(p, DC_BLACK); c.drawCircle(x - s * 0.25f, y + s * 0.15f, s * 0.08f, p); c.drawCircle(x + s * 0.25f, y + s * 0.15f, s * 0.08f, p)
        true
    }
    decal(
        EffectType.GOLDFISH, "Goldfish", "A goldfish swimming in circles around the element, wagging its tail.",
        listOf(size("Fish size", 0.4f), speed("Laps", -4, 4, 1), n("count", "Fish", 1, 6, 1, TrackHint.PLAIN), times("range", "Circle size", 2f)), "Center", listOf(col("color", "Fish", 0xFFFF8A1A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val s = rad * (0.06f + p("size") * 0.1f); val cc = col("color"); val nf = i("count"); val range = p("range")
        for (k in 0 until nf) {
        val a = TAU * sp * t + TAU * k / nf
        val x = ce.x + cos(a) * rad * 0.9f * range; val y = ce.y + sin(a) * rad * 0.4f * range; val dir = if (-sin(a) * (if (sp < 0) -1f else 1f) > 0f) 1f else -1f
        val wag = sin(TAU * 16f * t + k) * 15f
        dcScaled(c, dir, 1f, x, y) {
            dcTurned(c, wag, x - s * 0.8f, y) { fill(p, dcInk(cc, 0.1f)); c.drawPath(dcPoly(Path(), x - s * 0.8f, y, x - s * 1.6f, y - s * 0.6f, x - s * 1.4f, y, x - s * 1.6f, y + s * 0.6f), p) }
            fill(p, cc); c.drawOval(x - s, y - s * 0.55f, x + s, y + s * 0.55f, p)
            fill(p, -1); c.drawCircle(x + s * 0.5f, y - s * 0.12f, s * 0.18f, p); fill(p, DC_BLACK); c.drawCircle(x + s * 0.55f, y - s * 0.12f, s * 0.09f, p)
        }
        }
        true
    }
    decal(
        EffectType.FROG_PEEK, "Peeking frog", "A frog peeking over the bottom edge, blinking.",
        listOf(size("Frog size", 0.4f), speed("Blinks", 0, 4, 1), ch("mouth", "Mouth", 0, "Smile", "Tongue out", "Open"), b("crown", "Little crown", false), lineW(), lineSoft()), "Peek spot", listOf(col("color", "Frog", 0xFF5BC236), col("iris", "Eyes", 0xFFFFFFFF)), lean = 0.25f to 1f,
    ) { c, p ->
        val an = anchorAt(0.25f, 1f); val s = rad * (0.1f + p("size") * 0.18f); val cc = col("color")
        val blink = sp != 0 && fr(sp * t) in 0.9f..0.97f
        fill(p, cc); c.drawArc(RectF(an.x - s, an.y - s * 0.8f, an.x + s, an.y + s * 0.8f), 180f, 180f, true, p)
        for (side in DC_SIDES) {
            val ex = an.x + side * s * 0.5f; val ey = an.y - s * 0.75f
            fill(p, cc); c.drawCircle(ex, ey, s * 0.35f, p)
            if (blink) { stroke(p, DC_BLACK, s * 0.06f); c.drawLine(ex - s * 0.2f, ey, ex + s * 0.2f, ey, p) }
            else { fill(p, col("iris")); c.drawCircle(ex, ey, s * 0.25f, p); fill(p, DC_BLACK); c.drawCircle(ex, ey, s * 0.12f, p) }
        }
        val mouth = i("mouth")
        if (mouth == 2) { fill(p, dcInk(cc, 0.75f)); c.drawArc(RectF(an.x - s * 0.5f, an.y - s * 0.65f, an.x + s * 0.5f, an.y - s * 0.05f), 0f, 180f, true, p) }
        else { stroke(p, dcInk(cc, 0.5f), s * 0.05f); c.drawArc(RectF(an.x - s * 0.5f, an.y - s * 0.6f, an.x + s * 0.5f, an.y - s * 0.15f), 20f, 140f, false, p) }
        if (mouth == 1) { fill(p, 0xFFFF6F91.toInt()); c.drawRoundRect(an.x - s * 0.12f, an.y - s * 0.18f, an.x + s * 0.12f, an.y + s * 0.2f, s * 0.12f, s * 0.12f, p) }
        if (i("crown") == 1) dcShape(c, p, dcPoly(Path(), an.x - s * 0.22f, an.y - s * 0.78f, an.x - s * 0.28f, an.y - s * 1.2f, an.x - s * 0.1f, an.y - s * 1f, an.x, an.y - s * 1.28f, an.x + s * 0.1f, an.y - s * 1f, an.x + s * 0.28f, an.y - s * 1.2f, an.x + s * 0.22f, an.y - s * 0.78f), 0xFFFFC21A.toInt(), s * 0.03f)
        true
    }
    decal(
        EffectType.CAT_PAWS, "Cat paws", "Two cat paws hanging over the bottom edge, kneading.",
        listOf(size("Paw size", 0.4f), gapParam(0.4f, "Paw distance"), speed("Kneads", 0, 8, 2), ch("beans", "Toe beans", 0, "Pad", "Pad & toes", "None"), lineW(), lineSoft()), "Edge",
        listOf(col("color", "Fur", 0xFFF2F0EC), col("bean", "Toe beans", 0xFFFF9EB5)),
    ) { c, p ->
        val an = anchorAt(0.5f, 1f); val s = rad * (0.08f + p("size") * 0.12f); val g = bounds.width() * (0.05f + p("gap") * 0.3f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = an.x + side * g; val y = an.y - s * 0.6f + (if (sp == 0) 0f else s * 0.15f * abs(osc(sp, ix * 0.5f)))
            fill(p, col("color")); c.drawRoundRect(x - s * 0.55f, y - s * 0.2f, x + s * 0.55f, y + s * 1.2f, s * 0.5f, s * 0.5f, p)
            stroke(p, 0x40000000, s * 0.05f); c.drawRoundRect(x - s * 0.55f, y - s * 0.2f, x + s * 0.55f, y + s * 1.2f, s * 0.5f, s * 0.5f, p)
            for (k in -1..1) c.drawLine(x + k * s * 0.22f, y - s * 0.2f, x + k * s * 0.22f, y + s * 0.05f, p)
            val beans = i("beans"); if (beans != 2) { fill(p, col("bean")); c.drawOval(x - s * 0.22f, y + s * 0.2f, x + s * 0.22f, y + s * 0.5f, p) }
            if (beans == 1) for (k in -1..1) c.drawCircle(x + k * s * 0.28f, y + s * (if (k == 0) 0.74f else 0.68f), s * 0.1f, p)
        }
        true
    }
    decal(
        EffectType.DUCKLINGS, "Ducklings", "A little row of ducklings waddling across the bottom.",
        listOf(n("count", "Ducklings", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Crossings / loop", -4, 4, 1), times("gap", "Spacing", 2f)), null,
        listOf(col("color", "Ducklings", 0xFFFFD93D)),
    ) { c, p ->
        val s = rad * (0.05f + p("size") * 0.08f); val nd = i("count"); val gap = p("gap"); val span = bounds.width() + s * 6f * nd * max(1f, gap)
        if (sp < 0) { c.save(); c.scale(-1f, 1f, bounds.centerX(), bounds.bottom) }; val cc = col("color")
        for (k in 0 until nd) {
            val x = bounds.left - s * 3f * nd * max(1f, gap) + (if (sp == 0) 0.6f else fr(abs(sp) * t)) * span - k * s * 2.6f * gap; val wd = sin(TAU * 10f * t + k); val y = bounds.bottom - s * 0.9f - abs(wd) * s * 0.15f
            if (sp >= 0 && (x < frame.left - s * 3f || x > frame.right + s * 3f)) continue
            dcTurned(c, wd * 8f, x, y + s) {
                fill(p, cc); c.drawOval(x - s, y - s * 0.4f, x + s * 0.8f, y + s * 0.6f, p); c.drawCircle(x + s * 0.6f, y - s * 0.6f, s * 0.5f, p)
                fill(p, 0xFFFF8A1A.toInt()); c.drawOval(x + s * 0.95f, y - s * 0.65f, x + s * 1.4f, y - s * 0.45f, p)
                fill(p, DC_BLACK); c.drawCircle(x + s * 0.75f, y - s * 0.75f, s * 0.08f, p)
                fill(p, dcInk(cc, 0.1f)); c.drawOval(x - s * 0.5f, y - s * 0.2f, x + s * 0.2f, y + s * 0.3f, p)
            }
        }
        if (sp < 0) c.restore()
        true
    }
    decal(
        EffectType.MUSHROOMS, "Mushrooms", "Little red-capped mushrooms popping up at the bottom.",
        listOf(n("count", "Mushrooms", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Pops / loop", 0, 4, 1), seed(), n("dots", "Cap dots", 0, 3, 3, TrackHint.PLAIN), times("tall", "Stem height", 2f)), null,
        listOf(col("color", "Caps", 0xFFE0242B), col("stem", "Stems", 0xFFF4EBD8), col("spot", "Dots", 0xFFFFFFFF)),
    ) { c, p ->
        val nm = i("count"); val s0 = rad * (0.06f + p("size") * 0.1f)
        for (k in 0 until nm) {
            val x = bounds.left + bounds.width() * (0.1f + 0.8f * hash(k, 1)); val y = bounds.bottom; val s = s0 * (0.7f + 0.5f * hash(k, 2))
            val sc = if (sp == 0) 1f else dcPop(cl(fr(sp * t) * 2f - k * 0.15f), 0.3f); if (sc <= 0.01f) continue
            dcScaled(c, sc, sc, x, y) {
                fill(p, col("stem")); val up = s * 1.1f * (p("tall") - 1f); c.drawRoundRect(x - s * 0.3f, y - s * 1.1f - up, x + s * 0.3f, y, s * 0.15f, s * 0.15f, p)
                fill(p, col("color")); c.drawArc(RectF(x - s, y - s * 1.8f - up, x + s, y - s * 0.4f - up), 180f, 180f, true, p)
                val dots = i("dots"); fill(p, col("spot")); if (dots >= 1) c.drawCircle(x - s * 0.4f, y - s * 1.3f - up, s * 0.15f, p); if (dots >= 2) c.drawCircle(x + s * 0.3f, y - s * 1.5f - up, s * 0.12f, p); if (dots >= 3) c.drawCircle(x + s * 0.55f, y - s * 1.2f - up, s * 0.08f, p)
            }
        }
        true
    }
    decal(
        EffectType.GRASS_TUFT, "Grass", "A tuft of grass blades along the bottom, swaying in the breeze.",
        listOf(n("count", "Blades", 6, 40, 18, TrackHint.PLAIN), size("Height", 0.4f), speed("Sways", 0, 6, 1), seed(), times("thick", "Blade width"), f("lean", "Wind lean", -1f, 1f, 0f, TrackHint.WIDTH), ch("edge", "Grows from", 0, "Bottom", "Top")), null,
        listOf(col("color", "Grass", 0xFF4CAF50)),
    ) { c, p ->
        val nb = i("count"); val hh = rad * (0.12f + p("size") * 0.25f); val path = Path()
        if (i("edge") == 1) c.scale(1f, -1f, bounds.centerX(), bounds.centerY())
        for (k in 0 until nb) {
            val x = bounds.left + bounds.width() * (k + 0.5f) / nb + (hash(k, 1) - 0.5f) * bounds.width() / nb; val h0 = hh * (0.6f + 0.6f * hash(k, 2))
            val bend = h0 * 0.3f * (if (sp == 0) 0.3f else osc(sp, x / max(1f, bounds.width()))) + (hash(k, 3) - 0.5f) * h0 * 0.3f + p("lean") * h0 * 0.8f; val bw = u * 0.006f * p("thick")
            path.reset(); path.moveTo(x - bw, bounds.bottom); path.quadTo(x, bounds.bottom - h0 * 0.5f, x + bend, bounds.bottom - h0); path.quadTo(x + bw, bounds.bottom - h0 * 0.5f, x + bw, bounds.bottom); path.close()
            fill(p, mix(col("color"), DC_BLACK, 0.25f * hash(k, 4))); c.drawPath(path, p)
        }
        if (i("edge") == 1) c.scale(1f, -1f, bounds.centerX(), bounds.centerY())
        true
    }
    decal(
        EffectType.SUNFLOWER, "Sunflower", "A tall sunflower beside the element, swaying.",
        listOf(size("Flower size", 0.4f), speed("Sways", 0, 6, 1), n("petals", "Petals", 6, 28, 14, TrackHint.PLAIN), times("tall", "Stem height", 2f), lineW(), lineSoft()), "Stem base",
        listOf(col("color", "Petals", 0xFFFFC21A), col("mid", "Middle", 0xFF6B3E1A)),
    ) { c, p ->
        val an = anchorAt(0.95f, 1f); val s = rad * (0.15f + p("size") * 0.25f); val hx = an.x + dcWob(s * 0.2f); val hy = an.y - s * 2.8f * p("tall")
        stroke(p, 0xFF4CAF50.toInt(), s * 0.1f); val st = Path(); st.moveTo(an.x, an.y); st.quadTo(an.x, an.y - s * 1.4f * p("tall"), hx, hy); c.drawPath(st, p)
        fill(p, 0xFF4CAF50.toInt()); c.drawOval(an.x, an.y - s * 1.3f, an.x + s * 0.7f, an.y - s * 1.0f, p)
        fill(p, col("color"))
        val np = i("petals"); for (k in 0 until np) { val a = TAU * k / np; dcTurned(c, Math.toDegrees(a.toDouble()).toFloat(), hx, hy) { c.drawOval(hx + s * 0.35f, hy - s * 0.12f, hx + s * 0.95f, hy + s * 0.12f, p) } }
        fill(p, col("mid")); c.drawCircle(hx, hy, s * 0.4f, p)
        fill(p, dcInk(col("mid"), 0.3f)); for (k in 0 until 10) { val a = TAU * hash(k, 1); val d = s * 0.3f * hash(k, 2); c.drawCircle(hx + cos(a) * d, hy + sin(a) * d, s * 0.04f, p) }
        true
    }
    decal(
        EffectType.VINES, "Climbing vines", "Leafy vines growing up both sides of the element.",
        listOf(size("Leaf size", 0.4f), speed("Grows / loop", 0, 4, 1), ch("sides", "Sides", 0, "Both", "Left", "Right"), times("curl", "Wiggle"), lineW(), lineSoft()), null, listOf(col("color", "Vines", 0xFF3E9B4F)),
    ) { c, p ->
        val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.6f) * (1f - sm(0.92f, 1f, fr(sp * t))); val ls = u * (0.012f + p("size") * 0.02f); val cc = col("color")
        for (side in DC_SIDES) {
            if (i("sides") == 1 && side > 0f || i("sides") == 2 && side < 0f) continue
            val x0 = if (side < 0f) bounds.left else bounds.right; val path = Path(); val np = 12; val xs = FloatArray(np); val ys = FloatArray(np)
            for (k in 0 until np) { xs[k] = x0 + side * u * 0.015f * sin(k * 1.3f) * p("curl"); ys[k] = bounds.bottom - bounds.height() * k / (np - 1f) }
            dcSmooth(path, xs, ys, np); stroke(p, cc, u * 0.004f); dcPartial(c, p, path, q)
            val leaf = Path()
            for (k in 1 until np) {
                if (k / (np - 1f) > q) break
                val lx = xs[k]; val ly = ys[k]; val sd = if (k % 2 == 0) 1f else -1f
                leaf.reset(); leaf.moveTo(lx, ly); leaf.quadTo(lx + sd * ls, ly - ls * 1.2f, lx + sd * ls * 1.8f, ly - ls * 0.2f); leaf.quadTo(lx + sd * ls, ly + ls * 0.3f, lx, ly); leaf.close()
                fill(p, cc); c.drawPath(leaf, p)
            }
        }
        true
    }
    decal(
        EffectType.CLOUD_SEAT, "Cloud seat", "A fluffy cloud under the element, as if it's floating on it.",
        listOf(size("Cloud size", 0.5f), speed("Bobs", 0, 4, 1), b("shadow", "Shade", true)), "Feet", listOf(col("color", "Cloud", 0xFFFFFFFF)),
    ) { c, p ->
        val ft = anchorAt(0.5f, 0.95f); val s = bounds.width() * (0.6f + p("size") * 0.5f); val y = ft.y + dcWob(s * 0.02f)
        if (i("shadow") == 1) fill(p, 0x30000000) else fill(p, 0); cloud(c, p, ft.x + s * 0.01f, y + s * 0.04f, s)
        fill(p, col("color")); cloud(c, p, ft.x, y, s)
        true
    }
    decal(
        EffectType.MOON_STARS, "Moon & stars", "A sleepy crescent moon and twinkling stars above the head.",
        listOf(size("Size", 0.4f), speed("Twinkles", 0, 8, 2), n("count", "Stars", 0, 8, 4, TrackHint.PLAIN), n("points", "Star points", 4, 8, 4, TrackHint.PLAIN)), "Head top",
        listOf(col("color", "Moon", 0xFFFFE89A), col("stars", "Stars", 0xFFFFFFFF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = rad * (0.1f + p("size") * 0.18f); val mx = hd.x - s * 0.6f; val my = hd.y - s * 1.6f
        val moon = Path(); moon.addCircle(mx, my, s, Path.Direction.CW); val cut = Path(); cut.addCircle(mx + s * 0.45f, my - s * 0.3f, s * 0.85f, Path.Direction.CW)
        moon.op(cut, Path.Op.DIFFERENCE); dcShape(c, p, moon, col("color"), s * 0.04f)
        val st = Path()
        for (k in 0 until i("count")) {
            val tw = if (sp == 0) 1f else 0.5f + 0.5f * abs(osc(sp, k * 0.27f))
            star(st, hd.x + s * (0.4f + 0.5f * k) - s * 0.3f, hd.y - s * (0.8f + 1.4f * hash(k, 1)), s * 0.22f * tw, i("points"), 0.35f)
            fill(p, col("stars")); c.drawPath(st, p)
        }
        true
    }
    decal(
        EffectType.PAW_PRINTS, "Paw print trail", "A trail of paw prints appearing one by one across the bottom.",
        listOf(size("Print size", 0.4f), n("count", "Prints", 3, 12, 6, TrackHint.PLAIN), speed("Trails / loop", 1, 4, 1), ch("dir", "Walks", 0, "Right", "Left"), times("stride", "Stride width", 2f)), null,
        listOf(col("color", "Prints", 0xFF6B3E26)),
    ) { c, p ->
        val s = rad * (0.03f + p("size") * 0.05f); val np = i("count"); val q = fr(sp * t)
        for (k in 0 until np) {
            val ap = cl((q * 1.3f - k / np.toFloat()) * 4f) * (1f - sm(0.85f, 1f, q)); if (ap <= 0f) continue
            val x = bounds.left + bounds.width() * (if (i("dir") == 1) 1f - (k + 0.5f) / np else (k + 0.5f) / np); val y = bounds.bottom + s * 1.2f + (if (k % 2 == 0) -s * 0.7f else s * 0.7f) * p("stride")
            dcTurned(c, if (i("dir") == 1) -90f else 90f, x, y) {
                fill(p, fade(col("color"), ap)); c.drawOval(x - s * 0.6f, y - s * 0.2f, x + s * 0.6f, y + s * 0.65f, p)
                for (j in 0 until 4) { val ax = x + (j - 1.5f) * s * 0.45f; val ay = y - s * (0.55f + (if (j == 1 || j == 2) 0.2f else 0f)); c.drawOval(ax - s * 0.17f, ay - s * 0.24f, ax + s * 0.17f, ay + s * 0.24f, p) }
            }
        }
        true
    }
    decal(
        EffectType.SUN_BUDDY, "Sun buddy", "A little smiling sun with turning rays, floating beside the element.",
        listOf(size("Sun size", 0.4f), speed("Turns", -4, 4, 1), n("points", "Rays", 5, 24, 12, TrackHint.PLAIN), times("tail", "Ray length", 2f), lineW(), lineSoft()), "Sun center",
        listOf(col("color", "Sun", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.05f, 0.05f); val r = rad * (0.08f + p("size") * 0.15f); val y = an.y + dcWob(r * 0.15f); val cc = col("color")
        val path = Path(); val np = i("points"); val ro = r * (1f + 0.6f * p("tail")); star(path, an.x, y, ro, np, 0.7f, TAU / np * sp * t); fill(p, mix(cc, 0xFFFF7A1A.toInt(), 0.4f)); c.drawPath(path, p)
        dcBall(c, p, an.x, y, r, cc)
        fill(p, 0xFF5A3A00.toInt()); c.drawCircle(an.x - r * 0.35f, y - r * 0.15f, r * 0.1f, p); c.drawCircle(an.x + r * 0.35f, y - r * 0.15f, r * 0.1f, p)
        fill(p, 0x66FF6F91); c.drawCircle(an.x - r * 0.55f, y + r * 0.2f, r * 0.15f, p); c.drawCircle(an.x + r * 0.55f, y + r * 0.2f, r * 0.15f, p)
        stroke(p, 0xFF5A3A00.toInt(), r * 0.08f); c.drawArc(RectF(an.x - r * 0.4f, y - r * 0.2f, an.x + r * 0.4f, y + r * 0.45f), 20f, 140f, false, p)
        true
    }
}
