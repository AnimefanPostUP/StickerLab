package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The settings added to effects that had none yet (GenFx5, 11a, 11b, 12a, 12b, 13b, 14a to 14d): each
 * changes the picture and loops. Not here: Paper layers' "shade", which needs a picture with several
 * shades (the test's star has one).
 */
/** Not in the tables, as the small plain star cannot show them: DENIM weave, MIMEOGRAPH off, COLOR_BACKDROP spread and blend, PAPER_LAYERS shade. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsGenRestATest {
    @Test fun part1() = SettingsCheck.run("""
        INFRARED | exposure=2 film=1 film=2 film=3
        GRADIENT_SWEEP | blend=0 shape=1 shape=2
        CROSS_PROCESS | bright=0.5 look=1 look=2 look=3
        BLEACH_BYPASS | color=1 bright=0.5
        TELETEXT look=1 | level=235 @ink
        TELETEXT | look=1 apart=1
        TELETEXT look=1 apart=1 | @paper
        CRT_CURVE | spacing=5 corners=2.5 bar=4
        HEX_PIXELATE | shape=1 shape=2 shape=3 angle=50
        PAPER_CUTOUT | sat=0
        PAPER_CUTOUT grain=1 | grainSize=8
        DOT_MATRIX | dot=1.6 stagger=1 @board
        DOUBLE_OUTLINE | gap=1 soft=1 away=1 dashes=20
        MARCHING_ANTS | away=1 way=1
        OFFSET_OUTLINE | copies=5 between=60 fade=1 orbit=1
        SPIN_BLUR | inner=1 side=1 side=2
        SIGNAL_LOSS | thick=4 dir=1 static=1 static=2
        BIT_CRUSH | dither=1 channels=1 channels=2 channels=3 channels=4
        SPEECH_BUBBLE | height=2 textSize=1.6 look=1 look=2 look=3
        CAT_EARS | lean=60 kind=1 kind=2
        RISOGRAPH | ink=2 grainSize=5 dots=1
        PHOTOCOPY | skew=6 bright=-0.4 own=1
        PHOTOCOPY own=1 bright=-0.4 | @ink
        PHOTOCOPY own=1 | @paper
        RECEIPT_PRINT | bright=-0.4 dither=1 dither=2
        E_INK | dots=4 flash=1 flash=2
        OSCILLOSCOPE | decay=15 beam=1 beam=2
        OSCILLOSCOPE screen=1 | @back
        INTERLACE | shade=0.2 dir=1
        ANTIQUE_PHOTO | vignette=0 tone=1 tone=2 tone=3
        CIRCLE_PACK | hollow=0.9 jitter=0.5 shape=1 shape=2 shape=3
        RIDGELINES | own=1 only=1
    """)

    @Test fun part2() = SettingsCheck.run("""
        GUILLOCHE | wave=3 shape=1 shape=2 shape=3
        FLOW_LINES | follow=3 own=1
        FLOW_LINES own=1 | @color
        TURING_PATTERN | bend=5 stretch=1 base=1
        TURING_PATTERN stretch=1 | angle=50
        TURING_PATTERN base=1 | @ground
        FUSE_BEADS | stagger=1 peg=1
        FUSE_BEADS peg=1 | @board
        EMBROIDERY | thread=4 colors=10 spread=3.1
        STENCIL_SPRAY | invert=1
        STENCIL_SPRAY invert=1 drips=1 | dripW=4
        PAPER_LAYERS | own=1
        PAPER_LAYERS own=1 layers=8 | @low
        PAPER_LAYERS own=1 | @high
        CRAQUELURE | width=5 fine=0 @varnish
        SHRINK_WRAP | crease=1 haze=200 @film
        GLOW_IN_DARK | fade=6 glows=1 glows=2
        RELIGHT | height=0.1 two=1
        RELIGHT two=1 | @color2
        SILHOUETTE | sunSize=2.5 away=1.5 all=1
        BOILING | light=2.5 rise=1 way=1
        INFLATE | gloss=3 light=50
        GOOEY | spread=0.05 own=1 aim=50
        GOOEY own=1 | @color
        WIGGLEGRAM | focus=1 angle=50
        LENTICULAR | ridges=3 dir=1
        LENTICULAR other=2 | hue=50
        SHREDDER | spread=4 curl=5 cut=0.8
        CRUMBLE_PILE | scatter=30 order=1 order=2 order=3
        LENS_DIRT | specks=2 scratch=1
        STEAMY_GLASS | band=3 wipeY=1 mark=1 mark=2 mark=3
        POWER_CUT | flicker=0 blinks=12 side=1 side=2 side=3 side=4 @dark
        LENS_FRINGE | fringe=1 way=1 way=2
        FILM_BURN | edge=4 ragged=3 own=1 @light
        FILM_BURN own=1 | @glow
        WINDSHIELD_WIPER | length=0.4 from=1 @drop
    """)

    @Test fun part3() = SettingsCheck.run("""
        FROSTY_LENS | crystal=4 veins=2 from=1 from=2 from=3 from=4
        UNDERWATER_VIEW | size=4 count=90 @ray
        ANAMORPHIC | gain=0.5 dir=1
        FINGER_ON_LENS | fingers=4 blur=0.8 corner=4 corner=5 corner=6 corner=7
        LENS_SPLAT | count=5 length=3
        LENS_SPLAT count=4 | @color2
        LCD_PRESS | rings=3 dark=0 own=1
        LCD_PRESS own=1 | @color
        APP_WINDOW | barSize=2.5 pointer=4 own=1
        APP_WINDOW own=1 | @bar
        VIDEO_PLAYER | secs=600 size=2.5 big=1
        REARVIEW_MIRROR | zoom=3 shape=1 shape=2 at=1 at=2
        REARVIEW_MIRROR dice=1 | @dieColor
        PEEPHOLE | rimW=0.6 dark=1.4 @rim
        SHAPED_BOKEH | white=1 shape=4 shape=5
        SHAPED_BOKEH shape=1 | angle=50
        FLY_EYE | zoom=4 shape=1
        FLY_EYE amber=1 | @tint
        HIGH_ISO | color=2 bright=1 bands=1
        TEARY_EYES | waves=5 shine=6 @lid
        VR_VIEW | zoom=3 apart=10 shape=1 @around
        FLY_SCREEN | thick=4 angle=50 @wire
        SMUDGED_SCREEN | size=3 ridge=4 @color
        ICICLES | fill=0 shape=1 two=1
        ICICLES two=1 | @tip
        SNOW_PILE | hang=2.5 glints=0.3 @shade
        CRYSTAL_SPIKES | sharp=4 even=1 facet=3
        SHADOW_TENDRILS | width=0.2 curl=0 rim=5
        GOO_BUBBLES | gloss=1.6 burst=1.5 own=1
        GOO_BUBBLES own=1 | @bubble
        PETRIFY | cracks=1.6 from=1 from=2 from=3
        PLASMA_SKIN | lines=5 bright=0 @core
        SMOLDER | uneven=2 halo=3 @coal
    """)

    @Test fun part4() = SettingsCheck.run("""
        COMET_TAIL | full=2 gaps=2
        PEARL_OUTLINE | rows=4 tint=1 two=1
        PEARL_OUTLINE two=1 | @color2
        ZIGZAG_OUTLINE | gap=1 shape=1 shape=2 two=1 mess=1 filled=1
        ZIGZAG_OUTLINE filled=1 | @fill
        ZIGZAG_OUTLINE two=1 | @color2
        STITCH_OUTLINE | thick=5 cover=0.2 two=1 kind=1 kind=2 kind=3 groove=1
        BRUSH_OUTLINE | swell=0 gap=1 two=1
        BRUSH_OUTLINE two=1 | @color2
        RAINBOW_OUTLINE | start=0.4 range=0 fade=1 gap=1 blend=1 wavy=1
        PIXEL_OUTLINE speed=4 | pattern=1 pattern=2
        PIXEL_OUTLINE | corners=0 loose=0.8
        BULB_OUTLINE | glow=2 two=1 dim=1 gap=1
        BULB_OUTLINE two=1 | @color2
        OUTLINE_RIPPLE | dashes=30 way=1 two=1 gap=1 wobble=1 thin=1
        OUTLINE_RIPPLE two=1 | @color2
        MOSS | soft=0.3 fuzz=3 grow=1 grow=2
        DENIM | flecks=0.6 @thread
        CARDBOARD | ridges=4 fibers=5 dir=1
        GRANITE | flecks=2.5 stretch=6 @dark @light @third
        CONCRETE | holes=0.7 seams=1 seams=2
        CONCRETE seams=2 | seamSize=0.6
        TREE_BARK | long=4 own=1 angle=50
        TREE_BARK own=1 | @crack
        SCALES | depth=2 lay=1 own=1
        SCALES own=1 | @color
        FUR | thick=5 sway=5 two=1
        FUR two=1 | @tip
        SMUDGE | fingers=4 wavy=1
        BURST_SMEAR | rays=360 own=1
        BURST_SMEAR own=1 | @color
        SWIRL_SMEAR | ring=8 uneven=0 own=1
        SWIRL_SMEAR own=1 | @color
        FRAYED_EDGES | wave=4 sides=1 sides=2 sides=3 own=1
        FRAYED_EDGES own=1 | @color
        SQUEEGEE | grain=10 bend=1
        FEATHER_EDGES | grain=6 side=1 side=2 side=3 side=4
        RAIN_WASH | wavy=1 dir=1 dir=2 dir=3
        JITTER_BLUR | spread=0 vary=0 angle=50
    """)

    @Test fun part5() = SettingsCheck.run("""
        BOKEH_BLUR | bright=1.5 shape=1 shape=2 shape=3 own=1
        BOKEH_BLUR own=1 | @color
        BLUR_WAVE | hard=10 bias=1 shape=1
        SCATTER_BLUR | grain=1 way=1 way=2
        FOCUS_SPOT | soft=1 path=1 path=2 path=3 shape=1 shape=2 shape=3 flip=1
        CHROMA_BLUR | red=4 green=8 blue=4
        ZIPPER_GLITCH | lines=7 dir=1
        XOR_GLITCH | flat=3 coarse=9 bits=1 bits=2 bits=3
        PALETTE_GLITCH | palette=1 palette=2
        PALETTE_GLITCH palette=2 | @a @b
        SCAN_GLITCH | tail=4 line=1 dir=1 dir=2 dir=3
        MIRROR_GLITCH dense=1 | flip=1 flip=2 dir=1
        BASKET_WEAVE | edge=0.3 weave=1 angle=50
        PEG_LIGHTS | fill=0.4 lit=0 own=1
        PEG_LIGHTS own=1 | @color
        BUTTON_ART | holes=1 holes=2 holes=3 shape=1 shape=2 shape=3 cloth=1
        BUTTON_ART cloth=1 | @color
        PIN_ART | head=0.4 own=1 @board
        MIMEOGRAPH | patchy=3 @paper
        FAX_PRINT | faults=8 @ink @paper
        FAX_PRINT thresh=1 | dither=1 dither=2
        LETTERPRESS | rim=5 patchy=0.7 out=1
        COLORING_BOOK | stroke=5 fill=1 fill=2 @line @paper
        TORN_PAPER | cut=0.95 fiber=6 shade=1
        SANDSTORM | clouds=3 length=8 dir=1 @grit
        RAIN_SOAKED | beads=1 dark=0.8 trail=1
        DOWNPOUR | length=5 slant=1 splash=2
        SILHOUETTE_WALLPAPER | dir=1 dir=2 two=1 angle=50
        SILHOUETTE_WALLPAPER two=1 | @fg2
        SHAPE_RIPPLES | share=0.45 soft=1 fade=1
    """)
}
