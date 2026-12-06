package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Desktop version of AnimatedThumb.kt: a project's animated preview ([gif], decoded again when
 * [stamp] changes), playing while on screen; [still] until it is decoded, or when there is none.
 */
@Composable
fun AnimatedThumb(gif: File?, stamp: Long, still: Bitmap?, modifier: Modifier = Modifier) {
    val anim by produceState<Pair<AnimatedImageDrawable, List<ImageBitmap>>?>(null, gif, stamp) {
        value = gif?.let { f ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f)) as AnimatedImageDrawable
                    d to d.frames.map { it.asImageBitmap() }
                }.getOrNull()
            }
        }
    }
    val a = anim
    if (a == null) {
        still?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = modifier) }
        return
    }
    val (d, frames) = a
    // only animates while shown (tiles scrolled away are disposed)
    val clock = remember(d) { mutableLongStateOf(0L) }
    LaunchedEffect(d) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { clock.longValue = it - start }
    }
    val idx = remember(d) { IntArray(d.frames.size) }.let {
        var t = (clock.longValue % d.totalMs).toInt()
        var i = 0
        while (i < d.durations.size - 1) { t -= d.durations[i]; if (t < 0) break; i++ }
        i
    }
    Image(frames[idx], null, contentScale = ContentScale.Fit, modifier = modifier)
}
