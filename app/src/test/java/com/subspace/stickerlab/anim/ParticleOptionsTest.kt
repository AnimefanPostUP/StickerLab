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

    private fun shot(m: VisualMod, i: Int): Bitmap {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(StickerSource { null }, d, i, 8)
    }

    private fun differ(a: VisualMod, b: VisualMod) = (1..7 step 2).any { !shot(a, it).sameAs(shot(b, it)) }

    @Test fun everyShapeAndOptionDrawsItsOwnPicture() {
        val cases = listOf(
            ModType.CONFETTI to "shape", ModType.CONFETTI to "dir", ModType.GLITTER_RAIN to "shape", ModType.BALLOONS to "shape",
            ModType.FIREWORKS to "shape", ModType.SPARKLES to "shape", ModType.HEARTS to "symbol", ModType.WEATHER to "kind",
            ModType.DIZZY to "kind", ModType.SYMBOL_POP to "symbol",
        )
        val wrong = ArrayList<String>()
        for ((type, key) in cases) {
            val p = ModSpecs.spec(type).param(key)!!
            val made = p.options.indices.map { VisualMod.create(type).copy(params = mapOf(key to it.toFloat(), "size" to 0.8f)) }
            for (a in made.indices) for (b in a + 1 until made.size) {
                if (!differ(made[a], made[b])) wrong += "$type: ${p.options[a]} draws as ${p.options[b]}"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun addedSizesAndColorsChangeThePicture() {
        val wrong = ArrayList<String>()
        fun check(type: ModType, params: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap()) {
            val base = VisualMod.create(type)
            if (!differ(base, base.copy(params = params, colors = colors))) wrong += "$type $params $colors"
        }
        val red = mapOf("color" to 0xFFFF0000.toInt())
        check(ModType.CONFETTI, colors = red)
        check(ModType.BALLOONS, colors = red)
        check(ModType.FIREWORKS, colors = red)
        check(ModType.FIREWORKS, params = mapOf("sparks" to 40f))
        check(ModType.DUST_MOTES, colors = red)
        check(ModType.DUST_MOTES, params = mapOf("size" to 1f))
        check(ModType.GLITTER_RAIN, params = mapOf("size" to 1f))
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}
