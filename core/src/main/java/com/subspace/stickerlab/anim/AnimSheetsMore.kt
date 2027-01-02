package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private const val TWO_PI = (PI * 2.0).toFloat()

/** 100 additional looping sprite animations, focused on Fire, Smoke, Embers & Explosions. */
internal object AnimSheetsMore {
    private const val FIRE = "Fire & Flame"
    private const val SMOKE = "Smoke & Steam"
    private const val SPARK = "Embers & Bursts"

    private fun rgba(r: Float, g: Float, b: Float, a: Float): Int {
        val ia = (a.coerceIn(0f, 1f) * 255f).toInt()
        val ir = (r.coerceIn(0f, 1f) * 255f).toInt()
        val ig = (g.coerceIn(0f, 1f) * 255f).toInt()
        val ib = (b.coerceIn(0f, 1f) * 255f).toInt()
        return (ia shl 24) or (ir shl 16) or (ig shl 8) or ib
    }

    val defs: List<AnimSheets.Def> = buildList {
        // 40 Fire & Flame sprite animations (pixel-shaded procedural flames)
        val firePalettes = listOf(
            floatArrayOf(1f, 0.95f, 0.55f, 1f, 0.42f, 0.06f), // Classic
            floatArrayOf(0.8f, 0.98f, 1f, 0.1f, 0.5f, 1f),    // Blue plasma
            floatArrayOf(0.85f, 1f, 0.6f, 0.15f, 0.85f, 0.2f), // Wildfire green
            floatArrayOf(1f, 0.8f, 1f, 0.65f, 0.1f, 0.95f),   // Arcane violet
            floatArrayOf(1f, 0.85f, 0.85f, 0.95f, 0.1f, 0.2f), // Crimson
        )
        for (i in 1..40) {
            val pal = firePalettes[(i - 1) % firePalettes.size]
            val freq = 2.5f + (i % 5) * 0.7f
            val lean = ((i % 3) - 1) * 0.22f
            val tall = 0.75f + (i % 4) * 0.12f
            add(AnimSheets.Def("Fire ${i}", FIRE, pixel = { x, y, p ->
                val ph = p * TWO_PI
                val ny = (y + 0.85f) / 1.7f // 0 at top, 1 at bottom
                val wob = sin(y * freq - ph) * 0.14f + cos(y * (freq * 1.6f) + ph) * 0.07f
                val cx = x - wob - lean * (1f - ny)
                val w = 0.42f * (0.25f + 0.75f * ny.coerceIn(0f, 1f))
                val d = (cx * cx) / max(w * w, 0.01f) + ((y - 0.15f) / tall).let { it * it }
                val heat = (1.15f - d).coerceIn(0f, 1f)
                val r = pal[3] + (pal[0] - pal[3]) * heat
                val g = pal[4] + (pal[1] - pal[4]) * heat
                val b = pal[5] + (pal[2] - pal[5]) * heat
                rgba(r, g, b, heat * heat)
            }))
        }

        // 40 Smoke & Steam sprite animations (pixel-shaded rising/billowing smoke)
        val smokeTints = listOf(
            floatArrayOf(0.85f, 0.88f, 0.92f), // White steam
            floatArrayOf(0.55f, 0.58f, 0.62f), // Gray smoke
            floatArrayOf(0.22f, 0.22f, 0.25f), // Dark soot
            floatArrayOf(0.72f, 0.82f, 0.95f), // Cool mist
            floatArrayOf(0.88f, 0.78f, 0.65f), // Dust cloud
        )
        for (i in 1..40) {
            val tint = smokeTints[(i - 1) % smokeTints.size]
            val lobes = 2 + (i % 4)
            val swirl = 0.15f + (i % 5) * 0.04f
            add(AnimSheets.Def("Smoke $i", SMOKE, pixel = { x: Float, y: Float, p: Float ->
                val ph = p * TWO_PI
                val dy = y + 0.1f * sin(ph)
                val dx = x + swirl * sin(y * 3f + ph)
                val r2 = dx * dx + dy * dy
                val puff = 0.5f + 0.5f * sin(dx * lobes * 2.2f + ph) * cos(dy * lobes * 2.2f - ph)
                val a = (exp(-r2 * 3.2f) * (0.45f + 0.55f * puff)).coerceIn(0f, 1f)
                rgba(tint[0], tint[1], tint[2], a * 0.85f)
            }))
        }

        // 20 Embers, Sparks & Explosion Bursts
        for (i in 1..20) {
            val rays = 6 + (i % 6) * 2
            add(AnimSheets.Def("Ember Burst $i", SPARK, pixel = { x: Float, y: Float, p: Float ->
                val r = hypot(x, y)
                val ang = atan2(y, x)
                val wave = max(0f, cos(ang * rays + p * TWO_PI))
                val ring = exp(-((r - p * 0.85f) * 7f).let { it * it })
                val a = (ring * (0.4f + 0.6f * wave) * (1f - p * 0.5f)).coerceIn(0f, 1f)
                rgba(1f, 0.65f + 0.35f * wave, 0.2f, a)
            }))
        }
    }
}
