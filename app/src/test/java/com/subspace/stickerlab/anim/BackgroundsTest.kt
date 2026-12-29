package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Background effect's variations: all named apart, each a real pattern (the flat basics aside) that loops. */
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
    fun namedVariationsInTheirCategories() {
        assertEquals(638, BgStyles.size)
        assertEquals(BgStyles.size, BgStyles.styles.map { it.name }.toSet().size)
        // the first 200 keep their place (documents store the index)
        assertEquals("Candy stripes", BgStyles.get(0).name)
        assertEquals("Sunrise", BgStyles.get(199).name)
        // the Background element's former patterns, in Pattern's order
        com.subspace.stickerlab.data.Pattern.entries.forEach { p -> assertEquals(p.label, BgStyles.get(BgStyles.BASICS + p.ordinal).name) }
        BgStyles.CATEGORIES.indices.forEach { c -> assertTrue(BgStyles.CATEGORIES[c], BgStyles.styles.count { it.cat == c } >= 7) }
        assertEquals(BgStyles.CATEGORIES.indices.toSet(), BgStyles.ORDER.toSet())
        assertEquals(BgStyles.CATEGORIES.size, BgStyles.ORDER.size)
    }

    @Test
    fun everyVariationDrawsAPatternAndLoops() {
        val flat = mutableListOf<String>()
        val jumps = mutableListOf<String>()
        for (i in 0 until BgStyles.size) {
            val st = BgStyles.get(i)
            val name = st.name
            // somewhere in the loop it is more than one color (one color per frame: changes over the loop, or Solid)
            val distinct = if (st.flat) listOf(0f, 0.25f, 0.5f).map { t -> pixels(i, t)[0] }.toSet().size.coerceAtLeast(if (name == "Solid") 2 else 1)
            else listOf(0f, 0.25f, 0.5f).maxOf { t -> pixels(i, t).toSet().size }
            if (distinct < 2) flat += name
            val nan = (0 until 64).any { k -> st.field.v((k % 8) - 4f + 0.37f, (k / 8) - 4f + 0.21f, k / 64f, 0.5f, 7).isNaN() }
            if (nan) flat += "$name (NaN)"
            // the end of the loop is its start again
            val a = pixels(i, 0f); val b = pixels(i, 1f)
            val off = a.indices.count { k ->
                val x = a[k]; val y = b[k]
                (0..24 step 8).any { sh -> kotlin.math.abs(((x ushr sh) and 255) - ((y ushr sh) and 255)) > 8 }
            }
            if (off > a.size / 50) jumps += "$name ($off px)"
        }
        // (small specks: too few pixels for the check above)
        val dust = BgStyles.indexOf("Dust")
        val pixels0 = pixels(dust, 0f); val pixels1 = pixels(dust, 1f)
        assertTrue("Dust jumps", pixels0.indices.none { k -> val x = pixels0[k]; val y = pixels1[k]; (0..24 step 8).any { kotlin.math.abs(((x ushr it) and 255) - ((y ushr it) and 255)) > 8 } })
        assertTrue("flat: $flat", flat.isEmpty())
        assertTrue("not looping: $jumps", jumps.isEmpty())
    }

    @Test
    fun oldBackgroundPatternBecomesItsBackgroundEffect() {
        val el = Element(
            id = "bg", kind = ElementKind.BACKGROUND,
            pattern = com.subspace.stickerlab.data.BackdropSettings(on = true, pattern = com.subspace.stickerlab.data.Pattern.RAYS, colorA = 0xFF112233.toInt(), speed = 2, opacity = 0.5f),
        )
        val doc = AnimDoc(
            version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(el),
            links = listOf(com.subspace.stickerlab.data.PropLink(source = "e/bg/g/speed", target = "e/bg/g/angle")),
        )
        val up = com.subspace.stickerlab.data.Migration.upgrade(doc)
        val bg = up.element("bg")!!
        assertTrue(!bg.pattern.on)
        val m = bg.mods.single()
        assertEquals(EffectType.BACKGROUND, m.type)
        assertEquals(BgStyles.BASICS + com.subspace.stickerlab.data.Pattern.RAYS.ordinal, m.i("style"))
        assertEquals(0xFF112233.toInt(), m.c("c1"))
        assertEquals(2, m.i("speed"))
        assertEquals(0.5f, m.opacity)
        assertEquals("e/bg/x/${m.id}/speed", up.links.single().source)
        // drawn again (every frame upgrades): the same effect
        assertEquals(up, com.subspace.stickerlab.data.Migration.upgrade(doc))
        assertEquals(up, com.subspace.stickerlab.data.Migration.upgrade(up))
    }

    @Test
    fun savedBackgroundPrefabCarriesItsEffects() {
        val Prefabs = com.subspace.stickerlab.data.Prefabs
        val look = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to 250f, "speed" to 2f), colors = mapOf("c1" to 0xFF112233.toInt()))
        val wave = Effect.create(EffectType.WAVE)
        val src = Element(id = "bg1", kind = ElementKind.BACKGROUND, mods = listOf(look, wave), adjust = com.subspace.stickerlab.data.ColorAdjust(brightness = 0.3f))
        val doc = AnimDoc(
            version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(src),
            links = listOf(com.subspace.stickerlab.data.PropLink(source = "e/bg1/x/${look.id}/speed", target = "e/bg1/x/${wave.id}/speed")),
        )
        val saved = Prefabs.captureBackdrop(doc, "Mine", "bg1")
        // stored and read back as the library does
        val json = com.subspace.stickerlab.data.LabStore.json
        val pf = json.decodeFromString(com.subspace.stickerlab.data.Prefab.serializer(), json.encodeToString(com.subspace.stickerlab.data.Prefab.serializer(), saved))
        assertEquals(1, pf.links.size)

        // restyles another project's Background (an old one with its own pattern included)
        val old = Element(id = "bg2", kind = ElementKind.BACKGROUND, pattern = com.subspace.stickerlab.data.BackdropSettings(on = true))
        val other = com.subspace.stickerlab.data.Migration.upgrade(AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(old)))
        val (restyled, id) = Prefabs.instantiate(other, pf, null, null)
        assertEquals("bg2", id)
        val bg = restyled.element("bg2")!!
        assertEquals(listOf(EffectType.BACKGROUND, EffectType.WAVE), bg.mods.map { it.type })
        assertEquals(250, bg.mods[0].i("style"))
        assertEquals(0xFF112233.toInt(), bg.mods[0].c("c1"))
        assertEquals(0.3f, bg.adjust.brightness)
        assertTrue(!bg.pattern.on)
        val l = restyled.links.single()
        assertEquals("e/bg2/x/${bg.mods[0].id}/speed", l.source)
        assertEquals("e/bg2/x/${bg.mods[1].id}/speed", l.target)
        // used twice: fresh ids, still one link
        val (twice, _) = Prefabs.instantiate(restyled, pf, "bg2", null)
        assertEquals(1, twice.links.size)
        assertTrue(twice.element("bg2")!!.mods[0].id != bg.mods[0].id)

        // no Background yet: added at the bottom
        val (added, newId) = Prefabs.instantiate(AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION), pf, null, null)
        assertEquals(newId, added.elements.first().id)
        assertEquals(2, added.elements.first().mods.size)
    }

    @Test
    fun movingEffectsOnABackgroundDoNotShowItsEdge() {
        val solid = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to BgStyles.BASICS.toFloat()), colors = mapOf("c1" to 0xFF3366FF.toInt()))
        for (type in listOf(EffectType.WAVE, EffectType.TWIRL, EffectType.RGB_SPLIT)) {
            val doc = AnimDoc(
                version = com.subspace.stickerlab.data.Migration.VERSION,
                elements = listOf(Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(solid, Effect.create(type).copy(params = mapOf("amount" to 1f, "dir" to 2f))))),
            )
            val r = FrameRenderer(96, allowGpu = false)
            for (f in listOf(0, 3, 7)) {
                val b = r.render(ImageSource { null }, doc, f, 12, false)
                for (k in 0 until 96 step 5) for ((x, y) in listOf(k to 0, k to 95, 0 to k, 95 to k)) {
                    assertTrue("$type frame $f at $x,$y", (b.getPixel(x, y) ushr 24) > 240)
                }
            }
        }
    }

    @Test
    fun backgroundFillsTheFrameBehindTheElement() {
        val bg = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to 0f))
        val doc = AnimDoc(
            version = com.subspace.stickerlab.data.Migration.VERSION,
            elements = listOf(
                Element(
                    id = "s", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
                    transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(bg),
                ),
            ),
        )
        val b = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, doc, 0, 12, false)
        // the corners (far from the small star) are covered
        for ((x, y) in listOf(2 to 2, 93 to 2, 2 to 93, 93 to 93)) assertTrue("corner $x,$y", (b.getPixel(x, y) ushr 24) > 200)
    }

    /** The add menu's Backgrounds pages list every variation category exactly once. */
    @Test
    fun everyVariationCategoryOnOnePage() {
        val listed = com.subspace.stickerlab.data.BgPages.PAGES.values.flatten()
        org.junit.Assert.assertEquals(listed.size, listed.toSet().size)
        org.junit.Assert.assertEquals(BgStyles.CATEGORIES.indices.toSet(), listed.toSet())
        org.junit.Assert.assertTrue(com.subspace.stickerlab.data.BgPages.PAGES.keys.all { it.tab == com.subspace.stickerlab.data.FxTab.BACKGROUNDS })
    }
}
