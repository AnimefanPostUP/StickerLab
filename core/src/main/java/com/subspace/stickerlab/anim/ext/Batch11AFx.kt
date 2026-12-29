package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * Particle overlays, batch 11A. Ambient swarms and rains are [EffectGroup.OVERLAY]: their things wrap at
 * the frame's edges ([bK11Tiled], [bK11Wrap]), so the frame-sized tiles a zoomed-out camera sees join
 * without a seam. Bursts and other single things around the element are [EffectGroup.REACTION]: drawn once.
 */

/** Opacity from the "Strength" setting. */
internal val Gx.bK11Op: Float get() = cl(amt * 1.4f)

/** A soft round glow. */
internal fun bK11Glow(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int) {
    val rr = max(1f, r)
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x, y, rr, col, col and 0xFFFFFF, Shader.TileMode.CLAMP)
    c.drawCircle(x, y, rr, p); p.shader = null
}

/** Draws wrapping things; cut to the frame only while the camera sees past it (the tiles then join). */
internal inline fun Gx.bK11Tiled(c: Canvas, body: () -> Unit) {
    c.save()
    if (ctx.view != null) c.clipRect(frame)
    body()
    c.restore()
}

/** Calls [body] for the thing at ([x], [y]) wrapped into the frame, and for its copies across the edges ([r] = its reach). */
internal inline fun Gx.bK11Wrap(x: Float, y: Float, r: Float, body: (Float, Float) -> Unit) {
    val f = frame
    val fw = max(1f, f.width()); val fh = max(1f, f.height())
    val bx = f.left + fr((x - f.left) / fw) * fw
    val by = f.top + fr((y - f.top) / fh) * fh
    for (j in -1..1) {
        val yy = by + j * fh
        if (yy + r < f.top || yy - r > f.bottom) continue
        for (i in -1..1) {
            val xx = bx + i * fw
            if (xx + r < f.left || xx - r > f.right) continue
            body(xx, yy)
        }
    }
}

private fun bK11Petal(path: Path, s: Float) {
    path.reset()
    path.moveTo(0f, s)
    path.cubicTo(-s * 0.95f, s * 0.35f, -s * 0.75f, -s * 0.8f, -s * 0.22f, -s * 0.9f)
    path.lineTo(0f, -s * 0.6f)
    path.lineTo(s * 0.22f, -s * 0.9f)
    path.cubicTo(s * 0.75f, -s * 0.8f, s * 0.95f, s * 0.35f, 0f, s)
    path.close()
}

internal fun GenReg.batch11AFx() {
    val O = EffectGroup.OVERLAY
    val K = EffectGroup.REACTION
    fun cnt(label: String, def: Int, mx: Int) = n("count", label, 1, mx, def, TrackHint.PLAIN)

    fx(
        EffectType.SPORE_CLOUD, "Spore cloud", O,
        "Glowing spores puffing out and drifting.",
        listOf(amount(def = 0.8f), cnt("Puffs", 5, 12), size("Puff size", 0.45f), speed("Puffs / loop", 1, 4, 1), seed(),
            n("specks", "Spores per puff", 4, 60, 26, TrackHint.PLAIN), f("reach", "Spread", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("rise", "Rise", -1.5f, 3f, 1f, TrackHint.HEIGHT), b("ball", "Puffballs", true),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color")
            val reach = u * (0.12f + p("size") * 0.25f) * p("reach"); val ball = p("ball") > 0.5f
            val path = Path()
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val q = fr(sp * t + k * 0.618f + hash(k, 1) * 0.2f)
                    val sx = f.left + (k * 0.381966f + hash(0, 2)) % 1f * f.width()
                    val sy = f.top + (k * 0.754877f + hash(0, 3)) % 1f * f.height()
                    // the puffball that lets them go
                    val squash = 1f - 0.35f * sm(0f, 0.08f, q) * (1f - sm(0.08f, 0.3f, q))
                    val br = max(3f, u * 0.022f)
                    if (ball) bK11Wrap(sx, sy, br * 3f) { x, y ->
                        bK11Glow(c, p, x, y, br * 2.6f, fade(cc, 0.45f * op))
                        fill(p, fade(mix(cc, 0xFF4A3A55.toInt(), 0.55f), op))
                        path.reset(); path.addOval(x - br * (2f - squash), y - br * squash, x + br * (2f - squash), y + br * squash, Path.Direction.CW)
                        c.drawPath(path, p)
                    }
                    val life = sm(0f, 0.06f, q) * (1f - sm(0.6f, 1f, q))
                    if (life <= 0f) continue
                    val out = 1f - (1f - q).pow(3)
                    for (j in 0 until i("specks")) {
                        val a = TAU * hash(k * 64 + j, 4)
                        val d = reach * (0.2f + 0.8f * hash(k * 64 + j, 5)) * out
                        val x = sx + cos(a) * d + u * 0.02f * sin(TAU * (q * 2f + hash(k * 64 + j, 6))) * q
                        val y = sy + sin(a) * d * 0.7f - reach * 0.7f * q * q * p("rise")
                        val r = max(1.2f, u * (0.003f + 0.006f * hash(k * 64 + j, 7)))
                        bK11Wrap(x, y, r * 3f) { xx, yy ->
                            fill(p, fade(cc, 0.28f * life * op)); c.drawCircle(xx, yy, r * 2.8f, p)
                            fill(p, fade(mix(cc, -1, 0.55f), life * op)); c.drawCircle(xx, yy, r, p)
                        }
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Spores", 0xFF9CF25A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PIXIE_TRAILS, "Pixie trails", K,
        "Tiny lights looping with glittery tails.",
        listOf(amount(def = 0.85f), cnt("Pixies", 3, 7), f("tail", "Tail", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Laps / loop", 1, 4, 1), seed(),
            f("reach", "Loop size", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("hues", "Color difference", 0f, 180f, 67f, TrackHint.HUE, "%.0f°"), b("glitter", "Glitter", true), b("reverse", "Fly the other way", false),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.5f); val e = elem
            val path = Path()
            val steps = 40; val way = if (p("reverse") > 0.5f) -sp else sp; val glitter = p("glitter") > 0.5f
            val span = 0.1f + 0.2f * p("tail")
            for (k in 0 until i("count")) {
                val cc = hueRot(col("color"), k * p("hues"))
                val tilt = TAU * hash(k, 1); val ph = hash(k, 2)
                val rx = e * (0.48f + 0.2f * hash(k, 3)) * p("reach"); val ry = e * (0.16f + 0.22f * hash(k, 4)) * p("reach")
                val ca = cos(tilt); val sa = sin(tilt)
                val drawn = ownTrail(c, steps, max(3f, e * 0.05f), fade(cc, op)) { f, o ->
                    val a = TAU * (way * (t - span * f) + ph)
                    val lx = cos(a) * rx; val ly = sin(a) * ry + sin(3f * a) * e * 0.05f
                    o.set(at.x + lx * ca - ly * sa, at.y + lx * sa + ly * ca)
                }
                for (j in steps downTo 0) {
                    val tt = t - span * j / steps
                    val a = TAU * (way * tt + ph)
                    val lx = cos(a) * rx; val ly = sin(a) * ry + sin(3f * a) * e * 0.05f
                    val x = at.x + lx * ca - ly * sa; val y = at.y + lx * sa + ly * ca
                    val g = 1f - j / (steps + 1f)
                    if (j == 0) {
                        bK11Glow(c, p, x, y, max(4f, e * 0.11f), fade(cc, 0.9f * op))
                        fill(p, fade(-1, op)); c.drawCircle(x, y, max(1.5f, e * 0.018f), p)
                        star(path, x, y, max(3f, e * 0.065f), 4, 0.15f, 0f); c.drawPath(path, p)
                    } else {
                        if (!drawn) {
                            fill(p, fade(cc, 0.3f * g * op)); c.drawCircle(x, y, max(2f, e * 0.04f * g), p)
                            fill(p, fade(mix(cc, -1, 0.4f), min(1f, 1.3f * g) * op)); c.drawCircle(x, y, max(1f, e * 0.022f * g), p)
                        }
                        // glitter shaken off the tail
                        if (!glitter) continue
                        val h1 = hash(k, j, 5); val tw = 0.5f + 0.5f * sin(TAU * (6f * t + h1))
                        val gx = x + (h1 - 0.5f) * e * 0.14f * (1f - g); val gy = y + (hash(k, j, 6) - 0.3f) * e * 0.14f * (1f - g)
                        fill(p, fade(mix(cc, -1, 0.6f), tw * g * op))
                        star(path, gx, gy, max(2f, e * 0.028f) * tw, 4, 0.2f); c.drawPath(path, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFE060)), blend = ModBlend.OVER, clip = false,
        anchor = "Center of the loops",
    )
    fx(
        EffectType.LIGHTNING_BUGS, "Lightning bugs swarm", O,
        "Many slow blinking insects at dusk.",
        listOf(amount(def = 0.8f), cnt("Bugs", 28, 90), size("Bug size", 0.4f), f("dusk", "Dusk", 0f, 1f, 0.45f, TrackHint.OPACITY), speed("Wanders / loop", 1, 3, 1), seed(),
            n("blinks", "Blinks", 0, 4, 1), f("wander", "Wander distance", 0f, 4f, 1f, TrackHint.WIDTH),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val cc = col("color"); val s = max(2f, u * (0.006f + 0.01f * p("size")))
            bK11Tiled(c) {
                if (p("dusk") > 0f) { fill(p, fade(col("night"), 0.55f * p("dusk") * op)); c.drawRect(f, p) }
                for (k in 0 until i("count")) {
                    val a = TAU * (sp * t + hash(k, 1))
                    val x = f.left + hash(k, 2) * f.width() + u * 0.05f * sin(a) * p("wander") + u * 0.02f * sin(2f * a + TAU * hash(k, 3)) * p("wander")
                    val y = f.top + hash(k, 4) * f.height() + u * 0.04f * cos(a + TAU * hash(k, 5)) * p("wander")
                    val q = fr((1 + k % 2) * i("blinks") * t + hash(k, 6))
                    val lit = sm(0f, 0.15f, q) * (1f - sm(0.4f, 0.65f, q))
                    val lean = 25f * cos(a)
                    val sz = s * (0.7f + 0.6f * hash(k, 7))
                    bK11Wrap(x, y, sz * 8f) { xx, yy ->
                        if (lit > 0f) bK11Glow(c, p, xx, yy + sz, sz * (2.6f + 2f * lit), fade(cc, 0.9f * lit * op))
                        c.save(); c.rotate(lean, xx, yy)
                        val flap = abs(sin(TAU * (12f * t + hash(k, 8))))
                        fill(p, fade(0x90D8E0F0.toInt(), op))
                        c.drawOval(xx - sz * 1.8f, yy - sz * (0.5f + flap), xx - sz * 0.1f, yy - sz * 0.1f, p)
                        c.drawOval(xx + sz * 0.1f, yy - sz * (0.5f + flap), xx + sz * 1.8f, yy - sz * 0.1f, p)
                        fill(p, fade(0xFF241C14.toInt(), op))
                        c.drawOval(xx - sz * 0.55f, yy - sz, xx + sz * 0.55f, yy + sz * 0.5f, p)
                        fill(p, fade(mix(0xFF6A6030.toInt(), mix(cc, -1, 0.35f), lit), op))
                        c.drawOval(xx - sz * 0.6f, yy + sz * 0.1f, xx + sz * 0.6f, yy + sz * 1.5f, p)
                        c.restore()
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFFD8FF4A), col("night", "Dusk", 0xFF1A1440)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.NEON_DUST, "Neon dust", O,
        "Colored specks glowing and shimmering.",
        listOf(amount(def = 0.85f), cnt("Specks", 120, 300), size("Speck size", 0.4f), speed("Swirls / loop", 1, 4, 1), seed(),
            ch("shape", "Specks", 0, "Dots", "Stars", "Squares", "Rings"), f("glow", "Glow", 0f, 2f, 1f, TrackHint.OPACITY), f("wander", "Swirl size", 0f, 5f, 1f, TrackHint.WIDTH), n("drift", "Rises / loop", -3, 3, 0),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val base = max(1.2f, u * (0.002f + 0.008f * p("size")))
            val shape = i("shape"); val glow = p("glow"); val path = Path()
            val cols = intArrayOf(col("a"), col("b"), col("c"))
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val a = TAU * (sp * t + hash(k, 1))
                    val x = f.left + hash(k, 2) * f.width() + u * 0.025f * cos(a) * p("wander")
                    val y = f.top + hash(k, 3) * f.height() + u * 0.025f * sin(a) * p("wander") - i("drift") * t * f.height()
                    val tw = 0.5f + 0.5f * sin(TAU * ((2 + k % 3) * t + hash(k, 4)))
                    val big = hash(k, 5); val r = base * (0.5f + 1.3f * big * big)
                    val cc = cols[k % 3]
                    bK11Wrap(x, y, r * 4.5f) { xx, yy ->
                        fill(p, fade(cc, (0.1f + 0.14f * tw) * op * glow)); c.drawCircle(xx, yy, r * 4.2f, p)
                        fill(p, fade(cc, (0.3f + 0.3f * tw) * op * glow)); c.drawCircle(xx, yy, r * 2f, p)
                        fill(p, fade(mix(cc, -1, 0.3f + 0.6f * tw), (0.45f + 0.55f * tw) * op))
                        when (shape) {
                            1 -> { star(path, xx, yy, r * 2.6f, 4, 0.25f); c.drawPath(path, p) }
                            2 -> c.drawRect(xx - r, yy - r, xx + r, yy + r, p)
                            3 -> { p.style = Paint.Style.STROKE; p.strokeWidth = max(1f, r * 0.5f); c.drawCircle(xx, yy, r * 1.6f, p) }
                            else -> c.drawCircle(xx, yy, r, p)
                        }
                    }
                }
            }
            true
        },
        colors = listOf(col("a", "Color 1", 0xFFFF2BD6), col("b", "Color 2", 0xFF22E8FF), col("c", "Color 3", 0xFFA8FF2B)),
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.COIN_SHOWER, "Coin shower", O,
        "Gold coins spinning and bouncing down.",
        listOf(amount(def = 0.9f), cnt("Coins", 18, 60), size("Coin size", 0.45f), f("bounce", "Bounce", 0f, 1f, 0.5f), speed("Falls / loop", 1, 4, 1), seed(),
            ch("face", "Coin face", 0, "Bar", "Star", "Dollar", "Blank"), n("wind", "Drifts sideways", -2, 2, 0), n("spin", "Spins", 0, 4, 1),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val base = max(3f, u * (0.018f + 0.04f * p("size"))); val gold = col("color")
            val dark = mix(gold, 0xFF5A3200.toInt(), 0.55f); val lite = mix(gold, -1, 0.55f)
            val path = Path(); val face = i("face")
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val q = fr(sp * t + hash(k, 1))
                    val r = base * (0.7f + 0.6f * hash(k, 2))
                    // three hops on the way down, each thrown to one side
                    val hop = q * 3f; val hk = hop.toInt(); val hf = hop - hk
                    val up = 4f * hf * (1f - hf)
                    val y = f.top + q * f.height() - up * p("bounce") * f.height() * 0.13f
                    val x = f.left + hash(k, 3) * f.width() + (hash(k, 4) - 0.5f) * u * 0.14f * sin(TAU * q) + i("wind") * q * f.width()
                    val spin = cos(TAU * ((3 + k % 3) * i("spin") * t * sp + hash(k, 5)))
                    val hw = r * max(0.14f, abs(spin)); val tilt = 30f * sin(TAU * (q * 2f + hash(k, 6)))
                    val spark = sm(0.9f, 1f, abs(spin))
                    bK11Wrap(x, y, r * 2f) { xx, yy ->
                        c.save(); c.rotate(tilt, xx, yy)
                        fill(p, fade(dark, op)); c.drawOval(xx - hw + r * 0.18f, yy - r, xx + hw + r * 0.18f, yy + r, p)
                        fill(p, fade(gold, op)); c.drawOval(xx - hw, yy - r, xx + hw, yy + r, p)
                        stroke(p, fade(lite, op), r * 0.12f); c.drawOval(xx - hw * 0.7f, yy - r * 0.7f, xx + hw * 0.7f, yy + r * 0.7f, p)
                        when (face) {
                            0 -> { stroke(p, fade(dark, op), r * 0.16f); c.drawLine(xx, yy - r * 0.35f, xx, yy + r * 0.35f, p) }
                            1, 2 -> {
                                c.save(); c.scale(hw / r, 1f, xx, yy)
                                if (face == 1) { fill(p, fade(dark, op)); star(path, xx, yy, r * 0.5f); c.drawPath(path, p) }
                                else text(c, p, "$", xx, yy, r * 1.1f, fade(dark, op))
                                c.restore()
                            }
                        }
                        c.restore()
                        if (spark > 0f) { fill(p, fade(-1, spark * op)); star(path, xx - hw * 0.5f, yy - r * 0.6f, r * 0.7f * spark, 4, 0.14f); c.drawPath(path, p) }
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Coin", 0xFFFFC72E)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.GEM_RAIN, "Gem rain", O,
        "Colorful gems falling with glints.",
        listOf(amount(def = 0.9f), cnt("Gems", 20, 60), size("Gem size", 0.45f), speed("Falls / loop", 1, 4, 1), ang("hue", "Hue shift", 0f), seed(),
            ch("cut", "Cut", 0, "Mixed", "Diamond", "Octagon", "Hexagon"), f("variety", "Color variety", 0f, 1f, 1f, TrackHint.HUE), b("rise", "Rise instead", false), n("wind", "Drifts sideways", -2, 2, 0),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val base = max(4f, u * (0.026f + 0.05f * p("size")))
            val rise = p("rise") > 0.5f; val kind = i("cut")
            val hues = floatArrayOf(0.98f, 0.6f, 0.37f, 0.78f, 0.12f, 0.5f)
            val path = Path(); val outer = FloatArray(16); val inner = FloatArray(16); val glint = Path()
            bK11Tiled(c) {
                for (k in 0 until i("count")) {
                    val q = fr(sp * t + hash(k, 1))
                    val r = base * (0.65f + 0.7f * hash(k, 2))
                    val x = f.left + hash(k, 3) * f.width() + u * 0.015f * sin(TAU * (q * 2f + hash(k, 4))) + i("wind") * q * f.width()
                    val y = f.top + (if (rise) 1f - q else q) * f.height()
                    val hue0 = hues[k % hues.size]
                    val hh = hue0 + (0.6f - hue0) * (1f - p("variety")) + p("hue") / 360f
                    val cut = if (kind > 0) kind - 1 else k % 3
                    val sides = if (cut == 0) 4 else if (cut == 1) 8 else 6
                    for (j in 0 until sides) {
                        val a = TAU * j / sides + if (cut == 1) TAU / 16f else -TAU / 4f
                        val sx = if (cut == 0) 0.75f else 1f; val sy = if (cut == 1) 0.72f else 1f
                        outer[j * 2] = cos(a) * r * sx; outer[j * 2 + 1] = sin(a) * r * sy
                        inner[j * 2] = outer[j * 2] * 0.5f; inner[j * 2 + 1] = outer[j * 2 + 1] * 0.5f
                    }
                    val tilt = 35f * sin(TAU * (sp * t + hash(k, 5)))
                    val gl = max(0f, sin(TAU * (2f * t + hash(k, 6)))).pow(8)
                    bK11Wrap(x, y, r * 2f) { xx, yy ->
                        c.save(); c.translate(xx, yy); c.rotate(tilt)
                        for (j in 0 until sides) {
                            val jn = (j + 1) % sides
                            val lightness = 0.5f + 0.5f * cos(TAU * (j.toFloat() / sides + t * sp + hash(k, 7)))
                            path.reset()
                            path.moveTo(outer[j * 2], outer[j * 2 + 1]); path.lineTo(outer[jn * 2], outer[jn * 2 + 1])
                            path.lineTo(inner[jn * 2], inner[jn * 2 + 1]); path.lineTo(inner[j * 2], inner[j * 2 + 1]); path.close()
                            fill(p, fade(fromHsv(hh, 0.9f - 0.45f * lightness, 0.55f + 0.45f * lightness), op)); c.drawPath(path, p)
                        }
                        path.reset(); path.moveTo(inner[0], inner[1])
                        for (j in 1 until sides) path.lineTo(inner[j * 2], inner[j * 2 + 1])
                        path.close()
                        fill(p, fade(fromHsv(hh, 0.5f, 1f), op)); c.drawPath(path, p)
                        stroke(p, fade(-1, 0.7f * op), max(1f, r * 0.07f)); c.drawPath(path, p)
                        c.restore()
                        if (gl > 0.02f) { fill(p, fade(-1, op)); star(glint, xx - r * 0.3f, yy - r * 0.4f, r * 1.3f * gl, 4, 0.1f); c.drawPath(glint, p) }
                    }
                }
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PETAL_BURST, "Petal burst", K,
        "Petals explode outward from a point.",
        listOf(amount(def = 0.9f), cnt("Petals", 46, 120), size("Petal size", 0.45f), speed("Bursts / loop", 1, 4, 1), seed(),
            ch("shape", "Shape", 0, "Petals", "Leaves", "Hearts"), f("reach", "Reach", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("gravity", "Falls", -1.5f, 3f, 1f, TrackHint.HEIGHT),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.5f); val e = elem; val cc = col("color"); val path = Path()
            val base = max(2.5f, e * (0.028f + 0.06f * p("size")))
            val total = i("count"); val shape = i("shape")
            for (k in 0 until total) {
                val wave = k % 2
                val q = fr(sp * t + wave * 0.5f + hash(k, 1) * 0.06f)
                val life = sm(0f, 0.04f, q) * (1f - sm(0.65f, 1f, q))
                if (life <= 0f) continue
                val out = 1f - (1f - q).pow(3)
                val a = TAU * (k / total.toFloat() * 2f + hash(k, 2) * 0.12f)
                val d = e * (0.06f + (0.45f + 0.4f * hash(k, 3)) * out) * p("reach")
                val x = at.x + cos(a) * d + e * 0.05f * sin(TAU * (q * 2f + hash(k, 4))) * q
                val y = at.y + sin(a) * d + e * 0.3f * q * q * p("gravity")
                val flip = cos(TAU * (q * 2f + hash(k, 5)))
                c.save(); c.translate(x, y); c.rotate(a * 180f / PIF + 90f + 260f * q * (hash(k, 6) - 0.5f))
                c.scale(0.35f + 0.65f * abs(flip), 1f)
                val ps = base * (0.7f + 0.6f * hash(k, 7))
                when (shape) {
                    1 -> { path.reset(); path.moveTo(0f, ps * 1.2f); path.quadTo(-ps * 0.95f, 0f, 0f, -ps * 1.2f); path.quadTo(ps * 0.95f, 0f, 0f, ps * 1.2f); path.close() }
                    2 -> heart(path, 0f, 0f, ps)
                    else -> bK11Petal(path, ps)
                }
                fill(p, fade(if (flip > 0f) mix(cc, -1, 0.3f * hash(k, 8)) else mix(cc, col("back"), 0.25f), life * op))
                c.drawPath(path, p)
                stroke(p, fade(-1, 0.6f * life * op), max(1f, base * 0.08f)); c.drawLine(0f, base * 0.7f, 0f, -base * 0.2f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Petals", 0xFFFF86B5), col("back", "Back side", 0xFF90104A)), blend = ModBlend.OVER, clip = false,
        anchor = "Burst point",
    )
    fx(
        EffectType.STARDUST_SPIRAL, "Star dust spiral", K,
        "Particles spiral inward then outward.",
        listOf(amount(def = 0.85f), cnt("Stars", 90, 220), size("Spread", 0.5f), n("arms", "Arms", 1, 6, 3, TrackHint.PLAIN), speed("Breaths / loop", 1, 4, 1), seed(),
            f("wind", "Winding", 0f, 4f, 1.3f), f("flat", "Seen from the side", 0.15f, 1f, 0.8f, TrackHint.HEIGHT), f("star", "Star size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), b("reverse", "Turn the other way", false),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.5f); val e = elem; val path = Path()
            val arms = i("arms"); val total = i("count")
            val flat = if (p("reverse") > 0.5f) -p("flat") else p("flat")
            val reach = e * (0.5f + 0.4f * p("size"))
            val c1 = col("color"); val c2 = col("color2")
            for (k in 0 until total) {
                val along = (k / arms + hash(k, 1) * 0.8f) / max(1f, total / arms.toFloat())
                val cc = mix(c1, c2, along)
                var lx = 0f; var ly = 0f
                for (j in 0..1) {
                    val tt = t - j * 0.02f
                    // the whole spiral draws in to the middle and flows out again
                    val breathe = 0.5f + 0.5f * cos(TAU * (sp * tt - along * 0.18f))
                    val r = reach * (0.1f + along * 0.9f) * (0.42f + 0.58f * breathe) + e * 0.04f * (hash(k, 2) - 0.5f)
                    val a = TAU * ((k % arms) / arms.toFloat() + along * p("wind") + sp * tt + 0.18f * sin(TAU * sp * tt)) + 0.3f * (hash(k, 3) - 0.5f)
                    val x = at.x + cos(a) * r; val y = at.y + sin(a) * r * flat
                    if (j == 0) { lx = x; ly = y } else {
                        stroke(p, fade(cc, 0.5f * op), max(1f, e * 0.008f)); c.drawLine(x, y, lx, ly, p)
                    }
                }
                val tw = 0.6f + 0.4f * sin(TAU * (3f * t + hash(k, 4)))
                val s = max(2f, e * (0.02f + 0.034f * hash(k, 5).pow(3))) * tw * p("star")
                fill(p, fade(cc, 0.3f * op)); c.drawCircle(lx, ly, s * 1.4f, p)
                fill(p, fade(mix(cc, -1, 0.5f), op)); star(path, lx, ly, s * 1.5f, 4, 0.28f); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Inner", 0xFFFFE28A), col("color2", "Outer", 0xFF9A7BFF)), blend = ModBlend.OVER, clip = false,
        anchor = "Center of the spiral",
    )
    fx(
        EffectType.SMOKE_RINGS_RISE, "Smoke rings rise", K,
        "Rings of smoke expanding as they float up.",
        listOf(amount(def = 0.85f), cnt("Rings", 4, 8), size("Ring size", 0.5f), speed("Rises / loop", 1, 3, 1), seed(),
            ang(label = "Direction", def = 0f), f("rise", "Travel", 0f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), f("flat", "Seen from above", 0.08f, 1f, 0.36f, TrackHint.HEIGHT), f("thick", "Smoke thickness", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.22f); val e = elem; val cc = col("color")
            val total = i("count")
            val path = Path()
            c.save(); if (p("angle") != 0f) c.rotate(p("angle"), at.x, at.y)
            for (k in 0 until total) {
                val q = fr(sp * t + k / total.toFloat())
                val life = sm(0f, 0.08f, q) * (1f - sm(0.55f, 1f, q))
                if (life <= 0f) continue
                val rx = e * (0.06f + (0.18f + 0.3f * p("size")) * q.pow(0.7f))
                val ry = rx * p("flat")
                val x = at.x + e * 0.1f * sin(TAU * (q + hash(k, 1))) * q
                val y = at.y - e * 0.75f * q * p("rise")
                val th = e * (0.065f + 0.05f * q) * p("thick")
                path.reset()
                val seg = 40
                for (j in 0..seg) {
                    val a = TAU * j / seg
                    val wob = 1f + 0.09f * q * sin(3f * a + TAU * (hash(k, 2) + q)) + 0.06f * sin(5f * a - TAU * (2f * q + hash(k, 3)))
                    val px = x + cos(a) * rx * wob; val py = y + sin(a) * ry * wob
                    if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                stroke(p, fade(cc, 0.75f * life * op), th)
                p.maskFilter = BlurMaskFilter(max(1f, th * 0.55f), BlurMaskFilter.Blur.NORMAL)
                c.drawPath(path, p)
                stroke(p, fade(mix(cc, -1, 0.6f), 0.7f * life * op), max(1f, th * 0.22f)); c.drawPath(path, p)
                // puffs rolling around the ring
                for (j in 0 until 14) {
                    val a = TAU * (j / 14f + q * 0.5f + hash(k, j, 4) * 0.04f)
                    bK11Glow(c, p, x + cos(a) * rx, y + sin(a) * ry, th * (0.7f + 0.6f * hash(k, j, 5)), fade(cc, 0.6f * life * op))
                }
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Smoke", 0xFFD6D8E4)), blend = ModBlend.OVER, clip = false,
        anchor = "Where the rings start",
    )
    fx(
        EffectType.SPARKS_CASCADE, "Sparks cascade", K,
        "Bright sparks falling like a waterfall.",
        listOf(amount(def = 0.9f), cnt("Sparks", 150, 400), size("Curtain width", 0.6f), speed("Falls / loop", 1, 4, 2), seed(),
            ang(label = "Direction", def = 0f), f("fall", "Fall height", 0.3f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), f("splash", "Splash", 0f, 3f, 1f, TrackHint.WIDTH), f("thick", "Spark width", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), b("ledge", "Glowing ledge", true),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, -0.1f); val e = elem; val cc = col("color")
            val half = e * (0.2f + 0.45f * p("size"))
            val drop = max(bounds.bottom + e * 0.08f - at.y, e * 0.6f) * p("fall")
            c.save(); if (p("angle") != 0f) c.rotate(p("angle"), at.x, at.y)
            // the glowing ledge they pour from
            if (p("ledge") > 0.5f) {
                stroke(p, fade(cc, 0.35f * op), e * 0.07f); c.drawLine(at.x - half, at.y, at.x + half, at.y, p)
                stroke(p, fade(mix(cc, -1, 0.7f), op), max(1.5f, e * 0.018f)); c.drawLine(at.x - half, at.y, at.x + half, at.y, p)
            }
            for (k in 0 until i("count")) {
                val q = fr(sp * t + hash(k, 1))
                val x0 = at.x + (hash(k, 2) - 0.5f) * 2f * half
                val vx = (hash(k, 3) - 0.5f) * e * 0.16f
                val land = 0.72f + 0.16f * hash(k, 4)
                fun px(v: Float) = x0 + vx * v / land
                val x: Float; val y: Float; val ox: Float; val oy: Float; val a: Float
                if (q < land) {
                    val v = q / land; val v0 = max(0f, v - 0.11f)
                    x = px(q); y = at.y + drop * v * v
                    ox = px(v0 * land); oy = at.y + drop * v0 * v0
                    a = 1f
                } else {
                    // splash off the bottom
                    val s = (q - land) / (1f - land); val s0 = max(0f, s - 0.2f)
                    val side = (hash(k, 5) - 0.5f) * e * 0.4f * p("splash")
                    x = px(land) + side * s; y = at.y + drop - e * 0.14f * 4f * s * (1f - s) * p("splash")
                    ox = px(land) + side * s0; oy = at.y + drop - e * 0.14f * 4f * s0 * (1f - s0) * p("splash")
                    a = 1f - s
                }
                val heat = sm(0f, 0.8f, q)
                val col0 = mix(mix(cc, -1, 0.85f), mix(cc, 0xFFFF5000.toInt(), 0.3f), heat)
                stroke(p, fade(cc, 0.28f * a * op), max(3f, e * 0.022f) * p("thick")); c.drawLine(ox, oy, x, y, p)
                stroke(p, fade(col0, a * op), max(1.2f, e * 0.012f) * p("thick")); c.drawLine(ox, oy, x, y, p)
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Sparks", 0xFFFFC21E)), blend = ModBlend.OVER, clip = false,
        anchor = "Ledge",
    )
    fx(
        EffectType.GLITTER_BOMB, "Glitter bomb", K,
        "A burst of glitter pieces catching the light.",
        listOf(amount(def = 0.95f), cnt("Pieces", 220, 500), size("Piece size", 0.4f), speed("Bombs / loop", 1, 4, 1), seed(),
            ch("shape", "Pieces", 0, "Hexagons", "Squares", "Stars", "Dots"), f("reach", "Reach", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("gravity", "Falls", -1.5f, 3f, 1f, TrackHint.HEIGHT),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.5f); val e = elem; val path = Path(); val glint = Path()
            val base = max(2f, e * (0.012f + 0.028f * p("size")))
            val cols = intArrayOf(col("a"), col("b"), col("c"))
            val q = fr(sp * t); val shape = i("shape")
            val flash = 1f - sm(0f, 0.14f, q)
            if (flash > 0f) bK11Glow(c, p, at.x, at.y, e * (0.2f + 2f * q * 2f), fade(0xFFFFF6D8.toInt(), flash * sm(0f, 0.02f, q) * op))
            val out = 1f - (1f - q).pow(4)
            val life = sm(0f, 0.03f, q) * (1f - sm(0.7f, 1f, q))
            if (life <= 0f) return@draw true
            for (k in 0 until i("count")) {
                val a = TAU * hash(k, 1)
                val d = e * 0.82f * kotlin.math.sqrt(hash(k, 2)) * out * p("reach")
                val x = at.x + cos(a) * d + e * 0.025f * sin(TAU * (3f * q + hash(k, 3)))
                val y = at.y + sin(a) * d * 0.85f + e * 0.35f * q * q * (0.5f + hash(k, 4)) * p("gravity")
                val turn = fr((2 + k % 4) * q + hash(k, 5))
                val face = cos(TAU * turn)
                val catchLight = max(0f, cos(TAU * (turn - 0.1f))).pow(10)
                val cc = cols[k % 3]
                val s = base * (0.6f + 0.8f * hash(k, 6))
                c.save(); c.translate(x, y); c.rotate(360f * hash(k, 7) + 200f * q); c.scale(1f, max(0.15f, abs(face)))
                when (shape) {
                    1 -> { path.reset(); path.addRect(-s * 0.85f, -s * 0.85f, s * 0.85f, s * 0.85f, Path.Direction.CW) }
                    2 -> star(path, 0f, 0f, s * 1.4f)
                    3 -> { path.reset(); path.addCircle(0f, 0f, s * 0.9f, Path.Direction.CW) }
                    else -> {
                        path.reset(); path.moveTo(-s, 0f); path.lineTo(-s * 0.5f, -s * 0.87f); path.lineTo(s * 0.5f, -s * 0.87f)
                        path.lineTo(s, 0f); path.lineTo(s * 0.5f, s * 0.87f); path.lineTo(-s * 0.5f, s * 0.87f); path.close()
                    }
                }
                fill(p, fade(mix(mix(cc, 0xFF201030.toInt(), 0.35f * (1f - abs(face))), -1, catchLight), life * op))
                c.drawPath(path, p)
                c.restore()
                if (catchLight > 0.5f && k % 4 == 0) { fill(p, fade(-1, life * op)); star(glint, x, y, s * 3.2f * catchLight, 4, 0.1f); c.drawPath(glint, p) }
            }
            true
        },
        colors = listOf(col("a", "Glitter 1", 0xFFFFCB3D), col("b", "Glitter 2", 0xFFFF4FB0), col("c", "Glitter 3", 0xFF45D5FF)),
        blend = ModBlend.OVER, clip = false, anchor = "Burst point",
    )
    fx(
        EffectType.INK_SPLASH_BURST, "Ink splash burst", K,
        "Black ink drops spraying out.",
        listOf(amount(def = 0.9f), cnt("Drops", 34, 90), size("Drop size", 0.5f), speed("Splashes / loop", 1, 4, 1), seed(),
            f("reach", "Reach", 0.5f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("drips", "Drips", 0f, 3f, 1f, TrackHint.HEIGHT), b("ring", "Ring of the impact", true), f("shine", "Shine", 0f, 1f, 1f, TrackHint.OPACITY),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val at = anchorAt(0.5f, 0.5f); val e = elem; val path = Path()
            val ink = fade(col("color"), op)
            val base = max(2f, e * (0.014f + 0.035f * p("size")))
            val q = fr(sp * t)
            val out = 1f - (1f - sm(0f, 0.45f, q).coerceIn(0f, 1f)).pow(2)
            val gone = sm(0.72f, 1f, q)
            if (q <= 0.001f) return@draw false
            for (k in 0 until i("count")) {
                val a = TAU * (k / i("count").toFloat() + hash(k, 1) * 0.1f)
                val far = e * (0.45f + 0.38f * hash(k, 2)) * p("reach")
                val d = e * 0.3f + (far - e * 0.3f) * out
                val x = at.x + cos(a) * d; val y = at.y + sin(a) * d
                val s = base * (0.4f + 1.1f * hash(k, 3) * hash(k, 3)) * (1f - gone) * sm(0f, 0.06f, q)
                if (s <= 0.4f) continue
                // a teardrop flying, then a round splat where it landed
                val tail = s * (1f + 6f * (1f - out))
                fill(p, ink)
                c.save(); c.translate(x, y); c.rotate(a * 180f / PIF)
                path.reset(); path.moveTo(-tail, 0f); path.quadTo(-s * 0.3f, -s, s * 0.3f, -s)
                path.cubicTo(s * 1.5f, -s, s * 1.5f, s, s * 0.3f, s); path.quadTo(-s * 0.3f, s, -tail, 0f); path.close()
                c.drawPath(path, p)
                c.restore()
                val landed = sm(0.3f, 0.45f, q)
                if (landed > 0f && k % 2 == 0) {
                    for (j in 0 until 5) {
                        val b = TAU * hash(k, j, 4); val dd = s * (1f + 1.3f * hash(k, j, 5)) * landed
                        c.drawCircle(x + cos(b) * dd, y + sin(b) * dd, s * 0.25f, p)
                    }
                    // a drip running down
                    val dl = s * 4f * sm(0.45f, 0.8f, q) * hash(k, 6) * p("drips")
                    stroke(p, ink, max(1f, s * 0.35f)); c.drawLine(x, y, x, y + dl, p)
                }
                fill(p, fade(-1, 0.45f * op * (1f - gone) * p("shine"))); c.drawCircle(x - s * 0.3f, y - s * 0.3f, s * 0.22f, p)
            }
            // the ragged ring of the first impact
            val ring = 1f - sm(0.05f, 0.35f, q)
            if (ring > 0f && p("ring") > 0.5f) {
                fill(p, fade(ink, ring))
                for (k in 0 until 40) {
                    val a = TAU * k / 40f
                    val d = e * (0.24f + 0.3f * sm(0f, 0.35f, q) + 0.05f * hash(k, 7))
                    c.drawCircle(at.x + cos(a) * d, at.y + sin(a) * d, base * (0.3f + 0.9f * hash(k, 8)) * ring, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Ink", 0xFF0B0A12)), blend = ModBlend.OVER, clip = false,
        anchor = "Splash point",
    )
    fx(
        EffectType.CONFETTI_CANNONS, "Confetti cannon pair", K,
        "Two cannons fire from the bottom corners.",
        listOf(amount(def = 0.95f), cnt("Confetti", 140, 300), size("Cannon size", 0.45f), f("power", "Power", 0f, 1f, 0.6f), speed("Shots / loop", 1, 4, 1), seed(),
            ch("from", "Cannons", 0, "Both", "Left", "Right"), ch("shape", "Pieces", 0, "Strips and dots", "Strips", "Dots", "Stars"), ch("palette", "Confetti colors", 0, "Rainbow", "Own colors"),
        ),
        draw { c, p ->
            val op = bK11Op
            if (op <= 0f) return@draw false
            val f = frame; val s = max(6f, u * (0.05f + 0.09f * p("size"))); val path = Path()
            val q = fr(sp * t)
            val kick = sm(0f, 0.03f, q) * (1f - sm(0.03f, 0.2f, q))
            val total = i("count")
            val flying = sm(0f, 0.03f, q) * (1f - sm(0.82f, 1f, q))
            val shape = i("shape"); val own = i("palette") == 1; val pa = col("a"); val pb = col("b")
            for (side in 0..1) {
                if (i("from") == 2 - side) continue
                val dir = if (side == 0) 1f else -1f
                val bx = if (side == 0) f.left + s * 0.7f else f.right - s * 0.7f
                val by = f.bottom - s * 0.5f
                val mx = bx + dir * s * 0.8f; val my = by - s * 1.1f
                if (flying > 0f) for (k in 0 until total / 2) {
                    val h = k * 2 + side
                    val v = 0.55f + 0.45f * hash(h, 1)
                    val spread = hash(h, 2) - 0.5f
                    val drag = 1f - (1f - q).pow(3)
                    val x = mx + dir * f.width() * (0.12f + 0.4f * p("power") + 0.35f * spread) * v * drag +
                        u * 0.02f * sin(TAU * (3f * q + hash(h, 3))) * q
                    val y = my - f.height() * (0.3f + 0.6f * p("power") - 0.4f * spread) * v * drag + f.height() * 0.42f * q * q
                    val w0 = max(2f, u * 0.013f) * (0.7f + 0.6f * hash(h, 4))
                    c.save(); c.translate(x, y); c.rotate(360f * hash(h, 5) + 500f * q * (hash(h, 6) - 0.5f))
                    c.scale(1f, cos(TAU * ((3 + h % 3) * q + hash(h, 7))))
                    fill(p, fade(if (!own) fromHsv(k * 0.618f, 0.8f, 1f) else if (k % 2 == 0) pa else pb, flying * op))
                    if (shape == 3) { star(path, 0f, 0f, w0 * 1.2f); c.drawPath(path, p) }
                    else if (shape == 2 || shape == 0 && k % 5 == 0) c.drawCircle(0f, 0f, w0 * 0.7f, p) else c.drawRect(-w0, -w0 * 0.55f, w0, w0 * 0.55f, p)
                    c.restore()
                }
                if (kick > 0f) bK11Glow(c, p, mx, my, s * 1.4f, fade(0xFFFFE9A0.toInt(), kick * op))
                // the cannon: a flared striped tube on a wheel, pushed back by the shot
                c.save(); c.translate(bx - dir * kick * s * 0.2f, by + kick * s * 0.2f); c.scale(dir, 1f); c.rotate(36f)
                path.reset(); path.moveTo(-s * 0.28f, s * 0.15f); path.lineTo(-s * 0.46f, -s * 1.35f)
                path.lineTo(s * 0.46f, -s * 1.35f); path.lineTo(s * 0.28f, s * 0.15f); path.close()
                fill(p, fade(col("color"), op)); c.drawPath(path, p)
                c.save(); c.clipPath(path)
                stroke(p, fade(-1, 0.85f * op), s * 0.13f)
                for (j in 0 until 4) c.drawLine(-s, -s * 0.35f * j + s * 0.1f, s, -s * 0.35f * j - s * 0.4f, p)
                c.restore()
                stroke(p, fade(0xFF2A2238.toInt(), op), s * 0.08f); c.drawPath(path, p)
                fill(p, fade(0xFFFFD23F.toInt(), op)); c.drawRoundRect(-s * 0.54f, -s * 1.48f, s * 0.54f, -s * 1.28f, s * 0.08f, s * 0.08f, p)
                c.restore()
                fill(p, fade(0xFF2A2238.toInt(), op)); c.drawCircle(bx, by, s * 0.34f, p)
                fill(p, fade(0xFFFFD23F.toInt(), op)); c.drawCircle(bx, by, s * 0.13f, p)
            }
            true
        },
        colors = listOf(col("color", "Cannons", 0xFF7A4BE8), col("a", "Confetti 1", 0xFFFFD23F), col("b", "Confetti 2", 0xFFFF4FB0)), blend = ModBlend.OVER, clip = false,
    )
}
