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

    private fun shot(type: EffectType, params: Map<String, Float>, frame: Int): Bitmap {
        val m = Effect.create(type).copy(params = params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 16), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), mods = listOf(m)),
        ))
        return renderer.render(ImageSource { null }, d, frame, 16)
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
            for (k in params.keys) assertTrue("$type has no $k", EffectSpecs.spec(type).param(k) != null)
            if (FRAMES.all { shot(type, params, it).sameAs(shot(type, emptyMap(), it)) }) bad += "$type $params: no change"
            val off = apart(shot(type, params, 0), shot(type, params, 16))
            if (off > 20) bad += "$type $params: loop off in $off pixels"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private companion object {
        val FRAMES = listOf(1, 3, 5, 9, 13)

        private fun c(t: EffectType, vararg p: Pair<String, Number>) = t to p.associate { it.first to it.second.toFloat() }

        val CASES = listOf(
            c(EffectType.SEARCHLIGHTS, "from" to 1), c(EffectType.SEARCHLIGHTS, "swing" to 1), c(EffectType.SEARCHLIGHTS, "two" to 1),
            c(EffectType.SUNBURST, "fill" to 0.25f), c(EffectType.SUNBURST, "swirl" to 0.8f), c(EffectType.SUNBURST, "two" to 1),
            c(EffectType.ICE_CUBE, "round" to 2.5f), c(EffectType.SMOKE_WISPS, "wind" to 0.8f), c(EffectType.SMOKE_WISPS, "rise" to 0.4f),
            c(EffectType.SMOKE_WISPS, "sway" to 3), c(EffectType.SPARK_SHOWER, "aim" to 0), c(EffectType.SPARK_SHOWER, "gravity" to 0),
            c(EffectType.SPARK_SHOWER, "tail" to 0.12f), c(EffectType.DOUBLE_VISION, "copies" to 4), c(EffectType.DOUBLE_VISION, "look" to 1),
            c(EffectType.CLONE_RING, "flat" to 0.7f), c(EffectType.CLONE_RING, "turn" to 1), c(EffectType.STACK_COPIES, "tint" to 0),
            c(EffectType.STACK_COPIES, "hueStep" to 0.25f), c(EffectType.STACK_COPIES, "shrink" to 0.12f),
            c(EffectType.CLOCK_WIPE, "hands" to 3), c(EffectType.BLINDS, "open" to 1), c(EffectType.CIRCLE_WIPE, "stretch" to 0.8f),
            c(EffectType.CIRCLE_WIPE, "shape" to 3, "turn" to 60), c(EffectType.BEAT_ZOOM, "twist" to 25), c(EffectType.BEAT_ZOOM, "snap" to 2),
            c(EffectType.TWIST_3D, "axis" to 1), c(EffectType.BLACK_HOLE, "swirl" to -1.5f), c(EffectType.PAPER_FOLD, "axis" to 1),
            c(EffectType.PIXEL_SCATTER, "way" to 1), c(EffectType.PIXEL_SCATTER, "way" to 2), c(EffectType.PIXEL_SCATTER, "way" to 3),
            c(EffectType.BINOCULARS, "gap" to 0.2f), c(EffectType.HEART_EYES, "shape" to 1), c(EffectType.HEART_EYES, "shape" to 2),
            c(EffectType.SLEEPY_ZZZ, "drift" to -1.5f), c(EffectType.MUSIC_NOTES, "look" to 1), c(EffectType.PARTY_HAT, "pattern" to 1),
            c(EffectType.PARTY_HAT, "pattern" to 2), c(EffectType.TYPING_DOTS, "dots" to 5), c(EffectType.LIKE_POPS, "shape" to 1),
            c(EffectType.LIKE_POPS, "shape" to 2), c(EffectType.LIKE_POPS, "plus" to 0), c(EffectType.SUBTITLES, "lift" to 0.6f),
            c(EffectType.HEALTH_BAR, "parts" to 5), c(EffectType.AURORA_SKY, "bands" to 3), c(EffectType.MONEY_RAIN, "wind" to 0.8f),
            c(EffectType.STREAMERS, "curl" to 3), c(EffectType.STREAMERS, "way" to 1), c(EffectType.FILM_STRIP, "sides" to 1),

            c(EffectType.STRING_ART, "frame" to 1), c(EffectType.STRING_ART, "frame" to 2), c(EffectType.MOIRE, "pattern" to 1),
            c(EffectType.WORD_FILL, "angle" to 35), c(EffectType.WORD_FILL, "spacing" to 1.8f), c(EffectType.SEQUIN_FLIP, "shape" to 1),
            c(EffectType.SEQUIN_FLIP, "shape" to 2), c(EffectType.LIQUID_FILL, "bubbles" to 0), c(EffectType.LIQUID_FILL, "two" to 1),
            c(EffectType.MORPH_SHAPE, "shape" to 5), c(EffectType.MORPH_SHAPE, "shape" to 6), c(EffectType.MORPH_SHAPE, "shape" to 7),
            c(EffectType.ONION_SKIN, "spread" to 1), c(EffectType.ZOETROPE, "view" to 0.6f),
            c(EffectType.SNOW_GLOBE, "flakes" to 1), c(EffectType.SNOW_GLOBE, "flakes" to 2), c(EffectType.SNOW_GLOBE, "flakes" to 3),
            c(EffectType.PORTAL, "side" to 1), c(EffectType.PUNCH_THROUGH, "points" to 7), c(EffectType.RADAR_REVEAL, "arms" to 3),
            c(EffectType.EYE_BLINK, "way" to 1), c(EffectType.FLIP_TILES, "order" to 3), c(EffectType.FLIP_TILES, "order" to 4),
            c(EffectType.FLOCK_AWAY, "kind" to 2), c(EffectType.HOLO_PROJECTOR, "spacing" to 3), c(EffectType.TRACTOR_BEAM, "lights" to 9),

            c(EffectType.LASER_SHOW, "fan" to 0.3f), c(EffectType.TV_GLOW, "hue" to 1), c(EffectType.TV_GLOW, "from" to 2),
            c(EffectType.CAR_HEADLIGHTS, "way" to 1), c(EffectType.CAR_HEADLIGHTS, "road" to 0.3f), c(EffectType.LIGHTHOUSE, "beams" to 3),
            c(EffectType.PRISM_LIGHT, "reverse" to 1), c(EffectType.PRISM_LIGHT, "gap" to 4), c(EffectType.STAGE_WASH, "colors" to 1),
            c(EffectType.STAGE_WASH, "below" to 1), c(EffectType.RED_ALERT, "bar" to 2.5f), c(EffectType.MIRROR_BALL, "shape" to 1),
            c(EffectType.MIRROR_BALL, "shape" to 2), c(EffectType.SWINGING_LAMP, "cord" to 0.7f), c(EffectType.FLASHLIGHT, "path" to 1),
            c(EffectType.FLASHLIGHT, "path" to 2), c(EffectType.SUNRISE, "x" to 0.1f), c(EffectType.GOBO_LIGHT, "shape" to 5, "speed" to 0),
            c(EffectType.GOBO_LIGHT, "shape" to 6, "speed" to 0), c(EffectType.CUE_MARKS, "corner" to 3), c(EffectType.GATE_HAIR, "count" to 4),
            c(EffectType.LENS_BUG, "count" to 3),

            c(EffectType.VIEWFINDER, "divide" to 5), c(EffectType.TELESCOPE, "look" to 1), c(EffectType.TELESCOPE, "look" to 2),
            c(EffectType.PHONE_FRAME, "camera" to 3), c(EffectType.PICTURE_IN_PICTURE, "shape" to 1), c(EffectType.INSTANT_REPLAY, "slant" to 30),
            c(EffectType.PILLARBOX_BLUR, "zoom" to 2),

            c(EffectType.POCKET_LCD, "screen" to 2), c(EffectType.MARCHING_ANTS, "duty" to 0.85f), c(EffectType.SCREEN_TEAR, "dir" to 1),
            c(EffectType.OUT_OF_BOUNDS, "border" to 3), c(EffectType.TORN_HALF, "jag" to 3), c(EffectType.TORN_HALF, "teeth" to 40),
            c(EffectType.NIGHT_DRIVE, "way" to 1), c(EffectType.FIREWORK_GLOW, "colors" to 1), c(EffectType.DEAD_PIXELS, "across" to 1),
            c(EffectType.AUTO_EXPOSURE, "swings" to 5), c(EffectType.OLD_TV, "look" to 3), c(EffectType.AUDIENCE, "rows" to 3),
            c(EffectType.PLANE_WINDOW, "tall" to 1),
        )
    }
}
