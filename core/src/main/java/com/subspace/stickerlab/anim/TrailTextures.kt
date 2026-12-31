package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Textures of a particle trail: [W] × [H] pictures, white on transparent (the trail's color tints them),
 * laid along the trail: x from the particle (left) to the tail's end (right), y across its width. Numbers
 * are positions in [defs]: never reorder or remove one, only add at the end.
 */
object TrailTextures {
    const val W = 128
    const val H = 32

    /** The categories that are one thing from head to tail; the others repeat along a long line. */
    val WHOLE = setOf("Lines", "Energy & fire", "Brushes", "Tapered lines", "Fading lines", "Light trails", "Smoke trails", "Fine strokes")

    class Def(val name: String, val cat: String, val draw: (Canvas, Paint) -> Unit)

    val defs: List<Def> by lazy { build() }
    val names: List<String> get() = defs.map { it.name }
    val categories: List<Pair<String, List<Int>>> by lazy { defs.indices.groupBy { defs[it].cat }.map { (c, l) -> c to l.toList() } }

    private val cache = HashMap<Int, Bitmap>()

    /** Texture [i] as a picture (made once). */
    fun bitmap(i: Int): Bitmap = synchronized(cache) {
        val k = i.coerceIn(0, defs.size - 1)
        cache.getOrPut(k) {
            val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            defs[k].draw(Canvas(b), p)
            b
        }
    }

    private fun a(v: Float): Int = ((v.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or 0xFFFFFF
    private fun rnd(i: Int): Float { val s = sin(i * 12.9898f + 1.3f) * 43758.547f; return s - kotlin.math.floor(s) }
    private const val MID = H / 2f

    /** A band across the trail: alpha 0 at the edges to 1 in the middle (profile of [hard]: flat share). */
    private fun band(c: Canvas, p: Paint, hard: Float, edge: Float = 1f, x0: Float = 0f, x1: Float = W.toFloat()) {
        p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(a(0f), a(edge), a(edge), a(0f)), floatArrayOf(0f, (1f - hard) / 2f, 1f - (1f - hard) / 2f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(x0, 0f, x1, H.toFloat(), p); p.shader = null
    }

    private fun build(): List<Def> {
        val out = ArrayList<Def>()
        var cat = ""
        fun add(name: String, draw: (Canvas, Paint) -> Unit) { out += Def(name, cat, draw) }
        val Wf = W.toFloat(); val Hf = H.toFloat()

        cat = "Lines"
        add("Soft line") { c, p -> band(c, p, 0.5f) }
        add("Hard line") { c, p -> band(c, p, 0.92f) }
        add("Glow") { c, p -> p.shader = LinearGradient(0f, 0f, 0f, Hf, intArrayOf(a(0f), a(0.9f), a(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, Wf, Hf, p) }
        add("Neon") { c, p -> band(c, p, 0f, 0.35f); band(c, p, 0.8f, 1f, 0f, Wf).also { }; p.shader = null; p.color = -1; c.drawRect(0f, MID - 2f, Wf, MID + 2f, p) }
        add("Double line") { c, p -> p.color = -1; c.drawRect(0f, 6f, Wf, 11f, p); c.drawRect(0f, 21f, Wf, 26f, p) }
        add("Triple line") { c, p -> p.color = -1; for (y in intArrayOf(4, 14, 24)) c.drawRect(0f, y.toFloat(), Wf, y + 4f, p) }
        add("Needle") { c, p -> val h = Path(); h.moveTo(0f, MID); h.lineTo(Wf, MID - 1f); h.lineTo(Wf, MID + 1f); h.close(); p.color = -1; c.drawPath(h, p) }
        add("Fat comet") { c, p -> val h = Path(); h.moveTo(0f, MID - 15f); h.quadTo(Wf * 0.6f, MID - 8f, Wf, MID); h.quadTo(Wf * 0.6f, MID + 8f, 0f, MID + 15f); h.close(); p.color = -1; c.drawPath(h, p) }
        add("Fade tail") { c, p -> p.shader = LinearGradient(0f, 0f, Wf, 0f, a(1f), a(0f), Shader.TileMode.CLAMP); c.drawRect(0f, 4f, Wf, Hf - 4f, p) }
        add("Wedge") { c, p -> val h = Path(); h.moveTo(0f, 0f); h.lineTo(Wf, MID); h.lineTo(0f, Hf); h.close(); p.color = -1; c.drawPath(h, p) }

        cat = "Dashes & dots"
        add("Dashes") { c, p -> p.color = -1; for (i in 0 until 6) c.drawRoundRect(i * 22f, 11f, i * 22f + 14f, 21f, 5f, 5f, p) }
        add("Dots") { c, p -> p.color = -1; for (i in 0 until 8) c.drawCircle(8f + i * 16f, MID, 5f, p) }
        add("Dots fading") { c, p -> for (i in 0 until 8) { p.color = (a(1f - i / 8f) and 0xFF000000.toInt()) or 0xFFFFFF; c.drawCircle(8f + i * 16f, MID, 7f - i * 0.5f, p) } }
        add("Beads") { c, p -> p.color = -1; for (i in 0 until 5) c.drawCircle(13f + i * 25f, MID, 11f, p) }
        add("Dash and dot") { c, p -> p.color = -1; for (i in 0 until 4) { c.drawRoundRect(i * 32f, 12f, i * 32f + 18f, 20f, 4f, 4f, p); c.drawCircle(i * 32f + 26f, MID, 3.5f, p) } }
        add("Ticks") { c, p -> p.color = -1; for (i in 0 until 12) c.drawRect(i * 11f, 3f, i * 11f + 4f, Hf - 3f, p) }

        cat = "Patterns"
        add("Stripes") { c, p -> p.color = -1; c.save(); c.clipRect(0f, 4f, Wf, Hf - 4f); for (i in -2 until 10) { val h = Path(); h.moveTo(i * 16f, Hf); h.lineTo(i * 16f + 20f, 0f); h.lineTo(i * 16f + 30f, 0f); h.lineTo(i * 16f + 10f, Hf); h.close(); c.drawPath(h, p) }; c.restore() }
        add("Arrows") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.strokeCap = Paint.Cap.ROUND; for (i in 0 until 5) { val x = 10f + i * 25f; val h = Path(); h.moveTo(x, 6f); h.lineTo(x + 12f, MID); h.lineTo(x, Hf - 6f); c.drawPath(h, p) } }
        add("Waves") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.strokeCap = Paint.Cap.ROUND; val h = Path(); for (x in 0..W step 2) { val y = MID + sin(x / Wf * 6.2831855f * 3f) * 9f; if (x == 0) h.moveTo(0f, y) else h.lineTo(x.toFloat(), y) }; c.drawPath(h, p) }
        add("Zigzag") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 4.5f; p.strokeJoin = Paint.Join.ROUND; val h = Path(); h.moveTo(0f, MID); for (i in 1..8) h.lineTo(i * 16f, if (i % 2 == 1) 5f else Hf - 5f); c.drawPath(h, p) }
        add("Chain") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 4f; for (i in 0 until 5) c.drawRoundRect(i * 24f + 2f, 8f, i * 24f + 34f, Hf - 8f, 8f, 8f, p) }
        add("Rope") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.strokeCap = Paint.Cap.ROUND; for (k in 0 until 2) { val h = Path(); for (x in 0..W step 2) { val y = MID + (if (k == 0) 1 else -1) * sin(x / Wf * 6.2831855f * 4f) * 8f; if (x == 0) h.moveTo(0f, y) else h.lineTo(x.toFloat(), y) }; c.drawPath(h, p) } }
        add("Ribbon twist") { c, p -> p.color = -1; for (i in 0 until 8) { val x = i * 16f; val w = abs(cos(i * 0.9f)) * 12f + 3f; c.drawRect(x, MID - w, x + 17f, MID + w, p) } }
        add("Scribble") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 3.5f; p.strokeCap = Paint.Cap.ROUND; val h = Path(); h.moveTo(0f, MID); for (i in 1..16) h.lineTo(i * 8f, 4f + rnd(i + 40) * (Hf - 8f)); c.drawPath(h, p) }
        add("Double wave") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.strokeCap = Paint.Cap.ROUND; for (k in 0 until 2) { val h = Path(); for (x in 0..W step 2) { val y = MID + sin(x / Wf * 6.2831855f * 2f + k * 3.1416f) * 9f; if (x == 0) h.moveTo(0f, y) else h.lineTo(x.toFloat(), y) }; c.drawPath(h, p) } }

        cat = "Energy & fire"
        add("Electric") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.strokeJoin = Paint.Join.ROUND; val h = Path(); h.moveTo(0f, MID); for (i in 1..14) h.lineTo(i * Wf / 14f, MID + (rnd(i * 3) - 0.5f) * 22f); c.drawPath(h, p); p.alpha = 80; p.strokeWidth = 9f; c.drawPath(h, p) }
        add("Fire") { c, p -> for (i in 0 until 10) { val x = i * 12f; val hh = 8f + rnd(i + 7) * 12f; val q = Path(); q.moveTo(x, MID + hh); q.quadTo(x + 10f, MID, x + 22f, MID); q.quadTo(x + 10f, MID, x, MID - hh); q.close(); p.shader = LinearGradient(x, 0f, x + 22f, 0f, a(0.9f), a(0.1f), Shader.TileMode.CLAMP); c.drawPath(q, p) }; p.shader = null }
        add("Smoke") { c, p -> for (i in 0 until 9) { val x = 10f + i * 13f; val r = 7f + i * 0.9f; p.shader = RadialGradient(x, MID + (rnd(i) - 0.5f) * 8f, r, intArrayOf(a(0.6f * (1f - i / 10f)), a(0f)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP); c.drawCircle(x, MID + (rnd(i) - 0.5f) * 8f, r, p) }; p.shader = null }
        add("Plasma") { c, p -> band(c, p, 0f, 0.4f); p.shader = null; for (i in 0 until 6) { val x = 8f + i * 22f; p.shader = RadialGradient(x, MID, 11f, intArrayOf(a(0.9f), a(0f)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP); c.drawCircle(x, MID, 11f, p) }; p.shader = null }
        add("Sparks") { c, p -> p.color = -1; for (i in 0 until 14) { val x = rnd(i) * Wf; val y = 3f + rnd(i + 20) * (Hf - 6f); c.drawCircle(x, y, 1.5f + rnd(i + 40) * 2f, p) } }
        add("Dust") { c, p -> for (i in 0 until 24) { p.color = (a(0.3f + 0.7f * rnd(i + 60)) and 0xFF000000.toInt()) or 0xFFFFFF; c.drawCircle(rnd(i) * Wf, 2f + rnd(i + 9) * (Hf - 4f), 1f + rnd(i + 30) * 2.2f, p) } }

        cat = "Shapes along"
        add("Stars") { c, p -> p.color = -1; for (i in 0 until 4) { val x = 16f + i * 32f; val h = Path(); for (k in 0 until 10) { val ang = -Math.PI / 2 + Math.PI * k / 5; val rr = if (k % 2 == 0) 12f else 5f; val px = x + (cos(ang) * rr).toFloat(); val py = MID + (sin(ang) * rr).toFloat(); if (k == 0) h.moveTo(px, py) else h.lineTo(px, py) }; h.close(); c.drawPath(h, p) } }
        add("Hearts") { c, p -> p.color = -1; for (i in 0 until 4) { val x = 16f + i * 32f; val h = Path(); h.moveTo(x, MID + 11f); h.cubicTo(x - 20f, MID - 2f, x - 10f, MID - 16f, x, MID - 6f); h.cubicTo(x + 10f, MID - 16f, x + 20f, MID - 2f, x, MID + 11f); c.drawPath(h, p) } }
        add("Bubbles") { c, p -> p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f; for (i in 0 until 6) c.drawCircle(10f + i * 21f, MID + (rnd(i + 3) - 0.5f) * 10f, 5f + rnd(i) * 6f, p) }
        add("Diamonds") { c, p -> p.color = -1; for (i in 0 until 5) { val x = 13f + i * 25f; val h = Path(); h.moveTo(x - 11f, MID); h.lineTo(x, MID - 11f); h.lineTo(x + 11f, MID); h.lineTo(x, MID + 11f); h.close(); c.drawPath(h, p) } }
        add("Sparkle chain") { c, p -> p.color = -1; for (i in 0 until 4) { val x = 16f + i * 32f; val s = 12f - i * 1.5f; val h = Path(); h.moveTo(x, MID - s); h.quadTo(x, MID, x + s, MID); h.quadTo(x, MID, x, MID + s); h.quadTo(x, MID, x - s, MID); h.quadTo(x, MID, x, MID - s); c.drawPath(h, p) } }
        add("Paint stroke") { c, p -> p.color = -1; val h = Path(); h.moveTo(0f, 8f); h.cubicTo(30f, 3f, 70f, 10f, Wf, 7f); h.lineTo(Wf, 22f); h.cubicTo(80f, 27f, 40f, 20f, 0f, 26f); h.close(); c.drawPath(h, p); p.color = 0; p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR); for (i in 0 until 5) c.drawRect(20f + i * 22f, 9f + rnd(i) * 6f, 22f + i * 22f, 12f + rnd(i) * 6f, p); p.xfermode = null }

        return out + moreTrailTextures() + geometricTrailTextures() + softTrailTextures()
    }
}
