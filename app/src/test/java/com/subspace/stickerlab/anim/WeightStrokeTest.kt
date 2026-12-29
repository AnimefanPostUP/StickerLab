package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.WeightMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The weight brush: the same at any speed, never across a transparent gap, and quick. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeightStrokeTest {
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", -0.15f, -0.2f), Joint("b", -0.15f, 0.3f), Joint("c", 0.15f, -0.2f), Joint("d", 0.15f, 0.3f)),
        bones = listOf(Bone("L", "a", "b"), Bone("R", "c", "d")),
    )
    private val map = Weights.fromAuto(boneSystem, -0.4f, -0.4f, 0.4f, 0.4f, 0.5f)
    private val n = 256
    /** Two legs, 3 of 256 points apart, joined at the top. */
    private val mask = PictureMask(n, ByteArray(n * n) { if (it % n in 127..129 && it / n > 40) 0 else -1 }, 0.25f)
    private fun brush(op: WeightOp = WeightOp.ADD, c: Int = 1, r: Float = 0.08f) = WeightStroke.Brush(c, op, r, 0.6f, true, 1f)
    private fun WeightStroke.at(x: Float, y: Float, c: Int): Float {
        val cx = ((x + 0.4f) / 0.8f * map.res).toInt(); val cy = ((y + 0.4f) / 0.8f * map.res).toInt()
        return f[(cy * map.res + cx) * channels.size + c]
    }
    private fun line(st: WeightStroke, b: WeightStroke.Brush, steps: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
        for (i in 0..steps) st.to(x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps, b)
        st.end(b)
    }

    @Test fun theSameHoweverFast() {
        for (op in WeightOp.entries) {
            val slow = WeightStroke(map, boneSystem, null); val fast = WeightStroke(map, boneSystem, null)
            line(slow, brush(op), 300, 0.1f, -0.15f, 0.1f, 0.25f); line(fast, brush(op), 5, 0.1f, -0.15f, 0.1f, 0.25f)
            val most = slow.f.indices.maxOf { abs(slow.f[it] - fast.f[it]) }
            assertTrue("$op: $most", most < 0.06f)
            val was = Weights.resized(Weights.decode(map), 64, 3, 128)
            val did = was.indices.maxOf { abs(slow.f[it] - was[it]) }
            println("$op: changed $did, differs $most")
            // (automatic weights are smooth already: little to blur)
            assertTrue("$op does something: $did", did > if (op == WeightOp.BLUR) 0.002f else 0.02f)
        }
    }

    @Test fun itStaysOnItsSideOfTheGap() {
        val before = WeightStroke(map, boneSystem, mask)
        val rest = before.at(-0.015f, 0.1f, 2)
        for (op in WeightOp.entries) {
            val st = WeightStroke(map, boneSystem, mask)
            // R painted onto the left leg, the finger wandering far over to the right one and back
            for (i in 0..200) st.to(-0.05f + 0.15f * kotlin.math.sin(i / 200f * 3.14f), 0f + i / 200f * 0.25f, brush(op, 2))
            st.end(brush(op, 2))
            for (y in listOf(0.02f, 0.1f, 0.2f)) for (x in listOf(0.012f, 0.03f, 0.1f)) assertEquals("$op $x $y", before.at(x, y, 2), st.at(x, y, 2), 0f)
        }
        val st = WeightStroke(map, boneSystem, mask)
        line(st, brush(WeightOp.ADD, 2), 20, -0.02f, 0f, -0.02f, 0.2f)
        val edge = st.at(-0.015f, 0.1f, 2)
        println("at the edge: $rest -> $edge")
        assertTrue("painted up to the edge: $rest -> $edge", 1f - edge < (1f - rest) * 0.6f)
    }

    @Test fun colorsOfWhatChangedOnly() {
        val st = WeightStroke(map, boneSystem, null)
        val pic = WeightPicture(st.map.res, st.channels, boneSystem, null, null, 8, n)
        pic.draw(st.f); st.changed()
        val t0 = System.nanoTime(); var ms = 0L
        for (i in 0..40) { st.to(-0.2f + i * 0.01f, 0.1f, brush()); st.changed()?.let { d -> pic.draw(st.f, d[0], d[1], d[2], d[3]) } }
        ms = (System.nanoTime() - t0) / 1_000_000
        println("40 moves painted and colored: $ms ms")
        assertTrue("$ms", ms < 1500)
        st.end(brush()); val d = st.changed()
        val part = if (d != null) pic.draw(st.f, d[0], d[1], d[2], d[3]) else pic.draw(st.f, 0, 0, 0, 0)
        assertTrue("as drawn whole", part.sameAs(WeightPicture(st.map.res, st.channels, boneSystem, null, null, 8, n).draw(st.f)))
    }

    @Test fun theFalloffShapesIt() {
        fun set(curve: com.subspace.stickerlab.data.TimeCurve?): WeightStroke {
            val st = WeightStroke(map, boneSystem, null)
            val b = if (curve == null) brush() else WeightStroke.Brush(1, WeightOp.ADD, 0.12f, 0.6f, true, 1f, curve)
            line(st, b, 40, 0.15f, -0.15f, 0.15f, 0.25f); return st
        }
        val was = WeightStroke(map, boneSystem, null)
        fun gain(st: WeightStroke, x: Float) = st.at(x, 0.05f, 1) - was.at(x, 0.05f, 1)
        val hard = set(BrushFalloff.PRESETS.first { it.first == "Hard" }.second); val smooth = set(BrushFalloff.SMOOTH); val pointed = set(BrushFalloff.PRESETS.first { it.first == "Pointed" }.second)
        // near the rim: hard paints as in the middle, smooth little, pointed next to nothing
        assertTrue("${gain(hard, 0.24f)} ${gain(smooth, 0.24f)} ${gain(pointed, 0.24f)}", gain(hard, 0.24f) > gain(smooth, 0.24f) * 2 && gain(smooth, 0.24f) > gain(pointed, 0.24f))
        assertEquals(0f, gain(hard, 0.29f), 0f)
        // Smooth is what it was before there was a choice
        val lut = FloatArray(65) { BrushFalloff.SMOOTH.eval(it / 64f) }
        for (i in 0..64) { val t = i / 64f; assertEquals(t * t * (3 - 2 * t), lut[i], 1e-5f) }
    }
}
