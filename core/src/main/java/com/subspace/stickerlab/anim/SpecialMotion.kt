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

    /** How long each way of a cycle takes (from point i to i + 1 the weight of point i; backward: of the point it came from). */
    private fun weights(p: PathMotion, seq: List<PathPoint>): FloatArray {
        val n = p.points.size
        return FloatArray(seq.size - 1) { i ->
            val from = if (p.playback == Playback.PING_PONG && i >= n - 1) seq[i + 1] else seq[i]
            from.time.coerceAtLeast(0.05f)
        }
    }

    /** The progress (0..1 of a cycle, before the speed curve) at which each point of the cycle is reached, with its label. */
    fun pointTimes(p: PathMotion): List<Pair<String, Float>> {
        if (p.points.size < 2) return emptyList()
        val seq = sequence(p)
        val w = weights(p, seq)
        val total = w.sum()
        val n = p.points.size
        var acc = 0f
        return seq.indices.map { i ->
            val label = "P" + (when {
                p.playback == Playback.LOOP && i == seq.lastIndex -> 0
                p.playback == Playback.PING_PONG && i >= n -> 2 * n - 2 - i
                else -> i
            } + 1)
            (label to acc / total).also { if (i < w.size) acc += w[i] }
        }
    }

    /**
     * Where the way from seq[i] to seq[i + 1] is at [k] (0..1): straight, or for a curved path a
     * cubic Bézier with the points' handles (automatic ones: smooth through the neighbors).
     */
    private fun along(p: PathMotion, seq: List<PathPoint>, i: Int, k: Float): Pair<Float, Float> {
        val a = seq[i]; val b = seq[i + 1]
        if (!p.curved) return (a.x + (b.x - a.x) * k) to (a.y + (b.y - a.y) * k)
        val loop = p.playback == Playback.LOOP
        fun at(j: Int): PathPoint? = when {
            j in seq.indices -> seq[j]
            loop && j < 0 -> seq[seq.size - 2 + j + 1].takeIf { seq.size > 2 }
            loop && j >= seq.size -> seq[j - seq.size + 1]
            else -> null
        }
        val prev = at(i - 1) ?: a
        val next = at(i + 2) ?: b
        // going back along a ping-pong: the handles point the other way
        val back = p.playback == Playback.PING_PONG && i >= p.points.size - 1
        val sg = if (back) -1f else 1f
        val h1x = if (a.hx != 0f || a.hy != 0f) a.hx * sg else (b.x - prev.x) / 6f
        val h1y = if (a.hx != 0f || a.hy != 0f) a.hy * sg else (b.y - prev.y) / 6f
        val h2x = if (b.hx != 0f || b.hy != 0f) -b.hx * sg else -(next.x - a.x) / 6f
        val h2y = if (b.hx != 0f || b.hy != 0f) -b.hy * sg else -(next.y - a.y) / 6f
        val u = 1f - k
        val c0 = u * u * u; val c1 = 3 * u * u * k; val c2 = 3 * u * k * k; val c3 = k * k * k
        return (c0 * a.x + c1 * (a.x + h1x) + c2 * (b.x + h2x) + c3 * b.x) to (c0 * a.y + c1 * (a.y + h1y) + c2 * (b.y + h2y) + c3 * b.y)
    }

    /** Points along one cycle of the path (parent units, offsets from the element's place), for drawing it. */
    fun outline(p: PathMotion, perWay: Int = 16): List<Pair<Float, Float>> {
        if (p.points.size < 2) return emptyList()
        val seq = sequence(p)
        return (0 until seq.size - 1).flatMap { i -> (0 until perWay).map { s -> along(p, seq, i, s / perWay.toFloat()) } } + (seq.last().x to seq.last().y)
    }

    fun path(p: PathMotion, t: Float): Pose? {
        if (!p.active) return null
        val seq = sequence(p)
        val w = weights(p, seq)
        val total = w.sum()
        var u = frac(p.timing.warp(t, p.repeats.coerceAtLeast(1)) * p.repeats.coerceAtLeast(1)) * total
        var i = 0
        while (i < w.size - 1 && u > w[i]) { u -= w[i]; i++ }
        val a = seq[i]; val b = seq[i + 1]
        val k = ease((u / w[i]).coerceIn(0f, 1f), a.easeOut, b.easeIn)
        fun mix(x: Float, y: Float) = x + (y - x) * k
        val (x, y) = along(p, seq, i, k)
        return Pose(x, y, mix(a.rotation, b.rotation), mix(a.scale, b.scale))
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
        val kx = 1f / (tr.scale * tr.scaleX).coerceAtLeast(0.01f)
        val ky = 1f / (tr.scale * tr.scaleY).coerceAtLeast(0.01f)
        m.postTranslate(((ox * cos(rad) - oy * sin(rad)) * kx).toFloat(), ((ox * sin(rad) + oy * cos(rad)) * ky).toFloat())
        return m
    }
}
