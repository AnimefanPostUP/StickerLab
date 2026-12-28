package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The add-effect menu's tiles: with or without names, with or without the number of variants. */
@RunWith(RobolectricTestRunner::class)
class FxTileLookTest : RealEditor() {
    private fun written(t: String) = nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == t } == true && !n.boundsInRoot.isEmpty }
    private fun counts() = nodes().filter { Regex("\\d+ variants?").matches(n(it)) && !it.boundsInRoot.isEmpty }
    private fun n(x: androidx.compose.ui.semantics.SemanticsNode) = x.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("").orEmpty()
    private fun hold(t: String) {
        var n = find(t) as androidx.compose.ui.semantics.SemanticsNode?
        while (n != null && n.config.getOrNull(SemanticsActions.OnLongClick) == null) n = n.parent
        n!!.config[SemanticsActions.OnLongClick].action!!(); idle()
    }

    /** Taps [t] in the open menu (a window of its own). */
    private fun inMenu(t: String) {
        val main = root
        val g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null)!!
        @Suppress("UNCHECKED_CAST")
        val views = g.javaClass.getDeclaredField("mViews").apply { isAccessible = true }.get(g) as List<android.view.View>
        try { root = views.last(); click(t) } finally { root = main }
    }

    @Test fun namesAndCountsAreSwitched() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.SHAPE))))
        prefs.update { it.copy(panelHeightDp = 560, pickerColumns = 5) }; idle(); click("Effects"); click("Add an effect")
        // a tile whose preview is there, with variants
        fun drawn() = FxCategories.byCat.values.flatten().distinct().filter { s -> nodes().any { n(it) == s.label && !it.boundsInRoot.isEmpty } }
        for (i in 1..150) { if (drawn().any { FxVariants.count(it.type, emptyList()) > 0 && (!prefs.settings.value.fxNames || written(it.label)) }) break; Thread.sleep(100); root.draw(android.graphics.Canvas(sheet)); idle(4) }
        val fx = drawn().first { FxVariants.count(it.type, emptyList()) > 0 && (!prefs.settings.value.fxNames || written(it.label)) }
        assertTrue("named at first", written(fx.label)); assertEquals("no counts at first", 0, counts().size)
        hold("Items per row"); inMenu("Number of variants"); inMenu("Effect names")
        for (i in 1..20) { root.draw(android.graphics.Canvas(sheet)); idle(2) }
        assertTrue("saved", prefs.settings.value.fxVariantCounts && !prefs.settings.value.fxNames)
        assertTrue("the name is gone", !written(fx.label))
        val pic = nodes().first { n(it) == fx.label && !it.boundsInRoot.isEmpty }.boundsInRoot
        assertEquals(FxVariants.count(fx.type, emptyList()), n(counts().first { pic.contains(it.boundsInRoot.center) }).substringBefore(' ').toInt())
    }
}
