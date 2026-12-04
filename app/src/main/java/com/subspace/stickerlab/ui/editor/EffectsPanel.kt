package com.subspace.stickerlab.ui.editor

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.VisualMod
import com.subspace.stickerlab.ui.common.ColorRow
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.Tracks

/**
 * The visual effects of the selected element: a stack of modifiers (any kind, several of a
 * kind), applied top to bottom. Each has on / off, order, blend mode, opacity, "only on the
 * shape", its values, colors, text and anchor, and a popup to copy / paste / link it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsPanel(
    ui: EditorUi,
    vm: EditorViewModel,
    effectSlot: List<ClipEntry>,
    onAdd: () -> Unit,
    onColor: ColorOpener,
    onPlace: (Placing) -> Unit,
) {
    val el = ui.selected ?: return NoElement()
    if (!el.kind.draws && el.kind != ElementKind.FX_BUNDLE) { Hint("${el.kind.label}s hold no picture: add effects to the elements inside, or put an FX Bundle in it."); return }
    if (el.kind == ElementKind.FX_BUNDLE) Hint("These effects are added to every element the bundle reaches (${el.bundle.target.label.lowercase()}, see Element tab).")
    val host = LocalPropHost.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${el.name}: ${el.mods.size} effects", Modifier.weight(1f).padding(start = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        MiniButton(Icons.Filled.ContentCopy, "Copy all effects", enabled = el.mods.isNotEmpty()) { vm.copyAllEffects(el.id) }
        val latest = effectSlot.firstOrNull()
        MiniButton(Icons.Filled.ContentPaste, "Paste effects as new", enabled = latest != null) { latest?.let { vm.pasteEffectsAsNew(it, el.id) } }
        FilledTonalButton(onClick = onAdd, modifier = Modifier.height(32.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Effect", fontSize = 12.sp)
        }
    }
    if (el.mods.isEmpty()) {
        Hint(
            "No effects yet. Effects are modifiers: add as many as you like (also several of one kind), " +
                "change their order and blend mode. Copy them to other elements with ⋮ or the copy button.",
        )
    }
    el.mods.forEachIndexed { i, m ->
        ModCard(m, i, el.mods.size, el.id, el.kind == ElementKind.PARTICLES, ui, vm, onColor, onPlace, onMenu = { host?.open(Props.mod(el.id, m.id)) })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModCard(
    m: VisualMod,
    index: Int,
    count: Int,
    elId: String,
    particles: Boolean,
    ui: EditorUi,
    vm: EditorViewModel,
    onColor: ColorOpener,
    onPlace: (Placing) -> Unit,
    onMenu: () -> Unit,
) {
    var open by rememberSaveable(m.id) { mutableStateOf(index == count - 1) }
    val spec = m.spec
    val set: (VisualMod, Boolean) -> Unit = { nm, live -> vm.editSel(live) { it.updateMod(m.id) { nm } } }
    val linked = Links.into(ui.doc, Props.mod(elId, m.id)) != null
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (m.on) 0.55f else 0.25f))
            .border(1.dp, if (linked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, null,
                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).clickable { open = !open },
            )
            Text(
                "${index + 1}. ${m.title}" + if (linked) " ⛓" else "",
                Modifier.weight(1f).clickable { open = !open }, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (m.on) null else TextDecoration.LineThrough,
                color = if (linked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            )
            Text(m.blend.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MiniButton(Icons.Filled.ArrowUpward, "Earlier", enabled = index > 0) { vm.moveMod(m.id, up = true) }
            MiniButton(Icons.Filled.ArrowDownward, "Later", enabled = index < count - 1) { vm.moveMod(m.id, up = false) }
            MiniButton(Icons.Filled.MoreVert, "Copy / paste / link / delete", onClick = onMenu)
            Switch(m.on, { set(m.copy(on = it), false) }, Modifier.scale(0.65f))
        }
        if (!open) return@Column
        if (spec.description.isNotEmpty()) Hint(spec.description)
        // how it is combined
        Text("Blend", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ModBlend.entries.forEach { b ->
                FilterChip(b == m.blend, { set(m.copy(blend = b), false) }, label = { Text(b.label, fontSize = 10.sp) }, modifier = Modifier.height(26.dp))
            }
        }
        CompactSlider(
            "Opacity", m.opacity, 0f..1f, 1f, { v -> set(m.copy(opacity = v), true) }, vm::commit,
            icon = Icons.Filled.Opacity, track = Tracks.Overlay, propPath = Props.modParam(elId, m.id, "@opacity"),
        )
        CompactToggle("Only on the element's shape", m.clip) { v -> set(m.copy(clip = v), false) }
        if (particles) {
            Text("Works on", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ModSpace.entries.forEach { sp ->
                    FilterChip(sp == m.space, { set(m.copy(space = sp), false) }, label = { Text(sp.label, fontSize = 11.sp) }, modifier = Modifier.height(26.dp))
                }
            }
        }
        spec.params.forEach { p ->
            val path = Props.modParam(elId, m.id, p.key)
            ParamControl(p, m.p(p.key), { v -> set(m.copy(params = m.params + (p.key to v)), true) }, vm::commit, path)
        }
        spec.colors.forEach { cs ->
            val path = Props.modColor(elId, m.id, cs.key)
            ColorRow(
                cs.label, m.c(cs.key), PATTERN_COLORS,
                onPick = { v -> set(m.copy(colors = m.colors + (cs.key to v)), false) },
                onCustom = { onColor("${m.title}: ${cs.label}", path, PATTERN_COLORS) }, propPath = path,
            )
        }
        if (spec.text != null) {
            val host = LocalPropHost.current
            val textPath = Props.modText(elId, m.id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    m.text, { set(m.copy(text = it), true) }, label = { Text("Text (new line = ↵)") },
                    modifier = Modifier.weight(1f), textStyle = MaterialTheme.typography.bodyMedium,
                )
                if (host != null) MiniButton(Icons.Filled.MoreVert, "Copy / paste / link the text") { host.open(textPath) }
            }
        }
        if (spec.anchorLabel != null) {
            val path = Props.modAnchor(elId, m.id)
            AnchorRow(
                spec.anchorLabel.take(8), m.anchor, if (ui.doc.element(elId)?.pivot?.on == true) "element anchor" else "element center", ui.doc.anchors, path,
                onChange = { r -> set(m.copy(anchor = r), false) },
                onPlace = { onPlace(Placing(Placing.Kind.EFFECT_ANCHOR, path, "${m.title}: ${spec.anchorLabel}")) },
                onNewAnchor = {
                    val id = vm.addAnchor("${m.title} ${spec.anchorLabel}", scene = false)
                    vm.edit { d -> Props.setAnchorRef(d, path, m.anchor.copy(mode = AnchorMode.NAMED, anchorId = id)) }
                },
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Grid of effect types to add, by group. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEffectGrid(onPick: (ModType) -> Unit) {
    ModSpecs.byGroup().forEach { (g: ModGroup, specs) ->
        Text(g.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            specs.forEach { s ->
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable { onPick(s.type) }.padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(4.dp))
                        Text(s.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
    }
}
