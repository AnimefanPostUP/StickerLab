package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val CONFETTI_MARKS = intArrayOf(MarkShapes.DOT, MarkShapes.STAR, MarkShapes.HEART, MarkShapes.TRIANGLE, MarkShapes.DIAMOND, MarkShapes.SNOWFLAKE)

/** Overlay effects of the fourth set: things drawn over (or around) the element, all looping. */
fun GenReg.overlayFx() {
    val O = ModGroup.OVERLAY
    fun cnt(def: Int, max: Int = 80) = n("count", "Amount", 1, max, def, TrackHint.PLAIN)
    fx(
        ModType.CONFETTI, "Confetti", O, "Colorful paper confetti tumbling down.",
        listOf(
            cnt(40, 300), size("Piece size", 0.3f), speed("Falls / loop", 1, 6, 1), seed(),
            ch("shape", "Shape", 0, "Paper", "Dots", "Stars", "Hearts", "Triangles", "Diamonds", "Snowflakes", "Mixed"),
            ch("dir", "Direction", 0, "Falling", "Rising"),
        ),
        draw { c, p ->
            val fr0 = frame; val s = (0.006f + p("size") * 0.02f) * u
            val shape = i("shape"); val up = i("dir") == 1; val own = col("color"); val path = Path()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - s * 2 + (if (up) 1f - q else q) * (fr0.height() + s * 4)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 3f * osc(1 + k % 3, hash(k, 3))
                val flip = cos(TAU * ((1 + k % 4) * t + hash(k, 4)))
                fill(p, if (own ushr 24 == 0) fromHsv(hash(k, 5), 0.75f, 1f) else own)
                c.save(); c.rotate(360f * hash(k, 6) + 360f * (k % 3 - 1) * t, x, y)
                if (shape == 0) c.drawRect(x - s, y - s * 0.6f * abs(flip), x + s, y + s * 0.6f * abs(flip), p)
                else {
                    val mark = CONFETTI_MARKS[(if (shape == 7) k % 6 else shape - 1).coerceIn(0, CONFETTI_MARKS.size - 1)]
                    c.scale(1f, 0.25f + 0.75f * abs(flip), x, y)
                    MarkShapes.path(path, mark, x, y, s * 1.2f); c.drawPath(path, p)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Color (see-through = mixed)", 0x00FFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.BUBBLES, "Soap bubbles", O, "Shiny bubbles floating up and wobbling.",
        listOf(cnt(14, 50), size("Bubble size", 0.4f), speed("Rises / loop", 1, 6, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.02f + p("size") * 0.06f) * u
            for (k in 0 until i("count")) {
                val r = s0 * (0.5f + hash(k, 1))
                val y = fr0.bottom + r - fr(sp * t + hash(k, 2)) * (fr0.height() + r * 2)
                val x = fr0.left + hash(k, 3) * fr0.width() + r * osc(1 + k % 2, hash(k, 4))
                stroke(p, fromHsv(fr(hash(k, 5) + t), 0.4f, 1f, 170), max(1f, r * 0.08f)); c.drawCircle(x, y, r, p)
                fill(p, 0x22FFFFFF); c.drawCircle(x, y, r, p)
                fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(x - r * 0.4f, y - r * 0.4f, r * 0.15f, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.FIREFLIES, "Fireflies", O, "Little glowing bugs drifting and blinking.",
        listOf(cnt(16, 60), size("Glow size", 0.3f), speed("Drift", 1, 4, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.005f + p("size") * 0.02f) * u; val cc = col("color")
            for (k in 0 until i("count")) {
                val x = fr0.left + fr(hash(k, 1) + 0.08f * osc(sp, hash(k, 2))) * fr0.width()
                val y = fr0.top + fr(hash(k, 3) + 0.06f * osc(sp + 1, hash(k, 4))) * fr0.height()
                val b = 0.5f + 0.5f * sin(TAU * ((1 + k % 3) * t + hash(k, 5)))
                if (b < 0.1f) continue
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, y, s * 4f, intArrayOf(withA(cc, (b * 200).toInt()), withA(cc, 0)), null, Shader.TileMode.CLAMP)
                c.drawCircle(x, y, s * 4f, p); p.shader = null
                fill(p, withA(mix(cc, -1, 0.6f), (b * 255).toInt())); c.drawCircle(x, y, s, p)
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFFD4FF4A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.EMBERS, "Embers", O, "Glowing embers rising and flickering out, from their hot color to their cooling one.",
        listOf(cnt(30, 100), size("Ember size", 0.3f), speed("Rises / loop", 1, 6, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.003f + p("size") * 0.01f) * u
            val hot = col("hot"); val cool = col("cool")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.bottom - q * fr0.height()
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 6f * osc(2, hash(k, 3)) + q * s * 10f * (hash(k, 4) - 0.5f)
                val life = sin(PIF * q)
                // the color's own alpha counts too (a see-through color = fainter embers)
                val cc = mix(hot, cool, q)
                fill(p, withA(cc, (life * (cc ushr 24)).toInt()))
                c.drawCircle(x, y, s * (0.6f + life), p)
            }
            true
        },
        colors = listOf(col("hot", "Hot", 0xFFFFD050), col("cool", "Cooling", 0xFFFF3010)),
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.DUST_MOTES, "Dust in the light", O, "Tiny specks floating slowly in a sunbeam.",
        listOf(cnt(50, 400), speed("Drift", 1, 4, 1), seed(), size("Speck size", 0.25f)),
        draw { c, p ->
            val fr0 = frame
            for (k in 0 until i("count")) {
                val x = fr0.left + fr(hash(k, 1) + 0.04f * osc(sp, hash(k, 2))) * fr0.width()
                val y = fr0.top + fr(hash(k, 3) + 0.05f * osc(sp, hash(k, 4) + 0.25f)) * fr0.height()
                val b = 0.4f + 0.6f * (0.5f + 0.5f * osc(1 + k % 3, hash(k, 5)))
                fill(p, withA(col("color"), (b * 200).toInt())); c.drawCircle(x, y, u * 0.0025f * (1f + hash(k, 7)) * (p("size") * 4f), p)
            }
            true
        },
        colors = listOf(col("color", "Specks", 0xFFFFF4D6)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LENS_DROPS, "Raindrops on lens", O, "Drops of water on the glass, running down now and then.",
        listOf(cnt(12, 40), size("Drop size", 0.4f), speed("Runs / loop", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.01f + p("size") * 0.04f) * u
            for (k in 0 until i("count")) {
                val r = s0 * (0.4f + hash(k, 1))
                val run = k % 3 == 0
                val q = if (run) fr(sp * t + hash(k, 2)) else 0f
                val x = fr0.left + hash(k, 3) * fr0.width()
                val y = fr0.top + fr(hash(k, 4) + q * q) * fr0.height()
                if (run && q > 0.05f) { stroke(p, 0x40FFFFFF, r * 0.6f); c.drawLine(x, y - q * q * fr0.height() * 0.6f, x, y, p) }
                fill(p, 0x30A8D8FF); c.drawCircle(x, y, r, p)
                stroke(p, 0x70FFFFFF, max(1f, r * 0.12f)); c.drawArc(x - r, y - r, x + r, y + r, 20f, 120f, false, p)
                fill(p, 0xDDFFFFFF.toInt()); c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.18f, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.BOKEH_LIGHTS, "Bokeh lights", O, "Soft out-of-focus light circles drifting and breathing.",
        listOf(cnt(12, 40), size("Circle size", 0.5f), speed("Drift", 1, 4, 1), b("rainbow", "Colorful", true), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.03f + p("size") * 0.1f) * u; val cc = col("color"); val rb = p("rainbow") > 0.5f
            for (k in 0 until i("count")) {
                val r = s0 * (0.5f + hash(k, 1))
                val x = fr0.left + fr(hash(k, 2) + 0.05f * osc(sp, hash(k, 3))) * fr0.width()
                val y = fr0.top + fr(hash(k, 4) + 0.05f * osc(sp, hash(k, 5) + 0.3f)) * fr0.height()
                val b = 0.35f + 0.35f * osc(1 + k % 2, hash(k, 6))
                val col0 = if (rb) fromHsv(hash(k, 7), 0.6f, 1f) else cc
                fill(p, withA(col0, (b * 150).toInt())); c.drawCircle(x, y, r, p)
                stroke(p, withA(col0, (b * 200).toInt()), r * 0.06f); c.drawCircle(x, y, r, p)
            }
            true
        },
        colors = listOf(col("color", "Light color", 0xFFFFD9A0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.LETTERBOX, "Cinema bars", O, "Black movie bars slide in at top and bottom (Breathes: they move in and out).",
        listOf(f("amount", "Bar height", 0f, 0.4f, 0.12f, TrackHint.WIDTH), speed("Breathes", 0, 4, 0)),
        draw { c, p ->
            val fr0 = frame; val bh = fr0.height() * amt * (if (sp == 0) 1f else 0.6f + 0.4f * pulse())
            fill(p, col("color"))
            c.drawRect(fr0.left, fr0.top, fr0.right, fr0.top + bh, p); c.drawRect(fr0.left, fr0.bottom - bh, fr0.right, fr0.bottom, p)
            true
        },
        colors = listOf(col("color", "Bars", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.GLITTER_RAIN, "Glitter rain", O, "Sparkling glitter falling and catching the light.",
        listOf(
            cnt(60, 400), speed("Falls / loop", 1, 6, 1), seed(), size("Flake size", 0.25f),
            ch("shape", "Shape", 0, "Squares", "Stars", "Dots", "Hearts", "Sparkles", "Snowflakes"),
        ),
        draw { c, p ->
            val fr0 = frame; val cc = col("color"); val shape = i("shape"); val path = Path()
            for (k in 0 until i("count")) {
                val y = fr0.top + fr(sp * t + hash(k, 1)) * fr0.height()
                val x = fr0.left + hash(k, 2) * fr0.width()
                val tw = 0.5f + 0.5f * sin(TAU * ((2 + k % 4) * t + hash(k, 3)))
                val s = u * 0.003f * (0.5f + tw * 1.5f) * (p("size") * 4f)
                fill(p, withA(mix(cc, -1, tw * 0.7f), (100 + tw * 155).toInt()))
                if (shape == 0) { c.save(); c.rotate(45f, x, y); c.drawRect(x - s, y - s, x + s, y + s, p); c.restore() }
                else {
                    val mark = intArrayOf(MarkShapes.STAR, MarkShapes.DOT, MarkShapes.HEART, MarkShapes.SPARK, MarkShapes.SNOWFLAKE)[(shape - 1).coerceIn(0, 4)]
                    MarkShapes.path(path, mark, x, y, s * 1.8f); c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Glitter", 0xFFFFC94A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.BALLOONS, "Balloons", O, "Party balloons floating up past the element.",
        listOf(
            cnt(6, 40), size("Balloon size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft(),
            ch("shape", "Shape", 0, "Round", "Hearts", "Stars"),
        ),
        draw { c, p ->
            val fr0 = frame; val s = (0.03f + p("size") * 0.07f) * u
            for (k in 0 until i("count")) {
                val y = fr0.bottom + s * 4f - fr(sp * t + hash(k, 1)) * (fr0.height() + s * 6f)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 0.5f * osc(1, hash(k, 3))
                val own = col("color")
                val cc = if (own ushr 24 == 0) fromHsv(hash(k, 4), 0.75f, 0.95f) else own
                stroke(p, 0xAA555555.toInt(), max(1f, s * 0.04f))
                val path = Path(); path.moveTo(x, y + s * 1.2f)
                path.quadTo(x + s * 0.4f * osc(2, hash(k, 5)), y + s * 2f, x, y + s * 3f); c.drawPath(path, p)
                fill(p, cc)
                when (i("shape")) {
                    1 -> { Shapes.heart(path, x, y, s * 1.2f); c.drawPath(path, p) }
                    2 -> { Shapes.star(path, x, y, s * 1.45f, 5, 0.55f); c.drawPath(path, p) }
                    else -> c.drawOval(x - s, y - s * 1.2f, x + s, y + s * 1.2f, p)
                }
                val t0 = Path(); t0.moveTo(x, y + s * 1.1f); t0.lineTo(x - s * 0.15f, y + s * 1.35f); t0.lineTo(x + s * 0.15f, y + s * 1.35f); t0.close(); c.drawPath(t0, p)
                fill(p, 0x66FFFFFF); c.drawOval(x - s * 0.6f, y - s * 0.85f, x - s * 0.2f, y - s * 0.2f, p)
            }
            true
        },
        colors = listOf(col("color", "Color (see-through = mixed)", 0x00FFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.FIREWORKS, "Fireworks", O, "Bursts of sparks blooming and fading.",
        listOf(
            cnt(4, 24), size("Burst size", 0.5f), speed("Bursts / loop", 1, 4, 1), seed(),
            ch("shape", "Sparks", 0, "Dots", "Stars", "Hearts", "Streaks"), n("sparks", "Sparks per burst", 6, 48, 18, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val fr0 = frame; val r0 = (0.08f + p("size") * 0.25f) * u
            val shape = i("shape"); val own = col("color"); val ns = i("sparks"); val path = Path()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + k / i("count").toFloat())
                val cyc = floor(sp * t + k / i("count").toFloat()).toInt() % sp.coerceAtLeast(1)
                val bx = fr0.left + (0.15f + 0.7f * hash(k, cyc, 1)) * fr0.width(); val by = fr0.top + (0.15f + 0.5f * hash(k, cyc, 2)) * fr0.height()
                val cc = if (own ushr 24 == 0) fromHsv(hash(k, cyc, 3), 0.7f, 1f) else own
                val e = 1f - (1f - q) * (1f - q) * (1f - q)
                val a = cl((1f - q) * 1.5f)
                fill(p, withA(mix(cc, -1, 0.3f), (a * 255).toInt()))
                for (j in 0 until ns) {
                    val an = TAU * j / ns.toFloat() + hash(k, j)
                    val rr = r0 * e * (0.8f + 0.2f * hash(k, j, 9))
                    val x = bx + cos(an) * rr; val y = by + sin(an) * rr + q * q * r0 * 0.4f
                    val dot = u * 0.004f * (0.4f + a)
                    when (shape) {
                        1, 2 -> { MarkShapes.path(path, if (shape == 1) MarkShapes.STAR else MarkShapes.HEART, x, y, dot * 3f); c.drawPath(path, p) }
                        3 -> {
                            stroke(p, withA(mix(cc, -1, 0.3f), (a * 255).toInt()), dot)
                            c.drawLine(bx + (x - bx) * 0.72f, by + (y - by) * 0.72f, x, y, p)
                        }
                        else -> c.drawCircle(x, y, dot, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Color (see-through = mixed)", 0x00FFFFFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        ModType.THUNDER_FLASH, "Thunder flash", O, "Lightning flashes the scene with a jagged bolt.",
        listOf(amount(def = 0.8f), speed("Strikes / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val q = fr(sp * t); val cyc = floor(sp * t).toInt()
            val flash = (if (q < 0.04f) 1f else if (q in 0.08f..0.11f) 0.7f else 0f) * amt
            if (flash <= 0f) return@draw true
            fill(p, withA(0xFFEAF2FF.toInt(), (flash * 110).toInt())); c.drawRect(fr0, p)
            stroke(p, withA(-1, (flash * 255).toInt()), u * 0.008f)
            val path = Path(); var x = fr0.left + (0.2f + 0.6f * hash(cyc, 1)) * fr0.width(); var y = fr0.top
            path.moveTo(x, y)
            var j = 0
            while (y < fr0.top + fr0.height() * 0.8f) { x += (hash(cyc, j, 2) - 0.5f) * u * 0.12f; y += u * (0.04f + 0.05f * hash(cyc, j, 3)); path.lineTo(x, y); j++ }
            c.drawPath(path, p); true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.DRIFTING_CLOUDS, "Drifting clouds", O, "Puffy clouds sailing across in front.",
        listOf(cnt(3, 10), size("Cloud size", 0.5f), speed("Crossings", 1, 4, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val s = (0.06f + p("size") * 0.15f) * u
            for (k in 0 until i("count")) {
                val x = fr0.left - s * 2 + fr(sp * t + hash(k, 1)) * (fr0.width() + s * 4)
                val y = fr0.top + (0.1f + 0.8f * hash(k, 2)) * fr0.height()
                fill(p, withA(col("color"), 220)); cloud(c, p, x, y, s * (0.7f + 0.6f * hash(k, 3)))
            }
            true
        },
        colors = listOf(col("color", "Cloud", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.PAPER_PLANES, "Paper planes", O, "Paper planes gliding by in loops and swoops.",
        listOf(cnt(3, 10), size("Plane size", 0.4f), speed("Flights", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fr0 = frame; val s = (0.02f + p("size") * 0.05f) * u
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = fr0.left - s * 2 + q * (fr0.width() + s * 4)
                val ph = TAU * (2 * q + hash(k, 3))
                val y = fr0.top + (0.2f + 0.6f * hash(k, 2)) * fr0.height() + s * 2f * sin(ph)
                val tilt = Math.toDegrees(kotlin.math.atan2(s * 2f * cos(ph) * TAU * 2f, fr0.width() + s * 4).toDouble()).toFloat()
                c.save(); c.rotate(tilt, x, y)
                val path = Path(); path.moveTo(x + s * 1.5f, y); path.lineTo(x - s, y - s * 0.8f); path.lineTo(x - s * 0.5f, y); path.lineTo(x - s, y + s * 0.5f); path.close()
                fill(p, -1); c.drawPath(path, p); stroke(p, 0xFF8899AA.toInt(), max(1f, s * 0.06f)); c.drawPath(path, p)
                c.drawLine(x + s * 1.5f, y, x - s * 0.5f, y, p)
                c.restore()
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.BUTTERFLIES, "Butterflies", O, "Butterflies fluttering around the element.",
        listOf(cnt(4, 16), size("Butterfly size", 0.4f), speed("Laps", 1, 4, 1), seed()),
        draw { c, p ->
            val s = (0.015f + p("size") * 0.04f) * u
            for (k in 0 until i("count")) {
                val a = TAU * (sp * t * (if (k % 2 == 0) 1 else -1) + hash(k, 1))
                val rr = rad * (0.9f + 0.3f * hash(k, 2)) + s * 2f * osc(3, hash(k, 3))
                val x = cx + cos(a) * rr; val y = cy + sin(a) * rr * 0.8f
                val flap = 0.25f + 0.75f * abs(sin(TAU * (8 * t + hash(k, 4))))
                val cc = fromHsv(hash(k, 5), 0.7f, 1f)
                fill(p, cc)
                c.drawOval(x - s * flap, y - s, x, y, p); c.drawOval(x, y - s, x + s * flap, y, p)
                c.drawOval(x - s * 0.7f * flap, y - s * 0.1f, x, y + s * 0.6f, p); c.drawOval(x, y - s * 0.1f, x + s * 0.7f * flap, y + s * 0.6f, p)
                fill(p, 0xFF332222.toInt()); c.drawRect(x - s * 0.06f, y - s * 0.8f, x + s * 0.06f, y + s * 0.6f, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false, anchor = "Center",
    )
    fx(
        ModType.CODE_RAIN, "Code rain", O, "Falling columns of green glyphs, hacker style.",
        listOf(n("count", "Columns", 4, 60, 20, TrackHint.PLAIN), speed("Falls / loop", 1, 6, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val cols = i("count"); val cw = fr0.width() / cols; val gs = cw * 0.9f
            val cc = col("color"); val glyphs = "01アイウエオカキクケコサシスセソ<>{}=+*"
            val rows = (fr0.height() / gs).toInt() + 1
            p.reset(); p.isAntiAlias = true; p.textSize = gs; p.typeface = android.graphics.Typeface.MONOSPACE; p.textAlign = Paint.Align.CENTER
            for (k in 0 until cols) {
                val head = fr(sp * t + hash(k, 1)) * (rows + 12)
                val x = fr0.left + (k + 0.5f) * cw
                for (r in 0 until rows) {
                    val d = head - r
                    if (d < 0f || d > 12f) continue
                    val g = glyphs[(hash(k, r, (floor(t * 12f).toInt() + r) / 3) * glyphs.length).toInt().coerceIn(0, glyphs.length - 1)]
                    p.color = if (d < 1f) withA(-1, 255) else withA(cc, ((1f - d / 12f) * 255).toInt())
                    c.drawText(g.toString(), x, fr0.top + (r + 1) * gs, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Glyphs", 0xFF35FF6A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        ModType.RAINBOW_ARC, "Rainbow arc", O, "A rainbow arching behind the element (Shimmer: the colors pulse).",
        listOf(f("amount", "Opacity", 0f, 1f, 0.8f), size("Size", 0.6f), speed("Shimmer", 0, 4, 0), lineW(), lineSoft()),
        draw { c, p ->
            val r = rad * (0.8f + p("size") * 0.8f); val bw = r * 0.06f
            val cols = intArrayOf(0xFFFF4040.toInt(), 0xFFFF9A30.toInt(), 0xFFFFE640.toInt(), 0xFF4CD964.toInt(), 0xFF3AA0FF.toInt(), 0xFF7A5CFF.toInt())
            for ((k, cc) in cols.withIndex()) {
                val a = amt * (if (sp == 0) 1f else 0.7f + 0.3f * osc(sp, k / 6f))
                stroke(p, withA(cc, (a * 255).toInt()), bw)
                val rr = r - k * bw
                c.drawArc(cx - rr, cy + r * 0.3f - rr, cx + rr, cy + r * 0.3f + rr, 180f, 180f, false, p)
            }
            true
        },
        blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        ModType.PULSE_RINGS, "Pulse rings", O, "Rings rippling out from the element like a signal.",
        listOf(n("count", "Rings", 1, 6, 3, TrackHint.PLAIN), size("Reach", 0.5f), speed("Pulses", 1, 6, 1), lineW(), lineSoft()),
        draw { c, p ->
            val reach = rad * (1f + p("size") * 1.5f); val cc = col("color"); val nr = i("count")
            for (k in 0 until nr) {
                val q = fr(sp * t + k / nr.toFloat())
                stroke(p, withA(cc, ((1f - q) * 230).toInt()), u * 0.006f * (1f - q * 0.6f))
                c.drawCircle(cx, cy, rad * 0.4f + q * reach, p)
            }
            true
        },
        colors = listOf(col("color", "Rings", 0xFF4DE1FF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        ModType.ATOM_ORBITS, "Atom orbits", O, "Electrons whizzing around the element on tilted orbits.",
        listOf(n("count", "Orbits", 1, 5, 3, TrackHint.PLAIN), size("Orbit size", 0.5f), speed("Laps", 1, 6, 1), lineW(), lineSoft()),
        draw { c, p ->
            val r = rad * (0.8f + p("size") * 0.6f); val cc = col("color"); val no = i("count")
            for (k in 0 until no) {
                val tilt = 180f * k / no
                c.save(); c.rotate(tilt, cx, cy)
                stroke(p, withA(cc, 120), u * 0.004f); c.drawOval(cx - r, cy - r * 0.3f, cx + r, cy + r * 0.3f, p)
                val a = TAU * (sp * t * (k % 2 * 2 - 1) + k / no.toFloat())
                fill(p, cc); c.drawCircle(cx + cos(a) * r, cy + sin(a) * r * 0.3f, u * 0.012f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Orbits", 0xFF63E6FF)), blend = ModBlend.OVER, clip = false, anchor = "Center",
    )
    fx(
        ModType.SHOOTING_STARS, "Shooting stars", O, "Stars streaking across with glowing tails.",
        listOf(cnt(3, 12), ang("angle", "Direction", 30f), speed("Streaks / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val fr0 = frame; val a = Math.toRadians(p("angle").toDouble()); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
            val len = u * 0.2f; val cc = col("color"); val span = fr0.width() + fr0.height()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                if (q > 0.5f) continue
                val e = q * 2f
                val sx = fr0.left + hash(k, 2) * fr0.width() - dx * span * 0.4f; val sy = fr0.top + hash(k, 3) * fr0.height() * 0.6f - dy * span * 0.4f
                val x = sx + dx * span * e; val y = sy + dy * span * e
                p.reset(); p.isAntiAlias = true; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE; p.strokeWidth = u * 0.006f
                p.shader = android.graphics.LinearGradient(x, y, x - dx * len, y - dy * len, cc, withA(cc, 0), Shader.TileMode.CLAMP)
                c.drawLine(x, y, x - dx * len, y - dy * len, p); p.shader = null
                fill(p, -1); c.drawCircle(x, y, u * 0.006f, p)
            }
            true
        },
        colors = listOf(col("color", "Tail", 0xFFFFF2B0)), blend = ModBlend.OVER, clip = false,
    )
}
