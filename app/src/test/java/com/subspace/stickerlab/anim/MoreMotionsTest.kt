package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.MoreMotionSpecs
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionSpecs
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
            assertTrue("$n does not move", samples.any { !close(it, start, 0.002f) })
            if (n !in wraps) {
                val end = at(mo, 0.99995f)
                assertTrue("$n: the loop's end does not meet its start", close(start, end, 0.03f))
            }
        }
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
