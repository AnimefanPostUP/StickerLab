package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.CutLine
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ForceFields
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The net of the Grid physics over an element: [nx] × [ny] points from ([x0], [y0]) on (local frame units, like the joints),
 * each held by the bones that carry it and tied to the points around it. [pts], [bones]: the numbers the simulation runs on,
 * laid out the same for the processor ([GridRun]) and the graphics chip ([GridGpu]).
 */
class GridModel(
    val nx: Int, val ny: Int, val x0: Float, val y0: Float, val cw: Float, val ch: Float,
    val pts: FloatArray, val bones: FloatArray,
    /** Steps per loop: a multiple of [Jiggle.N]. */
    val steps: Int,
    /** Only the outer skin of areas, without a swing of its own. */
    val still: Boolean,
    /** The point lies on the picture; it is part of an outer skin. */
    val solid: BooleanArray, val skin: BooleanArray,
    val cuts: List<CutLine>,
    /** Some of the picture is in one of the four cells around the point: with these the net reaches around all of it. */
    val cover: BooleanArray = solid,
    /** To show, per point (0..1): how firm its skin is, how far it falls behind the bones, how long it swings. */
    val firm: FloatArray = FloatArray(nx * ny), val give: FloatArray = FloatArray(nx * ny), val swing: FloatArray = FloatArray(nx * ny),
) {
    val n: Int get() = nx * ny
    val nb: Int get() = bones.size / BONE

    /** Point [i] and its [k]th neighbor hold together (0..1). */
    fun tie(i: Int, k: Int): Float = sqrt(pts[i * POINT + LINKS + k] / if (k < 8) NEAR else FAR)

    /** The ties to show, two points and how firm, every one once: also those to the points just outside the picture, so all of it lies in the net. */
    fun shown(tie: (i: Int, j: Int, hold: Float) -> Unit) {
        val lines = GridPhysics.pieces(cuts)
        fun beside(i: Int, k: Int): Int { val x = i % nx + DX[k]; val y = i / nx + DY[k]; return if (x in 0 until nx && y in 0 until ny) y * nx + x else -1 }
        fun open(i: Int, j: Int) = lines.isEmpty() || !GridPhysics.crossed(lines, pts[i * POINT], pts[i * POINT + 1], pts[j * POINT], pts[j * POINT + 1])
        // how firm the picture's own points are held; those outside go with the firmest beside them
        val own = FloatArray(n) { i -> if (solid[i]) (0 until 8).maxOf { tie(i, it) } else 0f }
        val at = FloatArray(n) { i -> if (solid[i] || !cover[i]) own[i] else (0 until 8).maxOf { k -> beside(i, k).let { j -> if (j >= 0 && open(i, j)) own[j] else 0f } } }
        for (i in 0 until n) for (k in intArrayOf(0, 2)) {
            val j = beside(i, k)
            if (j < 0 || !cover[i] || !cover[j]) continue
            val h = if (solid[i] && solid[j]) tie(i, k) else if (open(i, j)) min(at[i], at[j]) else 0f
            if (h > 0f) tie(i, j, h)
        }
    }

    companion object {
        /** Per point: x, y, hold², damping, field x, field y, 4 × (bone, share), then its 16 [LINKS]. */
        const val POINT = 30
        const val LINKS = 14
        /** Per bone: parent, root x, y, direction x, y, inertia, hold², damping, how much the net moves it. */
        const val BONE = 9
        /** The strongest a point is tied to one beside it, and to one [REACH] further on (they keep bends out). */
        const val NEAR = 12000f
        const val FAR = 9000f
        const val REACH = 3
        val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1, REACH, -REACH, 0, 0, REACH, REACH, -REACH, -REACH)
        val DY = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1, 0, 0, REACH, -REACH, REACH, -REACH, REACH, -REACH)
        /** Damping of the ties, as a share of their strength; the furthest a point gets from where the bones put it, worked out and shown ([eased]). */
        const val TIE_DAMP = 0.0007f
        const val MOST = 0.8f
        const val SHOWN = 0.22f

        /** What the points are off by, [d], held softly within [SHOWN]. */
        fun eased(d: FloatArray): FloatArray = FloatArray(d.size).also { out ->
            for (i in 0 until d.size / 2) {
                val x = d[i * 2]; val y = d[i * 2 + 1]; val l = hypot(x, y)
                if (!l.isFinite()) continue
                val k = if (l < 1e-6f) 1f else SHOWN * kotlin.math.tanh(l / SHOWN) / l
                out[i * 2] = x * k; out[i * 2 + 1] = y * k
            }
        }
    }
}

/** Where the net is at one moment: how far each point is from where the bones alone would put it (local frame units). */
class GridNow(val model: GridModel, val d: FloatArray) {
    /** That of local point ([x], [y]) (pixels, [s] per frame), in pixels. */
    fun shift(x: Float, y: Float, s: Float, out: FloatArray) {
        val m = model
        val gx = ((x / s - m.x0) / m.cw).coerceIn(0f, m.nx - 1.001f); val gy = ((y / s - m.y0) / m.ch).coerceIn(0f, m.ny - 1.001f)
        val ix = gx.toInt(); val iy = gy.toInt(); val fx = gx - ix; val fy = gy - iy
        val a = (iy * m.nx + ix) * 2; val b = a + m.nx * 2
        val p = (1 - fx) * (1 - fy); val q = fx * (1 - fy); val r = (1 - fx) * fy; val t = fx * fy
        out[0] = (d[a] * p + d[a + 2] * q + d[b] * r + d[b + 2] * t) * s
        out[1] = (d[a + 1] * p + d[a + 3] * q + d[b + 1] * r + d[b + 3] * t) * s
    }

    /** As [shift] for corner [i] of a mesh with cuts, by its [places]. */
    fun shift(places: FloatArray, i: Int, s: Float, out: FloatArray) {
        var x = 0f; var y = 0f
        for (k in 0 until 4) { val w = places[i * 8 + 4 + k]; if (w != 0f) { val p = places[i * 8 + k].toInt() * 2; x += d[p] * w; y += d[p + 1] * w } }
        out[0] = x * s; out[1] = y * s
    }

    companion object {
        private class Of(val a: Any, val b: Any) {
            override fun hashCode() = System.identityHashCode(a) * 31 + System.identityHashCode(b)
            override fun equals(other: Any?) = other is Of && other.a === a && other.b === b
        }
        private val kept = object : LinkedHashMap<Of, FloatArray>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Of, FloatArray>?) = size > 6
        }

        /** Per corner of [torn] (its numbers [stride] apart) the four points of [m] around it and their shares: none across a cut. */
        fun places(m: GridModel, torn: TornMesh, stride: Int, s: Float): FloatArray {
            val key = Of(m, torn)
            synchronized(kept) { kept[key] }?.let { return it }
            val lines = GridPhysics.pieces(m.cuts)
            val n = torn.from.size / 2
            val out = FloatArray(n * 8)
            for (i in 0 until n) {
                val x = torn.at[i * stride] / s; val y = torn.at[i * stride + 1] / s
                val gx = ((x - m.x0) / m.cw).coerceIn(0f, m.nx - 1.001f); val gy = ((y - m.y0) / m.ch).coerceIn(0f, m.ny - 1.001f)
                val ix = gx.toInt(); val iy = gy.toInt(); val fx = gx - ix; val fy = gy - iy
                val lx = torn.look[i * 2] / s; val ly = torn.look[i * 2 + 1] / s
                fun seen(p: Int) = lx.isNaN() || !GridPhysics.crossed(lines, lx, ly, m.x0 + p % m.nx * m.cw, m.y0 + p / m.nx * m.ch)
                var sum = 0f
                for (k in 0 until 4) {
                    val p = (iy + k / 2) * m.nx + ix + k % 2
                    val w = (if (k % 2 == 0) 1 - fx else fx) * (if (k / 2 == 0) 1 - fy else fy)
                    out[i * 8 + k] = p.toFloat()
                    if (w > 0f && seen(p)) { out[i * 8 + 4 + k] = w; sum += w }
                }
                if (sum > 1e-4f) { for (k in 4 until 8) out[i * 8 + k] /= sum; continue }
                // all of them behind the cut: the nearest one that is not
                var best = Float.MAX_VALUE; var at = iy * m.nx + ix
                for (cy in max(0, iy - 1)..min(m.ny - 1, iy + 2)) for (cx in max(0, ix - 1)..min(m.nx - 1, ix + 2)) {
                    val d = (cx - gx) * (cx - gx) + (cy - gy) * (cy - gy)
                    if (d < best && seen(cy * m.nx + cx)) { best = d; at = cy * m.nx + cx }
                }
                out[i * 8] = at.toFloat(); out[i * 8 + 4] = 1f
            }
            synchronized(kept) { kept[key] = out }
            return out
        }
    }
}

/** The net over the loop: [GridNow.d] at every one of the [Jiggle.N] samples. */
class GridSway(val model: GridModel, private val d: Array<FloatArray>) {
    /** How many numbers it keeps. */
    val size: Long get() = d.size.toLong() * d[0].size
    fun at(t: Float): GridNow {
        val p = frac(t) * d.size; val k = p.toInt() % d.size; val f = p - p.toInt()
        val a = d[k]; val b = d[(k + 1) % d.size]
        return GridNow(model, if (f < 1e-4f) a else FloatArray(a.size) { a[it] + (b[it] - a[it]) * f })
    }
}

/**
 * What the net and the bones do, step by step, on the processor. [GridGpu] does the same: whoever changes one changes the other.
 *
 * Every step: the bones as they are posed, plus how far the net has turned them (never those with keyframes); each point is
 * drawn to where its bones carry it and to where its neighbors, turned as they are, would have it; the pull on the points
 * comes back as a turn of their bones, up to their parents.
 */
class GridRun(val m: GridModel) {
    private val n = m.n; private val nb = m.nb
    // place, speed, turn of every point, and what pulls and turns it in this step
    private val x = FloatArray(n * 2); private val v = FloatArray(n * 2); private val c = FloatArray(n * 2)
    private val fo = FloatArray(n * 2); private val ro = FloatArray(n * 2)
    private val to = FloatArray(n * 2); private val before = FloatArray(n * 2)
    /** Now: how far each point is from where the bones put it; how far each bone is turned by the net (radians). */
    val d = FloatArray(n * 2)
    val turn = FloatArray(nb)
    private val spin = FloatArray(nb)
    private val pull = FloatArray(nb * 3)
    /** Per bone: its turn (cos, sin), its matrix, where its root is. */
    private val pose = FloatArray(nb * 8)
    private var fresh = true
    private val dt = 1f / m.steps

    /** The ties, each once: its two points, what it is worth to either, and the way from the first to the second at rest. */
    private val ends: IntArray
    private val tie: FloatArray
    /** Who carries point i, from [from] i to i + 1: the bone, its share, the way from its root at rest. */
    private val from = IntArray(n + 1)
    private val by: IntArray
    private val share: FloatArray

    init {
        val a = m.pts
        val e = IntArray(n * 16); val w = FloatArray(n * 32); var l = 0
        for (i in 0 until n) for (k in ONCE.indices) {
            val cx = i % m.nx + GridModel.DX[ONCE[k]]; val cy = i / m.nx + GridModel.DY[ONCE[k]]
            if (cx !in 0 until m.nx || cy !in 0 until m.ny) continue
            val j = cy * m.nx + cx
            val u = a[i * GridModel.POINT + GridModel.LINKS + ONCE[k]]; val z = a[j * GridModel.POINT + GridModel.LINKS + BACK[k]]
            if (u <= 0f && z <= 0f) continue
            e[l * 2] = i * 2; e[l * 2 + 1] = j * 2
            w[l * 4] = max(u, 0f); w[l * 4 + 1] = max(z, 0f)
            w[l * 4 + 2] = a[j * GridModel.POINT] - a[i * GridModel.POINT]; w[l * 4 + 3] = a[j * GridModel.POINT + 1] - a[i * GridModel.POINT + 1]
            l++
        }
        ends = e.copyOf(l * 2); tie = w.copyOf(l * 4)
        val b = IntArray(n * 4); val h = FloatArray(n * 12); var at = 0
        for (i in 0 until n) {
            from[i] = at
            val o = i * GridModel.POINT
            for (k in 0 until 4) {
                val q = a[o + 7 + k * 2]
                if (q <= 0f) continue
                val g = a[o + 6 + k * 2].toInt()
                b[at] = g; h[at * 3] = q; h[at * 3 + 1] = a[o] - m.bones[g * GridModel.BONE + 1]; h[at * 3 + 2] = a[o + 1] - m.bones[g * GridModel.BONE + 2]
                at++
            }
        }
        from[n] = at
        by = b.copyOf(at); share = h.copyOf(at * 3)
    }

    val moving: Boolean get() = d.any { abs(it) > 1e-3f } || v.any { abs(it) > 2e-2f }

    /** One step under [drive] from [at] on: the inertia (x, y, 1 → x; x, y, 1 → y), then per bone the cos and sin of its turn and its stretch. */
    fun step(drive: FloatArray, at: Int) {
        val b = m.bones; val pose = pose
        for (i in 0 until nb) {
            val o = i * GridModel.BONE; val p = b[o].toInt(); val q = at + 6 + i * 3
            val f = turn[i]; val f2 = f * f
            val fc = 1f - f2 / 2f * (1f - f2 / 12f * (1f - f2 / 30f)); val fs = f * (1f - f2 / 6f * (1f - f2 / 20f * (1f - f2 / 42f)))
            var co = drive[q] * fc - drive[q + 1] * fs; var si = drive[q + 1] * fc + drive[q] * fs
            var rx = b[o + 1]; var ry = b[o + 2]
            if (p >= 0) {
                val g = p * 8; val h = p * GridModel.BONE
                val ax = rx - b[h + 1]; val ay = ry - b[h + 2]
                rx = pose[g + 6] + pose[g + 2] * ax + pose[g + 3] * ay; ry = pose[g + 7] + pose[g + 4] * ax + pose[g + 5] * ay
                val k = co * pose[g] - si * pose[g + 1]; si = si * pose[g] + co * pose[g + 1]; co = k
            }
            val e = drive[q + 2]; val ux = b[o + 3]; val uy = b[o + 4]
            val sxx = 1f + e * ux * ux; val sxy = e * ux * uy; val syy = 1f + e * uy * uy
            val g = i * 8
            pose[g] = co; pose[g + 1] = si
            pose[g + 2] = co * sxx - si * sxy; pose[g + 3] = co * sxy - si * syy
            pose[g + 4] = si * sxx + co * sxy; pose[g + 5] = si * sxy + co * syy
            pose[g + 6] = rx; pose[g + 7] = ry
        }
        val a = m.pts
        val x = x; val v = v; val c = c; val to = to; val fo = fo; val ro = ro; val d = d; val before = before; val by = by; val share = share; val from = from
        // where the bones carry each point, and what draws it there
        val i0 = drive[at]; val i1 = drive[at + 1]; val i2 = drive[at + 2]; val i3 = drive[at + 3]; val i4 = drive[at + 4]; val i5 = drive[at + 5]
        val per = m.steps.toFloat()
        var next = from[0]
        for (i in 0 until n) {
            val o = i * GridModel.POINT; val p = i * 2
            val px = a[o]; val py = a[o + 1]
            var tx = px; var ty = py
            var k = next; next = from[i + 1]
            while (k < next) {
                val g = by[k] * 8; val w = share[k * 3]; val ax = share[k * 3 + 1]; val ay = share[k * 3 + 2]
                tx += w * (pose[g + 6] + pose[g + 2] * ax + pose[g + 3] * ay - px); ty += w * (pose[g + 7] + pose[g + 4] * ax + pose[g + 5] * ay - py)
                k++
            }
            if (fresh) { x[p] = tx; x[p + 1] = ty; c[p] = 1f; before[p] = tx; before[p + 1] = ty }
            val ox = x[p] - tx; val oy = x[p + 1] - ty
            d[p] = ox; d[p + 1] = oy; to[p] = tx; to[p + 1] = ty
            val h2 = a[o + 2]; val cc = a[o + 3]
            fo[p] = a[o + 4] - (i0 * px + i1 * py + i2) - h2 * ox - cc * (v[p] - (tx - before[p]) * per)
            fo[p + 1] = a[o + 5] - (i3 * px + i4 * py + i5) - h2 * oy - cc * (v[p + 1] - (ty - before[p + 1]) * per)
            before[p] = tx; before[p + 1] = ty
            ro[p] = 0f; ro[p + 1] = 0f
        }
        // the ties: what one does to its first point it does to the other the other way round
        val ends = ends; val tie = tie
        var l = 0; var q = 0
        while (l < ends.size) {
            val i = ends[l]; val j = ends[l + 1]
            val wi = tie[q]; val wj = tie[q + 1]; val lx = tie[q + 2]; val ly = tie[q + 3]
            val ex = x[j] - x[i]; val ey = x[j + 1] - x[i + 1]
            val co = (c[i] + c[j]) * 0.5f; val sn = (c[i + 1] + c[j + 1]) * 0.5f
            val fx = ex - (co * lx - sn * ly) + GridModel.TIE_DAMP * (v[j] - v[i])
            val fy = ey - (sn * lx + co * ly) + GridModel.TIE_DAMP * (v[j + 1] - v[i + 1])
            val ra = lx * ex + ly * ey; val rb = lx * ey - ly * ex
            fo[i] += wi * fx; fo[i + 1] += wi * fy; ro[i] += wi * ra; ro[i + 1] += wi * rb
            fo[j] -= wj * fx; fo[j + 1] -= wj * fy; ro[j] += wj * ra; ro[j + 1] += wj * rb
            l += 2; q += 4
        }
        pull.fill(0f)
        for (i in 0 until n) {
            val p = i * 2
            val ra = ro[p]; val rb = ro[p + 1]
            val r = sqrt(ra * ra + rb * rb)
            if (r > 1e-9f) { c[p] = ra / r; c[p + 1] = rb / r } else { c[p] = 1f; c[p + 1] = 0f }
            val tx = to[p]; val ty = to[p + 1]
            // (the damping taken half way through the step: as close with far fewer of them)
            val go = dt / (1f + a[i * GridModel.POINT + 3] * dt * 0.5f)
            var wx = v[p] + fo[p] * go; var wy = v[p + 1] + fo[p + 1] * go
            var zx = x[p] + wx * dt; var zy = x[p + 1] + wy * dt
            val far = sqrt((zx - tx) * (zx - tx) + (zy - ty) * (zy - ty))
            if (far > GridModel.MOST) { val k = GridModel.MOST / far; zx = tx + (zx - tx) * k; zy = ty + (zy - ty) * k; wx = 0f; wy = 0f }
            x[p] = zx; x[p + 1] = zy; v[p] = wx; v[p + 1] = wy
            val h2 = a[i * GridModel.POINT + 2]; val ox = d[p]; val oy = d[p + 1]
            for (k in from[i] until from[i + 1]) {
                val w = share[k * 3] * h2; val g = by[k] * 3
                pull[g] += w * ox; pull[g + 1] += w * oy; pull[g + 2] += w * (tx * oy - ty * ox)
            }
        }
        for (i in nb - 1 downTo 0) {
            val o = i * GridModel.BONE; val g = i * 3
            val p = b[o].toInt()
            if (p >= 0) for (k in 0 until 3) pull[p * 3 + k] += pull[g + k]
            if (b[o + 8] <= 0f) continue
            val torque = pull[g + 2] - (pose[i * 8 + 6] * pull[g + 1] - pose[i * 8 + 7] * pull[g])
            spin[i] += (b[o + 8] * torque / b[o + 5] - b[o + 6] * turn[i] - b[o + 7] * spin[i]) * dt
            turn[i] += spin[i] * dt
            if (abs(turn[i]) > 1f) { turn[i] = turn[i].coerceIn(-1f, 1f); spin[i] = 0f }
        }
        fresh = false
    }

    companion object {
        /** The neighbors that see every tie once, and the same tie seen from its other end. */
        private val ONCE = intArrayOf(0, 2, 4, 5, 8, 10, 12, 13)
        private val BACK = intArrayOf(1, 3, 7, 6, 9, 11, 15, 14)

        /** Loops at most: long enough for what the start did to die down. */
        const val LOOPS = 5
        /** Two loops that end this close to each other (frame units, radians) are the same one: the net has settled. */
        private const val SAME = 2.5e-4f
        /** The last moments of a loop compared for that: more than one, so they moved alike too. */
        const val TAIL = 6

        /** How many the last net took. */
        @Volatile var loops = 0

        /** Numbers per kept moment: every point's x and y, every bone's turn. */
        fun row(m: GridModel) = m.n * 2 + m.nb

        /** The ends of the loops [a] and [b] (whole ones, or only their [TAIL]) are the same. */
        fun settled(m: GridModel, a: FloatArray, b: FloatArray): Boolean {
            val k = TAIL * row(m)
            for (i in 1..k) if (!(abs(a[a.size - i] - b[b.size - i]) <= SAME)) return false
            return true
        }

        /** Two loops under [drive] (one loop of steps), [Jiggle.N] moments each: the last ones run, once the net has settled into it. */
        fun record(m: GridModel, drive: FloatArray): FloatArray {
            loops = 0
            val run = GridRun(m); val one = 6 + m.nb * 3; val per = m.steps / Jiggle.N; val row = row(m)
            var last = FloatArray(Jiggle.N * row); var now = FloatArray(Jiggle.N * row)
            val was = FloatArray(m.nb)
            for (loop in 0 until LOOPS) {
                now = last.also { last = now }; loops++
                for (g in 0 until m.steps) {
                    val keep = g % per == 0
                    if (keep) run.turn.copyInto(was)
                    run.step(drive, g * one)
                    if (keep) { run.d.copyInto(now, g / per * row); was.copyInto(now, g / per * row + m.n * 2) }
                }
                // (the one before may still have had to get there)
                if (loop > 0 && settled(m, last, now)) return now + now
            }
            return last + now
        }
    }
}

/**
 * Grid physics (Bones › Physics): the picture as a net of points held by the bones, so it bounces, squishes and holds together
 * like skin; what pulls on it pulls on the bones too. Bones with keyframes move the net and are not moved by it. Also behind
 * the outer skin of areas ([com.subspace.stickerlab.data.StiffPart.skin]), which works without it.
 */
object GridPhysics {
    /** Off (debug switch): every net on the processor. On: the graphics chip where it is the faster one ([chipPays]). */
    @Volatile var gpu = true
    /** What the last net was worked out on, and how long it took (ms). */
    @Volatile var last: String = ""

    fun on(m: Effect?): Boolean = m != null && m.p("physics") > 0.5f

    /** [el]'s bones [m] need a net. */
    fun needed(el: Element, m: Effect?): Boolean = m != null && el.boneSystem.bones.isNotEmpty() && (on(m) || el.boneSystem.parts.any { it.skin > 0f })

    internal fun pieces(cuts: List<CutLine>): List<DoubleArray> =
        cuts.flatMap { c -> c.points.zipWithNext { (ax, ay), (bx, by) -> doubleArrayOf(ax.toDouble(), ay.toDouble(), bx.toDouble(), by.toDouble()) } }

    internal fun crossed(lines: List<DoubleArray>, ax: Float, ay: Float, bx: Float, by: Float): Boolean {
        val x0 = min(ax, bx); val x1 = max(ax, bx); val y0 = min(ay, by); val y1 = max(ay, by)
        return lines.any { l ->
            max(l[0], l[2]) >= x0 && min(l[0], l[2]) <= x1 && max(l[1], l[3]) >= y0 && min(l[1], l[3]) <= y1 &&
                cross(ax.toDouble(), ay.toDouble(), bx.toDouble(), by.toDouble(), l[0], l[1], l[2], l[3])
        }
    }

    private fun <K, V> lru(most: Int) = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > most
    }
    /** A setting, size or picture that changes over the loop makes nets of its own: many small ones fit, up to [ROOM] numbers. */
    private const val KEPT = 400
    private const val ROOM = 5_000_000L
    private val models = lru<Made, GridModel>(KEPT)
    private val solved = lru<Key, Slot>(KEPT)
    /** How many nets were worked out so far. */
    @Volatile var runs = 0
        private set

    /** Lets go of the nets not used for the longest while there are too many. */
    private fun trim() {
        synchronized(solved) {
            var room = solved.entries.sumOf { it.value.size + it.key.v.size }
            val i = solved.entries.iterator()
            while (room > ROOM && i.hasNext()) { val e = i.next(); if (e.value.size > 0) { room -= e.value.size + e.key.v.size; i.remove() } }
        }
        synchronized(models) {
            var room = models.values.sumOf { it.pts.size.toLong() }
            val i = models.entries.iterator()
            while (room > ROOM / 4 && models.size > 1) { room -= i.next().value.pts.size; i.remove() }
        }
    }

    private class Slot {
        @Volatile var made: Pair<GridSway, Array<FloatArray>>? = null
        val size: Long get() = made?.first?.size ?: 0L
    }
    private class Key(val model: GridModel, val v: IntArray) {
        private val hash = System.identityHashCode(model) * 31 + v.contentHashCode()
        override fun hashCode() = hash
        override fun equals(other: Any?) = other is Key && other.model === model && other.v.contentEquals(v)
        /** The same but for how the last digits were rounded (another picture size). */
        fun near(o: Key): Boolean = o.model === model && o.v.size == v.size && v.indices.all { abs(v[it] - o.v[it]) <= 1 }
    }

    /** What a net is made of: [of] the settings and bones, the half size and the picture. */
    private class Made(val of: List<Any?>, val hw: Float, val hh: Float, val pic: PictureMask?) {
        private val ofHash = of.hashCode()
        private val w = (hw * 1000).roundToInt(); private val h = (hh * 1000).roundToInt()
        private val hash = ((ofHash * 31 + w) * 31 + h) * 31 + pic.hashCode()
        override fun hashCode() = hash
        override fun equals(other: Any?) = other is Made && other.hash == hash && other.w == w && other.h == h && other.pic == pic && other.of == of
        /** The same picture at another size: a pixel more or less at its edges. */
        fun near(o: Made): Boolean = o.ofHash == ofHash && abs(hw - o.hw) <= hw * 0.006f && abs(hh - o.hh) <= hh * 0.006f &&
            (if (pic == null || o.pic == null) pic === o.pic else pic.near(o.pic)) && o.of == of
    }

    /** The view, the thumbnails and the previews draw one picture at many sizes: one net does for all. (Within [models].) */
    private fun made(key: Made): GridModel? = models[key] ?: models.keys.firstOrNull { it.near(key) }?.let { models[it] }

    /** The net of [st] with the Bones settings [m]; null = it needs none, or has no size. */
    fun model(st: ElementState, m: Effect, plan: BonePlan, s: Float): GridModel? = modelOf(st, m, plan, s, onlyMade = false)

    private fun modelOf(st: ElementState, m: Effect, plan: BonePlan, s: Float, onlyMade: Boolean): GridModel? {
        val el = st.el; val sys = el.boneSystem
        if (!needed(el, m) || plan.tree.isEmpty()) return null
        val still = !on(m)
        val hw = st.hw / s; val hh = st.hh / s
        if (hw < 1e-3f || hh < 1e-3f) return null
        val gaps = m.p("gaps") > 0.5f
        val pic = BoneSkin.where(st, s, m.p("gapAt"))
        val key = Made(listOf(sys, m.params, el.forceFields, plan.key), hw, hh, pic?.second)
        synchronized(models) { made(key)?.let { return it } }
        if (onlyMade) return null

        val res = if (still) 24 else intArrayOf(15, 24, 36)[m.i("gridRes").coerceIn(0, 2)]
        val cell = 2f * max(hw, hh) * 1.02f / (res - 1)
        val nx = ceil(2f * hw / cell).toInt().coerceAtLeast(3) + 1; val ny = ceil(2f * hh / cell).toInt().coerceAtLeast(3) + 1
        val x0 = -cell * (nx - 1) / 2f; val y0 = -cell * (ny - 1) / 2f
        val n = nx * ny; val nb = plan.tree.size
        fun gx(i: Int) = x0 + i % nx * cell
        fun gy(i: Int) = y0 + i / nx * cell
        fun near(i: Int, k: Int): Int { val x = i % nx + GridModel.DX[k]; val y = i / nx + GridModel.DY[k]; return if (x in 0 until nx && y in 0 until ny) y * nx + x else -1 }

        // where the picture is: some of it lies in the point's cell
        fun around(room: Float) = BooleanArray(n) { i ->
            val (box, mask) = pic ?: return@BooleanArray true
            val fx = mask.n / (box[2] - box[0]); val fy = mask.n / (box[3] - box[1])
            val ax = ((gx(i) - room - box[0]) * fx).toInt(); val bx = ((gx(i) + room - box[0]) * fx).toInt()
            val ay = ((gy(i) - room - box[1]) * fy).toInt(); val by = ((gy(i) + room - box[1]) * fy).toInt()
            (ay..by).any { y -> (ax..bx).any { x -> mask.at(x, y) } }
        }
        val solid = around(cell * 0.5f); val cover = around(cell)
        if (solid.none { it }) { solid.fill(true); cover.fill(true) }

        // the outer skin of what [inside] says: its edge, two points thick
        fun rim(inside: BooleanArray): BooleanArray {
            val edge = BooleanArray(n) { i -> inside[i] && (0 until 8).any { k -> near(i, k).let { it < 0 || !inside[it] } } }
            return BooleanArray(n) { i -> inside[i] && (edge[i] || (0 until 4).any { k -> near(i, k).let { it >= 0 && edge[it] } }) }
        }
        // (never quite loose: it would fall apart into points)
        fun firm(v: Float) = 0.15f + 0.85f * v.coerceIn(0f, 1f)
        // what the bones add to the net's own values where they carry it, by their share
        val more = FloatArray(n); val edge = FloatArray(n)
        if (!still && plan.tree.any { it.bone.gridHold != 0f || it.bone.gridSkin != 0f }) {
            val w = FloatArray(nb + 1)
            for (i in 0 until n) {
                if (plan.skin != null) plan.skin.weights(gx(i) * s, gy(i) * s, w) else Jiggle.weights(plan.tree, gx(i) * s, gy(i) * s, s, m.p("smooth"), w)
                for (b in 0 until nb) { more[i] += w[b] * plan.tree[b].bone.gridHold; edge[i] += w[b] * plan.tree[b].bone.gridSkin }
            }
        }
        val tight = FloatArray(n) { if (still) 0f else firm(m.p("gridHold") + more[it]) }
        val skin = FloatArray(n); val soft = FloatArray(n) { 1f }
        if (!still && (m.p("gridSkin") > 0f || edge.any { it > 0f })) rim(solid).forEachIndexed { i, on -> if (on) skin[i] = (m.p("gridSkin") + edge[i]).coerceIn(0f, 1f) }
        // (what an area leaves alone stays as an area below it, or the effect, has it)
        val firmer = FloatArray(n); val rigid = FloatArray(n)
        val loose = FloatArray(n)
        for (p in sys.working) {
            // (the area reaches into the point's cell: what lies along its edge is in it too)
            val within = BooleanArray(n) { solid[it] && IN_CELL.any { (x, y) -> p.holds(gx(it) + x * cell, gy(it) + y * cell) } }
            if (!still) for (i in 0 until n) if (within[i]) {
                if (p.hold != 0f) firmer[i] = p.hold
                if (p.amount > 0f) rigid[i] = p.amount * 0.9f
                if (p.floppy != 1f) soft[i] = p.floppy
                tight[i] = max(firm(m.p("gridHold") + more[i] + firmer[i]), rigid[i])
            }
            if (!still && p.jiggle > 0f) deep(within, nx, ny).forEachIndexed { i, d -> if (within[i]) loose[i] = p.jiggle * d }
            if (still && p.skin > 0f) for (i in 0 until n) if (within[i]) soft[i] = 1f - p.skin * 0.7f
            if (p.skin > 0f) {
                val rim = rim(within)
                for (i in 0 until n) if (rim[i]) skin[i] = max(skin[i], p.skin) else if (still && within[i]) tight[i] = max(tight[i], p.skin * 0.6f)
            }
        }

        // (jelly: held less by what is around it, but not by its skin)
        for (i in 0 until n) if (loose[i] > 0f) tight[i] += (min(tight[i], JELLY) - tight[i]) * loose[i]

        val lines = pieces(sys.cuts)
        val pts = FloatArray(n * GridModel.POINT)
        val wt = FloatArray(nb + 1); val f = FloatArray(2)
        val inertia = FloatArray(nb)
        // (a tie across a finer grid stands for less: as strong for the same picture, as far as the steps carry)
        val fine = (res / 24f) * (res / 24f)
        val most = if (res > 30) 768 else 480
        fun pull(b: com.subspace.stickerlab.data.Bone) = (m.p("gridPull") + b.gridPull).coerceIn(0f, 1f)
        val pullMost = plan.tree.maxOf { pull(it.bone) }
        var need = 0f
        val give = FloatArray(n); val swing = FloatArray(n)
        for (i in 0 until n) {
            val o = i * GridModel.POINT
            val px = gx(i); val py = gy(i)
            pts[o] = px; pts[o + 1] = py
            if (plan.skin != null) plan.skin.weights(px * s, py * s, wt) else Jiggle.weights(plan.tree, px * s, py * s, s, m.p("smooth"), wt)
            var stiff = wt[nb] * 0.5f; var spring = wt[nb] * 0.5f
            var squish = m.p("gridSquish"); var bounce = m.p("gridBounce")
            for (b in 0 until nb) plan.tree[b].bone.let { stiff += wt[b] * it.stiffness; spring += wt[b] * it.spring; squish += wt[b] * it.gridSquish; bounce += wt[b] * it.gridBounce }
            // the four that carry it most, with all of the bones' share
            val all = 1f - wt[nb]
            val carry = (0 until nb).filter { wt[it] > 0f }.sortedByDescending { wt[it] }.take(4)
            val sum = carry.sumOf { wt[it].toDouble() }.toFloat()
            carry.forEachIndexed { k, b ->
                val w = wt[b] / sum * all
                pts[o + 6 + k * 2] = b.toFloat(); pts[o + 7 + k * 2] = w
                if (solid[i]) { var on = b; while (on >= 0) { val r = plan.tree[on].from; inertia[on] += w * ((px - r.x) * (px - r.x) + (py - r.y) * (py - r.y)); on = plan.tree[on].parent } }
            }
            val free = gaps && !solid[i]
            val cycles: Float; var zeta: Float
            when {
                // (no picture there: it goes along with the points around it)
                free -> { cycles = 1.5f; zeta = 2f }
                still -> { cycles = 8f * soft[i]; zeta = 1f }
                else -> {
                    val q = (1f - (squish.coerceIn(0f, 1f) * soft[i]).coerceIn(0f, 1f)) * (1f - 0.8f * loose[i])
                    cycles = (1.2f + 10f * q * q) * (0.5f + (stiff + m.p("stiffness")).coerceIn(0f, 1f))
                    zeta = (0.95f - 0.9f * (bounce.coerceIn(0f, 1f) + (spring - 0.5f + m.p("spring")) * 0.6f)).coerceIn(0.06f, 1.2f)
                    zeta += (min(zeta, 0.16f) - zeta) * loose[i]
                    give[i] = 1f - q; swing[i] = ((0.95f - zeta) / 0.8f).coerceIn(0f, 1f)
                }
            }
            val w0 = 2f * PI.toFloat() * cycles
            pts[o + 2] = w0 * w0; pts[o + 3] = 2f * zeta * w0
            if (!still && el.forceFields.isNotEmpty()) {
                ForceFields.total(el.forceFields, px * s, py * s, s, 0, f)
                pts[o + 4] = f[0] * Jiggle.FIELD_K / s * m.p("amount"); pts[o + 5] = f[1] * Jiggle.FIELD_K / s * m.p("amount")
            }
            for (k in 0 until 16) {
                val j = near(i, k)
                if (j < 0) continue
                val other = gaps && !solid[j]
                val hold = when {
                    free -> if (k < 8) 0.5f else 0f
                    other -> 0f
                    else -> max(min(tight[i], tight[j]), min(skin[i], skin[j]))
                }
                if (hold <= 0f || lines.isNotEmpty() && crossed(lines, px, py, gx(j), gy(j))) continue
                pts[o + GridModel.LINKS + k] = hold * hold * (if (k < 8) GridModel.NEAR else GridModel.FAR) * (if (still) 1f else fine)
            }
            var ties = 0f
            for (k in 0 until 16) ties += 2f * pts[o + GridModel.LINKS + k]
            // (a bone the net turns gives some of the pull back)
            need = max(need, calm(pts[o + 2] * (1f + pullMost) + ties, GridModel.TIE_DAMP * ties))
        }
        // as many steps as this net needs to stay calm, not those of the firmest one there is
        val steps = (ceil(need / Jiggle.N).toInt() * Jiggle.N).coerceIn(4 * Jiggle.N, most)
        val keyed = sys.anim.takeIf { it.active }?.tracks?.filter { it.keys.isNotEmpty() }?.map { it.boneId }.orEmpty().toSet()
        val bones = FloatArray(nb * GridModel.BONE)
        plan.tree.forEachIndexed { i, tb ->
            val o = i * GridModel.BONE
            val dx = tb.to.x - tb.from.x; val dy = tb.to.y - tb.from.y; val len = hypot(dx, dy).coerceAtLeast(1e-4f)
            val w0 = 2f * PI.toFloat() * (1f + 6f * (tb.bone.stiffness + m.p("stiffness")).coerceIn(0f, 1f))
            bones[o] = tb.parent.toFloat(); bones[o + 1] = tb.from.x; bones[o + 2] = tb.from.y; bones[o + 3] = dx / len; bones[o + 4] = dy / len
            bones[o + 5] = max(inertia[i], 1e-3f); bones[o + 6] = w0 * w0
            bones[o + 7] = 2f * w0 * (0.8f - 0.6f * (tb.bone.spring + m.p("spring")).coerceIn(0f, 1f))
            bones[o + 8] = if (still || plan.of(i) in keyed) 0f else pull(tb.bone)
        }
        return GridModel(nx, ny, x0, y0, cell, cell, pts, bones, steps, still, solid, BooleanArray(n) { skin[it] > 0f }, sys.cuts, cover, skin, give, swing)
            .let { new -> synchronized(models) { made(key) ?: new.also { models[key] = it } } }
    }

    /** How firmly the points in the middle of a [com.subspace.stickerlab.data.StiffPart.jiggle] of 1 hold together. */
    private const val JELLY = 0.2f

    /** How deep in [inside] each point of an [nx] × [ny] net lies: about 0 at its edge, 1 where it is furthest from it, softly in between. */
    fun deep(inside: BooleanArray, nx: Int, ny: Int): FloatArray {
        // the nearest point outside is beside one that is inside: only those (and what lies around the net) are looked at
        val rim = ArrayList<Int>()
        for (y in -1..ny) for (x in -1..nx) {
            fun of(a: Int, b: Int) = a in 0 until nx && b in 0 until ny && inside[b * nx + a]
            if (!of(x, y) && (of(x - 1, y) || of(x + 1, y) || of(x, y - 1) || of(x, y + 1))) { rim += x; rim += y }
        }
        val far = FloatArray(inside.size)
        for (i in inside.indices) if (inside[i]) {
            var d = Int.MAX_VALUE
            for (k in rim.indices step 2) { val a = rim[k] - i % nx; val b = rim[k + 1] - i / nx; d = min(d, a * a + b * b) }
            far[i] = sqrt(d.toFloat())
        }
        val most = far.max()
        return FloatArray(far.size) { i -> if (!inside[i]) 0f else ((far[i] - 0.5f) / (most - 0.5f)).let { it * it * (3f - 2f * it) } }
    }

    /** Places in a point's cell, the middle first. */
    private val IN_CELL = listOf(0f to 0f) + (-2..2).flatMap { y -> (-2..2).map { x -> x * 0.24f to y * 0.24f } }

    /** Steps per loop that a spring pulling with [pull] and damped by [damp] (that of the ties: a point's own always holds) can be worked out in: it blows up where pull / steps² + 2 damp / steps gets to 4. */
    private fun calm(pull: Float, damp: Float): Float = (damp + sqrt(damp * damp + 2.2f * pull)) / 2.2f

    /** Smoothly between the samples [v] of a loop, at [k] + [f]. */
    private fun curve(v: FloatArray, k: Int, f: Float): Float {
        val n = v.size
        val a = v[(k + n - 1) % n]; val b = v[k]; val c = v[(k + 1) % n]; val d = v[(k + 2) % n]
        return b + 0.5f * f * (c - a + f * (2f * a - 5f * b + 4f * c - d + f * (3f * (b - c) + d - a)))
    }

    /** What drives [m] over the loop, step by step ([GridRun.step]): the element's way ([worlds], local → frame, [s] pixels) and its bones' turns and stretches. */
    fun drive(m: GridModel, worlds: List<Matrix>, s: Float, amount: Float, angles: Array<FloatArray>, stretch: Array<FloatArray>,
        /** What a felt drift is like at each sample (as for [Jiggle.solveFull]). */
        drift: List<android.graphics.PointF>? = null,
    ): FloatArray {
        val n = Jiggle.N; val one = 6 + m.nb * 3; val per = m.steps / n
        val acc = Array(6) { FloatArray(n) }
        if (!m.still) {
            val w = worlds.map { x -> FloatArray(9).also { x.getValues(it) }.also { it[2] /= s; it[5] /= s } }
            // the way of each part in each step (not over a jump)
            val jumps = Jiggle.jumps(worlds, s)
            val steps = Array(6) { i -> DoubleArray(n) { k -> (w[(k + 1) % n][i] - w[k][i]).toDouble() }.also { v -> jumps?.let { Jiggle.bridge(v, it) } } }
            for (k in 0 until n) {
                val b = w[k]
                val det = b[0] * b[4] - b[1] * b[3]
                if (abs(det) < 1e-4f) continue
                fun dd(i: Int) = ((steps[i][k] - steps[i][(k + n - 1) % n]) * n * n * amount).toFloat()
                for (i in 0 until 3) {
                    // (held back by a drift: as if it sped up that way all the time)
                    val go = if (i == 2) drift?.get(k) else null
                    val x = dd(i) + (go?.x ?: 0f) / s * amount; val y = dd(3 + i) + (go?.y ?: 0f) / s * amount; val most = 400f
                    acc[i][k] = ((b[4] * x - b[1] * y) / det).coerceIn(-most, most); acc[3 + i][k] = ((b[0] * y - b[3] * x) / det).coerceIn(-most, most)
                }
            }
        }
        val out = FloatArray(m.steps * one)
        for (g in 0 until m.steps) {
            val k = g / per; val f = (g % per) / per.toFloat(); val o = g * one
            for (i in 0 until 6) out[o + i] = acc[i][k] + (acc[i][(k + 1) % n] - acc[i][k]) * f
            for (b in 0 until m.nb) {
                val r = Math.toRadians(curve(angles[b], k, f).toDouble())
                out[o + 6 + b * 3] = cos(r).toFloat(); out[o + 7 + b * 3] = sin(r).toFloat(); out[o + 8 + b * 3] = curve(stretch[b], k, f)
            }
        }
        return out
    }

    /**
     * [sol], the bones' own swing, with the net on top: how the net sways, and the bones turned by it. [m] = the Bones settings
     * without what changes over the loop. [worlds] = where the element is at each of the [Jiggle.N] samples.
     * [rough] = nobody waits: a net not worked out yet sways as the element's last one did, and [rough] is told.
     */
    fun extend(sol: JiggleSol, st: ElementState, m: Effect?, amount: Float, plan: BonePlan, limits: List<Pair<Float, Float>?>?, worlds: List<Matrix>, s: Float, rough: (() -> Unit)? = null, drift: List<android.graphics.PointF>? = null): JiggleSol {
        if (m == null) return sol
        val made = modelOf(st, m, plan, s, onlyMade = rough != null)
        if (made == null && (rough == null || !needed(st.el, m) || plan.tree.isEmpty())) return sol
        if (made == null) { rough!!(); return lately(sol, st.el.id, limits) }
        val model: GridModel = made
        val n = Jiggle.N; val nb = model.nb
        val keyed = st.el.boneSystem.anim.takeIf { it.active }
        val angles = Array(nb) { sol.angles[it].copyOf() }; val stretch = Array(nb) { sol.stretch[it].copyOf() }
        if (keyed != null) for (k in 0 until n) {
            val a = plan.angles(keyed, k / n.toFloat()); val e = plan.stretches(keyed, k / n.toFloat())
            for (b in 0 until nb) { angles[b][k] += a[b]; stretch[b][k] += e[b] }
        }
        val drive = drive(model, worlds, s, amount, angles, stretch, drift)
        val key = Key(model, IntArray(drive.size) { (drive[it] * if (it % (6 + nb * 3) < 6) 50f else 2000f).roundToInt() })
        // (nets do not wait for each other, only for the same one being worked out already)
        val slot = synchronized(solved) {
            solved[key] ?: solved.keys.firstOrNull { it.near(key) }?.let { solved[it] } ?: if (rough != null) null else Slot().also { solved[key] = it }
        }
        if (rough != null && slot?.made == null) { rough(); return lately(sol, st.el.id, limits) }
        val net = slot!!.made ?: synchronized(slot) { slot.made ?: (if (atRest(model, drive)) resting(model) else settle(model, drive)).also { slot.made = it } }
            .also { if (rough == null) trim() }
        synchronized(latest) { latest[st.el.id] = net }
        return with(sol, net, limits)
    }

    /** The net each element had last. */
    private val latest = lru<String, Pair<GridSway, Array<FloatArray>>>(16)

    private fun lately(sol: JiggleSol, id: String, limits: List<Pair<Float, Float>?>?): JiggleSol =
        synchronized(latest) { latest[id] }?.takeIf { it.second.size == sol.angles.size }?.let { with(sol, it, limits) } ?: sol

    private fun with(sol: JiggleSol, net: Pair<GridSway, Array<FloatArray>>, limits: List<Pair<Float, Float>?>?): JiggleSol {
        val (sway, turns) = net
        val out = Array(turns.size) { b -> FloatArray(Jiggle.N) { k ->
            val a = sol.angles[b][k] + turns[b][k]
            limits?.getOrNull(b)?.let { (neg, pos) -> a.coerceIn(-max(neg, 0f), max(pos, 0f)) } ?: a
        } }
        return JiggleSol(out, sol.stretch, sway)
    }

    /** Nothing ever moves [m] or pulls on it: it stays as it is. */
    private fun atRest(m: GridModel, drive: FloatArray): Boolean {
        for (i in 0 until m.n) if (m.pts[i * GridModel.POINT + 4] != 0f || m.pts[i * GridModel.POINT + 5] != 0f) return false
        val one = 6 + m.nb * 3
        return drive.indices.all { val k = it % one; abs(drive[it] - if (k >= 6 && k % 3 == 0) 1f else 0f) < 1e-6f }
    }

    private fun resting(m: GridModel) = FloatArray(m.n * 2).let { d -> GridSway(m, Array(Jiggle.N) { d }) } to Array(m.nb) { FloatArray(Jiggle.N) }

    /** The shortest a point's step took on either so far (ns). */
    @Volatile private var processor = Double.MAX_VALUE
    @Volatile private var chip = Double.MAX_VALUE

    /**
     * A net is small for the chip, and it is waited for after every loop: on a phone one took almost a second there. So
     * the processor goes first; the chip is tried once that turns out to be slow, and used if it is faster.
     */
    private fun chipPays(m: GridModel): Boolean = when {
        processor == Double.MAX_VALUE -> false
        chip == Double.MAX_VALUE -> processor * m.n * m.steps * GridRun.LOOPS > SLOW
        else -> chip < processor
    }
    private const val SLOW = 800e6

    /** Works the net out; the kept loops run into each other, so the end meets the start. */
    private fun settle(m: GridModel, drive: FloatArray): Pair<GridSway, Array<FloatArray>> {
        val t0 = System.nanoTime()
        runs++
        val fast = if (gpu && chipPays(m)) GridGpu.record(m, drive) else null
        val raw = fast ?: GridRun.record(m, drive)
        last = "%s, %d points, %d × %d steps, %.0f ms".format(java.util.Locale.US, if (fast != null) "graphics chip" else "processor", m.n, GridRun.loops, m.steps, (System.nanoTime() - t0) / 1e6)
        ((System.nanoTime() - t0).toDouble() / (m.n.toDouble() * m.steps * GridRun.loops)).let { r -> if (fast != null) chip = min(chip, r) else processor = min(processor, r) }
        val n = Jiggle.N; val row = GridRun.row(m)
        fun v(k: Int, i: Int): Float {
            val f = k / n.toFloat(); val w = f * f * (3 - 2 * f)
            val x = raw[(n + k) * row + i] * (1 - w) + raw[k * row + i] * w
            return if (x.isFinite()) x else 0f
        }
        return GridSway(m, Array(n) { k -> GridModel.eased(FloatArray(m.n * 2) { v(k, it) }) }) to
            Array(m.nb) { b -> FloatArray(n) { k -> Math.toDegrees(v(k, m.n * 2 + b).toDouble()).toFloat() } }
    }

    /** The net in real time (the Bone Editor's physics handle), beside [Jiggle.Live]. */
    class Live(val model: GridModel, world: Matrix, private val s: Float) {
        private val run = GridRun(model)
        private val drive = FloatArray(6 + model.nb * 3)
        private val w = FloatArray(9).also { world.getValues(it) }
        private var was: Pair<FloatArray, FloatArray>? = null
        private var rest = 0.0
        val moving: Boolean get() = run.moving

        /** [dt] loops on: the element accelerated by ([ax], [ay]) (frame pixels per loop²), its bones now at [angles] and [stretch]. */
        fun step(dt: Double, ax: Double, ay: Double, amount: Float, angles: FloatArray, stretch: FloatArray) {
            val det = w[0] * w[4] - w[1] * w[3]
            if (!model.still && abs(det) > 1e-4f) {
                drive[2] = ((w[4] * ax - w[1] * ay) / det / s * amount).toFloat().coerceIn(-400f, 400f)
                drive[5] = ((w[0] * ay - w[3] * ax) / det / s * amount).toFloat().coerceIn(-400f, 400f)
            }
            val (a0, e0) = was ?: (angles to stretch)
            rest += dt * model.steps
            val n = rest.toInt().coerceAtMost(240); rest = (rest - n).coerceAtMost(1.0)
            for (k in 1..n) {
                val f = k / n.toFloat()
                for (b in 0 until model.nb) {
                    val r = Math.toRadians((a0[b] + (angles[b] - a0[b]) * f).toDouble())
                    drive[6 + b * 3] = cos(r).toFloat(); drive[7 + b * 3] = sin(r).toFloat(); drive[8 + b * 3] = e0[b] + (stretch[b] - e0[b]) * f
                }
                run.step(drive, 0)
            }
            if (n > 0) was = angles to stretch
        }

        fun now() = GridNow(model, GridModel.eased(run.d))
        /** [angles] with what the net turns the bones by (degrees). */
        fun turned(angles: FloatArray) = FloatArray(angles.size) { angles[it] + Math.toDegrees(run.turn[it].toDouble()).toFloat().let { a -> if (a.isFinite()) a else 0f } }
    }
}
