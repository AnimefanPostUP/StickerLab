package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.OverlayPart

/**
 * The helper drawings as the settings show them: all off with [AppSettings.overlayOff], else
 * without the parts hidden one by one. While placing a point ([placing]) its marks stay.
 */
fun shownOverlay(o: Overlay, prefs: AppSettings, placing: Boolean, bones: Boolean = false): Overlay {
    if (prefs.overlayOff && !placing) return Overlay(rig = o.rig.takeIf { bones })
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

/** Whether the bone screen draws the bones: always while they are placed ([RigMode.BONES]), else as its eye button says. */
internal fun bonesShown(prefs: AppSettings, mode: RigMode): Boolean = mode == RigMode.BONES || prefs.boneShowBones

/** The eye button's menu: which helper drawings show, and every element shown / hidden. */
@Composable
fun VisibilityMenu(open: Boolean, onDismiss: () -> Unit, ui: EditorUi, vm: EditorViewModel, prefs: AppSettings) {
    DropdownMenu(open, onDismiss, Modifier.heightIn(max = 480.dp)) {
        MenuTitle("Helper drawings")
        DropdownMenuItem(
            text = { Text("All", fontWeight = FontWeight.Medium) },
            leadingIcon = { Checkbox(!prefs.overlayOff, null) },
            onClick = { vm.appPrefs.update { it.copy(overlayOff = !it.overlayOff) } },
        )
        OverlayPart.entries.forEach { part ->
            val on = part.name !in prefs.overlayHidden
            DropdownMenuItem(
                text = { Text(part.label, fontSize = 13.sp) },
                leadingIcon = { Checkbox(on, null) },
                enabled = !prefs.overlayOff,
                onClick = {
                    vm.appPrefs.update { s -> s.copy(overlayHidden = if (on) s.overlayHidden + part.name else s.overlayHidden - part.name) }
                },
            )
        }
        val elements = ui.doc.elements
        if (elements.isNotEmpty()) {
            HorizontalDivider()
            MenuTitle("Elements")
            elements.forEach { el ->
                // indented by how deep it sits
                val depth = generateSequence(ui.doc.element(el.parentId)) { ui.doc.element(it.parentId) }.take(8).count()
                DropdownMenuItem(
                    text = {
                        Text(
                            "    ".repeat(depth) + el.name.ifBlank { el.kind.label }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (el.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    },
                    leadingIcon = {
                        Icon(if (el.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, null, Modifier.size(18.dp))
                    },
                    onClick = { vm.edit { it.updateElement(el.id) { e -> e.copy(visible = !e.visible) } } },
                )
            }
        }
    }
}

@Composable
private fun MenuTitle(text: String) = Text(
    text.uppercase(), fontSize = 10.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 2.dp),
)
