package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bones that only join others: nothing of the picture hangs on them, the bones behind them still do on them. */
@RunWith(RobolectricTestRunner::class)
class WeightlessBoneTest {
    private val boneSystem = BoneSystem(
        listOf(Joint("a", 0f, 0f), Joint("b", 0.2f, 0f), Joint("c", 0.4f, 0f), Joint("d", 0.6f, 0f)),
        listOf(Bone("1", "a", "b"), Bone("2", "b", "c"), Bone("3", "c", "d")),
    )
    private fun free(vararg ids: String) = Weights.weightless(boneSystem, ids.toSet(), true)
    private fun at(r: BoneSystem, x: Float) = FloatArray(4).also { Jiggle.weights(r.tree(), x * 100, 0f, 100f, 0.5f, it) }

    @Test fun theOthersCarryItsPart() {
        assertTrue(at(boneSystem, 0.3f)[1] > 0.5f)
        for (x in listOf(0f, 0.25f, 0.3f, 0.39f, 0.5f)) at(free("2"), x).let { assertEquals(0f, it[1], 0f); assertEquals(1f, it.sum(), 1e-4f) }
        // behind bone 3 the next one that carries something, not the body
        assertTrue(at(free("2"), 0.39f).let { it[0] + it[2] > 0.8f })
        // a weightless source, then all of them: the body
        assertTrue(at(free("1", "2"), 0.1f)[3] > 0.9f); assertEquals(1f, at(free("1", "2", "3"), 0.3f)[3], 0f)
    }

    @Test fun theBonesBehindItStillMoveWithIt() {
        val p = Jiggle.pose(free("2").tree(), floatArrayOf(0f, 90f, 0f), 100f)
        val tip = MatrixMath.map(p[2], 60f, 0f)
        assertEquals(20f, tip.x, 0.1f); assertEquals(40f, kotlin.math.abs(tip.y), 0.1f)
    }

    @Test fun paintedSharesGoToTheOthers() {
        val painted = boneSystem.copy(weights = Weights.fromAuto(boneSystem, -0.1f, -0.2f, 0.7f, 0.2f, 0.5f), weightsOn = true)
        val out = Weights.weightless(painted, setOf("2"), true); val m = out.weights!!
        val f = Weights.decode(m); val n = m.channels.size; val c = m.channels.indexOf("2")
        for (p in 0 until m.res * m.res) { assertEquals(0f, f[p * n + c], 0f); assertEquals(1f, (0 until n).sumOf { f[p * n + it].toDouble() }.toFloat(), 0.02f) }
        // not counted as forgotten; carrying again it is, and can be weighed
        assertTrue(Weights.unweighted(m, out).isEmpty()); assertNull(Weights.weighNewBones(m, out, 0.5f))
        val back = Weights.weightless(out, setOf("2"), false)
        assertEquals(listOf("2"), Weights.unweighted(back.weights!!, back))
        assertEquals("1", out.carrier(null)); assertEquals("1", out.carrier("2")); assertEquals("3", out.carrier("3")); assertEquals("", out.carrier(""))
    }
}
