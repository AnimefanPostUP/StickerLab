package com.subspace.stickerlab.ui.editor

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** While the app is not on the screen nothing is played or drawn ahead; back on it, playback goes on. */
@RunWith(RobolectricTestRunner::class)
class AwayTest : RealEditor() {
    @Test fun itRests() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val life = c.lifecycle as LifecycleRegistry
        /** How many frames were shown in a while. */
        fun played(): Int { val seen = HashSet<Int>(); repeat(40) { idle(1); seen += vm.index.value }; return seen.size }
        vm.setPlaying(true); idle(30)
        assertTrue("it plays", played() > 2)
        life.currentState = Lifecycle.State.CREATED; idle(10)
        assertTrue(vm.away.value)
        assertEquals("away it rests", 1, played())
        life.currentState = Lifecycle.State.RESUMED; idle(10)
        assertTrue("back it goes on", !vm.away.value && vm.playing.value && played() > 2)
    }
}
