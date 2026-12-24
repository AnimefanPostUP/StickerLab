package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.JoinFull
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Tonality
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.art.ArtBlend
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtOp
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.ui.editor.MiniButton

/* The drawing's own hierarchy: the tiny one beside the panels, and the full one with its buttons. */

internal fun kindIcon(n: ArtNode): ImageVector = when (n.kind) {
    ArtKind.GROUP -> if (n.combine) Icons.Filled.JoinFull else if (n.folded) Icons.Filled.Folder else Icons.Filled.FolderOpen
    ArtKind.SHAPE -> Icons.Filled.Category
    ArtKind.PATH -> Icons.Filled.Polyline
    ArtKind.PIXELS -> Icons.Filled.Brush
}

/** Moving rows of a hierarchy: where each row is on screen, the one picked up and where it would land. */
private class RowDrag(private val studio: ArtStudio) {
    val bounds = mutableStateMapOf<String, Rect>()
    var moving by mutableStateOf<Pair<String, Float>?>(null)
        private set

    fun place(): Pair<String, ArtTree.Drop>? {
        val (id, y) = moving ?: return null
        val doc = studio.doc
        val inside = ArtTree.find(doc, id)?.let { ArtTree.all(listOf(it)).mapTo(HashSet()) { n -> n.id } } ?: return null
        val rows = ArtTree.rows(doc).map { it.node }.filter { it.id !in inside }.mapNotNull { n -> bounds[n.id]?.let { n to it } }
        if (rows.isEmpty()) return null
        val (to, b) = rows.firstOrNull { y >= it.second.top && y < it.second.bottom } ?: if (y < rows.first().second.top) rows.first() else rows.last()
        val f = (y - b.top) / b.height.coerceAtLeast(1f)
        // only groups can take something in
        val into = to.isGroup && f in 0.3f..0.7f
        return to.id to if (into) ArtTree.Drop.INTO else if (f < 0.5f) ArtTree.Drop.ABOVE else ArtTree.Drop.BELOW
    }

    fun drag(id: String, y: Float) { bounds[id]?.let { moving = id to it.top + y } }
    fun end() { val p = place(); val m = moving; moving = null; if (p != null && m != null) studio.drop(m.first, p.first, p.second) }
    fun cancel() { moving = null }
}

/** The row's place on screen, and the marks of what would be dropped there. */
@Composable
private fun Modifier.dropRow(d: RowDrag, id: String): Modifier {
    val zone = d.place()?.takeIf { it.first == id }?.second
    val mark = MaterialTheme.colorScheme.tertiary
    DisposableEffect(id) { onDispose { d.bounds.remove(id) } }
    return onGloballyPositioned { d.bounds[id] = it.boundsInRoot() }
        .then(if (zone == ArtTree.Drop.INTO) Modifier.border(1.5.dp, mark, RoundedCornerShape(4.dp)) else Modifier)
        .drawWithContent {
            drawContent()
            if (zone == ArtTree.Drop.ABOVE || zone == ArtTree.Drop.BELOW) {
                val y = if (zone == ArtTree.Drop.ABOVE) 1.dp.toPx() else size.height - 1.dp.toPx()
                drawLine(mark, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            }
        }
}

/** Hidden itself or in something hidden. */
private fun shown(doc: ArtDoc, id: String) = ArtTree.trail(doc, id).all { it.visible }

/**
 * The tiny hierarchy: tap = pick, tap the picked one again = show / hide, hold = fold, drag to the
 * right = move.
 */
@Composable
fun ArtMiniTree(ui: ArtUi, studio: ArtStudio, modifier: Modifier = Modifier) {
    val rows = remember(ui.doc) { ArtTree.rows(ui.doc) }
    val drag = remember(studio) { RowDrag(studio) }
    var add by remember { mutableStateOf(false) }
    Column(
        modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 2.dp)) {
            items(rows, key = { it.node.id }) { r ->
                val n = r.node
                val sel = n.id == ui.selected
                Row(
                    Modifier.fillMaxWidth().height(22.dp).dropRow(drag, n.id)
                        .pointerInput(n.id) {
                            var side = 0f
                            detectHorizontalDragGestures(onDragStart = { side = 0f }, onDragEnd = drag::end, onDragCancel = drag::cancel) { ch, dx ->
                                side += dx
                                if (drag.moving != null || side > 0f) { drag.drag(n.id, ch.position.y); ch.consume() }
                            }
                        }
                        .background(rowColor(drag.moving?.first == n.id, sel))
                        .combinedClickable(
                            onClick = { if (sel) studio.editNode(n.id) { it.copy(visible = !it.visible) } else studio.select(n.id) },
                            onLongClick = if (n.isGroup) ({ studio.editNode(n.id) { it.copy(folded = !it.folded) } }) else null,
                        )
                        .padding(start = (2 + r.level * 7).dp, end = 2.dp).alpha(if (shown(ui.doc, n.id)) 1f else 0.45f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (!n.isGroup) " " else if (n.folded) "▸" else "▾", fontSize = 9.sp, modifier = Modifier.width(8.dp))
                    Icon(kindIcon(n), null, Modifier.size(11.dp), tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        n.title, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, textDecoration = if (n.visible) null else TextDecoration.LineThrough,
                    )
                    if (n.activeFx.isNotEmpty()) Text("fx", fontSize = 8.sp, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f)) {
                SmallPill(Icons.Filled.Add, "Add a part") { add = true }
                AddMenu(add, { add = false }, studio)
            }
            Box(Modifier.weight(1f)) { SmallPill(Icons.Filled.ContentCopy, "Duplicate") { studio.duplicate() } }
        }
    }
}

@Composable
private fun rowColor(moving: Boolean, selected: Boolean) = when {
    moving -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
    selected -> MaterialTheme.colorScheme.primaryContainer
    else -> Color.Transparent
}

@Composable
private fun SmallPill(icon: ImageVector, label: String, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Icon(icon, label, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }

@Composable
private fun MenuRow(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(label, fontSize = 13.sp) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) }, onClick = onClick, enabled = enabled, modifier = Modifier.height(40.dp),
)

@Composable
private fun AddMenu(open: Boolean, onDismiss: () -> Unit, studio: ArtStudio, onPicture: (() -> Unit)? = null) = DropdownMenu(open, onDismiss) {
    MenuRow("Shape", Icons.Filled.Category) { onDismiss(); studio.addShape(studio.ui.value.shapeKind) }
    MenuRow("Pixel layer", Icons.Filled.Brush) { onDismiss(); studio.addPixels() }
    MenuRow("Group", Icons.Filled.CreateNewFolder) { onDismiss(); studio.addGroup() }
    if (onPicture != null) MenuRow("Picture…", Icons.Filled.AddPhotoAlternate) { onDismiss(); onPicture() }
}

/** The full hierarchy: buttons for the picked part over the rows; a row's handle moves it. */
@Composable
fun ArtLayersPanel(ui: ArtUi, studio: ArtStudio, onPicture: () -> Unit) {
    val rows = remember(ui.doc) { ArtTree.rows(ui.doc) }
    val drag = remember(studio) { RowDrag(studio) }
    val sel = ArtTree.find(ui.doc, ui.selected)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Box {
                var open by remember { mutableStateOf(false) }
                MiniButton(Icons.Filled.Add, "Add a part") { open = true }
                AddMenu(open, { open = false }, studio, onPicture)
            }
            MiniButton(Icons.Filled.ContentCopy, "Duplicate", sel != null) { studio.duplicate() }
            MiniButton(Icons.Filled.ArrowUpward, "Forward", sel != null) { studio.step(1) }
            MiniButton(Icons.Filled.ArrowDownward, "Backward", sel != null) { studio.step(-1) }
            MiniButton(Icons.Filled.CreateNewFolder, "Put into a group", sel != null) { studio.groupSelected() }
            MiniButton(Icons.Filled.FolderOff, "Dissolve the group", sel?.isGroup == true && !sel.combine) { studio.ungroup() }
            Box {
                var open by remember { mutableStateOf(false) }
                MiniButton(Icons.Filled.JoinFull, "Combine with the shape below", sel?.styled == true) { open = true }
                DropdownMenu(open, { open = false }) {
                    ArtOp.entries.forEach { o -> MenuRow(if (o == ArtOp.ADD) "Join with the shape below" else "${o.label} (with the shape below)", Icons.Filled.JoinFull) { open = false; studio.combineBelow(o) } }
                }
            }
            Box {
                var open by remember { mutableStateOf(false) }
                MiniButton(Icons.AutoMirrored.Filled.CallMerge, "Merge") { open = true }
                DropdownMenu(open, { open = false }) {
                    MenuRow("Merge with the part below", Icons.AutoMirrored.Filled.CallMerge, sel != null) { open = false; studio.mergeDown() }
                    MenuRow("Everything as a new layer", Icons.Filled.Layers) { open = false; studio.flatten(hide = false) }
                    MenuRow("Flatten (hides the parts)", Icons.Filled.Layers) { open = false; studio.flatten(hide = true) }
                }
            }
            MiniButton(Icons.Filled.Delete, "Delete", sel != null) { studio.remove() }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(rows, key = { it.node.id }) { r -> LayerRow(r, ui, studio, drag) }
        }
    }
}

@Composable
private fun LayerRow(r: ArtTree.Row, ui: ArtUi, studio: ArtStudio, drag: RowDrag) {
    val n = r.node
    val sel = n.id == ui.selected
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(start = (r.level * 14).dp).height(42.dp).dropRow(drag, n.id).clip(RoundedCornerShape(8.dp))
            .background(if (sel || drag.moving?.first == n.id) rowColor(drag.moving?.first == n.id, sel) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { studio.select(n.id) }.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniButton(if (n.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (n.visible) "Hide" else "Show") { studio.editNode(n.id) { it.copy(visible = !it.visible) } }
        if (n.isGroup) Text(if (n.folded) "▸" else "▾", fontSize = 16.sp, modifier = Modifier.clickable { studio.editNode(n.id) { it.copy(folded = !it.folded) } }.padding(horizontal = 5.dp))
        if (n.clip) Icon(Icons.Filled.SubdirectoryArrowRight, "Clipped to the part below", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
        Icon(kindIcon(n), n.kind.label, Modifier.size(18.dp), tint = if (sel) MaterialTheme.colorScheme.primary else dim)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).alpha(if (shown(ui.doc, n.id)) 1f else 0.45f)) {
            Text(n.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
            val note = listOfNotNull(
                n.blend.label.takeIf { n.blend != ArtBlend.NORMAL }, percent(n.opacity).takeIf { n.opacity < 1f },
                "depth %+.2f".format(n.depth).takeIf { n.depth != 0f }, n.op.label.takeIf { ArtTree.parent(ui.doc, n.id)?.combine == true },
            )
            if (note.isNotEmpty()) Text(note.joinToString(" · "), fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1, color = dim)
        }
        // what is on it; a tap on the mask paints on it
        if (n.mask != null) Box(Modifier.then(if (sel && ui.onMask) Modifier.border(1.5.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(6.dp)) else Modifier)) {
            MiniButton(Icons.Filled.Tonality, "Paint its mask", tint = if (n.mask!!.on) MaterialTheme.colorScheme.tertiary else dim) { val on = !(sel && ui.onMask); studio.select(n.id); studio.paintMask(on) }
        }
        if (n.fx.isNotEmpty()) Icon(Icons.Filled.AutoAwesome, "Has effects", Modifier.size(15.dp), tint = if (n.fxOn) MaterialTheme.colorScheme.primary else dim)
        if (n.locked) Icon(Icons.Filled.Lock, "Locked", Modifier.size(15.dp), tint = dim)
        Icon(
            Icons.Filled.DragHandle, "Drag to move", Modifier.size(34.dp).padding(7.dp).pointerInput(n.id) {
                // (the handle is as far down in its row as the row is taller)
                val top = (42.dp.toPx() - size.height) / 2f
                detectDragGestures(onDragEnd = drag::end, onDragCancel = drag::cancel) { ch, _ -> ch.consume(); drag.drag(n.id, top + ch.position.y) }
            },
            tint = dim,
        )
    }
}
