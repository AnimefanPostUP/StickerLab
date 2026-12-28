package com.subspace.stickerlab.anim

import android.graphics.Color
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The third set of text effects ([com.subspace.stickerlab.data.MoreTextSpecs2]): letters moved,
 * turned, colored and swapped like in [TextFxMore]. Everything repeats a whole number of times per
 * loop, and the ones that come in also leave again, so the loop stays seamless.
 */
object TextFxMore2 {
    internal fun hash(a: Int, b: Int, c: Int): Float {
        var h = a * 374761393 + b * 668265263 + c * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    internal fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** A half sine from [lo] to [hi] (0 outside). */
    internal fun bump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

    internal fun hsv(hue: Float, sat: Float = 0.85f, v: Float = 1f, alpha: Int = 255): Int =
        Color.HSVToColor(alpha, floatArrayOf(((hue % 360f) + 360f) % 360f, sat, v))

    /** Comes in over the first part of every repeat, holds, and leaves again (as [TextFxMore]'s letters). */
    internal fun letterIn(m: Effect, tt: Float, pos: Float, n: Int): Float {
        val u = frac(tt * m.i("speed").coerceAtLeast(1))
        val h = m.p("hold").coerceIn(0f, 0.9f)
        val travel = (1f - h) / 2f
        val (ph, p) = when {
            u < travel -> 0 to u / travel
            u < travel + h -> 1 to 0f
            else -> 2 to (u - travel - h) / travel
        }
        val dur = 0.15f + 0.85f * (1f - m.p("spread"))
        val start = if (n <= 1) 0f else pos / (n - 1f) * (1f - dur)
        val x = smooth((p - start) / dur)
        return when (ph) { 0 -> x; 1 -> 1f; else -> 1f - x }
    }

    /** Turns letter [lk] by [deg] about a point [px] / [py] away from its center (instead of the center). */
    internal fun turnAbout(lk: TextLook, deg: Float, px: Float, py: Float) {
        val r = Math.toRadians(deg.toDouble())
        val c = cos(r).toFloat(); val s = sin(r).toFloat()
        lk.rot += deg
        lk.dx += px - (px * c - py * s)
        lk.dy += py - (px * s + py * c)
    }

    /** Ease-out with an overshoot of [over] (0 = none). */
    internal fun backOut(x: Float, over: Float): Float { val k = x - 1f; return 1f + (over + 1f) * k * k * k + over * k * k }

    internal fun bounceOut(x0: Float): Float {
        val x = x0.coerceIn(0f, 1f)
        val n1 = 7.5625f; val d1 = 2.75f
        return when {
            x < 1f / d1 -> n1 * x * x
            x < 2f / d1 -> { val k = x - 1.5f / d1; n1 * k * k + 0.75f }
            x < 2.5f / d1 -> { val k = x - 2.25f / d1; n1 * k * k + 0.9375f }
            else -> { val k = x - 2.625f / d1; n1 * k * k + 0.984375f }
        }
    }

    private const val KATA = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ0123456789"
    private const val SLOT = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789★♥7$"
    private val LEET = mapOf('A' to "4", 'E' to "3", 'I' to "1", 'O' to "0", 'S' to "5", 'T' to "7", 'B' to "8", 'G' to "6", 'L' to "1", 'Z' to "2")

    /** Applies the text effect [m] if it is one of this set; false = not one of them. */
    fun apply(m: Effect, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco): Boolean {
        val gl = l.glyphs
        val n = gl.size
        val h = l.glyphH
        val sp = m.i("speed").coerceAtLeast(1)
        val a = m.p("amount")
        val textColor = l.settings.colorArgb
        val left = gl.minOf { it.x }
        val right = gl.maxOf { it.x + it.width }
        val wid = max(1f, right - left)
        val midX = (left + right) / 2
        fun cy(g: TextPictures.Glyph) = g.baseline - l.ascent * 0.35f
        val midY = (gl.minOf { cy(it) } + gl.maxOf { cy(it) }) / 2
        fun pos(i: Int) = TextFxMore.ordered(m, i, n)
        /** The wave's phase at letter [i]: whole turns over the loop, shifted along the text. */
        val back = if (m.p("reverse") > 0.5f) -1f else 1f
        fun wave(i: Int, per: Float) = TAU * (sp * tt - back * i / per)
        val per = 2f + m.p("length") * 14f
        when (m.type) {
            // ---- loops -------------------------------------------------------------------------
            EffectType.TEXT_BOUNCE_ROW -> for (g in gl) looks[g.index].dy -= a * 0.5f * h * abs(sin(wave(g.index, per) / 2f))
            EffectType.TEXT_TILT_WAVE -> for (g in gl) looks[g.index].rot += a * 30f * sin(wave(g.index, per))
            EffectType.TEXT_SIZE_WAVE -> for (g in gl) {
                val k = 1f + a * 0.5f * sin(wave(g.index, per))
                if (m.i("axis") != 1) looks[g.index].sx *= k
                if (m.i("axis") != 2) looks[g.index].sy *= k
            }
            EffectType.TEXT_HANG -> for (g in gl) {
                // each letter hangs from its top and swings, a little later than the one before
                val deg = a * 25f * sin(TAU * sp * tt - g.index * m.p("spread") * 1.2f)
                // upside down: held at the foot
                turnAbout(looks[g.index], deg, 0f, if (back < 0f) l.ascent * 0.35f else -l.ascent * 0.6f)
            }
            EffectType.TEXT_BOIL -> {
                val steps = m.i("speed").coerceAtLeast(2)
                val step = Math.floorMod(floor(tt * steps).toInt(), steps)
                for (g in gl) {
                    val lk = looks[g.index]
                    val key = step + m.i("seed") * 211
                    lk.dx += (hash(g.index, key, 1) - 0.5f) * a * 0.08f * h
                    lk.dy += (hash(g.index, key, 2) - 0.5f) * a * 0.08f * h
                    lk.rot += (hash(g.index, key, 3) - 0.5f) * a * 10f
                }
            }
            EffectType.TEXT_SWAY -> for (g in gl) {
                val ph = TAU * sp * tt - g.index * m.p("spread")
                looks[g.index].dx += a * 0.2f * h * sin(ph)
                looks[g.index].rot += a * 8f * cos(ph)
            }
            EffectType.TEXT_CIRCLE -> for (g in gl) {
                val ang = TAU * sp * tt + g.index * TAU * m.p("spread") * 0.25f
                looks[g.index].dx += a * 0.2f * h * cos(ang)
                looks[g.index].dy += back * a * 0.2f * h * sin(ang) * (1f - m.p("flat"))
            }
            EffectType.TEXT_DOMINO -> {
                val u = frac(tt * sp)
                for (g in gl) {
                    val st = if (n <= 1) 0f else pos(g.index) / (n - 1f) * 0.45f
                    val k = smooth((u - st) / 0.12f) * (1f - smooth((u - 0.8f) / 0.15f))
                    // tips over its bottom right corner
                    turnAbout(looks[g.index], back * k * 80f * a.coerceAtLeast(0.1f), back * g.width / 2f, l.ascent * 0.35f)
                }
            }
            EffectType.TEXT_SPOTLIGHT -> {
                val w = 0.6f + m.p("width") * 2.5f
                // starts and ends well off the text, so the loop meets itself
                val p = -3f * w + frac(tt * sp) * (n - 1f + 6f * w)
                val dim = 1f - a * 0.85f
                for (g in gl) {
                    val pp = pos(g.index)
                    val light = exp(-(pp - p) * (pp - p) / (2f * w * w))
                    val lk = looks[g.index]
                    lk.alpha *= dim + (1f - dim) * light
                    val s = 1f + 0.15f * light * a
                    lk.sx *= s; lk.sy *= s
                    val tint = m.c("color")
                    if (Color.alpha(tint) > 0) lk.color = Gradients.lerpArgb(lk.color ?: textColor, tint, light)
                }
            }
            EffectType.TEXT_FLIPPING -> for (g in gl) {
                val c = cos(TAU * sp * tt - g.index * m.p("spread") * 1.5f)
                val k = if (abs(c) < 0.03f) (if (c < 0f) -0.03f else 0.03f) else c
                if (m.i("axis") == 1) looks[g.index].sy *= k else looks[g.index].sx *= k
            }
            EffectType.TEXT_DIZZY -> for (g in gl) {
                val ang = TAU * sp * tt + g.index * m.p("spread")
                val lk = looks[g.index]
                lk.dx += a * 0.12f * h * cos(ang); lk.dy += back * a * 0.12f * h * sin(ang)
                lk.rot += back * a * 12f * sin(ang)
            }
            EffectType.TEXT_BUBBLES -> for (g in gl) {
                val lk = looks[g.index]
                val ph = TAU * sp * tt + hash(g.index, 3, 5) * TAU
                lk.dy -= a * 0.2f * h * (0.5f + 0.5f * sin(ph))
                val s = 1f + a * 0.08f * sin(2f * ph)
                lk.sx *= s; lk.sy *= 2f - s
                if (m.p("glow") > 0f) { lk.glow = max(lk.glow, m.p("glow") * 0.6f); lk.glowColor = m.c("color") }
            }
            EffectType.TEXT_WORM -> {
                val k = TAU / (wid * (0.3f + m.p("length") * 1.7f))
                val amp = a * 0.3f * h
                val ph = TAU * sp * tt
                for (g in gl) {
                    val x = g.x + g.width / 2
                    val lk = looks[g.index]
                    lk.dy += amp * sin(k * x - back * ph)
                    lk.rot += Math.toDegrees(atan(amp * k * cos(k * x - back * ph)).toDouble()).toFloat()
                }
            }
            EffectType.TEXT_DANCE -> {
                val q = tt * sp * 4f
                val beat = floor(q).toInt()
                val u = frac(q)
                for (g in gl) {
                    val up = Math.floorMod(g.index + beat, 2) == 0
                    val lk = looks[g.index]
                    if (up) lk.dy -= a * 0.25f * h * sin(PIF * u)
                    lk.rot += (if (up) 1f else -1f) * m.p("tilt") * 14f * sin(PIF * u)
                    val side = m.p("step"); val squash = m.p("squash")
                    // the letters on the ground step left and right by turns
                    if (side > 0f) lk.dx += (if (Math.floorMod(beat, 2) == 0) 1f else -1f) * (if (up) 0.4f else 1f) * side * 0.25f * h * sin(PIF * u)
                    if (squash > 0f && !up) { val k = 0.4f * squash * sin(PIF * u); lk.sy *= 1f - k; lk.sx *= 1f + 0.6f * k; lk.dy += k * l.ascent * 0.35f }
                }
            }
            EffectType.TEXT_POPCORN -> for (g in gl) {
                val u = frac(tt * sp + hash(g.index, m.i("seed"), 9))
                val k = bump(u, 0f, 0.2f)
                val lk = looks[g.index]
                lk.dy -= a * 0.5f * h * k
                val s = 1f + 0.3f * a * k * m.p("grow")
                lk.sx *= s; lk.sy *= s
                lk.rot += (hash(g.index, 4, 9) - 0.5f) * 40f * a * k * m.p("spin")
            }
            EffectType.TEXT_SHUFFLE -> {
                val q = tt * sp
                val cycle = floor(q).toInt()
                val u = frac(q)
                val k = when {
                    u < 0.25f -> smooth(u / 0.25f)
                    u < 0.5f -> 1f
                    u < 0.75f -> 1f - smooth((u - 0.5f) / 0.25f)
                    else -> 0f
                }
                if (k > 0f) {
                    val seed = m.i("seed") + Math.floorMod(cycle, sp) * 31
                    val perm = (0 until n).sortedBy { hash(it, seed, 13) }
                    for (g in gl) {
                        val o = gl[perm[g.index]]
                        val lk = looks[g.index]
                        lk.dx += (o.x + o.width / 2 - g.x - g.width / 2) * k
                        lk.dy += (o.baseline - g.baseline) * k - a * 0.6f * h * sin(PIF * k) * (if (g.index % 2 == 0) 1f else -1f)
                        // whole turns, so the letters stand upright in their new places
                        lk.rot += 360f * m.i("spin") * k
                        val s = 1f - m.p("shrink") * sin(PIF * k)
                        lk.sx *= s; lk.sy *= s
                    }
                }
            }
            EffectType.TEXT_EXPLODE -> {
                val u = frac(tt * sp)
                val k = when {
                    u < 0.15f -> 1f - (1f - u / 0.15f).let { it * it * it }
                    u < 0.5f -> 1f
                    else -> 1f - smooth((u - 0.5f) / 0.4f)
                }
                for (g in gl) {
                    var vx = g.x + g.width / 2 - midX; var vy = cy(g) - midY
                    val len = sqrt(vx * vx + vy * vy)
                    if (len < 0.01f * h) { vx = hash(g.index, 1, 21) - 0.5f; vy = -0.5f } else { vx /= len; vy /= len }
                    val d = a * 1.5f * h * (0.6f + 0.8f * hash(g.index, 2 + m.i("seed") * 17, 21))
                    val lk = looks[g.index]
                    lk.dx += vx * d * k; lk.dy += (vy - 0.3f) * d * k
                    lk.rot += (hash(g.index, 3 + m.i("seed") * 17, 21) - 0.5f) * 240f * k * m.p("spin")
                }
            }
            EffectType.TEXT_TURN -> {
                val c0 = cos(TAU * sp * tt)
                val c = if (abs(c0) < 0.03f) (if (c0 < 0f) -0.03f else 0.03f) else c0
                for (g in gl) {
                    val lk = looks[g.index]
                    if (m.i("axis") == 1) {
                        lk.dy += (cy(g) - midY) * (c - 1f)
                        lk.sy *= c
                    } else {
                        lk.dx += (g.x + g.width / 2 - midX) * (c - 1f)
                        lk.sx *= c
                    }
                    if (c < 0f && m.p("back") > 0.5f) lk.color = Gradients.lerpArgb(textColor, Color.BLACK, 0.35f)
                }
            }
            EffectType.TEXT_PRESS -> {
                val ang = Math.toRadians(m.p("angle").toDouble())
                val d0 = a * 0.25f * h
                val stay = m.p("stay")
                // staying down: the same press, wider and flat at the bottom
                val press = sin(PIF * frac(tt * sp)).let { if (stay <= 0f) it * it * it * it else smooth((it - 0.3f * (1f - stay)) / (0.7f - 0.55f * stay)) }
                val d = d0 * (1f - 0.85f * press)
                deco.extDepth = d
                deco.extDx = cos(ang).toFloat(); deco.extDy = sin(ang).toFloat()
                deco.extColor = m.c("side")
                for (g in gl) { looks[g.index].dx += deco.extDx * (d0 - d); looks[g.index].dy += deco.extDy * (d0 - d) }
                val lit = m.c("lit")
                if (Color.alpha(lit) > 0) for (g in gl) looks[g.index].color = Gradients.lerpArgb(looks[g.index].color ?: textColor, lit, press)
            }
            EffectType.TEXT_TV_OFF -> {
                val u = frac(tt * sp)
                val k = smooth((u - 0.35f) / 0.1f) - smooth((u - 0.65f) / 0.1f)
                val dot = smooth((u - 0.45f) / 0.04f) - smooth((u - 0.55f) / 0.04f)
                for (g in gl) {
                    val lk = looks[g.index]
                    lk.sy *= 1f - 0.97f * k
                    lk.dy += (midY - cy(g)) * k
                    lk.dx += (midX - g.x - g.width / 2) * dot * 0.95f
                    lk.sx *= 1f - 0.95f * dot
                    if (k > 0f) lk.color = Gradients.lerpArgb(lk.color ?: textColor, m.c("color"), k)
                    lk.glow = max(lk.glow, k * a); lk.glowColor = m.c("color")
                }
            }
            EffectType.TEXT_SCANLINE -> {
                val bw = (0.15f + m.p("width") * 0.6f) * wid
                val bx = left - bw + frac(back * tt * sp) * (wid + 2f * bw)
                for (g in gl) {
                    val d = abs(g.x + g.width / 2 - bx) / (bw / 2f)
                    if (d >= 1f) continue
                    val k = 1f - d
                    val lk = looks[g.index]
                    lk.slice = a * 0.3f * h * k * (if (g.index % 2 == 0) 1f else -1f)
                    lk.split = a * 0.07f * h * k
                    lk.dx += a * 0.05f * h * k * sin(TAU * 7f * tt * sp + g.index)
                }
            }
            // ---- colors and looks --------------------------------------------------------------
            EffectType.TEXT_HIGHLIGHT -> {
                val col = m.c("color")
                deco.backStyle = m.i("style"); deco.backRound = m.p("round")
                for (g in gl) {
                    val v = letterIn(m, tt, pos(g.index), n)
                    if (v <= 0f) continue
                    looks[g.index].back = Color.argb((Color.alpha(col) * v).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                }
            }
            EffectType.TEXT_TILES -> {
                val u = frac(tt * sp)
                val tile = m.c("color"); val ink = m.c("ink")
                deco.backRound = m.p("round")
                for (g in gl) {
                    val lk = looks[g.index]
                    lk.back = tile; lk.color = ink
                    lk.rot += (hash(g.index, 5, 31) - 0.5f) * a * 16f
                    val st = if (n <= 1) 0f else pos(g.index) / (n - 1f) * 0.6f
                    val x = ((u - st) / 0.25f).coerceIn(0f, 1f)
                    val c = cos(TAU * x)
                    lk.sx *= max(0.04f, abs(c))
                }
            }
            EffectType.TEXT_BLOCKS -> for (g in gl) {
                val lk = looks[g.index]
                deco.backRound = m.p("round")
                lk.back = hsv(g.index * (20f + a * 60f) + tt * 360f * sp, m.p("saturation"), 0.95f)
                lk.color = m.c("ink")
            }
            EffectType.TEXT_DISCO -> {
                val rate = m.i("speed").coerceAtLeast(1)
                val step = Math.floorMod(floor(tt * rate).toInt(), rate)
                for (g in gl) {
                    val c = hsv(hash(g.index, step, 41) * 360f, m.p("saturation"), 1f)
                    val lk = looks[g.index]
                    lk.color = c
                    lk.glow = max(lk.glow, a * 0.7f); lk.glowColor = c
                }
            }
            EffectType.TEXT_FIRE -> for (g in gl) {
                val q = 0.5f + 0.5f * jitter(tt, 3 * sp, g.index * 1.7f)
                val lk = looks[g.index]
                lk.color = Gradients.lerpArgb(m.c("hot"), m.c("cool"), q)
                lk.glow = max(lk.glow, a * (0.4f + 0.5f * q)); lk.glowColor = m.c("glow")
                lk.dy -= a * 0.05f * h * abs(sin(TAU * 5f * sp * tt + g.index))
                lk.sy *= 1f + a * 0.08f * sin(TAU * 4f * sp * tt + g.index * 2.1f)
            }
            EffectType.TEXT_ICE -> {
                val col = m.c("color")
                for (g in gl) {
                    val lk = looks[g.index]
                    lk.color = col
                    lk.glow = max(lk.glow, 0.5f * a); lk.glowColor = m.c("glow")
                    lk.dx += m.p("shiver") * 0.02f * h * sin(TAU * 40f * tt + g.index * 2f)
                }
                for (k in 0 until 3) {
                    val u = tt * sp + k / 3f
                    val cycle = floor(u).toInt()
                    val f = u - cycle
                    val g = gl[(hash(k, Math.floorMod(cycle, sp), 51) * n).toInt().coerceIn(0, n - 1)]
                    val lk = looks[g.index]
                    val r = 0.25f * h * sin(PIF * f) * a
                    if (r > 0f) deco.sparkles += floatArrayOf(g.x + lk.dx + g.width * (0.2f + 0.6f * hash(k, cycle, 52)), g.baseline + lk.dy - l.ascent * (0.3f + 0.6f * hash(k, cycle, 53)), r, lk.alpha)
                }
            }
            EffectType.TEXT_GOLD -> {
                val gold = m.c("color")
                val shineX = left - h + frac(back * tt * sp) * (wid + 2f * h)
                for (g in gl) {
                    val d = (g.x + g.width / 2 - shineX) / (0.6f * h)
                    looks[g.index].color = Gradients.lerpArgb(gold, Color.WHITE, 0.85f * exp(-d * d))
                }
                deco.extDepth = a * 0.08f * h
                deco.extDx = 0.35f; deco.extDy = 0.94f
                deco.extColor = Gradients.lerpArgb(gold, Color.BLACK, 0.45f)
                if (shineX in left..right) {
                    val f = (shineX - left) / wid
                    deco.sparkles += floatArrayOf(shineX, gl.first().baseline - l.ascent * 0.8f, 0.3f * h * sin(PIF * f), 1f)
                }
            }
            EffectType.TEXT_GLOW_PULSE -> {
                val col = m.c("color")
                val col2 = m.c("color2")
                for (g in gl) {
                    val lk = looks[g.index]
                    val beat = 0.5f + 0.5f * sin(TAU * sp * tt - g.index * m.p("spread") * 1.2f)
                    lk.glow = max(lk.glow, a * beat)
                    lk.glowColor = if (Color.alpha(col2) == 0) col else Gradients.lerpArgb(col2, col, beat)
                }
            }
            EffectType.TEXT_NEON_RAINBOW -> for (g in gl) {
                val c = hsv(g.index * (10f + m.p("spread") * 50f) + tt * 360f * sp, m.p("saturation"))
                val lk = looks[g.index]
                lk.color = c; lk.glow = a; lk.glowColor = c; lk.tube = m.p("tube") > 0.5f
            }
            EffectType.TEXT_RAINBOW_WAVE -> for (g in gl) {
                val lk = looks[g.index]
                lk.color = hsv(back * g.index * 360f / per + tt * 360f * sp)
                lk.dy -= a * 0.3f * h * sin(wave(g.index, per))
            }
            EffectType.TEXT_MATRIX -> {
                val col = m.c("color")
                val step = floor(tt * 30f).toInt()
                for (g in gl) {
                    val v = letterIn(m, tt, pos(g.index), n)
                    val lk = looks[g.index]
                    lk.color = col
                    lk.glow = max(lk.glow, a * 0.5f); lk.glowColor = col
                    if (v < 1f && g.text.isNotBlank()) {
                        val set = when (m.i("set")) { 1 -> "01"; 2 -> "ABCDEFGHIJKLMNOPQRSTUVWXYZ"; else -> KATA }
                        lk.text = set[(hash(g.index, step, 61) * set.length).toInt().coerceIn(0, set.length - 1)].toString()
                        lk.alpha *= 0.4f + 0.6f * v
                    }
                }
            }
            EffectType.TEXT_SLOT -> {
                val u = frac(tt * sp)
                val step = floor(tt * 36f).toInt()
                for (g in gl) {
                    if (g.text.isBlank()) continue
                    val stop = 0.15f + 0.55f * (if (n <= 1) 0f else pos(g.index) / (n - 1f))
                    val lk = looks[g.index]
                    if (u < stop) {
                        val reel = when (m.i("set")) { 1 -> "0123456789"; 2 -> "7★♥♦♣♠$"; else -> SLOT }
                        lk.text = reel[(hash(g.index, step, 71) * reel.length).toInt().coerceIn(0, reel.length - 1)].toString()
                        lk.dy += (frac(tt * 36f) - 0.5f) * 0.35f * h * a
                        lk.blur = max(lk.blur, a * 0.06f * h)
                    } else {
                        // a little bounce as it stops
                        lk.dy += -a * 0.12f * h * bump(u, stop, stop + 0.06f)
                    }
                }
            }
            EffectType.TEXT_MOCKING -> {
                val rate = m.i("speed").coerceAtLeast(1)
                val step = Math.floorMod(floor(tt * rate).toInt(), rate)
                for (g in gl) {
                    val ch = g.text.firstOrNull() ?: continue
                    if (!ch.isLetter()) continue
                    val lk = looks[g.index]
                    val up = if (m.i("pick") == 1) Math.floorMod(g.index + step, 2) == 1 else hash(g.index, step, 81) < 0.5f
                    lk.text = if (up) g.text.uppercase() else g.text.lowercase()
                    lk.dy += (hash(g.index, step, 82) - 0.5f) * a * 0.15f * h
                    lk.rot += (hash(g.index, step, 83) - 0.5f) * a * 14f
                    val s = 1f + m.p("sizes") * 0.9f * (hash(g.index, step, 84) - 0.5f)
                    lk.sx *= s; lk.sy *= s
                }
            }
            EffectType.TEXT_LEET -> {
                val rate = m.i("speed").coerceAtLeast(1)
                val step = Math.floorMod(floor(tt * rate).toInt(), rate)
                for (g in gl) {
                    val sub = LEET[g.text.firstOrNull()?.uppercaseChar() ?: continue] ?: continue
                    if (hash(g.index, step, 91) < a) {
                        looks[g.index].text = sub
                        if (m.p("color") > 0.5f) looks[g.index].color = m.c("hack")
                    }
                }
            }
            EffectType.TEXT_ANGRY -> {
                val step = floor(tt * 30f).toInt()
                val heat = 0.5f + 0.5f * sin(TAU * sp * tt - PIF / 2f)
                for (g in gl) {
                    val lk = looks[g.index]
                    lk.color = Gradients.lerpArgb(textColor, m.c("color"), m.p("red") * (0.4f + 0.6f * heat))
                    lk.dx += (hash(g.index, step, 101) - 0.5f) * a * 0.1f * h * (0.4f + 0.6f * heat)
                    lk.dy += (hash(g.index, step, 102) - 0.5f) * a * 0.1f * h * (0.4f + 0.6f * heat)
                    val s = 1f + a * 0.12f * heat
                    lk.sx *= s; lk.sy *= s
                }
            }
            EffectType.TEXT_LOVE -> {
                val col = m.c("color")
                for (g in gl) {
                    val u = frac(tt * sp - g.index * m.p("spread") * 0.04f)
                    val k = bump(u, 0f, 0.14f) + 0.7f * bump(u, 0.2f, 0.34f)
                    val lk = looks[g.index]
                    val col2 = m.c("color2")
                    lk.color = if (Color.alpha(col2) == 0) col else Gradients.lerpArgb(col, col2, k.coerceIn(0f, 1f))
                    val s = 1f + a * 0.3f * k
                    lk.sx *= s; lk.sy *= s
                    lk.dy -= a * 0.05f * h * sin(TAU * tt + g.index * 0.7f)
                }
            }
            EffectType.TEXT_SPOOKY -> {
                val col = m.c("color")
                for (g in gl) {
                    val ph = TAU * sp * tt + hash(g.index, 7, 111) * TAU
                    val lk = looks[g.index]
                    lk.color = col
                    lk.dx += a * 0.08f * h * sin(ph)
                    lk.dy += a * 0.08f * h * cos(ph * 2f)
                    lk.rot += a * 6f * sin(ph + 1f)
                    lk.alpha *= 1f - m.p("fade") * 0.6f * (0.5f + 0.5f * sin(2f * ph))
                    lk.blur = max(lk.blur, m.p("fade") * 0.03f * h * (0.5f + 0.5f * sin(2f * ph)))
                    if (m.p("glow") > 0f) { lk.glow = max(lk.glow, m.p("glow") * (0.7f + 0.3f * sin(ph))); lk.glowColor = m.c("glowColor") }
                    if (m.p("tall") > 0f) lk.sy *= 1f + m.p("tall") * 0.6f * (0.5f + 0.5f * sin(ph + 2f))
                }
            }
            EffectType.TEXT_SLEEPY -> for (g in gl) {
                val u = frac(tt * sp - g.index * m.p("spread") * 0.03f)
                val k = if (u < 0.8f) smooth(u / 0.8f) else 1f - smooth((u - 0.8f) / 0.08f)
                val lk = looks[g.index]
                turnAbout(lk, back * a * 25f * k, 0f, l.ascent * 0.35f)
                lk.dy += a * 0.12f * h * k
                lk.alpha *= 1f - 0.3f * k
            }
            // ---- in, hold, out -----------------------------------------------------------------
            EffectType.TEXT_SPIRAL_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                val u = 1f - v
                val ang = u * TAU * m.p("coil") + g.index
                val r = u * a * 2.5f * h
                lk.dx += r * cos(ang); lk.dy += back * r * sin(ang)
                lk.rot += back * u * 360f
                val s = 1f - 0.7f * u
                lk.sx *= s; lk.sy *= s
                lk.alpha *= v
            }
            EffectType.TEXT_SWING_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                // swings down into place from its top left corner, with a little overshoot
                val corner = m.i("corner")
                val deg = -(1f - backOut(v, a * 2f)) * 100f
                turnAbout(lk, if (corner == 1) -deg else deg, when (corner) { 1 -> g.width / 2f; 2 -> 0f; else -> -g.width / 2f }, -l.ascent * 0.6f)
                lk.alpha *= (v * 3f).coerceAtMost(1f)
            }
            EffectType.TEXT_GROW_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                val s = backOut(v, a * 3f).coerceAtLeast(0.02f)
                when (m.i("axis")) {
                    1 -> { lk.sy *= s; lk.dy += (1f - s) * l.ascent * 0.35f }
                    2 -> lk.sx *= s
                    else -> { lk.sx *= s; lk.sy *= s }
                }
                lk.alpha *= (v * 3f).coerceAtMost(1f)
            }
            EffectType.TEXT_FLIP_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                val k = sin(PIF / 2f * v).coerceAtLeast(0.03f)
                if (m.i("axis") == 1) lk.sx *= k else lk.sy *= k
                // it opens around one of its edges instead of its middle
                val hinge = m.i("hinge")
                if (hinge != 0) {
                    val way = if (hinge == 1) -1f else 1f
                    if (m.i("axis") == 1) lk.dx += way * (1f - k) * g.width / 2f else lk.dy += way * (1f - k) * l.ascent * 0.35f
                }
                lk.rot += m.p("tilt") * 60f * (1f - k)
                if (v < 1f) lk.color = Gradients.lerpArgb(lk.color ?: textColor, Color.BLACK, a * 0.5f * (1f - v))
            }
            EffectType.TEXT_ROLL_IN -> {
                val from = m.i("from")
                val side = if (from == 1 || from == 3) 1f else -1f
                for (g in gl) {
                    val v = letterIn(m, tt, pos(g.index), n)
                    val lk = looks[g.index]
                    if (v <= 0f) { lk.shown = false; continue }
                    val u = 1f - v
                    if (from >= 2) lk.dy += side * u * a * 3f * h else lk.dx += side * u * a * 3f * h
                    lk.rot += side * u * 360f
                    lk.alpha *= (v * 2f).coerceAtMost(1f)
                }
            }
            EffectType.TEXT_BOUNCE_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                lk.dy -= (1f - bounceOut(v)) * a * 2f * h * (if (m.i("from") == 1) -1f else 1f)
                lk.alpha *= (v * 4f).coerceAtMost(1f)
            }
            EffectType.TEXT_ELASTIC_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                val el = 1f - exp(-6f * v) * cos(14f * v)
                val from = m.i("from")
                val side = if (from == 2) (if (g.index % 2 == 0) -1f else 1f) else if (from == 1 || from == 4) 1f else -1f
                if (from >= 3) { lk.dy += side * (1f - el) * a * 2f * h; lk.sy *= 1f + 0.3f * abs(1f - el) }
                else { lk.dx += side * (1f - el) * a * 2f * h; lk.sx *= 1f + 0.3f * abs(1f - el) }
                lk.alpha *= (v * 3f).coerceAtMost(1f)
            }
            EffectType.TEXT_STOMP_IN -> for (g in gl) {
                val v = letterIn(m, tt, pos(g.index), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                if (v < 0.7f) {
                    val u = 1f - v / 0.7f
                    lk.dy -= u * u * a * 2f * h * (if (m.i("from") == 1) -1f else 1f)
                } else {
                    // squashes as it lands (about its bottom)
                    val w = bump(v, 0.7f, 1f)
                    lk.sy *= 1f - 0.35f * w; lk.sx *= 1f + 0.25f * w
                    lk.dy += 0.35f * w * l.ascent * 0.35f
                }
                lk.alpha *= (v * 4f).coerceAtMost(1f)
            }
            EffectType.TEXT_ORBIT -> {
                val r = a * (wid / 2f + h)
                for (g in gl) {
                    val v = letterIn(m, tt, pos(g.index), n)
                    val ang = TAU * g.index / max(1, n) + back * TAU * tt * sp
                    val ox = midX + r * cos(ang) - (g.x + g.width / 2)
                    val oy = midY + r * m.p("flat") * sin(ang) - cy(g)
                    val lk = looks[g.index]
                    lk.dx += ox * (1f - v); lk.dy += oy * (1f - v)
                }
            }
            EffectType.TEXT_FALL_APART -> for (g in gl) {
                // starts whole: half a repeat later than the other ones that come in
                val v = letterIn(m, frac(tt + 0.5f / sp), pos(g.index), n)
                val lk = looks[g.index]
                val u = 1f - v
                if (u >= 1f) { lk.shown = false; continue }
                lk.dy += u * u * a * 3f * h
                lk.dx += u * (hash(g.index, 2, 121) - 0.5f) * h + u * u * m.p("wind") * 3f * h
                lk.rot += u * (hash(g.index, 3, 121) - 0.5f) * 360f
                lk.alpha *= sqrt(v)
            }
            EffectType.TEXT_FLOAT_AWAY -> for (g in gl) {
                val v = letterIn(m, frac(tt + 0.5f / sp), pos(g.index), n)
                val lk = looks[g.index]
                val u = 1f - v
                if (u >= 1f) { lk.shown = false; continue }
                lk.dy -= u * a * 2f * h
                lk.dx += u * 0.3f * h * sin(TAU * u + g.index) + u * u * m.p("wind") * 2f * h
                lk.alpha *= v
                lk.blur = max(lk.blur, u * 0.1f * h)
            }
            else -> return TextFxMore3.apply(m, tt, l, looks, deco)
        }
        return true
    }
}
