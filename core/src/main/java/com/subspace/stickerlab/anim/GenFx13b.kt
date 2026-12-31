package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// NativePass ids (keep in step with passes_13b.rs)
private const val NP_WATERLINE = 501
private const val NP_FLY_EYE = 502
private const val NP_ZEBRA_STRIPES = 503
private const val NP_SPLIT_PRISM = 504
private const val NP_HIGH_ISO = 505
private const val NP_FILMED_SCREEN = 506
private const val NP_TEARY_EYES = 507
private const val NP_MIGRAINE_AURA = 508
private const val NP_VR_VIEW = 509
private const val NP_CRYSTAL_BALL = 510
private const val NP_FLY_SCREEN = 511
private const val NP_SPLIT_DIOPTER = 512
private const val NP_POLARIZER = 513
private const val NP_SCREEN_GLARE = 514
private const val NP_SMUDGED_SCREEN = 515

private fun b13Int(b: Boolean) = if (b) 1 else 0

/*
 * The thirteenth set, part b (25): lens & film (the Screen space tab): what the lens, the eye or the
 * screen in between does to the view. Helpers in GenFx12a.kt. CPU only.
 */

/** [src] blurred: the average colors of [s] px cells, spread back bilinearly. */
private fun Gx.b13Blur(src: IntArray, s: Int): IntArray {
    val g = cellGrid(src, s); val out = IntArray(w * h)
    for (y in 0 until h) {
        val fy0 = ((y + 0.5f) / g.s - 0.5f).coerceIn(0f, g.ch - 1f); val iy = fy0.toInt(); val ay = fy0 - iy; val iy1 = min(g.ch - 1, iy + 1)
        for (x in 0 until w) {
            val fx0 = ((x + 0.5f) / g.s - 0.5f).coerceIn(0f, g.cw - 1f); val ix = fx0.toInt(); val ax = fx0 - ix; val ix1 = min(g.cw - 1, ix + 1)
            out[y * w + x] = mix(mix(g.c[iy * g.cw + ix], g.c[iy * g.cw + ix1], ax), mix(g.c[iy1 * g.cw + ix], g.c[iy1 * g.cw + ix1], ax), ay)
        }
    }
    return out
}

/** [col] painted over the straight pixel [s] at opacity [k]. */
private fun Gx.b13Over(s: Int, col: Int, k: Float): Int {
    if (k <= 0f) return s
    val kk = min(1f, k); val sa = A(s) / 255f; val oa = kk + sa * (1f - kk); if (oa <= 0f) return 0
    val f = kk / oa
    return rgb(ink(oa), lerp(rf(s), rf(col), f), lerp(gf(s), gf(col), f), lerp(bf(s), bf(col), f))
}

/** Light [col] added to the straight pixel [s] with strength [k] (also where it is empty). */
private fun Gx.b13Add(s: Int, col: Int, k: Float): Int {
    if (k <= 0.002f) return s
    val a = max(A(s), min(255, (k * 255f).toInt())); if (a == 0) return 0
    val sa = A(s) / 255f; val ia = 255f / a
    return rgb(a, (rf(s) * sa + rf(col) * k) * ia, (gf(s) * sa + gf(col) * k) * ia, (bf(s) * sa + bf(col) * k) * ia)
}

private fun b13Hex(path: Path, x: Float, y: Float, r: Float) {
    path.reset()
    for (k in 0 until 6) {
        val a = TAU * k / 6f + PIF / 6f
        if (k == 0) path.moveTo(x + cos(a) * r, y + sin(a) * r) else path.lineTo(x + cos(a) * r, y + sin(a) * r)
    }
    path.close()
}

fun GenReg.thirteenthFxB() {
    val F = EffectGroup.FILTER
    val black = 0xFF000000.toInt()

    fx(
        EffectType.SHAPED_BOKEH, "Shaped bokeh", F,
        "The bright spots of the picture bloom into soft out-of-focus shapes: hearts, stars, hexagons or circles.",
        listOf(
            amount(def = 0.7f), ch("shape", "Shape", 0, "Hearts", "Stars", "Hexagons", "Circles", "Diamonds", "Rings"),
            f("threshold", "Only bright", 0f, 0.95f, 0.7f, TrackHint.EXPOSURE), size("Shape size", 0.4f), speed("Twinkles", 0, 8, 1),
            ang(label = "Turned", def = 0f), f("white", "Whitened", 0f, 1f, 0.3f, TrackHint.OPACITY)),
        pass {
            if (amt <= 0f) return@pass null
            val th = p("threshold"); val shape = i("shape"); val wh = p("white"); val ta = p("angle"); val cs = max(4, (u * 0.04f).toInt()); val s0 = (0.015f + p("size") * 0.05f) * u
            PassFn { src, dst ->
                val g = cellGrid(src, cs)
                val ov = picture(layers = false) { c, pp ->
                    val path = Path(); val blur = BlurMaskFilter(max(0.5f, s0 * 0.15f), BlurMaskFilter.Blur.NORMAL)
                    for (j in 0 until g.ch) for (ii in 0 until g.cw) {
                        val cc = g.c[j * g.cw + ii]; val v = lum(cc) * A(cc) / 255f
                        if (v <= th) continue
                        val k = (v - th) / max(0.02f, 1f - th)
                        val tw = if (sp == 0) 1f else 0.75f + 0.25f * osc(n, hash(ii, j, 1))
                        val rr = s0 * (0.6f + 0.6f * k) * tw; val x = (ii + 0.5f) * cs; val y = (j + 0.5f) * cs
                        fill(pp, withA(mix(withA(cc, 255), -1, wh), ink(amt * 0.45f * k * tw))); pp.maskFilter = blur
                        if (ta != 0f) { c.save(); c.rotate(ta, x, y) }
                        when (shape) {
                            0 -> { heart(path, x, y, rr * 0.7f); c.drawPath(path, pp) }
                            1 -> { star(path, x, y, rr, 5, 0.45f); c.drawPath(path, pp) }
                            2 -> { b13Hex(path, x, y, rr); c.drawPath(path, pp) }
                            4 -> { path.reset(); path.moveTo(x, y - rr); path.lineTo(x + rr * 0.72f, y); path.lineTo(x, y + rr); path.lineTo(x - rr * 0.72f, y); path.close(); c.drawPath(path, pp) }
                            5 -> { path.reset(); path.addCircle(x, y, rr, Path.Direction.CW); path.addCircle(x, y, rr * 0.6f, Path.Direction.CCW); c.drawPath(path, pp) }
                            else -> c.drawCircle(x, y, rr, pp)
                        }
                        if (ta != 0f) c.restore()
                    }
                }
                for (qi in src.indices) { val o = ov[qi]; dst[qi] = if (A(o) == 0) src[qi] else b13Add(src[qi], o, A(o) / 255f) }
            }
        },
        clip = false,
    )
    fx(
        EffectType.WATERLINE, "Half underwater", F,
        "An over-under shot: below a bobbing waterline the picture turns blue-green, wavy and refracted, with a bright meniscus and drops above.",
        listOf(
            f("level", "Water level", 0f, 1f, 0.55f).down(), amount("Wobble", 0.5f), f("tint", "Tint", 0f, 1f, 0.6f),
            b("drops", "Drops on the lens", true), speed("Bobs / loop", 1, 6, 1), seed(), f("wave", "Wave height", 0f, 4f, 1f, TrackHint.HEIGHT),
        ),
        pass {
            val r = scr(); val wc = col("color"); val tn = p("tint"); val ph = TAU * n * t
            val y0 = r.top + p("level") * r.height(); val amp = u * 0.02f * p("wave"); val wl = u * 0.25f; val ampW = amt * u * 0.01f
            val drops = p("drops") > 0.5f; val dsz = u * 0.05f; val men = max(1f, u * 0.006f); val rim = mix(wc, black, 0.4f)
            NativePass(NP_WATERLINE, intArrayOf(wc, rim, b13Int(drops), seed), floatArrayOf(tn, ph, y0, amp, wl, ampW, dsz, men, r.bottom, r.height())) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x
                    val yl = y0 + sin(x / wl * TAU + ph) * amp + sin(x / wl * TAU * 2.3f - ph * 2f) * amp * 0.3f
                    val dl = y - yl
                    if (dl > 0f) {
                        val sx = x + 0.5f + sin(y / (wl * 0.4f) * TAU + ph) * ampW
                        val sy = y + 0.5f + cos(x / (wl * 0.5f) * TAU + ph) * ampW * 0.6f - dl * 0.08f
                        var s = sample(src, sx, sy)
                        val depth = cl(dl / (r.bottom - y0 + 1f))
                        if (A(s) > 0) s = mixRgb(s, wc, tn * (0.35f + 0.4f * depth))
                        var o = b13Over(s, wc, 0.15f + 0.25f * depth * tn)
                        if (dl < men) o = b13Add(o, -1, 0.7f * (1f - dl / men))
                        dst[qi] = o
                    } else {
                        var o = src[qi]
                        if (dl > -men) o = b13Add(o, -1, 0.5f * (1f + dl / men))
                        if (drops && dl > -r.height() * 0.25f) {
                            val v = vor(x.toFloat(), y.toFloat(), dsz, 3)
                            if (v[2] < 0.35f && v[0] < 0.3f) {
                                val k = v[0] / 0.3f
                                o = b13Add(o, -1, 0.22f * (1f - k))
                                if (k > 0.8f) o = b13Over(o, rim, 0.35f)
                            }
                        }
                        dst[qi] = o
                    }
                }
            }
        },
        colors = listOf(col("color", "Water", 0xFF1E7F9C)), clip = false,
    )
    fx(
        EffectType.SNOW_ON_LENS, "Snow on the lens", F,
        "Snowflakes land on the glass, sit there as little crystals, then melt into drops that slide away.",
        listOf(n("count", "Flakes", 4, 60, 18, TrackHint.PLAIN), size("Flake size", 0.4f), speed("Snowfalls / loop", 1, 4, 1), seed(), lineW(), lineSoft(), n("arms", "Arms", 3, 12, 6, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val s0 = (0.015f + p("size") * 0.04f) * u; val fc = col("color"); val arms = i("arms")
            for (k in 0 until i("count")) {
                val ph = n * t + hash(k, 1); val cyc = floor(ph).toInt() % n; val q = fr(ph)
                val x = r.left + hash(k, cyc, 2) * r.width(); val y = r.top + hash(k, cyc, 3) * r.height()
                val s = s0 * (0.6f + 0.8f * hash(k, cyc, 4)); val rot = hash(k, cyc, 5) * 60f
                val land = sm(0f, 0.06f, q); val melt = sm(0.55f, 0.8f, q); val gone = 1f - sm(0.85f, 1f, q)
                val arm = s * land * (1f - melt)
                if (arm > 0.3f) {
                    stroke(p, withA(fc, ink(0.9f * (1f - melt * 0.5f))), max(1f, s * 0.1f))
                    for (j in 0 until arms) {
                        val a = (rot + j * 360f / arms) * PIF / 180f
                        c.drawLine(x, y, x + cos(a) * arm, y + sin(a) * arm, p)
                        val bx = x + cos(a) * arm * 0.55f; val by = y + sin(a) * arm * 0.55f
                        for (sd in intArrayOf(-1, 1)) { val b2 = a + sd * 0.7f; c.drawLine(bx, by, bx + cos(b2) * arm * 0.3f, by + sin(b2) * arm * 0.3f, p) }
                    }
                }
                if (melt > 0f && gone > 0f) {
                    val dr = s * 0.45f * melt; val yy = y + sm(0.8f, 1f, q) * s * 1.5f
                    fill(p, withA(col("drop"), ink(0.25f * gone))); c.drawCircle(x, yy, dr, p)
                    stroke(p, withA(-1, ink(0.45f * gone)), max(1f, dr * 0.12f)); c.drawArc(x - dr, yy - dr, x + dr, yy + dr, 20f, 120f, false, p)
                    fill(p, withA(-1, ink(0.85f * gone))); c.drawCircle(x - dr * 0.35f, yy - dr * 0.35f, dr * 0.18f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Flakes", 0xFFF4FAFF), col("drop", "Melt drops", 0xFFA8D8FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FILM_SPLICE, "Film splice", F,
        "At the splice the film jumps: a white frame flashes, the picture jolts out of frame and settles, a strip of tape rolls past.",
        listOf(amount("Film tint", 0.3f), f("jump", "Jump", 0f, 1f, 0.5f), b("tape", "Tape mark", true), speed("Splices / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n; val jp = p("jump")
            val dir = if (hash(cyc, 1) < 0.5f) 1f else -1f
            val dy = dir * r.height() * 0.15f * jp * exp(-q * 7f); val dx = u * 0.012f * jp * exp(-q * 12f) * (hash(cyc, 2) - 0.5f)
            c.save(); c.translate(dx, dy)
            lay(c, p, cm = scaleCm(1f + 0.05f * amt, 1f, 1f - 0.1f * amt, 6f * amt))
            val bh = r.height() * 0.035f
            fill(p, 0xFF0A0A0A.toInt())
            if (dy > 0f) c.drawRect(r.left, r.top - bh, r.right, r.top, p) else c.drawRect(r.left, r.bottom, r.right, r.bottom + bh, p)
            c.restore()
            if (p("tape") > 0.5f && q < 0.12f) {
                val ty = r.top + r.height() * (0.25f + 0.5f * hash(cyc, 3)); val th = r.height() * 0.05f
                fill(p, withA(col("color"), 0x50)); c.drawRect(r.left, ty, r.right, ty + th, p)
                stroke(p, 0x90A08040.toInt(), max(1f, u * 0.003f)); c.drawLine(r.left, ty, r.right, ty, p); c.drawLine(r.left, ty + th, r.right, ty + th, p)
            }
            if (q < 0.03f) { fill(p, withA(col("flash"), ink(0.85f * (1f - q / 0.03f)))); c.drawRect(r, p) }
            true
        },
        colors = listOf(col("color", "Tape", 0xFFFFE9A0), col("flash", "Flash", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.THROUGH_GLASS, "Through a window", F,
        "Shot through a window pane: a faint mirrored ghost of the picture on the glass and a diagonal glare streak.",
        listOf(amount("Reflection", 0.35f), f("glare", "Glare", 0f, 1f, 0.5f), speed("Glare drifts", 0, 4, 1), ang("angle", "Glare angle", 30f)),
        draw { c, p ->
            val r = scr()
            lay(c, p, cm = scaleCm(0.94f, 0.98f, 0.97f, 4f))
            if (amt > 0f) {
                val mx = Matrix(); mx.setScale(-1.08f, 1.08f, r.centerX(), r.centerY()); mx.postTranslate(r.width() * 0.06f, -r.height() * 0.03f)
                p.reset(); p.isFilterBitmap = true; p.alpha = ink(amt * 0.45f); p.blendMode = BlendMode.SCREEN
                p.colorFilter = ColorMatrixColorFilter(scaleCm(0.9f, 0.95f, 1.05f))
                ctx.layer.draw(c, mx, p)
            }
            val gl = p("glare")
            if (gl > 0f) {
                val d = hypot(r.width(), r.height()); val bw = r.width() * 0.12f
                val x = r.centerX() + (if (sp == 0) -0.2f else 0.35f * osc(n)) * r.width()
                c.save(); c.rotate(p("angle"), r.centerX(), r.centerY())
                linGrad(p, x - bw, 0f, x + bw, 0f, intArrayOf(0, withA(col("color"), ink(gl * 0.4f)), 0)); p.blendMode = BlendMode.PLUS
                c.drawRect(x - bw, r.centerY() - d, x + bw, r.centerY() + d, p)
                linGrad(p, x + bw * 1.4f, 0f, x + bw * 1.9f, 0f, intArrayOf(0, withA(col("color"), ink(gl * 0.25f)), 0)); p.blendMode = BlendMode.PLUS
                c.drawRect(x + bw * 1.4f, r.centerY() - d, x + bw * 1.9f, r.centerY() + d, p)
                c.restore(); p.shader = null
            }
            true
        },
        colors = listOf(col("color", "Glare", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.FLY_EYE, "Fly's eye", F,
        "Seen through a compound insect eye: hexagon facets, each showing its own tiny copy of the view, dark between them.",
        listOf(size("Facet size", 0.35f), amount("Dark edges", 0.7f), b("amber", "Amber tint", false), speed("Looks around", 0, 4, 1),
            ch("shape", "Facets", 0, "Hexagons", "Squares"), f("zoom", "Size of the copies", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val r = scr(); val cs = max(6f, (0.04f + p("size") * 0.12f) * u); val sq = i("shape") == 1; val rowH = if (sq) cs else cs * 0.866f; val tc = col("tint")
            val k = r.width() / cs * 0.8f / p("zoom"); val sh = if (sp == 0) 0f else osc(n) * r.width() * 0.1f; val amb = p("amber") > 0.5f
            val vx = r.centerX(); val vy = r.centerY()
            nativeIf(!sq && (!amb || (tc and 0xFFFFFF) == 0xFFB040), NP_FLY_EYE, intArrayOf(b13Int(amb)), floatArrayOf(cs, rowH, k, sh, vx, vy, amt)) { src, dst ->
                for (y in 0 until h) {
                    val jr = Math.round(y / rowH)
                    for (x in 0 until w) {
                        var best = 1e9f; var bx = 0f; var by = 0f
                        for (jj in jr - 1..jr + 1) {
                            val off = if (!sq && (jj and 1) == 1) cs / 2f else 0f; val ir = Math.round((x - off) / cs)
                            for (ii in ir - 1..ir + 1) {
                                val ccx = ii * cs + off; val ccy = jj * rowH; val d = (x - ccx) * (x - ccx) + (y - ccy) * (y - ccy)
                                if (d < best) { best = d; bx = ccx; by = ccy }
                            }
                        }
                        val d = (if (sq) max(abs(x - bx), abs(y - by)) else sqrt(best)) / (cs * 0.5f)
                        var s = sample(src, vx + (x - bx) * k + (bx - vx) * 0.5f + sh, vy + (y - by) * k + (by - vy) * 0.5f)
                        if (amb && A(s) > 0) s = mixRgb(s, tc, 0.25f)
                        val dk = sm(0.55f, 1.05f, d) * amt
                        dst[y * w + x] = if (A(s) == 0) (if (dk > 0.01f) withA(black, ink(dk * 0.8f)) else 0) else mixRgb(s, black, dk * 0.85f)
                    }
                }
            }
        },
        clip = false,
        colors = listOf(col("tint", "Tint", 0xFFFFB040)),
    )
    fx(
        EffectType.ZEBRA_STRIPES, "Zebra stripes", F,
        "A camera's exposure warning: crawling diagonal stripes over the parts of the picture that are too bright.",
        listOf(f("threshold", "Above", 0.5f, 1f, 0.85f, TrackHint.EXPOSURE), amount(def = 0.8f), size("Stripe width", 0.3f), speed("Crawls / loop", 0, 8, 2), ang("angle", "Stripe angle", 45f)),
        pass {
            if (amt <= 0f) return@pass null
            val th = p("threshold"); val per = max(4f, (0.01f + p("size") * 0.04f) * u); val mv = sp * t; val sc = col("color")
            // (1, 1) at 45 degrees, exactly
            val deg = p("angle"); val dirX = if (deg == 45f) 1f else cos(deg * PIF / 180f) * 1.4142135f; val dirY = if (deg == 45f) 1f else sin(deg * PIF / 180f) * 1.4142135f
            NativePass(NP_ZEBRA_STRIPES, intArrayOf(sc), floatArrayOf(th, per, mv, amt, dirX, dirY)) { src, dst ->
                for (qi in src.indices) {
                    val s = src[qi]
                    if (A(s) == 0 || lum(s) < th) { dst[qi] = s; continue }
                    val ph = fr(((qi % w) * dirX + (qi / w) * dirY) / per - mv)
                    dst[qi] = if (ph < 0.5f) mixRgb(s, sc, amt) else mixRgb(s, -1, amt * 0.3f)
                }
            }
        },
        colors = listOf(col("color", "Stripes", 0xFF000000)), clip = false,
    )
    fx(
        EffectType.SPLIT_PRISM, "Split-prism focus", F,
        "A rangefinder's focusing screen: in the center circle the top half is shifted against the bottom half until it snaps into focus, ringed by microprisms.",
        listOf(size("Circle size", 0.4f), amount("Out of focus", 0.6f), b("ring", "Microprism ring", true), speed("Focuses / loop", 1, 4, 1), f("x", "Across", 0f, 1f, 0.5f), f("y", "Height", 0f, 1f, 0.5f).down()),
        pass {
            val r = scr(); val mn = min(r.width(), r.height()); val rad = (0.08f + p("size") * 0.2f) * mn
            val ox = r.centerX() + (p("x") - 0.5f) * r.width(); val oy = r.centerY() + (p("y") - 0.5f) * r.height(); val q = fr(n * t)
            val focus = sm(0.3f, 0.45f, q) * (1f - sm(0.75f, 0.9f, q))
            val off = amt * rad * 0.5f * (1f - focus); val ring = p("ring") > 0.5f; val r2 = rad * 1.45f; val mp = max(2f, u * 0.008f)
            val veil = 0xFFE8E4DA.toInt()
            NativePass(NP_SPLIT_PRISM, intArrayOf(b13Int(ring), seed), floatArrayOf(rad, ox, oy, off, r2, mp)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val dx = x + 0.5f - ox; val dy = y + 0.5f - oy; val d = sqrt(dx * dx + dy * dy)
                    var s = when {
                        d < rad -> sample(src, x + 0.5f + (if (dy < 0f) off else -off), y + 0.5f)
                        ring && d < r2 -> {
                            val gx = floor(x / mp).toInt(); val gy = floor(y / mp).toInt()
                            sample(src, x + 0.5f + (hash(gx, gy, 1) - 0.5f) * off * 1.2f, y + 0.5f + (hash(gx, gy, 2) - 0.5f) * off * 1.2f)
                        }
                        else -> src[qi]
                    }
                    s = b13Over(s, veil, 0.07f)
                    val edge = min(abs(d - rad), if (ring) abs(d - r2) else 1e9f)
                    if (edge < 1.2f || (d < rad && abs(dy) < 0.7f)) s = b13Over(s, black, 0.55f)
                    dst[qi] = s
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.HIGH_ISO, "High ISO noise", F,
        "Digital low-light noise: colored speckle and faint banding, mostly in the dark parts, changing all the time.",
        listOf(amount("Noise", 0.6f), f("banding", "Banding", 0f, 1f, 0.4f), size("Grain size", 0.2f), speed("Changes / loop", 1, 24, 12), seed(),
            f("color", "Color noise", 0f, 2f, 1f, TrackHint.SATURATION, "×%.2f"), f("bright", "In bright parts", 0f, 1f, 0.08f, TrackHint.EXPOSURE), ch("bands", "Bands run", 0, "Across", "Down").copy(visible = { k -> k("banding") > 0f })),
        pass {
            if (amt <= 0f) return@pass null
            val fk = step(n) * 7919; val gs = max(1, ((0.002f + p("size") * 0.01f) * u).toInt()); val bd = p("banding"); val ck = p("color"); val br = p("bright"); val down = i("bands") == 1
            nativeIf(ck == 1f && br == 0.08f && !down, NP_HIGH_ISO, intArrayOf(fk, gs, seed), floatArrayOf(bd, amt)) { src, dst ->
                for (y in 0 until h) {
                    val band0 = (hash(y / (gs * 2), fk, 9) - 0.5f) * 0.12f * bd
                    for (x in 0 until w) {
                        val qi = y * w + x; val s = src[qi]
                        if (A(s) == 0) { dst[qi] = s; continue }
                        val band = if (down) (hash(x / (gs * 2), fk, 9) - 0.5f) * 0.12f * bd else band0
                        val l = lum(s); val wd = ((1f - l) * (1f - l) + br) * amt
                        val bx = x / gs; val by = y / gs + fk
                        val ln = (hash(bx, by, 1) - 0.5f) * 0.25f
                        val nr = (hash(bx, by, 2) - 0.5f) * 0.6f * ck; val ng = (hash(bx, by, 3) - 0.5f) * 0.45f * ck; val nb = (hash(bx, by, 4) - 0.5f) * 0.7f * ck
                        dst[qi] = rgb(A(s), rf(s) + (ln + nr + band) * wd, gf(s) + (ln + ng + band) * wd, bf(s) + (ln + nb + band) * wd)
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FILMED_SCREEN, "Filmed screen", F,
        "The view filmed off a monitor: moiré waves, a rolling refresh band, a slight keystone and the shimmer of the pixel grid.",
        listOf(amount("Moiré", 0.5f), f("tilt", "Keystone", 0f, 1f, 0.4f), b("band", "Refresh band", true), size("Pixel grid", 0.3f), speed("Band rolls / loop", 1, 8, 2), f("fine", "Moiré spacing", 0.4f, 4f, 1f)),
        pass {
            val r = scr(); val ks = p("tilt") * 0.08f; val ox = r.centerX(); val oy = r.centerY()
            val ps = max(2f, (0.003f + p("size") * 0.01f) * u); val bh = r.height() * 0.12f
            val bandY = r.top + fr(n * t) * r.height() * 1.3f - r.height() * 0.15f; val band = p("band") > 0.5f
            val f1 = 1f / max(1.5f, u * 0.0125f * p("fine")); val f2 = f1 * 0.93f
            val c1 = cos(0.21f); val s1 = sin(0.21f); val c2 = cos(-0.17f); val s2 = sin(-0.17f); val ph = TAU * t
            NativePass(NP_FILMED_SCREEN, intArrayOf(b13Int(band)), floatArrayOf(ks, ox, oy, ps, bh, bandY, f1, f2, c1, s1, c2, s2, ph, amt, r.height())) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val v = (y - oy) / r.height()
                    val s = sample(src, ox + (x + 0.5f - ox) * (1f + ks * v * 2f), oy + (y + 0.5f - oy) * (1f + ks * 0.3f))
                    if (A(s) == 0) { dst[qi] = 0; continue }
                    val m = cos(TAU * (x * c1 + y * s1) * f1 + ph) * cos(TAU * (x * c2 + y * s2) * f2)
                    var k = 1f + amt * 0.18f * m
                    if (band) { val bd = (y - bandY) / bh; if (bd > -1f && bd < 1f) k *= 1f - 0.18f * (1f - bd * bd) }
                    val sub = floor(x / ps).toInt() % 3; val gr = if (floor(y / ps).toInt() % 3 == 2) 0.88f else 1f
                    val cr = if (sub == 0) 1.12f else 0.94f; val cg = if (sub == 1) 1.12f else 0.94f; val cb = if (sub == 2) 1.12f else 0.94f
                    dst[qi] = rgb(A(s), rf(s) * k * cr * gr, gf(s) * k * cg * gr, bf(s) * k * cb * gr)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.DIGITAL_ZOOM, "Digital zoom", F,
        "The camera zooms in digitally on the element: the picture turns into big blocky pixels, with a zoom readout, then zooms back out.",
        listOf(f("zoom", "Zoom", 1.5f, 8f, 4f), b("readout", "Zoom readout", true), speed("Zooms / loop", 1, 4, 1), lineW(), lineSoft(), f("x", "Zoom across", -1f, 1f, 0f), f("y", "Zoom up / down", -1f, 1f, 0f)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val k = sm(0.05f, 0.35f, q) * (1f - sm(0.65f, 0.95f, q)); val z = lerp(1f, p("zoom"), k)
            val mx = Matrix(); mx.setScale(z, z, cx + p("x") * bounds.width() * 0.5f, cy + p("y") * bounds.height() * 0.5f)
            c.save(); c.clipRect(r)
            p.reset(); p.isFilterBitmap = false; p.isAntiAlias = false; ctx.layer.draw(c, mx, p)
            c.restore()
            if (p("readout") > 0.5f) {
                val mn = min(r.width(), r.height()); val ts = mn * 0.055f; val pad = mn * 0.05f
                lbl(c, p, "x%.1f".format(z), r.right - pad, r.top + pad + ts * 0.5f, ts, -1, Paint.Align.RIGHT)
                val bx0 = r.left + r.width() * 0.3f; val bx1 = r.right - r.width() * 0.3f; val by = r.bottom - pad - ts * 0.5f
                lbl(c, p, "W", bx0 - ts * 0.4f, by, ts * 0.7f, -1, Paint.Align.RIGHT); lbl(c, p, "T", bx1 + ts * 0.4f, by, ts * 0.7f, -1)
                stroke(p, 0xCCFFFFFF.toInt(), max(1f, ts * 0.08f)); c.drawLine(bx0, by, bx1, by, p)
                val zx = lerp(bx0, bx1, (z - 1f) / 7f)
                fill(p, col("color")); c.drawRect(zx - ts * 0.12f, by - ts * 0.35f, zx + ts * 0.12f, by + ts * 0.35f, p)
            }
            true
        },
        colors = listOf(col("color", "Zoom marker", 0xFFFFD23F)), clip = false,
    )
    fx(
        EffectType.NEARSIGHTED, "No glasses", F,
        "Everything is a blur until a pair of glasses slides up into view: inside the lenses it is sharp. Then they slide away again.",
        listOf(amount("Blur", 0.6f), size("Lens size", 0.5f), speed("Glasses on / loop", 1, 4, 1), lineW(), lineSoft(), ch("shape", "Glasses", 0, "Rounded", "Round", "Square")),
        draw { c, p ->
            val r = scr(); val bl = fx.blurred(ctx.layer, max(2f, (0.01f + amt * 0.05f) * u), true, true)
            p.reset(); p.isFilterBitmap = true; bl.draw(c, 0f, 0f, p)
            val q = fr(n * t); val k = sm(0.1f, 0.3f, q) * (1f - sm(0.7f, 0.9f, q)); if (k <= 0.001f) return@draw true
            val lw = r.width() * (0.22f + 0.2f * p("size")); val lh = lw * 0.72f; val gap = lw * 0.18f
            val gy = lerp(r.bottom + lh, r.centerY(), k)
            val lx = r.centerX() - gap / 2f - lw / 2f; val rx = r.centerX() + gap / 2f + lw / 2f
            val lens = Path().apply {
                val shape = i("shape")
                for (mid in floatArrayOf(lx, rx)) {
                    val box = RectF(mid - lw / 2f, gy - lh / 2f, mid + lw / 2f, gy + lh / 2f)
                    if (shape == 1) addOval(box, Path.Direction.CW)
                    else { val round = lh * (if (shape == 2) 0.08f else 0.45f); addRoundRect(box, round, round, Path.Direction.CW) }
                }
            }
            c.save(); c.clipPath(lens); lay(c, p)
            linGrad(p, lx - lw / 2f, gy - lh / 2f, rx + lw / 2f, gy + lh / 2f, intArrayOf(0x28FFFFFF, 0, 0x18FFFFFF)); c.drawRect(r, p); p.shader = null
            c.restore()
            stroke(p, col("color"), lw * 0.07f); c.drawPath(lens, p)
            c.drawLine(lx + lw / 2f, gy - lh * 0.2f, rx - lw / 2f, gy - lh * 0.2f, p)
            c.drawLine(lx - lw / 2f, gy - lh * 0.25f, r.left - lw, gy - lh * 0.4f, p); c.drawLine(rx + lw / 2f, gy - lh * 0.25f, r.right + lw, gy - lh * 0.4f, p)
            true
        },
        colors = listOf(col("color", "Frames", 0xFF1A1A1A)), clip = false,
    )
    fx(
        EffectType.TEARY_EYES, "Teary eyes", F,
        "Tears well up at the bottom of the view, wobbling and magnifying the picture with a shiny edge, until a blink clears them.",
        listOf(amount(def = 0.7f), f("height", "Tear height", 0f, 1f, 0.5f), b("blink", "Blink", true), speed("Tears / loop", 1, 4, 1),
            f("waves", "Waves", 0f, 5f, 1f, TrackHint.HEIGHT, "×%.2f"), f("shine", "Shiny edge", 0.3f, 6f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val r = scr(); val q = fr(n * t); val well = 0.12f + 0.88f * sm(0f, 0.8f, q); val ph = TAU * n * t * 3f
            val top = r.bottom - well * p("height") * r.height() * 0.45f; val amp = u * 0.008f * p("waves"); val men = max(1f, u * 0.008f * p("shine")); val skin = withA(col("lid"), 255)
            val lid = if (p("blink") > 0.5f && q > 0.84f && q < 0.97f) sin(PIF * (q - 0.84f) / 0.13f) else 0f
            val wc = col("color")
            nativeIf(skin == black, NP_TEARY_EYES, intArrayOf(wc), floatArrayOf(r.top, r.bottom, r.height(), top, amp, men, lid, ph, u, amt)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x
                    if (lid > 0f && (y < r.top + lid * r.height() * 0.5f || y > r.bottom - lid * r.height() * 0.5f)) { dst[qi] = skin; continue }
                    val yl = top + sin(x / (u * 0.12f) * TAU + ph) * amp + sin(x / (u * 0.05f) * TAU - ph) * amp * 0.4f
                    val dl = y - yl
                    if (dl < 0f) { dst[qi] = src[qi]; continue }
                    val depth = cl(dl / (r.bottom - top + 1f))
                    var s = sample(src, x + 0.5f + sin(y / (u * 0.03f) * TAU + ph) * amt * u * 0.01f, yl + dl * 0.6f)
                    s = b13Over(s, wc, amt * (0.12f + 0.15f * depth))
                    if (dl < men) s = b13Add(s, -1, amt * 0.8f * (1f - dl / men))
                    dst[qi] = s
                }
            }
        },
        colors = listOf(col("color", "Tears", 0xFFBFE3FF), col("lid", "Eyelid", 0xFF000000)), clip = false,
    )
    fx(
        EffectType.COLOR_BLIND, "Color blindness", F,
        "How the view looks with red, green or blue color blindness, or with no color vision at all; can compare halves.",
        listOf(ch("kind", "Kind", 0, "Protanopia (red)", "Deuteranopia (green)", "Tritanopia (blue)", "No color"), amount(def = 1f), b("split", "Compare halves", false), ch("layout", "Halves", 0, "Left / right", "Top / bottom").copy(visible = { k -> k("split") > 0.5f })),
        draw { c, p ->
            val r = scr()
            val m3 = when (i("kind")) {
                0 -> floatArrayOf(0.567f, 0.433f, 0f, 0.558f, 0.442f, 0f, 0f, 0.242f, 0.758f)
                1 -> floatArrayOf(0.625f, 0.375f, 0f, 0.7f, 0.3f, 0f, 0f, 0.3f, 0.7f)
                2 -> floatArrayOf(0.95f, 0.05f, 0f, 0f, 0.433f, 0.567f, 0f, 0.475f, 0.525f)
                else -> floatArrayOf(0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f)
            }
            val a = FloatArray(20)
            for (row in 0..2) for (j in 0..2) a[row * 5 + j] = lerp(if (row == j) 1f else 0f, m3[row * 3 + j], amt)
            a[18] = 1f
            val cm = ColorMatrix(a)
            if (p("split") > 0.5f) {
                val big = 1e5f
                val down = i("layout") == 1
                c.save(); if (down) c.clipRect(-big, -big, big, r.centerY()) else c.clipRect(-big, -big, r.centerX(), big); lay(c, p); c.restore()
                c.save(); if (down) c.clipRect(-big, r.centerY(), big, big) else c.clipRect(r.centerX(), -big, big, big); lay(c, p, cm = cm); c.restore()
                stroke(p, 0xCCFFFFFF.toInt(), max(1f, u * 0.004f))
                if (down) c.drawLine(r.left, r.centerY(), r.right, r.centerY(), p) else c.drawLine(r.centerX(), r.top, r.centerX(), r.bottom, p)
            } else lay(c, p, cm = cm)
            true
        },
        clip = false,
    )
    fx(
        EffectType.MIGRAINE_AURA, "Migraine aura", F,
        "A shimmering zigzag crescent slowly spreads out from near the middle of the view, the area inside it washed out.",
        listOf(amount(def = 0.8f), n("zigs", "Zigzags", 8, 60, 28, TrackHint.PLAIN), f("wash", "Washed out inside", 0f, 1f, 0.5f), speed("Spreads / loop", 1, 4, 1), f("x", "Across", -0.5f, 0.5f, 0f), f("y", "Up / down", -0.5f, 0.5f, 0f)),
        pass {
            val r = scr(); val mn = min(r.width(), r.height()); val q = fr(n * t)
            val fade = sm(0f, 0.08f, q) * (1f - sm(0.85f, 1f, q)); if (fade <= 0.001f) return@pass null
            val rad = lerp(0.08f, 0.75f, q) * mn
            val ox = r.centerX() + r.width() * (0.08f + p("x")); val oy = r.centerY() - r.height() * (0.05f - p("y"))
            val zz = i("zigs").toFloat(); val bw = u * (0.012f + 0.03f * q); val lw = max(1.2f, u * 0.005f); val wash = p("wash")
            NativePass(NP_MIGRAINE_AURA, intArrayOf(seed), floatArrayOf(fade, rad, ox, oy, zz, bw, lw, wash, amt, t)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val dx = x + 0.5f - ox; val dy = y + 0.5f - oy; val d = sqrt(dx * dx + dy * dy)
                    var s = src[qi]
                    val a = fr(turnsOf(dy, dx) - 0.3f)
                    if (a < 0.72f) {
                        val af = sm(0f, 0.06f, a) * sm(0.72f, 0.66f, a)
                        if (d < rad && A(s) > 0) s = mixRgb(sat(s, 1f - wash * 0.8f * fade * af), -1, wash * 0.35f * fade * af)
                        val seg = a * zz; val tri = abs(fr(seg) - 0.5f) * 2f
                        val dist = abs(d - (rad + (tri - 0.5f) * bw))
                        if (dist < lw * 2f) {
                            val k = (1f - sm(lw * 0.5f, lw * 1.8f, dist)) * fade * af * amt
                            val si = floor(seg).toInt()
                            s = b13Add(s, fromHsv(fr(si * 0.137f + t), 0.5f, 1f), k * (0.55f + 0.45f * osc(16, hash(si, 1))))
                        }
                    }
                    dst[qi] = s
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.EYE_FLOATERS, "Eye floaters", F,
        "Translucent squiggly strands and clusters of dots drift lazily across the view, lagging behind like floaters in the eye.",
        listOf(n("count", "Floaters", 2, 20, 8, TrackHint.PLAIN), size("Size", 0.5f), amount("Visibility", 0.5f), speed("Drifts / loop", 1, 4, 1), seed(), lineW(), f("strands", "Strands vs dots", 0f, 1f, 0.6f)),
        draw { c, p ->
            val r = scr(); val s0 = (0.05f + p("size") * 0.15f) * min(r.width(), r.height()); val lw = max(1f, u * 0.004f)
            val blur = BlurMaskFilter(lw * 0.8f, BlurMaskFilter.Blur.NORMAL)
            for (k in 0 until i("count")) {
                val bx = r.left + fr(hash(k, 1) + 0.12f * tnoise(n, hash(k, 2))) * r.width()
                val by = r.top + fr(hash(k, 3) + t) * r.height() * 1.2f - r.height() * 0.1f + tnoise(n, hash(k, 9)) * s0 * 0.3f
                if (hash(k, 4) < p("strands")) {
                    val path = Path(); val dir = hash(k, 5) * TAU
                    for (j in 0..10) {
                        val f = j / 10f
                        val px = bx + (f - 0.5f) * s0 * cos(dir) + sin(f * 6f + hash(k, 6) * 6f + 0.6f * tnoise(n, hash(k, 7))) * s0 * 0.15f
                        val py = by + (f - 0.5f) * s0 * sin(dir) + cos(f * 5f + hash(k, 8) * 6f) * s0 * 0.12f
                        if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    stroke(p, withA(col("color"), ink(amt * 0.35f)), lw * 2.4f); p.maskFilter = blur; c.drawPath(path, p)
                    stroke(p, withA(-1, ink(amt * 0.3f)), lw * 0.8f); p.maskFilter = blur; c.drawPath(path, p)
                } else {
                    for (j in 0..4) {
                        val x = bx + (hash(k, j, 10) - 0.5f) * s0 * 0.4f; val y = by + (hash(k, j, 11) - 0.5f) * s0 * 0.4f; val rr = lw * (1f + 2f * hash(k, j, 12))
                        fill(p, withA(col("color"), ink(amt * 0.3f))); p.maskFilter = blur; c.drawCircle(x, y, rr, p)
                        fill(p, withA(-1, ink(amt * 0.3f))); p.maskFilter = blur; c.drawCircle(x, y, rr * 0.45f, p)
                    }
                }
            }
            p.maskFilter = null; true
        },
        colors = listOf(col("color", "Shade", 0xFF202020)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SUN_SPOT, "Sun spot", F,
        "After looking at the sun: a soft purple and green afterimage blob drifts over the view, following the eye.",
        listOf(amount(def = 0.6f), size("Spot size", 0.4f), speed("Drifts / loop", 1, 4, 1)),
        draw { c, p ->
            val r = scr(); val rad = (0.06f + p("size") * 0.18f) * min(r.width(), r.height())
            val x = r.centerX() + r.width() * 0.25f * sin(TAU * n * t) + r.width() * 0.05f * tnoise(n * 2, 0.3f)
            val y = r.centerY() + r.height() * 0.18f * sin(TAU * 2 * n * t + 0.9f) + r.height() * 0.04f * tnoise(n * 2, 0.8f)
            val mk = 0.5f + 0.5f * osc(n, 0.1f)
            val c1 = mix(col("a"), col("b"), mk); val c2 = mix(col("b"), col("c"), mk)
            val a = amt * (0.7f + 0.3f * osc(n * 2, 0.4f))
            radGrad(p, x, y, rad, intArrayOf(withA(col("core"), ink(a * 0.7f)), withA(c1, ink(a * 0.5f)), withA(c2, ink(a * 0.25f)), 0), floatArrayOf(0f, 0.35f, 0.7f, 1f))
            c.drawCircle(x, y, rad, p); p.shader = null; true
        },
        colors = listOf(col("a", "First", 0xFFB040FF), col("b", "Second", 0xFF40FF90), col("c", "Third", 0xFFFF40C0), col("core", "Core", 0xFF301040)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.VR_VIEW, "VR headset view", F,
        "The view as a VR headset renders it: twice side by side in rounded, barrel-bent lenses with color-fringed edges and dark around.",
        listOf(amount("Lens bend", 0.5f), size("Lens size", 0.7f), f("fringe", "Color fringe", 0f, 1f, 0.5f), speed("Head sway", 0, 4, 1),
            ch("shape", "Lenses", 0, "Rounded square", "Round"), f("zoom", "Zoom", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("apart", "Eye distance", -6f, 10f, 1f, TrackHint.WIDTH, "×%.1f")),
        pass {
            val r = scr(); val rad = min(r.width() * 0.24f, r.height() * 0.46f) * (0.7f + 0.3f * p("size"))
            val lx = r.left + r.width() * 0.25f; val rx = r.left + r.width() * 0.75f; val oy = r.centerY()
            val kb = amt * 0.6f; val fg = p("fringe") * 0.04f; val sway = if (sp == 0) 0f else osc(n) * r.width() * 0.04f
            val ff = min(r.width(), r.height()) * 0.5f / p("zoom"); val round = i("shape") == 1; val eye = u * 0.01f * p("apart"); val ac = withA(col("around"), 255); val vx = r.centerX() + sway
            nativeIf(!round && p("apart") == 1f && ac == 0xFF060606.toInt(), NP_VR_VIEW, intArrayOf(), floatArrayOf(r.centerX(), lx, rx, oy, rad, kb, fg, ff, vx, u)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val left = x < r.centerX(); val lcx = if (left) lx else rx
                    val nx = (x + 0.5f - lcx) / rad; val ny = (y + 0.5f - oy) / rad
                    val ax = abs(nx); val ay = abs(ny); val d = if (round) sqrt(nx * nx + ny * ny) else (ax * ax * ax + ay * ay * ay).pow(1f / 3f)
                    if (d >= 1f) { dst[qi] = ac; continue }
                    val rr = nx * nx + ny * ny; val bend = 1f + kb * rr; val eo = if (left) -eye else eye
                    val sg = sample(src, vx + eo + nx * bend * ff, oy + ny * bend * ff)
                    val kr = 1f + fg * rr; val sr = sample(src, vx + eo + nx * bend * kr * ff, oy + ny * bend * kr * ff)
                    val kbl = 1f - fg * rr; val sb = sample(src, vx + eo + nx * bend * kbl * ff, oy + ny * bend * kbl * ff)
                    val a = max(A(sg), max(A(sr), A(sb))); val dk = sm(0.75f, 1f, d)
                    if (a == 0) { dst[qi] = if (dk > 0.01f) withA(black, ink(dk)) else 0; continue }
                    val px = (a shl 24) or ((R(sr) * A(sr) / a) shl 16) or ((G(sg) * A(sg) / a) shl 8) or (B(sb) * A(sb) / a)
                    dst[qi] = mixRgb(px, black, dk)
                }
            }
        },
        clip = false,
        colors = listOf(col("around", "Around", 0xFF060606)),
    )
    fx(
        EffectType.CRYSTAL_BALL, "Crystal ball", F,
        "A glass sphere in the middle of the view shows the scene upside down and bent; around it everything is blurred and darker.",
        listOf(size("Ball size", 0.5f), amount("Blur around", 0.6f), b("dim", "Darken around", true), speed("Swirls", 0, 4, 1), f("x", "Across", 0f, 1f, 0.5f), f("y", "Height", 0f, 1f, 0.5f).down()),
        pass {
            val r = scr(); val mn = min(r.width(), r.height()); val rad = (0.2f + 0.25f * p("size")) * mn
            val ox = r.centerX() + (p("x") - 0.5f) * r.width(); val oy = r.centerY() + (p("y") - 0.5f) * r.height(); val cs = max(2, ((0.008f + amt * 0.04f) * u).toInt()); val dim = if (p("dim") > 0.5f) 0.3f else 0f
            val sw = if (sp == 0) 0f else osc(n) * rad * 0.25f; val glass = 0xFFDDEEFF.toInt(); val rim = 0xFF203040.toInt()
            NativePass(NP_CRYSTAL_BALL, intArrayOf(cs), floatArrayOf(rad, ox, oy, dim, sw)) { src, dst ->
                val bl = b13Blur(src, cs)
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val dx = x + 0.5f - ox; val dy = y + 0.5f - oy; val d = sqrt(dx * dx + dy * dy) / rad
                    if (d >= 1f) { val s = bl[qi]; dst[qi] = if (A(s) == 0) s else mixRgb(s, black, dim); continue }
                    val f = 1.6f + 1.4f * d * d
                    var s = sample(src, ox - dx * f + sw, oy - dy * f)
                    s = b13Over(s, glass, 0.08f + 0.25f * sm(0.75f, 1f, d))
                    val hx = dx + rad * 0.35f; val hy = dy + rad * 0.4f; val hd = sqrt(hx * hx + hy * hy) / (rad * 0.2f)
                    if (hd < 1f) s = b13Add(s, -1, 0.7f * (1f - hd) * (1f - hd))
                    if (d > 0.96f) s = b13Over(s, rim, 0.5f)
                    dst[qi] = s
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FLY_SCREEN, "Fly screen", F,
        "Seen through a window's insect screen: a fine wire mesh, the view a little darker, a few blurry specks caught in it.",
        listOf(size("Mesh size", 0.3f), amount("Wire darkness", 0.6f), n("specks", "Specks", 0, 12, 4, TrackHint.PLAIN), seed(),
            ang(label = "Mesh angle", def = 0f), f("thick", "Wire thickness", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val r = scr(); val per = max(3f, (0.006f + p("size") * 0.02f) * u); val wt = max(0.6f, per * 0.18f * p("thick")); val ns = i("specks")
            val sx = FloatArray(ns) { r.left + hash(it, 1) * r.width() }; val sy = FloatArray(ns) { r.top + hash(it, 2) * r.height() }
            val sr = FloatArray(ns) { u * (0.015f + 0.025f * hash(it, 3)) }
            val wire = withA(col("wire"), 255); val ta = p("angle") * PIF / 180f; val ca = cos(ta); val sa = sin(ta); val turned = p("angle") != 0f; val speck = 0xFF1A1410.toInt()
            nativeIf(!turned && wire == 0xFF2A2A2A.toInt(), NP_FLY_SCREEN, intArrayOf(ns), floatArrayOf(per, wt, amt) + sx + sy + sr) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x
                    val mx = if (turned) x * ca + y * sa else x.toFloat(); val my = if (turned) y * ca - x * sa else y.toFloat()
                    val fx0 = fr((mx + 0.5f + sin(my / per * 0.7f) * per * 0.06f) / per); val fy0 = fr((my + 0.5f) / per)
                    val dxw = min(fx0, 1f - fx0) * per; val dyw = min(fy0, 1f - fy0) * per
                    val cov = max(1f - sm(wt * 0.5f, wt * 0.5f + 0.9f, dxw), 1f - sm(wt * 0.5f, wt * 0.5f + 0.9f, dyw))
                    var s = src[qi]
                    if (A(s) > 0) s = mixRgb(s, black, 0.1f * amt)
                    s = b13Over(s, wire, cov * amt * 0.8f)
                    for (k in 0 until ns) { val dd = hypot(x - sx[k], y - sy[k]) / sr[k]; if (dd < 1f) s = b13Over(s, speck, 0.5f * (1f - dd) * (1f - dd)) }
                    dst[qi] = s
                }
            }
        },
        clip = false,
        colors = listOf(col("wire", "Wire", 0xFF2A2A2A)),
    )
    fx(
        EffectType.SPLIT_DIOPTER, "Split diopter", F,
        "The classic split-field lens: one half of the screen sharp, the other half blurred, joined by a soft seam.",
        listOf(amount("Blur", 0.6f), ang(def = 0f), f("seam", "Seam softness", 0f, 1f, 0.3f, TrackHint.SOFTNESS), b("swap", "Swap sides", false), speed("Seam drifts", 0, 4, 0), f("pos", "Seam position", -0.5f, 0.5f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val r = scr(); val a = p("angle") * PIF / 180f; val ca = cos(a); val sa = sin(a); val sw = max(1f, p("seam") * u * 0.12f)
            val cs = max(2, ((0.01f + amt * 0.04f) * u).toInt()); val sgn = if (p("swap") > 0.5f) -1f else 1f
            val ox = r.centerX() + p("pos") * r.width() + (if (sp == 0) 0f else osc(n) * r.width() * 0.12f); val oy = r.centerY()
            NativePass(NP_SPLIT_DIOPTER, intArrayOf(cs), floatArrayOf(ca, sa, sw, sgn, ox, oy)) { src, dst ->
                val bl = b13Blur(src, cs)
                for (qi in src.indices) {
                    val x = qi % w; val y = qi / w
                    val k = sm(-sw, sw, ((x - ox) * ca + (y - oy) * sa) * sgn)
                    dst[qi] = if (k <= 0f) src[qi] else if (k >= 1f) bl[qi] else mix(src[qi], bl[qi], k)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.POLARIZER, "Polarizer", F,
        "A turning polarizing filter: a band across the picture darkens and grows richer in color as it rotates, bright glare dims.",
        listOf(amount(def = 0.6f), size("Band width", 0.5f), speed("Turns / loop", 1, 4, 1), f("x", "Across", -0.5f, 0.5f, 0f), f("y", "Up / down", -0.5f, 0.5f, 0f).down()),
        pass {
            val r = scr(); val th = PIF * n * t; val ca = cos(th); val sa = sin(th)
            val bw = (0.15f + 0.5f * p("size")) * min(r.width(), r.height()); val ox = r.centerX() + p("x") * r.width(); val oy = r.centerY() + p("y") * r.height()
            NativePass(NP_POLARIZER, intArrayOf(), floatArrayOf(ca, sa, bw, ox, oy, amt)) { src, dst ->
                for (qi in src.indices) {
                    val s = src[qi]
                    if (A(s) == 0) { dst[qi] = s; continue }
                    val sd = (((qi % w) - ox) * ca + ((qi / w) - oy) * sa) / bw; val band = exp(-sd * sd)
                    val o = sat(s, 1f + amt * (0.25f + 0.6f * band))
                    val dk = amt * (0.1f + 0.35f * band) * (0.6f + 0.6f * sm(0.6f, 1f, lum(s)))
                    dst[qi] = rgb(A(o), rf(o) * (1f - dk), gf(o) * (1f - dk), bf(o) * (1f - dk))
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SCREEN_GLARE, "Sun on the screen", F,
        "A phone screen in sunlight: the picture washed out, with the bright reflection of a window sliding across the glass.",
        listOf(amount("Wash out", 0.5f), f("glare", "Reflection", 0f, 1f, 0.6f), size("Window size", 0.5f), speed("Moves / loop", 1, 4, 1), f("height", "Window height", 0f, 1f, 0.15f, TrackHint.HEIGHT).down()),
        pass {
            val r = scr(); val ww = (0.25f + 0.4f * p("size")) * r.width(); val wh = ww * 1.1f; val q = fr(n * t)
            val wx = lerp(r.left - ww * 0.6f, r.right + ww * 0.6f, q) - ww / 2f; val wy = r.top + r.height() * p("height") + sin(TAU * q) * r.height() * 0.05f
            val gl = p("glare"); val soft = max(2f, ww * 0.06f); val bar = max(1.5f, ww * 0.035f); val sky = 0xFFEAF4FF.toInt(); val k = amt * 0.6f
            NativePass(NP_SCREEN_GLARE, intArrayOf(), floatArrayOf(ww, wh, wx, wy, gl, soft, bar, k)) { src, dst ->
                for (qi in src.indices) {
                    var o = src[qi]
                    if (A(o) > 0) { val l = lum(o); o = rgb(A(o), lerp(rf(o), 0.55f + l * 0.45f, k), lerp(gf(o), 0.55f + l * 0.45f, k), lerp(bf(o), 0.58f + l * 0.45f, k)) }
                    val lx = (qi % w) + 0.5f - wx; val ly = (qi / w) + 0.5f - wy
                    val inW = sm(0f, soft, lx) * sm(0f, soft, ww - lx) * sm(0f, soft, ly) * sm(0f, soft, wh - ly)
                    if (inW > 0.002f) {
                        val barK = if (abs(lx - ww / 2f) < bar || abs(ly - wh * 0.45f) < bar) 0.25f else 1f
                        o = b13Add(o, sky, gl * 0.6f * inW * barK * (1f - ly / wh * 0.4f))
                    }
                    dst[qi] = o
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SMUDGED_SCREEN, "Smudged screen", F,
        "Fingerprint whorls and swipe smears on the glass that light up where the picture behind them is bright.",
        listOf(amount(def = 0.6f), n("prints", "Fingerprints", 0, 8, 3, TrackHint.PLAIN), n("swipes", "Swipe smears", 0, 6, 2, TrackHint.PLAIN), speed("Light moves", 0, 4, 1), seed(),
            f("size", "Fingerprint size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("prints") > 0f }), f("ridge", "Ridge spacing", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val r = scr(); val mn = min(r.width(), r.height()); val np = i("prints"); val nw = i("swipes")
            val px = FloatArray(np) { r.left + (0.15f + 0.7f * hash(it, 1)) * r.width() }; val py = FloatArray(np) { r.top + (0.15f + 0.7f * hash(it, 2)) * r.height() }
            val pr = FloatArray(np) { mn * (0.07f + 0.04f * hash(it, 3)) * p("size") }; val pc = FloatArray(np) { cos(hash(it, 4) * PIF) }; val ps = FloatArray(np) { sin(hash(it, 4) * PIF) }
            val wx = FloatArray(nw) { r.left + hash(it, 5) * r.width() }; val wy = FloatArray(nw) { r.bottom + mn * (0.2f + 0.6f * hash(it, 6)) }
            val wr = FloatArray(nw) { mn * (0.5f + 0.4f * hash(it, 7)) }; val wa = FloatArray(nw) { -PIF * (0.3f + 0.4f * hash(it, 8)) }
            val sww = mn * 0.06f; val ridge = max(2f, u * 0.006f * p("ridge"))
            val lp = if (sp == 0) 0.5f else fr(n * t); val lx0 = lerp(r.left - r.width() * 0.3f, r.right + r.width() * 0.3f, lp); val lw0 = r.width() * 0.2f
            val smudge = withA(col("color"), 255)
            nativeIf(smudge == 0xFFF2F6FF.toInt(), NP_SMUDGED_SCREEN, intArrayOf(np, nw, seed), floatArrayOf(amt, sww, ridge, lx0, lw0) + px + py + pr + pc + ps + wx + wy + wr + wa) { src, dst ->
                val cs0 = max(4, w / 24); val g = cellGrid(src, cs0)
                for (y in 0 until h) for (x in 0 until w) {
                    val qi = y * w + x; val s = src[qi]
                    var dirt = 0f
                    for (k in 0 until np) {
                        val dx = x - px[k]; val dy = y - py[k]; val ex = dx * pc[k] + dy * ps[k]; val ey = (-dx * ps[k] + dy * pc[k]) * 1.33f
                        val d = sqrt(ex * ex + ey * ey) / pr[k]
                        if (d < 1f) {
                            val rg = 0.5f + 0.5f * sin(d * pr[k] / ridge * TAU + noise(x / (ridge * 4f), y / (ridge * 4f)) * 3f)
                            dirt = max(dirt, rg * (1f - d * d) * 0.9f)
                        }
                    }
                    for (k in 0 until nw) {
                        val dx = x - wx[k]; val dy = y - wy[k]; val d = sqrt(dx * dx + dy * dy); val da = atan2(dy, dx) - wa[k]
                        val off = abs(d - wr[k])
                        if (da in 0f..0.6f && off < sww) {
                            val streak = 0.5f + 0.5f * sin((d - wr[k]) / (ridge * 0.8f) * TAU)
                            dirt = max(dirt, streak * (1f - off / sww) * sm(0f, 0.1f, da) * sm(0.6f, 0.45f, da) * 0.7f)
                        }
                    }
                    if (dirt <= 0.003f) { dst[qi] = s; continue }
                    val gc = g.at(x / cs0, y / cs0); val bl = lum(gc) * A(gc) / 255f
                    val lt = (x - lx0) / lw0
                    dst[qi] = b13Add(s, smudge, dirt * amt * 0.35f * (0.3f + 0.7f * bl + 0.5f * exp(-lt * lt)))
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Smudges", 0xFFF2F6FF)),
    )
    fx(
        EffectType.BURN_IN, "Screen burn-in", F,
        "Ghostly UI burned into the screen: a status bar, navigation buttons and a channel logo, faintly showing over everything.",
        listOf(amount("Ghosting", 0.25f), b("status", "Status bar", true), b("nav", "Nav buttons", true), b("logo", "Channel logo", true), lineW(), lineSoft(), n("channel", "Channel number", 1, 99, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val tc = withA(col("color"), ink(amt)); val pad = mn * 0.05f; val ts = mn * 0.05f
            val lw = max(1f, ts * 0.12f); var any = false
            if (p("status") > 0.5f) {
                any = true; val sy = r.top + pad
                lbl(c, p, "12:30", r.left + pad, sy, ts, tc, mono = false, shadow = 0)
                val bw = ts * 1.8f; val bh = ts * 0.85f; val bx = r.right - pad - bw
                stroke(p, tc, lw); c.drawRoundRect(bx, sy - bh / 2f, bx + bw, sy + bh / 2f, bh * 0.25f, bh * 0.25f, p)
                fill(p, tc); c.drawRect(bx + bh * 0.15f, sy - bh * 0.3f, bx + bw * 0.75f, sy + bh * 0.3f, p)
                for (j in 0..3) { val x = bx - ts * 2f + j * ts * 0.3f; c.drawRect(x, sy + bh / 2f - bh * (0.3f + 0.23f * j), x + ts * 0.2f, sy + bh / 2f, p) }
            }
            if (p("nav") > 0.5f) {
                any = true; val ny = r.bottom - pad * 1.4f; val s = ts * 0.9f
                stroke(p, tc, lw)
                val bx = r.centerX() - mn * 0.25f
                c.drawPath(Path().apply { moveTo(bx + s * 0.4f, ny - s * 0.5f); lineTo(bx - s * 0.45f, ny); lineTo(bx + s * 0.4f, ny + s * 0.5f); close() }, p)
                c.drawCircle(r.centerX(), ny, s * 0.5f, p)
                val sx = r.centerX() + mn * 0.25f; c.drawRect(sx - s * 0.45f, ny - s * 0.45f, sx + s * 0.45f, ny + s * 0.45f, p)
            }
            if (p("logo") > 0.5f) {
                any = true; val lx = r.right - pad - ts * 2.6f; val ly = r.bottom - pad * 3f - ts * 1.4f
                stroke(p, tc, lw * 1.3f); c.drawRoundRect(lx, ly, lx + ts * 2.6f, ly + ts * 1.4f, ts * 0.35f, ts * 0.35f, p)
                lbl(c, p, "CH ${i("channel")}", lx + ts * 1.3f, ly + ts * 0.7f, ts * 0.75f, tc, Paint.Align.CENTER, mono = false, shadow = 0)
            }
            any
        },
        colors = listOf(col("color", "Ghost tint", 0xFFFFE0A0)), blend = ModBlend.OVER, clip = false,
    )
}
