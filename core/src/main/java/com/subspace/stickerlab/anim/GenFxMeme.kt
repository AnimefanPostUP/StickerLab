package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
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
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The layer drawn through a color matrix ([v] = 20 values, null = as is). */
private fun Gx.layerCm(c: Canvas, p: Paint, v: FloatArray?) {
    p.reset(); p.isFilterBitmap = true
    if (v != null) p.colorFilter = ColorMatrixColorFilter(ColorMatrix(v))
    ctx.layer.draw(c, 0f, 0f, p)
}

private fun grayCm(r: Float, g: Float, b: Float, k: Float = 1f, off: Float = 0f) = floatArrayOf(
    0.299f * r * k, 0.587f * r * k, 0.114f * r * k, 0f, off * r,
    0.299f * g * k, 0.587f * g * k, 0.114f * g * k, 0f, off * g,
    0.299f * b * k, 0.587f * b * k, 0.114f * b * k, 0f, off * b,
    0f, 0f, 0f, 1f, 0f,
)

/** A jagged lightning line from ([x0], [y0]) to ([x1], [y1]) in [segs] steps, shaken by [j]. */
private fun Gx.bolt(path: Path, x0: Float, y0: Float, x1: Float, y1: Float, segs: Int, j: Float, s: Int) {
    path.reset(); path.moveTo(x0, y0)
    for (k in 1 until segs) {
        val q = k / segs.toFloat()
        path.lineTo(lerp(x0, x1, q) + (hash(k, s, 1) - 0.5f) * j, lerp(y0, y1, q) + (hash(k, s, 2) - 0.5f) * j)
    }
    path.lineTo(x1, y1)
}

/** Reaction effects of the fourth set: cartoon extras around the head (the anchor). */
fun GenReg.reactionFx() {
    val R = EffectGroup.REACTION
    fx(
        EffectType.ANGEL_HALO, "Angel halo", R, "A glowing golden halo bobbing above the head.",
        listOf(size("Halo size", 0.5f), speed("Bobs", 0, 4, 1), ang("tilt", "Tilt", 0f), f("flat", "Ring height", 0.08f, 0.6f, 0.16f, TrackHint.HEIGHT), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0f); val s = rad * (0.3f + p("size") * 0.5f)
            val y = hd.y - s * 0.35f + (if (sp == 0) 0f else s * 0.08f * osc(sp))
            val cc = col("color"); val fl = p("flat"); val tilted = c.save(); c.rotate(p("tilt"), hd.x, y)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(hd.x, y, s * 0.9f, intArrayOf(withA(cc, 110), withA(cc, 0)), null, Shader.TileMode.CLAMP)
            c.drawOval(hd.x - s, y - s * 0.4f, hd.x + s, y + s * 0.4f, p); p.shader = null
            stroke(p, cc, s * 0.09f); c.drawOval(hd.x - s * 0.6f, y - s * fl, hd.x + s * 0.6f, y + s * fl, p)
            stroke(p, withA(-1, 200), s * 0.025f); c.drawOval(hd.x - s * 0.6f, y - s * fl, hd.x + s * 0.6f, y + s * fl, p)
            c.restoreToCount(tilted)
            true
        },
        colors = listOf(col("color", "Halo", 0xFFFFD54A)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.DEVIL_HORNS, "Devil horns", R, "Little red horns on the head, with a wiggle.",
        listOf(size("Horn size", 0.4f), speed("Wiggles", 0, 8, 2), times("gap", "Spacing", 2f), times("tall", "Horn height", 2f), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.02f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
            for (side in listOf(-1f, 1f)) {
                val bx = hd.x + side * s * 1.1f * p("gap")
                c.save(); c.rotate(side * (12f + (if (sp == 0) 0f else 6f * osc(sp))), bx, hd.y)
                val path = Path(); path.moveTo(bx - s * 0.45f, hd.y + s * 0.2f)
                path.quadTo(bx - s * 0.3f, hd.y - s * 0.9f * p("tall"), bx + side * s * 0.4f, hd.y - s * 1.3f * p("tall"))
                path.quadTo(bx + s * 0.1f, hd.y - s * 0.5f * p("tall"), bx + s * 0.45f, hd.y + s * 0.2f); path.close()
                fill(p, cc); c.drawPath(path, p)
                stroke(p, mix(cc, 0xFF000000.toInt(), 0.5f), s * 0.07f); c.drawPath(path, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Horns", 0xFFE0242B)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.CROWN, "Crown", R, "A golden crown sitting on top, glinting.",
        listOf(size("Crown size", 0.4f), speed("Glints", 0, 4, 1), ang("tilt", "Tilt", 0f), b("jewels", "Jewels", true), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.02f); val s = rad * (0.25f + p("size") * 0.4f); val cc = col("color")
            val path = Path(); val b = hd.y; val l = hd.x - s; val r = hd.x + s
            path.moveTo(l, b); path.lineTo(l - s * 0.1f, b - s * 0.75f); path.lineTo(l + s * 0.5f, b - s * 0.35f); path.lineTo(hd.x, b - s * 0.95f)
            path.lineTo(r - s * 0.5f, b - s * 0.35f); path.lineTo(r + s * 0.1f, b - s * 0.75f); path.lineTo(r, b); path.close()
            val tilted = c.save(); c.rotate(p("tilt"), hd.x, b)
            fill(p, cc); c.drawPath(path, p)
            stroke(p, mix(cc, 0xFF000000.toInt(), 0.45f), s * 0.05f); c.drawPath(path, p)
            if (i("jewels") == 1) {
            fill(p, col("jewel")); c.drawCircle(hd.x, b - s * 0.25f, s * 0.12f, p)
            fill(p, col("side")); c.drawCircle(hd.x - s * 0.55f, b - s * 0.2f, s * 0.08f, p); c.drawCircle(hd.x + s * 0.55f, b - s * 0.2f, s * 0.08f, p)
            }
            if (sp != 0) {
                val q = fr(sp * t); val gx = lerp(l, r, q); val gl = s * 0.25f * sin(PIF * q)
                fill(p, -1); val st = Path(); star(st, gx, b - s * 0.5f, gl, 4, 0.2f); c.drawPath(st, p)
            }
            c.restoreToCount(tilted)
            true
        },
        colors = listOf(col("color", "Gold", 0xFFFFC21A), col("jewel", "Middle jewel", 0xFFE0245E), col("side", "Side jewels", 0xFF2E8BFF)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.STINK_LINES, "Stink lines", R, "Wavy green stink lines rising off the element.",
        listOf(n("count", "Lines", 1, 8, 3, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), times("amp", "Waviness"), times("tall", "Length", 2f), ch("way", "Goes", 0, "Up", "Down"), lineW(), lineSoft()),
        draw { c, p ->
            val cc = col("color"); val nl = i("count"); val lh = rad * 0.6f * p("tall"); val down = i("way") == 1
            for (k in 0 until nl) {
                val x = bounds.left + bounds.width() * (k + 0.5f) / nl
                val q = fr(sp * t + k / nl.toFloat())
                val y0 = bounds.top + bounds.height() * 0.2f - q * lh
                val flipped = c.save(); if (down) c.scale(1f, -1f, bounds.centerX(), bounds.centerY())
                stroke(p, withA(cc, (sin(PIF * q) * 230).toInt()), u * 0.008f); p.strokeCap = Paint.Cap.ROUND
                val path = Path(); path.moveTo(x, y0)
                for (j in 1..12) { val yy = y0 - lh * j / 12f; path.lineTo(x + u * 0.015f * p("amp") * sin(TAU * (j / 6f + 2 * t)), yy) }
                c.drawPath(path, p)
                c.restoreToCount(flipped)
            }
            true
        },
        colors = listOf(col("color", "Stink", 0xFF8DC63F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BUZZING_FLIES, "Buzzing flies", R, "A few flies buzzing in loops around the head.",
        listOf(n("count", "Flies", 1, 8, 3, TrackHint.PLAIN), speed("Laps", 1, 6, 2), seed(), times("range", "Flight range", 2f), times("item", "Fly size"), b("trail", "Trails", true), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.1f); val r0 = rad * 0.45f * p("range"); val fs = p("item")
            for (k in 0 until i("count")) {
                val a = TAU * (sp * t * (if (k % 2 == 0) 1 else -1) + hash(k, 1))
                val x = hd.x + cos(a) * r0 * (1f + 0.3f * sin(3 * a)) + u * 0.01f * osc(16, hash(k, 2))
                val y = hd.y - r0 * 0.3f + sin(2 * a) * r0 * 0.35f
                fill(p, 0x88FFFFFF.toInt()); val wf = abs(sin(TAU * 20 * t + k)) * u * 0.012f * fs
                c.drawOval(x - u * 0.012f * fs, y - u * 0.006f * fs - wf, x, y, p); c.drawOval(x, y - u * 0.006f * fs - wf, x + u * 0.012f * fs, y, p)
                fill(p, 0xFF222222.toInt()); c.drawCircle(x, y, u * 0.007f * fs, p)
                stroke(p, 0x55222222, u * 0.002f)
                val bx = hd.x + cos(a - 0.3f) * r0; val by = hd.y - r0 * 0.3f + sin(2 * (a - 0.3f)) * r0 * 0.35f
                if (i("trail") == 1) c.drawLine(bx, by, x, y, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false, anchor = "Head",
    )
    fx(
        EffectType.TEAR_STREAMS, "Tear streams", R, "Comic fountains of tears gushing from both eyes.",
        listOf(f("spread", "Eye distance", 0f, 1f, 0.35f, TrackHint.WIDTH), speed("Gushes", 1, 8, 2), times("arc", "Spray width", 2f), n("drops", "Drops", 3, 24, 8, TrackHint.PLAIN), times("item", "Drop size")),
        draw { c, p ->
            val ey = anchorAt(0.5f, 0.35f); val dx = rad * p("spread"); val cc = col("color")
            for (side in listOf(-1f, 1f)) {
                val x0 = ey.x + side * dx
                val nd = i("drops")
                for (k in 0 until nd) {
                    val q = fr(sp * t + k / nd.toFloat())
                    val x = x0 + side * q * rad * 0.7f * p("arc"); val y = ey.y - rad * 0.15f * sin(PIF * q) + q * q * rad * 0.5f
                    fill(p, withA(cc, ((1f - q * 0.6f) * 230).toInt())); c.drawCircle(x, y, u * (0.012f + 0.01f * q) * p("item"), p)
                }
            }
            true
        },
        colors = listOf(col("color", "Tears", 0xFF5CC8FF)), blend = ModBlend.OVER, clip = false, anchor = "Eyes",
    )
    fx(
        EffectType.IDEA_BULB, "Idea bulb", R, "A light bulb pops on above the head.",
        listOf(size("Bulb size", 0.4f), speed("Pops / loop", 1, 4, 1), n("rays", "Rays", 0, 16, 7, TrackHint.PLAIN), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0f); val s = rad * (0.15f + p("size") * 0.25f)
            val q = fr(sp * t); val on = q > 0.15f
            val sc = if (q < 0.15f) easeOutBack(q / 0.15f) else 1f
            val y = hd.y - s * 1.6f
            if (on) {
                stroke(p, col("ray"), s * 0.1f); p.strokeCap = Paint.Cap.ROUND
                val k = 0.8f + 0.2f * sin(TAU * 4 * q)
                val nr = i("rays"); for (j in 0 until nr) { val a = PIF + PIF * j / max(1, nr - 1); c.drawLine(hd.x + cos(a) * s * 1.2f, y + sin(a) * s * 1.2f, hd.x + cos(a) * s * 1.2f * (1f + 0.4f * k), y + sin(a) * s * 1.2f * (1f + 0.4f * k), p) }
            }
            c.save(); c.scale(sc, sc, hd.x, y + s)
            fill(p, if (on) col("light") else 0xFFDDDDDD.toInt()); c.drawCircle(hd.x, y, s * 0.8f, p)
            fill(p, 0xFF8A8A8A.toInt()); c.drawRect(hd.x - s * 0.35f, y + s * 0.6f, hd.x + s * 0.35f, y + s * 1.05f, p)
            stroke(p, 0xFF555555.toInt(), s * 0.06f); c.drawLine(hd.x - s * 0.35f, y + s * 0.78f, hd.x + s * 0.35f, y + s * 0.78f, p)
            c.restore(); true
        },
        colors = listOf(col("light", "Light", 0xFFFFEE70), col("ray", "Rays", 0xFFFFD23F)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.RAIN_CLOUD, "Personal rain cloud", R, "A gloomy little cloud raining just on the element.",
        listOf(size("Cloud size", 0.5f), speed("Rain", 1, 8, 2), seed(), n("drops", "Raindrops", 0, 60, 18, TrackHint.PLAIN), f("slant", "Slant", -1f, 1f, 0f, TrackHint.ANGLE), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0f); val s = rad * (0.7f + p("size") * 0.8f); val y = hd.y - s * 0.4f
            stroke(p, col("rain"), u * 0.004f); val sl = p("slant")
            for (k in 0 until i("drops")) {
                val q = fr(sp * t + hash(k, 1)); val x = hd.x + (hash(k, 2) - 0.5f) * s * 0.8f
                val yy = y + s * 0.15f + q * (bounds.bottom - y)
                val dx = sl * q * rad * 0.6f
                c.drawLine(x + dx, yy, x + dx + sl * u * 0.02f, yy + u * 0.03f, p)
            }
            fill(p, col("color")); cloud(c, p, hd.x + s * 0.02f * osc(1), y, s)
            true
        },
        colors = listOf(col("color", "Cloud", 0xFF6B7280), col("rain", "Rain", 0xAA6FA8DC)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.HEAD_FIRE, "Head on fire", R, "Cartoon flames flickering on top of the head.",
        listOf(size("Flame size", 0.5f), speed("Flicker", 1, 8, 3), n("tongues", "Tongues", 2, 14, 6, TrackHint.PLAIN), times("tall", "Flame height", 2f)),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.2f + p("size") * 0.4f)
            val layers = intArrayOf(col("a"), col("b"), col("c"))
            for ((li, cc) in layers.withIndex()) {
                val sc = 1f - li * 0.28f; val path = Path()
                path.moveTo(hd.x - s * 1.2f * sc, hd.y)
                val nt = i("tongues")
                for (j in 0..nt) {
                    val q = j / nt.toFloat(); val tipX = hd.x + (q - 0.5f) * s * 2.2f * sc
                    val tipH = s * p("tall") * sc * (0.9f + 0.6f * sin(PIF * q)) * (0.8f + 0.2f * osc(n * (1 + j % 2), j * 0.17f + li * 0.3f))
                    path.lineTo(tipX - s * 0.1f * sc, hd.y - tipH * 0.4f); path.lineTo(tipX, hd.y - tipH)
                }
                path.lineTo(hd.x + s * 1.2f * sc, hd.y); path.close()
                fill(p, cc); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("a", "Outer", 0xFFE8331C), col("b", "Middle", 0xFFFF8A1C), col("c", "Inner", 0xFFFFE04A)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.MIND_BLOWN, "Mind blown", R, "A smoky explosion bursting out of the top of the head.",
        listOf(size("Burst size", 0.5f), speed("Bursts / loop", 1, 4, 1), seed(), n("puffs", "Puffs", 3, 24, 9, TrackHint.PLAIN), f("fan", "Spread", 0.2f, 2f, 0.9f, TrackHint.ANGLE)),
        draw { c, p ->
            val hd = anchorAt(0.5f, 0f); val s = rad * (0.4f + p("size") * 0.6f); val q = fr(sp * t)
            val e = 1f - (1f - q) * (1f - q)
            if (q < 0.25f) { fill(p, withA(0xFFFFE070.toInt(), ((1f - q * 4f) * 255).toInt())); val st = Path(); star(st, hd.x, hd.y - s * 0.2f, s * 0.7f * (0.4f + q * 3f), 10, 0.5f); c.drawPath(st, p) }
            val np = i("puffs")
            for (k in 0 until np) {
                val a = -PIF / 2f + (k / (np - 1f) - 0.5f) * PIF * p("fan")
                val r = s * (0.2f + 0.8f * e) * (0.7f + 0.3f * hash(k, 1))
                val x = hd.x + cos(a) * r; val y = hd.y + sin(a) * r - e * s * 0.4f
                fill(p, withA(mix(col("color"), col("smoke"), q), ((1f - q) * 230).toInt()))
                c.drawCircle(x, y, s * 0.22f * (0.6f + e), p)
            }
            true
        },
        colors = listOf(col("color", "Smoke at first", 0xFFFFFFFF), col("smoke", "Smoke later", 0xFF777777)), blend = ModBlend.OVER, clip = false, anchor = "Head top",
    )
    fx(
        EffectType.HYPNO_EYES, "Hypno eyes", R, "Spinning hypnosis spirals over the eyes.",
        listOf(f("spread", "Eye distance", 0f, 1f, 0.35f, TrackHint.WIDTH), size("Eye size", 0.35f), speed("Turns", -8, 8, 2), f("coils", "Coils", 1f, 6f, 3f, TrackHint.PLAIN), lineW(), lineSoft()),
        draw { c, p ->
            val ey = anchorAt(0.5f, 0.35f); val dx = rad * p("spread"); val r = rad * (0.08f + p("size") * 0.25f)
            for (side in listOf(-1f, 1f)) {
                val x0 = ey.x + side * dx
                fill(p, col("back")); c.drawCircle(x0, ey.y, r, p)
                stroke(p, col("color"), r * 0.12f)
                val path = Path(); val turn = TAU * sp * t
                for (j in 0..80) { val q = j / 80f; val a = q * TAU * p("coils") + turn; val rr = q * r * 0.95f; val x = x0 + cos(a) * rr; val y = ey.y + sin(a) * rr; if (j == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                c.drawPath(path, p); c.drawCircle(x0, ey.y, r, p)
            }
            true
        },
        colors = listOf(col("color", "Spiral", 0xFF111111), col("back", "Eye", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, anchor = "Eyes",
    )
    fx(
        EffectType.THOUGHT_BUBBLE, "Thought bubble", R, "A thought bubble with your text, with little bubbles leading up to it.",
        listOf(size("Bubble size", 0.5f), speed("Bobs", 0, 4, 1), ch("side", "Side", 0, "Right", "Left"), lineW(), lineSoft()),
        draw { c, p ->
            val hd = anchorAt(0.75f, 0f); val s = rad * (0.5f + p("size") * 0.6f)
            val bob = if (sp == 0) 0f else s * 0.04f * osc(sp)
            val bx = hd.x + (if (i("side") == 1) -s * 0.5f else s * 0.5f); val by = hd.y - s * 0.55f + bob
            val ink = col("ink"); val paper = col("fill")
            fill(p, -1); stroke(p, 0xFF333333.toInt(), u * 0.005f)
            for ((k, rr) in listOf(0.05f, 0.08f).withIndex()) {
                val x = lerp(hd.x, bx, 0.3f + k * 0.3f); val y = lerp(hd.y, by, 0.3f + k * 0.3f) + bob
                fill(p, paper); c.drawCircle(x, y, s * rr, p); stroke(p, ink, u * 0.005f); c.drawCircle(x, y, s * rr, p)
            }
            val box = RectF(bx - s * 0.6f, by - s * 0.3f, bx + s * 0.6f, by + s * 0.3f)
            fill(p, paper); c.drawOval(box, p); stroke(p, ink, u * 0.005f); c.drawOval(box, p)
            val txt = m.text.ifBlank { "..." }
            text(c, p, txt, bx, by, min(s * 0.22f, box.width() * 1.4f / max(3, txt.length)), col("words"))
            true
        },
        colors = listOf(col("fill", "Bubble", 0xFFFFFFFF), col("ink", "Outline", 0xFF333333), col("words", "Text", 0xFF222222)), blend = ModBlend.OVER, clip = false, anchor = "Head top", text = "hmm...",
    )
    fx(
        EffectType.ELECTROCUTED, "Electrocuted", R, "Zapped! The element flashes negative while bolts crackle around it.",
        listOf(amount(def = 0.8f), speed("Zaps / loop", 1, 16, 8), seed(), n("bolts", "Bolts", 1, 14, 5, TrackHint.PLAIN), times("jag", "Jaggedness"), b("negative", "Negative flash", true), lineW(), lineSoft()),
        draw { c, p ->
            val st = step(n * 2); val zap = st % 2 == 0
            if (zap && amt > 0.5f && i("negative") == 1) layerCm(c, p, floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
            else layerCm(c, p, null)
            if (!zap) return@draw true
            val path = Path(); val cc = col("color")
            for (k in 0 until i("bolts")) {
                val a0 = TAU * hash(k, st, 1); val a1 = a0 + 0.6f
                bolt(path, cx + cos(a0) * rad * 0.7f, cy + sin(a0) * rad * 0.7f, cx + cos(a1) * rad * 1.15f, cy + sin(a1) * rad * 1.15f, 6, rad * 0.15f * p("jag"), st * 13 + k)
                stroke(p, withA(cc, (amt * 255).toInt()), u * 0.008f); c.drawPath(path, p)
                stroke(p, withA(-1, (amt * 255).toInt()), u * 0.003f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Bolts", 0xFF7DF9FF)), clip = false,
    )
    fx(
        EffectType.DUST_PUFFS, "Dust puffs", R, "Cartoon dust clouds puffing out at the feet, like a fast getaway.",
        listOf(size("Puff size", 0.4f), speed("Puffs / loop", 1, 8, 3), seed(), ch("side", "Sides", 0, "Both", "Left", "Right"), n("count", "Puffs", 2, 20, 6, TrackHint.PLAIN), times("reach", "Reach", 2f)),
        draw { c, p ->
            val ft = anchorAt(0.5f, 1f); val s = rad * (0.1f + p("size") * 0.25f)
            val np = i("count"); val only = i("side")
            for (k in 0 until np) {
                val q = fr(sp * t + k / np.toFloat()); val side = if (only == 1) -1f else if (only == 2) 1f else if (k % 2 == 0) -1f else 1f
                val x = ft.x + side * (rad * 0.3f + q * rad * 0.5f * p("reach")); val y = ft.y - q * s * 1.2f
                fill(p, withA(col("color"), ((1f - q) * 220).toInt())); c.drawCircle(x, y, s * (0.4f + q), p)
            }
            true
        },
        colors = listOf(col("color", "Dust", 0xFFD9C7A8)), blend = ModBlend.OVER, clip = false, anchor = "Feet",
    )
}

/** Meme effects of the fourth set. */
fun GenReg.memeFx() {
    val M = EffectGroup.MEME
    fx(
        EffectType.WANTED, "Wanted poster", M, "The element on an old wanted poster with your text.",
        listOf(amount("Age", 0.7f), speed("Sways", 0, 4, 0), times("margin", "Margin", 2f), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = RectF(bounds); val pad = rad * 0.25f * p("margin")
            fr0.inset(-pad, -pad * 2.2f); fr0.offset(0f, pad * 0.3f)
            if (sp != 0) { c.save(); c.rotate(3f * osc(sp), fr0.centerX(), fr0.top) }
            fill(p, mix(col("color"), col("aged"), amt * 0.6f)); c.drawRect(fr0, p)
            stroke(p, col("frame"), u * 0.006f); c.drawRect(fr0.left + pad * 0.3f, fr0.top + pad * 0.3f, fr0.right - pad * 0.3f, fr0.bottom - pad * 0.3f, p)
            text(c, p, "WANTED", fr0.centerX(), fr0.top + pad * 1.1f, pad * 1.1f, col("ink"), bold = true)
            text(c, p, m.text.ifBlank { "DEAD OR ALIVE" }, fr0.centerX(), fr0.bottom - pad * 0.95f, pad * 0.55f, col("ink"))
            val s = amt * 0.8f
            layerCm(c, p, floatArrayOf(
                lerp(1f, 0.393f, s), lerp(0f, 0.769f, s), lerp(0f, 0.189f, s), 0f, 0f,
                lerp(0f, 0.349f, s), lerp(1f, 0.686f, s), lerp(0f, 0.168f, s), 0f, 0f,
                lerp(0f, 0.272f, s), lerp(0f, 0.534f, s), lerp(1f, 0.131f, s), 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ))
            if (sp != 0) c.restore()
            true
        },
        colors = listOf(col("color", "New paper", 0xFFF3E2B8), col("aged", "Old paper", 0xFFC9A46A), col("frame", "Frame", 0xFF5B3A1A), col("ink", "Ink", 0xFF3B2410)), clip = false, text = "\$1,000,000 REWARD",
    )
    fx(
        EffectType.BREAKING_NEWS, "Breaking news", M, "A news banner with your headline and a scrolling ticker.",
        listOf(speed("Ticker laps", 1, 4, 1), ch("place", "Place", 0, "Bottom", "Top")),
        draw { c, p ->
            val bh = frame.height() * 0.1f
            // at the top the same banner, its lower edge a little under the frame's upper one
            val fr0 = if (i("place") == 1) RectF(frame.left, frame.top, frame.right, frame.top + bh * 1.9f) else frame
            val top = fr0.bottom - bh * 1.9f
            fill(p, col("color")); c.drawRect(fr0.left, top, fr0.left + fr0.width() * 0.42f, top + bh * 0.8f, p)
            text(c, p, "BREAKING NEWS", fr0.left + fr0.width() * 0.21f, top + bh * 0.4f, bh * 0.45f, -1)
            fill(p, col("paper")); c.drawRect(fr0.left, top + bh * 0.8f, fr0.right, top + bh * 1.6f, p)
            val hl = m.text.ifBlank { "Something happened" }
            p.reset(); p.isAntiAlias = true; p.textSize = bh * 0.5f; p.typeface = android.graphics.Typeface.DEFAULT_BOLD; p.color = 0xFF111111.toInt()
            c.drawText(hl, fr0.left + bh * 0.3f, top + bh * 1.38f, p)
            fill(p, col("ticker")); c.drawRect(fr0.left, top + bh * 1.6f, fr0.right, fr0.bottom, p)
            p.reset(); p.isAntiAlias = true; p.textSize = bh * 0.3f; p.color = -1
            val tk = "  •  $hl  •  MORE AT 11  •  STAY TUNED"; val tw = p.measureText(tk).coerceAtLeast(1f)
            val reps = (fr0.width() / tw).toInt() + 2; val shift = fr(sp * t) * tw
            c.save(); c.clipRect(fr0.left, top + bh * 1.6f, fr0.right, fr0.bottom)
            for (k in 0 until reps) c.drawText(tk, fr0.left - shift + k * tw, fr0.bottom - bh * 0.1f, p)
            c.restore(); true
        },
        colors = listOf(col("color", "Banner", 0xFFD0101A), col("paper", "Headline bar", 0xF0FFFFFF), col("ticker", "Ticker bar", 0xFF111122)), blend = ModBlend.OVER, clip = false, text = "Local sticker goes viral",
    )
    fx(
        EffectType.LOADING_SPINNER, "Loading...", M, "A loading spinner over the element, which is dimmed while it 'loads'.",
        listOf(amount("Dim", 0.5f), speed("Turns", -8, 8, 2), n("spokes", "Spokes", 4, 24, 12, TrackHint.PLAIN), size("Spinner size", 0.25f), ch("style", "Style", 0, "Spokes", "Dots"), lineW(), lineSoft()),
        draw { c, p ->
            layerCm(c, p, floatArrayOf(1f - amt * 0.6f, 0f, 0f, 0f, 0f, 0f, 1f - amt * 0.6f, 0f, 0f, 0f, 0f, 0f, 1f - amt * 0.6f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
            val r = rad * p("size"); val ns = i("spokes"); val dots = i("style") == 1; val cc = col("color")
            for (k in 0 until ns) {
                val a = TAU * k / ns; val lit = fr(k / ns.toFloat() - sp * t) .let { if (sp < 0) 1f - it else it }
                val on = withA(cc, (60 + lit * 195).toInt())
                if (dots) { fill(p, on); c.drawCircle(cx + cos(a) * r * 0.8f, cy + sin(a) * r * 0.8f, r * 0.16f, p); continue }
                stroke(p, on, r * 0.16f); p.strokeCap = Paint.Cap.ROUND
                c.drawLine(cx + cos(a) * r * 0.55f, cy + sin(a) * r * 0.55f, cx + cos(a) * r, cy + sin(a) * r, p)
            }
            true
        },
        colors = listOf(col("color", "Spinner", 0xFFFFFFFF)), anchor = "Center",
    )
    fx(
        EffectType.CENSOR_BAR, "Censor bar", M, "A black bar over the eyes (Jitters: it shakes a little).",
        listOf(size("Bar size", 0.4f), ang("angle", "Tilt", 0f), speed("Jitters", 0, 8, 0), times("tall", "Bar height"), ch("shape", "Shape", 0, "Box", "Rounded"), b("label", "Label", false)),
        draw { c, p ->
            val ey = anchorAt(0.5f, 0.35f); val bw = rad * (0.8f + p("size") * 0.8f); val bh = bw * 0.22f * p("tall")
            val jx = if (sp == 0) 0f else (hash(step(n * 6), 1) - 0.5f) * u * 0.01f
            c.save(); c.rotate(p("angle"), ey.x, ey.y)
            fill(p, col("color")); val round = if (i("shape") == 1) bh / 2 else 0f
            c.drawRoundRect(ey.x - bw / 2 + jx, ey.y - bh / 2, ey.x + bw / 2 + jx, ey.y + bh / 2, round, round, p)
            if (i("label") == 1) { val words = m.text.ifBlank { "CENSORED" }; text(c, p, words, ey.x + jx, ey.y, dcFit(p, words, bw * 0.85f, bh * 0.7f), col("ink")) }
            c.restore(); true
        },
        colors = listOf(col("color", "Bar", 0xFF000000), col("ink", "Label", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, anchor = "Eyes", text = "CENSORED",
    )
    fx(
        EffectType.PIXEL_CENSOR, "Pixel censor", M, "A pixelated patch hiding part of the element (put the anchor on it).",
        listOf(size("Patch size", 0.4f), f("block", "Block size", 0f, 1f, 0.4f, TrackHint.WIDTH), ch("shape", "Shape", 0, "Box", "Oval"), f("tall", "Height", 0.15f, 1.5f, 0.6f, TrackHint.HEIGHT)),
        k = pass {
            val pc = anchorAt(0.5f, 0.35f); val r = rad * (0.2f + p("size") * 0.8f); val bs = max(2, ((0.01f + p("block") * 0.05f) * u).toInt())
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val rh = r * p("tall"); val oval = i("shape") == 1
                val x0 = max(0, (pc.x - r).toInt() / bs * bs); val y0 = max(0, (pc.y - rh).toInt() / bs * bs)
                val x1 = min(w, (pc.x + r).toInt()); val y1 = min(h, (pc.y + rh).toInt())
                var y = y0
                while (y < y1) {
                    var x = x0
                    while (x < x1) {
                        // an oval takes the blocks whose middle it holds, so its edge stays stepped
                        if (oval) { val ox = (x + bs * 0.5f - pc.x) / r; val oy = (y + bs * 0.5f - pc.y) / rh; if (ox * ox + oy * oy > 1f) { x += bs; continue } }
                        val cc = blockAvg(src, x, y, bs)
                        for (yy in y until min(h, y + bs)) for (xx in x until min(w, x + bs)) if (A(src[yy * w + xx]) > 0) dst[yy * w + xx] = withA(cc, A(src[yy * w + xx]))
                        x += bs
                    }
                    y += bs
                }
            }
        },
        anchor = "Patch",
    )
    fx(
        EffectType.STARBURST_BADGE, "Starburst badge", M, "A spinning sale-style badge with your text.",
        listOf(size("Badge size", 0.4f), speed("Turns", -4, 4, 1), n("points", "Points", 5, 32, 16, TrackHint.PLAIN), f("inner", "Point depth", 0.35f, 0.98f, 0.82f, TrackHint.PLAIN), lineW(), lineSoft()),
        draw { c, p ->
            val bp = anchorAt(0.9f, 0.1f); val r = rad * (0.2f + p("size") * 0.4f)
            val path = Path(); val np = i("points"); star(path, bp.x, bp.y, r, np, p("inner"), TAU * sp * t / np)
            fill(p, col("color")); c.drawPath(path, p)
            stroke(p, -1, r * 0.05f); c.drawPath(path, p)
            val pul = 1f + 0.06f * osc(2)
            text(c, p, m.text.ifBlank { "NEW!" }, bp.x, bp.y, r * 0.45f * pul, col("ink"), 0x88000000.toInt())
            true
        },
        colors = listOf(col("color", "Badge", 0xFFFF2D55), col("ink", "Text", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false, anchor = "Badge", text = "NEW!",
    )
    fx(
        EffectType.SECURITY_CAM, "Security camera", M, "Grainy greenish CCTV footage with a timestamp and REC dot.",
        listOf(amount("Grain", 0.5f), speed("Grain changes", 1, 24, 12), seed(), ch("tint", "Picture", 0, "Green", "Gray", "Amber", "Night blue"), b("lines", "Scan lines", true), lineW(), lineSoft()),
        draw { c, p ->
            layerCm(c, p, when (i("tint")) { 1 -> grayCm(0.95f, 0.95f, 0.95f, 1.1f, 10f); 2 -> grayCm(1.05f, 0.82f, 0.45f, 1.1f, 10f); 3 -> grayCm(0.6f, 0.75f, 1.15f, 1.1f, 10f); else -> grayCm(0.85f, 1f, 0.85f, 1.1f, 10f) })
            val fr0 = frame; val st = step(n)
            stroke(p, 0x22000000, max(1f, u * 0.003f))
            var y = fr0.top; while (i("lines") == 1 && y < fr0.bottom) { c.drawLine(fr0.left, y, fr0.right, y, p); y += u * 0.008f }
            fill(p, 0x33FFFFFF)
            for (k in 0 until (amt * 300).toInt()) c.drawRect(fr0.left + hash(k, st, 1) * fr0.width(), fr0.top + hash(k, st, 2) * fr0.height(), fr0.left + hash(k, st, 1) * fr0.width() + u * 0.003f, fr0.top + hash(k, st, 2) * fr0.height() + u * 0.003f, p)
            val ts = fr0.height() * 0.045f
            p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.MONOSPACE; p.color = -1
            val sec = (t * 10f).toInt() % 60
            c.drawText(m.text.ifBlank { "CAM 01" }, fr0.left + ts, fr0.top + ts * 1.6f, p)
            c.drawText("00:00:%02d".format(sec), fr0.left + ts, fr0.bottom - ts, p)
            if (fr(2 * t) < 0.5f) { fill(p, 0xFFFF2020.toInt()); c.drawCircle(fr0.right - ts * 3.6f, fr0.top + ts * 1.25f, ts * 0.35f, p) }
            p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.MONOSPACE; p.color = -1
            c.drawText("REC", fr0.right - ts * 3f, fr0.top + ts * 1.6f, p)
            true
        },
        clip = false, text = "CAM 01",
    )
    fx(
        EffectType.SAD_MODE, "Sad mode", M, "Washed-out blue gloom with gentle rain, for those moments.",
        listOf(amount(def = 0.8f), speed("Rain", 1, 8, 2), seed(), n("drops", "Raindrops", 0, 160, 60, TrackHint.PLAIN), f("slant", "Slant", -6f, 6f, 1f, TrackHint.ANGLE, "×%.2f"), lineW(), lineSoft()),
        draw { c, p ->
            val k = amt
            layerCm(c, p, floatArrayOf(
                lerp(1f, 0.25f, k), lerp(0f, 0.45f, k), lerp(0f, 0.1f, k), 0f, 0f,
                lerp(0f, 0.25f, k), lerp(1f, 0.5f, k), lerp(0f, 0.1f, k), 0f, 0f,
                lerp(0f, 0.3f, k), lerp(0f, 0.5f, k), lerp(1f, 0.35f, k), 0f, k * 30f,
                0f, 0f, 0f, 1f, 0f,
            ))
            val fr0 = frame; stroke(p, withA(0xFFAFC8E8.toInt(), (k * 150).toInt()), max(1f, u * 0.003f))
            val dx = u * 0.006f * p("slant")
            for (j in 0 until i("drops")) {
                val x = fr0.left + hash(j, 1) * fr0.width(); val y = fr0.top + fr(sp * t + hash(j, 2)) * fr0.height()
                c.drawLine(x, y, x - dx, y + u * 0.04f, p)
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.PARTY_MODE, "Party mode", M, "Colors cycling to the beat with flashing party lights.",
        listOf(amount(def = 0.7f), speed("Beats / loop", 1, 16, 4), n("lights", "Lights", 0, 8, 4, TrackHint.PLAIN), ch("place", "Lights from", 0, "Top", "Bottom", "Both")),
        draw { c, p ->
            val beat = step(n); val hue = beat * 360f / n
            val rot = ColorMatrix()
            val a = Math.toRadians((hue * amt).toDouble()); val cs = cos(a).toFloat(); val sn = sin(a).toFloat()
            rot.set(floatArrayOf(
                0.213f + cs * 0.787f - sn * 0.213f, 0.715f - cs * 0.715f - sn * 0.715f, 0.072f - cs * 0.072f + sn * 0.928f, 0f, 0f,
                0.213f - cs * 0.213f + sn * 0.143f, 0.715f + cs * 0.285f + sn * 0.140f, 0.072f - cs * 0.072f - sn * 0.283f, 0f, 0f,
                0.213f - cs * 0.213f - sn * 0.787f, 0.715f - cs * 0.715f + sn * 0.715f, 0.072f + cs * 0.928f + sn * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ))
            p.reset(); p.isFilterBitmap = true; p.colorFilter = ColorMatrixColorFilter(rot); ctx.layer.draw(c, 0f, 0f, p)
            val fr0 = frame; val q = fr(fr(t) * n)
            val nl = i("lights"); val place = i("place")
            for (k in 0 until nl) {
                val cc = fromHsv(fr(beat * 0.25f + k / nl.toFloat()), 0.9f, 1f, (amt * 120 * (1f - q)).toInt())
                val x = fr0.left + fr0.width() * (k + 0.5f) / nl
                val ly = if (place == 1 || place == 2 && k % 2 == 1) fr0.bottom else fr0.top
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, ly, fr0.height() * 0.8f, intArrayOf(cc, withA(cc, 0)), null, Shader.TileMode.CLAMP)
                p.blendMode = android.graphics.BlendMode.PLUS
                c.drawRect(fr0, p); p.shader = null
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.NUKED, "Nuked", M, "A blinding nuclear flash, then the element is left charred, glowing green and smoking.",
        listOf(amount("Char", 0.7f), speed("Blasts / loop", 1, 4, 1), seed(), n("puffs", "Smoke puffs", 0, 24, 7, TrackHint.PLAIN)),
        draw { c, p ->
            val q = fr(sp * t); val k = amt * sm(0f, 0.15f, q)
            val glow = col("color")
            val mask = fx.alphaMask(ctx.layer, 0.03f * u)
            fx.drawTinted(c, mask, 0f, 0f, glow, ((0.5f + 0.3f * osc(n * 4)) * 255 * sm(0f, 0.15f, q)).toInt())
            layerCm(c, p, floatArrayOf(
                lerp(1f, 0.45f, k), lerp(0f, 0.15f, k), 0f, 0f, k * 25f,
                0f, lerp(1f, 0.35f, k), 0f, 0f, k * 10f,
                0f, 0f, lerp(1f, 0.2f, k), 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ))
            val np = i("puffs")
            for (j in 0 until np) {
                val sq = fr(q * 2f + j / np.toFloat()); val x = bounds.left + bounds.width() * (0.2f + 0.6f * hash(j, 1)) + sq * u * 0.03f * (hash(j, 2) - 0.5f)
                val y = bounds.top + bounds.height() * 0.2f - sq * rad * 0.8f
                fill(p, withA(0xFF555555.toInt(), (sin(PIF * sq) * 150 * k).toInt())); c.drawCircle(x, y, rad * (0.05f + 0.12f * sq), p)
            }
            if (q < 0.12f) { fill(p, withA(-1, ((1f - q / 0.12f) * 255).toInt())); c.drawRect(frame, p) }
            true
        },
        colors = listOf(col("color", "Glow", 0xFF7CFF3A)), clip = false,
    )
    fx(
        EffectType.ERROR_POPUP, "Error popup", M, "Old-school error dialogs piling up with your message.",
        listOf(n("count", "Windows", 1, 10, 4, TrackHint.PLAIN), speed("Piles / loop", 1, 4, 1), seed(), ch("layout", "Windows", 0, "Scattered", "Cascade"), times("item", "Window size", 2f), lineW(), lineSoft()),
        draw { c, p ->
            val nw = i("count"); val q = fr(sp * t); val shown = (q * (nw + 2)).toInt().coerceAtMost(nw)
            val ww = rad * 1.1f * p("item"); val cascade = i("layout") == 1; val wh = ww * 0.45f; val msg = m.text.ifBlank { "Error" }
            for (k in 0 until shown) {
                val x = bounds.left + if (cascade) k * wh * 0.22f else hash(k, 1) * (bounds.width() - ww * 0.5f)
                val y = bounds.top + if (cascade) k * wh * 0.26f else hash(k, 2) * (bounds.height() - wh * 0.5f)
                fill(p, 0xFFD4D0C8.toInt()); c.drawRect(x, y, x + ww, y + wh, p)
                fill(p, col("color")); c.drawRect(x + 2, y + 2, x + ww - 2, y + wh * 0.22f, p)
                text(c, p, "Error", x + ww * 0.15f, y + wh * 0.12f, wh * 0.13f, -1)
                fill(p, 0xFFD4D0C8.toInt()); c.drawRect(x + ww - wh * 0.2f, y + wh * 0.04f, x + ww - wh * 0.04f, y + wh * 0.19f, p)
                fill(p, 0xFFE02020.toInt()); c.drawCircle(x + wh * 0.25f, y + wh * 0.55f, wh * 0.14f, p)
                text(c, p, "×", x + wh * 0.25f, y + wh * 0.55f, wh * 0.22f, -1)
                text(c, p, msg, x + ww * 0.58f, y + wh * 0.5f, min(wh * 0.14f, ww * 1.3f / max(4, msg.length)), 0xFF000000.toInt(), bold = false)
                stroke(p, 0xFF404040.toInt(), 1.5f); c.drawRect(x, y, x + ww, y + wh, p)
                stroke(p, 0xFF404040.toInt(), 1f); c.drawRect(x + ww * 0.4f, y + wh * 0.72f, x + ww * 0.6f, y + wh * 0.9f, p)
                text(c, p, "OK", x + ww * 0.5f, y + wh * 0.81f, wh * 0.11f, 0xFF000000.toInt(), bold = false)
            }
            true
        },
        blend = ModBlend.OVER, clip = false, colors = listOf(col("color", "Title bar", 0xFF0A246A)), text = "Task failed successfully",
    )
    fx(
        EffectType.ACHIEVEMENT, "Achievement unlocked", M, "A game-style achievement toast slides in with your text.",
        listOf(speed("Times / loop", 1, 4, 1), ch("place", "Place", 0, "Bottom", "Top")),
        draw { c, p ->
            val fr0 = frame; val q = fr(sp * t)
            val inq = when { q < 0.15f -> easeOutBack(q / 0.15f); q < 0.8f -> 1f; else -> 1f - sm(0.8f, 0.95f, q) }
            if (inq <= 0.001f) return@draw true
            val bw = fr0.width() * 0.8f; val bh = fr0.height() * 0.13f
            val x = fr0.centerX() - bw / 2; val y = if (i("place") == 1) fr0.top + bh * 0.3f - (1f - inq) * bh * 2f else fr0.bottom - bh * 1.3f + (1f - inq) * bh * 2f
            fill(p, col("back")); c.drawRoundRect(x, y, x + bw, y + bh, bh * 0.5f, bh * 0.5f, p)
            fill(p, col("color")); c.drawCircle(x + bh * 0.5f, y + bh * 0.5f, bh * 0.36f, p)
            val st = Path(); star(st, x + bh * 0.5f, y + bh * 0.52f, bh * 0.24f); fill(p, 0xFF1A1A1A.toInt()); c.drawPath(st, p)
            p.reset(); p.isAntiAlias = true; p.color = 0xFFBBBBBB.toInt(); p.textSize = bh * 0.22f
            c.drawText("ACHIEVEMENT UNLOCKED", x + bh * 1.05f, y + bh * 0.4f, p)
            p.color = -1; p.textSize = bh * 0.3f; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val msg = m.text.ifBlank { "Did a thing" }
            p.textSize = min(bh * 0.3f, (bw - bh * 1.3f) / max(1f, p.measureText(msg) / p.textSize))
            c.drawText(msg, x + bh * 1.05f, y + bh * 0.76f, p)
            true
        },
        colors = listOf(col("color", "Medal", 0xFFFFC21A), col("back", "Toast", 0xEE1A1A1A)), blend = ModBlend.OVER, clip = false, text = "Made a sticker",
    )
    fx(
        EffectType.CHART_UP, "Stonks", M, "A green chart arrow shooting up behind the element.",
        listOf(ch("dir", "Direction", 0, "Up", "Down"), speed("Draws / loop", 1, 4, 1), seed(), n("points", "Points", 3, 40, 10, TrackHint.PLAIN), f("jitter", "Zigzag", 0f, 1f, 0.15f, TrackHint.PLAIN), b("grid", "Grid", true), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val up = i("dir") == 0; val q = fr(sp * t); val e = sm(0f, 0.7f, q)
            val pts = i("points"); val path = Path(); var lx = 0f; var ly = 0f; var ox = 0f; var oy = 0f
            val cc = if (up) col("color") else col("fall")
            stroke(p, 0x33FFFFFF, 1f)
            if (i("grid") == 1) for (k in 1..4) { val yy = fr0.top + fr0.height() * k / 5f; c.drawLine(fr0.left, yy, fr0.right, yy, p) }
            for (k in 0..pts) {
                val kq = k / pts.toFloat(); if (kq > e) break
                val trend = if (up) kq else 1f - kq
                val x = fr0.left + fr0.width() * (0.05f + 0.9f * kq)
                val y = fr0.bottom - fr0.height() * (0.1f + 0.75f * trend + (hash(k, 1) - 0.5f) * p("jitter"))
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                ox = lx; oy = ly; lx = x; ly = y
            }
            stroke(p, cc, u * 0.014f); p.strokeJoin = Paint.Join.ROUND; c.drawPath(path, p)
            if (e > 0.05f && (lx != ox || ly != oy)) {
                val an = kotlin.math.atan2(ly - oy, lx - ox); val s = u * 0.045f
                val a = Path()
                a.moveTo(lx + cos(an) * s, ly + sin(an) * s)
                a.lineTo(lx + cos(an + 2.4f) * s * 0.8f, ly + sin(an + 2.4f) * s * 0.8f)
                a.lineTo(lx + cos(an - 2.4f) * s * 0.8f, ly + sin(an - 2.4f) * s * 0.8f); a.close()
                fill(p, cc); c.drawPath(a, p)
            }
            true
        },
        colors = listOf(col("color", "Rising", 0xFF22C55E), col("fall", "Falling", 0xFFEF4444)), blend = ModBlend.BEHIND, clip = false,
    )
}
