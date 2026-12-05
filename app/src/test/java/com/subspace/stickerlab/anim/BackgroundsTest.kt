package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Background effect's variations: 200, all named apart, each a real (not flat) pattern that loops. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BackgroundsTest {
    private val n = 48

    private fun pixels(i: Int, t: Float): IntArray {
        val st = BgStyles.get(i)
        val px = IntArray(n * n)
        BgStyles.renderInto(px, st, n, n, n / 2f, n / 2f, n.toFloat(), t, 1, 0.5f, 0f, 0.5f, 0.1f, 0, st.colors[0], st.colors[1], st.colors[2])
        return px
    }

    @Test
    fun twoHundredNamedVariationsInTenCategories() {
        assertEquals(200, BgStyles.size)
        assertEquals(200, BgStyles.styles.map { it.name }.toSet().size)
        BgStyles.CATEGORIES.indices.forEach { c -> assertEquals(BgStyles.CATEGORIES[c], 20, BgStyles.styles.count { it.cat == c }) }
    }

    @Test
    fun everyVariationDrawsAPatternAndLoops() {
        val flat = mutableListOf<String>()
        val jumps = mutableListOf<String>()
        for (i in 0 until BgStyles.size) {
            val name = BgStyles.get(i).name
            // somewhere in the loop it is more than one color
            val distinct = listOf(0f, 0.25f, 0.5f).maxOf { t -> pixels(i, t).toSet().size }
            if (distinct < 2) flat += name
            // the end of the loop is its start again
            val a = pixels(i, 0f); val b = pixels(i, 1f)
            val off = a.indices.count { k ->
                val x = a[k]; val y = b[k]
                (0..24 step 8).any { sh -> kotlin.math.abs(((x ushr sh) and 255) - ((y ushr sh) and 255)) > 8 }
            }
            if (off > a.size / 50) jumps += "$name ($off px)"
        }
        assertTrue("flat: $flat", flat.isEmpty())
        assertTrue("not looping: $jumps", jumps.isEmpty())
    }

    @Test
    fun backgroundFillsTheFrameBehindTheElement() {
        val bg = VisualMod.create(ModType.BACKGROUND).copy(params = mapOf("style" to 0f))
        val doc = AnimDoc(
            version = com.subspace.stickerlab.data.Migration.VERSION,
            elements = listOf(
                Element(
                    id = "s", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
                    transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(bg),
                ),
            ),
        )
        val b = FrameRenderer(96, allowGpu = false).render(StickerSource { null }, doc, 0, 12, false)
        // the corners (far from the small star) are covered
        for ((x, y) in listOf(2 to 2, 93 to 2, 2 to 93, 93 to 93)) assertTrue("corner $x,$y", (b.getPixel(x, y) ushr 24) > 200)
    }
}
