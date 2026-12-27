package com.subspace.stickerlab.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.StylePreviews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Settings row: the cached menu previews of backgrounds and text effects ([StylePreviews]):
 * their size on disk, a button that draws them all ahead, and one that clears them.
 */
@Composable
fun PreviewCacheSetting() {
    val ctx = LocalContext.current
    val progress by StylePreviews.progress.collectAsState()
    val bytes by StylePreviews.bytes.collectAsState()
    // -1 = unknown (something was written): count again
    LaunchedEffect(bytes) { if (bytes < 0) withContext(Dispatchers.IO) { StylePreviews.refreshSize(ctx) } }
    Column(Modifier.fillMaxWidth().padding(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Preview cache: " + if (bytes < 0) "…" else "%.1f MB".format(bytes / 1_048_576f),
                fontSize = 13.sp, modifier = Modifier.weight(1f),
            )
            val p = progress
            if (p == null) {
                FilledTonalButton(onClick = { StylePreviews.precalculate(ctx) }) { Text("Precalculate", fontSize = 12.sp) }
            } else {
                FilledTonalButton(onClick = { StylePreviews.cancel() }) { Text("Stop ${p.first}/${p.second}", fontSize = 12.sp) }
            }
            OutlinedButton(onClick = { StylePreviews.clear(ctx) }, enabled = bytes != 0L || p != null) { Text("Clear", fontSize = 12.sp) }
        }
        progress?.let { (done, total) ->
            LinearProgressIndicator(
                progress = { if (total > 0) done / total.toFloat() else 0f },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
        val prefs = com.subspace.stickerlab.data.AppPrefs.get(ctx)
        val settings by prefs.settings.collectAsState()
        com.subspace.stickerlab.ui.common.CompactToggle(
            "An app update does not draw them all again; only new ones are drawn. Some may show an older look: Clear draws them new.",
            settings.keepPreviews, title = "Keep after app updates",
        ) { on -> prefs.update { it.copy(keepPreviews = on) } }
        Text(
            "The add menus' previews: backgrounds and text effects, and every other effect and motion on the app logo " +
                "(shown at once, until the ones on your sticker are drawn). " +
                "Precalculate draws them all now; Clear frees the space (they are drawn again when needed).",
            fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
