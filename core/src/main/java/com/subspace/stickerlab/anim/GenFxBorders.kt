package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.BorderSets
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Border effects (ninth set, the Borders tab): 40 patterns ([BorderSets.PATTERNS]), one effect each;
 * colors, motion and Rainbow are settings. Everything runs along a rounded rectangle just inside
 * the frame, cut into an even number of equal slots. Moving ones shift by whole (even) numbers of
 * slots per loop, so the loop stays seamless.
 *
 * The renderer puts a border's result in place of the element ([Effects.apply]): the effect draws
 * the element itself (cut to the border's outer edge when "Cut off outside" is on), then the border
 * over it in the effect's blend mode, so both the cut and the blend modes work.
 */

fun GenReg.borderFx() {
    borderFxA(); borderFxB(); borderFxC(); borderFxD(); borderFxE()
    for (pat in BorderSets.PATTERNS) {
        val key = pat.key
        fx(
            EffectType.valueOf(BorderSets.typeName(pat)), pat.label, EffectGroup.OVERLAY,
            "${pat.label} border around the frame. Motion: Still, March (it runs around), Pulse, Twinkle or Chase " +
                "(a bright spot circles). Distance moves it in from the edge, Corners rounds it; Cut off outside hides the " +
                "element beyond the border's outer edge. In the Mask blend mode it also erases the layers below outside it.",
            listOf(
                size("Size", 0.4f),
                f("spacing", "Spacing", 0f, 1f, pat.spacing, TrackHint.WIDTH),
                f("inset", "Distance from edge", 0f, 1f, 0.1f, TrackHint.WIDTH),
                f("round", "Corners", 0f, 1f, 0.3f, TrackHint.WIDTH),
                ch("motion", "Motion", 0, *BorderSets.MOTIONS.toTypedArray()),
                n("speed", "Speed", -8, 8, 1),
                b("colorful", "Rainbow colors", false),
                b("cut", "Cut off outside", true).copy(visible = { k -> k("follow") < 0.5f }),
                seed(),
                ch("where", "Sides", 0, *BORDER_WHERE.toTypedArray()),
            ) + buildList {
                if (key in LINE_BORDERS) add(f("weight", "Line weight", 0.25f, 3f, 1f, TrackHint.WIDTH))
                if (key in WAVE_BORDERS) add(f("amp", "Wave height", 0f, 2f, 1f, TrackHint.WIDTH))
                if (key in STAMP_BORDERS) {
                    add(ch("shape", "Shape", 0, *BORDER_SHAPES.toTypedArray()))
                    add(f("turn", "Turn", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"))
                    add(f("zig", "Alternate turn", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"))
                    add(f("alt", "Big and small", 0f, 1f, 0f, TrackHint.WIDTH))
                    add(f("stagger", "Zigzag offset", 0f, 2f, 0f, TrackHint.WIDTH))
                    add(n("rows", "Rows", 1, 3, 1, TrackHint.PLAIN))
                }
                if (key in LINE_BORDERS) add(ch("dash", "Line style", 0, "Solid", "Dashed", "Dotted"))
                if (key == "DOUBLE" || key == "TRIPLE") add(f("gap", "Line gap", 0.3f, 3f, 1f, TrackHint.WIDTH))
                if (key in POINTED_BORDERS) add(b("flip", "Point outward", false))
                if (key in FOLLOWERS) {
                    add(ch("follow", "Follows", 0, "The frame", "The element's outline"))
                    add(b("holes", "Around holes too", true).copy(visible = { k -> k("follow") > 0.5f }))
                }
                when (key) {
                    "DASH" -> { add(f("len", "Dash length", 0.2f, 1.3f, 1f, TrackHint.WIDTH)); add(f("weight", "Thickness", 0.25f, 3f, 1f, TrackHint.WIDTH)) }
                    "TICKS" -> add(n("major", "Long tick every", 2, 10, 2, TrackHint.PLAIN))
                    "CHECKER" -> add(n("checks", "Checker rows", 1, 4, 2, TrackHint.PLAIN))
                    "CANDY" -> add(f("slant", "Stripe slant", -1.5f, 1.5f, 0.7f, TrackHint.WIDTH))
                    "NEON" -> add(n("tubes", "Tubes", 1, 3, 1, TrackHint.PLAIN))
                    "BRACKETS" -> {
                        add(f("arm", "Arm length", 0.3f, 2.5f, 1f, TrackHint.WIDTH))
                        add(ch("corner", "Corner style", 0, "Rounded", "Square", "Cut", "Curved", "Triangle"))
                        add(b("dots", "Corner dots", true))
                    }
                }
            },
            draw { c, p -> drawBorder(c, p, key); true },
            colors = listOf(col("main", "Main", pat.main), col("accent", "Accent", pat.accent)),
            blend = ModBlend.OVER, clip = false,
        )
    }
    BorderFill.addTo(out)
}

/**
 * The element itself under the border, then a layer for the border in the effect's blend mode,
 * to close with [endBlend]. With "Cut off outside" on, the rounded rectangle [cut] (corner [rad])
 * masks the result after the border is blended in (null = no cut).
 */
fun Gx.content(c: Canvas, cut: RectF?, rad: Float): Int =
    blendContent(c, cut?.let { r -> Path().apply { if (r.width() > 0f && r.height() > 0f) addRoundRect(r, rad, rad, Path.Direction.CW) } })

/**
 * The element whole, then a layer for the border in the effect's blend mode (-1 = none needed).
 * With "Cut off outside" on and a [cut] shape, everything goes into a layer that [endBlend]
 * masks to [cut] once the border is blended in, so the cut comes last.
 */
fun Gx.blendContent(c: Canvas, cut: Path?): Int {
    if (cut != null && p("cut") >= 0.5f) {
        cutLayer = c.saveLayer(null, null)
        cutMask = cut
    }
    ctx.layer.draw(c, 0f, 0f, null)
    val mode = m.blend
    if (mode == ModBlend.OVER || mode == ModBlend.REPLACE || mode == ModBlend.MASK) return -1
    return c.saveLayer(null, Paint().apply { blendMode = Effects.blendModeOf(mode) })
}

/** Closes [content] / [blendContent]: the border's blend layer [n], then the cut mask over it all. */
fun Gx.endBlend(c: Canvas, n: Int) {
    if (n >= 0) c.restoreToCount(n)
    val mask = cutMask ?: return
    cutDone = mask
    // clear everything outside the shape (a path drawn in DST_IN would only touch the pixels inside it)
    c.save()
    c.clipOutPath(mask)
    c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR)
    c.restore()
    c.restoreToCount(cutLayer)
    cutMask = null; cutLayer = -1
}

fun Gx.drawElement(c: Canvas, cut: RectF?, rad: Float) {
    if (cut == null || p("cut") < 0.5f) { ctx.layer.draw(c, 0f, 0f, null); return }
    if (cut.width() <= 0f || cut.height() <= 0f) return
    val n = c.save()
    val shape = Path().apply { addRoundRect(cut, rad, rad, Path.Direction.CW) }
    cutDone = shape
    c.clipPath(shape)
    ctx.layer.draw(c, 0f, 0f, null)
    c.restoreToCount(n)
}

/** A closed line a border runs along: the frame's rounded rectangle, or one of the element's outlines. */
private interface Round {
    val len: Float
    fun at(s0: Float, o: FloatArray)
}

private class Traced(val l: Contour) : Round {
    override val len = l.len
    override fun at(s0: Float, o: FloatArray) = l.at(s0, o)
    val path = Path().also { l.addTo(it) }
}

/** The borders that can also run along the element's outline ("Follows"). */
private val FOLLOWERS = BorderSets.PATTERNS.map { it.key }.toSet() - setOf("GLOW", "BRACKETS")

/** The border along the element's own outlines, outside them. */
private fun Gx.followBorder(c: Canvas, p: Paint, key: String, r: Float, line: Float, amp: Float, ext: Float, pitch: Float, motion: Int, colorful: Boolean, c1: Int, c2: Int) {
    val n = content(c, null, 0f)
    try {
        val stamps = key in STAMP_BORDERS; val step = r * 2.2f + (if (stamps) p("stagger") * r else 0f)
        val clip = c.save()
        if (i("where") > 0) c.clipPath(sidesPath(RectF(bounds).apply { inset(-width() * 0.2f - ext, -height() * 0.2f - ext) }, i("where")))
        for (k in 0 until if (stamps) i("rows").coerceIn(1, 3) else 1) {
            for (l in contours(ext + p("inset") * 0.08f * u + k * step, p("round") * 0.1f * u, i("holes") == 1)) {
                if (l.len < pitch * 2.5f) continue
                pattern(c, p, key, bounds, Traced(l), r, line, amp, ext, pitch, motion, colorful, c1, c2, k * 0.5f)
            }
        }
        c.restoreToCount(clip)
    } finally { endBlend(c, n) }
}

/** A rounded rectangle walked clockwise by arc length: position and unit tangent. */
private class Per(val x0: Float, val y0: Float, val x1: Float, val y1: Float, r0: Float) : Round {
    val r = r0.coerceIn(0f, max(0f, min(x1 - x0, y1 - y0) / 2f))
    private val sw = x1 - x0 - 2f * r
    private val sh = y1 - y0 - 2f * r
    private val arc = PIF * r / 2f
    override val len = 2f * sw + 2f * sh + 4f * arc

    /** Fills [o] with x, y, tx, ty at arc length [s0] (wraps). The inward normal is (−ty, tx). */
    override fun at(s0: Float, o: FloatArray) {
        var s = s0 % len
        if (s < 0f) s += len
        for (k in 0 until 8) {
            val straight = k % 2 == 0
            val l = if (straight) (if (k % 4 == 0) sw else sh) else arc
            if (s < l || k == 7) {
                if (straight) {
                    when (k) {
                        0 -> { o[0] = x0 + r + s; o[1] = y0; o[2] = 1f; o[3] = 0f }
                        2 -> { o[0] = x1; o[1] = y0 + r + s; o[2] = 0f; o[3] = 1f }
                        4 -> { o[0] = x1 - r - s; o[1] = y1; o[2] = -1f; o[3] = 0f }
                        else -> { o[0] = x0; o[1] = y1 - r - s; o[2] = 0f; o[3] = -1f }
                    }
                } else {
                    val rr = max(r, 0.0001f)
                    val a = s / rr
                    val (cx, cy, a0) = when (k) {
                        1 -> Triple(x1 - r, y0 + r, -PIF / 2f)
                        3 -> Triple(x1 - r, y1 - r, 0f)
                        5 -> Triple(x0 + r, y1 - r, PIF / 2f)
                        else -> Triple(x0 + r, y0 + r, PIF)
                    }
                    val an = a0 + a
                    o[0] = cx + r * cos(an); o[1] = cy + r * sin(an); o[2] = -sin(an); o[3] = cos(an)
                }
                return
            }
            s -= l
        }
    }
}

private class Track(val off: Float, val amp: Float, val wave: Int, val ph: Float, val w: Float, val second: Boolean)

/** Wave shapes −1..1 of [ph] turns: 0 none, 1 sine, 2 triangle, 3 square (softened), 4 scallops. */
private fun Gx.waveOf(kind: Int, ph: Float): Float = when (kind) {
    1 -> sin(TAU * ph)
    2 -> 4f * abs(fr(ph) - 0.5f) - 1f
    3 -> (sin(TAU * ph) * 3f).coerceIn(-1f, 1f)
    4 -> 2f * abs(sin(PIF * ph)) - 1f
    else -> 0f
}

private fun Gx.drawBorder(c: Canvas, p: Paint, key: String) {
    val fr0 = frame
    val minD = min(fr0.width(), fr0.height())
    if (minD < 8f) { drawElement(c, null, 0f); return }
    val r = (0.008f + p("size") * 0.05f) * u
    val motion = i("motion")
    val colorful = p("colorful") > 0.5f
    val c1 = col("main"); val c2 = col("accent")
    val pitch = 2f * r * (0.9f + p("spacing") * 1.6f)
    val line = r * 0.45f * (if (key in LINE_BORDERS) p("weight") else 1f)
    val amp = if (key in WAVE_BORDERS) p("amp") else 1f
    var ext = when (key) {
        "LINE" -> line * 0.5f
        "DOUBLE" -> line * 1.4f
        "TRIPLE" -> line * 2f
        "NEON" -> r * 1.5f
        "WAVE", "ZIGZAG", "SQUARE_WAVE", "SCALLOP" -> r * 0.9f * amp + line * 0.5f
        "ROPE" -> r * 0.6f * amp + line * 0.6f
        "FILM" -> r * 1.3f
        "CHECKER" -> pitch
        "BRACKETS" -> line * 1.6f
        else -> r * 1.1f
    }
    val insetPx = (0.004f + p("inset") * 0.08f) * u
    if (key == "GLOW") {
        val base = RectF(fr0.left + insetPx, fr0.top + insetPx, fr0.right - insetPx, fr0.bottom - insetPx)
        val n = content(c, base, min(base.width(), base.height()) * 0.08f)
        whereClipped(c) { glow(c, p, base, r, motion, colorful, c1) }
        endBlend(c, n)
        return
    }
    val stamps = key in STAMP_BORDERS
    // room for units moved off the middle line
    if (stamps) ext += p("stagger") * r * 0.5f
    if (key == "CHECKER") ext = pitch * i("checks") / 2f
    if (key in FOLLOWERS && i("follow") == 1) { followBorder(c, p, key, r, line, amp, ext, pitch, motion, colorful, c1, c2); return }
    val rect = RectF(fr0.left + insetPx + ext, fr0.top + insetPx + ext, fr0.right - insetPx - ext, fr0.bottom - insetPx - ext)
    if (rect.width() < r * 4f || rect.height() < r * 4f) { drawElement(c, null, 0f); return }
    val rr = max(p("round") * 0.25f * minD, ext)
    val per = Per(rect.left, rect.top, rect.right, rect.bottom, rr)
    val n = content(c, RectF(rect.left - ext, rect.top - ext, rect.right + ext, rect.bottom + ext), per.r + ext)
    val rows = if (stamps) i("rows").coerceIn(1, 3) else 1
    try {
        whereClipped(c) {
            pattern(c, p, key, rect, per, r, line, amp, ext, pitch, motion, colorful, c1, c2)
            // more rows of units further in, each set half a slot on from the one outside it
            val step = r * 2.2f + p("stagger") * r
            for (k in 1 until rows) {
                val inner = RectF(rect.left + k * step, rect.top + k * step, rect.right - k * step, rect.bottom - k * step)
                if (inner.width() < r * 4f || inner.height() < r * 4f) break
                val ip = Per(inner.left, inner.top, inner.right, inner.bottom, max(0f, per.r - k * step))
                pattern(c, p, key, inner, ip, r, line, amp, ext, pitch, motion, colorful, c1, c2, k * 0.5f)
            }
        }
    } finally { endBlend(c, n) }
}

private fun Gx.pattern(
    c: Canvas, p: Paint, key: String, rect: RectF, per: Round, r: Float, line: Float, amp: Float, ext: Float, pitch: Float,
    motion: Int, colorful: Boolean, c1: Int, c2: Int, phase: Float = 0f,
) {
    if (key == "BRACKETS") { brackets(c, p, rect, (per as Per).r, r, line * 1.4f, motion, colorful, c1, c2); return }
    if (key == "NEON" && per is Traced) { neon(c, p, rect, per.path, r, motion, colorful, c1, c2); return }
    if (key == "NEON") {
        per as Per
        for (k in 0 until i("tubes")) {
            val step = k * r * 3.2f
            val inner = RectF(rect.left + step, rect.top + step, rect.right - step, rect.bottom - step)
            if (inner.width() < r * 4f || inner.height() < r * 4f) break
            val swap = k % 2 == 1
            neon(c, p, inner, Path().apply { val q = max(0f, per.r - step); addRoundRect(inner, q, q, Path.Direction.CW) }, r, motion, colorful, if (swap) c2 else c1, if (swap) c1 else c2)
        }
        return
    }

    // the unit repeats every [rep] slots: two for the alternating colors, more for long ticks
    val major = if (key == "TICKS") i("major").coerceAtLeast(2) else 2
    val rep = if (major % 2 == 0) major else major * 2
    val slots = if (rep == 2) ((per.len / pitch).roundToInt() / 2 * 2).coerceAtLeast(8)
    else max((per.len / pitch / rep).roundToInt(), (8 + rep - 1) / rep) * rep
    val d = per.len / slots
    // pattern slots moved per loop (whole repeats, so the units line up again)
    val shift = if (motion != 1) 0f else if (rep == 2) sp * 2f * max(1, slots / 8) * t
    else sp * rep * max(1, max(1, slots / 8) * 2 / rep) * t
    val o = FloatArray(4)

    // the rainbow stays in place while the units march through it, or it would jump at the loop's end
    fun hueA(q: Int) = fromHsv(fr((q + shift) / slots), 0.75f, 1f)
    fun hueB(q: Int) = fromHsv(fr((q + shift) / slots + 0.5f), 0.8f, 0.9f)
    fun ca(q: Int) = if (colorful) hueA(q) else c1
    fun cb(q: Int) = if (colorful) hueB(q) else c2
    /** Brightness of slot [q] at arc position [s]. */
    fun factor(q: Int, s: Float): Float = when (motion) {
        2 -> 0.35f + 0.65f * pulse(sp)
        3 -> 0.15f + 0.85f * (0.5f + 0.5f * osc(sp, hash(q, 1)))
        4 -> 0.25f + 0.75f * (0.5f + 0.5f * cos(TAU * (2f * s / per.len - sp * t)))
        else -> 1f
    }

    val tracks: List<Track>? = when (key) {
        "LINE" -> listOf(Track(0f, 0f, 0, 0f, line, false))
        "DOUBLE" -> listOf(Track(-line * 0.8f, 0f, 0, 0f, line * 0.85f, false), Track(line * 0.8f, 0f, 0, 0f, line * 0.85f, true))
        "TRIPLE" -> listOf(Track(-line * 1.35f, 0f, 0, 0f, line * 0.6f, false), Track(0f, 0f, 0, 0f, line * 0.9f, true), Track(line * 1.35f, 0f, 0, 0f, line * 0.6f, false))
        "WAVE" -> listOf(Track(0f, r * 0.7f, 1, 0f, line * 0.9f, false))
        "ZIGZAG" -> listOf(Track(0f, r * 0.8f, 2, 0f, line * 0.9f, false))
        "SQUARE_WAVE" -> listOf(Track(0f, r * 0.7f, 3, 0f, line * 0.9f, false))
        "SCALLOP" -> listOf(Track(0f, r * 0.8f, 4, 0f, line * 0.9f, false))
        "ROPE" -> listOf(Track(0f, r * 0.55f, 1, 0f, line * 1.1f, false), Track(0f, r * 0.55f, 1, 0.5f, line * 1.1f, true))
        else -> null
    }
    val path = Path()
    if (tracks != null) {
        val per8 = 8
        val stripes = motion == 1 && tracks[0].wave == 0
        val uniform = !colorful && !stripes && (motion == 0 || motion == 2)
        val gap = if (key == "DOUBLE" || key == "TRIPLE") p("gap") else 1f
        val style = i("dash")
        /** Makes the stroke dashed or dotted, with [n] whole dashes along a path of [len]. */
        fun dashed(len: Float, n: Int, w: Float) {
            if (style == 0 || len <= 0f) return
            val period = len / n.coerceAtLeast(1)
            val on = if (style == 1) period * 0.6f else 0.01f
            p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(on, max(0.01f, period - on)), 0f)
            p.strokeCap = if (style == 1) Paint.Cap.BUTT else Paint.Cap.ROUND
            // dots as wide as the line
            if (style == 2) p.strokeWidth = max(p.strokeWidth, w)
        }
        for (tr in tracks) {
            val trOff = tr.off * gap
            val base0 = if (tr.second) c2 else c1
            if (uniform) {
                path.reset()
                for (q in 0 until slots) for (k in 0 until per8) {
                    val pc = q + k / per8.toFloat()
                    per.at((pc + shift) * d, o)
                    val off = trOff + tr.amp * amp * waveOf(tr.wave, pc + tr.ph)
                    val x = o[0] - o[3] * off; val y = o[1] + o[2] * off
                    if (q == 0 && k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                stroke(p, fade(base0, if (motion == 2) 0.35f + 0.65f * pulse(sp) else 1f), tr.w)
                p.strokeCap = Paint.Cap.BUTT
                if (style != 0) dashed(android.graphics.PathMeasure(path, false).length, slots * 2, tr.w)
                c.drawPath(path, p)
            } else {
                for (q in 0 until slots) {
                    val sMid = (q + 0.5f + shift) * d
                    val f = factor(q, sMid)
                    if (f < 0.03f) continue
                    path.reset()
                    for (k in 0..per8) {
                        val pc = q + k / per8.toFloat()
                        per.at((pc + shift) * d, o)
                        val off = trOff + tr.amp * amp * waveOf(tr.wave, pc + tr.ph)
                        val x = o[0] - o[3] * off; val y = o[1] + o[2] * off
                        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val swap = tr.second != (stripes && q % 2 == 1)
                    stroke(p, fade(if (swap) cb(q) else ca(q), f), tr.w)
                    p.strokeCap = Paint.Cap.BUTT
                    if (style != 0) dashed(android.graphics.PathMeasure(path, false).length, 2, tr.w)
                    c.drawPath(path, p)
                }
            }
        }
        return
    }

    if (key == "FILM") {
        stroke(p, fade(c1, if (motion == 2) 0.35f + 0.65f * pulse(sp) else 1f), ext * 2f)
        if (per is Per) c.drawRoundRect(rect, per.r, per.r, p) else c.drawPath((per as Traced).path, p)
    }
    val shape = if (key in STAMP_BORDERS) i("shape") else 0
    val stamps = key in STAMP_BORDERS
    val turn = if (stamps) p("turn") else 0f
    val zig = if (stamps) p("zig") else 0f
    val small = if (stamps) 1f - 0.6f * p("alt") else 1f
    val stagger = if (stamps) p("stagger") * r * 0.5f else 0f
    val flip = key in POINTED_BORDERS && p("flip") >= 0.5f
    // tall checkers overlap at the corners: draw them in the order of their places, so that the loop has no seam
    val first = if (key == "CHECKER" && i("checks") > 2) Math.floorMod(-kotlin.math.floor(shift + 0.001f).toInt(), slots) else 0
    for (k in 0 until slots) {
        val q = (first + k) % slots
        val s = (q + 0.5f + shift + phase) * d
        val f = factor(q, s)
        if (f < 0.03f) continue
        per.at(s, o)
        val odd = q % 2 == 1
        val sc = (if (motion == 2 || motion == 3) 0.8f + 0.2f * f else 1f) * (if (odd) small else 1f)
        c.save()
        c.translate(o[0], o[1])
        c.rotate(Math.toDegrees(atan2(o[3], o[2]).toDouble()).toFloat())
        if (stagger != 0f) c.translate(0f, if (odd) stagger else -stagger)
        if (flip) c.scale(1f, -1f)
        if (turn != 0f) c.rotate(turn)
        if (odd && zig != 0f) c.rotate(zig)
        if (shape == 0) stamp(c, p, path, key, r * sc, d, q, fade(ca(q), f), fade(cb(q), f))
        else borderShape(c, p, path, shape, r * sc, fade(if (q % 2 == 0) ca(q) else cb(q), f))
        c.restore()
    }
}

/** One unit of a pattern drawn around (0, 0): +x runs along the border, +y points into the picture; [r] = half size, [d] = slot width. */
private fun Gx.stamp(c: Canvas, p: Paint, path: Path, key: String, r: Float, d: Float, q: Int, c1: Int, c2: Int) {
    val ev = q % 2 == 0
    val ca = if (ev) c1 else c2
    fun poly(vararg v: Float) {
        path.reset(); path.moveTo(v[0] * r, v[1] * r)
        var k = 2
        while (k < v.size) { path.lineTo(v[k] * r, v[k + 1] * r); k += 2 }
        path.close()
    }
    when (key) {
        "DASH" -> {
            fill(p, c1)
            val hl = d * 0.38f * p("len"); val hw = r * 0.35f * p("weight")
            c.drawRoundRect(-hl, -hw, hl, hw, hw, hw, p)
        }
        "DOTS" -> { fill(p, ca); c.drawCircle(0f, 0f, r * 0.6f, p) }
        "SQUARES" -> { fill(p, ca); c.drawRect(-r * 0.7f, -r * 0.7f, r * 0.7f, r * 0.7f, p) }
        "DIAMONDS" -> { poly(0f, -1f, 0.8f, 0f, 0f, 1f, -0.8f, 0f); fill(p, ca); c.drawPath(path, p) }
        "TRIANGLES" -> {
            val s = if (ev) 1f else -1f
            poly(-1f, -0.7f * s, 1f, -0.7f * s, 0f, 0.8f * s); fill(p, ca); c.drawPath(path, p)
        }
        "HEXAGONS" -> { poly(1f, 0f, 0.5f, 0.87f, -0.5f, 0.87f, -1f, 0f, -0.5f, -0.87f, 0.5f, -0.87f); fill(p, ca); c.drawPath(path, p) }
        "RINGS" -> { stroke(p, ca, r * 0.28f); c.drawCircle(0f, 0f, r * 0.65f, p) }
        "PIXELS" -> for (a in 0..1) for (b2 in 0..1) {
            fill(p, if ((a + b2) % 2 == 0) c1 else c2)
            val x = -r * 0.8f + a * r * 0.85f; val y = -r * 0.8f + b2 * r * 0.85f
            c.drawRect(x, y, x + r * 0.75f, y + r * 0.75f, p)
        }
        "CROSSES" -> {
            fill(p, ca)
            c.drawRoundRect(-r * 0.8f, -r * 0.25f, r * 0.8f, r * 0.25f, r * 0.1f, r * 0.1f, p)
            c.drawRoundRect(-r * 0.25f, -r * 0.8f, r * 0.25f, r * 0.8f, r * 0.1f, r * 0.1f, p)
        }
        "CHEVRONS" -> {
            path.reset(); path.moveTo(-r * 0.55f, -r * 0.85f); path.lineTo(r * 0.55f, 0f); path.lineTo(-r * 0.55f, r * 0.85f)
            stroke(p, ca, r * 0.38f); c.drawPath(path, p)
        }
        "ARROWS" -> { poly(-1f, -0.28f, 0.2f, -0.28f, 0.2f, -0.75f, 1f, 0f, 0.2f, 0.75f, 0.2f, 0.28f, -1f, 0.28f); fill(p, ca); c.drawPath(path, p) }
        "SPIKES" -> {
            path.reset(); path.moveTo(-d * 0.5f, -r); path.lineTo(d * 0.5f, -r); path.lineTo(0f, r); path.close()
            fill(p, ca); c.drawPath(path, p)
        }
        "TEETH" -> {
            val h = if (ev) r * 2f else r * 1.1f
            fill(p, ca); c.drawRect(-d * 0.5f - 0.5f, -r, d * 0.5f + 0.5f, -r + h, p)
        }
        "TICKET" -> {
            fill(p, c1); c.drawRect(-d * 0.5f - 0.5f, -r, d * 0.5f + 0.5f, r, p)
            fill(p, c2); c.drawCircle(0f, -r, min(d * 0.38f, r * 0.7f), p)
            c.drawCircle(0f, r * 0.55f, r * 0.12f, p)
        }
        "TICKS" -> {
            val h = if (q % i("major").coerceAtLeast(2) == 0) r * 1.9f else r * 1.1f
            fill(p, c1); c.drawRect(-r * 0.13f, -r, r * 0.13f, -r + h, p)
        }
        "HEARTS" -> { heart(path, 0f, 0f, r * 0.95f); fill(p, ca); c.drawPath(path, p) }
        "STARS" -> { star(path, 0f, 0f, r, 5, 0.45f); fill(p, ca); c.drawPath(path, p) }
        "SPARKLES" -> {
            star(path, 0f, 0f, r * 1.1f, 4, 0.22f); fill(p, c1); c.drawPath(path, p)
            fill(p, c2); c.drawCircle(0f, 0f, r * 0.16f, p)
        }
        "FLOWERS" -> {
            fill(p, c1)
            for (k in 0 until 5) { val a = TAU * k / 5f; c.drawCircle(cos(a) * r * 0.5f, sin(a) * r * 0.5f, r * 0.38f, p) }
            fill(p, c2); c.drawCircle(0f, 0f, r * 0.28f, p)
        }
        "MOONS" -> {
            val a = Path().apply { addCircle(0f, 0f, r * 0.85f, Path.Direction.CW) }
            val b2 = Path().apply { addCircle(r * 0.4f, -r * 0.1f, r * 0.72f, Path.Direction.CW) }
            a.op(b2, Path.Op.DIFFERENCE)
            fill(p, ca); c.drawPath(a, p)
        }
        "BUBBLES" -> {
            val rb = r * (0.55f + 0.45f * hash(q, 3))
            stroke(p, c1, max(1f, rb * 0.14f)); c.drawCircle(0f, 0f, rb, p)
            fill(p, fade(c1, 0.15f)); c.drawCircle(0f, 0f, rb, p)
            fill(p, c2); c.drawCircle(-rb * 0.35f, -rb * 0.35f, rb * 0.16f, p)
        }
        "LEAVES" -> {
            c.rotate(if (ev) 30f else -30f)
            path.reset(); path.moveTo(-r, 0f); path.quadTo(0f, -r * 0.85f, r, 0f); path.quadTo(0f, r * 0.85f, -r, 0f)
            fill(p, ca); c.drawPath(path, p)
            stroke(p, if (ev) c2 else c1, r * 0.08f); c.drawLine(-r * 0.85f, 0f, r * 0.7f, 0f, p)
        }
        "FLAMES" -> {
            val sway = r * 0.35f * osc(1 + q % 2, hash(q, 2))
            path.reset(); path.moveTo(-r * 0.7f, -r); path.quadTo(-r * 0.95f, -r * 0.1f, sway, r * 1.05f); path.quadTo(r * 0.95f, -r * 0.1f, r * 0.7f, -r); path.close()
            fill(p, c1); c.drawPath(path, p)
            path.reset(); path.moveTo(-r * 0.38f, -r); path.quadTo(-r * 0.5f, -r * 0.1f, sway * 0.6f, r * 0.45f); path.quadTo(r * 0.5f, -r * 0.1f, r * 0.38f, -r); path.close()
            fill(p, c2); c.drawPath(path, p)
        }
        "BOLTS" -> {
            poly(-0.3f, -1f, 0.5f, -0.1f, 0.05f, -0.1f, 0.35f, 1f, -0.5f, 0.15f, -0.05f, 0.15f)
            fill(p, c1); c.drawPath(path, p)
            stroke(p, c2, r * 0.1f); c.drawPath(path, p)
        }
        "GEMS" -> {
            poly(-0.5f, -0.75f, 0.5f, -0.75f, 0.95f, -0.1f, 0f, 0.9f, -0.95f, -0.1f)
            fill(p, c1); c.drawPath(path, p)
            path.reset()
            path.moveTo(-0.95f * r, -0.1f * r); path.lineTo(0.95f * r, -0.1f * r)
            path.moveTo(-0.5f * r, -0.75f * r); path.lineTo(-0.28f * r, -0.1f * r); path.lineTo(0f, 0.9f * r)
            path.moveTo(0.5f * r, -0.75f * r); path.lineTo(0.28f * r, -0.1f * r); path.lineTo(0f, 0.9f * r)
            stroke(p, c2, r * 0.09f); c.drawPath(path, p)
        }
        "LINKS" -> {
            stroke(p, ca, r * 0.26f)
            if (ev) c.drawRoundRect(-r * 1.15f, -r * 0.5f, r * 1.15f, r * 0.5f, r * 0.5f, r * 0.5f, p)
            else c.drawRoundRect(-r * 0.45f, -r * 0.5f, r * 0.45f, r * 0.5f, r * 0.45f, r * 0.45f, p)
        }
        "FILM" -> { fill(p, c2); c.drawRoundRect(-d * 0.28f, -r * 0.45f, d * 0.28f, r * 0.45f, r * 0.2f, r * 0.2f, p) }
        "CHECKER" -> for (row in 0 until i("checks")) {
            fill(p, if ((q + row) % 2 == 0) c1 else c2)
            val y = (row - (i("checks") - 1) / 2f) * d
            c.drawRect(-d * 0.5f - 0.5f, y - d * 0.5f, d * 0.5f + 0.5f, y + d * 0.5f, p)
        }
        "CANDY" -> {
            val bh = r * 1.1f; val k = p("slant") * bh
            path.reset()
            path.moveTo(-d * 0.5f + k, -bh); path.lineTo(d * 0.5f + k, -bh); path.lineTo(d * 0.5f - k, bh); path.lineTo(-d * 0.5f - k, bh); path.close()
            fill(p, ca); c.drawPath(path, p)
        }
    }
}

/** A sweep gradient around the frame's middle that turns [turns] times per loop (null = a single color is used). */
private fun Gx.sweep(rect: RectF, colors: IntArray, turns: Int): SweepGradient {
    val g = SweepGradient(rect.centerX(), rect.centerY(), colors, null)
    val m = Matrix(); m.setRotate(360f * turns * t, rect.centerX(), rect.centerY())
    g.setLocalMatrix(m)
    return g
}

/** Colors for the sweep of the tube and glow: rainbow, the two colors (March) or a bright spot (Chase); null = a plain color. */
private fun Gx.sweepColors(motion: Int, colorful: Boolean, c1: Int, c2: Int): IntArray? = when {
    colorful -> IntArray(7) { fromHsv(it / 6f, 0.75f, 1f) }
    motion == 1 -> intArrayOf(c1, c2, c1)
    motion == 4 -> intArrayOf(c1, fade(c1, 0.2f), c1)
    else -> null
}

private fun Gx.flicker(motion: Int) = when (motion) {
    2 -> 0.35f + 0.65f * pulse(sp)
    3 -> 0.6f + 0.4f * (0.5f + 0.5f * tnoise(max(1, abs(sp)), 0.3f))
    else -> 1f
}

private fun Gx.glow(c: Canvas, p: Paint, base: RectF, r: Float, motion: Int, colorful: Boolean, c1: Int) {
    val layers = 10
    val gw = r * 5f
    val f = flicker(motion)
    val cols = sweepColors(motion, colorful, c1, c1)
    val sh: Shader? = cols?.let { sweep(base, it, if (motion == 1 || motion == 4) sp else 0) }
    val rrBase = min(base.width(), base.height()) * 0.08f
    for (k in 0 until layers) {
        val w = gw * (1f - k / layers.toFloat())
        if (w * 2f > min(base.width(), base.height())) continue
        val rc = RectF(base.left + w / 2f, base.top + w / 2f, base.right - w / 2f, base.bottom - w / 2f)
        stroke(p, c1, w)
        if (sh != null) p.shader = sh
        p.alpha = (A(c1) * 0.12f * f).toInt().coerceIn(0, 255)
        val rad = max(0f, rrBase - w / 2f)
        c.drawRoundRect(rc, rad, rad, p)
    }
    p.shader = null
}

private fun Gx.neon(c: Canvas, p: Paint, rect: RectF, line: Path, r: Float, motion: Int, colorful: Boolean, c1: Int, c2: Int) {
    val f = flicker(motion)
    val cols = sweepColors(motion, colorful, c1, c2)
    val sh: Shader? = cols?.let { sweep(rect, it, if (motion == 1 || motion == 4) sp else 0) }
    // a halo of the accent color, then the tube, then its hot core
    stroke(p, c2, r * 3f); p.alpha = (A(c2) * 0.12f * f).toInt().coerceIn(0, 255); c.drawPath(line, p)
    val layers = floatArrayOf(1.9f, 1.3f, 0.85f)
    val alphas = floatArrayOf(0.18f, 0.35f, 0.7f)
    for (k in layers.indices) {
        stroke(p, c1, r * layers[k])
        if (sh != null) p.shader = sh
        p.alpha = (A(c1) * alphas[k] * f).toInt().coerceIn(0, 255)
        c.drawPath(line, p)
    }
    p.shader = null
    stroke(p, mix(c1, -1, 0.8f), r * 0.32f); p.alpha = (255 * f).toInt().coerceIn(0, 255)
    c.drawPath(line, p)
}

private fun Gx.brackets(c: Canvas, p: Paint, rect: RectF, rr: Float, r: Float, line: Float, motion: Int, colorful: Boolean, c1: Int, c2: Int) {
    val arm = r * 5f * (if (motion == 1) 1f + 0.25f * osc(sp) else 1f) * p("arm")
    val rad = min(rr, arm * 0.6f)
    val style = i("corner")
    val dots = p("dots") >= 0.5f
    val path = Path()
    for (k in 0 until 4) {
        val f = when (motion) {
            2 -> 0.35f + 0.65f * pulse(sp)
            3 -> 0.15f + 0.85f * (0.5f + 0.5f * osc(sp, hash(k, 1)))
            4 -> 0.25f + 0.75f * (0.5f + 0.5f * cos(TAU * (sp * t - k / 4f)))
            else -> 1f
        }
        val a = if (colorful) fromHsv(k / 4f, 0.75f, 1f) else c1
        val b2 = if (colorful) fromHsv(k / 4f + 0.5f, 0.8f, 0.9f) else c2
        val left = k == 0 || k == 3
        val top = k < 2
        val x = if (left) rect.left else rect.right; val sx = if (left) 1f else -1f
        val y = if (top) rect.top else rect.bottom; val sy = if (top) 1f else -1f
        path.reset()
        when (style) {
            1 -> { path.moveTo(x + sx * arm, y); path.lineTo(x, y); path.lineTo(x, y + sy * arm) }
            2 -> {
                val cut = max(rad, arm * 0.4f)
                path.moveTo(x + sx * arm, y); path.lineTo(x + sx * cut, y); path.lineTo(x, y + sy * cut); path.lineTo(x, y + sy * arm)
            }
            3 -> { path.moveTo(x + sx * arm, y); path.quadTo(x, y, x, y + sy * arm) }
            4 -> { path.moveTo(x, y); path.lineTo(x + sx * arm * 0.7f, y); path.lineTo(x, y + sy * arm * 0.7f); path.close() }
            else -> { path.moveTo(x + sx * arm, y); path.lineTo(x + sx * rad, y); path.quadTo(x, y, x, y + sy * rad); path.lineTo(x, y + sy * arm) }
        }
        if (style == 4) { fill(p, fade(a, f)); c.drawPath(path, p) }
        stroke(p, fade(a, f), line); c.drawPath(path, p)
        if (dots) { fill(p, fade(b2, f)); c.drawCircle(x + sx * line * 1.9f, y + sy * line * 1.9f, line * 0.6f, p) }
    }
}

/**
 * Registers one of the 100 more borders ([BorderSets.MORE], by [key], e.g. "VIG_SOFT"): label, menu
 * category and the two default colors come from there. Always blend Over: the renderer swaps a
 * border's result in for the element ([Effects.apply]), so the kernel must draw the element itself
 * first (see [drawElement] / [content]). Use [GenK.Draw] only (canvas drawing: hardware accelerated
 * on the GPU backend, no separate GPU port needed); never [GenK.Field].
 */
fun GenReg.bfx(key: String, description: String, params: List<com.subspace.stickerlab.data.ParamSpec>, k: GenK) {
    val pat = BorderSets.MORE.first { it.key == key }
    fx(
        EffectType.valueOf(BorderSets.typeName(pat)), pat.label, EffectGroup.OVERLAY, description, params, k,
        colors = listOf(col("main", "Main", pat.main), col("accent", "Accent", pat.accent)),
        blend = ModBlend.OVER, clip = false,
    )
}
