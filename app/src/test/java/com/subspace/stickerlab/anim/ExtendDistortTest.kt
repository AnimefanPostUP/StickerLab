package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the warps, wipes and smears: each changes the picture and the loop still repeats. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendDistortTest {
    private fun shot(type: EffectType, params: Map<String, Float>, i: Int): Bitmap {
        val base = Effect.create(type)
        val m = base.copy(params = base.params + params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 16), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.55f), mods = listOf(m)),
        ))
        return FrameRenderer(96, allowGpu = false).render(ImageSource { null }, d, i, 16)
    }

    private val failures = ArrayList<String>()

    /** [set] draws unlike the settings [with] in some frame, and the loop closes. */
    private fun changes(type: EffectType, set: Map<String, Float>, with: Map<String, Float> = emptyMap()) {
        val differs = listOf(1, 3, 5, 9, 11, 13, 15).any { !shot(type, with, it).sameAs(shot(type, with + set, it)) }
        if (!differs) failures += "$type $set draws as before"
        if (!shot(type, with + set, 0).sameAs(shot(type, with + set, 16)) && !LoopSeam.closes(Effect.create(type).let { it.copy(params = it.params + with + set) }, 0.55f)) failures += "$type $set does not loop"
    }

    private fun each(type: EffectType, vararg set: Pair<String, Float>, with: Map<String, Float> = emptyMap()) {
        for (s in set) changes(type, mapOf(s), with)
    }

    private fun done() = assertTrue(failures.joinToString("\n"), failures.isEmpty())

    @Test fun warps() {
        each(EffectType.PINCH_PULSE, "shape" to 1f)
        each(EffectType.VORTEX_RINGS, "shape" to 1f, "flow" to 1f)
        each(EffectType.JELLO, "fixed" to 1f, "fixed" to 2f, "fixed" to 3f, "lag" to 0f)
        each(EffectType.SQUASH_WAVE, "dir" to 1f)
        each(EffectType.SHOCKWAVE, "shape" to 2f, "rings" to 3f, "flash" to 1f)
        each(EffectType.TAFFY, "angle" to 90f, "neck" to 0.8f)
        each(EffectType.MAGNIFIER, "shape" to 1f, "path" to 1f, "path" to 2f, "path" to 3f, "rim" to 0.25f)
        each(EffectType.GLASS_BLOCKS, "layout" to 1f, "layout" to 2f, "grout" to 0.7f)
        each(EffectType.RIBBED_GLASS, "dir" to 2f, "dir" to 3f, "dir" to 4f, "shine" to 1f)
        each(EffectType.FUNHOUSE, "dir" to 1f)
        each(EffectType.SPHERE_SPIN, "tilt" to 45f)
        each(EffectType.CYLINDER_SPIN, "axis" to 1f)
        each(EffectType.WAVING_FLAG, "pole" to 1f, "pole" to 2f, "pole" to 3f, "shade" to 1f)
        each(EffectType.LIQUID_WOBBLE, "axis" to 1f, "axis" to 2f, "seed" to 5f)
        each(EffectType.STRETCH_SMEAR, "dir" to 4f, "dir" to 5f, "position" to 0.2f, "fade" to 1f)
        each(EffectType.SLICE_SHIFT, "dir" to 1f, "dir" to 2f, "dir" to 3f, "alt" to 0f)
        each(EffectType.BUBBLE_LENSES, "layout" to 1f, "order" to 1f, "order" to 2f)
        each(EffectType.SPIRAL_WARP, "curve" to 1f, "curve" to 2f)
        each(EffectType.WIND_BLOW, "fixed" to 1f, "fixed" to 2f, "fixed" to 3f, "flutter" to 1f)
        each(EffectType.QUAKE_SPLIT, "dir" to 1f, "light" to 1f)
        each(EffectType.CRACKED_GLASS, "edges" to -1f)
        each(EffectType.LINE_BOIL, "axis" to 1f, "axis" to 2f, "seed" to 5f)
        each(EffectType.TILE_SHUFFLE, "flip" to 1f, "flip" to 2f, "flip" to 3f, "gap" to 0.6f, with = mapOf("amount" to 1f))
        each(EffectType.RING_ROTATE, "shape" to 1f)
        each(EffectType.BLOCK_GLITCH, "dir" to 1f, "tint" to 1f)
        each(EffectType.V_ROLL, "dir" to 1f)
        each(EffectType.DOLLY_ZOOM, "falloff" to 3f)
        each(EffectType.WHIP_PAN, "blur" to 3f)
        done()
    }

    @Test fun wipes() {
        each(EffectType.HEART_WIPE, "angle" to 60f)
        each(EffectType.STAR_WIPE, "inner" to 0.8f, "spin" to 1f)
        each(EffectType.DIAMOND_WIPE, "aspect" to 2f, "angle" to 30f)
        each(EffectType.CHECKER_WIPE, "shape" to 1f, "shape" to 2f)
        each(EffectType.SPIRAL_WIPE, "arms" to 3f, "way" to 1f)
        each(EffectType.BARN_DOORS, "from" to 1f)
        each(EffectType.ZIGZAG_WIPE, "height" to 2.5f)
        each(EffectType.WAVE_WIPE, "height" to 2.5f)
        each(EffectType.PINWHEEL_WIPE, "way" to 1f, "twist" to 0.8f)
        each(EffectType.INK_REVEAL, "rough" to 0.2f)
        each(EffectType.BRUSH_REVEAL, "dir" to 1f)
        each(EffectType.MELT_AWAY, "dir" to 1f)
        each(EffectType.ZOOM_POP, "axis" to 1f, "axis" to 2f, "bounce" to 3f)
        each(EffectType.SPIN_IN, "axis" to 1f, "axis" to 2f)
        each(EffectType.UNFOLD, "from" to 1f, "from" to 2f, "from" to 3f)
        each(EffectType.BUBBLE_REVEAL, "shape" to 1f)
        each(EffectType.GLITCH_IN, "dir" to 1f)
        each(EffectType.CAMERA_SHUTTER, "twist" to -2f)
        each(EffectType.CURTAINS, "dir" to 1f, "dir" to 2f, "shade" to 0f)
        each(EffectType.TV_ON_OFF, "axis" to 1f, "flash" to 0f)
        done()
    }

    @Test fun smears() {
        for (t in listOf(EffectType.PIXEL_SMEAR, EffectType.DRIFT_AWAY, EffectType.WIND_STREAKS, EffectType.MELT_SMEAR, EffectType.ECHO_SMEAR, EffectType.SAND_BLOW, EffectType.GLITCH_DRAG, EffectType.INK_BLEED)) {
            changes(t, mapOf("tint" to 1f))
        }
        each(EffectType.WIND_STREAKS, "dash" to 3f)
        each(EffectType.ECHO_SMEAR, "sway" to 0.8f)
        each(EffectType.CHROMA_SMEAR, "order" to 1f, "order" to 2f)
        each(EffectType.DITHER_SMEAR, "pattern" to 1f, "pattern" to 2f)
        each(EffectType.GLITCH_DRAG, "steps" to 1f)
        done()
    }

    @Test fun pixelEffectsAndTransitions() {
        each(EffectType.DISSOLVE, "order" to 1f, "order" to 2f, "order" to 3f)
        each(EffectType.WIPE, "exit" to 1f)
        each(EffectType.SHATTER, "shape" to 1f, "shape" to 2f, "shape" to 3f)
        each(EffectType.DISINTEGRATE, "gravity" to 1f, "tint" to 1f)
        each(EffectType.DRAW_ON, "start" to 90f, "way" to 1f, "way" to 2f)
        each(EffectType.SCAN_REVEAL, "axis" to 1f, "lines" to 1f)
        each(EffectType.DRIP, "dir" to 1f, "dir" to 2f, "dir" to 3f)
        each(EffectType.HEAT_HAZE, "axis" to 1f, "axis" to 2f)
        each(EffectType.PIXEL_SORT, "by" to 1f, "by" to 4f)
        each(EffectType.FEEDBACK, "drift" to 1f)
        each(EffectType.POLAR, "angle" to 90f, "wraps" to 3f)
        each(EffectType.ROLLING_SHUTTER, "axis" to 1f, "waves" to 7f)
        each(EffectType.TILE, "layout" to 1f, "layout" to 2f, "tilt" to 30f)
        done()
    }

    @Test fun reactions() {
        each(EffectType.EMOTION_MARK, "angle" to 45f)
        each(EffectType.SYMBOL_POP, "wobble" to 45f, "count" to 3f)
        each(EffectType.DIZZY, "angle" to 45f, "flat" to 1f, "two" to 1f)
        each(EffectType.STEAM, "fan" to 3f, "reach" to 8f)
        each(EffectType.ACTION_BURST, "depth" to 0.8f, "aspect" to 2f)
        each(EffectType.SUNGLASSES, "angle" to 30f, "from" to 1f)
        each(EffectType.LASER_EYES, "diverge" to 30f, "length" to 0.2f)
        each(EffectType.BASS_BOOST, "shake" to 1f)
        each(EffectType.THUMB_SHOCK, "shape" to 2f, "angle" to 90f)
        each(EffectType.CURSED, "warp" to 1f, "warp" to 2f)
        each(EffectType.BIG_EYES, "angle" to 30f, "which" to 1f)
        each(EffectType.REC_FRAME, "style" to 1f, "style" to 2f, "lineW" to 3f)
        each(EffectType.PHOTO_FRAME, "angle" to 20f)
        done()
    }
}
