package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.WeightMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weights stop at the picture's gaps. The picture: two legs with a narrow gap between them, joined at the top. */
class WeightGapsTest {
    private val n = 160
    /** The legs lie at x -0.2..-0.01 and 0.01..0.2, the gap has a faint shadow in it. */
    private val alpha = ByteArray(n * n) { i ->
        val x = -0.3f + 0.6f * (i % n + 0.5f) / n; val y = -0.3f + 0.6f * (i / n + 0.5f) / n
        val a = if (y !in -0.2f..0.2f || x !in -0.2f..0.2f) 0 else if (y < -0.1f || kotlin.math.abs(x) > 0.01f) 255 else 30
        a.toByte()
    }
    private val mask = PictureMask(n, alpha, 0.25f)
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", -0.05f, -0.05f), Joint("b", -0.05f, 0.18f), Joint("c", 0.05f, -0.05f), Joint("d", 0.05f, 0.18f)),
        bones = listOf(Bone("L", "a", "b"), Bone("R", "c", "d")),
    )
    private val map = Weights.fromAuto(boneSystem, -0.3f, -0.3f, 0.3f, 0.3f, 0.5f)
    private val ch = map.channels.size
    private val l = map.channels.indexOf("L"); private val r = map.channels.indexOf("R")
    private fun cell(x: Float, y: Float) = ((y + 0.3f) / 0.6f * map.res).toInt() * map.res + ((x + 0.3f) / 0.6f * map.res).toInt()
    private fun FloatArray.at(x: Float, y: Float, c: Int) = this[cell(x, y) * ch + c]
    private fun sums(f: FloatArray) { for (p in 0 until map.res * map.res) assertEquals(1f, (0 until ch).sumOf { f[p * ch + it].toDouble() }.toFloat(), 0.03f) }

    @Test fun theBrushStaysOnItsLeg() {
        val only = mask.held(map.res, mask.reach(map, -0.04f, 0.1f, 0.1f)!!)
        assertTrue(only[cell(-0.05f, 0.1f)]); assertFalse(only[cell(0.04f, 0.1f)])
        // far beside the picture: nothing
        assertNull(mask.reach(map, 0.28f, 0.28f, 0.05f))
        val f = Weights.decode(map).copyOf(); val was = f.at(0.04f, 0.1f, l)
        for (op in WeightOp.entries) {
            repeat(20) { Weights.dab(map, f, map.channels, boneSystem, l, op, -0.04f, 0.1f, 0.1f, 1f, true, 1f, 0.02f, 0f, only) }
            // (Smear then brings in some of what lies further out on the same leg)
            if (op != WeightOp.SMEAR) assertTrue("$op ${f.at(-0.05f, 0.1f, l)}", f.at(-0.05f, 0.1f, l) > 0.9f)
        }
        assertEquals(was, f.at(0.04f, 0.1f, l), 0f)
        sums(f)
    }

    /** With the faint shadow counted as picture, the gap is bridged: that is what "Alpha" is for. */
    @Test fun aLowerCutBridgesIt() = assertTrue(PictureMask(n, alpha, 0.05f).let { m -> m.held(map.res, m.reach(map, -0.04f, 0.1f, 0.1f)!!) }[cell(0.04f, 0.1f)])

    @Test fun cutAtGapsLetsGoOfTheOtherLeg() {
        val f = Weights.decode(map).copyOf(); val before = f.at(0.03f, 0.15f, l)
        WeightGaps.cut(map, f, map.channels, boneSystem, mask)
        assertTrue("$before -> ${f.at(0.03f, 0.15f, l)}", before > 0.1f && f.at(0.03f, 0.15f, l) < 0.02f)
        assertTrue(f.at(0.05f, 0.1f, r) > 0.9f && f.at(-0.05f, 0.1f, l) > 0.9f)
        sums(f)
    }

    @Test fun whatIsNotPictureFollowsItsNearestEdge() {
        val f = Weights.decode(map).copyOf()
        WeightGaps.fill(map, f, ch, mask)
        for (c in 0 until ch) assertEquals(f.at(-0.195f, 0.1f, c), f.at(-0.28f, 0.1f, c), 0.03f)
    }

    private val loop = listOf(-0.25f to 0f, 0f to 0f, 0f to 0.25f, -0.25f to 0.25f)

    @Test fun aLassoMakesOneStiffPiece() {
        val f = Weights.decode(map).copyOf(); val auto = f.copyOf()
        assertTrue(WeightGaps.lasso(map, f, ch, listOf(loop to true), LassoOp.PIECE, r, 1f, null, mask))
        for (x in listOf(-0.18f, -0.1f, -0.05f)) for (y in listOf(0.04f, 0.1f, 0.18f)) assertEquals("$x $y", 1f, f.at(x, y, l), 1e-3f)
        assertEquals(auto.at(0.05f, 0.1f, r), f.at(0.05f, 0.1f, r), 0f)
        assertEquals(auto.at(-0.1f, -0.15f, l), f.at(-0.1f, -0.15f, l), 0f)
        sums(f)
        // the bone picked instead, and back to soft
        WeightGaps.lasso(map, f, ch, listOf(loop to true), LassoOp.BONE, r, 1f, null, mask)
        assertEquals(1f, f.at(-0.1f, 0.1f, r), 1e-3f)
        WeightGaps.lasso(map, f, ch, listOf(loop to true), LassoOp.SOFT, r, 1f, auto, mask)
        assertEquals(auto.at(-0.1f, 0.1f, l), f.at(-0.1f, 0.1f, l), 1e-3f)
        // nothing inside
        assertFalse(WeightGaps.lasso(map, f, ch, listOf(listOf(0.25f to 0.25f, 0.29f to 0.25f, 0.27f to 0.29f) to true), LassoOp.PIECE, r, 1f, null, mask))
    }

    @Test fun areasAddAndCut() {
        fun box(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1)
        val f = Weights.decode(map).copyOf(); val auto = f.copyOf()
        // two overlapping boxes over the left leg: no soft seam where they overlap; a hole cut out of them
        WeightGaps.lasso(map, f, ch, listOf(box(-0.25f, -0.05f, 0f, 0.1f) to true, box(-0.25f, 0.05f, 0f, 0.25f) to true, box(-0.15f, 0.12f, -0.05f, 0.18f) to false), LassoOp.PIECE, l, 1f, null, null)
        for (y in listOf(0f, 0.05f, 0.075f, 0.1f)) assertEquals("$y", 1f, f.at(-0.1f, y, l), 1e-3f)
        assertEquals(auto.at(-0.1f, 0.15f, l), f.at(-0.1f, 0.15f, l), 0f)
    }

    @Test fun areasBlendIntoEachOther() {
        val res = Weights.RES
        val m = com.subspace.stickerlab.data.WeightMap(res, -0.5f, -0.5f, 0.5f, 0.5f, listOf("", "a", "b"), "")
        fun box(x0: Float, x1: Float) = listOf(com.subspace.stickerlab.data.AreaLine(listOf(x0, -0.5f, x1, -0.5f, x1, 0.5f, x0, 0.5f)))
        // the body carries a little everywhere, a the left, b the right
        fun base() = FloatArray(res * res * 3) { i -> val left = i / 3 % res < res / 2; when (i % 3) { 0 -> 0.4f; 1 -> if (left) 0.6f else 0f; else -> if (left) 0f else 0.6f } }
        fun row(blend: Float, mask: PictureMask? = null): List<FloatArray> {
            val f = base()
            WeightGaps.areas(m, f, 3, listOf(com.subspace.stickerlab.data.StiffPart("1", box(-0.4f, 0f), blend = blend), com.subspace.stickerlab.data.StiffPart("2", box(0f, 0.4f), blend = blend)), mask)
            for (p in 0 until res * res) assertEquals(1f, f[p * 3] + f[p * 3 + 1] + f[p * 3 + 2], 1e-3f)
            return (0 until res).map { x -> val p = (res / 2 * res + x) * 3; f.copyOfRange(p, p + 3) }
        }
        var last = 1f
        for (blend in listOf(0f, 0.3f, 0.6f, 1f)) {
            val r = row(blend)
            val step = (res / 2 - 14 until res / 2 + 14).maxOf { kotlin.math.abs(r[it + 1][1] - r[it][1]) }
            println("blend $blend: steepest step $step")
            assertTrue("$blend: $step", step < last); last = step
            // where they meet: half and half, not back to the body
            assertTrue("$blend", r[res / 2][0] < 0.12f)
            // still stiff in the middle
            assertTrue("$blend", r[(res * 0.3f).toInt()][1] > 0.9f)
        }
        // a gap between them: nothing goes across, however wide
        val n = 128
        val cut = PictureMask(n, ByteArray(n * n) { if (it % n in 62..65) 0 else -1 }, 0.25f)
        val r = row(1f, cut)
        assertEquals(1f, r[res / 2 - 3][1], 0.01f); assertEquals(1f, r[res / 2 + 3][2], 0.01f)
    }
}
