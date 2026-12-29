package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The settings added to the fifteenth and seventeenth to nineteenth sets change the picture and keep the loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendGenCTest {
    private val frames = 12

    private fun shot(m: Effect, f: Int): IntArray {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), mods = listOf(m)),
        ))
        val b = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, d, f, frames)
        return IntArray(96 * 96).also { b.getPixels(it, 0, 96, 0, 0, 96, 96) }
    }

    /** The settings added to each effect; "col:" marks a color. */
    private val added = listOf(
        "FOLLOW_SPOTS:rainbow,shape,soft",
        "CONCERT_HAZE:from,width",
        "COLOR_CHASE:col:color,col:color2,colors,pattern",
        "MOVING_HEADS:mount,spot,width",
        "LED_CURTAIN:dot,shape",
        "FOOTLIGHTS:side",
        "BLINDERS:place,size",
        "PYRO_FLAMES:flame,width",
        "DESK_LAMP:height",
        "RING_LIGHT:radius,shape,thick",
        "BUG_ZAPPER:x,y",
        "HEAT_LAMP:size,x",
        "FLUORESCENT:height,length",
        "LEAF_SHADOWS:col:shade,soft",
        "SUN_ON_WATER:width",
        "CURTAIN_GLOW:x,y",
        "NEON_WINDOW:lean,size,x",
        "MORNING_MIST:x,y",
        "STORM_LIGHT:clouds",
        "FLASHBANG:col:color",
        "FREEZING:col:color",
        "HEALING:size",
        "WARNING_BEACON:beams,x,y",
        "DEPTH_QUEUE:horizon",
        "PYRAMID_STACK:gap,mirror",
        "ARMY_RANKS:gap,horizon",
        "CHORUS_LINE:mirror",
        "CROWD_SEA:mirror,size",
        "ORBIT_COPIES:angle",
        "CAROUSEL_COPIES:size",
        "TUNNEL_COPIES:size",
        "DOMINO_ROW:side",
        "FLOCK_COPIES:side",
        "GALAXY_COPIES:size,tilt",
        "WAVE_GRID:dir,horizon",
        "STADIUM_WAVE:order,size",
        "HELIX_COPIES:coil,strands",
        "COPY_RAIN:slant,tumble",
        "FLOATING_COPIES:dir",
        "CONGA_LINE:gap,side",
        "TOTEM_STACK:mirror",
        "INFINITE_MIRRORS:axis",
        "CLONE_BURST:size,twist",
        "FERRIS_WHEEL:size",
        "STARBURST_COPIES:size,twist",
        "HEX_COPIES:dir,gap",
        "CHECKER_COPIES:dir",
        "DEPTH_SCATTER:dir",
        "HYPER_FLYBY:dir,swirl",
        "FORMATION_MORPH:set",
        "ECHO_LADDER:side",
        "TIME_RING:tilt",
        "SHADOW_CLONES:mirror",
        "RAINBOW_COPIES:lift,wave",
        "SNAKE_CHAIN:gap",
        "COPY_FLOOR:flat",
        "CIRCLE_DANCE:tilt",
        "CITY_SKYLINE:density,lit",
        "CITY_NIGHTS:col:moon,moonx,size",
        "NEON_STREET:col:sky,col:sky2,count",
        "HIGHWAY:col:road,size",
        "STREET_CROSSING:col:road,col:sky,col:sky2,size",
        "ELEVATED_TRAIN:cars,dir",
        "ROOFTOPS:count",
        "RAINY_DOWNTOWN:col:rain,col:sky,col:sky2,slant",
        "SUBWAY_RIDE:col:light,windows",
        "CITY_FLYOVER:col:street,parks",
        "SKYSCRAPER_CLIMB:cols",
        "CYBER_CITY:col:sky,col:sky2,col:sun,col:sun2,size",
        "SUBURB:col:grass,col:sky,col:sky2",
        "CONSTRUCTION_SITE:col:sky,col:sky2",
        "SUNSET_CITY:birds,col:mid,col:sky,col:sky2,col:sun",
        "BILLBOARDS:rows",
        "BRIDGE_CROSSING:col:sky,col:sky2,col:water",
        "OLD_TOWN:col:roof,col:sky,col:sky2",
        "OFFICE_WINDOWS:lit",
        "TAXI_RIDE:col:sky,col:sky2",
        "FLYING_CARS:col:sky,col:sky2",
        "ROLLING_HILLS:trees",
        "MOUNTAIN_RANGE:snow",
        "DESERT_DUNES:cacti,col:sky,col:sky2",
        "BEACH_SHORE:col:sky,col:sky2,col:water,horizon,palms",
        "MEADOW:col:grass,col:sky,col:sky2",
        "SNOWY_PEAKS:col:sky,col:sky2,horizon",
        "VOLCANO:col:lava,col:sky,col:sky2",
        "WATERFALL:col:pool,col:sky,col:sky2,col:water,x",
        "RIVER_FLOW:col:grass,col:water",
        "FARM_FIELDS:col:barn,col:sky,col:sky2",
        "ISLAND:col:sky,col:sky2,col:water,x",
        "JUNGLE:col:leaf,col:sky,col:sky2",
        "AUTUMN_PARK:col:path,col:sky,col:sky2",
        "NIGHT_LAKE:col:sky,col:sky2,col:water,x",
        "ICEBERGS:col:sky,col:sky2,col:water",
        "SAVANNA:col:grass,col:sky,col:sky2",
        "WIND_FARM:col:hill,col:hill2,col:sky,col:sky2",
        "TRAIN_WINDOW:col:hill,col:hill2,col:sky,col:sky2",
        "CLOUD_SEA:col:sky,col:sky2",
        "RINGED_PLANET:stars,x,y",
        "SOLAR_SYSTEM:col:sun,stars,x,y",
        "MOON_SURFACE:col:earth,col:ground,stars",
        "ASTEROID_BELT:stars",
        "SPACE_DEBRIS:stars",
        "GAS_GIANT:stars",
        "PLANET_RISE:stars",
        "NEBULA:stars",
        "SPACE_STATION:col:hull,stars,x,y",
        "WARP_SPEED:x,y",
        "COMET_FLYBY:dir,stars",
        "ACCRETION_DISK:stars,x,y",
        "BINARY_STARS:stars,tilt,x,y",
        "ROCKET_FLYBY:stars",
        "UFO_FLYBY:stars",
        "ALIEN_PLANET:col:plant,col:plant2,col:sky,col:sky2",
        "PULSAR:stars,tilt,x,y",
        "SPIRAL_GALAXY:stars,tilt,twist,x,y",
        "SMOKE_PLUME:height",
        "CAMPFIRE:col:glowc,col:inner,col:outer",
        "CHIMNEY_SMOKE:rise",
        "SMOKE_SCREEN:place",
        "EXHAUST_PUFFS:rise",
        "FIRE_WALL:col:inner,col:outer",
        "FIREBALL_ORBIT:col:inner,col:outer",
        "GROUND_FIRES:col:inner,col:outer",
        "WELD_SPARKS:gravity",
        "EMBER_STORM:col:a,col:b,dir",
        "STEAM_VENTS:col:steam",
        "TORCHES:col:inner,col:outer,y",
        "INFERNO:col:back,col:inner,col:outer,col:sky,col:sky2",
        "FIRE_TORNADO:col:inner,col:outer",
        "FLAME_CIRCLE:col:inner,col:outer",
        "CANDLES:col:inner,col:outer,col:wax",
        "EXPLOSION:col:core,col:fire,col:smoke",
        "FLYING_DEBRIS:size",
        "GLASS_BURST:size",
        "PAPER_STORM:col:paper,dir",
        "LEAF_STORM:col:c,size",
        "TORNADO:col:dust",
        "HOT_AIR_BALLOONS:dir",
        "FREIGHT_TRAIN:dir",
        "SKY_LANTERNS:col:lantern,col:sky,col:sky2",
        "FLOATING_SHAPES:shape",
        "TOY_BLOCKS:side",
        "BOUNCING_BALLS:col:color,colors",
        "METEOR_SHOWER:col:trail,dir,slant",
        "SCRAP_WHIRL:size",
        "SPOT_STAGE:lamp",
        "SPOT_CROSS:sweep",
        "SPOT_RGB:col:a,col:b,col:c",
        "SPOT_CHASE:dir",
        "SPOT_SEARCH:range",
        "SPOT_SNAP:flash",
        "SPOT_SHADOW:side",
        "SPOT_UPLIGHTS:fan",
        "SPOT_BACK:spread",
        "SPOT_COLOR_WASH:col:color,rainbow",
        "SPOT_PIN:aim",
        "SPOT_BALLROOM:size",
        "SPOT_CASCADE:order",
        "SPOT_GELS:hue",
        "SPOT_RING:size",
        "SPOT_SPIRAL:dir,turns",
        "SPOT_SIDE:height",
        "SPOT_MOONBEAM:side",
        "SPOT_STAR_ENTRANCE:size",
        "SPOT_BOUNCE:height",
        "SPOT_CURTAIN:slant",
        "SPOT_BEAM_FAN:spread",
        "SPOT_ZOOM:tight",
        "LASER_FAN:from",
        "LASER_TUNNEL:angle",
        "LASER_SHEET:spread",
        "LASER_CONE:size",
        "LASER_WAVES:waves",
        "LASER_SPIRAL:hole",
        "LASER_STARBURST:hole",
        "LASER_CROSSFIRE:sweep",
        "LASER_HEIST:move",
        "LASER_SCISSORS:from",
        "LASER_BODY_SCAN:dir",
        "LASER_SIGHT:size",
        "LASER_SIGHTS:size",
        "LASER_RAIN:length",
        "LASER_RINGS:tilt",
        "LASER_CAGE:size",
        "LASER_PYRAMID:sides",
        "LASER_HARP:wobble",
        "LASER_BOUNCE:margin",
        "LASER_FIGURE:angle",
        "LASER_HALO:dash,tilt",
        "LASER_CUTTER:height",
        "LASER_FLOOR:place",
        "LASER_STARS:size",
        "LASER_LIQUID_SKY:waves",
        "LASER_STROBE:from",
        "LASER_WEB:size",
        "LASER_CROWN:fan",
        "LASER_TRACER:trail",
    ) + CamLooks.TYPES.map { "${it.name}:exposure,warmth,color,grainSize" }

    /** The effect as added, and under each mode of its other choices and switches (some settings only count in one). */
    private fun bases(type: EffectType, key: String): List<Effect> {
        val plain = Effect.create(type)
        val modes = EffectSpecs.spec(type).params.filter { it.key != key && (it.options.isNotEmpty() || it.key == "rainbow") }
        // the grain has a size once there is some
        if (key == "grainSize") return listOf(plain.copy(params = plain.params + ("grain" to 1f)))
        return listOf(plain) + modes.flatMap { p ->
            val values = if (p.options.isNotEmpty()) p.options.indices.map { it.toFloat() } else listOf(0f, 1f)
            values.map { plain.copy(params = plain.params + (p.key to it)) }
        }
    }

    private fun changes(base: Effect, key: String): List<Effect> {
        if (key.startsWith("col:")) return listOf(base.copy(colors = base.colors + (key.removePrefix("col:") to 0xFF12D36B.toInt())))
        val p = EffectSpecs.spec(base.type).param(key)!!
        val values = if (p.options.isNotEmpty()) p.options.indices.map { it.toFloat() } else listOf(p.max, p.min, (p.min + p.max) / 2f)
        return values.filter { it != p.default }.map { base.copy(params = base.params + (key to it)) }
    }

    @Test fun everyAddedSettingChangesThePicture() {
        val dead = mutableListOf<String>()
        for (row in added) {
            val (name, keys) = row.split(":", limit = 2)
            val type = EffectType.valueOf(name)
            for (key in keys.split(",")) {
                // black & white has no color to boost
                if (key == "color" && CamLooks.LOOKS[type]?.mono == true) continue
                val seen = bases(type, key).any { base ->
                    changes(base, key).any { m -> intArrayOf(1, 5, 9).any { f -> !shot(base, f).contentEquals(shot(m, f)) } }
                }
                if (!seen) dead += "$name.$key"
            }
        }
        assertTrue("no visible change: $dead", dead.isEmpty())
    }

    /** The choices that got more options: each one looks unlike those before it at some frame. */
    @Test fun addedOptionsDiffer() {
        val choices = listOf(
            EffectType.SPOT_WATCHTOWER to "from", EffectType.SPOT_SWEEP to "dir", EffectType.LASER_BLAST to "dir",
            EffectType.SNAKE_CHAIN to "path", EffectType.COPY_WALL to "side", EffectType.TUMBLE_COPIES to "dir",
            EffectType.FRIDGE_LIGHT to "side", EffectType.AQUARIUM_GLOW to "side", EffectType.DESK_LAMP to "side",
            EffectType.LED_CURTAIN to "pattern",
        )
        val same = mutableListOf<String>()
        for ((type, key) in choices) {
            val shots = EffectSpecs.spec(type).param(key)!!.options.indices.map { v ->
                val m = Effect.create(type).let { it.copy(params = it.params + (key to v.toFloat())) }
                intArrayOf(1, 3, 5, 9).flatMap { f -> shot(m, f).asList() }
            }
            for (a in shots.indices) for (b in a + 1 until shots.size) if (shots[a] == shots[b]) same += "$type.$key $a=$b"
        }
        assertTrue("options look alike: $same", same.isEmpty())
    }

    @Test fun changedSettingsStillLoop() {
        val broken = mutableListOf<String>()
        for (row in added) {
            val (name, keys) = row.split(":", limit = 2)
            val type = EffectType.valueOf(name)
            var m = Effect.create(type)
            for (key in keys.split(",")) m = changes(m, key).firstOrNull() ?: m
            val a = shot(m, 0); val b = shot(m, frames)
            // (a whole loop later may round a pixel differently)
            val off = a.indices.count { i -> (0..24 step 8).any { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) > 8 } }
            if (off > a.size / 100 && !LoopSeam.closes(m, 0.4f)) broken += "$name ($off)"
        }
        assertTrue("does not loop: $broken", broken.isEmpty())
    }
}
