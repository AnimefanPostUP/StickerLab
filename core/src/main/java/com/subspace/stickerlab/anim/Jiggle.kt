package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.squishNow
import android.graphics.Matrix
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import com.subspace.stickerlab.data.TreeBone
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** The bone system of an element at one moment: its bones as a tree and how each one is turned (local pixels). */
class BonePose(
    val tree: List<TreeBone>,
    /** Element local pixels → layer pixels. */
    val world: Matrix,
    /** Per tree bone: its bend (and its parents') in local pixels. */
    val bones: Array<Matrix>,
    /** Frame size in pixels (joint coordinates are relative to it). */
    val s: Float,
    /** How much each bone carries a point (null = the automatic blend by distance). */
    val skin: Skin? = null,
    /** Grid physics: what the net adds to the bones. */
    val grid: GridNow? = null,
)

/** Skin weights of a local point (pixels): per tree bone, the body (does not move) last. */
fun interface Skin {
    fun weights(x: Float, y: Float, out: FloatArray)
    /** Equal for skins that give the same weights; null = not known ([MeshWeights]). */
    val key: Any? get() = null
    /** The cuts in the picture: the mesh comes apart there ([TornMesh]). */
    val cuts: List<com.subspace.stickerlab.data.CutLine> get() = emptyList()
    /** How far apart the places are it blends between (local pixels). */
    val step: Float get() = 0f
    /** As [weights], from the places [open] says yes to only (not across a cut); null = from all. */
    fun weights(x: Float, y: Float, out: FloatArray, open: ((Float, Float) -> Boolean)?) = weights(x, y, out)
}

/** Bend angles (degrees) and stretches (share of the length) of every tree bone at the [Jiggle.N] samples. */
class JiggleSol(
    val angles: Array<FloatArray>, val stretch: Array<FloatArray>,
    /** Grid physics: how the net sways over the loop (the angles have what it does to the bones). */
    val grid: GridSway? = null,
)

/**
 * Floppiness: every bone is a damped spring (angle) driven by how its root joint is accelerated
 * by the element's motion (and how the bone is turned). The loop is periodic, so the steady
 * state is solved exactly per harmonic (no warm-up, no seam): the GIF loops seamlessly.
 */
object Jiggle {
    /** Samples per loop. */
    const val N = 48
    /** How much a push along a bone bends it (compared to a push across it). */
    private const val ALONG = 0.45

    /** Natural frequency (radians per loop) and damping ratio of a bone. */
    fun spring(stiffness: Float, spring: Float): Pair<Double, Double> {
        val st = stiffness.coerceIn(0f, 1f).toDouble()
        val sp = spring.coerceIn(0f, 1f).toDouble()
        val cycles = 0.6 + 7.0 * st.pow(1.4)
        return 2 * PI * cycles to (0.8 - 0.75 * sp)
    }

    /**
     * Bend angles (degrees) of every tree bone at the [N] sample times. [worlds] = the element's
     * local → frame matrix at each sample; [s] = frame size in pixels. [stiff] / [spring] shift the
     * painted values of all bones; [amount] scales the result.
     */
    fun solve(tree: List<TreeBone>, worlds: List<Matrix>, s: Float, amount: Float, stiff: Float, spring: Float, limits: List<Pair<Float, Float>>? = null, fields: List<ForceField> = emptyList()): Array<FloatArray> =
        solveFull(tree, worlds, s, amount, stiff, spring, limits, fields).angles

    /** The animated pose (keyframes of [anim]) of the bones at each of the [N] samples, for [solveFull]'s `posed`. */
    fun posedSamples(tree: List<TreeBone>, anim: com.subspace.stickerlab.data.BoneAnim, s: Float): List<Array<Matrix>> = List(N) { k ->
        val t = k / N.toFloat()
        pose(tree, anim.angles(tree, t), s, anim.stretches(tree, t))
    }

    /** [solve] with the stretch of every bone (pushed along itself: squashes; pulled: stretches), by its painted stretch. */
    /**
     * Force fields ([fields], the element's own) pull on the tip of each bone: a steady push over the loop (the element's
     * space; it turns with the element), bending the bones toward / away from them; on top of the motion's.
     */
    fun solveFull(tree: List<TreeBone>, worlds: List<Matrix>, s: Float, amount: Float, stiff: Float, spring: Float, limits: List<Pair<Float, Float>?>? = null, fields: List<ForceField> = emptyList(),
        /** The bones' animated pose per sample ([posedSamples]): the physics then swings around it, as if it were the rest pose. */
        posed: List<Array<Matrix>>? = null,
        /** Per bone: its own share of [amount], and the bone it stands for ([BonePlan]). */
        amounts: FloatArray? = null, like: IntArray? = null,
        /** The hierarchy's force fields in the frame, at each sample ([SceneFields.onBones]). */
        scene: List<List<ForceField>>? = null,
        /** What a felt drift is like at each sample ([BoneSolver.driftOf], frame pixels per loop squared). */
        drift: List<android.graphics.PointF>? = null,
    ): JiggleSol {
        val blown = scene != null || drift != null
        val jumps = jumps(worlds, s)
        val n = worlds.size
        val pts = FloatArray(4)
        val fv = FloatArray(2)
        val stretch = Array(tree.size) { FloatArray(n) }
        val angles = Array(tree.size) { i ->
            val tb = tree[i]
            val amt = amount * (amounts?.getOrNull(i) ?: 1f)
            val fx = tb.from.x * s; val fy = tb.from.y * s
            val dx = (tb.to.x - tb.from.x) * s; val dy = (tb.to.y - tb.from.y) * s
            val len = hypot(dx, dy).coerceAtLeast(1f)
            // the scene's fields on the tip, where it is in the frame at every sample
            val gx = DoubleArray(if (blown) n else 0); val gy = DoubleArray(gx.size)
            // root position and bone angle in the frame at every sample
            val px = DoubleArray(n); val py = DoubleArray(n); val ang = DoubleArray(n)
            for (k in 0 until n) {
                pts[0] = fx; pts[1] = fy; pts[2] = fx + dx; pts[3] = fy + dy
                posed?.getOrNull(k)?.getOrNull(i)?.mapPoints(pts)
                worlds[k].mapPoints(pts)
                px[k] = pts[0].toDouble(); py[k] = pts[1].toDouble()
                ang[k] = atan2((pts[3] - pts[1]).toDouble(), (pts[2] - pts[0]).toDouble())
                if (blown) {
                    fv[0] = 0f; fv[1] = 0f
                    if (scene != null) ForceFields.total(scene[k], pts[2], pts[3], s, like?.getOrNull(i) ?: i, fv)
                    drift?.get(k)?.let { fv[0] -= it.x / FIELD_K; fv[1] -= it.y / FIELD_K }
                    val l = hypot(pts[2] - pts[0], pts[3] - pts[1]).coerceAtLeast(1f)
                    gx[k] = (fv[0] * FIELD_K / l).toDouble(); gy[k] = (fv[1] * FIELD_K / l).toDouble()
                }
            }
            // unwrap the angle over the loop (a full spin adds 2π per loop: keep the steps short)
            val step = DoubleArray(n) { k ->
                var d = ang[(k + 1) % n] - ang[k]
                while (d > PI) d -= 2 * PI
                while (d < -PI) d += 2 * PI
                d
            }
            val sx = DoubleArray(n) { k -> px[(k + 1) % n] - px[k] }; val sy = DoubleArray(n) { k -> py[(k + 1) % n] - py[k] }
            if (jumps != null) for (v in listOf(step, sx, sy)) bridge(v, jumps)
            val nn = (n * n).toDouble()
            // a push along the bone bends it too (a bone is never perfectly straight): outward,
            // away from the element's center, so ears / hair flop apart on a bounce
            val side = run {
                val c = (dx * fy - dy * fx).toDouble() // bone × (root − center)
                if (kotlin.math.abs(c) < 1e-3) 1.0 else -kotlin.math.sign(c)
            }
            // force fields on the bone's tip (rest pose, the element's space): one force over the loop
            var fieldX = 0f; var fieldY = 0f
            if (fields.isNotEmpty()) {
                ForceFields.total(fields, tb.to.x * s, tb.to.y * s, s, like?.getOrNull(i) ?: i, fv)
                fieldX = fv[0] * FIELD_K; fieldY = fv[1] * FIELD_K
            }
            // drive: the root's acceleration across the bone, and the bone's angular acceleration
            val u = DoubleArray(n) { k ->
                val km = (k - 1 + n) % n
                val ax = (sx[k] - sx[km]) * nn
                val ay = (sy[k] - sy[km]) * nn
                val cx = cos(ang[k]); val cy = sin(ang[k])
                val across = cx * ay - cy * ax
                val along = cx * ax + cy * ay
                val alpha = (step[k] - step[km]) * nn
                var drive = (-across + ALONG * side * along) / len - alpha
                if (fields.isNotEmpty()) {
                    // a field's force on the tip, in the frame (it turns with the element)
                    fv[0] = fieldX; fv[1] = fieldY
                    worlds[k].mapVectors(fv)
                    drive += (cx * fv[1] - cy * fv[0]) / len
                }
                if (blown) drive += cx * gy[k] - cy * gx[k]
                drive
            }
            val (w0, zeta) = spring(tb.bone.stiffness + stiff, tb.bone.spring + spring)
            val out = steadyState(u, w0, zeta)
            if (tb.bone.stretch > 0f || tb.bone.squishNow > 0f) {
                // the tip lags behind the root along the bone: accelerating toward the tip squashes it
                val v = DoubleArray(n) { k ->
                    val km = (k - 1 + n) % n
                    val ax = (sx[k] - sx[km]) * nn
                    val ay = (sy[k] - sy[km]) * nn
                    var vv = -(cos(ang[k]) * ax + sin(ang[k]) * ay) / len
                    if (fields.isNotEmpty()) {
                        fv[0] = fieldX; fv[1] = fieldY
                        worlds[k].mapVectors(fv)
                        vv += (cos(ang[k]) * fv[0] + sin(ang[k]) * fv[1]) / len
                    }
                    if (blown) vv += cos(ang[k]) * gx[k] + sin(ang[k]) * gy[k]
                    vv
                }
                val e = steadyState(v, w0, zeta)
                for (k in 0 until n) stretch[i][k] = stretchOf(e[k] * amt, tb.bone.stretch, tb.bone.squishNow)
            }
            val lim = limits?.getOrNull(i)
            if (lim != null) FloatArray(n) { k -> soft(Math.toDegrees(out[k] * amt).toFloat(), lim.first, lim.second) }
            else {
                val maxRad = Math.toRadians(80.0)
                FloatArray(n) { k -> Math.toDegrees((out[k] * amt).coerceIn(-maxRad, maxRad)).toFloat() }
            }
        }
        return JiggleSol(angles, stretch)
    }

    /**
     * The steps (sample k to k + 1) in which the element is put somewhere else at once: a dash that starts over on the other side,
     * a path that jumps back at the loop's end, a teleport, a sudden mirroring. That is no movement: nothing is flung by it.
     * Told from a fast movement by the steps around it, which are far smaller. Null = none.
     */
    fun jumps(worlds: List<Matrix>, s: Float): BooleanArray? {
        val n = worlds.size
        if (n < 4) return null
        val v = worlds.map { m -> FloatArray(9).also { m.getValues(it) } }
        val det = FloatArray(n) { v[it][0] * v[it][4] - v[it][1] * v[it][3] }
        val far = FloatArray(n) { k -> val a = v[k]; val b = v[(k + 1) % n]; hypot(b[2] - a[2], b[5] - a[5]) / s }
        val turn = FloatArray(n) { k -> val a = v[k]; val b = v[(k + 1) % n]; kotlin.math.abs(BoneDrag.wrap(Math.toDegrees((atan2(b[3], b[0]) - atan2(a[3], a[0])).toDouble()).toFloat())) }
        val most = det.maxOf { kotlin.math.abs(it) }
        fun FloatArray.alone(k: Int, least: Float) = this[k] > least && this[k] > 3f * maxOf(this[(k + n - 1) % n], this[(k + 1) % n])
        val out = BooleanArray(n) { k ->
            val a = det[k]; val b = det[(k + 1) % n]
            // (one that turns over smoothly gets thin on the way)
            val over = a * b < 0f && minOf(kotlin.math.abs(a), kotlin.math.abs(b)) > 0.3f * most
            over || far.alone(k, JUMP) || (a * b > 0f && turn.alone(k, JUMP_TURN))
        }
        return out.takeIf { o -> o.any { it } && !o.all { it } }
    }

    /** The way done in each step ([v]), going on over the [jumps] as it did before and does after them. */
    fun bridge(v: DoubleArray, jumps: BooleanArray) {
        val n = v.size; val was = v.copyOf()
        for (k in 0 until n) if (jumps[k]) {
            var a = k; while (jumps[a]) a = (a + n - 1) % n
            var b = k; while (jumps[b]) b = (b + 1) % n
            v[k] = (was[a] + was[b]) / 2
        }
    }

    /** From how far on (share of the frame; degrees) a step can be a jump ([jumps]). */
    private const val JUMP = 0.05f
    private const val JUMP_TURN = 45f

    /** Force of a field on a bone against the motion's accelerations (frame pixels per loop squared per share of the frame). */
    const val FIELD_K = 40f

    /** How hard a steady drift holds back what goes with it: like an acceleration of so many times its way in a loop (a frame a loop turns a floppy bone by about 40°). */
    const val DRIFT_K = 8f

    /** Most a bone stretches or squashes (share of its length). */
    private const val MAX_STRETCH = 0.6f

    /**
     * A bone's stretch from its spring's swing [raw] and its painted [stretch] (longer, 0..1) and
     * [squish] (shorter, 0..1), softly held within +-[MAX_STRETCH].
     */
    fun stretchOf(raw: Double, stretch: Float, squish: Float = stretch): Float {
        val v = raw * 1.6 * (if (raw > 0) stretch else squish).coerceIn(0f, 1f)
        return (MAX_STRETCH * kotlin.math.tanh(v / MAX_STRETCH)).toFloat()
    }

    /**
     * Angle limits per tree bone (degrees it may turn each way: negative side, positive side):
     * [pct] (0..1, or the bone's own limit) of the room to its neighbors at its root joint, the bone
     * it hangs on and the bones beside it (those share the gap: half each, as both may turn). A
     * bone without neighbors has half a turn each way. Relative to the bone it hangs on, like the bend.
     */
    fun limits(tree: List<TreeBone>, pct: Float): List<Pair<Float, Float>> = tree.mapIndexed { i, tb ->
        val p = (tb.bone.limit ?: pct).coerceIn(0f, 1f).toDouble()
        val d0 = atan2((tb.to.y - tb.from.y).toDouble(), (tb.to.x - tb.from.x).toDouble())
        val nbrs = ArrayList<Pair<Double, Double>>()
        if (tb.parent >= 0) {
            val pb = tree[tb.parent]
            nbrs += atan2((pb.from.y - tb.from.y).toDouble(), (pb.from.x - tb.from.x).toDouble()) to 1.0
        }
        tree.forEachIndexed { j, o ->
            if (j != i && o.from.id == tb.from.id) nbrs += atan2((o.to.y - o.from.y).toDouble(), (o.to.x - o.from.x).toDouble()) to 0.5
        }
        // the nearest neighbor on each side (by angle), then its share of the gap
        var posGap = Double.MAX_VALUE; var posShare = 1.0
        var negGap = Double.MAX_VALUE; var negShare = 1.0
        for ((dn, share) in nbrs) {
            var g = dn - d0
            while (g <= 0) g += 2 * PI
            while (g > 2 * PI) g -= 2 * PI
            if (g < posGap) { posGap = g; posShare = share }
            if (2 * PI - g < negGap) { negGap = 2 * PI - g; negShare = share }
        }
        val pos = if (nbrs.isEmpty()) PI else minOf(PI, posGap * posShare)
        val neg = if (nbrs.isEmpty()) PI else minOf(PI, negGap * negShare)
        Math.toDegrees(neg * p).toFloat() to Math.toDegrees(pos * p).toFloat()
    }

    /** [deg] softly held inside -[neg]..[pos] (eases into the limit instead of a hard stop). */
    fun soft(deg: Float, neg: Float, pos: Float): Float = when {
        deg >= 0f -> if (pos <= 0f) 0f else pos * kotlin.math.tanh(deg / pos)
        else -> if (neg <= 0f) 0f else -neg * kotlin.math.tanh(-deg / neg)
    }

    /** Periodic solution of θ'' + 2ζω θ' + ω² θ = u (time in loops), per harmonic of the loop. */
    fun steadyState(u: DoubleArray, w0: Double, zeta: Double): DoubleArray {
        val n = u.size
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (m in 0 until n) {
            var a = 0.0; var b = 0.0
            for (k in 0 until n) {
                val ph = -2 * PI * m * k / n
                a += u[k] * cos(ph); b += u[k] * sin(ph)
            }
            // signed harmonic: m and n - m are the same frequency with opposite sign
            val om = 2 * PI * (if (m <= n / 2) m else m - n)
            val hr = w0 * w0 - om * om; val hi = 2 * zeta * w0 * om
            val d = hr * hr + hi * hi
            // (a + ib) / (hr + i hi)
            re[m] = (a * hr + b * hi) / d
            im[m] = (b * hr - a * hi) / d
        }
        return DoubleArray(n) { k ->
            var v = 0.0
            for (m in 0 until n) {
                val ph = 2 * PI * m * k / n
                v += re[m] * cos(ph) - im[m] * sin(ph)
            }
            v / n
        }
    }

    /** [a] + [b], value by value (a shorter [b] counts as 0 past its end). */
    fun sum(a: FloatArray, b: FloatArray): FloatArray = FloatArray(a.size) { a[it] + b.getOrElse(it) { 0f } }

    /** The angles at loop time [t] (between samples linearly). */
    fun at(sol: Array<FloatArray>, t: Float): FloatArray {
        val n = sol.firstOrNull()?.size ?: return FloatArray(0)
        val p = frac(t) * n
        val k = p.toInt() % n
        val f = p - p.toInt()
        return FloatArray(sol.size) { i -> sol[i][k] + (sol[i][(k + 1) % n] - sol[i][k]) * f }
    }

    /**
     * Bone matrices (local pixels): each bone turns about its root joint, on top of its parent's
     * turn, and stretches along itself by [stretch] (share of its length). A child is carried
     * to its parent's stretched tip, but not stretched itself by it (no shearing).
     */
    fun pose(tree: List<TreeBone>, angles: FloatArray, s: Float, stretch: FloatArray? = null): Array<Matrix> {
        val full = Array(tree.size) { Matrix() }
        val rigid = Array(tree.size) { Matrix() }
        val pt = FloatArray(2); val pr = FloatArray(2)
        for (i in tree.indices) {
            val tb = tree[i]
            val rx = tb.from.x * s; val ry = tb.from.y * s
            rigid[i].setRotate(angles.getOrElse(i) { 0f }, rx, ry)
            if (tb.parent >= 0) {
                val p = tb.parent
                val carry = Matrix(rigid[p])
                // where the parent's stretch puts this root, compared to its turn alone
                pt[0] = rx; pt[1] = ry; full[p].mapPoints(pt)
                pr[0] = rx; pr[1] = ry; rigid[p].mapPoints(pr)
                carry.postTranslate(pt[0] - pr[0], pt[1] - pr[1])
                rigid[i].postConcat(carry)
            }
            val e = stretch?.getOrNull(i) ?: 0f
            if (e != 0f) {
                val d = Math.toDegrees(atan2((tb.to.y - tb.from.y).toDouble(), (tb.to.x - tb.from.x).toDouble())).toFloat()
                full[i].setRotate(-d, rx, ry)
                full[i].postScale(1f + e, 1f, rx, ry)
                full[i].postRotate(d, rx, ry)
                full[i].postConcat(rigid[i])
            } else full[i].set(rigid[i])
        }
        return full
    }

    /**
     * Live physics (the Bone Editor's drag handle): every bone a damped spring driven by how its
     * root is accelerated, stepped in real time instead of solved over the loop. Same springs as
     * [solveFull]; time in loops.
     */
    class Live(
        val tree: List<TreeBone>, private val s: Float, private val fields: List<ForceField> = emptyList(),
        private val amounts: FloatArray? = null, private val like: IntArray? = null,
    ) {
        /** Each bone's force from the fields, in the frame (set by [setWorld]). */
        private val ffx = DoubleArray(tree.size)
        private val ffy = DoubleArray(tree.size)
        private val th = DoubleArray(tree.size)
        private val om = DoubleArray(tree.size)
        private val st = DoubleArray(tree.size)
        private val sv = DoubleArray(tree.size)
        /** Bone directions (radians) and lengths in the frame (no bend), see [setWorld]. */
        private val dir = DoubleArray(tree.size)
        private val len = DoubleArray(tree.size) { 1.0 }
        private val side = DoubleArray(tree.size) { i ->
            val tb = tree[i]
            val c = (tb.to.x - tb.from.x).toDouble() * tb.from.y - (tb.to.y - tb.from.y).toDouble() * tb.from.x
            if (kotlin.math.abs(c) < 1e-6) 1.0 else -kotlin.math.sign(c)
        }

        /** Where the bones are in the frame: the element's local -> frame [world] matrix. */
        fun setWorld(world: Matrix) {
            val p = FloatArray(4)
            tree.forEachIndexed { i, tb ->
                p[0] = tb.from.x * s; p[1] = tb.from.y * s; p[2] = tb.to.x * s; p[3] = tb.to.y * s
                world.mapPoints(p)
                dir[i] = atan2((p[3] - p[1]).toDouble(), (p[2] - p[0]).toDouble())
                len[i] = hypot((p[2] - p[0]).toDouble(), (p[3] - p[1]).toDouble()).coerceAtLeast(1.0)
                if (fields.isNotEmpty()) {
                    val fv = FloatArray(2)
                    ForceFields.total(fields, tb.to.x * s, tb.to.y * s, s, like?.getOrNull(i) ?: i, fv)
                    fv[0] *= FIELD_K; fv[1] *= FIELD_K
                    world.mapVectors(fv)
                    ffx[i] = fv[0].toDouble(); ffy[i] = fv[1].toDouble()
                }
            }
        }

        /** True while any bone still moves noticeably. */
        val moving: Boolean
            get() = th.indices.any {
                kotlin.math.abs(th[it]) > 2e-3 || kotlin.math.abs(om[it]) > 2e-2 || kotlin.math.abs(st[it]) > 2e-3 || kotlin.math.abs(sv[it]) > 2e-2
            }

        /**
         * One step of [dt] loops with the whole element accelerated by ([ax], [ay]) frame pixels
         * per loop squared (every root alike: the element is dragged, not turned).
         */
        fun step(dt: Double, ax: Double, ay: Double, stiff: Float, spring: Float) {
            val sub = kotlin.math.max(1, kotlin.math.ceil(dt / 0.004).toInt())
            val h = dt / sub
            for (i in tree.indices) {
                val tb = tree[i]
                val (w0, zeta) = spring(tb.bone.stiffness + stiff, tb.bone.spring + spring)
                val cx = cos(dir[i]); val cy = sin(dir[i])
                val across = cx * ay - cy * ax
                val along = cx * ax + cy * ay
                var u = (-across + ALONG * side[i] * along) / len[i]
                var v = -along / len[i]
                if (fields.isNotEmpty()) {
                    // the fields' push on the tip
                    u += (cx * ffy[i] - cy * ffx[i]) / len[i]
                    v += (cx * ffx[i] + cy * ffy[i]) / len[i]
                }
                repeat(sub) {
                    // semi-implicit Euler: stable for these springs at small steps
                    om[i] += h * (u - 2 * zeta * w0 * om[i] - w0 * w0 * th[i])
                    th[i] += h * om[i]
                    sv[i] += h * (v - 2 * zeta * w0 * sv[i] - w0 * w0 * st[i])
                    st[i] += h * sv[i]
                }
            }
        }

        /** The turns now (degrees, scaled by [amount], within [limits] if given). */
        fun angles(amount: Float, limits: List<Pair<Float, Float>?>?): FloatArray = FloatArray(tree.size) { i ->
            val deg = Math.toDegrees(th[i] * amount * (amounts?.getOrNull(i) ?: 1f)).toFloat()
            val lim = limits?.getOrNull(i)
            if (lim != null) soft(deg, lim.first, lim.second) else deg.coerceIn(-80f, 80f)
        }

        /** The stretches now (share of each bone's length). */
        fun stretches(amount: Float): FloatArray = FloatArray(tree.size) { i -> stretchOf(st[i] * amount * (amounts?.getOrNull(i) ?: 1f), tree[i].bone.stretch, tree[i].bone.squishNow) }
    }

    /**
     * Skin weights of a point (local pixels): per bone (and the unbent body at index [tree].size).
     * Points behind a bone's root belong to its parent (or the body); [smooth] widens the blend. Weightless bones carry nothing:
     * what would be theirs goes to the others, and behind a bone on one of them to the next that carries something.
     */
    fun weights(tree: List<TreeBone>, x: Float, y: Float, s: Float, smooth: Float, out: FloatArray) {
        out.fill(0f)
        val pw = 3f - 2f * smooth.coerceIn(0f, 1f)
        for (i in tree.indices) {
            val tb = tree[i]
            if (tb.bone.weightless) continue
            val ax = tb.from.x * s; val ay = tb.from.y * s
            val vx = tb.to.x * s - ax; val vy = tb.to.y * s - ay
            val l2 = (vx * vx + vy * vy).coerceAtLeast(1f)
            val u = ((x - ax) * vx + (y - ay) * vy) / l2
            val cu = u.coerceIn(0f, 1f)
            val d2 = (x - ax - vx * cu).let { it * it } + (y - ay - vy * cu).let { it * it }
            val raw = 1f / (d2 + 0.02f * l2).pow(pw / 2f)
            // behind the root: the parent's (or the body's)
            val g = smoothstep(-0.25f, 0.15f, u)
            out[i] += raw * g
            var on = tb.parent
            while (on >= 0 && tree[on].bone.weightless) on = tree[on].parent
            out[if (on >= 0) on else tree.size] += raw * (1f - g)
        }
        val sum = out.sum()
        if (sum <= 0f) { out[tree.size] = 1f; return }
        for (i in out.indices) out[i] /= sum
    }

    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}
