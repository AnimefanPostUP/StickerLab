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
import kotlin.math.min
import kotlin.math.sin

/*
 * The seventeenth set, part five (46): smoke & fire particle systems (plumes, campfires, sparks,
 * embers, walls of flame, explosions) and debris & passing objects (rocks, paper, leaves, cars,
 * planes, ships, balloons, gears, coins). Each particle is born, lives and dies on a phase of its
 * own that repeats a whole number of times per loop. Helpers: GenFx17Core.kt.
 */

fun GenReg.seventeenthFxE() {
    val O = EffectGroup.OVERLAY
    val F = EffectGroup.LIGHT
    fun cnt(label: String, lo: Int, hi: Int, def: Int) = n("count", label, lo, hi, def, TrackHint.PLAIN)
    fun smoke() = col("smoke", "Smoke", 0xFF7D828C)

    // ---- smoke & fire -------------------------------------------------------------------------------
    fx(
        EffectType.SMOKE_PLUME, "Smoke plume", F,
        "A thick column of smoke billows up from behind the element, puffs swelling and drifting with the wind.",
        listOf(cnt("Puffs", 4, 40, 16), size("Puff size", 0.5f), f("wind", "Wind", -1f, 1f, 0.3f, TrackHint.ANGLE), speed("Rises / loop", 1, 4, 1), f("height", "Height", 0f, 1f, 0.8f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nk = i("count"); val src = anchorAt(0.5f, 0.3f); val sc = col("smoke"); val r0 = rad * (0.2f + p("size") * 0.4f)
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val wob = sin(TAU * (q * 1.5f + hash(k, 1))) * rad * 0.2f * q
                val x = src.x + p("wind") * rad * 2.5f * q * q + wob; val y = src.y - q * fmin * p("height")
                puff(c, p, x, y, r0 * (0.4f + 2.2f * q), tone(sc, 0.8f + 0.4f * hash(k, 2)), 0.55f * sm(0f, 0.15f, q) * (1f - q))
            }
            true
        },
        colors = listOf(smoke()), blend = ModBlend.BEHIND, clip = false, anchor = "Smoke source",
    )
    fx(
        EffectType.CAMPFIRE, "Campfire", F,
        "A crackling campfire burns at the element's feet: crossed logs, dancing flames, sparks flying up and a warm glow.",
        listOf(size("Fire size", 0.5f), f("glow", "Glow", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Flickers / loop", 1, 12, 6), lineW(), lineSoft()),
        draw { c, p ->
            val fx0 = bounds.centerX(); val fy = bounds.bottom; val s = rad * (0.4f + p("size") * 0.8f)
            puff(c, p, fx0, fy - s * 0.3f, s * 2.5f, col("glowc"), 0.35f * p("glow") * (0.85f + 0.15f * osc(n)))
            stroke(p, 0xFF5A3A22.toInt(), s * 0.14f); c.drawLine(fx0 - s * 0.6f, fy, fx0 + s * 0.5f, fy - s * 0.18f, p); c.drawLine(fx0 + s * 0.6f, fy, fx0 - s * 0.5f, fy - s * 0.18f, p)
            for (k in 0 until 5) flame(c, p, fx0 + (k - 2) * s * 0.18f, fy - s * 0.1f, s * 0.45f, s * (0.7f + 0.5f * hash(k, 1)) * (0.85f + 0.15f * osc(n, k * 0.2f)), n * t + hash(k, 2), col("outer"), col("inner"), a = 0.9f)
            fill(p, 0xFFFFD86A.toInt())
            for (k in 0 until 12) { val q = fr(n * t + hash(k, 3)); c.drawCircle(fx0 + (hash(k, 4) - 0.5f) * s + sin(TAU * (q + hash(k, 5))) * s * 0.2f, fy - s * 0.4f - q * s * 2.5f, max(1f, s * 0.03f * (1f - q)), p) }
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A), col("glowc", "Glow", 0xFFFF8A2A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.CHIMNEY_SMOKE, "Chimney puffs", F,
        "Round little smoke puffs pop out of the top of the element one after another and float away, like a steam train.",
        listOf(cnt("Puffs", 2, 20, 6), size("Puff size", 0.4f), f("wind", "Drift", -1f, 1f, 0.5f, TrackHint.ANGLE), speed("Puffs / loop", 1, 8, 2), f("rise", "Rise", 0f, 1f, 0.5f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nk = i("count"); val src = anchorAt(0.5f, 0f); val r0 = rad * (0.08f + p("size") * 0.3f)
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val x = src.x + p("wind") * rad * 1.5f * q; val y = src.y - q * rad * 3f * p("rise")
                fill(p, withA(col("smoke"), ink(0.9f * (1f - q)))); c.drawCircle(x, y, r0 * (0.5f + 1.5f * sm(0f, 0.3f, q)), p)
            }
            true
        },
        colors = listOf(col("smoke", "Smoke", 0xFFE8EAEE)), blend = ModBlend.OVER, clip = false, anchor = "Chimney",
    )
    fx(
        EffectType.SMOKE_SCREEN, "Smoke screen", F,
        "A heavy bank of smoke rolls across the bottom of the frame, swirling around the element's feet.",
        listOf(cnt("Puffs", 6, 50, 24), f("height", "Height", 0f, 1f, 0.4f, TrackHint.HEIGHT), speed("Rolls / loop", -3, 3, 1), seed(), ch("place", "Rolls along", 0, "The bottom", "The top")),
        draw { c, p ->
            val fl = frame; val per = fl.width() * 1.4f; val m = i("count"); val sc = col("smoke")
            strip(fl.left, fl.right, per / m, shift(1, per), m) { x, id ->
                val up = fl.height() * p("height") * 0.5f * hash(id, 1); val y = if (i("place") == 0) fl.bottom - up else fl.top + up; val r = fmin * (0.1f + 0.15f * hash(id, 2))
                puff(c, p, x, y + sin(TAU * (t + hash(id, 3))) * r * 0.1f, r, tone(sc, 0.85f + 0.3f * hash(id, 4)), 0.6f)
            }
            true
        },
        colors = listOf(smoke()), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.EXHAUST_PUFFS, "Exhaust", F,
        "Puffs of exhaust shoot out from behind the element and trail away, like it is speeding off.",
        listOf(cnt("Puffs", 3, 30, 12), ch("dir", "Blowing", 0, "Left", "Right"), size("Puff size", 0.4f), speed("Bursts / loop", 1, 8, 4), f("rise", "Rise", -1f, 1f, 0.3f, TrackHint.ANGLE)),
        draw { c, p ->
            val nk = i("count"); val sg = if (i("dir") == 0) -1f else 1f; val sx = if (sg < 0) bounds.left else bounds.right; val sy = bounds.bottom - bounds.height() * 0.2f
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val x = sx + sg * q * rad * 2.5f; val y = sy - q * rad * p("rise") + (hash(k, 1) - 0.5f) * rad * 0.3f * q
                puff(c, p, x, y, rad * (0.1f + p("size") * 0.3f) * (0.4f + 1.6f * q), col("smoke"), 0.7f * (1f - q))
            }
            true
        },
        colors = listOf(col("smoke", "Exhaust", 0xFF8E939C)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FIRE_WALL, "Wall of fire", F,
        "A roaring wall of flames burns along the bottom of the frame behind the element, licking upward.",
        listOf(cnt("Flames", 4, 40, 16), f("height", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Flickers / loop", 1, 12, 4)),
        draw { c, p ->
            val fl = frame; val nk = i("count"); val h = fl.height() * (0.15f + p("height") * 0.5f); val w = fl.width() / nk * 1.8f
            val haze = if (col("outer") == 0xFFFF5A1F.toInt()) 0xFFFF5A1A.toInt() else col("outer")
            linGrad(p, 0f, fl.bottom - h, 0f, fl.bottom, intArrayOf(haze and 0xFFFFFF, (haze and 0xFFFFFF) or (0x88 shl 24))); c.drawRect(fl.left, fl.bottom - h, fl.right, fl.bottom, p); p.shader = null
            for (k in 0 until nk) flame(c, p, fl.left + fl.width() * (k + 0.5f) / nk, fl.bottom + 2f, w, h * (0.6f + 0.4f * hash(k, 1)) * (0.8f + 0.2f * osc(n, hash(k, 2))), n * t + hash(k, 3), col("outer"), col("inner"), a = 0.9f)
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FIREBALL_ORBIT, "Fireball orbit", F,
        "Blazing fireballs whirl around the element trailing flame, passing behind it and in front.",
        listOf(cnt("Fireballs", 1, 8, 3), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Orbits / loop", -4, 4, 1)),
        draw { c, p ->
            val nk = i("count"); val rr = rad * (1.1f + p("dist") * 1.2f)
            fun ball(k: Int, front: Boolean) {
                val a0 = TAU * (sp * t + k.toFloat() / nk); val z = sin(a0); if ((z >= 0f) != front) return
                for (j in 8 downTo 0) {
                    val a = a0 - j * 0.07f * (if (sp < 0) -1 else 1); val x = cx + cos(a) * rr; val y = cy + sin(a) * rr * 0.35f
                    puff(c, p, x, y, rad * 0.16f * (1f - j / 10f), if (j < 2) col("inner") else col("outer"), 0.8f * (1f - j / 9f))
                }
            }
            for (k in 0 until nk) ball(k, false)
            lay(c, p)
            for (k in 0 until nk) ball(k, true)
            true
        },
        colors = listOf(col("inner", "Core", 0xFFFFE27A), col("outer", "Flame", 0xFFFF5A1F)), clip = false,
    )
    fx(
        EffectType.GROUND_FIRES, "Burning ground", F,
        "Little fires flare up and die down all over the ground around the element, leaving wisps of smoke.",
        listOf(cnt("Fires", 2, 30, 10), size("Fire size", 0.35f), speed("Flares / loop", 1, 6, 2), seed()),
        draw { c, p ->
            val fl = frame; val top = bounds.bottom - bounds.height() * 0.1f
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val e = sin(PIF * q); val x = fl.left + fl.width() * hash(k, 2); val y = top + (fl.bottom - top) * hash(k, 3)
                val s = fmin * (0.05f + p("size") * 0.12f) * (0.6f + 0.4f * (y - top) / max(1f, fl.bottom - top))
                puff(c, p, x, y - s * 1.5f - q * s * 2f, s * (0.5f + q), 0xFF555A62.toInt(), 0.3f * q)
                flame(c, p, x, y, s * 0.8f, s * 1.6f * e, 4 * t + hash(k, 4), col("outer"), col("inner"), a = e)
            }
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.WELD_SPARKS, "Welding sparks", F,
        "Bright sparks spray from a point on the element and arc down to the ground, bouncing as they fade.",
        listOf(cnt("Sparks", 10, 150, 60), f("spread", "Spread", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Sprays / loop", 1, 8, 4), seed(), lineW(), lineSoft(), f("gravity", "Gravity", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        draw { c, p ->
            val src = anchorAt(0.7f, 0.5f); val floor0 = frame.bottom - frame.height() * 0.05f; val sc = col("spark")
            puff(c, p, src.x, src.y, rad * 0.25f, sc, 0.6f + 0.3f * osc(n * 3))
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val a = -PIF / 2f + (hash(k, 2) - 0.5f) * PIF * (0.4f + p("spread") * 1.4f)
                val v = rad * (1f + 2f * hash(k, 3)); var x = src.x + cos(a) * v * q; var y = src.y + sin(a) * v * q + rad * 8f * p("gravity") * q * q
                if (y > floor0) y = floor0 - (y - floor0) * 0.3f
                val l = rad * 0.06f; stroke(p, withA(mix(-1, sc, q), ink(1f - q)), max(1f, rad * 0.012f))
                c.drawLine(x, y, x - cos(a) * l, y - (sin(a) + 4f * p("gravity") * q) * l, p)
            }
            true
        },
        colors = listOf(col("spark", "Sparks", 0xFFFFC43A)), blend = ModBlend.OVER, clip = false, anchor = "Spark point",
    )
    fx(
        EffectType.EMBER_STORM, "Ember storm", F,
        "Glowing embers swirl up and around the whole frame on hot gusts, flickering as they cool.",
        listOf(cnt("Embers", 10, 200, 70), speed("Swirls / loop", 1, 4, 1), seed(), ch("dir", "Drifting", 0, "Up", "Down")),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val x = fl.left + fl.width() * fr(hash(k, 2) + 0.15f * sin(TAU * (q + hash(k, 3)))); val y = if (i("dir") == 0) fl.bottom - q * fl.height() * 1.1f else fl.top + q * fl.height() * 1.1f
                val fl0 = 0.6f + 0.4f * sin(TAU * (8 * t + hash(k, 4)))
                puff(c, p, x, y, fmin * 0.012f * (1.5f - q), if (hash(k, 5) > 0.5f) col("a") else col("b"), fl0 * (1f - q), 0.2f)
            }
            true
        },
        colors = listOf(col("a", "Ember 1", 0xFFFFB03A), col("b", "Ember 2", 0xFFFF5A1A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.STEAM_VENTS, "Steam vents", F,
        "Jets of hot steam burst from vents in the ground now and then, hissing up past the element.",
        listOf(cnt("Vents", 1, 6, 3), f("height", "Jet height", 0f, 1f, 0.6f, TrackHint.HEIGHT), speed("Bursts / loop", 1, 6, 2)),
        draw { c, p ->
            val fl = frame; val nk = i("count")
            for (v in 0 until nk) {
                val x = fl.left + fl.width() * (v + 0.5f) / nk; val burst = sm(0.5f, 0.7f, fr(n * t + v * 0.37f)) * (1f - sm(0.85f, 1f, fr(n * t + v * 0.37f)))
                fill(p, 0xFF3A3A40.toInt()); c.drawRect(x - fmin * 0.04f, fl.bottom - fmin * 0.02f, x + fmin * 0.04f, fl.bottom, p)
                for (k in 0 until 10) { val q = fr(4 * t + k / 10f); val h = fl.height() * (0.2f + p("height") * 0.7f) * burst
                    puff(c, p, x + sin(TAU * (q + k * 0.3f)) * fmin * 0.03f * q, fl.bottom - q * h, fmin * (0.03f + 0.1f * q), col("steam"), 0.6f * (1f - q) * burst) }
            }
            true
        },
        colors = listOf(col("steam", "Steam", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.TORCHES, "Wall torches", F,
        "A burning torch on each side of the element flickers and throws a warm, wavering light.",
        listOf(f("gap", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), f("glow", "Glow", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Flickers / loop", 1, 12, 6), f("y", "Height", 0f, 1f, 0.3f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val d = rad * (1f + p("gap") * 1.2f); val ty = bounds.top + bounds.height() * p("y")
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * d; val s = rad * 0.35f
                puff(c, p, x, ty - s * 0.4f, s * 3f, 0xFFFF9A3A.toInt(), 0.35f * p("glow") * (0.8f + 0.2f * osc(n, side * 0.3f)))
                fill(p, 0xFF5A3A22.toInt()); c.drawPath(Path().apply { moveTo(x - s * 0.18f, ty); lineTo(x + s * 0.18f, ty); lineTo(x + s * 0.08f, ty + s * 1.4f); lineTo(x - s * 0.08f, ty + s * 1.4f); close() }, p)
                flame(c, p, x, ty, s * 0.6f, s * (1f + 0.2f * osc(n, side * 0.17f)), n * t + side * 0.3f, col("outer"), col("inner"))
            }
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.INFERNO, "Inferno", F,
        "The whole background is ablaze: rows of flames rise from the bottom into a dark red, smoky sky.",
        listOf(f("height", "Flame height", 0f, 1f, 0.6f, TrackHint.HEIGHT), speed("Flickers / loop", 1, 12, 4)),
        draw { c, p ->
            val fl = frame; sky(c, p, fl, col("sky"), col("sky2"))
            for (row in 0..2) {
                val nk = 10 - row * 2; val h = fl.height() * (0.3f + p("height") * 0.6f) * (1f - row * 0.25f)
                for (k in 0 until nk) flame(c, p, fl.left + fl.width() * (k + 0.5f) / nk, fl.bottom + 2f, fl.width() / nk * 1.6f, h * (0.7f + 0.3f * hash(k, row, 7)) * (0.85f + 0.15f * osc(n, hash(k, row, 8))), n * t + hash(k, row, 9),
                    outer = if (row == 0) col("back") else col("outer"), inner = if (row == 0) col("outer") else col("inner"))
            }
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A), col("back", "Far flames", 0xFF9A1A0A), col("sky", "Sky top", 0xFF1A0505), col("sky2", "Sky low", 0xFFB52A0A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FIRE_TORNADO, "Fire tornado", F,
        "A spinning column of fire twists up behind the element, flames whirling around it as it sways.",
        listOf(f("width", "Width", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Spins / loop", 1, 8, 3)),
        draw { c, p ->
            val fl = frame; val w = rad * (0.5f + p("width")); val bx = cx
            for (k in 0 until 40) {
                val f = k / 40f; val y = fl.bottom - f * fl.height(); val r = w * (0.3f + f * 0.9f); val sway = sin(TAU * (t + f * 0.5f)) * rad * 0.3f * f
                val a = TAU * (n * t + f * 2f + hash(k, 1)); val x = bx + sway + cos(a) * r
                puff(c, p, x, y, w * (0.25f + 0.2f * f), if (sin(a) > 0f) col("inner") else col("outer"), 0.5f * (1f - f * 0.5f))
            }
            true
        },
        colors = listOf(col("inner", "Core", 0xFFFFC04A), col("outer", "Flame", 0xFFFF4A1A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SMOKE_WAKE, "Smoke trail", F,
        "A trail of smoke puffs is left behind wherever the element moves, swelling and fading where it has been.",
        listOf(cnt("Puffs", 4, 40, 16), size("Puff size", 0.4f), f("length", "Trail length", 0f, 1f, 0.4f, TrackHint.WIDTH), f("spread", "Spread", 0f, 2f, 0.3f, TrackHint.WIDTH), f("rise", "Rises", -1.5f, 1.5f, 0.4f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nk = i("count"); val len = 0.05f + p("length") * 0.5f; val pt = FloatArray(2)
            for (j in nk downTo 1) {
                val f = j.toFloat() / nk; val mm = ctx.moveTo?.invoke(fr(t - f * len))
                pt[0] = bounds.centerX(); pt[1] = bounds.centerY(); mm?.mapPoints(pt)
                val r = rad * (0.15f + p("size") * 0.4f) * (0.5f + f * 1.5f)
                puff(c, p, pt[0] + (hash(j, 1) - 0.5f) * rad * p("spread") * f, pt[1] - f * rad * p("rise"), r, if (A(col("color2")) > 0) mix(col("smoke"), col("color2"), f) else col("smoke"), 0.5f * (1f - f))
            }
            true
        },
        colors = listOf(col("smoke", "Smoke", 0xFFC9CDD4), col("color2", "Fades to (see-through = off)", 0x00FF9A5A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FOG_BANK, "Rolling fog", F,
        "Low fog rolls across the ground in soft layers, drifting in front of and behind the element's feet.",
        listOf(f("height", "Height", 0f, 1f, 0.35f, TrackHint.HEIGHT), f("amount", "Thickness", 0f, 1f, 0.6f, TrackHint.OPACITY), speed("Drifts / loop", -3, 3, 1), f("size", "Puff size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), n("layers", "Layers", 1, 6, 3, TrackHint.PLAIN)),
        draw { c, p ->
            val fl = frame; val per = fl.width() * 1.5f; val fc = col("fog")
            val nl = i("layers"); val up = col("color2")
            for (l in 0 until nl) strip(fl.left, fl.right, per / 6f, shift(l + 1, per), 6) { x, id ->
                val y = fl.bottom - fl.height() * p("height") * (0.2f + 0.3f * l) * (0.7f + 0.3f * hash(id, l, 11)); puff(c, p, x, y, fmin * (0.18f + 0.1f * hash(id, l, 12)) * p("size"), if (A(up) > 0 && l > 0) mix(fc, up, l / (nl - 1f)) else fc, 0.4f * amt)
            }
            true
        },
        colors = listOf(col("fog", "Fog", 0xFFE6EBF0), col("color2", "Upper layers (see-through = same)", 0x00B7A6E0)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FLAME_CIRCLE, "Ring of flames", F,
        "A ring of flames burns on the ground around the element, the back half behind it and the front half in front.",
        listOf(cnt("Flames", 6, 40, 18), f("dist", "Ring size", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Flame size", 0.4f), speed("Flickers / loop", 1, 12, 4)),
        draw { c, p ->
            val nk = i("count"); val rx = rad * (1f + p("dist") * 1.2f); val ry = rx * 0.25f; val s = rad * (0.2f + p("size") * 0.5f)
            fun ring(front: Boolean) { for (k in 0 until nk) { val a = TAU * k / nk; val z = sin(a); if ((z >= 0f) != front) continue
                flame(c, p, cx + cos(a) * rx, bounds.bottom + z * ry, s * (0.8f + 0.2f * z), s * 1.8f * (0.8f + 0.2f * osc(n, hash(k, 1))), n * t + hash(k, 2), col("outer"), col("inner"), a = 0.85f + 0.15f * z) } }
            ring(false); lay(c, p); ring(true); true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A)), clip = false,
    )
    fx(
        EffectType.CANDLES, "Candles", F,
        "A row of candles stands in front of the element, their little flames flickering in a soft glow.",
        listOf(cnt("Candles", 1, 12, 5), size("Candle size", 0.4f), speed("Flickers / loop", 1, 12, 6)),
        draw { c, p ->
            val fl = frame; val nk = i("count"); val s = fmin * (0.04f + p("size") * 0.08f); val y = fl.bottom - fl.height() * 0.04f
            for (k in 0 until nk) {
                val x = fl.left + fl.width() * (k + 0.5f) / nk; val h = s * (2f + 1.5f * hash(k, 1))
                fill(p, col("wax")); c.drawRect(x - s * 0.4f, y - h, x + s * 0.4f, y, p)
                puff(c, p, x, y - h - s * 0.6f, s * 2f, 0xFFFFC46A.toInt(), 0.4f)
                flame(c, p, x, y - h, s * 0.45f, s * (1.2f + 0.2f * osc(n, hash(k, 2))), n * t + hash(k, 3), col("outer"), col("inner"))
            }
            true
        },
        colors = listOf(col("outer", "Flame", 0xFFFF5A1F), col("inner", "Flame core", 0xFFFFE27A), col("wax", "Wax", 0xFFF6EEDC)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.EXPLOSION, "Explosion", F,
        "A big explosion goes off behind the element: a flash, a fireball swelling into a smoke cloud, a shockwave ring and flying sparks.",
        listOf(size("Size", 0.6f), speed("Blasts / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            val q = fr(n * t); val r = fmin * (0.2f + p("size") * 0.4f); val x = cx; val y = cy
            if (q < 0.08f) { fill(p, withA(-1, ink(1f - q / 0.08f))); c.drawRect(frame, p) }
            stroke(p, withA(-1, ink(0.6f * (1f - q))), max(1f, r * 0.04f)); c.drawCircle(x, y, r * 2.5f * sm(0f, 0.5f, q), p)
            for (k in 0 until 12) { val a = TAU * k / 12f + hash(k, 1); val d = r * (0.3f + 1.2f * sm(0f, 0.6f, q)) * (0.7f + 0.3f * hash(k, 2))
                puff(c, p, x + cos(a) * d * 0.6f, y + sin(a) * d * 0.5f - q * r * 0.6f, r * (0.3f + 0.4f * q), if (q < 0.3f) col("fire") else col("smoke"), 0.75f * (1f - sm(0.6f, 1f, q))) }
            puff(c, p, x, y, r * (0.3f + 0.6f * q), col("core"), 0.9f * (1f - sm(0f, 0.4f, q)))
            fill(p, 0xFFFFD86A.toInt()); for (k in 0 until 20) { val a = TAU * hash(k, 3); val d = r * 3f * q * (0.5f + 0.5f * hash(k, 4)); c.drawCircle(x + cos(a) * d, y + sin(a) * d + r * q * q, max(1f, r * 0.02f * (1f - q)), p) }
            true
        },
        colors = listOf(col("fire", "Fire", 0xFFFF8A2A), col("smoke", "Smoke", 0xFF4A4448), col("core", "Core", 0xFFFFE27A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.COLOR_SMOKE, "Color smoke", F,
        "Bright smoke bombs puff clouds of pink, blue and yellow smoke that billow up around the element.",
        listOf(cnt("Puffs", 6, 50, 24), size("Puff size", 0.5f), speed("Billows / loop", 1, 4, 1), seed(), ch("from", "From", 0, "Both sides", "The left", "The right", "The middle"), f("spread", "Spread", 0f, 3f, 0.8f, TrackHint.WIDTH), f("height", "Height", 0.5f, 4f, 2.2f, TrackHint.HEIGHT)),
        draw { c, p ->
            val nk = i("count"); val cc = intArrayOf(col("a"), col("b"), col("c"))
            for (k in 0 until nk) {
                val q = fr(n * t + k.toFloat() / nk); val side = when (i("from")) { 1 -> -1f; 2 -> 1f; else -> if (k % 2 == 0) -1f else 1f }; val out = if (i("from") == 3) 0f else 0.6f
                val x = cx + side * rad * (out + p("spread") * q) + (hash(k, 1) - 0.5f) * rad * 0.5f; val y = bounds.bottom - q * rad * p("height")
                puff(c, p, x, y, rad * (0.15f + p("size") * 0.4f) * (0.5f + 1.5f * q), cc[k % 3], 0.85f * sm(0f, 0.1f, q) * (1f - q))
            }
            true
        },
        colors = listOf(col("a", "Color 1", 0xFFFF5FA8), col("b", "Color 2", 0xFF4FB8FF), col("c", "Color 3", 0xFFFFE14A)), blend = ModBlend.BEHIND, clip = false,
    )

    // ---- debris & objects ---------------------------------------------------------------------------
    fx(
        EffectType.FLYING_DEBRIS, "Flying debris", O,
        "Rocks, planks and chunks hurtle past the element on a strong wind, spinning at every depth.",
        listOf(cnt("Pieces", 4, 60, 20), ch("dir", "Blowing", 0, "Right", "Left"), speed("Passes / loop", 1, 6, 2), seed(), size("Piece size", 0.5f)),
        draw { c, p ->
            val fl = frame; val sg = if (i("dir") == 0) 1f else -1f
            for (k in (0 until i("count")).sortedBy { hash(it, 1) }) {
                val layer = 1 + (hash(k, 1) * 3).toInt(); val q = fr(layer * n * t + hash(k, 2))
                val x = if (sg > 0) lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, q) else lerp(fl.right + fmin * 0.2f, fl.left - fmin * 0.2f, q)
                val y = fl.top + fl.height() * hash(k, 3) + sin(TAU * q) * fmin * 0.05f; val s = fmin * 0.012f * layer * layer * (0.5f + hash(k, 4)) * (0.5f + p("size"))
                val rot = TAU * (layer * n * t + hash(k, 5)) * (if (k % 2 == 0) 1 else -1)
                if (k % 3 == 0) { c.save(); c.rotate(Math.toDegrees(rot.toDouble()).toFloat(), x, y); fill(p, tone(0xFF8A6A4A.toInt(), 0.6f + 0.15f * layer)); c.drawRect(x - s * 1.6f, y - s * 0.3f, x + s * 1.6f, y + s * 0.3f, p); c.restore() }
                else { fill(p, tone(col("rock"), 0.6f + 0.15f * layer)); c.drawPath(rockPath(x, y, s, rot, k + 3), p) }
            }
            true
        },
        colors = listOf(col("rock", "Rock", 0xFF8C8478)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.RUBBLE_FALL, "Falling rubble", O,
        "Chunks of rock tumble down from above, bounce once on the ground and break, kicking up dust.",
        listOf(cnt("Rocks", 2, 30, 10), size("Rock size", 0.4f), speed("Falls / loop", 1, 4, 1), seed(), f("ground", "Ground height", 0f, 0.6f, 0.05f, TrackHint.HEIGHT), f("wind", "Falls sideways", -1f, 1f, 0f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val g = fl.bottom - fl.height() * p("ground")
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val x = fl.left + fl.width() * hash(k, 2) + p("wind") * fl.width() * 0.5f * (min(q / 0.6f, 1f) - 0.5f); val s = fmin * (0.02f + p("size") * 0.05f) * (0.6f + 0.8f * hash(k, 3))
                val fall = sm(0f, 0.6f, q)
                if (q < 0.6f) { fill(p, col("rock")); c.drawPath(rockPath(x, lerp(fl.top - s * 2f, g - s, fall * fall), s, TAU * q * 2f, k), p) }
                else { val e = (q - 0.6f) / 0.4f
                    puff(c, p, x, g - s, s * (1f + 2f * e), col("dust"), 0.5f * (1f - e))
                    fill(p, withA(col("rock"), ink(1f - e))); for (j in 0..3) { val a = -PIF * (0.1f + 0.8f * j / 3f); c.drawPath(rockPath(x + cos(a) * s * 3f * e, g - s * 0.5f + sin(a) * s * 2f * e * (1f - e) * 4f, s * 0.45f, e * 5f, k * 7 + j, 5), p) } }
            }
            true
        },
        colors = listOf(col("rock", "Rock", 0xFF7E7468), col("dust", "Dust", 0xFFC8B89A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.GLASS_BURST, "Glass burst", O,
        "Glass shards burst outward from behind the element, glinting and spinning as they fly and fall.",
        listOf(cnt("Shards", 6, 60, 24), speed("Bursts / loop", 1, 4, 1), seed(), size("Shard size", 0.5f)),
        draw { c, p ->
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1) * 0.15f); val a = TAU * hash(k, 2); val d = fmin * 0.6f * sm(0f, 1f, q) * (0.4f + 0.6f * hash(k, 3))
                val x = cx + cos(a) * d; val y = cy + sin(a) * d + fmin * 0.4f * q * q; val s = fmin * (0.015f + 0.03f * hash(k, 4)) * (0.5f + p("size"))
                c.save(); c.rotate(720f * q * (if (k % 2 == 0) 1 else -1), x, y)
                val glint = 0.5f + 0.5f * sin(TAU * (6 * q + hash(k, 5)))
                fill(p, withA(mix(col("glass"), -1, glint), ink(0.85f * (1f - sm(0.8f, 1f, q)))))
                c.drawPath(Path().apply { moveTo(x - s, y - s * 0.2f); lineTo(x + s * 0.2f, y - s * 0.6f); lineTo(x + s, y + s * 0.1f); lineTo(x - s * 0.2f, y + s * 0.4f); close() }, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("glass", "Glass", 0xFFBFE8FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PAPER_STORM, "Paper storm", O,
        "Sheets of paper flutter and flip past on a gusty wind, like an office in a hurricane.",
        listOf(cnt("Sheets", 3, 40, 14), speed("Passes / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("dir", "Blowing", 0, "Right", "Left")),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val layer = 1 + (hash(k, 1) * 2).toInt(); val q = fr(layer * n * t + hash(k, 2)); val x = if (i("dir") == 0) lerp(fl.left - fmin * 0.2f, fl.right + fmin * 0.2f, q) else lerp(fl.right + fmin * 0.2f, fl.left - fmin * 0.2f, q)
                val y = fl.top + fl.height() * hash(k, 3) + sin(TAU * (2 * q + hash(k, 4))) * fmin * 0.08f; val s = fmin * 0.04f * layer
                val flip = cos(TAU * (layer * 3 * n * t + hash(k, 5)))
                c.save(); c.rotate(40f * sin(TAU * (q + hash(k, 6))), x, y); c.scale(max(0.08f, abs(flip)), 1f, x, y)
                fill(p, if (flip > 0f) col("paper") else 0xFFDCDCD6.toInt()); c.drawRect(x - s * 0.7f, y - s, x + s * 0.7f, y + s, p)
                stroke(p, 0x55607090, max(1f, s * 0.04f)); for (j in 0..3) c.drawLine(x - s * 0.5f, y - s * 0.6f + j * s * 0.35f, x + s * 0.5f, y - s * 0.6f + j * s * 0.35f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("paper", "Paper", 0xFFF8F8F4)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LEAF_STORM, "Leaf whirl", O,
        "Leaves whirl around the element in a gusty spiral, tumbling as they circle.",
        listOf(cnt("Leaves", 4, 60, 24), f("dist", "Whirl size", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Whirls / loop", -4, 4, 1), seed(), size("Leaf size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val cc = intArrayOf(col("a"), col("b"), col("c"))
            fun leaf(k: Int, front: Boolean) {
                val a = TAU * (sp * t + hash(k, 1)); val z = sin(a); if ((z >= 0f) != front) return
                val rr = rad * (0.9f + p("dist") * 1.5f) * (0.7f + 0.4f * hash(k, 2)); val x = cx + cos(a) * rr; val y = cy + z * rr * 0.3f + (hash(k, 3) - 0.5f) * rad * 2f
                val s = rad * 0.1f * (1f + 0.3f * z) * (0.5f + p("size")); c.save(); c.rotate(360f * (2 * t + hash(k, 4)), x, y)
                fill(p, cc[k % 3]); c.drawPath(Path().apply { moveTo(x - s, y); quadTo(x, y - s * 0.6f, x + s, y); quadTo(x, y + s * 0.6f, x - s, y) }, p); c.restore()
            }
            for (k in 0 until nk) leaf(k, false); lay(c, p); for (k in 0 until nk) leaf(k, true); true
        },
        colors = listOf(col("a", "Leaf 1", 0xFFE8792E), col("b", "Leaf 2", 0xFF7DB346), col("c", "Leaf 3", 0xFFF2B33D)), clip = false,
    )
    fx(
        EffectType.FLOATING_CRATES, "Floating crates", O,
        "Wooden crates and barrels float and turn slowly around the element, bobbing as if underwater or in space.",
        listOf(cnt("Objects", 2, 20, 8), size("Size", 0.4f), speed("Bobs / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("kind", "Objects", 0, "Crates and barrels", "Crates", "Barrels"), n("spin", "Turns / loop", -3, 3, 0)),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * hash(k, 1); val y = fl.top + fl.height() * hash(k, 2) + osc(n, hash(k, 3)) * fmin * 0.03f; val s = fmin * (0.04f + p("size") * 0.08f) * (0.6f + 0.6f * hash(k, 4))
                c.save(); c.rotate(360f * (hash(k, 5) + 0.05f * osc(n, hash(k, 6)) + i("spin") * t), x, y)
                if (when (i("kind")) { 0 -> k % 2 == 0; 1 -> true; else -> false }) { fill(p, col("crate")); c.drawRect(x - s, y - s, x + s, y + s, p); stroke(p, 0xFF7A5428.toInt(), max(1f, s * 0.12f)); c.drawRect(x - s, y - s, x + s, y + s, p); c.drawLine(x - s, y - s, x + s, y + s, p) }
                else { fill(p, col("barrel")); c.drawRoundRect(x - s * 0.7f, y - s, x + s * 0.7f, y + s, s * 0.4f, s * 0.4f, p); stroke(p, 0xFF4A4A50.toInt(), max(1f, s * 0.1f)); c.drawLine(x - s * 0.7f, y - s * 0.5f, x + s * 0.7f, y - s * 0.5f, p); c.drawLine(x - s * 0.7f, y + s * 0.5f, x + s * 0.7f, y + s * 0.5f, p) }
                c.restore()
            }
            true
        },
        colors = listOf(col("crate", "Crates", 0xFFB5874A), col("barrel", "Barrels", 0xFF9A5A2E)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FLYING_BOOKS, "Flying books", O,
        "Books flap their covers like wings and flutter around the frame, as in a magic library.",
        listOf(cnt("Books", 1, 15, 6), size("Book size", 0.4f), speed("Flights / loop", 1, 4, 1), seed(), ch("path", "Flight", 0, "Figure eight", "Circle", "Across"), n("flaps", "Flaps / flight", 1, 16, 6)),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val a = TAU * (n * t + hash(k, 1)); var x = fl.centerX() + cos(a) * fl.width() * (0.25f + 0.2f * hash(k, 2)); var y = fl.centerY() + (if (i("path") == 1) sin(a) else sin(a * 2f)) * fl.height() * (0.2f + 0.15f * hash(k, 3))
                val s = fmin * (0.04f + p("size") * 0.06f); val fb = i("flaps")
                if (i("path") == 2) { val q = fr(n * t + hash(k, 1)); x = lerp(fl.left - s * 1.5f, fl.right + s * 1.5f, q); y = fl.top + fl.height() * (0.1f + 0.75f * hash(k, 3)) + sin(TAU * 2f * q) * fmin * 0.04f }
                val flap = abs(sin(TAU * (fb * n * t + hash(k, 4)))) * s * 0.9f + s * 0.1f; val bc = if (A(col("color")) > 0) col("color") else BOOK_COLORS[k % BOOK_COLORS.size]
                fill(p, bc); c.drawPath(Path().apply { moveTo(x, y); lineTo(x - s, y - flap); lineTo(x - s, y - flap + s * 0.8f); lineTo(x, y + s * 0.8f); close() }, p)
                fill(p, tone(bc, 0.8f)); c.drawPath(Path().apply { moveTo(x, y); lineTo(x + s, y - flap); lineTo(x + s, y - flap + s * 0.8f); lineTo(x, y + s * 0.8f); close() }, p)
                fill(p, col("pages")); c.drawRect(x - s * 0.05f, y, x + s * 0.05f, y + s * 0.8f, p)
            }
            true
        },
        colors = listOf(col("color", "Covers (see-through = mixed)", 0x00B23A48), col("pages", "Pages", 0xFFF6F0E0)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.TORNADO, "Tornado", O,
        "A dark twister spins behind the element with dust and bits of debris whirling around its funnel.",
        listOf(f("width", "Width", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Spins / loop", 1, 8, 3)),
        draw { c, p ->
            val fl = frame; val w = fmin * (0.12f + p("width") * 0.2f); val tc = col("funnel")
            for (k in 0 until 30) { val f = k / 30f; val y = fl.bottom - f * fl.height() * 1.05f; val sway = sin(TAU * (t + f * 0.4f)) * fmin * 0.06f * f
                puff(c, p, cx + sway, y, w * (0.25f + f * 1.2f), tone(tc, 0.8f + 0.3f * hash(k, 1)), 0.5f) }
            for (k in 0 until 18) { val f = hash(k, 2); val a = TAU * (n * t + hash(k, 3)); val y = fl.bottom - f * fl.height(); val r = w * (0.3f + f * 1.3f)
                val x = cx + cos(a) * r; fill(p, col("dust")); c.drawPath(rockPath(x, y, fmin * 0.012f, a * 3f, k), p) }
            true
        },
        colors = listOf(col("funnel", "Funnel", 0xFF6E6A6A), col("dust", "Debris", 0xFF4A3E34)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.CARS_PASSING, "Passing cars", O,
        "Colorful cars drive past in front of the element along the bottom of the frame, headlights on.",
        listOf(cnt("Cars", 1, 8, 3), size("Car size", 0.4f), ch("dir", "Driving", 0, "Right", "Left", "Both"), speed("Passes / loop", 1, 6, 1), seed(), f("road", "Road height", 0f, 0.9f, 0.03f, TrackHint.HEIGHT), b("lights", "Headlights", true)),
        draw { c, p ->
            val fl = frame; val s = fmin * (0.15f + p("size") * 0.25f); val y = fl.bottom - fl.height() * p("road"); val d = i("dir")
            for (k in 0 until i("count")) {
                val dir = when (d) { 0 -> 1f; 1 -> -1f; else -> if (k % 2 == 0) 1f else -1f }
                val q = fr(n * t + k.toFloat() / i("count")); val x = if (dir > 0) lerp(fl.left - s, fl.right + s, q) else lerp(fl.right + s, fl.left - s, q)
                car(c, p, x, y + osc(n * 8, k * 0.3f) * s * 0.01f, s, if (A(col("color")) > 0) col("color") else CAR_COLORS[(k + seed).mod(CAR_COLORS.size)], dir, lights = i("lights") == 1)
            }
            true
        },
        colors = listOf(col("color", "Cars (see-through = mixed)", 0x00E8443A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.PLANES_FLYBY, "Airplanes", O,
        "Airliners cross the sky high behind the element, leaving long white contrails that slowly spread.",
        listOf(cnt("Planes", 1, 4, 2), speed("Passes / loop", 1, 4, 1), f("size", "Plane size", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), f("height", "Distance from the top", 0f, 0.8f, 0.12f, TrackHint.HEIGHT), f("trail", "Trail length", 0f, 1f, 1f, TrackHint.WIDTH), ch("dir", "Flying", 0, "Both ways", "Right", "Left")),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val q = fr(n * t + k * 0.5f); val dir = when (i("dir")) { 1 -> 1f; 2 -> -1f; else -> if (k % 2 == 0) 1f else -1f }; val y = fl.top + fl.height() * (p("height") + 0.2f * k)
                val out = fmin * max(0.1f, 0.06f * p("size")); val x = if (dir > 0) lerp(fl.left - out, fl.right + out, q) else lerp(fl.right + out, fl.left - out, q); val s = fmin * 0.05f * p("size")
                var tail = if (dir > 0) fl.left - out else fl.right + out; val tl = p("trail"); val tr = col("trailc")
                if (tl < 1f) tail = if (dir > 0) max(tail, x - fl.width() * tl) else min(tail, x + fl.width() * tl)
                if (tl > 0f && !ownTrail(c, 8, s * 0.3f, withA(tr, 0xCC), 0f) { f, o -> o.set(lerp(x, tail, f), y) }) { linGrad(p, tail, 0f, x, 0f, intArrayOf(withA(tr, 0), withA(tr, 0xCC))); c.drawRect(min(tail, x), y - s * 0.08f, max(tail, x), y + s * 0.08f, p); p.shader = null }
                c.save(); c.translate(x, y); c.scale(dir, 1f)
                fill(p, col("body")); c.drawRoundRect(-s, -s * 0.12f, s, s * 0.12f, s * 0.12f, s * 0.12f, p)
                c.drawPath(Path().apply { moveTo(-s * 0.1f, 0f); lineTo(-s * 0.5f, s * 0.6f); lineTo(-s * 0.3f, s * 0.6f); lineTo(s * 0.2f, 0f); close(); moveTo(-s * 0.8f, 0f); lineTo(-s * 1f, -s * 0.4f); lineTo(-s * 0.85f, -s * 0.4f); lineTo(-s * 0.6f, 0f); close() }, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("trailc", "Contrails", 0xFFFFFFFF), col("body", "Planes", 0xFFF4F6F8)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.HOT_AIR_BALLOONS, "Hot air balloons", O,
        "Striped hot air balloons drift up behind the element at different heights, swaying gently.",
        listOf(cnt("Balloons", 1, 10, 4), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("dir", "Drifting", 0, "Up", "Down")),
        draw { c, p ->
            val fl = frame
            for (k in (0 until i("count")).sortedBy { hash(it, 1) }) {
                val d = hash(k, 1); val s = fmin * (0.04f + p("size") * 0.1f) * (0.5f + d); val q = fr(n * t + hash(k, 2))
                val x = fl.left + fl.width() * hash(k, 3) + osc(n * 2, hash(k, 4)) * fmin * 0.02f; val y = if (i("dir") == 0) fl.bottom + s * 2f - q * (fl.height() + s * 4f) else fl.top - s * 2f + q * (fl.height() + s * 4f)
                val c1 = BALLOON_COLORS[k % BALLOON_COLORS.size]; val c2 = BALLOON_COLORS[(k + 2) % BALLOON_COLORS.size]
                for (j in 0 until 4) { fill(p, if (j % 2 == 0) c1 else c2); c.drawArc(x - s * (1f - j * 0.25f), y - s * 1.2f, x + s * (1f - j * 0.25f), y + s * 1.2f, 0f, 360f, false, p) }
                stroke(p, 0xFF5A4030.toInt(), max(1f, s * 0.04f)); c.drawLine(x - s * 0.5f, y + s, x - s * 0.2f, y + s * 1.6f, p); c.drawLine(x + s * 0.5f, y + s, x + s * 0.2f, y + s * 1.6f, p)
                fill(p, 0xFF8A5A2E.toInt()); c.drawRect(x - s * 0.22f, y + s * 1.6f, x + s * 0.22f, y + s * 1.9f, p)
            }
            true
        },
        blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SHIPS_SAILING, "Sailing ships", O,
        "Sailboats and a big ship cross the horizon of a calm sea behind the element, rocking on the waves.",
        listOf(cnt("Ships", 1, 6, 3), f("horizon", "Horizon", 0f, 1f, 0.55f, TrackHint.HEIGHT).down(), speed("Crossings / loop", 1, 4, 1), f("size", "Ship size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), f("rock", "Rocking", 0f, 20f, 4f, TrackHint.ANGLE, "%.0f°")),
        draw { c, p ->
            val fl = frame; val hy = fl.top + fl.height() * (0.3f + 0.5f * p("horizon"))
            sky(c, p, RectF(fl.left, fl.top, fl.right, hy), col("sky"), if (col("sky") == 0xFF8FC8F0.toInt()) 0xFFE8F5FC.toInt() else mix(col("sky"), -1, 0.75f))
            // ships once: the sea goes on as far as the camera sees
            val wide = ctx.view?.takeIf { SceneReach.skyPass.get() == SceneReach.WIDE_SKY }
            val sea = if (wide == null) RectF(fl.left, hy, fl.right, fl.bottom) else RectF(min(wide.left, fl.left), hy, max(wide.right, fl.right), max(wide.bottom, fl.bottom))
            fill(p, col("sea")); c.drawRect(sea, p)
            for (k in 0 until i("count")) {
                val q = fr(n * t + k.toFloat() / i("count")); val dir = if (k % 2 == 0) 1f else -1f; val s = fmin * (0.05f + 0.04f * (k % 3)) * p("size")
                val x = if (dir > 0) lerp(fl.left - s * 2, fl.right + s * 2, q) else lerp(fl.right + s * 2, fl.left - s * 2, q); val y = hy + s * 0.3f + (k % 3) * fl.height() * 0.05f
                c.save(); c.rotate(p("rock") * osc(n * 4, k * 0.3f), x, y)
                fill(p, col("hull")); c.drawPath(Path().apply { moveTo(x - s, y - s * 0.2f); lineTo(x + s, y - s * 0.2f); lineTo(x + s * 0.7f, y + s * 0.2f); lineTo(x - s * 0.7f, y + s * 0.2f); close() }, p)
                fill(p, col("sail")); c.drawPath(Path().apply { moveTo(x, y - s * 1.4f); lineTo(x, y - s * 0.25f); lineTo(x + dir * s * 0.8f, y - s * 0.25f); close() }, p)
                c.drawPath(Path().apply { moveTo(x - dir * s * 0.1f, y - s * 1.1f); lineTo(x - dir * s * 0.1f, y - s * 0.25f); lineTo(x - dir * s * 0.7f, y - s * 0.25f); close() }, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("sail", "Sails", 0xFFF6F2E8), col("hull", "Hulls", 0xFF6A3A22), col("sea", "Sea", 0xFF2F7AB0), col("sky", "Sky", 0xFF8FC8F0)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FREIGHT_TRAIN, "Freight train", O,
        "A long freight train with colorful cars rumbles past along the bottom of the frame, the wheels turning.",
        listOf(size("Train size", 0.4f), speed("Passes / loop", 1, 4, 1), lineW(), lineSoft(), ch("dir", "Train goes", 0, "Right", "Left")),
        draw { c, p ->
            val fl = frame; val h = fmin * (0.1f + p("size") * 0.15f); val y = fl.bottom - h * 0.25f; val len = fl.width() * 2f
            val x0 = if (i("dir") == 0) lerp(fl.left - len, fl.right, fr(n * t)) else lerp(fl.right, fl.left - len, fr(n * t)); val carW = h * 2.2f; val nc = (len / carW).toInt()
            stroke(p, 0xFF5A5A60.toInt(), max(1f, h * 0.06f)); c.drawLine(fl.left, y, fl.right, y, p)
            for (k in 0 until nc) {
                val l = x0 + k * carW; if (l > fl.right || l + carW < fl.left) continue
                if (k == (if (i("dir") == 0) nc - 1 else 0)) { fill(p, 0xFF2A2A30.toInt()); c.drawRect(l, y - h * 1.1f, l + carW * 0.9f, y - h * 0.2f, p); c.drawRect(l + carW * 0.5f, y - h * 1.4f, l + carW * 0.8f, y - h * 1.1f, p) }
                else { fill(p, TRAIN_COLORS[k % TRAIN_COLORS.size]); c.drawRect(l + h * 0.05f, y - h, l + carW - h * 0.05f, y - h * 0.2f, p) }
                fill(p, 0xFF1A1A1E.toInt()); for (w in 0..1) { val wx = l + carW * (0.25f + w * 0.5f); c.drawCircle(wx, y - h * 0.15f, h * 0.15f, p) }
                stroke(p, 0xFF8A8A90.toInt(), max(1f, h * 0.03f)); for (w in 0..1) { val wx = l + carW * (0.25f + w * 0.5f); val a = TAU * (n * t * 8f); c.drawLine(wx, y - h * 0.15f, wx + cos(a) * h * 0.13f, y - h * 0.15f + sin(a) * h * 0.13f, p) }
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.HELICOPTERS, "Helicopters", O,
        "Helicopters hover and drift across the sky, their rotors a blur, a light blinking on the tail.",
        listOf(cnt("Helicopters", 1, 4, 2), speed("Passes / loop", 1, 4, 1), lineW(), lineSoft(), f("size", "Size", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), f("height", "Distance from the top", 0f, 0.8f, 0.2f, TrackHint.HEIGHT), f("beam", "Search light", 0f, 1f, 0f, TrackHint.OPACITY)),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val q = fr(n * t + k * 0.5f); val dir = if (k % 2 == 0) 1f else -1f; val s = fmin * 0.06f * p("size"); val bm = p("beam"); val sway = osc(n * 2, k * 0.3f) * s * 1.6f
                val x = if (dir > 0) lerp(fl.left - s * 2, fl.right + s * 2, q) else lerp(fl.right + s * 2, fl.left - s * 2, q); val y = fl.top + fl.height() * (p("height") + 0.2f * k) + osc(n * 3, k * 0.2f) * s * 0.3f
                c.save(); c.translate(x, y); c.scale(dir, 1f); c.rotate(6f)
                if (bm > 0f) {
                    val bc = col("beamc"); val far = fl.height() * 0.6f
                    linGrad(p, 0f, 0f, 0f, far, intArrayOf(withA(bc, ink(0.7f * bm)), withA(bc, 0)))
                    c.drawPath(Path().apply { moveTo(s * 0.1f, s * 0.3f); lineTo(s * 0.3f, s * 0.3f); lineTo(sway + far * 0.25f, far); lineTo(sway - far * 0.12f, far); close() }, p); p.shader = null
                }
                fill(p, col("body")); c.drawOval(-s * 0.7f, -s * 0.4f, s * 0.7f, s * 0.4f, p); c.drawRect(-s * 1.6f, -s * 0.1f, -s * 0.5f, s * 0.08f, p)
                fill(p, 0xAABFE8FF.toInt()); c.drawOval(s * 0.05f, -s * 0.3f, s * 0.6f, s * 0.15f, p)
                val bl = abs(cos(TAU * 20 * t)) * s * 1.2f + s * 0.1f; stroke(p, 0x99303038.toInt(), max(1f, s * 0.06f)); c.drawLine(-bl, -s * 0.55f, bl, -s * 0.55f, p); c.drawLine(0f, -s * 0.55f, 0f, -s * 0.4f, p)
                if (sin(TAU * 4 * t) > 0.5f) puff(c, p, -s * 1.6f, 0f, s * 0.2f, 0xFFFF3B30.toInt(), 0.9f)
                c.restore()
            }
            true
        },
        colors = listOf(col("body", "Body", 0xFF2E6E4E), col("beamc", "Search light", 0xFFFFF6D0)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.KITES, "Kites", O,
        "Diamond kites dance high in the wind behind the element, their tails of bows waving below them.",
        listOf(cnt("Kites", 1, 6, 3), speed("Dances / loop", 1, 4, 1), lineW(), lineSoft(), ch("shape", "Shape", 0, "Diamond", "Delta", "Round"), f("size", "Kite size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), f("height", "Distance from the top", 0f, 0.8f, 0.18f, TrackHint.HEIGHT)),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * (k + 0.5f) / i("count") + osc(n, k * 0.3f) * fmin * 0.05f; val y = fl.top + fl.height() * (p("height") + 0.15f * hash(k, 1)) + osc(n * 2, k * 0.2f) * fmin * 0.03f; val s = fmin * 0.06f * p("size"); val kc = if (A(col("color")) > 0) col("color") else BALLOON_COLORS[k % BALLOON_COLORS.size]
                c.save(); c.rotate(12f * osc(n, k * 0.4f), x, y)
                fill(p, kc)
                when (i("shape")) {
                    0 -> c.drawPath(Path().apply { moveTo(x, y - s); lineTo(x + s * 0.7f, y); lineTo(x, y + s * 1.3f); lineTo(x - s * 0.7f, y); close() }, p)
                    1 -> c.drawPath(Path().apply { moveTo(x, y - s); lineTo(x + s * 1.4f, y + s * 0.8f); lineTo(x, y + s * 1.3f); lineTo(x - s * 1.4f, y + s * 0.8f); close() }, p)
                    else -> c.drawOval(x - s * 0.9f, y - s, x + s * 0.9f, y + s * 1.3f, p)
                }
                fill(p, 0x33000000)
                if (i("shape") == 2) c.drawArc(x - s * 0.9f, y - s, x + s * 0.9f, y + s * 1.3f, -90f, 180f, true, p)
                else { val wx = if (i("shape") == 0) s * 0.7f else s * 1.4f; val wy = if (i("shape") == 0) y else y + s * 0.8f
                    c.drawPath(Path().apply { moveTo(x, y - s); lineTo(x + wx, wy); lineTo(x, y + s * 1.3f); close() }, p) }
                c.restore()
                stroke(p, 0xFF5A5A60.toInt(), max(1f, fmin * 0.003f)); val tail = Path(); tail.moveTo(x, y + s * 1.3f)
                for (j in 1..6) tail.lineTo(x + sin(TAU * (2 * t + j * 0.15f + k)) * s * 0.4f, y + s * 1.3f + j * s * 0.5f); c.drawPath(tail, p)
                fill(p, col("bow")); for (j in 1..3) c.drawCircle(x + sin(TAU * (2 * t + j * 2 * 0.15f + k)) * s * 0.4f, y + s * 1.3f + j * 2 * s * 0.5f, s * 0.1f, p)
                c.drawLine(x, y + s * 1.3f, fl.centerX(), fl.bottom + fmin * 0.2f, stroke(p, 0x66FFFFFF, 1f))
            }
            true
        },
        colors = listOf(col("color", "Kites (see-through = mixed)", 0x00FF5F8A), col("bow", "Bows", 0xFFFF5F5F)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FLOATING_ISLANDS, "Floating islands", O,
        "Chunks of grassy land with rocky undersides float in the sky, bobbing slowly, little waterfalls spilling off.",
        listOf(cnt("Islands", 1, 6, 3), speed("Bobs / loop", 1, 4, 1), seed(), f("size", "Island size", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.1f"), f("bob", "Bob height", 0f, 5f, 1f, TrackHint.HEIGHT, "×%.1f"), b("falls", "Waterfalls", true)),
        draw { c, p ->
            val fl = frame
            sky(c, p, fl, col("sky"), if (col("sky") == 0xFF7FC0F0.toInt()) 0xFFE6F4FC.toInt() else mix(col("sky"), -1, 0.75f))
            for (k in (0 until i("count")).sortedBy { hash(it, 1) }) {
                val d = hash(k, 1); val s = fmin * (0.08f + 0.12f * d) * p("size"); val x = fl.left + fl.width() * (k + 0.5f) / i("count"); val y = fl.top + fl.height() * (0.25f + 0.5f * hash(k, 2)) + osc(n, hash(k, 3)) * fmin * 0.02f * p("bob")
                fill(p, col("rock")); c.drawPath(Path().apply { moveTo(x - s, y); lineTo(x + s, y); lineTo(x + s * 0.3f, y + s * 0.9f); lineTo(x - s * 0.1f, y + s * 1.2f); lineTo(x - s * 0.5f, y + s * 0.7f); close() }, p)
                fill(p, col("grass")); c.drawRoundRect(x - s * 1.05f, y - s * 0.15f, x + s * 1.05f, y + s * 0.12f, s * 0.1f, s * 0.1f, p)
                tree(c, p, x - s * 0.4f, y - s * 0.1f, s * 0.8f, 0xFF3E8A3E.toInt())
                if (k % 2 == 0 && i("falls") == 1) { fill(p, 0xCCBFE8FF.toInt()); c.drawRect(x + s * 0.7f, y, x + s * 0.8f, y + s * 1.5f, p); for (j in 0..2) puff(c, p, x + s * 0.75f, y + s * 1.5f - fr(3 * t + j / 3f) * s * 1.3f, s * 0.08f, -1, 0.6f) }
            }
            true
        },
        colors = listOf(col("grass", "Grass", 0xFF5DAA48), col("rock", "Rock", 0xFF8A6A4A), col("sky", "Sky", 0xFF7FC0F0)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.GEARS, "Turning gears", O,
        "Big interlocking gears turn behind the element, each meshing with its neighbor like a clockwork.",
        listOf(cnt("Gears", 2, 8, 4), speed("Turns / loop", -4, 4, 1), f("size", "Gear size", 0.4f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), ch("teeth", "Teeth", 0, "Square", "Pointed", "Round"), b("holes", "Holes in the gears", false)),
        draw { c, p ->
            val fl = frame; val gc = col("metal")
            var x = fl.left + fl.width() * 0.15f; var y = fl.top + fl.height() * 0.3f; var dir = 1f; val gs = p("size"); val two = col("color2"); val tk = i("teeth")
            for (k in 0 until i("count")) {
                val r = fmin * (0.1f + 0.08f * ((k * 7) % 3)) * gs; val teeth = (r / fmin * 80f).toInt().coerceAtLeast(8)
                // meshing gears pass the same number of teeth: whole teeth per loop, so it loops
                val ang = 360f * sp * t * dir * 24f / teeth
                val mc = if (k % 2 == 1 && A(two) > 0) two else gc
                c.save(); c.rotate(ang - (if (dir < 0) 180f / teeth else 0f), x, y)
                fill(p, tone(mc, 0.85f + 0.1f * (k % 2)))
                if (i("holes") == 1) c.drawPath(Path().apply {
                    fillType = Path.FillType.EVEN_ODD; addCircle(x, y, r, Path.Direction.CW)
                    for (j in 0 until 5) addCircle(x + cos(TAU * j / 5f) * r * 0.6f, y + sin(TAU * j / 5f) * r * 0.6f, r * 0.2f, Path.Direction.CW)
                }, p) else c.drawCircle(x, y, r, p)
                for (j in 0 until teeth) { c.save(); c.rotate(360f * j / teeth, x, y); 
                    when (tk) {
                        0 -> c.drawRect(x - r * 0.08f, y - r * 1.18f, x + r * 0.08f, y - r * 0.95f, p)
                        1 -> c.drawPath(Path().apply { moveTo(x - r * 0.13f, y - r * 0.95f); lineTo(x, y - r * 1.22f); lineTo(x + r * 0.13f, y - r * 0.95f); close() }, p)
                        else -> c.drawCircle(x, y - r * 1.03f, r * 0.12f, p)
                    }
                    c.restore() }
                fill(p, tone(mc, 0.6f)); c.drawCircle(x, y, r * 0.25f, p)
                c.restore()
                val nr = fmin * (0.1f + 0.08f * (((k + 1) * 7) % 3)) * gs; val a = 0.6f * (if (k % 2 == 0) 1f else -1f)
                x += cos(a) * (r + nr) * 1.08f; y += sin(a) * (r + nr) * 1.08f; dir = -dir
            }
            true
        },
        colors = listOf(col("metal", "Metal", 0xFFB08A4A), col("color2", "Every other gear (see-through = same)", 0x007D8794)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SKY_LANTERNS, "Sky lanterns", O,
        "Glowing paper lanterns float up into the night sky, flickering warmly as they rise.",
        listOf(cnt("Lanterns", 2, 40, 14), size("Size", 0.35f), speed("Rises / loop", 1, 4, 1), seed()),
        draw { c, p ->
            val fl = frame; sky(c, p, fl, col("sky"), col("sky2"))
            for (k in (0 until i("count")).sortedBy { hash(it, 1) }) {
                val d = hash(k, 1); val s = fmin * (0.015f + p("size") * 0.04f) * (0.4f + d); val q = fr(n * t + hash(k, 2))
                val x = fl.left + fl.width() * hash(k, 3) + osc(n * 2, hash(k, 4)) * fmin * 0.02f; val y = fl.bottom + s * 2f - q * (fl.height() + s * 4f)
                val fl0 = 0.8f + 0.2f * sin(TAU * (6 * t + hash(k, 5)))
                puff(c, p, x, y, s * 3f, 0xFFFFA24A.toInt(), 0.35f * fl0)
                fill(p, col("lantern")); c.drawPath(Path().apply { moveTo(x - s * 0.7f, y - s); lineTo(x + s * 0.7f, y - s); lineTo(x + s * 0.5f, y + s); lineTo(x - s * 0.5f, y + s); close() }, p)
                fill(p, 0xFFFFF0B0.toInt()); c.drawCircle(x, y + s * 0.6f, s * 0.25f * fl0, p)
            }
            true
        },
        colors = listOf(col("sky", "Sky top", 0xFF0E1236), col("sky2", "Sky low", 0xFF3A2A5A), col("lantern", "Lantern", 0xFFFFC46A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.FLOATING_SHAPES, "Floating 3D shapes", O,
        "Shaded cubes, pyramids and balls float and turn slowly in the air around the element.",
        listOf(cnt("Shapes", 2, 30, 10), size("Size", 0.4f), speed("Turns / loop", 1, 4, 1), seed(), ch("shape", "Shapes", 0, "Mixed", "Cubes", "Pyramids", "Balls")),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val x = fl.left + fl.width() * hash(k, 1); val y = fl.top + fl.height() * hash(k, 2) + osc(n, hash(k, 3)) * fmin * 0.03f; val s = fmin * (0.03f + p("size") * 0.06f) * (0.6f + 0.8f * hash(k, 4))
                val cc = SHAPE_COLORS[k % SHAPE_COLORS.size]; val a = TAU * (n * t + hash(k, 5))
                when (if (i("shape") == 0) k % 3 else i("shape") - 1) {
                    0 -> { val ox = cos(a) * s * 0.5f; val top = Path().apply { moveTo(x - s, y - s * 0.4f); lineTo(x + ox, y - s * 0.9f); lineTo(x + s, y - s * 0.4f); lineTo(x - ox, y + s * 0.1f); close() }
                        fill(p, tone(cc, 0.75f)); c.drawRect(x - s, y - s * 0.4f, x + s, y + s, p); fill(p, cc); c.drawRect(x - ox, y + s * 0.1f, x + s, y + s, p); fill(p, tone(cc, 1.25f)); c.drawPath(top, p) }
                    1 -> { val ox = cos(a) * s * 0.6f
                        fill(p, cc); c.drawPath(Path().apply { moveTo(x, y - s * 1.1f); lineTo(x - s, y + s * 0.7f); lineTo(x + ox, y + s * 0.9f); close() }, p)
                        fill(p, tone(cc, 0.7f)); c.drawPath(Path().apply { moveTo(x, y - s * 1.1f); lineTo(x + ox, y + s * 0.9f); lineTo(x + s, y + s * 0.6f); close() }, p) }
                    else -> ball(c, p, x, y, s * 0.8f, cc)
                }
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LOWPOLY_ROCKS, "Low-poly rocks", O,
        "Faceted low-poly boulders hover around the element, turning slowly and catching the light on their faces.",
        listOf(cnt("Rocks", 2, 20, 7), size("Size", 0.4f), speed("Turns / loop", 1, 4, 1), seed(), n("corners", "Corners", 4, 12, 6, TrackHint.PLAIN), f("bob", "Bob height", 0f, 6f, 1f, TrackHint.HEIGHT, "×%.1f")),
        draw { c, p ->
            val fl = frame; val r1 = col("rock"); val r2 = if (A(col("color2")) > 0) col("color2") else r1; val nc = i("corners")
            for (k in 0 until i("count")) {
                val rc = if (k % 2 == 0) r1 else r2
                val x = fl.left + fl.width() * hash(k, 1); val y = fl.top + fl.height() * hash(k, 2) + osc(n, hash(k, 3)) * fmin * 0.025f * p("bob"); val r = fmin * (0.04f + p("size") * 0.08f) * (0.6f + 0.7f * hash(k, 4))
                val rot = TAU * (n * t * (if (k % 2 == 0) 1 else -1) + hash(k, 5))
                val px = FloatArray(nc); val py = FloatArray(nc)
                for (j in 0 until nc) { val a = rot + TAU * j / nc; val rr = r * (0.75f + 0.25f * hash(k, j, 9)); px[j] = x + cos(a) * rr; py[j] = y + sin(a) * rr * 0.85f }
                for (j in 0 until nc) { val j2 = (j + 1) % nc; val nx = (px[j] + px[j2]) / 2f - x; val ny = (py[j] + py[j2]) / 2f - y
                    val light = 0.6f + 0.5f * cl((-nx - ny) / (r * 1.4f) + 0.5f)
                    fill(p, tone(rc, light)); c.drawPath(Path().apply { moveTo(x, y); lineTo(px[j], py[j]); lineTo(px[j2], py[j2]); close() }, p) }
            }
            true
        },
        colors = listOf(col("rock", "Rock", 0xFF9A8E86), col("color2", "Every other rock (see-through = same)", 0x006E8AA8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.TOY_BLOCKS, "Toy blocks", O,
        "Colorful toy blocks drop down one by one beside the element, stack into a tower and tumble over.",
        listOf(cnt("Blocks", 2, 12, 6), size("Block size", 0.4f), speed("Towers / loop", 1, 4, 1), ch("side", "Tower", 0, "On the right", "On the left")),
        draw { c, p ->
            val fl = frame; val nk = i("count"); val s = fmin * (0.04f + p("size") * 0.06f); val way = if (i("side") == 0) 1f else -1f; val bx = if (way > 0f) bounds.right + s * 2f else bounds.left - s * 2f; val g = bounds.bottom
            val q = fr(n * t); val build = q / 0.7f; val topple = sm(0.7f, 0.9f, q); val gone = 1f - sm(0.92f, 1f, q)
            for (k in 0 until nk) {
                val land = (k + 1f) / nk; val f = cl((build - land + 1f / nk) * nk)
                if (f <= 0f) continue
                val yRest = g - s * (2 * k + 1); val y = lerp(fl.top - s * 2f, yRest, f * f)
                val ang = way * topple * 75f * (k + 1) / nk; c.save(); c.rotate(ang, bx - way * s, g)
                fill(p, withA(SHAPE_COLORS[k % SHAPE_COLORS.size], ink(gone))); c.drawRect(bx - s, y - s, bx + s, y + s, p)
                fill(p, withA(-1, ink(0.8f * gone))); c.drawCircle(bx, y, s * 0.35f, p)
                c.restore()
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SPINNING_COINS, "Spinning coins", O,
        "Gold coins spin and glint as they float around the element, catching the light as they turn.",
        listOf(cnt("Coins", 2, 40, 14), size("Coin size", 0.35f), speed("Spins / loop", 1, 8, 2), seed(), lineW(), lineSoft(), ch("face", "Face", 0, "Ring", "Star", "Heart", "Blank"), ch("move", "Moving", 0, "Floating", "Falling", "Rising")),
        draw { c, p ->
            val fl = frame
            val face = i("face"); val mv = i("move"); val path = Path()
            for (k in 0 until i("count")) {
                val cc = if (k % 2 == 1 && A(col("color2")) > 0) col("color2") else col("coin")
                val x = fl.left + fl.width() * hash(k, 1); var y = fl.top + fl.height() * hash(k, 2) + osc(n, hash(k, 3)) * fmin * 0.02f; val r = fmin * (0.015f + p("size") * 0.04f)
                if (mv != 0) { val q = fr(hash(k, 2) + n * t); y = lerp(fl.top - r * 2f, fl.bottom + r * 2f, if (mv == 1) q else 1f - q) }
                val w = cos(TAU * (n * t + hash(k, 4))); val ww = max(0.08f, abs(w))
                fill(p, if (w > 0f) cc else tone(cc, 0.75f)); c.drawOval(x - r * ww, y - r, x + r * ww, y + r, p)
                if (face == 0) { stroke(p, tone(cc, 0.6f), max(1f, r * 0.12f)); c.drawOval(x - r * ww * 0.7f, y - r * 0.7f, x + r * ww * 0.7f, y + r * 0.7f, p) }
                else if (face < 3) {
                    fill(p, tone(cc, 0.6f)); if (face == 1) star(path, x, y, r * 0.7f) else heart(path, x, y, r * 0.55f)
                    c.save(); c.scale(ww, 1f, x, y); c.drawPath(path, p); c.restore()
                }
                if (ww > 0.95f) puff(c, p, x - r * 0.3f, y - r * 0.3f, r, -1, 0.7f)
            }
            true
        },
        colors = listOf(col("coin", "Gold", 0xFFF2C23A), col("color2", "Every other coin (see-through = same)", 0x00C9CFD8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.BOUNCING_BALLS, "Bouncing balls", O,
        "Shiny rubber balls bounce across the floor at every depth, squashing as they hit the ground.",
        listOf(cnt("Balls", 1, 20, 7), f("height", "Bounce height", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Bounces / loop", 1, 8, 3), seed(), ch("colors", "Colors", 0, "Mixed", "One color")),
        draw { c, p ->
            val fl = frame; val top = fl.top + fl.height() * 0.55f
            for (k in (0 until i("count")).sortedBy { hash(it, 1) }) {
                val d = hash(k, 1); val g = top + (fl.bottom - top) * d; val r = fmin * (0.02f + 0.05f * d)
                val q = fr(n * t + hash(k, 2)); val up = 4f * q * (1f - q); val x = fl.left + fl.width() * fr(hash(k, 3) + t * (if (k % 2 == 0) 1 else -1))
                footShadow(c, p, x, g, r * 2f * (1f - up * 0.5f))
                val sq = if (q < 0.06f || q > 0.94f) 0.75f else 1f
                c.save(); c.scale(1f / sq, sq, x, g); ball(c, p, x, g - r - up * fl.height() * p("height") * (0.3f + d), r, if (i("colors") == 0) SHAPE_COLORS[k % SHAPE_COLORS.size] else col("color")); c.restore()
            }
            true
        },
        colors = listOf(col("color", "Ball", 0xFFFF5F8A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FALLING_FEATHERS, "Drifting feathers", O,
        "Soft white feathers float down, rocking from side to side as they slowly fall past the element.",
        listOf(cnt("Feathers", 2, 40, 12), size("Size", 0.4f), speed("Falls / loop", 1, 4, 1), seed(), lineW(), lineSoft(), f("wind", "Wind", -1f, 1f, 0f, TrackHint.ANGLE), f("sway", "Sway", 0f, 3f, 1f, TrackHint.WIDTH, "×%.1f")),
        draw { c, p ->
            val fl = frame
            for (k in 0 until i("count")) {
                val fc = if (k % 2 == 1 && A(col("color2")) > 0) col("color2") else col("feather")
                val q = fr(n * t + hash(k, 1)); val sw = sin(TAU * (3 * q + hash(k, 2))); val x = fl.left + fl.width() * hash(k, 3) + sw * fmin * 0.06f * p("sway") + p("wind") * fl.width() * (q - 0.5f); val y = fl.top - fmin * 0.1f + q * (fl.height() + fmin * 0.2f)
                val s = fmin * (0.03f + p("size") * 0.05f); c.save(); c.rotate(30f * sw + 20f, x, y)
                fill(p, withA(fc, 230)); c.drawPath(Path().apply { moveTo(x, y - s); quadTo(x + s * 0.45f, y - s * 0.2f, x, y + s); quadTo(x - s * 0.45f, y - s * 0.2f, x, y - s) }, p)
                stroke(p, tone(fc, 0.75f), max(1f, s * 0.04f)); c.drawLine(x, y - s * 0.9f, x, y + s * 1.2f, p); c.restore()
            }
            true
        },
        colors = listOf(col("feather", "Feathers", 0xFFFFFFFF), col("color2", "Every other feather (see-through = same)", 0x00F4B8C8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.METEOR_SHOWER, "Meteor shower", O,
        "Burning meteors streak diagonally across the night sky in a shower of fiery trails.",
        listOf(cnt("Meteors", 2, 40, 12), speed("Showers / loop", 1, 6, 2), seed(), ch("dir", "Falling", 0, "To the right", "To the left"), f("slant", "Slant", 0f, 1.5f, 0.6f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; sky(c, p, fl, 0xFF0A0A20.toInt(), 0xFF2A1A3A.toInt()); starsIn(c, p, fl, 40, fmin * 0.004f)
            for (k in 0 until i("count")) {
                val q = fr(n * t + hash(k, 1)); val sx = fl.left + fl.width() * (hash(k, 2) * 1.4f - 0.2f); val sy = fl.top - fmin * 0.1f
                val way = if (i("dir") == 0) 1f else -1f; val x = sx + way * q * fl.width() * p("slant"); val y = sy + q * fl.height() * 0.8f; val l = fmin * (0.1f + 0.15f * hash(k, 3))
                // the trail lies along the way it came
                val dx = way * l * p("slant"); val dy = l * 0.8f
                if (!ownTrail(c, 6, fmin * 0.014f, col("trail")) { f, o -> o.set(x - dx * f, y - dy * f) }) {
                linGrad(p, x - dx, y - dy, x, y, intArrayOf(if (col("trail") == 0xDDFFB04A.toInt()) 0x00FF7A2A else col("trail") and 0xFFFFFF, col("trail")))
                c.drawPath(Path().apply { moveTo(x, y); lineTo(x - dx - way * fmin * 0.006f, y - dy + fmin * 0.006f); lineTo(x - dx + way * fmin * 0.006f, y - dy - fmin * 0.006f); close() }, p); p.shader = null
                }
                puff(c, p, x, y, fmin * 0.015f, 0xFFFFE6A0.toInt(), 0.9f)
            }
            true
        },
        colors = listOf(col("trail", "Trail", 0xDDFFB04A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.SCRAP_WHIRL, "Scrap whirl", O,
        "Nuts, bolts, springs and little gears whirl around the element like it is a magnet pulling in scrap metal.",
        listOf(cnt("Pieces", 4, 50, 18), f("dist", "Whirl size", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Whirls / loop", -4, 4, 1), seed(), lineW(), lineSoft(), size("Piece size", 0.5f)),
        draw { c, p ->
            val nk = i("count"); val mc = col("metal")
            fun piece(k: Int, front: Boolean) {
                val a = TAU * (sp * t + hash(k, 1)); val z = sin(a); if ((z >= 0f) != front) return
                val rr = rad * (1f + p("dist") * 1.3f) * (0.7f + 0.4f * hash(k, 2)); val x = cx + cos(a) * rr; val y = cy + z * rr * 0.35f + (hash(k, 3) - 0.5f) * rad * 1.5f
                val s = rad * 0.07f * (1f + 0.3f * z) * (0.5f + p("size")); c.save(); c.rotate(360f * (3 * t + hash(k, 4)), x, y)
                when (k % 3) {
                    0 -> { fill(p, mc); val hx = Path(); for (j in 0..5) { val aa = TAU * j / 6; if (j == 0) hx.moveTo(x + cos(aa) * s, y + sin(aa) * s) else hx.lineTo(x + cos(aa) * s, y + sin(aa) * s) }; hx.close(); c.drawPath(hx, p); fill(p, tone(mc, 0.5f)); c.drawCircle(x, y, s * 0.4f, p) }
                    1 -> { fill(p, mc); c.drawRect(x - s * 0.25f, y - s * 1.2f, x + s * 0.25f, y + s * 0.8f, p); c.drawRect(x - s * 0.6f, y - s * 1.4f, x + s * 0.6f, y - s * 1f, p) }
                    else -> { stroke(p, mc, max(1f, s * 0.18f)); for (j in 0..3) c.drawOval(x - s * 0.5f, y - s + j * s * 0.45f, x + s * 0.5f, y - s * 0.6f + j * s * 0.45f, p) }
                }
                c.restore()
            }
            for (k in 0 until nk) piece(k, false); lay(c, p); for (k in 0 until nk) piece(k, true); true
        },
        colors = listOf(col("metal", "Metal", 0xFFA8AEB8)), clip = false,
    )
}

private val BOOK_COLORS = intArrayOf(0xFF8A2A2A.toInt(), 0xFF2A4A8A.toInt(), 0xFF2A6A3A.toInt(), 0xFF6A4A2A.toInt())
private val BALLOON_COLORS = intArrayOf(0xFFE53935.toInt(), 0xFFFDD835.toInt(), 0xFF1E88E5.toInt(), 0xFF43A047.toInt(), 0xFFFB8C00.toInt(), 0xFF8E24AA.toInt())
private val TRAIN_COLORS = intArrayOf(0xFFB5452E.toInt(), 0xFF2E6E9E.toInt(), 0xFF4A7A3A.toInt(), 0xFFD9A030.toInt(), 0xFF6A5A8A.toInt())
private val SHAPE_COLORS = intArrayOf(0xFFFF5F8A.toInt(), 0xFF4FB8FF.toInt(), 0xFFFFD84A.toInt(), 0xFF6AD88A.toInt(), 0xFFB07CFF.toInt(), 0xFFFF9A4A.toInt())
