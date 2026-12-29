package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.HighlightAlt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.OverlayPart

/**
 * The helper drawings as the settings show them: all off with [AppSettings.overlayOff], else
 * without the parts hidden one by one. While placing a point ([placing]) its marks stay.
 */
fun shownOverlay(o: Overlay, prefs: AppSettings, placing: Boolean, bones: Boolean = false): Overlay {
    if (prefs.overlayOff && !placing) return Overlay(boneSystem = o.boneSystem.takeIf { bones })
    val hidden = if (prefs.overlayOff) OverlayPart.entries.map { it.name }.toSet() else prefs.overlayHidden
    if (hidden.isEmpty()) return o
    fun off(p: OverlayPart) = p.name in hidden
    return o.copy(
        anchors = if (off(OverlayPart.ANCHORS) && !placing) emptyList() else o.anchors,
        pivots = if (off(OverlayPart.POINTS) && !placing) emptyList() else o.pivots,
        noise = if (off(OverlayPart.POINTS) && !placing) emptyList() else o.noise,
        fieldLines = if (off(OverlayPart.POINTS) && !placing) emptyList() else o.fieldLines,
        selection = if (off(OverlayPart.SELECTION)) emptyList() else o.selection,
        box = if (off(OverlayPart.SELECTION)) null else o.box,
        selectionCenter = if (off(OverlayPart.SELECTION)) null else o.selectionCenter,
        empties = if (off(OverlayPart.EMPTIES)) emptyList() else o.empties,
        parentLine = if (off(OverlayPart.PARENT)) emptyList() else o.parentLine,
        pathLine = if (off(OverlayPart.PATH)) emptyList() else o.pathLine,
        handleLines = if (off(OverlayPart.PATH)) emptyList() else o.handleLines,
    )
}

/** Whether the editor's preview draws the bones: always in the Bones tab ([bonesTab]), else unless the eye button hides them. */
internal fun bonesShown(prefs: AppSettings, bonesTab: Boolean): Boolean =
    bonesTab || !prefs.overlayOff && OverlayPart.BONES.name !in prefs.overlayHidden

/** Whether the Bone Editor draws the bones: always while they are placed ([BoneMode.BONES]), else as its eye button says. */
internal fun bonesShown(prefs: AppSettings, mode: BoneMode): Boolean = mode == BoneMode.BONES || prefs.boneShowBones

/** The helper drawings as [part]'s tile switches them; with all of them off, a tile switches on its part alone. */
internal fun flipOverlay(s: AppSettings, part: OverlayPart): AppSettings {
    val hidden = if (s.overlayOff) OverlayPart.entries.map { it.name }.toSet() else s.overlayHidden
    return s.copy(overlayOff = false, overlayHidden = if (part.name in hidden) hidden - part.name else hidden + part.name)
}

/** Whether [part] shows. */
internal fun overlayOn(s: AppSettings, part: OverlayPart) = !s.overlayOff && part.name !in s.overlayHidden

/** "Toggle all": all helper drawings off while any shows, else all of them on. */
internal fun flipAllOverlays(s: AppSettings): AppSettings =
    if (OverlayPart.entries.any { overlayOn(s, it) }) s.copy(overlayOff = true) else s.copy(overlayOff = false, overlayHidden = emptySet())

private fun partIcon(p: OverlayPart): ImageVector = when (p) {
    OverlayPart.BONES -> Icons.Filled.AccountTree
    OverlayPart.ANCHORS -> Icons.Filled.Anchor
    OverlayPart.POINTS -> Icons.Filled.Place
    OverlayPart.SELECTION -> Icons.Filled.HighlightAlt
    OverlayPart.EMPTIES -> Icons.Filled.CenterFocusStrong
    OverlayPart.PARENT -> Icons.Filled.Link
    OverlayPart.PATH -> Icons.Filled.Timeline
}

private val HELPER_TINT = Color(0xFF64B5F6)
private val ELEMENT_TINT = Color(0xFF81C784)

/**
 * The eye button's menu, as the node canvas's "…" menu: which helper drawings show and which elements, as tiles
 * in three columns that are lit while shown, with a "Toggle all" over each kind. It stays open.
 */
@Composable
fun VisibilityMenu(open: Boolean, onDismiss: () -> Unit, ui: EditorUi, vm: EditorViewModel, prefs: AppSettings) {
    DropdownMenu(open, onDismiss, Modifier.heightIn(max = 480.dp), shape = RoundedCornerShape(18.dp)) {
        VisibilityContent(ui, vm, prefs)
    }
}

@Composable
internal fun VisibilityContent(ui: EditorUi, vm: EditorViewModel, prefs: AppSettings) {
    Column(Modifier.width(264.dp).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VisibilityTiles(
            "Helper drawings", HELPER_TINT,
            OverlayPart.entries.map { p -> NodeAction(p.label, partIcon(p), HELPER_TINT, on = overlayOn(prefs, p)) { vm.appPrefs.update { flipOverlay(it, p) } } },
        ) { vm.appPrefs.update(::flipAllOverlays) }
        val elements = ui.doc.elements
        if (elements.isNotEmpty()) VisibilityTiles(
            "Elements", ELEMENT_TINT,
            elements.map { el ->
                NodeAction(el.name.ifBlank { el.kind.label }, kindIcon(el.kind), ELEMENT_TINT, on = el.visible) {
                    vm.edit { it.updateElement(el.id) { e -> e.copy(visible = !e.visible) } }
                }
            },
        ) {
            vm.edit { d ->
                val on = d.elements.none { it.visible }
                d.copy(elements = d.elements.map { if (it.visible == on) it else it.copy(visible = on) })
            }
        }
    }
}

/** A box of tiles that show / hide something ([tiles]: lit while shown), "Toggle all" over them. */
@Composable
private fun VisibilityTiles(title: String, tint: Color, tiles: List<NodeAction>, onAll: () -> Unit) = ActionBox(title, tint, Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val any = tiles.any { it.on }
        LabeledAction(NodeAction("Toggle all", if (any) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, tint, on = tiles.all { it.on }) {}, Modifier.fillMaxWidth(), onAll)
        for (row in tiles.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (t in row) LabeledAction(t, Modifier.weight(1f), t.run)
            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}
