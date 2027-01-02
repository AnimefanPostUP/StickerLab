package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.setValue
import com.subspace.stickerlab.ui.common.toggleMark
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
import com.subspace.stickerlab.ui.common.CompactToggle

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
                            modifier = Modifier.height(28.dp).toggleMark(placing),
                        )
                        MiniButton(Icons.Filled.Delete, "Remove this field") { if (placing) vm.startPlacing(null); vm.removeForceField(el.id, f.id) }
                        Switch(f.on, { v -> set(false) { it.copy(on = v) } }, Modifier.scale(0.65f))
                    }
                    ChoiceBar((0 until ForceFields.KINDS.size).toList(), { f.kind == it }, { ForceFields.KINDS[it] }) { k -> set(false) { it.copy(kind = k) } }
                    Text(ForceFields.KIND_HINTS.getOrElse(f.kind) { "" }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                    CompactSlider("Strength", f.strength, -1f..1f, 0.5f, { v -> set(true) { it.copy(strength = v) } }, vm::commit, "%+.2f", track = lying(SliderPic.FIELD), propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "strength"))
                    CompactSlider("Reach", f.radius, 0.05f..1.5f, 0.4f, { v -> set(true) { it.copy(radius = v) } }, vm::commit, "%.2f", track = lying(SliderPic.SIZE), propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "radius"))
                    CompactSlider("X", f.x, -0.75f..0.75f, 0f, { v -> set(true) { it.copy(x = v) } }, vm::commit, "%+.2f", track = com.subspace.stickerlab.ui.common.Tracks.Width, propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "x"))
                    CompactSlider("Y", f.y, -0.75f..0.75f, 0f, { v -> set(true) { it.copy(y = v) } }, vm::commit, "%+.2f", track = com.subspace.stickerlab.ui.common.LabTracks.Height, propPath = com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "y"))
                    if (f.kind == ForceFields.WIND) com.subspace.stickerlab.ui.common.DirectionDial("Direction", f.angle, -180f..180f, 0f, { v -> set(true) { it.copy(angle = v) } }, vm::commit, "%.0f°", com.subspace.stickerlab.data.Props.forceField(el.id, f.id, "angle"))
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

/** A Force field element ([com.subspace.stickerlab.data.ElementKind.FORCE_FIELD]): what it reaches, and its fields. */
@Composable
fun ColumnScope.FieldElementSection(el: Element, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel) {
    CompactToggle("Only what is inside its parent (off: the whole scene)", el.fieldLocal) { v -> vm.editSel { it.copy(fieldLocal = v) } }
    AffectsBar(el, vm)
    Reached(el, doc, "It moves", com.subspace.stickerlab.anim.SceneFields::reaching)
    ForceFieldSection(el, vm, "of this element act on the scene's particles and bones")
}

/** What a Force field or Collider element acts on. */
@Composable
private fun ColumnScope.AffectsBar(el: Element, vm: EditorViewModel) {
    val names = com.subspace.stickerlab.data.Affects.LABELS
    Text("Acts on", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
    ChoiceBar(names.indices.toList(), { el.affects == it }, { names[it] }) { k -> vm.editSel { it.copy(affects = k) } }
}

/** Which systems of the scene [el] reaches ([by] = what reaches one). */
@Composable
private fun ColumnScope.Reached(el: Element, doc: com.subspace.stickerlab.data.AnimDoc, does: String, by: (com.subspace.stickerlab.data.AnimDoc, Element) -> List<Element>) {
    val hit = doc.elements.filter { el in by(doc, it) }
    val (systems, boned) = hit.partition { it.kind == com.subspace.stickerlab.data.ElementKind.PARTICLES }
    fun names(l: List<Element>, pull: (Element) -> Float) = l.joinToString(", ") { p -> p.name.ifBlank { "unnamed" } + pull(p).let { if (it != 1f && el.kind == com.subspace.stickerlab.data.ElementKind.FORCE_FIELD) " (×%.2f)".format(it) else "" } }
    Hint(
        when {
            !el.visible -> "Hidden: it does nothing."
            hit.isEmpty() -> "It reaches nothing yet: add " + (when (el.affects) { 0 -> "a particle system"; 1 -> "an element with bones (Bones switched on)"; else -> "a particle system, or an element with bones (Bones switched on)" }) + "."
            else -> "$does " + listOfNotNull(
                systems.takeIf { it.isNotEmpty() }?.let { l -> "the particles of " + names(l) { it.particle("fieldPull") } },
                boned.takeIf { it.isNotEmpty() }?.let { l -> "the bones of " + names(l) { e -> e.mods.first { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND }.p("fieldPull") } },
            ).joinToString(" and ") + "."
        },
    )
}

/** A Collider element ([com.subspace.stickerlab.data.ElementKind.COLLIDER]): what meets it, its shape, and what happens at it. */
@Composable
fun ColumnScope.ColliderSection(el: Element, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel) {
    val c = el.collider
    fun set(live: Boolean, f: (com.subspace.stickerlab.data.ColliderSettings) -> com.subspace.stickerlab.data.ColliderSettings) = vm.editSel(live = live) { it.copy(collider = f(it.collider)) }
    @Composable fun number(key: String) {
        val p = com.subspace.stickerlab.data.ColliderSettings.SPECS.first { it.key == key }
        CompactSlider(p.label, c.value(key)!!, p.min..p.max, p.default, { v -> set(true) { it.with(key, v) } }, vm::commit, "%.2f", propPath = com.subspace.stickerlab.data.Props.collider(el.id, key))
    }
    val box = c.shape == com.subspace.stickerlab.data.ColliderSettings.BOX; val ground = c.shape == com.subspace.stickerlab.data.ColliderSettings.GROUND
    AffectsBar(el, vm)
    CompactToggle("Only what is inside its parent (off: the whole scene)", el.fieldLocal) { v -> vm.editSel { it.copy(fieldLocal = v) } }
    Reached(el, doc, "It stops", com.subspace.stickerlab.anim.SceneFields::colliders)
    val shapes = com.subspace.stickerlab.data.ColliderSettings.SHAPES
    Text("Shape", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
    ChoiceBar(shapes.indices.toList(), { c.shape == it }, { shapes[it] }) { k -> set(false) { it.copy(shape = k) } }
    if (!ground) number("width")
    if (box) { number("height"); number("round") }
    if (!ground) CompactToggle("Container (keeps things inside)", c.hollow) { v -> set(false) { it.copy(hollow = v) } }
    if (com.subspace.stickerlab.data.Affects.particles(el.affects)) {
        val contacts = com.subspace.stickerlab.data.ColliderSettings.CONTACTS
        Text("Particles", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
        ChoiceBar(contacts.indices.toList(), { c.contact == it }, { contacts[it] }) { k -> set(false) { it.copy(contact = k) } }
        if (c.contact == com.subspace.stickerlab.data.ColliderSettings.BOUNCE) { number("bounce"); number("friction") }
    }
    if (com.subspace.stickerlab.data.Affects.bones(el.affects)) {
        number("gap")
        Hint("Bones that would go into it are bent around it and swing back when they are free. It can move: animate it, or put it into an element.")
    }
}

/**
 * On a particle system or an element with bones ([el]): how much the hierarchy's force fields move it ([amount] = the slider),
 * and which ones reach it; a tap on one selects it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.SceneFieldList(el: Element, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel, amount: @Composable () -> Unit) {
    val offered = com.subspace.stickerlab.anim.SceneFields.offered(doc, el)
    val fields = com.subspace.stickerlab.anim.SceneFields.reaching(doc, el)
    amount()
    if (offered.isEmpty() && el.fieldsFrom.isEmpty()) {
        Hint("No Force field in the hierarchy reaches this. Add one with + › Force field: it moves the particles and bones of the scene, as its \"Acts on\" says.")
        return
    }
    FieldSource(el, doc, vm)
    Hint(if (fields.isEmpty()) "No Force field in there reaches this." else "1 = as they are, 0 = they are ignored here, below 0 = the other way round. Only these act on it:")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        fields.forEach { f ->
            FilterChip(
                false, { vm.select(f.id) }, label = { Text(f.name.ifBlank { "Force field" }, fontSize = 11.sp, maxLines = 1) },
                leadingIcon = { Icon(fieldIcon(f.forceFields.first().kind), null, Modifier.size(14.dp)) }, modifier = Modifier.height(28.dp),
            )
        }
    }
}

/** Which of the hierarchy's force fields act on [el]: all, or only those inside a folder or another element ([Element.fieldsFrom]). */
@Composable
private fun FieldSource(el: Element, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel) {
    var open by androidx.compose.runtime.remember(el.id) { androidx.compose.runtime.mutableStateOf(false) }
    val now = com.subspace.stickerlab.anim.SceneFields.from(doc, el)
    fun name(e: Element) = e.name.ifBlank { e.kind.label }
    fun words(e: Element) = if (e.kind == com.subspace.stickerlab.data.ElementKind.FORCE_FIELD) "Only ${name(e)}" else "Inside ${name(e)}"
    fun pick(id: String) { vm.editSel { it.copy(fieldsFrom = id) }; open = false }
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Fields from", fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
            PickBox(now?.let(::words) ?: "The whole scene", says = "Which force fields act on it") { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("The whole scene" + if (now == null) " ✓" else "", fontSize = 13.sp) }, onClick = { pick("") })
                com.subspace.stickerlab.anim.SceneFields.sources(doc, el).asReversed().forEach { e ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(words(e) + if (e.id == now?.id) " ✓" else "", fontSize = 13.sp) }, onClick = { pick(e.id) },
                        leadingIcon = { Icon(kindIcon(e.kind), null, Modifier.size(16.dp)) },
                    )
                }
            }
        }
    }
}

/** A particle system that still has fields of its own (older projects, some presets): they go on working, and can be made an element or taken away. */
@Composable
internal fun ColumnScope.OwnFields(el: Element, vm: EditorViewModel) {
    if (el.forceFields.isEmpty()) return
    val n = el.forceFields.size
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (n == 1) "1 field of its own" else "$n fields of its own", Modifier.weight(1f), fontSize = 12.sp)
        FilterChip(
            false, { vm.ownFieldsToHierarchy(el.id) }, label = { Text("Move to the hierarchy", fontSize = 11.sp) },
            leadingIcon = { Icon(fieldIcon(el.forceFields.first().kind), null, Modifier.size(14.dp)) }, modifier = Modifier.height(28.dp),
        )
        MiniButton(Icons.Filled.Delete, "Remove its own fields") { vm.edit { d -> d.updateElement(el.id) { it.copy(forceFields = emptyList()) } } }
    }
}
