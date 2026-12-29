package com.subspace.stickerlab.ui.editor

import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.automirrored.filled.Input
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
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Drivers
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
    ClipKind.VALUE_CURVE -> e.driver?.let { "${it.points.size} joints · ${it.shape.label} · ${it.repeats}×" } ?: ""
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
 * The property panel (a HoverPanel) of the value, effect, motion… at [path]. By what it is of, it is called
 * [VarPropertyPanel], [EffectPropertyPanel], [MotionPropertyPanel], [ParticlePropertyPanel] or [AnchorPropertyPanel]; they share
 * [PropertyPanelContent]. (Its small floating variant for an effect is the [EffectPropertyPopup], for a motion the [MotionPropertyPopup], for a node the [NodePropertyPopup].)
 */
@Composable
fun PropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) = when (Props.type(path)) {
    Props.Type.EFFECT -> EffectPropertyPanel(path, ui, vm, slots, onClose)
    Props.Type.MOTION -> MotionPropertyPanel(path, ui, vm, slots, onClose)
    Props.Type.PARTICLES -> ParticlePropertyPanel(path, ui, vm, slots, onClose)
    Props.Type.ANCHOR -> AnchorPropertyPanel(path, ui, vm, slots, onClose)
    else -> VarPropertyPanel(path, ui, vm, slots, onClose)
}

/** Of one value (a number, color, text or picture): tap the value. */
@Composable
private fun VarPropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) =
    PropertyPanelContent(path, ui, vm, slots, onClose)

/** Of one effect, or of an element's whole list of them: the ⋮ on its bar. */
@Composable
private fun EffectPropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) =
    PropertyPanelContent(path, ui, vm, slots, onClose)

/** Of one motion, or of all of an element's. */
@Composable
private fun MotionPropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) =
    PropertyPanelContent(path, ui, vm, slots, onClose)

/** Of a particle system's settings. */
@Composable
private fun ParticlePropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) =
    PropertyPanelContent(path, ui, vm, slots, onClose)

/** Of an anchor. */
@Composable
private fun AnchorPropertyPanel(path: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, onClose: () -> Unit) =
    PropertyPanelContent(path, ui, vm, slots, onClose)

/**
 * What every property panel holds: copy the value at [path] into its clipboard slot, paste from the slot
 * (overwrite or, for effects, add as new), link it to a copied value (live, with curve,
 * factor and offset at the target), edit / copy / remove its link, and see what it drives.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PropertyPanelContent(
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
    // a number typed in: any value, also past the slider's range
    if (type == Props.Type.NUMBER) Props.number(doc, path)?.let { now -> ValueRow(path, now, Props.spec(doc, path), vm) }
    // copy, and the switches of what else this value has: a curve over time, a global value, its own slider range
    val drivable = Drivers.drivable(doc, path)
    val driver = Drivers.of(doc, path)
    val canInput = type in Props.INPUT_TYPES
    val field = doc.globals.firstOrNull { it.path == path }
    val spec = Props.spec(doc, path)
    val ranged = type == Props.Type.NUMBER && spec != null && (spec.kind == ParamKind.FLOAT || spec.kind == ParamKind.INT)
    val range = doc.ranges.lastOrNull { it.path == path }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        // an effect's actions in the colors the nodes' menus use ([ACT_COPY]…)
        FilledTonalButton(
            onClick = { vm.copy(path) }, modifier = Modifier.height(34.dp),
            colors = if (type != Props.Type.EFFECT) androidx.compose.material3.ButtonDefaults.filledTonalButtonColors()
            else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = ACT_COPY.copy(alpha = 0.14f), contentColor = ACT_COPY),
        ) {
            Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy", fontSize = 12.sp)
        }
        if (drivable) FilterChip(
            driver != null && driver.mode != com.subspace.stickerlab.data.DriveMode.RANDOM, {
                val add = driver == null || driver.mode == com.subspace.stickerlab.data.DriveMode.RANDOM
                vm.setDriver(path, add)
                if (add) com.subspace.stickerlab.ui.common.Folds.set("pp/curve", true)
            },
            label = { Text("∿ Curve", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
        )
        // random: over the loop, or (a particle setting that can be) for every particle its own
        val pk = path.split('/').let { p -> p.getOrNull(3)?.takeIf { p.size == 4 && p[2] == "p" && it in com.subspace.stickerlab.data.ParticleSpecs.RANDOM_FIELDS } }
        val pel = pk?.let { doc.element(Props.elementOf(path)) }
        if (drivable) {
            val on = if (pel != null) com.subspace.stickerlab.data.ParticleSpecs.randomField(pel, pk!!) != null else driver?.mode == com.subspace.stickerlab.data.DriveMode.RANDOM
            FilterChip(
                on, {
                    if (pel != null) vm.edit { d -> d.updateElement(pel.id) { com.subspace.stickerlab.data.ParticleSpecs.setRandom(it, pk!!, !on) } }
                    else { vm.setRandom(path, !on); if (!on) com.subspace.stickerlab.ui.common.Folds.set("pp/curve", true) }
                },
                label = { Text(if (pel != null) "Random per particle" else "Random", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
                leadingIcon = { Icon(Icons.Filled.Casino, null, Modifier.size(16.dp)) },
            )
        }
        if (canInput) FilterChip(
            field != null, {
                vm.toggleGlobal(path)
                if (field == null) com.subspace.stickerlab.ui.common.Folds.set("pp/input", true)
            },
            label = { Text("Global", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
            leadingIcon = { Icon(Icons.Filled.Public, "Global: also in Library › Globals", Modifier.size(16.dp)) },
        )
        // a value of a Node effect's node: also one of the effect's own settings (the Effects tab, under Edit nodes)
        nodeExposable(doc, path)?.let { (elId, modId, key) ->
            val on = doc.element(elId)?.mod(modId)?.graph?.exposed?.contains(key) == true
            FilterChip(
                on, { vm.toggleNodeExposed(elId, modId, key) },
                label = { Text("Input", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Input, "Input: a setting of the effect, also in the Effects tab", Modifier.size(16.dp)) },
            )
        }
        if (ranged) FilterChip(
            range != null, {
                if (range != null) vm.setFieldRange(path, null, null)
                else { vm.setFieldRange(path, spec!!.min, spec.max); com.subspace.stickerlab.ui.common.Folds.set("pp/range", true) }
            },
            label = { Text("↔ Range", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
        )
        if (ranged) FilterChip(
            path in doc.freeSlides || com.subspace.stickerlab.data.Variables.boundTo(doc, path)?.free == true, { vm.toggleFreeSlide(path) },
            label = { Text("⇢ Free slide", fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
        )
        // an effect or a motion: a favorite of the add menus (starred there)
        val favorite = when {
            path.split('/').size != 4 -> null
            type == Props.Type.EFFECT -> doc.element(Props.elementOf(path))?.mod(path.substringAfterLast('/'))?.let { com.subspace.stickerlab.data.Favorites.of(it) }
            type == Props.Type.MOTION -> com.subspace.stickerlab.data.Favorites.motion(path.substringAfterLast('/'))
            else -> null
        }
        if (favorite != null) {
            val on = favorite in LocalFavorites.current
            IconAction(
                NodeAction(if (on) "Remove from the favorites" else "Add to the favorites", if (on) Icons.Filled.Star else Icons.Filled.StarBorder, FavoriteGold) {},
                Modifier.width(48.dp).height(34.dp),
            ) { vm.toggleFavorite(favorite) }
        }
        if (type == Props.Type.EFFECT) {
            val elId = Props.elementOf(path) ?: ""
            // the whole list (`e/<id>/x`) or one effect
            val all = path.split('/').size == 3
            val modId = path.substringAfterLast('/')
            val iconSize = Modifier.width(48.dp).height(34.dp)
            if (!all) IconAction(NodeAction("Duplicate", Icons.Filled.LibraryAdd, ACT_COPY) {}, iconSize) { vm.select(elId); vm.duplicateMod(modId) }
            // into an FX Bundle under the element (not for a bundle's own effects or the camera's)
            val owner = doc.element(elId)
            if (owner != null && owner.kind != com.subspace.stickerlab.data.ElementKind.FX_BUNDLE && owner.id != com.subspace.stickerlab.data.AnimDoc.CAMERA_ID) {
                IconAction(NodeAction(if (all) "Pack all" else "Pack", Icons.Filled.Inventory2, GROUP_COLOR) {}, iconSize) { vm.packMods(elId, if (all) null else listOf(modId)); onClose() }
            }
            if (!all) TextButton(onClick = { vm.select(elId); vm.deleteMod(modId); onClose() }, modifier = Modifier.height(34.dp), colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = ACT_DELETE)) {
                Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)); Text(" Delete", fontSize = 12.sp)
            }
        }
    }
    // one effect: its variant, and saving it as one
    if (type == Props.Type.EFFECT && path.split('/').size == 4) {
        val elId = Props.elementOf(path) ?: ""
        doc.element(elId)?.mod(path.substringAfterLast('/'))?.takeIf { it.type != com.subspace.stickerlab.data.EffectType.NODE_FX }
            ?.let { m -> VariantRow(vm, m) { v -> vm.applyVariant(elId, m.id, v) } }
    }
    // which buttons and sliders the bars show: the effects' and the motions' each their own
    // (the effects': only in the ⋮ of the whole list, not in each effect's menu)
    if (type == Props.Type.EFFECT && path.split('/').size == 3 || type == Props.Type.MOTION) BarItems(type == Props.Type.EFFECT, vm)
    // the global value: which variable it follows
    if (field != null) Foldout("pp/input", "Global", Icons.Filled.Public) {
        GlobalBindingSection(path, doc, vm)
    }
    // the slider's own range (wherever this value is shown as a slider)
    if (range != null && spec != null) Foldout("pp/range", "Slider range ↔", Icons.Filled.SwapHoriz) {
        RangeRow(range.min, range.max, spec.kind == ParamKind.INT) { mn, mx -> vm.setFieldRange(path, mn, mx) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(
                "Usual range: " + (spec.format ?: "%.2f").format(spec.min) + " … " + (spec.format ?: "%.2f").format(spec.max) +
                    ". The slider runs over your range instead; the value itself is not cut to it.",
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.setFieldRange(path, null, null) }, colors = DangerText()) { Text("Remove", fontSize = 12.sp) }
        }
    }
    // paste / link from the slot
    val entries = slot?.let { slots[it] }.orEmpty()
    if (slot != null) Foldout("pp/clipboard", "Clipboard: ${slot.label}" + if (entries.isEmpty()) " (empty)" else " (${entries.size})", Icons.Filled.ContentPaste) {
        if (entries.isEmpty()) Hint("Empty: copy a ${slot.label.lowercase().trimEnd('s')} first (tap a value, then Copy).")
        entries.forEach { e ->
            ClipboardRow(e, path, doc, vm)
        }
    }
    // a curve over time
    if (driver != null) Foldout("pp/curve", (if (driver.mode == com.subspace.stickerlab.data.DriveMode.RANDOM) "Random over time" else "Curve over time ∿") + if (driver.on) "" else " (off)", Icons.Filled.Timeline) {
        DriverSection(path, doc, vm)
    }
    // links
    SectionDivider()
    val incoming = Links.into(doc, path)
    // a linked element's setting kept its own: can follow the source again
    val linkedOwner = doc.element(Props.elementOf(path))?.takeIf { e -> e.linkedTo != null && doc.element(e.linkedTo) != null }
    val keptOwn = incoming == null && linkedOwner != null && com.subspace.stickerlab.data.LinkedElements.rel(path)?.let {
        it.substringBefore('/') != "t" && com.subspace.stickerlab.data.LinkedElements.isUnlinked(linkedOwner, it)
    } == true
    if (incoming != null && incoming.id.startsWith(Links.ELEMENT_LINK)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Link, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(6.dp))
            Text(
                "Linked element: follows " + Props.label(doc, incoming.source), Modifier.weight(1f), fontSize = 12.sp,
                fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.tertiary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = { vm.unlinkSetting(path) }, colors = DangerText()) {
                Icon(Icons.Filled.LinkOff, null, Modifier.size(16.dp)); Text(" Unlink", fontSize = 12.sp)
            }
        }
        Hint("Unlink keeps this setting its own; everything else still follows the source.")
    } else if (incoming != null) {
        LinkEditor(incoming, doc, vm, direct = incoming.target == path)
    } else if (keptOwn) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Own value (linked element: not following ${linkedOwner!!.let { doc.element(it.linkedTo) }?.name ?: "its source"})",
                Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { vm.relinkSetting(path) }) {
                Icon(Icons.Filled.Link, null, Modifier.size(16.dp)); Text(" Relink", fontSize = 12.sp)
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Not linked", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.subspace.stickerlab.ui.common.InfoButton(LINK_INFO)
        }
    }
    val outgoing = Links.from(doc, path)
    if (outgoing.isNotEmpty()) {
        Text("Drives ${outgoing.size}:", fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        outgoing.forEach { l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("→ " + Props.label(doc, l.target), Modifier.weight(1f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MiniButton(Icons.Filled.LinkOff, "Remove link", tint = DANGER) { vm.removeLink(l.id) }
            }
        }
    }
    val linkSlot = slots[ClipKind.LINK].orEmpty().filter { s -> s.link.let { l -> l != null && Links.compatible(l.source, path) } }
    if (linkSlot.isNotEmpty()) Foldout("pp/cliplinks", "Clipboard: links (${linkSlot.size})", Icons.Filled.Link) {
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
    if (incoming != null) Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        com.subspace.stickerlab.ui.common.InfoButton(LINK_INFO)
    }
}

/** One entry of the clipboard that fits the value, effect… at [path]: pasted there, added as new (effects) or linked to. */
@Composable
internal fun ClipboardRow(e: ClipEntry, path: String, doc: AnimDoc, vm: EditorViewModel) {
    val type = Props.type(path)
    // one effect's menu: a copy of another kind of effect (or of several) does not fit it: grayed out, only added as new
    val here = if (type == Props.Type.EFFECT && path.split('/').size == 4) doc.element(Props.elementOf(path))?.mod(path.substringAfterLast('/'))?.type else null
    val fits = here == null || e.mods?.singleOrNull()?.type == here
    val canLink = fits && e.sourcePath.isNotEmpty() && e.sourcePath != path && Props.exists(doc, e.sourcePath) &&
        Links.compatible(e.sourcePath, path)
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).alpha(if (fits) 1f else 0.38f)) {
            Text(e.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(preview(e), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (type == Props.Type.EFFECT) {
            MiniButton(Icons.Filled.LibraryAdd, "Add as new effect", tint = ACT_COPY) { vm.pasteEffectsAsNew(e, Props.elementOf(path) ?: return@MiniButton) }
        }
        val pasteLabel = when {
            type != Props.Type.EFFECT -> "Paste"
            path.split('/').size == 3 -> "Replace all effects"
            else -> "Overwrite this effect"
        }
        val fxTint = { c: Color -> if (type == Props.Type.EFFECT) c else Color.Unspecified }
        MiniButton(Icons.Filled.ContentPaste, pasteLabel, enabled = fits, tint = fxTint(ACT_COPY)) { vm.paste(e, path) }
        MiniButton(Icons.Filled.Link, "Link to it (live)", enabled = canLink, tint = fxTint(ACT_LINK)) { vm.linkFrom(e, path) }
    }
}

/** The icon and color [i] has on an effect's bar (no color of its own: unspecified). */
@Composable
private fun barLook(i: com.subspace.stickerlab.data.FxBarItem): Pair<ImageVector, Color> = when (i) {
    com.subspace.stickerlab.data.FxBarItem.COLOR -> Icons.Filled.Palette to Color.Unspecified
    com.subspace.stickerlab.data.FxBarItem.BLEND -> Icons.Filled.Layers to MaterialTheme.colorScheme.primary
    com.subspace.stickerlab.data.FxBarItem.OPACITY -> Icons.Filled.Opacity to Color.Unspecified
    com.subspace.stickerlab.data.FxBarItem.SWITCH -> Icons.Filled.ToggleOn to MaterialTheme.colorScheme.primary
    com.subspace.stickerlab.data.FxBarItem.ADD -> com.subspace.stickerlab.ui.common.AppIcons.AddUnder to MaterialTheme.colorScheme.primary
    com.subspace.stickerlab.data.FxBarItem.COPY -> Icons.Filled.ContentCopy to ACT_COPY
    com.subspace.stickerlab.data.FxBarItem.PASTE -> Icons.Filled.ContentPaste to ACT_COPY
    com.subspace.stickerlab.data.FxBarItem.LINK -> Icons.Filled.Link to ACT_LINK
    com.subspace.stickerlab.data.FxBarItem.ARROWS -> Icons.Filled.SwapVert to Color.Unspecified
    com.subspace.stickerlab.data.FxBarItem.CAMERA_STATIC -> Icons.Filled.Videocam to Color.Unspecified
    com.subspace.stickerlab.data.FxBarItem.NODES -> Icons.Filled.AccountTree to CODE_ORANGE
    com.subspace.stickerlab.data.FxBarItem.FRAMES -> Icons.Filled.Movie to Color.Unspecified
}

/** The same for a motion's bar. */
@Composable
private fun barLook(i: com.subspace.stickerlab.data.MotionBarItem): Pair<ImageVector, Color> = when (i) {
    com.subspace.stickerlab.data.MotionBarItem.AMOUNT -> Icons.Filled.LinearScale to Color.Unspecified
    com.subspace.stickerlab.data.MotionBarItem.BLEND -> Icons.Filled.Layers to MaterialTheme.colorScheme.primary
    com.subspace.stickerlab.data.MotionBarItem.ARROWS -> Icons.Filled.SwapVert to Color.Unspecified
    com.subspace.stickerlab.data.MotionBarItem.SWITCH -> Icons.Filled.ToggleOn to MaterialTheme.colorScheme.primary
    com.subspace.stickerlab.data.MotionBarItem.DELETE -> Icons.Filled.Delete to Color.Unspecified
    com.subspace.stickerlab.data.MotionBarItem.FRAMES -> Icons.Filled.Movie to Color.Unspecified
}

/** Chips for what every effect's ([fx]) or motion's bar shows; the name and the menu always stay. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarItems(fx: Boolean, vm: EditorViewModel) {
    val prefs = vm.appPrefs.settings.collectAsState().value
    Foldout(if (fx) "pp/fxbar" else "pp/mobar", if (fx) "Shown on the effect bars" else "Shown on the motion bars", Icons.Filled.Tune, defaultOpen = false) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            @Composable
            fun chip(label: String, look: Pair<ImageVector, Color>, on: Boolean, toggle: () -> Unit) {
                val ink = look.second.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant }
                FilterChip(
                    on, toggle, label = { Text((if (on) "✓ " else "") + label, fontSize = 12.sp) }, modifier = Modifier.height(34.dp),
                    leadingIcon = { Icon(look.first, null, Modifier.size(16.dp), tint = ink.copy(alpha = if (on) 1f else 0.6f)) },
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(selectedContainerColor = ink.copy(alpha = 0.2f), selectedLabelColor = MaterialTheme.colorScheme.onSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ink.copy(alpha = if (on) 0.8f else 0.3f)),
                )
            }
            if (fx) com.subspace.stickerlab.data.FxBarItem.entries.forEach { i -> chip(i.label, barLook(i), prefs.shows(i)) { vm.appPrefs.update { it.toggled(i) } } }
            else com.subspace.stickerlab.data.MotionBarItem.entries.forEach { i -> chip(i.label, barLook(i), prefs.shows(i)) { vm.appPrefs.update { it.toggled(i) } } }
        }
        Hint(
            if (fx) "For all effects. Colors: the effect's colors as stripes. Camera static: the camera does not move the effect. A hidden blend mode, opacity or on / off moves into the effect's Mixing settings."
            else "For all motions. Amount: the motion's main setting as a small slider.",
        )
    }
}

private const val LINK_INFO = "Copy puts the value into its own clipboard slot (numbers, colors, texts, anchors, effects, motion, " +
    "particles and links each have one). Link = this value follows the copied one live."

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
        MiniButton(Icons.Filled.LinkOff, "Remove link", tint = DANGER) { vm.removeLink(l.id) }
    }
    CompactToggle("Link active", l.enabled) { v -> vm.updateLink(l.id) { it.copy(enabled = v) } }
    when (l.kind) {
        LinkKind.VALUE -> {
            Text("Curve", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            com.subspace.stickerlab.ui.common.ChoiceBar(LinkCurve.entries.toList(), { it == l.curve }, { it.label }) { c -> vm.updateLink(l.id) { it.copy(curve = c) } }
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

/**
 * The number at [path] typed in, not held to the slider: any value goes (past the usual range
 * too, at your own risk). Below it the recommended range of [spec] and a reset to its default.
 */
@Composable
private fun ValueRow(path: String, now: Float, spec: com.subspace.stickerlab.data.ParamSpec?, vm: EditorViewModel) {
    val int = spec?.kind == ParamKind.INT
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        NumberBox("Value", now, int, Modifier.weight(1f)) { vm.setNumber(path, it) }
        if (spec != null) {
            Spacer(Modifier.width(6.dp))
            TextButton(onClick = { vm.setNumber(path, spec.default) }, enabled = now != spec.default) { Text("Reset", fontSize = 12.sp) }
        }
    }
    if (spec != null) {
        val f = spec.format ?: if (int) "%.0f" else "%.2f"
        val out = now < spec.min || now > spec.max
        Text(
            "Recommended: " + f.format(spec.min) + " … " + f.format(spec.max) + " · default " + f.format(spec.default) +
                if (out) " · past the recommended range" else "",
            fontSize = 11.sp,
            color = if (out) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )
    }
}
