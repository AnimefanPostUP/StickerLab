package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the text, particle and outline effects change the picture, and the loop still repeats. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ExtendTextParticlesTest {
    private val frames = 8

    private fun doc(m: VisualMod): AnimDoc {
        val at = Transform(x = 0.5f, y = 0.5f, size = if (ModSpecs.spec(m.type).group == ModGroup.TEXT) 0.8f else 0.45f)
        val el = if (ModSpecs.spec(m.type).group == ModGroup.TEXT) {
            Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "Ab 12\ncd"), transform = at, mods = listOf(m))
        } else {
            // the copies of the element need it to move
            val motion = if (m.type == ModType.TRAIL || m.type == ModType.MOTION_BLUR || m.type == ModType.AFTERIMAGE) MotionSettings(spin = Fx(true, 0.6f, 1)) else MotionSettings()
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = at, motion = motion, mods = listOf(m))
        }
        return AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(el))
    }

    private fun shot(m: VisualMod, i: Int) = FrameRenderer(112, allowGpu = false).render(StickerSource { null }, doc(m), i, frames)

    private fun mod(type: ModType, params: Map<String, Float>, colors: Map<String, Int>) =
        VisualMod.create(type).let { it.copy(params = it.params + params, colors = it.colors + colors) }

    /** A setting to try: [on] turns [key] to a value away from its default; [also] are what it needs to show. */
    private class Case(val type: ModType, val key: String, val value: Float?, val color: Int?, val also: Map<String, Float>, val alsoColors: Map<String, Int>)

    private val cases = ArrayList<Case>()

    private fun p(type: ModType, key: String, value: Number, vararg also: Pair<String, Number>) {
        cases += Case(type, key, value.toFloat(), null, also.associate { it.first to it.second.toFloat() }, emptyMap())
    }

    private fun col(type: ModType, key: String, color: Long, vararg also: Pair<String, Number>) {
        cases += Case(type, key, null, color.toInt(), also.associate { it.first to it.second.toFloat() }, emptyMap())
    }

    private fun effects() {
        val green = 0xFF00E676
        col(ModType.TINT_PULSE, "color2", green)
        p(ModType.RAINBOW, "palette", 3)
        p(ModType.GLOW, "offset", 1)
        col(ModType.GLOW, "color2", green)
        p(ModType.OUTLINE, "second", 0.6)
        col(ModType.OUTLINE, "color2", green, "second" to 0.6)
        p(ModType.SHADOW, "size", 1.4)
        p(ModType.SHADOW, "speed", 1)
        p(ModType.SHADOW, "speed", 1, "style" to 1, "distance" to 0.8)
        p(ModType.SHINE, "bands", 3)
        p(ModType.SHINE, "reverse", 1, "pause" to 0)
        col(ModType.SHINE, "color2", green, "pause" to 0)
        p(ModType.SCANLINES, "line", 0.8, "amount" to 1)
        col(ModType.SCANLINES, "color", green)
        p(ModType.VIGNETTE, "stretch", 0.8)
        p(ModType.VIGNETTE, "tilt", 45, "stretch" to 0.8)
        p(ModType.GLITCH, "dir", 1, "amount" to 1)
        p(ModType.ZOOM_BLUR, "twist", 1)
        p(ModType.SPEED_LINES, "taper", 1)
        p(ModType.SPEED_LINES, "taper", 2)
        p(ModType.SPEED_LINES, "reverse", 1, "mode" to 1)
        p(ModType.SPEED_LINES, "seed", 7)
        col(ModType.SPEED_LINES, "color2", green)
        for (s in 1..3) p(ModType.RAIN, "shape", s, "thickness" to 0.8)
        p(ModType.RAIN, "seed", 5)
        col(ModType.RAIN, "color2", green)
        for (s in 1..3) p(ModType.SPARKLES, "layout", s)
        p(ModType.SPARKLES, "orbit", 1)
        col(ModType.SPARKLES, "color2", green)
        p(ModType.HEARTS, "angle", 90)
        p(ModType.HEARTS, "sway", 2)
        col(ModType.HEARTS, "color2", green)
        p(ModType.TRAIL, "grow", 0.8)
        p(ModType.TRAIL, "hue", 120)
        p(ModType.TRAIL, "drift", 0.8)
        p(ModType.TRAIL, "angle", 30, "drift" to 0.8)
        col(ModType.TRAIL, "color2", green)
        p(ModType.MOTION_BLUR, "align", 2)
        p(ModType.AFTERIMAGE, "spin", 25)
        p(ModType.LENS_FLARE, "shape", 1, "ghosts" to 8, "strength" to 1)
        p(ModType.LENS_FLARE, "shape", 2, "ghosts" to 8, "strength" to 1)
        col(ModType.FOG, "color2", green, "amount" to 1)
        p(ModType.CAPTION, "anim", 6)
        p(ModType.CAPTION, "anim", 7)
        p(ModType.CAPTION, "tilt", 25)
        col(ModType.TRIGGERED, "color", green)

        p(ModType.TEXT_WAVE, "angle", 60)
        p(ModType.TEXT_WAVE, "tilt", 1)
        p(ModType.TEXT_JUMP, "tilt", 1)
        p(ModType.TEXT_TYPE, "pop", 1)
        col(ModType.TEXT_TYPE, "cursorColor", green)
        p(ModType.TEXT_TYPE, "blink", 2)
        p(ModType.TEXT_SHAKE, "axis", 1, "amount" to 1)
        p(ModType.TEXT_RAINBOW, "bright", 0.4)
        p(ModType.TEXT_POP, "tilt", 1)
        p(ModType.TEXT_SPIN, "axis", 1, "flip" to 1)
        p(ModType.TEXT_SWING, "pivot", 1)
        for (f in 1..5) p(ModType.TEXT_SCATTER, "from", f)
        col(ModType.TEXT_FLICKER, "color", green, "amount" to 1)
        col(ModType.TEXT_GRADIENT, "mid", green)
        for (f in 1..3) p(ModType.TEXT_DROP, "from", f)

        col(ModType.TEXT_SCRAMBLE, "color", green)
        p(ModType.TEXT_GLITCH, "seed", 9)
        col(ModType.TEXT_GLITCH, "a", green, "split" to 1)
        p(ModType.TEXT_NEON, "order", 1)
        col(ModType.TEXT_NEON, "off", green)
        col(ModType.TEXT_EXTRUDE, "far", green)
        p(ModType.TEXT_ARC, "phase", 90, "circle" to 1)
        p(ModType.TEXT_MARQUEE, "dir", 1)
        p(ModType.TEXT_COUNTER, "zeros", 1, "to" to 5, "from" to 1)
        p(ModType.TEXT_KARAOKE, "lift", 1)
        p(ModType.TEXT_KARAOKE, "order", 1)
        for (s in 3..5) p(ModType.TEXT_WORDS, "style", s)
        p(ModType.TEXT_FLY_IN, "start", 1)
        p(ModType.TEXT_FLY_IN, "twist", 1)
        p(ModType.TEXT_SLIDE_IN, "twist", 1)
        p(ModType.TEXT_BLUR_IN, "drift", 1)
        col(ModType.TEXT_MELT, "drip", green, "drips" to 1)
        p(ModType.TEXT_JELLY, "tilt", 3)
        p(ModType.TEXT_WRITE, "weight", 1)
        p(ModType.TEXT_WRITE, "order", 1)
        p(ModType.TEXT_CHASE, "lights", 3)
        p(ModType.TEXT_CHASE, "order", 1)
        col(ModType.TEXT_DOCK, "color", green)
        p(ModType.TEXT_FLAP, "set", 2)
        p(ModType.TEXT_FLAP, "order", 1)
        p(ModType.TEXT_RAIN, "from", 1)
        p(ModType.TEXT_TRACKING, "lines", 1)
        p(ModType.TEXT_TRACKING, "align", 1)
        p(ModType.TEXT_RANSOM, "palette", 1)
        p(ModType.TEXT_SPARKLE, "shape", 3, "size" to 1)
        p(ModType.TEXT_SPARKLE, "rainbow", 1, "size" to 1)

        for (t in listOf(ModType.TEXT_BOUNCE_ROW, ModType.TEXT_TILT_WAVE, ModType.TEXT_SIZE_WAVE, ModType.TEXT_WORM, ModType.TEXT_RAINBOW_WAVE, ModType.TEXT_SCANLINE, ModType.TEXT_DOMINO, ModType.TEXT_DIZZY, ModType.TEXT_CIRCLE))
            p(t, "reverse", 1)
        p(ModType.TEXT_SIZE_WAVE, "axis", 1)
        p(ModType.TEXT_SWAY, "spread", 1.5)
        p(ModType.TEXT_DIZZY, "spread", 1.5)
        p(ModType.TEXT_CIRCLE, "flat", 1)
        p(ModType.TEXT_BOIL, "seed", 3, "amount" to 1)
        col(ModType.TEXT_SPOTLIGHT, "color", green)
        p(ModType.TEXT_FLIPPING, "axis", 1)
        p(ModType.TEXT_EXPLODE, "spin", 0)
        p(ModType.TEXT_EXPLODE, "seed", 3)
        p(ModType.TEXT_TURN, "axis", 1)
        col(ModType.TEXT_TV_OFF, "color", green)
        p(ModType.TEXT_TILES, "round", 1)
        p(ModType.TEXT_BLOCKS, "round", 1)
        p(ModType.TEXT_BLOCKS, "saturation", 0.2)
        p(ModType.TEXT_DISCO, "saturation", 0.2)
        p(ModType.TEXT_NEON_RAINBOW, "saturation", 0.2)
        col(ModType.TEXT_FIRE, "hot", green)
        col(ModType.TEXT_FIRE, "cool", green)
        col(ModType.TEXT_FIRE, "glow", green)
        col(ModType.TEXT_ICE, "glow", green)
        col(ModType.TEXT_ANGRY, "color", green, "red" to 1)
        col(ModType.TEXT_LEET, "hack", 0xFFFF00FF, "color" to 1, "amount" to 1)
        for (s in 1..3) p(ModType.TEXT_HIGHLIGHT, "style", s)
        p(ModType.TEXT_HIGHLIGHT, "round", 1)
        p(ModType.TEXT_SPIRAL_IN, "coil", 3.5)
        p(ModType.TEXT_SPIRAL_IN, "reverse", 1)
        p(ModType.TEXT_SWING_IN, "corner", 1)
        p(ModType.TEXT_SWING_IN, "corner", 2)
        p(ModType.TEXT_GROW_IN, "axis", 1)
        p(ModType.TEXT_GROW_IN, "axis", 2)
        p(ModType.TEXT_ROLL_IN, "from", 2)
        p(ModType.TEXT_ELASTIC_IN, "from", 3)
        p(ModType.TEXT_BOUNCE_IN, "from", 1)
        p(ModType.TEXT_ORBIT, "flat", 1)
        p(ModType.TEXT_ORBIT, "reverse", 1)
        p(ModType.TEXT_FALL_APART, "wind", 1)
        p(ModType.TEXT_FLOAT_AWAY, "wind", 1)
        p(ModType.TEXT_HANG, "reverse", 1, "amount" to 1)
        p(ModType.TEXT_SLEEPY, "reverse", 1, "amount" to 1)
        p(ModType.TEXT_GOLD, "reverse", 1)
        p(ModType.TEXT_SLOT, "set", 1)
        p(ModType.TEXT_MATRIX, "set", 1)
        col(ModType.TEXT_BUBBLES, "color", green, "glow" to 1)
        col(ModType.TEXT_GLOW_PULSE, "color2", green, "amount" to 1)
        col(ModType.TEXT_LOVE, "color2", green, "amount" to 1)
        p(ModType.TEXT_STOMP_IN, "from", 1, "amount" to 1)
    }

    /** The picture at t = 1 is the one at t = 0, but for a few edge pixels (rounding of the sines). */
    private fun meets(m: VisualMod): Boolean {
        val a = shot(m, 0); val b = shot(m, frames)
        val x = IntArray(a.width * a.height).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val y = IntArray(x.size).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        val off = x.indices.count { i -> (0..24 step 8).any { sh -> kotlin.math.abs(((x[i] ushr sh) and 255) - ((y[i] ushr sh) and 255)) > 60 } }
        return off <= x.size / 500
    }

    @Test fun everyAddedSettingChangesThePictureAndLoops() {
        effects()
        val same = ArrayList<String>()
        val broken = ArrayList<String>()
        for (k in cases) {
            val spec = ModSpecs.spec(k.type)
            val name = "${k.type}.${k.key}=${k.value ?: Integer.toHexString(k.color!!)}"
            if (k.value != null) assertTrue(name, spec.param(k.key)?.let { k.value in it.min..it.max } == true)
            else assertTrue(name, spec.color(k.key) != null)
            // what the setting needs to show is on in both pictures
            val plain = mod(k.type, k.also, k.alsoColors)
            val made = mod(k.type, k.also + (if (k.value != null) mapOf(k.key to k.value) else emptyMap()), k.alsoColors + (if (k.color != null) mapOf(k.key to k.color) else emptyMap()))
            if ((0 until frames).all { shot(plain, it).sameAs(shot(made, it)) }) same += name
            // the frame after the last is the first again
            // (only held against settings of effects that meet themselves at t = 1 as added: stepped random looks do not)
            if (meets(plain) && !meets(made)) broken += name
        }
        assertTrue("no change: $same", same.isEmpty())
        assertTrue("loop breaks: $broken", broken.isEmpty())
    }
}
