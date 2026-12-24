package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// native pass ids (keep in step with rust/src/passes_style.rs)
private const val NP_NEON_EDGES = 102
private const val NP_NEON_TUBE = 103
private const val NP_GOLD = 104
private const val NP_BRUSHED_METAL = 105
private const val NP_PLASTIC = 106
private const val NP_CLAY = 107
private const val NP_HARD_CANDY = 108
private const val NP_GUMMY = 109
private const val NP_WOOD = 110
private const val NP_MARBLE = 111
private const val NP_FELT = 112
private const val NP_LEATHER = 113
private const val NP_PUFFY = 114
private const val NP_WET_GLOSS = 115
private const val NP_SOAP_BUBBLE = 116
private const val NP_CROSS_STITCH = 117
private const val NP_TOY_BRICKS = 118
private const val NP_KNIT = 119
private const val NP_POINTILLISM = 120
private const val NP_BRUSH_STROKES = 121
private const val NP_CMYK_HALFTONE = 122
private const val NP_STIPPLE = 123
private const val NP_PIXEL_ART = 124
private const val NP_POP_QUAD = 125
private const val NP_LOW_POLY = 126
private const val NP_RUBBER_STAMP = 127
private const val NP_BLUEPRINT = 128
private const val NP_CHALK = 129
private const val NP_CONTOUR_LINES = 130
private const val NP_INK_WASH = 131

/** The average color of every [s] × [s] block (row by row, [cellsW] blocks across). */
private fun Gx.cellsOf(src: IntArray, s: Int): IntArray {
    val gw = (w + s - 1) / s; val gh = (h + s - 1) / s
    return IntArray(gw * gh) { k -> blockAvg(src, (k % gw) * s, (k / gw) * s, s) }
}

private fun Gx.cellsW(s: Int) = (w + s - 1) / s

/** Cell size in pixels from the "size" slider ([lo]..[hi] of the unit). */
private fun Gx.cellPx(lo: Float, hi: Float, min: Int = 3) = max(min, ((lo + p("size") * (hi - lo)) * u).roundToInt())

/** Stylize effects of the fourth set. */
fun GenReg.stylizeFx() {
    val S = ModGroup.STYLIZE
    fx(
        ModType.CROSS_STITCH, "Cross-stitch", S, "Embroidered in little crosses on fabric (Stitch in / out: the crosses appear one by one).",
        listOf(size("Stitch size", 0.3f), speed("Stitch in / out", 0, 4, 0), seed()),
        pass {
            val s = cellPx(0.008f, 0.05f, 4); val fab = col("fabric")
            val shown = if (sp == 0) 2f else rev.first * 1.05f
            NativePass(NP_CROSS_STITCH, intArrayOf(s, fab, seed), floatArrayOf(shown)) { src, dst ->
                val cells = cellsOf(src, s); val gw = cellsW(s)
                for (y in 0 until h) for (x in 0 until w) {
                    val ix = x / s; val iy = y / s
                    val cc = cells[iy * gw + ix]
                    if (A(cc) < 110) continue
                    val lx = (x - ix * s + 0.5f) / s; val ly = (y - iy * s + 0.5f) / s
                    val d = min(abs(lx - ly), abs(lx + ly - 1f))
                    dst[y * w + x] = if (hash(ix, iy, 9) < shown && d < 0.17f) {
                        val k = 0.7f + 0.45f * (1f - (d / 0.17f).pow(2)) - (if (abs(lx - ly) < abs(lx + ly - 1f)) 0f else 0.08f)
                        rgb(255, rf(cc) * k, gf(cc) * k, bf(cc) * k)
                    } else if ((lx < 0.12f || lx > 0.88f) && (ly < 0.12f || ly > 0.88f)) mixRgb(fab, 0xFF000000.toInt(), 0.35f)
                    else mixRgb(fab, 0xFF000000.toInt(), 0.06f * hash(x, y, 4))
                }
            }
        },
        colors = listOf(col("fabric", "Fabric", 0xFFF3EAD7)),
    )
    fx(
        ModType.TOY_BRICKS, "Toy bricks", S, "Rebuilt from plastic toy bricks with round studs.",
        listOf(size("Brick size", 0.3f), f("amount", "Color boost", 0f, 1f, 0.4f, TrackHint.SATURATION)),
        pass {
            val s = cellPx(0.015f, 0.08f, 6)
            NativePass(NP_TOY_BRICKS, intArrayOf(s), floatArrayOf(amt)) { src, dst ->
                val cells = cellsOf(src, s); val gw = cellsW(s)
                for (y in 0 until h) for (x in 0 until w) {
                    val ix = x / s; val iy = y / s
                    val cc0 = cells[iy * gw + ix]
                    if (A(cc0) < 110) continue
                    val cc = sat(cc0, 1f + amt)
                    val lx = (x - ix * s + 0.5f) / s - 0.5f; val ly = (y - iy * s + 0.5f) / s - 0.5f
                    val dd = sqrt(lx * lx + ly * ly)
                    var k = 1f
                    if (lx < -0.44f || ly < -0.44f) k = 1.18f else if (lx > 0.44f || ly > 0.44f) k = 0.72f
                    else if (dd < 0.3f) k = 1f + (-(lx + ly) * 0.5f) * (if (dd > 0.25f) 1.2f else 0.4f)
                    else if (dd < 0.34f) k = if (lx + ly > 0f) 0.75f else 1.1f
                    dst[y * w + x] = rgb(255, rf(cc) * k, gf(cc) * k, bf(cc) * k)
                }
            }
        },
    )
    fx(
        ModType.KNIT, "Knitted", S, "Knitted from wool: rows of little V stitches.",
        listOf(size("Stitch size", 0.3f), amount("Texture", 0.85f)),
        pass {
            val s = cellPx(0.01f, 0.05f, 5)
            val sh = max(4, (s * 0.8f).roundToInt())
            NativePass(NP_KNIT, intArrayOf(s, sh), floatArrayOf(amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val ix = x / s; val iy = y / sh
                    val cc = blockAvgFast(src, ix * s + s / 2, iy * sh + sh / 2, c)
                    val lx = (x - ix * s + 0.5f) / s; val ly = (y - iy * sh + 0.5f) / sh
                    val left = lx < 0.5f
                    val ex = if (left) ((lx - 0.25f) - (ly - 0.5f) * 0.35f) / 0.24f else ((lx - 0.75f) + (ly - 0.5f) * 0.35f) / 0.24f
                    val ey = (ly - 0.5f) / 0.58f
                    val dd = ex * ex + ey * ey
                    val shade = if (dd < 1f) 0.62f + 0.55f * (1f - dd) - 0.1f * ey else 0.4f
                    val k = lerp(1f, shade, amt)
                    dst[i] = rgb(A(c), rf(cc) * k, gf(cc) * k, bf(cc) * k)
                }
            }
        },
    )
    fx(
        ModType.POINTILLISM, "Pointillism", S, "Painted in dots of pure color on paper (Re-dots: new dots each time).",
        listOf(size("Dot size", 0.25f), f("amount", "Color boost", 0f, 1f, 0.5f, TrackHint.SATURATION), speed("Re-dots / loop", 0, 12, 0)),
        pass {
            val s = cellPx(0.006f, 0.035f, 3).toFloat(); val paper = col("paper"); val st = if (sp == 0) 0 else step(n)
            NativePass(NP_POINTILLISM, intArrayOf(paper, st, seed), floatArrayOf(s, amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val gx = x / s; val gy = y / s
                    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                    var best = 9f; var bc = 0
                    for (j in -1..1) for (k in -1..1) {
                        val ax = ix + k; val ay = iy + j
                        val px = ax + 0.2f + 0.6f * hash(ax, ay, st); val py = ay + 0.2f + 0.6f * hash(ax, ay, st + 50)
                        val d = (gx - px) * (gx - px) + (gy - py) * (gy - py)
                        if (d < best) { best = d; bc = sample(src, px * s, py * s) }
                    }
                    dst[i] = if (best < 0.36f && A(bc) > 0) withA(sat(bc, 1.2f + amt), A(c)) else withA(paper, A(c))
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFFFFBF0)),
    )
    fx(
        ModType.BRUSH_STROKES, "Brush strokes", S, "Smeared into swirling paint strokes (Boil: the strokes change).",
        listOf(f("length", "Stroke length", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Swirl size", 0.4f), speed("Boil / loop", 0, 12, 0)),
        pass {
            val len = (0.005f + p("length") * 0.04f) * u
            val sc = (0.05f + p("size") * 0.4f) * u
            val st = if (sp == 0) 0 else step(n)
            NativePass(NP_BRUSH_STROKES, intArrayOf(st, seed), floatArrayOf(len, sc)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val th = noise(x / sc, y / sc, st * 13) * TAU * 1.5f
                    val dx = cos(th) * len / 3f; val dy = sin(th) * len / 3f
                    var r = 0f; var g = 0f; var b = 0f; var wt = 0f
                    for (k in -3..3) {
                        val v = sample(src, x + 0.5f + dx * k, y + 0.5f + dy * k)
                        val a = A(v) / 255f
                        r += rf(v) * a; g += gf(v) * a; b += bf(v) * a; wt += a
                    }
                    if (wt <= 0f) { dst[i] = c; continue }
                    val tex = 0.9f + 0.2f * noise((x * cos(th) + y * sin(th)) / (len * 0.3f + 1f), (-x * sin(th) + y * cos(th)) / 1.5f, 5)
                    dst[i] = rgb(A(c), r / wt * tex, g / wt * tex, b / wt * tex)
                }
            }
        },
    )
    fx(
        ModType.COLORED_PENCIL, "Colored pencil", S, "Hatched with colored pencils on white paper.",
        listOf(f("spacing", "Line spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), amount("Pressure", 0.7f)),
        recolor {
            val spc = (0.004f + p("spacing") * 0.02f) * u; val paper = col("paper")
            PixFn { c, x, y ->
                val dark = 1f - lum(c)
                val hatch = fr((x + y) / spc + 0.6f * noise(x / (spc * 8f), y / (spc * 8f)))
                val hatch2 = fr((x - y) / spc + 0.6f * noise(x / (spc * 8f), y / (spc * 8f), 3))
                val cov = max(sm(0.6f - dark * amt, 0.62f - dark * amt + 0.15f, 1f - abs(hatch - 0.5f) * 2f), if (dark > 0.55f) sm(0.7f, 0.85f, 1f - abs(hatch2 - 0.5f) * 2f) else 0f)
                val ink = sat(rgb(255, rf(c) * 0.85f, gf(c) * 0.85f, bf(c) * 0.85f), 1.25f)
                withA(mix(paper, ink, 0.12f + 0.88f * cov), A(c))
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFFFFFFF)),
    )
    fx(
        ModType.NEON_EDGES, "Neon edges", S, "Only the edges, glowing in neon on dark (Turns: the colors go around).",
        listOf(f("width", "Glow", 0f, 1f, 0.4f, TrackHint.WIDTH), f("dark", "Body darkness", 0f, 1f, 0.85f, TrackHint.OPACITY), speed("Turns", -4, 4, 1)),
        pass {
            val r = max(1, (p("width") * 0.012f * u).roundToInt()); val dk = p("dark")
            val fl = frame.left; val ft = frame.top
            NativePass(NP_NEON_EDGES, intArrayOf(r, sp), floatArrayOf(dk, u, t, fl, ft)) { src, dst ->
                val e = Px.edges(Px.lums(src, alphaWeighted = true), w, h)
                val gl = Px.blur(e, w, h, r)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    val ev = cl(e[i] * 1.5f + gl[i] * 3f)
                    if (ev < 0.01f && A(c) == 0) continue
                    val neon = fromHsv((x - fl) / u * 0.6f + (y - ft) / u * 0.3f - sp * t, 0.9f, 1f)
                    val body = rgb(255, rf(c) * (1f - dk), gf(c) * (1f - dk), bf(c) * (1f - dk))
                    val out = rgb(255, rf(body) + rf(neon) * ev, gf(body) + gf(neon) * ev, bf(body) + bf(neon) * ev)
                    dst[i] = withA(out, max(A(c), (ev * 255).toInt()))
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.WOODCUT, "Woodcut", S, "Carved lines in black ink, like a woodblock print.",
        listOf(f("spacing", "Line spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), f("threshold", "Ink", 0f, 1f, 0.5f, TrackHint.EXPOSURE)),
        recolor {
            val spc = (0.006f + p("spacing") * 0.03f) * u; val th = p("threshold") * 2f
            val ink = col("ink"); val paper = col("paper")
            PixFn { c, x, y ->
                val wv = 0.5f + 0.5f * sin(TAU * (y / spc + 0.35f * noise(x * 3f / u, y * 3f / u)))
                withA(if (lum(c) < (0.2f + 0.55f * wv) * th) ink else paper, A(c))
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF141414), col("paper", "Paper", 0xFFF4EBD9)),
    )
    fx(
        ModType.ENGRAVING, "Engraving", S, "Fine lines that bend and thicken with the shading, like an old banknote.",
        listOf(f("spacing", "Line spacing", 0f, 1f, 0.25f, TrackHint.WIDTH), amount("Contrast", 0.6f)),
        recolor {
            val spc = (0.004f + p("spacing") * 0.02f) * u; val ink = col("ink"); val paper = col("paper"); val k = 1f + amt * 1.5f
            PixFn { c, x, y ->
                val l = cl((lum(c) - 0.5f) * k + 0.5f)
                val ph = y / spc + l * 1.5f + 0.15f * sin(x / spc * 0.3f)
                withA(if (abs(fr(ph) - 0.5f) < (1f - l) * 0.48f + 0.02f) ink else paper, A(c))
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF1D2B53), col("paper", "Paper", 0xFFF7F3E3)),
    )
    fx(
        ModType.CMYK_HALFTONE, "CMYK halftone", S, "Four-color print dots (cyan, magenta, yellow, black) at their classic angles.",
        listOf(size("Dot size", 0.3f), speed("Drift", 0, 4, 0)),
        pass {
            val s = cellPx(0.006f, 0.04f, 3).toFloat()
            val angs = floatArrayOf(15f, 75f, 0f, 45f)
            val ca = FloatArray(4) { cos(Math.toRadians(angs[it].toDouble()).toFloat()) }
            val sa = FloatArray(4) { sin(Math.toRadians(angs[it].toDouble()).toFloat()) }
            val off = sp * t * s
            NativePass(NP_CMYK_HALFTONE, intArrayOf(), floatArrayOf(s, off, ca[0], ca[1], ca[2], ca[3], sa[0], sa[1], sa[2], sa[3])) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c0 = src[i]
                    if (A(c0) == 0) continue
                    var r = 1f; var g = 1f; var b = 1f
                    for (k in 0..3) {
                        val rx = x * ca[k] + y * sa[k] + off; val ry = -x * sa[k] + y * ca[k]
                        val gx = (floor(rx / s) + 0.5f) * s; val gy = (floor(ry / s) + 0.5f) * s
                        val sx = gx * ca[k] - gy * sa[k] - off * ca[k]; val sy = gx * sa[k] + gy * ca[k] - off * sa[k]
                        val v = sample(src, sx, sy)
                        val kk = 1f - max(rf(v), max(gf(v), bf(v)))
                        val amtK = when (k) {
                            0 -> (1f - rf(v) - kk) / (1f - kk + 1e-3f)
                            1 -> (1f - gf(v) - kk) / (1f - kk + 1e-3f)
                            2 -> (1f - bf(v) - kk) / (1f - kk + 1e-3f)
                            else -> kk
                        }
                        val dd = sqrt((rx - gx) * (rx - gx) + (ry - gy) * (ry - gy)) / s
                        if (dd < sqrt(cl(amtK)) * 0.62f) when (k) {
                            0 -> { r *= 0.05f; g *= 0.68f; b *= 0.94f }
                            1 -> { r *= 0.93f; g *= 0.05f; b *= 0.55f }
                            2 -> { r *= 1f; g *= 0.94f; b *= 0.05f }
                            else -> { r *= 0.1f; g *= 0.1f; b *= 0.1f }
                        }
                    }
                    dst[i] = rgb(A(c0), r, g, b)
                }
            }
        },
    )
    fx(
        ModType.STIPPLE, "Stipple", S, "Drawn with ink dots, denser in the shadows (Re-dot: new dots each time).",
        listOf(size("Dot size", 0.2f), f("amount", "Density", 0f, 1f, 0.7f), speed("Re-dot / loop", 0, 12, 0)),
        pass {
            val s = cellPx(0.004f, 0.025f, 3); val ink = col("ink"); val paper = col("paper"); val st = if (sp == 0) 0 else step(n)
            NativePass(NP_STIPPLE, intArrayOf(s, ink, paper, st, seed), floatArrayOf(amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val ix = x / s; val iy = y / s
                    val dark = 1f - lum(at(src, ix * s + s / 2, iy * s + s / 2).let { if (A(it) == 0) c else it })
                    val on = hash(ix, iy, st) < dark * (0.4f + amt)
                    val px = ix * s + s * (0.25f + 0.5f * hash(ix, iy, st + 3)); val py = iy * s + s * (0.25f + 0.5f * hash(ix, iy, st + 7))
                    val d = sqrt((x + 0.5f - px) * (x + 0.5f - px) + (y + 0.5f - py) * (y + 0.5f - py))
                    dst[i] = withA(if (on && d < s * 0.32f) ink else paper, A(c))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF111111), col("paper", "Paper", 0xFFFFFFFF)),
    )
    fx(
        ModType.PIXEL_ART, "Pixel art", S, "Big pixels, few colors and a dark outline around them.",
        listOf(size("Pixel size", 0.3f), n("levels", "Color levels", 2, 8, 4, TrackHint.PLAIN), b("outline", "Outline", true)),
        pass {
            val s = cellPx(0.008f, 0.05f, 3); val lv = i("levels").coerceAtLeast(2); val ol = p("outline") > 0.5f; val olc = col("outline")
            fun q(v: Int) = ((v / 255f * (lv - 1)).roundToInt() * 255 / (lv - 1)).coerceIn(0, 255)
            NativePass(NP_PIXEL_ART, intArrayOf(s, lv, if (ol) 1 else 0, olc), floatArrayOf(orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val x0 = gridStart(orgX, s); val y0 = gridStart(orgY, s)
                val gw = (w - x0 + s - 1) / s; val gh = (h - y0 + s - 1) / s
                val cells = IntArray(gw * gh) { k -> blockAvg(src, x0 + (k % gw) * s, y0 + (k / gw) * s, s) }
                fun opaque(ix: Int, iy: Int) = ix in 0 until gw && iy in 0 until gh && A(cells[iy * gw + ix]) >= 128
                for (y in 0 until h) for (x in 0 until w) {
                    val ix = (x - x0) / s; val iy = (y - y0) / s
                    val cc = cells[iy * gw + ix]
                    dst[y * w + x] = if (A(cc) >= 128) (0xFF shl 24) or (q(R(cc)) shl 16) or (q(G(cc)) shl 8) or q(B(cc))
                    else if (ol && (opaque(ix - 1, iy) || opaque(ix + 1, iy) || opaque(ix, iy - 1) || opaque(ix, iy + 1))) olc
                    else 0
                }
            }
        },
        colors = listOf(col("outline", "Outline", 0xFF1A1A2E)), clip = false,
    )
    fx(
        ModType.POP_QUAD, "Pop art quad", S, "Four copies in loud screen-print colors, two by two (Swaps: the colors trade places).",
        listOf(f("amount", "Ink threshold", 0f, 1f, 0.45f, TrackHint.EXPOSURE), speed("Swaps", 0, 8, 0)),
        pass {
            val pals = arrayOf(
                intArrayOf(0xFFFF4FA3.toInt(), 0xFF1B1464.toInt(), 0xFFFFF04F.toInt()), intArrayOf(0xFF3DDCFF.toInt(), 0xFF7A0060.toInt(), 0xFFFF8A00.toInt()),
                intArrayOf(0xFFFFD23F.toInt(), 0xFF003F91.toInt(), 0xFFFF3D7F.toInt()), intArrayOf(0xFF7CFF6B.toInt(), 0xFF5B0A91.toInt(), 0xFFFFFFFF.toInt()),
            )
            val shift = if (sp == 0) 0 else step(n * 4)
            val bl = bounds.left; val bt = bounds.top; val hw = bounds.width() / 2f; val hh = bounds.height() / 2f
            NativePass(NP_POP_QUAD, intArrayOf(shift), floatArrayOf(bl, bt, hw, hh, amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qx = floor((x + 0.5f - bl) / hw).toInt(); val qy = floor((y + 0.5f - bt) / hh).toInt()
                    if (qx !in 0..1 || qy !in 0..1) continue
                    val pal = pals[(qx + qy * 2 + shift) % 4]
                    val sx = bl + ((x + 0.5f - bl) - qx * hw) * 2f; val sy = bt + ((y + 0.5f - bt) - qy * hh) * 2f
                    val v = sample(src, sx, sy)
                    dst[y * w + x] = if (A(v) < 100) pal[0] else { val l = lum(v); if (l < amt) pal[1] else if (l < amt + 0.3f) pal[2] else mix(pal[2], 0xFFFFFFFF.toInt(), 0.6f) }
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.LOW_POLY, "Low poly", S, "Rebuilt from flat triangles.",
        listOf(size("Triangle size", 0.35f), f("amount", "Facet shading", 0f, 1f, 0.3f)),
        pass {
            val s = cellPx(0.015f, 0.1f, 6).toFloat()
            NativePass(NP_LOW_POLY, intArrayOf(seed), floatArrayOf(s, amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val gx = x / s; val gy = y / s
                    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                    val lx = gx - ix; val ly = gy - iy
                    val diag = hash(ix, iy, 21) < 0.5f
                    val upper = if (diag) lx > ly else lx + ly < 1f
                    val (tx, ty) = if (diag) (if (upper) 0.66f to 0.33f else 0.33f to 0.66f) else (if (upper) 0.33f to 0.33f else 0.66f to 0.66f)
                    val v = sample(src, (ix + tx) * s, (iy + ty) * s).let { if (A(it) == 0) c else it }
                    val k = 1f + (hash(ix * 2 + (if (upper) 1 else 0), iy, 22) - 0.5f) * amt * 0.5f
                    dst[i] = rgb(A(c), rf(v) * k, gf(v) * k, bf(v) * k)
                }
            }
        },
    )
    fx(
        ModType.RUBBER_STAMP, "Rubber stamp", S, "Pressed like an ink stamp: one color, worn and uneven (Stamps: a new print each time).",
        listOf(f("threshold", "Ink", 0f, 1f, 0.8f, TrackHint.EXPOSURE), f("amount", "Wear", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Stamps / loop", 0, 8, 0)),
        pass {
            val th = p("threshold"); val ink = col("ink"); val st = if (sp == 0) 0 else step(n); val sc = u / 60f
            NativePass(NP_RUBBER_STAMP, intArrayOf(ink, st, seed), floatArrayOf(th, sc, amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val wear = noise(x / sc, y / sc, st * 7) * 0.6f + hash(x, y, st) * 0.4f
                    val rim = if (A(at(src, x - 2, y)) < 128 || A(at(src, x + 2, y)) < 128 || A(at(src, x, y - 2)) < 128 || A(at(src, x, y + 2)) < 128) 1f else 0f
                    val a = max(rim, sm(th + 0.04f, th - 0.04f, lum(c))) * sm(amt * 0.75f + 0.2f, amt * 0.75f + 0.1f, wear)
                    if (a > 0.02f) dst[i] = withA(ink, (A(c) * a).toInt())
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFFC62828)),
    )
    fx(
        ModType.BLUEPRINT, "Blueprint", S, "White outlines on blueprint paper with a grid.",
        listOf(f("grid", "Grid size", 0f, 1f, 0.3f, TrackHint.WIDTH), amount("Line strength", 0.8f)),
        pass {
            val gs = (0.02f + p("grid") * 0.1f) * u; val paper = col("paper")
            NativePass(NP_BLUEPRINT, intArrayOf(paper), floatArrayOf(gs, amt)) { src, dst ->
                val e = Px.edges(Px.lums(src, alphaWeighted = true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val grid = if (abs(fr(x / gs) - 0.5f) > 0.47f || abs(fr(y / gs) - 0.5f) > 0.47f) 0.15f else 0f
                    val v = cl(e[i] * 2.5f * amt + grid + (1f - lum(c)) * 0.08f)
                    dst[i] = withA(mix(paper, 0xFFFFFFFF.toInt(), v), A(c))
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFF1E4E8C)),
    )
    fx(
        ModType.CHALK, "Chalkboard", S, "Drawn in chalk on a dark board.",
        listOf(amount("Chalk", 0.8f), f("color", "Chalk color", 0f, 1f, 0.4f, TrackHint.SATURATION)),
        pass {
            val board = col("board"); val sc = u / 300f; val cs = p("color")
            NativePass(NP_CHALK, intArrayOf(board, seed), floatArrayOf(sc, cs, amt)) { src, dst ->
                val e = Px.edges(Px.lums(src, alphaWeighted = true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val grain = 0.55f + 0.45f * noise(x / (sc * 2f), y / (sc * 6f), 3) * hash(x, y, 1)
                    val v = cl((lum(c) * 0.7f + e[i] * 1.5f) * grain * amt * 1.3f)
                    dst[i] = withA(mix(board, sat(mixRgb(c, 0xFFFFFFFF.toInt(), 0.55f), cs), v), A(c))
                }
            }
        },
        colors = listOf(col("board", "Board", 0xFF2F3B30)),
    )
    fx(
        ModType.CONTOUR_LINES, "Contour lines", S, "Topographic lines that follow the brightness (Flow: the lines move).",
        listOf(n("levels", "Lines", 2, 24, 8, TrackHint.PLAIN), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Flow", -4, 4, 0)),
        pass {
            val lv = i("levels").toFloat(); val wd = 0.08f + p("width") * 0.3f
            NativePass(NP_CONTOUR_LINES, intArrayOf(max(1, (u / 250f).roundToInt()), sp), floatArrayOf(lv, wd, t)) { src, dst ->
                val l = Px.blur(Px.lums(src), w, h, max(1, (u / 250f).roundToInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val line = sm(1f - wd, 1f - wd * 0.5f, abs(fr(l[i] * lv - sp * t) - 0.5f) * 2f)
                    val paper = mixRgb(sat(c, 0.35f), 0xFFFFFFFF.toInt(), 0.7f)
                    dst[i] = mix(paper, withA(sat(rgb(255, rf(c) * 0.55f, gf(c) * 0.55f, bf(c) * 0.55f), 1.3f), A(c)), line)
                }
            }
        },
    )
    fx(
        ModType.INK_WASH, "Ink wash", S, "Soft gray washes of black ink on rice paper.",
        listOf(amount("Ink", 0.8f), f("bleed", "Bleed", 0f, 1f, 0.4f, TrackHint.SOFTNESS)),
        pass {
            val ink = col("ink"); val paper = col("paper"); val br = max(1, (p("bleed") * 0.01f * u).roundToInt())
            NativePass(NP_INK_WASH, intArrayOf(ink, paper, br, seed), floatArrayOf(u, amt)) { src, dst ->
                val l = Px.blur(Px.lums(src), w, h, br)
                val e = Px.edges(Px.lums(src, alphaWeighted = true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val wash = cl(1f - l[i]).pow(1.4f) * (0.85f + 0.3f * (fbm(x * 6f / u, y * 6f / u) - 0.5f)) * amt * 1.2f
                    dst[i] = withA(mix(paper, ink, cl(wash + e[i] * 0.8f)), A(c))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF101418), col("paper", "Paper", 0xFFF2ECDD)),
    )
    fx(
        ModType.JIGSAW, "Jigsaw puzzle", S, "Cut into jigsaw pieces with knobs.",
        listOf(n("pieces", "Pieces per side", 2, 12, 4, TrackHint.PLAIN), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH), amount("Darkness", 0.7f)),
        recolor {
            val np = i("pieces").coerceAtLeast(2)
            val cw = bounds.width() / np; val chh = bounds.height() / np
            val lw = (0.5f + p("width") * 3f) * (u / 400f).coerceAtLeast(0.5f)
            fun edge(g: Float, o: Float, along: Int): Float {
                // distance (cells) to the border at the nearest line of g, its knob bulging to one side
                val e = floor(g + 0.5f); val d = g - e
                val io = floor(o).toInt(); val lo = o - io
                val s = if (hash(e.toInt(), io, 11 + along) < 0.5f) -1f else 1f
                val dc = sqrt((d - s * 0.1f) * (d - s * 0.1f) + (lo - 0.5f) * (lo - 0.5f)) - 0.13f
                val line = if (abs(lo - 0.5f) < 0.083f) 9f else abs(d)
                val knob = if (s * d < 0f) 9f else abs(dc)
                return min(line, knob)
            }
            PixFn { c, x, y ->
                val gx = (x + 0.5f - bounds.left) / cw; val gy = (y + 0.5f - bounds.top) / chh
                val d = min(edge(gx, gy, 0) * cw, edge(gy, gx, 1) * chh)
                val k = sm(lw * 1.6f, lw * 0.6f, d) * amt
                val hl = sm(lw * 3f, lw * 1.6f, d) * (1f - sm(lw * 1.6f, lw * 1.2f, d)) * 0.25f
                rgb(A(c), rf(c) * (1f - k) + hl, gf(c) * (1f - k) + hl, bf(c) * (1f - k) + hl)
            }
        },
    )
}

/** The color at the middle of a cell (or [fallback] where it is empty). */
private fun Gx.blockAvgFast(src: IntArray, x: Int, y: Int, fallback: Int): Int = at(src, x.coerceIn(0, w - 1), y.coerceIn(0, h - 1)).let { if (A(it) < 40) fallback else it }

/** Material effects of the fourth set (lit by the shape's own bevel). */
fun GenReg.materialFx() {
    val M = ModGroup.MATERIAL
    fun light() = ang("light", "Light from", -135f)
    fun bevel(def: Float = 0.4f) = f("bevel", "Bevel", 0f, 1f, def, TrackHint.WIDTH)
    fun Gx.lightDeg() = p("light") + 360f * sp * t
    fun Gx.bevelPx(scale: Float = 0.08f) = 2f + p("bevel") * scale * u

    fx(
        ModType.GOLD, "Gold", M, "Polished gold with a beveled edge (Turns: the light goes around).",
        listOf(bevel(), light(), amount(def = 1f), speed("Turns", -4, 4, 0)),
        pass {
            val bv = bevelPx(); val ld = lightDeg()
            NativePass(NP_GOLD, intArrayOf(), floatArrayOf(bv, ld, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    val d = diffuse(nv, ld); val s = specular(nv, ld, 30f)
                    val tone = cl(0.15f + 0.6f * d + 0.35f * (lum(c) - 0.5f))
                    val gold = grad3(tone, 0xFF5C3A00.toInt(), 0xFFD4A017.toInt(), 0xFFFFF1B0.toInt())
                    dst[i] = mixRgb(c, rgb(255, rf(gold) + s, gf(gold) + s, bf(gold) + s * 0.8f), amt)
                }
            }
        },
    )
    fx(
        ModType.BRUSHED_METAL, "Brushed metal", M, "Brushed steel with fine streaks and a sliding sheen.",
        listOf(bevel(0.3f), ang("angle", "Brush direction", 0f), amount(def = 0.9f), speed("Sheens / loop", 0, 4, 1)),
        pass {
            val bv = bevelPx(); val tint = col("tint")
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            NativePass(NP_BRUSHED_METAL, intArrayOf(tint, sp, seed), floatArrayOf(bv, ca, sa, u, t, bounds.height() + 1f, amt, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val px = x - orgX; val py = y - orgY
                    val along = px * ca + py * sa; val across = -px * sa + py * ca
                    val streak = noise(along / u * 3f, across / u * 160f) * 0.7f + hash(across.toInt(), 0, 3) * 0.3f
                    val nv = normal(hg, x, y, bv)
                    val d = diffuse(nv, -120f)
                    val band = if (sp == 0) 0f else exp(-((fr(across / (bounds.height() + 1f) - sp * t) - 0.5f) * 6f).let { it * it })
                    val v = cl(0.35f + 0.25f * (streak - 0.5f) + 0.35f * d + 0.25f * band + 0.15f * (lum(c) - 0.5f))
                    dst[i] = mixRgb(c, rgb(255, v * rf(tint), v * gf(tint), v * bf(tint)), amt)
                }
            }
        },
        colors = listOf(col("tint", "Tint", 0xFFE8ECF0)),
    )
    fx(
        ModType.PLASTIC, "Plastic toy", M, "Shiny molded plastic: bright colors, soft bevel, sharp highlight.",
        listOf(bevel(0.5f), light(), amount(def = 1f), speed("Turns", -4, 4, 0)),
        pass {
            val bv = bevelPx(0.1f); val ld = lightDeg()
            NativePass(NP_PLASTIC, intArrayOf(), floatArrayOf(bv, ld, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    val k = 0.55f + 0.6f * diffuse(nv, ld); val s = specular(nv, ld, 45f) * 0.9f
                    val b0 = sat(c, 1.2f)
                    dst[i] = mixRgb(c, rgb(255, rf(b0) * k + s, gf(b0) * k + s, bf(b0) * k + s), amt)
                }
            }
        },
    )
    fx(
        ModType.CLAY, "Clay", M, "Soft modeling clay: matte, bumpy, with faint fingerprints.",
        listOf(bevel(0.5f), f("bumps", "Bumps", 0f, 1f, 0.5f, TrackHint.NOISE), light(), amount(def = 1f)),
        pass {
            val bv = bevelPx(0.1f); val ld = lightDeg(); val bump = p("bumps") * 0.6f
            val f1x = bounds.left + bounds.width() * (0.25f + 0.5f * hash(1)); val f1y = bounds.top + bounds.height() * (0.25f + 0.5f * hash(2))
            NativePass(NP_CLAY, intArrayOf(seed), floatArrayOf(bv, ld, bump, f1x, f1y, u, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    val bx = (noise(x / u * 30f, y / u * 30f) - 0.5f) * bump; val by = (noise(x / u * 30f, y / u * 30f, 9) - 0.5f) * bump
                    nv[0] += bx; nv[1] += by
                    val d = diffuse(nv, ld)
                    val fd = sqrt((x - f1x) * (x - f1x) + (y - f1y) * (y - f1y))
                    val print = 0.05f * sin(fd / (0.005f * u) * TAU) * exp(-fd / (0.07f * u))
                    val k = 0.5f + 0.6f * d + print
                    val b0 = sat(c, 0.85f)
                    dst[i] = mixRgb(c, rgb(255, rf(b0) * k + 0.03f, gf(b0) * k + 0.03f, bf(b0) * k), amt)
                }
            }
        },
    )
    fx(
        ModType.HARD_CANDY, "Hard candy", M, "Glossy, glassy candy with swirled stripes (Swirls: the stripes turn).",
        listOf(bevel(0.6f), f("stripes", "Stripes", 0f, 1f, 0.5f, TrackHint.OPACITY), n("count", "Stripe count", 2, 16, 6, TrackHint.PLAIN), speed("Swirls", -4, 4, 1)),
        pass {
            val bv = bevelPx(0.12f); val str = p("stripes"); val cnt = i("count")
            NativePass(NP_HARD_CANDY, intArrayOf(cnt, sp), floatArrayOf(bv, str, cx, cy, u, t)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    val s = specular(nv, -135f, 70f) * 1.2f + specular(nv, 45f, 20f) * 0.15f
                    val dd = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
                    val stripe = sm(0.4f, 0.6f, 0.5f + 0.5f * sin(TAU * (turnsOf(y - cy, x - cx) * cnt + dd / (0.15f * u) - sp * t)))
                    val b0 = sat(c, 1.35f)
                    val k = 0.65f + 0.5f * hg[i]
                    val body = mixRgb(rgb(255, rf(b0) * k, gf(b0) * k, bf(b0) * k), 0xFFFFFFFF.toInt(), stripe * str * 0.75f)
                    dst[i] = rgb(A(c), rf(body) + s, gf(body) + s, bf(body) + s)
                }
            }
        },
    )
    fx(
        ModType.GUMMY, "Gummy jelly", M, "See-through, squishy gummy candy with a sugar coat.",
        listOf(bevel(0.6f), f("clear", "See-through", 0f, 1f, 0.35f, TrackHint.OPACITY), f("sugar", "Sugar", 0f, 1f, 0.3f, TrackHint.NOISE)),
        pass {
            val bv = bevelPx(0.12f); val clr = p("clear"); val sug = p("sugar")
            NativePass(NP_GUMMY, intArrayOf(seed), floatArrayOf(bv, clr, sug)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    val s = specular(nv, -135f, 50f) * 0.8f
                    val b0 = sat(c, 1.3f); val k = 0.7f + 0.45f * hg[i]
                    val grain = if (hash(x, y, 2) > 1f - sug * 0.25f) 0.35f else 0f
                    val a = (A(c) * (1f - clr * (0.3f + 0.6f * hg[i]))).toInt()
                    dst[i] = rgb(a, rf(b0) * k + s + grain, gf(b0) * k + s + grain, bf(b0) * k + s + grain)
                }
            }
        },
    )
    fx(
        ModType.NEON_TUBE, "Neon sign", M, "The outline becomes a glowing neon tube (Flickers: it stutters like a failing sign).",
        listOf(f("width", "Tube width", 0f, 1f, 0.3f, TrackHint.WIDTH), f("glow", "Glow", 0f, 1f, 0.5f, TrackHint.SOFTNESS), f("dark", "Body darkness", 0f, 1f, 0.8f, TrackHint.OPACITY), speed("Flickers / loop", 0, 12, 0), seed()),
        pass {
            val tw = 1.5f + p("width") * 0.02f * u; val gp = 2f + p("glow") * 0.05f * u; val dk = p("dark"); val tube = col("color")
            val st = step(max(1, n * 4))
            val on = if (sp == 0) 1f else if (hash(st, 1) < 0.18f) 0.15f else 0.85f + 0.15f * hash(st, 2)
            NativePass(NP_NEON_TUBE, intArrayOf(tube), floatArrayOf(tw, gp, dk, on)) { src, dst ->
                val dIn = Px.distance(src, w, h, cap = tw * 4f)
                val dOut = Px.distance(src, w, h, outside = true, cap = gp * 4f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    val sd = if (A(c) >= 128) -dIn[i] else dOut[i]
                    val core = exp(-((sd + tw) / (tw * 0.55f)).let { it * it })
                    val glow = (exp(-max(0f, sd) / gp) * 0.55f + exp(-abs(sd + tw) / (tw * 3f)) * 0.3f) * on
                    val lit = mix(tube, 0xFFFFFFFF.toInt(), core * 0.7f)
                    val ii = core * on + glow
                    if (A(c) > 0) {
                        val k = 1f - dk
                        dst[i] = rgb(A(c), rf(c) * k + rf(lit) * ii, gf(c) * k + gf(lit) * ii, bf(c) * k + bf(lit) * ii)
                    } else if (glow > 0.01f) dst[i] = withA(lit, (cl(glow) * 255).toInt())
                }
            }
        },
        colors = listOf(col("color", "Neon color", 0xFFFF2E88)), clip = false,
    )
    fx(
        ModType.WOOD, "Wood", M, "Carved from wood: rings and grain, keeping the picture's shading.",
        listOf(size("Grain size", 0.4f), amount(def = 0.85f), bevel(0.3f)),
        pass {
            val rp = (0.01f + p("size") * 0.06f) * u; val bv = bevelPx()
            val ox = bounds.left - bounds.width() * (0.3f + hash(3) * 0.5f); val oy = bounds.top + bounds.height() * hash(4)
            NativePass(NP_WOOD, intArrayOf(seed), floatArrayOf(rp, bv, ox, oy, u, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val dd = sqrt((x - ox) * (x - ox) * 0.25f + (y - oy) * (y - oy) * 4f)
                    val v = fr(dd / rp + 0.8f * noise(x / u * 2f, y / u * 8f))
                    val fine = noise(x / u * 4f, y / u * 120f, 5)
                    val wood = grad3(cl(0.3f + 0.45f * v * v + 0.25f * fine), 0xFF5D3A1A.toInt(), 0xFFA0683A.toInt(), 0xFFE2B07A.toInt())
                    val k = (0.55f + 0.6f * lum(c)) * (0.8f + 0.3f * diffuse(normal(hg, x, y, bv), -135f))
                    dst[i] = mixRgb(c, rgb(255, rf(wood) * k, gf(wood) * k, bf(wood) * k), amt)
                }
            }
        },
    )
    fx(
        ModType.MARBLE, "Marble", M, "Polished marble with veins.",
        listOf(size("Vein size", 0.4f), amount(def = 0.85f), bevel(0.3f)),
        pass {
            val vs = (0.08f + p("size") * 0.4f) * u; val bv = bevelPx(); val tint = col("tint")
            NativePass(NP_MARBLE, intArrayOf(tint, seed), floatArrayOf(vs, bv, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val v = abs(sin(TAU * ((x * 0.7f + y * 0.3f) / vs + 2f * fbm(x / (vs * 0.6f), y / (vs * 0.6f)))))
                    val vein = (1f - v).pow(10)
                    val base = mix(tint, 0xFF5E5E66.toInt(), vein * 0.9f)
                    val nv = normal(hg, x, y, bv)
                    val k = (0.6f + 0.45f * lum(c)) * (0.85f + 0.2f * diffuse(nv, -135f)); val s = specular(nv, -135f, 60f) * 0.5f
                    dst[i] = mixRgb(c, rgb(255, rf(base) * k + s, gf(base) * k + s, bf(base) * k + s), amt)
                }
            }
        },
        colors = listOf(col("tint", "Stone color", 0xFFF2F0EC)),
    )
    fx(
        ModType.FABRIC, "Fabric weave", M, "Woven cloth: threads going over and under.",
        listOf(size("Thread size", 0.3f), amount(def = 0.8f)),
        recolor {
            val s = max(2f, (0.003f + p("size") * 0.012f) * u)
            PixFn { c, x, y ->
                val ix = floor(x / s).toInt(); val iy = floor(y / s).toInt()
                val over = ((ix + iy) and 1) == 0
                val k0 = if (over) 0.72f + 0.38f * sin(PIF * fr(y / s)) else 0.72f + 0.38f * sin(PIF * fr(x / s))
                val k = lerp(1f, k0 * (0.95f + 0.1f * hash(x, y)), amt)
                rgb(A(c), rf(c) * k, gf(c) * k, bf(c) * k)
            }
        },
    )
    fx(
        ModType.FELT, "Felt", M, "Fuzzy felt: matte, fibrous, with a fluffy edge.",
        listOf(f("fuzz", "Fuzz", 0f, 1f, 0.5f, TrackHint.NOISE), amount(def = 0.9f)),
        pass {
            val fz = p("fuzz"); val edge = 1f + fz * 0.01f * u
            NativePass(NP_FELT, intArrayOf(seed), floatArrayOf(edge, u, amt)) { src, dst ->
                val dIn = Px.distance(src, w, h, cap = edge * 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val fib = 0.82f + 0.25f * noise(x / u * 220f, y / u * 220f) + 0.08f * hash(x, y)
                    val k = lerp(1f, fib, amt)
                    val b0 = sat(mixRgb(c, 0xFFFFFFFF.toInt(), 0.06f), 0.85f)
                    val a = if (dIn[i] < edge) A(c) * cl(dIn[i] / edge + (hash(x, y, 7) - 0.5f) * 1.2f) else A(c).toFloat()
                    dst[i] = rgb(a.toInt(), rf(b0) * k, gf(b0) * k, bf(b0) * k)
                }
            }
        },
    )
    fx(
        ModType.LEATHER, "Leather", M, "Pebbled leather with a stitched edge.",
        listOf(size("Grain", 0.3f), b("stitch", "Stitches", true), amount(def = 0.85f)),
        pass {
            val gs = (0.006f + p("size") * 0.03f) * u; val stitch = p("stitch") > 0.5f; val sd = 0.025f * u; val thread = col("thread")
            NativePass(NP_LEATHER, intArrayOf(if (stitch) 1 else 0, thread, seed), floatArrayOf(gs, sd, u, amt)) { src, dst ->
                val dIn = Px.distance(src, w, h, cap = sd * 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val o = vor(x.toFloat(), y.toFloat(), gs)
                    val k = lerp(1f, 0.68f + 0.32f * sm(0f, 0.25f, o[1]) + 0.1f * (o[2] - 0.5f), amt)
                    val st = stitch && abs(dIn[i] - sd) < 0.004f * u && fr((x + y) / (0.02f * u)) < 0.6f
                    dst[i] = if (st) thread else rgb(A(c), rf(c) * k * 0.85f, gf(c) * k * 0.82f, bf(c) * k * 0.8f)
                }
            }
        },
        colors = listOf(col("thread", "Thread", 0xFFF3E3C3)),
    )
    fx(
        ModType.ENAMEL_PIN, "Enamel pin", M, "A shiny enamel pin: flat colors fenced by gold lines (Shines: a glint passes).",
        listOf(n("levels", "Color levels", 2, 8, 4, TrackHint.PLAIN), f("border", "Metal border", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Shines / loop", 0, 4, 1)),
        pass {
            val lv = i("levels").coerceAtLeast(2); val bw = 1.5f + p("border") * 0.025f * u; val metal = col("metal")
            fun q(v: Float) = (v * (lv - 1)).roundToInt() / (lv - 1f)
            NativePass(NativePass.ENAMEL_PIN, intArrayOf(lv, sp, metal), floatArrayOf(bw, t, bounds.width() + bounds.height(), orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val dIn = Px.distance(src, w, h, cap = bw * 2f)
                val post = IntArray(w * h) { k -> val c = src[k]; rgb(A(c), q(rf(c)), q(gf(c)), q(bf(c))) }
                val e = Px.edges(Px.lums(post), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val glint = if (sp == 0) 0f else exp(-((fr((x - orgX + y - orgY) / (bounds.width() + bounds.height()) - sp * t) - 0.5f) * 12f).let { it * it }) * 0.5f
                    dst[i] = if (dIn[i] < bw || e[i] > 0.15f) {
                        val k = 0.75f + 0.35f * sin(dIn[i] / bw * PIF)
                        rgb(A(c), rf(metal) * k + glint, gf(metal) * k + glint, bf(metal) * k + glint)
                    } else rgb(A(c), rf(post[i]) + glint, gf(post[i]) + glint, bf(post[i]) + glint)
                }
            }
        },
        colors = listOf(col("metal", "Metal", 0xFFE8C15A)),
    )
    fx(
        ModType.PUFFY, "Puffy", M, "Inflated like a balloon: deeply rounded and shiny (Turns: the light goes around).",
        listOf(f("bevel", "Puff", 0f, 1f, 0.6f, TrackHint.WIDTH), light(), amount(def = 1f), speed("Turns", -4, 4, 0)),
        pass {
            val bv = 3f + p("bevel") * 0.4f * rad; val ld = lightDeg()
            NativePass(NP_PUFFY, intArrayOf(), floatArrayOf(bv, ld, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv * 0.6f)
                    val k = 0.4f + 0.75f * diffuse(nv, ld); val s = specular(nv, ld, 25f) * 0.85f
                    dst[i] = mixRgb(c, rgb(255, rf(c) * k + s, gf(c) * k + s, bf(c) * k + s), amt)
                }
            }
        },
    )
    fx(
        ModType.WET_GLOSS, "Wet gloss", M, "Wet and glossy with water drops sliding down.",
        listOf(f("drops", "Drops", 0f, 1f, 0.5f), size("Drop size", 0.3f), speed("Slides / loop", 0, 4, 1), seed()),
        pass {
            val s = (0.03f + p("size") * 0.1f) * u; val dens = p("drops"); val bv = 2f + 0.03f * u
            NativePass(NP_WET_GLOSS, intArrayOf(sp, seed), floatArrayOf(s, dens, bv, t)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val nv = normal(hg, x, y, bv)
                    var v = sat(rgb(255, rf(c) * 0.88f, gf(c) * 0.88f, bf(c) * 0.88f), 1.15f)
                    val gs = specular(nv, -120f, 40f) * 0.7f
                    val ix = floor(x / s).toInt(); val gy = y / s
                    val off = if (sp == 0) 0f else fr(sp * t + hash(ix, 0, 5))
                    val yy = gy - off; val iy = floor(yy).toInt()
                    if (hash(ix, iy, 6) < dens) {
                        val dx = fr(x / s) - 0.3f - 0.4f * hash(ix, iy, 7); val dy = fr(yy) - 0.5f
                        val rr = 0.12f + 0.12f * hash(ix, iy, 8)
                        val dd = sqrt(dx * dx + dy * dy * 0.8f)
                        if (dd < rr) {
                            val k = dd / rr
                            val hl = if (dx + dy < -rr * 0.5f && k > 0.4f && k < 0.8f) 0.5f else 0f
                            val rim = if (k > 0.85f) -0.25f else 0.12f * (dy / rr)
                            v = rgb(255, rf(v) + rim + hl, gf(v) + rim + hl, bf(v) + rim + hl)
                        }
                    }
                    dst[i] = rgb(A(c), rf(v) + gs, gf(v) + gs, bf(v) + gs)
                }
            }
        },
    )
    fx(
        ModType.CRUMPLED, "Crumpled paper", M, "Crumpled and smoothed out again: folds catching the light (Turns: the light moves).",
        listOf(size("Folds", 0.4f), amount(def = 0.8f), speed("Turns", 0, 4, 0), seed()),
        recolor {
            val s = (0.04f + p("size") * 0.2f) * u
            val a = Math.toRadians((-135f + 360f * sp * t).toDouble()); val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
            PixFn { c, x, y ->
                val o = vor(x.toFloat(), y.toFloat(), s)
                val nx = hash((o[2] * 1e6f).toInt(), 1) - 0.5f; val ny = hash((o[2] * 1e6f).toInt(), 2) - 0.5f
                val k = lerp(1f, (0.85f + 0.5f * (nx * lx + ny * ly)) * (0.8f + 0.2f * sm(0f, 0.08f, o[1])), amt)
                rgb(A(c), rf(c) * k, gf(c) * k, bf(c) * k)
            }
        },
    )
    fx(
        ModType.RUST, "Rust", M, "Patches of orange rust and pitted metal eating into it.",
        listOf(amount("Coverage", 0.5f), size("Patch size", 0.4f), seed()),
        recolor {
            val ps = (0.05f + p("size") * 0.3f) * u
            PixFn { c, x, y ->
                val patch = sm(1f - amt - 0.05f, 1f - amt + 0.1f, fbm(x / ps, y / ps))
                if (patch <= 0f) c else {
                    val tone = fbm(x / (ps * 0.1f), y / (ps * 0.1f), 4)
                    val rust = grad3(tone, 0xFF4A200C.toInt(), 0xFFB5531C.toInt(), 0xFFD9893F.toInt())
                    val pit = if (hash(x / 2, y / 2, 5) > 0.97f) 0.5f else 1f
                    mixRgb(c, rgb(255, rf(rust) * pit * (0.7f + 0.4f * lum(c)), gf(rust) * pit * (0.7f + 0.4f * lum(c)), bf(rust) * pit), patch)
                }
            }
        },
    )
    fx(
        ModType.SOAP_BUBBLE, "Soap bubble", M, "A soap bubble: see-through with swirling rainbow film (Swirls: the colors flow).",
        listOf(f("clear", "See-through", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Swirls", -4, 4, 1)),
        pass {
            val bv = 2f + 0.5f * rad; val clr = p("clear")
            NativePass(NP_SOAP_BUBBLE, intArrayOf(sp, seed), floatArrayOf(bv, clr, u, t)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val rim = 1f - hg[i]
                    val irid = fromHsv(hg[i] * 1.5f + 0.4f * noise(x / u * 4f, y / u * 4f) - sp * t, 0.55f, 1f)
                    val nv = normal(hg, x, y, bv * 0.5f)
                    val s = specular(nv, -130f, 40f)
                    val body = mix(mixRgb(c, 0xFFFFFFFF.toInt(), 0.2f), irid, 0.35f + 0.5f * rim)
                    val a = (A(c) * cl((1f - clr) + clr * (0.15f + 0.85f * rim * rim) + s)).toInt()
                    dst[i] = rgb(a, rf(body) + s, gf(body) + s, bf(body) + s)
                }
            }
        },
    )
    fx(
        ModType.LAVA_ROCK, "Lava rock", M, "Black volcanic crust with glowing cracks (Throbs: the glow pulses).",
        listOf(size("Crack size", 0.4f), f("width", "Crack width", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Throbs", 0, 8, 2), seed()),
        recolor {
            val s = (0.03f + p("size") * 0.15f) * u; val cw = 0.02f + p("width") * 0.08f; val glowC = col("glow")
            PixFn { c, x, y ->
                val o = vor(x.toFloat(), y.toFloat(), s)
                val th = if (sp == 0) 1f else 0.6f + 0.4f * sin(TAU * (sp * t + o[2]))
                val crack = sm(cw, cw * 0.3f, o[1]) * th
                val crust = 0.12f + 0.25f * lum(c) + 0.08f * hash(x / 2, y / 2)
                val hot = mix(glowC, 0xFFFFF3A0.toInt(), crack * crack)
                rgb(A(c), lerp(crust * 1.05f, rf(hot), crack), lerp(crust * 0.95f, gf(hot), crack), lerp(crust * 0.9f, bf(hot), crack))
            }
        },
        colors = listOf(col("glow", "Glow", 0xFFFF5A00)),
    )
    fx(
        ModType.CRYSTAL, "Crystal facets", M, "Cut like a gem: tinted facets with sparkling edges.",
        listOf(size("Facet size", 0.4f), amount(def = 0.7f), speed("Sparkles", 0, 8, 2), seed()),
        recolor {
            val s = (0.03f + p("size") * 0.15f) * u
            PixFn { c, x, y ->
                val o = vor(x.toFloat(), y.toFloat(), s)
                val k = 0.8f + 0.45f * o[2]
                val tinted = hueRot(rgb(255, rf(c) * k, gf(c) * k, bf(c) * k), (o[2] - 0.5f) * 40f)
                val edge = sm(0.06f, 0f, o[1])
                val sp0 = if (sp == 0) 0.4f else 0.5f + 0.5f * sin(TAU * (sp * t + o[2] * 3f))
                val e = edge * (0.3f + 0.7f * sp0)
                val out = mixRgb(c, tinted, amt)
                rgb(A(c), rf(out) + e, gf(out) + e, bf(out) + e)
            }
        },
    )
}
