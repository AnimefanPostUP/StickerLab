package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The camera moves of [camera1Fx] as one per-frame pose, shared by the CPU warp and its GPU port
 * ([GpuWarpsExt5]) so both move the same way.
 *
 * A pose is a 3×3 homography from screen to scene in units of `rad` around the anchor
 * (`n = (p − ctr) / rad`, `q = M·(n, 1)`, scene = `ctr + rad · q.xy / q.z`; `q.z < 0.05` shows
 * nothing), plus three extras for the moves that are not a plain projective transform
 * (Hitchcock zoom, dolly parallax, underwater drift). Packed as 12 floats: M row by row, e0, e1, e2.
 *
 * The forward camera (scene → screen) is: zoom `z` (x also squeezed by `sx`, y by `sy`), roll `r`,
 * shift `(tx, ty)` (screen, rad units; +ty moves the picture down), then a perspective tilt
 * `(kx, ky)` (ky < 0 stretches the top, ky > 0 the bottom).
 */
object Cam1 {
    const val PLAIN = 0
    const val HITCH = 1
    const val PARALLAX = 2
    const val WATER = 3

    /** Which extra per-pixel step a move uses (the GPU body adds the same). */
    fun extraOf(type: EffectType) = when (type) {
        EffectType.HITCHCOCK_ZOOM -> HITCH
        EffectType.DOLLY_PARALLAX -> PARALLAX
        EffectType.UNDERWATER_DRIFT -> WATER
        else -> PLAIN
    }

    /** Smootherstep of [v] clamped to 0..1: starts and stops gently, like a filmed move. */
    private fun ss(v: Float): Float { val k = v.coerceIn(0f, 1f); return k * k * k * (k * (k * 6f - 15f) + 10f) }

    /** Out, rest for [hold] of the cycle, and back: 0 at q = 0 and q = 1. */
    private fun trip(q: Float, hold: Float): Float {
        val hd = hold.coerceIn(0f, 0.9f); val a = (1f - hd) * 0.5f
        return if (q < a) ss(q / a) else if (q < a + hd) 1f else ss((1f - q) / a)
    }

    /** A long move out and a [back]-long ease back: 0 at q = 0 and q = 1. */
    private fun ramp(q: Float, back: Float): Float {
        val b = back.coerceIn(0.05f, 0.5f)
        return if (q < 1f - b) ss(q / (1f - b)) else ss((1f - q) / b)
    }

    /** A damped step 0 → 1 that overshoots once and settles (1 from v = 1 on). */
    private fun spring(v: Float): Float {
        if (v <= 0f) return 0f
        if (v >= 1f) return 1f
        return 1f - exp(-8f * v) * (cos(14f * v) + 0.5714286f * sin(14f * v))
    }

    private fun springVel(v: Float): Float = if (v <= 0f || v >= 1f) 0f else 18.571428f * exp(-8f * v) * sin(14f * v)

    private fun rads(deg: Float) = deg * (PIF / 180f)

    /** Fills [out] (12 floats) with the pose of [type] at [g]'s time and settings. */
    fun pose(type: EffectType, g: Gx, out: FloatArray) {
        var z = 1f; var sx = 1f; var sy = 1f; var r = 0f; var tx = 0f; var ty = 0f; var kx = 0f; var ky = 0f
        var e0 = 0f; var e1 = 0f; var e2 = 0f
        val a = g.amt.coerceIn(0f, 1f)
        val n = g.n
        val q = g.fr(n * g.t)
        val ph = TAU * n * g.t
        fun hs(k: Int) = g.hash(k, 977) * 10f
        when (type) {
            EffectType.CRANE_UP -> {
                val e = trip(q, g.p("hold"))
                ty = 0.55f * a * e; ky = 0.3f * a * e; z = 1f - 0.1f * a * e + 0.6f * g.p("zoom") * e
                r = rads(g.p("roll")) * e
            }
            EffectType.CRANE_DOWN -> {
                val e = trip(q, g.p("hold"))
                ty = -0.4f * a * e; ky = -0.22f * a * e; z = 1f + 0.3f * a * e
                tx = 0.5f * g.p("side") * e; r = rads(g.p("roll")) * e
            }
            EffectType.ORBIT_SHOT -> {
                val th = TAU * g.sp * g.t; val s = sin(th); val c = cos(th)
                if (g.i("axis") == 0) {
                    kx = 0.3f * a * s; tx = -0.35f * a * s; sx = 1f - 0.12f * a * s * s
                    ty = 0.05f * a * (1f - c); ky = 0.3f * g.p("height")
                } else {
                    ky = 0.3f * a * s; ty = -0.35f * a * s; sy = 1f - 0.12f * a * s * s
                    tx = 0.05f * a * (1f - c)
                }
                val sides = g.p("sides")
                if (g.i("axis") == 0) kx *= sides else ky *= sides
                r = 0.03f * a * s + rads(g.p("bank")) * s; z = 1f + 0.06f * a * (1f - c) + 0.3f * g.p("near") * (1f - c)
            }
            EffectType.PUSH_IN_SLOW -> {
                val e = ramp(q, g.p("back")); val an = rads(g.p("angle"))
                val sway = g.p("sway")
                z = 1f + 0.45f * a * e; r = 0.01f * a * e + rads(g.p("roll")) * e
                tx = cos(an) * 0.08f * a * e + 0.015f * a * sin(ph) * sway
                ty = sin(an) * 0.08f * a * e + 0.012f * a * sin(2f * ph + 1f) * sway
            }
            EffectType.PULL_BACK_REVEAL -> {
                val e = ramp(q, g.p("back"))
                z = (1f + 1.1f * a) * (1f - e) + (1f - 0.15f * a) * e
                val an = rads(g.p("angle")); val off = 0.8f * g.p("aside") * (1f - e)
                r = 0.04f * a * (1f - e) + rads(g.p("roll")) * (1f - e); ty = -0.05f * a * e + sin(an) * off; tx = cos(an) * off
            }
            EffectType.TRUCK_SHOT -> {
                val an = rads(g.p("angle")); val d = 0.5f * a * sin(ph); val v = cos(ph)
                tx = cos(an) * d; ty = sin(an) * d; val bank = g.p("bank"); r = 0.05f * a * v * bank; kx = 0.06f * a * v * bank
                z = 1f + 0.6f * g.p("push") * v * v
            }
            EffectType.PEDESTAL_RISE -> {
                val e = trip(q, g.p("hold")); val d = 0.6f * a * e; val an = rads(g.p("slant"))
                tx = sin(an) * d; ty = cos(an) * d; z = 1f + 0.6f * g.p("zoom") * e
            }
            EffectType.TILT_UP_REVEAL -> {
                val e = trip(q, g.p("hold"))
                val an = rads(g.p("angle")); val d = 0.4f * a * e; val k = -0.35f * a * e * g.p("persp")
                tx = -sin(an) * d; ty = cos(an) * d; kx = -sin(an) * k; ky = cos(an) * k; z = 1f + 0.05f * a * e
            }
            EffectType.PAN_AND_SCAN -> {
                val an = rads(g.p("angle")); val ca = cos(an); val sa = sin(an)
                z = 1f + 0.8f * a
                val s = (z - 1f) * 0.9f; val pos = sin(ph); val cr = 0.25f * g.p("cross") * sin(2f * ph + 0.7f)
                r = rads(g.p("roll")) * pos
                tx = -(ca * pos - sa * cr) * s; ty = -(sa * pos + ca * cr) * s
            }
            EffectType.RACK_ZOOM -> {
                val sn = g.p("snap").coerceIn(0.03f, 0.4f)
                val env = if (q < sn) { val v = 1f - q / sn; 1f - v * v * v } else 1f - ss((q - sn) / (1f - sn))
                z = 1f + 0.7f * a * env
                if (g.i("way") == 1) z = 1f / z
                r = rads(g.p("roll")) * env
            }
            EffectType.HITCHCOCK_ZOOM -> {
                val e = trip(q, g.p("hold"))
                e0 = (if (g.i("way") == 0) 0.6f else -0.45f) * a * e; e1 = g.p("reach")
                z = 1f + 0.6f * g.p("zoom") * e
            }
            EffectType.SNAP_ZOOM_PUNCH -> {
                val at = 0.035f
                val env = if (q < at) { val v = 1f - q / at; 1f - v * v } else { val v = (q - at) / (1f - at); exp(-7f * v) * cos(9f * v) * (1f - v) }
                z = 1f + 0.4f * a * env
                if (g.i("way") == 1) z = 1f / z.coerceAtLeast(0.2f)
                r = 0.04f * a * env * (g.hash(g.step(n), 7) - 0.5f) * g.p("twist")
            }
            EffectType.ROLL_REVEAL -> {
                if (g.sp != 0) {
                    val hd = g.p("hold").coerceIn(0f, 0.9f)
                    val e = if (q < 1f - hd) ss(q / (1f - hd)) else 1f
                    r = (if (g.sp < 0) -TAU else TAU) * e * g.i("turns").coerceAtLeast(1)
                    z = 1f + (if (g.i("way") == 0) 0.25f else -0.4f) * a * sin(PIF * e)
                }
            }
            EffectType.DUTCH_HOLD -> {
                val b = 0.5f - 0.5f * cos(ph)
                r = rads(g.p("tilt")) + 0.012f * a * sin(ph) + rads(g.p("rock")) * sin(ph)
                z = 1f + 0.05f * a * b + g.p("zoom"); ty = -0.02f * a * b
            }
            EffectType.HANDHELD_RUN -> {
                val st = PIF * 2f * n * g.t; val sw = sin(st)
                ty = 0.09f * a * (0.6366f - abs(sw)) * g.p("bounce") + 0.04f * a * g.tnoise(7 * n, hs(3))
                tx = 0.06f * a * sw + 0.05f * a * g.tnoise(5 * n, hs(2))
                r = (0.035f * a * sw + 0.03f * a * g.tnoise(3 * n, hs(1))) * g.p("roll")
                z = 1f + 0.02f * a * g.tnoise(2 * n, hs(4))
            }
            EffectType.STEADICAM_FLOAT -> {
                val mx = 0.12f * a * sin(ph) + 0.02f * a * g.tnoise(2 * n, hs(1))
                val my = 0.04f * a * sin(2f * ph + 0.8f) + 0.015f * a * g.tnoise(3 * n, hs(2))
                val an = rads(g.p("angle")); val ca = cos(an); val sa = sin(an)
                tx = mx * ca - my * sa; ty = mx * sa + my * ca
                r = 0.025f * a * sin(ph - 0.9f) * g.p("roll"); z = 1f + 0.025f * a * cos(ph)
            }
            EffectType.DRONE_RISE_SPIN -> {
                val e = trip(q, g.p("hold"))
                r = rads(g.p("spin")) * e; z = 1f - 0.4f * a * e; ty = 0.15f * a * e
                tx = 0.015f * a * sin(3f * ph) * e * g.p("wind"); ky = 0.35f * g.p("persp") * e
            }
            EffectType.DOLLY_PARALLAX -> {
                e0 = 0.45f * a * sin(ph); e1 = if (g.i("near") == 0) 0f else 1f; e2 = rads(g.p("angle"))
                r = rads(g.p("bank")) * cos(ph)
            }
            EffectType.SHOULDER_CAM -> {
                val b = sin(ph)
                val bob = g.p("bob")
                ty = 0.035f * a * b * bob + 0.015f * a * g.tnoise(3 * n, hs(1)); z = 1f + 0.02f * a * b * bob
                r = (0.04f * a * g.tnoise(n, hs(2)) + 0.01f * a * g.tnoise(4 * n, hs(3))) * g.p("roll")
                tx = 0.05f * a * g.tnoise(n, hs(4)) + 0.01f * a * g.tnoise(6 * n, hs(5))
            }
            EffectType.CAR_RUMBLE -> {
                val v = g.i("rumble").coerceIn(1, 200); val t = g.t
                val vib = 0.6f * sin(TAU * v * t) + 0.4f * sin(TAU * (2 * v + 3) * t + 1f)
                ty = 0.014f * a * vib; tx = 0.004f * a * sin(TAU * (v + 5) * t)
                if (g.sp > 0) {
                    val idx = g.step(g.sp); val j = exp(-9f * q) * sin(q * 30f) * (1f - q) * g.p("jolt")
                    ty += 0.12f * a * (0.6f + 0.4f * g.hash(idx, 11)) * j
                    r = 0.02f * a * j * (g.hash(idx, 12) * 2f - 1f); z = 1f + 0.02f * a * abs(j)
                }
                val sway = g.p("sway") * sin(ph)
                tx += 0.1f * sway; r += 0.05f * sway
            }
            EffectType.GIMBAL_WHIP -> {
                val an = rads(g.p("angle")); val sn = g.p("snap").coerceIn(0.15f, 0.9f)
                val first = q < 0.5f; val v = (if (first) q * 2f else q * 2f - 1f) / sn
                val pos = if (first) spring(v) else 1f - spring(v)
                val vel = springVel(v) * (if (first) 1f else -1f)
                val d = 0.8f * a * (pos - 0.5f)
                tx = -cos(an) * d; ty = -sin(an) * d
                r = 0.006f * a * vel * g.p("roll"); kx = 0.01f * a * vel * cos(an)
                z = 1f + 0.05f * g.p("zoom") * abs(vel)
            }
            EffectType.SLINGSHOT_CAM -> {
                val back = 0.3f * a * g.p("pull")
                z = if (q < 0.45f) 1f - back * ss(q / 0.45f)
                else if (q < 0.58f) { val l = (q - 0.45f) / 0.13f; 1f - back + (0.75f * a + (back - 0.3f * a)) * l * l }
                else { val l = (q - 0.58f) / 0.42f; 1f + 0.45f * a * (1f - l) * (1f - l) * cos(g.i("rings") * PIF * l) }
                ty = 0.15f * (z - 1f); r = rads(g.p("twist")) * (z - 1f); tx = 0.8f * g.p("aim") * (z - 1f)
            }
            EffectType.COASTER_DIP -> {
                val up = 0.25f * g.p("climb")
                ty = a * (up * ss(q / 0.6f) - 0.6f * ss((q - 0.6f) / 0.18f) + (0.6f - up) * ss((q - 0.78f) / 0.22f))
                ky = (0.5f * ty * g.p("tip")).coerceIn(-0.8f, 0.8f)
                val sb = sin(PIF * ((q - 0.6f) / 0.3f).coerceIn(0f, 1f)); val bump = sb * sb
                z = 1f + 0.3f * a * bump
                r = 0.025f * a * sin(ph) + rads(g.p("bank")) * bump
                tx = 0.01f * a * bump * sin(TAU * 24f * n * g.t) * g.p("rattle")
            }
            EffectType.SWING_CAM -> {
                val th = 0.7f * a * sin(ph); val l = g.p("length"); val up = if (g.i("hang") == 0) 1f else -1f
                tx = -l * sin(th); ty = l * (1f - cos(th)) * up; r = 0.35f * th * up * g.p("roll")
                val co = cos(ph); z = 1f + 0.5f * g.p("near") * co * co
                ty += 0.35f * a * g.p("round") * co
            }
            EffectType.UNDERWATER_DRIFT -> {
                val far = g.p("drift")
                tx = 0.08f * a * g.tnoise(n, hs(1)) * far
                ty = (0.06f * a * sin(ph) + 0.03f * a * g.tnoise(n, hs(2))) * far
                r = 0.05f * a * sin(ph + 1.3f) * g.p("roll")
                z = 1f + 0.03f * a + 0.02f * a * sin(2f * ph)
                e0 = 0.02f * a * g.p("wave"); e1 = TAU * 2f * n * g.t; e2 = 0.05f * a * g.p("glint")
            }
            else -> {}
        }
        // inverse: (1/z) · R(−r) · T(−t) · P⁻¹, P⁻¹ = [[1,0,0],[0,1,0],[kx,ky,1]]
        val r00 = 1f - tx * kx; val r01 = -tx * ky; val r02 = -tx
        val r10 = -ty * kx; val r11 = 1f - ty * ky; val r12 = -ty
        val c = cos(r); val s = sin(r)
        val izx = 1f / (z * sx).coerceAtLeast(0.05f); val iz = 1f / (z * sy).coerceAtLeast(0.05f)
        out[0] = (c * r00 + s * r10) * izx; out[1] = (c * r01 + s * r11) * izx; out[2] = (c * r02 + s * r12) * izx
        out[3] = (-s * r00 + c * r10) * iz; out[4] = (-s * r01 + c * r11) * iz; out[5] = (-s * r02 + c * r12) * iz
        out[6] = kx; out[7] = ky; out[8] = 1f
        out[9] = e0; out[10] = e1; out[11] = e2
    }

    /** The CPU warp of [type] for this frame. */
    fun warp(type: EffectType, g: Gx): WarpFn {
        val m = FloatArray(12); pose(type, g, m)
        val cx = g.cx; val cy = g.cy; val rad = g.rad
        val bt = g.bounds.top; val bh = (g.bounds.bottom - g.bounds.top).coerceAtLeast(1f)
        val extra = extraOf(type)
        val e0 = m[9]; val e1 = m[10]; val e2 = m[11]
        val ca = cos(e2); val sa = sin(e2) // (parallax: which way it slides)
        return WarpFn { x, y, o ->
            val nx = (x - cx) / rad; val ny = (y - cy) / rad
            val qz = m[6] * nx + m[7] * ny + m[8]
            if (qz < 0.05f) { o[2] = 0f; return@WarpFn }
            var mx = (m[0] * nx + m[1] * ny + m[2]) / qz
            var my = (m[3] * nx + m[4] * ny + m[5]) / qz
            when (extra) {
                HITCH -> {
                    val r2 = min((mx * mx + my * my) * e1, 2.25f)
                    val f = max(0.05f, (1f + e0 * r2) / (1f + 0.25f * e0))
                    mx *= f; my *= f
                }
                PARALLAX -> {
                    var d = ((y - bt) / bh).coerceIn(0f, 1f)
                    if (e1 > 0.5f) d = 1f - d
                    val k = e0 * (0.15f + 0.85f * d * d)
                    mx -= k * ca; my -= k * sa
                }
                WATER -> {
                    mx += e0 * sin(ny * 6f + e1); my += e0 * 0.7f * sin(nx * 5f + e1)
                    o[3] = e2 * sin(nx * 9f + ny * 7f + e1)
                }
            }
            o[0] = cx + rad * mx; o[1] = cy + rad * my
        }
    }
}

/** Camera moves, set 1: cranes, dollies, zooms, rolls and carried / mounted cameras, as warps. */
fun GenReg.camera1Fx() {
    val K = EffectGroup.CAMERA
    fun cam(type: EffectType) = warp { Cam1.warp(type, this) }
    val moves = speed("Moves / loop", 1, 4, 1)
    val back = f("back", "Return time", 0.05f, 0.5f, 0.15f, TrackHint.WIDTH)
    /** How much of something a move has (×1 = as filmed). */
    fun of(key: String, label: String, max: Float = 3f, min: Float = 0f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")
    fun deg(key: String, label: String, most: Float = 45f) = f(key, label, -most, most, 0f, TrackHint.ANGLE, "%.0f°")
    val zoom = f("zoom", "Zoom with it", -1f, 1f, 0f)

    fx(
        EffectType.CRANE_UP, "Crane up", K, "A smooth rising shot: the element drops in the frame as the view tips down on it, then the camera comes back.",
        listOf(amount("Height", 0.6f), moves, hold(0.3f), zoom, deg("roll", "Roll at the top")), cam(EffectType.CRANE_UP), anchor = "Center", clip = false,
    )
    fx(
        EffectType.CRANE_DOWN, "Crane down", K, "The camera descends toward the element, closing in from a low angle, then rises back.",
        listOf(amount("Depth", 0.6f), moves, hold(0.3f), f("side", "Sideways", -1f, 1f, 0f), deg("roll", "Roll at the bottom")), cam(EffectType.CRANE_DOWN), anchor = "Center", clip = false,
    )
    fx(
        EffectType.ORBIT_SHOT, "Orbit shot", K, "A slow circle around the element, its sides turning in and out with perspective.",
        listOf(amount("Orbit", 0.6f), speed("Orbits (±)", -4, 4, 1), ch("axis", "Goes around", 0, "Side to side", "Over and under"),
            f("height", "Camera height", -1f, 1f, 0f).copy(visible = { k -> Math.round(k("axis")) == 0 }),
            of("sides", "Sides turn in", 2.5f), f("near", "Closer on the far side", -1f, 1f, 0f), deg("bank", "Banks into it")), cam(EffectType.ORBIT_SHOT), anchor = "Center", clip = false,
    )
    fx(
        EffectType.PUSH_IN_SLOW, "Push in slow", K, "A slow zoom in with a very slight drift, then an ease back.",
        listOf(amount("Zoom", 0.5f), speed("Pushes / loop", 1, 4, 1), back, ang("angle", "Drift", -30f), of("sway", "Sway", 6f), deg("roll", "Roll")),
        cam(EffectType.PUSH_IN_SLOW), anchor = "Zoom center", clip = false,
    )
    fx(
        EffectType.PULL_BACK_REVEAL, "Pull back reveal", K, "Starts on a tight close-up and pulls back wide, revealing the whole element.",
        listOf(amount("Distance", 0.6f), speed("Pulls / loop", 1, 4, 1), back, deg("roll", "Start turned", 180f), f("aside", "Start off center", 0f, 1f, 0f), ang("angle", "Off to", 0f).copy(visible = { k -> k("aside") > 0f })),
        cam(EffectType.PULL_BACK_REVEAL), anchor = "Start on", clip = false,
    )
    fx(
        EffectType.TRUCK_SHOT, "Truck left right", K, "The camera glides sideways and back, banking a little as it moves.",
        listOf(amount("Distance", 0.5f), speed("Glides", 1, 4, 1), ang("angle", "Direction", 0f), of("bank", "Banking", 6f), f("push", "Closer in the middle", 0f, 1f, 0f)),
        cam(EffectType.TRUCK_SHOT), anchor = "Center", clip = false,
    )
    fx(
        EffectType.PEDESTAL_RISE, "Pedestal rise", K, "The camera slides straight up and back down, with no tilt.",
        listOf(amount("Height", 0.6f), moves, hold(0.3f), ang("slant", "Direction", 0f), zoom), cam(EffectType.PEDESTAL_RISE), clip = false,
    )
    fx(
        EffectType.TILT_UP_REVEAL, "Tilt up reveal", K, "The camera tips up: the element slides down and its top stretches with perspective.",
        listOf(amount("Tilt", 0.6f), moves, hold(0.3f), ang("angle", "Direction", 0f), of("persp", "Perspective", 2f)), cam(EffectType.TILT_UP_REVEAL), anchor = "Center", clip = false,
    )
    fx(
        EffectType.PAN_AND_SCAN, "Pan and scan", K, "A zoomed-in crop window drifting across the element and back.",
        listOf(amount("Crop", 0.5f), speed("Scans", 1, 4, 1), ang("angle", "Direction", 0f), of("cross", "Weaving", 4f), deg("roll", "Roll at the ends")),
        cam(EffectType.PAN_AND_SCAN), anchor = "Center", clip = false,
    )
    fx(
        EffectType.RACK_ZOOM, "Rack zoom", K, "A fast zoom in followed by a slow settle back.",
        listOf(amount("Zoom", 0.6f), speed("Racks", 1, 6, 1), f("snap", "Zoom-in time", 0.03f, 0.4f, 0.12f, TrackHint.WIDTH), ch("way", "Zoom", 0, "In", "Out"), deg("roll", "Roll with it", 90f)),
        cam(EffectType.RACK_ZOOM), anchor = "Zoom center", clip = false,
    )
    fx(
        EffectType.HITCHCOCK_ZOOM, "Hitchcock zoom", K, "The vertigo shot as a dolly and a zoom at once: the middle keeps its size while the edges stretch away.",
        listOf(amount("Warp", 0.6f), moves, hold(0.3f), ch("way", "Move", 0, "Dolly in", "Dolly out"), of("reach", "Reaches in", 4f, 0.3f), zoom),
        cam(EffectType.HITCHCOCK_ZOOM), anchor = "Center", clip = false,
    )
    fx(
        EffectType.SNAP_ZOOM_PUNCH, "Snap zoom punch", K, "A sudden zoom in on each beat that settles fast.",
        listOf(amount("Punch", 0.6f), speed("Beats / loop", 1, 8, 2), ch("way", "Punch goes", 0, "In", "Out"), of("twist", "Twist", 10f), seed()), cam(EffectType.SNAP_ZOOM_PUNCH), anchor = "Zoom center", clip = false,
    )
    fx(
        EffectType.ROLL_REVEAL, "Roll reveal", K, "A slow full roll of the frame around its center, pushing in a little on the way, then a rest.",
        listOf(amount("Zoom in", 0.4f), speed("Rolls (±)", -4, 4, 1), hold(0.3f), n("turns", "Turns per roll", 1, 4, 1), ch("way", "Zoom goes", 0, "In", "Out")), cam(EffectType.ROLL_REVEAL), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.DUTCH_HOLD, "Dutch tilt hold", K, "A fixed tilted frame that breathes gently.",
        listOf(f("tilt", "Tilt", -45f, 45f, 15f, TrackHint.ANGLE, "%.0f°"), amount("Breathing", 0.5f), speed("Breaths", 1, 8, 2),
            f("rock", "Rocking", 0f, 30f, 0f, TrackHint.ANGLE, "%.0f°"), f("zoom", "Zoom in", 0f, 1f, 0f)),
        cam(EffectType.DUTCH_HOLD), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.HANDHELD_RUN, "Handheld run", K, "The bouncy, chaotic shake of a camera carried at a run, a jolt on every stride.",
        listOf(amount("Shake", 0.6f), speed("Stride pairs", 1, 8, 3), of("bounce", "Stride bounce"), of("roll", "Roll", 6f), seed()), cam(EffectType.HANDHELD_RUN), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.STEADICAM_FLOAT, "Steadicam float", K, "Smooth gliding with a slight, lagging sway.",
        listOf(amount("Float", 0.5f), speed("Glides", 1, 4, 1), ang("angle", "Direction", 0f), of("roll", "Roll", 8f), seed()), cam(EffectType.STEADICAM_FLOAT), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.DRONE_RISE_SPIN, "Drone rise spin", K, "A turning lift-off: the view spins as it rises and widens, then flies back.",
        listOf(f("spin", "Spin", -180f, 180f, 90f, TrackHint.ANGLE, "%.0f°"), amount("Rise", 0.6f), speed("Flights", 1, 4, 1), hold(0.25f),
            f("persp", "Look down", -1f, 1f, 0f), of("wind", "Wind", 8f)),
        cam(EffectType.DRONE_RISE_SPIN), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.DOLLY_PARALLAX, "Dolly slide parallax", K, "A sideways dolly where the near part of the element shifts more than the far part.",
        listOf(amount("Slide", 0.5f), speed("Slides", 1, 4, 1), ch("near", "Near part", 0, "Bottom", "Top"), ang("angle", "Direction", 0f), deg("bank", "Banking", 30f)),
        cam(EffectType.DOLLY_PARALLAX), clip = false,
    )
    fx(
        EffectType.SHOULDER_CAM, "Shoulder cam", K, "A documentary-style shoulder camera: slow breathing, a slight roll and small wanders.",
        listOf(amount("Shake", 0.5f), speed("Breaths", 1, 6, 2), of("bob", "Breathing", 5f), of("roll", "Roll", 6f), seed()), cam(EffectType.SHOULDER_CAM), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.CAR_RUMBLE, "Car mount rumble", K, "A fine vertical engine vibration with jolts from bumps in the road.",
        listOf(amount("Rumble", 0.5f), n("rumble", "Vibration", 8, 60, 30), speed("Bumps / loop", 0, 8, 2), of("jolt", "Bump size").copy(visible = { k -> k("speed") > 0f }), f("sway", "Sway", 0f, 1f, 0f), seed()),
        cam(EffectType.CAR_RUMBLE), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.GIMBAL_WHIP, "Gimbal whip", K, "A quick turn to the side that overshoots and corrects, then back.",
        listOf(amount("Turn", 0.6f), ang("angle", "Direction", 0f), speed("Whips / loop", 1, 4, 1), f("snap", "Settle time", 0.15f, 0.9f, 0.5f, TrackHint.WIDTH),
            of("roll", "Roll", 6f), f("zoom", "Zoom on the way", 0f, 1f, 0f)),
        cam(EffectType.GIMBAL_WHIP), anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.SLINGSHOT_CAM, "Slingshot cam", K, "Pulls back slowly, then flings forward past the element and springs back.",
        listOf(amount("Fling", 0.6f), speed("Flings", 1, 4, 1), of("pull", "Pull back", 2f), deg("twist", "Twist", 180f), f("aim", "Flings aside", -1f, 1f, 0f), n("rings", "Spring-backs", 0, 8, 3, TrackHint.PLAIN)), cam(EffectType.SLINGSHOT_CAM), anchor = "Zoom center", clip = false,
    )
    fx(
        EffectType.COASTER_DIP, "Roller coaster dip", K, "A slow climb, then a fast plunge with a zoom pulse and a rattle.",
        listOf(amount("Drop", 0.6f), speed("Dips", 1, 4, 1), deg("bank", "Bank in the dip", 60f), of("rattle", "Rattle", 5f), of("climb", "Climb"), of("tip", "Tips over", 4f)), cam(EffectType.COASTER_DIP), anchor = "Center", clip = false,
    )
    fx(
        EffectType.SWING_CAM, "Swing cam", K, "A pendulum arc across the element, rising and tilting at each end.",
        listOf(amount("Swing", 0.6f), speed("Swings", 1, 4, 1), f("length", "Rope length", 0.2f, 2f, 0.9f, TrackHint.WIDTH), ch("hang", "Hangs", 0, "From above", "From below"), of("roll", "Tilts with it"), f("near", "Closer in the middle", -1f, 1f, 0f), f("round", "Goes round", 0f, 1f, 0f)), cam(EffectType.SWING_CAM), anchor = "Center", clip = false,
    )
    fx(
        EffectType.UNDERWATER_DRIFT, "Underwater drift", K, "A slow floaty drift with a gentle roll, the picture wavering and shimmering as through water.",
        listOf(amount("Drift", 0.5f), speed("Drifts", 1, 4, 1), of("wave", "Wavering", 5f), of("glint", "Shimmer", 5f), seed(), of("drift", "Drifts how far", 4f), of("roll", "Rolls", 6f)), cam(EffectType.UNDERWATER_DRIFT), anchor = "Center", clip = false,
    )
}
