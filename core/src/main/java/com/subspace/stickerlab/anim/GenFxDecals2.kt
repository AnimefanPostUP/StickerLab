package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The sixth set, part two: speech bubbles and signs, stamps and badges, game UI and doodles
 * (see GenFxDecals.kt for the shared helpers).
 */

/** [txt] broken into lines of about [maxChars] characters (at word breaks). */
fun dcLines(txt: String, maxChars: Int): List<String> {
    val out = ArrayList<String>()
    var line = ""
    for (word in txt.split(' ').filter { it.isNotEmpty() }) {
        line = if (line.isEmpty()) word else if (line.length + 1 + word.length <= maxChars) "$line $word" else { out += line; word }
    }
    if (line.isNotEmpty()) out += line
    return out.ifEmpty { listOf(" ") }
}

/** Draws the first [q] (0..1) of [path]: a line being drawn on. */
fun dcPartial(c: Canvas, p: Paint, path: Path, q: Float) {
    if (q >= 1f) { c.drawPath(path, p); return }
    if (q <= 0f) return
    val pm = PathMeasure(path, false); val seg = Path()
    pm.getSegment(0f, pm.length * q, seg, true)
    c.drawPath(seg, p)
}

/** A smooth line through the first [n] points ([xs], [ys]). */
fun dcSmooth(path: Path, xs: FloatArray, ys: FloatArray, n: Int) {
    path.reset()
    if (n < 2) return
    path.moveTo(xs[0], ys[0])
    for (k in 1 until n - 1) path.quadTo(xs[k], ys[k], (xs[k] + xs[k + 1]) / 2f, (ys[k] + ys[k + 1]) / 2f)
    path.lineTo(xs[n - 1], ys[n - 1])
}

/** A seed that is 0 at first, for effects that had none before. */
fun GenReg.seed0() = n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN)

/** The decals of the sixth set, part two. */
fun GenReg.decalFx2() {
    bubbleDecals(); badgeDecals(); gameDecals(); doodleDecals()
}

// ---- bubbles & signs -----------------------------------------------------------------------------

private fun GenReg.bubbleDecals() {
    decal(
        EffectType.SHOUT_BUBBLE, "Shout bubble", "A spiky comic shout bubble with your text, shaking.",
        listOf(size("Bubble size", 0.5f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Shakes", 0, 16, 6), seed(), n("spikes", "Spikes", 6, 24, 14, TrackHint.PLAIN), f("depth", "Spike depth", 0f, 0.55f, 0.22f, TrackHint.WIDTH), lineW(), lineSoft()),
        "Head top", listOf(col("fill", "Bubble", 0xFFFFF15A), col("ink", "Ink", 0xFF141414)), text = "AAAH!",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.35f + p("size") * 0.6f); val sd = p("side")
        val jx = if (sp == 0) 0f else s * 0.02f * osc(sp, 0.1f); val jy = if (sp == 0) 0f else s * 0.02f * osc(sp, 0.35f)
        val bx = hd.x + sd * s * 0.9f + jx; val by = hd.y - s * 0.8f + jy
        val path = Path(); val np = i("spikes"); val inner = if (p("depth") == 0.22f) 0.78f else 1f - p("depth")
        for (k in 0 until np * 2) {
            val a = TAU * k / (np * 2)
            val rr = if (k % 2 == 0) 1f else inner - 0.08f * hash(k, 1)
            val x = bx + cos(a) * s * 0.8f * rr; val y = by + sin(a) * s * 0.45f * rr
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val tail = Path(); tail.moveTo(bx - s * 0.12f, by + s * 0.3f); tail.lineTo(hd.x + sd * s * 0.2f, hd.y - s * 0.1f); tail.lineTo(bx + s * 0.12f, by + s * 0.3f); tail.close()
        path.op(tail, Path.Op.UNION)
        fill(p, col("fill")); c.drawPath(path, p)
        stroke(p, col("ink"), s * 0.04f); c.drawPath(path, p)
        val txt = m.text.ifEmpty { " " }
        text(c, p, txt, bx, by, dcFit(p, txt, s, s * 0.3f), col("ink"))
        true
    }
    decal(
        EffectType.WHISPER_BUBBLE, "Whisper bubble", "A soft dashed bubble with quiet text, fading in and out.",
        listOf(size("Bubble size", 0.5f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Fades", 0, 4, 1), ch("edge", "Outline", 0, "Dashed", "Dotted", "Solid"), lineW(), lineSoft()),
        "Head top", listOf(col("fill", "Bubble", 0xFFF4F4FA), col("ink", "Ink", 0xFF5A5A70)), text = "psst…",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.3f + p("size") * 0.5f); val sd = p("side")
        val bx = hd.x + sd * s * 0.85f; val by = hd.y - s * 0.6f
        val a = if (sp == 0) 1f else 0.55f + 0.45f * pulse()
        val path = Path(); dcBubble(path, RectF(bx - s * 0.6f, by - s * 0.25f, bx + s * 0.6f, by + s * 0.25f), hd.x + sd * s * 0.15f, hd.y - s * 0.05f)
        fill(p, fade(col("fill"), 0.85f * a)); c.drawPath(path, p)
        stroke(p, fade(col("ink"), a), s * 0.025f); when (i("edge")) {
            0 -> p.pathEffect = DashPathEffect(floatArrayOf(s * 0.06f, s * 0.05f), 0f)
            1 -> p.pathEffect = DashPathEffect(floatArrayOf(s * 0.002f, s * 0.06f), 0f)
        }
        c.drawPath(path, p); p.pathEffect = null
        val txt = m.text.ifEmpty { " " }
        text(c, p, txt, bx, by, dcFit(p, txt, s, s * 0.2f), fade(col("ink"), a), bold = false)
        true
    }
    decal(
        EffectType.HEART_BUBBLE, "Heart bubble", "A little speech bubble with a beating heart in it.",
        listOf(size("Bubble size", 0.4f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Beats", 0, 8, 2), ch("symbol", "Inside", 0, "Heart", "Star", "Dots"), lineW(), lineSoft()),
        "Head top", listOf(col("fill", "Bubble", 0xFFFFFFFF), col("color", "Heart", 0xFFFF2D55)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.25f + p("size") * 0.45f); val sd = p("side")
        val bx = hd.x + sd * s * 0.8f; val by = hd.y - s * 0.6f
        val path = Path(); dcBubble(path, RectF(bx - s * 0.4f, by - s * 0.32f, bx + s * 0.4f, by + s * 0.32f), hd.x + sd * s * 0.15f, hd.y - s * 0.05f)
        fill(p, col("fill")); c.drawPath(path, p)
        stroke(p, 0x40000000, s * 0.03f); c.drawPath(path, p)
        val beat = if (sp == 0) 1f else 1f + 0.2f * dcBump(fr(sp * t), 0f, 0.25f)
        fill(p, col("color"))
        when (i("symbol")) {
            0 -> { heart(path, bx, by + s * 0.02f, s * 0.17f * beat); c.drawPath(path, p) }
            1 -> { star(path, bx, by, s * 0.2f * beat, 5, 0.48f); c.drawPath(path, p) }
            else -> for (k in -1..1) c.drawCircle(bx + k * s * 0.18f, by, s * 0.06f * (if (k == 0) beat else 1f), p)
        }
        true
    }
    decal(
        EffectType.NAME_TAG, "Name tag", "A \"HELLO my name is\" sticker with your text.",
        listOf(size("Tag size", 0.4f), ang("tilt", "Tilt", -6f), speed("Wobbles", 0, 4, 0), ch("header", "Heading", 0, "Hello my name is", "I am", "Team")),
        "Chest", listOf(col("color", "Tag", 0xFFE53935), col("ink", "Ink", 0xFF1A1A1A)), text = "Sticker",
    ) { c, p ->
        val ch = anchorAt(0.5f, 0.78f); val s = rad * (0.25f + p("size") * 0.45f)
        dcTurned(c, p("tilt") + dcWob(3f), ch.x, ch.y) {
            val r = RectF(ch.x - s * 0.6f, ch.y - s * 0.4f, ch.x + s * 0.6f, ch.y + s * 0.4f)
            fill(p, col("color")); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
            fill(p, -1); c.drawRect(r.left + s * 0.04f, r.top + s * 0.3f, r.right - s * 0.04f, r.bottom - s * 0.1f, p)
            val head = i("header")
            if (head == 0) {
                text(c, p, "HELLO", ch.x, r.top + s * 0.11f, s * 0.15f, -1)
                text(c, p, "my name is", ch.x, r.top + s * 0.235f, s * 0.07f, -1, bold = false)
            } else text(c, p, if (head == 1) "I AM" else "TEAM", ch.x, r.top + s * 0.155f, s * 0.19f, -1)
            val nm = m.text.ifEmpty { " " }
            text(c, p, nm, ch.x, (r.top + s * 0.3f + r.bottom - s * 0.1f) / 2f, dcFit(p, nm, s, s * 0.25f), col("ink"))
        }
        true
    }
    decal(
        EffectType.PRICE_TAG, "Price tag", "A paper price tag on a string, swinging.",
        listOf(size("Tag size", 0.4f), ang("tilt", "Tilt", 20f), speed("Swings", 0, 4, 1), scl("string", "String length", 3f, 0f), b("strike", "Crossed out", false), lineW(), lineSoft()),
        "Where it hangs", listOf(col("color", "Tag", 0xFFF8E7C4), col("ink", "Price", 0xFFD62828)), text = "$9.99",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.3f); val s = rad * (0.2f + p("size") * 0.35f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(10f), an.x, an.y) {
            val tx = an.x + s * 0.3f * p("string"); val ty = an.y + s * 0.35f * p("string")
            val path = Path(); path.moveTo(tx, ty); path.lineTo(tx + s * 0.25f, ty - s * 0.22f); path.lineTo(tx + s * 1.1f, ty - s * 0.22f)
            path.lineTo(tx + s * 1.1f, ty + s * 0.22f); path.lineTo(tx + s * 0.25f, ty + s * 0.22f); path.close()
            stroke(p, 0xFF8A6A40.toInt(), s * 0.02f); c.drawLine(an.x, an.y, tx + s * 0.18f, ty, p)
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.3f), s * 0.025f); c.drawPath(path, p)
            fill(p, -1); c.drawCircle(tx + s * 0.18f, ty, s * 0.045f, p)
            stroke(p, dcInk(cc, 0.3f), s * 0.015f); c.drawCircle(tx + s * 0.18f, ty, s * 0.045f, p)
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, tx + s * 0.68f, ty, dcFit(p, txt, s * 0.75f, s * 0.25f), col("ink"))
            if (i("strike") == 1) { stroke(p, col("ink"), s * 0.035f); c.drawLine(tx + s * 0.33f, ty + s * 0.11f, tx + s * 1.03f, ty - s * 0.11f, p) }
        }
        true
    }
    decal(
        EffectType.WARNING_SIGN, "Warning sign", "A yellow warning triangle with an exclamation mark, blinking.",
        listOf(size("Sign size", 0.4f), speed("Blinks", 0, 8, 2), ch("shape", "Shape", 0, "Triangle", "Diamond", "Circle", "Octagon"), lineW(), lineSoft()), "Beside the head",
        listOf(col("color", "Sign", 0xFFFFC400), col("ink", "Mark", 0xFF141414)), text = "!",
    ) { c, p ->
        val an = anchorAt(0.88f, 0.1f); val s = rad * (0.15f + p("size") * 0.35f)
        val on = if (sp == 0) 1f else if (fr(sp * t) < 0.5f) 1f else 0.6f
        val path = Path(); val shape = i("shape")
        when (shape) {
            0 -> { path.moveTo(an.x, an.y - s * 0.55f); path.lineTo(an.x - s * 0.62f, an.y + s * 0.45f); path.lineTo(an.x + s * 0.62f, an.y + s * 0.45f); path.close() }
            1 -> dcPoly(path, an.x, an.y - s * 0.62f, an.x + s * 0.62f, an.y, an.x, an.y + s * 0.62f, an.x - s * 0.62f, an.y)
            2 -> path.addCircle(an.x, an.y, s * 0.55f, Path.Direction.CW)
            else -> {
                for (k in 0 until 8) {
                    val a = TAU * (k + 0.5f) / 8f; val x = an.x + cos(a) * s * 0.58f; val y = an.y + sin(a) * s * 0.58f
                    if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        fill(p, mix(col("color"), DC_BLACK, (1f - on) * 0.5f)); c.drawPath(path, p)
        stroke(p, col("ink"), s * 0.07f); c.drawPath(path, p)
        text(c, p, m.text.ifEmpty { "!" }, an.x, an.y + if (shape == 0) s * 0.1f else 0f, s * 0.55f, col("ink"))
        true
    }
    decal(
        EffectType.NEON_SIGN, "Neon sign", "Your text as a glowing neon sign, flickering now and then.",
        listOf(size("Sign size", 0.5f), b("plate", "Dark plate", true), speed("Flickers", 0, 4, 1), scl("glow", "Glow size", 2.5f, 0.2f), ang("tilt", "Tilt", 0f), b("two", "Two colors", false)),
        "Sign center", listOf(col("color", "Neon", 0xFFFF3DCB), col("b", "Neon 2", 0xFF22D3EE)), text = "OPEN",
    ) { c, p ->
        val an = anchorAt(0.5f, -0.15f); val s = rad * (0.4f + p("size") * 0.8f); val cc = col("color")
        val txt = m.text.ifEmpty { " " }; val ts = dcFit(p, txt, s * 1.6f, s * 0.45f)
        val q = fr(sp * t)
        val on = if (sp == 0) 1f else if (q in 0.1f..0.13f || q in 0.17f..0.19f) 0.2f else 1f
        if (i("plate") == 1 && p("tilt") == 0f) {
            val tw = dcTextW(p, txt, ts)
            fill(p, 0xD915151F.toInt()); c.drawRoundRect(an.x - tw / 2f - ts * 0.4f, an.y - ts * 0.8f, an.x + tw / 2f + ts * 0.4f, an.y + ts * 0.8f, ts * 0.2f, ts * 0.2f, p)
        }
        p.reset(); p.isAntiAlias = true; p.textSize = ts; p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val base = an.y - (p.ascent() + p.descent()) / 2f
        // a tilted sign turns as a whole, its plate with it
        val tilt = p("tilt")
        if (tilt != 0f) {
            c.save(); c.rotate(tilt, an.x, an.y)
            if (i("plate") == 1) {
                val tw = p.measureText(txt)
                c.drawRoundRect(an.x - tw / 2f - ts * 0.4f, an.y - ts * 0.8f, an.x + tw / 2f + ts * 0.4f, an.y + ts * 0.8f, ts * 0.2f, ts * 0.2f, fill(Paint(), 0xD915151F.toInt()))
            }
        }
        val two = i("two") == 1
        p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = ts * 0.18f; p.color = fade(cc, 0.65f * on)
        // (the paint's own alpha would count twice under a shader: it goes opaque, the colors carry it)
        if (two) { p.shader = LinearGradient(0f, an.y - ts * 0.6f, 0f, an.y + ts * 0.6f, p.color, fade(col("b"), 0.65f * on), Shader.TileMode.CLAMP); p.color = -1 }
        p.maskFilter = BlurMaskFilter(max(1f, ts * 0.25f * this.p("glow")), BlurMaskFilter.Blur.NORMAL); c.drawText(txt, an.x, base, p)
        p.shader = null
        p.maskFilter = null; p.strokeWidth = ts * 0.07f; p.color = fade(mix(cc, -1, 0.6f * on), max(0.35f, on))
        if (two) { p.shader = LinearGradient(0f, an.y - ts * 0.6f, 0f, an.y + ts * 0.6f, p.color, fade(mix(col("b"), -1, 0.6f * on), max(0.35f, on)), Shader.TileMode.CLAMP); p.color = -1 }
        c.drawText(txt, an.x, base, p); p.shader = null
        if (tilt != 0f) c.restore()
        true
    }
    decal(
        EffectType.RIBBON_BANNER, "Ribbon banner", "A curved ribbon banner with folded ends and your text.",
        listOf(size("Banner size", 0.5f), speed("Waves", 0, 4, 1), ang("tilt", "Tilt", 0f), f("curve", "Curve", -2f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), lineW(), lineSoft()), "Banner center",
        listOf(col("color", "Ribbon", 0xFFE53950), col("ink", "Text", 0xFFFFFFFF)), text = "CONGRATS",
    ) { c, p ->
        val an = anchorAt(0.5f, 0.92f); val wd = bounds.width() * (0.3f + p("size") * 0.4f); val hh = wd * 0.24f; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), an.x, an.y) {
            val path = Path()
            // the middle arches above the ends (or below, with a curve under 0)
            val arch = if (p("curve") == 1f) 0f else hh * 0.35f * (p("curve") - 1f)
            for (side in DC_SIDES) {
                path.reset()
                path.moveTo(an.x + side * wd * 0.72f, an.y - hh * 0.15f); path.lineTo(an.x + side * wd * 1.08f, an.y - hh * 0.15f)
                path.lineTo(an.x + side * wd * 0.97f, an.y + hh * 0.3f); path.lineTo(an.x + side * wd * 1.08f, an.y + hh * 0.75f)
                path.lineTo(an.x + side * wd * 0.72f, an.y + hh * 0.75f); path.close()
                fill(p, dcInk(cc, 0.25f)); c.drawPath(path, p)
                path.reset(); path.moveTo(an.x + side * wd * 0.8f, an.y + hh * 0.5f); path.lineTo(an.x + side * wd * 0.72f, an.y + hh * 0.75f)
                path.lineTo(an.x + side * wd * 0.72f, an.y + hh * 0.4f); path.close()
                fill(p, dcInk(cc, 0.5f)); c.drawPath(path, p)
            }
            path.reset()
            path.moveTo(an.x - wd * 0.8f, an.y - hh * 0.5f); path.quadTo(an.x, an.y - hh * 0.85f - arch, an.x + wd * 0.8f, an.y - hh * 0.5f)
            path.lineTo(an.x + wd * 0.8f, an.y + hh * 0.5f); path.quadTo(an.x, an.y + hh * 0.15f - arch, an.x - wd * 0.8f, an.y + hh * 0.5f); path.close()
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.35f), hh * 0.05f); c.drawPath(path, p)
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, an.x, an.y - hh * 0.17f - arch * 0.5f, dcFit(p, txt, wd * 1.3f, hh * 0.55f), col("ink"))
        }
        true
    }
    decal(
        EffectType.PLACARD, "Placard", "A protest sign on a stick with your text, bobbing up and down.",
        listOf(size("Sign size", 0.4f), ang("tilt", "Tilt", 8f), speed("Bobs", 0, 8, 2), scl("stick", "Stick length", 2.5f, 0f), ch("board", "Board", 0, "Square corners", "Rounded", "Oval"), lineW(), lineSoft()),
        "Sign center", listOf(col("color", "Board", 0xFFFFFDF2), col("ink", "Text", 0xFF1A1A1A)), text = "YES!",
    ) { c, p ->
        val an = anchorAt(0.95f, 0.15f); val s = rad * (0.25f + p("size") * 0.45f)
        val bob = if (sp == 0) 0f else -s * 0.12f * abs(osc(sp))
        dcTurned(c, p("tilt") + dcWob(4f), an.x, an.y + s * 1.3f) {
            stroke(p, 0xFF9A6A3A.toInt(), s * 0.08f); c.drawLine(an.x, an.y + bob, an.x, an.y + s * 1.3f * p("stick") + bob, p)
            val r = RectF(an.x - s * 0.7f, an.y - s * 0.45f + bob, an.x + s * 0.7f, an.y + s * 0.35f + bob)
            val board = Path()
            when (i("board")) {
                1 -> board.addRoundRect(r, s * 0.2f, s * 0.2f, Path.Direction.CW)
                2 -> board.addOval(RectF(r.left - s * 0.1f, r.top - s * 0.1f, r.right + s * 0.1f, r.bottom + s * 0.1f), Path.Direction.CW)
                else -> board.addRect(r, Path.Direction.CW)
            }
            fill(p, col("color")); c.drawPath(board, p)
            stroke(p, 0x55000000, s * 0.03f); c.drawPath(board, p)
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, r.centerX(), r.centerY(), dcFit(p, txt, r.width() * 0.85f, r.height() * 0.6f), col("ink"))
        }
        true
    }
    decal(
        EffectType.CALLOUT_ARROW, "Callout arrow", "A hand-drawn arrow with a note pointing at the element (\"me\").",
        listOf(size("Size", 0.5f), f("side", "Side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Draws / loop", 0, 4, 1), scl("dist", "Note distance", 2f, 0.5f), b("under", "Note below", false), lineW(), lineSoft()),
        "Pointed at", listOf(col("color", "Ink", 0xFFFF3B30)), text = "me",
    ) { c, p ->
        val tg = anchorAt(0.8f, 0.25f); val s = rad * (0.3f + p("size") * 0.5f); val sd = if (p("side") < 0f) -1f else 1f
        val dn = if (i("under") == 1) -1f else 1f
        val lx = tg.x + sd * s * 0.9f * p("dist"); val ly = tg.y - s * 0.75f * p("dist") * dn
        val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.4f)
        val path = Path(); path.moveTo(lx - sd * s * 0.1f, ly + s * 0.18f * dn)
        path.quadTo(lx - sd * s * 0.05f, tg.y - s * 0.05f * dn, tg.x + sd * s * 0.12f, tg.y)
        stroke(p, col("color"), u * 0.008f * (0.6f + p("size")))
        dcPartial(c, p, path, q)
        if (q >= 1f) {
            val pm = PathMeasure(path, false); val pos = FloatArray(2); val tan = FloatArray(2)
            pm.getPosTan(pm.length, pos, tan)
            val ang = kotlin.math.atan2(tan[1], tan[0]); val hl = s * 0.14f
            for (d in DC_SIDES) c.drawLine(pos[0], pos[1], pos[0] - cos(ang + d * 0.5f) * hl, pos[1] - sin(ang + d * 0.5f) * hl, p)
        }
        val txt = m.text.ifEmpty { " " }
        text(c, p, txt, lx, ly, dcFit(p, txt, s * 0.9f, s * 0.3f), col("color"), bold = false)
        true
    }
    decal(
        EffectType.BOUNCING_ARROW, "Bouncing arrow", "A big arrow pointing down at the element, bouncing: look here!",
        listOf(size("Arrow size", 0.4f), ang("tilt", "Tilt", 0f), speed("Bounces", 0, 8, 2), ch("style", "Style", 0, "Arrow", "Chevrons", "Triangle"), scl("len", "Stem length", 2f, 0.3f), lineW(), lineSoft()),
        "Pointed at", listOf(col("color", "Arrow", 0xFFFF3B30)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = rad * (0.15f + p("size") * 0.3f)
        val bob = if (sp == 0) 0f else s * 0.35f * abs(sin(PIF * sp * t))
        val ty = hd.y - s * 0.15f - bob
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val path = Path(); val tail = if (p("len") == 1f) ty - s * 1.1f else ty - s * (0.5f + 0.6f * p("len"))
            when (i("style")) {
                1 -> for (k in 0..1) {
                    val y = ty - k * s * 0.5f * p("len")
                    path.moveTo(hd.x - s * 0.5f, y - s * 0.45f); path.lineTo(hd.x, y); path.lineTo(hd.x + s * 0.5f, y - s * 0.45f)
                    path.lineTo(hd.x + s * 0.5f, y - s * 0.75f); path.lineTo(hd.x, y - s * 0.3f); path.lineTo(hd.x - s * 0.5f, y - s * 0.75f); path.close()
                }
                2 -> dcPoly(path, hd.x, ty, hd.x - s * 0.5f, ty - s * 0.8f, hd.x + s * 0.5f, ty - s * 0.8f)
                else -> {
                    path.moveTo(hd.x, ty); path.lineTo(hd.x - s * 0.5f, ty - s * 0.5f); path.lineTo(hd.x - s * 0.2f, ty - s * 0.5f)
                    path.lineTo(hd.x - s * 0.2f, tail); path.lineTo(hd.x + s * 0.2f, tail); path.lineTo(hd.x + s * 0.2f, ty - s * 0.5f)
                    path.lineTo(hd.x + s * 0.5f, ty - s * 0.5f); path.close()
                }
            }
            stroke(p, -1, s * 0.14f); c.drawPath(path, p)
            fill(p, col("color")); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.STICKY_NOTE, "Sticky note", "A yellow sticky note with your text, fluttering a little.",
        listOf(size("Note size", 0.4f), ang("tilt", "Tilt", 6f), speed("Flutters", 0, 4, 1), ch("hold", "Held by", 0, "Nothing", "Tape", "Pin")),
        "Note center", listOf(col("color", "Note", 0xFFFFE867), col("ink", "Ink", 0xFF2A2A40)), text = "to do: nap",
    ) { c, p ->
        val an = anchorAt(0.95f, 0.2f); val s = rad * (0.25f + p("size") * 0.4f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), an.x, an.y - s * 0.5f) {
            fill(p, 0x30000000); c.drawRect(an.x - s * 0.47f, an.y - s * 0.45f, an.x + s * 0.53f, an.y + s * 0.55f, p)
            fill(p, cc); c.drawRect(an.x - s * 0.5f, an.y - s * 0.5f, an.x + s * 0.5f, an.y + s * 0.5f, p)
            fill(p, dcInk(cc, 0.08f)); c.drawRect(an.x - s * 0.5f, an.y - s * 0.5f, an.x + s * 0.5f, an.y - s * 0.38f, p)
            val curl = Path(); curl.moveTo(an.x + s * 0.5f, an.y + s * 0.3f); curl.lineTo(an.x + s * 0.3f, an.y + s * 0.5f); curl.lineTo(an.x + s * 0.5f, an.y + s * 0.5f); curl.close()
            fill(p, mix(cc, -1, 0.4f)); c.drawPath(curl, p)
            when (i("hold")) {
                1 -> { fill(p, 0x99E8E2C8.toInt()); c.drawRect(an.x - s * 0.22f, an.y - s * 0.6f, an.x + s * 0.22f, an.y - s * 0.4f, p) }
                2 -> { dcBall(c, p, an.x, an.y - s * 0.44f, s * 0.09f, 0xFFE53935.toInt()) }
            }
            val ls = dcLines(m.text.ifEmpty { " " }, 10).take(4)
            var ts = s * 0.2f
            for (l in ls) ts = min(ts, dcFit(p, l, s * 0.85f, s * 0.2f))
            for ((j, l) in ls.withIndex()) text(c, p, l, an.x, an.y + s * 0.06f + (j - (ls.size - 1) / 2f) * ts * 1.2f, ts, col("ink"), bold = false)
        }
        true
    }
}

// ---- stamps & badges -----------------------------------------------------------------------------

private fun GenReg.badgeDecals() {
    decal(
        EffectType.STAMP_SLAM, "Stamp", "A rubber stamp with your text slamming down onto the element.",
        listOf(size("Stamp size", 0.5f), ang("tilt", "Tilt", -12f), speed("Slams / loop", 0, 4, 1), ch("frame", "Frame", 0, "Box", "Double box", "Oval", "None"), lineW(), lineSoft()),
        "Stamp center", listOf(col("color", "Ink", 0xFFE0242B)), text = "APPROVED",
    ) { c, p ->
        val an = anchorAt(0.5f, 0.5f); val cc = col("color"); val txt = m.text.ifEmpty { " " }
        val ts = dcFit(p, txt, bounds.width() * (0.4f + p("size") * 0.5f), rad * 0.4f)
        val q = if (sp == 0) 0.5f else fr(sp * t)
        val sc = if (q < 0.12f) lerp(2.6f, 1f, (q / 0.12f) * (q / 0.12f)) else 1f
        val a = if (sp == 0) 1f else sm(0f, 0.06f, q) * (1f - sm(0.92f, 1f, q))
        val tw = dcTextW(p, txt, ts)
        dcTurned(c, p("tilt"), an.x, an.y) {
            dcScaled(c, sc, sc, an.x, an.y) {
                val r = RectF(an.x - tw / 2f - ts * 0.35f, an.y - ts * 0.75f, an.x + tw / 2f + ts * 0.35f, an.y + ts * 0.75f)
                stroke(p, fade(cc, 0.9f * a), ts * 0.12f)
                when (i("frame")) {
                    0 -> c.drawRoundRect(r, ts * 0.15f, ts * 0.15f, p)
                    1 -> {
                        c.drawRoundRect(r, ts * 0.15f, ts * 0.15f, p)
                        stroke(p, fade(cc, 0.9f * a), ts * 0.05f); c.drawRoundRect(r.left - ts * 0.18f, r.top - ts * 0.18f, r.right + ts * 0.18f, r.bottom + ts * 0.18f, ts * 0.25f, ts * 0.25f, p)
                    }
                    2 -> c.drawOval(r.left - ts * 0.3f, r.top - ts * 0.45f, r.right + ts * 0.3f, r.bottom + ts * 0.45f, p)
                }
                text(c, p, txt, an.x, an.y, ts, fade(cc, 0.9f * a))
            }
        }
        true
    }
    decal(
        EffectType.VERIFIED_CHECK, "Verified badge", "A blue verified badge with a check mark, popping.",
        listOf(size("Badge size", 0.4f), speed("Pops", 0, 4, 1), n("points", "Scallops", 3, 20, 12, TrackHint.PLAIN), f("glitch", "Glitch", 0f, 1f, 0f), lineW(), lineSoft()), "Beside the head", listOf(col("color", "Badge", 0xFF1D9BF0), col("ink", "Check", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.9f, 0.1f); val s = rad * (0.08f + p("size") * 0.2f)
        val sc = if (sp == 0) 1f else 1f + 0.15f * dcBump(fr(sp * t), 0f, 0.2f)
        // for a moment of each pop it breaks up and shows what it is
        val gl = p("glitch"); val q = fr(sp * t); val broken = gl > 0f && sp > 0 && q > 0.4f && q < 0.75f
        fun badge(dx: Float) = dcScaled(c, sc, sc, an.x, an.y) {
            c.save(); c.translate(dx, 0f)
            val path = Path(); star(path, an.x, an.y, s, i("points"), 0.86f)
            stroke(p, -1, s * 0.2f); c.drawPath(path, p)
            fill(p, if (broken) dcInk(col("color"), 0.55f) else col("color")); c.drawPath(path, p)
            stroke(p, col("ink"), s * 0.16f)
            val ck = Path()
            if (broken) { ck.moveTo(an.x - s * 0.3f, an.y - s * 0.3f); ck.lineTo(an.x + s * 0.3f, an.y + s * 0.3f); ck.moveTo(an.x + s * 0.3f, an.y - s * 0.3f); ck.lineTo(an.x - s * 0.3f, an.y + s * 0.3f) }
            else { ck.moveTo(an.x - s * 0.38f, an.y + s * 0.02f); ck.lineTo(an.x - s * 0.1f, an.y + s * 0.3f); ck.lineTo(an.x + s * 0.4f, an.y - s * 0.25f) }
            c.drawPath(ck, p); c.restore()
        }
        if (!broken) badge(0f) else { val st = (q * 24).toInt(); val h = s * 0.5f; for (k in 0 until 6) { val y = an.y - 3 * h + k * h; c.save(); c.clipRect(an.x - s * 3, y, an.x + s * 3, y + h); badge((hash(st, k) - 0.5f) * s * gl); c.restore() } }
        true
    }
    decal(
        EffectType.WAX_SEAL, "Wax seal", "A red wax seal with an emblem (the text), pressed on.",
        listOf(size("Seal size", 0.4f), speed("Wobbles", 0, 4, 0), seed(), n("bumps", "Edge bumps", 0, 12, 5, TrackHint.PLAIN), f("rough", "Rough edge", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), lineW(), lineSoft()), "Seal center",
        listOf(col("color", "Wax", 0xFFB3162B)), text = "♥",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.8f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(5f), an.x, an.y) {
            val path = Path(); val np = 28
            for (k in 0 until np) {
                val a = TAU * k / np; val rr = s * (1f + 0.1f * (hash(k, 1) - 0.5f) * p("rough") + 0.05f * sin(i("bumps") * a))
                val x = an.x + cos(a) * rr; val y = an.y + sin(a) * rr
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.save(); c.translate(s * 0.06f, s * 0.08f); fill(p, 0x40000000); c.drawPath(path, p); c.restore()
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.3f), s * 0.07f); c.drawCircle(an.x, an.y, s * 0.68f, p)
            text(c, p, m.text.ifEmpty { "♥" }, an.x, an.y, s * 0.75f, dcInk(cc, 0.35f))
            fill(p, 0x40FFFFFF); c.drawOval(an.x - s * 0.6f, an.y - s * 0.7f, an.x - s * 0.1f, an.y - s * 0.45f, p)
        }
        true
    }
    decal(
        EffectType.ROSETTE, "Prize rosette", "A prize ribbon rosette with tails and your text (\"1st\").",
        listOf(size("Rosette size", 0.4f), speed("Sways", 0, 4, 1), n("petals", "Frills", 6, 30, 18, TrackHint.PLAIN), scl("tails", "Tail length", 2f, 0f), lineW(), lineSoft()), "Rosette center",
        listOf(col("color", "Ribbon", 0xFF1E63D6), col("ink", "Text", 0xFFFFD54A)), text = "1st",
    ) { c, p ->
        val an = anchorAt(0.88f, 0.55f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(6f), an.x, an.y - s) {
            val path = Path(); val tl = p("tails")
            for (side in DC_SIDES) {
                if (tl <= 0f) break
                c.save(); if (tl != 1f) c.scale(1f, tl, an.x, an.y)
                path.reset(); path.moveTo(an.x + side * s * 0.05f, an.y); path.lineTo(an.x + side * s * 0.45f, an.y)
                path.lineTo(an.x + side * s * 0.6f, an.y + s * 1.4f); path.lineTo(an.x + side * s * 0.45f, an.y + s * 1.25f)
                path.lineTo(an.x + side * s * 0.3f, an.y + s * 1.45f); path.close()
                fill(p, dcInk(cc, 0.15f)); c.drawPath(path, p)
                c.restore()
            }
            star(path, an.x, an.y, s * 0.8f, i("petals"), 0.86f); fill(p, mix(cc, -1, 0.25f)); c.drawPath(path, p)
            fill(p, cc); c.drawCircle(an.x, an.y, s * 0.58f, p)
            stroke(p, col("ink"), s * 0.04f); c.drawCircle(an.x, an.y, s * 0.48f, p)
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, an.x, an.y, dcFit(p, txt, s * 0.75f, s * 0.4f), col("ink"))
        }
        true
    }
    decal(
        EffectType.STAR_RATING, "Star rating", "Five stars filling up one after another.",
        listOf(size("Star size", 0.4f), f("rating", "Rating", 0f, 5f, 5f, TrackHint.PLAIN, "%.1f"), speed("Fills / loop", 0, 4, 1), n("stars", "Stars", 1, 10, 5, TrackHint.PLAIN), ch("shape", "Shape", 0, "Stars", "Hearts", "Dots", "Diamonds"), scl("gap", "Spacing", 2f, 0.7f), lineW(), lineSoft()),
        "Below the element", listOf(col("color", "Stars", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.5f, 1f); val r = rad * (0.05f + p("size") * 0.1f); val cc = col("color")
        val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.6f) * (1f - sm(0.92f, 1f, fr(sp * t)))
        val ns = i("stars"); val shape = i("shape")
        // the rating stays "of five" whatever the number of stars
        val shown = q * if (ns == 5) p("rating") else p("rating") * ns / 5f
        val y = an.y + r * 1.4f; val path = Path()
        for (k in 0 until ns) {
            val x = an.x + (k - (ns - 1) / 2f) * r * 2.3f * p("gap")
            val fl = cl(shown - k); val sc = 1f + 0.25f * dcBump(shown - k, 0f, 1f)
            if (shape == 0) star(path, x, y, r * sc, 5, 0.48f) else dcMark(path, shape + 1, x, y, r * sc)
            fill(p, 0xFFD9D9DE.toInt()); c.drawPath(path, p)
            if (fl > 0f) { c.save(); c.clipRect(x - r * sc, y - r * sc, x - r * sc + 2f * r * sc * fl, y + r * sc); fill(p, cc); c.drawPath(path, p); c.restore() }
            stroke(p, dcInk(cc, 0.35f), r * 0.1f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.TROPHY, "Trophy", "A shiny gold trophy cup beside the element, glinting.",
        listOf(size("Trophy size", 0.4f), speed("Glints", 0, 4, 1), b("handles", "Handles", true), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Trophy base", listOf(col("color", "Gold", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.92f, 0.85f); val s = rad * (0.15f + p("size") * 0.3f); val cc = col("color"); val x = an.x; val y = an.y - s * 0.45f
        val tilt = p("tilt")
        if (tilt != 0f) { c.save(); c.rotate(tilt, an.x, an.y) }
        if (i("handles") == 1) {
            stroke(p, dcInk(cc, 0.15f), s * 0.08f)
            c.drawArc(RectF(x - s * 0.72f, y - s * 0.85f, x - s * 0.22f, y - s * 0.35f), 90f, 180f, false, p)
            c.drawArc(RectF(x + s * 0.22f, y - s * 0.85f, x + s * 0.72f, y - s * 0.35f), 270f, 180f, false, p)
        }
        val cup = Path(); cup.moveTo(x - s * 0.45f, y - s * 0.9f); cup.lineTo(x + s * 0.45f, y - s * 0.9f)
        cup.quadTo(x + s * 0.45f, y - s * 0.1f, x, y - s * 0.05f); cup.quadTo(x - s * 0.45f, y - s * 0.1f, x - s * 0.45f, y - s * 0.9f); cup.close()
        fill(p, cc); c.drawPath(cup, p)
        c.drawRect(x - s * 0.08f, y - s * 0.08f, x + s * 0.08f, y + s * 0.25f, p)
        fill(p, dcInk(cc, 0.35f)); c.drawRoundRect(x - s * 0.35f, y + s * 0.25f, x + s * 0.35f, y + s * 0.45f, s * 0.05f, s * 0.05f, p)
        fill(p, 0x55FFFFFF); c.drawRect(x - s * 0.3f, y - s * 0.85f, x - s * 0.18f, y - s * 0.3f, p)
        stroke(p, dcInk(cc, 0.4f), s * 0.03f); c.drawPath(cup, p)
        if (sp != 0) {
            val gl = dcBump(fr(sp * t), 0f, 0.25f)
            if (gl > 0f) { fill(p, fade(-1, gl)); val st = Path(); star(st, x + s * 0.25f, y - s * 0.7f, s * 0.3f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        if (tilt != 0f) c.restore()
        true
    }
    decal(
        EffectType.GOLD_STAR, "Gold star", "A big gold-star sticker with a white border and a shine passing over.",
        listOf(size("Star size", 0.4f), speed("Shines", 0, 4, 1), n("points", "Points", 3, 12, 5, TrackHint.PLAIN), f("inner", "Point depth", 0.2f, 0.9f, 0.48f, TrackHint.WIDTH), lineW(), lineSoft()), "Star center", listOf(col("color", "Gold", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.12f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(8f), an.x, an.y) {
            val path = Path(); star(path, an.x, an.y, s, i("points"), p("inner"))
            stroke(p, -1, s * 0.22f); c.drawPath(path, p)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(an.x - s * 0.2f, an.y - s * 0.3f, s * 1.2f, intArrayOf(mix(cc, -1, 0.4f), cc, dcInk(cc, 0.2f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(path, p); p.shader = null
            if (sp != 0) {
                val q = fr(sp * t)
                c.save(); c.clipPath(path)
                stroke(p, 0x99FFFFFF.toInt(), s * 0.25f); val gx = an.x - s * 1.8f + q * s * 3.6f
                c.drawLine(gx - s, an.y + s, gx + s, an.y - s, p); c.restore()
            }
            stroke(p, dcInk(cc, 0.3f), s * 0.04f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.CORNER_RIBBON, "Corner ribbon", "A diagonal ribbon across a corner of the element, with your text.",
        listOf(size("Ribbon size", 0.4f), ch("corner", "Corner", 1, "Top left", "Top right", "Bottom left", "Bottom right"), speed("Shines", 0, 4, 1), scl("width", "Ribbon width", 2f, 0.5f), lineW(), lineSoft()),
        null, listOf(col("color", "Ribbon", 0xFFE53935), col("ink", "Text", 0xFFFFFFFF)), text = "NEW",
    ) { c, p ->
        val corner = i("corner"); val left = corner % 2 == 0; val top = corner < 2
        val d = min(bounds.width(), bounds.height()) * (0.15f + p("size") * 0.2f)
        val mx = (if (left) bounds.left else bounds.right) + (if (left) 1f else -1f) * d * 0.7071f
        val my = (if (top) bounds.top else bounds.bottom) + (if (top) 1f else -1f) * d * 0.7071f
        val hh = d * 0.45f * p("width"); val cc = col("color")
        c.save(); c.clipRect(bounds)
        dcTurned(c, if (left == top) -45f else 45f, mx, my) {
            val r = RectF(mx - d * 2f, my - hh / 2f, mx + d * 2f, my + hh / 2f)
            fill(p, cc); c.drawRect(r, p)
            stroke(p, mix(cc, -1, 0.4f), hh * 0.04f)
            c.drawLine(r.left, r.top + hh * 0.1f, r.right, r.top + hh * 0.1f, p); c.drawLine(r.left, r.bottom - hh * 0.1f, r.right, r.bottom - hh * 0.1f, p)
            if (sp != 0) {
                val gx = mx - d * 2f + fr(sp * t) * d * 4f
                fill(p, 0x55FFFFFF); val sh = Path(); sh.moveTo(gx, r.top); sh.lineTo(gx + hh * 0.4f, r.top); sh.lineTo(gx, r.bottom); sh.lineTo(gx - hh * 0.4f, r.bottom); sh.close(); c.drawPath(sh, p)
            }
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, mx, my, dcFit(p, txt, d * 1.3f, hh * 0.6f), col("ink"))
        }
        c.restore()
        true
    }
    decal(
        EffectType.HEART_STICKER, "Heart sticker", "A puffy heart sticker with a white border, bouncing.",
        listOf(size("Heart size", 0.4f), speed("Bounces", 0, 8, 2), ang("tilt", "Tilt", 0f), scl("edge", "Border width", 2f, 0f), lineW(), lineSoft()), "Heart center", listOf(col("color", "Heart", 0xFFFF4F8B), col("border", "Border", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0.15f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        val k = if (sp == 0) 0f else dcBump(fr(sp * t), 0f, 0.3f)
        dcTurned(c, p("tilt"), an.x, an.y) { dcScaled(c, 1f + 0.1f * k, 1f - 0.12f * k, an.x, an.y + s) {
            val path = Path(); heart(path, an.x, an.y, s)
            c.save(); c.translate(s * 0.08f, s * 0.12f); stroke(p, 0x30000000, s * 0.4f); c.drawPath(path, p); fill(p, 0x30000000); c.drawPath(path, p); c.restore()
            if (p("edge") > 0f) { stroke(p, col("border"), s * 0.4f * p("edge")); c.drawPath(path, p) }
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(an.x - s * 0.4f, an.y - s * 0.4f, s * 1.5f, intArrayOf(mix(cc, -1, 0.45f), cc, dcInk(cc, 0.2f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(path, p); p.shader = null
            fill(p, 0xAAFFFFFF.toInt()); c.drawOval(an.x - s * 0.7f, an.y - s * 0.5f, an.x - s * 0.35f, an.y - s * 0.25f, p)
        } }
        true
    }
    decal(
        EffectType.SMILEY_STICKER, "Smiley sticker", "A yellow smiley sticker that winks now and then.",
        listOf(size("Smiley size", 0.4f), speed("Winks", 0, 4, 1), ch("mood", "Mouth", 0, "Smile", "Big grin", "Frown", "Surprised"), lineW(), lineSoft()), "Smiley center",
        listOf(col("color", "Face", 0xFFFFD23F), col("ink", "Ink", 0xFF2A1E00)),
    ) { c, p ->
        val an = anchorAt(0.12f, 0.15f); val r = rad * (0.08f + p("size") * 0.18f); val cc = col("color"); val ink = col("ink")
        val wink = sp != 0 && fr(sp * t) in 0.4f..0.55f
        stroke(p, -1, r * 0.3f); c.drawCircle(an.x, an.y, r, p)
        fill(p, cc); c.drawCircle(an.x, an.y, r, p)
        stroke(p, dcInk(cc, 0.3f), r * 0.05f); c.drawCircle(an.x, an.y, r, p)
        fill(p, ink); c.drawOval(an.x - r * 0.42f, an.y - r * 0.45f, an.x - r * 0.2f, an.y - r * 0.05f, p)
        if (wink) { stroke(p, ink, r * 0.1f); c.drawLine(an.x + r * 0.18f, an.y - r * 0.22f, an.x + r * 0.45f, an.y - r * 0.25f, p) }
        else { fill(p, ink); c.drawOval(an.x + r * 0.2f, an.y - r * 0.45f, an.x + r * 0.42f, an.y - r * 0.05f, p) }
        stroke(p, ink, r * 0.1f)
        when (i("mood")) {
            0 -> c.drawArc(RectF(an.x - r * 0.55f, an.y - r * 0.45f, an.x + r * 0.55f, an.y + r * 0.55f), 25f, 130f, false, p)
            1 -> { fill(p, ink); c.drawArc(RectF(an.x - r * 0.55f, an.y - r * 0.4f, an.x + r * 0.55f, an.y + r * 0.65f), 0f, 180f, true, p) }
            2 -> c.drawArc(RectF(an.x - r * 0.5f, an.y + r * 0.2f, an.x + r * 0.5f, an.y + r * 0.9f), 210f, 120f, false, p)
            else -> { fill(p, ink); c.drawOval(an.x - r * 0.2f, an.y + r * 0.15f, an.x + r * 0.2f, an.y + r * 0.6f, p) }
        }
        true
    }
    decal(
        EffectType.PIN_BUTTON, "Pin button", "A round pin-back button with your text and a shiny rim.",
        listOf(size("Pin size", 0.4f), ang("tilt", "Tilt", -10f), speed("Wobbles", 0, 4, 0), f("rim", "Metal rim", 0f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), b("sunburst", "Sunburst", false), lineW(), lineSoft()), "Pin center",
        listOf(col("color", "Pin", 0xFF7B4DFF), col("ink", "Text", 0xFFFFFFFF)), text = "LOL",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.75f); val r = rad * (0.1f + p("size") * 0.22f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(6f), an.x, an.y) {
            fill(p, 0x35000000); c.drawCircle(an.x + r * 0.08f, an.y + r * 0.12f, r * 1.05f, p)
            fill(p, cc); c.drawCircle(an.x, an.y, r, p)
            if (i("sunburst") == 1) {
                fill(p, mix(cc, -1, 0.18f)); val oval = RectF(an.x - r * 0.95f, an.y - r * 0.95f, an.x + r * 0.95f, an.y + r * 0.95f)
                for (k in 0 until 8) c.drawArc(oval, k * 45f, 22.5f, true, p)
            }
            stroke(p, mix(cc, -1, 0.3f), r * 0.06f); c.drawCircle(an.x, an.y, r * 0.82f, p)
            val txt = m.text.ifEmpty { " " }
            text(c, p, txt, an.x, an.y, dcFit(p, txt, r * 1.4f, r * 0.7f), col("ink"))
            if (p("rim") > 0f) { stroke(p, 0xFFC9CDD6.toInt(), r * 0.1f * p("rim")); c.drawCircle(an.x, an.y, r, p) }
            fill(p, 0x33FFFFFF); c.drawArc(RectF(an.x - r * 0.9f, an.y - r * 0.9f, an.x + r * 0.9f, an.y + r * 0.5f), 180f, 180f, true, p)
        }
        true
    }
    decal(
        EffectType.HUNDRED_POINTS, "100 points", "A slanted red \"100\" with two underlines, pulsing. Keep it 100.",
        listOf(size("Size", 0.4f), speed("Pulses", 0, 8, 2), n("lines", "Underlines", 0, 3, 2, TrackHint.PLAIN), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Center", listOf(col("color", "Ink", 0xFFE8202A)), text = "100",
    ) { c, p ->
        val an = anchorAt(0.85f, 0.15f); val s = rad * (0.15f + p("size") * 0.3f); val cc = col("color")
        val sc = if (sp == 0) 1f else 1f + 0.1f * pulse()
        dcTurned(c, p("tilt"), an.x, an.y) { dcScaled(c, sc, sc, an.x, an.y) {
            c.save(); c.translate(an.x, an.y); c.skew(-0.25f, 0f)
            text(c, p, m.text.ifEmpty { "100" }, 0f, 0f, s, cc)
            c.restore()
            stroke(p, cc, s * 0.09f)
            val path = Path(); val nl = i("lines")
            if (nl >= 1) { path.moveTo(an.x - s * 0.8f, an.y + s * 0.5f); path.quadTo(an.x, an.y + s * 0.42f, an.x + s * 0.75f, an.y + s * 0.45f); c.drawPath(path, p) }
            if (nl >= 2) { path.reset(); path.moveTo(an.x - s * 0.7f, an.y + s * 0.7f); path.quadTo(an.x, an.y + s * 0.62f, an.x + s * 0.6f, an.y + s * 0.65f); c.drawPath(path, p) }
            if (nl >= 3) { path.reset(); path.moveTo(an.x - s * 0.55f, an.y + s * 0.9f); path.quadTo(an.x, an.y + s * 0.82f, an.x + s * 0.45f, an.y + s * 0.85f); c.drawPath(path, p) }
        } }
        true
    }
}

// ---- game & UI -----------------------------------------------------------------------------------

private fun GenReg.gameDecals() {
    decal(
        EffectType.XP_POPUP, "XP pop-up", "\"+100 XP\" floating up and fading, like in a game.",
        listOf(size("Text size", 0.4f), n("count", "Pop-ups", 1, 4, 1, TrackHint.PLAIN), speed("Pops / loop", 1, 4, 1), scl("rise", "Rise height", 2.5f, -1.5f), scl("gap", "Spacing", 2.5f, 0f)),
        "Where it starts", listOf(col("color", "Text", 0xFF7CFF4F)), text = "+100 XP",
    ) { c, p ->
        val an = anchorAt(0.5f, 0.1f); val ts = rad * (0.1f + p("size") * 0.2f); val nc = i("count"); val txt = m.text.ifEmpty { " " }
        for (k in 0 until nc) {
            val q = fr(sp * t + k / nc.toFloat()); val a = dcLife(q, 0.08f, 0.35f); val sc = dcPop(q, 0.12f)
            text(c, p, txt, an.x + (k - (nc - 1) / 2f) * ts * 1.5f * p("gap"), an.y - q * rad * 0.6f * p("rise"), ts * sc, fade(col("color"), a), fade(DC_BLACK, a))
        }
        true
    }
    decal(
        EffectType.LEVEL_UP, "Level up", "\"LEVEL UP!\" bursting out with turning rays and an arrow.",
        listOf(size("Size", 0.5f), speed("Times / loop", 0, 4, 1), n("beams", "Rays", 0, 24, 12, TrackHint.PLAIN), b("up", "Arrow", true), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Text", 0xFFFFE14D), col("rays", "Rays", 0xFFFFB300), col("arrow", "Arrow", 0xFF3DDC5A)), text = "LEVEL UP!",
    ) { c, p ->
        val an = anchorAt(0.5f, -0.05f); val s = rad * (0.3f + p("size") * 0.6f)
        val q = if (sp == 0) 0.5f else fr(sp * t); val sc = dcPop(q, 0.15f); val a = if (sp == 0) 1f else 1f - sm(0.85f, 1f, q)
        val path = Path(); val nr = i("beams"); val turn = TAU / max(1, nr).toFloat() * q
        fill(p, fade(col("rays"), 0.35f * a))
        for (j in 0 until nr) {
            val a0 = turn + TAU * j / nr.toFloat(); val a1 = a0 + TAU / (nr * 2).toFloat(); val rr = s * 0.9f * sc
            path.reset(); path.moveTo(an.x, an.y); path.lineTo(an.x + cos(a0) * rr, an.y + sin(a0) * rr * 0.6f); path.lineTo(an.x + cos(a1) * rr, an.y + sin(a1) * rr * 0.6f); path.close()
            c.drawPath(path, p)
        }
        val txt = m.text.ifEmpty { " " }
        text(c, p, txt, an.x, an.y, dcFit(p, txt, s * 1.6f, s * 0.32f) * sc, fade(col("color"), a), fade(0xFF5A2D00.toInt(), a))
        val ay = an.y - s * 0.3f * sc - (if (sp == 0) 0f else s * 0.05f * osc(sp * 2)); val aw = s * 0.12f * sc
        path.reset(); path.moveTo(an.x, ay - aw * 1.5f); path.lineTo(an.x - aw, ay - aw * 0.4f); path.lineTo(an.x - aw * 0.4f, ay - aw * 0.4f)
        path.lineTo(an.x - aw * 0.4f, ay + aw * 0.6f); path.lineTo(an.x + aw * 0.4f, ay + aw * 0.6f); path.lineTo(an.x + aw * 0.4f, ay - aw * 0.4f); path.lineTo(an.x + aw, ay - aw * 0.4f); path.close()
        if (i("up") == 1) {
            fill(p, fade(col("arrow"), a)); c.drawPath(path, p)
            stroke(p, fade(DC_BLACK, a * 0.6f), aw * 0.12f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.COMBO_COUNTER, "Combo counter", "A game combo counter (x1, x2, x3…) punching up on every hit.",
        listOf(size("Size", 0.4f), n("count", "Highest combo", 2, 30, 9, TrackHint.PLAIN), speed("Combos / loop", 1, 4, 1), ang("tilt", "Tilt", -8f), scl("punch", "Punch", 3f, 0f)),
        "Counter center", listOf(col("ink", "Outline", 0xFF1A1A1A)), text = "COMBO!",
    ) { c, p ->
        val an = anchorAt(0.9f, 0.2f); val s = rad * (0.2f + p("size") * 0.35f); val mxc = i("count")
        val q = fr(sp * t); val k = (q * mxc).toInt().coerceIn(0, mxc - 1) + 1; val ph = fr(q * mxc)
        val punch = 1f + 0.35f * p("punch") * (1f - ph) * (1f - ph) * (1f - ph)
        val cc = fromHsv(0.14f - 0.14f * k / mxc, 0.9f, 1f)
        dcTurned(c, p("tilt") + (1f - ph) * 6f, an.x, an.y) {
            text(c, p, "x$k", an.x, an.y, s * 0.55f * punch, cc, col("ink"))
            text(c, p, m.text.ifEmpty { " " }, an.x, an.y + s * 0.42f, s * 0.2f, -1, col("ink"))
        }
        true
    }
    decal(
        EffectType.MANA_BAR, "Mana bar", "A blue game mana bar over the head, shimmering as it drains and refills.",
        listOf(size("Bar size", 0.5f), f("low", "Lowest", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Drains", 0, 4, 1), n("parts", "Segments", 0, 20, 0, TrackHint.PLAIN)), "Head top",
        listOf(col("color", "Mana", 0xFF2E7DFF)), text = "MP",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val bw = rad * (0.6f + p("size") * 1.2f); val bh = bw * 0.12f; val cc = col("color")
        val sw = sin(PIF * fr(sp * t)); val mp = if (sp == 0) 1f else lerp(1f, p("low"), sw * sw)
        val r = RectF(hd.x - bw / 2f, hd.y - bh * 4f, hd.x + bw / 2f, hd.y - bh * 3f)
        fill(p, 0xDD202024.toInt()); c.drawRoundRect(r, bh * 0.3f, bh * 0.3f, p)
        val fr0 = RectF(r.left + bh * 0.15f, r.top + bh * 0.15f, r.left + bh * 0.15f + (r.width() - bh * 0.3f) * mp, r.bottom - bh * 0.15f)
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, fr0.top, 0f, fr0.bottom, mix(cc, -1, 0.35f), dcInk(cc, 0.2f), Shader.TileMode.CLAMP)
        c.drawRoundRect(fr0, bh * 0.2f, bh * 0.2f, p); p.shader = null
        if (sp != 0 && fr0.width() > 1f) {
            c.save(); c.clipRect(fr0)
            val gx = fr0.left + fr(2 * sp * t) * (r.width() + bh * 2f) - bh
            fill(p, 0x66FFFFFF); c.drawRect(gx - bh * 0.4f, fr0.top, gx + bh * 0.4f, fr0.bottom, p)
            c.restore()
        }
        val parts = i("parts")
        if (parts > 1) {
            fill(p, 0xDD202024.toInt())
            for (k in 1 until parts) { val x = r.left + r.width() * k / parts; c.drawRect(x - bh * 0.06f, r.top + bh * 0.1f, x + bh * 0.06f, r.bottom - bh * 0.1f, p) }
        }
        text(c, p, m.text.ifEmpty { " " }, r.left - bh * 1.1f, r.centerY(), bh * 1.1f, mix(cc, -1, 0.5f), DC_BLACK)
        true
    }
    decal(
        EffectType.TARGET_LOCK, "Target lock", "A targeting reticle closing in and locking onto the element.",
        listOf(size("Reticle size", 0.5f), speed("Locks / loop", 0, 4, 1), ang("turn", "Closing turn", 90f), n("marks", "Ticks", 0, 12, 4, TrackHint.PLAIN), ch("ring", "Ring", 0, "Dashed", "Solid", "None"), lineW(), lineSoft()), "Target",
        listOf(col("color", "Reticle", 0xFFFF2B2B)), text = "LOCKED",
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.45f); val r0 = rad * (0.5f + p("size") * 0.6f); val cc = col("color")
        val q = if (sp == 0) 1f else fr(sp * t); val cl0 = sm(0f, 0.5f, q); val r = r0 * (1.6f - 0.6f * cl0)
        val lw = u * 0.006f
        dcTurned(c, p("turn") * cl0, ce.x, ce.y) {
            stroke(p, cc, lw)
            for (sx in DC_SIDES) for (sy in DC_SIDES) {
                val bx = ce.x + sx * r * 0.7f; val by = ce.y + sy * r * 0.7f
                c.drawLine(bx, by, bx - sx * r * 0.25f, by, p); c.drawLine(bx, by, bx, by - sy * r * 0.25f, p)
            }
        }
        val ring = i("ring")
        if (ring != 2) {
            stroke(p, fade(cc, 0.7f), lw * 0.8f); if (ring == 0) p.pathEffect = DashPathEffect(floatArrayOf(lw * 3f, lw * 2f), 0f)
            c.drawCircle(ce.x, ce.y, r * 0.5f, p); p.pathEffect = null
        }
        stroke(p, cc, lw)
        val marks = i("marks")
        for (j in 0 until marks) { val a = TAU * j / marks.toFloat(); c.drawLine(ce.x + cos(a) * r * 0.42f, ce.y + sin(a) * r * 0.42f, ce.x + cos(a) * r * 0.6f, ce.y + sin(a) * r * 0.6f, p) }
        fill(p, cc); c.drawCircle(ce.x, ce.y, lw * 1.5f, p)
        if (cl0 >= 1f && (sp == 0 || fr(q * 8f) < 0.5f)) text(c, p, m.text.ifEmpty { " " }, ce.x, ce.y + r * 0.85f, r * 0.14f, cc, DC_BLACK, mono = true)
        true
    }
    decal(
        EffectType.COIN_POP, "Coin pop", "Spinning gold coins popping up out of the element.",
        listOf(n("count", "Coins", 1, 10, 4, TrackHint.PLAIN), size("Coin size", 0.4f), speed("Pops / loop", 1, 4, 1), seed(), scl("height", "Jump height"), scl("spread", "Spread"), lineW(), lineSoft()),
        "Where they pop from", listOf(col("color", "Coins", 0xFFFFC21A)),
    ) { c, p ->
        val an = anchorAt(0.5f, 0.2f); val r = u * (0.015f + p("size") * 0.03f); val cc = col("color"); val ncn = i("count")
        for (k in 0 until ncn) {
            val q = fr(sp * t + k / ncn.toFloat())
            val x = an.x + (hash(k, 1) - 0.5f) * rad * 1.2f * q * p("spread"); val y = an.y - 4f * q * (1f - q) * rad * 0.7f * p("height") + q * rad * 0.2f
            val a = 1f - sm(0.8f, 1f, q); val spin = max(0.15f, abs(cos(TAU * (3 * q + hash(k, 2)))))
            fill(p, fade(dcInk(cc, 0.3f), a)); c.drawOval(x - r * spin, y - r, x + r * spin, y + r, p)
            fill(p, fade(cc, a)); c.drawOval(x - r * spin * 0.85f, y - r * 0.9f, x + r * spin * 0.85f, y + r * 0.9f, p)
            stroke(p, fade(dcInk(cc, 0.25f), a), r * 0.15f); c.drawLine(x, y - r * 0.45f, x, y + r * 0.45f, p)
        }
        true
    }
    decal(
        EffectType.MOUSE_CLICK, "Mouse click", "A mouse pointer gliding over and clicking the element, with ripples.",
        listOf(size("Pointer size", 0.4f), speed("Clicks / loop", 1, 4, 1), ang("from", "Comes from", 0f), n("ripples", "Ripples", 0, 4, 2, TrackHint.PLAIN), lineW(), lineSoft()), "Click spot",
        listOf(col("color", "Ripple", 0xFF2E7DFF)),
    ) { c, p ->
        val tg = anchorAt(0.5f, 0.5f); val s = u * (0.03f + p("size") * 0.05f); val q = fr(sp * t)
        // where it starts, turned around the spot by "Comes from"
        val from = Math.toRadians(p("from").toDouble()).toFloat()
        val ox = if (p("from") == 0f) rad * 0.9f else rad * (0.9f * cos(from) - 0.8f * sin(from))
        val oy = if (p("from") == 0f) rad * 0.8f else rad * (0.9f * sin(from) + 0.8f * cos(from))
        val mv = sm(0f, 0.4f, q); val x = lerp(tg.x + ox, tg.x, mv); val y = lerp(tg.y + oy, tg.y, mv)
        val a = sm(0f, 0.08f, q) * (1f - sm(0.85f, 1f, q))
        if (q in 0.45f..0.9f) {
            val k = (q - 0.45f) / 0.45f
            for (j in 0 until i("ripples")) { val kk = cl(k - j * 0.25f); if (kk > 0f) { stroke(p, fade(col("color"), (1f - kk) * a), s * 0.12f); c.drawCircle(tg.x, tg.y, s * (0.3f + 1.6f * kk), p) } }
        }
        val press = if (q in 0.4f..0.5f) 0.85f else 1f
        dcScaled(c, press, press, x, y) {
            val path = Path(); path.moveTo(x, y); path.lineTo(x, y + s * 1.6f); path.lineTo(x + s * 0.4f, y + s * 1.25f); path.lineTo(x + s * 0.7f, y + s * 1.9f)
            path.lineTo(x + s * 0.95f, y + s * 1.78f); path.lineTo(x + s * 0.65f, y + s * 1.15f); path.lineTo(x + s * 1.15f, y + s * 1.15f); path.close()
            fill(p, fade(-1, a)); c.drawPath(path, p)
            stroke(p, fade(DC_BLACK, a), s * 0.1f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.NOTIF_BADGE, "Notification badge", "A red notification bubble with a number on the corner, popping.",
        listOf(size("Badge size", 0.4f), n("count", "Number", 1, 99, 3, TrackHint.PLAIN), speed("Pops", 0, 4, 1), f("round", "Rounding", 0f, 1f, 1f, TrackHint.SOFTNESS), lineW(), lineSoft()), "Corner",
        listOf(col("color", "Badge", 0xFFFF3B30), col("ink", "Number", 0xFFFFFFFF)),
    ) { c, p ->
        val an = anchorAt(0.92f, 0.08f); val r = rad * (0.07f + p("size") * 0.14f); val q = fr(sp * t)
        val sc = if (sp == 0) 1f else dcPop(q, 0.15f) * (1f + 0.08f * dcBump(q, 0.5f, 0.65f))
        val num = i("count").toString(); val w = if (num.length > 1) r * 0.35f * (num.length - 1) else 0f
        dcScaled(c, sc, sc, an.x, an.y) {
            stroke(p, -1, r * 0.25f); c.drawRoundRect(an.x - r - w, an.y - r, an.x + r + w, an.y + r, r * p("round"), r * p("round"), p)
            fill(p, col("color")); c.drawRoundRect(an.x - r - w, an.y - r, an.x + r + w, an.y + r, r * p("round"), r * p("round"), p)
            text(c, p, num, an.x, an.y, r * 1.2f, col("ink"))
        }
        true
    }
    decal(
        EffectType.LOW_BATTERY, "Low battery", "A battery icon draining to red and blinking, then recharging.",
        listOf(size("Battery size", 0.4f), f("level", "Level (when still)", 0f, 1f, 0.15f, TrackHint.WIDTH), speed("Drains", 0, 4, 1), n("cells", "Cells", 0, 8, 0, TrackHint.PLAIN), lineW(), lineSoft()),
        "Beside the head", listOf(col("ink", "Outline", 0xFF1A1A1A)),
    ) { c, p ->
        val an = anchorAt(0.88f, 0f); val s = rad * (0.12f + p("size") * 0.25f); val q = fr(sp * t)
        val lv = if (sp == 0) p("level") else if (q < 0.85f) lerp(1f, 0.05f, sm(0f, 0.8f, q)) else lerp(0.05f, 1f, (q - 0.85f) / 0.15f)
        val cc = if (lv > 0.5f) 0xFF3DDC5A.toInt() else if (lv > 0.2f) 0xFFFFC400.toInt() else 0xFFFF3B30.toInt()
        val blink = lv <= 0.2f && fr(t * 12f) < 0.5f
        val r = RectF(an.x - s * 0.6f, an.y - s * 0.3f, an.x + s * 0.5f, an.y + s * 0.3f)
        fill(p, 0xDDFFFFFF.toInt()); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        fill(p, fade(cc, if (blink) 0.35f else 1f))
        c.drawRect(r.left + s * 0.08f, r.top + s * 0.08f, r.left + s * 0.08f + (r.width() - s * 0.16f) * cl(lv), r.bottom - s * 0.08f, p)
        val cells = i("cells")
        if (cells > 1) {
            fill(p, 0xFFFFFFFF.toInt())
            val x0 = r.left + s * 0.08f; val bw = r.width() - s * 0.16f
            for (k in 1 until cells) c.drawRect(x0 + bw * k / cells - s * 0.025f, r.top + s * 0.06f, x0 + bw * k / cells + s * 0.025f, r.bottom - s * 0.06f, p)
        }
        stroke(p, col("ink"), s * 0.06f); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        fill(p, col("ink")); c.drawRoundRect(r.right + s * 0.02f, an.y - s * 0.12f, r.right + s * 0.12f, an.y + s * 0.12f, s * 0.03f, s * 0.03f, p)
        true
    }
    decal(
        EffectType.QUEST_MARKER, "Quest marker", "A glowing yellow \"!\" floating over the head, like a quest giver.",
        listOf(size("Marker size", 0.4f), b("spin", "Turns", false), speed("Bobs", 0, 4, 1), scl("glow", "Glow size", 2.5f, 0f)), "Head top",
        listOf(col("color", "Marker", 0xFFFFD21A)), text = "!",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = rad * (0.15f + p("size") * 0.3f); val cc = col("color")
        val y = hd.y - s * 0.9f + dcWob(s * 0.1f)
        val gr = s * 0.8f * p("glow")
        if (gr > 0f) {
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(hd.x, y, gr, intArrayOf(fade(cc, 0.5f), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
            c.drawCircle(hd.x, y, gr, p); p.shader = null
        }
        val sx = if (i("spin") == 1 && sp != 0) max(0.08f, abs(cos(TAU * sp * t))) else 1f
        dcScaled(c, sx, 1f, hd.x, y) { text(c, p, m.text.ifEmpty { "!" }, hd.x, y, s * 1.1f, cc, 0xFF5A3A00.toInt()) }
        true
    }
    decal(
        EffectType.DAMAGE_NUMBERS, "Damage numbers", "Red damage numbers flying off the element, with the odd CRIT!",
        listOf(n("count", "Numbers", 1, 8, 3, TrackHint.PLAIN), size("Text size", 0.4f), speed("Hits / loop", 1, 4, 1), seed(), scl("spread", "Spread"), scl("height", "Jump height"), f("crits", "Crit chance", 0f, 1f, 0.25f, TrackHint.PLAIN)), "Hit spot",
        listOf(col("color", "Damage", 0xFFFF3B30), col("crit", "Crit", 0xFFFFD21A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.35f); val ts = rad * (0.1f + p("size") * 0.18f); val nd = i("count")
        for (k in 0 until nd) {
            val q = fr(sp * t + k / nd.toFloat()); val dir = (hash(k, 1) - 0.5f) * 2f
            val x = ce.x + dir * rad * 0.6f * q * p("spread"); val y = ce.y - 4f * q * (1f - q) * rad * 0.5f * p("height") + q * rad * 0.2f
            val num = 10 + (hash(k, 2) * 990f).toInt(); val crit = hash(k, 3) < p("crits")
            val a = 1f - sm(0.7f, 1f, q); val sc = dcPop(q, 0.1f) * (if (crit) 1.35f else 1f)
            text(c, p, if (crit) "CRIT! $num" else "-$num", x, y, ts * sc, fade(if (crit) col("crit") else col("color"), a), fade(DC_BLACK, a))
        }
        true
    }
}

// ---- doodles & marks -----------------------------------------------------------------------------

private fun GenReg.doodleDecals() {
    decal(
        EffectType.SCRIBBLE_CIRCLE, "Scribble circle", "A hand-drawn circle scribbled around the element.",
        listOf(size("Circle size", 0.3f), f("width", "Line width", 0f, 1f, 0.4f, TrackHint.WIDTH), b("boil", "Hand-drawn wiggle", true), speed("Draws / loop", 0, 4, 1), seed(), f("loops", "Times round", 0.8f, 5f, 1.3f, TrackHint.PLAIN, "%.1f"), scl("wobble", "Wobble", 4f, 0f), ang("tilt", "Tilt", 0f)),
        "Center", listOf(col("color", "Ink", 0xFFFF3B30)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val rx = bounds.width() * (0.5f + p("size") * 0.3f); val ry = bounds.height() * (0.5f + p("size") * 0.3f)
        val bl = if (i("boil") == 1) step(8) else 0
        val q = if (sp == 0) 1f else cl(fr(sp * t) / 0.4f)
        val loops = p("loops"); val np = if (loops == 1.3f) 22 else max(8, (17f * loops).toInt()); val wk = p("wobble"); val xs = FloatArray(np); val ys = FloatArray(np)
        for (k in 0 until np) {
            val a = -PIF * 0.6f + TAU * loops * k / (np - 1)
            val wob = 1f + (0.08f * (hash(k, bl, 1) - 0.5f) * 2f) * wk + 0.07f * k / np
            xs[k] = ce.x + cos(a) * rx * wob; ys[k] = ce.y + sin(a) * ry * wob
        }
        val path = Path(); dcSmooth(path, xs, ys, np)
        stroke(p, col("color"), u * 0.004f * (1f + 3f * p("width")))
        dcTurned(c, p("tilt"), ce.x, ce.y) { dcPartial(c, p, path, q) }
        true
    }
    decal(
        EffectType.DOODLE_ARROW, "Doodle arrow", "A wiggly hand-drawn arrow pointing at the element.",
        listOf(ang("angle", "Comes from", -40f), size("Length", 0.4f), b("boil", "Hand-drawn wiggle", true), speed("Pokes", 0, 8, 2), seed(), scl("waves", "Waves", 4f, 0f), scl("swing", "Wave size", 4f, 0f), b("double", "Heads at both ends", false), lineW(), lineSoft()),
        "Pointed at", listOf(col("color", "Ink", 0xFF1A1A1A)),
    ) { c, p ->
        val tg = anchorAt(0.5f, 0.5f); val an = Math.toRadians(p("angle").toDouble()).toFloat(); val dx = cos(an); val dy = sin(an)
        val poke = dcWob(rad * 0.05f); val bl = if (i("boil") == 1) step(8) else 0
        val e0 = rad * 0.8f + poke; val e1 = e0 + rad * (0.3f + p("size") * 0.6f)
        val np = if (p("waves") > 1f) 8 * Math.round(p("waves")) + 1 else 9; val xs = FloatArray(np); val ys = FloatArray(np)
        for (k in 0 until np) {
            val d = lerp(e1, e0, k / (np - 1f)); val off = rad * 0.05f * p("swing") * sin(PIF * 2f * k / (np - 1f) * p("waves")) + rad * 0.015f * (hash(k, bl, 1) - 0.5f)
            xs[k] = tg.x + dx * d - dy * off; ys[k] = tg.y + dy * d + dx * off
        }
        val path = Path(); dcSmooth(path, xs, ys, np)
        stroke(p, col("color"), u * 0.008f); c.drawPath(path, p)
        val hl = rad * 0.12f; val hx = xs[np - 1]; val hy = ys[np - 1]
        for (d in DC_SIDES) c.drawLine(hx, hy, hx + cos(an + d * 0.5f) * hl, hy + sin(an + d * 0.5f) * hl, p)
        if (i("double") == 1) for (d in DC_SIDES) c.drawLine(xs[0], ys[0], xs[0] - cos(an + d * 0.5f) * hl, ys[0] - sin(an + d * 0.5f) * hl, p)
        true
    }
    decal(
        EffectType.UNDERLINE_SWOOSH, "Underline swoosh", "Two quick swoosh lines drawn under the element.",
        listOf(size("Length", 0.5f), speed("Draws / loop", 0, 4, 1), n("lines", "Lines", 1, 4, 2, TrackHint.PLAIN), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Under the element", listOf(col("color", "Ink", 0xFFFF3B30)),
    ) { c, p ->
        val an = anchorAt(0.5f, 1f); val wd = bounds.width() * (0.3f + p("size") * 0.4f); val q = if (sp == 0) 1f else fr(sp * t)
        stroke(p, col("color"), u * 0.01f)
        val path = Path(); path.moveTo(an.x - wd, an.y + u * 0.01f)
        path.cubicTo(an.x - wd * 0.3f, an.y + u * 0.03f, an.x + wd * 0.4f, an.y - u * 0.005f, an.x + wd, an.y - u * 0.02f)
        val tilt = p("tilt"); val nl = i("lines")
        if (tilt != 0f) { c.save(); c.rotate(tilt, an.x, an.y) }
        dcPartial(c, p, path, if (sp == 0) 1f else cl(q / 0.25f))
        path.reset(); path.moveTo(an.x - wd * 0.6f, an.y + u * 0.04f)
        path.cubicTo(an.x - wd * 0.1f, an.y + u * 0.055f, an.x + wd * 0.3f, an.y + u * 0.03f, an.x + wd * 0.7f, an.y + u * 0.02f)
        if (nl >= 2) { stroke(p, col("color"), u * 0.007f); dcPartial(c, p, path, if (sp == 0) 1f else cl((q - 0.2f) / 0.2f)) }
        for (k in 2 until nl) {
            val w2 = wd * (0.55f - 0.15f * (k - 2)); val y = an.y + u * (0.04f + 0.025f * (k - 1))
            path.reset(); path.moveTo(an.x - w2, y + u * 0.012f); path.quadTo(an.x, y + u * 0.015f, an.x + w2, y - u * 0.008f)
            dcPartial(c, p, path, if (sp == 0) 1f else cl((q - 0.2f * k) / 0.2f))
        }
        if (tilt != 0f) c.restore()
        true
    }
    decal(
        EffectType.CHALK_STARS, "Doodle stars", "Hand-drawn stars and sparkle marks scribbled around the element.",
        listOf(n("count", "Marks", 3, 16, 8, TrackHint.PLAIN), size("Size", 0.4f), b("boil", "Hand-drawn wiggle", true), seed(), ch("marks", "Marks", 0, "Mixed", "Stars", "Sparkles", "Rings", "Hearts"), scl("dist", "Distance", 1.8f, 0.4f), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ink", 0xFFFFFFFF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val s0 = u * (0.02f + p("size") * 0.04f); val bl = if (i("boil") == 1) step(8) else 0
        val path = Path()
        for (k in 0 until i("count")) {
            val a = TAU * hash(k, 1); val rr = (0.55f + 0.2f * hash(k, 2)) * p("dist")
            val x = ce.x + cos(a) * bounds.width() * rr + (hash(k, bl, 4) - 0.5f) * u * 0.004f
            val y = ce.y + sin(a) * bounds.height() * rr + (hash(k, bl, 5) - 0.5f) * u * 0.004f
            val s = s0 * (0.6f + 0.6f * hash(k, 3))
            stroke(p, col("color"), u * 0.004f)
            dcTurned(c, (hash(k, bl, 6) - 0.5f) * 14f, x, y) {
                val kind = i("marks")
                when (if (kind == 0) k % 3 else kind - 1) {
                    0 -> { star(path, x, y, s, 5, 0.45f); c.drawPath(path, p) }
                    1 -> { c.drawLine(x - s, y, x + s, y, p); c.drawLine(x, y - s, x, y + s, p); c.drawLine(x - s * 0.5f, y - s * 0.5f, x + s * 0.5f, y + s * 0.5f, p); c.drawLine(x - s * 0.5f, y + s * 0.5f, x + s * 0.5f, y - s * 0.5f, p) }
                    2 -> c.drawCircle(x, y, s * 0.35f, p)
                    else -> { heart(path, x, y, s * 0.8f); c.drawPath(path, p) }
                }
            }
        }
        true
    }
    decal(
        EffectType.DOODLE_CROWN, "Doodle crown", "A scribbled hand-drawn crown on the head.",
        listOf(size("Crown size", 0.4f), b("boil", "Hand-drawn wiggle", true), ang("tilt", "Tilt", -8f), seed(), n("points", "Points", 2, 7, 3, TrackHint.PLAIN), f("tint", "Fill", 0f, 1f, 0.3f, TrackHint.SOFTNESS), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Ink", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.02f); val s = rad * (0.25f + p("size") * 0.4f); val bl = if (i("boil") == 1) step(8) else 0; val cc = col("color")
        val pts = i("points")
        var vx = floatArrayOf(-1f, -1.1f, -0.5f, 0f, 0.5f, 1.1f, 1f); var vy = floatArrayOf(0f, -0.8f, -0.35f, -0.95f, -0.35f, -0.8f, 0f)
        if (pts != 3) {
            // the two corners of the band, then points and the dips between them
            val nv = pts * 2 + 1
            vx = FloatArray(nv); vy = FloatArray(nv)
            vx[0] = -1f; vx[nv - 1] = 1f
            for (j in 0 until pts * 2 - 1) {
                val q = j / (pts * 2f - 2f)
                vx[j + 1] = -1.1f + 2.2f * q
                vy[j + 1] = if (j % 2 == 1) -0.35f else -0.8f - 0.15f * (1f - abs(q - 0.5f) * 2f)
            }
        }
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val path = Path()
            for (k in vx.indices) {
                val x = hd.x + vx[k] * s + (hash(k, bl, 1) - 0.5f) * s * 0.08f; val y = hd.y + vy[k] * s + (hash(k, bl, 2) - 0.5f) * s * 0.08f
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            fill(p, fade(cc, p("tint"))); c.drawPath(path, p)
            stroke(p, cc, s * 0.07f); c.drawPath(path, p)
            for (k in 1 until vx.size - 1 step 2) c.drawCircle(hd.x + vx[k] * s, hd.y + vy[k] * s - s * 0.1f, s * 0.06f, p)
        }
        true
    }
    decal(
        EffectType.EMPHASIS_LINES, "Emphasis lines", "Short comic lines radiating around the element: ta-da!",
        listOf(n("count", "Lines", 6, 24, 12, TrackHint.PLAIN), size("Distance", 0.3f), b("top", "Only on top", false), speed("Pulses", 0, 8, 2), ang("turn", "Turn", 0f), scl("len", "Length", 3f, 0.3f), b("short", "Every other one short", false), lineW(), lineSoft()), "Center",
        listOf(col("color", "Lines", 0xFF1A1A1A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val nl = i("count"); val onlyTop = i("top") == 1
        val rx = bounds.width() * (0.5f + p("size") * 0.3f); val ry = bounds.height() * (0.5f + p("size") * 0.3f)
        val ph = if (sp == 0) 0.5f else pulse()
        stroke(p, col("color"), u * 0.008f)
        for (k in 0 until nl) {
            var a = if (onlyTop) PIF + PIF * (k + 0.5f) / nl else TAU * k / nl
            if (p("turn") != 0f) a += Math.toRadians(p("turn").toDouble()).toFloat()
            val long = p("len") * (if (i("short") == 1 && k % 2 == 1) 0.5f else 1f)
            val k1 = 1f + 0.1f * ph; val k2 = k1 + (0.15f + 0.1f * ph) * long
            c.drawLine(ce.x + cos(a) * rx * k1, ce.y + sin(a) * ry * k1, ce.x + cos(a) * rx * k2, ce.y + sin(a) * ry * k2, p)
        }
        true
    }
    decal(
        EffectType.BANDAID, "Band-aid", "A band-aid stuck on the element (or two, crossed).",
        listOf(size("Size", 0.4f), ang("tilt", "Tilt", -30f), b("cross", "Two crossed", false), scl("width", "Width", 2f, 0.5f), lineW(), lineSoft()), "Where it sticks",
        listOf(col("color", "Band-aid", 0xFFF2C49B)),
    ) { c, p ->
        val an = anchorAt(0.68f, 0.3f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        val angles = if (i("cross") == 1) floatArrayOf(p("tilt"), p("tilt") + 90f) else floatArrayOf(p("tilt"))
        for (deg in angles) dcTurned(c, deg, an.x, an.y) {
            if (p("width") != 1f) c.scale(1f, p("width"), an.x, an.y)
            fill(p, cc); c.drawRoundRect(an.x - s, an.y - s * 0.3f, an.x + s, an.y + s * 0.3f, s * 0.3f, s * 0.3f, p)
            stroke(p, dcInk(cc, 0.2f), s * 0.03f); c.drawRoundRect(an.x - s, an.y - s * 0.3f, an.x + s, an.y + s * 0.3f, s * 0.3f, s * 0.3f, p)
            fill(p, mix(cc, -1, 0.35f)); c.drawRect(an.x - s * 0.32f, an.y - s * 0.24f, an.x + s * 0.32f, an.y + s * 0.24f, p)
            fill(p, fade(dcInk(cc, 0.3f), 0.5f))
            for (side in DC_SIDES) for (j in 0..1) for (l in -1..1) c.drawCircle(an.x + side * s * (0.5f + j * 0.18f), an.y + l * s * 0.12f, s * 0.025f, p)
        }
        true
    }
    decal(
        EffectType.WASHI_TAPE, "Washi tape", "Strips of patterned tape holding the element's top corners.",
        listOf(size("Tape size", 0.4f), b("all", "All four corners", false), ch("pattern", "Pattern", 0, "Stripes", "Dots", "Checks", "Plain"), lineW(), lineSoft()), null,
        listOf(col("color", "Tape", 0xFF9AD7E8), col("b", "Pattern", 0xFFFFFFFF)),
    ) { c, p ->
        val ln = bounds.width() * (0.15f + p("size") * 0.2f); val hh = ln * 0.32f
        val corners = ArrayList<FloatArray>()
        corners += floatArrayOf(bounds.left, bounds.top, -40f); corners += floatArrayOf(bounds.right, bounds.top, 40f)
        if (i("all") == 1) { corners += floatArrayOf(bounds.left, bounds.bottom, 40f); corners += floatArrayOf(bounds.right, bounds.bottom, -40f) }
        for (cr in corners) dcTurned(c, cr[2], cr[0], cr[1]) {
            val r = RectF(cr[0] - ln / 2f, cr[1] - hh / 2f, cr[0] + ln / 2f, cr[1] + hh / 2f)
            fill(p, fade(col("color"), 0.8f)); c.drawRect(r, p)
            c.save(); c.clipRect(r)
            when (i("pattern")) {
                0 -> {
                    stroke(p, fade(col("b"), 0.55f), hh * 0.12f)
                    var x = r.left - hh; while (x < r.right + hh) { c.drawLine(x, r.bottom, x + hh, r.top, p); x += hh * 0.45f }
                }
                1 -> {
                    fill(p, fade(col("b"), 0.7f))
                    var x = r.left + hh * 0.2f; var k = 0
                    while (x < r.right + hh * 0.2f) { c.drawCircle(x, r.top + hh * (if (k % 2 == 0) 0.3f else 0.7f), hh * 0.13f, p); x += hh * 0.35f; k++ }
                }
                2 -> {
                    fill(p, fade(col("b"), 0.55f))
                    var x = r.left; var k = 0
                    while (x < r.right) { val y = r.top + (k % 2) * hh / 2f; c.drawRect(x, y, x + hh / 2f, y + hh / 2f, p); x += hh / 2f; k++ }
                }
            }
            c.restore()
        }
        true
    }
    decal(
        EffectType.PAPER_CLIP, "Paper clip", "A metal paper clip clipped on the element's edge.",
        listOf(size("Clip size", 0.4f), ang("tilt", "Tilt", 10f), n("count", "Clips", 1, 6, 1, TrackHint.PLAIN), scl("length", "Clip length", 2.5f, 0.5f), f("gap", "Space between clips", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> k("count") > 1.5f }), lineW(), lineSoft()), "Where it clips",
        listOf(col("color", "Metal", 0xFFB8BEC8), col("color2", "Every other clip (see-through = same)", 0x00E53935)),
    ) { c, p ->
        val an = anchorAt(0.3f, 0f); val s = rad * (0.15f + p("size") * 0.3f); val c2 = col("color2"); val ln = p("length")
        val a = s * 0.12f; val bw = s * 0.2f; val y = an.y
        for (k in 0 until i("count")) { val x = an.x + k * s * 0.55f * p("gap"); val cc = if (k % 2 == 1 && A(c2) > 0) c2 else col("color"); dcTurned(c, p("tilt"), x, y) {
            val path = Path()
            path.moveTo(x - a, y + s * 0.25f * ln); path.lineTo(x - a, y - s * 0.5f)
            path.arcTo(RectF(x - a, y - s * 0.5f - a, x + a, y - s * 0.5f + a), 180f, 180f, false)
            path.lineTo(x + a, y + s * 0.7f * ln)
            val r2 = (a + bw) / 2f; val cx2 = x + a - r2
            path.arcTo(RectF(cx2 - r2, y + s * 0.7f * ln - r2, cx2 + r2, y + s * 0.7f * ln + r2), 0f, 180f, false)
            path.lineTo(x - bw, y - s * 0.65f)
            path.arcTo(RectF(x - bw, y - s * 0.65f - bw, x + bw, y - s * 0.65f + bw), 180f, 180f, false)
            path.lineTo(x + bw, y + s * 0.45f * ln)
            stroke(p, dcInk(cc, 0.35f), s * 0.07f); c.drawPath(path, p)
            stroke(p, cc, s * 0.045f); c.drawPath(path, p)
        } }
        true
    }
    decal(
        EffectType.PUSH_PIN, "Push pin", "A shiny push pin pinning the element up, wiggling a little.",
        listOf(size("Pin size", 0.4f), speed("Wiggles", 0, 4, 0), ang("tilt", "Tilt", 0f), lineW(), lineSoft()), "Where it pins",
        listOf(col("color", "Pin", 0xFFE53935)),
    ) { c, p ->
        val an = anchorAt(0.5f, 0.04f); val s = rad * (0.06f + p("size") * 0.14f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(6f), an.x, an.y) {
            fill(p, 0x40000000); c.drawOval(an.x - s * 0.2f, an.y + s * 0.1f, an.x + s * 0.9f, an.y + s * 0.55f, p)
            stroke(p, 0xFF9AA0AA.toInt(), s * 0.12f); c.drawLine(an.x, an.y, an.x + s * 0.15f, an.y - s * 0.35f, p)
            fill(p, dcInk(cc, 0.2f)); c.drawOval(an.x - s * 0.45f, an.y - s * 0.55f, an.x + s * 0.65f, an.y - s * 0.25f, p)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(an.x - s * 0.1f, an.y - s * 0.95f, s * 0.8f, intArrayOf(mix(cc, -1, 0.5f), cc, dcInk(cc, 0.3f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(an.x + s * 0.1f, an.y - s * 0.75f, s * 0.42f, p); p.shader = null
        }
        true
    }
    decal(
        EffectType.KISS_MARK, "Kiss mark", "A lipstick kiss print popping onto the element. Mwah!",
        listOf(size("Size", 0.4f), ang("tilt", "Tilt", -15f), speed("Kisses / loop", 0, 4, 1), n("count", "Prints", 1, 6, 1, TrackHint.PLAIN), seed0(), lineW(), lineSoft()), "Where it lands",
        listOf(col("color", "Lipstick", 0xFFE0115F)),
    ) { c, p ->
        val an = anchorAt(0.7f, 0.55f); val s = rad * (0.1f + p("size") * 0.2f); val cc = col("color")
        val np = i("count").coerceAtLeast(1)
        for (j in 0 until np) {
        // further prints land around the first one, one after another
        val x = if (j == 0) an.x else an.x + (hash(j, 1) - 0.5f) * rad * 1.2f
        val y = if (j == 0) an.y else an.y + (hash(j, 2) - 0.5f) * rad * 0.9f
        val q = if (sp == 0) 0.5f else fr(sp * t - j / (np * 2f)); val sc = if (sp == 0) 1f else dcPop(q, 0.15f); val a = if (sp == 0) 1f else 1f - sm(0.85f, 1f, q)
        if (sc <= 0.01f) continue
        dcTurned(c, if (j == 0) p("tilt") else p("tilt") + (hash(j, 3) - 0.5f) * 60f, x, y) {
            dcScaled(c, sc, sc, x, y) {
                val up = Path(); up.moveTo(x - s, y)
                up.cubicTo(x - s * 0.6f, y - s * 0.55f, x - s * 0.25f, y - s * 0.6f, x, y - s * 0.3f)
                up.cubicTo(x + s * 0.25f, y - s * 0.6f, x + s * 0.6f, y - s * 0.55f, x + s, y)
                up.quadTo(x, y - s * 0.05f, x - s, y); up.close()
                val lo = Path(); lo.moveTo(x - s, y + s * 0.06f); lo.quadTo(x, y + s * 0.12f, x + s, y + s * 0.06f)
                lo.cubicTo(x + s * 0.6f, y + s * 0.75f, x - s * 0.6f, y + s * 0.75f, x - s, y + s * 0.06f); lo.close()
                fill(p, fade(cc, 0.9f * a)); c.drawPath(up, p); c.drawPath(lo, p)
                stroke(p, fade(mix(cc, -1, 0.3f), 0.6f * a), s * 0.03f)
                for (k in -3..3) {
                    val xx = x + k * s * 0.22f
                    c.drawLine(xx, y - s * 0.12f, xx + k * s * 0.02f, y - s * 0.32f * (1f - abs(k) / 5f), p)
                    c.drawLine(xx, y + s * 0.18f, xx + k * s * 0.02f, y + s * 0.45f * (1f - abs(k) / 5f), p)
                }
            }
        }
        }
        true
    }
}
