package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The settings added to the effects of `ext/Batch1AFx`, `1BFx`, `2AFx`, `2BFx` and `5AFx`: each changes
 * the picture and loops. The test picture is one flat yellow star, so what is left out here is what it
 * cannot show: the emoji, tile and pattern that yellow gets anyway, and the hatching of
 * FLIPBOOK_PENCIL (only in dark places).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsBatchBTest {
    @Test
    fun postersAndDataDisplays() = SettingsCheck.run("""
        DUOTONE_OFFSET | drift=1 cover=1.19
        MESH_POSTER | move=1 move=2 blob=2.2
        SWISS_GRID | pairs=0.87 gap=4.2 sweep=1 sweep=2
        BAUHAUS_SHAPES | shape=1 shape=2 shape=3 shape=4 ink=1 lines=0
        MEMPHIS_CONFETTI | shape=1 shape=2 shape=3 shape=4 swing=147.6 @line
        VAPOR_GRID_SKIN reach=1 | horizon=0.85 lines=4.2 @base
        BRUTALIST_BLOCK | wide=3.52 depth=1.8 rough=2.6
        RISO_MISPRINT | angle=35 speck=5 ink=1.8
        POSTER_BLEED | bars=1 bars=2 bars=3 strip=0 target=0 lineW=3
        ISO_CUBES | light=0.13 wave=1 wave=2 wave=3
        PIXEL_ISO | side=2.2 tones=10 run=1 run=2 run=3
        VOXEL_TOWERS size=1 | sway=0.84 wave=1 wave=2 wave=3 windows=0.88
        BARCODE_ART | angle=35 wide=2.2 beam=6.6
        QR_MOSAIC | level=0.2 dots=1 dots=2 corners=0
        CIRCUIT_SKIN | trace=4.2 pads=0.86 edges=0.2
        BLUEPRINT_NOTES | paperGrid=1 paperGrid=2 sizes=0 callout=0 lineW=3
        TOPO_MAP | ground=0.86 lines=4.2 major=9 labels=0
        SHEET_MUSIC size=0 | lines=3.4 bar=7 heads=1 heads=2 heads=3 stems=0
        SEISMOGRAPH | angle=35 swing=1.8 pen=3.4
        THERMAL_CAMERA_PAL | palette=1 palette=2 palette=3 palette=4 sight=0 scale=0
    """)

    @Test
    fun tilesAndTextiles() = SettingsCheck.run("""
        VORONOI_STAINED | leadW=4.2 uneven=0.14 vivid=2.66
        DELAUNAY_SHARDS | uneven=0.1 facet=0.86 edges=0.84
        HEX_TILE_SHIFT | way=1 way=2 way=3 gapW=0.41 shade=3.4
        SPIROGRAPH_LINES | pen=1.8 dim=0.2 paint=1
        WIRE_SPHERE | rings=19 back=0 dim=0.2 paint=1
        LISSAJOUS_SCRIBBLE | wide=0.44 dim=0.2 paint=1
        PERLIN_CONTOURS | thick=5 stretch=4.2 dim=0.2
        REACTION_DIFFUSION_SKIN | spread=0.8 thick=0.8 twist=2.6
        CELLULAR_AUTOMATA | rule=1 rule=2 rule=3 shape=1 gapW=0.33
        LSYSTEM_BRANCHES | thick=3.4 sway=5 ends=1 ends=2 ends=3
        TRUCHET_TILES | tile=1 tile=2 wide=2.6 angle=35
        MAZE_RENDER | walls=1.96 angle=35 run=1 run=2 run=3
        DOT_GRID_WAVES | shape=1 shape=2 shape=3 dot=1.8 length=3.4
        LINE_SCAN_PORTRAIT | angle=35 thick=2.6 waver=4.2
        CONCENTRIC_PORTRAIT | shape=1 shape=2 shape=3 wide=2.6
        KANTHA_QUILT | angle=35 stitch=3.4 patch=4.2
        IKAT_WEAVE | way=1 bundle=10 weave=2.6
        LATCH_HOOK_RUG | yarn=0.52 messy=2.6 sway=2.6
        MACRAME_KNOTS | thick=1.72 knot=0.2 sway=4.2
        SASHIKO_PANEL | motif=1 motif=2 thick=4.2 dash=3.4
    """)

    @Test
    fun portraitsAndPrints() = SettingsCheck.run("""
        SPIRAL_PORTRAIT | arms=7 weight=1.8 shape=1 shape=2
        HALFTONE_TRIANGLES | sides=7 big=1.8 turn=35
        TYPO_PORTRAIT | chars=1 chars=2 chars=3 bold=1.8 turn=35
        EMOJI_MOSAIC | only=1 only=3 only=4 only=5 only=6 only=7 wiggle=1.26 tint=0.84
        COLOR_CHIPS | way=1 label=0 shadow=0.87 turn=35
        COMIC_PANEL_SPLIT | slant=-1.8 gutter=3.4 rays=69 turn=35 @color @color2
        MANGA_TONE | count=142 near=1.07 outline=4.2
        PULP_COVER | shift=3.4 word=1 word=2 word=3 badge=0 turn=35
        NEWSPAPER_DOTS size=1 | shape=1 shape=2 heavy=1.8 turn=35 @color
        RETRO_AD | count=35 twist=3.2 keep=0.8 outline=4.2 @color2
        WANTED_PRINT | word=1 word=2 word=3 burn=4.2 turn=35
        PASSPORT_PHOTO | place=1 place=2 place=3 place=4 stampAngle=55 border=4.2
        MUGSHOT_LINES | board=0 number=7999 marks=0.2
        SUN_PRINT | count=11 big=1.8 swing=0.83
        XRAY_FILM | edges=4.24 grain=0.66 way=1 negative=1
        BAYER_DITHER_WAVE | tones=7 length=3.4 turn=35
        BLUE_NOISE_STIPPLE | shape=1 shape=2 shape=3 dot=1.8 dense=3.4
        ONE_BIT_SHADED | pattern=1 pattern=2 pattern=3 outline=0 bright=0.48
        TWO_BIT_GRAY size=1 | tones=9 shape=1 grid=0.84 wave=0.5 turn=35
        ATARI_RASTER_BARS | bars=8 thick=3.4 apart=0.26 bounce=1.07
    """)

    @Test
    fun gameScreensAndCrafts() = SettingsCheck.run("""
        SPRITE_FLICKER | band=0.6 outline=0 levels=7
        TILE_MAP_STYLE | only=1 only=2 only=3 only=5 only=6 only=7 detail=2.6 border=0.8
        MODE7_FLOOR | sun=0.86 camera=1.71 drift=3 check=0 @color3
        ASCII_COLOR_MATRIX | chars=1 chars=2 chars=3 trail=0.86 back=0.67 turn=35
        BRAILLE_DOTS | dot=0.52 flat=0 wave=0.67 turn=35
        HEX_DUMP | digits=1 digits=2 glow=0.86 idle=0.89 turn=35 @color2
        BINARY_SKIN | chars=1 chars=2 head=0.15 tint=0.85 turn=35
        PUNCH_CARD | shape=1 shape=2 corner=0.5 beam=6.6 turn=35 @color2
        STITCH_CHART | symbols=0 every=17 way=1 mark=0.88 @color2
        LEGO_PLATE | shape=1 shape=2 single=1 big=0.52 seam=3.4
        PERLER_MELT | hole=0.2 shape=1 gloss=2.6 turn=35
        PEGBOARD | tall=0.2 wave=0.54 shape=1
        LED_CUBE | depth=3.4 led=1.96 glow=0.2 @color2
        FLIP_DISC_BOARD | way=1 way=2 way=3 shape=1 shape=2 level=0.87 invert=1
        SPLIT_FLAP_IMAGE | tones=11 way=1 way=2 gapW=4.2
        SAND_MANDALA | big=0.93 offset=0.9 hue=0.8 grains=2.04
        SCRATCHBOARD | way=1 way=2 way=3 len=3.4 waver=3.4 border=0
        BATIK_CRACKLE | cracks=4.2 dots=0 blotch=3.4 @color3
        PAPER_QUILLING | shape=1 shape=2 tight=2.6 strip=0.1
        MARBLED_PAPER | comb=3.4 feather=3.4 vein=5 turn=35 @color3
    """)

    @Test
    fun mosaicsAndPaper() = SettingsCheck.run("""
        DOT_TRAILS | shape=1 shape=2 dot=0.52 shrink=0.89 back=0.16
        BYZANTINE_ICON | shape=1 shape=2 shape=3 frame=4.2 glint=2.2 outline=3.4
        ROSEMALING | petals=10 fan=2.2 curl=0.2 thick=2.2 out=0.09
        AZULEJO_TILES | motif=1 motif=2 motif=3 tones=7 grout=5 turn=35 @white
        STENCIL_LAYERS_POP | way=35 bright=0.32
        STENCIL_LAYERS_POP bright=0.32 | bridges=0.41
        WAX_RELIEF | uneven=3.4 rim=2.18 shine=1.29
        ZENTANGLE_FILL only=1 | only=2 only=3 only=4 only=5 only=6 weight=0.2 outline=3.4
        FLIPBOOK_PENCIL | ghost=1.8 press=4.2
        LENTICULAR_CARD | relief=1.8 gloss=0.86 turn=35
        LASER_CUT_LAYERS | shadow=0.9 grain=4.2 burnW=4.2 @burn
        STICKY_NOTE_WALL | mixed=0.8 tilt=3.4 note=0.35
        DOMINO_PORTRAIT | lay=1 tint=0.8
        DOMINO_PORTRAIT style=0 | pip=0.52
        DICE_MOSAIC | rolls=0.83 die=0.6 pip=0.52
        ORIGAMI_FACETS | crease=3.4 wide=5 turn=35
        RIBBON_WEAVE | weave=1 weave=2 gapW=0.29 sheen=1.31 turn=35
        WIREFRAME_MESH | shape=1 shape=2 thick=5 glow=0.88 keep=0.12
        CONTOUR_CARDS | shadow=1.8 light=0.7 bounce=0.9
        FRIDGE_MAGNETS | thick=1.48 tilt=3.4 mixed=0.83 board=0
        STAMP_COLLAGE | tilt=2.2 mark=0.87 tint=0.83
        RECORD_GROOVES | big=0.35 middle=0.61 groove=1.8 gloss=2.6
    """)
}
