package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The seventeenth set, part two (22): moving cities behind the element: skylines in parallax,
 * streets, traffic, trains, rooftops, harbors and neon. Drawn behind it ([ModBlend.BEHIND]).
 * Helpers: GenFx17Core.kt.
 */

/**
 * A row of buildings over [fl] standing on [ground]: [m] buildings per period of [period] pixels,
 * scrolled by [off]; heights [lo]..[hi] (pixels); lit windows of [win] (alpha 0 = none) that switch
 * on and off now and then. [s] picks the row.
 */
private fun Gx.buildings(
    c: Canvas, p: Paint, fl: RectF, ground: Float, period: Float, off: Float, m: Int, lo: Float, hi: Float,
    body: Int, win: Int, s: Int, roofs: Boolean = true, lit: Float = 0.55f,
) {
    val gap = period / m
    strip(fl.left, fl.right, gap, off, m) { x, id ->
        val bw = gap * (0.7f + 0.3f * hash(id, 1, s)); val bh = lo + (hi - lo) * hash(id, 2, s)
        val l = x; val top = ground - bh
        fill(p, tone(body, 0.85f + 0.3f * hash(id, 3, s)))
        c.drawRect(l, top, l + bw, ground + 1f, p)
        if (roofs) when ((hash(id, 4, s) * 4).toInt()) {
            0 -> c.drawRect(l + bw * 0.3f, top - bh * 0.06f, l + bw * 0.55f, top, p)
            1 -> c.drawPath(Path().apply { moveTo(l, top); lineTo(l + bw / 2f, top - bw * 0.35f); lineTo(l + bw, top); close() }, p)
            2 -> { c.drawRect(l + bw * 0.45f, top - bh * 0.15f, l + bw * 0.5f, top, p) }
            else -> {}
        }
        if (A(win) > 0) {
            val ws = max(1.5f, gap * 0.09f); val cols = max(1, (bw / (ws * 2.2f)).toInt()); val rows = max(1, (bh / (ws * 2.4f)).toInt())
            for (r in 0 until rows) for (k in 0 until cols) {
                val h0 = hash(id * 131 + r, k, s + 7)
                val on = h0 < lit || (h0 < lit + 0.15f && sin(TAU * (t + hash(id, r * 17 + k, s))) > 0.6f)
                if (!on) continue
                fill(p, withA(win, ink(A(win) / 255f * (0.6f + 0.4f * h0))))
                val wx = l + bw * 0.12f + k * (bw * 0.76f / cols); val wy = top + ws * 1.2f + r * ws * 2.4f
                if (wy + ws > ground - ws) continue
                c.drawRect(wx, wy, wx + ws, wy + ws * 1.2f, p)
            }
        }
    }
}

/** A street lamp post [ht] tall on ([x], [y]) with a glow of [glow]. */
private fun Gx.lamp(c: Canvas, p: Paint, x: Float, y: Float, ht: Float, glow: Int) {
    stroke(p, 0xFF2B2E36.toInt(), max(1f, ht * 0.03f)); c.drawLine(x, y, x, y - ht, p); c.drawLine(x, y - ht, x + ht * 0.18f, y - ht, p)
    puff(c, p, x + ht * 0.18f, y - ht * 0.97f, ht * 0.35f, glow, 0.5f, 0.15f)
    fill(p, glow); c.drawCircle(x + ht * 0.18f, y - ht * 0.97f, ht * 0.04f, p)
}

/** The wet street: a band at [y] down to the frame bottom with smeared reflections of [col]. */
private fun Gx.road(c: Canvas, p: Paint, fl: RectF, y: Float, col: Int, lines: Boolean, off: Float) {
    fill(p, col); c.drawRect(fl.left, y, fl.right, fl.bottom, p)
    if (lines) {
        val dash = fl.width() / 6f
        fill(p, 0xCCFFFFFF.toInt())
        strip(fl.left, fl.right, dash, off, 6) { x, _ -> c.drawRect(x, y + (fl.bottom - y) * 0.48f, x + dash * 0.5f, y + (fl.bottom - y) * 0.54f, p) }
    }
}

fun GenReg.seventeenthFxB() {
    val O = EffectGroup.OVERLAY
    fun sp1(label: String = "Scrolls / loop") = speed(label, -4, 4, 1)

    fx(
        EffectType.CITY_SKYLINE, "City skyline", O,
        "A city skyline behind the element in three layers that scroll past at different speeds, windows lighting up here and there.",
        listOf(f("horizon", "Street level", 0f, 1f, 0.8f, TrackHint.HEIGHT).down(), f("height", "Building height", 0f, 1f, 0.5f, TrackHint.HEIGHT), sp1(), seed(), f("lit", "Lit windows", 0f, 1f, 0.55f, TrackHint.HEIGHT), f("density", "Building density", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.5f + 0.5f * p("horizon")); val hh = fl.height() * (0.2f + p("height") * 0.5f)
            val dense = 0.5f + p("density"); fun some(m: Int) = Math.round(m * dense).coerceAtLeast(2)
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.6f))
            buildings(c, p, fl, g, fl.width() * 1.5f, shift(1, fl.width() * 1.5f), some(9), hh * 0.4f, hh * 0.9f, mix(col("city"), col("sky"), 0.6f), 0, 1)
            buildings(c, p, fl, g, fl.width() * 1.5f, shift(2, fl.width() * 1.5f), some(7), hh * 0.3f, hh * 0.75f, mix(col("city"), col("sky"), 0.3f), withA(col("windows"), 120), 2, lit = p("lit"))
            buildings(c, p, fl, g, fl.width() * 2f, shift(3, fl.width() * 2f), some(6), hh * 0.2f, hh * 0.55f, col("city"), col("windows"), 3, lit = p("lit"))
            fill(p, tone(col("city"), 0.7f)); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF7FB3E6), col("city", "Buildings", 0xFF3D4A5C), col("windows", "Windows", 0xFFFFE38A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CITY_NIGHTS, "City at night", O,
        "A dark city under the stars and a big moon: windows flicker on and off, a red light blinks on the tallest tower.",
        listOf(f("horizon", "Street level", 0f, 1f, 0.85f, TrackHint.HEIGHT).down(), f("lit", "Lit windows", 0f, 1f, 0.45f, TrackHint.OPACITY), sp1(), seed(), size("Moon size", 0.5f), f("moonx", "Moon across", 0f, 1f, 0.75f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.5f + 0.5f * p("horizon"))
            sky(c, p, fl, col("sky"), mix(col("sky"), 0xFF6A3E8C.toInt(), 0.5f))
            starsIn(c, p, RectF(fl.left, fl.top, fl.right, g - fl.height() * 0.2f), 50, fmin * 0.005f)
            puff(c, p, fl.left + fl.width() * p("moonx"), fl.top + fl.height() * 0.2f, fmin * 0.18f * (0.5f + p("size")), col("moon"), 0.35f)
            fill(p, col("moon")); c.drawCircle(fl.left + fl.width() * p("moonx"), fl.top + fl.height() * 0.2f, fmin * 0.07f * (0.5f + p("size")), p)
            buildings(c, p, fl, g, fl.width() * 1.5f, shift(1, fl.width() * 1.5f), 8, fl.height() * 0.2f, fl.height() * 0.45f, 0xFF1F2236.toInt(), withA(col("windows"), 110), 4, lit = p("lit") * 0.6f)
            buildings(c, p, fl, g, fl.width() * 2f, shift(2, fl.width() * 2f), 6, fl.height() * 0.12f, fl.height() * 0.35f, 0xFF12131F.toInt(), col("windows"), 5, lit = p("lit"))
            if (sin(TAU * 4f * t) > 0.3f) puff(c, p, fl.left + fl.width() * 0.3f, g - fl.height() * 0.48f, fmin * 0.03f, 0xFFFF3030.toInt(), 0.9f)
            fill(p, 0xFF0B0B12.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            true
        },
        colors = listOf(col("sky", "Night sky", 0xFF0E1033), col("windows", "Windows", 0xFFFFD36B), col("moon", "Moon", 0xFFFFF6D8)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.NEON_STREET, "Neon street", O,
        "A night street of shop fronts with glowing neon signs in pink and cyan scrolls past, the signs buzzing on and off.",
        listOf(f("horizon", "Pavement", 0f, 1f, 0.8f, TrackHint.HEIGHT), sp1(), seed(), lineW(), lineSoft(), n("count", "Shops", 3, 10, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.5f + 0.5f * p("horizon")); val per = fl.width() * 1.6f; val m = i("count")
            sky(c, p, fl, col("sky"), col("sky2"))
            val gap = per / m; val n1 = col("a"); val n2 = col("b")
            strip(fl.left, fl.right, gap, shift(2, per), m) { x, id ->
                val top = fl.top + fl.height() * (0.1f + 0.25f * hash(id, 1))
                fill(p, tone(0xFF221A35.toInt(), 0.8f + 0.4f * hash(id, 2))); c.drawRect(x, top, x + gap * 0.98f, g, p)
                fill(p, 0xFF3A2D52.toInt()); c.drawRect(x + gap * 0.15f, g - (g - top) * 0.35f, x + gap * 0.85f, g, p)
                val nc = if (id % 2 == 0) n1 else n2
                val flick = if (hash(id, 5) > 0.7f && sin(TAU * (8 * t + hash(id, 6))) > 0.8f) 0.2f else 1f
                val sy = top + (g - top) * 0.35f; val sw = gap * 0.6f; val sh = (g - top) * 0.12f
                puff(c, p, x + gap / 2f, sy, sw * 0.8f, nc, 0.35f * flick)
                stroke(p, withA(nc, ink(flick)), max(1.5f, fmin * 0.008f))
                when (id % 3) { 0 -> c.drawRoundRect(x + gap / 2f - sw / 2f, sy - sh / 2f, x + gap / 2f + sw / 2f, sy + sh / 2f, sh / 2f, sh / 2f, p); 1 -> c.drawCircle(x + gap / 2f, sy, sh, p); else -> { c.drawLine(x + gap * 0.25f, sy, x + gap * 0.75f, sy, p); c.drawLine(x + gap * 0.3f, sy + sh * 0.6f, x + gap * 0.7f, sy + sh * 0.6f, p) } }
            }
            fill(p, 0xFF16121F.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            linGrad(p, 0f, g, 0f, fl.bottom, intArrayOf(withA(n1, 70), withA(n2, 0))); c.drawRect(fl.left, g, fl.right, fl.bottom, p); p.shader = null
            true
        },
        colors = listOf(col("a", "Neon 1", 0xFFFF3FA4), col("b", "Neon 2", 0xFF3FF2FF), col("sky", "Sky top", 0xFF0A0614), col("sky2", "Sky low", 0xFF1A0F2E)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.HIGHWAY, "Highway", O,
        "A highway behind the element with cars racing past in both lanes and a skyline beyond.",
        listOf(n("count", "Cars / lane", 1, 8, 3, TrackHint.PLAIN), f("horizon", "Road level", 0f, 1f, 0.7f, TrackHint.HEIGHT).down(), speed("Passes / loop", 1, 6, 1), seed(), size("Car size", 0.5f)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.4f + 0.45f * p("horizon")); val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.5f))
            buildings(c, p, fl, g, per, shift(1, per), 8, fl.height() * 0.1f, fl.height() * 0.35f, mix(0xFF4B5566.toInt(), col("sky"), 0.4f), 0, 9)
            road(c, p, fl, g, col("road"), true, shift(4, fl.width()))
            val lane = (fl.bottom - g)
            for (ln in 0..1) {
                val dir = if (ln == 0) 1f else -1f; val ly = g + lane * (if (ln == 0) 0.42f else 0.92f); val s = fmin * (if (ln == 0) 0.16f else 0.22f) * (0.5f + p("size"))
                for (k in 0 until i("count")) {
                    val q = fr(n * (ln + 1) * t + k.toFloat() / i("count") + hash(k, ln, 3) * 0.2f)
                    val x = if (dir > 0) lerp(fl.left - s, fl.right + s, q) else lerp(fl.right + s, fl.left - s, q)
                    car(c, p, x, ly, s, CAR_COLORS[(k * 3 + ln + seed).mod(CAR_COLORS.size)], dir)
                }
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF9CC9F0), col("road", "Road", 0xFF3A3D44)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.STREET_CROSSING, "Street crossing", O,
        "A zebra crossing on a busy street: little figures hurry across both ways while the light changes.",
        listOf(n("count", "People", 1, 12, 5, TrackHint.PLAIN), speed("Crossings / loop", 1, 4, 1), seed(), lineW(), lineSoft(), size("People size", 0.5f)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.55f
            sky(c, p, RectF(fl.left, fl.top, fl.right, g), col("sky"), col("sky2"))
            buildings(c, p, fl, g, fl.width(), 0f, 5, fl.height() * 0.15f, fl.height() * 0.4f, 0xFF8C8F99.toInt(), 0xFF6E8FB0.toInt(), 10, lit = 0.8f)
            fill(p, col("road")); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            fill(p, 0xEEFFFFFF.toInt()); val sw = fl.width() / 11f
            for (k in 0 until 11 step 2) c.drawRect(fl.left + k * sw, g + (fl.bottom - g) * 0.3f, fl.left + (k + 1) * sw, g + (fl.bottom - g) * 0.8f, p)
            for (k in 0 until i("count")) {
                val dir = if (k % 2 == 0) 1f else -1f; val q = fr(n * t + hash(k, 1))
                val x = if (dir > 0) lerp(fl.left, fl.right, q) else lerp(fl.right, fl.left, q)
                val y = g + (fl.bottom - g) * (0.35f + 0.4f * hash(k, 2)); val h = fmin * 0.12f * (0.5f + p("size")); val step = sin(TAU * q * 12f)
                stroke(p, PERSON_COLORS[k % PERSON_COLORS.size], max(1.5f, h * 0.12f))
                c.drawLine(x, y - h * 0.45f, x + step * h * 0.15f, y, p); c.drawLine(x, y - h * 0.45f, x - step * h * 0.15f, y, p)
                c.drawLine(x, y - h * 0.45f, x, y - h * 0.85f, p)
                fill(p, 0xFF3A2A20.toInt()); c.drawCircle(x, y - h, h * 0.13f, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFFB9D7EE), col("sky2", "Sky low", 0xFFE6EEF4), col("road", "Street", 0xFF44464D)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ELEVATED_TRAIN, "Elevated train", O,
        "A train rattles across a bridge behind the element, in front of a skyline, its windows flashing past.",
        listOf(f("height", "Bridge height", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Trains / loop", 1, 4, 1), ch("dir", "Train goes", 0, "Right", "Left"), n("cars", "Cars", 1, 8, 4, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val by = fl.top + fl.height() * (0.75f - p("height") * 0.4f); val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.5f))
            buildings(c, p, fl, fl.bottom, per, shift(1, per), 8, fl.height() * 0.3f, fl.height() * 0.75f, mix(0xFF56607A.toInt(), col("sky"), 0.35f), 0x88FFF1B0.toInt(), 11)
            fill(p, 0xFF3B3F48.toInt()); c.drawRect(fl.left, by, fl.right, by + fmin * 0.04f, p)
            for (k in 0..5) { val x = fl.left + fl.width() * k / 5f; c.drawRect(x - fmin * 0.015f, by, x + fmin * 0.015f, fl.bottom, p) }
            val cars = i("cars"); val tl = fl.width() * 0.4f * cars; val q = fr(n * t); val x0 = if (i("dir") == 0) lerp(fl.left - tl, fl.right, q) else lerp(fl.right, fl.left - tl, q); val th = fmin * 0.11f
            for (car in 0 until cars) {
                val l = x0 + car * tl / cars; val r = l + tl / cars - fmin * 0.01f
                fill(p, col("train")); c.drawRoundRect(l, by - th, r, by - fmin * 0.005f, th * 0.2f, th * 0.2f, p)
                fill(p, 0xFFFFF4C2.toInt()); var wx = l + th * 0.25f
                while (wx < r - th * 0.4f) { c.drawRect(wx, by - th * 0.78f, wx + th * 0.35f, by - th * 0.45f, p); wx += th * 0.55f }
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFFF2B880), col("train", "Train", 0xFFD9453B)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ROOFTOPS, "Rooftop run", O,
        "Rooftops with chimneys, antennas and water towers race past below, as if the element runs over the roofs.",
        listOf(f("horizon", "Roof level", 0f, 1f, 0.7f, TrackHint.HEIGHT).down(), sp1("Runs / loop"), seed(), lineW(), lineSoft(), n("count", "Roofs", 3, 10, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val base = fl.top + fl.height() * (0.45f + 0.4f * p("horizon")); val per = fl.width() * 1.8f; val m = i("count")
            sky(c, p, fl, col("sky"), mix(col("sky"), 0xFFFFD9A8.toInt(), 0.6f))
            buildings(c, p, fl, fl.bottom, per, shift(1, per), 9, fl.height() * 0.4f, fl.height() * 0.7f, mix(0xFF5A4A5E.toInt(), col("sky"), 0.5f), 0, 12)
            val gap = per / m; val rc = col("roof")
            strip(fl.left, fl.right, gap, shift(3, per), m) { x, id ->
                val top = base + fl.height() * 0.08f * (hash(id, 1) - 0.5f)
                fill(p, rc); c.drawRect(x, top, x + gap * 0.88f, fl.bottom, p)
                fill(p, tone(rc, 0.75f)); c.drawRect(x, top, x + gap * 0.88f, top + fmin * 0.02f, p)
                when (id % 3) {
                    0 -> { fill(p, 0xFF7A4B3A.toInt()); c.drawRect(x + gap * 0.2f, top - fmin * 0.08f, x + gap * 0.3f, top, p) }
                    1 -> { stroke(p, 0xFF2E2E33.toInt(), max(1f, fmin * 0.006f)); c.drawLine(x + gap * 0.6f, top, x + gap * 0.6f, top - fmin * 0.14f, p); c.drawLine(x + gap * 0.52f, top - fmin * 0.1f, x + gap * 0.68f, top - fmin * 0.1f, p) }
                    else -> { fill(p, 0xFF8A6A4A.toInt()); c.drawRoundRect(x + gap * 0.4f, top - fmin * 0.16f, x + gap * 0.62f, top - fmin * 0.06f, fmin * 0.02f, fmin * 0.02f, p); c.drawRect(x + gap * 0.42f, top - fmin * 0.06f, x + gap * 0.44f, top, p); c.drawRect(x + gap * 0.58f, top - fmin * 0.06f, x + gap * 0.6f, top, p) }
                }
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF8EB6E0), col("roof", "Roofs", 0xFF4A4550)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.RAINY_DOWNTOWN, "Rainy downtown", O,
        "A gray downtown in the rain: streaks pour down, lights smear in the wet street and the skyline drifts by.",
        listOf(n("count", "Rain", 20, 200, 80, TrackHint.PLAIN), sp1(), seed(), lineW(), lineSoft(), f("slant", "Rain slant", -1f, 1f, 0.15f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.72f; val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), col("sky2"))
            buildings(c, p, fl, g, per, shift(1, per), 8, fl.height() * 0.25f, fl.height() * 0.55f, 0xFF3A424E.toInt(), 0xAAFFD98A.toInt(), 13)
            fill(p, 0xFF2A2F36.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            strip(fl.left, fl.right, per / 8f, shift(1, per), 8) { x, _ ->
                linGrad(p, 0f, g, 0f, fl.bottom, intArrayOf(withA(0xFFFFD98A.toInt(), 60), withA(0xFFFFD98A.toInt(), 0))); c.drawRect(x + per / 8f * 0.3f, g, x + per / 8f * 0.4f, fl.bottom, p); p.shader = null
            }
            stroke(p, col("rain"), max(1f, fmin * 0.003f))
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * hash(k, 1); val y = fl.top + fr(3 * t + hash(k, 2)) * fl.height() * 1.1f; val l = fmin * (0.03f + 0.04f * hash(k, 3))
                c.drawLine(x, y, x - l * p("slant"), y + l, p)
            }
            true
        },
        colors = listOf(col("rain", "Rain", 0x88D6E4F0), col("sky", "Sky top", 0xFF4E5866), col("sky2", "Sky low", 0xFF8A949E)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SUBWAY_RIDE, "Subway ride", O,
        "Seen from inside a subway car: the tunnel's lights streak past the windows and the car rocks gently.",
        listOf(n("count", "Lights", 2, 12, 5, TrackHint.PLAIN), speed("Rushes / loop", 1, 8, 3), lineW(), lineSoft(), n("windows", "Windows", 1, 4, 2, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val wall = col("car")
            fill(p, 0xFF0D0E12.toInt()); c.drawRect(fl, p)
            val wt = fl.top + fl.height() * 0.15f; val wb = fl.top + fl.height() * 0.6f
            for (k in 0 until i("count")) {
                val x = fl.right - fr(n * t + k.toFloat() / i("count")) * fl.width() * 1.4f
                linGrad(p, x, 0f, x + fl.width() * 0.25f, 0f, intArrayOf(withA(col("light"), 0), col("light"), withA(col("light"), 0))); c.drawRect(x, wt + (wb - wt) * 0.2f, x + fl.width() * 0.25f, wt + (wb - wt) * 0.3f, p); p.shader = null
            }
            val rock = osc(n * 2) * fmin * 0.005f
            c.save(); c.translate(0f, rock)
            fill(p, wall)
            val path = Path().apply { fillType = Path.FillType.EVEN_ODD; addRect(fl.left - 5f, fl.top - 5f, fl.right + 5f, fl.bottom + 5f, Path.Direction.CW)
                val nw = i("windows"); val each = 1f / nw
                for (k in 0 until nw) addRoundRect(fl.left + fl.width() * (each * 0.12f + k * each), wt, fl.left + fl.width() * (each * 0.88f + k * each), wb, fmin * 0.04f, fmin * 0.04f, Path.Direction.CW) }
            c.drawPath(path, p)
            fill(p, tone(wall, 0.8f)); c.drawRect(fl.left, fl.top + fl.height() * 0.72f, fl.right, fl.top + fl.height() * 0.78f, p)
            stroke(p, 0xFFB8BCC4.toInt(), max(2f, fmin * 0.012f)); c.drawLine(fl.left, fl.top + fl.height() * 0.08f, fl.right, fl.top + fl.height() * 0.08f, p)
            c.restore(); true
        },
        colors = listOf(col("car", "Car", 0xFF6F8FA8), col("light", "Tunnel lights", 0xCCFFE7A0)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CITY_FLYOVER, "City from above", O,
        "Flying high over a city: blocks, streets, parks and roofs seen from above slide past below the element.",
        listOf(size("Block size", 0.4f), sp1("Blocks / loop"), seed(), f("parks", "Green & water", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val bs = fmin * (0.15f + p("size") * 0.3f); val st = bs * 0.18f
            fill(p, col("street")); c.drawRect(fl, p)
            val park = 0.36f * p("parks"); val water = 0.5f * p("parks")
            val m = 6; val per = (bs + st) * m; val off = shift(1, per)
            val ny = (fl.height() / (bs + st)).toInt() + 2
            strip(fl.left, fl.right, bs + st, off, m) { x, id ->
                for (j in -1..ny) {
                    val y = fl.top + j * (bs + st); val h = hash(id, j.mod(m), 21)
                    fill(p, when { h < park -> 0xFF6FAE58.toInt(); h < water -> 0xFF5D9FCB.toInt(); else -> tone(0xFFC9B8A2.toInt(), 0.75f + 0.35f * h) })
                    c.drawRect(x, y, x + bs, y + bs, p)
                    if (h >= water) { fill(p, 0x33000000); c.drawRect(x + bs * 0.55f, y + bs * 0.1f, x + bs * 0.9f, y + bs * 0.9f, p) }
                    else if (h < park) { fill(p, 0xFF4E8C3E.toInt()); c.drawCircle(x + bs * 0.3f, y + bs * 0.4f, bs * 0.15f, p); c.drawCircle(x + bs * 0.7f, y + bs * 0.65f, bs * 0.12f, p) }
                }
            }
            true
        },
        colors = listOf(col("street", "Streets", 0xFF5A5D63)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SKYSCRAPER_CLIMB, "Skyscraper climb", O,
        "The glass front of a skyscraper slides down behind the element, floor after floor, as if it climbs the tower.",
        listOf(size("Floor size", 0.3f), speed("Floors / loop", -6, 6, 2), n("cols", "Windows across", 2, 12, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val fh = fmin * (0.08f + p("size") * 0.2f); val glass = col("glass")
            fill(p, tone(glass, 0.7f)); c.drawRect(fl, p)
            val off = fr(sp * t) * fh * 4f
            val cols = i("cols"); val cw = fl.width() / cols
            var y = fl.top - fh * 4f + off
            var row = 0
            while (y < fl.bottom + fh) {
                for (k in 0 until cols) {
                    val lit = hash(k, row.mod(4), 77)
                    linGrad(p, fl.left + k * cw, y, fl.left + (k + 1) * cw, y + fh, intArrayOf(tone(glass, 0.9f + 0.4f * lit), tone(glass, 1.25f), tone(glass, 0.85f)))
                    c.drawRect(fl.left + k * cw + cw * 0.05f, y + fh * 0.08f, fl.left + (k + 1) * cw - cw * 0.05f, y + fh * 0.92f, p); p.shader = null
                }
                y += fh; row++
            }
            true
        },
        colors = listOf(col("glass", "Glass", 0xFF6FA7C9)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CYBER_CITY, "Cyber city", O,
        "A synthwave city: dark towers outlined in neon over a glowing grid floor that rushes toward you, a striped sun behind.",
        listOf(f("horizon", "Horizon", 0f, 1f, 0.6f, TrackHint.HEIGHT).down(), sp1("Rushes / loop"), lineW(), lineSoft(), size("Sun size", 0.5f)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.35f + 0.4f * p("horizon")); val ne = col("neon")
            sky(c, p, RectF(fl.left, fl.top, fl.right, hy), col("sky"), col("sky2"))
            val sr = fmin * 0.22f * (0.5f + p("size")); val sx = fl.centerX(); val sy = hy - sr * 0.3f
            linGrad(p, 0f, sy - sr, 0f, sy + sr, intArrayOf(col("sun"), col("sun2")))
            c.save(); c.clipRect(fl.left, fl.top, fl.right, hy); c.drawCircle(sx, sy, sr, p); p.shader = null
            fill(p, col("sky")); for (k in 0..5) { val yy = sy + sr * (0.1f + k * 0.16f); c.drawRect(sx - sr, yy, sx + sr, yy + sr * 0.04f * (1 + k), p) }
            c.restore()
            val per = fl.width() * 1.5f; val gap = per / 7
            strip(fl.left, fl.right, gap, shift(1, per), 7) { x, id ->
                val bh = fl.height() * (0.12f + 0.28f * hash(id, 1, 61)); val bw = gap * 0.7f
                fill(p, 0xFF0B0418.toInt()); c.drawRect(x, hy - bh, x + bw, hy, p)
                stroke(p, withA(ne, 200), max(1f, fmin * 0.004f)); c.drawRect(x, hy - bh, x + bw, hy, p)
            }
            fill(p, 0xFF0B0418.toInt()); c.drawRect(fl.left, hy, fl.right, fl.bottom, p)
            stroke(p, ne, max(1f, fmin * 0.004f))
            val q = fr(sp * t)
            for (k in 0..10) { val z = k + 1f - q; val y = hy + (fl.bottom - hy) * (1f / z); if (y > hy) c.drawLine(fl.left, y, fl.right, y, p) }
            for (k in -8..8) c.drawLine(fl.centerX() + k * fl.width() * 0.02f, hy, fl.centerX() + k * fl.width() * 0.25f, fl.bottom, p)
            true
        },
        colors = listOf(col("neon", "Neon", 0xFFFF4FD8), col("sky", "Sky top", 0xFF14052B), col("sky2", "Sky low", 0xFF8A1A6E), col("sun", "Sun top", 0xFFFFE15A), col("sun2", "Sun low", 0xFFFF3D8B)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SUBURB, "Suburb street", O,
        "Little houses with gardens, fences and trees roll past along a sunny suburban street.",
        listOf(f("horizon", "Street level", 0f, 1f, 0.75f, TrackHint.HEIGHT).down(), sp1(), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.45f + 0.45f * p("horizon")); val per = fl.width() * 1.6f; val m = 4
            sky(c, p, fl, col("sky"), col("sky2"))
            fill(p, col("grass")); c.drawRect(fl.left, g - fmin * 0.05f, fl.right, fl.bottom, p)
            val gap = per / m
            strip(fl.left, fl.right, gap, shift(2, per), m) { x, id ->
                val hw = gap * 0.55f; val hh = hw * 0.65f; val hx = x + gap * 0.15f; val hc = HOUSE_COLORS[id % HOUSE_COLORS.size]
                fill(p, hc); c.drawRect(hx, g - hh, hx + hw, g, p)
                fill(p, 0xFFB5483D.toInt()); c.drawPath(Path().apply { moveTo(hx - hw * 0.08f, g - hh); lineTo(hx + hw / 2f, g - hh - hw * 0.4f); lineTo(hx + hw * 1.08f, g - hh); close() }, p)
                fill(p, 0xFF6B4A2E.toInt()); c.drawRect(hx + hw * 0.42f, g - hh * 0.5f, hx + hw * 0.58f, g, p)
                fill(p, 0xFFBFE3FF.toInt()); c.drawRect(hx + hw * 0.12f, g - hh * 0.75f, hx + hw * 0.32f, g - hh * 0.45f, p); c.drawRect(hx + hw * 0.68f, g - hh * 0.75f, hx + hw * 0.88f, g - hh * 0.45f, p)
                tree(c, p, x + gap * 0.85f, g, gap * 0.45f, 0xFF4E9A44.toInt())
                stroke(p, 0xFFF4F1E8.toInt(), max(1f, fmin * 0.006f)); c.drawLine(x, g - fmin * 0.03f, x + gap, g - fmin * 0.03f, p)
            }
            fill(p, 0xFF6E6E74.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF8FCBF5), col("sky2", "Sky low", 0xFFDDF0FB), col("grass", "Grass", 0xFF7CC06A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.HARBOR, "Harbor city", O,
        "A harbor skyline mirrored in rippling water, little boats bobbing as they cross.",
        listOf(f("horizon", "Water line", 0f, 1f, 0.6f, TrackHint.HEIGHT).down(), n("count", "Boats", 0, 5, 2, TrackHint.PLAIN), speed("Crossings / loop", 1, 4, 1), lineW(), lineSoft(), f("tall", "City height", 0.3f, 2f, 1f, TrackHint.HEIGHT, "×%.1f"), f("size", "Boat size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> k("count") > 0.5f })),
        draw { c, p ->
            val fl = frame; val tall = p("tall"); val city = col("city"); val wl = fl.top + fl.height() * (0.35f + 0.4f * p("horizon"))
            sky(c, p, RectF(fl.left, fl.top, fl.right, wl), col("sky"), mix(col("sky"), 0xFFFFE0B0.toInt(), 0.6f))
            buildings(c, p, fl, wl, fl.width(), 0f, 7, fl.height() * 0.1f * tall, fl.height() * 0.35f * tall, city, withA(col("win"), 0x99), 14)
            c.save(); c.clipRect(fl.left, wl, fl.right, fl.bottom); c.scale(1f, -0.6f, 0f, wl)
            buildings(c, p, fl, wl, fl.width(), 0f, 7, fl.height() * 0.1f * tall, fl.height() * 0.35f * tall, if (city == 0xFF3F4C66.toInt()) 0xFF2C3850.toInt() else tone(city, 0.72f), withA(col("win"), 0x55), 14)
            c.restore()
            fill(p, withA(col("water"), 200)); c.drawRect(fl.left, wl, fl.right, fl.bottom, p)
            stroke(p, 0x55FFFFFF, max(1f, fmin * 0.004f))
            for (k in 0 until 14) { val y = wl + (fl.bottom - wl) * hash(k, 1, 5); val x = fl.left + fl.width() * fr(hash(k, 2, 5) + 0.05f * osc(2, hash(k, 3))); c.drawLine(x, y, x + fmin * 0.06f, y, p) }
            for (k in 0 until i("count")) {
                val q = fr(n * t + k * 0.5f); val x = lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, if (k % 2 == 0) q else 1f - q)
                val y = wl + (fl.bottom - wl) * (0.3f + 0.4f * k / 4f) + osc(n * 4, k * 0.3f) * fmin * 0.005f; val s = fmin * 0.1f * p("size")
                fill(p, 0xFFF4F4F4.toInt()); c.drawPath(Path().apply { moveTo(x - s, y); lineTo(x + s, y); lineTo(x + s * 0.7f, y + s * 0.3f); lineTo(x - s * 0.7f, y + s * 0.3f); close() }, p)
                fill(p, col("sail")); c.drawPath(Path().apply { moveTo(x, y - s * 1.1f); lineTo(x, y - s * 0.05f); lineTo(x + s * 0.6f, y - s * 0.05f); close() }, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF86B2DE), col("water", "Water", 0xFF2D5E8C), col("city", "Buildings", 0xFF3F4C66), col("win", "Windows", 0xFFFFE7A0), col("sail", "Sails", 0xFFE9563B)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CONSTRUCTION_SITE, "Construction site", O,
        "Cranes swing steel beams over half-built towers behind the element, a warning light blinking on top.",
        listOf(n("count", "Cranes", 1, 3, 2, TrackHint.PLAIN), speed("Swings / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.bottom - fl.height() * 0.08f
            sky(c, p, fl, col("sky"), col("sky2"))
            stroke(p, 0xFF8C6A4E.toInt(), max(1f, fmin * 0.006f))
            for (k in 0..2) { val x = fl.left + fl.width() * (0.15f + k * 0.3f); val top = g - fl.height() * (0.3f + 0.15f * k)
                c.drawRect(x, top, x + fl.width() * 0.18f, g, p)
                var y = top; while (y < g) { c.drawLine(x, y, x + fl.width() * 0.18f, y, p); y += fl.height() * 0.06f } }
            for (k in 0 until i("count")) {
                val mx = fl.left + fl.width() * (0.3f + 0.45f * k); val top = fl.top + fl.height() * 0.15f; val yc = col("crane")
                stroke(p, yc, max(2f, fmin * 0.015f)); c.drawLine(mx, g, mx, top, p)
                val ang = 0.35f * osc(n, k * 0.3f); val jl = fl.width() * 0.35f
                val ex = mx + cos(ang) * jl; val ey = top + sin(ang) * jl * 0.15f
                c.drawLine(mx - cos(ang) * jl * 0.3f, top, ex, ey, p)
                stroke(p, 0xFF333333.toInt(), max(1f, fmin * 0.003f)); val hy = ey + fl.height() * 0.25f; c.drawLine(ex, ey, ex, hy, p)
                fill(p, 0xFF9A3B2E.toInt()); c.drawRect(ex - fmin * 0.08f, hy, ex + fmin * 0.08f, hy + fmin * 0.02f, p)
                if (sin(TAU * 3 * t + k) > 0f) puff(c, p, mx, top - fmin * 0.01f, fmin * 0.03f, 0xFFFF3B30.toInt(), 0.9f)
            }
            fill(p, 0xFFB59872.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            true
        },
        colors = listOf(col("crane", "Cranes", 0xFFF2B705), col("sky", "Sky top", 0xFFA9CDEB), col("sky2", "Sky low", 0xFFEFE3CF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SUNSET_CITY, "Sunset city", O,
        "A skyline in black against a burning sunset, the sun sinking and rising behind the towers, birds crossing.",
        listOf(f("horizon", "Street level", 0f, 1f, 0.8f, TrackHint.HEIGHT).down(), speed("Sunsets / loop", 0, 2, 1), lineW(), lineSoft(), n("birds", "Birds", 0, 20, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.5f + 0.5f * p("horizon"))
            sky(c, p, fl, col("sky"), col("sky2"), col("mid"))
            val sy = g - fl.height() * 0.15f + (if (sp == 0) 0f else 0.5f - 0.5f * cos(TAU * n * t)) * fl.height() * 0.2f
            puff(c, p, fl.centerX(), sy, fmin * 0.4f, 0xFFFFD27A.toInt(), 0.6f)
            fill(p, col("sun")); c.drawCircle(fl.centerX(), sy, fmin * 0.12f, p)
            buildings(c, p, fl, g, fl.width(), 0f, 9, fl.height() * 0.15f, fl.height() * 0.45f, 0xFF1A1426.toInt(), 0, 15)
            fill(p, 0xFF1A1426.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            stroke(p, 0xFF1A1426.toInt(), max(1f, fmin * 0.005f))
            for (k in 0 until i("birds")) { val x = fl.left + fr(t + k * 0.13f) * fl.width(); val y = fl.top + fl.height() * (0.2f + 0.05f * (k % 8)); val w = fmin * 0.02f; val f = osc(10, k * 0.2f) * w * 0.5f
                c.drawLine(x - w, y - f, x, y, p); c.drawLine(x, y, x + w, y - f, p) }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF3B2A6B), col("mid", "Sky middle", 0xFFF2645A), col("sky2", "Sky low", 0xFFFFC46B), col("sun", "Sun", 0xFFFFE9A8)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.BILLBOARDS, "Billboard wall", O,
        "Walls of giant billboards and screens flash and change pictures behind the element, like a busy city square.",
        listOf(n("count", "Screens", 2, 12, 6, TrackHint.PLAIN), speed("Changes / loop", 2, 8, 4), seed(), n("rows", "Rows", 1, 4, 2, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame
            fill(p, 0xFF111118.toInt()); c.drawRect(fl, p)
            val nk = i("count"); val rows = i("rows"); val cols = max(1, (nk + rows - 1) / rows)
            for (k in 0 until nk) {
                val col = k % cols; val row = k / cols
                val l = fl.left + fl.width() * col / cols + fmin * 0.015f; val r = fl.left + fl.width() * (col + 1) / cols - fmin * 0.015f
                val tp = fl.top + fl.height() * (0.05f + row * (0.9f / rows)); val bt = tp + fl.height() * (0.76f / rows)
                val step = (n * t + hash(k, 1)).toInt().mod(n); val h = hash(k, step, 2)
                linGrad(p, l, tp, r, bt, intArrayOf(fromHsv(h, 0.8f, 1f), fromHsv(h + 0.15f, 0.9f, 0.6f)))
                c.drawRect(l, tp, r, bt, p); p.shader = null
                fill(p, 0xCCFFFFFF.toInt())
                when (step.mod(3)) { 0 -> c.drawCircle((l + r) / 2f, (tp + bt) / 2f, (bt - tp) * 0.25f, p); 1 -> c.drawRect(l + (r - l) * 0.15f, (tp + bt) / 2f - (bt - tp) * 0.08f, r - (r - l) * 0.15f, (tp + bt) / 2f + (bt - tp) * 0.08f, p); else -> { val pa = Path(); star(pa, (l + r) / 2f, (tp + bt) / 2f, (bt - tp) * 0.3f); c.drawPath(pa, p) } }
            }
            true
        },
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.BRIDGE_CROSSING, "Bridge crossing", O,
        "Driving over a suspension bridge: the cables and towers sweep past while the water sparkles below.",
        listOf(sp1("Towers / loop"), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val deck = fl.top + fl.height() * 0.72f; val per = fl.width() * 1.4f; val bc = col("bridge")
            sky(c, p, RectF(fl.left, fl.top, fl.right, deck), col("sky"), col("sky2"))
            fill(p, col("water")); c.drawRect(fl.left, deck, fl.right, fl.bottom, p)
            val off = shift(2, per)
            strip(fl.left, fl.right, per, off, 1) { x, _ ->
                fill(p, bc); c.drawRect(x - fmin * 0.03f, fl.top + fl.height() * 0.05f, x + fmin * 0.03f, deck, p)
                stroke(p, bc, max(1.5f, fmin * 0.008f))
                c.drawPath(Path().apply { moveTo(x, fl.top + fl.height() * 0.07f); quadTo(x + per / 2f, deck + fl.height() * 0.05f, x + per, fl.top + fl.height() * 0.07f) }, p)
                stroke(p, bc, max(1f, fmin * 0.003f))
                for (k in 1 until 10) { val hx = x + per * k / 10f; val u = k / 10f; val cy0 = fl.top + fl.height() * 0.07f + (deck - fl.top - fl.height() * 0.07f + fl.height() * 0.05f) * 4f * u * (1 - u) * 0.5f * 1.9f
                    c.drawLine(hx, min(cy0, deck), hx, deck, p) }
            }
            fill(p, 0xFF55575E.toInt()); c.drawRect(fl.left, deck, fl.right, deck + fmin * 0.05f, p)
            true
        },
        colors = listOf(col("bridge", "Bridge", 0xFFC8452F), col("sky", "Sky top", 0xFF8AC3EE), col("sky2", "Sky low", 0xFFDCEFFB), col("water", "Water", 0xFF3E7CB0)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.OLD_TOWN, "Old town", O,
        "Crooked old houses with steep roofs, timber frames and flower boxes stroll past on a cobbled lane.",
        listOf(sp1(), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.82f; val per = fl.width() * 1.6f; val m = 5; val gap = per / m
            sky(c, p, fl, col("sky"), col("sky2"))
            strip(fl.left, fl.right, gap, shift(2, per), m) { x, id ->
                val hh = fl.height() * (0.35f + 0.2f * hash(id, 1, 33)); val hc = OLD_COLORS[id % OLD_COLORS.size]
                fill(p, hc); c.drawRect(x, g - hh, x + gap, g, p)
                fill(p, col("roof")); c.drawPath(Path().apply { moveTo(x - gap * 0.04f, g - hh); lineTo(x + gap / 2f, g - hh - gap * 0.7f); lineTo(x + gap * 1.04f, g - hh); close() }, p)
                stroke(p, 0xFF5B3A22.toInt(), max(1f, fmin * 0.006f))
                c.drawLine(x, g - hh * 0.5f, x + gap, g - hh * 0.5f, p); c.drawLine(x + gap * 0.5f, g - hh, x + gap * 0.5f, g, p); c.drawLine(x, g - hh, x + gap * 0.5f, g - hh * 0.5f, p)
                fill(p, 0xFFD9ECF7.toInt()); c.drawRect(x + gap * 0.15f, g - hh * 0.85f, x + gap * 0.35f, g - hh * 0.62f, p); c.drawRect(x + gap * 0.65f, g - hh * 0.85f, x + gap * 0.85f, g - hh * 0.62f, p)
                fill(p, 0xFFE8504A.toInt()); for (k in 0..2) c.drawCircle(x + gap * (0.18f + k * 0.07f), g - hh * 0.6f, gap * 0.025f, p)
            }
            fill(p, 0xFF8E857A.toInt()); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            fill(p, 0xFF7A7166.toInt()); strip(fl.left, fl.right, fmin * 0.06f, shift(4, fmin * 0.06f * 8), 8) { x, _ -> c.drawCircle(x, g + (fl.bottom - g) * 0.5f, fmin * 0.022f, p) }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF9BCBEA), col("sky2", "Sky low", 0xFFF1E9D8), col("roof", "Roofs", 0xFF6B3A2A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.OFFICE_WINDOWS, "Office windows", O,
        "Close on an office tower at dusk: window after window switches its light on and off in patterns.",
        listOf(n("cols", "Columns", 3, 12, 6, TrackHint.PLAIN), speed("Changes / loop", 2, 8, 4), seed(), f("lit", "Lights on", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val nc = i("cols"); val cw = fl.width() / nc; val rows = max(2, (fl.height() / (cw * 0.8f)).toInt())
            fill(p, col("wall")); c.drawRect(fl, p)
            for (r in 0 until rows) for (k in 0 until nc) {
                val step = (n * t + 0.3f * hash(k, r, 7)).toInt().mod(n)
                val on = hash(k, r, step + 40) < p("lit")
                val l = fl.left + k * cw + cw * 0.12f; val tp = fl.top + r * fl.height() / rows + cw * 0.08f
                fill(p, if (on) col("light") else tone(col("wall"), 0.6f))
                c.drawRect(l, tp, l + cw * 0.76f, tp + fl.height() / rows - cw * 0.16f, p)
            }
            true
        },
        colors = listOf(col("wall", "Facade", 0xFF2E3442), col("light", "Lights", 0xFFFFE6A0)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.TAXI_RIDE, "Taxi window", O,
        "The view from a taxi's back seat: the city blurs past, lamp posts flick by close up and the window frame rocks.",
        listOf(speed("Blocks / loop", 1, 6, 2), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), col("sky2"))
            buildings(c, p, fl, fl.bottom, per, shift(1, per), 7, fl.height() * 0.4f, fl.height() * 0.8f, 0xFF65708A.toInt(), 0x88FFE6A0.toInt(), 16)
            stroke(p, 0xFF22252B.toInt(), max(2f, fmin * 0.02f))
            strip(fl.left, fl.right, fl.width() * 0.8f, shift(4, fl.width() * 0.8f), 1) { x, _ -> c.drawLine(x, fl.top, x, fl.bottom, p) }
            val rock = osc(4) * fmin * 0.006f; val fc = col("frame")
            c.save(); c.translate(0f, rock); fill(p, fc)
            val path = Path().apply { fillType = Path.FillType.EVEN_ODD; addRect(fl.left - 6f, fl.top - 6f, fl.right + 6f, fl.bottom + 6f, Path.Direction.CW)
                addRoundRect(fl.left + fl.width() * 0.05f, fl.top + fl.height() * 0.08f, fl.right - fl.width() * 0.05f, fl.bottom - fl.height() * 0.25f, fmin * 0.08f, fmin * 0.08f, Path.Direction.CW) }
            c.drawPath(path, p); c.restore(); true
        },
        colors = listOf(col("frame", "Car inside", 0xFF2A2420), col("sky", "Sky top", 0xFF6E8FB8), col("sky2", "Sky low", 0xFFE0C9A6)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FLYING_CARS, "Flying cars", O,
        "A future city of tall spires: lanes of hover cars zip past at different heights, trailing light.",
        listOf(n("count", "Cars / lane", 1, 8, 3, TrackHint.PLAIN), speed("Passes / loop", 1, 6, 1), seed()),
        draw { c, p ->
            val fl = frame
            sky(c, p, fl, col("sky"), col("sky2"))
            val per = fl.width() * 1.5f; val gap = per / 6
            strip(fl.left, fl.right, gap, shift(1, per), 6) { x, id ->
                val h = fl.height() * (0.45f + 0.4f * hash(id, 1, 71)); val bw = gap * 0.35f
                fill(p, 0xFF22304E.toInt()); c.drawPath(Path().apply { moveTo(x, fl.bottom); lineTo(x + bw * 0.3f, fl.bottom - h); lineTo(x + bw * 0.5f, fl.bottom - h - fmin * 0.08f); lineTo(x + bw * 0.7f, fl.bottom - h); lineTo(x + bw, fl.bottom); close() }, p)
                fill(p, 0xAA7FF6FF.toInt()); c.drawRect(x + bw * 0.45f, fl.bottom - h, x + bw * 0.55f, fl.bottom, p)
            }
            for (ln in 0..2) {
                val y = fl.top + fl.height() * (0.3f + 0.18f * ln); val dir = if (ln % 2 == 0) 1f else -1f; val s = fmin * (0.06f + 0.02f * ln)
                for (k in 0 until i("count")) {
                    val q = fr(n * (ln + 1) * t + k.toFloat() / i("count")); val x = if (dir > 0) lerp(fl.left - s * 3, fl.right + s * 3, q) else lerp(fl.right + s * 3, fl.left - s * 3, q)
                    linGrad(p, x - dir * s * 4f, 0f, x, 0f, intArrayOf(0x00FF5FD2, 0x88FF5FD2.toInt())); c.drawRect(min(x, x - dir * s * 4f), y - s * 0.08f, max(x, x - dir * s * 4f), y + s * 0.08f, p); p.shader = null
                    fill(p, CAR_COLORS[(k + ln + seed).mod(CAR_COLORS.size)]); c.drawRoundRect(x - s, y - s * 0.3f, x + s, y + s * 0.2f, s * 0.3f, s * 0.3f, p)
                    fill(p, 0xCCBFF4FF.toInt()); c.drawRoundRect(x - s * 0.4f, y - s * 0.5f, x + s * 0.5f, y - s * 0.15f, s * 0.2f, s * 0.2f, p)
                }
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF1A2A4A), col("sky2", "Sky low", 0xFF6FC3D9)), blend = ModBlend.BEHIND, clip = false,
    )
}

val CAR_COLORS = intArrayOf(0xFFE53935.toInt(), 0xFF1E88E5.toInt(), 0xFFFDD835.toInt(), 0xFF43A047.toInt(), 0xFFF5F5F5.toInt(), 0xFF212121.toInt(), 0xFFFB8C00.toInt(), 0xFF8E24AA.toInt())
private val PERSON_COLORS = intArrayOf(0xFF2E3A59.toInt(), 0xFF9C2F2F.toInt(), 0xFF2F6E4A.toInt(), 0xFF5A3E8C.toInt(), 0xFF333333.toInt())
private val HOUSE_COLORS = intArrayOf(0xFFF2E6C9.toInt(), 0xFFCFE3F2.toInt(), 0xFFF5D0C5.toInt(), 0xFFDDEBC9.toInt())
private val OLD_COLORS = intArrayOf(0xFFF3E3C3.toInt(), 0xFFE9C9B4.toInt(), 0xFFF0D98C.toInt(), 0xFFC9DCC4.toInt(), 0xFFE2C4D6.toInt())
