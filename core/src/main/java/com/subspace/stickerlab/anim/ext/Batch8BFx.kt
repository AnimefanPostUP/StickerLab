package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 8, set B: three materials and nine transitions. Per-frame values come from b8... functions
 * the GPU port (GpuBatch8_B.kt) reads too. Everything is sized and placed from the element's box
 * (never the layer), so it holds up when the camera is zoomed out.
 */

private fun b8Argb(a: Float, r: Float, g: Float, b: Float): Int {
    fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (ch(a) shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

/** The straight color ([r], [g], [b]) at alpha [a] over the straight pixel [under]. */
private fun b8Over(r: Float, g: Float, b: Float, a: Float, under: Int): Int {
    val ta = a.coerceIn(0f, 1f)
    if (ta <= 0f) return under
    val ua = (under ushr 24) / 255f * (1f - ta)
    val oa = ta + ua
    if (oa <= 0f) return 0
    return b8Argb(
        oa,
        (r.coerceIn(0f, 1f) * ta + ((under shr 16) and 255) / 255f * ua) / oa,
        (g.coerceIn(0f, 1f) * ta + ((under shr 8) and 255) / 255f * ua) / oa,
        (b.coerceIn(0f, 1f) * ta + (under and 255) / 255f * ua) / oa,
    )
}

private fun hyp(x: Float, y: Float) = sqrt(x * x + y * y)

/** [c] with its color scaled by [k] and its alpha by [a]. */
private fun Gx.b8Dim(c: Int, k: Float, a: Float = 1f) = rgb((A(c) * a + 0.5f).toInt(), rf(c) * k, gf(c) * k, bf(c) * k)

// ---- per-frame values ------------------------------------------------------------------------------

/**
 * Every transition: A = (shown 0..1, element size, middle x, middle y), B = the padded box
 * (left, top, width, height), C = the effect's own values, the last one the way it is laid
 * ([b8MapX], [b8MapY]; 3 and up: lying, so the box's sides change places).
 */
internal fun Gx.b8Tr(x0: Float = 0f, x1: Float = 0f, x2: Float = 0f, x3: Float = 0f): FloatArray {
    val el = max(8f, max(bounds.width(), bounds.height()))
    val pad = el * 0.05f
    if (x3 > 2.5f) return floatArrayOf(
        rev.first, el, bounds.centerX(), bounds.centerY(),
        bounds.centerX() - bounds.height() / 2f - pad, bounds.centerY() - bounds.width() / 2f - pad, bounds.height() + pad * 2f, bounds.width() + pad * 2f,
        x0, x1, x2, x3,
    )
    return floatArrayOf(
        rev.first, el, bounds.centerX(), bounds.centerY(),
        bounds.left - pad, bounds.top - pad, bounds.width() + pad * 2f, bounds.height() + pad * 2f,
        x0, x1, x2, x3,
    )
}

/*
 * A transition laid another way: 1 mirrored left to right, 2 upside down, 3 its left side at the
 * top and its top at the left, 4 left side at the bottom, 5 top at the right. The place it is drawn
 * at for a pixel; the other way round 4 and 5 change places.
 */
private fun b8MapX(way: Int, x: Float, y: Float, mx: Float, my: Float) = when (way) { 1 -> 2f * mx - x; 3, 5 -> mx + (y - my); 4 -> mx - (y - my); else -> x }
private fun b8MapY(way: Int, x: Float, y: Float, mx: Float, my: Float) = when (way) { 2 -> 2f * my - y; 3, 4 -> my + (x - mx); 5 -> my - (x - mx); else -> y }
private val B8_HANGS = floatArrayOf(0f, 2f, 3f, 5f)
private val B8_SPINE = floatArrayOf(0f, 1f, 3f, 4f)

internal fun Gx.b8CardV() = b8Tr(i("cards").toFloat(), i("order").toFloat(), 0f, i("flip") * 3f)
internal fun Gx.b8PageV() = b8Tr(i("lines").toFloat(), 0f, 0f, B8_SPINE[i("spine")])
internal fun Gx.b8BlindV() = rev.first.let { f -> b8Tr(p("swing") * sin(f * PIF * 3f), p("slat"), 0f, B8_HANGS[i("to")]) }
internal fun Gx.b8GarageV() = b8Tr(i("panels").toFloat(), i("window") - 1f, if (p("frame") > 0.5f) 1f else 0f, B8_HANGS[i("to")])
internal fun Gx.b8LiftV() = b8Tr(0.5f + 0.5f * sin(TAU * fr(t * 4f)), if (p("frame") > 0.5f) 1f else 0f, 0f, i("doors") * 3f)
internal fun Gx.b8SpinV() = b8Tr((1f - rev.first) * PIF * (2 * i("turns") - 1) * (if (i("dir") == 1) -1f else 1f), 0f, 0f, i("axis") * 3f)
internal fun Gx.b8HoleV() = b8Tr(i("shape").toFloat(), i("stones").toFloat()).also { it[2] += p("x") * it[1]; it[3] += p("y") * it[1] }
internal fun Gx.b8WhipV() = b8Tr(p("blur"), p("lane"), p("streaks"), B8_SPINE[i("dir")])

/** A pass running [look] for every pixel; [look] gets its center (laid as [v] says) and the pixel there. */
private inline fun Gx.b8Pass(v: FloatArray, crossinline look: (src: IntArray, x: Float, y: Float, s: Int) -> Int): PassFn {
    val way = v[11].toInt(); val mx = v[2]; val my = v[3]
    return PassFn { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val qx = x + 0.5f; val qy = y + 0.5f
            dst[y * w + x] = if (way == 0) look(src, qx, qy, src[y * w + x]) else look(src, b8MapX(way, qx, qy, mx, my), b8MapY(way, qx, qy, mx, my), src[y * w + x])
        }
    }
}

/** The picture at a place of the transition laid as [v] says. */
private fun Gx.b8At(src: IntArray, v: FloatArray, x: Float, y: Float): Int {
    val way = when (val k = v[11].toInt()) { 0 -> return sample(src, x, y); 4 -> 5; 5 -> 4; else -> k }
    return sample(src, b8MapX(way, x, y, v[2], v[3]), b8MapY(way, x, y, v[2], v[3]))
}

internal fun Gx.b8LeafX() = floatArrayOf(p("crack"), p("glint"))
internal fun Gx.b8ChinaX() = floatArrayOf(i("pattern").toFloat(), p("mesh"), p("picture"))

internal fun GenReg.batch8BFx() {
    val M = EffectGroup.MATERIAL
    val T = EffectGroup.TRANSITION

    fx(
        EffectType.DEBOSSED_LEATHER, "Debossed leather", M,
        "Pressed-in image on brown leather with dark edges (Light: how often the light rocks).",
        listOf(amount(def = 1f), size("Press width", 0.5f), ang("light", "Light from", -120f), f("depth", "Press depth", 0f, 3f, 1f, format = "×%.2f"), f("pore", "Grain size", 0.5f, 4f, 1f, format = "×%.2f"), f("edge", "Dark edges", 0f, 1f, 1f), speed("Light / loop", 0, 4, 1), seed()),
        pass {
            val v = b8SealV()
            val lx = v[0]; val ly = v[1]; val r = v[2]; val k = v[3]
            val el = max(8f, max(bounds.width(), bounds.height()))
            val lc = col("color"); val cr = rf(lc); val cg = gf(lc); val cb = bf(lc)
            val bx = bounds.centerX(); val by = bounds.centerY()
            val pore = max(2.5f, el * 0.028f * p("pore")); val deep = p("depth"); val plain = 1f - p("edge")
            PassFn { src, dst ->
                fun alpha(x: Float, y: Float) = A(sample(src, x, y)) / 255f
                fun inset(x: Float, y: Float): Float {
                    var s = 0f
                    for (i in 0 until 8) s += alpha(x + B8_DIRS[i * 2] * el * 0.07f, y + B8_DIRS[i * 2 + 1] * el * 0.07f)
                    return s / 8f
                }
                fun tap(x: Float, y: Float): Float {
                    val c = sample(src, x, y)
                    return A(c) / 255f * sm(0.75f, 0.3f, lum(c))
                }
                fun depth(x: Float, y: Float): Float {
                    var s = tap(x, y) * 2f
                    for (i in 0 until 8) s += tap(x + B8_DIRS[i * 2] * r, y + B8_DIRS[i * 2 + 1] * r)
                    return s / 10f * 0.6f + sm(0.72f, 0.98f, inset(x, y)) * 0.5f
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    if (A(s) == 0) continue
                    val qx = x + 0.5f; val qy = y + 0.5f
                    val d = depth(qx, qy)
                    // pressed in: the wall facing the light is dark
                    val diff = depth(qx + lx * r, qy + ly * r) - depth(qx - lx * r, qy - ly * r)
                    val vv = vor(qx - bx, qy - by, pore, 4)
                    val grain = (if (vv[1] < 0.12f) -0.07f else 0.025f) + (vv[2] - 0.5f) * 0.07f + (noise((qx - bx) / (el * 0.2f), (qy - by) / (el * 0.2f), 5) - 0.5f) * 0.18f
                    val dark = 0.4f + 0.6f * sm(0.5f, 0.92f, inset(qx, qy)); val edge = dark + (1f - dark) * plain
                    val m = edge * (1f - 0.3f * d) * (0.92f + 0.22f * lum(s))
                    val add = diff * 0.85f * deep + grain
                    dst[y * w + x] = mix(s, rgb(A(s), cr * m + add, cg * m + add * 0.85f, cb * m + add * 0.7f), k)
                }
            }
        },
        colors = listOf(col("color", "Leather", 0xFF9A5A2C)),
    )

    fx(
        EffectType.GOLD_LEAF, "Gold leaf", M,
        "Thin cracked gold flakes with uneven coverage (Glints: how often a shine passes over).",
        listOf(amount(def = 1f), size("Flake size", 0.4f), f("cover", "Coverage", 0f, 1f, 0.8f, TrackHint.PLAIN), f("crack", "Crack width", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("glint", "Glint", 0f, 2f, 1f, format = "×%.2f"), speed("Glints / loop", -4, 4, 1), seed()),
        recolor {
            val v = b8V(0.1f, 0.22f, 8f, p("cover"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val cover = v[3]
            val bx = bounds.centerX(); val by = bounds.centerY()
            val c0 = col("dark"); val c1 = col("color"); val c2 = col("light"); val xv = b8LeafX(); val ew = 0.035f * xv[0]
            PixFn { c, x, y ->
                val px = x + 0.5f - bx; val py = y + 0.5f - by
                val wx = px + (noise(px / (s * 0.45f), py / (s * 0.45f), 1) - 0.5f) * s * 0.7f
                val wy = py + (noise(px / (s * 0.45f), py / (s * 0.45f), 2) - 0.5f) * s * 0.7f
                val big = vor(wx, wy, s, 3)
                val edge = big[1]; val id = big[2]
                val crack = vor(wx, wy, max(4f, s * 0.36f), 7)[1] < 0.07f * xv[0]
                val patchy = id * 0.7f + noise(px / (s * 1.3f), py / (s * 1.3f), 9) * 0.3f
                val l = lum(c)
                val out = if (patchy > 0.12f + cover * 0.88f || crack || edge < ew) {
                    val q = if (crack || edge < ew) 0.6f else 1f
                    rgb(A(c), lerp(rf(c), 0.45f, 0.55f) * q * 0.8f, lerp(gf(c), 0.13f, 0.55f) * q * 0.8f, lerp(bf(c), 0.07f, 0.55f) * q * 0.8f)
                } else {
                    val wr = noise(px / (s * 0.2f), py / (s * 0.2f), 11)
                    val band = max(0f, 1f - abs(fr((px + py) / (el * 1.3f) - ph) - 0.5f) * 4f)
                    val tone = cl(0.08f + 0.55f * wr + 0.35f * (id - 0.5f) + 0.45f * l + band * 0.45f * xv[1])
                    withA(grad3(tone, c0, c1, c2), A(c))
                }
                mix(c, out, amt)
            }
        },
        colors = listOf(col("color", "Leaf", 0xFFE8AD30), col("dark", "Leaf, dark", 0xFF6E430A), col("light", "Leaf, light", 0xFFFFF0A8)),
    )

    fx(
        EffectType.PORCELAIN, "Porcelain", M,
        "Smooth white glaze with fine crackle and blue painted accents (Gloss: how often the shine moves).",
        listOf(amount(def = 1f), size("Pattern size", 0.45f), f("crackle", "Crackle", 0f, 1f, 0.6f, TrackHint.NOISE), f("mesh", "Crackle size", 0.4f, 4f, 1f, format = "×%.2f"), ch("pattern", "Painted", 0, "Blossoms", "Nothing", "Vines", "Lattice"), f("picture", "Paint the picture", 0f, 1f, 0.95f), speed("Gloss / loop", -4, 4, 1), seed()),
        recolor {
            val v = b8V(0.2f, 0.22f, 12f, p("crackle"))
            val m = v[0]; val el = v[1]; val ph = v[2]; val crackle = v[3]
            val bx = bounds.centerX(); val by = bounds.centerY()
            val pc = col("color"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            val xv = b8ChinaX(); val pattern = xv[0].toInt(); val cz = max(5f, m * 0.4f * xv[1])
            PixFn { c, x, y ->
                val px = x + 0.5f - bx; val py = y + 0.5f - by
                val l = lum(c)
                val round = 1f - 0.22f * min(1f, (px * px + py * py) / (el * el * 0.3f))
                val base = (0.86f + 0.14f * l) * round
                var r = 0.95f * base; var g = 0.96f * base; var b = 0.98f * base
                val brush = 0.7f + 0.6f * noise(px / (m * 0.2f), py / (m * 0.2f), 1)
                var paint = sm(0.62f, 0.2f, l) * xv[2]
                // painted blossoms on an offset grid, with a stem curling between them
                val row = floor(py / m + 0.5f).toInt()
                val off = if (Math.floorMod(row, 2) == 1) 0.5f else 0f
                val fx0 = (fr(px / m + off + 0.5f) - 0.5f) * m; val fy0 = (fr(py / m + 0.5f) - 0.5f) * m
                val d = sqrt(fx0 * fx0 + fy0 * fy0)
                val a = turnsOf(fy0, fx0) * 5f
                val petal = m * 0.3f * (0.62f + 0.38f * abs(cos(a * PIF)))
                if (pattern != 0) { if (pattern == 3 && min(abs(fr((px + py) / m) - 0.5f), abs(fr((px - py) / m) - 0.5f)) < 0.035f) paint = max(paint, 0.85f) } else if (d < petal && d > petal * 0.66f) paint = max(paint, 0.9f)
                else if (d < petal * 0.66f && d > m * 0.1f) paint = max(paint, 0.3f)
                else if (d < m * 0.065f) paint = max(paint, 0.95f)
                val stem = abs(py - (floor(py / m) + 0.5f) * m - sin(px / m * TAU) * m * 0.13f)
                if (stem < max(0.7f, m * 0.028f) && (pattern == 2 || pattern == 0 && d > petal + m * 0.05f)) paint = max(paint, 0.75f)
                val k = cl(paint * brush)
                r = lerp(r, pr, k); g = lerp(g, pg, k); b = lerp(b, pb, k)
                if (vor(px, py, cz, 5)[1] < 0.05f) {
                    val cr = crackle * 0.42f
                    r = lerp(r, 0.42f, cr); g = lerp(g, 0.36f, cr); b = lerp(b, 0.28f, cr)
                }
                val band = max(0f, 1f - abs(fr((px * 0.8f + py * 0.4f) / (el * 1.4f) - ph) - 0.5f) * 6f)
                val hx = px + el * 0.17f; val hy = py + el * 0.2f
                val hl = sm(1f, 0.2f, sqrt(hx * hx + hy * hy * 2.2f) / (el * 0.12f))
                val gl = band * 0.3f + hl * 0.7f
                mix(c, rgb(A(c), r + gl, g + gl, b + gl), amt)
            }
        },
        colors = listOf(col("color", "Paint", 0xFF1B46A8)),
    )

    fx(
        EffectType.CARD_FLIP_GRID, "Card flip grid", T, "Many small cards flip over to show the element.",
        reveal(n("cards", "Cards across", 2, 10, 5, TrackHint.PLAIN), ch("order", "Order", 0, "Corner to corner", "Side to side", "From the middle", "Random"), ch("flip", "Cards flip", 0, "Sideways", "Up and over"), seed()),
        pass {
            val v = b8CardV()
            val f = v[0]; val cx0 = v[4]; val cy0 = v[5]; val bw = v[6]; val bh = v[7]
            val across = v[8].toInt().coerceAtLeast(2)
            val cw = max(4f, bw / across)
            val rows = max(1, kotlin.math.ceil(bh / cw).toInt())
            val ch = bh / rows
            val order = v[9].toInt()
            val bc = col("color"); val br = rf(bc); val bg = gf(bc); val bb = bf(bc)
            b8Pass(v) { src, x, y, s ->
                val gx = (x - cx0) / cw; val gy = (y - cy0) / ch
                val i = floor(gx).toInt(); val j = floor(gy).toInt()
                if (i < 0 || j < 0 || i >= across || j >= rows) {
                    b8Dim(s, 1f, f)
                } else {
                    val late = when (order) { 1 -> if (v[11] > 0f) j.toFloat() / max(1, rows - 1) else i.toFloat() / (across - 1); 2 -> hyp(i - (across - 1) / 2f, j - (rows - 1) / 2f) / max(0.5f, hyp((across - 1) / 2f, (rows - 1) / 2f)); 3 -> hash(i, j, 3); else -> (i + j).toFloat() / max(1, across + rows - 2) }; val delay = late * 0.5f + hash(i, j, 2) * 0.1f
                    val q = cl((f - delay) / 0.4f)
                    val sc = abs(cos(q * PIF))
                    val lx = gx - i - 0.5f; val ly = gy - j - 0.5f
                    if (q >= 1f) s
                    else if (abs(lx) > sc * 0.5f) 0
                    else {
                        val ux = lx / max(sc, 0.001f)
                        if (q < 0.5f) {
                            val ex = (0.5f - abs(ux)) * cw; val ey = (0.5f - abs(ly)) * ch
                            val e = min(ex, ey)
                            val shade = 0.45f + 0.55f * sc
                            val dia = abs(ux) + abs(ly)
                            if (e < 0.6f) 0
                            else if (e < cw * 0.1f) b8Argb(1f, 0.93f * shade, 0.9f * shade, 0.82f * shade)
                            else if (abs(dia - 0.26f) < 0.05f || dia < 0.09f) b8Argb(1f, 0.97f * shade, 0.82f * shade, 0.42f * shade)
                            else b8Argb(1f, br * shade, bg * shade, bb * shade)
                        } else {
                            b8Dim(b8At(src, v, cx0 + (i + 0.5f + ux) * cw, y), 0.55f + 0.45f * sc)
                        }
                    }
                }
            }
        },
        colors = listOf(col("color", "Card back", 0xFF9C1F45)), clip = false,
    )

    fx(
        EffectType.PAGE_TURN_BOOK, "Page turn book", T, "A page turns over, showing the element underneath.",
        reveal(ch("spine", "Spine at", 0, "Left", "Right", "Top", "Bottom"), n("lines", "Lines of text", 0, 20, 11, TrackHint.PLAIN)),
        pass {
            val v = b8PageV(); val lines = v[8]
            val f = v[0]; val cy = v[3]; val left = v[4]; val top = v[5]; val bw = v[6]; val bh = v[7]
            val th = f * PIF; val ct = cos(th); val st = sin(th)
            val dist = bw * 2.6f
            val show = 1f - sm(0.82f, 1f, f)
            val pc = col("color"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            val gut = max(1.2f, bw * 0.02f)
            b8Pass(v) { _, x, y, s ->
                // the element lies on the right-hand page, in the lifted page's shadow
                val shadow = if (x > left) 1f - 0.45f * st * cl(1f - (x - left) / (bw * max(0.15f, abs(ct)))) else 1f
                var out = b8Dim(s, shadow)
                if (show > 0f) {
                    val dx = x - left
                    val den = dist * ct + dx * st
                    if (abs(den) > 1e-3f) {
                        val a = dx * dist / den
                        if (a >= 0f && a <= bw) {
                            val persp = dist / max(dist * 0.2f, dist - a * st)
                            val yy = cy + (y - cy) / persp
                            if (yy >= top && yy <= top + bh) {
                                val u0 = a / bw; val v0 = (yy - top) / bh
                                var shade = if (ct >= 0f) 1f - 0.32f * st else 0.84f - 0.16f * st
                                shade *= 0.8f + 0.2f * sm(0f, 0.16f, u0)
                                var r = pr * shade; var g = pg * shade; var b = pb * shade
                                val line = fr(v0 * lines)
                                if (u0 > 0.13f && u0 < 0.87f && v0 > 0.12f && v0 < 0.88f && line > 0.36f && line < 0.62f &&
                                    !(floor(v0 * lines).toInt() % 4 == 2 && u0 > 0.55f)
                                ) { r *= 0.45f; g *= 0.43f; b *= 0.42f }
                                if (min(min(a, bw - a), min(yy - top, top + bh - yy)) < gut * 0.6f) { r *= 0.62f; g *= 0.58f; b *= 0.5f }
                                out = b8Over(r, g, b, show, out)
                            }
                        }
                    }
                    if (abs(dx) < gut && y > top - gut && y < top + bh + gut) out = b8Over(0.35f, 0.18f, 0.1f, show, out)
                }
                out
            }
        },
        colors = listOf(col("color", "Page", 0xFFF4ECD8)), clip = false,
    )

    fx(
        EffectType.BLINDS_PULL, "Window blinds pull", T, "Roller blinds roll up with a slight swing.",
        reveal(f("swing", "Swing", 0f, 1f, 0.6f, TrackHint.PLAIN), ch("to", "Rolls to", 0, "Top", "Bottom", "Left", "Right"), f("slat", "Slat height", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b8BlindV()
            val f = v[0]; val el = v[1]; val mx = v[2]; val left = v[4]; val top = v[5]; val bw = v[6]; val bh = v[7]
            val sway = v[8] * el * 0.09f
            val bottom = top + (1f - f) * bh
            val roll = el * 0.055f
            val hw = 1f - sm(0.86f, 1f, f)
            val bc = col("color"); val br = rf(bc); val bg = gf(bc); val bb = bf(bc)
            b8Pass(v) { _, x, y, s ->
                var out = s
                val down = cl((y - top) / bh)
                val fx0 = x - sway * down
                val yb = bottom + sway * (x - mx) / bw
                if (fx0 >= left && fx0 <= left + bw && y >= top && y < yb && f < 1f) {
                    val bar = yb - y < el * 0.045f
                    var sh = 0.78f + 0.34f * sin(fr((y - yb) / (el * 0.1f * v[9])) * PIF)
                    sh *= 0.9f + 0.1f * sin((fx0 - left) / bw * PIF * 3f)
                    out = if (bar) b8Argb(1f, br * 0.5f, bg * 0.5f, bb * 0.5f) else b8Argb(1f, br * sh, bg * sh, bb * sh)
                }
                if (hw > 0f) {
                    // the pull cord and its ring
                    val cordX = mx + sway * 1.8f
                    val cy0 = bottom; val len = el * 0.14f
                    val along = (y - cy0) / len
                    if (along in 0f..1f && abs(x - (mx + sway * (1f + 0.8f * along))) < max(0.8f, el * 0.008f)) out = b8Over(0.95f, 0.92f, 0.85f, hw, out)
                    val rx = x - cordX; val ry = y - (cy0 + len + el * 0.03f)
                    if (abs(sqrt(rx * rx + ry * ry) - el * 0.03f) < max(0.9f, el * 0.011f)) out = b8Over(0.95f, 0.92f, 0.85f, hw, out)
                    // the roller
                    val t0 = (y - (top - roll)) / (roll * 1.6f)
                    if (t0 in 0f..1f && x > left - roll * 0.5f && x < left + bw + roll * 0.5f) {
                        val sh = 0.45f + 0.75f * sin(t0 * PIF)
                        val cap = if (x < left || x > left + bw) 0.45f else 1f
                        out = b8Over(br * sh * cap, bg * sh * cap, bb * sh * cap, hw, out)
                    }
                }
                out
            }
        },
        colors = listOf(col("color", "Fabric", 0xFFE7A23C)), clip = false,
    )

    fx(
        EffectType.GARAGE_DOOR, "Garage door", T, "Panels roll up in segments.",
        reveal(n("panels", "Panels", 3, 8, 4, TrackHint.PLAIN), ch("to", "Opens to", 0, "Top", "Bottom", "Left", "Right"), n("window", "Window row", 0, 8, 2, TrackHint.PLAIN), b("frame", "Brick frame", true)),
        pass {
            val v = b8GarageV()
            val f = v[0]; val el = v[1]; val left = v[4]; val top = v[5]; val bw = v[6]; val bh = v[7]
            val np = v[8].toInt().coerceAtLeast(2)
            val ph = bh / np
            val bottom = top + (1f - f) * bh
            val post = el * 0.07f
            val hw = if (v[10] > 0.5f) 1f - sm(0.86f, 1f, f) else 0f; val glassRow = v[9].toInt()
            val dc = col("color"); val dr = rf(dc); val dg = gf(dc); val db = bf(dc)
            b8Pass(v) { _, x, y, s ->
                var out = s
                if (x >= left && x <= left + bw && y >= top && y < bottom && f < 1f) {
                    val q = (y - top + f * bh) / ph
                    val row = floor(q).toInt()
                    val loc = q - row
                    val u0 = (x - left) / bw * 3f
                    val cell = u0 - floor(u0)
                    var sh = 0.92f
                    if (loc < 0.07f) sh = 0.38f else if (loc < 0.15f) sh = 1.18f
                    val inner = cell > 0.12f && cell < 0.88f && loc > 0.28f && loc < 0.82f
                    var glass = false
                    if (inner) {
                        if (row == glassRow) glass = true
                        else if (cell < 0.17f || loc < 0.36f) sh = 0.66f
                        else if (cell > 0.83f || loc > 0.74f) sh = 1.16f
                    }
                    // the drum's shade at the top, the panels turning away into it
                    val drum = 0.45f + 0.55f * sm(0f, ph * 0.6f, y - top)
                    out = if (glass) {
                        val g = if (fr((x - left + y - top) / (el * 0.22f)) < 0.3f) 0.2f else 0f
                        b8Argb(1f, (0.25f + g) * drum, (0.42f + g) * drum, (0.58f + g) * drum)
                    } else b8Argb(1f, dr * sh * drum, dg * sh * drum, db * sh * drum)
                    if (bottom - y < el * 0.035f) out = b8Argb(1f, 0.1f, 0.1f, 0.11f)
                    else if (abs(x - (left + bw * 0.5f)) < el * 0.07f && abs(y - (bottom - el * 0.08f)) < el * 0.016f) out = b8Argb(1f, 0.16f, 0.15f, 0.15f)
                }
                if (hw > 0f) {
                    val inPost = (x >= left - post && x < left) || (x > left + bw && x <= left + bw + post)
                    val lintel = y >= top - post * 1.5f && y < top && x >= left - post && x <= left + bw + post
                    if (lintel || (inPost && y >= top && y <= top + bh)) {
                        val brick = fr((y - top) / (post * 0.8f))
                        val off = if (floor((y - top) / (post * 0.8f)).toInt() % 2 == 0) 0f else 0.5f
                        val sh = if (brick < 0.14f || fr((x - left) / (post * 1.7f) + off) < 0.08f) 0.62f else 1f
                        out = b8Over(0.64f * sh, 0.3f * sh, 0.22f * sh, hw, out)
                    }
                }
                out
            }
        },
        colors = listOf(col("color", "Door", 0xFFD8DADF)), clip = false,
    )

    fx(
        EffectType.ELEVATOR_DOORS, "Elevator doors", T, "Metal doors slide apart.",
        reveal(ch("doors", "Doors slide", 0, "Sideways", "Up and down"), b("frame", "Door frame", true)),
        pass {
            val v = b8LiftV()
            val f = v[0]; val el = v[1]; val mx = v[2]; val left = v[4]; val top = v[5]; val bw = v[6]; val bh = v[7]
            val blink = v[8]
            val half = bw * 0.5f
            val open = f * half
            val jamb = el * 0.08f
            val head = el * 0.17f
            val hw = if (v[9] > 0.5f) 1f - sm(0.86f, 1f, f) else 0f
            val dc = col("color"); val dr = rf(dc); val dg = gf(dc); val db = bf(dc)
            val lamp = col("lamp")
            val grain = max(1f, el * 0.012f)
            b8Pass(v) { _, x, y, s ->
                var out = b8Dim(s, 0.6f + 0.4f * f)
                val dx = x - mx
                if (abs(dx) <= half && y >= top && y <= top + bh && abs(dx) > open && f < 1f) {
                    // place on the door's own face, which slides with it
                    val a = abs(dx) - open
                    var sh = 0.68f + 0.42f * sm(0f, half, a) * (if (dx < 0f) 0.55f else 1f) +
                        (noise(floor((a + (if (dx < 0f) 0f else half)) / grain), (y - top) / (el * 0.5f), 3) - 0.5f) * 0.24f
                    val inset = min(min(a - half * 0.14f, half * 0.86f - a), min(y - top - bh * 0.07f, top + bh * 0.93f - y))
                    if (abs(inset) < max(0.8f, el * 0.01f)) sh *= 0.62f
                    if (a < max(1f, el * 0.015f)) sh = 0.22f
                    out = b8Argb(1f, dr * sh, dg * sh, db * sh)
                }
                if (hw > 0f) {
                    val outer = half + jamb
                    if (abs(dx) <= outer && y >= top - head && y <= top + bh + jamb * 0.4f && (abs(dx) > half || y < top || y > top + bh)) {
                        var sh = if (abs(dx) > outer - jamb * 0.25f || y < top - head + jamb * 0.25f) 1.25f else 0.62f
                        if (y > top + bh) sh = 0.4f
                        var r = 0.55f * sh; var g = 0.47f * sh; var b = 0.34f * sh
                        // floor indicator: a dark plate with a blinking up arrow
                        val ay = (y - (top - head * 0.52f)) / (head * 0.32f)
                        if (abs(dx) < el * 0.14f && abs(ay) < 1.3f) { r = 0.07f; g = 0.07f; b = 0.08f }
                        if (abs(ay) < 1f && abs(dx) < (ay + 1f) * el * 0.045f) {
                            val on = 0.45f + 0.55f * blink
                            r = rf(lamp) * on; g = gf(lamp) * on; b = bf(lamp) * on
                        }
                        out = b8Over(r, g, b, hw, out)
                    }
                }
                out
            }
        },
        colors = listOf(col("color", "Doors", 0xFFBFC6CF), col("lamp", "Indicator", 0xFFFF9A1F)), clip = false,
    )

    fx(
        EffectType.SPIN_DOOR, "Theater spin door", T, "A rotating door swings the element in.",
        reveal(n("turns", "Half turns", 1, 3, 2, TrackHint.PLAIN), ch("axis", "Turns about", 0, "Upright axis", "Lying axis"), ch("dir", "Direction", 0, "Forward", "Back")),
        pass {
            val v = b8SpinV()
            val f = v[0]; val el = v[1]; val mx = v[2]; val cy = v[3]; val left = v[4]; val top = v[5]; val bw = v[6]; val bh = v[7]
            val phi = v[8]; val ct = cos(phi); val st = sin(phi)
            val half = bw * 0.5f
            val dist = bw * 2.4f
            val hw = 1f - sm(0.86f, 1f, f)
            val dc = col("color"); val dr = rf(dc); val dg = gf(dc); val db = bf(dc)
            b8Pass(v) { src, x, y, _ ->
                var out = 0
                val dx = x - mx
                val den = dist * ct - dx * st
                if (abs(den) > 1e-3f) {
                    val a = dx * dist / den
                    val persp = dist / max(dist * 0.3f, dist + a * st)
                    val yy = cy + (y - cy) / persp
                    if (abs(a) <= half && yy >= top && yy <= top + bh) {
                        if (ct >= 0f) {
                            out = b8Dim(b8At(src, v, mx + a, yy), 0.45f + 0.55f * ct)
                        } else {
                            val sh = 0.45f + 0.6f * -ct
                            val u0 = (a + half) / bw; val v0 = (yy - top) / bh
                            val px0 = abs(u0 - 0.5f); val py0 = if (v0 < 0.5f) abs(v0 - 0.28f) else abs(v0 - 0.74f) * 0.92f
                            val border = min(min(u0, 1f - u0), min(v0, 1f - v0))
                            val panel = max(px0 - 0.32f, py0 - 0.17f)
                            val gold = border < 0.035f || abs(panel) < 0.014f
                            val kx = (u0 - 0.86f) * bw; val ky = (v0 - 0.52f) * bh
                            out = if (gold || kx * kx + ky * ky < el * el * 0.0014f) b8Argb(1f, 0.98f * sh, 0.78f * sh, 0.3f * sh) else {
                                val wood = sh * (if (panel < 0f) 0.82f else 1f) * (0.9f + 0.1f * sin(u0 * 46f + sin(v0 * 9f) * 2f))
                                b8Argb(1f, dr * wood, dg * wood, db * wood)
                            }
                        }
                    }
                }
                // seen edge on, the panel still has its thickness
                if (abs(ct) < 0.25f && abs(dx) < max(1f, el * 0.022f) && y >= top && y <= top + bh) out = b8Argb(1f, 0.75f, 0.56f, 0.2f)
                if (hw > 0f) {
                    // brass pivots above and below
                    for (k in 0..1) {
                        val ry = y - (if (k == 0) top - el * 0.04f else top + bh + el * 0.04f)
                        val d = sqrt(dx * dx + ry * ry) / (el * 0.04f)
                        if (d < 1f) {
                            val sh = 1.15f - 0.55f * d
                            out = b8Over(0.95f * sh, 0.74f * sh, 0.28f * sh, hw, out)
                        }
                    }
                }
                out
            }
        },
        colors = listOf(col("color", "Door", 0xFF9B2231)), clip = false,
    )

    fx(
        EffectType.ZOOM_THROUGH_HOLE, "Zoom through hole", T, "The camera dives through a circle into the element.",
        reveal(
            ch("shape", "Hole shape", 0, "Circle", "Square", "Diamond"), n("stones", "Stones around", 4, 32, 14, TrackHint.PLAIN),
            f("x", "Hole position X", -0.15f, 0.15f, 0f, format = "%.2f"), f("y", "Hole position Y", -0.15f, 0.15f, 0f, format = "%.2f"),
        ),
        pass {
            val v = b8HoleV(); val shape = v[8].toInt(); val stones = v[9]
            val f = v[0]; val el = v[1]; val mx = v[2]; val cy = v[3]
            val hole = el * (0.09f + 0.8f * f * f)
            val outer = hole + el * (0.42f + 0.5f * f)
            val sc = 0.3f + 0.7f * f
            val wa = 1f - sm(0.68f, 1f, f)
            val wc = col("color"); val wr = rf(wc); val wg = gf(wc); val wb = bf(wc)
            val rim = max(1f, el * 0.03f)
            b8Pass(v) { src, x, y, s ->
                if (f >= 1f) s else {
                    val dx = x - mx; val dy = y - cy
                    val d = when (shape) { 1 -> max(abs(dx), abs(dy)); 2 -> (abs(dx) + abs(dy)) * 0.7071f; else -> sqrt(dx * dx + dy * dy) }
                    var out = 0
                    if (d < hole + 0.5f) out = b8Dim(sample(src, mx + dx / sc, cy + dy / sc), 1f - 0.6f * (1f - f) * sm(0.55f, 1f, d / hole))
                    if (d > hole && d < outer && wa > 0f) {
                        // rings of tunnel stones, sized with the hole so they rush past
                        val ring = ln(d / hole) * 5f
                        val k = floor(ring).toInt()
                        val seg = turnsOf(dy, dx) * stones + k * 0.5f
                        var sh = (0.55f + 0.13f * min(4f, ring)) * (0.86f + 0.28f * hash(k, Math.floorMod(floor(seg).toInt(), stones.toInt()), 4))
                        if (fr(ring) < 0.1f || fr(seg) < 0.05f) sh *= 0.45f
                        var r = wr * sh; var g = wg * sh; var b = wb * sh
                        if (d < hole + rim) { r = 1f; g = 0.86f; b = 0.5f }
                        val edge = 1f - sm(outer - el * 0.18f, outer, d)
                        out = b8Over(r, g, b, wa * edge * min(1f, d - hole), out)
                    }
                    out
                }
            }
        },
        colors = listOf(col("color", "Tunnel", 0xFF6B5A8E)), clip = false,
    )

    fx(
        EffectType.WHIP_CUT_LEFT, "Whip cut left", T, "Blurry rapid pan reveals the element at the end.",
        reveal(f("blur", "Blur", 0f, 1f, 0.6f, TrackHint.SOFTNESS), ch("dir", "Moves", 0, "Left", "Right", "Up", "Down"), f("streaks", "Streaks", 0f, 1f, 0.95f), f("lane", "Streak width", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), seed()),
        pass {
            val v = b8WhipV()
            val f = v[0]; val el = v[1]; val mx = v[2]; val cy = v[3]; val bh = v[7]
            val off = (1f - f) * (1f - f) * el * 1.7f
            val len = (1f - f) * el * (0.2f + 1.8f * v[8])
            val fade = sm(0f, 0.3f, f)
            val rush = sin(f * PIF)
            val lane = max(2f, el * 0.045f * v[9])
            val lc = col("color"); val lr = rf(lc); val lg = gf(lc); val lb = bf(lc)
            b8Pass(v) { src, x, y, s ->
                if (f >= 1f) s else {
                    var sa = 0f; var sr = 0f; var sg = 0f; var sbl = 0f
                    for (k in 0 until 16) {
                        val c = b8At(src, v, x - off + len * (k / 15f - 0.5f), y)
                        val a = A(c) / 255f
                        sa += a; sr += rf(c) * a; sg += gf(c) * a; sbl += bf(c) * a
                    }
                    var out = if (sa > 0f) b8Argb(min(1f, sa / 16f * (1f + (1f - f) * 0.8f)) * fade, sr / sa, sg / sa, sbl / sa) else 0
                    val ry = y - cy
                    if (rush > 0.001f && abs(ry) < bh * 0.5f) {
                        val row = floor(ry / lane).toInt()
                        val env = cl(1f - abs(x - mx) / (el * 0.95f))
                        val n = noise((x - mx) / (el * 0.4f) + f * 7f + hash(row, 1) * 20f, row * 3.1f, 5)
                        val a = rush * env * sm(0.5f, 0.75f, n) * v[10]
                        val white = hash(row, 2) > 0.5f
                        out = b8Over(if (white) 1f else lr, if (white) 1f else lg, if (white) 1f else lb, a, out)
                    }
                    out
                }
            }
        },
        colors = listOf(col("color", "Streaks", 0xFF7FB6FF)), clip = false,
    )

    fx(
        EffectType.DOLLY_REVEAL, "Dolly reveal", T, "The element comes from far away with perspective growth.",
        reveal(f("tilt", "Perspective", 0f, 1f, 0.6f, TrackHint.PLAIN), f("side", "Comes from the side", -1f, 1f, 0f), f("rise", "Comes from above", -1f, 1f, 0.6f), f("dark", "Dark when far", 0f, 1f, 0.35f)),
        warp {
            val v = b8DollyV()
            val f = v[0]; val sc = v[1]; val mx = v[2]; val my = v[3]; val half = v[4]; val key = v[5]; val alpha = v[6]; val ny = v[7]; val nx = v[8]; val dark = v[9]
            when {
                f >= 0.999f -> null
                else -> WarpFn { x, y, o ->
                    val vy = (y - ny) / sc
                    val wide = sc * max(0.35f, 1f + key * (vy / half))
                    o[0] = mx + (x - nx) / wide
                    o[1] = my + vy
                    o[2] = alpha
                    o[3] = -(1f - sc) * dark
                }
            }
        },
        clip = false,
    )
}

/** Shown, scale, middle x, middle y, half height, keystone, alpha, the middle's y on screen. */
internal fun Gx.b8DollyV(): FloatArray {
    val f = rev.first
    val sc = 0.05f + 0.95f * f * f
    val half = max(4f, bounds.height() * 0.5f)
    return floatArrayOf(
        f, sc, bounds.centerX(), bounds.centerY(), half, p("tilt") * (1f - f) * 0.75f, sm(0f, 0.25f, f),
        bounds.centerY() - bounds.height() * p("rise") * (1f - sc), bounds.centerX() + bounds.width() * p("side") * (1f - sc), p("dark"),
    )
}
