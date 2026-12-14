package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Layers › Depth: the depths shown match the renderer's (place in the order + own depths). */
class SceneDepthTest {
    private fun cam(spread: Float) = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.5f, "spread" to spread))

    @Test
    fun spreadByOrderPlusOwnDepth() {
        val back = Element(id = "a", kind = ElementKind.SHAPE)
        val mid = Element(id = "b", kind = ElementKind.SHAPE, transform = Transform(depth = 0.3f))
        val front = Element(id = "c", kind = ElementKind.SHAPE)
        val doc = AnimDoc(elements = listOf(back, mid, front), camera = cam(1f))
        val d = SceneDepth.all(doc)
        // back = +spread (far), front = −spread (near)
        assertEquals(1f, d.getValue("a"), 1e-4f)
        assertEquals(0.3f, d.getValue("b"), 1e-4f)
        assertEquals(-1f, d.getValue("c"), 1e-4f)
    }

    @Test
    fun containersCarryDepthToContent() {
        val folder = Element(id = "g", kind = ElementKind.GROUP, transform = Transform(depth = 0.5f))
        val kid = Element(id = "k", kind = ElementKind.SHAPE, parentId = "g", transform = Transform(depth = 0.25f))
        val doc = AnimDoc(elements = listOf(folder, kid), camera = cam(0.5f))
        val d = SceneDepth.all(doc)
        assertEquals(0.5f, d.getValue("g"), 1e-4f)
        // the only drawn element: middle of the order (0) + own + its parent's
        assertEquals(0.75f, d.getValue("k"), 1e-4f)
        assertEquals(0.75f, SceneDepth.own(doc, kid), 1e-4f)
    }

    @Test
    fun layerDepthEnds() {
        assertEquals(0.5f, LensSpecs.layerDepth(0.5f, 0f), 1e-6f)
        assertEquals(-0.5f, LensSpecs.layerDepth(0.5f, 1f), 1e-6f)
        assertEquals(0f, LensSpecs.layerDepth(0.5f, 0.5f), 1e-6f)
    }
}
