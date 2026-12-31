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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A mixed batch: camera, reaction and meme color looks (filter spin, gel flash, ND grad, time-lapse ramp,
 * burst flash, dead inside, you died, backrooms, liminal light), detail-aware color passes (edge / flat tint,
 * detail pop, drips, chroma bleeds, chroma subsampling, prism rims) and display / printer looks (vector,
 * plasma, VFD, nixie, dot matrix, thermal, fax, teletext, tube bloom, dreamy haze).
 * GPU ports: GpuRecolorsExt7 (recolors), GpuPassesExt5 (passes; GEL_FLASH_RIM needs the edge distance).
 */

/** Blurred, un-premultiplied color channels (0..1) and the blurred alpha (0..1) of a layer. */
private class M1Rgb(val r: FloatArray, val g: FloatArray, val b: FloatArray, val a: FloatArray)

private fun Gx.m1Blur(src: IntArray, rd: Int): M1Rgb {
    val cnt = w * h
    val pr = FloatArray(cnt); val pg = FloatArray(cnt); val pb = FloatArray(cnt); val pa = FloatArray(cnt)
    for (i in 0 until cnt) {
        val s = src[i]; val a = A(s) / 255f
        pr[i] = rf(s) * a; pg[i] = gf(s) * a; pb[i] = bf(s) * a; pa[i] = a
    }
    val br = Px.blur(pr, w, h, rd); val bg = Px.blur(pg, w, h, rd); val bb = Px.blur(pb, w, h, rd); val ba = Px.blur(pa, w, h, rd)
    for (i in 0 until cnt) {
        val a = ba[i]
        if (a > 1e-4f) { br[i] /= a; bg[i] /= a; bb[i] /= a } else { br[i] = rf(src[i]); bg[i] = gf(src[i]); bb[i] = bf(src[i]) }
    }
    return M1Rgb(br, bg, bb, ba)
}

/** [l] at ([x], [y]) clamped to the picture. */
private fun m1At(l: FloatArray, w: Int, h: Int, x: Int, y: Int) = l[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]

/** The Sobel gradient of [l] with taps [s] px apart: o[0] = x, o[1] = y. */
private fun m1Sob(l: FloatArray, w: Int, h: Int, x: Int, y: Int, s: Int, o: FloatArray) {
    fun v(a: Int, b: Int) = m1At(l, w, h, a, b)
    o[0] = v(x + s, y - s) + 2f * v(x + s, y) + v(x + s, y + s) - v(x - s, y - s) - 2f * v(x - s, y) - v(x - s, y + s)
    o[1] = v(x - s, y + s) + 2f * v(x, y + s) + v(x + s, y + s) - v(x - s, y - s) - 2f * v(x, y - s) - v(x + s, y - s)
}

/** Local detail: the mean edge strength at the pixel and four points [r] px away. */
private fun m1Det(ed: FloatArray, w: Int, h: Int, x: Int, y: Int, r: Int) =
    (ed[y * w + x] + m1At(ed, w, h, x + r, y) + m1At(ed, w, h, x - r, y) + m1At(ed, w, h, x, y + r) + m1At(ed, w, h, x, y - r)) * 0.2f

private val M1_BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

/** The big messages in a 5 × 7 font: the glyph per character (−1 = space) and the glyphs' rows (5 bits, left = bit 4). */
private val M1_TEXTS = arrayOf(
    intArrayOf(0, 1, 2, -1, 3, 4, 5, 3), // YOU DIED
    intArrayOf(6, 7, 8, 5, -1, 1, 9, 5, 10), // GAME OVER
    intArrayOf(11, 7, 12, 13, 5, 3), // WASTED
)
internal val Gx.m1Text: IntArray get() = M1_TEXTS[i("msg").coerceIn(0, 2)]

/** Row [row] (5 bits) of the glyph of character [ci] of [text]; 0 for a space or past the end. */
internal fun m1Row(text: IntArray, ci: Int, row: Int): Int { val gi = text.getOrElse(ci) { -1 }; return if (gi < 0) 0 else M1_GLYPHS[gi * 7 + row] }

/** What the night of the time-lapse does to r, g and b. */
internal val M1_NIGHTS = arrayOf(floatArrayOf(-0.3f, -0.12f, 0.25f), floatArrayOf(-0.35f, 0.12f, -0.1f), floatArrayOf(0.02f, -0.3f, 0.25f))

/** The bars of the tractor paper. */
internal val M1_BARS = arrayOf(floatArrayOf(0.82f, 0.95f, 0.82f), floatArrayOf(0.8f, 0.88f, 0.98f), floatArrayOf(0.84f, 0.84f, 0.84f))

/** The rim's hue [hh] (turns) kept to a [palette]: all, warm or cool ones; it still meets itself after one turn. */
private fun Gx.m1Hue(hh: Float, palette: Int): Float {
    if (palette == 0) return hh
    val tri = 1f - abs(2f * fr(hh) - 1f)
    return if (palette == 1) 0.92f + 0.25f * tri else 0.45f + 0.33f * tri
}

private val M1_GLYPHS = intArrayOf(
    17, 17, 10, 4, 4, 4, 4, // Y
    14, 17, 17, 17, 17, 17, 14, // O
    17, 17, 17, 17, 17, 17, 14, // U
    30, 17, 17, 17, 17, 17, 30, // D
    14, 4, 4, 4, 4, 4, 14, // I
    31, 16, 16, 30, 16, 16, 31, // E
    14, 17, 16, 23, 17, 17, 14, // G
    14, 17, 17, 31, 17, 17, 17, // A
    17, 27, 21, 21, 17, 17, 17, // M
    17, 17, 17, 17, 17, 10, 4, // V
    30, 17, 17, 30, 20, 18, 17, // R
    17, 17, 17, 21, 21, 21, 10, // W
    15, 16, 16, 14, 1, 1, 30, // S
    31, 4, 4, 4, 4, 4, 4, // T
)

fun GenReg.mixed1Fx() {
    val CAM = EffectGroup.CAMERA
    val REA = EffectGroup.REACTION
    val MEME = EffectGroup.MEME
    val C = EffectGroup.COLOR
    val F = EffectGroup.FILTER

    // ---- camera ----------------------------------------------------------------------------------------------
    fx(
        EffectType.FILTER_SPIN, "Filter spin", CAM,
        "A polarizer rotates: reflections and glare fade and return, blues deepen and colors get richer.",
        listOf(amount("Strength", 0.7f), speed("Turns / loop", 1, 6, 1), f("sky", "Sky deepening", 0f, 1f, 0.6f), f("spread", "Angle spread", 0f, 1f, 0.4f), ang("angle", "Spread direction", 0f), f("dark", "Darkens while it bites", 0f, 1f, 0f)),
        recolor {
            val a = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(a); val sa = sin(a); val dk = p("dark") * 0.6f
            val a0 = amt; val sky = p("sky"); val spr = p("spread") * 1.5f; val ph = PIF * n * t
            PixFn { c, x, y ->
                val q = cos(ph + ((x - cx) * ca + (y - cy) * sa) / rad * spr * 0.5f); val pol = a0 * q * q
                val r = rf(c); val g = gf(c); val b = bf(c)
                val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val l = lum(c)
                val glare = sm(0.6f, 0.95f, l) * (1f - (mx - mn))
                val bl = cl((b - r) * 2.5f) * sky
                val k1 = 1f - glare * pol * 0.35f - bl * pol * 0.3f - pol * dk
                val sk = 1f + pol * 0.5f + bl * pol * 0.4f
                rgb(A(c), (l + (r - l) * sk) * k1, (l + (g - l) * sk) * k1, (l + (b - l) * sk) * k1)
            }
        },
    )
    fx(
        EffectType.GEL_FLASH_RIM, "Gel flash rim", CAM,
        "The edges flash with colored gel light on the beat, the two gels taking turns from either side.",
        listOf(amount("Flash", 0.8f), size("Rim width", 0.35f), speed("Beats / loop", 1, 16, 4), f("decay", "Decay", 0f, 1f, 0.5f), ang("angle", "Turned by", 0f), ch("order", "Gels", 0, "Taking turns", "Both at once"), f("fill", "Light on the whole picture", 0f, 1f, 0.12f)),
        pass {
            val rimW = max(2f, (0.015f + p("size") * 0.1f) * u)
            val f0 = fr(t * n); val left = step(n) % 2 == 0
            val env = exp(-f0 * (3f + (1f - p("decay")) * 12f))
            val gel = if (left) col("gelA") else col("gelB"); val side = if (left) -1f else 1f
            val k0 = amt * env; val fill = p("fill"); val both = i("order") == 1
            val a = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(a); val sa = sin(a)
            val gel2 = if (left) col("gelB") else col("gelA"); val hr = rf(gel2); val hg = gf(gel2); val hb = bf(gel2)
            val gr = rf(gel); val gg = gf(gel); val gb = bf(gel)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, false, rimW * 1.5f + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val rim = 1f - sm(0f, rimW, d[i])
                    val sd = sm(-0.7f, 0.7f, side * ((x - cx) * ca + (y - cy) * sa) / rad)
                    val wg = cl(rim * (0.35f + 0.65f * sd) * k0 + k0 * fill)
                    if (both) {
                        val w2 = cl(rim * (0.35f + 0.65f * (1f - sd)) * k0 + k0 * fill)
                        dst[i] = rgb(al, 1f - (1f - rf(s)) * (1f - gr * wg) * (1f - hr * w2), 1f - (1f - gf(s)) * (1f - gg * wg) * (1f - hg * w2), 1f - (1f - bf(s)) * (1f - gb * wg) * (1f - hb * w2))
                        continue
                    }
                    dst[i] = rgb(al, 1f - (1f - rf(s)) * (1f - gr * wg), 1f - (1f - gf(s)) * (1f - gg * wg), 1f - (1f - bf(s)) * (1f - gb * wg))
                }
            }
        },
        colors = listOf(col("gelA", "Gel left", 0xFFFF2E9A), col("gelB", "Gel right", 0xFF2EC8FF)),
    )
    fx(
        EffectType.ND_FADE, "ND grad fade", CAM,
        "A graduated gray filter darkens one side (the sky by default), its edge sliding up and down.",
        listOf(f("stops", "Stops", 0f, 3f, 1.5f), soft(0.4f), ang("angle", "Angle", 0f), speed("Slides / loop", 0, 4, 1), ch("shape", "Covers", 0, "One side", "Both sides", "All around")),
        recolor {
            val a = Math.toRadians(p("angle").toDouble()).toFloat()
            val sa = sin(a); val ca = cos(a)
            val off = if (sp == 0) 0f else 0.45f * osc(n); val e = 0.05f + p("soft") * 1.2f
            val st = p("stops") * 0.6931472f
            val shp = i("shape"); val tc = col("tint"); val tr = rf(tc); val tg = gf(tc); val tb = bf(tc)
            PixFn { c, x, y ->
                val d = ((x - cx) * sa - (y - cy) * ca) / rad
                val d2 = when (shp) { 1 -> abs(d) * 2f - 1f; 2 -> sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rad * 2f - 1f; else -> d }
                val cover = sm(off - e, off + e, d2)
                val gn = exp(-st * cover)
                rgb(A(c), rf(c) * gn * (1f + 0.03f * cover) + tr * (1f - gn), gf(c) * gn + tg * (1f - gn), bf(c) * gn * (1f - 0.03f * cover) + tb * (1f - gn))
            }
        },
        colors = listOf(col("tint", "Glass color", 0xFF000000)),
    )
    fx(
        EffectType.TIMELAPSE_RAMP, "Exposure ramp time-lapse", CAM,
        "Light runs quickly from day through golden hour to a blue night and back, as in day-to-night time-lapses.",
        listOf(amount("Night depth", 0.8f), speed("Days / loop", 1, 6, 1), f("lights", "City lights", 0f, 1f, 0.5f), f("warm", "Golden hour", 0f, 1f, 0.6f), f("sharp", "Quick changes", 0f, 1f, 0f), ch("night", "Night color", 0, "Blue", "Green", "Violet"), f("stars", "Stars at night", 0f, 1f, 0f)),
        recolor {
            val ph = fr(t * n); val d0 = 0.5f - 0.5f * cos(TAU * ph); val d = lerp(d0, sm(0.2f, 0.8f, d0), p("sharp"))
            val q = M1_NIGHTS[i("night").coerceIn(0, 2)]; val stars = p("stars") * d; val cs = max(4f, u * 0.045f)
            val warmK = 4f * d * (1f - d) * p("warm"); val blue = d * d * amt; val gain = 1f - d * amt * 0.78f
            val lk = p("lights") * d
            val mr = 1f + 0.25f * warmK + q[0] * blue; val mg = 1f + 0.05f * warmK + q[1] * blue; val mb = 1f - 0.35f * warmK + q[2] * blue
            val sk = 1f - 0.4f * blue
            PixFn { c, x, y ->
                val li = sm(0.72f, 0.95f, lum(c)) * lk
                val g2 = lerp(gain, 1.05f, li)
                val r = rf(c) * g2 * mr + li * 0.1f; val g = gf(c) * g2 * mg; val b = bf(c) * g2 * mb - li * 0.1f
                val ll = 0.299f * r + 0.587f * g + 0.114f * b
                var st = 0f
                if (stars > 0f) {
                    val gx = floor(x / cs); val gy = floor(y / cs); val h1 = hash(gx.toInt(), gy.toInt(), 11)
                    val dx = x + 0.5f - (gx + 0.2f + 0.6f * hash(gx.toInt(), gy.toInt(), 12)) * cs; val dy = y + 0.5f - (gy + 0.2f + 0.6f * hash(gx.toInt(), gy.toInt(), 13)) * cs
                    if (h1 > 0.45f) st = stars * h1 * (1f - sm(0.3f, 1f, sqrt(dx * dx + dy * dy) / (cs * 0.2f)))
                }
                rgb(A(c), ll + (r - ll) * sk + st, ll + (g - ll) * sk + st, ll + (b - ll) * sk + st)
            }
        },
    )
    fx(
        EffectType.PHOTO_BURST_FLASH, "Photo burst flash", CAM,
        "Rapid camera shots: a shutter-blade wipe closes and opens, then the flash bursts and fades.",
        listOf(amount("Flash", 0.8f), speed("Shots / loop", 1, 16, 6), f("blade", "Shutter blades", 0f, 1f, 0.7f), ch("dir", "Wipe", 0, "Down", "Across", "Up", "Back across", "Iris"), f("take", "Blades take", 0.03f, 0.45f, 0.08f, TrackHint.WIDTH), f("fade", "Flash fades", 2f, 40f, 14f), b("uneven", "Uneven shots", false)),
        recolor {
            val b0 = burstNow(); val mode = b0[0].toInt(); val e = b0[1]; val fl = b0[2]
            val bk = p("blade"); val dir = i("dir"); val fc = col("flash"); val cr = rf(fc); val cg = gf(fc); val cb = bf(fc)
            val top = bounds.top; val left = bounds.left; val bh = max(1f, bounds.height()); val bw = max(1f, bounds.width())
            PixFn { c, x, y ->
                val yy = when (dir) {
                    1 -> (x - left) / bw; 2 -> 1f - (y - top) / bh; 3 -> 1f - (x - left) / bw
                    4 -> { // closes from the rim, opens from the middle
                        val qx = 2f * (x - left) / bw - 1f; val qy = 2f * (y - top) / bh - 1f; val q = sqrt(qx * qx + qy * qy) * 0.7071f
                        if (mode == 2) q else 1f - q
                    }
                    else -> (y - top) / bh
                }
                val m = when (mode) { 1 -> 1f - sm(e - 0.02f, e + 0.02f, yy); 2 -> sm(e - 0.02f, e + 0.02f, yy); else -> 0f }
                val k = 1f - m * bk * 0.92f
                var r = rf(c) * k; var g = gf(c) * k; var b = bf(c) * k
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                r = lerp(r, l, fl * 0.3f); g = lerp(g, l, fl * 0.3f); b = lerp(b, l, fl * 0.3f)
                val ad = fl * 0.35f
                rgb(A(c), r * (1f + fl * 1.5f * cr) + ad * cr, g * (1f + fl * 1.5f * cg) + ad * cg, b * (1f + fl * 1.5f * cb) + ad * cb)
            }
        },
        colors = listOf(col("flash", "Flash color", 0xFFFFFFFF)),
    )

    // ---- reactions -------------------------------------------------------------------------------------------
    fx(
        EffectType.DEAD_INSIDE, "Dead inside", REA,
        "The color drains out, the contrast goes flat and a faint gray fog settles from below.",
        listOf(amount("Drain", 0.85f), f("fog", "Fog", 0f, 1f, 0.5f), speed("Sighs / loop", 0, 4, 1), ch("from", "Fog comes from", 0, "Below", "Above", "Everywhere"), f("size", "Fog size", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("dark", "Darker", 0f, 1f, 0f)),
        recolor {
            val k = if (sp == 0) 1f else 0.65f + 0.35f * pulse(n)
            val drain = amt * k; val fogK = p("fog") * k; val sc = max(2f, u * 0.12f * p("size")); val from = i("from"); val dk = 1f - 0.7f * p("dark") * k
            val top = bounds.top; val bh = max(1f, bounds.height()); val fc = col("fog")
            val fr0 = rf(fc); val fg0 = gf(fc); val fb0 = bf(fc)
            val ct = 1f - 0.35f * drain
            PixFn { c, x, y ->
                val l = lum(c)
                var r = lerp(rf(c), l, drain * 0.92f); var g = lerp(gf(c), l, drain * 0.92f); var b = lerp(bf(c), l, drain * 0.92f)
                r = (0.5f + (r - 0.5f) * ct) * 0.94f * dk; g = (0.5f + (g - 0.5f) * ct) * 0.94f * dk; b = (0.5f + (b - 0.5f) * ct) * 0.94f * dk
                val nz = if (sp == 0) noise(x / sc, y / sc, 3) else loopNoise(x / sc, y / sc, n, 1f, 3)
                val low = when (from) { 1 -> 1f - cl((y - top) / bh); 2 -> 0.75f; else -> cl((y - top) / bh) }
                val fw = fogK * (0.25f + 0.75f * low) * (0.5f + 0.5f * nz) * 0.7f
                rgb(A(c), lerp(r, fr0, fw), lerp(g, fg0, fw), lerp(b, fb0, fw))
            }
        },
        colors = listOf(col("fog", "Fog", 0xFFB8BCC0)),
    )
    fx(
        EffectType.YOU_DIED, "You died fade", REA,
        "A dark vignette closes in, a dark band settles across and red \"YOU DIED\" text slowly fades in.",
        listOf(amount("Darkness", 0.8f), size("Text size", 0.5f), speed("Times / loop", 1, 4, 1), b("showText", "Show text", true), ch("msg", "Message", 0, "YOU DIED", "GAME OVER", "WASTED").copy(visible = { k -> k("showText") > 0.5f }), f("pos", "Text height", -1f, 1f, 0f).down().copy(visible = { k -> k("showText") > 0.5f })),
        recolor {
            val ph = fr(t * n)
            val out = 1f - sm(0.88f, 1f, ph)
            val env = sm(0f, 0.45f, ph) * out; val envT = sm(0.2f, 0.7f, ph) * out
            val show = i("showText") != 0
            val textW = max(8f, bounds.width() * (0.45f + 0.5f * p("size"))); val text = m1Text; val cells = text.size * 6f - 1f; val cell = textW / cells; val ty = cy + p("pos") * bounds.height() * 0.5f
            val x0 = cx - textW / 2f; val y0 = ty - 3.5f * cell
            val bandH = cell * 7f * 1.6f
            val dk = env * amt; val bandK = if (show) env * 0.55f * amt else 0f
            val tc = col("color"); val tr0 = rf(tc); val tg0 = gf(tc); val tb0 = bf(tc)
            val bc = col("band"); val br = rf(bc); val bg = gf(bc); val bb = bf(bc)
            PixFn { c, x, y ->
                val dx = (x + 0.5f - cx) / (rad * 1.5f); val dy = (y + 0.5f - cy) / (rad * 1.5f)
                val vd = sm(0.2f, 1.3f, sqrt(dx * dx + dy * dy))
                val dark = dk * (0.35f + 0.65f * vd)
                val band = (1f - sm(bandH * 0.35f, bandH * 0.6f, abs(y + 0.5f - ty))) * bandK
                val l = lum(c); val ds = env * 0.5f
                val kk = (1f - dark) * (1f - band)
                var r = lerp(rf(c), l, ds) * kk + br * band; var g = lerp(gf(c), l, ds) * kk + bg * band; var b = lerp(bf(c), l, ds) * kk + bb * band
                if (show && envT > 0f) {
                    val gx = (x + 0.5f - x0) / cell; val gy = (y + 0.5f - y0) / cell
                    if (gx >= 0f && gx < cells && gy >= 0f && gy < 7f) {
                        val ci = floor(gx / 6f).toInt(); val col = floor(gx).toInt() - ci * 6; val row = floor(gy).toInt()
                        if (col < 5 && (m1Row(text, ci, row) shr (4 - col)) and 1 == 1) {
                            r = lerp(r, tr0, envT); g = lerp(g, tg0, envT); b = lerp(b, tb0, envT)
                        }
                    }
                }
                rgb(A(c), r, g, b)
            }
        },
        colors = listOf(col("color", "Text", 0xFFB01414), col("band", "Band color", 0xFF000000)),
    )

    // ---- meme ------------------------------------------------------------------------------------------------
    fx(
        EffectType.BACKROOMS_HUM, "Backrooms hum", MEME,
        "Sickly mono-yellow, flat lighting, a faint repeating wallpaper print and the buzz of old lights.",
        listOf(amount("Strength", 0.8f), f("wall", "Wall pattern", 0f, 1f, 0.4f), size("Pattern size", 0.4f), speed("Hum / loop", 0, 24, 12), ch("print", "Wallpaper", 0, "Stripes and diamonds", "Stripes", "Diamonds", "Chevrons"), f("vig", "Dark corners", 0f, 1f, 0f)),
        recolor {
            val k = if (sp == 0) 0 else step(n)
            val fl = if (sp == 0) 1f else 1f - 0.06f * amt * hash(k, 1) - (if (hash(k, 2) > 0.9f) 0.08f * amt else 0f)
            val cs = max(4f, u * (0.03f + 0.08f * p("size"))); val wallK = p("wall") * amt * 0.14f
            val tc = col("tint"); val tr0 = rf(tc); val tg0 = gf(tc); val tb0 = bf(tc); val a0 = amt * 0.85f
            val pt = i("print"); val vig = p("vig") * 0.85f
            PixFn { c, x, y ->
                val fl0 = 0.55f + (lum(c) - 0.5f) * 0.55f
                val m = 0.35f + 0.85f * fl0
                val fx0 = fr(x / cs); val fy0 = fr(y / (cs * 1.5f))
                val stripe = 1f - sm(0.02f, 0.06f, min(fx0, 1f - fx0))
                val dd = abs(fx0 - 0.5f) + abs(fy0 - 0.5f)
                val ring = 1f - sm(0.02f, 0.06f, abs(dd - 0.22f))
                val pat = 1f - wallK * when (pt) {
                    1 -> stripe; 2 -> ring
                    3 -> { val v = fr(fy0 + abs(fx0 - 0.5f)); 1f - sm(0.05f, 0.12f, min(v, 1f - v)) }
                    else -> max(stripe * 0.7f, ring)
                }
                val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
                val q = fl * pat * (1f - vig * sm(0.15f, 1.1f, dx * dx + dy * dy))
                rgb(A(c), lerp(rf(c), tr0 * m, a0) * q, lerp(gf(c), tg0 * m, a0) * q, lerp(bf(c), tb0 * m, a0) * q)
            }
        },
        colors = listOf(col("tint", "Yellow", 0xFFD8C878)),
    )
    fx(
        EffectType.LIMINAL_FLUORESCENT, "Liminal fluorescent", MEME,
        "Empty-feeling cool tube light from above: washed colors, lifted blacks and a soft humming flicker.",
        listOf(amount("Strength", 0.7f), f("flicker", "Flicker", 0f, 1f, 0.4f), speed("Flicker / loop", 0, 24, 12), seed(), ch("dir", "Light from", 0, "Above", "Below", "The left", "The right"), n("tubes", "Tube reflections", 0, 6, 0, TrackHint.PLAIN)),
        recolor {
            val k = if (sp == 0) 0 else step(n); val fk = if (sp == 0) 0f else p("flicker")
            val fl = (1f - fk * 0.07f * hash(k, 1)) * (if (hash(k, 3) > 0.93f) 1f - 0.35f * fk else 1f)
            val a0 = amt; val lift = 0.06f * a0
            val tc = col("tint"); val mr = lerp(1f, rf(tc) * 1.1f, a0 * 0.7f); val mg = lerp(1f, gf(tc) * 1.1f, a0 * 0.7f); val mb = lerp(1f, bf(tc) * 1.1f, a0 * 0.7f)
            val top = bounds.top; val bh = max(1f, bounds.height())
            val dir = i("dir"); val tubes = i("tubes"); val left = bounds.left; val bw = max(1f, bounds.width())
            PixFn { c, x, y ->
                val l = lum(c)
                val q = when (dir) { 1 -> 1f - cl((y - top) / bh); 2 -> cl((x - left) / bw); 3 -> 1f - cl((x - left) / bw); else -> cl((y - top) / bh) }
                val tube = if (tubes > 0) (1f - sm(0.08f, 0.2f, abs(fr(q * tubes) - 0.5f))) * 0.4f * a0 else 0f
                val light = (1.08f - 0.25f * q * a0 + tube) * fl
                val r = lift + lerp(rf(c), l, 0.35f * a0) * (1f - lift); val g = lift + lerp(gf(c), l, 0.35f * a0) * (1f - lift); val b = lift + lerp(bf(c), l, 0.35f * a0) * (1f - lift)
                rgb(A(c), r * mr * light, g * mg * light, b * mb * light)
            }
        },
        colors = listOf(col("tint", "Light", 0xFFD8F0F0)),
    )

    // ---- color: detail-aware -----------------------------------------------------------------------------------
    fx(
        EffectType.EDGE_TINT, "Edge tint", C,
        "Detected edges take on a tint while flat areas stay as they are (Hue drift: the tint turns around the color wheel).",
        listOf(amount("Strength", 0.8f), f("sens", "Sensitivity", 0f, 1f, 0.5f), speed("Hue drift / loop", 0, 4, 0), f("width", "Edge width", 0f, 1f, 0f, TrackHint.WIDTH), f("dim", "Darken the rest", 0f, 1f, 0f)),
        pass {
            val gain = 1.5f + p("sens") * 8f; val a0 = amt
            val tc = if (sp == 0) col("tint") else hueRot(col("tint"), 360f * sp * t)
            val tr0 = rf(tc); val tg0 = gf(tc); val tb0 = bf(tc)
            val wd = if (p("width") > 0f) 1 + max(1, (p("width") * u * 0.02f).roundToInt()) else 1; val dim = p("dim") * 0.9f; val o = FloatArray(2)
            PassFn { src, dst ->
                val lm = Px.lums(src, true); val ed = if (wd == 1) Px.edges(lm, w, h) else lm
                for (i in 0 until w * h) {
                    val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val g0 = if (wd == 1) ed[i] else { m1Sob(lm, w, h, i % w, i / w, wd, o); sqrt(o[0] * o[0] + o[1] * o[1]) }
                    val e0 = cl(g0 * gain - 0.15f); val e = e0 * a0; val f = 1f - dim * (1f - e0)
                    val m = 0.35f + 0.9f * lum(s)
                    dst[i] = rgb(al, lerp(rf(s), tr0 * m, e) * f, lerp(gf(s), tg0 * m, e) * f, lerp(bf(s), tb0 * m, e) * f)
                }
            }
        },
        colors = listOf(col("tint", "Tint", 0xFF20E0FF)),
    )
    fx(
        EffectType.FLAT_AREA_TINT, "Flat area tint", C,
        "Smooth, low-detail areas take on a tint while detailed areas stay natural (Pulses: the tint breathes).",
        listOf(amount("Strength", 0.7f), f("sens", "Detail threshold", 0f, 1f, 0.5f), size("Area scale", 0.4f), speed("Pulses / loop", 0, 6, 0), ch("where", "Tints", 0, "Flat areas", "Detailed areas"), f("keep", "Keep the shading", 0f, 1f, 1f)),
        pass {
            val r0 = max(1, ((0.004f + 0.02f * p("size")) * u).roundToInt()); val thr = 0.05f + p("sens") * 0.5f
            val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse(n))
            val tc = col("tint"); val tr0 = rf(tc); val tg0 = gf(tc); val tb0 = bf(tc)
            val det = i("where") == 1; val keep = p("keep")
            PassFn { src, dst ->
                val ed = Px.edges(Px.lums(src, true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val dt = sm(thr * 0.4f, thr, m1Det(ed, w, h, x, y, r0)); val fl0 = (if (det) dt else 1f - dt) * k
                    val m = (0.25f + 0.95f * lum(s)) * keep + 0.9f * (1f - keep)
                    dst[i] = rgb(al, lerp(rf(s), tr0 * m, fl0), lerp(gf(s), tg0 * m, fl0), lerp(bf(s), tb0 * m, fl0))
                }
            }
        },
        colors = listOf(col("tint", "Tint", 0xFFFF80B0)),
    )
    fx(
        EffectType.DETAIL_COLOR_POP, "Detail color pop", C,
        "Saturation is boosted only where there is fine texture; flat areas can be muted.",
        listOf(amount("Boost", 0.7f), f("mute", "Mute flat areas", 0f, 1f, 0.4f), f("sens", "Sensitivity", 0f, 1f, 0.5f), f("size", "Detail size", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("light", "Brighter detail", 0f, 1f, 0f)),
        pass {
            val r0 = max(1, (u * 0.006f * p("size")).roundToInt()); val thr = 0.05f + (1f - p("sens")) * 0.5f
            val li = p("light") * 0.5f; val boost = amt * 2f; val mute = p("mute") * 0.9f
            PassFn { src, dst ->
                val ed = Px.edges(Px.lums(src, true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (A(s) == 0) continue
                    val mk = sm(thr * 0.3f, thr, m1Det(ed, w, h, x, y, r0))
                    val o = sat(s, 1f + boost * mk - mute * (1f - mk)); val f = 1f + li * mk
                    dst[i] = if (li > 0f) rgb(A(o), rf(o) * f, gf(o) * f, bf(o) * f) else o
                }
            }
        },
    )
    fx(
        EffectType.COLOR_DRIP_DOWN, "Color drip down", C,
        "Color slowly runs down the picture in vertical streaks of different lengths (Drips: the streaks grow and shrink).",
        listOf(amount("Strength", 0.8f), f("len", "Drip length", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Streak width", 0.3f), speed("Drips / loop", 0, 4, 1), ch("dir", "Runs", 0, "Down", "Up", "Left", "Right"), f("vary", "Uneven lengths", 0f, 1f, 0.75f)),
        pass {
            val cw = max(1f, u * (0.004f + 0.02f * p("size"))); val maxL = u * (0.02f + 0.18f * p("len")); val a0 = amt * 0.85f
            val dir = i("dir"); val vy = p("vary")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val ci = floor((if (dir >= 2) y else x) / cw).toInt()
                    val ln = maxL * (1f - vy + vy * hash(ci, 1)) * (if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * (n * t + hash(ci, 2))))
                    var sr = 0f; var sg = 0f; var sb = 0f; var sw = 0f
                    for (j in 1..8) {
                        val v = when (dir) {
                            1 -> at(src, x, floor(y + j * ln / 8f).toInt()); 2 -> at(src, floor(x + j * ln / 8f).toInt(), y)
                            3 -> at(src, floor(x - j * ln / 8f).toInt(), y); else -> at(src, x, floor(y - j * ln / 8f).toInt())
                        }
                        val va = A(v) / 255f
                        if (va <= 0f) continue
                        val r = rf(v); val g = gf(v); val b = bf(v)
                        val tw = (1f - j / 9f) * (0.15f + max(r, max(g, b)) - min(r, min(g, b))) * va
                        sr += r * tw; sg += g * tw; sb += b * tw; sw += tw
                    }
                    if (sw <= 1e-4f) { dst[i] = s; continue }
                    val k = a0 * cl(sw * 0.5f)
                    dst[i] = rgb(al, lerp(rf(s), sr / sw, k), lerp(gf(s), sg / sw, k), lerp(bf(s), sb / sw, k))
                }
            }
        },
    )
    fx(
        EffectType.BLEED_RIGHT, "Bleed right", C,
        "The color smears sideways to the right while the brightness stays sharp, like a worn video tape.",
        listOf(amount("Strength", 0.8f), f("len", "Smear length", 0f, 1f, 0.5f, TrackHint.WIDTH), f("boost", "Color boost", 0f, 1f, 0.3f), speed("Wobble / loop", 0, 4, 0), ang("angle", "Turned by", 0f), b("both", "To both sides", false)),
        pass {
            val ln = u * (0.01f + 0.1f * p("len")) * (if (sp == 0) 1f else 0.7f + 0.3f * osc(n)); val a0 = amt; val bo = 1f + p("boost")
            val a = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(a); val sa = sin(a); val from = if (i("both") != 0) -11 else 0
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    var cr = 0f; var cg = 0f; var cb = 0f; var sw = 0f
                    for (j in from..11) {
                        val v = at(src, floor(x - j * ln / 11f * ca).toInt(), floor(y - j * ln / 11f * sa).toInt())
                        val wt = exp(-abs(j) * 0.25f) * A(v) / 255f
                        if (wt <= 0f) continue
                        val lv = lum(v)
                        cr += (rf(v) - lv) * wt; cg += (gf(v) - lv) * wt; cb += (bf(v) - lv) * wt; sw += wt
                    }
                    val l0 = lum(s)
                    if (sw <= 1e-4f) { dst[i] = s; continue }
                    val q = bo / sw
                    dst[i] = rgb(al, l0 + lerp(rf(s) - l0, cr * q, a0), l0 + lerp(gf(s) - l0, cg * q, a0), l0 + lerp(bf(s) - l0, cb * q, a0))
                }
            }
        },
    )
    fx(
        EffectType.BLEED_UP, "Bleed up", C,
        "The color wicks upward in uneven fibers, like wet ink climbing paper, while the brightness stays sharp.",
        listOf(amount("Strength", 0.8f), f("len", "Wick length", 0f, 1f, 0.5f, TrackHint.WIDTH), f("fiber", "Fibers", 0f, 1f, 0.5f), speed("Wicking / loop", 0, 4, 1), ch("dir", "Wicks", 0, "Up", "Down", "Left", "Right"), f("boost", "Color boost", 0.5f, 2.5f, 1.15f)),
        pass {
            val ln0 = u * (0.01f + 0.12f * p("len")); val fib = p("fiber") * 0.75f; val fsc = max(1f, u * 0.015f); val a0 = amt
            val dir = i("dir"); val bo = p("boost")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val fq = (if (dir >= 2) y else x) / fsc
                    val nz = if (sp == 0) noise(fq, 0.5f, 5) else loopNoise(fq, 0.5f, n, 1f, 5)
                    val ln = ln0 * (1f - fib * (1f - nz))
                    var cr = 0f; var cg = 0f; var cb = 0f; var sw = 0f
                    for (j in 0..11) {
                        val v = when (dir) {
                            1 -> at(src, x, floor(y - j * ln / 11f).toInt()); 2 -> at(src, floor(x + j * ln / 11f).toInt(), y)
                            3 -> at(src, floor(x - j * ln / 11f).toInt(), y); else -> at(src, x, floor(y + j * ln / 11f).toInt())
                        }
                        val wt = exp(-j * 0.2f) * A(v) / 255f
                        if (wt <= 0f) continue
                        val lv = lum(v)
                        cr += (rf(v) - lv) * wt; cg += (gf(v) - lv) * wt; cb += (bf(v) - lv) * wt; sw += wt
                    }
                    val l0 = lum(s)
                    if (sw <= 1e-4f) { dst[i] = s; continue }
                    val q = bo / sw
                    dst[i] = rgb(al, l0 + lerp(rf(s) - l0, cr * q, a0), l0 + lerp(gf(s) - l0, cg * q, a0), l0 + lerp(bf(s) - l0, cb * q, a0))
                }
            }
        },
    )
    fx(
        EffectType.CHROMA_SUBSAMPLE, "Chroma subsample", C,
        "The color resolution drops to blocks while the brightness stays sharp (Steps: the block size changes).",
        listOf(size("Block size", 0.4f), ch("mode", "Pattern", 0, "4:2:0 squares", "4:1:1 wide", "Tall"), amount("Strength", 1f), speed("Steps / loop", 0, 8, 0), f("shift", "Color beside the picture", -1f, 1f, 0f), f("boost", "Color boost", 0f, 3f, 1f, TrackHint.SATURATION, "×%.2f")),
        pass {
            val mul = if (sp == 0) 1 else 1 + step(n) % 3
            val s0 = max(2, ((0.006f + 0.04f * p("size")) * u).toInt()) * mul
            val mode = i("mode")
            val bw = when (mode) { 1 -> s0 * 2; 2 -> max(1, s0 / 2); else -> s0 }
            val bh = when (mode) { 1 -> max(1, s0 / 2); 2 -> s0 * 2; else -> s0 }
            val a0 = amt; val off = (p("shift") * u * 0.06f).toInt(); val bo = p("boost")
            PassFn { src, dst ->
                val cw = (w + bw - 1) / bw; val chh = (h + bh - 1) / bh
                val stx = max(1, bw / 6); val sty = max(1, bh / 6)
                for (cyi in 0 until chh) for (cxi in 0 until cw) {
                    val x0 = cxi * bw; val y0 = cyi * bh
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    var yy = y0
                    while (yy < min(h, y0 + bh)) {
                        var xx = x0
                        while (xx < min(w, x0 + bw)) {
                            val v = at(src, xx - off, yy); val va = A(v) / 255f
                            sa += va; sr += rf(v) * va; sg += gf(v) * va; sb += bf(v) * va
                            xx += stx
                        }
                        yy += sty
                    }
                    val has = sa > 1e-4f
                    val ar = if (has) sr / sa else 0f; val ag = if (has) sg / sa else 0f; val ab = if (has) sb / sa else 0f
                    val al0 = 0.299f * ar + 0.587f * ag + 0.114f * ab
                    for (y in y0 until min(h, y0 + bh)) for (x in x0 until min(w, x0 + bw)) {
                        val i = y * w + x; val s = src[i]; val al = A(s)
                        if (al == 0) continue
                        if (!has) { dst[i] = s; continue }
                        val l0 = lum(s)
                        dst[i] = rgb(al, l0 + lerp(rf(s) - l0, (ar - al0) * bo, a0), l0 + lerp(gf(s) - l0, (ag - al0) * bo, a0), l0 + lerp(bf(s) - l0, (ab - al0) * bo, a0))
                    }
                }
            }
        },
    )
    fx(
        EffectType.PRISM_RIM_COLORS, "Prism rim colors", C,
        "Edges take on spectral colors depending on the direction they face (Spins: the spectrum turns).",
        listOf(amount("Strength", 0.8f), f("sens", "Sensitivity", 0f, 1f, 0.5f), f("width", "Width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Spins / loop", -4, 4, 1), n("bands", "Rainbows around", 1, 4, 1, TrackHint.PLAIN), ch("palette", "Colors", 0, "All", "Warm", "Cool"), f("sat", "Saturation", 0f, 1f, 0.85f, TrackHint.SATURATION)),
        pass {
            val sp0 = max(1, (1f + p("width") * u * 0.006f).roundToInt()); val gain = 1.5f + p("sens") * 8f
            val rot = sp * t; val a0 = amt
            val bands = i("bands"); val pal = i("palette"); val st = p("sat")
            PassFn { src, dst ->
                val l = Px.lums(src, true); val o = FloatArray(2)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    m1Sob(l, w, h, x, y, sp0, o)
                    val e = cl(sqrt(o[0] * o[0] + o[1] * o[1]) * gain - 0.15f) * a0
                    if (e <= 0f) { dst[i] = s; continue }
                    dst[i] = mixRgb(s, fromHsv(m1Hue(turnsOf(o[1], o[0]) * bands + rot, pal), st, 1f), e)
                }
            }
        },
    )

    // ---- filter: displays -------------------------------------------------------------------------------------
    fx(
        EffectType.VECTOR_DISPLAY, "Vector display", F,
        "Only bright thin outlines on black, with beam glow and a redraw sweep that refreshes the phosphor.",
        listOf(amount("Beam glow", 0.6f), f("sens", "Line sensitivity", 0f, 1f, 0.5f), speed("Redraws / loop", 0, 8, 1), f("size", "Glow size", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), ch("dir", "Redraws", 0, "Downward", "Upward", "To the right", "To the left").copy(visible = { k -> Math.round(k("speed")) != 0 }), f("ghost", "Picture behind", 0f, 1f, 0f)),
        pass {
            val gain = 2f + p("sens") * 10f; val gr = max(2f, u * 0.012f * p("size")); val a0 = amt
            val ph = fr(t * n); val top = bounds.top; val bh = max(1f, bounds.height()); val anim = sp != 0
            val bc = col("beam"); val br0 = rf(bc); val bg0 = gf(bc); val bb0 = bf(bc)
            val ox = FloatArray(16); val oy = FloatArray(16)
            for (k in 0 until 8) {
                val a1 = k * PIF / 4f; val a2 = a1 + PIF / 8f
                ox[k] = cos(a1) * gr; oy[k] = sin(a1) * gr; ox[k + 8] = cos(a2) * gr * 0.5f; oy[k + 8] = sin(a2) * gr * 0.5f
            }
            val dir = i("dir"); val gh = p("ghost") * 0.7f; val left = bounds.left; val bw = max(1f, bounds.width())
            PassFn { src, dst ->
                val ed = Px.edges(Px.lums(src, true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    if (al == 0) continue
                    val core = cl(ed[i] * gain - 0.3f)
                    var gl = 0f
                    for (k in 0 until 16) {
                        val xx = (x + ox[k]).toInt().coerceIn(0, w - 1); val yy = (y + oy[k]).toInt().coerceIn(0, h - 1)
                        gl += cl(ed[yy * w + xx] * gain - 0.3f)
                    }
                    gl /= 16f
                    val q = when (dir) { 1 -> 1f - (y - top) / bh; 2 -> (x - left) / bw; 3 -> 1f - (x - left) / bw; else -> (y - top) / bh }
                    val bright = if (anim) 1f - 0.35f * fr(ph - q) else 1f
                    val k = (core + gl * a0 * 0.9f) * bright; val wc = core * core * 0.4f * bright
                    dst[i] = rgb(al, br0 * k + wc + rf(src[i]) * gh, bg0 * k + wc + gf(src[i]) * gh, bb0 * k + wc + bf(src[i]) * gh)
                }
            }
        },
        colors = listOf(col("beam", "Beam", 0xFF7CFF9A)),
    )
    fx(
        EffectType.PLASMA_PANEL, "Plasma panel", F,
        "Round orange gas-plasma dots on a dark panel, in a few brightness levels (Shimmer: the cells flicker).",
        listOf(size("Dot size", 0.3f), f("glow", "Glow", 0f, 1f, 0.5f), n("levels", "Levels", 2, 16, 6, TrackHint.PLAIN), speed("Shimmer / loop", 0, 12, 0), ch("shape", "Cells", 0, "Round", "Square", "Diamonds", "Upright bars"), f("own", "The picture's colors", 0f, 1f, 0f)),
        pass {
            val cell = max(3, ((0.006f + 0.02f * p("size")) * u).toInt()); val lv = max(2, i("levels")) - 1
            val glow = p("glow"); val k = if (sp == 0) 0 else step(n)
            val dc = col("dot"); val dr = rf(dc); val dg = gf(dc); val db = bf(dc)
            val bgc = col("bg"); val gr = rf(bgc); val gg = gf(bgc); val gb = bf(bgc)
            val shp = i("shape"); val own = p("own")
            PassFn { src, dst ->
                val cw = (w + cell - 1) / cell; val chh = (h + cell - 1) / cell
                for (cyi in 0 until chh) for (cxi in 0 until cw) {
                    val x0 = cxi * cell; val y0 = cyi * cell
                    val avg = blockAvg(src, x0, y0, cell)
                    var v = if (A(avg) == 0) 0f else Math.round(lum(avg) * lv).toFloat() / lv
                    if (sp != 0) v *= 1f - 0.15f * hash(cxi, cyi, k)
                    val mx = max(0.01f, max(rf(avg), max(gf(avg), bf(avg))))
                    val r1 = lerp(dr, rf(avg) / mx, own); val g1 = lerp(dg, gf(avg) / mx, own); val b1 = lerp(db, bf(avg) / mx, own)
                    for (y in y0 until min(h, y0 + cell)) for (x in x0 until min(w, x0 + cell)) {
                        val i = y * w + x; val al = A(src[i])
                        if (al == 0) continue
                        val fx0 = (x + 0.5f - x0) / cell - 0.5f; val fy0 = (y + 0.5f - y0) / cell - 0.5f
                        val d = when (shp) { 1 -> max(abs(fx0), abs(fy0)) * 2f; 2 -> (abs(fx0) + abs(fy0)) * 1.6f; 3 -> abs(fx0) * 2f; else -> sqrt(fx0 * fx0 + fy0 * fy0) * 2f }
                        val dm = 1f - sm(0.55f, 0.8f, d); val halo = exp(-d * d * 2.5f) * glow * 0.6f
                        val q = v * (dm + halo); val wc = v * v * dm * 0.25f
                        dst[i] = rgb(al, gr + r1 * q + wc, gg + g1 * q + wc, gb + b1 * q + wc)
                    }
                }
            }
        },
        colors = listOf(col("dot", "Plasma", 0xFFFF6A1A), col("bg", "Panel", 0xFF140602)),
    )
    fx(
        EffectType.VFD_DISPLAY, "VFD display", F,
        "Cyan-green glowing segments behind a fine mesh, on dark tinted glass with a faint reflection.",
        listOf(size("Segment size", 0.3f), f("thresh", "Threshold", 0f, 1f, 0.45f), f("glow", "Glow", 0f, 1f, 0.5f), ch("shape", "Segments", 0, "Lying bars", "Dots", "Upright bars"), f("mesh", "Mesh", 0f, 1f, 0.35f)),
        pass {
            val s0 = max(3, ((0.006f + 0.025f * p("size")) * u).toInt()); val s1 = max(2, s0 * 2 / 3); val shp = i("shape"); val msh = p("mesh")
            val cw = if (shp == 2) s1 else s0; val chh = if (shp == 0) s1 else s0
            val thr = 0.1f + p("thresh") * 0.7f; val glow = p("glow"); val ms = max(2f, s0 / 3f)
            val pc = col("glow"); val pr = rf(pc); val pg = gf(pc); val pb = bf(pc)
            val gc = col("glass"); val gr = rf(gc); val gg = gf(gc); val gb = bf(gc)
            val left = bounds.left; val top = bounds.top; val bw = max(1f, bounds.width()); val bh = max(1f, bounds.height())
            PassFn { src, dst ->
                fun on(ix: Int, iy: Int): Float {
                    val v = sample(src, (ix + 0.5f) * cw, (iy + 0.5f) * chh)
                    return if (A(v) < 128) 0f else sm(thr - 0.03f, thr + 0.03f, lum(v))
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    if (al == 0) continue
                    val ix = x / cw; val iy = y / chh
                    val fx0 = (x + 0.5f) / cw - ix; val fy0 = (y + 0.5f) / chh - iy
                    val ax = abs(fx0 - 0.5f); val ay = abs(fy0 - 0.5f)
                    val m = when (shp) {
                        1 -> 1f - sm(0.34f, 0.46f, sqrt(ax * ax + ay * ay)); 2 -> (1f - sm(0.38f, 0.44f, ay)) * (1f - sm(0.34f, 0.42f, ax))
                        else -> (1f - sm(0.38f, 0.44f, ax)) * (1f - sm(0.34f, 0.42f, ay))
                    }
                    val o0 = on(ix, iy)
                    val nb = on(ix - 1, iy) + on(ix + 1, iy) + on(ix, iy - 1) + on(ix, iy + 1)
                    val halo = glow * 0.3f * (o0 * (1f - m) + nb * 0.125f)
                    val mx = fr(x / ms); val my = fr(y / ms)
                    val mesh = 1f - msh * max(1f - sm(0.06f, 0.14f, min(mx, 1f - mx)), 1f - sm(0.06f, 0.14f, min(my, 1f - my)))
                    val diag = ((x - left) / bw + (y - top) / bh) * 0.5f
                    val refl = sm(0.25f, 0.3f, diag) * (1f - sm(0.42f, 0.5f, diag)) * 0.06f
                    val q = o0 * m * mesh + halo
                    dst[i] = rgb(al, gr + pr * q + refl, gg + pg * q + refl, gb + pb * q + refl)
                }
            }
        },
        colors = listOf(col("glow", "Phosphor", 0xFF4DFFD2), col("glass", "Glass", 0xFF061410)),
    )
    fx(
        EffectType.NIXIE_GLOW, "Nixie glow", F,
        "Warm orange wire-glow outlines with soft halos behind a fine diamond mesh, flickering faintly.",
        listOf(amount("Halo", 0.6f), f("wire", "Wire sensitivity", 0f, 1f, 0.5f), speed("Flicker / loop", 0, 24, 8), f("size", "Halo size", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("mesh", "Mesh", 0f, 1f, 0.3f)),
        pass {
            val gain = 2f + p("wire") * 10f; val hr = max(1, (u * 0.012f * p("size")).roundToInt()); val ms = max(3f, u * 0.02f); val a0 = amt
            val fl = if (sp == 0) 1f else 0.9f + 0.1f * hash(step(n), 1)
            val gc = col("glow"); val gr = rf(gc); val gg = gf(gc); val gb = bf(gc)
            val msh = p("mesh")
            PassFn { src, dst ->
                val l = Px.lums(src, true); val ed = Px.edges(l, w, h); val bl = Px.blur(l, w, h, hr)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    if (al == 0) continue
                    val wire = cl(ed[i] * gain - 0.3f)
                    val hl = bl[i] * a0 * 1.1f + l[i] * 0.15f
                    val d1 = fr((x + y) / ms); val d2 = fr((x - y) / ms)
                    val mesh = 1f - msh * max(1f - sm(0.04f, 0.1f, min(d1, 1f - d1)), 1f - sm(0.04f, 0.1f, min(d2, 1f - d2)))
                    val wr = lerp(gr, 1f, wire * 0.6f); val wg = lerp(gg, 0.9f, wire * 0.6f); val wb = lerp(gb, 0.6f, wire * 0.6f)
                    val k = fl * mesh
                    dst[i] = rgb(al, (0.03f + gr * hl + wr * wire) * k, (0.01f + gg * hl + wg * wire) * k, (gb * hl + wb * wire) * k)
                }
            }
        },
        colors = listOf(col("glow", "Glow", 0xFFFF7A1C)),
    )

    // ---- filter: printers ---------------------------------------------------------------------------------------
    fx(
        EffectType.DOT_MATRIX_PRINT, "Dot matrix printout", F,
        "Printed in rows of visible needle dots on green-barred tractor paper (Prints: the head prints the page top to bottom).",
        listOf(size("Dot size", 0.3f), amount("Ink", 0.85f), speed("Prints / loop", 0, 4, 0), b("tractor", "Tractor paper", true), ch("bars", "Paper bars", 0, "Green", "Blue", "Gray", "None").copy(visible = { k -> k("tractor") > 0.5f }), f("worn", "Worn ribbon", 0f, 1f, 0f)),
        pass {
            val cell = max(2f, (0.004f + 0.012f * p("size")) * u); val dotR = cell * 0.48f
            val prog = if (sp == 0) 2f else fr(t * n) * 1.15f
            val top = bounds.top; val bh = max(1f, bounds.height()); val left = bounds.left; val right = bounds.right
            val tractor = i("tractor") != 0; val barH = max(2f, u * 0.04f); val marg = u * 0.03f; val hg = max(3f, u * 0.06f); val hr = u * 0.012f
            val ic = col("ink"); val ir = rf(ic); val ig = gf(ic); val ib = bf(ic)
            val pc = col("paper"); val a0 = amt
            val bq = M1_BARS[i("bars").coerceIn(0, 2)]; val bk = if (i("bars") == 3) 0f else 0.3f; val worn = p("worn")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; var al = A(src[i])
                    if (al == 0) continue
                    var pr = rf(pc); var pg = gf(pc); var pb = bf(pc)
                    if (tractor) {
                        if (floor((y - top) / barH).toInt().mod(2) == 1) { pr = lerp(pr, bq[0], bk); pg = lerp(pg, bq[1], bk); pb = lerp(pb, bq[2], bk) }
                        val hx = if (x - left < (right - left) * 0.5f) left + marg else right - marg
                        val hy = top + (floor((y - top) / hg) + 0.5f) * hg
                        if ((x + 0.5f - hx) * (x + 0.5f - hx) + (y + 0.5f - hy) * (y + 0.5f - hy) < hr * hr) al = 0
                    }
                    if (al == 0) continue
                    val ix = floor(x / cell); val iy = floor(y / cell)
                    val ccx = (ix + 0.5f) * cell; val ccy = (iy + 0.5f) * cell
                    var ink = 0f
                    if ((iy * cell - top) / bh <= prog) {
                        val v = sample(src, ccx, ccy)
                        if (A(v) >= 128) {
                            val ixi = ix.toInt(); val iyi = iy.toInt()
                            val thr = (M1_BAYER[(iyi and 3) * 4 + (ixi and 3)] + 0.5f) / 16f
                            if ((1f - lum(v)) * 1.1f > thr) {
                                val dx = x + 0.5f - ccx; val dy = y + 0.5f - ccy
                                val cov = 1f - sm(dotR * 0.7f, dotR, sqrt(dx * dx + dy * dy))
                                ink = cov * a0 * (0.75f + 0.25f * hash(iyi / 8, 3)) * (0.85f + 0.15f * hash(ixi, iyi, 5))
                                if (worn > 0f) ink *= 1f - worn * (0.3f + 0.7f * noise(ixi * 0.15f, (iyi / 8) * 0.9f, 13))
                            }
                        }
                    }
                    dst[i] = rgb(al, lerp(pr, ir, ink), lerp(pg, ig, ink), lerp(pb, ib, ink))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF22222E), col("paper", "Paper", 0xFFF4F1E6)),
    )
    fx(
        EffectType.THERMAL_PRINTER, "Thermal printer", F,
        "Brown-gray dithered print on fading, yellowing receipt paper, with horizontal banding (Feed: the bands roll).",
        listOf(amount("Fade", 0.4f), size("Dot size", 0.2f), f("band", "Banding", 0f, 1f, 0.5f), speed("Feed / loop", 0, 4, 0), b("tear", "Torn edges", false), f("dead", "Dead dots", 0f, 0.3f, 0.015f)),
        pass {
            val cell = max(1f, (0.002f + 0.008f * p("size")) * u); val bandH = max(2f, u * 0.012f)
            val roll = if (sp == 0) 0f else t * n * 8f * bandH; val band = p("band"); val fsc = max(2f, u * 0.15f); val a0 = amt
            val ic = col("ink"); val pc = col("paper")
            val tear = i("tear") != 0; val dead = p("dead"); val zw = max(2f, u * 0.03f); val top = bounds.top; val bot = bounds.bottom; val left = bounds.left
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    if (al == 0) continue
                    if (tear) { val z = abs(fr((x + 0.5f - left) / zw) - 0.5f) * zw * 1.4f; if (y + 0.5f - top < z || bot - y - 0.5f < z) continue }
                    val ix = floor(x / cell); val iy = floor(y / cell)
                    val v = sample(src, (ix + 0.5f) * cell, (iy + 0.5f) * cell)
                    val bi = floor((y + roll) / bandH).toInt()
                    var dark = cl((1f - lum(v)) * 1.5f - 0.1f)
                    if (hash(bi, 9) > 0.9f) dark += band * 0.3f
                    val thr = (M1_BAYER[(iy.toInt() and 3) * 4 + (ix.toInt() and 3)] + 0.5f) / 16f
                    var on = if (A(v) >= 128 && dark > thr) 1f - band * 0.45f * hash(bi, 7) else 0f
                    if (hash(ix.toInt(), 11) < dead) on = 0f
                    val fb = fbm(x / fsc, y / fsc, 4)
                    val fade = cl(a0 * (0.5f + 0.8f * fb)) * 0.7f; val yel = a0 * 0.4f * fb
                    val pr = lerp(rf(pc), 0.93f, yel); val pg = lerp(gf(pc), 0.88f, yel); val pb = lerp(bf(pc), 0.75f, yel)
                    val k = on * (1f - fade)
                    dst[i] = rgb(al, lerp(pr, rf(ic), k), lerp(pg, gf(ic), k), lerp(pb, bf(ic), k))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF4A3F36), col("paper", "Paper", 0xFFECE8DE)),
    )
    fx(
        EffectType.FAX_MACHINE, "Fax machine", F,
        "Hard black and white in coarse scan lines, with lines that drop out, repeat or slip (Glitches: how often they change).",
        listOf(f("thresh", "Threshold", 0f, 1f, 0.5f), amount("Dropouts", 0.5f), size("Line height", 0.3f), speed("Glitches / loop", 0, 24, 6), f("tone", "Gray tones as dots", 0f, 1f, 0f)),
        pass {
            val lh = max(1f, (0.002f + 0.01f * p("size")) * u); val k = if (sp == 0) 0 else step(n)
            val thr = 0.25f + 0.5f * p("thresh"); val a0 = amt; val top = bounds.top; val sh = u * 0.05f
            val tone = p("tone") * 0.8f; val ic = toneOf("ink", 0.08f, 0.08f, 0.09f); val pc = toneOf("paper", 0.96f, 0.96f, 0.94f)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    if (al == 0) continue
                    val li = floor((y - top) / lh).toInt()
                    var sy = top + (li + 0.5f) * lh; var sx = x + 0.5f
                    val r = hash(li, k, 3)
                    var blank = false; var black = false
                    if (r < a0 * 0.12f) blank = true else if (r < a0 * 0.22f) sy -= lh
                    if (hash(li, k, 5) < a0 * 0.15f) sx += (hash(li, k, 6) - 0.5f) * sh
                    if (hash(li, k, 9) < a0 * 0.03f) black = true
                    val di = if (tone > 0f) ((M1_BAYER[(li and 3) * 4 + (floor(x / lh).toInt() and 3)] + 0.5f) / 16f - 0.5f) * tone else 0f
                    val v = lum(sample(src, sx, sy)) + (hash(floor(x / lh).toInt(), li, 8) - 0.5f) * 0.12f + di
                    val ink = !blank && (black || v < thr)
                    dst[i] = if (ink) rgb(al, ic[0], ic[1], ic[2]) else rgb(al, pc[0], pc[1], pc[2])
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF141417), col("paper", "Paper", 0xFFF5F5F0)),
    )
    fx(
        EffectType.TELETEXT_BLOCKS, "Teletext blocks", F,
        "Chunky 2 × 3 block graphics in the eight bright teletext colors, one color per character cell.",
        listOf(size("Block size", 0.35f), f("thresh", "Threshold", 0f, 1f, 0.35f), b("sep", "Separated", false), amount("Strength", 1f), ch("one", "Block colors", 0, "Eight colors", "White only", "Green only")),
        pass {
            val s = max(2, ((0.005f + 0.025f * p("size")) * u).toInt()); val thr = 0.05f + p("thresh") * 0.8f
            val sep = i("sep") != 0; val a0 = amt
            val on = BooleanArray(6); val cr = FloatArray(6); val cg = FloatArray(6); val cb = FloatArray(6)
            val one = i("one"); val bc = col("back"); val br = rf(bc); val bg = gf(bc); val bb = bf(bc)
            PassFn { src, dst ->
                val cw = (w + 2 * s - 1) / (2 * s); val chh = (h + 3 * s - 1) / (3 * s)
                for (cyi in 0 until chh) for (cxi in 0 until cw) {
                    val x0 = cxi * 2 * s; val y0 = cyi * 3 * s
                    var fr0 = 0f; var fg0 = 0f; var fb0 = 0f; var nOn = 0
                    for (q in 0 until 6) {
                        val sx = x0 + (q % 2) * s; val sy = y0 + (q / 2) * s
                        var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                        for (j in 0 until 3) for (k in 0 until 3) {
                            val v = at(src, sx + floor((k + 0.5f) * s / 3f).toInt(), sy + floor((j + 0.5f) * s / 3f).toInt())
                            val va = A(v) / 255f
                            sa += va; sr += rf(v) * va; sg += gf(v) * va; sb += bf(v) * va
                        }
                        if (sa > 1e-4f) { cr[q] = sr / sa; cg[q] = sg / sa; cb[q] = sb / sa } else { cr[q] = 0f; cg[q] = 0f; cb[q] = 0f }
                        on[q] = sa / 9f > 0.5f && 0.299f * cr[q] + 0.587f * cg[q] + 0.114f * cb[q] > thr
                        if (on[q]) { fr0 += cr[q]; fg0 += cg[q]; fb0 += cb[q]; nOn++ }
                    }
                    var tr0 = 1f; var tg0 = 1f; var tb0 = 1f
                    if (nOn > 0) {
                        fr0 /= nOn; fg0 /= nOn; fb0 /= nOn
                        val mx = max(fr0, max(fg0, fb0)); val lim = max(0.5f * mx, 0.25f)
                        tr0 = if (fr0 > lim) 1f else 0f; tg0 = if (fg0 > lim) 1f else 0f; tb0 = if (fb0 > lim) 1f else 0f
                        if (tr0 + tg0 + tb0 == 0f) { tr0 = 1f; tg0 = 1f; tb0 = 1f }
                    }
                    if (one > 0) { tr0 = if (one == 1) 1f else 0f; tg0 = 1f; tb0 = tr0 }
                    for (y in y0 until min(h, y0 + 3 * s)) for (x in x0 until min(w, x0 + 2 * s)) {
                        val i = y * w + x; val sv = src[i]; val al = A(sv)
                        if (al == 0) continue
                        val q = ((y - y0) / s).coerceIn(0, 2) * 2 + ((x - x0) / s).coerceIn(0, 1)
                        var lit = on[q]
                        if (sep && lit) {
                            val lx = (x - x0 - (q % 2) * s + 0.5f) / s; val ly = (y - y0 - (q / 2) * s + 0.5f) / s
                            if (lx < 0.2f || ly < 0.2f) lit = false
                        }
                        val r = if (lit) tr0 else br; val g = if (lit) tg0 else bg; val b = if (lit) tb0 else bb
                        dst[i] = rgb(al, lerp(rf(sv), r, a0), lerp(gf(sv), g, a0), lerp(bf(sv), b, a0))
                    }
                }
            }
        },
        colors = listOf(col("back", "Background", 0xFF000000)),
    )
    fx(
        EffectType.TUBE_BLOOM, "Tube TV bloom", F,
        "Soft light bleeding around bright shapes, a slightly bulging curved picture and darkened corners (Hum: the bloom breathes).",
        listOf(amount("Bloom", 0.6f), f("curve", "Curvature", 0f, 1f, 0.4f), size("Bloom size", 0.4f), speed("Hum / loop", 0, 8, 0), f("vig", "Dark edges", 0f, 1f, 0.6f), f("scan", "Scanlines", 0f, 1f, 0f)),
        pass {
            val br = max(1, ((0.004f + 0.025f * p("size")) * u).roundToInt()); val kc = p("curve") * 0.25f
            val bloom = amt * (if (sp == 0) 1f else 0.85f + 0.15f * osc(n))
            val bcx = bounds.centerX(); val bcy = bounds.centerY(); val hx = max(1f, bounds.width() * 0.5f); val hy = max(1f, bounds.height() * 0.5f)
            val vk = p("vig"); val scan = p("scan") * 0.7f; val per = max(2f, u * 0.012f); val gc = col("glow"); val gr = rf(gc); val gg = gf(gc); val gb = bf(gc)
            PassFn { src, dst ->
                val bl = m1Blur(src, br)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val qx = (x + 0.5f - bcx) / hx; val qy = (y + 0.5f - bcy) / hy
                    val f0 = 1f + kc * (qx * qx + qy * qy)
                    val ux = qx * f0; val uy = qy * f0
                    if (abs(ux) > 1.02f || abs(uy) > 1.02f) continue
                    val sx = bcx + ux * hx; val sy = bcy + uy * hy
                    val s = sample(src, sx, sy); val al = A(s)
                    if (al == 0) continue
                    val j = sy.toInt().coerceIn(0, h - 1) * w + sx.toInt().coerceIn(0, w - 1)
                    var vig = 1f - vk * (1f - (1f - sm(0.8f, 1f, abs(ux))) * (1f - sm(0.8f, 1f, abs(uy))))
                    if (scan > 0f) vig *= 1f - scan * (0.5f - 0.5f * cos(TAU * sy / per))
                    val k = 1.8f * bloom
                    dst[i] = rgb(al, (rf(s) + max(0f, bl.r[j] - 0.45f) * k * gr) * vig, (gf(s) + max(0f, bl.g[j] - 0.45f) * k * gg) * vig, (bf(s) + max(0f, bl.b[j] - 0.45f) * k * gb) * vig)
                }
            }
        },
        colors = listOf(col("glow", "Bloom color", 0xFFFFFFFF)),
    )
    fx(
        EffectType.DREAMY_HAZE, "Dreamy haze", F,
        "A soft glow, lifted blacks and a pink-blue cast drifting across the picture.",
        listOf(amount("Glow", 0.6f), f("lift", "Lifted blacks", 0f, 1f, 0.5f), size("Glow size", 0.5f), speed("Drift / loop", 0, 4, 1), ang("angle", "Cast turned by", 0f), f("cast", "Cast strength", 0f, 1f, 0.35f)),
        pass {
            val br = max(1, ((0.006f + 0.03f * p("size")) * u).roundToInt()); val lift = 0.04f + 0.2f * p("lift"); val a0 = amt
            val dir = TAU * n * t * (if (sp == 0) 0f else 1f) + 0.8f + Math.toRadians(p("angle").toDouble()).toFloat(); val cast = p("cast")
            val ax = cos(dir); val ay = sin(dir)
            val pk = col("pink"); val bu = col("blue")
            val pr = rf(pk); val pg = gf(pk); val pb = bf(pk); val ur = rf(bu); val ug = gf(bu); val ub = bf(bu)
            PassFn { src, dst ->
                val bl = m1Blur(src, br)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val gk = a0 * 0.8f
                    var r = 1f - (1f - rf(s)) * (1f - bl.r[i] * gk); var g = 1f - (1f - gf(s)) * (1f - bl.g[i] * gk); var b = 1f - (1f - bf(s)) * (1f - bl.b[i] * gk)
                    r = lift + r * (1f - lift); g = lift + g * (1f - lift); b = lift + b * (1f - lift)
                    val tk = sm(0.2f, 0.8f, 0.299f * r + 0.587f * g + 0.114f * b)
                    val hz = cl(((x - cx) * ax + (y - cy) * ay) / rad * 0.5f + 0.5f)
                    val ck = 0.5f * tk + 0.5f * hz; val q = cast * a0 + 0.1f
                    val cr = lerp(ur, pr, ck) * q; val cg = lerp(ug, pg, ck) * q; val cb = lerp(ub, pb, ck) * q
                    dst[i] = rgb(al, 1f - (1f - r) * (1f - cr), 1f - (1f - g) * (1f - cg), 1f - (1f - b) * (1f - cb))
                }
            }
        },
        colors = listOf(col("pink", "Pink", 0xFFFFB0D0), col("blue", "Blue", 0xFF9DB8FF)),
    )
}

/** Photo burst flash now: what the blades do (0 nothing, 1 close, 2 open), how far, and the flash. */
internal fun Gx.burstNow(): FloatArray {
    // (every other shot late: a hand on the button)
    val q = if (i("uneven") == 1) { val v = fr(t * n); val late = 0.45f * hash(step(n), 63); (v - late) / (1f - late) } else fr(t * n)
    val tk = p("take")
    if (q < 0f) return floatArrayOf(0f, 0f, 0f)
    val mode = if (q < tk) 1f else if (q < 2f * tk) 2f else 0f
    return floatArrayOf(mode, if (mode == 1f) q / tk else (q - tk) / tk, if (q >= 2f * tk) amt * exp(-(q - 2f * tk) * p("fade")) else 0f)
}
