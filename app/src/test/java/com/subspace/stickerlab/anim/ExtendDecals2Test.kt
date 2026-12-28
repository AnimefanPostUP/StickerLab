package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The added settings of the decals and memes each change the picture, and the loop still repeats with them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendDecals2Test {
    private fun shot(type: EffectType, params: Map<String, Float>, frame: Int): Bitmap {
        val m = Effect.create(type).copy(params = params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(m)),
        ))
        return FrameRenderer(128, allowGpu = false).render(ImageSource { null }, d, frame, 8)
    }

    /**
     * One line per effect: its name, then the settings to try one at a time, each as key=value.
     * Settings before a "|" are set in both pictures (what the tried ones need to show).
     */
    private val cases = """
        HEART_ORBIT speed=-1 item=2 tilt=40 flat=0.8
        STAR_ORBIT speed=-1 item=2 points=8 tilt=40 flat=0.8
        FIRE_RING item=2 tall=2 flat=0.7
        ELECTRIC_RING jag=3 rings=3
        RAINBOW_RING bands=3 gap=2 tilt=40
        COMET_ORBIT speed=-1 count=3 tail=2 item=2 tilt=40 flat=0.9
        SAKURA_PETALS item=2 wind=1 shape=1 shape=2
        FEATHERS item=2 swing=3
        RISING_BUBBLES item=2 rise=2 spread=2
        CONFETTI_BURST angle=30 spread=2 power=2 item=2 shape=1 shape=2 colors=1
        GEM_ORBIT speed=-1 item=2 colors=1 tilt=40 flat=0.9
        MAGIC_CIRCLE speed=-1 sides=5 flat=0.8
        GROUND_SHADOW flat=0.6 shift=0.8
        STAR_SHOWER slant=-1 tail=2 item=2
        ZAP_SPARKS item=2 dist=1.6
        FLOWER_RING speed=-1 item=2 colors=1 colors=2
        WIND_SWIRLS side=1 item=2
        SOUND_WAVES angle=60 sweep=200 reach=2
        SPOTLIGHT_BEAM width=2
        CHAT_MESSAGE tail=1
        WOODEN_SIGN post=0
        ROAD_SIGN post=0
        STOP_SIGN post=0 sides=5
        DIRECTION_SIGN post=0 tilt=30
        LOWER_THIRD side=1 place=1
        RPG_DIALOG place=1
        THOUGHT_DOTS count=5 gap=2
        MARQUEE_TICKER dir=1 place=1 place=2
        LETTER_TILES jumble=1 gap=1.6
        CIRCLE_STAMP shape=1 stars=0
        REJECTED_X angle=45 thick=2
        DISCOUNT_TAG points=8 tilt=30
        SHIELD_BADGE emblem=1 emblem=2 emblem=3
        RANK_CHEVRONS dir=1 gap=2
        LAUREL_WREATH leaves=5 item=2
        THUMBS_UP dir=1
        CERT_SEAL speed=-1 points=12 tails=0
        GREEN_CHECK mark=1 mark=2
        NUMBER_STAR points=9 inner=0.85
        HEX_BADGE sides=4 tilt=30
        PIXEL_HEARTS gap=2
        PROGRESS_RING turn=1 start=30 label=0
        LOADING_BAR style=1 style=2
        CHECKPOINT_FLAG cols=10 rows=7 amp=3 side=1
        POWER_ORB symbol=1 symbol=2 symbol=3
        GAME_OVER band=2
        EQUALIZER_BARS segments=12 grow=1 grow=2 tall=2
        FORCE_FIELD cell=2 waves=3
        STAR_COLLECT corner=1 corner=2 corner=3
        DOODLE_HEARTS spread=1.6
        SQUIGGLES item=2 waves=7 spread=1.6
        DOODLE_SPIRAL speed=-1 coils=5 wind=1
        DOODLE_FLOWERS petals=3 spread=1.6
        DOODLE_SUN speed=-1 face=0 tail=2.5
        DOODLE_BOLT dist=1.6 tilt=45
        HIGHLIGHTER angle=30
        CROSS_OUT angle=30
        EXCLAIM_MARKS count=4 mark=1
        CUT_LINE speed=-1 shape=1 dash=2.5
        PAINT_SPLAT points=16 drops=20 fling=1.6
        CORNER_BRACKETS arm=2 style=1
        TINY_BIRD face=1 note=0
        LANDING_BUTTERFLY range=1.8 flap=2
        SNAIL speed=-1
        LADYBUG speed=-1 spots=0 spots=3 dist=1.4
        HONEYBEES trail=15 range=1.6
        GOLDFISH speed=-1 count=4 range=1.5
        CAT_PAWS beans=1 beans=2
        DUCKLINGS speed=-1 gap=1.6
        MUSHROOMS dots=0 tall=2
        GRASS_TUFT thick=3 lean=1 edge=1
        SUNFLOWER petals=8 tall=1.5
        VINES sides=1 sides=2 curl=3
        CLOUD_SEAT shadow=0
        MOON_STARS count=8 points=7
        PAW_PRINTS dir=1 stride=2
        SUN_BUDDY speed=-1 points=6 tail=2
        BALLOON_STRING count=4 shape=1
        COFFEE_CUP wisps=5 rise=2
        ICE_CREAM scoops=3 cherry=0
        DONUT speed=-1 sprinkles=40
        MAGIC_WAND sparks=24 spread=2 lean=30
        GIFT_BOX bow=0 high=3
        UMBRELLA drops=40 tilt=30
        BOBA_TEA pearls=18
        DUMBBELL plates=1 plates=3 lift=2
        MAGNIFIER_GLASS range=2
        GLOW_STICKS colors=1 swing=2.5
        PEACE_SIGN speed=-1
        YIN_YANG speed=-1
        INFINITY_SIGN speed=-1 count=4 tilt=45
        MAP_PIN drop=2
        BIG_NOTE note=1 note=2
        BOLT_ICON tilt=40 glow=0
        BROKEN_HEART apart=3
        HAZARD_SIGN mark=1 mark=2
        EYE_ICON count=2
        BULLSEYE rings=9
        SPIDER_WEB bottom=1 spokes=10 rings=9
        REINDEER_ANTLERS gap=2 bell_on=0
        XMAS_LIGHTS sag=2.5 colors=1
        HOLLY size=1 | berries=0 berries=5
        ORNAMENT cord=2 deco=1 deco=2
        EASTER_EGG stripes=0 stripes=3 dots=2
        HEART_GARLAND sag=2.5 shape=1 shape=2 item=2
        BIRTHDAY_CAKE lit=0
        PARTY_BLOWER side=1 angle=45 reach=2
        FLAG_BUNTING sag=2.5 shape=1 shape=2 colors=1
        FIREWORK_POP rays=30 gravity=3
        NEW_YEAR_GLASSES tilt=25
        SNOW_CAP flakes=50
        PAPER_LANTERN cord=2 glow=0
        ANGEL_HALO tilt=30 flat=0.5
        DEVIL_HORNS gap=1.8 tall=2
        CROWN tilt=25 jewels=0
        STINK_LINES amp=3 tall=2 way=1
        BUZZING_FLIES range=1.8 item=2.5 trail=0
        TEAR_STREAMS arc=2 drops=20 item=2.5
        IDEA_BULB rays=14
        RAIN_CLOUD drops=50 slant=1
        HEAD_FIRE tongues=12 tall=2
        MIND_BLOWN puffs=20 fan=1.8
        HYPNO_EYES coils=5
        THOUGHT_BUBBLE side=1
        ELECTROCUTED bolts=12 jag=3 negative=0
        DUST_PUFFS side=1 side=2 count=14 reach=2
        WANTED margin=1.8
        BREAKING_NEWS place=1
        LOADING_SPINNER speed=-2 spokes=7 size=0.7 style=1
        CENSOR_BAR tall=2.5 shape=1 label=1
        PIXEL_CENSOR size=1 block=1 | shape=1 tall=1.5
        STARBURST_BADGE speed=-1 points=8 inner=0.5
        SECURITY_CAM tint=1 tint=2 tint=3 lines=0
        SAD_MODE drops=140 slant=-4
        PARTY_MODE lights=8 place=1 place=2
        NUKED puffs=20
        ERROR_POPUP layout=1 item=1.6
        ACHIEVEMENT place=1
        CHART_UP points=25 jitter=0.8 grid=0
    """.trimIndent().lines().map { line ->
        val words = line.trim().split(' ')
        fun pairs(l: List<String>) = l.map { it.substringBefore('=') to it.substringAfter('=').toFloat() }
        val bar = words.indexOf("|")
        val base = if (bar < 0) emptyList() else pairs(words.subList(1, bar))
        Triple(EffectType.valueOf(words[0]), base.toMap(), pairs(words.drop(if (bar < 0) 1 else bar + 1)))
    }

    @Test fun eachNewSettingChangesThePicture() {
        val same = mutableListOf<String>()
        for ((type, base, changes) in cases) {
            val plain = HashMap<Int, Bitmap>()
            for ((key, v) in changes) {
                if (EffectSpecs.spec(type).param(key) == null) { same += "$type has no $key"; continue }
                // some settings only show at some moments of the loop
                val differs = (0 until 8).any { f -> !plain.getOrPut(f) { shot(type, base, f) }.sameAs(shot(type, base + (key to v), f)) }
                if (!differs) same += "$type $key=$v"
            }
        }
        assertTrue("no change: $same", same.isEmpty())
    }

    /** The share of pixels that differ clearly between two pictures. */
    private fun apart(a: Bitmap, b: Bitmap): Float {
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            if ((0..3).any { abs(((p ushr (it * 8)) and 255) - ((q ushr (it * 8)) and 255)) > 24 }) n++
        }
        return n / (a.width * a.height).toFloat()
    }

    @Test fun loopsStillRepeatWithThem() {
        val broken = mutableListOf<String>()
        for ((type, base, changes) in cases) {
            // all the new settings at once (of a choice tried twice, the last one)
            val params = base + changes.toMap()
            val d = apart(shot(type, params, 0), shot(type, params, 8))
            if (d > 0.015f && !LoopSeam.closes(Effect.create(type).let { it.copy(params = it.params + params) }, 0.3f)) broken += "$type $d"
        }
        assertTrue("loop does not repeat: $broken", broken.isEmpty())
    }
}
