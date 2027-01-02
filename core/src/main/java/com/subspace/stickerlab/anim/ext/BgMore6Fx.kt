package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/* 50 Background Effects (part 2 of 4: Sky, Clouds, Water, Fire, Forest, Desert, Mountain, Garden, Weather). */

internal fun GenReg.bgMore6Fx() {
    val B = EffectGroup.BACKGROUND
    fun bg(t0: EffectType, lbl: String, about: String, c1: Long, c2: Long, c3: Long, fn: Gx.(Float, Float) -> Int) = fx(
        t0, lbl, B, about,
        listOf(amount("Strength", 1f), size(), speed("Drift / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Top / Base", c1), col("c2", "Mid", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    fun sky(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl atmospheric sky gradient.", c1, c2, c3) { _, y ->
        val ny = cl(y / max(1f, h.toFloat()) + 0.05f * sin(TAU * sp * t))
        if (ny < 0.5f) mix(col("c1"), col("c2"), ny * 2f) else mix(col("c2"), col("c3"), (ny - 0.5f) * 2f)
    }
    sky(EffectType.BG2_SKY_DAWN, "Early dawn", 0xFF1D2D44, 0xFF748CAB, 0xFFFFB5A7)
    sky(EffectType.BG2_SKY_NOON, "Clear noon", 0xFF0077B6, 0xFF90E0EF, 0xFFCAF0F8)
    sky(EffectType.BG2_SKY_DUSK, "Evening dusk", 0xFF141852, 0xFF5941A9, 0xFFFF8C61)
    sky(EffectType.BG2_SKY_MIDNIGHT, "Midnight sky", 0xFF02040A, 0xFF0B132B, 0xFF1C2541)
    sky(EffectType.BG2_SKY_STORM, "Storm sky", 0xFF1B263B, 0xFF415A77, 0xFF778DA9)
    sky(EffectType.BG2_SKY_SAKURA, "Sakura sky 2", 0xFFA2D2FF, 0xFFFFC8DD, 0xFFFFAFCC)
    sky(EffectType.BG2_SKY_AUTUMN, "Autumn sky", 0xFF582F0E, 0xFFCA6702, 0xFFEE9B00)
    sky(EffectType.BG2_SKY_WINTER, "Winter sky", 0xFFCAF0F8, 0xFF90E0EF, 0xFFE5E5E5)
    sky(EffectType.BG2_SKY_TROPICAL, "Tropical sky", 0xFF00B4D8, 0xFF90E0EF, 0xFFFFD166)
    sky(EffectType.BG2_SKY_MARS, "Mars sky", 0xFF370617, 0xFF9D0208, 0xFFF48C06)

    fun cloud(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl drifting cloud backdrop.", c1, c2, c3) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.16f) * min(w, h))
        val n0 = fbm(x / sc - sp * t, y / sc, 3)
        if (n0 < 0.5f) mix(col("c1"), col("c2"), n0 * 2f) else mix(col("c2"), col("c3"), (n0 - 0.5f) * 2f)
    }
    cloud(EffectType.BG2_CLOUD_FLUFFY, "Fluffy clouds", 0xFF4EA8DE, 0xFF90E0EF, 0xFFFFFFFF)
    cloud(EffectType.BG2_CLOUD_COTTON, "Cotton clouds", 0xFFFFAFCC, 0xFFFFC8DD, 0xFFFFFFFF)
    cloud(EffectType.BG2_CLOUD_THUNDER, "Thunderclouds", 0xFF1B263B, 0xFF415A77, 0xFFE0FBFC)
    cloud(EffectType.BG2_CLOUD_SMOKE, "Smoke clouds", 0xFF14141C, 0xFF495057, 0xFFADB5BD)
    cloud(EffectType.BG2_CLOUD_MIST, "Morning mist", 0xFFCAD2C5, 0xFF84A98C, 0xFFFFFFFF)

    fun water(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl rippling water backdrop.", c1, c2, c3) { x, y ->
        val (f1, f2) = vor(x / max(14f, min(w, h) * 0.1f) + cos(TAU * sp * t) * 0.25f, y / max(14f, min(w, h) * 0.1f) + sin(TAU * sp * t) * 0.25f, 1f)
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), sm(0.22f, 0.02f, f2 - f1) * 0.65f)
    }
    water(EffectType.BG2_WATER_POOL, "Pool water", 0xFF00B4D8, 0xFF48CAE4, 0xFFCAF0F8)
    water(EffectType.BG2_WATER_ABYSS, "Abyss water", 0xFF020814, 0xFF062840, 0xFF00F5D4)
    water(EffectType.BG2_WATER_LAGOON, "Lagoon water", 0xFF0077B6, 0xFF00B4D8, 0xFF90E0EF)
    water(EffectType.BG2_WATER_ICE, "Ice water", 0xFF03045E, 0xFF90E0EF, 0xFFFFFFFF)
    water(EffectType.BG2_WATER_SWAMP, "Swamp water", 0xFF1B4332, 0xFF40916C, 0xFFD8F3DC)

    fun fire(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl rising fire glow backdrop.", c1, c2, c3) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val n0 = fbm(x / max(12f, min(w, h) * 0.09f), y / max(12f, min(w, h) * 0.09f) + sp * t, 4)
        mix(col("c1"), mix(col("c2"), col("c3"), n0), cl(ny * 1.25f * n0))
    }
    fire(EffectType.BG2_FIRE_EMBER, "Ember glow", 0xFF160B0A, 0xFF9E1B1B, 0xFFFF7B00)
    fire(EffectType.BG2_FIRE_INFERNO, "Inferno", 0xFF2B0500, 0xFFFF4D00, 0xFFFFEA00)
    fire(EffectType.BG2_FIRE_BLUE, "Blue flame", 0xFF03045E, 0xFF0077B6, 0xFF90E0EF)
    fire(EffectType.BG2_FIRE_MAGMA, "Magma heat", 0xFF1B1210, 0xFFD00000, 0xFFFFBA08)
    fire(EffectType.BG2_FIRE_TORCH, "Torchlight", 0xFF1A0F08, 0xFFC85A17, 0xFFFFD166)

    fun land(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl layered landscape backdrop.", c1, c2, c3) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val r1 = 0.48f + 0.07f * sin(TAU * (x / max(1f, w.toFloat()) * 2f + sp * t * 0.1f))
        val r2 = 0.72f + 0.06f * cos(TAU * (x / max(1f, w.toFloat()) * 3f - sp * t * 0.1f))
        when { ny > r2 -> col("c3"); ny > r1 -> col("c2"); else -> col("c1") }
    }
    land(EffectType.BG2_FOREST_PINE, "Pine ridges", 0xFFCAD2C5, 0xFF52796F, 0xFF2F3E46)
    land(EffectType.BG2_FOREST_BAMBOO, "Bamboo hills", 0xFFD8F3DC, 0xFF52B788, 0xFF1B4332)
    land(EffectType.BG2_FOREST_JUNGLE, "Jungle canopy", 0xFF95D5B2, 0xFF2D6A4F, 0xFF081C15)
    land(EffectType.BG2_FOREST_AUTUMN, "Autumn hills", 0xFFFFD166, 0xFFCA6702, 0xFF582F0E)
    land(EffectType.BG2_FOREST_MYSTIC, "Mystic woods", 0xFF2B193D, 0xFF5A189A, 0xFF10002B)
    land(EffectType.BG2_DESERT_SAND, "Sand dunes", 0xFFFFD166, 0xFFF4A261, 0xFFE76F51)
    land(EffectType.BG2_DESERT_CANYON, "Canyon ridges", 0xFFF48C06, 0xFF9D0208, 0xFF370617)
    land(EffectType.BG2_DESERT_OASIS, "Desert oasis", 0xFF90E0EF, 0xFFF4A261, 0xFF2A9D8F)
    land(EffectType.BG2_DESERT_NIGHT, "Desert night", 0xFF0B132B, 0xFF3A506B, 0xFF1C2541)
    land(EffectType.BG2_DESERT_RED, "Red dunes", 0xFFFFBA08, 0xFFD00000, 0xFF6A040F)
    land(EffectType.BG2_MOUNTAIN_SNOW, "Snowy peaks", 0xFF90E0EF, 0xFF457B9D, 0xFF1D3557)
    land(EffectType.BG2_MOUNTAIN_DUSK, "Dusk peaks", 0xFFFF8C61, 0xFF5941A9, 0xFF141852)
    land(EffectType.BG2_MOUNTAIN_MIST, "Misty peaks", 0xFFE5E5E5, 0xFF8D99AE, 0xFF2B2D42)
    land(EffectType.BG2_MOUNTAIN_VOLCANO, "Volcano ridge", 0xFFFF7B00, 0xFF6A040F, 0xFF160B0A)
    land(EffectType.BG2_MOUNTAIN_ALPINE, "Alpine valley", 0xFFCAF0F8, 0xFF52B788, 0xFF1B4332)
    land(EffectType.BG2_GARDEN_MEADOW, "Spring meadow", 0xFF90E0EF, 0xFF70E000, 0xFF007200)
    land(EffectType.BG2_GARDEN_ROSE, "Rose garden", 0xFFFFCCD5, 0xFFFF4D6D, 0xFF800F2F)
    land(EffectType.BG2_GARDEN_LAVENDER, "Lavender field", 0xFFE0AAFF, 0xFF9D4EDD, 0xFF3C096C)
    land(EffectType.BG2_GARDEN_SUNFLOWER, "Sunflower field", 0xFF8ECAE6, 0xFFFFD166, 0xFF2D6A4F)
    land(EffectType.BG2_GARDEN_MOSS, "Mossy hills", 0xFFD8F3DC, 0xFF40916C, 0xFF1B4332)

    fun weather(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl weather atmosphere backdrop.", c1, c2, c3) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val sn = vnoise(x / 6f - sp * t * 2f, y / 6f - sp * t * 3f, 2)
        mix(mix(col("c1"), col("c2"), ny), col("c3"), sm(0.76f, 0.9f, sn))
    }
    weather(EffectType.BG2_WEATHER_RAIN, "Rainy sky", 0xFF1B263B, 0xFF415A77, 0xFFCAF0F8)
    weather(EffectType.BG2_WEATHER_SNOW, "Snowy sky", 0xFF2B2D42, 0xFF8D99AE, 0xFFFFFFFF)
    weather(EffectType.BG2_WEATHER_HAIL, "Hailstorm", 0xFF141B29, 0xFF3D5A80, 0xFFE0FBFC)
    weather(EffectType.BG2_WEATHER_SLEET, "Sleet", 0xFF1D2D44, 0xFF4A6FA5, 0xFFDBE9EE)
    weather(EffectType.BG2_WEATHER_WIND, "Windy sky", 0xFF457B9D, 0xFFA8DADC, 0xFFF1FAEE)
}

