package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Filters, part 2: phone-camera and sensor looks (night mode, portrait mode, beauty smoothing, sharpening,
 * grain, hot pixels, banding, dust, lens cap, flash, red eye, bracketing, panorama seam, time-lapse flicker)
 * and retro hardware palettes (Game Boy, NES, C64, ZX Spectrum).
 */

/** Blurred, un-premultiplied color channels (0..1) of a layer. */
private class Rgbf(val r: FloatArray, val g: FloatArray, val b: FloatArray)

private fun Gx.blurRgb(src: IntArray, rad: Int): Rgbf {
    val cnt = w * h
    val pr = FloatArray(cnt); val pg = FloatArray(cnt); val pb = FloatArray(cnt); val pa = FloatArray(cnt)
    for (i in 0 until cnt) {
        val s = src[i]; val a = A(s) / 255f
        pr[i] = rf(s) * a; pg[i] = gf(s) * a; pb[i] = bf(s) * a; pa[i] = a
    }
    val br = Px.blur(pr, w, h, rad); val bg = Px.blur(pg, w, h, rad); val bb = Px.blur(pb, w, h, rad); val ba = Px.blur(pa, w, h, rad)
    for (i in 0 until cnt) {
        val a = ba[i]
        if (a > 1e-4f) { br[i] /= a; bg[i] /= a; bb[i] /= a } else { br[i] = rf(src[i]); bg[i] = gf(src[i]); bb[i] = bf(src[i]) }
    }
    return Rgbf(br, bg, bb)
}

/** Index of the palette color (0xRRGGBB entries) nearest to the given color (0..255 channels). */
private fun nearestIdx(pal: IntArray, r: Int, g: Int, b: Int): Int {
    var best = 0; var bd = Int.MAX_VALUE
    for (k in pal.indices) {
        val p = pal[k]
        val dr = ((p shr 16) and 0xFF) - r; val dg = ((p shr 8) and 0xFF) - g; val db = (p and 0xFF) - b
        val d = 2 * dr * dr + 4 * dg * dg + 3 * db * db
        if (d < bd) { bd = d; best = k }
    }
    return best
}

private val BAYER4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

private val NES_PAL = intArrayOf(
    0x545454, 0x001E74, 0x081090, 0x300088, 0x440064, 0x5C0030, 0x540400, 0x3C1800, 0x202A00, 0x083A00, 0x004000, 0x003C00, 0x00323C, 0x000000,
    0x989698, 0x084CC4, 0x3032EC, 0x5C1EE4, 0x8814B0, 0xA01464, 0x982220, 0x783C00, 0x545A00, 0x287200, 0x087C00, 0x007628, 0x006678,
    0xECEEEC, 0x4C9AEC, 0x787CEC, 0xB062EC, 0xE454EC, 0xEC58B4, 0xEC6A64, 0xD48820, 0xA0AA00, 0x74C400, 0x4CD020, 0x38CC6C, 0x38B4CC, 0x3C3C3C,
    0xA8CCEC, 0xBCBCEC, 0xD4B2EC, 0xECAEEC, 0xECAED4, 0xECB4B0, 0xE4C490, 0xCCD278, 0xB4DE78, 0xA8E290, 0x98E2B4, 0xA0D6E4, 0xA0A2A0,
)
private val C64_PAL = intArrayOf(
    0x000000, 0xFFFFFF, 0x68372B, 0x70A4B2, 0x6F3D86, 0x588D43, 0x352879, 0xB8C76F,
    0x6F4F25, 0x433900, 0x9A6759, 0x444444, 0x6C6C6C, 0x9AD284, 0x6C5EB5, 0x959595,
)
private val ZX_NORMAL = intArrayOf(0x000000, 0x0000D7, 0xD70000, 0xD700D7, 0x00D700, 0x00D7D7, 0xD7D700, 0xD7D7D7)
private val ZX_BRIGHT = intArrayOf(0x000000, 0x0000FF, 0xFF0000, 0xFF00FF, 0x00FF00, 0x00FFFF, 0xFFFF00, 0xFFFFFF)

/** Maps every pixel to the nearest color of [pal] (a lookup table of 5 bits per channel), with an ordered dither. */
private fun Gx.palettePix(pal: IntArray, dither: Float, mix: Float): PixFn {
    val cell = 1 + (p("size") * 0.02f * u).toInt(); val bright = p("bright") * 90f; val satK = p("sat"); val adj = bright != 0f || satK != 1f
    val lut = IntArray(32768)
    for (i in 0 until 32768) {
        val r = (((i shr 10) and 31) * 255 + 15) / 31; val g = (((i shr 5) and 31) * 255 + 15) / 31; val b = ((i and 31) * 255 + 15) / 31
        lut[i] = pal[nearestIdx(pal, r, g, b)]
    }
    val dAmp = dither * 56f
    return PixFn { c, x, y ->
        val d = if (dAmp > 0f) ((BAYER4[(Math.floorDiv(y, cell) and 3) * 4 + (Math.floorDiv(x, cell) and 3)] + 0.5f) / 16f - 0.5f) * dAmp else 0f
        var r0 = R(c).toFloat(); var g0 = G(c).toFloat(); var b0 = B(c).toFloat()
        if (adj) { val l = lum(c) * 255f; r0 = l + (r0 - l) * satK + bright; g0 = l + (g0 - l) * satK + bright; b0 = l + (b0 - l) * satK + bright }
        val r = ((r0 + d).toInt().coerceIn(0, 255) * 31 + 127) / 255
        val g = ((g0 + d).toInt().coerceIn(0, 255) * 31 + 127) / 255
        val b = ((b0 + d).toInt().coerceIn(0, 255) * 31 + 127) / 255
        val q = lut[(r shl 10) or (g shl 5) or b]
        if (mix >= 0.999f) (c and 0xFF000000.toInt()) or q else mixRgb(c, 0xFF000000.toInt() or q, mix)
    }
}

/** A coarse LCD: blocks of [cell] px take one of the colors of [pal] (dark to light), with a pixel grid and ghosting. */
private fun Gx.lcdPass(pal: IntArray, cell: Int, grid: Float, ghost: Float, contrast: Float, bright: Float, dither: Float, invert: Boolean): PassFn {
    val np = pal.size
    val gridCol = pal[0]
    return PassFn { src, dst ->
        val cw = (w + cell - 1) / cell; val ch = (h + cell - 1) / cell
        for (cyi in 0 until ch) for (cxi in 0 until cw) {
            val x0 = cxi * cell; val y0 = cyi * cell
            val avg = blockAvg(src, x0, y0, cell)
            val al = A(avg)
            if (al <= 8) continue
            var v = lum(avg)
            if (ghost > 0f && cxi > 0) {
                val pv = blockAvg(src, x0 - cell, y0, cell)
                if (A(pv) > 8) v = v * (1f - ghost * 0.5f) + lum(pv) * ghost * 0.5f
            }
            v = 0.5f + (v - 0.5f) * (1f + contrast * 1.5f) + bright
            if (dither > 0f) v += ((BAYER4[(cyi and 3) * 4 + (cxi and 3)] + 0.5f) / 16f - 0.5f) * dither
            v = cl(v)
            if (invert) v = 1f - v
            val base = pal[min(np - 1, (v * np).toInt())]
            for (yy in y0 until min(h, y0 + cell)) for (xx in x0 until min(w, x0 + cell)) {
                val edge = cell >= 3 && (xx == x0 || yy == y0)
                val c = if (edge && grid > 0f) mixRgb(base, gridCol, grid * 0.6f) else base
                dst[yy * w + xx] = withA(c, al)
            }
        }
    }
}

/** Blocks of [cw0] × [ch0] px with two colors each (ink and paper) from the Spectrum's two palettes. */
private fun Gx.zxPass(cw0: Int, ch0: Int, mixK: Float, brightK: Float, dither: Float): PassFn = PassFn { src, dst ->
    val cw = (w + cw0 - 1) / cw0; val ch = (h + ch0 - 1) / ch0
    val stx = max(1, cw0 / 8); val sty = max(1, ch0 / 8)
    for (cyi in 0 until ch) for (cxi in 0 until cw) {
        val x0 = cxi * cw0; val y0 = cyi * ch0
        val x1 = min(w, x0 + cw0); val y1 = min(h, y0 + ch0)
        var sl = 0f; var cnt = 0; var mx = 0f
        var yy = y0
        while (yy < y1) {
            var xx = x0
            while (xx < x1) {
                val s = src[yy * w + xx]
                if (A(s) >= 8) { val l = lum(s); sl += l; cnt++; if (l > mx) mx = l }
                xx += stx
            }
            yy += sty
        }
        if (cnt == 0) continue
        val ml = sl / cnt
        var dr = 0f; var dg = 0f; var db = 0f; var dn = 0
        var hr = 0f; var hg = 0f; var hb = 0f; var hn = 0
        yy = y0
        while (yy < y1) {
            var xx = x0
            while (xx < x1) {
                val s = src[yy * w + xx]
                if (A(s) >= 8) {
                    if (lum(s) < ml) { dr += R(s); dg += G(s); db += B(s); dn++ } else { hr += R(s); hg += G(s); hb += B(s); hn++ }
                }
                xx += stx
            }
            yy += sty
        }
        if (dn == 0) { dr = hr; dg = hg; db = hb; dn = hn }
        if (hn == 0) { hr = dr; hg = dg; hb = db; hn = dn }
        val pal = if (mx > 1.05f - brightK * 0.6f) ZX_BRIGHT else ZX_NORMAL
        val inkI = nearestIdx(pal, (dr / dn).toInt(), (dg / dn).toInt(), (db / dn).toInt())
        val papI = nearestIdx(pal, (hr / hn).toInt(), (hg / hn).toInt(), (hb / hn).toInt())
        val ink = pal[inkI]; val pap = pal[papI]
        val ir = (ink shr 16) and 0xFF; val ig = (ink shr 8) and 0xFF; val ib = ink and 0xFF
        val pr = (pap shr 16) and 0xFF; val pg = (pap shr 8) and 0xFF; val pb = pap and 0xFF
        val dk = dither * ((ir - pr) * (ir - pr) + (ig - pg) * (ig - pg) + (ib - pb) * (ib - pb))
        for (y in y0 until y1) for (x in x0 until x1) {
            val s = src[y * w + x]
            if (A(s) == 0) continue
            val r0 = R(s); val g0 = G(s); val b0 = B(s)
            val di = (r0 - ir) * (r0 - ir) + (g0 - ig) * (g0 - ig) + (b0 - ib) * (b0 - ib)
            val dp = (r0 - pr) * (r0 - pr) + (g0 - pg) * (g0 - pg) + (b0 - pb) * (b0 - pb)
            val off = if (dither > 0f) ((BAYER4[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f - 0.5f) * dk else 0f
            dst[y * w + x] = mixRgb(s, 0xFF000000.toInt() or (if (di < dp + off) ink else pap), mixK)
        }
    }
}

/** How far (1 = at its edge) a point is out of the portrait's subject: an oval, a box, or a head on shoulders. */
private fun subjectDist(shape: Int, dx: Float, dy: Float): Float = when (shape) {
    1 -> max(abs(dx), abs(dy))
    2 -> {
        val hx = dx / 0.55f; val hy = (dy + 0.45f) / 0.55f; val sy = (dy - 1f) / 0.95f
        min(sqrt(hx * hx + hy * hy), sqrt(dx * dx + sy * sy))
    }
    else -> sqrt(dx * dx + dy * dy)
}

/** What the burst's shot [k] is: −1 under, 0 normal, 1 over. */
internal fun Gx.burstShot(): Int = when (i("order")) {
    1 -> 1 - step(3 * n) % 3
    2 -> when (step(4 * n) % 4) { 0 -> -1; 2 -> 1; else -> 0 }
    else -> step(3 * n) % 3 - 1
}

/** How much the burst's outer shots change r, g and b. */
internal val F2_TINTS = arrayOf(floatArrayOf(0.12f, 0f, -0.12f), floatArrayOf(0.1f, -0.14f, 0.1f), floatArrayOf(0.14f, -0.08f, -0.08f))

/** Where the lens cap comes from: the four corners, then the middles of the four sides. */
internal fun Gx.capAt(k: Int): FloatArray = when (k) {
    4 -> floatArrayOf(bounds.centerX(), bounds.top); 5 -> floatArrayOf(bounds.centerX(), bounds.bottom)
    6 -> floatArrayOf(bounds.left, bounds.centerY()); 7 -> floatArrayOf(bounds.right, bounds.centerY())
    else -> floatArrayOf(if (k % 2 == 0) bounds.left else bounds.right, if (k < 2) bounds.top else bounds.bottom)
}

fun GenReg.filter2Fx() {
    val F = EffectGroup.FILTER

    // ---- phone camera looks ------------------------------------------------------------------------------
    fx(
        EffectType.NIGHT_MODE_MUSH, "Night mode mush", F,
        "Lifted shadows with smeared detail, like a phone's night mode working too hard.",
        listOf(amount("Strength", 0.7f), f("smear", "Smear", 0f, 1f, 0.5f, TrackHint.WIDTH), f("lift", "Shadow lift", 0f, 1f, 0.6f), f("warm", "Cooler ↔ warmer", -1f, 1f, 0f), f("noise", "Noise left over", 0f, 1f, 0f, TrackHint.NOISE)),
        pass {
            val rd = max(1, ((0.003f + p("smear") * 0.014f) * u).roundToInt())
            val lift = p("lift"); val a0 = amt; val wm = p("warm"); val ns = p("noise") * 0.3f
            PassFn { src, dst ->
                val bl = blurRgb(src, rd)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val k = cl(a0 * (0.35f + 0.65f * (1f - lum(s)))) * 0.9f
                    var r = lerp(rf(s), bl.r[i], k); var g = lerp(gf(s), bl.g[i], k); var b = lerp(bf(s), bl.b[i], k)
                    val l = 0.299f * r + 0.587f * g + 0.114f * b
                    val q = lift * a0 * 0.5f * (1f - l) * (1f - l)
                    r += (1f - r) * q; g += (1f - g) * q; b += (1f - b) * q * 1.05f
                    r += wm * 0.08f; b -= wm * 0.12f
                    if (ns > 0f) { val q2 = ns * (1.2f - l); r += (hash(x / 2, y / 2, 1) - 0.5f) * q2; g += (hash(x / 2, y / 2, 2) - 0.5f) * q2; b += (hash(x / 2, y / 2, 3) - 0.5f) * q2 }
                    dst[i] = rgb(al, r, g, b)
                }
            }
        },
    )
    fx(
        EffectType.PORTRAIT_MODE_FAKE, "Portrait mode cutout", F,
        "Blurs the surroundings around a central subject, with a slightly wrong, wobbly edge.",
        listOf(amount("Blur", 0.7f), size("Subject size", 0.45f), f("err", "Edge error", 0f, 1f, 0.4f), soft(0.3f), seed(), ch("shape", "Subject shape", 0, "Oval", "Box", "Head and shoulders"), b("swap", "Blur the subject instead", false), f("dark", "Darker where blurred", 0f, 1f, 0f)),
        pass {
            val rd = max(1, ((0.006f + amt * 0.03f) * u).roundToInt())
            val rx = max(1f, bounds.width() * (0.12f + 0.4f * p("size"))); val ry = max(1f, bounds.height() * (0.16f + 0.45f * p("size")))
            val err = p("err"); val sf = 0.04f + p("soft") * 0.4f; val sc = max(2f, 0.18f * u); val a0 = amt; val shp = i("shape"); val swap = i("swap") != 0; val dk = p("dark") * 0.7f
            PassFn { src, dst ->
                val bl = blurRgb(src, rd)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val dx = (x - cx) / rx; val dy = (y - cy) / ry
                    val d = subjectDist(shp, dx, dy) + (fbm(x / sc, y / sc, 3) - 0.5f) * err * 0.7f
                    val e = sm(1f - sf, 1f + sf, d); val k0 = if (swap) 1f - e else e; val k = k0 * a0; val f0 = 1f - dk * k0
                    dst[i] = rgb(al, lerp(rf(s), bl.r[i], k) * f0, lerp(gf(s), bl.g[i], k) * f0, lerp(bf(s), bl.b[i], k) * f0)
                }
            }
        },
    )
    fx(
        EffectType.BEAUTY_SMOOTH, "Beauty smoothing", F,
        "Detail-preserving softening that goes a little too far: flat areas turn waxy and glowing, edges stay.",
        listOf(amount("Smoothing", 0.7f), f("over", "Overdo", 0f, 1f, 0.5f), f("glow", "Glow", 0f, 1f, 0.3f), f("rosy", "Rosy skin", 0f, 1f, 0f)),
        pass {
            val over = p("over"); val glow = p("glow"); val a0 = amt
            val rd = max(1, ((0.004f + over * 0.014f) * u).roundToInt())
            val th = 0.04f + over * 0.25f
            val ro = p("rosy") * 0.14f; val gc = col("glowC"); val cr = rf(gc); val cg = gf(gc); val cb = bf(gc)
            PassFn { src, dst ->
                val bl = blurRgb(src, rd)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val bll = 0.299f * bl.r[i] + 0.587f * bl.g[i] + 0.114f * bl.b[i]
                    val keep = sm(th * 0.5f, th * 1.5f, abs(lum(s) - bll))
                    val k = a0 * (1f - keep * (1f - over * 0.6f))
                    val q = glow * a0 * 0.15f
                    val r = lerp(rf(s), bl.r[i], k); val g = lerp(gf(s), bl.g[i], k); val b = lerp(bf(s), bl.b[i], k)
                    dst[i] = rgb(al, r + (cr - r) * q * 1.05f + ro, g + (cg - g) * q - ro * 0.35f, b + (cb - b) * q * 0.9f + ro * 0.2f)
                }
            }
        },
        colors = listOf(col("glowC", "Glow color", 0xFFFFFFFF)),
    )
    fx(
        EffectType.AUTO_SHARPEN_CRUNCH, "Auto sharpen crunch", F,
        "Over-sharpened edges with ringing halos and a crunchy contrast boost.",
        listOf(amount("Sharpen", 0.7f), f("halo", "Halo width", 0f, 1f, 0.4f, TrackHint.WIDTH), f("crunch", "Crunch", 0f, 1f, 0.4f), ch("side", "Halos", 0, "Light and dark", "Only light", "Only dark"), b("luma", "Only the brightness (no color fringes)", false)),
        pass {
            val rd = max(1, ((0.002f + p("halo") * 0.014f) * u).roundToInt())
            val gain = 1f + amt * 5f; val cr = 1f + p("crunch") * 0.7f
            val side = i("side"); val luma = i("luma") != 0
            PassFn { src, dst ->
                val bl = blurRgb(src, rd)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    var dr = rf(s) - bl.r[i]; var dg = gf(s) - bl.g[i]; var db = bf(s) - bl.b[i]
                    if (luma) { val dl = 0.299f * dr + 0.587f * dg + 0.114f * db; dr = dl; dg = dl; db = dl }
                    if (side == 1) { dr = max(0f, dr); dg = max(0f, dg); db = max(0f, db) } else if (side == 2) { dr = min(0f, dr); dg = min(0f, dg); db = min(0f, db) }
                    val r = rf(s) + dr * gain; val g = gf(s) + dg * gain; val b = bf(s) + db * gain
                    dst[i] = rgb(al, 0.5f + (r - 0.5f) * cr, 0.5f + (g - 0.5f) * cr, 0.5f + (b - 0.5f) * cr)
                }
            }
        },
    )
    fx(
        EffectType.DIGITAL_MUSH, "Digital zoom mush", F,
        "Watercolor-like smearing with flat paint-patch colors, as if zoomed past the sensor's limit (Wobbles: the smear slowly crawls).",
        listOf(amount("Mush", 0.7f), size("Blob size", 0.4f), n("levels", "Paint levels", 2, 16, 6, TrackHint.PLAIN), speed("Wobbles / loop", 0, 6, 1), seed(), ch("dir", "Smears", 0, "All ways", "Sideways", "Up and down"), f("sat", "Saturation", 0f, 3f, 1f)),
        pass {
            val rd = max(1, ((0.003f + p("size") * 0.012f) * u).roundToInt())
            val lv = i("levels").coerceAtLeast(2); val inv = 1f / (lv - 1)
            val sc = max(2f, (0.02f + p("size") * 0.08f) * u); val dsp = (0.01f + amt * 0.03f) * u
            val anim = sp != 0; val a0 = amt; val dir = i("dir"); val sat = p("sat")
            val dsx = if (dir == 2) 0f else dsp; val dsy = if (dir == 1) 0f else dsp
            PassFn { src, dst ->
                val bl = blurRgb(src, rd)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val nx = if (anim) loopNoise(x / sc, y / sc, n, 1.5f, 1) else noise(x / sc, y / sc, 1)
                    val ny = if (anim) loopNoise(x / sc, y / sc, n, 1.5f, 2) else noise(x / sc, y / sc, 2)
                    val sx = (x + (nx - 0.5f) * 2f * dsx).roundToInt().coerceIn(0, w - 1)
                    val sy = (y + (ny - 0.5f) * 2f * dsy).roundToInt().coerceIn(0, h - 1)
                    var j = sy * w + sx
                    if (A(src[j]) == 0) j = i
                    val q = a0 * 0.8f
                    var r = lerp(bl.r[j], Math.round(bl.r[j] * (lv - 1)) * inv, q)
                    var g = lerp(bl.g[j], Math.round(bl.g[j] * (lv - 1)) * inv, q)
                    var b = lerp(bl.b[j], Math.round(bl.b[j] * (lv - 1)) * inv, q)
                    if (sat != 1f) { val l = 0.299f * r + 0.587f * g + 0.114f * b; r = l + (r - l) * sat; g = l + (g - l) * sat; b = l + (b - l) * sat }
                    dst[i] = rgb(al, lerp(rf(s), r, a0), lerp(gf(s), g, a0), lerp(bf(s), b, a0))
                }
            }
        },
    )

    // ---- sensor flaws ---------------------------------------------------------------------------------------
    fx(
        EffectType.LOW_LIGHT_GRAIN, "Low light grain", F,
        "Colored sensor noise concentrated in the dark parts (Refresh: the grain changes that many times per loop, 0 = frozen).",
        listOf(amount("Strength", 0.6f), size("Grain size", 0.3f), f("color", "Color noise", 0f, 1f, 0.6f), speed("Refresh / loop", 0, 24, 12), seed(), f("bright", "In bright parts too", 0f, 1f, 0f), ch("shape", "Grain shape", 0, "Squares", "Lying streaks", "Standing streaks")),
        recolor {
            val cell = max(1, ((0.0015f + p("size") * 0.008f) * u).toInt())
            val k = if (sp == 0) 0 else step(n)
            val co = p("color"); val a0 = amt; val br = p("bright"); val shp = i("shape")
            val cw = if (shp == 1) cell * 6 else cell; val ch = if (shp == 2) cell * 6 else cell
            PixFn { c, x, y ->
                val gx = x / cw; val gy = y / ch
                val dk = 1f - lum(c); val w0 = a0 * dk * sqrt(dk) * 0.7f; val wgt = w0 + (a0 * 0.7f - w0) * br
                val nl = hash(gx, gy, k * 7 + 1) - 0.5f
                val nr = hash(gx, gy, k * 7 + 2) - 0.5f; val ng = hash(gx, gy, k * 7 + 3) - 0.5f; val nb = hash(gx, gy, k * 7 + 4) - 0.5f
                rgb(A(c), rf(c) + wgt * (nl * (1f - co) + nr * co), gf(c) + wgt * (nl * (1f - co) + ng * co), bf(c) + wgt * (nl * (1f - co) + nb * co))
            }
        },
    )
    fx(
        EffectType.HOT_PIXEL_FIELD, "Hot pixel field", F,
        "Darkens the image and lets a few stuck bright pixels flicker (Flicker: how often they change per loop, 0 = steady).",
        listOf(amount("Darkening", 0.5f), f("density", "Hot pixels", 0f, 1f, 0.3f), size("Pixel size", 0.2f), speed("Flicker / loop", 0, 24, 6), seed(), ch("colors", "Pixel colors", 0, "One color", "Red, green or blue", "Any color"), f("lines", "Dead columns", 0f, 1f, 0f)),
        recolor {
            val cell = max(1, ((0.002f + p("size") * 0.01f) * u).toInt())
            val k = if (sp == 0) 0 else step(n)
            val dens = p("density") * 0.012f; val dark = 1f - amt * 0.7f; val hot = col("hot"); val cm = i("colors"); val ln = p("lines") * 0.12f
            PixFn { c, x, y ->
                val gx = x / cell; val gy = y / cell
                val dl = if (ln > 0f && hash(gx, 0, 7) < ln) dark * 0.12f else dark
                val base = rgb(A(c), rf(c) * dl, gf(c) * dl, bf(c) * dl)
                if (hash(gx, gy, 0) < dens) {
                    val br = if (sp == 0) 1f else 0.3f + 0.7f * hash(gx, gy, 10 + k)
                    val on = if (sp == 0) 1f else if (hash(gx, gy, 20 + k) > 0.8f) 0.15f else 1f
                    val hc = when (cm) { 1 -> fromHsv((hash(gx, gy, 5) * 3f).toInt() / 3f, 0.95f, 1f); 2 -> fromHsv(hash(gx, gy, 5), 0.9f, 1f); else -> hot }
                    mixRgb(base, hc, br * on)
                } else base
            }
        },
        colors = listOf(col("hot", "Hot pixel", 0xFFFFF4F0)),
    )
    fx(
        EffectType.ROLLING_BANDING, "Rolling banding", F,
        "Slow dark horizontal bands that roll through the picture, like a screen filmed at the wrong shutter speed.",
        listOf(amount("Darkness", 0.6f), n("bands", "Bands", 1, 12, 4, TrackHint.PLAIN), speed("Rolls / loop", -6, 6, 1), soft(0.5f), f("tilt", "Tilt", -1f, 1f, 0f), ch("dir", "Bands", 0, "Level", "Upright")),
        recolor {
            val bn = i("bands"); val bh = max(1f, bounds.height()); val bw = max(1f, bounds.width()); val top = bounds.top; val left = bounds.left
            val e = 0.02f + p("soft") * 0.48f; val tilt = p("tilt"); val a0 = amt; val ph = sp * t; val up = i("dir") == 1
            val bc = col("band"); val br = rf(bc); val bg = gf(bc); val bb = bf(bc)
            PixFn { c, x, y ->
                val v = if (up) (x - left) / bw * bn - ph + (y - top) / bh * tilt else (y - top) / bh * bn - ph + (x - left) / bw * tilt
                val b = 0.5f + 0.5f * cos(TAU * v)
                val dk = sm(0.5f - e, 0.5f + e, b)
                val f = 1f - a0 * dk * 0.85f
                rgb(A(c), rf(c) * f + br * (1f - f), gf(c) * f + bg * (1f - f), bf(c) * f + bb * (1f - f))
            }
        },
        colors = listOf(col("band", "Band color", 0xFF000000)),
    )
    fx(
        EffectType.SENSOR_DUST, "Sensor dust spots", F,
        "Soft dark blobs that hold their position and show up mostly in the bright areas.",
        listOf(amount("Visibility", 0.6f), n("count", "Spots", 1, 30, 10, TrackHint.PLAIN), size("Spot size", 0.3f), soft(0.6f), seed(), ch("kind", "Dust", 0, "Round spots", "Rings", "Fibers")),
        recolor {
            val cnt = i("count").coerceIn(1, 30)
            val sx = FloatArray(cnt); val sy = FloatArray(cnt); val sr = FloatArray(cnt); val sd = FloatArray(cnt)
            for (k in 0 until cnt) {
                sx[k] = bounds.left + hash(k, 1) * bounds.width(); sy[k] = bounds.top + hash(k, 2) * bounds.height()
                sr[k] = max(2f, u * (0.01f + p("size") * 0.05f) * (0.4f + 0.6f * hash(k, 3))); sd[k] = 0.4f + 0.6f * hash(k, 4)
            }
            val inner = 1f - p("soft") * 0.9f; val a0 = amt; val kind = i("kind")
            val sc = FloatArray(cnt) { cos(PIF * hash(it, 5)) }; val ss = FloatArray(cnt) { sin(PIF * hash(it, 5)) }
            val dc = col("dust"); val cr = rf(dc); val cg = gf(dc); val cb = bf(dc)
            PixFn { c, x, y ->
                var dk = 0f
                for (k in 0 until cnt) {
                    val dx = x - sx[k]; val dy = y - sy[k]; val lim = sr[k] * 1.1f
                    if (dx * dx + dy * dy < lim * lim) {
                        val d = if (kind == 2) {
                            val qx = dx * sc[k] + dy * ss[k]; val qy = (dy * sc[k] - dx * ss[k]) * 6f
                            sqrt(qx * qx + qy * qy) / sr[k]
                        } else sqrt(dx * dx + dy * dy) / sr[k]
                        var v = (1f - sm(inner, 1.05f, d)) * sd[k]
                        if (kind == 1) v *= sm(0.3f, 0.75f, d) * 1.6f
                        if (v > dk) dk = v
                    }
                }
                if (dk > 1f) dk = 1f
                if (dk <= 0f) c else {
                    val f = 1f - a0 * dk * (0.25f + 0.75f * lum(c))
                    rgb(A(c), rf(c) * f + cr * (1f - f), gf(c) * f + cg * (1f - f), bf(c) * f + cb * (1f - f))
                }
            }
        },
        colors = listOf(col("dust", "Dust color", 0xFF000000)),
    )
    fx(
        EffectType.LENS_CAP_PEEK, "Lens cap peek", F,
        "A dark arc creeps in from a corner as the lens cap slips, then slides away (Slips: times per loop, 0 = parked).",
        listOf(
            amount("Darkness", 0.95f), size("Coverage", 0.5f), ch("corner", "Comes from", 0, "Top left", "Top right", "Bottom left", "Bottom right", "Above", "Below", "The left", "The right"),
            soft(0.3f), speed("Slips / loop", 0, 4, 1),
        ),
        recolor {
            val from = capAt(i("corner")); val px = from[0]; val py = from[1]
            val cc = col("cap"); val cr = rf(cc); val cg = gf(cc); val cb = bf(cc)
            val diag = sqrt(bounds.width() * bounds.width() + bounds.height() * bounds.height())
            val rr = diag * (0.15f + p("size") * 0.85f) * (if (sp == 0) 1f else pulse(n))
            if (rr < 1f) null else {
                val e = max(1f, rr * (0.02f + p("soft") * 0.3f)); val a0 = amt
                PixFn { c, x, y ->
                    val dx = x - px; val dy = y - py
                    val cover = 1f - sm(rr - e, rr + e, sqrt(dx * dx + dy * dy))
                    if (cover <= 0f) c else rgb(A(c), rf(c) * (1f - cover * a0) + cr * cover * a0, gf(c) * (1f - cover * a0) + cg * cover * a0, bf(c) * (1f - cover * a0) + cb * cover * a0)
                }
            }
        },
        colors = listOf(col("cap", "Cap color", 0xFF000000)),
    )
    fx(
        EffectType.FLASH_FALLOFF, "Flash falloff", F,
        "A direct flash: bright, washed center and a dark, flat background (Flashes: pops per loop, 0 = steady).",
        listOf(amount("Strength", 0.7f), size("Flash radius", 0.4f), f("bg", "Background dark", 0f, 1f, 0.6f), speed("Flashes / loop", 0, 6, 0), ch("timing", "Flash", 0, "Swells", "Pops").copy(visible = { k -> Math.round(k("speed")) != 0 })),
        recolor {
            val r0 = max(1f, rad * (0.4f + p("size") * 1.2f)); val inv = 1f / (r0 * r0)
            val fl = if (sp == 0) 1f else if (i("timing") == 1) flashPop(fr(n * t)) else pulse(n)
            val fc = col("flash"); val cr = rf(fc) - 1f; val cg = gf(fc) - 1f; val cb = bf(fc) - 1f; val a0 = amt * fl; val bgk = p("bg")
            PixFn { c, x, y ->
                val dx = x - cx; val dy = y - cy
                val fall = exp(-(dx * dx + dy * dy) * inv * 1.5f)
                val gain = lerp(1f - bgk * a0 * 0.8f, 1f + 0.5f * a0, fall)
                val flat = (1f - fall) * a0 * 0.5f; val l = lum(c)
                val ck = fall * a0
                rgb(A(c), lerp(rf(c), l, flat) * gain * (1f + cr * ck), lerp(gf(c), l, flat) * gain * (1f + cg * ck), lerp(bf(c), l, flat) * gain * (1f + 0.04f * fall) * (1f + cb * ck))
            }
        },
        colors = listOf(col("flash", "Flash color", 0xFFFFFFFF)),
    )
    fx(
        EffectType.RED_EYE_FLASH, "Red eye flash", F,
        "Small bright red reflections pop in the lightest round spots (Flashes: pops per loop, 0 = steady).",
        listOf(amount("Strength", 0.8f), f("thresh", "Threshold", 0f, 1f, 0.5f), size("Eye size", 0.3f), speed("Flashes / loop", 0, 6, 0), f("floor", "Only where brighter than", 0f, 0.8f, 0.35f), ch("timing", "Flash", 0, "Swells", "Pops").copy(visible = { k -> Math.round(k("speed")) != 0 })),
        pass {
            val r1 = max(1, ((0.003f + p("size") * 0.012f) * u).roundToInt()); val r2 = r1 * 3
            val thr = 0.02f + p("thresh") * 0.2f; val fl = if (sp == 0) 1f else if (i("timing") == 1) flashPop(fr(n * t)) else pulse(n); val a0 = amt * fl
            val red = col("red"); val lo = p("floor"); val hi = lo + 0.35f
            PassFn { src, dst ->
                val l = Px.lums(src, true)
                val small = Px.blur(l, w, h, r1); val large = Px.blur(l, w, h, r2)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) continue
                    val e = cl((small[i] - large[i] - thr * 0.5f) * 6f) * sm(lo, hi, small[i]) * a0
                    if (e <= 0f) { dst[i] = s; continue }
                    val m = mixRgb(s, red, e)
                    dst[i] = rgb(al, rf(m) + e * 0.15f, gf(m), bf(m))
                }
            }
        },
        colors = listOf(col("red", "Eye color", 0xFFFF1A1A)),
    )
    fx(
        EffectType.BURST_TINT, "Burst mode tint", F,
        "Exposure steps through under, normal and over, like bracketing, with a cool or warm tint on the outer shots.",
        listOf(f("stops", "Stops", 0f, 3f, 1f), f("tint", "Tint", 0f, 1f, 0.5f), speed("Brackets / loop", 1, 8, 1), ch("order", "Order", 0, "Under, normal, over", "Over, normal, under", "Up and back down"), ch("colors", "Tint colors", 0, "Cool / warm", "Green / magenta", "Cyan / red")),
        recolor {
            val ph = burstShot()
            val gain = Math.pow(2.0, (ph * p("stops")).toDouble()).toFloat()
            val tk = F2_TINTS[i("colors").coerceIn(0, 2)]
            val tr = 1f + tk[0] * p("tint") * ph; val tg = 1f + tk[1] * p("tint") * ph; val tb = 1f + tk[2] * p("tint") * ph
            PixFn { c, _, _ -> rgb(A(c), rf(c) * gain * tr, gf(c) * gain * tg, bf(c) * gain * tb) }
        },
    )
    fx(
        EffectType.PANORAMA_SEAM, "Panorama seam", F,
        "A vertical stitched seam: the right side sits slightly off and a little brighter or darker (Drift: the mismatch breathes).",
        listOf(f("seam", "Seam position", 0f, 1f, 0.5f), f("offset", "Offset mismatch", 0f, 1f, 0.4f), f("expo", "Exposure mismatch", 0f, 1f, 0.4f), speed("Drift / loop", 0, 4, 0), ch("dir", "Seam", 0, "Upright", "Level"), b("line", "Dark line at the seam", true)),
        warp {
            val lvl = i("dir") == 1; val ld = if (i("line") != 0) 0.15f else 0f
            val sx = if (lvl) bounds.top + bounds.height() * p("seam") else bounds.left + bounds.width() * p("seam")
            val k = if (sp == 0) 1f else pulse(n)
            val d1 = p("offset") * u * 0.01f * k; val d2 = p("offset") * u * 0.04f * k
            val dx = if (lvl) d2 else d1; val dy = if (lvl) d1 else d2
            val lt = p("expo") * 0.25f * k; val lw = max(1f, u * 0.0025f)
            WarpFn { x, y, o ->
                val q = if (lvl) y else x
                if (q > sx) { o[0] = x - dx; o[1] = y - dy; o[3] = lt * 0.5f } else o[3] = -lt * 0.5f
                if (abs(q - sx) < lw) o[3] -= ld
            }
        },
    )
    fx(
        EffectType.TIMELAPSE_FLICKER, "Time-lapse flicker", F,
        "Rapid unevenness in exposure from frame to frame, with a top-to-bottom tilt that changes too.",
        listOf(amount("Flicker", 0.5f), speed("Frames / loop", 2, 48, 12), f("tilt", "Uneven top/bottom", 0f, 1f, 0.4f), seed(), ch("dir", "Uneven across", 0, "Top and bottom", "Left and right"), f("color", "Color flicker", 0f, 1f, 0.1f)),
        recolor {
            val k = step(n)
            val g0 = 1f + amt * (hash(k, 1) - 0.5f) * 1.4f; val t0 = (hash(k, 2) - 0.5f) * 2f * p("tilt") * amt
            val tw = (hash(k, 3) - 0.5f) * p("color") * amt
            val top = bounds.top; val bh = max(1f, bounds.height()); val side = i("dir") == 1; val left = bounds.left; val bw = max(1f, bounds.width())
            PixFn { c, x, y ->
                val g = max(0f, g0 + t0 * ((if (side) (x - left) / bw else (y - top) / bh) - 0.5f) * 2f)
                rgb(A(c), rf(c) * g * (1f + tw), gf(c) * g, bf(c) * g * (1f - tw))
            }
        },
    )

    // ---- retro hardware ---------------------------------------------------------------------------------------
    fx(
        EffectType.GB_GREEN, "Game Boy green", F,
        "Four greens, a coarse LCD grid and a faint ghosting trail.",
        listOf(size("Pixel size", 0.3f), f("grid", "Pixel grid", 0f, 1f, 0.5f), f("ghost", "Ghosting", 0f, 1f, 0.4f), f("contrast", "Contrast", 0f, 1f, 0.5f), f("bright", "Brightness", -1f, 1f, 0f), f("dither", "Dither", 0f, 1f, 0f), b("invert", "Inverted", false)),
        pass {
            val cell = max(2, ((0.004f + p("size") * 0.02f) * u).toInt())
            lcdPass(intArrayOf(col("c0"), col("c1"), col("c2"), col("c3")), cell, p("grid"), p("ghost"), p("contrast"), p("bright") * 0.4f, p("dither") * 0.3f, i("invert") != 0)
        },
        colors = listOf(col("c0", "Darkest", 0xFF0F380F), col("c1", "Dark", 0xFF306230), col("c2", "Light", 0xFF8BAC0F), col("c3", "Lightest", 0xFF9BBC0F)),
    )
    fx(
        EffectType.GB_POCKET, "Game Boy Pocket gray", F,
        "Four neutral grays with a cleaner, sharper LCD feel.",
        listOf(size("Pixel size", 0.25f), f("grid", "Pixel grid", 0f, 1f, 0.25f), f("ghost", "Ghosting", 0f, 1f, 0.1f), f("contrast", "Contrast", 0f, 1f, 0.5f), f("bright", "Brightness", -1f, 1f, 0f), f("dither", "Dither", 0f, 1f, 0f), b("invert", "Inverted", false)),
        pass {
            val cell = max(2, ((0.003f + p("size") * 0.02f) * u).toInt())
            lcdPass(intArrayOf(col("c0"), col("c1"), col("c2"), col("c3")), cell, p("grid"), p("ghost"), p("contrast"), p("bright") * 0.4f, p("dither") * 0.3f, i("invert") != 0)
        },
        colors = listOf(col("c0", "Darkest", 0xFF1A1C1A), col("c1", "Dark", 0xFF565A56), col("c2", "Light", 0xFFA2A6A0), col("c3", "Lightest", 0xFFE8ECE6)),
    )
    fx(
        EffectType.NES_PALETTE, "NES palette", F,
        "Snaps every color to an NES-like palette, with optional ordered dithering.",
        listOf(amount("Strength", 1f), f("dither", "Dither", 0f, 1f, 0.4f), size("Dither size", 0f), f("bright", "Brightness", -1f, 1f, 0f), f("sat", "Saturation first", 0f, 3f, 1f)),
        recolor { palettePix(NES_PAL, p("dither"), amt) },
    )
    fx(
        EffectType.C64_PALETTE, "C64 palette", F,
        "The distinctive muddy 16 colors of the early home computer, with optional ordered dithering.",
        listOf(amount("Strength", 1f), f("dither", "Dither", 0f, 1f, 0.5f), size("Dither size", 0f), f("bright", "Brightness", -1f, 1f, 0f), f("sat", "Saturation first", 0f, 3f, 1f)),
        recolor { palettePix(C64_PAL, p("dither"), amt) },
    )
    fx(
        EffectType.ZX_CLASH, "ZX Spectrum clash", F,
        "Only two colors per block, with the bright flag bleeding across the whole block.",
        listOf(amount("Strength", 0.95f), size("Block size", 0.3f), f("bright", "Bright flag", 0f, 1f, 0.6f), ch("shape", "Block shape", 0, "Square", "Wide", "Tall"), f("dither", "Dither", 0f, 1f, 0f)),
        pass {
            val cell = max(2, ((0.006f + p("size") * 0.03f) * u).toInt())
            zxPass(if (i("shape") == 1) cell * 2 else cell, if (i("shape") == 2) cell * 2 else cell, amt, p("bright"), p("dither"))
        },
    )
}
