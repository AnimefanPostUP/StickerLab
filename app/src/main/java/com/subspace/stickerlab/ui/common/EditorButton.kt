package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A button that opens an editor of its own (BoneEditor, TextureEditor, NodeEditor): sharp corners and a double outline, so it is told
 * from the round buttons that only change something here.
 */
@Composable
fun EditorButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme.primary
    Row(
        modifier.height(36.dp).alpha(if (enabled) 1f else 0.4f).clickable(enabled, role = Role.Button, onClick = onClick)
            .border(1.dp, c).padding(3.dp).background(c.copy(alpha = 0.12f)).border(1.dp, c.copy(alpha = 0.7f)).fillMaxHeight().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = c)
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The same as a square with its [label] under the icon, for a bar of tools; filled while its editor is the one open. */
@Composable
fun EditorSquare(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme.primary
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else c
    Column(
        modifier.size(46.dp).clickable(role = Role.Button, onClick = onClick)
            .border(1.dp, c).padding(3.dp).background(if (selected) c else c.copy(alpha = 0.12f)).border(1.dp, c.copy(alpha = 0.7f)).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = ink)
        Text(label, fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1, color = ink)
    }
}
