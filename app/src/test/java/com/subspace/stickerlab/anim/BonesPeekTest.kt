package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Bones with a motion that takes the element past the frame (Peek): the part still outside is
 * drawn too, so a bone swinging it into view brings the picture along (no hard cut at the edge).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BonesPeekTest {
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", 0f, 0.15f), Joint("b", 0f, 0f), Joint("c", 0f, -0.15f)),
        bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
    )

    private fun doc(bones: Boolean) = AnimDoc(
        version = com.subspace.stickerlab.data.Migration.VERSION,
        elements = listOf(
            Element(
                id = "p", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
                transform = Transform(x = 0.5f, y = 0.5f, size = 0.5f), boneSystem = boneSystem,
                motion = MotionSettings().added("peek"),
                mods = if (bones) listOf(Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("amount" to 1f)) }) else emptyList(),
            ),
        ),
    )

    @Test
    fun peekingBonesKeepThePictureOutsideTheFrame() {
        val r = FrameRenderer(128, allowGpu = false)
        val src = ImageSource { null }
        fun coverage(d: AnimDoc, i: Int): Long {
            val b = r.render(src, d, i, 30, false)
            var a = 0L
            for (y in 0 until b.height) for (x in 0 until b.width) a += b.getPixel(x, y) ushr 24
            return a / 255
        }
        // coming in and going out again: partly outside the frame
        for (i in listOf(2, 4, 26, 28)) {
            val plain = coverage(doc(bones = false), i)
            val bent = coverage(doc(bones = true), i)
            assertTrue("frame $i: $bent of $plain pixels shown with bones", bent >= plain * 0.9)
        }
    }
}
