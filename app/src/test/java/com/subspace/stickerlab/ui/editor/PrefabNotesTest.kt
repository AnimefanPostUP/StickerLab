package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The user's own prefabs: name, description, tags, favorites, found by them, deleted. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class PrefabNotesTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun notes() {
        open(); val vm = model(); val repo = vm.prefabRepo
        fun own() = repo.prefabs.value.filter { !it.builtIn }
        val orbit = repo.prefabs.value.first { it.name == "Orbit pair" }
        vm.copyPrefab(orbit); vm.copyPrefab(orbit)
        assertEquals(listOf("Orbit pair copy", "Orbit pair copy 2"), own().map { it.name })
        val p = own().first(); vm.toggleFavorite(Favorites.prefab(p))
        vm.describePrefab(p.id, "Moons", "Two that circle", Prefab.tagsOf("#space, Night,space"))
        val q = own().first(); assertEquals(listOf("Moons", "Two that circle", listOf("space", "Night")), listOf(q.name, q.description, q.tags))
        assertTrue(Favorites.prefab(q) in prefs.settings.value.favorites)
        // saved again under its name: it stays the same prefab with its notes
        assertEquals(q, repo.save(q.copy(id = "other", description = "", tags = emptyList())))
        assertEquals(listOf("Yours", "Ready-made", "#Night", "#space"), prefabPages(repo.prefabs.value.filter { it.kind == PrefabKind.GROUP }).map { it.first })
        vm.openPrefabMenu(PrefabKind.GROUP); idle(30); click("Search"); idle(10); shot("prefab-search.png")
        click("Close the search"); click("Name, description"); vm.tryPrefab(q); idle(10); click("Name, description"); idle(20)
        inMenu { find("Description"); shot("prefab-notes.png"); click("Delete"); find("Delete prefab"); click("Delete", 1) }; idle(20)
        assertTrue(own().none { it.id == q.id }); assertNull(vm.triedPrefab())
        own().forEach(vm::deletePrefab)
    }
}
