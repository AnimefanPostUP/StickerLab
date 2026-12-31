package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.PrefabKind

fun prefabIcon(k: PrefabKind): ImageVector = when (k) {
    PrefabKind.FX_BUNDLE -> Icons.Filled.AutoAwesome
    PrefabKind.SCENE -> Icons.Filled.Landscape
    PrefabKind.GROUP -> Icons.Filled.CenterFocusStrong
    PrefabKind.PARTICLES -> Icons.Filled.Grain
    PrefabKind.BACKDROP -> Icons.Filled.Wallpaper
    PrefabKind.NODES -> Icons.Filled.AccountTree
}

/**
 * Library › Prefabs: a button per kind that opens its Selector HoverPanel ([PrefabAddPanel]), with how many are in it,
 * and Save for each.
 */
@Composable
fun PrefabMenu(
    prefabs: List<Prefab>,
    onOpen: (PrefabKind) -> Unit,
    onSave: () -> Unit,
    /** Save of the Node effects: the selected element's Node effect. */
    onSaveNodes: () -> Unit = onSave,
) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Add a prefab", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        com.subspace.stickerlab.ui.common.InfoButton(PrefabKind.entries.joinToString("\n\n") { "${it.label}: ${it.hint}" })
        Spacer(Modifier.weight(1f))
        FilledTonalButton(onClick = onSave, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save as prefab", fontSize = 12.sp)
        }
    }
    Spacer(Modifier.height(6.dp))
    ColumnGrid(PrefabKind.entries, 2, 8.dp) { k ->
        val all = prefabs.filter { it.kind == k }
        val own = all.count { !it.builtIn }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).clickable { onOpen(k) }.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(prefabIcon(k), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(k.label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${all.size}" + if (own > 0) " · $own yours" else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    TextButton(onClick = onSaveNodes) { Text("Save the selected element's Node effect as a prefab", fontSize = 12.sp) }
}
