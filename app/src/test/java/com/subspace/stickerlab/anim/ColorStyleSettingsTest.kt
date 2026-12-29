package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.max

/** The cell shapes, screen patterns and settings added to the screen and style effects. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ColorStyleSettingsTest {
    private val n = 128

    private fun shot(type: EffectType, vararg params: Pair<String, Float>): Bitmap {
        val m = Effect.create(type).copy(params = params.toMap())
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, 1, 8)
    }

    /** Every option of choice [key] of [type] from [added] on draws its own picture (older ones may look alike on a flat shape). */
    private fun distinct(type: EffectType, key: String, vararg others: Pair<String, Float>, added: Int = 1) {
        val options = EffectSpecs.spec(type).param(key)!!.options
        val shots = options.indices.map { shot(type, key to it.toFloat(), *others) }
        val same = options.indices.flatMap { i -> (max(i + 1, added) until options.size).filter { shots[i].sameAs(shots[it]) }.map { "${options[i]} = ${options[it]}" } }
        assertTrue("$type $key: $same", same.isEmpty())
    }

    @Test fun halftoneShapesAndLayouts() {
        distinct(EffectType.HALFTONE, "kind", "size" to 0.8f)
        distinct(EffectType.HALFTONE, "grid", "size" to 0.8f)
    }

    @Test fun ledAndDotShapes() {
        distinct(EffectType.LED, "look", "cell" to 0.9f, "dot" to 0.9f)
        distinct(EffectType.DOT_MATRIX, "shape", "size" to 0.9f)
    }

    @Test fun patternsAndCells() {
        distinct(EffectType.DITHER, "matrix", "scale" to 2f, added = 3)
        distinct(EffectType.STAINED_GLASS, "kind")
        distinct(EffectType.ASCII_ART, "chars", "size" to 0.8f)
        distinct(EffectType.RETRO_PALETTE, "palette")
    }

    @Test fun crosshatchAngleAndWeight() {
        val plain = shot(EffectType.CROSSHATCH)
        assertTrue(!plain.sameAs(shot(EffectType.CROSSHATCH, "angle" to 30f)))
        assertTrue(!plain.sameAs(shot(EffectType.CROSSHATCH, "weight" to 0.5f)))
        assertTrue(plain.sameAs(shot(EffectType.CROSSHATCH, "angle" to 0f, "weight" to 0.22f)))
    }

    /** A shape is empty-to-full as its radius grows: the center of a filled one is inside. */
    @Test fun cellShapesAreInsideAtTheCenter() {
        for (s in CellShapes.CIRCLE..CellShapes.TRIANGLE) {
            if (s == CellShapes.RING) continue
            assertTrue("shape $s", CellShapes.sd(s, 0.001f, 0.001f, 0.6f) < 0f)
            assertTrue("shape $s", CellShapes.sd(s, 2f, 2f, 0.6f) > 0f)
        }
    }
}
