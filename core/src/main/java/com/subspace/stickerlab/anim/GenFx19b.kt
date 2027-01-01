package com.subspace.stickerlab.anim

import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Where the camera sees past the frame: lasers are placed by the frame, and what should run on to the
 * edge of the picture reaches across [wide]. Without that, [wide] is the frame and nothing changes.
 */

/** The frame and what the camera sees past it. */
private fun Gx.wide(): RectF = seen ?: frame

/** How far the farthest corner of [wide] is from ([x], [y]). */
private fun Gx.farFrom(x: Float, y: Float): Float = wide().let { v -> hypot(max(x - v.left, v.right - x), max(y - v.top, v.bottom - y)) }

/** ([tx], [ty]), moved on along the ray from ([ox], [oy]) until it is past everything seen. */
private fun Gx.past(ox: Float, oy: Float, tx: Float, ty: Float): PointF {
    if (frame.contains(wide())) return PointF(tx, ty)
    val k = max(1f, farFrom(ox, oy) / max(1f, hypot(tx - ox, ty - oy)))
    return PointF(ox + (tx - ox) * k, oy + (ty - oy) * k)
}

/** Which repeats of a pattern [period] long, laid over [lo]..[hi], are needed to fill [from]..[to]. */
private fun repeats(from: Float, to: Float, lo: Float, hi: Float, period: Float): IntRange =
    floor((from - lo) / period).toInt()..ceil((to - hi) / period).toInt()

/**
 * The nineteenth set, part two: 30 laser effects. Beams add up where they cross ([ltLaser] with
 * add), and the effect adds onto the scene (blend ADD) unless noted. Motion makes whole turns per loop.
 */
fun GenReg.laserFx() {
    val L = EffectGroup.LIGHT
    fun bright(def: Float = 0.85f) = amount("Brightness", def)
    fun width(def: Float = 0.3f) = f("width", "Beam width", 0f, 1f, def, TrackHint.WIDTH)
    fun rainbow(def: Boolean = false) = b("rainbow", "Rainbow", def)
    fun green() = col("color", "Laser", 0xFF2BFF5C)
    fun red() = col("color", "Laser", 0xFFFF2A3A)
    fun cnt(label: String, lo: Int, hi: Int, def: Int) = n("count", label, lo, hi, def, TrackHint.PLAIN)
    fun Gx.bw() = max(1f, u * 0.003f * (0.5f + p("width") * 1.5f))
    fun Gx.rb() = p("rainbow") > 0.5f

    fx(
        EffectType.LASER_FAN, "Laser fan", L,
        "A flat fan of laser beams spreads from below the scene and waves open and shut.",
        listOf(bright(), cnt("Beams", 4, 40, 16), width(), rainbow(true), speed("Waves / loop", 1, 8, 2), ch("from", "From", 0, "Below", "Above")),
        draw { c, p ->
            val r = frame; val nk = i("count"); val ox = r.centerX(); val below = i("from") == 0; val oy = if (below) r.bottom else r.top; val up = if (below) 1f else -1f; val len = max(hypot(r.width(), r.height()) * 1.2f, farFrom(ox, oy))
            val spread = 0.35f + 0.55f * (0.5f + 0.5f * osc(n)); val tilt = 0.25f * osc(n, 0.25f)
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = -PIF / 2f + tilt + (f - 0.5f) * 2f * spread * 1.4f
                ltLaser(c, p, ox, oy, ox + cos(a) * len, oy + up * sin(a) * len, ltHue(rb(), col("color"), f + t), amt, bw(), add = true)
            }
            ltFlare(c, p, ox, oy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_TUNNEL, "Laser tunnel", L,
        "Laser lines rush toward you down a tunnel: frames of light grow out of the middle and fly past.",
        listOf(bright(), cnt("Frames", 3, 12, 6), width(), rainbow(true), ch("shape", "Shape", 0, "Square", "Circle", "Triangle", "Hexagon", "Star"), speed("Rushes / loop", 1, 8, 2), f("angle", "Turn", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val x = r.centerX(); val y = r.centerY(); val hw = r.width() * 0.75f; val hh = r.height() * 0.75f
            for (k in 0..7) {
                val a = TAU * k / 8f + PIF / 8f
                val e = past(x, y, x + cos(a) * hw * 1.5f, y + sin(a) * hh * 1.5f)
                    ltLaser(c, p, x, y, e.x, e.y, ltHue(rb(), col("color"), k / 8f), amt * 0.35f, bw(), add = true)
            }
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val cc = ltHue(rb(), col("color"), k.toFloat() / nk + t)
                fun ring(s: Float, a: Float, w: Float) {
                    val path = Path()
                    when (val shape = i("shape")) {
                        0 -> path.addRect(x - hw * s, y - hh * s, x + hw * s, y + hh * s, Path.Direction.CW)
                        1 -> path.addOval(x - hw * s, y - hh * s, x + hw * s, y + hh * s, Path.Direction.CW)
                        else -> {
                            // corners on the oval that the circle shape would take
                            val corners = when (shape) { 2 -> 3; 3 -> 6; else -> 10 }
                            for (j in 0 until corners) {
                                val g = TAU * j / corners - PIF / 2f
                                val rs = s * (if (shape == 4 && j % 2 == 1) 0.6f else 1.2f)
                                if (j == 0) path.moveTo(x + cos(g) * hw * rs, y + sin(g) * hh * rs) else path.lineTo(x + cos(g) * hw * rs, y + sin(g) * hh * rs)
                            }
                            path.close()
                        }
                    }
                    val turn = p("angle") * 180f
                    if (turn != 0f) path.transform(android.graphics.Matrix().apply { setRotate(turn, x, y) })
                    ltLaserPath(c, p, path, cc, a, w, add = true)
                }
                ring(q * q, amt * sm(0f, 0.15f, q), bw() * (0.5f + q))
                // seen past the frame: the same frame of light flies on until it is out of sight
                if (!frame.contains(wide())) {
                    var on = q + 1f
                    while (min(hw, hh) * on * on < farFrom(x, y)) { ring(on * on, amt, bw() * 1.5f); on += 1f }
                }
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AD7FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_SHEET, "Laser sheet", L,
        "A flat sheet of laser light from the side scans up and down through the scene, a bright line where it cuts.",
        listOf(bright(), width(), ch("from", "From", 0, "Left", "Right"), speed("Scans / loop", 1, 6, 1), f("spread", "Sheet thickness", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val y = r.centerY() + osc(n) * r.height() * 0.42f; val ox = if (i("from") == 0) r.left else r.right; val oy = r.centerY()
            val ex = if (i("from") == 0) r.right else r.left; val cc = col("color")
            val v = wide(); val far = if (i("from") == 0) v.right else v.left; val k = (far - ox) / (ex - ox)
            val path = Path(); path.moveTo(ox, oy); path.lineTo(far, oy + (y - r.height() * 0.04f * (2f * p("spread")) - oy) * k); path.lineTo(far, oy + (y + r.height() * 0.04f * (2f * p("spread")) - oy) * k); path.close()
            linGrad(p, ox, oy, ex, y, intArrayOf(withA19(cc, 0.35f * amt), withA19(cc, 0.05f * amt))); ltAdd(p); c.drawPath(path, p); p.shader = null
            ltLaser(c, p, ox, oy, far, oy + (y - oy) * k, cc, amt, bw(), add = true)
            ltLaser(c, p, v.left, y, v.right, y, cc, amt * 0.6f, bw() * 0.7f, add = true)
            ltFlare(c, p, ox, oy, bw() * 12f, cc, amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_CONE, "Laser cone", L,
        "Beams from a point above the element make a hollow cone of light around it that slowly turns.",
        listOf(bright(), cnt("Beams", 6, 40, 18), width(0.2f), rainbow(true), speed("Turns / loop", -4, 4, 1), size("Cone width", 0.5f)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val ox = cx; val oy = r.top + r.height() * 0.05f; val fy = bounds.bottom; val rx = rad * 1.6f * (0.5f + p("size"))
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t); val z = sin(a)
                ltLaser(c, p, ox, oy, cx + cos(a) * rx, fy + z * rx * 0.25f, ltHue(rb(), col("color"), f), amt * (0.55f + 0.45f * z), bw(), add = true)
            }
            ltFlare(c, p, ox, oy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_WAVES, "Laser waves", L,
        "Wavy laser lines ripple sideways across the scene, their waves rising and falling.",
        listOf(bright(), cnt("Lines", 1, 10, 4), width(), rainbow(true), f("height", "Wave height", 0f, 1f, 0.4f, TrackHint.HEIGHT), speed("Waves / loop", -6, 6, 2), f("waves", "Waves across", 0.5f, 6f, 2f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val amp = r.height() * 0.08f * (0.3f + p("height") * 1.7f)
            for (k in 0 until nk) {
                val y0 = r.top + r.height() * (k + 1f) / (nk + 1); val path = Path(); val steps = 64
                val s0 = floor((v.left - r.left) / r.width() * steps).toInt(); val s1 = ceil((v.right - r.left) / r.width() * steps).toInt()
                val a = amp * (0.6f + 0.4f * osc(1, k * 0.3f))
                for (s in s0..s1) {
                    val f = s.toFloat() / steps; val x = r.left + r.width() * f; val y = y0 + sin(TAU * (f * p("waves") - sp * t + k * 0.2f)) * a
                    if (s == s0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), k.toFloat() / nk + t), amt, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_SPIRAL, "Laser spiral", L,
        "Curved laser arms spiral out from behind the element and spin like a pinwheel.",
        listOf(bright(), cnt("Arms", 2, 12, 5), width(), rainbow(true), f("twist", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Turns / loop", -4, 4, 1), f("hole", "Hole size", 0f, 1f, 0.3f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val far = hypot(r.width(), r.height()) * 0.6f; val tw = 0.5f + p("twist") * 3f
            // seen past the frame: the arms wind on until they are out of sight
            val last = if (r.contains(wide())) 48 else max(48, ceil((farFrom(cx, cy) - rad * 0.3f) / far * 48f).toInt())
            for (k in 0 until nk) {
                val path = Path(); val a0 = TAU * (k.toFloat() / nk + sp * t)
                for (s in 0..last) {
                    val f = s / 48f; val d = rad * p("hole") + far * f; val a = a0 + tw * f * PIF
                    val x = cx + cos(a) * d; val y = cy + sin(a) * d
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), k.toFloat() / nk), amt, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3A7BFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_STARBURST, "Laser starburst", L,
        "Laser beams shoot out from behind the element in every direction, turning and flickering.",
        listOf(bright(), cnt("Beams", 4, 48, 16), width(0.2f), rainbow(true), speed("Turns / loop", -4, 4, 1), f("hole", "Hole size", 0f, 1f, 0.4f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val far = max(hypot(r.width(), r.height()), farFrom(cx, cy))
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t); val fl = 0.6f + 0.4f * osc(n * 3, hash(k, 1))
                ltLaser(c, p, cx + cos(a) * rad * p("hole"), cy + sin(a) * rad * p("hole"), cx + cos(a) * far, cy + sin(a) * far, ltHue(rb(), col("color"), f), amt * fl, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF4AA0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_CROSSFIRE, "Laser crossfire", L,
        "Beams from both sides of the scene cross in X shapes and sweep up and down, red against green.",
        listOf(bright(), cnt("Beams / side", 1, 8, 3), width(), speed("Sweeps / loop", 1, 6, 1), f("sweep", "Sweep", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val nk = i("count")
            for (side in 0..1) for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val ox = if (side == 0) r.left else r.right; val ex = if (side == 0) r.right else r.left
                val oy = r.top + r.height() * (0.2f + 0.6f * f); val ey = r.top + r.height() * (0.5f + 0.45f * osc(n, f + side * 0.5f) * (2f * p("sweep")))
                val e = past(ox, oy, ex, ey)
                ltLaser(c, p, ox, oy, e.x, e.y, if (side == 0) col("a") else col("b"), amt, bw(), add = true)
                ltFlare(c, p, ox, oy, bw() * 9f, if (side == 0) col("a") else col("b"), amt, add = true)
            }
            true
        },
        colors = listOf(col("a", "Left", 0xFFFF2A3A), col("b", "Right", 0xFF2BFF5C)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_HEIST, "Heist lasers", L,
        "Red security beams criss-cross the scene and slowly move, glinting in the dusty air. Don't touch them!",
        listOf(bright(), cnt("Beams", 2, 12, 6), width(0.2f), n("dust", "Dust", 0, 80, 30, TrackHint.PLAIN), speed("Moves / loop", 1, 4, 1), seed(), f("move", "Beam travel", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val cc = col("color")
            for (k in 0 until nk) {
                val y0 = r.top + r.height() * (0.15f + 0.7f * hash(k, 1)) + osc(n, hash(k, 2)) * r.height() * 0.08f * (2f * p("move"))
                val y1 = r.top + r.height() * (0.15f + 0.7f * hash(k, 3)) + osc(n, hash(k, 4)) * r.height() * 0.08f * (2f * p("move"))
                val slope = (y1 - y0) / r.width(); val yl = y0 + slope * (v.left - r.left); val yr = y1 + slope * (v.right - r.right)
                ltLaser(c, p, v.left, yl, v.right, yr, cc, amt * 0.9f, bw(), add = true)
                ltFlare(c, p, v.left + bw() * 3f, yl, bw() * 6f, cc, amt, add = true); ltFlare(c, p, v.right - bw() * 3f, yr, bw() * 6f, cc, amt, add = true)
            }
            for (k in 0 until i("dust")) {
                // the dust hangs everywhere: more of it around the frame where that is seen
                for (gx in repeats(v.left, v.right, r.left, r.right, r.width())) for (gy in repeats(v.top, v.bottom, r.top, r.bottom, r.height())) {
                    val g = gx * 31 + gy
                    val x = r.left + r.width() * (gx + fr(hash(k, 5, g) + n * t)); val y = r.top + r.height() * (gy + hash(k, 6, g))
                    fill(p, withA19(cc, amt * 0.6f * max(0f, osc(n * 2, hash(k, 7, g))))); ltAdd(p); c.drawCircle(x, y, max(0.7f, u * 0.002f), p)
                }
            }
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_SCISSORS, "Laser scissors", L,
        "Two long beams from the bottom corners cross over the element and open and close like scissors.",
        listOf(bright(), width(0.4f), rainbow(false), speed("Snips / loop", 1, 8, 2), ch("from", "From", 0, "The bottom", "The top")),
        draw { c, p ->
            val r = frame; val open = 0.5f + 0.5f * osc(n); val below = i("from") == 0; val oy = if (below) r.bottom else r.top
            val ty = if (below) r.top + r.height() * (0.05f + 0.35f * open) else r.bottom - r.height() * (0.05f + 0.35f * open)
            for (k in 0..1) {
                val ox = if (k == 0) r.left else r.right; val tx = if (k == 0) r.right else r.left
                val e = past(ox, oy, tx, ty)
                ltLaser(c, p, ox, oy, e.x, e.y, ltHue(rb(), col("color"), k * 0.5f + t), amt, bw(), add = true)
                ltFlare(c, p, ox, oy, bw() * 12f, col("color"), amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF00E5FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_BODY_SCAN, "Laser body scan", L,
        "A laser line scans down over the element and leaves a glowing grid on it that fades away.",
        listOf(bright(), size("Grid size", 0.3f), width(0.2f), speed("Scans / loop", 1, 4, 1), lineW(), lineSoft(), ch("dir", "Scans", 0, "Down", "Up")),
        draw { c, p ->
            val q = fr(n * t); val b = bounds; val down = i("dir") == 0; val y = if (down) b.top - b.height() * 0.1f + q * b.height() * 1.2f else b.bottom + b.height() * 0.1f - q * b.height() * 1.2f; val cc = col("color")
            val step = max(3f, rad * (0.08f + p("size") * 0.25f)); val sw = max(0.6f, bw() * 0.5f)
            var gy = b.top
            while (gy < b.bottom) {
                val age = (if (down) y - gy else gy - y) / b.height(); if (age > 0f) { stroke(p, withA19(cc, amt * 0.6f * exp(-age * 3f)), sw); ltAdd(p); c.drawLine(b.left, gy, b.right, gy, p) }
                gy += step
            }
            var gx = b.left
            while (gx < b.right) {
                stroke(p, withA19(cc, amt * 0.35f), sw); ltAdd(p); if (down) c.drawLine(gx, b.top, gx, kotlin.math.min(y, b.bottom), p) else c.drawLine(gx, max(y, b.top), gx, b.bottom, p); gx += step
            }
            ltLaser(c, p, b.left - rad * 0.3f, y, b.right + rad * 0.3f, y, cc, amt, bw(), add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = true,
    )
    fx(
        EffectType.LASER_SIGHT, "Laser sight", L,
        "A red laser sight beam from off the edge puts a jittery dot right on the element.",
        listOf(bright(), width(0.15f), ch("from", "From", 0, "Top left", "Top right", "Left", "Right"), speed("Jitter", 1, 8, 3), size("Dot size", 0.5f)),
        draw { c, p ->
            val r = scr(); val from = i("from")
            val ox = if (from == 0 || from == 2) r.left else r.right; val oy = if (from <= 1) r.top else cy
            val dx = cx + (osc(n * 3, 0.1f) * 0.15f + osc(n * 7, 0.4f) * 0.05f) * rad; val dy = cy + (osc(n * 4, 0.7f) * 0.12f + osc(n * 9, 0.2f) * 0.05f) * rad
            ltLaser(c, p, ox, oy, dx, dy, col("color"), amt * 0.75f, bw(), add = true)
            ltFlare(c, p, dx, dy, rad * 0.12f * (0.5f + p("size")), col("color"), amt, add = true); true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_SIGHTS, "Many laser sights", L,
        "Laser dots from all around wander over the element, then all lock onto the same spot.",
        listOf(bright(), cnt("Sights", 2, 12, 5), width(0.15f), speed("Locks / loop", 1, 4, 1), seed(), size("Dot size", 0.5f)),
        draw { c, p ->
            val r = frame; val nk = i("count"); val q = fr(n * t); val lock = sm(0.4f, 0.55f, q) * (1f - sm(0.85f, 0.97f, q))
            for (k in 0 until nk) {
                val a = TAU * hash(k, 1); val far = max(hypot(r.width(), r.height()) * 0.6f, if (r.contains(wide())) 0f else farFrom(cx, cy))
                val ox = cx + cos(a) * far; val oy = cy + sin(a) * far
                val wx = cx + sin(TAU * (q * 2f + hash(k, 2))) * rad * 0.9f; val wy = cy + sin(TAU * (q * 3f + hash(k, 3))) * rad * 0.8f
                val dx = lerp(wx, cx, lock); val dy = lerp(wy, cy - rad * 0.2f, lock)
                ltLaser(c, p, ox, oy, dx, dy, col("color"), amt * 0.65f, bw(), add = true)
                ltFlare(c, p, dx, dy, rad * 0.1f * (0.5f + p("size")), col("color"), amt, add = true)
            }
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_RAIN, "Laser rain", L,
        "Short laser streaks rain down across the scene in bright colors.",
        listOf(bright(), cnt("Streaks", 6, 80, 30), width(0.2f), rainbow(true), ang("turn", "Angle", 0f), f("angle", "Slant", -1f, 1f, 0.2f, TrackHint.ANGLE), speed("Falls / loop", 1, 6, 2), seed(), f("length", "Streak length", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val turn = p("turn"); val f = frame; val len = f.height() * 0.12f * (2f * p("length")); val sl = p("angle") * 0.5f
            var r = f; var v = wide(); var nk = i("count")
            val saved = c.save()
            if (turn != 0f) {
                // turned about the frame's middle: a shower as big as the frame is at any angle, as dense as the upright one
                val mx = f.centerX(); val my = f.centerY()
                fun square(half: Float) = RectF(mx - half, my - half, mx + half, my + half)
                val all = square(hypot(max(mx - v.left, v.right - mx), max(my - v.top, v.bottom - my)))
                r = square(hypot(f.width(), f.height()) / 2f)
                v = all
                nk = ceil(nk * r.width() * r.height() / (f.width() * f.height())).toInt()
                c.rotate(turn, mx, my)
            }
            val fall = r.height() + len * 2f
            // it rains all around: the frame's shower repeats where more is seen, each time with other streaks
            val lean = if (turn == 0f && r.contains(v)) 0 else 1
            val across = repeats(v.left, v.right, r.left, r.right, r.width())
            for (gx in across.first - lean..across.last + lean) for (gy in repeats(v.top, v.bottom, r.top, r.bottom, fall)) for (k in 0 until nk) {
                val g = gx * 31 + gy
                val q = fr(hash(k, 1, g) + n * t); val x0 = r.left + r.width() * hash(k, 2, g) - sl * r.height() * 0.5f
                val y = r.top - len + fall * q; val x = x0 + sl * (y - r.top) + gx * r.width(); val yy = y + gy * fall
                if (turn != 0f && (x < v.left - len || x > v.right + len)) continue
                ltLaser(c, p, x, yy, x - sl * len, yy - len, ltHue(rb(), col("color"), hash(k, 3, g)), amt, bw(), add = true)
            }
            c.restoreToCount(saved)
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AD7FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_RINGS, "Laser rings", L,
        "Rings of laser light spread out over the floor from the element's feet and fade.",
        listOf(bright(), cnt("Rings", 1, 8, 4), width(0.3f), rainbow(true), speed("Waves / loop", 1, 6, 1), f("tilt", "Tilt", 0.05f, 1f, 0.28f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val fy = bounds.bottom
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val rx = rad * (0.3f + 2.4f * q)
                val path = Path(); path.addOval(cx - rx, fy - rx * p("tilt"), cx + rx, fy + rx * p("tilt"), Path.Direction.CW)
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), k.toFloat() / nk + t), amt * (1f - q) * sm(0f, 0.08f, q), bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AFFD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_CAGE, "Laser cage", L,
        "Upright laser bars stand in a ring around the element like a cage of light, slowly turning.",
        listOf(bright(), cnt("Bars", 4, 24, 12), width(0.25f), rainbow(false), speed("Turns / loop", -4, 4, 1), size("Cage width", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val rx = rad * 1.3f * (0.5f + p("size")); val ry = rx * 0.25f; val top = bounds.top - rad * 0.3f; val bot = bounds.bottom; val cc = col("color")
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t); val x = cx + cos(a) * rx; val z = sin(a)
                ltLaser(c, p, x, top + z * ry, x, bot + z * ry, ltHue(rb(), cc, f), amt * (0.45f + 0.55f * z.coerceAtLeast(-0.6f)), bw(), add = true)
            }
            for (y in floatArrayOf(top, bot)) {
                val path = Path(); path.addOval(cx - rx, y - ry, cx + rx, y + ry, Path.Direction.CW)
                ltLaserPath(c, p, path, cc, amt * 0.8f, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF00E5FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_PYRAMID, "Laser pyramid", L,
        "A pyramid drawn in laser lines turns around the element, its tip high above.",
        listOf(bright(), size("Size", 0.5f), width(0.3f), rainbow(false), speed("Turns / loop", -4, 4, 1), n("sides", "Sides", 3, 8, 4, TrackHint.PLAIN)),
        draw { c, p ->
            val rx = rad * (1.1f + p("size") * 1.2f); val ry = rx * 0.3f; val fy = bounds.bottom; val apx = cx; val apy = bounds.top - rad * (0.4f + p("size"))
            val ns = i("sides"); val xs = FloatArray(ns); val ys = FloatArray(ns); val zs = FloatArray(ns)
            for (k in 0 until ns) { val a = TAU * (k / ns.toFloat() + sp * t); xs[k] = cx + cos(a) * rx; ys[k] = fy + sin(a) * ry; zs[k] = sin(a) }
            for (k in 0 until ns) {
                val j = (k + 1) % ns; val cc = ltHue(rb(), col("color"), k / ns.toFloat() + t)
                ltLaser(c, p, xs[k], ys[k], xs[j], ys[j], cc, amt * (0.6f + 0.2f * (zs[k] + zs[j])), bw(), add = true)
                ltLaser(c, p, xs[k], ys[k], apx, apy, cc, amt * (0.6f + 0.35f * zs[k]), bw(), add = true)
            }
            ltFlare(c, p, apx, apy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(col("color", "Laser", 0xFFFFC23A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_HARP, "Laser harp", L,
        "Upright beams fan up from the floor like the strings of a harp; each flashes when it's plucked.",
        listOf(bright(), cnt("Strings", 4, 16, 8), width(0.3f), rainbow(true), speed("Plucks / loop", 1, 8, 2), seed(), f("wobble", "String wobble", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val oy = r.bottom
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val ox = r.centerX() + (f - 0.5f) * r.width() * 0.25f; val tx = r.left + r.width() * f
                val pluck = exp(-fr(n * t - hash(k, 1)) * 8f); val wob = sin(TAU * 12f * fr(n * t - hash(k, 1))) * pluck * r.width() * 0.01f * (2f * p("wobble"))
                val path = Path(); path.moveTo(ox, oy); path.quadTo((ox + tx) / 2f + wob, r.centerY(), tx, r.top)
                // seen above the frame: the string goes on up the way it left
                if (v.top < r.top) path.lineTo(tx + (tx - (ox + tx) / 2f - wob) * 2f * (r.top - v.top) / r.height(), v.top)
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), f), amt * (0.5f + 0.5f * pluck), bw() * (1f + pluck), add = true)
            }
            true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_BOUNCE, "Laser bounce", L,
        "A beam zigzags across the scene between invisible mirrors, sparking where it bounces.",
        listOf(bright(), cnt("Bounces", 1, 12, 5), width(0.35f), rainbow(false), speed("Shifts / loop", 1, 6, 1), f("margin", "Edge margin", 0f, 0.45f, 0.08f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val path = Path(); val cc = col("color")
            val pts = ArrayList<Pair<Float, Float>>()
            // the zigzag goes on between its mirrors as far as is seen
            val gap = r.width() / (nk + 1)
            for (k in -ceil((r.left - v.left) / gap).toInt()..nk + 1 + ceil((v.right - r.right) / gap).toInt()) {
                val f = k.toFloat() / (nk + 1); val x = r.left + r.width() * f + osc(n, f) * r.width() * 0.03f
                val y = if (k and 1 == 0) r.top + r.height() * (p("margin") + 0.06f * osc(n, f + 0.3f)) else r.bottom - r.height() * (p("margin") + 0.06f * osc(n, f))
                pts += x to y
            }
            pts.forEachIndexed { k, (x, y) -> if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            ltLaserPath(c, p, path, ltHue(rb(), cc, t), amt, bw(), add = true)
            for ((k, pt) in pts.withIndex()) if (k > 0) ltFlare(c, p, pt.first, pt.second, bw() * 10f * (0.7f + 0.3f * osc(n * 4, k * 0.2f)), cc, amt, add = true)
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_FIGURE, "Laser figure", L,
        "A laser projector draws a looping figure in the air, its shape slowly rolling like an oscilloscope.",
        listOf(bright(), size("Size", 0.6f), width(0.3f), ch("shape", "Figure", 1, "Circle", "Figure eight", "Knot", "Flower", "Heart", "Star"), rainbow(false), speed("Rolls / loop", 1, 4, 1), f("angle", "Turn", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val r = frame; val sx = r.width() * 0.22f * (0.4f + p("size")); val sy = r.height() * 0.22f * (0.4f + p("size"))
            val (fa, fb) = when (i("shape")) { 0 -> 1 to 1; 1 -> 1 to 2; 2 -> 3 to 2; else -> 5 to 4 }
            val ph = TAU * n * t; val path = Path()
            val shape = i("shape")
            for (s in 0..240) {
                val q = TAU * s / 240f
                var x = r.centerX() + sin(fa * q + ph) * sx; var y = r.centerY() + sin(fb * q + (if (fa == fb) PIF / 2f else 0f)) * sy
                if (shape == 4) {
                    // a heart and a star turn around their upright axis
                    val u3 = sin(q)
                    x = r.centerX() + u3 * u3 * u3 * cos(ph) * sx * 1.1f
                    y = r.centerY() - (13f * cos(q) - 5f * cos(2f * q) - 2f * cos(3f * q) - cos(4f * q)) / 15f * sy
                } else if (shape == 5) {
                    val k = s / 24; val part = s / 24f - k
                    fun tip(j: Int, across: Boolean): Float {
                        val g = TAU * j / 10f - PIF / 2f; val len = if (j % 2 == 0) 1.15f else 0.5f
                        return if (across) cos(g) * len else sin(g) * len
                    }
                    x = r.centerX() + lerp(tip(k, true), tip(k + 1, true), part) * cos(ph) * sx
                    y = r.centerY() + lerp(tip(k, false), tip(k + 1, false), part) * sy
                }
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (p("angle") != 0f) path.transform(android.graphics.Matrix().apply { setRotate(p("angle") * 180f, r.centerX(), r.centerY()) })
            ltLaserPath(c, p, path, ltHue(rb(), col("color"), t), amt, bw(), add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_HALO, "Laser halo", L,
        "Two rings of laser dashes circle the element, spinning in opposite directions.",
        listOf(bright(), size("Ring size", 0.4f), cnt("Dashes", 3, 24, 10), width(0.3f), rainbow(false), speed("Turns / loop", -4, 4, 1), f("tilt", "Tilt", 0f, 1f, 0f, TrackHint.ANGLE), f("dash", "Dash length", 0.1f, 1f, 0.55f, TrackHint.WIDTH)),
        draw { c, p ->
            val nk = i("count"); val r0 = rad * (1.1f + p("size") * 0.9f)
            for (ring in 0..1) {
                val rr = r0 * (1f + 0.18f * ring); val dir = if (ring == 0) 1f else -1f
                for (k in 0 until nk) {
                    val a0 = TAU * (k.toFloat() / nk + dir * sp * t); val sweep = TAU / nk * p("dash")
                    val path = Path(); val ry = rr * (1f - 0.85f * p("tilt"))
                    path.addArc(cx - rr, cy - ry, cx + rr, cy + ry, Math.toDegrees(a0.toDouble()).toFloat(), Math.toDegrees(sweep.toDouble()).toFloat())
                    ltLaserPath(c, p, path, ltHue(rb(), if (ring == 0) col("a") else col("b"), k.toFloat() / nk), amt, bw(), add = true)
                }
            }
            true
        },
        colors = listOf(col("a", "Inner", 0xFF00E5FF), col("b", "Outer", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_BLAST, "Laser blast", L,
        "The element charges up a glowing ball of energy and fires a huge laser blast, then cools down.",
        listOf(bright(), width(0.6f), ch("dir", "Fires", 1, "Left", "Right", "Up", "Down"), speed("Blasts / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val dir = i("dir"); val cc = col("color")
            val ox = when (dir) { 0 -> bounds.left + rad * 0.2f; 1 -> bounds.right - rad * 0.2f; else -> cx }
            val oy = when (dir) { 2 -> bounds.top + rad * 0.2f; 3 -> bounds.bottom - rad * 0.2f; else -> cy }
            val ex = when (dir) { 0 -> r.left - rad; 1 -> r.right + rad; else -> cx }
            val ey = when (dir) { 2 -> r.top - rad; 3 -> r.bottom + rad; else -> cy }
            val charge = sm(0f, 0.35f, q) * (1f - sm(0.38f, 0.42f, q)); val fire = sm(0.38f, 0.42f, q) * (1f - sm(0.65f, 0.8f, q))
            val fl = 0.85f + 0.15f * osc(n * 30)
            ltFlare(c, p, ox, oy, rad * (0.2f + 0.5f * charge + 0.4f * fire), cc, amt * max(charge, fire), add = true)
            if (fire > 0f) {
                val w = rad * 0.08f * (1f + p("width") * 3f) * fire * fl
                ltLaser(c, p, ox, oy, ex, ey, cc, amt * fire, w, add = true)
                ltLaser(c, p, ox, oy, ex, ey, -1, amt * fire, w * 0.35f, add = true)
            }
            true
        },
        colors = listOf(col("color", "Blast", 0xFF3AD7FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_CUTTER, "Laser cutter", L,
        "A cutting laser from above burns a bright line across the element, throwing sparks.",
        listOf(bright(), width(0.3f), n("sparks", "Sparks", 0, 40, 16, TrackHint.PLAIN), speed("Cuts / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("height", "Cut height", 0f, 1f, 0.45f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val b = bounds; val y = b.top + b.height() * p("height")
            val xq = 0.5f - 0.5f * cos(TAU * q); val x = lerp(b.left + b.width() * 0.1f, b.right - b.width() * 0.1f, xq); val cc = col("color")
            stroke(p, withA19(0xFFFFB040.toInt(), amt * 0.8f), max(1f, bw() * 0.8f)); ltAdd(p)
            c.drawLine(b.left + b.width() * 0.1f, y, x, y, p)
            ltLaser(c, p, x, r.top, x, y, cc, amt, bw(), add = true)
            ltFlare(c, p, x, y, rad * 0.18f, 0xFFFFC040.toInt(), amt, add = true)
            for (k in 0 until i("sparks")) {
                val sq = fr(hash(k, 1) + n * t * 6); val a = -PIF * (0.15f + 0.7f * hash(k, 2)); val d = rad * 0.8f * sq * (0.5f + hash(k, 3))
                val sx = x + cos(a) * d; val sy = y + sin(a) * d + sq * sq * rad * 0.9f
                stroke(p, withA19(0xFFFFD27A.toInt(), amt * (1f - sq)), max(0.8f, u * 0.002f)); ltAdd(p)
                c.drawLine(sx, sy, sx - cos(a) * rad * 0.05f, sy - sin(a) * rad * 0.05f, p)
            }
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_FLOOR, "Laser floor", L,
        "A perspective grid of laser lines stretches to the horizon and rolls toward you.",
        listOf(bright(), cnt("Lines", 4, 20, 10), width(0.2f), f("horizon", "Horizon", 0f, 1f, 0.55f, TrackHint.HEIGHT).down(), speed("Rolls / loop", 1, 8, 2), ch("place", "Grid", 0, "Floor", "Floor and ceiling")),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val hy = r.top + r.height() * p("horizon"); val cc = col("color"); val hx = r.centerX()
            for (k in -nk..nk) {
                val bx = hx + k * r.width() / nk * 1.2f
                val tx = hx + k * r.width() * 0.02f
                val on = if (v.bottom > r.bottom && r.bottom - hy > 1f) (v.bottom - hy) / (r.bottom - hy) else 1f
                ltLaser(c, p, tx, hy, tx + (bx - tx) * on, hy + (r.bottom - hy) * on, cc, amt * 0.7f, bw(), add = true)
            }
            for (k in 0 until nk) {
                var z = fr(k.toFloat() / nk + n * t)
                do {
                    val y = hy + (r.bottom - hy) * z * z; val near = min(z, 1f)
                    ltLaser(c, p, v.left, y, v.right, y, cc, amt * (0.2f + 0.8f * near), bw() * (0.5f + near), add = true)
                    z += 1f
                    // seen below the frame: the line rolls on past it
                } while (v.bottom > r.bottom && r.bottom - hy > 1f && hy + (r.bottom - hy) * z * z < v.bottom)
            }
            if (i("place") == 1) {
                // the same grid again, mirrored above the horizon
                for (k in -nk..nk) ltLaser(c, p, hx + k * r.width() * 0.02f, hy, hx + k * r.width() / nk * 1.2f, hy - (r.bottom - hy), cc, amt * 0.7f, bw(), add = true)
                for (k in 0 until nk) {
                    val z = fr(k.toFloat() / nk + n * t); val y = hy - (r.bottom - hy) * z * z
                    ltLaser(c, p, v.left, y, v.right, y, cc, amt * (0.2f + 0.8f * z), bw() * (0.5f + z), add = true)
                }
            }
            ltLaser(c, p, v.left, hy, v.right, hy, cc, amt, bw() * 1.5f, add = true); true
        },
        colors = listOf(col("color", "Laser", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_STARS, "Laser stars", L,
        "A laser star projector fills the scene with tiny bright dots that slowly turn and twinkle.",
        listOf(bright(), cnt("Dots", 20, 300, 120), rainbow(false), speed("Turns / loop", -3, 3, 1), seed(), size("Dot size", 0.5f)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val far = hypot(r.width(), r.height()) * 0.6f
            for (k in 0 until nk) {
                val a = TAU * (hash(k, 1) + sp * t); val d = far * kotlin.math.sqrt(hash(k, 2))
                val x = r.centerX() + cos(a) * d; val y = r.centerY() + sin(a) * d * 0.7f
                if (x < r.left || x > r.right || y < r.top || y > r.bottom) continue
                val tw = 0.4f + 0.6f * abs(osc(2, hash(k, 3)))
                ltFlare(c, p, x, y, u * 0.014f * (0.6f + hash(k, 4)) * (0.5f + p("size")), ltHue(rb(), if (hash(k, 5) < 0.6f) col("color") else col("b"), hash(k, 6)), amt * tw, add = true)
            }
            true
        },
        colors = listOf(green(), col("b", "Second", 0xFFFF2A3A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_LIQUID_SKY, "Liquid sky", L,
        "A rippling ceiling of laser light hangs over the scene in the haze, like a sheet of water seen from below.",
        listOf(bright(0.7f), cnt("Layers", 4, 24, 12), width(0.2f), f("height", "Ceiling height", 0f, 1f, 0.35f, TrackHint.HEIGHT).down(), speed("Ripples / loop", 1, 6, 1), f("waves", "Waves across", 0.5f, 8f, 3f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val base = r.top + r.height() * p("height"); val cc = col("color")
            val deep = base - r.top
            // seen above the frame: the ceiling goes on upward, every other band of it mirrored
            val bands = if (deep > 1f && v.top < r.top) ceil((r.top - v.top) / deep).toInt() else 0
            for (m in 0..bands) {
                val flip = m % 2 == 1
                fun up(y: Float) = if (flip) 2f * r.top - y - (m - 1) * deep else y - m * deep
                linGrad(p, 0f, up(r.top), 0f, up(base), intArrayOf(withA19(cc, 0.05f * amt), withA19(cc, 0.25f * amt))); ltAdd(p)
                c.drawRect(v.left, min(up(r.top), up(base)), v.right, max(up(r.top), up(base)), p); p.shader = null
                for (k in 0 until nk) {
                    val z = (k + 1f) / nk; val y0 = lerp(r.top, base, z * z); val path = Path()
                    val s0 = floor((v.left - r.left) / r.width() * 40f).toInt()
                    for (s in s0..ceil((v.right - r.left) / r.width() * 40f).toInt()) {
                        val f = s / 40f; val x = r.left + r.width() * f; val y = up(y0 + sin(TAU * (f * p("waves") + z * 2f - n * t)) * r.height() * 0.015f * z)
                        if (s == s0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    ltLaserPath(c, p, path, cc, amt * (0.3f + 0.7f * z), bw() * (0.5f + z), add = true)
                }
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF2A8BFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_STROBE, "Strobe beams", L,
        "Laser beams flash on at random angles for a split second each, to the beat.",
        listOf(bright(), cnt("Beams / flash", 1, 12, 4), width(0.3f), rainbow(true), speed("Flashes / loop", 2, 32, 12), seed(), ch("from", "From", 0, "Below", "Above")),
        draw { c, p ->
            val r = frame; val v = wide(); val nk = i("count"); val pos = fr(t) * n; val st = floor(pos).toInt(); val q = pos - st
            val on = 1f - sm(0.35f, 0.7f, q); val len = hypot(r.width(), r.height())
            for (k in 0 until nk) {
                val ox = r.left + r.width() * hash(st, k, 1); val a = -PIF * (0.15f + 0.7f * hash(st, k, 2))
                val below = i("from") == 0; val oy = if (below) r.bottom else r.top; val up = if (below) 1f else -1f
                // seen past that edge: the beam comes in from out there
                val back = max(0f, if (below) v.bottom - r.bottom else r.top - v.top) / -sin(a); val e = past(ox, oy, ox + cos(a) * len, oy + up * sin(a) * len)
                ltLaser(c, p, ox - cos(a) * back, oy - up * sin(a) * back, e.x, e.y, ltHue(rb(), col("color"), hash(st, k, 3)), amt * on, bw(), add = true)
            }
            true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_WEB, "Laser web", L,
        "Points of light float around the element, joined by laser lines into a shifting web.",
        listOf(bright(), cnt("Points", 4, 16, 9), width(0.15f), rainbow(false), speed("Drifts / loop", 1, 4, 1), seed(), size("Web size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val xs = FloatArray(nk); val ys = FloatArray(nk)
            for (k in 0 until nk) {
                val a = TAU * (k.toFloat() / nk + 0.08f * osc(n, hash(k, 1))); val d = rad * (1.3f + 0.4f * osc(n, hash(k, 2))) * (0.5f + p("size"))
                xs[k] = cx + cos(a) * d; ys[k] = cy + sin(a) * d * 0.85f
            }
            for (k in 0 until nk) for (j in intArrayOf(1, 2, nk / 2)) {
                val o = (k + j) % nk; if (o == k) continue
                ltLaser(c, p, xs[k], ys[k], xs[o], ys[o], ltHue(rb(), col("color"), k.toFloat() / nk), amt * (if (j == 1) 0.8f else 0.4f), bw(), add = true)
            }
            for (k in 0 until nk) ltFlare(c, p, xs[k], ys[k], bw() * 8f, col("color"), amt, add = true)
            true
        },
        colors = listOf(col("color", "Laser", 0xFF00E5FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_CROWN, "Laser crown", L,
        "Beams shoot straight up from the top of the element like a crown, fanning and pulsing.",
        listOf(bright(), cnt("Beams", 3, 15, 7), width(0.35f), rainbow(true), speed("Pulses / loop", 1, 8, 2), f("fan", "Fan", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val nk = i("count"); val top = anchorAt(0.5f, 0.05f); val len = top.y - wide().top + rad
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = -PIF / 2f + (f - 0.5f) * 1.1f * (2f * p("fan")) * (0.85f + 0.15f * osc(n))
                val ox = top.x + (f - 0.5f) * bounds.width() * 0.6f; val pulse = 0.55f + 0.45f * osc(n * 2, f)
                ltLaser(c, p, ox, top.y, ox + cos(a) * len, top.y + sin(a) * len, ltHue(rb(), col("color"), f + t), amt * pulse, bw(), add = true)
                ltFlare(c, p, ox, top.y, bw() * 8f, col("color"), amt * pulse, add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFFC23A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LASER_TRACER, "Laser tracer", L,
        "A bright laser point races around the element, drawing a glowing trail that fades behind it.",
        listOf(bright(), size("Path size", 0.4f), width(0.4f), rainbow(false), ch("shape", "Path", 0, "Circle", "Square", "Infinity", "Heart", "Triangle"), speed("Laps / loop", -4, 4, 1), f("trail", "Trail length", 0.05f, 1f, 0.35f, TrackHint.WIDTH)),
        draw { c, p ->
            val rr = rad * (1.1f + p("size") * 0.9f); val shape = i("shape"); val trail = p("trail"); val segs = max(40, (trail * 114f).toInt())
            fun at(q: Float): Pair<Float, Float> {
                val a = TAU * q
                return when (shape) {
                    0 -> (cx + cos(a) * rr) to (cy + sin(a) * rr)
                    1 -> { val sq = 1f / max(abs(cos(a)), abs(sin(a))); (cx + cos(a) * sq * rr * 0.85f) to (cy + sin(a) * sq * rr * 0.85f) }
                    3 -> {
                        val u3 = sin(a)
                        (cx + u3 * u3 * u3 * rr * 1.1f) to (cy - (13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)) / 14f * rr)
                    }
                    4 -> {
                        val side = fr(q) * 3f; val k = side.toInt().coerceIn(0, 2); val part = side - k
                        fun corner(j: Int) = TAU * j / 3f - PIF / 2f
                        (cx + lerp(cos(corner(k)), cos(corner(k + 1)), part) * rr * 1.25f) to (cy + lerp(sin(corner(k)), sin(corner(k + 1)), part) * rr * 1.25f)
                    }
                    else -> (cx + sin(a) * rr * 1.2f) to (cy + sin(2f * a) * rr * 0.45f)
                }
            }
            val head = fr(sp * t); val dir = if (sp < 0) -1f else 1f
            val drawn = ownTrail(c, segs, bw() * 3.5f, fade(ltHue(rb(), col("color"), head), cl(amt)), 0.4f) { f, o -> val (x0, y0) = at(head - dir * trail * f); o.set(x0, y0) }
            if (!drawn) for (s in 0 until segs) {
                val f0 = s.toFloat() / segs; val f1 = (s + 1f) / segs
                val (x0, y0) = at(head - dir * trail * f0); val (x1, y1) = at(head - dir * trail * f1)
                ltLaser(c, p, x0, y0, x1, y1, ltHue(rb(), col("color"), head - f0 * trail), amt * (1f - f0), bw() * (1f - 0.6f * f0), add = true)
            }
            val (hx, hy) = at(head); ltFlare(c, p, hx, hy, bw() * 12f, col("color"), amt, add = true); true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
}
