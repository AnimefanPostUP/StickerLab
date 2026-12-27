package com.subspace.stickerlab.ui.editor

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Opening a broken project asks for a copy and leaves the project alone. */
@RunWith(RobolectricTestRunner::class)
class BrokenProjectTest : RealEditor() {
    @Test fun asksForACopy() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        val id = LabStore.create(a, pic, AnimDoc.NEW, "Mine")
        val f = File(LabStore.dir(a, id), LabStore.DOC)
        f.writeText("{\"version\":2,\"ele")
        var other: String? = null
        a.setContent { EditorScreen(id, {}, { other = it }) }
        idle(60); root = a.window.decorView
        inMenu { find("This project is broken"); click("Open a copy") }
        idle(60)
        assertNotNull(other)
        assertEquals("Mine (repaired)", LabStore.meta(LabStore.dir(a, other!!)).title)
        assertEquals("{\"version\":2,\"ele", f.readText())
    }
}
