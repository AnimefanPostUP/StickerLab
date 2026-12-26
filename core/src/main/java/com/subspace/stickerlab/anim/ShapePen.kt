package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the pictures of [ParticleShapes] and [TrailTextures] from short texts, in white: [s] pixels are 100 units.
 * A path is a row of commands with their numbers, all from 0,0: "M x y", "L x y…", "Q cx cy x y", "C ax ay bx by x y", "Z",
 * "O x y r" (disc), "E x y rx ry" (ellipse), "R x0 y0 x1 y1" (box), "B x0 y0 x1 y1 r" (round box). Where two parts overlap is a hole.
 */
internal class ShapePen(val c: Canvas, val p: Paint, private val s: Float) {
    private val k = s / 100f

    fun path(d: String): Path {
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        val w = d.trim().split(' ')
        var i = 0; var op = 'M'
        fun n() = w[i++].toFloat() * k
        while (i < w.size) {
            if (w[i][0].isLetter()) op = w[i++][0]
            when (op) {
                'M' -> { out.moveTo(n(), n()); op = 'L' }
                'L' -> out.lineTo(n(), n())
                'Q' -> out.quadTo(n(), n(), n(), n())
                'C' -> out.cubicTo(n(), n(), n(), n(), n(), n())
                'Z' -> out.close()
                'O' -> out.addCircle(n(), n(), n(), Path.Direction.CW)
                'E' -> { val x = n(); val y = n(); val a = n(); val b = n(); out.addOval(RectF(x - a, y - b, x + a, y + b), Path.Direction.CW) }
                'R' -> out.addRect(RectF(n(), n(), n(), n()), Path.Direction.CW)
                'B' -> { val r = RectF(n(), n(), n(), n()); val q = n(); out.addRoundRect(r, q, q, Path.Direction.CW) }
                else -> error("$op in $d")
            }
        }
        return out
    }

    /** [half] (the part right of the middle) with its mirror image to the left. */
    fun both(half: String): Path = path(half).let { r -> Path(r).apply { transform(Matrix().apply { setScale(-1f, 1f) }); op(r, Path.Op.UNION) } }

    /** [d] drawn as lines [w] units wide, as a shape. */
    fun lines(d: String, w: Float, round: Boolean = true): Path = Path().also { stroke(w, round); p.getFillPath(path(d), it); p.style = Paint.Style.FILL }

    private fun stroke(w: Float, round: Boolean = true) {
        p.style = Paint.Style.STROKE; p.strokeWidth = w * k; p.shader = null
        p.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT; p.strokeJoin = if (round) Paint.Join.ROUND else Paint.Join.MITER
    }

    private fun white(a: Float) = ((a.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or 0xFFFFFF

    /** [q] filled, without [cut]s. */
    fun fill(q: Path, vararg cut: Path, a: Float = 1f) {
        for (h in cut) q.op(h, Path.Op.DIFFERENCE)
        p.style = Paint.Style.FILL; p.shader = null; p.color = white(a); c.drawPath(q, p); p.color = -1
    }
    fun fill(d: String, vararg cut: Path, a: Float = 1f) = fill(path(d), *cut, a = a)
    fun line(d: String, w: Float, a: Float = 1f, round: Boolean = true) { stroke(w, round); p.color = white(a); c.drawPath(path(d), p); p.style = Paint.Style.FILL; p.color = -1 }

    /** [d] fading from strength [a0] at ([x0], [y0]) to [a1] at ([x1], [y1]). */
    fun fade(d: String, x0: Float, y0: Float, x1: Float, y1: Float, a0: Float = 1f, a1: Float = 0f) {
        p.style = Paint.Style.FILL; p.shader = LinearGradient(x0 * k, y0 * k, x1 * k, y1 * k, white(a0), white(a1), Shader.TileMode.CLAMP)
        c.drawPath(path(d), p); p.shader = null
    }

    /** A soft dot, solid up to [hard] of its radius. */
    fun glow(x: Float, y: Float, r: Float, a: Float = 1f, hard: Float = 0f) {
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(x * k, y * k, r * k, intArrayOf(white(a), white(a), white(0f)), floatArrayOf(0f, hard.coerceIn(0f, 0.95f), 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x * k, y * k, r * k, p); p.shader = null
    }

    /** [f] drawn [n] times around the middle. */
    inline fun around(n: Int, start: Float = 0f, f: (Int) -> Unit) { for (i in 0 until n) { c.save(); c.rotate(start + 360f * i / n); f(i); c.restore() } }
    inline fun at(x: Float, y: Float, scale: Float = 1f, turn: Float = 0f, f: () -> Unit) { c.save(); c.translate(x * unit, y * unit); c.rotate(turn); c.scale(scale, scale); f(); c.restore() }
    val unit get() = k

    /** The points of a curve as "M x y x y …": [f] for 0..1. */
    inline fun curve(n: Int = 48, f: (Float) -> Pair<Float, Float>): String = StringBuilder("M").apply { for (i in 0..n) { val (x, y) = f(i / n.toFloat()); append(" $x $y") } }.toString()
    /** A spiral from radius [r0] to [r1] in [turns] turns. */
    fun spiral(r0: Float, r1: Float, turns: Float, start: Float = 0f) = curve((kotlin.math.abs(turns) * 48f).toInt().coerceAtLeast(64)) { f -> val a = start + f * turns * 6.2831855f; val r = r0 + (r1 - r0) * f; cos(a) * r to sin(a) * r }
}
