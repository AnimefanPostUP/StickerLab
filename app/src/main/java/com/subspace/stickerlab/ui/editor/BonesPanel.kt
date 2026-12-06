package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.typeAboveKeyboard
import com.subspace.stickerlab.data.squishNow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Props

/**
 * The Bones tab (only for an element with Bones): a row of buttons opening its parts as foldouts:
 * Global adjustments (how floppy, the shifts of all bones, the skin), Limit (angle limits), Weight
 * (painted weights on / off) and the list of its bones with their names (shown on the preview
 * while selected, if set to).
 */
@Composable
fun ColumnScope.BonesPanel(ui: EditorUi, vm: EditorViewModel) {
    val el = ui.selected ?: return NoElement()
    val m = el.mods.firstOrNull { it.type == ModType.BEND }
    if (m == null) {
        Hint("No bones yet. Bones make an element floppy: its parts lag behind, swing and stretch with its motion.")
        FilledTonalButton(onClick = vm::addBones, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Add bones", fontSize = 12.sp)
        }
        return
    }
    val rig = el.rig
    val set: (com.subspace.stickerlab.data.VisualMod, Boolean) -> Unit = { nm, live -> vm.editSel(live) { it.updateMod(m.id) { nm } } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Accessibility, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            if (rig.joints.isEmpty()) "No joints yet" else "${rig.joints.size} joints · ${rig.bones.size} bones",
            fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
        )
        FilledTonalButton(onClick = { vm.startRig(el.id) }, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Edit, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Edit bones", fontSize = 12.sp)
        }
        MiniButton(Icons.Filled.Delete, "Remove the bones effect (the rig is kept)") { vm.removeBones(el.id) }
    }
    Spacer(Modifier.height(6.dp))
    if (m.on && rig.bones.isNotEmpty() && !el.motion.anyOn) {
        Hint("Bones react to motion: give the element (or its parent) some motion to see them swing, or try it in the bone screen's split view.")
    }
    // one switch per feature: on = it works, and its settings appear below
    val limitOn = m.p("limits") > 0.5f
    val parts = listOf(
        BonePart("Bones", m.on) { on -> set(m.copy(on = on), false) },
        BonePart("Limit", limitOn) { on -> set(m.copy(params = m.params + ("limits" to if (on) 1f else 0f)), false) },
        BonePart("Weight", rig.weightsOn) { on -> vm.setWeightsOn(el.id, on) },
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEach { part ->
            FilterChip(
                part.on, { part.set(!part.on) },
                label = { Text(part.label + if (part.on) " on" else " off", fontSize = 12.sp, maxLines = 1) },
                leadingIcon = if (part.on) ({ Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }) else null,
                modifier = Modifier.weight(1f).height(34.dp),
            )
        }
    }
    @Composable fun ColumnScope.params(keep: (String) -> Boolean) = m.spec.params.forEach { p ->
        if (!keep(p.key) || p.visible?.invoke { k -> m.p(k) } == false) return@forEach
        ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, Props.modParam(el.id, m.id, p.key))
    }
    // the shifts of all bones, the skin (while the bones work)
    if (m.on) Foldout("bones/global", "Global adjustments", Icons.Filled.Tune) {
        params { it != "limits" && it != "limit" }
    }
    if (limitOn) Foldout("bones/limit", "Limit", Icons.Filled.Straighten) {
        params { it == "limit" }
    }
    if (rig.weightsOn) Foldout("bones/weight", "Weight", Icons.Filled.Brush) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint("Painted weights (Weight brush) replace Smooth skin.")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.setWeightsOn(el.id, true, reset = true) }) { Text("Reset", fontSize = 12.sp) }
        }
    }
    // the bones, by name (always: naming them works with the effect off too)
    Foldout("bones/list", "Bone list" + if (rig.bones.isEmpty()) "" else " (${rig.bones.size})", Icons.Filled.List) { BoneList(ui, vm, el) }
}

/** A switch of the Bones tab's row: the feature is [on]; [set] switches it. Its foldout shows while on. */
private class BonePart(val label: String, val on: Boolean, val set: (Boolean) -> Unit)

/** The rig's bones: color, name (editable), values, name shown on the preview; tap = select. */
@Composable
private fun ColumnScope.BoneList(ui: EditorUi, vm: EditorViewModel, el: com.subspace.stickerlab.data.Element) {
    val rig = el.rig
    if (rig.bones.isEmpty()) Hint("Open Edit bones and tap the picture to place joints: each new joint is joined to the selected one by a bone.")
    rig.bones.forEachIndexed { i, b ->
        val sel = ui.selectedBone == b.id
        Row(
            Modifier.fillMaxWidth().padding(vertical = 2.dp).height(36.dp).clip(RoundedCornerShape(10.dp))
                .background(if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .clickable { vm.selectBone(el.id, if (sel) null else b.id) }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(rig.colorOf(b.id))).border(1.dp, Color.Black.copy(alpha = 0.3f), CircleShape))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (b.name.isEmpty()) Text("Bone ${i + 1}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                BasicTextField(
                    b.name, { v -> vm.setBoneName(el.id, b.id, v, live = true) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) vm.commit() }
                        .typeAboveKeyboard("Bone name", b.name, { v -> vm.setBoneName(el.id, b.id, v, live = true) }, onDone = vm::commit),
                )
            }
            Text("%.0f / %.0f / %.0f / %.0f".format(b.stiffness * 100, b.spring * 100, b.stretch * 100, b.squishNow * 100), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MiniButton(
                if (b.showName) Icons.Filled.Label else Icons.Filled.LabelOff,
                if (b.showName) "Name shown on the preview when selected" else "Show the name on the preview when selected",
                tint = if (b.showName) MaterialTheme.colorScheme.primary else Color.Unspecified,
            ) { vm.setBoneShowName(el.id, b.id, !b.showName) }
        }
    }
    if (rig.bones.isNotEmpty()) Hint("Values: stiffness / springiness / stretch / squish (%). Tap a bone to select it; elements can hang on a bone (Layers › show bones, drop onto a bone).")
}
