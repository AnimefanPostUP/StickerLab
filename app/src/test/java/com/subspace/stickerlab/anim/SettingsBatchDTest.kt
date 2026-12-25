package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of effect batches 6 to 9 and of the metals and stones: each changes the picture and loops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsBatchDTest {
    @Test
    fun screensFabricsAndNature() = SettingsCheck.run(
        """
        COLOR_ECHO | path=1 path=2 angle=70
        STAINED_TINT | soft=0.8 rim=2
        SCREEN_DOOR | shape=1 shape=2 shape=3 @color
        SUBPIXEL_STRIPES | layout=1 layout=2 layout=3 lines=0
        OLED_GHOST | angle=90 @color
        OVERCOMPRESSED | big=1 angle=90
        VELVET | light=90 crush=2 own=1
        VELVET own=1 | @color2
        SATIN | bend=3 shine=2
        CORDUROY | turn=40 gap=2 wave=4
        BURLAP | stray=1 turn=40
        WOOL_YARN | fuzz=2 stripe=1 stripe=2
        WOOL_YARN stripe=1 | @color2
        CROCHET | turn=40 stripe=1 stripe=2
        CROCHET stripe=1 | @color2
        TERRY_TOWEL | pos=0.4 turn=40
        TERRY_TOWEL pos=0.5 | own=1
        TERRY_TOWEL pos=0.5 own=1 | @color2
        SUEDE | nap=2 grain=3
        SNAKESKIN | pattern=1 pattern=2 pattern=3 keel=4 turn=40
        CROC_LEATHER | seam=3 bumps=2 turn=40
        CORK_BOARD | holes=1 contrast=2
        BAMBOO | seg=0.4 vary=1 turn=40
        BAMBOO vary=1 | @color2
        STRAW_WEAVE | weave=1 vary=1 turn=40
        STRAW_WEAVE vary=1 | @color2
        MOSS_FUR | light=120 rag=3 bloom=1
        MOSS_FUR bloom=1 | @color3
        CORAL_REEF | pores=2 caustic=3 @deep
        SEASHELL_RIDGE | bands=9 swirl=1 pearl=4
        BONE_MATERIAL | light=120 holes=1 stain=2
        EGGSHELL | specks=1 gloss=2.5 light=120
        HONEYCOMB_MAT | wall=3 open=1 turn=40
        """,
    )

    @Test
    fun glassFoodAndFloors() = SettingsCheck.run(
        """
        SPIDER_SILK | dew=1 curve=3 turn=40 tint=1
        SPIDER_SILK tint=1 | @color
        MATTE_RUBBER | keep=1 tint=1 grain=4
        MATTE_RUBBER tint=1 | @color
        SILICONE_SOFT | tint=0 gloss=3
        VINYL_RECORD | groove=4 shine=3 own=1
        VINYL_RECORD own=1 | @disc
        LEGO_PLASTIC | studs=4 angle=90
        FROSTED_ACRYLIC | tint=1 edge=0 angle=90
        STAINED_LEAD | jewel=1 wavy=2.5
        LAVA_GLASS | vein=3 pool=1
        BLOWN_GLASS | bands=7 thread=1 body=1
        SEA_GLASS | keep=1 caustic=4
        JELLY_CUBE | depth=0.8 round=1 glow=3
        GELATIN_WOBBLE | waves=4 squash=3
        WATER_DROPLET_SKIN | refract=0 trickle=3 shadow=1
        OIL_SLICK | cover=0.2 bands=8 hue=120
        MILK_POUR | angle=90 shade=3
        CHOCOLATE_MELT | bar=4 angle=90 bands=4
        CARAMEL_DRIP | width=3 from=1 from=2 from=3 shine=0
        WAX_CANDLE | high=-0.4 drips=2 ridges=18
        ICE_CRACKED | cracks=1 width=5 refract=4
        SNOW_POWDER | cover=1 wind=90 grain=4 twinkle=0.5
        COTTON_CANDY | fiber=4 show=1 patch=8
        CARDBOARD_CORRUGATED | turn=40 edge=3
        BRICK_WALL | bond=1 bond=2 gap=3 turn=40
        TILE_FLOOR | layout=1 gap=4 turn=40
        ASPHALT_ROAD | lanes=1 lanes=2 lanes=3 wear=4 turn=40
        """,
    )

    @Test
    fun metalPaperAndWalls() = SettingsCheck.run(
        """
        CHAIN_LINK_WEAVE | wire=3 tint=1 turn=40
        CHAIN_LINK_WEAVE tint=1 | @color
        CHAINMAIL | ring=2.2 behind=2.9 turn=40
        CARBON_FIBER | weave=1 tint=1 turn=40
        CARBON_FIBER tint=1 | @color
        SILICON_WAFER | parts=9 scribe=4 turn=40
        NEON_ACRYLIC | halo=0 body=1 @core
        LED_STRIP_WRAP | led=1.6 shape=1 wave=1 wave=2 wave=3 turn=40
        PAPER_BAG | crinkle=2.5 folds=2.5 turn=40
        TISSUE_PAPER | cover=1 crumple=3 @color2
        ORIGAMI_FOIL | fold=1 fold=2 crease=4 turn=40
        WALLPAPER_PEEL | loose=0 pattern=1 pattern=2 pattern=3 motif=2.5
        GRAFFITI_WALL | tags=1 can=3 drip=2.5 swing=2.5
        CHALK_PAVEMENT | fill=2 turn=40 gray=0.9 slab=0.4
        EMBOSSED_SEAL | ring=0.25 beads=12 beads=0 depth=3
        DEBOSSED_LEATHER | depth=3 pore=4 edge=0
        GOLD_LEAF | crack=3 glint=2 @color @dark @light
        PORCELAIN | mesh=4 pattern=1 pattern=2 pattern=3 picture=0
        """,
    )

    @Test
    fun transitions() = SettingsCheck.run(
        """
        CARD_FLIP_GRID | order=1 order=2 order=3 flip=1
        CARD_FLIP_GRID flip=1 | order=1
        PAGE_TURN_BOOK | spine=1 spine=2 spine=3 lines=4
        BLINDS_PULL | to=1 to=2 to=3 slat=4
        GARAGE_DOOR | to=1 to=2 to=3 window=0 frame=0
        ELEVATOR_DOORS | doors=1 frame=0
        SPIN_DOOR | axis=1 dir=1
        ZOOM_THROUGH_HOLE | shape=1 shape=2 stones=6 x=0.15 y=-0.15
        WHIP_CUT_LEFT | dir=1 dir=2 dir=3 streaks=0 lane=4
        DOLLY_REVEAL | side=1 rise=-1 dark=1
        POP_UP_BOOK | from=1 mid=0.4 bend=2.5
        SLOT_SPIN | dir=1 stagger=1.5 gap=4
        CUBE_TURN | dir=1 dir=2 dir=3 edge=4 shade=0
        CYL_UNROLL | to=1 to=2 to=3 wide=1.4 shade=2
        RUBBER_SNAP_IN | from=1 from=2 from=3 wobble=25 gloss=4
        TRAMPOLINE_RISE | hops=6 squash=0 side=1
        PARACHUTE_DROP | swings=8 chute=1.8 stripes=11 @color2
        MAGNET_SNAP | from=1 from=2 from=3 from=4 apart=0 flash=0 @color
        PROGRESSIVE_JPEG | passes=2 steps=1 line=0 @color
        CHANNEL_STAGGER_IN | order=1 order=2 order=3 angle=70
        WIRE_TO_SOLID | mesh=1 mesh=2 line=4 from=1 from=2 from=3
        HOLOGRAM_BOOT | from=1 from=2 rows=4 flicker=1 beam=0
        PIXEL_SORT_RESOLVE | dir=1 dir=2 dir=3 wide=8 uneven=0
        VECTOR_TRACE_IN | start=90 dir=1 box=0
        CUT_PAPER_ASSEMBLE | from=1 from=2 turn=8 rim=4 shadow=1
        ZOOM_BLUR_POP | from=1 spin=2 flash=1
        """,
    )

    @Test
    fun lenses() = SettingsCheck.run(
        """
        RACK_FOCUS_BOUNCE | bounce=3 breathe=5 sparkle=15
        SOFTFOCUS_PULL | wide=3 glow=1.5 @color
        MACRO_DEPTH | flat=8 ramp=4 sparkle=0 dark=1
        TILTSHIFT_MINI | angle=70 ramp=4 toy=-1
        SWIRLY_BOKEH | arms=2 arm=4 wind=-20
        CATEYE_BOKEH | lights=3 spread=0.3 lid=0 rim=1
        ANAMORPHIC_STREAKS threshold=0.2 | angle=70 rows=6 uneven=0
        STARFILTER threshold=0.2 | wide=5 core=12 twinkle=0.5
        DIFFUSION_FILTER threshold=0.2 | soft=3 lift=3 ring=0.1
        """,
    )

    @Test
    fun metalsAndStones() = SettingsCheck.run(
        """
        COPPER_PATINA | crevice=1.2 scale=4 @color @color2
        BRASS_POLISH | turn=70 wide=4 @color @dark @light2
        CHROME_LIQUID | scale=4 soft=0.4 @color @color2
        GUNMETAL | turn=70 sheen=4 grain=5 @color @dark @light2
        TITANIUM_ANODIZED | hue=120 sat=0 scale=4
        ROSE_GOLD | glint=2 wide=4 rim=1.5 @color @dark @light2
        HAMMERED_METAL | round=0.9 share=1 @color @dark @light2
        WROUGHT_IRON | pits=0.6 ring=6 @color @dark
        WROUGHT_IRON ring=6 | rings=10 rings=0
        RUSTED_SHEET | scale=4 turn=70 edge=0.3 @color @color2
        MOLTEN_METAL | scale=4 flicker=0.6 @color @color2 @color3
        MERCURY_POOL | roam=3 dome=3 light=120 @color @color2
        OPAL | scale=4 hue=120 sat=0 @color @color2
        OBSIDIAN | bands=4 wide=0.4 shine=2 @color @dark
        AMETHYST_CLUSTER | tilt=2.5 edge=1 flash=3 @color @dark @light2
        EMERALD_CUT | cut=1 cut=2 lines=4 @color @dark @light2
        LAPIS_LAZULI pyrite=1 | fleck=5 veins=1 @color @color2 @color3
        JADE_CARVED | cloud=2 scale=4 @color @color2
        PEARL_NACRE | bands=5 shift=5 @color
        AMBER_FOSSIL specks=1 | fleck=3 cloud=2 @color @color2 @color3
        METEORITE | fine=3 turn=40 seams=1 @color @color2
        """,
    )
}
