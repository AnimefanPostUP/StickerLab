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

    private fun shot(type: ModType, vararg params: Pair<String, Float>): Bitmap {
        val m = VisualMod.create(type).copy(params = params.toMap())
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(StickerSource { null }, d, 1, 8)
    }

    /** Every option of choice [key] of [type] from [added] on draws its own picture (older ones may look alike on a flat shape). */
    private fun distinct(type: ModType, key: String, vararg others: Pair<String, Float>, added: Int = 1) {
        val options = ModSpecs.spec(type).param(key)!!.options
        val shots = options.indices.map { shot(type, key to it.toFloat(), *others) }
        val same = options.indices.flatMap { i -> (max(i + 1, added) until options.size).filter { shots[i].sameAs(shots[it]) }.map { "${options[i]} = ${options[it]}" } }
        assertTrue("$type $key: $same", same.isEmpty())
    }

    @Test fun halftoneShapesAndLayouts() {
        distinct(ModType.HALFTONE, "kind", "size" to 0.8f)
        distinct(ModType.HALFTONE, "grid", "size" to 0.8f)
    }

    @Test fun ledAndDotShapes() {
        distinct(ModType.LED, "look", "cell" to 0.9f, "dot" to 0.9f)
        distinct(ModType.DOT_MATRIX, "shape", "size" to 0.9f)
    }

    @Test fun patternsAndCells() {
        distinct(ModType.DITHER, "matrix", "scale" to 2f, added = 3)
        distinct(ModType.STAINED_GLASS, "kind")
        distinct(ModType.ASCII_ART, "chars", "size" to 0.8f)
        distinct(ModType.RETRO_PALETTE, "palette")
    }

    @Test fun crosshatchAngleAndWeight() {
        val plain = shot(ModType.CROSSHATCH)
        assertTrue(!plain.sameAs(shot(ModType.CROSSHATCH, "angle" to 30f)))
        assertTrue(!plain.sameAs(shot(ModType.CROSSHATCH, "weight" to 0.5f)))
        assertTrue(plain.sameAs(shot(ModType.CROSSHATCH, "angle" to 0f, "weight" to 0.22f)))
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
