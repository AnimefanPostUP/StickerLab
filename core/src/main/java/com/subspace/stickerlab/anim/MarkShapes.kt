package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.Path

/** The small filled marks the particle effects can be made of ("Shape" settings). */
object MarkShapes {
    const val DOT = 0
    const val STAR = 1
    const val HEART = 2
    const val TRIANGLE = 3
    const val DIAMOND = 4
    const val SNOWFLAKE = 5
    const val RING = 6
    const val FLOWER = 7
    const val MOON = 8
    const val SPARK = 9
    const val PAW = 10

    /** [path] becomes mark [kind], about [r] in radius around ([x], [y]). */
    fun path(path: Path, kind: Int, x: Float, y: Float, r: Float) {
        path.reset()
        when (kind) {
            STAR -> Shapes.star(path, x, y, r)
            HEART -> Shapes.heart(path, x, y, r * 0.9f)
            TRIANGLE -> { path.moveTo(x, y - r); path.lineTo(x + r * 0.87f, y + r * 0.5f); path.lineTo(x - r * 0.87f, y + r * 0.5f); path.close() }
            DIAMOND -> { path.moveTo(x, y - r); path.lineTo(x + r * 0.6f, y); path.lineTo(x, y + r); path.lineTo(x - r * 0.6f, y); path.close() }
            SNOWFLAKE -> {
                val arm = Path()
                for (k in 0 until 3) {
                    arm.reset(); arm.addRect(x - r, y - r * 0.14f, x + r, y + r * 0.14f, Path.Direction.CW)
                    arm.transform(Matrix().apply { setRotate(60f * k + 90f, x, y) })
                    path.addPath(arm)
                }
            }
            RING -> { path.addCircle(x, y, r * 0.85f, Path.Direction.CW); path.addCircle(x, y, r * 0.55f, Path.Direction.CCW) }
            FLOWER -> {
                for (k in 0 until 5) {
                    val a = TAU * k / 5f - PIF / 2f
                    path.addCircle(x + kotlin.math.cos(a) * r * 0.55f, y + kotlin.math.sin(a) * r * 0.55f, r * 0.42f, Path.Direction.CW)
                }
                path.addCircle(x, y, r * 0.3f, Path.Direction.CW)
            }
            MOON -> {
                path.moveTo(x + r * 0.35f, y - r * 0.9f)
                path.cubicTo(x - r * 1.2f, y - r * 0.9f, x - r * 1.2f, y + r * 0.9f, x + r * 0.35f, y + r * 0.9f)
                path.cubicTo(x - r * 0.35f, y + r * 0.45f, x - r * 0.35f, y - r * 0.45f, x + r * 0.35f, y - r * 0.9f)
                path.close()
            }
            SPARK -> {
                path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r)
                path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r); path.close()
            }
            PAW -> {
                path.addOval(x - r * 0.55f, y - r * 0.05f, x + r * 0.55f, y + r * 0.85f, Path.Direction.CW)
                for (k in 0 until 4) {
                    val dx = (k - 1.5f) * r * 0.52f; val dy = if (k == 1 || k == 2) -r * 0.6f else -r * 0.25f
                    path.addCircle(x + dx, y + dy, r * 0.23f, Path.Direction.CW)
                }
            }
            else -> path.addCircle(x, y, r * 0.65f, Path.Direction.CW)
        }
    }
}
