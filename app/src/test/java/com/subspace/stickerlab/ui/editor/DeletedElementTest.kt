package com.subspace.stickerlab.ui.editor

import androidx.lifecycle.ViewModelStore
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.EditHistory
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** An element deleted before the project was closed: undo brings it back, and so does the list of deleted ones. */
@RunWith(RobolectricTestRunner::class)
class DeletedElementTest : RealEditor() {
    private fun open(id: String): Pair<EditorViewModel, ViewModelStore> {
        val vm = EditorViewModel(RuntimeEnvironment.getApplication())
        vm.load(id)
        val end = System.currentTimeMillis() + 20_000
        while (!vm.ui.value.loaded && System.currentTimeMillis() < end) idle(2)
        assertTrue(vm.ui.value.loaded)
        return vm to ViewModelStore().apply { put("vm", vm) }
    }

    @Test fun comesBackAfterClosing() {
        val app = RuntimeEnvironment.getApplication()
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        val id = LabStore.create(app, pic, AnimDoc.NEW.let { it.copy(elements = it.elements + Element(id = "x", name = "Mine", kind = ElementKind.SHAPE)) }, "P")
        val (a, sa) = open(id)
        val whole = a.ui.value.doc
        a.deleteElement("x"); sa.clear()
        assertNull(LabStore.open(LabStore.dir(app, id)).element("x"))

        val (b, sb) = open(id)
        assertTrue(b.ui.value.canUndo)
        b.undo(); assertEquals(whole, b.ui.value.doc)
        b.redo(); assertNull(b.ui.value.doc.element("x"))
        assertEquals("x", b.deleted.value.single().elements.single().id)
        b.putBack(b.deleted.value.single())
        assertNotNull(b.ui.value.doc.element("x"))
        sb.clear()
        assertNotNull(LabStore.open(LabStore.dir(app, id)).element("x"))
        assertEquals(0, EditHistory.deleted(LabStore.dir(app, id)).size)
    }
}
