package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.LensSpecs.DepthMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** The camera's None / Depth / Parallax keeps its strength; the field of view in degrees beside the 0..1 of older projects. */
class DepthModeTest {
    private fun cam(lens: Map<String, Float>) = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = lens)
    private fun doc(lens: Map<String, Float>) = AnimDoc(camera = cam(lens))

    @Test fun modes() {
        assertEquals(DepthMode.NONE, LensSpecs.mode(emptyMap())); assertEquals(DepthMode.DEPTH, LensSpecs.mode(mapOf("fov" to 0.3f)))
        assertEquals(DepthMode.PARALLAX, LensSpecs.mode(mapOf("fov" to 0.3f, "parallax" to 1f)))
        val off = LensSpecs.withMode(mapOf("fov" to 0.3f, "parallax" to 1f), DepthMode.NONE)
        assertEquals(DepthMode.NONE, LensSpecs.mode(off)); assertEquals(0f, cam(off).lensValue("fov")); assertEquals(true, LensSpecs.isDefault(off))
        val on = LensSpecs.withMode(off, DepthMode.DEPTH)
        assertEquals(0.3f, cam(on).lensValue("fov")); assertEquals(DepthMode.DEPTH, LensSpecs.mode(on))
        assertEquals(0.5f, cam(LensSpecs.withMode(emptyMap(), DepthMode.PARALLAX)).lensValue("fov"))
        // slid down to nothing it is still on
        assertEquals(DepthMode.DEPTH, LensSpecs.mode(on + ("fov" to 0f)))
    }

    @Test fun degrees() {
        val path = Props.lens(AnimDoc.CAMERA_ID, LensSpecs.FOV_DEGREES); val old = Props.lens(AnimDoc.CAMERA_ID, "fov")
        val d = Props.setNumber(doc(emptyMap()), path, 45f)
        assertEquals(0.5f, d.camera.lensValue("fov")); assertEquals(45f, Props.number(d, path)); assertEquals(0.5f, Props.number(d, old))
        assertEquals(LensSpecs.FOV_DEGREES, LensSpecs.strengthKey(d))
        // a curve of an older project keeps its numbers, and is the one that is shown
        assertEquals("fov", LensSpecs.strengthKey(d.copy(drivers = listOf(ValueDriver(path = old)))))
        assertEquals("fov", LensSpecs.strengthKey(doc(mapOf("fov" to 0.4f, "parallax" to 1f))))
    }
}
