package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import com.subspace.stickerlab.ui.common.ChoiceBar
import com.subspace.stickerlab.ui.common.CompactSlider

/**
 * The force fields of [el] (Particles: what its particles fly through; Bones: what the floppy bones lean into): a list
 * of fields, each with its kind, place (sliders, or "Place" and tap / drag on the preview; cyan marks), reach, strength
 * and falloff. Several fields add up. [what] says what they act on, for the hint.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.ForceFieldSection(el: Element, vm: EditorViewModel, what: String) {
    val ui by vm.ui.collectAsState()
    Hint(
        "Force fields $what: pull them in, push them away, swirl them or blow them along. Fields sit at a place of the element " +
            "(from its center), turn and move with it, and add up. Cyan marks on the preview.",
    )
    el.forceFields.forEach { f ->
        key(f.id) {
            val set: (Boolean, (ForceField) -> ForceField) -> Unit = { live, g -> vm.updateForceField(el.id, f.id, live, g) }
            val placeId = "${el.id}/${f.id}"
            val placing = ui.placing?.kind == Placing.Kind.FIELD && ui.placing?.id == placeId
            OutlinedCard(
                Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ForceFields.KINDS.getOrElse(f.kind) { "Field" }, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        FilterChip(
                            placing, { if (placing) vm.startPlacing(null) else { vm.commit(); vm.startPlacing(Placing(Placing.Kind.FIELD, placeId, "Force field")) } },
                            label = { Text("Place", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.OpenWith, null, Modifier.size(14.dp)) },
                            modifier = Modifier.height(28.dp),
                        )
                        MiniButton(Icons.Filled.Delete, "Remove this field") { if (placing) vm.startPlacing(null); vm.removeForceField(el.id, f.id) }
                        Switch(f.on, { v -> set(false) { it.copy(on = v) } }, Modifier.scale(0.65f))
                    }
                    ChoiceBar((0 until ForceFields.KINDS.size).toList(), { f.kind == it }, { ForceFields.KINDS[it] }) { k -> set(false) { it.copy(kind = k) } }
                    Text(ForceFields.KIND_HINTS.getOrElse(f.kind) { "" }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                    CompactSlider("Strength", f.strength, -1f..1f, 0.5f, { v -> set(true) { it.copy(strength = v) } }, vm::commit, "%+.2f", propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "strength"))
                    CompactSlider("Reach", f.radius, 0.05f..1.5f, 0.4f, { v -> set(true) { it.copy(radius = v) } }, vm::commit, "%.2f", propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "radius"))
                    CompactSlider("X", f.x, -0.75f..0.75f, 0f, { v -> set(true) { it.copy(x = v) } }, vm::commit, "%+.2f", propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "x"))
                    CompactSlider("Y", f.y, -0.75f..0.75f, 0f, { v -> set(true) { it.copy(y = v) } }, vm::commit, "%+.2f", propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "y"))
                    if (f.kind == ForceFields.WIND) CompactSlider("Direction", f.angle, -180f..180f, 0f, { v -> set(true) { it.copy(angle = v) } }, vm::commit, "%.0f°", propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "angle"))
                    Text("Falloff", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                    ChoiceBar((0 until ForceFields.FALLOFFS.size).toList(), { f.falloff == it }, { ForceFields.FALLOFFS[it] }) { k -> set(false) { it.copy(falloff = k) } }
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
        ForceFields.KINDS.forEachIndexed { k, name ->
            FilterChip(
                false, { vm.addForceField(el.id, k) },
                label = { Text(name, fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(14.dp)) },
                modifier = Modifier.height(30.dp),
            )
        }
    }
    if (el.forceFields.isEmpty()) Hint("No fields yet: add one above.")
}
