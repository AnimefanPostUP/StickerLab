package com.subspace.stickerlab.bench

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.anim.Drawing
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The benchmark on real projects: every setting draws one, and it leaves the project and the switches as they were. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ProjectBenchTest {
    @Test fun everySettingDrawsAProject() {
        val ctx = RuntimeEnvironment.getApplication()
        val doc = AnimDoc(
            elements = listOf(Element(id = "a", image = LabStore.STICKER, mods = listOf(VisualMod.create(ModType.NODE_FX), VisualMod.create(ModType.MOTION_BLUR), VisualMod.create(ModType.GLOW)))),
            drivers = listOf(ValueDriver(path = Props.transform("a", "size"))), editorSize = 128,
        )
        val id = LabStore.create(ctx, Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.RED) }, doc, "Test")
        val dir = LabStore.dir(ctx, id)
        val files = dir.walk().filter { it.isFile }.associate { it.path to it.readBytes().toList() }
        val was = Drawing.now()
        val lines = ProjectBench(listOf(dir), maxFrames = 4, rounds = 1).cases().map { it.name to it.run() }
        lines.forEach { println("${it.first}: ${it.second.status} ${it.second.detail}") }
        assertEquals(lines.joinToString("\n") { "${it.first}: ${it.second.detail}" }, 0, lines.count { it.second.status == DebugSuite.Status.FAIL })
        assertTrue(lines[0].second.detail.startsWith("128 px, 1 elements, 3 effects"))
        assertEquals(was, Drawing.now())
        assertEquals(files, dir.walk().filter { it.isFile }.associate { it.path to it.readBytes().toList() })
    }
}
