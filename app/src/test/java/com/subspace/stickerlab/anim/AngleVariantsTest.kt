@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which way an effect goes is set with its direction: no ready-made variant is only another one turned. */
@RunWith(RobolectricTestRunner::class)
class AngleVariantsTest {
    // (these have something else as well: more of them, both ways at once, an order of their own)
    private val looks = setOf("Bunting all around", "Cross scan", "Corners", "Tiles from the center", "Random order")

    @Test fun noneIsOnlyTurned() {
        val found = ArrayList<String>()
        fun look(all: List<FxVariant>) {
            for ((i, v) in all.withIndex()) for (w in all.take(i)) {
                if (v.type != w.type || v.colors != w.colors || v.text != w.text || v.name in looks) continue
                val a = Effect.create(v.type).copy(params = v.params); val b = Effect.create(w.type).copy(params = w.params)
                if ((v.params.keys + w.params.keys).any { k -> a.spec.param(k) == null && v.params[k] != w.params[k] }) continue
                val d = a.spec.params.filter { a.p(it.key) != b.p(it.key) }
                if (d.isNotEmpty() && d.all { it.isDirection || Directions.signs(it).isNotEmpty() }) found += "${v.type}: ${v.name} is ${w.name}"
            }
        }
        for (f in FxVariants.families) look(listOf(FxVariant("Default", f.head)) + f.variants)
        for (i in EffectSpecs.spec(EffectType.BACKGROUND).param("style")!!.options.indices) look(listOf(FxVariant("Default", EffectType.BACKGROUND, mapOf("style" to i.toFloat()))) + FxVariants.backgroundsOwn(i))
        assertEquals(emptyList<String>(), found)
    }
}
