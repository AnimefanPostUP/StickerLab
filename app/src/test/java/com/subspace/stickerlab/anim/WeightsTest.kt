package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.Rig
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/** Painted weights start as the automatic blend: switching them on changes nothing until something is painted. */
class WeightsTest {
    private val rig = Rig(
        joints = listOf(Joint("a", -0.1f, 0f), Joint("b", 0.05f, 0f), Joint("c", 0.15f, 0.05f)),
        bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
    )

    @Test
    fun paintedWeightsStartAsTheAutomaticOnes() {
        val s = 480f
        val smooth = 0.5f
        val map = Weights.fromAuto(rig, -0.3f, -0.3f, 0.3f, 0.3f, smooth)
        val tree = rig.tree()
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
