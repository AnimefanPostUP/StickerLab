package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** A Fake motion container: its content stays in place but feels its motion. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FakeMotionTest {
    private val size = 200
    private val blank = PreparedImage(android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888), null)

    /** A floppy star inside a container of [kind] that bounces (or not: [moving]). */
    private fun doc(kind: ElementKind, moving: Boolean): AnimDoc {
        val box = Element(
            id = "box", name = "Box", kind = kind, transform = Transform(x = 0.5f, y = 0.5f),
            motion = if (moving) MotionSettings().added("bounce").added("shake") else MotionSettings(),
        )
        val boneSystem = BoneSystem(
            joints = listOf(Joint("j1", 0f, 0f), Joint("j2", 0f, -0.15f)),
            bones = listOf(Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.6f)),
        )
        val star = Element(
            id = "s", name = "Star", kind = ElementKind.SHAPE, parentId = "box", shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), boneSystem = boneSystem, motion = MotionSettings(on = false),
            mods = listOf(Effect("b", EffectType.BEND)),
        )
        val tip = Anchor("a", "Tip", elementId = "s", x = 0f, y = -0.15f, onBone = true)
        return AnimDoc(version = 2, elements = listOf(box, star), anchors = listOf(tip))
    }

    private fun ev(d: AnimDoc, t: Float) = SceneEval(d, t, size, { blank })

    @Test
    fun theContentStaysWhereItIs() {
        val d = doc(ElementKind.FAKE_MOTION, moving = true)
        val c0 = ev(d, 0f).center("s")!!
        var felt = 0f
        for (k in 1 until 12) {
            val e = ev(d, k / 12f)
            val c = e.center("s")!!
            assertEquals(c0.x, c.x, 1e-3f); assertEquals(c0.y, c.y, 1e-3f)
            val f = MatrixMath.map(e.state("s")!!.felt, 0f, 0f)
            felt = maxOf(felt, abs(f.x - c.x) + abs(f.y - c.y))
        }
        assertTrue("it feels the container move ($felt px)", felt > 2f)
    }

    @Test
    fun anEmptyMovesItsContentButFakeMotionDoesNot() {
        val real = doc(ElementKind.GROUP, moving = true)
        val c0 = ev(real, 0f).center("s")!!
        val moved = (1 until 12).maxOf { k -> ev(real, k / 12f).center("s")!!.let { abs(it.x - c0.x) + abs(it.y - c0.y) } }
        assertTrue("an Empty's motion moves it ($moved px)", moved > 2f)
    }

    @Test
    fun floppyBonesSwingFromTheFeltMotion() {
        fun swing(d: AnimDoc): Float {
            val tips = (0 until 12).map { ev(d, it / 12f).anchorWorld("a")!! }
            return tips.maxOf { p -> abs(p.x - tips[0].x) + abs(p.y - tips[0].y) }
        }
        val still = swing(doc(ElementKind.FAKE_MOTION, moving = false))
        val felt = swing(doc(ElementKind.FAKE_MOTION, moving = true))
        assertTrue("no motion: the bone stays ($still px)", still < 0.01f)
        assertTrue("felt motion: the bone swings ($felt px)", felt > 0.5f)
    }

    @Test
    fun bonesBendBackInAPanning() {
        fun tip(x: Float, y: Float = 0f, grid: Boolean = false): android.graphics.PointF {
            val d0 = doc(ElementKind.FAKE_MOTION, moving = false)
            val star = d0.elements[1].let { if (grid) it.copy(mods = it.mods.map { m -> m.copy(params = m.params + ("grid" to 1f)) }) else it }
            return ev(d0.copy(elements = listOf(d0.elements[0].copy(fake = com.subspace.stickerlab.data.FakeMotionSettings(panX = x, panY = y)), star)), 0.3f).anchorWorld("a")!!.let { android.graphics.PointF(it.x, it.y) }
        }
        for (grid in listOf(false, true)) {
            val rest = tip(0f, grid = grid); val right = tip(1f, grid = grid); val left = tip(-1f, grid = grid)
            // the bone (30 px, upward) trails behind, the other way for the other way; more for more
            assertTrue(right.x < rest.x - 3f); assertEquals(rest.x - right.x, left.x - rest.x, 0.5f)
            assertTrue(tip(0.3f, grid = grid).x.let { it < rest.x - 0.5f && it > right.x })
        }
    }

    /** A curve on the panning: it comes and goes, and the bones swing with it. */
    @Test
    fun bonesSwingWithACurveOnThePanning() {
        val d0 = doc(ElementKind.FAKE_MOTION, moving = false)
        val path = com.subspace.stickerlab.data.Props.fake("box", "panX")
        fun swing(mode: com.subspace.stickerlab.data.DriveMode, ranges: List<com.subspace.stickerlab.data.FieldRange> = emptyList()): Float {
            val d = d0.copy(
                elements = listOf(d0.elements[0].copy(fake = com.subspace.stickerlab.data.FakeMotionSettings(panX = 1f)), d0.elements[1]), ranges = ranges,
                drivers = listOf(com.subspace.stickerlab.data.ValueDriver(path = path, mode = mode)),
            )
            val x = (0 until 24).map { ev(d, it / 24f).anchorWorld("a")!!.x }
            return x.max() - x.min()
        }
        val whole = swing(com.subspace.stickerlab.data.DriveMode.INPUT)
        assertTrue(swing(com.subspace.stickerlab.data.DriveMode.MULTIPLY) > 2f); assertTrue(whole > 2f)
        // a range of its own holds for the curve too (not in projects that had one before)
        assertTrue(swing(com.subspace.stickerlab.data.DriveMode.INPUT, listOf(com.subspace.stickerlab.data.FieldRange(path, 0f, 0.2f, curve = true))) < whole * 0.5f)
        assertEquals(whole, swing(com.subspace.stickerlab.data.DriveMode.INPUT, listOf(com.subspace.stickerlab.data.FieldRange(path, 0f, 0.2f))), 1e-3f)
    }

    @Test
    fun panningIsFeltByTheContentAndAddsUpWhenNested() {
        val d0 = doc(ElementKind.FAKE_MOTION, moving = false)
        val box = d0.elements[0].copy(fake = com.subspace.stickerlab.data.FakeMotionSettings(panX = 0.5f, panY = -0.25f))
        val inner = Element(id = "in", name = "Inner", kind = ElementKind.FAKE_MOTION, parentId = "box",
            fake = com.subspace.stickerlab.data.FakeMotionSettings(panX = 0.25f))
        val star = d0.elements[1].copy(parentId = "in")
        val d = d0.copy(elements = listOf(box, inner, star))
        val e = ev(d, 0.3f)
        val pan = e.state("s")!!.pan!!
        assertEquals(0.75f * size, pan.x, 1e-3f); assertEquals(-0.25f * size, pan.y, 1e-3f)
        // nothing moves
        assertEquals(ev(d, 0f).center("s")!!.x, e.center("s")!!.x, 1e-3f)
    }
}
