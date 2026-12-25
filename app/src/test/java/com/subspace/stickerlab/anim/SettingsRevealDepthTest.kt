package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The added settings of the wipes, reveals and depth effects (see [SettingsCheck]). An element alone
 * has a round depth, 0.12 in its middle to 0.62 at its edge and 1 around it: enough for depth effects.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsRevealDepthTest {
    @Test fun wipes() = SettingsCheck.run("""
        TRIANGLE_WIPE order=1 order=2 order=3 turn=30 way=1 way=2
        HEX_BLOOM_WIPE order=1 order=2 order=3 wide=2 way=1 way=2
        PLUS_WIPE order=1 order=2 order=3 turn=30 way=1 way=2
        SLAT_CROSSFADE order=1 order=2 fade=0.9 turn=30 way=1 way=2
        RADIAL_FAN_WIPE spin=1 curve=0.8 way=1 way=2
        RING_WIPE shape=1 shape=2 shape=3 wide=2 way=1 way=2
        RING_WIPE shape=1 | turn=30
        SPIRAL_ARMS_WIPE spin=1 swirl=2 way=1 way=2
        DIAG_STRIPE_WIPE size=0 | sides=1 sides=2 stagger=0.8 out=1
        BOWTIE_WIPE wings=6 turn=30 way=1 way=2
        LENS_IRIS_WIPE spin=-3 wide=2 way=1 way=2
        VENETIAN_SPIN order=1 order=2 order=3 turn=30 way=1 way=2
        STAIRCASE_WIPE corner=1 corner=2 corner=3 out=1
        SQUARE_FILL order=1 order=2 order=3 fade=1 turn=30 way=1 way=2
        DOT_GRID_WIPE shape=1 shape=2 shape=3 order=1 order=2 order=3 turn=30 way=1 way=2
        BRICK_WIPE fromBottom=1 fromBottom=2 fromBottom=3 long=5 out=1
        COMIC_PANEL_WIPE sides=1 sides=2 gap=0.12 order=1 order=2 order=3 out=1
        CRESCENT_WIPE bite=0.5 shift=1 way=1 way=2
        SUNRISE_WIPE ray=0.5 | fromBottom=1 fromBottom=2 fromBottom=3 count=5 ray=0 out=1
        HEARTBEAT_WIPE kick=3 turn=30 wide=2 way=1 way=2
        WEDGE_FAN_WIPE spin=1 order=1 order=2 order=3 way=1 way=2
        TILE_POP bounce=3 turn=30
        PIXEL_RESOLVE shape=1 shape=2 steps=3
    """)

    @Test fun materials() = SettingsCheck.run("""
        INK_DROPS_REVEAL late=0 wide=2 way=1 way=2
        COFFEE_STAIN_REVEAL rings=5 wide=2 way=1 way=2
        FROST_GROWTH_REVEAL grow=1 grow=2 fine=0.9 wide=2 out=1
        VINE_GROWTH_REVEAL thick=3 wave=2.5 way=1 way=2
        CRACK_OPEN_REVEAL grow=1 grow=2 crack=4 out=1
        BURN_EDGE_REVEAL patch=2.5 fine=0.9 out=1
        WATER_FILL_REVEAL size=1 | fromBottom=1 fromBottom=2 fromBottom=3 chop=1 out=1
        SAND_POUR_REVEAL fromBottom=1 fromBottom=2 fromBottom=3 side=0.8 stream=5 out=1
        MOLD_SPREAD_REVEAL order=1 order=2 order=3 wide=2 way=1 way=2
        SMOKE_CLEAR_REVEAL rise=3 wide=2 out=1
        CLOUD_PART_REVEAL turn=30 way=1 way=2
        WET_PAINT_REVEAL fromTop=1 fromTop=2 fromTop=3 thick=0.5 out=1
        LEAF_FALL_REVEAL fromLeft=1 fromLeft=2 fromLeft=3 leaf=0.3 spin=-7 out=1
        SNOW_MELT_REVEAL edge=4 wide=2 way=1 way=2
        BUBBLE_BURST_REVEAL order=1 order=2 order=3 pop=4 wide=2 way=1 way=2
        OIL_SPILL_REVEAL deep=2 spin=-5 wide=2 way=1 way=2
        MOSS_CREEP_REVEAL lead=0 out=1
        LAVA_FLOW_REVEAL tongue=1 out=1
    """)

    @Test fun digital() = SettingsCheck.run("""
        RIPPLE_DISSOLVE shape=1 shape=2 shape=3 wob=0.9 run=-5 wide=2 way=1 way=2
        GRAIN_FADE order=1 order=2 order=3 wide=3
        TETRIS_DROP fromBottom=1 fromBottom=2 fromBottom=3 row=0 out=1
        DOMINO_CASCADE fromLeft=1 fromLeft=2 fromLeft=3 tall=5 out=1
        ZIPPER_OPEN fromTop=1 fromTop=2 fromTop=3 open=1.5 out=1
        DATA_STREAM_IN fromTop=1 fromTop=2 fromTop=3 trail=1.2 out=1
        SCANLINE_FILL size=0.8 | fromTop=1 fromTop=2 fromTop=3 run=1 run=2 out=1
        PIXEL_RAIN_REVEAL fromTop=1 fromTop=2 fromTop=3 order=1 order=2 order=3 out=1
        BINARY_RESOLVE order=1 order=2 order=3 glyph=1 glyph=2
        BUFFERING_REVEAL spin=1 ring=2 dot=2
        INTERLACED_LOAD fromTop=1 fromTop=2 fromTop=3 out=1
        STATIC_RESOLVE band=3 wide=3
        TELEPORT_BEAM fromTop=1 fromTop=2 fromTop=3 zone=0.9 grain=4 out=1
        DEMATERIALIZE shape=1 shape=2 shape=3 order=1 order=2 order=3 way=1 way=2
        TYPEWRITER_STAMP_IN size=0.23 | order=1 order=2 order=3 jit=5 out=1
        FLASHBANG_IN spike=2 turn=10 way=1 way=2
        LENS_WIPE_SMEAR fromTop=1 fromTop=2 fromTop=3 bow=-0.4 out=1
    """)

    @Test fun depthFocusAndLight() = SettingsCheck.run("""
        DEPTH_FIELD focus=0.6 range=0 size=0.9 | side=1 side=2 shape=1 hi=1
        DEPTH_FOCUS_PULL size=0.9 | shape=1 hi=1 oval=0.7
        DEPTH_BOKEH focus=0.6 range=0 size=0.9 | shape=1 side=1 side=2 oval=0.7
        DEPTH_MINIATURE focus=0.6 range=0 size=0.9 | side=1 side=2 hi=1
        DEPTH_FOG two=1 low=1
        DEPTH_FOG two=1 | @color2
        DEPTH_FOG_ROLL two=1 gaps=1 gaps=-1
        DEPTH_FOG_ROLL two=1 | @color2
        DEPTH_GROUND_MIST side=1 side=2 side=3 edge=1 two=1
        DEPTH_GROUND_MIST two=1 | @color2
        DEPTH_UNDERWATER clear=0.4 thin=2
        DEPTH_HEAT_HAZE amount=1 | turn=60 near=1
        DEPTH_MISTY_LAYERS blend=1 front=1 three=1
        DEPTH_MISTY_LAYERS three=1 | @mid
        DEPTH_RIM two=1 fall=0
        DEPTH_RIM two=1 | @color2
        DEPTH_CONTACT shift=1 soft=0
        DEPTH_CONTACT shift=1 | angle=-90
        DEPTH_BACK_GLOW shift=1 two=1
        DEPTH_BACK_GLOW shift=1 two=1 | angle=-90 @color2
        DEPTH_SHADOWS swing=120 fade=1
        DEPTH_LAMP path=1 path=2 sway=1 tint=1
        DEPTH_SHAFTS fine=16 streak=0 far=2.4
        DEPTH_NEON palette=1 palette=2 core=0
        DEPTH_NEON palette=2 | @color @color2
        DEPTH_FLASHLIGHT spot=1 tint=1
        DEPTH_LIGHTNING again=0 sil=0
        DEPTH_SCAN way=1 way=2 pattern=1 pattern=2 pattern=3 tail=4
        DEPTH_SONAR way=1 thin=2 two=1
        DEPTH_SONAR two=1 | @color2
    """)

    @Test fun depthLooksAndMoves() = SettingsCheck.run("""
        DEPTH_VIEW at=0.2 steps=3
        DEPTH_GRADE mode=1 mode=2 three=1
        DEPTH_GRADE three=1 | @mid
        DEPTH_OUTLINE size=1 | where=1 where=2 thin=1
        DEPTH_HATCH style=1 style=2 wavy=1 near=1
        DEPTH_COLOR_POP soft=0.5 inv=1 @tone
        DEPTH_PIXELATE start=0 grid=0.5 | steps=2 grid=0
        DEPTH_HALFTONE start=0 | shape=1 shape=2 shape=3 turn=30
        DEPTH_ANAGLYPH glasses=1 glasses=2 gray=1
        DEPTH_RAINBOW palette=1 steps=3
        DEPTH_RAINBOW palette=1 | @from @to
        DEPTH_PAPER fall=-1.2 detail=0 three=1
        DEPTH_PAPER three=1 | @mid
        DEPTH_THERMAL palette=1 palette=2 palette=3 flip=1
        DEPTH_HOLOGRAM lines=1 bar=1 flick=0.9 near=1
        DEPTH_WIGGLE turn=60 motion=1 motion=2
        DEPTH_DOLLY bias=0.8 slide=1
        DEPTH_TWIST bias=0.8 pull=1
        DEPTH_REVEAL out=1 steps=3 rough=1
        DEPTH_DISSOLVE from=1 glow=0.5
        DEPTH_RUSH start=0 | dir=1 dir=2 near=1
        DEPTH_RUSH start=0 dir=2 | angle=90
        DEPTH_SHOCKWAVE from=1 wide=0.6 shine=1
        DEPTH_GLITCH axis=1 split=4 layers=14
    """)
}
