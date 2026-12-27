package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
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

/** The editor's list of saves: keep one, go back to it, and put a deleted element back. */
@RunWith(RobolectricTestRunner::class)
class SavesDialogTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun saves() { click("Settings"); click("Saves & deleted elements"); idle(40) }

    @Test fun backAndForth() {
        open(AnimDoc.NEW.let { it.copy(elements = it.elements + Element(id = "x", name = "Star", kind = ElementKind.SHAPE)) })
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        saves()
        inMenu { click("Keep how it is now"); idle(40); find("just now · kept by you"); click("Close") }
        vm.deleteElement("x"); idle(20)
        saves()
        inMenu { find("Deleted elements"); idle(60); shot("saves.png"); click("Put back"); idle(20); click("Close") }
        assertNotNull(vm.ui.value.doc.element("x"))
        vm.deleteElement("x"); idle(20)
        saves()
        val n = LabStore.versions(vm.projectDir!!).indexOfFirst(LabStore::isOwn)
        assertTrue(n >= 0)
        inMenu { click("Go back", n); idle(60) }
        assertNotNull(vm.ui.value.doc.element("x"))
        vm.undo(); assertNull(vm.ui.value.doc.element("x"))
        assertEquals(0, com.subspace.stickerlab.ui.home.SETTINGS_TABS.indexOf("Visual"))
        prefs.update { it.copy(panelHeightDp = 700) }; click("Settings"); click("Backup"); idle(10); shot("saves-settings.png")
        for (g in listOf("Project saves", "Trash")) if (nodes().none { text(it).startsWith(if (g == "Trash") "The trash is empty" else "Saves per project") }) click(g)
        idle(20); find("Saves per project"); find("The trash is empty"); shot("saves-settings.png")
    }
}
