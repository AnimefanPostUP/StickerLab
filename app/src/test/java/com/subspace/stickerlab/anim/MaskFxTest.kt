package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Mask effect ([Masks]) through the whole frame renderer (CPU): a flat red background cut to other layers. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MaskFxTest {
    private fun flat(color: Int, id: String = "bg") = Effect.create(EffectType.BACKGROUND).copy(id = id, params = mapOf("speed" to 0f), colors = mapOf("c1" to color, "c2" to color, "c3" to color))
    private fun mask(source: Int, vararg p: Pair<String, Float>) = Effect.create(EffectType.MASK).copy(id = "k", params = mapOf(Masks.SOURCE to source.toFloat()) + p)
    private fun red(vararg m: Effect) = Element(id = "r", kind = ElementKind.BACKGROUND, mods = listOf(flat(Color.RED)) + m)
    private fun star(id: String, x: Float, visible: Boolean = true, parent: String? = null, mods: List<Effect> = emptyList()) = Element(
        id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), parentId = parent,
        transform = Transform(x = x, y = 0.5f, size = 0.3f), mods = mods, visible = visible,
    )
    private fun doc(vararg e: Element) = AnimDoc(version = Migration.VERSION, elements = e.toList())
    private fun draw(d: AnimDoc): Bitmap = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, d, 0, 12)
    private fun Bitmap.a(x: Int) = Color.alpha(getPixel(x, 48))
    private fun Bitmap.isRed(x: Int) = getPixel(x, 48) == Color.RED

    @Test fun theLayerBehind() {
        val m = mask(Masks.FROM_BEHIND)
        val b = draw(doc(star("far", 0.75f), star("s", 0.25f), red(m)))
        assertTrue(b.isRed(24))
        // the one further behind is no mask: it shows as it is
        assertTrue(b.a(72) > 200 && !b.isRed(72)); assertEquals(0, b.a(48))
        // the mask layer itself is not drawn, unless wanted, or the effect is off
        val out = doc(star("s", 0.25f), red(m.copy(params = m.params + ("keep" to 1f))))
        assertEquals(0, draw(out).a(24)); assertTrue(draw(out).isRed(72))
        val seen = draw(out.updateElement("r") { e -> e.updateMod("k") { it.copy(params = it.params + (Masks.HIDE to 0f)) } })
        assertTrue(seen.a(24) > 200 && !seen.isRed(24))
        assertEquals(setOf("s"), Masks.hidden(out))
        assertTrue(Masks.hidden(out.updateElement("r") { e -> e.updateMod("k") { it.copy(on = false) } }).isEmpty())
        // a hidden one works too; with none the element stays whole
        assertTrue(draw(doc(star("s", 0.25f, visible = false), red(m))).let { it.isRed(24) && it.a(72) == 0 })
        assertTrue(draw(doc(red(m))).let { it.isRed(24) && it.isRed(72) })
    }

    @Test fun childrenAllBelowAndPicked() {
        val kids = doc(red(mask(Masks.FROM_CHILDREN)), star("a", 0.2f, parent = "r"), star("b", 0.8f, parent = "r"))
        draw(kids).let { assertTrue(it.isRed(19) && it.isRed(77)); assertEquals(0, it.a(48)) }
        val below = doc(star("a", 0.2f), star("b", 0.8f), star("c", 0.5f, visible = false), red(mask(Masks.FROM_BELOW)))
        draw(below).let { assertTrue(it.isRed(19) && it.isRed(77)); assertEquals(0, it.a(48)) }
        val pick = doc(star("a", 0.2f), red(mask(Masks.FROM_PICKED).copy(cutElement = "b")), star("b", 0.8f))
        draw(pick).let { assertTrue(it.isRed(77) && !it.isRed(19) && it.a(19) > 200) }
    }

    /** The mask is the layer with its effects; brightness for one that fills the frame. */
    @Test fun withItsEffectsAndByBrightness() {
        val white = Element(id = "w", kind = ElementKind.BACKGROUND, mods = listOf(flat(Color.WHITE)))
        val black = white.copy(mods = listOf(flat(Color.BLACK)))
        val by = mask(Masks.FROM_BEHIND, "by" to 1f)
        assertTrue(draw(doc(white, red(by))).isRed(48)); assertEquals(0, draw(doc(black, red(by))).a(48))
        assertTrue(draw(doc(black, red(mask(Masks.FROM_BEHIND)))).isRed(48))
        // a mask that is masked itself: only where both are
        val inner = Effect.create(EffectType.MASK).copy(id = "k2", params = mapOf(Masks.SOURCE to 3f), cutElement = "s")
        val both = draw(doc(star("s", 0.25f), white.copy(mods = white.mods + inner), red(by)))
        assertTrue(both.isRed(24)); assertEquals(0, both.a(72))
        // half strength, grey at a level, feathered
        assertEquals(128f, draw(doc(black, red(mask(Masks.FROM_BEHIND, "by" to 1f, "amount" to 0.5f)))).a(48).toFloat(), 3f)
        val grey = white.copy(mods = listOf(flat(0xFF606060.toInt())))
        assertEquals(0, draw(doc(grey, red(mask(Masks.FROM_BEHIND, "by" to 1f, "hard" to 1f)))).a(48))
        assertTrue(draw(doc(grey, red(mask(Masks.FROM_BEHIND, "by" to 1f, "hard" to 1f, "level" to 0.2f)))).isRed(48))
        val soft = draw(doc(star("s", 0.5f), red(mask(Masks.FROM_BEHIND, "feather" to 0.1f))))
        assertTrue((0 until 96).count { soft.a(it) in 30..220 } > 8)
    }

    @Test fun grabPassAndBuffer() {
        val set = Effect.create(EffectType.GRAB_PASS).copy(text = "G")
        draw(doc(star("s", 0.25f, visible = false, mods = listOf(set)), red(mask(Masks.FROM_GRAB).copy(text = "G")))).let { assertTrue(it.isRed(24)); assertEquals(0, it.a(72)) }
        val write = Effect.create(EffectType.NODE_FX).copy(params = emptyMap(), graph = NodeGraph(
            listOf(GNode("e", "element"), GNode("w", NodeLib.BUFFER_WRITE, ref = "B"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "image", "w", "image"), GLink("w", "image", "o", "color"))))
        draw(doc(star("s", 0.25f, mods = listOf(write)), red(mask(Masks.FROM_BUFFER).copy(text = "B")))).let { assertTrue(it.isRed(24)); assertEquals(0, it.a(72)) }
        // renamed with its grab write
        assertEquals("H", Grabs.rename(doc(red(mask(Masks.FROM_GRAB).copy(text = "G"))), "G", "H").element("r")!!.mods[1].text)
    }

    /** "Effect target": only the effect drawn after the Mask is cut, what was there before stays. */
    @Test fun onlyTheEffectAfterIt() {
        val m = mask(Masks.FROM_BEHIND, Masks.CUTS to 1f)
        val b = draw(doc(star("s", 0.25f), red(m, flat(Color.GREEN, "g").copy(blend = ModBlend.OVER))))
        assertEquals(Color.GREEN, b.getPixel(24, 48)); assertTrue(b.isRed(48) && b.isRed(72))
        // no effect after it: nothing is cut
        draw(doc(star("s", 0.25f), red(m))).let { assertTrue(it.isRed(24) && it.isRed(72)) }
        // off: the effect after it is whole
        assertEquals(Color.GREEN, draw(doc(star("s", 0.25f), red(m.copy(on = false), flat(Color.GREEN, "g").copy(blend = ModBlend.OVER)))).getPixel(72, 48))
    }

    /** A particle shape or a trail texture as the mask: in the middle of the element. */
    @Test fun byATexture() {
        val circle = draw(doc(red(mask(Masks.FROM_SHAPE, "shape" to 0f, "size" to 0.5f))))
        assertTrue(circle.isRed(48)); assertEquals(0, circle.a(4))
        val outside = draw(doc(red(mask(Masks.FROM_SHAPE, "shape" to 0f, "size" to 0.5f, "keep" to 1f))))
        assertEquals(0, outside.a(48)); assertTrue(outside.isRed(4))
        val trail = draw(doc(red(mask(Masks.FROM_TRAIL, "size" to 0.8f))))
        assertTrue(trail.a(48) > 100)
        assertEquals("a band: nothing at the top", 0, Color.alpha(trail.getPixel(48, 4)))
    }

    /** One effect as the mask of everything drawn after the Mask; it is not drawn itself. */
    @Test fun byAnEffect() {
        val shape = flat(Color.WHITE, "shape").copy(blend = ModBlend.OVER, params = mapOf("speed" to 0f, "cutout" to 1f, "cutSize" to 0.5f))
        val m = mask(Masks.FROM_EFFECT, Masks.CUTS to 2f).copy(text = Props.mod("r", "shape"))
        val green = flat(Color.GREEN, "g").copy(blend = ModBlend.OVER)
        val blue = flat(Color.BLUE, "b").copy(blend = ModBlend.ADD)
        val b = draw(doc(red(shape, m, green, blue)))
        assertEquals("both after it, inside the circle", Color.CYAN, b.getPixel(48, 48)); assertTrue("outside: as before", b.isRed(4))
        // not hidden: the picked effect is drawn as usual too
        val seen = draw(doc(red(shape, m.copy(params = m.params + (Masks.HIDE to 0f)), blue)))
        assertEquals("its white, plus blue", Color.WHITE, seen.getPixel(48, 48))
        // no effect picked: nothing is cut
        assertEquals(Color.GREEN, draw(doc(red(m.copy(text = ""), green))).getPixel(4, 48))
    }

    private fun Bitmap.is_(x: Int, c: Int) = getPixel(x, 48) == c

    /** The layer in front, all above, and what the element shows itself as the mask. */
    @Test fun layersInFrontAndItself() {
        val front = doc(red(mask(Masks.FROM_FRONT)), star("a", 0.25f), star("b", 0.75f))
        draw(front).let { assertTrue(it.isRed(24) && it.a(72) > 200 && !it.isRed(72)); assertEquals(0, it.a(48)) }
        assertEquals(setOf("a"), Masks.hidden(front))
        val above = doc(star("c", 0.5f), red(mask(Masks.FROM_ABOVE)), star("a", 0.25f), star("b", 0.75f))
        assertEquals(listOf("a", "b"), Masks.layers(above, Masks.ABOVE, "r")!!.map { it.id })
        assertEquals(listOf("a"), Masks.layers(above, Masks.FRONT, "r")!!.map { it.id })
        // by brightness of its own picture; nothing in front: whole
        assertTrue(draw(doc(red(mask(Masks.FROM_SELF, "by" to 2f)))).isRed(48)); assertEquals(0, draw(doc(red(mask(Masks.FROM_SELF, "by" to 3f)))).a(48))
        assertTrue(draw(doc(star("a", 0.25f), red(mask(Masks.FROM_FRONT)))).isRed(48))
    }

    /** The effect before or after the Mask as what it is cut to, and as what is cut. */
    @Test fun effectsBeforeAndAfter() {
        val circle = flat(Color.WHITE, "shape").copy(blend = ModBlend.OVER, params = mapOf("speed" to 0f, "cutout" to 1f, "cutSize" to 0.5f))
        // as the mask of the element, not drawn itself
        draw(doc(red(circle, mask(Masks.FROM_EFFECT_BEFORE)))).let { assertTrue(it.isRed(48)); assertEquals(0, it.a(4)) }
        draw(doc(red(mask(Masks.FROM_EFFECT_AFTER), circle))).let { assertTrue(it.isRed(48)); assertEquals(0, it.a(4)) }
        // none there: nothing is cut
        assertTrue(draw(doc(red(mask(Masks.FROM_EFFECT_AFTER)))).isRed(4))
        // only the effect before the Mask is cut
        val green = flat(Color.GREEN, "g").copy(blend = ModBlend.OVER)
        val b = draw(doc(star("s", 0.25f), red(green, mask(Masks.FROM_BEHIND, Masks.CUTS to 3f))))
        assertTrue(b.is_(24, Color.GREEN) && b.isRed(72))
        // the element alone: what the effects drew does not count
        // (a yellow star has little blue, so little of the white over it stays)
        val white = flat(Color.WHITE, "w").copy(blend = ModBlend.OVER)
        assertTrue(draw(doc(star("r", 0.5f, mods = listOf(white, mask(Masks.FROM_ALONE, "by" to 2f))))).is_(48, Color.WHITE))
        assertTrue(draw(doc(star("r", 0.5f, mods = listOf(white, mask(Masks.FROM_ALONE, "by" to 4f))))).a(48) in 40..80)
        // (a Panel's first Backgrounds are its picture)
        assertTrue(draw(doc(red(green, mask(Masks.FROM_ALONE, "by" to 3f)))).is_(48, Color.GREEN))
        assertEquals(0, draw(doc(red(green, mask(Masks.FROM_ALONE, "by" to 2f)))).a(48))
        // an effect's own mask: by the one after it
        val own = green.copy(clip = true, params = green.params + (EffectMask.SOURCE to EffectMask.EFFECT_AFTER.toFloat()) + (EffectMask.key(Masks.HIDE) to 1f))
        draw(doc(red(own, circle))).let { assertTrue(it.is_(48, Color.GREEN) && it.isRed(4)) }
    }

    /** The two lists of sources are the same ones in another order. */
    @Test fun sourcesOfBoth() {
        val all = Masks.spec.param(Masks.SOURCE)!!.options
        for (i in all.indices) { assertEquals(i, EffectMask.toMasks(EffectMask.fromMasks(i))); assertEquals(all[i], EffectMask.param(EffectMask.SOURCE)!!.options[EffectMask.fromMasks(i)]) }
        // (saved numbers)
        assertEquals(listOf("Element so far", "Element alone", "Effect before it", "Layer behind", "Children", "All below", "Pick a layer", "Grab write", "Buffer", "Particle shape", "Trail", "An effect"), EffectMask.param(EffectMask.SOURCE)!!.options.take(12))
    }

    /** The mask by itself: white where it keeps, black everywhere else. */
    @Test fun theMaskAsAPicture() {
        fun view(d: AnimDoc, id: String = "k") = draw(d.copy(maskView = "r" to id, solo = setOf("r")))
        fun check(name: String, b: Bitmap, white: List<Int>, black: List<Int>) { white.forEach { assertTrue("$name $it ${Integer.toHexString(b.getPixel(it, 48))}", b.is_(it, Color.WHITE)) }; black.forEach { assertTrue("$name $it ${Integer.toHexString(b.getPixel(it, 48))}", b.is_(it, Color.BLACK)) } }
        val green = flat(Color.GREEN, "g").copy(blend = ModBlend.OVER)
        val circle = flat(Color.WHITE, "shape").copy(blend = ModBlend.OVER, params = mapOf("speed" to 0f, "cutout" to 1f, "cutSize" to 0.5f))
        for (cuts in 0..3) check("cuts $cuts", view(doc(star("s", 0.25f), red(mask(Masks.FROM_BEHIND, Masks.CUTS to cuts.toFloat()), green))), listOf(24), listOf(48, 72))
        check("outside", view(doc(star("s", 0.25f), red(mask(Masks.FROM_BEHIND, "keep" to 1f), green))), listOf(48, 72), listOf(24))
        check("effect after", view(doc(red(mask(Masks.FROM_EFFECT_AFTER, Masks.HIDE to 0f), circle, green))), listOf(48), listOf(4))
        check("effect before", view(doc(red(green, circle, mask(Masks.FROM_EFFECT_BEFORE)))), listOf(48), listOf(4))
        // an effect's own; of an element that is not the whole frame, faint and off
        val own = green.copy(clip = true)
        val small = star("r", 0.25f, mods = listOf(own)).let { it.copy(transform = it.transform.copy(opacity = 0.3f)) }
        check("its shape", view(doc(small), "g"), listOf(24), listOf(48, 72))
        check("picked", view(doc(star("s", 0.75f), red(own.copy(maskElement = "s", params = own.params + (EffectMask.SOURCE to 6f)))), "g"), listOf(72), listOf(24, 48))
        check("nothing there", view(doc(red(mask(Masks.FROM_FRONT)))), listOf(4, 48), emptyList())
        // the camera's
        val cam = doc(star("s", 0.25f)).let { it.copy(camera = it.camera.copy(mods = listOf(mask(Masks.FROM_SELF)))) }
        check("camera", draw(cam.copy(maskView = cam.camera.id to "k")), listOf(24), listOf(48, 72))
    }
}
