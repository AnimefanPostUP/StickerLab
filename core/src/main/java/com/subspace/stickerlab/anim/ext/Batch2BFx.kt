package com.subspace.stickerlab.anim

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

/*
 * Stylize batch 2, second half: game screens, text and data renderings, craft materials and boards.
 * Grids hang on the element's center and are sized from its bounds (with a pixel floor), so they
 * hold still and stay recognisable when zoomed out. The shader ports are in `GpuBatch2b.kt`.
 */

private const val TF = 6.2831855f

/** The nine brick colors of the Lego plate. */
private val BRICKS = intArrayOf(
    0xFFD01012.toInt(), 0xFFF78F14.toInt(), 0xFFF6CE1C.toInt(), 0xFF2E9E46.toInt(), 0xFF1B6FC4.toInt(),
    0xFFF4F4F0.toInt(), 0xFF202024.toInt(), 0xFFD9B98A.toInt(), 0xFF8A4A2A.toInt(),
)

private fun brickOf(r: Float, g: Float, b: Float): Int {
    var best = 0; var bd = 1e9f
    for (k in BRICKS.indices) {
        val q = BRICKS[k]
        val dr = r - ((q shr 16) and 0xFF) / 255f; val dg = g - ((q shr 8) and 0xFF) / 255f; val db = b - (q and 0xFF) / 255f
        val d = dr * dr * 0.3f + dg * dg * 0.59f + db * db * 0.11f
        if (d < bd) { bd = d; best = k }
    }
    return best
}

internal fun GenReg.batch2BFx() {
    val S = EffectGroup.STYLIZE
    fun base(vararg more: com.subspace.stickerlab.data.ParamSpec) = listOf(amount(def = 1f)) + more

    // 21 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SPRITE_FLICKER, "Sprite sheet flicker", S,
        "An old-console sprite whose alternate lines drop out where the hardware runs out, rolling down it.",
        base(size("Pixel size", 0.5f), speed("Flicker rolls / loop"),
            f("band", "Drop-out height", 0f, 0.7f, 0.22f, TrackHint.HEIGHT), b("outline", "Outline", true), n("levels", "Color levels", 1, 8, 3, TrackHint.PLAIN)),
        pass {
            val v = b2Values(this, EffectType.SPRITE_FLICKER)
            val band = v[12]; val outline = v[13] > 0.5f; val levels = v[14]
            val cell = v[1]; val flip = v[2]; val ph = v[3]
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val mx = cx + (i + 0.5f) * cell; val my = cy + (j + 0.5f) * cell
                    val pic = tap(mx, my)
                    var o = 0
                    if (al(pic) >= 0.5f) {
                        fun q(k: Float) = floor(cl(k) * levels + 0.5f) / levels
                        o = c(q(rf(pic)), q(gf(pic)), q(bf(pic)))
                    } else if (outline && (al(tap(mx - cell, my)) >= 0.5f || al(tap(mx + cell, my)) >= 0.5f || al(tap(mx, my - cell)) >= 0.5f || al(tap(mx, my + cell)) >= 0.5f)) {
                        o = c(0.04f, 0.02f, 0.08f)
                    }
                    if (o == 0) return@B2Px 0
                    val row = (my - bounds.top) / max(1f, bounds.height())
                    var away = abs(row - (ph * 1.5f - 0.25f))
                    away = min(away, abs(row - (ph * 1.5f - 0.25f) - 1.5f))
                    if (mod(j + flip, 2f) > 0.5f) {
                        if (away < band) return@B2Px 0
                        o = mul(o, 0.82f)
                    }
                    o
                }
            }
        },
        clip = false,
    )

    // 22 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.TILE_MAP_STYLE, "Tile map style", S,
        "Rebuilt from 8×8 game tiles: brick, sand, grass, water, stone and flowers, picked by color.",
        base(size("Tile size", 0.5f), speed("Water waves"),
            ch("only", "Tiles", 0, "By color", "Cobbles", "Stone", "Brick", "Sand", "Grass", "Water", "Flowers"), f("detail", "Tile drawing", 0f, 3f, 1f, TrackHint.CONTRAST, "×%.2f"), f("border", "Tile borders", 0f, 1f, 0f, TrackHint.OPACITY)),
        pass {
            val v = b2Values(this, EffectType.TILE_MAP_STYLE)
            val only = v[12].toInt(); val detail = v[13]; val border = v[14]
            val cell = v[1]; val ph = v[2]
            val tmp = FloatArray(3)
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    if (al(pic) < 0.3f) return@B2Px 0
                    val px = min(7f, floor((x - cx - i * cell) / cell * 8f)); val py = min(7f, floor((y - cy - j * cell) / cell * 8f))
                    hsv(pic, tmp)
                    var cr = floor(rf(pic) * 4f + 0.5f) / 4f; var cg = floor(gf(pic) * 4f + 0.5f) / 4f; var cb = floor(bf(pic) * 4f + 0.5f) / 4f
                    var k = 1f
                    val n0 = hash(px.toInt(), py.toInt(), 1)
                    val kind = if (only > 0) only else when {
                        tmp[2] < 0.3f -> 1
                        tmp[1] < 0.22f -> 2
                        tmp[0] < 0.07f || tmp[0] > 0.86f -> 3
                        tmp[0] < 0.2f -> 4
                        tmp[0] < 0.45f -> 5
                        tmp[0] < 0.74f -> 6
                        else -> 7
                    }
                    when (kind) {
                        1 -> { // cobbles
                            val qx = mod(px + (if (py >= 4f) 2f else 0f), 4f); val qy = mod(py, 4f)
                            k = if (qx < 0.5f || qy < 0.5f) 1.9f else if (qx > 2.5f || qy > 2.5f) 0.6f else 1.1f
                            cr += 0.12f; cg += 0.12f; cb += 0.14f
                        }
                        2 -> k = if (px < 0.5f || py < 0.5f) 1.12f else if (px > 6.5f || py > 6.5f) 0.62f else if (abs(px - py) < 0.5f && px < 4.5f && px > 1.5f) 1.15f else 0.93f
                        3 -> k = if (mod(py, 4f) > 2.5f || mod(px + (if (py >= 4f) 4f else 0f), 8f) > 6.5f) 1.55f else if (n0 < 0.15f) 0.8f else 1f
                        4 -> k = if (n0 < 0.18f) 0.76f else if (n0 > 0.85f) 1.22f else 1f
                        5 -> {
                            val blade = hash(px.toInt(), floor((py + mod(px, 3f)) / 3f).toInt(), 2)
                            k = if (blade < 0.28f) 1.35f else if (blade < 0.55f) 0.68f else 1f
                        }
                        6 -> {
                            val crest = mod(py + floor(sin(px * 0.7853982f + ph * TF + i * 2f) * 1.5f + 0.5f), 4f)
                            k = if (crest < 0.5f) 1.6f else if (crest > 2.5f) 0.82f else 1f
                        }
                        else -> {
                            val fx0 = abs(px - 3.5f); val fy = abs(py - 3.5f)
                            if (fx0 < 1f && fy < 1f) { cr = 1f; cg = 0.85f; cb = 0.2f }
                            else if ((fx0 < 1f && fy < 3f) || (fy < 1f && fx0 < 3f)) k = 1.5f else k = 0.7f
                        }
                    }
                    if (detail != 1f) k = max(0f, 1f + (k - 1f) * detail)
                    if (border > 0f && (px < 0.5f || py < 0.5f)) k *= 1f - border
                    c(cr * k, cg * k, cb * k)
                }
            }
        },
        clip = false,
    )

    // 23 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.MODE7_FLOOR, "Mode 7 floor", S,
        "The picture tiled onto a flat floor that scrolls toward you under a sunset sky, console style.",
        base(size("Tile size", 0.5f), speed("Tiles / loop"), f("horizon", "Horizon", 0f, 1f, 0.3f).down(),
            f("sun", "Sun size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("camera", "Camera height", 0.15f, 2f, 0.55f, TrackHint.HEIGHT), n("drift", "Tiles sideways / loop", -4, 4, 0, TrackHint.SPEED), b("check", "Checkered floor", true)),
        pass {
            val v = b2Values(this, EffectType.MODE7_FLOOR)
            val sun = v[12]; val check = v[13] > 0.5f; val drift = v[14]; val camera = v[15]; val warm = col("color3") or (0xFF shl 24)
            val e = v[0]; val ph = v[1]; val scale = v[2]
            val sky = col("color"); val ground = col("color2")
            val hy = bounds.top + bounds.height() * p("horizon")
            val bw = max(2f, bounds.width()); val bh = max(2f, bounds.height())
            b2 {
                B2Px { x, y, _ ->
                    val dy = y - hy
                    if (dy <= 0f) {
                        val k = sm(0f, e * 1.1f, -dy)
                        var o = mixRgb(warm, sky or (0xFF shl 24), k)
                        // a striped setting sun
                        val sx = x - cx; val sy = y - hy
                        val r = sqrt(sx * sx + sy * sy)
                        if (sun > 0f && r < e * sun && fr(sy / (e * 0.055f)) > -sy / (e * 0.6f) - 0.12f) o = mixRgb(c(1f, 0.93f, 0.5f), c(1f, 0.4f, 0.45f), sm(-e * sun, 0f, sy))
                        return@B2Px o
                    }
                    val d = max(0.75f, dy)
                    val wx = (x - cx) / d * e * camera / (bw * scale) + drift
                    val wz = e * camera / d / scale + ph
                    var o = if (!check || mod(floor(wx * 2f + 0.5f) + floor(wz * 2f), 2f) < 0.5f) ground or (0xFF shl 24) else mul(ground, 0.68f)
                    val pic = tap(bounds.left + fr(wx + 0.5f) * bw, bounds.top + (1f - fr(wz)) * bh)
                    o = over(pic, o)
                    mixRgb(o, warm, 1f - sm(0f, e * 0.22f, dy))
                }
            }
        },
        colors = listOf(col("color", "Sky", 0xFF4B2A8A), col("color2", "Floor", 0xFF2FA36B), col("color3", "Horizon glow", 0xFFFFB873)),
        clip = false,
    )

    // 24 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.ASCII_COLOR_MATRIX, "Ascii color matrix", S,
        "Colored text characters on black, heavier where brighter, with light running down the columns.",
        base(size("Character size", 0.5f), speed("Waves / loop"), seed(),
            ch("chars", "Characters", 0, "Symbols", "Letters", "Numbers", "0 and 1"), f("trail", "Light length", 0.05f, 1f, 0.3f, TrackHint.HEIGHT), f("back", "Background", 0f, 0.8f, 0.14f, TrackHint.OPACITY), ang("turn", "Text angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.ASCII_COLOR_MATRIX)
            val chars = v[12].toInt(); val back = v[13]; val from = v[14]
            val cw = v[1]; val ch = cw * 1.45f; val ph = v[2]
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cw); val j = floor((y - cy) / ch)
                    val x0 = cx + i * cw; val y0 = cy + j * ch
                    val pic = avg(x0, y0, cw, ch)
                    if (al(pic) < 0.3f) return@B2Px 0
                    val gl = if (chars == 0) 36 + min(8, (lum(pic) * 8.99f).toInt()) else {
                        val pick = hash(i.toInt(), j.toInt(), 6)
                        if (chars == 1) 10 + min(25, (pick * 26f).toInt()) else if (chars == 2) min(9, (pick * 10f).toInt()) else if (pick < 0.5f) 0 else 1
                    }
                    val on = glyph(gl, x, y, x0 + cw * 0.08f, y0 + ch * 0.08f, cw * 0.84f, ch * 0.84f)
                    val run = fr(j * 0.07f - ph + hash(i.toInt(), 0, 4))
                    val head = sm(from, 1f, run)
                    if (on < 0.5f) return@B2Px c(rf(pic) * back, gf(pic) * back + head * 0.08f, bf(pic) * back, 0.94f)
                    var o = sat(pic or (0xFF shl 24), 1.5f)
                    o = mul(o, 1.05f + 0.35f * head)
                    mixRgb(o, c(0.8f, 1f, 0.85f), head * head * 0.6f)
                }
            }
        },
        clip = false,
    )

    // 25 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.BRAILLE_DOTS, "Braille dots", S,
        "Built from 2×4 Braille cells: brighter places raise more of the dots.",
        base(size("Cell size", 0.5f), speed("Ripples / loop"), b("colored", "Picture colors", true),
            f("dot", "Dot fill", 0.4f, 1.5f, 1f, TrackHint.WIDTH, "×%.2f"), b("flat", "Show the flat dots", true), f("wave", "Ripple strength", 0f, 0.8f, 0.16f), ang("turn", "Grid angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.BRAILLE_DOTS)
            val fill = v[12]; val flat = v[13] > 0.5f; val wave = v[14]
            val cw = v[1]; val ch = cw * 2f; val ph = v[2]; val colored = v[3] > 0.5f
            val dot = col("color"); val card = col("color2")
            b2 {
                B2Px { x, y, s ->
                    val half = cw * 0.5f
                    val i = floor((x - cx) / half); val j = floor((y - cy) / half)
                    val mx = cx + (i + 0.5f) * half; val my = cy + (j + 0.5f) * half
                    val pic = tap(mx, my)
                    if (al(pic) < 0.5f && al(s) < 0.5f) return@B2Px 0
                    var o = withAl(card, max(al(s), al(pic)))
                    if (al(pic) < 0.5f) return@B2Px o
                    // the order in which a cell's dots come up
                    val k = mod(j, 4f) * 2f + mod(i, 2f)
                    val order = when (k.toInt()) { 0 -> 0f; 1 -> 4f; 2 -> 6f; 3 -> 2f; 4 -> 3f; 5 -> 7f; 6 -> 5f; else -> 1f }
                    val lv = lum(pic) + wave * sin(TF * (ph - (floor((x - cx) / cw) + floor((y - cy) / ch)) * 0.11f))
                    val d = sqrt((x - mx) * (x - mx) + (y - my) * (y - my))
                    val lit = lv > (order + 0.3f) / 9f
                    val cover = cov(d - half * (if (lit) 0.43f else 0.16f) * fill)
                    if (!lit && !flat) return@B2Px o
                    val c0 = if (lit) { if (colored) mixRgb(sat(pic or (0xFF shl 24), 1.3f), -1, 0.15f) else dot or (0xFF shl 24) } else mixRgb(card or (0xFF shl 24), -1, 0.25f)
                    o = over(withAl(c0, cover), o)
                    o
                }
            }
        },
        colors = listOf(col("color", "Dot color", 0xFFF2F2FF), col("color2", "Card", 0xFF15161E)),
        clip = false,
    )

    // 26 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.HEX_DUMP, "Hex dump", S,
        "A terminal window of hex bytes, the picture showing through as the color of the digits.",
        base(size("Text size", 0.5f), speed("Scrolls / loop"), seed(),
            ch("digits", "Digits", 0, "Hex", "Binary", "Decimal"), f("glow", "Picture behind the text", 0f, 1f, 0.3f, TrackHint.OPACITY), f("idle", "Idle digits brightness", 0f, 1f, 0.45f, TrackHint.OPACITY), ang("turn", "Window tilt", 0f)),
        pass {
            val v = b2Values(this, EffectType.HEX_DUMP)
            val glow = v[12]; val idle = v[13]; val top = v[14]; val window = withA(col("color2"), 242)
            val e = v[0]; val cw = v[1]; val ch = cw * 1.6f; val shift = v[2]
            val text = col("color")
            val l = bounds.left - cw * 5.5f; val tp = bounds.top - e * 0.08f; val r = bounds.right + e * 0.08f; val bt = bounds.bottom + e * 0.08f
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val i = floor((x - l) / cw); val j = floor((y - tp) / ch)
                    val x0 = l + i * cw; val y0 = tp + j * ch
                    val row = mod(j + shift, 16f)
                    val bgc = window
                    val pic = avg(x0, y0, cw, ch)
                    val addr = i < 4f
                    if (!addr && (i < 5f || mod(i - 5f, 3f) > 1.5f)) return@B2Px if (al(pic) > 0.5f) over(withAl(pic, glow), bgc) else bgc
                    var gl = (hash(i.toInt(), row.toInt(), 8) * top).toInt()
                    if (addr) gl = if (i < 2f) 0 else if (i < 3f) row.toInt() else 0
                    val on = glyph(gl, x, y, x0 + cw * 0.08f, y0 + ch * 0.14f, cw * 0.82f, ch * 0.72f)
                    if (on < 0.5f) return@B2Px if (al(pic) > 0.5f && !addr) over(withAl(pic, glow), bgc) else bgc
                    if (addr) return@B2Px c(0.55f, 0.6f, 0.68f)
                    if (al(pic) > 0.5f) mixRgb(sat(pic or (0xFF shl 24), 1.4f), -1, 0.3f) else mul(text, idle)
                }
            }
        },
        colors = listOf(col("color", "Idle digits", 0xFF5CFF8A), col("color2", "Window", 0xFF080D12)),
        clip = false,
    )

    // 27 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.BINARY_SKIN, "Binary rain skin", S,
        "The shape skinned in falling 0s and 1s, each digit growing with the brightness under it.",
        base(size("Digit size", 0.5f), speed("Fall / loop"), seed(),
            ch("chars", "Characters", 0, "0 and 1", "Numbers", "Letters"), f("head", "Bright heads", 0f, 1f, 0.75f, TrackHint.EXPOSURE), f("tint", "Tint strength", 0f, 1f, 0.25f, TrackHint.OPACITY), ang("turn", "Fall direction", 0f)),
        pass {
            val v = b2Values(this, EffectType.BINARY_SKIN)
            val chars = v[12].toInt(); val bright = v[13]; val tintK = v[14]
            val cw = v[1]; val ch = cw * 1.3f; val move = v[2]
            val tint = col("color")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val i = floor((x - cx) / cw)
                    val shift = move + hash(i.toInt(), 0, 2) * 8f
                    val j = floor((y - cy) / ch - shift)
                    val x0 = cx + i * cw; val y0 = cy + (j + shift) * ch
                    var pic = tap(x0 + cw * 0.5f, y0 + ch * 0.5f)
                    if (al(pic) < 0.5f) pic = s
                    val lv = lum(pic)
                    val row = mod(j, 8f)
                    val pick = hash(i.toInt(), row.toInt(), 5)
                    val gl = if (chars == 1) min(9, (pick * 10f).toInt()) else if (chars == 2) 10 + min(25, (pick * 26f).toInt()) else if (pick < 0.5f) 0 else 1
                    val sc = 0.5f + 0.5f * lv
                    val gw = cw * 0.92f * sc; val gh = ch * 0.96f * sc
                    val on = glyph(gl, x, y, x0 + (cw - gw) * 0.5f, y0 + (ch - gh) * 0.5f, gw, gh)
                    if (on < 0.5f) return@B2Px c(rf(pic) * 0.22f, gf(pic) * 0.22f, bf(pic) * 0.25f, al(s))
                    var o = mixRgb(pic or (0xFF shl 24), tint or (0xFF shl 24), tintK)
                    o = mul(o, 1.25f)
                    if (row > 6.5f) o = mixRgb(o, -1, bright) else o = mul(o, 0.65f + row * 0.06f)
                    withAl(o, al(s))
                }
            }
        },
        colors = listOf(col("color", "Glow tint", 0xFF6CFFB0)),
    )

    // 28 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PUNCH_CARD, "Punch card", S,
        "A tan data card with the picture punched into it as columns of holes, read by a scanning line.",
        base(size("Hole size", 0.5f), speed("Reads / loop"), seed(),
            ch("shape", "Holes", 0, "Slots", "Round", "Diamonds"), f("corner", "Cut corner", 0f, 0.6f, 0.12f, TrackHint.WIDTH), f("beam", "Scan line width", 0.3f, 8f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Card tilt", 0f)),
        pass {
            val v = b2Values(this, EffectType.PUNCH_CARD)
            val shape = v[12].toInt(); val beam = v[1] * v[13]; val corner = v[14]; val light = col("color2") or (0xFF shl 24)
            val e = v[0]; val cw = v[1]; val ch = cw * 1.6f; val ph = v[2]; val moving = v[3] > 0.5f
            val card = col("color")
            val l = bounds.left - e * 0.13f; val tp = bounds.top - e * 0.11f; val r = bounds.right + e * 0.13f; val bt = bounds.bottom + e * 0.11f
            // a wide line starts and ends outside the card, so it does not jump back in sight
            val over = max(0f, beam - cw); val read = l - over + ph * (r - l + 2f * over)
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f || (x - l) + (y - tp) < e * corner) return@B2Px 0
                    val i = floor((x - cx) / cw); val j = floor((y - cy) / ch)
                    val x0 = cx + i * cw; val y0 = cy + j * ch
                    val pic = avg(x0, y0, cw, ch)
                    val dark = (1f - lum(pic)) * al(pic)
                    var o = card or (0xFF shl 24)
                    if (mod(j, 2f) < 0.5f) o = mul(card, 0.96f)
                    val hx = x - x0 - cw * 0.5f; val hy = y - y0 - ch * 0.5f
                    val punched = al(pic) > 0.4f && dark + 0.12f > hash(i.toInt(), j.toInt(), 9) * 0.55f
                    if (punched) {
                        o = mixRgb(o, c(0.1f, 0.07f, 0.05f), cov(if (shape == 1) sqrt(hx * hx + hy * hy) - cw * 0.42f else if (shape == 2) (abs(hx) * 1.4f + abs(hy)) * 0.7f - cw * 0.42f else box(hx, hy, cw * 0.33f, ch * 0.4f)))
                    } else if (cw >= 5f) {
                        if (glyph(mod(j, 10f).toInt(), x, y, x0 + cw * 0.28f, y0 + ch * 0.25f, cw * 0.44f, ch * 0.5f) > 0.5f) o = mul(o, 0.72f)
                    }
                    if (moving) {
                        val d = abs(x - read)
                        if (d < beam) o = mixRgb(o, light, (1f - d / beam) * (if (punched && abs(hx) < cw * 0.33f) 0.95f else 0.4f))
                    }
                    o
                }
            }
        },
        colors = listOf(col("color", "Card", 0xFFDFC48C), col("color2", "Scan line", 0xFFFF4026)),
        clip = false,
    )

    // 29 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.STITCH_CHART, "Cross stitch chart", S,
        "A printed cross stitch pattern: colored squares with symbols on a grid, the working row highlighted.",
        base(size("Square size", 0.5f), speed("Row passes / loop"),
            b("symbols", "Symbols", true), n("every", "Thick line every", 2, 20, 5, TrackHint.PLAIN), ch("way", "Working line", 0, "Rows", "Columns"), f("mark", "Working line strength", 0f, 1f, 0.42f, TrackHint.OPACITY)),
        pass {
            val v = b2Values(this, EffectType.STITCH_CHART)
            val symbols = v[12] > 0.5f; val every = v[13]; val across = v[14] > 0.5f; val mark = v[15]; val pen = col("color2") or (0xFF shl 24)
            val e = v[0]; val cell = v[1]; val ph = v[2]; val moving = v[3] > 0.5f
            val cloth = col("color")
            val l = bounds.left - e * 0.08f; val tp = bounds.top - e * 0.08f; val r = bounds.right + e * 0.08f; val bt = bounds.bottom + e * 0.08f
            val hl = if (across) l + ph * (r - l) else tp + ph * (bt - tp)
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val lx = x - cx - i * cell; val ly = y - cy - j * cell
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    var o = cloth or (0xFF shl 24)
                    if (al(pic) > 0.4f) {
                        val qr = floor(rf(pic) * 2f + 0.5f); val qg = floor(gf(pic) * 2f + 0.5f); val qb = floor(bf(pic) * 2f + 0.5f)
                        o = mixRgb(c(qr / 2f, qg / 2f, qb / 2f), -1, 0.12f)
                        val kind = mod(qr * 9f + qg * 3f + qb, 5f).toInt()
                        val px = lx - cell * 0.5f; val py = ly - cell * 0.5f
                        val line = max(0.55f, cell * 0.075f); val reach = cell * 0.3f
                        val d = when (kind) {
                            0 -> max(min(abs(px - py), abs(px + py)) * 0.70710677f - line, max(abs(px), abs(py)) - reach)
                            1 -> abs(sqrt(px * px + py * py) - reach * 0.9f) - line
                            2 -> max(min(abs(px), abs(py)) - line, max(abs(px), abs(py)) - reach)
                            3 -> max(abs(px) * 0.866f - py * 0.5f - reach * 0.5f, py - reach * 0.6f)
                            else -> sqrt(px * px + py * py) - reach * 0.55f
                        }
                        val symbol = if (lum(o) > 0.45f) c(0.08f, 0.07f, 0.1f) else c(0.97f, 0.97f, 0.95f)
                        if (symbols) o = mixRgb(o, symbol, cov(d))
                    }
                    val bold = (mod(i, every) < 0.5f && lx < max(1.4f, cell * 0.16f)) || (mod(j, every) < 0.5f && ly < max(1.4f, cell * 0.16f))
                    if (bold) o = mul(o, 0.3f) else if (lx < 1f || ly < 1f) o = mul(o, 0.68f)
                    if (moving && abs((if (across) cx + (i + 0.5f) * cell else cy + (j + 0.5f) * cell) - hl) < cell * 0.5f) o = mixRgb(o, pen, mark)
                    o
                }
            }
        },
        colors = listOf(col("color", "Cloth", 0xFFF3EFE4), col("color2", "Marker pen", 0xFFFFD91A)),
        clip = false,
    )

    // 30 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.LEGO_PLATE, "Lego plate", S,
        "Built of studded bricks in a toy palette on a baseplate, the light circling the studs.",
        base(size("Brick size", 0.5f), speed("Light turns"),
            ch("shape", "Studs", 0, "Round", "Square", "None"), b("single", "Bricks of one stud", false), f("big", "Stud size", 0.4f, 1.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("seam", "Brick edges", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.LEGO_PLATE)
            val shape = v[12].toInt(); val single = v[13] > 0.5f; val seamK = v[14]; val big = v[15]
            val e = v[0]; val cell = v[1]; val a = v[2]
            val plate = col("color")
            val lx0 = cos(a); val ly0 = sin(a)
            val gl = floor((bounds.left - e * 0.08f - cx) / cell) * cell + cx; val gt = floor((bounds.top - e * 0.08f - cy) / cell) * cell + cy
            val gr = -floor(-(bounds.right + e * 0.08f - cx) / cell) * cell + cx; val gb = -floor(-(bounds.bottom + e * 0.08f - cy) / cell) * cell + cy
            b2 {
                fun brickAt(i: Float, j: Float): Int {
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    return if (al(pic) < 0.5f) -1 else brickOf(rf(pic), gf(pic), bf(pic))
                }
                B2Px { x, y, _ ->
                    if (x < gl || x > gr || y < gt || y > gb) return@B2Px 0
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val qx = x - cx - i * cell; val qy = y - cy - j * cell
                    val kind = brickAt(i, j)
                    val base0 = if (kind < 0) plate or (0xFF shl 24) else BRICKS[kind]
                    // bricks two studs long, staggered row by row
                    val first = mod(i + j, 2f) < 0.5f
                    val joined = !single && brickAt(if (first) i + 1f else i - 1f, j) == kind
                    var k = 1f
                    val seam = max(0.7f, cell * 0.07f) * seamK
                    if (kind >= 0) {
                        if (qy < seam || (qx < seam && (first || !joined))) k = 1.28f
                        if (qy > cell - seam || (qx > cell - seam && (!first || !joined))) k = 0.6f
                    }
                    val px = qx - cell * 0.5f; val py = qy - cell * 0.5f
                    val rr = cell * 0.31f * big
                    val d = if (shape == 2) cell * 9f else if (shape == 1) max(abs(px), abs(py)) else sqrt(px * px + py * py)
                    val sx = px + lx0 * cell * 0.13f; val sy = py + ly0 * cell * 0.13f
                    if (shape != 2 && d > rr && (if (shape == 1) max(abs(sx), abs(sy)) else sqrt(sx * sx + sy * sy)) < rr) k *= 0.66f
                    var o = mul(base0, k)
                    if (d < rr + 0.5f) {
                        val side = (px * lx0 + py * ly0) / rr
                        val st = mul(base0, 1.08f + 0.4f * side * sm(0.4f, 1f, d / rr))
                        o = mixRgb(o, st, cov(d - rr))
                    }
                    o
                }
            }
        },
        colors = listOf(col("color", "Baseplate", 0xFF7D8B8F)),
        clip = false,
    )

    // 31 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PERLER_MELT, "Perler melt", S,
        "Ring-shaped fuse beads melting and sagging into each other under the iron.",
        base(size("Bead size", 0.5f), f("melt", "Melt", 0f, 1f, 0.6f), speed("Heats / loop"), seed(),
            f("hole", "Hole size", 0f, 1.8f, 1f, TrackHint.WIDTH, "×%.2f"), ch("shape", "Beads", 0, "Round", "Square"), f("gloss", "Shine", 0f, 3f, 1f, TrackHint.EXPOSURE, "×%.2f"), ang("turn", "Grid angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.PERLER_MELT)
            val holeK = v[12]; val square = v[13] > 0.5f; val gloss = v[14]
            val cell = v[1]; val melt = v[2]
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    var d1 = 1e6f; var d2 = 1e6f; var best = 0; var hole = 1e6f
                    for (dj in -1..1) for (di in -1..1) {
                        val ci = i + di; val cj = j + dj
                        val pic = tap(cx + (ci + 0.5f) * cell, cy + (cj + 0.5f) * cell)
                        if (al(pic) < 0.5f) continue
                        val mx = cx + (ci + 0.5f + (hash(ci.toInt(), cj.toInt(), 1) - 0.5f) * 0.35f * melt) * cell
                        val my = cy + (cj + 0.5f + hash(ci.toInt(), cj.toInt(), 2) * 0.38f * melt) * cell
                        val qx = x - mx; val qy = (y - my) * (1f - 0.18f * melt)
                        val d = if (square) max(abs(qx), abs(qy)) else sqrt(qx * qx + qy * qy)
                        if (d < d1) { d2 = d1; d1 = d; best = pic; hole = d } else if (d < d2) d2 = d
                    }
                    val rr = cell * (0.47f + 0.2f * melt)
                    val cover = cov(d1 - rr)
                    if (cover <= 0f) return@B2Px 0
                    val hr = cell * (0.23f - 0.17f * melt) * holeK
                    val inHole = if (hr > 0f) cov(hole - hr) else 0f
                    var k = 1f + 0.28f * gloss * sm(0.45f, 0f, abs(d1 / rr - 0.62f)) - 0.3f * sm(0.72f, 1f, d1 / rr)
                    if (d2 < rr) k *= 0.82f + 0.18f * sm(0f, cell * 0.22f, d2 - d1)
                    val o = mul(sat(best or (0xFF shl 24), 1.15f), k)
                    withAl(o, cover * (1f - inHole))
                }
            }
        },
        clip = false,
    )

    // 32 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PEGBOARD, "Pegboard", S,
        "Colored pegs in a holed board, brighter spots standing taller and bobbing in a wave.",
        base(size("Peg size", 0.5f), speed("Waves / loop"),
            f("tall", "Peg height", 0f, 1.5f, 1f, TrackHint.HEIGHT, "×%.2f"), f("wave", "Wave height", 0f, 0.6f, 0.3f, TrackHint.HEIGHT), ch("shape", "Pegs", 0, "Round", "Square")),
        pass {
            val v = b2Values(this, EffectType.PEGBOARD)
            val tall = v[12]; val wave = v[13]; val square = v[14] > 0.5f
            val e = v[0]; val cell = v[1]; val ph = v[2]
            val board = col("color")
            val l = bounds.left - e * 0.1f; val tp = bounds.top - e * 0.1f; val r = bounds.right + e * 0.1f; val bt = bounds.bottom + e * 0.1f
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val mx = cx + (i + 0.5f) * cell
                    val rr = cell * 0.37f
                    var o = board or (0xFF shl 24)
                    val hx = x - mx; val hy = y - cy - (j + 0.5f) * cell
                    o = mixRgb(o, mul(board, 0.32f), cov(sqrt(hx * hx + hy * hy) - cell * 0.17f))
                    // this cell's peg and the ones below that reach up into it (lower rows in front)
                    for (dj in 0..2) {
                        val cj = j + dj
                        val my = cy + (cj + 0.5f) * cell
                        val pic = tap(mx, my)
                        if (al(pic) < 0.5f) continue
                        val high = cell * ((0.15f + 0.85f * lum(pic)) * tall + wave * sin(TF * (ph - (i + cj) * 0.09f)))
                        val px = x - mx
                        val top = my - high
                        val shy = y - my - rr * 0.35f; val shx = px - rr * 0.5f
                        if (sqrt(shx * shx + shy * shy) < rr) o = mul(o, 0.62f)
                        val near = y - min(max(y, top), my)
                        val body = if (square) max(abs(px), abs(near)) - rr * 0.9f else sqrt(px * px + near * near) - rr
                        val cap = if (square) max(abs(px), abs(y - top)) - rr * 0.9f else sqrt(px * px + (y - top) * (y - top)) - rr
                        o = mixRgb(o, mul(pic, 0.6f - 0.2f * px / rr), cov(body))
                        var lid = mul(pic, 1.05f)
                        if (sqrt((px + rr * 0.3f) * (px + rr * 0.3f) + (y - top + rr * 0.3f) * (y - top + rr * 0.3f)) < rr * 0.28f) lid = mixRgb(lid, -1, 0.55f)
                        o = mixRgb(o, lid, cov(cap))
                    }
                    o
                }
            }
        },
        colors = listOf(col("color", "Board", 0xFFB4875A)),
        clip = false,
    )

    // 33 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.LED_CUBE, "Led cube", S,
        "Three layers of glowing LEDs one behind another, turning slightly so the depth shows.",
        base(size("LED spacing", 0.5f), speed("Turns / loop"),
            f("depth", "Turning depth", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("led", "LED size", 0.4f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"), f("glow", "Glow", 0f, 1.3f, 1f, TrackHint.EXPOSURE, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.LED_CUBE)
            val depth = v[12]; val ledK = v[13]; val glow = v[14]; val off = col("color2")
            val e = v[0]; val cell = v[1]; val s1 = v[2]; val c1 = v[3]
            val back = col("color")
            val hw = bounds.width() * 0.5f + e * 0.1f; val hh = bounds.height() * 0.5f + e * 0.1f
            b2 {
                B2Px { x, y, _ ->
                    var o = if (box(x - bounds.centerX(), y - bounds.centerY(), hw, hh) < 0f) withAl(back, 0.9f) else 0
                    for (layer in 0..2) {
                        val scale = 1f - (2 - layer) * 0.09f
                        val sx = (layer - 1) * cell * 1.1f * s1 * depth; val sy = (layer - 1) * cell * 0.45f * c1 * depth
                        val qx = cx + (x - cx - sx) / scale; val qy = cy + (y - cy - sy) / scale
                        val i = floor((qx - cx) / cell); val j = floor((qy - cy) / cell)
                        val mx = cx + (i + 0.5f) * cell; val my = cy + (j + 0.5f) * cell
                        if (abs(mx - bounds.centerX()) > hw || abs(my - bounds.centerY()) > hh) continue
                        val d = sqrt((qx - mx) * (qx - mx) + (qy - my) * (qy - my)) * scale
                        val pic = tap(mx, my)
                        val need = if (layer == 0) 0f else if (layer == 1) 0.33f else 0.56f
                        val power = if (layer == 0) 0.5f else if (layer == 1) 0.72f else 1f
                        if (al(pic) >= 0.5f && lum(pic) >= need) {
                            val led = mul(sat(pic or (0xFF shl 24), 1.5f), power * 1.15f)
                            val halo = max(0f, 1f - d / (cell * 0.75f))
                            o = over(withAl(led, halo * halo * 0.75f * power * glow), o)
                            o = over(withAl(mixRgb(led, -1, 0.35f * power), cov(d - cell * 0.22f * scale * ledK)), o)
                        } else if (layer == 2) {
                            o = over(withAl(off, 0.28f * cov(d - cell * 0.13f * ledK)), o)
                        }
                    }
                    o
                }
            }
        },
        colors = listOf(col("color", "Darkness", 0xFF07070F), col("color2", "LEDs that are off", 0xFF738CCC)),
        clip = false,
    )

    // 34 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.FLIP_DISC_BOARD, "Flip disc board", S,
        "A flip-disc sign showing the picture in yellow on black, a wave of discs flipping across it.",
        base(size("Disc size", 0.5f), speed("Flip waves"),
            ch("way", "Wave runs", 0, "Sideways", "Down", "Out from the middle", "At random"), ch("shape", "Discs", 0, "Round", "Square", "Diamonds"), f("level", "Brightness limit", 0f, 1f, 0.33f, TrackHint.EXPOSURE), b("invert", "Swap the sides", false)),
        pass {
            val v = b2Values(this, EffectType.FLIP_DISC_BOARD)
            val way = v[12].toInt(); val shape = v[13].toInt(); val level = v[14]; val invert = v[15] > 0.5f
            val e = v[0]; val cell = v[1]; val ph = v[2]; val moving = v[3] > 0.5f
            val disc = col("color")
            val l = bounds.left - e * 0.08f; val tp = bounds.top - e * 0.08f; val r = bounds.right + e * 0.08f; val bt = bounds.bottom + e * 0.08f
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val mx = cx + (i + 0.5f) * cell; val my = cy + (j + 0.5f) * cell
                    val pic = tap(mx, my)
                    var lit = al(pic) >= 0.5f && lum(pic) > level
                    if (invert && al(pic) >= 0.5f) lit = !lit
                    var sq = 1f
                    if (moving) {
                        val f = fr(ph - when (way) { 1 -> (j + i * 0.4f) * 0.028f; 2 -> sqrt(i * i + j * j) * 0.028f; 3 -> hash(i.toInt(), j.toInt(), 2); else -> (i + j * 0.4f) * 0.028f })
                        if (f < 0.2f) {
                            sq = max(0.1f, abs(cos(3.1415927f * f / 0.2f)))
                            if (f < 0.1f) lit = !lit
                        }
                    }
                    val px = x - mx; val py = (y - my) / sq
                    val rr = cell * 0.45f
                    val d = if (shape == 1) max(abs(px), abs(py)) - rr * 0.92f else if (shape == 2) (abs(px) + abs(py)) * 0.7071f - rr * 0.75f else sqrt(px * px + py * py) - rr
                    val bgc = c(0.07f, 0.07f, 0.08f)
                    val shade = 1.05f - 0.3f * (px + py) / cell - 0.25f * (1f - sq)
                    val face = if (lit) mul(disc, shade) else c(0.16f * shade, 0.16f * shade, 0.18f * shade)
                    mixRgb(bgc, face, cov(d))
                }
            }
        },
        colors = listOf(col("color", "Disc color", 0xFFFFD21E)),
        clip = false,
    )

    // 35 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SPLIT_FLAP_IMAGE, "Split-flap image", S,
        "A departure board of split flaps: row after row clatters through other tones back to the picture.",
        base(size("Flap size", 0.5f), speed("Flips / loop"), seed(),
            n("tones", "Color levels", 1, 12, 5, TrackHint.PLAIN), ch("way", "Flips run", 0, "Row by row", "Column by column", "At random"), f("gapW", "Gap between flaps", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.SPLIT_FLAP_IMAGE)
            val tones = v[12]; val gapK = v[13]; val way = v[14].toInt()
            val e = v[0]; val cw = v[1]; val ch = cw * 1.35f; val ph = v[2]; val moving = v[3] > 0.5f
            val l = bounds.left - e * 0.07f; val tp = bounds.top - e * 0.07f; val r = bounds.right + e * 0.07f; val bt = bounds.bottom + e * 0.07f
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val i = floor((x - cx) / cw); val j = floor((y - cy) / ch)
                    val x0 = cx + i * cw; val y0 = cy + j * ch
                    val lx = (x - x0) / cw; val ly = (y - y0) / ch
                    val gap = max(0.6f, cw * 0.05f) * gapK
                    if ((x - x0) < gap || (x0 + cw - x) < gap || (y - y0) < gap || (y0 + ch - y) < gap) return@B2Px c(0.03f, 0.03f, 0.04f)
                    val pic = avg(x0, y0, cw, ch)
                    val tr0: Float; val tg: Float; val tb: Float
                    if (al(pic) < 0.3f) { tr0 = 0.15f; tg = 0.15f; tb = 0.17f } else {
                        tr0 = floor(rf(pic) * tones + 0.5f) / tones; tg = floor(gf(pic) * tones + 0.5f) / tones; tb = floor(bf(pic) * tones + 0.5f) / tones
                    }
                    var k = 1f
                    val f = fr(ph - (if (way == 2) hash(i.toInt(), j.toInt(), 9) else if (way == 1) i * 0.075f + j * 0.008f else j * 0.075f + i * 0.008f))
                    var step = 3f
                    var part = 0f
                    if (moving && f < 0.3f) { step = floor(f / 0.1f); part = fr(f / 0.1f) }
                    // the tone of flap card [q] (3 = the picture's own)
                    var card = step
                    var fold = 1f
                    if (step < 3f) {
                        val turn = cos(3.1415927f * part)
                        if (ly < 0.5f) {
                            card = step + 1f
                            if (turn > 0f && 0.5f - ly < 0.5f * turn) { card = step; fold = 0.55f + 0.45f * turn }
                        } else {
                            card = step
                            if (turn < 0f && ly - 0.5f < -0.5f * turn) { card = step + 1f; fold = 0.55f - 0.45f * turn }
                        }
                    }
                    val other = if (card >= 2.5f) 1f else 0.25f + 1.3f * hash(i.toInt(), j.toInt(), card.toInt() + 3)
                    k = fold * other * (if (ly < 0.5f) 1.08f else 0.9f)
                    if (abs(y - y0 - ch * 0.5f) < max(0.6f, ch * 0.035f)) k *= 0.3f
                    if (abs(ly - 0.5f) < 0.09f && (lx < 0.12f || lx > 0.88f)) c(0.55f, 0.55f, 0.58f) else c(tr0 * k, tg * k, tb * k)
                }
            }
        },
        clip = false,
    )

    // 36 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SAND_MANDALA, "Sand mandala", S,
        "The picture's colors laid as grains of sand in mirrored rings, the rings turning against each other.",
        base(size("Ring width", 0.5f), n("petals", "Petals", 4, 16, 8, TrackHint.PLAIN), speed("Petal turns"), seed(),
            f("big", "Mandala size", 0.3f, 1f, 0.64f, TrackHint.WIDTH), f("offset", "Ring offset", 0f, 1f, 0.5f), f("hue", "Accent hue", 0f, 1f, 0f, TrackHint.HUE), f("grains", "Sand grains", 0f, 2.3f, 1f, TrackHint.NOISE, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.SAND_MANDALA)
            val offset = v[12]; val hue = v[13]; val grains = v[14]; val bigK = v[15]
            val e = v[0]; val ring = v[1]; val move = v[2]; val petals = v[3]; val grain = v[4]
            val big = e * bigK
            b2 {
                B2Px { x, y, _ ->
                    val gx = floor((x - cx) / grain).toInt(); val gy = floor((y - cy) / grain).toInt()
                    val n1 = hash(gx, gy, 1); val n2 = hash(gx, gy, 2)
                    val dx = x - cx + (n1 - 0.5f) * grain * 2.4f; val dy = y - cy + (n2 - 0.5f) * grain * 2.4f
                    val r = sqrt(dx * dx + dy * dy)
                    val th = turnsOf(dy, dx)
                    if (r > big * (1f + 0.045f * cos(TF * th * petals))) return@B2Px 0
                    val k = floor(r / ring)
                    val fk = r / ring - k
                    val f = abs(fr(th * petals + (if (mod(k, 2f) < 0.5f) move else -move) + k * offset) - 0.5f) * 2f
                    // the color of this ring's petal, taken from the picture
                    val ang = f * 2.6f + k * 1.9f
                    val at = min(0.42f * e, (k + 0.5f) * ring * 0.82f)
                    val pic = tap(cx + at * cos(ang), cy + at * sin(ang))
                    var o = if (al(pic) > 0.5f) sat(pic or (0xFF shl 24), 1.25f) else fromHsv(0.08f + k * 0.17f + hue, 0.75f, 0.9f)
                    // petals: pointed arches in an accent color
                    if (fk > 0.25f + 0.62f * (1f - f * f)) o = fromHsv(k * 0.29f + 0.55f + hue, 0.7f, 0.62f)
                    else if (abs(f - 0.5f) < 0.16f && abs(fk - 0.3f) < 0.16f) o = mixRgb(o, c(1f, 0.95f, 0.75f), 0.75f)
                    if (fk < 0.1f) o = c(0.97f, 0.93f, 0.8f)
                    val rough = 0.78f + 0.42f * hash(gx, gy, 3)
                    mul(o, if (grains == 1f) rough else 1f + (rough - 1f) * grains)
                }
            }
        },
        clip = false,
    )

    // 37 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SCRATCHBOARD, "Scratchboard art", S,
        "Fine white strokes scratched out of a black coated board, following the form; a glint passes over.",
        base(size("Stroke spacing", 0.5f), speed("Glints / loop"), seed(),
            ch("way", "Strokes run", 0, "Round the form", "Sideways", "Up and down", "Out from the middle"), f("len", "Stroke length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("waver", "Waviness", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f"), b("border", "Scratched edge", true)),
        pass {
            val v = b2Values(this, EffectType.SCRATCHBOARD)
            val way = v[12].toInt(); val len = v[13]; val waver = v[14]; val border = v[15] > 0.5f
            val e = v[0]; val gap = v[1]; val ph = v[2]; val moving = v[3] > 0.5f
            val coat = col("color"); val white = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val dx = x - cx; val dy = y - cy + e * 0.12f
                    val r = sqrt(dx * dx + dy * dy)
                    val rays = max(8f, floor(e * 1.2f / gap + 0.5f))
                    val wave = noise(dx / (e * 0.16f), dy / (e * 0.16f), 1) * e * 0.13f * waver
                    // out from the middle: rays instead of lines, as wide as a line at 0.19 of the size
                    val q = if (way == 3) turnsOf(dy, dx) * rays else ((if (way == 1) dy else if (way == 2) dx else r) + wave) / gap
                    val line = floor(q)
                    val along = (if (way == 0) turnsOf(dy, dx) * max(3f, floor(line * gap * 6.2831855f / (e * 0.2f * len) + 0.5f)) else (if (way == 1) dx else if (way == 2) dy else r + wave) / (e * 0.2f * len)) + hash(line.toInt(), 3, 2)
                    var lv = lum(s)
                    if (moving) {
                        val d = abs((x - bounds.left + y - bounds.top) / (bounds.width() + bounds.height()) - (ph * 1.6f - 0.3f))
                        lv += max(0f, 1f - d / 0.16f) * 0.35f
                    }
                    val taper = sqrt(max(0f, sin(3.1415927f * fr(along))))
                    val wide = gap * 0.92f * sm(0.05f, 0.95f, lv) * (0.35f + 0.65f * taper)
                    val apart = if (way == 3) r * 6.2831855f / rays else gap
                    var k = cov(abs(fr(q) - 0.5f) * apart - wide * 0.5f)
                    val d0 = max(1f, e * 0.02f)
                    if (border && (al(tap(x - d0, y - d0)) < 0.5f || al(tap(x + d0, y + d0)) < 0.5f)) k = max(k, if (fr(q * 2f) < 0.6f) 1f else 0f)
                    withAl(mixRgb(coat or (0xFF shl 24), white or (0xFF shl 24), k), al(s))
                }
            }
        },
        colors = listOf(col("color", "Board", 0xFF0C0B10), col("color2", "Scratch", 0xFFF4F1E8)),
    )

    // 38 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.BATIK_CRACKLE, "Batik crackle", S,
        "Wax-resist dyed cloth: flat dye colors under a web of dark cracks, edged with wax dots.",
        base(size("Crack spacing", 0.5f), speed("Dye breathes"), seed(),
            f("cracks", "Crack width", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), b("dots", "Wax dot border", true), f("blotch", "Uneven dye", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.BATIK_CRACKLE)
            val dots = v[12] > 0.5f; val blotch = v[13]; val wax = col("color3") or (0xFF shl 24)
            val e = v[0]; val cell = v[1]; val crack = v[2]
            val dye = col("color"); val rust = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val dx = x - cx; val dy = y - cy
                    val wx = dx + (noise(dx / (cell * 0.4f), dy / (cell * 0.4f), 1) - 0.5f) * cell * 0.5f
                    val wy = dy + (noise(dx / (cell * 0.4f), dy / (cell * 0.4f), 2) - 0.5f) * cell * 0.5f
                    val lv = lum(s)
                    var o = if (lv < 0.25f) mul(dye, 0.6f) else if (lv < 0.45f) dye or (0xFF shl 24) else if (lv < 0.7f) rust or (0xFF shl 24) else wax
                    o = mul(o, if (blotch == 1f) 0.88f + 0.24f * noise(dx / (cell * 0.7f), dy / (cell * 0.7f), 3) else 1f + (0.24f * noise(dx / (cell * 0.7f), dy / (cell * 0.7f), 3) - 0.12f) * blotch)
                    val a1 = vor(wx, wy, cell, 4)[1] * cell
                    var k = cov(a1 - crack)
                    val a2 = vor(wx, wy, cell * 0.43f, 9)[1] * cell * 0.43f
                    k = max(k, cov(a2 - crack * 0.45f) * 0.7f)
                    o = mixRgb(o, mul(dye, 0.28f), k)
                    // a border of wax dots just inside the edge
                    val d = e * 0.055f
                    if (dots && (al(tap(x - d, y)) < 0.5f || al(tap(x + d, y)) < 0.5f || al(tap(x, y - d)) < 0.5f || al(tap(x, y + d)) < 0.5f)) {
                        val step = max(3f, e * 0.045f)
                        val px = dx - (floor(dx / step) + 0.5f) * step; val py = dy - (floor(dy / step) + 0.5f) * step
                        o = mixRgb(o, c(0.98f, 0.93f, 0.78f), cov(sqrt(px * px + py * py) - step * 0.33f))
                    }
                    withAl(o, al(s))
                }
            }
        },
        colors = listOf(col("color", "Dye", 0xFF24356E), col("color2", "Second dye", 0xFFB4561F), col("color3", "Undyed cloth", 0xFFF5E0AD)),
    )

    // 39 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PAPER_QUILLING, "Paper quilling", S,
        "Paper strips rolled into coils, packed to fill the shape in its own colors.",
        base(size("Coil size", 0.5f), speed("Coil turns"),
            ch("shape", "Coils", 0, "Round", "Square", "Diamonds"), f("tight", "Strip spacing", 0.6f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("strip", "Paper thickness", 0.05f, 0.48f, 0.3f, TrackHint.WIDTH)),
        pass {
            val v = b2Values(this, EffectType.PAPER_QUILLING)
            val tight = v[12]; val shape = v[13].toInt(); val strip = v[14]
            val cell = v[1]; val ph = v[2]
            val paper = col("color")
            val rowH = cell * 0.87f
            b2 {
                B2Px { x, y, s ->
                    val j0 = floor((y - cy) / rowH)
                    var bd = 1e6f; var bx = 0f; var by = 0f; var bi = 0f; var bj = 0f
                    for (dj in -1..1) {
                        val j = j0 + dj
                        val shift = mod(j, 2f) * 0.5f
                        val i = floor((x - cx) / cell - shift + 0.5f)
                        val qx = x - cx - (i + shift) * cell; val qy = y - cy - (j + 0.5f) * rowH
                        val d = if (shape == 1) max(abs(qx), abs(qy)) * 1.1f else if (shape == 2) (abs(qx) + abs(qy)) * 0.9f else sqrt(qx * qx + qy * qy)
                        if (d < bd) { bd = d; bx = qx; by = qy; bi = i; bj = j }
                    }
                    val pic = avg(x - bx - cell * 0.4f, y - by - cell * 0.4f, cell * 0.8f, cell * 0.8f)
                    var o = if (s ushr 24 == 0) 0 else withAl(paper, al(s))
                    if (al(pic) < 0.25f) return@B2Px o
                    val rr = cell * 0.55f
                    if (bd > rr) return@B2Px o
                    val pitch = max(2.4f, cell * 0.17f) * tight
                    val turn = if (mod(bi + bj, 2f) < 0.5f) 1f else -1f
                    val q = bd / pitch - turn * (turnsOf(by, bx) + ph)
                    val rim = bd > rr - pitch * 0.6f
                    val band = if (rim) (bd - (rr - pitch * 0.3f)) / pitch else fr(q) - 0.5f
                    val light = mixRgb(sat(pic or (0xFF shl 24), 1.25f), -1, 0.1f * hash(bi.toInt(), bj.toInt(), 1))
                    val wide = cov((abs(band) - strip) * pitch)
                    val edge = 1.12f - 0.55f * sm(-0.1f, 0.3f, band)
                    val under = if (wide > 0f) 1f else 0f
                    var base0 = mul(paper, 0.9f)
                    if (band > strip) base0 = mul(paper, 0.66f)
                    val c0 = if (under > 0f) mixRgb(base0, mul(light, edge), wide) else base0
                    o = over(withAl(c0, cov(bd - rr) * max(if (s ushr 24 == 0) 0f else 1f, wide)), o)
                    o
                }
            }
        },
        colors = listOf(col("color", "Background paper", 0xFFF5EFE3)),
        clip = false,
    )

    // 40 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.MARBLED_PAPER, "Marbled paper", S,
        "The colors combed into feathered swirls like marbled endpapers, the combing drifting.",
        base(size("Vein size", 0.5f), f("swirl", "Swirl", 0f, 1f, 0.6f), speed("Comb passes"), seed(),
            f("comb", "Comb spacing", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("feather", "Comb depth", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.2f"), f("vein", "Vein lines", 0f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Comb direction", 0f)),
        pass {
            val v = b2Values(this, EffectType.MARBLED_PAPER)
            val comb = v[12]; val feather = v[13]; val veinK = v[14]; val light = col("color3") or (0xFF shl 24)
            val e = v[0]; val band = v[1]; val ph = v[2]; val swirl = v[3]
            val ink = col("color"); val ink2 = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val dx = x - cx; val dy = y - cy
                    val amp = e * 0.13f * swirl
                    val y1 = dy + amp * sin(TF * (dx / (e * 0.52f) + ph))
                    val x1 = dx + amp * sin(TF * (y1 / (e * 0.43f) - ph))
                    // the comb: sharp feathers across the veins
                    val tooth = abs(fr(x1 / (e * 0.15f * comb)) - 0.5f) * 2f
                    val y2 = y1 + e * 0.11f * swirl * feather * tooth * tooth + (noise(x1 / (e * 0.2f), y1 / (e * 0.2f), 1) - 0.5f) * e * 0.12f
                    val q = y2 / band
                    val k = floor(q)
                    val kind = mod(k, 4f).toInt()
                    var pic = tap(cx + x1 * 0.75f, cy + y2 * 0.75f)
                    if (al(pic) < 0.5f) pic = s
                    var o = when (kind) {
                        0 -> sat(pic or (0xFF shl 24), 1.3f)
                        1 -> ink or (0xFF shl 24)
                        2 -> mixRgb(sat(pic or (0xFF shl 24), 1.2f), -1, 0.4f)
                        else -> ink2 or (0xFF shl 24)
                    }
                    val vein = cov((min(q - k, k + 1f - q)) * band - max(0.45f, band * 0.09f) * veinK)
                    if (veinK > 0f) o = mixRgb(o, light, vein)
                    val speck = noise(x / max(1f, e * 0.012f), y / max(1f, e * 0.012f), 2)
                    withAl(mul(o, 0.93f + 0.14f * speck), al(s))
                }
            }
        },
        colors = listOf(col("color", "First ink", 0xFF17345C), col("color2", "Second ink", 0xFFA8323A), col("color3", "Vein color", 0xFFF7EDD6)),
    )
}
