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

    private fun shot(type: ModType, params: Map<String, Float>, colors: Map<String, Int>, frame: Int = 3): Bitmap {
        val base = VisualMod.create(type)
        val m = base.copy(params = base.params + params, colors = base.colors + colors)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(StickerSource { null }, d, frame, 8)
    }

    /** Pixels that differ by more than rounding. */
    private fun off(a: Bitmap, b: Bitmap): Int {
        val x = IntArray(n * n); val y = IntArray(n * n)
        a.getPixels(x, 0, n, 0, 0, n, n); b.getPixels(y, 0, n, 0, 0, n, n)
        return x.indices.count { i -> (0..3).any { abs(((x[i] ushr (it * 8)) and 255) - ((y[i] ushr (it * 8)) and 255)) > 3 } }
    }

    private val wrong = ArrayList<String>()

    /** [set] on top of [with] changes the picture; with both, frame 8 of 8 is frame 0 again. */
    private fun check(type: ModType, set: Map<String, Float>, with: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap(), plain: Map<String, Int> = emptyMap()) {
        val spec = ModSpecs.spec(type)
        for ((k, v) in set + with) {
            val p = spec.param(k)
            if (p == null || v < p.min || v > p.max) wrong += "$type: bad setting $k = $v"
        }
        for (k in colors.keys) if (spec.color(k) == null) wrong += "$type: no color $k"
        if (shot(type, with, plain).sameAs(shot(type, with + set, colors))) wrong += "$type $set ${colors.keys}: no change"
        val d = off(shot(type, with + set, colors, 0), shot(type, with + set, colors, 8))
        if (d > n * n / 200 && !LoopSeam.closes(VisualMod.create(type).let { it.copy(params = it.params + with + set, colors = it.colors + colors) }, 0.6f)) wrong += "$type $set: loop jumps ($d pixels)"
    }

    private fun each(type: ModType, key: String, with: Map<String, Float> = emptyMap()) {
        for (i in 1 until ModSpecs.spec(type).param(key)!!.options.size) check(type, mapOf(key to i.toFloat()), with)
    }

    private fun report() = assertTrue(wrong.joinToString("\n"), wrong.isEmpty())

    private val green = 0xFF00E040.toInt()

    @Test fun colorsAndFilters() {
        each(ModType.HUE_WAVE, "shape"); each(ModType.BRIGHT_WAVE, "shape")
        check(ModType.BRIGHT_WAVE, emptyMap(), colors = mapOf("tint" to green))
        check(ModType.LUMA_RAINBOW, mapOf("start" to 120f)); check(ModType.LUMA_RAINBOW, mapOf("spread" to 0.3f))
        each(ModType.PALETTE_SHUFFLE, "set")
        check(ModType.HUE_AROUND, mapOf("arms" to 3f))
        each(ModType.HUE_CHECKER, "shape"); check(ModType.HUE_CHECKER, mapOf("angle" to 40f), with = mapOf("shape" to 1f))
        each(ModType.COLOR_FOCUS, "shape"); check(ModType.COLOR_FOCUS, mapOf("invert" to 1f))
        check(ModType.CYANOTYPE, emptyMap(), colors = mapOf("dark" to green))
        check(ModType.EXPIRED_FILM, mapOf("cast" to 150f))
        each(ModType.BW_FILM, "tone")
        each(ModType.GOLDEN_HOUR, "tone"); check(ModType.GOLDEN_HOUR, mapOf("speed" to 1f))
        each(ModType.TERMINAL_GREEN, "dir"); check(ModType.TERMINAL_GREEN, mapOf("gap" to 3f)); check(ModType.TERMINAL_GREEN, mapOf("speed" to 3f))
        check(ModType.LOW_KEY, mapOf("size" to 0.4f)); check(ModType.LOW_KEY, mapOf("floor" to 0.9f))
        check(ModType.ANAGLYPH, mapOf("angle" to 90f)); each(ModType.ANAGLYPH, "glasses")
        check(ModType.SAT_PULSE, mapOf("spread" to 1f))
        each(ModType.TEMP_SWEEP, "axis", with = mapOf("speed" to 0f))
        each(ModType.CANDY_COLORS, "set")
        check(ModType.DAY_NIGHT, mapOf("start" to 0.5f))
        check(ModType.HUE_CELLS, mapOf("border" to 1f))
        check(ModType.DUOTONE, mapOf("balance" to 0.4f))
        report()
    }

    @Test fun stylize() {
        each(ModType.CROSS_STITCH, "stitch"); check(ModType.CROSS_STITCH, mapOf("thread" to 1.8f))
        each(ModType.TOY_BRICKS, "studs"); each(ModType.KNIT, "pattern")
        each(ModType.POINTILLISM, "shape"); check(ModType.POINTILLISM, mapOf("fill" to 1.6f))
        each(ModType.BRUSH_STROKES, "flow"); check(ModType.BRUSH_STROKES, mapOf("angle" to -30f), with = mapOf("flow" to 1f))
        check(ModType.COLORED_PENCIL, mapOf("angle" to 45f))
        each(ModType.NEON_EDGES, "look")
        check(ModType.WOODCUT, mapOf("angle" to 45f), mapOf("threshold" to 1f)); check(ModType.WOODCUT, mapOf("wave" to 3f), mapOf("threshold" to 1f))
        check(ModType.ENGRAVING, mapOf("angle" to 45f)); check(ModType.ENGRAVING, mapOf("speed" to 2f))
        check(ModType.CMYK_HALFTONE, mapOf("angle" to 30f)); each(ModType.CMYK_HALFTONE, "shape")
        check(ModType.STIPPLE, mapOf("own" to 1f)); check(ModType.STIPPLE, mapOf("fill" to 1.5f))
        check(ModType.PIXEL_ART, mapOf("dither" to 1f)); check(ModType.PIXEL_ART, mapOf("gaps" to 1f))
        each(ModType.POP_QUAD, "layout")
        check(ModType.LOW_POLY, mapOf("edges" to 0.8f))
        check(ModType.RUBBER_STAMP, mapOf("grain" to 3f))
        check(ModType.BLUEPRINT, mapOf("major" to 2f)); check(ModType.BLUEPRINT, emptyMap(), colors = mapOf("line" to green))
        check(ModType.CHALK, mapOf("angle" to 60f)); check(ModType.CHALK, mapOf("speed" to 4f))
        each(ModType.CONTOUR_LINES, "look")
        check(ModType.JIGSAW, mapOf("knob" to 1.6f))
        each(ModType.VISION, "palette")
        each(ModType.SELF_MOSAIC, "layout", with = mapOf("speed" to 1f)); check(ModType.SELF_MOSAIC, mapOf("tilt" to 0.6f))
        report()
    }

    @Test fun materials() {
        each(ModType.GOLD, "metal"); each(ModType.BRUSHED_METAL, "brush")
        for (t in listOf(ModType.PLASTIC, ModType.PUFFY)) { check(t, mapOf("shine" to 1f)); check(t, mapOf("gloss" to 0.2f)) }
        check(ModType.CLAY, mapOf("prints" to 5f))
        each(ModType.HARD_CANDY, "swirl"); check(ModType.HARD_CANDY, emptyMap(), colors = mapOf("stripe" to green))
        check(ModType.GUMMY, mapOf("light" to 45f)); check(ModType.GUMMY, mapOf("speed" to 1f))
        each(ModType.NEON_TUBE, "look")
        each(ModType.WOOD, "kind"); check(ModType.WOOD, mapOf("angle" to 70f))
        check(ModType.MARBLE, mapOf("angle" to 70f)); check(ModType.MARBLE, mapOf("veins" to 3f)); check(ModType.MARBLE, emptyMap(), colors = mapOf("vein" to green))
        each(ModType.FABRIC, "weave"); check(ModType.FABRIC, mapOf("angle" to 30f))
        check(ModType.LEATHER, mapOf("inset" to 2.5f))
        check(ModType.CRUMPLED, mapOf("light" to 30f))
        each(ModType.RUST, "kind")
        check(ModType.SOAP_BUBBLE, mapOf("bands" to 3f))
        check(ModType.CRYSTAL, mapOf("spread" to 200f)); check(ModType.CRYSTAL, mapOf("edge" to 3f))
        report()
    }

    @Test fun surfacesAndBackground() {
        each(ModType.HOLO_FOIL, "glint", with = mapOf("sparkle" to 1f))
        check(ModType.GLITTER, mapOf("grains" to 1f), with = mapOf("size" to 1f)); check(ModType.GLITTER, mapOf("variety" to 1f))
        each(ModType.CHROME, "finish")
        check(ModType.GLASS, mapOf("ripple" to 3f)); check(ModType.GLASS, mapOf("bevel" to 3f))
        check(ModType.RIM_LIGHT, mapOf("back" to 1f))
        val deep = mapOf("depth" to 1f)
        check(ModType.EXTRUDE, mapOf("twist" to 1f), with = deep); check(ModType.EXTRUDE, mapOf("taper" to 1f), with = deep)
        check(ModType.EXTRUDE, emptyMap(), with = deep, colors = mapOf("end" to green))
        check(ModType.LONG_SHADOW, emptyMap(), colors = mapOf("end" to green))
        check(ModType.PAPER_STICKER, mapOf("shadowAngle" to -90f), with = mapOf("lift" to 1f))
        check(ModType.PAPER_STICKER, emptyMap(), with = mapOf("lift" to 1f), colors = mapOf("shadow" to green))
        check(ModType.PEEL_CORNER, mapOf("shade" to 3f))
        check(ModType.INNER_GLOW, mapOf("gradient" to 1f), with = mapOf("radius" to 1f))
        for (k in 1..com.subspace.stickerlab.data.ModSpecs.CUT_PARTICLE) check(ModType.BACKGROUND, mapOf("cutout" to k.toFloat())) // (Element: CutShapeTest)
        check(ModType.BACKGROUND, mapOf("cutSize" to 0.4f), with = mapOf("cutout" to 1f))
        report()
    }

    @Test fun colorPopKeepsASecondColor() {
        // the star's own color as the second kept one: it stays instead of turning gray
        val star = shot(ModType.COLOR_POP, mapOf("amount" to 0f), emptyMap()).getPixel(n / 2, n / 2)
        val away = mapOf("color" to if ((star shr 16 and 255) > (star and 255)) 0xFF0000FF.toInt() else 0xFFFF0000.toInt())
        check(ModType.COLOR_POP, mapOf("two" to 1f), colors = away + ("color2" to star), plain = away)
        report()
    }
}
