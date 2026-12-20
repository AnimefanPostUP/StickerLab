package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where a card's numbers go: range sliders, horizontal rows for the few left over, the bank. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeSliderLayoutTest {
    @Test fun mapRangeHasRangeSlidersAndAHorizontalValue() {
        val lay = NodeLayout.of(GNode("m", "map_range")) { _, _ -> 0 }
        assertEquals(listOf("fmin" to "fmax", "tmin" to "tmax"), lay.pairs.map { it.first.key to it.second.key })
        assertEquals(listOf("value"), lay.hsliders.map { it.key })
        assertTrue(lay.sliders.isEmpty())
        // every input has its own socket, a row apart within a range slider
        val ys = listOf("value", "fmin", "fmax", "tmin", "tmax").map { lay.inPos(it)!!.y }
        assertEquals(ys.size, ys.distinct().size)
        assertEquals(NodeLayout.ROW, lay.inPos("fmax")!!.y - lay.inPos("fmin")!!.y, 0.01f)
    }

    @Test fun oneOrTwoLeftOverNumbersGoHorizontal() {
        fun numbers(k: Int) = (0 until k).map { Sock("n$it", "N$it", ST.FLOAT) }
        fun lay(k: Int) = NodeLayout(GNode("x", "x"), null, emptyList(), false, emptyList(), numbers(k))
        assertEquals(1 to 4, lay(5).let { it.hsliders.size to it.sliders.size })
        assertEquals(2 to 4, lay(6).let { it.hsliders.size to it.sliders.size })
        assertEquals(0 to 7, lay(7).let { it.hsliders.size to it.sliders.size })
        assertEquals(0 to 3, lay(3).let { it.hsliders.size to it.sliders.size })
        assertEquals(2 to 0, lay(2).let { it.hsliders.size to it.sliders.size })
    }
}
