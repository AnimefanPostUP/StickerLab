package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every Math / Vector math operation has a symbol and is in exactly one group of the picker. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OpGlyphsTest {
    @Test fun everyOperationHasASymbolAndAGroup() {
        for (type in listOf("math", "vector_math")) {
            val ops = NodeLib.def(type)!!.props.first { it.key == "op" }.options
            val (sym, groups) = opGlyphs(type, "op")!!
            assertEquals(type, ops.size, sym.size)
            assertEquals(type, ops.indices.toList(), groups.flatMap { it.second.toList() }.sorted())
            // the usual ones at the bottom
            assertEquals(type, "Functions", groups.last().first)
        }
    }
}
