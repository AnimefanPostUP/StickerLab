package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeDefaults
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The per-frame numbers of the data nodes ([DataNodes]), read as [InSrc.Data] and worked out once per
 * frame and node ([NodeEnv.cache]). All places are in element units from the effect's anchor
 * (like the Object coordinates), angles in degrees. A thing that is not there (no bone system, bone, particle)
 * reads as zeros, so Valid / Found are 0.
 */
object NodeData {
    /** Image id prefix of a bone's skin weights ([boneWeights]), then the bone's id. */
    const val BONE_PIC = "\u0001bone:"
    /** Image id prefixes of how the element's places move and how they are stretched and squeezed ([WarpMap]), then the node's id. */
    const val MOVE_PIC = "\u0001move:"
    const val STRAIN_PIC = "\u0001strain:"
    /** Image id prefixes of a particle shape and a trail texture (the Mask node), then its number. */
    const val SHAPE_PIC = "\u0001shape:"
    const val TRAIL_PIC = "\u0001trail:"

    private val shapes = java.util.concurrent.ConcurrentHashMap<Int, android.graphics.Bitmap>()

    /** Particle shape [i] in white, filling a square (made once). */
    fun shapePicture(i: Int): android.graphics.Bitmap = shapes.getOrPut(i) {
        android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
            val c = android.graphics.Canvas(b)
            c.translate(128f, 128f)
            ParticleDrawer(1f).body(c, i, 124f)
        }
    }
    /** Particle system node: the nearest-particle data starts here, [STRIDE] values per particle. */
    const val NEAR = 100
    const val STRIDE = 8

    private val ZERO = FloatArray(0)
    private val WINDOWS = floatArrayOf(1f / 48f, 1f / 24f, 1f / 12f, 1f / 6f)

    fun value(env: NodeEnv, node: String, i: Int): Float {
        val n = (env.m.graph ?: NodeDefaults.graph).node(node) ?: return 0f
        val a = when (n.type) {
            ElementNow.INFO -> info(env)
            ElementNow.MOTION -> motion(env, n)
            DataNodes.BONE -> bone(env, n)
            DataNodes.PSYS -> system(env, n)
            DataNodes.PART -> particle(env, n)
            SourceNodes.SETTING -> SourceNodes.value(env, n)
            in WarpNodes.TYPES -> warp(env, node)?.info ?: ZERO
            else -> ZERO
        }
        return a.getOrElse(i) { 0f }
    }

    private fun window(env: NodeEnv, n: GNode) = WINDOWS[NodePlans.prop(env.m, n.id, "window").coerceIn(0, WINDOWS.size - 1)]
    private fun wrap(t: Float) = ((t % 1f) + 1f) % 1f
    private fun turn(d: Float): Float { var a = d % 360f; if (a > 180f) a -= 360f; if (a < -180f) a += 360f; return a }

    // ---- the element ------------------------------------------------------------------------------

    /** x, y, rotation, scale, width, height, opacity, index, count. */
    private fun info(env: NodeEnv): FloatArray = env.cache.getOrPut("e/info") {
        val e = env.ctx.element ?: return@getOrPut ZERO
        val a = e.at(env.ctx.t) ?: return@getOrPut ZERO
        a + floatArrayOf(e.index.toFloat(), e.count.toFloat())
    } as FloatArray

    /** Move x / y (element units), speed, direction, spin, growth over the window. */
    private fun motion(env: NodeEnv, n: GNode): FloatArray = env.cache.getOrPut("e/${n.id}") {
        val e = env.ctx.element ?: return@getOrPut ZERO
        val a = e.at(env.ctx.t) ?: return@getOrPut ZERO
        val b = e.at(wrap(env.ctx.t - window(env, n))) ?: return@getOrPut ZERO
        var dx = a[0] - b[0]; var dy = a[1] - b[1]
        // (jumped to the other side of the frame: not a movement)
        if (kotlin.math.abs(dx) > 0.5f || kotlin.math.abs(dy) > 0.5f) { dx = 0f; dy = 0f }
        val f = env.ctx.frame.width() / env.unit
        dx *= f; dy *= f
        val angle = if (dx == 0f && dy == 0f) 0f else Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        floatArrayOf(dx, dy, hypot(dx, dy), angle, turn(a[2] - b[2]), a[3] - b[3])
    } as FloatArray

    /** What the bones and the net do to the picture, for node [node] of [WarpNodes]. */
    internal fun warp(env: NodeEnv, node: String): WarpNow? {
        val n = (env.m.graph ?: NodeDefaults.graph).node(node) ?: return null
        val w = window(env, n); val own = NodePlans.prop(env.m, node, WarpNodes.OWN) == 1
        val posed = (env.m.params[com.subspace.stickerlab.data.NodeGraph.key(node, WarpNodes.POSED)] ?: WarpMap.BENT.toFloat()).roundToInt()
        return env.cache.getOrPut("w/$w/$own/$posed") { WarpMap.of(env, w, posed, if (own) ownMove(env, w) else FloatArray(4)) } as WarpNow
    }

    /** How the element itself moved over [w]: x / y (element units), turn (radians), growth (parts of its size). */
    private fun ownMove(env: NodeEnv, w: Float): FloatArray {
        val e = env.ctx.element ?: return FloatArray(4)
        val a = e.at(env.ctx.t) ?: return FloatArray(4); val b = e.at(wrap(env.ctx.t - w)) ?: return FloatArray(4)
        var dx = a[0] - b[0]; var dy = a[1] - b[1]
        if (kotlin.math.abs(dx) > 0.5f || kotlin.math.abs(dy) > 0.5f) { dx = 0f; dy = 0f }
        val f = env.ctx.frame.width() / env.unit
        return floatArrayOf(dx * f, dy * f, Math.toRadians(turn(a[2] - b[2]).toDouble()).toFloat(), (a[3] - b[3]) / a[3].coerceAtLeast(0.01f))
    }

    // ---- bones ------------------------------------------------------------------------------------

    private fun pose(env: NodeEnv, tt: Float?): BonePose? {
        val s = env.ctx.boneSettings
        return if (tt == null) env.ctx.boneSystem?.invoke(s[0], s[1], s[2], s[3]) else env.ctx.boneSystemAt?.invoke(tt, s[0], s[1], s[2], s[3])
    }

    private fun boneIndex(p: BonePose, ref: String) = if (ref.isBlank()) (if (p.tree.isEmpty()) -1 else 0) else p.tree.indexOfFirst { it.bone.id == ref }

    /** Layer pixels of bone [i]'s root and tip: bent ([bent]) or at rest. */
    private fun ends(p: BonePose, i: Int, bent: Boolean): FloatArray {
        val tb = p.tree[i]
        val a = floatArrayOf(tb.from.x * p.s, tb.from.y * p.s, tb.to.x * p.s, tb.to.y * p.s)
        if (bent) p.bones[i].mapPoints(a)
        p.world.mapPoints(a)
        return a
    }

    /** found, start x/y, end x/y, angle, bend, stretch, move x/y, speed, spin. */
    private fun bone(env: NodeEnv, n: GNode): FloatArray = env.cache.getOrPut("b/${n.id}") {
        val p = pose(env, null) ?: return@getOrPut ZERO
        val i = boneIndex(p, n.ref)
        if (i < 0) return@getOrPut ZERO
        val u = env.unit
        val e = ends(p, i, true); val r = ends(p, i, false)
        val ang = Math.toDegrees(atan2((e[3] - e[1]).toDouble(), (e[2] - e[0]).toDouble())).toFloat()
        val rang = Math.toDegrees(atan2((r[3] - r[1]).toDouble(), (r[2] - r[0]).toDouble())).toFloat()
        val len = hypot(e[2] - e[0], e[3] - e[1]); val rlen = hypot(r[2] - r[0], r[3] - r[1]).coerceAtLeast(1e-3f)
        var mx = 0f; var my = 0f; var spin = 0f
        val w = window(env, n)
        pose(env, wrap(env.ctx.t - w))?.takeIf { it.tree.size == p.tree.size }?.let { q ->
            val f = ends(q, i, true)
            mx = (e[2] - f[2]) / u; my = (e[3] - f[3]) / u
            spin = turn(ang - Math.toDegrees(atan2((f[3] - f[1]).toDouble(), (f[2] - f[0]).toDouble())).toFloat())
        }
        floatArrayOf(
            1f, (e[0] - env.ctr.x) / u, (e[1] - env.ctr.y) / u, (e[2] - env.ctr.x) / u, (e[3] - env.ctr.y) / u,
            ang, turn(ang - rang), len / rlen - 1f, mx, my, hypot(mx, my), spin,
        )
    } as FloatArray

    /**
     * Bone [ref]'s skin weight over the element's box as a picture (alpha = weight), for the Bone data node's
     * Weight. Taken at the rest place of each point (painted weights when on, else the automatic blend).
     */
    fun boneWeights(env: NodeEnv, ref: String): Bitmap? {
        val p = pose(env, null) ?: return null
        val i = boneIndex(p, ref)
        if (i < 0) return null
        val inv = Matrix()
        if (!p.world.invert(inv)) return null
        val res = 48
        val b = env.bounds
        val px = IntArray(res * res)
        val w = FloatArray(p.tree.size + 1)
        val pt = FloatArray(2)
        for (y in 0 until res) for (x in 0 until res) {
            pt[0] = b.left + (x + 0.5f) / res * b.width(); pt[1] = b.top + (y + 0.5f) / res * b.height()
            inv.mapPoints(pt)
            val sk = p.skin
            if (sk != null) sk.weights(pt[0], pt[1], w) else Jiggle.weights(p.tree, pt[0], pt[1], p.s, 0.5f, w)
            px[y * res + x] = Color.argb((w[i].coerceIn(0f, 1f) * 255f).roundToInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(px, res, res, Bitmap.Config.ARGB_8888)
    }

    // ---- particles --------------------------------------------------------------------------------

    private fun ox(env: NodeEnv, x: Float) = (x - env.ctr.x) / env.unit
    private fun oy(env: NodeEnv, y: Float) = (y - env.ctr.y) / env.unit

    /** alive, total, system x/y, rotation, scale, then per nearest particle [NEAR]..: valid, x, y, size, r, g, b, alpha. */
    private fun system(env: NodeEnv, n: GNode): FloatArray = env.cache.getOrPut("s/${n.id}") {
        val v = env.ctx.particles?.invoke(n.ref, env.ctx.t) ?: return@getOrPut ZERO
        val near = NodePlans.prop(env.m, n.id, "near").coerceIn(1, DataNodes.MAX_NEAR)
        val a = FloatArray(NEAR + near * STRIDE)
        val live = v.list
        a[0] = live.size.toFloat(); a[1] = v.total.toFloat()
        a[2] = ox(env, v.x); a[3] = oy(env, v.y); a[4] = v.rotation; a[5] = v.scale
        for (k in 0 until near) {
            // up to [near] particles, spread over the live ones
            val p = live.getOrNull(if (live.size <= near) k else (k.toLong() * live.size / near).toInt()) ?: continue
            val b = NEAR + k * STRIDE
            a[b] = 1f; a[b + 1] = ox(env, p.x); a[b + 2] = oy(env, p.y); a[b + 3] = p.size / env.unit
            a[b + 4] = Color.red(p.color) / 255f; a[b + 5] = Color.green(p.color) / 255f; a[b + 6] = Color.blue(p.color) / 255f; a[b + 7] = p.alpha
        }
        a
    } as FloatArray

    /** valid, x, y, velocity x/y, size, rotation, age, alpha, r, g, b, born, index. */
    private fun particle(env: NodeEnv, n: GNode): FloatArray {
        val idx = NodePlans.prop(env.m, n.id, "number") + if (NodePlans.prop(env.m, n.id, "source") == 1) env.iter.roundToInt() else 0
        return env.cache.getOrPut("p/${n.id}/$idx") {
            val v = env.ctx.particles?.invoke(n.ref, env.ctx.t) ?: return@getOrPut ZERO
            val p = (if (NodePlans.prop(env.m, n.id, "alive") == 1) v.list.getOrNull(idx) else v.list.firstOrNull { it.index == idx })
                ?: return@getOrPut ZERO
            var vx = 0f; var vy = 0f
            env.ctx.particles?.invoke(n.ref, wrap(env.ctx.t - window(env, n)))?.list?.firstOrNull { it.index == p.index && kotlin.math.abs(it.born - p.born) < 1e-4f }?.let { q ->
                vx = (p.x - q.x) / env.unit; vy = (p.y - q.y) / env.unit
            }
            floatArrayOf(
                1f, ox(env, p.x), oy(env, p.y), vx, vy, p.size / env.unit, p.rotation, p.age, p.alpha,
                Color.red(p.color) / 255f, Color.green(p.color) / 255f, Color.blue(p.color) / 255f, p.born, p.index.toFloat(),
            )
        } as FloatArray
    }
}
