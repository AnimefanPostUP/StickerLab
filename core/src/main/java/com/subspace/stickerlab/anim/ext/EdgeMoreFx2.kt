package com.subspace.stickerlab.anim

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
 * Twelve additional contour-traced edge effects:
 * - EDGE_BUNTING    (Pennant bunting edge)
 * - EDGE_DOMINOES   (Domino chain edge)
 * - EDGE_PAPERCLIPS (Paperclip chain edge)
 * - EDGE_SINE_BRAID (Celtic braid edge)
 * - EDGE_NOTES      (Music staff edge)
 * - EDGE_PAW_TRAIL  (Paw print trail edge)
 * - EDGE_ICICLES    (Icicle fringe edge)
 * - EDGE_CANDY_CANE (Candy cane edge)
 * - EDGE_CARDS      (Playing cards edge)
 * - EDGE_SNAKE      (Wiggling snake edge)
 * - EDGE_CHALK_DASH (Tailor chalk edge)
 * - EDGE_WAVES      (Crashing waves edge)
 *
 * All sizes scale with [size4]. All motions repeat a whole number of cycles per loop (0..1).
 */

private fun GenReg.edgeTail2(away: Float, soft: Float, behind: Boolean) = listOf(
    f("away", "Distance", -1f, 1f, away, TrackHint.WIDTH),
    f("smooth", "Rounded off", 0f, 1f, soft, TrackHint.SOFTNESS),
    b("holes", "Around holes too", true),
    ch("layer", "Drawn", if (behind) 1 else 0, "In front", "Behind the element"),
)

private fun GenReg.edge2(
    type: EffectType, label: String, about: String, params: List<ParamSpec>, colors: List<ColorSpec>,
    away: Float = 0.1f, soft: Float = 0.18f, behind: Boolean = false,
    lies: Gx.() -> Float = { 0f }, f: Gx.(c: Canvas, p: Paint, l: Contour, index: Int) -> Unit,
) = fx(
    type, label, EffectGroup.LIGHT, about, params + edgeTail2(away, soft, behind),
    draw { c, p ->
        val e = size4
        val all = contours(lies() + p("away") * 0.2f * e, p("smooth") * 0.12f * e, i("holes") == 1)
        all.forEachIndexed { idx, l -> f(c, p, l, idx) }
        if (i("layer") == 1 && all.isNotEmpty()) ctx.layer.draw(c, 0f, 0f, null)
        all.isNotEmpty()
    },
    colors = colors, blend = ModBlend.OVER, clip = false,
)

private fun deg2(o: FloatArray) = atan2(o[3], o[2]) * 180f / PI.toFloat()

private inline fun at2(c: Canvas, l: Contour, d: Float, o: FloatArray, turned: Boolean = true, f: () -> Unit) {
    l.at(d, o)
    val sv = c.save(); c.translate(o[0], o[1]); if (turned) c.rotate(deg2(o))
    f(); c.restoreToCount(sv)
}

private val COLORED2 = arrayOf("One color", "Two in turn", "First to second", "Rainbow")

private fun Gx.tone2(kind: Int, q: Int, f: Float): Int = when (kind) {
    1 -> if (q % 2 == 0) col("color") else col("color2")
    2 -> mix(col("color"), col("color2"), 0.5f - 0.5f * cos(TAU * f))
    3 -> fromHsv(fr(f), 0.78f, 1f, A(col("color")))
    else -> col("color")
}

/** How high the crashing waves go; their middle lies at [WAVE_MID] of it. */
private fun Gx.waveHeight2() = (0.028f + p("size") * 0.14f) * size4
private const val WAVE_MID = 0.75f

internal fun GenReg.edgeMoreFx2() {
    // 1. Pennant bunting flags hanging on a cord
    edge2(
        EffectType.EDGE_BUNTING, "Pennant bunting edge",
        "A festival string of triangular pennant flags hangs around the outline and sways in the breeze.",
        listOf(
            size("Flag size", 0.44f),
            f("spacing", "Spacing", 0.1f, 2f, 0.35f, TrackHint.WIDTH),
            f("sway", "Breeze sway", 0f, 1f, 0.45f, TrackHint.ANGLE),
            speed("Sways / loop", 0, 8, 2),
            ch("shape", "Flag shape", 0, "Triangle", "Swallowtail", "Rounded"),
            ch("colors", "Colors", 1, *COLORED2),
            f("line", "Trim line", 0f, 1f, 0.25f, TrackHint.WIDTH),
        ),
        listOf(
            col("color", "Flag color", 0xFFFF5E7E),
            col("color2", "Second flag", 0xFFFFD166),
            col("cord", "String", 0xFF3A3532),
        ),
        away = 0.06f, soft = 0.2f,
    ) { c, p, l, index ->
        val r = (0.018f + p("size") * 0.065f) * size4
        val b = Beads(l.len, r * (1.2f + p("spacing") * 0.8f), 0, 0f)
        val o = FloatArray(4)
        val cord = Path(); l.addTo(cord)
        stroke(p, col("cord"), max(0.8f, r * 0.1f)); c.drawPath(cord, p)
        val flag = Path()
        val shp = i("shape"); val kind = i("colors")
        for (q in 0 until b.n) at2(c, l, b.at(q), o) {
            val h = hash(q, 1, index)
            val ang = if (sp == 0) 0f else p("sway") * 22f * sin(TAU * (sp * t + h * 0.35f + 2f * q / b.n))
            c.rotate(ang)
            val hw = r * 0.56f; val hl = r * 1.15f
            flag.reset()
            when (shp) {
                1 -> {
                    flag.moveTo(-hw, 0f); flag.lineTo(hw, 0f)
                    flag.lineTo(hw * 0.88f, -hl); flag.lineTo(0f, -hl * 0.68f); flag.lineTo(-hw * 0.88f, -hl)
                }
                2 -> {
                    flag.moveTo(-hw, 0f); flag.lineTo(hw, 0f)
                    flag.quadTo(hw * 0.9f, -hl * 0.95f, 0f, -hl)
                    flag.quadTo(-hw * 0.9f, -hl * 0.95f, -hw, 0f)
                }
                else -> { flag.moveTo(-hw, 0f); flag.lineTo(hw, 0f); flag.lineTo(0f, -hl) }
            }
            flag.close()
            fill(p, tone2(kind, q, q / b.n.toFloat())); c.drawPath(flag, p)
            if (p("line") > 0f) { stroke(p, col("cord"), max(0.3f, r * 0.3f * p("line"))); c.drawPath(flag, p) }
        }
    }

    // 2. Domino chain tipping in a traveling wave around the outline
    edge2(
        EffectType.EDGE_DOMINOES, "Domino chain edge",
        "Upright domino tiles line the element's outline and tip over in a looping domino wave.",
        listOf(
            size("Domino height", 0.45f),
            f("spacing", "Spacing", 0.4f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Waves / loop", -6, 6, 1),
            f("tilt", "Tip angle", 0f, 1f, 0.75f, TrackHint.ANGLE),
            f("width", "Wave width", 0.1f, 1f, 0.35f, TrackHint.WIDTH),
            b("pips", "Dots", true),
        ),
        listOf(
            col("color", "Tile", 0xFFF7F4EB),
            col("edge", "Outline & dots", 0xFF1F222C),
            col("side", "Shade", 0xFFC8C2B4),
        ),
        away = 0.05f, soft = 0.22f,
    ) { c, p, l, _ ->
        val h = (0.022f + p("size") * 0.08f) * size4
        val w = h * 0.34f
        val b = Beads(l.len, h * 0.62f * p("spacing"), 0, 0f)
        val o = FloatArray(4)
        val way = if (sp < 0) -1f else 1f
        val wd = p("width").coerceAtLeast(0.08f)
        for (q in 0 until b.n) at2(c, l, b.at(q), o) {
            val f = q / b.n.toFloat()
            val d = fr(f - sp * t)
            val wrap = min(d, 1f - d)
            val fall = if (sp == 0) 0.5f * (0.5f + 0.5f * sin(TAU * f * 2f)) else exp(-(wrap / wd).let { it * it })
            c.rotate(way * fall * 52f * p("tilt"))
            fill(p, col("side")); c.drawRoundRect(-w * 0.4f, -h, w * 0.62f, 0f, w * 0.18f, w * 0.18f, p)
            fill(p, col("color")); c.drawRoundRect(-w * 0.5f, -h, w * 0.5f, 0f, w * 0.18f, w * 0.18f, p)
            stroke(p, col("edge"), max(0.7f, w * 0.14f)); c.drawRoundRect(-w * 0.5f, -h, w * 0.5f, 0f, w * 0.18f, w * 0.18f, p)
            c.drawLine(-w * 0.45f, -h * 0.5f, w * 0.45f, -h * 0.5f, p)
            if (i("pips") == 1) {
                fill(p, col("edge"))
                val pr = max(0.6f, w * 0.16f)
                if (q % 2 == 0) c.drawCircle(0f, -h * 0.75f, pr, p)
                else { c.drawCircle(-w * 0.16f, -h * 0.82f, pr * 0.85f, p); c.drawCircle(w * 0.16f, -h * 0.68f, pr * 0.85f, p) }
                c.drawCircle(0f, -h * 0.25f, pr, p)
            }
        }
    }

    // 3. Interlocking metallic paperclips
    edge2(
        EffectType.EDGE_PAPERCLIPS, "Paperclip chain edge",
        "Bent wire paperclips link together around the element's outline with metallic highlights.",
        listOf(
            size("Clip size", 0.42f),
            f("thick", "Wire thickness", 0.4f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Runs round", -6, 6, 1),
            f("shine", "Metal glint", 0f, 1f, 0.7f, TrackHint.OPACITY),
            ch("colors", "Colors", 0, *COLORED2),
        ),
        listOf(
            col("color", "Wire", 0xFFD4DBE5),
            col("color2", "Second clip", 0xFFFF6B8A),
        ),
        away = 0.1f, soft = 0.24f,
    ) { c, p, l, _ ->
        val r = (0.015f + p("size") * 0.05f) * size4
        val lg = r * 1.55f
        val b = Beads(l.len, lg * 1.55f, sp, t)
        val o = FloatArray(4)
        val w = max(0.9f, r * 0.24f * p("thick"))
        val kind = i("colors")
        val clipPath = Path()
        for (q in 0 until b.n) at2(c, l, b.at(q), o) {
            val base = tone2(kind, b.id(q), b.at(q) / l.len)
            val hh = r * 0.56f
            clipPath.reset()
            clipPath.moveTo(-lg * 0.25f, -hh * 0.48f)
            clipPath.lineTo(lg * 0.58f, -hh * 0.48f)
            clipPath.cubicTo(lg * 1.02f, -hh * 0.48f, lg * 1.02f, hh, lg * 0.58f, hh)
            clipPath.lineTo(-lg * 0.62f, hh)
            clipPath.cubicTo(-lg * 1.02f, hh, -lg * 1.02f, -hh, -lg * 0.62f, -hh)
            clipPath.lineTo(lg * 0.42f, -hh)
            stroke(p, mix(base, 0xFF000000.toInt(), 0.45f), w * 1.38f); c.drawPath(clipPath, p)
            stroke(p, base, w * 0.9f); c.drawPath(clipPath, p)
            if (p("shine") > 0f) {
                stroke(p, fade(-1, 0.72f * p("shine")), max(0.5f, w * 0.3f))
                c.drawLine(-lg * 0.45f, -hh - w * 0.1f, lg * 0.3f, -hh - w * 0.1f, p)
            }
        }
    }

    // 4. Three-strand Celtic over/under braid
    edge2(
        EffectType.EDGE_SINE_BRAID, "Celtic braid edge",
        "Three shaded strands weave over and under each other in a continuous plait around the element.",
        listOf(
            size("Braid width", 0.44f),
            n("braids", "Weaves around", 3, 30, 12, TrackHint.PLAIN),
            speed("Runs round", -6, 6, 1),
            f("thick", "Strand thickness", 0.5f, 2f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("shade", "Weave shading", 0f, 1f, 0.7f, TrackHint.OPACITY),
        ),
        listOf(
            col("color", "Strand 1", 0xFFF2C14E),
            col("color2", "Strand 2", 0xFFE86A50),
            col("color3", "Strand 3", 0xFF4ECDC4),
        ),
        away = 0.11f, soft = 0.25f,
    ) { c, p, l, _ ->
        val half = (0.015f + p("size") * 0.052f) * size4
        val w = max(1.2f, half * 0.44f * p("thick"))
        val k = i("braids")
        val o = FloatArray(4)
        val steps = (k * 20).coerceAtLeast((l.len / 4f).toInt()).coerceAtMost(1200)
        val sx = Array(3) { FloatArray(steps + 1) }
        val sy = Array(3) { FloatArray(steps + 1) }
        val sz = Array(3) { FloatArray(steps + 1) }
        val cols = intArrayOf(col("color"), col("color2"), col("color3"))
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            l.at(f * l.len, o)
            for (s in 0..2) {
                val ph = TAU * (k * f - sp * t + s / 3f)
                val off = half * 0.8f * sin(ph)
                sx[s][i] = o[0] + o[3] * off
                sy[s][i] = o[1] - o[2] * off
                sz[s][i] = cos(ph)
            }
        }
        val shd = p("shade")
        // Draw back-to-front per segment so weaving crosses cleanly over and under
        val order = intArrayOf(0, 1, 2)
        for (i in 0 until steps) {
            for (a in 1..2) for (j in a downTo 1) if (sz[order[j - 1]][i] > sz[order[j]][i]) {
                val o1 = order[j]; order[j] = order[j - 1]; order[j - 1] = o1
            }
            for (s in order) {
                val z = 0.5f + 0.5f * sz[s][i]
                val cc = mix(mix(cols[s], 0xFF000000.toInt(), (1f - z) * 0.55f * shd), -1, z * 0.22f * shd)
                stroke(p, mix(cols[s], 0xFF000000.toInt(), 0.65f), w * 1.28f)
                c.drawLine(sx[s][i], sy[s][i], sx[s][i + 1], sy[s][i + 1], p)
                stroke(p, cc, w)
                c.drawLine(sx[s][i], sy[s][i], sx[s][i + 1], sy[s][i + 1], p)
            }
        }
    }

    // 5. Curved five-line music staff with bobbing eighth notes
    edge2(
        EffectType.EDGE_NOTES, "Music staff edge",
        "A curved five-line music staff runs around the outline while colorful eighth notes march along it.",
        listOf(
            size("Staff width", 0.44f),
            f("spacing", "Note spacing", 0.5f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Scrolls / loop", -6, 6, 1),
            f("bob", "Bounce", 0f, 1f, 0.45f, TrackHint.HEIGHT),
            b("staff", "Staff lines", true),
            ch("colors", "Note colors", 3, *COLORED2),
            seed(),
        ),
        listOf(
            col("color", "Notes", 0xFF2B2D42),
            col("color2", "Second note", 0xFFFF4D8D),
            col("lines", "Staff lines", 0xFF6B7085),
        ),
        away = 0.14f, soft = 0.28f,
    ) { c, p, l, index ->
        val half = (0.015f + p("size") * 0.05f) * size4
        val o = FloatArray(4)
        if (i("staff") == 1) {
            stroke(p, fade(col("lines"), 0.85f), max(0.6f, half * 0.08f))
            val spPath = Path()
            for (line in -2..2) {
                spPath.reset()
                l.part(spPath, 0f, l.len, line * half * 0.34f)
                c.drawPath(spPath, p)
            }
        }
        val b = Beads(l.len, half * 1.9f * p("spacing"), sp, t)
        val kind = i("colors")
        val flag = Path()
        for (q in 0 until b.n) at2(c, l, b.at(q), o) {
            val id = b.id(q)
            val h = hash(id, 3, index)
            val pitch = ((id * 3 + index) % 5 - 2) * half * 0.28f
            val bounce = p("bob") * half * 0.35f * sin(TAU * (2 * t + h))
            val ny = pitch - bounce
            val nc = tone2(kind, id, b.at(q) / l.len)
            val nr = half * 0.26f
            fill(p, nc)
            c.save(); c.translate(0f, ny); c.rotate(-18f)
            c.drawOval(-nr * 1.25f, -nr * 0.85f, nr * 1.25f, nr * 0.85f, p)
            c.restore()
            stroke(p, nc, max(0.9f, nr * 0.34f))
            val sx = nr * 1.05f
            c.drawLine(sx, ny, sx, ny - half * 1.25f, p)
            flag.reset()
            flag.moveTo(sx, ny - half * 1.25f)
            flag.quadTo(sx + nr * 1.4f, ny - half * 0.85f, sx + nr * 0.75f, ny - half * 0.35f)
            stroke(p, nc, max(0.8f, nr * 0.3f)); c.drawPath(flag, p)
        }
    }

    // 6. Stepping paw-print trail fading behind the current step
    edge2(
        EffectType.EDGE_PAW_TRAIL, "Paw print trail edge",
        "Little toe-bean paw prints walk around the element's outline, alternating left and right and fading behind.",
        listOf(
            size("Paw size", 0.44f),
            f("spacing", "Stride", 0.5f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
            speed("Walks / loop", -4, 4, 1),
            f("fade", "Trail fade", 0f, 1f, 0.7f, TrackHint.OPACITY),
            ch("colors", "Colors", 0, *COLORED2),
        ),
        listOf(
            col("color", "Paws", 0xFF3B2820),
            col("color2", "Second paw", 0xFFFF8FAB),
        ),
        away = 0.1f, soft = 0.22f,
    ) { c, p, l, _ ->
        val r = (0.015f + p("size") * 0.05f) * size4
        val b = Beads(l.len, r * 2.5f * p("spacing"), 0, 0f)
        val o = FloatArray(4)
        val way = if (sp < 0) -1f else 1f
        val head = fr(sp * t)
        val kind = i("colors")
        val fd = p("fade")
        for (q in 0 until b.n) {
            val f = q / b.n.toFloat()
            val behind = fr((head - f) * way)
            val al = if (sp == 0) 1f else (1f - fd * behind).coerceIn(0.08f, 1f)
            at2(c, l, b.at(q), o) {
                val side = if (q % 2 == 0) -1f else 1f
                c.translate(0f, side * r * 0.36f)
                c.scale(way, 1f)
                fill(p, fade(tone2(kind, q, f), al))
                // Main pad + 4 toe beans
                c.drawOval(-r * 0.58f, -r * 0.46f, r * 0.18f, r * 0.46f, p)
                val toes = floatArrayOf(-0.42f, -0.15f, 0.15f, 0.42f)
                val tx = floatArrayOf(0.28f, 0.55f, 0.55f, 0.28f)
                for (k in 0..3) {
                    c.drawCircle(tx[k] * r, toes[k] * r * 1.15f, r * (if (k == 1 || k == 2) 0.24f else 0.2f), p)
                }
            }
        }
    }

    // 7. Frosted icicles hanging around the outline with sparkling tips
    edge2(
        EffectType.EDGE_ICICLES, "Icicle fringe edge",
        "Frosted tapering crystal icicles hang from the element's outline with bright facets and sparkling tips.",
        listOf(
            size("Icicle length", 0.48f),
            f("dense", "Density", 0.4f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("down", "Hangs downward", 0f, 1f, 0.85f, TrackHint.HEIGHT),
            f("only", "Bottom only", 0f, 1f, 0.35f, TrackHint.WIDTH),
            speed("Sparkles / loop", 0, 8, 2),
            f("mess", "Uneven lengths", 0f, 1f, 0.65f, TrackHint.NOISE),
            seed(),
        ),
        listOf(
            col("color", "Ice", 0xFFB8ECFF),
            col("color2", "Deep ice", 0xFF4EA8DE),
            col("glint", "Sparkle", 0xFFFFFFFF),
        ),
        away = 0f, soft = 0.12f,
    ) { c, p, l, index ->
        val e = size4
        val long = (0.03f + p("size") * 0.18f) * e
        val b = Beads(l.len, long * 0.36f / p("dense"), 0, 0f)
        val o = FloatArray(4)
        val down = p("down"); val only = p("only")
        val icPath = Path(); val spPath = Path()
        for (q in 0 until b.n) {
            val d = b.at(q)
            l.at(d, o)
            val faceDown = -o[2]
            if (only > 0f && faceDown < -1f + only * 1.4f) continue
            val h1 = hash(q, 1, index); val h2 = hash(q, 2, index)
            val len = long * (1f - p("mess") * 0.65f * h1)
            val hw = max(1.2f, len * (0.14f + 0.08f * h2))
            var dx = o[3]; var dy = -o[2] + down * 2.2f
            val m0 = hyp4(dx, dy).coerceAtLeast(0.01f); dx /= m0; dy /= m0
            val ang = atan2(dx, -dy) * 180f / PIF
            val sv = c.save(); c.translate(o[0], o[1]); c.rotate(ang)
            icPath.reset()
            icPath.moveTo(-hw, 0f); icPath.lineTo(0f, -len); icPath.lineTo(hw, 0f); icPath.close()
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(-hw, 0f, hw, -len * 0.4f, col("glint"), col("color2"), Shader.TileMode.CLAMP)
            c.drawPath(icPath, p); p.shader = null
            fill(p, fade(col("color"), 0.55f))
            icPath.reset(); icPath.moveTo(-hw * 0.8f, 0f); icPath.lineTo(0f, -len); icPath.lineTo(0f, 0f); icPath.close()
            c.drawPath(icPath, p)
            val tw = if (sp == 0) (if (h2 > 0.6f) 0.7f else 0f) else (0.5f + 0.5f * sin(TAU * (sp * t + h2))).let { it * it * it * it }
            if (tw > 0.35f) {
                star(spPath, 0f, -len * 0.92f, hw * 1.4f * tw, 4, 0.16f)
                fill(p, fade(col("glint"), tw)); c.drawPath(spPath, p)
            }
            c.restoreToCount(sv)
        }
    }

    // 8. Glossy diagonal red-and-white candy cane border
    edge2(
        EffectType.EDGE_CANDY_CANE, "Candy cane edge",
        "A glossy peppermint-striped candy cane tube bends seamlessly around the element's outline.",
        listOf(
            size("Thickness", 0.44f),
            f("long", "Stripe width", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("slant", "Slant", -1.5f, 1.5f, 0.9f, TrackHint.ANGLE),
            speed("Rolls / loop", -8, 8, 2),
            f("gloss", "Sugar gloss", 0f, 1f, 0.75f, TrackHint.OPACITY),
            f("line", "Thin outline", 0f, 1f, 0.25f, TrackHint.WIDTH),
        ),
        listOf(
            col("color", "Red stripe", 0xFFE63946),
            col("color2", "White mint", 0xFFFFF8F2),
            col("accent", "Thin stripe", 0xFF3CCF8E),
        ),
        away = 0.1f, soft = 0.28f,
    ) { c, p, l, _ ->
        val half = (0.01f + p("size") * 0.052f) * size4
        val b = Beads(l.len, half * 2.1f * p("long"), sp, t)
        val o = FloatArray(4); val all = Path(); l.addTo(all)
        stroke(p, col("color2"), half * 2f); c.drawPath(all, p)
        val sl = p("slant") * half
        val stPath = Path()
        for (q in 0 until b.n) {
            val d = b.at(q)
            val g = b.gap * 0.42f
            val stripeCol = if (q % 2 == 0) col("color") else col("accent")
            val gw = if (q % 2 == 0) g else g * 0.26f
            stPath.reset()
            for (j in 0..4) {
                val z = -half + 2f * half * j / 4f
                l.at(d - gw + sl * z / half, o)
                val x = o[0] + o[3] * z; val y = o[1] - o[2] * z
                if (j == 0) stPath.moveTo(x, y) else stPath.lineTo(x, y)
            }
            for (j in 4 downTo 0) {
                val z = -half + 2f * half * j / 4f
                l.at(d + gw + sl * z / half, o)
                stPath.lineTo(o[0] + o[3] * z, o[1] - o[2] * z)
            }
            stPath.close()
            fill(p, stripeCol); c.drawPath(stPath, p)
        }
        if (p("gloss") > 0f) {
            val sh = Path(); l.part(sh, 0f, l.len, half * 0.48f)
            stroke(p, fade(-1, 0.58f * p("gloss")), half * 0.34f); c.drawPath(sh, p)
            val dk = Path(); l.part(dk, 0f, l.len, -half * 0.65f)
            stroke(p, fade(0xFF000000.toInt(), 0.28f * p("gloss")), half * 0.4f); c.drawPath(dk, p)
        }
        if (p("line") > 0f) {
            val lw = max(0.3f, half * 0.45f * p("line"))
            for (s in intArrayOf(-1, 1)) {
                val rim = Path(); l.part(rim, 0f, l.len, s * half)
                stroke(p, mix(col("color"), 0xFF000000.toInt(), 0.55f), lw); c.drawPath(rim, p)
            }
        }
    }

    // 9. Miniature playing cards marching around the outline
    edge2(
        EffectType.EDGE_CARDS, "Playing cards edge",
        "Little white playing cards with red and black suits march around the outline, gently tilting.",
        listOf(
            size("Card size", 0.45f),
            f("spacing", "Spacing", 0.2f, 2f, 0.55f, TrackHint.WIDTH),
            speed("Runs round", -4, 4, 1),
            f("fan", "Tilt wobble", 0f, 1f, 0.4f, TrackHint.ANGLE),
            b("upright", "Stay upright", false),
        ),
        listOf(
            col("color", "Card face", 0xFFFFFFFF),
            col("red", "Hearts & diamonds", 0xFFE63946),
            col("black", "Spades & clubs", 0xFF1E222B),
        ),
        away = 0.11f, soft = 0.22f,
    ) { c, p, l, _ ->
        val r = (0.018f + p("size") * 0.06f) * size4
        val cw = r * 0.78f; val ch0 = r * 1.08f
        val b = Beads(l.len, cw * 2.15f * (0.7f + p("spacing") * 0.6f), sp, t)
        val o = FloatArray(4); val suit = Path()
        for (q in 0 until b.n) at2(c, l, b.at(q), o, turned = i("upright") == 0) {
            val id = b.id(q)
            val wob = p("fan") * 12f * sin(TAU * (2 * t + id / b.m.toFloat()))
            c.rotate(wob)
            // Soft shadow + card body
            fill(p, fade(0xFF000000.toInt(), 0.24f))
            c.drawRoundRect(-cw + r * 0.12f, -ch0 + r * 0.14f, cw + r * 0.12f, ch0 + r * 0.14f, r * 0.16f, r * 0.16f, p)
            fill(p, col("color"))
            c.drawRoundRect(-cw, -ch0, cw, ch0, r * 0.16f, r * 0.16f, p)
            stroke(p, fade(col("black"), 0.55f), max(0.6f, r * 0.07f))
            c.drawRoundRect(-cw, -ch0, cw, ch0, r * 0.16f, r * 0.16f, p)
            val kind = id % 4
            fill(p, if (kind == 0 || kind == 2) col("red") else col("black"))
            val sr = r * 0.42f
            suit.reset()
            when (kind) {
                0 -> heart(suit, 0f, 0f, sr)
                1 -> { suit.moveTo(0f, -sr * 1.05f); suit.lineTo(sr * 0.78f, 0f); suit.lineTo(0f, sr * 1.05f); suit.lineTo(-sr * 0.78f, 0f); suit.close() }
                2 -> { heart(suit, 0f, -sr * 0.1f, sr * 0.9f); suit.moveTo(-sr * 0.25f, sr * 0.3f); suit.lineTo(sr * 0.25f, sr * 0.3f); suit.lineTo(sr * 0.32f, sr * 0.95f); suit.lineTo(-sr * 0.32f, sr * 0.95f); suit.close() }
                else -> {
                    suit.addCircle(0f, -sr * 0.42f, sr * 0.4f, Path.Direction.CW)
                    suit.addCircle(-sr * 0.4f, sr * 0.15f, sr * 0.4f, Path.Direction.CW)
                    suit.addCircle(sr * 0.4f, sr * 0.15f, sr * 0.4f, Path.Direction.CW)
                }
            }
            c.drawPath(suit, p)
        }
    }

    // 10. Wiggling segmented snake slithering along the outline
    edge2(
        EffectType.EDGE_SNAKE, "Wiggling snake edge",
        "A patterned snake slithers around the element's outline with glowing eyes and a flicking forked tongue.",
        listOf(
            size("Snake size", 0.44f),
            f("length", "Length", 0.15f, 0.85f, 0.42f, TrackHint.WIDTH),
            speed("Rounds / loop", -4, 4, 1),
            f("wiggle", "Slither wiggle", 0f, 1f, 0.5f, TrackHint.HEIGHT),
            n("waves", "Body waves", 2, 10, 5, TrackHint.PLAIN),
            b("tongue", "Forked tongue", true),
        ),
        listOf(
            col("color", "Scales", 0xFF3CB371),
            col("color2", "Belly / spots", 0xFFFFE066),
            col("tongue", "Tongue", 0xFFFF3860),
        ),
        away = 0.08f, soft = 0.26f,
    ) { c, p, l, _ ->
        val r = (0.015f + p("size") * 0.052f) * size4
        val way = if (sp < 0) -1f else 1f
        val head = fr(sp * t) * l.len
        val bodyLen = l.len * p("length")
        val segs = (bodyLen / max(2.2f, r * 0.42f)).toInt().coerceIn(14, 140)
        val o = FloatArray(4)
        val wig = p("wiggle") * r * 0.72f
        val wv = i("waves")
        for (k in segs downTo 0) {
            val f = k / segs.toFloat()
            val d = head - way * bodyLen * f
            l.at(d, o)
            val off = wig * sin(TAU * (wv * f - sp * 3f * t))
            val x = o[0] + o[3] * off; val y = o[1] - o[2] * off
            val rad = r * (0.28f + 0.78f * sin(PIF * (1f - f * 0.88f))).coerceAtLeast(0.22f)
            fill(p, if (k % 5 == 0) col("color2") else col("color"))
            c.drawCircle(x, y, rad, p)
            if (k % 5 == 0) {
                stroke(p, mix(col("color"), 0xFF000000.toInt(), 0.35f), max(0.6f, rad * 0.14f))
                c.drawCircle(x, y, rad * 0.96f, p)
            }
        }
        // Head + eyes + flicking forked tongue
        at2(c, l, head, o) {
            c.scale(way, 1f)
            val off0 = wig * sin(TAU * (-sp * 3f * t))
            c.translate(0f, -off0)
            if (i("tongue") == 1) {
                val flick = (0.5f + 0.5f * sin(TAU * max(1, abs(sp)) * 3f * t))
                val tl = r * (0.65f + 1.05f * flick)
                stroke(p, col("tongue"), max(0.8f, r * 0.16f))
                c.drawLine(r * 0.85f, 0f, r * 0.85f + tl, 0f, p)
                c.drawLine(r * 0.85f + tl, 0f, r * 0.85f + tl + r * 0.32f, -r * 0.25f, p)
                c.drawLine(r * 0.85f + tl, 0f, r * 0.85f + tl + r * 0.32f, r * 0.25f, p)
            }
            fill(p, col("color")); c.drawOval(-r * 0.9f, -r * 0.82f, r * 1.1f, r * 0.82f, p)
            fill(p, col("color2"))
            c.drawCircle(r * 0.38f, -r * 0.4f, r * 0.24f, p)
            c.drawCircle(r * 0.38f, r * 0.4f, r * 0.24f, p)
            fill(p, 0xFF14141A.toInt())
            c.drawCircle(r * 0.44f, -r * 0.4f, r * 0.12f, p)
            c.drawCircle(r * 0.44f, r * 0.4f, r * 0.12f, p)
        }
    }

    // 11. Hand-drawn wobbly tailor's chalk dashes with dust specks
    edge2(
        EffectType.EDGE_CHALK_DASH, "Tailor chalk edge",
        "Rough hand-drawn chalk dashes sketch around the outline with subtle wobble and scattered chalk dust.",
        listOf(
            size("Thickness", 0.42f),
            f("dash", "Dash length", 0.4f, 2.4f, 1f, TrackHint.WIDTH, "×%.2f"),
            f("gap", "Gap", 0.15f, 0.8f, 0.38f, TrackHint.WIDTH),
            f("dust", "Chalk dust", 0f, 1f, 0.55f, TrackHint.NOISE),
            speed("Redraws / loop", 0, 12, 3),
            seed(),
        ),
        listOf(
            col("color", "Chalk", 0xFFFBF8EE),
        ),
        away = 0.08f, soft = 0.18f,
    ) { c, p, l, index ->
        val e = size4
        val w = max(1.1f, (0.006f + p("size") * 0.022f) * e)
        val b = Beads(l.len, 0.06f * e * p("dash"), 0, 0f)
        val st = if (sp == 0) 0 else step(n) % n
        val o = FloatArray(4); val path = Path()
        val keep = 1f - p("gap")
        for (q in 0 until b.n) {
            val h = hash(q, st, index)
            val d0 = q * b.gap + (h - 0.5f) * b.gap * 0.08f
            val dl = b.gap * keep * (0.85f + 0.3f * h)
            path.reset()
            for (j in 0..4) {
                l.at(d0 + dl * j / 4f, o)
                val wob = (hash(q * 7 + j, st, index + 2) - 0.5f) * w * 0.7f
                val x = o[0] + o[3] * wob; val y = o[1] - o[2] * wob
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            stroke(p, fade(col("color"), 0.88f), w); c.drawPath(path, p)
            if (p("dust") > 0f) {
                for (k in 0 until 4) {
                    l.at(d0 + dl * hash(q, k + st * 3, index + 5), o)
                    val z = (hash(q + k, st, index + 9) - 0.5f) * w * 3.4f
                    fill(p, fade(col("color"), p("dust") * 0.5f * hash(k, q, 4)))
                    c.drawCircle(o[0] + o[3] * z, o[1] - o[2] * z, max(0.5f, w * 0.24f), p)
                }
            }
        }
    }

    // 12. Curling cartoon ocean waves rolling around the element
    edge2(
        EffectType.EDGE_WAVES, "Crashing waves edge",
        "Layered stylized ocean waves with curling white foam crests roll continuously around the outline.",
        listOf(
            size("Wave height", 0.48f),
            n("waves", "Waves around", 4, 24, 10, TrackHint.PLAIN),
            speed("Rolls / loop", -6, 6, 1),
            f("foam", "Foam crest", 0f, 1f, 0.85f, TrackHint.WIDTH),
            f("curl", "Curl", 0f, 1f, 0.6f, TrackHint.ANGLE),
            b("double", "Two layers", true),
        ),
        listOf(
            col("color", "Deep wave", 0xFF0E6BA8),
            col("color2", "Aqua wave", 0xFF36C2FF),
            col("foam", "Foam", 0xFFFFFFFF),
        ),
        away = 0.02f, soft = 0.28f, behind = true,
        // along the middle of the waves, not the shape's edge: at its tips there is no length for them to spread over
        lies = { waveHeight2() * WAVE_MID },
    ) { c, p, l, _ ->
        val hgt = waveHeight2()
        // down to just inside the edge; behind the element further, so that no gap shows in its notches
        val deep = hgt * (WAVE_MID + if (i("layer") == 1) 0.7f else 0.15f)
        val kw = i("waves")
        val o = FloatArray(4)
        val steps = (kw * 16).coerceAtLeast((l.len / 4f).toInt()).coerceAtMost(900)
        fun drawLayer(scaleH: Float, phaseOff: Float, fillCol: Int, drawFoam: Boolean) {
            val wavePath = Path(); val crestPath = Path()
            for (i in 0..steps) {
                val f = i / steps.toFloat()
                val a = TAU * (kw * f - sp * t + phaseOff)
                val curl = sin(a) + 0.35f * p("curl") * sin(2f * a - 0.8f)
                val off = hgt * scaleH * (0.45f + 0.55f * (0.5f + 0.5f * curl)) - hgt * WAVE_MID
                l.at(f * l.len, o)
                val x = o[0] + o[3] * off; val y = o[1] - o[2] * off
                if (i == 0) { wavePath.moveTo(x, y); crestPath.moveTo(x, y) }
                else { wavePath.lineTo(x, y); crestPath.lineTo(x, y) }
            }
            for (i in steps downTo 0) {
                l.at(i / steps.toFloat() * l.len, o)
                wavePath.lineTo(o[0] - o[3] * deep, o[1] + o[2] * deep)
            }
            wavePath.close(); crestPath.close()
            fill(p, fillCol); c.drawPath(wavePath, p)
            if (drawFoam && p("foam") > 0f) {
                stroke(p, col("foam"), max(1f, hgt * 0.2f * p("foam") * scaleH))
                c.drawPath(crestPath, p)
            }
        }
        if (i("double") == 1) drawLayer(1.22f, 0.5f, col("color2"), false)
        drawLayer(1f, 0f, col("color"), true)
    }
}
