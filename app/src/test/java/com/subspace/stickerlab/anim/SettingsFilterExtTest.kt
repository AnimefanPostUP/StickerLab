package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The added settings of the filter and mixed looks ([SettingsCheck]). Those that only show on dark,
 * blue or detailed pictures are tried on outlined stars of several colors ([detailed]).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsFilterExtTest {
    @Test fun filmSettings() = SettingsCheck.run("""
        KODA_MEMORY sat=0 contrast=1
        POLAROID_FADE cast=1 cast=2 cast=3 vignette=1
        DAGUERREOTYPE angle=-45 width=2
        TINTYPE vignette=0 @tone
        ALBUMEN_PRINT contrast=1 fade=1
        AUTOCHROME speck=0 sat=0 @dye1 @dye2 @dye3
        TECHNICOLOR_3 strips=1 cyan=3 contrast=1
        SUPER8_HOME vignette=1 weave=4 flick=0
        NEWSREEL_16 scratch=1 | lines=6 grain=3 @tone
        EKTACHROME_BLUE sat=0 contrast=1 vignette=1
        LOMO_BURN contrast=0 cast=1 cast=2 cast=3 @corner
        HOLGA_LEAK reach=1 both=1 two=1
        HOLGA_LEAK two=1 | @leak2
        INSTAX_SNAP sat=0 warm=1 vignette=1
        SEPIA_BURN where=1 where=2 rough=1 contrast=1
        PLATINUM_PRINT contrast=1 grain=1 vignette=1
        BLUEPRINT_FADE way=1 way=2 way=3 invert=1
        REDSCALE_FILM scale=1 scale=2 scale=3 expo=-1.5
        CCD_COMPACT spot=0.3 noise=1
        HDR_OVERCOOK sat=0 bright=-1
    """)

    @Test fun filmSettingsOnDetail() = detailed("""
        CINESTILL_HALO thresh=0.4 | power=3 cool=4
        CCD_COMPACT cool=-3
    """)

    @Test fun phoneAndSensorSettings() = SettingsCheck.run("""
        NIGHT_MODE_MUSH warm=-1 noise=1
        PORTRAIT_MODE_FAKE dark=1 | shape=1 shape=2 swap=1
        PORTRAIT_MODE_FAKE dark=1
        BEAUTY_SMOOTH rosy=1 @glowC
        DIGITAL_MUSH sat=0
        LOW_LIGHT_GRAIN bright=1 shape=1 shape=2
        HOT_PIXEL_FIELD colors=1 colors=2 lines=1
        ROLLING_BANDING dir=1 @band
        SENSOR_DUST kind=1 kind=2 @dust
        LENS_CAP_PEEK corner=4 corner=5 corner=6 corner=7 @cap
        FLASH_FALLOFF @flash
        FLASH_FALLOFF speed=2 | timing=1
        BURST_TINT order=1 order=2
        BURST_TINT order=2 | colors=1 colors=2
        PANORAMA_SEAM dir=1 line=0
        TIMELAPSE_FLICKER dir=1 color=1
        GB_GREEN bright=-1 invert=1
        GB_GREEN bright=-0.5 | dither=1
        GB_POCKET bright=-1 invert=1
        GB_POCKET bright=-0.5 | dither=1
        NES_PALETTE dither=1 | size=1
        NES_PALETTE bright=-1 sat=0
        C64_PALETTE dither=1 sat=0 | size=1
        C64_PALETTE bright=-1 sat=0
    """)

    @Test fun phoneAndSensorSettingsOnDetail() = detailed("""
        AUTO_SHARPEN_CRUNCH side=1 side=2 luma=1
        DIGITAL_MUSH dir=1 dir=2
        RED_EYE_FLASH floor=0
        RED_EYE_FLASH speed=2 floor=0 | timing=1
        ZX_CLASH shape=1 shape=2 dither=1
    """)

    @Test fun screenAndGradeSettings() = SettingsCheck.run("""
        CGA_CYMA pal=2 pal=3
        EGA_SIXTEEN pal=1 bright=-1
        AMBER_MONITOR pitch=3 @back
        AMBER_MONITOR pitch=3 | lines=1
        GREEN_PHOSPHOR dir=1 dir=2 dir=3 scan=1
        PROJECTOR_HOTSPOT shape=1 edge=0 @lamp
        OVERHEAD_SHEET angle=90 @light
        PASTEL_STORYBOOK sat=0.2 bright=-1
        TEAL_ORANGE_BLOCK sat=0 skin=3
        BLEACH_NOIR temp=1 grain=1 vig=1
        FADED_POSTCARD cast=1 cast=2 edges=1.5
        VINTAGE_MAGAZINE angle=30 inks=1 inks=2 @paper
        GRITTY_STREET coarse=5 vig=1
        DREAMSCAPE_PASTEL angle=90 waves=5
        ANIME_SKY_GRADE contrast=1 sat=0
    """)

    @Test fun screenAndGradeSettingsOnDetail() = detailed("""
        CGA_CYMA pal=1 pal=2 pal=3 pal=4
        CGA_CYMA dither=1 | size=1
        EGA_SIXTEEN pal=1 pal=2
        GRITTY_STREET tint=1 | cast=1 cast=2 cast=3
        ANIME_SKY_GRADE sky=1 | hue=0.75
        COZY_LAMP warm=1 | @shade
        SUMMER_MEADOW_GRADE lush=1 | green=0.45
        NUCLEAR_WINTER ash=1 | size=4 wind=1 @flake
        COLOR_BANDING mode=2 dither=1
        PRISM_RIM_COLORS bands=3 palette=1 palette=2 sat=0
    """)

    @Test fun moodAndFaultSettings() = SettingsCheck.run("""
        COZY_LAMP reach=0.3
        OVERCAST_MOOD size=0.3 sat=0 contrast=0
        SUMMER_MEADOW_GRADE sun=1
        SUMMER_MEADOW_GRADE sun=1 | angle=90
        DESERT_MIRAGE size=4 haze=1
        ARCTIC_CLEAN sat=0 frost=1
        MIDNIGHT_WASH side=1 vig=1
        MIDNIGHT_WASH side=1 | angle=90
        CANDY_SHOP_GRADE sparkle=1 | size=4 shape=1 @spark
        APOCALYPSE_ORANGE from=1 from=2 size=0.3 sat=1
        HORROR_GREEN hue=1 hue=2 hue=3 contrast=1 grain=1
        GIALLO_RED contrast=0 soft=0
        DEAD_BACKLIGHT side=1 side=2 side=3 @glow
        INTERLACE_COMB dir=1 dark=0
        PULLDOWN_JUDDER axis=2 axis=3 rhythm=1 rhythm=2
        CRT_WARMUP axis=1 thick=8
        GAMMA_MISMATCH cast=1 cast=2 cast=3 lift=1
    """)

    @Test fun moodAndFaultSettingsOnDetail() = detailed("""
        GIALLO_RED red=1 | @key
    """)

    @Test fun cameraAndMemeSettings() = SettingsCheck.run("""
        FILTER_SPIN dark=1
        FILTER_SPIN spread=1 dark=1 | angle=90
        GEL_FLASH_RIM angle=90 order=1 fill=1
        ND_FADE shape=1 shape=2 @tint
        TIMELAPSE_RAMP sharp=1 night=1 night=2 stars=1
        PHOTO_BURST_FLASH speed=1 blade=1 | dir=2 dir=3 dir=4 @flash
        DEAD_INSIDE from=1 from=2 size=4 dark=1
        YOU_DIED msg=1 msg=2 pos=-0.5 @band
        BACKROOMS_HUM print=1 print=2 print=3 vig=1
        LIMINAL_FLUORESCENT dir=1 dir=2 dir=3 tubes=3
        EDGE_TINT width=1 dim=1
        FLAT_AREA_TINT where=1 keep=0
    """)

    @Test fun colorPassSettingsOnDetail() = detailed("""
        DETAIL_COLOR_POP size=5 light=1
        COLOR_DRIP_DOWN dir=1 dir=2 dir=3 vary=0
        BLEED_RIGHT angle=90 both=1
        BLEED_UP dir=1 dir=2 dir=3 boost=2.5
        CHROMA_SUBSAMPLE shift=1 boost=3
    """)

    @Test fun displayAndPrinterSettings() = SettingsCheck.run("""
        VECTOR_DISPLAY size=4 dir=1 dir=2 dir=3 ghost=1
        PLASMA_PANEL shape=1 shape=2 shape=3 own=1
        VFD_DISPLAY shape=1 shape=2 mesh=1
        NIXIE_GLOW size=4 mesh=1
        DOT_MATRIX_PRINT bars=1 bars=2 bars=3 worn=1
        THERMAL_PRINTER tear=1
        FAX_MACHINE speed=0 | @ink @paper
        TELETEXT_BLOCKS one=1 one=2 @back
        TUBE_BLOOM vig=0 scan=1 @glow
        DREAMY_HAZE angle=90 cast=1
    """)

    @Test fun displayAndPrinterSettingsOnDetail() = detailed("""
        THERMAL_PRINTER dead=0.3
        FAX_MACHINE speed=0 | tone=1
        DOT_MATRIX_PRINT worn=1
    """)

    private val fills = intArrayOf(0xFF2A62C8.toInt(), 0xFF7A3020.toInt(), 0xFF3FA045.toInt(), 0xFF707070.toInt(), 0xFFF2F2EA.toInt())

    /** As [SettingsCheck.run], but each setting must show on at least one of the outlined stars. */
    private fun detailed(table: String) {
        val bad = ArrayList<String>()
        for (line in table.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }) {
            val type = ModType.valueOf(line.substringBefore(' '))
            val rest = line.substringAfter(' ')
            val base = words(rest.substringBefore('|', "")).fold(VisualMod.create(type)) { m, w -> with(m, w, bad) }
            val plain = shots(base)
            for (w in words(rest.substringAfter('|'))) {
                val m = with(base, w, bad)
                val now = shots(m)
                if (now.indices.all { now[it].contentEquals(plain[it]) }) bad += "$type $w changes nothing"
                else if (!LoopSeam.closes(m)) bad += "$type $w: the loop jumps"
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private fun words(s: String) = s.split(' ').filter { it.isNotEmpty() }

    private fun with(m: VisualMod, word: String, bad: MutableList<String>): VisualMod {
        if (word.startsWith("@")) {
            val key = word.drop(1)
            if (m.spec.color(key) == null) bad += "${m.type} has no color $key"
            return m.copy(colors = m.colors + (key to 0xFF12D36B.toInt()))
        }
        val key = word.substringBefore('='); val v = word.substringAfter('=').toFloat()
        val p = m.spec.param(key)
        if (p == null) bad += "${m.type} has no $key" else if (v < p.min || v > p.max) bad += "${m.type} $key=$v is out of range"
        return m.copy(params = m.params + (key to v))
    }

    private fun shots(m: VisualMod): List<IntArray> = fills.flatMap { fill ->
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 12), elements = listOf(
            Element(
                id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat(), "stroke" to 0.5f), shapeColors = mapOf("fill" to fill),
                transform = Transform(x = 0.5f, y = 0.5f, size = 0.55f), mods = listOf(m),
            ),
        ))
        listOf(0, 1, 4, 7).map { f ->
            val b = FrameRenderer(112, allowGpu = false).render(StickerSource { null }, d, f, 12)
            IntArray(112 * 112).also { b.getPixels(it, 0, 112, 0, 0, 112, 112) }
        }
    }
}
