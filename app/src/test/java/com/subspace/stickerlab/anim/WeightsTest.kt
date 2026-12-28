package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/** Painted weights start as the automatic blend: switching them on changes nothing until something is painted. */
class WeightsTest {
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", -0.1f, 0f), Joint("b", 0.05f, 0f), Joint("c", 0.15f, 0.05f)),
        bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
    )

    @Test
    fun paintedWeightsStartAsTheAutomaticOnes() {
        val s = 480f
        val smooth = 0.5f
        val map = Weights.fromAuto(boneSystem, -0.3f, -0.3f, 0.3f, 0.3f, smooth)
        val tree = boneSystem.tree()
        val skin = Weights.skin(map, tree, s)
        val painted = FloatArray(tree.size + 1)
        val auto = FloatArray(tree.size + 1)
        var worst = 0f
        // cell centers (where the map holds its values exactly, up to the byte storage)
        for (cy in 4 until Weights.RES step 7) for (cx in 4 until Weights.RES step 7) {
            val x = (-0.3f + 0.6f * (cx + 0.5f) / Weights.RES) * s
            val y = (-0.3f + 0.6f * (cy + 0.5f) / Weights.RES) * s
            skin.weights(x, y, painted)
            Jiggle.weights(tree, x, y, s, smooth, auto)
            for (i in auto.indices) worst = maxOf(worst, abs(painted[i] - auto[i]))
        }
        assertEquals("largest difference to the automatic weights", 0f, worst, 0.02f)
    }
}

/** A bone added after painting has no weight until "Weigh new" gives it its automatic share. */
class WeighNewBonesTest {
    @Test
    fun newBonesGetWeight() {
        val joints = listOf(Joint("a", -0.1f, 0f), Joint("b", 0.05f, 0f), Joint("c", 0.15f, 0.05f))
        val before = BoneSystem(joints = joints, bones = listOf(Bone("1", "a", "b")))
        val after = before.copy(bones = before.bones + Bone("2", "b", "c"))
        val map = Weights.fromAuto(before, -0.3f, -0.3f, 0.3f, 0.3f, 0.5f)
        assertEquals(listOf("2"), Weights.unweighted(map, after))
        val m2 = Weights.weighNewBones(map, after, 0.5f)!!
        assertEquals(emptyList<String>(), Weights.unweighted(m2, after))
        // every cell still adds up to 1
        val f = Weights.decode(m2)
        val ch = m2.channels.size
        for (cell in 0 until m2.res * m2.res) {
            var s = 0f
            for (c in 0 until ch) s += f[cell * ch + c]
            assertEquals(1f, s, 0.03f)
        }
        assertEquals(null, Weights.weighNewBones(m2, after, 0.5f))
    }
}
