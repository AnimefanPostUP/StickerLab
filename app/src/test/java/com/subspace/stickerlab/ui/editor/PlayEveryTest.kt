package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Playback of every 4th frame: only those are shown and drawn ahead; the project's frames stay. */
@RunWith(RobolectricTestRunner::class)
class PlayEveryTest : RealEditor() {
    @Test fun everyFourthFrame() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.SHAPE))))
        prefs.update { it.copy(playEvery = 4, previewFrameDivisor = 1) }; idle(10)
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val n = vm.ui.value.doc.output.frames
        vm.edit { d -> d.updateElement("s") { it.copy(name = "x", transform = it.transform.copy(size = 0.4f)) } }; idle(10)
        vm.setPlaying(true)
        val seen = HashSet<Int>(); repeat(200) { idle(1); seen += vm.index.value }
        assertTrue("$seen", seen.size > 3 && seen.all { it % 4 == 0 })
        assertTrue(vm.ui.value.doc.output.frames == n)
    }
}
