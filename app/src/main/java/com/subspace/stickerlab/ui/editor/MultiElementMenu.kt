package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.EffectRef
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.SharedEffect
import com.subspace.stickerlab.data.SharedEffects
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.Tracks

/** What an EffectCard stands for while several elements are selected: an effect on [count] of [of] elements, [which] one of its kind; [onFilter] = to see each element's own. */
internal class SharedCard(val count: Int, val of: Int, val which: String, val onFilter: (() -> Unit)?, val onDelete: () -> Unit)

/** On how many elements an effect is: green when on all of them (nothing on a card that is just one element's). */
@Composable
internal fun SharedCount(c: SharedCard) = Box(Modifier.size(width = 26.dp, height = 28.dp), contentAlignment = Alignment.Center) {
    if (c.onFilter != null) CountBadge(c.count, c.of)
}

@Composable
private fun CountBadge(count: Int, of: Int) {
    val color = if (count == of) ADD_GREEN else MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        "$count", Modifier.clip(RoundedCornerShape(7.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = "On $count of $of elements" },
        fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = color,
    )
}

/** What an effect's Delete takes while several elements are selected: it and those that belong to it. */
internal fun sharedMembers(ui: EditorUi, vm: EditorViewModel, elId: String, modId: String): List<EffectRef> {
    val one = EffectRef(elId, modId)
    if (ui.fxOnly != null) return listOf(one)
    return SharedEffects.of(ui.doc, ui.several.map { it.id }.toSet(), vm.sharedRule()).firstOrNull { !it.locked && one in it.members }?.members ?: listOf(one)
}

private fun nameOf(e: Element) = e.name.ifBlank { e.kind.label }

/** In the hierarchy while several elements are being selected: how many, and what is done to all of them at once. */
@Composable
internal fun PickedBar(ui: EditorUi, vm: EditorViewModel, picked: Set<String>) {
    val els = ui.doc.elements.filter { it.id in picked }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 5.dp).clip(RoundedCornerShape(10.dp)).background(com.subspace.stickerlab.ui.common.headerColor(true)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (els.isEmpty()) "Tap elements" else "${els.size} selected", Modifier.weight(1f).padding(start = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            val all = els.size == ui.doc.elements.size
            MiniButton(if (all) Icons.Filled.Deselect else Icons.Filled.SelectAll, if (all) "Select none" else "Select all") { vm.pickAllElements(!all) }
            val any = els.isNotEmpty()
            val shown = els.any { it.visible }
            MiniButton(if (shown) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (shown) "Hide the selected" else "Show the selected", enabled = any) { vm.editPicked { it.copy(visible = !shown) } }
            val fx = els.any { it.fxOn }
            MiniButton(Icons.Filled.AutoAwesome, if (fx) "Effects of the selected off" else "Effects of the selected on", enabled = any, tint = if (fx) c.primary else c.onSurfaceVariant.copy(alpha = 0.4f)) { vm.editPicked { it.copy(fxOn = !fx) } }
            val mo = els.any { it.motion.on }
            MiniButton(Icons.Filled.Animation, if (mo) "Motions of the selected off" else "Motions of the selected on", enabled = any, tint = if (mo) c.primary else c.onSurfaceVariant.copy(alpha = 0.4f)) { vm.editPicked { it.copy(motion = it.motion.copy(on = !mo)) } }
            MiniButton(Icons.Filled.ContentCopy, "Duplicate the selected", enabled = any, tint = ACT_COPY) { vm.duplicatePicked() }
            MiniButton(Icons.Filled.Delete, "Delete the selected (keeps what is in them)", enabled = any, tint = DANGER) { vm.deletePicked() }
            MiniButton(Icons.Filled.Check, "Done: back to one element") { vm.pickSeveral(false) }
        }
        if (els.size > 1) Text("Element moves them together, Effects has what they share.", Modifier.padding(start = 4.dp, bottom = 4.dp), fontSize = 10.sp, lineHeight = 12.sp, color = c.onSurfaceVariant)
    }
}

/** The Element tab of several elements: moved, turned and scaled by as much, each about itself or all about their middle. */
@Composable
internal fun MultiTransformMenu(ui: EditorUi, vm: EditorViewModel) {
    val prefs by vm.appPrefs.settings.collectAsState()
    val own = prefs.pickedEachOwn
    MultiTitle(ui, "Moves")
    val movable = SharedEffects.movable(ui.doc, ui.several.map { it.id }.toSet())
    if (movable.isEmpty()) { Hint("None of these has a place of its own."); return }
    // (what the sliders say is from where they were taken; let go, they are back in the middle)
    var by by remember { mutableStateOf(EditorViewModel.GroupMove()) }
    val set = { m: EditorViewModel.GroupMove -> by = m; vm.moveGroup(m, own) }
    val done = { by = EditorViewModel.GroupMove(); vm.groupMoved() }
    Foldout("several", "Transform ${movable.size}", Icons.Filled.OpenWith) {
        com.subspace.stickerlab.ui.common.ChoiceBar(listOf(false, true), { it == own }, { if (it) "Local: each" else "Global: as one" }) { v -> vm.appPrefs.update { it.copy(pickedEachOwn = v) } }
        Hint(if (own) "Each is turned and scaled about itself." else "They are turned and scaled about the middle between them.")
        val percent = { v: Float -> "%+.0f%%".format(v * 100) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { CompactSlider("X by", by.x, -0.5f..0.5f, 0f, { set(by.copy(x = it)) }, done, valueText = percent) }
            Box(Modifier.weight(1f)) { CompactSlider("Y by", by.y, -0.5f..0.5f, 0f, { set(by.copy(y = it)) }, done, valueText = percent) }
        }
        CompactSlider("Rotation by", by.turn, -180f..180f, 0f, { set(by.copy(turn = it)) }, done, format = "%+.0f°")
        // (as far down as up: half is as far as double)
        CompactSlider("Scale by", kotlin.math.log2(by.scale), -2f..2f, 0f, { set(by.copy(scale = Math.pow(2.0, it.toDouble()).toFloat())) }, done, valueText = { "×%.2f".format(Math.pow(2.0, it.toDouble())) })
        val now = movable.map { it.transform.opacity }
        CompactSlider("Opacity", now.average().toFloat(), 0f..1f, 1f, { v -> vm.update { d -> movable.fold(d) { a, e -> a.updateElement(e.id) { it.copy(transform = it.transform.copy(opacity = v)) } } } }, vm::commit, track = Tracks.Overlay)
    }
}

@Composable
private fun MultiTitle(ui: EditorUi, does: String) = Text(
    "$does ${ui.several.size} elements: " + ui.several.joinToString(", ") { nameOf(it) }, Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 2.dp),
    fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

/**
 * The Effects tab of several elements: the effects they share, each as one card that changes it on all of them, with the number of
 * elements it is on (green: on all). Filtered for one effect: that effect of each element on its own, under the element's name.
 */
@Composable
internal fun MultiEffectMenu(
    ui: EditorUi, vm: EditorViewModel, onColor: ColorOpener, onPlace: (Placing) -> Unit, onTiming: (String) -> Unit, onPopup: (String, String, Rect?) -> Unit,
) {
    val host = LocalPropHost.current
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val prefs by vm.appPrefs.settings.collectAsState()
    val els = remember(doc, ui.several) { SharedEffects.able(doc, ui.several.map { it.id }.toSet()) }
    @Composable
    fun card(ref: EffectRef, shared: SharedCard) {
        val el = doc.element(ref.element) ?: return; val m = el.mod(ref.effect) ?: return
        // (what opens from the card works on the selected element)
        val here = { if (ui.selected?.id != el.id) vm.select(el.id) }
        key(el.id, m.id) {
            EffectCard(
                m, 0, 1, el.id, el.kind == ElementKind.PARTICLES, ui, vm, onColor, onPlace, onMenu = { here(); host?.open(Props.mod(el.id, m.id)) },
                onTiming = { here(); onTiming("fx:${m.id}") }, onPopup = { onPopup(el.id, m.id, it) }, shared = shared,
            )
        }
    }
    val only = ui.fxOnly
    if (only != null) {
        val on = els.map { e -> e to e.mods.asReversed().filter { SharedEffects.kindOf(it) == only } }
        val title = on.firstNotNullOfOrNull { it.second.firstOrNull()?.title }
        Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniButton(Icons.AutoMirrored.Filled.ArrowBack, "All effects") { vm.setFxOnly(null) }
            Text((title ?: "This effect") + " on each element", Modifier.padding(start = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (title == null) Hint("None of the selected elements has this effect any more.")
        on.filter { it.second.isNotEmpty() }.forEach { (e, mods) ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(kindIcon(e.kind), null, Modifier.size(15.dp), tint = c.primary)
                Text(nameOf(e), Modifier.padding(start = 5.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            mods.forEach { m -> EffectRef(e.id, m.id).let { card(it, SharedCard(1, 1, "", null) { vm.deleteEffects(listOf(it)) }) } }
        }
        return
    }
    val rule = com.subspace.stickerlab.data.SharedRule(prefs.sharedFromBottom, prefs.sharedSameCount, prefs.sharedSingle)
    val shared = remember(doc, ui.several, rule) { SharedEffects.of(doc, ui.several.map { it.id }.toSet(), rule) }
    MultiTitle(ui, "Effects of")
    Foldout("sharedRules", "How they are matched", Icons.Filled.Tune, defaultOpen = false) {
        CompactToggle("Count from the bottom", prefs.sharedFromBottom) { v -> vm.appPrefs.update { it.copy(sharedFromBottom = v) } }
        CompactToggle("Only elements with as many of it", prefs.sharedSameCount) { v -> vm.appPrefs.update { it.copy(sharedSameCount = v) } }
        CompactToggle("Only effects there is one of", prefs.sharedSingle) { v -> vm.appPrefs.update { it.copy(sharedSingle = v) } }
        Hint(
            "With several of one effect the first of each element belong together, then the second, counted from the " + (if (rule.fromBottom) "bottom" else "top") + " of the list. " +
                "Only elements with as many: elements with more or fewer of an effect than most have are left out for it. An effect that is linked to another only counts while that one is selected too.",
        )
    }
    if (shared.isEmpty()) Hint("The selected elements have no effects of their own.")
    shared.forEach { g ->
        val which = if (g.most > 1) " · ${ordinal(g.nth)}" else ""
        if (g.locked) LockedRow(g, which, els.size) { vm.setFxOnly(g.kind) }
        else {
            val lead = g.members.firstOrNull { it.element == ui.selected?.id } ?: g.members.first()
            card(lead, SharedCard(g.count, els.size, which, { vm.setFxOnly(g.kind) }) { vm.deleteEffects(g.members) })
        }
    }
}

private fun ordinal(n: Int) = when (n) { 0 -> "1st"; 1 -> "2nd"; 2 -> "3rd"; else -> "${n + 1}th" }

/** An effect that cannot be edited on all at once (an element has several of it): grayed out; each element's own can still be seen. */
@Composable
private fun LockedRow(g: SharedEffect, which: String, of: Int, onFilter: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(vertical = CARD_GAP).height(36.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Row(Modifier.weight(1f).alpha(0.4f), verticalAlignment = Alignment.CenterVertically) {
        CountBadge(g.count, of)
        Spacer(Modifier.width(8.dp))
        Text(g.title + which + " (an element has ${g.most})", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    MiniButton(Icons.Filled.Tune, "Show this effect on each element", onClick = onFilter)
}
