package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.ui.editor.RealEditor
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** Folders on the home screen: the number of projects is on the tab, with a picture on the folder as well as without. */
@RunWith(RobolectricTestRunner::class)
class FolderTabTest : RealEditor() {
    @Test fun numberOnTheTab() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val pic = Bitmap.createBitmap(200, 160, Bitmap.Config.ARGB_8888)
        for (y in 0 until 160) for (x in 0 until 200) pic.setPixel(x, y, if ((x / 20 + y / 20) % 2 == 0) 0xFF1565C0.toInt() else 0xFFFFF176.toInt())
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            Column {
                for ((n, w) in listOf(3 to 130, 4 to 98, 6 to 65)) Row {
                    listOf(null to pic, Color(0xFFE57373) to pic, Color(0xFF7986CB) to null, null to null).forEachIndexed { i, (c, p) ->
                        Box(Modifier.width(w.dp)) { FolderEntry("Folder", n * 100 + i, n, FolderLook(c, p), false, {}, {}, false) }
                    }
                }
            }
        }
        idle(40); root = a.window.decorView
        for (n in listOf(3, 4, 6)) for (i in 0..3) find("${n * 100 + i}")
        System.getenv("SHEET_DIR")?.let { dir ->
            root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "folders.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
