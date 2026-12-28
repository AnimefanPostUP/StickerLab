package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the light, fire, overlay and camera effects: each changes the picture and loops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendLightTest {
    private fun shot(type: EffectType, params: Map<String, Float>, colors: Map<String, Int>, frame: Int): Bitmap {
        val m = Effect.create(type).let { it.copy(params = it.params + params, colors = it.colors + colors) }
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.45f), mods = listOf(m)),
        ))
        return FrameRenderer(128, allowGpu = false).render(ImageSource { null }, d, frame, 8)
    }

    private val problems = ArrayList<String>()
    private val green = 0xFF00FF40.toInt()
    private val blue = 0xFF2040FF.toInt()

    /**
     * Each of [changes] on its own (on top of [base]) draws something else than [base] does, and
     * with all of the loop's end equal to its start.
     */
    private fun check(type: EffectType, vararg changes: Pair<String, Any>, base: Map<String, Float> = emptyMap()) {
        val spec = EffectSpecs.spec(type)
        val frames = intArrayOf(0, 1, 3, 6, 7)
        val before = frames.map { shot(type, base, emptyMap(), it) }
        for ((key, v) in changes) {
            val color = spec.color(key) != null
            if (!color && spec.param(key) == null) { problems += "$type has no $key"; continue }
            val p = if (color) base else base + (key to (v as Number).toFloat())
            val c = if (color) mapOf(key to v as Int) else emptyMap()
            val after = frames.map { shot(type, p, c, it) }
            if (frames.indices.all { before[it].sameAs(after[it]) }) problems += "$type $key changes nothing"
            if (!shot(type, p, c, 8).sameAs(after[0]) && !LoopSeam.closes(Effect.create(type).let { it.copy(params = it.params + p, colors = it.colors + c) }, 0.45f)) problems += "$type $key does not loop"
        }
    }

    private fun done() = assertTrue(problems.joinToString("\n"), problems.isEmpty())

    @Test fun lights() {
        check(EffectType.BLOOM, "color" to green, base = mapOf("threshold" to 0.1f))
        check(EffectType.HALATION, "color" to green, base = mapOf("threshold" to 0.1f))
        check(EffectType.DISCO_LIGHTS, "palette" to 1, "move" to 1, "move" to 2)
        check(EffectType.DISCO_LIGHTS, "a" to green, "b" to green, base = mapOf("palette" to 1f))
        check(EffectType.POLICE_LIGHTS, "layout" to 1, "pattern" to 1, "pattern" to 2, "left" to green, "right" to green, base = mapOf("speed" to 3f))
        check(EffectType.NEON_FLICKER, "drop" to 1f, "color2" to green)
        check(EffectType.CANDLELIGHT, "shade" to 1f, "sway" to 1f, "stretch" to 1f)
        check(EffectType.GLINTS, "shape" to 1, "shape" to 2, "shape" to 3, "shape" to 4, "turn" to 30f, "rainbow" to 1, base = mapOf("threshold" to 0.1f, "size" to 1f, "count" to 20f))
        check(EffectType.GLINTS, "threshold" to 0.9f)
        check(EffectType.WINDOW_LIGHT, "panes" to 1, "panes" to 2, "panes" to 3, "panes" to 4, "bar" to 3f, "soft" to 4f, base = mapOf("size" to 0f))
        check(EffectType.FIRELIGHT, "from" to 1, "from" to 2, "from" to 3, "reach" to 2.5f)
        check(EffectType.UNDERLIGHT, "from" to 1, "from" to 2, "from" to 3, "lift" to 0.7f)
        check(EffectType.AURA, "waves" to 5, "rise" to 1f, "color2" to green)
        check(EffectType.POWER_AURA, "streak" to 3f, "stretch" to 3f, "fill" to 0.9f, "core" to green, "dir" to 1)
        check(EffectType.RAINBOW_GLOW, "bands" to 3, "mode" to 1)
        check(EffectType.SWING_SHADOW, "angle" to 0f, "arc" to 150f, "motion" to 1)
        check(EffectType.PRISM_EDGES, "colors" to 3, "angle" to 70f, "split" to 1)
        check(EffectType.DAPPLED_LIGHT, "cover" to 0.9f, "soft" to 4f, "shade" to 0.9f)
        check(EffectType.CAMERA_FLASH, "color" to green, "fade" to 3f, "pattern" to 1)
        check(EffectType.HALFTONE_SHADOW, "shape" to 1, "shape" to 2, "shape" to 3, "shape" to 4, "grid" to 10f, "fill" to 0.6f, base = mapOf("distance" to 1f, "size" to 1f))
        done()
    }

    @Test fun fire() {
        check(EffectType.BLAZE, "sway" to 4f)
        check(EffectType.SPIRIT_FLAME, "sway" to 3f, "waves" to 3f)
        check(EffectType.CARTOON_FIRE, "inkW" to 3f, "point" to 3f)
        check(EffectType.PIXEL_FIRE, "frames" to 3)
        check(EffectType.BURNING_UP, "cracks" to 3f, "charColor" to blue)
        check(EffectType.RED_HOT, "depth" to 0.5f)
        check(EffectType.RISING_GLOW, "wavelen" to 3f, "sway" to 4f)
        check(EffectType.LIGHT_BEAMS, "vary" to 0f, "core" to green)
        check(EffectType.FIRE_SPARKS, "trail" to 5f, "wobble" to 1f, base = mapOf("density" to 1f))
        check(EffectType.SMOKY_FLAME, "sway" to 4f)
        done()
    }

    @Test fun skyAndWater() {
        check(EffectType.GOD_RAYS, "vary" to 1f, "inner" to 0.5f, "color2" to green)
        check(EffectType.GOD_RAYS, "color2" to green, base = mapOf("speed" to 1f, "rays" to 7f))
        check(EffectType.LIGHTNING, "path" to 1, "path" to 2, "path" to 3, "glow" to 3f, "core" to green)
        check(EffectType.FLAME_OUTLINE, "sway" to 5f, "mid" to green)
        check(EffectType.FROST, "size" to 3f, "from" to 1, "from" to 2, "from" to 3)
        check(EffectType.SLIME, "from" to 1, "blob" to 2.5f, "shine" to green)
        check(EffectType.WEATHER, "dir" to 1, "sway" to 3f, "own" to 1, base = mapOf("kind" to 1f))
        check(EffectType.WEATHER, "spin" to 3, base = mapOf("kind" to 6f))
        check(EffectType.REFLECTION, "wave" to 3f)
        check(EffectType.CAUSTICS, "angle" to 40f, "edge" to 0.3f, "deep" to green)
        check(EffectType.STARFIELD, "shape" to 1, "shape" to 2, "shape" to 3, "spikes" to 3f, "colored" to 1, base = mapOf("size" to 1f))
        check(EffectType.STARFIELD, "reverse" to 1, "vertical" to 1, base = mapOf("motion" to 2f))
        done()
    }

    @Test fun overlays() {
        check(EffectType.CONFETTI, "wind" to 1f, "sway" to 3f, "spin" to 3)
        check(EffectType.BUBBLES, "dir" to 1, "sway" to 4f, "color" to green)
        check(EffectType.FIREFLIES, "blink" to 0f, "halo" to 2.5f, "range" to 3f, "color2" to blue)
        check(EffectType.EMBERS, "wind" to 1f, "sway" to 3f, "streak" to 1f, "reach" to 0.4f)
        check(EffectType.DUST_MOTES, "range" to 4f, "shape" to 1, "shape" to 2, base = mapOf("size" to 1f))
        check(EffectType.LENS_DROPS, "running" to 1f, "trail" to 0f, "long" to 2f, "color" to 0x80FF0000.toInt())
        check(EffectType.BOKEH_LIGHTS, "shape" to 1, "shape" to 2, "shape" to 3, "shape" to 4, "fill" to 0f)
        check(EffectType.LETTERBOX, "sides" to 1, "sides" to 2, "sides" to 3, "sides" to 4, "soft" to 1f)
        check(EffectType.GLITTER_RAIN, "dir" to 1, "wind" to 1f, "rainbow" to 1)
        check(EffectType.BALLOONS, "sway" to 4f, "string" to 2.5f)
        check(EffectType.FIREWORKS, "pattern" to 1, "pattern" to 2, "pattern" to 3, "pattern" to 4, "gravity" to -1f, "spark" to 2.5f)
        check(EffectType.DRIFTING_CLOUDS, "dir" to 1, "height" to 0.3f, "opacity" to 0.3f, "bob" to 1f)
        check(EffectType.PAPER_PLANES, "dir" to 1, "swoop" to 3f, "trail" to 1f, "color" to green, "edge" to blue)
        check(EffectType.BUTTERFLIES, "flaps" to 3, "orbit" to 0.6f, "flat" to 0.2f, "color" to green)
        check(EffectType.CODE_RAIN, "glyphs" to 1, "glyphs" to 4, "tail" to 4, "dir" to 1, "head" to green)
        check(EffectType.RAINBOW_ARC, "sweep" to 300f, "turn" to 40f, "palette" to 1, "palette" to 2, "palette" to 3, "gap" to 1f)
        check(EffectType.PULSE_RINGS, "shape" to 1, "shape" to 4, "shape" to 5, "dir" to 1, "color2" to green)
        check(EffectType.PULSE_RINGS, "turn" to 30f, base = mapOf("shape" to 1f))
        check(EffectType.ATOM_ORBITS, "flat" to 0.8f, "turn" to 30f, "electrons" to 3, "dot" to 3f, "color2" to green)
        check(EffectType.THUNDER_FLASH, "bolts" to 3, "jag" to 2.5f, "lineW" to 3f, "lineSoft" to 1f, "color" to green, "sky" to blue)
        check(EffectType.SHOOTING_STARS, "length" to 3f, "thick" to 3f, "head" to 1, "color2" to green, base = mapOf("count" to 12f))
        done()
    }

    @Test fun camera() {
        check(EffectType.SCREEN_SHAKE, "axis" to 1, "axis" to 2)
        check(EffectType.FILM_DAMAGE, "lines" to 1, "grain" to 3f, base = mapOf("scratches" to 1f, "dust" to 1f))
        check(EffectType.VHS, "barSize" to 0.25f, "roll" to 1)
        check(EffectType.LIGHT_LEAK, "spots" to 5, "pulse" to 1f)
        check(EffectType.KEN_BURNS, "turn" to 15f)
        check(EffectType.OUTLINE, "dash" to 3f, base = mapOf("style" to 1f, "width" to 1f))
        check(EffectType.BLUR, "band" to 0.35f, "bandTurn" to 60f, base = mapOf("kind" to 2f, "radius" to 1f))
        done()
    }
}
