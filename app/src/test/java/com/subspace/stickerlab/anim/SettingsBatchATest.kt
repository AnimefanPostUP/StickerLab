package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the camera, particle, decoration, game, space and reaction effects: see [SettingsCheck]. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsBatchATest {
    @Test
    fun cameraLooksAndBoxes() = SettingsCheck.run("""
        PROMIST_BLOOM threshold=0.79 stretch=0.8
        VINTAGE_SWIRL reverse=1 fade=0.2
        VINTAGE_SWIRL #0.95 | vig=1.8
        CHROMA_EDGE_PULL mode=1 mode=2 mode=3 clear=0.8 swap=1
        FOCUS_HUNTING rest=0.72 breathe=3.4 shape=1 shape=2 shape=3
        IRIS_PULSE #0.95 | shape=1 shape=2 dark=0.15 swing=0.2
        LENS_CLEAN_WIPE pos=0.77 prints=0 reverse=1 @dirt
        FOCUS_RING motion=1 band=1.8 dark=0.2
        FOCUS_RING size=0.1 | @mark
        SLOW_SHUTTER_DRAG curve=3.4 fade=0.17 both=1
        REAR_CURTAIN streak=0.2 tint=0.12 @flash
        STROBE_PHOTO turn=72 grow=1.8 tint=0.86 @flash
        LONG_EXPOSURE_STARS poleX=0.11 poleY=0.86 reverse=1 @color2 @sky
        FREEZE_BORDER sign=1 sign=2 sign=3 dim=0.2 flash=0.2 @signColor
        AF_BRACKETS shape=1 shape=2 shape=3 others=0.2 @search
        FACE_DETECT_BOX shape=1 shape=2 label=0 wander=1.8
        SLOWMO_SMEAR path=1 path=2 @color
        BULLET_FREEZE rings=1 size=2.6
        REVERSE_ECHO way=1 lines=0.2 tint=0.2
        DIOPTER_BLUR mode=1 mode=2
        DIOPTER_BLUR mode=1 | band=0.44
        SHOCK_JAW_DROP split=0.27 shake=3.4 lines=2.2 around=1
        BLUSH_STEAM height=0.29 spread=1.64 lines=0 puffs=7 @steam
        RAGE_VEINS marks=0 size=2.2 puffs=0
        JOY_TEARS height=0.81 gap=0.44 thick=2.6 drops=14
        SWEAT_FLOOD size=2.2 trail=2.6 shake=3.4 marks=0
        HEARTBREAK_CRACK end=1 gap=3.4 shards=14 @edge
        LOVESTRUCK_BOUNCE hearts=1 size=2.2 spread=1.8 hop=2.2
    """)

    @Test
    fun particlesAndScreens() = SettingsCheck.run("""
        SPORE_CLOUD specks=53 reach=2.2 rise=-1 ball=0
        PIXIE_TRAILS reach=1.8 hues=157.4 glitter=0 reverse=1
        LIGHTNING_BUGS blinks=3 wander=3.4 @night
        NEON_DUST shape=1 shape=2 shape=3 glow=1.8 wander=4.2 drift=2
        COIN_SHOWER face=1 face=2 face=3 wind=2 spin=3
        GEM_RAIN cut=1 cut=2 cut=3 variety=0.2 rise=1 wind=2
        PETAL_BURST shape=1 shape=2 reach=1.8 gravity=-1 @back
        STARDUST_SPIRAL wind=3.46 flat=0.28 star=2.6 reverse=1
        SMOKE_RINGS_RISE rise=1.8 flat=0.87 thick=2.2 angle=60
        SPARKS_CASCADE fall=1.8 splash=2.6 thick=2.6 ledge=0 angle=60
        GLITTER_BOMB shape=1 shape=2 shape=3 reach=1.8 gravity=-1
        INK_SPLASH_BURST reach=1.8 drips=2.6 ring=0 shine=0.2
        CONFETTI_CANNONS from=1 from=2 shape=1 shape=2 shape=3 palette=1
        CONFETTI_CANNONS palette=1 | @a @b
        WATER_BALLOON_BURST reach=1.8 gravity=2.6 shreds=14
        FEATHER_FIGHT per=36 reach=2.6 fall=-1.4
        SOAP_FOAM bubbles=27 rise=-1.4 rainbow=0.8 @edge
        DRAGONFLIES range=2.2 variety=0.2 wings=1.8
        MOTH_SWARM reach=2.2 reverse=1 @wing @wing2
        BAT_COLONY dir=1 spread=3.4 wave=3.4
        MURMURATION dir=1 height=0.9 bird=3.4
        FILM_DUST_PASS size=3.4 hair=2.6 scratches=7
        DIRTY_WINDSHIELD pivot=1 pivot=2 spots=17 @wiper
        STEAM_MIRROR drawing=1 drawing=2 drawing=3 runs=2.6 finger=0 @skin
        RAIN_ON_CAMERA spray=3.4 run=1.8 wind=0.8 @color
        CRACKED_SCREEN jag=2.2 web=0.14 shards=0.86 @glass
    """)

    @Test
    fun decorationsAndArcade() = SettingsCheck.run("""
        TORN_CORNER_OVERLAY corner=4 jag=2.6 flutter=2.6 @edge
        TAPE_CROSSES corners=1 corners=2 corners=3 turn=72 pattern=1 pattern=2 pattern=3
        TAPE_CROSSES pattern=1 | @color2
        POLAROID_STACK_EDGE out=1.48 tilt=2.6 sway=6.6
        STICKER_SHEET_BORDER slots=1 slots=2 slots=3 slots=4 dash=3.4 @edge
        SPROCKET_ROLL run=1 holes=0.52 @print
        STICKY_CLOUD dir=1 dir=2 dir=3 dir=4 flips=5 lines=0
        PLANE_SQUADRON form=1 form=2 form=3 gap=1.8
        PEARL_POUR edge=1 pile=0 mixed=1
        PEARL_POUR mixed=1 | @color2
        LANTERN_SKY shape=1 shape=2 sway=5 mixed=1
        FAIRY_STRING twinkle=1 twinkle=2 bulb=1 bulb=2 bulb=3 pos=0.73 @wire
        DISCO_DOTS shape=1 shape=2 shape=3 same=1 wave=3.4 palette=1
        DISCO_DOTS palette=1 | @a @b
        BEAM_GRID_FLOOR where=1 where=2 glow=2.2 wide=2.2 @floor
        NEON_SIGNS_STACK sides=1 sides=2 signs=1 signs=2 signs=3 count=5
        STREETLIGHT_MOTHS height=0.59 cone=2.2 reach=2.6 @moth
        COBWEB_CORNERS corners=2 corners=3 corners=4 rings=9 spokes=11 @body
        IVY_FRAME where=1 where=2 gap=2.6 vine=2.6 flowers=1
        IVY_FRAME flowers=1 | @flower
        ROPE_TASSELS wave=1 wave=2 size=1.8 pos=0.65
        CURTAIN_SIDES sides=1 sides=2 folds=7 sway=2.6 tieY=0.32
        STAGE_SMOKE_FLOOR edge=1 size=2.2 count=71 @shade
        CREDITS_BAR side=2 dir=1 size=1.4 @panel
        BARCODE_SCAN posX=0.9 tilt=36 @paper @ink
        PRICE_LABELS says=1 says=2 says=3 says=4 spread=1.8 tilt=3.4 @ink
        CHECKOUT_BEEP beam=1 beam=2 rings=4 marks=0 says=1 says=2 says=3
        INVADERS_ROW kind=1 kind=2 kind=3 pos=0.73 same=1
        PAC_CHASE count=13 | mouth=1.8
        PAC_CHASE food=1 food=2 food=3 spikes=0 chaser=1
        PAC_CHASE chaser=1 | @ghost
    """)

    @Test
    fun gamesSpaceAndReactions() = SettingsCheck.run("""
        BLOCK_STACK_FALL cells=1 cells=2 high=21 smooth=1 board=0.8
        BLOCK_STACK_FALL board=1 | @back
        PONG_RALLY way=1 ball=1 ball=2 ball=3 trail=1
        SNAKE_GRID cells=1 reverse=1 board=0.8
        SNAKE_GRID board=1 | @back
        PLATFORM_COINS row=1 row=2 row=3 mark=1 mark=2 mark=3 hover=4.2
        HEARTS_ROW icon=1 icon=2 icon=3 where=1 shake=0 @empty
        XP_ORBS way=1 trail=9 curl=-2.2 @core
        LOOT_BEAM tall=1.8 sparks=52 down=1 ring=0
        MINIMAP_CORNER shape=1 heading=288 blips=12 @rim
        RADAR_SWEEP_SCREEN echoes=26 rings=7 sweep=0.88 reverse=1 posX=0.9 posY=0.9
        QUEST_BANNER says=1 says=2 says=3 says=4 from=1 from=2 sparks=43 @ink
        CAPTURE_CORNERS shape=1 shape=2 turn=144 start=2.6 marks=0
        FACE_SCAN_MESH scan=1 scan=2 dots=2.6 band=2.6 uneven=0.2
        DATA_TAGS words=1 words=2 reach=1.8 box=1 box=2 @panel
        DIGITAL_RAIN_HEAVY way=1 glyphs=1 glyphs=2 glyphs=3 len=0.44 @head
        HEX_SHIELD_BUBBLE shape=1 shape=2 glass=0.2 bulge=2.6 @hit
        SAT_RING rings=4 open=2.44 reach=1.48 @body
        GRAVITY_RINGS rings=18 spokes=42 flat=0.79 reverse=1
        WORMHOLE_EDGE size=1.48 rings=12 out=1 @dark
        COSMIC_LANE flip=1 haze=0.2 clouds=2.6 grain=3.4
        COMET_PAIR pair=1 pair=2 gap=0.36 sparks=35
        AWKWARD_SILENCE dots=5 reverse=1 hop=3.4 chirps=0 @dot
        EVIL_GRIN_AURA eye=1 eye=2 mouth=1 mouth=2 teeth=14 flames=2.2
        COLD_SHOULDER_FROST ferns=36 ice=2.6 flakes=26 arcs=0
        BRAIN_FOG count=26 height=0.86 spread=1.8 swirls=7 @ink
        EUREKA_SPARK mark=1 mark=2 mark=3 long=2.2 rings=4 glow=2.6 @ink
    """)
}
