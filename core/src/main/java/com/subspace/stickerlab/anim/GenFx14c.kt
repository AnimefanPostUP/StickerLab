package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The fourteenth set, part c (23): glitch, crafts and mosaics, print and paper, eyes and vision
 * (screen space). Helpers in GenFx14a.kt and GenFx14b.kt.
 */

/** Palette glitch: its [lv] colors on switch [st], dark to bright (own colors: moved on by one each switch). */
internal fun Gx.glitchPalette(lv: Int, st: Int): IntArray {
    val look = i("palette"); val a = col("a"); val b = col("b"); val top = max(1, lv - 1)
    return IntArray(lv) {
        if (look == 2) mix(a, b, ((it + st) % lv) / top.toFloat())
        else fromHsv(hash(st, if (look == 1) 0 else it, 3), 0.55f + 0.45f * hash(st, it, 4), 0.25f + 0.75f * it / top)
    }
}

/** Scan glitch: where its line is along the way it scans; a longer trail gets the room to leave (both renderers). */
internal fun Gx.scanAt(bh: Float): Float {
    val lo = if (i("dir") < 2) frame.top else frame.left; val len = if (i("dir") < 2) frame.height() else frame.width()
    val q = fr(n * t)
    return lo - len * 0.1f + q * len * 1.3f + q * bh * 5f * max(0f, p("tail") - 1f)
}

fun GenReg.fourteenthFxC() {
    val D = EffectGroup.DISTORT
    val S = EffectGroup.STYLIZE
    val F = EffectGroup.FILTER

    // ---- glitch --------------------------------------------------------------------------------------
    fx(
        EffectType.ZIPPER_GLITCH, "Zipper glitch", D,
        "In random bands every other line jumps left and the rest jump right, like a broken zipper.",
        listOf(amount("Shift", 0.5f), size("Band height", 0.35f), f("dense", "Bands", 0f, 1f, 0.35f), speed("Jumps / loop", 1, 24, 8), seed(),
            ch("dir", "Jumps", 0, "Sideways", "Up and down"), n("lines", "Lines together", 1, 24, 1, TrackHint.WIDTH)),
        pass {
            val bh = max(2f, (0.01f + p("size") * 0.08f) * u); val off = max(1f, amt * 0.08f * u); val dens = p("dense"); val st = step(n)
            val ln = i("lines"); val up = i("dir") == 1
            PassFn { src, dst ->
                if (up) {
                    for (x in 0 until w) {
                        val b = floor(x / bh).toInt()
                        val sh = if (hash(b, st, 1) > dens) 0 else ((if ((x / ln) and 1 == 0) 1f else -1f) * off * (0.3f + 0.7f * hash(b, st, 2))).toInt()
                        for (y in 0 until h) { val sy = y - sh; dst[y * w + x] = if (sy in 0 until h) src[sy * w + x] else 0 }
                    }
                    return@PassFn
                }
                for (y in 0 until h) {
                    val b = floor(y / bh).toInt()
                    val row = y * w
                    if (hash(b, st, 1) > dens) { System.arraycopy(src, row, dst, row, w); continue }
                    val sh = ((if ((y / ln) and 1 == 0) 1f else -1f) * off * (0.3f + 0.7f * hash(b, st, 2))).toInt()
                    for (x in 0 until w) { val sx = x - sh; dst[row + x] = if (sx in 0 until w) src[row + sx] else 0 }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.XOR_GLITCH, "Bit flip", D,
        "Blocks of the picture flip their color bits into wild striped patterns that jump around.",
        listOf(amount("Blocks", 0.5f), size("Block size", 0.4f), speed("Jumps / loop", 1, 24, 6), seed(),
            f("flat", "Block shape", 0.1f, 3f, 0.4f, TrackHint.HEIGHT, "×%.2f"), n("coarse", "Pattern size", 1, 24, 1, TrackHint.WIDTH), ch("bits", "Flips", 0, "All colors", "Red", "Green", "Blue")),
        recolor {
            val cs = max(3f, (0.03f + p("size") * 0.12f) * u); val st = step(n); val k = amt * 0.5f; val fl = p("flat"); val co = i("coarse")
            val mask = when (i("bits")) { 1 -> 0xFF0000; 2 -> 0x00FF00; 3 -> 0x0000FF; else -> 0xFFFFFF }
            PixFn { c, x, y ->
                val ci = floor(x / cs).toInt(); val cj = floor(y / (cs * fl)).toInt()
                if (hash(ci, cj, st) > k) c
                else {
                    val pat = ((((x / co) xor (y / co)) * 0x2F1F3) + st * 0x5A5A5) and mask
                    (c and 0xFF000000.toInt()) or ((c xor pat) and 0xFFFFFF)
                }
            }
        },
    )
    fx(
        EffectType.PALETTE_GLITCH, "Palette glitch", D,
        "The picture's shades snap to a wrong, random palette that keeps switching, like a broken graphics chip.",
        listOf(amount(def = 0.85f), n("levels", "Shades", 2, 8, 5, TrackHint.PLAIN), speed("Switches / loop", 1, 24, 6), seed(),
            ch("palette", "Palette", 0, "Random", "One hue", "Own two colors")),
        recolor {
            val lv = i("levels"); val st = step(n)
            val pal = glitchPalette(lv, st)
            PixFn { c, _, _ -> mixRgb(c, pal[min(lv - 1, (lum(c) * lv).toInt())], amt) }
        },
        colors = listOf(col("a", "Own, dark", 0xFF1B0F4A), col("b", "Own, bright", 0xFF5BFFC8)),
    )
    fx(
        EffectType.SCAN_GLITCH, "Scan glitch", D,
        "A bright line scans down the element and tears the rows apart as it passes, leaving jitter behind.",
        listOf(amount("Tear", 0.5f), size("Band height", 0.3f), speed("Scans / loop", 1, 6, 1), seed(),
            ch("dir", "Scans", 0, "Down", "Up", "Right", "Left"), f("tail", "Trail", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("line", "Line brightness", 0f, 1f, 0.5f, TrackHint.EXPOSURE)),
        warp {
            val fl = frame; val dir = i("dir"); val tail = p("tail"); val lb = p("line")
            val bh = max(2f, (0.01f + p("size") * 0.08f) * u); val ly = scanAt(bh)
            val lo = if (dir < 2) fl.top else fl.left; val hi = if (dir < 2) fl.bottom else fl.right; val off = max(1f, amt * 0.06f * u)
            val rh = max(1f, u * 0.004f); val st = step(n * 16)
            WarpFn { x, y, o ->
                val s = when (dir) { 0 -> y; 1 -> lo + hi - y; 2 -> x; else -> lo + hi - x }
                val d = s - ly
                if (d < -bh || d > bh * 5f * tail) return@WarpFn
                val k = if (d < 0f) 1f + d / bh else exp(-d / (bh * 1.5f * tail))
                val j = (hash(floor(s / rh).toInt(), st) - 0.5f) * 2f
                if (dir < 2) o[0] = x + j * off * k else o[1] = y + j * off * k; o[3] = if (abs(d) < rh * 1.5f) lb else 0.12f * k
            }
        },
        clip = false,
    )
    fx(
        EffectType.MIRROR_GLITCH, "Mirror glitch", D,
        "Random bands of the element suddenly show up mirrored, left for right or upside down.",
        listOf(f("dense", "Bands", 0f, 1f, 0.35f), size("Band height", 0.4f), speed("Jumps / loop", 1, 24, 6), seed(),
            ch("flip", "Mirrored", 0, "Both ways", "Left for right", "Upside down"), ch("dir", "Bands", 0, "Level", "Upright")),
        warp {
            val bh = max(2f, (0.02f + p("size") * 0.15f) * u); val dens = p("dense"); val st = step(n); val bx = bounds.centerX(); val by = bounds.centerY(); val up = i("dir") == 1; val lr = when (i("flip")) { 1 -> 2f; 2 -> -1f; else -> 0.6f }
            WarpFn { x, y, o ->
                val b = floor((if (up) x else y) / bh).toInt()
                if (hash(b, st, 5) > dens) return@WarpFn
                if (hash(b, st, 6) < lr) o[0] = if (up) 2f * (b + 0.5f) * bh - x else 2f * bx - x
                else o[1] = if (up) 2f * by - y else 2f * (b + 0.5f) * bh - y
            }
        },
        clip = false,
    )
    fx(
        EffectType.STUCK_BLOCKS, "Stuck frames", D,
        "Blocks of the picture freeze on an earlier moment, shifted and tinted, while the rest moves on.",
        listOf(n("count", "Blocks", 1, 12, 5, TrackHint.PLAIN), size("Block size", 0.4f), speed("Jumps / loop", 1, 24, 6), seed(), f("jolt", "Sideways jolt", 0f, 5f, 1f)),
        draw { c, p ->
            lay(c, p)
            val st = step(n); val b = bounds; val bs = 0.08f + p("size") * 0.3f
            val tint = ColorMatrixColorFilter(scaleCm(1.12f, 0.9f, 1.15f))
            for (k in 0 until i("count")) {
                if (hash(k, st, 1) > 0.75f) continue
                val bw = b.width() * bs * (0.6f + 0.8f * hash(k, st, 2)); val bh = b.height() * bs * 0.6f * (0.5f + hash(k, st, 3))
                val x0 = b.left + hash(k, st, 4) * (b.width() - bw); val y0 = b.top + hash(k, st, 5) * (b.height() - bh)
                c.save(); c.clipRect(x0, y0, x0 + bw, y0 + bh)
                c.drawColor(0, PorterDuff.Mode.CLEAR)
                c.translate((hash(k, st, 6) - 0.5f) * rad * 0.15f * p("jolt"), 0f)
                p.reset(); p.isFilterBitmap = true; p.colorFilter = tint
                drawAt(c, p, t - 0.05f - 0.1f * hash(k, st, 7))
                c.restore()
            }
            p.colorFilter = null; true
        },
        clip = false,
    )

    // ---- crafts & mosaics ----------------------------------------------------------------------------
    fx(
        EffectType.QUILT, "Patchwork quilt", S,
        "Sewn from square fabric patches, striped, dotted, checked or plain, each puffy and stitched around.",
        listOf(size("Patch size", 0.4f), f("pattern", "Patterns", 0f, 1f, 0.7f, TrackHint.OPACITY), seed(), b("stitch", "Stitching", true)),
        pass {
            val s = max(4, ((0.04f + p("size") * 0.12f) * u + 0.5f).toInt()); val pk = p("pattern"); val stitch = p("stitch") > 0.5f; val thread = col("thread")
            PassFn { src, dst ->
                val g = cellGrid(src, s)
                for (y in 0 until h) for (x in 0 until w) {
                    val ci = x / s; val cj = y / s
                    val avg = g.at(ci, cj)
                    if (A(avg) < 100) continue
                    val lx = (x - ci * s + 0.5f) / s; val ly = (y - cj * s + 0.5f) / s
                    val kind = (hash(ci, cj, 1) * 4f).toInt()
                    val base = withA(sat(avg, 1.15f), 255); val alt = mix(base, -1, 0.45f)
                    val pat = when (kind) {
                        1 -> if (fr(lx * 5f) < 0.5f) 1f else 0f
                        2 -> { val dx = fr(lx * 4f) - 0.5f; val dy = fr(ly * 4f) - 0.5f; if (dx * dx + dy * dy < 0.06f) 1f else 0f }
                        3 -> (if (fr(lx * 4f) < 0.5f) 0.5f else 0f) + (if (fr(ly * 4f) < 0.5f) 0.5f else 0f)
                        else -> 0f
                    }
                    var o = mix(base, alt, pat * pk)
                    val e = min(min(lx, ly), min(1f - lx, 1f - ly))
                    o = shade14(o, 0.75f + 0.3f * sm(0f, 0.25f, e))
                    if (stitch && abs(e - 0.1f) < 0.6f / s && fr((lx + ly) * 6f) < 0.55f) o = withA(thread, 255)
                    dst[y * w + x] = o
                }
            }
        },
        colors = listOf(col("thread", "Thread", 0xFFF8F4EA)),
    )
    fx(
        EffectType.TILE_MOSAIC, "Tile mosaic", S,
        "Rebuilt from small glazed square tiles set in grout, each a little lighter or darker than its neighbor.",
        listOf(size("Tile size", 0.3f), f("grout", "Grout width", 0f, 1f, 0.35f, TrackHint.WIDTH), seed(), f("vary", "Tile variation", 0f, 4f, 1f), f("bevel", "Bevel", 0f, 3f, 1f)),
        pass {
            val s = max(3, ((0.015f + p("size") * 0.06f) * u + 0.5f).toInt()); val gw = 0.04f + p("grout") * 0.2f; val grout = col("grout"); val vary = p("vary"); val bevel = p("bevel")
            val hi = 1.12f + 0.12f * (bevel - 1f); val lo = 0.85f - 0.15f * (bevel - 1f)
            PassFn { src, dst ->
                val g = cellGrid(src, s)
                for (y in 0 until h) for (x in 0 until w) {
                    val ci = x / s; val cj = y / s
                    val avg = g.at(ci, cj)
                    if (A(avg) < 100) continue
                    val lx = (x - ci * s + 0.5f) / s; val ly = (y - cj * s + 0.5f) / s
                    if (lx < gw || ly < gw || lx > 1f - gw || ly > 1f - gw) { dst[y * w + x] = withA(grout, 255); continue }
                    val v0 = 0.9f + 0.2f * hash(ci, cj, 2); val v = v0 + (v0 - 1f) * (vary - 1f)
                    val bev = if (lx < gw + 0.12f || ly < gw + 0.12f) hi else if (lx > 0.88f - gw || ly > 0.88f - gw) lo else 1f
                    dst[y * w + x] = shade14(avg, v * bev)
                }
            }
        },
        colors = listOf(col("grout", "Grout", 0xFFE6E0D4)),
    )
    fx(
        EffectType.BASKET_WEAVE, "Woven strips", S,
        "Cut into paper strips and woven over and under, each strip curving into the shade at its edges.",
        listOf(size("Strip width", 0.35f), amount("Weave depth", 0.6f), f("tint", "Cross strips", 0f, 1f, 0.3f, TrackHint.OPACITY),
            ang(label = "Turned", def = 0f), ch("weave", "Weave", 0, "Plain", "Twill"), f("edge", "Strip edges", 0f, 0.3f, 0.06f, TrackHint.WIDTH)),
        recolor {
            val s = max(3f, (0.015f + p("size") * 0.06f) * u); val tint = p("tint"); val cc = col("color"); val ed = p("edge"); val eh = if (ed == 0.06f) 0.94f else 1f - ed; val twill = i("weave") == 1
            val turned = p("angle") != 0f; val ta = p("angle") * PIF / 180f; val ca = cos(ta); val sa = sin(ta)
            PixFn { c, x0, y0 ->
                val x = if (turned) x0 * ca + y0 * sa else x0.toFloat(); val y = if (turned) y0 * ca - x0 * sa else y0.toFloat()
                val i0 = floor(x / s).toInt(); val j0 = floor(y / s).toInt()
                val lx = x / s - i0; val ly = y / s - j0
                val horiz = if (twill) ((i0 + j0) and 3) < 2 else ((i0 + j0) and 1) == 0
                val across = if (horiz) ly else lx
                val along = if (horiz) lx else ly
                var k = 1f - amt * 0.4f * (1f - sin(PIF * across)) - amt * 0.2f * (1f - sin(PIF * along))
                if (across < ed || across > eh) k *= 0.45f
                var o = shade14(c, k)
                if (!horiz) o = mixRgb(o, shade14(cc, k), tint)
                o
            }
        },
        colors = listOf(col("color", "Cross strips", 0xFFF4E3C1)),
    )
    fx(
        EffectType.PEG_LIGHTS, "Peg lights", S,
        "Made of glowing colored pegs pushed into a black board, twinkling softly.",
        listOf(size("Peg size", 0.3f), amount("Glow", 0.6f), speed("Twinkles / loop", 0, 8, 1), seed(),
            f("fill", "Peg thickness", 0.4f, 1.35f, 1f, TrackHint.WIDTH, "×%.2f"), f("lit", "Lit pegs", 0f, 1f, 1f, TrackHint.STROBE), b("own", "Own peg color", false)),
        pass {
            val s = max(4f, (0.015f + p("size") * 0.05f) * u); val board = col("board"); val hs = FloatArray(3); val pr = 0.36f * p("fill"); val lit = p("lit"); val own = i("own") == 1; val oc = col("color")
            PassFn { src, dst ->
                for (i in src.indices) if ((src[i] ushr 24) > 100) dst[i] = board
                val rows = (h / s).toInt() + 1; val cols = (w / s).toInt() + 1
                for (j in 0 until rows) for (ii in 0 until cols) {
                    val bx = (ii + 0.5f + (j and 1) * 0.5f) * s; val by = (j + 0.5f) * s * 0.88f
                    val xi = bx.toInt(); val yi = by.toInt()
                    if (!solid14(src, xi, yi)) continue
                    hsv(src[yi * w + xi], hs)
                    val on = hash(ii, j, 5) <= lit; val peg0 = if (own) oc else fromHsv(hs[0], max(0.65f, hs[1]), 1f); val peg = if (on) peg0 else shade14(peg0, 0.25f)
                    val tw = if (sp == 0) 1f else 0.7f + 0.3f * osc(n, hash(ii, j, 2))
                    val gr = s * 0.75f
                    val x0 = max(0, (bx - gr).toInt()); val x1 = min(w - 1, (bx + gr).toInt()); val y0 = max(0, (by - gr).toInt()); val y1 = min(h - 1, (by + gr).toInt())
                    if (on) for (y in y0..y1) for (x in x0..x1) {
                        val i = y * w + x
                        if ((dst[i] ushr 24) == 0) continue
                        val k = 1f - hypot(x + 0.5f - bx, y + 0.5f - by) / gr
                        if (k > 0f) dst[i] = mixRgb(dst[i], peg, k * k * amt * 0.7f * tw)
                    }
                    ball14(dst, bx, by, s * pr, if (on) mix(peg, -1, 0.25f * tw) else peg, 1f, 0.6f)
                }
            }
        },
        colors = listOf(col("board", "Board", 0xFF0B0B0E), col("color", "Pegs", 0xFFFF3FA0)),
    )
    fx(
        EffectType.BUTTON_ART, "Button mosaic", S,
        "Rebuilt from round sewing buttons, each with its rim and two or four holes, in the picture's colors.",
        listOf(size("Button size", 0.35f), f("gap", "Gap", 0f, 1f, 0.2f, TrackHint.WIDTH), seed(),
            ch("holes", "Holes", 0, "Mixed", "Two", "Four", "None"), ch("shape", "Shape", 0, "Round", "Square", "Diamond", "Hexagon"), b("cloth", "Cloth behind", false)),
        pass {
            val s = max(5, ((0.025f + p("size") * 0.07f) * u + 0.5f).toInt()); val br = s * (0.5f - p("gap") * 0.12f)
            val holes = i("holes"); val shape = i("shape"); val dk = if (shape == 2) 1.4142f else 1f; val cloth = i("cloth") == 1; val cc = withA(col("color"), 255)
            PassFn { src, dst ->
                val g = cellGrid(src, s)
                for (cj in 0 until g.ch) for (ci in 0 until g.cw) {
                    val avg = g.at(ci, cj)
                    if (A(avg) < 100) continue
                    val bx = (ci + 0.5f) * s; val by = (cj + 0.5f) * s
                    val four = when (holes) { 1 -> false; 2 -> true; else -> hash(ci, cj, 1) < 0.5f }; val rot = hash(ci, cj, 2) * PIF
                    val base = withA(avg, 255)
                    for (y in cj * s until min(h, (cj + 1) * s)) for (x in ci * s until min(w, (ci + 1) * s)) {
                        val dx = x + 0.5f - bx; val dy = y + 0.5f - by; val d = (if (shape == 0) hypot(dx, dy) else shapeLen(dx, dy, shape) * dk) / br
                        if (d >= 1f) { if (cloth) dst[y * w + x] = cc; continue }
                        var k = if (d > 0.78f) 1.1f - 0.4f * sm(0.85f, 1f, d) else 0.88f + 0.12f * (1f - d)
                        k *= 1f - 0.15f * ((dx + dy) / br)
                        val ca = cos(rot); val sa = sin(rot)
                        val rx = (dx * ca - dy * sa) / br; val ry = (dx * sa + dy * ca) / br
                        val hole = if (four) (abs(abs(rx) - 0.2f) < 0.09f && abs(abs(ry) - 0.2f) < 0.09f) else (abs(abs(rx) - 0.2f) < 0.1f && abs(ry) < 0.1f)
                        if (hole && holes != 3) k = 0.3f
                        val o = withA(shade14(base, k), ink(cl((1f - d) * br)))
                        dst[y * w + x] = if (cloth) overPx(o, cc) else o
                    }
                }
            }
        },
        colors = listOf(col("color", "Cloth", 0xFF3A4668)),
    )
    fx(
        EffectType.PIN_ART, "Pin art", S,
        "Pressed into a pin-screen toy: shiny pin heads pushed out further where the picture is bright.",
        listOf(size("Pin size", 0.3f), amount("Depth", 0.6f), speed("Waves / loop", 0, 4, 0), seed(),
            f("head", "Pin heads", 0.4f, 1.15f, 1f, TrackHint.WIDTH, "×%.2f"), b("own", "Pins in the picture's colors", false)),
        pass {
            val s = max(4, ((0.012f + p("size") * 0.04f) * u + 0.5f).toInt()); val metal = col("color"); val board = withA(col("board"), 255); val pr = 0.42f * p("head"); val own = i("own") == 1
            PassFn { src, dst ->
                for (i in src.indices) if ((src[i] ushr 24) > 100) dst[i] = board
                val g = cellGrid(src, s)
                for (cj in 0 until g.ch) for (ci in 0 until g.cw) {
                    val avg = g.at(ci, cj)
                    if (A(avg) < 100) continue
                    var hg = lum(avg)
                    if (sp != 0) hg = cl(hg + 0.15f * sin(TAU * (n * t - (ci + cj) * 0.05f)))
                    val off = hg * amt * s * 0.45f
                    val bx = (ci + 0.5f) * s - off; val by = (cj + 0.5f) * s - off
                    ball14(dst, bx + off * 0.6f + s * 0.1f, by + off * 0.6f + s * 0.1f, s * pr, 0xFF000000.toInt(), 0.35f, 0f)
                    ball14(dst, bx, by, s * pr, shade14(if (own) withA(avg, 255) else metal, 0.6f + 0.5f * hg), 1f, 0.9f)
                }
            }
        },
        colors = listOf(col("color", "Pins", 0xFFD9DCE3), col("board", "Board", 0xFF2A2B30)),
    )

    // ---- print & paper -------------------------------------------------------------------------------
    fx(
        EffectType.MIMEOGRAPH, "Ditto copy", S,
        "An old school spirit-duplicator copy: purple ink on off-white paper, unevenly inked, with a faint ghost.",
        listOf(amount("Ink", 0.75f), f("ghost", "Ghost", 0f, 1f, 0.35f, TrackHint.OPACITY), seed(),
            f("off", "Ghost offset", 0.2f, 6f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("ghost") > 0f }), f("patchy", "Patchy ink", 0f, 3f, 1f, TrackHint.NOISE, "×%.2f")),
        pass {
            val inkc = col("ink"); val paper = withA(col("paper"), 255); val pk = p("patchy"); val off = max(1, (u * 0.012f * p("off")).toInt()); val gh = p("ghost"); val sc = max(4f, u * 0.08f)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val inking = (0.7f + 0.5f * noise(x / (sc * 6f), y / sc, 3)).let { if (pk == 1f) it else max(0f, 0.95f + (it - 0.95f) * pk) }
                    val v = cl((1f - lum(s)) * 1.3f * amt * inking)
                    val gx = x - off; val gy = y - off / 2
                    val gv = if (gx >= 0 && gy >= 0 && (src[gy * w + gx] ushr 24) > 0) (1f - lum(src[gy * w + gx])) * gh * 0.35f else 0f
                    dst[i] = withA(mix(paper, inkc, cl(max(v, gv))), s ushr 24)
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF5B3FA8), col("paper", "Paper", 0xFFF3EFE6)),
    )
    fx(
        EffectType.FAX_PRINT, "Fax", S,
        "A smudgy black and white fax: rough dithered dots, stretched lines, streaks and skipped rows.",
        listOf(f("thresh", "Darkness", 0f, 1f, 0.5f, TrackHint.EXPOSURE), size("Dot size", 0.25f), speed("Glitches / loop", 0, 12, 3), seed(),
            ch("dither", "Greys", 0, "Dots", "Lines", "None"), f("faults", "Faults", 0f, 8f, 1f, TrackHint.NOISE, "×%.1f")),
        pass {
            val px = max(1, ((0.002f + p("size") * 0.01f) * u + 0.5f).toInt()); val th = 0.3f + p("thresh") * 0.4f; val st = if (sp == 0) 0 else step(n)
            val paper = col("paper"); val ink0 = col("ink"); val how = i("dither"); val fk = p("faults"); val f1 = 0.025f * fk; val f2 = 0.04f * fk; val f3 = if (fk == 1f) 0.985f else 1f - 0.015f * fk
            PassFn { src, dst ->
                for (y in 0 until h) {
                    val ry = y / (px * 2)
                    if (hash(ry, st, 3) < f1) { for (x in 0 until w) if ((src[y * w + x] ushr 24) > 0) dst[y * w + x] = withA(paper, src[y * w + x] ushr 24); continue }
                    val shift = if (hash(ry, st, 4) < f2) (u * 0.02f * hash(ry, st, 5)).toInt() else 0
                    for (x in 0 until w) {
                        val s = src[y * w + x]
                        if ((s ushr 24) == 0) continue
                        val sx = ((x - shift) / px * px).coerceIn(0, w - 1); val sy = (ry * px * 2).coerceIn(0, h - 1)
                        val l = lum(src[sy * w + sx])
                        var dark = l < th + ((when (how) { 0 -> bayer4(x / px, y / (px * 2)); 1 -> (((y / px) and 3) + 0.5f) / 4f; else -> 0.5f }) - 0.5f) * 0.35f
                        if (hash(x / px, 7) > f3) dark = true
                        dst[y * w + x] = withA(if (dark) ink0 else paper, s ushr 24)
                    }
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF151515), col("paper", "Paper", 0xFFEDEDE6)),
    )
    fx(
        EffectType.LETTERPRESS, "Letterpress", S,
        "Pressed into thick cotton paper: the shape sinks in with soft shadows and slightly patchy ink.",
        listOf(amount("Press depth", 0.6f), f("keep", "Keep colors", 0f, 1f, 0.3f, TrackHint.OPACITY), seed(),
            b("out", "Raised instead", false), f("rim", "Edge width", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("patchy", "Patchy ink", 0f, 0.7f, 0.07f, TrackHint.NOISE)),
        pass {
            val bev = max(2f, u * 0.02f * p("rim")); val dk = (if (i("out") == 1) -1f else 1f) * 0.22f; val sk = p("patchy"); val keep = p("keep"); val inkc = col("ink"); val paper = col("paper")
            PassFn { src, dst ->
                val d = inDist14(src, bev * 2f)
                for (y in 1 until h - 1) for (x in 1 until w - 1) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val gx = d[i + 1] - d[i - 1]; val gy = d[i + w] - d[i - w]
                    val shade = cl(1f - amt * dk * (gx + gy) * (1f - cl(d[i] / bev)) - amt * 0.08f)
                    val speck = if (hash(x, y, 3) < sk) 0.5f else 1f
                    val inkK = cl((1f - lum(s)) * 1.4f) * speck
                    val ink1 = mix(inkc, withA(s, 255), keep)
                    dst[i] = withA(shade14(mix(paper, ink1, inkK * 0.9f), shade * (0.97f + 0.06f * hash(x / 2, y / 2, 4))), s ushr 24)
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF1F2A44), col("paper", "Paper", 0xFFF6F1E7)),
    )
    fx(
        EffectType.COLORING_BOOK, "Coloring book", S,
        "A coloring book page: bold black lines on white paper, colored in with crayon that sloppily crosses the lines.",
        listOf(amount("Colored in", 0.7f), size("Line width", 0.3f), f("sloppy", "Sloppiness", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Boils / loop", 0, 12, 0), seed(),
            ch("fill", "Colored with", 0, "Crayon", "Cross-hatching", "Paint"), f("stroke", "Stroke size", 0.4f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val lw = max(1f, (0.003f + p("size") * 0.012f) * u); val sl = p("sloppy") * u * 0.025f; val st = if (sp == 0) 0 else step(n)
            val hsz = max(2f, u * 0.012f * p("stroke")); val how = i("fill"); val lc = col("line"); val pc = col("paper"); val sc = max(4f, u * 0.08f)
            PassFn { src, dst ->
                val d = inDist14(src, lw + 2f)
                for (y in 1 until h - 1) for (x in 1 until w - 1) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val e = max(abs(lum(src[i + 1]) - lum(src[i - 1])), abs(lum(src[i + w]) - lum(src[i - w])))
                    if (d[i] < lw || e > 0.22f) { dst[i] = withA(lc, s ushr 24); continue }
                    val ox = ((noise(x / sc, y / sc, 3 + st) - 0.5f) * 2f * sl).toInt(); val oy = ((noise(x / sc, y / sc, 9 + st) - 0.5f) * 2f * sl).toInt()
                    val cs = if (solid14(src, x + ox, y + oy)) src[(y + oy) * w + x + ox] else -1
                    val hatch = how == 2 || fr((x + y) / hsz + noise(x / sc, y / sc, 5 + st) * 2f) < (if (how == 1) 0.4f else 0.7f) ||
                        how == 1 && fr((x - y) / hsz + noise(x / sc, y / sc, 6 + st) * 2f) < 0.4f
                    val cover = fbm(x / sc, y / sc, 7) < amt * 0.85f + 0.15f
                    dst[i] = withA(if (hatch && cover && cs != -1) mix(sat(cs, 1.2f), -1, 0.15f) else pc, s ushr 24)
                }
            }
        },
        colors = listOf(col("line", "Lines", 0xFF111111), col("paper", "Paper", 0xFFFBFAF7)),
    )
    fx(
        EffectType.TORN_PAPER, "Torn-out paper", S,
        "Ripped out of a magazine: a ragged edge of white torn paper fibers around the picture.",
        listOf(size("Tear width", 0.4f), f("rough", "Roughness", 0f, 1f, 0.5f, TrackHint.NOISE), seed(),
            f("cut", "Torn away", 0f, 0.95f, 0.35f, TrackHint.WIDTH), f("fiber", "Paper fibers", 0f, 6f, 1f, TrackHint.NOISE, "×%.2f"), f("shade", "Shaded picture edge", 0f, 1f, 0f, TrackHint.OPACITY)),
        pass {
            val tw = max(2f, (0.008f + p("size") * 0.05f) * u); val sc = max(3f, u * (0.015f + 0.05f * (1f - p("rough")))); val paper = col("paper"); val cut = p("cut"); val fk = 0.08f * p("fiber"); val sd = p("shade") * 0.7f
            PassFn { src, dst ->
                val d = inDist14(src, tw * 2f + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val tear = tw * (0.4f + 1.2f * fbm(x / sc, y / sc, 3))
                    val dd = d[i]
                    dst[i] = when {
                        dd < tear * cut -> continue
                        dd < tear -> withA(shade14(paper, 1f - fk + fk * hash(x, y, 4)), s ushr 24)
                        sd > 0f && dd < tear + tw * 0.4f -> withA(shade14(s, 1f - sd * (1f - (dd - tear) / (tw * 0.4f))), s ushr 24)
                        else -> s
                    }
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFFDFCF8)),
    )

    // ---- eyes & vision (screen space) ----------------------------------------------------------------
    fx(
        EffectType.TIPSY, "Tipsy", F,
        "Everything sways and doubles up with a warm rosy tint, like after one drink too many.",
        listOf(amount(def = 0.6f), speed("Sways / loop", 1, 6, 1), f("warm", "Rosy tint", 0f, 3f, 1f), f("double", "Double vision", 0f, 1f, 0.45f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val sw = osc(n) * amt; val sw2 = osc(n, 0.3f) * amt
            val w = p("warm"); val warm = scaleCm(1f + 0.06f * w, 1f - 0.03f * w, 1f - 0.05f * w)
            lay(c, p, Matrix().apply { setRotate(sw * 3f, r.centerX(), r.centerY()); postTranslate(sw * r.width() * 0.015f, 0f) }, cm = warm)
            lay(c, p, Matrix().apply { setRotate(-sw2 * 2f, r.centerX(), r.centerY()); postTranslate(r.width() * 0.03f * amt * (0.6f + 0.4f * sw2), r.height() * 0.01f * sw) }, p("double"), warm)
            true
        },
        clip = false,
    )
    fx(
        EffectType.HYPNOTIZED, "Hypnotized", F,
        "The view twists in a slow spiral around the middle while rings of light pulse outward, as if under a spell.",
        listOf(amount("Twist", 0.5f), size("Ring size", 0.35f), speed("Swirls / loop", 1, 6, 1), f("glow", "Ring brightness", 0f, 4f, 1f)),
        warp {
            val r = scr(); val rcx = r.centerX(); val rcy = r.centerY(); val big = max(1f, hypot(r.width(), r.height()) * 0.5f)
            val glow = p("glow"); val tw = amt * 1.6f * sin(TAU * n * t); val per = max(4f, (0.04f + p("size") * 0.15f) * big)
            WarpFn { x, y, o ->
                val dx = x - rcx; val dy = y - rcy; val d = hypot(dx, dy)
                val a = tw * (1f - cl(d / big)) * (1f - cl(d / big))
                val ca = cos(a); val sa = sin(a)
                o[0] = rcx + dx * ca - dy * sa; o[1] = rcy + dx * sa + dy * ca
                o[3] = 0.12f * glow * amt * sin(TAU * (d / per - 2f * n * t)) * (1f - cl(d / big))
            }
        },
        clip = false,
    )
    fx(
        EffectType.FAINTING, "Passing out", F,
        "The view wobbles, loses its color and goes dark from the edges in, then slowly comes back.",
        listOf(hold(0.2f), speed("Faints / loop", 1, 4, 1), f("wobble", "Wobble", 0f, 3f, 1f)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val hd = p("hold"); val go = (1f - hd) / 2f
            val env = if (q < go) sm(0f, 1f, q / go) else if (q < go + hd) 1f else 1f - sm(0f, 1f, (q - go - hd) / go)
            val cm = ColorMatrix().apply { setSaturation(1f - env * 0.85f) }
            lay(c, p, Matrix().apply { setRotate(env * 5f * p("wobble") * osc(3 * n), r.centerX(), r.centerY()); postScale(1f + env * 0.05f, 1f + env * 0.05f, r.centerX(), r.centerY()) }, cm = cm)
            val big = hypot(r.width(), r.height()) * 0.55f
            val rd = max(1f, big * (1.25f - 1.15f * env))
            radGrad(p, r.centerX(), r.centerY(), rd, intArrayOf(0, 0, withA(col("color"), ink(0.6f + 0.4f * env))), floatArrayOf(0f, 0.55f, 1f))
            c.drawRect(r, p); p.shader = null
            if (rd < big) { fill(p, withA(col("color"), ink(0.6f + 0.4f * env))); c.drawPath(frameHole(r, RectF(r.centerX() - rd, r.centerY() - rd, r.centerX() + rd, r.centerY() + rd), rd), p) }
            true
        },
        colors = listOf(col("color", "Darkness", 0xFF000000)), clip = false,
    )
    fx(
        EffectType.SEEING_STARS, "Seeing stars", F,
        "Little bright stars pop and twinkle all over the view, as after a knock on the head.",
        listOf(n("count", "Stars", 3, 40, 14, TrackHint.PLAIN), size("Star size", 0.35f), speed("Pops / loop", 1, 6, 2), seed(), n("points", "Star points", 3, 9, 4, TrackHint.PLAIN), ch("layout", "Where", 0, "All over", "Circling")),
        draw { c, p ->
            val r = scr(); val s0 = min(r.width(), r.height()) * (0.015f + p("size") * 0.05f); val path = Path()
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1))
                val e = sin(PIF * q); if (e < 0.05f) continue
                val ring = i("layout") == 1; val th = TAU * (hash(k, 2) + n * t)
                val x = if (ring) r.centerX() + cos(th) * r.width() * (0.3f + 0.1f * hash(k, 3)) else r.left + hash(k, 2) * r.width()
                val y = if (ring) r.top + r.height() * (0.28f + 0.12f * sin(th)) else r.top + hash(k, 3) * r.height()
                val sz = s0 * (0.5f + hash(k, 4)) * e
                val cc = fromHsv(hash(k, 5), 0.35f, 1f)
                radGrad(p, x, y, sz * 2.5f, intArrayOf(withA(cc, ink(0.5f * e)), withA(cc, 0)))
                c.drawCircle(x, y, sz * 2.5f, p); p.shader = null
                path.reset(); star(path, x, y, sz, i("points"), 0.22f, 360f * q * 0.25f)
                fill(p, withA(mix(cc, -1, 0.6f), ink(e))); c.drawPath(path, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.ROSE_GLASSES, "Rose-tinted glasses", F,
        "Seen through rose-tinted glasses: a pink glow, dark rims at the edges and a glint sliding over the lenses.",
        listOf(amount("Tint", 0.55f), f("frame", "Rims", 0f, 1f, 0.5f, TrackHint.OPACITY), speed("Glints / loop", 0, 4, 1), ch("shape", "Lenses", 0, "Oval", "Square", "Hearts")),
        draw { c, p ->
            val r = scr(); val tc = col("color")
            lay(c, p, cm = tintMx(tc, amt))
            val lw = r.width() * 0.52f; val lh = r.height() * 0.9f
            val left = RectF(r.centerX() - lw - r.width() * 0.01f, r.centerY() - lh / 2f, r.centerX() - r.width() * 0.01f, r.centerY() + lh / 2f)
            val right = RectF(r.centerX() + r.width() * 0.01f, left.top, r.centerX() + lw + r.width() * 0.01f, left.bottom)
            val rimA = p("frame")
            val shape = i("shape")
            fun Path.lens(q: RectF) {
                when (shape) {
                    1 -> addRoundRect(q, q.width() * 0.18f, q.width() * 0.18f, Path.Direction.CW)
                    2 -> Path().also { heart(it, q.centerX(), q.centerY(), min(q.width(), q.height()) * 0.55f); addPath(it) }
                    else -> addOval(q, Path.Direction.CW)
                }
            }
            if (rimA > 0f) {
                val path = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(r.left - 4f, r.top - 4f, r.right + 4f, r.bottom + 4f, Path.Direction.CW)
                    lens(left); lens(right)
                }
                fill(p, withA(0xFF14080C.toInt(), ink(rimA))); p.maskFilter = BlurMaskFilter(max(1f, r.width() * 0.03f), BlurMaskFilter.Blur.NORMAL)
                c.drawPath(path, p); p.maskFilter = null
            }
            if (sp != 0) {
                val gx = lerp(r.left - r.width() * 0.3f, r.right + r.width() * 0.3f, fr(n * t))
                c.save(); c.clipPath(Path().apply { lens(left); lens(right) })
                linGrad(p, gx - r.width() * 0.08f, r.top, gx + r.width() * 0.08f, r.top + r.height() * 0.3f, intArrayOf(0, 0x55FFFFFF, 0))
                c.drawRect(r, p); p.shader = null; c.restore()
            }
            true
        },
        colors = listOf(col("color", "Tint", 0xFFFF8FB1)), clip = false,
    )
    fx(
        EffectType.ASTIGMATISM, "Astigmatism", F,
        "Blurry along one direction, with bright spots stretched into long streaks of light.",
        listOf(amount(def = 0.6f), ang(def = 60f), f("thresh", "Streak spots", 0f, 1f, 0.5f), speed("Turns / loop", 0, 4, 0), f("length", "Streak length", 0.3f, 3f, 1f, TrackHint.WIDTH)),
        pass {
            val a = Math.toRadians((p("angle") + if (sp == 0) 0f else 12f * osc(n)).toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
            val kk = 12; val stp = max(1f, u * 0.006f) * p("length"); val th = 0.9f - p("thresh") * 0.5f
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f; var lr = 0f; var lg = 0f; var lb = 0f
                    for (k in -kk..kk) {
                        val sx = (x + ux * k * stp).toInt(); val sy = (y + uy * k * stp).toInt()
                        if (sx !in 0 until w || sy !in 0 until h) continue
                        val s = src[sy * w + sx]; val al = (s ushr 24) / 255f
                        if (al <= 0f) continue
                        val wt = 1f / (1f + abs(k) * 0.4f)
                        sa += al * wt; sr += rf(s) * al * wt; sg += gf(s) * al * wt; sb += bf(s) * al * wt
                        val br = max(0f, lum(s) - th) * al / (1f + abs(k) * 0.15f)
                        lr += rf(s) * br; lg += gf(s) * br; lb += bf(s) * br
                    }
                    val i = y * w + x; val s = src[i]
                    var tw = 0f
                    for (k in -kk..kk) tw += 1f / (1f + abs(k) * 0.4f)
                    val ba = sa / tw
                    val k0 = amt * 0.7f
                    val oa = lerp((s ushr 24) / 255f, ba, k0)
                    val streak = amt * 0.25f
                    val la = cl(max(oa, (lr + lg + lb) * streak))
                    if (la <= 0.002f) continue
                    val pr = lerp(rf(s) * ((s ushr 24) / 255f), sr / tw, k0) + lr * streak
                    val pg = lerp(gf(s) * ((s ushr 24) / 255f), sg / tw, k0) + lg * streak
                    val pb = lerp(bf(s) * ((s ushr 24) / 255f), sb / tw, k0) + lb * streak
                    dst[i] = rgb((la * 255f + 0.5f).toInt(), pr / la, pg / la, pb / la)
                }
            }
        },
        clip = false,
    )
}
