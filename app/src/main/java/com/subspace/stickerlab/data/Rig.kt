package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/** A joint of an element's rig, in the element's local space (frame units, 0 / 0 = its center, like [Anchor]). */
@Serializable
data class Joint(val id: String, val x: Float, val y: Float)

/**
 * A bone between two joints. [stiffness] 0 = floppy … 1 = stiff (how far it bends and how fast it
 * swings back); [spring] 0 = settles at once … 1 = keeps bouncing; [stretch] 0 = keeps its length
 * … 1 = gets much longer when pulled; [squish] the same for shorter when pushed. All are painted
 * with the brush.
 */
@Serializable
data class Bone(
    val id: String, val a: String, val b: String, val stiffness: Float = 0.5f, val spring: Float = 0.5f,
    /** Angle limit of this bone (0..1 of the room to its neighbors); null = the effect's limit. Painted with the Limits tool. */
    val limit: Float? = null,
    /** How much it stretches (gets longer) along itself as it is pulled (0..1). */
    val stretch: Float = 0f,
    /** How much it squishes (gets shorter) as it is pushed (0..1); null = as [stretch] (older projects: one value for both). */
    val squish: Float? = null,
    /** Its name (Bones tab; empty = "Bone n"). */
    val name: String = "",
    /** The name is shown on the preview while the bone is selected. */
    val showName: Boolean = false,
    /** Listed in the hierarchy (Layers), so elements can be dropped onto it; one with elements on it is listed anyway. */
    val inHierarchy: Boolean = false,
)

/** How much [this] bone squishes (0..1): its own value, or its stretch when it has none. */
val Bone.squishNow: Float get() = squish ?: stretch

/** A bone of the rig's tree: from the joint closer to the root to the other one; [parent] = index of the bone it hangs on (-1 = a root bone). */
data class TreeBone(val bone: Bone, val from: Joint, val to: Joint, val parent: Int)

/**
 * Painted skin weights: a [res] × [res] grid over the element's local box [x0]..[x1] × [y0]..[y1]
 * (frame units, like the joints). Every cell belongs to the [channels] (bone ids; "" = the body,
 * which never moves) by shares that add up to 1. [data] = base64 of one byte per cell and
 * channel (cell by cell, row by row).
 */
@Serializable
data class WeightMap(
    val res: Int,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val channels: List<String>,
    val data: String,
)

/** Joints and bones that make an element floppy (Bones). */
@Serializable
data class Rig(
    val joints: List<Joint> = emptyList(),
    val bones: List<Bone> = emptyList(),
    /** Painted weights (kept while switched off, see [weightsOn]). */
    val weights: WeightMap? = null,
    /** The picture follows the painted [weights] instead of the automatic blend by distance. */
    val weightsOn: Boolean = false,
) {
    fun joint(id: String?) = joints.firstOrNull { it.id == id }
    fun bone(id: String?) = bones.firstOrNull { it.id == id }

    /** The painted weights when they are in use. */
    val painted: WeightMap? get() = weights?.takeIf { weightsOn }

    /** Display name of [b]: its own, else "Bone n" by its place in the list. */
    fun nameOf(b: Bone): String = b.name.ifBlank { "Bone ${bones.indexOfFirst { it.id == b.id } + 1}" }

    /** The color of bone [id] (weights, list, preview); the body is gray. */
    fun colorOf(id: String): Int = if (id.isEmpty()) BODY_COLOR else boneColor(bones.indexOfFirst { it.id == id }.coerceAtLeast(0))

    /**
     * The bones as trees, parents first: each connected group starts at its first joint (in list
     * order); a bone that would close a loop is left out.
     */
    fun tree(): List<TreeBone> {
        val out = ArrayList<TreeBone>()
        val seen = HashSet<String>()
        val used = HashSet<String>()
        for (root in joints) {
            if (!seen.add(root.id)) continue
            // breadth first: (joint, index of the bone that reached it)
            val queue = ArrayDeque(listOf(root.id to -1))
            while (queue.isNotEmpty()) {
                val (j, via) = queue.removeFirst()
                for (b in bones) {
                    if (b.id in used || (b.a != j && b.b != j)) continue
                    val other = if (b.a == j) b.b else b.a
                    if (other in seen) continue
                    val from = joint(j) ?: continue
                    val to = joint(other) ?: continue
                    used += b.id; seen += other
                    out += TreeBone(b, from, to, via)
                    queue.addLast(other to out.lastIndex)
                }
            }
        }
        return out
    }

    /** Ids of the source bones: those hanging on the body (a tree's root joint, see [tree]). */
    fun sourceBones(): Set<String> = tree().filter { it.parent < 0 }.map { it.bone.id }.toSet()

    /**
     * Bone [id] made a source bone (it hangs on the body, the rest of its tree hangs on it): one of
     * its ends becomes its tree's root joint (first in [joints], see [tree]), the end where fewer
     * other bones meet (there it is the only source: a chain's last bone keeps the others hanging
     * on it); when it already is one, its other end (flipped). Bones, their colors and weights
     * stay as they are.
     */
    fun withSourceBone(id: String): Rig {
        val tb = tree().firstOrNull { it.bone.id == id } ?: return this
        fun meet(j: String) = bones.count { it.a == j || it.b == j }
        val root = when {
            tb.parent < 0 -> tb.to
            meet(tb.to.id) < meet(tb.from.id) -> tb.to
            else -> tb.from
        }
        return copy(joints = listOf(root) + joints.filter { it.id != root.id })
    }

    /** Without joint [id] and its bones. */
    fun withoutJoint(id: String) = copy(joints = joints.filter { it.id != id }, bones = bones.filter { it.a != id && it.b != id })

    companion object {
        /** The body (painted weights that do not move). */
        const val BODY_COLOR = 0xFFB0B0B8.toInt()

        /** Colors that mix well with each other (weights blend them), then hues around the circle. */
        private val PALETTE = intArrayOf(
            0xFFEF5350.toInt(), 0xFF42A5F5.toInt(), 0xFF66BB6A.toInt(), 0xFFFFCA28.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt(),
            0xFFFF7043.toInt(), 0xFF9CCC65.toInt(), 0xFF5C6BC0.toInt(), 0xFFEC407A.toInt(), 0xFF26A69A.toInt(), 0xFFFFA726.toInt(),
        )

        /** The color of the [index]th bone. */
        fun boneColor(index: Int): Int {
            if (index < PALETTE.size) return PALETTE[index]
            val h = (index * 137.508f) % 360f
            return android.graphics.Color.HSVToColor(floatArrayOf(h, 0.62f, 0.95f))
        }
    }
}
