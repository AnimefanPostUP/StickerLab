package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The node editor's split preview stays as it was left (shown, its layout) when the editor is opened again. */
@RunWith(RobolectricTestRunner::class)
class KeptLayoutTest : RealEditor() {
    @Test fun nodeSplit() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(VisualMod.create(ModType.NODE_FX))))))
        prefs.update { it.copy(panelHeightDp = 400) }; idle()
        click("Open the settings")
        click("Edit nodes"); click("Split preview: ")
        assertTrue(prefs.settings.value.nodeSplit)
        click("Split: "); assertTrue(prefs.settings.value.nodeStacked)
        closeNodes()
        assertTrue("the editor is closed", nodes().none { text(it).startsWith("Split preview") })
        assertTrue("closing the editor is not switching it off", prefs.settings.value.nodeSplit)
        click("Edit nodes"); find("Split preview on")
        click("Split preview on"); assertFalse(prefs.settings.value.nodeSplit)
        find("Split preview: ")
    }
    /** The editor's own ✕ (not the split preview's). */
    private fun closeNodes() {
        var n = nodes().first { text(it) == "Close" }
        while (n.config.getOrNull(SemanticsActions.OnClick) == null) n = n.parent!!
        n.config[SemanticsActions.OnClick].action!!(); idle()
    }
}
