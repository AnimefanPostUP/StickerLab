package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.FakeTime
import com.subspace.stickerlab.data.FakeTimeSettings
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.TimeMarker
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fake time containers: their content is evaluated at the time their curve turns the frame's time into. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FakeTimeTest {
    /** Half way through the loop, the content is only a tenth in. */
    private val slow = FakeTimeSettings(curve = TimeCurve(listOf(CurvePoint(0.5f, 0.1f)), perCycle = true))

    private fun mover(parent: String?) = Element(
        id = "m", kind = ElementKind.SHAPE, parentId = parent, shape = mapOf("shape" to ShapeSpecs.RECT.toFloat()),
        transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), motion = MotionSettings().added("peek"),
    )

    private fun doc(ft: FakeTimeSettings?) = AnimDoc(
        version = com.subspace.stickerlab.data.Migration.VERSION,
        elements = listOfNotNull(ft?.let { Element(id = "ft", kind = ElementKind.FAKE_TIME, fakeTime = it) }, mover(if (ft != null && !ft.global) "ft" else null)),
    )

    private fun values(m: Matrix) = FloatArray(9).also { m.getValues(it) }

    @Test
    fun theCurveTurnsTime() {
        assertEquals(0.1f, slow.warp(0.5f), 1e-4f)
        assertEquals(0f, slow.warp(0f), 1e-4f)
        // inside it: turned; whole scene: the frame's time turned instead
        val d = doc(slow)
        assertEquals(0.1f, FakeTime.local(d, d.element("m")!!, 0.5f), 1e-4f)
        assertEquals(0.5f, FakeTime.global(d, 0.5f), 1e-4f)
        val g = doc(slow.copy(global = true))
        assertEquals(0.1f, FakeTime.global(g, 0.5f), 1e-4f)
        assertEquals(0.5f, FakeTime.local(g, g.element("m")!!, 0.5f), 1e-4f)
        // hidden: does nothing
        val off = d.updateElement("ft") { it.copy(visible = false) }
        assertEquals(0.5f, FakeTime.local(off, off.element("m")!!, 0.5f), 1e-4f)
    }

    @Test
    fun contentIsWhereItIsAtItsOwnTime() {
        val src = StickerSource { null }
        val inside = SceneEval(doc(slow), 0.5f, 128, src).state("m")!!.world
        val plainThen = SceneEval(doc(null), slow.warp(0.5f), 128, src).state("m")!!.world
        val plainNow = SceneEval(doc(null), 0.5f, 128, src).state("m")!!.world
        assertArrayEquals(values(plainThen), values(inside), 1e-3f)
        assertNotEquals(values(plainNow).toList(), values(inside).toList())
    }

    @Test
    fun keyRangesRunRoundTheLoop() {
        val a = TimeMarker(id = "a", time = 0.25f); val b = TimeMarker(id = "b", time = 0.75f)
        assertEquals("a", TimeMarker.rangeAt(listOf(a, b), 0.5f)?.id)
        assertEquals("b", TimeMarker.rangeAt(listOf(a, b), 0.9f)?.id)
        // before the first key: the last one's range, round into the start
        assertEquals("b", TimeMarker.rangeAt(listOf(a, b), 0.1f)?.id)
    }
}
