package com.subspace.stickerlab.ui.common

import com.subspace.stickerlab.data.Directions
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.isDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** A direction is set by pointing there. */
class DirectionDialTest {
    private fun to(deg: Float, far: Float, min: Float = -180f, max: Float = 180f, zero: Float = 0f): Float {
        val a = Math.toRadians(deg.toDouble()); return pointedAngle(far * cos(a).toFloat(), far * sin(a).toFloat(), min, max, zero)
    }

    @Test fun pointsWhereTheFingerIs() {
        assertEquals(0f, to(3f, 30f), 0f); assertEquals(90f, to(88f, 30f), 0f); assertEquals(-45f, to(-41f, 30f), 0f)
        // the further out the finer
        assertEquals(40f, to(38f, 100f), 0f); assertEquals(38f, to(38f, 200f), 0f)
        // other ranges: whole circles on, or the nearer end
        assertEquals(315f, to(-45f, 30f, 0f, 360f), 0f); assertEquals(0f, to(-30f, 30f, 0f, 180f), 0f); assertEquals(180f, to(-150f, 30f, 0f, 180f), 0f)
        // counted from up
        assertEquals(0f, to(-90f, 30f, zero = -90f), 0f); assertEquals(90f, to(0f, 30f, zero = -90f), 0f); assertEquals(-90f, to(180f, 30f, zero = -90f), 0f)
    }

    @Test fun whatIsADirection() {
        var n = 0
        for (t in EffectType.entries) for (p in EffectSpecs.spec(t).params) if (p.isDirection) n++
        println("$n directions"); assertTrue("$n", n > 100)
        assertFalse(EffectSpecs.spec(EffectType.SIM_BUBBLES_BG).param("count")!!.isDirection)
        assertEquals(-90f, Directions.zeroOf("rot", EffectType.FLAME_OUTLINE), 0f); assertEquals(-90f, Directions.zeroOf("freeAngle", EffectType.CONFETTI), 0f); assertEquals(0f, Directions.zeroOf("angle", EffectType.SHADOW), 0f)
    }
}
