package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 8, set A: material looks. Each effect's per-frame values come from a b8... function, which
 * the GPU port (GpuBatch8.kt) reads too, so both sides always agree. Patterns are placed from the
 * element's middle and sized from it, so they stay put when the camera zooms out.
 */

/** [c] turned to the straight color ([r], [g], [b]) by the effect's strength, its alpha times [am]. */
private fun Gx.b8Fin(c: Int, r: Float, g: Float, b: Float, am: Float = 1f): Int =
    mix(c, rgb((A(c) * am + 0.5f).toInt(), r, g, b), amt)

private fun Gx.b8El() = max(8f, max(bounds.width(), bounds.height()))
private fun b8Mod(a: Int, n: Int) = Math.floorMod(a, n)

/** A recolor whose [look] gets the source color and the position from the element's middle. */
private inline fun Gx.b8Rec(turn: Float = 0f, crossinline look: (c: Int, px: Float, py: Float) -> Int): PixFn {
    val bx = bounds.centerX(); val by = bounds.centerY()
    val ca = cos(turn); val sa = sin(turn)
    return PixFn { c, x, y -> val dx = x + 0.5f - bx; val dy = y + 0.5f - by; look(c, dx * ca + dy * sa, dy * ca - dx * sa) }
}

private fun Gx.b8Rad(key: String) = Math.toRadians(p(key).toDouble()).toFloat()

// each effect's further values: the port has them in C
internal fun Gx.b8LinkX() = floatArrayOf(b8Rad("turn"), p("wire"), p("tint"))
internal fun Gx.b8MailX() = floatArrayOf(b8Rad("turn"), p("ring"), p("behind"))
internal fun Gx.b8CarbonX() = floatArrayOf(b8Rad("turn"), i("weave").toFloat(), p("tint"))
internal fun Gx.b8WaferX() = floatArrayOf(b8Rad("turn"), p("scribe"), i("parts").toFloat())
internal fun Gx.b8LedX() = floatArrayOf(b8Rad("turn"), p("led"), i("shape").toFloat(), i("wave").toFloat())
internal fun Gx.b8BagX() = floatArrayOf(b8Rad("turn"), p("crinkle"), p("folds"))
internal fun Gx.b8TissueX() = floatArrayOf(p("crumple"), 0.52f + (0.5f - p("cover")) * 0.4f)
internal fun Gx.b8FoilX() = floatArrayOf(b8Rad("turn"), p("crease"), i("fold").toFloat())
internal fun Gx.b8WallX() = floatArrayOf(i("pattern").toFloat(), p("motif"), p("loose"))
internal fun Gx.b8TagX() = floatArrayOf(p("can"), i("tags").toFloat(), p("drip"), p("swing"))
internal fun Gx.b8ChalkX() = floatArrayOf(b8Rad("turn"), p("fill"), p("slab"), p("gray"))

// ---- per-frame values ------------------------------------------------------------------------------

/** Cell, element size, sp * t (wrapped), extra, extra. */
internal fun Gx.b8V(lo: Float, span: Float, floorPx: Float, ex: Float = 0f, ey: Float = 0f): FloatArray =
    floatArrayOf(cell1(lo, span, floorPx), b8El(), fr(sp * t), ex, ey, amt, ref1)

// ---- neon acrylic and embossed seal (passes) --------------------------------------------------------

/** Glow radius, flicker, sweep phase, strength, element size. */
internal fun Gx.b8NeonV(): FloatArray = floatArrayOf(
    max(3f, (0.035f + 0.11f * p("size")) * ref1), 0.82f + 0.18f * sin(TAU * sp * t), fr(sp * t), amt, b8El(), p("halo"), p("body"),
)

/** Light direction x, y, relief radius, strength, ring radius, ring width. */
internal fun Gx.b8SealV(): FloatArray {
    val a = Math.toRadians((p("light") + 45f * sin(TAU * sp * t)).toDouble())
    val r = max(2f, (0.012f + 0.03f * p("size")) * b8El())
    val ring = min(bounds.width(), bounds.height()) * (if (m.type == EffectType.EMBOSSED_SEAL) p("ring") else 0.39f)
    return floatArrayOf(cos(a).toFloat(), sin(a).toFloat(), r, amt, ring, max(1.5f, b8El() * 0.022f))
}

internal val B8_DIRS = floatArrayOf(1f, 0f, 0.707f, 0.707f, 0f, 1f, -0.707f, 0.707f, -1f, 0f, -0.707f, -0.707f, 0f, -1f, 0.707f, -0.707f)

/** Average alpha (0..1) on a circle of radius [r] around a point. */
private fun Gx.b8Ring(src: IntArray, x: Float, y: Float, r: Float): Float {
    var s = 0f
    for (i in 0 until 8) s += A(sample(src, x + B8_DIRS[i * 2] * r, y + B8_DIRS[i * 2 + 1] * r))
    return s / (8f * 255f)
}

internal fun GenReg.batch8AFx() {
    val M = EffectGroup.MATERIAL
    fun params(speedLabel: String, sp: Int = 1, sizeDef: Float = 0.4f) =
        listOf(amount(def = 1f), size("Size", sizeDef), speed(speedLabel, -4, 4, sp), seed())

    fx(
        EffectType.CHAIN_LINK_WEAVE, "Chain link weave", M,
        "Diamond wire mesh with highlights on each link (Glints: how often a shine sweeps over it).",
        params("Glints / loop") + f("open", "See through", 0f, 1f, 0.45f, TrackHint.PLAIN) + f("wire", "Wire thickness", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f") + f("tint", "Wire color", 0f, 1f, 0f) + turnSpec(),
        recolor {
            val v = b8V(0.09f, 0.14f, 8f, p("open"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val open = v[3]
            val xv = b8LinkX(); val tint = xv[2]; val wc = col("color"); val wr = max(1.2f, s * 0.11f * xv[1])
            b8Rec(xv[0]) { c, px, py ->
                val a = (px + py) / s * 0.7071f; val b = (px - py) / s * 0.7071f
                val ka = a + 0.07f * sin(TAU * b); val kb = b + 0.07f * sin(TAU * a)
                val da = (fr(ka + 0.5f) - 0.5f) * s; val db = (fr(kb + 0.5f) - 0.5f) * s
                val onA = abs(da) < wr; val onB = abs(db) < wr
                if (onA || onB) {
                    val first = b8Mod((floor(a + 0.5f) + floor(b + 0.5f)).toInt(), 2) == 0
                    val d = if (onA && (!onB || first)) da else db
                    val q = d / wr
                    val hr = sqrt(max(0f, 1f - q * q))
                    val hl = max(0f, 1f - abs(q + 0.35f) * 2.2f)
                    val band = max(0f, 1f - abs(fr((px + py) / (el * 1.2f) - ph) - 0.5f) * 7f)
                    val k = 0.25f + 0.65f * hr
                    val add = hl * 0.35f + band * hr * 0.55f
                    b8Fin(c, lerp(0.74f, rf(wc), tint) * k + add, lerp(0.78f, gf(wc), tint) * k + add, lerp(0.84f, bf(wc), tint) * k + add)
                } else {
                    val sh = if (min(abs(da), abs(db)) < wr * 2.2f) 0.6f else 1f
                    val k = (1f - 0.55f * open) * sh
                    b8Fin(c, rf(c) * k, gf(c) * k, bf(c) * k, 1f - 0.5f * open * open)
                }
            }
        },
        colors = listOf(col("color", "Wire", 0xFFE0A63A)),
    )

    fx(
        EffectType.CHAINMAIL, "Chainmail", M,
        "Small interlocked metal rings (Glints: how often a shine sweeps over them).",
        params("Glints / loop", sizeDef = 0.55f) + f("tint", "Color of the picture", 0f, 1f, 0.45f, TrackHint.SATURATION) + f("ring", "Ring thickness", 0.5f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f") + f("behind", "Picture behind", 0f, 2.9f, 1f, format = "×%.2f") + turnSpec(),
        recolor {
            val v = b8V(0.085f, 0.13f, 7f, p("tint"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val tint = v[3]
            val rh = s * 0.46f; val rr = s * 0.46f; val xv = b8MailX(); val back = xv[2]; val th = max(1.3f, s * 0.14f * xv[1])
            b8Rec(xv[0]) { c, px, py ->
                var found = false; var dxh = 0f; var dyh = 0f; var qh = 0f
                val j0 = floor(py / rh).toInt()
                for (j in j0 - 1..j0 + 2) {
                    // rows lean alternately left and right, as in a 4-in-1 weave
                    val odd = b8Mod(j, 2) == 1
                    val off = if (odd) 0.5f * s else 0f
                    val lean = if (odd) 0.5f else -0.5f
                    val dy = py - j * rh
                    val col = floor((px - off) / s + 0.5f)
                    for (m in -1..1) {
                        val dx = px - ((col + m) * s + off)
                        val eu = dx * 0.866f + dy * lean; val ev = dy * 0.866f - dx * lean
                        val q = (sqrt(eu * eu + ev * ev * 1.9f) - rr) / (th * 0.5f)
                        // linked: the upper ring lies over at the left crossing, the lower one at the right
                        if (abs(q) < 1f && (!found || dx + dxh > 0f)) { found = true; dxh = dx; dyh = dy; qh = q }
                    }
                }
                val band = max(0f, 1f - abs(fr((px + py) / (el * 1.3f) - ph) - 0.5f) * 5f)
                if (found) {
                    val len = max(1e-3f, sqrt(dxh * dxh + dyh * dyh))
                    val lit = 0.5f - 0.5f * (dxh + dyh) / (len * 1.4142f)
                    val hr = sqrt(max(0f, 1f - qh * qh))
                    val k = 0.5f + 0.6f * lit * hr + 0.2f * hr
                    val add = lit * lit * lit * lit * hr * 0.45f + band * hr * 0.45f
                    b8Fin(c, lerp(0.62f, rf(c), tint) * k + add, lerp(0.64f, gf(c), tint) * k + add, lerp(0.7f, bf(c), tint) * k + add)
                } else {
                    b8Fin(c, rf(c) * 0.34f * back, gf(c) * 0.34f * back, bf(c) * 0.37f * back)
                }
            }
        },
    )

    fx(
        EffectType.CARBON_FIBER, "Carbon fiber", M,
        "Black woven twill with a shifting glossy sheen (Sheen: how often the gloss sweeps across).",
        params("Sheen / loop") + f("show", "Show picture", 0f, 1f, 0.5f, TrackHint.PLAIN) + ch("weave", "Weave", 0, "Twill", "Plain") + f("tint", "Fiber color", 0f, 1f, 0f) + turnSpec(),
        recolor {
            val v = b8V(0.045f, 0.09f, 4f, p("show"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val show = v[3]; val xv = b8CarbonX(); val plain = xv[1] > 0.5f; val fc = col("color"); val fr1 = lerp(1f, rf(fc) * 2.4f, xv[2]); val fg = lerp(1f, gf(fc) * 2.4f, xv[2]); val fb = lerp(1f, bf(fc) * 2.4f, xv[2])
            b8Rec(xv[0]) { c, px, py ->
                val gx = px / s; val gy = py / s
                val i = floor(gx).toInt(); val j = floor(gy).toInt()
                val k = b8Mod(i + j, 4)
                val hz = if (plain) k % 2 == 0 else k < 2
                val cross = if (hz) gy - j else gx - i
                val along = if (plain) (if (hz) gx - i else gy - j) else ((k % 2) + (if (hz) gx - i else gy - j)) * 0.5f
                val sheen = sin(PIF * cross) * (0.45f + 0.55f * sin(PIF * along)) * (0.88f + 0.12f * sin(cross * 22f))
                val g = max(0f, 1f - abs(fr((px * 0.8f + py) / (el * 1.5f) - ph) - 0.5f) * 2.6f)
                val tone = 0.03f + sheen * (if (hz) 0.24f else 0.11f) + g * g * sheen * (if (hz) 0.6f else 0.32f)
                val m = 1f + show * (lum(c) * 2.2f - 0.8f)
                b8Fin(c, tone * m * fr1 + rf(c) * show * 0.16f, tone * m * fg + gf(c) * show * 0.16f, tone * 1.08f * m * fb + bf(c) * show * 0.16f)
            }
        },
        colors = listOf(col("color", "Fiber", 0xFF2C6BFF)),
    )

    fx(
        EffectType.SILICON_WAFER, "Circuit silicon", M,
        "Rainbow-reflective chip surface with tiny geometry (Colors: how often the rainbow runs across).",
        params("Colors / loop") + f("rainbow", "Rainbow", 0f, 1f, 0.65f, TrackHint.HUE) + n("parts", "Parts per chip", 2, 10, 5, TrackHint.PLAIN) + f("scribe", "Cut width", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f") + turnSpec(),
        recolor {
            val v = b8V(0.14f, 0.24f, 12f, p("rainbow"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val rain = v[3]
            val xv = b8WaferX(); val np = xv[2]; val ni = np.toInt(); val scribe = if (xv[1] <= 0f) 0f else max(0.8f, s * 0.045f * xv[1])
            b8Rec(xv[0]) { c, px, py ->
                val gx = px / s; val gy = py / s
                val i = floor(gx).toInt(); val j = floor(gy).toInt()
                val lx = gx - i; val ly = gy - j
                if (min(min(lx, 1f - lx), min(ly, 1f - ly)) * s < scribe) {
                    b8Fin(c, 0.05f, 0.06f, 0.09f)
                } else {
                    val si = floor(lx * np).toInt(); val sj = floor(ly * np).toInt()
                    val hv = hash(i * ni + si, j * ni + sj, 3)
                    var geom = if (hv < 0.3f) 0.62f else if (hv < 0.68f) 1f else 1.3f
                    if (hv > 0.68f && fr(ly * (np * 4f)) < 0.45f) geom *= 0.65f
                    if (min(fr(lx * np), fr(ly * np)) < 0.12f) geom *= 0.72f
                    val l = lum(c)
                    val hue = fr((px * 0.5f + py) / (el * 1.1f) + hash(i, j, 9) * 0.14f + l * 0.35f - ph)
                    val rb = fromHsv(hue, 0.7f, 1f)
                    val br = geom * (0.4f + 0.75f * l)
                    b8Fin(c, lerp(0.34f, rf(rb), rain) * br, lerp(0.37f, gf(rb), rain) * br, lerp(0.44f, bf(rb), rain) * br)
                }
            }
        },
    )

    fx(
        EffectType.NEON_ACRYLIC, "Neon acrylic sign", M,
        "Edge-lit transparent plastic with a glowing outline (Flicker: pulses per loop).",
        listOf(amount(def = 1f), size("Glow width", 0.4f), f("halo", "Glow outside", 0f, 1.3f, 1f, format = "×%.2f"), f("body", "Plate opacity", 0f, 1f, 0.5f), speed("Flicker", 0, 6, 2)),
        pass {
            val v = b8NeonV()
            val r = v[0]; val fl = v[1]; val ph = v[2]; val k = v[3]; val el = v[4]
            val tc = col("color"); val hal = v[5]; val solid = v[6]; val cc = col("core"); val c1 = rf(cc); val c2 = gf(cc); val c3 = bf(cc)
            val tr = rf(tc); val tg = gf(tc); val tb = bf(tc)
            val bx = bounds.centerX(); val by = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    val qx = x + 0.5f; val qy = y + 0.5f
                    val a = A(s) / 255f
                    val far = b8Ring(src, qx, qy, r)
                    if (a <= 0f && far <= 0f) continue
                    val near = b8Ring(src, qx, qy, r * 0.4f)
                    val halo = cl(max(far, near) * 1.7f) * 0.75f * fl * hal
                    var cr = tr; var cg = tg; var cb = tb; var ca = halo
                    if (a > 0f) {
                        val edge = cl((1f - far) * 2.1f) * fl
                        val core = cl((1f - near) * 2.4f)
                        val body = 0.2f + 0.85f * lum(s)
                        val sheen = max(0f, 1f - abs(fr((qx - bx + qy - by) / (el * 1.4f) - ph) - 0.5f) * 8f) * 0.3f
                        var ir = lerp(tr * body + sheen, tr, edge); var ig = lerp(tg * body + sheen, tg, edge); var ib = lerp(tb * body + sheen, tb, edge)
                        ir = lerp(ir, c1, core * 0.85f); ig = lerp(ig, c2, core * 0.85f); ib = lerp(ib, c3, core * 0.85f)
                        val ia = max(solid + sheen, edge)
                        cr = lerp(cr, ir, a); cg = lerp(cg, ig, a); cb = lerp(cb, ib, a); ca = lerp(ca, ia, a)
                    }
                    dst[y * w + x] = mix(s, rgb((ca * 255f + 0.5f).toInt(), cr, cg, cb), k)
                }
            }
        },
        colors = listOf(col("color", "Glow", 0xFF22E8FF), col("core", "Tube", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.LED_STRIP_WRAP, "LED strip wrap", M,
        "Rows of tiny lit LEDs on a dark base (Chase: how often the light wave runs).",
        params("Chase / loop", 2) + f("glow", "Glow", 0f, 1f, 0.6f, TrackHint.PLAIN) + f("led", "LED size", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f") + ch("shape", "LED shape", 0, "Square", "Round") + ch("wave", "Light runs", 0, "Diagonally", "Along the rows", "Across the rows", "All at once") + turnSpec(),
        recolor {
            val v = b8V(0.065f, 0.1f, 5f, p("glow"))
            val s = v[0]; val ph = v[2]; val glow = v[3]; val xv = b8LedX(); val half = 0.27f * xv[1]; val spot = 0.22f * xv[1]; val round = xv[2] > 0.5f; val run = xv[3].toInt()
            b8Rec(xv[0]) { c, px, py ->
                val gx = px / s; val gy = py / s
                val i = floor(gx).toInt(); val j = floor(gy).toInt()
                val lx = gx - i - 0.5f; val ly = gy - j - 0.5f
                if (abs(ly) > 0.41f) b8Fin(c, 0.015f, 0.015f, 0.02f) else {
                    val at0 = when (run) { 1 -> i * 0.12f; 2 -> j * 0.2f; 3 -> 0f; else -> i * 0.09f + j * 0.21f }; val wave = 0.55f + 0.45f * sin(TAU * (at0 - ph))
                    val sc = sat(c, 1.8f)
                    val lr = cl(rf(sc) * 1.2f + 0.08f) * wave; val lg = cl(gf(sc) * 1.2f + 0.08f) * wave; val lb = cl(bf(sc) * 1.2f + 0.12f) * wave
                    val d = sqrt(lx * lx + ly * ly)
                    if (if (round) d < half * 1.1f else abs(lx) < half && abs(ly) < half) {
                        val hot = max(0f, 1f - d / spot) * 0.6f * wave
                        b8Fin(c, lr + hot, lg + hot, lb + hot)
                    } else {
                        val q = max(0f, 1f - d / 0.6f)
                        val gl = q * glow * 1.4f
                        b8Fin(c, 0.075f + lr * gl, 0.08f + lg * gl, 0.095f + lb * gl)
                    }
                }
            }
        },
    )

    fx(
        EffectType.PAPER_BAG, "Paper bag", M,
        "Crinkled kraft paper with soft folds (Rustle: how often the creases catch the light).",
        params("Rustle / loop") + f("print", "Print strength", 0f, 1f, 0.8f, TrackHint.PLAIN) + f("crinkle", "Crinkles", 0f, 2.5f, 1f, format = "×%.2f") + f("folds", "Big folds", 0f, 2.5f, 1f, format = "×%.2f") + turnSpec(),
        recolor {
            val v = b8V(0.13f, 0.24f, 8f, p("print"))
            val s = v[0]; val el = v[1]; val ph = v[2]; val prt = v[3]
            val kc = col("color"); val kr = rf(kc); val kg = gf(kc); val kb = bf(kc)
            val gr = max(1.5f, v[6] * 0.012f); val xv = b8BagX(); val cri = xv[1]; val fold = xv[2]
            b8Rec(xv[0]) { c, px, py ->
                val wx = px + (noise(px / s, py / s, 3) - 0.5f) * s * 0.5f
                val wy = py + (noise(px / s, py / s, 4) - 0.5f) * s * 0.5f
                val vv = vor(wx, wy, s, 1)
                val edge = vv[1]; val id = vv[2]
                var sh = (id - 0.5f) * 0.3f * (1f + 0.45f * sin(TAU * (ph + id))) * cri
                sh += (if (edge < 0.05f) -0.1f else if (edge < 0.13f) 0.09f else 0f) * cri
                val d1 = py - px * 0.28f - el * 0.13f
                val d2 = px + py * 0.2f + el * 0.17f
                sh += (if (d1 > 0f) 0.16f else -0.16f) * exp(-abs(d1) / (el * 0.05f)) * fold
                sh += (if (d2 > 0f) -0.13f else 0.13f) * exp(-abs(d2) / (el * 0.045f)) * fold
                sh += (noise(px / gr, py / gr, 7) - 0.5f) * 0.16f
                val pr = lerp(1f, 0.22f + 0.95f * lum(c), prt)
                val m = pr * (1f + sh)
                b8Fin(c, lerp(kr, rf(c), 0.12f * prt) * m, lerp(kg, gf(c), 0.12f * prt) * m, lerp(kb, bf(c), 0.12f * prt) * m)
            }
        },
        colors = listOf(col("color", "Paper", 0xFFD1A26A)),
    )

    fx(
        EffectType.TISSUE_PAPER, "Tissue paper", M,
        "Thin translucent layers with crumpled lines (Flutter: how often the layers drift).",
        params("Flutter / loop") + f("thin", "Thinness", 0f, 1f, 0.5f, TrackHint.PLAIN) + f("cover", "Layer coverage", 0f, 1f, 0.5f) + f("crumple", "Crumple lines", 0f, 3f, 1f, format = "×%.2f"),
        recolor {
            val v = b8V(0.18f, 0.3f, 10f, p("thin"))
            val s = v[0]; val ph = v[2]; val thin = v[3]
            val tc = col("color"); val tr = rf(tc); val tg = gf(tc); val tb = bf(tc); val mc = col("color2"); val mr = rf(mc); val mg = gf(mc); val mb = bf(mc); val xv = b8TissueX(); val cru = xv[0]; val th = xv[1]
            val drift = FloatArray(3) { 0.22f * sin(TAU * (ph + it / 3f)) }
            b8Rec { c, px, py ->
                var r = lerp(rf(c), 1f, 0.3f); var g = lerp(gf(c), 1f, 0.3f); var b = lerp(bf(c), 1f, 0.3f)
                var layers = 0
                for (k in 0..2) {
                    val n = noise(px / s + k * 3.7f + drift[k], py / s + k * 1.3f, 11 + k)
                    if (n > th) {
                        layers++
                        val white = k == 1
                        r = lerp(r, if (white) mr else tr, 0.24f); g = lerp(g, if (white) mg else tg, 0.24f); b = lerp(b, if (white) mb else tb, 0.24f)
                    }
                    if (abs(n - th) < 0.012f) { r += 0.14f; g += 0.14f; b += 0.14f }
                }
                val q = s * 0.55f
                val n1 = noise(px / q + drift[0], py / q, 21); val n2 = noise(px / q, py / q + drift[1], 33)
                if (abs(n1 - 0.5f) < 0.03f) { r += 0.22f * cru; g += 0.22f * cru; b += 0.22f * cru }
                if (abs(n2 - 0.5f) < 0.025f) { r -= 0.13f * cru; g -= 0.13f * cru; b -= 0.13f * cru }
                b8Fin(c, r, g, b, 1f - thin * (0.62f - 0.18f * layers))
            }
        },
        colors = listOf(col("color", "Tissue", 0xFFFF9CC4), col("color2", "Middle layer", 0xFFFFFFFF)),
    )

    fx(
        EffectType.ORIGAMI_FOIL, "Origami foil", M,
        "Folded shiny paper with sharp creases (Turns: how often the light goes around).",
        params("Light turns") + f("shine", "Shine", 0f, 1f, 0.6f, TrackHint.PLAIN) + ch("fold", "Folds", 0, "Crossed squares", "Triangles", "Pleats") + f("crease", "Crease width", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f") + turnSpec(),
        recolor {
            val v = b8V(0.17f, 0.3f, 10f, p("shine"))
            val s = v[0]; val ph = v[2]; val shine = v[3]
            val xv = b8FoilX(); val fold = xv[2].toInt(); val cw = max(0.8f, s * 0.035f * xv[1])
            val light = TAU * ph + 0.8f
            b8Rec(xv[0]) { c, px, py ->
                val gx = px / s; val gy = py / s
                val i = floor(gx).toInt(); val j = if (fold == 2) 0 else floor(gy).toInt()
                val lx = gx - i; val ly = gy - j
                val tri = if (fold == 1) (if (lx > ly) 0 else 2) else if (fold == 2) (if (lx < 0.5f) 2 else 0) else if (abs(lx - 0.5f) > abs(ly - 0.5f)) (if (lx < 0.5f) 2 else 0) else (if (ly < 0.5f) 3 else 1)
                val ang = tri * TAU / 4f + (hash(i * 4 + tri, j, 5) - 0.5f) * 1.4f
                val b = 0.5f + 0.5f * cos(ang - light)
                val sc = sat(c, 1.25f)
                val spec = b.pow(8f) * 0.65f * shine
                val wr = (noise(px / (s * 0.3f), py / (s * 0.3f), 8) - 0.5f) * 0.14f
                val k = lerp(0.75f, 0.3f + 1.05f * b, 0.4f + 0.6f * shine) + wr
                var r = rf(sc) * k + spec + 0.08f * b; var g = gf(sc) * k + spec + 0.08f * b; var bl = bf(sc) * k + spec + 0.1f * b
                val dg = when (fold) { 1 -> abs(lx - ly) * 0.7071f * s; 2 -> abs(lx - 0.5f) * s; else -> min(abs(lx - ly), abs(lx + ly - 1f)) * 0.7071f * s }
                val eg = (if (fold == 2) min(lx, 1f - lx) else min(min(lx, 1f - lx), min(ly, 1f - ly))) * s
                val cr = if (min(dg, eg) < cw) 0.32f else if (min(dg, eg) < cw * 2f) -0.14f else 0f
                r += cr; g += cr; bl += cr
                b8Fin(c, r, g, bl)
            }
        },
    )

    fx(
        EffectType.WALLPAPER_PEEL, "Wallpaper peeling", M,
        "Faded printed paper curling from the walls (Curl: how often the loose ends move).",
        params("Curl / loop") + f("peel", "Peeled", 0f, 1f, 0.4f, TrackHint.PLAIN) + f("loose", "Loose strips", 0f, 1f, 0.75f) + ch("pattern", "Print", 0, "Flowers", "Stripes", "Dots", "Plain") + f("motif", "Print size", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
        recolor {
            val v = b8V(0.24f, 0.22f, 10f, p("peel"))
            val cw = v[0]; val el = v[1]; val ph = v[2]; val peel = v[3]
            val xv = b8WallX(); val print = xv[0].toInt(); val loose = xv[2]; val mo = max(6f, cw * 0.42f * xv[1])
            val pc = col("color"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            val top = bounds.top - bounds.centerY(); val tall = bounds.height()
            b8Rec { c, px, py ->
                val k = floor(px / cw + 0.5f).toInt()
                val lx = px / cw + 0.5f - k
                var depth = -el
                if (hash(k, 1) < loose) {
                    depth = tall * peel * (0.2f + 0.75f * hash(k, 2)) * (1f + 0.13f * sin(TAU * (ph + hash(k, 3))))
                    depth += (noise(lx * 6f, k.toFloat(), 4) - 0.5f) * cw * 0.3f
                }
                val below = py - (top + depth)
                val flap = min(depth * 0.45f, cw * 0.6f)
                val inset = abs(lx - 0.5f)
                if (depth > 0f && below < 0f) {
                    val n = 0.86f + 0.28f * noise(px / max(2f, cw * 0.08f), py / max(2f, cw * 0.08f), 5)
                    val sh = if (below > -cw * 0.14f) 0.72f else 1f
                    b8Fin(c, 0.62f * n * sh, 0.56f * n * sh, 0.48f * n * sh)
                } else if (depth > 0f && below < flap && inset < 0.5f - 0.18f * (below / max(1f, flap))) {
                    val q = below / max(1f, flap)
                    val sh = 0.5f + 0.55f * sin(PIF * (0.15f + 0.8f * q))
                    b8Fin(c, 0.96f * sh, 0.92f * sh, 0.82f * sh)
                } else {
                    val l = lum(c)
                    var r = lerp(lerp(l, rf(c), 0.6f), pr, 0.42f); var g = lerp(lerp(l, gf(c), 0.6f), pg, 0.42f); var b = lerp(lerp(l, bf(c), 0.6f), pb, 0.42f)
                    if (print < 2 && fr(px / mo) < 0.28f) { r *= 0.74f; g *= 0.8f; b *= 0.74f }
                    val row = floor(py / mo).toInt()
                    val fx0 = (fr(px / mo + 0.5f * b8Mod(row, 2)) - 0.5f) * mo
                    val fy0 = (fr(py / mo) - 0.5f) * mo
                    val d = sqrt(fx0 * fx0 + fy0 * fy0)
                    val petal = mo * 0.3f * (1f + 0.4f * cos(5f * kotlin.math.atan2(fy0, fx0)))
                    if (print != 0) {
                        if (print == 2 && d < mo * 0.2f) { r = lerp(r, 0.6f, 0.85f); g = lerp(g, 0.2f, 0.85f); b = lerp(b, 0.26f, 0.85f) }
                    } else if (d < mo * 0.09f) { r = lerp(r, 0.85f, 0.7f); g = lerp(g, 0.68f, 0.7f); b = lerp(b, 0.3f, 0.7f) }
                    else if (d < petal) { r = lerp(r, 0.6f, 0.85f); g = lerp(g, 0.2f, 0.85f); b = lerp(b, 0.26f, 0.85f) }
                    var sh = 1f
                    if (depth > 0f && below < flap + cw * 0.22f) sh = 0.66f
                    if (min(lx, 1f - lx) * cw < max(0.7f, cw * 0.02f)) sh *= 0.75f
                    b8Fin(c, r * sh, g * sh, b * sh)
                }
            }
        },
        colors = listOf(col("color", "Paper", 0xFFD9D2A8)),
    )

    fx(
        EffectType.GRAFFITI_WALL, "Graffiti wall", M,
        "Rough concrete with layered spray tags (Drips: how often the paint runs).",
        params("Drips / loop") + f("paint", "Paint", 0f, 1f, 0.55f, TrackHint.SATURATION) + n("tags", "Tags", 0, 3, 3, TrackHint.PLAIN) + f("can", "Line width", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f") + f("drip", "Drip length", 0f, 2.5f, 1f, format = "×%.2f") + f("swing", "Tag height", 0f, 2.5f, 1f, format = "×%.2f"),
        recolor {
            val v = b8V(0.02f, 0.03f, 2f, p("paint"))
            val gr = v[0]; val el = v[1]; val ph = v[2]; val paint = v[3]
            val cols = intArrayOf(col("color"), col("color2"), col("color3"))
            val bw = bounds.width(); val bh = bounds.height()
            val xv = b8TagX(); val tags = xv[1].toInt() // per tag: middle x, y, half length, height, phase, drip place, drip length
            val tg = Array(3) { k ->
                floatArrayOf(
                    (hash(k, 1) - 0.5f) * bw * 0.3f, (k - 1) * bh * 0.24f + (hash(k, 2) - 0.5f) * bh * 0.1f, bw * (0.3f + 0.14f * hash(k, 3)),
                    bh * (0.06f + 0.05f * hash(k, 4)) * xv[3], hash(k, 5) * TAU, hash(k, 6) * 1.4f - 0.7f, el * (0.16f + 0.14f * sin(TAU * (ph + k / 3f))) * xv[2],
                )
            }
            val wd = max(1f, el * 0.017f * xv[0])
            b8Rec { c, px, py ->
                val n = noise(px / gr, py / gr, 1)
                var gray = 0.56f + (n - 0.5f) * 0.3f + (noise(px / (gr * 9f), py / (gr * 9f), 2) - 0.5f) * 0.24f
                if (noise(px / (gr * 2f), py / (gr * 2f), 3) > 0.76f) gray -= 0.18f
                val sc = sat(c, 1.7f)
                val cover = paint * cl(noise(px / (el * 0.16f), py / (el * 0.16f), 4) * 2.8f - 0.95f + (n - 0.5f) * 0.8f)
                var r = lerp(gray, rf(sc), cover); var g = lerp(gray, gf(sc), cover); var b = lerp(gray * 1.02f, bf(sc), cover)
                for (k in 0 until tags) {
                    val a = tg[k]
                    val dx = px - a[0]
                    val q = dx / a[2]
                    var d = 1e6f
                    if (abs(q) < 1.15f) {
                        val qc = q.coerceIn(-1f, 1f)
                        val cy0 = a[1] + a[3] * sin(qc * 7f + a[4]) + a[3] * 0.6f * sin(qc * 13f + a[4] * 2f) - qc * a[3] * 0.5f
                        val slope = a[3] / a[2] * (7f * cos(qc * 7f + a[4]) + 7.8f * cos(qc * 13f + a[4] * 2f) - 0.5f)
                        val ex = dx - qc * a[2]
                        val ey = (py - cy0) / sqrt(1f + slope * slope)
                        d = sqrt(ex * ex + ey * ey)
                    }
                    val qd = a[5]
                    val drx = dx - qd * a[2]
                    if (abs(drx) < wd * 1.2f) {
                        val start = a[1] + a[3] * sin(qd * 7f + a[4]) + a[3] * 0.6f * sin(qd * 13f + a[4] * 2f) - qd * a[3] * 0.5f
                        val along = py - start
                        if (along > 0f && along < a[6]) d = min(d, abs(drx) * 1.9f)
                        val tip = sqrt(drx * drx + (along - a[6]) * (along - a[6]))
                        d = min(d, tip * 1.1f)
                    }
                    val cc = cols[k]
                    if (d < wd) { r = rf(cc); g = gf(cc); b = bf(cc) }
                    else if (d < wd * 1.7f) { r = 0.06f; g = 0.05f; b = 0.08f }
                    else if (d < wd * 3.6f && noise(px / max(1f, gr * 0.6f), py / max(1f, gr * 0.6f), 5 + k) > 0.45f + 0.13f * d / wd) { r = lerp(r, rf(cc), 0.8f); g = lerp(g, gf(cc), 0.8f); b = lerp(b, bf(cc), 0.8f) }
                }
                b8Fin(c, r, g, b)
            }
        },
        colors = listOf(col("color", "Tag 1", 0xFFFF2E93), col("color2", "Tag 2", 0xFF18E0D8), col("color3", "Tag 3", 0xFFFFD91E)),
    )

    fx(
        EffectType.CHALK_PAVEMENT, "Chalk pavement", M,
        "Bright chalk lines on gray concrete (Boil: how often the strokes are redrawn).",
        params("Boil / loop", 2, 0.6f) + f("bright", "Chalk", 0f, 1f, 0.8f, TrackHint.PLAIN) + f("fill", "Stroke width", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f") + ang("turn", "Stroke angle", 0f) + f("gray", "Pavement tone", 0f, 1f, 0.43f) + f("slab", "Slab size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"),
        recolor {
            val v = b8V(0.05f, 0.09f, 4f, p("bright"))
            val s = v[0]; val el = v[1]; val bright = v[3]
            val boil = floor(v[2] * 4f).toInt()
            val gr = max(1.5f, v[6] * 0.014f)
            val xv = b8ChalkX(); val turn = xv[0]; val fill = xv[1]; val tone = xv[3]; val joint = max(10f, el * 0.55f * xv[2])
            b8Rec { c, px, py ->
                val grain = noise(px / gr, py / gr, 1)
                var gray = tone + (grain - 0.5f) * 0.22f + (noise(px / (gr * 8f), py / (gr * 8f), 2) - 0.5f) * 0.14f
                val jx = abs(fr(px / joint) - 0.5f) * joint; val jy = abs(fr(py / joint) - 0.5f) * joint
                if (min(jx, jy) < max(0.8f, joint * 0.014f)) gray -= 0.2f
                val l = lum(c)
                val ang = (if (l < 0.35f) 0.785f else if (l < 0.62f) -0.785f else 0.25f) + turn
                val wob = (noise(px / s + boil * 7.3f, py / s, 3) - 0.5f) * 0.55f
                val q = fr((px * cos(ang) + py * sin(ang)) / s + wob + boil * 0.23f)
                val on = abs(q - 0.5f) < (0.13f + 0.1f * l) * fill && noise(px / gr + boil * 5.1f, py / gr, 4) > 0.34f
                val sc = sat(c, 1.6f)
                var r = gray + rf(c) * 0.12f; var g = gray + gf(c) * 0.12f; var b = gray + bf(c) * 0.13f
                if (on) {
                    val k = bright
                    r = lerp(r, rf(sc) * 0.72f + 0.36f, k); g = lerp(g, gf(sc) * 0.72f + 0.36f, k); b = lerp(b, bf(sc) * 0.72f + 0.36f, k)
                }
                b8Fin(c, r, g, b)
            }
        },
    )

    fx(
        EffectType.EMBOSSED_SEAL, "Embossed seal", M,
        "Paper stamped with raised shapes and no ink (Light: how often the light rocks).",
        listOf(amount(def = 1f), size("Relief width", 0.5f), ang("light", "Light from", -135f), f("ring", "Ring size", 0.1f, 0.55f, 0.39f, TrackHint.WIDTH), n("beads", "Beads", 0, 72, 36, TrackHint.PLAIN), f("depth", "Relief", 0f, 3f, 1f, format = "×%.2f"), speed("Light / loop", 0, 4, 1), seed()),
        pass {
            val v = b8SealV()
            val lx = v[0]; val ly = v[1]; val r = v[2]; val k = v[3]; val ring = v[4]; val rw = v[5]
            val pc = col("color"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            val bx = bounds.centerX(); val by = bounds.centerY()
            val gr = max(1.3f, ref1 * 0.01f); val beads = i("beads").toFloat(); val deep = p("depth")
            PassFn { src, dst ->
                fun tap(x: Float, y: Float): Float {
                    val c = sample(src, x, y)
                    return A(c) / 255f * (0.3f + 0.7f * (1f - lum(c)))
                }
                fun height(x: Float, y: Float): Float {
                    var s = tap(x, y) * 2f
                    for (i in 0 until 8) s += tap(x + B8_DIRS[i * 2] * r, y + B8_DIRS[i * 2 + 1] * r)
                    var v0 = s / 10f
                    val dx = x - bx; val dy = y - by
                    val d = sqrt(dx * dx + dy * dy)
                    v0 += 0.6f * cl(1f - abs(d - ring) / (rw * 1.3f))
                    // beads inside the ring
                    if (beads < 1f) return v0
                    val a = turnsOf(dy, dx) * beads
                    val ax = (fr(a) - 0.5f) * ring * 0.87f * TAU / beads
                    val ay = d - ring * 0.87f
                    v0 += 0.5f * cl(1f - sqrt(ax * ax + ay * ay) / (rw * 1.1f))
                    return v0
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    if (A(s) == 0) continue
                    val qx = x + 0.5f; val qy = y + 0.5f
                    val diff = height(qx - lx * r, qy - ly * r) - height(qx + lx * r, qy + ly * r)
                    val tooth = (noise((qx - bx) / gr, (qy - by) / gr, 2) - 0.5f) * 0.09f
                    val m = diff * 1.15f * deep + tooth + (height(qx, qy) - 0.4f) * 0.08f - 0.04f
                    dst[y * w + x] = mix(s, rgb(A(s), pr + m, pg + m, pb + m), k)
                }
            }
        },
        colors = listOf(col("color", "Paper", 0xFFEDE6D6)),
    )
}
