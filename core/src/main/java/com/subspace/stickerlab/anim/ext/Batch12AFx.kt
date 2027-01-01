package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Frame decorations and particle overlays. The single, frame-anchored ones use the Replace blend and
 * draw the element themselves ([bK12Base]), so a zoomed-out camera does not repeat them in tiles;
 * they use [bK12Span] to go on as far as the camera sees. The scattered ones add to the layer (Over)
 * and repeat with the frame.
 */

/** The element's own picture, drawn by the effects that replace the layer. */
internal fun Gx.bK12Base(c: Canvas, p: Paint? = null) = ctx.layer.draw(c, 0f, 0f, p)

/** True when the element fills the frame (a background): "behind it" would be invisible then. */
internal fun Gx.bK12Big() = bounds.width() >= frame.width() * 0.9f && bounds.height() >= frame.height() * 0.9f

/** The frame and what the camera sees around it. */
internal fun Gx.bK12Span(): RectF = seen ?: frame

/** Which frame-wide columns are in sight (0 = the frame's own), with [margin] px to spare. */
internal fun Gx.bK12Columns(margin: Float): IntRange {
    val f = frame; val s = bK12Span(); val fw = max(1f, f.width())
    return floor((s.left - f.left - margin) / fw).toInt()..floor((s.right - f.left + margin) / fw).toInt()
}

/** A soft round light. */
internal fun Gx.bK12Glow(c: Canvas, p: Paint, x: Float, y: Float, r: Float, color: Int) {
    fill(p, -1)
    p.shader = RadialGradient(x, y, max(1f, r), color, color and 0xFFFFFF, Shader.TileMode.CLAMP)
    c.drawCircle(x, y, max(1f, r), p); p.shader = null
}

private val A12_PASTEL = intArrayOf(0xFFFFE867.toInt(), 0xFFFF9EC4.toInt(), 0xFF9BE8FF.toInt(), 0xFFB8F27A.toInt(), 0xFFFFB86B.toInt())
private val A12_PARTY = intArrayOf(0xFFFF3D7F.toInt(), 0xFF33D6FF.toInt(), 0xFFFFD23D.toInt(), 0xFF7CFF5B.toInt())

/** One small photo print [s] wide, upright around (0, 0). */
private fun Gx.a12Print(c: Canvas, p: Paint, s: Float, k: Int, border: Int) {
    val hh = s * 0.6f
    fill(p, 0x50000000); c.drawRect(-s / 2 + s * 0.04f, -hh + s * 0.05f, s / 2 + s * 0.04f, hh + s * 0.05f, p)
    fill(p, border); c.drawRect(-s / 2, -hh, s / 2, hh, p)
    val l = -s * 0.43f; val r = s * 0.43f; val top = -hh + s * 0.07f; val bot = hh - s * 0.24f
    val hue = hash(k, 31)
    fill(p, fromHsv(hue, 0.45f, 0.95f)); c.drawRect(l, top, r, bot, p)
    fill(p, 0xFFFFF2B0.toInt()); c.drawCircle(l + (r - l) * (0.25f + 0.5f * hash(k, 32)), top + (bot - top) * 0.3f, s * 0.08f, p)
    val path = Path()
    path.moveTo(l, bot); path.lineTo(l + (r - l) * 0.3f, top + (bot - top) * 0.45f); path.lineTo(l + (r - l) * 0.55f, bot - (bot - top) * 0.2f)
    path.lineTo(l + (r - l) * 0.75f, top + (bot - top) * 0.55f); path.lineTo(r, bot); path.close()
    fill(p, fromHsv(hue + 0.4f, 0.55f, 0.55f)); c.drawPath(path, p)
    stroke(p, 0xFF9A9AA6.toInt(), max(1f, s * 0.02f)); c.drawLine(-s * 0.2f, hh - s * 0.11f, s * 0.2f, hh - s * 0.11f, p)
}

/** A folded paper plane pointing right, [s] long. */
private fun Gx.a12Plane(c: Canvas, p: Paint, x: Float, y: Float, s: Float, deg: Float, color: Int) {
    c.save(); c.translate(x, y); c.rotate(deg)
    val path = Path()
    path.moveTo(s * 0.55f, 0f); path.lineTo(-s * 0.45f, -s * 0.38f); path.lineTo(-s * 0.22f, 0f); path.close()
    fill(p, color); c.drawPath(path, p)
    path.reset(); path.moveTo(s * 0.55f, 0f); path.lineTo(-s * 0.45f, s * 0.26f); path.lineTo(-s * 0.22f, 0f); path.close()
    fill(p, mixRgb(color, 0xFF45506A.toInt(), 0.28f)); c.drawPath(path, p)
    path.reset(); path.moveTo(-s * 0.22f, 0f); path.lineTo(-s * 0.34f, s * 0.36f); path.lineTo(s * 0.02f, s * 0.04f); path.close()
    fill(p, mixRgb(color, 0xFF45506A.toInt(), 0.5f)); c.drawPath(path, p)
    stroke(p, 0x90303848.toInt(), max(1f, s * 0.025f))
    path.reset(); path.moveTo(s * 0.55f, 0f); path.lineTo(-s * 0.45f, -s * 0.38f); path.lineTo(-s * 0.22f, 0f)
    path.lineTo(-s * 0.45f, s * 0.26f); path.close(); c.drawPath(path, p)
    c.restore()
}

internal fun GenReg.batch12AFx() {
    val O = EffectGroup.OVERLAY
    fun cnt(def: Int, mx: Int, label: String = "Amount") = n("count", label, 1, mx, def, TrackHint.PLAIN)

    fx(
        EffectType.TORN_CORNER_OVERLAY, "Torn corner overlay", O,
        "A torn paper corner of the screen curling off, with a shadow (Flutters: how often the curl lifts per loop).",
        listOf(size("Corner size", 0.5f), ch("corner", "Corner", 1, "Top left", "Top right", "Bottom right", "Bottom left", "All four"), speed("Flutters / loop", 0, 6, 1), seed(),
            f("jag", "Ragged edge", 0f, 3f, 1f, TrackHint.NOISE), f("flutter", "Flutter strength", 0f, 3f, 1f),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val corner = i("corner")
            val len = min(f.width(), f.height()) * (0.2f + 0.45f * p("size")) * (1f + 0.14f * p("flutter") * if (sp == 0) 0f else osc(sp))
            for (k in if (corner == 4) 0..3 else corner..corner) {
            c.save()
            // everything is built for the top right corner and mirrored to the chosen one
            c.translate(if (k == 0 || k == 3) f.left else f.right, if (k >= 2) f.bottom else f.top)
            c.scale(if (k == 0 || k == 3) -1f else 1f, if (k >= 2) -1f else 1f)
            val steps = 16
            val pts = FloatArray((steps + 1) * 2)
            for (s in 0..steps) {
                val q = s / steps.toFloat()
                val j = if (s == 0 || s == steps) 0f else (hash(s, 3) - 0.5f) * len * 0.09f * p("jag")
                pts[s * 2] = -len * (1f - q) + j * 0.7f
                pts[s * 2 + 1] = len * q - j * 0.7f
            }
            val hole = Path()
            hole.moveTo(0f, 0f); for (s in 0..steps) hole.lineTo(pts[s * 2], pts[s * 2 + 1]); hole.close()
            fill(p, -1); p.shader = LinearGradient(0f, 0f, -len * 0.5f, len * 0.5f, 0xFF2B211A.toInt(), col("back"), Shader.TileMode.CLAMP)
            c.drawPath(hole, p); p.shader = null
            val flap = Path()
            flap.moveTo(-len, 0f)
            for (s in 1..steps) flap.lineTo(pts[s * 2], pts[s * 2 + 1])
            flap.cubicTo(-len * 0.3f, len * 1.02f, -len * 0.75f, len * 0.98f, -len * 0.82f, len * 0.82f)
            flap.cubicTo(-len * 0.98f, len * 0.75f, -len * 1.02f, len * 0.3f, -len, 0f)
            flap.close()
            for (s in 3 downTo 1) {
                c.save(); c.translate(-len * 0.025f * s, len * 0.035f * s)
                fill(p, 0x26000000); c.drawPath(flap, p); c.restore()
            }
            fill(p, -1)
            p.shader = LinearGradient(-len * 0.5f, len * 0.5f, -len * 0.85f, len * 0.85f, intArrayOf(mixRgb(col("color"), 0xFF807060.toInt(), 0.45f), -1, col("color")), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(flap, p); p.shader = null
            stroke(p, col("edge"), max(1f, len * 0.022f))
            for (s in 0 until steps) c.drawLine(pts[s * 2], pts[s * 2 + 1], pts[s * 2 + 2], pts[s * 2 + 3], p)
            c.restore()
            }
            true
        },
        colors = listOf(col("color", "Paper back", 0xFFEDE6D6), col("back", "Behind", 0xFF8C6A48), col("edge", "Torn edge", 0xFFFFFFFF)),
        clip = false,
    )
    fx(
        EffectType.TAPE_CROSSES, "Tape strips crosses", O,
        "Strips of tape crossed over the corners of the screen, with a glint sliding along them.",
        listOf(size("Tape size", 0.45f), ch("style", "Style", 0, "Crosses", "Single strips"), speed("Glints / loop", 0, 4, 1), seed(),
            ch("corners", "Corners", 0, "All four", "Top two", "Bottom two", "Diagonal pair"), f("turn", "Turn", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), ch("pattern", "Pattern", 0, "Plain", "Stripes", "Dots", "Checks"),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val mn = min(f.width(), f.height())
            val L = mn * (0.2f + 0.28f * p("size")); val wd = L * 0.27f
            val tape = col("color"); val pattern = i("pattern"); val corners = i("corners")
            val path = Path()
            fun strip(x: Float, y: Float, deg: Float, k: Int) {
                c.save(); c.translate(x, y); c.rotate(deg + p("turn") + (hash(k, 1) - 0.5f) * 10f)
                path.reset(); path.moveTo(-L / 2, -wd / 2); path.lineTo(L / 2, -wd / 2)
                for (s in 1..6) path.lineTo(L / 2 + if (s % 2 == 1) -wd * 0.13f else 0f, -wd / 2 + wd * s / 6f)
                path.lineTo(-L / 2, wd / 2)
                for (s in 1..6) path.lineTo(-L / 2 + if (s % 2 == 1) wd * 0.13f else 0f, wd / 2 - wd * s / 6f)
                path.close()
                c.save(); c.translate(wd * 0.06f, wd * 0.12f); fill(p, 0x30000000); c.drawPath(path, p); c.restore()
                fill(p, withA(tape, 215)); c.drawPath(path, p)
                c.clipPath(path)
                if (pattern != 0) {
                    val cell = wd * 0.5f; val n1 = (L / cell).toInt() + 1
                    fill(p, withA(col("color2"), 215))
                    if (pattern == 1) { stroke(p, withA(col("color2"), 215), cell * 0.5f); for (s in 0..n1) c.drawLine(-L / 2 + s * cell, wd / 2, -L / 2 + (s + 1) * cell, -wd / 2, p) }
                    else for (s in 0..n1) for (r in 0..1) {
                        val qx = -L / 2 + (s + 0.25f) * cell; val qy = (r - 0.5f) * cell
                        if (pattern == 2) c.drawCircle(qx + (if (r == 1) cell * 0.5f else 0f), qy, cell * 0.24f, p)
                        else if ((s + r) % 2 == 0) c.drawRect(qx - cell * 0.5f, qy - cell * 0.5f, qx + cell * 0.5f, qy + cell * 0.5f, p)
                    }
                }
                stroke(p, 0x28806030, max(1f, wd * 0.04f))
                for (s in 0..8) c.drawLine(-L / 2 + L * s / 8f, -wd / 2, -L / 2 + L * s / 8f + (hash(k, s, 4) - 0.5f) * wd * 0.3f, wd / 2, p)
                val q = if (sp == 0) 0.3f else fr(sp * t + k * 0.13f)
                val gx = -L + q * 2f * L
                stroke(p, 0x70FFFFFF, wd * 0.28f); c.drawLine(gx - wd * 0.4f, wd, gx + wd * 0.4f, -wd, p)
                c.restore()
            }
            val inset = L * 0.26f
            for (k in 0 until 4) {
                val left = k == 0 || k == 3; val top = k < 2
                if (corners == 1 && !top || corners == 2 && top || corners == 3 && left != top) continue
                val x = if (left) f.left + inset else f.right - inset
                val y = if (top) f.top + inset else f.bottom - inset
                val d = if (left == top) -45f else 45f
                strip(x, y, d, k)
                if (i("style") == 0) strip(x, y, d + 90f, k + 4)
            }
            true
        },
        colors = listOf(col("color", "Tape", 0xFFE9D7A0), col("color2", "Pattern", 0xFFFF6FA0)),
        clip = false,
    )
    fx(
        EffectType.POLAROID_STACK_EDGE, "Polaroid stack edge", O,
        "Little instant photos peeking out from behind the element (at the screen's edges on a background), swaying.",
        listOf(cnt(6, 12, "Photos"), size("Photo size", 0.5f), speed("Sways / loop", 0, 4, 1), seed(),
            f("out", "Distance", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), f("tilt", "Random tilt", 0f, 3f, 1f, TrackHint.ANGLE), f("sway", "Sway", 0f, 8f, 1f),
        ),
        draw { c, p ->
            val big = bK12Big()
            if (big) bK12Base(c)
            val b = if (big) RectF(frame) else bounds
            val cnt = i("count")
            val s = (if (big) u * (0.16f + 0.14f * p("size")) else max(b.width(), b.height()) * (0.34f + 0.34f * p("size")))
            for (k in 0 until cnt) {
                val a = TAU * ((k + 0.35f + 0.3f * hash(k, 1)) / cnt) - PIF / 2f
                val ca = cos(a); val sa = sin(a)
                val e = 1f / max(abs(ca), abs(sa)).coerceAtLeast(0.5f)
                val reach = if (big) 0.96f else 0.8f + 0.2f * hash(k, 2)
                val x = b.centerX() + ca * e * b.width() / 2f * reach * p("out")
                val y = b.centerY() + sa * e * b.height() / 2f * reach * p("out")
                c.save(); c.translate(x, y)
                c.rotate((hash(k, 3) - 0.5f) * 56f * p("tilt") + (if (sp == 0) 0f else 5f * osc(sp, hash(k, 4)) * p("sway")))
                a12Print(c, p, s, k, col("color"))
                c.restore()
            }
            if (!big) bK12Base(c)
            true
        },
        colors = listOf(col("color", "Photo border", 0xFFF8F5EE)),
        clip = false,
    )
    fx(
        EffectType.STICKER_SHEET_BORDER, "Sticker sheet border", O,
        "The element as a die-cut sticker on its glossy backing sheet, with a dashed cut line and empty peeled slots.",
        listOf(size("Border", 0.4f), speed("Dash moves / loop", 0, 8, 2), seed(),
            ch("slots", "Peeled slots", 0, "Mixed", "Stars", "Hearts", "Circles", "None"), f("dash", "Dash length", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val f = frame; val big = bK12Big()
            val gap = u * (0.018f + 0.04f * p("size"))
            val dash = max(3f, u * 0.022f) * p("dash")
            val phase = fr(sp * t) * dash * 2f
            val dashes = android.graphics.DashPathEffect(floatArrayOf(dash, dash), phase)
            val slots = i("slots"); val cut = col("line"); val sheet = col("color")
            /** A peeled-away sticker's outline: star, heart or circle. */
            fun slot(x: Float, y: Float, r: Float, kind: Int) {
                if (slots == 4) return
                val path = Path()
                when (if (slots == 0) kind % 3 else slots - 1) { 0 -> star(path, x, y, r, 5, 0.5f); 1 -> heart(path, x, y, r * 0.8f); else -> path.addCircle(x, y, r * 0.8f, Path.Direction.CW) }
                fill(p, mixRgb(sheet, 0xFF8090A8.toInt(), 0.22f)); c.drawPath(path, p)
                stroke(p, cut, max(1f, u * 0.005f)); p.pathEffect = dashes; c.drawPath(path, p); p.pathEffect = null
            }
            if (big) {
                bK12Base(c)
                val m = min(f.width(), f.height()) * (0.07f + 0.08f * p("size"))
                val outer = Path().apply { fillType = Path.FillType.EVEN_ODD; addRect(f, Path.Direction.CW) }
                val inner = RectF(f.left + m, f.top + m, f.right - m, f.bottom - m)
                outer.addRoundRect(inner, m, m, Path.Direction.CW)
                fill(p, sheet); c.drawPath(outer, p)
                stroke(p, cut, max(1f, u * 0.006f)); p.pathEffect = dashes; c.drawRoundRect(inner, m, m, p); p.pathEffect = null
                for (k in 0 until 4) slot(if (k % 2 == 0) f.left + m * 0.55f else f.right - m * 0.55f, if (k < 2) f.top + m * 0.55f else f.bottom - m * 0.55f, m * 0.4f, k)
            } else {
                val b = bounds
                val pad = max(b.width(), b.height()) * 0.2f + gap
                val r = RectF(b.left - pad, b.top - pad, b.right + pad, b.bottom + pad)
                val corner = pad * 0.5f
                fill(p, 0x40000000); c.drawRoundRect(r.left + gap * 0.4f, r.top + gap * 0.7f, r.right + gap * 0.4f, r.bottom + gap * 0.7f, corner, corner, p)
                fill(p, -1); p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(sheet, mixRgb(sheet, -1, 0.75f), sheet), floatArrayOf(0.25f, 0.45f, 0.65f), Shader.TileMode.CLAMP)
                c.drawRoundRect(r, corner, corner, p); p.shader = null
                slot(r.left + pad * 0.55f, r.top + pad * 0.55f, pad * 0.36f, 0)
                slot(r.right - pad * 0.55f, r.top + pad * 0.55f, pad * 0.36f, 1)
                slot(r.left + pad * 0.55f, r.bottom - pad * 0.55f, pad * 0.36f, 2)
                // the backing peeling up at the last corner
                val fold = pad * 0.9f
                val path = Path().apply { moveTo(r.right - fold, r.bottom); quadTo(r.right - fold * 0.8f, r.bottom - fold * 0.8f, r.right, r.bottom - fold); close() }
                fill(p, mixRgb(sheet, 0xFF8890A0.toInt(), 0.45f)); c.drawPath(path, p)
                // the die cut follows the element's shape: its silhouette spread outward
                val sil = Paint(Paint.ANTI_ALIAS_FLAG)
                fun spread(color: Int, rr: Float) {
                    sil.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                    for (k in 0 until 16) {
                        c.save(); c.translate(cos(TAU * k / 16f) * rr, sin(TAU * k / 16f) * rr); bK12Base(c, sil); c.restore()
                    }
                }
                spread(cut, gap + max(1f, u * 0.007f))
                spread(col("edge"), gap)
                stroke(p, cut, max(1f, u * 0.005f)); p.pathEffect = dashes
                c.drawRoundRect(b.left - gap * 2.2f, b.top - gap * 2.2f, b.right + gap * 2.2f, b.bottom + gap * 2.2f, corner, corner, p)
                p.pathEffect = null
                bK12Base(c)
            }
            true
        },
        colors = listOf(col("color", "Sheet", 0xFFD9DEE8), col("line", "Cut line", 0xFF55607A), col("edge", "Sticker border", 0xFFFFFFFF)),
        clip = false,
    )
    fx(
        EffectType.SPROCKET_ROLL, "Film border sprockets roll", O,
        "Film strip edges with sprocket holes and edge numbers rolling up the sides of the screen.",
        listOf(size("Strip width", 0.4f), speed("Rolls / loop", -4, 4, 1), ch("sides", "Sides", 0, "Both", "Left / top", "Right / bottom"),
            ch("run", "Strips", 0, "At the sides", "Along top and bottom"), f("holes", "Hole size", 0.4f, 1.4f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            bK12Base(c)
            val across = i("run") == 1; val f0 = frame; val s0 = bK12Span()
            val mx = f0.centerX(); val my = f0.centerY()
            // along the top and bottom: the same strips on a canvas turned by a quarter
            val f = if (!across) f0 else RectF(mx - f0.height() / 2f, my - f0.width() / 2f, mx + f0.height() / 2f, my + f0.width() / 2f)
            val s = if (!across) s0 else RectF(mx + s0.top - my, my - s0.right + mx, mx + s0.bottom - my, my - s0.left + mx)
            c.save(); if (across) c.rotate(90f, mx, my)
            val bw = f.width() * (0.09f + 0.09f * p("size"))
            val pitch = bw * 0.62f; val hole = p("holes")
            // four holes per film frame: the strip repeats after that many
            val off = fr(sp * t) * pitch * 4f
            val first = floor((s.top - f.top - off) / pitch).toInt() - 1
            val last = ceil((s.bottom - f.top - off) / pitch).toInt() + 1
            for (side in 0 until 2) {
                if (i("sides") == 2 - side) continue
                val x0 = if (side == 0) f.left else f.right - bw
                fill(p, col("color")); c.drawRect(x0, s.top, x0 + bw, s.bottom, p)
                val hx = if (side == 0) x0 + bw * 0.12f else x0 + bw * 0.38f
                for (k in first..last) {
                    val y = f.top + off + k * pitch
                    fill(p, col("hole")); if (hole == 1f) c.drawRoundRect(hx, y + pitch * 0.18f, hx + bw * 0.5f, y + pitch * 0.72f, bw * 0.09f, bw * 0.09f, p)
                    else { val hw = bw * 0.25f * hole; val hh = pitch * 0.27f * hole; c.drawRoundRect(hx + bw * 0.25f - hw, y + pitch * 0.45f - hh, hx + bw * 0.25f + hw, y + pitch * 0.45f + hh, bw * 0.09f, bw * 0.09f, p) }
                    if (Math.floorMod(k, 4) == 0) {
                        stroke(p, 0x90FFFFFF.toInt(), max(1f, bw * 0.03f)); c.drawLine(x0, y, x0 + bw, y, p)
                        val tx = if (side == 0) x0 + bw * 0.81f else x0 + bw * 0.19f
                        c.save(); c.rotate(90f, tx, y + pitch * 2f)
                        text(c, p, "24A  SAFETY FILM  >>", tx, y + pitch * 2f, max(5f, bw * 0.2f), col("print"), mono = true)
                        c.restore()
                    }
                }
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Film", 0xF0141210), col("hole", "Holes", 0xFFF3EEE2), col("print", "Printing", 0xFFFFA63D)),
        clip = false,
    )
    fx(
        EffectType.STICKY_CLOUD, "Sticky notes cloud", O,
        "Lots of tiny sticky notes fluttering around, flipping as they drift.",
        listOf(cnt(28, 80, "Notes"), size("Note size", 0.4f), speed("Drifts / loop", 1, 4, 1), b("mixed", "Mixed colors", true), seed(),
            ch("dir", "Drift", 0, "Both ways", "To the right", "To the left", "Falling", "Rising"), n("flips", "Flips", 0, 6, 2), b("lines", "Writing", true),
        ),
        draw { c, p ->
            val f = frame; val s = u * (0.04f + 0.07f * p("size"))
            val path = Path(); val way = i("dir"); val lines = p("lines") > 0.5f
            val fall = if (way == 3) sp * t else if (way == 4) -sp * t else 0f
            for (k in 0 until i("count")) {
                val dir = if (way == 1) 1 else if (way == 2) -1 else if (hash(k, 1) < 0.5f) -1 else 1
                val size = s * (0.7f + 0.6f * hash(k, 2))
                val x = f.left + fr(hash(k, 3) + if (way >= 3) 0.06f * osc(sp, hash(k, 1)) else dir * sp * t) * f.width()
                val y = f.top + fr(hash(k, 4) + 0.04f * osc(sp * 2, hash(k, 5)) + 0.02f * osc(sp * 3, hash(k, 6)) + fall) * f.height()
                val flip = cos(TAU * (sp * i("flips") * t + hash(k, 7)))
                val color = if (p("mixed") > 0.5f) A12_PASTEL[k % A12_PASTEL.size] else col("color")
                for (dx in -1..1) for (dy in -1..1) {
                    val px = x + dx * f.width(); val py = y + dy * f.height()
                    if (px < f.left - size || px > f.right + size || py < f.top - size || py > f.bottom + size) continue
                    c.save(); c.translate(px, py); c.rotate(25f * osc(sp, hash(k, 8)) + (hash(k, 9) - 0.5f) * 40f)
                    c.scale(if (abs(flip) < 0.2f) 0.2f else flip, 1f)
                    val h = size / 2f
                    path.reset(); path.moveTo(-h, -h); path.lineTo(h, -h); path.lineTo(h, h * 0.4f); path.lineTo(h * 0.4f, h); path.lineTo(-h, h); path.close()
                    fill(p, if (flip < 0f) mixRgb(color, 0xFF705830.toInt(), 0.25f) else color); c.drawPath(path, p)
                    path.reset(); path.moveTo(h, h * 0.4f); path.lineTo(h * 0.4f, h); path.lineTo(h * 0.45f, h * 0.45f); path.close()
                    fill(p, mixRgb(color, 0xFF705830.toInt(), 0.45f)); c.drawPath(path, p)
                    if (flip > 0f && lines) {
                        stroke(p, 0x90303040.toInt(), max(1f, size * 0.07f))
                        for (l in 0 until 3) c.drawLine(-h * 0.65f, -h * 0.45f + l * h * 0.4f, h * (0.1f + 0.55f * hash(k, l, 10)), -h * 0.45f + l * h * 0.4f, p)
                    }
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("color", "Note", 0xFFFFE867)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PLANE_SQUADRON, "Paper airplanes squadron", O,
        "A V formation of folded paper planes crossing the frame, leaving dotted trails.",
        listOf(cnt(7, 13, "Planes"), size("Plane size", 0.45f), speed("Crossings / loop", -4, 4, 1), ang("angle", "Climb", 12f), b("trail", "Dotted trails", true),
            ch("form", "Formation", 0, "V", "One behind the other", "Side by side", "Slanted line"), f("gap", "Spacing", 0.6f, 2f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val f = frame; val s = u * (0.07f + 0.09f * p("size"))
            val dir = if (sp < 0) -1f else 1f
            val climb = p("angle").coerceIn(-45f, 45f)
            val ct = cos(Math.toRadians(climb.toDouble())).toFloat(); val st = sin(Math.toRadians(climb.toDouble())).toFloat()
            // a whole number of frame heights climbed per crossing keeps it wrapping
            val rise = (st / ct * f.width() / f.height()).roundToInt()
            val q = fr(sp * t + 0.45f * dir)
            val leadX = f.left + q * f.width(); val leadY = f.centerY() - rise * (q - 0.5f) * dir * f.height()
            val slope = -rise * dir * f.height() / f.width()
            val deg = Math.toDegrees(kotlin.math.atan2(slope * dir, dir).toDouble()).toFloat()
            val form = i("form"); val gap = p("gap"); val copies = if (form == 0 && gap == 1f) 1 else 6
            for (k in 0 until i("count")) {
                val rank = ((k + 1) / 2).toFloat(); val wing = if (k % 2 == 0) 1f else -1f
                // places behind the leader and to the side of it
                val back = (when (form) { 1 -> k * 1.4f; 2 -> 0f; 3 -> k * 0.7f; else -> rank }) * gap
                val out = (when (form) { 1 -> 0f; 2 -> wing * rank * 1.2f; 3 -> k * 0.55f; else -> wing * rank }) * gap
                val bx = leadX - dir * back * s * 0.85f
                val by = leadY - dir * back * s * 0.85f * slope + out * s * 0.68f + s * 0.07f * osc(3 * n, hash(k, 2))
                for (dx in -copies..copies) for (dy in -copies..copies) {
                    val x = bx + dx * f.width(); val y = by + dy * f.height()
                    if (x < f.left - s * 4 || x > f.right + s * 4 || y < f.top - s * 2 || y > f.bottom + s * 2) continue
                    val drawn = p("trail") > 0.5f && ownTrail(c, 8, s * 0.3f, col("color")) { g, o -> val d = s * (0.4f + 1.6f * g); o.set(x - dir * d, y - dir * d * slope) }
                    if (p("trail") > 0.5f && !drawn) for (d in 1..6) {
                        fill(p, withA(col("color"), 200 - d * 28))
                        c.drawCircle(x - dir * (s * 0.5f + d * s * 0.22f), y - dir * (s * 0.5f + d * s * 0.22f) * slope, max(1f, s * 0.035f), p)
                    }
                    a12Plane(c, p, x, y, s, deg, col("color"))
                }
            }
            true
        },
        colors = listOf(col("color", "Paper", 0xFFFDFCF7)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PEARL_POUR, "Bubble tea pearls", O,
        "Glossy dark tapioca pearls hopping and rolling along the bottom of the screen.",
        listOf(cnt(26, 60, "Pearls"), size("Pearl size", 0.45f), speed("Rolls / loop", -4, 4, 1), f("bounce", "Bounce", 0f, 1f, 0.5f), seed(),
            ch("edge", "Runs along", 0, "Bottom", "Top"), b("pile", "Resting pearls", true), b("mixed", "Two colors", false),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val r = u * (0.022f + 0.035f * p("size"))
            val c1 = col("color"); val c2 = if (p("mixed") > 0.5f) col("color2") else c1; val pile = p("pile") > 0.5f
            c.save(); if (i("edge") == 1) c.scale(1f, -1f, f.centerX(), f.centerY())
            for (col0 in bK12Columns(r)) for (k in 0 until i("count")) {
                val rr = r * (0.8f + 0.35f * hash(k, 1))
                // every third pearl rests in the pile, the others hop and roll
                val still = pile && k % 3 == 0; val color = if (k % 2 == 0) c1 else c2
                val x = f.left + (col0 + fr(hash(k, 2) + if (still) 0f else sp * t)) * f.width()
                val hops = max(1, abs(sp)) * (2 + (hash(k, 3) * 3f).toInt())
                val hop = if (still) 0f else abs(sin(PIF * (hops * t + hash(k, 4)))) * p("bounce") * u * (0.04f + 0.2f * hash(k, 5))
                val y = f.bottom - rr - hop - if (still) 0f else hash(k, 6) * r * 0.6f
                for (wrap in -1..1) {
                    val px = x + wrap * f.width()
                    if (px + rr < f.left + col0 * f.width() || px - rr > f.left + (col0 + 1) * f.width()) continue
                    fill(p, -1); p.shader = RadialGradient(px - rr * 0.3f, y - rr * 0.35f, rr * 1.5f, mixRgb(color, -1, 0.3f), mixRgb(color, 0xFF000000.toInt(), 0.45f), Shader.TileMode.CLAMP)
                    c.drawCircle(px, y, rr, p); p.shader = null
                    fill(p, 0xC0FFFFFF.toInt()); c.drawCircle(px - rr * 0.35f, y - rr * 0.4f, rr * 0.18f, p)
                }
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Pearl", 0xFF4A2A1C), col("color2", "Second pearl", 0xFFE88FB4)),
        clip = false,
    )
    fx(
        EffectType.LANTERN_SKY, "Lantern festival sky", O,
        "Many glowing paper lanterns, near and far, slowly floating up.",
        listOf(cnt(22, 60, "Lanterns"), size("Lantern size", 0.4f), speed("Rises / loop", 1, 3, 1), seed(),
            ch("shape", "Lantern", 0, "Paper balloon", "Round", "Box"), f("sway", "Sway", 0f, 6f, 1f, TrackHint.WIDTH), b("mixed", "Many colors", false),
        ),
        draw { c, p ->
            val f = frame; val s = u * (0.05f + 0.09f * p("size"))
            val warm0 = col("color"); val mixed = p("mixed") > 0.5f; val shape = i("shape")
            val path = Path()
            val cnt = i("count")
            for (k in 0 until cnt) {
                // far ones first, small and dim
                val depth = 0.4f + 0.6f * k / cnt
                val hh = s * depth; val warm = if (mixed) A12_PARTY[k % A12_PARTY.size] else warm0
                val x = f.left + fr(hash(k, 1) + 0.025f * osc(1, hash(k, 2)) * p("sway")) * f.width()
                val y = f.top + fr(hash(k, 3) - sp * t) * f.height()
                val flick = 0.85f + 0.15f * osc(7, hash(k, 4))
                for (dx in -1..1) for (dy in -1..1) {
                    val px = x + dx * f.width(); val py = y + dy * f.height()
                    if (px < f.left - hh * 1.3f || px > f.right + hh * 1.3f || py < f.top - hh * 1.3f || py > f.bottom + hh * 1.3f) continue
                    bK12Glow(c, p, px, py, hh * 1.3f, withA(warm, (110 * flick * depth).toInt()))
                    path.reset()
                    if (shape == 1) path.addOval(px - hh * 0.46f, py - hh * 0.53f, px + hh * 0.46f, py + hh * 0.43f, Path.Direction.CW)
                    else if (shape == 2) path.addRect(px - hh * 0.32f, py - hh * 0.53f, px + hh * 0.32f, py + hh * 0.42f, Path.Direction.CW)
                    else {
                        path.moveTo(px - hh * 0.3f, py - hh * 0.45f); path.quadTo(px, py - hh * 0.62f, px + hh * 0.3f, py - hh * 0.45f)
                        path.quadTo(px + hh * 0.46f, py - hh * 0.1f, px + hh * 0.22f, py + hh * 0.42f); path.lineTo(px - hh * 0.22f, py + hh * 0.42f)
                        path.quadTo(px - hh * 0.46f, py - hh * 0.1f, px - hh * 0.3f, py - hh * 0.45f); path.close()
                    }
                    fill(p, -1); p.shader = LinearGradient(px, py - hh * 0.55f, px, py + hh * 0.42f, mixRgb(warm, 0xFFB02818.toInt(), 0.5f), mixRgb(warm, 0xFFFFF6C0.toInt(), 0.7f * flick), Shader.TileMode.CLAMP)
                    c.drawPath(path, p); p.shader = null
                    stroke(p, 0x70802010, max(1f, hh * 0.025f))
                    c.drawLine(px, py - hh * 0.53f, px, py + hh * 0.42f, p)
                    fill(p, 0xFF6A2A18.toInt()); c.drawRect(px - hh * 0.22f, py + hh * 0.4f, px + hh * 0.22f, py + hh * 0.47f, p)
                    fill(p, 0xFFFFF3B0.toInt()); c.drawOval(px - hh * 0.06f, py + hh * 0.25f, px + hh * 0.06f, py + hh * 0.42f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFFFF9A3C)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FAIRY_STRING, "Fairy lights string", O,
        "A swagged wire of tiny twinkling bulbs strung across the top of the screen.",
        listOf(cnt(3, 8, "Swags"), f("sag", "Sag", 0f, 1f, 0.45f), size("Bulb size", 0.45f), speed("Twinkles / loop", 0, 8, 2), ch("palette", "Lights", 1, "One color", "Party colors"), seed(),
            ch("twinkle", "Twinkling", 0, "Each on its own", "All together", "Running along"), ch("bulb", "Bulbs", 0, "Drops", "Round", "Stars", "Hearts"), f("pos", "Height", 0f, 0.9f, 0.05f, TrackHint.HEIGHT).down(),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val swags = i("count")
            val sw = f.width() / swags
            val sag = f.height() * (0.03f + 0.15f * p("sag"))
            val r = u * (0.012f + 0.016f * p("size"))
            val y0 = f.top + f.height() * p("pos"); val twinkle = i("twinkle"); val bulb = i("bulb")
            val path = Path()
            for (col0 in bK12Columns(r * 4f)) for (s in 0 until swags) {
                val x0 = f.left + col0 * f.width() + s * sw
                path.reset(); path.moveTo(x0, y0); path.quadTo(x0 + sw / 2f, y0 + sag * 2f, x0 + sw, y0)
                stroke(p, col("wire"), max(1f, u * 0.006f)); c.drawPath(path, p)
                val bulbs = max(3, (sw / (r * 4.2f)).toInt())
                for (b in 0 until bulbs) {
                    val q = (b + 0.5f) / bulbs
                    val x = x0 + sw * q; val y = y0 + sag * 4f * q * (1f - q)
                    val id = s * 31 + b
                    val on = if (sp == 0) 1f else sm(-0.5f, 0.6f, osc(sp, when (twinkle) { 1 -> 0f; 2 -> -2f * (s + q) / swags; else -> hash(id, 1) }))
                    val color = if (i("palette") == 0) col("color") else A12_PARTY[Math.floorMod(id, A12_PARTY.size)]
                    bK12Glow(c, p, x, y + r * 1.5f, r * 3.2f, withA(color, (40 + 150 * on).toInt()))
                    fill(p, 0xFF3C4438.toInt()); c.drawRect(x - r * 0.45f, y, x + r * 0.45f, y + r * 0.7f, p)
                    fill(p, mixRgb(mixRgb(color, 0xFF404040.toInt(), 0.4f * (1f - on)), -1, 0.35f * on))
                    when (bulb) {
                        1 -> c.drawCircle(x, y + r * 1.6f, r * 1.05f, p)
                        2 -> { star(path, x, y + r * 1.7f, r * 1.4f); c.drawPath(path, p) }
                        3 -> { heart(path, x, y + r * 1.7f, r * 1.1f); c.drawPath(path, p) }
                        else -> c.drawOval(x - r * 0.75f, y + r * 0.55f, x + r * 0.75f, y + r * 2.7f, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFC861), col("wire", "Wire", 0xFF2E3A2C)),
        clip = false,
    )
    fx(
        EffectType.DISCO_DOTS, "Disco dots wall", O,
        "Rows of colored club light spots sliding across the wall behind the element (over it on a background).",
        listOf(n("count", "Spots across", 3, 14, 6, TrackHint.PLAIN), size("Spot size", 0.55f), amount("Brightness", 0.75f), speed("Slides / loop", -4, 4, 1),
            ch("shape", "Spots", 0, "Round", "Stars", "Hearts", "Diamonds"), b("same", "All slide the same way", false), f("wave", "Bobbing", 0f, 4f, 1f, TrackHint.HEIGHT), ch("palette", "Colors", 0, "Party colors", "Own colors"),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val big = bK12Big()
            if (big) bK12Base(c)
            val f = frame; val s = bK12Span()
            val cell = f.width() / i("count")
            val r = cell * (0.18f + 0.3f * p("size"))
            val al = (amt * if (big) 190 else 255).toInt()
            // colors repeat every four spots: a whole loop slides that far
            val off = fr(sp * t) * cell * 4f
            val shape = i("shape"); val same = p("same") > 0.5f; val own = i("palette") == 1; val ca = col("a"); val cb = col("b"); val path = Path()
            val j0 = floor((s.top - f.top) / cell).toInt() - 1; val j1 = ceil((s.bottom - f.top) / cell).toInt() + 1
            for (j in j0..j1) {
                val o = if (same || j % 2 == 0) off else -off
                val i0 = floor((s.left - f.left - o) / cell).toInt() - 1; val i1 = ceil((s.right - f.left - o) / cell).toInt() + 1
                for (k in i0..i1) {
                    val x = f.left + o + (k + 0.5f) * cell
                    val y = f.top + (j + 0.5f) * cell + 0.14f * cell * sin(TAU * (sp * t + k / 4f + j * 0.17f)) * p("wave")
                    val color = if (own) (if (Math.floorMod(k + j, 2) == 0) ca else cb) else A12_PARTY[Math.floorMod(k + j * 3, 4)]
                    if (shape != 0) {
                        when (shape) { 1 -> star(path, x, y, r); 2 -> heart(path, x, y, r * 0.9f); else -> star(path, x, y, r, 2, 0.6f) }
                        fill(p, withA(mixRgb(color, -1, 0.2f), al * 4 / 5)); c.drawPath(path, p)
                        continue
                    }
                    fill(p, -1)
                    p.shader = RadialGradient(x, y, max(1f, r), intArrayOf(withA(mixRgb(color, -1, 0.4f), al), withA(color, al * 4 / 5), color and 0xFFFFFF), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, max(1f, r), p); p.shader = null
                }
            }
            if (!big) bK12Base(c)
            true
        },
        colors = listOf(col("a", "Spot 1", 0xFFFF3D7F), col("b", "Spot 2", 0xFF33D6FF)), clip = false,
    )
    fx(
        EffectType.BEAM_GRID_FLOOR, "Beam grid floor", O,
        "A glowing wireframe floor in perspective rushing toward the viewer, under the element.",
        listOf(f("horizon", "Horizon", 0.3f, 0.85f, 0.62f).down(), n("count", "Columns", 4, 24, 10, TrackHint.PLAIN), speed("Lines / loop", -8, 8, 4), lineW(), lineSoft(),
            ch("where", "Grid", 0, "Floor", "Ceiling", "Both"), f("glow", "Horizon glow", 0f, 2.5f, 1f, TrackHint.OPACITY), f("wide", "Column spacing", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val big = bK12Big()
            if (big) bK12Base(c)
            val f = frame; val s0 = bK12Span()
            val where = i("where")
            for (up in (if (where == 1) 1 else 0)..(if (where == 0) 0 else 1)) {
            // the ceiling is the floor on its head
            val s = if (up == 0) s0 else RectF(s0.left, 2f * f.centerY() - s0.bottom, s0.right, 2f * f.centerY() - s0.top)
            c.save(); if (up == 1) c.scale(1f, -1f, f.centerX(), f.centerY())
            val hy = f.top + f.height() * p("horizon")
            val depth = f.bottom - hy
            val bottom = max(f.bottom, s.bottom)
            val color = col("color")
            fill(p, -1); p.shader = LinearGradient(0f, hy, 0f, f.bottom, intArrayOf(color and 0xFFFFFF, col("floor")), null, Shader.TileMode.CLAMP)
            c.drawRect(s.left, hy, s.right, bottom, p); p.shader = null
            bK12Glow(c, p, f.centerX(), hy, f.width() * 0.3f, withA(color, (90 * p("glow")).toInt()))
            val thin = max(1f, u * 0.006f)
            fun beam(x0: Float, y0: Float, x1: Float, y1: Float, k: Float) {
                stroke(p, withA(color, (70 * k).toInt()), thin * 4f); c.drawLine(x0, y0, x1, y1, p)
                stroke(p, withA(mixRgb(color, -1, 0.45f), (255 * k).toInt()), thin); c.drawLine(x0, y0, x1, y1, p)
            }
            val cols = i("count")
            val step = f.width() * 2.4f / cols * p("wide")
            val vx = f.centerX()
            val reach = (bottom - hy) / depth
            val half = ceil((max(vx - s.left, s.right - vx) + f.width() * 2f) / step).toInt()
            c.save(); c.clipRect(s.left, hy, s.right, bottom)
            for (k in -half..half) {
                val bx = vx + (k + 0.5f) * step
                beam(vx + (bx - vx) * 0.02f, hy + depth * 0.02f, vx + (bx - vx) * reach, bottom, 0.85f)
            }
            // cross lines: their distance ahead shrinks, one spacing per line passed
            val move = fr(sp * t)
            for (k in 0 until 24) {
                val z = (k + 1f - move) * 0.45f
                val y = hy + depth / max(0.2f, z)
                if (y > bottom) continue
                beam(s.left, y, s.right, y, cl((y - hy) / (depth * 0.25f)))
            }
            c.restore()
            stroke(p, mixRgb(color, -1, 0.6f), thin * 1.5f); c.drawLine(s.left, hy, s.right, hy, p)
            c.restore()
            }
            if (!big) bK12Base(c)
            true
        },
        colors = listOf(col("color", "Beams", 0xFFFF3DCB), col("floor", "Ground", 0xB0100428)),
        clip = false,
    )
    fx(
        EffectType.NEON_SIGNS_STACK, "Neon signs stack", O,
        "Neon arrow, star and lightning bolt signs stacked at the sides of the screen, buzzing and flickering.",
        listOf(size("Sign size", 0.45f), f("flicker", "Flicker", 0f, 1f, 0.5f), speed("Blinks / loop", 0, 6, 2), lineW(), seed(),
            ch("sides", "Sides", 0, "Both", "Left", "Right"), ch("signs", "Signs", 0, "Mixed", "Arrows", "Stars", "Bolts"), n("count", "Signs per side", 1, 6, 3, TrackHint.PLAIN),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val r = u * (0.065f + 0.06f * p("size"))
            val colors = intArrayOf(col("color"), col("color2"), col("color3"))
            val tick = step(24)
            val path = Path()
            val tube = max(1f, u * 0.009f)
            val per = i("count"); val signs = i("signs"); val sides = i("sides")
            for (side in 0 until 2) for (k in 0 until per) {
                if (sides == 2 - side) continue
                val x = if (side == 0) f.left + r * 1.25f else f.right - r * 1.25f
                val y = f.top + f.height() * (if (per == 3) 0.2f + 0.3f * k else (k + 0.5f) / per)
                val shape = if (signs > 0) signs - 1 else (k + side * 2) % 3
                val id = side * per + k
                val off = hash(id, tick, 1) < p("flicker") * 0.22f
                val lit = if (off) 0.2f else if (sp == 0) 1f else 0.6f + 0.4f * osc(sp, id / (2f * per))
                when (shape) {
                    0 -> {
                        // an arrow pointing at the middle
                        val d = if (side == 0) 1f else -1f
                        path.reset()
                        path.moveTo(x - d * r, y - r * 0.3f); path.lineTo(x, y - r * 0.3f); path.lineTo(x, y - r * 0.7f)
                        path.lineTo(x + d * r, y); path.lineTo(x, y + r * 0.7f); path.lineTo(x, y + r * 0.3f)
                        path.lineTo(x - d * r, y + r * 0.3f); path.close()
                    }
                    1 -> star(path, x, y, r, 5, 0.45f)
                    else -> {
                        path.reset()
                        path.moveTo(x + r * 0.25f, y - r); path.lineTo(x - r * 0.55f, y + r * 0.15f); path.lineTo(x - r * 0.05f, y + r * 0.15f)
                        path.lineTo(x - r * 0.3f, y + r); path.lineTo(x + r * 0.55f, y - r * 0.2f); path.lineTo(x + r * 0.05f, y - r * 0.2f); path.close()
                    }
                }
                val color = colors[shape]
                bK12Glow(c, p, x, y, r * 1.6f, withA(color, (90 * lit).toInt()))
                stroke(p, 0xC0201828.toInt(), tube * 2.2f); c.drawPath(path, p)
                stroke(p, withA(color, (90 * lit).toInt()), tube * 3.6f); c.drawPath(path, p)
                stroke(p, withA(color, (80 + 175 * lit).toInt()), tube * 1.4f); c.drawPath(path, p)
                stroke(p, withA(-1, (230 * lit * lit).toInt()), tube * 0.5f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Arrow", 0xFF2EE6FF), col("color2", "Star", 0xFFFFE23D), col("color3", "Bolt", 0xFFFF3DA8)),
        clip = false,
    )
}
