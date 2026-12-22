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

    @Test fun effectStackTakesANumberConverted() {
        val stack = NodeLib.def(NodeLib.EFFECTS)!!
        assertEquals(NodeFit.FIT, nodeFit(stack, ST.IMAGE))
        assertEquals(NodeFit.CONNECTABLE, nodeFit(stack, ST.FLOAT))
        assertEquals(NodeFit.CONNECTABLE, nodeFitOut(stack, ST.FLOAT))
    }
}
