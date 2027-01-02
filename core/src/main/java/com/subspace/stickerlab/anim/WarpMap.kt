package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Matrix
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What the Bones effect, with its Grid physics, does to the element's picture place by place: how far each place moved over a
 * [window] (bones and net alone, [info] has the element's own motion), how much it is stretched and how much it is squeezed.
 * As small pictures over the element's box and [ROOM] around it, read by the nodes of [WarpNodes].
 */
internal class WarpNow(
    /** Most move, most stretch, most squeeze of the pictures (their full value), the element's own move x / y, turn (radians), growth, then the top speed, stretch and squeeze inside the box. */
    val info: FloatArray,
    /** Move x and y as red and green (the middle = none); stretch and squeeze as red and green. */
    val move: Bitmap?, val strain: Bitmap?,
)

internal object WarpMap {
    /** Room around the element's box, in parts of it: what bends out of it (as the Bones effect has). */
    const val ROOM = 0.35f
    private const val N = 36
    private const val RES = 72
    /** Where the picture read is: bent already, or still at rest (an effect before Bones), or never bent. */
    const val BENT = 2
    const val REST = 1
    const val NOT = 0

    fun of(env: NodeEnv, window: Float, posed: Int, own: FloatArray): WarpNow {
        val none = WarpNow(floatArrayOf(0f, 0f, 0f, own[0], own[1], own[2], own[3], hypot(own[0], own[1]), 0f, 0f), null, null)
        if (posed == NOT) return none
        val s = env.ctx.boneSettings
        val now = env.ctx.boneSystem?.invoke(s[0], s[1], s[2], s[3]) ?: return none
        if (now.tree.isEmpty()) return none
        val before = env.ctx.boneSystemAt?.invoke(((env.ctx.t - window) % 1f + 1f) % 1f, s[0], s[1], s[2], s[3])?.takeIf { it.tree.size == now.tree.size } ?: now
        val inv = Matrix(); if (!now.world.invert(inv)) return none
        val b = env.bounds
        val x0 = b.left - b.width() * ROOM; val y0 = b.top - b.height() * ROOM
        val w = b.width() * (1 + 2 * ROOM); val h = b.height() * (1 + 2 * ROOM)
        if (w < 1f || h < 1f) return none
        val m = N + 1; val n = m * m
        val iv = FloatArray(9).also(inv::getValues); val wv = FloatArray(9).also(now.world::getValues)
        val nb = now.tree.size + 1
        // the places and their weights: the same in every frame while the element stays where it is
        val smooth = s.getOrElse(4) { 0.5f }
        val at = MeshWeights.of(now, smooth, floatArrayOf(-7f, x0, y0, w, h, *iv)) { FloatArray(n * (nb + 2)).also { all ->
            val wt = FloatArray(nb); val p = FloatArray(2); var i = 0
            for (y in 0..N) for (x in 0..N) {
                map(iv, x0 + w * x / N, y0 + h * y / N, p)
                val sk = now.skin
                if (sk != null) sk.weights(p[0], p[1], wt) else Jiggle.weights(now.tree, p[0], p[1], now.s, smooth, wt)
                all[i++] = p[0]; all[i++] = p[1]; for (v in wt) all[i++] = v
            }
        } }
        fun places(pose: BonePose): FloatArray {
            val bv = Array(pose.tree.size) { FloatArray(9).also { v -> pose.bones[it].getValues(v) } }
            val out = FloatArray(n * 2); val q = FloatArray(2)
            for (i in 0 until n) {
                val o = i * (nb + 2); val px = at[o]; val py = at[o + 1]
                var dx = 0f; var dy = 0f
                for (k in bv.indices) { val g = at[o + 2 + k]; if (g > 0f) { map(bv[k], px, py, q); dx += (q[0] - px) * g; dy += (q[1] - py) * g } }
                pose.grid?.let { it.shift(px, py, pose.s, q); dx += q[0]; dy += q[1] }
                map(wv, px + dx, py + dy, q); out[i * 2] = q[0]; out[i * 2 + 1] = q[1]
            }
            return out
        }
        val a = places(now); val z = if (before === now) a else places(before)
        // per place: move x / y, stretch, squeeze
        val v = FloatArray(n * 4); val d = FloatArray(4)
        for (y in 0..N) for (x in 0..N) {
            val i = y * m + x; val o = i * 4
            v[o] = (a[i * 2] - z[i * 2]) / env.unit; v[o + 1] = (a[i * 2 + 1] - z[i * 2 + 1]) / env.unit
            slope(a, i, if (x < N) i + 1 else -1, if (x > 0) i - 1 else -1, w / N, d, 0); slope(a, i, if (y < N) i + m else -1, if (y > 0) i - m else -1, h / N, d, 2)
            // (the longest and the shortest way a small circle there is turned into)
            val q = hypot((d[0] + d[3]) / 2, (d[1] - d[2]) / 2); val r = hypot((d[0] - d[3]) / 2, (d[1] + d[2]) / 2)
            v[o + 2] = (q + r - 1f - DEAD).coerceIn(0f, 3f); v[o + 3] = (1f - abs(q - r) - DEAD).coerceIn(0f, 1f)
        }
        var mv = 0f; var ms = 0f; var mq = 0f; var ts = 0f; var tt = 0f; var tq = 0f
        val inX = ceil(N * ROOM / (1 + 2 * ROOM)).toInt()
        for (y in 0..N) for (x in 0..N) {
            val o = (y * m + x) * 4
            mv = max(mv, max(abs(v[o]), abs(v[o + 1]))); ms = max(ms, v[o + 2]); mq = max(mq, v[o + 3])
            if (x in inX..N - inX && y in inX..N - inX) { ts = max(ts, hypot(v[o] + own[0], v[o + 1] + own[1])); tt = max(tt, v[o + 2]); tq = max(tq, v[o + 3]) }
        }
        val info = floatArrayOf(mv, ms, mq, own[0], own[1], own[2], own[3], ts, tt, tq)
        if (mv < 1e-5f && ms == 0f && mq == 0f) return WarpNow(info, null, null)
        // onto the picture as it is where it is read
        val px = FloatArray(n); val py = FloatArray(n)
        for (i in 0 until n) {
            px[i] = if (posed == BENT) (a[i * 2] - x0) / w * RES else (i % m) * RES / N.toFloat()
            py[i] = if (posed == BENT) (a[i * 2 + 1] - y0) / h * RES else (i / m) * RES / N.toFloat()
        }
        val out = spread(px, py, v)
        val p1 = IntArray(RES * RES); val p2 = IntArray(RES * RES)
        fun both(x: Float, most: Float) = if (most <= 0f) 128 else (128 + x / most * 127f).roundToInt().coerceIn(1, 255)
        fun one(x: Float, most: Float) = if (most <= 0f) 0 else (x / most * 255f).roundToInt().coerceIn(0, 255)
        for (i in p1.indices) {
            p1[i] = -0x1000000 or (both(out[i * 4], mv) shl 16) or (both(out[i * 4 + 1], mv) shl 8)
            p2[i] = -0x1000000 or (one(out[i * 4 + 2], ms) shl 16) or (one(out[i * 4 + 3], mq) shl 8)
        }
        return WarpNow(info, Bitmap.createBitmap(p1, RES, RES, Bitmap.Config.ARGB_8888), Bitmap.createBitmap(p2, RES, RES, Bitmap.Config.ARGB_8888))
    }

    /** So little is none (rounding). */
    private const val DEAD = 0.01f

    private fun map(m: FloatArray, x: Float, y: Float, o: FloatArray) {
        val k = m[6] * x + m[7] * y + m[8]; val d = if (k == 1f || k == 0f) 1f else 1f / k
        o[0] = (m[0] * x + m[1] * y + m[2]) * d; o[1] = (m[3] * x + m[4] * y + m[5]) * d
    }

    /** How place [i] goes on to its neighbors [p] and [q] ([step] apart at rest); across a cut only on its own side. */
    private fun slope(a: FloatArray, i: Int, p: Int, q: Int, step: Float, o: FloatArray, at: Int) {
        var x1 = 0f; var y1 = 0f; var x2 = 0f; var y2 = 0f
        if (p >= 0) { x1 = (a[p * 2] - a[i * 2]) / step; y1 = (a[p * 2 + 1] - a[i * 2 + 1]) / step }
        if (q >= 0) { x2 = (a[i * 2] - a[q * 2]) / step; y2 = (a[i * 2 + 1] - a[q * 2 + 1]) / step }
        if (p < 0) { x1 = x2; y1 = y2 }; if (q < 0) { x2 = x1; y2 = y1 }
        val l1 = abs(hypot(x1, y1) - 1f); val l2 = abs(hypot(x2, y2) - 1f)
        val k = if (abs(l1 - l2) < 1f) 0.5f else if (l1 < l2) 1f else 0f
        o[at] = x1 * k + x2 * (1 - k); o[at + 1] = y1 * k + y2 * (1 - k)
    }

    /** The values [v] (four a place) of the net's places ([px], [py]) for every dot; where the net does not reach, those of the nearest dots it does. */
    private fun spread(px: FloatArray, py: FloatArray, v: FloatArray): FloatArray {
        val out = FloatArray(RES * RES * 4); val there = BooleanArray(RES * RES); val m = N + 1
        fun tri(a: Int, b: Int, c: Int) {
            val det = (px[b] - px[a]) * (py[c] - py[a]) - (px[c] - px[a]) * (py[b] - py[a])
            if (abs(det) < 1e-6f) return
            val l = max(0, floor(min(px[a], min(px[b], px[c])) - 0.5f).toInt()); val r = min(RES - 1, ceil(max(px[a], max(px[b], px[c])) - 0.5f).toInt())
            val t = max(0, floor(min(py[a], min(py[b], py[c])) - 0.5f).toInt()); val u = min(RES - 1, ceil(max(py[a], max(py[b], py[c])) - 0.5f).toInt())
            for (y in t..u) for (x in l..r) {
                val dx = x + 0.5f - px[a]; val dy = y + 0.5f - py[a]
                val g = (dx * (py[c] - py[a]) - (px[c] - px[a]) * dy) / det; val h = ((px[b] - px[a]) * dy - dx * (py[b] - py[a])) / det
                if (g < -1e-3f || h < -1e-3f || g + h > 1.001f) continue
                val o = (y * RES + x) * 4; val f = 1 - g - h
                for (k in 0 until 4) out[o + k] = v[a * 4 + k] * f + v[b * 4 + k] * g + v[c * 4 + k] * h
                there[y * RES + x] = true
            }
        }
        for (y in 0 until N) for (x in 0 until N) { val i = y * m + x; tri(i, i + 1, i + m); tri(i + 1, i + m + 1, i + m) }
        // outward from what is there, dot by dot
        val line = IntArray(RES * RES); var end = 0
        for (i in there.indices) if (there[i]) line[end++] = i
        var k = 0
        while (k < end) {
            val i = line[k++]; val x = i % RES; val y = i / RES
            for (j in intArrayOf(if (x > 0) i - 1 else -1, if (x < RES - 1) i + 1 else -1, if (y > 0) i - RES else -1, if (y < RES - 1) i + RES else -1)) {
                if (j < 0 || there[j]) continue
                there[j] = true; line[end++] = j; out.copyInto(out, j * 4, i * 4, i * 4 + 4)
            }
        }
        return out
    }
}
