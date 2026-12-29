package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.PathMotion
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.Playback
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Motion weights, Constrain, curved paths and the newer effects. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MotionExtrasTest {
    private val s = 400f
    private val noPivots = LocalPivots(s)

    private fun motion(mo: MotionSettings, t: Float, pivots: PivotResolver = noPivots): Matrix =
        Matrix().also { Motion.compute(mo, t, s, 50f, 50f, pivots, it) }

    private fun values(m: Matrix) = FloatArray(9).also { m.getValues(it) }

    @Test
    fun fullWeightsChangeNothing() {
        for (n in listOf("bounce", "wobble", "flip", "jelly", "hover")) {
            val mo = MotionSettings().added(n)
            val weighted = mo.withFx(n, mo.fx(n).copy(wMove = 1f, wRotate = 1f, wScale = 1f, offset = 0f))
            for (t in listOf(0.1f, 0.33f, 0.7f)) {
                val a = values(motion(mo, t)); val b = values(motion(weighted, t))
                for (i in 0 until 6) assertEquals("$n $t", a[i], b[i], 1e-3f)
            }
        }
    }

    @Test
    fun noMoveKeepsTheCenterInPlace() {
        val mo = MotionSettings().added("bounce").let { it.withFx("bounce", it.bounce.copy(wMove = 0f)) }
        for (t in listOf(0.1f, 0.3f, 0.6f)) {
            val c = MatrixMath.map(motion(mo, t), 0f, 0f)
            assertEquals(0f, c.x, 1e-2f); assertEquals(0f, c.y, 1e-2f)
        }
        // but it still squashes
        val any = (0 until 20).any { abs(MatrixMath.scale(motion(mo, it / 20f)) - 1f) > 0.01f }
        assertTrue(any)
    }

    @Test
    fun noRotationKeepsItUpright() {
        val mo = MotionSettings().added("wobble").let { it.withFx("wobble", it.wobble.copy(wRotate = 0f)) }
        for (t in listOf(0.1f, 0.2f, 0.6f)) assertEquals(0f, MatrixMath.rotation(motion(mo, t)), 1e-2f)
        // half: half the angle
        val full = MotionSettings().added("wobble")
        val half = full.withFx("wobble", full.wobble.copy(wRotate = 0.5f))
        assertEquals(MatrixMath.rotation(motion(full, 0.1f)) / 2f, MatrixMath.rotation(motion(half, 0.1f)), 0.05f)
    }

    @Test
    fun noScaleUndoesAFlip() {
        val mo = MotionSettings().added("flip").let { it.withFx("flip", it.flip.copy(wScale = 0f)) }
        val v = values(motion(mo, 0.25f))
        assertEquals(1f, v[Matrix.MSCALE_X], 1e-3f)
        assertEquals(1f, v[Matrix.MSCALE_Y], 1e-3f)
    }

    @Test
    fun constrainFollowsTheTarget() {
        val ref = AnchorRef(AnchorMode.NAMED, "a1")
        var target = PointF(100f, 50f)
        val pivots = PivotResolver { r, def, _ -> if (r.mode == AnchorMode.NAMED) target else def }
        val on = MotionSettings().added("constrain").let { it.withFx("constrain", it.constrain.copy(anchor = ref)) }
        // no offset set: sits on the target
        var c = MatrixMath.map(motion(on, 0f, pivots), 0f, 0f)
        assertEquals(100f, c.x, 1e-3f); assertEquals(50f, c.y, 1e-3f)
        // offset set where the target was at (100, 50): keeps the distance, follows its movement
        val kept = on.withFx("constrain", on.constrain.copy(refX = 100f / s, refY = 50f / s, refSet = true))
        assertEquals(0f, MatrixMath.map(motion(kept, 0f, pivots), 0f, 0f).x, 1e-3f)
        target = PointF(130f, 40f)
        c = MatrixMath.map(motion(kept, 0f, pivots), 0f, 0f)
        assertEquals(30f, c.x, 1e-3f); assertEquals(-10f, c.y, 1e-3f)
        // half influence
        val half = kept.withFx("constrain", kept.constrain.copy(amount = 0.5f))
        assertEquals(15f, MatrixMath.map(motion(half, 0f, pivots), 0f, 0f).x, 1e-3f)
    }

    @Test
    fun curvedPathGoesThroughItsPointsAndBends() {
        val pts = listOf(PathPoint(0f, 0f), PathPoint(0.2f, -0.2f), PathPoint(0.4f, 0f))
        val straight = PathMotion(on = true, points = pts, playback = Playback.REPEAT)
        val curved = straight.copy(curved = true)
        // the points are reached at their times
        val times = SpecialMotion.pointTimes(curved).map { it.second }
        assertEquals(listOf(0f, 0.5f), times.take(2))
        val mid = SpecialMotion.path(curved, 0.5f)!!
        assertEquals(0.2f, mid.x, 1e-4f); assertEquals(-0.2f, mid.y, 1e-4f)
        // between the points it is off the straight line
        val a = SpecialMotion.path(straight, 0.25f)!!; val b = SpecialMotion.path(curved, 0.25f)!!
        assertTrue(abs(a.x - b.x) + abs(a.y - b.y) > 1e-3f)
        // an own handle changes the curve
        val handled = curved.copy(points = pts.toMutableList().also { it[1] = it[1].copy(hx = 0.3f, hy = 0f) })
        val c = SpecialMotion.path(handled, 0.25f)!!
        assertTrue(abs(c.x - b.x) + abs(c.y - b.y) > 1e-3f)
        assertTrue(SpecialMotion.outline(curved).size > 10)
    }

    @Test
    fun loopLabelsComeBackToTheFirstPoint() {
        val p = PathMotion(on = true, points = listOf(PathPoint(0f, 0f), PathPoint(0.2f, 0f), PathPoint(0f, 0.2f)), playback = Playback.LOOP)
        assertEquals(listOf("P1", "P2", "P3", "P1"), SpecialMotion.pointTimes(p).map { it.first })
    }

    private val size = 160
    private val blank = PreparedImage(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), null)

    private fun frame(mods: List<Effect>, t: Float = 0f): Bitmap {
        val el = Element(
            id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = mods,
        )
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        FrameRenderer(size).render(blank, AnimDoc(version = 2, elements = listOf(el)), t, out)
        return out
    }

    private fun same(a: Bitmap, b: Bitmap): Boolean {
        val pa = IntArray(a.width * a.height); val pb = IntArray(pa.size)
        a.getPixels(pa, 0, a.width, 0, 0, a.width, a.height)
        b.getPixels(pb, 0, b.width, 0, 0, b.width, b.height)
        return pa.contentEquals(pb)
    }

    @Test
    fun newerEffectsChangeThePicture() {
        val base = frame(emptyList())
        for (t in listOf(EffectType.LED, EffectType.SCREEN, EffectType.FUZZ, EffectType.FOG, EffectType.FISHEYE, EffectType.TWIRL, EffectType.RIPPLE)) {
            val f = frame(listOf(Effect("m", t)))
            assertFalse("$t changes the picture", same(base, f))
        }
        // every fuzz kind does something
        for (mode in 0..3) assertFalse("fuzz $mode", same(base, frame(listOf(Effect("m", EffectType.FUZZ, params = mapOf("mode" to mode.toFloat()))))))
        for (kind in 0..2) assertFalse("screen $kind", same(base, frame(listOf(Effect("m", EffectType.SCREEN, params = mapOf("kind" to kind.toFloat()))))))
    }

    @Test
    fun fogDriftsAndLoops() {
        val fog = Effect("f", EffectType.FOG, params = mapOf("speed" to 1f))
        assertFalse(same(frame(listOf(fog), 0f), frame(listOf(fog), 0.3f)))
    }

    @Test
    fun smokeAndFogPresetsExist() {
        val names = ParticleSpecs.PRESETS.map { it.first }
        assertTrue("Smoke" in names && "Fog" in names)
        assertTrue(ParticleSpecs.PRESET_COLORS.containsKey("Smoke"))
    }

    @Test
    fun constrainHasASpec() {
        assertTrue(com.subspace.stickerlab.data.MotionSpecs.spec("constrain") != null)
        assertTrue("constrain" in MotionSettings.FX_NAMES)
        assertEquals(Fx().copy(wMove = 0.5f).wMove, 0.5f)
    }

    @Test
    fun infiniteZoomLoopsSeamlessly() {
        val z = Effect("z", EffectType.INFINITE_ZOOM)
        val base = frame(emptyList())
        val a = frame(listOf(z), 0f)
        assertFalse("it changes the picture", same(base, a))
        assertFalse("it moves", same(a, frame(listOf(z), 0.4f)))
        // the end of the loop meets its start: almost no pixel differs much
        val b = frame(listOf(z), 0.999f)
        val pa = IntArray(size * size); val pb = IntArray(size * size)
        a.getPixels(pa, 0, size, 0, 0, size, size); b.getPixels(pb, 0, size, 0, 0, size, size)
        val off = pa.indices.count { i -> abs(android.graphics.Color.alpha(pa[i]) - android.graphics.Color.alpha(pb[i])) > 40 }
        assertTrue("seam: $off pixels", off < size * size / 100)
    }
}
