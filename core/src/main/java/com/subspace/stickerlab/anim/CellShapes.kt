package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The shapes of one cell of a dot screen or light board (halftone, LED panel, dot matrix): signed
 * distances in cell units, for a shape as big as a dot of radius r. [AGSL] is the same for shaders.
 */
object CellShapes {
    const val CIRCLE = 0
    const val SQUARE = 1
    const val DIAMOND = 2
    const val HEXAGON = 3
    const val CROSS = 4
    const val RING = 5
    const val STAR = 6
    const val HEART = 7
    const val TRIANGLE = 8

    private const val SEG = 1.2566371f

    /** [sd] of cell shape [shape], or from [ParamPick.BASE][com.subspace.stickerlab.data.ParamPick] on of that particle shape. */
    fun sdOf(shape: Int, x: Float, y: Float, r: Float): Float = if (shape < com.subspace.stickerlab.data.ParamPick.BASE) sd(shape, x, y, r) else ShapeField.sd(ShapeField.field(shape - com.subspace.stickerlab.data.ParamPick.BASE), x, y, r)

    /** Distance of ([x], [y]) (from the cell's center, y down) to the edge of [shape]; below 0 inside. */
    fun sd(shape: Int, x: Float, y: Float, r: Float): Float {
        val ax = abs(x); val ay = abs(y)
        return when (shape) {
            SQUARE -> max(ax, ay) - r * 0.71f
            DIAMOND -> ax + ay - r * 1.41f
            HEXAGON -> max(0.866f * ax + 0.5f * ay, ay) - r * 0.98f
            CROSS -> {
                val l = r; val wd = r * r * 0.99f
                min(max(ax - l, ay - wd), max(ax - wd, ay - l))
            }
            RING -> abs(sqrt(x * x + y * y) - r * 0.5f) - r * r * 0.72f
            STAR -> {
                val big = r * 1.7f; val small = big * 0.52f
                var a = atan2(x, -y) + SEG / 2f
                a = abs(a - SEG * kotlin.math.floor(a / SEG) - SEG / 2f)
                val len = sqrt(x * x + y * y)
                val ex = small * cos(SEG / 2f) - big; val ey = small * sin(SEG / 2f)
                ((len * cos(a) - big) * ey - len * sin(a) * ex) / sqrt(ex * ex + ey * ey)
            }
            HEART -> {
                val s = max(r * 1.75f, 1e-4f)
                val px = ax / s; val py = -y / s + 0.55f
                if (px + py > 1f) (sqrt((px - 0.25f) * (px - 0.25f) + (py - 0.75f) * (py - 0.75f)) - 0.3535534f) * s
                else {
                    val h = 0.5f * max(px + py, 0f)
                    sqrt(min(px * px + (py - 1f) * (py - 1f), (px - h) * (px - h) + (py - h) * (py - h))) * sign(px - py) * s
                }
            }
            TRIANGLE -> max(y, 0.866f * ax - 0.5f * y) - r * 1.05f
            else -> sqrt(x * x + y * y) - r
        }
    }

    /** `cellSdOf` = [sdOf]; the shader also needs [ShapeField.setShape]. */
    val AGSL_OF get() = AGSL + ShapeField.AGSL_SHAPE + "float cellSdOf(float sh, float x, float y, float r) { return sh > 99.5 ? ownCell(x, y, r) : cellSd(sh, x, y, r); }\n"

    const val AGSL = """
float cellSd(float sh, float x, float y, float r) {
    float ax = abs(x); float ay = abs(y);
    if (sh < 0.5) return length(float2(x, y)) - r;
    if (sh < 1.5) return max(ax, ay) - r * 0.71;
    if (sh < 2.5) return ax + ay - r * 1.41;
    if (sh < 3.5) return max(0.866 * ax + 0.5 * ay, ay) - r * 0.98;
    if (sh < 4.5) { float wd = r * r * 0.99; return min(max(ax - r, ay - wd), max(ax - wd, ay - r)); }
    if (sh < 5.5) return abs(length(float2(x, y)) - r * 0.5) - r * r * 0.72;
    if (sh < 6.5) {
        float big = r * 1.7; float small = big * 0.52; float seg = 1.2566371;
        float a = (x == 0.0 && y == 0.0) ? 0.0 : atan(x, -y);
        a = abs(mod(a + seg / 2.0, seg) - seg / 2.0);
        float len = length(float2(x, y));
        float ex = small * cos(seg / 2.0) - big; float ey = small * sin(seg / 2.0);
        return ((len * cos(a) - big) * ey - len * sin(a) * ex) / sqrt(ex * ex + ey * ey);
    }
    if (sh < 7.5) {
        float s = max(r * 1.75, 0.0001);
        float px = ax / s; float py = -y / s + 0.55;
        if (px + py > 1.0) return (length(float2(px - 0.25, py - 0.75)) - 0.3535534) * s;
        float h = 0.5 * max(px + py, 0.0);
        return sqrt(min(dot(float2(px, py - 1.0), float2(px, py - 1.0)), dot(float2(px - h, py - h), float2(px - h, py - h)))) * sign(px - py) * s;
    }
    return max(y, 0.866 * ax - 0.5 * y) - r * 1.05;
}
"""
}
