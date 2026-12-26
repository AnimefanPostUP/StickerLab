package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The background styles of the Screen space tab lie over the picture and leave it to be seen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenBgTest {
    @Test fun stylesLieOverThePicture() {
        val names = ScreenStyles.names
        assertEquals(emptyList<String>(), names.filter { BgStyles.indexOf(it) < 0 }); assertEquals(names.size, names.toSet().size)
        val hidden = ArrayList<String>()
        val n = 128; val cols = 10; val rows = (names.size + cols - 1) / cols
        val out = Bitmap.createBitmap(cols * n, rows * (n + 14), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF666677.toInt())
        val p = Paint().apply { color = Color.WHITE; textSize = 11f }
        names.forEachIndexed { k, name ->
            val i = BgStyles.indexOf(name); val st = BgStyles.get(i)
            val m = ScreenStyles.mod(i + ScreenStyles.OVER)
            assertEquals(i + ScreenStyles.OVER, ScreenStyles.entry(m)); assertEquals(i, ScreenStyles.entry(ScreenStyles.mod(i)))
            // a variant leaves it over the picture and see-through
            for (v in FxVariants.of(m, emptyList())) assertEquals(i + ScreenStyles.OVER, ScreenStyles.entry(FxVariants.apply(m, v)))
            assertTrue(name, FxVariants.isAt(m, FxVariants.of(m, emptyList()).first()))
            val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m))))
            val x = (k % cols * n).toFloat(); val y = (k / cols * (n + 14)).toFloat()
            val with = FrameRenderer(n, allowGpu = false).render(StickerSource { null }, d, 3, 8)
            val without = FrameRenderer(n, allowGpu = false).render(StickerSource { null }, d.updateElement("a") { it.copy(mods = emptyList()) }, 3, 8)
            // the star (its middle part) is still to be seen
            fun far(a: Int, b: Int) = (0..2).maxOf { q -> kotlin.math.abs(((a ushr (8 * q)) and 255) - ((b ushr (8 * q)) and 255)) }
            val seen = (44 until 84).sumOf { py -> (44 until 84).count { px -> far(with.getPixel(px, py), without.getPixel(px, py)) < 190 } }
            if (seen < 1600 * 0.4f) hidden += "$name: $seen"
            c.drawBitmap(with, x, y, null); c.drawText("$name ${st.pal}", x + 2, y + n + 11, p)
        }
        File("build/render-check").mkdirs(); File("build/render-check/screen-bg.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals("cover the picture", emptyList<String>(), hidden)
    }
}
