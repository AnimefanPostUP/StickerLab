package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Space overlays and reactions. The rain, the dust lane and the comets wrap at the frame (they are
 * tiled across a zoomed out view); the rest sits on the element and is drawn once.
 */

private const val BK_GLYPHS = "01234789ZKXTHE=+*<>:#?7YVJ"

/** A soft round spot drawn with one shared shader, moved and tinted per spot. */
private class BKSpot(color: Int) {
    private val shader = RadialGradient(
        0f, 0f, 1f, intArrayOf(color, (color and 0xFFFFFF) or (((color ushr 24) * 0.55f).toInt() shl 24), color and 0xFFFFFF),
        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
    )
    private val mat = Matrix()

    fun draw(c: Canvas, p: Paint, x: Float, y: Float, rx: Float, ry: Float, alpha: Float) {
        if (alpha <= 0f || rx <= 0f || ry <= 0f) return
        mat.setScale(rx, ry); mat.postTranslate(x, y); shader.setLocalMatrix(mat)
        p.reset(); p.isAntiAlias = true; p.shader = shader; p.alpha = (alpha.coerceAtMost(1f) * 255).toInt()
        c.drawOval(x - rx, y - ry, x + rx, y + ry, p); p.shader = null
    }
}

internal fun GenReg.batch13BFx() {
    val O = EffectGroup.OVERLAY
    val X = EffectGroup.REACTION
    val R = ModBlend.REPLACE
    fx(
        EffectType.DIGITAL_RAIN_HEAVY, "Digital rain heavy", O,
        "Dense falling glyph streams with bright heads.",
        listOf(size("Glyph size", 0.35f), amount("Darken", 0.5f), speed("Falls / loop", 1, 5, 2), seed(),
            ch("way", "Falls", 0, "Down", "Up"), ch("glyphs", "Signs", 0, "Mixed", "0 and 1", "Numbers", "Letters"), f("len", "Stream length", 0.3f, 1.4f, 1f, TrackHint.HEIGHT, "×%.2f"),
        ),
        draw { c, p ->
            val f = frame
            val want = max(6f, u * (0.022f + 0.04f * this.p("size")))
            val cols = max(4, (f.width() / want).roundToInt()).coerceAtMost(64)
            val cw = f.width() / cols
            val rows = max(4, (f.height() / cw).roundToInt())
            val ch = f.height() / rows
            val color = col("color")
            fill(p, withA(mixRgb(color, 0xFF000000.toInt(), 0.92f), (170 * amt).toInt())); c.drawRect(f, p)
            p.reset(); p.isAntiAlias = true
            p.textSize = cw * 1.1f; p.typeface = android.graphics.Typeface.MONOSPACE; p.textAlign = Paint.Align.CENTER
            val glyph = CharArray(1); val up = i("way") == 1; val head0 = col("head"); val longer = this.p("len")
            val signs = when (i("glyphs")) { 1 -> "01"; 2 -> "0123456789"; 3 -> "ABCDEFGHJKLMNPRSTUVWXYZ"; else -> BK_GLYPHS }
            // two streams in every column, each a whole number of falls per loop
            for (q in 0 until cols) for (s in 0 until 2) {
                val falls = n * (1 + (hash(q, s, 1) * 2f).toInt())
                val head = fr(falls * t + hash(q, s, 2) * 0.5f + s * 0.5f) * rows
                val hr = floor(head).toInt()
                val len = (rows * (0.3f + 0.4f * hash(q, s, 3)) * longer).toInt().coerceIn(3, rows)
                val x = f.left + (q + 0.5f) * cw
                for (j in len - 1 downTo 0) {
                    val r = Math.floorMod(hr - j, rows)
                    val change = (fr(t * (2 + (hash(q, r, 4) * 6).toInt()) + hash(q, r, 5)) * 4).toInt()
                    glyph[0] = signs[(hash(q * 31 + r, change, s + 6) * signs.length).toInt().coerceAtMost(signs.length - 1)]
                    val y = f.top + (if (up) rows - 1 - r else r) * ch + ch * 0.85f
                    if (j == 0) {
                        p.color = withA(color, 90); c.drawRect(x - cw * 0.5f, y - ch * 0.85f, x + cw * 0.5f, y + ch * 0.15f, p)
                        p.color = mixRgb(color, head0, 0.85f)
                    } else {
                        val k = 1f - j / len.toFloat()
                        p.color = withA(mixRgb(color, -1, max(0f, 0.45f - j * 0.22f)), (255 * sqrt(k) * (if (s == 0) 1f else 0.75f)).toInt())
                    }
                    c.drawText(glyph, 0, 1, x, y, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Code", 0xFF29F26B), col("head", "Bright heads", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HEX_SHIELD_BUBBLE, "Hex shield bubble", O,
        "A hex-cell dome that flashes where hit.",
        listOf(amount(), size("Bubble size", 0.45f), n("hits", "Hits / loop", 1, 10, 4), f("cell", "Cell size", 0f, 1f, 0.3f, TrackHint.WIDTH), seed(), lineW(),
            ch("shape", "Cells", 0, "Hexagons", "Circles", "Diamonds"), f("glass", "Glass", 0f, 1.7f, 1f, TrackHint.OPACITY, "×%.2f"), f("bulge", "Bulge", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            ctx.layer.draw(c, 0f, 0f, null)
            val x = bounds.centerX(); val y = bounds.centerY()
            val r = max(bounds.width(), bounds.height()) * (0.56f + 0.28f * this.p("size"))
            val color = col("color")
            val a = amt; val glass = this.p("glass"); val shape = i("shape"); val bulge = this.p("bulge"); val hit = col("hit")
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, r, intArrayOf(withA(color, 0), withA(color, (22 * a * glass).toInt()), withA(color, (150 * a * glass).toInt())), floatArrayOf(0.5f, 0.78f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p); p.shader = null
            val hs = max(4f, r * (0.11f + 0.16f * this.p("cell")))
            val hw = hs * sqrt(3f)
            val hits = i("hits")
            val hx = FloatArray(hits); val hy = FloatArray(hits); val age = FloatArray(hits)
            val beat = FloatArray(hits)
            for (k in 0 until hits) {
                age[k] = fr(t - (k + 0.3f * hash(k, 3)) / hits)
                val an = TAU * hash(k, 1); val d = r * (0.45f + 0.45f * hash(k, 2))
                hx[k] = x + cos(an) * d; hy[k] = y + sin(an) * d
                beat[k] = max(0f, 1f - age[k] * hits * 0.85f)
            }
            val hex = Path()
            val rows = (r / (hs * 1.5f)).toInt() + 1
            val colsN = (r / hw).toInt() + 1
            for (j in -rows..rows) for (q in -colsN..colsN) {
                val px = x + (q + if (j and 1 == 1) 0.5f else 0f) * hw
                val py = y + j * hs * 1.5f
                val d = sqrt((px - x) * (px - x) + (py - y) * (py - y)) / r
                if (d > 1f) continue
                // the cells bulge: they shrink toward the rim as on a dome
                val s = hs * (1f - 0.28f * d * d * bulge) * 0.94f
                var lit = 0f
                for (k in 0 until hits) if (beat[k] > 0f) {
                    val dh = sqrt((px - hx[k]) * (px - hx[k]) + (py - hy[k]) * (py - hy[k]))
                    val front = age[k] * hits * r * 0.9f
                    lit = max(lit, beat[k] * max(cl(1f - dh / (hs * 1.6f)), cl(1f - abs(dh - front) / (hs * 1.1f)) * 0.8f))
                }
                hex.reset()
                if (shape == 1) hex.addCircle(px, py, s * 0.86f, Path.Direction.CW)
                else if (shape == 2) { hex.moveTo(px, py - s); hex.lineTo(px + s * 0.86f, py); hex.lineTo(px, py + s); hex.lineTo(px - s * 0.86f, py); hex.close() }
                else for (v in 0 until 6) {
                    val an = TAU * v / 6f + PIF / 6f
                    if (v == 0) hex.moveTo(px + cos(an) * s, py + sin(an) * s) else hex.lineTo(px + cos(an) * s, py + sin(an) * s)
                }
                if (shape == 0) hex.close()
                if (lit > 0.02f) { fill(p, withA(mixRgb(color, hit, lit * 0.6f), (230 * lit * a).toInt())); c.drawPath(hex, p) }
                val shimmer = max(0f, osc(1, -(px + py) / (r * 3f)))
                stroke(p, withA(color, (a * (55 + 190 * d * d + 70 * shimmer)).toInt().coerceAtMost(255)), max(0.8f, hs * 0.08f))
                c.drawPath(hex, p)
            }
            stroke(p, withA(mixRgb(color, -1, 0.4f), (220 * a).toInt()), max(1.5f, r * 0.018f)); c.drawCircle(x, y, r, p)
            for (k in 0 until hits) if (beat[k] > 0f) {
                fill(p, withA(hit, (255 * beat[k] * beat[k] * a).toInt()))
                star(hex, hx[k], hy[k], hs * (0.5f + 1.2f * (1f - beat[k])), 4, 0.2f); c.drawPath(hex, p)
            }
            true
        },
        colors = listOf(col("color", "Shield", 0xFF3FC8FF), col("hit", "Hits", 0xFFFFFFFF)), blend = R, clip = false,
    )
    fx(
        EffectType.SAT_RING, "Orbiting satellites ring", O,
        "Small satellites passing in rings.",
        listOf(n("count", "Satellites", 1, 12, 6), size("Size", 0.5f), speed("Orbits / loop", 1, 4, 1), ang("angle", "Ring tilt", -18f),
            n("rings", "Rings", 1, 4, 2, TrackHint.PLAIN), f("open", "Ring openness", 0.1f, 2.8f, 1f, TrackHint.HEIGHT, "×%.2f"), f("reach", "Ring size", 0.6f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val count = i("count")
            val x = bounds.centerX(); val y = bounds.centerY()
            val r = max(bounds.width(), bounds.height()) / 2f
            val tilt = this.p("angle")
            val color = col("color")
            val s = max(2.5f, r * (0.06f + 0.11f * this.p("size")))
            val oval = RectF(); val rings = i("rings"); val open = this.p("open"); val reach = this.p("reach")
            fun rings(front: Boolean) {
                for (ring in 0 until rings) {
                    val rx = r * (1.22f + 0.3f * ring) * reach; val ry = rx * (0.3f + 0.08f * ring) * open
                    c.save(); c.rotate(tilt + ring * 34f, x, y)
                    oval.set(x - rx, y - ry, x + rx, y + ry)
                    stroke(p, withA(color, if (front) 190 else 100), max(1f, r * 0.012f))
                    c.drawArc(oval, if (front) 0f else 180f, 180f, false, p)
                    for (k in ring until count step rings) {
                        val q = fr((if (ring % 2 == 0) n else -n) * t + k / count.toFloat() + ring * 0.13f)
                        val an = TAU * q
                        val depth = sin(an)
                        if ((depth >= 0f) != front) continue
                        val sc = s * (1f + 0.35f * depth)
                        val px = x + cos(an) * rx; val py = y + depth * ry
                        c.save(); c.rotate(-ring * 34f - tilt + 20f * osc(2, k * 0.17f), px, py)
                        stroke(p, 0xFFB8C0D0.toInt(), max(1f, sc * 0.14f)); c.drawLine(px - sc * 1.5f, py, px + sc * 1.5f, py, p)
                        for (side in intArrayOf(-1, 1)) {
                            fill(p, col("panel"))
                            c.drawRect(px + side * sc * 0.65f, py - sc * 0.55f, px + side * sc * 1.9f, py + sc * 0.55f, p)
                            stroke(p, 0xD0E0F0FF.toInt(), max(0.7f, sc * 0.09f))
                            c.drawRect(px + side * sc * 0.65f, py - sc * 0.55f, px + side * sc * 1.9f, py + sc * 0.55f, p)
                            c.drawLine(px + side * sc * 1.27f, py - sc * 0.55f, px + side * sc * 1.27f, py + sc * 0.55f, p)
                        }
                        fill(p, col("body")); c.drawRoundRect(px - sc * 0.55f, py - sc * 0.6f, px + sc * 0.55f, py + sc * 0.6f, sc * 0.2f, sc * 0.2f, p)
                        fill(p, 0xFFE0A93A.toInt()); c.drawRect(px - sc * 0.55f, py - sc * 0.05f, px + sc * 0.55f, py + sc * 0.6f, p)
                        stroke(p, 0xFFC8D0E0.toInt(), max(0.7f, sc * 0.1f)); c.drawLine(px, py - sc * 0.6f, px, py - sc * 1.15f, p)
                        if (fr(8 * t + hash(k, 2)) < 0.4f) { fill(p, 0xFFFF4040.toInt()); c.drawCircle(px, py - sc * 1.2f, sc * 0.28f, p) }
                        c.restore()
                    }
                    c.restore()
                }
            }
            rings(false)
            ctx.layer.draw(c, 0f, 0f, null)
            rings(true)
            true
        },
        colors = listOf(col("color", "Orbit line", 0xFF9FD8FF), col("panel", "Solar panels", 0xFF2456C8), col("body", "Satellite", 0xFFE9ECF2)), blend = R, clip = false,
    )
    fx(
        EffectType.GRAVITY_RINGS, "Gravity rings", O,
        "Warped grid rings around a mass.",
        listOf(amount("Well depth", 0.6f), size("Grid size", 0.5f), speed("Waves / loop", 1, 5, 1), lineW(),
            n("rings", "Rings", 3, 20, 9, TrackHint.PLAIN), n("spokes", "Spokes", 0, 48, 20, TrackHint.PLAIN), f("flat", "Seen from above", 0.1f, 0.9f, 0.36f), b("reverse", "Rings flow outward", false),
        ),
        draw { c, p ->
            val x = bounds.centerX()
            val y = bounds.bottom - bounds.height() * 0.1f
            val rMax = max(bounds.width(), bounds.height()) * (0.95f + 0.6f * this.p("size"))
            val depth = rMax * 0.55f * amt
            val color = col("color"); val flat = this.p("flat")
            // height of the sheet at distance d (0..1 of the grid): a well under the mass
            fun dip(d: Float): Float { val k = 0.16f / (d * d + 0.16f); return depth * (k - 0.138f) }
            // the dark of the well the grid falls into
            BKSpot(0xE0100628.toInt()).draw(c, p, x, y + dip(0.25f), rMax * 0.75f, rMax * flat, 0.4f + 0.6f * amt)
            val rings = i("rings")
            val path = Path()
            val flow = if (this.p("reverse") > 0.5f) 1f - fr(sp * t) else fr(sp * t)
            fun ringAt(d: Float) {
                path.reset()
                val rx = d * rMax; val dy = dip(d)
                path.addOval(x - rx, y + dy - rx * flat, x + rx, y + dy + rx * flat, Path.Direction.CW)
            }
            for (j in 0 until rings) {
                val d = (j + 1f - flow) / rings
                if (d <= 0.02f) continue
                val a = (1f - sm(0.8f, 1f, d))
                ringAt(d)
                stroke(p, withA(mixRgb(color, col("core"), 1f - d), (255 * a).toInt()), max(1.2f, rMax * 0.018f))
                c.drawPath(path, p)
            }
            val spokes = i("spokes")
            val steps = 14
            for (k in 0 until spokes) {
                val an = TAU * k / spokes
                var px = 0f; var py = 0f
                for (s in 0..steps) {
                    val d = 0.06f + 0.94f * s / steps
                    val nx = x + cos(an) * d * rMax; val ny = y + dip(d) + sin(an) * d * rMax * flat
                    if (s > 0) {
                        stroke(p, withA(mixRgb(color, col("core"), 1f - d), (235 * (1f - sm(0.7f, 1f, d))).toInt()), max(1f, rMax * 0.01f))
                        c.drawLine(px, py, nx, ny, p)
                    }
                    px = nx; py = ny
                }
            }
            ctx.layer.draw(c, 0f, 0f, null)
            // ripples leaving the mass, in front of it
            for (j in 0 until 2) {
                val q = fr(sp * t + j * 0.5f)
                val rx = rMax * (0.3f + 0.6f * q)
                stroke(p, withA(col("core"), (120 * sin(PIF * q) * amt).toInt()), max(1f, rMax * 0.008f))
                c.drawArc(x - rx, y - rx * flat, x + rx, y + rx * flat, 0f, 180f, false, p)
            }
            true
        },
        colors = listOf(col("color", "Grid", 0xFF4A7CFF), col("core", "Near the mass", 0xFFFF5FD0)), blend = R, clip = false,
    )
    fx(
        EffectType.WORMHOLE_EDGE, "Wormhole tunnel edge", O,
        "Swirling tunnel bands around the element.",
        listOf(amount(), n("arms", "Arms", 2, 10, 5), f("twist", "Twist", -2f, 2f, 0.9f), speed("Turns / loop", 1, 5, 1),
            f("size", "Throat size", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), n("rings", "Falling rings", 0, 14, 5, TrackHint.PLAIN), b("out", "Rings come out", false),
        ),
        draw { c, p ->
            val x = cx; val y = cy
            val r0 = max(bounds.width(), bounds.height()) * 0.42f * this.p("size")
            val r1 = r0 * 2.7f
            val a = amt
            val c1 = col("c1"); val c2 = col("c2")
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, r1, intArrayOf(withA(c2, (255 * a).toInt()), withA(col("dark"), (230 * a).toInt()), withA(c1, (120 * a).toInt()), withA(c1, 0)), floatArrayOf(0.28f, 0.46f, 0.68f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r1, p); p.shader = null
            val arms = i("arms")
            val twist = this.p("twist")
            val turn = fr(sp * t)
            val path = Path()
            val steps = 18
            val ratio = r1 / r0
            fun rad(s: Float) = r0 * Math.pow(ratio.toDouble(), s.toDouble()).toFloat()
            for (k in 0 until arms * 2) {
                val base = TAU * (k / (arms * 2f) + turn * (if (sp < 0) -1 else 1) / arms)
                val wide = TAU / (arms * 4f) * (if (k % 2 == 0) 1.2f else 0.45f)
                path.reset()
                for (s in 0..steps) {
                    val q = s / steps.toFloat()
                    val an = base + twist * q * 3f - wide * (1f - q * 0.5f)
                    if (s == 0) path.moveTo(x + cos(an) * rad(q), y + sin(an) * rad(q)) else path.lineTo(x + cos(an) * rad(q), y + sin(an) * rad(q))
                }
                for (s in steps downTo 0) {
                    val q = s / steps.toFloat()
                    val an = base + twist * q * 3f + wide * (1f - q * 0.5f)
                    path.lineTo(x + cos(an) * rad(q), y + sin(an) * rad(q))
                }
                path.close()
                val col0 = if (k % 2 == 0) c1 else mixRgb(c2, -1, 0.3f)
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, y, r1, intArrayOf(withA(col0, (255 * a).toInt()), withA(col0, (200 * a).toInt()), withA(col0, 0)), floatArrayOf(0.35f, 0.62f, 0.97f), Shader.TileMode.CLAMP)
                c.drawPath(path, p); p.shader = null
            }
            // rings falling inward give the tunnel its depth
            val rings = i("rings"); val out = this.p("out") > 0.5f
            for (j in 0 until rings) {
                val w = fr(2 * abs(sp) * t + j / rings.toFloat())
                val q = if (out) w else 1f - w
                val rr = rad(q * 0.9f)
                stroke(p, withA(-1, (150 * a * sin(PIF * q)).toInt()), max(1f, r0 * 0.02f * (1f + q)))
                c.drawCircle(x, y, rr, p)
            }
            stroke(p, withA(mixRgb(c2, -1, 0.6f), (255 * a).toInt()), max(1.5f, r0 * 0.05f)); c.drawCircle(x, y, r0 * (1.1f + 0.03f * osc(4)), p)
            ctx.layer.draw(c, 0f, 0f, null)
            true
        },
        colors = listOf(col("c1", "Outer bands", 0xFF3D7BFF), col("c2", "Throat", 0xFFC64BFF), col("dark", "Depth", 0xFF08021A)), blend = R, clip = false, anchor = "Tunnel center",
    )
    fx(
        EffectType.COSMIC_LANE, "Cosmic dust lane", O,
        "A diagonal band of glittering dust.",
        listOf(amount(), size("Band width", 0.4f), n("count", "Grains", 40, 500, 220), speed("Drifts / loop", 1, 4, 1), seed(),
            b("flip", "Other diagonal", false), f("haze", "Haze", 0f, 1.8f, 1f, TrackHint.OPACITY, "×%.2f"), f("clouds", "Dark clouds", 0f, 3f, 1f, TrackHint.OPACITY, "×%.2f"), f("grain", "Grain size", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val f = frame
            val fw = f.width(); val fh = f.height()
            // corner to corner, so the tiles of a zoomed out view carry the band on
            val len = sqrt(fw * fw + fh * fh)
            val nx = fh / len; val ny = fw / len
            val wide = min(fw, fh) * (0.07f + 0.2f * this.p("size"))
            val a = amt; val haze = this.p("haze"); val clouds = this.p("clouds"); val grain = this.p("grain")
            c.save(); if (this.p("flip") > 0.5f) c.scale(-1f, 1f, f.centerX(), f.centerY())
            val c1 = col("c1"); val c2 = col("c2")
            val s1 = BKSpot(c1); val s2 = BKSpot(c2); val dark = BKSpot(0xFF0A0418.toInt())
            val drift = fr(sp * t)
            val blobs = 14
            // (always drawn along the band, so they lie over each other the same way all through the loop)
            val passed = floor(drift * 2f).toInt()
            // (and on past both corners: none comes or goes in sight)
            for (j in -5 until blobs + 5) {
                val k = Math.floorMod(j - passed, blobs)
                val s = (j + drift * 2f - passed) / blobs
                // (by the place, not the blob: at the loop's end each one is where another was at its start)
                val off = sin(TAU * (3 * s + 0.37f * (k % 2))) * wide * 0.3f + sin(TAU * s) * wide * 0.25f
                val x = f.left + s * fw + nx * off; val y = f.bottom - s * fh + ny * off
                val r = wide * (0.7f + 0.3f * sin(TAU * (2 * s + 0.2f)))
                (if (k % 2 == 0) s1 else s2).draw(c, p, x, y, r, r, 0.55f * a * haze)
            }
            for (k in -3 until blobs + 3) {
                val s = (k + 0.5f + drift) / blobs
                val off = sin(TAU * (3 * s)) * wide * 0.2f
                val r = wide * (0.26f + 0.08f * sin(TAU * (5 * s + 0.3f)))
                dark.draw(c, p, f.left + s * fw + nx * off, f.bottom - s * fh + ny * off, r, r, 0.3f * a * clouds)
            }
            val path = Path()
            for (k in 0 until i("count")) {
                val s = fr(hash(k, 3) + drift * (if (k % 3 == 0) 2 else 1) * 0.999999f)
                val g = hash(k, 4) + hash(k, 5) + hash(k, 6) - 1.5f
                val off = g * wide * 1.1f + sin(TAU * s) * wide * 0.25f
                val x = f.left + s * fw + nx * off; val y = f.bottom - s * fh + ny * off
                val tw = 0.5f + 0.5f * osc(3 + (hash(k, 7) * 4).toInt(), hash(k, 8))
                val r = max(0.8f, u * (0.002f + 0.004f * hash(k, 9) * hash(k, 9)) * grain)
                val col0 = mixRgb(if (hash(k, 10) < 0.5f) c1 else c2, -1, 0.75f)
                fill(p, withA(col0, (255 * a * (0.3f + 0.7f * tw)).toInt()))
                if (k % 17 == 0) { star(path, x, y, r * (3f + 4f * tw), 4, 0.16f); c.drawPath(path, p) } else c.drawCircle(x, y, r, p)
            }
            c.restore()
            true
        },
        colors = listOf(col("c1", "Dust", 0xFF8A5CFF), col("c2", "Glow", 0xFFFF9A5C)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.COMET_PAIR, "Comet pair crossing", O,
        "Two bright comets passing in opposite directions.",
        listOf(size("Comet size", 0.5f), f("len", "Tail length", 0.1f, 1f, 0.6f), speed("Passes / loop", 1, 5, 1), ang("angle", "Slope", 14f), seed(),
            ch("pair", "Comets", 0, "In opposite directions", "Side by side", "Only one"), f("gap", "Distance", 0f, 0.4f, 0.2f, TrackHint.HEIGHT), n("sparks", "Sparks", 0, 40, 14, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val f = frame
            val m0 = min(f.width(), f.height())
            val head = max(2.5f, m0 * (0.018f + 0.035f * this.p("size")))
            val slope = Math.toRadians(this.p("angle").coerceIn(-35f, 35f).toDouble())
            val dx = cos(slope).toFloat(); val dy = sin(slope).toFloat()
            val travel = f.width() * 0.84f
            val tail = f.width() * 0.45f * this.p("len")
            val path = Path()
            val pair = i("pair"); val gap = this.p("gap")
            for (k in 0 until if (pair == 2) 1 else 2) {
                val dir = if (k == 0 || pair == 1) 1f else -1f
                val q = fr(n * t + 0.25f + k * 0.04f)
                // born and gone inside the frame, so that tiles never cut one in half
                val env = sm(0f, 0.18f, q) * (1f - sm(0.82f, 1f, q))
                val s = (q - 0.5f) * travel
                val x = f.centerX() + dir * dx * s
                val y = f.centerY() + (if (k == 0) -gap else gap) * f.height() + dy * s
                val room = (s + travel / 2f).coerceAtLeast(0f)
                val tl = min(tail, room + tail * 0.15f)
                val ux = -dir * dx; val uy = -dy
                val color = col(if (k == 0) "c1" else "c2")
                val drawn = ownTrail(c, 8, head * 2f, withA(color, (255 * env).toInt()), 0.3f) { f, o -> o.set(x + ux * tl * f, y + uy * tl * f) }
                if (!drawn) for (layer in 0 until 3) {
                    val wd = head * (1.5f - layer * 0.45f); val ll = tl * (1f - layer * 0.22f)
                    path.reset()
                    path.moveTo(x - uy * wd, y + ux * wd)
                    path.lineTo(x + ux * ll, y + uy * ll)
                    path.lineTo(x + uy * wd, y - ux * wd)
                    path.close()
                    val col0 = mixRgb(color, -1, layer * 0.35f)
                    p.reset(); p.isAntiAlias = true
                    p.shader = android.graphics.LinearGradient(x, y, x + ux * ll, y + uy * ll, withA(col0, (210 * env).toInt()), withA(col0, 0), Shader.TileMode.CLAMP)
                    c.drawPath(path, p); p.shader = null
                }
                BKSpot(color).draw(c, p, x, y, head * 3.4f, head * 3.4f, env)
                fill(p, withA(-1, (255 * env).toInt())); c.drawCircle(x, y, head, p)
                star(path, x, y, head * (3.2f + 0.6f * osc(6, k * 0.5f)), 4, 0.1f); c.drawPath(path, p)
                for (j in 0 until i("sparks")) {
                    val d = fr(hash(k, j, 1) + 3 * n * t)
                    val off = (hash(k, j, 2) - 0.5f) * head * 4f * d
                    fill(p, withA(mixRgb(color, -1, 0.5f), (255 * env * (1f - d)).toInt()))
                    c.drawCircle(x + ux * d * tl - uy * off, y + uy * d * tl + ux * off, max(0.8f, head * 0.22f * (1f - d * 0.5f)), p)
                }
            }
            true
        },
        colors = listOf(col("c1", "First comet", 0xFF5FD6FF), col("c2", "Second comet", 0xFFFF9B3D)), blend = ModBlend.SCREEN, clip = false,
    )
    fx(
        EffectType.AWKWARD_SILENCE, "Awkward silence", X,
        "Dots and a crickets-style tumbleweed pass by.",
        listOf(size("Size", 0.5f), speed("Times / loop", 1, 4, 1), amount("Dull", 0.4f), seed(),
            n("dots", "Dots", 0, 6, 3, TrackHint.PLAIN), b("reverse", "Weed from the right", false), f("hop", "Weed bounce", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.2f"), b("chirps", "Chirps", true),
        ),
        draw { c, p ->
            val r = max(bounds.width(), bounds.height()) / 2f
            val s = r * (0.7f + 0.6f * this.p("size"))
            p.reset(); p.colorFilter = PorterDuffColorFilter(withA(0xFF6E6A78.toInt(), (190 * amt).toInt()), PorterDuff.Mode.SRC_IN)
            ctx.layer.draw(c, 0f, 0f, p)
            val q = fr(n * t)
            // the three dots, one after another
            val dy = bounds.top - s * 0.12f
            val dots = i("dots"); val beat = if (dots <= 3) 0.2f else 0.6f / dots
            for (k in 0 until dots) {
                val pop = easeOutBack(cl((fr(q + 0.05f) - 0.12f - k * beat) / 0.1f))
                val rr = s * 0.09f * (0.45f + 0.55f * pop)
                val x = bounds.centerX() + (k - (dots - 1) / 2f) * s * 0.3f
                fill(p, withA(col("dot"), (90 + 165 * cl(pop)).toInt())); c.drawCircle(x, dy, rr, p)
                stroke(p, 0xFF1B1622.toInt(), max(1f, rr * 0.28f)); c.drawCircle(x, dy, rr, p)
            }
            // the tumbleweed bounces across the bottom, fading in and out at the ends
            val w = fr(q + 0.3f); val way = if (this.p("reverse") > 0.5f) -1f else 1f
            val a = sm(0f, 0.12f, w) * (1f - sm(0.88f, 1f, w))
            val x = bounds.centerX() + (w - 0.5f) * r * 3f * way
            val tr = s * 0.24f
            val hop = abs(sin(PIF * 4f * w))
            val ground = bounds.bottom
            fill(p, withA(0xFF000000.toInt(), (80 * a).toInt())); c.drawOval(x - tr, ground - tr * 0.12f, x + tr, ground + tr * 0.18f, p)
            val y = ground - tr - hop * s * 0.2f * this.p("hop")
            c.save(); c.rotate(w * 1080f * way, x, y)
            val straw = col("color")
            val oval = RectF()
            for (k in 0 until 16) {
                val rr = tr * (0.45f + 0.6f * hash(k, 1))
                val ox = x + (hash(k, 2) - 0.5f) * tr * 0.7f; val oy = y + (hash(k, 3) - 0.5f) * tr * 0.7f
                oval.set(ox - rr, oy - rr * (0.5f + 0.5f * hash(k, 4)), ox + rr, oy + rr * (0.5f + 0.5f * hash(k, 5)))
                stroke(p, fade(mixRgb(straw, 0xFF3A2000.toInt(), hash(k, 6) * 0.6f), a), max(0.8f, tr * 0.07f))
                c.drawArc(oval, hash(k, 7) * 360f, 130f + 190f * hash(k, 8), false, p)
            }
            c.restore()
            // chirps from somewhere in the quiet
            if (this.p("chirps") > 0.5f) for (k in 0 until 2) {
                val ch = fr(3 * n * t + k * 0.5f)
                if (ch > 0.45f) continue
                val bx = bounds.centerX() + (if (k == 0) -0.95f else 0.95f) * r
                val by = bounds.top + bounds.height() * (0.3f + 0.25f * k)
                val side = if (k == 0) -1f else 1f
                for (j in 0 until 3) {
                    val an = (j - 1) * 0.55f
                    val d0 = s * (0.08f + 0.12f * ch); val d1 = d0 + s * 0.12f
                    stroke(p, 0xFF1B1622.toInt(), max(2.5f, s * 0.055f)); c.drawLine(bx + side * cos(an) * d0, by + sin(an) * d0, bx + side * cos(an) * d1, by + sin(an) * d1, p)
                    stroke(p, -1, max(1f, s * 0.025f)); c.drawLine(bx + side * cos(an) * d0, by + sin(an) * d0, bx + side * cos(an) * d1, by + sin(an) * d1, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Tumbleweed", 0xFFC79A4B), col("dot", "Dots", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.EVIL_GRIN_AURA, "Evil grin aura", X,
        "A dark purple glow with sharp eyes flashes.",
        listOf(amount(), speed("Flashes / loop", 1, 6, 2), f("face", "Face height", 0f, 1f, 0.2f).down(), seed(),
            ch("eye", "Eyes", 0, "Slanted", "Round", "Slit pupils"), ch("mouth", "Mouth", 0, "Teeth", "Thin smile", "None"), n("teeth", "Teeth", 2, 16, 7, TrackHint.PLAIN), f("flames", "Flames", 0f, 2.5f, 1f, TrackHint.HEIGHT, "×%.2f"),
        ),
        draw { c, p ->
            val x = bounds.centerX(); val y = bounds.centerY()
            val rx = bounds.width() / 2f; val ry = bounds.height() / 2f
            val aura = col("aura")
            val a = amt
            val flames = this.p("flames")
            val dark = BKSpot(mixRgb(aura, 0xFF000000.toInt(), 0.35f))
            dark.draw(c, p, x, y, rx * 1.75f, ry * 1.75f, a * (0.9f + 0.1f * osc(2 * n)))
            // licks of smoke flame climbing round the element
            val path = Path()
            if (flames > 0f) for (k in 0 until 16) {
                val an = TAU * (k + 0.5f) / 16f
                val bx = x + cos(an) * rx * 0.86f; val by = y + sin(an) * ry * 0.86f
                val h = ry * (0.35f + 0.3f * hash(k, 1)) * (0.8f + 0.35f * osc(3 * n, hash(k, 2))) * flames
                val wd = rx * 0.17f
                val sway = rx * 0.12f * osc(2 * n, hash(k, 3))
                path.reset()
                path.moveTo(bx - wd, by)
                path.quadTo(bx - wd + cos(an) * h * 0.6f, by - h * 0.3f, bx + cos(an) * h * 0.55f + sway, by - h)
                path.quadTo(bx + wd * 0.3f + cos(an) * h * 0.3f, by - h * 0.35f, bx + wd, by)
                path.close()
                fill(p, withA(aura, (230 * a).toInt())); c.drawPath(path, p)
            }
            ctx.layer.draw(c, 0f, 0f, null)
            val q = fr(n * t + 0.3f)
            val show = 0.25f + 0.75f * sm(0.05f, 0.14f, q) * (1f - sm(0.7f, 0.88f, q))
            val ey = bounds.top + bounds.height() * this.p("face")
            val eye = col("eyes")
            val glow = BKSpot(withA(eye, 210))
            val ew = rx * 0.34f; val eye0 = i("eye")
            for (side in intArrayOf(-1, 1)) {
                val ex = x + side * rx * 0.4f
                glow.draw(c, p, ex, ey, ew * 1.5f, ew * 0.95f, show * a)
                path.reset()
                if (eye0 == 1) path.addCircle(ex, ey, ew * 0.55f, Path.Direction.CW)
                else {
                path.moveTo(ex + side * ew, ey - ew * 0.5f)
                path.quadTo(ex + side * ew * 0.6f, ey + ew * 0.55f, ex - side * ew * 0.75f, ey + ew * 0.22f)
                path.quadTo(ex + side * ew * 0.1f, ey - ew * 0.02f, ex + side * ew, ey - ew * 0.5f)
                path.close()
                }
                stroke(p, withA(0xFF16001F.toInt(), (255 * show).toInt()), max(1.5f, ew * 0.2f)); c.drawPath(path, p)
                fill(p, withA(mixRgb(eye, -1, 0.35f * show), (255 * show).toInt())); c.drawPath(path, p)
                if (eye0 == 2) { fill(p, withA(0xFF16001F.toInt(), (255 * show).toInt())); c.drawOval(ex + side * ew * 0.02f - ew * 0.09f, ey - ew * 0.12f, ex + side * ew * 0.02f + ew * 0.09f, ey + ew * 0.34f, p) }
            }
            val mouth = i("mouth")
            if (mouth == 2) return@draw true
            val gy = ey + ry * 0.55f
            path.reset()
            path.moveTo(x - rx * 0.62f, gy - ry * 0.14f)
            path.quadTo(x, gy + ry * 0.14f, x + rx * 0.62f, gy - ry * 0.14f)
            if (mouth == 1) {
                stroke(p, withA(0xFF16001F.toInt(), (255 * show).toInt()), max(3f, ry * 0.15f)); c.drawPath(path, p)
                stroke(p, withA(mixRgb(eye, -1, 0.35f * show), (255 * show).toInt()), max(1.5f, ry * 0.07f)); c.drawPath(path, p)
                return@draw true
            }
            path.quadTo(x, gy + ry * 0.62f, x - rx * 0.62f, gy - ry * 0.14f)
            path.close()
            fill(p, withA(0xFF1C0028.toInt(), (235 * show).toInt())); c.drawPath(path, p)
            c.save(); c.clipPath(path)
            path.reset()
            val teeth = i("teeth")
            for (top in 0 until 2) {
                val base = if (top == 0) gy - ry * 0.2f else gy + ry * 0.42f
                val tip = if (top == 0) gy + ry * 0.19f else gy + ry * 0.12f
                path.moveTo(x - rx * 0.66f, base)
                for (k in 0 until teeth) {
                    val x0 = x - rx * 0.66f + rx * 1.32f * (k + 0.5f) / teeth
                    path.lineTo(x0, tip); path.lineTo(x0 + rx * 0.66f / teeth, base)
                }
                path.close()
            }
            fill(p, withA(mixRgb(eye, -1, 0.7f), (255 * show).toInt())); c.drawPath(path, p)
            c.restore()
            true
        },
        colors = listOf(col("aura", "Aura", 0xFF7A18C8), col("eyes", "Eyes", 0xFFFF2E6A)), blend = R, clip = false,
    )
    fx(
        EffectType.COLD_SHOULDER_FROST, "Cold shoulder frost", X,
        "Frost creeps in from the edges with a shiver.",
        listOf(amount("Frost"), f("shiver", "Shiver", 0f, 1f, 0.5f), speed("Chills / loop", 1, 4, 1), seed(),
            n("ferns", "Ice ferns", 0, 40, 18, TrackHint.PLAIN), f("ice", "Icicles", 0f, 3f, 1f, TrackHint.HEIGHT, "×%.2f"), n("flakes", "Snowflakes", 0, 30, 9, TrackHint.PLAIN), b("arcs", "Shiver lines", true),
        ),
        draw { c, p ->
            val x = bounds.centerX(); val y = bounds.centerY()
            val rx = bounds.width() / 2f; val ry = bounds.height() / 2f
            val q = fr(n * t)
            val creep = 0.45f + 0.55f * (0.5f - 0.5f * cos(TAU * q))
            val burst = max(0f, sin(TAU * 2f * q))
            val dx = rx * 0.07f * this.p("shiver") * burst * sin(TAU * 36f * t)
            val color = col("color")
            val a = amt
            c.save(); c.translate(dx, 0f)
            ctx.layer.draw(c, 0f, 0f, null)
            val save = c.saveLayer(null, null)
            val inner = (0.95f - 0.75f * creep).coerceIn(0.05f, 0.9f)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(0f, 0f, 1f, intArrayOf(withA(color, (30 * a).toInt()), withA(color, (80 * a).toInt()), withA(mixRgb(color, -1, 0.75f), (245 * a).toInt())), floatArrayOf(inner * 0.6f, inner, 1f), Shader.TileMode.CLAMP).also {
                it.setLocalMatrix(Matrix().apply { setScale(rx * 1.05f, ry * 1.05f); postTranslate(x, y) })
            }
            c.drawRect(bounds, p); p.shader = null
            // ferns of ice growing in from the rim
            val ferns = Path()
            val count = i("ferns")
            for (k in 0 until count) {
                val an = TAU * (k + 0.7f * hash(k, 1)) / count
                val len = (0.25f + 0.4f * hash(k, 2)) * creep
                val sx = x + cos(an) * rx; val sy = y + sin(an) * ry
                val ex = x + cos(an) * rx * (1f - len); val ey = y + sin(an) * ry * (1f - len)
                ferns.moveTo(sx, sy); ferns.lineTo(ex, ey)
                for (j in 1..3) {
                    val bx = lerp(sx, ex, j / 4f); val by = lerp(sy, ey, j / 4f)
                    for (side in intArrayOf(-1, 1)) {
                        val ba = an + PIF + side * 0.8f
                        ferns.moveTo(bx, by); ferns.lineTo(bx + cos(ba) * rx * len * 0.4f * (1f - j / 5f), by + sin(ba) * ry * len * 0.4f * (1f - j / 5f))
                    }
                }
            }
            stroke(p, withA(-1, (240 * a).toInt()), max(0.8f, rx * 0.022f)); c.drawPath(ferns, p)
            val cut = Paint().apply { blendMode = BlendMode.DST_IN }
            ctx.layer.draw(c, 0f, 0f, cut)
            c.restoreToCount(save)
            // icicles along the underside
            val ice = Path()
            for (k in 0 until 7) {
                val u0 = (k + 0.5f) / 7f * 1.4f - 0.7f
                val ix = x + u0 * rx
                val iy = y + ry * 0.9f * sqrt(1f - u0 * u0) - ry * 0.03f
                val l = ry * (0.12f + 0.2f * hash(k, 3)) * creep * a * this.p("ice")
                ice.reset(); ice.moveTo(ix - rx * 0.06f, iy); ice.lineTo(ix + rx * 0.06f, iy); ice.lineTo(ix, iy + l); ice.close()
                fill(p, withA(mixRgb(color, -1, 0.55f), 235)); c.drawPath(ice, p)
            }
            c.restore()
            // cold breath and flakes around
            val flake = Path()
            for (k in 0 until i("flakes")) {
                val fall = fr(n * t + hash(k, 4))
                val an = TAU * hash(k, 5)
                val fx0 = x + cos(an) * rx * (1.05f + 0.35f * hash(k, 6))
                val fy = y - ry * 1.2f + fall * ry * 2.4f
                val s = max(2.5f, rx * (0.06f + 0.06f * hash(k, 7)))
                val fa = sm(0f, 0.15f, fall) * (1f - sm(0.8f, 1f, fall)) * a
                flake.reset()
                for (j in 0 until 3) {
                    val b = PIF * j / 3f + TAU * n * t / 6f
                    flake.moveTo(fx0 - cos(b) * s, fy - sin(b) * s); flake.lineTo(fx0 + cos(b) * s, fy + sin(b) * s)
                }
                stroke(p, withA(mixRgb(color, -1, 0.6f), (255 * fa).toInt()), max(1f, s * 0.22f)); c.drawPath(flake, p)
            }
            if (this.p("arcs") > 0.5f) for (side in intArrayOf(-1, 1)) for (j in 0 until 3) {
                stroke(p, withA(-1, (200 * burst * a).toInt()), max(1f, rx * 0.03f))
                val sx = x + side * rx * (1.04f + 0.09f * j)
                c.drawArc(sx - rx * 0.12f, y - ry * 0.25f, sx + rx * 0.12f, y + ry * 0.25f, if (side < 0) 140f else -40f, 80f, false, p)
            }
            true
        },
        colors = listOf(col("color", "Frost", 0xFF7FD2FF)), blend = R, clip = false,
    )
    fx(
        EffectType.BRAIN_FOG, "Brain fog", X,
        "Soft clouds swirl around the element, dimming it.",
        listOf(amount("Fog"), f("dim", "Dimming", 0f, 1f, 0.55f), speed("Swirls / loop", 1, 4, 1), seed(),
            n("count", "Clouds", 1, 30, 11, TrackHint.PLAIN), f("height", "Height", 0f, 1f, 0.3f, TrackHint.HEIGHT).down(), f("spread", "Spread", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), n("swirls", "Little swirls", 0, 8, 3, TrackHint.PLAIN),
        ),
        draw { c, p ->
            val x = bounds.centerX(); val y = bounds.top + bounds.height() * this.p("height")
            val rx = bounds.width() / 2f; val ry = bounds.height() / 2f
            val color = col("color")
            val spot = BKSpot(color); val shade = BKSpot(mixRgb(color, 0xFF303048.toInt(), 0.45f))
            val a = amt; val spread = this.p("spread"); val swirls = i("swirls")
            fun clouds(front: Boolean) {
                for (k in 0 until i("count")) {
                    val dir = if (k % 3 == 0) -1 else 1
                    val an = TAU * (dir * sp * t + hash(k, 1))
                    val depth = sin(an)
                    if ((depth >= 0f) != front) continue
                    val d = (0.55f + 0.6f * hash(k, 2)) * spread
                    val px = x + cos(an) * rx * d * 1.1f
                    val py = y + depth * ry * 0.3f + (hash(k, 3) - 0.5f) * ry * 0.9f
                    val s = rx * (0.32f + 0.22f * hash(k, 4)) * (1f + 0.15f * depth)
                    for (j in 0 until 4) {
                        val ox = (j - 1.5f) * s * 0.55f
                        val oy = if (j == 1 || j == 2) -s * 0.22f else 0f
                        val r = s * (if (j == 1 || j == 2) 0.75f else 0.55f) * (1f + 0.08f * osc(2 * n, hash(k, j)))
                        shade.draw(c, p, px + ox, py + oy + r * 0.2f, r, r * 0.8f, a * 0.75f)
                        spot.draw(c, p, px + ox, py + oy - r * 0.1f, r * 0.85f, r * 0.68f, a * 0.9f)
                    }
                }
            }
            clouds(false)
            ctx.layer.draw(c, 0f, 0f, null)
            p.reset(); p.colorFilter = PorterDuffColorFilter(withA(0xFF242238.toInt(), (220 * this.p("dim") * (0.85f + 0.15f * osc(n))).toInt()), PorterDuff.Mode.SRC_IN)
            ctx.layer.draw(c, 0f, 0f, p)
            clouds(true)
            // lost little swirls
            val path = Path()
            for (k in 0 until swirls) {
                val an = TAU * (sp * t + k / swirls.toFloat())
                val px = x + cos(an) * rx * 0.8f
                val py = bounds.top + sin(an) * ry * 0.18f
                val s = max(3f, rx * 0.13f)
                path.reset()
                for (j in 0..24) {
                    val b = j / 24f * TAU * 1.8f + TAU * 2 * n * t
                    val r = s * j / 24f
                    if (j == 0) path.moveTo(px + cos(b) * r, py + sin(b) * r) else path.lineTo(px + cos(b) * r, py + sin(b) * r)
                }
                stroke(p, withA(col("ink"), (220 * a).toInt()), max(1f, s * 0.2f)); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("color", "Fog", 0xFFC4C2D8), col("ink", "Swirls", 0xFF2A2840)), blend = R, clip = false,
    )
    fx(
        EffectType.EUREKA_SPARK, "Eureka spark", X,
        "A flash with radiating lines and a ringing glint.",
        listOf(amount(), size("Spark size", 0.5f), speed("Ideas / loop", 1, 5, 2), n("rays", "Lines", 5, 24, 11), lineW(),
            ch("mark", "In the middle", 0, "Glint", "Light bulb", "!", "Star"), f("long", "Line length", 0f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), n("rings", "Rings", 0, 4, 2, TrackHint.PLAIN), f("glow", "Glow", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            val at = anchorAt(0.72f, 0.12f)
            val s = max(bounds.width(), bounds.height()) * (0.18f + 0.3f * this.p("size"))
            val q = fr(n * t)
            val color = col("color")
            val ink = col("ink")
            val a = amt; val glow = this.p("glow"); val longer = this.p("long"); val mark = i("mark")
            val spot = BKSpot(color)
            val flash = max(0f, 1f - q * 3.2f)
            spot.draw(c, p, at.x, at.y, s * (1.1f + 1.4f * sm(0f, 0.2f, q)) * glow, s * (1.1f + 1.4f * sm(0f, 0.2f, q)) * glow, a * (0.3f + 0.7f * flash))
            val rays = i("rays")
            val shoot = 1f - (1f - cl(q / 0.2f)) * (1f - cl(q / 0.2f))
            val keep = 1f - sm(0.55f, 0.95f, q)
            for (k in 0 until rays) {
                val an = TAU * k / rays - PIF / 2f
                val long = if (k % 2 == 0) 1f else 0.62f
                val d0 = s * (0.42f + 0.45f * sm(0.1f, 0.9f, q))
                val d1 = s * (0.6f + 0.75f * long * shoot * longer + 0.3f * sm(0.2f, 0.9f, q))
                if (d1 <= d0 || keep <= 0f) continue
                val x0 = at.x + cos(an) * d0; val y0 = at.y + sin(an) * d0
                val x1 = at.x + cos(an) * d1; val y1 = at.y + sin(an) * d1
                stroke(p, withA(ink, (230 * keep * a).toInt()), max(2.5f, s * 0.11f)); c.drawLine(x0, y0, x1, y1, p)
                stroke(p, withA(color, (255 * keep * a).toInt()), max(1.2f, s * 0.055f)); c.drawLine(x0, y0, x1, y1, p)
            }
            // the ring of the "ding", twice
            for (j in 0 until i("rings")) {
                val rq = (q - j * 0.12f) / 0.55f
                if (rq <= 0f || rq >= 1f) continue
                stroke(p, withA(mixRgb(color, -1, 0.5f), (255 * (1f - rq) * a).toInt()), max(1f, s * 0.07f * (1f - rq)))
                c.drawCircle(at.x, at.y, s * (0.3f + 1.9f * rq), p)
            }
            val path = Path()
            val ring = sin(q * TAU * 6f) * (1f - q) * (1f - q)
            val gs = s * (0.45f + 0.2f * flash + 0.2f * easeOutBack(cl(q / 0.15f)))
            if (mark == 2) {
                c.save(); c.rotate(ring * 30f, at.x, at.y)
                text(c, p, "!", at.x, at.y, gs * 2f, mixRgb(color, -1, 0.45f + 0.55f * flash), ink)
                c.restore()
                return@draw true
            }
            if (mark == 1) {
                // a bulb with its screw base, rocking with the ding
                c.save(); c.rotate(ring * 30f, at.x, at.y)
                val by = at.y - gs * 0.15f; val br = gs * 0.62f
                path.reset(); path.addCircle(at.x, by, br, Path.Direction.CW)
                path.addRect(at.x - br * 0.45f, by + br * 0.7f, at.x + br * 0.45f, by + br * 1.35f, Path.Direction.CW)
                stroke(p, withA(ink, 220), max(3f, s * 0.14f)); c.drawPath(path, p)
                fill(p, mixRgb(color, -1, 0.3f + 0.6f * flash)); c.drawPath(path, p)
                fill(p, ink); c.drawRect(at.x - br * 0.45f, by + br * 1.0f, at.x + br * 0.45f, by + br * 1.35f, p)
                fill(p, -1); c.drawCircle(at.x - br * 0.35f, by - br * 0.35f, br * 0.2f, p)
                c.restore()
                return@draw true
            }
            if (mark == 3) star(path, at.x, at.y, gs, 5, 0.45f, ring * 0.5f) else star(path, at.x, at.y, gs, 4, 0.2f, ring * 0.5f)
            stroke(p, withA(ink, 220), max(1.5f, s * 0.07f)); c.drawPath(path, p)
            fill(p, mixRgb(color, -1, 0.45f + 0.55f * flash)); c.drawPath(path, p)
            fill(p, -1); star(path, at.x, at.y, gs * 0.45f, 4, 0.25f, PIF / 4f + ring * 0.5f); c.drawPath(path, p)
            true
        },
        colors = listOf(col("color", "Spark", 0xFFFFD83D), col("ink", "Outline", 0xFF4A2A00)), blend = ModBlend.OVER, clip = false, anchor = "Spark point",
    )
}
