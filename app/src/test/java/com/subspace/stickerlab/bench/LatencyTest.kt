package com.subspace.stickerlab.bench

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.anim.FramePerf
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.MotionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The latency benchmark: every line comes, projects and switches stay as they were. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LatencyTest {
    @Test fun everyLineComes() {
        val ctx = RuntimeEnvironment.getApplication()
        val bones = BoneSystem(listOf(Joint("a", 0f, 0.3f), Joint("b", 0f, 0f), Joint("c", 0f, -0.3f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        val bend = Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("physics" to 1f)) }
        val doc = AnimDoc(elements = listOf(Element(id = "a", image = LabStore.STICKER, boneSystem = bones, motion = MotionSettings().added("bounce"), mods = listOf(bend, Effect.create(EffectType.GLOW)))), editorSize = 128)
        val dir = LabStore.dir(ctx, LabStore.create(ctx, Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.RED) }, doc, "Test"))
        val files = dir.walk().filter { it.isFile }.associate { it.path to it.readBytes().toList() }
        val auto = FramePerf.auto
        val lines = DebugSuite().latency(ctx).associate { it.name to it.run() }
        lines.forEach { println("${it.key}: ${it.value.status} ${it.value.detail}") }
        assertTrue(lines.values.all { it.status == DebugSuite.Status.INFO })
        assertEquals(10, lines.size)
        assertTrue(lines.getValue("Test: small and full size").detail.let { "64 px:" in it && "128 px:" in it })
        val edits = lines.getValue("Test: after an edit").detail
        assertTrue(edits, "changing the bones' stiffness" in edits && "changing Glow" in edits)
        // only what the bones depend on works the grid out again
        assertTrue(edits, "grid" !in edits.substringAfter("changing Glow").substringBefore(" · ") && "grid worked out 2 of 2" in edits)
        assertEquals(FrameRenderer.MIN_GPU, FrameRenderer.minGpu); assertEquals(auto, FramePerf.auto)
        assertEquals(files, dir.walk().filter { it.isFile }.associate { it.path to it.readBytes().toList() })
    }
}
