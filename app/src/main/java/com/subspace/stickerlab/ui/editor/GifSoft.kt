package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.gif.AlphaDots
import com.subspace.stickerlab.gif.DotPattern
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Output › Background: half transparency of a GIF as a pattern of solid and empty pixels. */
@Composable
internal fun GifSoftSettings(o: OutputSettings, onChange: (OutputSettings) -> Unit, onLive: (OutputSettings) -> Unit, commit: () -> Unit) {
    CompactToggle("Glows, shadows and fades become a fine pattern of dots", o.gifSoft, icon = Icons.Filled.Grain, title = "Soft transparency (GIF)") { onChange(o.copy(gifSoft = it)) }
    if (!o.gifSoft) return
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (p in DotPattern.entries) {
            val on = p == o.gifDots
            val picture = remember(p, o.gifDotSize) { glow(p, o.gifDotSize).asImageBitmap() }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onChange(o.copy(gifDots = p)) }.semantics { selected = on }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(picture, null, Modifier.fillMaxWidth().aspectRatio(2f), filterQuality = FilterQuality.None)
                Text(p.label, fontSize = 11.sp, maxLines = 1, color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    CompactSlider(
        "Dot size", o.gifDotSize.toFloat(), 1f..AlphaDots.MAX_SIZE.toFloat(), 1f, { onLive(o.copy(gifDotSize = it.roundToInt())) }, commit,
        valueText = { "%.0f px".format(it) }, whole = true,
    )
    Hint("Seen in the exported GIF, not in the preview. Finer looks softer; bigger dots survive when a chat shrinks the GIF. The file gets larger. WebP has real half transparency.")
}

/** A soft glow as [pattern] draws it. */
private fun glow(pattern: DotPattern, size: Int): Bitmap {
    val w = 80; val h = 40
    val px = IntArray(w * h) { i ->
        val d = hypot((i % w - w / 2 + 0.5f) / (w / 2), (i / w - h / 2 + 0.5f) / (h / 2))
        ((1.15f - d).coerceIn(0f, 1f) * 255).toInt() shl 24 or 0x7FD4FF
    }
    AlphaDots.apply(px, w, AlphaDots.tile(pattern, size))
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}
