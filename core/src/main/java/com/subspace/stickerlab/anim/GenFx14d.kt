package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The fourteenth set, part d (27): flashes and alerts (screen space), weather and sky, floating
 * things, patterns and backdrops. Helpers in GenFx14a.kt.
 */

/** A frame-filling particle's coordinate: [q] 0..1 across [lo]..[hi] with a [m] margin on both sides. */
private fun span14(lo: Float, hi: Float, m: Float, q: Float) = lo - m + q * (hi - lo + 2f * m)

/**
 * The places of one thing that moves along [span14] (at [v] cycles) seen between [from] and [to]:
 * the path goes on end to end, so nothing pops up or vanishes inside the view. [body] gets the
 * place and which of [cycle] variants passes there (it travels with the thing; the same after a loop).
 */
private inline fun along14(lo: Float, hi: Float, m: Float, v: Float, cycle: Int, from: Float, to: Float, body: (at: Float, variant: Int) -> Unit) {
    val len = hi - lo + 2f * m
    val first = span14(lo, hi, m, v - floor(v))
    val passed = floor(v).toInt()
    for (q in floor((from - m - first) / len).toInt()..floor((to + m - first) / len).toInt()) {
        val at = first + q * len
        if (at >= from - m && at <= to + m) body(at, Math.floorMod(q - passed, cycle))
    }
}

/** Added to a particle's number: another particle for each cell / variant (0, 0: the frame's own). */
private fun salt14(cell: Int, variant: Int = 0) = cell * 7919 + variant * 104729

fun GenReg.fourteenthFxD() {
    val L = EffectGroup.LIGHT
    val O = EffectGroup.OVERLAY

    // ---- flashes & alerts (screen space) -------------------------------------------------------------
    fx(
        EffectType.DAMAGE_FLASH, "Damage flash", L,
        "Taking a hit: the view jolts, flashes red and the red edges fade out again.",
        listOf(amount(def = 0.7f), speed("Hits / loop", 1, 6, 2), f("shake", "Jolt", 0f, 4f, 1f)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val e = exp(-q * 7f)
            val sh = e * amt * r.width() * 0.025f * p("shake")
            lay(c, p, Matrix().apply { setTranslate(sh * sin(q * 97f), sh * cos(q * 71f)) })
            fill(p, withA(col("color"), ink(e * 0.45f * amt))); c.drawRect(r, p)
            radGrad(p, r.centerX(), r.centerY(), hypot(r.width(), r.height()) * 0.55f, intArrayOf(0, 0, withA(col("color"), ink(amt * (0.25f + 0.6f * e)))), floatArrayOf(0f, 0.55f, 1f))
            c.drawRect(r, p); p.shader = null; true
        },
        colors = listOf(col("color", "Color", 0xFFE0141E)), clip = false,
    )
    fx(
        EffectType.DIP_TO_BLACK, "Dip to black", L,
        "The view fades smoothly to a solid color, holds there for a moment, and fades back in.",
        listOf(amount("Darkness", 1f), hold(0.2f), speed("Dips / loop", 1, 4, 1), ch("mode", "Closes as", 0, "Fade", "Iris", "Wipe")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val hd = p("hold"); val go = (1f - hd) / 2f
            val ctr0 = 0.5f - hd / 2f
            val e = if (q < ctr0 - go / 2f) 0f else if (q < ctr0) sm(ctr0 - go / 2f, ctr0, q) else if (q < ctr0 + hd) 1f else 1f - sm(ctr0 + hd, ctr0 + hd + go / 2f, q)
            lay(c, p)
            when (i("mode")) {
                1 -> if (e > 0f) {
                    val open = hypot(r.width(), r.height()) * 0.55f * (1f - e)
                    fill(p, withA(col("color"), ink(amt)))
                    c.drawPath(Path().apply { fillType = Path.FillType.EVEN_ODD; addRect(r, Path.Direction.CW); if (open > 0f) addCircle(r.centerX(), r.centerY(), open, Path.Direction.CW) }, p)
                }
                2 -> if (e > 0f) {
                    fill(p, withA(col("color"), ink(amt)))
                    // closes from the left, opens on to the right
                    if (q < ctr0 + hd) c.drawRect(r.left, r.top, r.left + r.width() * e, r.bottom, p) else c.drawRect(r.right - r.width() * e, r.top, r.right, r.bottom, p)
                }
                else -> { fill(p, withA(col("color"), ink(e * amt))); c.drawRect(r, p) }
            }
            true
        },
        colors = listOf(col("color", "Color", 0xFF000000)), clip = false,
    )
    fx(
        EffectType.PAPARAZZI, "Paparazzi", L,
        "Camera flashes go off all around, each a quick white starburst that lights up the scene.",
        listOf(n("count", "Flashes", 2, 30, 10, TrackHint.PLAIN), size("Flash size", 0.4f), speed("Rounds / loop", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val fs = mn * (0.08f + p("size") * 0.25f); var glow = 0f
            for (k in 0 until i("count")) {
                val dq = fr(n * t - hash(k, 1)); val e = exp(-dq * 28f)
                if (e < 0.01f) continue
                glow = max(glow, e)
                val x = r.left + hash(k, 2) * r.width(); val y = r.top + hash(k, 3) * r.height() * 0.8f
                radGrad(p, x, y, fs, intArrayOf(withA(col("color"), ink(e)), withA(col("halo"), ink(e * 0.4f)), 0))
                c.drawCircle(x, y, fs, p); p.shader = null
                stroke(p, withA(col("color"), ink(e * 0.8f)), max(1f, mn * 0.004f))
                c.drawLine(x - fs * 1.6f, y, x + fs * 1.6f, y, p); c.drawLine(x, y - fs * 1.2f, x, y + fs * 1.2f, p)
            }
            if (glow > 0f) { fill(p, withA(col("color"), ink(glow * 0.18f))); c.drawRect(r, p) }
            true
        },
        colors = listOf(col("color", "Flash", 0xFFFFFFFF), col("halo", "Halo", 0xFFDDEBFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.MAGIC_BURST, "Magic burst", L,
        "A magical transformation flash: turning rays of light and sparkles burst from the element and the view goes white.",
        listOf(amount(def = 0.7f), n("count", "Rays", 4, 24, 12, TrackHint.PLAIN), speed("Bursts / loop", 1, 4, 1), seed(), f("width", "Ray width", 0.05f, 0.9f, 0.35f, TrackHint.WIDTH), f("turn", "Ray turning", -360f, 360f, 90f, TrackHint.ANGLE), n("sparks", "Sparkles", 0, 48, 16, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val e = exp(-q * 4f) * (1f - sm(0.9f, 1f, q)); val cc = col("color")
            lay(c, p)
            if (e < 0.005f) return@draw true
            val big = hypot(r.width(), r.height()); val nr = i("count"); val rot = p("turn") * q; val rw = p("width")
            fill(p, withA(cc, ink(e * 0.5f * amt)))
            for (k in 0 until nr) {
                val a0 = Math.toRadians((rot + 360f * k / nr).toDouble()); val a1 = Math.toRadians((rot + 360f * (k + rw) / nr).toDouble())
                c.drawPath(Path().apply { moveTo(cx, cy); lineTo(cx + cos(a0).toFloat() * big, cy + sin(a0).toFloat() * big); lineTo(cx + cos(a1).toFloat() * big, cy + sin(a1).toFloat() * big); close() }, p)
            }
            val path = Path(); val mn = min(r.width(), r.height())
            for (k in 0 until i("sparks")) {
                val a = TAU * hash(k, 1); val d = mn * (0.1f + 0.5f * hash(k, 2)) * (0.5f + q)
                path.reset(); star(path, cx + cos(a) * d, cy + sin(a) * d, mn * 0.025f * (0.5f + hash(k, 3)), 4, 0.3f)
                fill(p, withA(mix(cc, -1, 0.6f), ink(e))); c.drawPath(path, p)
            }
            fill(p, withA(-1, ink(e * e * 0.7f * amt))); c.drawRect(r, p); true
        },
        colors = listOf(col("color", "Light", 0xFFFFB8EC)), clip = false,
    )
    fx(
        EffectType.HAZARD_ALERT, "Hazard alert", L,
        "Yellow and black hazard stripes scroll along the top and bottom while the edges pulse amber and a warning sign blinks.",
        listOf(size("Stripe height", 0.35f), amount("Glow", 0.6f), speed("Scrolls / loop", 1, 6, 1), ch("where", "Stripes on", 0, "Top and bottom", "Sides", "All around"), b("sign", "Warning sign", true)),
        draw { c, p ->
            val r = scr(); val mn = min(r.width(), r.height()); val bh = mn * (0.03f + p("size") * 0.08f); val sw = bh * 0.9f
            val yel = col("color"); val pu = 0.5f + 0.5f * cos(TAU * 2f * n * t)
            linGrad(p, 0f, r.top, 0f, r.top + mn * 0.3f, intArrayOf(withA(yel, ink(amt * 0.5f * pu)), 0)); c.drawRect(r.left, r.top, r.right, r.top + mn * 0.3f, p)
            linGrad(p, 0f, r.bottom, 0f, r.bottom - mn * 0.3f, intArrayOf(withA(yel, ink(amt * 0.5f * pu)), 0)); c.drawRect(r.left, r.bottom - mn * 0.3f, r.right, r.bottom, p); p.shader = null
            val off = fr(n * t) * sw * 4f
            val dark = col("dark")
            fun bands(a: RectF) {
                for ((bi, top) in floatArrayOf(a.top, a.bottom - bh).withIndex()) {
                    c.save(); c.clipRect(a.left, top, a.right, top + bh)
                    fill(p, yel); c.drawRect(a.left, top, a.right, top + bh, p)
                    fill(p, dark)
                    var x = a.left - bh * 2f - sw * 4f + (if (bi == 0) off else -off)
                    while (x < a.right + bh) {
                        c.drawPath(Path().apply { moveTo(x, top + bh); lineTo(x + sw, top + bh); lineTo(x + sw + bh, top); lineTo(x + bh, top); close() }, p)
                        x += sw * 2f
                    }
                    c.restore()
                }
            }
            val where = i("where")
            if (where != 1) bands(r)
            if (where != 0) {
                c.save(); c.rotate(90f, r.centerX(), r.centerY())
                bands(RectF(r.centerX() - r.height() / 2f, r.centerY() - r.width() / 2f, r.centerX() + r.height() / 2f, r.centerY() + r.width() / 2f))
                c.restore()
            }
            if (p("sign") > 0.5f && fr(n * t * 4f) < 0.6f) {
                val s = mn * 0.09f; val x = r.right - s * 1.6f; val y = r.top + bh + s * 1.4f
                fill(p, yel); c.drawPath(Path().apply { moveTo(x, y - s); lineTo(x + s, y + s * 0.75f); lineTo(x - s, y + s * 0.75f); close() }, p)
                text(c, p, "!", x, y + s * 0.2f, s * 1.2f, 0xFF141414.toInt())
            }
            true
        },
        colors = listOf(col("color", "Stripes", 0xFFFFC21A), col("dark", "Other stripes", 0xFF141414)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SPOTTED, "Spotted!", L,
        "A big red exclamation mark pops up above the element as the edges flash red, like a guard in a stealth game spotting you.",
        listOf(size("Mark size", 0.5f), amount("Flash", 0.5f), speed("Times / loop", 1, 4, 1), lineW(), lineSoft(), ch("symbol", "Mark", 0, "!", "?", "!!")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val pop = easeOutBack(sm(0f, 0.15f, q)) * (1f - sm(0.82f, 1f, q))
            val e = exp(-q * 5f) * amt; val red = col("color")
            radGrad(p, r.centerX(), r.centerY(), hypot(r.width(), r.height()) * 0.55f, intArrayOf(0, 0, withA(red, ink(e * 0.7f))), floatArrayOf(0f, 0.6f, 1f))
            c.drawRect(r, p); p.shader = null
            if (pop > 0.01f) {
                val sz = rad * (0.35f + p("size") * 0.6f) * pop
                val x = bounds.centerX(); val y = bounds.top - sz * 0.6f
                text(c, p, when (i("symbol")) { 1 -> "?"; 2 -> "!!"; else -> "!" }, x, y, sz, red, -1)
                stroke(p, red, max(1f, sz * 0.06f))
                for (k in -1..1) {
                    val a = -PIF / 2f + k * 0.55f
                    c.drawLine(x + cos(a) * sz * 0.55f, y + sin(a) * sz * 0.55f, x + cos(a) * sz * 0.8f, y + sin(a) * sz * 0.8f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Color", 0xFFFF2A2A)), blend = ModBlend.OVER, clip = false,
    )

    // ---- weather & sky -------------------------------------------------------------------------------
    fx(
        EffectType.SANDSTORM, "Sandstorm", O,
        "A sandstorm blows across: drifting clouds of dust and streaks of grit racing sideways.",
        listOf(amount(def = 0.6f), n("count", "Grit", 10, 200, 80, TrackHint.PLAIN), speed("Gusts / loop", 1, 6, 1), seed(), lineW(), lineSoft(),
            ch("dir", "Blows", 0, "To the right", "To the left"), f("clouds", "Dust clouds", 0f, 3f, 1f, TrackHint.OPACITY, "×%.2f"), f("length", "Grit length", 0.3f, 8f, 1f, TrackHint.WIDTH, "×%.2f")),
        draw { c, p ->
            val fl = frame; val sand = col("color"); val mn = min(fl.width(), fl.height())
            // past the frame too, when the camera sees there: one storm across all of it, not copies of the frame
            val left = i("dir") == 1; val mid = fl.centerX() * 2f; val gc = col("grit"); val gl = p("length"); val ck = p("clouds"); val gm = mn * 0.1f * max(1f, gl * 0.4f)
            val see = seen?.let { if (left) RectF(mid - it.right, it.top, mid - it.left, it.bottom) else it }
            if (left) { c.save(); c.scale(-1f, 1f, fl.centerX(), 0f) }
            val all = see ?: fl
            val rows = if (see == null) 0..0 else floor((see.top - fl.top) / fl.height()).toInt() - 1..floor((see.bottom - fl.top) / fl.height()).toInt()
            fill(p, withA(sand, ink(amt * 0.25f))); c.drawRect(all, p)
            val blur = max(1f, mn * 0.08f)
            p.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            for (j in rows) for (k0 in 0 until 10) {
                val k = k0 + salt14(j)
                val bw = mn * (0.3f + 0.4f * hash(k, 1)); val m = 1 + k0 % 2; val v = n * t * m + hash(k, 2)
                fill(p, withA(sand, ink(amt * 0.22f * ck)))
                fun blob(x: Float, a: Int) {
                    val y = fl.top + (hash(k + salt14(0, a), 3) + j) * fl.height()
                    if (see != null && (y + bw * 0.3f + blur * 2f < see.top || y - bw * 0.3f - blur * 2f > see.bottom)) return
                    c.drawOval(x - bw, y - bw * 0.3f, x + bw, y + bw * 0.3f, p)
                }
                if (see == null) blob(span14(fl.left, fl.right, bw, fr(v)), 0)
                else along14(fl.left, fl.right, bw, v, n * m, see.left - blur * 2f, see.right + blur * 2f) { x, a -> blob(x, a) }
            }
            p.maskFilter = null
            val lw = max(1f, mn * 0.003f)
            for (j in rows) for (k0 in 0 until i("count")) {
                val k = k0 + salt14(j)
                val m = 2 + k0 % 3; val v = n * t * m + hash(k, 4)
                fun grit(x: Float, a: Int) {
                    val y = fl.top + (hash(k + salt14(0, a), 5) + j) * fl.height() + mn * 0.01f * osc(n * 3, hash(k, 6))
                    stroke(p, withA(mix(sand, gc, hash(k, 7) * 0.6f), ink(0.7f * amt)), lw)
                    c.drawLine(x, y, x - mn * gl * (0.01f + 0.03f * hash(k, 8)), y, p)
                }
                if (see == null) grit(span14(fl.left, fl.right, gm, fr(v)), 0)
                else along14(fl.left, fl.right, gm, v, n * m, see.left, see.right) { x, a -> grit(x, a) }
            }
            if (left) c.restore()
            true
        },
        colors = listOf(col("color", "Sand", 0xFFD9B27A), col("grit", "Dark grit", 0xFF6B4A2A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.ASH_FALL, "Falling ash", O,
        "Grey ash flakes drift and tumble down through a smoky haze, a few still glowing.",
        listOf(n("count", "Flakes", 10, 150, 60, TrackHint.PLAIN), size("Flake size", 0.35f), amount("Haze", 0.35f), speed("Falls / loop", 1, 4, 1), seed(), f("wind", "Wind slant", -1f, 1f, 0f), f("embers", "Glowing share", 0f, 1f, 0.12f)),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.004f + p("size") * 0.012f)
            fill(p, withA(col("haze"), ink(amt * 0.3f))); c.drawRect(fl, p)
            for (k in 0 until i("count")) {
                val y = span14(fl.top, fl.bottom, s0 * 3f, fr(n * t + hash(k, 1)))
                val x = fl.left + hash(k, 2) * fl.width() + s0 * 4f * osc(n * 2, hash(k, 3)) + p("wind") * (y - fl.centerY())
                val s = s0 * (0.5f + hash(k, 4))
                c.save(); c.rotate(360f * hash(k, 5) + 360f * n * t * (k % 3 - 1), x, y); c.scale(1f, 0.35f + 0.65f * abs(cos(TAU * (n * t * 2f + hash(k, 6)))), x, y)
                val ember = hash(k, 7) < p("embers")
                if (ember) { fill(p, withA(col("ember"),  ink(0.5f + 0.5f * osc(n * 3, hash(k, 8))))); c.drawCircle(x, y, s * 1.3f, p) }
                fill(p, mix(0xFF4A4644.toInt(), 0xFFBDB6B0.toInt(), hash(k, 9))); c.drawRect(x - s, y - s * 0.7f, x + s, y + s * 0.7f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("haze", "Haze", 0xFF6E6560), col("ember", "Embers", 0xFFFF6A1A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RAIN_SOAKED, "Rain-soaked", O,
        "Soaked by rain: the element looks wet and dark, beaded with shiny drops, and drops run down it leaving wet trails.",
        listOf(amount("Wetness", 0.6f), size("Drop size", 0.35f), n("count", "Running drops", 0, 30, 8, TrackHint.PLAIN), speed("Runs / loop", 1, 4, 1), seed(),
            f("beads", "Beads", 0f, 1f, 0.35f, TrackHint.NOISE), f("dark", "Darker when wet", 0f, 0.8f, 0.22f, TrackHint.EXPOSURE), f("trail", "Trail length", 0.03f, 1f, 0.35f, TrackHint.HEIGHT).copy(visible = { k -> k("count") > 0f })),
        pass {
            val cs = max(4f, (0.02f + p("size") * 0.05f) * u); val nr = i("count"); val b = bounds; val bd = p("beads"); val dk = p("dark"); val tk = p("trail")
            PassFn { src, dst ->
                for (i in src.indices) {
                    val s = src[i]
                    if ((s ushr 24) == 0) continue
                    dst[i] = withA(shade14(sat(s, 1f + 0.25f * amt), 1f - dk * amt), s ushr 24)
                }
                val cw = (w / cs).toInt() + 1; val chh = (h / cs).toInt() + 1
                for (cj in 0 until chh) for (ci in 0 until cw) {
                    if (hash(ci, cj, 1) > bd) continue
                    val bx = (ci + hash(ci, cj, 2)) * cs; val by = (cj + hash(ci, cj, 3)) * cs
                    if (!solid14(src, bx.toInt(), by.toInt())) continue
                    ball14(dst, bx, by, cs * 0.2f * (0.5f + hash(ci, cj, 4)), mix(src[by.toInt() * w + bx.toInt()], -1, 0.35f), 0.7f, 1f)
                }
                for (k in 0 until nr) {
                    val x = (b.left + hash(k, 5) * b.width()).toInt(); val q = fr(n * t + hash(k, 6))
                    val y = b.top + q * b.height()
                    if (x !in 0 until w) continue
                    val tl = b.height() * tk
                    for (yy in max(0, (y - tl).toInt()) until min(h, y.toInt())) for (dx in -1..1) {
                        val xx = x + dx
                        if (!solid14(src, xx, yy)) continue
                        val i = yy * w + xx
                        dst[i] = mixRgb(dst[i], -1, 0.2f * (1f - (y - yy) / tl) * (1f - abs(dx) * 0.5f))
                    }
                    if (solid14(src, x, y.toInt())) ball14(dst, x + 0.5f, y, cs * 0.28f, mix(src[y.toInt() * w + x], -1, 0.4f), 0.85f, 1f)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.METEOR_STRIKE, "Meteor strike", O,
        "A blazing meteor streaks down beside the element and hits with a flash, a shockwave and flying debris.",
        listOf(size("Meteor size", 0.4f), ch("side", "Lands", 0, "Right", "Left"), speed("Strikes / loop", 1, 4, 1), seed(), lineW(), lineSoft(), n("debris", "Debris", 0, 60, 14, TrackHint.PLAIN)),
        draw { c, p ->
            val q = fr(n * t); val sg = if (i("side") == 0) 1f else -1f
            val tx = bounds.centerX() + sg * rad * 1.1f; val ty = bounds.bottom
            val sx = tx + sg * frame.width() * 0.6f; val sy = frame.top - rad
            val ms = rad * (0.06f + p("size") * 0.14f); val hot = col("color")
            if (q < 0.45f) {
                val f = sm(0f, 1f, q / 0.45f); val x = lerp(sx, tx, f); val y = lerp(sy, ty, f)
                val dx = sx - tx; val dy = sy - ty; val dl = max(1f, hypot(dx, dy)); val tl = rad * 1.2f
                if (!ownTrail(c, 8, ms * 1.6f, hot) { g, o -> o.set(x + dx / dl * tl * g, y + dy / dl * tl * g) }) {
                linGrad(p, x, y, x + dx / dl * tl, y + dy / dl * tl, intArrayOf(withA(hot, 230), withA(hot, 0)))
                p.strokeWidth = ms * 1.6f; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                c.drawLine(x, y, x + dx / dl * tl, y + dy / dl * tl, p); p.shader = null
                }
                radGrad(p, x, y, ms * 2.5f, intArrayOf(-1, withA(hot, 200), 0)); c.drawCircle(x, y, ms * 2.5f, p); p.shader = null
            } else {
                val e = (q - 0.45f) / 0.55f
                radGrad(p, tx, ty, rad * (0.3f + 0.6f * e), intArrayOf(withA(-1, ink((1f - e) * (1f - e))), withA(hot, ink((1f - e) * 0.6f)), 0))
                c.drawCircle(tx, ty, rad * (0.3f + 0.6f * e), p); p.shader = null
                val rr = rad * (0.2f + 1.8f * e)
                stroke(p, withA(-1, ink(1f - e)), max(1f, ms * 0.4f * (1f - e))); c.drawOval(tx - rr, ty - rr * 0.25f, tx + rr, ty + rr * 0.25f, p)
                for (k in 0 until i("debris")) {
                    val a = -PIF * (0.1f + 0.8f * hash(k, 1)); val v = rad * (0.6f + 0.8f * hash(k, 2))
                    val x = tx + cos(a) * v * e; val y = ty + sin(a) * v * e + rad * 1.2f * e * e
                    fill(p, withA(mix(0xFF4A3A30.toInt(), hot, hash(k, 3) * 0.6f), ink(1f - e))); c.drawCircle(x, y, ms * 0.35f * (0.5f + hash(k, 4)), p)
                }
            }
            true
        },
        colors = listOf(col("color", "Fire", 0xFFFF8A2A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.WINDY_DAY, "Windy day", O,
        "Leaves and paper scraps whip across in the wind, spinning, with swooshing gust lines.",
        listOf(n("count", "Pieces", 3, 60, 18, TrackHint.PLAIN), size("Piece size", 0.35f), speed("Gusts / loop", 1, 6, 1), seed(), lineW(), lineSoft(), ch("dir", "Blows", 0, "Rightward", "Leftward"), n("gusts", "Gust lines", 0, 16, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val mn = min(fl.width(), fl.height()); val s0 = mn * (0.012f + p("size") * 0.03f)
            c.save(); if (i("dir") == 1) c.scale(-1f, 1f, fl.centerX(), 0f)
            for (k in 0 until i("gusts")) {
                val m = 1 + k % 2; val x = span14(fl.left, fl.right, mn * 0.3f, fr(n * t * m + hash(k, 11))); val y = fl.top + hash(k, 12) * fl.height()
                val path = Path().apply { moveTo(x - mn * 0.25f, y); quadTo(x, y - mn * 0.04f, x + mn * 0.12f, y + mn * 0.01f); quadTo(x + mn * 0.2f, y + mn * 0.03f, x + mn * 0.16f, y - mn * 0.02f) }
                stroke(p, withA(-1, ink(0.55f)), max(1f, mn * 0.004f)); c.drawPath(path, p)
            }
            for (k in 0 until i("count")) {
                val m = 1 + k % 2; val q = fr(n * t * m + hash(k, 1))
                val x = span14(fl.left, fl.right, s0 * 3f, q); val y = fl.top + hash(k, 2) * fl.height() + mn * 0.05f * sin(TAU * (n * t * m * 2f + hash(k, 3)))
                c.save(); c.rotate(360f * (n * t * m * 2f + hash(k, 4)), x, y)
                if (k % 3 == 0) { fill(p, 0xFFF4F1EA.toInt()); c.drawRect(x - s0, y - s0 * 0.7f, x + s0, y + s0 * 0.7f, p) }
                else {
                    fill(p, fromHsv(0.05f + 0.22f * hash(k, 5), 0.75f, 0.85f)); c.drawOval(x - s0, y - s0 * 0.45f, x + s0, y + s0 * 0.45f, p)
                    stroke(p, 0x55000000, max(0.5f, s0 * 0.08f)); c.drawLine(x - s0, y, x + s0, y, p)
                }
                c.restore()
            }
            c.restore(); true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.TUMBLEWEED, "Tumbleweed", O,
        "Tumbleweeds bounce and roll past along the ground, kicking up little puffs of dust.",
        listOf(n("count", "Tumbleweeds", 1, 4, 2, TrackHint.PLAIN), size("Size", 0.4f), speed("Rolls / loop", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val rr = rad * (0.15f + p("size") * 0.35f); val ground = bounds.bottom
            for (k in 0 until i("count")) {
                val x = span14(fl.left, fl.right, rr * 2f, fr(n * t + hash(k, 1)))
                val ph = fr(x / (rr * 5f)); val bounce = abs(sin(PIF * ph)) * rr * 1.1f * (0.6f + 0.4f * hash(k, 2))
                val y = ground - rr - bounce
                if (ph < 0.12f || ph > 0.88f) {
                    val e = if (ph < 0.12f) ph / 0.12f else (1f - ph) / 0.12f
                    fill(p, withA(col("dust"), ink(0.5f * (1f - e))))
                    for (d in -1..1) c.drawCircle(x + d * rr * 0.5f, ground - rr * 0.1f, rr * 0.25f * (1.5f - e), p)
                }
                c.save(); c.rotate(x / rr * 57.3f, x, y)
                stroke(p, col("color"), max(1f, rr * 0.05f))
                for (a in 0 until 9) {
                    val ar = rr * (0.55f + 0.45f * hash(k, a, 3)); val ox = rr * 0.2f * (hash(k, a, 4) - 0.5f)
                    c.drawArc(x - ar + ox, y - ar, x + ar + ox, y + ar, 360f * hash(k, a, 5), 140f + 120f * hash(k, a, 6), false, p)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Twigs", 0xFF8A6A3A), col("dust", "Dust", 0xFFC8B28C)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DOWNPOUR, "Downpour", O,
        "Heavy rain pours down over everything and splashes in little crowns on the element's top edges.",
        listOf(amount("Rain", 0.6f), f("dense", "Splashes", 0f, 1f, 0.5f), speed("Falls / loop", 1, 6, 2), seed(),
            f("length", "Drop length", 0.3f, 5f, 1f, TrackHint.HEIGHT, "×%.2f"), f("slant", "Slant", -1f, 1f, 0f, TrackHint.ANGLE), f("splash", "Splash size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val gap = max(2, (u * 0.012f).toInt()); val ln = max(4f, u * 0.06f * p("length")); val slant = p("slant"); val room = if (slant == 0f) 0 else ((h * abs(slant)).toInt() / gap + 2) * gap; val rc = col("color"); val dens = p("dense")
            val cell = max(3f, u * 0.03f); val sr = max(2f, u * 0.025f * p("splash"))
            PassFn { src, dst ->
                for (i in src.indices) { val s = src[i]; if ((s ushr 24) > 0) dst[i] = withA(shade14(s, 1f - 0.18f * amt), s ushr 24) }
                for (x in -room until w + room step gap) for (d in 0 until 2) {
                    if (hash(x, d, 1) > amt) continue
                    val y0 = fr(n * t * 3f + hash(x, d, 2)) * (h + ln) - ln
                    for (k in 0 until ln.toInt()) {
                        val y = (y0 + k).toInt()
                        val xx = if (slant == 0f) x else x + floor(y * slant).toInt()
                        if (y !in 0 until h || xx !in 0 until w) continue
                        over14(dst, y * w + xx, withA(rc, ink(0.45f * k / ln)))
                    }
                }
                for (x in 0 until w) {
                    val ci = floor(x / cell).toInt()
                    if ((ci * cell + cell * 0.5f).toInt() != x) continue
                    for (y in 1 until h) {
                        if ((src[y * w + x] ushr 24) <= 128 || (src[(y - 1) * w + x] ushr 24) > 128) continue
                        val key = y / 6
                        if (hash(ci, key, 3) > dens) continue
                        val ph = fr(n * t * 3f + hash(ci, key, 4))
                        if (ph > 0.3f) continue
                        val e = ph / 0.3f
                        for (s in -1..1 step 2) for (j in 0 until 3) {
                            val px = x + s * e * sr * (0.6f + j * 0.3f); val py = y - sin(PIF * e) * sr * (0.9f - j * 0.2f)
                            ball14(dst, px, py, max(0.8f, sr * 0.12f), rc, (1f - e) * 0.9f, 0.5f)
                        }
                    }
                }
            }
        },
        colors = listOf(col("color", "Rain", 0xFFCFE3F5)), clip = false,
    )
    fx(
        EffectType.SUN_SHOWER, "Sunshower", O,
        "Rain falls through warm sunlight: golden streaks, glinting drops and a glow from the sunny corner.",
        listOf(n("count", "Drops", 10, 150, 60, TrackHint.PLAIN), amount("Sun glow", 0.6f), speed("Falls / loop", 1, 6, 2), seed(), lineW(), lineSoft(), f("slant", "Rain slant", -0.6f, 0.6f, 0.15f)),
        draw { c, p ->
            val fl = frame; val mn = min(fl.width(), fl.height()); val gold = col("color")
            radGrad(p, fl.right, fl.top, mn * 1.1f, intArrayOf(withA(gold, ink(amt * 0.55f)), withA(gold, ink(amt * 0.15f)), 0))
            val see = seen
            c.drawRect(see ?: fl, p); p.shader = null
            val ln = mn * 0.05f; val lw = max(1f, mn * 0.003f); val path = Path(); val lean = p("slant")
            fun drop(k: Int, x: Float, y: Float) {
                stroke(p, withA(mix(gold, -1, 0.5f), ink(0.6f)), lw); c.drawLine(x, y, x - ln * lean, y - ln, p)
                if (hash(k, 3) < 0.15f) {
                    val e = 0.5f + 0.5f * osc(n * 3, hash(k, 4))
                    path.reset(); star(path, x, y, lw * 4f * e, 4, 0.25f); fill(p, withA(-1, ink(e))); c.drawPath(path, p)
                }
            }
            for (k in 0 until i("count")) {
                val v = n * t + hash(k, 1)
                if (see == null) {
                    val y = span14(fl.top, fl.bottom, ln, fr(v))
                    drop(k, fl.left + hash(k, 2) * fl.width() + (y - fl.top) * lean, y)
                } else along14(fl.top, fl.bottom, ln, v, n, see.top, see.bottom) { y, a ->
                    // the slant goes on down the path; a column of rain for every frame width it crosses
                    val slant = (y - fl.top) * lean
                    val from = floor((see.left - fl.left - slant) / fl.width()).toInt() - 1
                    val to = floor((see.right + ln - fl.left - slant) / fl.width()).toInt()
                    for (col in from..to) {
                        val s = k + salt14(col, a)
                        val x = fl.left + (hash(s, 2) + col) * fl.width() + slant
                        if (x >= see.left - ln && x <= see.right + ln) drop(s, x, y)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Sunlight", 0xFFFFC85A)), blend = ModBlend.OVER, clip = false,
    )

    // ---- floating & party ----------------------------------------------------------------------------
    fx(
        EffectType.DANDELION_SEEDS, "Dandelion seeds", O,
        "Fluffy dandelion seeds float up and drift sideways on the breeze, gently swaying.",
        listOf(n("count", "Seeds", 3, 60, 18, TrackHint.PLAIN), size("Seed size", 0.4f), speed("Drifts / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("dir", "Float", 0, "Up", "Down")),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.02f + p("size") * 0.04f); val lw = max(0.7f, s0 * 0.04f); val cc = col("color")
            for (k in 0 until i("count")) {
                val s = s0 * (0.6f + 0.6f * hash(k, 1))
                val q = fr(n * t + hash(k, 2))
                val y = if (i("dir") == 1) span14(fl.top, fl.bottom, s * 2f, q) else span14(fl.bottom, fl.top, s * 2f, q)
                val x = span14(fl.left, fl.right, s * 2f, fr(n * t + hash(k, 3)))
                c.save(); c.rotate(20f * osc(n * 2, hash(k, 4)), x, y)
                stroke(p, withA(cc, 200), lw); c.drawLine(x, y, x, y + s * 1.4f, p)
                fill(p, col("seed")); c.drawOval(x - lw * 1.5f, y + s * 1.35f, x + lw * 1.5f, y + s * 1.7f, p)
                stroke(p, withA(cc, 170), lw * 0.7f)
                for (j in 0 until 11) {
                    val a = PIF + PIF * j / 10f
                    c.drawLine(x, y, x + cos(a) * s, y + sin(a) * s * 0.85f, p)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Fluff", 0xFFFFFFFF), col("seed", "Seed", 0xFF8A6A3A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PARTY_POPPERS, "Party poppers", O,
        "Party poppers in the bottom corners go off, blasting confetti and curly streamers up into the air.",
        listOf(n("count", "Confetti", 10, 150, 60, TrackHint.PLAIN), size("Piece size", 0.3f), speed("Pops / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("source", "Poppers", 0, "Both corners", "Left", "Right"), f("spread", "Spread", 0f, 2f, 1f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val q = fr(n * t); val mn = min(fl.width(), fl.height()); val s0 = mn * (0.006f + p("size") * 0.015f)
            val fade = 1f - sm(0.75f, 1f, q); val pop = n * 31
            val sides = when (i("source")) { 1 -> intArrayOf(-1); 2 -> intArrayOf(1); else -> intArrayOf(-1, 1) }; val spread = p("spread")
            for (side in sides) {
                val bx = if (side < 0) fl.left + mn * 0.06f else fl.right - mn * 0.06f; val by = fl.bottom - mn * 0.04f
                c.save(); c.rotate(side * 35f, bx, by)
                fill(p, 0xFFFFC21A.toInt()); c.drawPath(Path().apply { moveTo(bx, by + mn * 0.05f); lineTo(bx - mn * 0.03f, by - mn * 0.06f); lineTo(bx + mn * 0.03f, by - mn * 0.06f); close() }, p)
                stroke(p, 0xFFE8457E.toInt(), max(1f, mn * 0.006f)); c.drawLine(bx - mn * 0.02f, by - mn * 0.02f, bx + mn * 0.02f, by - mn * 0.03f, p)
                c.restore()
                if (fade <= 0f) continue
                for (k in 0 until i("count")) {
                    val a = -PIF / 2f + side * (0.2f + 0.55f * spread * hash(k, side + 5, pop))
                    val v = fl.height() * (0.8f + 0.6f * hash(k, side + 7, pop))
                    val e = 1f - (1f - q) * (1f - q)
                    val x = bx + cos(a) * v * e * 0.8f; val y = by + sin(a) * v * e + fl.height() * 0.5f * q * q
                    val cc = fromHsv(hash(k, side + 9), 0.8f, 1f, ink(fade))
                    if (k % 7 == 0) {
                        stroke(p, cc, max(1f, s0 * 0.4f))
                        c.drawPath(Path().apply { moveTo(x, y); for (j in 1..6) lineTo(x + s0 * 1.5f * sin(j * 1.6f + 10f * q), y + j * s0 * 1.2f) }, p)
                    } else {
                        c.save(); c.rotate(720f * q * (k % 3 - 1) + 360f * hash(k, 3), x, y)
                        fill(p, cc); c.drawRect(x - s0, y - s0 * 0.5f, x + s0, y + s0 * 0.5f, p); c.restore()
                    }
                }
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CANDY_RAIN, "Candy rain", O,
        "Wrapped sweets and lollipops tumble down from the sky in bright colors.",
        listOf(n("count", "Candies", 3, 80, 24, TrackHint.PLAIN), size("Candy size", 0.35f), speed("Falls / loop", 1, 6, 1), seed(), lineW(), lineSoft(), ch("kind", "Sweets", 0, "Mixed", "Wrapped", "Lollipops")),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.015f + p("size") * 0.035f)
            for (k in 0 until i("count")) {
                val s = s0 * (0.7f + 0.6f * hash(k, 1))
                val y = span14(fl.top, fl.bottom, s * 3f, fr(n * t + hash(k, 2))); val x = fl.left + hash(k, 3) * fl.width()
                val cc = fromHsv(hash(k, 4), 0.7f, 1f)
                c.save(); c.rotate(360f * hash(k, 5) + 360f * n * t * (k % 3 - 1), x, y)
                if (when (i("kind")) { 1 -> false; 2 -> true; else -> k % 3 == 0 }) {
                    stroke(p, 0xFFF4F1EA.toInt(), s * 0.18f); c.drawLine(x, y, x, y + s * 2.2f, p)
                    fill(p, cc); c.drawCircle(x, y, s, p)
                    stroke(p, -1, s * 0.18f); c.drawArc(x - s * 0.6f, y - s * 0.6f, x + s * 0.6f, y + s * 0.6f, 0f, 270f, false, p)
                } else {
                    fill(p, mix(cc, -1, 0.2f))
                    c.drawPath(Path().apply { moveTo(x - s * 0.9f, y); lineTo(x - s * 1.6f, y - s * 0.55f); lineTo(x - s * 1.6f, y + s * 0.55f); close() }, p)
                    c.drawPath(Path().apply { moveTo(x + s * 0.9f, y); lineTo(x + s * 1.6f, y - s * 0.55f); lineTo(x + s * 1.6f, y + s * 0.55f); close() }, p)
                    fill(p, cc); c.drawOval(x - s, y - s * 0.65f, x + s, y + s * 0.65f, p)
                    fill(p, 0x88FFFFFF.toInt()); c.drawOval(x - s * 0.6f, y - s * 0.45f, x, y - s * 0.15f, p)
                }
                c.restore()
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.JELLYFISH, "Jellyfish", O,
        "See-through glowing jellyfish drift upward, their bells pulsing and their tentacles trailing.",
        listOf(n("count", "Jellyfish", 1, 20, 6, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft(), n("arms", "Tentacles", 1, 10, 5, TrackHint.PLAIN), f("trail", "Tentacle length", 0.3f, 3f, 1f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.03f + p("size") * 0.07f); val cc = col("color")
            for (k in 0 until i("count")) {
                val s = s0 * (0.6f + 0.6f * hash(k, 1))
                val y = span14(fl.bottom, fl.top, s * 4f, fr(n * t + hash(k, 2)))
                val x = fl.left + hash(k, 3) * fl.width() + s * 0.6f * osc(n, hash(k, 4))
                val ps = 0.5f + 0.5f * sin(TAU * (n * t * 3f + hash(k, 5)))
                val bw = s * (1f + 0.15f * ps); val bh = s * (0.85f - 0.2f * ps)
                val tint = mix(cc, fromHsv(hash(k, 6), 0.6f, 1f), 0.35f)
                radGrad(p, x, y, s * 2.2f, intArrayOf(withA(tint, 60), withA(tint, 0))); c.drawCircle(x, y, s * 2.2f, p); p.shader = null
                stroke(p, withA(tint, 150), max(0.8f, s * 0.05f))
                val arms = i("arms"); val trail = p("trail")
                for (j in 0 until arms) {
                    val tx = x - bw * 0.7f + bw * (if (arms == 5) j * 0.35f else if (arms == 1) 0.7f else j * 1.4f / (arms - 1))
                    c.drawPath(Path().apply { moveTo(tx, y); for (m in 1..8) lineTo(tx + s * 0.15f * sin(m * 0.9f + TAU * (n * t * 2f + j * 0.2f)), y + m * s * 0.28f * trail) }, p)
                }
                fill(p, withA(tint, 150)); c.drawArc(x - bw, y - bh, x + bw, y + bh, 180f, 180f, true, p)
                fill(p, 0x66FFFFFF); c.drawOval(x - bw * 0.5f, y - bh * 0.8f, x - bw * 0.05f, y - bh * 0.45f, p)
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFF9AD8FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BIRDS_FLYING, "Flying birds", O,
        "A loose flock of birds flaps across the sky.",
        listOf(n("count", "Birds", 1, 15, 7, TrackHint.PLAIN), size("Bird size", 0.35f), ch("dir", "Flying", 0, "Right", "Left"), speed("Passes / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("formation", "Formation", 0, "V", "Line", "Scattered")),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.015f + p("size") * 0.035f); val sg = if (i("dir") == 0) 1f else -1f
            val nb = i("count"); val span = s0 * 3f * (nb + 1)
            val lead = span14(fl.left, fl.right, span, fr(n * t)); val lx = if (sg > 0) lead else fl.right + fl.left - lead
            val ly = fl.top + fl.height() * (0.15f + 0.2f * hash(1, 2))
            stroke(p, col("color"), max(1f, s0 * 0.18f)); p.strokeCap = Paint.Cap.ROUND
            for (k in 0 until nb) {
                val row = (k + 1) / 2; val side = if (k % 2 == 0) 1f else -1f
                val form = i("formation")
                val back = when (form) { 1 -> k * s0 * 2.6f; 2 -> hash(k, 6) * nb * s0 * 2.6f; else -> row * s0 * 2.6f }
                val off = when (form) { 1 -> (k - nb / 2f) * s0 * 0.8f; 2 -> (hash(k, 7) - 0.5f) * s0 * 12f; else -> side * row * s0 * 1.6f }
                val x = lx - sg * back + (hash(k, 3) - 0.5f) * s0
                val y = ly + off + s0 * 0.4f * osc(n * 2, hash(k, 4))
                val fl0 = osc(n * 8, hash(k, 5)); val wy = s0 * 0.6f * fl0
                c.drawPath(Path().apply { moveTo(x - s0, y - wy); quadTo(x - s0 * 0.5f, y - s0 * 0.4f - wy * 0.5f, x, y); quadTo(x + s0 * 0.5f, y - s0 * 0.4f - wy * 0.5f, x + s0, y - wy) }, p)
            }
            true
        },
        colors = listOf(col("color", "Birds", 0xFF1E1E24)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FISH_SCHOOL, "School of fish", O,
        "A school of little fish swims past, wiggling their tails and weaving up and down together.",
        listOf(n("count", "Fish", 3, 40, 14, TrackHint.PLAIN), size("Fish size", 0.35f), speed("Passes / loop", 1, 4, 1), seed(), ch("dir", "Swimming", 0, "Right", "Left")),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.015f + p("size") * 0.035f); val c1 = col("a"); val c2 = col("b")
            val sw = fl.width() * 0.35f; val cx0 = span14(fl.left, fl.right, sw, fr(n * t)); val cy0 = fl.top + fl.height() * 0.5f + fl.height() * 0.12f * osc(n)
            c.save(); if (i("dir") == 1) c.scale(-1f, 1f, fl.centerX(), 0f)
            for (k in 0 until i("count")) {
                val x = cx0 + (hash(k, 1) - 0.5f) * sw; val y = cy0 + (hash(k, 2) - 0.5f) * fl.height() * 0.35f + s0 * osc(n * 3, hash(k, 3))
                val s = s0 * (0.7f + 0.5f * hash(k, 4)); val tail = osc(n * 10, hash(k, 5)) * s * 0.35f
                fill(p, mix(c1, c2, hash(k, 6)))
                c.drawPath(Path().apply { moveTo(x - s * 0.8f, y); lineTo(x - s * 1.5f, y - s * 0.5f + tail); lineTo(x - s * 1.5f, y + s * 0.5f + tail); close() }, p)
                c.drawOval(x - s, y - s * 0.45f, x + s, y + s * 0.45f, p)
                fill(p, -1); c.drawCircle(x + s * 0.55f, y - s * 0.08f, s * 0.15f, p)
                fill(p, 0xFF111111.toInt()); c.drawCircle(x + s * 0.6f, y - s * 0.08f, s * 0.07f, p)
            }
            c.restore(); true
        },
        colors = listOf(col("a", "First", 0xFFFF9F3A), col("b", "Second", 0xFF3AC7FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.POPCORN, "Popcorn", O,
        "Popcorn kernels pop up from the bottom, tumble through the air and drop back down.",
        listOf(n("count", "Pieces", 3, 80, 25, TrackHint.PLAIN), size("Piece size", 0.35f), speed("Pops / loop", 1, 4, 1), seed(), f("height", "Pop height", 0.2f, 1.5f, 1f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fl = frame; val s0 = min(fl.width(), fl.height()) * (0.012f + p("size") * 0.025f)
            for (k in 0 until i("count")) {
                val q = fr(n * t * 2f + hash(k, 1)); val s = s0 * (0.7f + 0.6f * hash(k, 2))
                val x = fl.left + hash(k, 3) * fl.width() + (hash(k, 4) - 0.5f) * fl.width() * 0.2f * q
                val y = fl.bottom + s * 2f - 4f * fl.height() * (0.35f + 0.4f * hash(k, 5)) * q * (1f - q) * p("height")
                c.save(); c.rotate(720f * q * (if (k % 2 == 0) 1f else -1f), x, y)
                fill(p, 0xFFFFF4D6.toInt())
                for (j in 0 until 4) c.drawCircle(x + cos(j * 1.7f) * s * 0.5f, y + sin(j * 1.7f) * s * 0.45f, s * (0.55f + 0.15f * hash(k, j, 6)), p)
                fill(p, 0xFFF2C14E.toInt()); c.drawCircle(x, y + s * 0.15f, s * 0.25f, p)
                c.restore()
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )

    // ---- patterns & backdrops ------------------------------------------------------------------------
    fx(
        EffectType.SILHOUETTE_WALLPAPER, "Silhouette wallpaper", O,
        "Behind the element: a wallpaper of its own little silhouettes in rows, slowly scrolling.",
        listOf(size("Copy size", 0.35f), f("gap", "Spacing", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Scrolls / loop", -3, 3, 1),
            ang(label = "Copies turned", def = 0f), ch("dir", "Scrolls", 0, "Slanted", "Sideways", "Up and down").copy(visible = { k -> k("speed") != 0f }), b("two", "Second color", false)),
        draw { c, p ->
            val fl = frame; val s = 0.12f + p("size") * 0.4f
            val cw = bounds.width() * s * (1.2f + p("gap") * 1.2f); val chh = bounds.height() * s * (1.2f + p("gap") * 1.2f)
            fill(p, col("bg")); c.drawRect(fl, p)
            if (cw < 2f || chh < 2f) return@draw true
            val cols = (fl.width() / cw).toInt() + 3; val rows = (fl.height() / chh).toInt() + 4
            if (cols * rows > 500) return@draw true
            val q = fr(sp * t); val dir = i("dir"); val ox = if (dir == 2) 0f else q * cw; val oy = if (dir == 1) 0f else q * 2f * chh; val ta = p("angle")
            val bc = bounds.centerX(); val bcy = bounds.centerY(); val cm = solidCm(col("fg")); val cm2 = if (i("two") == 1) solidCm(col("fg2")) else cm
            for (j in -3 until rows) for (ii in -2 until cols) {
                val x = fl.left + (ii + (j and 1) * 0.5f) * cw + ox; val y = fl.top + j * chh + oy
                val mx = Matrix(); mx.postScale(s, s, bc, bcy); if (ta != 0f) mx.postRotate(ta, bc, bcy); mx.postTranslate(x - bc, y - bcy)
                lay(c, p, mx, cm = if ((j and 1) == 0) cm else cm2)
            }
            true
        },
        colors = listOf(col("bg", "Background", 0xFFFFE3EC), col("fg", "Copies", 0xFFFFB3CA), col("fg2", "Every other row", 0xFF9FD8FF)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SHAPE_RIPPLES, "Shape ripples", O,
        "The background is filled with outlines of the element's shape rippling outward in two colors.",
        listOf(size("Band width", 0.35f), speed("Ripples / loop", -6, 6, 1),
            f("share", "Color balance", -0.45f, 0.45f, 0f, TrackHint.WIDTH), f("soft", "Soft bands", 0f, 1f, 0f, TrackHint.SOFTNESS), f("fade", "Fades outward", 0f, 1f, 0f, TrackHint.OPACITY)),
        pass {
            val per = max(3f, (0.02f + p("size") * 0.12f) * u); val c1 = col("a"); val c2 = col("b")
            val mid = 0.5f + p("share"); val soft = p("soft"); val hard = lerp(per * 0.6f, 1f, soft); val fd = p("fade"); val far = (w + h) * 0.4f
            PassFn { src, dst ->
                val d = outDist14(src, (w + h).toFloat())
                for (i in src.indices) {
                    val v = 0.5f + 0.5f * cos(TAU * (d[i] / per - sp * t))
                    val k = cl((if (soft == 0f) (v - mid) * per * 0.6f else (v - mid) * hard) + 0.5f)
                    val m = mix(c1, c2, k)
                    dst[i] = overPx(src[i], if (fd > 0f) fade(m, 1f - fd * cl(d[i] / far)) else m)
                }
            }
        },
        colors = listOf(col("a", "First", 0xFF2B2D6E), col("b", "Second", 0xFF4AD0C7)), clip = false,
    )
    fx(
        EffectType.BLOB_BACKDROP, "Blob backdrop", O,
        "A soft organic blob wobbles behind the element with a colored shadow and a few orbiting dots.",
        listOf(size("Blob size", 0.5f), f("wobble", "Wobble", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Wobbles / loop", 0, 4, 1), n("dots", "Orbiting dots", 0, 12, 3, TrackHint.PLAIN)),
        draw { c, p ->
            val r0 = rad * (0.8f + p("size") * 0.9f); val wb = p("wobble"); val ph = TAU * n * t * (if (sp == 0) 0f else 1f)
            fun blob(ox: Float, oy: Float): Path = Path().apply {
                for (k in 0..64) {
                    val a = TAU * k / 64f
                    val rr = r0 * (1f + wb * (0.12f * sin(3f * a + ph) + 0.08f * sin(5f * a - 2f * ph + 1f) + 0.05f * sin(2f * a + ph + 2f)))
                    val x = cx + ox + cos(a) * rr; val y = cy + oy + sin(a) * rr
                    if (k == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            fill(p, col("b")); c.drawPath(blob(r0 * 0.07f, r0 * 0.09f), p)
            fill(p, col("a")); c.drawPath(blob(0f, 0f), p)
            fill(p, col("b"))
            val dots = i("dots")
            for (k in 0 until dots) {
                val a = TAU * (n * t + k / dots.toFloat()); val rr = r0 * 1.15f
                c.drawCircle(cx + cos(a) * rr, cy + sin(a) * rr * 0.9f, r0 * (0.05f + 0.03f * (k % 3)), p)
            }
            true
        },
        colors = listOf(col("a", "Blob", 0xFFFFD45C), col("b", "Shadow", 0xFFFF7A9C)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.COLOR_BACKDROP, "Color-matched backdrop", O,
        "A soft background made from the element's own colors, its blurry color pools slowly drifting.",
        listOf(amount("Brightness", 0.4f), f("sat", "Saturation", 0f, 2f, 1.2f, TrackHint.SATURATION), speed("Drifts / loop", 0, 4, 1),
            f("spread", "Pools apart", 0.1f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("blend", "Colors run together", 0.05f, 6f, 1f, TrackHint.SOFTNESS, "×%.2f")),
        pass {
            val b = bounds; val bx = b.centerX(); val by = b.centerY()
            val ph = TAU * n * t * (if (sp == 0) 0f else 1f); val k0 = amt * 0.5f; val sv = p("sat")
            val sd = p("spread"); val px = FloatArray(4); val py = FloatArray(4)
            for (k in 0 until 4) {
                px[k] = bx + b.width() * 0.55f * sd * cos(ph + k * PIF / 2f + 0.3f)
                py[k] = by + b.height() * 0.5f * sd * sin(ph * (if (k % 2 == 0) 1f else -1f) + k * PIF / 2f)
            }
            val ww = (w * w + h * h) * 0.02f * p("blend") + 1f
            PassFn { src, dst ->
                val cs = IntArray(4)
                for (k in 0 until 4) {
                    var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f
                    val x0 = if (k % 2 == 0) b.left else bx; val y0 = if (k < 2) b.top else by
                    val stp = max(1, (b.width() / 40f).toInt())
                    var y = y0.toInt()
                    while (y < (y0 + b.height() / 2f).toInt()) {
                        var x = x0.toInt()
                        while (x < (x0 + b.width() / 2f).toInt()) {
                            if (x in 0 until w && y in 0 until h) { val s = src[y * w + x]; val a = (s ushr 24) / 255f; sa += a; sr += rf(s) * a; sg += gf(s) * a; sb += bf(s) * a }
                            x += stp
                        }
                        y += stp
                    }
                    cs[k] = if (sa > 0.01f) mix(sat(rgb(255, sr / sa, sg / sa, sb / sa), sv), -1, k0) else mix(0xFF888888.toInt(), -1, k0)
                }
                for (y in 0 until h) for (x in 0 until w) {
                    var tw = 0f; var r = 0f; var g = 0f; var bl = 0f
                    for (k in 0 until 4) {
                        val dx = x - px[k]; val dy = y - py[k]
                        val wt = 1f / (dx * dx + dy * dy + ww)
                        tw += wt; r += rf(cs[k]) * wt; g += gf(cs[k]) * wt; bl += bf(cs[k]) * wt
                    }
                    val i = y * w + x
                    dst[i] = overPx(src[i], rgb(255, r / tw, g / tw, bl / tw))
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.STUDIO_BACKDROP, "Studio backdrop", O,
        "A seamless photo-studio backdrop: a wall curving into the floor, a soft light behind the element and a shadow under it.",
        listOf(amount("Light", 0.6f), f("horizon", "Floor line", 0f, 1f, 0.75f, TrackHint.HEIGHT).down(), speed("Breathes / loop", 0, 4, 0), f("shadow", "Floor shadow", 0f, 1f, 0.35f, TrackHint.OPACITY)),
        draw { c, p ->
            val fl = frame; val wall = col("color"); val hy = p("horizon")
            linGrad(p, 0f, fl.top, 0f, fl.bottom, intArrayOf(shade14(wall, 0.72f), shade14(wall, 0.95f), mix(wall, -1, 0.35f)), floatArrayOf(0f, hy, 1f))
            c.drawRect(fl, p); p.shader = null
            val br = amt * (if (sp == 0) 1f else 0.8f + 0.2f * osc(n))
            radGrad(p, cx, cy, rad * 2.2f, intArrayOf(withA(-1, ink(br * 0.55f)), withA(-1, 0))); c.drawCircle(cx, cy, rad * 2.2f, p); p.shader = null
            val b = bounds
            fill(p, withA(0xFF000000.toInt(), ink(p("shadow")))); p.maskFilter = BlurMaskFilter(max(1f, b.width() * 0.06f), BlurMaskFilter.Blur.NORMAL)
            c.drawOval(b.centerX() - b.width() * 0.42f, b.bottom - b.height() * 0.05f, b.centerX() + b.width() * 0.42f, b.bottom + b.height() * 0.06f, p)
            p.maskFilter = null; true
        },
        colors = listOf(col("color", "Backdrop", 0xFFDCD6CF)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.WORD_WALLPAPER, "Word wallpaper", O,
        "Behind the element: rows of a big repeated word, alternately filled and outlined, sliding in opposite directions.",
        listOf(size("Text size", 0.35f), speed("Slides / loop", -4, 4, 1), ch("style", "Rows", 0, "Alternating", "All filled", "All outlined")),
        draw { c, p ->
            val fl = frame; val word = m.text.ifBlank { "STICKER" }.uppercase() + "  "
            // a camera that looks past the frame: the same rows go on over all it sees
            val v = ctx.view
            val area = RectF(fl).apply { if (v != null) union(v) }
            fill(p, col("bg")); c.drawRect(area, p)
            val ts = max(4f, min(fl.width(), fl.height()) * (0.06f + p("size") * 0.14f))
            p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val tw = p.measureText(word)
            if (tw < 1f) return@draw true
            val rowH = ts * 1.1f; val rows = (fl.height() / rowH).toInt() + 2; val fg = col("fg")
            val first = if (v == null) 0 else min(0, floor((area.top - fl.top) / rowH).toInt() - 1)
            val end = if (v == null) rows else max(rows, ceil((area.bottom - fl.top) / rowH).toInt() + 1)
            for (j in first until end) {
                val even = j.mod(2) == 0
                val dirn = if (even) 1f else -1f
                var x = fl.left - tw * 2f + fr(sp * t) * tw * dirn
                // whole words back, so they stay where they are in the frame
                if (v != null) while (x > area.left - tw) x -= tw
                val y = fl.top + (j + 0.85f) * rowH
                if (when (i("style")) { 1 -> true; 2 -> false; else -> even }) { p.style = Paint.Style.FILL } else { p.style = Paint.Style.STROKE; p.strokeWidth = max(1f, ts * 0.04f) }
                p.color = fg
                var guard = 0
                while (x < area.right + tw && guard < 1000) { c.drawText(word, x, y, p); x += tw; guard++ }
            }
            true
        },
        colors = listOf(col("bg", "Background", 0xFF151827), col("fg", "Text", 0xFF5CE1E6)), blend = ModBlend.BEHIND, clip = false, text = "STICKER",
    )
}
