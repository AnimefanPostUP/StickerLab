package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A little drawing of what node [id] does, behind its tile in the add menu (textures show their own picture): simple shapes in thin lines
 * and colors. Drawn in a field 60 high fitted to the tile, as wide as that is; [c] is its color, with how strong the whole drawing is.
 */
internal fun DrawScope.nodeArt(id: String, c: Color) {
    val k = size.height / 60f
    // (one layer: where its parts lie over each other it isn't stronger)
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = c.alpha })
    scale(k, k, Offset.Zero) {
        val wide = size.width / k
        val art = Art(this, c.copy(alpha = 1f), wide)
        // the drawings as wide as the tile place themselves; the others are 100 wide, a little right of the name
        if (!art.long(id)) translate(wide * 0.55f - 50f, 0f) { Art(this, c.copy(alpha = 1f), wide).draw(id) }
    }
    drawContext.canvas.restore()
}

/** [wide]: the field's width, for the drawings that use all of it. */
private class Art(val d: DrawScope, val c: Color, val wide: Float) {
    private val line = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val thin = Stroke(1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val red = Color(0xFFF0565B); private val green = Color(0xFF3DBB6A); private val blue = Color(0xFF4F8CFF); private val yellow = Color(0xFFFFC53D)
    private val orange = Color(0xFFFF8A3D); private val pink = Color(0xFFFF5C9A); private val cyan = Color(0xFF3CC8E8); private val violet = Color(0xFF9A7BFF)

    private fun a(f: Float) = c.copy(alpha = f)
    private fun Color.at(f: Float) = copy(alpha = f)
    private fun o(x: Float, y: Float) = Offset(x, y)
    private fun l(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = 1.7f, col: Color = c) = d.drawLine(col, o(x0, y0), o(x1, y1), w, StrokeCap.Round)
    private fun dash(x0: Float, y0: Float, x1: Float, y1: Float, col: Color = a(0.7f)) =
        d.drawLine(col, o(x0, y0), o(x1, y1), 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2.5f)))
    private fun dot(x: Float, y: Float, r: Float = 3f, col: Color = c) = d.drawCircle(col, r, o(x, y))
    private fun ring(x: Float, y: Float, r: Float, col: Color = c, s: Stroke = line) = d.drawCircle(col, r, o(x, y), style = s)
    /** A filled circle with its edge. */
    private fun ball(x: Float, y: Float, r: Float, col: Color) { dot(x, y, r, col.at(0.35f)); ring(x, y, r, col) }
    /** Light around ([x], [y]), fading. */
    private fun glow(x: Float, y: Float, r: Float, col: Color, f: Float = 0.8f) =
        d.drawCircle(Brush.radialGradient(listOf(col.at(f), col.at(0f)), o(x, y), r), r, o(x, y))
    private fun box(x: Float, y: Float, w: Float, h: Float, col: Color = c) = d.drawRect(col, o(x, y), Size(w, h))
    /** A rounded card in [col]. */
    private fun card(x: Float, y: Float, w: Float, h: Float, col: Color = c, fill: Float = 0.25f, r: Float = 3f) {
        if (fill > 0f) d.drawRoundRect(col.at(fill), o(x, y), Size(w, h), CornerRadius(r)); d.drawRoundRect(col, o(x, y), Size(w, h), CornerRadius(r), style = line)
    }
    private fun shape(vararg p: Float, close: Boolean) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); if (close) close() }
    private fun path(vararg p: Float, close: Boolean = false, fill: Boolean = false, col: Color = c) =
        if (fill) d.drawPath(shape(*p, close = close), col) else d.drawPath(shape(*p, close = close), col, style = line)
    /** A filled shape with its edge. */
    private fun solid(col: Color, vararg p: Float, fill: Float = 0.35f) { path(*p, close = true, fill = true, col = col.at(fill)); path(*p, close = true, col = col) }
    private fun curve(n: Int, at: (Float) -> Offset) = Path().apply { for (i in 0..n) at(i / n.toFloat()).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    /** A curve over the field of [axes], [f] from 0 to 1. */
    private fun plot(col: Color = c, x0: Float = 20f, x1: Float = 80f, s: Stroke = line, f: (Float) -> Float) =
        d.drawPath(curve(48) { t -> o(x0 + (x1 - x0) * t, 51f - 41f * f(t).coerceIn(0f, 1f)) }, col, style = s)
    private fun axes() { l(20f, 51f, 82f, 51f, 1.2f, a(0.8f)); l(20f, 51f, 20f, 7f, 1.2f, a(0.8f)); for (i in 1..3) { l(20f + i * 15f, 10f, 20f + i * 15f, 51f, 0.7f, a(0.35f)); l(20f, 51f - i * 10.25f, 80f, 51f - i * 10.25f, 0.7f, a(0.35f)) } }
    private fun arrow(x0: Float, y0: Float, x1: Float, y1: Float, col: Color = c, w: Float = 1.7f) {
        val a = atan2(y1 - y0, x1 - x0); fun head(r: Float, s: Float) = o(x1 - r * cos(a) + s * sin(a), y1 - r * sin(a) - s * cos(a))
        val b = head(4f, 0f); l(x0, y0, b.x, b.y, w, col)
        val p = head(6f, 3f); val q = head(6f, -3f); path(x1, y1, p.x, p.y, q.x, q.y, close = true, fill = true, col = col)
    }
    private fun starPoints(x: Float, y: Float, r: Float) = FloatArray(20) { i ->
        val a = -1.5708f + (i / 2) * 0.62832f; val q = if ((i / 2) % 2 == 0) r else r * 0.45f
        if (i % 2 == 0) x + q * cos(a) else y + q * sin(a)
    }
    private fun star(x: Float, y: Float, r: Float, col: Color = yellow, fill: Float = 0.45f) { val p = starPoints(x, y, r); path(*p, close = true, fill = true, col = col.at(fill)); path(*p, close = true, col = col) }
    private fun ramp(x: Float, y: Float, w: Float, h: Float, cols: List<Color>, r: Float = 3f) =
        d.drawRoundRect(Brush.horizontalGradient(cols, x, x + w), o(x, y), Size(w, h), CornerRadius(r))
    /** The squares that stand for "nothing here". */
    private fun checker(x: Float, y: Float, n: Int, m: Int, e: Float) { for (i in 0 until n) for (j in 0 until m) box(x + i * e, y + j * e, e, e, a(if ((i + j) % 2 == 0) 0.45f else 0.15f)) }
    /** The three lights over each other. */
    private fun rgb(x: Float, y: Float, r: Float) {
        for ((k, col) in listOf(red, green, blue).withIndex()) { val a = -1.5708f + k * 2.0944f; d.drawCircle(col.at(0.8f), r, o(x + r * 0.6f * cos(a), y + r * 0.6f * sin(a)), blendMode = BlendMode.Plus) }
    }
    /** A store: something kept under a name. */
    private fun store(x: Float, y: Float, w: Float, h: Float, col: Color) {
        val e = 9f
        d.drawRect(col.at(0.22f), o(x, y + e / 2), Size(w, h - e)); d.drawOval(col.at(0.4f), o(x, y), Size(w, e)); d.drawOval(col, o(x, y), Size(w, e), style = line)
        for (k in 1..3) d.drawArc(col, 0f, 180f, false, o(x, y + (h - e) * k / 3f), Size(w, e), style = line)
        l(x, y + e / 2, x, y + h - e / 2, col = col); l(x + w, y + e / 2, x + w, y + h - e / 2, col = col)
    }
    /** The corners of a frame. */
    private fun corners(x: Float, y: Float, w: Float, h: Float, col: Color, e: Float = 7f) {
        for ((sx, sy) in listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) {
            val cx = x + sx * w; val cy = y + sy * h; val ix = if (sx == 0) e else -e; val iy = if (sy == 0) e else -e
            path(cx + ix, cy, cx, cy, cx, cy + iy, col = col)
        }
    }
    private fun bone(x0: Float, y0: Float, x1: Float, y1: Float, col: Color) {
        val a = atan2(y1 - y0, x1 - x0); val r = 5f; val mx = x0 + (x1 - x0) * 0.25f; val my = y0 + (y1 - y0) * 0.25f
        solid(col, x0, y0, mx - r * sin(a), my + r * cos(a), x1, y1, mx + r * sin(a), my - r * cos(a)); ball(x0, y0, 3.4f, yellow); ball(x1, y1, 3.4f, yellow)
    }
    private fun particles(f: Float = 1f) {
        val cols = listOf(yellow, orange, pink, violet, cyan)
        for (i in 0 until 22) { val a = i * 2.4f; val r = 4f + i * 1.35f; dot(50f + r * cos(a) * 1.35f, 30f + r * sin(a) * 0.8f, 3.6f - i * 0.12f, cols[i / 5].at(f * (1f - i * 0.025f))) }
    }
    /** A sun, a figure or a face are drawn from these: rays around a middle. */
    private fun rays(x: Float, y: Float, r0: Float, r1: Float, n: Int, col: Color, w: Float = 1.7f) { for (i in 0 until n) { val a = i * 6.2832f / n; l(x + r0 * cos(a), y + r0 * sin(a), x + r1 * cos(a), y + r1 * sin(a), w, col) } }
    private fun wire(x0: Float, y0: Float, x1: Float, y1: Float, col: Color) = d.drawPath(Path().apply { moveTo(x0, y0); cubicTo((x0 + x1) / 2, y0, (x0 + x1) / 2, y1, x1, y1) }, col, style = line)
    /** Where things run through without a wire. */
    private fun portal(x: Float, col: Color) { d.drawOval(col.at(0.3f), o(x - 8f, 10f), Size(16f, 40f)); d.drawOval(col, o(x - 8f, 10f), Size(16f, 40f), style = line); d.drawOval(col.at(0.6f), o(x - 4.5f, 18f), Size(9f, 24f), style = thin) }

    // ---- the inputs: one simple shape each, in thin lines and its own colors


    /** The middle of a drawing: a little right of the name. */
    private val mid = wide * 0.55f
    /** From -1 to 1 over the length of a long drawing. */
    private fun x(t: Float) = mid + t * wide * 0.36f

    /** A square picture with a sky, sun and hills, as in the element's icon. */
    private fun photo(x: Float, y: Float, w: Float) {
        val q = CornerRadius(w * 0.14f)
        d.drawRoundRect(Brush.verticalGradient(listOf(blue.copy(alpha = 0.55f), cyan.copy(alpha = 0.2f)), y, y + w), o(x, y), Size(w, w), q)
        fun hill(col: Color, x0: Float, top: Float, x1: Float, ty: Float) = path(x + w * x0, y + w * 0.88f, x + w * top, y + w * ty, x + w * x1, y + w * 0.88f, close = true, fill = true, col = col)
        hill(Color(0xFF2E9A58), 0.4f, 0.66f, 0.92f, 0.52f); hill(green, 0.08f, 0.36f, 0.64f, 0.42f)
        dot(x + w * 0.71f, y + w * 0.28f, w * 0.095f, yellow)
        d.drawRoundRect(c, o(x, y), Size(w, w), q, style = line)
    }
    /** What shows of a square that lies under the next one, up and left of it: its right and bottom edge. */
    private fun under(x: Float, y: Float, w: Float, col: Color) {
        val q = w * 0.14f
        val p = Path().apply { moveTo(x + w, y + 1f); lineTo(x + w, y + w - q); quadraticTo(x + w, y + w, x + w - q, y + w); lineTo(x + 1f, y + w) }
        d.drawPath(p, col, style = line)
    }
    /** Looking into a tunnel: its edges run from the tile's corners to the middle and fade, its frames get smaller. */
    private fun tunnel() {
        val m = o(wide / 2f, 30f)
        for ((cx, cy) in listOf(0f to 0f, wide to 0f, 0f to 60f, wide to 60f)) {
            val from = o(cx, cy); val to = o(m.x + (cx - m.x) * 0.05f, m.y + (cy - m.y) * 0.05f)
            d.drawLine(Brush.linearGradient(listOf(cyan, blue, violet.copy(alpha = 0f)), from, to), from, to, 1.7f)
        }
        for ((k, col) in listOf(0.76f to cyan, 0.5f to blue, 0.3f to violet.copy(alpha = 0.8f), 0.16f to violet.copy(alpha = 0.45f)))
            d.drawRect(col, o(m.x * (1f - k), 30f * (1f - k)), Size(wide * k, 60f * k), style = Stroke(0.8f + 1.2f * k))
    }
    /** An S that gets stronger to where the cube is now. */
    private fun swing() {
        val x0 = x(-1f); val x1 = x(0.45f); val m = (x0 + x1) / 2f
        val p = Path().apply { moveTo(x0, 14f); cubicTo(x0 + (m - x0) * 1.5f, 8f, x0 + (m - x0) * 0.1f, 50f, m, 47f); cubicTo(m + (x1 - m) * 0.8f, 46f, m + (x1 - m) * 0.4f, 28f, x1, 28f) }
        for ((w, f) in listOf(9f to 0.22f, 1.8f to 1f))
            d.drawPath(p, Brush.horizontalGradient(listOf(violet.copy(alpha = 0.1f * f), pink.copy(alpha = 0.7f * f), orange.copy(alpha = f)), startX = x0, endX = x1), style = Stroke(w, cap = StrokeCap.Round))
    }
    /** A cube seen from its upper corner, [r] its edge. */
    private fun cube(x: Float, y: Float, r: Float) {
        val h = r * 0.87f; val v = r * 0.5f
        val whole = floatArrayOf(x, y - r, x + h, y - v, x + h, y + v, x, y + r, x - h, y + v, x - h, y - v)
        // (nothing of the trail shows through)
        d.drawPath(Path().apply { moveTo(whole[0], whole[1]); for (i in 2 until 12 step 2) lineTo(whole[i], whole[i + 1]); close() }, Color.Black, blendMode = BlendMode.Clear)
        fun face(col: Color, vararg p: Float) = path(*p, close = true, fill = true, col = col)
        face(yellow.copy(alpha = 0.75f), x, y - r, x + h, y - v, x, y, x - h, y - v)
        face(orange.copy(alpha = 0.75f), x - h, y - v, x, y, x, y + r, x - h, y + v)
        face(pink.copy(alpha = 0.6f), x + h, y - v, x, y, x, y + r, x + h, y + v)
        val p = Path().apply {
            moveTo(whole[0], whole[1]); for (i in 2 until 12 step 2) lineTo(whole[i], whole[i + 1]); close()
            for ((ex, ey) in listOf(x - h to y - v, x + h to y - v, x to y + r)) { moveTo(x, y); lineTo(ex, ey) }
        }
        d.drawPath(p, c, style = Stroke(1.4f, join = StrokeJoin.Round))
    }
    /** A grid with its two axes from the lower left (X red, Y green), and a point in it. */
    private fun coordinates() {
        val e = 10f; val x0 = mid - 30f; val y1 = 51f
        // each corner its own color, as the coordinates look as a picture
        for (i in 0..4) for (j in 0..3) d.drawRect(Color(i / 4f, j / 3f, 0.25f, 0.4f), o(x0 + i * e, y1 - (j + 1) * e), Size(e, e))
        for (i in 1..5) l(x0 + i * e, y1 - 4 * e, x0 + i * e, y1, 1.1f, a(0.85f))
        for (j in 1..4) l(x0, y1 - j * e, x0 + 5 * e, y1 - j * e, 1.1f, a(0.85f))
        l(x0, y1, x0 + 58f, y1, 1.9f, red); l(x0, y1, x0, 9f, 1.9f, green)
        path(x0 + 57f, y1 - 3.5f, x0 + 63f, y1, x0 + 57f, y1 + 3.5f, close = true, fill = true, col = red)
        path(x0 - 3.5f, 10f, x0, 4f, x0 + 3.5f, 10f, close = true, fill = true, col = green)
        dot(x0 + 3 * e, y1 - 2 * e, 3f, Color.White); ring(x0 + 3 * e, y1 - 2 * e, 3f, c, Stroke(1.2f))
    }
    /** A small clock over a ruler of frames, with the one that is now. */
    private fun time() {
        d.drawCircle(yellow.copy(alpha = 0.22f), 12f, o(mid, 18f)); ring(mid, 18f, 12f, yellow)
        for (i in 0..3) { val r = i * 1.5708f; l(mid + 9f * cos(r), 18f + 9f * sin(r), mid + 11f * cos(r), 18f + 11f * sin(r), 1.2f, yellow) }
        l(mid, 18f, mid, 10.5f, 1.6f); l(mid, 18f, mid + 5.5f, 21f, 1.6f, red)
        l(x(-1f), 53f, x(1f), 53f, 1.5f)
        for (i in 0..24) { val big = i % 6 == 0; val at = x(-1f + i / 12f); l(at, if (big) 42f else 48f, at, 53f, if (big) 1.6f else 1f, if (big) yellow else a(0.8f)) }
        val now = x(0.33f)
        path(now - 4f, 34f, now + 4f, 34f, now, 40f, close = true, fill = true, col = red); l(now, 38f, now, 57f, 1.6f, red)
    }
    /** A long closed track with two bumps on its upper side, run through in one direction. */
    private fun loop() {
        val lo = x(-0.78f); val hi = x(0.78f); val q = (hi - lo) / 4f
        val p = Path().apply {
            moveTo(lo, 27f)
            for (i in 0..1) {
                val b = lo + i * 2 * q
                cubicTo(b + q * 0.5f, 27f, b + q * 0.4f, 8f, b + q, 8f); cubicTo(b + q * 1.6f, 8f, b + q * 1.5f, 27f, b + q * 2, 27f)
            }
            cubicTo(hi + 15f, 27f, hi + 15f, 50f, hi, 50f); lineTo(lo, 50f); cubicTo(lo - 15f, 50f, lo - 15f, 27f, lo, 27f); close()
        }
        val cols = listOf(yellow, orange, pink, violet)
        d.drawPath(p, Brush.horizontalGradient(cols.map { it.copy(alpha = 0.16f) }, lo - 12f, hi + 12f)); d.drawPath(p, Brush.horizontalGradient(cols, lo - 12f, hi + 12f), style = Stroke(2f, join = StrokeJoin.Round))
        path(mid + 5f, 45.5f, mid - 3f, 50f, mid + 5f, 54.5f, close = true, fill = true, col = pink)
        dot(lo + q, 8f, 3.4f, orange)
    }
    /** A slider: its track, the part up to the value, its handle, its steps. */
    private fun slider() {
        val y = 25f; val x0 = x(-1f); val x1 = x(1f); val at = x(0.25f)
        d.drawRoundRect(a(0.2f), o(x0, y - 4f), Size(x1 - x0, 8f), CornerRadius(4f))
        d.drawRoundRect(Brush.horizontalGradient(listOf(cyan, blue), x0, at), o(x0, y - 4f), Size(at - x0, 8f), CornerRadius(4f))
        d.drawRoundRect(a(0.8f), o(x0, y - 4f), Size(x1 - x0, 8f), CornerRadius(4f), style = Stroke(1.1f))
        dot(at, y, 9f, Color.White); ring(at, y, 9f, blue, Stroke(1.8f)); dot(at, y, 3.2f, blue)
        for (i in 0..16) { val t = x(-0.95f + i * 0.11875f); l(t, 42f, t, if (i % 4 == 0) 50f else 46f, 1.1f, if (i % 4 == 0) c else a(0.6f)) }
    }

    /** The drawings that are as wide as the tile; false = [id] isn't one. */
    fun long(id: String): Boolean {
        when (id) {
            "element" -> photo(mid - 22f, 8f, 44f)
            "picture" -> { under(mid - 9f, 20f, 34f, violet); under(mid - 16f, 13f, 34f, pink); photo(mid - 23f, 6f, 34f) }
            "depth" -> tunnel()
            "element_motion" -> { swing(); cube(x(0.6f), 28f, 17f) }
            "texcoord" -> coordinates()
            "time" -> time()
            "loop" -> loop()
            "value" -> slider()
            else -> return false
        }
        return true
    }

    fun draw(id: String) {
        when (id) {
            // input
            "rgb" -> rgb(50f, 31f, 15f)
            "info" -> { card(20f, 11f, 60f, 38f, blue, 0.15f); photo(25f, 17f, 18f); l(49f, 20f, 74f, 20f, col = yellow); l(49f, 28f, 68f, 28f, 1.2f); l(49f, 34f, 72f, 34f, 1.2f); l(25f, 42f, 62f, 42f, 1.2f) }
            "vector" -> { axes(); dash(20f, 17f, 68f, 17f, green); dash(68f, 17f, 68f, 51f, red); arrow(20f, 51f, 68f, 17f, yellow, 2.2f) }
            "random_value" -> { card(24f, 20f, 26f, 26f, pink, r = 5f); for (p in listOf(30f to 26f, 44f to 26f, 37f to 33f, 30f to 40f, 44f to 40f)) dot(p.first, p.second, 2f, pink); card(54f, 12f, 26f, 26f, cyan, r = 5f); for (p in listOf(60f to 18f, 67f to 25f, 74f to 32f)) dot(p.first, p.second, 2f, cyan) }
            "bone_data" -> { bone(18f, 46f, 48f, 32f, orange); bone(48f, 32f, 82f, 12f, cyan) }
            "particle_system" -> particles()
            "particle_data" -> { particles(0.35f); dot(64f, 21f, 4f, yellow); ring(64f, 21f, 8f, yellow); l(70f, 27f, 78f, 36f, 1.2f); l(78f, 36f, 90f, 36f, 1.2f) }
            // output
            "depth_out" -> { arrow(12f, 30f, 32f, 30f, cyan); card(36f, 8f, 46f, 44f, violet, 0.2f); path(37f, 51f, 54f, 18f, 72f, 51f, close = true, fill = true, col = violet.at(0.6f)); path(48f, 51f, 66f, 26f, 81f, 51f, close = true, fill = true, col = blue); path(37f, 51f, 46f, 36f, 58f, 51f, close = true, fill = true, col = cyan) }
            "output" -> { arrow(8f, 27f, 28f, 27f, green); card(32f, 7f, 52f, 38f, c, 0.12f); star(58f, 26f, 13f); l(58f, 45f, 58f, 52f); l(46f, 53f, 70f, 53f) }
            "viewer" -> { val p = Path().apply { moveTo(14f, 30f); quadraticTo(50f, -6f, 86f, 30f); quadraticTo(50f, 66f, 14f, 30f); close() }; d.drawPath(p, a(0.15f)); d.drawPath(p, c, style = line); ball(50f, 30f, 12f, blue); dot(50f, 30f, 5.5f, blue); dot(53f, 26.5f, 2f, Color.White) }
            // element
            "trail" -> { val cols = listOf(violet, blue, cyan, green); for (i in 0..3) star(16f + i * 14f, 42f - i * 4f, 6f + i * 1.6f, cols[i].at(0.35f + i * 0.2f), 0.1f + i * 0.08f); star(74f, 25f, 14f) }
            "buffer_write" -> { photo(12f, 15f, 30f); arrow(46f, 30f, 60f, 30f, green); store(64f, 9f, 26f, 42f, violet) }
            "buffer_read" -> { store(10f, 9f, 26f, 42f, violet); arrow(40f, 30f, 54f, 30f, green); photo(58f, 15f, 30f) }
            "grab_store" -> { corners(26f, 6f, 48f, 48f, green); photo(33f, 13f, 34f) }
            "grab_read" -> { corners(10f, 14f, 32f, 32f, green, 6f); star(26f, 30f, 9f); arrow(46f, 30f, 58f, 30f, green); cube(76f, 30f, 17f) }
            "effects" -> { card(22f, 7f, 48f, 13f, cyan); card(28f, 23.5f, 48f, 13f, violet); card(34f, 40f, 48f, 13f, pink); star(30f, 13.5f, 4.5f); star(36f, 30f, 4.5f); star(42f, 46.5f, 4.5f) }
            "motion_stack" -> for (k in 0..2) { val y = 7f + k * 16.5f; val col = listOf(cyan, violet, pink)[k]; card(22f + k * 6f, y, 48f, 13f, col); d.drawPath(curve(30) { t -> o(27f + k * 6f + 38f * t, y + 6.5f + 3.6f * sin(t * 6.2832f * (k + 1))) }, yellow, style = thin) }
            "repeat" -> { for (i in 0..3) card(16f + i * 12f, 26f - i * 5f, 26f, 26f, listOf(violet, blue, cyan, green)[i].at(1f), 0.12f + i * 0.06f); d.drawArc(yellow, 200f, 270f, false, o(68f, 32f), Size(20f, 20f), style = line); path(68f, 32f, 69f, 39.5f, 76f, 36.5f, col = yellow) }
            "shader" -> { path(32f, 14f, 16f, 30f, 32f, 46f, col = cyan); path(68f, 14f, 84f, 30f, 68f, 46f, col = cyan); l(57f, 9f, 43f, 51f, 2f, pink) }
            "code_fn" -> { path(30f, 7f, 23f, 11f, 23f, 25f, 17f, 30f, 23f, 35f, 23f, 49f, 30f, 53f, col = violet); path(70f, 7f, 77f, 11f, 77f, 25f, 83f, 30f, 77f, 35f, 77f, 49f, 70f, 53f, col = violet); l(33f, 18f, 48f, 18f, col = pink); l(52f, 18f, 64f, 18f, col = yellow); l(38f, 27f, 60f, 27f, col = cyan); l(38f, 36f, 52f, 36f, col = green); l(33f, 44f, 44f, 44f, col = pink) }
            // texture that needs a picture
            "sample" -> { photo(20f, 9f, 40f); ball(62f, 28f, 11f, yellow); l(70f, 36f, 82f, 49f, 3f, yellow); l(58f, 28f, 66f, 28f, 1.1f, yellow); l(62f, 24f, 62f, 32f, 1.1f, yellow) }
            // color
            "mix_color" -> { d.drawCircle(red.at(0.8f), 18f, o(39f, 30f), blendMode = BlendMode.Plus); d.drawCircle(blue.at(0.8f), 18f, o(61f, 30f), blendMode = BlendMode.Plus) }
            "alpha_over" -> { checker(18f, 18f, 5, 4, 8.5f); photo(42f, 7f, 38f) }
            "set_alpha" -> { checker(20f, 11f, 8, 5, 7.5f); ramp(20f, 11f, 60f, 37.5f, listOf(orange, pink, pink.at(0f)), 0f) }
            "mask" -> { card(18f, 8f, 64f, 44f, c, 0.12f); val hole = Path().apply { addOval(Rect(o(50f, 30f), 17f)) }; d.clipPath(hole) { photo(28f, 8f, 44f) }; ring(50f, 30f, 17f, yellow) }
            "hsv" -> { val cols = listOf(red, yellow, green, cyan, blue, pink, red); d.drawCircle(Brush.sweepGradient(cols, o(50f, 30f)), 20f, o(50f, 30f), style = Stroke(6f)); path(50f, 17f, 61f, 37f, 39f, 37f, close = true, fill = true, col = pink.at(0.6f)); dot(68f, 20.5f, 4f, Color.White); ring(68f, 20.5f, 4f, c, thin) }
            "bright_contrast" -> { ring(50f, 30f, 12f, yellow); d.drawArc(yellow, -90f, 180f, true, o(38f, 18f), Size(24f, 24f)); rays(50f, 30f, 16f, 22f, 12, yellow) }
            "gamma" -> { axes(); dash(20f, 51f, 80f, 10f); plot(yellow) { it.pow(0.45f) }; plot(violet) { it.pow(2.2f) } }
            "invert" -> { box(24f, 8f, 26f, 44f, orange.at(0.8f)); box(50f, 8f, 26f, 44f, blue.at(0.8f)); dot(37f, 30f, 8f, blue); dot(63f, 30f, 8f, orange); card(24f, 8f, 52f, 44f, c, 0f) }
            "rgb_to_bw" -> { rgb(26f, 31f, 11f); arrow(44f, 30f, 57f, 30f); d.drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFF202020)), 15f, 45f), 15f, o(76f, 30f)); ring(76f, 30f, 15f, c, thin) }
            "posterize" -> { for ((i, col) in listOf(violet, blue, cyan, green, yellow).withIndex()) box(20f + i * 12f, 42f - i * 8f, 12f, 11f + i * 8f, col.at(0.75f)); d.drawLine(a(0.8f), o(20f, 46f), o(80f, 6f), 1.1f, StrokeCap.Round) }
            "color_ramp" -> { ramp(16f, 16f, 68f, 16f, listOf(violet, pink, orange, yellow)); card(16f, 16f, 68f, 16f, c, 0f); for ((x, col) in listOf(22f to violet, 46f to pink, 78f to yellow)) solid(col, x, 34f, x + 5f, 41f, x + 5f, 48f, x - 5f, 48f, x - 5f, 41f, fill = 0.7f) }
            "color_key" -> { card(18f, 8f, 64f, 44f, green, 0.55f); checker(52f, 10f, 4, 6, 7f); ball(50f, 22f, 8f, orange); d.drawPath(Path().apply { moveTo(34f, 51f); quadraticTo(35f, 34f, 50f, 34f); quadraticTo(65f, 34f, 66f, 51f); close() }, orange) }
            "rgb_curves" -> { axes(); plot(red) { it * it * (3f - 2f * it) }; plot(green) { 0.12f + 0.75f * it }; plot(blue) { it.pow(0.55f) * 0.92f } }
            "color_balance" -> for ((k, x) in listOf(24f, 50f, 76f).withIndex()) { ring(x, 27f, 11f, listOf(blue, green, orange)[k]); l(x - 11f, 27f, x + 11f, 27f, 0.7f, a(0.5f)); l(x, 16f, x, 38f, 0.7f, a(0.5f)); dot(x + listOf(-4f, 3f, 5f)[k], 27f + listOf(3f, 2f, -4f)[k], 2.8f, listOf(blue, green, orange)[k]); ramp(x - 10f, 44f, 20f, 5f, listOf(Color(0xFF303030), listOf(blue, green, orange)[k])) }
            "replace_color" -> { ball(24f, 30f, 14f, red); arrow(42f, 25f, 58f, 25f); arrow(58f, 35f, 42f, 35f, a(0.5f)); dot(76f, 30f, 14f, blue.at(0.8f)); ring(76f, 30f, 14f, blue) }
            "dither" -> for (i in 0..15) for (j in 0..9) if ((intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)[(j % 4) * 4 + i % 4]) < 16 - i) box(18f + i * 4.2f, 9f + j * 4.2f, 3.4f, 3.4f, lerp(pink, violet, i / 12f)) else box(18f + i * 4.2f, 9f + j * 4.2f, 3.4f, 3.4f, cyan.at(0.3f))
            "exposure" -> { ball(50f, 30f, 21f, violet); for (i in 0..5) { val a = i * 1.0472f; l(50f + 21f * cos(a), 30f + 21f * sin(a), 50f + 9f * cos(a + 1.5f), 30f + 9f * sin(a + 1.5f)) }; glow(50f, 30f, 10f, yellow, 1f) }
            "blackbody" -> { glow(30f, 30f, 22f, orange); dot(30f, 30f, 8f, yellow); ramp(48f, 14f, 38f, 12f, listOf(Color(0xFFFF3B00), Color(0xFFFFB070), Color.White, Color(0xFF9DBBFF))); for (i in 0..6) l(50f + i * 5.6f, 31f, 50f + i * 5.6f, if (i % 3 == 0) 39f else 35f, 1.1f) }
            // math
            "math" -> { l(28f, 17f, 42f, 17f, 2f, green); l(35f, 10f, 35f, 24f, 2f, green); l(58f, 17f, 72f, 17f, 2f, red); l(30f, 38f, 40f, 48f, 2f, yellow); l(40f, 38f, 30f, 48f, 2f, yellow); l(58f, 43f, 72f, 43f, 2f, blue); dot(65f, 37.5f, 1.7f, blue); dot(65f, 48.5f, 1.7f, blue) }
            "vector_math" -> { arrow(20f, 49f, 52f, 40f, red, 2f); arrow(52f, 40f, 76f, 11f, green, 2f); arrow(20f, 49f, 74f, 10f, yellow, 2f) }
            "map_range" -> { card(18f, 9f, 28f, 9f, cyan); card(18f, 42f, 64f, 9f, orange); dash(18f, 19f, 18f, 41f); dash(46f, 19f, 82f, 41f); dot(32f, 13.5f, 3f, cyan); arrow(32f, 19f, 50f, 40f, yellow); dot(50f, 46.5f, 3f, orange) }
            "normalize" -> { l(18f, 10f, 82f, 10f, 1.1f, green); l(18f, 51f, 82f, 51f, 1.1f, red); plot(a(0.7f), s = thin) { 0.45f + 0.13f * sin(it * 12.566f) }; plot(yellow) { 0.5f + 0.49f * sin(it * 12.566f) } }
            "normalize_vector" -> { card(38f, 20f, 24f, 20f, violet); corners(16f, 7f, 68f, 46f, yellow, 6f); arrow(36f, 18f, 22f, 11f, red); arrow(64f, 18f, 78f, 11f, green); arrow(36f, 42f, 22f, 49f, blue); arrow(64f, 42f, 78f, 49f, cyan) }
            "clamp" -> { l(16f, 15f, 84f, 15f, 1.2f, red); l(16f, 46f, 84f, 46f, 1.2f, red); dash(18f, 56f, 26f, 46f); dash(74f, 15f, 82f, 5f); path(18f, 46f, 32f, 46f, 68f, 15f, 82f, 15f, col = yellow) }
            "mix_value" -> { l(24f, 30f, 76f, 30f, 1.2f); d.drawLine(Brush.horizontalGradient(listOf(cyan, pink), 24f, 76f), o(24f, 30f), o(76f, 30f), 2.4f); ball(20f, 30f, 7f, cyan); ball(80f, 30f, 7f, pink); dot(56f, 30f, 4.5f, Color.White); ring(56f, 30f, 4.5f, violet); path(52f, 44f, 60f, 44f, 56f, 38f, close = true, fill = true, col = violet) }
            "mix_vector" -> { arrow(20f, 50f, 34f, 10f, cyan); arrow(20f, 50f, 80f, 42f, pink); dash(34f, 10f, 80f, 42f); arrow(20f, 50f, 58f, 25.5f, violet, 2.2f) }
            "separate_color" -> { rgb(22f, 31f, 9f); arrow(38f, 26f, 66f, 13f, red); arrow(40f, 30f, 66f, 30f, green); arrow(38f, 34f, 66f, 47f, blue); ball(76f, 12f, 6f, red); ball(76f, 30f, 6f, green); ball(76f, 48f, 6f, blue) }
            "combine_color" -> { ball(18f, 12f, 6f, red); ball(18f, 30f, 6f, green); ball(18f, 48f, 6f, blue); arrow(28f, 13f, 56f, 26f, red); arrow(28f, 30f, 54f, 30f, green); arrow(28f, 47f, 56f, 34f, blue); rgb(74f, 31f, 9f) }
            "separate_xyz" -> { arrow(14f, 48f, 38f, 14f, yellow, 2.2f); l(46f, 12f, 46f, 48f, 1.1f, a(0.6f)); arrow(54f, 13f, 84f, 13f, red); arrow(54f, 30f, 76f, 30f, green); arrow(54f, 47f, 68f, 47f, blue) }
            "combine_xyz" -> { arrow(14f, 13f, 44f, 13f, red); arrow(14f, 30f, 36f, 30f, green); arrow(14f, 47f, 28f, 47f, blue); l(54f, 12f, 54f, 48f, 1.1f, a(0.6f)); arrow(62f, 48f, 86f, 14f, yellow, 2.2f) }
            "float_curve" -> { axes(); plot(orange) { it * it * (3f - 2f * it) }; for ((x, y) in listOf(20f to 51f, 50f to 30.5f, 80f to 10f)) { dot(x, y, 3.4f, Color.White); ring(x, y, 3.4f, orange) } }
            "swizzle", "color_to_vector" -> { val cols = listOf(red, green, blue); for ((i, to) in listOf(1, 2, 0).withIndex()) { val y0 = 12f + i * 18f; val y1 = 12f + to * 18f; ball(20f, y0, 5f, cols[i]); d.drawPath(Path().apply { moveTo(27f, y0); cubicTo(50f, y0, 50f, y1, 73f, y1) }, cols[i], style = line); ball(80f, y1, 5f, cols[i]) } }
            "switch" -> { d.drawRoundRect(green.at(0.35f), o(26f, 17f), Size(48f, 26f), CornerRadius(13f)); d.drawRoundRect(green, o(26f, 17f), Size(48f, 26f), CornerRadius(13f), style = line); dot(61f, 30f, 9.5f, Color.White); ring(61f, 30f, 9.5f, green); l(39f, 25f, 39f, 35f, col = green) }
            "compare" -> { path(36f, 14f, 18f, 30f, 36f, 46f, col = cyan); path(64f, 14f, 82f, 30f, 64f, 46f, col = pink); l(44f, 26f, 56f, 26f, 2f, yellow); l(44f, 34f, 56f, 34f, 2f, yellow) }
            "boolean_math" -> { val left = Path().apply { addOval(Rect(o(39f, 30f), 18f)) }; d.clipPath(left) { dot(61f, 30f, 18f, yellow.at(0.8f)) }; ring(39f, 30f, 18f, cyan); ring(61f, 30f, 18f, pink) }
            // vector
            "mapping" -> { card(18f, 24f, 26f, 26f, c, 0.12f, 1f); arrow(36f, 32f, 52f, 26f, yellow); solid(cyan, 60f, 8f, 84f, 17f, 75f, 41f, 51f, 32f); for ((x, y) in listOf(60f to 8f, 84f to 17f, 75f to 41f, 51f to 32f)) dot(x, y, 2.6f, cyan) }
            "vector_rotate" -> { arrow(32f, 46f, 80f, 46f, a(0.6f)); arrow(32f, 46f, 60f, 10f, yellow, 2.2f); d.drawArc(cyan, -52f, 52f, false, o(8f, 22f), Size(48f, 48f), style = line); path(51.5f, 24f, 46.5f, 27f, 45.5f, 33f, col = cyan); dot(32f, 46f, 3f, pink) }
            "polar" -> { val cols = listOf(red, yellow, green, cyan, blue, pink, red); for (r in listOf(8f, 16f, 24f)) d.drawCircle(Brush.sweepGradient(cols, o(50f, 30f)), r, o(50f, 30f), style = line); rays(50f, 30f, 3f, 24f, 8, a(0.6f), 1f) }
            "kaleidoscope" -> { val cols = listOf(pink, violet, cyan, green, yellow, orange); for (i in 0..5) { val a = i * 1.0472f - 1.5708f; solid(cols[i], 50f, 30f, 50f + 25f * cos(a), 30f + 25f * sin(a), 50f + 14f * cos(a + 0.5236f), 30f + 14f * sin(a + 0.5236f)); solid(cols[i], 50f, 30f, 50f + 25f * cos(a), 30f + 25f * sin(a), 50f + 14f * cos(a - 0.5236f), 30f + 14f * sin(a - 0.5236f), fill = 0.6f) } }
            "tile" -> { for (i in 0..3) for (j in 0..2) { card(19f + i * 16f, 7f + j * 16f, 14f, 14f, if ((i + j) % 2 == 0) cyan else violet, 0.15f, 2f); star(26f + i * 16f, 14.5f + j * 16f, 4.4f) } }
            "twirl" -> { for (k in 0..2) d.drawPath(curve(60) { t -> val a = t * 6.5f + k * 2.0944f; val r = 2f + 23f * t; o(50f + r * 1.15f * cos(a), 30f + r * sin(a)) }, listOf(cyan, violet, pink)[k], style = line) }
            "transform_matrix" -> { path(27f, 8f, 20f, 8f, 20f, 52f, 27f, 52f); path(73f, 8f, 80f, 8f, 80f, 52f, 73f, 52f); for (i in 0..2) for (j in 0..2) if (i == j) ball(33f + i * 17f, 15f + j * 15f, 4.5f, listOf(red, green, blue)[i]) else dot(33f + i * 17f, 15f + j * 15f, 2f, a(0.6f)) }
            // filter
            "blur" -> { star(26f, 30f, 14f); arrow(43f, 30f, 53f, 30f); glow(74f, 30f, 22f, yellow, 0.9f); glow(74f, 30f, 12f, orange, 0.6f) }
            "bake" -> { for (i in 0..4) for (j in 0..4) box(12f + i * 6.4f, 14f + j * 6.4f, 6f, 6f, lerp(violet, orange, ((i * 7 + j * 5 + i * j) % 9) / 8f).at(0.85f)); arrow(48f, 30f, 57f, 30f); photo(60f, 14f, 32f) }
            "displace" -> { for (j in 0..5) d.drawPath(curve(40) { t -> o(18f + 64f * t, 9f + j * 8.4f + 4f * sin(t * 9f + j * 0.7f) * sin(t * 3.1416f)) }, lerp(cyan, violet, j / 5f), style = line); for (i in 0..5) d.drawPath(curve(40) { t -> o(18f + i * 12.8f + 4f * sin(t * 8f + i) * sin(t * 3.1416f), 9f + 42f * t) }, a(0.45f), style = thin) }
            "filter" -> { for (i in 0..2) for (j in 0..2) { val col = if (i == 1 && j == 1) yellow else if (i == 1 || j == 1) cyan else violet; card(29f + i * 14.5f, 8.5f + j * 14.5f, 13f, 13f, col, if (i == 1 && j == 1) 0.7f else 0.25f, 2f) }; l(46f, 29.5f, 54f, 29.5f, 1.6f, Color.White); l(50f, 25.5f, 50f, 33.5f, 1.6f, Color.White) }
            "pixelate" -> for (i in 0..7) for (j in 0..5) { val r = hypot(i - 3.5f, j - 2.5f); if (r < 3.3f) box(22f + i * 7f, 9f + j * 7f, 6.4f, 6.4f, lerp(yellow, pink, r / 3.3f)) else box(22f + i * 7f, 9f + j * 7f, 6.4f, 6.4f, violet.at(0.25f)) }
            "dilate" -> { star(50f, 32f, 25f, cyan, 0.12f); star(50f, 32f, 14f); arrow(60f, 22f, 72f, 11f, cyan); arrow(40f, 22f, 28f, 11f, cyan) }
            "glare" -> { glow(50f, 30f, 26f, yellow, 0.6f); for ((a, r) in listOf(0f to 34f, 1.5708f to 24f, 0.7854f to 17f, 2.3562f to 17f)) l(50f - r * cos(a), 30f - r * sin(a), 50f + r * cos(a), 30f + r * sin(a), 1.3f, orange); dot(50f, 30f, 5f, Color.White) }
            "motion_blur" -> { for ((y, x) in listOf(16f to 34f, 23f to 18f, 30f to 28f, 37f to 14f, 44f to 32f)) d.drawLine(Brush.horizontalGradient(listOf(cyan.at(0f), cyan), x, 62f), o(x, y), o(62f, y), 1.7f, StrokeCap.Round); star(70f, 30f, 15f) }
            "lens" -> { ball(50f, 30f, 23f, cyan); for (i in -2..2) { val f = i / 2.6f; d.drawPath(curve(24) { t -> val v = t * 2f - 1f; o(50f + 22f * f * sqrt(1f - v * v * 0.98f) * 1.05f, 30f + 22f * v) }, a(0.8f), style = thin); d.drawPath(curve(24) { t -> val v = t * 2f - 1f; o(50f + 22f * v, 30f + 22f * f * sqrt(1f - v * v * 0.98f) * 1.05f) }, a(0.8f), style = thin) }; glow(42f, 20f, 7f, Color.White) }
            "relief" -> { ball(22f, 13f, 5f, yellow); rays(22f, 13f, 7.5f, 10.5f, 8, yellow, 1.2f); for ((x, w, h) in listOf(Triple(16f, 30f, 24f), Triple(38f, 34f, 38f), Triple(62f, 24f, 20f))) { path(x, 52f, x + w / 2, 52f - h, x + w / 2, 52f, close = true, fill = true, col = orange.at(0.85f)); path(x + w / 2, 52f, x + w / 2, 52f - h, x + w, 52f, close = true, fill = true, col = violet.at(0.7f)) } }
            "smooth_paint" -> for ((k, col) in listOf(cyan, violet, pink, orange, yellow).withIndex()) d.drawPath(curve(20) { t -> o(22f + k * 3f + 48f * t, 13f + k * 8.5f + 3f * sin(t * 5f + k)) }, col.at(0.8f), style = Stroke(6.5f, cap = StrokeCap.Round))
            "edge_distance" -> { star(50f, 31f, 26f, violet, 0.1f); star(50f, 31f, 20f, cyan, 0.15f); star(50f, 31f, 14f, green, 0.25f); star(50f, 31f, 8f, yellow, 0.9f) }
            // layout
            "jump_in" -> { arrow(14f, 30f, 56f, 30f, yellow, 2f); portal(68f, violet) }
            "jump_out" -> { portal(32f, violet); arrow(44f, 30f, 86f, 30f, yellow, 2f) }
            "reroute" -> { wire(12f, 44f, 46f, 30f, cyan); wire(46f, 30f, 88f, 13f, cyan); wire(46f, 30f, 88f, 47f, cyan); dot(46f, 30f, 6f, yellow); ring(46f, 30f, 6f, c) }
            // a node without a drawing of its own: wires through it
            else -> { card(34f, 14f, 32f, 32f); l(12f, 23f, 34f, 23f, col = cyan); l(12f, 37f, 34f, 37f, col = pink); arrow(66f, 30f, 90f, 30f, yellow) }
        }
    }
}
