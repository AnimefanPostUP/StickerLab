package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.LinkCurve
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.PropLink
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.ui.common.Tracks

/** The clipboard slot that fits a property path. */
fun slotFor(path: String): ClipKind? = when (Props.type(path)) {
    Props.Type.NUMBER -> ClipKind.NUMBER
    Props.Type.COLOR -> ClipKind.COLOR
    Props.Type.TEXT -> ClipKind.TEXT
    Props.Type.ANCHOR -> ClipKind.ANCHOR
    Props.Type.EFFECT -> ClipKind.EFFECT
    Props.Type.MOTION -> ClipKind.MOTION
    Props.Type.PARTICLES -> ClipKind.PARTICLES
    Props.Type.IMAGE -> null
    Props.Type.OTHER -> null
}

/** Short text of what an entry holds. */
private fun preview(e: ClipEntry): String = when (e.kind) {
    ClipKind.NUMBER -> "%.3f".format(e.number).trimEnd('0').trimEnd('.')
    ClipKind.COLOR -> "#%08X".format(e.color)
    ClipKind.TEXT -> "\"${e.text.take(24)}\""
    ClipKind.ANCHOR -> e.anchor?.name?.let { "⚓ $it" } ?: e.anchorRef?.mode?.label ?: ""
    ClipKind.EFFECT -> e.mods.joinToString { it.title }
    ClipKind.MOTION -> if (e.motion != null) "all motion" else e.fxName
    ClipKind.CURVE -> e.curve?.let { (it.presetName ?: "${it.points.size} joints") + if (it.perCycle) " · each cycle" else " · whole loop" } ?: ""
    ClipKind.PARTICLES -> "${e.particles.size} values"
    ClipKind.LINK -> e.link?.let { "${it.kind.label} · ${it.curve.label} · ×%.2f %+.2f".format(it.factor, it.offset) } ?: ""
}

private fun currentText(doc: AnimDoc, path: String): String = when (Props.type(path)) {
    Props.Type.NUMBER -> {
        val v = Props.number(doc, path)
        val spec = Props.spec(doc, path)
        if (v == null) "–" else (spec?.format ?: if (spec?.kind == ParamKind.INT) "%.0f" else "%.3f").format(v)
    }
    Props.Type.COLOR -> Props.color(doc, path)?.let { "#%08X".format(it) } ?: "–"
    Props.Type.TEXT -> Props.text(doc, path)?.let { "\"${it.take(40)}\"" } ?: "–"
    Props.Type.ANCHOR -> Props.anchorRef(doc, path)?.let { r -> if (r.mode.name == "NAMED") "⚓ " + (doc.anchor(r.anchorId)?.name ?: "?") else r.mode.label } ?: "–"
    else -> ""
}

/**
 * The property popup: copy the value at [path] into its clipboard slot, paste from the slot
 * (overwrite or, for effects, add as new), link it to a copied value (live, with curve,
 * factor and offset at the target), edit / copy / remove its link, and see what it drives.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyPopupContent(
    path: String,
    ui: EditorUi,
    vm: EditorViewModel,
    slots: Map<ClipKind, List<ClipEntry>>,
    onClose: () -> Unit,
) {
    val doc = ui.doc
    if (!Props.exists(doc, path)) { Hint("This value no longer exists."); return }
    val type = Props.type(path)
    val slot = slotFor(path)
    val cur = currentText(doc, path)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (type == Props.Type.COLOR) {
            Props.color(doc, path)?.let { c ->
                Box(Modifier.size(18.dp).background(Color(c), RoundedCornerShape(4.dp)).border(1.dp, Color.Gray, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(6.dp))
            }
        }
        if (cur.isNotEmpty()) Text("Now: $cur", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
    }
    // copy
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        FilledTonalButton(onClick = { vm.copy(path) }, modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy", fontSize = 12.sp)
        }
        if (type == Props.Type.EFFECT) {
            val elId = Props.elementOf(path) ?: ""
            val modId = path.substringAfterLast('/')
            TextButton(onClick = { vm.select(elId); vm.duplicateMod(modId) }) { Text("Duplicate", fontSize = 12.sp) }
            TextButton(onClick = { vm.select(elId); vm.deleteMod(modId); onClose() }) {
                Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)); Text(" Delete", fontSize = 12.sp)
            }
        }
    }
    if (type in Props.INPUT_TYPES) {
        CompactToggle("Input field (edit it in the Inputs tab) ✎", doc.inputs.any { it.path == path }) { vm.toggleInput(path) }
    }
    // paste / link from the slot
    val entries = slot?.let { slots[it] }.orEmpty()
    if (slot != null) {
        Text("Clipboard: ${slot.label}", fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
        if (entries.isEmpty()) Hint("Empty: copy a ${slot.label.lowercase().trimEnd('s')} first (tap a value, then Copy).")
        entries.forEach { e ->
            val canLink = e.sourcePath.isNotEmpty() && e.sourcePath != path && Props.exists(doc, e.sourcePath) &&
                Links.compatible(e.sourcePath, path)
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(preview(e), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (type == Props.Type.EFFECT) {
                    MiniButton(Icons.Filled.LibraryAdd, "Add as new effect") { vm.pasteEffectsAsNew(e, Props.elementOf(path) ?: return@MiniButton) }
                }
                MiniButton(Icons.Filled.ContentPaste, if (type == Props.Type.EFFECT) "Overwrite this effect" else "Paste") { vm.paste(e, path) }
                MiniButton(Icons.Filled.Link, "Link to it (live)", enabled = canLink) { vm.linkFrom(e, path) }
            }
        }
    }
    // a curve over time
    DriverSection(path, doc, vm)
    // links
    SectionDivider()
    val incoming = Links.into(doc, path)
    if (incoming != null) {
        LinkEditor(incoming, doc, vm, direct = incoming.target == path)
    } else {
        Text("Not linked", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val outgoing = Links.from(doc, path)
    if (outgoing.isNotEmpty()) {
        Text("Drives ${outgoing.size}:", fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        outgoing.forEach { l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("→ " + Props.label(doc, l.target), Modifier.weight(1f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MiniButton(Icons.Filled.LinkOff, "Remove link") { vm.removeLink(l.id) }
            }
        }
    }
    val linkSlot = slots[ClipKind.LINK].orEmpty().filter { it.link != null && Links.compatible(it.link.source, path) }
    if (linkSlot.isNotEmpty()) {
        Text("Clipboard: links (with their settings)", fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        linkSlot.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Props.label(doc, e.link!!.source) + " → here", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(preview(e), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                MiniButton(Icons.Filled.ContentPaste, "Paste link") { vm.paste(e, path) }
            }
        }
    }
    Hint(
        "Copy puts the value into its own clipboard slot (numbers, colors, texts, anchors, effects, motion, " +
            "particles and links each have one). Link = this value follows the copied one live.",
    )
}

/** Settings of the link that drives a value: curve, factor, offset, range, on / off; copy and remove. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkEditor(l: PropLink, doc: AnimDoc, vm: EditorViewModel, direct: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Link, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(6.dp))
        Text(
            (if (direct) "Follows " else "Part of a link from ") + Props.label(doc, l.source),
            Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.tertiary,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        MiniButton(Icons.Filled.ContentCopy, "Copy link with its settings") { vm.copyLink(l) }
        MiniButton(Icons.Filled.LinkOff, "Remove link") { vm.removeLink(l.id) }
    }
    CompactToggle("Link active", l.enabled) { v -> vm.updateLink(l.id) { it.copy(enabled = v) } }
    when (l.kind) {
        LinkKind.VALUE -> {
            Text("Curve", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LinkCurve.entries.forEach { c ->
                    FilterChip(c == l.curve, { vm.updateLink(l.id) { it.copy(curve = c) } }, label = { Text(c.label, fontSize = 10.sp) }, modifier = Modifier.height(26.dp))
                }
            }
            CompactToggle("Map to this value's range", l.remap) { v -> vm.updateLink(l.id) { it.copy(remap = v) } }
            val span = Props.spec(doc, l.target)?.span ?: 1f
            CompactSlider("Factor", l.factor, -4f..4f, 1f, { v -> vm.updateLink(l.id, live = true) { it.copy(factor = v) } }, vm::commit, track = LabTracks.Speed)
            CompactSlider("Offset", l.offset, -span..span, 0f, { v -> vm.updateLink(l.id, live = true) { it.copy(offset = v) } }, vm::commit, track = Tracks.Plain)
            Hint("Target = curve(source) × factor + offset. \"Up & down\" makes the target rise and fall over the source's range.")
        }
        LinkKind.EFFECT, LinkKind.MOTION -> CompactToggle(
            if (l.kind == LinkKind.EFFECT) "Also blend, opacity, anchor and area" else "Also the pivots (anchors)", l.withBlend,
        ) { v -> vm.updateLink(l.id) { it.copy(withBlend = v) } }
        else -> {}
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
}
