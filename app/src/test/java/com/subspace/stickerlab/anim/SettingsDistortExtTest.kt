package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the ext/Distort1Fx … Distort4Fx effects: each changes the picture and loops ([SettingsCheck]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsDistortExtTest {
    @Test fun set1() = SettingsCheck.run("""
        STANDING_WAVE turn=60 shade=3
        CROSS_RIPPLE turn=30 balance=-1 balance=1
        DIAGONAL_SWELL turn=90 shade=3
        CONCENTRIC_PULSE shape=1 shape=2 shape=3 dir=1 fade=1
        DROPLET_IMPACT rings=3 shape=1 shape=2 shape=3 shade=3
        RAIN_DIMPLES density=0.2 shape=1 shape=2 shape=3 shade=3
        HEATWAVE_V from=1 from=2 turn=90
        SEASICK_SWAY stretch=3 bob=1
        JELLYFISH_PULSE waves=3 turn=90
        TIDAL_PULL snap=0.4 even=1
        CORNER_FLUTTER pin=1 pin=2 pin=3 waves=3 shade=3
        RIBBON_TWIST turn=45 shade=3
        SINE_SHEAR_STACK order=1 order=2 turn=90
        ZIPPER_WAVE grow=1 turn=90
        ACCORDION_FOLD turn=90 shade=3
        HEARTBEAT_THROB second=0 reach=2 shape=1 shape=2 shape=3
        PINCUSHION_PULSE axis=1 axis=2 shape=1 shape=2 shape=3
        MOUSTACHE_DISTORT back=0 axis=1 axis=2
        TILTSHIFT_SQUASH turn=90 flip=1 shade=3
        FISHEYE_ROAM shape=1 shape=2 shape=3 route=1 route=2 route=3 path=2
    """)

    @Test fun set2() = SettingsCheck.run("""
        WATER_REFLECT_RIPPLE side=1 side=2 side=3 gap=0.05 strength=1 wave=0.2
        PINCH_ROAM shape=1 shape=2 shape=3 route=0 route=2 route=3 shade=3
        LENS_SWAP range=2 shade=3
        ANAMORPHIC_SQUEEZE turn=90 flip=1
        PANINI_PROJECT turn=90
        STEREO_PLANET angle=70 repeat=3 mirror=1
        MIRRORBALL_WARP turn=40 edge=1
        DROPLET_LENS_GRID layout=1 view=1 fill=0.6 shade=3
        PEEPHOLE_FISH shape=1 shape=2 shape=3 drift=4 shade=0.2
        WATER_GLASS_BEND slosh=4 turn=30 shade=3
        PRISM_SPLIT_SHIFT angle=30 breath=1 shade=3
        CYL_LENS_SLIDE bars=3 turn=90 shade=3
        KALEIDO_ZOOM dir=1 turns=3 turns=0 turns=-1 angle=40
        DOUBLE_TWIRL apart=1 way=1
        SPIRAL_ZOOM_OUT twist=-1 zoom=3 zoom=-0.5
        WHIRLPOOL_DRAIN flip=1 hole=1.4 shade=0
        TORNADO_COLUMN taper=-0.8 turn=90 shade=3
        TWIST_BANDS order=1 order=2 turn=90 shade=3
        PAGE_CURL_LOOP back=1 paper=-0.5
        CYL_ROLL turn=90 shine=0.5
        ORIGAMI_CREASE cut=1 cut=2 turn=30 shade=3
        CUBE_CORNER inner=1 turn=90 shade=3
        FAN_FOLD turn=90 shade=3
        CURTAIN_PLEATS sway=4 turn=90 shade=3
        SPHERE_SLIDE repeat=3 mirror=1
    """)

    @Test fun set3() = SettingsCheck.run("""
        RUBBER_SHEET grab=0.8 bounces=4
        PIN_PUCKER angle=25 swirl=1 shade=3
        BOWTIE_PINCH turn=90 flip=1
        EGG_BULGE motion=1 motion=2 angle=90
        VENETIAN_SLIDE slide=4 turn=90 shade=3
        COLUMN_DROP order=1 order=2 order=3 turn=90
        STAIRCASE_SHIFT steps=1 steps=2 turn=90
        SHATTER_DRIFT way=1 way=2 way=3 way=4 gap=4 shade=3
        VORONOI_SLIDE way=1 way=2 border=1
        TILE_ROTATE order=1 order=2 order=3 gap=0.5 shade=3
        BRICK_OFFSET way=1 turn=90 shade=3
        PIXEL_DRIFT_UP turn=90 sway=12
        EDGE_CRAWL grain=4 band=1
        NOISE_SCRUB streak=14 swing=10
        HAND_TREMOR axis=1 axis=2 twist=5 often=1
        BOIL_RADIAL way=1 way=2 still=1.4 shade=3
        CRINKLE_WARP long=6 turn=50 shade=3
        SMOKE_WARP fine=1.5 flow=3
        OIL_SWIRL_WARP fold=8 flow=3 shade=3
        UNDERWATER_WOBBLE axis=1 axis=2 shade=3
        FOGGY_GLASS_WARP wave=8 milk=0.6
        REEDED_SLIDE profile=1 turn=90 shade=3
        PEBBLED_GLASS fill=0.5 shade=3
        CATHEDRAL_WARP grain=8 shade=3
        SPINNING_STRIPS order=1 order=2 turn=90 shade=3
    """)

    @Test fun set4() = SettingsCheck.run("""
        SQUIRCLE_CROP ratio=0.5 angle=45 invert=1
        HEX_CROP sides=3 sides=5 sides=12 angle=20 invert=1
        BURST_CROP inner=0.4 rough=1 invert=1
        TICKET_CROP notch=1 | at=1 at=2 corner=1 invert=1
        BLOB_MORPH_CROP spin=2 small=1 invert=1
        APERTURE_CROP closed=0.8 twist=3 angle=20 invert=1
        KEYHOLE_SHADOW speed=1 | angle=90 slot=2.5 path=3
        BARBER_TWIST slope=-2 turn=60 shade=3
        GRAVITY_WELL route=0 route=2 route=3 path=2 shade=3
        REPEL_FIELD route=1 route=2 route=3 path=2 shape=1 shape=2 shape=3 shade=3
        TUG_OF_WAR timing=1 timing=2 thin=3
        CINCH_WAIST turn=90 flip=1 shade=3
        VERTIGO_WARP reach=1.8 shape=1 shape=2 shape=3 shade=3
        BREATHING_GRID turn=30 shade=3
        INSIDE_OUT shape=1 shape=2 shape=3 twist=90 shade=3
        POLAR_SLIDE shape=1 shape=2 shape=3 dir=1 shade=3
        TINY_PLANET_SPIN inv=1 angle=80 repeat=3 mirror=1
        SQUARE_CIRCLE_WARP to=1 hold=0.6
        LIQUIFY_BRUSH route=1 route=2 path=2 tail=0
        MARIONETTE_WARP height=0.8 turn=90
        SOFT_BODY_WOBBLE squash=4 turn=90
        GUMMY_CORNERS corners=1 corners=2 corners=3 corners=4 corners=5 snap=0.4
        SCANLINE_SHEAR_BURST speed=1 | lines=1 skew=4 turn=90
    """)
}
