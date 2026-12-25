package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.ModType.*
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Things falling, floating, sparkling; weather and the scenes laid over the frame. */
internal val particleVariants: List<FxFamily> = listOf(
    family(
        CONFETTI,
        v("Dots", CONFETTI, "shape" to 1),
        v("Stars", CONFETTI, "shape" to 2, "size" to 0.45),
        v("Hearts", CONFETTI, "shape" to 3, "size" to 0.45, colors = mapOf("color" to 0xFFFF4D8D)),
        v("Mixed shapes", CONFETTI, "shape" to 7, "count" to 70),
        v("Gold", CONFETTI, "count" to 80, colors = mapOf("color" to 0xFFFFC94A)),
        v("Rising", CONFETTI, "dir" to 1, "shape" to 7),
        v("Burst", CONFETTI_BURST),
        v("Cannons", CONFETTI_CANNONS),
        v("Party poppers", PARTY_POPPERS),
        v("Streamers", STREAMERS),
        v("Glitter bomb", GLITTER_BOMB),
    ),
    family(
        GLITTER_RAIN,
        v("Stars", GLITTER_RAIN, "shape" to 1, "size" to 0.35),
        v("Sparkle snow", GLITTER_RAIN, "shape" to 4, "size" to 0.4, colors = mapOf("color" to 0xFFBFE8FF)),
        v("Pink hearts", GLITTER_RAIN, "shape" to 3, "size" to 0.45, colors = mapOf("color" to 0xFFFF5C9A)),
        v("Silver dust", GLITTER_RAIN, "count" to 200, "size" to 0.15, colors = mapOf("color" to 0xFFD8E0EA)),
        v("Fairy dust", FAIRY_DUST),
        v("Sparks cascade", SPARKS_CASCADE),
    ),
    family(
        BALLOONS,
        v("Hearts", BALLOONS, "shape" to 1, colors = mapOf("color" to 0xFFE8305A)),
        v("Stars", BALLOONS, "shape" to 2, colors = mapOf("color" to 0xFFFFC94A)),
        v("Big bunch", BALLOONS, "count" to 24, "size" to 0.5),
    ),
    family(
        FIREWORKS,
        v("Star sparks", FIREWORKS, "shape" to 1, "size" to 0.6),
        v("Heart sparks", FIREWORKS, "shape" to 2, "sparks" to 24, colors = mapOf("color" to 0xFFFF4D8D)),
        v("Streaks", FIREWORKS, "shape" to 3, "sparks" to 36, "size" to 0.7),
        v("Gold show", FIREWORKS, "count" to 10, "sparks" to 30, colors = mapOf("color" to 0xFFFFC94A)),
        v("Single pop", FIREWORK_POP),
    ),
    family(
        BUBBLES,
        v("Fizz", BUBBLES, "count" to 45, "size" to 0.1, "speed" to 2),
        v("Big slow", BUBBLES, "count" to 6, "size" to 1.0),
        v("Rising from it", RISING_BUBBLES),
        v("Foam", SOAP_FOAM),
    ),
    family(
        WEATHER,
        v("Leaves", WEATHER, "kind" to 1, "wind" to 0.5),
        v("Petals", WEATHER, "kind" to 2),
        v("Hearts", WEATHER, "kind" to 5, "size" to 0.5),
        v("Stars", WEATHER, "kind" to 6, "size" to 0.5),
        v("Snowflakes", WEATHER, "kind" to 7, "size" to 0.7),
        v("Rain drops", WEATHER, "kind" to 8, "count" to 120, "speed" to 3),
        v("Ash", WEATHER, "kind" to 9, colors = mapOf("color" to 0xFF888888)),
        v("Falling ash & haze", ASH_FALL),
        v("Blizzard", BLIZZARD),
        v("Sleet", SLEET),
        v("Hail", HAILSTORM),
        v("Frost crystals", FROST_CRYSTALS),
        v("Cherry blossoms", BLOSSOM_FALL),
        v("Sakura petals", SAKURA_PETALS),
        v("Autumn leaves", AUTUMN_DRIFT),
    ),
    family(
        RAIN,
        v("Drizzle", RAIN, "count" to 60, "length" to 0.12, "thickness" to 0.1, "angle" to 4),
        v("Storm", RAIN, "count" to 220, "angle" to 28, "length" to 0.6, "speed" to 4),
        v("Teardrops", RAIN, "shape" to 2, "thickness" to 0.6, "count" to 50),
        v("Downpour", DOWNPOUR),
        v("Monsoon", MONSOON_STREAKS),
        v("Sunshower", SUN_SHOWER),
    ),
    family(
        FEATHERS,
        v("Flock shed", FEATHERS, "count" to 10),
        v("Drifting white", FALLING_FEATHERS),
        v("Pillow fight", FEATHER_FIGHT),
    ),
    family(
        WINDY_DAY,
        v("Paper storm", PAPER_STORM),
        v("Tumbleweed", TUMBLEWEED),
    ),
    family(
        LEAF_STORM,
        v("Swirling leaves", LEAF_SWIRL),
    ),
    family(
        SHOOTING_STARS,
        v("Many", SHOOTING_STARS, "count" to 10, "speed" to 2),
        v("Meteor shower", METEOR_SHOWER),
        v("Wishing stars", WISH_STARS),
        v("Star streaks", STAR_SHOWER),
        v("Comet pair", COMET_PAIR),
    ),
    family(
        AURORA_SKY,
        v("Ribbons on top", AURORA_CURTAINS),
        v("Pink & blue", AURORA_SKY, colors = mapOf("a" to 0xFFFF5CB8, "b" to 0xFF45B0FF)),
    ),
    family(
        STARFIELD,
        v("Fly through", STARFIELD, "motion" to 1, "count" to 160),
        v("Drifting", STARFIELD, "motion" to 2),
        v("Night sky", STARFIELD, "count" to 200, colors = mapOf("sky" to 0xFF0B1030)),
    ),
    family(
        FIREFLIES,
        v("Swarm at dusk", LIGHTNING_BUGS),
        v("Neon dust", NEON_DUST),
        v("Spores", SPORE_CLOUD),
        v("Pink glow", FIREFLIES, "count" to 30, "size" to 0.5, colors = mapOf("color" to 0xFFFF7AD0)),
    ),
    family(
        DUST_MOTES,
        v("Thick dust", DUST_MOTES, "count" to 250, "size" to 0.4),
        v("Pollen", POLLEN_HAZE),
        v("Cool specks", DUST_MOTES, "size" to 0.5, colors = mapOf("color" to 0xFFBFDcFF)),
    ),
    family(
        EMBERS,
        v("Ember storm", EMBER_STORM),
        v("Blue embers", EMBERS, "count" to 60, colors = mapOf("hot" to 0xFF9FE8FF, "cool" to 0xFF2A40FF)),
    ),
    family(
        MONEY_RAIN,
        v("Coins", COIN_SHOWER),
        v("Gems", GEM_RAIN),
        v("Candy", CANDY_RAIN),
        v("Popcorn", POPCORN),
    ),
    family(
        BIRDS_FLYING,
        v("Murmuration", MURMURATION),
        v("Bats", BAT_COLONY),
    ),
    family(
        PAPER_PLANES,
        v("Squadron", PLANE_SQUADRON),
    ),
    family(
        CODE_RAIN,
        v("Dense", DIGITAL_RAIN_HEAVY),
        v("Red alert", CODE_RAIN, "count" to 40, "speed" to 2, colors = mapOf("color" to 0xFFFF3040)),
    ),
    family(
        SKY_LANTERNS,
        v("Lantern festival", LANTERN_SKY),
    ),
    family(
        FOG,
        v("Ground mist", FOG, "ground" to 1.0, "amount" to 0.8),
        v("Rolling fog", FOG_BANK),
        v("Fog banks", FOG_ROLLING),
        v("Stage smoke", STAGE_SMOKE_FLOOR),
        v("Smoke screen", SMOKE_SCREEN),
    ),
    family(
        FIRE_WALL,
        v("Inferno", INFERNO),
    ),
    family(
        FIRE_RING,
        v("On the ground", FLAME_CIRCLE),
    ),
    family(
        RAINBOW_ARC,
        v("After the rain", RAINBOW_AFTER),
    ),
    family(
        BUZZING_FLIES,
        v("Honeybees", HONEYBEES),
        v("Moths", MOTH_SWARM),
        v("Street lamp moths", STREETLIGHT_MOTHS),
    ),
    family(
        BUTTERFLIES,
        v("Dragonflies", DRAGONFLIES),
        v("Many", BUTTERFLIES, "count" to 10),
    ),
    family(
        FLAG_BUNTING,
        v("Heart garland", HEART_GARLAND),
        v("String lights", XMAS_LIGHTS),
        v("Fairy lights", FAIRY_STRING),
    ),
    family(
        CITY_SKYLINE,
        v("At night", CITY_NIGHTS),
        v("Sunset", SUNSET_CITY),
    ),
    family(
        MOUNTAIN_RANGE,
        v("Snowy peaks", SNOWY_PEAKS),
    ),
    family(
        RINGED_PLANET,
        v("Gas giant", GAS_GIANT),
        v("Planet rise", PLANET_RISE),
    ),
    family(
        MOON_ORBITS,
        v("Satellites", SATELLITES),
        v("Satellite rings", SAT_RING),
    ),
    family(
        SPINNING_COINS,
        v("Coin row", PLATFORM_COINS),
    ),
    family(
        BOUNCING_BALLS,
        v("Tapioca pearls", PEARL_POUR),
    ),
)
