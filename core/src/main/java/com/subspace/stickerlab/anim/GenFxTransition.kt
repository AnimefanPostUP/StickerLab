package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A wipe: [make] gets the reveal (0 hidden .. 1 shown) and the soft-edge width in px and gives
 * a mask; fully hidden and fully shown are handled here.
 */
private fun GenReg.wipe(make: Gx.(f: Float, s: Float) -> MaskFn) = mask {
    val f = rev.first
    when {
        f <= 0.001f -> MaskFn { _, _ -> 0f }
        f >= 0.999f -> MaskFn { _, _ -> 1f }
        else -> make(f, 0.5f + p("soft") * 0.04f * u)
    }
}

/** 0 outside, 1 inside, for [d] = signed distance in px (positive inside) and soft width [s]. */
private fun Gx.edge(d: Float, s: Float) = sm(-s, s, d)

/** Draws the layer moved by [mx], [alpha] strong, through [cf] if given. */
private fun Gx.layerAt(c: Canvas, p: Paint, mx: Matrix, alpha: Float, cf: ColorMatrixColorFilter? = null) {
    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
    p.alpha = (cl(alpha) * 255).toInt(); p.colorFilter = cf
    ctx.layer.draw(c, mx, p)
}

/** Transitions of the fourth set: each one shows the element, holds, and takes it away again. */
fun GenReg.transitionFx() {
    val T = EffectGroup.TRANSITION
    fx(
        EffectType.HEART_WIPE, "Heart wipe", T, "A heart opens from the center to show the element, then closes.",
        reveal(soft(), ang("angle", "Tilt", 0f)),
        wipe { f, s ->
            val r = f * rad * 2.1f
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            MaskFn { x, y ->
                val dx = (x - cx) * ca + (y - cy) * sa; val dy = (y - cy) * ca - (x - cx) * sa
                val nx = dx / r * 1.2f; val ny = -dy / r * 1.2f + 0.15f
                val q = nx * nx + ny * ny - 1f
                val v = q * q * q - nx * nx * ny * ny * ny
                edge(-v * r * 0.5f, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.STAR_WIPE, "Star wipe", T, "The classic star wipe, turning as it grows.",
        reveal(n("points", "Points", 3, 20, 5, TrackHint.PLAIN), soft(), f("inner", "Point depth", 0.1f, 1f, 0.45f, TrackHint.WIDTH), f("spin", "Turn while opening", -2f, 2f, 0.25f, TrackHint.ANGLE)),
        wipe { f, s ->
            val inner = p("inner"); val pts = i("points"); val turn = (1f - f) * p("spin")
            // shallow points need less reach to cover the corners, deep ones more
            val r = f * rad * 2.6f * max(1f, 0.45f / inner)
            MaskFn { x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                val a = fr((turnsOf(y - cy, x - cx) + turn) * pts)
                val lim = r * lerp(inner, 1f, abs(a - 0.5f) * 2f)
                edge(lim - d, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.DIAMOND_WIPE, "Diamond wipe", T, "A diamond growing out of the center.",
        reveal(soft(), f("aspect", "Width", 0.3f, 3f, 1f, TrackHint.WIDTH), ang("angle", "Tilt", 0f)),
        wipe { f, s ->
            val wide = p("aspect")
            val r = f * rad * 2.1f * max(1f, 1f / wide)
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            MaskFn { x, y ->
                val dx = (x - cx) * ca + (y - cy) * sa; val dy = (y - cy) * ca - (x - cx) * sa
                edge((r - abs(dx) / wide - abs(dy)) * 0.7071f, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.CHECKER_WIPE, "Tile wipe", T, "Squares open on a checkerboard: one color first, then the other.",
        reveal(size("Square size", 0.3f), ch("shape", "Tile shape", 0, "Square", "Circle", "Diamond")),
        wipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            val shape = i("shape")
            MaskFn { x, y ->
                val ix = floor((x - cx) / cs); val iy = floor((y - cy) / cs)
                val odd = (ix + iy).toInt() and 1
                val q = cl(f * 2f - odd)
                val lx = abs(fr((x - cx) / cs) - 0.5f); val ly = abs(fr((y - cy) / cs) - 0.5f)
                // circles and diamonds have to grow past the square's side to close the corners
                val inside = when (shape) {
                    1 -> sqrt(lx * lx + ly * ly) < q * 0.7072f + 0.001f
                    2 -> lx + ly < q + 0.001f
                    else -> max(lx, ly) < q * 0.5f + 0.001f
                }
                if (inside) 1f else 0f
            }
        },
    )
    fx(
        EffectType.TILE_POP, "Tile pop", T, "Square tiles pop in one by one, in random order.",
        reveal(
            size("Tile size", 0.3f), seed(), ch("shape", "Tile shape", 0, "Square", "Circle", "Diamond"),
            ch("order", "Order", 0, "Random", "Diagonal", "From the center", "Top to bottom"),
            f("bounce", "Overshoot", 0f, 3f, 1f, TrackHint.WIDTH), ang("turn", "Tile angle", 0f),
        ),
        wipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            val shape = i("shape"); val order = i("order")
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val bounce = p("bounce"); val turn = p("turn")
            val a = Math.toRadians(turn.toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            MaskFn { x0, y0 ->
                val x = if (turn == 0f) x0 else cx + (x0 - cx) * ca + (y0 - cy) * sa
                val y = if (turn == 0f) y0 else cy + (y0 - cy) * ca - (x0 - cx) * sa
                val ix = floor((x - cx) / cs).toInt(); val iy = floor((y - cy) / cs).toInt()
                val mx = cx + (ix + 0.5f) * cs; val my = cy + (iy + 0.5f) * cs
                val key = when (order) {
                    1 -> cl(((mx - bounds.left) / bw + (my - bounds.top) / bh) * 0.5f)
                    2 -> cl(sqrt((mx - cx) * (mx - cx) + (my - cy) * (my - cy)) / rad)
                    3 -> cl((my - bounds.top) / bh)
                    else -> hash(ix, iy)
                }
                val q = cl((f - key * 0.6f) / 0.4f)
                val sc = if (!rev.second) q else if (bounce == 1f) easeOutBack(q) else q + (easeOutBack(q) - q) * bounce
                val lx = abs(fr((x - cx) / cs) - 0.5f); val ly = abs(fr((y - cy) / cs) - 0.5f)
                val inside = when (shape) {
                    1 -> sqrt(lx * lx + ly * ly) < sc * 0.7072f
                    2 -> lx + ly < sc
                    else -> max(lx, ly) < sc * 0.5f
                }
                if (inside) 1f else 0f
            }
        },
    )
    fx(
        EffectType.SPIRAL_WIPE, "Spiral wipe", T, "The element is uncovered along a spiral from the center out.",
        reveal(n("turns", "Turns", 1, 8, 3, TrackHint.PLAIN), soft(), n("arms", "Arms", 1, 6, 1, TrackHint.PLAIN), ch("way", "Winds", 0, "Clockwise", "Counter-clockwise")),
        wipe { f, s ->
            val k = i("turns"); val rw = rad * 1.5f / k; val arms = i("arms").coerceIn(1, 6).toFloat(); val back = i("way") == 1
            MaskFn { x, y ->
                val turn = turnsOf(y - cy, x - cx)
                val a = (if (back) 1f - turn else turn) * arms
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rw
                val ring = floor(d - a)
                val key = (ring + a) / k
                edge((f * 1.05f - key) * k * rw, s * 2f)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.BARN_DOORS, "Barn doors", T, "Opens from the middle out to both sides, like barn doors.",
        reveal(ch("dir", "Opening", 0, "Sideways", "Up and down", "Diagonal", "Other diagonal"), soft(), ch("from", "Opens", 0, "From the middle", "From the sides")),
        wipe { f, s ->
            val dir = i("dir"); val inward = i("from") == 1
            val half = (when (dir) { 0 -> bounds.width(); 1 -> bounds.height(); else -> (bounds.width() + bounds.height()) * 0.70710678f }) * 0.5f + 2f
            MaskFn { x, y ->
                val at = when (dir) {
                    0 -> x - cx
                    1 -> y - cy
                    2 -> (x - cx + (y - cy)) * 0.70710678f
                    else -> (x - cx - (y - cy)) * 0.70710678f
                }
                edge(if (inward) abs(at) - (1f - f) * half else f * half - abs(at), s)
            }
        },
    )
    fx(
        EffectType.ZIGZAG_WIPE, "Zigzag wipe", T, "A wipe across with a zigzag edge.",
        reveal(ang("angle", "Direction", 0f), size("Zigzag size", 0.3f), soft(), f("height", "Tooth height", 0f, 3f, 1f, TrackHint.HEIGHT)),
        wipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val z = (0.02f + p("size") * 0.12f) * u; val tall = p("height"); val zz = z * max(1f, tall); val span = rad * 2f + zz * 2f
            MaskFn { x, y ->
                val along = (x - cx) * ca + (y - cy) * sa; val across = -(x - cx) * sa + (y - cy) * ca
                val front = -rad - zz + f * span + z * (abs(fr(across / (z * 2f)) - 0.5f) * 2f - 0.5f) * tall
                edge(front - along, s)
            }
        },
    )
    fx(
        EffectType.WAVE_WIPE, "Wave wipe", T, "A wipe across with a rippling wave edge.",
        reveal(ang("angle", "Direction", -90f), size("Wave size", 0.3f), soft(), f("height", "Wave height", 0f, 3f, 1f, TrackHint.HEIGHT)),
        wipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val z = (0.02f + p("size") * 0.12f) * u; val tall = p("height"); val zz = z * max(1f, tall); val span = rad * 2f + zz * 2f
            MaskFn { x, y ->
                val along = (x - cx) * ca + (y - cy) * sa; val across = -(x - cx) * sa + (y - cy) * ca
                val front = -rad - zz + f * span + z * sin(TAU * (across / (z * 4f) + f)) * tall
                edge(front - along, s)
            }
        },
    )
    fx(
        EffectType.PINWHEEL_WIPE, "Pinwheel wipe", T, "Blades sweep around the center like a pinwheel.",
        reveal(n("blades", "Blades", 1, 24, 4, TrackHint.PLAIN), soft(), ch("way", "Sweep", 0, "Clockwise", "Counter-clockwise"), f("twist", "Curved blades", -1f, 1f, 0f, TrackHint.ANGLE)),
        wipe { f, s ->
            val k = i("blades"); val back = i("way") == 1; val twist = p("twist") * 3f / rad
            MaskFn { x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                val turn = turnsOf(y - cy, x - cx)
                val a = fr((if (back) 1f - turn else turn) * k + d * twist)
                edge((f - a) * d * TAU / k, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.INK_REVEAL, "Ink bloom", T, "The element blooms in like ink spreading in water.",
        reveal(size("Blot size", 0.4f), soft(0.3f), seed(), f("rough", "Ragged edge", 0f, 1.6f, 1.2f, TrackHint.NOISE)),
        wipe { f, s ->
            val ns = (0.05f + p("size") * 0.3f) * u; val rough = p("rough")
            MaskFn { x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rad
                val v = d + (fbm(x / ns, y / ns) - 0.5f) * rough
                edge((f * 2f - 0.3f - v) * rad * 0.5f, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.BRUSH_REVEAL, "Paint strokes", T, "Painted in with brush strokes, row by row, back and forth.",
        reveal(n("rows", "Strokes", 1, 12, 4, TrackHint.PLAIN), seed(), ch("dir", "Strokes run", 0, "Across", "Down")),
        wipe { f, _ ->
            val rows = i("rows"); val down = i("dir") == 1
            val top = if (down) bounds.left else bounds.top; val rh = (if (down) bounds.width() else bounds.height()) / rows
            val left = if (down) bounds.top else bounds.left; val bw = (if (down) bounds.height() else bounds.width()).coerceAtLeast(1f)
            MaskFn { px, py ->
                // the stroke's own axes: x along it, y across the strokes
                val x = if (down) py else px; val y = if (down) px else py
                val r = floor((y - top) / rh).toInt().coerceIn(0, rows - 1)
                val q = cl(f * rows - r)
                val k = cl((x - left) / bw).let { if (r % 2 == 1) 1f - it else it }
                val ragged = (noise(x / (u * 0.01f), r * 7.3f) - 0.5f) * 0.25f
                val vy = abs(fr((y - top) / rh) - 0.5f) * 2f
                val bristle = (noise(y / (u * 0.004f), r * 3.1f) - 0.5f) * 0.15f
                if (k + bristle < q * 1.1f - 0.05f && vy < 1.08f + ragged) 1f else 0f
            }
        },
    )
    fx(
        EffectType.MELT_AWAY, "Melt away", T, "Drips down and melts away, then pours back up.",
        reveal(size("Drip width", 0.3f), seed(), ch("dir", "Melts", 0, "Downward", "Upward")),
        k = warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val m = 1f - f; val dw = (0.02f + p("size") * 0.1f) * u; val bh = bounds.height() * 1.2f
            val up = i("dir") == 1
            WarpFn { x, y, o ->
                val i0 = floor(x / dw).toInt(); val fx0 = fr(x / dw)
                val d0 = hash(i0, 5); val d1 = hash(i0 + 1, 5)
                val drip = lerp(d0, d1, fx0 * fx0 * (3f - 2f * fx0))
                val off = m * bh * (0.25f + 0.75f * drip)
                o[1] = if (up) y + off else y - off
                o[2] = cl(1f - m * 1.3f + (1f - cl((if (up) bounds.bottom - y else y - bounds.top) / bh)) * 0.2f)
            }
        },
    )
    fx(
        EffectType.PIXEL_RESOLVE, "Pixel resolve", T, "Comes in as big blocks that sharpen into the element.",
        reveal(size("Start size", 0.5f), ch("shape", "Pixels", 0, "Square", "Round dots", "Diamonds"), n("steps", "Size steps (0 = smooth)", 0, 12, 0, TrackHint.PLAIN)),
        k = pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val big = (0.02f + p("size") * 0.12f) * u
            val steps = i("steps"); val shape = i("shape")
            val fs = if (steps <= 0) f else floor(f * steps) / steps
            val bs = max(1, (big * (1f - fs) * (1f - fs) + 1f).toInt())
            PassFn { src, dst ->
                if (f <= 0.001f) return@PassFn
                var y0 = 0
                while (y0 < h) {
                    var x0 = 0
                    while (x0 < w) {
                        val c = blockAvg(src, x0, y0, bs)
                        val cc = fade(c, cl(f * 1.6f))
                        for (y in y0 until min(h, y0 + bs)) for (x in x0 until min(w, x0 + bs)) {
                            if (shape != 0) {
                                val lx = abs((x + 0.5f - x0) / bs - 0.5f); val ly = abs((y + 0.5f - y0) / bs - 0.5f)
                                if (if (shape == 1) lx * lx + ly * ly > 0.25f else lx + ly > 0.501f) { dst[y * w + x] = 0; continue }
                            }
                            dst[y * w + x] = cc
                        }
                        x0 += bs
                    }
                    y0 += bs
                }
            }
        },
    )
    fx(
        EffectType.ZOOM_POP, "Zoom pop", T, "Pops in with a springy overshoot, then shrinks away.",
        reveal(ch("axis", "Grows", 0, "Both ways", "Sideways", "Upward and down"), f("bounce", "Overshoot", 0f, 3f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val (f, entering) = rev
            if (f <= 0.001f) return@draw true
            val bounce = p("bounce")
            val sc = if (!entering) f else if (bounce == 1f) easeOutBack(f) else f + (easeOutBack(f) - f) * bounce
            val axis = i("axis")
            val mx = Matrix(); mx.postScale(if (axis == 2) 1f else sc, if (axis == 1) 1f else sc, cx, cy)
            layerAt(c, p, mx, f * 2f); true
        },
        anchor = "Center",
    )
    fx(
        EffectType.SPIN_IN, "Spin in", T, "Spins in from nothing and spins back out.",
        reveal(n("turns", "Turns", -4, 4, 1, TrackHint.PLAIN), ch("axis", "Spins", 0, "Flat", "Like a coin", "Flipping over")),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val axis = i("axis")
            val mx = Matrix()
            if (axis == 0) { mx.postRotate((1f - f) * 360f * i("turns"), cx, cy); mx.postScale(f, f, cx, cy) }
            else {
                val face = cos((1f - f) * TAU * i("turns"))
                mx.postScale(if (axis == 1) f * face else f, if (axis == 2) f * face else f, cx, cy)
            }
            layerAt(c, p, mx, f * 1.5f); true
        },
        anchor = "Center",
    )
    fx(
        EffectType.UNFOLD, "Unfold", T, "Unfolds down from the top like a note opening, shading as it turns.",
        reveal(ch("from", "Unfolds from", 0, "Top", "Bottom", "Left", "Right")),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val mx = Matrix()
            val wide = 1f + (1f - f) * 0.1f
            when (i("from")) {
                1 -> mx.postScale(wide, f, cx, bounds.bottom)
                2 -> mx.postScale(f, wide, bounds.left, cy)
                3 -> mx.postScale(f, wide, bounds.right, cy)
                else -> mx.postScale(wide, f, cx, bounds.top)
            }
            val k = 0.55f + 0.45f * f
            val cf = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            layerAt(c, p, mx, 1f, cf); true
        },
    )
    fx(
        EffectType.BUBBLE_REVEAL, "Bubble reveal", T, "Bubbles swell up all over until the element is filled in.",
        reveal(size("Bubble size", 0.3f), seed(), ch("shape", "Bubble shape", 0, *SHAPE_METRICS)),
        wipe { f, s ->
            val cs = (0.04f + p("size") * 0.2f) * u; val shape = i("shape")
            MaskFn { x, y ->
                val gx = floor(x / cs).toInt(); val gy = floor(y / cs).toInt()
                var best = 0f
                for (j in -1..1) for (i in -1..1) {
                    val ix = gx + i; val iy = gy + j
                    val bx = (ix + 0.2f + 0.6f * hash(ix, iy, 1)) * cs; val by = (iy + 0.2f + 0.6f * hash(ix, iy, 2)) * cs
                    val q = cl((f * 1.5f - hash(ix, iy, 3) * 0.5f))
                    val r = q * cs * 1.1f
                    val d = shapeLen(x - bx, y - by, shape)
                    best = max(best, edge(r - d, s))
                    if (best >= 1f) return@MaskFn 1f
                }
                best
            }
        },
    )
    fx(
        EffectType.GLITCH_IN, "Glitch in", T, "Glitches in as torn, jumping strips, and glitches out again.",
        reveal(n("bands", "Strips", 4, 60, 18, TrackHint.PLAIN), seed(), ch("dir", "Strips run", 0, "Across", "Down")),
        k = warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val down = i("dir") == 1
            val bands = i("bands"); val bh = (if (down) bounds.width() else bounds.height()).coerceAtLeast(1f) / bands; val top = if (down) bounds.left else bounds.top
            val st = step(sp.coerceAtLeast(1) * 24); val m = 1f - f
            WarpFn { x, y, o ->
                val b = floor(((if (down) x else y) - top) / bh).toInt()
                if (hash(b, st, 1) > f * 1.25f) { o[2] = 0f; return@WarpFn }
                val jump = (hash(b, st, 2) - 0.5f) * m * u * 0.5f
                if (down) o[1] = y + jump else o[0] = x + jump
                o[3] = if (hash(b, st, 3) < m * 0.5f) 0.3f else 0f
            }
        },
    )
    fx(
        EffectType.CAMERA_SHUTTER, "Camera shutter", T, "An iris of blades opens to show the element, then closes.",
        reveal(n("blades", "Blades", 5, 12, 6, TrackHint.PLAIN), soft(0.05f), f("twist", "Blade turn", -3f, 3f, 0.5f, TrackHint.ANGLE)),
        wipe { f, s ->
            val k = i("blades"); val r = f * rad * 1.5f; val seg = 1f / k; val turn = (1f - f) * p("twist") * seg
            MaskFn { x, y ->
                val a = fr(turnsOf(y - cy, x - cx) + turn)
                val local = (fr(a / seg) - 0.5f) * seg * TAU
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) * cos(local)
                edge(r * cos(PIF / k) - d, s)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.CURTAINS, "Stage curtains", T, "Theater curtains part to show the element, then close.",
        reveal(n("folds", "Folds", 2, 16, 6, TrackHint.PLAIN), ch("dir", "Curtains", 0, "Part sideways", "Rise up", "Draw to the left"), f("shade", "Fold shading", 0f, 1f, 0.6f)),
        draw { c, p ->
            p.reset(); p.isFilterBitmap = true; ctx.layer.draw(c, 0f, 0f, p)
            val f = rev.first
            if (f >= 0.999f) return@draw true
            val fr0 = frame; val half = fr0.width() / 2f; val cover = half * (1f - f)
            val cc = col("color"); val dark = mix(cc, 0xFF000000.toInt(), p("shade"))
            val fw = half / i("folds")
            fill(p, cc)
            val dir = i("dir")
            if (dir != 0) {
                // one curtain over the whole frame: going up, or drawn off to the left
                val r = if (dir == 2) fr0.left + fr0.width() * (1f - f) else fr0.right
                val bottom = if (dir == 1) fr0.top + fr0.height() * (1f - f) else fr0.bottom
                val fold = if (dir == 2) fw * (0.3f + 0.7f * (1f - f)) else fw
                p.shader = LinearGradient(fr0.left, 0f, fr0.left + fold, 0f, intArrayOf(dark, cc, dark), null, Shader.TileMode.MIRROR)
                c.drawRect(fr0.left, fr0.top, r, bottom, p)
                p.shader = null
                return@draw true
            }
            for (side in 0..1) {
                val l = if (side == 0) fr0.left else fr0.right - cover
                val r = if (side == 0) fr0.left + cover else fr0.right
                if (r - l < 0.5f) continue
                p.shader = LinearGradient(l, 0f, l + fw * (0.3f + 0.7f * (1f - f)), 0f, intArrayOf(dark, cc, dark), null, Shader.TileMode.MIRROR)
                c.drawRect(l, fr0.top, r, fr0.bottom, p)
            }
            p.shader = null
            true
        },
        colors = listOf(col("color", "Curtain", 0xFFB3122E)), clip = false,
    )
    fx(
        EffectType.TV_ON_OFF, "Old TV on/off", T, "Switches on like an old TV: a bright line that opens up, and back off to a dot.",
        reveal(ch("axis", "Line", 0, "Lying", "Upright"), f("flash", "Flash", 0f, 2f, 1f)),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val sx = if (f < 0.5f) cl(f * 2f).let { 0.05f + 0.95f * it } else 1f
            val sy = if (f < 0.5f) 0.01f else 0.01f + 0.99f * cl(f * 2f - 1f)
            val upright = i("axis") == 1
            val mx = Matrix(); mx.postScale(if (upright) sy else sx, if (upright) sx else sy, cx, cy)
            val flash = p("flash")
            val k = 1f + (1f - f) * 3f * flash; val off = (1f - f) * 160f * flash
            val cf = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, off, 0f, k, 0f, 0f, off, 0f, 0f, k, 0f, off, 0f, 0f, 0f, 1f, 0f)))
            layerAt(c, p, mx, 1f, cf); true
        },
        anchor = "Center",
    )
}
