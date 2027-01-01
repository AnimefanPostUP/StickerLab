package com.subspace.stickerlab.anim

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Frame-anchored overlays: all draw the element themselves (Replace), see ext/Batch12AFx.kt.

private val B12_ROLES = arrayOf("DIRECTOR", "STICKERS", "CAMERA", "SNACKS", "SOUND", "LIGHTS", "CATERING", "EDITING")
private val B12_NAMES = arrayOf("A. Sample", "B. Placeholder", "C. Doodle", "D. Pixel", "E. Waffle", "F. Noodle", "G. Button", "H. Pebble")
private val B12_PRICES = arrayOf("$4.99", "$0.99", "SALE", "-50%", "$2.49", "NEW", "$9.95", "DEAL")

/** Three original pixel critters, two walking poses each. */
private val B12_ALIENS = arrayOf(
    arrayOf(
        arrayOf("..1....1..", "...1111...", "..111111..", ".11.11.11.", "1111111111", "1.111111.1", "..1....1..", ".1......1."),
        arrayOf("..1....1..", "...1111...", "..111111..", ".11.11.11.", "1111111111", ".11111111.", "..1....1..", "..11..11.."),
    ),
    arrayOf(
        arrayOf("....11....", "..111111..", ".11111111.", ".1..11..1.", ".11111111.", "...1..1...", "..1.11.1..", ".1.1..1.1."),
        arrayOf("....11....", "..111111..", ".11111111.", ".1..11..1.", ".11111111.", "..11..11..", ".1......1.", "..1....1.."),
    ),
    arrayOf(
        arrayOf("1........1", ".1.1111.1.", "..111111..", "111.11.111", "1111111111", "..111111..", "..1....1..", "11......11"),
        arrayOf("..........", "...1111...", "1.111111.1", "111.11.111", ".11111111.", "..111111..", "...1..1...", "...1..1..."),
    ),
)

internal fun GenReg.batch12BFx() {
    val O = EffectGroup.OVERLAY

    fx(
        EffectType.STREETLIGHT_MOTHS, "Streetlight moths", O,
        "A street lamp throwing a cone of light with moths looping around the bulb.",
        listOf(f("pos", "Lamp position", 0f, 1f, 0.5f), n("count", "Moths", 1, 30, 9, TrackHint.PLAIN), amount("Light", 0.6f), speed("Loops / loop", 1, 6, 2), seed(),
            f("height", "Lamp height", 0.08f, 0.7f, 0.14f, TrackHint.HEIGHT).down(), f("cone", "Cone width", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("reach", "Flight distance", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame
            val a = m.anchor.mode
            val at = if (a == AnchorMode.DEFAULT) null else anchorAt(0.5f, 0f)
            val x = at?.x ?: (f.left + f.width() * p("pos"))
            val y = at?.y ?: (f.top + f.height() * p("height"))
            val r = u * 0.07f
            val light = col("color")
            val flick = 0.93f + 0.07f * osc(11, 0.2f)
            val cone = Path()
            cone.moveTo(x - r * 0.7f, y); cone.lineTo(x + r * 0.7f, y); cone.lineTo(x + f.width() * 0.34f * p("cone"), f.bottom); cone.lineTo(x - f.width() * 0.34f * p("cone"), f.bottom); cone.close()
            fill(p, -1); p.shader = LinearGradient(0f, y, 0f, f.bottom, withA(light, (190 * amt * flick).toInt()), light and 0xFFFFFF, Shader.TileMode.CLAMP)
            c.drawPath(cone, p); p.shader = null
            bK12Glow(c, p, x, y + r * 0.4f, r * 3f, withA(light, (230 * amt * flick).toInt()))
            // the post's arm and the hood
            stroke(p, 0xFF20262E.toInt(), max(1f, u * 0.018f)); c.drawLine(x, y - r * 0.5f, x, min(f.top, bK12Span().top), p)
            val hood = Path()
            hood.moveTo(x - r, y); hood.quadTo(x - r * 0.8f, y - r * 1.1f, x, y - r); hood.quadTo(x + r * 0.8f, y - r * 1.1f, x + r, y); hood.close()
            fill(p, 0xFF2B333D.toInt()); c.drawPath(hood, p)
            fill(p, mixRgb(light, -1, 0.6f)); c.drawArc(x - r * 0.55f, y - r * 0.45f, x + r * 0.55f, y + r * 0.45f, 0f, 180f, true, p)
            val sm0 = max(1.2f, u * 0.014f)
            for (k in 0 until i("count")) {
                val fx0 = sp * (1 + (hash(k, 1) * 2f).toInt()) * if (hash(k, 2) < 0.5f) -1 else 1
                val rx = r * (1f + 2.6f * hash(k, 3)) * p("reach"); val ry = r * (0.6f + 2f * hash(k, 4)) * p("reach")
                val mx = x + rx * cos(TAU * (fx0 * t + hash(k, 5))) + r * 0.45f * osc(sp * 5, hash(k, 6))
                val my = y + r * 1.4f + ry * sin(TAU * (fx0 * t + hash(k, 7))) + r * 0.45f * osc(sp * 7, hash(k, 8))
                val flap = abs(osc(23 + k % 5, hash(k, 9)))
                val ms = sm0 * (0.8f + 0.6f * hash(k, 10))
                fill(p, col("moth"))
                for (side in -1..1 step 2) {
                    c.save(); c.translate(mx, my); c.rotate(side * (15f + 55f * flap))
                    c.drawOval(if (side < 0) -ms * 2f else 0f, -ms * 0.8f, if (side < 0) 0f else ms * 2f, ms * 0.8f, p)
                    c.restore()
                }
                fill(p, 0xFF3A2E22.toInt()); c.drawOval(mx - ms * 0.4f, my - ms * 0.8f, mx + ms * 0.4f, my + ms * 0.8f, p)
            }
            true
        },
        colors = listOf(col("color", "Lamp light", 0xFFFFD98A), col("moth", "Moths", 0xD0F0E6CC)),
        clip = false,
    )
    fx(
        EffectType.COBWEB_CORNERS, "Cobweb corners", O,
        "Cobwebs in the corners of the screen, with a little spider swaying on its thread.",
        listOf(size("Web size", 0.5f), ch("corners", "Corners", 0, "Top two", "All four", "Bottom two", "Left two", "Right two"), speed("Swings / loop", 0, 4, 1), b("spider", "Spider", true), lineW(), lineSoft(), seed(),
            n("rings", "Rings", 1, 10, 5, TrackHint.PLAIN), n("spokes", "Spokes", 3, 12, 6, TrackHint.PLAIN),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val mn = min(f.width(), f.height())
            val len = mn * (0.2f + 0.3f * p("size"))
            val thread = col("color")
            val wd = max(1f, u * 0.0045f)
            val path = Path()
            val corners = i("corners"); val rings = i("rings")
            for (k in 0 until 4) {
                if (when (corners) { 0 -> k > 1; 2 -> k < 2; 3 -> k == 1 || k == 2; 4 -> k == 0 || k == 3; else -> false }) continue
                c.save()
                c.translate(if (k == 0 || k == 3) f.left else f.right, if (k < 2) f.top else f.bottom)
                c.scale(if (k == 0 || k == 3) 1f else -1f, if (k < 2) 1f else -1f)
                val spokes = i("spokes")
                val l = len * (0.8f + 0.3f * hash(k, 1))
                path.reset()
                val ax = FloatArray(spokes); val ay = FloatArray(spokes); val rl = FloatArray(spokes)
                for (s in 0 until spokes) {
                    val a = PIF / 2f * s / (spokes - 1f)
                    ax[s] = cos(a); ay[s] = sin(a); rl[s] = l * (0.85f + 0.3f * hash(k, s, 2))
                    path.moveTo(0f, 0f); path.lineTo(ax[s] * rl[s], ay[s] * rl[s])
                }
                for (ring in 1..rings) {
                    val q = if (rings == 5) ring / 5.4f else ring / (rings + 0.4f)
                    path.moveTo(ax[0] * rl[0] * q, ay[0] * rl[0] * q)
                    for (s in 1 until spokes) {
                        val mx = (ax[s] * rl[s] + ax[s - 1] * rl[s - 1]) * q * 0.5f * 0.82f
                        val my = (ay[s] * rl[s] + ay[s - 1] * rl[s - 1]) * q * 0.5f * 0.82f
                        path.quadTo(mx, my, ax[s] * rl[s] * q, ay[s] * rl[s] * q)
                    }
                }
                stroke(p, 0x50000000, wd * 2.2f); c.drawPath(path, p)
                stroke(p, thread, wd); c.drawPath(path, p)
                c.restore()
            }
            if (p("spider") > 0.5f) {
                val ax = f.right - len * 0.45f; val ay = f.top + len * 0.3f
                val drop = len * (0.75f + 0.12f * if (sp == 0) 0f else osc(sp, 0.3f))
                val ang = if (sp == 0) 0f else 0.22f * osc(sp)
                val x = ax + sin(ang) * drop; val y = ay + cos(ang) * drop
                val s = max(3f, mn * 0.028f)
                stroke(p, thread, wd); c.drawLine(ax, ay, x, y, p)
                stroke(p, col("body"), max(1f, s * 0.2f))
                for (side in -1..1 step 2) for (leg in 0 until 4) {
                    val ly = y + (leg - 1.5f) * s * 0.35f
                    val tw = s * 0.12f * osc(sp * 6, leg / 4f + side * 0.2f)
                    c.drawLine(x, y + (leg - 1.5f) * s * 0.15f, x + side * s * 1.3f, ly - s * 0.45f + tw, p)
                    c.drawLine(x + side * s * 1.3f, ly - s * 0.45f + tw, x + side * s * 1.8f, ly + s * 0.45f + tw, p)
                }
                fill(p, col("body")); c.drawCircle(x, y - s * 0.2f, s * 0.75f, p); c.drawCircle(x, y + s * 0.65f, s * 0.5f, p)
                fill(p, 0xFFFF3040.toInt()); c.drawCircle(x - s * 0.2f, y + s * 0.75f, s * 0.13f, p); c.drawCircle(x + s * 0.2f, y + s * 0.75f, s * 0.13f, p)
            }
            true
        },
        colors = listOf(col("color", "Silk", 0xE0F4F4FA), col("body", "Spider", 0xFF111014)),
        clip = false,
    )
    fx(
        EffectType.IVY_FRAME, "Ivy frame growth", O,
        "Ivy creeping up the sides and over the top of the screen, leaves popping open, then starting again (Growths 0: fully grown).",
        listOf(size("Leaf size", 0.45f), speed("Growths / loop", 0, 3, 1), seed(),
            ch("where", "Grows", 0, "On both sides", "On the left", "On the right"), f("gap", "Leaf spacing", 0.5f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("vine", "Vine thickness", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), b("flowers", "Blossoms", false),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val mn = min(f.width(), f.height())
            val q = fr(sp * t + 0.45f)
            val grown = if (sp == 0) 1f else if (q < 0.72f) sm(0f, 0.72f, q) else if (q < 0.9f) 1f else 1f - sm(0.9f, 1f, q)
            val reach = 0.14f + 0.86f * grown
            val leafS = mn * (0.028f + 0.04f * p("size"))
            val flowers = p("flowers") > 0.5f; val leaf = col("color"); val stem = col("stem")
            val path = Path(); val vine = Path()
            val inset = mn * 0.035f
            for (side in 0 until 2) {
                if (i("where") == 2 - side) continue
                // from a bottom corner up the side, then along the top to the middle
                val up = f.height() - 2 * inset; val across = f.width() / 2f - inset
                val total = up + across
                val cnt = (total / (leafS * 0.95f * p("gap"))).toInt().coerceIn(8, 90)
                val dir = if (side == 0) 1f else -1f
                val x0 = if (side == 0) f.left + inset else f.right - inset
                val pos = FloatArray(2)
                fun point(s: Float) {
                    val d = s * total
                    val wave = mn * 0.018f * sin(d / mn * 22f + side * 2f)
                    if (d < up) { pos[0] = x0 + wave; pos[1] = f.bottom - inset - d }
                    else { pos[0] = x0 + dir * (d - up); pos[1] = f.top + inset + wave }
                }
                vine.reset(); point(0f); vine.moveTo(pos[0], f.bottom + leafS); vine.lineTo(pos[0], pos[1])
                for (k in 1..cnt) { val s = k / cnt.toFloat(); if (s > reach) break; point(s); vine.lineTo(pos[0], pos[1]) }
                stroke(p, stem, max(1f, mn * 0.012f * p("vine"))); c.drawPath(vine, p)
                for (k in 0 until cnt) {
                    val s = k / cnt.toFloat()
                    if (s > reach) break
                    val open = if (sp == 0) 1f else easeOutBack((reach - s) * 9f)
                    if (open <= 0.02f) continue
                    point(s)
                    val r = leafS * (0.65f + 0.6f * hash(side, k, 1)) * open
                    val tangent = if (s * total < up) -90f else if (side == 0) 0f else 180f
                    val a = tangent + (if (k % 2 == 0) 65f else -65f) + 25f * (hash(side, k, 2) - 0.5f) + 5f * osc(max(1, abs(sp)) * 2, hash(side, k, 3))
                    c.save(); c.translate(pos[0], pos[1]); c.rotate(a); c.translate(r * 0.25f, 0f)
                    // a three-lobed ivy leaf
                    path.reset(); path.moveTo(0f, 0f)
                    path.quadTo(0f, -r * 0.9f, r * 0.6f, -r * 0.8f); path.quadTo(r * 0.6f, -r * 0.35f, r * 0.95f, -r * 0.3f)
                    path.lineTo(r * 1.45f, 0f); path.lineTo(r * 0.95f, r * 0.3f)
                    path.quadTo(r * 0.6f, r * 0.35f, r * 0.6f, r * 0.8f); path.quadTo(0f, r * 0.9f, 0f, 0f); path.close()
                    fill(p, mixRgb(leaf, if (hash(side, k, 4) < 0.5f) 0xFF12361A.toInt() else 0xFFC6E86A.toInt(), 0.4f * hash(side, k, 5))); c.drawPath(path, p)
                    stroke(p, 0x90D8F0B0.toInt(), max(1f, r * 0.07f)); c.drawLine(0f, 0f, r * 1.1f, 0f, p)
                    c.restore()
                    if (flowers && k % 4 == 2) {
                        fill(p, col("flower"))
                        for (j in 0 until 5) c.drawCircle(pos[0] + cos(TAU * j / 5f) * r * 0.42f, pos[1] + sin(TAU * j / 5f) * r * 0.42f, r * 0.34f, p)
                        fill(p, 0xFFFFD84A.toInt()); c.drawCircle(pos[0], pos[1], r * 0.26f, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Leaves", 0xFF3F8F3A), col("stem", "Vine", 0xFF5A4426), col("flower", "Blossoms", 0xFFFFC2E0)),
        clip = false,
    )
    fx(
        EffectType.ROPE_TASSELS, "Rope swing tassels", O,
        "Silky tassels hanging from a twisted cord along the top, swinging like pendulums.",
        listOf(n("count", "Tassels", 2, 14, 6, TrackHint.PLAIN), f("length", "Cord length", 0f, 1f, 0.45f), f("swing", "Swing", 0f, 1f, 0.5f), speed("Swings / loop", 0, 4, 1), seed(),
            ch("wave", "Swinging", 0, "One after another", "All together", "Each on its own"), f("size", "Tassel size", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("pos", "Height", 0f, 0.8f, 0.045f, TrackHint.HEIGHT).down(),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val cnt = i("count")
            val gap = f.width() / cnt
            val s = min(gap * 0.55f, u * 0.09f) * p("size")
            val y0 = f.top + f.height() * p("pos")
            val color = col("color"); val band = col("color2")
            val span = bK12Span(); val wave = i("wave")
            val rope = max(1f, u * 0.022f)
            stroke(p, mixRgb(band, 0xFF000000.toInt(), 0.3f), rope); c.drawLine(span.left, y0, span.right, y0, p)
            stroke(p, mixRgb(band, -1, 0.3f), rope * 0.3f)
            var x = f.left + floor((span.left - f.left) / rope) * rope
            while (x < span.right) { c.drawLine(x, y0 + rope * 0.38f, x + rope * 0.7f, y0 - rope * 0.38f, p); x += rope }
            for (col0 in bK12Columns(s * 4f)) for (k in 0 until cnt) {
                val ph = when (wave) { 1 -> 0f; 2 -> hash(k, 3); else -> k * 0.13f }
                val x0 = f.left + col0 * f.width() + (k + 0.5f) * gap
                val len = f.height() * (0.06f + 0.22f * p("length")) * (0.7f + 0.6f * hash(k, 1))
                val ang = p("swing") * 24f * if (sp == 0) 0f else osc(sp, ph)
                c.save(); c.rotate(ang, x0, y0)
                stroke(p, band, max(1f, u * 0.008f)); c.drawLine(x0, y0, x0, y0 + len, p)
                val ty = y0 + len
                // the skirt trails the swing a little
                c.rotate(p("swing") * 14f * if (sp == 0) 0f else osc(sp, ph - 0.2f), x0, ty)
                stroke(p, color, max(1f, s * 0.07f))
                for (j in 0..10) {
                    val q = j / 10f - 0.5f
                    stroke(p, if (j % 2 == 0) color else mixRgb(color, 0xFF200008.toInt(), 0.3f), max(1f, s * 0.09f))
                    c.drawLine(x0 + q * s * 0.3f, ty + s * 0.4f, x0 + q * s * 1.05f, ty + s * (1.55f + 0.15f * hash(k, j, 2)), p)
                }
                fill(p, color); c.drawCircle(x0, ty + s * 0.22f, s * 0.27f, p)
                fill(p, band); c.drawRoundRect(x0 - s * 0.22f, ty + s * 0.36f, x0 + s * 0.22f, ty + s * 0.55f, s * 0.06f, s * 0.06f, p)
                fill(p, 0x70FFFFFF); c.drawCircle(x0 - s * 0.08f, ty + s * 0.14f, s * 0.08f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Tassel", 0xFFD63A4C), col("color2", "Cord", 0xFFE8B84A)),
        clip = false,
    )
    fx(
        EffectType.CURTAIN_SIDES, "Curtain sway sides", O,
        "Velvet drapes framing both sides of the screen under a scalloped top, the folds gently moving.",
        listOf(f("width", "Width", 0f, 1f, 0.45f), speed("Sways / loop", 0, 4, 1), b("tie", "Tied back", true), b("valance", "Top drape", true),
            ch("sides", "Drapes", 0, "Both", "Left", "Right"), n("folds", "Folds", 2, 8, 3, TrackHint.PLAIN), f("sway", "Sway", 0f, 3f, 1f),
            f("tieY", "Tie height", 0.25f, 0.9f, 0.62f, TrackHint.HEIGHT).copy(visible = { k -> k("tie") > 0.5f }),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val s = bK12Span()
            val cw = f.width() * (0.1f + 0.2f * p("width"))
            val color = col("color"); val gold = col("trim")
            val dark = mixRgb(color, 0xFF000000.toInt(), 0.62f); val lite = mixRgb(color, 0xFFFFD0C0.toInt(), 0.22f)
            val path = Path()
            val top = min(s.top, f.top); val bottom = max(s.bottom, f.bottom)
            val fold = cw / i("folds"); val tieY = p("tieY")
            for (side in 0 until 2) {
                if (i("sides") == 2 - side) continue
                c.save()
                c.translate(if (side == 0) f.left else f.right, 0f)
                if (side == 1) c.scale(-1f, 1f)
                val out = if (side == 0) f.left - s.left else s.right - f.right
                // x = 0 at the frame's edge, inward positive; folds run from outside in
                val folds = ceil((out + cw) / fold).toInt()
                val steps = 24
                val xs = Array(folds + 2) { FloatArray(steps + 1) }
                val ys = FloatArray(steps + 1) { top + (bottom - top) * it / steps }
                for (k in xs.indices) for (j in 0..steps) {
                    val x1 = cw - k * fold
                    val weight = cl(x1 / cw)
                    val vf = cl((ys[j] - f.top) / f.height())
                    val sway = if (sp == 0) 0f else fold * 0.3f * p("sway") * vf * osc(sp, vf * 0.6f - k * 0.17f + side * 0.3f)
                    // gathered at the tie: the drape narrows there and fans out below
                    val pinch = if (p("tie") > 0.5f) { val d = (vf - tieY) / 0.26f; 1f - 0.55f * weight * max(0f, 1f - d * d) } else 1f
                    xs[k][j] = (if (x1 > 0f) x1 * pinch else x1) + sway * weight
                }
                // a line down the drape, [q] of the way from fold edge k to the one outside it
                fun trace(k: Int, q: Float) {
                    path.reset()
                    for (j in 0..steps) {
                        val x = lerp(xs[k][j], xs[k + 1][j], q)
                        if (j == 0) path.moveTo(x, ys[j]) else path.lineTo(x, ys[j])
                    }
                }
                for (k in folds downTo 0) {
                    trace(k, 0f)
                    for (j in steps downTo 0) path.lineTo(xs[k + 1][j] - fold * 0.15f, ys[j])
                    path.close()
                    fill(p, color); c.drawPath(path, p)
                    stroke(p, withA(lite, 110), fold * 0.42f); trace(k, 0.45f); c.drawPath(path, p)
                    stroke(p, withA(lite, 150), fold * 0.14f); c.drawPath(path, p)
                    stroke(p, withA(dark, 140), fold * 0.45f); trace(k, 0.9f); c.drawPath(path, p)
                    stroke(p, dark, max(1f, fold * 0.12f)); trace(k, 0f); c.drawPath(path, p)
                }
                if (p("tie") > 0.5f) {
                    val y = f.top + f.height() * tieY
                    stroke(p, gold, max(1f, u * 0.022f))
                    path.reset(); path.moveTo(-out, y - cw * 0.2f); path.quadTo(cw * 0.2f, y + cw * 0.18f, cw * 0.47f, y - cw * 0.03f); c.drawPath(path, p)
                    fill(p, gold); c.drawCircle(cw * 0.42f, y + cw * 0.08f, cw * 0.09f, p)
                    stroke(p, gold, max(1f, cw * 0.035f))
                    for (j in -2..2) c.drawLine(cw * 0.42f, y + cw * 0.12f, cw * (0.42f + j * 0.04f), y + cw * 0.36f, p)
                }
                c.restore()
            }
            if (p("valance") > 0.5f) {
                val h = f.height() * 0.07f
                val sw = f.width() / 4f
                for (col0 in bK12Columns(sw)) for (k in 0 until 4) {
                    val x = f.left + col0 * f.width() + k * sw
                    path.reset(); path.moveTo(x, f.top - h * 0.3f); path.lineTo(x + sw, f.top - h * 0.3f); path.lineTo(x + sw, f.top + h * 0.6f)
                    path.quadTo(x + sw / 2f, f.top + h * 1.7f, x, f.top + h * 0.6f); path.close()
                    fill(p, -1); p.shader = LinearGradient(x, 0f, x + sw, 0f, intArrayOf(dark, lite, dark), null, Shader.TileMode.CLAMP)
                    c.drawPath(path, p); p.shader = null
                    stroke(p, gold, max(1f, u * 0.01f))
                    path.reset(); path.moveTo(x, f.top + h * 0.6f); path.quadTo(x + sw / 2f, f.top + h * 1.7f, x + sw, f.top + h * 0.6f); c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Velvet", 0xFFA81430), col("trim", "Trim", 0xFFE8B84A)),
        clip = false,
    )
    fx(
        EffectType.STAGE_SMOKE_FLOOR, "Stage smoke floor", O,
        "Low, heavy stage fog rolling and curling along the bottom of the screen.",
        listOf(amount("Density", 0.7f), f("height", "Height", 0f, 1f, 0.4f), speed("Drifts / loop", -4, 4, 1), seed(),
            ch("edge", "Where", 0, "Along the bottom", "Along the top"), f("size", "Cloud size", 0.4f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), n("count", "Clouds", 6, 80, 34, TrackHint.PLAIN),
        ),
        draw { c, p ->
            bK12Base(c)
            if (amt <= 0f) return@draw true
            val f = frame; val up = i("edge") == 1; val s0 = bK12Span()
            // along the top: everything on its head
            val s = if (!up) s0 else RectF(s0.left, 2f * f.centerY() - s0.bottom, s0.right, 2f * f.centerY() - s0.top)
            c.save(); if (up) c.scale(1f, -1f, f.centerX(), f.centerY())
            val hgt = f.height() * (0.1f + 0.3f * p("height"))
            val color = col("color")
            val base = max(f.bottom, s.bottom)
            fill(p, -1); p.shader = LinearGradient(0f, f.bottom - hgt * 0.7f, 0f, f.bottom, color and 0xFFFFFF, withA(color, (170 * amt).toInt()), Shader.TileMode.CLAMP)
            c.drawRect(s.left, f.bottom - hgt * 0.7f, s.right, f.bottom, p); p.shader = null
            if (base > f.bottom) {
                fill(p, -1); p.shader = LinearGradient(0f, f.bottom, 0f, f.bottom + hgt, withA(color, (170 * amt).toInt()), color and 0xFFFFFF, Shader.TileMode.CLAMP)
                c.drawRect(s.left, f.bottom, s.right, base, p); p.shader = null
            }
            val cnt = i("count")
            for (col0 in bK12Columns(hgt)) for (k in 0 until cnt) {
                val dir = if (k % 3 == 0) -1 else 1
                val x = f.left + (col0 + fr(hash(k, 1) + dir * sp * t)) * f.width()
                val low = hash(k, 2)
                val r = hgt * (0.28f + 0.35f * hash(k, 3)) * p("size") * (1f + 0.15f * osc(max(1, abs(sp)) * 2, hash(k, 4)))
                val y = f.bottom - hgt * 0.75f * low * low + hgt * 0.1f * osc(max(1, abs(sp)), hash(k, 5))
                for (wrap in -1..1) {
                    val px = x + wrap * f.width()
                    if (px + r * 1.6f < f.left + col0 * f.width() || px - r * 1.6f > f.left + (col0 + 1) * f.width()) continue
                    val shade = if (k % 2 == 0) color else mixRgb(color, col("shade"), 0.35f)
                    c.save(); c.translate(px, y); c.scale(1.6f, 0.8f)
                    fill(p, -1); p.shader = RadialGradient(0f, 0f, max(1f, r), intArrayOf(withA(shade, (190 * amt).toInt()), withA(shade, (90 * amt).toInt()), shade and 0xFFFFFF), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                    c.drawCircle(0f, 0f, max(1f, r), p); p.shader = null
                    c.restore()
                }
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Smoke", 0xFFE4E6F4), col("shade", "Darker clouds", 0xFF7C7C9C)),
        clip = false,
    )
    fx(
        EffectType.CREDITS_BAR, "Rolling credits bar", O,
        "A slim dark panel down one side with tiny made-up credits scrolling upward.",
        listOf(ch("side", "Side", 1, "Left", "Right", "Middle"), f("width", "Width", 0f, 1f, 0.45f), f("dim", "Panel darkness", 0f, 1f, 0.75f), speed("Rolls / loop", 1, 4, 1),
            ch("dir", "Rolls", 0, "Up", "Down"), f("size", "Text size", 0.5f, 1.5f, 1f, TrackHint.WIDTH, "×%.2f"),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val s = bK12Span()
            val bw = f.width() * (0.18f + 0.18f * p("width"))
            val side = i("side")
            val x0 = if (side == 0) f.left else if (side == 2) f.centerX() - bw / 2f else f.right - bw
            val cx0 = x0 + bw / 2f
            fill(p, withA(col("panel"), (255 * p("dim")).toInt())); c.drawRect(x0, s.top, x0 + bw, s.bottom, p)
            stroke(p, col("accent"), max(1f, u * 0.006f))
            val edge = if (i("side") == 0) x0 + bw else x0
            c.drawLine(edge, s.top, edge, s.bottom, p)
            if (side == 2) c.drawLine(x0 + bw, s.top, x0 + bw, s.bottom, p)
            val ts = max(5f, bw * 0.125f) * p("size"); val block = ts * 3.4f
            val period = block * B12_ROLES.size
            val off = (if (i("dir") == 1) 1f - fr(sp * t) else fr(sp * t)) * period
            val k0 = floor((s.top - f.top + off) / block).toInt() - 1; val k1 = ceil((s.bottom - f.top + off) / block).toInt() + 1
            c.save(); c.clipRect(x0, s.top, x0 + bw, s.bottom)
            for (k in k0..k1) {
                val y = f.top + k * block - off
                val j = Math.floorMod(k, B12_ROLES.size)
                text(c, p, B12_ROLES[j], cx0, y + ts * 0.6f, ts * 0.82f, col("accent"))
                text(c, p, B12_NAMES[j], cx0, y + ts * 1.8f, ts, col("color"), bold = false)
            }
            c.restore()
            true
        },
        colors = listOf(col("color", "Names", 0xFFF2F2F2), col("accent", "Titles", 0xFFFFC84A), col("panel", "Panel", 0xFF08080E)),
        clip = false,
    )
    fx(
        EffectType.BARCODE_SCAN, "Barcode scan pass", O,
        "A barcode label stuck on the screen with a red laser line sweeping back and forth across it.",
        listOf(size("Label size", 0.5f), f("pos", "Height", 0f, 1f, 0.95f).down(), speed("Scans / loop", 1, 6, 2), seed(),
            f("posX", "Left ↔ right", 0f, 1f, 0.5f), f("tilt", "Tilt", -45f, 45f, 0f, TrackHint.ANGLE, "%.0f°"),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame
            val lw = min(f.width(), f.height()) * (0.24f + 0.36f * p("size")); val lh = lw * 0.5f
            val at = if (m.anchor.mode == AnchorMode.DEFAULT) null else anchorAt(0.5f, 0.5f)
            val cx0 = at?.x ?: (f.centerX() + (f.width() - lw * 1.1f) * (p("posX") - 0.5f))
            val cy0 = at?.y ?: (f.top + lh * 0.6f + (f.height() - lh * 1.2f) * p("pos"))
            c.save(); if (p("tilt") != 0f) c.rotate(p("tilt"), cx0, cy0)
            val l = cx0 - lw / 2f; val top = cy0 - lh / 2f
            fill(p, 0x50000000); c.drawRoundRect(l + lw * 0.02f, top + lw * 0.03f, l + lw * 1.02f, top + lh + lw * 0.03f, lw * 0.05f, lw * 0.05f, p)
            fill(p, col("paper")); c.drawRoundRect(l, top, l + lw, top + lh, lw * 0.05f, lw * 0.05f, p)
            val unit = lw * 0.86f / 70f
            var x = l + lw * 0.07f
            var k = 0
            fill(p, col("ink"))
            while (x < l + lw * 0.92f) {
                val bar = unit * (1 + (hash(k, 1) * 3f).toInt())
                val guard = k < 2 || x > l + lw * 0.86f
                c.drawRect(x, top + lh * 0.1f, min(x + bar, l + lw * 0.93f), top + lh * if (guard) 0.9f else 0.74f, p)
                x += bar + unit * (1 + (hash(k, 2) * 2.4f).toInt()); k++
            }
            val digits = (0 until 10).joinToString("") { (hash(it, 3) * 10f).toInt().coerceIn(0, 9).toString() }
            text(c, p, digits, cx0, top + lh * 0.85f, lh * 0.16f, col("ink"), mono = true)
            val laser = col("color")
            val q = fr(sp * t)
            val sweep = 0.5f - 0.5f * cos(TAU * q)
            val lx = l - lw * 0.04f + lw * 1.08f * sweep
            val wd = max(1f, lw * 0.012f)
            stroke(p, withA(laser, 70), wd * 6f); c.drawLine(lx, top - lh * 0.25f, lx, top + lh * 1.25f, p)
            stroke(p, withA(laser, 150), wd * 2.5f); c.drawLine(lx, top - lh * 0.25f, lx, top + lh * 1.25f, p)
            stroke(p, mixRgb(laser, -1, 0.5f), wd); c.drawLine(lx, top - lh * 0.25f, lx, top + lh * 1.25f, p)
            // a flash when a pass ends
            val flash = max(0f, 1f - abs(q - 0.5f) * 9f)
            if (flash > 0f) bK12Glow(c, p, l + lw, cy0, lw * 0.35f, withA(0xFF60FF80.toInt(), (220 * flash).toInt()))
            c.restore()
            true
        },
        colors = listOf(col("color", "Laser", 0xFFFF1E2D), col("paper", "Label", 0xFFFFFFFF), col("ink", "Bars", 0xFF101014)),
        clip = false,
    )
    fx(
        EffectType.PRICE_LABELS, "Price gun labels", O,
        "Price-gun stickers slapped onto the element one after another, then peeling away to start over.",
        listOf(n("count", "Labels", 1, 16, 6, TrackHint.PLAIN), size("Label size", 0.45f), speed("Rounds / loop", 1, 4, 1), seed(),
            ch("says", "Says", 0, "Prices and deals", "Only prices", "SALE", "NEW", "-50%"), f("spread", "Spread", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("tilt", "Random tilt", 0f, 4f, 1f, TrackHint.ANGLE),
        ),
        draw { c, p ->
            bK12Base(c)
            val b = bounds; val cnt = i("count")
            val lw = max(b.width(), b.height()) * (0.22f + 0.22f * p("size")); val lh = lw * 0.55f
            val q = fr(sp * t + 0.55f)
            val paper = col("color"); val says = i("says")
            val path = Path()
            for (k in 0 until cnt) {
                val born = 0.55f * k / cnt
                val age = q - born
                if (age < 0f) continue
                val gone = sm(0.88f, 0.99f, q - born * 0.12f)
                val pop = if (age < 0.08f) 1f + 0.8f * (1f - age / 0.08f) else 1f
                val alpha = (255 * cl(age / 0.03f) * (1f - gone)).toInt()
                if (alpha <= 0) continue
                // spread around the element in turn, jittered
                val a = TAU * (k * 0.381966f + hash(0, 1))
                val rr = (0.55f + 0.4f * hash(k, 2)) * p("spread")
                val x = b.centerX() + cos(a) * rr * b.width() / 2f
                val y = b.centerY() + sin(a) * rr * b.height() / 2f + gone * lh
                c.save(); c.translate(x, y); c.rotate((hash(k, 3) - 0.5f) * 44f * p("tilt") + gone * 30f); c.scale(pop, pop)
                val color = if (k % 3 == 1) col("color2") else paper
                path.reset()
                val teeth = 9
                path.moveTo(-lw / 2, -lh / 2)
                for (j in 1..teeth) path.lineTo(-lw / 2 + lw * j / teeth, -lh / 2 + if (j % 2 == 1) lh * 0.09f else 0f)
                path.lineTo(lw / 2, lh / 2)
                for (j in 1..teeth) path.lineTo(lw / 2 - lw * j / teeth, lh / 2 - if (j % 2 == 1) lh * 0.09f else 0f)
                path.close()
                fill(p, withA(0xFF000000.toInt(), alpha / 4)); c.save(); c.translate(lw * 0.03f, lh * 0.09f); c.drawPath(path, p); c.restore()
                fill(p, withA(color, alpha)); c.drawPath(path, p)
                val ink = withA(col("ink"), alpha)
                val pick = ((hash(k, 4) * B12_PRICES.size).toInt() + k) % B12_PRICES.size
                val word = when (says) {
                    1 -> B12_PRICES[intArrayOf(0, 1, 4, 6)[pick % 4]]
                    2 -> "SALE"; 3 -> "NEW"; 4 -> "-50%"
                    else -> B12_PRICES[pick]
                }
                text(c, p, word, 0f, -lh * 0.06f, lh * 0.5f, ink)
                fill(p, ink)
                for (j in 0 until 14) c.drawRect(-lw * 0.3f + j * lw * 0.043f, lh * 0.22f, -lw * 0.3f + j * lw * 0.043f + lw * 0.012f * (1 + j * 7 % 3), lh * 0.34f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Label", 0xFFFFF03A), col("color2", "Second label", 0xFFFF8A3D), col("ink", "Printing", 0xFF181014)),
        clip = false,
    )
    fx(
        EffectType.CHECKOUT_BEEP, "Checkout beep", O,
        "A scanner beam runs down the element, then it flashes with a ring and a \"BEEP!\".",
        listOf(speed("Beeps / loop", 1, 4, 1), amount("Flash", 0.6f), b("word", "Show \"beep\"", true), lineW(), lineSoft(),
            ch("beam", "Beam moves", 0, "Down", "Up", "Sideways"), n("rings", "Rings", 0, 4, 2, TrackHint.PLAIN), b("marks", "Corner marks", true),
            ch("says", "Word", 0, "BEEP!", "SOLD!", "OK!", "THANKS!").copy(visible = { k -> k("word") > 0.5f }),
        ),
        draw { c, p ->
            bK12Base(c)
            val b = bounds; val q = fr(sp * t)
            val color = col("color")
            val half = max(b.width(), b.height()) / 2f
            val thin = max(1f, u * 0.008f)
            // corner marks of the scan window, green once read
            val read = q >= 0.45f
            val mark = if (read) col("color2") else color
            val pad = half * 0.14f; val len = half * 0.35f
            stroke(p, mark, thin * 1.6f)
            if (p("marks") > 0.5f) for (k in 0 until 4) {
                val x = if (k % 2 == 0) b.left - pad else b.right + pad
                val y = if (k < 2) b.top - pad else b.bottom + pad
                c.drawLine(x, y, x + if (k % 2 == 0) len else -len, y, p)
                c.drawLine(x, y, x, y + if (k < 2) len else -len, p)
            }
            if (!read) {
                val beam = i("beam"); val go = q / 0.45f
                if (beam == 2) {
                    val x = b.left - pad + (b.width() + 2 * pad) * go
                    fill(p, -1); p.shader = LinearGradient(x - half * 0.3f, 0f, x, 0f, color and 0xFFFFFF, withA(color, 120), Shader.TileMode.CLAMP)
                    c.drawRect(x - half * 0.3f, b.top - pad, x, b.bottom + pad, p); p.shader = null
                    stroke(p, withA(color, 90), thin * 4f); c.drawLine(x, b.top - pad * 2, x, b.bottom + pad * 2, p)
                    stroke(p, mixRgb(color, -1, 0.35f), thin); c.drawLine(x, b.top - pad * 2, x, b.bottom + pad * 2, p)
                    return@draw true
                }
                val back = if (beam == 1) -1f else 1f
                val y = b.top - pad + (b.height() + 2 * pad) * (if (beam == 1) 1f - go else go)
                fill(p, -1); p.shader = LinearGradient(0f, y - half * 0.3f * back, 0f, y, color and 0xFFFFFF, withA(color, 120), Shader.TileMode.CLAMP)
                c.drawRect(b.left - pad, min(y, y - half * 0.3f * back), b.right + pad, max(y, y - half * 0.3f * back), p); p.shader = null
                stroke(p, withA(color, 90), thin * 4f); c.drawLine(b.left - pad * 2, y, b.right + pad * 2, y, p)
                stroke(p, mixRgb(color, -1, 0.35f), thin); c.drawLine(b.left - pad * 2, y, b.right + pad * 2, y, p)
            } else {
                val e = (q - 0.45f) / 0.55f
                bK12Glow(c, p, b.centerX(), b.centerY(), half * 1.3f, withA(0xFFFFFFFF.toInt(), (255 * amt * max(0f, 1f - e * 4f)).toInt()))
                for (ring in 0 until i("rings")) {
                    val g = cl(e * max(1.4f, 1f + ring * 0.25f) - ring * 0.25f)
                    if (g <= 0f || g >= 1f) continue
                    stroke(p, withA(col("color2"), (255 * (1f - g)).toInt()), thin * 2.5f * (1f - g * 0.5f))
                    c.drawCircle(b.centerX(), b.centerY(), half * (0.5f + 0.9f * g), p)
                }
                if (p("word") > 0.5f && e < 0.75f) {
                    c.save(); c.translate(b.right - half * 0.15f, b.top + half * 0.05f); c.rotate(12f)
                    val s = half * 0.34f * easeOutBack(e * 6f)
                    val says = when (i("says")) { 1 -> "SOLD!"; 2 -> "OK!"; 3 -> "THANKS!"; else -> "BEEP!" }
                    text(c, p, says, 0f, 0f, s, col("color2"), 0xFF10221A.toInt())
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("color", "Beam", 0xFFFF2A3A), col("color2", "Beep", 0xFF4DFF88)),
        clip = false,
    )
    fx(
        EffectType.INVADERS_ROW, "Pixel invaders row", O,
        "Rows of blocky pixel aliens marching in steps across the top of the screen.",
        listOf(n("count", "Per row", 3, 14, 6, TrackHint.PLAIN), n("rows", "Rows", 1, 3, 2, TrackHint.PLAIN), size("Alien size", 0.6f), speed("Marches / loop", -4, 4, 1),
            ch("kind", "Aliens", 0, "All three", "Only the first", "Only the second", "Only the third"), f("pos", "Height", 0f, 0.9f, 0.035f, TrackHint.HEIGHT).down(), b("same", "All march the same way", false),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame; val s = bK12Span()
            val gap = f.width() / i("count")
            // one pixel of the sprite, at least one screen pixel
            val px = max(1f, floor(gap * (0.045f + 0.045f * p("size"))))
            // shapes and colors repeat every three: one march covers that many places, in quarter steps
            val steps = 12
            val at = floor(fr(sp * t) * steps).toInt()
            val pose = at and 1; val only = i("kind"); val same = p("same") > 0.5f
            for (row in 0 until i("rows")) {
                val dir = if (same || row % 2 == 0) 1 else -1
                val off = dir * at * gap * 3f / steps
                val y = f.top + f.height() * p("pos") + row * px * 11f + if (pose == 1) px else 0f
                val k0 = floor((s.left - f.left - off) / gap).toInt() - 1; val k1 = ceil((s.right - f.left - off) / gap).toInt() + 1
                for (k in k0..k1) {
                    val x = f.left + off + (k + 0.5f) * gap - px * 5f
                    val kind = Math.floorMod(k + row, 3)
                    val art = B12_ALIENS[if (only > 0) only - 1 else kind][pose]
                    val color = when (kind) { 0 -> col("color"); 1 -> col("color2"); else -> col("color3") }
                    for (pass in 0 until 2) {
                        fill(p, if (pass == 0) 0xA0000000.toInt() else color); p.isAntiAlias = false
                        val o = if (pass == 0) max(1f, px * 0.5f) else 0f
                        for ((j, line) in art.withIndex()) for ((q, ch0) in line.withIndex()) {
                            if (ch0 == '1') c.drawRect(x + q * px + o, y + j * px + o, x + (q + 1) * px + o, y + (j + 1) * px + o, p)
                        }
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "First", 0xFF5CFF6A), col("color2", "Second", 0xFF4DE8FF), col("color3", "Third", 0xFFFF5CD2)),
        clip = false,
    )
    fx(
        EffectType.PAC_CHASE, "Pac chase dots", O,
        "A hungry round critter chomps its way along a line of dots at the bottom; the dots grow back behind it.",
        listOf(size("Size", 0.45f), n("count", "Dots", 6, 30, 12, TrackHint.PLAIN), speed("Trips / loop", -4, 4, 1), f("pos", "Height", 0f, 1f, 0.95f).down(),
            ch("food", "Dots", 0, "Dots", "Squares", "Stars", "Hearts"), f("mouth", "Mouth", 0f, 2f, 1f), b("spikes", "Spikes", true), b("chaser", "Chased by a ghost", false),
        ),
        draw { c, p ->
            bK12Base(c)
            val f = frame
            val r = u * (0.05f + 0.06f * p("size"))
            val y = f.top + r * 1.3f + (f.height() - r * 2.6f) * p("pos")
            val gap = f.width() / i("count")
            val dir = if (sp < 0) -1f else 1f
            val head = fr(sp * t + 0.2f * dir)
            val color = col("color"); val food = i("food"); val dot = Path(); val chaser = p("chaser") > 0.5f
            for (col0 in bK12Columns(r * 2f)) {
                val l = f.left + col0 * f.width()
                for (k in 0 until i("count")) {
                    val x = l + (k + 0.5f) * gap
                    // how long ago (in trips) the critter passed this dot
                    val age = fr((head - (k + 0.5f) / i("count")) * dir)
                    val back = if (sp == 0) (if (age < 0.5f) 0f else 1f) else sm(0.2f, 0.34f, age)
                    if (back <= 0f || age > 1f - r / f.width()) continue
                    val power = k == i("count") * 3 / 4
                    val rr = max(1f, r * if (power) 0.42f * (1f + 0.2f * osc(6)) else 0.18f) * back
                    if (food == 0) {
                        fill(p, 0x80000000.toInt()); c.drawCircle(x, y, rr * 1.35f, p)
                        fill(p, col("color2")); c.drawCircle(x, y, rr, p)
                    } else for (pass in 0..1) {
                        val rs = rr * if (pass == 0) 1.7f else 1.3f
                        when (food) { 1 -> { dot.reset(); dot.addRect(x - rs * 0.8f, y - rs * 0.8f, x + rs * 0.8f, y + rs * 0.8f, Path.Direction.CW) }; 2 -> star(dot, x, y, rs * 1.3f); else -> heart(dot, x, y, rs) }
                        fill(p, if (pass == 0) 0x80000000.toInt() else col("color2")); c.drawPath(dot, p)
                    }
                }
                for (wrap in -1..0) {
                    val x = l + (head + wrap) * f.width() + if (wrap == -1) 0f else 0f
                    if (x < l - r * 2f || x > l + f.width() + r * 2f) continue
                    if (chaser) {
                        // a wavy-hemmed ghost close behind
                        val gx = x - dir * r * 2.7f; val g = Path()
                        g.moveTo(gx - r * 0.9f, y + r); g.lineTo(gx - r * 0.9f, y - r * 0.1f)
                        g.arcTo(gx - r * 0.9f, y - r, gx + r * 0.9f, y + r * 0.8f, 180f, 180f, false)
                        g.lineTo(gx + r * 0.9f, y + r)
                        val lift = if (sin(TAU * i("count") * n * t) > 0f) 0.3f else 0.1f
                        for (j in 0 until 3) { g.lineTo(gx + r * (0.6f - 0.6f * j), y + r * (1f - lift)); g.lineTo(gx + r * (0.3f - 0.6f * j), y + r) }
                        g.close()
                        fill(p, col("ghost")); c.drawPath(g, p)
                        for (side in -1..1 step 2) {
                            fill(p, -1); c.drawCircle(gx + (side * 0.38f + dir * 0.1f) * r, y - r * 0.2f, r * 0.25f, p)
                            fill(p, 0xFF20306A.toInt()); c.drawCircle(gx + (side * 0.38f + dir * 0.2f) * r, y - r * 0.2f, r * 0.13f, p)
                        }
                    }
                    c.save(); c.translate(x, y); c.scale(dir, 1f)
                    // spikes on its back
                    val path = Path()
                    for (s in 0 until 3) {
                        val a = PIF * (1.08f + s * 0.17f)
                        path.moveTo(cos(a - 0.2f) * r * 0.95f, sin(a - 0.2f) * r * 0.95f)
                        path.lineTo(cos(a - 0.08f) * r * 1.4f, sin(a - 0.08f) * r * 1.4f)
                        path.lineTo(cos(a + 0.2f) * r * 0.95f, sin(a + 0.2f) * r * 0.95f)
                    }
                    if (p("spikes") > 0.5f) { fill(p, mixRgb(color, 0xFF002018.toInt(), 0.4f)); c.drawPath(path, p) }
                    val open = 4f + 40f * p("mouth") * abs(sin(PIF * (i("count") * n) * t))
                    fill(p, color); c.drawArc(-r, -r, r, r, open, 360f - 2f * open, true, p)
                    stroke(p, 0xFF10241C.toInt(), max(1f, r * 0.09f)); c.drawArc(-r, -r, r, r, open, 360f - 2f * open, true, p)
                    fill(p, -1); c.drawCircle(r * 0.08f, -r * 0.5f, r * 0.27f, p)
                    fill(p, 0xFF10141C.toInt()); c.drawCircle(r * 0.17f, -r * 0.5f, r * 0.14f, p)
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("color", "Critter", 0xFF38D9A0), col("color2", "Dots", 0xFFFFE9B0), col("ghost", "Ghost", 0xFFFF6A8A)),
        clip = false,
    )
}
