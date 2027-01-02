package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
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
    val O = EffectGroup.OVERLAY
    fun cnt(def: Int, max: Int = 80) = n("count", "Amount", 1, max, def, TrackHint.PLAIN)
    fx(
        EffectType.CONFETTI, "Confetti", O, "Colorful paper confetti tumbling down.",
        listOf(
            cnt(40, 300), size("Piece size", 0.3f), speed("Falls / loop", 1, 6, 1), seed(),
            ch("shape", "Shape", 0, "Paper", "Dots", "Stars", "Hearts", "Triangles", "Diamonds", "Snowflakes", "Mixed"),
            ch("dir", "Direction", 0, "Falling", "Rising"),
            f("wind", "Wind", -1f, 1f, 0f), f("sway", "Sway", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), n("spin", "Spin", 0, 4, 1),
        ),
        draw { c, p ->
            val fr0 = frame; val s = (0.006f + p("size") * 0.02f) * u
            val shape = i("shape"); val up = i("dir") == 1; val own = col("color"); val path = Path()
            val wind = p("wind"); val sway = p("sway"); val spins = i("spin")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top - s * 2 + (if (up) 1f - q else q) * (fr0.height() + s * 4)
                val lane = if (wind == 0f) hash(k, 2) else fr(hash(k, 2) + wind * 0.5f * q)
                val x = fr0.left + lane * fr0.width() + s * 3f * osc(1 + k % 3, hash(k, 3)) * sway
                val flip = cos(TAU * ((1 + k % 4) * t + hash(k, 4)))
                fill(p, if (own ushr 24 == 0) fromHsv(hash(k, 5), 0.75f, 1f) else own)
                c.save(); c.rotate(360f * hash(k, 6) + 360f * (k % 3 - 1) * spins * t, x, y)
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
        EffectType.BUBBLES, "Soap bubbles", O, "Shiny bubbles floating up and wobbling.",
        listOf(cnt(14, 50), size("Bubble size", 0.4f), speed("Rises / loop", 1, 6, 1), seed(), lineW(), lineSoft(),
            ch("dir", "Direction", 0, "Rising", "Sinking"), f("sway", "Wobble", 0f, 5f, 1f, TrackHint.PLAIN, "×%.2f")),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.02f + p("size") * 0.06f) * u
            val down = i("dir") == 1; val sway = p("sway"); val own = col("color")
            for (k in 0 until i("count")) {
                val r = s0 * (0.5f + hash(k, 1))
                val q = fr(sp * t + hash(k, 2))
                val y = fr0.bottom + r - (if (down) 1f - q else q) * (fr0.height() + r * 2)
                val x = fr0.left + hash(k, 3) * fr0.width() + r * osc(1 + k % 2, hash(k, 4)) * sway
                val rim = if (A(own) > 0) own else fromHsv(fr(hash(k, 5) + t), 0.4f, 1f, 170)
                stroke(p, rim, max(1f, r * 0.08f)); c.drawCircle(x, y, r, p)
                fill(p, if (A(own) > 0) withA(own, A(own) / 5) else 0x22FFFFFF); c.drawCircle(x, y, r, p)
                fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(x - r * 0.4f, y - r * 0.4f, r * 0.15f, p)
            }
            true
        },
        colors = listOf(col("color", "Bubble color (see-through = iridescent)", 0x00FFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FIREFLIES, "Fireflies", O, "Little glowing bugs drifting and blinking.",
        listOf(cnt(16, 60), size("Glow size", 0.3f), speed("Drift", 1, 4, 1), seed(), f("blink", "Blinking", 0f, 1f, 1f), f("halo", "Halo size", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("range", "Roaming", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        draw { c, p ->
            val fr0 = frame; val s = (0.005f + p("size") * 0.02f) * u; val cc = col("color"); val other = col("color2")
            val blink = p("blink"); val halo = p("halo"); val range = p("range")
            for (k in 0 until i("count")) {
                val x = fr0.left + fr(hash(k, 1) + 0.08f * range * osc(sp, hash(k, 2))) * fr0.width()
                val y = fr0.top + fr(hash(k, 3) + 0.06f * range * osc(sp + 1, hash(k, 4))) * fr0.height()
                val wave = 0.5f + 0.5f * sin(TAU * ((1 + k % 3) * t + hash(k, 5)))
                val b = if (blink == 1f) wave else 1f - blink * (1f - wave)
                if (b < 0.1f) continue
                val glow = if (A(other) > 0 && k % 2 == 1) other else cc
                if (halo > 0f) {
                    p.reset(); p.isAntiAlias = true
                    p.shader = RadialGradient(x, y, s * 4f * halo, intArrayOf(withA(glow, (b * 200).toInt()), withA(glow, 0)), null, Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, s * 4f * halo, p); p.shader = null
                }
                fill(p, withA(mix(glow, -1, 0.6f), (b * 255).toInt())); c.drawCircle(x, y, s, p)
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFFD4FF4A), col("color2", "Every other one (see-through = same)", 0x00FF9A30)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.EMBERS, "Embers", O, "Glowing embers rising and flickering out, from their hot color to their cooling one.",
        listOf(cnt(30, 100), size("Ember size", 0.3f), speed("Rises / loop", 1, 6, 1), seed(), f("wind", "Wind", -1f, 1f, 0f), f("sway", "Swirl", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"),
            f("streak", "Streaks", 0f, 1f, 0f, TrackHint.HEIGHT), f("reach", "Rise height", 0.2f, 1f, 1f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fr0 = frame; val s = (0.003f + p("size") * 0.01f) * u
            val hot = col("hot"); val cool = col("cool")
            val wind = p("wind"); val sway = p("sway"); val streak = p("streak"); val reach = p("reach")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.bottom - q * fr0.height() * reach
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 6f * osc(2, hash(k, 3)) * sway + q * s * 10f * (hash(k, 4) - 0.5f) + wind * q * fr0.width() * 0.4f
                val life = sin(PIF * q)
                // the color's own alpha counts too (a see-through color = fainter embers)
                val cc = mix(hot, cool, q)
                fill(p, withA(cc, (life * (cc ushr 24)).toInt()))
                c.drawCircle(x, y, s * (0.6f + life), p)
                if (streak > 0f) {
                    stroke(p, withA(cc, (life * (cc ushr 24) * 0.6f).toInt()), s * (0.6f + life))
                    val len = s * 10f * streak
                    c.drawLine(x, y, x - wind * len, y + len, p)
                }
            }
            true
        },
        colors = listOf(col("hot", "Hot", 0xFFFFD050), col("cool", "Cooling", 0xFFFF3010)),
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.DUST_MOTES, "Dust in the light", O, "Tiny specks floating slowly in a sunbeam.",
        listOf(cnt(50, 400), speed("Drift", 1, 4, 1), seed(), size("Speck size", 0.25f), f("range", "Drift distance", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"),
            ch("shape", "Specks", 0, "Dots", "Sparkles", "Hairs")),
        draw { c, p ->
            val fr0 = frame; val range = p("range"); val shape = i("shape"); val path = Path()
            for (k in 0 until i("count")) {
                val x = fr0.left + fr(hash(k, 1) + 0.04f * range * osc(sp, hash(k, 2))) * fr0.width()
                val y = fr0.top + fr(hash(k, 3) + 0.05f * range * osc(sp, hash(k, 4) + 0.25f)) * fr0.height()
                val b = 0.4f + 0.6f * (0.5f + 0.5f * osc(1 + k % 3, hash(k, 5)))
                val r = u * 0.0025f * (1f + hash(k, 7)) * (p("size") * 4f)
                val cc = withA(col("color"), (b * 200).toInt())
                when (shape) {
                    1 -> { fill(p, cc); MarkShapes.path(path, MarkShapes.SPARK, x, y, r * 2.2f); c.drawPath(path, p) }
                    2 -> {
                        stroke(p, cc, r * 0.5f)
                        val a = TAU * hash(k, 8)
                        c.drawLine(x - cos(a) * r * 2f, y - sin(a) * r * 2f, x + cos(a) * r * 2f, y + sin(a) * r * 2f, p)
                    }
                    else -> { fill(p, cc); c.drawCircle(x, y, r, p) }
                }
            }
            true
        },
        colors = listOf(col("color", "Specks", 0xFFFFF4D6)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LENS_DROPS, "Raindrops on lens", O, "Drops of water on the glass, running down now and then.",
        listOf(cnt(12, 40), size("Drop size", 0.4f), speed("Runs / loop", 1, 4, 1), seed(), lineW(), lineSoft(),
            f("running", "Share that run", 0f, 1f, 0.34f), f("trail", "Trail length", 0f, 1.6f, 1f, TrackHint.HEIGHT, "×%.2f"), f("long", "Drop stretch", 0.5f, 2.5f, 1f, TrackHint.HEIGHT, "×%.2f")),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.01f + p("size") * 0.04f) * u
            val share = p("running"); val trail = p("trail"); val long = p("long"); val tint = col("color")
            for (k in 0 until i("count")) {
                val r = s0 * (0.4f + hash(k, 1))
                // as added every third drop runs; another share picks them by chance
                val run = if (share == 0.34f) k % 3 == 0 else hash(k, 5) < share
                val q = if (run) fr(sp * t + hash(k, 2)) else 0f
                val x = fr0.left + hash(k, 3) * fr0.width()
                val y = fr0.top + fr(hash(k, 4) + q * q) * fr0.height()
                if (run && q > 0.05f && trail > 0f && !ownTrail(c, 8, r, 0xA0FFFFFF.toInt()) { f, o -> o.set(x, y - q * q * fr0.height() * 0.6f * trail * f) }) { stroke(p, 0x40FFFFFF, r * 0.6f); c.drawLine(x, y - q * q * fr0.height() * 0.6f * trail, x, y, p) }
                fill(p, tint)
                if (long == 1f) c.drawCircle(x, y, r, p) else c.drawOval(x - r, y - r * long, x + r, y + r * long, p)
                stroke(p, 0x70FFFFFF, max(1f, r * 0.12f)); c.drawArc(x - r, y - r * long, x + r, y + r * long, 20f, 120f, false, p)
                fill(p, 0xDDFFFFFF.toInt()); c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.18f, p)
            }
            true
        },
        colors = listOf(col("color", "Water tint", 0x30A8D8FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BOKEH_LIGHTS, "Bokeh lights", O, "Soft out-of-focus light circles drifting and breathing.",
        listOf(cnt(12, 40), size("Circle size", 0.5f), speed("Drift", 1, 4, 1), b("rainbow", "Colorful", true), seed(), lineW(), lineSoft(),
            ch("shape", "Shape", 0, "Circles", "Hexagons", "Hearts", "Stars", "Diamonds"), ang("turn", "Turn", 0f), f("fill", "Fill", 0f, 2f, 1f, TrackHint.OPACITY, "×%.2f")),
        draw { c, p ->
            val fr0 = frame; val s0 = (0.03f + p("size") * 0.1f) * u; val cc = col("color"); val rb = p("rainbow") > 0.5f
            val shape = i("shape"); val turn = p("turn"); val solid = p("fill"); val path = Path()
            for (k in 0 until i("count")) {
                val r = s0 * (0.5f + hash(k, 1))
                val x = fr0.left + fr(hash(k, 2) + 0.05f * osc(sp, hash(k, 3))) * fr0.width()
                val y = fr0.top + fr(hash(k, 4) + 0.05f * osc(sp, hash(k, 5) + 0.3f)) * fr0.height()
                val b = 0.35f + 0.35f * osc(1 + k % 2, hash(k, 6))
                val col0 = if (rb) fromHsv(hash(k, 7), 0.6f, 1f) else cc
                if (shape != 0) {
                    path.reset()
                    when (shape) {
                        1 -> Shapes.star(path, x, y, r * 1.1f, 6, 0.866f)
                        2 -> Shapes.heart(path, x, y, r)
                        3 -> Shapes.star(path, x, y, r * 1.3f)
                        else -> Shapes.star(path, x, y, r * 1.3f, 4, 0.55f)
                    }
                }
                c.save()
                if (turn != 0f) c.rotate(turn, x, y)
                fill(p, withA(col0, (b * 150 * solid).toInt()))
                if (shape == 0) c.drawCircle(x, y, r, p) else c.drawPath(path, p)
                stroke(p, withA(col0, (b * 200).toInt()), r * 0.06f)
                if (shape == 0) c.drawCircle(x, y, r, p) else c.drawPath(path, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Light color", 0xFFFFD9A0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.LETTERBOX, "Cinema bars", O, "Black movie bars slide in at top and bottom (Breathes: they move in and out).",
        listOf(f("amount", "Bar height", 0f, 0.4f, 0.12f, TrackHint.WIDTH), speed("Breathes", 0, 4, 0),
            ch("sides", "Bars", 0, "Top and bottom", "Left and right", "All around", "Top only", "Bottom only"), f("soft", "Soft edge", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        draw { c, p ->
            val fr0 = frame
            val sides = i("sides"); val soft = p("soft"); val cc = col("color")
            val k = if (sp == 0) 1f else 0.6f + 0.4f * pulse()
            val bh = fr0.height() * amt * k; val bw = fr0.width() * amt * k
            // a bar from the frame's edge (x0, y0)-(x1, y1) fading out toward (fx, fy)
            fun bar(l: Float, top: Float, r: Float, bottom: Float, x0: Float, y0: Float, fx: Float, fy: Float) {
                fill(p, cc)
                if (soft > 0f) p.shader = android.graphics.LinearGradient(x0, y0, fx, fy, intArrayOf(cc, cc, withA(cc, 0)), floatArrayOf(0f, 1f - soft * 0.999f, 1f), Shader.TileMode.CLAMP)
                c.drawRect(l, top, r, bottom, p); p.shader = null
            }
            if (sides == 0 || sides == 2 || sides == 3) bar(fr0.left, fr0.top, fr0.right, fr0.top + bh, fr0.left, fr0.top, fr0.left, fr0.top + bh)
            if (sides == 0 || sides == 2 || sides == 4) bar(fr0.left, fr0.bottom - bh, fr0.right, fr0.bottom, fr0.left, fr0.bottom, fr0.left, fr0.bottom - bh)
            if (sides == 1 || sides == 2) {
                bar(fr0.left, fr0.top, fr0.left + bw, fr0.bottom, fr0.left, fr0.top, fr0.left + bw, fr0.top)
                bar(fr0.right - bw, fr0.top, fr0.right, fr0.bottom, fr0.right, fr0.top, fr0.right - bw, fr0.top)
            }
            true
        },
        colors = listOf(col("color", "Bars", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.GLITTER_RAIN, "Glitter rain", O, "Sparkling glitter falling and catching the light.",
        listOf(
            cnt(60, 400), speed("Falls / loop", 1, 6, 1), seed(), size("Flake size", 0.25f),
            ch("shape", "Shape", 0, "Squares", "Stars", "Dots", "Hearts", "Sparkles", "Snowflakes"),
            ch("dir", "Direction", 0, "Falling", "Rising"), f("wind", "Wind", -1f, 1f, 0f), b("rainbow", "Colorful", false),
        ),
        draw { c, p ->
            val fr0 = frame; val cc = col("color"); val shape = i("shape"); val path = Path()
            val up = i("dir") == 1; val wind = p("wind"); val rainbow = p("rainbow") > 0.5f
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val y = fr0.top + (if (up) 1f - q else q) * fr0.height()
                val x = fr0.left + (if (wind == 0f) hash(k, 2) else fr(hash(k, 2) + wind * 0.5f * q)) * fr0.width()
                val tw = 0.5f + 0.5f * sin(TAU * ((2 + k % 4) * t + hash(k, 3)))
                val s = u * 0.003f * (0.5f + tw * 1.5f) * (p("size") * 4f)
                fill(p, withA(mix(if (rainbow) fromHsv(hash(k, 4), 0.7f, 1f) else cc, -1, tw * 0.7f), (100 + tw * 155).toInt()))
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
        EffectType.BALLOONS, "Balloons", O, "Party balloons floating up past the element.",
        listOf(
            cnt(6, 40), size("Balloon size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft(),
            ch("shape", "Shape", 0, "Round", "Hearts", "Stars"),
            f("sway", "Sway", 0f, 5f, 1f, TrackHint.PLAIN, "×%.2f"), f("string", "String length", 0f, 3f, 1f, TrackHint.HEIGHT, "×%.2f"),
        ),
        draw { c, p ->
            val fr0 = frame; val s = (0.03f + p("size") * 0.07f) * u
            for (k in 0 until i("count")) {
                val y = fr0.bottom + s * 4f - fr(sp * t + hash(k, 1)) * (fr0.height() + s * 6f)
                val x = fr0.left + hash(k, 2) * fr0.width() + s * 0.5f * osc(1, hash(k, 3)) * p("sway")
                val own = col("color")
                val cc = if (own ushr 24 == 0) fromHsv(hash(k, 4), 0.75f, 0.95f) else own
                stroke(p, 0xAA555555.toInt(), max(1f, s * 0.04f))
                val path = Path(); path.moveTo(x, y + s * 1.2f)
                val long = p("string")
                path.quadTo(x + s * 0.4f * osc(2, hash(k, 5)), y + s * (1.2f + 0.8f * long), x, y + s * (1.2f + 1.8f * long))
                if (long > 0f) c.drawPath(path, p)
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
        EffectType.FIREWORKS, "Fireworks", O, "Bursts of sparks blooming and fading.",
        listOf(
            cnt(4, 24), size("Burst size", 0.5f), speed("Bursts / loop", 1, 4, 1), seed(),
            ch("shape", "Sparks", 0, "Dots", "Stars", "Hearts", "Streaks"), n("sparks", "Sparks per burst", 6, 48, 18, TrackHint.PLAIN),
            ch("pattern", "Burst shape", 0, "Ring", "Filled ball", "Two rings", "Heart", "Star"), f("gravity", "Gravity", -1f, 2f, 0.4f), f("spark", "Spark size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val fr0 = frame; val r0 = (0.08f + p("size") * 0.25f) * u
            val shape = i("shape"); val own = col("color"); val ns = i("sparks"); val path = Path()
            val pattern = i("pattern"); val gravity = p("gravity"); val big = p("spark")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + k / i("count").toFloat())
                val cyc = floor(sp * t + k / i("count").toFloat()).toInt() % sp.coerceAtLeast(1)
                val bx = fr0.left + (0.15f + 0.7f * hash(k, cyc, 1)) * fr0.width(); val by = fr0.top + (0.15f + 0.5f * hash(k, cyc, 2)) * fr0.height()
                val cc = if (own ushr 24 == 0) fromHsv(hash(k, cyc, 3), 0.7f, 1f) else own
                val e = 1f - (1f - q) * (1f - q) * (1f - q)
                val a = cl((1f - q) * 1.5f)
                fill(p, withA(mix(cc, -1, 0.3f), (a * 255).toInt()))
                for (j in 0 until ns) {
                    var an = TAU * j / ns.toFloat() + hash(k, j)
                    var rr = r0 * e * (0.8f + 0.2f * hash(k, j, 9))
                    var ux = cos(an); var uy = sin(an)
                    when (pattern) {
                        1 -> rr = r0 * e * sqrt(hash(k, j, 9))
                        2 -> if (j % 2 == 0) rr *= 0.55f
                        3 -> {
                            // the classic heart curve, evenly spread
                            an = TAU * j / ns.toFloat()
                            val s3 = sin(an)
                            ux = s3 * s3 * s3
                            uy = -(13f * cos(an) - 5f * cos(2 * an) - 2f * cos(3 * an) - cos(4 * an)) / 16f
                        }
                        4 -> {
                            an = TAU * j / ns.toFloat()
                            val tip = abs((an / TAU * 5f) % 1f - 0.5f) * 2f
                            rr = r0 * e * (0.45f + 0.75f * tip)
                            ux = sin(an); uy = -cos(an)
                        }
                    }
                    val x = bx + ux * rr; val y = by + uy * rr + q * q * r0 * gravity
                    val dot = u * 0.004f * (0.4f + a) * big
                    ownTrail(c, 6, dot * 2.5f, p.color) { f, o -> o.set(bx + (x - bx) * (1f - 0.45f * f), by + (y - by) * (1f - 0.45f * f)) }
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
        EffectType.THUNDER_FLASH, "Thunder flash", O, "Lightning flashes the scene with a jagged bolt.",
        listOf(amount(def = 0.8f), speed("Strikes / loop", 1, 4, 1), seed(), n("bolts", "Bolts", 1, 5, 1, TrackHint.PLAIN),
            f("jag", "Jaggedness", 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), f("lineW", "Line thickness", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("lineSoft", "Line softness", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        draw { c, p ->
            val fr0 = frame; val q = fr(sp * t); val cyc = floor(sp * t).toInt()
            val flash = (if (q < 0.04f) 1f else if (q in 0.08f..0.11f) 0.7f else 0f) * amt
            if (flash <= 0f) return@draw true
            fill(p, withA(col("sky"), (flash * 110).toInt())); c.drawRect(fr0, p)
            stroke(p, withA(col("color"), (flash * 255).toInt()), u * 0.008f)
            val jag = p("jag")
            for (bolt in 0 until i("bolts")) {
                // the first bolt as ever, the others from their own places
                val id = cyc + bolt * 101
                val path = Path(); var x = fr0.left + (0.2f + 0.6f * hash(id, 1)) * fr0.width(); var y = fr0.top
                path.moveTo(x, y)
                var j = 0
                while (y < fr0.top + fr0.height() * 0.8f) { x += (hash(id, j, 2) - 0.5f) * u * 0.12f * jag; y += u * (0.04f + 0.05f * hash(id, j, 3)); path.lineTo(x, y); j++ }
                c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Bolt", 0xFFFFFFFF), col("sky", "Flash", 0xFFEAF2FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DRIFTING_CLOUDS, "Drifting clouds", O, "Puffy clouds sailing across in front.",
        listOf(cnt(3, 10), size("Cloud size", 0.5f), speed("Crossings", 1, 4, 1), seed(), ch("dir", "Direction", 0, "To the right", "To the left"),
            f("height", "Where", -0.5f, 0.5f, 0f, TrackHint.HEIGHT), f("opacity", "Cloud thickness", 0.1f, 1f, 0.86f, TrackHint.OPACITY), f("bob", "Bobbing", 0f, 1f, 0f)),
        draw { c, p ->
            val fr0 = frame; val s = (0.06f + p("size") * 0.15f) * u
            val left = i("dir") == 1; val up = p("height"); val bob = p("bob"); val thick = (p("opacity") * 255f + 0.5f).toInt()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = fr0.left - s * 2 + (if (left) 1f - q else q) * (fr0.width() + s * 4)
                var y = fr0.top + (0.1f + 0.8f * hash(k, 2) + up) * fr0.height()
                if (bob > 0f) y += s * bob * osc(sp, hash(k, 4))
                fill(p, withA(col("color"), thick)); cloud(c, p, x, y, s * (0.7f + 0.6f * hash(k, 3)))
            }
            true
        },
        colors = listOf(col("color", "Cloud", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PAPER_PLANES, "Paper planes", O, "Paper planes gliding by in loops and swoops.",
        listOf(cnt(3, 10), size("Plane size", 0.4f), speed("Flights", 1, 4, 1), seed(), lineW(), lineSoft(),
            ch("dir", "Direction", 0, "To the right", "To the left"), f("swoop", "Swoop", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.2f"), f("trail", "Flight trail", 0f, 1f, 0f)),
        draw { c, p ->
            val fr0 = frame; val s = (0.02f + p("size") * 0.05f) * u
            val left = i("dir") == 1; val swoop = p("swoop"); val trail = if (trailPicked && p("trail") == 0f) 0.5f else p("trail")
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x = fr0.left - s * 2 + (if (left) 1f - q else q) * (fr0.width() + s * 4)
                val ph = TAU * (2 * q + hash(k, 3))
                val y = fr0.top + (0.2f + 0.6f * hash(k, 2)) * fr0.height() + s * 2f * swoop * sin(ph)
                if (trail > 0f && !ownTrail(c, 24, s * 0.6f, 0xE0FFFFFF.toInt()) { f, o ->
                        val back = q - f * trail * 0.3f
                        o.set(fr0.left - s * 2 + (if (left) 1f - back else back) * (fr0.width() + s * 4), fr0.top + (0.2f + 0.6f * hash(k, 2)) * fr0.height() + s * 2f * swoop * sin(TAU * (2 * back + hash(k, 3))))
                    }) {
                    // dashes where the plane has just been
                    stroke(p, 0xB0FFFFFF.toInt(), max(1f, s * 0.08f))
                    for (j in 1..(trail * 10f).toInt()) {
                        val back = q - j * 0.025f
                        if (back < 0f) break
                        val tx = fr0.left - s * 2 + (if (left) 1f - back else back) * (fr0.width() + s * 4)
                        val ty = fr0.top + (0.2f + 0.6f * hash(k, 2)) * fr0.height() + s * 2f * swoop * sin(TAU * (2 * back + hash(k, 3)))
                        c.drawPoint(tx, ty, p)
                    }
                }
                val tilt = Math.toDegrees(kotlin.math.atan2(s * 2f * swoop * cos(ph) * TAU * 2f, fr0.width() + s * 4).toDouble()).toFloat()
                c.save()
                if (left) c.scale(-1f, 1f, x, y)
                c.rotate(tilt, x, y)
                val path = Path(); path.moveTo(x + s * 1.5f, y); path.lineTo(x - s, y - s * 0.8f); path.lineTo(x - s * 0.5f, y); path.lineTo(x - s, y + s * 0.5f); path.close()
                fill(p, col("color")); c.drawPath(path, p); stroke(p, col("edge"), max(1f, s * 0.06f)); c.drawPath(path, p)
                c.drawLine(x + s * 1.5f, y, x - s * 0.5f, y, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Paper", 0xFFFFFFFF), col("edge", "Folds", 0xFF8899AA)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BUTTERFLIES, "Butterflies", O, "Butterflies fluttering around the element.",
        listOf(cnt(4, 16), size("Butterfly size", 0.4f), speed("Laps", 1, 4, 1), seed(), n("flaps", "Wing beats / loop", 1, 24, 8),
            f("orbit", "Circle size", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("flat", "Circle shape (flat to tall)", 0.1f, 1.5f, 0.8f, TrackHint.HEIGHT)),
        draw { c, p ->
            val s = (0.015f + p("size") * 0.04f) * u
            val flaps = i("flaps"); val wide = p("orbit"); val flat = p("flat"); val own = col("color")
            for (k in 0 until i("count")) {
                val a = TAU * (sp * t * (if (k % 2 == 0) 1 else -1) + hash(k, 1))
                val rr = rad * (0.9f + 0.3f * hash(k, 2)) * wide + s * 2f * osc(3, hash(k, 3))
                val x = cx + cos(a) * rr; val y = cy + sin(a) * rr * flat
                val flap = 0.25f + 0.75f * abs(sin(TAU * (flaps * t + hash(k, 4))))
                val cc = if (A(own) > 0) own else fromHsv(hash(k, 5), 0.7f, 1f)
                fill(p, cc)
                c.drawOval(x - s * flap, y - s, x, y, p); c.drawOval(x, y - s, x + s * flap, y, p)
                c.drawOval(x - s * 0.7f * flap, y - s * 0.1f, x, y + s * 0.6f, p); c.drawOval(x, y - s * 0.1f, x + s * 0.7f * flap, y + s * 0.6f, p)
                fill(p, 0xFF332222.toInt()); c.drawRect(x - s * 0.06f, y - s * 0.8f, x + s * 0.06f, y + s * 0.6f, p)
            }
            true
        },
        colors = listOf(col("color", "Wings (see-through = mixed)", 0x00FF8A30)), blend = ModBlend.OVER, clip = false, anchor = "Center",
    )
    fx(
        EffectType.CODE_RAIN, "Code rain", O, "Falling columns of green glyphs, hacker style.",
        listOf(n("count", "Columns", 4, 60, 20, TrackHint.PLAIN), speed("Falls / loop", 1, 6, 1), seed(),
            ch("glyphs", "Glyphs", 0, "Katakana and code", "Ones and zeros", "Digits", "Letters", "Card suits"),
            n("tail", "Tail length", 2, 30, 12, TrackHint.HEIGHT), ch("dir", "Direction", 0, "Falling", "Rising")),
        draw { c, p ->
            val fr0 = frame; val cols = i("count"); val cw = fr0.width() / cols; val gs = cw * 0.9f
            val cc = col("color"); val head0 = col("head"); val tail = i("tail"); val up = i("dir") == 1
            val glyphs = when (i("glyphs")) {
                1 -> "01"
                2 -> "0123456789"
                3 -> "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
                4 -> "♠♥♦♣★☆"
                else -> "01アイウエオカキクケコサシスセソ<>{}=+*"
            }
            val rows = (fr0.height() / gs).toInt() + 1
            p.reset(); p.isAntiAlias = true; p.textSize = gs; p.typeface = android.graphics.Typeface.MONOSPACE; p.textAlign = Paint.Align.CENTER
            for (k in 0 until cols) {
                val head = fr(sp * t + hash(k, 1)) * (rows + tail)
                val x = fr0.left + (k + 0.5f) * cw
                for (r in 0 until rows) {
                    val d = head - r
                    if (d < 0f || d > tail) continue
                    // each glyph changes 4 times a loop, a third of them at a time, and ends on its first
                    val turn = (floor(t * 12f).toInt() + r % 3) / 3 % 4
                    val g = glyphs[(hash(k, r, r / 3 + turn) * glyphs.length).toInt().coerceIn(0, glyphs.length - 1)]
                    p.color = if (d < 1f) withA(head0, 255) else withA(cc, ((1f - d / tail) * 255).toInt())
                    c.drawText(g.toString(), x, fr0.top + (if (up) rows - r else r + 1) * gs, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Glyphs", 0xFF35FF6A), col("head", "Leading glyph", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RAINBOW_ARC, "Rainbow arc", O, "A rainbow arching behind the element (Shimmer: the colors pulse).",
        listOf(f("amount", "Opacity", 0f, 1f, 0.8f), size("Size", 0.6f), speed("Shimmer", 0, 4, 0), lineW(), lineSoft(), f("sweep", "Arc", 60f, 360f, 180f, TrackHint.ANGLE, "%.0f°"), ang("turn", "Turn", 0f),
            ch("palette", "Colors", 0, "Rainbow", "Pastel", "Sunset", "My color's shades"), f("gap", "Gaps", 0f, 2f, 0f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = rad * (0.8f + p("size") * 0.8f); val bw = r * 0.06f
            val sweep = p("sweep"); val turn = p("turn"); val gap = 1f + p("gap")
            val own = col("color")
            val cols = if (i("palette") == 3) IntArray(6) { mix(mix(own, -1, 0.7f), own, it / 5f) } else arcColors(i("palette"))

            for ((k, cc) in cols.withIndex()) {
                val a = amt * (if (sp == 0) 1f else 0.7f + 0.3f * osc(sp, k / 6f))
                stroke(p, withA(cc, (a * 255).toInt()), bw)
                val rr = r - k * bw * gap
                c.save()
                if (turn != 0f) c.rotate(turn, cx, cy)
                if (sweep >= 360f) c.drawCircle(cx, cy + r * 0.3f, rr, p)
                else c.drawArc(cx - rr, cy + r * 0.3f - rr, cx + rr, cy + r * 0.3f + rr, 270f - sweep / 2f, sweep, false, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "My color", 0xFF4DA6FF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        EffectType.PULSE_RINGS, "Pulse rings", O, "Rings rippling out from the element like a signal.",
        listOf(n("count", "Rings", 1, 6, 3, TrackHint.PLAIN), size("Reach", 0.5f), speed("Pulses", 1, 6, 1), lineW(), lineSoft(), ch("shape", "Shape", 0, "Circles", "Squares", "Diamonds", "Hexagons", "Hearts", "Stars"),
            ch("dir", "Direction", 0, "Outward", "Inward"), ang("turn", "Turn", 0f)),
        draw { c, p ->
            val reach = rad * (1f + p("size") * 1.5f); val cc = col("color"); val nr = i("count")
            val shape = i("shape"); val inward = i("dir") == 1; val turn = p("turn"); val outer = col("color2"); val path = Path()
            for (k in 0 until nr) {
                var q = fr(sp * t + k / nr.toFloat())
                if (inward) q = 1f - q
                val ink = if (A(outer) > 0) mix(cc, outer, q) else cc
                stroke(p, withA(ink, ((1f - q) * 230).toInt()), u * 0.006f * (1f - q * 0.6f))
                val r = rad * 0.4f + q * reach
                c.save()
                if (turn != 0f) c.rotate(turn, cx, cy)
                if (shape == 0) c.drawCircle(cx, cy, r, p)
                else {
                    path.reset()
                    when (shape) {
                        1 -> path.addRect(cx - r, cy - r, cx + r, cy + r, Path.Direction.CW)
                        2 -> Shapes.star(path, cx, cy, r * 1.3f, 4, 0.707f)
                        3 -> Shapes.star(path, cx, cy, r * 1.1f, 6, 0.866f)
                        4 -> Shapes.heart(path, cx, cy, r)
                        else -> Shapes.star(path, cx, cy, r * 1.35f)
                    }
                    c.drawPath(path, p)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Rings", 0xFF4DE1FF), col("color2", "Fades to (see-through = off)", 0x00FF3EA5)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        EffectType.ATOM_ORBITS, "Atom orbits", O, "Electrons whizzing around the element on tilted orbits.",
        listOf(n("count", "Orbits", 1, 5, 3, TrackHint.PLAIN), size("Orbit size", 0.5f), speed("Laps", 1, 6, 1), lineW(), lineSoft(), f("flat", "Orbit roundness", 0.05f, 1f, 0.3f, TrackHint.HEIGHT), ang("turn", "Turn", 0f),
            n("electrons", "Electrons per orbit", 1, 6, 1, TrackHint.PLAIN), f("dot", "Electron size", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        draw { c, p ->
            val r = rad * (0.8f + p("size") * 0.6f); val cc = col("color"); val no = i("count")
            val flat = p("flat"); val turn = p("turn"); val ne = i("electrons"); val dot = p("dot"); val ball = col("color2")
            for (k in 0 until no) {
                val tilt = 180f * k / no + turn
                c.save(); c.rotate(tilt, cx, cy)
                stroke(p, withA(cc, 120), u * 0.004f); c.drawOval(cx - r, cy - r * flat, cx + r, cy + r * flat, p)
                for (e in 0 until ne) {
                    val a = TAU * (sp * t * (k % 2 * 2 - 1) + k / no.toFloat() + e / ne.toFloat())
                    fill(p, if (A(ball) > 0) ball else cc); c.drawCircle(cx + cos(a) * r, cy + sin(a) * r * flat, u * 0.012f * dot, p)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Orbits", 0xFF63E6FF), col("color2", "Electrons (see-through = same)", 0x00FFE14D)), blend = ModBlend.OVER, clip = false, anchor = "Center",
    )
    fx(
        EffectType.SHOOTING_STARS, "Shooting stars", O, "Stars streaking across with glowing tails.",
        listOf(cnt(3, 12), ang("angle", "Direction", 30f), speed("Streaks / loop", 1, 4, 1), seed(), f("length", "Tail length", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("thick", "Thickness", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"),
            ch("head", "Head", 0, "Dot", "Star", "Sparkle", "Heart")),
        draw { c, p ->
            val fr0 = frame; val a = Math.toRadians(p("angle").toDouble()); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
            val thick = p("thick"); val head = i("head"); val path = Path()
            val len = u * 0.2f * p("length"); val cc = col("color"); val span = fr0.width() + fr0.height()
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                if (q > 0.5f) continue
                val e = q * 2f
                val sx = fr0.left + hash(k, 2) * fr0.width() - dx * span * 0.4f; val sy = fr0.top + hash(k, 3) * fr0.height() * 0.6f - dy * span * 0.4f
                val x = sx + dx * span * e; val y = sy + dy * span * e
                if (!ownTrail(c, 6, u * 0.016f * thick, cc) { f, o -> o.set(x - dx * len * f, y - dy * len * f) }) {
                p.reset(); p.isAntiAlias = true; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE; p.strokeWidth = u * 0.006f * thick
                p.shader = android.graphics.LinearGradient(x, y, x - dx * len, y - dy * len, cc, withA(cc, 0), Shader.TileMode.CLAMP)
                c.drawLine(x, y, x - dx * len, y - dy * len, p); p.shader = null
                }
                fill(p, col("color2"))
                if (head == 0) c.drawCircle(x, y, u * 0.006f * thick, p)
                else {
                    MarkShapes.path(path, when (head) { 1 -> MarkShapes.STAR; 2 -> MarkShapes.SPARK; else -> MarkShapes.HEART }, x, y, u * 0.018f * thick)
                    c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Tail", 0xFFFFF2B0), col("color2", "Head", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
}

/** The colors of the Rainbow arc, outside in, per "Colors" (without "My color's shades"). */
internal fun arcColors(palette: Int): IntArray = when (palette) {
    1 -> intArrayOf(0xFFFFB3BA.toInt(), 0xFFFFDFBA.toInt(), 0xFFFFF6BA.toInt(), 0xFFBAFFC9.toInt(), 0xFFBAE1FF.toInt(), 0xFFD5BAFF.toInt())
    2 -> intArrayOf(0xFFFFE08A.toInt(), 0xFFFFB04A.toInt(), 0xFFFF7A45.toInt(), 0xFFF0486A.toInt(), 0xFFB13A8C.toInt(), 0xFF5B2A86.toInt())
    else -> intArrayOf(0xFFFF4040.toInt(), 0xFFFF9A30.toInt(), 0xFFFFE640.toInt(), 0xFF4CD964.toInt(), 0xFF3AA0FF.toInt(), 0xFF7A5CFF.toInt())
}
