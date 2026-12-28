package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.Bone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bone brush: relative (up / down by the strength) and set (toward a target). */
class BoneBrushTest {
    private val bone = Bone("b", "j1", "j2", stiffness = 0.5f, spring = 0.5f)
    private val tool = BoneTool("el", mode = BoneMode.BRUSH)

    @Test
    fun relativeGoesUpAndDownByTheStrength() {
        val weak = brushBone(bone, BrushChannel.STIFFNESS, tool.copy(strength = 0.25f), 1f, 0.5f)
        val strong = brushBone(bone, BrushChannel.STIFFNESS, tool.copy(strength = 1f), 1f, 0.5f)
        assertTrue(weak.stiffness > 0.5f && strong.stiffness > weak.stiffness)
        assertEquals(0.5f + BRUSH_STEP, strong.stiffness, 1e-5f)
        val less = brushBone(bone, BrushChannel.SPRING, tool.copy(more = false, strength = 1f), 1f, 0.5f)
        assertEquals(0.5f - BRUSH_STEP, less.spring, 1e-5f)
        assertEquals(0.5f, less.stiffness, 0f)
        // at the brush's rim: nothing
        assertEquals(0.5f, brushBone(bone, BrushChannel.STIFFNESS, tool, 0f, 0.5f).stiffness, 0f)
        // never past the ends
        var b = bone
        repeat(50) { b = brushBone(b, BrushChannel.STIFFNESS, tool.copy(strength = 1f), 1f, 0.5f) }
        assertEquals(1f, b.stiffness, 0f)
    }

    @Test
    fun setMovesTowardTheTargetAndStaysThere() {
        val t = tool.copy(op = BrushOp.SET, target = 0.9f, strength = 0.5f)
        var b = bone
        var last = b.stiffness
        repeat(40) {
            b = brushBone(b, BrushChannel.STIFFNESS, t, 1f, 0.5f)
            assertTrue(b.stiffness >= last && b.stiffness <= 0.9f + 1e-5f)
            last = b.stiffness
        }
        assertEquals(0.9f, b.stiffness, 1e-3f)
        // from above it comes down
        val down = brushBone(bone.copy(stiffness = 1f), BrushChannel.STIFFNESS, t, 1f, 0.5f)
        assertTrue(down.stiffness < 1f && down.stiffness > 0.9f)
        // a stronger brush gets closer in one stroke
        val strong = brushBone(bone, BrushChannel.STIFFNESS, t.copy(strength = 1f), 1f, 0.5f)
        val weak = brushBone(bone, BrushChannel.STIFFNESS, t.copy(strength = 0.2f), 1f, 0.5f)
        assertTrue(strong.stiffness > weak.stiffness)
    }

    @Test
    fun limitStartsFromTheEffectsLimit() {
        val b = brushBone(bone, BrushChannel.LIMIT, tool.copy(strength = 1f), 1f, 0.3f)
        assertEquals(0.3f + BRUSH_STEP, b.limit!!, 1e-5f)
        val low = brushBone(bone.copy(limit = 0.06f), BrushChannel.LIMIT, tool.copy(more = false, strength = 1f), 1f, 0.3f)
        assertEquals(0.05f, low.limit!!, 1e-6f)
    }

    @Test
    fun stretchIsPaintedLikeTheOthers() {
        val up = brushBone(bone, BrushChannel.STRETCH, tool.copy(strength = 1f), 1f, 0.5f)
        assertEquals(BRUSH_STEP, up.stretch, 1e-5f)
        assertEquals(0.5f, up.stiffness, 0f)
        val set = brushBone(bone, BrushChannel.STRETCH, tool.copy(op = BrushOp.SET, target = 1f, strength = 1f), 1f, 0.5f)
        assertTrue(set.stretch > 0f && set.stretch <= 1f)
        assertEquals(0f, brushBone(bone, BrushChannel.STRETCH, tool.copy(more = false), 1f, 0.5f).stretch, 0f)
    }

    @Test
    fun aLassoSetsABoneAtOnce() {
        val set = tool.copy(op = BrushOp.SET, target = 0.9f, strength = 1f)
        assertEquals(0.9f, lassoBone(bone, BrushChannel.STIFFNESS, set, 0.5f).stiffness, 1e-5f)
        assertEquals(0.7f, lassoBone(bone, BrushChannel.STIFFNESS, set.copy(strength = 0.5f), 0.5f).stiffness, 1e-5f)
        assertEquals(0.75f, lassoBone(bone, BrushChannel.STIFFNESS, tool.copy(strength = 0.5f), 0.5f).stiffness, 1e-5f)
        assertEquals(0f, lassoBone(bone, BrushChannel.STIFFNESS, tool.copy(strength = 1f, more = false), 0.5f).stiffness, 1e-5f)
    }
}
