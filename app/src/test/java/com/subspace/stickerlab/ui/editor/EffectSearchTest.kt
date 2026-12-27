package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Add effect › search: by meaning, and by description under the rest. */
@RunWith(RobolectricTestRunner::class)
class EffectSearchTest : RealEditor() {
    @Test fun findsWhatIsMeant() {
        open(); prefs.update { it.copy(panelHeightDp = 700) }
        click("Add an effect"); find("Search")
        if (nodes().none { it.config.getOrNull(SemanticsActions.SetText) != null }) click("Search")
        nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null }.config[SemanticsActions.SetText].action!!(AnnotatedString("movie old")); idle(30)
        root.draw(android.graphics.Canvas(sheet)); idle(5)
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "fxsearch.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        fun type(q: String) { nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null }.config[SemanticsActions.SetText].action!!(AnnotatedString(q)); idle(30); root.draw(android.graphics.Canvas(sheet)); idle(5) }
        val said = nodes().map { text(it) }
        assertTrue("$said", said.any { it.startsWith("Old film") })
            // typed into the bar at the bottom: the window stands over it
        val bar = find("Done").boundsInRoot; val field = nodes().filter { it.config.getOrNull(SemanticsActions.SetText) != null }
        println("bar $bar fields ${field.map { it.boundsInRoot }}")
        val grid = nodes().filter { text(it) == "Old film" }.map { it.boundsInRoot }
        assertTrue("$grid $bar", grid.isNotEmpty() && grid.all { it.bottom <= bar.top })
        // a letter most effects have: only the tiles near the screen are made
        val t = System.nanoTime(); type("e")
        val tiles = nodes().count { it.config.getOrNull(SemanticsActions.OnClick) != null }
        println("tiles made: $tiles in ${(System.nanoTime() - t) / 1_000_000} ms")
        assertTrue("$tiles", tiles in 12..200)
    }
}
