package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.MoreMotionSpecs
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The newer motions and the options added to every motion. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MoreMotionsTest {
    private val s = 400f

    private fun at(mo: MotionSettings, t: Float): FloatArray {
        val m = Matrix()
        Motion.compute(mo, t, s, 50f, 60f, LocalPivots(s), m)
        return FloatArray(9).also { m.getValues(it) }
    }

    private fun close(a: FloatArray, b: FloatArray, tol: Float): Boolean =
        (0 until 6).all { i -> abs(a[i] - b[i]) <= tol * (if (i == 2 || i == 5) s else 1f) }

    /** Wrap around the frame on purpose: they leave on one side and come back on the other, off screen. */
    private val wraps = setOf("conveyor", "bubbleRise", "loopLoop", "slideInOut")

    @Test
    fun everyNewMotionHasASpecAndIsAComponent() {
        for (n in MoreMotionSpecs.NAMES) {
            assertTrue(n, MotionSpecs.spec(n) != null)
            assertTrue(n, n in MotionSettings.FX_NAMES)
            assertTrue(n, n in MotionSettings().added(n).components())
            assertTrue(n, MotionSettings().added(n).fx(n).on)
        }
    }

    @Test
    fun everyNewMotionMovesAndLoopsSeamlessly() {
        for (n in MoreMotionSpecs.NAMES) {
            val mo = MotionSettings().added(n)
            val start = at(mo, 0f)
            val samples = (1..40).map { at(mo, it / 41f) }
            for (v in samples + listOf(start)) assertFalse("$n gives NaN", v.any { it.isNaN() || it.isInfinite() })
            // the target motions need a target (see targetMotionsFollowAMovingTarget)
            if (n in MoreMotionSpecs.TARGET_NAMES) { assertTrue("$n moves without a target", samples.all { close(it, start, 0.0001f) }); continue }
            // motions in depth may only change the depth (see DepthMotionsTest)
            if (n !in MoreMotionSpecs.DEPTH_NAMES + MoreMotionSpecs.SCENE_NAMES) assertTrue("$n does not move", samples.any { !close(it, start, 0.002f) })
            if (n !in wraps) {
                val end = at(mo, 0.99995f)
                assertTrue("$n: the loop's end does not meet its start", close(start, end, 0.03f))
            }
        }
    }

    /** A target circling the element once per loop, coming nearer and going further (0.6..1.6 × [r0]), so the loop stays seamless. */
    private fun circling(t: Float, r0: Float): android.graphics.PointF {
        val r = r0 * (1.1f - 0.5f * kotlin.math.cos(TAU * t))
        return android.graphics.PointF(r * kotlin.math.cos(TAU * t), r * kotlin.math.sin(TAU * t))
    }

    private fun targeted(name: String, t: Float, target: android.graphics.PointF, change: (com.subspace.stickerlab.data.Fx) -> com.subspace.stickerlab.data.Fx = { it }): Matrix {
        val base = MotionSettings().added(name)
        val ref = com.subspace.stickerlab.data.AnchorRef(com.subspace.stickerlab.data.AnchorMode.NAMED, "a")
        val mo = base.withFx(name, change(base.fx(name).copy(anchor = ref)))
        val pivots = PivotResolver { r, def, _ -> if (r.mode == com.subspace.stickerlab.data.AnchorMode.NAMED) target else def }
        return Matrix().also { Motion.compute(mo, t, s, 50f, 60f, pivots, it) }
    }

    private fun vals(m: Matrix) = FloatArray(9).also { m.getValues(it) }

    @Test
    fun targetMotionsFollowAMovingTarget() {
        for (n in MoreMotionSpecs.TARGET_NAMES) {
            // a target near enough for the range-limited ones (Shy away, Drawn to target, Grow when near)
            val start = vals(targeted(n, 0f, circling(0f, 60f)))
            val samples = (1..40).map { vals(targeted(n, it / 41f, circling(it / 41f, 60f))) }
            for (v in samples + listOf(start)) assertFalse("$n gives NaN", v.any { it.isNaN() || it.isInfinite() })
            assertTrue("$n does not move", samples.any { !close(it, start, 0.002f) })
            val end = vals(targeted(n, 0.99995f, circling(0.99995f, 60f)))
            assertTrue("$n: the loop's end does not meet its start", close(start, end, 0.03f))
            // a target right on the center: still no NaN
            assertFalse("$n on the center", vals(targeted(n, 0.3f, android.graphics.PointF(0f, 0f))).any { it.isNaN() || it.isInfinite() })
        }
    }

    @Test
    fun targetMotionsDoWhatTheySay() {
        val right = android.graphics.PointF(100f, 0f)
        fun center(m: Matrix) = MatrixMath.map(m, 0f, 0f)
        // eyes: toward the target, at most the range (0.5 × 0.12 × 400 = 24 px)
        center(targeted("eyeFollow", 0f, right)).let { assertTrue("$it", it.x > 1f && it.x <= 24.01f && abs(it.y) < 0.01f) }
        // leash 0.3 × 0.5 × 400 = 60 px: the target at 100 px drags the center to 40 px
        assertEquals(40f, center(targeted("leash", 0f, right) { it.copy(extra = 0f) }).x, 0.01f)
        assertEquals(0f, center(targeted("leash", 0f, android.graphics.PointF(50f, 0f))).x, 0.01f)
        // shy away: pushed left; drawn to: pulled right
        assertTrue(center(targeted("avoid", 0f, right)).x < -1f)
        assertTrue(center(targeted("attract", 0f, right)).x > 1f)
        // grow when near: bigger, or smaller with Shrink instead
        assertTrue(MatrixMath.scale(targeted("proximity", 0f, right)) > 1.01f)
        assertTrue(MatrixMath.scale(targeted("proximity", 0f, right) { it.withP("shrink", 1f) }) < 0.99f)
        // lean toward a target up and to the right: the top goes right
        MatrixMath.map(targeted("leanTo", 0f, android.graphics.PointF(200f, -200f)), 0f, -60f).let { assertTrue("$it", it.x > 1f) }
        // stretch: the side facing the target reaches further, the back edge stays
        val st = targeted("stretchTo", 0f, android.graphics.PointF(200f, 0f))
        assertTrue(MatrixMath.map(st, 50f, 0f).x > 60f)
        assertEquals(-50f, MatrixMath.map(st, -50f, 0f).x, 0.01f)
        // circle: at the radius (0.5 × 0.4 × 400 = 80 px) from the target
        center(targeted("orbitTarget", 0.1f, right)).let { assertEquals(80f, kotlin.math.hypot(it.x - 100f, it.y), 0.01f) }
        // hang: the top sits the string length (0.2 × 0.5 × 400 = 40 px) below the target at rest of the swing
        MatrixMath.map(targeted("hangFrom", 0f, right), 0f, -60f).let { assertEquals(100f, it.x, 0.01f); assertEquals(40f, it.y, 0.01f) }
    }

    @Test
    fun timeWindowRestsOutsideIt() {
        val name = "wobble"
        val base = MotionSettings().added(name)
        val mo = base.withFx(name, base.fx(name).withP("win0", 0.5f).withP("win1", 1f))
        val rest = at(MotionSettings(), 0f)
        // the first half of the loop: still at its start pose (wobble's start = upright)
        assertTrue(close(at(mo, 0.2f), rest, 0.001f))
        assertFalse(close(at(mo, 0.6f), rest, 0.001f))
    }

    @Test
    fun stopMotionHoldsPoses() {
        val name = "spin"
        val base = MotionSettings().added(name)
        val mo = base.withFx(name, base.fx(name).withP("poses", 4f))
        assertTrue(close(at(mo, 0.26f), at(mo, 0.49f), 0.0001f))
        assertFalse(close(at(mo, 0.24f), at(mo, 0.26f), 0.0001f))
    }

    @Test
    fun addedOptionsChangeTheOldMotions() {
        for ((name, params) in MoreMotionSpecs.ADDED) {
            val base = MotionSettings().added(name)
            for (p in params) {
                val v = when {
                    p.track == com.subspace.stickerlab.data.TrackHint.ANGLE && p.max >= 180f -> 90f
                    p.default == p.max -> p.min
                    else -> p.max
                }
                val mo = base.withFx(name, base.fx(name).withP(p.key, v))
                val any = (1..20).any { i -> !close(at(mo, i / 21f), at(base, i / 21f), 0.0005f) }
                // Look at / Constrain need a target anchor to do anything
                if (name != "lookAt" && name != "constrain") assertTrue("$name.${p.key} changes nothing", any)
            }
        }
    }
}
