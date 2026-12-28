package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 5 A: twenty stylize looks (dot art, tiles, mosaics, paper, weaving, ...). Sizes follow the
 * element's bounds (not the frame), so a zoomed-out element keeps the same look with a pixel floor.
 * The GPU ports are in GpuBatch5*.kt and use the per-frame helpers declared here.
 */

/** The element's size: the longer side of its bounds. */
internal val Gx.el5: Float get() = max(8f, max(bounds.width(), bounds.height()))

/** A cell of [a] + [b] × "size" element sizes, at least [lo] px. */
internal fun Gx.cell5(lo: Float, a: Float, b: Float) = max(lo, el5 * (a + b * p("size")))

internal fun Gx.mixP5(s: Int, c: Int, k: Float): Int {
    val sa = A(s) / 255f; val ca = A(c) / 255f
    val a = sa + (ca - sa) * k
    if (a <= 0.002f) return 0
    val ws = sa * (1f - k) / a; val wc = ca * k / a
    return rgb((a * 255f + 0.5f).toInt(), rf(s) * ws + rf(c) * wc, gf(s) * ws + gf(c) * wc, bf(s) * ws + bf(c) * wc)
}

/** A pass that computes a styled color per pixel and mixes it over the source by "amount". */
private fun Gx.style5(f: (IntArray, Int, Int, Int) -> Int) = PassFn { src, dst ->
    val k = cl(amt)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        dst[i] = mixP5(src[i], f(src, x, y, src[i]), k)
    }
}

/** Alpha-weighted average of five taps [r] px apart. */
private fun Gx.av5(src: IntArray, x: Float, y: Float, r: Float): Int {
    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
    for (k in 0 until 5) {
        val ox = if (k == 1) -r else if (k == 2) r else 0f
        val oy = if (k == 3) -r else if (k == 4) r else 0f
        val v = sample(src, x + ox, y + oy); val a = A(v) / 255f
        sa += a; sr += rf(v) * a; sg += gf(v) * a; sb += bf(v) * a
    }
    if (sa <= 0.01f) return 0
    return rgb((sa / 5f * 255f + 0.5f).toInt(), sr / sa, sg / sa, sb / sa)
}

/** [top] (alpha [a]) over [under], straight colors. */
private fun Gx.over5(under: Int, r: Float, g: Float, b: Float, a: Float): Int {
    val ta = cl(a); if (ta <= 0f) return under
    val ua = A(under) / 255f; val oa = ta + ua * (1f - ta)
    val wt = ta / oa; val wu = 1f - wt
    return rgb((oa * 255f + 0.5f).toInt(), r * wt + rf(under) * wu, g * wt + gf(under) * wu, b * wt + bf(under) * wu)
}

private fun Gx.over5(under: Int, c: Int, a: Float) = over5(under, rf(c), gf(c), bf(c), a * A(c) / 255f)

/** Whether a die / domino face with [n] pips has one at grid place ([gx], [gy]) of 3 x 3. */
private fun pip5(n: Int, gx: Int, gy: Int): Boolean = when {
    gx == 0 && gy == 0 -> n % 2 == 1
    gx == gy -> n >= 2
    gx == -gy -> n >= 4
    gy == 0 -> n == 6
    else -> false
}

/** Coverage of the pips of [n] at local ([px], [py]) (face half size 1), pip radius [r], [aa] = px per unit. */
private fun pips5(n: Int, px: Float, py: Float, r: Float, aa: Float): Float {
    val gx = (px / 0.52f).roundToInt().coerceIn(-1, 1); val gy = (py / 0.52f).roundToInt().coerceIn(-1, 1)
    if (!pip5(n, gx, gy)) return 0f
    val dx = px - gx * 0.52f; val dy = py - gy * 0.52f
    return ((r - sqrt(dx * dx + dy * dy)) * aa + 0.5f).coerceIn(0f, 1f)
}

// ---- per-frame values shared with the GPU ports --------------------------------------------------

/** The extra settings of an effect (0..3: D of its shader), and the cosine and sine of its "turn" (4, 5: E). */
internal fun Gx.d5(): FloatArray {
    val v = FloatArray(6)
    fun put(a: Float, b: Float = 0f, c: Float = 0f, d: Float = 0f) { v[0] = a; v[1] = b; v[2] = c; v[3] = d }
    fun ip(k: String) = i(k).toFloat()
    val tn = Turn1(if (m.spec.param("turn") != null) p("turn") else 0f)
    v[4] = tn.c; v[5] = tn.s
    when (m.type) {
        EffectType.DOT_TRAILS -> put(p("dot"), ip("shape"), p("back"), p("shrink"))
        EffectType.BYZANTINE_ICON -> put(p("frame"), p("glint"), ip("shape"))
        EffectType.AZULEJO_TILES -> put(ip("motif"), ip("tones"), p("grout"))
        EffectType.STENCIL_LAYERS_POP -> put(p("bridges"), p("bright"))
        EffectType.WAX_RELIEF -> put(p("uneven"), p("shine"), p("rim"))
        EffectType.ZENTANGLE_FILL -> put(ip("only"), p("weight"))
        EffectType.FLIPBOOK_PENCIL -> put(p("ghost"), p("hatch"), p("press"))
        EffectType.LASER_CUT_LAYERS -> put(p("grain"), if (p("shadow") == 0.48f) 0.52f else 1f - p("shadow"))
        EffectType.STICKY_NOTE_WALL -> put(p("mixed"), p("tilt"), p("note"))
        EffectType.DOMINO_PORTRAIT -> put(p("tint"), ip("lay"), p("pip"))
        EffectType.DICE_MOSAIC -> put(p("rolls"), p("die"), p("pip"))
        EffectType.ORIGAMI_FACETS -> put(p("crease"), p("wide"))
        EffectType.RIBBON_WEAVE -> put(p("gapW"), ip("weave"), p("sheen"), if (p("gapW") == 0.07f) 0.93f else 1f - p("gapW"))
        EffectType.WIREFRAME_MESH -> put(ip("shape"), p("keep"), p("glow"))
        EffectType.CONTOUR_CARDS -> put(p("shadow"), p("light"), p("bounce"))
        EffectType.FRIDGE_MAGNETS -> put(p("mixed"), p("thick"), ip("board"), p("tilt"))
        EffectType.STAMP_COLLAGE -> put(p("tilt"), p("mark"), p("tint"))
        EffectType.RECORD_GROOVES -> put(p("groove"), p("gloss"), p("middle"))
        else -> {}
    }
    return v
}

/** Dot trails: ring gap. */
internal fun Gx.dotGap5() = cell5(4.5f, 0.04f, 0.06f)

/** Flip book: the rock of drawing [k] of [steps] (radians). */
internal fun Gx.flipAngle5(k: Int): Float {
    val steps = n * 8
    return if (sp == 0) 0f else sin(TAU * (((k % steps) + steps) % steps) / steps) * p("swing") * 0.5f
}

/** Stencil layers: the offset (x, y) of layer [k] now. */
internal fun Gx.stencilOff5(k: Int): Pair<Float, Float> {
    val q = fr(t * n + 0.08f)
    val e = sm(k * 0.17f, k * 0.17f + 0.22f, q)
    val f = (1f - e * (1f - sm(0.86f, 1f, q))) * el5 * (0.08f + 0.2f * p("size"))
    val a = floatArrayOf(2.6f, 0.4f, -1.2f)[k] + (if (p("way") == 0f) 0f else p("way") * PIF / 180f)
    return cos(a) * f to sin(a) * f
}

fun GenReg.batch5AFx() {
    val S = EffectGroup.STYLIZE

    fx(
        EffectType.DOT_TRAILS, "Dot trails", S,
        "Concentric trails of round dots that follow the outline and march along it.",
        listOf(amount(def = 1f), n("rings", "Outer rings", 1, 6, 3, TrackHint.PLAIN), size("Dot size", 0.35f), speed("March", -8, 8, 2),
            ch("shape", "Dots", 0, "Round", "Squares", "Dashes"), f("dot", "Dot fill", 0.4f, 1.3f, 1f, TrackHint.WIDTH, "×%.2f"), f("shrink", "Outer dots shrink", 0f, 1f, 0.45f), f("back", "Darken inside", 0f, 1f, 0.82f, TrackHint.OPACITY)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val dot = v5[0]; val shape = v5[1].toInt(); val back = v5[2]; val shrink = v5[3]
            val gap = dotGap5(); val rings = i("rings"); val c1 = col("first"); val c2 = col("second"); val el = el5
            PassFn { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = gap * (rings + 1))
                val dIn = Px.distance(src, w, h, outside = false, cap = el)
                style5 { _, x, y, s ->
                    val i = y * w + x
                    val inside = A(s) >= 128
                    val d = if (inside) dIn[i] else dOut[i]
                    val k = floor(d / gap).toInt()
                    var out = if (inside) over5(s, 0.12f, 0.06f, 0.05f, back * A(s) / 255f) else s
                    if (inside || k < rings) {
                        val dk = (k + 0.5f) * gap
                        val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                        val ln = max(6, (TAU * max(gap, if (inside) el * 0.4f - dk else el * 0.4f + dk) / gap).roundToInt())
                        val a = turnsOf(dy, dx) * ln - sp * t * (if (k % 2 == 0) 1f else -1f)
                        val da = (fr(a) - 0.5f) * TAU * sqrt(dx * dx + dy * dy) / ln
                        val dd = if (shape == 1) max(abs(da), abs(d - dk)) * 1.1f else if (shape == 2) max(abs(da) * 0.95f, abs(d - dk) * 2.2f) else sqrt(da * da + (d - dk) * (d - dk))
                        val rr = gap * (if (inside) 0.43f else 0.4f * (1f - shrink * k / rings)) * dot
                        val cov = cl(rr - dd + 0.5f)
                        out = if (inside) over5(out, mixRgb(s, -1, 0.12f), cov * A(s) / 255f)
                        else over5(out, if (k % 2 == 0) c1 else c2, cov)
                    }
                    out
                }.run(src, dst)
            }
        },
        colors = listOf(col("first", "Dots", 0xFFFFF1D0), col("second", "Other dots", 0xFFFF7A2E)), clip = false,
    )

    fx(
        EffectType.BYZANTINE_ICON, "Byzantine gold icon", S,
        "Flat figures on tiny gold leaf tiles that catch a moving glint.",
        listOf(amount(def = 1f), size("Tile size", 0.45f), speed("Glints", -6, 6, 1), seed(),
            ch("shape", "Background", 0, "Arch", "Rectangle", "Oval", "None"), f("frame", "Border width", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("glint", "Glint strength", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.2f"), f("outline", "Outline", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val frame = v5[0]; val glint = v5[1]; val shape = v5[2].toInt()
            val tile = cell5(3f, 0.015f, 0.035f); val bcx = bounds.centerX()
            val hw = bounds.width() * 0.66f; val top = bounds.top - bounds.height() * 0.16f
            val bot = bounds.bottom + bounds.height() * 0.1f; val arch = top + hw
            val e = max(1f, el5 * 0.012f) * p("outline"); val hv = (bot - top) * 0.5f
            fun Gx.q(v: Int): Int = if (A(v) < 128) -1 else ((lum(v) * 3f).roundToInt() * 64 + (rf(v) * 2f).roundToInt() * 16 + (gf(v) * 2f).roundToInt() * 4 + (bf(v) * 2f).roundToInt())
            style5 { src, x, y, s ->
                val px = x + 0.5f; val py = y + 0.5f
                val ix = floor((px - bcx) / tile).toInt(); val iy = floor((py - top) / tile).toInt()
                val gx = fr((px - bcx) / tile); val gy = fr((py - top) / tile)
                val grout = if (min(gx, gy) < max(0.12f, 0.8f / tile)) 0.62f else 1f
                if (A(s) >= 128) {
                    val c = sample(src, px, py)
                    val a = q(c)
                    if (q(sample(src, px + e, py)) != a || q(sample(src, px, py + e)) != a || q(sample(src, px - e, py)) != a || q(sample(src, px, py - e)) != a)
                        rgb(255, 0.2f, 0.07f, 0.04f)
                    else {
                        val v = (0.93f + 0.07f * grout)
                        rgb(255, (floor(rf(c) * 3f + 0.5f) / 3f * 0.85f + 0.12f) * v, (floor(gf(c) * 3f + 0.5f) / 3f * 0.78f + 0.08f) * v, (floor(bf(c) * 3f + 0.5f) / 3f * 0.66f + 0.06f) * v)
                    }
                } else {
                    val dx = abs(px - bcx)
                    val edge = if (shape == 3) 0f else if (shape == 1) min(hw - dx, min(py - top, bot - py)) else if (shape == 2) (1f - sqrt(dx * dx / (hw * hw) + (py - top - hv) * (py - top - hv) / (hv * hv))) * min(hw, hv) else if (py < arch) hw - sqrt((px - bcx) * (px - bcx) + (py - arch) * (py - arch)) else min(hw - dx, bot - py)
                    if (edge <= 0f) 0
                    else if (edge < max(2.5f, tile * 1.5f) * frame) {
                        if (hash(ix, iy, 4) > 0.7f) rgb(255, 0.95f * grout, 0.76f * grout, 0.3f * grout) else rgb(255, 0.5f * grout, 0.09f * grout, 0.07f * grout)
                    } else {
                        val ph = fr((ix + iy * 0.6f) / 17f + hash(ix, iy, 2) * 0.12f - sp * t)
                        val gl = cl(1f - abs(ph - 0.5f) * 6f) * glint
                        val v = (0.72f + 0.34f * hash(ix, iy, 1)) * grout
                        rgb(255, 0.84f * v + gl * 0.35f, 0.64f * v + gl * 0.33f, 0.2f * v + gl * 0.26f)
                    }
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.ROSEMALING, "Rosemaling flourish", S,
        "Painted folk scrolls and petals curl over the edges of the shape.",
        listOf(amount(def = 1f), n("count", "Flourishes", 3, 10, 5, TrackHint.PLAIN), size("Size", 0.5f), speed("Sway / loop", 0, 6, 1),
            n("petals", "Petals", 1, 11, 5, TrackHint.PLAIN), f("fan", "Petal fan", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("curl", "Curl", 0f, 1.8f, 1f, TrackHint.PLAIN, "×%.2f"), f("thick", "Scroll thickness", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("out", "Distance from the middle", 0f, 0.8f, 0.47f, TrackHint.WIDTH)),
        draw { c, p -> rosemaling5(c, p) },
        colors = listOf(col("scroll", "Scrolls", 0xFF1F6E78), col("petal", "Petals", 0xFFC8342B), col("light", "Highlights", 0xFFF5E2B0)),
        blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.AZULEJO_TILES, "Azulejo tiles", S,
        "Blue-and-white glazed square tiles with a painted corner motif.",
        listOf(amount(def = 1f), size("Tile size", 0.4f), speed("Glaze sweeps", -6, 6, 1),
            ch("motif", "Motif", 0, "Corner flowers", "Diamonds", "Circles", "None"), n("tones", "Blue tones", 1, 8, 3, TrackHint.PLAIN), f("grout", "Joint width", 0f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Tile angle", 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val motif = v5[0].toInt(); val tones = v5[1]; val grout = v5[2]; val tn = Turn1(p("turn")); val white = col("white") or (0xFF shl 24)
            val tl = cell5(9f, 0.14f, 0.16f); val el = el5; val ink = col("ink")
            style5 { src, x, y, s ->
                if (A(s) == 0) return@style5 0
                val px = tn.x(x + 0.5f - cx, y + 0.5f - cy); val py = tn.y(x + 0.5f - cx, y + 0.5f - cy)
                val lx = fr(px / tl); val ly = fr(py / tl)
                var v = cl((1f - lum(s)) * 1.8f - 0.25f)
                v = floor(v * tones + 0.5f) / tones
                var c = mix(white, ink, v)
                val ax = min(lx, 1f - lx); val ay = min(ly, 1f - ly)
                val d = sqrt(ax * ax + ay * ay)
                val an = atan2(ay, ax)
                val petal = 0.2f + 0.16f * abs(sin(an * 4f))
                val dm = abs(lx - 0.5f) + abs(ly - 0.5f)
                val aa = tl * 1f
                var m = cl((0.09f - d) * aa + 0.5f)
                m = max(m, cl((d - 0.14f) * aa + 0.5f) * cl((petal - d) * aa + 0.5f))
                m = max(m, cl((0.022f - abs(d - 0.42f)) * aa + 0.5f))
                m = max(m, cl((0.02f - abs(dm - 0.13f)) * aa + 0.5f))
                if (motif == 1) m = max(cl((0.025f - abs(ax + ay - 0.3f)) * aa + 0.5f), cl((0.1f - dm) * aa + 0.5f))
                else if (motif == 2) m = max(cl((0.03f - abs(d - 0.5f)) * aa + 0.5f), max(cl((0.02f - abs(d - 0.36f)) * aa + 0.5f), cl((0.12f - d) * aa + 0.5f)))
                else if (motif == 3) m = 0f
                c = mix(c, if (v > 0.55f) rgb(255, 0.96f, 0.96f, 0.92f) else ink, m * if (v > 0.8f) 0.4f else 0.8f)
                val g = fr((px + py) / (el * 1.4f) - sp * t) - 0.5f
                val glaze = cl(1f - abs(g) * 7f) * 0.35f
                val bev = if (min(lx, ly) < 0.07f) 0.16f else if (max(lx, ly) > 0.93f) -0.14f else 0f
                var out = rgb(255, rf(c) + glaze + bev, gf(c) + glaze + bev, bf(c) + glaze + bev)
                if (min(ax, ay) * tl < max(0.6f, tl * 0.02f) * grout) out = rgb(255, 0.62f, 0.6f, 0.55f)
                withA(out, A(s))
            }
        },
        colors = listOf(col("ink", "Glaze blue", 0xFF12389A), col("white", "Tile", 0xFFF2F2ED)),
    )

    fx(
        EffectType.STENCIL_LAYERS_POP, "Stencil layers pop", S,
        "Three hard stencil layers that slide into register one after another.",
        listOf(amount(def = 1f), size("Slide", 0.4f), speed("Pops / loop", 1, 6, 1),
            ang("way", "Slide direction", 0f), f("bridges", "Stencil bridges", 0f, 0.5f, 0.07f, TrackHint.WIDTH), f("bright", "Darker layers cover", -0.35f, 0.4f, 0f, TrackHint.EXPOSURE)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val bridge = v5[0]; val bright = v5[1]
            val o0 = stencilOff5(0); val o1 = stencilOff5(1); val o2 = stencilOff5(2)
            val c0 = col("base"); val c1 = col("mid"); val c2 = col("dark"); val br = max(5f, el5 * 0.17f)
            style5 { src, x, y, _ ->
                var out = 0
                for (k in 2 downTo 0) {
                    val o = if (k == 0) o0 else if (k == 1) o1 else o2
                    val sx = x + 0.5f - o.first; val sy = y + 0.5f - o.second
                    val v = sample(src, sx, sy)
                    if (A(v) < 128) continue
                    if (k == 1 && (lum(v) > 0.66f + bright || fr((sx + sy - cx - cy) / br) < bridge)) continue
                    if (k == 2 && (lum(v) > 0.38f + bright || fr((sx - sy - cx + cy) / br) < bridge)) continue
                    out = if (k == 0) c0 else if (k == 1) c1 else c2
                    break
                }
                out
            }
        },
        colors = listOf(col("base", "Light layer", 0xFFFFD23C), col("mid", "Middle layer", 0xFFE8435A), col("dark", "Dark layer", 0xFF231B4D)),
        clip = false,
    )

    fx(
        EffectType.WAX_RELIEF, "Wax seal relief", S,
        "The picture stamped as a single-color relief into glossy sealing wax.",
        listOf(amount(def = 1f), size("Seal size", 0.5f), f("depth", "Depth", 0f, 1f, 0.6f), speed("Light sways", 0, 6, 1), seed(),
            f("uneven", "Uneven edge", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f"), f("rim", "Rim height", 0f, 2.5f, 0.9f, TrackHint.HEIGHT), f("shine", "Shine", 0f, 1.5f, 0.45f, TrackHint.EXPOSURE)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val uneven = v5[0]; val shine = v5[1]; val rimH = v5[2]
            val rr = el5 * (0.46f + 0.2f * p("size")); val bx = bounds.centerX(); val by = bounds.centerY()
            val e = max(1f, el5 * 0.014f); val depth = 1f + 3.5f * p("depth")
            val la = -2.3f + 0.8f * sin(TAU * sp * t); val wax = col("wax")
            val lx = cos(la) * 0.714f; val ly = sin(la) * 0.714f
            PassFn { src, dst ->
                val v = FloatArray(w * h) { i -> (0.3f + 0.7f * lum(src[i])) * A(src[i]) / 255f }
                fun vv(x: Float, y: Float) = v[y.toInt().coerceIn(0, h - 1) * w + x.toInt().coerceIn(0, w - 1)]
                fun hg(x: Float, y: Float): Float {
                    val dx = x - bx; val dy = y - by
                    val q = sqrt(dx * dx + dy * dy) / rr
                    val rim = cl(1f - (q - 0.87f) * (q - 0.87f) / 0.0121f)
                    val pic = (vv(x, y) + vv(x - e, y) + vv(x + e, y) + vv(x, y - e) + vv(x, y + e)) * 0.2f
                    return max(sqrt(rim) * rimH, if (q < 0.78f) pic * 0.8f else 0f)
                }
                style5 { _, x, y, _ ->
                    val px = x + 0.5f; val py = y + 0.5f
                    val dx = px - bx; val dy = py - by
                    val d = sqrt(dx * dx + dy * dy)
                    val ux = dx / max(d, 1e-3f); val uy = dy / max(d, 1e-3f)
                    val edge = rr * (1f + 0.16f * uneven * (noise(ux * 2.6f + 7f, uy * 2.6f + 7f, 3) - 0.5f) + 0.04f * uneven * noise(ux * 7f + 9f, uy * 7f + 9f, 5))
                    val cov = cl(edge - d + 0.5f)
                    if (cov <= 0f) 0 else {
                        var nx = (hg(px - e, py) - hg(px + e, py)) * depth * 0.5f
                        var ny = (hg(px, py - e) - hg(px, py + e)) * depth * 0.5f
                        val lip = cl((d - edge + rr * 0.08f) / (rr * 0.08f))
                        nx += ux * lip * 1.2f; ny += uy * lip * 1.2f
                        val l = sqrt(nx * nx + ny * ny + 1f)
                        val df = max(0f, (nx * lx + ny * ly + 0.7f) / l)
                        val hx = lx * 0.54f; val hy = ly * 0.54f; val hz = 0.92f
                        var sh = max(0f, (nx * hx + ny * hy + hz) / (l * 1.0f * sqrt(hx * hx + hy * hy + hz * hz)))
                        sh *= sh; sh *= sh; sh *= sh; sh *= sh
                        val k = 0.32f + 0.95f * df
                        val spc = sh * shine
                        rgb((cov * 255f).toInt(), rf(wax) * k + spc, gf(wax) * k + spc, bf(wax) * k + spc)
                    }
                }.run(src, dst)
            }
        },
        colors = listOf(col("wax", "Wax", 0xFFA81420)), clip = false,
    )

    fx(
        EffectType.ZENTANGLE_FILL, "Zentangle fill", S,
        "Each color region filled with its own doodled black-and-white pattern.",
        listOf(amount(def = 1f), size("Pattern size", 0.4f), speed("Redraws", 0, 8, 2), seed(),
            ch("only", "Pattern", 0, "One per color", "Stripes", "Grid", "Rings", "Dots", "Waves", "Scales"), f("weight", "Line weight", -0.1f, 0.25f, 0f, TrackHint.WIDTH), f("outline", "Outline", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val only = v5[0].toInt(); val wt = v5[1]
            val cs = cell5(4f, 0.03f, 0.06f); val e = max(0.9f, el5 * 0.009f) * p("outline")
            val k = if (sp == 0) 0 else step(n * 4)
            fun Gx.id(v: Int): Int = if (A(v) < 128) -1 else (rf(v) * 2f + 0.5f).toInt() * 9 + (gf(v) * 2f + 0.5f).toInt() * 3 + (bf(v) * 2f + 0.5f).toInt()
            style5 { src, x, y, s ->
                if (A(s) == 0) return@style5 0
                val px = x + 0.5f + (noise(x / cs, y / cs, 20 + k) - 0.5f) * cs * 0.3f
                val py = y + 0.5f + (noise(x / cs, y / cs, 60 + k) - 0.5f) * cs * 0.3f
                val r = id(sample(src, px, py))
                val edge = id(sample(src, px - e, py)) != r || id(sample(src, px + e, py)) != r || id(sample(src, px, py - e)) != r || id(sample(src, px, py + e)) != r
                val qx = (px - cx) / cs; val qy = (py - cy) / cs
                val kind = if (only > 0) only - 1 else (hash(r, 3, 1) * 6f).toInt()
                val ink = if (edge) 1f else when (kind) {
                    0 -> cl((0.2f + wt - abs(fr(qx + qy) - 0.5f)) * cs * 0.7f + 0.5f)
                    1 -> cl((0.11f + wt - min(abs(fr(qx) - 0.5f), abs(fr(qy) - 0.5f))) * cs + 0.5f)
                    2 -> {
                        val a = fr(qx / 1.8f) - 0.5f; val b = fr(qy / 1.8f) - 0.5f
                        cl((0.22f + wt - abs(fr(sqrt(a * a + b * b) * 4.5f) - 0.5f)) * cs * 0.4f + 0.5f)
                    }
                    3 -> {
                        val row = floor(qy)
                        val a = fr(qx + row * 0.5f) - 0.5f; val b = fr(qy) - 0.5f
                        cl((0.3f + wt - sqrt(a * a + b * b)) * cs + 0.5f)
                    }
                    4 -> cl((0.19f + wt - abs(fr(qy + 0.35f * sin(qx * PIF)) - 0.5f)) * cs + 0.5f)
                    else -> {
                        val row = floor(qy)
                        val a = fr((qx + row * 0.75f) / 1.5f) - 0.5f; val b = fr(qy)
                        val d = sqrt(a * a * 2.25f + (1f - b) * (1f - b))
                        cl((0.2f + wt - abs(fr(d * 2.4f) - 0.5f)) * cs * 0.6f + 0.5f)
                    }
                }
                val tone = if (lum(s) < 0.3f) 0.25f else 0f
                val v = lerp(0.96f - tone, 0.06f, ink)
                rgb(A(s), v, v, v * 0.96f)
            }
        },
    )

    fx(
        EffectType.FLIPBOOK_PENCIL, "Flip book pencil", S,
        "Pencil frames with faint ghost lines of the drawing before.",
        listOf(amount(def = 1f), f("swing", "Movement", 0f, 1f, 0.7f), f("wobble", "Line wobble", 0f, 1f, 0.5f), speed("Flips", 0, 6, 1), seed(),
            f("ghost", "Ghost lines", 0f, 2f, 1f, TrackHint.OPACITY, "×%.2f"), f("press", "Pencil pressure", 0.2f, 5f, 1f, TrackHint.CONTRAST, "×%.2f"), f("hatch", "Hatching width", 0f, 1f, 0.3f, TrackHint.WIDTH)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val ghost = v5[0]; val hatchW = v5[1]; val press = v5[2]
            val wob = p("wobble") * max(0.8f, el5 * 0.018f); val r = max(0.8f, el5 * 0.007f); val gs = max(3f, el5 * 0.07f)
            val steps = n * 8; val k = if (sp == 0) 0 else step(steps)
            val cs = FloatArray(3); val sn = FloatArray(3); val seeds = IntArray(3)
            for (j in 0 until 3) { val a = flipAngle5(k - j); cs[j] = cos(a); sn[j] = sin(a); seeds[j] = ((k - j) % steps + steps) % steps }
            val hs = max(3f, el5 * 0.035f); val pap = col("paper")
            fun Gx.v(src: IntArray, x: Float, y: Float): Float { val s = sample(src, x, y); val a = A(s) / 255f; return lum(s) * a + 1.3f * (1f - a) }
            style5 { src, x, y, _ ->
                var out = 0
                for (j in 2 downTo 0) {
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                    val px = cx + dx * cs[j] + dy * sn[j] + (noise(x / gs, y / gs, 30 + seeds[j]) - 0.5f) * wob * 2f
                    val py = cy - dx * sn[j] + dy * cs[j] + (noise(x / gs, y / gs, 70 + seeds[j]) - 0.5f) * wob * 2f
                    val e = abs(v(src, px + r, py) - v(src, px - r, py)) + abs(v(src, px, py + r) - v(src, px, py - r))
                    val line = cl(e * 2.4f * press)
                    if (j == 0) {
                        val s = sample(src, px, py); val a = A(s) / 255f
                        if (a > 0f) {
                            val hatch = if (fr((px - py) / hs) < hatchW) cl(0.75f - lum(s)) else 0f
                            val tone = 1f - (1f - lum(s)) * 0.18f
                            out = over5(out, rf(pap) * tone, gf(pap) * tone, bf(pap) * tone, a)
                            out = over5(out, 0.2f, 0.2f, 0.24f, hatch * a)
                        }
                        out = over5(out, 0.13f, 0.13f, 0.17f, line)
                    } else out = over5(out, if (j == 1) 0.25f else 0.3f, 0.45f, if (j == 1) 0.85f else 0.75f, line * (if (j == 1) 0.75f else 0.5f) * ghost)
                }
                out
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFF4F0E4)), clip = false,
    )

    fx(
        EffectType.LENTICULAR_CARD, "Lenticular card", S,
        "Fine vertical ridges that switch between two color versions as it tilts.",
        listOf(amount(def = 1f), size("Ridge width", 0.4f), f("shift", "Second version hue", -180f, 180f, 150f, TrackHint.HUE), speed("Tilts", 1, 8, 1),
            f("relief", "Ridge depth", 0f, 2f, 1f, TrackHint.CONTRAST, "×%.2f"), f("gloss", "Gloss", 0f, 1f, 0.3f, TrackHint.EXPOSURE), ang("turn", "Ridge angle", 0f)),
        recolor {
            if (amt <= 0f) return@recolor null
            val per = cell5(3f, 0.02f, 0.05f); val el = el5; val shift = p("shift"); val k = cl(amt)
            val relief = p("relief"); val gloss = p("gloss"); val tn = Turn1(p("turn"))
            PixFn { c, x, y ->
                val dx = tn.x(x + 0.5f - cx, y + 0.5f - cy)
                val q = fr(dx / per)
                val tilt = cl(0.5f + 0.8f * sin(TAU * (sp * t + dx / (el * 2.4f))))
                val b = cl((tilt - q) * per + 0.5f)
                val alt = sat(hueRot(c, shift), 1.4f)
                val v = mix(c, alt, b)
                var cyl = 0.62f + 0.48f * sin(PIF * q)
                if (relief != 1f) cyl = 1f + (cyl - 1f) * relief
                val gl = cl(1f - abs(q - (0.2f + 0.6f * tilt)) * 6f) * gloss
                mixRgb(c, rgb(255, rf(v) * cyl + gl, gf(v) * cyl + gl, bf(v) * cyl + gl), k)
            }
        },
    )

    fx(
        EffectType.LASER_CUT_LAYERS, "Laser cut layers", S,
        "Stacked laser-cut wooden sheets, one per brightness level.",
        listOf(amount(def = 1f), n("levels", "Sheets", 3, 7, 5, TrackHint.PLAIN), size("Sheet thickness", 0.5f), speed("Light sways", 0, 6, 1), seed(),
            f("shadow", "Shadow", 0f, 1f, 0.48f, TrackHint.OPACITY), f("grain", "Wood grain", 0f, 5f, 1f, TrackHint.NOISE, "×%.2f"), f("burnW", "Burnt edge width", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val grainK = v5[0]; val shade = v5[1]; val burn = col("burn") or (0xFF shl 24)
            val lv = i("levels"); val off = max(1.2f, el5 * (0.008f + 0.03f * p("size")))
            val la = -2.2f + 0.9f * sin(TAU * sp * t); val lx = cos(la) * off; val ly = sin(la) * off
            val e = max(0.9f, el5 * 0.008f) * p("burnW"); val gs = max(2f, el5 * 0.022f)
            val lo = col("low"); val hi = col("high")
            fun Gx.lvl(src: IntArray, x: Float, y: Float): Int { val s = sample(src, x, y); return if (A(s) < 128) -1 else (lum(s) * lv).toInt().coerceIn(0, lv - 1) }
            style5 { src, x, y, s ->
                if (A(s) == 0) return@style5 0
                val px = x + 0.5f; val py = y + 0.5f
                val m = max(0, lvl(src, px, py))
                val wob = noise(px / (gs * 5f), py / (gs * 2f), 4) * 5f
                val grain = sin(((py - cy) / gs + wob + m * 2.7f) * 2.4f) * 0.07f + (noise(px / (gs * 9f), py / (gs * 0.5f), 9) - 0.5f) * 0.14f
                var c = mix(lo, hi, m / (lv - 1f))
                var v = 1f + grain * grainK
                if (lvl(src, px + lx, py + ly) > m || lvl(src, px + lx * 2f, py + ly * 2f) > m + 1) v *= shade
                val burnt = lvl(src, px - e, py) < m || lvl(src, px + e, py) < m || lvl(src, px, py - e) < m || lvl(src, px, py + e) < m
                if (burnt) c = burn
                else if (lvl(src, px - lx * 0.6f, py - ly * 0.6f) > m) v *= 0.8f
                rgb(A(s), rf(c) * v, gf(c) * v, bf(c) * v)
            }
        },
        colors = listOf(col("low", "Bottom wood", 0xFF5A3218), col("high", "Top wood", 0xFFF2D3A0), col("burn", "Burnt edge", 0xFF381A0A)),
    )

    fx(
        EffectType.STICKY_NOTE_WALL, "Sticky note wall", S,
        "The picture rebuilt from a grid of fluttering square paper notes.",
        listOf(amount(def = 1f), size("Note size", 0.4f), f("flutter", "Flutter", 0f, 1f, 0.6f), speed("Flutters", 0, 8, 2), seed(),
            f("mixed", "Colorful paper", 0f, 1f, 0f, TrackHint.SATURATION), f("tilt", "Crooked", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f"), f("note", "Note overlap", 0.3f, 0.66f, 0.53f, TrackHint.WIDTH)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val mixed = v5[0]; val tilt = v5[1]; val half = v5[2]
            val c = cell5(6f, 0.08f, 0.1f); val fl = p("flutter")
            style5 { src, x, y, _ ->
                var out = 0
                val px = x + 0.5f - cx; val py = y + 0.5f - cy
                val ix = floor(px / c).toInt(); val iy = floor(py / c).toInt()
                for (j in -1..1) for (i in -1..1) {
                    val ax = ix + i; val ay = iy + j
                    val mx = (ax + 0.5f + (hash(ax, ay, 1) - 0.5f) * 0.2f) * c
                    val my = (ay + 0.5f + (hash(ax, ay, 2) - 0.5f) * 0.2f) * c
                    val av = av5(src, cx + (ax + 0.5f) * c, cy + (ay + 0.5f) * c, c * 0.3f)
                    if (A(av) < 70) continue
                    val f = max(0f, sin(TAU * (sp * t + hash(ax, ay, 3)))) * fl
                    val an = (hash(ax, ay, 4) - 0.5f) * 0.3f * tilt
                    val ca = cos(an); val sa = sin(an)
                    val dx = px - mx; val dy = py - my
                    val lu = (dx * ca + dy * sa) / c; val lw = (-dx * sa + dy * ca) / c
                    val vr = cl((lw + half) / (2f * half))
                    val hb = half - 0.2f * f
                    val hwd = half * (1f + 0.14f * f * vr * vr)
                    val inside = cl((hwd - abs(lu)) * c + 0.5f) * cl((lw + half) * c + 0.5f) * cl((hb - lw) * c + 0.5f)
                    val su = lu - 0.06f; val sw = lw - 0.06f - 0.14f * f
                    val shadow = cl((half - abs(su)) * c * 0.4f + 0.5f) * cl((half - abs(sw)) * c * 0.4f + 0.5f)
                    out = over5(out, 0f, 0f, 0f, shadow * 0.32f)
                    if (inside > 0f) {
                        var n0 = sat(av, 1.25f)
                        if (mixed > 0f) n0 = mixRgb(n0, fromHsv(floor(hash(ax, ay, 5) * 5f) / 5f + 0.14f, 0.5f, 1f), mixed)
                        var v = if (lw < -0.36f) 0.9f else 1f
                        v += f * cl((vr - 0.5f) * 2f) * 0.3f - (vr - 0.5f) * 0.1f
                        out = over5(out, (rf(n0) * 0.88f + 0.12f) * v, (gf(n0) * 0.88f + 0.11f) * v, (bf(n0) * 0.88f + 0.07f) * v, inside)
                    }
                }
                out
            }
        },
        clip = false,
    )

    fx(
        EffectType.DOMINO_PORTRAIT, "Domino portrait", S,
        "Domino tiles whose pip counts follow the brightness.",
        listOf(amount(def = 1f), size("Tile size", 0.35f), ch("style", "Tiles", 1, "Black", "Ivory"), speed("Ripples", -6, 6, 1),
            ch("lay", "Laid", 0, "Upright", "Flat"), f("pip", "Pip size", 0.4f, 1.15f, 1f, TrackHint.WIDTH, "×%.2f"), f("tint", "Picture color", 0f, 1f, 0f, TrackHint.SATURATION)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val tint = v5[0]; val flat = v5[1] > 0.5f; val pip = v5[2]
            val c = cell5(5f, 0.09f, 0.08f); val ivory = i("style") == 1
            style5 { src, x, y, _ ->
                val px = if (flat) y + 0.5f - cy else x + 0.5f - cx; val py = if (flat) x + 0.5f - cx else y + 0.5f - cy
                val ix = floor(px / c).toInt()
                val off = if (ix % 2 == 0) 0f else c
                val iy = floor((py + off) / (2f * c)).toInt()
                val mx = (ix + 0.5f) * c; val my = (iy * 2f + 1f) * c - off
                val top = py < my
                val ty = if (top) -c * 0.5f else c * 0.5f
                val av = if (flat) av5(src, cx + my + ty, cy + mx, c * 0.3f) else av5(src, cx + mx, cy + my + ty, c * 0.3f)
                val whole = if (flat) av5(src, cx + my, cy + mx, c * 0.5f) else av5(src, cx + mx, cy + my, c * 0.5f)
                if (A(whole) < 80) return@style5 0
                val ph = fr(sp * t - ix * 0.07f) - 0.5f
                val tip = if (sp == 0) 0f else cl(1f - abs(ph) * 5f)
                val lu = (px - mx) / (c * 0.5f) / (1f - 0.4f * tip); val lv = (py - my) / (c * 0.5f)
                val qx = abs(lu) - 0.74f; val qy = abs(lv) - 1.74f
                val d = sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) + min(max(qx, qy), 0f) - 0.18f
                val cov = cl(-d * c * 0.5f + 0.5f)
                val gap = rgb(255, 0.2f, 0.16f, 0.14f)
                if (cov <= 0f) return@style5 gap
                val base = if (ivory) 0.93f else 0.1f
                val dot = if (ivory) 0.08f else 0.95f
                val lm = if (A(av) < 80) 1f else lum(av)
                var pn = (cl(((if (ivory) 1f - lm else lm) - 0.5f) * 1.6f + 0.5f) * 6f).roundToInt().coerceIn(0, 6)
                if (A(av) < 80) pn = if (ivory) 0 else 6
                var v = base + (if (lu + lv * 0.5f < -0.4f) 0.08f else 0f) + tip * 0.25f
                val bar = cl((0.07f - abs(lv)) * c * 0.5f + 0.5f) * cl((0.7f - abs(lu)) * c * 0.5f + 0.5f)
                v = lerp(v, if (ivory) 0.45f else 0.6f, bar)
                v = lerp(v, dot, pips5(pn, lu, if (top) lv + 0.95f else lv - 0.95f, 0.27f * pip, c * 0.5f))
                val face = if (tint > 0f) rgb(255, v * lerp(1f, rf(whole), tint), v * lerp(1f, gf(whole), tint), v * lerp(0.95f, bf(whole), tint)) else rgb(255, v, v, v * 0.95f)
                mix(gap, face, cov)
            }
        },
        clip = false,
    )

    fx(
        EffectType.DICE_MOSAIC, "Dice mosaic", S,
        "Dice faces chosen by brightness, a few re-rolling each beat.",
        listOf(amount(def = 1f), size("Die size", 0.4f), f("tint", "Picture color", 0f, 1f, 0.75f), speed("Beats", 0, 6, 2), seed(),
            f("rolls", "Dice re-rolled", 0f, 1f, 0.14f), f("die", "Die fill", 0.5f, 1.06f, 1f, TrackHint.WIDTH, "×%.2f"), f("pip", "Pip size", 0.4f, 1.2f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val rolls = v5[0]; val die = v5[1]; val pip = v5[2]
            val c = cell5(6f, 0.08f, 0.08f); val tint = p("tint")
            val beat = if (sp == 0) 0 else step(n * 4)
            style5 { src, x, y, _ ->
                val px = x + 0.5f - cx; val py = y + 0.5f - cy
                val ix = floor(px / c).toInt(); val iy = floor(py / c).toInt()
                val av = av5(src, cx + (ix + 0.5f) * c, cy + (iy + 0.5f) * c, c * 0.3f)
                if (A(av) < 80) return@style5 0
                val roll = sp != 0 && hash(ix * 57 + iy, beat, 5) < rolls
                var pn = 1 + ((1f - lum(av)) * 5f).roundToInt().coerceIn(0, 5)
                var an = 0f; var sc = 0.47f * die
                if (roll) {
                    pn = 1 + (hash(ix * 57 + iy, beat, 9) * 6f).toInt().coerceIn(0, 5)
                    an = (hash(ix * 57 + iy, beat, 11) - 0.5f) * 1.3f; sc = 0.41f * die
                }
                val ca = cos(an); val sa = sin(an)
                val dx = px - (ix + 0.5f) * c; val dy = py - (iy + 0.5f) * c
                val lu = (dx * ca + dy * sa) / (c * sc); val lv = (-dx * sa + dy * ca) / (c * sc)
                val qx = abs(lu) - 0.72f; val qy = abs(lv) - 0.72f
                val d = sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) + min(max(qx, qy), 0f) - 0.26f
                val cov = cl(-d * c * sc + 0.5f)
                val gap = rgb(255, rf(av) * 0.22f, gf(av) * 0.22f, bf(av) * 0.25f)
                if (cov <= 0f) return@style5 gap
                val r = lerp(0.96f, rf(av), tint); val g = lerp(0.95f, gf(av), tint); val b = lerp(0.9f, bf(av), tint)
                val bev = if (lu + lv < -1.05f) 0.22f else if (lu + lv > 1.05f) -0.25f else 0f
                var face = rgb(255, r + bev, g + bev, b + bev)
                val dot = if (lum(face) > 0.5f) 0.08f else 0.98f
                face = mix(face, rgb(255, dot, dot, dot), pips5(pn, lu, lv, 0.21f * pip, c * sc))
                mix(gap, face, cov)
            }
        },
        clip = false,
    )

    fx(
        EffectType.ORIGAMI_FACETS, "Origami facets", S,
        "Folded paper triangles, each lit as its own crease.",
        listOf(amount(def = 1f), size("Fold size", 0.4f), f("fold", "Fold depth", 0f, 1f, 0.6f), speed("Light turns", -4, 4, 1), seed(),
            f("crease", "Crease strength", 0f, 4f, 1f, TrackHint.CONTRAST, "×%.2f"), f("wide", "Crease width", 0.3f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), ang("turn", "Fold angle", 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val crease = v5[0]; val wide = v5[1]; val tn = Turn1(p("turn"))
            val c = cell5(6f, 0.1f, 0.14f); val fold = p("fold")
            val light = -2.2f + TAU * sp * t
            style5 { src, x, y, _ ->
                val py = tn.y(x + 0.5f - cx, y + 0.5f - cy); val px = tn.x(x + 0.5f - cx, y + 0.5f - cy)
                val v = py / (c * 0.866f); val uu = px / c - v * 0.5f
                val i = floor(uu).toInt(); val j = floor(v).toInt()
                val a = uu - i; val b = v - j
                val up = a + b > 1f
                val gu = i + if (up) 0.6667f else 0.3333f; val gv = j + if (up) 0.6667f else 0.3333f
                val mx = (gu + gv * 0.5f) * c; val my = gv * c * 0.866f
                val av = av5(src, cx + tn.bx(mx, my), cy + tn.by(mx, my), c * 0.15f)
                if (A(av) < 100) return@style5 0
                val b0 = if (up) 1f - b else a; val b1 = if (up) 1f - a else b; val b2 = if (up) a + b - 1f else 1f - a - b
                val na = hash(i, j, if (up) 2 else 1) * TAU
                val lit = cos(na - light)
                var k = 1f + lit * 0.42f * fold + (b0 - b1) * 0.3f * fold
                val m = min(b0, min(b1, b2))
                val line = cl((0.9f * wide - m * c * 0.866f) + 0.3f)
                k += line * (if (lit > 0f) 0.3f else -0.25f) * (0.4f + 0.6f * fold) * crease
                rgb(255, rf(av) * k + 0.03f, gf(av) * k + 0.03f, bf(av) * k + 0.03f)
            }
        },
        clip = false,
    )

    fx(
        EffectType.RIBBON_WEAVE, "Ribbon weave portrait", S,
        "Wide satin ribbons woven over and under with a sliding sheen.",
        listOf(amount(def = 1f), size("Ribbon width", 0.4f), speed("Sheen", -6, 6, 1),
            ch("weave", "Weave", 0, "Plain", "Twill", "Basket"), f("gapW", "Gap between ribbons", 0f, 0.35f, 0.07f, TrackHint.WIDTH), f("sheen", "Sheen strength", 0f, 1.5f, 0.55f, TrackHint.EXPOSURE), ang("turn", "Weave angle", 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val gap = v5[0]; val weave = v5[1].toInt(); val gloss = v5[2]; val far = v5[3]; val tn = Turn1(p("turn"))
            val across = if (gap == 0.07f) 0.86f else far - gap
            val c = cell5(5f, 0.07f, 0.1f); val el = el5
            style5 { src, x, y, s ->
                if (A(s) == 0) return@style5 0
                val px = tn.x(x + 0.5f - cx, y + 0.5f - cy); val py = tn.y(x + 0.5f - cx, y + 0.5f - cy)
                val i = floor(px / c).toInt(); val j = floor(py / c).toInt()
                val a = fr(px / c); val b = fr(py / c)
                val hIn = b > gap && b < far; val vIn = a > gap && a < far
                val hOver = when (weave) { 1 -> Math.floorMod(i + j, 4) < 2; 2 -> (Math.floorDiv(i, 2) + Math.floorDiv(j, 2)) % 2 == 0; else -> (i + j) % 2 == 0 }
                if (!hIn && !vIn) return@style5 rgb(A(s), rf(s) * 0.15f, gf(s) * 0.15f, bf(s) * 0.15f)
                val horiz = if (hIn && vIn) hOver else hIn
                var col = if (tn.on) {
                    val mx = if (horiz) px else (i + 0.5f) * c; val my = if (horiz) (j + 0.5f) * c else py
                    sample(src, cx + tn.bx(mx, my), cy + tn.by(mx, my))
                } else if (horiz) sample(src, x + 0.5f, cy + (j + 0.5f) * c) else sample(src, cx + (i + 0.5f) * c, y + 0.5f)
                if (A(col) < 128) col = s
                val cross = if (horiz) (b - gap) / across else (a - gap) / across
                val along = if (horiz) a else b
                val top = if (horiz) hOver else !hOver
                var k = 0.66f + 0.46f * sin(PIF * cl(cross))
                k *= if (top) 1f + 0.12f * sin(PIF * along) else 0.55f + 0.45f * cl(min(along, 1f - along) * -2f + 1f)
                val q = fr((if (horiz) px + py * 0.4f else py - px * 0.4f) / (el * 0.8f) - sp * t) - 0.5f
                val sheen = cl(1f - abs(q) * 5f) * cl(1f - abs(cross - 0.35f) * 2.2f) * gloss
                rgb(A(s), rf(col) * k + sheen, gf(col) * k + sheen, bf(col) * k + sheen)
            }
        },
    )

    fx(
        EffectType.WIREFRAME_MESH, "Wireframe mesh", S,
        "A glowing triangle mesh bent by the picture's brightness.",
        listOf(amount(def = 1f), size("Mesh size", 0.35f), f("bend", "Relief", 0f, 1f, 0.6f), speed("Waves", -6, 6, 1),
            ch("shape", "Mesh of", 0, "Triangles", "Squares", "Lines"), f("thick", "Line thickness", 0.3f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), f("glow", "Glow", 0f, 1f, 0.4f, TrackHint.EXPOSURE), f("keep", "Picture color", 0f, 1f, 0.6f, TrackHint.SATURATION)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val shape = v5[0].toInt(); val keep = v5[1]; val halo = v5[2]
            val c = cell5(5f, 0.055f, 0.08f); val r = c * 0.8f
            val bend = p("bend") * c * 1.7f * (0.75f + 0.25f * sin(TAU * sp * t))
            val line = col("line"); val lw = max(0.55f, c * 0.045f) * p("thick")
            style5 { src, x, y, _ ->
                val px = x + 0.5f; val py = y + 0.5f
                val av = av5(src, px, py, r)
                val l = lum(av) * A(av) / 255f
                val qy = py + (l - 0.3f) * bend
                val on = A(sample(src, px, qy)) / 255f
                if (on <= 0f) return@style5 0
                val v = (qy - cy) / (c * 0.866f); val uu = (px - cx) / c - (if (shape == 1) 0f else v * 0.5f)
                val d0 = abs(fr(v + 0.5f) - 0.5f); val d1 = if (shape == 2) 0.5f else abs(fr(uu + 0.5f) - 0.5f); val d2 = if (shape == 0) abs(fr(uu + v + 0.5f) - 0.5f) else 0.5f.coerceAtMost(d0 + d1)
                val d = min(d0, min(d1, d2)) * c * 0.866f
                val node = cl(1f - (d0 + d1 + d2) * 2.6f)
                val wave = cl(1f - abs(fr(v * 0.11f - sp * t) - 0.5f) * 5f)
                val glow = cl(cl(lw - d + 0.6f) + halo * cl(1f - d / (c * 0.28f)) + node) * (0.55f + 0.45f * l + 0.5f * wave)
                val hot = cl(glow - 0.9f)
                val gw = glow * (0.3f + 0.95f * l)
                val lc = mix(line, av, keep)
                rgb((on * 255f).toInt(), 0.02f + rf(lc) * gw + hot * l, 0.03f + gf(lc) * gw + hot * l, 0.09f + bf(lc) * gw + hot * l)
            }
        },
        colors = listOf(col("line", "Mesh", 0xFF2FF0D8)), clip = false,
    )

    fx(
        EffectType.CONTOUR_CARDS, "Contour stack cards", S,
        "Posterized levels lifted off each other with small drop shadows.",
        listOf(amount(def = 1f), n("levels", "Levels", 2, 6, 4, TrackHint.PLAIN), size("Lift", 0.5f), speed("Bounces", 0, 6, 1),
            f("shadow", "Shadow", 0f, 2f, 1f, TrackHint.OPACITY, "×%.2f"), f("light", "Light edge", 0f, 0.8f, 0.3f, TrackHint.EXPOSURE), f("bounce", "Bounce strength", 0f, 1f, 0.5f, TrackHint.HEIGHT)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val dark = v5[0]; val light = v5[1]; val bounce = v5[2]
            val s1 = if (dark == 1f) 0.55f else 1f - 0.45f * dark; val s2 = if (dark == 1f) 0.6f else 1f - 0.4f * dark
            val lv = i("levels"); val d = max(1.2f, el5 * (0.012f + 0.038f * p("size")))
            val lift = FloatArray(7) { k -> k * d * (1f + bounce * sin(TAU * (sp * t + k * 0.17f))) }
            fun Gx.card(src: IntArray, x: Float, y: Float, k: Int): Boolean { val s = sample(src, x, y); return A(s) >= 128 && (k == 0 || lum(s) * lv >= k) }
            style5 { src, x, y, _ ->
                val px = x + 0.5f; val py = y + 0.5f
                var k = lv - 1
                while (k >= 0 && !card(src, px + lift[k] * 0.6f, py + lift[k], k)) k--
                var shadow = false
                for (j in max(k + 1, 1) until lv) if (card(src, px + lift[j] * 0.6f - d, py + lift[j] - d * 1.4f, j)) { shadow = true; break }
                if (k < 0) return@style5 if (card(src, px - d, py - d * 1.4f, 0)) rgb((90f * dark).toInt(), 0f, 0f, 0f) else 0
                val sx = px + lift[k] * 0.6f; val sy = py + lift[k]
                val s = sample(src, sx, sy)
                val tone = (k + 0.5f) / lv
                val base = if (k == 0) min(lum(s), tone) else tone
                val f = base / max(lum(s), 0.08f)
                val q = max(2f, lv - 1f)
                var r = floor(cl(rf(s) * f) * q + 0.5f) / q * 0.9f + 0.07f
                var g = floor(cl(gf(s) * f) * q + 0.5f) / q * 0.9f + 0.07f
                var b = floor(cl(bf(s) * f) * q + 0.5f) / q * 0.9f + 0.07f
                if (k > 0 && !card(src, sx - 1.2f, sy - 1.2f, k)) { r += light; g += light; b += light }
                if (shadow) { r *= s1; g *= s1; b *= s2 }
                rgb(255, r, g, b)
            }
        },
        clip = false,
    )

    fx(
        EffectType.FRIDGE_MAGNETS, "Magnetic letters", S,
        "Chunky plastic magnet shapes in bright colors covering the picture.",
        listOf(amount(def = 1f), size("Letter size", 0.4f), speed("Jiggles", 0, 6, 1), seed(),
            f("thick", "Letter thickness", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), f("tilt", "Crooked", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f"), f("mixed", "Toy colors", 0f, 1f, 0.14f, TrackHint.SATURATION), b("board", "Board behind", true)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val mixed = v5[0]; val thick = v5[1]; val board = v5[2] > 0.5f; val tilt = v5[3]
            val c = cell5(8f, 0.1f, 0.09f)
            style5 { src, x, y, _ ->
                val px = x + 0.5f - cx; val py = y + 0.5f - cy
                val ix = floor(px / c).toInt(); val iy = floor(py / c).toInt()
                val av = av5(src, cx + (ix + 0.5f) * c, cy + (iy + 0.5f) * c, c * 0.3f)
                if (A(av) < 60) return@style5 0
                var out = if (!board) 0 else rgb(A(av), rf(av) * 0.55f + 0.34f, gf(av) * 0.55f + 0.34f, bf(av) * 0.55f + 0.36f)
                val an = (hash(ix, iy, 1) - 0.5f) * 0.6f * tilt + 0.16f * sin(TAU * (sp * t + hash(ix, iy, 2)))
                val ca = cos(an); val sa = sin(an); val hs = c * 0.36f
                val dx = px - (ix + 0.5f) * c; val dy = py - (iy + 0.5f) * c
                val lu = (dx * ca + dy * sa) / hs; val lv = (-dx * sa + dy * ca) / hs
                val kind = (hash(ix, iy, 3) * 13f).toInt().coerceIn(0, 12)
                val th = 0.3f * thick
                val sh = cl((th - letter5(kind, lu - 0.16f, lv - 0.22f)) * hs * 0.5f + 0.5f)
                out = over5(out, 0.1f, 0.1f, 0.18f, sh * 0.4f)
                val d = letter5(kind, lu, lv)
                val cov = cl((th - d) * hs + 0.5f)
                if (cov > 0f) {
                    val pal = fromHsv(floor(hash(ix, iy, 4) * 6f) / 6f + 0.02f, 0.85f, 0.95f)
                    val pic = fromHsv(hsv(av, FloatArray(3))[0], cl(hsv(av, FloatArray(3))[1] * 1.6f), 0.05f + 1.1f * lum(av))
                    val bc = mix(pic, pal, mixed)
                    val k = 1.12f - 0.42f * (d / th) * (d / th)
                    val gl = if (letter5(kind, lu + 0.09f, lv + 0.11f) < th * 0.3f) 0.28f else 0f
                    out = over5(out, rf(bc) * k + gl, gf(bc) * k + gl, bf(bc) * k + gl, cov)
                }
                out
            }
        },
        clip = false,
    )

    fx(
        EffectType.STAMP_COLLAGE, "Stamp collage", S,
        "Overlapping little postage stamps tinted by the picture.",
        listOf(amount(def = 1f), size("Stamp size", 0.4f), speed("Settles", 0, 6, 1), seed(),
            f("tilt", "Crooked", 0f, 2.5f, 1f, TrackHint.NOISE, "×%.2f"), f("mark", "Postmarks", 0f, 1f, 0.35f), f("tint", "Ink tint", 0f, 1f, 0.16f, TrackHint.SATURATION)),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val tilt = v5[0]; val marks = v5[1]; val tint = v5[2]
            val c = cell5(10f, 0.16f, 0.13f)
            style5 { src, x, y, _ ->
                val px = x + 0.5f - cx; val py = y + 0.5f - cy
                val ix = floor(px / c).toInt(); val iy = floor(py / c).toInt()
                var best = -1f; var bu = 0f; var bv = 0f; var bx = 0; var by = 0; var shade = 0f
                for (j in -1..1) for (i in -1..1) {
                    val ax = ix + i; val ay = iy + j
                    val mx = (ax + 0.5f + (hash(ax, ay, 1) - 0.5f) * 0.3f) * c
                    val my = (ay + 0.5f + (hash(ax, ay, 2) - 0.5f) * 0.3f) * c
                    val an = (hash(ax, ay, 3) - 0.5f) * 0.6f * tilt + 0.06f * sin(TAU * (sp * t + hash(ax, ay, 4)))
                    val ca = cos(an); val sa = sin(an)
                    val dx = px - mx; val dy = py - my
                    val lu = (dx * ca + dy * sa) / c; val lv = (-dx * sa + dy * ca) / c
                    if (abs(lu) > 0.64f || abs(lv) > 0.74f) continue
                    if (A(av5(src, cx + mx, cy + my, c * 0.3f)) < 90) continue
                    val pr = hash(ax, ay, 5)
                    // perforation: round bites out of every edge
                    var inside = abs(lu) < 0.56f && abs(lv) < 0.66f
                    if (inside) {
                        val hu = (fr(lu / 0.16f) - 0.5f) * 0.16f; val hv = (fr(lv / 0.165f) - 0.5f) * 0.165f
                        val eu = 0.56f - abs(lu); val ev = 0.66f - abs(lv)
                        if (eu * eu + hv * hv < 0.0025f || ev * ev + hu * hu < 0.0025f) inside = false
                    }
                    if (inside) { if (pr > best) { best = pr; bu = lu; bv = lv; bx = ax; by = ay } }
                    else if (lu > -0.5f && lv > -0.6f && lu < 0.63f && lv < 0.73f) shade = max(shade, pr)
                }
                var out = 0
                if (best >= 0f) {
                    out = rgb(255, 0.96f, 0.94f, 0.88f)
                    if (abs(bu) < 0.43f && abs(bv) < 0.53f) {
                        val s = sample(src, x + 0.5f, y + 0.5f)
                        val a = A(s) / 255f
                        val paper = rgb(255, 0.97f, 0.93f, 0.82f)
                        val hue = floor(hash(bx, by, 6) * 5f) / 5f + 0.03f
                        val ink = fromHsv(hue, 0.8f, 0.45f)
                        out = if (bv > 0.36f && bu > 0.14f) mix(ink, out, 0.85f) else mix(mix(paper, withA(s, 255), a), ink, tint)
                    }
                    if (hash(bx, by, 7) < marks) {
                        val du = bu - 0.3f; val dv = bv + 0.38f
                        val r = sqrt(du * du + dv * dv)
                        if (abs(r - 0.24f) < 0.018f || abs(r - 0.17f) < 0.012f) out = mix(out, rgb(255, 0.12f, 0.1f, 0.14f), 0.7f)
                    }
                    if (shade > best) out = mix(out, rgb(255, 0f, 0f, 0f), 0.3f)
                } else if (shade > 0f) out = rgb(80, 0f, 0f, 0f)
                out
            }
        },
        clip = false,
    )

    fx(
        EffectType.RECORD_GROOVES, "Vinyl record grooves", S,
        "The picture pressed into spinning concentric grooves with a glossy wedge.",
        listOf(amount(def = 1f), size("Groove spacing", 0.3f), speed("Turns", -6, 6, 1),
            f("big", "Record size", 0.3f, 0.75f, 0.56f, TrackHint.WIDTH), f("middle", "Label size", 0f, 0.7f, 0.24f, TrackHint.WIDTH), f("groove", "Groove width", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("gloss", "Gloss", 0f, 3f, 1f, TrackHint.EXPOSURE, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v5 = d5(); val groove = v5[0]; val shine = v5[1]; val middle = v5[2]
            val rr = el5 * p("big"); val bx = bounds.centerX(); val by = bounds.centerY()
            val pitch = cell5(2.8f, 0.018f, 0.03f)
            val a = TAU * sp * t; val ca = cos(a); val sa = sin(a); val label = col("label")
            val wedge = -0.9f + 0.15f * sin(TAU * t)
            style5 { src, x, y, _ ->
                val dx = x + 0.5f - bx; val dy = y + 0.5f - by
                val d = sqrt(dx * dx + dy * dy)
                val cov = cl(rr - d + 0.5f)
                if (cov <= 0f) return@style5 0
                val lx = dx * ca + dy * sa; val ly = -dx * sa + dy * ca
                val s = sample(src, bx + lx, by + ly)
                val al = A(s) / 255f
                val l = lum(s) * al
                val g = fr(d / pitch)
                val wid = (0.25f + 0.65f * l) * groove
                val ridge = cl((wid * 0.5f - abs(g - 0.5f)) * pitch + 0.5f) * al
                var r = 0.05f + ridge * (rf(s) * 0.95f); var gg = 0.05f + ridge * (gf(s) * 0.95f); var b = 0.06f + ridge * (bf(s) * 0.95f)
                if (al < 0.5f) { val v = if (g < 0.4f) 0.07f else 0f; r += v; gg += v; b += v }
                val q = d / rr
                if (q < middle) {
                    val mark = if (ly < -rr * 0.06f && ly > -rr * 0.15f && abs(lx) < rr * 0.14f) 0.45f else 0f
                    r = rf(label) + mark; gg = gf(label) + mark; b = bf(label) + mark
                }
                if (q < 0.035f) { r = 0.85f; gg = 0.85f; b = 0.85f }
                var co = cos(atan2(dy, dx) - wedge); co *= co; co *= co; co *= co
                val gloss = co * (0.2f + 0.14f * cl(1f - abs(g - 0.3f) * 4f)) * shine
                r += gloss; gg += gloss; b += gloss
                if (q > 0.965f) { r += 0.14f; gg += 0.14f; b += 0.15f }
                rgb((cov * 255f).toInt(), r, gg, b)
            }
        },
        colors = listOf(col("label", "Label", 0xFFD8432F)), clip = false,
    )
}

/** Distance (letter units, letter box ±1) to the strokes of magnet shape [k]. */
private fun letter5(k: Int, x: Float, y: Float): Float {
    fun sg(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax; val vy = by - ay
        val h = (((x - ax) * vx + (y - ay) * vy) / (vx * vx + vy * vy)).coerceIn(0f, 1f)
        val dx = x - ax - vx * h; val dy = y - ay - vy * h
        return sqrt(dx * dx + dy * dy)
    }
    return when (k) {
        0 -> min(sg(-0.65f, 0.85f, 0f, -0.85f), min(sg(0f, -0.85f, 0.65f, 0.85f), sg(-0.35f, 0.3f, 0.35f, 0.3f)))
        1 -> min(min(sg(-0.45f, -0.85f, -0.45f, 0.85f), sg(-0.45f, -0.85f, 0.55f, -0.85f)), min(sg(-0.45f, 0f, 0.35f, 0f), sg(-0.45f, 0.85f, 0.55f, 0.85f)))
        2 -> min(sg(-0.55f, -0.85f, -0.55f, 0.85f), min(sg(0.55f, -0.85f, 0.55f, 0.85f), sg(-0.55f, 0f, 0.55f, 0f)))
        3 -> min(sg(-0.4f, -0.85f, -0.4f, 0.85f), sg(-0.4f, 0.85f, 0.55f, 0.85f))
        4 -> min(sg(-0.65f, -0.85f, 0.65f, -0.85f), sg(0f, -0.85f, 0f, 0.85f))
        5 -> min(sg(-0.6f, -0.85f, 0.6f, 0.85f), sg(0.6f, -0.85f, -0.6f, 0.85f))
        6 -> min(sg(-0.55f, -0.85f, 0.55f, -0.85f), min(sg(0.55f, -0.85f, -0.55f, 0.85f), sg(-0.55f, 0.85f, 0.55f, 0.85f)))
        7 -> min(sg(-0.55f, 0.85f, -0.55f, -0.85f), min(sg(-0.55f, -0.85f, 0.55f, 0.85f), sg(0.55f, 0.85f, 0.55f, -0.85f)))
        8 -> min(sg(-0.45f, -0.85f, -0.45f, 0.85f), min(sg(-0.45f, 0.15f, 0.55f, -0.85f), sg(-0.1f, -0.15f, 0.55f, 0.85f)))
        9 -> abs(sqrt(x * x + y * y) - 0.72f)
        10 -> min(sg(-0.65f, -0.85f, 0f, 0.85f), sg(0f, 0.85f, 0.65f, -0.85f))
        11 -> min(sg(-0.6f, -0.85f, 0f, 0f), min(sg(0.6f, -0.85f, 0f, 0f), sg(0f, 0f, 0f, 0.85f)))
        else -> if (x > abs(y) * 0.9f) min(sg(0.5f, -0.52f, 0.5f, -0.52f), sg(0.5f, 0.52f, 0.5f, 0.52f)) else abs(sqrt(x * x + y * y) - 0.72f)
    }
}

/** Painted scrolls with petal fans, spaced around the ellipse of the bounds. */
private fun Gx.rosemaling5(c: Canvas, p: Paint): Boolean {
    if (amt <= 0f) return false
    val count = i("count"); val unit = max(5f, el5 * (0.15f + 0.16f * p("size")))
    val a = cl(amt)
    val scroll = fade(col("scroll"), a); val petal = fade(col("petal"), a); val light = fade(col("light"), a)
    val dark = withA(mix(col("scroll"), 0xFF000000.toInt(), 0.55f), (255 * a).toInt())
    val path = Path()
    val rx = bounds.width() * p("out"); val ry = bounds.height() * p("out")
    val petals = i("petals"); val fan = p("fan"); val curl = p("curl"); val thick = p("thick")
    for (k in 0 until count) {
        val th = TAU * (k + 0.3f) / count
        val x = bounds.centerX() + rx * cos(th); val y = bounds.centerY() + ry * sin(th)
        val sway = if (sp == 0) 0f else sin(TAU * (sp * t + k.toFloat() / count))
        val s = unit * (if (k % 2 == 0) 1f else 0.78f)
        c.save()
        c.translate(x, y)
        // local −y points out of the shape
        c.rotate(Math.toDegrees(atan2(sin(th) / ry.coerceAtLeast(1f), cos(th) / rx.coerceAtLeast(1f)).toDouble()).toFloat() + 90f + sway * 7f)
        for (side in intArrayOf(-1, 1)) {
            // a C-scroll: a spiral that starts at the root and winds in, thick to thin
            val len = s * (if (side < 0) 1.05f else 0.75f)
            val turns = (3.9f + 0.6f * sway * side) * curl
            var lx = 0f; var ly = 0f
            var px = 0f; var py = 0f
            val steps = 22
            var dir = if (side < 0) PIF else 0f
            for (q in 0..steps) {
                val f = q.toFloat() / steps
                if (q > 0) {
                    dir += side * turns / steps * (0.35f + 1.3f * f)
                    val st = len * 1.9f / steps * (1f - 0.6f * f)
                    lx += cos(dir) * st; ly += sin(dir) * st
                    c.drawLine(px, py, lx, ly, stroke(p, dark, s * (0.22f * (1f - f) + 0.06f) * thick))
                    c.drawLine(px, py, lx, ly, stroke(p, scroll, s * (0.16f * (1f - f) + 0.025f) * thick))
                    if (q < 14) c.drawLine(px, py - s * 0.035f, lx, ly - s * 0.035f, stroke(p, light, s * 0.028f * (1f - f) * thick))
                }
                px = lx; py = ly
            }
            c.drawCircle(lx, ly, s * 0.085f, fill(p, petal))
        }
        // a fan of teardrop petals pointing out
        val half = (petals - 1) / 2f
        for (m in 0 until petals) {
            // from the outer petals to the middle one; the fan of 5 petals is ±2 steps wide
            val j = (if (m % 2 == 0) (m / 2) - half else half - (m / 2)) * (if (petals > 5) 2f / half else 1f)
            c.save()
            c.rotate(j * (25f + 4f * sway) * fan)
            val l = s * (0.95f - 0.13f * abs(j))
            val wd = s * 0.2f
            path.reset()
            path.moveTo(0f, 0f)
            path.cubicTo(-wd * 0.3f, -l * 0.4f, -wd * 1.4f, -l * 0.95f, 0f, -l)
            path.cubicTo(wd * 1.4f, -l * 0.95f, wd * 0.3f, -l * 0.4f, 0f, 0f)
            c.drawPath(path, fill(p, petal))
            c.drawPath(path, stroke(p, dark, max(0.6f, s * 0.025f)))
            c.drawLine(0f, -l * 0.45f, 0f, -l * 0.85f, stroke(p, light, s * 0.05f))
            c.restore()
        }
        c.drawCircle(0f, 0f, s * 0.19f, fill(p, light))
        c.drawCircle(0f, 0f, s * 0.1f, fill(p, dark))
        c.restore()
    }
    return true
}
