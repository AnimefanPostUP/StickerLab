package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Props

/** One row of the hierarchy: an element at its depth. */
private data class TreeRow(val el: Element, val depth: Int, val hasChildren: Boolean)

/** The hierarchy: siblings front first (as drawn, see [AnimDoc.drawOrder]); children under their parent. */
private fun tree(doc: AnimDoc): List<TreeRow> {
    val out = ArrayList<TreeRow>()
    val seen = HashSet<String>()
    fun add(parent: String?, depth: Int) {
        for (k in doc.siblings(parent).reversed()) {
            if (!seen.add(k.id)) continue
            val kids = doc.siblings(k.id)
            out += TreeRow(k, depth, kids.isNotEmpty())
            if (!k.collapsed && depth < 16) add(k.id, depth + 1)
        }
    }
    add(null, 0)
    return out
}

private fun kindIcon(k: ElementKind, open: Boolean = true) = when (k) {
    ElementKind.PARTICLES -> Icons.Filled.Grain
    ElementKind.GROUP -> Icons.Filled.CenterFocusStrong
    ElementKind.FOLDER -> if (open) Icons.Filled.FolderOpen else Icons.Filled.Folder
    ElementKind.FX_BUNDLE -> Icons.Filled.AutoAwesome
    ElementKind.STICKER -> Icons.Filled.Image
}

/**
 * Layers: every sticker, particle system and group of the scene as a tree (stickers stand
 * out with their picture). Tap = select (the other tabs edit it); eye = show / hide; arrows =
 * drawing order; ⋮ = duplicate, delete, attach to another element, copy / paste effects & motion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayersPanel(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    slots: Map<ClipKind, List<ClipEntry>>,
    onAddFromGallery: () -> Unit,
    onAddFromFiles: () -> Unit,
) {
    val doc = ui.doc
    var addSticker by remember { mutableStateOf(false) }
    var addParticles by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            FilledTonalButton(onClick = { addSticker = true }, modifier = Modifier.height(34.dp), enabled = !ui.importing) {
                Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Sticker", fontSize = 12.sp)
            }
            DropdownMenu(addSticker, { addSticker = false }) {
                DropdownMenuItem(text = { Text("Gallery") }, leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) }, onClick = { addSticker = false; onAddFromGallery() })
                DropdownMenuItem(text = { Text("Files (PNG / WebP)") }, leadingIcon = { Icon(Icons.Filled.FileOpen, null) }, onClick = { addSticker = false; onAddFromFiles() })
            }
        }
        Box {
            FilledTonalButton(onClick = { addParticles = true }, modifier = Modifier.height(34.dp)) {
                Icon(Icons.Filled.Grain, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Particles", fontSize = 12.sp)
            }
            DropdownMenu(addParticles, { addParticles = false }) {
                DropdownMenuItem(text = { Text("Empty system") }, onClick = { addParticles = false; vm.addParticles(null) })
                ParticleSpecs.PRESETS.forEach { (name, _) ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { addParticles = false; vm.addParticles(name) })
                }
            }
        }
        FilledTonalButton(onClick = vm::addFolder, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.CreateNewFolder, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Folder", fontSize = 12.sp)
        }
        FilledTonalButton(onClick = vm::addGroup, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.CenterFocusStrong, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Empty", fontSize = 12.sp)
        }
        FilledTonalButton(onClick = vm::addBundle, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("FX Bundle", fontSize = 12.sp)
        }
    }
    Spacer(Modifier.height(4.dp))
    val rows = tree(doc)
    rows.forEach { r -> LayerRow(r, ui, vm, imageThumbs, slots) }
    Hint(
        "Top = in front. Elements inside another one live in its coordinate system: they move, turn, " +
            "scale and fade with it (and are drawn in front of it, or behind). Folders only organize; " +
            "Empties are invisible placeholders that carry position and motion. FX Bundles carry effects " +
            "and motion for their parent, their content or the siblings below them. New elements go into the " +
            "selected folder / empty. ⋮ = attach, put into a new folder / empty, duplicate with content.",
    )
}

@Composable
private fun LayerRow(r: TreeRow, ui: EditorUi, vm: EditorViewModel, imageThumbs: Map<String, ImageBitmap>, slots: Map<ClipKind, List<ClipEntry>>) {
    val el = r.el
    val doc = ui.doc
    val selected = ui.selected?.id == el.id
    val sticker = el.kind == ElementKind.STICKER
    val container = !el.kind.draws
    var menu by remember { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        sticker -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (selected) 0.95f else 0.55f)
        selected -> MaterialTheme.colorScheme.secondaryContainer
        container -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    Row(
        Modifier.fillMaxWidth().padding(start = (r.depth * 16).dp, top = 2.dp, bottom = 2.dp).height(46.dp).clip(shape).background(bg)
            .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f), shape)
            .clickable { vm.select(el.id) }
            .padding(horizontal = 4.dp)
            .alpha(if (el.visible) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (r.depth > 0) Icon(Icons.Filled.SubdirectoryArrowRight, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (r.hasChildren) {
            Icon(
                if (el.collapsed) Icons.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown, "Fold",
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { vm.edit { it.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } },
            )
        }
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            val img = if (sticker) imageThumbs[el.image] else null
            if (img != null) Image(img, el.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Icon(
                kindIcon(el.kind, open = !el.collapsed), null,
                Modifier.size(20.dp).then(if (container) Modifier.clickable { vm.edit { it.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } } else Modifier),
                tint = if (container) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                el.name.ifBlank { el.kind.label }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (sticker) FontWeight.Bold else FontWeight.Normal,
                color = if (sticker) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
            val info = buildList {
                add(el.kind.label)
                if (container) add("${doc.siblings(el.id).size} inside")
                if (el.kind == ElementKind.FX_BUNDLE) add("→ " + el.bundle.target.label.lowercase())
                if (el.placeholder) add("placeholder")
                if (el.behindParent) add("behind parent")
                if (el.mods.isNotEmpty()) add("${el.mods.count { it.on }} fx")
                if (el.motion.anyOn) add("moves")
                if (doc.anchors.any { it.elementId == el.id }) add("${doc.anchors.count { it.elementId == el.id }} ⚓")
            }.joinToString(" · ")
            Text(info, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        MiniButton(if (el.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (el.visible) "Hide" else "Show") {
            vm.edit { it.updateElement(el.id) { e -> e.copy(visible = !e.visible) } }
        }
        MiniButton(Icons.Filled.ArrowUpward, "Forward") { vm.moveElement(el.id, up = true) }
        MiniButton(Icons.Filled.ArrowDownward, "Backward") { vm.moveElement(el.id, up = false) }
        Box {
            MiniButton(Icons.Filled.MoreVert, "More") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(if (r.hasChildren) "Duplicate with content" else "Duplicate") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menu = false; vm.duplicateElement(el.id) })
                DropdownMenuItem(text = { Text("Attach to / move into…") }, leadingIcon = { Icon(Icons.Filled.SubdirectoryArrowRight, null) }, onClick = { menu = false; attach = true })
                if (el.parentId != null) {
                    DropdownMenuItem(text = { Text("Detach (top level)") }, leadingIcon = { Icon(Icons.Filled.LinkOff, null) }, onClick = { menu = false; vm.setParent(el.id, null) })
                    DropdownMenuItem(
                        text = { Text(if (el.behindParent) "Draw in front of parent" else "Draw behind parent") },
                        onClick = { menu = false; vm.edit { it.updateElement(el.id) { e -> e.copy(behindParent = !e.behindParent) } } },
                    )
                }
                DropdownMenuItem(text = { Text("Put into new Folder") }, leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) }, onClick = { menu = false; vm.wrapInto(el.id, ElementKind.FOLDER) })
                DropdownMenuItem(text = { Text("Put into new Empty") }, leadingIcon = { Icon(Icons.Filled.CenterFocusStrong, null) }, onClick = { menu = false; vm.wrapInto(el.id, ElementKind.GROUP) })
                DropdownMenuItem(text = { Text("Put into new FX Bundle") }, leadingIcon = { Icon(Icons.Filled.AutoAwesome, null) }, onClick = { menu = false; vm.wrapInto(el.id, ElementKind.FX_BUNDLE) })
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Copy all effects") }, enabled = el.mods.isNotEmpty(), onClick = { menu = false; vm.copyAllEffects(el.id) })
                slots[ClipKind.EFFECT]?.firstOrNull()?.let { e ->
                    DropdownMenuItem(text = { Text("Paste effects: ${e.label}", maxLines = 1) }, leadingIcon = { Icon(Icons.Filled.ContentPaste, null) }, onClick = { menu = false; vm.pasteEffectsAsNew(e, el.id) })
                }
                DropdownMenuItem(text = { Text("Copy motion") }, onClick = { menu = false; vm.copy(Props.motionAll(el.id)) })
                slots[ClipKind.MOTION]?.firstOrNull { it.motion != null }?.let { e ->
                    DropdownMenuItem(text = { Text("Paste motion: ${e.label}", maxLines = 1) }, leadingIcon = { Icon(Icons.Filled.ContentPaste, null) }, onClick = { menu = false; vm.paste(e, Props.motionAll(el.id)) })
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(if (r.hasChildren) "Delete (keep content)" else "Delete") }, leadingIcon = { Icon(Icons.Filled.Delete, null) },
                    onClick = { menu = false; vm.deleteElement(el.id) },
                )
                if (r.hasChildren) {
                    DropdownMenuItem(text = { Text("Delete with content") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menu = false; vm.deleteElement(el.id, withContent = true) })
                }
            }
            DropdownMenu(attach, { attach = false }) {
                Text("Attach \"${el.name}\" to", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                doc.elements.filter { it.id != el.id && it.id != el.parentId && !doc.isInside(it.id, el.id) }
                    .sortedBy { if (it.kind.draws) 1 else 0 }.forEach { p ->
                    DropdownMenuItem(
                        text = { Text(p.name.ifBlank { p.kind.label } + "  (${p.kind.label})") },
                        leadingIcon = { Icon(kindIcon(p.kind), null) },
                        onClick = { attach = false; vm.setParent(el.id, p.id) },
                    )
                }
            }
        }
    }
}
