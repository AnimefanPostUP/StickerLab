package com.subspace.stickerlab.anim

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The menus' previews after an update of the app: kept, or drawn again. */
class KeepPreviewsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun anUpdate() {
        val root = File(tmp.root, "previews")
        val first = StylePreviews.folderFor(root, "1-a", true)
        File(first, "p128").mkdirs(); File(first, "p128/fx_WAVE.png").writeText("x")
        val next = StylePreviews.folderFor(root, "1-b", true)
        assertEquals("x", File(next, "p128/fx_WAVE.png").readText())
        assertEquals(listOf("1-b"), root.list()!!.toList())
        // (the same version again: nothing changes)
        assertEquals("x", File(StylePreviews.folderFor(root, "1-b", true), "p128/fx_WAVE.png").readText())
        assertEquals(0, StylePreviews.folderFor(root, "1-c", false).list()!!.size)
        assertEquals(listOf("1-c"), root.list()!!.toList())
    }
}
