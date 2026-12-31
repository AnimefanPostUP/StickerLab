package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.gif.DotPattern
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File

/** Soft transparency for GIFs: in the exported file, and its settings. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-hdpi", application = android.app.Application::class)
class GifSoftTest {
    private fun export(o: OutputSettings): Bitmap {
        val half = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(0x664080FF) }
        val f = File.createTempFile("soft", ".gif")
        runBlocking { GifExport.write(half, AnimDoc(output = o), f) {} }
        return BitmapFactory.decodeFile(f.path).also { f.delete() }
    }

    private fun solid(b: Bitmap): Float {
        val n = b.width / 4; var k = 0
        for (y in 0 until n) for (x in 0 until n) if (b.getPixel(b.width / 2 - n / 2 + x, b.height / 2 - n / 2 + y) ushr 24 == 255) k++
        return k / (n * n).toFloat()
    }

    @Test fun aPictureOf40PercentKeeps40PercentOfItsPixels() {
        val o = OutputSettings(size = 256, frames = 6)
        assertEquals("cut away without it", 0f, solid(export(o)), 0f)
        for (p in DotPattern.entries) assertEquals(p.label, 0.4f, solid(export(o.copy(gifSoft = true, gifDots = p))), 0.05f)
    }

    @Test fun settings() {
        val a = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        a.setContentView(ComposeView(a).apply { setContent {
            MaterialTheme(darkColorScheme()) { Surface { Column(Modifier.padding(8.dp)) {
                for (o in listOf(OutputSettings(), OutputSettings(gifSoft = true), OutputSettings(gifSoft = true, gifDots = DotPattern.DOTS, gifDotSize = 2))) GifSoftSettings(o, {}, {}, {})
            } } }
        } })
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val v = a.window.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(616, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 616, 1000)
        val b = Bitmap.createBitmap(616, 1000, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        assertTrue(b.getPixel(300, 200) != 0)
        System.getenv("SHEET_DIR")?.let { d -> File(d, "gif-soft.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
