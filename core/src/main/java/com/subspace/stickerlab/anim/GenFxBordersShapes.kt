package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/** The shapes a stamped border can use instead of its own units ("Shape"; 0 = its own). */
internal val BORDER_SHAPES = listOf("Own", "Paws", "Music notes", "Snowflakes", "Raindrops", "Clovers", "Pentagons", "Bows")

/** The patterns made of repeated units, which have "Shape" and "Turn". */
val STAMP_BORDERS = setOf(
    "DOTS", "SQUARES", "DIAMONDS", "TRIANGLES", "HEXAGONS", "RINGS", "PIXELS", "CROSSES", "CHEVRONS", "ARROWS",
    "HEARTS", "STARS", "SPARKLES", "FLOWERS", "MOONS", "BUBBLES", "LEAVES", "FLAMES", "BOLTS", "GEMS", "LINKS",
)

/** The patterns drawn as waving lines along the frame, which have "Wave height" (and "Line weight"). */
val WAVE_BORDERS = setOf("WAVE", "ZIGZAG", "SQUARE_WAVE", "SCALLOP", "ROPE")

/** The patterns drawn as lines along the frame, which have "Line weight". */
val LINE_BORDERS = setOf("LINE", "DOUBLE", "TRIPLE") + WAVE_BORDERS

/** The patterns with a point, which have "Point outward". */
val POINTED_BORDERS = setOf("SPIKES", "TEETH", "TICKS")

/** The parts of the frame a border can be kept to ("Sides"; 0 = all round). */
internal val BORDER_WHERE = listOf("All", "Top and bottom", "Left and right", "Top", "Bottom", "Left", "Right", "Corners only")

/**
 * The part [kind] (1.. of [BORDER_WHERE]) of the frame [f]: each side is the triangle from its two
 * corners to the middle (so two sides meet in a miter), "Corners only" a square in each corner.
 */
internal fun sidesPath(f: RectF, kind: Int): Path {
    val path = Path()
    fun side(x0: Float, y0: Float, x1: Float, y1: Float) {
        path.moveTo(x0, y0); path.lineTo(x1, y1); path.lineTo(f.centerX(), f.centerY()); path.close()
    }
    if (kind == 7) {
        val s = minOf(f.width(), f.height()) * 0.3f
        for (x in floatArrayOf(f.left, f.right - s)) for (y in floatArrayOf(f.top, f.bottom - s)) path.addRect(x, y, x + s, y + s, Path.Direction.CW)
        return path
    }
    if (kind == 1 || kind == 3) side(f.left, f.top, f.right, f.top)
    if (kind == 1 || kind == 4) side(f.right, f.bottom, f.left, f.bottom)
    if (kind == 2 || kind == 5) side(f.left, f.bottom, f.left, f.top)
    if (kind == 2 || kind == 6) side(f.right, f.top, f.right, f.bottom)
    return path
}

/** Draws [block] only on the sides chosen by the setting "where". */
internal fun Gx.whereClipped(c: Canvas, block: () -> Unit) {
    val kind = i("where")
    if (kind <= 0) { block(); return }
    val n = c.save()
    c.clipPath(sidesPath(frame, kind))
    try { block() } finally { c.restoreToCount(n) }
}

/** Which corners an effect of the four corners uses ("Corners"; corner 0 = top left, then clockwise). */
internal val CORNER_SETS = listOf("All", "Top", "Bottom", "Left", "Right", "Diagonal \u2198", "Diagonal \u2199")

internal fun cornerOn(set: Int, q: Int) = when (set) {
    1 -> q < 2
    2 -> q >= 2
    3 -> q == 0 || q == 3
    4 -> q == 1 || q == 2
    5 -> q % 2 == 0
    6 -> q % 2 == 1
    else -> true
}

/** Unit [kind] (1.. of [BORDER_SHAPES]) around (0, 0) with half size [r]. */
internal fun Gx.borderShape(c: Canvas, p: Paint, path: Path, kind: Int, r: Float, color: Int) {
    fill(p, color)
    com.subspace.stickerlab.data.ParamPick.of(kind.toFloat())?.let { OwnShape.path(path, it, 0f, 0f, r); c.drawPath(path, p); return }
    path.reset()
    when (kind) {
        1 -> {
            c.drawOval(RectF(-r * 0.55f, -r * 0.05f, r * 0.55f, r * 0.85f), p)
            for (k in 0 until 4) {
                val a = TAU * (-0.375f + k / 12f)
                c.drawCircle(cos(a) * r * 0.75f, sin(a) * r * 0.65f + r * 0.1f, r * 0.23f, p)
            }
        }
        2 -> {
            c.drawOval(RectF(-r * 0.75f, r * 0.3f, r * 0.05f, r * 0.9f), p)
            c.drawRect(-r * 0.11f, -r * 0.9f, r * 0.08f, r * 0.62f, p)
            path.moveTo(0f, -r * 0.9f); path.quadTo(r * 0.85f, -r * 0.55f, r * 0.55f, r * 0.15f)
            path.quadTo(r * 0.6f, -r * 0.35f, 0f, -r * 0.45f); path.close()
            c.drawPath(path, p)
        }
        3 -> {
            stroke(p, color, r * 0.17f)
            for (k in 0 until 6) {
                val a = TAU * k / 6f - TAU / 4f
                val ex = cos(a); val ey = sin(a)
                c.drawLine(0f, 0f, ex * r, ey * r, p)
                for (s in intArrayOf(-1, 1)) {
                    val b = a + s * TAU / 8f
                    c.drawLine(ex * r * 0.55f, ey * r * 0.55f, ex * r * 0.55f + cos(b) * r * 0.32f, ey * r * 0.55f + sin(b) * r * 0.32f, p)
                }
            }
        }
        4 -> {
            path.moveTo(0f, -r); path.cubicTo(r * 0.25f, -r * 0.45f, r * 0.7f, -r * 0.05f, r * 0.62f, r * 0.38f)
            path.cubicTo(r * 0.5f, r * 1.1f, -r * 0.5f, r * 1.1f, -r * 0.62f, r * 0.38f)
            path.cubicTo(-r * 0.7f, -r * 0.05f, -r * 0.25f, -r * 0.45f, 0f, -r); path.close()
            c.drawPath(path, p)
        }
        5 -> {
            for (k in 0 until 4) {
                c.save(); c.rotate(90f * k + 45f)
                heart(path, 0f, -r * 0.5f, r * 0.52f); c.drawPath(path, p)
                c.restore()
            }
            c.drawCircle(0f, 0f, r * 0.16f, p)
        }
        6 -> {
            for (k in 0 until 5) {
                val a = TAU * k / 5f - TAU / 4f
                if (k == 0) path.moveTo(cos(a) * r * 0.9f, sin(a) * r * 0.9f) else path.lineTo(cos(a) * r * 0.9f, sin(a) * r * 0.9f)
            }
            path.close(); c.drawPath(path, p)
        }
        else -> {
            for (s in intArrayOf(-1, 1)) {
                path.moveTo(0f, 0f); path.lineTo(s * r, -r * 0.65f); path.quadTo(s * r * 1.2f, 0f, s * r, r * 0.65f); path.close()
            }
            c.drawPath(path, p)
            c.drawCircle(0f, 0f, r * 0.27f, p)
        }
    }
}

/** The shapes of an iris opening ("Shape" of the iris effects; 0 = a circle). */
internal val IRIS_SHAPES = listOf("Circle", "Heart", "Star", "Diamond", "Hexagon")

/** How much wider than the circle [kind] must open to clear the same corners. */
internal fun irisCover(kind: Int) = when (kind) { 0 -> 1f; 2 -> 2.4f; else -> 1.7f }

/** Puts the opening [kind] of [IRIS_SHAPES] around ([x], [y]) with radius [r] into [path], replacing what it held. */
internal fun Gx.irisHole(path: Path, kind: Int, x: Float, y: Float, r: Float) {
    com.subspace.stickerlab.data.ParamPick.of(kind.toFloat())?.let { OwnShape.path(path, it, x, y, r * 1.1f); return }
    path.reset()
    when (kind) {
        1 -> heart(path, x, y, r * 1.1f)
        2 -> star(path, x, y, r * 1.35f, 5, 0.5f)
        3 -> { path.moveTo(x, y - r * 1.25f); path.lineTo(x + r * 1.1f, y); path.lineTo(x, y + r * 1.25f); path.lineTo(x - r * 1.1f, y); path.close() }
        4 -> {
            for (k in 0 until 6) {
                val a = TAU * k / 6f
                if (k == 0) path.moveTo(x + cos(a) * r * 1.1f, y + sin(a) * r * 1.1f) else path.lineTo(x + cos(a) * r * 1.1f, y + sin(a) * r * 1.1f)
            }
            path.close()
        }
        else -> path.addCircle(x, y, r, Path.Direction.CW)
    }
}
