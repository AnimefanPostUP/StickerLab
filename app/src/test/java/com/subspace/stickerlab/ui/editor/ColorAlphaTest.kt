package com.subspace.stickerlab.ui.editor

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.ui.common.ColorPickerPanel
import com.subspace.stickerlab.ui.common.ColorRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** The color picker's and the color ramp's alpha. */
@RunWith(RobolectricTestRunner::class)
class ColorAlphaTest : RealEditor() {
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        prefs = AppPrefs.get(a); a.setContent { androidx.compose.material3.MaterialTheme { content() } }; idle(); root = a.window.decorView
    }
    /** A tap on the slider named [t], at its middle. */
    private fun middle(t: String) = find(t).boundsInRoot.let { drag(root.width / 2f, it.center.y, 0f, 0f) }

    @Test fun picker() {
        var got = 0
        fun open(from: Int, alpha: Boolean = true) { got = from; show { ColorPickerPanel(ColorRequest("Color", from, emptyList(), alpha = alpha) { c, _ -> got = c }, from, {}) } }
        open(0xFF3060C0.toInt()); middle("Alpha")
        assertTrue("%08X".format(got), got ushr 24 in 80..200)
        assertEquals(0x3060C0, got and 0xFFFFFF)
        val a = got ushr 24; middle("Bright")
        assertEquals("another brightness keeps the alpha", a, got ushr 24)
        assertTrue(got and 0xFFFFFF != 0x3060C0)
        val v = got; middle("Hue")
        assertTrue("another hue", got and 0xFFFFFF != v and 0xFFFFFF && got ushr 24 == a)
        // "none" shows as soon as a color is picked
        open(0); middle("Bright"); assertEquals(255, got ushr 24)
        open(0xFF3060C0.toInt(), alpha = false)
        assertTrue(nodes().none { text(it) == "Alpha" })
    }

    @Test fun ramp() {
        var st by mutableStateOf(listOf(Gradients.Stop(0f, 0xFFFF0000.toInt()), Gradients.Stop(1f, 0xFF0000FF.toInt())))
        show { Column { GradientStopsEditor("k", st, { l, _ -> st = l }, {}, { "" }, { "" }, { _, _, _ -> }) } }
        find("Alpha").boundsInRoot.let { drag(root.width * 0.7f, it.center.y, -root.width * 0.3f, 0f) }
        assertTrue("$st", st[0].color ushr 24 in 40..220 && st[0].color and 0xFFFFFF == 0xFF0000 && st[1].color == 0xFF0000FF.toInt())
    }
}
