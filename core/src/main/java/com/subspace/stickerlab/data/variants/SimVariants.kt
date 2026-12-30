package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Effects worked out from one moment to the next (ext/SimFx.kt). */
internal val simVariants: List<FxFamily> = listOf(
    family(
        SIM_WATER,
        v("Dripping tap", SIM_WATER, "source" to 1, "count" to 2, "speed" to 3, "size" to 0.4f),
        v("Heavy rain", SIM_WATER, "count" to 22, "size" to 0.1f, "calm" to 0.5f),
        v("Pool", SIM_WATER, "source" to 5, "count" to 1, "edge" to 1, "speed" to 3, "area" to 1.2f),
        v("Swell", SIM_WATER, "source" to 3, "count" to 3, "size" to 1, "amount" to 0.9f, "calm" to 0),
        v("Crossing waves", SIM_WATER, "source" to 4, "count" to 8, "size" to 0.2f),
        v("Closing in", SIM_WATER, "source" to 2, "count" to 5, "speed" to 3),
        v("Wading through", SIM_WATER, "fill" to 1, "source" to 6, "push" to 1, "area" to 1.25f),
    ),
    family(
        SIM_LENS,
        v("Wavy glass", SIM_LENS, "source" to 4, "count" to 1, "speed" to 1, "size" to 1, "calm" to 0, "light" to 0.8f, "amount" to 0.8f),
        v("Single drop", SIM_LENS, "source" to 1, "count" to 1, "size" to 0.8f, "amount" to 0.9f, "tinted" to 0.1f),
        v("Tinted glass", SIM_LENS, "count" to 3, "tinted" to 0.4f, "amount" to 0.6f, colors = mapOf("tint" to 0xFFFF7AB8)),
        v("Water in its shape", SIM_LENS, "fill" to 1, "source" to 6, "push" to 1, "area" to 1.25f, "tinted" to 0.25f),
    ),
    family(
        SIM_LENS_BG,
        v("Only the wake bends", SIM_LENS_BG, "source" to 6, "push" to 1),
        v("Under water", SIM_LENS_BG, "source" to 5, "count" to 1, "size" to 0.8f, "tinted" to 0.35f, "amount" to 0.7f),
        v("Rain on the scene", SIM_LENS_BG, "count" to 20, "size" to 0.1f, "calm" to 0.5f),
        v("Heat haze", SIM_LENS_BG, "source" to 3, "angle" to -90, "count" to 8, "speed" to 3, "size" to 0.25f, "calm" to 0, "amount" to 0.35f, "light" to 0),
        v("The faster, the stronger", SIM_LENS_BG, "source" to 6, "push" to 1, "faster" to 1, "amount" to 0.8f),
        v("Shape in the water", SIM_LENS_BG, "source" to 6, "push" to 1, "shaped" to 1, "size" to 0.5f, "calm" to 0.4f, "amount" to 0.7f),
        v("Shock wave", SIM_LENS_BG, "source" to 1, "count" to 1, "speed" to 3, "size" to 0.6f, "amount" to 1, "react" to 0),
    ),
    family(
        SIM_WAVES,
        v("Rain rings", SIM_WAVES, "style" to 1, "count" to 8, "bands" to 4, colors = mapOf("deep" to 0x00000000)),
        v("Black & white waves", SIM_WAVES, "style" to 2, "source" to 4, "count" to 6, "calm" to 0, "bands" to 2, colors = mapOf("deep" to 0xFF000000, "crest" to 0xFFFFFFFF)),
        v("Neon crests", SIM_WAVES, "style" to 3, "source" to 1, "count" to 5, colors = mapOf("deep" to 0x00000000, "crest" to 0xFFFF2BD6, "foamC" to 0xFF2BE8FF)),
        v("Lava", SIM_WAVES, "source" to 5, "count" to 1, "size" to 0.7f, colors = mapOf("deep" to 0xFF4A0A05, "crest" to 0xFFFF5A14, "foamC" to 0xFFFFE27A)),
        v("Contour map", SIM_WAVES, "style" to 1, "size" to 0.8f, "bands" to 9, "foam" to 0.2f, colors = mapOf("deep" to 0xFF10212E, "crest" to 0xFF3FA9C9, "foamC" to 0xFFFFFFFF)),
        v("Shore", SIM_WAVES, "source" to 3, "angle" to 90, "count" to 4, "foam" to 1, "calm" to 0.1f),
        v("Window to the sea", SIM_WAVES, "fill" to 1, "source" to 0, "count" to 3, "area" to 1.25f),
    ),
    family(
        CHANGE_GLOW,
        v("Lit pixels", CHANGE_GLOW, "squares" to 40, "glow" to 0.1f, "trail" to 0.55f),
        v("Glowing edges", CHANGE_GLOW, "trail" to 0.15f, "glow" to 0.15f, "bright" to 0.8f),
        v("Heat trail", CHANGE_GLOW, "trail" to 0.9f, "own" to 0, colors = mapOf("hot" to 0xFFFFF2B0, "cold" to 0xFFFF3D0A)),
        v("In its own colors", CHANGE_GLOW, "own" to 1, "trail" to 0.7f, "glow" to 0.6f),
    ),
    family(
        CHANGE_GLOW_BG,
        v("Pixel wall", CHANGE_GLOW_BG, "squares" to 32, "glow" to 0.1f, "trail" to 0.6f),
        v("Motion detector", CHANGE_GLOW_BG, "squares" to 64, "glow" to 0, "trail" to 0.45f, "bright" to 1, "own" to 0, colors = mapOf("hot" to 0xFF9CFF6B, "cold" to 0xFF0E8F2C)),
        v("Embers", CHANGE_GLOW_BG, "trail" to 0.9f, "own" to 0, colors = mapOf("hot" to 0xFFFFF2B0, "cold" to 0xFFFF3D0A)),
        v("Light of its own", CHANGE_GLOW_BG, "own" to 1, "trail" to 0.7f, "glow" to 0.8f),
    ),
    family(
        SIM_SMOKE,
        v("Candle smoke", SIM_SMOKE, "source" to 0, "width" to 0.1f, "length" to 0.9f, "curl" to 0.35f, "spread" to 0),
        v("Smoke aura", SIM_SMOKE, "source" to 2, "spread" to 0.7f, "length" to 0.3f, colors = mapOf("color" to 0xFF5A2BA8, "fresh" to 0xFFE08BFF)),
        v("Smoke signals", SIM_SMOKE, "source" to 0, "width" to 0.5f, "puffs" to 3, "thick" to 0.7f),
        v("Burning", SIM_SMOKE, "length" to 0.45f, "speed" to 4, "thick" to 0.7f, "curl" to 0.7f, colors = mapOf("color" to 0xFF3A1C18, "fresh" to 0xFFFFA62B)),
        v("Ink in water", SIM_SMOKE, "source" to 0, "angle" to 90, "speed" to 1, "curl" to 0.9f, "curlSize" to 0.7f, "thick" to 0.8f, colors = mapOf("color" to 0xFF1B2A78, "fresh" to 0xFF0A0F2E)),
        v("Poison", SIM_SMOKE, "source" to 3, "speed" to 1, "curl" to 0.8f, "thick" to 0.4f, colors = mapOf("color" to 0xFF3E8F1F, "fresh" to 0xFFC9FF4D)),
    ),
    family(
        SIM_INK,
        v("Dalmatian", SIM_INK, "pattern" to 2, "size" to 0.6f, "moves" to 4),
        v("Hypnotic", SIM_INK, "moves" to 1, "speed" to 2, "size" to 0.25f),
        v("Ink spots", SIM_INK, "pattern" to 1, "moves" to 3),
        v("Zebra", SIM_INK, "size" to 0.7f, "moves" to 0),
        v("Coral", SIM_INK, "size" to 0.3f, "soft" to 0.6f, colors = mapOf("dark" to 0xFF7A1030, "bright" to 0xFFFFB39A)),
    ),
    // ---- backgrounds, moved by the elements ----
    family(
        SIM_WAVES_BG,
        v("Speed waves", SIM_WAVES_BG, "source" to 6, "push" to 1, "faster" to 1),
        v("Shape waves", SIM_WAVES_BG, "source" to 6, "push" to 1, "shaped" to 1, "size" to 0.2f, "calm" to 0.5f),
        v("Shape echoes", SIM_WAVES_BG, "style" to 3, "source" to 6, "push" to 1, "shaped" to 1, "echoes" to 6, "size" to 0.2f, "calm" to 0.5f, colors = mapOf("deep" to 0xFF0A0A1E, "crest" to 0xFFB030FF, "foamC" to 0xFF5CF2FF)),
        v("Speed lines", SIM_WAVES_BG, "style" to 1, "source" to 6, "push" to 1, "faster" to 1, "bands" to 8, colors = mapOf("deep" to 0xFF0A0A1E)),
        v("Only the wake", SIM_WAVES_BG, "source" to 6, "push" to 0.8f, "calm" to 0.15f),
        v("Pool floor", SIM_WAVES_BG, "style" to 4, "push" to 1, "count" to 8, "size" to 0.2f, "edge" to 1, "area" to 1, "calm" to 0.1f, colors = mapOf("deep" to 0xFF1593B5, "crest" to 0xFF45C9DA)),
        v("Neon wake", SIM_WAVES_BG, "style" to 1, "source" to 6, "bands" to 6, "push" to 1, colors = mapOf("deep" to 0xFF0A0B1E, "crest" to 0xFFFF2BD6, "foamC" to 0xFF2BE8FF)),
        v("Black & white wake", SIM_WAVES_BG, "style" to 2, "bands" to 3, "count" to 2, colors = mapOf("deep" to 0xFF000000, "crest" to 0xFFFFFFFF)),
        v("Rainy lake", SIM_WAVES_BG, "count" to 20, "size" to 0.1f, colors = mapOf("deep" to 0xFF26343F, "crest" to 0xFF6E8794)),
        v("Lava sea", SIM_WAVES_BG, "size" to 0.7f, "count" to 4, colors = mapOf("deep" to 0xFF4A0A05, "crest" to 0xFFFF5A14, "foamC" to 0xFFFFE27A)),
    ),
    family(
        SIM_SMOKE_BG,
        v("Dust trail", SIM_SMOKE_BG, "source" to 5, "speed" to 1, "length" to 0.5f, "thick" to 0.7f, "curl" to 0.4f, colors = mapOf("color" to 0xFFB79A72, "fresh" to 0xFFE6CFA6)),
        v("Rising smoke", SIM_SMOKE_BG, "source" to 1, "speed" to 2, "length" to 0.8f, "width" to 1),
        v("Magic trail", SIM_SMOKE_BG, "source" to 5, "speed" to 1, "thick" to 0.8f, "length" to 0.7f, "curl" to 0.7f, colors = mapOf("color" to 0xFF5A2BE0, "fresh" to 0xFF7DF3FF)),
        v("Poison fog", SIM_SMOKE_BG, "thick" to 0.7f, colors = mapOf("color" to 0xFF2F6E18, "fresh" to 0xFFB6F03C)),
        v("Night mist", SIM_SMOKE_BG, "thick" to 0.35f, "push" to 1, colors = mapOf("color" to 0xFF5B6FA8, "fresh" to 0xFFA9B9E8)),
    ),
    family(
        SIM_INK_BG,
        v("Dragged stripes", SIM_INK_BG, "moves" to 5, "push" to 1),
        v("Moved spots", SIM_INK_BG, "pattern" to 1, "moves" to 5, "push" to 1, "size" to 0.25f),
        v("Fine stripes", SIM_INK_BG, "size" to 0.1f, "push" to 0.8f),
        v("Soft camouflage", SIM_INK_BG, "size" to 0.9f, "soft" to 0.3f, colors = mapOf("dark" to 0xFF3C4A2B, "bright" to 0xFF9AA66B)),
        v("Candy stripes", SIM_INK_BG, "moves" to 1, "soft" to 0.2f, colors = mapOf("dark" to 0xFFFF5FA2, "bright" to 0xFFFFE9F3)),
    ),
)
