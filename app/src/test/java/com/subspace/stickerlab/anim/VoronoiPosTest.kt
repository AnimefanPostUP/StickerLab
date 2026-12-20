package com.subspace.stickerlab.anim

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.hypot

/** Voronoi's cell position ([NodeMath.vorpos]) agrees with its distances ([NodeMath.voronoi]). */
class VoronoiPosTest {
    @Test fun positionIsTheNearestPoint() {
        val a = FloatArray(4); val b = FloatArray(4)
        for (k in 0 until 50) {
            val x = k * 0.37f - 4f; val y = k * 0.71f % 5f
            NodeMath.voronoi(x, y, 1f, 3f, a)
            NodeMath.vorpos(x, y, 1f, 3f, b)
            assertEquals(a[0], b[3], 1e-5f)
            assertEquals(a[0], hypot(x - b[0], y - b[1]), 1e-4f)
            assertEquals(a[2], b[2], 1e-6f)
        }
    }
}
