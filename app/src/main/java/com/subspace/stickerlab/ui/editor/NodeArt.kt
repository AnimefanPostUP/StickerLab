package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin

/**
 * A little drawing of what node [id] does, behind its tile in the add menu (textures show their
 * own picture). Drawn in a 100 × 60 field fitted over the tile; [c] is its color.
 */
internal fun DrawScope.nodeArt(id: String, c: Color) {
    val k = maxOf(size.width / 100f, size.height / 60f)
    translate((size.width - 100f * k) / 2f, (size.height - 60f * k) / 2f) {
        scale(k, k, Offset.Zero) { Art(this, c).draw(id) }
    }
}

private class Art(val d: DrawScope, val c: Color) {
    private val soft = c.copy(alpha = c.alpha * 0.45f)
    private val line = Stroke(3f)
    private val thin = Stroke(1.6f)

    private fun o(x: Float, y: Float) = Offset(x, y)
    private fun l(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = 3f, col: Color = c) = d.drawLine(col, o(x0, y0), o(x1, y1), w)
    private fun dot(x: Float, y: Float, r: Float = 4f, col: Color = c) = d.drawCircle(col, r, o(x, y))
    private fun ring(x: Float, y: Float, r: Float, col: Color = c, s: Stroke = line) = d.drawCircle(col, r, o(x, y), style = s)
    private fun box(x: Float, y: Float, w: Float, h: Float, col: Color = c, s: Stroke? = null) =
        if (s == null) d.drawRect(col, o(x, y), Size(w, h)) else d.drawRect(col, o(x, y), Size(w, h), style = s)
    private fun frame(x: Float, y: Float, w: Float, h: Float) = d.drawRoundRect(c, o(x, y), Size(w, h), CornerRadius(4f), style = line)
    private fun path(vararg p: Float, close: Boolean = false, fill: Boolean = false, col: Color = c) {
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
        if (close) path.close()
        if (fill) d.drawPath(path, col) else d.drawPath(path, col, style = line)
    }
    private fun plot(x0: Float = 10f, x1: Float = 90f, col: Color = c, f: (Float) -> Float) {
        val path = Path()
        for (i in 0..48) {
            val t = i / 48f
            val x = x0 + (x1 - x0) * t; val y = 50f - 40f * f(t).coerceIn(0f, 1f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        d.drawPath(path, col, style = line)
    }
    private fun axes() { l(10f, 50f, 90f, 50f, 1.6f, soft); l(10f, 50f, 10f, 8f, 1.6f, soft) }
    private fun arrow(x0: Float, y0: Float, x1: Float, y1: Float, col: Color = c) {
        l(x0, y0, x1, y1, 3f, col)
        val a = kotlin.math.atan2(y1 - y0, x1 - x0)
        for (s in listOf(2.5f, -2.5f)) l(x1, y1, x1 + 8f * cos(a + s), y1 + 8f * sin(a + s), 3f, col)
    }
    private fun star(x: Float, y: Float, r: Float, fill: Boolean = true, col: Color = c) {
        val p = FloatArray(20) { i -> val a = -1.5708f + (i / 2) * 0.62832f; val rr = if ((i / 2) % 2 == 0) r else r * 0.45f; if (i % 2 == 0) x + rr * cos(a) else y + rr * sin(a) }
        path(*p, close = true, fill = fill, col = col)
    }
    /** A small picture: frame, sun and hill. */
    private fun picture(x: Float, y: Float, w: Float, h: Float) {
        frame(x, y, w, h); dot(x + w * 0.7f, y + h * 0.3f, h * 0.11f)
        path(x + 3f, y + h - 3f, x + w * 0.38f, y + h * 0.45f, x + w * 0.62f, y + h * 0.75f, x + w * 0.76f, y + h * 0.6f, x + w - 3f, y + h - 3f, close = true, fill = true, col = soft)
    }
    private fun grid(x: Float, y: Float, n: Int, m: Int, cell: Float, f: (Int, Int) -> Float) {
        for (i in 0 until n) for (j in 0 until m) box(x + i * cell, y + j * cell, cell - 1f, cell - 1f, c.copy(alpha = c.alpha * f(i, j).coerceIn(0.05f, 1f)))
    }
    private fun ramp(x: Float, y: Float, w: Float, h: Float, cols: List<Color>) =
        d.drawRect(Brush.horizontalGradient(cols, startX = x, endX = x + w), o(x, y), Size(w, h))
    private fun tint(col: Color) = col.copy(alpha = c.alpha)
    private val red get() = tint(Color(0xFFE5484D)); private val green get() = tint(Color(0xFF3DBB6A)); private val blue get() = tint(Color(0xFF4F8CFF))
    private val yellow get() = tint(Color(0xFFFFC53D))
    private fun rgb(x: Float, y: Float, r: Float) { dot(x, y - r * 0.7f, r, red); dot(x - r * 0.7f, y + r * 0.5f, r, green); dot(x + r * 0.7f, y + r * 0.5f, r, blue) }
    private fun clock(x: Float, y: Float, r: Float) { ring(x, y, r); l(x, y, x, y - r * 0.65f); l(x, y, x + r * 0.5f, y + r * 0.2f) }
    private fun gauge(f: Float) { d.drawArc(soft, 180f, 180f, false, o(25f, 18f), Size(50f, 50f), style = Stroke(7f)); d.drawArc(c, 180f, 180f * f, false, o(25f, 18f), Size(50f, 50f), style = Stroke(7f)) }
    private fun bone(x0: Float, y0: Float, x1: Float, y1: Float) { l(x0, y0, x1, y1, 5f); ring(x0, y0, 5f); ring(x1, y1, 5f) }
    private fun particles() { for (i in 0 until 14) { val a = i * 2.4f; val r = 6f + i * 2f; dot(50f + r * cos(a) * 1.3f, 30f + r * sin(a) * 0.7f, 4.5f - i * 0.22f) } }

    fun draw(id: String) {
        when (id) {
            "element" -> { picture(20f, 8f, 60f, 44f) }
            "picture" -> { picture(12f, 14f, 48f, 36f); picture(40f, 8f, 48f, 36f) }
            "depth" -> { box(12f, 26f, 30f, 26f, c); box(34f, 18f, 30f, 26f, soft); box(58f, 10f, 30f, 26f, c.copy(alpha = c.alpha * 0.22f)) }
            "depth_out" -> { grid(12f, 12f, 4, 4, 9f) { i, _ -> 1f - i * 0.27f }; arrow(52f, 30f, 66f, 30f); frame(70f, 16f, 20f, 28f) }
            "element_motion" -> { star(68f, 30f, 14f); star(46f, 34f, 11f, col = soft); l(8f, 26f, 30f, 28f); l(12f, 40f, 30f, 39f) }
            "trail" -> { for (i in 0..4) dot(14f + i * 17f, 44f - i * 7f, 4f + i * 2f, c.copy(alpha = c.alpha * (0.2f + i * 0.2f))) }
            "buffer_write" -> { picture(8f, 16f, 34f, 28f); arrow(46f, 30f, 62f, 30f); for (i in 0..2) frame(66f, 14f + i * 11f, 26f, 8f) }
            "buffer_read" -> { for (i in 0..2) frame(8f, 14f + i * 11f, 26f, 8f); arrow(38f, 30f, 54f, 30f); picture(58f, 16f, 34f, 28f) }
            "grab_store" -> { picture(26f, 14f, 40f, 32f); arrow(78f, 8f, 66f, 20f); for ((x, y) in listOf(18f to 8f, 74f to 52f, 18f to 52f)) ring(x, y, 3f) }
            "grab_read" -> { picture(10f, 10f, 40f, 30f); arrow(46f, 36f, 66f, 46f); frame(60f, 24f, 30f, 28f) }
            "texcoord" -> { axes(); arrow(10f, 50f, 80f, 50f); arrow(10f, 50f, 10f, 10f); grid(20f, 12f, 6, 3, 11f) { i, j -> (i + j) / 8f } }
            "time" -> clock(50f, 30f, 22f)
            "loop" -> { axes(); plot { 0.5f - 0.45f * cos(it * 12.566f) } }
            "value" -> { l(14f, 30f, 86f, 30f, 4f, soft); l(14f, 30f, 56f, 30f, 4f); dot(56f, 30f, 8f) }
            "rgb" -> rgb(50f, 30f, 14f)
            "info" -> { ring(50f, 30f, 22f); dot(50f, 19f, 3.5f); l(50f, 27f, 50f, 43f, 6f) }
            "sample" -> { picture(16f, 8f, 60f, 44f); ring(58f, 28f, 10f); l(65f, 35f, 80f, 50f, 5f) }
            "mix_color" -> { d.drawCircle(red, 18f, o(38f, 30f)); d.drawCircle(blue, 18f, o(62f, 30f)) }
            "alpha_over" -> { grid(12f, 16f, 5, 4, 8f) { i, j -> if ((i + j) % 2 == 0) 0.6f else 0.15f }; box(34f, 8f, 42f, 34f); star(55f, 25f, 12f, col = yellow) }
            "set_alpha" -> { grid(20f, 10f, 8, 5, 8f) { i, j -> (if ((i + j) % 2 == 0) 1f else 0.3f) * (1f - i / 8f) } }
            "mask" -> { box(14f, 8f, 72f, 44f, soft); d.drawCircle(c, 18f, o(50f, 30f)) }
            "hsv" -> { val cols = listOf(red, yellow, green, tint(Color.Cyan), blue, tint(Color.Magenta), red); d.drawCircle(Brush.sweepGradient(cols, o(50f, 30f)), 20f, o(50f, 30f), style = Stroke(9f)) }
            "bright_contrast" -> { ring(50f, 30f, 14f); d.drawArc(c, 90f, 180f, true, o(36f, 16f), Size(28f, 28f)); for (i in 0..7) { val a = i * 0.785f; l(50f + 18f * cos(a), 30f + 18f * sin(a), 50f + 26f * cos(a), 30f + 26f * sin(a)) } }
            "gamma" -> { axes(); plot(col = soft) { it }; plot { kotlin.math.sqrt(it) } }
            "invert" -> { box(18f, 8f, 32f, 44f); frame(50f, 8f, 32f, 44f); dot(34f, 30f, 9f, soft); dot(66f, 30f, 9f) }
            "rgb_to_bw" -> { rgb(28f, 30f, 11f); arrow(46f, 30f, 60f, 30f); ramp(64f, 16f, 28f, 28f, listOf(c.copy(alpha = 0.05f), c)) }
            "posterize" -> { for (i in 0..4) box(10f + i * 16f, 10f, 16f, 40f, c.copy(alpha = c.alpha * (0.15f + i * 0.2f))) }
            "color_ramp" -> { ramp(10f, 18f, 80f, 20f, listOf(red, yellow, blue)); for (x in listOf(14f, 50f, 86f)) path(x, 40f, x - 6f, 50f, x + 6f, 50f, close = true, fill = true) }
            "math" -> { l(16f, 20f, 36f, 20f); l(26f, 10f, 26f, 30f); l(62f, 10f, 80f, 28f); l(80f, 10f, 62f, 28f); l(16f, 44f, 36f, 44f); l(62f, 40f, 82f, 40f); l(62f, 48f, 82f, 48f) }
            "vector_math" -> { arrow(20f, 48f, 52f, 36f); arrow(52f, 36f, 74f, 10f); arrow(20f, 48f, 74f, 10f, soft) }
            "map_range" -> { l(12f, 14f, 50f, 14f); l(12f, 46f, 88f, 46f); arrow(20f, 18f, 20f, 42f); arrow(46f, 18f, 80f, 42f) }
            "normalize" -> { axes(); plot(col = soft) { 0.35f + 0.2f * sin(it * 12f) }; plot { 0.5f + 0.48f * sin(it * 12f) } }
            "normalize_range_vector", "normalize_vector" -> { frame(36f, 22f, 20f, 16f); arrow(34f, 20f, 12f, 8f); arrow(58f, 40f, 88f, 52f); arrow(58f, 20f, 88f, 8f); arrow(34f, 40f, 12f, 52f) }
            "clamp" -> { l(10f, 14f, 90f, 14f, 1.6f, soft); l(10f, 46f, 90f, 46f, 1.6f, soft); plot { ((it - 0.25f) * 2f).coerceIn(0.1f, 0.9f) } }
            "mix_value" -> { plot(col = soft) { 0.85f }; plot(col = soft) { 0.15f }; plot { 0.15f + 0.7f * it } }
            "mix_vector" -> { arrow(20f, 46f, 40f, 10f, soft); arrow(20f, 46f, 84f, 38f, soft); arrow(20f, 46f, 70f, 16f) }
            "separate_color" -> { dot(18f, 30f, 11f); arrow(32f, 26f, 66f, 12f, red); arrow(34f, 30f, 68f, 30f, green); arrow(32f, 34f, 66f, 48f, blue); dot(80f, 12f, 7f, red); dot(80f, 30f, 7f, green); dot(80f, 48f, 7f, blue) }
            "combine_color" -> { dot(16f, 12f, 7f, red); dot(16f, 30f, 7f, green); dot(16f, 48f, 7f, blue); arrow(28f, 14f, 60f, 26f, red); arrow(28f, 30f, 60f, 30f, green); arrow(28f, 46f, 60f, 34f, blue); dot(78f, 30f, 13f) }
            "separate_xyz" -> { arrow(12f, 46f, 36f, 18f); arrow(44f, 30f, 60f, 30f); arrow(66f, 14f, 90f, 14f, red); arrow(76f, 40f, 76f, 18f, green); arrow(66f, 50f, 88f, 36f, blue) }
            "combine_xyz" -> { arrow(10f, 14f, 34f, 14f, red); arrow(20f, 40f, 20f, 20f, green); arrow(10f, 50f, 32f, 36f, blue); arrow(42f, 30f, 58f, 30f); arrow(62f, 46f, 88f, 14f) }
            "mapping" -> { d.drawRect(soft, o(14f, 16f), Size(28f, 28f), style = thin); arrow(44f, 30f, 56f, 30f); path(66f, 8f, 92f, 20f, 82f, 50f, 58f, 38f, close = true) }
            "vector_rotate" -> { d.drawArc(c, -40f, 280f, false, o(28f, 8f), Size(44f, 44f), style = line); arrow(68f, 14f, 71f, 20f); arrow(50f, 30f, 66f, 30f, soft); dot(50f, 30f) }
            "polar" -> { for (r in listOf(8f, 16f, 24f)) ring(50f, 30f, r, soft, thin); for (i in 0..7) { val a = i * 0.785f; l(50f, 30f, 50f + 26f * cos(a), 30f + 26f * sin(a), 1.6f) } }
            "kaleidoscope" -> { for (i in 0..5) { val a = i * 1.047f; path(50f, 30f, 50f + 27f * cos(a), 30f + 27f * sin(a), 50f + 22f * cos(a + 0.5f), 30f + 22f * sin(a + 0.5f), close = true, fill = true, col = if (i % 2 == 0) c else soft) } }
            "tile" -> { for (i in 0..3) for (j in 0..1) star(20f + i * 20f, 18f + j * 24f, 9f) }
            "twirl" -> { val p = Path(); for (i in 0..90) { val a = i * 0.16f; val r = i * 0.29f; val x = 50f + r * cos(a); val y = 30f + r * sin(a); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; d.drawPath(p, c, style = line) }
            "blur" -> { for (i in 4 downTo 1) dot(50f, 30f, 6f + i * 5f, c.copy(alpha = c.alpha * 0.22f)); dot(50f, 30f, 6f) }
            "effects" -> { for (i in 0..2) frame(18f + i * 10f, 8f + i * 12f, 46f, 18f); star(78f, 12f, 9f, col = yellow) }
            "bake" -> { grid(12f, 14f, 4, 4, 9f) { i, j -> (i * j) / 9f + 0.2f }; arrow(52f, 30f, 66f, 30f); picture(68f, 16f, 26f, 28f) }
            "displace" -> { for (j in 0..4) { val p = Path(); for (i in 0..40) { val x = 10f + i * 2f; val y = 8f + j * 11f + 5f * sin(i * 0.3f + j * 0.4f); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; d.drawPath(p, c, style = thin) } }
            "filter" -> { path(16f, 8f, 84f, 8f, 58f, 32f, 58f, 52f, 42f, 46f, 42f, 32f, close = true) }
            "pixelate" -> { grid(20f, 8f, 6, 4, 11f) { i, j -> 1f - kotlin.math.hypot(i - 2.5f, j - 1.5f) / 3.2f } }
            "dilate" -> { star(50f, 30f, 14f); star(50f, 30f, 24f, fill = false, col = soft); arrow(62f, 24f, 78f, 14f) }
            "output" -> { arrow(8f, 30f, 36f, 30f); frame(40f, 10f, 50f, 40f); star(65f, 30f, 12f) }
            "viewer" -> { path(12f, 30f, 32f, 14f, 50f, 9f, 68f, 14f, 88f, 30f, 68f, 46f, 50f, 51f, 32f, 46f, close = true); dot(50f, 30f, 11f) }
            "jump_in" -> { arrow(8f, 30f, 50f, 30f); ring(68f, 30f, 14f); dot(68f, 30f, 6f) }
            "jump_out" -> { ring(30f, 30f, 14f); dot(30f, 30f, 6f); arrow(48f, 30f, 92f, 30f) }
            "reroute" -> { l(8f, 46f, 44f, 30f); l(44f, 30f, 92f, 14f, 3f); l(44f, 30f, 92f, 44f); dot(44f, 30f, 8f) }
            "color_key" -> { box(14f, 8f, 72f, 44f, green.copy(alpha = c.alpha * 0.6f)); dot(50f, 22f, 9f); path(32f, 52f, 38f, 34f, 62f, 34f, 68f, 52f, close = true, fill = true) }
            "rgb_curves" -> { axes(); plot(col = red) { it * it }; plot(col = green) { it }; plot(col = blue) { kotlin.math.sqrt(it) } }
            "color_balance" -> { l(50f, 12f, 50f, 52f); l(18f, 22f, 82f, 14f); dot(18f, 34f, 9f, blue); dot(82f, 26f, 9f, yellow); path(38f, 52f, 62f, 52f) }
            "replace_color" -> { dot(22f, 30f, 14f, red); arrow(40f, 30f, 58f, 30f); dot(78f, 30f, 14f, blue) }
            "dither" -> { for (i in 0..15) for (j in 0..8) if ((i * 7 + j * 11) % 16 < 16 - i) dot(12f + i * 5f, 10f + j * 5f, 1.8f) }
            "glare" -> { dot(50f, 30f, 8f); for (i in 0..3) { val a = i * 0.785f; l(50f - 30f * cos(a), 30f - 24f * sin(a), 50f + 30f * cos(a), 30f + 24f * sin(a), 1.6f) } }
            "motion_blur" -> { star(70f, 30f, 14f); for (y in listOf(18f, 30f, 42f)) l(12f, y, 52f, y, 3f, soft) }
            "lens" -> { for (i in 0..4) { val x = 18f + i * 16f; val p = Path().apply { moveTo(x, 6f); quadraticTo(50f + (x - 50f) * 1.6f, 30f, x, 54f) }; d.drawPath(p, c, style = thin) }; l(12f, 30f, 88f, 30f, 1.6f) }
            "relief" -> { path(10f, 48f, 34f, 20f, 48f, 36f, 66f, 12f, 90f, 48f, close = true, fill = true, col = soft); path(10f, 48f, 34f, 20f, 48f, 36f, 66f, 12f, 90f, 48f); dot(18f, 12f, 6f, yellow) }
            "smooth_paint" -> { for ((x, y, r) in listOf(Triple(26f, 24f, 14f), Triple(46f, 36f, 16f), Triple(66f, 22f, 15f), Triple(76f, 40f, 11f))) dot(x, y, r, c.copy(alpha = c.alpha * 0.5f)) }
            "motion_stack" -> { for (i in 0..2) { frame(10f, 8f + i * 16f, 26f, 12f) }; plot(44f, 92f) { 0.5f + 0.4f * sin(it * 9f) } }
            "transform_matrix" -> { path(14f, 8f, 8f, 8f, 8f, 52f, 14f, 52f); path(86f, 8f, 92f, 8f, 92f, 52f, 86f, 52f); for (i in 0..2) for (j in 0..2) dot(28f + i * 22f, 15f + j * 15f, if (i == j) 5f else 2.5f) }
            "float_curve" -> { axes(); plot { it * it * (3f - 2f * it) }; dot(10f, 50f); dot(50f, 30f); dot(90f, 10f) }
            "repeat" -> { for (i in 0..3) frame(10f + i * 13f, 20f + i * 4f, 24f, 24f); d.drawArc(c, 200f, 250f, false, o(66f, 6f), Size(24f, 24f), style = line) }
            "color_to_vector" -> { rgb(26f, 30f, 11f); arrow(44f, 30f, 58f, 30f); arrow(64f, 46f, 90f, 14f) }
            "vector" -> { axes(); arrow(10f, 50f, 72f, 16f); l(72f, 16f, 72f, 50f, 1.6f, soft); l(10f, 16f, 72f, 16f, 1.6f, soft) }
            "random_value" -> { d.drawRoundRect(c, o(28f, 8f), Size(44f, 44f), CornerRadius(8f), style = line); for ((x, y) in listOf(38f to 18f, 62f to 18f, 50f to 30f, 38f to 42f, 62f to 42f)) dot(x, y) }
            "switch" -> { dot(18f, 14f); dot(18f, 46f); dot(82f, 30f); l(18f, 14f, 36f, 14f); l(18f, 46f, 36f, 46f); l(36f, 14f, 66f, 30f); l(66f, 30f, 82f, 30f); dot(36f, 46f, 3f, soft) }
            "compare" -> { path(20f, 14f, 42f, 30f, 20f, 46f); path(80f, 14f, 58f, 30f, 80f, 46f) }
            "boolean_math" -> { ring(38f, 30f, 18f); ring(62f, 30f, 18f); dot(50f, 30f, 6f) }
            "exposure" -> { ring(50f, 30f, 22f); for (i in 0..5) { val a = i * 1.047f; l(50f + 22f * cos(a), 30f + 22f * sin(a), 50f + 8f * cos(a + 1.6f), 30f + 8f * sin(a + 1.6f), 1.6f) } }
            "blackbody" -> { ramp(10f, 20f, 80f, 20f, listOf(tint(Color(0xFFFF3B00)), tint(Color(0xFFFFB070)), tint(Color.White), tint(Color(0xFF9DBBFF)))) }
            "edge_distance" -> { star(50f, 30f, 14f); for ((r, a) in listOf(20f to 0.6f, 26f to 0.3f)) star(50f, 30f, r, fill = false, col = c.copy(alpha = c.alpha * a)) }
            "bone_data" -> { bone(14f, 46f, 46f, 28f); bone(46f, 28f, 84f, 14f) }
            "particle_system" -> particles()
            "particle_data" -> { particles(); for (i in 0..2) l(62f, 36f + i * 8f, 92f - i * 6f, 36f + i * 8f) }
            "shader" -> { path(30f, 12f, 12f, 30f, 30f, 48f); path(70f, 12f, 88f, 30f, 70f, 48f); l(58f, 8f, 42f, 52f) }
            "code_fn" -> { path(34f, 8f, 26f, 14f, 26f, 26f, 20f, 30f, 26f, 34f, 26f, 46f, 34f, 52f); path(66f, 8f, 74f, 14f, 74f, 26f, 80f, 30f, 74f, 34f, 74f, 46f, 66f, 52f); l(40f, 24f, 60f, 24f); l(40f, 36f, 54f, 36f) }
            // a node without a drawing of its own: wires through it
            else -> { frame(34f, 16f, 32f, 28f); l(8f, 24f, 34f, 24f); l(8f, 36f, 34f, 36f); arrow(66f, 30f, 92f, 30f) }
        }
    }
}
