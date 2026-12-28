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

/** The added settings of the style, color, material and background effects change the picture, and the loop repeats. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendStyleTest {
    private val n = 128

    private fun shot(type: EffectType, params: Map<String, Float>, colors: Map<String, Int>, frame: Int = 3): Bitmap {
        val base = Effect.create(type)
        val m = base.copy(params = base.params + params, colors = base.colors + colors)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, frame, 8)
    }

    /** Pixels that differ by more than rounding. */
    private fun off(a: Bitmap, b: Bitmap): Int {
        val x = IntArray(n * n); val y = IntArray(n * n)
        a.getPixels(x, 0, n, 0, 0, n, n); b.getPixels(y, 0, n, 0, 0, n, n)
        return x.indices.count { i -> (0..3).any { abs(((x[i] ushr (it * 8)) and 255) - ((y[i] ushr (it * 8)) and 255)) > 3 } }
    }

    private val wrong = ArrayList<String>()

    /** [set] on top of [with] changes the picture; with both, frame 8 of 8 is frame 0 again. */
    private fun check(type: EffectType, set: Map<String, Float>, with: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap(), plain: Map<String, Int> = emptyMap()) {
        val spec = EffectSpecs.spec(type)
        for ((k, v) in set + with) {
            val p = spec.param(k)
            if (p == null || v < p.min || v > p.max) wrong += "$type: bad setting $k = $v"
        }
        for (k in colors.keys) if (spec.color(k) == null) wrong += "$type: no color $k"
        if (shot(type, with, plain).sameAs(shot(type, with + set, colors))) wrong += "$type $set ${colors.keys}: no change"
        val d = off(shot(type, with + set, colors, 0), shot(type, with + set, colors, 8))
        if (d > n * n / 200 && !LoopSeam.closes(Effect.create(type).let { it.copy(params = it.params + with + set, colors = it.colors + colors) }, 0.6f)) wrong += "$type $set: loop jumps ($d pixels)"
    }

    private fun each(type: EffectType, key: String, with: Map<String, Float> = emptyMap()) {
        for (i in 1 until EffectSpecs.spec(type).param(key)!!.options.size) check(type, mapOf(key to i.toFloat()), with)
    }

    private fun report() = assertTrue(wrong.joinToString("\n"), wrong.isEmpty())

    private val green = 0xFF00E040.toInt()

    @Test fun colorsAndFilters() {
        each(EffectType.HUE_WAVE, "shape"); each(EffectType.BRIGHT_WAVE, "shape")
        check(EffectType.BRIGHT_WAVE, emptyMap(), colors = mapOf("tint" to green))
        check(EffectType.LUMA_RAINBOW, mapOf("start" to 120f)); check(EffectType.LUMA_RAINBOW, mapOf("spread" to 0.3f))
        each(EffectType.PALETTE_SHUFFLE, "set")
        check(EffectType.HUE_AROUND, mapOf("arms" to 3f))
        each(EffectType.HUE_CHECKER, "shape"); check(EffectType.HUE_CHECKER, mapOf("angle" to 40f), with = mapOf("shape" to 1f))
        each(EffectType.COLOR_FOCUS, "shape"); check(EffectType.COLOR_FOCUS, mapOf("invert" to 1f))
        check(EffectType.CYANOTYPE, emptyMap(), colors = mapOf("dark" to green))
        check(EffectType.EXPIRED_FILM, mapOf("cast" to 150f))
        each(EffectType.BW_FILM, "tone")
        each(EffectType.GOLDEN_HOUR, "tone"); check(EffectType.GOLDEN_HOUR, mapOf("speed" to 1f))
        each(EffectType.TERMINAL_GREEN, "dir"); check(EffectType.TERMINAL_GREEN, mapOf("gap" to 3f)); check(EffectType.TERMINAL_GREEN, mapOf("speed" to 3f))
        check(EffectType.LOW_KEY, mapOf("size" to 0.4f)); check(EffectType.LOW_KEY, mapOf("floor" to 0.9f))
        check(EffectType.ANAGLYPH, mapOf("angle" to 90f)); each(EffectType.ANAGLYPH, "glasses")
        check(EffectType.SAT_PULSE, mapOf("spread" to 1f))
        each(EffectType.TEMP_SWEEP, "axis", with = mapOf("speed" to 0f))
        each(EffectType.CANDY_COLORS, "set")
        check(EffectType.DAY_NIGHT, mapOf("start" to 0.5f))
        check(EffectType.HUE_CELLS, mapOf("border" to 1f))
        check(EffectType.DUOTONE, mapOf("balance" to 0.4f))
        report()
    }

    @Test fun stylize() {
        each(EffectType.CROSS_STITCH, "stitch"); check(EffectType.CROSS_STITCH, mapOf("thread" to 1.8f))
        each(EffectType.TOY_BRICKS, "studs"); each(EffectType.KNIT, "pattern")
        each(EffectType.POINTILLISM, "shape"); check(EffectType.POINTILLISM, mapOf("fill" to 1.6f))
        each(EffectType.BRUSH_STROKES, "flow"); check(EffectType.BRUSH_STROKES, mapOf("angle" to -30f), with = mapOf("flow" to 1f))
        check(EffectType.COLORED_PENCIL, mapOf("angle" to 45f))
        each(EffectType.NEON_EDGES, "look")
        check(EffectType.WOODCUT, mapOf("angle" to 45f), mapOf("threshold" to 1f)); check(EffectType.WOODCUT, mapOf("wave" to 3f), mapOf("threshold" to 1f))
        check(EffectType.ENGRAVING, mapOf("angle" to 45f)); check(EffectType.ENGRAVING, mapOf("speed" to 2f))
        check(EffectType.CMYK_HALFTONE, mapOf("angle" to 30f)); each(EffectType.CMYK_HALFTONE, "shape")
        check(EffectType.STIPPLE, mapOf("own" to 1f)); check(EffectType.STIPPLE, mapOf("fill" to 1.5f))
        check(EffectType.PIXEL_ART, mapOf("dither" to 1f)); check(EffectType.PIXEL_ART, mapOf("gaps" to 1f))
        each(EffectType.POP_QUAD, "layout")
        check(EffectType.LOW_POLY, mapOf("edges" to 0.8f))
        check(EffectType.RUBBER_STAMP, mapOf("grain" to 3f))
        check(EffectType.BLUEPRINT, mapOf("major" to 2f)); check(EffectType.BLUEPRINT, emptyMap(), colors = mapOf("line" to green))
        check(EffectType.CHALK, mapOf("angle" to 60f)); check(EffectType.CHALK, mapOf("speed" to 4f))
        each(EffectType.CONTOUR_LINES, "look")
        check(EffectType.JIGSAW, mapOf("knob" to 1.6f))
        each(EffectType.VISION, "palette")
        each(EffectType.SELF_MOSAIC, "layout", with = mapOf("speed" to 1f)); check(EffectType.SELF_MOSAIC, mapOf("tilt" to 0.6f))
        report()
    }

    @Test fun materials() {
        each(EffectType.GOLD, "metal"); each(EffectType.BRUSHED_METAL, "brush")
        for (t in listOf(EffectType.PLASTIC, EffectType.PUFFY)) { check(t, mapOf("shine" to 1f)); check(t, mapOf("gloss" to 0.2f)) }
        check(EffectType.CLAY, mapOf("prints" to 5f))
        each(EffectType.HARD_CANDY, "swirl"); check(EffectType.HARD_CANDY, emptyMap(), colors = mapOf("stripe" to green))
        check(EffectType.GUMMY, mapOf("light" to 45f)); check(EffectType.GUMMY, mapOf("speed" to 1f))
        each(EffectType.NEON_TUBE, "look")
        each(EffectType.WOOD, "kind"); check(EffectType.WOOD, mapOf("angle" to 70f))
        check(EffectType.MARBLE, mapOf("angle" to 70f)); check(EffectType.MARBLE, mapOf("veins" to 3f)); check(EffectType.MARBLE, emptyMap(), colors = mapOf("vein" to green))
        each(EffectType.FABRIC, "weave"); check(EffectType.FABRIC, mapOf("angle" to 30f))
        check(EffectType.LEATHER, mapOf("inset" to 2.5f))
        check(EffectType.CRUMPLED, mapOf("light" to 30f))
        each(EffectType.RUST, "kind")
        check(EffectType.SOAP_BUBBLE, mapOf("bands" to 3f))
        check(EffectType.CRYSTAL, mapOf("spread" to 200f)); check(EffectType.CRYSTAL, mapOf("edge" to 3f))
        report()
    }

    @Test fun surfacesAndBackground() {
        each(EffectType.HOLO_FOIL, "glint", with = mapOf("sparkle" to 1f))
        check(EffectType.GLITTER, mapOf("grains" to 1f), with = mapOf("size" to 1f)); check(EffectType.GLITTER, mapOf("variety" to 1f))
        each(EffectType.CHROME, "finish")
        check(EffectType.GLASS, mapOf("ripple" to 3f)); check(EffectType.GLASS, mapOf("bevel" to 3f))
        check(EffectType.RIM_LIGHT, mapOf("back" to 1f))
        val deep = mapOf("depth" to 1f)
        check(EffectType.EXTRUDE, mapOf("twist" to 1f), with = deep); check(EffectType.EXTRUDE, mapOf("taper" to 1f), with = deep)
        check(EffectType.EXTRUDE, emptyMap(), with = deep, colors = mapOf("end" to green))
        check(EffectType.LONG_SHADOW, emptyMap(), colors = mapOf("end" to green))
        check(EffectType.PAPER_STICKER, mapOf("shadowAngle" to -90f), with = mapOf("lift" to 1f))
        check(EffectType.PAPER_STICKER, emptyMap(), with = mapOf("lift" to 1f), colors = mapOf("shadow" to green))
        check(EffectType.PEEL_CORNER, mapOf("shade" to 3f))
        check(EffectType.INNER_GLOW, mapOf("gradient" to 1f), with = mapOf("radius" to 1f))
        for (k in 1..com.subspace.stickerlab.data.EffectSpecs.CUT_PARTICLE) check(EffectType.BACKGROUND, mapOf("cutout" to k.toFloat())) // (Element: CutShapeTest)
        check(EffectType.BACKGROUND, mapOf("cutSize" to 0.4f), with = mapOf("cutout" to 1f))
        report()
    }

    @Test fun colorPopKeepsASecondColor() {
        // the star's own color as the second kept one: it stays instead of turning gray
        val star = shot(EffectType.COLOR_POP, mapOf("amount" to 0f), emptyMap()).getPixel(n / 2, n / 2)
        val away = mapOf("color" to if ((star shr 16 and 255) > (star and 255)) 0xFF0000FF.toInt() else 0xFFFF0000.toInt())
        check(EffectType.COLOR_POP, mapOf("two" to 1f), colors = away + ("color2" to star), plain = away)
        report()
    }
}
