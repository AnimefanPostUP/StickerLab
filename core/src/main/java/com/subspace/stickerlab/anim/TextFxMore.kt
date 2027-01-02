package com.subspace.stickerlab.anim

import android.graphics.Color
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** How one letter is drawn: moved, turned, scaled, colored, hidden, and the extra looks of the newer text effects. */
class TextLook(
    var dx: Float = 0f, var dy: Float = 0f, var rot: Float = 0f, var sx: Float = 1f, var sy: Float = 1f,
    var color: Int? = null, var shown: Boolean = true, var alpha: Float = 1f,
) {
    /** Another character in its place (scramble, flap, counter). */
    var text: String? = null
    /** Soft focus (reference units). */
    var blur = 0f
    /** Part of the letter (left → right, 0..1) in [fillColor] (karaoke); < 0 = none. */
    var fillFrac = -1f
    var fillColor = 0
    /** Handwriting: how much of the outline is drawn (0..1); < 0 = not written. */
    var write = -1f
    var writeFill = 1f
    var pen = 0
    /** A paper scrap behind the letter (ransom note). */
    var back: Int? = null
    var face = 0
    /** Glitch: colored copies apart by this, and the top half moved by [slice]. */
    var split = 0f
    var slice = 0f
    /** Neon: glow strength, its color, hollow tube. */
    var glow = 0f
    var glowColor = 0
    var tube = false
    /** Broken into these pieces (null = whole), each moved on its own. */
    var shards: List<TextShard>? = null
}

/** The part of a letter within [cut], moved by [dx] / [dy] and turned by [rot] around [cx] / [cy] (reference units). */
class TextShard(val cut: android.graphics.Path, val cx: Float, val cy: Float, val dx: Float, val dy: Float, val rot: Float)

/** What the text effects draw besides the letters. */
class TextDeco {
    var extDepth = 0f
    var extDx = 0f
    var extDy = 0f
    var extColor = 0
    var clipBox = false
    /** Color of the far end of the 3D side (alpha 0 = [extColor], shaded). */
    var extFar = 0
    /** The glitch's two colored copies. */
    var splitA = 0xFFFF1E3C.toInt()
    var splitB = 0xFF1EE6FF.toInt()
    /** The paper behind a letter: 0 = the whole box, 1 = underline, 2 = struck through, 3 = lower half; corners rounded 0..1. */
    var backStyle = 0
    var backRound = 0f
    /** Handwriting pen width (1 = as usual). */
    var penWeight = 1f
    /** Glint shape (0 = the four-point glint); [sparkleRainbow]: each glint its own color. */
    var sparkleShape = 0
    var sparkleRainbow = false
    /** (x, y, radius, alpha) of glints, in reference units. */
    val sparkles = ArrayList<FloatArray>()
    var sparkleColor = Color.WHITE
    /** (x, top, width, length) of drips, with the letter's color. */
    val drips = ArrayList<FloatArray>()
    val dripColors = ArrayList<Int>()
    /** Drawn behind / over the letters, and copies of the whole text behind them ([TextFxMore3]). */
    val under = ArrayList<TextDraw>()
    val over = ArrayList<TextDraw>()
    val copies = ArrayList<TextCopy>()
    /** Laid over the letters: how much of them shows, a color on them, and what they are filled with. */
    var mask: TextSheet? = null
    var tint: TextSheet? = null
    var fill: TextSheet? = null
}

object TextFxMore {
    private fun hash(a: Int, b: Int, c: Int): Float {
        var h = a * 374761393 + b * 668265263 + c * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    private val CHARSETS = arrayOf(
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789",
        "!@#$%&*+=?<>/\\|{}[]~^",
        "01",
        "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ",
    )
    private const val FLAP = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val FLAP_SETS = arrayOf(FLAP, "0123456789", "01", "!@#$%&*+=?<>/|{}[]~^")
    /** Ransom papers and inks: magazines, newsprint, candy. */
    internal val PAPERS by lazy { arrayOf(RANSOM_BACKS,
        intArrayOf(0xFFF2EEE3.toInt(), 0xFFD9D4C7.toInt(), 0xFF1C1C1C.toInt(), 0xFFFFFFFF.toInt(), 0xFFBDB8AC.toInt(), 0xFFEDE6D3.toInt(), 0xFF55524B.toInt()),
        intArrayOf(0xFFFF8AC2.toInt(), 0xFF8AE9FF.toInt(), 0xFFB38AFF.toInt(), 0xFFFFE15A.toInt(), 0xFF7DF0A8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF9B54.toInt())) }
    private val INKS by lazy { arrayOf(RANSOM_INKS,
        intArrayOf(0xFF151515.toInt(), 0xFF151515.toInt(), 0xFFF2EEE3.toInt(), 0xFF151515.toInt(), 0xFF151515.toInt(), 0xFF333333.toInt(), 0xFFF2EEE3.toInt()),
        intArrayOf(0xFFFFFFFF.toInt(), 0xFF14406B.toInt(), 0xFFFFFFFF.toInt(), 0xFF9A2D63.toInt(), 0xFF0E5A34.toInt(), 0xFFFF4F9A.toInt(), 0xFFFFFFFF.toInt())) }
    private val RANSOM_BACKS = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFF3B0.toInt(), 0xFF111111.toInt(), 0xFFE8304A.toInt(), 0xFF2F6FE0.toInt(), 0xFFF5E6D3.toInt(), 0xFF3BB273.toInt())
    private val RANSOM_INKS = intArrayOf(0xFF111111.toInt(), 0xFFD0202E.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFE14D.toInt(), 0xFF111111.toInt(), 0xFF1A3D8F.toInt(), 0xFFFFFFFF.toInt())

    /** Where letter [i] of [n] comes in the [order] (0 = left → right, 1 = right → left, 2 = center out, 3 = random), as 0..n-1. */
    private fun rank(i: Int, n: Int, order: Int, seed: Int): Float = when (order) {
        1 -> (n - 1 - i).toFloat()
        2 -> if (n <= 1) 0f else abs(i - (n - 1) / 2f) * 2f
        3 -> {
            // a shuffled order: the place of i when all letters are sorted by a random key
            val key = hash(i, seed, 41)
            var r = 0
            for (j in 0 until n) { val kj = hash(j, seed, 41); if (kj < key || (kj == key && j < i)) r++ }
            r.toFloat()
        }
        else -> i.toFloat()
    }

    private fun inHoldOut(u: Float, hold: Float, out: Boolean): Pair<Int, Float> {
        val h = hold.coerceIn(0f, 0.9f)
        val travel = if (out) (1f - h) / 2f else 1f - h
        return when {
            u < travel -> 0 to u / travel
            !out || u < travel + h -> 1 to 0f
            else -> 2 to (u - travel - h) / travel
        }
    }

    /** How far letter at [pos] (0..n-1) is in: 0 = away, 1 = in place; comes in, holds, leaves in the same order. */
    private fun letterIn(m: Effect, tt: Float, pos: Float, n: Int, out: Boolean = true): Float {
        val (ph, p) = inHoldOut(frac(tt * m.i("speed").coerceAtLeast(1)), m.p("hold"), out)
        val dur = 0.15f + 0.85f * (1f - m.p("spread"))
        val start = if (n <= 1) 0f else pos / (n - 1f) * (1f - dur)
        val x = smooth((p - start) / dur)
        return when (ph) { 0 -> x; 1 -> 1f; else -> 1f - x }
    }

    /** Letter [i]'s place in the order chosen by [m]'s "order" (left to right if it has none). */
    fun ordered(m: Effect, i: Int, n: Int): Float = rank(i, n, m.i("order"), 7)

    /** [count] letters rounded down to whole words (a word shows all at once). */
    fun wordStart(l: TextPictures.TextLayout, count: Int): Int {
        val gl = l.glyphs
        if (count >= gl.size) return gl.size
        var k = count
        while (k > 0) {
            val a = gl[k - 1]; val b = gl[k]
            if (b.baseline != a.baseline || b.x - (a.x + a.width) > l.glyphH * 0.12f) break
            k--
        }
        return k
    }

    /** Applies the newer text effect [m]; false = not one of them. */
    fun apply(m: Effect, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco): Boolean {
        val gl = l.glyphs
        val n = gl.size
        val h = l.glyphH
        val speed = m.i("speed")
        val textColor = l.settings.colorArgb
        val left = gl.minOf { it.x }
        val right = gl.maxOf { it.x + it.width }
        val wid = max(1f, right - left)
        val midX = (left + right) / 2
        when (m.type) {
            EffectType.TEXT_SCRAMBLE -> {
                val set = CHARSETS[m.i("chars").coerceIn(0, CHARSETS.size - 1)]
                val step = floor(tt * 40f).toInt()
                for (g in gl) {
                    val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 7), n)
                    if (v >= 1f) continue
                    val lk = looks[g.index]
                    lk.text = set[(hash(g.index, step, 3) * set.length).toInt().coerceIn(0, set.length - 1)].toString()
                    lk.alpha *= 0.55f + 0.45f * v
                    if (Color.alpha(m.c("color")) > 0) lk.color = m.c("color")
                }
            }
            EffectType.TEXT_GLITCH -> {
                val step = floor(frac(tt) * speed.coerceAtLeast(1)).toInt()
                val a = m.p("amount")
                deco.splitA = m.c("a"); deco.splitB = m.c("b")
                val off = m.i("seed") * 977
                for (g in gl) {
                    val lk = looks[g.index]
                    val r = hash(g.index, step + off, 11)
                    if (r < a * 0.6f) {
                        lk.dx += (hash(g.index, step + off, 12) - 0.5f) * 0.3f * h * a
                        lk.dy += (hash(g.index, step + off, 13) - 0.5f) * 0.12f * h * a
                        if (hash(g.index, step + off, 14) < 0.5f) lk.slice = (hash(g.index, step + off, 15) - 0.5f) * 0.4f * h * a
                        lk.split = m.p("split") * 0.08f * h * (0.5f + hash(g.index, step + off, 16))
                        if (hash(g.index, step + off, 17) < a * 0.2f) lk.color = Color.argb(Color.alpha(textColor), 255 - Color.red(textColor), 255 - Color.green(textColor), 255 - Color.blue(textColor))
                    } else lk.split = m.p("split") * 0.025f * h
                }
            }
            EffectType.TEXT_NEON -> {
                val col = m.c("color")
                val step = floor(tt * 48f).toInt()
                for (g in gl) {
                    val lk = looks[g.index]
                    val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 7), n, false)
                    val on = v >= 0.999f
                    var lit = if (on) 1f else 0.2f + 0.5f * (if (hash(g.index, step, 21) < v) 1f else 0f)
                    if (on && hash(g.index, step, 23) < m.p("flicker") * 0.12f) lit = 0.35f
                    lk.color = if (lit > 0.9f) col else Gradients.lerpArgb(m.c("off"), col, lit * 0.6f)
                    lk.glow = m.p("glow") * lit * lit
                    lk.glowColor = col
                    lk.tube = m.p("tube") > 0.5f
                }
            }
            EffectType.TEXT_EXTRUDE -> {
                val ang = Math.toRadians((m.p("angle") + (if (speed == 0) 0f else 35f * sin(TAU * speed * tt))).toDouble())
                deco.extDepth = m.p("depth") * 0.3f * h
                deco.extDx = cos(ang).toFloat(); deco.extDy = sin(ang).toFloat()
                deco.extColor = m.c("side")
                deco.extFar = m.c("far")
            }
            EffectType.TEXT_ARC -> {
                val circle = m.p("circle") > 0.5f
                val b = m.p("amount").let { if (circle && it == 0f) 1f else it }
                if (b != 0f || circle) {
                    val total = if (circle) TAU * (1f - 1f / max(2, n)) * sign(b) else b * PIF
                    val r = wid / abs(total)
                    val spin = if (circle) TAU * speed * tt + TAU * m.p("phase") / 360f else 0f
                    for (g in gl) {
                        val gx = g.x + g.width / 2
                        val th = (gx - midX) / wid * total + spin
                        val lk = looks[g.index]
                        val x = midX + r * sin(th)
                        val y = sign(b) * r * (1f - cos(th))
                        lk.dx += x - gx; lk.dy += y
                        lk.rot += Math.toDegrees(th.toDouble()).toFloat()
                    }
                }
            }
            EffectType.TEXT_MARQUEE -> if (m.i("dir") == 1) {
                // credits: the lines roll up (speed < 0: down)
                val top = gl.minOf { it.baseline } - l.ascent
                val tall = max(1f, gl.maxOf { it.baseline } - l.ascent + h - top)
                val period = tall * (1f + m.p("gap")) + h * 0.2f
                val s = frac(tt * speed) * period
                deco.clipBox = true
                for (g in gl) {
                    val y0 = g.baseline - l.ascent - top
                    val ny = ((y0 - s + h) % period + period) % period - h
                    looks[g.index].dy += ny - y0
                }
            } else {
                val period = wid * (1f + m.p("gap"))
                val s = frac(tt * speed) * period
                deco.clipBox = true
                for (g in gl) {
                    val x0 = g.x - left
                    // the letter that went out on the left comes in on the right
                    val nx = ((x0 - s + g.width) % period + period) % period - g.width
                    looks[g.index].dx += nx - x0
                }
            }
            EffectType.TEXT_COUNTER -> {
                // runs of digit letters side by side are numbers
                var i = 0
                val (ph, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), false)
                val k0 = if (ph == 0) p else 1f
                val k = if (m.p("ease") > 0.5f) 1f - (1f - k0) * (1f - k0) * (1f - k0) else k0
                while (i < n) {
                    if (!gl[i].text[0].isDigit()) { i++; continue }
                    var j = i
                    while (j + 1 < n && gl[j + 1].text[0].isDigit() && abs(gl[j + 1].x - (gl[j].x + gl[j].width)) < h * 0.2f && gl[j + 1].baseline == gl[j].baseline) j++
                    val own = gl.subList(i, j + 1).joinToString("") { it.text }.toLongOrNull() ?: 0L
                    var from = m.p("from"); var to = m.p("to")
                    if (from == to) { from = 0f; to = own.toFloat() }
                    val slots = j - i + 1
                    // as many digits as the text has room for
                    val most = "9".repeat(slots).toLong()
                    val v = abs((from + (to - from) * k).roundToInt()).toLong().coerceAtMost(most).toString()
                    val digits = v.padStart(slots, if (m.p("zeros") > 0.5f) '0' else ' ')
                    for (q in 0 until slots) {
                        val lk = looks[gl[i + q].index]
                        if (digits[q] == ' ') lk.shown = false else lk.text = digits[q].toString()
                    }
                    i = j + 1
                }
            }
            EffectType.TEXT_KARAOKE -> {
                val (ph, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), false)
                val sung = if (ph == 0) p * n else n.toFloat()
                for (g in gl) {
                    val f = (sung - rank(g.index, n, m.i("order"), 7)).coerceIn(0f, 1f)
                    val lk = looks[g.index]
                    if (f > 0f && f < 1f) lk.dy -= m.p("lift") * 0.3f * h * sin(PIF * f)
                    lk.fillColor = m.c("fill")
                    lk.fillFrac = if (m.p("smooth") > 0.5f) f else if (f > 0f) 1f else 0f
                }
            }
            EffectType.TEXT_WORDS -> {
                val word = IntArray(n)
                var w = 0
                for (q in 1 until n) {
                    val a = gl[q - 1]; val b = gl[q]
                    if (b.baseline != a.baseline || b.x - (a.x + a.width) > h * 0.12f) w++
                    word[q] = w
                }
                val nw = w + 1
                val (ph, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), m.p("out") > 0.5f)
                for (g in gl) {
                    val lk = looks[g.index]
                    val wi = word[g.index]
                    val v = when (ph) {
                        0 -> smooth(p * nw - wi)
                        1 -> 1f
                        else -> 1f - smooth(p * nw - wi)
                    }
                    if (v <= 0f) { lk.shown = false; continue }
                    when (m.i("style")) {
                        0 -> { val s = v * (1f + 0.3f * sin(PIF * v)); lk.sx *= s; lk.sy *= s }
                        1 -> lk.alpha *= v
                        3 -> { lk.dx -= (1f - v) * 2f * h; lk.alpha *= v }
                        4 -> { lk.rot += (1f - v) * 360f; lk.sx *= v; lk.sy *= v }
                        5 -> { lk.dy += (1f - v) * 1.5f * h; lk.alpha *= v }
                        else -> { lk.dy -= (1f - v) * 1.5f * h; lk.alpha *= min(1f, v * 3f) }
                    }
                }
            }
            EffectType.TEXT_FLY_IN -> for (g in gl) {
                val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 5), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                val far = m.i("start") == 1
                val s = if (far) 1f - m.p("amount").coerceAtMost(0.98f) * (1f - v) else 1f + m.p("amount") * 6f * (1f - v) * (1f - v)
                lk.rot += m.p("twist") * 360f * (1f - v)
                lk.sx *= s; lk.sy *= s; lk.alpha *= v
            }
            EffectType.TEXT_SLIDE_IN -> {
                val a = Math.toRadians(m.p("angle").toDouble())
                val dist = m.p("amount") * (wid + 2 * h)
                for (g in gl) {
                    val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 5), n)
                    val lk = looks[g.index]
                    if (v <= 0f) { lk.shown = false; continue }
                    lk.dx += cos(a).toFloat() * dist * (1f - v); lk.dy += sin(a).toFloat() * dist * (1f - v)
                    lk.rot += m.p("twist") * 360f * (1f - v)
                    lk.alpha *= min(1f, v * 2f)
                }
            }
            EffectType.TEXT_BLUR_IN -> for (g in gl) {
                val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 5), n)
                val lk = looks[g.index]
                if (v <= 0f) { lk.shown = false; continue }
                lk.blur += m.p("amount") * 0.25f * h * (1f - v)
                lk.dy += m.p("drift") * h * (1f - v)
                lk.alpha *= 0.2f + 0.8f * v
            }
            EffectType.TEXT_MELT -> for (g in gl) {
                val k = (0.5f - 0.5f * cos(TAU * (speed.coerceAtLeast(1) * tt - g.index * m.p("spread") * 0.08f))).let { it * it }
                val lk = looks[g.index]
                val stretch = 1f + m.p("amount") * 0.9f * k
                lk.sy *= stretch; lk.sx *= 1f + 0.12f * m.p("amount") * k
                // stretched from the top: the middle moves down by half the growth
                lk.dy += (stretch - 1f) * l.ascent * 0.5f
                if (m.p("drips") > 0f && k > 0.05f) {
                    val nd = 1 + (hash(g.index, 1, 9) * 2.5f * m.p("drips")).toInt()
                    for (q in 0 until nd) {
                        val x = g.x + g.width * (0.2f + 0.6f * hash(g.index, q, 31))
                        val len = h * 0.6f * k * m.p("drips") * (0.4f + hash(g.index, q, 33))
                        deco.drips += floatArrayOf(x + lk.dx, g.baseline + lk.dy + (stretch - 1f) * l.ascent * 0.1f - h * 0.08f, h * 0.06f, len)
                        deco.dripColors += m.c("drip").let { if (Color.alpha(it) > 0) it else lk.color ?: textColor }
                    }
                }
            }
            EffectType.TEXT_JELLY -> for (g in gl) {
                val s = m.p("amount") * 0.3f * sin(TAU * speed * tt - g.index * m.p("spread") * 0.9f)
                val lk = looks[g.index]
                lk.sx *= 1f + s; lk.sy *= 1f - s
                lk.dy += s * l.ascent * 0.5f // stays on the line
                lk.rot += s * 10f * m.p("tilt")
            }
            EffectType.TEXT_WRITE -> {
                val (ph, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), m.p("erase") > 0.5f)
                val written = when (ph) { 0 -> p * n; 1 -> n.toFloat(); else -> (1f - p) * n }
                val pen = m.c("pen").let { if (Color.alpha(it) == 0) textColor else it }
                deco.penWeight = m.p("weight") * 2f
                for (g in gl) {
                    val f = (written - rank(g.index, n, m.i("order"), 7)).coerceIn(0f, 1f)
                    val lk = looks[g.index]
                    if (f <= 0f) { lk.shown = false; continue }
                    if (f >= 1f && m.p("fill") >= 1f) continue // written: drawn as usual, with its outline
                    lk.write = (f / 0.7f).coerceAtMost(1f)
                    lk.writeFill = ((f - 0.6f) / 0.4f).coerceIn(0f, 1f) * m.p("fill")
                    lk.pen = pen
                }
            }
            EffectType.TEXT_CHASE -> {
                val pos = frac(tt * speed)
                val w = 0.02f + m.p("width") * 0.5f
                val dim = m.p("dim")
                val lights = m.i("lights").coerceAtLeast(1)
                for (g in gl) {
                    val x = if (n <= 1) 0f else rank(g.index, n, m.i("order"), 7) / n.toFloat()
                    var d = 1f
                    for (k in 0 until lights) {
                        var dk = abs(x - if (k == 0) pos else frac(pos + k / lights.toFloat()))
                        dk = min(dk, 1f - dk)
                        d = min(d, dk)
                    }
                    val lk = looks[g.index]
                    if (d < w / 2) {
                        lk.color = m.c("color"); lk.glow = max(lk.glow, 0.5f * (1f - d / (w / 2))); lk.glowColor = m.c("color")
                    } else {
                        val base = lk.color ?: textColor
                        lk.color = Gradients.lerpArgb(base, Color.argb(Color.alpha(base), 0, 0, 0), (1f - dim) * 0.75f)
                    }
                }
            }
            EffectType.TEXT_DOCK -> {
                val wd = 0.5f + m.p("width") * n * 0.4f
                val c = frac(tt * speed) * (n + 4 * wd) - 2 * wd
                val grow = FloatArray(n) { i -> m.p("amount") * 1.2f * exp(-((i - c) / wd).let { it * it }) }
                // letters push their neighbors aside by their extra width
                // (each line on its own)
                val lineTotal = HashMap<Float, Float>()
                for (g in gl) lineTotal[g.baseline] = (lineTotal[g.baseline] ?: 0f) + g.width * grow[g.index]
                var acc = 0f
                var line = Float.NaN
                for (g in gl) {
                    if (g.baseline != line) { line = g.baseline; acc = -(lineTotal[line] ?: 0f) / 2 }
                    val lk = looks[g.index]
                    val gw = g.width * grow[g.index]
                    lk.dx += acc + gw / 2
                    acc += gw
                    val s = 1f + grow[g.index]
                    val tint = m.c("color")
                    if (Color.alpha(tint) > 0) lk.color = Gradients.lerpArgb(lk.color ?: textColor, tint, (grow[g.index] / max(0.01f, m.p("amount") * 1.2f)).coerceIn(0f, 1f))
                    lk.sx *= s; lk.sy *= s
                    lk.dy -= (s - 1f) * l.ascent * 0.35f
                }
            }
            EffectType.TEXT_FLAP -> for (g in gl) {
                val v = letterIn(m, tt, rank(g.index, n, m.i("order"), 7), n)
                if (v >= 1f) continue
                val lk = looks[g.index]
                val set = FLAP_SETS[m.i("set").coerceIn(0, FLAP_SETS.size - 1)]
                val flips = m.i("flips").coerceAtLeast(1)
                val f = (1f - v) * flips
                val own = set.indexOf(g.text.uppercase().firstOrNull() ?: 'A').let { if (it < 0) 0 else it }
                lk.text = set[((own - floor(f).toInt()) % set.length + set.length) % set.length].toString()
                lk.sy *= max(0.15f, abs(cos(PIF * frac(f))))
            }
            EffectType.TEXT_RAIN -> {
                val (ph, p) = inHoldOut(frac(tt * speed.coerceAtLeast(1)), m.p("hold"), true)
                val dur = 0.4f
                for (g in gl) {
                    val start = hash(g.index, 3, 51) * (1f - dur)
                    val x = ((p - start) / dur).coerceIn(0f, 1f)
                    val lk = looks[g.index]
                    val fall = m.p("amount") * 4f * h * (if (m.i("from") == 1) -1f else 1f)
                    val tilt = m.p("pile") * 50f * (hash(g.index, 5, 53) - 0.5f)
                    when (ph) {
                        0 -> {
                            if (x <= 0f) { lk.shown = false; continue }
                            // falls faster and faster, lands with a little hop and straightens
                            val y = if (x < 0.7f) 1f - (x / 0.7f).let { it * it } else -0.08f * sin(PIF * (x - 0.7f) / 0.3f)
                            lk.dy -= fall * y
                            lk.rot += tilt * (1f - smooth((x - 0.7f) / 0.3f))
                        }
                        2 -> {
                            lk.dy += fall * x * x
                            lk.rot += tilt * x
                            lk.alpha *= 1f - x
                        }
                        else -> {}
                    }
                }
            }
            EffectType.TEXT_TRACKING -> {
                val k = 0.5f - 0.5f * cos(TAU * speed * tt)
                val still = when (m.i("align")) { 1 -> left; 2 -> right; else -> midX }
                val midLine = (gl.minOf { it.baseline } + gl.maxOf { it.baseline }) / 2
                for (g in gl) {
                    val ex = when (m.i("align")) { 1 -> g.x; 2 -> g.x + g.width; else -> g.x + g.width / 2 }
                    looks[g.index].dx += (ex - still) * m.p("amount") * 0.6f * k
                    looks[g.index].dy += (g.baseline - midLine) * m.p("lines") * 0.8f * k
                }
            }
            EffectType.TEXT_RANSOM -> {
                val step = if (speed == 0) 0 else floor(frac(tt) * speed).toInt()
                val seed = m.i("seed") * 131 + step
                for (g in gl) {
                    val lk = looks[g.index]
                    val backs = PAPERS[m.i("palette").coerceIn(0, PAPERS.size - 1)]
                    val inks = INKS[m.i("palette").coerceIn(0, INKS.size - 1)]
                    val pick = (hash(g.index, seed, 61) * backs.size).toInt().coerceIn(0, backs.size - 1)
                    if (m.p("backs") > 0.5f) { lk.back = backs[pick]; lk.color = inks[pick] }
                    else lk.color = inks[(pick + 1) % inks.size].let { if (it == 0xFFFFFFFF.toInt()) 0xFFD0202E.toInt() else it }
                    lk.rot += m.p("tilt") * 30f * (hash(g.index, seed, 62) - 0.5f) * 2f
                    val s = 1f + m.p("size") * 0.6f * (hash(g.index, seed, 63) - 0.5f) * 2f
                    lk.sx *= s; lk.sy *= s
                    lk.dy += (hash(g.index, seed, 64) - 0.5f) * 0.12f * h
                    lk.face = (hash(g.index, seed, 65) * 4).toInt()
                }
            }
            EffectType.TEXT_SPARKLE -> {
                val sp = speed.coerceAtLeast(1)
                deco.sparkleColor = m.c("color")
                deco.sparkleShape = m.i("shape")
                deco.sparkleRainbow = m.p("rainbow") > 0.5f
                val seed = m.i("seed")
                for (k in 0 until m.i("count").coerceAtLeast(1)) {
                    // each glint has its own phase; a new letter every time it twinkles
                    val ph = hash(k, seed, 71)
                    val u = tt * sp + ph
                    val cycle = floor(u).toInt()
                    val f = u - cycle
                    val g = gl[(hash(k, cycle, seed + 73) * n).toInt().coerceIn(0, n - 1)]
                    val lk = looks[g.index]
                    if (!lk.shown) continue
                    val x = g.x + lk.dx + g.width * (0.15f + 0.7f * hash(k, cycle, 75))
                    val y = g.baseline + lk.dy - l.ascent * (0.2f + 0.7f * hash(k, cycle, 77))
                    val r = (0.1f + m.p("size") * 0.4f) * h * sin(PIF * f)
                    if (r > 0f) deco.sparkles += floatArrayOf(x, y, r, lk.alpha)
                }
            }
            else -> return TextFxMore2.apply(m, tt, l, looks, deco)
        }
        return true
    }
}
