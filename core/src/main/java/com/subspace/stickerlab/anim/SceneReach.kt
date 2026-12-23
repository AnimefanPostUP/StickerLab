package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.ModType

/**
 * How a scene drawn in the scene (not "Camera static") grows past the frame when the camera looks
 * further than it ([ModContext.view]). Scenes not listed here repeat in frame-sized tiles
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
        fun of(t: ModType): SceneReach? = BY_TYPE[t]

        /**
         * Effects made of single things, which repeat only when asked
         * ([com.subspace.stickerlab.data.VisualMod.repeat]). Weather and the like (rain, snow,
         * confetti) always covers all the camera sees.
         */
        fun hasElements(t: ModType): Boolean = t in ELEMENTS

        /** Weather that draws one picture across all of [ModContext.view] itself, instead of being repeated in tiles. */
        fun drawsWholeView(t: ModType): Boolean = t == ModType.FOG || t == ModType.SUN_SHOWER || t == ModType.SANDSTORM

        private val ELEMENTS = setOf(
            ModType.STARFIELD, ModType.BALLOONS, ModType.PAPER_PLANES, ModType.SHOOTING_STARS, ModType.METEOR_STRIKE,
            ModType.TUMBLEWEED, ModType.JELLYFISH, ModType.BIRDS_FLYING, ModType.FISH_SCHOOL, ModType.PARTY_POPPERS,
            ModType.FIREWORKS, ModType.DRIFTING_CLOUDS, ModType.FLYING_DEBRIS, ModType.RUBBLE_FALL, ModType.GLASS_BURST,
            ModType.PAPER_STORM, ModType.FLOATING_CRATES, ModType.FLYING_BOOKS, ModType.TORNADO, ModType.CARS_PASSING,
            ModType.PLANES_FLYBY, ModType.HOT_AIR_BALLOONS, ModType.SHIPS_SAILING, ModType.FREIGHT_TRAIN,
            ModType.HELICOPTERS, ModType.KITES, ModType.FLOATING_ISLANDS, ModType.GEARS, ModType.SKY_LANTERNS,
            ModType.FLOATING_SHAPES, ModType.LOWPOLY_ROCKS, ModType.TOY_BLOCKS, ModType.SPINNING_COINS,
            ModType.BOUNCING_BALLS, ModType.ASTEROID_BELT, ModType.SPACE_DEBRIS, ModType.COMET_FLYBY,
            ModType.ROCKET_FLYBY, ModType.UFO_FLYBY, ModType.METEOR_SHOWER, ModType.WARP_SPEED, ModType.POPCORN,
            ModType.CANDLES, ModType.GROUND_FIRES, ModType.STEAM_VENTS,
        )

        /**
         * Overlays that draw all the camera sees ([com.subspace.stickerlab.anim.ModContext.view])
         * by themselves, so they are never repeated in tiles: speed lines stay one set of lines,
         * the word wallpaper's rows go on, the blob (bigger than the frame) is there whole.
         */
        fun drawsWholeView(t: ModType): Boolean = t == ModType.SPEED_LINES || t == ModType.WORD_WALLPAPER || t == ModType.BLOB_BACKDROP

        /** While a [SCATTERED] scene is drawn: [WIDE_SKY] for the first copy, [NO_SKY] for the others; else 0. */
        val skyPass = ThreadLocal<Int>()
        const val WIDE_SKY = 1
        const val NO_SKY = 2

        private val BY_TYPE: Map<ModType, SceneReach> = buildMap {
            for (t in listOf(
                ModType.CITY_SKYLINE, ModType.CITY_NIGHTS, ModType.NEON_STREET, ModType.HIGHWAY, ModType.STREET_CROSSING,
                ModType.ELEVATED_TRAIN, ModType.ROOFTOPS, ModType.RAINY_DOWNTOWN, ModType.SUBWAY_RIDE, ModType.CYBER_CITY,
                ModType.SUBURB, ModType.HARBOR, ModType.CONSTRUCTION_SITE, ModType.SUNSET_CITY, ModType.BRIDGE_CROSSING,
                ModType.OLD_TOWN, ModType.TAXI_RIDE, ModType.FLYING_CARS,
                ModType.ROLLING_HILLS, ModType.MOUNTAIN_RANGE, ModType.PINE_FOREST, ModType.DESERT_DUNES, ModType.OCEAN_WAVES,
                ModType.BEACH_SHORE, ModType.MEADOW, ModType.SNOWY_PEAKS, ModType.VOLCANO, ModType.WATERFALL,
                ModType.FARM_FIELDS, ModType.ISLAND, ModType.CANYON, ModType.AUTUMN_PARK, ModType.NIGHT_LAKE, ModType.ICEBERGS,
                ModType.SAVANNA, ModType.WIND_FARM, ModType.TRAIN_WINDOW, ModType.CLOUD_SEA,
                ModType.MOON_SURFACE, ModType.ALIEN_PLANET, ModType.FIRE_WALL, ModType.INFERNO,
                // things along a band or the ground
                ModType.SHIPS_SAILING, ModType.CARS_PASSING, ModType.FREIGHT_TRAIN, ModType.POPCORN, ModType.AURORA_SKY,
                ModType.CANDLES, ModType.GROUND_FIRES, ModType.FOG_BANK, ModType.SMOKE_SCREEN, ModType.STEAM_VENTS,
                ModType.STUDIO_BACKDROP,
            )) put(t, SIDEWAYS)
            for (t in listOf(ModType.CITY_FLYOVER, ModType.RIVER_FLOW, ModType.JUNGLE)) put(t, ALL_ROUND)
            for (t in listOf(
                ModType.NEBULA, ModType.ASTEROID_BELT, ModType.SPACE_DEBRIS, ModType.COMET_FLYBY, ModType.UFO_FLYBY,
                ModType.ROCKET_FLYBY, ModType.METEOR_SHOWER, ModType.SKY_LANTERNS, ModType.FLOATING_ISLANDS,
            )) put(t, SCATTERED)
            for (t in listOf(ModType.RIDGELINES, ModType.STRING_ART)) put(t, BACKDROP)
            for (t in listOf(
                ModType.RINGED_PLANET, ModType.SOLAR_SYSTEM, ModType.GAS_GIANT, ModType.PLANET_RISE, ModType.SPACE_STATION,
                ModType.ACCRETION_DISK, ModType.BINARY_STARS, ModType.PULSAR, ModType.SPIRAL_GALAXY,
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
