package com.subspace.stickerlab.anim

import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * The seventeenth set, part three (22): moving landscapes behind the element: hills, mountains,
 * forests, deserts, seas, rivers and farms in parallax layers. Drawn behind it ([ModBlend.BEHIND]).
 * Helpers: GenFx17Core.kt.
 */

fun GenReg.seventeenthFxC() {
    val O = EffectGroup.OVERLAY
    fun sp1(label: String = "Scrolls / loop") = speed(label, -4, 4, 1)
    fun hz(def: Float) = f("horizon", "Horizon", 0f, 1f, def, TrackHint.HEIGHT).down()

    fx(
        EffectType.ROLLING_HILLS, "Rolling hills", O,
        "Green hills roll past behind the element in layers, the far ones pale and slow, with little trees on the near hill.",
        listOf(hz(0.55f), sp1(), seed(), f("trees", "Trees", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.3f + 0.5f * p("horizon")); val per = fl.width() * 2f; val gc = col("grass")
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.7f))
            for (l in 0..2) {
                val base = hy + fl.height() * 0.12f * l; val off = shift(l + 1, per)
                fill(p, mix(gc, col("sky"), 0.55f - l * 0.25f)); c.drawPath(ridgePath(fl.left, fl.right, base, fl.height() * 0.06f, per, off, 10 + l, fl.bottom, 0.4f), p)
                if (l == 2) strip(fl.left, fl.right, per / 6f, off, 6) { x, id -> if (hash(id, 1, 3) > 0.8f * (1f - p("trees"))) tree(c, p, x, base - fl.height() * 0.06f * ridge(x + off, per, 12, 0.4f) + fmin * 0.01f, fmin * 0.14f, tone(gc, 0.7f)) }
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF8CCBF2), col("grass", "Grass", 0xFF5DAA48)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.MOUNTAIN_RANGE, "Mountain range", O,
        "Jagged snow-capped mountains in hazy layers slide past behind the element, the nearest ones dark with forest.",
        listOf(hz(0.6f), f("height", "Peak height", 0f, 1f, 0.5f, TrackHint.HEIGHT), sp1(), seed(), f("snow", "Snow", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.35f + 0.45f * p("horizon")); val amp = fl.height() * (0.08f + p("height") * 0.2f); val per = fl.width() * 2f
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.65f))
            for (l in 0..2) {
                val base = hy + fl.height() * 0.08f * l; val off = shift(l + 1, per)
                val path = ridgePath(fl.left, fl.right, base - amp * 0.3f, amp * (1.3f - l * 0.3f), per, off, 20 + l, fl.bottom, 0.55f, sharp = true)
                fill(p, mix(col("rock"), col("sky"), 0.6f - l * 0.28f)); c.drawPath(path, p)
                if (l == 0) { c.save(); c.clipPath(path); fill(p, 0xEEFFFFFF.toInt()); c.drawRect(fl.left, fl.top, fl.right, base - amp * (1.35f - p("snow")), p); c.restore() }
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF7DB4E8), col("rock", "Mountains", 0xFF2E3F52)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.PINE_FOREST, "Pine forest", O,
        "Rows of pine trees rush past behind the element, darker and faster the closer they are, mist between them.",
        listOf(hz(0.7f), n("count", "Trees / row", 3, 20, 9, TrackHint.PLAIN), sp1(), seed(), ch("kind", "Trees", 0, "Pines", "Round trees"), f("size", "Tree height", 0.3f, 2f, 1f, TrackHint.HEIGHT, "×%.1f"), f("mist", "Mist", 0f, 1f, 0.2f, TrackHint.OPACITY), f("wind", "Wind", 0f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.4f + 0.5f * p("horizon")); val per = fl.width() * 1.6f; val m = i("count"); val lc = col("leaf"); val ts = p("size"); val wind = if (sp == 0) 0f else p("wind")
            sky(c, p, fl, col("sky"), mix(col("sky"), -1, 0.6f))
            for (l in 0..2) {
                val off = shift(l + 1, per); val ht = fl.height() * (0.25f + l * 0.12f); val base = g + fl.height() * 0.04f * l
                strip(fl.left, fl.right, per / m, off, m) { x, id ->
                    val th = ht * (0.75f + 0.4f * hash(id, l, 8)) * ts
                    tree(c, p, x + per / m * 0.5f * hash(id, l, 7), base, th, mix(lc, col("sky"), 0.6f - l * 0.3f), pine = i("kind") == 0, sway = if (wind == 0f) 0f else wind * th * 0.12f * (0.4f + sin(TAU * (n * t + hash(id, l, 9)))))
                }
                fill(p, withA(mix(col("sky"), -1, 0.5f), Math.round(250f * p("mist")))); c.drawRect(fl.left, base - ht * 0.3f, fl.right, base, p)
            }
            fill(p, tone(lc, 0.5f)); c.drawRect(fl.left, g + fl.height() * 0.08f, fl.right, fl.bottom, p)
            true
        },
        colors = listOf(col("sky", "Sky", 0xFFB7D4E6), col("leaf", "Pines", 0xFF234F3A)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.DESERT_DUNES, "Desert dunes", O,
        "Golden dunes drift by under a hot sky, cacti standing on the near dune and the air shimmering.",
        listOf(hz(0.55f), sp1(), seed(), f("cacti", "Cacti", 0f, 1f, 0.6f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.3f + 0.5f * p("horizon")); val per = fl.width() * 2f; val sd = col("sand")
            sky(c, p, fl, col("sky"), col("sky2"))
            puff(c, p, fl.left + fl.width() * 0.8f, fl.top + fl.height() * 0.15f, fmin * 0.16f, 0xFFFFF4C8.toInt(), 0.8f)
            for (l in 0..2) {
                val base = hy + fl.height() * 0.1f * l; val off = shift(l + 1, per)
                fill(p, tone(sd, 1.15f - l * 0.15f)); c.drawPath(ridgePath(fl.left, fl.right, base, fl.height() * 0.05f, per, off, 30 + l, fl.bottom, 0.3f), p)
                if (l == 2) strip(fl.left, fl.right, per / 4f, off, 4) { x, id ->
                    if (hash(id, 1, 31) < p("cacti")) {
                        val by = base - fl.height() * 0.05f * ridge(x + off, per, 32, 0.3f); val h = fmin * 0.16f; val w = h * 0.12f
                        fill(p, 0xFF3E8A4C.toInt()); c.drawRoundRect(x - w, by - h, x + w, by + 2f, w, w, p)
                        c.drawRoundRect(x - w * 3.2f, by - h * 0.7f, x - w * 1.6f, by - h * 0.35f, w * 0.7f, w * 0.7f, p); c.drawRect(x - w * 2.4f, by - h * 0.45f, x, by - h * 0.32f, p)
                        c.drawRoundRect(x + w * 1.6f, by - h * 0.85f, x + w * 3.2f, by - h * 0.5f, w * 0.7f, w * 0.7f, p); c.drawRect(x, by - h * 0.6f, x + w * 2.4f, by - h * 0.47f, p)
                    }
                }
            }
            true
        },
        colors = listOf(col("sand", "Sand", 0xFFE0B26A), col("sky", "Sky top", 0xFF6FB6E8), col("sky2", "Sky low", 0xFFFFE7B8)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.OCEAN_WAVES, "Open sea", O,
        "The open sea to the horizon: rows of waves roll toward you, bigger up close, white crests catching the light.",
        listOf(hz(0.4f), n("rows", "Wave rows", 3, 12, 7, TrackHint.PLAIN), speed("Waves / loop", 1, 6, 1), lineW(), lineSoft(), f("height", "Wave height", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.1f"), f("length", "Wave length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.1f")),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.2f + 0.5f * p("horizon")); val wc = col("water"); val nr = i("rows")
            sky(c, p, RectF(fl.left, fl.top, fl.right, hy), col("sky"), mix(col("sky"), -1, 0.7f))
            fill(p, wc); c.drawRect(fl.left, hy, fl.right, fl.bottom, p)
            val q = fr(n * t)
            for (r in nr downTo 0) {
                val z = r + 1f - q; val k = 1f / z; val y = hy + (fl.bottom - hy) * k
                if (y <= hy) continue
                val amp = fl.height() * 0.03f * k * p("height"); val per = fl.width() * 0.5f * k * p("length") + 4f
                val path = Path(); path.moveTo(fl.left - 2f, fl.bottom); var x = fl.left - 2f
                while (x <= fl.right + 4f) { path.lineTo(x, y - amp * (0.5f + 0.5f * sin(TAU * (x / per + r * 0.37f)))); x += max(2f, per / 12f) }
                path.lineTo(fl.right + 4f, fl.bottom); path.close()
                fill(p, tone(wc, 0.8f + 0.35f * k)); c.drawPath(path, p)
                stroke(p, withA(col("crest"), ink(0.6f * k)), max(1f, amp * 0.25f)); c.drawPath(path, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky", 0xFF8FC6F0), col("water", "Sea", 0xFF1F6FA8), col("crest", "Crests", 0xFFFFFFFF)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.BEACH_SHORE, "Beach", O,
        "A sunny beach: the sea washes up the sand in foamy waves and slides back, palm trees swaying at the side.",
        listOf(speed("Waves / loop", 1, 4, 2), lineW(), lineSoft(), f("horizon", "Horizon", 0f, 1f, 0.42f, TrackHint.HEIGHT).down(), n("palms", "Palms", 0, 2, 2, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * p("horizon"); val sand = col("sand")
            sky(c, p, RectF(fl.left, fl.top, fl.right, hy), col("sky"), col("sky2"))
            fill(p, col("water")); c.drawRect(fl.left, hy, fl.right, fl.bottom, p)
            val wash = 0.5f + 0.5f * sin(TAU * n * t)
            val shore = hy + fl.height() * (0.18f + 0.08f * wash)
            fill(p, sand)
            val path = Path(); path.moveTo(fl.left - 2f, fl.bottom); var x = fl.left - 2f
            while (x <= fl.right + 3f) { path.lineTo(x, shore + fl.height() * 0.02f * sin(TAU * x / fl.width() * 2f + 1f)); x += max(2f, fl.width() / 60f) }
            path.lineTo(fl.right + 3f, fl.bottom); path.close(); c.drawPath(path, p)
            stroke(p, withA(-1, ink(0.85f)), max(2f, fmin * 0.015f)); c.drawPath(path, p)
            for (side in 0 until i("palms")) {
                val bx = if (side == 0) fl.left + fl.width() * 0.1f else fl.right - fl.width() * 0.08f; val by = fl.bottom; val tx = bx + fmin * 0.05f; val ty = fl.top + fl.height() * 0.3f
                stroke(p, 0xFF8A5A2E.toInt(), max(2f, fmin * 0.025f)); c.drawLine(bx, by, tx, ty, p)
                fill(p, 0xFF2F8A3E.toInt())
                for (k in 0 until 6) { val a = TAU * k / 6f + 0.15f * osc(2, k * 0.1f); val lx = tx + cos(a) * fmin * 0.16f; val ly = ty + sin(a) * fmin * 0.07f + fmin * 0.04f
                    c.drawPath(Path().apply { moveTo(tx, ty); quadTo((tx + lx) / 2f, ty - fmin * 0.05f, lx, ly); quadTo((tx + lx) / 2f, ty - fmin * 0.01f, tx, ty) }, p) }
            }
            true
        },
        colors = listOf(col("sand", "Sand", 0xFFF2D7A0), col("sky", "Sky top", 0xFF6EC3F2), col("sky2", "Sky low", 0xFFD8F1FF), col("water", "Sea", 0xFF2C9AD0)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.MEADOW, "Flower meadow", O,
        "A meadow full of grass blades and flowers sways in the breeze as it drifts past, butterflies fluttering over it.",
        listOf(n("count", "Flowers", 5, 80, 30, TrackHint.PLAIN), sp1(), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.6f; val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), col("sky2"))
            fill(p, col("grass")); c.drawPath(ridgePath(fl.left, fl.right, g, fl.height() * 0.03f, per, shift(1, per), 40, fl.bottom, 0.3f), p)
            val m = i("count"); val off = shift(2, per)
            stroke(p, 0xFF4E9A3A.toInt(), max(1f, fmin * 0.004f))
            strip(fl.left, fl.right, per / m, off, m) { x, id ->
                val y = g + (fl.bottom - g) * (0.15f + 0.8f * hash(id, 1, 41)); val h = fmin * (0.05f + 0.05f * hash(id, 2, 41)); val sw = h * 0.3f * osc(2, hash(id, 3, 41))
                stroke(p, 0xFF4E9A3A.toInt(), max(1f, fmin * 0.004f)); c.drawLine(x, y, x + sw, y - h, p)
                fill(p, FLOWER_COLORS[id % FLOWER_COLORS.size]); for (k in 0 until 5) { val a = TAU * k / 5f; c.drawCircle(x + sw + cos(a) * h * 0.14f, y - h + sin(a) * h * 0.14f, h * 0.1f, p) }
                fill(p, 0xFFFFE14A.toInt()); c.drawCircle(x + sw, y - h, h * 0.08f, p)
            }
            for (k in 0 until 3) {
                val bx = fl.left + fr(t * (k + 1) * 0.5f + k * 0.3f) * fl.width(); val by = g - fl.height() * 0.1f + sin(TAU * (3 * t + k)) * fl.height() * 0.05f; val fw = abs(sin(TAU * 12 * t + k)) * fmin * 0.025f + fmin * 0.005f
                fill(p, FLOWER_COLORS[(k + 2) % FLOWER_COLORS.size]); c.drawOval(bx - fw, by - fmin * 0.015f, bx, by + fmin * 0.015f, p); c.drawOval(bx, by - fmin * 0.015f, bx + fw, by + fmin * 0.015f, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF9AD3F5), col("sky2", "Sky low", 0xFFF0F9FF), col("grass", "Grass", 0xFF7BC25A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SNOWY_PEAKS, "Snowy peaks", O,
        "A winter landscape of white peaks and snowy pines slides past while snowflakes drift down over everything.",
        listOf(n("count", "Snowflakes", 0, 150, 60, TrackHint.PLAIN), sp1(), seed(), f("horizon", "Horizon", 0f, 1f, 0.55f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * p("horizon"); val per = fl.width() * 2f
            sky(c, p, fl, col("sky"), col("sky2"))
            for (l in 0..1) { fill(p, if (l == 0) 0xFFDCE6F0.toInt() else 0xFFF6F9FC.toInt()); c.drawPath(ridgePath(fl.left, fl.right, hy + l * fl.height() * 0.12f, fl.height() * (0.18f - l * 0.08f), per, shift(l + 1, per), 50 + l, fl.bottom, 0.55f, sharp = l == 0), p) }
            strip(fl.left, fl.right, per / 7f, shift(2, per), 7) { x, id -> if (hash(id, 1, 51) > 0.3f) { tree(c, p, x, hy + fl.height() * 0.16f, fmin * 0.18f, 0xFF2E5A4A.toInt(), pine = true); fill(p, 0xEEFFFFFF.toInt()); c.drawCircle(x, hy + fl.height() * 0.16f - fmin * 0.17f, fmin * 0.015f, p) } }
            fill(p, 0xFFFFFFFF.toInt())
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * fr(hash(k, 1) + 0.03f * sin(TAU * (t + hash(k, 2)))); val y = fl.top + fr(t + hash(k, 3)) * fl.height()
                c.drawCircle(x, y, fmin * (0.003f + 0.006f * hash(k, 4)), p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF9EB8D6), col("sky2", "Sky low", 0xFFE9F0F7)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.VOLCANO, "Volcano", O,
        "A volcano behind the element puffs dark smoke and spits glowing lava that runs down its sides.",
        listOf(f("erupt", "Eruption", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Puffs / loop", 1, 6, 2), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val top = fl.top + fl.height() * 0.42f; val bx = fl.centerX()
            sky(c, p, fl, col("sky"), col("sky2"))
            for (k in 0 until 10) {
                val q = fr(n * t + k / 10f); val r = fmin * (0.05f + 0.18f * q)
                puff(c, p, bx + (hash(k, 1) - 0.5f) * fmin * 0.2f * q + fmin * 0.1f * q, top - q * fl.height() * 0.45f, r, 0xFF3A3236.toInt(), 0.7f * (1f - q) * p("erupt") + 0.1f)
            }
            val cone = Path().apply { moveTo(fl.left - 2f, fl.bottom); lineTo(bx - fmin * 0.08f, top); lineTo(bx + fmin * 0.08f, top); lineTo(fl.right + 2f, fl.bottom); close() }
            fill(p, 0xFF4A3A36.toInt()); c.drawPath(cone, p)
            puff(c, p, bx, top, fmin * 0.12f, 0xFFFF7A2A.toInt(), 0.8f * p("erupt"))
            stroke(p, col("lava"), max(2f, fmin * 0.012f))
            for (k in 0 until 3) { val len = fr(n * t * 0.5f + k / 3f); val ex = bx + (k - 1) * fmin * 0.1f; c.drawLine(bx + (k - 1) * fmin * 0.03f, top, lerp(bx, ex * 1f + (k - 1) * fl.width() * 0.2f, len), lerp(top, fl.bottom, len), p) }
            fill(p, 0xFFFFC04A.toInt())
            for (k in 0 until 12) { val q = fr(n * 2 * t + hash(k, 2)); val vx = (hash(k, 3) - 0.5f) * fmin * 0.8f; c.drawCircle(bx + vx * q, top - fmin * 0.6f * q + fmin * 0.9f * q * q, fmin * 0.008f * (1f - q) + 1f, p) }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF3A2A3A), col("sky2", "Sky low", 0xFFE07A4A), col("lava", "Lava", 0xFFFF6A1A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.WATERFALL, "Waterfall", O,
        "A tall waterfall pours over a green cliff behind the element, its water streaming down into a misty pool.",
        listOf(f("width", "Fall width", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Flows / loop", 1, 8, 3), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val fw = fl.width() * (0.15f + p("width") * 0.4f); val l = fl.left + fl.width() * p("x") - fw / 2f; val top = fl.top + fl.height() * 0.15f; val pool = fl.bottom - fl.height() * 0.15f
            sky(c, p, fl, col("sky"), col("sky2"))
            fill(p, 0xFF4F6B4A.toInt()); c.drawRect(fl.left, top, fl.right, pool, p)
            fill(p, 0xFF3C8A44.toInt()); c.drawPath(ridgePath(fl.left, fl.right, top, fmin * 0.03f, fl.width(), 0f, 60, top + fmin * 0.06f, 0.5f), p)
            fill(p, col("water")); c.drawRect(l, top, l + fw, pool, p)
            stroke(p, 0xCCFFFFFF.toInt(), max(1f, fmin * 0.006f))
            for (k in 0 until 18) { val x = l + fw * hash(k, 1, 61); val y = top + fr(n * t + hash(k, 2, 61)) * (pool - top); c.drawLine(x, y, x, y + fmin * 0.08f, p) }
            fill(p, col("pool")); c.drawRect(fl.left, pool, fl.right, fl.bottom, p)
            for (k in 0 until 6) puff(c, p, l + fw * (k + 0.5f) / 6f, pool, fmin * (0.07f + 0.03f * osc(3, k * 0.2f)), -1, 0.6f)
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF8CC8EE), col("sky2", "Sky low", 0xFFE0F2FA), col("water", "Falls", 0xFF9FD8F2), col("pool", "Pool", 0xFF5AA8D8)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.RIVER_FLOW, "River from above", O,
        "Looking down on a winding river: the water flows between grassy banks with stones and trees going by.",
        listOf(f("width", "River width", 0f, 1f, 0.4f, TrackHint.WIDTH), sp1("Bends / loop")),
        draw { c, p ->
            val fl = frame; val rw = fl.width() * (0.15f + p("width") * 0.3f); val per = fl.height() * 1.5f; val off = shift(1, per)
            fill(p, col("grass")); c.drawRect(fl, p)
            val path = Path(); val st = max(2f, fl.height() / 60f)
            var y = fl.top - 2f; path.moveTo(fl.centerX() - rw / 2f, y)
            fun mid(yy: Float) = fl.centerX() + fl.width() * 0.2f * ridge(yy - off, per, 70, 0.3f)
            while (y <= fl.bottom + st) { path.lineTo(mid(y) - rw / 2f, y); y += st }
            while (y >= fl.top - st) { path.lineTo(mid(y) + rw / 2f, y); y -= st }
            path.close()
            stroke(p, 0xFFD9C99A.toInt(), rw * 0.18f); c.drawPath(path, p)
            fill(p, col("water")); c.drawPath(path, p)
            stroke(p, 0x77FFFFFF, max(1f, fmin * 0.004f))
            for (k in 0 until 14) { val yy = fl.top + fr(hash(k, 1, 71) + 3 * sp * t / 1f) * fl.height(); val xx = mid(yy) + (hash(k, 2, 71) - 0.5f) * rw * 0.7f; c.drawLine(xx, yy, xx, yy + fmin * 0.04f, p) }
            for (k in 0 until 8) { val yy = fl.top + fr(hash(k, 3, 71) + sp * t) * fl.height() * 1.2f - fl.height() * 0.1f; val side = if (k % 2 == 0) -1f else 1f
                val xx = mid(yy) + side * (rw * 0.7f + fl.width() * 0.15f * hash(k, 4, 71)); fill(p, 0xFF3F7F35.toInt()); c.drawCircle(xx, yy, fmin * 0.05f, p); fill(p, 0xFF4E9A40.toInt()); c.drawCircle(xx - fmin * 0.01f, yy - fmin * 0.01f, fmin * 0.035f, p) }
            true
        },
        colors = listOf(col("grass", "Grass", 0xFF6DB352), col("water", "Water", 0xFF3E8CC6)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FARM_FIELDS, "Farmland", O,
        "Striped fields, a red barn and a turning windmill roll past under a big sky.",
        listOf(hz(0.5f), sp1(), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.3f + 0.4f * p("horizon")); val per = fl.width() * 1.8f
            sky(c, p, fl, col("sky"), col("sky2"))
            val fc = intArrayOf(0xFFE8C95A.toInt(), 0xFF8FC25A.toInt(), 0xFFB98A4A.toInt(), 0xFF6FA84A.toInt())
            for (r in 0..4) { val y0 = hy + (fl.bottom - hy) * r / 5f; val y1 = hy + (fl.bottom - hy) * (r + 1) / 5f
                strip(fl.left, fl.right, per / 3f, shift(1 + r / 2, per), 3) { x, id -> fill(p, fc[(id + r) % 4]); c.drawRect(x, y0, x + per / 3f + 1f, y1 + 1f, p) } }
            strip(fl.left, fl.right, per / 2f, shift(1, per), 2) { x, id ->
                if (id == 0) {
                    val bw = fmin * 0.18f; val by = hy + fmin * 0.02f
                    fill(p, col("barn")); c.drawRect(x, by - bw * 0.6f, x + bw, by, p)
                    c.drawPath(Path().apply { moveTo(x - bw * 0.05f, by - bw * 0.6f); lineTo(x + bw / 2f, by - bw); lineTo(x + bw * 1.05f, by - bw * 0.6f); close() }, p)
                    fill(p, -1); c.drawRect(x + bw * 0.38f, by - bw * 0.35f, x + bw * 0.62f, by, p)
                } else {
                    val mx = x; val my = hy - fmin * 0.12f
                    fill(p, 0xFFE9E2D2.toInt()); c.drawPath(Path().apply { moveTo(mx - fmin * 0.03f, hy + fmin * 0.01f); lineTo(mx - fmin * 0.015f, my); lineTo(mx + fmin * 0.015f, my); lineTo(mx + fmin * 0.03f, hy + fmin * 0.01f); close() }, p)
                    stroke(p, 0xFF7A6A5A.toInt(), max(1.5f, fmin * 0.008f))
                    for (k in 0..3) { val a = TAU * (k / 4f + t * 2f); c.drawLine(mx, my, mx + cos(a) * fmin * 0.1f, my + sin(a) * fmin * 0.1f, p) }
                }
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF8CC8F0), col("sky2", "Sky low", 0xFFEFF8FD), col("barn", "Barn", 0xFFB5332E)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ISLAND, "Desert island", O,
        "A tiny palm island bobs on a calm sea, the sun glittering on the water around it.",
        listOf(speed("Bobs / loop", 1, 4, 1), lineW(), lineSoft(), f("x", "Across", 0f, 1f, 0.72f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * 0.5f
            sky(c, p, RectF(fl.left, fl.top, fl.right, hy), col("sky"), col("sky2"))
            fill(p, col("water")); c.drawRect(fl.left, hy, fl.right, fl.bottom, p)
            fill(p, 0xAAFFFFFF.toInt())
            for (k in 0 until 20) { val x = fl.left + fl.width() * hash(k, 1, 81); val y = hy + (fl.bottom - hy) * hash(k, 2, 81); val tw = 0.5f + 0.5f * sin(TAU * (2 * t + hash(k, 3, 81))); c.drawRect(x, y, x + fmin * 0.04f * tw, y + 1.5f, p) }
            val ix = fl.left + fl.width() * p("x"); val iy = hy + fl.height() * 0.08f + osc(n) * fmin * 0.008f
            fill(p, 0xFFF2D7A0.toInt()); c.drawOval(ix - fmin * 0.16f, iy - fmin * 0.04f, ix + fmin * 0.16f, iy + fmin * 0.04f, p)
            stroke(p, 0xFF8A5A2E.toInt(), max(2f, fmin * 0.015f)); c.drawLine(ix, iy, ix + fmin * 0.04f, iy - fmin * 0.22f, p)
            fill(p, 0xFF2F8A3E.toInt())
            for (k in 0 until 5) { val a = PIF + TAU * k / 8f + 0.1f * osc(2, k * 0.2f); val tx = ix + fmin * 0.04f; val ty = iy - fmin * 0.22f
                c.drawPath(Path().apply { moveTo(tx, ty); quadTo(tx + cos(a) * fmin * 0.06f, ty - fmin * 0.04f, tx + cos(a) * fmin * 0.12f, ty + abs(sin(a)) * fmin * 0.05f + fmin * 0.02f); quadTo(tx + cos(a) * fmin * 0.06f, ty - fmin * 0.01f, tx, ty) }, p) }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF55B4EC), col("sky2", "Sky low", 0xFFCDEBFA), col("water", "Sea", 0xFF2A8CC4)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CANYON, "Red canyon", O,
        "Layered red-rock mesas and canyon walls slide past in the warm afternoon light.",
        listOf(hz(0.55f), sp1(), seed(), lineW(), lineSoft(), ch("kind", "Rocks", 0, "Flat mesas", "Pointed peaks", "Round domes"), f("tall", "Rock height", 0.2f, 3f, 1f, TrackHint.HEIGHT, "×%.1f")),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.3f + 0.45f * p("horizon")); val per = fl.width() * 2f; val rk = col("rock")
            sky(c, p, fl, col("sky"), col("haze"))
            for (l in 0..2) {
                val off = shift(l + 1, per); val gap = per / 4f; val base = hy + fl.height() * 0.12f * l
                fill(p, mix(rk, col("haze"), 0.5f - l * 0.22f))
                strip(fl.left, fl.right, gap, off, 4) { x, id ->
                    val h = fl.height() * (0.12f + 0.15f * hash(id, l, 91)) * p("tall"); val w = gap * (0.5f + 0.4f * hash(id, l, 92))
                    c.drawPath(Path().apply { 
                        moveTo(x, base)
                        when (i("kind")) {
                            0 -> { lineTo(x + w * 0.1f, base - h); lineTo(x + w * 0.9f, base - h) }
                            1 -> { lineTo(x + w * 0.35f, base - h); lineTo(x + w * 0.5f, base - h * 0.7f); lineTo(x + w * 0.7f, base - h * 1.15f) }
                            else -> cubicTo(x + w * 0.05f, base - h * 1.35f, x + w * 0.95f, base - h * 1.35f, x + w, base)
                        }
                        lineTo(x + w, base); close()
                    }, p)
                }
                c.drawRect(fl.left, base, fl.right, fl.bottom, p)
                stroke(p, withA(tone(rk, 0.7f), 90), max(1f, fmin * 0.004f)); c.drawLine(fl.left, base - fl.height() * 0.03f, fl.right, base - fl.height() * 0.03f, p)
            }
            true
        },
        colors = listOf(col("rock", "Rock", 0xFFB5552E), col("sky", "Sky", 0xFF7FB6E6), col("haze", "Haze", 0xFFFBE2C0)),
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.JUNGLE, "Jungle", O,
        "Dense jungle: big leaves and hanging vines sway around the frame while the green depths drift behind.",
        listOf(n("count", "Leaves", 4, 30, 14, TrackHint.PLAIN), speed("Sways / loop", 1, 4, 1), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame
            sky(c, p, fl, col("sky"), col("sky2"))
            for (k in 0 until 6) puff(c, p, fl.left + fl.width() * hash(k, 1, 101), fl.top + fl.height() * hash(k, 2, 101), fmin * 0.3f, 0xFF2E7A44.toInt(), 0.5f)
            stroke(p, 0xFF3A6A2A.toInt(), max(1.5f, fmin * 0.008f))
            for (k in 0 until 5) { val x = fl.left + fl.width() * (k + 0.5f) / 5f; val sw = fmin * 0.05f * osc(n, k * 0.2f); c.drawPath(Path().apply { moveTo(x, fl.top); quadTo(x + sw, fl.top + fl.height() * 0.3f, x + sw * 1.5f, fl.top + fl.height() * (0.3f + 0.3f * hash(k, 3, 101))) }, p) }
            for (k in 0 until i("count")) {
                val edge = k % 4; val u = hash(k, 4, 101)
                val (x, y) = when (edge) { 0 -> fl.left to fl.top + fl.height() * u; 1 -> fl.right to fl.top + fl.height() * u; 2 -> fl.left + fl.width() * u to fl.bottom; else -> fl.left + fl.width() * u to fl.top }
                val a = when (edge) { 0 -> 0f; 1 -> PIF; 2 -> -PIF / 2f; else -> PIF / 2f } + (hash(k, 5, 101) - 0.5f) * 1.2f + 0.12f * osc(n, hash(k, 6, 101))
                val l = fmin * (0.2f + 0.15f * hash(k, 7, 101)); val ex = x + cos(a) * l; val ey = y + sin(a) * l; val nx = -sin(a) * l * 0.3f; val ny = cos(a) * l * 0.3f
                fill(p, tone(col("leaf"), 0.8f + 0.4f * hash(k, 8, 101)))
                c.drawPath(Path().apply { moveTo(x, y); quadTo((x + ex) / 2f + nx, (y + ey) / 2f + ny, ex, ey); quadTo((x + ex) / 2f - nx, (y + ey) / 2f - ny, x, y) }, p)
            }
            true
        },
        colors = listOf(col("sky", "Green top", 0xFF1E5A3A), col("sky2", "Green low", 0xFF6DB35A), col("leaf", "Leaves", 0xFF2F8A3E)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.AUTUMN_PARK, "Autumn park", O,
        "An autumn park with orange trees drifts by while leaves tumble down and pile on the path.",
        listOf(n("count", "Falling leaves", 0, 60, 25, TrackHint.PLAIN), sp1(), seed()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * 0.75f; val per = fl.width() * 1.6f
            sky(c, p, fl, col("sky"), col("sky2"))
            strip(fl.left, fl.right, per / 5f, shift(1, per), 5) { x, id -> tree(c, p, x, g, fl.height() * (0.45f + 0.2f * hash(id, 1, 111)), AUTUMN[id % AUTUMN.size]) }
            fill(p, col("path")); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            for (k in 0 until i("count")) {
                val q = fr(t + hash(k, 1)); val x = fl.left + fl.width() * fr(hash(k, 2) + 0.05f * sin(TAU * (2 * t + hash(k, 3)))); val y = fl.top + q * (g - fl.top + fl.height() * 0.1f)
                c.save(); c.rotate(360f * (2 * t + hash(k, 4)), x, y); fill(p, AUTUMN[k % AUTUMN.size]); c.drawOval(x - fmin * 0.015f, y - fmin * 0.007f, x + fmin * 0.015f, y + fmin * 0.007f, p); c.restore()
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFFA9CBE6), col("sky2", "Sky low", 0xFFF6E7D2), col("path", "Path", 0xFFB9A07A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.NIGHT_LAKE, "Moonlit lake", O,
        "A still lake at night: the moon and its glittering path on the water, dark hills and fireflies along the shore.",
        listOf(hz(0.55f), speed("Ripples / loop", 1, 4, 1), f("x", "Moon across", 0f, 1f, 0.6f, TrackHint.WIDTH)),
        draw { c, p ->
            val fl = frame; val wl = fl.top + fl.height() * (0.35f + 0.4f * p("horizon")); val mx = fl.left + fl.width() * p("x"); val my = fl.top + fl.height() * 0.2f
            sky(c, p, RectF(fl.left, fl.top, fl.right, wl), col("sky"), col("sky2"))
            starsIn(c, p, RectF(fl.left, fl.top, fl.right, wl), 40, fmin * 0.004f)
            puff(c, p, mx, my, fmin * 0.15f, 0xFFFFF6D0.toInt(), 0.35f); fill(p, 0xFFFFF6D0.toInt()); c.drawCircle(mx, my, fmin * 0.06f, p)
            fill(p, 0xFF0E1733.toInt()); c.drawPath(ridgePath(fl.left, fl.right, wl, fl.height() * 0.05f, fl.width(), 0f, 120, wl + 1f, 0.5f), p)
            fill(p, col("water")); c.drawRect(fl.left, wl, fl.right, fl.bottom, p)
            fill(p, 0xCCFFF6D0.toInt())
            for (k in 0 until 18) { val y = wl + (fl.bottom - wl) * (k + 0.5f) / 18f; val w = fmin * 0.06f * (1f + y / fl.height()) * (0.6f + 0.4f * sin(TAU * (n * t + k * 0.21f)))
                c.drawRect(mx - w / 2f + fmin * 0.01f * osc(n, k * 0.13f), y, mx + w / 2f, y + max(1f, fmin * 0.004f), p) }
            for (k in 0 until 8) puff(c, p, fl.left + fl.width() * hash(k, 1, 121), wl - fl.height() * 0.03f * hash(k, 2, 121), fmin * 0.015f, 0xFFDFFF6A.toInt(), 0.5f + 0.5f * sin(TAU * (3 * t + hash(k, 3, 121))))
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF0B1230), col("sky2", "Sky low", 0xFF2C3A6A), col("water", "Water", 0xFF131E42)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.ICEBERGS, "Icebergs", O,
        "Icebergs float slowly past in an icy blue sea, bobbing, their underwater parts showing faintly.",
        listOf(n("count", "Icebergs", 1, 6, 3, TrackHint.PLAIN), speed("Drifts / loop", -2, 2, 1), seed()),
        draw { c, p ->
            val fl = frame; val wl = fl.top + fl.height() * 0.5f; val per = fl.width() * 1.6f; val m = i("count")
            sky(c, p, RectF(fl.left, fl.top, fl.right, wl), col("sky"), col("sky2"))
            fill(p, col("water")); c.drawRect(fl.left, wl, fl.right, fl.bottom, p)
            strip(fl.left, fl.right, per / m, shift(1, per), m) { x, id ->
                val s = fmin * (0.12f + 0.12f * hash(id, 1, 131)); val y = wl + osc(2, hash(id, 2, 131)) * fmin * 0.006f
                fill(p, 0x553C9AC8); c.drawPath(rockPath(x, y + s * 0.6f, s * 1.2f, 0.3f, id + 7, 6), p)
                fill(p, 0xFFF4FAFF.toInt()); c.drawPath(Path().apply { moveTo(x - s, y); lineTo(x - s * 0.5f, y - s * 0.7f); lineTo(x - s * 0.1f, y - s * 0.5f); lineTo(x + s * 0.3f, y - s * 1.1f); lineTo(x + s, y); close() }, p)
                fill(p, 0xFFCFE4F2.toInt()); c.drawPath(Path().apply { moveTo(x + s * 0.3f, y - s * 1.1f); lineTo(x + s, y); lineTo(x + s * 0.2f, y); close() }, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFFB7D3EA), col("sky2", "Sky low", 0xFFEFF6FB), col("water", "Sea", 0xFF2D6F9C)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SAVANNA, "Savanna", O,
        "Flat-topped acacia trees stand in golden grass under a huge setting sun, sliding slowly past.",
        listOf(hz(0.7f), sp1(), seed(), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val g = fl.top + fl.height() * (0.45f + 0.45f * p("horizon")); val per = fl.width() * 2f
            sky(c, p, fl, col("sky"), col("sky2"))
            puff(c, p, fl.centerX(), g - fl.height() * 0.12f, fmin * 0.35f, 0xFFFFD76A.toInt(), 0.6f); fill(p, 0xFFFFE08A.toInt()); c.drawCircle(fl.centerX(), g - fl.height() * 0.12f, fmin * 0.16f, p)
            fill(p, col("grass")); c.drawRect(fl.left, g, fl.right, fl.bottom, p)
            strip(fl.left, fl.right, per / 3f, shift(1, per), 3) { x, id ->
                val h = fl.height() * (0.25f + 0.1f * hash(id, 1, 141)); fill(p, 0xFF3A2A1E.toInt())
                c.drawRect(x - fmin * 0.008f, g - h, x + fmin * 0.008f, g, p); c.drawLine(x, g - h * 0.6f, x - h * 0.2f, g - h, stroke(p, 0xFF3A2A1E.toInt(), max(1f, fmin * 0.008f)))
                fill(p, 0xFF3A3A22.toInt()); c.drawOval(x - h * 0.45f, g - h * 1.1f, x + h * 0.35f, g - h * 0.9f, p)
            }
            stroke(p, 0xFFA88435.toInt(), max(1f, fmin * 0.004f))
            strip(fl.left, fl.right, fmin * 0.03f, shift(3, fmin * 0.03f * 12), 12) { x, id -> c.drawLine(x, fl.bottom, x + fmin * 0.01f * osc(2, id * 0.1f), fl.bottom - fmin * 0.06f * (0.6f + 0.4f * hash(id, 2, 141)), p) }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFFF2A65A), col("sky2", "Sky low", 0xFFFFE6A8), col("grass", "Grass", 0xFFC9A04A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.WIND_FARM, "Wind farm", O,
        "White wind turbines spin on green hills behind the element, smaller ones far back on the ridge.",
        listOf(n("count", "Turbines", 1, 8, 4, TrackHint.PLAIN), speed("Turns / loop", 1, 8, 2), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * 0.65f
            sky(c, p, fl, col("sky"), col("sky2"))
            fill(p, col("hill")); c.drawPath(ridgePath(fl.left, fl.right, hy, fl.height() * 0.05f, fl.width() * 1.5f, 0f, 150, fl.bottom, 0.4f), p)
            fill(p, col("hill2")); c.drawPath(ridgePath(fl.left, fl.right, hy + fl.height() * 0.15f, fl.height() * 0.04f, fl.width(), 0f, 151, fl.bottom, 0.4f), p)
            for (k in 0 until i("count")) {
                val d = hash(k, 1, 152); val x = fl.left + fl.width() * (k + 0.5f) / i("count"); val base = hy + fl.height() * 0.15f * d; val h = fl.height() * (0.15f + 0.2f * d)
                stroke(p, 0xFFF4F4F4.toInt(), max(1f, h * 0.025f)); c.drawLine(x, base, x, base - h, p)
                for (b in 0..2) { val a = TAU * (b / 3f + n * t + hash(k, 2, 152)); c.drawLine(x, base - h, x + cos(a) * h * 0.45f, base - h + sin(a) * h * 0.45f, p) }
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF8EC9F2), col("sky2", "Sky low", 0xFFE9F6FD), col("hill", "Far hill", 0xFF8CC46A), col("hill2", "Near hill", 0xFF6DAE4E)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.TRAIN_WINDOW, "Train window", O,
        "Countryside rushes past a train window: telegraph poles zip by, their wires dipping, fields and hills behind.",
        listOf(speed("Poles / loop", 1, 8, 3), lineW(), lineSoft()),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * 0.55f; val per = fl.width() * 2f
            sky(c, p, fl, col("sky"), col("sky2"))
            fill(p, col("hill")); c.drawPath(ridgePath(fl.left, fl.right, hy, fl.height() * 0.06f, per, shift(1, per), 160, fl.bottom, 0.4f), p)
            fill(p, col("hill2")); c.drawPath(ridgePath(fl.left, fl.right, hy + fl.height() * 0.15f, fl.height() * 0.04f, per, shift(3, per), 161, fl.bottom, 0.4f), p)
            val gap = fl.width() * 0.9f; val off = fr(sp * t) * gap
            stroke(p, 0xFF3A3028.toInt(), max(2f, fmin * 0.02f))
            strip(fl.left, fl.right, gap, off, 1) { x, _ -> c.drawLine(x, fl.top + fl.height() * 0.15f, x, fl.bottom, p) }
            stroke(p, 0xFF2A2A2A.toInt(), max(1f, fmin * 0.003f))
            strip(fl.left, fl.right, gap, off, 1) { x, _ -> for (w in 0..1) { val y = fl.top + fl.height() * (0.18f + w * 0.04f); c.drawPath(Path().apply { moveTo(x, y); quadTo(x + gap / 2f, y + fl.height() * 0.08f, x + gap, y) }, p) } }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF8CC4EC), col("sky2", "Sky low", 0xFFE6F3FB), col("hill", "Far fields", 0xFF9CC57A), col("hill2", "Near fields", 0xFF7FB25A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CLOUD_SEA, "Above the clouds", O,
        "High above a sea of soft clouds in the golden sun, the cloud tops rolling past in layers below.",
        listOf(hz(0.55f), sp1(), seed()),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.35f + 0.4f * p("horizon")); val per = fl.width() * 1.5f
            sky(c, p, fl, col("sky"), col("sky2"))
            puff(c, p, fl.left + fl.width() * 0.25f, hy - fl.height() * 0.1f, fmin * 0.3f, 0xFFFFF1C8.toInt(), 0.7f)
            for (l in 0..2) {
                val off = shift(l + 1, per); val base = hy + fl.height() * 0.12f * l; val m = 6
                val cc = mix(0xFFFFE6D0.toInt(), -1, l * 0.4f)
                fill(p, cc); c.drawRect(fl.left, base, fl.right, fl.bottom, p)
                strip(fl.left, fl.right, per / m, off, m) { x, id -> cloud(c, fill(p, cc), x, base, per / m * (1.2f + 0.5f * hash(id, l, 171))) }
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF4A7FCF), col("sky2", "Sky low", 0xFFFFD9A8)), blend = ModBlend.BEHIND, clip = false,
    )
}

private val FLOWER_COLORS = intArrayOf(0xFFFF6FA8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD84A.toInt(), 0xFFB07CFF.toInt(), 0xFFFF7A4A.toInt())
private val AUTUMN = intArrayOf(0xFFE8792E.toInt(), 0xFFD9452B.toInt(), 0xFFF2B33D.toInt(), 0xFFB5652A.toInt())
