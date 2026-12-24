package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which nodes the add menu lights up for a wire ([nodeFit], [nodeFitOut]). */
class NodeFitTest {
    @Test fun conversions() {
        assertTrue(converts(ST.FLOAT, ST.IMAGE)); assertTrue(converts(ST.IMAGE, ST.FLOAT)); assertTrue(converts(ST.VECTOR, ST.COLOR)); assertTrue(converts(ST.MATRIX, ST.VECTOR))
        assertFalse(converts(ST.MATRIX, ST.IMAGE)); assertFalse(converts(ST.FLOAT, ST.MATRIX)); assertFalse(converts(ST.IMAGE, ST.MATRIX))
    }

    @Test fun effectStackTakesAnImageAndNumbers() {
        val stack = NodeLib.def(NodeLib.EFFECTS)!!
        assertEquals(NodeFit.FIT, nodeFit(stack, ST.IMAGE))
        // (its Zoom and Offset)
        assertEquals(NodeFit.FIT, nodeFit(stack, ST.FLOAT))
        assertEquals(NodeFit.CONNECTABLE, nodeFitOut(stack, ST.FLOAT))
    }

    @Test fun recommendedStartWithAJoint() {
        for (t in ST.entries) for (into in listOf(false, true)) {
            val r = recommendedNodes(t, into)
            assertEquals(NodeLib.REROUTE, r.first().id)
            assertTrue("$t $into", r.size > 1)
            assertEquals(r.size, r.distinctBy { it.id }.size)
        }
        // splitting / combining is offered here (it was a hold on the socket)
        assertTrue(recommendedNodes(ST.VECTOR, false).any { it.id == "separate_xyz" }); assertTrue(recommendedNodes(ST.VECTOR, true).any { it.id == "combine_xyz" })
        assertTrue(recommendedNodes(ST.COLOR, false).any { it.id == "separate_color" }); assertTrue(recommendedNodes(ST.COLOR, true).any { it.id == "combine_color" })
    }
}
