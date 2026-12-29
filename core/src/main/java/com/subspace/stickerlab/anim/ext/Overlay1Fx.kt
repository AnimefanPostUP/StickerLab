package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Half a maple leaf's outline from the tip to the stem, x and y (the other half is its mirror). */
private val MAPLE = floatArrayOf(0f, -1f, 0.2f, -0.55f, 0.45f, -0.65f, 0.4f, -0.3f, 0.95f, -0.35f, 0.75f, 0f, 0.85f, 0.2f, 0.3f, 0.45f, 0.35f, 0.65f, 0.06f, 0.55f, 0.06f, 1f)

// ---- helpers (private to this file) ----------------------------------------------------------------

private fun o1Glow(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int) {
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x, y, max(1f, r), col, col and 0xFFFFFF, Shader.TileMode.CLAMP)
    c.drawCircle(x, y, max(1f, r), p); p.shader = null
}

/** Slope dx/dy of a slanted fall from the "angle" setting. */
private fun Gx.o1Slope(): Float = tan(Math.toRadians(p("angle").coerceIn(-70f, 70f).toDouble())).toFloat()

/** x of a slanted falling thing at height [y]: spread so the whole frame stays covered. */
private fun Gx.o1RainX(k: Int, y: Float, s: Float, salt: Int): Float {
    val f = frame; val a = abs(s) * f.height()
    return f.left - a / 2f + hash(k, salt) * (f.width() + a) + s * (y - f.centerY())
}

private fun Gx.o1Bolt(path: Path, x0: Float, y0: Float, x1: Float, y1: Float, hs: Int, depth: Int, fork: Float = 0.25f) {
    val segs = 10
    val dx = (x1 - x0) / segs; val dy = (y1 - y0) / segs
    val sl = sqrt(dx * dx + dy * dy)
    val jit = sl * 0.9f
    path.moveTo(x0, y0)
    for (s in 1..segs) {
        val nx = if (s == segs) x1 else x0 + dx * s + (hash(hs, s, 1) - 0.5f) * jit
        val ny = if (s == segs) y1 else y0 + dy * s + (hash(hs, s, 2) - 0.5f) * jit * 0.4f
        path.lineTo(nx, ny)
        if (depth < 2 && s in 2 until segs && hash(hs, s, 3) < fork) {
            val bl = sl * segs * 0.35f
            val bx = nx + (hash(hs, s, 4) - 0.5f) * bl * 1.6f
            val by = ny + bl * (0.4f + 0.6f * hash(hs, s, 5))
            o1Bolt(path, nx, ny, bx, by, hs * 31 + s + 7, depth + 1, fork)
            path.moveTo(nx, ny)
        }
    }
}

/** Overlay effects, weather and sky: all drawn over the frame and looping. */
fun GenReg.overlay1Fx() {
    val O = EffectGroup.OVERLAY
    /** How much of something an effect has (×1 = as made). */
    fun of(key: String, label: String, max: Float, min: Float = 0f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")
    fun cnt(def: Int, mx: Int = 80) = n("count", "Amount", 1, mx, def, TrackHint.PLAIN)

    fx(
        EffectType.SLEET, "Sleet", O, "Slanted icy rain mixed with small white pellets.",
        listOf(cnt(70, 250), size("Streak length", 0.4f), speed("Falls / loop", 1, 6, 2), ang("angle", "Slant", 20f), of("pellets", "Pellets", 3f), lineW(), seed()),
        draw { c, p ->
            val fr0 = frame; val L = (0.03f + p("size") * 0.08f) * u; val s = o1Slope()
            val inv = 1f / sqrt(1f + s * s); val rain = col("rain"); val ice = col("ice")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - L + q * (fr0.height() + 2f * L)
                val x = o1RainX(k, y, s, 2)
                stroke(p, withA(rain, 0x90), max(1f, u * 0.0022f))
                c.drawLine(x, y, x - s * L * inv, y - L * inv, p)
            }
            for (k in 0 until (i("count") / 3 * p("pellets")).toInt()) {
                val q = fr(sp * t + hash(k, 11))
                val y = fr0.top + q * fr0.height()
                val x = o1RainX(k, y, s * 0.6f, 12) + u * 0.006f * osc(2, hash(k, 13))
                fill(p, withA(ice, 0xEE)); c.drawCircle(x, y, u * (0.002f + 0.003f * hash(k, 14)), p)
            }
            true
        },
        colors = listOf(col("rain", "Rain", 0xFFBCD8F0), col("ice", "Pellets", 0xFFFFFFFF)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HAILSTORM, "Hailstorm", O, "White hail bouncing and shattering on impact.",
        listOf(cnt(40, 150), size("Hail size", 0.4f), speed("Falls / loop", 1, 6, 2), ang("angle", "Slant", 0f), n("shards", "Shards", 0, 12, 5, TrackHint.PLAIN), seed()),
        draw { c, p ->
            val fr0 = frame; val r = (0.004f + p("size") * 0.01f) * u; val s = o1Slope(); val ice = col("ice"); val shards = i("shards")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val ground = fr0.bottom - hash(k, 2) * 0.12f * fr0.height()
                var x = o1RainX(k, ground, s, 3)
                val dir = if (hash(k, 4) < 0.5f) -1f else 1f
                if (q < 0.7f) {
                    val a = q / 0.7f
                    val y = fr0.top - r + a * a * (ground - fr0.top + r)
                    if (s != 0f) x = o1RainX(k, y, s, 3)
                    fill(p, withA(ice, 0xF0)); c.drawCircle(x, y, r, p)
                    fill(p, 0x40BFD8FF); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.5f, p)
                } else if (q < 0.85f) {
                    val b = (q - 0.7f) / 0.15f
                    x += dir * b * r * 4f
                    val y = ground - r - 4f * b * (1f - b) * r * (3f + 5f * hash(k, 5))
                    fill(p, withA(ice, 0xF0)); c.drawCircle(x, y, r * (1f - 0.3f * b), p)
                } else {
                    val e = (q - 0.85f) / 0.15f
                    x += dir * r * 4f
                    fill(p, withA(col("shard"), (255 * (1f - e)).toInt()))
                    for (j in 0 until shards) {
                        val a = -PIF * (j + 0.5f) / shards.toFloat()
                        val sx = x + cos(a) * e * r * 6f
                        val sy = ground - r + sin(a) * e * r * 6f + e * e * r * 5f
                        c.drawCircle(sx, sy, r * 0.35f, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("ice", "Hail", 0xFFFFFFFF), col("shard", "Shards", 0xFFE8F4FF)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BLIZZARD, "Blizzard whiteout", O, "Heavy fast snow with wind streaks and low contrast.",
        listOf(cnt(110, 300), amount("Whiteout", 0.5f), speed("Falls / loop", 1, 6, 3), ang("angle", "Wind", 55f), of("flake", "Flake size", 5f, 0.3f), seed()),
        draw { c, p ->
            val fr0 = frame; val s = o1Slope(); val snow = col("snow"); val fs = p("flake")
            val veil = 0.8f + 0.2f * pulse(2)
            fill(p, withA(col("veil"), (110 * amt * veil).toInt())); c.drawRect(fr0, p)
            val inv = 1f / sqrt(1f + s * s)
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - u * 0.05f + q * (fr0.height() + u * 0.1f)
                val x = o1RainX(k, y, s, 2)
                if (k % 4 == 0) {
                    val L = u * (0.05f + 0.1f * hash(k, 3))
                    stroke(p, withA(snow, 0x70), max(1f, u * 0.003f)); c.drawLine(x, y, x - s * L * inv, y - L * inv, p)
                } else {
                    fill(p, withA(snow, 150 + (90 * hash(k, 4)).toInt()))
                    c.drawCircle(x + u * 0.01f * osc(2, hash(k, 5)), y, u * (0.002f + 0.005f * hash(k, 6)) * fs, p)
                }
            }
            true
        },
        colors = listOf(col("snow", "Snow", 0xFFFFFFFF), col("veil", "Whiteout", 0xFFE6EEF8)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FORK_SKY, "Lightning fork sky", O, "Branching bolts across the frame with sky flashes.",
        listOf(amount("Sky flash", 0.6f), speed("Flashes / loop", 1, 6, 2), n("bolts", "Bolts", 1, 5, 1, TrackHint.PLAIN), f("fork", "Forks", 0f, 0.6f, 0.25f), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val fl = n * t; val idx = floor(fl).toInt().coerceIn(0, n - 1); val lo = fl - floor(fl)
            val dur = 0.45f
            if (lo > dur) return@draw false
            val base = 1f - lo / dur
            val inten = base * base * (0.7f + 0.3f * sin(TAU * lo * 7f))
            fill(p, withA(col("sky"), (130 * inten * amt).toInt())); c.drawRect(fr0, p)
            val path = Path()
            for (b in 0 until i("bolts").coerceAtLeast(1)) {
                val hb = idx + b * 64
                val x0 = fr0.left + fr0.width() * (0.2f + 0.6f * hash(hb, 1))
                val x1 = x0 + (hash(hb, 2) - 0.5f) * fr0.width() * 0.5f
                val y1 = fr0.top + fr0.height() * (0.75f + 0.25f * hash(hb, 3))
                o1Bolt(path, x0, fr0.top, x1, y1, hb * 97 + 5, 0, p("fork"))
            }
            stroke(p, withA(col("bolt"), (90 * inten).toInt()), u * 0.03f); c.drawPath(path, p)
            stroke(p, withA(col("bolt"), (200 * inten).toInt()), u * 0.01f); c.drawPath(path, p)
            stroke(p, withA(0xFFFFFFFF.toInt(), (255 * inten).toInt()), u * 0.0035f); c.drawPath(path, p)
            true
        },
        colors = listOf(col("bolt", "Bolt", 0xFFB8C8FF), col("sky", "Sky flash", 0xFFA0B0FF)),
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.RAINBOW_AFTER, "Rainbow after rain", O, "A faint rainbow fading in through a clearing mist.",
        listOf(amount("Rainbow", 0.6f), size("Width", 0.4f), f("mist", "Mist", 0f, 1f, 0.5f, TrackHint.OPACITY), speed("Times / loop", 1, 4, 1), of("arc", "Bow size", 1.6f, 0.4f),
            ch("order", "Colors", 0, "Red outside", "Red inside"), b("double", "Second bow", false), seed()),
        draw { c, p ->
            val fr0 = frame; val pl = pulse(n)
            val mist = p("mist")
            if (mist > 0f) { fill(p, withA(0xFFEEF4FF.toInt(), (95 * mist * (1f - pl)).toInt())); c.drawRect(fr0, p) }
            val R = max(fr0.width(), fr0.height()) * 0.7f * p("arc"); val flip = i("order") == 1
            val bw = R * (0.025f + 0.04f * p("size"))
            val cxx = fr0.centerX(); val cyy = fr0.bottom + R * 0.25f
            val rect = RectF()
            // the second bow: outside the first, fainter, its colors the other way round
            for (bow in 0..(if (i("double") == 1) 1 else 0)) for (b in 0 until 7) {
                val rr = if (bow == 0) R - b * bw else R + (10 - b) * bw
                val hue = (if (flip != (bow == 1)) 6 - b else b) * 0.11f
                rect.set(cxx - rr, cyy - rr, cxx + rr, cyy + rr)
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE
                p.color = fromHsv(hue, 0.65f, 1f, ((if (bow == 0) 170 else 80) * amt * pl).toInt())
                p.strokeWidth = bw * 1.05f
                p.maskFilter = android.graphics.BlurMaskFilter(max(1f, bw * 0.5f), android.graphics.BlurMaskFilter.Blur.NORMAL)
                c.drawArc(rect, 180f, 180f, false, p)
            }
            p.maskFilter = null
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FOG_ROLLING, "Fog rolling", O, "Low fog banks drifting slowly through the frame.",
        listOf(cnt(5, 14), amount("Density", 0.5f), size("Bank size", 0.5f), speed("Drifts / loop", 1, 4, 1), ch("way", "Drifts to", 0, "Right", "Left"),
            f("level", "Height", -0.5f, 1f, 0f), f("flat", "Bank height", 0.1f, 1f, 0.38f), seed()),
        draw { c, p ->
            val fr0 = frame; val W = fr0.width(); val cc = col("fog"); val sg = if (i("way") == 1) -sp else sp
            for (k in 0 until i("count")) {
                val r = W * (0.2f + p("size") * 0.3f) * (0.7f + 0.6f * hash(k, 1))
                val span = W + 2f * r
                val x = fr0.left - r + fr(sg * t + hash(k, 2)) * span
                val y = fr0.top + fr0.height() * (0.45f + 0.5f * hash(k, 3)) + fr0.height() * 0.03f * osc(1 + k % 2, hash(k, 4)) - fr0.height() * p("level")
                for (rep in 0..1) {
                    val xx = x - rep * span
                    if (xx + r < fr0.left || xx - r > fr0.right) continue
                    c.save(); c.translate(xx, y); c.scale(1f, p("flat"))
                    val col0 = withA(cc, (A(cc) * amt * 0.8f).toInt())
                    p.reset(); p.isAntiAlias = true
                    p.shader = RadialGradient(0f, 0f, r, col0, col0 and 0xFFFFFF, Shader.TileMode.CLAMP)
                    c.drawCircle(0f, 0f, r, p); p.shader = null
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("fog", "Fog", 0xFFDCE4EC)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DUST_DEVIL, "Dust devil", O, "A small spinning column of dust crossing.",
        listOf(cnt(90, 300), size("Height", 0.5f), speed("Crossings / loop", 1, 3, 1), ch("way", "Crosses to", 0, "Right", "Left"),
            ch("shape", "Shape", 0, "Column", "Funnel"), of("wide", "Width", 4f, 0.3f), f("lean", "Lean", -1f, 1f, 0f), seed()),
        draw { c, p ->
            val fr0 = frame; val colH = fr0.height() * (0.35f + p("size") * 0.5f)
            val baseR = fr0.width() * 0.04f * p("wide"); val funnel = i("shape") == 1; val lean = p("lean") * colH * 0.6f; val cc = col("dust")
            val cxx = fr0.left - baseR * 3f + fr((if (i("way") == 1) -sp else sp) * t) * (fr0.width() + baseR * 6f)
            for (k in 0 until i("count")) {
                val hg = hash(k, 5); val q = if (funnel) hg else hash(k, 1)
                val spin = 2 + k % 3
                val a = TAU * (spin * t + hash(k, 2))
                val rr = baseR * (0.25f + 2.2f * q) * (0.6f + 0.4f * hash(k, 3))
                val x = cxx + rr * cos(a) + lean * hg
                val y = fr0.bottom - hg * colH + baseR * 0.4f * sin(a)
                val front = 0.5f + 0.5f * sin(a)
                fill(p, withA(cc, (60 + 140 * front).toInt()))
                c.drawCircle(x, y, u * (0.003f + 0.006f * front) * (0.6f + 0.8f * hash(k, 6)), p)
            }
            true
        },
        colors = listOf(col("dust", "Dust", 0xFFC8A878)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.MONSOON_STREAKS, "Monsoon streaks", O, "Dense heavy rain with splashes at the bottom edge.",
        listOf(cnt(150, 400), size("Streak length", 0.5f), speed("Falls / loop", 1, 6, 3), ang("angle", "Slant", 8f), of("splash", "Splashes", 4f), lineW(), seed()),
        draw { c, p ->
            val fr0 = frame; val L = (0.05f + p("size") * 0.1f) * u; val s = o1Slope()
            val inv = 1f / sqrt(1f + s * s); val rain = col("rain"); val spl = col("splash")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - L + q * (fr0.height() + 2f * L)
                val x = o1RainX(k, y, s, 2)
                stroke(p, withA(rain, 0x80), max(1f, u * 0.0025f))
                c.drawLine(x, y, x - s * L * inv, y - L * inv, p)
            }
            for (k in 0 until (i("count") / 4 * p("splash")).toInt()) {
                val ph = fr(sp * t + hash(k, 21))
                if (ph > 0.35f) continue
                val e = ph / 0.35f
                val x = fr0.left + hash(k, 22) * fr0.width(); val y = fr0.bottom - hash(k, 23) * u * 0.02f
                stroke(p, withA(spl, (200 * (1f - e)).toInt()), max(1f, u * 0.002f))
                for (j in 0 until 3) {
                    val a = -PIF * (0.2f + 0.3f * j)
                    val d = e * u * 0.02f
                    c.drawLine(x + cos(a) * d * 0.5f, y + sin(a) * d * 0.5f, x + cos(a) * d, y + sin(a) * d + e * e * u * 0.008f, p)
                }
            }
            true
        },
        colors = listOf(col("rain", "Rain", 0xFFB4CCE0), col("splash", "Splashes", 0xFFDCEAF8)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BLOSSOM_FALL, "Cherry blossom fall", O, "Pink petals drifting down on wind.",
        listOf(cnt(30, 120), size("Petal size", 0.4f), speed("Falls / loop", 1, 4, 1), f("wind", "Wind", -1f, 1f, 0.4f),
            ch("shape", "Shape", 0, "Petal", "Flower", "Round petal"), n("spin", "Tumbling", 0, 4, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.008f + p("size") * 0.02f) * u
            val a = col("petal"); val b = col("blush"); val path = Path()
            val spin = i("spin")
            when (i("shape")) {
                1 -> for (j in 0 until 5) {
                    val an = TAU * j / 5f; val px = sin(an) * 0.62f; val py = -cos(an) * 0.62f
                    path.addCircle(px, py, 0.42f, Path.Direction.CW)
                }
                2 -> path.addOval(-0.7f, -1f, 0.7f, 1f, Path.Direction.CW)
                else -> { path.moveTo(0f, -1f); path.quadTo(0.9f, -0.5f, 0.15f, 1f); path.lineTo(0f, 0.7f); path.lineTo(-0.15f, 1f); path.quadTo(-0.9f, -0.5f, 0f, -1f) }
            }
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - s * 2f + q * (fr0.height() + s * 4f)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 3f * osc(1 + k % 2, hash(k, 3)) + q * p("wind") * fr0.width() * 0.15f
                val flip = max(0.2f, abs(cos(TAU * ((1 + k % 3) * t + hash(k, 4)))))
                c.save(); c.translate(x, y); c.rotate(360f * hash(k, 5) + 360f * (k % 3 - 1) * spin * t); c.scale(s * flip, s)
                fill(p, mix(a, b, hash(k, 6))); c.drawPath(path, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("petal", "Petal", 0xFFFFA8C8), col("blush", "Blush", 0xFFFFE4EE)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.AUTUMN_DRIFT, "Autumn leaves drift", O, "Orange and red leaves tumbling across.",
        listOf(cnt(22, 80), size("Leaf size", 0.4f), speed("Crossings / loop", 1, 4, 1), ch("shape", "Leaf", 0, "Pointed", "Maple", "Round"),
            ch("way", "Drifts to", 0, "Right", "Left"), f("fall", "Falls by", 0f, 1f, 0.25f), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.012f + p("size") * 0.025f) * u; val path = Path()
            when (i("shape")) {
                1 -> {
                    // five lobes with a stem at the bottom
                    path.moveTo(0f, -1f)
                    for (j in 1 until MAPLE.size / 2) path.lineTo(MAPLE[j * 2], MAPLE[j * 2 + 1])
                    for (j in MAPLE.size / 2 - 1 downTo 1) path.lineTo(-MAPLE[j * 2], MAPLE[j * 2 + 1])
                    path.close()
                }
                2 -> path.addOval(-0.75f, -0.8f, 0.75f, 0.7f, Path.Direction.CW)
                else -> { path.moveTo(0f, -1f); path.quadTo(0.95f, -0.2f, 0f, 1f); path.quadTo(-0.95f, -0.2f, 0f, -1f) }
            }
            val left = i("way") == 1; val fall = p("fall")
            val cs = intArrayOf(col("a"), col("b"), col("c"))
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = if (left) fr0.right + s * 2f - q * (fr0.width() + s * 4f) else fr0.left - s * 2f + q * (fr0.width() + s * 4f)
                val y = fr0.top + hash(k, 2) * fr0.height() * 0.75f + q * fr0.height() * fall + fr0.height() * 0.05f * osc(2 + k % 2, hash(k, 3))
                val dir = if (k % 2 == 0) 1 else -1
                c.save(); c.translate(x, y); c.rotate(dir * 360f * (1 + k % 3) * t + 360f * hash(k, 4))
                c.scale(s * (0.5f + 0.5f * abs(cos(TAU * ((1 + k % 2) * t + hash(k, 5))))), s)
                fill(p, cs[k % 3]); c.drawPath(path, p)
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.color = 0x66402010; p.strokeWidth = 0.08f
                c.drawLine(0f, -1f, 0f, 1f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("a", "Leaf 1", 0xFFE8721C), col("b", "Leaf 2", 0xFFC8301C), col("c", "Leaf 3", 0xFFE8B422)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.POLLEN_HAZE, "Pollen haze", O, "Yellow floating specks with soft glow.",
        listOf(cnt(40, 150), amount("Haze", 0.4f), size("Glow size", 0.4f), speed("Rises / loop", 1, 3, 1), ch("way", "Drifts", 0, "Up", "Down"), of("sway", "Sway", 6f), seed()),
        draw { c, p ->
            val fr0 = frame; val cc = col("pollen"); val s = (0.004f + p("size") * 0.012f) * u; val down = i("way") == 1; val sway = p("sway")
            fill(p, withA(cc, (36 * amt).toInt())); c.drawRect(fr0, p)
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1)); val up = if (down) 1f - q else q
                val y = fr0.bottom + s * 4f - up * (fr0.height() + s * 8f)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 5f * osc(1 + k % 2, hash(k, 3)) * sway
                val life = sin(PIF * q)
                val tw = 0.7f + 0.3f * osc(2 + k % 3, hash(k, 4))
                o1Glow(c, p, x, y, s * 4f, withA(cc, (170 * life * tw).toInt()))
                fill(p, withA(mix(cc, -1, 0.5f), (255 * life).toInt())); c.drawCircle(x, y, s, p)
            }
            true
        },
        colors = listOf(col("pollen", "Pollen", 0xFFFFE04A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.FROST_CRYSTALS, "Frost crystals fall", O, "Tiny hexagonal snow crystals twinkling as they drift.",
        listOf(cnt(26, 90), size("Crystal size", 0.4f), speed("Falls / loop", 1, 4, 1), n("arms", "Arms", 3, 12, 6, TrackHint.PLAIN),
            ch("style", "Crystal", 0, "Barbed", "Plain star", "Feathered"), f("wind", "Wind", -1f, 1f, 0f), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s = (0.01f + p("size") * 0.025f) * u; val cc = col("ice"); val arms = i("arms").coerceAtLeast(3); val style = i("style"); val wind = p("wind") * fr0.width() * 0.4f
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - s * 2f + q * (fr0.height() + s * 4f)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 2.5f * osc(1 + k % 2, hash(k, 3)) + (q - 0.5f) * wind
                val tw = 0.45f + 0.55f * (0.5f + 0.5f * sin(TAU * ((1 + k % 3) * t + hash(k, 4))))
                val ss = s * (0.6f + 0.6f * hash(k, 5))
                stroke(p, withA(cc, (255 * tw).toInt()), max(1f, ss * 0.12f))
                c.save(); c.translate(x, y); c.rotate(360f * (if (k % 2 == 0) 1 else -1) * t + 60f * hash(k, 6))
                for (arm in 0 until arms) {
                    c.drawLine(0f, 0f, ss, 0f, p)
                    if (style != 1) {
                        c.drawLine(ss * 0.55f, 0f, ss * 0.8f, ss * 0.22f, p)
                        c.drawLine(ss * 0.55f, 0f, ss * 0.8f, -ss * 0.22f, p)
                    }
                    if (style == 2) for (j in 0..1) {
                        val b = ss * (0.25f + 0.55f * j)
                        c.drawLine(b, 0f, b + ss * 0.2f, ss * 0.2f, p); c.drawLine(b, 0f, b + ss * 0.2f, -ss * 0.2f, p)
                    }
                    c.rotate(360f / arms)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("ice", "Crystal", 0xFFD8F0FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.AURORA_CURTAINS, "Aurora curtains", O, "Green and violet ribbons waving at the top.",
        listOf(amount("Brightness", 0.8f), size("Height", 0.5f), speed("Waves / loop", 0, 4, 1), ch("edge", "Hangs from", 0, "Top", "Bottom"), of("waves", "Folds", 4f, 0.3f), seed()),
        draw { c, p ->
            val fr0 = frame; val W = fr0.width(); val hh = fr0.height() * (0.3f + p("size") * 0.5f)
            val step = max(2f, W / 110f); val nx = (W / step).toInt() + 1
            val cols = intArrayOf(col("a"), col("b")); val folds = p("waves")
            c.save()
            if (i("edge") == 1) c.scale(1f, -1f, 0f, fr0.centerY())
            for (ci in 0..1) {
                val cc = cols[ci]
                p.reset(); p.isAntiAlias = false
                p.shader = LinearGradient(0f, fr0.top, 0f, fr0.top + hh, intArrayOf(withA(cc, 0), withA(cc, 255), withA(cc, 190), withA(cc, 0)), floatArrayOf(0f, 0.25f, 0.55f, 1f), Shader.TileMode.CLAMP)
                for (j in 0 until nx) {
                    val xx = fr0.left + j * step; val u0 = j.toFloat() / nx
                    val v = 0.5f + 0.5f * sin(TAU * (u0 * (1.5f + ci) * folds + sp * t + hash(ci, 2)))
                    val inten = v * v * (0.75f + 0.25f * hash(j, 10 + ci))
                    p.alpha = (255 * amt * inten).toInt().coerceIn(0, 255)
                    val dy = hh * 0.15f * sin(TAU * (u0 * 3f * folds + ci + sp * t))
                    c.save(); c.translate(0f, dy); c.drawRect(xx, fr0.top, xx + step + 1f, fr0.top + hh, p); c.restore()
                }
                p.shader = null
            }
            c.restore()
            true
        },
        colors = listOf(col("a", "Ribbon 1", 0xFF40FF90), col("b", "Ribbon 2", 0xFF9050FF)),
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.STARRY_SWIRL, "Starry night swirl", O, "Swirling blue sky with bright star halos.",
        listOf(cnt(14, 40), amount("Swirl", 0.6f), speed("Turns / loop", 1, 3, 1), n("arcs", "Strokes per ring", 1, 8, 3, TrackHint.PLAIN), of("star", "Star size", 4f, 0.3f), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val cxx = fr0.centerX(); val cyy = fr0.centerY(); val R = max(fr0.width(), fr0.height()) * 0.6f
            val ca = col("sky"); val cb = col("glow"); val rect = RectF(); val arcs = i("arcs").coerceAtLeast(1); val big = p("star")
            for (ring in 0 until 6) {
                val rr = R * (0.12f + ring * 0.15f); val dir = if (ring % 2 == 0) 1 else -1
                rect.set(cxx - rr, cyy - rr, cxx + rr, cyy + rr)
                c.save(); c.rotate(dir * 360f * n * t, cxx, cyy)
                stroke(p, withA(mix(ca, cb, ring / 6f), (150 * amt).toInt()), u * (0.012f + 0.004f * ring))
                for (j in 0 until arcs) c.drawArc(rect, 360f / arcs * j + 20f * ring, 210f / arcs, false, p)
                c.restore()
            }
            for (k in 0 until i("count")) {
                val x = fr0.left + hash(k, 1) * fr0.width(); val y = fr0.top + hash(k, 2) * fr0.height()
                val tw = 0.5f + 0.5f * sin(TAU * ((1 + k % 3) * t + hash(k, 3)))
                val r = u * (0.012f + 0.02f * hash(k, 4)) * big
                o1Glow(c, p, x, y, r * 2f, withA(cb, (170 * (0.4f + 0.6f * tw)).toInt()))
                fill(p, 0xFFFFFFFF.toInt()); c.drawCircle(x, y, r * 0.22f, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF2848B8), col("glow", "Star glow", 0xFFFFF0A0)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.ECLIPSE_CORONA, "Eclipse corona", O, "A dark disc with a flaring ring around it.",
        listOf(size("Disc size", 0.4f), amount("Glow", 0.8f), speed("Flare turns", 0, 4, 1), n("rays", "Rays", 0, 80, 28, TrackHint.PLAIN), f("bead", "Flare", 0f, 1f, 1f), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val r = (0.15f + p("size") * 0.4f) * rad; val x = cx; val y = cy; val cc = col("corona")
            val big = r * 2.6f; val rays = i("rays")
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, big, intArrayOf(0, 0, withA(cc, (230 * amt).toInt()), withA(cc, (70 * amt).toInt()), 0),
                floatArrayOf(0f, r * 0.97f / big, r * 1.03f / big, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, big, p); p.shader = null
            for (j in 0 until rays) {
                val a = TAU * j / rays.toFloat()
                val len = r * (0.25f + 1.1f * hash(j, 1)) * (0.75f + 0.25f * osc(1 + j % 3, hash(j, 2)))
                stroke(p, withA(cc, (110 * amt).toInt()), u * 0.004f)
                c.drawLine(x + cos(a) * r, y + sin(a) * r, x + cos(a) * (r + len), y + sin(a) * (r + len), p)
            }
            fill(p, col("disc")); c.drawCircle(x, y, r, p)
            val fa = TAU * (sp * t + 0.125f)
            o1Glow(c, p, x + cos(fa) * r, y + sin(fa) * r, r * 0.6f, withA(0xFFFFFFFF.toInt(), (240 * amt * p("bead")).toInt()))
            true
        },
        colors = listOf(col("corona", "Corona", 0xFFFFC878), col("disc", "Disc", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SOLAR_FLARE_ARC, "Solar flare arc", O, "Looped plasma arcs rising from an edge.",
        listOf(cnt(4, 12), size("Arc height", 0.5f), speed("Flares / loop", 1, 4, 1), ch("edge", "Edge", 0, "Bottom", "Top", "Left", "Right"), of("wide", "Arc width", 4f, 0.3f), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val path = Path(); val hot = col("hot"); val cool = col("cool")
            c.save()
            val off = (fr0.width() - fr0.height()) * 0.5f
            when (i("edge")) {
                1 -> c.scale(1f, -1f, 0f, fr0.centerY())
                2 -> { c.translate(-off, 0f); c.rotate(90f, fr0.centerX(), fr0.centerY()) }
                3 -> { c.translate(off, 0f); c.rotate(-90f, fr0.centerX(), fr0.centerY()) }
            }
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1)); val life = sin(PIF * q)
                val xc = fr0.left + (0.1f + 0.8f * hash(k, 2)) * fr0.width()
                val hw = fr0.width() * (0.05f + 0.08f * hash(k, 3)) * p("wide")
                val hh = fr0.height() * (0.1f + 0.3f * p("size") * (0.5f + hash(k, 4))) * life
                path.reset(); path.moveTo(xc - hw, fr0.bottom)
                path.cubicTo(xc - hw * 0.8f, fr0.bottom - hh * 1.35f, xc + hw * 0.8f, fr0.bottom - hh * 1.35f, xc + hw, fr0.bottom)
                stroke(p, withA(cool, (90 * life).toInt()), u * 0.035f); c.drawPath(path, p)
                stroke(p, withA(hot, (200 * life).toInt()), u * 0.014f); c.drawPath(path, p)
                stroke(p, withA(0xFFFFFFFF.toInt(), (230 * life).toInt()), u * 0.005f); c.drawPath(path, p)
            }
            c.restore()
            true
        },
        colors = listOf(col("hot", "Hot", 0xFFFFE070), col("cool", "Cool", 0xFFFF4010)),
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.TWIN_MOONS, "Twin moons", O, "Two moons crossing the sky at different speeds.",
        listOf(size("Moon size", 0.4f), speed("Crossings / loop", 1, 3, 1), f("phase", "Phase", 0.1f, 1f, 1f), f("level", "Height", -0.7f, 0.3f, 0f), of("halo", "Halo", 2.5f), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.04f + p("size") * 0.08f) * u
            val phase = p("phase"); val halo = p("halo")
            for (m in 0..1) {
                val r = if (m == 0) s else s * 0.6f
                val kk = if (m == 0) sp else -(2 * sp)
                val px = fr(kk * t + 0.25f * (m + 1))
                val x = fr0.left - r * 2f + px * (fr0.width() + r * 4f)
                val y = fr0.top + fr0.height() * (if (m == 0) 0.3f else 0.18f) - fr0.height() * 0.12f * sin(PIF * px) - fr0.height() * p("level")
                val cc = col(if (m == 0) "moonA" else "moonB")
                o1Glow(c, p, x, y, r * 2.4f, withA(cc, (90 * halo).toInt()))
                c.save()
                if (phase < 1f) {
                    // a crescent: the moon without a disc shifted over it
                    val lit = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
                    lit.op(Path().apply { addCircle(x + 2f * r * phase, y, r, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                    c.clipPath(lit)
                }
                fill(p, cc); c.drawCircle(x, y, r, p)
                fill(p, 0x28000000)
                for (j in 0 until 4) c.drawCircle(x + r * (hash(j, 30 + m) - 0.5f) * 1.1f, y + r * (hash(j, 40 + m) - 0.5f) * 1.1f, r * (0.1f + 0.12f * hash(j, 50 + m)), p)
                c.restore()
            }
            true
        },
        colors = listOf(col("moonA", "Moon 1", 0xFFF4EED8), col("moonB", "Moon 2", 0xFFB8D0F0)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.WISH_STARS, "Falling stars wish", O, "Slow bright stars drifting down with sparkle tails.",
        listOf(cnt(8, 30), size("Star size", 0.4f), speed("Falls / loop", 1, 3, 1), f("slant", "Slant", -1f, 1f, -0.2f),
            n("points", "Points", 3, 10, 4, TrackHint.PLAIN), of("tail", "Tail length", 4f, 0.2f), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.01f + p("size") * 0.02f) * u; val cc = col("star"); val path = Path(); val pts = i("points").coerceAtLeast(3); val tail = p("tail")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x0 = fr0.left + hash(k, 2) * fr0.width() * 1.2f - fr0.width() * 0.1f
                val dx = fr0.width() * p("slant"); val dy = fr0.height() + s * 6f
                val life = sin(PIF * q)
                val drawn = ownTrail(c, 20, s * 1.4f, withA(cc, (220 * life).toInt())) { f, o ->
                    val qq = q - f * 0.132f * tail
                    o.set(x0 + qq * dx + s * 0.5f * osc(3, hash(k, 3) + f * 0.55f), fr0.top - s * 3f + qq * dy)
                }
                if (!drawn) for (j in 11 downTo 1) {
                    val qq = q - j * 0.012f * tail
                    val x = x0 + qq * dx + s * 0.5f * osc(3, hash(k, 3) + j * 0.05f); val y = fr0.top - s * 3f + qq * dy
                    o1Glow(c, p, x, y, s * (0.3f + 1.2f * (1f - j / 12f)), withA(cc, (150 * life * (1f - j / 12f)).toInt()))
                }
                val x = x0 + q * dx; val y = fr0.top - s * 3f + q * dy
                val tw = 0.7f + 0.3f * osc(4, hash(k, 4))
                o1Glow(c, p, x, y, s * 2.2f, withA(cc, (130 * life * tw).toInt()))
                star(path, x, y, s, pts, 0.3f, TAU * t)
                fill(p, withA(0xFFFFFFFF.toInt(), (255 * life).toInt())); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("star", "Star", 0xFFFFE890)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.RUNES_FLOAT, "Magic runes float", O, "Glowing symbols drifting up and fading.",
        listOf(cnt(8, 30), size("Rune size", 0.4f), speed("Rises / loop", 1, 3, 1), ch("way", "Drift", 0, "Up", "Down"), n("strokes", "Strokes", 1, 6, 3, TrackHint.PLAIN),
            ch("ring", "Around it", 0, "Nothing", "Circle", "Diamond"), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s = (0.014f + p("size") * 0.03f) * u; val cc = col("rune"); val path = Path(); val down = i("way") == 1; val strokes = i("strokes"); val ring = i("ring")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val life = sin(PIF * q); val up = if (down) 1f - q else q
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 1.5f * osc(1 + k % 2, hash(k, 3))
                val y = fr0.bottom + s * 2f - up * (fr0.height() + s * 4f)
                path.reset(); path.moveTo(x, y - s); path.lineTo(x, y + s)
                for (j in 0 until strokes) {
                    val ya = y + (hash(k * 5 + j, 11) * 2f - 1f) * s; val yb = y + (hash(k * 5 + j, 12) * 2f - 1f) * s
                    val sg = if (hash(k * 5 + j, 13) < 0.5f) -1f else 1f
                    path.moveTo(x, ya); path.lineTo(x + sg * s * (0.3f + 0.5f * hash(k * 5 + j, 14)), yb)
                }
                if (ring == 1) path.addCircle(x, y, s * 1.5f, Path.Direction.CW)
                else if (ring == 2) { path.moveTo(x, y - s * 1.8f); path.lineTo(x + s * 1.3f, y); path.lineTo(x, y + s * 1.8f); path.lineTo(x - s * 1.3f, y); path.close() }
                o1Glow(c, p, x, y, s * 2f, withA(cc, (60 * life).toInt()))
                stroke(p, withA(cc, (120 * life).toInt()), s * 0.45f); c.drawPath(path, p)
                stroke(p, withA(mix(cc, -1, 0.6f), (255 * life).toInt()), s * 0.14f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("rune", "Rune", 0xFF60C8FF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.SOUL_WISPS, "Soul wisps", O, "Pale blue flames wandering with tails.",
        listOf(cnt(5, 20), size("Flame size", 0.4f), speed("Loops / loop", 1, 3, 1), of("wander", "Wandering", 3f), of("tail", "Tail length", 4f, 0.2f), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.01f + p("size") * 0.02f) * u; val cc = col("flame"); val path = Path(); val core = col("core"); val wander = p("wander"); val tail = p("tail")
            for (k in 0 until i("count")) {
                val fx1 = 1 + k % 2; val fy1 = 1 + (k + 1) % 2
                val hx = 0.15f + 0.7f * hash(k, 1); val hy = 0.2f + 0.6f * hash(k, 2)
                val ph1 = hash(k, 3); val ph2 = hash(k, 4)
                val drawn = ownTrail(c, 24, s * 1.6f, withA(cc, 210)) { f, o ->
                    val tt = t - f * 0.144f * tail
                    o.set(fr0.left + fr0.width() * (hx + 0.12f * wander * sin(TAU * (fx1 * n * tt + ph1))), fr0.top + fr0.height() * (hy + 0.1f * wander * sin(TAU * (fy1 * n * tt + ph2))))
                }
                for (j in (if (drawn) 0 else 12) downTo 0) {
                    val tt = t - j * 0.012f * tail
                    val x = fr0.left + fr0.width() * (hx + 0.12f * wander * sin(TAU * (fx1 * n * tt + ph1)))
                    val y = fr0.top + fr0.height() * (hy + 0.1f * wander * sin(TAU * (fy1 * n * tt + ph2)))
                    val f = 1f - j / 13f
                    if (j > 0) { o1Glow(c, p, x, y, s * (0.5f + 1.4f * f), withA(cc, (150 * f * f).toInt())); continue }
                    o1Glow(c, p, x, y, s * 3f, withA(cc, 120))
                    val fl = 1f + 0.12f * sin(TAU * (3 * t + hash(k, 5)))
                    path.reset(); path.moveTo(x, y - s * 2.2f * fl); path.quadTo(x + s * 1.2f, y - s * 0.2f, x, y + s)
                    path.quadTo(x - s * 1.2f, y - s * 0.2f, x, y - s * 2.2f * fl)
                    fill(p, withA(cc, 230)); c.drawPath(path, p)
                    fill(p, withA(core, 0xE6)); c.drawCircle(x, y, s * 0.45f, p)
                }
            }
            true
        },
        colors = listOf(col("flame", "Flame", 0xFF9CD8FF), col("core", "Core", 0xFFFFFFFF)), blend = ModBlend.ADD, clip = false,
    )
}
