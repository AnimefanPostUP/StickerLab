package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.ui.common.Folds
import com.subspace.stickerlab.ui.common.LocalPropHost
import kotlin.math.floor

/** One curve over time in the timeline. */
private sealed interface TlTrack {
    val key: String
    val label: String
    val on: Boolean
}

/** A speed curve: of a motion ([which] = its name, "path", "recorded") or a timed effect ("fx:<id>"). */
private data class SpeedTrack(
    val which: String, override val label: String, val curve: TimeCurve, val cycles: Int, override val on: Boolean,
) : TlTrack {
    override val key get() = "s:$which"
    val isEffect get() = which.startsWith("fx:")
}

/** A value's curve over time ([ValueDriver], resolved: a global curve's joints filled in). */
private data class ValueTrack(
    val path: String, override val label: String, val driver: ValueDriver, val global: String?, override val on: Boolean,
) : TlTrack {
    val random get() = driver.mode == com.subspace.stickerlab.data.DriveMode.RANDOM
    override val key get() = "v:$path" + if (random) ":r" else ""
}

/** A bone's keyframes ([com.subspace.stickerlab.data.BoneAnim]): its turn over the loop, drawn through the keys. */
private data class BoneAnimTrack(
    val boneId: String, override val label: String, val anim: com.subspace.stickerlab.data.BoneAnim, val color: Int, override val on: Boolean,
) : TlTrack {
    override val key get() = "b:$boneId"
    val keys get() = anim.track(boneId)?.keys.orEmpty()
}

/** [path]'s label without its element's name in front. */
private fun valueLabel(doc: AnimDoc, el: Element?, path: String): String {
    val l = Props.label(doc, path)
    val n = el?.name?.ifBlank { el.kind.label } ?: return l
    return l.removePrefix("$n › ")
}

/** Everything of [el] that runs on a curve over the loop: motions, timed effects, value curves. */
private fun tracksOf(doc: AnimDoc, el: Element, vm: EditorViewModel): List<TlTrack> = buildList {
    // a Fake time container's clock
    if (el.kind == ElementKind.FAKE_TIME) add(SpeedTrack("time", "Time › " + if (el.fakeTime.global) "whole scene" else "content", el.fakeTime.curve, el.fakeTime.repeats.coerceAtLeast(1), el.visible))
    val mo = el.motion
    mo.components().forEach { n ->
        add(SpeedTrack(n, "Motion › " + motionLabel(n), vm.curveOf(el, n), vm.cyclesOf(el, n), mo.on && mo.isOn(n)))
    }
    el.mods.filter { it.spec.timed }.forEach { m ->
        val w = "fx:${m.id}"
        add(SpeedTrack(w, "Effects › " + m.title, vm.curveOf(el, w), vm.cyclesOf(el, w), m.on))
    }
    doc.drivers.filter { Props.elementOf(it.path) == el.id && Props.exists(doc, it.path) }.forEach { dr ->
        add(ValueTrack(dr.path, valueLabel(doc, el, dr.path), dr.resolved(doc), Variables.of(doc, dr.variable)?.name, dr.on))
    }
    // the bones' keyframes
    el.boneSystem.anim.tracks.filter { it.keys.isNotEmpty() }.forEach { tr ->
        val b = el.boneSystem.bone(tr.boneId) ?: return@forEach
        add(BoneAnimTrack(tr.boneId, "Bone › " + el.boneSystem.nameOf(b), el.boneSystem.anim, el.boneSystem.colorOf(b.id), el.boneSystem.anim.on))
    }
}

/** The value curves that belong to no element (backdrop, anchors…). */
private fun sceneTracks(doc: AnimDoc): List<TlTrack> = doc.drivers
    .filter { Props.elementOf(it.path) == null && Props.exists(doc, it.path) }
    .map { dr -> ValueTrack(dr.path, Props.label(doc, dr.path), dr.resolved(doc), Variables.of(doc, dr.variable)?.name, dr.on) }

private val LABEL_W = 112.dp
private val ACTIONS_W = 60.dp

/**
 * Layers › Timeline: one row per element (as in the hierarchy, the Camera on top); fold one out
 * for its curves over the loop: the speed curve of each motion and animated effect, and every
 * value curve (∿). All share one time axis with the playhead; tap or drag the ruler to scrub.
 * Tap a curve to edit it (speed curves in the speed curve editor, value curves in the value's
 * popup: curve, links, copy); copy / paste from the row, and link value curves through a global
 * curve (⋮).
 */
@Composable
fun TimelineMenu(
    ui: EditorUi,
    vm: EditorViewModel,
    index: State<Int>,
    slots: Map<ClipKind, List<ClipEntry>>,
    /** Opens the speed curve editor for [which] of the selected element. */
    onTiming: (String) -> Unit,
) {
    val doc = ui.doc
    val frames = doc.output.frames.coerceAtLeast(1)
    val c = MaterialTheme.colorScheme
    val playing by vm.playing.collectAsState()
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        FrameButtons(vm, doc.markers.isNotEmpty(), playing)
    }
    Ruler(index, frames, vm, doc.markers)
    KeysRow(doc, index, frames, vm)
    val rows = remember(doc) { tree(doc, bones = false) }
    val cam = doc.camera
    TimelineElement(cam, 0, false, -1, ui, vm, index, frames, slots, onTiming)
    rows.forEachIndexed { i, r -> TimelineElement(r.el, r.depth, r.hasChildren, i, ui, vm, index, frames, slots, onTiming) }
    val scene = remember(doc) { sceneTracks(doc) }
    if (scene.isNotEmpty()) {
        val key = "tl/scene"
        val open = Folds.isOpen(key, true)
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).height(28.dp).clickable { Folds.toggle(key, true) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp))
            Text("Scene (${scene.size})", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        }
        if (open) scene.forEach { t -> TrackRow(null, t, c.tertiary, ui, vm, index, frames, slots, onTiming) }
    }
    Hint(
        "Fold an element out for its curves (bone keyframes too: tap one to open it in the Bone Editor). Tap a curve to edit it; ⧉ copies it, ⋮ pastes, links (value curves share " +
            "one global curve) or uses it for all. Value curves are added from a value's property panel (tap its number › Curve).",
    )
}

/** The time axis: frame ticks and the playhead; tap / drag to go to a frame. */
@Composable
private fun Ruler(index: State<Int>, frames: Int, vm: EditorViewModel, keys: List<com.subspace.stickerlab.data.TimeMarker>) {
    val c = MaterialTheme.colorScheme
    val framesNow by rememberUpdatedState(frames)
    fun seekAt(x: Float, w: Int) = vm.seek(Math.round(x / w.coerceAtLeast(1) * framesNow - 0.5f).coerceIn(0, framesNow - 1))
    Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "frame", fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.width(LABEL_W).padding(start = 4.dp),
        )
        Canvas(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(c.surfaceVariant.copy(alpha = 0.5f))
                .pointerInput(Unit) { detectTapGestures { o -> seekAt(o.x, size.width) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> ch.consume(); seekAt(ch.position.x, size.width) } },
        ) {
            keyRanges(keys, 0.4f)
            val step = when { frames <= 24 -> 1; frames <= 60 -> 5; else -> 10 }
            for (f in 0..frames) {
                val x = f / frames.toFloat() * size.width
                val major = f % (step * 2) == 0 || step == 1 && f % 5 == 0
                if (f % step != 0 && f != frames) continue
                val h = if (major) size.height * 0.55f else size.height * 0.3f
                drawLine(c.onSurfaceVariant.copy(alpha = 0.6f), Offset(x, size.height - h), Offset(x, size.height), 1.dp.toPx())
            }
            playhead(index.value, frames, c.error)
        }
        Text(
            "${index.value + 1}/$frames", fontSize = 9.sp, color = c.onSurfaceVariant, maxLines = 1,
            modifier = Modifier.width(ACTIONS_W).padding(start = 4.dp),
        )
    }
}

/** The playhead at frame [i] of [frames] (time = i / frames, as the renderer and the curve editors). */
private fun DrawScope.playhead(i: Int, frames: Int, color: Color) {
    val x = (i + 0.5f) / frames * size.width
    drawLine(color, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
}

/** An element's row (tap = select and fold out / in) and, folded out, its curves. */
@Composable
private fun TimelineElement(
    el: Element, depth: Int, hasChildren: Boolean, colorIndex: Int,
    ui: EditorUi, vm: EditorViewModel, index: State<Int>, frames: Int,
    slots: Map<ClipKind, List<ClipEntry>>, onTiming: (String) -> Unit,
) {
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val tracks = remember(doc, el) { tracksOf(doc, el, vm) }
    val selected = ui.selected?.id == el.id
    val key = "tl/${el.id}"
    val open = tracks.isNotEmpty() && Folds.isOpen(key, false)
    val color = if (colorIndex < 0) c.primary else rowColor(colorIndex)
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp).height(28.dp).clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.secondaryContainer else c.surfaceVariant.copy(alpha = 0.25f))
            .alpha(if (el.kind == ElementKind.CAMERA || doc.shown(el)) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.width(LABEL_W).fillMaxHeight().clickable {
                if (selected && tracks.isNotEmpty()) Folds.toggle(key, false)
                else { vm.select(el.id); if (tracks.isNotEmpty() && !open) Folds.set(key, true) }
            }.padding(start = (2 + depth * 8).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (tracks.isNotEmpty()) Icon(
                if (open) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight, if (open) "Fold" else "Unfold",
                Modifier.size(14.dp),
            ) else Spacer(Modifier.width(14.dp))
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(color))
            Spacer(Modifier.width(3.dp))
            Icon(if (el.kind == ElementKind.CAMERA) Icons.Filled.Videocam else kindIcon(el.kind, !el.collapsed), null, Modifier.size(12.dp), tint = c.onSurfaceVariant)
            Spacer(Modifier.width(2.dp))
            Text(
                el.name.ifBlank { el.kind.label }, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        // folded: every curve of it faint over each other, so it shows when something happens
        Canvas(Modifier.weight(1f).fillMaxHeight().padding(vertical = 4.dp)) {
            keyRanges(doc.markers, 0.12f)
            tracks.forEach { t -> drawTrack(t, color.copy(alpha = if (t.on) 0.45f else 0.15f), 1.dp.toPx()) }
            playhead(index.value, frames, c.error.copy(alpha = 0.7f))
        }
        Row(Modifier.width(ACTIONS_W), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (tracks.isEmpty()) "–" else "${tracks.size} ∿", fontSize = 10.sp, color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            if (hasChildren) Text(
                if (el.collapsed) "▸" else "▾", fontSize = 12.sp, color = c.onSurfaceVariant,
                modifier = Modifier.clickable { vm.edit { d -> d.updateElement(el.id) { e -> e.copy(collapsed = !e.collapsed) } } }.padding(horizontal = 6.dp),
            )
        }
    }
    if (open) tracks.forEach { t -> TrackRow(el, t, color, ui, vm, index, frames, slots, onTiming) }
}

/** Draws [t]'s curve over the whole loop (x = time, y = progress / value, up = 1). */
private fun DrawScope.drawTrack(t: TlTrack, color: Color, width: Float) {
    val n = 96
    val p = Path()
    val bone = (t as? BoneAnimTrack)?.let { it.anim.curve(it.boneId, n)?.first }
    for (i in 0..n) {
        val u = i / n.toFloat()
        val y = when (t) {
            is SpeedTrack -> {
                val k = if (t.curve.perCycle) t.cycles.coerceAtLeast(1) else 1
                val v = u * k
                // the end of each cycle reaches 1 (not the 0 of the next)
                val f = if (i == n) 1f else v - floor(v)
                t.curve.eval(f)
            }
            is ValueTrack -> if (!t.random) t.driver.curve(u) else t.driver.run { (random(if (i == n) 0f else u) - lo) / (hi - lo).let { if (it == 0f) 1f else it } }
            is BoneAnimTrack -> bone?.get(i) ?: 0.5f
        }
        val px = u * size.width
        val py = (1f - y) * size.height
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    drawPath(p, color, style = Stroke(width))
}

/** One curve: its name, the curve over the loop (tap = edit), copy and more (⋮). */
@Composable
private fun TrackRow(
    el: Element?, t: TlTrack, color: Color,
    ui: EditorUi, vm: EditorViewModel, index: State<Int>, frames: Int,
    slots: Map<ClipKind, List<ClipEntry>>, onTiming: (String) -> Unit,
) {
    val doc = ui.doc
    val c = MaterialTheme.colorScheme
    val host = LocalPropHost.current
    var menu by remember { mutableStateOf(false) }
    val edit: () -> Unit = {
        when (t) {
            is SpeedTrack -> if (el != null) { vm.select(el.id); onTiming(t.which) }
            is ValueTrack -> {
                el?.let { vm.select(it.id) }
                Folds.set(if (t.random) "pp/random" else "pp/curve", true)
                host?.open(t.path)
            }
            is BoneAnimTrack -> if (el != null) vm.openBoneAnim(el.id, t.boneId)
        }
    }
    Row(
        Modifier.fillMaxWidth().height(40.dp).padding(vertical = 1.dp).alpha(if (t.on) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(LABEL_W).padding(start = 18.dp, end = 4.dp).clickable(onClick = edit)) {
            Text(t.label, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = c.onSurface)
            val sub = when (t) {
                is SpeedTrack -> "speed · " + (t.curve.presetName ?: "own") + if (t.curve.perCycle && t.cycles > 1) " · ${t.cycles}×" else ""
                is ValueTrack -> (t.global?.let { "🌐 $it" } ?: if (t.random) "random" else "value ∿") + if (t.driver.repeats > 1) " · ${t.driver.repeats}×" else ""
                is BoneAnimTrack -> "keyframes · ${t.keys.size}" + if (t.anim.loop) " · loop" else ""
            }
            Text(sub, fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1, color = if (t is ValueTrack && t.global != null) c.tertiary else c.onSurfaceVariant)
        }
        Canvas(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                .background(c.surfaceVariant.copy(alpha = 0.4f)).clickable(onClick = edit).padding(vertical = 3.dp),
        ) {
            keyRanges(doc.markers, 0.15f)
            // the cycles of a per-cycle speed curve
            if (t is SpeedTrack && t.curve.perCycle && t.cycles > 1) for (k in 1 until t.cycles) {
                val x = k / t.cycles.toFloat() * size.width
                drawLine(c.outlineVariant, Offset(x, 0f), Offset(x, size.height), 1f)
            }
            drawTrack(t, if (t is BoneAnimTrack) Color(t.color) else color, 2.dp.toPx())
            // the keyframes on the curve
            if (t is BoneAnimTrack) {
                val v = t.anim.curve(t.boneId)?.first
                t.keys.forEach { k ->
                    val y = v?.let { it[Math.round(k.time * (it.size - 1)).coerceIn(0, it.size - 1)] } ?: 0.5f
                    val cx = k.time * size.width; val cy = (1f - y) * size.height; val r = 4.dp.toPx()
                    val d = Path().apply { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
                    drawPath(d, Color.White); drawPath(d, Color(t.color), style = Stroke(1.5.dp.toPx()))
                }
            }
            playhead(index.value, frames, c.error)
        }
        Row(Modifier.width(ACTIONS_W), verticalAlignment = Alignment.CenterVertically) {
            if (t !is BoneAnimTrack) MiniButton(Icons.Filled.ContentCopy, "Copy the curve") {
                when (t) {
                    is SpeedTrack -> if (el != null) vm.copyCurve(el, t.which)
                    is ValueTrack -> vm.copyDriver(t.path, t.random)
                    is BoneAnimTrack -> {}
                }
            }
            Box {
                MiniButton(Icons.Filled.MoreVert, "More") { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    @Composable
                    fun item(label: String, icon: ImageVector? = null, danger: Boolean = false, action: () -> Unit) = DropdownMenuItem(
                        text = { Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(18.dp)) } },
                        colors = if (danger) androidx.compose.material3.MenuDefaults.itemColors(textColor = DANGER, leadingIconColor = DANGER)
                        else androidx.compose.material3.MenuDefaults.itemColors(),
                        onClick = { menu = false; action() },
                    )
                    item("Edit curve", Icons.Filled.Edit, action = edit)
                    when (t) {
                        is SpeedTrack -> if (el != null) {
                            slots[ClipKind.CURVE]?.firstOrNull()?.let { e ->
                                item("Paste: ${e.label}", Icons.Filled.ContentPaste) { vm.pasteCurve(el.id, t.which) }
                            }
                            HorizontalDivider()
                            if (t.which != "time") item(if (t.isEffect) "Use for all effects of it" else "Use for all motions of it") {
                                if (t.isEffect) vm.curveForAllEffects(el.id, t.curve) else vm.curveForAll(el.id, t.curve)
                            }
                            if (!t.curve.isLinear) item("Reset to linear") { vm.setCurve(el.id, t.which, TimeCurve(perCycle = t.curve.perCycle), live = false) }
                        }
                        is ValueTrack -> {
                            if (!t.random) slots[ClipKind.VALUE_CURVE]?.firstOrNull()?.takeIf { it.sourcePath != t.path }?.let { e ->
                                item("Paste: ${e.label}", Icons.Filled.ContentPaste) { vm.pasteDriver(e, t.path, linked = false) }
                                item("Paste linked (shared curve)", Icons.Filled.Link) { vm.pasteDriver(e, t.path, linked = true) }
                            }
                            HorizontalDivider()
                            val dr = com.subspace.stickerlab.data.Drivers.curve(doc, t.path)
                            if (!t.random) doc.variables.filter { it.type == VarType.CURVE && it.id != dr?.variable }.forEach { v ->
                                item("Link to 🌐 ${v.name}", Icons.Filled.Link) { vm.setDriverVariable(t.path, v.id) }
                            }
                            if (t.random) {} else if (dr?.variable != null) item("Unlink (own copy of the curve)", Icons.Filled.LinkOff) { vm.setDriverVariable(t.path, null) }
                            else item("Make global (to link others)", Icons.Filled.Link) {
                                vm.driverToVariable(t.path, Variables.freeName(doc, VarType.CURVE))
                            }
                            item(if (t.on) "Switch off" else "Switch on") { vm.updateDriver(t.path, random = t.random) { it.copy(on = !t.on) } }
                            item(if (t.random) "Remove random" else "Remove curve", Icons.Filled.Delete, danger = true) { vm.removeDriver(t.path, t.random) }
                        }
                        is BoneAnimTrack -> if (el != null) {
                            item(if (t.on) "Switch the bone animation off" else "Switch the bone animation on") { vm.setAnimOn(el.id, !t.on) }
                            item(if (t.anim.loop) "Don't loop (hold the last keyframe)" else "Loop smoothly") { vm.setAnimLoop(el.id, !t.anim.loop) }
                            item("Delete this bone's keyframes", Icons.Filled.Delete, danger = true) { vm.clearBoneAnim(el.id, t.boneId) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The markers' ranges over the loop: from each marker (switched on) to the next one, round into the
 * start after the last, in its color at [alpha].
 */
private fun DrawScope.keyRanges(keys: List<com.subspace.stickerlab.data.TimeMarker>, alpha: Float) {
    val on = keys.filter { it.on }.sortedBy { it.time }
    if (on.isEmpty()) return
    val w = size.width
    fun band(a: Float, b: Float, col: Color) { if (b > a) drawRect(col, Offset(a * w, 0f), androidx.compose.ui.geometry.Size((b - a) * w, size.height)) }
    on.forEachIndexed { i, k ->
        val col = Color(k.color).copy(alpha = alpha)
        val next = on.getOrNull(i + 1)
        if (next != null) band(k.time, next.time, col)
        else { band(k.time, 1f, col); band(0f, on.first().time, col) }
    }
}

/**
 * The markers under the ruler: a flag per marker (its color, its name); tap a flag for its menu (rename,
 * show on the graphs, to the playhead, delete), drag it to move the marker; + puts a marker at the playhead.
 */
@Composable
private fun KeysRow(doc: AnimDoc, index: State<Int>, frames: Int, vm: EditorViewModel) {
    val c = MaterialTheme.colorScheme
    val keys = doc.markers
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    val keysNow by rememberUpdatedState(keys)
    Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(LABEL_W).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("markers", fontSize = 9.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            MiniButton(Icons.Filled.Add, "Marker at the playhead") { vm.addMarker() }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            var widthPx by remember { mutableStateOf(1) }
            val label = c.onSurface
            Canvas(
                Modifier.matchParentSize().clip(RoundedCornerShape(4.dp)).background(c.surfaceVariant.copy(alpha = 0.3f))
                    .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(Unit) {
                        // tap a flag = its menu; drag a flag = move the key
                        fun keyAt(x: Float) = keysNow.minByOrNull { kotlin.math.abs(it.time * size.width - x) }
                            ?.takeIf { kotlin.math.abs(it.time * size.width - x) < 24.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val k = keyAt(down.position.x) ?: return@awaitEachGesture
                            down.consume()
                            var moved = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                if (moved) vm.updateMarker(k.id, live = true) { it.copy(time = (ch.position.x / size.width).coerceIn(0f, 0.9999f)) }
                                ch.consume()
                            }
                            if (moved) vm.commit() else menuFor = k.id
                        }
                    },
            ) {
                keyRanges(keys, 0.25f)
                val text = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.dp.toPx(); color = label.toArgbCompat() }
                for (k in keys.sortedBy { it.time }) {
                    val x = k.time * size.width
                    val col = Color(k.color).copy(alpha = if (k.on) 1f else 0.4f)
                    drawLine(col, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                    // the flag
                    val flag = Path().apply { moveTo(x, 0f); lineTo(x + 8.dp.toPx(), 4.dp.toPx()); lineTo(x, 8.dp.toPx()); close() }
                    drawPath(flag, col)
                    drawContext.canvas.nativeCanvas.drawText(k.name, x + 3.dp.toPx(), size.height - 4.dp.toPx(), text)
                }
                playhead(index.value, frames, c.error)
            }
            val k = keys.firstOrNull { it.id == menuFor }
            DropdownMenu(k != null, { menuFor = null }) {
                if (k != null) {
                    DropdownMenuItem(text = { Text("Go to ${k.name}", fontSize = 13.sp) }, onClick = { menuFor = null; vm.seekMarker(k.id) })
                    DropdownMenuItem(text = { Text("Rename", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)) }, onClick = { menuFor = null; renaming = k.id })
                    DropdownMenuItem(
                        text = { Text(if (k.on) "Hide on the curves" else "Show on the curves", fontSize = 13.sp) },
                        onClick = { menuFor = null; vm.updateMarker(k.id) { it.copy(on = !it.on) } },
                    )
                    DropdownMenuItem(
                        text = { Text("Move to the playhead", fontSize = 13.sp) },
                        onClick = { menuFor = null; vm.updateMarker(k.id) { it.copy(time = index.value / frames.toFloat()) } },
                    )
                    // the next color
                    DropdownMenuItem(
                        text = { Text("Next color", fontSize = 13.sp) },
                        leadingIcon = { Box(Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(k.color))) },
                        onClick = {
                            val cs = com.subspace.stickerlab.data.TimeMarker.KEY_COLORS
                            vm.updateMarker(k.id) { it.copy(color = cs[(cs.indexOf(it.color) + 1).mod(cs.size)]) }
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete", fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)) },
                        colors = androidx.compose.material3.MenuDefaults.itemColors(textColor = DANGER, leadingIconColor = DANGER),
                        onClick = { menuFor = null; vm.deleteMarker(k.id) },
                    )
                }
            }
        }
        Spacer(Modifier.width(ACTIONS_W))
    }
    keys.firstOrNull { it.id == renaming }?.let { k ->
        var name by remember(k.id) { mutableStateOf(k.name) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Marker name") },
            text = { com.subspace.stickerlab.ui.common.SelectAllField(name, { name = it }, open = true, onSubmit = { renaming = null; vm.updateMarker(k.id) { it.copy(name = name.ifBlank { k.name }) } }) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { renaming = null; vm.updateMarker(k.id) { it.copy(name = name.ifBlank { k.name }) } }) { Text("OK") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
