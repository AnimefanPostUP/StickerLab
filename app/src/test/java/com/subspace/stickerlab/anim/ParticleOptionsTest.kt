package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the particle effects: every option and setting changes the picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleOptionsTest {
    private val n = 160

    private fun shot(m: Effect, i: Int): Bitmap {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, 8)
    }

    private fun differ(a: Effect, b: Effect) = (1..7 step 2).any { !shot(a, it).sameAs(shot(b, it)) }

    @Test fun everyShapeAndOptionDrawsItsOwnPicture() {
        val cases = listOf(
            EffectType.CONFETTI to "shape", EffectType.CONFETTI to "dir", EffectType.GLITTER_RAIN to "shape", EffectType.BALLOONS to "shape",
            EffectType.FIREWORKS to "shape", EffectType.SPARKLES to "shape", EffectType.HEARTS to "symbol", EffectType.WEATHER to "kind",
            EffectType.DIZZY to "kind", EffectType.SYMBOL_POP to "symbol",
        )
        val wrong = ArrayList<String>()
        for ((type, key) in cases) {
            val p = EffectSpecs.spec(type).param(key)!!
            val made = p.options.indices.map { Effect.create(type).copy(params = mapOf(key to it.toFloat(), "size" to 0.8f)) }
            for (a in made.indices) for (b in a + 1 until made.size) {
                if (!differ(made[a], made[b])) wrong += "$type: ${p.options[a]} draws as ${p.options[b]}"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun addedSizesAndColorsChangeThePicture() {
        val wrong = ArrayList<String>()
        fun check(type: EffectType, params: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap()) {
            val base = Effect.create(type)
            if (!differ(base, base.copy(params = params, colors = colors))) wrong += "$type $params $colors"
        }
        val red = mapOf("color" to 0xFFFF0000.toInt())
        check(EffectType.CONFETTI, colors = red)
        check(EffectType.BALLOONS, colors = red)
        check(EffectType.FIREWORKS, colors = red)
        check(EffectType.FIREWORKS, params = mapOf("sparks" to 40f))
        check(EffectType.DUST_MOTES, colors = red)
        check(EffectType.DUST_MOTES, params = mapOf("size" to 1f))
        check(EffectType.GLITTER_RAIN, params = mapOf("size" to 1f))
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}
