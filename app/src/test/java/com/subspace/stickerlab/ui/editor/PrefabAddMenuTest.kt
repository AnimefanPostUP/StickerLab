package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Library › Prefabs: a menu per kind; one is tried until it is kept, your own have a name, a description and tags. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class PrefabAddMenuTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun triedThenKept() {
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(Element(id = "a", name = "One", kind = ElementKind.SHAPE)))); val vm = model()
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }
        vm.select("a"); prefs.update { it.copy(panelHeightDp = 520) }; idle(10)
        click("Library"); idle(20); click("Prefabs"); idle(10); find("Groups & Empties"); idle(20); shot("prefabs.png")
        val before = vm.ui.value.doc
        click("Groups & Empties"); idle(30); click("Orbit pair"); idle(10)
        assertEquals("Orbit pair", vm.triedPrefab()?.name); assertTrue(vm.ui.value.doc.elements.any { it.name == "Orbit pair" })
        shot("prefab-tried.png")
        // another one takes its place
        click("Wobble twins"); idle(10)
        assertTrue(vm.ui.value.doc.elements.none { it.name == "Orbit pair" }); assertTrue(vm.ui.value.doc.elements.any { it.name == "Wobble twins" })
        vm.closePrefabMenu(keep = false); idle(10)
        assertEquals(before, vm.ui.value.doc); assertEquals("a", vm.ui.value.selectedId); assertNull(vm.triedPrefab())
        // a scene replaces everything until it is thrown away; kept, one undo goes back
        vm.openPrefabMenu(PrefabKind.SCENE); idle(10)
        val scene = vm.prefabRepo.prefabs.value.first { it.name == "Hype" }
        vm.tryPrefab(scene); vm.closePrefabMenu(keep = false); assertEquals(before, vm.ui.value.doc)
        vm.tryPrefab(scene); vm.closePrefabMenu(keep = true); assertTrue(vm.ui.value.doc != before)
        vm.undo(); idle(5); assertEquals(before.elements, vm.ui.value.doc.elements)
    }
}
