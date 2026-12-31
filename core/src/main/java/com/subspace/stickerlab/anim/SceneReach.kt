package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.EffectType

/**
 * How a scene drawn in the scene (not "Camera static") grows past the frame when the camera looks
 * further than it ([EffectContext.view]). Scenes not listed here repeat in frame-sized tiles
 * (overlays) or stay as they are.
 */
enum class SceneReach {
    /** Land and city: copies to the sides, every second one mirrored (they join without a step); sky above and ground below go on in their colour. */
    SIDEWAYS,
    /** Seen from above (or all over): mirrored copies to the sides and up and down. */
    ALL_ROUND,
    /** One subject (a planet, a station): drawn once, its sky goes on around it. */
    ONCE,
    /** A picture on a plain backdrop: drawn once, the backdrop's colour goes on around it. */
    BACKDROP,
    /** Things scattered in a sky: the sky is painted once across everything, the things repeat (not mirrored). */
    SCATTERED;

    companion object {
        fun of(t: EffectType): SceneReach? = BY_TYPE[t]

        /**
         * Effects made of single things, which repeat only when asked
         * ([com.subspace.stickerlab.data.Effect.repeat]). Weather and the like (rain, snow,
         * confetti) always covers all the camera sees.
         */
        fun hasElements(t: EffectType): Boolean = t in ELEMENTS

        private val ELEMENTS = setOf(
            EffectType.STARFIELD, EffectType.BALLOONS, EffectType.PAPER_PLANES, EffectType.SHOOTING_STARS, EffectType.METEOR_STRIKE,
            EffectType.TUMBLEWEED, EffectType.JELLYFISH, EffectType.BIRDS_FLYING, EffectType.FISH_SCHOOL, EffectType.PARTY_POPPERS,
            EffectType.FIREWORKS, EffectType.DRIFTING_CLOUDS, EffectType.FLYING_DEBRIS, EffectType.RUBBLE_FALL, EffectType.GLASS_BURST,
            EffectType.PAPER_STORM, EffectType.FLOATING_CRATES, EffectType.FLYING_BOOKS, EffectType.TORNADO, EffectType.CARS_PASSING,
            EffectType.PLANES_FLYBY, EffectType.HOT_AIR_BALLOONS, EffectType.SHIPS_SAILING, EffectType.FREIGHT_TRAIN,
            EffectType.HELICOPTERS, EffectType.KITES, EffectType.FLOATING_ISLANDS, EffectType.GEARS, EffectType.SKY_LANTERNS,
            EffectType.FLOATING_SHAPES, EffectType.LOWPOLY_ROCKS, EffectType.TOY_BLOCKS, EffectType.SPINNING_COINS,
            EffectType.BOUNCING_BALLS, EffectType.ASTEROID_BELT, EffectType.SPACE_DEBRIS, EffectType.COMET_FLYBY,
            EffectType.ROCKET_FLYBY, EffectType.UFO_FLYBY, EffectType.METEOR_SHOWER, EffectType.WARP_SPEED, EffectType.POPCORN,
            EffectType.CANDLES, EffectType.GROUND_FIRES, EffectType.STEAM_VENTS,
        )

        /**
         * Overlays that draw all the camera sees ([com.subspace.stickerlab.anim.EffectContext.view])
         * by themselves, so they are never repeated in tiles: speed lines stay one set of lines,
         * the word wallpaper's rows go on, the blob (bigger than the frame) is there whole, fog, sand
         * and sunlit rain are one picture.
         */
        fun drawsWholeView(t: EffectType): Boolean = t == EffectType.SPEED_LINES || t == EffectType.WORD_WALLPAPER || t == EffectType.BLOB_BACKDROP ||
            t in PatternMakers.TYPES || t == EffectType.FOG || t == EffectType.SUN_SHOWER || t == EffectType.SANDSTORM

        /** While a [SCATTERED] scene is drawn: [WIDE_SKY] for the first copy, [NO_SKY] for the others; else 0. */
        val skyPass = ThreadLocal<Int>()
        const val WIDE_SKY = 1
        const val NO_SKY = 2

        private val BY_TYPE: Map<EffectType, SceneReach> = buildMap {
            for (t in listOf(
                EffectType.CITY_SKYLINE, EffectType.CITY_NIGHTS, EffectType.NEON_STREET, EffectType.HIGHWAY, EffectType.STREET_CROSSING,
                EffectType.ELEVATED_TRAIN, EffectType.ROOFTOPS, EffectType.RAINY_DOWNTOWN, EffectType.SUBWAY_RIDE, EffectType.CYBER_CITY,
                EffectType.SUBURB, EffectType.HARBOR, EffectType.CONSTRUCTION_SITE, EffectType.SUNSET_CITY, EffectType.BRIDGE_CROSSING,
                EffectType.OLD_TOWN, EffectType.TAXI_RIDE, EffectType.FLYING_CARS,
                EffectType.ROLLING_HILLS, EffectType.MOUNTAIN_RANGE, EffectType.PINE_FOREST, EffectType.DESERT_DUNES, EffectType.OCEAN_WAVES,
                EffectType.BEACH_SHORE, EffectType.MEADOW, EffectType.SNOWY_PEAKS, EffectType.VOLCANO, EffectType.WATERFALL,
                EffectType.FARM_FIELDS, EffectType.ISLAND, EffectType.CANYON, EffectType.AUTUMN_PARK, EffectType.NIGHT_LAKE, EffectType.ICEBERGS,
                EffectType.SAVANNA, EffectType.WIND_FARM, EffectType.TRAIN_WINDOW, EffectType.CLOUD_SEA,
                EffectType.MOON_SURFACE, EffectType.ALIEN_PLANET, EffectType.FIRE_WALL, EffectType.INFERNO,
                // things along a band or the ground
                EffectType.SHIPS_SAILING, EffectType.CARS_PASSING, EffectType.FREIGHT_TRAIN, EffectType.POPCORN, EffectType.AURORA_SKY,
                EffectType.CANDLES, EffectType.GROUND_FIRES, EffectType.FOG_BANK, EffectType.SMOKE_SCREEN, EffectType.STEAM_VENTS,
                EffectType.STUDIO_BACKDROP,
            )) put(t, SIDEWAYS)
            for (t in listOf(EffectType.CITY_FLYOVER, EffectType.RIVER_FLOW, EffectType.JUNGLE)) put(t, ALL_ROUND)
            for (t in listOf(
                EffectType.NEBULA, EffectType.ASTEROID_BELT, EffectType.SPACE_DEBRIS, EffectType.COMET_FLYBY, EffectType.UFO_FLYBY,
                EffectType.ROCKET_FLYBY, EffectType.METEOR_SHOWER, EffectType.SKY_LANTERNS, EffectType.FLOATING_ISLANDS,
            )) put(t, SCATTERED)
            for (t in listOf(EffectType.RIDGELINES, EffectType.STRING_ART)) put(t, BACKDROP)
            for (t in listOf(
                EffectType.RINGED_PLANET, EffectType.SOLAR_SYSTEM, EffectType.GAS_GIANT, EffectType.PLANET_RISE, EffectType.SPACE_STATION,
                EffectType.ACCRETION_DISK, EffectType.BINARY_STARS, EffectType.PULSAR, EffectType.SPIRAL_GALAXY,
            )) put(t, ONCE)
        }

        /** The colour of most of the row [y] of the scene [draw] draws (between [left] and [right]): stars, rain or snow in it do not count. */
        fun rowColor(left: Float, right: Float, y: Float, draw: (Canvas) -> Unit): Int {
            val n = 64
            val row = Bitmap.createBitmap(n, 1, Bitmap.Config.ARGB_8888)
            val c = Canvas(row)
            c.scale(n / (right - left).coerceAtLeast(1f), 1f)
            c.translate(-left, -y)
            draw(c)
            val px = IntArray(n)
            row.getPixels(px, 0, n, 0, 0, n, 1)
            row.recycle()
            fun mid(shift: Int) = IntArray(n) { (px[it] ushr shift) and 255 }.also { it.sort() }[n / 2]
            return Color.argb(mid(24), mid(16), mid(8), mid(0))
        }
    }
}
