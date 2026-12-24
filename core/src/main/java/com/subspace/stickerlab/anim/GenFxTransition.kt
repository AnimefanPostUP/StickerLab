package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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
    val T = ModGroup.TRANSITION
    fx(
        ModType.HEART_WIPE, "Heart wipe", T, "A heart opens from the center to show the element, then closes.",
        reveal(soft()),
        wipe { f, s ->
            val r = f * rad * 2.1f
            MaskFn { x, y ->
                val nx = (x - cx) / r * 1.2f; val ny = -(y - cy) / r * 1.2f + 0.15f
                val q = nx * nx + ny * ny - 1f
                val v = q * q * q - nx * nx * ny * ny * ny
                edge(-v * r * 0.5f, s)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.STAR_WIPE, "Star wipe", T, "The classic star wipe, turning as it grows.",
        reveal(n("points", "Points", 3, 20, 5, TrackHint.PLAIN), soft()),
        wipe { f, s ->
            val r = f * rad * 2.6f; val pts = i("points"); val turn = (1f - f) * 0.25f
            MaskFn { x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                val a = fr((turnsOf(y - cy, x - cx) + turn) * pts)
                val lim = r * lerp(0.45f, 1f, abs(a - 0.5f) * 2f)
                edge(lim - d, s)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.DIAMOND_WIPE, "Diamond wipe", T, "A diamond growing out of the center.",
        reveal(soft()),
        wipe { f, s ->
            val r = f * rad * 2.1f
            MaskFn { x, y -> edge((r - abs(x - cx) - abs(y - cy)) * 0.7071f, s) }
        },
        anchor = "Center",
    )
    fx(
        ModType.CHECKER_WIPE, "Tile wipe", T, "Squares open on a checkerboard: one color first, then the other.",
        reveal(size("Square size", 0.3f)),
        wipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            MaskFn { x, y ->
                val ix = floor((x - cx) / cs); val iy = floor((y - cy) / cs)
                val odd = (ix + iy).toInt() and 1
                val q = cl(f * 2f - odd)
                val lx = abs(fr((x - cx) / cs) - 0.5f); val ly = abs(fr((y - cy) / cs) - 0.5f)
                if (max(lx, ly) < q * 0.5f + 0.001f) 1f else 0f
            }
        },
    )
    fx(
        ModType.TILE_POP, "Tile pop", T, "Square tiles pop in one by one, in random order.",
        reveal(
            size("Tile size", 0.3f), seed(), ch("shape", "Tile shape", 0, "Square", "Circle", "Diamond"),
            ch("order", "Order", 0, "Random", "Diagonal", "From the center", "Top to bottom"),
        ),
        wipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            val shape = i("shape"); val order = i("order")
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            MaskFn { x, y ->
                val ix = floor((x - cx) / cs).toInt(); val iy = floor((y - cy) / cs).toInt()
                val mx = cx + (ix + 0.5f) * cs; val my = cy + (iy + 0.5f) * cs
                val key = when (order) {
                    1 -> cl(((mx - bounds.left) / bw + (my - bounds.top) / bh) * 0.5f)
                    2 -> cl(sqrt((mx - cx) * (mx - cx) + (my - cy) * (my - cy)) / rad)
                    3 -> cl((my - bounds.top) / bh)
                    else -> hash(ix, iy)
                }
                val q = cl((f - key * 0.6f) / 0.4f)
                val sc = if (rev.second) easeOutBack(q) else q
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
        ModType.SPIRAL_WIPE, "Spiral wipe", T, "The element is uncovered along a spiral from the center out.",
        reveal(n("turns", "Turns", 1, 8, 3, TrackHint.PLAIN), soft()),
        wipe { f, s ->
            val k = i("turns"); val rw = rad * 1.5f / k
            MaskFn { x, y ->
                val a = turnsOf(y - cy, x - cx)
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rw
                val ring = floor(d - a)
                val key = (ring + a) / k
                edge((f * 1.05f - key) * k * rw, s * 2f)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.BARN_DOORS, "Barn doors", T, "Opens from the middle out to both sides, like barn doors.",
        reveal(ch("dir", "Opening", 0, "Sideways", "Up and down", "Diagonal", "Other diagonal"), soft()),
        wipe { f, s ->
            val dir = i("dir")
            val half = (when (dir) { 0 -> bounds.width(); 1 -> bounds.height(); else -> (bounds.width() + bounds.height()) * 0.70710678f }) * 0.5f + 2f
            MaskFn { x, y ->
                val at = when (dir) {
                    0 -> x - cx
                    1 -> y - cy
                    2 -> (x - cx + (y - cy)) * 0.70710678f
                    else -> (x - cx - (y - cy)) * 0.70710678f
                }
                edge(f * half - abs(at), s)
            }
        },
    )
    fx(
        ModType.ZIGZAG_WIPE, "Zigzag wipe", T, "A wipe across with a zigzag edge.",
        reveal(ang("angle", "Direction", 0f), size("Zigzag size", 0.3f), soft()),
        wipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val z = (0.02f + p("size") * 0.12f) * u; val span = rad * 2f + z * 2f
            MaskFn { x, y ->
                val along = (x - cx) * ca + (y - cy) * sa; val across = -(x - cx) * sa + (y - cy) * ca
                val front = -rad - z + f * span + z * (abs(fr(across / (z * 2f)) - 0.5f) * 2f - 0.5f)
                edge(front - along, s)
            }
        },
    )
    fx(
        ModType.WAVE_WIPE, "Wave wipe", T, "A wipe across with a rippling wave edge.",
        reveal(ang("angle", "Direction", -90f), size("Wave size", 0.3f), soft()),
        wipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val z = (0.02f + p("size") * 0.12f) * u; val span = rad * 2f + z * 2f
            MaskFn { x, y ->
                val along = (x - cx) * ca + (y - cy) * sa; val across = -(x - cx) * sa + (y - cy) * ca
                val front = -rad - z + f * span + z * sin(TAU * (across / (z * 4f) + f))
                edge(front - along, s)
            }
        },
    )
    fx(
        ModType.PINWHEEL_WIPE, "Pinwheel wipe", T, "Blades sweep around the center like a pinwheel.",
        reveal(n("blades", "Blades", 1, 24, 4, TrackHint.PLAIN), soft()),
        wipe { f, s ->
            val k = i("blades")
            MaskFn { x, y ->
                val a = fr(turnsOf(y - cy, x - cx) * k)
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                edge((f - a) * d * TAU / k, s)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.INK_REVEAL, "Ink bloom", T, "The element blooms in like ink spreading in water.",
        reveal(size("Blot size", 0.4f), soft(0.3f), seed()),
        wipe { f, s ->
            val ns = (0.05f + p("size") * 0.3f) * u
            MaskFn { x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rad
                val v = d + (fbm(x / ns, y / ns) - 0.5f) * 1.2f
                edge((f * 2f - 0.3f - v) * rad * 0.5f, s)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.BRUSH_REVEAL, "Paint strokes", T, "Painted in with brush strokes, row by row, back and forth.",
        reveal(n("rows", "Strokes", 1, 12, 4, TrackHint.PLAIN), seed()),
        wipe { f, _ ->
            val rows = i("rows"); val top = bounds.top; val rh = bounds.height() / rows
            val left = bounds.left; val bw = bounds.width().coerceAtLeast(1f)
            MaskFn { x, y ->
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
        ModType.MELT_AWAY, "Melt away", T, "Drips down and melts away, then pours back up.",
        reveal(size("Drip width", 0.3f), seed()),
        k = warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val m = 1f - f; val dw = (0.02f + p("size") * 0.1f) * u; val bh = bounds.height() * 1.2f
            WarpFn { x, y, o ->
                val i0 = floor(x / dw).toInt(); val fx0 = fr(x / dw)
                val d0 = hash(i0, 5); val d1 = hash(i0 + 1, 5)
                val drip = lerp(d0, d1, fx0 * fx0 * (3f - 2f * fx0))
                val off = m * bh * (0.25f + 0.75f * drip)
                o[1] = y - off
                o[2] = cl(1f - m * 1.3f + (1f - cl((y - bounds.top) / bh)) * 0.2f)
            }
        },
    )
    fx(
        ModType.PIXEL_RESOLVE, "Pixel resolve", T, "Comes in as big blocks that sharpen into the element.",
        reveal(size("Start size", 0.5f)),
        k = pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val big = (0.02f + p("size") * 0.12f) * u
            val bs = max(1, (big * (1f - f) * (1f - f) + 1f).toInt())
            PassFn { src, dst ->
                if (f <= 0.001f) return@PassFn
                var y0 = 0
                while (y0 < h) {
                    var x0 = 0
                    while (x0 < w) {
                        val c = blockAvg(src, x0, y0, bs)
                        val cc = fade(c, cl(f * 1.6f))
                        for (y in y0 until min(h, y0 + bs)) for (x in x0 until min(w, x0 + bs)) dst[y * w + x] = cc
                        x0 += bs
                    }
                    y0 += bs
                }
            }
        },
    )
    fx(
        ModType.ZOOM_POP, "Zoom pop", T, "Pops in with a springy overshoot, then shrinks away.",
        reveal(),
        draw { c, p ->
            val (f, entering) = rev
            if (f <= 0.001f) return@draw true
            val sc = if (entering) easeOutBack(f) else f
            val mx = Matrix(); mx.postScale(sc, sc, cx, cy)
            layerAt(c, p, mx, f * 2f); true
        },
        anchor = "Center",
    )
    fx(
        ModType.SPIN_IN, "Spin in", T, "Spins in from nothing and spins back out.",
        reveal(n("turns", "Turns", -4, 4, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val mx = Matrix(); mx.postRotate((1f - f) * 360f * i("turns"), cx, cy); mx.postScale(f, f, cx, cy)
            layerAt(c, p, mx, f * 1.5f); true
        },
        anchor = "Center",
    )
    fx(
        ModType.UNFOLD, "Unfold", T, "Unfolds down from the top like a note opening, shading as it turns.",
        reveal(),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val mx = Matrix(); mx.postScale(1f + (1f - f) * 0.1f, f, cx, bounds.top)
            val k = 0.55f + 0.45f * f
            val cf = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
            layerAt(c, p, mx, 1f, cf); true
        },
    )
    fx(
        ModType.BUBBLE_REVEAL, "Bubble reveal", T, "Bubbles swell up all over until the element is filled in.",
        reveal(size("Bubble size", 0.3f), seed()),
        wipe { f, s ->
            val cs = (0.04f + p("size") * 0.2f) * u
            MaskFn { x, y ->
                val gx = floor(x / cs).toInt(); val gy = floor(y / cs).toInt()
                var best = 0f
                for (j in -1..1) for (i in -1..1) {
                    val ix = gx + i; val iy = gy + j
                    val bx = (ix + 0.2f + 0.6f * hash(ix, iy, 1)) * cs; val by = (iy + 0.2f + 0.6f * hash(ix, iy, 2)) * cs
                    val q = cl((f * 1.5f - hash(ix, iy, 3) * 0.5f))
                    val r = q * cs * 1.1f
                    val d = sqrt((x - bx) * (x - bx) + (y - by) * (y - by))
                    best = max(best, edge(r - d, s))
                    if (best >= 1f) return@MaskFn 1f
                }
                best
            }
        },
    )
    fx(
        ModType.GLITCH_IN, "Glitch in", T, "Glitches in as torn, jumping strips, and glitches out again.",
        reveal(n("bands", "Strips", 4, 60, 18, TrackHint.PLAIN), seed()),
        k = warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val bands = i("bands"); val bh = bounds.height().coerceAtLeast(1f) / bands; val top = bounds.top
            val st = step(sp.coerceAtLeast(1) * 24); val m = 1f - f
            WarpFn { x, y, o ->
                val b = floor((y - top) / bh).toInt()
                if (hash(b, st, 1) > f * 1.25f) { o[2] = 0f; return@WarpFn }
                o[0] = x + (hash(b, st, 2) - 0.5f) * m * u * 0.5f
                o[3] = if (hash(b, st, 3) < m * 0.5f) 0.3f else 0f
            }
        },
    )
    fx(
        ModType.CAMERA_SHUTTER, "Camera shutter", T, "An iris of blades opens to show the element, then closes.",
        reveal(n("blades", "Blades", 5, 12, 6, TrackHint.PLAIN), soft(0.05f)),
        wipe { f, s ->
            val k = i("blades"); val r = f * rad * 1.5f; val seg = 1f / k; val turn = (1f - f) * 0.5f * seg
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
        ModType.CURTAINS, "Stage curtains", T, "Theater curtains part to show the element, then close.",
        reveal(n("folds", "Folds", 2, 16, 6, TrackHint.PLAIN)),
        draw { c, p ->
            p.reset(); p.isFilterBitmap = true; ctx.layer.draw(c, 0f, 0f, p)
            val f = rev.first
            if (f >= 0.999f) return@draw true
            val fr0 = frame; val half = fr0.width() / 2f; val cover = half * (1f - f)
            val cc = col("color"); val dark = mix(cc, 0xFF000000.toInt(), 0.6f)
            val fw = half / i("folds")
            fill(p, cc)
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
        ModType.TV_ON_OFF, "Old TV on/off", T, "Switches on like an old TV: a bright line that opens up, and back off to a dot.",
        reveal(),
        draw { c, p ->
            val f = rev.first
            if (f <= 0.001f) return@draw true
            val sx = if (f < 0.5f) cl(f * 2f).let { 0.05f + 0.95f * it } else 1f
            val sy = if (f < 0.5f) 0.01f else 0.01f + 0.99f * cl(f * 2f - 1f)
            val mx = Matrix(); mx.postScale(sx, sy, cx, cy)
            val k = 1f + (1f - f) * 3f; val off = (1f - f) * 160f
            val cf = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, off, 0f, k, 0f, 0f, off, 0f, 0f, k, 0f, off, 0f, 0f, 0f, 1f, 0f)))
            layerAt(c, p, mx, 1f, cf); true
        },
        anchor = "Center",
    )
}
