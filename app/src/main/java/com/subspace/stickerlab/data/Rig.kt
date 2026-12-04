package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/** A joint of an element's rig, in the element's local space (frame units, 0 / 0 = its center, like [Anchor]). */
@Serializable
data class Joint(val id: String, val x: Float, val y: Float)

/**
 * A bone between two joints. [stiffness] 0 = floppy … 1 = stiff (how far it bends and how fast it
 * swings back); [spring] 0 = settles at once … 1 = keeps bouncing. Both are painted with the brush.
 */
@Serializable
data class Bone(
    val id: String, val a: String, val b: String, val stiffness: Float = 0.5f, val spring: Float = 0.5f,
    /** Angle limit of this bone (0..1 of the room to its neighbors); null = the effect's limit. Painted with the Limits tool. */
    val limit: Float? = null,
)

/** A bone of the rig's tree: from the joint closer to the root to the other one; [parent] = index of the bone it hangs on (-1 = a root bone). */
data class TreeBone(val bone: Bone, val from: Joint, val to: Joint, val parent: Int)

/** Joints and bones that make an element floppy (Bend / Jiggle effect). */
@Serializable
data class Rig(val joints: List<Joint> = emptyList(), val bones: List<Bone> = emptyList()) {
    fun joint(id: String?) = joints.firstOrNull { it.id == id }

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

    /** Without joint [id] and its bones. */
    fun withoutJoint(id: String) = copy(joints = joints.filter { it.id != id }, bones = bones.filter { it.a != id && it.b != id })
}
