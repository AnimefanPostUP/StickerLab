package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.NodeCat
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodeSwatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tiles of the add menu with the drawings behind their names (SHEET_DIR: as pictures). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp-xhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NodeArtTest {
    private val cats = NodeCat.entries

    @Test fun everyNodeHasItsPlace() {
        val listed = NODE_MENU.flatMap { (c, s) -> s.flatMap { it.second }.map { it to c } }
        assertEquals(listed.size, listed.toMap().size)
        assertEquals(NodeLib.all.filter { it.id != NodeLib.OUTPUT }.associate { it.id to it.cat }, listed.toMap())
        assertTrue(cats.all { c -> nodeSections(c).none { it.first == "More" } })
    }

    /** All tabs one after the other, as on a phone. */
    private fun sheet(name: String, dark: Boolean, vararg shown: NodeCat) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val sections = shown.flatMap { nodeSections(it) }
        sections.flatMap { it.second }.filter { NodeSwatches.has(it) }.forEach { NodeSwatches.of(it) }
        a.setContent {
            MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                Surface {
                    Column(Modifier.width(400.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((head, nodes) in sections) {
                            Text((head ?: "").uppercase(), fontSize = 10.sp, lineHeight = 12.sp)
                            nodes.chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (d in row) Box(Modifier.width(92.dp)) { AddNodeBox(d, false) {} } } }
                        }
                    }
                }
            }
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val v = (a.findViewById<android.view.ViewGroup>(android.R.id.content)).getChildAt(0)
        val b = Bitmap.createBitmap(800, v.height.coerceAtLeast(100), Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        assertTrue((0 until b.height step 6).flatMap { y -> (0 until 800 step 6).map { b.getPixel(it, y) } }.toSet().size > 200)
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    @Test fun dark1() = sheet("nodes-dark-1.png", true, NodeCat.INPUT, NodeCat.TEXTURE, NodeCat.COLOR)
    @Test fun dark2() = sheet("nodes-dark-2.png", true, NodeCat.CONVERTER, NodeCat.VECTOR, NodeCat.FILTER, NodeCat.SPECIAL, NodeCat.OUTPUT, NodeCat.LAYOUT)
    @Test fun light1() = sheet("nodes-light-1.png", false, NodeCat.INPUT, NodeCat.TEXTURE, NodeCat.COLOR)
    @Test fun light2() = sheet("nodes-light-2.png", false, NodeCat.CONVERTER, NodeCat.VECTOR, NodeCat.FILTER, NodeCat.SPECIAL, NodeCat.OUTPUT, NodeCat.LAYOUT)
}
