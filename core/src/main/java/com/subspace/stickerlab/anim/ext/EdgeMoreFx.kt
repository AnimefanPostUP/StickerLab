package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Ten more effects that run along the element's traced contour ([Contours]): toy train, fairy lights,
 * measuring tape, 35mm filmstrip, thorny briar, piano keyboard, jeweled bezel, tassel fringe, campfire
 * ring and 3D double helix. Every distance and size scales with [size4], and every motion repeats an
 * integer number of units or cycles per loop so frame t=0 and t=1 match seamlessly.
 */

private fun GenReg.moreEdgeTail(away: Float, soft: Float, behind: Boolean) = listOf(
    f("away", "Distance", -1f, 1f, away, TrackHint.WIDTH),
    f("smooth", "Rounded off", 0f, 1f, soft, TrackHint.SOFTNESS),
    b("holes", "Around holes too", true),
    ch("layer", "Drawn", if (behind) 1 else 0, "In front", "Behind the element"),
)

private fun GenReg.moreEdge(
    type: EffectType, label: String, about: String, params: List<ParamSpec>, colors: List<ColorSpec>,
    away: Float = 0.1f, soft: Float = 0.18f, behind: Boolean = false,
    lies: Gx.() -> Float = { 0f }, f: Gx.(c: Canvas, p: Paint, l: Contour, index: Int) -> Unit,
) = fx(
    type, label, EffectGroup.LIGHT, about, params + moreEdgeTail(away, soft, behind),
    draw { c, p ->
        val e = size4
        val all = contours(lies() + p("away") * 0.2f * e, p("smooth") * 0.12f * e, i("holes") == 1)
        all.forEachIndexed { i, l -> f(c, p, l, i) }
        if (i("layer") == 1 && all.isNotEmpty()) ctx.layer.draw(c, 0f, 0f, null)
        all.isNotEmpty()
    },
    colors = colors, blend = ModBlend.OVER, clip = false,
)

private fun degMore(o: FloatArray) = atan2(o[3], o[2]) * 180f / PI.toFloat()

private inline fun atMore(c: Canvas, l: Contour, d: Float, o: FloatArray, turned: Boolean = true, f: () -> Unit) {
    l.at(d, o)
    val sv = c.save(); c.translate(o[0], o[1]); if (turned) c.rotate(degMore(o))
    f(); c.restoreToCount(sv)
}

private val MORE_COLORED = arrayOf("One color", "Two in turn", "First to second", "Rainbow")

private fun Gx.moreTone(kind: Int, q: Int, f: Float): Int = when (kind) {
    1 -> if (q % 2 == 0) col("color") else col("color2")
    2 -> mix(col("color"), col("color2"), 0.5f - 0.5f * cos(TAU * f))
    3 -> fromHsv(fr(f), 0.78f, 1f, A(col("color")))
    else -> col("color")
}

internal fun GenReg.edgeMoreFx() {
    // 1. Toy train chugging along sleepers-and-rails around the outline
    moreEdge(
        EffectType.EDGE_TRAIN, "Toy train edge",
        "A little locomotive pulls colorful wagons along a railway track around the element, puffing smoke clouds.",
        listOf(
            size("Train size", 0.45f),
            n("cars", "Wagons", 1, 8, 3, TrackHint.PLAIN),
            speed("Rounds / loop", -3, 3, 1),
            b("track", "Sleepers & rails", true),
            f("puffs", "Smoke puffs", 0f, 1f, 0.7f, TrackHint.OPACITY),
            ch("colors", "Wagon colors", 1, *MORE_COLORED),
        ),
        listOf(
            col("color", "Engine & cars", 0xFFE53945),
            col("color2", "Second car", 0xFF39A0ED),
            col("rail", "Rails & sleepers", 0xFF8C6D53),
        ),
        away = 0.08f, soft = 0.28f,
    ) { c, p, l, _ ->
        val e = size4
        val r = (0.016f + p("size") * 0.055f) * e
        val o = FloatArray(4)
        if (i("track") == 1) {
            val ties = Beads(l.len, r * 0.95f, 0, 0f)
            for (q in 0 until ties.n) atMore(c, l, ties.at(q), o) {
                fill(p, mix(col("rail"), 0xFF000000.toInt(), 0.25f))
                c.drawRoundRect(-r * 0.16f, -r * 0.48f, r * 0.16f, r * 0.48f, r * 0.06f, r * 0.06f, p)
            }
            for (s in intArrayOf(-1, 1)) {
                val railPath = Path(); l.part(railPath, 0f, l.len, s * r * 0.28f)
                stroke(p, mix(col("rail"), -1, 0.45f), max(0.9f, r * 0.12f))
                c.drawPath(railPath, p)
            }
        }
        val way = if (sp < 0) -1f else 1f
        val head = fr(sp * t) * l.len
        val carStep = r * 2.35f
        val cars = i("cars")
        val kind = i("colors")
        // Couplers between engine and wagons
        stroke(p, 0xFF2B2D36.toInt(), max(1f, r * 0.16f))
        for (k in 0 until cars) {
            val a0 = head - way * (k + 0.45f) * carStep
            val a1 = head - way * (k + 0.65f) * carStep
            val cp = Path(); l.part(cp, a0, a1, r * 0.25f); c.drawPath(cp, p)
        }
        // Wagons first, engine on top
        for (k in cars downTo 0) {
            val pos = head - way * k * carStep
            atMore(c, l, pos, o) {
                c.scale(way, 1f)
                val bodyCol = if (k == 0) col("color") else moreTone(kind, k - 1, (k - 1f) / max(1, cars))
                val dark = mix(bodyCol, 0xFF000000.toInt(), 0.42f)
                if (k == 0) {
                    // Locomotive boiler, cab, cowcatcher and chimney
                    fill(p, bodyCol)
                    c.drawRoundRect(-r * 1.05f, -r * 1.25f, -r * 0.05f, -r * 0.2f, r * 0.18f, r * 0.18f, p)
                    c.drawRoundRect(-r * 0.2f, -r * 0.92f, r * 0.95f, -r * 0.2f, r * 0.22f, r * 0.22f, p)
                    fill(p, mix(bodyCol, -1, 0.75f))
                    c.drawRoundRect(-r * 0.82f, -r * 1.05f, -r * 0.25f, -r * 0.62f, r * 0.1f, r * 0.1f, p)
                    fill(p, dark)
                    c.drawRect(-r * 1.15f, -r * 1.36f, r * 0.05f, -r * 1.18f, p)
                    c.drawRect(r * 0.48f, -r * 1.38f, r * 0.78f, -r * 0.88f, p)
                    val cw = Path().apply { moveTo(r * 0.9f, -r * 0.2f); lineTo(r * 1.28f, -r * 0.18f); lineTo(r * 0.9f, -r * 0.55f); close() }
                    c.drawPath(cw, p)
                } else {
                    // Wagon box + roof stripe
                    fill(p, bodyCol)
                    c.drawRoundRect(-r * 0.95f, -r * 1.05f, r * 0.95f, -r * 0.2f, r * 0.2f, r * 0.2f, p)
                    fill(p, mix(bodyCol, -1, 0.65f))
                    c.drawRoundRect(-r * 0.7f, -r * 0.84f, -r * 0.12f, -r * 0.48f, r * 0.08f, r * 0.08f, p)
                    c.drawRoundRect(r * 0.12f, -r * 0.84f, r * 0.7f, -r * 0.48f, r * 0.08f, r * 0.08f, p)
                    fill(p, dark)
                    c.drawRoundRect(-r * 1.02f, -r * 1.14f, r * 1.02f, -r * 0.96f, r * 0.08f, r * 0.08f, p)
                }
                // Turning wheels
                val spinA = TAU * 6f * sp * t
                for (wx in floatArrayOf(-r * 0.58f, r * 0.55f)) {
                    fill(p, 0xFF22242C.toInt()); c.drawCircle(wx, -r * 0.18f, r * 0.3f, p)
                    fill(p, 0xFFE5E8F0.toInt()); c.drawCircle(wx + cos(spinA) * r * 0.13f, -r * 0.18f + sin(spinA) * r * 0.13f, r * 0.09f, p)
                }
            }
        }
        // Puffing smoke clouds trailing behind the chimney
        if (p("puffs") > 0f) {
            val cycles = max(1, abs(sp)) * 6
            for (j in 0 until 6) {
                val ph = fr(cycles * t + j / 6f)
                val d = head + way * (r * 0.62f - ph * r * 3.2f)
                l.at(d, o)
                val out = r * (1.55f + ph * 1.5f)
                val rad = r * (0.22f + ph * 0.48f)
                val al = p("puffs") * sin(PIF * ph) * (1f - 0.5f * ph)
                fill(p, fade(0xFFF4F6FA.toInt(), al))
                c.drawCircle(o[0] + o[3] * out, o[1] - o[2] * out, rad, p)
            }
        }
    }

    // 2. Draped festoon fairy lights hanging along the outline
    moreEdge(
        EffectType.EDGE_LIGHTS, "Fairy lights edge",
        "A draped festoon cord with glowing string-light bulbs hanging around the element, twinkling or chasing.",
        listOf(
            size("Bulb size", 0.42f),
            f("spacing", "Spacing", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("sag", "Cord sag", 0f, 1f, 0.55f, TrackHint.HEIGHT),
            speed("Blink / chase", -8, 8, 2),
            ch("mode", "Pattern", 1, "Steady", "Twinkle", "Chase", "Alternating"),
            ch("shape", "Bulb shape", 0, "Globe", "Cone", "Star"),
            f("glow", "Glow", 0f, 1f, 0.65f, TrackHint.OPACITY),
            ch("colors", "Colors", 1, *MORE_COLORED),
            seed(),
        ),
        listOf(
            col("color", "Bulbs", 0xFFFFD859),
            col("color2", "Second bulb", 0xFFFF548E),
            col("wire", "Cord", 0xFF233028),
        ),
        away = 0.08f, soft = 0.22f,
    ) { c, p, l, index ->
        val e = size4
        val r = (0.013f + p("size") * 0.045f) * e
        val b = Beads(l.len, r * 2.5f * p("spacing"), 0, 0f)
        val o = FloatArray(4)
        val sag = p("sag") * r * 1.15f
        // Festoon wire arching between sockets
        val cord = Path()
        val sub = 6
        for (q in 0 until b.n) {
            val d0 = b.at(q)
            for (s in 0..sub) {
                if (q > 0 && s == 0) continue
                val u0 = s / sub.toFloat()
                l.at(d0 + u0 * b.gap, o)
                val dip = -sag * sin(PIF * u0)
                val x = o[0] + o[3] * (r * 0.9f + dip)
                val y = o[1] - o[2] * (r * 0.9f + dip)
                if (q == 0 && s == 0) cord.moveTo(x, y) else cord.lineTo(x, y)
            }
        }
        cord.close()
        stroke(p, col("wire"), max(0.9f, r * 0.16f)); c.drawPath(cord, p)
        val mode = i("mode"); val shp = i("shape"); val kind = i("colors")
        val bulbPath = Path()
        for (q in 0 until b.n) atMore(c, l, b.at(q), o) {
            val h = hash(q, 2, index)
            val f = q / b.n.toFloat()
            val baseCol = moreTone(kind, q, f)
            val br = when (mode) {
                1 -> if (sp == 0) 0.45f + 0.55f * h else 0.3f + 0.7f * (0.5f + 0.5f * sin(TAU * (sp * t + h)))
                2 -> 0.2f + 0.8f * (0.5f + 0.5f * cos(TAU * (2f * f - sp * t))).let { it * it }
                3 -> {
                    val ph = if (sp == 0) 0.8f else 0.5f + 0.5f * sin(TAU * sp * t)
                    if (q % 2 == 0) 0.2f + 0.8f * ph else 1f - 0.8f * ph
                }
                else -> 0.88f + 0.12f * h
            }
            // Socket at y = -r * 0.9, bulb hanging outward to -r * 1.85
            fill(p, col("wire"))
            c.drawRoundRect(-r * 0.24f, -r * 1.05f, r * 0.24f, -r * 0.72f, r * 0.08f, r * 0.08f, p)
            val cy0 = -r * 1.55f
            if (p("glow") > 0f) {
                fill(p, fade(baseCol, 0.42f * p("glow") * br))
                c.drawCircle(0f, cy0, r * 1.65f, p)
            }
            val litCol = mix(mix(baseCol, 0xFF282028.toInt(), 1f - br), -1, 0.38f * br)
            fill(p, litCol)
            when (shp) {
                1 -> {
                    bulbPath.reset()
                    bulbPath.moveTo(-r * 0.36f, -r * 1.02f)
                    bulbPath.quadTo(-r * 0.56f, -r * 1.6f, 0f, -r * 2.25f)
                    bulbPath.quadTo(r * 0.56f, -r * 1.6f, r * 0.36f, -r * 1.02f)
                    bulbPath.close()
                    c.drawPath(bulbPath, p)
                }
                2 -> {
                    star(bulbPath, 0f, cy0 - r * 0.1f, r * 0.98f, 5, 0.45f)
                    c.drawPath(bulbPath, p)
                }
                else -> c.drawCircle(0f, cy0, r * 0.62f, p)
            }
            fill(p, fade(-1, 0.65f * br))
            c.drawCircle(-r * 0.18f, cy0 - r * 0.16f, r * 0.16f, p)
        }
    }

    // 3. Flexible tailor's measuring tape bent along the outline
    moreEdge(
        EffectType.EDGE_RULER, "Measuring tape edge",
        "A yellow tailor's measuring tape curves along the outline with crisp graduation ticks and numbers.",
        listOf(
            size("Tape width", 0.42f),
            f("step", "Tick spacing", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Slides round", -6, 6, 0),
            b("numbers", "Numbers", true),
            ch("side", "Ticks on", 0, "Outside", "Inside", "Both"),
            f("clear", "See-through", 0f, 0.8f, 0.08f, TrackHint.OPACITY),
            f("line", "Border line", 0f, 1f, 0.45f, TrackHint.WIDTH),
        ),
        listOf(
            col("color", "Tape", 0xFFFFDE59),
            col("ink", "Marks", 0xFF1C1D24),
        ),
        away = 0.1f, soft = 0.25f,
    ) { c, p, l, _ ->
        val e = size4
        val half = (0.014f + p("size") * 0.055f) * e
        val all = Path(); l.addTo(all)
        stroke(p, fade(col("color"), 1f - p("clear")), half * 2f); c.drawPath(all, p)
        if (p("line") > 0f) {
            val lw = max(0.7f, half * 0.24f * p("line"))
            for (s in intArrayOf(-1, 1)) {
                val rim = Path(); l.part(rim, 0f, l.len, s * half)
                stroke(p, col("ink"), lw); c.drawPath(rim, p)
            }
        }
        // Repeat sections of 5 cm (each subdivided into 5 ticks = 25 ticks per section) so sliding by sp sections closes seamlessly
        val unitTarget = half * 2.2f * p("step")
        val sections = max(1, (l.len / (unitTarget * 5f)).roundToInt())
        val totalTicks = sections * 25
        val tickGap = l.len / totalTicks
        val shift = fr(sp * t) * (l.len / sections)
        val o = FloatArray(4)
        val side = i("side")
        for (q in 0 until totalTicks) {
            val sub = q % 5
            val cmIdx = (q / 5) % 5 + 1
            val frac = when {
                sub == 0 -> 0.56f
                sub == 2 || sub == 3 -> 0.34f
                else -> 0.22f
            }
            val tw = if (sub == 0) max(1f, half * 0.18f) else max(0.7f, half * 0.1f)
            atMore(c, l, q * tickGap + shift, o) {
                stroke(p, col("ink"), tw)
                if (side == 0 || side == 2) c.drawLine(0f, -half, 0f, -half + 2f * half * frac, p)
                if (side == 1 || side == 2) c.drawLine(0f, half, 0f, half - 2f * half * frac, p)
                if (sub == 0 && i("numbers") == 1) {
                    fill(p, col("ink"))
                    p.textSize = half * 0.85f
                    p.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    p.textAlign = Paint.Align.CENTER
                    val ty = when (side) {
                        1 -> -half * 0.18f
                        2 -> half * 0.28f
                        else -> half * 0.72f
                    }
                    c.drawText("$cmIdx", 0f, ty, p)
                    p.textAlign = Paint.Align.LEFT
                }
            }
        }
    }

    // 4. 35mm cinema filmstrip curved along the outline
    moreEdge(
        EffectType.EDGE_FILM, "Filmstrip edge",
        "A 35mm cinema filmstrip bends along the outline with punched sprocket holes and glowing frames.",
        listOf(
            size("Strip width", 0.45f),
            f("aspect", "Frame length", 0.6f, 2.4f, 1.25f, TrackHint.WIDTH, "×%.2f"),
            speed("Reels / loop", -8, 8, 2),
            ch("sprockets", "Sprocket rows", 0, "Both", "Outside", "Inside"),
            f("tint", "Frame brightness", 0.15f, 1f, 0.7f, TrackHint.OPACITY),
            ch("colors", "Frame colors", 2, *MORE_COLORED),
        ),
        listOf(
            col("color", "Frame glow", 0xFFFF9F43),
            col("color2", "Second frame", 0xFF48DBFB),
            col("stock", "Film stock", 0xFF181920),
            col("hole", "Sprockets", 0xFFF5F6FA),
        ),
        away = 0.12f, soft = 0.26f,
    ) { c, p, l, _ ->
        val half = (0.016f + p("size") * 0.055f) * size4
        val all = Path(); l.addTo(all)
        stroke(p, col("stock"), half * 2f); c.drawPath(all, p)
        val b = Beads(l.len, half * 2f * p("aspect"), sp, t)
        val o = FloatArray(4)
        val kind = i("colors"); val spr = i("sprockets")
        val framePath = Path()
        for (q in 0 until b.n) {
            val d = b.at(q)
            val fh = half * 0.54f
            val fw = b.gap * 0.4f
            // Curved frame window along the contour
            framePath.reset()
            val steps = 5
            for (j in 0..steps) {
                l.at(d - fw + 2f * fw * j / steps, o)
                val x = o[0] + o[3] * fh; val y = o[1] - o[2] * fh
                if (j == 0) framePath.moveTo(x, y) else framePath.lineTo(x, y)
            }
            for (j in steps downTo 0) {
                l.at(d - fw + 2f * fw * j / steps, o)
                framePath.lineTo(o[0] - o[3] * fh, o[1] + o[2] * fh)
            }
            framePath.close()
            val fc = moreTone(kind, b.id(q), b.at(q) / l.len)
            fill(p, fade(fc, p("tint"))); c.drawPath(framePath, p)
            // 3 sprocket holes per frame along outer / inner margins
            for (s in -1..1) {
                atMore(c, l, d + s * b.gap / 3f, o) {
                    fill(p, col("hole"))
                    val hw = b.gap * 0.095f; val hh = half * 0.13f
                    if (spr == 0 || spr == 1) c.drawRoundRect(-hw, -half * 0.9f, hw, -half * 0.9f + hh * 2f, hh * 0.4f, hh * 0.4f, p)
                    if (spr == 0 || spr == 2) c.drawRoundRect(-hw, half * 0.9f - hh * 2f, hw, half * 0.9f, hh * 0.4f, hh * 0.4f, p)
                }
            }
        }
    }

    // 5. Thorny briar stems winding around the outline with hooked thorns and rosebuds
    moreEdge(
        EffectType.EDGE_THORNS, "Thorny briar edge",
        "Twisting woody briar stems wrap around the element with sharp hooked thorns and little rosebuds.",
        listOf(
            size("Thorn size", 0.45f),
            f("dense", "Density", 0.35f, 2.4f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("wind", "Winding", 0f, 1f, 0.5f, TrackHint.HEIGHT),
            f("curve", "Hooked", -1f, 1f, 0.65f, TrackHint.ANGLE),
            f("buds", "Rosebuds", 0f, 1f, 0.35f, TrackHint.OPACITY),
            speed("Flexes / loop", 0, 6, 1),
            b("double", "Two stems", true),
            seed(),
        ),
        listOf(
            col("color", "Briar stem", 0xFF3B212E),
            col("color2", "Thorns", 0xFF7A3048),
            col("bud", "Rosebuds", 0xFFE63956),
        ),
        away = 0.06f, soft = 0.2f,
    ) { c, p, l, index ->
        val e = size4
        val r = (0.016f + p("size") * 0.065f) * e
        val b = Beads(l.len, r * 1.4f / p("dense"), 0, 0f)
        val waves = max(2, b.n / 3)
        val amp = r * 0.48f * p("wind")
        val o = FloatArray(4)
        val steps = max(16, (l.len / max(2f, r * 0.22f)).toInt())
        val stems = if (i("double") == 1) 2 else 1
        for (st in 0 until stems) {
            val ph = st * PIF
            val stemPath = Path()
            for (k in 0..steps) {
                val d = l.len * k / steps
                l.at(d, o)
                val off = amp * sin(TAU * waves * d / l.len + ph)
                val x = o[0] + o[3] * off; val y = o[1] - o[2] * off
                if (k == 0) stemPath.moveTo(x, y) else stemPath.lineTo(x, y)
            }
            stemPath.close()
            stroke(p, if (st == 0) col("color") else mix(col("color"), col("color2"), 0.4f), max(1.1f, r * (0.24f - st * 0.05f)))
            c.drawPath(stemPath, p)
        }
        val thPath = Path()
        for (q in 0 until b.n) {
            val d = b.at(q)
            val h = hash(q, 2, index)
            val side = if (q % 2 == 0) -1f else 1f
            val stPh = if (stems == 2 && q % 2 == 1) PIF else 0f
            val stemOff = amp * sin(TAU * waves * d / l.len + stPh)
            atMore(c, l, d, o) {
                c.translate(0f, -stemOff)
                val flex = if (sp == 0) 0f else 10f * osc(sp, h)
                val z = r * (0.75f + 0.5f * h)
                val hk = p("curve") * z * 0.75f
                c.save()
                c.scale(1f, side.toFloat())
                c.rotate(flex)
                thPath.reset()
                thPath.moveTo(-z * 0.28f, 0f)
                thPath.quadTo(-z * 0.1f + hk * 0.25f, -z * 0.75f, hk, -z * 1.15f)
                thPath.quadTo(z * 0.22f + hk * 0.45f, -z * 0.55f, z * 0.28f, 0f)
                thPath.close()
                fill(p, mix(col("color2"), col("color"), 0.35f * h))
                c.drawPath(thPath, p)
                c.restore()
                if (hash(q, 4, index) < p("buds") * 0.55f) {
                    val pulseS = if (sp == 0) 1f else 0.88f + 0.18f * (0.5f + 0.5f * osc(sp, h + 0.3f))
                    val br = z * 0.46f * pulseS
                    val by = side * z * 0.52f
                    fill(p, col("color")); c.drawCircle(0f, by, br * 1.08f, p)
                    fill(p, col("bud")); c.drawCircle(0f, by, br, p)
                    fill(p, mix(col("bud"), -1, 0.45f)); c.drawCircle(-br * 0.22f, by - br * 0.22f, br * 0.38f, p)
                }
            }
        }
    }

    // 6. Ivory-and-ebony piano keyboard wrapped around the outline
    moreEdge(
        EffectType.EDGE_PIANO, "Piano keys edge",
        "An ivory-and-ebony piano keyboard bends around the element with keys lighting up as melodies play.",
        listOf(
            size("Keyboard width", 0.45f),
            f("wide", "Key width", 0.4f, 2.4f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Melody speed", -8, 8, 2),
            ch("play", "Playing", 0, "Scale run", "Chords", "Sparkle notes"),
            f("press", "Key dip", 0f, 1f, 0.6f, TrackHint.HEIGHT),
            f("line", "Key seams", 0f, 1f, 0.5f, TrackHint.WIDTH),
        ),
        listOf(
            col("color", "White keys", 0xFFFBF9F2),
            col("color2", "Black keys", 0xFF1A1B22),
            col("lit", "Played note", 0xFF3DE0FF),
        ),
        away = 0.11f, soft = 0.25f,
    ) { c, p, l, index ->
        val half = (0.016f + p("size") * 0.058f) * size4
        val targetW = half * 0.95f * p("wide")
        val octaves = max(1, (l.len / (7f * targetW)).roundToInt())
        val nw = octaves * 7
        val kw = l.len / nw
        val o = FloatArray(4)
        val play = i("play")
        fun noteHit(q: Int, black: Boolean): Float {
            val f = (q + if (black) 0.5f else 0f) / nw
            val h = ((q * 7 + (if (black) 3 else 1) + index * 5) % 13) / 13f
            return when (play) {
                1 -> {
                    val deg = q % 7
                    val triadA = if (!black && (deg == 0 || deg == 2 || deg == 4)) 1f else 0f
                    val triadB = if (!black && (deg == 1 || deg == 3 || deg == 5) || (black && deg == 0)) 1f else 0f
                    val sw = if (sp == 0) 0.8f else 0.5f + 0.5f * sin(TAU * sp * t)
                    cl(triadA * sw + triadB * (1f - sw))
                }
                2 -> {
                    val v = if (sp == 0) h else 0.5f + 0.5f * sin(TAU * (sp * t + h))
                    (v * v * v).let { if (it > 0.45f) (it - 0.45f) / 0.55f else 0f }
                }
                else -> {
                    val dist = fr(f * max(1, min(3, octaves)) - sp * t)
                    val wrapped = min(dist, 1f - dist)
                    exp(-(wrapped / 0.11f).let { it * it })
                }
            }
        }
        val keyPath = Path()
        val seamW = half * 0.28f * p("line")
        // White keys around the contour
        for (q in 0 until nw) {
            val hit = noteHit(q, false)
            val dip = hit * p("press") * half * 0.42f
            val d0 = q * kw; val d1 = (q + 1) * kw
            keyPath.reset()
            for (j in 0..3) {
                l.at(d0 + (d1 - d0) * j / 3f, o)
                val out = half - dip
                val x = o[0] + o[3] * out; val y = o[1] - o[2] * out
                if (j == 0) keyPath.moveTo(x, y) else keyPath.lineTo(x, y)
            }
            for (j in 3 downTo 0) {
                l.at(d0 + (d1 - d0) * j / 3f, o)
                keyPath.lineTo(o[0] - o[3] * half, o[1] + o[2] * half)
            }
            keyPath.close()
            fill(p, mix(col("color"), col("lit"), 0.85f * hit)); c.drawPath(keyPath, p)
            if (seamW > 0.1f) { stroke(p, mix(col("color2"), col("color"), 0.25f), seamW); c.drawPath(keyPath, p) }
        }
        // Black keys on the inner side of the keyboard (pattern: C# D# _ F# G# A# _)
        for (q in 0 until nw) {
            val deg = q % 7
            if (deg == 2 || deg == 6) continue
            val hit = noteHit(q, true)
            val centerD = (q + 1) * kw
            val bw = kw * 0.32f
            val dip = hit * p("press") * half * 0.16f
            keyPath.reset()
            for (j in 0..2) {
                l.at(centerD - bw + 2f * bw * j / 2f, o)
                val out = half * 0.22f - dip
                val x = o[0] + o[3] * out; val y = o[1] - o[2] * out
                if (j == 0) keyPath.moveTo(x, y) else keyPath.lineTo(x, y)
            }
            for (j in 2 downTo 0) {
                l.at(centerD - bw + 2f * bw * j / 2f, o)
                keyPath.lineTo(o[0] - o[3] * half, o[1] + o[2] * half)
            }
            keyPath.close()
            fill(p, mix(col("color2"), col("lit"), 0.75f * hit)); c.drawPath(keyPath, p)
        }
    }

    // 7. Faceted gemstones set in metallic bezels around the outline
    moreEdge(
        EffectType.EDGE_GEMS, "Jeweled bezel edge",
        "Faceted gemstones set in golden prongs line the element's outline and catch sweeping star glints.",
        listOf(
            size("Gem size", 0.42f),
            f("spacing", "Spacing", 0f, 2f, 0.3f, TrackHint.WIDTH),
            ch("cut", "Gem cut", 0, "Round", "Diamond", "Emerald", "Heart"),
            speed("Runs round", -6, 6, 0),
            n("glint", "Glint sweeps / loop", 0, 6, 2),
            f("bezel", "Metal setting", 0f, 1f, 0.6f, TrackHint.WIDTH),
            ch("colors", "Gem colors", 1, *MORE_COLORED),
        ),
        listOf(
            col("color", "Gem", 0xFFE62968),
            col("color2", "Second gem", 0xFF22C8FF),
            col("metal", "Setting", 0xFFF5C855),
        ),
        away = 0.09f, soft = 0.2f,
    ) { c, p, l, _ ->
        val e = size4
        val r = (0.014f + p("size") * 0.055f) * e
        val b = Beads(l.len, r * 2.15f * (1f + p("spacing")), sp, t)
        val o = FloatArray(4)
        val cut = i("cut"); val kind = i("colors"); val gl = i("glint"); val bz = p("bezel")
        val outer = Path(); val table = Path(); val glintPath = Path()
        fun buildGem(path: Path, s: Float) {
            path.reset()
            when (cut) {
                1 -> { path.moveTo(0f, -s * 1.15f); path.lineTo(s * 0.85f, 0f); path.lineTo(0f, s * 1.15f); path.lineTo(-s * 0.85f, 0f); path.close() }
                2 -> {
                    val w = s * 0.98f; val h = s * 0.78f; val chf = s * 0.28f
                    path.moveTo(-w + chf, -h); path.lineTo(w - chf, -h); path.lineTo(w, -h + chf); path.lineTo(w, h - chf)
                    path.lineTo(w - chf, h); path.lineTo(-w + chf, h); path.lineTo(-w, h - chf); path.lineTo(-w, -h + chf); path.close()
                }
                3 -> heart(path, 0f, 0f, s * 1.05f)
                else -> path.addCircle(0f, 0f, s * 0.92f, Path.Direction.CW)
            }
        }
        buildGem(outer, r)
        buildGem(table, r * 0.56f)
        for (q in 0 until b.n) atMore(c, l, b.at(q), o) {
            val f = b.at(q) / l.len
            val gemCol = moreTone(kind, b.id(q), f)
            if (bz > 0f) {
                val rimS = 1f + 0.28f * bz
                c.save(); c.scale(rimS, rimS)
                fill(p, mix(col("metal"), 0xFF000000.toInt(), 0.35f)); c.drawPath(outer, p)
                stroke(p, col("metal"), max(0.8f, r * 0.22f * bz)); c.drawPath(outer, p)
                c.restore()
            }
            // Deep gem body, bright upper crown facet and crisp inner table
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(
                0f, -r, 0f, r,
                intArrayOf(mix(gemCol, -1, 0.45f), gemCol, mix(gemCol, 0xFF000000.toInt(), 0.52f)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawPath(outer, p); p.shader = null
            fill(p, mix(gemCol, -1, 0.32f)); c.drawPath(table, p)
            stroke(p, fade(-1, 0.55f), max(0.6f, r * 0.08f)); c.drawPath(table, p)
            // Prong claws at the 4 diagonal corners
            if (bz > 0f) {
                fill(p, mix(col("metal"), -1, 0.25f))
                val pr = r * 0.72f
                for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                    c.drawCircle(sx * pr, sy * pr, r * 0.14f * (0.5f + 0.5f * bz), p)
                }
            }
            // Sweeping diamond star glint
            val gPhase = if (gl == 0) (if (b.id(q) % 4 == 0) 0.7f else 0f) else exp(-((fr(f * 2f - gl * t) - 0.5f) / 0.09f).let { it * it })
            if (gPhase > 0.12f) {
                star(glintPath, -r * 0.28f, -r * 0.32f, r * 0.95f * gPhase, 4, 0.16f)
                fill(p, fade(-1, cl(gPhase))); c.drawPath(glintPath, p)
            }
        }
    }

    // 8. Decorative braided trim with swaying hanging tassels
    moreEdge(
        EffectType.EDGE_FRINGE, "Tassel fringe edge",
        "A braided header trim with colorful tassels hanging around the element and swinging in rhythm.",
        listOf(
            size("Tassel length", 0.45f),
            f("dense", "Density", 0.4f, 2.4f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("thick", "Fullness", 0.4f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Swings / loop", 0, 8, 2),
            f("sway", "Swing angle", 0f, 1f, 0.5f, TrackHint.ANGLE),
            f("gravity", "Hangs downward", 0f, 1f, 0.45f, TrackHint.HEIGHT),
            b("knots", "Beaded braid", true),
            ch("colors", "Colors", 1, *MORE_COLORED),
            seed(),
        ),
        listOf(
            col("color", "Tassels", 0xFFFFB830),
            col("color2", "Second tassel", 0xFFE03E52),
            col("trim", "Header braid", 0xFF8C4A18),
        ),
        away = 0.03f, soft = 0.18f, behind = true,
    ) { c, p, l, index ->
        val e = size4
        val long = (0.028f + p("size") * 0.14f) * e
        val b = Beads(l.len, long * 0.46f / p("dense"), 0, 0f)
        val o = FloatArray(4)
        val wd = long * 0.18f * p("thick")
        val grav = p("gravity")
        val kind = i("colors")
        val skPath = Path()
        for (q in 0 until b.n) {
            val d = b.at(q)
            l.at(d, o)
            val h = hash(q, 2, index)
            val swing = (if (sp == 0) (h - 0.5f) * 0.5f else sin(TAU * (sp * t + 2f * q / b.n + 0.15f * h))) * p("sway") * 0.85f
            // Outward normal blended with downward gravity (+y)
            var dx = o[3] + o[2] * swing
            var dy = -o[2] + o[3] * swing + grav * 1.65f
            val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0
            val ang = atan2(dx, -dy) * 180f / PIF
            val len = long * (0.88f + 0.24f * h)
            val tc = moreTone(kind, q, d / l.len)
            val sv = c.save()
            c.translate(o[0], o[1]); c.rotate(ang)
            // Short cord, decorative knot head and flared fringe skirt with strand lines
            stroke(p, col("trim"), max(0.8f, wd * 0.35f)); c.drawLine(0f, 0f, 0f, -len * 0.24f, p)
            skPath.reset()
            skPath.moveTo(-wd * 0.42f, -len * 0.3f)
            skPath.lineTo(-wd * 1.05f, -len)
            skPath.lineTo(wd * 1.05f, -len)
            skPath.lineTo(wd * 0.42f, -len * 0.3f)
            skPath.close()
            fill(p, tc); c.drawPath(skPath, p)
            stroke(p, mix(tc, 0xFF000000.toInt(), 0.35f), max(0.6f, wd * 0.16f))
            c.drawLine(-wd * 0.18f, -len * 0.34f, -wd * 0.45f, -len * 0.98f, p)
            c.drawLine(wd * 0.18f, -len * 0.34f, wd * 0.45f, -len * 0.98f, p)
            fill(p, mix(tc, -1, 0.25f)); c.drawCircle(0f, -len * 0.26f, wd * 0.48f, p)
            fill(p, col("trim")); c.drawRect(-wd * 0.48f, -len * 0.36f, wd * 0.48f, -len * 0.28f, p)
            c.restore()
        }
        if (i("knots") == 1) {
            val all = Path(); l.addTo(all)
            stroke(p, col("trim"), max(1.2f, wd * 0.75f)); c.drawPath(all, p)
            for (q in 0 until b.n) atMore(c, l, b.at(q), o) {
                fill(p, mix(col("trim"), -1, 0.35f)); c.drawCircle(0f, 0f, wd * 0.42f, p)
            }
        }
    }

    // 9. Stylized layered campfire tongues dancing along the outline
    moreEdge(
        EffectType.EDGE_FLAMES, "Campfire ring edge",
        "Layered cartoon flame tongues dance all along the outline with glowing hot cores and rising sparks.",
        listOf(
            size("Flame height", 0.48f),
            f("wide", "Tongue width", 0.4f, 2.4f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Flicker / loop", 1, 10, 3),
            f("up", "Rises upward", 0f, 1f, 0.38f, TrackHint.HEIGHT),
            f("core", "Hot core", 0.1f, 0.9f, 0.58f, TrackHint.WIDTH),
            f("embers", "Sparks", 0f, 1f, 0.45f, TrackHint.NOISE),
            f("mess", "Wildness", 0f, 1f, 0.45f, TrackHint.NOISE),
            seed(),
        ),
        listOf(
            col("color", "Outer flame", 0xFFFF4D1A),
            col("color2", "Hot core", 0xFFFFE55C),
        ),
        away = -0.02f, soft = 0.22f, behind = true,
    ) { c, p, l, index ->
        val e = size4
        val long = (0.032f + p("size") * 0.17f) * e
        val b = Beads(l.len, long * 0.48f * p("wide"), 0, 0f)
        val o = FloatArray(4)
        val up = p("up")
        val mess = p("mess")
        fun drawRing(scaleH: Float, color: Int) {
            val path = Path()
            for (q in 0 until b.n) {
                val h1 = hash(q, 1, index); val h2 = hash(q, 2, index)
                val d0 = q * b.gap; val dm = (q + 0.5f) * b.gap; val d1 = (q + 1) * b.gap
                l.at(d0, o)
                val x0 = o[0]; val y0 = o[1]
                if (q == 0) path.moveTo(x0, y0)
                l.at(dm, o)
                val flick = 0.72f + 0.38f * sin(TAU * (sp * t + h1)) + 0.18f * mess * sin(TAU * (2 * sp * t + h2))
                val sway = 0.42f * b.gap * sin(TAU * (sp * t + h2 + 0.25f)) * (0.4f + 0.6f * mess)
                var dx = o[3]; var dy = -o[2] - up * 1.25f
                val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0
                val hgt = long * scaleH * flick * (1f - 0.35f * mess * h1)
                val tx = o[0] + dx * hgt + o[2] * sway
                val ty = o[1] + dy * hgt + o[3] * sway
                l.at(d1, o)
                path.quadTo(x0 + dx * hgt * 0.55f, y0 + dy * hgt * 0.55f, tx, ty)
                path.quadTo(o[0] + dx * hgt * 0.55f, o[1] + dy * hgt * 0.55f, o[0], o[1])
            }
            path.close()
            fill(p, color); c.drawPath(path, p)
        }
        drawRing(1f, col("color"))
        drawRing(p("core"), col("color2"))
        val spk = (p("embers") * 26f * max(0.5f, l.len / (e * 2.5f))).toInt()
        for (j in 0 until spk) {
            val h1 = hash(j, 5, index); val h2 = hash(j, 6, index)
            val ph = fr(sp * t + h2)
            l.at(h1 * l.len, o)
            var dx = o[3]; var dy = -o[2] - up * 1.35f
            val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0
            val dist = long * (0.55f + 1.25f * ph)
            val drift = (hash(j, 7, index) - 0.5f) * long * 0.45f * ph
            fill(p, fade(mix(col("color"), col("color2"), 1f - ph), sin(PIF * ph)))
            c.drawCircle(o[0] + dx * dist + o[2] * drift, o[1] + dy * dist + o[3] * drift, max(0.8f, long * 0.065f * (1.2f - 0.6f * ph)), p)
        }
    }

    // 10. 3D double helix weaving over and under along the outline with base-pair rungs
    moreEdge(
        EffectType.EDGE_DNA, "Double helix edge",
        "Two glowing strands twist over and under each other around the outline, joined by colored base-pair rungs.",
        listOf(
            size("Helix width", 0.44f),
            n("twists", "Turns around", 2, 20, 7, TrackHint.PLAIN),
            n("rungs", "Rungs / turn", 2, 8, 4, TrackHint.PLAIN),
            speed("Spins / loop", -8, 8, 2),
            f("thick", "Strand width", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("glow", "Glow", 0f, 1f, 0.45f, TrackHint.OPACITY),
            f("depth", "3D shading", 0f, 1f, 0.65f, TrackHint.OPACITY),
        ),
        listOf(
            col("color", "First strand", 0xFF2CE6FF),
            col("color2", "Second strand", 0xFFFF45A8),
            col("rung", "Rung middle", 0xFFFFE266),
        ),
        away = 0.14f, soft = 0.3f,
    ) { c, p, l, _ ->
        val e = size4
        val half = (0.014f + p("size") * 0.055f) * e
        val w = max(1f, 0.0085f * e * p("thick"))
        val k = i("twists")
        val o = FloatArray(4)
        val steps = (k * 28).coerceAtLeast((l.len / 4f).toInt()).coerceAtMost(1200)
        val x1 = FloatArray(steps + 1); val y1 = FloatArray(steps + 1); val z1 = FloatArray(steps + 1)
        val x2 = FloatArray(steps + 1); val y2 = FloatArray(steps + 1)
        for (s in 0..steps) {
            val f = s / steps.toFloat()
            l.at(f * l.len, o)
            val a = TAU * (k * f - sp * t)
            val off = half * sin(a)
            z1[s] = cos(a)
            x1[s] = o[0] + o[3] * off; y1[s] = o[1] - o[2] * off
            x2[s] = o[0] - o[3] * off; y2[s] = o[1] + o[2] * off
        }
        val dp = p("depth")
        if (p("glow") > 0f) {
            val gp = Path()
            for (s in 0..steps) if (s == 0) gp.moveTo(x1[s], y1[s]) else gp.lineTo(x1[s], y1[s])
            for (s in 0..steps) if (s == 0) gp.moveTo(x2[s], y2[s]) else gp.lineTo(x2[s], y2[s])
            stroke(p, fade(mix(col("color"), col("color2"), 0.5f), 0.38f * p("glow")), w * 2.8f)
            p.maskFilter = BlurMaskFilter(max(1f, w * 2.2f), BlurMaskFilter.Blur.NORMAL)
            c.drawPath(gp, p); p.maskFilter = null
        }
        // Back strand halves first
        fun drawStrand(front: Boolean) {
            for (s in 0 until steps) {
                val dA = z1[s] >= 0f
                if (dA == front) {
                    val sh = 0.5f + 0.5f * z1[s]
                    val cc = mix(mix(col("color"), 0xFF000000.toInt(), (1f - sh) * 0.55f * dp), -1, sh * 0.25f * dp)
                    stroke(p, cc, w * (0.78f + 0.32f * sh * dp))
                    c.drawLine(x1[s], y1[s], x1[s + 1], y1[s + 1], p)
                }
                if ((!dA) == front) {
                    val sh = 0.5f - 0.5f * z1[s]
                    val cc = mix(mix(col("color2"), 0xFF000000.toInt(), (1f - sh) * 0.55f * dp), -1, sh * 0.25f * dp)
                    stroke(p, cc, w * (0.78f + 0.32f * sh * dp))
                    c.drawLine(x2[s], y2[s], x2[s + 1], y2[s + 1], p)
                }
            }
        }
        drawStrand(front = false)
        // Base-pair rungs joining the two strands
        val rungsPerTurn = i("rungs")
        val totalRungs = k * rungsPerTurn
        for (r in 0 until totalRungs) {
            val f = fr((r + 0.25f + sp * rungsPerTurn * t) / totalRungs)
            l.at(f * l.len, o)
            val a = TAU * (k * f - sp * t)
            val off = half * sin(a)
            val ax = o[0] + o[3] * off; val ay = o[1] - o[2] * off
            val bx = o[0] - o[3] * off; val by = o[1] + o[2] * off
            val mx = (ax + bx) * 0.5f; val my = (ay + by) * 0.5f
            stroke(p, mix(col("color"), col("rung"), 0.55f), max(0.8f, w * 0.62f))
            c.drawLine(ax, ay, mx, my, p)
            stroke(p, mix(col("color2"), col("rung"), 0.55f), max(0.8f, w * 0.62f))
            c.drawLine(mx, my, bx, by, p)
            fill(p, col("rung")); c.drawCircle(mx, my, max(0.8f, w * 0.45f), p)
        }
        // Front strand halves over the rungs
        drawStrand(front = true)
    }
}
