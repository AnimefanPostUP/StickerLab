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

/** The settings added to the pattern borders, vignettes and glows change the picture and still loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendBorders1Test {
    private val size = 96
    // (not a divisor of the 24 and 12 steps some effects take: no frame sits on a step's edge)
    private val frames = 14

    private fun px(type: ModType, params: Map<String, Float>, i: Int): IntArray {
        // two unlike colors, so that a setting using the accent shows
        val made = VisualMod.create(type)
        val m = made.copy(id = "m", params = params, colors = made.colors + mapOf("main" to 0xFFE02020.toInt(), "accent" to 0xFF2040E0.toInt()))
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        LayerCache.clear()
        val b: Bitmap = FrameRenderer(size, allowGpu = false).render(StickerSource { null }, d, i, frames)
        return IntArray(size * size).also { b.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun differ(a: IntArray, b: IntArray) = a.indices.count { k -> (0..3).any { s -> abs(((a[k] ushr s * 8) and 255) - ((b[k] ushr s * 8) and 255)) > 3 } }

    private val bad = ArrayList<String>()

    /**
     * [key] = [value] (with [with] also set) draws another picture than [with] alone, and the
     * effect is the same again after a loop part of its speed (the loop optimizer relies on it).
     */
    private fun check(type: String, key: String, value: Float, vararg with: Pair<String, Float>) {
        val t = ModType.valueOf("BORDER_$type")
        val base = with.toMap()
        val set = base + (key to value)
        val changed = listOf(1, 4, 7).any { differ(px(t, base, it), px(t, set, it)) > 0 }
        if (!changed) bad += "$type $key=$value changes nothing"
        val spec = VisualMod.create(t).spec.param("speed")
        val speed = if (spec == null) 0 else maxOf(spec.min.toInt(), minOf(2, spec.max.toInt()))
        val moving = if (spec == null) set else set + ("speed" to speed.toFloat())
        // speed 2 repeats after half a loop, anything after a whole one
        val period = if (speed == 2 && t in LoopPeriod.LOOPING) frames / 2 else frames
        val off = differ(px(t, moving, 1), px(t, moving, 1 + period))
        if (off > 24) { // (a few pixels may round differently)
            val plain = if (spec == null) base else base + ("speed" to speed.toFloat())
            bad += "$type $key=$value does not loop ($off, without it ${differ(px(t, plain, 1), px(t, plain, 1 + period))})"
        }
    }

    private fun done() = assertTrue(bad.joinToString("\n"), bad.isEmpty())

    @Test fun patternBorders() {
        for (w in 1..7) check("LINE", "where", w.toFloat())
        check("GLOW", "where", 3f)
        check("DOTS", "where", 1f)
        for (s in listOf("DOTS", "STARS")) {
            check(s, "alt", 0.8f, "motion" to 1f)
            check(s, "zig", 40f, "shape" to 2f)
            check(s, "stagger", 1.2f, "motion" to 1f)
            check(s, "rows", 3f, "motion" to 1f)
        }
        for (l in listOf("LINE", "DOUBLE", "WAVE")) {
            check(l, "dash", 1f)
            check(l, "dash", 2f, "motion" to 1f)
        }
        check("DOUBLE", "gap", 2.2f)
        check("TRIPLE", "gap", 2.2f)
        for (s in POINTED_BORDERS) check(s, "flip", 1f, "motion" to 1f)
        check("DASH", "len", 0.5f)
        check("DASH", "weight", 2.5f)
        check("TICKS", "major", 5f)
        check("TICKS", "major", 5f, "motion" to 1f)
        check("TICKS", "major", 4f, "motion" to 1f)
        check("CHECKER", "checks", 4f, "motion" to 1f)
        check("CANDY", "slant", -0.7f, "motion" to 1f)
        check("NEON", "tubes", 3f)
        check("BRACKETS", "arm", 2f)
        for (c in 1..4) check("BRACKETS", "corner", c.toFloat())
        check("BRACKETS", "dots", 0f)
        done()
    }

    @Test fun vignettes() {
        for (v in listOf("SOFT", "HARD", "COLOR", "DREAMY", "EDGE_BLUR", "TUNNEL", "IRIS", "KEYHOLE", "BREATH", "CANDLE", "SEPIA", "DESAT", "GRAIN", "SPOTLIGHT")) {
            check("VIG_$v", "posx", 0.5f)
            check("VIG_$v", "posy", -0.5f)
        }
        for (path in 1..3) check("VIG_SPOTLIGHT", "path", path.toFloat())
        check("VIG_SPOTLIGHT", "lights", 3f)
        check("VIG_SPOTLIGHT", "oval", 2f)
        check("VIG_SPOTLIGHT", "angle", 40f, "oval" to 2f)
        check("VIG_SPOTLIGHT", "oval", 2f, "lights" to 2f)
        check("VIG_SQUARE", "tint", 1f)
        check("VIG_EDGE_BLUR", "area", 1f)
        check("VIG_EDGE_BLUR", "area", 2f)
        check("VIG_TUNNEL", "lobes", 6f)
        check("VIG_IRIS", "angle", 30f, "shape" to 2f)
        check("VIG_KEYHOLE", "angle", 60f)
        for (s in 1..6) check("VIG_CORNERS", "corners", s.toFloat())
        check("VIG_CORNERS", "two", 1f)
        check("VIG_CINEMA", "which", 1f)
        check("VIG_CINEMA", "which", 2f)
        check("VIG_SIDES", "two", 1f)
        check("VIG_FROST", "where", 4f)
        for (s in 1..3) check("VIG_GRAIN", "shape", s.toFloat())
        check("VIG_GRAIN", "tint", 0.6f)
        check("VIG_SWEEP", "lights", 3f)
        check("VIG_SWEEP", "angle", 90f)
        done()
    }

    @Test fun glows() {
        for (g in listOf("HALO", "PULSE", "RAINBOW", "ICE", "ELECTRIC", "PLASMA", "LEAK", "LASER", "HOLO", "DUAL", "GLINTS", "RING", "BLOOM")) check("GLO_$g", "where", 3f)
        for (g in listOf("HALO", "PULSE", "RAINBOW", "ICE", "ELECTRIC", "DUAL", "LASER", "HOLO", "RING")) check("GLO_$g", "round", 0.8f)
        check("GLO_PULSE", "ripple", 1f)
        check("GLO_PULSE", "ripple", 2f)
        check("GLO_PULSE", "ripples", 3f)
        check("GLO_RAINBOW", "repeats", 3f)
        check("GLO_FIRE", "edges", 3f)
        check("GLO_FIRE", "edges", 4f)
        check("GLO_FIRE", "wind", 1f)
        check("GLO_ICE", "slant", 0.8f)
        check("GLO_ICE", "sparkle", 2.5f)
        check("GLO_ELECTRIC", "length", 2.5f)
        check("GLO_ELECTRIC", "forks", 0f)
        check("GLO_ELECTRIC", "forks", 3f)
        check("GLO_PLASMA", "strands", 1f)
        check("GLO_PLASMA", "strands", 4f)
        for (g in listOf("SUNRISE", "UNDER")) for (f in 1..3) check("GLO_$g", "from", f.toFloat())
        for (g in listOf("AURORA", "MOON")) for (f in listOf(0f, 2f, 3f)) check("GLO_$g", "from", f)
        check("GLO_SUNRISE", "pos", 0.15f)
        check("GLO_SUNRISE", "rays", 14f)
        check("GLO_LEAK", "streak", 0f)
        check("GLO_LASER", "inset", 0.8f)
        check("GLO_LASER", "opposed", 1f, "beams" to 2f)
        check("GLO_SCANNER", "axis", 2f)
        check("GLO_SCANNER", "mode", 1f)
        check("GLO_HOLO", "scanDir", 1f)
        check("GLO_GLINTS", "points", 6f)
        check("GLO_GLINTS", "turn", 45f)
        for (s in 1..6) check("GLO_FLARE", "corners", s.toFloat())
        check("GLO_FLARE", "rays", 14f)
        check("GLO_RING", "jag", 0f)
        done()
    }

    @Test fun gradientFillRainbowAndRepeats() {
        for (kind in 1..5) check("VIG_SOFT", "fillrep", 3f, "fill" to kind.toFloat())
        check("LINE", "fill", 6f)
        check("LINE", "fill", 7f)
        check("VIG_SOFT", "fill", 6f)
        done()
    }

    @Test fun aFlowingFillIsNotTakenForStill() {
        fun period(flow: Float): Int {
            val m = VisualMod.create(ModType.BORDER_LINE).copy(params = mapOf("fill" to 1f, "flow" to flow, "speed" to 0f))
            val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(
                Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), mods = listOf(m)),
            ))
            return LoopPeriod.of(d, size, StickerSource { null }).scene
        }
        assertTrue("still ${period(0f)}", period(0f) == 1)
        assertTrue("flow 1: ${period(1f)}", period(1f) == frames)
        assertTrue("flow 2: ${period(2f)}", period(2f) == frames / 2)
    }
}
