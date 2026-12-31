package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the first glows, the shadows, skies, edge looks, halos and backlights. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsBatchCTest {
    @Test
    fun glowsAndRims() = SettingsCheck.run(
        """
        AURA_BREATH | depth=0.2 mix=1
        AURA_BREATH mix=1 | @far
        DOUBLE_HALO | gap=1.8 width=2
        GLOW_ECHO | rings=6 width=2 way=1
        PULSAR_RAYS | width=0.5 core=0 stagger=1
        CANDY_RIM_GLOW | stripes=16 outer=0 spread=2
        CANDY_RIM_GLOW stripes=16 | @stripe
        HOT_CORE | halo=1 @core
        COLD_FIRE_AURA | angle=60 wide=2.5
        GOLDEN_RIM speed=1 | swing=90 shade=1
        GOLDEN_RIM shade=1 | @dark
        MOON_RIM | swing=60 back=1
        NEON_DUO_RIM | apart=90 dim=0.8
        NEON_DUO_RIM dim=0.8 | @shade
        ORB_BACKLIGHT | orbit=0.8 edge=0.8 mix=1
        ORB_BACKLIGHT mix=1 | @far
        WINDOW_GLOW | shape=1 shape=2 shape=3 vivid=0 flicker=0
        BREATHING_BLOOM | rest=1 @color
        STARLIGHT_EDGE | shape=1 shape=2 shape=3 thick=3 turn=45
        HEAT_SHIMMER_GLOW | wave=2.5 mix=1
        HEAT_SHIMMER_GLOW mix=1 | @far
        RADIOACTIVE_GLOW | bubbles=2.5 scale=2 @hot
        SPECTRAL_GLOW | lobes=7 drops=0.8
        ENERGY_SHIELD_GLOW | pattern=1 pattern=2 band=2 haze=3
        SHADOW_SPIN | angle=90 fade=1 oval=0
        DUSK_SHADOW | swing=60 mix=1
        DUSK_SHADOW mix=1 | @far
        """,
    )

    @Test
    fun shadowsAndShafts() = SettingsCheck.run(
        """
        STACKED_SHADOWS | bend=30 fade=0.4
        CUTOUT_SHADOW | corner=0 corner=4 tilt=30 soft=5 swing=90
        CONTACT_SHADOW | gap=0.3 wide=1.8
        FLOATING_SHADOW | gap=0.3 flat=2.5 sway=1
        COLOR_SHADOW | bright=0.3 tint=1 swing=120
        COLOR_SHADOW tint=1 | @color
        PIXEL_SHADOW | corner=4 corner=5 corner=6 corner=7 fade=1 mix=1
        PIXEL_SHADOW mix=1 | @far
        DASHED_SHADOW | fill=1 fill=2 fill=3 thick=3 dash=0.9
        HATCHED_SHADOW | turn=45 thick=2 base=0.6
        FAKE_AO | rim=0 side=1
        FAKE_AO side=1 | angle=-90
        LIGHT_WRAP | around=1 spill=0 onto=2
        SOFT_PENUMBRA | fade=0 swing=60
        CAST_WALL | rise=0.8 soft=1 glow=2
        FLOOR_REFLECT_BLUR | gap=0.5 blur=3 tint=1
        FLOOR_REFLECT_BLUR tint=1 | @color
        BEAMS_DUST | count=2 count=6 dust=1 length=0.4
        WATER_SHAFTS | tilt=40 fine=2
        CANOPY_LIGHT | dapples=0 shafts=1 shade=1
        CATHEDRAL_SHAFT | side=1 window=2 dust=0.8
        SEARCH_FOG | from=1 from=2 from=3 aim=40 sweep=3
        LAMP_CONE | lamp=1 lamp=2 cord=0.5 side=0.8
        SUN_PILLAR | height=0.4 both=1 flare=3
        """,
    )

    @Test
    fun skiesAndGlows() = SettingsCheck.run(
        """
        LIGHT_CURTAIN | angle=45 width=2 wave=1
        TYNDALL_BEAM | count=4 dust=1
        TYNDALL_BEAM count=3 | gap=1
        BACKLIT_SMOKE | count=8 wide=0.4 way=1 way=2 way=3
        CREPUSCULAR_BURST | rays=20 sharp=1
        SPOT_CONE_PAIR | from=1 apart=0.4 cross=-3
        INFLATE_BEVEL | gloss=1 tight=5 @color
        SUNDOG_PAIR | angle=45 ring=1 tail=0
        ICE_PILLARS | height=0.4 width=2.5 way=1
        AURORA_BACKLIGHT | layers=1 layers=4 folds=0.4 tilt=40
        FIREFLY_HALO | far=0.5 wander=3 share=1
        FIREFLY_HALO share=1 | @other
        MOONBOW_ARC | shape=1 shape=2 radius=0.6 second=1
        GLORY_RINGS | shape=1 shape=2 shape=3 reach=1.8 rainbow=0
        HORIZON_FLASH | travel=0 wide=2.5 power=0
        ZODIACAL_LIGHT | width=0.4 dust=1 way=1
        LANTERN_GLOW | shape=1 shape=2 wide=0.5 rim=0
        BIOLUME_WAKE | waves=6 grain=2.5 glow=2
        IRIDESCENT_CLOUD | bands=2.5 vivid=3 stretch=0.4
        SUN_GLADE | way=1 way=2 way=3 length=0.5 dash=2.5
        EMBER_UPLIGHT | wide=0.4 sway=4 fire=0
        TWILIGHT_WEDGE | angle=60 band=2 blend=0.9
        """,
    )

    @Test
    fun edgeLooks() = SettingsCheck.run(
        """
        CHISEL_BEVEL | turn=20 crease=0 @color
        STICKER_PEEL_EDGE | part=0.8 shadow=0 line=0
        TORN_EDGE_SHAPE | scale=2.5 fibers=4
        STAMP_PERF | shape=1 shape=2 line=0 shadow=1
        INNER_STROKE_PULSE | gap=5 echo=0 dashes=20 fade=1
        SKETCHY_OUTLINE | lines=1 lines=5 scale=2.5 grain=1
        GRADIENT_OUTLINE | flow=1 flow=2 flow=3 gap=0.8 glow=1 dashes=20
        GRADIENT_OUTLINE dashes=20 | cover=0.2 run=4
        OUTLINE_DASH_SPIN | ends=1 ends=2 dash=0.3 away=3
        DUP_OUTLINE | copies=4 style=1
        DUP_OUTLINE copies=4 | @far
        NOTCH_OUTLINE | steep=4 gaps=1
        BARBED_OUTLINE | wire=3 twist=5 away=2
        PILLOW_SHADING | mid=0.9 side=1
        PILLOW_SHADING side=1 | angle=90
        CUTOUT_EMBOSS | swing=4 hole=0.6 grain=6
        LAYER_SANDWICH | shift=1 drop=3 stripes=0.5
        NEON_TUBE_BEND | start=0.6 core=0 away=3
        CHALK_OUTLINE | fill=1 wobble=3 away=2.5
        STITCHED_PATCH | place=0.2 dash=0.5 rim=0
        BUBBLE_WRAP_EDGE | place=-0.8 solid=0.9 popped=0.8
        MELTED_EDGE | way=1 gloss=3 tint=1
        MELTED_EDGE tint=1 | @color
        SUNKEN_PRINT | wall=0 dark=0 swing=90
        """,
    )

    @Test
    fun rimsAndHalos() = SettingsCheck.run(
        """
        RIMLIT_CUTOUT | around=1 glow=0 back=1
        RIMLIT_CUTOUT back=1 | @other
        COIN_RIM | face=1 ridge=0.8 notch=0
        INK_BLOT_HALO | lobes=8 drop=2 mix=1
        INK_BLOT_HALO mix=1 | @far
        DOORWAY_GLOW | shape=1 shape=2 spill=0 glints=6
        HALO_RING_TILTED | beads=0 beads=5 thick=2.5 @bead
        POLY_FRAME_MORPH | shape=1 shape=2 shape=3 shape=4 shape=5 thick=2.5 echo=1
        LASER_TRACE_EDGE | heads=4 spark=0 away=5
        PLASMA_CORONA | swirl=2 core=0 grain=3
        FROSTED_RIM | side=1 side=2 sparks=1
        INTERFERENCE_EDGE | bands=7 wobble=3 inside=0
        RIBBON_HALO | ribbons=1 ribbons=4 swing=2 away=2
        GHOST_CONTOURS | thick=4 fade=0 mix=1
        GHOST_CONTOURS mix=1 | @far
        BULB_STUDS | gap=2.5 every=5 inset=3
        GILDED_SWEEP | glints=4 wide=2.5 leaf=3
        PINSTRIPE_AURA | thick=0.8 wave=1 fade=0.1
        SHARD_HALO | lean=1.2 even=1
        DRIP_LIGHT | way=1 beads=4 thick=0.6
        EDGE_EQUALIZER | seg=3 fill=1.1 peak=0 away=4
        ATMOS_RIM | clear=0 cloud=0.4 outer=0
        VENETIAN_LIGHT | open=0.8 dark=0.1 glow=1.4
        """,
    )

    @Test
    fun backlights() = SettingsCheck.run(
        """
        CANDLE_TRIO | count=5 spread=0.25 flame=2.5
        CANDLE_TRIO flame=2.5 count=5 | @wax
        FLOOR_TILES_GLOW | colors=1 colors=2 lit=1 air=1
        FLOOR_TILES_GLOW colors=1 | @first @second
        FILM_PROJECTOR_CONE | dust=1 away=0.8
        NEON_BACKBOARD | dashes=24 thick=2 spin=1
        SPARKLER_LOOPS | wide=0.6 curl=2.5 thick=2.5
        KALEIDO_LIGHT | shape=1 shape=2 patch=2
        CAUSTIC_FLOOR | net=2 ring=0 flat=0.8
        LASER_FAN_BACK | angle=60 height=0.8 thick=3
        SCANNER_BAR | motion=1 tail=3 dim=1
        HOLO_PEDESTAL | dots=40 cone=0 high=0.9
        THREE_POINT_LIGHT | amb=0.6 fillk=3 rimk=0
        RGB_SPOTS | dark=0.7 edge=0.8 @first @second @third
        GLYPH_HALO | set=1 set=2 set=3 set=4 way=1 glow=1
        PORTAL_SWIRL_LIGHT | twist=-3 ring=0 rough=2.5
        FLASH_BURSTS | points=12 spread=0.4
        GLASS_SPILL | shape=1 shape=2 vivid=0.2 split=0
        TESLA_ARCS | jag=3 thick=2.5 from=0.1
        LIGHTHOUSE_BACK | beams=5 other=1 lamp=0
        BLACK_SUN_CORONA | streams=8 ring=0 @disc
        PRISM_STREAKS | row=2.5 vivid=0.2 reach=2.2
        """,
    )
}
