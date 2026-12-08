package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * A short animated preview (a menu tile): its [size] frames side by side in one picture, each
 * drawn as a part of it ([get]). One bitmap instead of one per frame: the menus hold previews of
 * hundreds of effects, and every bitmap was memory of its own and, once shown, a texture of its
 * own on the GPU (thousands of them used up the mappings a process may have, and the app crashed).
 */
class FrameStrip(val image: ImageBitmap, val size: Int) {
    private val w = (image.width / size.coerceAtLeast(1)).coerceAtLeast(1)

    /** Frame [i] (wrapped around) as a painter of its part of the strip. */
    operator fun get(i: Int, quality: FilterQuality = FilterQuality.Low): Painter =
        BitmapPainter(image, IntOffset(i.mod(size) * w, 0), IntSize(w, image.height), quality)

    companion object {
        /** [frames] (all the same size) put side by side; they are recycled. */
        fun of(frames: List<Bitmap>): FrameStrip? {
            if (frames.isEmpty()) return null
            val w = frames[0].width
            val h = frames[0].height
            val strip = Bitmap.createBitmap(w * frames.size, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(strip)
            frames.forEachIndexed { k, b -> c.drawBitmap(b, (k * w).toFloat(), 0f, null); b.recycle() }
            return FrameStrip(strip.asImageBitmap(), frames.size)
        }
    }
}
