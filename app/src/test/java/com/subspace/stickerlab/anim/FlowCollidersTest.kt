package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What flows meets the elements that stand still, and the Colliders only when it is told to. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FlowCollidersTest {
    private val s = 160
    private fun doc(vararg e: Element) = AnimDoc(version = Migration.VERSION, elements = e.toList())
    private fun scene(type: EffectType, vararg p: Pair<String, Float>, with: List<Element> = emptyList()): AnimDoc {
        // (a picture that shows nothing but the effect)
        val back = Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(type).copy(id = "f").let { it.copy(params = it.params + p.toMap()) }))
        return doc(*with.toTypedArray(), back)
    }
    private fun draw(d: AnimDoc): Bitmap = FrameRenderer(s, allowGpu = false).render(ImageSource { null }, d, 3, 12)
    /** How much is there in a box (shares of the frame), 0..255. */
    private fun Bitmap.much(l: Float, t: Float, r: Float, b: Float): Float {
        var n = 0L; var c = 0
        for (y in (t * s).toInt() until (b * s).toInt()) for (x in (l * s).toInt() until (r * s).toInt()) { n += Color.alpha(getPixel(x, y)); c++ }
        return n / c.toFloat()
    }
    private fun box(affects: Int = Affects.PARTICLES) = Element(id = "c", kind = ElementKind.COLLIDER, affects = affects, collider = ColliderSettings(shape = ColliderSettings.BOX, width = 0.5f, height = 0.2f), transform = Transform(x = 0.5f, y = 0.4f, size = 1f))
    private val plain = arrayOf("mist" to 0f, "pool" to 0f, "splash" to 0f)

    @Test fun waterFallsOnColliders() {
        val free = draw(scene(EffectType.SIM_FALL_BG, *plain)).much(0.42f, 0.36f, 0.58f, 0.44f)
        val off = draw(scene(EffectType.SIM_FALL_BG, *plain, with = listOf(box()))).much(0.42f, 0.36f, 0.58f, 0.44f)
        val on = draw(scene(EffectType.SIM_FALL_BG, *plain, FlowWalls.USE to 1f, with = listOf(box())))
        println("in the box: free $free, not used $off, used ${on.much(0.42f, 0.36f, 0.58f, 0.44f)}; below it ${on.much(0.42f, 0.55f, 0.58f, 0.7f)}, beside it ${on.much(0.02f, 0.55f, 0.15f, 0.7f)}")
        assertTrue("$free", free > 60f); assertEquals("only when it is told to", free, off, 0.01f)
        assertTrue(on.much(0.42f, 0.36f, 0.58f, 0.44f) < free * 0.1f)
        assertTrue("it is dry below it", on.much(0.42f, 0.55f, 0.58f, 0.7f) < on.much(0.02f, 0.55f, 0.15f, 0.7f) * 0.5f)
        // one for bones only is none for it
        assertEquals(free, draw(scene(EffectType.SIM_FALL_BG, *plain, FlowWalls.USE to 1f, with = listOf(box(affects = Affects.BONES)))).much(0.42f, 0.36f, 0.58f, 0.44f), 0.01f)
    }

    @Test fun bubblesGoAroundColliders() {
        fun inside(vararg p: Pair<String, Float>) = draw(scene(EffectType.SIM_BUBBLES_BG, "count" to 160f, "look" to 2f, "gap" to 0f, *p, with = listOf(box()))).much(0.3f, 0.33f, 0.7f, 0.47f)
        val off = inside(); val on = inside(FlowWalls.USE to 1f)
        println("bubbles in the box: not used $off, used $on"); assertTrue("$off $on", off > 3f && on < off * 0.35f)
    }

    /** An element that does not move holds the water back too. */
    @Test fun waterFallsOnWhatStandsStill() {
        val star = Element(id = "e", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.4f, size = 0.5f), visible = true)
        fun below(react: Float) = draw(scene(EffectType.SIM_FALL_BG, *plain, Movers.REACT to react, "push" to 1f, with = listOf(star))).much(0.45f, 0.72f, 0.55f, 0.8f)
        val free = below(0f); val held = below(1f)
        println("below the star: free $free, held $held"); assertTrue("$free $held", held < free * 0.6f)
    }
}
