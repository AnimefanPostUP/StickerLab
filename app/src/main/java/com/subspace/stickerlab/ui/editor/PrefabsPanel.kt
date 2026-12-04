package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.PrefabKind
import kotlinx.coroutines.delay

fun prefabIcon(k: PrefabKind): ImageVector = when (k) {
    PrefabKind.FX_BUNDLE -> Icons.Filled.AutoAwesome
    PrefabKind.SCENE -> Icons.Filled.Landscape
    PrefabKind.GROUP -> Icons.Filled.CenterFocusStrong
    PrefabKind.PARTICLES -> Icons.Filled.Grain
    PrefabKind.BACKDROP -> Icons.Filled.Wallpaper
}

/**
 * The prefab library, split by kind: FX Bundles, Scenes, Groups & Empties, Particles. Tap = use
 * (where it goes depends on the kind and the selection), hold your own = delete. Thumbnails are
 * animated with your selected sticker in the placeholders.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PrefabsPanel(
    prefabs: List<Prefab>,
    thumbs: Map<String, List<ImageBitmap>>,
    selectedName: String?,
    onNeedThumbs: (List<Prefab>) -> Unit,
    onApply: (Prefab) -> Unit,
    onDelete: (Prefab) -> Unit,
    onSave: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(PrefabKind.FX_BUNDLE) }
    val shown = prefabs.filter { it.kind == kind }
    LaunchedEffect(kind, prefabs) { onNeedThumbs(shown) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(90); tick++ } }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PrefabKind.entries.forEach { k ->
            val n = prefabs.count { it.kind == k }
            FilterChip(
                selected = kind == k, onClick = { kind = k },
                label = { Text("${k.label} ($n)", fontSize = 11.sp) },
                leadingIcon = { Icon(prefabIcon(k), null, Modifier.size(16.dp)) },
                modifier = Modifier.height(30.dp),
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            kind.hint + if (kind == PrefabKind.FX_BUNDLE && selectedName != null) " (now: $selectedName)" else "",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        FilledTonalButton(onClick = onSave, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save", fontSize = 12.sp)
        }
    }
    if (shown.isEmpty()) Hint("Nothing here yet. Save an element (with its content) or the whole scene as a prefab.")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
        shown.forEach { p ->
            val frames = thumbs[p.id]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(76.dp).clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = { onApply(p) }, onLongClick = { if (!p.builtIn) onDelete(p) })
                    .padding(2.dp),
            ) {
                Box(
                    Modifier.size(70.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (!p.builtIn) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!frames.isNullOrEmpty()) {
                        Image(frames[tick % frames.size], p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
                    } else {
                        Icon(prefabIcon(p.kind), null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                    }
                    if (p.placeholders > 0) {
                        Text(
                            "${p.placeholders}×▢", fontSize = 9.sp, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)).padding(horizontal = 3.dp),
                        )
                    }
                }
                Text(p.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
