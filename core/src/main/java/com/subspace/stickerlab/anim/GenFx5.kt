package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The fifth set of effects (50): kernels for the shared engine of GenFxCore.kt, across the menu's
 * categories (color, filters, retro, art styles, outlines, light, elemental, blur, glitch, warp,
 * repeat, transitions, camera, decals, meme and the frame-filling ones of the Backgrounds tab).
 */

/** [a] laid over [b] (straight ARGB). */
private fun Gx.over(a: Int, b: Int): Int {
    val aa = A(a) / 255f
    if (aa >= 0.999f) return a
    val ba = A(b) / 255f
    if (aa <= 0.001f) return b
    val oa = aa + ba * (1f - aa)
    if (oa <= 0.001f) return 0
    val kb = ba * (1f - aa)
    return rgb((oa * 255f + 0.5f).toInt(), (rf(a) * aa + rf(b) * kb) / oa, (gf(a) * aa + gf(b) * kb) / oa, (bf(a) * aa + bf(b) * kb) / oa)
}

/** The layer drawn through a color matrix ([v] = 20 values, null = as is), moved by [mx] if given, [alpha] strong. */
private fun Gx.layerDraw(c: Canvas, p: Paint, v: FloatArray? = null, mx: Matrix? = null, alpha: Float = 1f) {
    if (v == null && mx == null && !itself) return
    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
    p.alpha = (cl(alpha) * 255).toInt()
    if (v != null) p.colorFilter = ColorMatrixColorFilter(ColorMatrix(v))
    if (mx != null) ctx.layer.draw(c, mx, p) else ctx.layer.draw(c, 0f, 0f, p)
}

/** A color matrix that tints toward [col] by [k] (keeps the shading). */
private fun Gx.tintCm(col: Int, k: Float): FloatArray {
    val r = rf(col); val g = gf(col); val b = bf(col); val q = 1f - k
    return floatArrayOf(
        q + k * 0.299f * r * 1.4f, k * 0.587f * r * 1.4f, k * 0.114f * r * 1.4f, 0f, 0f,
        k * 0.299f * g * 1.4f, q + k * 0.587f * g * 1.4f, k * 0.114f * g * 1.4f, 0f, 0f,
        k * 0.299f * b * 1.4f, k * 0.587f * b * 1.4f, q + k * 0.114f * b * 1.4f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** The average colors of the [s] px cells of [src], [sy] px high (cells across × down, row by row). */
private fun Gx.cells(src: IntArray, s: Int, sy: Int = s): Triple<IntArray, Int, Int> {
    val cw = ceil(w / s.toFloat()).toInt().coerceAtLeast(1); val chh = ceil(h / sy.toFloat()).toInt().coerceAtLeast(1)
    val out = IntArray(cw * chh)
    for (j in 0 until chh) for (i in 0 until cw) out[j * cw + i] = blockAvg(src, i * s, j * sy, s, sy)
    return Triple(out, cw, chh)
}

/** A transition mask: [make] gets the reveal (0 hidden .. 1 shown) and the soft-edge width in px. */
private fun GenReg.wipe5(make: Gx.(f: Float, s: Float) -> MaskFn) = mask {
    val f = rev.first
    when {
        f <= 0.001f -> MaskFn { _, _ -> 0f }
        f >= 0.999f -> MaskFn { _, _ -> 1f }
        else -> make(f, 0.5f + p("soft") * 0.04f * u)
    }
}

/** Pocket LCD's four shades, darkest first, for each screen (both renderers). */
internal fun lcdPalette(screen: Int): IntArray = when (screen) {
    1 -> intArrayOf(0xFF1B1D1A.toInt(), 0xFF4C5248.toInt(), 0xFF8B9380.toInt(), 0xFFC4CCB4.toInt())
    2 -> intArrayOf(0xFF2A1400.toInt(), 0xFF6B3500.toInt(), 0xFFC76A00.toInt(), 0xFFFFB000.toInt())
    3 -> intArrayOf(0xFF081A4A.toInt(), 0xFF15408C.toInt(), 0xFF3E8ED0.toInt(), 0xFFA8E4FF.toInt())
    else -> intArrayOf(0xFF0F380F.toInt(), 0xFF306230.toInt(), 0xFF8BAC0F.toInt(), 0xFF9BBC0F.toInt())
}

/** A rounded speech-style bubble ([x0]..[x1], [y0]..[y1]) with a tail to ([tx], [ty]). */
private fun bubble(path: Path, x0: Float, y0: Float, x1: Float, y1: Float, tx: Float, ty: Float, round: Float = 0.45f) {
    path.reset()
    val r = min(x1 - x0, y1 - y0) * round
    path.addRoundRect(RectF(x0, y0, x1, y1), r, r, Path.Direction.CW)
    val bx = (x0 + x1) / 2f; val tw = (x1 - x0) * 0.12f
    val tail = Path(); tail.moveTo(bx - tw, y1 - 1f); tail.lineTo(tx, ty); tail.lineTo(bx + tw, y1 - 1f); tail.close()
    path.op(tail, Path.Op.UNION)
}

fun GenReg.fifthFx() {
    val C = EffectGroup.COLOR
    val F = EffectGroup.FILTER
    val S = EffectGroup.STYLIZE
    val L = EffectGroup.LIGHT
    val D = EffectGroup.DISTORT
    val T = EffectGroup.TRANSITION
    val K = EffectGroup.CAMERA
    val O = EffectGroup.OVERLAY
    val R = EffectGroup.REACTION
    val M = EffectGroup.MEME

    // ---- color -------------------------------------------------------------------------------------
    fx(
        EffectType.INFRARED, "Infrared film", C, "False-color infrared: greens and bright parts glow pink and white, blues go dark (Pulses: the glow breathes).",
        listOf(amount(def = 0.85f), speed("Pulses", 0, 8, 0),
            ch("film", "Film", 0, "Pink", "Crimson", "Gold", "Black and white"), f("exposure", "Exposure", 0.3f, 2f, 1f, TrackHint.EXPOSURE, "×%.2f")),
        recolor {
            val film = i("film"); val e = p("exposure")
            val k = amt * (if (sp == 0) 1f else 0.6f + 0.4f * pulse())
            PixFn { c, _, _ ->
                val r = rf(c); val g = gf(c); val b = bf(c)
                val o = when (film) {
                    1 -> rgb(255, (g * 1.1f + r * 0.3f) * e, (b * 0.5f + r * 0.12f) * e, b * 0.7f * e)
                    2 -> rgb(255, (g + r * 0.3f) * e, (g * 0.75f + r * 0.15f) * e, b * 0.3f * e)
                    3 -> { val v = (g * 0.75f + r * 0.55f - b * 0.25f) * e; rgb(255, v, v, v) }
                    else -> rgb(255, (g * 1.05f + r * 0.25f) * e, (r * 0.55f + g * 0.2f) * e, (b * 0.45f + r * 0.3f) * e)
                }
                mixRgb(c, o, k)
            }
        },
    )
    fx(
        EffectType.GRADIENT_SWEEP, "Gradient sweep", C, "A two-color gradient sliding across the element, keeping its shading.",
        listOf(amount(def = 0.75f), ang(def = 30f), f("length", "Gradient length", 0.1f, 2f, 0.8f, TrackHint.WIDTH), speed("Sweeps", -6, 6, 1),
            ch("shape", "Shape", 0, "Straight", "Rings", "Fan"), f("blend", "Color blend", 0f, 1f, 1f, TrackHint.SOFTNESS)),
        recolor {
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val len = (p("length") * rad * 2f).coerceAtLeast(1f); val c1 = col("from"); val c2 = col("to")
            val shape = i("shape"); val blend = p("blend"); val turns = max(1, Math.round(2f / p("length"))); val fan = p("angle") / 360f * turns
            PixFn { c, x, y ->
                val q = fr((when (shape) {
                    1 -> sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / len
                    2 -> turnsOf(y - cy, x - cx) * turns + fan
                    else -> (x * ca + y * sa) / len
                }) - sp * t)
                var gk = if (q < 0.5f) q * 2f else 2f - q * 2f
                if (blend < 1f) gk = cl((gk - 0.5f) / max(0.02f, blend) + 0.5f)
                val g = mix(c1, c2, gk)
                val l = 0.35f + 0.9f * lum(c)
                mixRgb(c, rgb(255, rf(g) * l, gf(g) * l, bf(g) * l), amt)
            }
        },
        colors = listOf(col("from", "From", 0xFFFF5F9E), col("to", "To", 0xFF5FD3FF)),
    )
    fx(
        EffectType.BLACKLIGHT, "Blacklight", C, "Under UV light: everything deep purple, the bright parts glowing (Pulses: the lamp hums).",
        listOf(amount(def = 0.9f), speed("Pulses", 0, 8, 0)),
        recolor {
            val g = col("glow"); val dark = col("dark")
            val k = if (sp == 0) 1f else 0.75f + 0.25f * pulse()
            PixFn { c, _, _ ->
                val l = lum(c) * k
                mixRgb(c, grad3(cl(l * 1.15f), dark, g, -1), amt)
            }
        },
        colors = listOf(col("glow", "Glow", 0xFFB04DFF), col("dark", "Shadows", 0xFF12002A)),
    )
    fx(
        EffectType.PHOTO_DEVELOP, "Instant photo develop", C, "Fades in from a pale, washed-out blank like an instant photo developing (and back again, so it loops).",
        reveal(),
        recolor {
            val d = rev.first
            val pale = col("pale")
            PixFn { c, _, _ ->
                val washed = mixRgb(sat(c, 0.25f), pale, 0.55f)
                mixRgb(mixRgb(c, washed, 1f), c, sm(0.35f, 1f, d)).let { v -> mixRgb(v, pale, 1f - sm(0f, 0.45f, d)) }
            }
        },
        colors = listOf(col("pale", "Blank film", 0xFFD9DCCB)),
    )

    // ---- filters -----------------------------------------------------------------------------------
    fx(
        EffectType.CROSS_PROCESS, "Cross process", F, "Film developed in the wrong chemicals: punchy reds and greens, yellowed highlights, lifted blues.",
        listOf(amount(def = 0.8f),
            ch("look", "Chemicals", 0, "Yellow highlights", "Green cast", "Magenta cast", "Cold blue"), f("bright", "Brightness", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val look = i("look"); val br = p("bright")
            PixFn { c, _, _ ->
                val r = rf(c); val g = gf(c); val b = bf(c)
                val o = when (look) {
                    1 -> rgb(255, sm(0.1f, 1.05f, r) + br, 0.08f + sm(0f, 0.9f, g) * 0.95f + br, 0.12f + b * 0.55f + br)
                    2 -> rgb(255, 0.06f + sm(0.02f, 0.88f, r) + br, sm(0.12f, 1.1f, g) * 0.9f + br, 0.24f + b * 0.7f + br)
                    3 -> rgb(255, sm(0.1f, 1.1f, r) * 0.85f + br, sm(0.05f, 1f, g) * 0.95f + br, 0.3f + b * 0.7f + br)
                    else -> rgb(255, sm(0.08f, 0.92f, r) + br, lerp(g, sm(0.04f, 0.96f, g), 0.6f) * 1.04f + br, 0.22f + b * 0.5f + br)
                }
                mixRgb(c, o, amt)
            }
        },
    )
    fx(
        EffectType.BLEACH_BYPASS, "Bleach bypass", F, "Gritty movie look: half the color gone, contrast pushed hard.",
        listOf(amount(def = 0.8f), f("contrast", "Contrast", 1f, 2f, 1.45f, TrackHint.EXPOSURE),
            f("color", "Color left", 0f, 1f, 0.4f, TrackHint.SATURATION), f("bright", "Brightness", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val k = p("contrast"); val left = p("color"); val br = p("bright")
            PixFn { c, _, _ ->
                val d = sat(c, left)
                mixRgb(c, rgb(255, (rf(d) - 0.5f) * k + 0.5f + br, (gf(d) - 0.5f) * k + 0.5f + br, (bf(d) - 0.5f) * k + 0.5f + br), amt)
            }
        },
    )

    // ---- retro -------------------------------------------------------------------------------------
    fx(
        EffectType.POCKET_LCD, "Pocket LCD", F, "Four shades of green on a handheld console's screen, pixel grid and all.",
        listOf(size("Pixel size", 0.25f), b("grid", "Pixel grid", true), amount("Contrast", 0.5f, TrackHint.EXPOSURE), ch("screen", "Screen", 0, "Green", "Gray", "Amber", "Blue")),
        pass {
            val s = (2f + p("size") * 0.03f * u).toInt().coerceAtLeast(2)
            val pal = lcdPalette(i("screen"))
            val grid = i("grid") == 1; val gap = max(1, s / 6); val ct = 0.6f + amt * 0.8f
            PassFn { src, dst ->
                val (cellv, cw, _) = cells(src, s)
                for (y in 0 until h) for (x in 0 until w) {
                    val v = cellv[(y / s) * cw + x / s]
                    if (A(v) < 60) continue
                    val l = cl((lum(v) - 0.5f) * ct + 0.5f)
                    var o = pal[(l * 3.999f).toInt()]
                    if (grid && (x % s < gap || y % s < gap)) o = mix(o, pal[0], 0.25f)
                    dst[y * w + x] = withA(o, 255)
                }
            }
        },
    )
    fx(
        EffectType.TELETEXT, "Teletext", F, "Blocky pages of an old TV text service: big cells in eight hard colors (Blinks: some cells flash).",
        listOf(size("Cell size", 0.35f), speed("Blinks", 0, 8, 0), seed(),
            ch("look", "Colors", 0, "Eight colors", "Two own colors"), n("level", "Brightness cut", 20, 235, 120, TrackHint.PLAIN), b("apart", "Separated blocks", false)),
        pass {
            val s = (3f + p("size") * 0.05f * u).toInt().coerceAtLeast(3); val st = if (sp == 0) -1 else step(n * 2)
            val two = i("look") == 1; val lv = i("level"); val apart = i("apart") == 1; val gap = max(1, s / 5)
            val ink = withA(col("ink"), 255); val paper = withA(col("paper"), 255)
            PassFn { src, dst ->
                val (cellv, cw, chh) = cells(src, s)
                val out = IntArray(cellv.size)
                for (k in cellv.indices) {
                    val v = cellv[k]
                    if (A(v) < 100) continue
                    var o = if (two) (if (lum(v) * 255f > lv) ink else paper)
                    else (0xFF shl 24) or (if (R(v) > lv) 0xFF0000 else 0) or (if (G(v) > lv) 0xFF00 else 0) or (if (B(v) > lv) 0xFF else 0)
                    if (st >= 0 && hash(k, st) < 0.08f) o = o xor 0xFFFFFF
                    out[k] = o
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val j = y / s; val i = x / s
                    if (j >= chh) continue
                    var o = out[j * cw + i]
                    if (apart && o != 0 && (x % s < gap || y % s < gap)) o = if (two) paper else 0xFF000000.toInt()
                    dst[y * w + x] = o
                }
            }
        },
        colors = listOf(col("ink", "Text", 0xFFFFE94A), col("paper", "Page", 0xFF10207A)),
    )
    fx(
        EffectType.CRT_CURVE, "CRT tube", D, "Seen on a curved old picture tube: bulging glass, dark corners, scanlines and a rolling bar.",
        listOf(amount("Curve", 0.5f), f("lines", "Scanlines", 0f, 1f, 0.5f, TrackHint.OPACITY), speed("Rolls", 0, 6, 1),
            f("spacing", "Line spacing", 0.5f, 5f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("lines") > 0f }), f("corners", "Dark corners", 0f, 2.5f, 1f, TrackHint.OPACITY, "×%.2f"), f("bar", "Rolling bar", 0f, 4f, 1f, TrackHint.EXPOSURE, "×%.2f")),
        warp {
            val fr0 = frame; val fcx = fr0.centerX(); val fcy = fr0.centerY()
            val hw = (fr0.width() / 2f).coerceAtLeast(1f); val hh = (fr0.height() / 2f).coerceAtLeast(1f)
            val k = amt * 0.25f; val ln = p("lines") * 0.3f; val lp = max(2f, u * 0.008f) * p("spacing"); val dk = p("corners"); val bk = p("bar")
            val roll = fr(sp * t)
            WarpFn { x, y, o ->
                val nx = (x - fcx) / hw; val ny = (y - fcy) / hh
                val r2 = nx * nx + ny * ny
                val f = 1f + k * r2
                o[0] = fcx + nx * hw / f; o[1] = fcy + ny * hh / f
                val bar = if (sp == 0) 0f else bk * 0.12f * exp(-((fr((y - fr0.top) / fr0.height().coerceAtLeast(1f) - roll + 1f) - 0.5f) * 8f).let { it * it })
                o[3] = -ln * (0.5f + 0.5f * sin(PIF * y / lp)) - k * r2 * 0.6f * dk + bar
            }
        },
        clip = false,
    )

    // ---- art styles --------------------------------------------------------------------------------
    fx(
        EffectType.HEX_PIXELATE, "Hex pixels", S, "Rebuilt from flat hexagons (Breathes: the cells grow and shrink).",
        listOf(size("Hexagon size", 0.3f), speed("Breathes", 0, 6, 0),
            ch("shape", "Cells", 0, "Hexagons", "Squares", "Bricks", "Diamonds"), ang(def = 0f)),
        warp {
            val r = (1.5f + p("size") * 0.05f * u) * (if (sp == 0) 1f else 1f + 0.3f * osc(sp))
            val dx = r * 1.7320508f; val dy = r * 3f
            val shape = i("shape"); val turn = p("angle") * PIF / 180f + (if (shape == 3) PIF / 4f else 0f)
            val ca = cos(turn); val sa = sin(turn); val sq = r * 1.8f; val turned = turn != 0f
            WarpFn { x0, y0, o ->
                val x = if (turned) x0 * ca + y0 * sa else x0; val y = if (turned) y0 * ca - x0 * sa else y0
                if (shape == 0) {
                    val ax = floor(x / dx) * dx + dx / 2f; val ay = floor(y / dy) * dy + dy / 2f
                    val bx = floor((x - dx / 2f) / dx) * dx + dx; val by = floor((y - dy / 2f) / dy) * dy + dy
                    val da = (x - ax) * (x - ax) + (y - ay) * (y - ay); val db = (x - bx) * (x - bx) + (y - by) * (y - by)
                    if (da < db) { o[0] = ax; o[1] = ay } else { o[0] = bx; o[1] = by }
                } else {
                    val row = floor(y / sq); val wd = if (shape == 2) sq * 2f else sq
                    val off = if (shape == 2 && row - 2f * floor(row / 2f) > 0.5f) wd / 2f else 0f
                    o[0] = (floor((x - off) / wd) + 0.5f) * wd + off; o[1] = (row + 0.5f) * sq
                }
                if (turned) { val gx = o[0]; val gy = o[1]; o[0] = gx * ca - gy * sa; o[1] = gx * sa + gy * ca }
            }
        },
    )
    fx(
        EffectType.PAPER_CUTOUT, "Paper cutout", S, "Cut from a few layers of colored paper, with a little paper grain (Boil: the grain changes).",
        listOf(n("levels", "Paper layers", 2, 6, 4, TrackHint.PLAIN), f("grain", "Grain", 0f, 1f, 0.4f, TrackHint.NOISE), speed("Boil", 0, 12, 0),
            f("sat", "Color", 0f, 2f, 1.15f, TrackHint.SATURATION), n("grainSize", "Grain size", 1, 8, 2, TrackHint.WIDTH).copy(visible = { k -> k("grain") > 0f })),
        recolor {
            val lv = i("levels"); val gr = p("grain") * 0.07f; val st = if (sp == 0) 0 else step(n * 2)
            val hs = FloatArray(3); val sk = p("sat"); val gs = i("grainSize")
            PixFn { c, x, y ->
                hsv(c, hs)
                val v = (floor(hs[2] * lv) + 0.5f) / lv
                val o = fromHsv(hs[0], min(1f, hs[1] * sk), v, A(c))
                val g = (hash(x / gs, y / gs, st) - 0.5f) * gr
                rgb(A(c), rf(o) + g, gf(o) + g, bf(o) + g)
            }
        },
    )
    fx(
        EffectType.DOT_MATRIX, "Dot matrix", S, "A board of round dots: brighter = bigger, each in its own color (or one color).",
        listOf(size("Dot spacing", 0.3f), ch("look", "Dots", 0, "Own colors", "One color"), b("dark", "Dark board", true), ch("shape", "Shape", 0, "Round", "Square", "Diamond", "Hexagon", "Cross", "Ring", "Star", "Heart", "Triangle"),
            f("dot", "Dot size", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), b("stagger", "Staggered rows", false)) + com.subspace.stickerlab.data.ShapePicks.grid(),
        pass {
            val s = (3f + p("size") * 0.04f * u).toInt().coerceAtLeast(3); val one = i("look") == 1; val dk = i("dark") == 1
            val sx = (s * p("gridX")).toInt().coerceAtLeast(3); val sy = (s * p("gridY")).toInt().coerceAtLeast(3)
            val dc = col("color"); val board = col("board"); val ds = p("dot"); val stag = i("stagger") == 1; val shape = i("shape")
            PassFn { src, dst ->
                val (cellv, cw, _) = cells(src, sx, sy)
                for (y in 0 until h) for (x in 0 until w) {
                    val x1 = if (stag && (y / sy) % 2 == 1) min(w - 1, x + sx / 2) else x
                    val v = cellv[(y / sy) * cw + x1 / sx]
                    if (A(v) < 60) continue
                    // (as shares of the dots' own spacing, whatever the grid's)
                    val lx = (x1 % sx + 0.5f - sx * 0.5f) / s; val ly = (y % sy + 0.5f - sy * 0.5f) / s
                    val rr = (0.08f + 0.42f * sqrt(lum(v))) * ds
                    val e = sm(0.06f, -0.06f, CellShapes.sdOf(shape, lx, ly, rr))
                    val dot = if (one) dc else withA(sat(v, 1.25f), 255)
                    dst[y * w + x] = if (dk) mix(board, dot, e) else fade(dot, e)
                }
            }
        },
        colors = listOf(col("color", "Dot color", 0xFFFFB020), col("board", "Board", 0xFF101014)),
    )

    // ---- outline, glow & shadow --------------------------------------------------------------------
    fx(
        EffectType.DOUBLE_OUTLINE, "Double outline", L, "Two borders around the shape, one inside the other (Swaps: the colors trade places).",
        listOf(f("width", "Inner width", 0f, 1f, 0.3f, TrackHint.WIDTH), f("width2", "Outer width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Swaps", 0, 8, 0),
            f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), f("soft", "Soft outer edge", 0f, 1f, 0f, TrackHint.SOFTNESS),
            f("away", "Distance to the shape", 0f, 1f, 0f, TrackHint.WIDTH), n("dashes", "Dashes (0 = solid)", 0, 80, 0, TrackHint.PLAIN), n("run", "Dashes run", -8, 8, 1).copy(visible = { k -> k("dashes") > 0f })),
        pass {
            val w1 = p("width") * 0.03f * u; val w2 = p("width2") * 0.03f * u
            val gp = p("gap") * 0.03f * u; val end = w1 + gp + w2; val sf = 1f + p("soft") * w2; val aw = p("away") * 0.06f * u; val nd = i("dashes"); val run = i("run") * t
            if (w1 + w2 < 0.3f) return@pass null
            val swap = sp != 0 && step(n * 2) % 2 == 1
            val c1 = if (swap) col("outer") else col("inner"); val c2 = if (swap) col("inner") else col("outer")
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = end + 3f + aw)
                for (i in src.indices) {
                    val dd = d[i] - aw
                    val ring = when {
                        dd <= w1 -> c1
                        gp > 0f && dd <= w1 + 0.5f * gp -> fade(c1, cl(w1 + 1f - dd))
                        dd <= end + 0.5f -> fade(c2, cl((end + 1f - dd) / sf) * (if (gp > 0f) cl(dd - w1 - gp + 1f) else 1f))
                        else -> 0
                    }
                    val k = (if (aw > 0f) cl(dd + 1f) else 1f) * (if (nd > 0) dashes14(i % w + 0.5f, i / w + 0.5f, nd, run) else 1f)
                    dst[i] = over(src[i], if (k < 1f) fade(ring, k) else ring)
                }
            }
        },
        colors = listOf(col("inner", "Inner", 0xFFFFFFFF), col("outer", "Outer", 0xFF7C4DFF)), clip = false,
    )
    fx(
        EffectType.MARCHING_ANTS, "Marching ants", L, "A dashed selection border running around the shape.",
        listOf(f("width", "Width", 0f, 1f, 0.2f, TrackHint.WIDTH), size("Dash length", 0.3f), speed("Marches", -8, 8, 2), f("duty", "Dash share", 0.1f, 0.9f, 0.5f),
            f("away", "Distance to the shape", 0f, 1f, 0f, TrackHint.WIDTH), ch("way", "Dashes", 0, "Slanted stripes", "Around the shape")),
        pass {
            val wd = max(0.8f, p("width") * 0.025f * u); val per = (0.02f + p("size") * 0.08f) * u
            val c1 = col("a"); val c2 = col("b"); val duty = p("duty"); val aw = p("away") * 0.08f * u; val na = if (i("way") == 1) max(3f, floor(TAU * rad / per)) else 0f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = wd + 3f + aw)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val dd = d[i] - aw
                    val ring = if (dd > 0f && dd <= wd + 0.5f) {
                        val q = if (na > 0f) fr(turn14(x + 0.5f, y + 0.5f) * na - sp * t) else fr((x + y) / per - sp * t)
                        fade(if (q < duty) c1 else c2, cl(wd + 1f - dd))
                    } else 0
                    dst[i] = over(src[i], ring)
                }
            }
        },
        colors = listOf(col("a", "Dash", 0xFF111111), col("b", "Gap", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.OFFSET_OUTLINE, "Misprint outline", L, "Two colored silhouettes slipped out of register behind the element, like a cheap print (Jitters: they jump).",
        listOf(f("distance", "Offset", 0f, 1f, 0.35f, TrackHint.WIDTH), ang(def = 45f), speed("Jitters", 0, 12, 0),
            n("copies", "Copies on each side", 1, 5, 1, TrackHint.PLAIN), ang("between", "Angle between", 180f),
            f("fade", "Further ones fade", 0f, 1f, 0f, TrackHint.OPACITY), n("orbit", "Circles / loop", -4, 4, 0)),
        draw { c, p ->
            val d = p("distance") * 0.04f * u
            val a = Math.toRadians(p("angle").toDouble() + 360.0 * i("orbit") * t)
            var dx = cos(a).toFloat() * d; var dy = sin(a).toFloat() * d
            if (sp != 0) { val st = step(n * 2); dx *= 0.5f + hash(st, 1); dy *= 0.5f + hash(st, 2) }
            val nc = i("copies"); val th = (p("between") - 180f) * PIF / 180f; val tc = cos(th); val ts = sin(th)
            val mk = fx.alphaMask(ctx.layer, 0f)
            for (k in nc downTo 1) {
                fx.drawTinted(c, mk, -dx * k, -dy * k, col("a"), (A(col("a")) * (1f - p("fade") * (k - 0.5f) / nc)).toInt())
                fx.drawTinted(c, mk, (dx * tc - dy * ts) * k, (dx * ts + dy * tc) * k, col("b"), (A(col("b")) * (1f - p("fade") * (k - 0.5f) / nc)).toInt())
            }
            layerDraw(c, p); true
        },
        colors = listOf(col("a", "First", 0xFF00C2FF), col("b", "Second", 0xFFFF2E88)), clip = false,
    )

    // ---- light -------------------------------------------------------------------------------------
    fx(
        EffectType.SEARCHLIGHTS, "Searchlights", L, "Beams of light sweeping up from the bottom, like a movie premiere.",
        listOf(amount(def = 0.6f), n("count", "Beams", 1, 6, 3, TrackHint.PLAIN), size("Beam width", 0.3f), speed("Sweeps", 1, 6, 1),
            ch("from", "Beams from", 0, "Bottom", "Top"), f("swing", "Swing", 0f, 1f, 0.5f), b("two", "Two colors", false)),
        k = field(160) {
            val nb = i("count"); val fr0 = frame; val bw = 0.03f + p("size") * 0.12f; val cc = col("color"); val c2 = col("color2"); val two = i("two") == 1
            val top = i("from") == 1; val swing = p("swing")
            val bx = FloatArray(nb) { fr0.left + fr0.width() * (it + 0.5f) / nb }
            val ba = FloatArray(nb) { (if (top) PIF / 2f else -PIF / 2f) + swing * sin(TAU * (sp * t + it * 0.29f)) }
            val by = if (top) fr0.top else fr0.bottom
            FieldFn { x, y ->
                var v = 0f; var v2 = 0f
                for (k in 0 until nb) {
                    val dx = x - bx[k]; val dy = y - by
                    val a = kotlin.math.atan2(dy, dx) - ba[k]
                    val dist = sqrt(dx * dx + dy * dy) / fr0.height().coerceAtLeast(1f)
                    val add = exp(-(a / bw).let { it * it }) * (1f - 0.6f * cl(dist))
                    v += add
                    if (two && k % 2 == 1) v2 += add
                }
                val k = cl(v * amt)
                if (two) {
                    val f = if (v > 0f) v2 / v else 0f
                    rgb((k * 255).toInt(), lerp(rf(cc), rf(c2), f), lerp(gf(cc), gf(c2), f), lerp(bf(cc), bf(c2), f))
                } else rgb((k * 255).toInt(), rf(cc), gf(cc), bf(cc))
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFF3C4), col("color2", "Second light", 0xFF9FD8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SUNBURST, "Sunburst rays", L, "Bold rays fanning out behind the element, turning.",
        listOf(n("rays", "Rays", 4, 32, 14, TrackHint.PLAIN), size("Reach", 0.7f), amount("Opacity", 0.6f, TrackHint.OPACITY), speed("Turns (±)", -4, 4, 1),
            f("fill", "Ray width", 0.1f, 0.9f, 0.5f, TrackHint.WIDTH), f("swirl", "Swirl", -1f, 1f, 0f), b("two", "Two colors", false)),
        draw { c, p ->
            val nr = i("rays"); val rr = rad * (0.8f + p("size") * 2.2f)
            val rot = sp * t * 720f / nr
            fill(p, fade(col("color"), amt))
            val path = Path()
            val wide = p("fill") * 2f; val bend = p("swirl") * 1.2f
            fun wedge(out: Path, a0: Float, a1: Float) {
                out.moveTo(cx, cy)
                if (bend == 0f) {
                    out.lineTo(cx + rr * cos(a0), cy + rr * sin(a0)); out.lineTo(cx + rr * cos(a1), cy + rr * sin(a1))
                } else {
                    val half = rr * 0.55f
                    out.quadTo(cx + half * cos(a0), cy + half * sin(a0), cx + rr * cos(a0 + bend), cy + rr * sin(a0 + bend))
                    out.lineTo(cx + rr * cos(a1 + bend), cy + rr * sin(a1 + bend))
                    out.quadTo(cx + half * cos(a1), cy + half * sin(a1), cx, cy)
                }
                out.close()
            }
            for (k in 0 until nr) {
                val a0 = Math.toRadians((rot + k * 360f / nr).toDouble()).toFloat(); val a1 = a0 + PIF / nr * wide
                wedge(path, a0, a1)
            }
            c.drawPath(path, p)
            if (i("two") == 1) {
                fill(p, fade(col("color2"), amt)); path.reset()
                for (k in 0 until nr) {
                    val a0 = Math.toRadians((rot + k * 360f / nr).toDouble()).toFloat()
                    wedge(path, a0 + PIF / nr * wide, a0 + TAU / nr)
                }
                c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Rays", 0xFFFFC93C), col("color2", "Between rays", 0xFFFF7A3C)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    // ---- fire, ice & energy ------------------------------------------------------------------------
    fx(
        EffectType.ICE_CUBE, "Frozen in ice", L, "Stuck inside a block of ice: cold tint, frosted glass and a glint sliding by.",
        listOf(amount("Cold", 0.6f), size("Block margin", 0.3f), speed("Glints", 0, 4, 1), lineW(), lineSoft(), f("round", "Corner roundness", 0f, 3f, 1f)),
        draw { c, p ->
            val ice = col("ice"); val plain = ice == 0xFF9FE3FF.toInt()
            layerDraw(c, p, tintCm(ice, amt * 0.7f))
            val mg = rad * (0.05f + p("size") * 0.3f)
            val r = RectF(bounds.left - mg, bounds.top - mg, bounds.right + mg, bounds.bottom + mg)
            val round = p("round")
            val cr = if (round == 1f) mg + rad * 0.08f else ((mg + rad * 0.08f) * round).coerceAtMost(min(r.width(), r.height()) / 2f)
            fill(p, if (plain) 0x406EC6FF else withA(ice, 0x40)); c.drawRoundRect(r, cr, cr, p)
            stroke(p, if (plain) 0xB0E8F8FF.toInt() else withA(mix(ice, -1, 0.6f), 0xB0), max(1f, u * 0.006f)); c.drawRoundRect(r, cr, cr, p)
            stroke(p, 0x70FFFFFF, max(1f, u * 0.004f)); c.drawLine(r.left + cr, r.top + cr * 0.6f, r.left + r.width() * 0.45f, r.top + cr * 0.6f, p)
            if (sp != 0) {
                val q = fr(sp * t); val gx = lerp(r.left - r.width() * 0.3f, r.right + r.width() * 0.3f, q)
                c.save(); c.clipRect(r)
                stroke(p, 0x60FFFFFF, r.width() * 0.08f); c.drawLine(gx, r.bottom, gx + r.height() * 0.5f, r.top, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("ice", "Ice", 0xFF9FE3FF)), clip = false,
    )
    fx(
        EffectType.SMOKE_WISPS, "Smoke wisps", L, "Gray smoke curling up off the top of the element.",
        listOf(n("count", "Puffs", 2, 30, 10, TrackHint.PLAIN), size("Puff size", 0.4f), speed("Rises / loop", 1, 6, 1), seed(),
            f("wind", "Wind", -1f, 1f, 0f), f("rise", "Height", 0.3f, 2f, 1f, TrackHint.HEIGHT), f("sway", "Sway", 0f, 3f, 1f)),
        draw { c, p ->
            val s0 = rad * (0.08f + p("size") * 0.25f); val cc = col("color")
            val wind = p("wind") * rad * 1.2f; val rise = p("rise"); val sway = p("sway")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = bounds.left + bounds.width() * (0.2f + 0.6f * hash(k, 2)) + s0 * 1.5f * sway * sin(TAU * (q + hash(k, 3))) + wind * q * q
                val y = bounds.top + bounds.height() * 0.15f - q * rad * 1.3f * rise
                fill(p, fade(cc, sin(PIF * q) * 0.55f)); c.drawCircle(x, y, s0 * (0.4f + q), p)
            }
            true
        },
        colors = listOf(col("color", "Smoke", 0xFFB8B8C0)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SPARK_SHOWER, "Spark shower", L, "Hot sparks spraying out and falling, like from a grinder (put the anchor where they come from).",
        listOf(n("count", "Sparks", 5, 120, 40, TrackHint.PLAIN), f("spread", "Spread", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Bursts / loop", 1, 6, 2), seed(), lineW(), lineSoft(),
            ang("aim", "Aim", -90f), f("gravity", "Gravity", 0f, 2f, 1f), f("tail", "Streak length", 0.01f, 0.15f, 0.04f, TrackHint.WIDTH)),
        draw { c, p ->
            val src = anchorAt(0.5f, 0.85f); val sp0 = p("spread"); val L0 = rad * 1.2f
            val aim = -PIF / 2f + (p("aim") + 90f) * PIF / 180f; val gk = L0 * 1.6f * p("gravity"); val tail = p("tail")
            val hot = col("hot"); val cool = col("cool")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val ang = aim + (hash(k, 2) - 0.5f) * PIF * (0.3f + sp0 * 1.4f)
                val v = L0 * (0.6f + 0.8f * hash(k, 3))
                val x = src.x + cos(ang) * v * q; val y = src.y + sin(ang) * v * q + gk * q * q
                val px = src.x + cos(ang) * v * (q - tail); val py = src.y + sin(ang) * v * (q - tail) + gk * (q - tail) * (q - tail)
                val sc = withA(mix(hot, cool, q), ((1f - q) * 255).toInt())
                if (ownTrail(c, 8, max(2f, u * 0.012f), sc) { f, o -> val qq = q - tail * f; o.set(src.x + cos(ang) * v * qq, src.y + sin(ang) * v * qq + gk * qq * qq) }) continue
                stroke(p, sc, max(1f, u * 0.004f))
                c.drawLine(px, py, x, y, p)
            }
            true
        },
        colors = listOf(col("hot", "Hot", 0xFFFFF3B0), col("cool", "Cooling", 0xFFFF5A10)), blend = ModBlend.ADD, clip = false, anchor = "Where the sparks start",
    )

    // ---- blur & echoes -----------------------------------------------------------------------------
    fx(
        EffectType.SPIN_BLUR, "Spin blur", D, "Blurred around the anchor as if spinning fast (Pulses: the spin speeds up and slows).",
        listOf(f("amount", "Angle", 0f, 60f, 15f, TrackHint.ANGLE, "%.0f°"), speed("Pulses", 0, 8, 0),
            ch("side", "Smears", 0, "Both ways", "Clockwise", "Counterclockwise"), f("inner", "Sharp middle", 0f, 1f, 0f, TrackHint.WIDTH)),
        pass {
            val deg = amt * (if (sp == 0) 1f else pulse())
            if (deg < 0.3f) return@pass null
            val lead = when (i("side")) { 1 -> 1f; 2 -> 0f; else -> 0.5f }; val inner = p("inner") * rad
            val nS = 10; val cs = FloatArray(nS); val sn = FloatArray(nS)
            for (k in 0 until nS) { val a = Math.toRadians((deg * (k / (nS - 1f) - lead)).toDouble()); cs[k] = cos(a).toFloat(); sn[k] = sin(a).toFloat() }
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                    for (k in 0 until nS) {
                        val v = sample(src, cx + dx * cs[k] - dy * sn[k], cy + dx * sn[k] + dy * cs[k])
                        val al = A(v).toFloat(); sa += al; sr += R(v) * al; sg += G(v) * al; sb += B(v) * al
                    }
                    if (inner > 0f) {
                        // the middle stays as it is, over a soft border
                        val q = sm(inner * 0.6f, inner * 1.4f, sqrt(dx * dx + dy * dy)); val s0 = src[y * w + x]; val a0 = A(s0) * nS * (1f - q)
                        sa = sa * q + a0; sr = sr * q + R(s0) * a0; sg = sg * q + G(s0) * a0; sb = sb * q + B(s0) * a0
                    }
                    if (sa < 1f) continue
                    dst[y * w + x] = rgb((sa / nS).toInt(), sr / sa / 255f, sg / sa / 255f, sb / sa / 255f)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.DOUBLE_VISION, "Double vision", D, "Seeing double: two see-through copies drifting apart and back together.",
        listOf(f("distance", "Distance", 0f, 1f, 0.4f, TrackHint.WIDTH), ang(def = 0f), speed("Wobbles", 1, 8, 1), n("copies", "Copies", 2, 6, 2, TrackHint.PLAIN), ch("look", "Copy colors", 0, "Own", "Red and cyan")),
        draw { c, p ->
            val d = p("distance") * 0.06f * u * pulse()
            val a = Math.toRadians(p("angle").toDouble()); val dx = cos(a).toFloat() * d; val dy = sin(a).toFloat() * d
            val nc = i("copies")
            val tints = if (i("look") == 1) listOf(tintCm(col("a"), 0.85f), tintCm(col("b"), 0.85f)) else null
            if (nc == 2) {
                val m1 = Matrix(); m1.setTranslate(-dx, -dy); layerDraw(c, p, tints?.get(0), m1, 0.6f)
                val m2 = Matrix(); m2.setTranslate(dx, dy); layerDraw(c, p, tints?.get(1), m2, 0.6f)
            } else for (k in 0 until nc) {
                val ak = a.toFloat() + PIF + TAU * k / nc
                val mx = Matrix(); mx.setTranslate(cos(ak) * d, sin(ak) * d)
                layerDraw(c, p, tints?.get(k % 2), mx, 1.2f / nc)
            }
            true
        },
        colors = listOf(col("a", "Red copy", 0xFFFF3040), col("b", "Cyan copy", 0xFF20D8FF)), clip = false,
    )

    // ---- glitch ------------------------------------------------------------------------------------
    fx(
        EffectType.SIGNAL_LOSS, "Signal loss", D, "The picture breaks up: bands of static and rows torn sideways.",
        listOf(amount(def = 0.5f), speed("Glitches / loop", 1, 24, 8), seed(),
            ch("dir", "Bands", 0, "Across", "Upright"), ch("static", "Static", 0, "Gray", "Colored", "None"), f("thick", "Band width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val st = step(n); val bands = 2 + (amt * 6).toInt()
            val up = i("dir") == 1; val look = i("static"); val th = p("thick")
            val by = FloatArray(bands) { if (up) bounds.left + hash(st, it, 1) * bounds.width() else bounds.top + hash(st, it, 1) * bounds.height() }
            val bh = FloatArray(bands) { (0.01f + 0.06f * hash(st, it, 2)) * u * th }
            val shift = FloatArray(bands) { (hash(st, it, 3) - 0.5f) * 0.12f * u * amt }
            val stat = BooleanArray(bands) { look != 2 && hash(st, it, 4) < 0.5f }
            PassFn { src, dst ->
                for (y in 0 until h) {
                    var band = -1
                    for (k in 0 until bands) if (!up) if (y >= by[k] && y < by[k] + bh[k]) { band = k; break }
                    for (x in 0 until w) {
                        if (up) { band = -1; for (k in 0 until bands) if (x >= by[k] && x < by[k] + bh[k]) { band = k; break } }
                        val i = y * w + x
                        if (band < 0) { dst[i] = src[i]; continue }
                        val s = if (up) at(src, x, (y - shift[band]).toInt()) else at(src, (x - shift[band]).toInt(), y)
                        if (A(s) == 0) continue
                        dst[i] = if (stat[band]) { val g = hash(x, y, st); withA(if (look == 1) rgb(255, g, hash(x, y, st + 101), hash(x, y, st + 202)) else rgb(255, g, g, g), A(s)) } else s
                    }
                }
            }
        },
    )
    fx(
        EffectType.BIT_CRUSH, "Bit crush", D, "Colors crushed to a few bits per channel, the depth jumping around (Changes: how often).",
        listOf(n("bits", "Bits (fewest)", 1, 6, 2, TrackHint.PLAIN), amount(def = 1f), speed("Changes / loop", 0, 24, 6), seed(),
            ch("channels", "Crushes", 0, "Every color", "Brightness only", "Red", "Green", "Blue"), f("dither", "Dither", 0f, 1f, 0f, TrackHint.NOISE)),
        recolor {
            val lo = i("bits"); val b = if (sp == 0) lo else lo + (hash(step(n), 7) * (7 - lo)).toInt()
            val lv = ((1 shl b.coerceIn(1, 7)) - 1).toFloat()
            val which = i("channels"); val dt = p("dither") * 0.5f
            fun q(v: Float) = Math.round(v * lv) / lv
            PixFn { c, x, y ->
                // (a checkered push up and down before the rounding)
                val o = if (dt > 0f) ((x + y) and 1) * dt / lv - dt * 0.5f / lv else 0f
                val r = rf(c) + o; val g = gf(c) + o; val b0 = bf(c) + o
                mixRgb(c, when (which) {
                    1 -> { val l = lum(c); val k = if (l > 0.001f) q(l + o) / l else 0f; rgb(255, rf(c) * k, gf(c) * k, bf(c) * k) }
                    2 -> rgb(255, q(r), gf(c), bf(c))
                    3 -> rgb(255, rf(c), q(g), bf(c))
                    4 -> rgb(255, rf(c), gf(c), q(b0))
                    else -> rgb(255, q(r), q(g), q(b0))
                }, amt)
            }
        },
    )
    fx(
        EffectType.SCREEN_TEAR, "Screen tear", D, "The picture tears sideways along a line that jumps around, like a game without v-sync.",
        listOf(amount("Tear", 0.5f), n("tears", "Tears", 1, 4, 2, TrackHint.PLAIN), speed("Jumps / loop", 1, 24, 6), seed(), ch("dir", "Tears", 0, "Sideways", "Up and down")),
        warp {
            val st = step(n); val nt = i("tears"); val up = i("dir") == 1
            val ty = FloatArray(nt) { (if (up) bounds.left else bounds.top) + hash(st, it, 1) * (if (up) bounds.width() else bounds.height()) }.also { it.sort() }
            val off = FloatArray(nt) { (hash(st, it, 2) - 0.5f) * 0.25f * u * amt }
            WarpFn { x, y, o ->
                var s = 0f
                val v = if (up) x else y
                for (k in 0 until nt) if (v > ty[k]) s += off[k]
                if (up) o[1] = y - s else o[0] = x - s
                for (k in 0 until nt) if (abs(v - ty[k]) < 1f) o[3] = 0.25f
            }
        },
        clip = false,
    )

    // ---- warp & bend -------------------------------------------------------------------------------
    fx(
        EffectType.TWIST_3D, "3D twist", D, "Twisted around its upright axis like a ribbon: the top turns one way, the bottom the other.",
        listOf(f("amount", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Twists", 1, 8, 1), ch("axis", "Twists around", 0, "Upright axis", "Level axis"), ch("way", "Twist", 0, "To and fro", "Runs along", "Keeps turning"), f("turns", "How many twists", 0.25f, 4f, 1f, TrackHint.PLAIN, "×%.2f")),
        warp {
            val level = i("axis") == 1
            val bh = (if (level) bounds.width() else bounds.height()).coerceAtLeast(1f); val way = i("way"); val turns = p("turns")
            val k = amt * PIF * sin(TAU * sp * t) * turns
            WarpFn { x, y, o ->
                val rel = (if (level) x - cx else y - cy) / bh
                val a = when (way) { 0 -> k * rel; 1 -> amt * PIF * sin(TAU * (turns * rel - sp * t)); else -> amt * TAU * turns * rel + TAU * sp * t }
                val ca = cos(a)
                if (abs(ca) < 0.06f) { o[2] = 0f; return@WarpFn }
                if (level) o[1] = cy + (y - cy) / ca else o[0] = cx + (x - cx) / ca
                o[3] = -(1f - abs(ca)) * 0.45f
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BLACK_HOLE, "Black hole", D, "Sucked into a swirling black hole at the anchor, and spat back out.",
        listOf(amount(def = 0.7f), f("radius", "Reach", 0.2f, 2f, 1f, TrackHint.WIDTH), speed("Swallows", 1, 4, 1), f("swirl", "Swirl", -2f, 2f, 1f), f("open", "Stays open", 0f, 1f, 0f, TrackHint.WIDTH), f("core", "Core size", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("rim", "Glowing rim", 0f, 1f, 0f)),
        warp {
            val rr = p("radius") * rad * 1.3f; val q = amt * lerp(p("open"), 1f, pulse()); val swirl = p("swirl"); val core = max(0.001f, rr * 0.18f * p("core")); val rim = p("rim")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r < rr && r > 0.01f) {
                    val k = 1f - r / rr
                    val th = q * 4f * k * k * swirl
                    val sc = 1f + q * 2f * k
                    val ca = cos(th); val sa = sin(th)
                    o[0] = cx + (dx * ca - dy * sa) * sc; o[1] = cy + (dx * sa + dy * ca) * sc
                    val e = r / core
                    o[3] = -q * exp(-e * e) + (if (rim > 0f) rim * q * exp(-((e - 1.8f) * 3f).let { it * it }) else 0f)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PAPER_FOLD, "Paper fold", D, "Folds up like a paper fan or a map, then opens again (shaded in the creases).",
        listOf(n("folds", "Panels", 2, 12, 6, TrackHint.PLAIN), amount("Fold", 0.7f), speed("Folds", 1, 6, 1), ch("axis", "Panels", 0, "Side by side", "Stacked"), f("least", "Stays folded", 0f, 1f, 0f, TrackHint.WIDTH), f("shade", "Crease shading", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.2f")),
        warp {
            val np = i("folds"); val a = amt * lerp(p("least"), 1f, pulse()) * 1.35f; val shade = p("shade"); val ca = cos(a); val sa = sin(a)
            val stacked = i("axis") == 1
            val bw = (if (stacked) bounds.height() else bounds.width()).coerceAtLeast(1f); val pw = bw / np
            val left = (if (stacked) cy else cx) - bw * ca / 2f
            val start = if (stacked) bounds.top else bounds.left
            WarpFn { x, y, o ->
                val local = ((if (stacked) y else x) - left) / (pw * ca)
                if (local < 0f || local >= np) { o[2] = 0f; return@WarpFn }
                val k = floor(local); val f = local - k
                o[if (stacked) 1 else 0] = start + (k + f) * pw
                o[3] = (if (k.toInt() % 2 == 0) 0.2f else -0.3f) * sa * shade
            }
        },
        anchor = "Center", clip = false,
    )

    // ---- mirror & repeat ---------------------------------------------------------------------------
    fx(
        EffectType.CLONE_RING, "Clone ring", D, "Small copies circling around the element.",
        listOf(n("count", "Copies", 2, 12, 6, TrackHint.PLAIN), size("Copy size", 0.35f), f("radius", "Circle size", 0.3f, 2f, 1f, TrackHint.WIDTH), speed("Laps (±)", -4, 4, 1), f("flat", "Flatten ring", 0f, 1f, 0f), b("turn", "Copies turn with the ring", false)),
        draw { c, p ->
            val nc = i("count"); val sc = 0.15f + p("size") * 0.6f; val rr = rad * p("radius")
            val flat = p("flat"); val ry = rr * (1f - flat); val turn = i("turn") == 1
            fun copy(k: Int, a: Float) {
                val mx = Matrix(); mx.setScale(sc, sc, cx, cy)
                if (turn) mx.postRotate(a * 180f / PIF + 90f, cx, cy)
                mx.postTranslate(rr * cos(a), ry * sin(a))
                layerDraw(c, p, mx = mx)
            }
            // a flattened ring goes round the element: the far half is drawn behind it
            val front = ArrayList<Pair<Int, Float>>()
            for (k in 0 until nc) {
                val a = TAU * (k / nc.toFloat() + sp * t)
                if (flat > 0f && sin(a) > 0f) front += k to a else copy(k, a)
            }
            layerDraw(c, p)
            for ((k, a) in front) copy(k, a)
            true
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.STACK_COPIES, "Stacked copies", D, "A trail of tinted copies fanning out behind the element (Spreads: they slide out and back).",
        listOf(n("count", "Copies", 1, 10, 4, TrackHint.PLAIN), f("distance", "Spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), ang(def = 135f), speed("Spreads", 0, 8, 1),
            f("tint", "Tint", 0f, 1f, 0.85f), f("hueStep", "Hue step", -0.25f, 0.25f, 0.08f), f("shrink", "Shrink", -0.15f, 0.15f, 0f)),
        draw { c, p ->
            val nc = i("count"); val d = p("distance") * 0.06f * u * (if (sp == 0) 1f else pulse())
            val a = Math.toRadians(p("angle").toDouble()); val dx = cos(a).toFloat() * d; val dy = sin(a).toFloat() * d
            for (k in nc downTo 1) {
                val mx = Matrix(); val shrink = p("shrink")
                if (shrink == 0f) mx.setTranslate(dx * k, dy * k)
                else { val s = (1f - shrink * k).coerceAtLeast(0.05f); mx.setScale(s, s, cx, cy); mx.postTranslate(dx * k, dy * k) }
                layerDraw(c, p, tintCm(fromHsv(fr(hsv(col("color"), FloatArray(3))[0] + k * p("hueStep")), 0.8f, 1f), p("tint")), mx, 1f - k / (nc + 1.5f))
            }
            layerDraw(c, p); true
        },
        colors = listOf(col("color", "First tint", 0xFFFF4FA3)), clip = false,
    )

    // ---- transitions -------------------------------------------------------------------------------
    fx(
        EffectType.CLOCK_WIPE, "Clock wipe", T, "Revealed by a hand sweeping around like a clock, then hidden the same way.",
        reveal(soft(), ang("start", "Start angle", 0f), ch("way", "Hand turns", 0, "Clockwise", "Counter-clockwise", "Both ways"), n("hands", "Hands", 1, 6, 1, TrackHint.PLAIN)),
        wipe5 { f, s ->
            val start = p("start") / 360f; val way = i("way"); val hands = i("hands")
            MaskFn { x, y ->
                var a = fr(turnsOf(y - cy, x - cx) + 0.25f - start)
                val r = max(1f, sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)))
                if (way == 1) a = 1f - a
                if (hands > 1) a = fr(a * hands)
                if (way == 2) sm(-s, s, (f - min(a, 1f - a) * 2f) * TAU * r * 0.5f / hands) else sm(-s, s, (f - a) * TAU * r / hands)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.BLINDS, "Venetian blinds", T, "Slats turn open to show the element, then close again.",
        reveal(n("slats", "Slats", 2, 48, 8, TrackHint.PLAIN), ch("dir", "Slats", 0, "Across", "Upright", "Diagonal"), ch("open", "Slats open", 0, "From one side", "From the middle")),
        wipe5 { f, _ ->
            val ns = i("slats"); val dir = i("dir"); val middle = i("open") == 1; val vert = dir == 1; val diag = dir == 2
            val st = (if (diag) (bounds.width() + bounds.height()) * 0.70710678f else if (vert) bounds.width() else bounds.height()) / ns
            val o0 = if (diag) (bounds.left + bounds.top) * 0.70710678f else if (vert) bounds.left else bounds.top
            MaskFn { x, y ->
                val v = fr(((if (diag) (x + y) * 0.70710678f else if (vert) x else y) - o0) / st.coerceAtLeast(1f))
                if ((if (middle) abs(v - 0.5f) * 2f else v) < f) 1f else 0f
            }
        },
    )
    fx(
        EffectType.CIRCLE_WIPE, "Shape wipe", T, "A shape opening from the anchor to show the element, then closing.",
        reveal(soft(), ch("shape", "Shape", 0, "Circle", "Square", "Hexagon", "Triangle", "Flower"), ang("turn", "Turn", 0f), f("stretch", "Stretch", -1f, 1f, 0f)),
        wipe5 { f, s ->
            val r = f * rad * 1.8f
            val shape = i("shape")
            val rot = p("turn") * PIF / 180f; val rc = cos(rot); val rs = sin(rot); val st = p("stretch")
            val kx = 1f / (1f + max(0f, st)); val ky = 1f / (1f + max(0f, -st))
            MaskFn { x, y ->
                val qx = (x - cx) * kx; val qy = (y - cy) * ky
                val dx = qx * rc + qy * rs; val dy = qy * rc - qx * rs
                val d = when (shape) {
                    1 -> max(abs(dx), abs(dy))
                    2 -> max(abs(dx) * 0.8660254f + abs(dy) * 0.5f, abs(dy))
                    3 -> max(dy, 0.8660254f * abs(dx) - 0.5f * dy)
                    4 -> sqrt(dx * dx + dy * dy) / (0.8f + 0.2f * abs(cos(turnsOf(dy, dx) * TAU * 3f)))
                    else -> sqrt(dx * dx + dy * dy)
                }
                sm(-s, s, r - d)
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.PIXEL_SCATTER, "Pixel scatter", T, "Flies together from scattered blocks, then scatters again.",
        reveal(size("Block size", 0.2f), f("spread", "Spread", 0f, 1f, 0.6f, TrackHint.WIDTH), seed(), ch("way", "Blocks fly", 0, "Every way", "Up and down", "Sideways", "From the middle")),
        warp {
            val way = i("way"); val f = rev.first; val bs = (1f + p("size") * 0.05f * u); val spread = (1f - f) * (1f - f) * rad * (0.3f + p("spread") * 2f)
            if (f >= 0.999f) null else WarpFn { x, y, o ->
                val ix = floor(x / bs).toInt(); val iy = floor(y / bs).toInt()
                val a = TAU * hash(ix, iy, 1)
                var ux = cos(a); var uy = sin(a)
                when (way) {
                    1 -> { ux = 0f; uy = if (uy < 0f) -1f else 1f }
                    2 -> { uy = 0f; ux = if (ux < 0f) -1f else 1f }
                    3 -> {
                        // the block is read from nearer the middle, so it shows farther out
                        val mx = cx - (ix + 0.5f) * bs; val my = cy - (iy + 0.5f) * bs
                        val l = sqrt(mx * mx + my * my).coerceAtLeast(1f); ux = mx / l; uy = my / l
                    }
                }
                o[0] = x + ux * spread * hash(ix, iy, 2); o[1] = y + uy * spread * hash(ix, iy, 2)
                o[2] = sm(0f, 0.6f, f + hash(ix, iy, 3) * 0.3f)
            }
        },
        clip = false,
    )

    // ---- camera ------------------------------------------------------------------------------------
    fx(
        EffectType.BEAT_ZOOM, "Beat zoom", K, "Punches in on every beat and eases back out, like a music video.",
        listOf(amount("Punch", 0.5f), speed("Beats / loop", 1, 16, 4), f("twist", "Twist", -30f, 30f, 0f, TrackHint.ANGLE, "%.0f°"), f("snap", "Snap back", 2f, 20f, 7f), ch("beat", "Rhythm", 0, "Every beat", "Double hit", "Three and a rest", "Strong and weak"), ch("way", "Punches", 0, "In", "Out"), b("turns", "Twist to and fro", false)),
        warp {
            val b = beatNow(); val z = b[0]; val tc = b[1]; val ts = b[2]
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                o[0] = cx + (dx * tc - dy * ts) / z; o[1] = cy + (dx * ts + dy * tc) / z
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BINOCULARS, "Binoculars", K, "Looking through binoculars: two round views, black around them, swaying a little.",
        listOf(size("View size", 0.55f), amount("Darkness", 1f, TrackHint.OPACITY), speed("Sways", 0, 4, 1), f("gap", "Lens spacing", 0f, 1.4f, 0.7f, TrackHint.WIDTH)),
        k = field(220) {
            val fr0 = frame; val r = fr0.width() * (0.2f + p("size") * 0.2f)
            val sx = if (sp == 0) 0f else fr0.width() * 0.04f * osc(sp); val sy = if (sp == 0) 0f else fr0.height() * 0.03f * osc(sp, 0.25f)
            val y0 = fr0.centerY() + sy
            val gap = p("gap")
            val x1 = fr0.centerX() - r * gap + sx; val x2 = fr0.centerX() + r * gap + sx
            val around = col("color") and 0xFFFFFF
            val soft = r * 0.06f
            FieldFn { x, y ->
                val d = min(sqrt((x - x1) * (x - x1) + (y - y0) * (y - y0)), sqrt((x - x2) * (x - x2) + (y - y0) * (y - y0)))
                ((sm(r - soft, r + soft, d) * amt * 255).toInt() shl 24) or around
            }
        },
        colors = listOf(col("color", "Around", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )

    // ---- decals ------------------------------------------------------------------------------------
    fx(
        EffectType.SPEECH_BUBBLE, "Speech bubble", R, "A comic speech bubble with your text, popping up beside the head.",
        listOf(size("Bubble size", 0.5f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Bobs", 0, 4, 1), lineW(), lineSoft(),
            ch("look", "Shape", 0, "Rounded", "Square", "Thought", "Shout"), f("height", "Height", -1f, 2f, 0f), f("textSize", "Text size", 0.5f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f")),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.35f + p("size") * 0.6f)
            val sd = p("side"); val bob = if (sp == 0) 0f else s * 0.04f * osc(sp)
            val bx = hd.x + sd * s * 0.9f; val by = hd.y - s * 0.75f - s * p("height") * 0.5f + bob
            val path = Path()
            val tx = hd.x + sd * s * 0.2f; val ty = hd.y - s * 0.12f
            when (i("look")) {
                1 -> bubble(path, bx - s * 0.7f, by - s * 0.32f, bx + s * 0.7f, by + s * 0.32f, tx, ty, 0.04f)
                2 -> {
                    // an oval with small ones leading to the head
                    path.addOval(RectF(bx - s * 0.78f, by - s * 0.38f, bx + s * 0.78f, by + s * 0.38f), Path.Direction.CW)
                    for (k in 1..2) {
                        val q = k / 2f; val yy = by + s * 0.44f + (ty - by - s * 0.44f) * q; val r = s * (0.11f - 0.035f * k)
                        path.addCircle(lerp(bx, tx, q), yy, r, Path.Direction.CW)
                    }
                }
                3 -> {
                    for (k in 0 until 32) {
                        val a = TAU * k / 32f; val q = if (k % 2 == 0) 1f else 0.76f
                        val px = bx + s * 0.95f * q * cos(a); val py = by + s * 0.55f * q * sin(a)
                        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    val tail = Path(); tail.moveTo(bx - s * 0.17f, by + s * 0.3f); tail.lineTo(tx, ty); tail.lineTo(bx + s * 0.17f, by + s * 0.3f); tail.close()
                    path.op(tail, Path.Op.UNION)
                }
                else -> bubble(path, bx - s * 0.7f, by - s * 0.32f, bx + s * 0.7f, by + s * 0.32f, tx, ty)
            }
            fill(p, col("fill")); c.drawPath(path, p)
            stroke(p, col("ink"), s * 0.05f); c.drawPath(path, p)
            val txt = m.text.ifEmpty { " " }
            val ts = min(s * 0.3f, s * 2.4f / max(4, txt.length)) * p("textSize")
            text(c, p, txt, bx, by, ts, col("ink"))
            true
        },
        colors = listOf(col("fill", "Bubble", 0xFFFFFFFF), col("ink", "Ink", 0xFF141414)), blend = ModBlend.OVER, clip = false, anchor = "Head top", text = "Hi!",
    )
    fx(
        EffectType.HEART_EYES, "Heart eyes", R, "Two big hearts over the eyes, beating.",
        listOf(size("Heart size", 0.4f), f("gap", "Eye distance", 0f, 1f, 0.45f, TrackHint.WIDTH), speed("Beats", 0, 8, 2), ch("shape", "Eyes", 0, "Hearts", "Stars", "Rings")),
        draw { c, p ->
            val e = anchorAt(0.5f, 0.38f); val s = rad * (0.08f + p("size") * 0.2f) * (if (sp == 0) 1f else 1f + 0.18f * pulse())
            val g = bounds.width() * (0.1f + p("gap") * 0.3f); val path = Path(); val shape = i("shape")
            for (side in listOf(-1f, 1f)) {
                when (shape) {
                    1 -> { star(path, e.x + side * g, e.y, s * 1.2f, 5, 0.5f); fill(p, col("color")); c.drawPath(path, p) }
                    2 -> for (k in 0..2) { stroke(p, col("color"), s * 0.18f); c.drawCircle(e.x + side * g, e.y, s * (1f - 0.33f * k), p) }
                    else -> { heart(path, e.x + side * g, e.y, s); fill(p, col("color")); c.drawPath(path, p) }
                }
                fill(p, 0xAAFFFFFF.toInt()); c.drawCircle(e.x + side * g - s * 0.45f, e.y - s * 0.4f, s * 0.15f, p)
            }
            true
        },
        colors = listOf(col("color", "Hearts", 0xFFFF2D55)), blend = ModBlend.OVER, clip = false, anchor = "Between the eyes",
    )
    fx(
        EffectType.SLEEPY_ZZZ, "Sleepy Zzz", R, "Z's drifting up from the head, growing and fading.",
        listOf(n("count", "Z's", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), f("drift", "Drift sideways", -2f, 2f, 1f)),
        draw { c, p ->
            val hd = anchorAt(0.7f, 0.05f); val s = rad * (0.1f + p("size") * 0.3f); val nz = i("count")
            for (k in 0 until nz) {
                val q = fr(sp * t + k / nz.toFloat())
                text(c, p, "Z", hd.x + q * s * 1.6f * p("drift") + s * 0.2f * sin(TAU * q), hd.y - q * s * 2.2f, s * (0.5f + q * 0.7f), fade(col("color"), sin(PIF * q)), fade(0xFF1A1A2E.toInt(), sin(PIF * q)))
            }
            true
        },
        colors = listOf(col("color", "Letters", 0xFFDDE6FF)), blend = ModBlend.OVER, clip = false, anchor = "Head",
    )
    fx(
        EffectType.MUSIC_NOTES, "Music notes", R, "Little music notes bobbing up and away, as if singing or humming.",
        listOf(n("count", "Notes", 1, 10, 4, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), ch("look", "Note colors", 0, "Many colors", "One color")),
        draw { c, p ->
            val src = anchorAt(0.65f, 0.3f); val s = rad * (0.1f + p("size") * 0.25f); val nn = i("count")
            val notes = arrayOf("♪", "♫", "♬")
            for (k in 0 until nn) {
                val q = fr(sp * t + k / nn.toFloat())
                val x = src.x + q * s * (1.5f + hash(k, 1)) + s * 0.3f * sin(TAU * (2 * q + hash(k, 2)))
                val y = src.y - q * s * 3f
                val cc = if (i("look") == 1) col("color") else fromHsv(hash(k, 3), 0.6f, 1f)
                text(c, p, notes[k % 3], x, y, s * (0.7f + 0.3f * q), fade(cc, sin(PIF * q)), fade(0xFF202020.toInt(), sin(PIF * q) * 0.8f))
            }
            true
        },
        colors = listOf(col("color", "Notes", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, anchor = "Mouth",
    )
    fx(
        EffectType.PARTY_HAT, "Party hat", R, "A striped party hat with a pompom on top of the head, wobbling.",
        listOf(size("Hat size", 0.4f), ang("tilt", "Tilt", 12f), speed("Wobbles", 0, 8, 2), lineW(), lineSoft(), ch("pattern", "Pattern", 0, "Stripes", "Dots", "Bands")),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.03f); val s = rad * (0.2f + p("size") * 0.4f)
            c.save(); c.rotate(p("tilt") + (if (sp == 0) 0f else 6f * osc(sp)), hd.x, hd.y)
            val path = Path(); path.moveTo(hd.x - s * 0.45f, hd.y); path.lineTo(hd.x, hd.y - s * 1.2f); path.lineTo(hd.x + s * 0.45f, hd.y); path.close()
            fill(p, col("a")); c.drawPath(path, p)
            c.save(); c.clipPath(path)
            when (i("pattern")) {
                1 -> {
                    fill(p, col("b"))
                    for (row in 0..4) for (k in -2..2) c.drawCircle(hd.x + (k + 0.5f * (row % 2)) * s * 0.27f, hd.y - s * (0.12f + 0.24f * row), s * 0.065f, p)
                }
                2 -> {
                    stroke(p, col("b"), s * 0.1f)
                    for (k in 0..3) c.drawLine(hd.x - s, hd.y - s * (0.14f + 0.3f * k), hd.x + s, hd.y - s * (0.14f + 0.3f * k), p)
                }
                else -> {
                    stroke(p, col("b"), s * 0.12f)
                    for (k in -3..3) c.drawLine(hd.x + k * s * 0.3f - s * 0.5f, hd.y + s * 0.1f, hd.x + k * s * 0.3f + s * 0.5f, hd.y - s * 1.3f, p)
                }
            }
            c.restore()
            fill(p, 0xFFFFFFFF.toInt()); c.drawCircle(hd.x, hd.y - s * 1.2f, s * 0.13f, p)
            stroke(p, 0x40000000, s * 0.03f); c.drawPath(path, p)
            c.restore(); true
        },
        colors = listOf(col("a", "Hat", 0xFF2EC4F1), col("b", "Stripes", 0xFFFFD23F)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.CAT_EARS, "Cat ears", R, "Pointy cat ears on the head, twitching now and then.",
        listOf(size("Ear size", 0.4f), f("gap", "Ear distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Twitches", 0, 6, 2),
            ch("kind", "Ears", 0, "Cat", "Bear", "Bunny"), f("lean", "Lean outward", -30f, 60f, 10f, TrackHint.ANGLE, "%.0f°")),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.04f); val s = rad * (0.12f + p("size") * 0.3f); val kind = i("kind"); val lean = p("lean"); val g = bounds.width() * (0.12f + p("gap") * 0.25f)
            for ((ix, side) in listOf(-1f, 1f).withIndex()) {
                val tw = if (sp == 0) 0f else 14f * bump01(fr(sp * t + ix * 0.37f), 0.0f, 0.12f)
                val bx = hd.x + side * g
                c.save(); c.rotate(side * (lean + tw), bx, hd.y)
                if (kind != 0) {
                    // round or long ones, with the same inside
                    val hh = if (kind == 1) s * 0.8f else s * 1.9f; val ww = if (kind == 1) s * 0.42f else s * 0.3f; val yb = hd.y + s * 0.15f
                    fill(p, col("fur")); c.drawOval(RectF(bx - ww, yb - hh, bx + ww, yb), p)
                    fill(p, col("inner")); c.drawOval(RectF(bx - ww * 0.55f, yb - hh * 0.82f, bx + ww * 0.55f, yb - hh * 0.2f), p)
                    c.restore(); continue
                }
                val o = Path(); o.moveTo(bx - s * 0.5f, hd.y + s * 0.15f); o.lineTo(bx + side * s * 0.15f, hd.y - s * 0.95f); o.lineTo(bx + s * 0.5f, hd.y + s * 0.15f); o.close()
                fill(p, col("fur")); c.drawPath(o, p)
                val i0 = Path(); i0.moveTo(bx - s * 0.27f, hd.y + s * 0.05f); i0.lineTo(bx + side * s * 0.1f, hd.y - s * 0.6f); i0.lineTo(bx + s * 0.27f, hd.y + s * 0.05f); i0.close()
                fill(p, col("inner")); c.drawPath(i0, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("fur", "Fur", 0xFF3A3A44), col("inner", "Inside", 0xFFFF9EB5)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.TYPING_DOTS, "Typing dots", R, "A chat bubble with three dots bouncing, as if someone is typing…",
        listOf(size("Bubble size", 0.4f), speed("Bounces", 1, 8, 2), n("dots", "Dots", 2, 6, 3, TrackHint.PLAIN)),
        draw { c, p ->
            val hd = anchorAt(0.85f, 0f); val s = rad * (0.2f + p("size") * 0.4f)
            val nd = i("dots")
            val r = RectF(hd.x - s * 0.1f, hd.y - s * 0.7f, hd.x + s * 1.1f + s * 0.3f * (nd - 3), hd.y - s * 0.15f)
            fill(p, col("fill")); c.drawRoundRect(r, s * 0.28f, s * 0.28f, p)
            c.drawCircle(hd.x - s * 0.08f, hd.y - s * 0.08f, s * 0.07f, p)
            for (k in 0 until nd) {
                val ph = fr(sp * t - k * 0.15f)
                val up = bump01(ph, 0f, 0.3f)
                fill(p, mix(col("dot"), 0xFFFFFFFF.toInt(), 0.35f * (1f - up)))
                c.drawCircle(r.left + s * (0.3f + 0.3f * k), r.centerY() - up * s * 0.1f, s * 0.08f, p)
            }
            true
        },
        colors = listOf(col("fill", "Bubble", 0xFFE9E9EF), col("dot", "Dots", 0xFF6E6E7A)), blend = ModBlend.OVER, clip = false, anchor = "Beside the head",
    )
    fx(
        EffectType.LIKE_POPS, "Like pops", R, "Little hearts with a +1 popping up and floating away, like on a live stream.",
        listOf(n("count", "Likes", 1, 12, 5, TrackHint.PLAIN), size("Size", 0.35f), speed("Rises / loop", 1, 4, 1), seed(), ch("shape", "Icons", 0, "Hearts", "Stars", "Dots"), b("plus", "Show +1", true)),
        draw { c, p ->
            val src = anchorAt(0.85f, 0.85f); val s = rad * (0.06f + p("size") * 0.15f); val path = Path()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = src.x + s * 2.5f * sin(TAU * (q * (1 + k % 2) + hash(k, 2))) * q
                val y = src.y - q * rad * 1.2f
                val sc = s * (if (q < 0.1f) q / 0.1f else 1f)
                val a = if (q > 0.7f) (1f - q) / 0.3f else 1f
                when (i("shape")) {
                    1 -> star(path, x, y, sc * 1.2f, 5, 0.5f)
                    2 -> { path.reset(); path.addCircle(x, y, sc * 0.9f, Path.Direction.CW) }
                    else -> heart(path, x, y, sc)
                }
                fill(p, fade(fromHsv(0.95f + hash(k, 3) * 0.12f, 0.8f, 1f), a)); c.drawPath(path, p)
                if (k % 3 == 0 && i("plus") == 1) text(c, p, "+1", x + sc * 1.6f, y - sc, sc * 1.1f, fade(-1, a), fade(0xFF000000.toInt(), a * 0.6f))
            }
            true
        },
        blend = ModBlend.OVER, clip = false, anchor = "Where they start",
    )

    // ---- meme --------------------------------------------------------------------------------------
    fx(
        EffectType.SUBTITLES, "Subtitles", M, "Movie subtitles at the bottom of the frame, typed in word by word.",
        listOf(size("Text size", 0.4f), b("box", "Dark box", false), speed("Times / loop", 1, 4, 1), f("lift", "Raise", 0f, 1f, 0f, TrackHint.HEIGHT)),
        draw { c, p ->
            val words = m.text.split(' ').filter { it.isNotEmpty() }
            if (words.isEmpty()) return@draw false
            val q = fr(sp * t); val shown = (words.size * min(1f, q / 0.6f)).toInt().coerceIn(1, words.size)
            val line = words.take(shown).joinToString(" ")
            val fr0 = frame; val ts = fr0.width() * (0.035f + p("size") * 0.05f)
            val y = fr0.bottom - ts * 1.3f - p("lift") * (fr0.height() - ts * 2.6f)
            if (i("box") == 1) {
                p.reset(); p.textSize = ts; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
                val tw = p.measureText(line)
                fill(p, 0xAA000000.toInt()); c.drawRect(fr0.centerX() - tw / 2f - ts * 0.4f, y - ts * 0.75f, fr0.centerX() + tw / 2f + ts * 0.4f, y + ts * 0.75f, p)
            }
            text(c, p, line, fr0.centerX(), y, ts, col("color"), 0xFF000000.toInt())
            true
        },
        colors = listOf(col("color", "Text", 0xFFFFE14D)), blend = ModBlend.OVER, clip = false, text = "When the GIF hits just right",
    )
    fx(
        EffectType.HEALTH_BAR, "Health bar", M, "A game health bar over the head that drains and refills.",
        listOf(size("Bar size", 0.5f), f("low", "Lowest", 0f, 1f, 0.15f, TrackHint.WIDTH), speed("Drains", 1, 4, 1), n("parts", "Segments", 1, 10, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0f); val bw = rad * (0.6f + p("size") * 1.2f); val bh = bw * 0.12f
            val hp = lerp(1f, p("low"), sin(PIF * fr(sp * t)).let { it * it })
            val r = RectF(hd.x - bw / 2f, hd.y - bh * 2.5f, hd.x + bw / 2f, hd.y - bh * 1.5f)
            fill(p, 0xDD202024.toInt()); c.drawRoundRect(r, bh * 0.3f, bh * 0.3f, p)
            val fillC = if (hp > 0.5f) mix(0xFFFFD23F.toInt(), 0xFF3DDC5A.toInt(), (hp - 0.5f) * 2f) else mix(0xFFFF3B30.toInt(), 0xFFFFD23F.toInt(), hp * 2f)
            fill(p, fillC); c.drawRoundRect(RectF(r.left + bh * 0.15f, r.top + bh * 0.15f, r.left + bh * 0.15f + (r.width() - bh * 0.3f) * hp, r.bottom - bh * 0.15f), bh * 0.2f, bh * 0.2f, p)
            val parts = i("parts")
            for (k in 1 until parts) {
                val x = r.left + r.width() * k / parts
                fill(p, 0xDD202024.toInt()); c.drawRect(x - bh * 0.09f, r.top, x + bh * 0.09f, r.bottom, p)
            }
            text(c, p, "HP", r.left - bh * 1.1f, r.centerY(), bh * 1.1f, -1, 0xFF000000.toInt())
            true
        },
        blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )

    // ---- frame-filling (Backgrounds tab) -----------------------------------------------------------
    fx(
        EffectType.AURORA_SKY, "Northern lights", O, "Curtains of green and violet light waving across the sky, behind the element.",
        listOf(amount(def = 0.8f), f("height", "Height", 0f, 1f, 0.3f, TrackHint.HEIGHT), speed("Waves", 1, 4, 1), n("bands", "Curtains", 1, 3, 1, TrackHint.PLAIN)),
        k = field(140) {
            val fr0 = frame; val fw = fr0.width().coerceAtLeast(1f); val fh = fr0.height().coerceAtLeast(1f)
            val c1 = col("a"); val c2 = col("b"); val hy = 0.15f + p("height") * 0.5f; val bands = i("bands")
            FieldFn { x, y ->
                val nx = (x - fr0.left) / fw; val ny = (y - fr0.top) / fh
                var best = 0f; var tone = 0f
                for (j in 0 until bands) {
                    val ph = j * 0.37f
                    val wave = hy + j * 0.2f + 0.08f * sin(TAU * (nx * 1.5f + ph + sp * t)) + 0.04f * sin(TAU * (nx * 3.7f + ph - sp * t))
                    val band = exp(-((ny - wave) / 0.14f).let { it * it }) * (0.55f + 0.45f * loopNoise(nx * 6f, j * 3f, sp))
                    val curtain = 0.6f + 0.4f * sin(TAU * (nx * 9f + ph + 0.3f * sin(TAU * sp * t)))
                    val k = cl(band * curtain * amt)
                    if (j == 0 || k > best) { best = k; tone = cl((wave - ny) * 4f + 0.5f) }
                }
                withA(mix(c1, c2, tone), (best * 255).toInt())
            }
        },
        colors = listOf(col("a", "Lower", 0xFF3DFFA8), col("b", "Upper", 0xFFA05CFF)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.MONEY_RAIN, "Money rain", O, "Bank notes fluttering down all over.",
        listOf(n("count", "Notes", 3, 80, 20, TrackHint.PLAIN), size("Note size", 0.35f), speed("Falls / loop", 1, 6, 1), seed(), lineW(), lineSoft(), f("wind", "Wind", -1f, 1f, 0f)),
        draw { c, p ->
            val fr0 = frame; val s = (0.02f + p("size") * 0.05f) * u; val wind = p("wind") * fr0.width() * 0.6f
            for (k in 0 until i("count")) {
                val y = fr0.top - s * 2 + fr(sp * t + hash(k, 1)) * (fr0.height() + s * 4)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 1.5f * osc(1 + k % 2, hash(k, 3)) + wind * (fr(sp * t + hash(k, 1)) - 0.5f)
                val flip = cos(TAU * ((1 + k % 3) * t + hash(k, 4)))
                c.save(); c.rotate(360f * hash(k, 5) + 30f * osc(1, hash(k, 6)), x, y); c.scale(1f, 0.25f + 0.75f * abs(flip), x, y)
                val r = RectF(x - s, y - s * 0.5f, x + s, y + s * 0.5f)
                fill(p, col("color")); c.drawRect(r, p)
                stroke(p, mix(col("color"), 0xFF000000.toInt(), 0.4f), s * 0.06f); c.drawRect(r.left + s * 0.12f, r.top + s * 0.1f, r.right - s * 0.12f, r.bottom - s * 0.1f, p)
                fill(p, mix(col("color"), 0xFF000000.toInt(), 0.35f)); c.drawCircle(x, y, s * 0.22f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Notes", 0xFF85BB65)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.STREAMERS, "Streamers", O, "Curly party streamers twirling down.",
        listOf(n("count", "Streamers", 2, 30, 10, TrackHint.PLAIN), size("Length", 0.4f), speed("Falls / loop", 1, 6, 1), seed(), lineW(), lineSoft(), f("curl", "Curl", 0f, 3f, 1f), ch("way", "Move", 0, "Fall", "Rise")),
        draw { c, p ->
            val fr0 = frame; val len = (0.06f + p("size") * 0.15f) * u; val path = Path(); val curl = p("curl"); val rise = i("way") == 1
            for (k in 0 until i("count")) {
                val q0 = fr(sp * t + hash(k, 1))
                val y0 = fr0.top - len + (if (rise) 1f - q0 else q0) * (fr0.height() + len * 2)
                val x0 = fr0.left + hash(k, 2) * fr0.width()
                path.reset(); path.moveTo(x0, y0)
                for (j in 1..16) {
                    val q = j / 16f
                    path.lineTo(x0 + len * 0.18f * curl * sin(TAU * (q * 2.5f + (1 + k % 3) * t + hash(k, 3))), y0 - q * len)
                }
                stroke(p, fromHsv(hash(k, 4), 0.75f, 1f), max(1f, u * 0.006f)); c.drawPath(path, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FILM_STRIP, "Film strip", O, "Film edges with sprocket holes running down both sides of the frame.",
        listOf(size("Border width", 0.3f), speed("Runs (±)", -8, 8, 2), ch("sides", "Edges", 0, "Left and right", "Top and bottom")),
        draw { c, p ->
            // top and bottom: the same drawing with x and y swapped
            val flip = i("sides") == 1
            val fr0 = if (flip) RectF(frame.top, frame.left, frame.bottom, frame.right) else frame
            val bw = fr0.width() * (0.05f + p("size") * 0.08f)
            c.save()
            if (flip) c.concat(Matrix().apply { setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) })
            fill(p, col("color"))
            c.drawRect(fr0.left, fr0.top, fr0.left + bw, fr0.bottom, p); c.drawRect(fr0.right - bw, fr0.top, fr0.right, fr0.bottom, p)
            val hole = bw * 0.5f; val pitch = hole * 1.8f
            val count = ceil(fr0.height() / pitch).toInt() + 2
            // a whole number of holes per loop: the pattern repeats every pitch
            val off = fr(sp * t * max(1, count / 4)) * pitch
            fill(p, 0xFFEDEDED.toInt())
            for (k in -1 until count) {
                val y = fr0.top + k * pitch + off
                for (xx in listOf(fr0.left + bw / 2f, fr0.right - bw / 2f)) c.drawRoundRect(xx - hole / 2f, y, xx + hole / 2f, y + hole * 0.75f, hole * 0.15f, hole * 0.15f, p)
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Film", 0xFF141414)), blend = ModBlend.OVER, clip = false,
    )
}

/** A half sine from [lo] to [hi] over 0..1 (0 outside). */
private fun bump01(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

/** Beat zoom now: how close, and its twist (cos, sin). */
internal fun Gx.beatNow(): FloatArray {
    val q = fr(n * t); val k = step(n); val snap = p("snap")
    val kick = when (i("beat")) {
        1 -> max(exp(-q * snap), if (q >= 0.28f) 0.75f * exp(-(q - 0.28f) * snap) else 0f)
        2 -> if (k % 4 == 3) 0f else exp(-q * snap)
        3 -> exp(-q * snap) * (if (k % 2 == 0) 1f else 0.4f)
        else -> exp(-q * snap)
    }
    val z = 1f + amt * 0.3f * kick
    val th = p("twist") * PIF / 180f * kick * (if (i("turns") == 1 && k % 2 == 1) -1f else 1f)
    return floatArrayOf(if (i("way") == 1) 1f / z else z, cos(th), sin(th))
}
