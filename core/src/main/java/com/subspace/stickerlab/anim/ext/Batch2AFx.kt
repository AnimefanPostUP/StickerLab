package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Stylize batch 2, first half: print, photo and dot looks. Every size follows the element's bounds
 * (with a pixel floor), so they stay the same pictures when the camera is zoomed out; backdrops go
 * across the whole layer. The shader ports are in `GpuBatch2a.kt`.
 */

private const val TF = 6.2831855f
private val WORD_PULP = b2Word("PULP")
private val WORD_CRIME = b2Word("CRIME")
private val WORD_SPACE = b2Word("SPACE")
private val WORD_SHOCK = b2Word("SHOCK")
private val WORD_MISSING = b2Word("MISSING")
private val WORD_FAMOUS = b2Word("FAMOUS")
private val WORD_WINNER = b2Word("WINNER")
private val WORD_WANTED = b2Word("WANTED")
private val WORD_REWARD = b2Word("REWARD")
private val WORD_OK = b2Word("OK")

internal fun GenReg.batch2AFx() {
    val S = EffectGroup.STYLIZE
    fun base(vararg more: com.subspace.stickerlab.data.ParamSpec) = listOf(amount(def = 1f)) + more

    // 1 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.SPIRAL_PORTRAIT, "Spiral portrait", S,
        "One continuous spiral line that swells where the picture is dark (Speed: the spiral turns).",
        base(size("Line spacing", 0.5f), speed(),
            n("arms", "Spiral arms", 1, 8, 1, TrackHint.PLAIN), f("weight", "Line thickness", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), ch("shape", "Spiral shape", 0, "Round", "Square", "Diamond")),
        pass {
            val v = b2Values(this, EffectType.SPIRAL_PORTRAIT)
            val arms = v[12]; val weight = v[13]; val shape = v[14].toInt()
            val gap = v[1]; val ph = v[2]
            val ink = col("color"); val paper = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val dx = x - cx; val dy = y - cy
                    val r = if (shape == 1) max(abs(dx), abs(dy)) else if (shape == 2) (abs(dx) + abs(dy)) * 0.7071f else sqrt(dx * dx + dy * dy)
                    val th0 = turnsOf(dy, dx); val th = th0 * arms
                    val q = r / gap - th + ph
                    val rs = (floor(q) + 0.5f + th - ph) * gap
                    val pic = if (shape == 0) tap(cx + rs * cos(th0 * TF), cy + rs * sin(th0 * TF)) else tap(cx + dx * rs / max(0.5f, r), cy + dy * rs / max(0.5f, r))
                    val dark = if (al(pic) > 0.5f) cl((0.5f - lum(pic)) * 2f + 0.45f) else 0f
                    val wide = gap * (0.1f + 0.82f * dark) * weight
                    val line = cov(abs(fr(q) - 0.5f) * gap - wide * 0.5f)
                    withAl(mixRgb(paper or (0xFF shl 24), ink or (0xFF shl 24), line), al(s))
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF17141F), col("color2", "Paper", 0xFFF7F1E3)),
    )

    // 2 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.HALFTONE_TRIANGLES, "Halftone triangles", S,
        "A grid of turning triangles that grow where the picture is dark.",
        base(size("Triangle size", 0.5f), speed(), b("colored", "Picture colors", true),
            n("sides", "Corners", 3, 8, 3, TrackHint.PLAIN), f("big", "Fill of the grid", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Grid angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.HALFTONE_TRIANGLES)
            val sides = v[12].toInt(); val big = v[13]
            val cell = v[1]; val ph = v[2]; val colored = v[3] > 0.5f
            val ink = col("color"); val paper = col("color2")
            b2 {
                B2Px { x, y, s ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    val cover = al(pic)
                    var o = if (s ushr 24 == 0) 0 else withAl(paper, al(s))
                    if (cover < 0.05f) return@B2Px o
                    val dark = 0.3f + 0.7f * (1f - lum(pic))
                    val px = x - cx - (i + 0.5f) * cell; val py = y - cy - (j + 0.5f) * cell
                    val turn = ph * TF / sides + (if (mod(i + j, 2f) > 0.5f) 3.1415927f else 0f) - 1.5707964f
                    var d = -1e6f
                    for (k in 0 until sides) {
                        val a = turn + TF * (k + 0.5f) / sides
                        d = max(d, px * cos(a) + py * sin(a))
                    }
                    val tri = cov(d - cell * 0.46f * dark * cover * big)
                    val c = if (colored) mixRgb(mul(pic, 0.92f), ink or (0xFF shl 24), 0.12f) else ink
                    over(withAl(c, tri), o)
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF241B35), col("color2", "Paper", 0xFFF4EFE6)),
    )

    // 3 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.TYPO_PORTRAIT, "Typographic portrait", S,
        "The picture set in letters that turn bolder where it is dark (Speed: letters are retyped).",
        base(size("Letter size", 0.5f), speed(), b("colored", "Picture colors", true), seed(),
            ch("chars", "Characters", 0, "Letters", "Numbers", "0 and 1", "Symbols"), f("bold", "Boldness", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Text angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.TYPO_PORTRAIT)
            val chars = v[12].toInt(); val bold = v[13]
            val cw = v[1]; val ch = cw * 1.45f; val step = v[2].toInt(); val colored = v[3] > 0.5f
            val ink = col("color"); val paper = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val i = floor((x - cx) / cw); val j = floor((y - cy) / ch)
                    val x0 = cx + i * cw; val y0 = cy + j * ch
                    val pic = avg(x0, y0, cw, ch)
                    val o = withAl(paper, al(s))
                    if (al(pic) < 0.2f) return@B2Px o
                    val dark = 1f - lum(pic)
                    val pick = hash(i.toInt(), j.toInt(), step)
                    val gl = when (chars) { 1 -> min(9, (pick * 10f).toInt()); 2 -> if (pick < 0.5f) 0 else 1; 3 -> 36 + min(8, (pick * 9f).toInt()); else -> 10 + min(25, (pick * 26f).toInt()) }
                    val bw = cw * 0.86f / 3f; val bh = ch * 0.86f / 5f
                    val lx = (x - x0 - cw * 0.07f) / bw; val ly = (y - y0 - ch * 0.07f) / bh
                    val ci = floor(lx).toInt(); val ri = floor(ly).toInt()
                    val weight = sm(0.15f, 0.85f, dark)
                    val half = bw * (0.24f + 0.52f * weight) * bold
                    var ink1 = 0f
                    for (dj in -1..1) for (di in -1..1) {
                        if (!bit(gl, ci + di, ri + dj)) continue
                        val d = box((lx - (ci + di + 0.5f)) * bw, (ly - (ri + dj + 0.5f)) * bh, half, half)
                        ink1 = max(ink1, cov(d))
                    }
                    val c = if (colored) mul(pic, 0.75f) else mixRgb(ink or (0xFF shl 24), mul(pic, 0.5f), 0.2f)
                    over(withAl(c, ink1 * (0.6f + 0.4f * sm(0.05f, 0.4f, dark))), o)
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF15151A), col("color2", "Paper", 0xFFFAF6EC)),
    )

    // 4 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.EMOJI_MOSAIC, "Emoji mosaic", S,
        "Little wiggling emoji (hearts, smileys, drops, ghosts and more), each picked by the local color.",
        base(size("Emoji size", 0.5f), speed("Wiggles / loop"),
            ch("only", "Emoji", 0, "By color", "Hearts", "Smileys", "Clovers", "Drops", "Monsters", "Ghosts", "Bombs"), f("wiggle", "Wiggle", 0f, 1.5f, 0.3f), f("tint", "Picture color", 0f, 1f, 0.22f, TrackHint.SATURATION)),
        pass {
            val v = b2Values(this, EffectType.EMOJI_MOSAIC)
            val only = v[12].toInt(); val wiggle = v[13]; val tint = v[14]
            val cell = v[1]; val ph = v[2]
            val tmp = FloatArray(3)
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    if (al(pic) < 0.3f) return@B2Px 0
                    hsv(pic, tmp)
                    val kind = if (only > 0) only - 1 else when {
                        tmp[2] < 0.28f -> 6
                        tmp[1] < 0.22f -> 5
                        tmp[0] < 0.04f || tmp[0] > 0.9f -> 0
                        tmp[0] < 0.19f -> 1
                        tmp[0] < 0.45f -> 2
                        tmp[0] < 0.72f -> 3
                        else -> 4
                    }
                    val half = cell * 0.5f
                    val a = wiggle * sin(TF * (ph + (i + j) * 0.13f))
                    val dx = (x - cx - (i + 0.5f) * cell) / half; val dy = (y - cy - (j + 0.5f) * cell) / half
                    val px = dx * cos(a) + dy * sin(a); val py = -dx * sin(a) + dy * cos(a)
                    fun circ(ox: Float, oy: Float, r: Float) = sqrt((px - ox) * (px - ox) + (py - oy) * (py - oy)) - r
                    var d: Float; var base: Int; var mark = 0f; var markC = 0xFF2A1A14.toInt()
                    when (kind) {
                        0 -> {
                            d = min(min(circ(-0.4f, -0.25f, 0.5f), circ(0.4f, -0.25f, 0.5f)), max((abs(px) * 0.7f + py * 0.714f) - 0.62f, -py - 0.2f))
                            base = 0xFFEF3355.toInt(); mark = cov(circ(-0.45f, -0.4f, 0.16f) * half); markC = 0xFFFFC0CC.toInt()
                        }
                        1 -> {
                            d = circ(0f, 0f, 0.92f); base = 0xFFFFCC22.toInt()
                            mark = max(cov(min(circ(-0.33f, -0.25f, 0.15f), circ(0.33f, -0.25f, 0.15f)) * half), cov(max(abs(circ(0f, 0.02f, 0.5f)) - 0.1f, 0.18f - py) * half))
                        }
                        2 -> {
                            d = min(min(circ(0f, -0.45f, 0.43f), circ(-0.45f, 0.15f, 0.43f)), min(circ(0.45f, 0.15f, 0.43f), max(abs(px) - 0.12f, abs(py - 0.5f) - 0.45f)))
                            base = 0xFF35B256.toInt(); mark = cov(circ(0f, 0f, 0.14f) * half); markC = 0xFFB8F08A.toInt()
                        }
                        3 -> {
                            d = min(circ(0f, 0.28f, 0.62f), max(abs(px) * 0.82f - (py + 0.95f) * 0.57f, py - 0.3f))
                            base = 0xFF2E9BF0.toInt(); mark = cov(circ(-0.24f, 0.3f, 0.16f) * half); markC = 0xFFD6F1FF.toInt()
                        }
                        4 -> {
                            d = min(circ(0f, 0.12f, 0.75f), max(abs(abs(px) - 0.55f) * 1.6f - (py + 0.95f) * 0.6f, py + 0.2f))
                            base = 0xFF9B4BE0.toInt()
                            mark = max(cov(min(circ(-0.28f, 0f, 0.15f), circ(0.28f, 0f, 0.15f)) * half), cov(max(circ(0f, 0.22f, 0.4f), 0.34f - py) * half))
                            markC = 0xFFFFF27A.toInt()
                        }
                        5 -> {
                            val bottom = 0.78f + 0.14f * sin(px * 10f + ph * TF)
                            d = min(circ(0f, -0.2f, 0.66f), max(max(abs(px) - 0.66f, -py - 0.2f), py - bottom))
                            base = 0xFFF2F4FF.toInt()
                            mark = max(cov(min(circ(-0.23f, -0.22f, 0.15f), circ(0.23f, -0.22f, 0.15f)) * half), cov(circ(0f, 0.18f, 0.12f) * half))
                        }
                        else -> {
                            d = min(circ(-0.08f, 0.14f, 0.7f), max(abs(px - 0.36f) - 0.18f, abs(py + 0.5f) - 0.2f))
                            base = 0xFF2E3044.toInt()
                            mark = max(cov(circ(-0.34f, -0.1f, 0.17f) * half), cov(circ(0.66f, -0.75f, 0.2f + 0.08f * sin(3f * TF * ph + i)) * half))
                            markC = 0xFFFFB03A.toInt()
                        }
                    }
                    val body = mixRgb(base, pic or (0xFF shl 24), tint)
                    val o = withAl(body, cov(d * half))
                    if (mark > 0f) over(withAl(markC, mark), o) else o
                }
            }
        },
        clip = false,
    )

    // 5 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.COLOR_CHIPS, "Color chip swatches", S,
        "Paint sample cards, each in the local average color, flipping now and then.",
        base(size("Card size", 0.5f), speed("Flips / loop"),
            ch("way", "Cards flip", 0, "Sideways", "Head over heels"), b("label", "Printed label", true), f("shadow", "Shadow", 0f, 1f, 0.35f, TrackHint.OPACITY), ang("turn", "Card angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.COLOR_CHIPS)
            val label = v[12] > 0.5f; val shadow = v[13]; val over = v[14] > 0.5f
            val cw = v[1]; val ch = cw * 1.3f; val ph = v[2]; val moving = v[3] > 0.5f
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cw); val j = floor((y - cy) / ch)
                    val pic = avg(cx + i * cw, cy + j * ch, cw, ch)
                    if (al(pic) < 0.3f) return@B2Px 0
                    var sq = 1f
                    val f = fr(ph + hash(i.toInt(), j.toInt(), 3))
                    if (moving && f < 0.22f) sq = max(0.06f, abs(cos(3.1415927f * f / 0.22f)))
                    val lx = ((x - cx) / cw - i - 0.5f) / (if (over) 1f else sq); val ly = ((y - cy) / ch - j - 0.5f) / (if (over) sq else 1f)
                    if (abs(lx) > 0.43f || abs(ly) > 0.45f) {
                        val sh = abs(lx - 0.07f) <= 0.43f && abs(ly - 0.05f) <= 0.45f
                        return@B2Px if (sh) c(0f, 0f, 0f, shadow) else 0
                    }
                    val shade = 0.75f + 0.25f * sq
                    if (ly < 0.17f || !label) return@B2Px mul(pic, shade)
                    var k = 0.97f
                    if ((ly > 0.23f && ly < 0.29f && lx > -0.34f && lx < 0.18f) || (ly > 0.34f && ly < 0.39f && lx > -0.34f && lx < -0.04f)) k = 0.42f
                    c(k * shade, k * shade, (k - 0.02f) * shade)
                }
            }
        },
        clip = false,
    )

    // 6 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.COMIC_PANEL_SPLIT, "Comic panel split", S,
        "A comic page: the picture cut into slanted panels with gutters, each zooming in on its part.",
        base(f("zoom", "Panel zoom", 0f, 1f, 0.5f), speed(), seed(),
            f("slant", "Panel slant", -2.5f, 2.5f, 1f, TrackHint.PLAIN, "×%.2f"), f("gutter", "Gutter width", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), n("rays", "Background rays", 4, 80, 26, TrackHint.PLAIN), ang("turn", "Page tilt", 0f)),
        pass {
            val v = b2Values(this, EffectType.COMIC_PANEL_SPLIT)
            val slant = v[12]; val rays = v[13]
            val e = v[0]; val line = v[1]; val ph = v[2]; val zoomBy = v[3]
            val pad = e * 0.07f
            val l = bounds.left - pad; val tp = bounds.top - pad; val r = bounds.right + pad; val bt = bounds.bottom + pad
            val pw = r - l; val phh = bt - tp
            val hue0 = hash(1, 2, 3)
            val page = col("color") or (0xFF shl 24); val frame = col("color2") or (0xFF shl 24)
            b2 {
                B2Px { x, y, _ ->
                    val de = least(x - l, r - x, y - tp, bt - y)
                    if (de < 0f) return@B2Px 0
                    val lx = (x - l) / pw; val ly = (y - tp) / phh
                    val l1 = 0.47f + 0.16f * slant * (lx - 0.5f)
                    val top = ly < l1
                    val l2 = if (top) 0.58f + 0.2f * slant * (ly - 0.25f) else 0.4f - 0.22f * slant * (ly - 0.72f)
                    val dg = min(abs(ly - l1) * phh, abs(lx - l2) * pw)
                    val gut = line
                    if (de < gut || dg < gut) return@B2Px page
                    if (de < gut * 2f || dg < gut * 2f) return@B2Px frame
                    val id = (if (top) 0 else 2) + (if (lx < l2) 0 else 1)
                    val px = l + pw * (if (id == 0) 0.3f else if (id == 1) 0.75f else if (id == 2) 0.22f else 0.68f)
                    val py = tp + phh * (if (top) 0.3f else 0.7f)
                    val z = 1f + zoomBy * (0.12f + 0.45f * (0.5f - 0.5f * cos(TF * (ph + id * 0.25f))))
                    val pic = tap(px + (x - px) / z, py + (y - py) / z)
                    val dx = x - px; val dy = y - py
                    var bg = fromHsv(hue0 + id * 0.27f, 0.55f, 0.95f)
                    if (fr(turnsOf(dy, dx) * rays) < 0.3f && sqrt(dx * dx + dy * dy) > e * 0.16f) bg = mixRgb(bg, -1, 0.6f)
                    over(pic, bg)
                }
            }
        },
        colors = listOf(col("color", "Page", 0xFFFFFFFA), col("color2", "Panel lines", 0xFF120F17)),
        clip = false,
    )

    // 7 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.MANGA_TONE, "Manga screentone", S,
        "Black and white manga: dotted and hatched tones, with focus lines rushing in around the picture.",
        base(size("Tone size", 0.5f), f("lines", "Focus lines", 0f, 1f, 0.8f), speed(), seed(),
            n("count", "Focus line count", 12, 160, 72, TrackHint.PLAIN), f("near", "Focus lines start", 0.1f, 1.2f, 0.55f, TrackHint.WIDTH), f("outline", "Outline", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.MANGA_TONE)
            val count = v[12]; val near = v[14]
            val e = v[0]; val cell = v[1]; val ph = v[2]; val st = v[3].toInt(); val lines = v[4]
            val edge = max(1f, e * 0.018f) * v[13]
            b2 {
                B2Px { x, y, s ->
                    var o = 0
                    val dx = x - cx; val dy = y - cy
                    val r = sqrt(dx * dx + dy * dy)
                    if (lines > 0f && al(s) < 1f) {
                        val a = turnsOf(dy, dx) * count
                        val k = floor(a).toInt()
                        val start = e * (near + 0.4f * hash(k, st, 1))
                        if (r > start && hash(k, st, 2) < lines) {
                            val wide = min(0.42f, (r - start) / e * 0.6f)
                            if (abs(a - k - 0.5f) < wide) o = c(0.05f, 0.05f, 0.07f)
                        }
                    }
                    if (s ushr 24 == 0) return@B2Px o
                    val lv = lum(s)
                    val rx = (x - cx + y - cy) * 0.70710677f; val ry = (y - cy - x + cx) * 0.70710677f
                    val gx = fr(rx / cell) - 0.5f; val gy = fr(ry / cell) - 0.5f
                    val dd = sqrt(gx * gx + gy * gy) * cell
                    var ink = when {
                        lv > 0.74f -> 0f
                        lv > 0.55f -> cov(dd - cell * 0.25f)
                        lv > 0.38f -> cov(dd - cell * 0.43f)
                        lv > 0.18f -> cov((abs(fr((x + y - cx - cy) / (cell * 1.6f) - ph * 3f) - 0.5f) - 0.26f) * cell * 1.1f)
                        else -> 1f
                    }
                    if (al(tap(x - edge, y)) < 0.5f || al(tap(x + edge, y)) < 0.5f || al(tap(x, y - edge)) < 0.5f || al(tap(x, y + edge)) < 0.5f) ink = 1f
                    val k = 0.98f - 0.93f * ink
                    over(c(k, k, k, al(s)), o)
                }
            }
        },
        clip = false,
    )

    // 8 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.PULP_COVER, "Pulp cover", S,
        "A yellowed pulp magazine cover: red masthead, strong misregistered inks and halftone dots.",
        base(size("Dot size", 0.5f), speed("Misprint wobbles"), seed(),
            f("shift", "Misprint", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), ch("word", "Title", 0, "PULP", "CRIME", "SPACE", "SHOCK"), b("badge", "Price badge", true), ang("turn", "Page tilt", 0f)),
        pass {
            val v = b2Values(this, EffectType.PULP_COVER)
            val name = when (v[12].toInt()) { 1 -> WORD_CRIME; 2 -> WORD_SPACE; 3 -> WORD_SHOCK; else -> WORD_PULP }; val badge = v[13] > 0.5f
            val e = v[0]; val cell = v[1]; val off = v[2]
            val l = bounds.left - e * 0.1f; val tp = bounds.top - e * 0.26f; val r = bounds.right + e * 0.1f; val bt = bounds.bottom + e * 0.13f
            val paper = col("color"); val title = col("color2")
            b2 {
                B2Px { x, y, _ ->
                    if (least(x - l, r - x, y - tp, bt - y) < 0f) return@B2Px 0
                    val grain = noise(x / (e * 0.012f), y / (e * 0.012f), 1)
                    val fox = noise((x - cx) / (e * 0.13f), (y - cy) / (e * 0.13f), 2)
                    var cr = rf(paper) * (0.9f + 0.14f * grain); var cg = gf(paper) * (0.9f + 0.14f * grain); var cb = bf(paper) * (0.9f + 0.14f * grain)
                    if (fox > 0.62f) { val k = (fox - 0.62f) * 1.2f; cr -= k * 0.25f; cg -= k * 0.45f; cb -= k * 0.5f }
                    val gx = fr((x - cx + y - cy) * 0.70710677f / cell) - 0.5f; val gy = fr((y - cy - x + cx) * 0.70710677f / cell) - 0.5f
                    val dd = sqrt(gx * gx + gy * gy)
                    if (y < tp + e * 0.2f) {
                        val letter = word(name, x, y, (l + r) * 0.5f, tp + e * 0.1f, e * 0.15f)
                        return@B2Px if (letter > 0.5f) c(cr, cg, cb) else c(rf(title) * (0.85f + 0.2f * grain), gf(title) * (0.85f + 0.2f * grain), bf(title) * (0.85f + 0.2f * grain))
                    }
                    val pr = tap(x + off, y); val pg = tap(x, y); val pb = tap(x - off, y + off * 0.5f)
                    fun ink(ch: Float, a: Float): Float {
                        val q = floor(cl((ch - 0.5f) * 1.35f + 0.5f) * 2f + 0.5f) / 2f
                        val t2 = if (q > 0.25f && q < 0.75f) (if (dd < 0.42f) 0.25f else 0.95f) else q
                        return 1f - a + a * t2
                    }
                    if (al(pr) + al(pg) + al(pb) < 0.05f) {
                        // empty sky: a halftone glow from the bottom
                        val k = sm(tp, bt, y)
                        if (dd < 0.55f * k) { cr *= 0.95f; cg *= 0.55f; cb *= 0.42f }
                    } else {
                        cr *= 0.08f + 0.92f * ink(rf(pr), al(pr)); cg *= 0.08f + 0.92f * ink(gf(pg), al(pg)); cb *= 0.1f + 0.9f * ink(bf(pb), al(pb))
                    }
                    val px = x - (r - e * 0.14f); val py = y - (bt - e * 0.14f)
                    val pd = sqrt(px * px + py * py) - e * 0.11f
                    if (badge && pd < 0f) {
                        val num = max(glyph(1, x, y, r - e * 0.21f, bt - e * 0.2f, e * 0.065f, e * 0.12f), glyph(0, x, y, r - e * 0.13f, bt - e * 0.2f, e * 0.065f, e * 0.12f))
                        if (num > 0.5f || pd > -e * 0.012f) { cr = 0.1f; cg = 0.07f; cb = 0.06f } else { cr = 1f; cg = 0.86f; cb = 0.2f }
                    }
                    c(cr, cg, cb)
                }
            }
        },
        colors = listOf(col("color", "Paper", 0xFFF0D896), col("color2", "Masthead", 0xFFC22A20)),
        clip = false,
    )

    // 9 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.NEWSPAPER_DOTS, "Newspaper dots", S,
        "Coarse black halftone on gray newsprint, the ink spreading and bleeding at the dot edges.",
        base(size("Dot size", 0.5f), f("spread", "Ink spread", 0f, 1f, 0.5f), speed("Ink breathes"), seed(),
            ch("shape", "Printed as", 0, "Dots", "Lines", "Squares"), f("heavy", "Ink amount", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Dot angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.NEWSPAPER_DOTS)
            val heavy = v[12]; val shape = v[13].toInt(); val tint = col("color")
            val tr = rf(tint); val tg = gf(tint); val tb = bf(tint)
            val cell = v[1]; val ph = v[2]
            val spread = p("spread")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val rx = (x - cx + y - cy) * 0.70710677f; val ry = (y - cy - x + cx) * 0.70710677f
                    val wx = rx + (noise(rx / (cell * 0.45f), ry / (cell * 0.45f), 4) - 0.5f) * cell * 0.7f * spread
                    val wy = ry + (noise(rx / (cell * 0.45f), ry / (cell * 0.45f), 5) - 0.5f) * cell * 0.7f * spread
                    val i = floor(wx / cell); val j = floor(wy / cell)
                    val mx = (i + 0.5f) * cell; val my = (j + 0.5f) * cell
                    val pic = tap(cx + (mx - my) * 0.70710677f, cy + (mx + my) * 0.70710677f)
                    val dark = if (al(pic) > 0.3f) cl((0.5f - lum(pic)) * 1.5f + 0.4f) else 0.05f
                    val rad1 = cell * 0.66f * heavy * sqrt(dark) * (1f + 0.14f * spread * sin(TF * (ph + hash(i.toInt(), j.toInt(), 6))))
                    val ink = cov(when (shape) {
                        1 -> abs(wy - my) - rad1 * 0.75f
                        2 -> max(abs(wx - mx), abs(wy - my)) - rad1 * 0.85f
                        else -> sqrt((wx - mx) * (wx - mx) + (wy - my) * (wy - my)) - rad1
                    })
                    val g0 = 0.79f + (noise(x / (cell * 0.3f), y / (cell * 0.3f), 7) - 0.5f) * 0.16f
                    val k = g0 + (0.1f - g0) * ink
                    c(k * tr, k * tg, k * 0.95f * tb, al(s))
                }
            }
        },
        colors = listOf(col("color", "Paper tint", 0xFFFFFFFF)),
    )

    // 10 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.RETRO_AD, "Retro ad", S,
        "Fifties advertising: flat cheerful colors, misprinted outlines and a turning sunburst behind.",
        base(speed("Sunburst turns"), b("rays", "Sunburst", true),
            n("count", "Sunburst rays", 3, 40, 14, TrackHint.PLAIN).copy(visible = { k -> Math.round(k("rays")) == 1 }), f("twist", "Curved rays", -4f, 4f, 0f).copy(visible = { k -> Math.round(k("rays")) == 1 }),
            f("keep", "Picture colors", 0f, 1f, 0f, TrackHint.SATURATION), f("outline", "Outline", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.RETRO_AD)
            val count = v[12]; val twist = v[13]; val keep = v[14]; val line = col("color2")
            val e = v[0]; val d = v[1]; val off = v[2]; val ph = v[3]
            val ray = col("color"); val rays = i("rays") == 1
            val tmp = FloatArray(3)
            b2 {
                fun ld(x: Float, y: Float): Float { val q = tap(x, y); return lum(q) * al(q) + (if (al(q) > 0.5f) 0.35f else 0f) }
                B2Px { x, y, s ->
                    var o = 0
                    if (rays) {
                        val f = fr(turnsOf(y - cy, x - cx) * count + ph * 2f + (if (twist == 0f) 0f else twist * sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / e))
                        o = if (f < 0.5f) ray or (0xFF shl 24) else mixRgb(ray or (0xFF shl 24), -1, 0.45f)
                    }
                    if (al(s) > 0f) {
                        hsv(s, tmp)
                        val flat = when {
                            tmp[2] < 0.28f -> 0xFF1F2A4A.toInt()
                            tmp[1] < 0.22f -> 0xFFFAEDD0.toInt()
                            tmp[0] < 0.05f || tmp[0] > 0.85f -> 0xFFE85D4E.toInt()
                            tmp[0] < 0.2f -> 0xFFF2B632.toInt()
                            tmp[0] < 0.48f -> 0xFF7BA05B.toInt()
                            else -> 0xFF29969E.toInt()
                        }
                        o = over(withAl(if (keep > 0f) mixRgb(flat, s or (0xFF shl 24), keep) else flat, al(s)), o)
                    }
                    val ex = x + off; val ey = y + off * 0.6f
                    val g = abs(ld(ex + d, ey) - ld(ex - d, ey)) + abs(ld(ex, ey + d) - ld(ex, ey - d))
                    if (g > 0.3f) o = over(withAl(line, sm(0.3f, 0.5f, g)), o)
                    o
                }
            }
        },
        colors = listOf(col("color", "Sunburst", 0xFFF6C98B), col("color2", "Outline", 0xFF1F2A4A)),
        clip = false,
    )

    // 11 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.WANTED_PRINT, "Wanted poster print", S,
        "A sepia wanted poster with torn, scorched edges around the picture, lit by a flickering lamp.",
        base(f("tear", "Torn edges", 0f, 1f, 0.6f), speed("Flickers / loop"), seed(),
            ch("word", "Headline", 0, "WANTED", "MISSING", "FAMOUS", "WINNER"), f("burn", "Scorched edges", 0.05f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Poster tilt", 0f)),
        pass {
            val v = b2Values(this, EffectType.WANTED_PRINT)
            val name = when (v[12].toInt()) { 1 -> WORD_MISSING; 2 -> WORD_FAMOUS; 3 -> WORD_WINNER; else -> WORD_WANTED }; val burn = v[13]
            val e = v[0]; val light = v[1]
            val l = bounds.left - e * 0.13f; val tp = bounds.top - e * 0.27f; val r = bounds.right + e * 0.13f; val bt = bounds.bottom + e * 0.27f
            val tear = p("tear") * e * 0.07f
            val paper = col("color")
            b2 {
                B2Px { x, y, _ ->
                    val nx = (x - cx) / (e * 0.05f); val ny = (y - cy) / (e * 0.05f)
                    val de = least(x - l, r - x, y - tp, bt - y) - tear * (noise(nx, ny, 3) * 1.4f + noise(nx * 3f, ny * 3f, 4) * 0.6f - 0.55f)
                    if (de < 0f) return@B2Px 0
                    val grain = fbm(x / (e * 0.025f), y / (e * 0.025f), 5)
                    var k = (0.82f + 0.36f * grain) * light * (0.55f + 0.45f * sm(0f, e * 0.09f * burn, de))
                    var cr = rf(paper); var cg = gf(paper); var cb = bf(paper)
                    val pic = tap(x, y)
                    if (al(pic) > 0f) {
                        val q = cl((lum(pic) - 0.5f) * 1.4f + 0.52f)
                        val a = al(pic)
                        cr += ((0.2f + (cr - 0.2f) * q) - cr) * a; cg += ((0.11f + (cg - 0.11f) * q) - cg) * a; cb += ((0.06f + (cb - 0.06f) * q) - cb) * a
                    }
                    val mx = (l + r) * 0.5f
                    var ink = max(word(name, x, y, mx, tp + e * 0.14f, e * 0.17f), word(WORD_REWARD, x, y, mx, bt - e * 0.13f, e * 0.13f))
                    val rule = min(abs(y - (bounds.top - e * 0.025f)), abs(y - (bounds.bottom + e * 0.025f)))
                    if (rule < max(0.7f, e * 0.008f) && x > bounds.left && x < bounds.right) ink = 1f
                    for (side in 0..1) {
                        val ax = x - (if (side == 0) l + e * 0.11f else r - e * 0.11f); val ay = y - (tp + e * 0.06f)
                        if (sqrt(ax * ax + ay * ay) < max(1.2f, e * 0.022f)) ink = 1f
                    }
                    if (ink > 0.5f && noise(x / (e * 0.012f), y / (e * 0.012f), 6) > 0.2f) { cr = 0.2f; cg = 0.1f; cb = 0.06f }
                    k = max(0f, k)
                    c(cr * k, cg * k, cb * k)
                }
            }
        },
        colors = listOf(col("color", "Paper", 0xFFDDBB80)),
        clip = false,
    )

    // 12 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PASSPORT_PHOTO, "Passport photo", S,
        "A flat flash photo on a blue backdrop, with a white print border and a round ink stamp.",
        base(size("Stamp size", 0.5f), speed("Flashes / loop"), seed(),
            ch("place", "Stamp", 0, "Bottom right", "Bottom left", "Top left", "Top right", "None"), ang("stampAngle", "Stamp angle", 20f).copy(visible = { k -> Math.round(k("place")) != 4 }), f("border", "White border", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.PASSPORT_PHOTO)
            val place = v[12].toInt(); val border = v[13]; val sc = v[14]; val ss = v[15]
            val e = v[0]; val flash = v[1]; val sr = v[2]
            val back = col("color"); val stamp = col("color2")
            val sx = if (place == 1 || place == 2) bounds.left + e * 0.04f else bounds.right - e * 0.04f
            val sy = if (place == 2 || place == 3) bounds.top + e * 0.06f else bounds.bottom - e * 0.06f
            b2 {
                B2Px { x, y, s ->
                    val dx = x - cx; val dy = y - cy
                    val vig = 1.08f - 0.3f * sm(0f, e * 1.4f, sqrt(dx * dx + dy * dy)) + 0.35f * flash
                    var cr = rf(back) * vig; var cg = gf(back) * vig; var cb = bf(back) * vig
                    val a = al(s)
                    if (a > 0f) {
                        val lv = lum(s)
                        val fr0 = (rf(s) * 0.82f + lv * 0.18f) * 0.82f + 0.17f + 0.4f * flash
                        val fg0 = (gf(s) * 0.82f + lv * 0.18f) * 0.82f + 0.17f + 0.4f * flash
                        val fb0 = (bf(s) * 0.82f + lv * 0.18f) * 0.82f + 0.19f + 0.4f * flash
                        cr += (fr0 - cr) * a; cg += (fg0 - cg) * a; cb += (fb0 - cb) * a
                    }
                    val frame = abs(box(dx - (bounds.centerX() - cx), dy - (bounds.centerY() - cy), bounds.width() / 2f + e * 0.09f, bounds.height() / 2f + e * 0.09f)) - max(1f, e * 0.022f) * border
                    val w = cov(frame)
                    cr += (0.99f - cr) * w; cg += (0.99f - cg) * w; cb += (0.97f - cb) * w
                    val qx = x - sx; val qy = y - sy
                    val d = sqrt(qx * qx + qy * qy)
                    if (d < sr * 1.05f) {
                        val rx = qx * sc - qy * ss; val ry = qx * ss + qy * sc
                        var ink = max(cov(abs(d - sr * 0.93f) - sr * 0.08f), cov(abs(d - sr * 0.66f) - sr * 0.04f))
                        ink = max(ink, word(WORD_OK, rx, ry, 0f, 0f, sr * 0.6f))
                        if (d > sr * 0.7f && d < sr * 0.83f && fr(turnsOf(qy, qx) * 18f) < 0.5f) ink = 1f
                        ink *= 0.55f + 0.45f * sm(0.2f, 0.55f, noise(x / (e * 0.02f), y / (e * 0.02f), 3))
                        cr += (rf(stamp) - cr) * ink; cg += (gf(stamp) - cg) * ink; cb += (bf(stamp) - cb) * ink
                    }
                    c(cr, cg, cb)
                }
            }
        },
        colors = listOf(col("color", "Backdrop", 0xFF7FAFDD), col("color2", "Stamp", 0xFFC0262C)),
        clip = false,
    )

    // 13 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.MUGSHOT_LINES, "Mugshot lines", S,
        "A booking photo: a height chart on the wall behind and a number board held in front.",
        base(size("Line spacing", 0.5f), speed("Board sways"), seed(),
            b("board", "Number board", true), n("number", "Number (0 = by seed)", 0, 9999, 0, TrackHint.PLAIN).copy(visible = { k -> Math.round(k("board")) == 1 }), f("marks", "Line strength", 0f, 1.3f, 1f, TrackHint.OPACITY, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.MUGSHOT_LINES)
            val shown = v[12] > 0.5f; val marks = v[13]
            val e = v[0]; val gap = v[1]; val sway = v[2]; val number = v[3].toInt()
            val wall = col("color")
            val digits = intArrayOf(number / 1000 % 10, number / 100 % 10, number / 10 % 10, number % 10)
            b2 {
                B2Px { x, y, s ->
                    val up = bounds.bottom - y
                    val k = floor(up / gap + 0.5f)
                    val major = mod(k, 5f) < 0.5f
                    val spot = 1.12f - 0.45f * sm(e * 0.2f, e * 1.3f, sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)))
                    var cr = rf(wall) * spot; var cg = gf(wall) * spot; var cb = bf(wall) * spot
                    val line = cov(abs(up - k * gap) - max(0.55f, e * (if (major) 0.011f else 0.004f)))
                    cr *= 1f - 0.75f * marks * line; cg *= 1f - 0.75f * marks * line; cb *= 1f - 0.75f * marks * line
                    // the height in front of each major line, at both sides of the subject
                    if (mod(k, 2f) < 0.5f && e * 0.13f >= 6f) {
                        val label = mod(k / 2f + 2f, 10f).toInt()
                        val h0 = min(gap * 1.3f, e * 0.13f)
                        val top = bounds.bottom - k * gap - h0 * 0.5f
                        for (side in 0..1) {
                            val x0 = if (side == 0) bounds.left - h0 * 1.5f else bounds.right + h0 * 0.2f
                            if (box(x - x0 - h0 * 0.625f, y - top - h0 * 0.5f, h0 * 0.75f, h0 * 0.6f) < 0f) { cr = rf(wall) * spot; cg = gf(wall) * spot; cb = bf(wall) * spot }
                            if (max(glyph(label, x, y, x0, top, h0 * 0.55f, h0), glyph(0, x, y, x0 + h0 * 0.7f, top, h0 * 0.55f, h0)) > 0.5f) { cr *= 0.2f; cg *= 0.2f; cb *= 0.2f }
                        }
                    }
                    val a = al(s)
                    if (a > 0f) {
                        fun ch(q: Float) = cl((q - 0.5f) * 1.15f + 0.54f)
                        cr += (ch(rf(s)) - cr) * a; cg += (ch(gf(s)) - cg) * a; cb += (ch(bf(s)) - cb) * a
                    }
                    val bx = x - bounds.centerX() - sway; val by = y - (bounds.bottom - e * 0.08f)
                    val board = box(bx, by, e * 0.34f, e * 0.12f)
                    if (shown && board < 0f) {
                        var q = 0.1f
                        if (board > -max(1f, e * 0.018f)) q = 0.9f
                        for (n in 0..3) if (glyph(digits[n], bx, by, -e * 0.27f + n * e * 0.14f, -e * 0.08f, e * 0.1f, e * 0.16f) > 0.5f) q = 0.97f
                        cr = q; cg = q; cb = q
                    }
                    c(cr, cg, cb)
                }
            }
        },
        colors = listOf(col("color", "Wall", 0xFFB9BDB5)),
        clip = false,
    )

    // 14 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SUN_PRINT, "Cyanotype sun print", S,
        "The shape bleached white on deep blue paper, framed by swaying fern silhouettes.",
        base(f("leaves", "Ferns", 0f, 1f, 0.8f), speed("Sways / loop"), seed(),
            n("count", "Fern count", 1, 12, 6, TrackHint.PLAIN), f("big", "Fern size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("swing", "Sway strength", 0f, 1f, 0.16f)),
        pass {
            val v = b2Values(this, EffectType.SUN_PRINT)
            val count = v[12].toInt(); val big = v[13]; val swing = v[14]
            val e = v[0]; val ph = v[1]; val leaves = v[2]
            val blue = col("color")
            val ferns = FloatArray(count * 4)
            val ex = bounds.width() * 0.5f; val ey = bounds.height() * 0.5f
            for (i in 0 until count) {
                val a = TF * (i / count.toFloat() + 0.08f)
                ferns[i * 4] = bounds.centerX() + cos(a) * ex * 1.08f
                ferns[i * 4 + 1] = bounds.centerY() + sin(a) * ey * 1.08f
                // growing along the rim, swaying
                val d = a + 1.75f + swing * sin(TF * (ph + i * 0.37f))
                ferns[i * 4 + 2] = cos(d); ferns[i * 4 + 3] = sin(d)
            }
            b2 {
                B2Px { x, y, _ ->
                    val brush = fbm((x - cx) / (e * 0.3f), (y - cy) / (e * 0.3f), 1)
                    val speck = noise(x / (e * 0.015f), y / (e * 0.015f), 2)
                    val k = 0.75f + 0.45f * brush + (speck - 0.5f) * 0.16f
                    var cr = rf(blue) * k; var cg = gf(blue) * k; var cb = bf(blue) * k
                    val jx = (noise(x / (e * 0.022f), y / (e * 0.022f), 3) - 0.5f) * e * 0.03f
                    val jy = (noise(x / (e * 0.022f), y / (e * 0.022f), 4) - 0.5f) * e * 0.03f
                    val pic = tap(x + jx, y + jy)
                    var white = al(pic) * (0.97f - 0.4f * (1f - lum(pic)) * (1f - lum(pic)))
                    if (leaves > 0f) {
                        var leaf = 0f
                        val len = e * 0.55f * (0.5f + 0.5f * leaves) * big
                        for (n in 0 until count) {
                            val rx = x - ferns[n * 4]; val ry = y - ferns[n * 4 + 1]
                            val al0 = (rx * ferns[n * 4 + 2] + ry * ferns[n * 4 + 3]) / len
                            if (al0 < -0.02f || al0 > 1.15f) continue
                            var side = (ry * ferns[n * 4 + 2] - rx * ferns[n * 4 + 3])
                            side += len * 0.16f * al0 * al0
                            val off = abs(side)
                            if (al0 <= 1f) leaf = max(leaf, cov(off - max(0.55f, len * 0.016f * (1f - al0))))
                            // leaflets angled toward the tip
                            val q = al0 - off / len * 0.55f
                            if (q > 0.04f && q < 1f) {
                                val wave = abs(sin(q * 8f * 3.1415927f))
                                val reach = len * 0.2f * (1f - q * 0.75f) * sqrt(wave)
                                leaf = max(leaf, cov(off - reach))
                            }
                        }
                        white = max(white, leaf * 0.9f)
                    }
                    cr += (0.93f - cr) * white; cg += (0.96f - cg) * white; cb += (0.98f - cb) * white
                    c(cr, cg, cb)
                }
            }
        },
        colors = listOf(col("color", "Blue", 0xFF12417E)),
        clip = false,
    )

    // 15 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.XRAY_FILM, "X-ray film", S,
        "A blue-gray X-ray: see-through flesh, bone-bright edges, film grain and a light bar passing over.",
        base(f("glow", "Bone glow", 0f, 1f, 0.6f), speed("Scans / loop"), seed(),
            f("edges", "Bone edges", 0f, 5f, 1.2f, TrackHint.CONTRAST), f("grain", "Film grain", 0f, 0.8f, 0.12f, TrackHint.NOISE), ch("way", "Light bar moves", 0, "Down", "Sideways"), b("negative", "Reversed (dark bones)", false)),
        pass {
            val v = b2Values(this, EffectType.XRAY_FILM)
            val hard = v[12]; val grainy = v[13]; val across = v[14] > 0.5f; val negative = v[15] > 0.5f
            val ph = v[1]; val st = v[2].toInt(); val d = v[3]
            val tint = col("color"); val glow = p("glow")
            val from = if (across) bounds.left else bounds.top; val far = if (across) bounds.width() else bounds.height()
            val scan = from - far * 0.2f + ph * far * 1.4f
            val band = max(2f, far * 0.07f)
            b2 {
                fun ld(x: Float, y: Float): Float { val q = tap(x, y); return (1.2f - lum(q)) * al(q) }
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val dense = (1f - lum(s))
                    val edge = cl((abs(ld(x + d, y) - ld(x - d, y)) + abs(ld(x, y + d) - ld(x, y - d))) * hard)
                    var near = 0f
                    for (k in 0 until 8) {
                        val a = TF * k / 8f
                        near += al(tap(x + cos(a) * d * 6f, y + sin(a) * d * 6f))
                    }
                    val rim = cl(1f - near / 8f) * 1.6f
                    val bone = cl(edge + rim * glow + max(0f, dense - 0.6f) * 1.6f)
                    val body = 0.14f + 0.55f * dense
                    var cr = rf(tint) * body; var cg = gf(tint) * body; var cb = bf(tint) * body
                    cr += (0.92f - cr) * bone; cg += (0.97f - cg) * bone; cb += (1f - cb) * bone
                    val lit = max(0f, 1f - abs((if (across) x else y) - scan) / band) * 0.28f
                    val grain = (hash((x / max(1f, d * 0.6f)).toInt(), (y / max(1f, d * 0.6f)).toInt(), st) - 0.5f) * grainy
                    if (negative) { cr = 1f - cr; cg = 1f - cg; cb = 1f - cb }
                    c(cr + lit + grain, cg + lit + grain, cb + lit + grain, al(s) * cl(0.72f + 0.28f * bone))
                }
            }
        },
        colors = listOf(col("color", "Film tint", 0xFF86AEC8)),
    )

    // 16 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.BAYER_DITHER_WAVE, "Bayer dither wave", S,
        "Ordered dithering in two inks, a wave of threshold sweeping through it.",
        base(size("Pixel size", 0.5f), f("wave", "Wave strength", 0f, 1f, 0.6f), speed("Waves / loop"),
            n("tones", "Tones", 2, 8, 3, TrackHint.PLAIN), f("length", "Wave length", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Pixel angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.BAYER_DITHER_WAVE)
            val tones = v[12].toInt(); val length = v[13]
            val e = v[0]; val px = v[1]; val ph = v[2]; val wave = v[3]
            val dark = col("color"); val light = col("color2")
            val steps = IntArray(tones) { if (it == 0) dark else if (it == tones - 1) light else mix(dark, light, it / (tones - 1f)) }
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / px); val j = floor((y - cy) / px)
                    val mx = cx + (i + 0.5f) * px; val my = cy + (j + 0.5f) * px
                    val pic = tap(mx, my)
                    if (al(pic) < 0.5f) return@B2Px 0
                    val a0 = mod(2f * mod(i, 2f) + 3f * mod(j, 2f), 4f)
                    val a1 = mod(2f * mod(floor(i / 2f), 2f) + 3f * mod(floor(j / 2f), 2f), 4f)
                    val thr = (4f * a0 + a1 + 0.5f) / 16f
                    val lv = lum(pic) + wave * 0.42f * sin(TF * (((mx - cx) + (my - cy) * 0.6f) / (e * 0.55f * length) - ph))
                    val q = floor(lv * (tones - 1f) + thr)
                    steps[max(0, min(tones - 1, q.toInt()))]
                }
            }
        },
        colors = listOf(col("color", "Dark", 0xFF2B1055), col("color2", "Light", 0xFFFFD6A5)),
        clip = false,
    )

    // 17 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.BLUE_NOISE_STIPPLE, "Blue noise stipple", S,
        "Clean, evenly spread round dots that crowd together in the dark parts (Speed: the dots reshuffle).",
        base(size("Dot size", 0.5f), speed("Shimmer"), b("colored", "Picture colors", true),
            ch("shape", "Dots", 0, "Round", "Squares", "Rings", "Crosses"), f("dot", "Dot fill", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("dense", "Density", 0.2f, 4f, 1f, TrackHint.CONTRAST, "×%.2f")),
        pass {
            val v = b2Values(this, EffectType.BLUE_NOISE_STIPPLE)
            val dotK = v[12]; val shape = v[13].toInt(); val dense = v[14]
            val cell = v[1]; val st = v[2]; val colored = v[3] > 0.5f
            val ink = col("color"); val paper = col("color2")
            b2 {
                B2Px { x, y, s ->
                    if (s ushr 24 == 0) return@B2Px 0
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    var dot = 0f; var best = 0
                    for (dj in -1..1) for (di in -1..1) {
                        val ci = i + di; val cj = j + dj
                        val mx = cx + (ci + 0.5f) * cell; val my = cy + (cj + 0.5f) * cell
                        val pic = tap(mx, my)
                        if (al(pic) < 0.5f) continue
                        val noise0 = fr(52.982918f * fr(0.06711056f * ci + 0.00583715f * cj) + st * 0.381966f)
                        val dark = cl((1f - lum(pic)) * 1.05f * dense + 0.06f)
                        if (noise0 >= dark) continue
                        val d = cov(when (shape) {
                            1 -> max(abs(x - mx), abs(y - my)) - cell * 0.6f * dotK
                            2 -> abs(sqrt((x - mx) * (x - mx) + (y - my) * (y - my)) - cell * 0.6f * dotK) - cell * 0.16f
                            3 -> max(min(abs(x - mx), abs(y - my)) - cell * 0.18f * dotK, max(abs(x - mx), abs(y - my)) - cell * 0.75f * dotK)
                            else -> sqrt((x - mx) * (x - mx) + (y - my) * (y - my)) - cell * 0.68f * dotK
                        })
                        if (d > dot) { dot = d; best = pic }
                    }
                    var o = withAl(paper, al(s))
                    if (dot > 0f) o = over(withAl(if (colored) mul(best, 0.72f) else ink, dot * al(s)), o)
                    o
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF101018), col("color2", "Paper", 0xFFFCFAF4)),
    )

    // 18 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.ONE_BIT_SHADED, "One-bit shaded", S,
        "Pure black and white with old desktop fill patterns, lit by a light circling the shape.",
        base(size("Pixel size", 0.5f), f("light", "Light strength", 0f, 1f, 0.6f), speed("Light turns"),
            ch("pattern", "Fill patterns", 0, "Desktop", "Diagonal lines", "Random dots", "Flat"), b("outline", "Outline", true), f("bright", "Brightness", -0.6f, 0.6f, 0f, TrackHint.EXPOSURE)),
        pass {
            val v = b2Values(this, EffectType.ONE_BIT_SHADED)
            val pattern = v[12].toInt(); val outline = v[13] > 0.5f; val bright = v[14]
            val e = v[0]; val px = v[1]; val a = v[2]; val light = v[3]
            val ink = col("color"); val paper = col("color2")
            val ca = cos(a); val sa = sin(a)
            b2 {
                B2Px { x, y, s ->
                    val i = floor((x - cx) / px); val j = floor((y - cy) / px)
                    val mx = cx + (i + 0.5f) * px; val my = cy + (j + 0.5f) * px
                    val pic = tap(mx, my)
                    if (al(pic) < 0.5f) return@B2Px 0
                    if (outline && (al(tap(mx - px, my)) < 0.5f || al(tap(mx + px, my)) < 0.5f || al(tap(mx, my - px)) < 0.5f || al(tap(mx, my + px)) < 0.5f)) return@B2Px ink
                    val lv = lum(pic) + bright + light * 0.75f * ((mx - cx) * ca + (my - cy) * sa) / e
                    val m4i = mod(i, 4f); val m4j = mod(j, 4f)
                    val black = if (pattern > 0) (if (pattern == 1) (mod(i + j, 5f) + 0.5f) / 5f else if (pattern == 2) hash(i.toInt(), j.toInt(), 5) else 0.5f) >= lv else when {
                        lv > 0.8f -> false
                        lv > 0.62f -> (m4i < 0.5f && m4j < 0.5f) || (abs(m4i - 2f) < 0.5f && abs(m4j - 2f) < 0.5f)
                        lv > 0.45f -> mod(i + j, 4f) < 0.5f
                        lv > 0.28f -> mod(i + j, 2f) < 0.5f
                        lv > 0.12f -> !(mod(i, 2f) < 0.5f && mod(j, 2f) < 0.5f)
                        else -> true
                    }
                    if (black) ink else paper
                }
            }
        },
        colors = listOf(col("color", "Black", 0xFF000000), col("color2", "White", 0xFFFFFFFF)),
        clip = false,
    )

    // 19 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.TWO_BIT_GRAY, "Two-bit gray", S,
        "Chunky pixels in only four grays, the banding crawling across.",
        base(size("Pixel size", 0.5f), speed("Band crawls"),
            n("tones", "Tones", 2, 10, 4, TrackHint.PLAIN), ch("shape", "Pixels", 0, "Squares", "Round"), f("grid", "Pixel grid", 0f, 1f, 0.18f, TrackHint.OPACITY), f("wave", "Band strength", 0f, 0.6f, 0.11f), ang("turn", "Pixel angle", 0f)),
        pass {
            val v = b2Values(this, EffectType.TWO_BIT_GRAY)
            val tones = v[12]; val gridK = v[13]; val wave = v[14]; val round = v[15] > 0.5f
            val cell = v[1]; val ph = v[2]
            val dark = col("color"); val light = col("color2")
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    if (al(pic) < 0.5f) return@B2Px 0
                    val lv = lum(pic) + wave * sin(TF * (ph - (i + j) * 0.09f))
                    val q = floor(cl(lv) * (tones - 0.001f))
                    var c0 = mixRgb(dark or (0xFF shl 24), light or (0xFF shl 24), q / (tones - 1f))
                    if (cell >= 4f && ((x - cx) - i * cell < 1f || (y - cy) - j * cell < 1f)) c0 = mul(c0, gridK)
                    if (round) {
                        val px = x - cx - (i + 0.5f) * cell; val py = y - cy - (j + 0.5f) * cell
                        return@B2Px withAl(c0, cov(sqrt(px * px + py * py) - cell * 0.47f))
                    }
                    c0
                }
            }
        },
        colors = listOf(col("color", "Darkest", 0xFF111114), col("color2", "Lightest", 0xFFE8E8E0)),
        clip = false,
    )

    // 20 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.ATARI_RASTER_BARS, "Atari raster bars", S,
        "A low-res sprite in front of glossy color bars that bounce up and down behind it.",
        base(size("Pixel size", 0.5f), speed("Bounces / loop"),
            n("bars", "Bars", 1, 9, 5, TrackHint.PLAIN), f("thick", "Bar thickness", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("apart", "Bar distance", 0.02f, 0.3f, 0.11f), f("bounce", "Bounce height", 0f, 1.2f, 0.55f, TrackHint.HEIGHT)),
        pass {
            val v = b2Values(this, EffectType.ATARI_RASTER_BARS)
            val count = v[12].toInt(); val apart = v[13]; val thick = v[14]; val bounce = v[15]
            val e = v[0]; val cell = v[1]; val ph = v[2]
            val back = col("color")
            val ys = FloatArray(count) { cy + e * bounce * sin(TF * (ph + it * apart)) }
            val bars = IntArray(count) { fromHsv(it * 0.19f + 0.02f, 0.95f, 1f) }
            b2 {
                B2Px { x, y, _ ->
                    val i = floor((x - cx) / cell); val j = floor((y - cy) / cell)
                    val pic = avg(cx + i * cell, cy + j * cell, cell, cell)
                    if (al(pic) >= 0.5f) {
                        fun q(k: Float) = floor(cl(k) * 3f + 0.5f) / 3f
                        return@B2Px c(q(rf(pic)), q(gf(pic)), q(bf(pic)))
                    }
                    val line = max(1f, cell * 0.5f)
                    val ly = (floor((y - cy) / line) + 0.5f) * line + cy
                    // dim stripes over the whole layer
                    val f = fr((ly - cy) / (e * 0.22f) - ph * 2f)
                    var o = mixRgb(back or (0xFF shl 24), -1, if (f < 0.5f) 0.07f else 0f)
                    for (k in 0 until count) {
                        val d = abs(ly - ys[k]) / (e * 0.075f * thick)
                        if (d < 1f) {
                            val gl = 1f - d
                            o = mixRgb(mul(bars[k], 0.25f + 0.75f * gl), -1, max(0f, gl - 0.7f) * 2.6f)
                        }
                    }
                    o
                }
            }
        },
        colors = listOf(col("color", "Screen", 0xFF0B0B2A)),
        clip = false,
    )
}
