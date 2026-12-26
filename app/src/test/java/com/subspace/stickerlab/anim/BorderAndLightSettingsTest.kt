package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added shape, line weight and wave height settings each change the picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BorderAndLightSettingsTest {
    private fun shot(type: ModType, params: Map<String, Float>): Bitmap {
        val m = VisualMod.create(type).copy(params = params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(m)),
        ))
        return FrameRenderer(128, allowGpu = false).render(StickerSource { null }, d, 3, 8)
    }

    /** Every option of the choice [key] after the plain one looks different from all before it. */
    private fun eachOptionDiffers(type: ModType, key: String) {
        val options = ModSpecs.spec(type).param(key)!!.options.indices
        val shots = options.map { shot(type, mapOf(key to it.toFloat())) }
        for (a in options) for (b in options) if (a < b) assertTrue("$type: $key $a looks as $b", !shots[a].sameAs(shots[b]))
    }

    @Test fun borderUnitsTakeOtherShapesAndTurn() {
        eachOptionDiffers(ModType.BORDER_DOTS, "shape")
        for (key in STAMP_BORDERS) {
            val t = ModType.valueOf("BORDER_$key")
            assertTrue("$t shape", !shot(t, mapOf("shape" to 1f)).sameAs(shot(t, emptyMap())))
        }
        assertTrue(!shot(ModType.BORDER_SQUARES, mapOf("turn" to 30f)).sameAs(shot(ModType.BORDER_SQUARES, emptyMap())))
    }

    @Test fun borderLinesTakeWeightAndWaveHeight() {
        for (key in LINE_BORDERS) {
            val t = ModType.valueOf("BORDER_$key")
            assertTrue("$t weight", !shot(t, mapOf("weight" to 2.5f)).sameAs(shot(t, emptyMap())))
        }
        for (key in WAVE_BORDERS) {
            val t = ModType.valueOf("BORDER_$key")
            assertTrue("$t amp", !shot(t, mapOf("amp" to 1.8f)).sameAs(shot(t, emptyMap())))
        }
    }

    @Test fun irisAndLaserShapes() {
        eachOptionDiffers(ModType.BORDER_VIG_IRIS, "shape")
        eachOptionDiffers(ModType.SPOT_IRIS, "shape")
        eachOptionDiffers(ModType.LASER_TUNNEL, "shape")
        eachOptionDiffers(ModType.LASER_FIGURE, "shape")
        eachOptionDiffers(ModType.LASER_TRACER, "shape")
    }
}
