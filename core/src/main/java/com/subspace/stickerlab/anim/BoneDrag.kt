package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.TreeBone
import kotlin.math.atan2
import kotlin.math.hypot

/** How dragging a bone's tip moves the bones (Bone Editor › Animate). */
enum class BoneMove(val label: String) {
    /** The bone keeps its length and turns about its root: the tip stays on a circle. */
    LOCKED("Locked"),
    /** The tip goes where the finger goes: the bone turns and gets longer / shorter. */
    FREE("Free"),
    /** The bone keeps its length; the turn is shared by it and all the bones it hangs on. */
    SPREAD("Spread"),
}

/**
 * The math behind grabbing a bone in the bone animation: from a pose (the turn and stretch of every
 * tree bone, as [Jiggle.pose] takes them) and a target for the tip of one bone to the new pose.
 * Everything is in the bone system's local frame units (the joints' own units, a frame is 1 wide).
 */
object BoneDrag {
    const val MIN_STRETCH = -0.8f
    const val MAX_STRETCH = 2f

    private fun deg(rad: Double) = Math.toDegrees(rad).toFloat()

    /** [x] as an angle in -180..180. */
    fun wrap(x: Float): Float = ((x + 180f) % 360f + 360f) % 360f - 180f

    /** Where the tip of tree bone [i] is in this pose. */
    fun tip(tree: List<TreeBone>, angles: FloatArray, stretch: FloatArray, i: Int): FloatArray {
        val full = Jiggle.pose(tree, angles, 1f, stretch)
        return floatArrayOf(tree[i].to.x, tree[i].to.y).also { full[i].mapPoints(it) }
    }

    /** Where the root of tree bone [i] is in this pose (its parent carries it; it does not depend on bone [i] itself). */
    fun root(tree: List<TreeBone>, angles: FloatArray, stretch: FloatArray, i: Int): FloatArray {
        val tb = tree[i]
        val pt = floatArrayOf(tb.from.x, tb.from.y)
        if (tb.parent >= 0) Jiggle.pose(tree, angles, 1f, stretch)[tb.parent].mapPoints(pt)
        return pt
    }

    /** Tree bone [i] and the bones it hangs on, the one on the body first. */
    fun chain(tree: List<TreeBone>, i: Int): List<Int> {
        val out = ArrayList<Int>()
        var c = i
        while (c >= 0 && out.size <= tree.size) { out.add(0, c); c = tree[c].parent }
        return out
    }

    /**
     * The pose with the tip of tree bone [i] pulled toward ([tx], [ty]) by [move]: new angles and stretches
     * (copies; [angles] / [stretch] are the pose when the drag began).
     */
    fun solve(tree: List<TreeBone>, angles: FloatArray, stretch: FloatArray, i: Int, tx: Float, ty: Float, move: BoneMove): Pair<FloatArray, FloatArray> {
        val a = angles.copyOf(); val st = stretch.copyOf()
        if (i !in tree.indices) return a to st
        when (move) {
            BoneMove.LOCKED, BoneMove.FREE -> {
                val r = root(tree, a, st, i)
                val a0 = a[i]
                a[i] = 0f
                if (move == BoneMove.FREE) st[i] = 0f
                val t0 = tip(tree, a, st, i)
                val ang0 = atan2((t0[1] - r[1]).toDouble(), (t0[0] - r[0]).toDouble())
                val want = atan2((ty - r[1]).toDouble(), (tx - r[0]).toDouble())
                // the turn nearest to where it was (no spin round the circle when the finger crosses the back)
                val d = deg(want - ang0)
                a[i] = a0 + wrap(d - a0)
                if (move == BoneMove.FREE) {
                    val l0 = hypot((t0[0] - r[0]).toDouble(), (t0[1] - r[1]).toDouble())
                    val lw = hypot((tx - r[0]).toDouble(), (ty - r[1]).toDouble())
                    if (l0 > 1e-6) st[i] = (lw / l0 - 1.0).toFloat().coerceIn(MIN_STRETCH, MAX_STRETCH)
                }
            }
            BoneMove.SPREAD -> {
                val ch = chain(tree, i)
                val pivot = root(tree, a, st, ch.first())
                repeat(8) {
                    val tp = tip(tree, a, st, i)
                    val cur = atan2((tp[1] - pivot[1]).toDouble(), (tp[0] - pivot[0]).toDouble())
                    val want = atan2((ty - pivot[1]).toDouble(), (tx - pivot[0]).toDouble())
                    val d = wrap(deg(want - cur)) / ch.size
                    for (c in ch) a[c] += d
                }
            }
        }
        return a to st
    }
}
