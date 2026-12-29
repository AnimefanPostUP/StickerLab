package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AccountTree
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
    PrefabKind.NODES -> Icons.Filled.AccountTree
}

/**
 * The prefab library, split by kind: FX Bundles, Scenes, Groups & Empties, Particles. Tap = use
 * (where it goes depends on the kind and the selection), hold your own = delete. Thumbnails are
 * animated with your selected image in the placeholders.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PrefabMenu(
    prefabs: List<Prefab>,
    thumbs: Map<String, com.subspace.stickerlab.anim.FrameStrip>,
    selectedName: String?,
    onNeedThumbs: (List<Prefab>) -> Unit,
    onApply: (Prefab) -> Unit,
    onDelete: (Prefab) -> Unit,
    onSave: () -> Unit,
    /** Save on the Node effects tab: the selected element's Node effect. */
    onSaveNodes: () -> Unit = onSave,
    columns: Int = 4,
    onColumns: (Int) -> Unit = {},
) {
    var kind by rememberSaveable { mutableStateOf(PrefabKind.FX_BUNDLE) }
    val shown = prefabs.filter { it.kind == kind }
    LaunchedEffect(kind, prefabs) { onNeedThumbs(shown) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(90); tick++ } }

    // the kinds as plain buttons; the chosen one's name below; items per row on the right
    com.subspace.stickerlab.ui.common.MenuHead { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PrefabKind.entries.forEach { k ->
            val sel = kind == k
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .combinedClickable(onClick = { kind = k }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    prefabIcon(k), k.label, Modifier.size(20.dp),
                    tint = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ColumnsButton(columns, onChange = onColumns)
    } }
    // the kind's name, its explanation behind "?", and Save
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${kind.label} (${shown.size})", fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp), maxLines = 1,
        )
        com.subspace.stickerlab.ui.common.InfoButton(
            kind.hint + if (kind == PrefabKind.FX_BUNDLE && selectedName != null) " (now: $selectedName)" else "",
        )
        Spacer(Modifier.weight(1f))
        FilledTonalButton(onClick = { if (kind == PrefabKind.NODES) onSaveNodes() else onSave() }, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save", fontSize = 12.sp)
        }
    }
    if (shown.isEmpty()) Hint(if (kind == PrefabKind.NODES) "Nothing here yet. Save a Node effect from the node editor (its Save button)." else "Nothing here yet. Save an element (with its content) or the whole scene as a prefab.")
    Spacer(Modifier.height(6.dp))
    val firstOwn = shown.firstOrNull { !it.builtIn }
    ColumnGrid(shown, columns, 8.dp) { p ->
            val frames = thumbs[p.id]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = { onApply(p) }, onLongClick = { if (!p.builtIn) onDelete(p) })
                    .holdHint(p === firstOwn, inset = 3.5.dp)
                    .padding(2.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (!p.builtIn) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (frames != null) {
                        Image(frames.get(tick, FilterQuality.Medium), p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
