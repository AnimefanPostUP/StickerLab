package com.subspace.stickerlab.anim

import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/* The seventh set, part four: props & objects, symbols & icons, holidays & seasons. */

internal fun GenReg.decalFx6() {
    objectDecals6(); symbolDecals6(); seasonDecals6()
}

/** A rainbow-ish palette for strings of lights, bunting and garlands. */
private val DC_PARTY = intArrayOf(
    0xFFFF3B30.toInt(), 0xFFFFC21A.toInt(), 0xFF3DDC5A.toInt(), 0xFF2E7DFF.toInt(), 0xFFB04DFF.toInt(), 0xFFFF6FB5.toInt(),
)

// ---- props & objects -----------------------------------------------------------------------------

private fun GenReg.objectDecals6() {
    decal(
        ModType.BALLOON_STRING, "Balloon", "A shiny balloon on a string, tied on and bobbing in the air.",
        listOf(size("Balloon size", 0.4f), speed("Bobs", 0, 4, 1), lineW(), lineSoft()), "String end", listOf(col("color", "Balloon", 0xFFFF3B5C)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0.6f); val s = rad * (0.12f + p("size") * 0.2f); val bx = an.x + s * 0.4f + dcWob(s * 0.15f); val by = an.y - s * 2.6f + dcWob(s * 0.1f, ph = 0.25f)
        stroke(p, 0xFF888888.toInt(), u * 0.002f); val st = Path(); st.moveTo(an.x, an.y); st.quadTo(an.x + s * 0.5f, an.y - s, bx, by + s * 1.15f); c.drawPath(st, p)
        fill(p, col("color")); c.drawPath(dcPoly(Path(), bx, by + s * 1.0f, bx - s * 0.12f, by + s * 1.18f, bx + s * 0.12f, by + s * 1.18f), p)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(bx - s * 0.3f, by - s * 0.4f, s * 1.3f, intArrayOf(mix(col("color"), -1, 0.4f), col("color"), dcInk(col("color"), 0.3f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawOval(bx - s * 0.8f, by - s, bx + s * 0.8f, by + s * 1.05f, p); p.shader = null
        fill(p, 0x99FFFFFF.toInt()); c.drawOval(bx - s * 0.5f, by - s * 0.7f, bx - s * 0.25f, by - s * 0.25f, p)
        true
    }
    decal(
        ModType.COFFEE_CUP, "Coffee cup", "A steaming cup of coffee in front of the element.",
        listOf(size("Cup size", 0.4f), speed("Steam", 1, 8, 2), lineW(), lineSoft()), "Cup base",
        listOf(col("color", "Cup", 0xFFFFFFFF), col("drink", "Coffee", 0xFF6B3E1A)),
    ) { c, p ->
        val an = anchorAt(0.85f, 1f); val s = rad * (0.12f + p("size") * 0.2f); val cc = col("color")
        val top = an.y - s; val r = RectF(an.x - s * 0.6f, top, an.x + s * 0.6f, an.y)
        stroke(p, cc, s * 0.12f); c.drawArc(RectF(r.right - s * 0.2f, top + s * 0.2f, r.right + s * 0.3f, top + s * 0.7f), -90f, 180f, false, p)
        val body = Path(); body.moveTo(r.left, top); body.lineTo(r.right, top); body.lineTo(r.right - s * 0.1f, an.y); body.lineTo(r.left + s * 0.1f, an.y); body.close()
        dcShape(c, p, body, cc, s * 0.04f, 0xFF555555.toInt())
        fill(p, col("drink")); c.drawOval(r.left + s * 0.05f, top - s * 0.08f, r.right - s * 0.05f, top + s * 0.08f, p)
        val steam = Path()
        for (k in -1..1) {
            steam.reset(); val x = an.x + k * s * 0.25f; val ph = fr(sp * t + k * 0.3f)
            steam.moveTo(x, top - s * 0.15f); steam.cubicTo(x + s * 0.15f, top - s * 0.4f, x - s * 0.15f, top - s * 0.6f, x + s * 0.05f * sin(TAU * ph), top - s * 0.9f)
            stroke(p, fade(-1, 0.7f * (1f - abs(ph - 0.5f))), s * 0.06f); c.drawPath(steam, p)
        }
        true
    }
    decal(
        ModType.ICE_CREAM, "Ice cream", "An ice cream cone with a melting, dripping scoop.",
        listOf(size("Cone size", 0.4f), speed("Drips / loop", 0, 4, 1), lineW(), lineSoft()), "Cone tip",
        listOf(col("color", "Scoop", 0xFFFFB3C7), col("cone", "Cone", 0xFFE0A458)),
    ) { c, p ->
        val an = anchorAt(0.88f, 1f); val s = rad * (0.1f + p("size") * 0.18f); val top = an.y - s * 1.6f
        val cone = dcPoly(Path(), an.x - s * 0.5f, top, an.x + s * 0.5f, top, an.x, an.y); dcShape(c, p, cone, col("cone"), s * 0.04f)
        c.save(); c.clipPath(cone); stroke(p, dcInk(col("cone"), 0.25f), s * 0.04f)
        for (k in -3..3) { c.drawLine(an.x + k * s * 0.25f - s, top, an.x + k * s * 0.25f + s, top + s * 2f, p); c.drawLine(an.x + k * s * 0.25f + s, top, an.x + k * s * 0.25f - s, top + s * 2f, p) }
        c.restore()
        fill(p, col("color")); c.drawCircle(an.x, top - s * 0.3f, s * 0.55f, p)
        for (k in -2..2) c.drawCircle(an.x + k * s * 0.22f, top + s * 0.05f, s * 0.14f, p)
        val dq = if (sp == 0) 0.5f else fr(sp * t); val dl = s * 0.5f * dq
        c.drawRoundRect(an.x + s * 0.2f, top, an.x + s * 0.34f, top + dl + s * 0.1f, s * 0.07f, s * 0.07f, p); c.drawCircle(an.x + s * 0.27f, top + dl + s * 0.1f, s * 0.09f, p)
        fill(p, 0xFFFF3B30.toInt()); c.drawCircle(an.x, top - s * 0.85f, s * 0.13f, p)
        fill(p, 0x88FFFFFF.toInt()); c.drawCircle(an.x - s * 0.2f, top - s * 0.45f, s * 0.1f, p)
        true
    }
    decal(
        ModType.PIZZA_SLICE, "Pizza slice", "A cheesy slice of pizza with pepperoni, wobbling.",
        listOf(size("Slice size", 0.4f), speed("Wobbles", 0, 6, 1)), "Slice center",
        listOf(col("color", "Cheese", 0xFFFFC94A)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.75f); val s = rad * (0.15f + p("size") * 0.22f)
        dcTurned(c, -20f + dcWob(8f), an.x, an.y) {
            val sl = dcPoly(Path(), an.x - s * 0.6f, an.y - s * 0.6f, an.x + s * 0.6f, an.y - s * 0.6f, an.x, an.y + s * 0.8f)
            dcShape(c, p, sl, col("color"), s * 0.04f)
            fill(p, 0xFFC9832E.toInt()); c.drawRoundRect(an.x - s * 0.68f, an.y - s * 0.78f, an.x + s * 0.68f, an.y - s * 0.52f, s * 0.13f, s * 0.13f, p)
            fill(p, 0xFFC0392B.toInt()); c.drawCircle(an.x - s * 0.2f, an.y - s * 0.25f, s * 0.13f, p); c.drawCircle(an.x + s * 0.22f, an.y - s * 0.3f, s * 0.12f, p); c.drawCircle(an.x, an.y + s * 0.2f, s * 0.11f, p)
            fill(p, col("color")); c.drawRoundRect(an.x + s * 0.1f, an.y - s * 0.1f, an.x + s * 0.2f, an.y + s * 0.25f, s * 0.05f, s * 0.05f, p)
        }
        true
    }
    decal(
        ModType.DONUT, "Donut", "A frosted donut with sprinkles, rolling gently.",
        listOf(size("Donut size", 0.4f), speed("Turns", 0, 4, 1), seed(), lineW(), lineSoft()), "Donut center",
        listOf(col("color", "Frosting", 0xFFFF7EB6)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.8f); val r = rad * (0.1f + p("size") * 0.16f)
        dcTurned(c, 360f * sp * t, an.x, an.y) {
            fill(p, 0xFFD99A52.toInt()); c.drawCircle(an.x, an.y, r, p)
            val fr0 = Path(); for (k in 0 until 16) { val a = TAU * k / 16f; val rr = r * (0.82f + 0.08f * (if (k % 2 == 0) 1f else -0.5f)); if (k == 0) fr0.moveTo(an.x + rr, an.y) else fr0.lineTo(an.x + cos(a) * rr, an.y + sin(a) * rr) }
            fr0.close(); fill(p, col("color")); c.drawPath(fr0, p)
            for (k in 0 until 14) {
                val a = TAU * hash(k, 1); val d = r * (0.45f + 0.3f * hash(k, 2)); val x = an.x + cos(a) * d; val y = an.y + sin(a) * d; val b = TAU * hash(k, 3)
                stroke(p, DC_PARTY[k % DC_PARTY.size], r * 0.06f); c.drawLine(x, y, x + cos(b) * r * 0.1f, y + sin(b) * r * 0.1f, p)
            }
            fill(p, 0xFFB87A3A.toInt()); c.drawCircle(an.x, an.y, r * 0.3f, p)
        }
        true
    }
    decal(
        ModType.MICROPHONE, "Microphone", "A retro microphone in front of the element with sound waves.",
        listOf(size("Mic size", 0.4f), speed("Waves", 0, 8, 2), lineW(), lineSoft()), "Mic base", listOf(col("color", "Mic", 0xFF9AA3AE)),
    ) { c, p ->
        val an = anchorAt(0.5f, 1.05f); val s = rad * (0.12f + p("size") * 0.2f); val hy = an.y - s * 1.6f; val cc = col("color")
        stroke(p, 0xFF333333.toInt(), s * 0.1f); c.drawLine(an.x, an.y, an.x, hy + s * 0.5f, p)
        fill(p, 0xFF333333.toInt()); c.drawRoundRect(an.x - s * 0.3f, an.y - s * 0.08f, an.x + s * 0.3f, an.y + s * 0.04f, s * 0.04f, s * 0.04f, p)
        val head = RectF(an.x - s * 0.35f, hy - s * 0.5f, an.x + s * 0.35f, hy + s * 0.5f)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(an.x - s * 0.1f, hy - s * 0.2f, s * 0.7f, mix(cc, -1, 0.5f), dcInk(cc, 0.3f), Shader.TileMode.CLAMP)
        c.drawRoundRect(head, s * 0.35f, s * 0.35f, p); p.shader = null
        stroke(p, dcInk(cc, 0.4f), s * 0.03f); for (k in -2..2) c.drawLine(head.left + s * 0.05f, hy + k * s * 0.15f, head.right - s * 0.05f, hy + k * s * 0.15f, p)
        if (sp != 0) for (k in 0..2) {
            val q = fr(sp * t + k / 3f); stroke(p, fade(-1, (1f - q) * 0.8f), s * 0.05f)
            val rr = s * (0.6f + q * 0.8f)
            for (side in DC_SIDES) c.drawArc(RectF(an.x - rr, hy - rr, an.x + rr, hy + rr), if (side < 0f) 150f else -30f, 60f, false, p)
        }
        true
    }
    decal(
        ModType.PHOTO_CAMERA, "Photo camera", "A little camera beside the element that flashes.",
        listOf(size("Camera size", 0.4f), speed("Flashes", 0, 4, 1), lineW(), lineSoft()), "Camera center",
        listOf(col("color", "Body", 0xFF2D2D35)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val s = rad * (0.12f + p("size") * 0.18f); val cc = col("color"); val q = if (sp == 0) 1f else fr(sp * t)
        val fl = if (sp == 0) 0f else dcBump(q, 0.5f, 0.62f)
        if (fl > 0f) {
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(an.x, an.y, rad * 2f, intArrayOf(fade(-1, fl * 0.9f), fade(-1, 0f)), null, Shader.TileMode.CLAMP)
            c.drawCircle(an.x, an.y, rad * 2f, p); p.shader = null
        }
        fill(p, cc); c.drawRoundRect(an.x - s * 0.3f, an.y - s * 0.65f, an.x + s * 0.15f, an.y - s * 0.4f, s * 0.06f, s * 0.06f, p)
        c.drawRoundRect(an.x - s * 0.8f, an.y - s * 0.5f, an.x + s * 0.8f, an.y + s * 0.5f, s * 0.15f, s * 0.15f, p)
        dcBall(c, p, an.x, an.y, s * 0.38f, 0xFF3A5A9A.toInt()); stroke(p, 0xFFC9CED6.toInt(), s * 0.08f); c.drawCircle(an.x, an.y, s * 0.4f, p)
        fill(p, if (fl > 0f) -1 else 0xFFFFE08A.toInt()); c.drawRoundRect(an.x + s * 0.4f, an.y - s * 0.4f, an.x + s * 0.68f, an.y - s * 0.25f, s * 0.04f, s * 0.04f, p)
        fill(p, 0xFFE0242B.toInt()); c.drawCircle(an.x - s * 0.6f, an.y - s * 0.35f, s * 0.06f, p)
        true
    }
    decal(
        ModType.BOOK_STACK, "Book stack", "A stack of colorful books beside the element, the top one wobbling.",
        listOf(size("Stack size", 0.4f), n("count", "Books", 2, 6, 3, TrackHint.PLAIN), speed("Wobbles", 0, 6, 1), seed()), "Stack base",
    ) { c, p ->
        val an = anchorAt(0.9f, 1f); val s = rad * (0.15f + p("size") * 0.22f); val nb = i("count"); var y = an.y
        for (k in 0 until nb) {
            val bh = s * (0.2f + 0.08f * hash(k, 1)); val bw = s * (1f + 0.3f * hash(k, 2)); val x = an.x + (hash(k, 3) - 0.5f) * s * 0.2f
            val tilt = if (k == nb - 1) dcWob(5f) else (hash(k, 4) - 0.5f) * 4f; val cc = DC_PARTY[(k + (hash(0, 5) * 6).toInt()) % DC_PARTY.size]
            dcTurned(c, tilt, x, y - bh / 2f) {
                val r = RectF(x - bw / 2f, y - bh, x + bw / 2f, y)
                fill(p, 0xFFF4EBD8.toInt()); c.drawRect(r.left + bw * 0.05f, r.top + bh * 0.12f, r.right, r.bottom - bh * 0.12f, p)
                fill(p, cc); c.drawRoundRect(r.left, r.top, r.right - bw * 0.04f, r.top + bh * 0.2f, bh * 0.1f, bh * 0.1f, p); c.drawRoundRect(r.left, r.bottom - bh * 0.2f, r.right - bw * 0.04f, r.bottom, bh * 0.1f, bh * 0.1f, p)
                c.drawRoundRect(r.left, r.top, r.left + bw * 0.1f, r.bottom, bh * 0.1f, bh * 0.1f, p)
                fill(p, mix(cc, -1, 0.5f)); c.drawRect(r.left + bw * 0.3f, r.top + bh * 0.04f, r.left + bw * 0.5f, r.top + bh * 0.16f, p)
            }
            y -= bh
        }
        true
    }
    decal(
        ModType.MAGIC_WAND, "Magic wand", "A star-tipped magic wand waving and leaving sparkles.",
        listOf(size("Wand size", 0.4f), speed("Waves", 1, 8, 2), seed(), lineW(), lineSoft()), "Wand grip",
        listOf(col("color", "Star", 0xFFFFD21A), col("spark", "Sparkles", 0xFFB04DFF)),
    ) { c, p ->
        val an = anchorAt(0.95f, 0.75f); val s = rad * (0.2f + p("size") * 0.3f); val ang = -60f + 25f * osc(sp)
        val rad0 = Math.toRadians((ang - 90f).toDouble()); val tx = an.x + cos(rad0).toFloat() * s; val ty = an.y + sin(rad0).toFloat() * s
        val st = Path()
        for (k in 0 until 8) {
            val q = fr(t * sp * 2f + k / 8f); val a = TAU * hash(k, 1); val d = s * 0.5f * q
            star(st, tx + cos(a) * d, ty + sin(a) * d + q * s * 0.2f, s * 0.06f * (1f - q), 4, 0.3f); fill(p, fade(if (k % 2 == 0) col("spark") else -1, 1f - q)); c.drawPath(st, p)
        }
        dcTurned(c, ang, an.x, an.y) {
            stroke(p, 0xFF2A2A30.toInt(), s * 0.07f); c.drawLine(an.x, an.y, an.x, an.y - s * 0.9f, p)
            stroke(p, -1, s * 0.07f); c.drawLine(an.x, an.y, an.x, an.y - s * 0.15f, p)
        }
        star(st, tx, ty, s * 0.2f, 5, 0.45f, Math.toRadians(ang.toDouble()).toFloat()); dcShape(c, p, st, col("color"), s * 0.03f)
        true
    }
    decal(
        ModType.GIFT_BOX, "Gift box", "A wrapped present with a bow, hopping.",
        listOf(size("Box size", 0.4f), speed("Hops", 0, 8, 2), lineW(), lineSoft()), "Box base",
        listOf(col("color", "Paper", 0xFF2E7DFF), col("ribbon", "Ribbon", 0xFFFF3B5C)),
    ) { c, p ->
        val an = anchorAt(0.88f, 1f); val s = rad * (0.15f + p("size") * 0.2f); val q = if (sp == 0) 0f else fr(sp * t)
        val hop = s * 0.25f * dcBump(q, 0f, 0.35f); val sq = 1f - 0.1f * dcBump(q, 0.35f, 0.5f); val y = an.y - hop
        dcScaled(c, 2f - sq, sq, an.x, an.y) {
            val box = RectF(an.x - s * 0.5f, y - s * 0.75f, an.x + s * 0.5f, y); val lid = RectF(an.x - s * 0.58f, y - s * 0.95f, an.x + s * 0.58f, y - s * 0.72f)
            fill(p, col("color")); c.drawRect(box, p); fill(p, mix(col("color"), -1, 0.1f)); c.drawRect(lid, p)
            fill(p, col("ribbon")); c.drawRect(an.x - s * 0.08f, lid.top, an.x + s * 0.08f, box.bottom, p)
            stroke(p, col("ribbon"), s * 0.1f); for (side in DC_SIDES) c.drawOval(an.x + side * s * 0.05f, lid.top - s * 0.25f, an.x + side * s * 0.38f, lid.top + s * 0.02f, p)
            stroke(p, dcInk(col("color")), s * 0.03f); c.drawRect(box, p); c.drawRect(lid, p)
        }
        true
    }
    decal(
        ModType.UMBRELLA, "Umbrella", "An umbrella held over the head with rain bouncing off it.",
        listOf(size("Umbrella size", 0.5f), speed("Rain", 0, 8, 3), seed(), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Canopy", 0xFFE0242B)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = max(bounds.width() * 0.6f, rad * (0.4f + p("size") * 0.4f)); val top = hd.y - s * 0.45f; val cc = col("color")
        if (sp != 0) {
            stroke(p, 0x997FB8FF.toInt(), u * 0.003f)
            for (k in 0 until 14) { val x = hd.x + (hash(k, 1) - 0.5f) * s * 2.2f; val q = fr(sp * t + hash(k, 2)); val y = frame.top + (top - frame.top + s * 0.4f) * q; if (abs(x - hd.x) > s * 0.95f || y < top) c.drawLine(x, y - u * 0.02f, x, y, p) }
        }
        stroke(p, 0xFF333333.toInt(), s * 0.03f); c.drawLine(hd.x, top, hd.x, hd.y + s * 0.15f, p)
        c.drawArc(RectF(hd.x, hd.y + s * 0.05f, hd.x + s * 0.2f, hd.y + s * 0.25f), 0f, 180f, false, p)
        val can = Path(); can.moveTo(hd.x - s, top + s * 0.35f); can.quadTo(hd.x - s, top - s * 0.15f, hd.x, top - s * 0.2f); can.quadTo(hd.x + s, top - s * 0.15f, hd.x + s, top + s * 0.35f)
        for (k in 3 downTo 0) { val x1 = hd.x - s + s * 0.5f * k; can.quadTo(x1 + s * 0.25f, top + s * 0.15f, x1, top + s * 0.35f) }
        can.close(); dcShape(c, p, can, cc, s * 0.02f)
        stroke(p, dcInk(cc, 0.3f), s * 0.015f); for (k in 1..3) c.drawLine(hd.x, top - s * 0.18f, hd.x - s + s * 0.5f * k, top + s * 0.33f, p)
        true
    }
    decal(
        ModType.BOBA_TEA, "Boba tea", "A cup of bubble tea with a big straw, the pearls bobbing.",
        listOf(size("Cup size", 0.4f), speed("Bobs", 0, 6, 1), lineW(), lineSoft()), "Cup base",
        listOf(col("color", "Tea", 0xFFD9B38C), col("straw", "Straw", 0xFFFF6FB5)),
    ) { c, p ->
        val an = anchorAt(0.88f, 1f); val s = rad * (0.12f + p("size") * 0.18f); val top = an.y - s * 1.5f
        stroke(p, col("straw"), s * 0.15f); c.drawLine(an.x + s * 0.05f, an.y - s * 0.2f, an.x + s * 0.3f, top - s * 0.5f, p)
        val cup = Path(); cup.moveTo(an.x - s * 0.55f, top); cup.lineTo(an.x + s * 0.55f, top); cup.lineTo(an.x + s * 0.42f, an.y); cup.lineTo(an.x - s * 0.42f, an.y); cup.close()
        fill(p, 0x66FFFFFF); c.drawPath(cup, p)
        c.save(); c.clipPath(cup); fill(p, col("color")); c.drawRect(an.x - s, top + s * 0.25f, an.x + s, an.y, p)
        fill(p, 0xFF2A1A12.toInt()); for (k in 0 until 9) c.drawCircle(an.x + (k % 5 - 2f) * s * 0.18f + (k / 5) * s * 0.09f, an.y - s * 0.12f - (k / 5) * s * 0.17f + dcWob(s * 0.04f, ph = k * 0.13f), s * 0.08f, p)
        c.restore()
        fill(p, 0xCCFFFFFF.toInt()); c.drawArc(RectF(an.x - s * 0.6f, top - s * 0.35f, an.x + s * 0.6f, top + s * 0.1f), 180f, 180f, true, p)
        stroke(p, 0x66000000, s * 0.03f); c.drawPath(cup, p)
        true
    }
    decal(
        ModType.CARTOON_BOMB, "Cartoon bomb", "A round cartoon bomb with a sizzling fuse that goes BOOM.",
        listOf(size("Bomb size", 0.4f), speed("Booms / loop", 1, 4, 1), lineW(), lineSoft()), "Bomb center",
        listOf(col("color", "Bomb", 0xFF2A2A33)), text = "BOOM!",
    ) { c, p ->
        val an = anchorAt(0.88f, 0.85f); val s = rad * (0.1f + p("size") * 0.16f); val q = fr(sp * t)
        if (q < 0.8f) {
            val fl = 1f - q / 0.8f
            stroke(p, 0xFF8B6B3A.toInt(), s * 0.08f); val fz = Path(); fz.moveTo(an.x + s * 0.5f, an.y - s * 0.75f); fz.quadTo(an.x + s * 0.8f, an.y - s * (0.9f + 0.3f * fl), an.x + s * (0.6f + 0.4f * fl), an.y - s * (1.0f + 0.4f * fl)); c.drawPath(fz, p)
            val ex = an.x + s * (0.6f + 0.4f * fl); val ey = an.y - s * (1.0f + 0.4f * fl); val st = Path(); star(st, ex, ey, s * 0.25f * (0.7f + 0.3f * abs(osc(30))), 6, 0.4f)
            fill(p, 0xFFFFC21A.toInt()); c.drawPath(st, p)
            fill(p, 0xFF555560.toInt()); c.drawRect(an.x + s * 0.3f, an.y - s * 0.9f, an.x + s * 0.6f, an.y - s * 0.65f, p)
            dcBall(c, p, an.x, an.y, s * 0.8f, col("color"))
        } else {
            val bq = (q - 0.8f) / 0.2f; val sc = dcPop(bq, 0.3f); val st = Path()
            star(st, an.x, an.y, s * 1.6f * sc, 12, 0.6f); fill(p, fade(0xFFFF7A1A.toInt(), 1f - bq * 0.5f)); c.drawPath(st, p)
            star(st, an.x, an.y, s * 1.1f * sc, 12, 0.6f, 0.2f); fill(p, fade(0xFFFFE04A.toInt(), 1f - bq * 0.5f)); c.drawPath(st, p)
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, s * 1.8f, s * 0.6f) * sc, 0xFFE0242B.toInt(), -1)
        }
        true
    }
    decal(
        ModType.DUMBBELL, "Dumbbell", "A dumbbell being lifted up and down: gains!",
        listOf(size("Weight size", 0.4f), speed("Reps", 1, 8, 2), lineW(), lineSoft()), "Grip",
        listOf(col("color", "Plates", 0xFF2A2A33)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.5f); val s = rad * (0.12f + p("size") * 0.2f); val y = an.y - s * 0.6f * (0.5f + 0.5f * osc(sp))
        stroke(p, 0xFFB8BEC8.toInt(), s * 0.12f); c.drawLine(an.x - s * 0.7f, y, an.x + s * 0.7f, y, p)
        for (side in DC_SIDES) {
            fill(p, col("color")); c.drawRoundRect(an.x + side * s * 0.45f - s * 0.12f, y - s * 0.4f, an.x + side * s * 0.45f + s * 0.12f, y + s * 0.4f, s * 0.05f, s * 0.05f, p)
            c.drawRoundRect(an.x + side * s * 0.65f - s * 0.08f, y - s * 0.28f, an.x + side * s * 0.65f + s * 0.08f, y + s * 0.28f, s * 0.04f, s * 0.04f, p)
        }
        true
    }
    decal(
        ModType.MAGNIFIER_GLASS, "Magnifying glass", "A magnifying glass sweeping across the element, investigating.",
        listOf(size("Glass size", 0.4f), speed("Sweeps", 0, 4, 1), lineW(), lineSoft()), "Center",
        listOf(col("color", "Handle", 0xFF6B3E1A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.45f); val r = rad * (0.15f + p("size") * 0.25f)
        val x = ce.x + (if (sp == 0) 0f else bounds.width() * 0.3f * osc(sp)); val y = ce.y + (if (sp == 0) 0f else bounds.height() * 0.1f * osc(sp * 2, 0.25f))
        fill(p, 0x33BDE6FF); c.drawCircle(x, y, r, p)
        fill(p, 0x66FFFFFF); c.drawArc(RectF(x - r * 0.75f, y - r * 0.75f, x + r * 0.75f, y + r * 0.75f), 200f, 60f, true, p)
        stroke(p, 0xFFB8BEC8.toInt(), r * 0.14f); c.drawCircle(x, y, r, p)
        stroke(p, col("color"), r * 0.22f); c.drawLine(x + r * 0.78f, y + r * 0.78f, x + r * 1.6f, y + r * 1.6f, p)
        true
    }
    decal(
        ModType.BOUQUET, "Bouquet", "A bouquet of flowers held in front, wrapped in paper.",
        listOf(size("Bouquet size", 0.4f), speed("Sways", 0, 4, 1), lineW(), lineSoft()), "Wrap bottom",
        listOf(col("color", "Wrap", 0xFFF6E6C8), col("a", "Flowers", 0xFFFF6F91), col("b", "More flowers", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.3f, 1.02f); val s = rad * (0.18f + p("size") * 0.25f)
        dcTurned(c, -10f + dcWob(5f), an.x, an.y) {
            val top = an.y - s * 1.2f
            for (k in 0 until 7) {
                val a = PIF * (1.1f + 0.8f * k / 6f); val x = an.x + cos(a) * s * 0.45f; val y = top + sin(a) * s * 0.35f + s * 0.1f
                stroke(p, 0xFF3E9B4F.toInt(), s * 0.03f); c.drawLine(an.x, an.y - s * 0.3f, x, y, p)
                dcFlower(c, p, x, y, s * 0.2f, if (k % 2 == 0) col("a") else col("b"), 0xFFFFF2B3.toInt(), k * 0.4f)
            }
            fill(p, 0xFF3E9B4F.toInt()); for (side in DC_SIDES) c.drawOval(an.x + side * s * 0.15f - s * 0.12f, top + s * 0.1f, an.x + side * s * 0.15f + s * 0.12f, top + s * 0.55f, p)
            val wrap = dcPoly(Path(), an.x - s * 0.55f, top + s * 0.25f, an.x + s * 0.55f, top + s * 0.25f, an.x + s * 0.12f, an.y, an.x - s * 0.12f, an.y)
            dcShape(c, p, wrap, col("color"), s * 0.03f)
            fill(p, col("a")); c.drawCircle(an.x, an.y - s * 0.4f, s * 0.08f, p)
        }
        true
    }
    decal(
        ModType.GLOW_STICKS, "Glow sticks", "Neon glow sticks waving around the element like at a concert.",
        listOf(n("count", "Sticks", 1, 6, 2, TrackHint.PLAIN), size("Stick size", 0.4f), speed("Waves", 1, 8, 2), seed(), lineW(), lineSoft()), "Center",
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val l = rad * (0.15f + p("size") * 0.25f); val ns = i("count")
        for (k in 0 until ns) {
            val sd = if (k % 2 == 0) -1f else 1f; val x = ce.x + sd * (bounds.width() * 0.55f + l * 0.3f * (k / 2)); val y = ce.y + (hash(k, 1) - 0.4f) * bounds.height() * 0.6f
            val cc = DC_PARTY[(k * 2 + (hash(k, 2) * 6).toInt()) % DC_PARTY.size]; val ang = sd * 25f * osc(sp, hash(k, 3))
            dcTurned(c, ang, x, y + l * 0.5f) {
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, y, l * 1.1f, intArrayOf(fade(cc, 0.5f), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
                c.drawCircle(x, y, l * 1.1f, p); p.shader = null
                stroke(p, cc, l * 0.16f); c.drawLine(x, y - l * 0.5f, x, y + l * 0.5f, p)
                stroke(p, mix(cc, -1, 0.7f), l * 0.06f); c.drawLine(x, y - l * 0.45f, x, y + l * 0.45f, p)
            }
        }
        true
    }
    decal(
        ModType.ALARM_CLOCK, "Alarm clock", "A ringing alarm clock rattling beside the element.",
        listOf(size("Clock size", 0.4f), speed("Rattles", 0, 16, 8), lineW(), lineSoft()), "Clock center",
        listOf(col("color", "Clock", 0xFFE0242B)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.15f); val r = rad * (0.09f + p("size") * 0.15f); val sh = if (sp == 0) 0f else 8f * osc(sp)
        dcTurned(c, sh, an.x, an.y + r) {
            stroke(p, 0xFF333333.toInt(), r * 0.12f); for (side in DC_SIDES) c.drawLine(an.x + side * r * 0.5f, an.y + r * 0.8f, an.x + side * r * 0.75f, an.y + r * 1.15f, p)
            fill(p, 0xFFC9CED6.toInt()); for (side in DC_SIDES) c.drawArc(RectF(an.x + side * r * 0.75f - r * 0.4f, an.y - r * 1.25f, an.x + side * r * 0.75f + r * 0.4f, an.y - r * 0.45f), 180f, 180f, true, p)
            dcBall(c, p, an.x, an.y, r, col("color")); fill(p, -1); c.drawCircle(an.x, an.y, r * 0.78f, p)
            stroke(p, DC_BLACK, r * 0.08f); c.drawLine(an.x, an.y, an.x, an.y - r * 0.55f, p); c.drawLine(an.x, an.y, an.x + r * 0.38f, an.y + r * 0.1f, p)
        }
        if (sp != 0) { stroke(p, 0xFF333333.toInt(), r * 0.08f); for (side in DC_SIDES) for (k in 1..2) c.drawArc(RectF(an.x - r * (1.2f + 0.3f * k), an.y - r * (1.2f + 0.3f * k), an.x + r * (1.2f + 0.3f * k), an.y + r * (1.2f + 0.3f * k)), if (side < 0f) 200f else -20f, if (side < 0f) -40f else 40f, false, p) }
        true
    }
}

// ---- symbols & icons -----------------------------------------------------------------------------

/** A glossy round icon backing used by several symbols: drawn at ([x], [y]) with radius [r]. */
private fun Gx.dcBadgeBack(c: android.graphics.Canvas, p: android.graphics.Paint, x: Float, y: Float, r: Float, cc: Int) {
    fill(p, 0x33000000); c.drawCircle(x + r * 0.05f, y + r * 0.08f, r, p)
    fill(p, cc); c.drawCircle(x, y, r, p)
    stroke(p, -1, r * 0.08f); c.drawCircle(x, y, r * 0.92f, p)
}

private fun GenReg.symbolDecals6() {
    decal(
        ModType.PEACE_SIGN, "Peace sign", "A peace sign badge spinning slowly beside the head.",
        listOf(size("Sign size", 0.4f), speed("Spins", 0, 4, 1), lineW(), lineSoft()), "Sign center", listOf(col("color", "Sign", 0xFF3DDC5A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val r = rad * (0.08f + p("size") * 0.15f)
        dcBadgeBack(c, p, an.x, an.y, r, col("color"))
        dcTurned(c, 360f * sp * t, an.x, an.y) {
            stroke(p, -1, r * 0.12f); c.drawCircle(an.x, an.y, r * 0.65f, p); c.drawLine(an.x, an.y - r * 0.65f, an.x, an.y + r * 0.65f, p)
            c.drawLine(an.x, an.y, an.x - r * 0.46f, an.y + r * 0.46f, p); c.drawLine(an.x, an.y, an.x + r * 0.46f, an.y + r * 0.46f, p)
        }
        true
    }
    decal(
        ModType.YIN_YANG, "Yin yang", "A turning yin-yang symbol beside the head.",
        listOf(size("Symbol size", 0.4f), speed("Turns", 0, 4, 1), lineW(), lineSoft()), "Symbol center",
        listOf(col("a", "Dark", 0xFF1A1A1A), col("b", "Light", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val r = rad * (0.08f + p("size") * 0.15f); val a = col("a"); val b = col("b")
        dcTurned(c, 360f * sp * t, an.x, an.y) {
            fill(p, b); c.drawCircle(an.x, an.y, r, p)
            fill(p, a); c.drawArc(RectF(an.x - r, an.y - r, an.x + r, an.y + r), 90f, 180f, true, p)
            c.drawCircle(an.x, an.y + r * 0.5f, r * 0.5f, p); fill(p, b); c.drawCircle(an.x, an.y - r * 0.5f, r * 0.5f, p)
            fill(p, a); c.drawCircle(an.x, an.y - r * 0.5f, r * 0.14f, p); fill(p, b); c.drawCircle(an.x, an.y + r * 0.5f, r * 0.14f, p)
            stroke(p, a, r * 0.05f); c.drawCircle(an.x, an.y, r, p)
        }
        true
    }
    decal(
        ModType.INFINITY_SIGN, "Infinity", "An infinity loop with a glowing dot racing around it.",
        listOf(size("Sign size", 0.4f), speed("Laps", 0, 4, 1), lineW(), lineSoft()), "Sign center", listOf(col("color", "Loop", 0xFFB04DFF)),
    ) { c, p ->
        val an = anchorAt(0.5f, -0.08f); val s = rad * (0.15f + p("size") * 0.25f); val np = 64; val xs = FloatArray(np + 1); val ys = FloatArray(np + 1)
        for (k in 0..np) { val a = TAU * k / np; val d = 1f + sin(a) * sin(a); xs[k] = an.x + s * cos(a) / d; ys[k] = an.y + s * sin(a) * cos(a) / d }
        val path = Path(); path.moveTo(xs[0], ys[0]); for (k in 1..np) path.lineTo(xs[k], ys[k])
        stroke(p, col("color"), s * 0.12f); c.drawPath(path, p)
        if (sp != 0) { val k = (fr(sp * t) * np).toInt(); fill(p, -1); c.drawCircle(xs[k], ys[k], s * 0.09f, p) }
        true
    }
    decal(
        ModType.MAP_PIN, "Map pin", "A map location pin dropping in and bouncing above the head.",
        listOf(size("Pin size", 0.4f), speed("Drops / loop", 0, 4, 1)), "Pin tip",
        listOf(col("color", "Pin", 0xFFE0242B)),
    ) { c, p ->
        val hd = anchorAt(0.5f, -0.02f); val s = rad * (0.08f + p("size") * 0.15f); val q = if (sp == 0) 1f else fr(sp * t)
        val dy = if (sp == 0) 0f else -rad * 0.6f * (1f - sm(0f, 0.25f, q)) - s * 0.3f * dcBump(q, 0.25f, 0.4f)
        val y = hd.y + dy
        fill(p, 0x33000000); c.drawOval(hd.x - s * 0.4f, hd.y - s * 0.1f, hd.x + s * 0.4f, hd.y + s * 0.1f, p)
        val pin = Path(); pin.moveTo(hd.x, y); pin.cubicTo(hd.x - s * 0.4f, y - s * 0.6f, hd.x - s * 0.8f, y - s * 1.0f, hd.x - s * 0.8f, y - s * 1.5f)
        pin.arcTo(RectF(hd.x - s * 0.8f, y - s * 2.3f, hd.x + s * 0.8f, y - s * 0.7f), 180f, 180f, false)
        pin.cubicTo(hd.x + s * 0.8f, y - s * 1.0f, hd.x + s * 0.4f, y - s * 0.6f, hd.x, y); pin.close()
        dcShape(c, p, pin, col("color"), s * 0.06f)
        fill(p, -1); c.drawCircle(hd.x, y - s * 1.5f, s * 0.3f, p)
        true
    }
    decal(
        ModType.HASHTAG, "Hashtag", "A big hashtag with your tag text beside it.",
        listOf(size("Size", 0.4f), speed("Bounces", 0, 4, 1), lineW(), lineSoft()), "Tag center",
        listOf(col("color", "Color", 0xFF2E7DFF)), text = "mood",
    ) { c, p ->
        val an = anchorAt(0.5f, 1.08f); val txt = m.text; val ts = rad * (0.1f + p("size") * 0.15f) * (if (sp == 0) 1f else 1f + 0.06f * pulse())
        val tw = dcTextW(p, txt, ts); val hs = ts * 0.9f; val x0 = an.x - (tw + hs * 1.2f) / 2f; val hx = x0 + hs * 0.5f
        stroke(p, col("color"), hs * 0.14f)
        for (side in DC_SIDES) { c.drawLine(hx + side * hs * 0.18f + hs * 0.08f, an.y - hs * 0.5f, hx + side * hs * 0.18f - hs * 0.08f, an.y + hs * 0.5f, p); c.drawLine(hx - hs * 0.45f, an.y + side * hs * 0.18f, hx + hs * 0.45f, an.y + side * hs * 0.18f, p) }
        if (txt.isNotEmpty()) text(c, p, txt, x0 + hs * 1.2f + tw / 2f, an.y, ts, col("color"), -1)
        true
    }
    decal(
        ModType.BIG_NOTE, "Music note", "A big bouncing music note beside the head.",
        listOf(size("Note size", 0.4f), speed("Bounces", 0, 8, 2), lineW(), lineSoft()), "Note center",
        listOf(col("color", "Note", 0xFF7B4DFF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val s = rad * (0.12f + p("size") * 0.2f); val y = an.y - (if (sp == 0) 0f else s * 0.2f * abs(sin(PIF * sp * t)))
        dcTurned(c, if (sp == 0) 0f else 8f * osc(sp), an.x, y) {
            val cc = col("color"); fill(p, cc)
            for (k in 0..1) { val x = an.x - s * 0.35f + k * s * 0.7f; dcTurned(c, -20f, x, y + s * 0.4f) { c.drawOval(x - s * 0.22f, y + s * 0.28f, x + s * 0.22f, y + s * 0.52f, p) } }
            stroke(p, cc, s * 0.08f); c.drawLine(an.x - s * 0.17f, y + s * 0.38f, an.x - s * 0.17f, y - s * 0.5f, p); c.drawLine(an.x + s * 0.53f, y + s * 0.38f, an.x + s * 0.53f, y - s * 0.5f, p)
            fill(p, cc); c.drawPath(dcPoly(Path(), an.x - s * 0.21f, y - s * 0.5f, an.x + s * 0.57f, y - s * 0.5f, an.x + s * 0.57f, y - s * 0.3f, an.x - s * 0.21f, y - s * 0.3f), p)
        }
        true
    }
    decal(
        ModType.BOLT_ICON, "Lightning bolt", "A big lightning bolt icon with a crackling glow.",
        listOf(size("Bolt size", 0.4f), speed("Crackles", 0, 8, 3)), "Bolt center",
        listOf(col("color", "Bolt", 0xFFFFD21A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.15f); val s = rad * (0.12f + p("size") * 0.2f); val gl = if (sp == 0) 0.6f else 0.4f + 0.6f * abs(osc(sp * 2))
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(an.x, an.y, s * 1.3f, intArrayOf(fade(col("color"), 0.6f * gl), fade(col("color"), 0f)), null, Shader.TileMode.CLAMP)
        c.drawCircle(an.x, an.y, s * 1.3f, p); p.shader = null
        val bolt = dcPoly(Path(), an.x + s * 0.15f, an.y - s * 0.9f, an.x - s * 0.5f, an.y + s * 0.1f, an.x - s * 0.05f, an.y + s * 0.1f, an.x - s * 0.2f, an.y + s * 0.9f, an.x + s * 0.5f, an.y - s * 0.15f, an.x + s * 0.05f, an.y - s * 0.15f)
        dcShape(c, p, bolt, col("color"), s * 0.06f)
        true
    }
    decal(
        ModType.SKULL_ICON, "Skull", "A cute cartoon skull beside the head, its jaw chattering.",
        listOf(size("Skull size", 0.4f), speed("Chatters", 0, 8, 3), lineW(), lineSoft()), "Skull center",
        listOf(col("color", "Bone", 0xFFF4F1E8)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val s = rad * (0.1f + p("size") * 0.16f); val jaw = if (sp == 0) 0f else s * 0.08f * abs(osc(sp))
        val cc = col("color"); val ink = 0xFF2A2A30.toInt()
        fill(p, cc); c.drawRoundRect(an.x - s * 0.4f, an.y + s * 0.2f + jaw, an.x + s * 0.4f, an.y + s * 0.6f + jaw, s * 0.1f, s * 0.1f, p)
        stroke(p, ink, s * 0.05f); c.drawRoundRect(an.x - s * 0.4f, an.y + s * 0.2f + jaw, an.x + s * 0.4f, an.y + s * 0.6f + jaw, s * 0.1f, s * 0.1f, p)
        for (k in -1..1) c.drawLine(an.x + k * s * 0.18f, an.y + s * 0.35f + jaw, an.x + k * s * 0.18f, an.y + s * 0.6f + jaw, p)
        fill(p, cc); c.drawCircle(an.x, an.y - s * 0.1f, s * 0.6f, p); c.drawRect(an.x - s * 0.4f, an.y + s * 0.1f, an.x + s * 0.4f, an.y + s * 0.35f, p)
        stroke(p, ink, s * 0.05f); c.drawCircle(an.x, an.y - s * 0.1f, s * 0.6f, p)
        fill(p, cc); c.drawRect(an.x - s * 0.37f, an.y + s * 0.05f, an.x + s * 0.37f, an.y + s * 0.33f, p)
        fill(p, ink); for (side in DC_SIDES) c.drawCircle(an.x + side * s * 0.24f, an.y - s * 0.05f, s * 0.16f, p)
        c.drawPath(dcPoly(Path(), an.x, an.y + s * 0.1f, an.x - s * 0.07f, an.y + s * 0.22f, an.x + s * 0.07f, an.y + s * 0.22f), p)
        true
    }
    decal(
        ModType.DIAMOND_ICON, "Diamond", "A faceted gem with a twinkle on its edge.",
        listOf(size("Gem size", 0.4f), speed("Twinkles", 0, 6, 2), lineW(), lineSoft()), "Gem center",
        listOf(col("color", "Gem", 0xFF4FD6FF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.12f); val s = rad * (0.1f + p("size") * 0.18f); val cc = col("color")
        val y = an.y + dcWob(s * 0.08f)
        val gem = dcPoly(Path(), an.x - s * 0.7f, y - s * 0.2f, an.x - s * 0.4f, y - s * 0.55f, an.x + s * 0.4f, y - s * 0.55f, an.x + s * 0.7f, y - s * 0.2f, an.x, y + s * 0.7f)
        dcShape(c, p, gem, cc, s * 0.05f)
        fill(p, mix(cc, -1, 0.45f)); c.drawPath(dcPoly(Path(), an.x - s * 0.4f, y - s * 0.55f, an.x, y - s * 0.2f, an.x - s * 0.7f, y - s * 0.2f), p)
        fill(p, dcInk(cc, 0.2f)); c.drawPath(dcPoly(Path(), an.x, y - s * 0.2f, an.x + s * 0.7f, y - s * 0.2f, an.x, y + s * 0.7f), p)
        stroke(p, dcInk(cc, 0.5f), s * 0.03f); c.drawLine(an.x - s * 0.7f, y - s * 0.2f, an.x + s * 0.7f, y - s * 0.2f, p); c.drawLine(an.x - s * 0.4f, y - s * 0.55f, an.x, y - s * 0.2f, p); c.drawLine(an.x + s * 0.4f, y - s * 0.55f, an.x, y - s * 0.2f, p)
        val tw = if (sp == 0) 1f else dcBump(fr(sp * t), 0f, 0.4f)
        if (tw > 0f) { val st = Path(); star(st, an.x + s * 0.45f, y - s * 0.5f, s * 0.35f * tw, 4, 0.2f); fill(p, -1); c.drawPath(st, p) }
        true
    }
    decal(
        ModType.MOON_ICON, "Crescent moon", "A sleepy crescent moon with closed eyes and a floating Zz.",
        listOf(size("Moon size", 0.4f), speed("Zz", 0, 4, 1), lineW(), lineSoft()), "Moon center",
        listOf(col("color", "Moon", 0xFFFFE07A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val s = rad * (0.1f + p("size") * 0.16f); val cc = col("color")
        val moon = Path(); moon.addCircle(an.x, an.y, s, Path.Direction.CW); val cut = Path(); cut.addCircle(an.x + s * 0.55f, an.y - s * 0.25f, s * 0.85f, Path.Direction.CW); moon.op(cut, Path.Op.DIFFERENCE)
        dcShape(c, p, moon, cc, s * 0.05f)
        stroke(p, dcInk(cc, 0.6f), s * 0.06f); c.drawArc(RectF(an.x - s * 0.65f, an.y - s * 0.05f, an.x - s * 0.35f, an.y + s * 0.15f), 20f, 140f, false, p)
        if (sp != 0) { val q = fr(sp * t); text(c, p, "z", an.x + s * (0.3f + 0.5f * q), an.y - s * (0.3f + 0.9f * q), s * (0.3f + 0.3f * q), fade(-1, 1f - q), fade(DC_BLACK, 1f - q)) }
        true
    }
    decal(
        ModType.FLAME_ICON, "Flame", "A flickering flame icon: this is fire!",
        listOf(size("Flame size", 0.4f), speed("Flickers", 1, 12, 4)), "Flame base",
        listOf(col("a", "Outer", 0xFFFF5A1A), col("b", "Inner", 0xFFFFD21A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.3f); val s = rad * (0.12f + p("size") * 0.2f)
        fun flame(sc: Float, cc: Int, ph: Float) {
            val w = s * 0.5f * sc; val h = s * 1.2f * sc * (1f + 0.08f * osc(sp, ph)); val tip = an.x + s * 0.1f * osc(sp, ph + 0.3f)
            val path = Path(); path.moveTo(an.x, an.y); path.cubicTo(an.x - w * 1.2f, an.y, an.x - w, an.y - h * 0.5f, tip, an.y - h)
            path.cubicTo(an.x + w, an.y - h * 0.5f, an.x + w * 1.2f, an.y, an.x, an.y); path.close(); fill(p, cc); c.drawPath(path, p)
        }
        flame(1f, col("a"), 0f); flame(0.6f, col("b"), 0.2f); flame(0.25f, -1, 0.4f)
        true
    }
    decal(
        ModType.ANCHOR_ICON, "Anchor", "A swinging ship's anchor hanging beside the element.",
        listOf(size("Anchor size", 0.4f), speed("Swings", 0, 4, 1), lineW(), lineSoft()), "Hang point",
        listOf(col("color", "Anchor", 0xFF2A3A5A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0f); val s = rad * (0.12f + p("size") * 0.2f); val cc = col("color")
        dcTurned(c, dcWob(12f), an.x, an.y) {
            val y = an.y + s * 0.8f
            stroke(p, 0xFF9AA3AE.toInt(), s * 0.05f); c.drawLine(an.x, an.y, an.x, y - s * 0.4f, p)
            stroke(p, cc, s * 0.12f); c.drawCircle(an.x, y - s * 0.3f, s * 0.12f, p); c.drawLine(an.x, y - s * 0.18f, an.x, y + s * 0.8f, p)
            c.drawLine(an.x - s * 0.3f, y, an.x + s * 0.3f, y, p); c.drawArc(RectF(an.x - s * 0.55f, y + s * 0.1f, an.x + s * 0.55f, y + s * 0.85f), 20f, 140f, false, p)
            fill(p, cc); for (side in DC_SIDES) c.drawPath(dcPoly(Path(), an.x + side * s * 0.6f, y + s * 0.35f, an.x + side * s * 0.4f, y + s * 0.42f, an.x + side * s * 0.6f, y + s * 0.55f), p)
        }
        true
    }
    decal(
        ModType.LOCK_ICON, "Padlock", "A padlock that clicks shut and opens again.",
        listOf(size("Lock size", 0.4f), speed("Clicks / loop", 0, 4, 1), lineW(), lineSoft()), "Lock center",
        listOf(col("color", "Lock", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.12f); val s = rad * (0.1f + p("size") * 0.16f); val q = if (sp == 0) 1f else fr(sp * t)
        val shut = sm(0.2f, 0.3f, q) * (1f - sm(0.8f, 0.9f, q)); val lift = s * 0.3f * (1f - shut)
        stroke(p, 0xFF9AA3AE.toInt(), s * 0.15f); c.drawArc(RectF(an.x - s * 0.35f, an.y - s * 0.75f - lift, an.x + s * 0.35f, an.y - s * 0.05f - lift), 180f, 180f, false, p)
        c.drawLine(an.x + s * 0.35f, an.y - s * 0.4f - lift, an.x + s * 0.35f, an.y - lift, p); c.drawLine(an.x - s * 0.35f, an.y - s * 0.4f - lift, an.x - s * 0.35f, an.y - s * 0.4f * shut, p)
        val body = Path(); body.addRoundRect(RectF(an.x - s * 0.55f, an.y - s * 0.3f, an.x + s * 0.55f, an.y + s * 0.5f), s * 0.12f, s * 0.12f, Path.Direction.CW)
        dcShape(c, p, body, col("color"), s * 0.05f)
        fill(p, dcInk(col("color"), 0.6f)); c.drawCircle(an.x, an.y + s * 0.05f, s * 0.1f, p); c.drawRect(an.x - s * 0.04f, an.y + s * 0.05f, an.x + s * 0.04f, an.y + s * 0.28f, p)
        true
    }
    decal(
        ModType.BROKEN_HEART, "Broken heart", "A heart that cracks and splits in two.",
        listOf(size("Heart size", 0.4f), speed("Breaks / loop", 0, 4, 1)), "Heart center",
        listOf(col("color", "Heart", 0xFFE0242B)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val s = rad * (0.1f + p("size") * 0.16f); val q = if (sp == 0) 0.6f else fr(sp * t)
        val sp0 = sm(0.3f, 0.5f, q) * (1f - sm(0.9f, 1f, q)); val hp = Path(); heart(hp, an.x, an.y, s)
        val crack = Path(); crack.moveTo(an.x, an.y - s * 2f); crack.lineTo(an.x, an.y - s * 0.6f); crack.lineTo(an.x - s * 0.2f, an.y - s * 0.2f); crack.lineTo(an.x + s * 0.15f, an.y + s * 0.2f); crack.lineTo(an.x - s * 0.1f, an.y + s * 0.6f); crack.lineTo(an.x, an.y + s * 2f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val half = Path(crack); if (ix == 0) { half.lineTo(an.x - s * 3f, an.y + s * 2f); half.lineTo(an.x - s * 3f, an.y - s * 2f) } else { half.lineTo(an.x + s * 3f, an.y + s * 2f); half.lineTo(an.x + s * 3f, an.y - s * 2f) }
            half.close(); val piece = Path(hp); piece.op(half, Path.Op.INTERSECT)
            dcTurned(c, side * 18f * sp0, an.x, an.y + s * 0.6f) { c.save(); c.translate(side * s * 0.25f * sp0, s * 0.1f * sp0); dcShape(c, p, piece, col("color"), s * 0.05f); c.restore() }
        }
        true
    }
    decal(
        ModType.HAZARD_SIGN, "Hazard sign", "A yellow warning triangle with an exclamation mark, flashing.",
        listOf(size("Sign size", 0.4f), speed("Flashes", 0, 8, 2), lineW(), lineSoft()), "Sign center",
        listOf(col("color", "Sign", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.12f); val s = rad * (0.12f + p("size") * 0.2f); val a = if (sp == 0) 1f else 0.6f + 0.4f * pulse(sp * 2)
        val tri = Path(); tri.moveTo(an.x, an.y - s * 0.7f); tri.lineTo(an.x + s * 0.75f, an.y + s * 0.6f); tri.lineTo(an.x - s * 0.75f, an.y + s * 0.6f); tri.close()
        p.reset(); p.isAntiAlias = true; p.style = android.graphics.Paint.Style.FILL_AND_STROKE; p.strokeJoin = android.graphics.Paint.Join.ROUND; p.strokeWidth = s * 0.25f; p.color = 0xFF1A1A1A.toInt(); c.drawPath(tri, p)
        p.strokeWidth = s * 0.1f; p.color = fade(col("color"), a); c.drawPath(tri, p)
        stroke(p, 0xFF1A1A1A.toInt(), s * 0.14f); c.drawLine(an.x, an.y - s * 0.25f, an.x, an.y + s * 0.15f, p); c.drawPoint(an.x, an.y + s * 0.38f, p)
        true
    }
    decal(
        ModType.EYE_ICON, "Watching eye", "A big cartoon eye that looks around and blinks.",
        listOf(size("Eye size", 0.4f), speed("Looks", 0, 4, 1), lineW(), lineSoft()), "Eye center",
        listOf(col("color", "Iris", 0xFF2E7DFF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val s = rad * (0.1f + p("size") * 0.18f); val q = if (sp == 0) 0.3f else fr(sp * t)
        val open = 1f - dcBump(q, 0.88f, 0.96f); val lx = s * 0.3f * osc(sp.coerceAtLeast(1)); val ly = s * 0.1f * osc(sp.coerceAtLeast(1) * 2, 0.2f)
        val eye = Path(); eye.moveTo(an.x - s, an.y); eye.quadTo(an.x, an.y - s * 0.9f * open, an.x + s, an.y); eye.quadTo(an.x, an.y + s * 0.9f * open, an.x - s, an.y); eye.close()
        fill(p, -1); c.drawPath(eye, p)
        c.save(); c.clipPath(eye); dcBall(c, p, an.x + lx, an.y + ly, s * 0.42f, col("color")); fill(p, DC_BLACK); c.drawCircle(an.x + lx, an.y + ly, s * 0.2f, p)
        fill(p, -1); c.drawCircle(an.x + lx - s * 0.1f, an.y + ly - s * 0.1f, s * 0.08f, p); c.restore()
        stroke(p, DC_BLACK, s * 0.07f); c.drawPath(eye, p)
        true
    }
    decal(
        ModType.BULLSEYE, "Bullseye", "A target with an arrow thunking into the middle.",
        listOf(size("Target size", 0.4f), speed("Shots / loop", 0, 4, 1), lineW(), lineSoft()), "Target center",
        listOf(col("color", "Rings", 0xFFE0242B)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val r = rad * (0.1f + p("size") * 0.18f); val q = if (sp == 0) 1f else fr(sp * t)
        for (k in 4 downTo 0) { fill(p, if (k % 2 == 0) col("color") else -1); c.drawCircle(an.x, an.y, r * (k + 1) / 5f, p) }
        stroke(p, dcInk(col("color")), r * 0.04f); c.drawCircle(an.x, an.y, r, p)
        val fl = sm(0f, 0.25f, q); val ax = an.x + (1f - fl) * rad * 1.5f; val ay = an.y - (1f - fl) * rad * 0.6f; val wob = if (fl >= 1f) 6f * sin(TAU * 6f * q) * (1f - sm(0.25f, 0.6f, q)) else 0f
        dcTurned(c, -22f + wob, ax, ay) {
            stroke(p, 0xFF8B5A2B.toInt(), r * 0.07f); c.drawLine(ax, ay, ax + r * 1.4f, ay, p)
            fill(p, 0xFFFF6FB5.toInt()); for (side in DC_SIDES) c.drawPath(dcPoly(Path(), ax + r * 1.1f, ay, ax + r * 1.45f, ay + side * r * 0.2f, ax + r * 1.5f, ay), p)
        }
        true
    }
}

// ---- holidays & seasons --------------------------------------------------------------------------

private fun GenReg.seasonDecals6() {
    decal(
        ModType.JACK_O_LANTERN, "Jack-o'-lantern", "A carved pumpkin with a flickering candle glow inside.",
        listOf(size("Pumpkin size", 0.4f), speed("Flickers", 1, 12, 4), lineW(), lineSoft()), "Pumpkin base",
        listOf(col("color", "Pumpkin", 0xFFFF7A1A), col("glow", "Glow", 0xFFFFE04A)),
    ) { c, p ->
        val an = anchorAt(0.88f, 1f); val s = rad * (0.15f + p("size") * 0.22f); val cy = an.y - s * 0.55f; val cc = col("color")
        val gl = 0.7f + 0.3f * abs(osc(sp)) * abs(osc(sp * 3, 0.2f))
        fill(p, 0xFF3E7B2A.toInt()); c.drawRoundRect(an.x - s * 0.07f, cy - s * 0.75f, an.x + s * 0.09f, cy - s * 0.45f, s * 0.04f, s * 0.04f, p)
        for (k in DC_SIDES) { fill(p, dcInk(cc, 0.12f)); c.drawOval(an.x + k * s * 0.3f - s * 0.38f, cy - s * 0.52f, an.x + k * s * 0.3f + s * 0.38f, cy + s * 0.52f, p) }
        fill(p, cc); c.drawOval(an.x - s * 0.35f, cy - s * 0.55f, an.x + s * 0.35f, cy + s * 0.55f, p)
        stroke(p, dcInk(cc, 0.3f), s * 0.03f); for (k in DC_SIDES) c.drawOval(an.x + k * s * 0.3f - s * 0.38f, cy - s * 0.52f, an.x + k * s * 0.3f + s * 0.38f, cy + s * 0.52f, p)
        val g = fade(col("glow"), gl)
        fill(p, g); for (side in DC_SIDES) c.drawPath(dcPoly(Path(), an.x + side * s * 0.32f, cy - s * 0.08f, an.x + side * s * 0.12f, cy - s * 0.08f, an.x + side * s * 0.22f, cy - s * 0.28f), p)
        c.drawPath(dcPoly(Path(), an.x, cy + s * 0.02f, an.x - s * 0.06f, cy + s * 0.1f, an.x + s * 0.06f, cy + s * 0.1f), p)
        val mouth = Path(); mouth.moveTo(an.x - s * 0.45f, cy + s * 0.15f); mouth.quadTo(an.x, cy + s * 0.55f, an.x + s * 0.45f, cy + s * 0.15f)
        mouth.lineTo(an.x + s * 0.25f, cy + s * 0.22f); mouth.lineTo(an.x + s * 0.15f, cy + s * 0.15f); mouth.lineTo(an.x, cy + s * 0.25f); mouth.lineTo(an.x - s * 0.15f, cy + s * 0.15f); mouth.lineTo(an.x - s * 0.25f, cy + s * 0.22f); mouth.close()
        c.drawPath(mouth, p)
        true
    }
    decal(
        ModType.WITCH_HAT, "Witch hat", "A pointy witch hat with a buckle, its tip bending.",
        hatParams("Hat size", -8f) + listOf(lineW(), lineSoft()), "Head top",
        listOf(col("color", "Hat", 0xFF3A2A5A), col("band", "Band", 0xFFB04DFF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.02f); val s = rad * (0.3f + p("size") * 0.4f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val bend = dcWob(s * 0.12f)
            fill(p, cc); c.drawOval(hd.x - s * 0.75f, hd.y - s * 0.12f, hd.x + s * 0.75f, hd.y + s * 0.12f, p)
            val cone = Path(); cone.moveTo(hd.x - s * 0.38f, hd.y); cone.quadTo(hd.x - s * 0.2f, hd.y - s * 0.7f, hd.x + s * 0.25f + bend, hd.y - s * 1.1f)
            cone.quadTo(hd.x + s * 0.05f, hd.y - s * 0.6f, hd.x + s * 0.38f, hd.y); cone.close(); fill(p, cc); c.drawPath(cone, p)
            fill(p, col("band")); c.drawRect(hd.x - s * 0.37f, hd.y - s * 0.17f, hd.x + s * 0.37f, hd.y - s * 0.03f, p)
            stroke(p, 0xFFFFC21A.toInt(), s * 0.03f); c.drawRect(hd.x - s * 0.08f, hd.y - s * 0.19f, hd.x + s * 0.08f, hd.y - s * 0.01f, p)
        }
        true
    }
    decal(
        ModType.SPIDER_WEB, "Spider web", "A spooky cobweb stretched across the top corner.",
        listOf(size("Web size", 0.5f), b("right", "Right corner", false), speed("Sways", 0, 4, 1), lineW(), lineSoft()), null,
        listOf(col("color", "Web", 0xCCFFFFFF)),
    ) { c, p ->
        val right = i("right") == 1; val cx = if (right) bounds.right else bounds.left; val cy = bounds.top; val sx = if (right) -1f else 1f
        val r = rad * (0.4f + p("size") * 0.6f); val sw = dcWob(r * 0.02f)
        stroke(p, col("color"), u * 0.0025f); val spokes = 6
        val ex = FloatArray(spokes); val ey = FloatArray(spokes)
        for (k in 0 until spokes) { val a = PIF / 2f * k / (spokes - 1f); ex[k] = cx + sx * cos(a) * r; ey[k] = cy + sin(a) * r; c.drawLine(cx, cy, ex[k], ey[k], p) }
        for (ring in 1..5) {
            val f0 = ring / 5.5f; val path = Path()
            for (k in 0 until spokes) {
                val x = cx + (ex[k] - cx) * f0; val y = cy + (ey[k] - cy) * f0 + sw * f0
                if (k == 0) path.moveTo(x, y) else { val px0 = cx + (ex[k - 1] - cx) * f0; val py0 = cy + (ey[k - 1] - cy) * f0; path.quadTo((px0 + x) / 2f * 0.9f + cx * 0.1f, (py0 + y) / 2f * 0.9f + cy * 0.1f + sw * f0, x, y) }
            }
            c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.REINDEER_ANTLERS, "Reindeer antlers", "Branching reindeer antlers with a jingle bell.",
        hatParams("Antler size") + listOf(lineW(), lineSoft()), "Head top",
        listOf(col("color", "Antlers", 0xFF8B5A2B), col("bell", "Bell", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.25f + p("size") * 0.35f)
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            stroke(p, col("color"), s * 0.09f)
            for (side in DC_SIDES) {
                val bx = hd.x + side * s * 0.3f; val ang = dcWob(4f)
                dcTurned(c, side * ang, bx, hd.y) {
                    val path = Path(); path.moveTo(bx, hd.y); path.quadTo(bx + side * s * 0.1f, hd.y - s * 0.5f, bx + side * s * 0.45f, hd.y - s * 0.9f); c.drawPath(path, p)
                    c.drawLine(bx + side * s * 0.08f, hd.y - s * 0.35f, bx + side * s * 0.38f, hd.y - s * 0.45f, p)
                    c.drawLine(bx + side * s * 0.2f, hd.y - s * 0.62f, bx + side * s * 0.1f, hd.y - s * 0.92f, p)
                    c.drawLine(bx + side * s * 0.33f, hd.y - s * 0.78f, bx + side * s * 0.6f, hd.y - s * 0.75f, p)
                }
            }
            fill(p, 0xFFE0242B.toInt()); c.drawRoundRect(hd.x - s * 0.5f, hd.y - s * 0.06f, hd.x + s * 0.5f, hd.y + s * 0.06f, s * 0.06f, s * 0.06f, p)
            dcBall(c, p, hd.x, hd.y + s * 0.12f, s * 0.11f, col("bell")); fill(p, DC_BLACK); c.drawCircle(hd.x, hd.y + s * 0.17f, s * 0.025f, p)
        }
        true
    }
    decal(
        ModType.XMAS_LIGHTS, "String lights", "A string of colorful holiday lights draped over the top, twinkling.",
        listOf(n("count", "Bulbs", 5, 24, 11, TrackHint.PLAIN), f("height", "Where", 0f, 1f, 0.05f, TrackHint.HEIGHT), speed("Twinkles", 0, 8, 2), lineW(), lineSoft()), null,
    ) { c, p ->
        val nb = i("count"); val y0 = bounds.top + bounds.height() * p("height"); val x0 = bounds.left - bounds.width() * 0.05f; val x1 = bounds.right + bounds.width() * 0.05f
        val sag = bounds.width() * 0.1f; val bs = u * 0.016f
        fun wy(f: Float) = y0 + sag * 4f * f * (1f - f) * 0.5f + sag * 0.3f * sin(PIF * 3f * f)
        val wire = Path(); wire.moveTo(x0, wy(0f)); for (k in 1..40) wire.lineTo(lerp(x0, x1, k / 40f), wy(k / 40f))
        stroke(p, 0xFF2A3A2A.toInt(), u * 0.003f); c.drawPath(wire, p)
        for (k in 0 until nb) {
            val f = (k + 0.5f) / nb; val x = lerp(x0, x1, f); val y = wy(f); val cc = DC_PARTY[k % DC_PARTY.size]
            val on = sp == 0 || (step(sp * 4) + k) % 3 != 0
            if (on) { p.reset(); p.isAntiAlias = true; p.shader = RadialGradient(x, y + bs * 1.2f, bs * 3f, intArrayOf(fade(cc, 0.6f), fade(cc, 0f)), null, Shader.TileMode.CLAMP); c.drawCircle(x, y + bs * 1.2f, bs * 3f, p); p.shader = null }
            fill(p, 0xFF3A4A3A.toInt()); c.drawRect(x - bs * 0.35f, y, x + bs * 0.35f, y + bs * 0.5f, p)
            fill(p, if (on) mix(cc, -1, 0.2f) else dcInk(cc, 0.5f)); c.drawOval(x - bs * 0.5f, y + bs * 0.4f, x + bs * 0.5f, y + bs * 1.9f, p)
        }
        true
    }
    decal(
        ModType.HOLLY, "Holly", "A sprig of holly leaves and red berries on the corner.",
        listOf(size("Sprig size", 0.4f), speed("Sways", 0, 4, 1), lineW(), lineSoft()), "Sprig center",
        listOf(col("color", "Leaves", 0xFF2E8B3E), col("berry", "Berries", 0xFFE0242B)),
    ) { c, p ->
        val an = anchorAt(0.15f, 0.08f); val s = rad * (0.1f + p("size") * 0.18f)
        dcTurned(c, dcWob(6f), an.x, an.y) {
            for ((k, ang) in floatArrayOf(-35f, 35f, 160f).withIndex()) {
                dcTurned(c, ang, an.x, an.y) {
                    val leaf = Path(); leaf.moveTo(an.x, an.y)
                    for (j in 1..3) { leaf.lineTo(an.x + s * (j - 0.5f) * 0.4f, an.y - s * 0.32f); leaf.lineTo(an.x + s * j * 0.4f, an.y - s * 0.15f) }
                    for (j in 3 downTo 1) { leaf.lineTo(an.x + s * (j - 0.5f) * 0.4f, an.y + s * 0.18f); leaf.lineTo(an.x + s * (j - 1) * 0.4f, an.y + (if (j == 1) 0f else s * 0.05f)) }
                    leaf.close(); dcShape(c, p, leaf, if (k == 2) dcInk(col("color"), 0.1f) else col("color"), s * 0.04f)
                    stroke(p, dcInk(col("color"), 0.4f), s * 0.03f); c.drawLine(an.x, an.y, an.x + s * 1.1f, an.y - s * 0.08f, p)
                }
            }
            for (k in 0..2) dcBall(c, p, an.x + (k - 1) * s * 0.18f, an.y + (if (k == 1) -s * 0.12f else s * 0.05f), s * 0.14f, col("berry"))
        }
        true
    }
    decal(
        ModType.ORNAMENT, "Ornament", "A shiny holiday ornament ball swinging on a hook.",
        listOf(size("Ornament size", 0.4f), speed("Swings", 0, 4, 1), lineW(), lineSoft()), "Hang point",
        listOf(col("color", "Ball", 0xFFE0242B), col("trim", "Trim", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0f); val s = rad * (0.08f + p("size") * 0.14f)
        dcTurned(c, dcWob(15f), an.x, an.y) {
            val by = an.y + s * 2.2f
            stroke(p, 0xFFC9CED6.toInt(), u * 0.002f); c.drawLine(an.x, an.y, an.x, by - s * 1.3f, p)
            fill(p, 0xFFC9CED6.toInt()); c.drawRect(an.x - s * 0.25f, by - s * 1.25f, an.x + s * 0.25f, by - s * 0.9f, p)
            dcBall(c, p, an.x, by, s, col("color"))
            stroke(p, col("trim"), s * 0.12f); c.drawArc(RectF(an.x - s * 0.98f, by - s * 0.45f, an.x + s * 0.98f, by - s * 0.05f), 0f, 180f, false, p)
            fill(p, col("trim")); for (k in -2..2) c.drawCircle(an.x + k * s * 0.35f, by + s * 0.25f, s * 0.07f, p)
        }
        true
    }
    decal(
        ModType.EASTER_EGG, "Easter egg", "A painted Easter egg with zigzags and dots, wobbling.",
        listOf(size("Egg size", 0.4f), speed("Wobbles", 0, 6, 2), lineW(), lineSoft()), "Egg base",
        listOf(col("color", "Egg", 0xFF8FD3FF), col("a", "Stripes", 0xFFFF6FB5), col("b", "Dots", 0xFFFFE04A)),
    ) { c, p ->
        val an = anchorAt(0.88f, 1f); val s = rad * (0.1f + p("size") * 0.16f)
        dcTurned(c, dcWob(10f), an.x, an.y) {
            val egg = Path(); val r = RectF(an.x - s * 0.7f, an.y - s * 1.9f, an.x + s * 0.7f, an.y); egg.addOval(r, Path.Direction.CW)
            fill(p, col("color")); c.drawPath(egg, p)
            c.save(); c.clipPath(egg)
            stroke(p, col("a"), s * 0.12f); for (row in DC_SIDES) { val y = an.y - s * (0.95f + row * 0.4f); val zz = Path(); zz.moveTo(r.left, y); var x = r.left; var k = 0; while (x < r.right) { x += s * 0.2f; zz.lineTo(x, y + (if (k++ % 2 == 0) -s * 0.12f else s * 0.12f)) }; c.drawPath(zz, p) }
            fill(p, col("b")); for (k in -2..2) c.drawCircle(an.x + k * s * 0.3f, an.y - s * 0.95f, s * 0.08f, p)
            c.restore()
            stroke(p, dcInk(col("color"), 0.35f), s * 0.05f); c.drawPath(egg, p)
        }
        true
    }
    decal(
        ModType.HEART_GARLAND, "Heart garland", "A string of little hearts draped across the top, swaying.",
        listOf(n("count", "Hearts", 4, 16, 8, TrackHint.PLAIN), f("height", "Where", 0f, 1f, 0.05f, TrackHint.HEIGHT), speed("Sways", 0, 4, 1), lineW(), lineSoft()), null,
        listOf(col("a", "Hearts", 0xFFFF3D6E), col("b", "Other hearts", 0xFFFFB3C7)),
    ) { c, p ->
        val nh = i("count"); val y0 = bounds.top + bounds.height() * p("height"); val x0 = bounds.left - bounds.width() * 0.05f; val x1 = bounds.right + bounds.width() * 0.05f
        val sag = bounds.width() * 0.12f + dcWob(bounds.width() * 0.015f); val hs = u * 0.022f
        fun wy(f: Float) = y0 + sag * 4f * f * (1f - f)
        val wire = Path(); wire.moveTo(x0, wy(0f)); for (k in 1..30) wire.lineTo(lerp(x0, x1, k / 30f), wy(k / 30f))
        stroke(p, 0xFF8B5A2B.toInt(), u * 0.002f); c.drawPath(wire, p)
        val hp = Path()
        for (k in 0 until nh) { val f = (k + 0.5f) / nh; val x = lerp(x0, x1, f); val y = wy(f) + hs * 0.6f; dcTurned(c, dcWob(10f, ph = k * 0.17f), x, wy(f)) { heart(hp, x, y, hs); fill(p, if (k % 2 == 0) col("a") else col("b")); c.drawPath(hp, p) } }
        true
    }
    decal(
        ModType.BIRTHDAY_CAKE, "Birthday cake", "A layered birthday cake with flickering candles.",
        listOf(size("Cake size", 0.4f), n("count", "Candles", 1, 7, 3, TrackHint.PLAIN), speed("Flickers", 1, 12, 4)), "Cake base",
        listOf(col("color", "Frosting", 0xFFFFB3C7), col("cake", "Cake", 0xFFF4D6A8)),
    ) { c, p ->
        val an = anchorAt(0.85f, 1f); val s = rad * (0.15f + p("size") * 0.22f); val nc = i("count")
        val r = RectF(an.x - s * 0.7f, an.y - s * 0.7f, an.x + s * 0.7f, an.y)
        fill(p, 0xFFE8E8EE.toInt()); c.drawOval(r.left - s * 0.15f, an.y - s * 0.08f, r.right + s * 0.15f, an.y + s * 0.08f, p)
        fill(p, col("cake")); c.drawRect(r, p)
        fill(p, col("color")); c.drawRect(r.left, r.top, r.right, r.top + s * 0.18f, p); c.drawRect(r.left, r.centerY() - s * 0.05f, r.right, r.centerY() + s * 0.05f, p)
        for (k in 0 until 7) c.drawCircle(r.left + s * 0.1f + k * s * 0.2f, r.top + s * 0.18f, s * 0.08f, p)
        for (k in 0 until nc) {
            val x = an.x + (k - (nc - 1) / 2f) * min(s * 0.35f, s * 1.1f / max(1, nc - 1)); val cc = DC_PARTY[k % DC_PARTY.size]
            fill(p, cc); c.drawRect(x - s * 0.04f, r.top - s * 0.35f, x + s * 0.04f, r.top, p)
            val fl = 1f + 0.15f * osc(sp, k * 0.3f); val fp = Path(); dcDrop(fp, x + s * 0.02f * osc(sp * 2, k * 0.2f), r.top - s * 0.48f, s * 0.12f * fl)
            fill(p, 0xFFFFB31A.toInt()); c.drawPath(fp, p)
        }
        true
    }
    decal(
        ModType.PARTY_BLOWER, "Party blower", "A party horn that unrolls with a toot.",
        listOf(size("Blower size", 0.4f), speed("Toots / loop", 1, 6, 2), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Blower", 0xFF2E7DFF)),
    ) { c, p ->
        val an = anchorAt(0.68f, 0.55f); val s = rad * (0.15f + p("size") * 0.25f); val q = fr(sp * t); val ext = dcBump(q, 0f, 0.6f)
        fill(p, 0xFFFFC21A.toInt()); c.drawPath(dcPoly(Path(), an.x, an.y - s * 0.06f, an.x + s * 0.25f, an.y - s * 0.12f, an.x + s * 0.25f, an.y + s * 0.12f, an.x, an.y + s * 0.06f), p)
        val path = Path(); val len = s * (0.25f + 1.2f * ext); path.moveTo(an.x + s * 0.25f, an.y)
        if (ext < 0.8f) { val rr = s * 0.25f * (1f - ext); path.lineTo(an.x + len, an.y); path.addArc(RectF(an.x + len - rr, an.y - rr * 2f, an.x + len + rr, an.y), 90f, -300f) } else path.lineTo(an.x + len, an.y)
        stroke(p, col("color"), s * 0.12f); p.strokeCap = android.graphics.Paint.Cap.BUTT; c.drawPath(path, p)
        if (ext > 0.8f) { stroke(p, 0xFFFF6FB5.toInt(), s * 0.04f); for (k in -1..1) c.drawLine(an.x + len + s * 0.1f, an.y + k * s * 0.08f, an.x + len + s * 0.3f, an.y + k * s * 0.2f, p) }
        true
    }
    decal(
        ModType.FLAG_BUNTING, "Bunting", "Strings of triangle party flags draped across the top.",
        listOf(n("count", "Flags", 4, 20, 9, TrackHint.PLAIN), f("height", "Where", 0f, 1f, 0.02f, TrackHint.HEIGHT), speed("Flutters", 0, 6, 1), lineW(), lineSoft()), null,
    ) { c, p ->
        val nf = i("count"); val y0 = bounds.top + bounds.height() * p("height"); val x0 = bounds.left - bounds.width() * 0.05f; val x1 = bounds.right + bounds.width() * 0.05f
        val sag = bounds.width() * 0.08f; val fw = (x1 - x0) / nf
        fun wy(f: Float) = y0 + sag * 4f * f * (1f - f)
        stroke(p, 0xFF8B5A2B.toInt(), u * 0.002f); val wire = Path(); wire.moveTo(x0, wy(0f)); for (k in 1..30) wire.lineTo(lerp(x0, x1, k / 30f), wy(k / 30f)); c.drawPath(wire, p)
        for (k in 0 until nf) {
            val fa = k / nf.toFloat(); val fb = (k + 1) / nf.toFloat(); val xa = lerp(x0, x1, fa) + fw * 0.06f; val xb = lerp(x0, x1, fb) - fw * 0.06f
            val tip = (xa + xb) / 2f + dcWob(fw * 0.1f, ph = k * 0.21f); val ty = (wy(fa) + wy(fb)) / 2f + fw * 0.95f
            fill(p, DC_PARTY[k % DC_PARTY.size]); c.drawPath(dcPoly(Path(), xa, wy(fa), xb, wy(fb), tip, ty), p)
        }
        true
    }
    decal(
        ModType.FIREWORK_POP, "Firework", "Fireworks bursting in the sky above the element.",
        listOf(n("count", "Bursts", 1, 5, 2, TrackHint.PLAIN), size("Burst size", 0.4f), speed("Bursts / loop", 1, 4, 1), seed(), lineW(), lineSoft()), "Sky",
    ) { c, p ->
        val sky = anchorAt(0.5f, -0.25f); val r0 = rad * (0.2f + p("size") * 0.35f); val nb = i("count")
        for (k in 0 until nb) {
            val q = fr(sp * t + k / nb.toFloat()); val x = sky.x + (hash(k, 1) - 0.5f) * bounds.width() * 1.2f; val y = sky.y + (hash(k, 2) - 0.5f) * rad * 0.4f
            val cc = DC_PARTY[(hash(k, 3) * DC_PARTY.size).toInt() % DC_PARTY.size]
            if (q < 0.3f) { val ry = lerp(bounds.bottom, y, q / 0.3f); stroke(p, fade(0xFFFFE04A.toInt(), 0.8f), u * 0.004f); c.drawLine(x, ry, x, ry + u * 0.03f, p) }
            else {
                val bq = (q - 0.3f) / 0.7f; val rr = r0 * (1f - (1f - bq) * (1f - bq)); val a = 1f - bq
                for (j in 0 until 14) { val ang = TAU * j / 14f; stroke(p, fade(if (j % 2 == 0) cc else -1, a), u * 0.004f); c.drawLine(x + cos(ang) * rr * 0.6f, y + sin(ang) * rr * 0.6f + bq * r0 * 0.15f, x + cos(ang) * rr, y + sin(ang) * rr + bq * r0 * 0.2f, p) }
            }
        }
        true
    }
    decal(
        ModType.LEPRECHAUN_HAT, "Lucky hat", "A green top hat with a gold buckle and a four-leaf clover.",
        hatParams("Hat size", 8f) + listOf(lineW(), lineSoft()), "Head top",
        listOf(col("color", "Hat", 0xFF2E9E4A), col("band", "Band", 0xFF1A1A1A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.02f); val s = rad * (0.28f + p("size") * 0.35f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            fill(p, cc); c.drawOval(hd.x - s * 0.7f, hd.y - s * 0.12f, hd.x + s * 0.7f, hd.y + s * 0.12f, p)
            c.drawPath(dcPoly(Path(), hd.x - s * 0.38f, hd.y, hd.x - s * 0.45f, hd.y - s * 0.8f, hd.x + s * 0.45f, hd.y - s * 0.8f, hd.x + s * 0.38f, hd.y), p)
            fill(p, col("band")); c.drawPath(dcPoly(Path(), hd.x - s * 0.39f, hd.y - s * 0.08f, hd.x - s * 0.41f, hd.y - s * 0.25f, hd.x + s * 0.41f, hd.y - s * 0.25f, hd.x + s * 0.39f, hd.y - s * 0.08f), p)
            stroke(p, 0xFFFFC21A.toInt(), s * 0.04f); c.drawRect(hd.x - s * 0.1f, hd.y - s * 0.26f, hd.x + s * 0.1f, hd.y - s * 0.07f, p)
            val cx = hd.x + s * 0.28f; val cy = hd.y - s * 0.55f
            dcTurned(c, 360f * sp * t * 0.25f, cx, cy) { fill(p, 0xFF7BD66B.toInt()); for (k in 0 until 4) { val a = TAU * k / 4f + PIF / 4f; c.drawCircle(cx + cos(a) * s * 0.07f, cy + sin(a) * s * 0.07f, s * 0.07f, p) } }
        }
        true
    }
    decal(
        ModType.NEW_YEAR_GLASSES, "New Year glasses", "Big party glasses shaped like the year, with sparkles.",
        listOf(size("Glasses size", 0.4f), speed("Sparkles", 0, 8, 2)), "Between the eyes",
        listOf(col("color", "Frames", 0xFFFFC21A)), text = "2027",
    ) { c, p ->
        val an = anchorAt(0.5f, 0.32f); val txt = m.text.ifEmpty { "2027" }.take(6); val s = bounds.width() * (0.18f + p("size") * 0.2f)
        val ts = dcFit(p, txt, s * 2.4f, s * 0.9f)
        text(c, p, txt, an.x, an.y, ts, col("color"), DC_BLACK, mono = true)
        val cw = dcTextW(p, "0", ts); val off = if (txt.length % 2 == 0) 0.5f else 1f
        fill(p, 0x6633AAFF); for (k in DC_SIDES) c.drawCircle(an.x + k * cw * off, an.y, ts * 0.3f, p)
        if (sp != 0) { val st = Path(); for (k in 0 until 4) { val q = fr(sp * t + k / 4f); star(st, an.x + (hash(k, 1) - 0.5f) * s * 2.6f, an.y - ts * (0.6f + 0.4f * hash(k, 2)), ts * 0.2f * dcBump(q, 0f, 0.5f), 4, 0.25f); fill(p, -1); c.drawPath(st, p) } }
        true
    }
    decal(
        ModType.SNOW_CAP, "Snow cap", "A fluffy pile of snow resting on top of the head, with falling flakes.",
        listOf(size("Pile size", 0.5f), speed("Snowfall", 0, 6, 2), seed(), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Snow", 0xFFFFFFFF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.02f); val w = bounds.width() * (0.3f + p("size") * 0.4f); val cc = col("color")
        if (sp != 0) { fill(p, fade(cc, 0.9f)); for (k in 0 until 14) { val q = fr(sp * t * 0.5f + hash(k, 1)); c.drawCircle(hd.x + (hash(k, 2) - 0.5f) * w * 2.5f + sin(TAU * (q * 2f + hash(k, 3))) * u * 0.01f, frame.top + (hd.y - frame.top + w * 0.2f) * q, u * (0.004f + 0.005f * hash(k, 4)), p) } }
        val path = Path(); path.moveTo(hd.x - w / 2f, hd.y + w * 0.05f)
        for (k in 0 until 5) { val x0 = hd.x - w / 2f + w * k / 5f; path.quadTo(x0 + w * 0.1f, hd.y - w * (0.12f + 0.1f * hash(k, 5)) - (if (k == 2) w * 0.08f else 0f), x0 + w / 5f, hd.y - w * 0.02f) }
        path.quadTo(hd.x, hd.y + w * 0.12f, hd.x - w / 2f, hd.y + w * 0.05f); path.close()
        fill(p, cc); c.drawPath(path, p); stroke(p, 0x40507090, u * 0.003f); c.drawPath(path, p)
        true
    }
    decal(
        ModType.PAPER_LANTERN, "Paper lantern", "A glowing red paper lantern with a tassel, swaying.",
        listOf(size("Lantern size", 0.4f), speed("Sways", 0, 4, 1), lineW(), lineSoft()), "Hang point",
        listOf(col("color", "Lantern", 0xFFE0242B), col("trim", "Trim", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0f); val s = rad * (0.12f + p("size") * 0.18f); val cc = col("color")
        dcTurned(c, dcWob(8f), an.x, an.y) {
            val cy = an.y + s * 1.4f
            stroke(p, 0xFF8B5A2B.toInt(), u * 0.002f); c.drawLine(an.x, an.y, an.x, cy - s * 0.75f, p)
            p.reset(); p.isAntiAlias = true; p.shader = RadialGradient(an.x, cy, s * 1.6f, intArrayOf(fade(0xFFFFB31A.toInt(), 0.45f), fade(0xFFFFB31A.toInt(), 0f)), null, Shader.TileMode.CLAMP); c.drawCircle(an.x, cy, s * 1.6f, p); p.shader = null
            p.reset(); p.isAntiAlias = true; p.shader = RadialGradient(an.x, cy, s * 0.9f, mix(cc, 0xFFFFE04A.toInt(), 0.5f), cc, Shader.TileMode.CLAMP)
            c.drawOval(an.x - s * 0.8f, cy - s * 0.65f, an.x + s * 0.8f, cy + s * 0.65f, p); p.shader = null
            stroke(p, dcInk(cc, 0.3f), s * 0.03f); for (k in -2..2) { val w = s * 0.8f * (1f - abs(k) * 0.3f); c.drawOval(an.x - w, cy - s * 0.65f, an.x + w, cy + s * 0.65f, p) }
            fill(p, col("trim")); c.drawRect(an.x - s * 0.4f, cy - s * 0.78f, an.x + s * 0.4f, cy - s * 0.6f, p); c.drawRect(an.x - s * 0.4f, cy + s * 0.6f, an.x + s * 0.4f, cy + s * 0.78f, p)
            stroke(p, col("trim"), s * 0.04f); for (k in -2..2) c.drawLine(an.x + k * s * 0.04f, cy + s * 0.78f, an.x + k * s * 0.06f, cy + s * 1.3f, p)
        }
        true
    }
}
