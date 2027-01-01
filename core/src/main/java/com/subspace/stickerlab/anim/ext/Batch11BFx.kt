package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Particle and screen overlays, batch 11B (helpers in Batch11AFx.kt). The screen overlays that are one
 * picture (windshield, mirror, rain, cracks) are drawn once over everything the camera sees.
 */

/** A feather along x from -[s] to [s], with its quill and barbs. */
private fun Gx.bK11Feather(c: Canvas, p: Paint, path: Path, s: Float, col: Int, op: Float) {
    path.reset()
    path.moveTo(-s * 0.7f, 0f)
    path.cubicTo(-s * 0.45f, -s * 0.55f, s * 0.45f, -s * 0.5f, s, -s * 0.06f)
    path.lineTo(s * 0.35f, s * 0.04f)
    path.lineTo(s * 0.55f, s * 0.2f)
    path.cubicTo(s * 0.1f, s * 0.45f, -s * 0.5f, s * 0.35f, -s * 0.7f, 0f)
    path.close()
    fill(p, fade(col, op)); c.drawPath(path, p)
    stroke(p, fade(mix(col, 0xFF776655.toInt(), 0.55f), op), max(1f, s * 0.06f))
    c.drawLine(-s * 1.05f, s * 0.08f, s * 0.85f, -s * 0.06f, p)
    stroke(p, fade(mix(col, 0xFF776655.toInt(), 0.35f), 0.8f * op), max(0.7f, s * 0.025f))
    for (j in 0 until 5) {
        val x = -s * 0.45f + j * s * 0.24f
        c.drawLine(x, 0f, x + s * 0.2f, -s * 0.26f, p); c.drawLine(x, 0f, x + s * 0.2f, s * 0.2f, p)
    }
}

/** Where a set anchor is, else the point ([fx], [fy]) of the frame: the screen overlays' impact points. */
private fun Gx.bK11FramePoint(fx: Float, fy: Float) =
    (if (m.anchor.mode == AnchorMode.DEFAULT) null else ctx.anchor(m.anchor))
        ?: android.graphics.PointF(frame.left + frame.width() * fx, frame.top + frame.height() * fy)

internal fun GenReg.batch11BFx() {
    val O = EffectGroup.OVERLAY
    val K = EffectGroup.REACTION
    fun cnt(label: String, def: Int, mx: Int) = n("count", label, 1, mx, def, TrackHint.PLAIN)

    fx(
        EffectType.WATER_BALLOON_BURST, "Water balloon burst", K,
        "A water balloon swells, then bursts into spraying droplets.",
        listOf(amount(def = 0.9f), cnt("Droplets", 70, 180), size("Balloon size", 0.45f), speed("Bursts / loop", 1, 4, 1), seed(),
            f("reach", "Spray", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("gravity", "Falls", -1f, 3f, 1f, TrackHint.HEIGHT), n("shreds", "Rubber shreds", 0, 16, 6, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.32f); val e = elem; val path = Path()
            val water = col("water"); val rubber = col("color")
            val br = e * (0.12f + 0.16f * p("size"))
            val q = fr(sp * t)
            val pop = 0.34f
            if (q < pop) {
                val g = q / pop
                val r = br * (0.35f + 0.65f * sm(0f, 0.8f, g))
                val wob = 0.12f * sin(TAU * 4f * g) * (0.3f + g)
                val rx = r * (1f + wob); val ry = r * (1.1f - wob)
                val y = at.y - e * 0.16f * (1f - g * g)
                path.reset(); path.addOval(at.x - rx, y - ry, at.x + rx, y + ry, Path.Direction.CW)
                fill(p, fade(rubber, 0.92f * op)); c.drawPath(path, p)
                path.reset(); path.moveTo(at.x, y - ry); path.lineTo(at.x - r * 0.18f, y - ry - r * 0.25f); path.lineTo(at.x + r * 0.18f, y - ry - r * 0.25f); path.close()
                c.drawPath(path, p)
                stroke(p, fade(mix(rubber, 0xFF000000.toInt(), 0.35f), op), max(1f, r * 0.06f)); c.drawOval(at.x - rx, y - ry, at.x + rx, y + ry, p)
                fill(p, fade(-1, 0.75f * op)); c.drawOval(at.x - rx * 0.6f, y - ry * 0.68f, at.x - rx * 0.22f, y - ry * 0.2f, p)
            } else {
                val v = (q - pop) / (1f - pop)
                val out = 1f - (1f - v).pow(3)
                val life = 1f - sm(0.6f, 1f, v)
                // the slosh left in the air
                val slosh = 1f - sm(0f, 0.4f, v)
                if (slosh > 0f) {
                    path.reset()
                    for (j in 0 until 24) {
                        val a = TAU * j / 24f
                        val d = br * (0.8f + 1.6f * out) * (if (j % 2 == 0) 1f + 0.4f * hash(j, 9) else 0.55f)
                        if (j == 0) path.moveTo(at.x + cos(a) * d, at.y + sin(a) * d) else path.lineTo(at.x + cos(a) * d, at.y + sin(a) * d)
                    }
                    path.close()
                    fill(p, fade(water, 0.7f * slosh * op)); c.drawPath(path, p)
                    stroke(p, fade(-1, slosh * op), max(1f, br * 0.07f)); c.drawPath(path, p)
                }
                for (k in 0 until i("count")) {
                    val a = TAU * hash(k, 1)
                    val d = br * 0.6f + e * (0.25f + 0.55f * hash(k, 2)) * out * p("reach")
                    val x = at.x + cos(a) * d
                    val y = at.y + sin(a) * d * 0.75f + e * 0.55f * v * v * p("gravity")
                    val vx = cos(a) * 3f * (1f - v) * (1f - v) * (0.25f + 0.55f * hash(k, 2))
                    val vy = sin(a) * 2.2f * (1f - v) * (1f - v) * (0.25f + 0.55f * hash(k, 2)) + 1.1f * v
                    val r = max(1.3f, e * (0.008f + 0.022f * hash(k, 3) * hash(k, 3))) * (1f - 0.4f * v)
                    stroke(p, fade(water, life * op), r * 1.3f); c.drawLine(x - vx * e * 0.045f, y - vy * e * 0.045f, x, y, p)
                    fill(p, fade(water, life * op)); c.drawCircle(x, y, r, p)
                    fill(p, fade(-1, life * op)); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.38f, p)
                }
                // shreds of rubber
                val shreds = i("shreds")
                for (k in 0 until shreds) {
                    val a = TAU * (k / shreds.toFloat() + hash(k, 4) * 0.1f)
                    val x = at.x + cos(a) * (br + e * 0.22f * out); val y = at.y + sin(a) * (br + e * 0.22f * out) + e * 0.8f * v * v
                    c.save(); c.translate(x, y); c.rotate(360f * (hash(k, 5) + v))
                    path.reset(); path.moveTo(-br * 0.3f, -br * 0.1f); path.quadTo(0f, -br * 0.4f, br * 0.3f, -br * 0.05f); path.quadTo(0f, br * 0.05f, -br * 0.3f, -br * 0.1f); path.close()
                    fill(p, fade(rubber, life * op)); c.drawPath(path, p)
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("color", "Balloon", 0xFFFF4D6D), col("water", "Water", 0xFF55BFFF)), blend = ModBlend.OVER, clip = false,
        anchor = "Burst point",
    )
    fx(
        EffectType.FEATHER_FIGHT, "Feather pillow fight", O,
        "Feathers puffing and floating in the air.",
        listOf(amount(def = 0.95f), cnt("Puffs", 3, 8), size("Feather size", 0.45f), speed("Puffs / loop", 1, 4, 1), seed(),
            n("per", "Feathers per puff", 4, 40, 18, TrackHint.PLAIN), f("reach", "Spread", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("fall", "Falls", -2f, 3f, 1f, TrackHint.HEIGHT),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color"); val path = Path()
            val base = max(4f, u * (0.025f + 0.05f * p("size")))
            val puffs = i("count"); val per = i("per")
            bK11Tiled(c) {
                for (k in 0 until puffs) {
                    val q = fr(sp * t + k / puffs.toFloat())
                    val sx = f.left + (k * 0.618f + hash(0, 2)) % 1f * f.width()
                    val sy = f.top + (k * 0.414f + hash(0, 3)) % 1f * f.height()
                    val life = sm(0f, 0.05f, q) * (1f - sm(0.68f, 1f, q))
                    if (life <= 0f) continue
                    val out = 1f - (1f - q).pow(4)
                    for (j in 0 until per) {
                        val h = k * 64 + j
                        val a = TAU * (j / per.toFloat() + hash(h, 4) * 0.1f)
                        val d = u * (0.06f + 0.22f * hash(h, 5)) * out * p("reach")
                        val sway = sin(TAU * (q * 2f + hash(h, 6)))
                        val x = sx + cos(a) * d + u * 0.04f * sway * q
                        val y = sy + sin(a) * d + u * 0.2f * q * q * p("fall")
                        val s = base * (0.55f + 0.75f * hash(h, 7))
                        val turn = 360f * hash(h, 8) + 45f * sway + 140f * out * (hash(h, 9) - 0.5f)
                        bK11Wrap(x, y, s * 1.2f) { xx, yy ->
                            c.save(); c.translate(xx, yy); c.rotate(turn)
                            bK11Feather(c, p, path, s, cc, life * op)
                            c.restore()
                        }
                    }
                    // the burst of down where the pillows met
                    val burst = 1f - sm(0.02f, 0.2f, q)
                    if (burst > 0f) for (j in 0 until 14) {
                        val a = TAU * hash(k, j, 10); val d = u * 0.09f * sm(0f, 0.2f, q) * hash(k, j, 11)
                        bK11Wrap(sx + cos(a) * d, sy + sin(a) * d, u * 0.05f) { xx, yy -> bK11Glow(c, p, xx, yy, u * 0.035f, fade(cc, burst * sm(0f, 0.02f, q) * op)) }
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Feathers", 0xFFFFFCF4)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SOAP_FOAM, "Soap foam float", O,
        "White foam clumps rising and popping.",
        listOf(amount(def = 0.9f), cnt("Clumps", 10, 30), size("Clump size", 0.5f), speed("Rises / loop", 1, 4, 1), seed(),
            n("bubbles", "Bubbles per clump", 3, 30, 16, TrackHint.PLAIN), f("rise", "Rise", -2f, 2.5f, 1f, TrackHint.HEIGHT), f("rainbow", "Rainbow shimmer", 0f, 1f, 0f, TrackHint.RAINBOW),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color")
            val base = max(6f, u * (0.03f + 0.07f * p("size")))
            val bubbles = i("bubbles"); val rainbow = p("rainbow")
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val q = fr(sp * t + hash(k, 1))
                    val s = base * (0.6f + 0.8f * hash(k, 2))
                    val x = f.left + hash(k, 3) * f.width() + u * 0.025f * sin(TAU * (q + hash(k, 4)))
                    val y = f.top + hash(k, 5) * f.height() + (0.5f - q) * f.height() * 0.4f * p("rise")
                    val grow = sm(0f, 0.12f, q)
                    for (j in 0 until bubbles) {
                        val h = k * 32 + j
                        val a = j * 2.399963f
                        val d = s * sqrt((j + 0.5f) / bubbles)
                        val bx = x + cos(a) * d * 1.35f; val by = y + sin(a) * d * 0.85f + s * 0.04f * sin(TAU * (3f * t + hash(h, 6)))
                        val r = s * (0.24f + 0.24f * hash(h, 7)) * grow
                        val popAt = 0.62f + 0.33f * hash(h, 8)
                        if (q < popAt) {
                            bK11Wrap(bx, by, r * 1.5f) { xx, yy ->
                                fill(p, fade(if (rainbow > 0f) mix(cc, fromHsv(hash(h, 9) + sp * t, 0.6f, 1f), rainbow) else cc, 0.82f * op)); c.drawCircle(xx, yy, r, p)
                                stroke(p, fade(mix(cc, col("edge"), 0.6f), 0.85f * op), max(1f, r * 0.09f)); c.drawCircle(xx, yy, r, p)
                                stroke(p, fade(-1, op), max(1f, r * 0.16f)); c.drawArc(xx - r * 0.65f, yy - r * 0.65f, xx + r * 0.65f, yy + r * 0.65f, 195f, 75f, false, p)
                            }
                        } else if (q < popAt + 0.05f) {
                            val e = (q - popAt) / 0.05f
                            bK11Wrap(bx, by, r * 2.5f) { xx, yy ->
                                stroke(p, fade(cc, (1f - e) * op), max(1f, r * 0.14f))
                                for (m in 0 until 6) {
                                    val b = TAU * m / 6f
                                    c.drawLine(xx + cos(b) * r * (1f + e * 0.7f), yy + sin(b) * r * (1f + e * 0.7f), xx + cos(b) * r * (1.3f + e), yy + sin(b) * r * (1.3f + e), p)
                                }
                            }
                        }
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Foam", 0xFFF4FAFF), col("edge", "Outline", 0xFF5F86B8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DRAGONFLIES, "Dragonfly flight", O,
        "Iridescent insects darting in loops.",
        listOf(amount(def = 0.95f), cnt("Dragonflies", 6, 16), size("Size", 0.45f), n("darts", "Darts / loop", 2, 8, 4, TrackHint.SPEED), ang("hue", "Hue shift", 0f), seed(),
            f("range", "Dart distance", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("variety", "Color variety", 0f, 1f, 1f, TrackHint.HUE), f("wings", "Wing length", 0.5f, 2f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val s = max(6f, u * (0.035f + 0.06f * p("size"))); val path = Path()
            val darts = i("darts")
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val hx = f.left + (k * 0.618f + hash(0, 1)) % 1f * f.width()
                    val hy = f.top + (k * 0.367f + hash(0, 2)) % 1f * f.height()
                    fun wx(j: Int) = hx + (hash(k, Math.floorMod(j, darts), 3) - 0.5f) * u * 0.5f * p("range")
                    fun wy(j: Int) = hy + (hash(k, Math.floorMod(j, darts), 4) - 0.5f) * u * 0.32f * p("range")
                    val q = fr(t + hash(k, 5)) * darts
                    val j = q.toInt(); val g = q - j
                    // hover, then dart to the next point
                    val go = sm(0.45f, 0.9f, g)
                    val x = lerp(wx(j), wx(j + 1), go) + u * 0.004f * sin(TAU * (9f * t + hash(k, 6)))
                    val y = lerp(wy(j), wy(j + 1), go) + u * 0.006f * sin(TAU * (7f * t + hash(k, 7)))
                    // turn toward where it goes next while it hovers
                    val a0 = atan2(wy(j) - wy(j - 1), wx(j) - wx(j - 1)); val a1 = atan2(wy(j + 1) - wy(j), wx(j + 1) - wx(j))
                    var da = a1 - a0
                    while (da > PIF) da -= TAU
                    while (da < -PIF) da += TAU
                    val head = (a0 + da * sm(0.1f, 0.45f, g)) * 180f / PIF
                    val hue = 0.48f + 0.32f * hash(k, 8) * p("variety") + p("hue") / 360f
                    val flap = sin(TAU * (30f * t + hash(k, 9)))
                    val sz = s * (0.75f + 0.5f * hash(k, 10))
                    bK11Wrap(x, y, sz * max(2f, 2f * p("wings"))) { xx, yy ->
                        c.save(); c.translate(xx, yy); c.rotate(head)
                        for (side in -1..1 step 2) for (w in 0..1) {
                            c.save(); c.translate(sz * (0.22f - w * 0.24f), 0f)
                            c.rotate(side * (90f + w * 22f + 16f * flap * (if (w == 0) 1f else -1f)))
                            val len = sz * (1.15f - w * 0.12f) * p("wings")
                            fill(p, fade(fromHsv(hue + 0.12f + 0.12f * flap, 0.6f, 1f), 0.7f * op))
                            c.drawOval(0f, -sz * 0.17f, len, sz * 0.17f, p)
                            stroke(p, fade(-1, 0.85f * op), max(0.8f, sz * 0.025f)); c.drawOval(0f, -sz * 0.17f, len, sz * 0.17f, p)
                            c.drawLine(0f, 0f, len * 0.85f, 0f, p)
                            c.restore()
                        }
                        for (m in 0 until 9) {
                            val shade = fromHsv(hue + m * 0.03f + 0.08f * sin(TAU * (t * 2f + m * 0.1f)), 0.85f, if (m % 2 == 0) 0.95f else 0.6f)
                            fill(p, fade(shade, op)); c.drawCircle(-sz * (0.05f + m * 0.14f), 0f, sz * (0.105f - m * 0.006f), p)
                        }
                        fill(p, fade(fromHsv(hue, 0.8f, 0.8f), op)); c.drawOval(-sz * 0.1f, -sz * 0.18f, sz * 0.42f, sz * 0.18f, p)
                        fill(p, fade(fromHsv(hue + 0.4f, 0.7f, 0.9f), op)); c.drawCircle(sz * 0.46f, -sz * 0.11f, sz * 0.12f, p); c.drawCircle(sz * 0.46f, sz * 0.11f, sz * 0.12f, p)
                        fill(p, fade(-1, op)); c.drawCircle(sz * 0.49f, -sz * 0.14f, sz * 0.035f, p)
                        c.restore()
                    }
                }
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.MOTH_SWARM, "Moth swarm light", K,
        "Moths circling a bright point.",
        listOf(amount(def = 0.95f), cnt("Moths", 14, 40), size("Moth size", 0.45f), f("light", "Light", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Laps / loop", 1, 5, 2), seed(),
            f("reach", "Flight distance", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), b("reverse", "Circle the other way", false),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.78f, 0.18f); val e = elem; val lamp = col("color"); val path = Path()
            val flick = 0.9f + 0.1f * tnoise(5, 0.3f)
            val light = p("light")
            if (light > 0f) {
                bK11Glow(c, p, at.x, at.y, e * (0.35f + 0.4f * light) * flick, fade(lamp, light * op))
                bK11Glow(c, p, at.x, at.y, e * 0.14f * flick, fade(mix(lamp, -1, 0.6f), op))
            }
            fill(p, fade(-1, op)); c.drawCircle(at.x, at.y, max(2f, e * 0.035f), p)
            val base = max(3f, e * (0.028f + 0.05f * p("size")))
            for (k in 0 until i("count")) {
                val dir = if ((k % 3 == 0) != (p("reverse") > 0.5f)) -1f else 1f
                val laps = (1 + k % 2) * sp
                val a = TAU * (dir * laps * t + hash(k, 1))
                val r = e * (0.08f + 0.36f * hash(k, 2)) * p("reach") * (1f + 0.35f * sin(TAU * ((2 + k % 3) * t + hash(k, 3))))
                val tilt = TAU * hash(k, 4)
                val lx = cos(a) * r; val ly = sin(a) * r * (0.35f + 0.5f * hash(k, 5))
                val x = at.x + lx * cos(tilt) - ly * sin(tilt) + e * 0.015f * sin(TAU * (11f * t + hash(k, 6)))
                val y = at.y + lx * sin(tilt) + ly * cos(tilt) + e * 0.015f * cos(TAU * (13f * t + hash(k, 7)))
                val flap = abs(sin(TAU * (17f * t + hash(k, 8))))
                val s = base * (0.65f + 0.7f * hash(k, 9))
                c.save(); c.translate(x, y); c.rotate(atan2(at.y - y, at.x - x) * 180f / PIF + 90f)
                val wing = mix(col("wing2"), col("wing"), hash(k, 10))
                for (side in -1..1 step 2) {
                    c.save(); c.scale(side * (0.3f + 0.7f * flap), 1f)
                    path.reset(); path.moveTo(0f, -s * 0.3f); path.quadTo(s * 0.9f, -s * 1.3f, s * 1.45f, -s * 0.55f); path.quadTo(s * 0.9f, s * 0.05f, 0f, s * 0.15f); path.close()
                    fill(p, fade(wing, op)); c.drawPath(path, p)
                    stroke(p, fade(0xFF3A2C1E.toInt(), op), max(0.8f, s * 0.08f)); c.drawPath(path, p)
                    path.reset(); path.moveTo(0f, 0f); path.quadTo(s * 1.1f, s * 0.1f, s * 0.75f, s * 0.8f); path.quadTo(s * 0.25f, s * 0.75f, 0f, s * 0.3f); path.close()
                    fill(p, fade(mix(wing, 0xFF5A4430.toInt(), 0.3f), op)); c.drawPath(path, p)
                    fill(p, fade(0xFF4A3624.toInt(), op)); c.drawCircle(s * 0.8f, -s * 0.6f, s * 0.15f, p)
                    c.restore()
                }
                fill(p, fade(0xFF3A2C1E.toInt(), op)); c.drawOval(-s * 0.17f, -s * 0.55f, s * 0.17f, s * 0.65f, p)
                stroke(p, fade(0xFF3A2C1E.toInt(), op), max(0.8f, s * 0.07f))
                c.drawLine(0f, -s * 0.5f, -s * 0.4f, -s * 1f, p); c.drawLine(0f, -s * 0.5f, s * 0.4f, -s * 1f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFD877), col("wing", "Wings", 0xFFD8C6A0), col("wing2", "Darker wings", 0xFF9A8468)), blend = ModBlend.OVER, clip = false,
        anchor = "Light",
    )
    fx(
        EffectType.BAT_COLONY, "Bat colony exit", O,
        "Dark bats streaming across the sky.",
        listOf(amount(def = 0.95f), cnt("Bats", 44, 160), size("Bat size", 0.45f), f("height", "Stream height", 0f, 1f, 0.3f).down(), speed("Passes / loop", 1, 4, 1), seed(),
            ch("dir", "Direction", 0, "To the right", "To the left"), f("spread", "Stream width", 0.2f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("wave", "Wave height", 0f, 4f, 1f, TrackHint.HEIGHT),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color"); val path = Path(); val left = i("dir") == 1
            val base = max(3f, u * (0.014f + 0.038f * p("size")))
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val q = fr(sp * t + hash(k, 1))
                    val x = f.left + (if (left) 1f - q else q) * f.width()
                    val spread = hash(k, 2) - 0.5f
                    val y = f.top + f.height() * (p("height") + 0.13f * sin(TAU * (q + 0.1f)) * p("wave") + spread * spread * spread * 2.2f * p("spread") + 0.16f * spread * p("spread")) +
                        u * 0.02f * sin(TAU * ((2 + k % 3) * t + hash(k, 3)))
                    val s = base * (0.45f + 0.9f * hash(k, 4) * hash(k, 4) + 0.2f)
                    val flap = sin(TAU * ((9 + k % 4) * t + hash(k, 5)))
                    val tilt = 14f * cos(TAU * (q + 0.1f)) * (if (left) -1f else 1f)
                    bK11Wrap(x, y, s * 2.4f) { xx, yy ->
                        c.save(); c.translate(xx, yy); c.rotate(tilt)
                        path.reset()
                        val tip = -s * 1.1f * flap
                        path.moveTo(0f, -s * 0.2f)
                        path.quadTo(s, -s * 0.5f + tip * 0.8f, s * 2.1f, tip)
                        path.quadTo(s * 1.55f, tip * 0.5f + s * 0.05f, s * 1.3f, tip * 0.55f + s * 0.4f)
                        path.quadTo(s * 1f, tip * 0.3f + s * 0.1f, s * 0.7f, tip * 0.25f + s * 0.45f)
                        path.quadTo(s * 0.4f, s * 0.15f, 0f, s * 0.4f)
                        path.quadTo(-s * 0.4f, s * 0.15f, -s * 0.7f, tip * 0.25f + s * 0.45f)
                        path.quadTo(-s * 1f, tip * 0.3f + s * 0.1f, -s * 1.3f, tip * 0.55f + s * 0.4f)
                        path.quadTo(-s * 1.55f, tip * 0.5f + s * 0.05f, -s * 2.1f, tip)
                        path.quadTo(-s, -s * 0.5f + tip * 0.8f, 0f, -s * 0.2f)
                        path.close()
                        fill(p, fade(cc, op)); c.drawPath(path, p)
                        c.drawCircle(0f, -s * 0.22f, s * 0.27f, p)
                        path.reset(); path.moveTo(-s * 0.26f, -s * 0.25f); path.lineTo(-s * 0.2f, -s * 0.7f); path.lineTo(-s * 0.02f, -s * 0.42f)
                        path.lineTo(s * 0.02f, -s * 0.42f); path.lineTo(s * 0.2f, -s * 0.7f); path.lineTo(s * 0.26f, -s * 0.25f); path.close()
                        c.drawPath(path, p)
                        c.restore()
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Bats", 0xFF17101F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.MURMURATION, "Starling murmuration", O,
        "A flock shaping flowing waves.",
        listOf(amount(def = 0.9f), cnt("Birds", 700, 1800), size("Flock thickness", 0.5f), f("wave", "Wave height", 0f, 1f, 0.5f), speed("Passes / loop", 1, 3, 1), seed(),
            ch("dir", "Direction", 0, "To the right", "To the left"), f("height", "Height", 0f, 1f, 0.48f, TrackHint.HEIGHT), f("bird", "Bird size", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color")
            val s = max(1.5f, u * 0.0075f) * p("bird"); val way = if (i("dir") == 1) -1f else 1f
            val thick = f.height() * (0.07f + 0.2f * p("size")); val amp = f.height() * (0.05f + 0.18f * p("wave"))
            val path = Path()
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val x0 = fr(hash(k, 1) + sp * t)
                    // bunches and gaps along the flock, moving with their own rhythm
                    val x = x0 + 0.045f * sin(TAU * (2f * x0 - sp * t + 0.2f))
                    val b = hash(k, 2) - 0.5f; val bb = b + hash(k, 3) - 0.5f
                    val env = 0.25f + 0.75f * (0.5f + 0.5f * sin(TAU * (x - 2f * sp * t))).pow(1.5f)
                    val twist = cos(TAU * (x + sp * t + bb * 0.25f))
                    val yc = p("height") * f.height() + amp * sin(TAU * (x - sp * t)) + amp * 0.5f * sin(TAU * (2f * x + sp * t + 0.3f))
                    val y = yc + bb * thick * env * (0.45f + 0.55f * abs(twist)) * 2f
                    val flap = sin(TAU * (6f * t + hash(k, 4)))
                    val sz = s * (0.6f + 0.8f * hash(k, 5))
                    bK11Wrap(f.left + x * f.width() * way, f.top + y, sz * 3f) { xx, yy ->
                        path.moveTo(xx - sz * 1.7f, yy - sz * flap)
                        path.lineTo(xx, yy + sz * 0.2f)
                        path.lineTo(xx + sz * 1.7f, yy - sz * flap)
                    }
                }
                stroke(p, fade(cc, op), max(1f, s * 0.75f)); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Birds", 0xFF15131F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FILM_DUST_PASS, "Film dust pass", O,
        "Little white hairs and specks flick across.",
        listOf(amount(def = 0.85f), cnt("Specks", 30, 100), n("hairs", "Hairs", 0, 12, 4, TrackHint.PLAIN), n("flicks", "Flicks / loop", 4, 30, 16, TrackHint.SPEED), seed(),
            f("size", "Speck size", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("hair", "Hair length", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), n("scratches", "Scratches", 0, 8, 1, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color"); val path = Path()
            val fl = step(i("flicks"))
            val px1 = max(1f, u * 0.0035f)
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val x = f.left + hash(fl, k, 1) * f.width(); val y = f.top + hash(fl, k, 2) * f.height()
                    val big = hash(fl, k, 3)
                    val r = px1 * (0.6f + 4f * big * big * big) * p("size")
                    bK11Wrap(x, y, r * 2f) { xx, yy ->
                        fill(p, fade(cc, (0.55f + 0.45f * hash(fl, k, 4)) * op))
                        c.drawOval(xx - r, yy - r * 0.7f, xx + r, yy + r * 0.7f, p)
                        if (big > 0.6f) c.drawCircle(xx + r * 0.9f, yy + r * 0.5f, r * 0.45f, p)
                    }
                }
                for (k in 0 until i("hairs")) {
                    if (hash(fl, k, 5) < 0.25f) continue
                    val x = f.left + hash(fl, k, 6) * f.width(); val y = f.top + hash(fl, k, 7) * f.height()
                    val len = u * (0.05f + 0.13f * hash(fl, k, 8)) * p("hair")
                    var a = TAU * hash(fl, k, 9)
                    var hx = 0f; var hy = 0f
                    path.reset(); path.moveTo(x, y)
                    val curl = (hash(fl, k, 10) - 0.5f) * 1.1f
                    val segs = 12
                    for (j in 0 until segs) {
                        a += curl * 0.5f + (hash(k, j, 11) - 0.5f) * 0.6f
                        hx += cos(a) * len / segs; hy += sin(a) * len / segs
                        path.lineTo(x + hx, y + hy)
                    }
                    bK11Wrap(x, y, len * 1.2f) { xx, yy ->
                        c.save(); c.translate(xx - x, yy - y)
                        stroke(p, fade(0xFF000000.toInt(), 0.3f * op), px1 * 2.6f); c.drawPath(path, p)
                        stroke(p, fade(cc, op), px1 * 1.3f); c.drawPath(path, p)
                        c.restore()
                    }
                }
                // long scratches jumping about
                for (k in 0 until i("scratches")) if (hash(fl, k, 12) < 0.55f) {
                    val x = f.left + hash(fl, k, 13) * f.width()
                    stroke(p, fade(cc, 0.4f * op), px1 * 0.8f)
                    c.drawLine(x, f.top, x, f.bottom, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Dust", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DIRTY_WINDSHIELD, "Dirty windshield", K,
        "Grime streaks that a wiper clears and refills.",
        listOf(amount(def = 0.8f), f("grime", "Grime", 0f, 1f, 0.6f, TrackHint.OPACITY), b("blade", "Show wiper", true), speed("Wipes / loop", 1, 4, 1), seed(),
            ch("pivot", "Wiper turns", 0, "In the middle", "At the left", "At the right"), n("spots", "Mud spots", 0, 20, 7, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val v = seen ?: f; val g = p("grime"); val cc = col("color")
            val fw = max(1f, f.width()); val fh = max(1f, f.height())
            val pivot = i("pivot")
            val pvx = f.left + fw * (when (pivot) { 1 -> 0f; 2 -> 1f; else -> 0.5f }); val pvy = f.bottom
            val r1 = min(fh * 1.02f, fw * 0.85f); val r0 = r1 * 0.22f
            val a0 = when (pivot) { 1 -> 266f; 2 -> 176f; else -> 196f }; val span = if (pivot == 0) 148f else 98f
            val q = fr(sp * t)
            val out = 0.6f
            val refill = 0.38f
            val layer = c.saveLayer(v, null)
            // a brown film, smudges, spots and runs over all that is seen
            fill(p, fade(cc, 0.45f * g * op)); c.drawRect(v, p)
            val cell = max(8f, min(fw, fh) / 5f)
            val i0 = floor((v.left - f.left) / cell).toInt() - 1; val i1 = ceil((v.right - f.left) / cell).toInt()
            val j0 = floor((v.top - f.top) / cell).toInt() - 1; val j1 = ceil((v.bottom - f.top) / cell).toInt()
            for (j in j0..j1) for (ix in i0..i1) {
                val x = f.left + (ix + hash(ix, j, 1)) * cell; val y = f.top + (j + hash(ix, j, 2)) * cell
                bK11Glow(c, p, x, y, cell * (0.45f + 0.5f * hash(ix, j, 3)), fade(cc, (0.4f + 0.55f * hash(ix, j, 4)) * g * op))
                for (k in 0 until i("spots")) {
                    fill(p, fade(mix(cc, 0xFF201408.toInt(), 0.4f), (0.4f + 0.5f * hash(ix + k * 37, j, 5)) * g * op))
                    c.drawCircle(x + (hash(ix + k * 37, j, 6) - 0.5f) * cell, y + (hash(ix + k * 37, j, 7) - 0.5f) * cell, max(1f, cell * (0.012f + 0.035f * hash(ix + k * 37, j, 8).pow(2))), p)
                }
                if (hash(ix, j, 9) < 0.6f) {
                    val len = cell * (0.5f + 0.8f * hash(ix, j, 10))
                    stroke(p, fade(cc, 0.55f * g * op), max(1f, cell * (0.03f + 0.04f * hash(ix, j, 11))))
                    c.drawLine(x, y, x + cell * 0.05f, y + len, p)
                    fill(p, fade(cc, 0.75f * g * op)); c.drawCircle(x + cell * 0.05f, y + len, max(1f, cell * 0.04f), p)
                }
            }
            // wipe: each angle is as clear as the time since the blade last passed it is short
            val stops = 40
            val cols = IntArray(stops + 3); val pos = FloatArray(stops + 3)
            for (k in 0..stops) {
                val gg = k / stops.toFloat()
                val t1 = acos((1f - 2f * gg).coerceIn(-1f, 1f)) * out / TAU
                val t2 = out - t1
                val last = if (q >= t2) t2 else if (q >= t1) t1 else t2 - 1f
                val clear = 1f - sm(0.05f, refill, q - last)
                cols[k + 1] = fade(-1, clear * 0.97f)
                pos[k + 1] = 0.001f + gg * span / 360f
            }
            cols[0] = cols[1]; pos[0] = 0f
            cols[stops + 2] = cols[stops + 1]; pos[stops + 2] = 1f
            val sweep = SweepGradient(pvx, pvy, cols, pos)
            val mx = Matrix(); mx.setRotate(a0, pvx, pvy); sweep.setLocalMatrix(mx)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = r1 - r0
            p.shader = sweep; p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            val rm = (r0 + r1) / 2f
            c.drawArc(RectF(pvx - rm, pvy - rm, pvx + rm, pvy + rm), a0, span, false, p)
            p.shader = null; p.xfermode = null
            c.restoreToCount(layer)
            if (p("blade") > 0.5f) {
                val prog = if (q < out) 0.5f - 0.5f * cos(TAU * q / out) else 0f
                val a = (a0 + span * prog) * PIF / 180f
                val dx = cos(a); val dy = sin(a)
                // ridge of gathered muck in front of the blade
                stroke(p, fade(cc, 0.7f * g * op), max(4f, u * 0.045f)); c.drawLine(pvx + dx * r0, pvy + dy * r0, pvx + dx * r1, pvy + dy * r1, p)
                stroke(p, fade(col("wiper"), op), max(3f, u * 0.026f)); c.drawLine(pvx + dx * r0, pvy + dy * r0, pvx + dx * r1, pvy + dy * r1, p)
                stroke(p, fade(0xFF3A3A44.toInt(), op), max(2f, u * 0.016f)); c.drawLine(pvx, pvy, pvx + dx * (r0 + r1) * 0.55f, pvy + dy * (r0 + r1) * 0.55f, p)
                fill(p, fade(col("wiper"), op)); c.drawCircle(pvx, pvy, max(3f, u * 0.025f), p)
            }
            true
        },
        colors = listOf(col("color", "Grime", 0xFF7A5A30), col("wiper", "Wiper", 0xFF15151A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.STEAM_MIRROR, "Steamed bathroom mirror", K,
        "A fogged surface with a finger-wiped streak.",
        listOf(amount(def = 0.85f), size("Streak width", 0.5f), f("drops", "Droplets", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Wipes / loop", 1, 3, 1), seed(),
            ch("drawing", "Finger draws", 0, "Heart", "Spiral", "Star", "Zigzag"), f("runs", "Running water", 0f, 3f, 1f, TrackHint.HEIGHT), b("finger", "Show the finger", true),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val v = seen ?: f; val cc = col("color")
            val fw = max(1f, f.width()); val fh = max(1f, f.height())
            val q = fr(sp * t)
            val layer = c.saveLayer(v, null)
            fill(p, fade(cc, 0.78f * op)); c.drawRect(v, p)
            val cell = max(8f, min(fw, fh) / 4f)
            val i0 = floor((v.left - f.left) / cell).toInt() - 1; val i1 = ceil((v.right - f.left) / cell).toInt()
            val j0 = floor((v.top - f.top) / cell).toInt() - 1; val j1 = ceil((v.bottom - f.top) / cell).toInt()
            for (j in j0..j1) for (ix in i0..i1) {
                val x = f.left + (ix + hash(ix, j, 1)) * cell; val y = f.top + (j + hash(ix, j, 2)) * cell
                bK11Glow(c, p, x, y, cell * (0.5f + 0.4f * hash(ix, j, 3)), fade(if (hash(ix, j, 4) < 0.5f) -1 else 0xFF90A4B8.toInt(), 0.35f * op))
            }
            // the finger: a heart drawn in one stroke and a swipe under it, later fogging over again
            val hx = f.left + fw * 0.5f; val hy = f.top + fh * 0.4f; val hs = min(fw, fh) * 0.22f
            val path = Path()
            val drawing = i("drawing")
            if (drawing == 1) {
                for (j in 0..72) {
                    val a = TAU * 2.75f * j / 72f; val d = hs * 1.6f * j / 72f
                    if (j == 0) path.moveTo(hx, hy) else path.lineTo(hx + cos(a) * d, hy + sin(a) * d)
                }
            } else if (drawing == 2) {
                for (j in 0..5) {
                    val a = -PIF / 2f + TAU * 2f * j / 5f; val d = hs * 1.5f
                    if (j == 0) path.moveTo(hx + cos(a) * d, hy + sin(a) * d) else path.lineTo(hx + cos(a) * d, hy + sin(a) * d)
                }
            } else if (drawing == 3) {
                path.moveTo(f.left + fw * 0.12f, f.top + fh * 0.62f)
                for (j in 1..6) path.lineTo(f.left + fw * (0.12f + 0.76f * j / 6f), f.top + fh * (if (j % 2 == 1) 0.3f else 0.62f))
            } else {
                path.moveTo(f.left + fw * 0.1f, f.top + fh * 0.8f)
                path.cubicTo(f.left + fw * 0.3f, f.top + fh * 0.66f, f.left + fw * 0.55f, f.top + fh * 0.88f, hx + hs, hy + hs * 0.6f)
                path.cubicTo(hx + hs * 1.9f, hy - hs * 0.5f, hx + hs * 0.7f, hy - hs * 1.3f, hx, hy - hs * 0.4f)
                path.cubicTo(hx - hs * 0.7f, hy - hs * 1.3f, hx - hs * 1.9f, hy - hs * 0.5f, hx - hs, hy + hs * 0.25f)
                path.lineTo(hx, hy + hs * 1.1f)
            }
            val pm = PathMeasure(path, false)
            val drawn = sm(0f, 0.55f, q)
            val keep = 1f - sm(0.8f, 1f, q)
            val part = Path()
            if (drawn > 0f) pm.getSegment(0f, pm.length * drawn, part, true)
            val wd = max(3f, min(fw, fh) * (0.04f + 0.09f * p("size")))
            val tip = FloatArray(2)
            pm.getPosTan(pm.length * drawn, tip, null)
            if (drawn > 0f && keep > 0f) {
                stroke(p, fade(0xFF000000.toInt(), 0.93f * keep), wd)
                p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                p.maskFilter = BlurMaskFilter(max(1f, wd * 0.08f), BlurMaskFilter.Blur.NORMAL)
                c.drawPath(part, p)
                // water running down from the wiped line
                for (k in 0 until 6) {
                    val d = (k + 0.5f) / 6.5f
                    if (d > drawn) continue
                    val pt = FloatArray(2); pm.getPosTan(pm.length * d, pt, null)
                    val len = fh * (0.04f + 0.14f * hash(k, 5)) * sm(d * 0.55f, d * 0.55f + 0.4f, q) * p("runs")
                    p.maskFilter = null; p.strokeWidth = max(1.5f, wd * 0.16f)
                    c.drawLine(pt[0], pt[1], pt[0], pt[1] + len, p)
                    p.style = Paint.Style.FILL; c.drawCircle(pt[0], pt[1] + len, max(1.5f, wd * 0.14f), p); p.style = Paint.Style.STROKE
                }
                p.xfermode = null; p.maskFilter = null
            }
            c.restoreToCount(layer)
            val beads = p("drops")
            if (beads > 0f) {
                for (j in j0..j1) for (ix in i0..i1) for (k in 0 until 8) {
                    val h = ix + k * 101
                    val x = f.left + (ix + hash(h, j, 6)) * cell; val y = f.top + (j + hash(h, j, 7)) * cell
                    val r = max(1f, cell * (0.008f + 0.03f * hash(h, j, 8).pow(2)))
                    fill(p, fade(0xFF4A6478.toInt(), 0.55f * beads * op)); c.drawCircle(x, y, r, p)
                    fill(p, fade(-1, beads * op)); c.drawCircle(x + r * 0.2f, y + r * 0.25f, r * 0.55f, p)
                }
            }
            if (drawn > 0f && drawn < 1f && p("finger") > 0.5f) {
                // the fingertip
                val fr1 = wd * 0.62f
                c.save(); c.translate(tip[0], tip[1]); c.rotate(-32f)
                fill(p, fade(col("skin"), op)); c.drawRoundRect(-fr1, -fr1, fr1, fr1 * 6f, fr1, fr1, p)
                stroke(p, fade(0xFF9A5E48.toInt(), op), max(1f, fr1 * 0.12f)); c.drawRoundRect(-fr1, -fr1, fr1, fr1 * 6f, fr1, fr1, p)
                fill(p, fade(0xFFF8D6C8.toInt(), op)); c.drawRoundRect(-fr1 * 0.55f, -fr1 * 0.75f, fr1 * 0.55f, fr1 * 0.5f, fr1 * 0.45f, fr1 * 0.45f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Fog", 0xFFD3E0E8), col("skin", "Finger", 0xFFE9A988)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RAIN_ON_CAMERA, "Rain on camera", K,
        "Running droplets distorting the view.",
        listOf(amount(def = 0.9f), cnt("Drops", 26, 80), size("Drop size", 0.45f), f("lens", "Distortion", 0f, 1f, 0.6f), speed("Runs / loop", 1, 4, 1), seed(),
            f("spray", "Fine spray", 0f, 4f, 1f, TrackHint.PLAIN), f("run", "Run length", 0.3f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), f("wind", "Slant", -1f, 1f, 0f, TrackHint.ANGLE),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val v = seen ?: f
            val fw = max(1f, f.width()); val fh = max(1f, f.height())
            val base = max(4f, min(fw, fh) * (0.025f + 0.05f * p("size")))
            val lens = p("lens"); val water = col("color"); val wind = p("wind")
            val path = Path(); val mx = Matrix(); val lp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val i0 = floor((v.left - f.left) / fw).toInt().coerceAtLeast(-2); val i1 = floor((v.right - f.left - 0.5f) / fw).toInt().coerceAtMost(2)
            val j0 = floor((v.top - f.top) / fh).toInt().coerceAtLeast(-2); val j1 = floor((v.bottom - f.top - 0.5f) / fh).toInt().coerceAtMost(2)
            fun drop(x: Float, y: Float, r: Float, stretch: Float, a: Float, refract: Boolean) {
                val ry = r * stretch
                path.reset(); path.addOval(x - r, y - ry, x + r, y + ry, Path.Direction.CW)
                if (refract && lens > 0f) {
                    // the drop shows what is around it, small and upside down
                    c.save(); c.clipPath(path)
                    val k = 1f - lens * 1.6f
                    mx.setScale(k, k, x, y)
                    lp.alpha = (255 * a).toInt()
                    ctx.layer.draw(c, mx, lp)
                    c.restore()
                }
                fill(p, fade(water, 0.22f * a)); c.drawPath(path, p)
                stroke(p, fade(0xFF14202C.toInt(), 0.65f * a), max(1f, r * 0.13f)); c.drawPath(path, p)
                stroke(p, fade(-1, 0.85f * a), max(1f, r * 0.14f))
                c.drawArc(x - r * 0.68f, y - ry * 0.68f, x + r * 0.68f, y + ry * 0.68f, 25f, 100f, false, p)
                fill(p, fade(-1, a)); c.drawCircle(x - r * 0.36f, y - ry * 0.45f, max(0.8f, r * 0.18f), p)
            }
            val total = i("count")
            for (tj in j0..j1) for (ti in i0..i1) {
                val ox = f.left + ti * fw; val oy = f.top + tj * fh
                val tile = (ti + 7) * 31 + tj + 7
                // fine spray that stays
                for (k in 0 until (total * 2 * p("spray")).toInt()) {
                    val x = ox + hash(tile, k, 1) * fw; val y = oy + hash(tile, k, 2) * fh
                    drop(x, y, max(1.2f, base * (0.1f + 0.2f * hash(tile, k, 3))), 1f, op, false)
                }
                // beads that swell and slide off
                for (k in 0 until total) {
                    val q = fr(t + hash(tile, k, 4))
                    val x = ox + hash(tile, k, 5) * fw; val y = oy + hash(tile, k, 6) * fh
                    val r = base * (0.35f + 0.6f * hash(tile, k, 7)) * (0.4f + 0.6f * sm(0f, 0.2f, q))
                    val a = sm(0f, 0.06f, q) * (1f - sm(0.88f, 1f, q)) * op
                    if (a > 0.01f) drop(x, y, r, 1.08f, a, true)
                }
                // running drops with a wet wake
                for (k in 0 until max(2, total / 5)) {
                    val q = fr(sp * t + hash(tile, k, 8))
                    val x0 = ox + (k + hash(tile, k, 9)) / max(2, total / 5) * fw
                    val y0 = oy + hash(tile, k, 10) * fh * 0.55f
                    val run = fh * (0.35f + 0.3f * hash(tile, k, 11)) * p("run")
                    val a = sm(0f, 0.08f, q) * (1f - sm(0.82f, 1f, q)) * op
                    if (a <= 0.01f) continue
                    // it sticks and slips
                    val prog = q * q * 0.7f + 0.3f * q - 0.025f * sin(TAU * 4f * q)
                    val r = base * (0.85f + 0.4f * hash(tile, k, 12))
                    fun wx(s: Float) = x0 + base * 0.45f * sin(TAU * (s * 2.3f + hash(tile, k, 13))) + wind * run * s
                    var px0 = wx(0f); var py0 = y0
                    val segs = 14
                    for (s in 1..segs) {
                        val g = prog * s / segs
                        val px1 = wx(g); val py1 = y0 + run * g
                        stroke(p, fade(-1, 0.3f * a * s / segs), r * 0.5f * (0.4f + 0.6f * s / segs)); c.drawLine(px0, py0, px1, py1, p)
                        px0 = px1; py0 = py1
                    }
                    for (s in 1..4) {
                        val g = prog * s / 5f
                        drop(wx(g), y0 + run * g, r * 0.2f, 1.1f, a, false)
                    }
                    drop(wx(prog), y0 + run * prog, r, 1.3f, a, true)
                }
            }
            true
        },
        colors = listOf(col("color", "Water", 0xFFBFD8EC)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CRACKED_SCREEN, "Cracked screen overlay", K,
        "Spider cracks spreading from an impact.",
        listOf(amount(def = 0.95f), n("rays", "Cracks", 5, 24, 13, TrackHint.PLAIN), size("Reach", 0.6f), speed("Hits / loop", 0, 3, 1), seed(), lineW(),
            f("jag", "Jagged", 0f, 2.5f, 1f, TrackHint.NOISE), f("web", "Rings", 0f, 1f, 0.7f, TrackHint.PLAIN), f("shards", "Glass shards", 0f, 1f, 0.28f, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val at = bK11FramePoint(0.66f, 0.34f)
            val dim = max(f.width(), f.height())
            val reach = dim * (0.35f + 0.9f * p("size"))
            val q = if (sp == 0) 0.5f else fr(sp * t)
            val grow = if (sp == 0) 1f else 1f - (1f - sm(0f, 0.22f, q)).pow(2)
            val a = (if (sp == 0) 1f else 1f - sm(0.86f, 1f, q)) * op
            if (grow <= 0f || a <= 0f) return@draw false
            val rays = i("rays"); val segs = 9; val jag = p("jag")
            val gaps = 0.3f + (0.7f - p("web")); val glass = col("glass")
            val xs = Array(rays) { FloatArray(segs + 1) }; val ys = Array(rays) { FloatArray(segs + 1) }
            for (k in 0 until rays) {
                var ang = TAU * (k + 0.7f * (hash(k, 1) - 0.5f)) / rays
                val len = reach * (0.45f + 0.55f * hash(k, 2))
                xs[k][0] = at.x; ys[k][0] = at.y
                var d = 0f
                for (s in 1..segs) {
                    val nd = len * (s / segs.toFloat()).pow(1.5f)
                    val bend = ang + (hash(k, s, 3) - 0.5f) * 0.55f * jag
                    xs[k][s] = xs[k][s - 1] + cos(bend) * (nd - d); ys[k][s] = ys[k][s - 1] + sin(bend) * (nd - d)
                    d = nd
                }
            }
            val lw = max(1f, u * 0.0042f)
            fun crack(x0: Float, y0: Float, x1: Float, y1: Float, w0: Float) {
                stroke(p, fade(0xFF05080C.toInt(), 0.75f * a), lw * w0 * 1.3f); c.drawLine(x0 + lw, y0 + lw, x1 + lw, y1 + lw, p)
                stroke(p, fade(col("color"), a), lw * w0); c.drawLine(x0, y0, x1, y1, p)
            }
            val path = Path()
            val front = grow * segs
            for (k in 0 until rays) {
                for (s in 0 until segs) {
                    if (s >= front) break
                    val e = min(1f, front - s)
                    val x1 = lerp(xs[k][s], xs[k][s + 1], e); val y1 = lerp(ys[k][s], ys[k][s + 1], e)
                    crack(xs[k][s], ys[k][s], x1, y1, 1.5f - s / segs.toFloat())
                    // a side branch
                    if (s in 2 until segs - 1 && hash(k, s, 4) < 0.3f && e >= 1f) {
                        val dir = atan2(ys[k][s + 1] - ys[k][s], xs[k][s + 1] - xs[k][s]) + (if (hash(k, s, 5) < 0.5f) -0.75f else 0.75f)
                        val bl = reach * 0.09f * (0.4f + hash(k, s, 6))
                        crack(x1, y1, x1 + cos(dir) * bl, y1 + sin(dir) * bl, 0.55f)
                    }
                }
                // the web: broken rings from one ray to the next, with shards catching light
                val n2 = (k + 1) % rays
                for (s in 1..6) {
                    if (s >= front || hash(k, s, 7) < gaps) continue
                    val jit = 0.35f + 0.3f * hash(k, s, 8)
                    val mxp = lerp(xs[k][s], xs[n2][s], jit) * 0.9f + at.x * 0.1f; val myp = lerp(ys[k][s], ys[n2][s], jit) * 0.9f + at.y * 0.1f
                    if (hash(k, s, 9) < p("shards") && s < 5) {
                        path.reset(); path.moveTo(xs[k][s], ys[k][s]); path.lineTo(mxp, myp); path.lineTo(xs[n2][s], ys[n2][s]); path.lineTo(xs[n2][s + 1], ys[n2][s + 1]); path.close()
                        fill(p, fade(glass, (0.1f + 0.22f * hash(k, s, 10)) * a)); c.drawPath(path, p)
                    }
                    crack(xs[k][s], ys[k][s], mxp, myp, 0.7f); crack(mxp, myp, xs[n2][s], ys[n2][s], 0.7f)
                }
            }
            // the crushed middle
            val core = max(4f, dim * 0.03f)
            bK11Glow(c, p, at.x, at.y, core * 2.2f, fade(-1, 0.75f * a))
            for (k in 0 until 18) {
                val b = TAU * (k + hash(k, 11)) / 18f
                val d = core * (0.4f + hash(k, 12))
                crack(at.x, at.y, at.x + cos(b) * d, at.y + sin(b) * d, 0.8f)
            }
            // the flash of the hit
            val flash = if (sp == 0) 0f else 1f - sm(0f, 0.09f, q)
            if (flash > 0f) bK11Glow(c, p, at.x, at.y, dim * 0.3f, fade(-1, flash * sm(0f, 0.01f, q) * op))
            true
        },
        colors = listOf(col("color", "Cracks", 0xFFEAF6FF), col("glass", "Shards", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
        anchor = "Impact",
    )
}
