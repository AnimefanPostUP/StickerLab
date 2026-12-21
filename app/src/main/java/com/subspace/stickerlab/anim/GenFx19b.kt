package com.subspace.stickerlab.anim

import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * The nineteenth set, part two: 30 laser effects. Beams add up where they cross ([ltLaser] with
 * add), and the effect adds onto the scene (blend ADD) unless noted. Motion makes whole turns per loop.
 */
internal fun GenReg.laserFx() {
    val L = ModGroup.LIGHT
    fun bright(def: Float = 0.85f) = amount("Brightness", def)
    fun width(def: Float = 0.3f) = f("width", "Beam width", 0f, 1f, def, TrackHint.WIDTH)
    fun rainbow(def: Boolean = false) = b("rainbow", "Rainbow", def)
    fun green() = col("color", "Laser", 0xFF2BFF5C)
    fun red() = col("color", "Laser", 0xFFFF2A3A)
    fun cnt(label: String, lo: Int, hi: Int, def: Int) = n("count", label, lo, hi, def, TrackHint.PLAIN)
    fun Gx.bw() = max(1f, u * 0.003f * (0.5f + p("width") * 1.5f))
    fun Gx.rb() = p("rainbow") > 0.5f

    fx(
        ModType.LASER_FAN, "Laser fan", L,
        "A flat fan of laser beams spreads from below the scene and waves open and shut.",
        listOf(bright(), cnt("Beams", 4, 40, 16), width(), rainbow(true), speed("Waves / loop", 1, 8, 2)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val ox = r.centerX(); val oy = r.bottom; val len = hypot(r.width(), r.height()) * 1.2f
            val spread = 0.35f + 0.55f * (0.5f + 0.5f * osc(n)); val tilt = 0.25f * osc(n, 0.25f)
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = -PIF / 2f + tilt + (f - 0.5f) * 2f * spread * 1.4f
                ltLaser(c, p, ox, oy, ox + cos(a) * len, oy + sin(a) * len, ltHue(rb(), col("color"), f + t), amt, bw(), add = true)
            }
            ltFlare(c, p, ox, oy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_TUNNEL, "Laser tunnel", L,
        "Laser lines rush toward you down a tunnel: frames of light grow out of the middle and fly past.",
        listOf(bright(), cnt("Frames", 3, 12, 6), width(), rainbow(true), ch("shape", "Shape", 0, "Square", "Circle"), speed("Rushes / loop", 1, 8, 2)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val x = r.centerX(); val y = r.centerY(); val hw = r.width() * 0.75f; val hh = r.height() * 0.75f
            for (k in 0..7) {
                val a = TAU * k / 8f + PIF / 8f
                ltLaser(c, p, x, y, x + cos(a) * hw * 1.5f, y + sin(a) * hh * 1.5f, ltHue(rb(), col("color"), k / 8f), amt * 0.35f, bw(), add = true)
            }
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val s = q * q; val cc = ltHue(rb(), col("color"), k.toFloat() / nk + t)
                val path = Path()
                if (i("shape") == 0) path.addRect(x - hw * s, y - hh * s, x + hw * s, y + hh * s, Path.Direction.CW)
                else path.addOval(x - hw * s, y - hh * s, x + hw * s, y + hh * s, Path.Direction.CW)
                ltLaserPath(c, p, path, cc, amt * sm(0f, 0.15f, q), bw() * (0.5f + q), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AD7FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_SHEET, "Laser sheet", L,
        "A flat sheet of laser light from the side scans up and down through the scene, a bright line where it cuts.",
        listOf(bright(), width(), ch("from", "From", 0, "Left", "Right"), speed("Scans / loop", 1, 6, 1)),
        draw { c, p ->
            val r = scr(); val y = r.centerY() + osc(n) * r.height() * 0.42f; val ox = if (i("from") == 0) r.left else r.right; val oy = r.centerY()
            val ex = if (i("from") == 0) r.right else r.left; val cc = col("color")
            val path = Path(); path.moveTo(ox, oy); path.lineTo(ex, y - r.height() * 0.04f); path.lineTo(ex, y + r.height() * 0.04f); path.close()
            linGrad(p, ox, oy, ex, y, intArrayOf(withA19(cc, 0.35f * amt), withA19(cc, 0.05f * amt))); ltAdd(p); c.drawPath(path, p); p.shader = null
            ltLaser(c, p, ox, oy, ex, y, cc, amt, bw(), add = true)
            ltLaser(c, p, r.left, y, r.right, y, cc, amt * 0.6f, bw() * 0.7f, add = true)
            ltFlare(c, p, ox, oy, bw() * 12f, cc, amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_CONE, "Laser cone", L,
        "Beams from a point above the element make a hollow cone of light around it that slowly turns.",
        listOf(bright(), cnt("Beams", 6, 40, 18), width(0.2f), rainbow(true), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val ox = cx; val oy = r.top + r.height() * 0.05f; val fy = bounds.bottom; val rx = rad * 1.6f
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t); val z = sin(a)
                ltLaser(c, p, ox, oy, cx + cos(a) * rx, fy + z * rx * 0.25f, ltHue(rb(), col("color"), f), amt * (0.55f + 0.45f * z), bw(), add = true)
            }
            ltFlare(c, p, ox, oy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_WAVES, "Laser waves", L,
        "Wavy laser lines ripple sideways across the scene, their waves rising and falling.",
        listOf(bright(), cnt("Lines", 1, 10, 4), width(), rainbow(true), f("height", "Wave height", 0f, 1f, 0.4f, TrackHint.HEIGHT), speed("Waves / loop", -6, 6, 2)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val amp = r.height() * 0.08f * (0.3f + p("height") * 1.7f)
            for (k in 0 until nk) {
                val y0 = r.top + r.height() * (k + 1f) / (nk + 1); val path = Path(); val steps = 64
                val a = amp * (0.6f + 0.4f * osc(1, k * 0.3f))
                for (s in 0..steps) {
                    val f = s.toFloat() / steps; val x = r.left + r.width() * f; val y = y0 + sin(TAU * (f * 2f - sp * t + k * 0.2f)) * a
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), k.toFloat() / nk + t), amt, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_SPIRAL, "Laser spiral", L,
        "Curved laser arms spiral out from behind the element and spin like a pinwheel.",
        listOf(bright(), cnt("Arms", 2, 12, 5), width(), rainbow(true), f("twist", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val far = hypot(r.width(), r.height()) * 0.6f; val tw = 0.5f + p("twist") * 3f
            for (k in 0 until nk) {
                val path = Path(); val a0 = TAU * (k.toFloat() / nk + sp * t)
                for (s in 0..48) {
                    val f = s / 48f; val d = rad * 0.3f + far * f; val a = a0 + tw * f * PIF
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
        ModType.LASER_STARBURST, "Laser starburst", L,
        "Laser beams shoot out from behind the element in every direction, turning and flickering.",
        listOf(bright(), cnt("Beams", 4, 48, 16), width(0.2f), rainbow(true), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val far = hypot(r.width(), r.height())
            for (k in 0 until nk) {
                val f = k.toFloat() / nk; val a = TAU * (f + sp * t); val fl = 0.6f + 0.4f * osc(n * 3, hash(k, 1))
                ltLaser(c, p, cx + cos(a) * rad * 0.4f, cy + sin(a) * rad * 0.4f, cx + cos(a) * far, cy + sin(a) * far, ltHue(rb(), col("color"), f), amt * fl, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF4AA0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_CROSSFIRE, "Laser crossfire", L,
        "Beams from both sides of the scene cross in X shapes and sweep up and down, red against green.",
        listOf(bright(), cnt("Beams / side", 1, 8, 3), width(), speed("Sweeps / loop", 1, 6, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count")
            for (side in 0..1) for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val ox = if (side == 0) r.left else r.right; val ex = if (side == 0) r.right else r.left
                val oy = r.top + r.height() * (0.2f + 0.6f * f); val ey = r.top + r.height() * (0.5f + 0.45f * osc(n, f + side * 0.5f))
                ltLaser(c, p, ox, oy, ex, ey, if (side == 0) col("a") else col("b"), amt, bw(), add = true)
                ltFlare(c, p, ox, oy, bw() * 9f, if (side == 0) col("a") else col("b"), amt, add = true)
            }
            true
        },
        colors = listOf(col("a", "Left", 0xFFFF2A3A), col("b", "Right", 0xFF2BFF5C)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_HEIST, "Heist lasers", L,
        "Red security beams criss-cross the scene and slowly move, glinting in the dusty air. Don't touch them!",
        listOf(bright(), cnt("Beams", 2, 12, 6), width(0.2f), n("dust", "Dust", 0, 80, 30, TrackHint.PLAIN), speed("Moves / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val cc = col("color")
            for (k in 0 until nk) {
                val y0 = r.top + r.height() * (0.15f + 0.7f * hash(k, 1)) + osc(n, hash(k, 2)) * r.height() * 0.08f
                val y1 = r.top + r.height() * (0.15f + 0.7f * hash(k, 3)) + osc(n, hash(k, 4)) * r.height() * 0.08f
                ltLaser(c, p, r.left, y0, r.right, y1, cc, amt * 0.9f, bw(), add = true)
                ltFlare(c, p, r.left + bw() * 3f, y0, bw() * 6f, cc, amt, add = true); ltFlare(c, p, r.right - bw() * 3f, y1, bw() * 6f, cc, amt, add = true)
            }
            for (k in 0 until i("dust")) {
                val x = r.left + r.width() * fr(hash(k, 5) + n * t); val y = r.top + r.height() * hash(k, 6)
                fill(p, withA19(cc, amt * 0.6f * max(0f, osc(n * 2, hash(k, 7))))); ltAdd(p); c.drawCircle(x, y, max(0.7f, u * 0.002f), p)
            }
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_SCISSORS, "Laser scissors", L,
        "Two long beams from the bottom corners cross over the element and open and close like scissors.",
        listOf(bright(), width(0.4f), rainbow(false), speed("Snips / loop", 1, 8, 2)),
        draw { c, p ->
            val r = scr(); val open = 0.5f + 0.5f * osc(n); val ty = r.top + r.height() * (0.05f + 0.35f * open)
            for (k in 0..1) {
                val ox = if (k == 0) r.left else r.right; val tx = if (k == 0) r.right else r.left
                ltLaser(c, p, ox, r.bottom, tx, ty, ltHue(rb(), col("color"), k * 0.5f + t), amt, bw(), add = true)
                ltFlare(c, p, ox, r.bottom, bw() * 12f, col("color"), amt, add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF00E5FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_BODY_SCAN, "Laser body scan", L,
        "A laser line scans down over the element and leaves a glowing grid on it that fades away.",
        listOf(bright(), size("Grid size", 0.3f), width(0.2f), speed("Scans / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val q = fr(n * t); val b = bounds; val y = b.top - b.height() * 0.1f + q * b.height() * 1.2f; val cc = col("color")
            val step = max(3f, rad * (0.08f + p("size") * 0.25f)); val sw = max(0.6f, bw() * 0.5f)
            var gy = b.top
            while (gy < b.bottom) {
                val age = (y - gy) / b.height(); if (age > 0f) { stroke(p, withA19(cc, amt * 0.6f * exp(-age * 3f)), sw); ltAdd(p); c.drawLine(b.left, gy, b.right, gy, p) }
                gy += step
            }
            var gx = b.left
            while (gx < b.right) {
                stroke(p, withA19(cc, amt * 0.35f), sw); ltAdd(p); c.drawLine(gx, b.top, gx, kotlin.math.min(y, b.bottom), p); gx += step
            }
            ltLaser(c, p, b.left - rad * 0.3f, y, b.right + rad * 0.3f, y, cc, amt, bw(), add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = true,
    )
    fx(
        ModType.LASER_SIGHT, "Laser sight", L,
        "A red laser sight beam from off the edge puts a jittery dot right on the element.",
        listOf(bright(), width(0.15f), ch("from", "From", 0, "Top left", "Top right", "Left", "Right"), speed("Jitter", 1, 8, 3)),
        draw { c, p ->
            val r = scr(); val from = i("from")
            val ox = if (from == 0 || from == 2) r.left else r.right; val oy = if (from <= 1) r.top else cy
            val dx = cx + (osc(n * 3, 0.1f) * 0.15f + osc(n * 7, 0.4f) * 0.05f) * rad; val dy = cy + (osc(n * 4, 0.7f) * 0.12f + osc(n * 9, 0.2f) * 0.05f) * rad
            ltLaser(c, p, ox, oy, dx, dy, col("color"), amt * 0.75f, bw(), add = true)
            ltFlare(c, p, dx, dy, rad * 0.12f, col("color"), amt, add = true); true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_SIGHTS, "Many laser sights", L,
        "Laser dots from all around wander over the element, then all lock onto the same spot.",
        listOf(bright(), cnt("Sights", 2, 12, 5), width(0.15f), speed("Locks / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val q = fr(n * t); val lock = sm(0.4f, 0.55f, q) * (1f - sm(0.85f, 0.97f, q))
            for (k in 0 until nk) {
                val a = TAU * hash(k, 1); val far = hypot(r.width(), r.height()) * 0.6f
                val ox = cx + cos(a) * far; val oy = cy + sin(a) * far
                val wx = cx + sin(TAU * (q * 2f + hash(k, 2))) * rad * 0.9f; val wy = cy + sin(TAU * (q * 3f + hash(k, 3))) * rad * 0.8f
                val dx = lerp(wx, cx, lock); val dy = lerp(wy, cy - rad * 0.2f, lock)
                ltLaser(c, p, ox, oy, dx, dy, col("color"), amt * 0.65f, bw(), add = true)
                ltFlare(c, p, dx, dy, rad * 0.1f, col("color"), amt, add = true)
            }
            true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_RAIN, "Laser rain", L,
        "Short laser streaks rain down across the scene in bright colors.",
        listOf(bright(), cnt("Streaks", 6, 80, 30), width(0.2f), rainbow(true), f("angle", "Slant", -1f, 1f, 0.2f, TrackHint.ANGLE), speed("Falls / loop", 1, 6, 2), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val len = r.height() * 0.12f; val sl = p("angle") * 0.5f
            for (k in 0 until nk) {
                val q = fr(hash(k, 1) + n * t); val x0 = r.left + r.width() * hash(k, 2) - sl * r.height() * 0.5f
                val y = r.top - len + (r.height() + len * 2f) * q; val x = x0 + sl * (y - r.top)
                ltLaser(c, p, x, y, x - sl * len, y - len, ltHue(rb(), col("color"), hash(k, 3)), amt, bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AD7FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_RINGS, "Laser rings", L,
        "Rings of laser light spread out over the floor from the element's feet and fade.",
        listOf(bright(), cnt("Rings", 1, 8, 4), width(0.3f), rainbow(true), speed("Waves / loop", 1, 6, 1)),
        draw { c, p ->
            val nk = i("count"); val fy = bounds.bottom
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val rx = rad * (0.3f + 2.4f * q)
                val path = Path(); path.addOval(cx - rx, fy - rx * 0.28f, cx + rx, fy + rx * 0.28f, Path.Direction.CW)
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), k.toFloat() / nk + t), amt * (1f - q) * sm(0f, 0.08f, q), bw(), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF3AFFD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_CAGE, "Laser cage", L,
        "Upright laser bars stand in a ring around the element like a cage of light, slowly turning.",
        listOf(bright(), cnt("Bars", 4, 24, 12), width(0.25f), rainbow(false), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val nk = i("count"); val rx = rad * 1.3f; val ry = rx * 0.25f; val top = bounds.top - rad * 0.3f; val bot = bounds.bottom; val cc = col("color")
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
        ModType.LASER_PYRAMID, "Laser pyramid", L,
        "A pyramid drawn in laser lines turns around the element, its tip high above.",
        listOf(bright(), size("Size", 0.5f), width(0.3f), rainbow(false), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val rx = rad * (1.1f + p("size") * 1.2f); val ry = rx * 0.3f; val fy = bounds.bottom; val apx = cx; val apy = bounds.top - rad * (0.4f + p("size"))
            val xs = FloatArray(4); val ys = FloatArray(4); val zs = FloatArray(4)
            for (k in 0..3) { val a = TAU * (k / 4f + sp * t); xs[k] = cx + cos(a) * rx; ys[k] = fy + sin(a) * ry; zs[k] = sin(a) }
            for (k in 0..3) {
                val j = (k + 1) % 4; val cc = ltHue(rb(), col("color"), k / 4f + t)
                ltLaser(c, p, xs[k], ys[k], xs[j], ys[j], cc, amt * (0.6f + 0.2f * (zs[k] + zs[j])), bw(), add = true)
                ltLaser(c, p, xs[k], ys[k], apx, apy, cc, amt * (0.6f + 0.35f * zs[k]), bw(), add = true)
            }
            ltFlare(c, p, apx, apy, bw() * 14f, col("color"), amt, add = true); true
        },
        colors = listOf(col("color", "Laser", 0xFFFFC23A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_HARP, "Laser harp", L,
        "Upright beams fan up from the floor like the strings of a harp; each flashes when it's plucked.",
        listOf(bright(), cnt("Strings", 4, 16, 8), width(0.3f), rainbow(true), speed("Plucks / loop", 1, 8, 2), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val oy = r.bottom
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val ox = r.centerX() + (f - 0.5f) * r.width() * 0.25f; val tx = r.left + r.width() * f
                val pluck = exp(-fr(n * t - hash(k, 1)) * 8f); val wob = sin(TAU * 12f * fr(n * t - hash(k, 1))) * pluck * r.width() * 0.01f
                val path = Path(); path.moveTo(ox, oy); path.quadTo((ox + tx) / 2f + wob, r.centerY(), tx, r.top)
                ltLaserPath(c, p, path, ltHue(rb(), col("color"), f), amt * (0.5f + 0.5f * pluck), bw() * (1f + pluck), add = true)
            }
            true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_BOUNCE, "Laser bounce", L,
        "A beam zigzags across the scene between invisible mirrors, sparking where it bounces.",
        listOf(bright(), cnt("Bounces", 1, 12, 5), width(0.35f), rainbow(false), speed("Shifts / loop", 1, 6, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val path = Path(); val cc = col("color")
            val pts = ArrayList<Pair<Float, Float>>()
            for (k in 0..nk + 1) {
                val f = k.toFloat() / (nk + 1); val x = r.left + r.width() * f + osc(n, f) * r.width() * 0.03f
                val y = if (k % 2 == 0) r.top + r.height() * (0.08f + 0.06f * osc(n, f + 0.3f)) else r.bottom - r.height() * (0.08f + 0.06f * osc(n, f))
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
        ModType.LASER_FIGURE, "Laser figure", L,
        "A laser projector draws a looping figure in the air, its shape slowly rolling like an oscilloscope.",
        listOf(bright(), size("Size", 0.6f), width(0.3f), ch("shape", "Figure", 1, "Circle", "Figure eight", "Knot", "Flower"), rainbow(false), speed("Rolls / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val sx = r.width() * 0.22f * (0.4f + p("size")); val sy = r.height() * 0.22f * (0.4f + p("size"))
            val (fa, fb) = when (i("shape")) { 0 -> 1 to 1; 1 -> 1 to 2; 2 -> 3 to 2; else -> 5 to 4 }
            val ph = TAU * n * t; val path = Path()
            for (s in 0..240) {
                val q = TAU * s / 240f; val x = r.centerX() + sin(fa * q + ph) * sx; val y = r.centerY() + sin(fb * q + (if (fa == fb) PIF / 2f else 0f)) * sy
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            ltLaserPath(c, p, path, ltHue(rb(), col("color"), t), amt, bw(), add = true); true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_HALO, "Laser halo", L,
        "Two rings of laser dashes circle the element, spinning in opposite directions.",
        listOf(bright(), size("Ring size", 0.4f), cnt("Dashes", 3, 24, 10), width(0.3f), rainbow(false), speed("Turns / loop", -4, 4, 1)),
        draw { c, p ->
            val nk = i("count"); val r0 = rad * (1.1f + p("size") * 0.9f)
            for (ring in 0..1) {
                val rr = r0 * (1f + 0.18f * ring); val dir = if (ring == 0) 1f else -1f
                for (k in 0 until nk) {
                    val a0 = TAU * (k.toFloat() / nk + dir * sp * t); val sweep = TAU / nk * 0.55f
                    val path = Path(); path.addArc(cx - rr, cy - rr, cx + rr, cy + rr, Math.toDegrees(a0.toDouble()).toFloat(), Math.toDegrees(sweep.toDouble()).toFloat())
                    ltLaserPath(c, p, path, ltHue(rb(), if (ring == 0) col("a") else col("b"), k.toFloat() / nk), amt, bw(), add = true)
                }
            }
            true
        },
        colors = listOf(col("a", "Inner", 0xFF00E5FF), col("b", "Outer", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_BLAST, "Laser blast", L,
        "The element charges up a glowing ball of energy and fires a huge laser blast, then cools down.",
        listOf(bright(), width(0.6f), ch("dir", "Fires", 1, "Left", "Right", "Up"), speed("Blasts / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val dir = i("dir"); val cc = col("color")
            val ox = when (dir) { 0 -> bounds.left + rad * 0.2f; 1 -> bounds.right - rad * 0.2f; else -> cx }
            val oy = if (dir == 2) bounds.top + rad * 0.2f else cy
            val ex = when (dir) { 0 -> r.left - rad; 1 -> r.right + rad; else -> cx }; val ey = if (dir == 2) r.top - rad else cy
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
        ModType.LASER_CUTTER, "Laser cutter", L,
        "A cutting laser from above burns a bright line across the element, throwing sparks.",
        listOf(bright(), width(0.3f), n("sparks", "Sparks", 0, 40, 16, TrackHint.PLAIN), speed("Cuts / loop", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val b = bounds; val y = b.top + b.height() * 0.45f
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
        ModType.LASER_FLOOR, "Laser floor", L,
        "A perspective grid of laser lines stretches to the horizon and rolls toward you.",
        listOf(bright(), cnt("Lines", 4, 20, 10), width(0.2f), f("horizon", "Horizon", 0f, 1f, 0.55f, TrackHint.HEIGHT), speed("Rolls / loop", 1, 8, 2)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val hy = r.top + r.height() * p("horizon"); val cc = col("color"); val hx = r.centerX()
            for (k in -nk..nk) {
                val bx = hx + k * r.width() / nk * 1.2f
                ltLaser(c, p, hx + k * r.width() * 0.02f, hy, bx, r.bottom, cc, amt * 0.7f, bw(), add = true)
            }
            for (k in 0 until nk) {
                val z = fr(k.toFloat() / nk + n * t); val y = hy + (r.bottom - hy) * z * z
                ltLaser(c, p, r.left, y, r.right, y, cc, amt * (0.2f + 0.8f * z), bw() * (0.5f + z), add = true)
            }
            ltLaser(c, p, r.left, hy, r.right, hy, cc, amt, bw() * 1.5f, add = true); true
        },
        colors = listOf(col("color", "Laser", 0xFFFF3AD0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_STARS, "Laser stars", L,
        "A laser star projector fills the scene with tiny bright dots that slowly turn and twinkle.",
        listOf(bright(), cnt("Dots", 20, 300, 120), rainbow(false), speed("Turns / loop", -3, 3, 1), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val far = hypot(r.width(), r.height()) * 0.6f
            for (k in 0 until nk) {
                val a = TAU * (hash(k, 1) + sp * t); val d = far * kotlin.math.sqrt(hash(k, 2))
                val x = r.centerX() + cos(a) * d; val y = r.centerY() + sin(a) * d * 0.7f
                if (x < r.left || x > r.right || y < r.top || y > r.bottom) continue
                val tw = 0.4f + 0.6f * abs(osc(2, hash(k, 3)))
                ltFlare(c, p, x, y, u * 0.014f * (0.6f + hash(k, 4)), ltHue(rb(), if (hash(k, 5) < 0.6f) col("color") else col("b"), hash(k, 6)), amt * tw, add = true)
            }
            true
        },
        colors = listOf(green(), col("b", "Second", 0xFFFF2A3A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_LIQUID_SKY, "Liquid sky", L,
        "A rippling ceiling of laser light hangs over the scene in the haze, like a sheet of water seen from below.",
        listOf(bright(0.7f), cnt("Layers", 4, 24, 12), width(0.2f), f("height", "Ceiling height", 0f, 1f, 0.35f, TrackHint.HEIGHT), speed("Ripples / loop", 1, 6, 1)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val base = r.top + r.height() * p("height"); val cc = col("color")
            linGrad(p, 0f, r.top, 0f, base, intArrayOf(withA19(cc, 0.05f * amt), withA19(cc, 0.25f * amt))); ltAdd(p); c.drawRect(r.left, r.top, r.right, base, p); p.shader = null
            for (k in 0 until nk) {
                val z = (k + 1f) / nk; val y0 = lerp(r.top, base, z * z); val path = Path()
                for (s in 0..40) {
                    val f = s / 40f; val x = r.left + r.width() * f; val y = y0 + sin(TAU * (f * 3f + z * 2f - n * t)) * r.height() * 0.015f * z
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                ltLaserPath(c, p, path, cc, amt * (0.3f + 0.7f * z), bw() * (0.5f + z), add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF2A8BFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_STROBE, "Strobe beams", L,
        "Laser beams flash on at random angles for a split second each, to the beat.",
        listOf(bright(), cnt("Beams / flash", 1, 12, 4), width(0.3f), rainbow(true), speed("Flashes / loop", 2, 32, 12), seed()),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val pos = fr(t) * n; val st = floor(pos).toInt(); val q = pos - st
            val on = 1f - sm(0.35f, 0.7f, q); val len = hypot(r.width(), r.height())
            for (k in 0 until nk) {
                val ox = r.left + r.width() * hash(st, k, 1); val a = -PIF * (0.15f + 0.7f * hash(st, k, 2))
                ltLaser(c, p, ox, r.bottom, ox + cos(a) * len, r.bottom + sin(a) * len, ltHue(rb(), col("color"), hash(st, k, 3)), amt * on, bw(), add = true)
            }
            true
        },
        colors = listOf(green()), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_WEB, "Laser web", L,
        "Points of light float around the element, joined by laser lines into a shifting web.",
        listOf(bright(), cnt("Points", 4, 16, 9), width(0.15f), rainbow(false), speed("Drifts / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val nk = i("count"); val xs = FloatArray(nk); val ys = FloatArray(nk)
            for (k in 0 until nk) {
                val a = TAU * (k.toFloat() / nk + 0.08f * osc(n, hash(k, 1))); val d = rad * (1.3f + 0.4f * osc(n, hash(k, 2)))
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
        ModType.LASER_CROWN, "Laser crown", L,
        "Beams shoot straight up from the top of the element like a crown, fanning and pulsing.",
        listOf(bright(), cnt("Beams", 3, 15, 7), width(0.35f), rainbow(true), speed("Pulses / loop", 1, 8, 2)),
        draw { c, p ->
            val r = scr(); val nk = i("count"); val top = anchorAt(0.5f, 0.05f); val len = top.y - r.top + rad
            for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = -PIF / 2f + (f - 0.5f) * 1.1f * (0.85f + 0.15f * osc(n))
                val ox = top.x + (f - 0.5f) * bounds.width() * 0.6f; val pulse = 0.55f + 0.45f * osc(n * 2, f)
                ltLaser(c, p, ox, top.y, ox + cos(a) * len, top.y + sin(a) * len, ltHue(rb(), col("color"), f + t), amt * pulse, bw(), add = true)
                ltFlare(c, p, ox, top.y, bw() * 8f, col("color"), amt * pulse, add = true)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFFC23A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LASER_TRACER, "Laser tracer", L,
        "A bright laser point races around the element, drawing a glowing trail that fades behind it.",
        listOf(bright(), size("Path size", 0.4f), width(0.4f), rainbow(false), ch("shape", "Path", 0, "Circle", "Square", "Infinity"), speed("Laps / loop", -4, 4, 1)),
        draw { c, p ->
            val rr = rad * (1.1f + p("size") * 0.9f); val shape = i("shape"); val segs = 40; val trail = 0.35f
            fun at(q: Float): Pair<Float, Float> {
                val a = TAU * q
                return when (shape) {
                    0 -> (cx + cos(a) * rr) to (cy + sin(a) * rr)
                    1 -> { val sq = 1f / max(abs(cos(a)), abs(sin(a))); (cx + cos(a) * sq * rr * 0.85f) to (cy + sin(a) * sq * rr * 0.85f) }
                    else -> (cx + sin(a) * rr * 1.2f) to (cy + sin(2f * a) * rr * 0.45f)
                }
            }
            val head = fr(sp * t); val dir = if (sp < 0) -1f else 1f
            for (s in 0 until segs) {
                val f0 = s.toFloat() / segs; val f1 = (s + 1f) / segs
                val (x0, y0) = at(head - dir * trail * f0); val (x1, y1) = at(head - dir * trail * f1)
                ltLaser(c, p, x0, y0, x1, y1, ltHue(rb(), col("color"), head - f0 * trail), amt * (1f - f0), bw() * (1f - 0.6f * f0), add = true)
            }
            val (hx, hy) = at(head); ltFlare(c, p, hx, hy, bw() * 12f, col("color"), amt, add = true); true
        },
        colors = listOf(red()), blend = ModBlend.ADD, clip = false,
    )
}
