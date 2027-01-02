package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.EditorButton
import com.subspace.stickerlab.data.squishNow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.style.TextOverflow
import com.subspace.stickerlab.ui.common.CompactToggle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Animation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.batchNames
import com.subspace.stickerlab.data.Props

/**
 * The Bones tab (only for an element with Bones): a row of buttons opening its parts as foldouts:
 * Global adjustments (how floppy, the shifts of all bones, the skin), Limit (angle limits), Weight
 * (painted weights on / off) and the list of its bones with their names (shown on the preview
 * while selected, if set to).
 */
@Composable
fun ColumnScope.BoneMenu(ui: EditorUi, vm: EditorViewModel) {
    val el = ui.selected ?: return NoElement()
    val m = el.mods.firstOrNull { it.type == EffectType.BEND }
    if (m == null) {
        Hint("No bones yet. Bones make an element floppy: its parts lag behind, swing and stretch with its motion.")
        FilledTonalButton(onClick = vm::addBones, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Add bones", fontSize = 12.sp)
        }
        return
    }
    val boneSystem = el.boneSystem
    val keyed = boneSystem.anim.tracks.count { it.keys.isNotEmpty() }
    val set: (com.subspace.stickerlab.data.Effect, Boolean) -> Unit = { nm, live -> vm.editSel(live) { it.updateMod(m.id) { nm } } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Accessibility, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            if (boneSystem.joints.isEmpty()) "No joints yet" else "${boneSystem.joints.size} joints · ${boneSystem.bones.size} bones" + (if (keyed > 0) " · $keyed animated" else "") + if (keyed > 0 && boneSystem.anim.loop) ", loops" else "",
            fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
        )
        MiniButton(Icons.Filled.Delete, "Remove the bones effect (the bones are kept)") { vm.removeBones(el.id) }
    }
    // the two editors
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorButton("Edit bones", Icons.Filled.Edit, Modifier.weight(1f)) { vm.openBoneEditor(el.id) }
        if (boneSystem.bones.isNotEmpty()) EditorButton("Animate bones", Icons.Filled.Animation, Modifier.weight(1f)) { vm.openBoneAnim(el.id, ui.selectedBone) }
    }
    Spacer(Modifier.height(6.dp))
    if (m.on && boneSystem.bones.isNotEmpty() && !el.motion.anyOn) {
        Hint("Bones react to motion: give the element (or its parent) some motion to see them swing, or try it in the Bone Editor's split view.")
    }
    // one switch per feature: on = it works, and its settings appear below
    val limitOn = m.p("limits") > 0.5f
    val gridOn = com.subspace.stickerlab.anim.GridPhysics.on(m)
    val parts = listOf(
        BonePart("Bones", m.on) { on -> set(m.copy(on = on), false) },
        BonePart("Grid", gridOn) { on -> set(m.copy(params = m.params + ("physics" to if (on) 1f else 0f)), false) },
        BonePart("Angle Limit", limitOn) { on -> set(m.copy(params = m.params + ("limits" to if (on) 1f else 0f)), false) },
        BonePart("Weight", boneSystem.weightsOn) { on -> vm.setWeightsOn(el.id, on) },
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEach { part ->
            FilterChip(
                part.on, { part.set(!part.on) },
                label = { Text(part.label, fontSize = 12.sp, maxLines = 1) },
                leadingIcon = if (part.on) ({ Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }) else null,
                modifier = Modifier.weight(1f).height(34.dp).toggleMark(part.on),
            )
        }
    }
    @Composable fun ColumnScope.params(keep: (String) -> Boolean) = m.spec.params.forEach { p ->
        if (!keep(p.key) || p.visible?.invoke { k -> m.p(k) } == false) return@forEach
        ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, Props.modParam(el.id, m.id, p.key), track = bonePic(p.key)?.let(::lying))
    }
    // the shifts of all bones, the skin (while the bones work)
    if (m.on) Foldout("bones/global", "Global adjustments", Icons.Filled.Tune) {
        params { it != "fieldPull" && it != "limits" && it != "limit" && it != "physics" && !it.startsWith("grid") }
    }
    // the picture as a net held by the bones
    if (m.on && gridOn) Foldout("bones/grid", "Grid physics", Icons.Filled.Grid4x4) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("The picture swings, bounces and squishes as a net the bones hold.")
            Spacer(Modifier.weight(1f))
            com.subspace.stickerlab.ui.common.InfoButton(NET_INFO)
        }
        params { it.startsWith("grid") }
    }
    // force fields: what the floppy bones lean into (they only work while the bones do)
    if (m.on) Foldout("bones/fields", "Force fields" + if (el.forceFields.isEmpty()) "" else " (${el.forceFields.size})", Icons.Filled.Air, defaultOpen = false) {
        SceneFieldList(el, ui.doc, vm) { params { it == "fieldPull" } }
        ForceFieldSection(el, vm, "pull on the floppy bones: each leans toward or away from them")
    }
    if (limitOn) Foldout("bones/limit", "Angle Limit", Icons.Filled.Straighten) {
        params { it == "limit" }
    }
    if (boneSystem.weightsOn) Foldout("bones/weight", "Weight", Icons.Filled.Brush) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("Painted weights (Weight brush) replace Smooth skin.")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.setWeightsOn(el.id, true, reset = true) }) { Text("Reset", fontSize = 12.sp) }
        }
    }
    // the bones, by name (always: naming them works with the effect off too)
    Foldout("bones/list", "Bone list" + if (boneSystem.bones.isEmpty()) "" else " (${boneSystem.bones.size})", Icons.Filled.List) { BoneList(ui, vm, el) }
}

/** A small button with its [text] beside the icon; [description] is the accessibility label. */
@Composable
private fun LabeledMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, description: String,
    enabled: Boolean = true, tint: Color = Color.Unspecified, onClick: () -> Unit,
) {
    val c = if (tint != Color.Unspecified) tint else MaterialTheme.colorScheme.onSurfaceVariant
    val col = if (enabled) c else c.copy(alpha = 0.38f)
    Row(
        Modifier.height(30.dp).clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClickLabel = description, onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, description, Modifier.size(16.dp), tint = col)
        Spacer(Modifier.width(3.dp))
        Text(text, fontSize = 11.sp, color = col, maxLines = 1)
    }
}

/** How strongly the bones are drawn over the picture, and those not picked while one is. */
@Composable
internal fun BoneOpacity(prefs: com.subspace.stickerlab.data.AppSettings, vm: EditorViewModel) {
    com.subspace.stickerlab.ui.common.CompactSlider(
        "Bones opacity", prefs.boneOpacity, 0.1f..1f, 1f, { v -> vm.appPrefs.update { it.copy(boneOpacity = v) } }, {},
        format = "%.2f", track = com.subspace.stickerlab.ui.common.Tracks.Overlay,
    )
    com.subspace.stickerlab.ui.common.CompactSlider(
        "Opacity of those not picked", prefs.boneOthersOpacity, 0.1f..1f, 1f, { v -> vm.appPrefs.update { it.copy(boneOthersOpacity = v) } }, {},
        format = "%.2f", track = com.subspace.stickerlab.ui.common.Tracks.Overlay,
    )
}

/** A switch of the Bones tab's row: the feature is [on]; [set] switches it. Its foldout shows while on. */
private class BonePart(val label: String, val on: Boolean, val set: (Boolean) -> Unit)

/**
 * The bone system's bones. On top: all names on the preview. Per bone: color, name, values; buttons for its
 * name on the preview (while selected), its place in the hierarchy and renaming it. Tap = select (it
 * is highlighted like in the hierarchy).
 */
@Composable
private fun ColumnScope.BoneList(ui: EditorUi, vm: EditorViewModel, el: com.subspace.stickerlab.data.Element) {
    val boneSystem = el.boneSystem
    val prefs by vm.appPrefs.settings.collectAsState()
    if (boneSystem.bones.isEmpty()) {
        Hint("Open Edit bones and tap the picture to place joints: each new joint is joined to the selected one by a bone.")
        return
    }
    CompactToggle("Show all names on the bones", prefs.boneAllNames) { v -> vm.appPrefs.update { it.copy(boneAllNames = v) } }
    // how strongly they are drawn over the picture (only to look at)
    BoneOpacity(prefs, vm)
    var renaming by remember { mutableStateOf<Set<String>?>(null) }
    val sources = remember(boneSystem) { boneSystem.sourceBones() }
    val shape = RoundedCornerShape(10.dp)
    // several, to name them at once (null: a tap selects one)
    var many by remember(el.id) { mutableStateOf<Set<String>?>(null) }
    many?.let { m ->
        val ids = m.filterTo(LinkedHashSet()) { boneSystem.bone(it) != null }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp).clip(shape).background(com.subspace.stickerlab.ui.common.headerColor(true)), verticalAlignment = Alignment.CenterVertically) {
            Text("${ids.size} picked", Modifier.weight(1f).padding(start = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            TextButton(onClick = { many = if (ids.size == boneSystem.bones.size) emptySet() else boneSystem.bones.map { it.id }.toSet() }) { Text(if (ids.size == boneSystem.bones.size) "None" else "All", fontSize = 12.sp) }
            TextButton(onClick = { renaming = ids }, enabled = ids.isNotEmpty()) { Text("Rename", fontSize = 12.sp) }
            MiniButton(Icons.Filled.Check, "Done picking") { many = null }
        }
    }
    WiredBones(boneSystem, many ?: setOfNotNull(ui.selectedBone), onHold = { id -> many = (many ?: emptySet()) + id }) { id ->
        many?.let { m -> many = if (id in m) m - id else m + id } ?: vm.selectBone(el.id, if (ui.selectedBone == id) null else id)
    }
    boneSystem.bones.firstOrNull { it.id == ui.selectedBone }?.let { b ->
        val hung = ui.doc.elements.count { it.parentId == el.id && it.parentBone == b.id }
        val listed = b.inHierarchy || hung > 0
        val source = b.id in sources
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp).height(36.dp).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("%.0f / %.0f / %.0f / %.0f".format(b.stiffness * 100, b.spring * 100, b.stretch * 100, b.squishNow * 100), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            LabeledMiniButton(
                if (b.showName) Icons.Filled.Label else Icons.Filled.LabelOff, "Name",
                if (b.showName) "Name shown on the preview when selected" else "Show the name on the preview when selected",
                tint = if (b.showName) MaterialTheme.colorScheme.primary else Color.Unspecified,
            ) { vm.setBoneShowName(el.id, b.id, !b.showName) }
            LabeledMiniButton(
                Icons.Filled.Anchor, "Source",
                if (source) "Source bone: hangs on the body (tap to flip which end)" else "Make it the source bone (the others hang on it)",
                tint = if (source) MaterialTheme.colorScheme.primary else Color.Unspecified,
            ) { vm.setSourceBone(el.id, b.id) }
            LabeledMiniButton(
                com.subspace.stickerlab.ui.common.AppIcons.Hierarchy, "Tree",
                when {
                    hung > 0 -> "In the hierarchy: elements hang on it"
                    listed -> "In the hierarchy (tap to take it out)"
                    else -> "Show it in the hierarchy (to drop elements onto it)"
                },
                enabled = hung == 0,
                tint = if (listed) MaterialTheme.colorScheme.primary else Color.Unspecified,
            ) { vm.setBoneInHierarchy(el.id, b.id, !b.inHierarchy) }
            MiniButton(Icons.Filled.Edit, "Rename ${boneSystem.nameOf(b)}") { renaming = setOf(b.id) }
        }
        CompactToggle("Weightless (only joins other bones)", b.weightless) { v -> vm.setWeightless(el.id, setOf(b.id), v) }
    }
    Hint("Values: stiffness / springiness / stretch / squish (%). Tap a bone here or on the preview to select it, hold one to pick several and name them at once; elements can hang on a bone (tree button: shown in Layers, drop an element onto it). Anchor: the source bone, which hangs on the body; the others hang on it (tap again to flip its ends).")
    renaming?.let { ids -> BoneNameDialog(boneSystem, ids, { renaming = null }) { vm.setBoneNames(el.id, it); many = null } }
}

/** Names the bones [ids]: one by itself, several alike with their numbers. */
@Composable
internal fun BoneNameDialog(boneSystem: com.subspace.stickerlab.data.BoneSystem, ids: Set<String>, onDone: () -> Unit, onNames: (Map<String, String>) -> Unit) {
    val one = ids.singleOrNull()?.let { boneSystem.bone(it) }
    var name by remember { mutableStateOf(one?.name.orEmpty()) }
    var keep by remember { mutableStateOf(true) }
    val names = if (one != null) mapOf(one.id to name.trim()) else boneSystem.batchNames(ids, name, keep)
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(if (one != null) "Bone name" else "Name ${ids.size} bones") },
        text = {
            Column {
                com.subspace.stickerlab.ui.common.SelectAllField(name, { name = it }, open = true, onSubmit = { onDone(); onNames(names) }, placeholder = { Text(if (one != null) boneSystem.nameOf(one.copy(name = "")) else "Arm") })
                if (one == null) {
                    CompactToggle("Keep their numbers", keep) { keep = it }
                    val list = names.values.toList()
                    Text(
                        if (name.isBlank()) "Empty: their automatic names again." else (if (list.size > 4) list.take(3) + "…" + list.last() else list).joinToString(", ") + "\nA # is where the number goes.",
                        fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(); onNames(names) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}
