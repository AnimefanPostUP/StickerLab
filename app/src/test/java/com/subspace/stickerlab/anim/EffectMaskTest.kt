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

/** The mask of an effect ([EffectMask]): at first the element's shape, as before; then any other. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectMaskTest {
    private fun flat(color: Int, id: String, vararg p: Pair<String, Float>) = Effect.create(EffectType.BACKGROUND).copy(id = id, blend = ModBlend.OVER, params = mapOf("speed" to 0f) + p, colors = mapOf("c1" to color, "c2" to color, "c3" to color))
    private fun masked(source: Int, vararg p: Pair<String, Float>) = flat(Color.GREEN, "g").copy(clip = true, params = mapOf("speed" to 0f, EffectMask.SOURCE to source.toFloat()) + p)
    private fun shape(id: String, x: Float, size: Float, vararg m: Effect) = Element(id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = x, y = 0.5f, size = size), mods = m.toList())
    private fun red(vararg m: Effect) = Element(id = "r", kind = ElementKind.BACKGROUND, mods = listOf(flat(Color.RED, "bg")) + m)
    private fun doc(vararg e: Element) = AnimDoc(version = Migration.VERSION, elements = e.toList())
    private fun draw(d: AnimDoc): Bitmap = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, d, 0, 12)
    private fun Bitmap.at(x: Int, y: Int = 48) = getPixel(x, y)

    @Test fun atFirstItsShape() {
        val m = Effect.create(EffectType.WAVE_GRADIENT).copy(id = "w"); assertTrue(EffectMask.on(m)); assertFalse(EffectMask.used(m))
        val d = doc(shape("s", 0.5f, 0.6f, m)); assertSame("nothing is changed", d, EffectMask.spread(d))
        val b = draw(d); assertEquals(255, Color.alpha(b.at(48))); assertEquals(0, Color.alpha(b.at(3)))
        // a background fills the frame until its mask is switched on
        val whole = masked(0); assertFalse(EffectMask.on(whole))
        assertEquals(Color.GREEN, draw(doc(shape("s", 0.5f, 0.6f, whole))).at(3))
        val cut = EffectMask.with(whole, true); assertTrue(EffectMask.on(cut))
        draw(doc(shape("s", 0.5f, 0.6f, cut))).let { assertEquals(Color.GREEN, it.at(48)); assertEquals(0, Color.alpha(it.at(3))) }
        assertFalse(EffectMask.on(EffectMask.with(cut, false)))
        // the same through the mask itself (a setting that does nothing there)
        val same = draw(doc(shape("s", 0.5f, 0.6f, masked(0, "@maskkeep" to 0f, "@maskfeather" to 0.0001f))))
        assertEquals(Color.GREEN, same.at(48)); assertEquals(0, Color.alpha(same.at(3)))
        // off: all over
        assertEquals(Color.GREEN, draw(doc(shape("s", 0.5f, 0.6f, masked(0, "@maskkeep" to 1f).copy(clip = false)))).at(3))
    }

    @Test fun outsideOfItAndByBrightness() {
        val out = draw(doc(shape("s", 0.5f, 0.6f, masked(0, "@maskkeep" to 1f))))
        assertEquals(Color.GREEN, out.at(3)); assertNotEquals(Color.GREEN, out.at(48))
        // a white circle on black: only where it is bright
        val dot = flat(Color.WHITE, "w", "cutout" to 1f, "cutSize" to 0.5f)
        val d = doc(red(flat(Color.BLACK, "k"), dot, masked(0, "@maskby" to 1f)))
        val b = draw(d); assertEquals(Color.GREEN, b.at(48)); assertEquals(Color.BLACK, b.at(4))
    }

    @Test fun theEffectBeforeItAndTheElementAlone() {
        val dot = flat(Color.BLUE, "w", "cutout" to 1f, "cutSize" to 0.5f)
        val b = draw(doc(red(dot, masked(EffectMask.EFFECT_BEFORE)))); assertEquals(Color.GREEN, b.at(48)); assertEquals(Color.RED, b.at(4))
        // everything was filled before it: the element alone is still the star
        val full = flat(Color.BLUE, "w")
        assertEquals(Color.GREEN, draw(doc(shape("s", 0.5f, 0.6f, full.copy(clip = false), masked(0)))).at(3))
        val alone = draw(doc(shape("s", 0.5f, 0.6f, full.copy(clip = false), masked(EffectMask.ELEMENT))))
        assertEquals(Color.GREEN, alone.at(48)); assertEquals(Color.BLUE, alone.at(3))
    }

    @Test fun anotherLayer() {
        val pick = EffectMask.FIRST + Masks.FROM_PICKED
        val m = masked(pick).copy(maskElement = "s")
        val d = doc(shape("s", 0.25f, 0.4f), red(m))
        val b = draw(d); assertEquals(Color.GREEN, b.at(24)); assertEquals(Color.RED, b.at(72))
        // hidden only when wanted
        assertTrue(Masks.hidden(Masks.resolve(d)).isEmpty())
        assertEquals(setOf("s"), Masks.hidden(Masks.resolve(doc(shape("s", 0.25f, 0.4f), red(m.copy(params = m.params + ("@maskhide" to 1f)))))))
        assertTrue(SceneLinks.of(d).any { it.target.elementId == "r" && it.source.elementId == "s" })
        // copies and variants keep it
        assertEquals("s", FxVariants.apply(m, FxVariants.of(EffectType.WAVE_GRADIENT, emptyList())[3]).let { assertEquals(pick, it.i(EffectMask.SOURCE)); it.maskElement })
    }

    /** Two masked effects, one after the other, and a Mask effect in front of one: each is cut by its own. */
    @Test fun oneAfterTheOther() {
        val left = masked(EffectMask.FIRST + Masks.FROM_PICKED).copy(maskElement = "a")
        val right = flat(Color.BLUE, "b").copy(clip = true, maskElement = "b", params = left.params)
        val d = doc(shape("a", 0.25f, 0.4f), shape("b", 0.75f, 0.4f), red(left, right))
        draw(d).let { assertEquals(Color.GREEN, it.at(24)); assertEquals(Color.BLUE, it.at(72)); assertEquals(Color.RED, it.at(48, 4)) }
        val k = Effect.create(EffectType.MASK).copy(id = "k", cutElement = "b", params = mapOf(Masks.SOURCE to Masks.FROM_PICKED.toFloat(), Masks.CUTS to 1f, Masks.HIDE to 0f))
        draw(doc(shape("a", 0.25f, 0.4f), shape("b", 0.75f, 0.4f), red(k, left))).let { assertEquals("in both: nowhere", Color.RED, it.at(24)); assertEquals(Color.RED, it.at(72)) }
    }

    @Test fun itIsSaved() {
        val m = masked(EffectMask.FIRST + Masks.FROM_PICKED).copy(maskElement = "s", maskText = "x")
        val j = kotlinx.serialization.json.Json
        assertEquals(m, j.decodeFromString(Effect.serializer(), j.encodeToString(Effect.serializer(), m)))
    }

    @Test fun settingsAreCopied() {
        val a = Effect.create(EffectType.WAVE_GRADIENT).copy(id = "a", maskElement = "s", maskText = "x", params = mapOf("height" to 0.1f, EffectMask.SOURCE to 6f, EffectMask.key("keep") to 1f, EffectMask.key("feather") to 0.1f))
        val b = Effect.create(EffectType.BACKGROUND).copy(id = "b", clip = false, params = mapOf("speed" to 2f, EffectMask.key("amount") to 0.2f))
        val n = MaskSetup.of(a).on(b, "e")
        assertEquals(MaskSetup.of(a), MaskSetup.of(n)); assertEquals(2f, n.p("speed")); assertEquals(1f, n.p(EffectMask.key("amount"))); assertTrue(EffectMask.on(n)); assertEquals("s", n.maskElement)
        // onto the Mask effect and back: what it cuts stays
        val mask = Effect.create(EffectType.MASK).copy(id = "m", params = mapOf(Masks.CUTS to 2f))
        val on = MaskSetup.of(a).on(mask, "e")
        assertEquals(Masks.FROM_PICKED, on.i(Masks.SOURCE)); assertEquals(2, on.i(Masks.CUTS)); assertEquals("s", on.cutElement); assertEquals(0.1f, on.p("feather"))
        assertEquals(MaskSetup.of(a), MaskSetup.of(on))
        // not cut to itself
        assertEquals("", MaskSetup(text = Props.mod("e", "b")).on(b, "e").maskText)
    }

    @Test fun presetsAreMasks() {
        for ((name, p) in MaskSetup.PRESETS) {
            assertTrue(name, p.values.all { (k, v) -> EffectMask.param(k)!!.let { v in it.min..it.max && v != it.default } })
            assertEquals(name, p, MaskSetup.of(p.on(Effect.create(EffectType.WAVE_GRADIENT), "e")))
        }
        assertEquals(MaskSetup.PRESETS.size, MaskSetup.PRESETS.distinctBy { it.second }.size)
    }
}
