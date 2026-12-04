package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.PathMotion
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.Playback
import com.subspace.stickerlab.data.RecordedMotion
import com.subspace.stickerlab.data.Transform
import kotlin.math.cos
import kotlin.math.sin

/**
 * The special motions: Linear Path and Recorded. Both give an offset in the element's parent
 * space (units of [Transform.x] / [Transform.y]) plus rotation and scale, applied after the
 * standard motions. Every cycle ends where it starts, so the GIF loops seamlessly.
 */
object SpecialMotion {
    data class Pose(val x: Float = 0f, val y: Float = 0f, val rotation: Float = 0f, val scale: Float = 1f)

    /**
     * Eased progress 0..1 between two points: a cubic with slope 1 - [easeOut] at the start and
     * 1 - [easeIn] at the end (0 / 0 = linear, 1 / 1 = smoothstep).
     */
    fun ease(u: Float, easeOut: Float, easeIn: Float): Float {
        val m0 = 1f - easeOut.coerceIn(0f, 1f)
        val m1 = 1f - easeIn.coerceIn(0f, 1f)
        val u2 = u * u; val u3 = u2 * u
        return (u3 - 2 * u2 + u) * m0 + (-2 * u3 + 3 * u2) + (u3 - u2) * m1
    }

    /** The points one cycle goes through, in order. */
    fun sequence(p: PathMotion): List<PathPoint> = when (p.playback) {
        Playback.LOOP -> p.points + p.points.first()
        Playback.PING_PONG -> p.points + p.points.reversed().drop(1)
        Playback.REPEAT -> p.points
    }

    fun path(p: PathMotion, t: Float): Pose? {
        if (!p.active) return null
        val seq = sequence(p)
        // the way from point i to i + 1 takes the weight of point i (backward: of the point it came from)
        val n = p.points.size
        val w = FloatArray(seq.size - 1) { i ->
            val from = if (p.playback == Playback.PING_PONG && i >= n - 1) seq[i + 1] else seq[i]
            from.time.coerceAtLeast(0.05f)
        }
        val total = w.sum()
        var u = frac(p.timing.warp(t, p.repeats.coerceAtLeast(1)) * p.repeats.coerceAtLeast(1)) * total
        var i = 0
        while (i < w.size - 1 && u > w[i]) { u -= w[i]; i++ }
        val a = seq[i]; val b = seq[i + 1]
        val k = ease((u / w[i]).coerceIn(0f, 1f), a.easeOut, b.easeIn)
        fun mix(x: Float, y: Float) = x + (y - x) * k
        return Pose(mix(a.x, b.x), mix(a.y, b.y), mix(a.rotation, b.rotation), mix(a.scale, b.scale))
    }

    fun recorded(r: RecordedMotion, t: Float): Pose? {
        if (!r.active) return null
        val n = r.xy.size / 2
        val u = frac(r.timing.warp(t, r.repeats.coerceAtLeast(1)) * r.repeats.coerceAtLeast(1))
        val f = if (r.playback == Playback.PING_PONG) (if (u < 0.5f) 2 * u else 2 - 2 * u) else u
        val pos = f * (n - 1)
        val i = pos.toInt().coerceIn(0, n - 2)
        val k = pos - i
        var x = r.xy[2 * i] + (r.xy[2 * i + 2] - r.xy[2 * i]) * k
        var y = r.xy[2 * i + 1] + (r.xy[2 * i + 3] - r.xy[2 * i + 1]) * k
        if (r.playback == Playback.LOOP) {
            // spread the gap between end and start over the cycle, so it ends where it started
            x -= (r.xy[2 * n - 2] - r.xy[0]) * f
            y -= (r.xy[2 * n - 1] - r.xy[1]) * f
        }
        return Pose(x - r.xy[0], y - r.xy[1])
    }

    /**
     * The path or the recording ([which] = "path" / "recorded") of [mo] as a matrix in the local
     * space of an element placed by [tr] ([s] = frame size in pixels), or null when it is off.
     */
    fun matrix(mo: MotionSettings, which: String, tr: Transform, t: Float, s: Float): Matrix? {
        if (!mo.on) return null
        val poses = listOfNotNull(if (which == "path") path(mo.path, t) else recorded(mo.recorded, t))
        if (poses.isEmpty()) return null
        val ox = poses.sumOf { it.x.toDouble() }.toFloat() * s
        val oy = poses.sumOf { it.y.toDouble() }.toFloat() * s
        val rot = poses.sumOf { it.rotation.toDouble() }.toFloat()
        val sc = poses.fold(1f) { acc, p -> acc * p.scale }
        val m = Matrix()
        m.setScale(sc, sc)
        m.postRotate(rot)
        // the offset is in the parent's space: undo the element's own rotation and scale
        val rad = Math.toRadians(-tr.rotation.toDouble())
        val k = 1f / tr.scale.coerceAtLeast(0.01f)
        m.postTranslate(((ox * cos(rad) - oy * sin(rad)) * k).toFloat(), ((ox * sin(rad) + oy * cos(rad)) * k).toFloat())
        return m
    }
}
