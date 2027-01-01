package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The seventeenth set, part one (40): crowds and formations of copies of the element: lines and
 * grids going back into the distance (smaller, fogged), rings and wheels in depth, flocks, rains
 * and tunnels of copies. Helpers: GenFx17Core.kt.
 */

/** A copy to draw: place, scale, depth (sorting: far first) and look. */
private class Cp(val x: Float, val y: Float, val s: Float, val z: Float, val rot: Float = 0f, val a: Float = 1f, val flip: Boolean = false, val sy: Float = 1f, val hue: Float = 0f, val feet: Boolean = true, val layer: Int = 0)

/** The layer ([CopyDepth]) of a copy [d] (0..1) of the way back. */
private fun bin(d: Float) = 1 + (d * CopyDepth.BINS).toInt().coerceIn(0, CopyDepth.BINS - 1)

/** Draws [list] far to near (by z, large z = far), each fogged toward [fog] by its depth × [fogK]; [shadow] = a ground shadow under feet. */
private fun Gx.drawCopies(c: Canvas, p: Paint, list: List<Cp>, fog: Int, fogK: Float, shadow: Boolean = false) {
    val zMax = list.maxOfOrNull { it.z }?.takeIf { it > 0f } ?: 1f
    for (q in list.sortedByDescending { it.z }) {
        if (if (q.layer == 0) !itself else !own(q.layer)) continue
        val d = cl(q.z / zMax)
        val cm = if (q.hue != 0f) hueCm(q.hue) else depthCm(fog, d, fogK)
        if (q.feet) {
            if (shadow) footShadow(c, p, q.x, q.y, bounds.width() * q.s * 0.8f, 0.25f * q.a)
            copyOn(c, p, q.x, q.y, q.s, q.rot, q.a, cm, q.flip, q.sy)
        } else copy(c, p, q.x, q.y, q.s, q.rot, q.a, cm, q.flip, q.sy)
    }
}

/** Perspective toward a vanishing point at height [hy] above the element's ground: scale at depth [z] (0 = the element's row). */
private fun pk(z: Float, k: Float) = 1f / (1f + z * k)

fun GenReg.seventeenthFxA() {
    val D = EffectGroup.DISTORT
    fun fog() = col("fog", "Distance color", 0xFFB8C6D9)
    fun fogAmt(def: Float = 0.5f) = f("fogK", "Distance fade", 0f, 1f, def, TrackHint.OPACITY)
    fun depth(def: Float = 0.5f) = f("depth", "Depth", 0f, 1f, def, TrackHint.WIDTH)

    fx(
        EffectType.DEPTH_QUEUE, "Queue into the distance", D,
        "A line of copies stands behind the element, each smaller and paler going back toward the horizon, stepping forward in turn.",
        listOf(n("count", "Copies", 2, 24, 8, TrackHint.PLAIN), depth(), f("angle", "Line angle", -60f, 60f, 20f, TrackHint.ANGLE, "%.0f°"), fogAmt(), speed("Steps / loop", 0, 6, 1), f("horizon", "Horizon", 0f, 1f, 0.25f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val nk = i("count"); val k = 0.25f + p("depth") * 0.9f; val ang = Math.toRadians(p("angle").toDouble()).toFloat()
            val step = fr(n * t); val gx = bounds.centerX(); val gy = bounds.bottom; val hy = frame.top + frame.height() * p("horizon")
            val out = ArrayList<Cp>()
            for (j in 1..nk) {
                val z = j - (if (sp == 0) 0f else step)
                val s = pk(z, k)
                val x = gx + sin(ang) * bounds.width() * 0.9f * z * s; val y = hy + (gy - hy) * s
                out += Cp(x, y, s, z, a = cl(nk + 0.5f - z), layer = j)
            }
            drawCopies(c, p, out, col("fog"), p("fogK"), shadow = true)
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.PYRAMID_STACK, "Cheer pyramid", D,
        "Copies stack into a human pyramid under the element, row on row, bouncing as they hold it up.",
        listOf(n("rows", "Rows", 2, 6, 3, TrackHint.PLAIN), size("Copy size", 0.55f), speed("Bounces / loop", 0, 6, 2), f("gap", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH), b("mirror", "Mirror every other", false)),
        draw { c, p ->
            val rows = i("rows"); val s = 0.3f + p("size") * 0.5f
            val cw = bounds.width() * s * 0.9f * (0.5f + p("gap")); val ch = bounds.height() * s * 0.8f
            for (r in rows downTo 1) {
                if (!own(r)) continue
                val y = bounds.bottom + ch * r
                for (j in 0..r) {
                    val bob = if (sp == 0) 0f else abs(osc(n, (r + j) * 0.1f)) * ch * 0.08f
                    copyOn(c, p, bounds.centerX() + (j - r / 2f) * cw, y - bob, s, flip = p("mirror") > 0.5f && (r + j) % 2 == 1)
                }
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.ARMY_RANKS, "Marching ranks", D,
        "Rows and rows of copies march in step on a ground that runs to the horizon, the far ranks small and hazy.",
        listOf(n("cols", "Per row", 1, 9, 5, TrackHint.PLAIN), n("rows", "Rows", 1, 10, 5, TrackHint.PLAIN), depth(0.6f), fogAmt(0.6f), speed("Steps / loop", 0, 8, 4), f("horizon", "Horizon", 0f, 1f, 0.3f, TrackHint.HEIGHT).down(), f("gap", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val nc = i("cols"); val nr = i("rows"); val k = 0.3f + p("depth"); val hy = frame.top + frame.height() * p("horizon")
            val gy = bounds.bottom; val gx = bounds.centerX(); val sp0 = bounds.width() * 1.05f * (0.5f + p("gap"))
            val out = ArrayList<Cp>()
            for (r in 0 until nr) for (j in 0 until nc) {
                val z = r + 1f; val s = pk(z, k) * 0.8f
                val bob = if (sp == 0) 0f else abs(sin(PIF * (n * t + (j + r) % 2 * 0.5f))) * bounds.height() * 0.06f * s
                out += Cp(gx + (j - (nc - 1) / 2f) * sp0 * s, hy + (gy - hy) * pk(z, k) - bob, s, z, layer = r + 1)
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.CHORUS_LINE, "Chorus line", D,
        "A row of copies beside the element kicks and sways in a wave that runs down the line.",
        listOf(n("count", "Copies / side", 1, 6, 3, TrackHint.PLAIN), size("Copy size", 0.7f), f("gap", "Spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Waves / loop", 1, 6, 2), b("mirror", "Mirror the left side", false)),
        draw { c, p ->
            val nk = i("count"); val s = 0.4f + p("size") * 0.6f; val gap = bounds.width() * s * (0.85f + p("gap"))
            for (side in intArrayOf(-1, 1)) for (j in nk downTo 1) {
                if (!own(j)) continue
                val ph = n * t - j * 0.12f
                val tilt = 10f * sin(TAU * ph); val hop = max(0f, sin(TAU * ph)) * bounds.height() * 0.08f
                copyOn(c, p, bounds.centerX() + side * j * gap, bounds.bottom - hop, s, tilt, flip = p("mirror") > 0.5f && side < 0)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.CROWD_SEA, "Crowd", D,
        "A whole crowd of copies fills the ground in front of a stage, jumping at their own beat, smaller toward the back.",
        listOf(n("count", "People", 5, 80, 30, TrackHint.PLAIN), f("horizon", "Crowd top", 0f, 1f, 0.45f, TrackHint.HEIGHT), fogAmt(0.4f), speed("Jumps / loop", 0, 8, 4), seed(), size("Copy size", 0.5f), b("mirror", "Some mirrored", false)),
        draw { c, p ->
            val fl = frame; val top = fl.top + fl.height() * (0.2f + 0.5f * p("horizon")); val out = ArrayList<Cp>()
            for (k in 0 until i("count")) {
                val d = hash(k, 1); val y = top + (fl.bottom - top) * (0.1f + 0.9f * d)
                val s = (0.25f + 0.55f * d) * (0.5f + p("size"))
                val jump = if (sp == 0) 0f else max(0f, sin(TAU * (n * t + hash(k, 3)))) * bounds.height() * 0.12f * s
                out += Cp(fl.left + fl.width() * hash(k, 2), y - jump, s, 1f - d, rot = (hash(k, 4) - 0.5f) * 14f, flip = p("mirror") > 0.5f && hash(k, 6) < 0.5f, layer = bin(1f - d))
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.ORBIT_COPIES, "Orbiting copies", D,
        "Small copies circle the element on a tilted ring: behind it they shrink and darken, in front they pass over it.",
        listOf(n("count", "Copies", 1, 12, 4, TrackHint.PLAIN), size("Copy size", 0.35f), f("tilt", "Tilt", 0f, 1f, 0.35f, TrackHint.ANGLE), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Orbits / loop", -4, 4, 1), ang(label = "Ring angle", def = 0f)),
        draw { c, p ->
            val nk = i("count"); val s0 = 0.15f + p("size") * 0.5f; val rx = rad * (0.9f + p("dist") * 1.2f); val ry = rx * (0.1f + p("tilt") * 0.6f)
            fun one(k: Int, front: Boolean) {
                val a = TAU * (sp * t + k.toFloat() / nk); val z = sin(a)
                if ((z >= 0f) != front || !own(k + 1)) return
                val s = s0 * (0.8f + 0.25f * z)
                val roll = Math.toRadians(p("angle").toDouble()).toFloat(); val ox = cos(a) * rx; val oy = z * ry
                copy(c, p, cx + ox * cos(roll) - oy * sin(roll), cy + ox * sin(roll) + oy * cos(roll), s, cm = if (z < 0f) fogCm(0xFF101018.toInt(), -z * 0.4f) else null)
            }
            for (k in 0 until nk) one(k, false)
            lay(c, p)
            for (k in 0 until nk) one(k, true)
            true
        },
        clip = false,
    )
    fx(
        EffectType.CAROUSEL_COPIES, "Carousel", D,
        "A big ring of copies turns around the element like a carousel seen from the side, far ones small and dim.",
        listOf(n("count", "Copies", 3, 16, 8, TrackHint.PLAIN), f("dist", "Ring size", 0f, 1f, 0.6f, TrackHint.WIDTH), f("tilt", "Height", 0f, 1f, 0.25f, TrackHint.HEIGHT), fogAmt(0.5f), speed("Turns / loop", -4, 4, 1), size("Copy size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val rx = rad * (1.1f + p("dist") * 1.6f); val ry = rad * p("tilt") * 0.8f
            val out = ArrayList<Cp>()
            for (k in 0 until nk) {
                val a = TAU * (sp * t / nk * 2f + k.toFloat() / nk); val z = -sin(a)
                val s = (0.55f + 0.3f * (-z)) * (0.5f + p("size"))
                out += Cp(cx + cos(a) * rx, bounds.bottom - ry * z, s, z + 1f, feet = true, layer = k + 1)
            }
            val back = out.filter { it.z > 1f }; val front = out.filter { it.z <= 1f }
            drawCopies(c, p, back, col("fog"), p("fogK"))
            lay(c, p)
            drawCopies(c, p, front, col("fog"), 0f)
            true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.TUNNEL_COPIES, "Copy tunnel", D,
        "Copies nest inside each other down an endless tunnel, flying toward you one after another.",
        listOf(n("count", "Copies", 3, 16, 8, TrackHint.PLAIN), f("turn", "Twist", -1f, 1f, 0.2f, TrackHint.ANGLE), fogAmt(0.7f), speed("Rings / loop", -4, 4, 1), size("Copy size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val q = fr(sp * t)
            for (j in nk downTo 0) {
                if (!own(j + 1)) continue
                val z = j + 1f - q; val s = 1.6f * pk(z, 0.8f) * (0.5f + p("size"))
                copy(c, p, cx, cy, s, rot = z * p("turn") * 40f, alpha = cl((nk + 1f - z)) * cl(z * 2f), cm = depthCm(col("fog"), z / nk, p("fogK")))
            }
            lay(c, p); true
        },
        colors = listOf(col("fog", "Distance color", 0xFF101020)), clip = false,
    )
    fx(
        EffectType.STAIRWAY_COPIES, "Stairway", D,
        "Copies climb a staircase that runs up and back into the distance, one step at a time.",
        listOf(n("count", "Copies", 2, 14, 6, TrackHint.PLAIN), f("rise", "Step height", 0f, 1f, 0.4f, TrackHint.HEIGHT), fogAmt(0.5f), speed("Steps / loop", 0, 6, 1), ch("side", "Climbs to", 0, "The right", "The left"), f("run", "Step length", 0.3f, 1.2f, 0.55f, TrackHint.WIDTH), b("up", "Walking up and away", false)),
        draw { c, p ->
            val nk = i("count"); val q = if (sp == 0) 0f else fr((if (i("up") == 1) -n else n) * t); val sg = if (i("side") == 1) -1f else 1f; val run = p("run"); val rise = bounds.height() * (0.15f + p("rise") * 0.35f)
            val stair = tone(col("stairs"), 1f); val out = ArrayList<Cp>()
            if (own(0)) for (j in nk + 1 downTo 1) {
                val s = pk(j - 1f, 0.35f)
                val x = bounds.centerX() + bounds.width() * run * (j - 1) * sg; val y = bounds.bottom - rise * (j - 1)
                fill(p, tone(stair, 0.75f + 0.25f * s)); 
                // (each step reaches under the next one)
                val lo = bounds.width() * 0.45f * s; val hi = bounds.width() * (0.05f + run)
                if (run == 0.55f && sg > 0f) c.drawRect(x - lo, y, x + bounds.width() * 0.6f, y + rise * 0.35f, p)
                else if (sg > 0f) c.drawRect(x - lo, y, x + hi, y + rise * 0.35f, p)
                else c.drawRect(x - hi, y, x + lo, y + rise * 0.35f, p)
            }
            for (j in 1..nk) {
                val z = j - q; val s = pk(z, 0.35f); val hop = abs(sin(PIF * q)) * rise * 0.5f
                out += Cp(bounds.centerX() + bounds.width() * run * z * sg, bounds.bottom - rise * z - hop, s, z, layer = j)
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            lay(c, p); true
        },
        colors = listOf(col("stairs", "Stairs", 0xFFCFC6B8), fog()), clip = false,
    )
    fx(
        EffectType.DOMINO_ROW, "Domino copies", D,
        "A row of copies going back into the distance topples one after another like dominoes, then springs back up.",
        listOf(n("count", "Copies", 3, 16, 8, TrackHint.PLAIN), depth(0.5f), fogAmt(0.5f), speed("Topples / loop", 1, 4, 1), ch("side", "Goes to", 0, "The right", "The left")),
        draw { c, p ->
            val nk = i("count"); val k = 0.2f + p("depth") * 0.6f; val hy = frame.top + frame.height() * 0.3f
            val q = fr(n * t); val out = ArrayList<Cp>(); val way = if (i("side") == 0) 1f else -1f
            for (j in 0..nk) {
                val z = j.toFloat(); val s = pk(z, k)
                val fall = sm(0f, 1f, (q * 1.6f - j.toFloat() / nk) * 4f) * (1f - sm(0.8f, 1f, q))
                val x = bounds.centerX() + way * bounds.width() * 0.5f * z * s; val y = hy + (bounds.bottom - hy) * s
                if (j == 0) out += Cp(bounds.centerX(), bounds.bottom, 1f, 0f, rot = way * 70f * fall)
                else out += Cp(x, y, s, z, rot = way * 70f * fall, layer = j)
            }
            drawCopies(c, p, out, col("fog"), p("fogK")); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.FLOCK_COPIES, "Flock of copies", D,
        "Copies fly in a V formation away into the sky, getting smaller as they go, and come back around.",
        listOf(n("count", "Copies", 3, 15, 7, TrackHint.PLAIN), size("Copy size", 0.35f), fogAmt(0.5f), speed("Flights / loop", 1, 4, 1), ch("side", "Flies", 0, "To the right", "To the left")),
        draw { c, p ->
            val nk = i("count"); val q = fr(n * t); val fl = frame
            val z = q * 4f; val s0 = (0.2f + p("size") * 0.5f) * pk(z, 0.8f)
            val left = i("side") == 1; val way = if (left) -1f else 1f
            val lx = if (left) lerp(fl.right - fl.width() * 0.2f, fl.right - fl.width() * 0.75f, q) else lerp(fl.left + fl.width() * 0.2f, fl.left + fl.width() * 0.75f, q); val ly = lerp(fl.bottom, fl.top + fl.height() * 0.2f, sqrt(q))
            val out = ArrayList<Cp>()
            for (k in 0 until nk) {
                val row = (k + 1) / 2; val side = if (k % 2 == 0) 1f else -1f
                val flap = 12f * osc(n * 6, hash(k, 1))
                out += Cp(lx - way * row * bounds.width() * 0.5f * s0 * 2f, ly + side * row * bounds.height() * s0 * 0.7f, s0, z + row * 0.1f, rot = flap, flip = left, a = cl((1f - q) * 6f) * cl(q * 10f), feet = false, layer = row + 1)
            }
            lay(c, p)
            drawCopies(c, p, out, col("fog"), p("fogK")); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.GALAXY_COPIES, "Copy galaxy", D,
        "Copies sit along the arms of a turning spiral galaxy, tiny at the rim and bigger toward the middle.",
        listOf(n("count", "Copies", 6, 60, 24, TrackHint.PLAIN), n("arms", "Arms", 1, 5, 2, TrackHint.PLAIN), f("twist", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Turns / loop", -3, 3, 1), size("Copy size", 0.5f), f("tilt", "Disk shape", 0.15f, 1f, 0.7f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val na = i("arms"); val rr = fmin * 0.48f
            for (k in nk - 1 downTo 0) {
                if (!own(bin((k + 0.5f) / nk))) continue
                val f = (k + 1f) / nk; val arm = k % na
                val a = TAU * (sp * t + arm.toFloat() / na) + f * TAU * (0.5f + p("twist") * 1.5f)
                val s = (0.08f + 0.35f * (1f - f)) * (0.5f + p("size"))
                copy(c, p, cx + cos(a) * rr * f, cy + sin(a) * rr * f * p("tilt"), s, rot = Math.toDegrees(a.toDouble()).toFloat() * 0.3f, alpha = 0.5f + 0.5f * (1f - f))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.WAVE_GRID, "Wave field", D,
        "A field of copies in perspective rises and falls in rolling waves, like wind over a crowd.",
        listOf(n("cols", "Across", 2, 10, 6, TrackHint.PLAIN), n("rows", "Rows", 2, 10, 6, TrackHint.PLAIN), f("height", "Wave height", 0f, 1f, 0.4f, TrackHint.HEIGHT), fogAmt(0.5f), speed("Waves / loop", 1, 6, 1), f("horizon", "Horizon", 0f, 1f, 0.3f, TrackHint.HEIGHT).down(), ch("dir", "Waves run", 0, "Diagonally", "Sideways", "Toward you", "Out from the middle")),
        draw { c, p ->
            val nc = i("cols"); val nr = i("rows"); val fl = frame; val hy = fl.top + fl.height() * p("horizon"); val dir = i("dir")
            val out = ArrayList<Cp>()
            for (r in 0 until nr) for (j in 0 until nc) {
                val z = r * 0.8f; val s = pk(z, 0.6f) * 0.55f
                val lag = when (dir) { 1 -> j * 0.12f; 2 -> r * 0.14f; 3 -> hypot17(j - (nc - 1) / 2f, r - (nr - 1) / 2f) * 0.16f; else -> r * 0.12f + j * 0.07f }
                val w = sin(TAU * (n * t - lag)) * bounds.height() * p("height") * 0.25f * s
                val y = hy + (fl.bottom - hy) * pk(z, 0.6f)
                out += Cp(fl.centerX() + (j - (nc - 1) / 2f) * fl.width() / nc * pk(z, 0.6f) * 1.1f, y - max(0f, w), s, z, layer = r + 1)
            }
            drawCopies(c, p, out, col("fog"), p("fogK")); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.STADIUM_WAVE, "Stadium wave", D,
        "Rows of copies sit in the stands; a wave runs through them as each one jumps up, arms high, in turn.",
        listOf(n("cols", "Seats", 3, 14, 8, TrackHint.PLAIN), n("rows", "Rows", 1, 6, 3, TrackHint.PLAIN), speed("Waves / loop", 1, 4, 1), ch("order", "Wave runs", 0, "Left to right", "Right to left", "Out from the middle"), size("Fan size", 0.5f)),
        draw { c, p ->
            val nc = i("cols"); val nr = i("rows"); val fl = frame
            val stand = col("stands")
            for (r in nr - 1 downTo 0) {
                val s = 0.3f * pk(r.toFloat(), 0.35f) * (0.5f + p("size")); val y = fl.bottom - fl.height() * 0.08f - r * fl.height() * 0.14f
                if (!own(r + 1)) continue
                fill(p, tone(stand, 0.7f + 0.1f * r)); c.drawRect(fl.left, y - 2f, fl.right, y + fl.height() * 0.04f, p)
                for (j in 0 until nc) {
                    val x = fl.left + fl.width() * (j + 0.5f) / nc
                    val wv = when (i("order")) {
                        1 -> fr(n * t) * (nc + 4) - 2 - (nc - 1 - j)
                        2 -> fr(n * t) * (nc / 2f + 4) - 2 - abs(j - (nc - 1) / 2f)
                        else -> fr(n * t) * (nc + 4) - 2 - j
                    }
                    val up = sm(0f, 1f, 1f - abs(wv) / 1.5f)
                    copyOn(c, p, x, y - up * bounds.height() * s * 0.5f, s, sy = 1f + up * 0.15f)
                }
            }
            true
        },
        colors = listOf(col("stands", "Stands", 0xFF4A5268)), clip = false,
    )
    fx(
        EffectType.HELIX_COPIES, "Double helix", D,
        "Copies wind up and down two strands of a turning helix, shrinking and dimming on the far side.",
        listOf(n("count", "Per strand", 3, 14, 7, TrackHint.PLAIN), f("width", "Width", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Turns / loop", -4, 4, 1), n("strands", "Strands", 1, 4, 2, TrackHint.PLAIN), f("coil", "Coils", 0.5f, 3f, 1.5f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val fl = frame; val rx = fl.width() * (0.12f + p("width") * 0.3f)
            val out = ArrayList<Cp>()
            for (strand in 0 until i("strands")) for (k in 0 until nk) {
                val f = (k + 0.5f) / nk; val a = TAU * (sp * t + f * p("coil")) + strand * (TAU / i("strands"))
                val z = sin(a)
                out += Cp(fl.centerX() + cos(a) * rx, fl.top + fl.height() * f, 0.22f * (1f + 0.35f * -z), z + 1f, feet = false, layer = strand * nk + k + 1)
            }
            drawCopies(c, p, out, 0xFF0C0C18.toInt(), 0.6f)
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.COPY_RAIN, "Copy rain", D,
        "Copies fall like rain in layers: big and fast close up, small, slow and faded far back.",
        listOf(n("count", "Copies", 4, 60, 20, TrackHint.PLAIN), size("Copy size", 0.4f), fogAmt(0.5f), speed("Falls / loop", 1, 6, 1), seed(), f("slant", "Slant", -1f, 1f, 0f, TrackHint.ANGLE), b("tumble", "Tumbling", true)),
        draw { c, p ->
            val fl = frame; val out = ArrayList<Cp>(); val s0 = 0.15f + p("size") * 0.5f
            for (k in 0 until i("count")) {
                val layer = 1 + (hash(k, 1) * 3).toInt(); val z = 3f - layer
                val y = fl.top - fl.height() * 0.2f + fr(layer * n * t + hash(k, 2)) * fl.height() * 1.4f
                val x = fl.left + fl.width() * hash(k, 3) + p("slant") * (y - fl.centerY()) * 0.5f
                out += Cp(x, y, s0 * (0.35f + 0.33f * layer), z, rot = if (p("tumble") > 0.5f) 360f * hash(k, 4) + 360f * n * t * (if (hash(k, 5) < 0.5f) -1 else 1) else -p("slant") * 27f, feet = false, layer = 4 - layer)
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.FLOATING_COPIES, "Floating copies", D,
        "Copies drift up behind the element like balloons, swaying, far ones small and hazy.",
        listOf(n("count", "Copies", 3, 40, 12, TrackHint.PLAIN), size("Copy size", 0.35f), fogAmt(0.5f), speed("Rises / loop", 1, 4, 1), seed(), ch("dir", "Drifting", 0, "Up", "Down")),
        draw { c, p ->
            val fl = frame; val out = ArrayList<Cp>(); val s0 = 0.12f + p("size") * 0.45f
            for (k in 0 until i("count")) {
                val d = hash(k, 1); val way = fr(n * t + hash(k, 2)) * fl.height() * 1.4f
                val y = if (i("dir") == 0) fl.bottom + fl.height() * 0.2f - way else fl.top - fl.height() * 0.2f + way
                val x = fl.left + fl.width() * hash(k, 3) + sin(TAU * (n * 2 * t + hash(k, 4))) * fl.width() * 0.03f
                out += Cp(x, y, s0 * (0.4f + 0.6f * d), 1f - d, rot = 8f * osc(n * 2, hash(k, 5)), feet = false, layer = bin(1f - d))
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.CONGA_LINE, "Conga line", D,
        "Copies follow the element in a winding conga line that snakes back across the frame, each one a beat behind.",
        listOf(n("count", "Copies", 2, 14, 6, TrackHint.PLAIN), f("curve", "Winding", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("shrink", "Smaller behind", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Dances / loop", 1, 6, 2), ch("side", "Trails to", 0, "The left", "The right"), f("gap", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val nk = i("count"); val gap = bounds.width() * 0.65f * (0.5f + p("gap")) * (if (i("side") == 0) 1f else -1f); val amp = bounds.height() * 0.3f * p("curve")
            for (j in nk downTo 1) {
                if (!own(j)) continue
                val s = 1f - p("shrink") * 0.7f * j / nk
                val x = bounds.centerX() - j * gap * (0.6f + 0.4f * s); val y = bounds.bottom + sin(TAU * (j * 0.15f)) * amp - (1f - s) * amp
                val hop = max(0f, sin(TAU * (n * t - j * 0.125f))) * bounds.height() * 0.06f
                copyOn(c, p, x, y - hop, s, rot = 8f * sin(TAU * (n * t - j * 0.125f)))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.TOTEM_STACK, "Totem stack", D,
        "Copies stack on top of each other above the element in a wobbly tower that sways from the bottom up.",
        listOf(n("count", "Copies", 1, 8, 3, TrackHint.PLAIN), f("shrink", "Smaller up", 0f, 1f, 0.3f, TrackHint.WIDTH), f("sway", "Sway", 0f, 1f, 0.4f, TrackHint.ANGLE), speed("Sways / loop", 0, 6, 1), b("mirror", "Mirror every other", false)),
        draw { c, p ->
            var y = bounds.top; var s = 1f; var x = bounds.centerX(); var ang = 0f
            lay(c, p)
            for (j in 1..i("count")) {
                s *= 1f - p("shrink") * 0.25f
                ang += (if (sp == 0) 0f else osc(n, j * 0.08f)) * p("sway") * 6f
                x += sin(Math.toRadians(ang.toDouble()).toFloat()) * bounds.height() * s
                if (own(j)) copyOn(c, p, x, y + bounds.height() * s * 0.05f, s, ang, flip = p("mirror") > 0.5f && j % 2 == 1)
                y -= bounds.height() * s * 0.9f
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.SIZE_LINEUP, "Size line-up", D,
        "Copies line up beside the element from big to tiny, like a family photo, each giving a little hop in turn.",
        listOf(n("count", "Copies", 1, 10, 4, TrackHint.PLAIN), f("shrink", "Step", 0f, 1f, 0.35f, TrackHint.WIDTH), ch("side", "Side", 0, "Right", "Left", "Both"), speed("Hops / loop", 0, 6, 1), f("gap", "Space between", -0.5f, 1f, 0f, TrackHint.WIDTH), f("fade", "Fades out", 0f, 1f, 0f, TrackHint.OPACITY), ch("move", "Movement", 0, "Hop", "Sway", "Stretch")),
        draw { c, p ->
            val nk = i("count"); val st = 0.08f + p("shrink") * 0.2f; val side = i("side")
            for (dir in if (side == 2) intArrayOf(-1, 1) else intArrayOf(if (side == 0) 1 else -1)) {
                var x = bounds.centerX() + dir * bounds.width() * 0.5f
                for (j in 1..nk) {
                    val s = max(0.08f, 1f - st * j)
                    x += dir * bounds.width() * s * (0.55f + p("gap"))
                    val wave = if (sp == 0) 0f else sin(TAU * (n * t - j.toFloat() / (nk + 1))); val a = 1f - p("fade") * j / (nk + 1f)
                    val hop = if (sp == 0) 0f else max(0f, sin(TAU * (n * t - j.toFloat() / (nk + 1)))) * bounds.height() * 0.1f * s
                    if (own(j)) when (i("move")) {
                        0 -> copyOn(c, p, x, bounds.bottom - hop, s, alpha = a)
                        1 -> copyOn(c, p, x, bounds.bottom, s, rot = 14f * wave, alpha = a)
                        else -> copyOn(c, p, x, bounds.bottom, s, alpha = a, sy = 1f + 0.22f * wave)
                    }
                    x += dir * bounds.width() * s * 0.5f
                }
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.INFINITE_MIRRORS, "Infinite mirrors", D,
        "Two mirrors face each other: the element repeats left and right forever, every other one flipped, fading into green glass.",
        listOf(n("count", "Reflections", 2, 12, 6, TrackHint.PLAIN), f("shrink", "Shrink", 0f, 1f, 0.3f, TrackHint.WIDTH), fogAmt(0.6f), speed("Sways / loop", 0, 4, 1), ch("axis", "Mirrors", 0, "Left and right", "Above and below", "All four")),
        draw { c, p ->
            val nk = i("count"); val k = 0.05f + p("shrink") * 0.3f
            val axis = i("axis")
            if (axis != 0) for (j in nk downTo 1) for (side in intArrayOf(-1, 1)) {
                if (!own(j)) continue
                var y = bounds.centerY()
                for (q in 1..j) y += side * bounds.height() * pk(q - 0.5f, k)
                val sw = if (sp == 0) 0f else osc(n) * bounds.height() * 0.04f * j
                copy(c, p, bounds.centerX(), y + sw * side, pk(j.toFloat(), k), sy = if (j % 2 == 1) -1f else 1f, cm = depthCm(col("fog"), j.toFloat() / nk, p("fogK")))
            }
            if (axis != 1) for (j in nk downTo 1) for (side in intArrayOf(-1, 1)) {
                if (!own(j)) continue
                val s = pk(j.toFloat(), k); var x = bounds.centerX()
                for (q in 1..j) x += side * bounds.width() * pk(q - 0.5f, k)
                val sw = if (sp == 0) 0f else osc(n) * bounds.width() * 0.04f * j
                copy(c, p, x + sw * side, bounds.centerY() + (1f - s) * bounds.height() * 0.1f, s, flip = j % 2 == 1, cm = depthCm(col("fog"), j.toFloat() / nk, p("fogK")))
            }
            lay(c, p); true
        },
        colors = listOf(col("fog", "Glass color", 0xFF2F6B55)), clip = false,
    )
    fx(
        EffectType.CLONE_BURST, "Clone burst", D,
        "Copies burst out of the element in every direction, spinning, then get pulled back in.",
        listOf(n("count", "Copies", 3, 20, 8, TrackHint.PLAIN), f("dist", "Distance", 0f, 1f, 0.6f, TrackHint.WIDTH), speed("Bursts / loop", 1, 4, 1), f("twist", "Twist", -1f, 1f, 0f, TrackHint.ANGLE), size("Copy size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val q = fr(n * t); val e = sin(PIF * q); val dist = rad * (0.8f + p("dist") * 2.2f) * e
            for (k in 0 until nk) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val a = TAU * k / nk + 0.3f + p("twist") * TAU * 0.5f * q
                copy(c, p, cx + cos(a) * dist, cy + sin(a) * dist, (0.25f + 0.45f * (1f - e)) * lerp(0.5f + p("size"), 1f, 1f - e), rot = 360f * q * (if (k % 2 == 0) 1 else -1), alpha = 0.9f)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.FERRIS_WHEEL, "Ferris wheel", D,
        "Copies ride the gondolas of a big turning wheel behind the element, always staying upright.",
        listOf(n("count", "Gondolas", 4, 16, 8, TrackHint.PLAIN), f("dist", "Wheel size", 0f, 1f, 0.6f, TrackHint.WIDTH), speed("Turns / loop", -3, 3, 1), lineW(), lineSoft(), size("Gondola size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val r = fmin * (0.2f + p("dist") * 0.25f); val wx = cx; val wy = cy - r * 0.1f; val wc = col("wheel")
            if (own(0)) {
            stroke(p, wc, max(1f, r * 0.025f))
            c.drawCircle(wx, wy, r, p)
            for (k in 0 until nk) { val a = TAU * (k.toFloat() / nk + sp * t); c.drawLine(wx, wy, wx + cos(a) * r, wy + sin(a) * r, p) }
            c.drawLine(wx, wy, wx - r * 0.6f, wy + r * 1.3f, p); c.drawLine(wx, wy, wx + r * 0.6f, wy + r * 1.3f, p)
            }
            for (k in 0 until nk) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val a = TAU * (k.toFloat() / nk + sp * t)
                val gx = wx + cos(a) * r; val gy = wy + sin(a) * r
                copy(c, p, gx, gy + r * 0.12f, 0.28f * (0.5f + p("size")), rot = 4f * osc(n * 2, k * 0.1f))
            }
            lay(c, p); true
        },
        colors = listOf(col("wheel", "Wheel", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.STARBURST_COPIES, "Copy starburst", D,
        "Lines of copies shoot out from the element like rays of a star, shrinking toward the tips and turning slowly.",
        listOf(n("rays", "Rays", 3, 12, 6, TrackHint.PLAIN), n("count", "Per ray", 1, 6, 3, TrackHint.PLAIN), speed("Turns / loop", -3, 3, 1), size("Copy size", 0.5f), f("twist", "Twist", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val nr = i("rays"); val nk = i("count")
            for (j in nk downTo 1) for (r in 0 until nr) {
                if (!own(j)) continue
                val a = TAU * (r.toFloat() / nr + sp * t / nr) + p("twist") * j * 0.35f; val d = rad * (0.8f + j * 0.75f)
                val pul = 1f + 0.12f * sin(TAU * (2 * t - j * 0.15f))
                copy(c, p, cx + cos(a) * d * pul, cy + sin(a) * d * pul, 0.6f * pk(j.toFloat(), 0.7f) * (0.5f + p("size")), rot = Math.toDegrees(a.toDouble()).toFloat() + 90f)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.HEX_COPIES, "Hex grid copies", D,
        "Copies tile the frame in a honeycomb, each pulsing in a ripple that spreads out from the element.",
        listOf(size("Copy size", 0.35f), f("pulse", "Pulse", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Ripples / loop", 0, 6, 1), f("gap", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH), ch("dir", "Ripples", 0, "Outward", "Across", "Downward")),
        draw { c, p ->
            val fl = frame; val s = 0.15f + p("size") * 0.45f; val dx = bounds.width() * s * 1.2f * (0.5f + p("gap")); val dy = dx * 0.87f
            if (dx < 3f) return@draw false
            if (!own(1)) { lay(c, p); return@draw true }
            val ny = (fl.height() / dy).toInt() + 2; val nx = (fl.width() / dx).toInt() + 2
            for (j in -1..ny) for (k in -1..nx) {
                val x = fl.left + k * dx + (if (j % 2 == 0) 0f else dx / 2f); val y = fl.top + j * dy
                val d = when (i("dir")) { 1 -> (x - cx) / fmin; 2 -> (y - cy) / fmin; else -> hypot17(x - cx, y - cy) / fmin }
                val pu = if (sp == 0) 1f else 1f + p("pulse") * 0.35f * sin(TAU * (n * t - d * 1.5f))
                copy(c, p, x, y, s * pu, alpha = 0.85f)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.CHECKER_COPIES, "Checker copies", D,
        "The frame fills with a checkerboard of copies: plain ones and flipped, tinted ones, sliding diagonally.",
        listOf(size("Copy size", 0.35f), speed("Slides / loop", -4, 4, 1), ch("dir", "Slides", 0, "Diagonally", "Sideways", "Up and down")),
        draw { c, p ->
            val fl = frame; val s = 0.15f + p("size") * 0.45f; val g = max(bounds.width(), bounds.height()) * s * 1.15f
            if (g < 3f) return@draw false
            if (!own(1)) { lay(c, p); return@draw true }
            val off = shift(2, g * 2f) - g
            val nx = (fl.width() / g).toInt() + 3; val ny = (fl.height() / g).toInt() + 3
            for (j in -2..ny) for (k in -2..nx) {
                val dir = i("dir")
                val x = fl.left + k * g + (if (dir == 2) -g else off); val y = fl.top + j * g + (if (dir == 1) -g else off)
                val odd = (j + k) and 1 == 1
                copy(c, p, x, y, s, flip = odd, cm = if (odd) tintMx(col("tint"), 0.7f) else null, alpha = 0.9f)
            }
            lay(c, p); true
        },
        colors = listOf(col("tint", "Tint", 0xFFFF5FA2)), clip = false,
    )
    fx(
        EffectType.DEPTH_SCATTER, "Depth field", D,
        "Copies float at all depths around the element and slowly drift toward you, growing as they come close and fading past.",
        listOf(n("count", "Copies", 4, 50, 18, TrackHint.PLAIN), fogAmt(0.6f), speed("Drifts / loop", 1, 4, 1), seed(), ch("dir", "Drifting", 0, "Toward you", "Away")),
        draw { c, p ->
            val fl = frame; val out = ArrayList<Cp>()
            for (k in 0 until i("count")) {
                val near = fr(n * t + hash(k, 1)); val z = 4f * (if (i("dir") == 0) 1f - near else near); val s = 0.9f * pk(z, 1f)
                val ax = (hash(k, 2) - 0.5f) * fl.width() * 1.3f; val ay = (hash(k, 3) - 0.5f) * fl.height() * 1.3f
                out += Cp(fl.centerX() + ax * s * 1.5f, fl.centerY() + ay * s * 1.5f, s, z, rot = 30f * (hash(k, 4) - 0.5f), a = cl(z * 3f) * cl((4f - z) * 2f), feet = false, layer = k + 1)
            }
            drawCopies(c, p, out.filter { it.z > 1f }, col("fog"), p("fogK"))
            lay(c, p)
            drawCopies(c, p, out.filter { it.z <= 1f }, col("fog"), 0f); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.HYPER_FLYBY, "Hyper flyby", D,
        "Copies stream out of the middle and rush past on all sides, like stars at warp speed.",
        listOf(n("count", "Copies", 4, 50, 20, TrackHint.PLAIN), speed("Streams / loop", 1, 6, 2), seed(), ch("dir", "Streams", 0, "Outward", "Inward"), f("swirl", "Swirl", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                if (!own(k + 1)) continue
                val life = fr(n * t + hash(k, 1)); val q = if (i("dir") == 0) life else 1f - life; val z = q * q
                val a = TAU * hash(k, 2) + p("swirl") * z * PIF; val d = fmin * (0.05f + 0.9f * z)
                copy(c, p, fl.centerX() + cos(a) * d, fl.centerY() + sin(a) * d, 0.05f + 0.7f * z, rot = Math.toDegrees(a.toDouble()).toFloat(), alpha = cl(q * 4f) * cl((1f - q) * 6f))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.FORMATION_MORPH, "Formation change", D,
        "A troupe of copies glides from a circle into a line, into a grid and back, like a marching band forming shapes.",
        listOf(n("count", "Copies", 4, 25, 12, TrackHint.PLAIN), size("Copy size", 0.3f), speed("Changes / loop", 1, 4, 1), ch("set", "Shapes", 0, "Circle, line, grid", "Heart, star, V")),
        draw { c, p ->
            val nk = i("count"); val fl = frame; val s = 0.12f + p("size") * 0.35f
            val ph = fr(n * t) * 3f; val stage = floor(ph).toInt(); val e = sm(0.2f, 0.8f, ph - stage)
            val fancy = i("set") == 1
            fun pos(form: Int, k: Int): Pair<Float, Float> = if (fancy) when (form % 3) {
                0 -> {
                    val a = TAU * k / nk; val u3 = sin(a)
                    fl.centerX() + u3 * u3 * u3 * fmin * 0.4f to fl.centerY() - (13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)) / 15f * fmin * 0.38f
                }
                1 -> {
                    val side = k * 10f / nk; val j = side.toInt(); val part = side - j
                    fun corner(c: Int): Pair<Float, Float> { val a = TAU * c / 10f - PIF / 2f; val len = fmin * (if (c % 2 == 0) 0.42f else 0.18f); return fl.centerX() + cos(a) * len to fl.centerY() + sin(a) * len }
                    val from = corner(j); val to = corner(j + 1)
                    lerp(from.first, to.first, part) to lerp(from.second, to.second, part)
                }
                else -> { val f = if (nk > 1) k.toFloat() / (nk - 1) - 0.5f else 0f; fl.centerX() + f * fmin * 0.85f to fl.centerY() + fmin * (0.25f - abs(f) * 0.9f) }
            } else when (form % 3) {
                0 -> { val a = TAU * k / nk; fl.centerX() + cos(a) * fmin * 0.38f to fl.centerY() + sin(a) * fmin * 0.38f }
                1 -> fl.left + fl.width() * (k + 0.5f) / nk to fl.centerY() + fmin * 0.3f
                else -> { val cols = kotlin.math.ceil(sqrt(nk.toFloat())).toInt(); fl.centerX() + (k % cols - (cols - 1) / 2f) * fmin * 0.7f / cols to fl.centerY() + (k / cols - (cols - 1) / 2f) * fmin * 0.7f / cols }
            }
            for (k in 0 until nk) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val a = pos(stage, k); val b = pos(stage + 1, k)
                copy(c, p, lerp(a.first, b.first, e), lerp(a.second, b.second, e), s)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.ECHO_LADDER, "Echo ladder", D,
        "Copies step back and up behind the element, each one showing it a moment earlier, smaller further back.",
        listOf(n("count", "Copies", 1, 10, 5, TrackHint.PLAIN), f("lag", "Delay", 0f, 1f, 0.3f, TrackHint.WIDTH), f("offset", "Step", 0f, 1f, 0.4f, TrackHint.WIDTH), fogAmt(0.5f), ch("side", "Steps", 0, "Up and right", "Up and left", "Down and right", "Down and left")),
        draw { c, p ->
            val nk = i("count"); val lag = 0.02f + p("lag") * 0.1f; val stp = bounds.width() * (0.1f + p("offset") * 0.4f)
            for (j in nk downTo 1) {
                if (!own(j)) continue
                val s = pk(j.toFloat(), 0.18f)
                val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                pt.colorFilter = android.graphics.ColorMatrixColorFilter(fogCm(col("fog"), p("fogK") * j / nk))
                c.save()
                c.translate(j * stp * (if (i("side") % 2 == 0) 1f else -1f), -j * stp * 0.6f * (if (i("side") < 2) 1f else -1f)); c.scale(s, s, cx, bounds.bottom)
                drawAt(c, pt, t - j * lag)
                c.restore()
            }
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.TIME_RING, "Time ring", D,
        "Small copies circle the element, each showing it at another moment of the loop, so its motion runs around the ring.",
        listOf(n("count", "Copies", 3, 16, 8, TrackHint.PLAIN), size("Copy size", 0.3f), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Turns / loop", -3, 3, 1), f("tilt", "Tilt", 0f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val s = 0.15f + p("size") * 0.4f; val d = rad * (1f + p("dist") * 1.5f)
            for (k in 0 until nk) {
                if (!own(k + 1)) continue
                val a = TAU * (k.toFloat() / nk + sp * t) - PIF / 2f
                val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                c.save()
                c.translate(cos(a) * d, sin(a) * d * (1f - 0.85f * p("tilt"))); c.scale(s, s, cx, cy)
                drawAt(c, pt, t + k.toFloat() / nk)
                c.restore()
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.SHADOW_CLONES, "Shadow clones", D,
        "Dark copies pop up on both sides of the element, flicker in and out and swap places, like ninja shadow clones.",
        listOf(n("count", "Clones / side", 1, 4, 2, TrackHint.PLAIN), f("gap", "Spacing", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Flickers / loop", 1, 8, 2), seed(), b("mirror", "Mirror the left side", false)),
        draw { c, p ->
            val nk = i("count"); val gap = bounds.width() * (0.6f + p("gap") * 0.8f); val sc = col("color")
            for (side in intArrayOf(-1, 1)) for (j in nk downTo 1) {
                if (!own(j)) continue
                val q = fr(n * t + hash(j, side + 3)); val on = sm(0f, 0.1f, q) * (1f - sm(0.75f, 0.9f, q))
                copyOn(c, p, bounds.centerX() + side * j * gap, bounds.bottom, 1f - 0.08f * j, alpha = 0.85f * on, cm = solidCm(sc, 0.3f), flip = p("mirror") > 0.5f && side < 0)
            }
            lay(c, p); true
        },
        colors = listOf(col("color", "Shadow color", 0xFF2A1F3D)), clip = false,
    )
    fx(
        EffectType.RAINBOW_COPIES, "Rainbow copies", D,
        "A row of copies in every color of the rainbow, the colors running down the line while they bob.",
        listOf(n("count", "Copies", 2, 12, 6, TrackHint.PLAIN), size("Copy size", 0.45f), speed("Cycles / loop", 0, 4, 1), f("lift", "Height", 0f, 1f, 0.15f, TrackHint.HEIGHT), f("wave", "Bob height", 0f, 1f, 0.5f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nk = i("count"); val s = 0.2f + p("size") * 0.6f; val fl = frame
            for (k in 0 until nk) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val x = fl.left + fl.width() * (k + 0.5f) / nk
                val hue = 360f * (k.toFloat() / nk + sp * t)
                copy(c, p, x, fl.bottom - fl.height() * p("lift") + bounds.height() * s * 0.1f * osc(2, k * 0.12f) * (2f * p("wave")), s, cm = hueCm(hue))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.SNAKE_CHAIN, "Snake chain", D,
        "A chain of ever smaller copies follows the element's path around a loop, like the tail of a snake.",
        listOf(n("count", "Copies", 2, 20, 8, TrackHint.PLAIN), ch("path", "Path", 0, "Circle", "Figure 8", "Wave", "Square", "Heart"), f("dist", "Path size", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Laps / loop", -3, 3, 1), f("gap", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val nk = i("count"); val r = fmin * (0.15f + p("dist") * 0.25f)
            fun at(q: Float): Pair<Float, Float> { val a = TAU * q
                return when (i("path")) { 1 -> cx + sin(a) * r * 1.3f to cy + sin(2 * a) * r * 0.6f; 2 -> cx + (fr(q) * 2f - 1f) * r * 1.6f to cy + sin(2 * a) * r * 0.4f; 3 -> { val sq = 1f / max(abs(cos(a)), abs(sin(a))); cx + cos(a) * sq * r * 0.85f to cy + sin(a) * sq * r * 0.7f }
                    4 -> { val u3 = sin(a); cx + u3 * u3 * u3 * r * 1.1f to cy - (13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)) / 15f * r }
                    else -> cx + cos(a) * r to cy + sin(a) * r * 0.7f }
            }
            for (j in nk downTo 1) {
                if (!own(j)) continue
                val q = sp * t - j * 0.045f * (0.5f + p("gap")); val (x, y) = at(q)
                copy(c, p, x, y, 0.5f * (1f - 0.85f * j / (nk + 1)), alpha = 0.95f)
            }
            val (hx, hy) = at(sp * t); if (own(0)) copy(c, p, hx, hy, 0.55f); true
        },
        clip = false,
    )
    fx(
        EffectType.COPY_FLOOR, "Copy floor", D,
        "The ground is tiled with copies lying flat in perspective, running toward the horizon and scrolling under the element.",
        listOf(f("horizon", "Horizon", 0f, 1f, 0.45f, TrackHint.HEIGHT).down(), n("cols", "Across", 2, 10, 5, TrackHint.PLAIN), fogAmt(0.6f), speed("Scrolls / loop", -4, 4, 1), f("flat", "Copy height", 0.1f, 1f, 0.35f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.2f + p("horizon") * 0.6f); val nc = i("cols")
            val q = fr(sp * t)
            for (r in 14 downTo 0) {
                if (!own(r + 1)) continue
                val z = r + 1f - q; val s = pk(z, 1f)
                val y = hy + (fl.bottom - hy) * s * 1.2f
                if (y < hy) continue
                for (j in -nc..nc) {
                    val x = fl.centerX() + j * fl.width() / nc * s * 1.2f
                    copy(c, p, x, y, s * 0.8f * fl.width() / nc / max(1f, bounds.width()), sy = p("flat"), cm = depthCm(col("fog"), z / 14f, p("fogK")))
                }
            }
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.COPY_WALL, "Copy wall", D,
        "A wall papered with copies runs off into the distance beside the element, scrolling past like a hallway.",
        listOf(n("rows", "Rows", 1, 6, 3, TrackHint.PLAIN), ch("side", "Side", 1, "Left", "Right", "Both"), fogAmt(0.6f), speed("Scrolls / loop", -4, 4, 1)),
        draw { c, p ->
            val fl = frame; val nr = i("rows"); val walls = when (i("side")) { 0 -> floatArrayOf(-1f); 1 -> floatArrayOf(1f); else -> floatArrayOf(-1f, 1f) }; val q = fr(sp * t)
            val vx = fl.centerX(); val vy = fl.centerY()
            for (k in 16 downTo 0) for (sg in walls) {
                if (!own(k + 1)) continue
                val z = k + 1f - q; val s = pk(z, 0.5f)
                val x = vx + sg * fl.width() * 0.5f * s
                for (r in 0 until nr) {
                    val y = vy + (r - (nr - 1) / 2f) * fl.height() * 0.6f / nr * s * 2f
                    copy(c, p, x, y, s * 0.5f / nr * 3f * min(1f, fl.height() / max(1f, bounds.height()) * 0.3f), sy = 1f, cm = depthCm(col("fog"), z / 16f, p("fogK")))
                }
            }
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.BOUNCE_HOUSE, "Bounce house", D,
        "Copies bounce all over the floor at their own rhythm, squashing as they land, near ones big, far ones small.",
        listOf(n("count", "Copies", 2, 30, 10, TrackHint.PLAIN), f("height", "Bounce height", 0f, 1f, 0.5f, TrackHint.HEIGHT), fogAmt(0.4f), speed("Bounces / loop", 1, 8, 3), seed(), f("size", "Copy size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("lean", "Lean in the air", 0f, 1f, 0f, TrackHint.ANGLE), b("rainbow", "Every copy its own color", false)),
        draw { c, p ->
            val fl = frame; val out = ArrayList<Cp>(); val top = fl.top + fl.height() * 0.45f
            for (k in 0 until i("count")) {
                val d = hash(k, 1); val s = (0.2f + 0.5f * d) * p("size"); val gy = top + (fl.bottom - top) * d
                val q = fr(n * t + hash(k, 2)); val up = 4f * q * (1f - q)
                val squash = if (q < 0.08f || q > 0.92f) 0.75f else 1f
                out += Cp(fl.left + fl.width() * hash(k, 3), gy - up * bounds.height() * p("height") * s, s, 1f - d, rot = p("lean") * 45f * sin(TAU * q) * (if (k % 2 == 0) 1f else -1f), sy = squash, hue = if (i("rainbow") == 1) 30f + 300f * hash(k, 4) else 0f, layer = bin(1f - d))
            }
            drawCopies(c, p, out, col("fog"), p("fogK"), shadow = true); true
        },
        colors = listOf(fog()), clip = false,
    )
    fx(
        EffectType.CIRCLE_DANCE, "Circle dance", D,
        "Copies hold hands in a ring around the element on the ground and dance around it, hopping as they go.",
        listOf(n("count", "Dancers", 3, 14, 6, TrackHint.PLAIN), f("dist", "Ring size", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Dancer size", 0.45f), speed("Turns / loop", -3, 3, 1), f("tilt", "Tilt", 0.05f, 0.9f, 0.28f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val rx = rad * (1.1f + p("dist") * 1.4f); val ry = rx * p("tilt"); val s0 = 0.25f + p("size") * 0.5f
            val out = ArrayList<Cp>()
            for (k in 0 until nk) {
                val a = TAU * fr(k.toFloat() / nk + sp * t); val z = -sin(a)
                val hop = max(0f, sin(TAU * (4 * t + k * 0.5f))) * bounds.height() * 0.07f
                out += Cp(cx + cos(a) * rx, bounds.bottom + sin(a) * ry - hop, s0 * (1f - 0.25f * z), z + 1f, layer = k + 1)
            }
            drawCopies(c, p, out.filter { it.z > 1f }, 0xFF101018.toInt(), 0.35f, shadow = true)
            lay(c, p)
            drawCopies(c, p, out.filter { it.z <= 1f }, 0, 0f, shadow = true); true
        },
        clip = false,
    )
    fx(
        EffectType.ESCALATOR, "Escalators", D,
        "Two escalators cross behind the element: copies ride one up and the other down, smaller toward the top.",
        listOf(n("count", "Per escalator", 2, 10, 5, TrackHint.PLAIN), size("Copy size", 0.35f), speed("Rides / loop", 1, 4, 1), lineW(), lineSoft(), ch("way", "Riding", 0, "Up and down", "All up", "All down"), f("top", "Upper end", 0f, 0.8f, 0.25f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fl = frame; val nk = i("count"); val s0 = 0.18f + p("size") * 0.4f; val rail = col("rail")
            for (side in intArrayOf(-1, 1)) {
                val x0 = fl.centerX() + side * fl.width() * 0.35f; val x1 = fl.centerX() - side * fl.width() * 0.05f
                val y0 = fl.bottom; val y1 = fl.top + fl.height() * p("top")
                stroke(p, rail, max(2f, fmin * 0.02f)); c.drawLine(x0, y0, x1, y1, p)
                for (k in 0 until nk) {
                    var q = fr(n * t + k.toFloat() / nk); if (if (i("way") == 0) side < 0 else i("way") == 2) q = 1f - q
                    copyOn(c, p, lerp(x0, x1, q), lerp(y0, y1, q) - fmin * 0.01f, s0 * (1f - 0.4f * q), cm = fogCm(col("fog"), q * 0.4f))
                }
            }
            lay(c, p); true
        },
        colors = listOf(col("rail", "Rails", 0xFF5C6270), fog()), clip = false,
    )
    fx(
        EffectType.TUMBLE_COPIES, "Tumbling copies", D,
        "Copies tumble end over end across the frame at different depths, the near ones big and quick.",
        listOf(n("count", "Copies", 2, 30, 9, TrackHint.PLAIN), ch("dir", "Going", 0, "Right", "Left", "Down", "Up"), fogAmt(0.5f), speed("Passes / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val fl = frame; val sg = if (i("dir") == 0 || i("dir") == 2) 1f else -1f; val out = ArrayList<Cp>()
            for (k in 0 until i("count")) {
                val layer = 1 + (hash(k, 1) * 3).toInt(); val q = fr(layer * n * t + hash(k, 2))
                var x = if (sg > 0) lerp(fl.left - fl.width() * 0.2f, fl.right + fl.width() * 0.2f, q) else lerp(fl.right + fl.width() * 0.2f, fl.left - fl.width() * 0.2f, q)
                var y = fl.top + fl.height() * (0.15f + 0.7f * hash(k, 3))
                if (i("dir") >= 2) {
                    x = fl.left + fl.width() * (0.15f + 0.7f * hash(k, 3))
                    val a = fl.top - fl.height() * 0.2f; val b = fl.bottom + fl.height() * 0.2f
                    y = if (i("dir") == 2) lerp(a, b, q) else lerp(b, a, q)
                }
                out += Cp(x, y, 0.12f * layer + 0.05f, 3f - layer, rot = sg * 360f * q * layer, feet = false, layer = 4 - layer)
            }
            drawCopies(c, p, out, col("fog"), p("fogK"))
            lay(c, p); true
        },
        colors = listOf(fog()), clip = false,
    )
}

fun hypot17(x: Float, y: Float) = sqrt(x * x + y * y)
