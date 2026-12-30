package com.subspace.stickerlab.ui.home

import com.subspace.stickerlab.ui.common.holdHint
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// Folders of the home screen, as in StickerCreator: folder tiles, drag & drop targets, look and dialogs.

/** How a folder is drawn: [color] (null = theme default) and its picture. */
internal class FolderLook(val color: Color?, val icon: Bitmap?)

@Composable
internal fun SelectMark(selected: Boolean, modifier: Modifier = Modifier) {
    Icon(
        if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
        if (selected) "Selected" else "Not selected",
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        modifier = modifier.size(22.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
    )
}

/** Bar of drop targets shown at the top while projects are dragged. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DropBar(drag: DragState, targets: List<DropTarget>, count: Int, modifier: Modifier, label: (String) -> String = { it }) {
    Surface(
        modifier.fillMaxWidth().padding(8.dp).dropTarget(drag, DragState.BAR, null),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 10.dp,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                when {
                    drag.folder != null -> "Drop on a folder to put “${drag.folder}” into it"
                    count == 1 -> "Drop on a folder to move the project, or on another project to make a folder of both"
                    else -> "Drop on a folder to move $count projects, or on another project to make a folder of all"
                },
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { t ->
                    val hovered = drag.hover == t
                    val slot = when {
                        t.newFolder -> "bar:+new"
                        t.folder == null -> "bar:root"
                        else -> "bar:${t.folder}"
                    }
                    Surface(
                        Modifier.dropTarget(drag, slot, t),
                        shape = RoundedCornerShape(10.dp),
                        color = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (hovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when {
                                    t.newFolder -> Icons.Filled.CreateNewFolder
                                    t.folder == null -> Icons.Filled.Home
                                    else -> Icons.Filled.Folder
                                },
                                null, Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    t.newFolder -> "New folder"
                                    t.folder == null -> "Top level"
                                    else -> label(t.folder)
                                },
                                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The dragged project's (or folder's) picture under the finger (with the number of projects moved). */
@Composable
internal fun DragPreview(drag: DragState, rootOrigin: Offset) {
    val half = with(LocalDensity.current) { 36.dp.toPx() }
    Box(
        Modifier
            .offset { IntOffset((drag.pointer.x - rootOrigin.x - half).roundToInt(), (drag.pointer.y - rootOrigin.y - half * 2.2f).roundToInt()) }
            .size(72.dp),
    ) {
        Surface(shape = RoundedCornerShape(12.dp), shadowElevation = 12.dp, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxSize()) {
            val pic = drag.thumb
            if (drag.folder != null) FolderGlyph(FolderLook(null, pic), MaterialTheme.colorScheme.primary, Modifier.fillMaxSize().padding(4.dp))
            else pic?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp)) }
        }
        if (drag.ids.size > 1) {
            Text(
                "${drag.ids.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
internal fun FolderGlyph(look: FolderLook?, size: Dp, tint: Color) = FolderGlyph(look, tint, Modifier.size(size))

/**
 * The folder symbol in [tint], square, filling [modifier]'s size; the folder's picture covers
 * the whole folder, cut to its shape (see-through parts show the folder color), and fades into the
 * folder color towards the top. [count] is written on the folder's tab (null = nothing).
 */
@Composable
internal fun FolderGlyph(look: FolderLook?, tint: Color, modifier: Modifier, count: Int? = null) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        // Icons.Filled.Folder (24 units): the folder spans x 2..22, y 4..20; its body y 6..20
        val u = minOf(maxWidth, maxHeight) / 24f
        Icon(Icons.Filled.Folder, null, tint = tint, modifier = Modifier.fillMaxSize())
        look?.icon?.let {
            Image(
                it.asImageBitmap(), null, contentScale = ContentScale.Crop,
                modifier = Modifier.offset(x = u * FolderShape.LEFT, y = u * FolderShape.TOP)
                    .size(width = u * FolderShape.WIDTH, height = u * FolderShape.HEIGHT)
                    .clip(FolderShape)
                    // the tab stays in the folder color
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to tint, 0.14f to tint.copy(alpha = tint.alpha * 0.85f), 0.5f to tint.copy(alpha = 0f)))
                    },
            )
        }
        if (count != null) {
            // the tab: x 2..10, y 4..6; sized with the folder, not with the system's font size
            Box(Modifier.offset(x = u * 2f, y = u * 3.75f).size(width = u * 8f, height = u * 3.6f), contentAlignment = Alignment.Center) {
                val size = with(LocalDensity.current) { (u * 2.7f).toSp() }
                Text(
                    "$count", fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                    color = if (tint.luminance() > 0.35f) Color.Black.copy(alpha = 0.75f) else Color.White,
                )
            }
        }
    }
}

@Composable
internal fun FolderEntry(
    name: String,
    count: Int,
    columns: Int,
    look: FolderLook?,
    hovered: Boolean,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
    /** The first folder: shows that folders can be held. */
    holdMark: Boolean = true,
    /** Holding and dragging ([longPressDrag]). */
    gesture: Modifier = Modifier,
) {
    val glow = if (hovered) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier
    val c = look?.color
    // a set color tints the tile; otherwise the theme's folder color
    val container = when {
        hovered -> MaterialTheme.colorScheme.primaryContainer
        c != null -> c.copy(alpha = 0.28f).compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val onContainer = if (c != null && !hovered) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer
    val glyphTint = c ?: onContainer
    if (columns > 1) {
        // the folder symbol is the whole tile; its name sits in the strip below the folder body
        Box(
            Modifier.aspectRatio(1f).then(glow).clip(RoundedCornerShape(10.dp))
                .background(if (hovered) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                .clickable(onClick = onOpen).then(gesture).holdHint(holdMark, inset = 3.5.dp),
        ) {
            val folderColor = when {
                hovered -> MaterialTheme.colorScheme.primary
                c != null -> c
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            FolderGlyph(look, folderColor, Modifier.fillMaxSize(), count)
            Text(
                name, fontSize = if (columns >= 5) 9.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center, lineHeight = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(4f / 24f)
                    .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 4.dp),
            )
        }
    } else {
        Card(
            Modifier.fillMaxWidth()
                .then(if (hovered) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CardDefaults.shape) else Modifier)
                .clip(CardDefaults.shape).clickable(onClick = onOpen).then(gesture).holdHint(holdMark, inset = 4.dp),
            colors = CardDefaults.cardColors(containerColor = container, contentColor = onContainer),
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                FolderGlyph(look, 60.dp, glyphTint)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(if (count == 1) "1 project" else "$count projects", style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onMenu) { Icon(Icons.Filled.MoreVert, "More") }
            }
        }
    }
}

private val FOLDER_COLORS = listOf(
    Color(0xFFE57373), Color(0xFFFFB74D), Color(0xFFFFD54F), Color(0xFFAED581), Color(0xFF4DB6AC),
    Color(0xFF4FC3F7), Color(0xFF7986CB), Color(0xFFBA68C8), Color(0xFFF06292), Color(0xFFA1887F),
)

/** Folder look: a picture shown on the folder, and its color (null = default). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FolderStyleDialog(
    name: String,
    color: Color?,
    icon: Bitmap?,
    onDismiss: () -> Unit,
    onPickIcon: () -> Unit,
    onAdjustIcon: () -> Unit,
    onRemoveIcon: () -> Unit,
    onColor: (Color?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    FolderGlyph(FolderLook(color, icon), 150.dp, color ?: MaterialTheme.colorScheme.secondaryContainer)
                }
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onPickIcon) {
                        Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (icon == null) "Choose picture" else "Change")
                    }
                    if (icon != null) {
                        OutlinedButton(onClick = onAdjustIcon, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Adjust") }
                        TextButton(onClick = onRemoveIcon, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // default (theme color)
                    Swatch(null, color == null) { onColor(null) }
                    FOLDER_COLORS.forEach { c -> Swatch(c, color?.toArgb() == c.toArgb()) { onColor(c) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun Swatch(c: Color?, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(c ?: MaterialTheme.colorScheme.secondaryContainer)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (c == null) Icon(Icons.Filled.FormatColorReset, "Default color", Modifier.size(18.dp))
        else if (selected) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Color.Black.copy(alpha = 0.7f))
    }
}

/** One-line text input (rename, new folder). [validate] returns an error to show, or null. */
@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirm: String,
    onDismiss: () -> Unit,
    allowEmpty: Boolean = false,
    validate: (String) -> String? = { null },
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val error = validate(text.trim())
    val ok = error == null && (allowEmpty || text.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            com.subspace.stickerlab.ui.common.SelectAllField(
                text, { text = it }, open = true, label = { Text(label) }, onSubmit = { if (ok) onConfirm(text.trim()) },
                isError = error != null, supportingText = error?.let { { Text(it) } },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }, enabled = ok) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Choose a folder for a project (null = no folder), or ask for a new one. [depth]: how deep each folder is in others. */
@Composable
fun MoveToFolderDialog(
    folders: List<String>,
    current: String?,
    count: Int = 1,
    depth: (String) -> Int = { 0 },
    title: String = if (count == 1) "Move to folder" else "Move $count projects to",
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onMove: (String?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FolderRow(Icons.Filled.FolderOff, "No folder", current == null) { onMove(null) }
                folders.forEach { f -> FolderRow(Icons.Filled.Folder, f, current == f, depth(f)) { onMove(f) } }
                FolderRow(Icons.Filled.Add, "New folder…", false, onClick = onNewFolder)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FolderRow(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, selected: Boolean, depth: Int = 0, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 4.dp + 18.dp * depth.coerceAtMost(6), end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(name, modifier = Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else null)
        if (selected) Icon(Icons.Filled.Check, "Current", tint = MaterialTheme.colorScheme.primary)
    }
}

