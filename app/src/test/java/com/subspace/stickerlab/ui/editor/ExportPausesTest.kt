package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** While an export renders, the editor draws nothing; it goes on once the export is done or its cancelling is through. */
@RunWith(RobolectricTestRunner::class)
class ExportPausesTest : RealEditor() {
    @Test fun nothingIsDrawnMeanwhile() {
        open(AnimDoc(output = OutputSettings(frames = 60), elements = listOf(
            Element(id = "r", name = "Star", kind = ElementKind.SHAPE, motion = MotionSettings().added("spin"), mods = listOf(Effect.create(EffectType.GLOW))),
        )))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        vm.setPlaying(true); idle(10)
        val before = vm.index.value; repeat(40) { if (vm.index.value == before) idle(3) }; assertNotEquals("it plays", before, vm.index.value)

        vm.export(share = false); assertTrue(vm.ui.value.exporting)
        // (what was being drawn when it began may still come)
        idle(5); val at = vm.index.value; val frame = vm.frame.value
        var seen = 0
        while (vm.ui.value.exporting && seen < 12) { idle(3); if (vm.ui.value.exporting) { seen++; assertEquals("the preview stands still", at, vm.index.value); assertSame(frame, vm.frame.value) } }
        println("export looked at $seen times"); assertTrue("$seen", seen >= 3)

        // cancelled: still exporting until its last frame is through, then the preview plays on
        vm.cancelExport(); assertTrue(!vm.ui.value.exporting || vm.ui.value.exportStopping)
        repeat(200) { if (vm.ui.value.exporting) { Thread.sleep(20); idle(1) } }
        assertTrue(!vm.ui.value.exporting && !vm.ui.value.exportStopping && !com.subspace.stickerlab.anim.LayerCache.paused)
        repeat(60) { if (vm.index.value == at) idle(3) }; assertNotEquals("it plays on", at, vm.index.value)
    }
}
