package com.subspace.stickerlab.ui.editor

import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Favorites
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionBlend
import com.subspace.stickerlab.data.Props

/** Where a button is, for the popup it opens. */
internal class ButtonPlace {
    private var c: androidx.compose.ui.layout.LayoutCoordinates? = null
    val mark: Modifier = Modifier.onGloballyPositioned { c = it }
    /** Its box (px in the root). */
    fun now(): Rect? = c?.takeIf { it.isAttached }?.boundsInRoot()
}

/** The open PropertyPopup, told of touches beside it ([closesPopups]). */
internal class PopupTaps {
    internal var close: (() -> Unit)? = null
    internal val place = ButtonPlace()
}

internal val LocalPopupTaps = androidx.compose.runtime.staticCompositionLocalOf<PopupTaps?> { null }

/** On the whole screen: a touch beside the open PropertyPopup closes it and does nothing else, as with a dropdown menu. */
@Composable
internal fun Modifier.closesPopups(taps: PopupTaps): Modifier {
    val here = remember { ButtonPlace() }
    return then(here.mark).pointerInput(taps) {
        awaitEachGesture {
            // before anything under the finger gets it
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val close = taps.close ?: return@awaitEachGesture
            val at = down.position + (here.now()?.topLeft ?: Offset.Zero)
            if (taps.place.now()?.contains(at) != false) return@awaitEachGesture
            down.consume(); close()
            do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
        }
    }
}

/**
 * A PropertyPopup: the small floating variant of a property panel, over the bottom of what it is in. Its top bar moves it and has the button
 * that opens the panel itself ([onOpenPanel]) at the right; a touch beside it closes it ([closesPopups]). It appears right under (no room: over) the
 * button it was opened [from] (px in the root), at the bottom without one.
 */
@Composable
internal fun PropertyPopup(
    title: String, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit, maxWidth: Dp = 380.dp,
    /** How much of the room's height it takes at most. */
    share: Float = 0.6f,
    /** The size of what is in it, its text too. */
    scale: Float = 1f,
    from: Rect? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    /** Where it was dragged to (null: not yet). */
    var at by remember(from) { mutableStateOf<Offset?>(null) }
    /** Where its room starts (px in the root) and how big it is, as last laid out. */
    val laid = remember { arrayOf(Offset.Zero, Offset.Zero) }
    val taps = LocalPopupTaps.current
    val closeNow by rememberUpdatedState(onClose)
    if (taps != null) DisposableEffect(taps) {
        val c = { closeNow() }
        taps.close = c
        onDispose { if (taps.close === c) taps.close = null }
    }
    val apart = with(LocalDensity.current) { 4.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val room = constraints
        /** Its place, kept in the room: where it was dragged to, else by the button, else at the bottom. */
        fun place(): Offset {
            val (origin, size) = laid
            val freeX = (room.maxWidth - size.x).coerceAtLeast(0f)
            val freeY = (room.maxHeight - size.y).coerceAtLeast(0f)
            val b = from?.translate(-origin)
            val p = at ?: if (b == null) Offset(if (landscape) freeX else freeX / 2f, freeY) else {
                val under = b.bottom + apart
                Offset(b.center.x - size.x / 2f, if (under <= freeY || b.top - apart < size.y) under else b.top - apart - size.y)
            }
            return Offset(p.x.coerceIn(0f, freeX), p.y.coerceIn(0f, freeY))
        }
        val move by rememberUpdatedState<(Offset) -> Unit> { d -> at = place() + d; at = place() }
        Surface(
            shape = CARD_SHAPE, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 12.dp,
            modifier = Modifier.align(Alignment.TopStart)
                .layout { m, c ->
                    val p = m.measure(c)
                    layout(p.width, p.height) {
                        laid[0] = coordinates?.positionInRoot() ?: Offset.Zero; laid[1] = Offset(p.width.toFloat(), p.height.toFloat())
                        val o = place()
                        p.place(Math.round(o.x), Math.round(o.y))
                    }
                }
                .widthIn(max = maxWidth).heightIn(max = maxHeight * (if (landscape) 0.95f else share)).then(taps?.place?.mark ?: Modifier),
        ) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density * scale, d.fontScale)) { Column(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                // Property Popup Top Bar
                Row(
                    Modifier.fillMaxWidth().pointerInput(Unit) { detectDragGestures { c, d -> c.consume(); move(d) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.DragIndicator, "Drag to move the window", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    Text(title, Modifier.weight(1f).padding(horizontal = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    MiniButton(Icons.Filled.OpenInFull, "Open the whole property panel", onClick = onOpenPanel)
                    MiniButton(Icons.Filled.Close, "Close the window", onClick = onClose)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
            } }
        }
    }
}

/**
 * An effect's property panel ([PropertyPanel]) squeezed into a small window: copy, paste, duplicate, link, pack, favorite and delete in two rows,
 * its variant, and the last thing copied (all of the clipboard on demand). A tap on the … of the effect's bar opens it, holding the … the panel itself.
 */
@Composable
internal fun EffectPropertyPopup(
    elId: String, modId: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit, from: Rect? = null,
) {
    val doc = ui.doc
    // (another element selected, or the effect gone: closed)
    val shared = ui.several.isNotEmpty()
    val el = if (shared) ui.several.firstOrNull { it.id == elId } else ui.selected?.takeIf { it.id == elId }
    val m = el?.mod(modId)
    if (el == null || m == null) { LaunchedEffect(Unit) { onClose() }; return }
    val path = Props.mod(elId, modId)
    val entries = slots[ClipKind.EFFECT].orEmpty()
    val latest = entries.firstOrNull()
    val into = Links.into(doc, path)
    val canLink = latest != null && latest.mods?.singleOrNull()?.type == m.type && latest.sourcePath.isNotEmpty() && latest.sourcePath != path &&
        Props.exists(doc, latest.sourcePath) && Links.compatible(latest.sourcePath, path)
    val favorite = Favorites.of(m)
    PropertyPopup(m.title, landscape, onOpenPanel, onClose, maxWidth = 300.dp, scale = 0.75f, from = from) {
        val favorites = LocalFavorites.current
        val acts = if (!shared) listOfNotNull(
            NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY) { vm.copy(path) },
            NodeAction("Paste", Icons.Filled.ContentPaste, ACT_COPY, enabled = latest != null) { latest?.let { vm.pasteEffectsUnder(it, elId, modId) } },
            NodeAction("Duplicate", Icons.Filled.LibraryAdd, ACT_COPY) { vm.duplicateMod(modId) },
            // (a link of all of the element's effects is undone in the panel)
            if (into != null) NodeAction("Unlink", Icons.Filled.LinkOff, ACT_LINK) { if (into.target == path) vm.removeLink(into.id) else onOpenPanel() }
            else NodeAction("Link", Icons.Filled.Link, ACT_LINK, enabled = canLink) { latest?.let { vm.linkFrom(it, path) } },
            if (el.kind != ElementKind.FX_BUNDLE && elId != AnimDoc.CAMERA_ID) NodeAction("Pack", Icons.Filled.Inventory2, GROUP_COLOR) { vm.packMods(elId, listOf(modId)); onClose() } else null,
            favorite?.let { f -> NodeAction("Favorite", if (f in favorites) Icons.Filled.Star else Icons.Filled.StarBorder, FavoriteGold) { vm.toggleFavorite(f) } },
            NodeAction("Delete", Icons.Filled.Delete, DANGER) { vm.deleteMod(modId); onClose() },
        )
        // on several elements: what is done to one of them only is left out; all of them one by one instead
        else {
            val kind = com.subspace.stickerlab.data.SharedEffects.kindOf(m)
            listOfNotNull(
                NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY) { vm.copy(path) },
                if (ui.fxOnly == null) NodeAction("On each element", Icons.Filled.FilterAlt, ACT_LINK) { vm.setFxOnly(kind); onClose() } else NodeAction("All effects", Icons.Filled.FilterAltOff, ACT_LINK) { vm.setFxOnly(null); onClose() },
                favorite?.let { f -> NodeAction("Favorite", if (f in favorites) Icons.Filled.Star else Icons.Filled.StarBorder, FavoriteGold) { vm.toggleFavorite(f) } },
                NodeAction("Delete", Icons.Filled.Delete, DANGER) { vm.deleteEffects(sharedMembers(ui, vm, elId, modId)); onClose() },
            )
        }
        ActionRows(acts)
        if (m.type != EffectType.NODE_FX) VariantRow(vm, m) { v -> vm.applyVariant(elId, modId, v) }
        if (into != null) Text(
            "Follows " + Props.label(doc, into.source), fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        LastCopied(entries, path, doc, vm)
    }
}

/**
 * A motion's property panel ([PropertyPanel]) squeezed into a small window, as an effect's is ([EffectPropertyPopup]).
 * A tap on the … of the motion's bar opens it, holding the … the panel itself.
 */
@Composable
internal fun MotionPropertyPopup(
    elId: String, name: String, ui: EditorUi, vm: EditorViewModel, slots: Map<ClipKind, List<ClipEntry>>, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit, from: Rect? = null,
) {
    val doc = ui.doc
    // (another element selected, or the motion gone: closed)
    val el = ui.selected?.takeIf { it.id == elId && name in it.motion.components() }
    if (el == null) { LaunchedEffect(Unit) { onClose() }; return }
    val path = Props.motionFx(elId, name)
    val entries = slots[ClipKind.MOTION].orEmpty()
    val latest = entries.firstOrNull()
    val into = Links.into(doc, path)
    val canLink = latest != null && latest.motion == null && latest.fxName == name && latest.sourcePath.isNotEmpty() && Props.exists(doc, latest.sourcePath) && Links.compatible(latest.sourcePath, path)
    val over = el.motion.blendOf(name) == MotionBlend.OVERWRITE
    PropertyPopup(motionLabel(name), landscape, onOpenPanel, onClose, maxWidth = 300.dp, scale = 0.75f, from = from) {
        val favorite = Favorites.motion(name)
        ActionRows(listOf(
            NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY) { vm.copy(path) },
            // the copied motion as itself: a new one, or over the element's own of that kind (all of an element's motions: in the panel)
            NodeAction("Paste", Icons.Filled.ContentPaste, ACT_COPY, enabled = latest != null && latest.motion == null) { latest?.let { vm.paste(it, Props.motionAll(elId)) } },
            // (a link of all of the element's motions is undone in the panel)
            if (into != null) NodeAction("Unlink", Icons.Filled.LinkOff, ACT_LINK) { if (into.target == path) vm.removeLink(into.id) else onOpenPanel() }
            else NodeAction("Link", Icons.Filled.Link, ACT_LINK, enabled = canLink) { latest?.let { vm.linkFrom(it, path) } },
            NodeAction(if (over) "Overwrite" else "Additive", if (over) Icons.Filled.LayersClear else Icons.Filled.Add, GROUP_COLOR) { vm.setMotionBlend(name, if (over) MotionBlend.ADD else MotionBlend.OVERWRITE) },
            NodeAction("Favorite", if (favorite in LocalFavorites.current) Icons.Filled.Star else Icons.Filled.StarBorder, FavoriteGold) { vm.toggleFavorite(favorite) },
            NodeAction("Delete", Icons.Filled.Delete, DANGER) { vm.removeMotion(name); onClose() },
        ))
        if (into != null) Text(
            "Follows " + Props.label(doc, into.source), fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        LastCopied(entries, path, doc, vm)
    }
}

/** Actions in two rows. */
@Composable
private fun ActionRows(acts: List<NodeAction>) = acts.chunked((acts.size + 1) / 2).let { rows -> rows.forEach { row ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        row.forEach { CompactAction(it, Modifier.weight(1f)) }
        repeat(rows[0].size - row.size) { Spacer(Modifier.weight(1f)) }
    }
} }

/** The last thing copied that fits [path]; the older [entries] on demand. */
@Composable
private fun LastCopied(entries: List<ClipEntry>, path: String, doc: AnimDoc, vm: EditorViewModel) {
    var all by remember { mutableStateOf(false) }
    if (entries.isNotEmpty()) ActionBox(null, ACT_COPY, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("CLIPBOARD", Modifier.weight(1f).padding(start = 4.dp), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, maxLines = 1, color = ACT_COPY)
            if (entries.size > 1) Row(
                Modifier.fillMaxHeight().clip(RoundedCornerShape(8.dp)).clickable { all = !all }.padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (all) "Show less" else "Show all (${entries.size})", fontSize = 11.sp, color = ACT_COPY, maxLines = 1)
                Icon(if (all) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(18.dp), tint = ACT_COPY)
            }
        }
        (if (all) entries else entries.take(1)).forEach { ClipboardRow(it, path, doc, vm) }
    }
}

/** An action as its icon beside its name. */
@Composable
private fun CompactAction(a: NodeAction, modifier: Modifier) {
    val ink = (a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = if (a.enabled) 1f else 0.38f)
    Row(
        modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).background(ink.copy(alpha = 0.08f)).clickable(enabled = a.enabled, onClick = a.run).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(a.icon, null, Modifier.size(18.dp), tint = ink)
        Text(a.label, Modifier.padding(start = 4.dp), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (a.enabled) 1f else 0.38f))
    }
}

/**
 * A node's (or node group's) property panel squeezed into a small window: only copy, paste, rename and delete ([actions], as in the panel).
 * A tap on the card's … opens it, holding the … the panel itself.
 */
@Composable
internal fun NodePropertyPopup(title: String, actions: List<NodeAction>, landscape: Boolean, onOpenPanel: () -> Unit, onClose: () -> Unit, from: Rect? = null) {
    if (actions.isEmpty()) { LaunchedEffect(Unit) { onClose() }; return }
    val copy = actions.firstOrNull { it.label == "Node" && it.paste != null }
    val shown = listOfNotNull(
        copy?.let { NodeAction("Copy", Icons.Filled.ContentCopy, ACT_COPY, enabled = it.enabled, run = it.run) },
        copy?.let { NodeAction("Paste", Icons.Filled.ContentPaste, ACT_COPY, enabled = it.canPaste, run = it.paste!!) },
        actions.firstOrNull { it.inTitle }?.let { NodeAction(it.label, it.icon) { onClose(); it.run() } },
        actions.firstOrNull { it.label == "Delete" }?.let { NodeAction(it.label, it.icon, it.tint) { onClose(); it.run() } },
    )
    PropertyPopup(title, landscape, onOpenPanel, onClose, maxWidth = 250.dp, share = 0.95f, from = from) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { shown.forEach { a -> LabeledAction(a, Modifier.weight(1f), a.run) } }
    }
}

/** The small menu of one value ([VarPropertyPanel] is the large one), over the spot [at] that was tapped: a number with its scales and steps, anything else with what it is now. */
@Composable
internal fun VarPropertyPopup(path: String, at: androidx.compose.ui.unit.IntRect, doc: com.subspace.stickerlab.data.AnimDoc, vm: EditorViewModel, onClose: () -> Unit) {
    if (!com.subspace.stickerlab.data.Props.exists(doc, path)) { androidx.compose.runtime.LaunchedEffect(path) { onClose() }; return }
    val place = androidx.compose.runtime.remember(at) { com.subspace.stickerlab.ui.common.OverPlace(at) }
    val label = com.subspace.stickerlab.data.Props.label(doc, path).substringAfterLast(" › ")
    val spec = com.subspace.stickerlab.data.Props.spec(doc, path); val now = com.subspace.stickerlab.data.Props.number(doc, path)
    val number = com.subspace.stickerlab.data.Props.type(path) == com.subspace.stickerlab.data.Props.Type.NUMBER && now != null
    if (number && (spec == null || spec.kind == com.subspace.stickerlab.data.ParamKind.FLOAT || spec.kind == com.subspace.stickerlab.data.ParamKind.INT)) {
        val of = spec ?: androidx.compose.runtime.remember(path) { ownSpec(path, now!!) }
        val whole = of.kind == com.subspace.stickerlab.data.ParamKind.INT; val format = of.format ?: if (whole) "%.0f" else "%.2f"
        val range = com.subspace.stickerlab.ui.common.LocalPropHost.current?.range(path) ?: (of.min..of.max)
        com.subspace.stickerlab.ui.common.ValuePopup(label, now!!, range, of.default, { format.format(it) }, format, path, { v -> vm.update { com.subspace.stickerlab.data.Props.setNumber(it, path, v) } }, vm::commit, whole, place = place, onClose = onClose)
        return
    }
    val color = com.subspace.stickerlab.data.Props.color(doc, path)?.takeIf { com.subspace.stickerlab.data.Props.type(path) == com.subspace.stickerlab.data.Props.Type.COLOR }
    val says = when {
        spec?.kind == com.subspace.stickerlab.data.ParamKind.BOOL -> if ((now ?: 0f) > 0.5f) "On" else "Off"
        spec?.kind == com.subspace.stickerlab.data.ParamKind.CHOICE -> pickedName(spec, now ?: 0f)
        else -> currentText(doc, path)
    }
    com.subspace.stickerlab.ui.common.PropPopup(label, says, color?.let { androidx.compose.ui.graphics.Color(it) }, path, place, onClose)
}
