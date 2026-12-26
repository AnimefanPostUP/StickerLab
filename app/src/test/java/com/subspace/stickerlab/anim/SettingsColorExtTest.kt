package com.subspace.stickerlab.anim

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings added to the color effects (sets 1 to 3 and the fourth set's), see [SettingsCheck]. The star is yellow. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsColorExtTest {
    @Test fun hues() = SettingsCheck.run("""
        HUE_PINGPONG | center=90 spread=1
        HUE_PINGPONG spread=1 | angle=90
        HUE_FREEZE_BAND center=200 | invert=1 rest=1
        HUE_RIPPLE | shape=1 shape=2 shape=3 hard=1 fade=1
        HUE_SCAN_BAR | shape=1 count=3 back=1
        CHANNEL_ROLL | back=1 split=1 split=2 split=3 split=4
        CHANNEL_ROLL split=1 | part=1
        RED_ONLY_PULSE | channel=1 channel=2 spread=1
        BLUE_DRAIN | channel=1 channel=2 spread=1
        GREEN_SCREEN_WASH | where=1 where=2
        GREEN_SCREEN_WASH where=1 | screen=1 screen=2
        COMPLEMENT_FLIP | turn=90 spread=1
        TRIAD_ROTATE | back=1 split=1 split=2 split=3 split=4
        TETRAD_POP | back=1 split=1 split=2 split=3 split=4
        ANALOGOUS_DRIFT | waves=3 spread=1
        HUE_BY_ROW | dir=1 dir=2 dir=3 bend=1
        HUE_BY_DISTANCE | shape=1 shape=2 shape=3 twist=2
        HUE_QUANTIZE | set=1 set=2 set=3 start=60
        HUE_MIRROR | turn=90 spread=1
        WARM_COOL_SPLIT | apart=90 only=2 spread=1
        WARM_COOL_SPLIT balance=210 | only=1
        HUE_STROBE_SYNC | order=1 order=2 split=1 split=2 split=3 split=4
        HUE_STROBE_SYNC beats=16 | order=3
        SAT_GATE | invert=1
        SAT_GATE invert=1 | dark=1 wash=1
        SAT_GATE invert=1 wash=1 | @rest
        MUTED_POP hue=200 | dark=1
        MUTED_POP hue=200 hue2=47 | two=1
        MUTED_POP hue=200 two=1 | hue2=47
    """)

    @Test fun ramps() = SettingsCheck.run("""
        HEAT_MAP | flip=1 steps=2 slope=1
        HEAT_MAP slope=1 | angle=0
        SUNSET_RAMP | flip=1 steps=2 slope=1
        OCEAN_RAMP | flip=1 steps=2 slope=1 texture=3
        FOREST_RAMP | flip=1 steps=2 slope=1 texture=3
        CANDY_RAMP | flip=1 steps=2 slope=1
        EMBER_RAMP | flip=1 steps=2 slope=1 texture=3
        ICE_RAMP | flip=1 steps=2 slope=1 texture=3
        TOXIC_RAMP | flip=1 steps=2 slope=1 texture=3
        VAMPIRE_RAMP | flip=1 steps=2 slope=1
        GOLD_SILVER_RAMP | flip=1 slope=1
        GOLD_SILVER_RAMP split=0.8 | blend=0.3
        ROTATING_RAMP | steps=3 slope=1
        RAMP_BY_POSITION | shape=1 shape=2 shape=3 shape=4 wavy=1
        RAMP_BY_POSITION shape=1 | wavy=1
        THREE_TONE_POSTER speed=1 | moves=1 slope=1
        FIVE_TONE_POSTER | flip=1 slope=1
        RAMP_CYCLE_FAST | pattern=1 pattern=2 pattern=3 scale=2 steps=3
        CONTOUR_RAINBOW bands=5 | wide=0.4 start=90 range=0.2 @ink
        SKIN_WARMTH | tone=1 tone=2 tone=3 near=20
        SKY_SWAP | from=47
        SKY_SWAP from=47 | target=1 target=2 target=3 target=4 light=0.5
        FOLIAGE_SWAP | season=1 season=2 season=3 season=4 near=-30 light=0.5
        ISOLATE_RED | invert=1 dark=1 wash=1
        ISOLATE_RED wash=1 | @rest
    """)

    @Test fun tones() = SettingsCheck.run("""
        VIBRANCE_BOOST amount=1 | speed=1 spread=1
        VIBRANCE_BOOST amount=1 protect=1 | near=25
        SAT_WAVE_V | dir=1 dir=2 dir=3 dir=4 dir=5 count=3 invert=1
        GRAY_BREATH | dark=1 wash=1 spread=1
        GRAY_BREATH wash=1 | @rest
        VALUE_QUANTIZE | hues=3 sats=2
        SHADOW_LIFT_PULSE | reach=1.5
        SHADOW_LIFT_PULSE reach=1.5 | spread=1 @to
        HIGHLIGHT_CRUSH | keep=1 spread=1
        MIDTONE_SQUEEZE | bias=-0.3 spread=1
        MIDTONE_SQUEEZE bias=-0.25 | hard=1
        CONTRAST_BREATH | pivot=1 spread=1
        GAMMA_WOBBLE | apart=1 spread=1
        EXPOSURE_STEPS | times=2
        EXPOSURE_STEPS times=2 | order=1 order=2 split=1 split=2 split=3 split=4
        BLACK_POINT_SLIDE | spread=1 @ink
        WHITE_POINT_SLIDE | spread=1 @hot
        ISOLATE_BLUE | invert=1 dark=1 wash=1
        ISOLATE_BLUE wash=1 | @rest
        ISOLATE_YELLOW | invert=1
        ISOLATE_YELLOW invert=1 | dark=1 wash=1
        ISOLATE_YELLOW invert=1 wash=1 | @rest
        SPOT_COLOR_CYCLE | hues=3 invert=1 dark=1 wash=1
        SPOT_COLOR_CYCLE wash=1 | @rest
    """)

    @Test fun moods() = SettingsCheck.run("""
        DARK_ONLY_TINT soft=1 | reach=2
        DARK_ONLY_TINT soft=1 reach=2 | slope=1
        DARK_ONLY_TINT soft=1 reach=2 slope=1 | angle=0 @tint2
        LIGHT_ONLY_TINT | reach=2 slope=1
        LIGHT_ONLY_TINT slope=1 | angle=0 @tint2
        MOOD_SWING | hold=0.9 spread=1
        FEVER_DREAM | patches=1
        FEVER_DREAM patches=1 | size=1
        NAUSEA_TINT | pale=1 spread=1
        COLD_OPEN | balance=-0.4 lights=3 sat=0
        WARM_MEMORY | pale=1 edges=1
        NEON_NOIR | by=1 by=2 by=3 cut=0.1
        DUSK_DIM | dark=1 hold=0.9 spread=1
        DAWN_BRIGHTEN | night=0 warm=4 spread=1
        ECLIPSE_TINT | kind=1 rim=-0.4 shape=1 shape=2 shape=3
        FLASHBULB_FADE speed=2 | decay=3 after=1 @flash
        LUMA_ONLY_PULSE | scale=1 spread=1
        ALT_FRAME_INVERT | kind=1 kind=2 share=0.8 split=1 split=2 split=3 split=4
        PALETTE_FADE_LOCK | motion=1 motion=2
        PALETTE_FADE_LOCK motion=2 | by=1
        GEL_FILTERS | layout=1 layout=2 edge=1
        GEL_FILTERS layout=1 | angle=-45
        COLOR_QUAKE | share=1 shape=1 shape=2 flash=1
        COLOR_TEMP_DIAL | bias=1 tint=-1 spread=1
        RAINBOW_POSTERIZE | sat=0.2 start=90 range=0.2 slope=1
        FILM_STOCK_SWAP | fade=1 grain=1
    """)

    @Test fun looks() = SettingsCheck.run("""
        CHANNEL_SWAP | keep=1 split=1 split=2 split=3 split=4
        SOLARIZE | flip=1 by=1
        SPLIT_TONE | mids=1 sat=0
        SPLIT_TONE mids=1 | @mid
        NEONIZE | hues=3 slope=1
        NEONIZE slope=1 | angle=0
        PASTELIZE | sat=1 wash=1
        PASTELIZE wash=1 | @tint
        HUE_STEPS | start=30 sats=2
        LIGHT_INVERT | where=1 spread=1
        LIGHT_INVERT where=1 | where=2
        LIGHT_INVERT speed=2 | soft=1
        TWO_STRIP | pair=1 pair=2 pair=3 sat=0
        NIGHT_CITY | city=1 city=2 city=3 contrast=3
        MATTE_FADE | white=0.5 sat=0 @tint
        SUN_BLEACHED | tone=1 tone=2 tone=3 sat=0 slope=1
        UNDERWATER_TINT | water=1 water=2 water=3 light=4 scale=3
        MOONLIGHT | moon=1 moon=2 moon=3 sat=1 slope=1
        SOFT_FOCUS | glow=1 glow=2 glow=3 @tint
        LOFI | steps=3 grain=4 cast=1 cast=2 cast=3
        NEGATIVE_FILM | base=1 base=2 base=3 contrast=2 spread=1
    """)
}
