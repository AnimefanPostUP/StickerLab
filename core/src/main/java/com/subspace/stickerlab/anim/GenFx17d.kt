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
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The seventeenth set, part four (20): space: planets with rings and moons, solar systems,
 * asteroid belts and floating debris, nebulae, stations, comets and flybys. Most are drawn behind
 * the element ([ModBlend.BEHIND]); the orbits pass in front of it on their near side.
 * Helpers: GenFx17Core.kt.
 */

/** Deep space over [fl]: [bg] with a few twinkling stars. */
private fun Gx.space(c: Canvas, p: Paint, fl: RectF, bg: Int, base: Int = 70) {
    // the "Stars" setting: 0.5 = as many as the scene was made with
    val stars = if (m.spec.param("stars") != null) Math.round(base * 2f * p("stars")) else base
    val pass = SceneReach.skyPass.get()
    if (pass == SceneReach.NO_SKY) return
    // one subject, or things scattered in space, seen from further off: the sky and stars go on
    // as far as the camera sees
    val v = ctx.view?.takeIf { pass == SceneReach.WIDE_SKY || SceneReach.of(m.type) == SceneReach.ONCE }
    linGrad(p, 0f, fl.top, 0f, fl.bottom, intArrayOf(bg, mix(bg, 0xFF2A1A4A.toInt(), 0.5f)))
    c.drawRect(if (v == null) fl else RectF(v).apply { union(fl) }, p); p.shader = null
    starsIn(c, p, fl, stars, fmin * 0.0045f)
    if (v == null) return
    val x0 = floor((v.left - fl.left) / fl.width()).toInt().coerceIn(-3, 0); val x1 = floor((v.right - fl.left) / fl.width()).toInt().coerceIn(0, 3)
    val y0 = floor((v.top - fl.top) / fl.height()).toInt().coerceIn(-3, 0); val y1 = floor((v.bottom - fl.top) / fl.height()).toInt().coerceIn(0, 3)
    // other stars in every frame-sized part around
    for (j in y0..y1) for (i in x0..x1) {
        if (i == 0 && j == 0) continue
        val part = RectF(fl).apply { offset(i * fl.width(), j * fl.height()) }
        starsIn(c, p, part, stars, fmin * 0.0045f, s = (j + 3) * 7 + i + 4)
    }
}

/** A ring around a planet at ([x], [y]): an ellipse [rx] × [ry] tilted [deg]; [front] = only the near half. */
private fun Gx.ring(c: Canvas, p: Paint, x: Float, y: Float, rx: Float, ry: Float, deg: Float, col: Int, front: Boolean) {
    stroke(p, col, max(1.5f, ry * 0.25f))
    c.save(); c.rotate(deg, x, y)
    c.drawArc(x - rx, y - ry, x + rx, y + ry, if (front) 0f else 180f, 180f, false, p)
    stroke(p, withA(col, A(col) / 2), max(1f, ry * 0.1f))
    c.drawArc(x - rx * 1.15f, y - ry * 1.15f, x + rx * 1.15f, y + ry * 1.15f, if (front) 0f else 180f, 180f, false, p)
    c.restore()
}

fun GenReg.seventeenthFxD() {
    val O = EffectGroup.OVERLAY
    fun bg() = col("space", "Space", 0xFF070818)

    fx(
        EffectType.RINGED_PLANET, "Ringed planet", O,
        "A big ringed planet turns slowly behind the element, its bands drifting and its ring passing in front.",
        listOf(size("Planet size", 0.5f), f("tilt", "Ring tilt", -45f, 45f, -18f, TrackHint.ANGLE, "%.0f°"), speed("Turns / loop", -4, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; val r = fmin * (0.15f + p("size") * 0.3f); val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val pc = col("planet")
            space(c, p, fl, col("space"))
            ring(c, p, x, y, r * 1.8f, r * 0.45f, p("tilt"), col("ring"), false)
            ball(c, p, x, y, r, pc)
            c.save(); c.clipPath(Path().apply { addCircle(x, y, r, Path.Direction.CW) })
            for (k in 0 until 5) { val by = y - r + r * 2f * (k + 0.5f) / 5f; fill(p, withA(tone(pc, 0.7f + 0.15f * k), 70)); c.drawRect(x - r, by - r * 0.08f + r * 0.03f * osc(sp, k * 0.2f), x + r, by + r * 0.08f, p) }
            radGrad(p, x - r * 0.4f, y - r * 0.4f, r * 1.8f, intArrayOf(0x00000000, 0x00000000, 0xAA000000.toInt()), floatArrayOf(0f, 0.55f, 1f)); c.drawCircle(x, y, r, p); p.shader = null
            c.restore()
            ring(c, p, x, y, r * 1.8f, r * 0.45f, p("tilt"), col("ring"), true)
            true
        },
        colors = listOf(bg(), col("planet", "Planet", 0xFFE0A86A), col("ring", "Ring", 0xCCF2DDB5)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SOLAR_SYSTEM, "Solar system", O,
        "The element sits beside a glowing sun while planets of every size circle it on their tilted orbits.",
        listOf(n("count", "Planets", 2, 8, 5, TrackHint.PLAIN), f("tilt", "Tilt", 0f, 1f, 0.35f, TrackHint.ANGLE), speed("Orbits / loop", 1, 4, 1), lineW(), lineSoft(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; val sx = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val sy = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val ty = 0.15f + p("tilt") * 0.6f
            space(c, p, fl, col("space"))
            puff(c, p, sx, sy, fmin * 0.2f, col("sun"), 0.7f); ball(c, p, sx, sy, fmin * 0.06f, if (col("sun") == 0xFFFFC44A.toInt()) 0xFFFFD86A.toInt() else mix(col("sun"), -1, 0.2f), 0f, 0f, 0.8f)
            for (k in 0 until i("count")) {
                val rr = fmin * (0.12f + 0.065f * k); stroke(p, 0x33FFFFFF, 1f); c.drawOval(sx - rr, sy - rr * ty, sx + rr, sy + rr * ty, p)
                val a = TAU * (n * t * (i("count") - k) + hash(k, 1)); val px = sx + cos(a) * rr; val py = sy + sin(a) * rr * ty
                ball(c, p, px, py, fmin * (0.012f + 0.02f * hash(k, 2)), PLANET_COLORS[k % PLANET_COLORS.size], (sx - px) / rr, (sy - py) / rr)
            }
            true
        },
        colors = listOf(bg(), col("sun", "Sun", 0xFFFFC44A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.MOON_SURFACE, "On the moon", O,
        "A gray cratered moonscape under a black sky, the blue Earth slowly rising and setting over the horizon.",
        listOf(f("horizon", "Ground", 0f, 1f, 0.7f, TrackHint.HEIGHT).down(), speed("Earthrises / loop", 0, 2, 1), seed(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.45f + 0.45f * p("horizon"))
            space(c, p, fl, 0xFF040408.toInt())
            val ey = g - fl.height() * 0.18f * (if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * n * t)) + fl.height() * 0.06f
            ball(c, p, fl.left + fl.width() * 0.7f, ey, fmin * 0.1f, col("earth"))
            fill(p, 0xBB5FBF6A.toInt()); c.drawCircle(fl.left + fl.width() * 0.68f, ey - fmin * 0.02f, fmin * 0.035f, p)
            fill(p, col("ground")); c.drawPath(ridgePath(fl.left, fl.right, g, fl.height() * 0.02f, fl.width(), 0f, 200, fl.bottom, 0.5f), p)
            for (k in 0 until 9) { val x = fl.left + fl.width() * hash(k, 1); val y = g + (fl.bottom - g) * (0.2f + 0.7f * hash(k, 2)); val r = fmin * (0.02f + 0.05f * hash(k, 3)) * (0.5f + (y - g) / (fl.bottom - g))
                fill(p, 0xFF6E6E74.toInt()); c.drawOval(x - r, y - r * 0.35f, x + r, y + r * 0.35f, p); fill(p, 0xFFA4A4AA.toInt()); c.drawOval(x - r, y - r * 0.2f, x + r * 0.9f, y + r * 0.35f, p.apply { style = Paint.Style.STROKE; strokeWidth = max(1f, r * 0.12f) }) }
            true
        },
        colors = listOf(col("earth", "Planet", 0xFF3F86D8), col("ground", "Ground", 0xFF8E8E94)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ASTEROID_BELT, "Asteroid belt", O,
        "Lumpy asteroids tumble past in layers of depth, the near ones big and fast, the far ones tiny specks.",
        listOf(n("count", "Asteroids", 4, 60, 24, TrackHint.PLAIN), ch("dir", "Drifting", 0, "Left", "Right"), speed("Passes / loop", 1, 4, 1), seed(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val sg = if (i("dir") == 0) -1f else 1f
            space(c, p, fl, col("space"))
            val list = (0 until i("count")).sortedBy { hash(it, 1) }
            for (k in list) {
                val layer = 1 + (hash(k, 1) * 3).toInt(); val q = fr(layer * n * t + hash(k, 2))
                val x = if (sg > 0) lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, q) else lerp(fl.right + fmin * 0.2f, fl.left - fmin * 0.2f, q)
                val y = fl.top + fl.height() * hash(k, 3); val r = fmin * 0.018f * layer * layer * (0.5f + hash(k, 4))
                val rc = tone(col("rock"), 0.5f + 0.2f * layer)
                fill(p, rc); c.drawPath(rockPath(x, y, r, TAU * (layer * n * t * (if (k % 2 == 0) 1 else -1) + hash(k, 5)), k + 31), p)
                fill(p, tone(rc, 0.7f)); c.drawCircle(x + r * 0.2f, y + r * 0.1f, r * 0.22f, p)
            }
            true
        },
        colors = listOf(bg(), col("rock", "Rock", 0xFF8A7C6C)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SPACE_DEBRIS, "Space debris", O,
        "Broken satellite panels, bolts, plates and rocks drift and spin slowly around the element in zero gravity.",
        listOf(n("count", "Pieces", 3, 40, 14, TrackHint.PLAIN), speed("Spins / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; space(c, p, fl, col("space"))
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * fr(hash(k, 1) + 0.04f * sin(TAU * (n * t + hash(k, 2)))); val y = fl.top + fl.height() * fr(hash(k, 3) + 0.04f * cos(TAU * (n * t + hash(k, 4))))
                val s = fmin * (0.02f + 0.05f * hash(k, 5)); val rot = 360f * (n * t * (if (k % 2 == 0) 1 else -1) + hash(k, 6))
                c.save(); c.rotate(rot, x, y)
                when (k % 4) {
                    0 -> { fill(p, 0xFF2A4A8A.toInt()); c.drawRect(x - s, y - s * 0.5f, x + s, y + s * 0.5f, p); stroke(p, 0xFFB0B8C8.toInt(), max(1f, s * 0.06f)); c.drawLine(x, y - s * 0.5f, x, y + s * 0.5f, p); c.drawLine(x - s, y, x + s, y, p) }
                    1 -> { fill(p, 0xFFB8BCC4.toInt()); c.drawPath(Path().apply { moveTo(x - s, y - s * 0.3f); lineTo(x + s * 0.8f, y - s * 0.6f); lineTo(x + s, y + s * 0.4f); lineTo(x - s * 0.6f, y + s * 0.5f); close() }, p) }
                    2 -> { fill(p, 0xFF9A9EA6.toInt()); c.drawCircle(x, y, s * 0.4f, p); c.drawRect(x - s * 0.15f, y, x + s * 0.15f, y + s, p) }
                    else -> { fill(p, 0xFF6E6458.toInt()); c.drawPath(rockPath(x, y, s * 0.7f, 0f, k), p) }
                }
                c.restore()
            }
            true
        },
        colors = listOf(bg()),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.GAS_GIANT, "Gas giant", O,
        "A huge striped gas giant fills the sky, its colored bands and big storm sliding along as it turns.",
        listOf(size("Planet size", 0.7f), speed("Turns / loop", -4, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val r = fmin * (0.3f + p("size") * 0.5f); val x = fl.left + fl.width() * 0.6f; val y = fl.top + fl.height() * 0.65f
            space(c, p, fl, col("space"))
            c.save(); c.clipPath(Path().apply { addCircle(x, y, r, Path.Direction.CW) })
            val b1 = col("a"); val b2 = col("b"); val nb = 9
            for (k in 0 until nb) { val by0 = y - r + 2f * r * k / nb; fill(p, if (k % 2 == 0) b1 else mix(b1, b2, 0.5f + 0.5f * hash(k, 1))); c.drawRect(x - r, by0, x + r, by0 + 2f * r / nb + 1f, p) }
            val sxp = x + r * 1.4f * (fr(sp * t) * 2f - 1f); fill(p, tone(b2, 0.85f)); c.drawOval(sxp - r * 0.2f, y + r * 0.15f, sxp + r * 0.2f, y + r * 0.3f, p)
            radGrad(p, x - r * 0.45f, y - r * 0.45f, r * 1.9f, intArrayOf(0x22FFFFFF, 0x00000000, 0xCC000000.toInt()), floatArrayOf(0f, 0.5f, 1f)); c.drawCircle(x, y, r, p); p.shader = null
            c.restore()
            ball(c, p, fl.left + fl.width() * 0.2f, fl.top + fl.height() * 0.2f, fmin * 0.04f, 0xFFCFC8BD.toInt(), 0.8f, 0.4f)
            true
        },
        colors = listOf(bg(), col("a", "Band 1", 0xFFE8C9A0), col("b", "Band 2", 0xFFB86A3A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.PLANET_RISE, "Planet rise", O,
        "Standing on an alien world: a giant planet rises over the curved horizon, glowing at its rim, then sinks again.",
        listOf(speed("Rises / loop", 0, 2, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.72f
            space(c, p, fl, col("space"))
            val q = if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * n * t); val r = fmin * 0.4f; val py = g + r * 0.6f - q * r * 1.1f
            puff(c, p, fl.centerX(), py, r * 1.25f, col("planet"), 0.3f)
            ball(c, p, fl.centerX(), py, r, col("planet"), 0.3f, -0.7f, 0.15f)
            fill(p, col("ground")); c.drawOval(fl.left - fl.width() * 0.5f, g, fl.right + fl.width() * 0.5f, g + fl.height() * 0.8f, p)
            // further than the frame: the horizon goes on level from where the curve leaves it
            ctx.view?.let { v ->
                val edge = g + fl.height() * 0.4f * (1f - sqrt(0.75f))
                if (v.left < fl.left) c.drawRect(v.left, edge, fl.left, v.bottom, p)
                if (v.right > fl.right) c.drawRect(fl.right, edge, v.right, v.bottom, p)
                if (v.bottom > fl.bottom) c.drawRect(fl.left, fl.bottom, fl.right, v.bottom, p)
                if (v.bottom > g + fl.height() * 0.4f) c.drawRect(fl.left, g + fl.height() * 0.4f, fl.right, v.bottom, p)
            }
            radGrad(p, fl.centerX(), g, fl.width() * 0.6f, intArrayOf(withA(col("planet"), 80), 0)); c.drawRect(fl.left, g - fl.height() * 0.05f, fl.right, g + fl.height() * 0.1f, p); p.shader = null
            true
        },
        colors = listOf(bg(), col("planet", "Planet", 0xFF5FA8E8), col("ground", "Ground", 0xFF3A2A4A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.NEBULA, "Nebula", O,
        "Glowing clouds of colored gas swirl slowly in deep space behind the element, stars shining through.",
        listOf(n("count", "Clouds", 3, 20, 10, TrackHint.PLAIN), speed("Drifts / loop", 1, 4, 1), seed(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; space(c, p, fl, col("space"), 90)
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * fr(hash(k, 1) + 0.05f * sin(TAU * (n * t + hash(k, 2)))); val y = fl.top + fl.height() * fr(hash(k, 3) + 0.05f * cos(TAU * (n * t + hash(k, 4))))
                puff(c, p, x, y, fmin * (0.15f + 0.25f * hash(k, 5)), if (k % 3 == 0) col("a") else if (k % 3 == 1) col("b") else mix(col("a"), col("b"), 0.5f), 0.35f, 0.2f)
            }
            starsIn(c, p, fl, 20, fmin * 0.007f, s = 7)
            true
        },
        colors = listOf(bg(), col("a", "Gas 1", 0xFFFF4FA8), col("b", "Gas 2", 0xFF4F8CFF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SPACE_STATION, "Space station", O,
        "A ring-shaped space station turns in orbit behind the element, its windows glowing and its lights blinking.",
        listOf(size("Size", 0.5f), speed("Turns / loop", -3, 3, 1), lineW(), lineSoft(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; val r = fmin * (0.2f + p("size") * 0.25f); val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height())
            space(c, p, fl, col("space"))
            ball(c, p, fl.left + fl.width() * 0.15f, fl.bottom - fl.height() * 0.05f, fmin * 0.35f, 0xFF3A7AC8.toInt(), 0.6f, -0.6f)
            c.save(); c.rotate(360f * sp * t / 4f, x, y)
            stroke(p, col("hull"), r * 0.16f); c.drawCircle(x, y, r, p)
            stroke(p, 0xFF8A8E96.toInt(), r * 0.05f); for (k in 0..3) { val a = TAU * k / 4f; c.drawLine(x, y, x + cos(a) * r, y + sin(a) * r, p) }
            fill(p, 0xFFFFE6A0.toInt()); for (k in 0 until 16) { val a = TAU * k / 16f; c.drawCircle(x + cos(a) * r, y + sin(a) * r, r * 0.025f, p) }
            c.restore()
            fill(p, 0xFFB8BCC4.toInt()); c.drawCircle(x, y, r * 0.15f, p)
            fill(p, 0xFF2A4A8A.toInt()); c.drawRect(x - r * 0.9f, y - r * 0.06f, x - r * 0.25f, y + r * 0.06f, p); c.drawRect(x + r * 0.25f, y - r * 0.06f, x + r * 0.9f, y + r * 0.06f, p)
            if (sin(TAU * 4 * t) > 0.5f) puff(c, p, x, y - r * 0.15f, r * 0.08f, 0xFFFF3B30.toInt(), 0.9f)
            true
        },
        colors = listOf(bg(), col("hull", "Station", 0xFFC8CCD4)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.WARP_SPEED, "Warp speed", O,
        "Stars stretch into streaks rushing out from the middle as the element jumps to hyperspace.",
        listOf(n("count", "Stars", 20, 250, 110, TrackHint.PLAIN), f("stretch", "Streak length", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Rushes / loop", 1, 8, 2), seed(), lineW(), lineSoft(), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; sky(c, p, fl, col("space"), col("space"))
            val ox = fl.centerX() + (p("x") - 0.5f) * fl.width(); val oy = fl.centerY() + (p("y") - 0.5f) * fl.height(); val sc = col("star"); val maxd = fmin * 0.75f
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val a = TAU * hash(k, 2); val d0 = maxd * q * q; val d1 = maxd * (q * q + (0.02f + p("stretch") * 0.15f) * q)
                stroke(p, withA(sc, ink(cl(q * 3f))), max(1f, fmin * 0.004f * q * 2f))
                c.drawLine(ox + cos(a) * d0, oy + sin(a) * d0, ox + cos(a) * d1, oy + sin(a) * d1, p)
            }
            puff(c, p, ox, oy, fmin * 0.2f, sc, 0.25f); true
        },
        colors = listOf(col("space", "Space", 0xFF050614), col("star", "Stars", 0xFFCFE4FF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.COMET_FLYBY, "Comet flyby", O,
        "A bright comet sweeps across the starry sky, its glowing tail streaming behind it.",
        listOf(size("Comet size", 0.4f), speed("Passes / loop", 1, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), ch("dir", "Flies", 0, "To the right", "To the left")),
        draw { c, p ->
            val fl = frame; space(c, p, fl, col("space"))
            val q = fr(n * t); val way = if (i("dir") == 0) 1f else -1f
            val x = if (way > 0f) lerp(fl.left - fl.width() * 0.2f, fl.right + fl.width() * 0.2f, q) else lerp(fl.right + fl.width() * 0.2f, fl.left - fl.width() * 0.2f, q); val y = lerp(fl.top + fl.height() * 0.2f, fl.top + fl.height() * 0.6f, q)
            val r = fmin * (0.015f + p("size") * 0.04f); val tc = col("tail")
            if (!ownTrail(c, 8, r * 3f, tc, 0f) { f, o -> o.set(x - way * f * fmin * 0.5f, y - f * fmin * 0.15f) }) for (k in 12 downTo 1) { val f = k / 12f; puff(c, p, x - way * f * fmin * 0.5f, y - f * fmin * 0.15f, r * (1f + f * 3f), tc, 0.25f * (1f - f)) }
            puff(c, p, x, y, r * 3f, tc, 0.6f); fill(p, -1); c.drawCircle(x, y, r, p)
            true
        },
        colors = listOf(bg(), col("tail", "Tail", 0xFF8FE3FF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ACCRETION_DISK, "Accretion disk", O,
        "A black hole behind the element with a glowing disk of matter swirling around it, the far side bent over the top.",
        listOf(size("Size", 0.5f), f("tilt", "Tilt", 0f, 1f, 0.3f, TrackHint.ANGLE), speed("Swirls / loop", -4, 4, 2), lineW(), lineSoft(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; val r = fmin * (0.12f + p("size") * 0.2f); val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val ty = 0.12f + p("tilt") * 0.5f; val dc = col("disk")
            space(c, p, fl, col("space"))
            puff(c, p, x, y, r * 3f, dc, 0.2f)
            for (k in 0 until 40) {
                val f = k / 40f; val rr = r * (1.4f + 1.4f * f); val a0 = TAU * (sp * t * (3 - k * 3 / 40) + hash(k, 1))
                stroke(p, withA(mix(-1, dc, f), ink(0.5f * (1f - f) + 0.2f)), max(1f, r * 0.05f))
                c.drawArc(x - rr, y - rr * ty, x + rr, y + rr * ty, Math.toDegrees(a0.toDouble()).toFloat(), 80f, false, p)
            }
            stroke(p, withA(dc, 180), max(1f, r * 0.12f)); c.drawArc(x - r * 1.25f, y - r * 1.25f, x + r * 1.25f, y + r * 1.25f, 180f, 180f, false, p)
            fill(p, 0xFF000000.toInt()); c.drawCircle(x, y, r, p)
            true
        },
        colors = listOf(bg(), col("disk", "Disk", 0xFFFFA43A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.BINARY_STARS, "Binary stars", O,
        "Two glowing suns of different colors circle each other behind the element, lighting up the space around them.",
        listOf(f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Orbits / loop", -4, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down(), f("tilt", "Orbit tilt", 0f, 1f, 0.35f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val d = fmin * (0.12f + p("dist") * 0.25f)
            space(c, p, fl, col("space"))
            for (k in 0..1) { val a = TAU * sp * t + k * PIF; val sx = x + cos(a) * d; val sy = y + sin(a) * d * p("tilt"); val cc = if (k == 0) col("a") else col("b")
                puff(c, p, sx, sy, fmin * 0.25f, cc, 0.45f); ball(c, p, sx, sy, fmin * (0.05f - k * 0.015f), mix(cc, -1, 0.5f), 0f, 0f, 0.8f) }
            true
        },
        colors = listOf(bg(), col("a", "Star 1", 0xFFFFB84A), col("b", "Star 2", 0xFF5FB8FF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.MOON_ORBITS, "Orbiting moons", O,
        "Little moons circle the element on tilted orbits, passing behind it and in front of it as they go.",
        listOf(n("count", "Moons", 1, 6, 3, TrackHint.PLAIN), size("Moon size", 0.3f), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Orbits / loop", -4, 4, 1), f("tilt", "Orbit tilt", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), b("rings", "Rings", false)),
        draw { c, p ->
            val nk = i("count"); val one = col("color"); val ta = Math.toRadians(p("tilt").toDouble()); val tc = cos(ta).toFloat(); val ts = sin(ta).toFloat()
            fun moon(k: Int, front: Boolean) {
                val rr = rad * (1.2f + p("dist") * 1.2f) * (1f + 0.25f * k); val a = TAU * (sp * t * (1 + (nk - 1 - k) % 2) + hash(k, 1)); val z = sin(a)
                if ((z >= 0f) != front) return
                val tilt = 0.25f + 0.2f * hash(k, 2); var x = cx + cos(a) * rr; var y = cy + z * rr * tilt - cos(a) * rr * 0.15f * (hash(k, 3) - 0.5f)
                if (p("tilt") != 0f) { val ox = x - cx; val oy = y - cy; x = cx + ox * tc - oy * ts; y = cy + ox * ts + oy * tc }
                val r = rad * (0.06f + p("size") * 0.15f) * (1f + 0.2f * z); val mc = if (A(one) > 0) one else PLANET_COLORS[(k + 3) % PLANET_COLORS.size]; val rg = i("rings") == 1
                if (rg) ring(c, p, x, y, r * 1.6f, r * 0.45f, -18f, tone(mc, 1.4f), false)
                ball(c, p, x, y, r, mc, (cx - x) / rr, -0.3f, if (front) 0.35f else 0.2f)
                if (rg) ring(c, p, x, y, r * 1.6f, r * 0.45f, -18f, tone(mc, 1.4f), true)
            }
            for (k in 0 until nk) moon(k, false)
            lay(c, p)
            for (k in 0 until nk) moon(k, true)
            true
        },
        colors = listOf(col("color", "Moons (see-through = mixed)", 0x00D8D2C4)), clip = false,
    )
    fx(
        EffectType.SATELLITES, "Satellites", O,
        "Satellites with blue solar panels circle the element on crossing orbits, blinking as they pass in front.",
        listOf(n("count", "Satellites", 1, 6, 3, TrackHint.PLAIN), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Orbits / loop", -4, 4, 1), f("size", "Satellite size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), n("turn", "Tumbles / loop", 0, 4, 0)),
        draw { c, p ->
            val nk = i("count")
            fun sat(k: Int, front: Boolean) {
                val rr = rad * (1.3f + p("dist") * 1.3f); val a = TAU * (sp * t + k.toFloat() / nk); val z = sin(a); if ((z >= 0f) != front) return
                val tilt = (k - (nk - 1) / 2f) * 25f; val lx = cos(a) * rr; val ly = z * rr * 0.3f
                val rt = Math.toRadians(tilt.toDouble()); val x = cx + (lx * cos(rt) - ly * sin(rt)).toFloat(); val y = cy + (lx * sin(rt) + ly * cos(rt)).toFloat()
                val s = rad * 0.12f * (1f + 0.25f * z) * p("size"); val turn = i("turn")
                if (turn != 0) { c.save(); c.rotate(360f * (turn * t + hash(k, 1)), x, y) }
                fill(p, col("panel")); c.drawRect(x - s * 2.2f, y - s * 0.4f, x - s * 0.6f, y + s * 0.4f, p); c.drawRect(x + s * 0.6f, y - s * 0.4f, x + s * 2.2f, y + s * 0.4f, p)
                fill(p, col("body")); c.drawRect(x - s * 0.6f, y - s * 0.6f, x + s * 0.6f, y + s * 0.6f, p)
                if (front && sin(TAU * 6 * t + k) > 0.6f) puff(c, p, x, y - s * 0.7f, s * 0.6f, col("light"), 0.9f)
                if (turn != 0) c.restore()
            }
            for (k in 0 until nk) sat(k, false)
            lay(c, p)
            for (k in 0 until nk) sat(k, true)
            true
        },
        colors = listOf(col("panel", "Panels", 0xFF2A4A9A), col("body", "Body", 0xFFD8DCE2), col("light", "Blinking light", 0xFFFF4A3A)), clip = false,
    )
    fx(
        EffectType.ROCKET_FLYBY, "Rocket flyby", O,
        "Little rockets shoot across the starry sky trailing flame and puffs of exhaust.",
        listOf(n("count", "Rockets", 1, 6, 2, TrackHint.PLAIN), speed("Passes / loop", 1, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; space(c, p, fl, col("space"))
            for (k in 0 until i("count")) {
                val q = fr(n * t + k.toFloat() / i("count")); val dir = if (k % 2 == 0) 1f else -1f
                val x = if (dir > 0) lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, q) else lerp(fl.right + fmin * 0.2f, fl.left - fmin * 0.2f, q)
                val y = fl.top + fl.height() * (0.2f + 0.6f * hash(k, 1)) - q * fl.height() * 0.15f; val s = fmin * 0.05f
                for (j in 1..6) puff(c, p, x - dir * s * (1.5f + j * 0.8f), y + j * s * 0.1f, s * (0.3f + j * 0.12f), 0xFFC8C8D0.toInt(), 0.3f * (1f - j / 7f))
                c.save(); c.translate(x, y); c.scale(dir, 1f)
                flame(c, p, -s * 1.1f, 0f, s * 0.6f, s * 1.2f, 8 * t + k, a = 0.9f)
                fill(p, 0xFFF2F2F5.toInt()); c.drawPath(Path().apply { moveTo(-s, -s * 0.3f); lineTo(s * 0.6f, -s * 0.3f); quadTo(s * 1.3f, 0f, s * 0.6f, s * 0.3f); lineTo(-s, s * 0.3f); close() }, p)
                fill(p, 0xFFE53935.toInt()); c.drawPath(Path().apply { moveTo(-s, -s * 0.3f); lineTo(-s * 1.2f, -s * 0.65f); lineTo(-s * 0.5f, -s * 0.3f); close(); moveTo(-s, s * 0.3f); lineTo(-s * 1.2f, s * 0.65f); lineTo(-s * 0.5f, s * 0.3f); close() }, p)
                fill(p, 0xFF5FB8FF.toInt()); c.drawCircle(s * 0.2f, 0f, s * 0.14f, p)
                c.restore()
            }
            true
        },
        colors = listOf(bg()),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.UFO_FLYBY, "UFO flyby", O,
        "Flying saucers zip across the night sky, wobbling, lights blinking around their rims and beams sweeping the ground.",
        listOf(n("count", "UFOs", 1, 5, 2, TrackHint.PLAIN), speed("Passes / loop", 1, 4, 1), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; space(c, p, fl, col("space"))
            for (k in 0 until i("count")) {
                val q = fr(n * t + k.toFloat() / i("count")); val x = lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, if (k % 2 == 0) q else 1f - q)
                val y = fl.top + fl.height() * (0.2f + 0.3f * hash(k, 1)) + osc(n * 6, k * 0.3f) * fmin * 0.02f; val s = fmin * 0.09f
                linGrad(p, 0f, y, 0f, fl.bottom, intArrayOf(withA(col("beam"), 90), withA(col("beam"), 0))); c.drawPath(Path().apply { moveTo(x - s * 0.3f, y); lineTo(x + s * 0.3f, y); lineTo(x + s * 1.2f, fl.bottom); lineTo(x - s * 1.2f, fl.bottom); close() }, p); p.shader = null
                fill(p, 0xAA9FE8FF.toInt()); c.drawOval(x - s * 0.45f, y - s * 0.55f, x + s * 0.45f, y + s * 0.1f, p)
                fill(p, 0xFF9AA0AC.toInt()); c.drawOval(x - s, y - s * 0.2f, x + s, y + s * 0.22f, p)
                for (j in 0 until 6) { val on = (j + (8 * t).toInt()) % 3 == 0; fill(p, if (on) 0xFFFFE14A.toInt() else 0xFF5A5E66.toInt()); c.drawCircle(x - s * 0.75f + j * s * 0.3f, y + s * 0.02f, s * 0.06f, p) }
            }
            true
        },
        colors = listOf(bg(), col("beam", "Beam", 0xFF9DFF8A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ALIEN_PLANET, "Alien planet", O,
        "A strange world: two suns, purple sky, glowing mushroom plants and a ringed moon, drifting past slowly.",
        listOf(speed("Scrolls / loop", -3, 3, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.72f; val per = fl.width() * 1.6f
            sky(c, p, fl, col("sky"), col("sky2"))
            puff(c, p, fl.left + fl.width() * 0.25f, fl.top + fl.height() * 0.25f, fmin * 0.12f, 0xFFFFE08A.toInt(), 0.9f)
            puff(c, p, fl.left + fl.width() * 0.4f, fl.top + fl.height() * 0.18f, fmin * 0.07f, 0xFF8AE8FF.toInt(), 0.9f)
            ball(c, p, fl.left + fl.width() * 0.8f, fl.top + fl.height() * 0.25f, fmin * 0.08f, 0xFF9A6AD8.toInt()); ring(c, p, fl.left + fl.width() * 0.8f, fl.top + fl.height() * 0.25f, fmin * 0.14f, fmin * 0.03f, -15f, 0xCCFFD0F0.toInt(), true)
            fill(p, 0xFF3A1A4A.toInt()); c.drawPath(ridgePath(fl.left, fl.right, g, fl.height() * 0.04f, per, shift(1, per), 210, fl.bottom, 0.5f), p)
            strip(fl.left, fl.right, per / 6f, shift(2, per), 6) { x, id ->
                val h = fl.height() * (0.08f + 0.12f * hash(id, 1, 211)); val cc = if (id % 2 == 0) col("plant") else col("plant2")
                stroke(p, 0xFFD8C8E8.toInt(), max(1f, fmin * 0.008f)); c.drawLine(x, g + fmin * 0.02f, x, g - h, p)
                puff(c, p, x, g - h, h * 0.6f, cc, 0.3f * (0.7f + 0.3f * sin(TAU * (2 * t + hash(id, 2, 211)))))
                fill(p, cc); c.drawArc(x - h * 0.35f, g - h * 1.25f, x + h * 0.35f, g - h * 0.75f, 180f, 180f, true, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF2A0F4A), col("sky2", "Sky low", 0xFFE07AB8), col("plant", "Glow plants", 0xFF5AFFD0), col("plant2", "Glow plants 2", 0xFFFF8AE0)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.PULSAR, "Pulsar", O,
        "A spinning neutron star behind the element sweeps two bright beams around like a cosmic lighthouse.",
        listOf(f("width", "Beam width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Sweeps / loop", -6, 6, 2), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down(), f("tilt", "Beam tilt", 0.05f, 1f, 0.5f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val bc = col("beam")
            space(c, p, fl, col("space"))
            val a = TAU * sp * t / 2f; val l = fmin; val wd = 0.05f + p("width") * 0.2f
            for (k in 0..1) { val aa = a + k * PIF
                val path = Path().apply { moveTo(x, y); lineTo(x + cos(aa - wd) * l, y + sin(aa - wd) * l * p("tilt")); lineTo(x + cos(aa + wd) * l, y + sin(aa + wd) * l * p("tilt")); close() }
                radGrad(p, x, y, l, intArrayOf(withA(bc, 200), withA(bc, 0))); c.drawPath(path, p); p.shader = null }
            puff(c, p, x, y, fmin * 0.1f, bc, 0.8f); fill(p, -1); c.drawCircle(x, y, fmin * 0.02f, p)
            true
        },
        colors = listOf(bg(), col("beam", "Beams", 0xFFA8D8FF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SPIRAL_GALAXY, "Spiral galaxy", O,
        "A spiral galaxy of countless stars turns slowly behind the element, its bright core glowing.",
        listOf(n("arms", "Arms", 2, 6, 3, TrackHint.PLAIN), n("count", "Stars", 50, 400, 220, TrackHint.PLAIN), speed("Turns / loop", -3, 3, 1), seed(), f("stars", "Stars", 0f, 1f, 0.5f, TrackHint.WIDTH), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down(), f("tilt", "Disk shape", 0.15f, 1f, 0.6f, TrackHint.ANGLE), f("twist", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val x = (fl.centerX() + (p("x") - 0.5f) * fl.width()); val y = (fl.centerY() + (p("y") - 0.5f) * fl.height()); val na = i("arms"); val rr = fmin * 0.48f
            space(c, p, fl, col("space"), 40)
            puff(c, p, x, y, fmin * 0.2f, col("core"), 0.7f)
            for (k in 0 until i("count")) {
                val f = sqrt17(hash(k, 1)); val arm = k % na; val a = TAU * (sp * t + arm.toFloat() / na) + f * (10f * p("twist")) + (hash(k, 2) - 0.5f) * 0.6f
                val d = rr * f; val sx = x + cos(a) * d; val sy = y + sin(a) * d * p("tilt")
                fill(p, withA(mix(col("core"), col("arm"), f), ink(0.4f + 0.6f * hash(k, 3)))); c.drawCircle(sx, sy, fmin * 0.003f * (1f + hash(k, 4) * 1.5f), p)
            }
            true
        },
        colors = listOf(bg(), col("core", "Core", 0xFFFFE6B0), col("arm", "Arms", 0xFF8AB8FF)),
        blend = ModBlend.BEHIND, clip = false,
    )
}

private fun sqrt17(v: Float) = kotlin.math.sqrt(v)

val PLANET_COLORS = intArrayOf(0xFFC9A57A.toInt(), 0xFFE8D2A0.toInt(), 0xFF4A8AD8.toInt(), 0xFFD8603A.toInt(), 0xFFE0B880.toInt(), 0xFFCFB890.toInt(), 0xFF8AD0E8.toInt(), 0xFF5A7AE8.toInt())
