package com.subspace.stickerlab.data

import kotlin.math.sqrt

/**
 * What all curve editors offer: how one joint's handle behaves ([POINTS]) and the falloff, the
 * shape of the way from one joint to the next ([FALLOFFS]). Both are stored by index: only append.
 */
object CurveShapes {
    /** Auto: smooth through it. Corner: straight in and out. Flat: level (ease). Step: holds its value up to the next joint. */
    val POINTS = listOf("Auto", "Corner", "Flat", "Step")
    const val AUTO = 0
    const val CORNER = 1
    const val FLAT = 2
    const val STEP = 3

    val FALLOFFS = listOf("Linear", "Smooth", "Ease in", "Ease out", "Ease in-out", "Root", "Sphere", "Sharp", "Constant")
    const val LINEAR = 0
    const val SMOOTH = 1
    const val CONSTANT = 8

    /** How far along the way (0..1) a part of falloff [f] is at [s] (0..1); [SMOOTH] is a spline of its own. */
    fun ease(f: Int, s: Float): Float = when (f) {
        2 -> s * s
        3 -> 1f - (1f - s) * (1f - s)
        4 -> s * s * (3f - 2f * s)
        5 -> sqrt(s.coerceAtLeast(0f))
        6 -> sqrt((s * (2f - s)).coerceAtLeast(0f))
        7 -> s * s * s * s
        CONSTANT -> 0f
        else -> s
    }
}
