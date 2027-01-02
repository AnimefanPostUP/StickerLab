package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.ColliderSettings
import com.subspace.stickerlab.data.TreeBone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Where something is over the loop: affine places (a b c / d e f) at evenly spread moments. */
class PlaceTrack(places: List<Matrix>, private val s: Float) {
    private val at: Array<FloatArray> = places.map { m -> FloatArray(9).also(m::getValues).copyOf(6) }.toTypedArray()
        .let { all -> if (all.all { it.contentEquals(all[0]) }) arrayOf(all[0]) else all }

    fun at(t: Float, o: FloatArray) {
        if (at.size == 1) { at[0].copyInto(o); return }
        val f = (t - floor(t)) * at.size
        val i = f.toInt().coerceAtMost(at.size - 1); val k = f - i
        val a = at[i]; val b = at[(i + 1) % at.size]
        // (rolls out of one side and in at the other: nothing is in between)
        val jumps = abs(a[2] - b[2]) > 0.3f * s || abs(a[5] - b[5]) > 0.3f * s
        for (q in 0 until 6) o[q] = if (jumps) (if (k < 0.5f) a[q] else b[q]) else a[q] + (b[q] - a[q]) * k
    }
}

/** A Collider of the hierarchy over the loop. */
class Collider(val shape: ColliderSettings, val track: PlaceTrack)

/** [m] undone after [p]: what [p] brings into the frame in the coordinates of what [m] does, into [o]. */
private fun within(m: FloatArray, p: FloatArray, o: FloatArray): Boolean {
    val det = m[0] * m[4] - m[1] * m[3]
    if (abs(det) < 1e-9f) return false
    val a = m[4] / det; val b = -m[1] / det; val d = -m[3] / det; val e = m[0] / det
    val cx = p[2] - m[2]; val cy = p[5] - m[5]
    o[0] = a * p[0] + b * p[3]; o[1] = a * p[1] + b * p[4]; o[2] = a * cx + b * cy
    o[3] = d * p[0] + e * p[3]; o[4] = d * p[1] + e * p[4]; o[5] = d * cx + e * cy
    return true
}

private fun size(m: FloatArray) = sqrt(abs(m[0] * m[4] - m[1] * m[3]))

/**
 * The Colliders one particle system meets. [system] = where the system is over the loop; [born] =
 * where it was at a particle's birth, for systems that leave their particles behind. [carry] = what
 * carries those on ([ParticleSpace]) over the loop; [born] is then seen from there.
 */
class Colliders(private val list: List<Collider>, private val system: PlaceTrack, private val born: ((Float) -> Matrix)?, private val s: Float, private val carry: PlaceTrack? = null) {
    /** The way of one particle, born at loop time [t0]; its whole life takes [span] of the loop. */
    inner class Way(private val t0: Float, private val span: Float) {
        private val fixed = born?.invoke(t0)?.let { m -> FloatArray(9).also(m::getValues).copyOf(6) }
        private val sys = FloatArray(6); private val c = FloatArray(6); private val m1 = FloatArray(6); private val m0 = FloatArray(6)
        private val n = FloatArray(2)
        private var stuck: Collider? = null; private var sx = 0f; private var sy = 0f
        /** It touched one it vanishes at. */
        var gone = false; private set

        private val by = FloatArray(6)
        private fun place(age: Float): FloatArray {
            if (fixed == null) system.at(t0 + age * span, sys)
            else if (carry == null) fixed.copyInto(sys)
            else {
                val m = by; val p = fixed; carry.at(t0 + age * span, m)
                for (r in 0..3 step 3) { sys[r] = m[r] * p[0] + m[r + 1] * p[3]; sys[r + 1] = m[r] * p[1] + m[r + 1] * p[4]; sys[r + 2] = m[r] * p[2] + m[r + 1] * p[5] + m[r + 2] }
            }
            return sys
        }

        /** As a copy of itself, to look a little ahead without changing it. */
        fun copy() = Way(t0, span).also { it.stuck = stuck; it.sx = sx; it.sy = sy; it.gone = gone }

        /**
         * It flew from [p] (0, 1) to [p] (2, 3) between the ages [a0] and [a1]: put to where it gets
         * instead, and [v] is changed by how it bounces off. [r] = its radius (the system's pixels).
         */
        fun step(a0: Float, a1: Float, p: FloatArray, v: FloatArray, r: Float) {
            stuck?.let { w ->
                w.track.at(t0 + a1 * span, c)
                if (within(c, place(a1), m1)) back(sx, sy, p)
                return
            }
            for (w in list) {
                val k = w.shape
                w.track.at(t0 + a1 * span, c)
                if (!within(c, place(a1), m1)) continue
                val x1 = (m1[0] * p[2] + m1[1] * p[3] + m1[2]) / s; val y1 = (m1[3] * p[2] + m1[4] * p[3] + m1[5]) / s
                val rr = r * size(m1) / s
                val d = k.distance(x1, y1, n)
                if (d >= rr) continue
                val nx = n[0]; val ny = n[1]
                val x = x1 + (rr - d) * nx; val y = y1 + (rr - d) * ny
                back(x * s, y * s, p)
                if (k.contact == ColliderSettings.VANISH) gone = true
                if (k.contact != ColliderSettings.BOUNCE) { stuck = w; sx = x * s; sy = y * s; return }
                // its speed as the collider sees it
                w.track.at(t0 + a0 * span, c)
                if (!within(c, place(a0), m0)) continue
                val h = (a1 - a0).coerceAtLeast(1e-6f)
                val ux = (x1 - (m0[0] * p[0] + m0[1] * p[1] + m0[2]) / s) / h; val uy = (y1 - (m0[3] * p[0] + m0[4] * p[1] + m0[5]) / s) / h
                val un = ux * nx + uy * ny
                if (un >= 0f) continue
                // (lying on it: it does not hop)
                val e = if (-un < REST) 0f else k.bounce.coerceIn(0f, 1f)
                val f = k.friction.coerceIn(0f, 1f) * if (e == 0f) 0.15f else 0.5f
                val dx = (-(1 + e) * un * nx - f * (ux - un * nx)) * s; val dy = (-(1 + e) * un * ny - f * (uy - un * ny)) * s
                val det = m1[0] * m1[4] - m1[1] * m1[3]
                v[0] += (m1[4] * dx - m1[1] * dy) / det; v[1] += (m1[0] * dy - m1[3] * dx) / det
            }
        }

        /** The collider's ([x], [y]) (pixels) in the system, into [p] (2, 3). */
        private fun back(x: Float, y: Float, p: FloatArray) {
            val det = m1[0] * m1[4] - m1[1] * m1[3]
            if (abs(det) < 1e-9f) return
            val dx = x - m1[2]; val dy = y - m1[5]
            p[2] = (m1[4] * dx - m1[1] * dy) / det; p[3] = (m1[0] * dy - m1[3] * dx) / det
        }
    }

    companion object {
        /** Steps along a particle's whole life, always at the same ages: so it flies the same way in every frame. */
        const val STEPS = 64
        /** Slower than this (frames per life) it stays lying. */
        private const val REST = 0.12f
    }
}

/**
 * Bones and Colliders: a bone that would go into one is turned about its root until it lies beside
 * it (the shorter way, then the same side as long as they touch), and swings back like a spring
 * once it is free. Bones hanging on it go along.
 */
internal object BoneColliders {
    private const val POINTS = 8
    private const val LAPS = 3
    /** The end of the loop goes over into the run before, over this share of it. */
    private const val SEAM = 0.2f

    /**
     * [sol] with the bones held out of [walls]. [places] = where the element is at each sample;
     * [keyed] / [keyedStretch] = what the bones' keyframes add to [sol] when it is shown.
     */
    fun hold(
        sol: JiggleSol, tree: List<TreeBone>, places: List<Matrix>, walls: List<Collider>, s: Float, stiff: Float, spring: Float,
        keyed: ((Int) -> FloatArray)? = null, keyedStretch: ((Int) -> FloatArray)? = null,
    ): JiggleSol {
        val n = places.size; val nb = tree.size
        if (walls.isEmpty() || nb == 0) return sol
        val x = FloatArray(nb); val v = FloatArray(nb); val side = IntArray(nb)
        val add = Array(nb) { FloatArray(n) }; val before = Array(nb) { FloatArray(n) }
        // each bone at rest: root, direction, length
        val rx = FloatArray(nb) { tree[it].from.x * s }; val ry = FloatArray(nb) { tree[it].from.y * s }
        val len = FloatArray(nb) { hypot((tree[it].to.x - tree[it].from.x) * s, (tree[it].to.y - tree[it].from.y) * s) }
        val dir = FloatArray(nb) { atan2(tree[it].to.y - tree[it].from.y, tree[it].to.x - tree[it].from.x) }
        val turn = FloatArray(nb); val px = FloatArray(nb); val py = FloatArray(nb); val out = FloatArray(nb)
        val norm = FloatArray(2); val c = FloatArray(6)
        val key = Array(n) { keyed?.invoke(it) }; val keyS = Array(n) { keyedStretch?.invoke(it) }
        val into = Array(n) { k ->
            val el = FloatArray(9).also(places[k]::getValues).copyOf(6)
            walls.mapNotNull { w -> w.track.at(k / n.toFloat(), c); FloatArray(6).takeIf { within(c, el, it) }?.let { w.shape to it } }
        }
        var touched = false
        val springs = tree.map { Jiggle.spring(it.bone.stiffness + stiff, it.bone.spring + spring) }
        for (lap in 0 until LAPS) for (k in 0 until n) for (i in 0 until nb) {
            val p = tree[i].parent
            if (p >= 0) {
                // carried by its parent, along that one's stretch
                var dx = rx[i] - rx[p]; var dy = ry[i] - ry[p]
                val ax = cos(dir[p]); val ay = sin(dir[p]); val along = (dx * ax + dy * ay) * out[p]
                dx += ax * along; dy += ay * along
                val co = cos(turn[p]); val si = sin(turn[p])
                px[i] = px[p] + dx * co - dy * si; py[i] = py[p] + dx * si + dy * co
            } else { px[i] = rx[i]; py[i] = ry[i] }
            out[i] = sol.stretch[i][k] + (keyS[k]?.getOrNull(i) ?: 0f)
            val rest = (if (p >= 0) turn[p] else 0f) + Math.toRadians((sol.angles[i][k] + (key[k]?.getOrNull(i) ?: 0f)).toDouble()).toFloat()
            // back to where it would be
            val (w0, zeta) = springs[i]
            val was = x[i]
            repeat(4) { v[i] += ((-w0 * w0 * x[i] - 2 * zeta * w0 * v[i]) / (4 * n)).toFloat(); x[i] += v[i] / (4 * n) }
            val l = len[i] * (1f + out[i])
            /** How deep it is in one of them, turned by [e] more. */
            fun deep(e: Float): Float {
                val a = dir[i] + rest + e; val dx = cos(a) * l; val dy = sin(a) * l
                var most = 0f
                for ((shape, m) in into[k]) for (j in 1..POINTS) {
                    val u = 0.12f + 0.88f * j / POINTS
                    val x0 = px[i] + dx * u; val y0 = py[i] + dy * u
                    val d = shape.distance((m[0] * x0 + m[1] * y0 + m[2]) / s, (m[3] * x0 + m[4] * y0 + m[5]) / s, norm) - shape.gap
                    if (-d > most) most = -d
                }
                return most
            }
            if (deep(x[i]) > 1e-4f) {
                touched = true
                val free = x[i]
                fun clear(dirn: Int): Float? {
                    var last = free
                    for (j in 1..MOST) {
                        val e = free + dirn * j * STEP
                        if (deep(e) <= 1e-4f) {
                            var a = last; var b = e
                            repeat(6) { val m = (a + b) / 2; if (deep(m) <= 1e-4f) b = m else a = m }
                            return b
                        }
                        last = e
                    }
                    return null
                }
                val to = if (side[i] != 0) clear(side[i]) ?: clear(-side[i]) else {
                    val a = clear(1); val b = clear(-1)
                    if (a == null || b != null && free - b < a - free) b else a
                }
                // (its root is in it too: no way to turn gets it out)
                if (to != null) {
                    side[i] = if (to > free) 1 else -1
                    x[i] = to
                    v[i] = ((to - was) * n).coerceIn(-SWING, SWING)
                }
            } else if (abs(x[i]) < 0.03f) side[i] = 0
            turn[i] = rest + x[i]
            if (lap >= LAPS - 2) (if (lap == LAPS - 1) add else before)[i][k] = x[i]
        }
        if (!touched) return sol
        val first = (n * (1f - SEAM)).toInt()
        val angles = Array(nb) { i ->
            FloatArray(n) { k ->
                // (the run before led into the beginning of this one)
                val e = if (k < first) 0f else ((k - first).toFloat() / (n - first)).let { it * it * (3 - 2 * it) }
                sol.angles[i][k] + Math.toDegrees((add[i][k] + (before[i][k] - add[i][k]) * e).toDouble()).toFloat()
            }
        }
        return JiggleSol(angles, sol.stretch, sol.grid)
    }

    private const val STEP = (PI / 60).toFloat()
    /** Turned aside by at most 150°. */
    private const val MOST = 50
    /** Swings back no faster than this (radians per loop). */
    private const val SWING = 25f
}
