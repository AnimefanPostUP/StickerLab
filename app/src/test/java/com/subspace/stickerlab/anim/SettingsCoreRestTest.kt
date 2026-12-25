package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The later settings of the first effect sets, of the generated sets 15, 17 and 19, the decals and
 * the text effects: each changes the picture, and the loop still closes ([SettingsCheck]).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsCoreRestTest {
    // ---- on a star, as every other settings test ---------------------------------------------------

    @Test fun lightsAndScenes() = SettingsCheck.run("""
        STUDIO_LIGHTS fill=1 rimTurn=90
        TREE_FLICKER dark=1 soft=1
        ELECTRIC_SHOCK length=0.9 size=2.5 reach=1
        POISONED size=2.5 reach=1 sat=0
        OVERHEAT from=1 from=2 from=3 from=4 blinks=3 size=2.5
        STAIRWAY_COPIES side=1 run=1.1 up=1
        SIZE_LINEUP gap=0.8 fade=0.8 move=1 move=2
        BOUNCE_HOUSE size=1.8 lean=0.8 rainbow=1
        ESCALATOR way=1 way=2 top=0.7 @fog
        HARBOR tall=1.8 size=2.5 @city @win @sail
        PINE_FOREST kind=1 size=1.8 mist=0.9 wind=1
        OCEAN_WAVES height=3 length=3 @crest
        CANYON kind=1 kind=2 tall=2.5 @sky @haze
        MOON_ORBITS tilt=60 rings=1 @color
        SATELLITES size=2.5 turn=3 @panel @body @light
        SPOT_IRIS least=0.6
        SPOT_IRIS shape=1 | turn=2
        SPOT_HELICOPTER flicker=3 wander=3 from=0.9
        SPOT_DUSTY dust=4 lamp=0.8 @dustc
        SPOT_HEARTBEAT beat=3 double=0 ring=1
        SPOT_FAILING out=0.45 lamp=0.8 least=0.6
    """)

    @Test fun thingsPassing() = SettingsCheck.run("""
        SMOKE_WAKE spread=1.6 rise=-1 @color2
        FOG_BANK size=2.5 layers=6 @color2
        COLOR_SMOKE from=1 from=2 from=3 spread=2.5 height=4
        RUBBLE_FALL ground=0.5 wind=1 @dust
        FLOATING_CRATES kind=1 kind=2 spin=2 @crate @barrel
        FLYING_BOOKS path=1 path=2 flaps=12 @color @pages
        CARS_PASSING road=0.6 lights=0 @color
        PLANES_FLYBY trail=0 | height=0.7
        PLANES_FLYBY size=3 trail=0 dir=1 dir=2 @trailc @body
        SHIPS_SAILING size=2 rock=18 @sail @hull @sea @sky
        HELICOPTERS size=3 height=0.7 beam=1
        HELICOPTERS beam=1 | @beamc
        KITES shape=1 shape=2 size=2 height=0.6 @color @bow
        FLOATING_ISLANDS size=2 bob=4 falls=0 @grass @rock @sky
        GEARS size=1.6 teeth=1 teeth=2 holes=1 @color2
        LOWPOLY_ROCKS corners=11 bob=5 @color2
        SPINNING_COINS face=1 face=2 face=3 move=1 move=2 @color2
        FALLING_FEATHERS wind=1 sway=2.5 @color2
    """)

    @Test fun decals() = SettingsCheck.run("""
        CLOWN_NOSE shape=1 shape=2 shape=3 width=1.8 gloss=0
        PAPER_CLIP count=4 length=2
        PAPER_CLIP count=4 | gap=2.5 @color2
        CUPID_ARROW tip=1 tip=2 head=2.5 flip=1 @feather
        SCROLL_BANNER height=2.5 tilt=30 @rods
        CHALKBOARD width=2 stand=1 @frame
        REACTION_PILL from=500 bounce=3 tilt=30 @edge
        POP_BUBBLE shape=1 shape=2 stay=0.3 tilt=30
        TAPE_LABEL ends=1 ends=2 pad=2.5 gloss=0.5
        CROWN_BADGE edge=1 edge=2 bounce=3 tilt=30
        PAW_STAMP count=4 kind=1 kind=2 kind=3
        WIFI_BARS kind=1 tilt=30 @off
        TYPING_CURSOR cursor=1 cursor=2 cursor=3 blinks=3 back=1 tilt=30
        ROBOT_CHECK spin=1 tilt=30 @box @ink
        DOWNLOAD_ICON way=1 tilt=30 @back
        LIKE_COUNTER from=50 icon=1 icon=2 tilt=30 @back
        SUBSCRIBE_BUTTON round=0.9 hand=1 tilt=30 @ink @done
        KEY_PICKUP head=1 head=2 angle=60 @glint
        TALLY_MARKS lean=0.4 gap=2 tilt=30 @cross
        X_MARKS_SPOT mark=1 mark=2 mark=3 big=2.5 mirror=1
        DOODLE_CLOUD under=1 under=2 under=3 tilt=30 @fill
        DOODLE_CLOUD under=1 | @drops
        SNAIL shell=1 shell=2 shell=3 trail=1
        SNAIL trail=1 | @slime
        FROG_PEEK mouth=1 mouth=2 crown=1 tilt=30 @iris
    """)

    @Test fun icons() = SettingsCheck.run("""
        PHOTO_CAMERA flash=2.5 burst=3 tilt=30 @lens @light
        BOOK_STACK thick=2 messy=3 @color @pages
        CARTOON_BOMB face=1 face=2 face=3 blast=2.5 tilt=30 @boom @core
        BOUQUET count=12 bloom=2 tilt=30 @stem
        ALARM_CLOCK marks=1 hands=1 hands=2 tilt=30 @face @ink
        YIN_YANG dots=2 glow=1 tilt=30
        YIN_YANG glow=1 | @glowc
        HASHTAG side=1 sign=2 tilt=30 @edge
        DIAMOND_ICON cut=1 cut=2 glints=3 tilt=30 @glint
        MOON_ICON phase=1.2 face=0 zs=3 tilt=30 @zc
        ANCHOR_ICON swing=50 drop=3 rope=1 @line
        LOCK_ICON shape=1 shape=2 hole=1 hole=2 open=1 tilt=30 @shackle
        WITCH_HAT height=1.8 brim=0.5 deco=1 deco=2 @buckle
        LEPRECHAUN_HAT height=1.8 leaf=1 leaf=2 leafSize=2.5 @buckle @clover
    """)

    // ---- on a star with a rainbow over it: these look at the picture's own colors ----------------------

    @Test fun colorsAndFilters() = onRainbow("""
        INK_WASH lines=2 washes=3
        FELT fiber=5 stitch=1 @felt
        FELT stitch=1 | @thread
        ENAMEL_PIN fewer=1.4 glitter=1 @glint
        WET_GLOSS light=60 shine=2 dir=1
        LAVA_ROCK bright=3 @hot @crust
        HUE_CYCLE offset=90 way=1
        HUE_CYCLE way=1 | range=170
        STROBE speed=1 | length=1.7 flash=1
        INVERT_FLASH share=0.2 kind=1
        PATTERN turn=60 stretch=4
        POSTERIZE bias=0.8 by=1
        GRADIENT_MAP midAt=0.2 repeats=4
        DEEP_FRY warm=3 steps=0.4
        VAPORWAVE palette=1 palette=2 palette=3 palette=4 spacing=3
        JPEG grid=1 dirt=1
        NOISE amount=1 | stretch=10 @tint
        NOISE amount=1 stretch=10 | angle=60
        GLARE mode=3 | rays=2 rays=7 core=4
        PHOTO_FILTER contrast=0.8 fade=1
        PHOTO_FILTER look=9 | contrast=0.8 fade=1
        THRESHOLD by=1 by=2 by=3 @mid
        THRESHOLD @mid | band=0.7
        THRESHOLD dither=1 | by=1 @mid
        LED bright=0.5 @on
        SCREEN corners=1
        SCREEN kind=1 | glow=2.5
        SCREEN speed=1 | bar=3
        SCREEN kind=2 | @phosphor
        FUZZ mode=1 amount=1 | @fuzz
        FUZZ mode=2 amount=1 | grain=5 @fuzz
    """)

    @Test fun shapesAndStyles() = onRainbow("""
        PIXELATE turn=30 wide=3
        PIXELATE shape=1 | turn=30 wide=3
        WAVE shape=1 shape=2 fix=1 fix=2 fix=3 fix=4
        RGB_SPLIT amount=1 | colors=1 colors=2 colors=3
        RGB_SPLIT amount=1 mode=1 | colors=1 colors=2 colors=3
        MIRROR gap=0.8 fade=0.2 squash=0.5
        KALEIDOSCOPE shift=0.6 shiftY=0.6
        FISHEYE speed=1 | least=-0.8
        TWIRL speed=1 | base=200
        RIPPLE amount=1 | phase=0.5
        INFINITE_ZOOM size=0.5 dim=1
        HALFTONE gain=1.8 flip=1
        HALFTONE kind=2 | gain=1.8
        DITHER strength=0 bias=0.4
        RETRO_PALETTE palette=10 strength=4
        RETRO_PALETTE palette=10 | @own1 @own2 @own3 @own4
        EMBOSS amount=1 | profile=1 profile=2 @light @shadow
        SHARPEN amount=1 | only=1 only=2 gray=1
        SKETCH amount=1 | least=0.8 shade=2.5
        TOON sat=0 @shadow
        OIL_PAINT sat=0
        OIL_PAINT kind=1 | pool=2.5 @paper
        CROSSHATCH amount=1 | layers=1 from=0.4
        CROSSHATCH keep=0 | @paper
        STAINED_GLASS vary=1 bulge=1
        ASCII_ART swap=1 letter=2 bold=1
        PERSPECTIVE taper=0 flat=2.5
        PERSPECTIVE axis=1 | taper=0 flat=2.5
        DISPLACE amount=1 | turn=60 stretch=4
        DISPLACE amount=1 pattern=6 | spokes=3
        CAMERA_MOVE ease=1 ease=2 tremble=1
        FOCUS_PULL amount=1 | dir=1 dir=2 breathe=0.4
        LOW_RES lace=1 sat=0 smooth=1
    """)

    @Test fun letters() = run("""
        TEXT_FADE rise=1 grow=1 grow=-1 soft=1
        TEXT_DANCE amount=1 | step=1 squash=1
        TEXT_POPCORN amount=1 | spin=8 grow=4
        TEXT_SHUFFLE spin=2 shrink=0.8
        TEXT_PRESS amount=1 | stay=1 @lit
        TEXT_MOCKING pick=1 sizes=1
        TEXT_SPOOKY glow=1 tall=1
        TEXT_SPOOKY glow=1 | @glowColor
        TEXT_FLIP_IN hinge=1 hinge=2 tilt=1
        TEXT_FLIP_IN axis=1 | hinge=1 hinge=2 tilt=1
    """) { m ->
        Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "Ab 12\ncd"), transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f), mods = listOf(m))
    }

    // ---- the same table on another element -------------------------------------------------------------

    private val rainbow = VisualMod.create(ModType.RAINBOW).let { it.copy(blend = ModBlend.REPLACE, opacity = 1f, params = it.params + mapOf("amount" to 1f, "speed" to 0f, "width" to 0.3f, "angle" to 35f)) }

    private fun onRainbow(table: String) = run(table) { m ->
        Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.55f), mods = listOf(rainbow, m))
    }

    private fun run(table: String, of: (VisualMod) -> Element) {
        val bad = ArrayList<String>()
        fun shot(m: VisualMod, i: Int): Bitmap =
            FrameRenderer(112, allowGpu = false).render(StickerSource { null }, AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = N), elements = listOf(of(m))), i, N)
        fun words(s: String) = s.split(' ').filter { it.isNotEmpty() }
        for (line in table.lines().map { it.trim() }.filter { it.isNotEmpty() }) {
            val name = line.substringBefore(' ')
            val type = ModType.valueOf(name)
            fun with(m: VisualMod, word: String): VisualMod {
                if (word.startsWith("@")) {
                    if (m.spec.color(word.drop(1)) == null) bad += "$name has no color $word"
                    return m.copy(colors = m.colors + (word.drop(1) to 0xFF12D36B.toInt()))
                }
                val key = word.substringBefore('='); val v = word.substringAfter('=').toFloat()
                if (m.spec.param(key)?.let { v in it.min..it.max } != true) bad += "$name has no $key or not up to $v"
                return m.copy(params = m.params + (key to v))
            }
            val rest = line.substringAfter(' ')
            val base = words(if ('|' in rest) rest.substringBefore('|') else "").fold(VisualMod.create(type), ::with)
            val plain = (0 until N).map { shot(base, it) }
            for (w in words(rest.substringAfter('|'))) {
                val m = with(base, w)
                if ((0 until N).all { shot(m, it).sameAs(plain[it]) }) bad += "$name $w changes nothing"
                else if (!type.isText && !LoopSeam.closes(m)) bad += "$name $w: the loop jumps"
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private companion object { const val N = 12 }
}
