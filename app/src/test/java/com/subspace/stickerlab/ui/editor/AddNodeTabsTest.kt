package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.ST
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The add-node menu of a dropped wire: a Recommended tab first, every category still works; without a wire there is none. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w420dp-h892dp-port-mdpi")
class AddNodeTabsTest : RealEditor() {
    @Test fun aWireAddsATab() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var from by mutableStateOf<ST?>(ST.FLOAT); var visible by mutableStateOf(false)
        val picked = ArrayList<String>()
        a.setContent { AddNodePanel(visible, from, false, { picked += it.id }, {}, Modifier, 800.dp) }
        idle(5); visible = true; idle(40); root = a.window.decorView
        fun shown(t: String) = nodes().any { text(it) == t }
        find("Recommended"); find("Color ramp")
        picture("add-wire")
        assertTrue(shown("MORE THAT FIT"))
        // a category shows itself, right at the top; what does not take the wire can still be picked
        click("Texture"); find("Noise texture"); assertTrue(shown("Hexagons"))
        picture("add-texture")
        assertTrue(!shown("MORE THAT FIT"))
        click("Input"); find("Time"); click("Time")
        assertEquals(listOf("time"), picked)
        click("Recommended"); find("MORE THAT FIT")
        // opened by the +: no such tab, the last category is still there
        visible = false; idle(40); from = null; visible = true; idle(40)
        find("Time"); assertTrue(!shown("Recommended"))
    }

    private fun picture(name: String) {
        val dir = System.getenv("SHEET_DIR") ?: return
        root.draw(android.graphics.Canvas(sheet))
        java.io.File(dir, "$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
