package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.MotionSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

const val TAU = (2 * PI).toFloat()
const val PIF = PI.toFloat()

fun frac(x: Float) = x - floor(x)

/** Loop time [t] of something shifted later in the loop by [offset] (share of the loop): wraps around. */
fun shifted(t: Float, offset: Float) = if (offset == 0f) t else frac(t - offset)

/** Eased progress within one cycle: 0 = linear, 1 = rests at the start/end of every cycle. */
fun eased(p: Float, ease: Float): Float {
    val k = floor(p); val f = p - k
    return k + f - ease * sin(TAU * f) / TAU
}

/** Looping pseudo-random wobble in -1..1: three sines at whole-number frequencies. */
fun jitter(t: Float, n: Int, seed: Float): Float =
    0.55f * sin(TAU * n * t + seed) +
        0.3f * sin(TAU * (2 * n + 1) * t + seed * 2.3f) +
        0.15f * sin(TAU * (3 * n + 2) * t + seed * 4.1f)

/** Matrix helpers: anchors that follow only some parts of a transform. */
object MatrixMath {
    private val v = FloatArray(9)

    /**
     * [m] reduced to the parts that are switched on: its translation ([move]), rotation ([rotate])
     * and scale ([scale]), each taken from a decomposition of [m]. All on = [m] itself.
     */
    fun filter(m: Matrix, move: Boolean, scale: Boolean, rotate: Boolean, out: Matrix = Matrix()): Matrix {
        if (move && scale && rotate) { out.set(m); return out }
        synchronized(v) {
            m.getValues(v)
            val a = v[Matrix.MSCALE_X]; val b = v[Matrix.MSKEW_X]; val tx = v[Matrix.MTRANS_X]
            val c = v[Matrix.MSKEW_Y]; val d = v[Matrix.MSCALE_Y]; val ty = v[Matrix.MTRANS_Y]
            val sx = hypot(a, c)
            val det = a * d - b * c
            val sy = if (sx > 1e-6f) det / sx else d
            val theta = atan2(c, a)
            out.reset()
            if (scale) out.setScale(sx, sy)
            if (rotate) out.postRotate(Math.toDegrees(theta.toDouble()).toFloat())
            if (move) out.postTranslate(tx, ty)
        }
        return out
    }

    fun map(m: Matrix, x: Float, y: Float): PointF {
        val p = floatArrayOf(x, y)
        m.mapPoints(p)
        return PointF(p[0], p[1])
    }

    fun inverse(m: Matrix): Matrix = Matrix().also { if (!m.invert(it)) it.reset() }

    /** Rotation of [m] in degrees. */
    fun rotation(m: Matrix): Float {
        synchronized(v) {
            m.getValues(v)
            return Math.toDegrees(atan2(v[Matrix.MSKEW_Y], v[Matrix.MSCALE_X]).toDouble()).toFloat()
        }
    }

    /** Mean scale of [m]. */
    fun scale(m: Matrix): Float {
        synchronized(v) {
            m.getValues(v)
            val sx = hypot(v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y])
            val sy = hypot(v[Matrix.MSKEW_X], v[Matrix.MSCALE_Y])
            return (sx + sy) / 2
        }
    }
}

/**
 * Resolves an effect's anchor to a point in the element's local space (pixels, origin = its
 * center). [default] = the effect's own point; [current] = the motion applied so far.
 */
fun interface PivotResolver {
    fun pivot(ref: AnchorRef, default: PointF, current: Matrix): PointF
}

/** Pivot resolver without named anchors (particles, previews): default and own points only. */
class LocalPivots(private val frame: Float) : PivotResolver {
    override fun pivot(ref: AnchorRef, default: PointF, current: Matrix): PointF {
        val local = if (ref.mode == com.subspace.stickerlab.data.AnchorMode.CUSTOM) PointF(ref.x * frame, ref.y * frame) else default
        val f = MatrixMath.filter(current, ref.followMove, ref.followScale, ref.followRotate)
        return MatrixMath.map(f, local.x, local.y)
    }
}

/**
 * The motion effects as one matrix in the element's local space (pixels, origin = its center,
 * [hw] / [hh] = half its size). Every effect turns about its anchor (see [PivotResolver]);
 * translations are applied immediately, so later anchors that follow the motion move along.
 * Returns the horizontal wrap offset of a roll (frame pixels).
 */
object Motion {
    private val DEPTH = com.subspace.stickerlab.data.MoreMotionSpecs.DEPTH_NAMES + com.subspace.stickerlab.data.MoreMotionSpecs.SCENE_NAMES

    /** Motion [fx]'s own time at loop time [t]: shifted, held in poses, inside its time window, shaped by its speed curve. */
    fun timeOf(fx: Fx, t: Float): Float {
        var tt = shifted(t, fx.offset)
        // stop-motion: held poses
        val poses = fx.v("poses").roundToInt()
        if (poses > 0) tt = floor(tt * poses) / poses
        // a time window: the whole motion runs inside it, before and after it rests at its start
        val w0 = fx.v("win0", 0f); val w1 = fx.v("win1", 1f)
        if (w0 > 0f || w1 < 1f) tt = if (w1 <= w0 || tt < w0 || tt >= w1) 0f else (tt - w0) / (w1 - w0)
        return fx.timing.warp(tt, abs(fx.speed).coerceAtLeast(1))
    }

    /** How much of motion [fx] there is at loop time [t] (it may fade in and out over the loop). */
    fun envelope(fx: Fx, t: Float): Float = 1f - fx.v("fade").coerceAtLeast(0f) * (0.5f + 0.5f * cos(TAU * t))

    /**
     * [tr] = the element's placement, for Linear Path and Recorded (offsets in the parent's space);
     * null = without them (per-particle motion). [flat] = no camera shows the depth of the motions
     * that move in depth ([DepthMotions]): it is shown as size.
     */
    fun compute(
        mo: MotionSettings, tIn: Float, s: Float, hw: Float, hh: Float, pivots: PivotResolver, m: Matrix,
        tr: com.subspace.stickerlab.data.Transform? = null, flat: Boolean = false,
    ): Float {
        m.reset()
        // every motion runs on its own time, shaped by its speed curve (per cycle or per loop)
        fun tw(fx: Fx): Float = timeOf(fx, tIn)
        if (!mo.on) return 0f
        val center = PointF(0f, 0f)
        val bottom = PointF(0f, hh)
        fun pv(fx: Fx, def: PointF) = pivots.pivot(fx.anchor, def, m)
        var wrap = 0f
        // the motions in their order; Overwrite = forget what the motions above did
        for (name in mo.components()) {
            if (!mo.isOn(name)) continue
            if (mo.blendOf(name) == com.subspace.stickerlab.data.MotionBlend.OVERWRITE) { m.reset(); wrap = 0f }
            // how much of the motion's move / turn / scale is applied: its change is weighted afterwards
            val weights = if (name == "path" || name == "recorded") null else mo.fx(name).let { f0 ->
                // fades in and out over the loop: its weight follows
                if (f0.v("fade") <= 0f) f0 else {
                    val env = envelope(f0, tIn)
                    f0.copy(wMove = f0.wMove * env, wRotate = f0.wRotate * env, wScale = f0.wScale * env)
                }
            }.takeUnless { it.fullWeights }
            val before = if (weights != null) Matrix(m) else null
            when (name) {
                "bounce" -> if (mo.bounce.on) {
                    val t = tw(mo.bounce)
                    val f = frac(t * mo.bounce.speed)
                    val height = sin(PIF * f) // 0 = ground, 1 = top
                    val decay = mo.bounce.v("decay")
                    val nb = mo.bounce.speed.coerceAtLeast(1)
                    val lift = mo.bounce.amount * 0.32f * s * (if (decay > 0f) Math.pow((1f - 0.6f * decay).toDouble(), (floor(t * nb).toInt().mod(nb)).toDouble()).toFloat() else 1f)
                    m.postTranslate(0f, lift * (0.5f - height)) // centered around the base position
                    var sx = 1f; var sy = 1f
                    val contact = max(0f, 1f - height / 0.22f).let { it * it }
                    val sq = mo.bounce.extra * 0.32f * contact
                    sy *= 1f - sq; sx *= 1f + sq * 0.8f
                    val stretch = mo.bounce.extra * 0.12f * abs(cos(PIF * f)) * (1f - contact)
                    sy *= 1f + stretch; sx *= 1f - stretch * 0.5f
                    if (sx != 1f || sy != 1f) { val p = pv(mo.bounce, bottom); m.postScale(sx, sy, p.x, p.y) }
                }
                "squeeze" -> if (mo.squeeze.on) {
                    val t = tw(mo.squeeze)
                    val a = mo.squeeze.amount * 0.45f
                    val ph = TAU * mo.squeeze.speed * t
                    val sy = 1f + a * sin(ph)
                    val sx = 1f - a * 0.75f * sin(ph - mo.squeeze.extra * PIF * 0.6f)
                    val p = pv(mo.squeeze, bottom)
                    scaleAlong(m, sx, sy, mo.squeeze.v("axis"), p)
                }
                "pulse" -> if (mo.pulse.on) {
                    val t = tw(mo.pulse)
                    val f = frac(t * mo.pulse.speed)
                    val smooth = 0.5f - 0.5f * cos(TAU * f)
                    fun beat(c: Float) = exp(-((f - c) / 0.07f).let { it * it })
                    val heart = (beat(0.12f) + 0.65f * beat(0.34f)).coerceAtMost(1f)
                    val v = smooth + (heart - smooth) * mo.pulse.extra
                    val k = 1f + mo.pulse.amount * 0.45f * (v - 0.35f)
                    val p = pv(mo.pulse, center)
                    val asp = mo.pulse.v("aspect")
                    m.postScale(1f + (k - 1f) * (1f - asp), 1f + (k - 1f) * (1f + asp), p.x, p.y)
                }
                "flip" -> if (mo.flip.on && mo.flip.speed != 0) {
                    val t = tw(mo.flip)
                    val a = cos(TAU * eased(t * abs(mo.flip.speed), mo.flip.amount))
                    // tiny minimum so the edge-on frame is not empty
                    val k = if (abs(a) < 0.02f) 0.02f * (if (a < 0) -1f else 1f) else a
                    val p = pv(mo.flip, center)
                    if (mo.flip.speed > 0) m.postScale(k, 1f, p.x, p.y) else m.postScale(1f, k, p.x, p.y)
                }
                "wobble" -> if (mo.wobble.on) {
                    val t = tw(mo.wobble)
                    val p = pv(mo.wobble, bottom)
                    m.postRotate(mo.wobble.amount * 45f * damped(sin(TAU * mo.wobble.speed * t), t, mo.wobble.speed, mo.wobble.v("damp")), p.x, p.y)
                }
                "spin" -> if (mo.spin.on && mo.spin.speed != 0) {
                    val t = tw(mo.spin)
                    val turns = eased(t * abs(mo.spin.speed), mo.spin.amount)
                    val p = pv(mo.spin, center)
                    val deg = 360f * turns * sign(mo.spin.speed.toFloat())
                    if (mo.spin.v("yAxis") > 0.5f) {
                        // around the upright: narrower edge-on, a little perspective lean
                        val r = Math.toRadians(deg.toDouble())
                        val k = cos(r).toFloat()
                        m.postScale(if (abs(k) < 0.02f) 0.02f * (if (k < 0) -1f else 1f) else k, 1f, p.x, p.y)
                        m.postSkew(0f, 0.12f * sin(r).toFloat(), p.x, p.y)
                    } else m.postRotate(deg, p.x, p.y)
                }
                "shake" -> if (mo.shake.on) {
                    val t = tw(mo.shake)
                    val n = mo.shake.speed.coerceAtLeast(1)
                    val bursts = mo.shake.v("bursts")
                    val env = if (bursts <= 0f) 1f else 1f - bursts * (1f - max(0f, cos(TAU * t * max(1, n / 4))).let { it * it })
                    val amp = mo.shake.amount * 0.07f * s * env
                    val kind = mo.shake.v("noise").roundToInt()
                    fun nz(seed: Float): Float = when (kind) {
                        1 -> jitter(t, max(1, (n + 2) / 3), seed)
                        2 -> 2f * hash01(floor(t * n * 2).toInt(), (seed * 100).toInt(), 13) - 1f
                        else -> jitter(t, n, seed)
                    }
                    val rot = mo.shake.extra * 14f * env * nz(5.3f)
                    if (rot != 0f) { val p = pv(mo.shake, center); m.postRotate(rot, p.x, p.y) }
                    val axis = mo.shake.v("axis").roundToInt()
                    m.postTranslate(if (axis == 2) 0f else amp * nz(0.7f), if (axis == 1) 0f else amp * nz(2.9f))
                }
                "roll" -> if (mo.roll.on && mo.roll.speed != 0) {
                    val t = tw(mo.roll)
                    val cross = abs(mo.roll.speed)
                    val dir = sign(mo.roll.speed.toFloat())
                    val r = max(hw, hh).coerceAtLeast(1f)
                    val turns = max(1, (s / (TAU * r)).roundToInt())
                    val p = pv(mo.roll, center)
                    m.postRotate(dir * 360f * turns * cross * t, p.x, p.y)
                    wrap = dir * frac(t * cross) * s
                    if (mo.roll.amount > 0f) m.postTranslate(0f, -mo.roll.amount * 0.08f * s * abs(sin(PIF * frac(t * cross * turns * 2))))
                }
                "hover" -> if (mo.hover.on) {
                    val t = tw(mo.hover)
                    val ph = TAU * mo.hover.speed * t
                    m.postTranslate(mo.hover.extra * 0.12f * s * cos(ph), -mo.hover.amount * 0.12f * s * sin(ph))
                }
                "punch" -> if (mo.punch.on) {
                    val t = tw(mo.punch)
                    val n = mo.punch.speed.coerceAtLeast(1)
                    val f = frac(t * n)
                    val k = if (mo.punch.v("out") > 0.5f) 1f - mo.punch.amount * 0.5f * exp(-f * 7f) else 1f + mo.punch.amount * 0.8f * exp(-f * 7f)
                    val p = pv(mo.punch, center)
                    m.postScale(k, k, p.x, p.y)
                    if (mo.punch.extra > 0f) {
                        val decay = exp(-f * 5f)
                        val amp = mo.punch.extra * 0.06f * s * decay
                        m.postTranslate(amp * sin(TAU * 9f * f + 1.3f), amp * sin(TAU * 7f * f + 0.4f))
                    }
                }
                "dash" -> if (mo.dash.on && mo.dash.speed != 0) {
                    val t = tw(mo.dash)
                    val n = abs(mo.dash.speed)
                    val dir = sign(mo.dash.speed.toFloat())
                    val f = frac(t * n)
                    val e = mo.dash.extra.coerceIn(0f, 0.97f)
                    val g = f + e * sin(TAU * f) / TAU // slow in the middle
                    val vel = (1f + e * cos(TAU * f)) / (1f + e) // 0..1
                    val st = 1f + mo.dash.amount * 1.2f * vel
                    val p = pv(mo.dash, center)
                    val dAng = mo.dash.v("angle")
                    scaleAlong(m, st, 1f / kotlin.math.sqrt(st), dAng, p)
                    // far enough to leave the frame in that direction
                    val half = if (dAng == 0f) hw else max(hw, hh)
                    val travel = dir * (2f * g - 1f) * (s * 0.5f + half * st + 2f)
                    val dr = Math.toRadians(dAng.toDouble())
                    m.postTranslate(travel * cos(dr).toFloat(), travel * sin(dr).toFloat())
                }
                "orbit" -> if (mo.orbit.on && mo.orbit.speed != 0) {
                    val t = tw(mo.orbit)
                    val theta = 360f * mo.orbit.speed * t
                    // upright is on / off: a partial counter-rotation would not loop
                    val upright = mo.orbit.extra >= 0.5f
                    if (mo.orbit.anchor.mode == com.subspace.stickerlab.data.AnchorMode.DEFAULT) {
                        val r = mo.orbit.amount * 0.3f * s
                        val rad = Math.toRadians(theta.toDouble())
                        val c0 = MatrixMath.map(m, 0f, 0f)
                        if (!upright) m.postRotate(theta, c0.x, c0.y)
                        val depth = mo.orbit.v("depth")
                        // smaller at the back (the top of the circle)
                        if (depth > 0f) { val k = 1f - depth * 0.45f * (0.5f - 0.5f * sin(rad).toFloat()); m.postScale(k, k, c0.x, c0.y) }
                        m.postTranslate((r * cos(rad)).toFloat() - r, (r * sin(rad)).toFloat() * (1f - mo.orbit.v("ellipse")))
                    } else {
                        val p = pv(mo.orbit, center)
                        m.postRotate(theta, p.x, p.y)
                        if (upright) {
                            val c = MatrixMath.map(m, 0f, 0f)
                            m.postRotate(-theta, c.x, c.y)
                        }
                    }
                }
                "lookAt" -> if (mo.lookAt.on && mo.lookAt.anchor.mode != com.subspace.stickerlab.data.AnchorMode.DEFAULT) {
                    // turns about its center so its top faces the target (+ the offset)
                    val target = pv(mo.lookAt, center)
                    val c = MatrixMath.map(m, 0f, 0f)
                    val dx = target.x - c.x; val dy = target.y - c.y
                    if (hypot(dx, dy) > 0.5f) {
                        val want = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f + mo.lookAt.extra
                        var d = want - MatrixMath.rotation(m)
                        d -= 360f * kotlin.math.round(d / 360f)
                        val limit = mo.lookAt.v("limit")
                        if (limit > 0f) d = d.coerceIn(-limit, limit)
                        if (mo.lookAt.v("mirror") > 0.5f) {
                            // faces left or right instead of turning
                            if (dx < 0f) m.postScale(-1f, 1f, c.x, c.y)
                        } else m.postRotate(d * mo.lookAt.amount, c.x, c.y)
                    }
                }
                "swing" -> if (mo.swing.on) {
                    // a pendulum: fastest at the bottom, resting at both ends; Snappy = quicker through the middle
                    val t = tw(mo.swing)
                    val sn = damped(sin(TAU * mo.swing.speed * t), t, mo.swing.speed, mo.swing.v("damp"))
                    val shaped = sign(sn) * Math.pow(abs(sn).toDouble(), (1f - 0.7f * mo.swing.extra).toDouble()).toFloat()
                    val p = pv(mo.swing, PointF(0f, -hh))
                    m.postRotate(mo.swing.amount * 60f * shaped, p.x, p.y)
                }
                "jelly" -> if (mo.jelly.on) {
                    val t = tw(mo.jelly)
                    val ph = TAU * mo.jelly.speed * t
                    val p = pv(mo.jelly, bottom)
                    val ax = mo.jelly.v("axis")
                    if (ax != 0f) m.postRotate(-ax, p.x, p.y)
                    m.postSkew(mo.jelly.amount * 0.45f * sin(ph), 0f, p.x, p.y)
                    if (ax != 0f) m.postRotate(ax, p.x, p.y)
                    if (mo.jelly.extra > 0f) {
                        // squashes as it leans back through the middle
                        val k = mo.jelly.extra * 0.15f * cos(2f * ph)
                        m.postScale(1f + k, 1f - k, p.x, p.y)
                    }
                }
                "figure8" -> if (mo.figure8.on && mo.figure8.speed != 0) {
                    val t = tw(mo.figure8)
                    val ph = TAU * mo.figure8.speed * t
                    val r = mo.figure8.amount * 0.3f * s
                    val (fa, fb) = when (mo.figure8.v("ratio").roundToInt()) { 1 -> 1f to 3f; 2 -> 2f to 3f; else -> 1f to 2f }
                    val tilt = Math.toRadians(mo.figure8.v("tilt").toDouble())
                    val x0 = r * sin(fa * ph); val y0 = r * 0.5f * sin(fb * ph)
                    val x = x0 * cos(tilt).toFloat() - y0 * sin(tilt).toFloat()
                    val y = x0 * sin(tilt).toFloat() + y0 * cos(tilt).toFloat()
                    if (mo.figure8.extra > 0f) {
                        // leans along the direction it moves
                        val dx = cos(ph); val dy = cos(2f * ph)
                        val lean = Math.toDegrees(atan2(dy.toDouble(), (abs(dx) + 0.2f).toDouble())).toFloat() * sign(dx.takeIf { it != 0f } ?: 1f)
                        val c = MatrixMath.map(m, 0f, 0f)
                        m.postRotate(mo.figure8.extra * 0.5f * lean, c.x, c.y)
                    }
                    m.postTranslate(x, y)
                }
                "pop" -> if (mo.pop.on) {
                    val t = tw(mo.pop)
                    val f = frac(t * mo.pop.speed.coerceAtLeast(1))
                    val shown = 0.3f + 0.65f * mo.pop.extra.coerceIn(0f, 1f)
                    val grow = 0.18f
                    val shrink = 0.12f
                    val k = when {
                        f < grow -> {
                            // springs in: overshoots, settles
                            val x = f / grow
                            val o = mo.pop.amount * 0.5f
                            1f - (1f - x) * (1f - x) * (1f - x) + o * sin(PIF * x) * (1f - x)
                        }
                        f < shown -> 1f
                        f < shown + shrink -> 1f - ((f - shown) / shrink).let { it * it }
                        else -> 0f
                    }.coerceAtLeast(0.001f)
                    val p = pv(mo.pop, center)
                    when (mo.pop.v("style").roundToInt()) {
                        1 -> {
                            // drops in from above instead of growing (still shrinks away)
                            if (f < grow) m.postTranslate(0f, -(1f - k.coerceAtMost(1f)) * s * 0.4f)
                            else m.postScale(k.coerceAtMost(1f), k.coerceAtMost(1f), p.x, p.y)
                        }
                        2 -> { m.postRotate((1f - k.coerceIn(0f, 1f)) * 360f, p.x, p.y); m.postScale(k, k, p.x, p.y) }
                        3 -> m.postScale(k, 1f, p.x, p.y)
                        else -> m.postScale(k, k, p.x, p.y)
                    }
                }
                "teleport" -> if (mo.teleport.on) {
                    val t = tw(mo.teleport)
                    val n = mo.teleport.speed.coerceAtLeast(1)
                    val f = t * n
                    val step = floor(f).toInt().mod(n)
                    val amp = mo.teleport.amount * 0.4f * s
                    m.postTranslate(amp * (2f * hash01(step, 11, 3) - 1f), amp * (2f * hash01(step, 29, 7) - 1f))
                    // a short glitch right after each jump
                    val since = f - floor(f)
                    val style = mo.teleport.v("style").roundToInt()
                    if (style != 0) {
                        // shrinks away before the jump and grows back after it
                        val k = (min(since, 1f - since) / 0.08f).coerceIn(0.02f, 1f)
                        val c = MatrixMath.map(m, 0f, 0f)
                        if (style == 1) m.postScale(k, k, c.x, c.y) else m.postScale(1f + (1f - k) * 1.5f, k, c.x, c.y)
                    }
                    if (mo.teleport.extra > 0f && since < 0.15f) {
                        val k = 1f + mo.teleport.extra * 0.8f * (1f - since / 0.15f)
                        val c = MatrixMath.map(m, 0f, 0f)
                        m.postScale(k, 1f / k, c.x, c.y)
                    }
                }
                "constrain" -> if (mo.constrain.on && mo.constrain.anchor.mode != com.subspace.stickerlab.data.AnchorMode.DEFAULT) {
                    // keeps the distance to the target it had when the offset was set (else: moves onto it)
                    val target = pv(mo.constrain, center)
                    val c = MatrixMath.map(m, 0f, 0f)
                    val fx = mo.constrain
                    val rx = if (fx.refSet) fx.refX * s else c.x
                    val ry = if (fx.refSet) fx.refY * s else c.y
                    var dx = (target.x - rx) * fx.amount
                    var dy = (target.y - ry) * fx.amount
                    val maxD = fx.v("maxDist") * s
                    if (maxD > 0f) { val dd = hypot(dx, dy); if (dd > maxD) { dx *= maxD / dd; dy *= maxD / dd } }
                    if (fx.extra != 0f && hypot(dx, dy) > 0.5f) {
                        // leans into the direction it is pulled
                        val lean = (dx / s * 90f).coerceIn(-45f, 45f) * fx.extra
                        m.postRotate(lean, c.x, c.y)
                    }
                    m.postTranslate(dx, dy)
                }
                // Linear Path / Recorded: offsets in the parent's space (see [SpecialMotion])
                "path", "recorded" -> if (tr != null) SpecialMotion.matrix(mo, name, tr, shifted(tIn, mo.offsetOf(name)), s)?.let { m.postConcat(it) }
                // special motions that react to a target anchor (nothing without one)
                in TargetMotions.NAMES -> {
                    val fx = mo.fx(name)
                    if (fx.on) TargetMotions.apply(name, fx, tw(fx), s, hw, hh, m, if (MoreMotions.anchored(fx)) pv(fx, center) else null)
                }
                // motions in depth: the depth itself is the camera's ([SceneEval.cameraViewFor])
                in DEPTH -> {
                    val fx = mo.fx(name)
                    if (fx.on) DepthMotions.apply(name, fx, tw(fx), s, hh, m, if (MoreMotions.anchored(fx)) pv(fx, center) else null, flat) { d -> pv(fx, d) }
                }
                else -> if (MoreMotions.handles(name)) {
                    val fx = mo.fx(name)
                    if (fx.on) MoreMotions.apply(name, fx, tw(fx), s, hw, hh, m, MoreMotions.anchored(fx)) { d -> pv(fx, d) }
                }
            }
            if (weights != null && before != null) weigh(m, before, weights)
        }
        return wrap
    }

    /** Scales by [sx] / [sy] along the axis turned by [deg] about [p]. */
    fun scaleAlong(m: Matrix, sx: Float, sy: Float, deg: Float, p: PointF) {
        if (deg == 0f) { m.postScale(sx, sy, p.x, p.y); return }
        m.postRotate(-deg, p.x, p.y); m.postScale(sx, sy, p.x, p.y); m.postRotate(deg, p.x, p.y)
    }

    /**
     * A swing [v] (−1..1, [speed] per loop) turned into strike & settle by [damp]: each cycle
     * starts with a hit that rings out (0 = the plain swing).
     */
    fun damped(v: Float, t: Float, speed: Int, damp: Float): Float {
        if (damp <= 0f) return v
        val f = frac(t * speed.coerceAtLeast(1))
        val ring = exp(-f * 5f) * sin(TAU * 3f * f)
        return v * (1f - damp) + ring * damp
    }

    /**
     * [m] (= the motion's change after [before]) with that change weighted by [fx]'s move /
     * rotate / scale amounts: about the element's center as it was before the motion.
     */
    fun weigh(m: Matrix, before: Matrix, fx: Fx) {
        val d = Matrix(m).apply { preConcat(MatrixMath.inverse(before)) }
        val c = MatrixMath.map(before, 0f, 0f)
        val c2 = MatrixMath.map(d, c.x, c.y)
        val v = FloatArray(9)
        d.getValues(v)
        var a = v[Matrix.MSCALE_X]; val b = v[Matrix.MSKEW_X]
        var cc = v[Matrix.MSKEW_Y]; val dd = v[Matrix.MSCALE_Y]
        // a mirror (flip) is taken as a negative width, not as a half turn
        val det = a * dd - b * cc
        val mirror = det < 0f
        if (mirror) { a = -a; cc = -cc }
        val sx0 = hypot(a, cc).coerceAtLeast(1e-6f)
        val theta = atan2(cc, a)
        val shear = (a * b + cc * dd) / sx0
        val sy0 = kotlin.math.abs(det) / sx0
        fun w(x: Float) = 1f + (x - 1f) * fx.wScale
        val lin = Matrix()
        lin.setValues(floatArrayOf(w(if (mirror) -sx0 else sx0), shear * fx.wScale, 0f, 0f, w(sy0), 0f, 0f, 0f, 1f))
        lin.postRotate(Math.toDegrees(theta.toDouble()).toFloat() * fx.wRotate)
        // about the old center, which moves by the weighted part of its own movement
        val out = Matrix()
        out.setTranslate(-c.x, -c.y)
        out.postConcat(lin)
        out.postTranslate(c.x + (c2.x - c.x) * fx.wMove, c.y + (c2.y - c.y) * fx.wMove)
        m.set(before)
        m.postConcat(out)
    }
}
