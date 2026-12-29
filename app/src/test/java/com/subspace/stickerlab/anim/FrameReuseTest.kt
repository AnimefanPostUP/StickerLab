package com.subspace.stickerlab.anim

import com.subspace.stickerlab.bench.DebugSuite
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** [FrameReuse]: a frame said to be unchanged is drawn exactly as before. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FrameReuseTest {
    private val n = 8
    private val size = 96
    private val src = DebugSuite(size).image
    private fun shape(id: String, x: Float = 0.5f, parent: String? = null) =
        Element(id = id, kind = ElementKind.SHAPE, parentId = parent, transform = Element(id = "x").transform.copy(size = 0.3f, x = x))
    private val base = AnimDoc(elements = listOf(shape("a", 0.3f), shape("b", 0.7f)), output = OutputSettings(frames = n))
    /** B faded out in the first half of the loop. */
    private val half = base.copy(drivers = listOf(ValueDriver(id = "d", path = Props.transform("b", "opacity"), points = listOf(CurvePoint(0f, 0f), CurvePoint(0.49f, 0f), CurvePoint(0.5f, 1f), CurvePoint(1f, 1f)), shape = CurveShape.LINEAR)))
    private fun fx(d: AnimDoc, id: String, t: EffectType) = d.updateElement(id) { it.copy(mods = it.mods + Effect.create(t)) }

    private fun check(a: AnimDoc, b: AnimDoc): BooleanArray? {
        val same = FrameReuse.same(a, b, size, src) ?: return null
        val r = FrameRenderer(size, allowGpu = false)
        fun px(d: AnimDoc, i: Int) = IntArray(size * size).also { r.render(src, d, i, n).getPixels(it, 0, size, 0, 0, size, size) }
        for (i in 0 until n) if (same[i]) assertArrayEquals("frame $i", px(a, i), px(b, i))
        return same
    }

    @Test fun framesWhereItIsFadedOutStay() {
        val same = check(half, fx(half, "b", EffectType.HUE_CYCLE))
        assertNotNull(same)
        assertTrue(same!!.take(n / 2 - 1).all { it }); assertTrue(same.drop(n / 2 + 1).none { it })
    }

    @Test fun hiddenOrOutsideTheFrame() {
        val out = base.updateElement("b") { it.copy(transform = it.transform.copy(x = 3f)) }
        assertEquals(n, check(out, fx(out, "b", EffectType.GLOW))!!.count { it })
        val hidden = base.updateElement("b") { it.copy(visible = false) }
        assertEquals(n, check(hidden, fx(hidden, "b", EffectType.WAVE))!!.count { it })
        // brought back in, or an effect that may reach anywhere
        assertNull(check(out, base)); assertNull(check(out, fx(out, "b", EffectType.NODE_FX)))
        // hidden now, seen before
        assertNull(check(base, hidden))
    }

    @Test fun whatOthersHangOnIsDrawnAgain() {
        val child = half.copy(elements = half.elements + shape("c", 0.5f, "b"))
        assertNull(check(child, child.updateElement("b") { it.copy(transform = it.transform.copy(x = 0.6f)) }))
        val anchored = half.copy(anchors = listOf(Anchor("an", "x", elementId = "b"))).updateElement("a") { it.copy(mods = listOf(Effect.create(EffectType.TWIRL).copy(anchor = AnchorRef(AnchorMode.NAMED, "an")))) }
        assertNull(check(anchored, anchored.updateElement("b") { it.copy(transform = it.transform.copy(x = 0.6f)) }))
        // the camera, the order, a value of another element
        assertNull(check(half, half.copy(camera = half.camera.copy(mods = listOf(Effect.create(EffectType.HUE_CYCLE))))))
        assertNull(check(half, fx(half, "a", EffectType.HUE_CYCLE)))
    }
}
