package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.ColorRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The color picker of an effect only being tried shows the effect's other colors too ([triedColor]). */
class TriedColorTest {
    @Test fun theOtherColorsCanBeSwitchedTo() {
        val type = EffectType.entries.first { t -> EffectSpecs.spec(t).colors.count { !it.hidden } >= 2 }
        val keys = EffectSpecs.spec(type).colors.filter { !it.hidden }.map { it.key }
        var mod: Effect? = Effect(id = "m", type = type)
        var open: ColorRequest? = null
        val set = { k: String, c: Int -> mod = mod?.let { it.copy(colors = it.colors + (k to c)) } }
        val first = triedColor(mod!!, keys[0], { mod }, { open = it }, set)
        assertEquals(keys.size, first.siblings!!().size)
        assertEquals(listOf(0), first.siblings!!().mapIndexedNotNull { i, s -> i.takeIf { s.selected } })
        // changed meanwhile: the bubble has the color now, and the picker opens with it
        set(keys[1], 0xFF123456.toInt())
        first.siblings!!()[1].let { assertEquals(0xFF123456.toInt(), it.color); it.open() }
        assertEquals(0xFF123456.toInt(), open!!.original)
        assertTrue(open!!.siblings!!()[1].selected)
        open!!.apply(0xFF00FF00.toInt(), true)
        assertEquals(0xFF00FF00.toInt(), mod!!.c(keys[1]))
        mod = null
        assertTrue(first.siblings!!().isEmpty())
    }
}
