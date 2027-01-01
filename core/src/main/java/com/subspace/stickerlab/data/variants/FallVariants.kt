package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

private val LAVA = mapOf("deep" to 0xFFB3200A, "light" to 0xFFFF8A1E, "foamC" to 0xFFFFE27A, "rock" to 0xFF2C2326)
private val HONEY = mapOf("deep" to 0xFFC46A00, "light" to 0xFFFFB92E, "foamC" to 0xFFFFF3C4, "rock" to 0xFF6B4A2B)
private val SLIME = mapOf("deep" to 0xFF2E9E1F, "light" to 0xFFA6F03C, "foamC" to 0xFFF0FFD0, "rock" to 0xFF3C4438)
private val NEON = mapOf("deep" to 0xFF7A2BFF, "light" to 0xFF19D3FF, "foamC" to 0xFFFFD6FF, "rock" to 0xFF2A2145)

/** Waterfalls that are simulated (ext/FallFx.kt). */
internal val fallVariants: List<FxFamily> = listOf(
    family(
        SIM_FALL_ON,
        v("Under the shower", SIM_FALL_ON, "width" to 0.9f, "water" to 0.3f, "splash" to 0.8f, "mist" to 0.6f),
        v("Thin stream onto it", SIM_FALL_ON, "width" to 0.05f, "water" to 0.6f),
        v("Honey over it", SIM_FALL_ON, "width" to 0.25f, "thick" to 0.7f, "splash" to 0f, "mist" to 0f, "wild" to 0f, "speed" to 1, "look" to 3, "front" to 0.35f, "water" to 0.8f, colors = HONEY),
        v("Slimed", SIM_FALL_ON, "width" to 0.6f, "thick" to 0.55f, "splash" to 0.2f, "mist" to 0f, "speed" to 1, "look" to 3, "front" to 0.45f, "water" to 0.9f, colors = SLIME),
        v("Cartoon bucket", SIM_FALL_ON, "width" to 0.5f, "look" to 1, "water" to 0.8f, "splash" to 0.8f, "mist" to 0f),
    ),
    family(
        SIM_FALL_POUR,
        v("Tap", SIM_FALL_POUR, "width" to 0.05f, "wild" to 0f, "water" to 0.7f),
        v("Lava drips out", SIM_FALL_POUR, "thick" to 0.5f, "splash" to 0f, "mist" to 0f, "look" to 3, "speed" to 1, "water" to 0.8f, colors = LAVA),
        v("Pours into a pool", SIM_FALL_POUR, "pool" to 0.25f, "mist" to 0.7f, "width" to 0.8f),
        v("Light pours out", SIM_FALL_POUR, "look" to 2, "width" to 0.9f, "water" to 0.6f, "mist" to 0f, colors = NEON),
    ),
    family(
        SIM_FALL_CURTAIN,
        v("Lava sheet", SIM_FALL_CURTAIN, "look" to 3, "thick" to 0.35f, "speed" to 1, "water" to 1f, "mist" to 0f, colors = LAVA),
        v("Water over ledges", SIM_FALL_CURTAIN, "ground" to 3, "stones" to 3, "water" to 0.6f),
        v("Cartoon curtain", SIM_FALL_CURTAIN, "look" to 1, "water" to 0.6f),
    ),
    family(
        SIM_FALL_BG,
        v("Thundering falls", SIM_FALL_BG, "water" to 1f, "speed" to 4, "mist" to 1f, "wild" to 0.7f, "pool" to 0.2f),
        v("Cartoon falls", SIM_FALL_BG, "look" to 1, "mist" to 0.1f, "water" to 0.6f),
        v("Lava falls", SIM_FALL_BG, "look" to 3, "thick" to 0.35f, "speed" to 1, "mist" to 0f, "splash" to 0.2f, "water" to 0.8f, colors = LAVA),
        v("Neon falls", SIM_FALL_BG, "look" to 2, "water" to 0.4f, "mist" to 0.2f, colors = NEON),
        v("Single great fall", SIM_FALL_BG, "from" to 1, "width" to 0.45f, "mist" to 0.9f, "water" to 0.8f),
    ),
    family(
        SIM_FALL_STEPS_BG,
        v("Ledges to and fro", SIM_FALL_STEPS_BG, "ground" to 3, "stones" to 4, "width" to 0.1f),
        v("Many small steps", SIM_FALL_STEPS_BG, "stones" to 6, "width" to 0.7f, "splash" to 0.3f),
        v("Chocolate fountain", SIM_FALL_STEPS_BG, "stones" to 4, "width" to 0.2f, "thick" to 0.3f, "look" to 3, "splash" to 0f, "mist" to 0f, "wild" to 0f, "water" to 0.9f, colors = mapOf("deep" to 0xFF3B1A0C, "light" to 0xFF8A4A24, "foamC" to 0xFFFFE2C4, "rock" to 0xFFC9CDD6)),
        v("Lava steps", SIM_FALL_STEPS_BG, "thick" to 0.3f, "look" to 3, "speed" to 1, "splash" to 0.1f, "mist" to 0f, "water" to 0.8f, colors = LAVA),
    ),
    family(
        SIM_FALL_ROCKS_BG,
        v("One great rock", SIM_FALL_ROCKS_BG, "stones" to 1, "from" to 1, "width" to 0.5f),
        v("Rapids", SIM_FALL_ROCKS_BG, "stones" to 10, "speed" to 4, "wild" to 0.7f, "foam" to 0.9f),
        v("Cartoon stones", SIM_FALL_ROCKS_BG, "look" to 1, "stones" to 5, "mist" to 0f),
    ),
    family(
        SIM_FALL_THIN_BG,
        v("Veil of threads", SIM_FALL_THIN_BG, "streams" to 12, "width" to 0.25f, "water" to 0.35f, "speed" to 1),
        v("Two falls", SIM_FALL_THIN_BG, "streams" to 2, "width" to 0.4f, "water" to 0.8f),
        v("Glowing threads", SIM_FALL_THIN_BG, "streams" to 7, "width" to 0.15f, "look" to 2, "mist" to 0.2f, "pool" to 0f, colors = NEON),
    ),
    family(
        SIM_FALL_SPOUT_BG,
        v("Fire hose", SIM_FALL_SPOUT_BG, "x" to 1f, "width" to 0.1f, "speed" to 4, "water" to 0.9f, "wild" to 0.6f),
        v("Spout onto stones", SIM_FALL_SPOUT_BG, "ground" to 2, "stones" to 4),
        v("Cartoon spout", SIM_FALL_SPOUT_BG, "look" to 1, "mist" to 0f, "width" to 0.6f),
    ),
)
