package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.anim.TextFxMore2.backOut
import com.subspace.stickerlab.anim.TextFxMore2.bounceOut
import com.subspace.stickerlab.anim.TextFxMore2.bump
import com.subspace.stickerlab.anim.TextFxMore2.hash
import com.subspace.stickerlab.anim.TextFxMore2.hsv
import com.subspace.stickerlab.anim.TextFxMore2.letterIn
import com.subspace.stickerlab.anim.TextFxMore2.smooth
import com.subspace.stickerlab.anim.TextFxMore2.turnAbout
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Something drawn behind or over the letters; [place] moves the canvas to a letter as it is drawn (between save and restore). */
fun interface TextDraw { fun draw(c: Canvas, p: Paint, place: (TextPictures.Glyph) -> Unit) }

/** The whole text once more behind the letters, moved by [m]; [color] 0 = the letters' own. */
class TextCopy(val m: Matrix, val alpha: Float, val color: Int = 0)

/** A small picture over [box] (reference units). */
class TextSheet(val bmp: Bitmap, val box: RectF)

/** The fourth set of text effects ([com.subspace.stickerlab.data.MoreTextSpecs3]). Everything repeats a whole number of times per loop. */
object TextFxMore3 {
    /** The word each letter belongs to, in reading order. */
    fun words(l: TextPictures.TextLayout): IntArray {
        val gl = l.glyphs; val o = IntArray(gl.size)
        for (i in 1 until gl.size) {
            val a = gl[i - 1]; val b = gl[i]
            o[i] = o[i - 1] + if (b.baseline != a.baseline || b.x - (a.x + a.width) > l.glyphH * 0.12f) 1 else 0
        }
        return o
    }

    fun apply(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco): Boolean {
        when (m.type) {
            ModType.TEXT_MOVES -> moves(m, tt, l, looks)
            ModType.TEXT_ENTER -> enter(m, tt, l, looks, deco)
            ModType.TEXT_REVEAL -> reveal(m, tt, l, looks, deco)
            ModType.TEXT_FILL -> fill(m, tt, l, looks, deco)
            ModType.TEXT_EXTRAS -> extras(m, tt, l, looks, deco)
            else -> return false
        }
        return true
    }

    private class Box(l: TextPictures.TextLayout) {
        val gl = l.glyphs
        val h = l.glyphH
        val left = gl.minOf { it.x }; val right = gl.maxOf { it.x + it.width }
        val wid = max(1f, right - left)
        val top = gl.minOf { it.baseline } - l.ascent * 0.95f; val bottom = gl.maxOf { it.baseline } + h * 0.22f
        val asc = l.ascent
        fun cx(g: TextPictures.Glyph) = g.x + g.width / 2
        fun cy(g: TextPictures.Glyph) = g.baseline - asc * 0.35f
        val midX = (left + right) / 2; val midY = (top + bottom) / 2
    }

    private fun moves(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>) {
        val b = Box(l); val gl = b.gl; val h = b.h; val n = gl.size
        val a = m.p("amount"); val sp = m.i("speed").coerceAtLeast(1); val u = frac(sp * tt)
        val back = m.p("reverse") > 0.5f; val seed = m.i("seed")
        fun at(i: Int) = (if (n <= 1) 0f else i / (n - 1f)).let { if (back) 1f - it else it }
        /** The letter's own time: a little later than the one before. */
        fun own(i: Int) = frac(u - at(i) * m.p("spread"))
        for (g in gl) {
            val i = g.index; val lk = looks[i]; val e = at(i); val alt = if ((i % 2 == 0) != back) 1f else -1f
            when (m.i("kind")) {
                0 -> { val q = own(i); val k = 1f + a * 0.6f * (bump(q, 0f, 0.16f) + 0.65f * bump(q, 0.2f, 0.38f)); lk.sx *= k; lk.sy *= k }
                1 -> { val v = sin(TAU * u) * alt; lk.dy += v * a * 0.45f * h; lk.rot += cos(TAU * u) * sin(TAU * u) * alt * a * 24f }
                2 -> {
                    // up or down a floor, waiting there; every letter at its own time
                    val q = frac(u + (e + hash(i, seed, 5)) * m.p("spread"))
                    val v = smooth(q / 0.16f) - smooth((q - 0.5f) / 0.16f)
                    lk.dy += (1f - 2f * v) * alt * a * 0.55f * h
                }
                3 -> {
                    val x = (b.cx(g) - b.midX) / (b.wid / 2); val d = if (back) 1f - abs(x) else abs(x)
                    val f = -0.4f + 1.8f * u; val k = bump(d, f - 0.4f, f + 0.4f)
                    lk.dy -= a * 0.6f * h * k; lk.dx += x * a * 0.2f * h * k; val s = 1f + a * 0.3f * k; lk.sx *= s; lk.sy *= s
                }
                4 -> {
                    val q = own(i); val v = exp(-4.5f * q) * sin(TAU * 3f * q)
                    lk.dy -= a * 0.8f * h * v; lk.sy *= 1f + a * 0.5f * v; lk.sx *= 1f - a * 0.25f * v
                }
                5 -> {
                    // the slider runs along: apart behind it, together again on its way back
                    val v = if (u < 0.5f) smooth((u * 3f - e) / 0.5f) else 1f - smooth(((u - 0.5f) * 3f - e) / 0.5f)
                    lk.dy += (if (i % 2 == 0) -1f else 1f) * a * 0.6f * h * v
                }
                6, 11 -> {
                    val j = if (i % 2 == 0) i + 1 else i - 1
                    val o = gl.getOrNull(j)?.takeIf { it.baseline == g.baseline }
                    if (o == null) { if (m.i("kind") == 6) lk.dy -= a * 0.5f * h * bump(u, 0.4f, 0.6f) }
                    else {
                        val dx = b.cx(o) - b.cx(g)
                        if (m.i("kind") == 11) {
                            // both around the middle between them
                            val th = TAU * u * if (back) -1f else 1f
                            lk.dx += dx / 2 * (1f - cos(th)); lk.dy -= dx / 2 * sin(th) * (0.3f + 1.4f * a)
                        } else {
                            // over the neighbor, then the neighbor back over it
                            val pairs = (n / 2).coerceAtLeast(1); val st = at(i / 2 * 2) * 0.18f * (if (pairs > 1) 1f else 0f)
                            val go = smooth((u - st) / 0.28f); val re = smooth((u - 0.5f - st) / 0.28f)
                            lk.dx += dx * (go - re)
                            val jump = if (i % 2 == 0) bump(u, st, st + 0.28f) else bump(u, 0.5f + st, 0.78f + st)
                            lk.dy -= (0.35f + a) * h * jump; lk.rot += (if (dx > 0f) 1f else -1f) * a * 20f * jump
                        }
                    }
                }
                7 -> {
                    val w = smooth(u / 0.25f) * (1f - smooth((u - 0.75f) / 0.25f))
                    val r = (0.5f + a) * h + b.wid * 0.14f; val th = TAU * (i / n.toFloat() + u * if (back) -1f else 1f)
                    lk.dx += w * (b.midX + r * cos(th) - b.cx(g)); lk.dy += w * (b.midY + r * sin(th) - b.cy(g))
                }
                8 -> for (j in 0..3) {
                    val q = frac(u - hash(i, j, seed)); val k = bump(q, 0f, 0.11f); if (k <= 0f) continue
                    lk.dy -= a * h * (0.3f + 0.7f * hash(i, j, seed + 3)) * k; lk.dx += (hash(i, j, seed + 5) - 0.5f) * a * 0.6f * h * k
                    lk.rot += (hash(i, j, seed + 7) - 0.5f) * a * 120f * k
                }
                9 -> {
                    val st = e * 0.22f; val down = smooth((u - st) / 0.2f); val up = smooth((u - 0.52f - st) / 0.2f)
                    lk.dy += (e - 0.5f) * a * 1.6f * h * (down - up)
                    lk.dy -= 0.45f * h * a * (bump(u, st, st + 0.2f) + bump(u, 0.52f + st, 0.72f + st))
                    lk.rot += 360f * (down - up) * (if (back) -1f else 1f) * (if (down < 1f || up > 0f) 1f else 0f)
                }
                10 -> {
                    val st = e * 0.6f; val k = bump(u, st, st + 0.22f); val way = if (back) -1f else 1f
                    lk.dx += way * a * 0.35f * h * k; lk.rot += way * a * 35f * k
                    // the last one is sent flying
                    if (e >= 1f) { lk.dy -= a * 1.2f * h * bump(u, 0.62f, 0.95f); lk.rot += way * 360f * smooth((u - 0.62f) / 0.33f) }
                }
                12 -> {
                    val ph = TAU * (u - e * (0.4f + m.p("spread"))); val k = a * (0.35f + 0.9f * e)
                    lk.dy += k * 0.28f * h * sin(ph); lk.rot += k * 30f * cos(ph) * (if (back) -1f else 1f); lk.sx *= 1f - 0.18f * k * abs(cos(ph))
                }
                13 -> { val q = own(i); val v = bump(q, 0.1f, 0.6f); if (v > 0.5f) lk.text = flipped(g.text); lk.sy *= 1f - 0.8f * a * (bump(q, 0.1f, 0.35f) * bump(q, 0.1f, 0.35f) + bump(q, 0.35f, 0.6f) * bump(q, 0.35f, 0.6f)) }
                14 -> { lk.face = floor(own(i) * 4f).toInt().coerceIn(0, 3); val k = 1f + a * 0.35f * bump(frac(own(i) * 4f), 0f, 1f); lk.sx *= k; lk.sy *= k }
            }
        }
    }

    private fun flipped(s: String): String = if (s.uppercase() == s) s.lowercase() else s.uppercase()

    private fun enter(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco) {
        val b = Box(l); val gl = b.gl; val h = b.h; val n = gl.size
        val a = m.p("amount"); val way = if (m.p("reverse") > 0.5f) -1f else 1f
        val kind = m.i("kind"); val word = if (kind == 6) words(l) else null
        if (kind == 9) { pile(m, tt, l, looks, b); return }
        for (g in gl) {
            val i = g.index; val lk = looks[i]
            val on = if (word != null) letterIn(m, tt, word[i].toFloat(), word.last() + 1) else letterIn(m, tt, TextFxMore.ordered(m, i, n), n)
            val off = 1f - on
            when (kind) {
                0 -> {
                    val r = (0.5f + 2f * a) * h
                    val tx = when (m.i("to")) { 1 -> b.left - r; 2 -> b.right + r; else -> b.midX }
                    val ty = when (m.i("to")) { 3 -> b.top - r; 4 -> b.bottom + r; else -> b.midY }
                    val k = off * off
                    lk.dx += (tx - b.cx(g)) * k; lk.dy += (ty - b.cy(g)) * k; lk.rot += 540f * k * (0.3f + a)
                    val s = 1f - 0.97f * off.pow(1.5f); lk.sx *= s * (1f + 0.6f * bump(off, 0f, 1f)); lk.sy *= s; lk.alpha *= smooth(on * 6f)
                }
                1 -> {
                    lk.dy += off * off * (1f + 3f * a) * h; lk.rot += off * 40f * (hash(i, 3, 1) - 0.5f) * 2f; lk.alpha *= smooth(on * 4f)
                    if (off > 0f && off < 1f) deco.under += TextDraw { c, p, _ ->
                        // the hatch hangs open under it
                        val o = min(1f, off * 6f) * min(1f, on * 4f)
                        p.style = Paint.Style.STROKE; p.strokeWidth = h * 0.05f; p.color = l.settings.colorArgb; p.alpha = p.alpha * 2 / 3
                        val th = o * PIF / 2f; val w = g.width / 2
                        c.drawLine(g.x, g.baseline + h * 0.1f, g.x + w * cos(th), g.baseline + h * 0.1f + w * sin(th), p)
                        c.drawLine(g.x + g.width, g.baseline + h * 0.1f, g.x + g.width - w * cos(th), g.baseline + h * 0.1f + w * sin(th), p)
                        p.style = Paint.Style.FILL
                    }
                }
                2 -> {
                    val s = max(0f, backOut(on, 2f + 5f * a)); lk.sx *= s; lk.sy *= s
                    // each thump shakes the others a little
                    for (o in gl) { val t = letterIn(m, tt, TextFxMore.ordered(m, o.index, n), n); if (o.index != i && t in 0.6f..0.99f) lk.dy += a * 0.03f * h * sin(t * 40f) }
                }
                3 -> { turnAbout(lk, -way * 75f * off, -way * g.width / 2, l.ascent * 0.35f); lk.dy -= off * off * (0.5f + 2f * a) * h; lk.sy *= 1f - 0.45f * off; lk.alpha *= smooth(on * 3f) }
                4 -> {
                    val r = hash(i, 9, 2)
                    lk.dx += way * off * off * (2f + 5f * a) * h * (0.7f + 0.6f * r); lk.dy -= sin(off * (3f + 3f * r)) * h * 0.7f * off
                    lk.rot += way * off * 300f * (0.4f + r); lk.alpha *= on; lk.blur = max(lk.blur, off * 0.08f * h)
                }
                5 -> { lk.shown = lk.shown && (on > 0.92f || (on > 0.08f && frac(on * 5f + hash(i, 4, 4)) < 0.5f)); val s = 1f + a * 0.5f * bump(on, 0.6f, 1f); lk.sx *= s; lk.sy *= s }
                6 -> {
                    // falls onto the words already there: they give a little
                    lk.dy -= (1f - bounceOut(on)) * (1.5f + 3f * a) * h; lk.alpha *= smooth(on * 5f)
                    lk.rot += off * 14f * (if (word!![i] % 2 == 0) 1f else -1f)
                }
                8 -> if (off > 0f) { lk.shards = shards(b, g, off, a); lk.alpha *= smooth(on * 5f) }
                7 -> { turnAbout(lk, way * 90f * (1f - bounceOut(on)), way * g.width / 2, l.ascent * 0.35f); lk.alpha *= smooth(on * 5f) }
            }
        }
    }

    /** Letter [g] in pieces: cracks run from a point in it to all sides; [off] 0 (whole) .. 1 (they have fallen). */
    private fun shards(b: Box, g: TextPictures.Glyph, off: Float, a: Float): List<TextShard> {
        val h = b.h; val i = g.index; val rays = 7
        val px = b.cx(g) + (hash(i, 1, 61) - 0.5f) * g.width * 0.4f; val py = b.cy(g) + (hash(i, 2, 61) - 0.5f) * h * 0.4f
        val an = FloatArray(rays + 1) { k -> TAU * (k + (if (k < rays) 0.7f * (hash(i, k, 62) - 0.5f) else 0f)) / rays }.also { it[rays] = it[0] + TAU }
        val ring = FloatArray(rays + 1) { k -> h * (0.2f + 0.16f * hash(i, k % rays, 63)) }
        // first it only cracks, then the pieces come loose, the outer ones ahead
        val crack = smooth(off / 0.18f); val loose = max(0f, (off - 0.18f) / 0.82f)
        return (0 until rays * 2).map { j ->
            val k = j / 2; val outer = j % 2 == 1; val x0 = cos(an[k]); val y0 = sin(an[k]); val x1 = cos(an[k + 1]); val y1 = sin(an[k + 1])
            val cut = Path(); val far = h * 3f
            if (outer) { cut.moveTo(px + x0 * ring[k], py + y0 * ring[k]); cut.lineTo(px + x0 * far, py + y0 * far); cut.lineTo(px + x1 * far, py + y1 * far); cut.lineTo(px + x1 * ring[k + 1], py + y1 * ring[k + 1]) }
            else { cut.moveTo(px, py); cut.lineTo(px + x0 * ring[k], py + y0 * ring[k]); cut.lineTo(px + x1 * ring[k + 1], py + y1 * ring[k + 1]) }
            cut.close()
            val mid = (an[k] + an[k + 1]) / 2; val r = ring[k] * if (outer) 1.4f else 0.6f; val f = hash(i, j, 64)
            val go = max(0f, loose - (if (outer) 0f else 0.12f) * (1f - loose)); val out = crack * 0.03f * h + go * (0.25f + a) * h * (0.4f + f)
            TextShard(cut, px + cos(mid) * r, py + sin(mid) * r, cos(mid) * out, sin(mid) * out * 0.6f + go * go * (1.2f + 3f * a) * h * (0.7f + 0.6f * f), (f - 0.5f) * 420f * go)
        }
    }

    /** The letters fall onto a heap one by one, then hop from it to their places; at the end back onto it, and it drops away. */
    private fun pile(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, b: Box) {
        val h = b.h; val n = b.gl.size; val a = m.p("amount"); val u = frac(tt * m.i("speed").coerceAtLeast(1)); val hold = m.p("hold").coerceIn(0f, 0.9f); val travel = (1f - hold) / 2f
        val leaves = u >= travel + hold; val p = if (u < travel) u / travel else if (!leaves) 1f else (1f - u) / travel
        if (p >= 1f) return
        val foot = b.gl.maxOf { it.baseline }; val slot = b.gl.maxOf { it.width } * 0.95f
        var base = 1; while (base * (base + 1) / 2 < n) base++
        for (g in b.gl) {
            val i = g.index; val lk = looks[i]; val r = TextFxMore.ordered(m, i, n); val e = if (n <= 1) 0f else r / (n - 1f)
            // its place on the heap: rows, each one shorter than the one below
            var k = r.toInt().coerceIn(0, n - 1); var row = 0; while (k >= base - row) { k -= base - row; row++ }
            val x = b.midX + (k - (base - row - 1) / 2f) * slot + (hash(i, 5, 71) - 0.5f) * slot * 0.25f; val y = foot - row * h * 0.62f
            val st = e * m.p("spread") * 0.4f; val q = cl((p - st) / (0.62f - st).coerceIn(0.2f, 0.42f))
            val home = smooth((p - 0.7f - 0.1f * e) / 0.2f); val hx = x - b.cx(g); val hy = y - g.baseline; val lean = (hash(i, 6, 71) - 0.5f) * 80f
            lk.dx += hx * (1f - home); lk.dy += hy * (1f - home) - h * 0.5f * bump(home, 0f, 1f); lk.rot += lean * (1f - home)
            if (leaves) lk.dy += (1f - q) * (1f - q) * (1.5f + 3f * a) * h
            else { lk.dy -= (1f - bounceOut(q)) * (1.5f + 3f * a) * h; lk.rot += (1f - q) * 120f * (hash(i, 7, 71) - 0.5f) }
            lk.alpha *= smooth(q * 5f)
        }
    }

    // ---- small pictures laid over the letters -------------------------------------------------------

    private inline fun sheet(b: Box, pad: Float, res: Float, px: (x: Float, y: Float) -> Int): TextSheet {
        val box = RectF(b.left - pad, b.top - pad, b.right + pad, b.bottom + pad)
        val st = max(b.h / res, max(box.width() / 420f, box.height() / 300f))
        val w = (box.width() / st).toInt().coerceAtLeast(2); val hh = (box.height() / st).toInt().coerceAtLeast(2)
        val o = IntArray(w * hh)
        for (y in 0 until hh) for (x in 0 until w) o[y * w + x] = px(box.left + (x + 0.5f) * box.width() / w, box.top + (y + 0.5f) * box.height() / hh)
        return TextSheet(Bitmap.createBitmap(o, w, hh, Bitmap.Config.ARGB_8888), box)
    }

    private fun cl(v: Float) = v.coerceIn(0f, 1f)
    private fun a(c: Int, k: Float) = (((c ushr 24) * cl(k)).toInt() shl 24) or (c and 0xFFFFFF)
    private fun mix(x: Int, y: Int, k: Float) = Px.lerp(x, y, cl(k))
    /** Noise that is itself again after a loop, moving around a small circle. */
    private fun drift(x: Float, y: Float, ph: Float, s: Int, r: Float = 0.8f) = Px.fbm(x + r * cos(TAU * ph), y + r * sin(TAU * ph), s)

    private fun reveal(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco) {
        val b = Box(l); val gl = b.gl; val h = b.h; val n = gl.size
        val kind = m.i("kind"); val seed = m.i("seed"); val c1 = m.c("color"); val c2 = m.c("color2")
        val on = FloatArray(n) { letterIn(m, tt, TextFxMore.ordered(m, it, n), n) }
        if (on.all { it >= 1f }) return
        if (kind == 10) {
            for (g in gl) if (on[g.index] < 1f) deco.over += TextDraw { c, p, place ->
                c.save(); place(g); p.color = c1
                val pad = h * 0.07f; val w = (g.width + 2 * pad) * min(1f, (1f - on[g.index]) * 1.02f)
                c.drawRect(g.x + g.width + pad - w, g.baseline - l.ascent * 0.85f, g.x + g.width + pad, g.baseline + h * 0.12f, p); c.restore()
            }
            return
        }
        val rowH = if (gl.map { it.baseline }.distinct().size > 1) gl.map { it.baseline }.distinct().sorted().let { it[1] - it[0] } else h * 1.3f
        val first = gl.minOf { it.baseline }
        val cell = 0.05f + 0.35f * m.p("grain")
        val near = arrayOfNulls<TextPictures.Glyph>(1)
        /** The letter at or nearest to a place. */
        fun at(x: Float, y: Float): TextPictures.Glyph {
            near[0]?.let { if (x >= it.x && x < it.x + it.width && abs(y - it.baseline + l.ascent * 0.4f) < rowH / 2) return it }
            return gl.minByOrNull { abs(y - b.cy(it)) * 4f + max(0f, abs(x - b.cx(it)) - it.width / 2) }!!.also { near[0] = it }
        }
        val soft = when (kind) { 0 -> 0.18f; 2 -> 0.1f; 3 -> 0.25f; 5 -> 0.6f; 7, 11 -> 0.02f; 8 -> 0.05f; else -> 0.12f }
        if (kind == 5) for (g in gl) { val f = 1f - on[g.index]; looks[g.index].blur = max(looks[g.index].blur, f * 0.12f * h); looks[g.index].dy -= f * 0.5f * h }
        val tint = if (kind == 5 || kind == 11) null else IntArray(1)
        val masks = kind != 7
        val sheetT = ArrayList<Int>()
        val mask = sheet(b, h * 0.7f, 30f) { x, y ->
            val g = at(x, y); val k = on[g.index]
            val lx = cl((x - g.x) / max(1f, g.width)); val ly = cl((y - g.baseline + l.ascent * 0.8f) / (l.ascent * 0.95f))
            val nx = x / h / cell; val ny = y / h / cell
            val th = when (kind) {
                0 -> 0.62f * min(1f, Math.hypot((x - b.cx(g)).toDouble(), (y - b.cy(g)).toDouble()).toFloat() / (h * 0.6f)) + 0.38f * Px.fbm(nx, ny, seed)
                1 -> 0.3f
                2 -> 0.75f * Px.fbm(nx, ny, seed) + 0.25f * (1f - ly)
                3 -> 0.5f * (1f - 2f * abs(lx - 0.5f)) + 0.5f * Px.fbm(nx * 1.6f, ny * 1.6f, seed)
                4 -> 0.6f * lx + 0.4f * hash01((nx * 6f).toInt(), (ny * 6f).toInt(), seed)
                5 -> 0.45f * ly + 0.55f * Px.fbm(nx, ny + (1f - k) * 1.5f, seed)
                6 -> 0.82f * ly + 0.18f * Px.noise(x / h * 14f, 0f, seed)
                7 -> 1f - ly
                8 -> lx
                9 -> 0.55f * hash01((nx * 9f).toInt(), (ny * 9f).toInt(), seed) + 0.45f * Px.fbm(nx, ny, seed + 3)
                else -> hash01(floor(nx).toInt(), floor(ny).toInt(), seed)
            }
            // from nothing (0) to all of it (1), whatever the pattern
            val d = k * (1f + soft) - th * 0.999f
            val v = if (k <= 0f) 0f else if (k >= 1f) 1f else cl(d / soft)
            if (tint != null) sheetT += if (k >= 1f) 0 else when (kind) {
                1 -> a(c2, 1f - smooth((k - 0.35f) / 0.65f))
                2 -> { val e = d / 0.22f; if (e < 0f) 0 else if (e < 0.35f) a(c2, 1f) else if (e < 0.7f) a(mix(c2, c1, (e - 0.35f) / 0.35f), 1f) else a(0xFF140A06.toInt(), 1f - smooth((e - 0.7f) / 1.2f)) }
                3 -> a(mix(c2, -1, hash01((nx * 7f).toInt(), (ny * 7f).toInt(), seed) * 0.7f), 1f - k * k)
                4 -> a(mix(c1, c2, hash01((nx * 8f).toInt(), (ny * 8f).toInt(), seed + 1)), 1f - smooth((k - 0.6f) / 0.4f))
                7 -> if (d > 0f) 0 else { val f = 0.5f + 0.5f * sin(TAU * x / h / cell); a(mix(c1, c2, f * 0.6f), 1f) }
                8 -> a(mix(c2, c1, d * 5f), 1f - cl(d / 0.35f))
                else -> a(c1, (1f - cl(d / (soft * 2.2f))) * (if (kind == 9) 0.5f else 0.9f))
            }
            (cl(v) * 255f).toInt() shl 24
        }
        if (masks) deco.mask = mask
        if (tint != null) deco.tint = TextSheet(Bitmap.createBitmap(sheetT.toIntArray(), mask.bmp.width, mask.bmp.height, Bitmap.Config.ARGB_8888), mask.box)
        // the tool at work
        when (kind) {
            6 -> for (g in gl) if (on[g.index] in 0.02f..0.98f) deco.over += TextDraw { c, p, place ->
                c.save(); place(g); val y = g.baseline - l.ascent * 0.8f + on[g.index] * l.ascent * 0.95f; val r = h * 0.07f
                p.color = 0xFFEDEDED.toInt(); c.drawRoundRect(g.x - h * 0.04f, y - r, g.x + g.width + h * 0.04f, y + r, r, r, p); p.color = a(c1, 0.75f); c.drawRoundRect(g.x - h * 0.04f, y, g.x + g.width + h * 0.04f, y + r, r, r, p); c.restore()
            }
            8 -> for (g in gl) if (on[g.index] in 0.02f..0.98f) {
                deco.sparkles += floatArrayOf(g.x + g.width * on[g.index], g.baseline - l.ascent * (0.4f + 0.35f * sin(on[g.index] * 30f)), h * 0.16f, 1f)
                deco.sparkleColor = c2
            }
        }
    }

    private fun fill(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco) {
        val b = Box(l); val h = b.h; val kind = m.i("kind"); val s = m.i("seed"); val sp = m.i("speed"); val ph = sp * tt
        val k = m.p("amount"); val c1 = m.c("color"); val c2 = m.c("color2")
        val own = l.settings.colorArgb
        if (kind == 7) {
            for (g in b.gl) {
                val v = 0.5f + 0.5f * sin(TAU * (ph + hash(g.index, s, 1)))
                looks[g.index].color = a(mix(hsv(hash(g.index, s, 2) * 360f, 0.15f + 0.5f * k), -1, 0.65f * v), Color.alpha(own) / 255f)
            }
            return
        }
        val z = (0.35f + 1.6f * m.p("size")) * h
        deco.fill = sheet(b, h * 0.2f, 40f) { x, y ->
            val u = x / z; val v = y / z; val ly = cl((y - b.top) / (b.bottom - b.top))
            when (kind) {
                0 -> mix(c1, c2, 0.5f + (abs(frac(u + v - ph) - 0.5f) - 0.25f) * 14f).let { mix(own, it, 0.4f + k) }
                1 -> {
                    // sky over ground, rolling by
                    val q = frac(ly * (h / z) * 1.2f + 0.04f * sin(u * 5f) - ph)
                    val c = if (q < 0.5f) mix(mix(c1, 0xFF000000.toInt(), 0.55f), mix(c1, -1, 0.85f), q * 2f)
                    else if (q < 0.56f) mix(0xFF101018.toInt(), c2, (q - 0.5f) / 0.06f * 0.4f) else mix(mix(c2, 0xFF000000.toInt(), 0.45f), mix(mix(c1, 0xFF000000.toInt(), 0.55f), c2, 1f - (q - 0.56f) / 0.44f), (q - 0.56f) / 0.44f)
                    mix(own, c, 0.4f + k)
                }
                2 -> {
                    val e = 1f - abs(drift(u * 2.2f, v * 2.2f, ph, s, 0.35f) * 2f - 1f) * (7f - 4f * k)
                    val glow = cl(e) * (0.75f + 0.25f * sin(TAU * ph)); mix(c1, mix(c2, 0xFFFFF0A0.toInt(), cl(glow * 1.6f - 0.8f)), glow * 1.4f)
                }
                3 -> {
                    val e = drift(u * 1.4f, v * 1.4f, ph, s, 0.5f); var c = mix(c1, c2, (e - 0.35f) * 2.4f)
                    val gx = floor(x / h * 11f); val gy = floor(y / h * 11f); val r = hash01(gx.toInt(), gy.toInt(), s)
                    if (r > 1f - 0.3f * k) { val dx = x / h * 11f - gx - 0.5f; val dy = y / h * 11f - gy - 0.5f; c = mix(c, -1, (1f - (dx * dx + dy * dy) * 9f) * (0.6f + 0.4f * sin(TAU * (ph + r * 37f)))) }
                    c
                }
                4 -> {
                    // rises to the set level and sinks back, sloshing
                    val lev = b.bottom - (b.bottom - b.top) * k * (if (sp == 0) 1f else 0.62f - 0.38f * cos(TAU * tt)) + h * 0.05f * sin(TAU * (u * 1.3f - ph)) + h * 0.025f * sin(TAU * (u * 2.1f + ph))
                    if (y < lev) c2 else mix(mix(c1, -1, 0.7f), mix(c1, 0xFF000000.toInt(), 0.35f * ly), (y - lev) / (h * 0.06f))
                }
                5 -> {
                    val e = u * 0.5f + v * 0.35f + ph + 0.5f * Px.fbm(u * 2f, v * 2f, s); val f = 0.5f + 0.5f * sin(TAU * (u * 2f - v * 2f + ph))
                    mix(mix(c1, c2, 0.5f + 0.5f * sin(TAU * e)), mix(hsv(e * 360f, 0.55f), -1, f * 0.35f), 0.3f + 0.7f * k)
                }
                6 -> {
                    val e = Px.fbm(u * 2.6f, v * 2.6f, s) + 0.12f * Px.noise(u * 14f, v * 14f, s + 5); val lim = 1f - k * (if (sp == 0) 1f else 0.65f - 0.35f * cos(TAU * ph))
                    mix(own, mix(c1, c2, Px.noise(u * 9f, v * 9f, s + 8)), (e - lim) * 9f + 0.5f)
                }
                8 -> {
                    val sh = exp(-((frac(u * 0.35f + v * 0.35f - ph) - 0.5f) * 9f).pow(2)); val rim = exp(-ly * 5f) * 0.6f + 0.25f * exp(-(1f - ly) * 8f)
                    a(mix(c1, c2, sh + rim), 0.25f + 0.35f * k + 0.5f * max(sh, rim))
                }
                else -> {
                    val fold = Px.fbm(u * 4f, v * 4f, s); val sh = exp(-((frac(x / b.wid * 0.5f + y / b.wid * 0.2f - ph) - 0.5f) * 11f).pow(2))
                    mix(mix(mix(c1, 0xFF3A1C00.toInt(), 0.55f * ly), c2, cl(fold * 1.6f - 0.6f) * 0.7f), -1, sh * (0.35f + 0.65f * k))
                }
            }
        }
        if (kind == 4) looks.forEach { it.color = null }
    }

    private fun extras(m: VisualMod, tt: Float, l: TextPictures.TextLayout, looks: Array<TextLook>, deco: TextDeco) {
        val b = Box(l); val gl = b.gl; val h = b.h; val n = gl.size
        val k = m.p("amount"); val sp = m.i("speed").coerceAtLeast(1); val u = frac(sp * tt); val sz = m.p("size"); val c1 = m.c("color"); val c2 = m.c("color2")
        when (m.i("kind")) {
            0 -> {
                val steps = sp * 6; val step = floor(frac(tt) * steps).toInt() % steps; val s = m.i("seed") + step * 31
                deco.over += TextDraw { c, p, _ ->
                    p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND
                    val path = Path()
                    for (i in 0 until max(1, n - 1)) {
                        if (hash(i, s, 1) > 0.25f + 0.7f * k) continue
                        val g = gl[i]; val o = gl.getOrNull(i + 1)?.takeIf { it.baseline == g.baseline } ?: g
                        val x0 = b.cx(g); val y0 = g.baseline - l.ascent * hash(i, s, 2) * 0.8f; val x1 = if (o === g) g.x + g.width else b.cx(o); val y1 = o.baseline - l.ascent * hash(i, s, 3) * 0.8f
                        path.rewind(); path.moveTo(x0, y0)
                        for (j in 1..6) { val f = j / 7f; path.lineTo(x0 + (x1 - x0) * f + (hash(i * 9 + j, s, 4) - 0.5f) * h * 0.12f, y0 + (y1 - y0) * f + (hash(i * 9 + j, s, 5) - 0.5f) * h * (0.15f + 0.6f * sz)) }
                        path.lineTo(x1, y1)
                        p.strokeWidth = h * 0.12f; p.color = a(c1, 0.35f); c.drawPath(path, p)
                        p.strokeWidth = h * 0.05f; p.color = c1; c.drawPath(path, p)
                        p.strokeWidth = h * 0.02f; p.color = c2; c.drawPath(path, p)
                    }
                    p.style = Paint.Style.FILL
                }
            }
            1 -> {
                val r = h * (0.05f + 0.25f * sz)
                for (j in 4 downTo 0) deco.copies += TextCopy(Matrix().apply { val th = TAU * (u - j * 0.045f); setTranslate(r * cos(th), r * sin(th)) }, k * (1f - j * 0.19f), c1)
            }
            2 -> for (g in gl) {
                val v = 0.7f + 0.3f * sin(TAU * (u - g.index / n.toFloat())); val r = (0.35f + 0.8f * sz) * h
                deco.under += TextDraw { c, p, _ ->
                    p.shader = RadialGradient(0f, 0f, r, intArrayOf(a(c2, k * v), a(c1, k * v * 0.75f), a(c1, 0f)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
                    c.save(); c.translate(b.cx(g), g.baseline + h * 0.08f); c.scale(1f, 1.15f); c.drawCircle(0f, 0f, r, p); c.restore(); p.shader = null
                }
                looks[g.index].let { it.glow = max(it.glow, 0.35f * k * v); it.glowColor = c1 }
            }
            3 -> deco.over += TextDraw { c, p, place ->
                val path = Path(); val pm = PathMeasure(); val at = FloatArray(2); val r = h * (0.018f + 0.04f * sz); val gap = r * 3.4f
                for (g in gl) {
                    if (!looks[g.index].shown) continue
                    c.save(); place(g); path.rewind(); p.getTextPath(g.text, 0, g.text.length, g.x, g.baseline, path); pm.setPath(path, false)
                    do {
                        // a whole number of threes: the chase closes around the letter
                        val cnt = max(3, (pm.length / gap / 3f).toInt() * 3)
                        for (j in 0 until cnt) {
                            pm.getPosTan(pm.length * j / cnt, at, null)
                            val lit = 0.5f + 0.5f * cos(TAU * (u - j / 3f)); val v = 1f - k + k * lit * lit
                            p.color = a(c1, 0.35f * v); c.drawCircle(at[0], at[1], r * 1.9f, p); p.color = mix(mix(c1, 0xFF000000.toInt(), 0.6f), c2, v); c.drawCircle(at[0], at[1], r, p)
                        }
                    } while (pm.nextContour())
                    c.restore()
                }
            }
            4 -> {
                val q = u * n; val i = q.toInt().coerceIn(0, n - 1); val f = q - i; val g = gl[i]; val o = gl[(i + 1) % n]
                val r = h * (0.06f + 0.14f * sz); val hop = (if (i == n - 1) 1.5f else 0.7f) * (0.4f + k) * h
                fun top(e: TextPictures.Glyph) = e.baseline - l.ascent * 0.78f - r
                val x = b.cx(g) + (b.cx(o) - b.cx(g)) * f; val y = top(g) + (top(o) - top(g)) * f - 4f * f * (1f - f) * hop
                // the letter it stands on gives way
                val hit = exp(-f * 9f) + exp(-(1f - f) * 30f) * 0f; val sq = (1f - f).pow(12)
                looks[g.index].dy += 0.06f * h * k * hit; looks[o.index].dy += 0.06f * h * k * smooth((f - 0.97f) / 0.03f)
                deco.over += TextDraw { c, p, _ ->
                    val s = 0.22f * max(sq, f.pow(12)); p.color = c1
                    c.drawOval(x - r * (1f + s), y - r * (1f - s) + r * s, x + r * (1f + s), y + r, p); p.color = a(c2, 0.8f); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.28f, p)
                }
            }
            5 -> {
                val base = gl.maxOf { it.baseline } + h * 0.1f
                for (j in 0..2) deco.copies += TextCopy(Matrix().apply {
                    setScale(1f, -(0.45f + 0.5f * sz), 0f, base); postSkew(0.25f * k * sin(TAU * (u + j * 0.13f)), 0f, 0f, base); postTranslate(0f, j * h * 0.03f)
                }, 0.24f - 0.05f * j, if (Color.alpha(c1) > 0 && j == 2) c1 else 0)
            }
            6 -> {
                val cnt = 3 + (k * 6f).toInt(); val z = 0.7f + 0.22f * (1f - sz)
                for (j in cnt downTo 0) { val d = j + 1f - u; val s = z.pow(d); deco.copies += TextCopy(Matrix().apply { setScale(s, s, b.midX, b.midY) }, (min(1f, (cnt + 1 - d)) * z.pow(d * 0.7f)).coerceIn(0f, 1f) * (if (j == 0) 1f - u * 0f else 1f), if (j % 1 == 0) mix(c1, l.settings.colorArgb, s * 0.5f) else 0) }
            }
            7 -> {
                val w = words(l); val at = (u * (w.last() + 1)); val i = at.toInt().coerceAtMost(w.last()); val f = at - i
                val pop = bump(f, 0f, 1f).let { min(1f, it * 4f) }
                for (g in gl) if (w[g.index] == i) { val lk = looks[g.index]; lk.color = mix(l.settings.colorArgb, c2, pop); lk.back = a(c1, pop); lk.dy -= pop * k * 0.12f * h }
                deco.backRound = max(deco.backRound, sz * 0.6f)
            }
        }
    }
}
