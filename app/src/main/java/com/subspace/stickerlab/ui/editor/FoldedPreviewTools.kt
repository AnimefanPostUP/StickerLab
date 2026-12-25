package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.HalfRoundMenuButton

/** The selected element, when the transform tools work on it. */
internal fun transformed(ui: EditorUi): Element? =
    ui.selected?.takeIf { !it.kind.folderLike && it.kind != ElementKind.BACKGROUND && it.kind != ElementKind.CAMERA }

/** The transform tool in use on it. */
internal fun transformTool(ui: EditorUi): Placing.Kind? = ui.placing?.takeIf { it.kind.isElement && it.id == transformed(ui)?.id }?.kind

/** Uses transform tool [k] on the selected element; null = stops the one in use. */
internal fun pickTransformTool(ui: EditorUi, vm: EditorViewModel, k: Placing.Kind?) {
    val e = transformed(ui) ?: return
    if (k == null) vm.startPlacing(null) else {
        vm.commit()
        vm.startPlacing(Placing(k, e.id, e.name.ifBlank { e.kind.label }))
    }
}

/** The transform box: from another tool back to it, else on / off. */
internal fun toggleTransformBox(ui: EditorUi, vm: EditorViewModel) {
    val tool = transformTool(ui) != null
    if (tool) vm.startPlacing(null)
    vm.appPrefs.update { it.copy(transformBox = tool || !it.transformBox) }
}

/**
 * The top bar while the preview's buttons are folded away: the transform button (the Move tool at first; held:
 * a half round menu of all the tools), and a menu with the tools and what the preview's buttons do.
 */
@Composable
internal fun FoldedPreviewTools(
    ui: EditorUi, vm: EditorViewModel, prefs: AppSettings, button: Modifier,
    unlocked: Boolean, onUnlock: (Boolean) -> Unit, onFit: (() -> Unit)?, onBackground: () -> Unit,
) {
    val el = transformed(ui)
    val active = transformTool(ui)
    // the transform button: the tool picked last, a tap switches it on / off (off = back to the box); held, the half round menu of all
    var last by rememberSaveable { mutableStateOf(Placing.Kind.ELEMENT.name) }
    LaunchedEffect(active) { if (active != null) last = active.name }
    val tools = remember { listOf(Triple(null, "Box", TRANSFORM_BOX_ICON)) + TRANSFORM_TOOLS }
    val shown = tools.first { it.first == (active ?: Placing.Kind.entries.firstOrNull { k -> k.name == last }) }
    val on = if (shown.first == null) prefs.transformBox else active != null
    HalfRoundMenuButton(
        tools.map { it.second to it.third }, current = tools.indexOfFirst { it.first == active }.takeIf { active != null || prefs.transformBox } ?: -1,
        enabled = el != null, label = shown.second + " tool (hold for the others)",
        onClick = { if (shown.first == null) toggleTransformBox(ui, vm) else pickTransformTool(ui, vm, if (on) null else shown.first) },
        onPick = { i ->
            val k = tools[i].first
            last = k?.name.orEmpty()
            if (k != null) pickTransformTool(ui, vm, k) else if (active != null || !prefs.transformBox) toggleTransformBox(ui, vm)
        },
        modifier = button.height(44.dp),
    ) { ToolFace(shown.third, shown.second + " tool (hold for the others)", on, el != null) }
    Box {
        var open by remember { mutableStateOf(false) }
        var parts by remember { mutableStateOf(false) }
        IconButton({ open = true }, button) { Icon(Icons.Filled.ArrowDropDown, "More preview tools") }
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 480.dp)) {
            @Composable
            fun item(label: String, icon: ImageVector, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) = DropdownMenuItem(
                text = { Text(label, fontSize = 13.sp) },
                leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                trailingIcon = { if (on) Icon(Icons.Filled.Check, "On", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) },
                enabled = enabled, onClick = { onClick(); open = false },
            )
            item("Transform box", TRANSFORM_BOX_ICON, active == null && prefs.transformBox, el != null) { toggleTransformBox(ui, vm) }
            TRANSFORM_TOOLS.forEach { (k, label, icon) ->
                item(label, icon, k == active, el != null) { pickTransformTool(ui, vm, if (k == active) null else k) }
            }
            HorizontalDivider()
            item("Selected element alone", Icons.Filled.CenterFocusWeak, ui.solo) { vm.setSolo(!ui.solo) }
            item("Zoom and pan the view", Icons.Filled.LockOpen, unlocked) { onUnlock(!unlocked) }
            if (onFit != null) item("Fit the frame again", Icons.Filled.CenterFocusStrong, false) { onFit() }
            item("Helper drawings", Icons.Filled.Visibility, !prefs.overlayOff) { vm.appPrefs.update { it.copy(overlayOff = !it.overlayOff) } }
            item("Choose what shows…", Icons.Filled.Tune, false) { parts = true }
            item("Performance mode", Icons.Filled.Bolt, prefs.performanceMode) { vm.appPrefs.update { it.copy(performanceMode = !it.performanceMode) } }
            item("Preview background…", AppIcons.Checker, false) { onBackground() }
        }
        VisibilityMenu(parts, { parts = false }, ui, vm, prefs)
    }
}

/** The transform button's face: on a filled circle while [on]. */
@Composable
private fun ToolFace(icon: ImageVector, label: String, on: Boolean, enabled: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(30.dp).clip(CircleShape).background(if (on && enabled) c.primary else Color.Transparent), contentAlignment = Alignment.Center) {
        val tint = if (!enabled) c.onSurface.copy(alpha = 0.38f) else if (on) c.onPrimary else c.onSurfaceVariant
        Icon(icon, label, Modifier.size(if (on && enabled) 20.dp else 24.dp), tint = tint)
    }
}
