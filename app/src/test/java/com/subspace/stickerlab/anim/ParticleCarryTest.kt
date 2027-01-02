@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ParticleSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

/** Particle space › Anchor: once born, particles go with an anchor of the scene. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleCarryTest {
    private val s = 200
    private val none = ImageSource { null }
    private fun doc(space: Int, anchor: String = "a") = AnimDoc(
        elements = listOf(
            Element(id = "car", kind = ElementKind.SHAPE, motion = MotionSettings(orbit = Fx(true, 0.5f, 1, 1f), spin = Fx(true, 0.5f, 1))),
            Element(id = "p", kind = ElementKind.PARTICLES, motion = MotionSettings(shake = Fx(true, 0.4f, 1)), particleSpaceAnchor = anchor, particles = mapOf("leaveBehind" to space.toFloat(), "count" to 20f, "size" to 0.08f)),
        ),
        anchors = listOf(Anchor("a", "Wheel", "car", x = 0.1f)),
    )

    @Test fun theyGoWithIt() {
        val d = doc(ParticleSpecs.SPACE_ANCHOR)
        fun ev(t: Float) = SceneEval(d, t, s, none)
        val birth = ev(0.2f); val w = birth.state("p")!!.world
        // seen from the anchor, the place of birth stays where it is, while the anchor itself goes far
        fun seen(t: Float): android.graphics.PointF { val now = ev(t); val m = ParticleSpace.carried(now, birth, now.state("p")!!)!!; val p = MatrixMath.map(m, 5f, 3f); return MatrixMath.map(MatrixMath.inverse(now.anchorSpace("a")), p.x, p.y) }
        val first = seen(0.2f); val at = MatrixMath.map(w, 5f, 3f); val own = MatrixMath.map(birth.anchorSpace("a"), first.x, first.y)
        assertEquals(at.x, own.x, 0.05f); assertEquals(at.y, own.y, 0.05f)
        for (t in listOf(0.35f, 0.6f, 0.9f)) { val p = seen(t); assertEquals(first.x, p.x, 0.05f); assertEquals(first.y, p.y, 0.05f) }
        val a = ev(0.2f).anchorWorld("a")!!; val b = ev(0.7f).anchorWorld("a")!!; assertTrue(hypot(a.x - b.x, a.y - b.y) > 10f)
        // the anchor's coordinates have it in their middle
        ev(0.7f).let { e -> val o = MatrixMath.map(e.anchorSpace("a"), 0f, 0f); assertEquals(b.x, o.x, 0.05f); assertEquals(b.y, o.y, 0.05f) }
    }

    @Test fun drawnAndWithoutAnAnchor() {
        fun draw(d: AnimDoc, t: Float): Bitmap = FrameRenderer(s, allowGpu = false).render(none, d, (t * d.output.frames).toInt() % d.output.frames)
        fun differs(a: Bitmap, b: Bitmap): Int { var n = 0; for (y in 0 until s step 2) for (x in 0 until s step 2) if (a.getPixel(x, y) != b.getPixel(x, y)) n++; return n }
        val carried = doc(ParticleSpecs.SPACE_ANCHOR)
        assertTrue(differs(draw(carried, 0.4f), draw(doc(ParticleSpecs.SPACE_GLOBAL), 0.4f)) > 40)
        assertTrue(differs(draw(carried, 0.4f), draw(doc(ParticleSpecs.SPACE_LOCAL), 0.4f)) > 40)
        // one that is gone: as left in the scene; and the loop closes
        assertEquals(0, differs(draw(doc(ParticleSpecs.SPACE_ANCHOR, "gone"), 0.4f), draw(doc(ParticleSpecs.SPACE_GLOBAL), 0.4f)))
        val a = ParticleSpace.carried(SceneEval(carried, 1f, s, none), SceneEval(carried, 0.3f, s, none), SceneEval(carried, 1f, s, none).state("p")!!)!!; val b = ParticleSpace.carried(SceneEval(carried, 0f, s, none), SceneEval(carried, 0.3f, s, none), SceneEval(carried, 0f, s, none).state("p")!!)!!
        assertEquals(MatrixMath.map(a, 4f, 4f).x, MatrixMath.map(b, 4f, 4f).x, 0.1f)
        val ev = SceneEval(doc(ParticleSpecs.SPACE_GLOBAL), 0.4f, s, none)
        assertNull(ParticleSpace.carried(ev, ev, ev.state("p")!!)); assertNotNull(SceneEval(carried, 0.4f, s, none).let { ParticleSpace.carried(it, it, it.state("p")!!) })
    }
}
