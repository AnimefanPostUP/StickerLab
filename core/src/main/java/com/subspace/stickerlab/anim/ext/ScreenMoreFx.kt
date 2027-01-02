package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Twenty screen-space effects (drawn over the camera frame, listed in ScreenSpace.TYPES).
 * All sizes scale with [u], all animations loop seamlessly over t in 0..1.
 */

internal fun GenReg.screenMoreFx() {
    val O = EffectGroup.OVERLAY

    // 1. Comic halftone & gutter frame
    fx(
        EffectType.SC_COMIC_HALFTONE, "Comic page frame", O,
        "A crisp comic-book panel border with Ben-Day halftone dots in the corners.",
        listOf(amount("Strength", 0.85f), size("Border", 0.4f), speed("Pulses / loop", 0, 4, 0)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val bw = (0.02f + p("size") * 0.05f) * min(w, h)
            val pulse = if (sp == 0) 1f else 0.75f + 0.25f * sin(TAU * sp * t)
            fill(p, fade(col("color"), amt * 0.9f))
            val step = max(6f, min(w, h) * 0.035f)
            var y = step * 0.5f
            while (y < h) {
                var x = step * 0.5f
                while (x < w) {
                    val dx = min(x, w - x) / w.toFloat()
                    val dy = min(y, h - y) / h.toFloat()
                    val edge = 1f - min(dx, dy) * 3.5f
                    if (edge > 0f) c.drawCircle(x, y, step * 0.36f * edge * pulse, p)
                    x += step
                }
                y += step
            }
            stroke(p, fade(col("ink"), amt), bw)
            c.drawRect(bw * 0.5f, bw * 0.5f, w - bw * 0.5f, h - bw * 0.5f, p)
            true
        },
        colors = listOf(col("color", "Dots", 0xFFFF3D7F), col("ink", "Frame", 0xFF14141C)),
        blend = ModBlend.OVER, clip = false,
    )

    // 2. Thermal camera HUD
    fx(
        EffectType.SC_THERMAL_HUD, "Thermal HUD", O,
        "A thermal-imaging viewfinder with targeting reticle and temperature scale.",
        listOf(amount("Strength", 0.85f), speed("Scan / loop", 0, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            stroke(p, fade(col("color"), amt * 0.85f), max(1.2f, s * 0.005f))
            val r = s * 0.14f
            c.drawCircle(w * 0.5f, h * 0.5f, r, p)
            c.drawLine(w * 0.5f - r * 1.5f, h * 0.5f, w * 0.5f - r * 0.4f, h * 0.5f, p)
            c.drawLine(w * 0.5f + r * 0.4f, h * 0.5f, w * 0.5f + r * 1.5f, h * 0.5f, p)
            c.drawLine(w * 0.5f, h * 0.5f - r * 1.5f, w * 0.5f, h * 0.5f - r * 0.4f, p)
            c.drawLine(w * 0.5f, h * 0.5f + r * 0.4f, w * 0.5f, h * 0.5f + r * 1.5f, p)
            val bx = w - s * 0.08f; val by0 = h * 0.25f; val by1 = h * 0.75f
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(bx, by0, bx, by1, intArrayOf(0xFFFFF040.toInt(), 0xFFFF3D2E.toInt(), 0xFF3D5AFE.toInt()), null, Shader.TileMode.CLAMP)
            p.alpha = (amt * 230).toInt()
            c.drawRoundRect(bx - s * 0.015f, by0, bx + s * 0.015f, by1, s * 0.01f, s * 0.01f, p)
            p.shader = null
            if (sp > 0) {
                val sy = by0 + (by1 - by0) * (0.5f + 0.5f * sin(TAU * sp * t))
                fill(p, fade(-1, amt))
                c.drawCircle(bx, sy, s * 0.018f, p)
            }
            true
        },
        colors = listOf(col("color", "HUD", 0xFF40FF90)),
        blend = ModBlend.OVER, clip = false,
    )

    // 3. Dual-tube night vision goggles
    fx(
        EffectType.SC_NIGHT_GOGGLES, "Night vision goggles", O,
        "Dual circular night-vision tubes with green tint and subtle scanlines.",
        listOf(amount("Strength", 0.9f), speed("Flicker / loop", 0, 8, 2)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val fl = if (sp == 0) 1f else 0.9f + 0.1f * sin(TAU * sp * t)
            fill(p, fade(col("tint"), 0.22f * amt * fl))
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            // (the tubes overlap on a narrow picture: joined, not cut out of each other)
            val tubes = Path().apply { addCircle(w * 0.34f, h * 0.5f, s * 0.32f, Path.Direction.CW) }
            tubes.op(Path().apply { addCircle(w * 0.66f, h * 0.5f, s * 0.32f, Path.Direction.CW) }, Path.Op.UNION)
            val path = Path().apply { addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW) }
            path.op(tubes, Path.Op.DIFFERENCE)
            fill(p, fade(0xFF050806.toInt(), 0.88f * amt))
            c.drawPath(path, p)
            true
        },
        colors = listOf(col("tint", "Phosphor", 0xFF39FF6A)),
        blend = ModBlend.OVER, clip = false,
    )

    // 4. Diagonal rainbow prism light leak
    fx(
        EffectType.SC_RAINBOW_PRISM, "Rainbow prism leak", O,
        "A soft diagonal rainbow prism flare drifts across the camera lens.",
        listOf(amount("Strength", 0.7f), speed("Drifts / loop", -4, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val shift = fr(sp * t)
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0x00FF0000, 0x80FF4D6D.toInt(), 0x80FFD166.toInt(), 0x8036C2FF.toInt(), 0x000000FF),
                floatArrayOf(0f, 0.25f + 0.1f * sin(TAU * shift), 0.5f, 0.75f + 0.1f * cos(TAU * shift), 1f),
                Shader.TileMode.CLAMP,
            )
            p.alpha = (amt * 200).toInt()
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null
            true
        },
        blend = ModBlend.ADD, clip = false,
    )

    // 5. Overhead concert stage truss
    fx(
        EffectType.SC_STAGE_TRUSS, "Stage truss & beams", O,
        "An overhead metal lighting truss with sweeping concert beams.",
        listOf(amount("Strength", 0.8f), speed("Sweeps / loop", -4, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val th = s * 0.08f
            fill(p, fade(0xFF14161D.toInt(), amt))
            c.drawRect(0f, 0f, w.toFloat(), th, p)
            for (k in 0..3) {
                val lx = w * (0.15f + k * 0.23f)
                val ang = 28f * sin(TAU * (sp * t + k * 0.25f))
                val sv = c.save(); c.translate(lx, th); c.rotate(ang)
                val beam = Path().apply { moveTo(-s * 0.02f, 0f); lineTo(s * 0.02f, 0f); lineTo(s * 0.22f, h.toFloat()); lineTo(-s * 0.22f, h.toFloat()); close() }
                fill(p, fade(if (k % 2 == 0) col("color") else col("color2"), 0.25f * amt))
                c.drawPath(beam, p)
                c.restoreToCount(sv)
            }
            true
        },
        colors = listOf(col("color", "Beam 1", 0xFF3DE0FF), col("color2", "Beam 2", 0xFFFF4D9E)),
        blend = ModBlend.OVER, clip = false,
    )

    // 6. 90s Camcorder OSD
    fx(
        EffectType.SC_CAMCORDER_90S, "90s Camcorder OSD", O,
        "Retro camcorder on-screen display with blinking PLAY, tape timer, and corner brackets.",
        listOf(amount("Strength", 0.9f), speed("Blinks / loop", 1, 6, 2)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val m = s * 0.07f; val ln = s * 0.08f
            stroke(p, fade(col("color"), amt), max(1.5f, s * 0.008f))
            for (sx in floatArrayOf(m, w - m)) for (sy in floatArrayOf(m, h - m)) {
                val dx = if (sx < w * 0.5f) ln else -ln
                val dy = if (sy < h * 0.5f) ln else -ln
                c.drawLine(sx, sy, sx + dx, sy, p); c.drawLine(sx, sy, sx, sy + dy, p)
            }
            val blink = 0.5f + 0.5f * sin(TAU * sp * t)
            if (blink > 0.35f) text(c, p, "PLAY ▶", m + s * 0.04f, m + s * 0.07f, s * 0.055f, fade(col("color"), amt))
            text(c, p, "SP 0:04:12", w - m - s * 0.16f, h - m - s * 0.03f, s * 0.045f, fade(col("color"), amt))
            true
        },
        colors = listOf(col("color", "Text", 0xFFFFFFFF)),
        blend = ModBlend.OVER, clip = false,
    )

    // 7. Sniper scope crosshair
    fx(
        EffectType.SC_SNIPER_SCOPE, "Scope crosshair", O,
        "A circular rifle-scope vignette with mil-dot crosshairs.",
        listOf(amount("Strength", 0.9f), speed("Sways / loop", 0, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val ox = if (sp == 0) 0f else s * 0.02f * sin(TAU * sp * t)
            val oy = if (sp == 0) 0f else s * 0.015f * cos(TAU * sp * t)
            val cx0 = w * 0.5f + ox; val cy0 = h * 0.5f + oy
            val r = s * 0.42f
            val mask = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
                addCircle(cx0, cy0, r, Path.Direction.CW)
            }
            fill(p, fade(0xFF0A0C10.toInt(), 0.92f * amt)); c.drawPath(mask, p)
            stroke(p, fade(col("color"), amt * 0.8f), max(1f, s * 0.004f))
            c.drawLine(cx0 - r, cy0, cx0 + r, cy0, p)
            c.drawLine(cx0, cy0 - r, cx0, cy0 + r, p)
            c.drawCircle(cx0, cy0, r * 0.35f, p)
            true
        },
        colors = listOf(col("color", "Reticle", 0xFF1A1E24)),
        blend = ModBlend.OVER, clip = false,
    )

    // 8. Subway window & passing lights
    fx(
        EffectType.SC_SUBWAY_WINDOW, "Subway window", O,
        "Rounded train window frame with bright tunnel lights streaking past.",
        listOf(amount("Strength", 0.85f), speed("Streaks / loop", -6, 6, 3)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            for (k in 0..3) {
                val ph = fr(sp * t + k * 0.25f)
                val x = ph * (w + s * 0.4f) - s * 0.2f
                val y = h * (0.2f + k * 0.18f)
                fill(p, fade(col("light"), 0.45f * amt))
                c.drawRoundRect(x, y, x + s * 0.28f, y + s * 0.04f, s * 0.02f, s * 0.02f, p)
            }
            val bw = s * 0.08f
            val frame = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
                addRoundRect(bw, bw, w - bw, h - bw, s * 0.12f, s * 0.12f, Path.Direction.CW)
            }
            fill(p, fade(0xFF1C2028.toInt(), amt)); c.drawPath(frame, p)
            true
        },
        colors = listOf(col("light", "Tunnel lights", 0xFFFFD875)),
        blend = ModBlend.OVER, clip = false,
    )

    // 9. Neon sign border glow
    fx(
        EffectType.SC_NEON_SIGN_GLOW, "Neon border glow", O,
        "A glowing neon tube frame around the screen that hums and flickers.",
        listOf(amount("Strength", 0.9f), speed("Flickers / loop", 0, 12, 3)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val fl = if (sp == 0) 1f else 0.72f + 0.28f * sin(TAU * sp * t)
            val pad = s * 0.05f
            stroke(p, fade(col("color"), 0.45f * amt * fl), s * 0.035f)
            c.drawRoundRect(pad, pad, w - pad, h - pad, s * 0.06f, s * 0.06f, p)
            stroke(p, fade(-1, 0.9f * amt * fl), max(1.5f, s * 0.009f))
            c.drawRoundRect(pad, pad, w - pad, h - pad, s * 0.06f, s * 0.06f, p)
            true
        },
        colors = listOf(col("color", "Neon", 0xFFFF36A3)),
        blend = ModBlend.ADD, clip = false,
    )

    // 10. VHS tracking bar
    fx(
        EffectType.SC_VHS_TRACKING, "VHS tracking bar", O,
        "A rolling band of VHS tape static and tracking lines sweeping vertically.",
        listOf(amount("Strength", 0.85f), speed("Rolls / loop", -4, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val bh = s * 0.14f
            // (in from above the picture, out below it)
            val cy0 = if (sp == 0) h * 0.5f else fr(sp * t) * (h + bh) - bh * 0.5f
            fill(p, fade(-1, 0.22f * amt))
            c.drawRect(0f, cy0 - bh * 0.5f, w.toFloat(), cy0 + bh * 0.5f, p)
            stroke(p, fade(-1, 0.6f * amt), max(1f, s * 0.004f))
            for (k in 0..8) {
                val y = cy0 - bh * 0.4f + bh * 0.8f * hash(k, 2)
                c.drawLine(0f, y, w.toFloat(), y, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )

    // 11. Heart-shaped vignette
    fx(
        EffectType.SC_HEART_VIGNETTE, "Heart vignette", O,
        "A soft pulsing pink vignette shaped like a heart framing the scene.",
        listOf(amount("Strength", 0.85f), speed("Beats / loop", 0, 6, 2)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val sc = 1f + (if (sp == 0) 0f else 0.06f * sin(TAU * sp * t))
            val hp = Path(); heart(hp, w * 0.5f, h * 0.5f, s * 0.44f * sc)
            val mask = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
                addPath(hp)
            }
            fill(p, fade(col("color"), 0.72f * amt)); c.drawPath(mask, p)
            true
        },
        colors = listOf(col("color", "Tint", 0xFFFF4D88)),
        blend = ModBlend.OVER, clip = false,
    )

    // 12. Screen-edge lightning storm
    fx(
        EffectType.SC_LIGHTNING_STORM, "Storm lightning", O,
        "Electric lightning bolts crackle along the screen edges with brief flashes.",
        listOf(amount("Strength", 0.85f), speed("Strikes / loop", 1, 8, 3), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val st = step(n) % n
            val flash = (0.5f + 0.5f * sin(TAU * sp * t)).let { it * it * it }
            if (flash > 0.4f) {
                fill(p, fade(col("color"), 0.18f * flash * amt))
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            val bolt = Path()
            for (b in 0..1) {
                bolt.reset()
                var x = if (b == 0) w * 0.15f else w * 0.85f
                var y = 0f
                bolt.moveTo(x, y)
                for (q in 1..6) {
                    x += (hash(st, q, b) - 0.5f) * s * 0.12f
                    y = h * q / 6f
                    bolt.lineTo(x, y)
                }
                stroke(p, fade(col("color"), 0.65f * amt), s * 0.02f); c.drawPath(bolt, p)
                stroke(p, fade(-1, 0.9f * amt), max(1f, s * 0.006f)); c.drawPath(bolt, p)
            }
            true
        },
        colors = listOf(col("color", "Bolt", 0xFF70C8FF)),
        blend = ModBlend.ADD, clip = false,
    )

    // 13. Arcade cabinet bezel
    fx(
        EffectType.SC_ARCADE_BEZEL, "Arcade bezel", O,
        "A retro arcade cabinet screen border with glowing INSERT COIN prompt.",
        listOf(amount("Strength", 0.9f), speed("Blinks / loop", 1, 6, 2)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val bw = s * 0.08f
            val bezel = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
                addRoundRect(bw, bw, w - bw, h - bw, s * 0.05f, s * 0.05f, Path.Direction.CW)
            }
            fill(p, fade(0xFF151422.toInt(), amt)); c.drawPath(bezel, p)
            stroke(p, fade(col("color"), amt), max(1.5f, s * 0.01f))
            c.drawRoundRect(bw, bw, w - bw, h - bw, s * 0.05f, s * 0.05f, p)
            if (sin(TAU * sp * t) > 0f) {
                text(c, p, "INSERT COIN", w * 0.5f - s * 0.14f, h - bw * 0.35f, s * 0.042f, fade(col("color"), amt))
            }
            true
        },
        colors = listOf(col("color", "Trim", 0xFFFFD166)),
        blend = ModBlend.OVER, clip = false,
    )

    // 14. Underwater bubbles on lens
    fx(
        EffectType.SC_UNDERWATER_BUBBLES, "Underwater bubbles", O,
        "Translucent air bubbles rise across the camera lens with a cool ocean tint.",
        listOf(amount("Strength", 0.8f), n("count", "Bubbles", 1, BubbleSetup.MOST, 15, com.subspace.stickerlab.data.TrackHint.PLAIN), f("large", "Bubble size", 0.2f, 3f, 1f, com.subspace.stickerlab.data.TrackHint.WIDTH, "×%.2f"), speed("Rises / loop", 1, 4, 1), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            fill(p, fade(col("tint"), 0.16f * amt))
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            for (k in 0 until i("count").coerceIn(1, BubbleSetup.MOST)) {
                val hx = hash(k, 1); val hy = hash(k, 2); val hr = hash(k, 3)
                val x = hx * w + s * 0.02f * sin(TAU * (sp * t + hx))
                val r = s * (0.012f + 0.025f * hr) * p("large"); val off = s * 0.05f * max(1f, p("large"))
                val y = h + off - fr(hy + sp * t) * (h + 2f * off)
                stroke(p, fade(-1, 0.7f * amt), max(1f, r * 0.15f)); c.drawCircle(x, y, r, p)
                fill(p, fade(-1, 0.55f * amt)); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.22f, p)
            }
            true
        },
        colors = listOf(col("tint", "Water", 0xFF1E90FF)),
        blend = ModBlend.OVER, clip = false,
    )

    // 15. Frosty corners
    fx(
        EffectType.SC_FROST_CORNERS, "Frosty corners", O,
        "Icy blue frost crystals creep inward from all four corners of the screen.",
        listOf(amount("Strength", 0.85f), speed("Shimmers / loop", 0, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val sh = if (sp == 0) 1f else 0.88f + 0.12f * sin(TAU * sp * t)
            for (cx0 in floatArrayOf(0f, w.toFloat())) for (cy0 in floatArrayOf(0f, h.toFloat())) {
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(cx0, cy0, s * 0.45f * sh, intArrayOf(fade(col("color"), 0.85f * amt), fade(col("color"), 0f)), null, Shader.TileMode.CLAMP)
                c.drawCircle(cx0, cy0, s * 0.45f * sh, p)
                p.shader = null
            }
            true
        },
        colors = listOf(col("color", "Frost", 0xFFB8ECFF)),
        blend = ModBlend.OVER, clip = false,
    )

    // 16. Polaroid snap flash + frame
    fx(
        EffectType.SC_POLAROID_SNAP, "Polaroid snap", O,
        "An instant-photo white frame with a camera flash burst at the start of the loop.",
        listOf(amount("Strength", 0.9f), speed("Flashes / loop", 1, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val m = s * 0.06f; val bot = s * 0.18f
            val frame = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
                addRect(m, m, w - m, h - bot, Path.Direction.CW)
            }
            fill(p, fade(0xFFFAF8F2.toInt(), amt)); c.drawPath(frame, p)
            val ph = fr(sp * t)
            val flash = if (ph < 0.2f) (1f - ph / 0.2f) else 0f
            if (flash > 0f) {
                fill(p, fade(-1, flash * 0.8f * amt))
                c.drawRect(m, m, w - m, h - bot, p)
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )

    // 17. Firefly night
    fx(
        EffectType.SC_FIREFLY_NIGHT, "Firefly night", O,
        "Warm glowing fireflies drift and pulse gently across the screen.",
        listOf(amount("Strength", 0.85f), speed("Pulses / loop", 1, 6, 2), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            for (k in 0..16) {
                val hx = hash(k, 1); val hy = hash(k, 2); val hp = hash(k, 3)
                val x = (hx + 0.08f * sin(TAU * (t + hp))) * w
                val y = (hy + 0.08f * cos(TAU * (t + hx))) * h
                val pulse = 0.2f + 0.8f * (0.5f + 0.5f * sin(TAU * (sp * t + hp)))
                val r = s * (0.01f + 0.012f * hp)
                fill(p, fade(col("color"), 0.35f * pulse * amt)); c.drawCircle(x, y, r * 2.4f, p)
                fill(p, fade(-1, 0.9f * pulse * amt)); c.drawCircle(x, y, r * 0.65f, p)
            }
            true
        },
        colors = listOf(col("color", "Glow", 0xFFFFE04D)),
        blend = ModBlend.ADD, clip = false,
    )

    // 18. Glitch bars
    fx(
        EffectType.SC_GLITCH_BARS, "Screen glitch bars", O,
        "Colored RGB glitch bars flash across random horizontal bands of the screen.",
        listOf(amount("Strength", 0.85f), speed("Glitches / loop", 2, 16, 6), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val st = step(n) % n
            val s = min(w, h).toFloat()
            for (k in 0..5) {
                val y = hash(st, k, 1) * h
                val bh = s * (0.015f + 0.045f * hash(st, k, 2))
                val x = hash(st, k, 3) * w * 0.4f
                val bw = w * (0.3f + 0.6f * hash(st, k, 4))
                val col = when (k % 3) { 0 -> 0xFFFF2A6D.toInt(); 1 -> 0xFF05D9E8.toInt(); else -> 0xFFD1F7FF.toInt() }
                fill(p, fade(col, 0.45f * amt))
                c.drawRect(x, y, x + bw, y + bh, p)
            }
            true
        },
        blend = ModBlend.ADD, clip = false,
    )

    // 19. Dual sweeping spotlights
    fx(
        EffectType.SC_SPOTLIGHT_SWEEP, "Premiere spotlights", O,
        "Two bright premiere searchlight cones sweep back and forth from the bottom corners.",
        listOf(amount("Strength", 0.75f), speed("Sweeps / loop", 1, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            for (k in 0..1) {
                val bx = if (k == 0) w * 0.15f else w * 0.85f
                val ang = (if (k == 0) 25f else -25f) + 28f * sin(TAU * (sp * t + k * 0.5f))
                val sv = c.save(); c.translate(bx, h.toFloat()); c.rotate(ang)
                val cone = Path().apply { moveTo(-s * 0.02f, 0f); lineTo(s * 0.02f, 0f); lineTo(s * 0.25f, -h * 1.3f); lineTo(-s * 0.25f, -h * 1.3f); close() }
                fill(p, fade(col("color"), 0.28f * amt)); c.drawPath(cone, p)
                c.restoreToCount(sv)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFF4C2)),
        blend = ModBlend.ADD, clip = false,
    )

    // 20. Cute boba tea HUD frame
    fx(
        EffectType.SC_BUBBLE_TEA_HUD, "Boba frame", O,
        "A cozy pastel frame with floating dark boba pearls bobbing along the bottom.",
        listOf(amount("Strength", 0.85f), speed("Bobs / loop", 1, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val s = min(w, h).toFloat()
            val pad = s * 0.04f
            stroke(p, fade(col("frame"), amt), s * 0.025f)
            c.drawRoundRect(pad, pad, w - pad, h - pad, s * 0.08f, s * 0.08f, p)
            for (k in 0..7) {
                val x = w * (0.12f + k * 0.11f)
                val y = h - s * 0.08f + s * 0.025f * sin(TAU * (sp * t + k * 0.2f))
                val r = s * 0.032f
                fill(p, fade(col("pearl"), amt)); c.drawCircle(x, y, r, p)
                fill(p, fade(-1, 0.55f * amt)); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.22f, p)
            }
            true
        },
        colors = listOf(col("frame", "Cup", 0xFFFFD6E0), col("pearl", "Pearls", 0xFF3A241E)),
        blend = ModBlend.OVER, clip = false,
    )
}
