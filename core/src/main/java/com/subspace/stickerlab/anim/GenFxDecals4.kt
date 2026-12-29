package com.subspace.stickerlab.anim

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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

/* The seventh set, part two: around & floating, bubbles & signs, stamps & badges. */

fun GenReg.decalFx4() {
    aroundDecals4(); bubbleDecals4(); badgeDecals4()
}

/** A multiplier setting (×, 1 = as the effect draws it by default). */
internal fun GenReg.times(key: String, label: String, max: Float = 3f, track: TrackHint = TrackHint.WIDTH) =
    f(key, label, 0.2f, max, 1f, track, "×%.2f")

/** How an orbit lies: its tilt and how flat its ellipse is ([flat] = height / width). */
private fun GenReg.orbitParams(flat: Float) =
    listOf(ang("tilt", "Orbit tilt", 0f), f("flat", "Orbit height", 0f, 1f, flat, TrackHint.HEIGHT))

// ---- around & floating ---------------------------------------------------------------------------

private fun GenReg.aroundDecals4() {
    decal(
        EffectType.HEART_ORBIT, "Heart orbit", "Little hearts circling around the head.",
        listOf(n("count", "Hearts", 2, 10, 5, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", -4, 4, 1), times("item", "Heart size")) + orbitParams(0.3f), "Head",
        listOf(col("color", "Hearts", 0xFFFF3D6E)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.2f); val r0 = rad * (0.4f + p("size") * 0.6f); val nh = i("count"); val path = Path()
        val fl = p("flat")
        dcTurned(c, p("tilt"), hd.x, hd.y) { for (k in 0 until nh) {
            val a = TAU * (sp * t + k / nh.toFloat()); val x = hd.x + cos(a) * r0; val y = hd.y + sin(a) * r0 * fl
            heart(path, x, y, u * 0.018f * (0.8f + 0.3f * sin(a)) * p("item")); fill(p, col("color")); c.drawPath(path, p)
        } }
        true
    }
    decal(
        EffectType.STAR_ORBIT, "Star orbit", "Spinning stars circling the head.",
        listOf(n("count", "Stars", 2, 10, 5, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", -4, 4, 1), times("item", "Star size"), n("points", "Points", 4, 8, 5, TrackHint.PLAIN)) + orbitParams(0.3f), "Head",
        listOf(col("color", "Stars", 0xFFFFD23F)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.2f); val r0 = rad * (0.4f + p("size") * 0.6f); val ns = i("count"); val path = Path()
        val fl = p("flat"); val pts = i("points")
        dcTurned(c, p("tilt"), hd.x, hd.y) { for (k in 0 until ns) {
            val a = TAU * (-sp * t + k / ns.toFloat()); val x = hd.x + cos(a) * r0; val y = hd.y + sin(a) * r0 * fl
            star(path, x, y, u * 0.022f * (0.8f + 0.3f * sin(a)) * p("item"), pts, 0.45f, TAU / pts * 2f * sp * t)
            dcShape(c, p, path, col("color"), u * 0.003f)
        } }
        true
    }
    decal(
        EffectType.FIRE_RING, "Ring of fire", "Flickering flames standing in a ring around the element.",
        listOf(n("count", "Flames", 6, 24, 12, TrackHint.PLAIN), size("Ring size", 0.5f), speed("Flicker", 1, 8, 3), times("item", "Flame size"), times("tall", "Flame height"), f("flat", "Ring height", 0f, 1f, 0.25f, TrackHint.HEIGHT)), "Center",
        listOf(col("a", "Flames", 0xFFFF6A00), col("b", "Core", 0xFFFFE14D)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.75f); val rx = bounds.width() * (0.45f + p("size") * 0.3f); val nf = i("count"); val path = Path()
        for (k in 0 until nf) {
            val a = TAU * k / nf; val x = ce.x + cos(a) * rx; val y = ce.y + sin(a) * rx * p("flat")
            val fs = u * 0.03f * (0.8f + 0.35f * (0.5f + 0.5f * osc(sp, hash(k, 1)))) * p("item")
            dcScaled(c, 1f, 1.6f * p("tall"), x, y) { dcDrop(path, x, y, fs * 0.6f); fill(p, fade(col("a"), 0.9f)); c.drawPath(path, p) }
            dcScaled(c, 1f, 1.4f * p("tall"), x, y + fs * 0.2f) { dcDrop(path, x, y + fs * 0.2f, fs * 0.3f); fill(p, col("b")); c.drawPath(path, p) }
        }
        true
    }
    decal(
        EffectType.ELECTRIC_RING, "Electric ring", "A crackling ring of lightning around the element.",
        listOf(size("Ring size", 0.4f), speed("Crackles", 1, 8, 4), times("jag", "Jaggedness"), n("rings", "Rings", 1, 3, 1, TrackHint.PLAIN), lineW(), lineSoft()), "Center", listOf(col("color", "Lightning", 0xFF7FD8FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.5f + p("size") * 0.3f); val ry = bounds.height() * (0.5f + p("size") * 0.3f)
        val st = step(sp * 8); val np = 48; val path = Path()
        for (ring in 0 until i("rings")) {
        path.reset(); val grow = 1f - 0.14f * ring
        for (k in 0..np) {
            val a = TAU * k / np; val j = (1f + 0.08f * (hash(k % np, st, 1 + ring * 2) - 0.5f) * 2f * p("jag")) * grow
            val x = ce.x + cos(a) * rx * j; val y = ce.y + sin(a) * ry * j
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        stroke(p, fade(col("color"), 0.4f), u * 0.016f); c.drawPath(path, p)
        stroke(p, mix(col("color"), -1, 0.7f), u * 0.004f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.RAINBOW_RING, "Rainbow ring", "A shimmering rainbow halo ring around the element.",
        listOf(size("Ring size", 0.4f), speed("Shimmers", 0, 4, 1), n("bands", "Bands", 1, 10, 6, TrackHint.PLAIN), times("gap", "Band spacing"), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Center",
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.5f + p("size") * 0.3f); val ry = bounds.height() * (0.5f + p("size") * 0.3f)
        val w = u * 0.008f
        val nb = i("bands"); val g = w * p("gap")
        dcTurned(c, p("tilt"), ce.x, ce.y) { for (k in 0 until nb) {
            stroke(p, fade(fromHsv(k / nb.toFloat() + sp * t, 0.75f, 1f), 0.85f), w)
            c.drawOval(ce.x - rx - k * g, ce.y - ry - k * g, ce.x + rx + k * g, ce.y + ry + k * g, p)
        } }
        true
    }
    decal(
        EffectType.COMET_ORBIT, "Comet orbit", "A glowing comet with a long tail circling the element.",
        listOf(size("Orbit", 0.5f), speed("Laps", -4, 4, 1), n("count", "Comets", 1, 5, 1, TrackHint.PLAIN), times("tail", "Tail length"), times("item", "Comet size")) + orbitParams(0.4f), "Center", listOf(col("color", "Comet", 0xFF9FE8FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.7f + p("size") * 0.6f); val cc = col("color")
        val nc = i("count"); val fl = p("flat"); val s = p("item"); val step = (if (sp < 0) -0.06f else 0.06f) * p("tail")
        dcTurned(c, p("tilt"), ce.x, ce.y) { for (j in 0 until nc) {
            val off = TAU * j / nc
            val drawn = ownTrail(c, 32, u * 0.02f * s, cc) { f, o -> val a = TAU * (sp * t) - f * 16f * step + off; o.set(ce.x + cos(a) * r0, ce.y + sin(a) * r0 * fl) }
            if (!drawn) for (k in 0 until 16) {
                val a = TAU * (sp * t) - k * step + off; val x = ce.x + cos(a) * r0; val y = ce.y + sin(a) * r0 * fl
                fill(p, fade(cc, (1f - k / 16f) * 0.7f)); c.drawCircle(x, y, u * 0.012f * (1f - k / 20f) * s, p)
            }
            val a = TAU * sp * t + off; val x = ce.x + cos(a) * r0; val y = ce.y + sin(a) * r0 * fl
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, u * 0.04f * s, intArrayOf(-1, fade(cc, 0.6f), fade(cc, 0f)), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, u * 0.04f * s, p); p.shader = null
        } }
        true
    }
    decal(
        EffectType.SAKURA_PETALS, "Sakura petals", "Pink cherry blossom petals drifting down around the element.",
        listOf(n("count", "Petals", 4, 30, 14, TrackHint.PLAIN), speed("Falls / loop", 1, 4, 1), seed(), times("item", "Petal size"), f("wind", "Wind", -1f, 1f, 0f, TrackHint.WIDTH), ch("shape", "Shape", 0, "Petal", "Round", "Star")), null,
        listOf(col("color", "Petals", 0xFFFFB7CE)),
    ) { c, p ->
        val path = Path()
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val x = bounds.left + bounds.width() * (hash(k, 2) * 1.4f - 0.2f) + u * 0.03f * sin(TAU * (2 * q + hash(k, 3))) + p("wind") * bounds.width() * (q - 0.5f)
            val y = bounds.top - bounds.height() * 0.1f + q * bounds.height() * 1.2f; val s = u * (0.012f + 0.008f * hash(k, 4)) * p("item")
            dcTurned(c, 360f * (q * 2f + hash(k, 5)), x, y) {
                dcScaled(c, 1f, 0.4f + 0.6f * abs(sin(TAU * (3 * q + hash(k, 6)))), x, y) {
                    when (i("shape")) { 1 -> { path.reset(); path.addCircle(x, y, s * 0.85f, Path.Direction.CW) }; 2 -> star(path, x, y, s * 1.2f, 5, 0.45f); else -> heart(path, x, y, s) }; fill(p, fade(col("color"), dcLife(q, 0.1f, 0.2f))); c.drawPath(path, p)
                }
            }
        }
        true
    }
    decal(
        EffectType.FEATHERS, "Feathers", "Soft feathers drifting down and swinging side to side.",
        listOf(n("count", "Feathers", 1, 10, 4, TrackHint.PLAIN), speed("Falls / loop", 1, 4, 1), seed(), times("item", "Feather size"), times("swing", "Swing"), lineW(), lineSoft()), null,
        listOf(col("color", "Feathers", 0xFFF8F8FF), col("quill", "Quill", 0xFF9AA0B5)),
    ) { c, p ->
        val path = Path()
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val sw = sin(TAU * (2 * q + hash(k, 2)))
            val x = bounds.left + bounds.width() * hash(k, 3) + sw * u * 0.05f * p("swing"); val y = bounds.top - u * 0.05f + q * (bounds.height() + u * 0.1f)
            val s = u * (0.03f + 0.02f * hash(k, 4)) * p("item")
            dcTurned(c, 30f * sw + 20f, x, y) {
                path.reset(); path.moveTo(x, y - s); path.quadTo(x + s * 0.4f, y, x, y + s); path.quadTo(x - s * 0.4f, y, x, y - s); path.close()
                dcShape(c, p, path, fade(col("color"), dcLife(q)), s * 0.04f, fade(col("quill"), dcLife(q)))
                stroke(p, fade(col("quill"), dcLife(q)), s * 0.05f); c.drawLine(x, y - s * 0.8f, x, y + s * 1.3f, p)
            }
        }
        true
    }
    decal(
        EffectType.RISING_BUBBLES, "Rising bubbles", "Bubbles rising up from the element, wobbling.",
        listOf(n("count", "Bubbles", 3, 24, 10, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), seed(), times("item", "Bubble size"), times("rise", "Height"), times("spread", "Spread"), lineW(), lineSoft()), "Where they start",
        listOf(col("color", "Bubbles", 0xFFBFEAFF)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.8f)
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val x = src.x + (hash(k, 2) - 0.5f) * bounds.width() * p("spread") + u * 0.015f * sin(TAU * (3 * q + hash(k, 3)))
            val y = src.y - q * rad * 1.6f * p("rise"); val r = u * (0.008f + 0.014f * hash(k, 4)) * p("item"); val a = dcLife(q, 0.1f, 0.2f)
            stroke(p, fade(col("color"), a), max(1f, r * 0.15f)); c.drawCircle(x, y, r, p)
            fill(p, fade(-1, a)); c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.2f, p)
        }
        true
    }
    decal(
        EffectType.CONFETTI_BURST, "Confetti burst", "A burst of confetti popping out of the element and falling.",
        listOf(n("count", "Pieces", 8, 40, 20, TrackHint.PLAIN), speed("Bursts / loop", 1, 4, 1), seed(), ang("angle", "Direction", -90f), times("spread", "Spread"), times("power", "Power"), times("item", "Piece size"), ch("shape", "Shape", 0, "Strips", "Dots", "Stars"), ch("colors", "Colors", 0, "Rainbow", "One color")), "Burst center",
        listOf(col("color", "Pieces", 0xFFFFD23F)),
    ) { c, p ->
        val path = Path(); val shape = i("shape"); val one = i("colors") == 1
        val ce = anchorAt(0.5f, 0.3f); val q = fr(sp * t)
        for (k in 0 until i("count")) {
            val a = Math.toRadians(p("angle").toDouble()).toFloat() + (hash(k, 1) - 0.5f) * 2.4f * p("spread"); val v = rad * (0.6f + 0.6f * hash(k, 2)) * p("power")
            val x = ce.x + cos(a) * v * q; val y = ce.y + sin(a) * v * q + q * q * rad * 1.2f
            val s = u * 0.008f * p("item"); val al = 1f - sm(0.75f, 1f, q)
            dcTurned(c, 720f * q * (hash(k, 3) - 0.5f), x, y) {
                fill(p, fade(if (one) col("color") else fromHsv(hash(k, 4), 0.75f, 1f), al))
                when (shape) {
                    1 -> c.drawCircle(x, y, s * 0.8f, p)
                    2 -> { star(path, x, y, s * 1.3f); c.drawPath(path, p) }
                    else -> c.drawRect(x - s, y - s * 0.5f * abs(cos(TAU * (4 * q + hash(k, 5)))) - 0.5f, x + s, y + s * 0.5f, p)
                }
            }
        }
        true
    }
    decal(
        EffectType.GEM_ORBIT, "Gem orbit", "Rainbow gems orbiting the element, glinting.",
        listOf(n("count", "Gems", 2, 10, 5, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", -4, 4, 1), times("item", "Gem size"), ch("colors", "Colors", 0, "Rainbow", "One color")) + orbitParams(0.35f), "Center",
        listOf(col("color", "Gems", 0xFF4FD6FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.45f); val r0 = rad * (0.6f + p("size") * 0.6f); val ng = i("count"); val path = Path()
        val fl = p("flat"); val one = i("colors") == 1
        dcTurned(c, p("tilt"), ce.x, ce.y) { for (k in 0 until ng) {
            val a = TAU * (sp * t + k / ng.toFloat()); val x = ce.x + cos(a) * r0; val y = ce.y + sin(a) * r0 * fl
            val r = u * 0.02f * (0.8f + 0.3f * sin(a)) * p("item")
            dcShape(c, p, dcPoly(path, x, y - r, x + r * 0.7f, y - r * 0.3f, x, y + r, x - r * 0.7f, y - r * 0.3f), if (one) col("color") else fromHsv(k / ng.toFloat(), 0.6f, 1f), r * 0.1f, -1)
        } }
        true
    }
    decal(
        EffectType.MAGIC_CIRCLE, "Magic circle", "A glowing rune circle turning under the element's feet.",
        listOf(size("Circle size", 0.5f), speed("Turns", -4, 4, 1), n("sides", "Star sides", 3, 8, 3, TrackHint.PLAIN), f("flat", "Perspective", 0.05f, 1f, 0.3f, TrackHint.HEIGHT), lineW(), lineSoft()), "Feet", listOf(col("color", "Glow", 0xFFB46CFF)),
    ) { c, p ->
        val ft = anchorAt(0.5f, 1f); val rx = bounds.width() * (0.35f + p("size") * 0.35f); val cc = col("color")
        dcScaled(c, 1f, p("flat"), ft.x, ft.y) {
            val sides = i("sides")
            dcTurned(c, 360f * sp * t / (2 * sides), ft.x, ft.y) {
                stroke(p, fade(cc, 0.35f), u * 0.014f); c.drawCircle(ft.x, ft.y, rx, p)
                stroke(p, cc, u * 0.004f); c.drawCircle(ft.x, ft.y, rx, p); c.drawCircle(ft.x, ft.y, rx * 0.85f, p)
                val path = Path()
                val v = FloatArray(sides * 2)
                for (o in 0..1) {
                    // the second polygon is the first one turned to sit between its corners
                    val a0 = -PIF / 2f + o * (if (sides % 2 == 1) PIF else PIF / sides)
                    for (k in 0 until sides) { v[k * 2] = ft.x + cos(a0 + TAU * k / sides) * rx * 0.85f; v[k * 2 + 1] = ft.y + sin(a0 + TAU * k / sides) * rx * 0.85f }
                    c.drawPath(dcPoly(path, *v), p)
                }
                fill(p, cc); for (k in 0 until sides * 4) { val a = TAU * k / (sides * 4); c.drawCircle(ft.x + cos(a) * rx * 0.925f, ft.y + sin(a) * rx * 0.925f, u * 0.004f, p) }
            }
        }
        true
    }
    decal(
        EffectType.GROUND_SHADOW, "Ground shadow", "A soft cartoon shadow under the element, breathing with it.",
        listOf(size("Shadow size", 0.5f), f("dark", "Darkness", 0f, 1f, 0.5f, TrackHint.PLAIN), speed("Pulses", 0, 8, 0), f("flat", "Shadow height", 0.05f, 1f, 0.22f, TrackHint.HEIGHT), f("shift", "Shift sideways", -1f, 1f, 0f, TrackHint.WIDTH)), "Feet",
        listOf(col("color", "Shadow", 0xFF000000)),
    ) { c, p ->
        val ft0 = anchorAt(0.5f, 1f); val ftx = ft0.x + p("shift") * bounds.width() * 0.5f; val ft = android.graphics.PointF(ftx, ft0.y); val rx = bounds.width() * (0.25f + p("size") * 0.35f) * (if (sp == 0) 1f else 0.85f + 0.15f * pulse())
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(ft.x, ft.y, rx, intArrayOf(withA(col("color"), (p("dark") * 200).toInt()), withA(col("color"), 0)), null, Shader.TileMode.CLAMP)
        dcScaled(c, 1f, p("flat"), ft.x, ft.y) { c.drawCircle(ft.x, ft.y, rx, p) }
        p.shader = null
        true
    }
    decal(
        EffectType.CUPID_ARROW, "Cupid's arrow", "An arrow with a heart tip shot right through the element.",
        listOf(ang("angle", "Angle", -20f), size("Length", 0.5f), speed("Wobbles", 0, 8, 2), ch("tip", "Tip", 0, "Heart", "Arrowhead", "Star"), times("head", "Tip and feather size", 3f), b("flip", "Points left", false), lineW(), lineSoft()), "Center",
        listOf(col("color", "Arrow", 0xFFC9A13A), col("heart", "Heart", 0xFFFF2D55), col("feather", "Feathers (see-through = like the heart)", 0x00FFFFFF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.45f); val ln = bounds.width() * (0.4f + p("size") * 0.3f); val s = u * 0.03f * p("head"); val fc = if (A(col("feather")) > 0) col("feather") else col("heart"); val fd = if (i("flip") == 1) 180f else 0f
        dcTurned(c, p("angle") + dcWob(3f) + fd, ce.x, ce.y) {
            stroke(p, col("color"), s * 0.25f); c.drawLine(ce.x - ln, ce.y, ce.x - ln * 0.35f, ce.y, p); c.drawLine(ce.x + ln * 0.35f, ce.y, ce.x + ln - s, ce.y, p)
            val path = Path(); val tx = ce.x + ln
            when (i("tip")) {
                0 -> dcTurned(c, 90f, ce.x + ln, ce.y) { heart(path, ce.x + ln, ce.y, s * 0.9f); fill(p, col("heart")); c.drawPath(path, p) }
                1 -> { fill(p, col("heart")); c.drawPath(dcPoly(path, tx + s, ce.y, tx - s * 0.8f, ce.y - s * 0.8f, tx - s * 0.35f, ce.y, tx - s * 0.8f, ce.y + s * 0.8f), p) }
                else -> { star(path, tx, ce.y, s * 1.1f); fill(p, col("heart")); c.drawPath(path, p) }
            }
            for (k in 0..2) { val fx = ce.x - ln + k * s * 0.5f; fill(p, fc); c.drawPath(dcPoly(path, fx, ce.y, fx - s * 0.4f, ce.y - s * 0.6f, fx + s * 0.1f, ce.y - s * 0.6f, fx + s * 0.5f, ce.y), p); c.drawPath(dcPoly(path, fx, ce.y, fx - s * 0.4f, ce.y + s * 0.6f, fx + s * 0.1f, ce.y + s * 0.6f, fx + s * 0.5f, ce.y), p) }
        }
        true
    }
    decal(
        EffectType.STAR_SHOWER, "Star shower", "Little stars streaking down diagonally with sparkling trails.",
        listOf(n("count", "Stars", 2, 16, 6, TrackHint.PLAIN), speed("Falls / loop", 1, 4, 1), seed(), f("slant", "Slant", -2f, 2f, 1f, TrackHint.WIDTH), times("tail", "Trail length"), times("item", "Star size")), null,
        listOf(col("color", "Stars", 0xFFFFE9A8)),
    ) { c, p ->
        val path = Path()
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val x0 = bounds.left + bounds.width() * (hash(k, 2) * 1.2f - 0.1f)
            val sl = p("slant"); val tx = u * 0.08f * sl * p("tail"); val ty = u * 0.16f * p("tail"); val x = x0 - q * bounds.width() * 0.4f * sl; val y = bounds.top - u * 0.05f + q * (bounds.height() + u * 0.1f); val a = dcLife(q, 0.1f, 0.2f)
            p.reset(); p.isAntiAlias = true; p.strokeWidth = u * 0.006f; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
            p.shader = LinearGradient(x, y, x + tx, y - ty, fade(col("color"), a), fade(col("color"), 0f), Shader.TileMode.CLAMP)
            c.drawLine(x, y, x + tx, y - ty, p); p.shader = null
            star(path, x, y, u * 0.016f * p("item"), 5, 0.45f, TAU * q); fill(p, fade(col("color"), a)); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.ZAP_SPARKS, "Zap sparks", "Small electric zaps crackling at random spots around the element.",
        listOf(n("count", "Sparks", 2, 12, 5, TrackHint.PLAIN), speed("Zaps", 1, 8, 4), seed(), times("item", "Spark size"), times("dist", "Distance", 2f), lineW(), lineSoft()), null,
        listOf(col("color", "Sparks", 0xFFFFF15A)),
    ) { c, p ->
        val st = step(sp * 4); val path = Path()
        for (k in 0 until i("count")) {
            val a = TAU * hash(k, st, 1); val x = bounds.centerX() + cos(a) * bounds.width() * 0.55f * p("dist"); val y = bounds.centerY() + sin(a) * bounds.height() * 0.55f * p("dist")
            val s = u * 0.03f * p("item"); path.reset(); path.moveTo(x, y - s)
            path.lineTo(x + s * 0.3f, y - s * 0.2f); path.lineTo(x - s * 0.2f, y); path.lineTo(x + s * 0.2f, y + s)
            stroke(p, fade(col("color"), 0.4f), s * 0.25f); c.drawPath(path, p)
            stroke(p, mix(col("color"), -1, 0.6f), s * 0.08f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.FLOWER_RING, "Flower ring", "A ring of flowers slowly turning around the element.",
        listOf(n("count", "Flowers", 4, 16, 8, TrackHint.PLAIN), size("Ring size", 0.5f), speed("Turns", -4, 4, 1), times("item", "Flower size"), ch("colors", "Colors", 0, "Pinks", "Rainbow", "One color")), "Center",
        listOf(col("color", "Petals", 0xFFFF8FB0), col("mid", "Middle", 0xFFFFD23F)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.5f + p("size") * 0.25f); val ry = bounds.height() * (0.5f + p("size") * 0.25f); val nf = i("count")
        for (k in 0 until nf) {
            val a = TAU * (k / nf.toFloat() + sp * t / nf)
            dcFlower(c, p, ce.x + cos(a) * rx, ce.y + sin(a) * ry, u * 0.05f * p("item"), when (i("colors")) { 1 -> fromHsv(a / TAU, 0.6f, 1f); 2 -> col("color"); else -> fromHsv(0.9f + 0.25f * (k % 4) / 4f, 0.45f, 1f) }, col("mid"), a)
        }
        true
    }
    decal(
        EffectType.WIND_SWIRLS, "Wind swirls", "Curly wind lines blowing past the element.",
        listOf(n("count", "Swirls", 1, 6, 3, TrackHint.PLAIN), speed("Gusts", 1, 4, 1), seed(), ch("side", "Blows", 0, "Right", "Left"), times("item", "Swirl size"), lineW(), lineSoft()), null,
        listOf(col("color", "Wind", 0xFFBFD8EE)),
    ) { c, p ->
        val path = Path()
        dcScaled(c, if (i("side") == 1) -1f else 1f, 1f, bounds.centerX(), bounds.centerY()) { for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val y = bounds.top + bounds.height() * (0.2f + 0.6f * hash(k, 2))
            val x = bounds.left - bounds.width() * 0.3f + q * bounds.width() * 1.6f; val s = u * 0.04f * p("item")
            path.reset(); path.moveTo(x - s * 4f, y)
            path.lineTo(x, y); path.cubicTo(x + s * 1.2f, y, x + s * 1.2f, y - s * 1.2f, x + s * 0.4f, y - s * 1.1f); path.cubicTo(x - s * 0.2f, y - s, x - s * 0.1f, y - s * 0.4f, x + s * 0.3f, y - s * 0.5f)
            stroke(p, fade(col("color"), dcLife(q, 0.15f, 0.25f)), u * 0.006f); c.drawPath(path, p)
        } }
        true
    }
    decal(
        EffectType.SOUND_WAVES, "Sound waves", "Sound wave arcs pulsing out from the mouth: loud!",
        listOf(n("count", "Waves", 1, 5, 3, TrackHint.PLAIN), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Pulses", 1, 8, 2), ang("angle", "Angle", 0f), f("sweep", "Arc width", 10f, 360f, 70f, TrackHint.ANGLE, "%.0f°"), times("reach", "Reach"), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Waves", 0xFF1A1A1A)),
    ) { c, p ->
        val m0 = anchorAt(0.6f, 0.65f); val sd = if (p("side") < 0f) 180f else 0f; val nw = i("count"); val sw = p("sweep")
        for (k in 0 until nw) {
            val q = fr(sp * t + k / nw.toFloat()); val r = rad * (0.15f + 0.5f * q * p("reach"))
            stroke(p, fade(col("color"), 1f - q), u * 0.007f); c.drawArc(RectF(m0.x - r, m0.y - r, m0.x + r, m0.y + r), sd + p("angle") - sw / 2f, sw, false, p)
        }
        true
    }
    decal(
        EffectType.SPOTLIGHT_BEAM, "Spotlight beam", "A stage spotlight shining down on the element, swaying.",
        listOf(f("amount", "Brightness", 0f, 1f, 0.5f, TrackHint.PLAIN), speed("Sways", 0, 4, 1), times("width", "Beam width")), "Lit spot",
        listOf(col("color", "Light", 0xFFFFF4C2)),
    ) { c, p ->
        val ft = anchorAt(0.5f, 1f); val wd = bounds.width() * 0.6f * p("width"); val top = frame.top; val sw = dcWob(bounds.width() * 0.15f)
        val cc = col("color"); val a = p("amount")
        val path = Path(); dcPoly(path, ft.x + sw - wd * 0.12f, top, ft.x + sw + wd * 0.12f, top, ft.x + wd, ft.y, ft.x - wd, ft.y)
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, top, 0f, ft.y, fade(cc, 0.15f * a), fade(cc, 0.55f * a), Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = RadialGradient(ft.x, ft.y, wd, intArrayOf(fade(cc, 0.7f * a), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
        dcScaled(c, 1f, 0.2f, ft.x, ft.y) { c.drawCircle(ft.x, ft.y, wd, p) }
        p.shader = null
        true
    }
}

// ---- bubbles & signs -----------------------------------------------------------------------------

private fun GenReg.bubbleDecals4() {
    decal(
        EffectType.CHAT_MESSAGE, "Chat message", "A phone chat bubble with your text, sliding up into view.",
        listOf(size("Bubble size", 0.5f), speed("Pops / loop", 0, 4, 1), ch("tail", "Tail", 0, "Right", "Left")), "Bubble center",
        listOf(col("color", "Bubble", 0xFF2E7DFF), col("ink", "Text", 0xFFFFFFFF)), text = "omw!!",
    ) { c, p ->
        val an = anchorAt(0.9f, 0.05f); val s = rad * (0.3f + p("size") * 0.5f); val txt = m.text.ifEmpty { " " }
        val q = if (sp == 0) 0.5f else fr(sp * t); val k = sm(0f, 0.12f, q); val a = k * (1f - sm(0.9f, 1f, q))
        val ts = dcFit(p, txt, s * 1.2f, s * 0.22f); val tw = dcTextW(p, txt, ts); val y = an.y + (1f - k) * s * 0.3f
        val r = RectF(an.x - tw / 2f - ts * 0.6f, y - ts * 0.8f, an.x + tw / 2f + ts * 0.6f, y + ts * 0.8f)
        val path = Path(); path.addRoundRect(r, ts * 0.8f, ts * 0.8f, Path.Direction.CW)
        val tl = Path(); dcPoly(tl, r.right - ts * 0.8f, r.bottom - ts * 0.6f, r.right + ts * 0.3f, r.bottom + ts * 0.1f, r.right - ts * 0.3f, r.bottom - ts * 0.1f); if (i("tail") == 1) tl.transform(android.graphics.Matrix().apply { setScale(-1f, 1f, r.centerX(), r.centerY()) })
        path.op(tl, Path.Op.UNION)
        fill(p, fade(col("color"), a)); c.drawPath(path, p)
        text(c, p, txt, r.centerX(), r.centerY(), ts, fade(col("ink"), a), bold = false)
        true
    }
    decal(
        EffectType.SCROLL_BANNER, "Scroll", "A parchment scroll unrolled with your text.",
        listOf(size("Scroll size", 0.5f), speed("Unrolls", 0, 4, 1), times("height", "Scroll height", 3f, TrackHint.HEIGHT), lineW(), lineSoft()), "Scroll center",
        listOf(col("color", "Paper", 0xFFF3E2B8), col("ink", "Ink", 0xFF5A3A1A), col("rods", "Rolled ends (see-through = like the paper)", 0x008A5A2A)), text = "Decree", lean = 0.5f to 1.05f,
    ) { c, p ->
        val an = anchorAt(0.5f, 1.05f); val wd = bounds.width() * (0.3f + p("size") * 0.35f); val hh = wd * 0.3f * p("height"); val rod = if (A(col("rods")) > 0) col("rods") else dcInk(col("color"), 0.12f); val rw = wd * 0.3f; val cc = col("color")
        val k = if (sp == 0) 1f else sm(0f, 0.3f, fr(sp * t)); val w = wd * (0.15f + 0.85f * k)
        fill(p, cc); c.drawRect(an.x - w, an.y - hh / 2f, an.x + w, an.y + hh / 2f, p)
        stroke(p, dcInk(cc, 0.3f), rw * 0.04f); c.drawRect(an.x - w, an.y - hh / 2f, an.x + w, an.y + hh / 2f, p)
        for (side in DC_SIDES) {
            val x = an.x + side * w; fill(p, rod); c.drawRoundRect(x - rw * 0.15f, an.y - hh * 0.65f, x + rw * 0.15f, an.y + hh * 0.65f, rw * 0.15f, rw * 0.15f, p)
            stroke(p, if (A(col("rods")) > 0) dcInk(rod, 0.35f) else dcInk(cc, 0.35f), rw * 0.04f); c.drawRoundRect(x - rw * 0.15f, an.y - hh * 0.65f, x + rw * 0.15f, an.y + hh * 0.65f, rw * 0.15f, rw * 0.15f, p)
        }
        if (k > 0.8f) { val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, w * 1.6f, hh * 0.6f), fade(col("ink"), (k - 0.8f) * 5f), bold = false) }
        true
    }
    decal(
        EffectType.WOODEN_SIGN, "Wooden sign", "A wooden plank sign on a post with your text.",
        listOf(size("Sign size", 0.4f), ang("tilt", "Tilt", -4f), speed("Wobbles", 0, 4, 0), b("post", "Post", true), lineW(), lineSoft()), "Sign center",
        listOf(col("color", "Wood", 0xFFB07A44), col("ink", "Text", 0xFF3A2410)), text = "Keep out",
    ) { c, p ->
        val an = anchorAt(0.95f, 0.45f); val s = rad * (0.25f + p("size") * 0.45f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), an.x, an.y + s) {
            if (i("post") == 1) { fill(p, dcInk(cc, 0.2f)); c.drawRect(an.x - s * 0.06f, an.y, an.x + s * 0.06f, an.y + s, p) }
            val r = RectF(an.x - s * 0.7f, an.y - s * 0.3f, an.x + s * 0.7f, an.y + s * 0.25f)
            fill(p, cc); c.drawRoundRect(r, s * 0.05f, s * 0.05f, p)
            stroke(p, dcInk(cc, 0.25f), s * 0.015f); for (k in 1..3) { val y = r.top + r.height() * k / 4f; c.drawLine(r.left + s * 0.1f, y, r.right - s * 0.2f * hash(k, 1), y, p) }
            stroke(p, dcInk(cc, 0.4f), s * 0.03f); c.drawRoundRect(r, s * 0.05f, s * 0.05f, p)
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, r.centerX(), r.centerY(), dcFit(p, txt, r.width() * 0.85f, r.height() * 0.5f), col("ink"))
        }
        true
    }
    decal(
        EffectType.ROAD_SIGN, "Road sign", "A yellow diamond road sign with your text.",
        listOf(size("Sign size", 0.4f), speed("Wobbles", 0, 4, 0), b("post", "Post", true), lineW(), lineSoft()), "Sign center",
        listOf(col("color", "Sign", 0xFFFFC400), col("ink", "Text", 0xFF141414)), text = "CAUTION",
    ) { c, p ->
        val an = anchorAt(0.92f, 0.3f); val s = rad * (0.18f + p("size") * 0.35f)
        dcTurned(c, dcWob(4f), an.x, an.y + s * 2f) {
            if (i("post") == 1) { stroke(p, 0xFF8A8F98.toInt(), s * 0.1f); c.drawLine(an.x, an.y, an.x, an.y + s * 2f, p) }
            val path = Path(); dcPoly(path, an.x, an.y - s, an.x + s, an.y, an.x, an.y + s, an.x - s, an.y)
            dcShape(c, p, path, col("color"), s * 0.08f, col("ink"))
            val ls = dcLines(m.text.ifEmpty { " " }, 8).take(2); var ts = s * 0.3f
            for (l in ls) ts = min(ts, dcFit(p, l, s * 1.0f, s * 0.3f))
            for ((j, l) in ls.withIndex()) text(c, p, l, an.x, an.y + (j - (ls.size - 1) / 2f) * ts * 1.15f, ts, col("ink"))
        }
        true
    }
    decal(
        EffectType.STOP_SIGN, "Stop sign", "A red octagon sign with your text. STOP.",
        listOf(size("Sign size", 0.4f), speed("Wobbles", 0, 4, 0), b("post", "Post", true), n("sides", "Sides", 3, 12, 8, TrackHint.PLAIN), lineW(), lineSoft()), "Sign center",
        listOf(col("color", "Sign", 0xFFD62828), col("ink", "Text", 0xFFFFFFFF)), text = "STOP",
    ) { c, p ->
        val an = anchorAt(0.92f, 0.3f); val s = rad * (0.18f + p("size") * 0.35f)
        dcTurned(c, dcWob(4f), an.x, an.y + s * 2f) {
            if (i("post") == 1) { stroke(p, 0xFF8A8F98.toInt(), s * 0.1f); c.drawLine(an.x, an.y, an.x, an.y + s * 2f, p) }
            val ns = i("sides"); val v = FloatArray(ns * 2); for (k in 0 until ns) { val a = TAU * (k + 0.5f) / ns; v[k * 2] = an.x + cos(a) * s; v[k * 2 + 1] = an.y + sin(a) * s }
            val path = Path(); dcPoly(path, *v)
            dcShape(c, p, path, col("color"), s * 0.08f, col("ink"))
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, s * 1.5f, s * 0.5f), col("ink"))
        }
        true
    }
    decal(
        EffectType.DIRECTION_SIGN, "Direction sign", "An arrow-shaped signpost pointing the way, with your text.",
        listOf(size("Sign size", 0.4f), f("side", "Points", -1f, 1f, 1f, TrackHint.WIDTH), speed("Wobbles", 0, 4, 1), b("post", "Post", true), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Sign center",
        listOf(col("color", "Sign", 0xFF2E9E5B), col("ink", "Text", 0xFFFFFFFF)), text = "THIS WAY",
    ) { c, p ->
        val an = anchorAt(0.95f, 0.35f); val s = rad * (0.25f + p("size") * 0.4f); val sd = if (p("side") < 0f) -1f else 1f
        dcTurned(c, p("tilt") + dcWob(3f), an.x, an.y + s * 1.2f) {
            if (i("post") == 1) { stroke(p, 0xFF8A6A40.toInt(), s * 0.08f); c.drawLine(an.x, an.y, an.x, an.y + s * 1.2f, p) }
            val path = Path(); dcPoly(path, an.x - sd * s * 0.7f, an.y - s * 0.22f, an.x + sd * s * 0.5f, an.y - s * 0.22f, an.x + sd * s * 0.75f, an.y, an.x + sd * s * 0.5f, an.y + s * 0.22f, an.x - sd * s * 0.7f, an.y + s * 0.22f)
            dcShape(c, p, path, col("color"), s * 0.03f, -1)
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x - sd * s * 0.05f, an.y, dcFit(p, txt, s * 1.1f, s * 0.25f), col("ink"))
        }
        true
    }
    decal(
        EffectType.CHALKBOARD, "Chalkboard", "A little framed chalkboard with your text in chalk.",
        listOf(size("Board size", 0.4f), ang("tilt", "Tilt", 4f), times("width", "Board width", 2.5f), b("stand", "On an easel", false)), "Board center",
        listOf(col("color", "Board", 0xFF2F4A3A), col("ink", "Chalk", 0xFFF4F4EE), col("frame", "Frame", 0xFF9A6A3A)), text = "today: vibes",
    ) { c, p ->
        val an = anchorAt(0.95f, 0.35f); val s = rad * (0.3f + p("size") * 0.45f)
        dcTurned(c, p("tilt"), an.x, an.y) {
            val r = RectF(an.x - s * 0.6f * p("width"), an.y - s * 0.4f, an.x + s * 0.6f * p("width"), an.y + s * 0.4f)
            if (i("stand") == 1) {
                stroke(p, dcInk(col("frame"), 0.2f), s * 0.06f)
                for (side in DC_SIDES) c.drawLine(an.x + side * r.width() * 0.2f, r.top - s * 0.15f, an.x + side * r.width() * 0.5f, r.bottom + s * 0.55f, p)
            }
            fill(p, col("frame")); c.drawRect(r.left - s * 0.06f, r.top - s * 0.06f, r.right + s * 0.06f, r.bottom + s * 0.06f, p)
            fill(p, col("color")); c.drawRect(r, p)
            val ls = dcLines(m.text.ifEmpty { " " }, max(4, Math.round(12f * p("width")))).take(3); var ts = s * 0.18f
            for (l in ls) ts = min(ts, dcFit(p, l, r.width() * 0.85f, s * 0.18f))
            for ((j, l) in ls.withIndex()) text(c, p, l, an.x, an.y + (j - (ls.size - 1) / 2f) * ts * 1.3f, ts, fade(col("ink"), 0.9f), bold = false)
        }
        true
    }
    decal(
        EffectType.LOWER_THIRD, "Lower third", "A TV-style name bar sliding in at the bottom of the frame.",
        listOf(size("Bar size", 0.4f), speed("Slides / loop", 0, 4, 1), ch("side", "Side", 0, "Left", "Right"), ch("place", "Place", 0, "Bottom", "Top")), null,
        listOf(col("color", "Bar", 0xFFD62828), col("ink", "Text", 0xFFFFFFFF), col("sub", "Second bar", 0xE6FFFFFF), col("subink", "Second text", 0xFF222222)), text = "Sticker | Professional Napper",
    ) { c, p ->
        val fr0 = frame; val hh = fr0.height() * (0.05f + p("size") * 0.05f); val q = if (sp == 0) 0.5f else fr(sp * t)
        val k = sm(0f, 0.15f, q) * (1f - sm(0.88f, 1f, q)); val parts = m.text.split('|').map { it.trim() }
        val name = parts.getOrElse(0) { "" }; val sub = parts.getOrElse(1) { "" }
        val wd = fr0.width() * 0.62f; val right = i("side") == 1
        val x0 = if (right) fr0.right - fr0.width() * 0.05f - wd + (1f - k) * (wd + fr0.width() * 0.1f) else fr0.left + fr0.width() * 0.05f - (1f - k) * (wd + fr0.width() * 0.1f)
        val y0 = if (i("place") == 1) fr0.top + hh * 0.9f else fr0.bottom - hh * 2.6f
        fill(p, col("color")); c.drawRect(x0, y0, x0 + wd, y0 + hh, p)
        fill(p, col("sub")); c.drawRect(if (right) x0 + wd * 0.2f else x0, y0 + hh, if (right) x0 + wd else x0 + wd * 0.8f, y0 + hh * 1.7f, p)
        if (name.isNotEmpty()) text(c, p, name, x0 + wd / 2f, y0 + hh / 2f, dcFit(p, name, wd * 0.9f, hh * 0.65f), col("ink"))
        if (sub.isNotEmpty()) text(c, p, sub, x0 + wd * (if (right) 0.6f else 0.4f), y0 + hh * 1.35f, dcFit(p, sub, wd * 0.72f, hh * 0.45f), col("subink"), bold = false)
        true
    }
    decal(
        EffectType.RPG_DIALOG, "RPG dialog box", "A retro game dialog box at the bottom of the frame, typing out your text.",
        listOf(size("Box size", 0.4f), speed("Types / loop", 1, 4, 1), ch("place", "Place", 0, "Bottom", "Top"), lineW(), lineSoft()), null,
        listOf(col("color", "Box", 0xFF1A1A3A), col("ink", "Text", 0xFFFFFFFF)), text = "A wild sticker appeared!",
    ) { c, p ->
        val fr0 = frame; val hh = fr0.height() * (0.14f + p("size") * 0.12f); val q = fr(sp * t)
        val r = RectF(fr0.left + fr0.width() * 0.04f, fr0.bottom - hh - fr0.height() * 0.03f, fr0.right - fr0.width() * 0.04f, fr0.bottom - fr0.height() * 0.03f)
        if (i("place") == 1) r.offsetTo(r.left, fr0.top + fr0.height() * 0.03f)
        fill(p, fade(col("color"), 0.92f)); c.drawRoundRect(r, hh * 0.1f, hh * 0.1f, p)
        stroke(p, col("ink"), hh * 0.04f); c.drawRoundRect(RectF(r.left + hh * 0.05f, r.top + hh * 0.05f, r.right - hh * 0.05f, r.bottom - hh * 0.05f), hh * 0.08f, hh * 0.08f, p)
        val full = m.text; val shown = full.take((full.length * min(1f, q / 0.6f)).toInt())
        val ls = dcLines(full, 28).take(3); var ts = hh * 0.24f
        for (l in ls) ts = min(ts, dcFit(p, l, r.width() * 0.88f, hh * 0.24f))
        var left = shown.length
        for ((j, l) in ls.withIndex()) {
            val part = l.take(max(0, left)); left -= l.length + 1
            if (part.isEmpty()) continue
            p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.MONOSPACE; p.color = col("ink")
            c.drawText(part, r.left + hh * 0.25f, r.top + hh * 0.3f + ts * (0.8f + j * 1.3f), p)
        }
        if (q > 0.6f && fr(q * 6f) < 0.5f) { fill(p, col("ink")); c.drawPath(dcPoly(Path(), r.right - hh * 0.3f, r.bottom - hh * 0.3f, r.right - hh * 0.18f, r.bottom - hh * 0.3f, r.right - hh * 0.24f, r.bottom - hh * 0.2f), p) }
        true
    }
    decal(
        EffectType.REACTION_PILL, "Reaction pill", "A rounded reaction counter with an emoji and a number going up.",
        listOf(size("Pill size", 0.4f), n("count", "Up to", 2, 999, 42, TrackHint.PLAIN), speed("Counts / loop", 1, 4, 1), n("from", "Counts from", 0, 998, 0, TrackHint.PLAIN), f("bounce", "Bounce", 0f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), lineW(), lineSoft()), "Pill center",
        listOf(col("color", "Pill", 0xFFFFFFFF), col("ink", "Number", 0xFF2A2A40), col("edge", "Edge", 0x30000000)), text = "❤️", lean = 0.85f to 1.02f,
    ) { c, p ->
        val an = anchorAt(0.85f, 1.02f); val s = rad * (0.12f + p("size") * 0.2f); val q = fr(sp * t)
        val n0 = i("from"); val num = (n0 + ((i("count") - n0) * min(1f, q / 0.7f)).toInt()).coerceAtLeast(1); val pop = 1f + 0.06f * dcBump(fr(q * 12f), 0f, 0.5f) * p("bounce")
        dcScaled(c, pop, pop, an.x, an.y) {
            val r = RectF(an.x - s * 1.2f, an.y - s * 0.5f, an.x + s * 1.2f, an.y + s * 0.5f)
            fill(p, col("color")); c.drawRoundRect(r, s * 0.5f, s * 0.5f, p)
            stroke(p, col("edge"), s * 0.05f); c.drawRoundRect(r, s * 0.5f, s * 0.5f, p)
            text(c, p, m.text.ifEmpty { "❤️" }, an.x - s * 0.55f, an.y, s * 0.55f, -1)
            text(c, p, num.toString(), an.x + s * 0.4f, an.y, s * 0.5f, col("ink"))
        }
        true
    }
    decal(
        EffectType.THOUGHT_DOTS, "Thinking dots", "Three dots appearing one by one above the head: …",
        listOf(size("Dot size", 0.4f), speed("Times / loop", 1, 4, 1), n("count", "Dots", 1, 6, 3, TrackHint.PLAIN), times("gap", "Spacing")), "Head top", listOf(col("color", "Dots", 0xFF2A2A40)),
    ) { c, p ->
        val hd = anchorAt(0.6f, 0f); val r = rad * (0.03f + p("size") * 0.05f); val q = fr(sp * t)
        val nd = i("count"); val delay = if (nd == 3) 0.2f else 0.6f / nd
        for (k in 0 until nd) {
            val sc = dcPop(cl((q - k * delay) / 0.6f), 0.25f) * (1f - sm(0.85f, 1f, q))
            if (sc > 0.01f) { fill(p, col("color")); c.drawCircle(hd.x + (k - (nd - 1) / 2f) * r * 3f * p("gap"), hd.y - r * 3f, r * sc, p) }
        }
        true
    }
    decal(
        EffectType.MARQUEE_TICKER, "News ticker", "Your text scrolling along a ticker band at the bottom of the frame.",
        listOf(size("Band size", 0.4f), speed("Scrolls / loop", 1, 4, 1), ch("dir", "Scrolls to", 0, "Left", "Right"), ch("place", "Place", 0, "Bottom", "Top", "Middle")), null,
        listOf(col("color", "Band", 0xFF141414), col("ink", "Text", 0xFFFFD23F)), text = "BREAKING: sticker is very cute  •  more at 11  •",
    ) { c, p ->
        val fr0 = frame; val hh = fr0.height() * (0.05f + p("size") * 0.05f); val r = RectF(fr0.left, fr0.bottom - hh * 1.4f, fr0.right, fr0.bottom - hh * 0.4f)
        if (i("place") == 1) r.offsetTo(r.left, fr0.top + hh * 0.4f) else if (i("place") == 2) r.offsetTo(r.left, fr0.centerY() - hh * 0.5f)
        fill(p, fade(col("color"), 0.9f)); c.drawRect(r, p)
        val txt = m.text.ifEmpty { " " } + "   "; val ts = hh * 0.65f; val tw = max(1f, dcTextW(p, txt, ts))
        val off = fr(if (i("dir") == 1) -sp * t else sp * t) * tw
        c.save(); c.clipRect(r)
        var x = r.left - off + tw / 2f
        while (x - tw / 2f < r.right) { text(c, p, txt, x, r.centerY(), ts, col("ink")); x += tw }
        c.restore()
        true
    }
    decal(
        EffectType.POP_BUBBLE, "Pop-up bubble", "A round speech bubble that pops in with your text and pops away.",
        listOf(size("Bubble size", 0.5f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Pops / loop", 1, 4, 1), ch("shape", "Shape", 0, "Round", "Box", "Burst"), f("stay", "Stays for", 0.2f, 0.9f, 0.85f, TrackHint.WIDTH)), "Head top",
        listOf(col("fill", "Bubble", 0xFFFFFFFF), col("ink", "Ink", 0xFF141414)), text = "Boop!", lean = 0.5f to 0.1f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.3f + p("size") * 0.5f); val sd = p("side"); val q = fr(sp * t)
        val sc = dcPop(q, 0.15f) * (1f - sm(p("stay"), p("stay") + (0.95f - 0.85f), q)); if (sc <= 0.01f) return@decal true
        val bx = hd.x + sd * s * 0.8f; val by = hd.y - s * 0.6f
        dcScaled(c, sc, sc, hd.x + sd * s * 0.2f, hd.y) {
            val path = Path(); val tipX = hd.x + sd * s * 0.2f
            if (i("shape") == 0) dcBubble(path, RectF(bx - s * 0.55f, by - s * 0.35f, bx + s * 0.55f, by + s * 0.35f), tipX, hd.y)
            else {
                if (i("shape") == 1) path.addRoundRect(RectF(bx - s * 0.55f, by - s * 0.35f, bx + s * 0.55f, by + s * 0.35f), s * 0.05f, s * 0.05f, Path.Direction.CW)
                else for (k in 0 until 24) { val a = TAU * k / 24f; val rr = if (k % 2 == 0) 1f else 0.76f; val x = bx + cos(a) * s * 0.78f * rr; val y = by + sin(a) * s * 0.52f * rr; if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                if (i("shape") == 2) path.close()
                path.op(dcPoly(Path(), bx - s * 0.12f, by + s * 0.2f, tipX, hd.y, bx + s * 0.12f, by + s * 0.2f), Path.Op.UNION)
            }
            dcShape(c, p, path, col("fill"), s * 0.04f, col("ink"))
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, bx, by, dcFit(p, txt, s * 0.9f, s * 0.3f), col("ink"))
        }
        true
    }
    decal(
        EffectType.TAPE_LABEL, "Label tape", "Your text embossed on a strip of label-maker tape.",
        listOf(size("Label size", 0.4f), ang("tilt", "Tilt", -6f), ch("ends", "Ends", 0, "Straight", "Torn", "Round"), f("pad", "Space beside the text", 0f, 3f, 0.5f, TrackHint.WIDTH), f("gloss", "Shine", 0f, 1f, 0.1333f, TrackHint.OPACITY)), "Label center",
        listOf(col("color", "Tape", 0xFF141414), col("ink", "Text", 0xFFFFFFFF)), text = "FRAGILE",
    ) { c, p ->
        val an = anchorAt(0.5f, 0.95f); val txt = m.text.ifEmpty { " " }; val ts = dcFit(p, txt, bounds.width() * (0.4f + p("size") * 0.4f), rad * 0.15f)
        val tw = dcTextW(p, txt, ts)
        dcTurned(c, p("tilt"), an.x, an.y) {
            val r = RectF(an.x - tw / 2f - ts * p("pad"), an.y - ts * 0.6f, an.x + tw / 2f + ts * p("pad"), an.y + ts * 0.6f)
            val body = Path(); val ends = i("ends")
            when (ends) {
                1 -> {
                    val z = ts * 0.15f; body.moveTo(r.left, r.top); body.lineTo(r.right, r.top)
                    for (k in 1..6) body.lineTo(r.right + (if (k % 2 == 1) z else 0f), r.top + r.height() * k / 6f)
                    for (k in 6 downTo 1) body.lineTo(r.left - (if (k % 2 == 1) z else 0f), r.top + r.height() * k / 6f)
                    body.close()
                }
                2 -> body.addRoundRect(r, r.height() / 2f, r.height() / 2f, Path.Direction.CW)
            }
            fill(p, col("color")); if (ends == 0) c.drawRect(r, p) else c.drawPath(body, p)
            val gi = if (ends == 2) r.height() * 0.4f else 0f
            fill(p, withA(-1, ink(p("gloss")))); c.drawRect(r.left + gi, r.top, r.right - gi, r.top + ts * 0.2f, p)
            text(c, p, txt, an.x, an.y, ts, col("ink"), mono = true)
        }
        true
    }
    decal(
        EffectType.LETTER_TILES, "Letter tiles", "Your text spelled out on wooden letter tiles, bobbing.",
        listOf(size("Tile size", 0.4f), speed("Bobs", 0, 8, 2), f("jumble", "Jumble", 0f, 1f, 0f, TrackHint.ANGLE), times("gap", "Spacing", 2f)), "Tiles center",
        listOf(col("color", "Tiles", 0xFFF3DDB0), col("ink", "Letters", 0xFF3A2410)), text = "WOW",
    ) { c, p ->
        val an = anchorAt(0.5f, 1.05f); val txt = m.text.ifEmpty { " " }.take(12); val nl = txt.length
        val s = min(rad * (0.08f + p("size") * 0.15f), bounds.width() * 0.9f / (nl * 1.15f))
        for (k in 0 until nl) {
            val x = an.x + (k - (nl - 1) / 2f) * s * 1.15f * p("gap"); val y = an.y + dcWob(s * 0.15f, sp, k * 0.12f)
            if (txt[k] == ' ') continue
            val turned = c.save(); c.rotate((hash(k, 7) - 0.5f) * 50f * p("jumble"), x, y)
            fill(p, 0x40000000); c.drawRoundRect(x - s / 2f + s * 0.06f, y - s / 2f + s * 0.08f, x + s / 2f + s * 0.06f, y + s / 2f + s * 0.08f, s * 0.12f, s * 0.12f, p)
            fill(p, col("color")); c.drawRoundRect(x - s / 2f, y - s / 2f, x + s / 2f, y + s / 2f, s * 0.12f, s * 0.12f, p)
            text(c, p, txt[k].toString(), x, y, s * 0.7f, col("ink"))
            c.restoreToCount(turned)
        }
        true
    }
}

// ---- stamps & badges -----------------------------------------------------------------------------

private fun GenReg.badgeDecals4() {
    decal(
        EffectType.CIRCLE_STAMP, "Round stamp", "A round rubber stamp with your text, slammed on.",
        listOf(size("Stamp size", 0.4f), ang("tilt", "Tilt", -15f), speed("Slams / loop", 0, 4, 1), ch("shape", "Shape", 0, "Round", "Square"), b("stars", "Side stars", true), lineW(), lineSoft()), "Stamp center",
        listOf(col("color", "Ink", 0xFF1F6FEB)), text = "OK",
    ) { c, p ->
        val an = anchorAt(0.75f, 0.7f); val r = rad * (0.15f + p("size") * 0.3f); val q = if (sp == 0) 0.5f else fr(sp * t)
        val sc = if (q < 0.12f) lerp(2.4f, 1f, (q / 0.12f) * (q / 0.12f)) else 1f; val a = if (sp == 0) 1f else sm(0f, 0.06f, q) * (1f - sm(0.92f, 1f, q))
        val cc = fade(col("color"), 0.9f * a)
        dcTurned(c, p("tilt"), an.x, an.y) {
            dcScaled(c, sc, sc, an.x, an.y) {
                if (i("shape") == 0) { stroke(p, cc, r * 0.08f); c.drawCircle(an.x, an.y, r, p); stroke(p, cc, r * 0.04f); c.drawCircle(an.x, an.y, r * 0.82f, p) }
                else {
                    stroke(p, cc, r * 0.08f); c.drawRoundRect(an.x - r, an.y - r * 0.75f, an.x + r, an.y + r * 0.75f, r * 0.15f, r * 0.15f, p)
                    stroke(p, cc, r * 0.04f); c.drawRoundRect(an.x - r * 0.84f, an.y - r * 0.6f, an.x + r * 0.84f, an.y + r * 0.6f, r * 0.08f, r * 0.08f, p)
                }
                val st = Path(); fill(p, cc); if (i("stars") == 1) for (side in DC_SIDES) { star(st, an.x + side * r * 0.6f, an.y, r * 0.1f); c.drawPath(st, p) }
                val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, r * 0.9f, r * 0.5f), cc)
            }
        }
        true
    }
    decal(
        EffectType.REJECTED_X, "Big X", "A big red brushed X slashed over the element: rejected!",
        listOf(size("X size", 0.5f), speed("Slashes / loop", 0, 4, 1), ang("angle", "Angle", 0f), times("thick", "Brush width"), lineW(), lineSoft()), "Center", listOf(col("color", "X", 0xFFE0242B)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val s = rad * (0.4f + p("size") * 0.6f); val q = if (sp == 0) 1f else fr(sp * t)
        val a = if (sp == 0) 1f else 1f - sm(0.9f, 1f, q)
        stroke(p, fade(col("color"), 0.9f * a), s * 0.12f * p("thick"))
        val l1 = Path(); l1.moveTo(ce.x - s * 0.7f, ce.y - s * 0.65f); l1.quadTo(ce.x, ce.y - s * 0.05f, ce.x + s * 0.7f, ce.y + s * 0.7f)
        val l2 = Path(); l2.moveTo(ce.x + s * 0.68f, ce.y - s * 0.7f); l2.quadTo(ce.x + s * 0.05f, ce.y, ce.x - s * 0.7f, ce.y + s * 0.65f)
        c.rotate(p("angle"), ce.x, ce.y)
        dcPartial(c, p, l1, if (sp == 0) 1f else cl(q / 0.15f)); dcPartial(c, p, l2, if (sp == 0) 1f else cl((q - 0.15f) / 0.15f))
        c.rotate(-p("angle"), ce.x, ce.y)
        true
    }
    decal(
        EffectType.DISCOUNT_TAG, "Sale sticker", "A round sale sticker with a scalloped edge: -50%!",
        listOf(size("Sticker size", 0.4f), speed("Turns", 0, 4, 1), n("points", "Scallops", 6, 32, 16, TrackHint.PLAIN), ang("tilt", "Tilt", -12f), lineW(), lineSoft()), "Sticker center",
        listOf(col("color", "Sticker", 0xFFFFD21A), col("ink", "Text", 0xFFD62828)), text = "-50%",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.12f + p("size") * 0.25f)
        dcTurned(c, p("tilt") + dcWob(10f), an.x, an.y) {
            val path = Path(); star(path, an.x, an.y, r, i("points"), 0.88f)
            dcShape(c, p, path, col("color"), r * 0.04f)
            stroke(p, col("ink"), r * 0.03f); p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(r * 0.08f, r * 0.06f), 0f); c.drawCircle(an.x, an.y, r * 0.72f, p); p.pathEffect = null
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, r * 1.2f, r * 0.55f), col("ink"))
        }
        true
    }
    decal(
        EffectType.SHIELD_BADGE, "Shield badge", "A shield-shaped badge with a star, shining.",
        listOf(size("Badge size", 0.4f), speed("Shines", 0, 4, 1), ch("emblem", "Emblem", 0, "Star", "Heart", "Check", "None"), lineW(), lineSoft()), "Badge center",
        listOf(col("color", "Shield", 0xFF1F3A93), col("trim", "Trim", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0.2f); val s = rad * (0.12f + p("size") * 0.25f)
        val path = Path(); path.moveTo(an.x, an.y - s); path.quadTo(an.x + s * 0.5f, an.y - s * 0.75f, an.x + s * 0.85f, an.y - s * 0.8f)
        path.quadTo(an.x + s * 0.85f, an.y + s * 0.5f, an.x, an.y + s); path.quadTo(an.x - s * 0.85f, an.y + s * 0.5f, an.x - s * 0.85f, an.y - s * 0.8f)
        path.quadTo(an.x - s * 0.5f, an.y - s * 0.75f, an.x, an.y - s); path.close()
        dcShape(c, p, path, col("color"), s * 0.1f, col("trim"))
        val st = Path()
        when (i("emblem")) {
            0 -> { star(st, an.x, an.y, s * 0.4f); fill(p, col("trim")); c.drawPath(st, p) }
            1 -> { heart(st, an.x, an.y, s * 0.35f); fill(p, col("trim")); c.drawPath(st, p) }
            2 -> { st.moveTo(an.x - s * 0.35f, an.y); st.lineTo(an.x - s * 0.08f, an.y + s * 0.27f); st.lineTo(an.x + s * 0.38f, an.y - s * 0.25f); stroke(p, col("trim"), s * 0.16f); c.drawPath(st, p) }
        }
        if (sp != 0) { c.save(); c.clipPath(path); stroke(p, 0x55FFFFFF, s * 0.25f); val gx = an.x - s * 2f + fr(sp * t) * s * 4f; c.drawLine(gx - s, an.y + s, gx + s, an.y - s, p); c.restore() }
        true
    }
    decal(
        EffectType.RANK_CHEVRONS, "Rank chevrons", "Military rank chevrons stacking up one by one.",
        listOf(size("Size", 0.4f), n("count", "Chevrons", 1, 5, 3, TrackHint.PLAIN), speed("Ranks up", 0, 4, 1), ch("dir", "Points", 0, "Up", "Down"), times("gap", "Spacing")), "Badge center",
        listOf(col("color", "Chevrons", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0.4f); val s = rad * (0.1f + p("size") * 0.2f); val nc = i("count"); val q = if (sp == 0) 1f else fr(sp * t)
        for (k in 0 until nc) {
            val sc = if (sp == 0) 1f else dcPop(cl((q - k * 0.12f) / 0.5f), 0.3f); if (sc <= 0.01f) continue
            val y = an.y + (k - (nc - 1) / 2f) * s * 0.45f * p("gap")
            dcScaled(c, sc, if (i("dir") == 1) -sc else sc, an.x, y) {
                val path = Path(); dcPoly(path, an.x - s, y + s * 0.2f, an.x, y - s * 0.35f, an.x + s, y + s * 0.2f, an.x + s, y + s * 0.45f, an.x, y - s * 0.1f, an.x - s, y + s * 0.45f)
                dcShape(c, p, path, col("color"), s * 0.05f)
            }
        }
        true
    }
    decal(
        EffectType.LAUREL_WREATH, "Laurel wreath", "Golden laurel branches curving around the element: champion.",
        listOf(size("Wreath size", 0.5f), speed("Shines", 0, 4, 1), n("leaves", "Leaves a side", 3, 16, 9, TrackHint.PLAIN), times("item", "Leaf size")), "Center", listOf(col("color", "Leaves", 0xFFE0B23A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.45f + p("size") * 0.25f); val ry = bounds.height() * (0.45f + p("size") * 0.25f)
        val lf = u * 0.03f * p("item"); val nl = i("leaves"); val step = if (nl == 9) 0.28f else 2.24f / (nl - 1); val path = Path()
        for (side in DC_SIDES) for (k in 0 until nl) {
            val a = PIF / 2f + side * (0.25f + k * step); val x = ce.x + cos(a) * rx; val y = ce.y + sin(a) * ry
            val gl = if (sp == 0) 0f else dcBump(fr(sp * t - k / nl.toFloat()), 0f, 0.2f)
            val deg = Math.toDegrees(a.toDouble()).toFloat() + side * 90f + side * 30f
            dcTurned(c, deg, x, y) {
                path.reset(); path.moveTo(x - lf, y); path.quadTo(x, y - lf * 0.5f, x + lf, y); path.quadTo(x, y + lf * 0.5f, x - lf, y); path.close()
                dcShape(c, p, path, mix(col("color"), -1, 0.5f * gl), lf * 0.08f)
            }
        }
        true
    }
    decal(
        EffectType.CROWN_BADGE, "VIP badge", "A round gold badge with a crown and your text.",
        listOf(size("Badge size", 0.4f), speed("Pops", 0, 4, 1), ch("edge", "Shape", 0, "Round", "Scalloped", "Shield"), times("bounce", "Pop size", 4f), lineW(), lineSoft()), "Badge center",
        listOf(col("color", "Badge", 0xFF2A1A3A), col("gold", "Gold", 0xFFFFC21A)), text = "VIP", lean = 0.85f to 0.15f,
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.1f + p("size") * 0.22f); val sc = if (sp == 0) 1f else 1f + 0.12f * dcBump(fr(sp * t), 0f, 0.2f) * p("bounce")
        dcScaled(c, sc, sc, an.x, an.y) {
            val edge = Path()
            when (i("edge")) {
                1 -> for (k in 0..72) { val a = TAU * k / 72f; val rr = r * (1.05f + 0.07f * cos(a * 12f)); if (k == 0) edge.moveTo(an.x + cos(a) * rr, an.y + sin(a) * rr) else edge.lineTo(an.x + cos(a) * rr, an.y + sin(a) * rr) }
                2 -> { edge.moveTo(an.x - r, an.y - r * 0.85f); edge.quadTo(an.x, an.y - r * 1.15f, an.x + r, an.y - r * 0.85f); edge.cubicTo(an.x + r * 1.05f, an.y + r * 0.5f, an.x + r * 0.5f, an.y + r, an.x, an.y + r * 1.25f); edge.cubicTo(an.x - r * 0.5f, an.y + r, an.x - r * 1.05f, an.y + r * 0.5f, an.x - r, an.y - r * 0.85f) }
                else -> edge.addCircle(an.x, an.y, r, Path.Direction.CW)
            }
            edge.close()
            fill(p, col("color")); if (i("edge") == 0) c.drawCircle(an.x, an.y, r, p) else c.drawPath(edge, p)
            stroke(p, col("gold"), r * 0.1f); if (i("edge") == 0) c.drawCircle(an.x, an.y, r, p) else c.drawPath(edge, p)
            val path = Path(); val y = an.y - r * 0.05f
            dcShape(c, p, dcPoly(path, an.x - r * 0.45f, y, an.x - r * 0.5f, y - r * 0.4f, an.x - r * 0.2f, y - r * 0.2f, an.x, y - r * 0.5f, an.x + r * 0.2f, y - r * 0.2f, an.x + r * 0.5f, y - r * 0.4f, an.x + r * 0.45f, y), col("gold"), 0f)
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y + r * 0.38f, dcFit(p, txt, r * 1.1f, r * 0.35f), col("gold"))
        }
        true
    }
    decal(
        EffectType.NUMBER_STAR, "Number star", "A big star with a number (your text) in it, wobbling.",
        listOf(size("Star size", 0.4f), speed("Wobbles", 0, 6, 2), n("points", "Points", 4, 24, 5, TrackHint.PLAIN), f("inner", "Point depth", 0.2f, 0.95f, 0.55f, TrackHint.PLAIN)), "Star center",
        listOf(col("color", "Star", 0xFFFF7A1A), col("ink", "Number", 0xFFFFFFFF)), text = "#1",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.12f + p("size") * 0.25f)
        dcTurned(c, dcWob(10f), an.x, an.y) {
            val path = Path(); star(path, an.x, an.y, r, i("points"), p("inner"))
            dcShape(c, p, path, col("color"), r * 0.08f, -1)
            val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y + r * 0.05f, dcFit(p, txt, r * 0.8f, r * 0.5f), col("ink"))
        }
        true
    }
    decal(
        EffectType.HEX_BADGE, "Hex badge", "A hexagon badge with your text and a shine.",
        listOf(size("Badge size", 0.4f), speed("Shines", 0, 4, 1), n("sides", "Sides", 3, 10, 6, TrackHint.PLAIN), ang("tilt", "Turn", 0f), lineW(), lineSoft()), "Badge center",
        listOf(col("color", "Badge", 0xFF7B4DFF), col("ink", "Text", 0xFFFFFFFF)), text = "PRO",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.1f + p("size") * 0.22f)
        val ns = i("sides"); val v = FloatArray(ns * 2); for (k in 0 until ns) { val a = TAU * k / ns - PIF / 2f + Math.toRadians(p("tilt").toDouble()).toFloat(); v[k * 2] = an.x + cos(a) * r; v[k * 2 + 1] = an.y + sin(a) * r }
        val path = Path(); dcPoly(path, *v)
        dcShape(c, p, path, col("color"), r * 0.1f, mix(col("color"), -1, 0.5f))
        if (sp != 0) { c.save(); c.clipPath(path); stroke(p, 0x55FFFFFF, r * 0.3f); val gx = an.x - r * 2f + fr(sp * t) * r * 4f; c.drawLine(gx - r, an.y + r, gx + r, an.y - r, p); c.restore() }
        val txt = m.text.ifEmpty { " " }; text(c, p, txt, an.x, an.y, dcFit(p, txt, r * 1.3f, r * 0.55f), col("ink"))
        true
    }
    decal(
        EffectType.THUMBS_UP, "Thumbs up", "A big thumbs-up badge popping up. Nice!",
        listOf(size("Badge size", 0.4f), speed("Pops", 0, 4, 1), ch("dir", "Thumb", 0, "Up", "Down"), lineW(), lineSoft()), "Badge center",
        listOf(col("color", "Badge", 0xFF2E7DFF), col("hand", "Hand", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0.2f); val r = rad * (0.1f + p("size") * 0.22f); val sc = if (sp == 0) 1f else 1f + 0.15f * dcBump(fr(sp * t), 0f, 0.2f)
        dcScaled(c, sc, sc, an.x, an.y) {
            fill(p, col("color")); c.drawCircle(an.x, an.y, r, p)
            val flip = if (i("dir") == 1) c.save().also { c.scale(1f, -1f, an.x, an.y) } else -1
            fill(p, col("hand"))
            c.drawRoundRect(an.x - r * 0.3f, an.y - r * 0.15f, an.x + r * 0.42f, an.y + r * 0.5f, r * 0.12f, r * 0.12f, p)
            c.drawRoundRect(an.x - r * 0.55f, an.y - r * 0.12f, an.x - r * 0.38f, an.y + r * 0.5f, r * 0.05f, r * 0.05f, p)
            val th = Path(); th.moveTo(an.x - r * 0.28f, an.y - r * 0.1f); th.lineTo(an.x - r * 0.05f, an.y - r * 0.6f)
            th.quadTo(an.x + r * 0.12f, an.y - r * 0.65f, an.x + r * 0.08f, an.y - r * 0.4f); th.lineTo(an.x + r * 0.02f, an.y - r * 0.12f); th.close(); c.drawPath(th, p)
            stroke(p, col("color"), r * 0.04f); for (k in 1..2) c.drawLine(an.x - r * 0.1f, an.y + r * (0.05f + k * 0.15f), an.x + r * 0.4f, an.y + r * (0.05f + k * 0.15f), p)
            if (flip >= 0) c.restoreToCount(flip)
        }
        true
    }
    decal(
        EffectType.FIRE_STREAK, "Fire streak", "A flame with a streak number next to it, flickering.",
        listOf(size("Size", 0.4f), speed("Flicker", 0, 8, 3)), "Streak center",
        listOf(col("color", "Flame", 0xFFFF6A00), col("ink", "Number", 0xFF1A1A1A), col("core", "Flame core", 0xFFFFE14D)), text = "99",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val s = rad * (0.08f + p("size") * 0.16f); val fl = if (sp == 0) 1f else 1f + 0.1f * osc(sp)
        val path = Path()
        dcScaled(c, 1f, 1.3f * fl, an.x - s * 0.6f, an.y + s) { dcDrop(path, an.x - s * 0.6f, an.y, s * 0.7f); fill(p, col("color")); c.drawPath(path, p) }
        dcScaled(c, 1f, 1.2f * fl, an.x - s * 0.6f, an.y + s) { dcDrop(path, an.x - s * 0.6f, an.y + s * 0.3f, s * 0.35f); fill(p, col("core")); c.drawPath(path, p) }
        text(c, p, m.text.ifEmpty { " " }, an.x + s * 0.6f, an.y + s * 0.2f, s * 1.1f, col("ink"), -1)
        true
    }
    decal(
        EffectType.PAW_STAMP, "Paw print stamp", "A paw print stamped onto the element.",
        listOf(size("Paw size", 0.4f), ang("tilt", "Tilt", 15f), speed("Stamps / loop", 0, 4, 1), n("count", "Prints", 1, 5, 1, TrackHint.PLAIN), ch("kind", "Print", 0, "Paw", "Paw with claws", "Bird", "Hoof")), "Paw center",
        listOf(col("color", "Ink", 0xFF6B3E26)),
    ) { c, p ->
        val an = anchorAt(0.75f, 0.7f); val s = rad * (0.08f + p("size") * 0.15f); val q = if (sp == 0) 0.5f else fr(sp * t)
        val sc = if (sp == 0) 1f else (if (q < 0.1f) lerp(1.8f, 1f, q / 0.1f) else 1f); val a = if (sp == 0) 1f else sm(0f, 0.05f, q) * (1f - sm(0.9f, 1f, q))
        dcTurned(c, p("tilt"), an.x, an.y) {
            dcScaled(c, sc, sc, an.x, an.y) {
                // more prints walk on from the first, left and right in turn
                for (j in 0 until i("count")) {
                val bx = an.x - (if (j % 2 == 1) s * 1.1f else 0f); val by = an.y - j * s * 1.3f; val kind = i("kind")
                fill(p, fade(col("color"), 0.9f * a))
                if (kind == 2) {
                    stroke(p, fade(col("color"), 0.9f * a), s * 0.14f)
                    for (d in -1..1) c.drawLine(bx, by + s * 0.3f, bx + d * s * 0.5f, by - s * (0.7f - 0.2f * abs(d)), p)
                    c.drawLine(bx, by + s * 0.3f, bx, by + s * 0.7f, p); continue
                }
                if (kind == 3) {
                    for (d in DC_SIDES) c.drawPath(Path().apply { moveTo(bx + d * s * 0.07f, by - s * 0.65f); cubicTo(bx + d * s * 0.65f, by - s * 0.5f, bx + d * s * 0.7f, by + s * 0.4f, bx + d * s * 0.35f, by + s * 0.6f); cubicTo(bx + d * s * 0.15f, by + s * 0.55f, bx + d * s * 0.07f, by + s * 0.2f, bx + d * s * 0.07f, by - s * 0.65f); close() }, p)
                    continue
                }
                c.drawOval(bx - s * 0.6f, by - s * 0.2f, bx + s * 0.6f, by + s * 0.65f, p)
                for (k in 0 until 4) { val ax = bx + (k - 1.5f) * s * 0.45f; val ay = by - s * (0.55f + (if (k == 1 || k == 2) 0.2f else 0f)); c.drawOval(ax - s * 0.18f, ay - s * 0.25f, ax + s * 0.18f, ay + s * 0.25f, p)
                    if (kind == 1) c.drawPath(dcPoly(Path(), ax - s * 0.07f, ay - s * 0.3f, ax, ay - s * 0.52f, ax + s * 0.07f, ay - s * 0.3f), p) }
                }
            }
        }
        true
    }
    decal(
        EffectType.CERT_SEAL, "Certificate seal", "A gold certificate seal with ribbons and a zigzag edge.",
        listOf(size("Seal size", 0.4f), speed("Turns", -4, 4, 1), n("points", "Zigzags", 8, 48, 24, TrackHint.PLAIN), b("tails", "Ribbons", true), lineW(), lineSoft()), "Seal center",
        listOf(col("color", "Gold", 0xFFFFC21A), col("ribbon", "Ribbons", 0xFFD62828)), text = "★",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.75f); val r = rad * (0.12f + p("size") * 0.25f)
        val path = Path()
        if (i("tails") == 1) for (side in DC_SIDES) { fill(p, col("ribbon")); c.drawPath(dcPoly(path, an.x + side * r * 0.15f, an.y, an.x + side * r * 0.6f, an.y, an.x + side * r * 0.7f, an.y + r * 1.5f, an.x + side * r * 0.45f, an.y + r * 1.3f, an.x + side * r * 0.3f, an.y + r * 1.5f), p) }
        val pts = i("points"); star(path, an.x, an.y, r, pts, 0.88f, TAU / pts * sp * t); dcShape(c, p, path, col("color"), r * 0.03f)
        stroke(p, dcInk(col("color"), 0.25f), r * 0.04f); c.drawCircle(an.x, an.y, r * 0.7f, p)
        text(c, p, m.text.ifEmpty { "★" }, an.x, an.y, r * 0.7f, dcInk(col("color"), 0.3f))
        true
    }
    decal(
        EffectType.GREEN_CHECK, "Green check", "A green circle with a white check mark drawn in.",
        listOf(size("Check size", 0.4f), speed("Draws / loop", 0, 4, 1), ch("mark", "Mark", 0, "Check", "Cross", "Plus"), lineW(), lineSoft()), "Check center", listOf(col("color", "Circle", 0xFF2ECC71)),
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.1f + p("size") * 0.22f); val q = if (sp == 0) 1f else fr(sp * t)
        val sc = if (sp == 0) 1f else dcPop(q, 0.15f) * (1f - sm(0.9f, 1f, q))
        dcScaled(c, sc, sc, an.x, an.y) {
            fill(p, col("color")); c.drawCircle(an.x, an.y, r, p)
            val ck = Path()
            when (i("mark")) {
                1 -> { ck.moveTo(an.x - r * 0.35f, an.y - r * 0.35f); ck.lineTo(an.x + r * 0.35f, an.y + r * 0.35f); ck.moveTo(an.x + r * 0.35f, an.y - r * 0.35f); ck.lineTo(an.x - r * 0.35f, an.y + r * 0.35f) }
                2 -> { ck.moveTo(an.x - r * 0.48f, an.y); ck.lineTo(an.x + r * 0.48f, an.y); ck.moveTo(an.x, an.y - r * 0.48f); ck.lineTo(an.x, an.y + r * 0.48f) }
                else -> { ck.moveTo(an.x - r * 0.45f, an.y); ck.lineTo(an.x - r * 0.1f, an.y + r * 0.35f); ck.lineTo(an.x + r * 0.5f, an.y - r * 0.3f) }
            }
            stroke(p, -1, r * 0.18f); dcPartial(c, p, ck, if (sp == 0) 1f else cl((q - 0.1f) / 0.2f))
        }
        true
    }
    decal(
        EffectType.RARE_GEM_BADGE, "Rare badge", "A rainbow gem with a RARE label, sparkling.",
        listOf(size("Gem size", 0.4f), speed("Sparkles", 0, 6, 2), lineW(), lineSoft()), "Gem center", listOf(col("ink", "Label", 0xFF7B4DFF), col("a", "Gem color 1", 0xFFFF7AD9), col("b", "Gem color 2", 0xFF7AD9FF), col("c", "Gem color 3", 0xFFB4FF7A)), text = "RARE",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val r = rad * (0.1f + p("size") * 0.2f)
        val path = Path(); dcPoly(path, an.x - r, an.y - r * 0.3f, an.x - r * 0.5f, an.y - r * 0.8f, an.x + r * 0.5f, an.y - r * 0.8f, an.x + r, an.y - r * 0.3f, an.x, an.y + r)
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(an.x - r, an.y - r, an.x + r, an.y + r, intArrayOf(col("a"), col("b"), col("c")), null, Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
        stroke(p, -1, r * 0.05f); c.drawPath(path, p); c.drawLine(an.x - r, an.y - r * 0.3f, an.x + r, an.y - r * 0.3f, p)
        c.drawLine(an.x - r * 0.3f, an.y - r * 0.3f, an.x, an.y + r, p); c.drawLine(an.x + r * 0.3f, an.y - r * 0.3f, an.x, an.y + r, p)
        if (sp != 0) { val gl = dcBump(fr(sp * t), 0f, 0.3f); if (gl > 0f) { val st = Path(); star(st, an.x + r * 0.5f, an.y - r * 0.6f, r * 0.4f * gl, 4, 0.2f); fill(p, fade(-1, gl)); c.drawPath(st, p) } }
        val txt = m.text.ifEmpty { " " }; val ts = dcFit(p, txt, r * 1.8f, r * 0.4f); val tw = dcTextW(p, txt, ts)
        fill(p, col("ink")); c.drawRoundRect(an.x - tw / 2f - ts * 0.3f, an.y + r * 1.1f, an.x + tw / 2f + ts * 0.3f, an.y + r * 1.1f + ts * 1.3f, ts * 0.3f, ts * 0.3f, p)
        text(c, p, txt, an.x, an.y + r * 1.1f + ts * 0.65f, ts, -1)
        true
    }
}
