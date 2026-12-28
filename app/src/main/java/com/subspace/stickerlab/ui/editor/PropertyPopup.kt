package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Favorites
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Props

/**
 * A PropertyPopup: the small floating variant of a property panel, over the bottom of what it is in. Its top bar moves it and has the button
 * that opens the panel itself ([onOpenPanel]) at the right; what is around the window stays usable.
 */
@Composable
internal fun PropertyPopup(
    title: String, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit, maxWidth: Dp = 380.dp,
    /** How much of the room's height it takes at most. */
    share: Float = 0.6f,
    content: @Composable ColumnScope.() -> Unit,
) {
    var at by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val room = constraints
        var size by remember { mutableStateOf(IntSize.Zero) }
        // from its place at the bottom: up as far as the top, sideways as far as the edges
        fun inside(o: Offset): Offset {
            val free = (room.maxWidth - size.width).coerceAtLeast(0).toFloat()
            val left = if (landscape) -free else -free / 2f
            return Offset(o.x.coerceIn(left, left + free), o.y.coerceIn(-(room.maxHeight - size.height).coerceAtLeast(0).toFloat(), 0f))
        }
        Surface(
            shape = CARD_SHAPE, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 12.dp,
            modifier = Modifier.align(if (landscape) Alignment.BottomEnd else Alignment.BottomCenter)
                .offset { inside(at).let { IntOffset(Math.round(it.x), Math.round(it.y)) } }
                .widthIn(max = maxWidth).heightIn(max = maxHeight * (if (landscape) 0.95f else share)).onSizeChanged { size = it },
        ) {
            Column(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                // Property Popup Top Bar
                Row(
                    Modifier.fillMaxWidth().pointerInput(room, landscape) { detectDragGestures { c, d -> c.consume(); at = inside(at + d) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.DragIndicator, "Drag to move the window", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    Text(title, Modifier.weight(1f).padding(horizontal = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    MiniButton(Icons.Filled.OpenInFull, "Open the whole property panel", onClick = onOpenPanel)
                    MiniButton(Icons.Filled.Close, "Close the window", onClick = onClose)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
            }
        }
    }
}

/**
 * An effect's property panel ([PropertyPanel]) squeezed into a small window: copy, paste, duplicate, link, pack, favorite and delete in one row,
 * its variant, and the clipboard. A tap on the … of the effect's bar opens it, holding the … the panel itself.
 */
@Composable
internal fun EffectPropertyPopup(
    elId: String, modId: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit,
) {
    val doc = ui.doc
    // (another element selected, or the effect gone: closed)
    val el = ui.selected?.takeIf { it.id == elId }
    val m = el?.mod(modId)
    if (el == null || m == null) { LaunchedEffect(Unit) { onClose() }; return }
    val path = Props.mod(elId, modId)
    val entries = slots[ClipKind.EFFECT].orEmpty()
    val latest = entries.firstOrNull()
    val into = Links.into(doc, path)
    val canLink = latest != null && latest.mods?.singleOrNull()?.type == m.type && latest.sourcePath.isNotEmpty() && latest.sourcePath != path &&
        Props.exists(doc, latest.sourcePath) && Links.compatible(latest.sourcePath, path)
    val favorite = Favorites.of(m)
    PropertyPopup(m.title, landscape, onOpenPanel, onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            @Composable
            fun act(a: NodeAction) = LabeledAction(a, Modifier.weight(1f), a.run)
            act(NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY) { vm.copy(path) })
            act(NodeAction("Paste", Icons.Filled.ContentPaste, ACT_COPY, enabled = latest != null) { latest?.let { vm.pasteEffectsUnder(it, elId, modId) } })
            act(NodeAction("Duplicate", Icons.Filled.LibraryAdd, ACT_COPY) { vm.duplicateMod(modId) })
            // (a link of all of the element's effects is undone in the panel)
            if (into != null) act(NodeAction("Unlink", Icons.Filled.LinkOff, ACT_LINK) { if (into.target == path) vm.removeLink(into.id) else onOpenPanel() })
            else act(NodeAction("Link", Icons.Filled.Link, ACT_LINK, enabled = canLink) { latest?.let { vm.linkFrom(it, path) } })
            if (el.kind != ElementKind.FX_BUNDLE && elId != AnimDoc.CAMERA_ID) act(NodeAction("Pack", Icons.Filled.Inventory2, GROUP_COLOR) { vm.packMods(elId, listOf(modId)); onClose() })
            if (favorite != null) {
                val on = favorite in LocalFavorites.current
                act(NodeAction("Favorite", if (on) Icons.Filled.Star else Icons.Filled.StarBorder, FavoriteGold) { vm.toggleFavorite(favorite) })
            }
            act(NodeAction("Delete", Icons.Filled.Delete, DANGER) { vm.deleteMod(modId); onClose() })
        }
        if (m.type != EffectType.NODE_FX) VariantRow(vm, m) { v -> vm.applyVariant(elId, modId, v) }
        if (into != null) Text(
            "Follows " + Props.label(doc, into.source), fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (entries.isNotEmpty()) ActionBox("Clipboard", ACT_COPY, Modifier.fillMaxWidth()) { entries.forEach { ClipboardRow(it, path, doc, vm) } }
    }
}

/**
 * A node's (or node group's) property panel squeezed into a small window: only copy, paste, rename and delete ([actions], as in the panel).
 * A tap on the card's … opens it, holding the … the panel itself.
 */
@Composable
internal fun NodePropertyPopup(title: String, actions: List<NodeAction>, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit) {
    if (actions.isEmpty()) { LaunchedEffect(Unit) { onClose() }; return }
    val copy = actions.firstOrNull { it.label == "Node" && it.paste != null }
    val shown = listOfNotNull(
        copy?.let { NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY, enabled = it.enabled, run = it.run) },
        copy?.let { NodeAction("Paste", Icons.Filled.ContentPaste, ACT_COPY, enabled = it.canPaste, run = it.paste!!) },
        actions.firstOrNull { it.inTitle }?.let { NodeAction(it.label, it.icon) { onClose(); it.run() } },
        actions.firstOrNull { it.label == "Delete" }?.let { NodeAction(it.label, it.icon, it.tint) { onClose(); it.run() } },
    )
    PropertyPopup(title, landscape, onOpenPanel, onClose, maxWidth = 250.dp, share = 0.95f) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { shown.forEach { a -> LabeledAction(a, Modifier.weight(1f), a.run) } }
    }
}
