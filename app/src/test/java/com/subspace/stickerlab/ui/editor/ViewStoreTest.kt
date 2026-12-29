package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Where a project's preview was moved to is kept, for each project. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], application = android.app.Application::class)
class ViewStoreTest {
    @Test fun keptPerProject() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val v = PreviewView(2.5f, androidx.compose.ui.geometry.Offset(-40f, 12.5f))
        ViewStore(c).keep("a", v)
        assertEquals(v, ViewStore(c).of("a")); assertEquals(PreviewView(), ViewStore(c).of("b"))
        ViewStore(c).keep("a", PreviewView()); assertEquals(PreviewView(), ViewStore(c).of("a"))
    }
}
