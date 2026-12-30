package com.subspace.stickerlab.ui.editor

import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Rectangle
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.subspace.stickerlab.ui.common.grabbed
import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ControlPointDuplicate
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Props

/** One row of the hierarchy: an element at its depth; or ([bone] set) a bone of [el]'s bone system. */
internal data class TreeRow(val el: Element, val depth: Int, val hasChildren: Boolean, val bone: com.subspace.stickerlab.data.Bone? = null) {
    /** Unique per row (a bone row's element is its owner). */
    val key: String get() = if (bone != null) "bone:${el.id}/${bone.id}" else el.id
}

/**
 * The bones of [el]'s bone system listed in the hierarchy: those switched on there (Bones tab › Bone list)
 * and every bone with elements hanging on it.
 */
internal fun hierarchyBones(doc: AnimDoc, el: Element): List<com.subspace.stickerlab.data.Bone> =
    el.boneSystem.bones.filter { b -> b.inHierarchy || doc.elements.any { it.parentId == el.id && it.parentBone == b.id } }

/**
 * The hierarchy front first (as drawn, see [AnimDoc.drawOrder]); children under their parent.
 * With [bones]: a rigged element's listed bones ([hierarchyBones]) under it, the elements hanging on a bone
 * under that bone (without: those elements under their parent, as any child).
 */
internal fun tree(doc: AnimDoc, bones: Boolean = true): List<TreeRow> {
    val out = ArrayList<TreeRow>()
    val seen = HashSet<String>()
    fun add(parent: String?, depth: Int, onBone: String? = null, only: Boolean = false) {
        for (k in doc.layerOrder(parent).reversed()) {
            // under a bone: only the elements on it; under the element: the others
            if (only && k.parentBone != onBone) continue
            if (seen.contains(k.id)) continue
            val p = doc.element(parent)
            if (!only && bones && p != null && k.parentBone != null && p.boneSystem.bone(k.parentBone) != null) continue
            seen += k.id
            val kids = doc.siblings(k.id)
            val boneSystemBones = if (bones) hierarchyBones(doc, k) else emptyList()
            out += TreeRow(k, depth, kids.isNotEmpty() || boneSystemBones.isNotEmpty())
            if (k.collapsed || depth >= 16) continue
            boneSystemBones.forEach { b ->
                out += TreeRow(k, depth + 1, false, b)
                add(k.id, depth + 2, b.id, only = true)
            }
            add(k.id, depth + 1)
        }
    }
    add(null, 0)
    return out
}

internal fun kindIcon(k: ElementKind, open: Boolean = true) = when (k) {
    ElementKind.PARTICLES -> Icons.Filled.Grain
    ElementKind.GROUP -> Icons.Filled.CenterFocusStrong
    ElementKind.FOLDER -> if (open) Icons.Filled.FolderOpen else Icons.Filled.Folder
    ElementKind.FX_BUNDLE -> Icons.Filled.AutoAwesome
    ElementKind.BACKGROUND -> Icons.Filled.Wallpaper
    ElementKind.IMAGE -> Icons.Filled.Image
    ElementKind.CAMERA -> Icons.Filled.Videocam
    ElementKind.TEXT -> Icons.Filled.TextFields
    ElementKind.SHAPE -> Icons.Filled.Category
    ElementKind.TEXTURE -> Icons.Filled.Brush
    ElementKind.FAKE_MOTION -> Icons.Filled.Vibration
    ElementKind.FAKE_TIME -> Icons.Filled.HourglassEmpty
    ElementKind.FORCE_FIELD -> Icons.Filled.Cyclone
    ElementKind.COLLIDER -> Icons.Filled.SportsBaseball
}

/** The icon of a force field of [kind] ([com.subspace.stickerlab.data.ForceFields.KINDS]). */
internal fun fieldIcon(kind: Int) = when (kind) {
    com.subspace.stickerlab.data.ForceFields.ATTRACT -> Icons.Filled.CloseFullscreen
    com.subspace.stickerlab.data.ForceFields.PUSH -> Icons.Filled.OpenInFull
    com.subspace.stickerlab.data.ForceFields.WIND -> Icons.Filled.Air
    com.subspace.stickerlab.data.ForceFields.TURBULENCE -> Icons.Filled.Waves
    else -> Icons.Filled.Cyclone
}

/** A row being dragged: the finger in root coordinates where it started and where it is now. */
private data class RowDrag(val id: String, val startY: Float, val y: Float)

/** Where a drag would land: the row under the finger and the part of it. */
private data class DropTarget(val id: String, val zone: DropZone)

/**
 * Layers: every image, particle system and group of the scene as a tree (images stand
 * out with their picture). Tap = select (the other tabs edit it); drag the handle (or long-press
 * the row and drag) = move
 * (onto the upper / lower edge of a row = next to it, onto its middle = into it); eye = show /
 * hide; arrows = one step in the drawing order; ⋮ = rename, duplicate, delete, copy / paste.
 */
@Composable
fun HierarchyMenu(
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    slots: Map<ClipKind, List<ClipEntry>>,
    onAddFromGallery: () -> Unit,
    onAddFromFiles: () -> Unit,
    /** Left of New: the mini hierarchy's switch. */
    headerStart: @Composable RowScope.() -> Unit = {},
) {
    val doc = ui.doc
    var addMenu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
    headerStart()
    Box {
        AddPill(Icons.Filled.Add, "New element", !ui.importing, Modifier.size(width = 42.dp, height = 34.dp)) { addMenu = true }
        AddElementMenu(addMenu, { addMenu = false }, vm, onAddFromGallery, onAddFromFiles)
    }
    DuplicatePill(ui, vm, Modifier.size(width = 42.dp, height = 34.dp))
    PickPill(ui, vm, Modifier.size(width = 42.dp, height = 34.dp))
    CameraRow(ui, vm, Modifier.weight(1f))
    }
    ui.picked?.let { PickedBar(ui, vm, it) }
    Spacer(Modifier.height(4.dp))
    val rows = tree(doc)
    // row bounds (top, bottom) in root coordinates, to find the row under the finger
    val bounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    var drag by remember { mutableStateOf<RowDrag?>(null) }
    fun targetOf(d: RowDrag): DropTarget? {
        val cand = rows.filter { !doc.isInside(it.el.id, d.id) }.mapNotNull { r -> bounds[r.key]?.let { r to it } }
        if (cand.isEmpty()) return null
        val hit = cand.firstOrNull { (_, b) -> d.y >= b.first && d.y < b.second }
        val (r, b) = hit ?: if (d.y < cand.first().second.first) cand.first() else cand.last()
        val f = (d.y - b.first) / (b.second - b.first)
        val zone = when {
            // a bone only takes elements in
            r.bone != null -> DropZone.INTO
            f < 0.3f -> DropZone.ABOVE
            f > 0.7f -> DropZone.BELOW
            else -> DropZone.INTO
        }
        return DropTarget(r.key, zone)
    }
    val target = drag?.let { targetOf(it) }
    val prefs by vm.appPrefs.settings.collectAsState()
    val previews by vm.layerPreviews.collectAsState()
    // anchors under the element they are on (Anchors menu: shown in the hierarchy)
    val anchorsOn = if (prefs.anchorsInHierarchy) doc.anchors.groupBy { it.elementId?.takeIf { id -> doc.element(id) != null } } else emptyMap()
    rows.forEach { r ->
        if (r.bone != null) {
            BoneRow(r, ui, vm, drop = target?.takeIf { it.id == r.key }?.zone) { top, bottom -> bounds[r.key] = top to bottom }
            return@forEach
        }
        val d = drag?.takeIf { it.id == r.el.id }
        LayerRow(
            r, ui, vm, imageThumbs, slots,
            preview = previews[r.el.id],
            holdMark = r === rows.firstOrNull { it.bone == null },
            dragging = d != null,
            dragOffset = d?.let { it.y - it.startY } ?: 0f,
            drop = target?.takeIf { it.id == r.el.id }?.zone,
            onBounds = { top, bottom -> bounds[r.el.id] = top to bottom },
            onDragStart = { y -> drag = RowDrag(r.el.id, y, y) },
            onDrag = { dy -> drag = drag?.let { it.copy(y = it.y + dy) } },
            onDragEnd = { cancel ->
                val cur = drag
                drag = null
                if (!cancel && cur != null) targetOf(cur)?.let { t ->
                    val row = rows.firstOrNull { it.key == t.id }
                    val bone = row?.bone
                    if (row != null && bone != null) vm.attachToBone(cur.id, row.el.id, bone.id) else vm.dropOn(cur.id, t.id, t.zone)
                }
            },
            arrows = prefs.layerArrows, renameButton = prefs.layerRename,
        )
        if (!r.el.collapsed) anchorsOn[r.el.id]?.forEach { a -> AnchorRow(a, r.depth + 1, ui, vm) }
    }
    // anchors in the frame (on no element)
    anchorsOn[null]?.forEach { a -> AnchorRow(a, 0, ui, vm) }
}

/** An anchor in the hierarchy, under the element it is on: tap = select it (and show the anchors); ⌖ = place it. */
@Composable
private fun AnchorRow(a: com.subspace.stickerlab.data.Anchor, depth: Int, ui: EditorUi, vm: EditorViewModel) {
    val selected = ui.selectedAnchorId == a.id
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier.fillMaxWidth().padding(start = (depth * 16).dp, top = 1.dp, bottom = 1.dp).height(28.dp).clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
            .clickable { vm.selectAnchor(if (selected) null else a.id); if (!selected) vm.setShowAnchors(true) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Anchor, null, Modifier.size(14.dp), tint = Color(a.colorArgb))
        Spacer(Modifier.width(6.dp))
        Text(a.name.ifBlank { "Anchor" }, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(if (a.elementId == null) "in frame" else "anchor", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MiniButton(Icons.Filled.MyLocation, "Place ${a.name}") {
            vm.selectAnchor(a.id)
            vm.startPlacing(Placing(Placing.Kind.ANCHOR, a.id, a.name))
        }
    }
}

/**
 * A bone in the hierarchy: its color and name; elements dropped onto it hang on it. Tap = select it;
 * the eye takes it out of the hierarchy again (not while elements hang on it).
 */
@Composable
private fun BoneRow(r: TreeRow, ui: EditorUi, vm: EditorViewModel, drop: DropZone?, onBounds: (Float, Float) -> Unit) {
    val b = r.bone ?: return
    val boneSystem = r.el.boneSystem
    val selected = ui.selected?.id == r.el.id && ui.selectedBone == b.id
    val shape = RoundedCornerShape(15.dp)
    val accent = MaterialTheme.colorScheme.tertiary
    Row(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { c -> val top = c.positionInRoot().y; onBounds(top, top + c.size.height) }
            .padding(start = (r.depth * 16).dp, top = 1.dp, bottom = 1.dp).height(30.dp).clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .border(if (drop == DropZone.INTO || selected) 2.dp else 0.dp, if (drop == DropZone.INTO) accent else if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .clickable { vm.select(r.el.id); vm.selectBone(r.el.id, if (selected) null else b.id) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(boneSystem.colorOf(b.id))))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Filled.Accessibility, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(boneSystem.nameOf(b), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        val on = ui.doc.elements.count { it.parentId == r.el.id && it.parentBone == b.id }
        if (on > 0) Text("$on", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else Icon(
            Icons.Filled.VisibilityOff, "Take ${boneSystem.nameOf(b)} out of the hierarchy",
            Modifier.size(26.dp).clip(CircleShape).clickable { vm.setBoneInHierarchy(r.el.id, b.id, false) }.padding(5.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LayerRow(
    r: TreeRow,
    ui: EditorUi,
    vm: EditorViewModel,
    imageThumbs: Map<String, ImageBitmap>,
    slots: Map<ClipKind, List<ClipEntry>>,
    /** The element as it looks (with its effects; see [EditorViewModel.layerPreviews]). */
    preview: ImageBitmap?,
    /** The first row: shows that rows can be held (and dragged). */
    holdMark: Boolean,
    dragging: Boolean,
    dragOffset: Float,
    drop: DropZone?,
    onBounds: (Float, Float) -> Unit,
    onDragStart: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (cancel: Boolean) -> Unit,
    /** The forward / backward buttons (Settings). */
    arrows: Boolean = true,
    /** The rename button (Settings; rename stays in ⋮). */
    renameButton: Boolean = true,
) {
    val el = r.el
    val doc = ui.doc
    val selected = ui.picked?.contains(el.id) ?: (ui.selected?.id == el.id)
    val pictured = el.kind.pictured
    val container = !el.kind.draws
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        pictured -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (selected) 0.95f else 0.55f)
        selected -> MaterialTheme.colorScheme.secondaryContainer
        container -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val accent = MaterialTheme.colorScheme.tertiary
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    var top by remember { mutableFloatStateOf(0f) }
    val indent = (r.depth * 16).dp
    Row(
        Modifier.fillMaxWidth()
            // measured before the drag offset, so the bounds stay where the row belongs
            .onGloballyPositioned { c -> top = c.positionInRoot().y; onBounds(top, top + c.size.height) }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffset
                if (dragging) { scaleX = 1.02f; scaleY = 1.02f }
            }
            .grabbed(dragging, shape, start = indent, vertical = 2.dp)
            .holdHint(holdMark)
            .pointerInput(el.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { o -> start(top + o.y) },
                    onDrag = { ch, a -> ch.consume(); move(a.y) },
                    onDragEnd = { end(false) },
                    onDragCancel = { end(true) },
                )
            }
            .drawWithContent {
                drawContent()
                val w = 3.dp.toPx()
                val x = indent.toPx()
                when (drop) {
                    DropZone.ABOVE -> drawRect(accent, Offset(x, 0f), Size(size.width - x, w))
                    DropZone.BELOW -> drawRect(accent, Offset(x, size.height - w), Size(size.width - x, w))
                    else -> {}
                }
            }
            .padding(start = indent, top = 2.dp, bottom = 2.dp).height(46.dp).clip(shape).background(bg)
            .border(
                if (selected || drop == DropZone.INTO) 2.dp else 0.dp,
                when {
                    drop == DropZone.INTO -> accent
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                },
                shape,
            )
            .clickable { vm.tapElement(el.id) }
            .outOfFocus(vm.focusShown(ui)?.contains(el.id) == false)
            .padding(horizontal = 4.dp)
            .alpha(if (el.visible) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // drag handle: drags right away (the whole row also drags after a long-press)
        var handleTop by remember { mutableFloatStateOf(0f) }
        Icon(
            Icons.Filled.DragIndicator, "Drag to move",
            Modifier.size(width = 22.dp, height = 36.dp)
                .onGloballyPositioned { handleTop = it.positionInRoot().y }
                .pointerInput(el.id) {
                    detectDragGestures(
                        onDragStart = { o -> start(handleTop + o.y) },
                        onDrag = { ch, a -> ch.consume(); move(a.y) },
                        onDragEnd = { end(false) },
                        onDragCancel = { end(true) },
                    )
                },
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
        if (r.depth > 0) Icon(Icons.Filled.SubdirectoryArrowRight, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (r.hasChildren) {
            Icon(
                if (el.collapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown, "Fold",
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { vm.edit { it.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } },
            )
        }
        val fold = { vm.edit { it.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } }
        val kindTint = if (container) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
        // the preview: the element as it looks (effects, background style, a container's content)
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surface)
                .then(if (container) Modifier.clickable { fold() } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val img = preview ?: if (pictured) imageThumbs[el.image] else null
            if (img != null) Image(img, el.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Icon(kindIcon(el.kind, open = !el.collapsed), null, Modifier.size(20.dp), tint = kindTint)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // the kind's icon beside the name
                Icon(kindIcon(el.kind, open = !el.collapsed), el.kind.label, Modifier.size(14.dp), tint = kindTint)
                Spacer(Modifier.width(4.dp))
                Text(
                    el.name.ifBlank { el.kind.label }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (pictured) FontWeight.Bold else FontWeight.Normal,
                    color = if (pictured) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                ZBadge(doc, el, 10.sp)
            }
            val info = buildList {
                add(el.kind.label)
                if (container) add("${doc.siblings(el.id).size} inside")
                if (el.kind == ElementKind.FX_BUNDLE) add("→ " + el.bundle.target.label.lowercase())
                if (el.placeholder) add("placeholder")
                doc.element(el.linkedTo)?.let { s -> add("⛓ " + s.name.ifBlank { s.kind.label } + if (el.unlinked.isEmpty()) "" else " (${el.unlinked.size} own)") }
                if (el.mods.isNotEmpty()) add("${el.mods.count { it.on }} fx")
                if (el.motion.anyOn) add("moves")
                if (doc.anchors.any { it.elementId == el.id }) add("${doc.anchors.count { it.elementId == el.id }} ⚓")
            }.joinToString(" · ")
            Text(info, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (renameButton) MiniButton(Icons.Filled.Edit, "Rename") { renaming = true }
        MiniButton(if (el.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (el.visible) "Hide" else "Show") {
            vm.edit { it.updateElement(el.id) { e -> e.copy(visible = !e.visible) } }
        }
        if (el.kind.pictured) {
            // Bone system: grayed out until the element has one; tap adds it and opens the Bone Editor
            val hasBones = el.mods.any { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND }
            MiniButton(
                Icons.Filled.Accessibility, if (hasBones) "Edit bones" else "Add bone system",
                tint = if (hasBones) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            ) { vm.addBones(el.id) }
        }
        if (arrows) {
            MiniButton(Icons.Filled.ArrowUpward, "Forward") { vm.moveElement(el.id, up = true) }
            MiniButton(Icons.Filled.ArrowDownward, "Backward") { vm.moveElement(el.id, up = false) }
        }
        Box {
            MiniButton(Icons.Filled.MoreVert, "More") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; renaming = true })
                DropdownMenuItem(text = { Text(if (r.hasChildren) "Duplicate with content" else "Duplicate") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menu = false; vm.duplicateElement(el.id) })
                // a copy that follows this one live (all but the transform)
                DropdownMenuItem(text = { Text("Create linked element") }, leadingIcon = { Icon(Icons.Filled.Link, null) }, onClick = { menu = false; vm.createLinkedElement(el.id) })
                if (el.linkedTo != null) {
                    DropdownMenuItem(text = { Text("Unlink (make it its own)") }, leadingIcon = { Icon(Icons.Filled.LinkOff, null) }, onClick = { menu = false; vm.unlinkElement(el.id) })
                }
                if (el.parentId != null) {
                    DropdownMenuItem(text = { Text("Detach (top level)") }, leadingIcon = { Icon(Icons.Filled.LinkOff, null) }, onClick = { menu = false; vm.setParent(el.id, null) })
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Cut") }, leadingIcon = { Icon(Icons.Filled.ContentCut, null) }, onClick = { menu = false; vm.cutElements(setOf(el.id)) })
                DropdownMenuItem(text = { Text("Copy") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menu = false; vm.copyElements(setOf(el.id)) })
                slots[ClipKind.ELEMENT]?.firstOrNull()?.let { e ->
                    DropdownMenuItem(text = { Text("Paste here: ${e.label}", maxLines = 1) }, leadingIcon = { Icon(Icons.Filled.ContentPaste, null) }, onClick = { menu = false; vm.pickSeveral(false); vm.select(el.id); vm.pasteElements(e) })
                }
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
                    text = { Text(if (r.hasChildren) "Delete (keep content)" else "Delete") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, colors = androidx.compose.material3.MenuDefaults.itemColors(textColor = DANGER, leadingIconColor = DANGER), 
                    onClick = { menu = false; vm.deleteElement(el.id) },
                )
                if (r.hasChildren) {
                    DropdownMenuItem(text = { Text("Delete with content") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, colors = androidx.compose.material3.MenuDefaults.itemColors(textColor = DANGER, leadingIconColor = DANGER), onClick = { menu = false; vm.deleteElement(el.id, withContent = true) })
                }
            }
        }
    }
    if (renaming) RenameDialog(el, vm) { renaming = false }
}

/** Asks for a new name for [el]. */
@Composable
private fun RenameDialog(el: Element, vm: EditorViewModel, onDone: () -> Unit) {
    var name by remember { mutableStateOf(el.name) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Name") },
        text = { com.subspace.stickerlab.ui.common.SelectAllField(name, { name = it }, open = true, onSubmit = { onDone(); vm.rename(el.id, name) }, placeholder = { Text(el.kind.label) }) },
        confirmButton = { TextButton(onClick = { onDone(); vm.rename(el.id, name) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

/** The Z offset of [el] from its parent, at its name in the hierarchies: only when it is not 0. */
@Composable
private fun ZBadge(doc: AnimDoc, el: Element, size: androidx.compose.ui.unit.TextUnit) {
    if (el.z == 0 || doc.element(el.parentId) == null) return
    val says = "Z offset: ${kotlin.math.abs(el.z)} ${if (el.z > 0) "in front of" else "behind"} its parent"
    Text(
        "z" + (if (el.z > 0) "+" else "\u2212") + kotlin.math.abs(el.z), fontSize = size, lineHeight = size, maxLines = 1, softWrap = false,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(start = 4.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 3.dp, vertical = 1.dp).semantics { contentDescription = says },
    )
}

/**
 * The fixed Camera, a short row beside New: not moved, deleted or nested. Its motion moves the whole
 * scene, its effects (Effects tab) work on the finished picture; the camera button previews through it,
 * the eye switches both off.
 */
@Composable
private fun CameraRow(ui: EditorUi, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val cam = ui.doc.camera
    val selected = ui.selected?.id == cam.id
    val shape = RoundedCornerShape(10.dp)
    val c = MaterialTheme.colorScheme
    val motions = if (cam.motion.on) cam.motion.components().count { cam.motion.isOn(it) } else 0
    val fx = cam.mods.count { it.on } + if (cam.adjust.isDefault) 0 else 1
    val has = listOfNotNull(
        if (motions > 0) "$motions motion" + (if (motions > 1) "s" else "") else null,
        if (fx > 0) "$fx effects" else null,
    ).joinToString(" · ")
    Row(
        modifier.height(34.dp).clip(shape)
            .background(if (selected) c.secondaryContainer else c.surfaceVariant.copy(alpha = 0.3f))
            .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outlineVariant, shape)
            .clickable { vm.select(cam.id) }
            .padding(start = 8.dp, end = 2.dp)
            .alpha(if (cam.visible) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Camera", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Text(
            has, fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = c.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
        // preview through the camera (as exported) / the scene itself
        Icon(
            if (ui.cameraView) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
            if (ui.cameraView) "Previewing through the camera" else "Preview through the camera",
            Modifier.size(30.dp).clip(CircleShape).background(if (ui.cameraView) c.primaryContainer else Color.Transparent)
                .clickable { vm.setCameraView(!ui.cameraView) }.padding(6.dp),
            tint = if (ui.cameraView) c.onPrimaryContainer else c.onSurfaceVariant,
        )
        Icon(
            if (cam.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (cam.visible) "Camera on" else "Camera off",
            Modifier.size(30.dp).clip(CircleShape).clickable { vm.edit { it.updateElement(cam.id) { e -> e.copy(visible = !e.visible) } } }.padding(6.dp),
        )
        FocusButton(ui, vm, 30.dp, 6.dp)
    }
}

/**
 * The menu of new elements (Layers › New, the mini hierarchy's +): images, text, shapes,
 * particles (then the menu of the ready-made ones, [ParticleAddPanel]), backgrounds, folders, empties and FX bundles.
 */
@Composable
fun AddElementMenu(expanded: Boolean, onDismiss: () -> Unit, vm: EditorViewModel, onAddFromGallery: () -> Unit, onAddFromFiles: () -> Unit) {
    val openTexture = LocalTextureEditor.current
    var addImage by remember { mutableStateOf(false) }
    fun e(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) =
        com.subspace.stickerlab.ui.common.CategoryEntry(label, icon, onClick = onClick)
    val cats = listOf(
        Triple("Content", androidx.compose.ui.graphics.Color(0xFF3F9BD6), listOf(
            e("Image…", Icons.Filled.PhotoLibrary) { addImage = true },
            e("Text", Icons.Filled.TextFields) { vm.addText() },
            e("Shape", Icons.Filled.Category) { vm.addShape() },
            e("Texture", Icons.Filled.Brush) { val id = vm.addTexture(); openTexture?.invoke(id) },
            e("Particle…", Icons.Filled.Grain) { vm.openParticleMenu() },
        )),
        Triple("Structure", androidx.compose.ui.graphics.Color(0xFF8E8E93), listOf(
            e("Panel", Icons.Filled.Wallpaper) { vm.addBackground() },
            e("Empty", Icons.Filled.CenterFocusStrong) { vm.addGroup() },
            e("Folder", Icons.Filled.CreateNewFolder) { vm.addFolder() },
        )),
        Triple("Effects", androidx.compose.ui.graphics.Color(0xFFB05FC8), listOf(
            e("FX Bundle", Icons.Filled.AutoAwesome) { vm.addBundle() },
            e("Fake Motion", Icons.Filled.Vibration) { vm.addFakeMotion() },
        )),
        Triple("Time", androidx.compose.ui.graphics.Color(0xFFE0A23A), listOf(
            e("Global Time", Icons.Filled.HourglassEmpty) { vm.addFakeTime(global = true) },
            e("Fake Time", Icons.Filled.HourglassEmpty) { vm.addFakeTime() },
        )),
        Triple("Force field", androidx.compose.ui.graphics.Color(0xFF26C6DA),
            com.subspace.stickerlab.data.ForceFields.KINDS.mapIndexed { k, name -> e(name, fieldIcon(k)) { vm.addFieldElement(k) } }),
        Triple("Collider", androidx.compose.ui.graphics.Color(0xFFE57373), listOf(
            e("Circle", Icons.Filled.Circle) { vm.addCollider(com.subspace.stickerlab.data.ColliderSettings.CIRCLE) },
            e("Box", Icons.Filled.Rectangle) { vm.addCollider(com.subspace.stickerlab.data.ColliderSettings.BOX) },
            e("Ground", Icons.Filled.HorizontalRule) { vm.addCollider(com.subspace.stickerlab.data.ColliderSettings.GROUND) },
            e("Container", Icons.Filled.CheckBoxOutlineBlank) { vm.addCollider(com.subspace.stickerlab.data.ColliderSettings.BOX, hollow = true) },
        )),
    )
    com.subspace.stickerlab.ui.common.CategoryMenu(expanded, onDismiss, cats)
    // the source of an Image
    DropdownMenu(addImage, { addImage = false }) {
        DropdownMenuItem(text = { Text("Gallery", maxLines = 1) }, leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) }, onClick = { addImage = false; onAddFromGallery() })
        DropdownMenuItem(text = { Text("Files", maxLines = 1) }, leadingIcon = { Icon(Icons.Filled.FileOpen, null) }, onClick = { addImage = false; onAddFromFiles() })
    }
}

/** A hierarchy's button: just its [icon] in [color], as the node editor's. */
@Composable
private fun AddPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, modifier: Modifier, color: Color = ACT_LINK, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(22.dp), tint = color.copy(alpha = if (enabled) 1f else 0.35f)) }
}

/** Several elements at once: on / off. */
@Composable
private fun PickPill(ui: EditorUi, vm: EditorViewModel, modifier: Modifier) {
    val on = ui.picked != null
    AddPill(if (on) Icons.Filled.Deselect else Icons.Filled.Checklist, if (on) "Back to one element" else "Select several elements", true, modifier, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) { vm.pickSeveral(!on) }
}

/** Duplicates the selected element with its content (not the Camera), in the color copying has everywhere. */
@Composable
private fun DuplicatePill(ui: EditorUi, vm: EditorViewModel, modifier: Modifier) {
    val sel = ui.selected?.takeIf { it.id != AnimDoc.CAMERA_ID }
    AddPill(Icons.Filled.ContentCopy, "Duplicate the selected element", sel != null, modifier, ACT_COPY) { if (ui.several.isNotEmpty()) vm.duplicatePicked() else sel?.let { vm.duplicateElement(it.id) } }
}

/** The … menu of the [MiniHierarchy]: what can be done with the selected element, or with all that are selected together. */
@Composable
private fun MoreMenu(open: Boolean, onDismiss: () -> Unit, ui: EditorUi, vm: EditorViewModel) {
    var renaming by remember { mutableStateOf<Element?>(null) }
    renaming?.let { RenameDialog(it, vm) { renaming = null } }
    if (open) com.subspace.stickerlab.ui.common.CategoryMenu(true, onDismiss, moreEntries(ui, vm) { renaming = it }, perRow = 2)
}

/** What is in the [MoreMenu]; [onRename] asks for a new name. */
@Composable
internal fun moreEntries(ui: EditorUi, vm: EditorViewModel, onRename: (Element) -> Unit): List<Triple<String, Color, List<com.subspace.stickerlab.ui.common.CategoryEntry>>> {
    val doc = ui.doc
    val slots by vm.clipboard.slots.collectAsState()
    // (the Camera only has effects and motions)
    val sel = ui.selected
    val el = sel?.takeIf { it.id != AnimDoc.CAMERA_ID }
    val ids = if (ui.picked != null) ui.picked else setOfNotNull(el?.id)
    val any = ids.isNotEmpty(); val one = if (ui.picked == null || ids.size == 1) el else null
    val on = if (ui.picked != null) ids else setOfNotNull(sel?.id)
    val inside = ids.any { doc.siblings(it).isNotEmpty() }
    val cut = slots[ClipKind.ELEMENT]?.firstOrNull(); val fx = slots[ClipKind.EFFECT]?.firstOrNull(); val mo = slots[ClipKind.MOTION]?.firstOrNull { it.motion != null }
    val single = if (ui.picked == null) sel else one
    val shown = ids.any { doc.element(it)?.visible == true }
    fun e(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) = com.subspace.stickerlab.ui.common.CategoryEntry(label, icon, enabled, onClick)
    return listOf(
        Triple("Clipboard", ACT_COPY, listOf(
            e("Cut", Icons.Filled.ContentCut, any) { vm.cutElements(ids) },
            e("Copy", Icons.Filled.ContentCopy, any) { vm.copyElements(ids) },
            e("Paste", Icons.Filled.ContentPaste, cut != null && !ui.importing) { vm.pasteElements(cut!!) },
            e("Paste inside", Icons.Filled.ContentPasteGo, cut != null && one != null && !ui.importing) { vm.pasteElements(cut!!, into = true) },
        )),
        Triple("Element", Color(0xFF3F9BD6), listOf(
            e("Duplicate", Icons.Filled.ControlPointDuplicate, any) { if (ui.picked != null) vm.duplicatePicked() else el?.let { vm.duplicateElement(it.id) } },
            e("Linked copy", Icons.Filled.Link, one != null) { vm.createLinkedElement(one!!.id) },
            e("Put in folder", Icons.Filled.CreateNewFolder, any) { vm.folderOf(ids) },
            e("Rename", Icons.Filled.Edit, one != null) { onRename(one!!) },
        )),
        Triple("Effects, motion", Color(0xFFB05FC8), listOf(
            e("Copy effects", Icons.Filled.AutoAwesome, single?.mods?.isNotEmpty() == true) { vm.copyAllEffects(single!!.id) },
            e("Paste effects", Icons.Filled.ContentPaste, fx != null && on.isNotEmpty()) { vm.pasteOnto(fx!!, on) },
            e("Copy motion", Icons.Filled.Animation, single != null) { vm.copy(Props.motionAll(single!!.id)) },
            e("Paste motion", Icons.Filled.ContentPaste, mo != null && on.isNotEmpty()) { vm.pasteOnto(mo!!, on) },
        )),
        Triple("Order", Color(0xFFE0A23A), listOf(
            e("Forward", Icons.Filled.ArrowUpward, one != null) { vm.moveElement(one!!.id, up = true) },
            e("Backward", Icons.Filled.ArrowDownward, one != null) { vm.moveElement(one!!.id, up = false) },
            e("To top level", Icons.Filled.LinkOff, one?.parentId != null) { vm.setParent(one!!.id, null) },
            e(if (shown) "Hide" else "Show", if (shown) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, any) { vm.showElements(ids, !shown) },
        )),
        Triple("Select, fold", Color(0xFF26A69A), listOf(
            e(if (ui.picked != null) "Select one" else "Select several", if (ui.picked != null) Icons.Filled.Deselect else Icons.Filled.Checklist, true) { vm.pickSeveral(ui.picked == null) },
            e("Select all", Icons.Filled.SelectAll, doc.elements.isNotEmpty()) { vm.pickAllElements(true) },
            e("Fold all", Icons.Filled.UnfoldLess, doc.elements.isNotEmpty()) { vm.foldAll(true) },
            e("Unfold all", Icons.Filled.UnfoldMore, doc.elements.isNotEmpty()) { vm.foldAll(false) },
        )),
        Triple("Delete", DANGER, listOfNotNull(
            e(if (inside) "Keep content" else "Delete", Icons.Filled.Delete, any) { vm.deleteElements(ids, withContent = false) },
            if (inside) e("With content", Icons.Filled.DeleteSweep, true) { vm.deleteElements(ids, withContent = true) } else null,
        )),
    )
}

/**
 * A mini hierarchy beside the panel: tap a row to select its element, tap the selected one
 * again to show / hide it, hold a row to fold / unfold what is inside it; scrolls. The Camera
 * sits on top: tap it to select it, tap it again to preview through it (View) or not. The green +
 * at the bottom adds an element (the Layers tab's New menu), the … beside it has the rest ([MoreMenu]: duplicate, select several, cut, copy, paste…). An effect dragged by its handle in
 * the Effects tab can be dropped on a row: the row lights up, and the effect moves to that element
 * ([FxDragDrop]). A row dragged to the right is picked up: the finger's height then says where it
 * goes (upper / lower edge of a row = next to it, its middle = into it).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiniHierarchy(
    ui: EditorUi,
    vm: EditorViewModel,
    modifier: Modifier = Modifier,
    onAddFromGallery: () -> Unit = {},
    onAddFromFiles: () -> Unit = {},
    onPicked: (Element) -> Unit = {},
) {
    val doc = ui.doc
    // no bone rows here (their key would be their element's id twice)
    val rows = remember(doc) { tree(doc, bones = false) }
    // only the first row that folds shows that rows can be held (hold: fold / unfold)
    val firstFold = rows.firstOrNull { it.hasChildren }?.el?.id
    val selId = ui.selected?.id
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    var addMenu by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    // an effect is being dragged (Effects tab): rows under the finger light up as drop places
    val dragging = FxDragDrop.modId != null
    // rows scrolled away or gone: no stale drop places
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { FxDragDrop.rows.clear() } }
    androidx.compose.runtime.LaunchedEffect(rows) { FxDragDrop.rows.keys.retainAll(rows.map { it.el.id }.toSet() + doc.camera.id) }
    // a row picked up (dragged to the right): its id and the finger's height on screen
    var moving by remember { mutableStateOf<Pair<String, Float>?>(null) }
    val docNow by androidx.compose.runtime.rememberUpdatedState(doc)
    val rowsNow by androidx.compose.runtime.rememberUpdatedState(rows)
    fun dropAt(id: String, y: Float): Pair<String, DropZone>? {
        val cand = rowsNow.filter { !docNow.isInside(it.el.id, id) }.mapNotNull { r -> FxDragDrop.rows[r.el.id]?.let { r.el.id to it } }
        if (cand.isEmpty()) return null
        val (to, b) = cand.firstOrNull { y >= it.second.top && y < it.second.bottom } ?: if (y < cand.first().second.top) cand.first() else cand.last()
        val f = (y - b.top) / b.height.coerceAtLeast(1f)
        return to to if (f < 0.3f) DropZone.ABOVE else if (f > 0.7f) DropZone.BELOW else DropZone.INTO
    }
    val drop = moving?.let { dropAt(it.first, it.second) }
    Column(
        modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
    ) {
    // the camera (not in the element list): selected, then tapped again = camera view on / off
    val camSel = selId == doc.camera.id
    // an effect dragged from the Effects tab can be dropped on the camera too
    val camHover = dragging && FxDragDrop.hover == doc.camera.id
    androidx.compose.runtime.DisposableEffect(doc.camera.id) { onDispose { FxDragDrop.rows.remove(doc.camera.id) } }
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp).height(24.dp)
            .onGloballyPositioned { FxDragDrop.rows[doc.camera.id] = it.boundsInRoot() }
            .then(if (camHover) Modifier.border(1.5.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp)) else Modifier)
            .background(if (camHover) MaterialTheme.colorScheme.tertiaryContainer else if (camSel) MaterialTheme.colorScheme.primaryContainer else if (ui.picked != null) com.subspace.stickerlab.ui.common.headerColor(true) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable {
                if (camSel) vm.setCameraView(!ui.cameraView)
                else { vm.select(doc.camera.id); onPicked(doc.camera) }
            }
            .padding(start = 4.dp, end = 2.dp)
            .alpha(if (doc.camera.visible) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (ui.cameraView) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
            if (ui.cameraView) "Camera view on" else "Camera view off", Modifier.size(12.dp),
            tint = if (ui.cameraView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(3.dp))
        Text(
            "Camera", fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, modifier = Modifier.weight(1f),
            fontWeight = if (camSel) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (ui.cameraView) Text("View", fontSize = 8.sp, color = MaterialTheme.colorScheme.primary)
        FocusButton(ui, vm, 22.dp, 4.dp)
    }
    androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    androidx.compose.foundation.lazy.LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        state = list,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 2.dp),
    ) {
        items(rows.size, key = { rows[it].el.id }) { i ->
            val r = rows[i]
            val el = r.el
            val sel = ui.picked?.contains(el.id) ?: (el.id == selId)
            // an effect dragged from the Effects tab is over this row: dropping it moves the effect here
            val hover = dragging && FxDragDrop.hover == el.id
            val zone = drop?.takeIf { it.first == el.id }?.second
            val mark = MaterialTheme.colorScheme.tertiary
            androidx.compose.runtime.DisposableEffect(el.id) { onDispose { FxDragDrop.rows.remove(el.id) } }
            Row(
                Modifier.fillMaxWidth().height(22.dp)
                    .onGloballyPositioned { FxDragDrop.rows[el.id] = it.boundsInRoot() }
                    .then(if (hover || zone == DropZone.INTO) Modifier.border(1.5.dp, mark, RoundedCornerShape(4.dp)) else Modifier)
                    // where the picked up row would land: a line at the upper / lower edge
                    .drawWithContent {
                        drawContent()
                        if (zone == DropZone.ABOVE || zone == DropZone.BELOW) {
                            val y = if (zone == DropZone.ABOVE) 1.dp.toPx() else size.height - 1.dp.toPx()
                            drawLine(mark, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 2.dp.toPx())
                        }
                    }
                    // dragged to the right: picked up, then moved by height
                    .pointerInput(el.id) {
                        var at: Float? = null
                        var side = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { at = null; side = 0f },
                            onDragEnd = {
                                val m = moving
                                moving = null
                                if (m != null) dropAt(m.first, m.second)?.let { (to, z) -> vm.dropOn(m.first, to, z) }
                            },
                            onDragCancel = { moving = null },
                        ) { change, dx ->
                            side += dx
                            val top = FxDragDrop.rows[el.id]?.top
                            // to the left first: not a pick up
                            if (top != null && (at != null || side > 0f)) {
                                at = top + change.position.y
                                moving = el.id to at!!
                                change.consume()
                            }
                        }
                    }
                    .background(
                        when {
                            moving?.first == el.id -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                            hover -> MaterialTheme.colorScheme.tertiaryContainer
                            sel -> MaterialTheme.colorScheme.primaryContainer
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        },
                    )
                    .holdHint(el.id == firstFold)
                    .combinedClickable(
                        onClick = {
                            // several are being selected: joins them or leaves; the selected one again: on / off
                            if (ui.picked != null) vm.tapElement(el.id)
                            else if (sel) vm.edit { it.updateElement(el.id) { e -> e.copy(visible = !e.visible) } }
                            else { vm.select(el.id); onPicked(el) }
                        },
                        // hold: fold / unfold (nothing on a row without children)
                        onLongClick = if (!r.hasChildren) null else {
                            { vm.edit { it.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } }
                        },
                    )
                    .outOfFocus(vm.focusShown(ui)?.contains(el.id) == false)
                    .padding(start = (2 + r.depth * 7).dp, end = 2.dp)
                    .alpha(if (doc.shown(el)) 1f else 0.45f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (!r.hasChildren) " " else if (el.collapsed) "▸" else "▾", fontSize = 9.sp, modifier = Modifier.width(8.dp))
                Icon(kindIcon(el.kind, open = !el.collapsed), null, Modifier.size(11.dp), tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(3.dp))
                Text(
                    el.name.ifBlank { el.kind.label }, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    textDecoration = if (el.visible) null else androidx.compose.ui.text.style.TextDecoration.LineThrough,
                    modifier = Modifier.weight(1f),
                )
                ZBadge(doc, el, 8.sp)
            }
        }
    }
    // add an element; all else that can be done with the selected one
    Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f)) {
            AddPill(Icons.Filled.Add, "Add an element", !ui.importing, Modifier.fillMaxWidth().height(28.dp)) { addMenu = true }
            AddElementMenu(addMenu, { addMenu = false }, vm, onAddFromGallery, onAddFromFiles)
        }
        // (while several are being selected: the way back at hand)
        if (ui.picked != null) PickPill(ui, vm, Modifier.weight(1f).height(28.dp))
        Box(Modifier.weight(1f)) {
            AddPill(Icons.Filled.MoreHoriz, "More for the selected", true, Modifier.fillMaxWidth().height(28.dp), MaterialTheme.colorScheme.onSurface) { more = true }
            MoreMenu(more, { more = false }, ui, vm)
        }
    }
    }
}

/** Focus: the selected element shown alone in the preview, or the whole scene again (as the preview's own button). */
@Composable
private fun FocusButton(ui: EditorUi, vm: EditorViewModel, size: androidx.compose.ui.unit.Dp, pad: androidx.compose.ui.unit.Dp) = Icon(
    Icons.Filled.CenterFocusWeak, if (ui.focusMode) "Focus on: only the selected element shows" else "Focus: show only the selected element",
    Modifier.size(size).clip(CircleShape).background(if (ui.focusMode) FOCUS_YELLOW.copy(alpha = 0.3f) else androidx.compose.ui.graphics.Color.Transparent)
        .clickable { vm.setFocusMode(!ui.focusMode) }.padding(pad),
    tint = if (ui.focusMode) FOCUS_YELLOW else MaterialTheme.colorScheme.onSurfaceVariant,
)

private val FOCUS_YELLOW = androidx.compose.ui.graphics.Color(0xFFFFC107)

/** Yellow stripes over the row of an element that is hidden because another one is in focus ([hidden]). */
private fun Modifier.outOfFocus(hidden: Boolean): Modifier = if (!hidden) this else drawWithContent {
    drawContent()
    val yellow = FOCUS_YELLOW.copy(alpha = 0.3f)
    drawRect(yellow.copy(alpha = 0.08f))
    val w = 6.dp.toPx(); val h = size.height
    clipRect {
        var x = -h
        while (x < size.width) {
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(x, h); lineTo(x + w, h); lineTo(x + w + h, 0f); lineTo(x + h, 0f); close() }, yellow)
            x += 2 * w
        }
    }
}
