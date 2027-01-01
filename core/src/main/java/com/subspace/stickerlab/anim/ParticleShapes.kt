package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The particle shape and texture library: pictures drawn in code, white on transparent (a particle's
 * color tints them), numbered from [FIRST] after the ten-odd basic shapes of
 * [com.subspace.stickerlab.data.ParticleSpecs.SHAPES]. Index = [FIRST] + position in [defs]: never reorder or
 * remove one (projects store the number), only add at the end.
 */
object ParticleShapes {
    /** Number of the first library shape (the basic shapes before it are drawn by [ParticleDrawer]). */
    const val FIRST = 17

    /** A shape: [draw] fills it at radius r around the origin with a white paint; [ex] / [ey] = half its box in radii. */
    class Def(val name: String, val cat: String, val ex: Float, val ey: Float, val draw: (Canvas, Paint, Float) -> Unit)

    val defs: List<Def> by lazy { build() }
    val names: List<String> get() = defs.map { it.name }

    /** The categories in order, with their shapes' numbers. */
    val categories: List<Pair<String, List<Int>>> by lazy {
        defs.indices.groupBy { defs[it].cat }.map { (c, l) -> c to l.map { it + FIRST } }
    }

    fun extents(shape: Int): Pair<Float, Float> = defs.getOrNull(shape - FIRST)?.let { it.ex to it.ey } ?: (1f to 1f)

    /** Draws library shape [shape] at radius [r] on [c] in white ([p] is reset to a plain fill afterwards). */
    fun draw(c: Canvas, shape: Int, r: Float, p: Paint) {
        val d = defs.getOrNull(shape - FIRST) ?: return
        p.style = Paint.Style.FILL; p.shader = null; p.color = -1
        d.draw(c, p, r)
        p.style = Paint.Style.FILL; p.shader = null; p.strokeCap = Paint.Cap.BUTT; p.strokeJoin = Paint.Join.MITER; p.color = -1
    }

    /** Library shape [shape] alone on a transparent [px] × [px] picture (white; for the menu). */
    fun thumb(shape: Int, px: Int): Bitmap {
        val d = defs.getOrNull(shape - FIRST)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        if (d == null) return bmp
        val c = Canvas(bmp)
        val r = px / 2f / maxOf(d.ex, d.ey) * 0.94f
        c.translate(px / 2f, px / 2f)
        draw(c, shape, r, Paint(Paint.ANTI_ALIAS_FLAG))
        return bmp
    }

    // ---- drawing helpers --------------------------------------------------------------------------

    private const val TAU = 6.2831855f
    private fun w(a: Float): Int = ((a.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or 0xFFFFFF
    private fun hash(i: Int): Float { val s = sin(i * 12.9898f + 4.1f) * 43758.547f; return s - kotlin.math.floor(s) }

    private fun poly(c: Canvas, p: Paint, n: Int, r: Float, rot: Float = -90f) {
        val path = Path()
        for (i in 0 until n) {
            val a = Math.toRadians((rot + 360.0 * i / n))
            val x = (cos(a) * r).toFloat(); val y = (sin(a) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close(); c.drawPath(path, p)
    }

    private fun starPath(n: Int, ro: Float, ri: Float, rot: Float = -90f): Path {
        val path = Path()
        for (i in 0 until n * 2) {
            val a = Math.toRadians(rot + 180.0 * i / n)
            val rr = if (i % 2 == 0) ro else ri
            val x = (cos(a) * rr).toFloat(); val y = (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close(); return path
    }

    private fun stroke(p: Paint, wd: Float, round: Boolean = true) {
        p.style = Paint.Style.STROKE; p.strokeWidth = wd
        if (round) { p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND }
    }
    private fun fill(p: Paint) { p.style = Paint.Style.FILL; p.shader = null }

    /** A soft dot: alpha [a] in the middle to 0 at [rad]. */
    private fun dot(c: Canvas, p: Paint, x: Float, y: Float, rad: Float, a: Float = 1f, hard: Float = 0f) {
        if (rad <= 0f) return
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(x, y, rad, intArrayOf(w(a), w(a), w(0f)), floatArrayOf(0f, hard.coerceIn(0f, 0.95f), 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, rad, p); p.shader = null
    }

    /** [path] filled with alpha [a0] at (x0, y0) fading to [a1] at (x1, y1). */
    private fun fade(c: Canvas, p: Paint, path: Path, x0: Float, y0: Float, x1: Float, y1: Float, a0: Float, a1: Float) {
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(x0, y0, x1, y1, w(a0), w(a1), Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
    }

    private fun lens(r: Float, hw: Float): Path = Path().apply {
        moveTo(-r, 0f); quadTo(0f, -hw, r, 0f); quadTo(0f, hw, -r, 0f); close()
    }

    private fun petals(c: Canvas, p: Paint, n: Int, r: Float, wd: Float, rot: Float = -90f) {
        for (i in 0 until n) {
            c.save(); c.rotate(rot + 360f * i / n)
            val path = Path()
            path.moveTo(0f, 0f); path.cubicTo(r * 0.3f, -r * wd, r * 0.85f, -r * wd * 0.8f, r, 0f); path.cubicTo(r * 0.85f, r * wd * 0.8f, r * 0.3f, r * wd, 0f, 0f)
            c.drawPath(path, p); c.restore()
        }
    }

    private fun cluster(c: Canvas, p: Paint, r: Float, seed: Int, n: Int, spread: Float, rad0: Float, rad1: Float, a: Float, soft: Boolean) {
        for (i in 0 until n) {
            val ang = hash(seed + i * 3) * TAU; val d = sqrt(hash(seed + i * 3 + 1)) * spread * r
            val rr = (rad0 + (rad1 - rad0) * hash(seed + i * 3 + 2)) * r
            if (soft) dot(c, p, cos(ang) * d, sin(ang) * d, rr, a) else { fill(p); c.drawCircle(cos(ang) * d, sin(ang) * d, rr, p) }
        }
    }

    private fun bolt(path: Path, r: Float, x0: Float, y0: Float, x1: Float, y1: Float, seed: Int, parts: Int, jag: Float) {
        path.moveTo(x0, y0)
        for (i in 1 until parts) {
            val f = i / parts.toFloat()
            val nx = -(y1 - y0); val ny = x1 - x0
            val l = sqrt(nx * nx + ny * ny).coerceAtLeast(1e-3f)
            val o = (hash(seed + i) - 0.5f) * 2f * jag * r
            path.lineTo(x0 + (x1 - x0) * f + nx / l * o, y0 + (y1 - y0) * f + ny / l * o)
        }
        path.lineTo(x1, y1)
    }

    private fun heartPath(r: Float): Path = Path().apply {
        moveTo(0f, r * 0.95f)
        cubicTo(-r * 1.35f, -r * 0.05f, -r * 0.75f, -r * 1.0f, 0f, -r * 0.35f)
        cubicTo(r * 0.75f, -r * 1.0f, r * 1.35f, -r * 0.05f, 0f, r * 0.95f)
        close()
    }

    private fun pixels(c: Canvas, p: Paint, r: Float, rows: List<String>) {
        val n = rows.size; val cell = 2f * r / n
        fill(p)
        for ((y, row) in rows.withIndex()) for ((x, ch) in row.withIndex()) if (ch == '#') {
            c.drawRect(-r + x * cell + 0.02f * cell, -r + y * cell + 0.02f * cell, -r + (x + 1) * cell - 0.02f * cell, -r + (y + 1) * cell - 0.02f * cell, p)
        }
    }

    // ---- the library ------------------------------------------------------------------------------

    private fun build(): List<Def> {
        val out = ArrayList<Def>()
        var cat = ""
        fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: (Canvas, Paint, Float) -> Unit) { out += Def(name, cat, ex, ey, draw) }

        cat = "Geometric"
        add("Pentagon") { c, p, r -> poly(c, p, 5, r) }
        add("Hexagon") { c, p, r -> poly(c, p, 6, r, 0f) }
        add("Heptagon") { c, p, r -> poly(c, p, 7, r) }
        add("Octagon") { c, p, r -> poly(c, p, 8, r, 22.5f) }
        add("Diamond") { c, p, r -> poly(c, p, 4, r) }
        add("Kite", 0.7f, 1.2f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.15f); h.lineTo(r * 0.6f, -r * 0.2f); h.lineTo(0f, r * 1.1f); h.lineTo(-r * 0.6f, -r * 0.2f); h.close(); c.drawPath(h, p) }
        add("Capsule", 1.1f, 0.5f) { c, p, r -> c.drawRoundRect(-r, -r * 0.42f, r, r * 0.42f, r * 0.42f, r * 0.42f, p) }
        add("Semicircle", 1.05f, 0.6f) { c, p, r -> c.drawArc(RectF(-r, -r * 0.5f, r, r * 1.5f), 180f, 180f, true, p) }
        add("Pie quarter") { c, p, r -> c.drawArc(RectF(-r, -r, r, r), 270f, 90f, true, p) }
        add("Arch", 1.05f, 0.7f) { c, p, r -> stroke(p, r * 0.32f, false); c.drawArc(RectF(-r * 0.85f, -r * 0.6f, r * 0.85f, r * 1.1f), 180f, 180f, false, p) }
        add("Plus") { c, p, r -> c.drawRect(-r * 0.3f, -r, r * 0.3f, r, p); c.drawRect(-r, -r * 0.3f, r, r * 0.3f, p) }
        add("Cross") { c, p, r -> c.save(); c.rotate(45f); c.drawRect(-r * 0.26f, -r * 1.1f, r * 0.26f, r * 1.1f, p); c.drawRect(-r * 1.1f, -r * 0.26f, r * 1.1f, r * 0.26f, p); c.restore() }
        add("Chevron") { c, p, r -> stroke(p, r * 0.36f); val h = Path(); h.moveTo(-r * 0.7f, -r * 0.6f); h.lineTo(r * 0.45f, 0f); h.lineTo(-r * 0.7f, r * 0.6f); c.drawPath(h, p) }
        add("Arrow", 1.1f, 0.8f) { c, p, r -> val h = Path(); h.moveTo(r, 0f); h.lineTo(0f, -r * 0.75f); h.lineTo(0f, -r * 0.3f); h.lineTo(-r, -r * 0.3f); h.lineTo(-r, r * 0.3f); h.lineTo(0f, r * 0.3f); h.lineTo(0f, r * 0.75f); h.close(); c.drawPath(h, p) }
        add("Trapezoid", 1.1f, 0.7f) { c, p, r -> val h = Path(); h.moveTo(-r * 0.55f, -r * 0.6f); h.lineTo(r * 0.55f, -r * 0.6f); h.lineTo(r, r * 0.6f); h.lineTo(-r, r * 0.6f); h.close(); c.drawPath(h, p) }
        add("Rounded square") { c, p, r -> c.drawRoundRect(-r, -r, r, r, r * 0.35f, r * 0.35f, p) }
        add("Thick ring") { c, p, r -> stroke(p, r * 0.45f); c.drawCircle(0f, 0f, r * 0.75f, p) }
        add("Double ring") { c, p, r -> stroke(p, r * 0.14f); c.drawCircle(0f, 0f, r * 0.95f, p); c.drawCircle(0f, 0f, r * 0.62f, p) }
        add("Dashed ring") { c, p, r -> stroke(p, r * 0.2f, false); for (i in 0 until 12) c.drawArc(RectF(-r * 0.85f, -r * 0.85f, r * 0.85f, r * 0.85f), i * 30f, 18f, false, p) }
        add("Target") { c, p, r -> fill(p); c.drawCircle(0f, 0f, r * 0.2f, p); stroke(p, r * 0.14f); c.drawCircle(0f, 0f, r * 0.55f, p); c.drawCircle(0f, 0f, r * 0.9f, p) }
        add("Hex ring") { c, p, r -> stroke(p, r * 0.2f); val h = Path(); for (i in 0 until 6) { val a = Math.toRadians(60.0 * i); val x = (cos(a) * r * 0.82f).toFloat(); val y = (sin(a) * r * 0.82f).toFloat(); if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; h.close(); c.drawPath(h, p) }
        add("Square frame") { c, p, r -> stroke(p, r * 0.22f, false); c.drawRect(-r * 0.8f, -r * 0.8f, r * 0.8f, r * 0.8f, p) }
        add("Triangle ring") { c, p, r -> stroke(p, r * 0.2f); val h = Path(); h.moveTo(0f, -r * 0.8f); h.lineTo(r * 0.75f, r * 0.55f); h.lineTo(-r * 0.75f, r * 0.55f); h.close(); c.drawPath(h, p) }
        add("Lens", 1.1f, 0.6f) { c, p, r -> c.drawPath(lens(r, r * 1.1f), p) }
        add("Wide ellipse", 1.1f, 0.6f) { c, p, r -> c.drawOval(-r, -r * 0.55f, r, r * 0.55f, p) }
        add("Tall ellipse", 0.6f, 1.1f) { c, p, r -> c.drawOval(-r * 0.55f, -r, r * 0.55f, r, p) }
        add("Squircle") { c, p, r -> val h = Path(); for (i in 0..48) { val a = TAU * i / 48; val cs = cos(a); val sn = sin(a); val x = r * kotlin.math.sign(cs) * Math.pow(abs(cs).toDouble(), 0.5).toFloat(); val y = r * kotlin.math.sign(sn) * Math.pow(abs(sn).toDouble(), 0.5).toFloat(); if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; h.close(); c.drawPath(h, p) }
        add("Parallelogram", 1.1f, 0.65f) { c, p, r -> val h = Path(); h.moveTo(-r * 0.6f, -r * 0.55f); h.lineTo(r, -r * 0.55f); h.lineTo(r * 0.6f, r * 0.55f); h.lineTo(-r, r * 0.55f); h.close(); c.drawPath(h, p) }

        cat = "Stars & gears"
        add("Star 4") { c, p, r -> c.drawPath(starPath(4, r, r * 0.3f), p) }
        add("Star 6") { c, p, r -> c.drawPath(starPath(6, r, r * 0.5f), p) }
        add("Star 8") { c, p, r -> c.drawPath(starPath(8, r, r * 0.55f), p) }
        add("Star 12") { c, p, r -> c.drawPath(starPath(12, r, r * 0.7f), p) }
        add("Fat star") { c, p, r -> c.drawPath(starPath(5, r, r * 0.62f), p) }
        add("Thin star") { c, p, r -> c.drawPath(starPath(5, r, r * 0.25f), p) }
        add("Burst") { c, p, r -> c.drawPath(starPath(16, r, r * 0.55f), p) }
        add("Badge") { c, p, r -> c.drawPath(starPath(20, r, r * 0.88f), p) }
        add("Gear 8") { c, p, r -> gear(c, p, r, 8, 0.78f) }
        add("Gear 12") { c, p, r -> gear(c, p, r, 12, 0.82f) }
        add("Cog ring") { c, p, r -> gear(c, p, r, 10, 0.8f, hole = 0.45f) }
        add("Asterisk") { c, p, r -> stroke(p, r * 0.24f); for (i in 0 until 3) { val a = Math.PI * i / 3 - Math.PI / 2; c.drawLine((-cos(a) * r).toFloat(), (-sin(a) * r).toFloat(), (cos(a) * r).toFloat(), (sin(a) * r).toFloat(), p) } }
        add("Crystal") { c, p, r -> stroke(p, r * 0.13f); for (i in 0 until 6) { c.save(); c.rotate(60f * i); c.drawLine(0f, 0f, r, 0f, p); c.drawLine(r * 0.55f, 0f, r * 0.8f, -r * 0.26f, p); c.drawLine(r * 0.55f, 0f, r * 0.8f, r * 0.26f, p); c.restore() } }
        add("Star outline") { c, p, r -> stroke(p, r * 0.14f); c.drawPath(starPath(5, r * 0.95f, r * 0.42f), p) }
        add("Pinwheel") { c, p, r -> for (i in 0 until 4) { c.save(); c.rotate(90f * i); val h = Path(); h.moveTo(0f, 0f); h.lineTo(r, 0f); h.lineTo(r, -r * 0.7f); h.close(); c.drawPath(h, p); c.restore() } }
        add("Propeller") { c, p, r -> petals(c, p, 3, r, 0.42f) }
        add("Compass rose") { c, p, r -> c.drawPath(starPath(4, r, r * 0.22f), p); c.save(); c.rotate(45f); c.drawPath(starPath(4, r * 0.62f, r * 0.15f), p); c.restore() }
        add("Shuriken") { c, p, r -> for (i in 0 until 4) { c.save(); c.rotate(90f * i); val h = Path(); h.moveTo(0f, 0f); h.quadTo(r * 0.5f, -r * 0.05f, r, -r * 0.1f); h.quadTo(r * 0.55f, r * 0.35f, 0f, 0f); c.drawPath(h, p); c.restore() } ; fill(p); c.drawCircle(0f, 0f, r * 0.12f, p) }

        cat = "Nature"
        add("Leaf") { c, p, r -> c.save(); c.rotate(-45f); val h = Path(); h.moveTo(-r, 0f); h.cubicTo(-r * 0.4f, -r * 0.9f, r * 0.5f, -r * 0.8f, r, 0f); h.cubicTo(r * 0.5f, r * 0.8f, -r * 0.4f, r * 0.9f, -r, 0f); c.drawPath(h, p); c.restore() }
        add("Petal", 0.7f, 1.1f) { c, p, r -> c.save(); c.rotate(-90f); petals(c, p, 1, r * 1.1f, 0.6f, 0f); c.restore() }
        add("Flower 5") { c, p, r -> petals(c, p, 5, r, 0.45f) }
        add("Flower 6") { c, p, r -> petals(c, p, 6, r, 0.38f) }
        add("Daisy") { c, p, r -> petals(c, p, 12, r, 0.2f); }
        add("Clover") { c, p, r -> for (i in 0 until 3) { c.save(); c.rotate(120f * i - 90f); fill(p); val h = heartPath(r * 0.5f); c.translate(0f, -r * 0.45f); c.rotate(180f); c.drawPath(h, p); c.restore() } }
        add("Four-leaf") { c, p, r -> for (i in 0 until 4) { c.save(); c.rotate(90f * i); c.translate(0f, -r * 0.5f); c.rotate(180f); c.drawPath(heartPath(r * 0.5f), p); c.restore() } }
        add("Feather", 0.7f, 1.2f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.15f); h.cubicTo(r * 0.9f, -r * 0.5f, r * 0.7f, r * 0.5f, 0f, r * 1.1f); h.cubicTo(-r * 0.7f, r * 0.5f, -r * 0.9f, -r * 0.5f, 0f, -r * 1.15f); h.close(); c.drawPath(h, p); p.color = 0; p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR); stroke(p, r * 0.07f); c.drawLine(0f, -r * 1.0f, 0f, r * 1.1f, p); p.xfermode = null; p.color = -1 }
        add("Fat drop", 0.9f, 1.2f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.2f); h.cubicTo(r * 0.3f, -r * 0.5f, r * 1.0f, -r * 0.1f, r * 0.8f, r * 0.45f); h.cubicTo(r * 0.65f, r * 1.0f, -r * 0.65f, r * 1.0f, -r * 0.8f, r * 0.45f); h.cubicTo(-r * 1.0f, -r * 0.1f, -r * 0.3f, -r * 0.5f, 0f, -r * 1.2f); h.close(); c.drawPath(h, p) }
        add("Bubble") { c, p, r -> stroke(p, r * 0.1f); c.drawCircle(0f, 0f, r * 0.92f, p); dot(c, p, -r * 0.35f, -r * 0.4f, r * 0.3f, 0.9f, 0.3f); dot(c, p, 0f, 0f, r * 0.9f, 0.18f) }
        add("Cloud", 1.2f, 0.8f) { c, p, r -> fill(p); c.drawCircle(-r * 0.5f, r * 0.15f, r * 0.45f, p); c.drawCircle(-r * 0.05f, -r * 0.2f, r * 0.55f, p); c.drawCircle(r * 0.5f, r * 0.1f, r * 0.45f, p); c.drawRoundRect(-r * 0.95f, r * 0.1f, r * 0.95f, r * 0.6f, r * 0.25f, r * 0.25f, p) }
        add("Sun") { c, p, r -> fill(p); c.drawCircle(0f, 0f, r * 0.45f, p); stroke(p, r * 0.14f); for (i in 0 until 8) { c.save(); c.rotate(45f * i); c.drawLine(r * 0.65f, 0f, r * 0.95f, 0f, p); c.restore() } }
        add("Crescent") { c, p, r -> val a = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }; val b = Path().apply { addCircle(r * 0.45f, -r * 0.1f, r * 0.82f, Path.Direction.CW) }; a.op(b, Path.Op.DIFFERENCE); c.drawPath(a, p) }
        add("Lightning bolt", 0.8f, 1.15f) { c, p, r -> val h = Path(); h.moveTo(r * 0.25f, -r * 1.1f); h.lineTo(-r * 0.6f, r * 0.15f); h.lineTo(-r * 0.05f, r * 0.15f); h.lineTo(-r * 0.3f, r * 1.1f); h.lineTo(r * 0.6f, -r * 0.2f); h.lineTo(r * 0.05f, -r * 0.2f); h.close(); c.drawPath(h, p) }
        add("Wave", 1.2f, 0.5f) { c, p, r -> stroke(p, r * 0.2f); val h = Path(); for (i in 0..40) { val x = -r * 1.05f + 2.1f * r * i / 40; val y = sin(i / 40f * TAU * 1.5f) * r * 0.28f; if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; c.drawPath(h, p) }
        add("Zigzag", 1.2f, 0.6f) { c, p, r -> stroke(p, r * 0.2f); val h = Path(); h.moveTo(-r * 1.0f, r * 0.3f); for (i in 1..5) h.lineTo(-r + i * r * 0.4f, if (i % 2 == 1) -r * 0.3f else r * 0.3f); c.drawPath(h, p) }
        add("Butterfly", 1.2f, 0.9f) { c, p, r -> for (s in intArrayOf(-1, 1)) { c.save(); c.scale(s.toFloat(), 1f); c.drawOval(r * 0.05f, -r * 0.85f, r * 1.1f, r * 0.05f, p); c.drawOval(r * 0.05f, -r * 0.05f, r * 0.85f, r * 0.75f, p); c.restore() }; c.drawRoundRect(-r * 0.07f, -r * 0.6f, r * 0.07f, r * 0.7f, r * 0.07f, r * 0.07f, p) }
        add("Bat", 1.3f, 0.7f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 0.25f); h.lineTo(r * 0.12f, -r * 0.5f); h.lineTo(r * 0.22f, -r * 0.25f); h.quadTo(r * 0.7f, -r * 0.55f, r * 1.25f, -r * 0.1f); h.quadTo(r * 1.0f, r * 0.1f, r * 0.85f, r * 0.4f); h.quadTo(r * 0.6f, r * 0.15f, r * 0.4f, r * 0.45f); h.quadTo(r * 0.2f, r * 0.2f, 0f, r * 0.55f); h.quadTo(-r * 0.2f, r * 0.2f, -r * 0.4f, r * 0.45f); h.quadTo(-r * 0.6f, r * 0.15f, -r * 0.85f, r * 0.4f); h.quadTo(-r * 1.0f, r * 0.1f, -r * 1.25f, -r * 0.1f); h.quadTo(-r * 0.7f, -r * 0.55f, -r * 0.22f, -r * 0.25f); h.lineTo(-r * 0.12f, -r * 0.5f); h.close(); c.drawPath(h, p) }
        add("Fish", 1.2f, 0.7f) { c, p, r -> c.drawOval(-r * 0.9f, -r * 0.5f, r * 0.75f, r * 0.5f, p); val h = Path(); h.moveTo(r * 0.5f, 0f); h.lineTo(r * 1.15f, -r * 0.5f); h.lineTo(r * 1.15f, r * 0.5f); h.close(); c.drawPath(h, p) }
        add("Bird", 1.2f, 0.6f) { c, p, r -> stroke(p, r * 0.2f); val h = Path(); h.moveTo(-r, -r * 0.1f); h.quadTo(-r * 0.5f, -r * 0.6f, 0f, r * 0.2f); h.quadTo(r * 0.5f, -r * 0.6f, r, -r * 0.1f); c.drawPath(h, p) }
        add("Spiral") { c, p, r -> stroke(p, r * 0.13f); val h = Path(); for (i in 0..80) { val t = i / 80f; val a = t * TAU * 2.5f; val rr = r * 0.95f * t; val x = cos(a) * rr; val y = sin(a) * rr; if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; c.drawPath(h, p) }
        add("Swirl") { c, p, r -> stroke(p, r * 0.16f); for (k in 0 until 2) { c.save(); c.rotate(180f * k); val h = Path(); for (i in 0..50) { val t = i / 50f; val a = t * TAU * 0.9f; val rr = r * 0.95f * t; val x = cos(a) * rr; val y = sin(a) * rr; if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; c.drawPath(h, p); c.restore() } }
        add("Seed", 0.7f, 1.1f) { c, p, r -> c.save(); c.rotate(20f); c.drawOval(-r * 0.55f, -r, r * 0.55f, r, p); c.restore() }
        add("Mountains", 1.2f, 0.8f) { c, p, r -> val h = Path(); h.moveTo(-r * 1.1f, r * 0.7f); h.lineTo(-r * 0.4f, -r * 0.5f); h.lineTo(0f, r * 0.1f); h.lineTo(r * 0.4f, -r * 0.8f); h.lineTo(r * 1.1f, r * 0.7f); h.close(); c.drawPath(h, p) }
        add("Paw") { c, p, r -> c.drawOval(-r * 0.5f, 0f, r * 0.5f, r * 0.85f, p); for ((x, y) in listOf(-0.75f to -0.15f, -0.28f to -0.62f, 0.28f to -0.62f, 0.75f to -0.15f)) c.drawOval(r * (x - 0.19f), r * (y - 0.24f), r * (x + 0.19f), r * (y + 0.24f), p) }

        cat = "Symbols"
        add("Heart ring") { c, p, r -> stroke(p, r * 0.2f); c.drawPath(heartPath(r * 0.85f), p) }
        add("Double heart", 1.4f, 1.1f) { c, p, r -> c.save(); c.translate(-r * 0.4f, 0f); c.drawPath(heartPath(r * 0.7f), p); c.restore(); c.save(); c.translate(r * 0.45f, r * 0.15f); c.drawPath(heartPath(r * 0.7f), p); c.restore() }
        add("Music note", 0.9f, 1.2f) { c, p, r -> c.drawOval(-r * 0.75f, r * 0.4f, -r * 0.05f, r * 0.95f, p); c.drawRect(-r * 0.12f, -r * 1.0f, r * 0.0f, r * 0.7f, p); val h = Path(); h.moveTo(-r * 0.1f, -r * 1.0f); h.quadTo(r * 0.5f, -r * 0.7f, r * 0.6f, -r * 0.1f); h.quadTo(r * 0.35f, -r * 0.5f, -r * 0.1f, -r * 0.55f); h.close(); c.drawPath(h, p) }
        add("Crown", 1.1f, 0.8f) { c, p, r -> val h = Path(); h.moveTo(-r, r * 0.6f); h.lineTo(-r, -r * 0.5f); h.lineTo(-r * 0.5f, r * 0.05f); h.lineTo(0f, -r * 0.7f); h.lineTo(r * 0.5f, r * 0.05f); h.lineTo(r, -r * 0.5f); h.lineTo(r, r * 0.6f); h.close(); c.drawPath(h, p) }
        add("Gem") { c, p, r -> stroke(p, r * 0.12f, false); val h = Path(); h.moveTo(-r * 0.55f, -r * 0.7f); h.lineTo(r * 0.55f, -r * 0.7f); h.lineTo(r, -r * 0.15f); h.lineTo(0f, r * 0.95f); h.lineTo(-r, -r * 0.15f); h.close(); c.drawPath(h, p); c.drawLine(-r, -r * 0.15f, r, -r * 0.15f, p); c.drawLine(-r * 0.3f, -r * 0.15f, 0f, r * 0.95f, p); c.drawLine(r * 0.3f, -r * 0.15f, 0f, r * 0.95f, p) }
        add("Coin") { c, p, r -> fill(p); c.drawCircle(0f, 0f, r * 0.95f, p); p.color = 0; p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR); stroke(p, r * 0.09f); c.drawCircle(0f, 0f, r * 0.7f, p); p.xfermode = null; p.color = -1 }
        add("Ghost", 0.9f, 1.1f) { c, p, r -> val h = Path(); h.moveTo(-r * 0.8f, r * 0.9f); h.lineTo(-r * 0.8f, -r * 0.1f); h.arcTo(RectF(-r * 0.8f, -r * 1.0f, r * 0.8f, r * 0.6f), 180f, 180f); h.lineTo(r * 0.8f, r * 0.9f); h.lineTo(r * 0.4f, r * 0.6f); h.lineTo(0f, r * 0.9f); h.lineTo(-r * 0.4f, r * 0.6f); h.close(); c.drawPath(h, p) }
        add("Spade", 0.9f, 1.1f) { c, p, r -> c.save(); c.rotate(180f); c.translate(0f, -r * 0.1f); c.drawPath(heartPath(r * 0.85f), p); c.restore(); val h = Path(); h.moveTo(0f, r * 0.2f); h.lineTo(r * 0.3f, r * 1.0f); h.lineTo(-r * 0.3f, r * 1.0f); h.close(); c.drawPath(h, p) }
        add("Club", 1.0f, 1.1f) { c, p, r -> c.drawCircle(0f, -r * 0.5f, r * 0.42f, p); c.drawCircle(-r * 0.5f, r * 0.2f, r * 0.42f, p); c.drawCircle(r * 0.5f, r * 0.2f, r * 0.42f, p); val h = Path(); h.moveTo(0f, 0f); h.lineTo(r * 0.3f, r * 1.0f); h.lineTo(-r * 0.3f, r * 1.0f); h.close(); c.drawPath(h, p) }
        add("Diamond suit", 0.8f, 1.15f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.1f); h.lineTo(r * 0.75f, 0f); h.lineTo(0f, r * 1.1f); h.lineTo(-r * 0.75f, 0f); h.close(); c.drawPath(h, p) }
        add("Check mark") { c, p, r -> stroke(p, r * 0.3f); val h = Path(); h.moveTo(-r * 0.75f, 0f); h.lineTo(-r * 0.25f, r * 0.55f); h.lineTo(r * 0.8f, -r * 0.6f); c.drawPath(h, p) }
        add("Eye", 1.2f, 0.7f) { c, p, r -> c.drawPath(lens(r * 1.1f, r * 1.0f), p); p.color = 0; p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR); c.drawCircle(0f, 0f, r * 0.32f, p); p.xfermode = null; p.color = -1 }
        add("Bow", 1.2f, 0.7f) { c, p, r -> for (s in intArrayOf(-1, 1)) { c.save(); c.scale(s.toFloat(), 1f); val h = Path(); h.moveTo(0f, 0f); h.lineTo(r * 1.1f, -r * 0.6f); h.lineTo(r * 1.1f, r * 0.6f); h.close(); c.drawPath(h, p); c.restore() }; c.drawCircle(0f, 0f, r * 0.22f, p) }
        add("Candy", 1.3f, 0.7f) { c, p, r -> c.drawOval(-r * 0.65f, -r * 0.5f, r * 0.65f, r * 0.5f, p); for (s in intArrayOf(-1, 1)) { c.save(); c.scale(s.toFloat(), 1f); val h = Path(); h.moveTo(r * 0.6f, 0f); h.lineTo(r * 1.25f, -r * 0.55f); h.lineTo(r * 1.25f, r * 0.55f); h.close(); c.drawPath(h, p); c.restore() } }
        add("Crosshair") { c, p, r -> stroke(p, r * 0.1f); c.drawCircle(0f, 0f, r * 0.55f, p); c.drawLine(-r, 0f, -r * 0.3f, 0f, p); c.drawLine(r * 0.3f, 0f, r, 0f, p); c.drawLine(0f, -r, 0f, -r * 0.3f, p); c.drawLine(0f, r * 0.3f, 0f, r, p) }
        add("Infinity", 1.2f, 0.6f) { c, p, r -> stroke(p, r * 0.2f); val h = Path(); for (i in 0..60) { val a = TAU * i / 60; val x = cos(a) * r * 1.05f / (1f + sin(a) * sin(a)); val y = sin(a) * cos(a) * r * 1.1f / (1f + sin(a) * sin(a)); if (i == 0) h.moveTo(x, y) else h.lineTo(x, y) }; c.drawPath(h, p) }
        add("Hourglass", 0.8f, 1.1f) { c, p, r -> val h = Path(); h.moveTo(-r * 0.6f, -r); h.lineTo(r * 0.6f, -r); h.lineTo(r * 0.06f, 0f); h.lineTo(r * 0.6f, r); h.lineTo(-r * 0.6f, r); h.lineTo(-r * 0.06f, 0f); h.close(); c.drawPath(h, p) }
        add("Cursor", 0.8f, 1.1f) { c, p, r -> val h = Path(); h.moveTo(-r * 0.6f, -r); h.lineTo(-r * 0.6f, r * 0.75f); h.lineTo(-r * 0.2f, r * 0.4f); h.lineTo(r * 0.1f, r * 1.0f); h.lineTo(r * 0.35f, r * 0.9f); h.lineTo(r * 0.05f, r * 0.3f); h.lineTo(r * 0.6f, r * 0.3f); h.close(); c.drawPath(h, p) }

        cat = "Glows & light"
        add("Soft glow") { c, p, r -> p.shader = RadialGradient(0f, 0f, r, intArrayOf(w(1f), w(0.55f), w(0.18f), w(0f)), floatArrayOf(0f, 0.3f, 0.65f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, r, p) }
        add("Hot core") { c, p, r -> dot(c, p, 0f, 0f, r, 0.35f); dot(c, p, 0f, 0f, r * 0.3f, 1f, 0.5f) }
        add("Bokeh disc") { c, p, r -> p.shader = RadialGradient(0f, 0f, r, intArrayOf(w(0.35f), w(0.35f), w(0.85f), w(0f)), floatArrayOf(0f, 0.78f, 0.93f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, r, p) }
        add("Bokeh hex") { c, p, r -> stroke(p, r * 0.12f); poly(c, p.also { it.alpha = 255 }, 6, r * 0.88f, 0f); fill(p); p.alpha = 90; poly(c, p, 6, r * 0.85f, 0f); p.alpha = 255 }
        add("Lens flare", 1.6f, 1.1f) { c, p, r -> dot(c, p, 0f, 0f, r * 0.6f, 1f, 0.2f); stroke(p, r * 0.05f); p.alpha = 160; c.drawCircle(0f, 0f, r * 0.9f, p); p.alpha = 255; dot(c, p, 0f, 0f, r * 1.0f, 0.2f); fill(p); val h = lens(r * 1.6f, r * 0.12f); fade(c, p, h, -r * 1.6f, 0f, r * 1.6f, 0f, 0.1f, 0.1f); p.shader = LinearGradient(-r * 1.6f, 0f, r * 1.6f, 0f, intArrayOf(w(0f), w(0.9f), w(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(h, p) }
        add("Anamorphic streak", 2f, 0.4f) { c, p, r -> val h = lens(r * 2f, r * 0.35f); p.shader = LinearGradient(-r * 2f, 0f, r * 2f, 0f, intArrayOf(w(0f), w(0.9f), w(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(h, p) }
        add("Light beam", 0.5f, 1.3f) { c, p, r -> val h = lens(r * 1.3f, r * 0.45f); c.save(); c.rotate(90f); p.shader = LinearGradient(-r * 1.3f, 0f, r * 1.3f, 0f, intArrayOf(w(0f), w(0.8f), w(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(h, p); c.restore() }
        add("Flare rays", 1.2f, 1.2f) { c, p, r -> for (i in 0 until 6) { c.save(); c.rotate(30f * i); val h = lens(r * 1.15f, r * 0.12f); p.shader = LinearGradient(-r * 1.15f, 0f, r * 1.15f, 0f, intArrayOf(w(0f), w(0.8f), w(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(h, p); c.restore() }; dot(c, p, 0f, 0f, r * 0.5f, 0.9f) }
        add("Twinkle", 1.2f, 1.2f) { c, p, r -> for (i in 0 until 2) { c.save(); c.rotate(90f * i); val h = lens(r * 1.2f, r * 0.1f); p.shader = LinearGradient(-r * 1.2f, 0f, r * 1.2f, 0f, intArrayOf(w(0f), w(1f), w(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(h, p); c.restore() }; dot(c, p, 0f, 0f, r * 0.5f, 0.8f) }
        add("Halo ring") { c, p, r -> p.shader = RadialGradient(0f, 0f, r, intArrayOf(w(0f), w(0f), w(0.9f), w(0f)), floatArrayOf(0f, 0.55f, 0.78f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, r, p) }
        add("Double halo") { c, p, r -> p.shader = RadialGradient(0f, 0f, r, intArrayOf(w(0f), w(0f), w(0.9f), w(0f), w(0.7f), w(0f)), floatArrayOf(0f, 0.35f, 0.5f, 0.62f, 0.85f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, r, p) }
        add("Energy orb") { c, p, r -> dot(c, p, 0f, 0f, r, 0.3f); p.shader = RadialGradient(0f, 0f, r * 0.7f, intArrayOf(w(0.9f), w(0.5f), w(1f), w(0f)), floatArrayOf(0f, 0.6f, 0.85f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, r * 0.7f, p) }
        add("Glitter") { c, p, r -> dot(c, p, 0f, 0f, r, 0.25f); c.drawPath(starPath(4, r * 0.95f, r * 0.12f), p.also { fill(it) }) }
        add("Three sparkles", 1.2f, 1.1f) { c, p, r -> for ((x, y, s) in listOf(Triple(-0.5f, 0.35f, 0.5f), Triple(0.45f, -0.4f, 0.65f), Triple(0.5f, 0.6f, 0.3f))) { c.save(); c.translate(x * r, y * r); c.drawPath(starPath(4, r * s, r * s * 0.22f), p); c.restore() } }
        add("Starlight", 1.2f, 1.2f) { c, p, r -> for (i in 0 until 8) { c.save(); c.rotate(45f * i); val h = lens(r * 1.2f, r * (if (i % 2 == 0) 0.14f else 0.07f)); p.shader = LinearGradient(0f, 0f, r * 1.2f, 0f, w(0.9f), w(0f), Shader.TileMode.CLAMP); c.drawPath(h, p); c.restore() }; dot(c, p, 0f, 0f, r * 0.35f, 1f) }

        cat = "Smoke & fire"
        add("Smoke wisp", 1.3f, 0.9f) { c, p, r -> for (i in 0 until 9) { val t = i / 8f; dot(c, p, -r * 0.9f + t * r * 1.8f, sin(t * 4.5f) * r * 0.3f, r * (0.25f + 0.25f * t), 0.45f * (1f - t * 0.5f)) } }
        add("Smoke cloud") { c, p, r -> cluster(c, p, r, 5, 9, 0.55f, 0.28f, 0.5f, 0.5f, true) }
        add("Steam", 0.9f, 1.3f) { c, p, r -> for (i in 0 until 8) { val t = i / 7f; dot(c, p, sin(t * 5f) * r * 0.35f, r * 1.0f - t * r * 2f, r * (0.25f + 0.3f * t), 0.5f * (1f - t * 0.6f)) } }
        add("Plasma blob") { c, p, r -> dot(c, p, 0f, 0f, r, 0.3f); cluster(c, p, r, 11, 7, 0.4f, 0.25f, 0.45f, 0.7f, true); dot(c, p, 0f, 0f, r * 0.3f, 1f) }
        add("Fire puff", 1.0f, 1.2f) { c, p, r -> cluster(c, p, r, 21, 8, 0.5f, 0.3f, 0.5f, 0.6f, true); dot(c, p, 0f, r * 0.2f, r * 0.45f, 1f, 0.3f) }
        add("Candle flame", 0.7f, 1.3f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.25f); h.cubicTo(r * 0.2f, -r * 0.7f, r * 0.65f, -r * 0.1f, r * 0.55f, r * 0.45f); h.cubicTo(r * 0.45f, r * 0.95f, -r * 0.45f, r * 0.95f, -r * 0.55f, r * 0.45f); h.cubicTo(-r * 0.65f, -r * 0.1f, -r * 0.2f, -r * 0.7f, 0f, -r * 1.25f); h.close(); fade(c, p, h, 0f, -r * 1.25f, 0f, r * 0.95f, 0.65f, 1f) }
        add("Fire tongues", 1.1f, 1.3f) { c, p, r -> for ((x, s) in listOf(-0.5f to 0.7f, 0f to 1f, 0.5f to 0.75f)) { c.save(); c.translate(x * r, r * 0.6f); val h = Path(); h.moveTo(0f, -r * 1.7f * s); h.cubicTo(r * 0.15f, -r * 0.9f * s, r * 0.5f, -r * 0.3f, r * 0.4f, 0f); h.lineTo(-r * 0.4f, 0f); h.cubicTo(-r * 0.5f, -r * 0.3f, -r * 0.15f, -r * 0.9f * s, 0f, -r * 1.7f * s); fade(c, p, h, 0f, -r * 1.7f * s, 0f, 0f, 0.5f, 1f); c.restore() } }
        add("Spark", 1.6f, 0.4f) { c, p, r -> val h = Path(); h.moveTo(-r * 1.6f, 0f); h.lineTo(r * 0.5f, -r * 0.18f); h.lineTo(r * 0.5f, r * 0.18f); h.close(); fade(c, p, h, -r * 1.6f, 0f, r * 0.5f, 0f, 0f, 0.9f); dot(c, p, r * 0.5f, 0f, r * 0.4f, 1f, 0.3f) }
        add("Comet", 2f, 0.7f) { c, p, r -> val h = Path(); h.moveTo(-r * 2f, 0f); h.lineTo(r * 0.7f, -r * 0.45f); h.lineTo(r * 0.7f, r * 0.45f); h.close(); fade(c, p, h, -r * 2f, 0f, r * 0.7f, 0f, 0f, 0.8f); dot(c, p, r * 0.7f, 0f, r * 0.55f, 1f, 0.45f) }
        add("Meteor", 2f, 0.3f) { c, p, r -> val h = Path(); h.moveTo(-r * 2f, 0f); h.lineTo(r, -r * 0.1f); h.lineTo(r * 1.1f, 0f); h.lineTo(r, r * 0.1f); h.close(); fade(c, p, h, -r * 2f, 0f, r * 1.1f, 0f, 0f, 1f) }
        add("Rain streak", 0.2f, 1.4f) { c, p, r -> val h = Path(); h.moveTo(0f, -r * 1.4f); h.lineTo(r * 0.08f, r * 1.4f); h.lineTo(-r * 0.08f, r * 1.4f); h.close(); fade(c, p, h, 0f, -r * 1.4f, 0f, r * 1.4f, 0f, 0.9f) }
        add("Snow soft") { c, p, r -> dot(c, p, 0f, 0f, r, 0.35f); dot(c, p, 0f, 0f, r * 0.55f, 1f, 0.5f) }

        cat = "Dust & paint"
        add("Dust specks") { c, p, r -> cluster(c, p, r, 31, 14, 0.9f, 0.04f, 0.12f, 1f, false) }
        add("Dust cloud") { c, p, r -> cluster(c, p, r, 41, 6, 0.5f, 0.3f, 0.45f, 0.35f, true); cluster(c, p, r, 51, 12, 0.9f, 0.04f, 0.1f, 1f, false) }
        add("Grain") { c, p, r -> dot(c, p, 0f, 0f, r, 0.35f, 0.2f); cluster(c, p, r, 61, 22, 0.8f, 0.03f, 0.07f, 1f, false) }
        add("Ink splat") { c, p, r -> fill(p); c.drawCircle(0f, 0f, r * 0.5f, p); for (i in 0 until 9) { val a = TAU * i / 9 + hash(i) * 0.5f; val d = r * (0.55f + hash(i + 9) * 0.3f); c.drawCircle(cos(a) * d, sin(a) * d, r * (0.12f + hash(i + 5) * 0.14f), p); stroke(p, r * 0.12f); c.drawLine(cos(a) * r * 0.3f, sin(a) * r * 0.3f, cos(a) * d, sin(a) * d, p); fill(p) } }
        add("Splatter") { c, p, r -> fill(p); c.drawCircle(0f, 0f, r * 0.38f, p); cluster(c, p, r, 71, 16, 0.95f, 0.03f, 0.12f, 1f, false) }
        add("Brush stroke", 1.3f, 0.5f) { c, p, r -> val h = Path(); h.moveTo(-r * 1.2f, r * 0.1f); h.cubicTo(-r * 0.6f, -r * 0.45f, r * 0.4f, r * 0.35f, r * 1.2f, -r * 0.1f); h.lineTo(r * 1.15f, r * 0.12f); h.cubicTo(r * 0.4f, r * 0.55f, -r * 0.6f, -r * 0.2f, -r * 1.2f, r * 0.3f); h.close(); c.drawPath(h, p) }
        add("Scratch", 1.2f, 0.5f) { c, p, r -> stroke(p, r * 0.05f); val h = Path(); bolt(h, r, -r * 1.1f, r * 0.2f, r * 1.1f, -r * 0.2f, 3, 9, 0.08f); c.drawPath(h, p) }
        add("Crack", 1.2f, 1.2f) { c, p, r -> stroke(p, r * 0.07f); for (i in 0 until 5) { val a = TAU * i / 5 + 0.3f; val h = Path(); bolt(h, r, 0f, 0f, cos(a) * r * 1.1f, sin(a) * r * 1.1f, i * 7, 7, 0.14f); c.drawPath(h, p) } }
        add("Branch lightning", 1.2f, 1.2f) { c, p, r -> stroke(p, r * 0.08f); val h = Path(); bolt(h, r, 0f, -r * 1.1f, 0f, r * 1.1f, 9, 8, 0.25f); c.drawPath(h, p); for (i in 0 until 3) { val g = Path(); val y0 = -r * 0.6f + i * r * 0.55f; bolt(g, r, hash(i) * r * 0.2f - r * 0.1f, y0, (if (i % 2 == 0) 1 else -1) * r * 0.8f, y0 + r * 0.5f, 20 + i, 4, 0.15f); c.drawPath(g, p) }; dot(c, p, 0f, 0f, r * 1.1f, 0.12f) }
        add("Electric arc", 1.3f, 0.6f) { c, p, r -> stroke(p, r * 0.07f); val h = Path(); bolt(h, r, -r * 1.2f, 0f, r * 1.2f, 0f, 14, 12, 0.3f); c.drawPath(h, p); p.alpha = 90; stroke(p, r * 0.2f); c.drawPath(h, p); p.alpha = 255 }
        add("Foam") { c, p, r -> stroke(p, r * 0.05f); for (i in 0 until 8) { val a = TAU * i / 8; val d = r * (0.2f + 0.5f * hash(i)); c.drawCircle(cos(a) * d, sin(a) * d, r * (0.15f + 0.2f * hash(i + 3)), p) } }
        add("Cell") { c, p, r -> stroke(p, r * 0.1f); c.drawCircle(0f, 0f, r * 0.92f, p); fill(p); p.alpha = 70; c.drawCircle(0f, 0f, r * 0.92f, p); p.alpha = 255; c.drawCircle(r * 0.15f, -r * 0.1f, r * 0.3f, p) }

        cat = "Pixels & patterns"
        add("Pixel heart") { c, p, r -> pixels(c, p, r, listOf(".##.##.", "#######", "#######", "#######", ".#####.", "..###..", "...#...")) }
        add("Pixel star") { c, p, r -> pixels(c, p, r, listOf("...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#.")) }
        add("Pixel cross") { c, p, r -> pixels(c, p, r, listOf("..###..", "..###..", "#######", "#######", "#######", "..###..", "..###..")) }
        add("Pixel ring") { c, p, r -> pixels(c, p, r, listOf("..###..", ".#...#.", "#.....#", "#.....#", "#.....#", ".#...#.", "..###..")) }
        add("Dot grid") { c, p, r -> fill(p); for (y in -1..1) for (x in -1..1) c.drawCircle(x * r * 0.62f, y * r * 0.62f, r * 0.2f, p) }
        add("Dot ring") { c, p, r -> fill(p); for (i in 0 until 10) { val a = TAU * i / 10; c.drawCircle(cos(a) * r * 0.78f, sin(a) * r * 0.78f, r * 0.14f, p) } }
        add("Honeycomb", 1.3f, 1.2f) { c, p, r -> stroke(p, r * 0.07f); for ((x, y) in listOf(0f to 0f, 1.5f to 0.87f, 1.5f to -0.87f, -1.5f to 0.87f, -1.5f to -0.87f, 0f to 1.73f, 0f to -1.73f)) { c.save(); c.translate(x * r * 0.42f, y * r * 0.42f); poly(c, p, 6, r * 0.4f, 0f); c.restore() } }
        add("Ribbon S", 0.9f, 1.2f) { c, p, r -> stroke(p, r * 0.3f); val h = Path(); h.moveTo(r * 0.5f, -r * 1.0f); h.cubicTo(-r * 1.0f, -r * 0.5f, r * 1.0f, r * 0.5f, -r * 0.5f, r * 1.0f); c.drawPath(h, p) }
        add("Streamer", 1.2f, 0.8f) { c, p, r -> stroke(p, r * 0.18f); val h = Path(); h.moveTo(-r * 1.1f, r * 0.5f); h.cubicTo(-r * 0.6f, -r * 0.9f, -r * 0.1f, r * 0.9f, r * 0.3f, -r * 0.2f); h.quadTo(r * 0.55f, -r * 0.7f, r * 0.9f, -r * 0.3f); c.drawPath(h, p) }
        add("Dash pair", 1.1f, 0.4f) { c, p, r -> c.drawRoundRect(-r, -r * 0.3f, -r * 0.1f, r * 0.3f, r * 0.15f, r * 0.15f, p); c.drawRoundRect(r * 0.1f, -r * 0.3f, r, r * 0.3f, r * 0.15f, r * 0.15f, p) }
        add("Dot pair", 1.1f, 0.5f) { c, p, r -> fill(p); c.drawCircle(-r * 0.55f, 0f, r * 0.4f, p); c.drawCircle(r * 0.55f, 0f, r * 0.4f, p) }
        add("Triple line", 1.1f, 0.8f) { c, p, r -> stroke(p, r * 0.18f); for (i in -1..1) c.drawLine(-r, i * r * 0.5f, r, i * r * 0.5f, p) }
        add("Checker", 1.0f, 1.0f) { c, p, r -> fill(p); for (y in 0 until 4) for (x in 0 until 4) if ((x + y) % 2 == 0) c.drawRect(-r + x * r * 0.5f, -r + y * r * 0.5f, -r + (x + 1) * r * 0.5f, -r + (y + 1) * r * 0.5f, p) }
        add("Stripes") { c, p, r -> c.save(); c.clipPath(Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }); fill(p); for (i in -3..3) c.drawRect(-r * 1.2f, i * r * 0.32f - r * 0.1f, r * 1.2f, i * r * 0.32f + r * 0.1f, p); c.restore() }
        add("Rings of three") { c, p, r -> stroke(p, r * 0.1f); c.drawCircle(-r * 0.35f, r * 0.2f, r * 0.5f, p); c.drawCircle(r * 0.35f, r * 0.2f, r * 0.5f, p); c.drawCircle(0f, -r * 0.4f, r * 0.5f, p) }
        add("Triangle fan") { c, p, r -> for (i in 0 until 6) { c.save(); c.rotate(60f * i); val h = Path(); h.moveTo(0f, 0f); h.lineTo(r, -r * 0.2f); h.lineTo(r, r * 0.2f); h.close(); p.alpha = if (i % 2 == 0) 255 else 140; c.drawPath(h, p); c.restore() }; p.alpha = 255 }

        return out + moreParticleShapes() + roundParticleShapes() + geometricParticleShapes() + softParticleShapes() + circleParticleShapes() +
            moreParticleShapes1() + moreParticleShapes2() + moreParticleShapes3() + moreParticleShapes4() + moreParticleShapes5()
    }

    private fun gear(c: Canvas, p: Paint, r: Float, teeth: Int, body: Float, hole: Float = 0.28f) {
        val path = Path()
        val n = teeth * 4
        for (i in 0 until n) {
            val a = TAU * i / n
            val tooth = (i % 4) in 1..2
            val rr = if (tooth) r else r * body
            val x = cos(a) * rr; val y = sin(a) * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        path.addCircle(0f, 0f, r * hole, Path.Direction.CCW)
        path.fillType = Path.FillType.EVEN_ODD
        c.drawPath(path, p)
    }
}
