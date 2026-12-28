package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The added settings of the warps and wipes: each new option draws its own picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DistortSettingsTest {
    private val n = 96

    private fun shot(type: EffectType, params: Map<String, Float>, i: Int): Bitmap {
        val m = Effect.create(type).copy(params = params)
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 16), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, 16)
    }

    /** Every value of [key] looks unlike every other in at least one frame. */
    private fun distinct(type: EffectType, key: String, values: List<Float>, with: Map<String, Float> = emptyMap()) {
        val frames = listOf(2, 3, 4, 5)
        val shots = values.map { v -> frames.map { shot(type, with + (key to v), it) } }
        for (a in values.indices) for (b in a + 1 until values.size) {
            assertTrue("$type $key: ${values[a]} draws as ${values[b]}", frames.indices.any { !shots[a][it].sameAs(shots[b][it]) })
        }
    }

    private fun options(type: EffectType, key: String) = EffectSpecs.spec(type).param(key)!!.options.indices.map { it.toFloat() }

    @Test fun wipeOptions() {
        distinct(EffectType.CIRCLE_WIPE, "shape", options(EffectType.CIRCLE_WIPE, "shape"))
        distinct(EffectType.TILE_POP, "shape", options(EffectType.TILE_POP, "shape"))
        distinct(EffectType.TILE_POP, "order", options(EffectType.TILE_POP, "order"))
        distinct(EffectType.CLOCK_WIPE, "way", options(EffectType.CLOCK_WIPE, "way"))
        distinct(EffectType.CLOCK_WIPE, "start", listOf(0f, 90f))
        distinct(EffectType.BLINDS, "dir", options(EffectType.BLINDS, "dir"))
        distinct(EffectType.BARN_DOORS, "dir", options(EffectType.BARN_DOORS, "dir"))
        distinct(EffectType.WIPE, "shape", options(EffectType.WIPE, "shape"))
    }

    @Test fun displaceOptions() {
        distinct(EffectType.DISPLACE, "pattern", options(EffectType.DISPLACE, "pattern"))
        distinct(EffectType.DISPLACE, "angle", listOf(0f, 90f))
    }
}
