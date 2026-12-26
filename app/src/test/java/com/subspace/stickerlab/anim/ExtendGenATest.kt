package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The added settings of the fifth, eleventh and twelfth sets change the picture and keep the loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendGenATest {
    private val renderer = FrameRenderer(96, allowGpu = false)

    private fun shot(type: ModType, params: Map<String, Float>, frame: Int): Bitmap {
        val m = VisualMod.create(type).copy(params = params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 16), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), mods = listOf(m)),
        ))
        return renderer.render(StickerSource { null }, d, frame, 16)
    }

    /** Pixels that differ by more than rounding. */
    private fun apart(a: Bitmap, b: Bitmap): Int {
        val x = IntArray(a.width * a.height); val y = IntArray(x.size)
        a.getPixels(x, 0, a.width, 0, 0, a.width, a.height); b.getPixels(y, 0, b.width, 0, 0, b.width, b.height)
        return x.indices.count { i -> (0..3).any { abs(((x[i] ushr it * 8) and 255) - ((y[i] ushr it * 8) and 255)) > 24 } }
    }

    @Test fun newSettingsChangeThePictureAndLoop() {
        val bad = ArrayList<String>()
        for ((type, params) in CASES) {
            for (k in params.keys) assertTrue("$type has no $k", ModSpecs.spec(type).param(k) != null)
            if (FRAMES.all { shot(type, params, it).sameAs(shot(type, emptyMap(), it)) }) bad += "$type $params: no change"
            val off = apart(shot(type, params, 0), shot(type, params, 16))
            if (off > 20) bad += "$type $params: loop off in $off pixels"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private companion object {
        val FRAMES = listOf(1, 3, 5, 9, 13)

        private fun c(t: ModType, vararg p: Pair<String, Number>) = t to p.associate { it.first to it.second.toFloat() }

        val CASES = listOf(
            c(ModType.SEARCHLIGHTS, "from" to 1), c(ModType.SEARCHLIGHTS, "swing" to 1), c(ModType.SEARCHLIGHTS, "two" to 1),
            c(ModType.SUNBURST, "fill" to 0.25f), c(ModType.SUNBURST, "swirl" to 0.8f), c(ModType.SUNBURST, "two" to 1),
            c(ModType.ICE_CUBE, "round" to 2.5f), c(ModType.SMOKE_WISPS, "wind" to 0.8f), c(ModType.SMOKE_WISPS, "rise" to 0.4f),
            c(ModType.SMOKE_WISPS, "sway" to 3), c(ModType.SPARK_SHOWER, "aim" to 0), c(ModType.SPARK_SHOWER, "gravity" to 0),
            c(ModType.SPARK_SHOWER, "tail" to 0.12f), c(ModType.DOUBLE_VISION, "copies" to 4), c(ModType.DOUBLE_VISION, "look" to 1),
            c(ModType.CLONE_RING, "flat" to 0.7f), c(ModType.CLONE_RING, "turn" to 1), c(ModType.STACK_COPIES, "tint" to 0),
            c(ModType.STACK_COPIES, "hueStep" to 0.25f), c(ModType.STACK_COPIES, "shrink" to 0.12f),
            c(ModType.CLOCK_WIPE, "hands" to 3), c(ModType.BLINDS, "open" to 1), c(ModType.CIRCLE_WIPE, "stretch" to 0.8f),
            c(ModType.CIRCLE_WIPE, "shape" to 3, "turn" to 60), c(ModType.BEAT_ZOOM, "twist" to 25), c(ModType.BEAT_ZOOM, "snap" to 2),
            c(ModType.TWIST_3D, "axis" to 1), c(ModType.BLACK_HOLE, "swirl" to -1.5f), c(ModType.PAPER_FOLD, "axis" to 1),
            c(ModType.PIXEL_SCATTER, "way" to 1), c(ModType.PIXEL_SCATTER, "way" to 2), c(ModType.PIXEL_SCATTER, "way" to 3),
            c(ModType.BINOCULARS, "gap" to 0.2f), c(ModType.HEART_EYES, "shape" to 1), c(ModType.HEART_EYES, "shape" to 2),
            c(ModType.SLEEPY_ZZZ, "drift" to -1.5f), c(ModType.MUSIC_NOTES, "look" to 1), c(ModType.PARTY_HAT, "pattern" to 1),
            c(ModType.PARTY_HAT, "pattern" to 2), c(ModType.TYPING_DOTS, "dots" to 5), c(ModType.LIKE_POPS, "shape" to 1),
            c(ModType.LIKE_POPS, "shape" to 2), c(ModType.LIKE_POPS, "plus" to 0), c(ModType.SUBTITLES, "lift" to 0.6f),
            c(ModType.HEALTH_BAR, "parts" to 5), c(ModType.AURORA_SKY, "bands" to 3), c(ModType.MONEY_RAIN, "wind" to 0.8f),
            c(ModType.STREAMERS, "curl" to 3), c(ModType.STREAMERS, "way" to 1), c(ModType.FILM_STRIP, "sides" to 1),

            c(ModType.STRING_ART, "frame" to 1), c(ModType.STRING_ART, "frame" to 2), c(ModType.MOIRE, "pattern" to 1),
            c(ModType.WORD_FILL, "angle" to 35), c(ModType.WORD_FILL, "spacing" to 1.8f), c(ModType.SEQUIN_FLIP, "shape" to 1),
            c(ModType.SEQUIN_FLIP, "shape" to 2), c(ModType.LIQUID_FILL, "bubbles" to 0), c(ModType.LIQUID_FILL, "two" to 1),
            c(ModType.MORPH_SHAPE, "shape" to 5), c(ModType.MORPH_SHAPE, "shape" to 6), c(ModType.MORPH_SHAPE, "shape" to 7),
            c(ModType.ONION_SKIN, "spread" to 1), c(ModType.ZOETROPE, "view" to 0.6f),
            c(ModType.SNOW_GLOBE, "flakes" to 1), c(ModType.SNOW_GLOBE, "flakes" to 2), c(ModType.SNOW_GLOBE, "flakes" to 3),
            c(ModType.PORTAL, "side" to 1), c(ModType.PUNCH_THROUGH, "points" to 7), c(ModType.RADAR_REVEAL, "arms" to 3),
            c(ModType.EYE_BLINK, "way" to 1), c(ModType.FLIP_TILES, "order" to 3), c(ModType.FLIP_TILES, "order" to 4),
            c(ModType.FLOCK_AWAY, "kind" to 2), c(ModType.HOLO_PROJECTOR, "spacing" to 3), c(ModType.TRACTOR_BEAM, "lights" to 9),

            c(ModType.LASER_SHOW, "fan" to 0.3f), c(ModType.TV_GLOW, "hue" to 1), c(ModType.TV_GLOW, "from" to 2),
            c(ModType.CAR_HEADLIGHTS, "way" to 1), c(ModType.CAR_HEADLIGHTS, "road" to 0.3f), c(ModType.LIGHTHOUSE, "beams" to 3),
            c(ModType.PRISM_LIGHT, "reverse" to 1), c(ModType.PRISM_LIGHT, "gap" to 4), c(ModType.STAGE_WASH, "colors" to 1),
            c(ModType.STAGE_WASH, "below" to 1), c(ModType.RED_ALERT, "bar" to 2.5f), c(ModType.MIRROR_BALL, "shape" to 1),
            c(ModType.MIRROR_BALL, "shape" to 2), c(ModType.SWINGING_LAMP, "cord" to 0.7f), c(ModType.FLASHLIGHT, "path" to 1),
            c(ModType.FLASHLIGHT, "path" to 2), c(ModType.SUNRISE, "x" to 0.1f), c(ModType.GOBO_LIGHT, "shape" to 5, "speed" to 0),
            c(ModType.GOBO_LIGHT, "shape" to 6, "speed" to 0), c(ModType.CUE_MARKS, "corner" to 3), c(ModType.GATE_HAIR, "count" to 4),
            c(ModType.LENS_BUG, "count" to 3),

            c(ModType.VIEWFINDER, "divide" to 5), c(ModType.TELESCOPE, "look" to 1), c(ModType.TELESCOPE, "look" to 2),
            c(ModType.PHONE_FRAME, "camera" to 3), c(ModType.PICTURE_IN_PICTURE, "shape" to 1), c(ModType.INSTANT_REPLAY, "slant" to 30),
            c(ModType.PILLARBOX_BLUR, "zoom" to 2),

            c(ModType.POCKET_LCD, "screen" to 2), c(ModType.MARCHING_ANTS, "duty" to 0.85f), c(ModType.SCREEN_TEAR, "dir" to 1),
            c(ModType.OUT_OF_BOUNDS, "border" to 3), c(ModType.TORN_HALF, "jag" to 3), c(ModType.TORN_HALF, "teeth" to 40),
            c(ModType.NIGHT_DRIVE, "way" to 1), c(ModType.FIREWORK_GLOW, "colors" to 1), c(ModType.DEAD_PIXELS, "across" to 1),
            c(ModType.AUTO_EXPOSURE, "swings" to 5), c(ModType.OLD_TV, "look" to 3), c(ModType.AUDIENCE, "rows" to 3),
            c(ModType.PLANE_WINDOW, "tall" to 1),
        )
    }
}
