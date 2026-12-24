package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An Effect stack has sockets only for the settings on screen, and for the ones with a wire in. */
class StackSocketsTest {
    private val n = GNode("sockets-test", NodeLib.EFFECTS)

    @Test fun hiddenSettingsHaveNoSocket() {
        NodeStack.measured(n.id, 200f)
        NodeStack.placeRow(n.id, "d~fx~a", 50f)
        NodeStack.placeRow(n.id, "d~fx~b", 900f) // scrolled out below
        NodeStack.placeRow(n.id, NodeStack.barKey("fx"), 20f)
        assertEquals(50f, NodeStack.sockY(n, "d~fx~a", false)!!, 0f)
        assertNull(NodeStack.sockY(n, "d~fx~b", false))
        assertNull(NodeStack.sockY(n, "d~fx~c", false))
        // wired: kept, inside the list
        assertEquals(194f, NodeStack.sockY(n, "d~fx~b", true)!!, 0f)
        assertEquals(20f, NodeStack.sockY(n, "d~fx~c", true)!!, 0f)
    }
}
