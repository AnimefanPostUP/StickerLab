package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionTarget
import com.subspace.stickerlab.data.PathMotion
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.Playback
import com.subspace.stickerlab.data.RecordedMotion
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle

/** The kinds of motion in the Motion tab. */


private fun EditorViewModel.editMotion(live: Boolean = false, f: (MotionSettings) -> MotionSettings) = editSel(live) { it.copy(motion = f(it.motion)) }

/** What the motion moves: one dropdown, no label (the Motion tab puts it in its header row). */
@Composable
fun MotionTargetDropdown(el: Element, doc: AnimDoc, vm: EditorViewModel, modifier: Modifier = Modifier) {
    val cur = el.motionTarget
    val options = doc.elements.filter { it.id != el.id && it.kind.hasSpace && it.kind != ElementKind.FX_BUNDLE }
    fun nameOf(e: Element) = e.name.ifBlank { e.kind.label }
    val other = if (cur == MotionTarget.OTHER) doc.element(el.motion.targetId) else null
    val shown = when (cur) {
        MotionTarget.SELF -> nameOf(el)
        MotionTarget.WITH_CHILDREN -> nameOf(el) + " + children"
        MotionTarget.OTHER -> other?.let { "→ " + nameOf(it) } ?: "→ (pick an element)"
    }
    // one dropdown, no label: what the motion moves
    var open by androidx.compose.runtime.remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(modifier.padding(start = 2.dp, top = 2.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .clickable { open = true }.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.MyLocation, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(shown, Modifier.weight(1f, fill = false), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp))
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("This element") }, onClick = { open = false; vm.editMotion { it.copy(target = MotionTarget.SELF) } },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("This + children") }, onClick = { open = false; vm.editMotion { it.copy(target = MotionTarget.WITH_CHILDREN) } },
            )
            if (options.isNotEmpty()) androidx.compose.material3.HorizontalDivider()
            options.forEach { o ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("→ " + nameOf(o)) },
                    onClick = { open = false; vm.editMotion { it.copy(target = MotionTarget.OTHER, targetId = o.id) } },
                )
            }
        }
    }
}

/** What the current motion target means. */
@Composable
fun MotionTargetHint(el: Element) = Hint(motionTargetText(el))

/** What the element's motion target means. */
fun motionTargetText(el: Element): String =
        when (el.motionTarget) {
            MotionTarget.SELF -> "Moves only this element; its children stay hooked onto its placement."
            MotionTarget.WITH_CHILDREN -> "Moves this element and everything inside it (like a parent in Unity)."
            MotionTarget.OTHER -> "This element stays; its motion moves the element picked here (and that one's children as its own Target says)."
        }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackRow(playback: Playback, repeats: Int, onChange: (Playback, Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
        Playback.entries.forEach { p ->
            FilterChip(playback == p, { onChange(p, repeats) }, label = { Text(p.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Cycles per loop", fontSize = 12.sp, modifier = Modifier.weight(1f))
        MiniButton(Icons.Filled.Remove, "Fewer", enabled = repeats > 1) { onChange(playback, repeats - 1) }
        Text("$repeats", fontSize = 13.sp, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
        MiniButton(Icons.Filled.Add, "More", enabled = repeats < 16) { onChange(playback, repeats + 1) }
    }
}

/** Linear Path: a list of points, each with position, rotation, scale, falloffs in / out and time. */
@Composable
fun LinearPathSection(el: Element, vm: EditorViewModel, placing: Placing?, onTiming: (String) -> Unit = {}, showToggle: Boolean = true) {
    val path = el.motion.path
    fun set(live: Boolean = false, f: (PathMotion) -> PathMotion) = vm.editMotion(live) { it.copy(path = f(it.path)) }
    // open point of the Linear Path list per element (-1 = none)
    com.subspace.stickerlab.ui.common.Folds.Init()
    val pointKey = "pt/${el.id}"
    val openPoint = com.subspace.stickerlab.ui.common.Folds.openIndex(pointKey)
    fun openPt(i: Int) = com.subspace.stickerlab.ui.common.Folds.setIndex(pointKey, i)
    if (showToggle) CompactToggle("Linear Path on", path.on) { v -> set { it.copy(on = v) } }
    PlaybackRow(path.playback, path.repeats) { p, r -> set { it.copy(playback = p, repeats = r) } }
    CompactToggle("Curved (Bézier curves between the points)", path.curved) { v -> set { it.copy(curved = v) } }
    TimingRow(path.timing) { onTiming("path") }
    TimeOffsetRow(path.offset, { v -> set(live = true) { it.copy(offset = v) } }, vm::commit, com.subspace.stickerlab.data.Props.motion(el.id, "path", "offset"))
    Hint(
        "The element moves through the points (offsets from its place, in its parent's space). Ease out / in = " +
            "falloff of the movement leaving / reaching a point; Time = how long the way to the next point takes. " +
            when (path.playback) {
                Playback.LOOP -> "Loop: the last point leads back to the first."
                Playback.PING_PONG -> "Ping-pong: through the points and back."
                Playback.REPEAT -> "Repeat: jumps back to the first point at the end."
            },
    )
    path.points.forEachIndexed { i, pt ->
        val id = "${el.id}#$i"
        val open = openPoint == i
        fun setPt(live: Boolean = false, f: (PathPoint) -> PathPoint) =
            set(live) { p -> p.copy(points = p.points.toMutableList().also { if (i in it.indices) it[i] = f(it[i]) }) }
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp).height(34.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (open) 0.8f else 0.4f))
                .clickable { openPt(if (open) -1 else i) }.padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("P${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFFFFB300))
            Spacer(Modifier.width(8.dp))
            Text(
                "%+.2f / %+.2f · %.0f° · %.2f×".format(pt.x, pt.y, pt.rotation, pt.scale),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            MiniButton(Icons.Filled.MyLocation, "Place on the preview", tint = if (placing?.id == id) MaterialTheme.colorScheme.primary else Color.Unspecified) {
                vm.startPlacing(if (placing?.id == id) null else Placing(Placing.Kind.PATH_POINT, id, "Point ${i + 1}"))
            }
            MiniButton(Icons.Filled.Delete, "Delete point") {
                set { p -> p.copy(points = p.points.filterIndexed { k, _ -> k != i }) }
                if (placing?.kind == Placing.Kind.PATH_POINT) vm.startPlacing(null)
            }
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(20.dp).padding(end = 2.dp))
        }
        if (open) Column(Modifier.padding(start = 10.dp)) {
            CompactSlider("X", pt.x, -1f..1f, 0f, { v -> setPt(true) { it.copy(x = v) } }, vm::commit, "%+.2f")
            CompactSlider("Y", pt.y, -1f..1f, 0f, { v -> setPt(true) { it.copy(y = v) } }, vm::commit, "%+.2f")
            CompactSlider("Rotation", pt.rotation, -360f..360f, 0f, { v -> setPt(true) { it.copy(rotation = v) } }, vm::commit, "%.0f°")
            CompactSlider("Scale", pt.scale, 0.1f..4f, 1f, { v -> setPt(true) { it.copy(scale = v) } }, vm::commit, "%.2f×")
            CompactSlider("Ease in", pt.easeIn, 0f..1f, 0.5f, { v -> setPt(true) { it.copy(easeIn = v) } }, vm::commit)
            CompactSlider("Ease out", pt.easeOut, 0f..1f, 0.5f, { v -> setPt(true) { it.copy(easeOut = v) } }, vm::commit)
            CompactSlider("Time", pt.time, 0.1f..4f, 1f, { v -> setPt(true) { it.copy(time = v) } }, vm::commit, "%.2f")
            if (path.curved) {
                val auto = pt.hx == 0f && pt.hy == 0f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Curve handle: " + if (auto) "automatic (smooth)" else "%+.2f / %+.2f".format(pt.hx, pt.hy),
                        fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    val hid = "${el.id}#$i"
                    val placingHandle = placing?.kind == Placing.Kind.PATH_HANDLE && placing.id == hid
                    MiniButton(Icons.Filled.MyLocation, "Drag the handle on the preview", tint = if (placingHandle) MaterialTheme.colorScheme.primary else Color(0xFF00E5FF)) {
                        if (auto) {
                            // start from the automatic handle, so it does not jump
                            val pts = path.points
                            val prev = pts.getOrNull(i - 1) ?: pt; val next = pts.getOrNull(i + 1) ?: pt
                            val hx = ((next.x - prev.x) / 6f).takeIf { it != 0f } ?: 0.05f
                            setPt { it.copy(hx = hx, hy = (next.y - prev.y) / 6f) }
                        }
                        vm.startPlacing(if (placingHandle) null else Placing(Placing.Kind.PATH_HANDLE, hid, "Handle of point ${i + 1}"))
                    }
                    if (!auto) androidx.compose.material3.TextButton(onClick = { setPt { it.copy(hx = 0f, hy = 0f) } }) { Text("Auto", fontSize = 12.sp) }
                }
                if (!auto) {
                    CompactSlider("Handle X", pt.hx, -1f..1f, 0f, { v -> setPt(true) { it.copy(hx = if (v == 0f && pt.hy == 0f) 0.001f else v) } }, vm::commit, "%+.2f")
                    CompactSlider("Handle Y", pt.hy, -1f..1f, 0f, { v -> setPt(true) { it.copy(hy = if (v == 0f && pt.hx == 0f) 0.001f else v) } }, vm::commit, "%+.2f")
                }
            }
        }
    }
    FilledTonalButton(onClick = { openPt(path.points.size); vm.addPathPoint() }, modifier = Modifier.padding(top = 4.dp).height(34.dp)) {
        Icon(Icons.Filled.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Add point (tap it on the preview)", fontSize = 12.sp)
    }
    if (path.on && path.points.size < 2) Hint("Add at least two points.")
}

/** Recorded: drag on the preview to record a movement; it plays as loop, ping-pong or repeat. */
@Composable
fun RecordedSection(el: Element, vm: EditorViewModel, placing: Placing?, onTiming: (String) -> Unit = {}, showToggle: Boolean = true) {
    val rec = el.motion.recorded
    fun set(f: (RecordedMotion) -> RecordedMotion) = vm.editMotion { it.copy(recorded = f(it.recorded)) }
    val armed = placing?.kind == Placing.Kind.RECORD && placing.id == el.id
    if (showToggle) CompactToggle("Recorded movement on", rec.on) { v -> set { it.copy(on = v) } }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(
            onClick = { vm.startPlacing(if (armed) null else Placing(Placing.Kind.RECORD, el.id, "Drag to record ${el.name.ifBlank { el.kind.label }}")) },
            modifier = Modifier.height(34.dp),
        ) {
            Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(16.dp), tint = Color(0xFFE53935)); Spacer(Modifier.width(4.dp))
            Text(if (armed) "Stop recording" else if (rec.xy.isEmpty()) "Record" else "Record again", fontSize = 12.sp)
        }
        if (rec.xy.isNotEmpty()) FilledTonalButton(onClick = { set { it.copy(on = false, xy = emptyList()) } }, colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = DANGER.copy(alpha = 0.16f), contentColor = DANGER), modifier = Modifier.height(34.dp)) {
            Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Clear", fontSize = 12.sp)
        }
    }
    PlaybackRow(rec.playback, rec.repeats) { p, r -> set { it.copy(playback = p, repeats = r) } }
    TimingRow(rec.timing) { onTiming("recorded") }
    TimeOffsetRow(rec.offset, { v -> vm.editMotion(true) { it.copy(recorded = it.recorded.copy(offset = v)) } }, vm::commit, com.subspace.stickerlab.data.Props.motion(el.id, "recorded", "offset"))
    Hint(
        (if (armed) "Recording: drag on the preview; the movement is saved when you lift the finger. "
        else "Tap Record, then drag on the preview: the element follows your finger and the movement is recorded. ") +
            "It plays over one cycle. " + when (rec.playback) {
                Playback.LOOP -> "Loop: the end is blended back to the start."
                Playback.PING_PONG -> "Ping-pong: forward, then backward."
                Playback.REPEAT -> "Repeat: jumps back to the start at the end."
            },
    )
}
