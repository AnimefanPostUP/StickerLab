package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The camera effects that only move the whole picture (Handheld, Crash zoom…): their move as a
 * matrix, the same for the effect ([GenReg.cameraFx]) and for the camera's view. On the camera
 * they are part of its view ([SceneEval.cameraView]) instead of moving the finished picture: what
 * they bring into the frame is then drawn (backgrounds, elements outside it) instead of empty.
 */
object CameraMoves {
    val TYPES = setOf(
        ModType.HANDHELD, ModType.CRASH_ZOOM, ModType.BARREL_ROLL, ModType.SURVEILLANCE_PAN,
        ModType.DUTCH_SWING, ModType.SPIN_ZOOM, ModType.WALKING_CAM,
    )

    /** [m] on the camera is part of its view (a plain move, fully on, not blended). */
    fun folds(m: VisualMod) = m.on && m.type in TYPES && m.opacity >= 1f && m.blend == ModBlend.REPLACE

    /** [m]'s own time at loop time [t] (its speed curve and offset, as [Effects.apply] gives it). */
    fun timeOf(m: VisualMod, t: Float): Float =
        if (m.spec.timed && (!m.timing.isLinear || m.offset != 0f)) m.timing.warp(shifted(t, m.offset), abs(m.i("speed")).coerceAtLeast(1)) else t

    private fun fr(v: Float) = v - floor(v)
    private fun sm(a: Float, b: Float, x: Float): Float {
        val k = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return k * k * (3f - 2f * k)
    }

    /** [m]'s move (picture → moved picture) at its time [t] about ([cx], [cy]); [u] = the frame's size. Null = not a move. */
    fun matrix(m: VisualMod, t: Float, cx: Float, cy: Float, u: Float): Matrix? {
        val amt = m.p("amount")
        val sp = m.i("speed")
        val n = abs(sp).coerceAtLeast(1)
        fun tnoise(k: Int, s: Float): Float =
            sin(TAU * (k * t + s)) * 0.6f + sin(TAU * (2 * k * t + s * 2.3f)) * 0.3f + sin(TAU * (3 * k * t + s * 4.1f)) * 0.1f
        val mx = Matrix()
        when (m.type) {
            ModType.HANDHELD -> {
                mx.postRotate(amt * 1.5f * tnoise(n, 0.71f) * m.p("roll"), cx, cy)
                val zoom = m.p("zoom")
                if (zoom != 0f) { val s = 1f + zoom * 0.15f * tnoise(n, 0.53f); mx.postScale(s, s, cx, cy) }
                mx.postTranslate(amt * 0.015f * u * tnoise(n, 0.1f), amt * 0.012f * u * tnoise(n, 0.37f))
            }
            ModType.CRASH_ZOOM -> {
                val st = m.i("steps").coerceAtLeast(2); val f0 = fr(n * t) * st
                val k = floor(f0); val q = f0 - k
                val z = 1f + amt * 0.5f * k / (st - 1); val s = if (m.i("way") == 1) 1f / z else z
                mx.postScale(s, s, cx, cy)
                val turn = m.p("turn")
                if (turn != 0f) mx.postRotate(turn * k, cx, cy)
                val jolt = m.p("jolt")
                if (q < 0.15f) mx.postTranslate(amt * 0.012f * u * sin(TAU * q * 20f) * jolt, amt * 0.008f * u * cos(TAU * q * 17f) * jolt)
            }
            ModType.BARREL_ROLL -> {
                val q = fr(n * t); val hd = m.p("hold").coerceIn(0f, 0.9f)
                val e = if (q < hd) 0f else sm(hd, 1f, q)
                mx.postRotate(360f * e * (if (sp < 0) -1f else 1f) * m.i("turns").coerceAtLeast(1), cx, cy)
                val s = 1f - amt * 0.25f * sin(PIF * e); mx.postScale(s, s, cx, cy)
                val swerve = m.p("swerve")
                if (swerve != 0f) mx.postTranslate(swerve * 0.3f * u * sin(PIF * e), 0f)
            }
            ModType.SURVEILLANCE_PAN -> {
                val q = fr(n * t) * 2f; val half = floor(q); val k = q - half; val hd = m.p("hold") * 0.5f
                val e = sm(hd, 1f - hd, k)
                val pos = if (half < 1f) -1f + 2f * e else 1f - 2f * e
                val lean = m.p("lean")
                if (lean != 0f) mx.postRotate(lean * pos, cx, cy)
                val a = Math.toRadians(m.p("angle").toDouble()).toFloat(); val d = amt * 0.15f * u * pos
                mx.postTranslate(d * cos(a), d * sin(a))
            }
            ModType.DUTCH_SWING -> {
                val v = (sin(TAU * sp * t) / (1f - m.p("hold").coerceIn(0f, 0.9f))).coerceIn(-1f, 1f)
                mx.postRotate(amt * v + m.p("lean"), cx, cy)
                val zoom = m.p("zoom")
                if (zoom != 0f) mx.postScale(1f + zoom, 1f + zoom, cx, cy)
            }
            ModType.SPIN_ZOOM -> {
                val turn = if (m.i("ease") == 1) sm(0f, 1f, fr(n * t)) * (if (sp < 0) -360f else if (sp > 0) 360f else 0f) else 360f * sp * t
                mx.postRotate(turn, cx, cy)
                val z = 1f + amt * 0.6f * sin(PIF * fr(n * t)); val s = if (m.i("way") == 1) 1f / z else z
                mx.postScale(s, s, cx, cy)
            }
            ModType.WALKING_CAM -> {
                val sway = m.p("sway")
                mx.postRotate(amt * 1.5f * sin(TAU * sp * t) * sway, cx, cy)
                mx.postTranslate(amt * 0.006f * u * sin(TAU * sp * t) * sway, -amt * 0.02f * u * abs(sin(TAU * sp * t)) * m.p("bob"))
            }
            else -> return null
        }
        return mx
    }
}
