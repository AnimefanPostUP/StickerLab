package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A project's animated preview ([gif], decoded again when [stamp] changes), playing while on
 * screen; [still] until it is decoded, or when there is none.
 */
@Composable
fun AnimatedThumb(gif: File?, stamp: Long, still: Bitmap?, modifier: Modifier = Modifier) {
    val drawable by produceState<Drawable?>(null, gif, stamp) {
        value = gif?.let { f ->
            withContext(Dispatchers.IO) { runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(f)) }.getOrNull() }
        }
    }
    val d = drawable
    if (d == null) {
        still?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = modifier) }
        return
    }
    // only animates while shown (tiles scrolled away are disposed)
    DisposableEffect(d) {
        (d as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; start() }
        onDispose { (d as? AnimatedImageDrawable)?.stop() }
    }
    AndroidView(
        factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        update = { iv -> if (iv.drawable !== d) iv.setImageDrawable(d) },
        modifier = modifier,
    )
}
