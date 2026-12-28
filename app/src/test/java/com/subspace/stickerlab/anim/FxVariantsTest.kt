package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The variants of the add menu: every one is sound, merged effects are kept, saved ones come back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FxVariantsTest {
    private val n = 96

    private fun shot(m: Effect, i: Int = 3): Bitmap {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            // text effects work on letters: only a Text element shows them
            if (EffectSpecs.spec(m.type).group == EffectGroup.TEXT) {
                Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "AB 12"), transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f), mods = listOf(m))
            } else {
                Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(m))
            },
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, 8)
    }

    @Test fun everyVariantNamesRealSettingsAndOneFamily() {
        val wrong = ArrayList<String>()
        val seen = HashMap<EffectType, EffectType>()
        for (f in FxVariants.families) {
            assertTrue("two families of ${f.head}", FxVariants.families.count { it.head == f.head } == 1)
            assertEquals("names of ${f.head}", f.variants.size, f.variants.map { it.name }.toSet().size)
            for (t in (f.variants.map { it.type } + f.head).toSet()) {
                seen.put(t, f.head)?.let { wrong += "$t is in ${it} and ${f.head}" }
            }
            for (v in f.variants) {
                val spec = EffectSpecs.spec(v.type)
                for ((k, value) in v.params) {
                    val p = spec.param(k)
                    if (p == null) wrong += "${f.head}/${v.name}: no setting $k in ${v.type}"
                    else if (p.pick != null && ParamPick.of(value) != null) continue // one of the particles' shapes
                    else if (value < p.min - 1e-4f || value > p.max + 1e-4f) wrong += "${f.head}/${v.name}: $k = $value outside ${p.min}..${p.max}"
                }
                for (k in v.colors.keys) if (spec.color(k) == null) wrong += "${f.head}/${v.name}: no color $k in ${v.type}"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun everyVariantDrawsAndDiffersFromThePlainOne() {
        val failed = ArrayList<String>()
        val same = ArrayList<String>()
        for (f in FxVariants.families) {
            val base = Effect.create(f.head)
            val plain = shot(base)
            for (v in f.variants) {
                val made = FxVariants.apply(base, v)
                assertTrue(FxVariants.isAt(made, v))
                val out = runCatching { shot(made) }.getOrElse { failed += "${f.head}/${v.name}: $it"; null } ?: continue
                // wipes are fully shown at some frames: every frame of the loop is looked at
                if (out.sameAs(plain) && (0 until 8).all { shot(made, it).sameAs(shot(base, it)) }) same += "${f.head}/${v.name}"
            }
        }
        assertTrue(failed.joinToString("\n"), failed.isEmpty())
        assertTrue("look as the plain one: $same", same.size <= FxVariants.families.size / 4)
    }

    @Test fun backgroundVariantsGoByTheirStyle() {
        val wrong = ArrayList<String>()
        for ((style, list) in BgVariants.own) {
            val i = BgStyles.indexOf(style)
            if (i < 0) { wrong += "no style $style"; continue }
            val m = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to i.toFloat()))
            val all = FxVariants.of(m, emptyList())
            if (all.map { it.name }.toSet().size != all.size) wrong += "$style: a name twice"
            if (!all[0].let { FxVariants.isAt(m, it) }) wrong += "$style: Default is not lit"
            val plain = shot(m)
            for (v in all.drop(1).take(list.size)) {
                val made = FxVariants.apply(m, v)
                if (made.i("style") != i || !FxVariants.isAt(made, v)) wrong += "$style/${v.name}: not applied"
                for ((k, x) in v.params) made.spec.param(k)!!.let { if (x < it.min || x > it.max) wrong += "$style/${v.name}: $k = $x" }
                if (shot(made).sameAs(plain)) wrong += "$style/${v.name}: as the plain one"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun backgroundTilesShowOnlyTheBackground() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val i = BgStyles.indexOf("Terrazzo"); val st = BgStyles.get(i)
        val m = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to i.toFloat(), "speed" to 0f), colors = mapOf("c1" to st.colors[0], "c2" to st.colors[1], "c3" to st.colors[2]))
        val b = StylePreviews.variant(ctx, m)!!; val s = b.width; val px = IntArray(s * s)
        BgStyles.renderInto(px, st, s, s, s / 2f, s / 2f, s.toFloat(), 0f, 0, 0.5f, 0f, 0.5f, 0.1f, 0, st.colors[0], st.colors[1], st.colors[2])
        val off = px.indices.count { k -> (0..2).any { q -> kotlin.math.abs(((px[k] ushr (8 * q)) and 255) - ((b.getPixel(k % s, k / s) ushr (8 * q)) and 255)) > 40 } }
        assertTrue("$off of ${px.size} pixels are not the background's", off < px.size / 20)
    }

    @Test fun typedWordsStayAcrossVariants() {
        val type = EffectType.entries.first { EffectSpecs.spec(it).text?.isNotEmpty() == true }
        val typed = Effect.create(type).copy(text = "my words")
        assertEquals("my words", FxVariants.apply(typed, FxVariant("x", type)).text)
        assertEquals(EffectSpecs.spec(type).text, FxVariants.apply(Effect.create(type), FxVariant("x", type)).text)
    }

    @Test fun savedVariantsComeBack() {
        val file = File.createTempFile("fxp", ".json").also { it.delete() }
        val m = Effect.create(EffectType.GLOW).let { it.copy(opacity = 0.5f, params = mapOf(it.spec.params[0].key to it.spec.params[0].max)) }
        FxPresetStore(file).add("Mine", m)
        val back = FxPresetStore(file).saved.value
        assertEquals(listOf("Mine"), back.map { it.name })
        val offered = FxVariants.of(EffectType.GLOW, back).last()
        assertEquals("Mine", offered.name)
        val made = FxVariants.apply(Effect.create(EffectType.GLOW), offered)
        assertEquals(m.params, made.params)
        assertEquals(0.5f, made.opacity, 1e-6f)
        FxPresetStore(file).remove(back[0].id)
        assertTrue(FxPresetStore(file).saved.value.isEmpty())
    }
}
