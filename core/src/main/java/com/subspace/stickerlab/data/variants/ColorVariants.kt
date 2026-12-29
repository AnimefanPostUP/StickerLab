package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Color shifts, recolors and photo / film / camera looks. */
internal val colorVariants: List<FxFamily> by lazy { colorShiftVariants + recolorVariants + filterVariants + cameraVariants }

private val colorShiftVariants: List<FxFamily> get() = listOf(
    family(
        HUE_CYCLE,
        v("Ping-pong", HUE_PINGPONG),
        v("Jump on beat", HUE_STROBE_SYNC),
        v("Complement flip", COMPLEMENT_FLIP),
        v("Triad snap", TRIAD_ROTATE),
        v("Tetrad flashes", TETRAD_POP),
        v("Analogous drift", ANALOGOUS_DRIFT),
        v("One hue swings", HUE_FREEZE_BAND),
        v("Mirrored hues", HUE_MIRROR),
    ),
    family(
        HUE_WAVE,
        v("Color rings", HUE_WAVE, "shape" to 1),
        v("Rings", HUE_RIPPLE),
        v("Rows", HUE_BY_ROW),
        v("Scan bar", HUE_SCAN_BAR),
        v("Color wheel", HUE_AROUND),
        v("Checker", HUE_CHECKER),
        v("Patches", HUE_CELLS),
        v("Fine waves", HUE_WAVE, "length" to 0.12f, "amount" to 140),
    ),
    family(
        RAINBOW,
        v("By brightness", LUMA_RAINBOW),
        v("Contour stripes", CONTOUR_RAINBOW),
        v("Rainbow steps", RAINBOW_POSTERIZE),
        v("Bullseye", HUE_BY_DISTANCE),
        v("Wide soft", RAINBOW, "width" to 1f, "amount" to 0.5f),
        v("Tight stripes", RAINBOW, "width" to 0.05f, "amount" to 0.85f),
    ),
    family(
        TINT_PULSE,
        v("Steady tint", TINT_PULSE, "speed" to 0, "amount" to 0.5f),
        v("Cold to warm mood", MOOD_SWING),
        v("Nausea", NAUSEA_TINT),
        v("Fever dream", FEVER_DREAM),
    ),
    family(
        STROBE,
        v("Random strobe", STROBE, "random" to 1, "speed" to 8),
        v("Black strobe", STROBE, colors = mapOf("color" to 0xFF000000)),
        v("Inverting stutter", ALT_FRAME_INVERT),
        v("Flashbulb", FLASHBULB_FADE),
    ),
    family(
        SAT_PULSE,
        v("Gray breath", GRAY_BREATH),
        v("Color band", SAT_WAVE_V),
        v("Gray to normal", SAT_PULSE, "from" to 0f, "to" to 1f, "speed" to 1),
    ),
    family(
        TEMP_SWEEP,
        v("Kelvin dial", COLOR_TEMP_DIAL),
        v("Warm / cool split", WARM_COOL_SPLIT),
    ),
    family(
        DAY_NIGHT,
        v("Dusk", DUSK_DIM),
        v("Dawn", DAWN_BRIGHTEN),
        v("Eclipse", ECLIPSE_TINT),
    ),
    family(
        CHANNEL_SWAP,
        v("Rolling channels", CHANNEL_ROLL),
        v("Red and blue", CHANNEL_SWAP, "order" to 1),
        v("Cycling swaps", CHANNEL_SWAP, "speed" to 4),
    ),
    family(
        COLOR_POP,
        v("Keep reds", ISOLATE_RED),
        v("Keep blues", ISOLATE_BLUE),
        v("Keep yellows", ISOLATE_YELLOW),
        v("Keep greens", COLOR_POP, colors = mapOf("color" to 0xFF43A047)),
        v("Moving color", SPOT_COLOR_CYCLE),
        v("Muted, one vivid", MUTED_POP),
    ),
    family(
        CONTRAST_BREATH,
        v("Gamma wobble", GAMMA_WOBBLE),
        v("Black point", BLACK_POINT_SLIDE),
        v("White point", WHITE_POINT_SLIDE),
        v("Shadow lift", SHADOW_LIFT_PULSE),
        v("Highlight crush", HIGHLIGHT_CRUSH),
        v("Midtone squeeze", MIDTONE_SQUEEZE),
        v("Brightness pulse", LUMA_ONLY_PULSE),
        v("Exposure steps", EXPOSURE_STEPS),
    ),
)

private val recolorVariants: List<FxFamily> get() = listOf(
    family(
        ADJUST,
        v("Brighter", ADJUST, "brightness" to 0.2f, "contrast" to 0.1f),
        v("High contrast", ADJUST, "contrast" to 0.45f),
        v("Vivid", ADJUST, "saturation" to 0.35f, "vibrance" to 0.4f, "contrast" to 0.1f),
        v("Black & white", ADJUST, "saturation" to -1f, "contrast" to 0.2f),
        v("Warm", ADJUST, "temperature" to 0.45f),
        v("Cool", ADJUST, "temperature" to -0.45f),
        v("Faded", ADJUST, "contrast" to -0.3f, "saturation" to -0.25f, "brightness" to 0.08f),
    ),
    family(
        COLOR_KEY,
        v("Green screen", COLOR_KEY, "tolerance" to 0.35f, "contiguous" to 0, colors = mapOf("color" to 0xFF00FF00)),
        v("Black background", COLOR_KEY, colors = mapOf("color" to 0xFF000000)),
        v("Keep only that color", COLOR_KEY, "invert" to 1, "contiguous" to 0),
    ),
    family(
        CURVES,
        v("S curve", CURVES, "mn" to 4, "mx2" to 0.25f, "my2" to 0.15f, "mx3" to 0.75f, "my3" to 0.85f),
        v("Lifted shadows", CURVES, "mn" to 3, "my0" to 0.15f, "mx2" to 0.5f, "my2" to 0.55f),
        v("Negative", CURVES, "my0" to 1f, "my1" to 0f),
    ),
    family(
        POSTERIZE,
        v("Few steps", POSTERIZE, "levels" to 2),
        v("Brightness steps", VALUE_QUANTIZE),
        v("Two colors", THRESHOLD),
        v("Three tones", THREE_TONE_POSTER),
        v("Five tones", FIVE_TONE_POSTER),
        v("Closing palette", PALETTE_FADE_LOCK),
    ),
    family(
        HUE_STEPS,
        v("Marker hues", HUE_QUANTIZE),
        v("Candy colors", CANDY_COLORS),
    ),
    family(
        GRADIENT_MAP,
        v("Duotone", DUOTONE),
        v("Heat map", HEAT_MAP),
        v("Sunset", SUNSET_RAMP),
        v("Ocean", OCEAN_RAMP),
        v("Forest", FOREST_RAMP),
        v("Candy", CANDY_RAMP),
        v("Ember", EMBER_RAMP),
        v("Ice", ICE_RAMP),
        v("Toxic", TOXIC_RAMP),
        v("Vampire", VAMPIRE_RAMP),
        v("Gold & silver", GOLD_SILVER_RAMP),
        v("Rotating stops", ROTATING_RAMP),
        v("Liquid bands", RAMP_CYCLE_FAST),
        v("Warm / cool by place", RAMP_BY_POSITION),
    ),
    family(
        SPLIT_TONE,
        v("Shadows only", DARK_ONLY_TINT),
        v("Highlights only", LIGHT_ONLY_TINT),
        v("Film opening", COLD_OPEN),
        v("Warm memory", WARM_MEMORY),
        v("Neon noir", NEON_NOIR),
    ),
    family(
        SKY_SWAP,
        v("Night sky", SKY_SWAP, "target" to 1),
        v("Autumn leaves", FOLIAGE_SWAP),
        v("Winter leaves", FOLIAGE_SWAP, "season" to 1),
    ),
    family(
        EDGE_TINT,
        v("Spectral rims", PRISM_RIM_COLORS),
        v("Flat areas", FLAT_AREA_TINT),
        v("Details pop", DETAIL_COLOR_POP),
    ),
    family(
        BLEED_RIGHT,
        v("Wicks up", BLEED_UP),
        v("Drips down", COLOR_DRIP_DOWN),
    ),
    family(
        SHARPEN,
        v("Crunchy", AUTO_SHARPEN_CRUNCH),
        v("Overcooked HDR", HDR_OVERCOOK),
        v("Strong", SHARPEN, "amount" to 1f, "radius" to 0.4f),
    ),
)

private val filterVariants: List<FxFamily> get() = listOf(
    family(
        NOISE,
        v("Color grain", NOISE, "mono" to 0),
        v("Coarse", NOISE, "size" to 0.7f, "amount" to 0.5f),
        v("Still paper grain", NOISE, "speed" to 0, "amount" to 0.25f),
        v("Low light", LOW_LIGHT_GRAIN),
        v("Hot pixels", HOT_PIXEL_FIELD),
    ),
    family(
        PHOTO_FILTER,
        v("Black & white", PHOTO_FILTER, "look" to 0),
        v("Warm", PHOTO_FILTER, "look" to 2),
        v("Vintage", PHOTO_FILTER, "look" to 4),
        v("Noir", PHOTO_FILTER, "look" to 5),
        v("Teal & orange", PHOTO_FILTER, "look" to 13),
        v("Day for night", PHOTO_FILTER, "look" to 15),
    ),
    family(
        CYANOTYPE,
        v("Developing blueprint", BLUEPRINT_FADE),
        v("Sun print with ferns", SUN_PRINT),
    ),
    family(
        TWO_STRIP,
        v("Three strip", TECHNICOLOR_3),
    ),
    family(
        KODA_MEMORY,
        v("Ektachrome blue", EKTACHROME_BLUE),
        v("Cinestill halos", CINESTILL_HALO),
        v("Expired", EXPIRED_FILM),
        v("Stock swapping", FILM_STOCK_SWAP),
    ),
    family(
        CROSS_PROCESS,
        v("Bleach bypass", BLEACH_BYPASS),
        v("Redscale", REDSCALE_FILM),
        v("Negative", NEGATIVE_FILM),
    ),
    family(
        POLAROID_FADE,
        v("Instax", INSTAX_SNAP),
        v("Developing", PHOTO_DEVELOP),
    ),
    family(
        LOMO_BURN,
        v("Holga leak", HOLGA_LEAK),
    ),
    family(
        SUPER8_HOME,
        v("16mm newsreel", NEWSREEL_16),
    ),
    family(
        MATTE_FADE,
        v("Sun bleached", SUN_BLEACHED),
        v("Faded postcard", FADED_POSTCARD),
    ),
    family(
        DREAMY_HAZE,
        v("Pastel dream", DREAMSCAPE_PASTEL),
        v("Candy shop", CANDY_SHOP_GRADE),
        v("Storybook", PASTEL_STORYBOOK),
    ),
    family(
        GOLDEN_HOUR,
        v("Cozy lamp", COZY_LAMP),
        v("From the right", GOLDEN_HOUR, "angle" to -30),
    ),
    family(
        MOONLIGHT,
        v("Midnight blue", MIDNIGHT_WASH),
        v("Neon city night", NIGHT_CITY),
    ),
    family(
        TEAL_ORANGE_BLOCK,
        v("Apocalypse", APOCALYPSE_ORANGE),
        v("Nuclear winter", NUCLEAR_WINTER),
        v("Horror green", HORROR_GREEN),
        v("Giallo red", GIALLO_RED),
        v("Bleach noir", BLEACH_NOIR),
        v("Gritty street", GRITTY_STREET),
    ),
    family(
        ANIME_SKY_GRADE,
        v("Summer meadow", SUMMER_MEADOW_GRADE),
        v("Arctic", ARCTIC_CLEAN),
        v("Desert mirage", DESERT_MIRAGE),
        v("Overcast", OVERCAST_MOOD),
    ),
    family(
        FLASH_FALLOFF,
        v("Red eyes", RED_EYE_FLASH),
        v("2004 compact", CCD_COMPACT),
    ),
    family(
        TIMELAPSE_FLICKER,
        v("Exposure bracket", BURST_TINT),
    ),
    family(
        BEAUTY_SMOOTH,
        v("Fake portrait mode", PORTRAIT_MODE_FAKE),
        v("Night mode mush", NIGHT_MODE_MUSH),
    ),
)

private val cameraVariants: List<FxFamily> get() = listOf(
    family(
        CAM_VIVID,
        v("Warm", CAM_VIVID_WARM),
        v("Cool", CAM_VIVID_COOL),
        v("Crisp", CAM_CRISP),
        v("Food", CAM_TASTY),
        v("Sunny", CAM_SUNNY),
        v("Chilly", CAM_CHILLY),
    ),
    family(
        CAM_DRAMATIC,
        v("Warm", CAM_DRAMATIC_WARM),
        v("Cool", CAM_DRAMATIC_COOL),
        v("Moody", CAM_MOODY),
        v("Night out", CAM_NIGHT_OUT),
    ),
    family(
        CAM_MONO,
        v("Silvertone", CAM_SILVERTONE),
        v("Charcoal", CAM_CHARCOAL),
        v("Espresso", CAM_ESPRESSO),
    ),
    family(
        CAM_PASTEL,
        v("Rosy", CAM_ROSY),
        v("Peachy", CAM_PEACHY),
        v("Mint", CAM_MINT),
        v("Lavender", CAM_LAVENDER),
        v("Soft glow", CAM_SOFT_GLOW),
        v("Muted", CAM_MUTED),
    ),
    family(
        CAM_PORTRAIT_FILM,
        v("Slide film", CAM_SLIDE_FILM),
        v("Instant print", CAM_INSTANT),
        v("70s", CAM_SEVENTIES),
    ),
    family(
        CAM_FOREST,
        v("Desert", CAM_DESERT),
        v("Ocean", CAM_OCEAN),
    ),
)
